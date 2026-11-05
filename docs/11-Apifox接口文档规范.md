# 11 · Apifox 接口文档规范与目录结构

> 适用范围：`modules` 及与之配套的
> `dto/*Create.java`（请求体）、`dto/*Query.java`（查询条件）、`vo/*VO.java`（响应模型）。
>
> 目标：让 **Apifox Helper（IDEA 插件）** 能把 Javadoc 直接解析成「目录 / 接口名 / 参数说明 / 响应模型字段说明」，
> 做到 **代码即文档**——改代码时顺手改注释，Apifox 里点一下「重新解析」即可同步，不需要手工维护接口文档。

---

## 一、解析总览：Javadoc 的哪一部分会出现在 Apifox 哪里

| Java 位置 | Apifox 中的位置 | 解析方式 |
|---|---|---|
| 类级 Javadoc（**整条只有一行**） | 接口的**目录**（单级名） | 官方 demo 机制：第一行 → 自动建目录 |
| ~~类级 Javadoc 中的 `@module`~~ | **已停用**：与首行目录冲突，实测会让插件每个类弹一次「选择模块」对话框 | —— |
| 方法级 Javadoc **第一行** | **接口名称** | 动宾短语，例如「分页查询学生档案」 |
| 方法级 Javadoc 其余正文 | 接口**说明**（补充段落） | 保留段落；**权限信息不放这里**，用方法上方 `// 权限：…` 行注释（插件不读 `//`） |
| `@param` | 参数（路径/查询/表单/请求体）的**说明** | 按方法签名里的参数种类归类 |
| `@return` | 接口**返回说明** | 业务含义 + 失败码 |
| DTO/VO 字段的 `/** */` | 数据模型（Schema）的**字段说明** | 只解析 Javadoc，**不解析 `//` 行注释** |
| `@Deprecated` / `@deprecated` | 接口的**已废弃**标记 | 标签直取 |
| `@ignore` | 让插件**跳过**该模型/字段（easy-api 标签） | 标签直取，见 2.5 |

**关键结论：字段说明必须写在 `/** */` 里，写成 `// xxx` Apifox 一律看不到。**

---

## 二、编写规范（照着写就不会错）

### 2.1 类级 Javadoc（2025 版整改：只留一行）

```java
/** 字典类型 */
@Slf4j
@RestController
@RequestMapping("/system/dict/type")
public class SysDictTypeController { ... }
```

规则（对齐 Apifox Helper 官方示例——demo 里类注释就是一行）：
1. **类注释只写一行，内容 = 单级目录名**（如「字典类型」「用户管理」）。这是官方 demo 的目录机制：第一行 → Apifox 自动建目录。
2. **不要写 `@module`**：它与首行目录抢「模块归属」，实测会让插件**反复弹「选择模块」对话框**（每个类弹一次）。
3. **目录名不要用 `/` 分层**（如 `系统维护/字典管理/字典类型`）：目录名里的斜杠会被当成名字的一部分，不会自动嵌套。需要层级就在导入后把目录拖到父目录下（一次性）。
4. 类注释里**不要**再写业务说明段落——它会干扰插件的目录/标题解析；这类信息放本文件第五章的目录表里。
5. 第一行**不要**写「XXX控制器」之类的类名。
5. **不要用任何 HTML 标签**（`<p>`/`<ul>`/`<li>`/`<br>`/`<pre>`）：Apifox 按纯文本渲染，标签会原样显示成噪音。
   分段直接用**空注释行**（` *`），列表用 `- ` 开头（Markdown 项目符号）。
6. API 相关的 Javadoc（Controller/DTO/VO/Query）里**不要写 HTML 实体**（`&lt;`/`&gt;`/`&amp;`）：
   需要表达泛型就写「Long 列表」「Result 泛型」这类自然语言，别让 Apifox 显示成 `List&lt;Long&gt;`。
   （`common/*`、Mapper、Service 内部的教学注释不受此限，那里保留 `&lt;` 转义是为了 `mvn javadoc` 能正常解析。）

### 2.2 方法级 Javadoc

