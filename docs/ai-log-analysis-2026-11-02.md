# AI 模块日志问题分析与修复方案

- 分析日期：2026-11-02
- 日志来源：`logs/stuManagerLog.log`
- 涉及组件：`AiVectorStore`（Jedis / Redis Vector Set）、`AiKnowledgeServiceImpl`（RAG）、`AiDocumentExtractor`（POI HWPF）
- 结论：**两条日志均不构成业务故障**；Redis 删除/检索失败是"运行实例版本不满足"导致的功能降级，POI 日志是无害的 INFO 噪声。真正的风险在于**降级状态不可见、向量状态被误标为成功、Redis 清理时机不可靠**。

> **2026-11-03 复核修正**：仓库默认 `spring.data.redis.*`（49.235.108.240:6379）实际运行的是 `redislabs/redisearch` 镜像：`redis_version=6.2.13`、`MODULE LIST` 含 `search 2.6.13` 与 `ReJSON`、`FT._LIST` 为空。该实例**支持 RediSearch 的 `FT.CREATE` + `FT.SEARCH KNN` 向量检索**，但**不支持 Redis 8 原生 Vector Set（VADD/VSIM/VREM）**，因此日志报 `unknown command`。按最新要求**不通过配置关闭向量开关**；已确定将容器升级为 Redis 8，现有 Vector Set 代码无需改动，能力门禁会在新实例上自动识别并启用。下文"P0-1 配置关闭"作废，仅保留分析记录。

---

## 0. 结论速览

| 问题 | 日志证据 | 根因 | 对业务的实际影响 | 优先级 |
|---|---|---|---|---|
| `VREM` / `VSIM` 报 `ERR unknown command` | L473、L536 | 运行中的 Redis 实为 **6.2.13**，不具备 Redis 8 的 Vector Set 命令（VADD/VSIM/VREM） | 检索已自动降级为 MySQL 本地余弦，功能可用；当前实例中**实际不存在任何向量**，所以"已删文档向量残留"为 0；但运维视图被误导 | **P0（配置/能力门禁）** |
| `SectionSprmUncompressor - Unsupported Sprm operation: 50 (0x32)` | L480、L537 | POI 5.2.5 未实现节属性 `sprmSClm`（文档网格模式），走 `default` 分支打 INFO | 无影响：不抛异常、不终止解析；同一时刻上传的 `.doc` 均成功入库（docId=4/5，各 5 块） | **P2（仅日志降噪）** |

---

## 1. 证据链与环境核验

### 1.1 日志时间线（原文摘录，向量参数已省略）

```
11:24:26.788 WARN  [ai-task-1] c.k.s.m.ai.vector.AiVectorStore
  向量检索失败（将降级为本地余弦检索）… JedisDataException:
  ERR unknown command `VSIM`, with args beginning with: `ai:kb:vectors`, `VALUES`, `1024`, …

11:25:53.702 INFO  [http-nio-8080-exec-8] o.a.p.h.sprm.SectionSprmUncompressor
  Unsupported Sprm operation: 50 (0x32)
11:25:55.331 INFO  [ai-task-2] c.k.s.m.a.s.i.AiKnowledgeServiceImpl
  知识库文档处理完成: docId=4, chunks=5, warning=null

19:54:10.204 WARN  [http-nio-8080-exec-8] c.k.s.m.ai.vector.AiVectorStore
  删除向量失败（不影响业务，仅可能残留已删文档的向量）… JedisDataException:
  ERR unknown command `VREM`, with args beginning with: `ai:kb:vectors`, `chunk:37`,
19:54:13.455 INFO  [http-nio-8080-exec-1] o.a.p.h.sprm.SectionSprmUncompressor
  Unsupported Sprm operation: 50 (0x32)
19:54:15.255 INFO  [ai-task-1] c.k.s.m.a.s.i.AiKnowledgeServiceImpl
  知识库文档处理完成: docId=5, chunks=5, warning=null
```