```java
/**
 * 分页查询字典类型                                  <-- 第一行：动宾式接口名（≤15 汉字）
 *
 * 权限要求：需登录且拥有 system:dict:list 权限。      <-- 权限段落（本项目约定，保留）
 *
 * @param query 查询条件：keyword（可空，类型编码/名称模糊匹配）、pageNum（可空，默认 1）、
 *              pageSize（可空，默认 10，上限 100）
 * @param request HTTP 请求对象，不写 @param（见 2.5）
 * @return 统一返回体，data 为分页结果：total=总条数，records=当前页 `SysDictTypeVO` 列表
 */
@SaCheckPermission("system:dict:list")
@GetMapping("/page")
public Result<PageResult<SysDictTypeVO>> page(@ModelAttribute SysDictTypeQuery query, HttpServletRequest request) {
```

规则：
1. **第一行必须是动宾短语且 ≤ 15 个汉字**，禁止「用户接口」「字典类型分页」这类名词短语，禁止把括号说明/`★`/「第 X 课」/URL 塞进第一行——那些信息下沉到描述段落。推荐动词：查询 / 新建 / 编辑 / 删除 / 提交 / 审批 / 发布 / 导入 / 导出 / 计算 / 锁定 / 启用 / 公示。
2. **每一个方法参数都要有同名 `@param`**（`HttpServletRequest` / `HttpServletResponse` 除外），并在说明里点明参数种类：
   - 路径变量 → `（路径参数，必填，取值 ≥1）`
   - 查询对象 → `（查询参数，@ModelAttribute，字段见 XxxQuery）`
   - `@RequestParam` → `（查询参数，可空，默认 …）`
   - `@RequestBody` → `（JSON 请求体，@Valid 校验）` + 逐字段说明
3. `@return` 不能写「返回结果」这种废话，必须写清：**data 里是什么**（VO 名 / 新 ID / 分页 `{total, records}` / 恒为 null）+ **业务失败码**。下载类接口写明「文件流写入 HttpServletResponse，无统一返回体，data 恒为 null」+ 文件名。
4. 失败码以 `com.kk.stumanager.common.result.ErrorCode` 与 Service 实际抛出的 `BusinessException` 为准：**不存在 → 404，越权/数据范围外 → 403，状态机不允许/参数非法 → 400**。
5. **不要写 `@apiNote`**（2025 版整改）：里面的 `GET /xxx/page` 路径由 `@RequestMapping` + `@GetMapping` 自动推导，属冗余；权限信息已写在描述段落的「权限要求」里。插件也不渲染这个标签，只会增加噪音。
6. 接口下线不要直接删：先加 `@Deprecated` + Javadoc `@deprecated 原因，替代接口：…`。

### 2.3 DTO / VO 字段

每个字段上方都要有一行 `/** */`，**长度目标 ≤ 50 字**，只写「业务含义 + 枚举取值 + 必要标记」：

```java
/** 学籍状态：0在读 1休学 2复学 3转学 4退学 */
private Integer status;

/** 学院名称。联表带出，未关联时为 null */
private String collegeName;

/** 身份证号。已脱敏：前4后4 */
private String idCard;
```

- 枚举值**必须去实体/枚举类/`db/init-full.sql` 的 `sys_dict_data` 里核对**，不能凭印象写，**一个取值都不能少**（这是 Apifox 里最有价值的信息；为保住枚举，个别字段可以超过 50 字）。
- **不要写**：SQL/XML 片段、表名列名（`来自 stu_student.status`）、`不会为 null`、`DB 默认 0`、`applyScope`/`setDeleted(0)` 这类实现细节、教学标记（「第 X 课」）——它们对 API 使用者没有价值，只会让 Apifox 的模型表格变长变乱。
- 时间字段写清格式：`格式 yyyy-MM-dd HH:mm:ss（LocalDateTime，ISO-8601）`；纯日期 `yyyy-MM-dd`。
- 类级 Javadoc 第一行也改成纯模型名（如「系统用户响应模型」），业务说明放后面段落。
- VO 不要加 `@module`。

**实体（Entity）也要守同样的规则——只要它会被当响应模型返回**（即 Controller 里出现 `Result<XxxEntity>`）：
这类实体的字段会直接进 Apifox 数据模型，所以字段注释同样是「≤50 字 + 不写列名/SQL + 留枚举」，
且**每个字段都必须有 `/** */`（行尾 `//` 不算）**。当前被当响应模型的实体有 8 个：

`AssessRecord`、`EduCollege`、`SysConfig`、`SysDictData`、`SysDictType`、`SysMessage`、`SysOperLog`、`SysUser`

（实体类级注释里写一行 `对应表：sys_xxx` 是允许且推荐的——实体本身就是表模型；受限的只是字段注释。）
`tools/check-api-javadoc.ps1` 的第 9 项体检会自动扫出这些实体并检查注释覆盖率，新增 `Result<实体>` 接口时不用手工维护名单。

### 2.4 内部字段（数据权限 / 分页）

`XxxQuery` 里的这些字段**前端不传、由 Service 填充**，注释写成**固定短句 + `@ignore`**（让 Apifox 数据模型干净）：

| 字段 | 注释约定（`@ignore` 另起一行） |
|---|---|
| `offset` | `内部字段（前端勿传，Service 填充）：偏移量` |
| `userId` | `内部字段（前端勿传，Service 填充）：学生本人范围` |
| `collegeId` | `内部字段（前端勿传，Service 填充）：本院范围` |
| `classIds` | `内部字段（前端勿传，Service 填充）：本班范围` |
| `deleted` | `内部字段（前端勿传，Service 填充）：逻辑删除` |
| `publishedOnly` / `publicizedOnly` | `内部字段（前端勿传，Service 填充）：可见性过滤` |
| `filterCollegeId` / `filterClassId` | `前端筛选条件（不会被数据范围覆盖）` —— **不加 `@ignore`**（前端真用） |

**长度取舍**：内部字段带固定前缀后约 30~40 字属正常；含**全量字典码值**的字段（如 `fund_type` 五值）允许到 ~100 字——**枚举取值永远优先于字数**。

> 坑位提醒：**空的数据范围必须落成不可能值（`-1L` / `[-1L]`），绝不能“不拼条件”**，
> 否则会退化成“查全部”（见 `docs/04-踩坑记录.md` #22 / #28）。

### 2.5 哪些类该加 `@ignore`（别搞反）

| 类 | 加 `@ignore`？ | 原因 |
|---|---|---|
| EasyExcel **行模型**：`*Import`（读 Excel 的行）、`*Export`（写 Excel 的行） | ✅ 加 | 它们是文件的行结构，不是接口请求/响应模型，出现在「数据模型」里纯属噪音 |
| 导入**结果**：`*ImportResult`（如 `StuStudentImportResult`、`AssessImportResult`） | ❌ **不加** | 它是 `POST /xxx/import` 的**响应体**（`Result<XxxImportResult>`），忽略后该接口的 data 模型会解析不出来 |
| 实体（Entity）被当响应元素用时（如 `AssessRecord` 用于 `/assess/record/panel`） | ❌ 不加 | 它是真实响应模型，只是注释里不该写表名列名 |

### 2.5 不写 `@param` 的参数

`jakarta.servlet.http.HttpServletRequest` / `HttpServletResponse`（仅用于取 IP、写文件流）**不写 `@param`**，
但需要在 Apifox Helper 里把它们加入「忽略参数类型」，否则会被当成接口参数（见第四章配置）。

---

## 三、统一返回体约定（Apifox 里作为公共响应结构维护）

```
Result<T>        { code: Integer, msg: String, data: T }
PageResult<T>    { total: Long, records: T[] }
```

| code | 含义 | 触发场景 |
|---|---|---|
| 200 | 成功 | 正常返回 |
| 400 | 参数错误 | `@Valid` 校验失败、状态机不允许、字典值非法、`BusinessException(ErrorCode.BAD_REQUEST)` |
| 401 | 未登录/登录过期 | 未携带有效 Sa-Token Cookie |
| 403 | 无权限 | 缺 `@SaCheckPermission` 权限码、数据范围越界 |
| 404 | 资源不存在 | 主键查不到、软删后访问 |
| 500 | 系统异常 | 未捕获异常（`GlobalExceptionHandler` 兜底） |

---

## 四、Apifox Helper 配置（IDEA 插件）

1. 安装插件：`Apifox Helper`，登录后绑定项目。
2. **项目设置 → 忽略参数类型**：加入
   - `jakarta.servlet.http.HttpServletRequest`
   - `jakarta.servlet.http.HttpServletResponse`