两个关键事实：

1. **POI 的 INFO 之后紧跟着"文档处理完成: warning=null"**，说明 `.doc` 解析成功，INFO 不影响文本抽取。
2. **第一条 Redis 失败是 `VSIM`（发生在 AI 对话的 `ai-task-1` 线程）**，早于上传时的 `VADD`。由于 `warnOnce` 是全局一次性开关（[AiVectorStore.java](file:///D:/lzl/Documents/IdeaProjects/stuManager/src/main/java/com/kk/stumanager/modules/ai/vector/AiVectorStore.java#L214-L221)），后续所有 `VADD`/`VREM` 失败只落 DEBUG。这解释了"上传成功但日志里看不到写入失败"。

### 1.2 Redis 实例能力实测

直接对 `application.yml` 默认实例（`spring.data.redis.host:port`，本机未装 redis-cli，故用 RESP 协议发送 `INFO server`）核验：

```
redis_version:6.2.13
redis_mode:standalone
```

判定：

- Redis 8.0 才引入 Vector Set（`VADD`/`VSIM`/`VREM`/`VDIM`/`VEMB` 等）；6.2.13 对这三个命令统一返回 `ERR unknown command`，属于**服务端不支持**，不是参数拼写、编码或 Jedis 解析问题。
- 当前代码的参数形态本身正确：`VADD key VALUES dim v1..vd element`、`VSIM key VALUES dim v1..vd WITHSCORES COUNT n`、`VREM key element`，与 Redis 8 一致；也已在 [AiVectorStoreRedisTest.java](file:///D:/lzl/Documents/IdeaProjects/stuManager/src/test/java/com/kk/stumanager/modules/ai/AiVectorStoreRedisTest.java#L29-L53) 保留真连回归用例（本机无 Redis 8 时会自动跳过）。
- 项目里两套 Redis 客户端并存且用途明确：业务缓存/Sa-Token 走 Lettuce（`spring.data.redis.client-type: lettuce`），AI 向量走 Jedis（[AiVectorStore.java L23-27](file:///D:/lzl/Documents/IdeaProjects/stuManager/src/main/java/com/kk/stumanager/modules/ai/vector/AiVectorStore.java#L23-L27)）。问题不在客户端，而在**目标实例版本**。

---

## 2. 问题一：`VREM` 删除失败

### 2.1 调用链

```
AiKnowledgeController#delete
  └─ AiKnowledgeServiceImpl#delete (@Transactional)
       ├─ chunkMapper.softDeleteByDocId / docMapper.softDelete
       └─ vectorStore.remove(elements)          ← 事务内、提交前
            └─ jedis.sendCommand(VREM, key, element)
                 └─ Redis 6.2.13: ERR unknown command `VREM`
```

相关代码：[AiKnowledgeServiceImpl.java L284-301](file:///D:/lzl/Documents/IdeaProjects/stuManager/src/main/java/com/kk/stumanager/modules/ai/service/impl/AiKnowledgeServiceImpl.java#L284-L301)、[AiVectorStore.java L113-124](file:///D:/lzl/Documents/IdeaProjects/stuManager/src/main/java/com/kk/stumanager/modules/ai/vector/AiVectorStore.java#L113-L124)。

### 2.2 根因判定

**根因：目标 Redis 为 6.2.13，不支持 Redis 8 Vector Set 命令。**

排除项：

- 不是 `VREM` 参数错误：日志中 `with args beginning with: ai:kb:vectors, chunk:37` 显示 key 与元素名正确，且报错类型是 `unknown command`（命令级），不是 `wrong number of arguments` / `invalid vector specification`。
- 不是 Jedis 自定义 `ProtocolCommand` 问题：`VADD`/`VSIM` 同样报未知命令，说明服务端根本未注册这些命令。
- 不是权限问题：连接已建立并返回数据层异常，只有命令名不被识别。

### 2.3 当前是否真的存在"向量残留"？

**当前实例上不存在。** 因为同一实例上 `VADD` 也必然失败（只是被 `warnOnce` 降到 DEBUG 而不可见），`push()` 返回 `false` 后又被调用方忽略（[AiKnowledgeServiceImpl.java L222-225](file:///D:/lzl/Documents/IdeaProjects/stuManager/src/main/java/com/kk/stumanager/modules/ai/service/impl/AiKnowledgeServiceImpl.java#L222-L225)），所以 Redis 中从未写入任何向量。删除时的 `VREM` 失败只是"删不存在的元素"，没有实际残留。

**但以下残留场景仍然成立，需要兜底：**

1. 某段时间连上了 Redis 8（写入成功），之后切回 / 降级到 6.2，删除时 `VREM` 失败 → 残留。
2. Redis 8 暂时不可达（网络/重启）时执行删除 → 残留。
3. 同一文档在残留期间被重新上传（内容 hash 去重允许删除后重传）→ 旧元素名 `chunk:{旧id}` 永久残留，且无补偿任务清理。

### 2.4 影响评估

| 维度 | 结论 |
|---|---|
| 上传 | 不受影响；原文与 float32 向量均落 MySQL，上传成功 |
| 检索 | `search()` 捕获异常返回 `null`，自动降级 `localCosine()`（[L320-331](file:///D:/lzl/Documents/IdeaProjects/stuManager/src/main/java/com/kk/stumanager/modules/ai/service/impl/AiKnowledgeServiceImpl.java#L320-L331)），语义检索仍可用 |
| 删除 | 数据库软删正常；向量清理失败被吞掉，不阻断接口 |
| 内容安全 | **不会泄露已删内容**：`rankHits` 用 `findByIds`，SQL 带 `deleted = 0`（[AiKnowledgeChunkMapper.xml L28-33](file:///D:/lzl/Documents/IdeaProjects/stuManager/src/main/resources/mapper/ai/AiKnowledgeChunkMapper.xml#L28-L33)），残留向量即使命中也会被过滤 |
| 召回质量 | 若存在残留，`VSIM` 的 `recall-size=20` 名额会被无效元素占用，真实内容被挤出，属**轻度召回损失**，非正确性问题 |
| 可观测性 | 文档状态 `warning=null`、`embedding_status=1`，但 Redis 实际未写入；健康接口 `vectorReady=false` 是唯一正确信号 |
| 规模上限 | 本地余弦只扫描 `LOCAL_SCAN_LIMIT=3000` 块且 `ORDER BY id ASC`（[L397-420](file:///D:/lzl/Documents/IdeaProjects/stuManager/src/main/java/com/kk/stumanager/modules/ai/service/impl/AiKnowledgeServiceImpl.java#L397-L420)、[Mapper L20-26](file:///D:/lzl/Documents/IdeaProjects/stuManager/src/main/resources/mapper/ai/AiKnowledgeChunkMapper.xml#L20-L26)），分块超过 3000 后**新文档可能永远扫不到** |

### 2.5 修复方案

#### P0-1 部署指向（不采用配置开关）

**不通过 `app.ai.vector.enabled` 关闭功能。** 实际部署的 Redis 8 通过 `REDIS_HOST/REDIS_PORT` 指向；若连接到的实例不支持 Vector Set，由代码能力门禁自动识别并降级，因此在 6.2 旧实例上也不会重复刷错误。

> 部署提示：开发机无 Docker，Redis 8 官方也不提供 Windows 原生包；建议直接用 Linux/WSL2 实例或复用 `docs/redis8-db-optimization` 中的双实例升级方案，**不要用 Memurai 冒充 Redis 8**。

#### P0-2 代码：能力门禁（避免每次删除都打 Redis）

在 `AiVectorStore` 增加"已探测能力 + 冷却时间"，所有入口先过门禁：

```java
private enum Capability { UNKNOWN, READY, UNSUPPORTED }
private volatile Capability capability = Capability.UNKNOWN;
private volatile long nextCheckAt = 0L;
private static final long UNSUPPORTED_TTL_MS = 5 * 60_000L;  // 5 分钟内不再重试

private boolean ready() {
    if (!enabled) {
        return false;
    }
    long now = System.currentTimeMillis();
    Capability state = capability;
    if (state == Capability.READY) {
        return true;
    }
    if (state == Capability.UNSUPPORTED && now < nextCheckAt) {
        return false;
    }
    boolean ok = probeInternal();          // 静默探测，不写日志
    capability = ok ? Capability.READY : Capability.UNSUPPORTED;
    nextCheckAt = now + UNSUPPORTED_TTL_MS;
    return ok;
}
```

- `push()/search()/remove()` 入口改为 `if (!ready()) return ...`；
- 捕获到 `unknown command` 时把 `capability` 置为 `UNSUPPORTED` 并设置冷却；
- `probe()`（健康页）保留真实探测，但同样复用缓存结果，避免每次健康检查都建连。

#### P1-1 代码：`remove` 改为逐元素容错 + 返回成功数

当前第 1 个元素抛异常就终止整个循环（[L117-123](file:///D:/lzl/Documents/IdeaProjects/stuManager/src/main/java/com/kk/stumanager/modules/ai/vector/AiVectorStore.java#L117-L123)），剩余块全部漏删：

```java
public int remove(List<String> elements) {
    if (!ready() || elements == null || elements.isEmpty()) {
        return 0;
    }
    int removed = 0;
    List<String> failed = new ArrayList<>();
    try (Jedis jedis = pool.getResource()) {
        for (String element : elements) {
            try {
                jedis.sendCommand(VREM, key, element);
                removed++;
            } catch (Exception e) {
                failed.add(element);
                if (isUnsupported(e)) {
                    capability = Capability.UNSUPPORTED;
                    nextCheckAt = System.currentTimeMillis() + UNSUPPORTED_TTL_MS;
                    break;                      // 版本不支持，后续元素不再尝试
                }
            }
        }
    } catch (Exception e) {
        log.warn("VREM 连接失败，待补偿重试: {}", e.toString());
    }
    if (!failed.isEmpty()) {
        log.warn("VREM 部分失败: 成功 {}，待重试 {}", removed, failed.size());
    }
    return removed;
}
```

#### P1-2 代码：向量清理移到事务提交之后

`delete()` 带 `@Transactional`，当前 Redis 删除发生在**数据库提交之前**；若随后数据库提交失败，会出现"库还在、向量已删"的召回缺口。改为提交后清理：

```java
private void removeVectorsAfterCommit(List<String> elements) {
    if (TransactionSynchronizationManager.isSynchronizationActive()) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                vectorStore.remove(elements);
            }
        });
    } else {
        vectorStore.remove(elements);
    }
}
```

#### P1-3 残留兜底（升级 Redis 8 后执行一次即可）

由于 MySQL 已保存 float32 向量，**重建比重试更简单可靠**：在管理侧提供一次性 `rebuild`（`DEL key` → 遍历 `findVectors` 逐条 `VADD`），或启动时若"Redis 可用但元素数为 0 且库中有向量"自动重建。日常删除失败的元素记入补偿队列（内存 + 定期重试或下次启动重试）即可，不建议为它引入新表。

#### P2：日志与状态修正

1. `warnOnce` 只在首次日志打 `e.toString()`，丢掉堆栈（[L214-221](file:///D:/lzl/Documents/IdeaProjects/stuManager/src/main/java/com/kk/stumanager/modules/ai/vector/AiVectorStore.java#L214-L221)）→ 首次失败用 `log.warn(msg, e)` 打完整堆栈，之后按 5 分钟限流而非"永久静默"；成功时重置 `warned`。
2. `push()` 的返回值必须被使用，否则 `embedding_status=1` + `vector_id` 与事实不符：

```java
int pushed = 0;
for (int i = 0; i < chunks.size(); i++) {
    // 本地向量照旧入库，保证降级可用
    chunkMapper.updateEmbedding(chunk.getId(), AiVectors.toBytes(vector), element, 1);
    if (vectorStore.push(element, vector)) {
        pushed++;
    }
}
if (pushed < chunks.size()) {
    warning = (pushed == 0
            ? "Redis 向量写入失败，已降级为本地余弦检索"
            : "部分向量写入 Redis 失败，检索可能降级")
            + "（本地向量已入库，功能可用）";
}
```

这样前端文档列表能直接看到降级原因，而不是 `warning=null`。

---

## 3. 问题二：`SectionSprmUncompressor` INFO 日志

### 3.1 触发链路

```
知识库上传 .doc
  └─ AiKnowledgeServiceImpl#upload → AiDocumentExtractor#docText
       └─ new HWPFDocument(bytes) / new WordExtractor(document).getText()
            └─ HWPF 解析 SEP（节属性 grpprl）
                 └─ SectionSprmUncompressor.unCompressSEPOperation → default 分支
                      LOG.atInfo().log("Unsupported Sprm operation: 50 (0x32)")
```

代码位置：[AiDocumentExtractor.java L159-172](file:///D:/lzl/Documents/IdeaProjects/stuManager/src/main/java/com/kk/stumanager/modules/ai/support/AiDocumentExtractor.java#L159-L172)；依赖版本 [pom.xml L75-81](file:///D:/lzl/Documents/IdeaProjects/stuManager/pom.xml#L75-L81)（POI `poi-scratchpad 5.2.5`，与 EasyExcel 传递版本对齐）。

### 3.2 `0x32` 是什么

`0x32`（十进制 50，完整 sprm 码 `0x5032`）是 `sprmSClm`，属于 **节属性（Section Property，SGC=4）**，表示该节使用的**文档网格模式**（Microsoft [MS-DOC] Section Properties）。它只影响版面布局，与正文文本无关。

POI 5.2.5 的 `SectionSprmUncompressor` 的 `switch` 实现了 `0x00`–`0x31`、`0x33` 等，**唯独没有 `0x32`**；未实现的操作统一走：

```java
default:
    LOG.atInfo().log("Unsupported Sprm operation: {} ({})", box(operation), byteToHex(operation));
    break;
```

即：**INFO 级、无异常、直接忽略并继续解析**。不是 WARN/ERROR，也没有堆栈。

### 3.3 影响判定

- 不影响文本抽取：解析失败会抛异常并转成 `BusinessException("Word(.doc) 解析失败…")`，日志中不存在该异常；
- 实际证据：两次 INFO 之后，对应文档均处理完成（`docId=4`、`docId=5`，`chunks=5`，`warning=null`）；
- 即使 `sprmSClm` 被忽略，`SectionProperties` 也只是少了"文档网格"字段，本项目只用 `getText()`，不读取分节排版。

### 3.4 是否需要加兼容处理

**不需要。** 理由：

1. 业务不消费 `SectionProperties`，补全该字段没有收益；
2. POI 内部类 `final`、方法 `static`、标注 `@Internal`，不适合改写/继承；
3. 该日志只影响日志整洁度，不影响正确性。

建议只做日志降噪（P2）：

```yaml
logging:
  level:
    org.apache.poi.hwpf.sprm: WARN
```

若后续要彻底规避 HWPF 的历史问题，可评估 `.doc → .docx` 转换或升级 POI，但属于独立技术债，优先级低于 Redis 版本问题。建议补一个带分节网格设置的 `.doc` 样本做回归，确保"日志模型变化"不会演变为解析失败。

---

## 4. AI 模块依赖交互全景与潜在问题

### 4.1 组件交互

| 组件 | 版本/来源 | 职责 | 当前风险 |
|---|---|---|---|
| Redis（Lettuce） | 6.2.13（dev 共享实例） | Sa-Token、业务缓存、限流 | 与 AI 向量所需的 Redis 8 能力不匹配（P0） |
| Jedis Pool | 3s 连接/读超时 | `VADD/VSIM/VREM` | 无能力门禁、失败后永久静默、删除非原子（P0/P1） |
| MySQL | 8.0 | 文档/分块、float32 向量兜底 | 本地余弦 3000 块上限（P2） |
| Embedding Client | JDK 17 `HttpClient` | 调 OpenAI 兼容 `/embeddings` | 同步调用、无重试；模型/维度切换无隔离（P1/P2） |
| POI HWPF | 5.2.5 | `.doc` 文本抽取 | 已废弃 API；INFO 噪声，无功能影响（P2） |
| EasyExcel | 4.0.3 | xlsx/xls | POI 版本被刻意锁在 5.2.5，升级时需回归（P3） |
| PDFBox | 3.0.5 | PDF 文字层 | 扫描件无文字层，已有明确提示（可接受） |
| Reactor Netty / Lettuce | Boot 4 默认 | Redis 连接 | Windows 上 `TCP_KEEPCOUNT/KEEPIDLE/KEEPINTERVAL` 不支持，仅 WARN 噪声（P3） |

### 4.2 排查出的其他问题

| 编号 | 问题 | 位置 | 说明 | 优先级 |
|---|---|---|---|---|
| A1 | 向量写入失败被静默 | [L222-225](file:///D:/lzl/Documents/IdeaProjects/stuManager/src/main/java/com/kk/stumanager/modules/ai/service/impl/AiKnowledgeServiceImpl.java#L222-L225) | `push()` 返回值被丢弃，文档仍标记 `embedding_status=1`、`warning=null` | P0 |
| A2 | 能力探测不参与业务决策 | [AiVectorStore L159-169](file:///D:/lzl/Documents/IdeaProjects/stuManager/src/main/java/com/kk/stumanager/modules/ai/vector/AiVectorStore.java#L159-L169) | `probe()` 只在健康接口使用；业务路径仍逐次尝试失败命令 | P1 |
| A3 | `warnOnce` 全局粘滞且丢堆栈 | [L214-221](file:///D:/lzl/Documents/IdeaProjects/stuManager/src/main/java/com/kk/stumanager/modules/ai/vector/AiVectorStore.java#L214-L221) | 首次失败后永久 DEBUG；恢复/再次失败无感知 | P1 |
| A4 | 向量维度被 Key 锁死 | Redis Vector Set 语义 | 首个 `VADD` 决定维度；更换 Embedding 模型（1024→768 等）后所有写入失败，且只在日志里体现 | P1 |
| A5 | 删除时机早于事务提交 | [L284-301](file:///D:/lzl/Documents/IdeaProjects/stuManager/src/main/java/com/kk/stumanager/modules/ai/service/impl/AiKnowledgeServiceImpl.java#L284-L301) | 提交失败 → 向量已删、库仍在，形成召回缺口 | P1 |
| A6 | 删除循环非原子 | [L117-123](file:///D:/lzl/Documents/IdeaProjects/stuManager/src/main/java/com/kk/stumanager/modules/ai/vector/AiVectorStore.java#L117-L123) | 首个异常即中止，剩余元素漏删 | P1 |
| A7 | 本地余弦扫描上限/顺序 | [L397-420](file:///D:/lzl/Documents/IdeaProjects/stuManager/src/main/java/com/kk/stumanager/modules/ai/service/impl/AiKnowledgeServiceImpl.java#L397-L420) + Mapper `ORDER BY id ASC` | 超过 3000 块后只扫最早的块，新文档检索不到 | P2 |
| A8 | 文档/配置口径冲突 | `docs/16-功能流程与测试清单.md`、`docs/redis8-db-optimization` | 一处写"Redis ≥ 6.2"，一处写"不把 Redis 当向量库"，而代码要求 Redis 8 | P2 |
| A9 | 健康检查每次真实建连 | [AiKnowledgeController L83-92](file:///D:/lzl/Documents/IdeaProjects/stuManager/src/main/java/com/kk/stumanager/modules/ai/controller/AiKnowledgeController.java#L83-L92) | Redis 不可达时健康页最多等 3s；建议缓存探测结果 | P2 |
| A10 | Netty 通道选项噪声 | 日志 L456-459、L525-530 | Windows NIO 不支持 TCP keepalive 细分选项；Lettuce 连接时打印 WARN | P3 |

> 说明：A10 出现在 AI 接口与启动阶段，属 Netty/Lettuce 在 Windows 下的已知噪声，不影响连接与功能，不建议为它改依赖版本。

---

## 5. 修复优先级与实施顺序

| 优先级 | 动作 | 涉及文件 | 验证方式 |
|---|---|---|---|
| **P0** | 未升级 Redis 8 前设 `app.ai.vector.enabled=false`（或环境变量），先止血 | `application-dev.yml` | 日志不再出现 VREM/VSIM WARN；上传/删除/对话正常 |
| **P0** | `AiVectorStore` 增加能力门禁 + 失败冷却，所有命令先探测 | `AiVectorStore.java` | 6.2 实例上 `remove` 不再建连/报错；8.x 上功能不变 |
| **P0** | `push()` 返回值用于文档 `warning`/状态，禁止"未写入却标成功" | `AiKnowledgeServiceImpl.java` | 文档列表显示降级原因；DB 状态与 Redis 事实一致 |
| **P1** | `remove()` 逐元素容错 + 返回成功数 + 失败记录 | `AiVectorStore.java` | 多块删除时单块失败不影响其余 |
| **P1** | 向量清理改到 `afterCommit` | `AiKnowledgeServiceImpl.java` | 模拟提交失败，库保留且向量仍可检索 |
| **P1** | 维度/模型变更保护：换模型时先 `DEL key` 重建，或按 `model:dim` 分 Key | `AiVectorStore`/配置 | 换 768 维模型后检索仍正常 |
| **P2** | 残留补偿：升级后一次性 rebuild；删除失败队列定期重试 | 管理侧任务 | Redis 元素数与库中活跃块数一致 |
| **P2** | POI 日志降噪 + `.doc` 回归样本 | `application.yml`、测试 | 日志干净，解析结果不变 |
| **P2** | 健康探测缓存；本地余弦上限策略调整；文档口径统一 | Controller/Service/docs | 健康页响应 < 100ms；>3000 块场景可召回新文档 |

建议顺序：**先 P0-1 止血 → P0 代码修复 → P1 一致性修复 → 升级 Redis 8 并 rebuild → P2 降噪/文档**。在 Redis 8 未就绪期间，系统按现有三级降级可正常提供服务，不需要为 6.2 编写特例逻辑。

---

## 6. 验收用例

1. **Redis 6.2（降级路径）**
   - 上传 `.doc/.pdf/.xlsx` 成功，文档状态为成功且 `warning` 明确提示"降级为本地余弦"；
   - AI 对话可召回知识库内容；
   - 删除文档 200，日志无 WARN/ERROR，`vectorStore.remove` 不发生网络调用或仅一次探测；
   - `/ai/knowledge/health` 返回 `vectorReady=false`，且响应不因探测阻塞超过 1 次超时。
2. **Redis 8（正常路径，复用 `AiVectorStoreRedisTest`）**
   - `VADD → VSIM → VREM → VSIM`：写入命中、分数正确、删除后为空；
   - 删除文档后 `VSIM` 不再返回 `chunk:{id}`；
   - 换用不同维度向量：能明确报错并拒绝写入，而不是静默半成功。
3. **事务一致性**
   - 在 `delete()` 提交前注入异常：数据库仍有该文档，且其向量未被删除；
   - 正常提交后 Redis 元素被清理。
4. **`.doc` 解析**
   - 含文档网格设置的 `.doc` 解析出正文，INFO 日志按配置被抑制，不影响 `chunks` 数量。

---

## 7. 代码位置索引

| 主题 | 位置 |
|---|---|
| VADD/VSIM/VREM 命令定义 | [AiVectorStore.java L47-50](file:///D:/lzl/Documents/IdeaProjects/stuManager/src/main/java/com/kk/stumanager/modules/ai/vector/AiVectorStore.java#L47-L50) |
| 写入 / 删除 / 检索 / 探测 | [AiVectorStore.java L86-169](file:///D:/lzl/Documents/IdeaProjects/stuManager/src/main/java/com/kk/stumanager/modules/ai/vector/AiVectorStore.java#L86-L169) |
| `warnOnce` 日志策略 | [AiVectorStore.java L214-221](file:///D:/lzl/Documents/IdeaProjects/stuManager/src/main/java/com/kk/stumanager/modules/ai/vector/AiVectorStore.java#L214-L221) |
| 上传向量化与 push 调用 | [AiKnowledgeServiceImpl.java L211-235](file:///D:/lzl/Documents/IdeaProjects/stuManager/src/main/java/com/kk/stumanager/modules/ai/service/impl/AiKnowledgeServiceImpl.java#L211-L235) |
| 删除流程 | [AiKnowledgeServiceImpl.java L283-301](file:///D:/lzl/Documents/IdeaProjects/stuManager/src/main/java/com/kk/stumanager/modules/ai/service/impl/AiKnowledgeServiceImpl.java#L283-L301) |
| 三级检索降级 | [AiKnowledgeServiceImpl.java L307-337](file:///D:/lzl/Documents/IdeaProjects/stuManager/src/main/java/com/kk/stumanager/modules/ai/service/impl/AiKnowledgeServiceImpl.java#L307-L337) |
| 本地余弦与 3000 上限 | [AiKnowledgeServiceImpl.java L397-420](file:///D:/lzl/Documents/IdeaProjects/stuManager/src/main/java/com/kk/stumanager/modules/ai/service/impl/AiKnowledgeServiceImpl.java#L397-L420) |
| 删除态过滤 SQL | [AiKnowledgeChunkMapper.xml L20-33](file:///D:/lzl/Documents/IdeaProjects/stuManager/src/main/resources/mapper/ai/AiKnowledgeChunkMapper.xml#L20-L33) |
| `.doc` 抽取 | [AiDocumentExtractor.java L159-172](file:///D:/lzl/Documents/IdeaProjects/stuManager/src/main/java/com/kk/stumanager/modules/ai/support/AiDocumentExtractor.java#L159-L172) |
| 健康探测接口 | [AiKnowledgeController.java L83-92](file:///D:/lzl/Documents/IdeaProjects/stuManager/src/main/java/com/kk/stumanager/modules/ai/controller/AiKnowledgeController.java#L83-L92) |
| Redis/向量配置 | [application.yml L13-21、L103-107](file:///D:/lzl/Documents/IdeaProjects/stuManager/src/main/resources/application.yml#L13-L21) |
| POI 版本 | [pom.xml L75-81](file:///D:/lzl/Documents/IdeaProjects/stuManager/pom.xml#L75-L81) |

---

## 附：引用的规范

- Microsoft [MS-DOC] Section Properties：`sprmSClm (0x5032)`，低 12 位 `0x32`，表示节使用的文档网格模式。
- Redis 8.0 Vector Set 命令：`VADD` / `VREM` / `VSIM` / `VDIM` / `VEMB` 等仅在 Redis 8.0+ 提供。