3. **目录生成规则**：选择「使用类注释第一行作为目录」，分隔符 `/`。
4. **数据模型**：勾选「解析字段 Javadoc」，字段名用 Java 字段名，类型自动映射（`LocalDateTime` → `string`）。
5. 本项目 REST 层未使用 Swagger/OpenAPI 注解（`@Tag` / `@Operation` / `@Schema`），全部依赖 Javadoc；
   `@ModelAttribute` 是 Boot 4 下替代已移除的 `@ParameterObject` 的写法，插件会按字段展开为 query 参数。
6. 路径参数、query 参数若需下限校验，可在 Apifox 里补「最小值 1」；代码侧只在个别接口加了 `@Min`。

---

## 五、Apifox 目录结构（2025 版整改：单级目录名，22 个目录 / 22 个 Controller / 183 个接口）

目录名 = 类注释那一行（单级，无 `/`）。原「系统维护/…」等父级前缀已去除；
导入后如需层级，在 Apifox 里把目录**拖到父目录下**即可（学院/专业/班级管理 3 个拖到「系统维护」下）。

| Apifox 目录（= 类注释） | Controller | 基础路径 | 接口数 |
|---|---|---|---|
| 认证 | `AuthController` | `/auth` | 4 |
| 用户管理 | `SysUserController` | `/system` | 10 |
| 角色管理 | `SysRoleController` | `/system/role` | 6 |
| 菜单权限 | `SysMenuController` | `/system/menu` | 3 |
| 字典类型 | `SysDictTypeController` | `/system/dict/type` | 5 |
| 字典数据 | `SysDictDataController` | `/system/dict/data` | 6 |
| 参数管理 | `SysConfigController` | `/system/config` | 6 |
| 站内消息 | `SysMessageController` | `/system/message` | 4 |
| 日志管理 | `SysOperLogController` | `/system/operlog` | 1 |
| 学院管理 | `EduCollegeController` | `/edu/college` | 7 |
| 专业管理 | `EduMajorController` | `/edu/major` | 6 |
| 班级管理 | `EduClassController` | `/edu/class` | 11 |
| 学生档案 | `StuStudentController` | `/student` | 10 |
| 请假申请 | `LeaveApplyController` | `/leave` | 4 |
| 违纪事件 | `DiscController` | `/disc` | 10 |
| 资助项目 | `AidController` | `/aid` | 12 |
| 党团档案 | `PartyController` | `/party` | 7 |
| 测评方案 | `AssessController` | `/assess` | 17 |
| 奖项管理 | `AwardController` | `/award` | 14 |
| 突发事件 | `CrisisController` | `/crisis` | 8 |
| 活动管理 | `ActivityController` | `/activity` | 11 |
| 社团与学生会 | `OrgController` | `/org` | 21 |

> 原父级归属（备查）：认证/用户/角色/菜单/字典/参数/站内消息/日志/学院/专业/班级管理 → 「系统维护」；
> 学生档案、请假、违纪、资助、党团、测评、评奖、危机、活动、社团 → 各自的业务域一级目录。

导入后的自查：Apifox 左侧应出现 **22 个目录**，接口总数 **183**（与 docs/12 头部口径一致，
活动管理/社团与学生会分别于第 32/35 课加入）；
随机点开「学生档案 → 分页查询学生档案」，应看到 `filterCollegeId`/`filterClassId` 说明；
`offset`/`userId`/`classIds` 等内部字段带 `@ignore`，不应出现在参数表里。

---

## 六、新增/修改接口时的维护清单

1. 类注释是否只有一行、且内容 = 单级目录名（无 `@module`、无 `/`）？
2. **方法首行是不是「纯动宾短语」且 ≤ 15 个汉字**？括号说明、`★`、教学标记（「第 X 课」）、数据范围长串，全部挪到首行后的描述段落。
3. 每个参数是否有 `@param`（含参数种类、必填/可空、取值范围）？
4. `@return` 是否写明 data 内容与失败码（404/403/400 别写反）？
5. **字段注释是否 ≤ 50 字（内部字段 ≤ 30 字）**？只留「业务含义 + 枚举取值 + 标记」，**不要写** SQL/XML 片段、表名列名、`不会为 null`、`DB 默认 x`、`applyScope` 这类后端实现细节。
6. 新增/改名 DTO、VO 字段后，是否补了 `/** */` 字段说明（`//` 不算）？
7. 内部字段是否写成固定短句「内部字段（前端勿传，Service 填充）：…」并加 `@ignore`？
8. EasyExcel 行模型（`*Import` / `*Export` / `*ImportResult`）是否在类级 Javadoc 加了 `@ignore`（避免污染「数据模型」树）？
9. 枚举值是否回 `db/init-full.sql` / 枚举类核对过？枚举取值**一个都不能少**（这是 Apifox 里最有价值的信息）。
10. 无法确证的地方写 `// TODO: [待确认]`，**不要编**。
11. 改完执行 `mvn -q compile` + `tools/check-api-javadoc.ps1`，Apifox 里点「重新解析项目」。

---

## 七、遗留待确认（写进代码的 TODO）

1. `CrisisController#stats`：`dateFrom` / `dateTo` 的边界（是否含当日）与「只传其一」时的行为需与前端固化。
2. Apifox Helper「忽略参数类型」必须包含 `HttpServletRequest` / `HttpServletResponse`，否则 `options`、`checkImport`、`export` 等接口会把 request/response 误列为参数。
3. `XxxQuery` 的内部字段（`offset`/`userId`/`collegeId`/`classIds`）在 Apifox 中**仍会显示为 query 参数**（`@ModelAttribute` 会展开全部字段），
   目前用注释标注「前端勿传」；若要彻底隐藏，需加 `@Schema(hidden = true)`（引入 Swagger 注解）或改用专用 DTO——**属语义改动，暂未做**。
4. 下载类接口（返回 `void`）按要求使用了 `@return` 标签：`javac` 无影响，但 `mvn javadoc`（doclint）会告警；若后续开启 `failOnWarnings`，需把这几处改为正文段落。

### 7.1 本轮注释规范化过程中发现的其他问题（已修/待决策）

| 问题 | 状态 |
|---|---|
| `StudentManage.vue` 学院下拉绑定 `collegeId`（数据范围字段），被 `applyScope` 覆盖 → dean/书记/辅导员**学院筛选静默失效** | **已修**：改用 `filterCollegeId`，导出同步补 `filterCollegeId/filterClassId` |
| 学院/专业/班级/学生四个 Service 恒定 `setDeleted(0)`，但注释称「回收站视图显式传 deleted=1」 | **已修**：注释改为如实描述（这些模块无回收站入口，仅用户管理有） |
| 三个 options 接口 `setPageSize(500)`，被 Service 上限收敛为 100，文档写「最多 500 条」 | **已修文档**（改 100）；**已修代码（班级下拉）**：`/edu/class/options` 改用专用全量查询（`EduClassMapper#findAllOptions`，不分页、无 LIMIT、无条数上限），前端班级 `el-select` 用 `filterable` 做本地模糊匹配；学院/用户 options 仍走分页（100 条上限），本次需求范围外未改 |
| `sys_dict_data` 的 gender 为 男`0`/女`1`，与 `stu_student.gender`（0未知/1男/2女）及前端 `GENDER_MAP` 冲突 | **已修**：`lesson31-gender-dict-fix.sql` 已执行（未知=0/男=1/女=2），`init.sql` 同步修正 |
| `phone` 全项目未脱敏（仅 `StuStudentVO.idCard` 做了保留前4后4） | **已修**：新增 `common/utils/MaskUtils`（`maskPhone` 前3后4 / `maskIdCard` 前4后4 / `isMasked` 写路径防污）。学生列表+详情、用户 `SysUserVO` 全部脱敏；**花名册导出按业务需要保留明文**（授权下载，辅导员要能联系学生） |
| `AidDifficultyApplyQuery` 复用于「进行中申请去重」时必须显式 `setOffset(0L)`，否则 `LIMIT null` 触发 SQL 语法错 | 当前调用点已 `setOffset(0L)`；属脆弱写法，建议后续抽出统一分页助手 |
| `AidApplicationVO.remark` 库列存在但无任何写入路径（恒 null）；`AidFundItemQuery.deleted` 字段已不参与 SQL | 已知，字段保留待定 |

---

## 八、两条同步通道 & 插件配置（重要）

Apifox Helper 有**两条**把代码变成 Apifox 文档的通路，能力完全不同，**别混用**：

| 你关心的 | 插件通道：右键 → Upload to Apifox | OpenAPI 通道：导出 OpenAPI 再导入 |
|---|---|---|
| 目录 | ✅ **类注释第一行**（`系统维护/专业管理`）+ `@module` | ❌ OpenAPI 规范里没有「目录」，只有 `tags` → 不带 `@Tag` 时**全部堆在根目录** |
| 接口标题 | ✅ 方法注释第一行 | ⚠️ 取 `summary`，Javadoc 里的首行不一定被塞进 summary |
| 数据模型名 | ✅ 按类名生成（一般就是 `StuStudentVO`） | ⚠️ 泛型嵌套会被拼成 `ResultPageResultStuStudentVO` 这类长名 |
| 数据模型内容 | 同左（都是解析 Javadoc 字段注释） | 同左 |

**结论：本项目走「插件通道」**（右键模块/Controller → Upload to Apifox）。
如果一定要走 OpenAPI 通道，就必须补 `@Tag` / `@Operation(summary=…)` / `@Schema(name=…)` 这些标准注解——那是另一套做法，不要半途混用，否则会出现「有接口没目录」「同名接口互相覆盖」的问题。

### 8.1 插件设置清单（按官方文档 + 本项目需要）

| 设置项 | 怎么设 | 解决什么 |
|---|---|---|
| 忽略参数类型 | 加 `jakarta.servlet.http.HttpServletRequest`、`HttpServletResponse` | `options` / `checkImport` / `export` 不会把 request/response 当参数 |
| 目录选择方式 | 右键 → Upload to Apifox → **弹窗里选项目或目录** | 官方已废弃「输入文字指定目录」，旧方式会产生空目录或同名接口消失 |
| 数据模型位置 | 不用配 | 自动进「数据模型根目录」 |
| 接口名称来源 | 确认为「方法注释第一行」 | 若设成了「类注释+方法注释」，标题就会变成「系统维护/专业管理-分页查询…」这种又长又复杂的串 |
| 中文乱码 | 「更多设置项」→ Common → charset 逐个试 | 官方 FAQ：IDEA 控制台项目名乱码同因 |
| 令牌测试/上传超时 | IDEA 设为**无代理** | 官方 FAQ：代理导致「网络连接超时」 |
| 重新同步 | 选择**覆盖** Apifox 中的接口名/描述 | 否则改完注释后 Apifox 里还是旧的（长）标题 |

### 8.2 `@ignore`：让插件跳过某些模型/字段

`@ignore` 是插件内核 easy-api 的标签，写在 Javadoc 里即可：

```java
/**
 * EasyExcel 花名册导出行模型：不是接口请求/响应模型，不参与 API 文档
 * @ignore
 */
public class StuStudentExport { ... }

/**
 * 内部字段（前端勿传，Service 填充）：本院数据范围
 *
 * @ignore
 */
private Long collegeId;
```

用途：**清理 Apifox「数据模型」树**（EasyExcel 行模型 + 各 Query 的内部字段都属于噪音）。
若同步后发现 `@ignore` 未生效，退路有三：① 插件设置里按类名/字段名忽略；② 加 Swagger 的 `@Schema(hidden = true)`（需引入 `io.swagger.core.v3:swagger-annotations-jakarta`，纯注解无 UI）；③ 建一个专门的内部查询 DTO。

### 8.3 实录：两个导入故障与根因（2025 版整改）

| 症状 | 根因 | 修复 |
|---|---|---|
| 已配置过一次模块，**每个 Controller 上传时都弹一次「选择模块」对话框** | 类注释里同时存在「首行目录 + `@module` + 业务正文」三个候选，插件无法确定目录归属，只能逐类人工指定 | 类注释压成一行（只留目录名）、删除 `@module`、正文段落移出 Javadoc |
| **接口标题很长很复杂** | 接口名并非总取"第一行"；整段方法注释（含权限段落等）都可能被拼进标题 | 方法注释 = 首行动宾短语 + `@param`/`@return` 标签，正文段落移出；权限信息改放方法上方 `// 权限：…` 行注释（插件不读 `//`，信息保留在代码里） |

**教训：Apifox Helper 的注释公式是"极简"的——类注释一行、方法注释一行，剩下的交给 Spring 注解、校验注解和 `@param`/`@return`。往 Javadoc 里塞的每一段"额外内容"，都可能变成插件眼里的噪音。**
