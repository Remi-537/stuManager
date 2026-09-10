# 11 · Apifox 接口文档规范与目录结构

> 适用范围：`src/main/java/com/kk/stumanager/module/**/controller/*Controller.java` 及与之配套的
> `dto/*Create.java`（请求体）、`dto/*Query.java`（查询条件）、`vo/*VO.java`（响应模型）。
>
> 目标：让 **Apifox Helper（IDEA 插件）** 能把 Javadoc 直接解析成「目录 / 接口名 / 参数说明 / 响应模型字段说明」，
> 做到**代码即文档**——改代码时顺手改注释，Apifox 里点一下「重新解析」即可同步，不需要手工维护接口文档。

---

## 一、解析总览：Javadoc 的哪一部分会出现在 Apifox 哪里

| Java 位置 | Apifox 中的位置 | 解析方式 |
|---|---|---|
| 类级 Javadoc **第一行** | 接口的**目录**（支持 `父目录/子目录`） | 按 `/` 拆分多级目录 |
| 类级 Javadoc 中的 `@module` | 项目的**模块名** | 标签直取 |
| 方法级 Javadoc **第一行** | **接口名称** | 动宾短语，例如「分页查询学生档案」 |
| 方法级 Javadoc 正文 | 接口**说明**（支持补充段落） | 保留段落，`权限要求：…` 段落会显示 |
| `@param` | 参数（路径/查询/表单/请求体）的**说明** | 按方法签名里的参数种类归类 |
| `@return` | 接口**返回说明** | 业务含义 + 失败码 |
| DTO/VO 字段的 `/** */` | 数据模型（Schema）的**字段说明** | 只解析 Javadoc，**不解析 `//` 行注释** |
| `@apiNote` | 接口说明的补充（本项目的“接口速查行”） | 标签直取 |
| `@Deprecated` / `@deprecated` | 接口的**已废弃**标记 | 标签直取 |

**关键结论：字段说明必须写在 `/** */` 里，写成 `// xxx` Apifox 一律看不到。**

---

## 二、编写规范（照着写就不会错）

### 2.1 类级 Javadoc

```java
/**
 * 系统维护/字典管理/字典类型          <-- 第一行：Apifox 目录（父/子，可多级）
 *
 * @module 学工管理系统                <-- 模块名，本项目统一为「学工管理系统」
 *
 * 字典类型分页查询、详情、新增、修改、删除（删除前检查关联数据）。
 *                                     <-- 之后是业务说明段落
 */
@Slf4j
@RestController
@RequestMapping("/system/dict/type")
public class SysDictTypeController { ... }
```

规则：
1. 第一行只能是目录，**不要**再写「XXX控制器」之类的类名（目录里出现类名会显得很冗余）。
2. 目录名与 `sys_menu` 里的菜单父子关系保持一致（例如「系统维护/学院管理」），这样接口文档和系统菜单能对上。
3. `@module` 必写，值统一 `学工管理系统`。
4. 教学性注释（「第 X 课知识点」）**不要**放在 API 类/DTO 的 Javadoc 第一行；确需保留就放到业务说明之后的段落里。
5. **不要用任何 HTML 标签**（`<p>`/`<ul>`/`<li>`/`<br>`/`<pre>`）：Apifox 按纯文本渲染，标签会原样显示成噪音。
   分段直接用**空注释行**（` *`），列表用 `- ` 开头（Markdown 项目符号），代码/取值用 `{@code xxx}`。
6. API 相关的 Javadoc（Controller/DTO/VO/Query）里**不要写 HTML 实体**（`&lt;`/`&gt;`/`&amp;`）：
   需要表达泛型就写「Long 列表」「Result 泛型」这类自然语言，别让 Apifox 显示成 `List&lt;Long&gt;`。
   （`common/*`、Mapper、Service 内部的教学注释不受此限，那里保留 `&lt;` 转义是为了 `mvn javadoc` 能正常解析。）

### 2.2 方法级 Javadoc

```java
/**
 * 分页查询字典类型                                  <-- 第一行：动宾式接口名
 *
 * 权限要求：需登录且拥有 system:dict:list 权限。      <-- 权限段落（本项目约定，保留）
 *
 * @param query 查询条件：keyword（可空，类型编码/名称模糊匹配）、pageNum（可空，默认 1）、
 *              pageSize（可空，默认 10，上限 100）
 * @param request HTTP 请求对象，不写 @param（见 2.5）
 * @return 统一返回体，data 为分页结果：total=总条数，records=当前页 {@code SysDictTypeVO} 列表
 * @apiNote GET /system/dict/type/page（需登录且拥有 system:dict:list 权限）
 */
@SaCheckPermission("system:dict:list")
@GetMapping("/page")
public Result<PageResult<SysDictTypeVO>> page(@ModelAttribute SysDictTypeQuery query, HttpServletRequest request) {
```

规则：
1. **第一行必须是动宾短语**，禁止「用户接口」「字典类型分页」这类名词短语。推荐动词：查询 / 新建 / 编辑 / 删除 / 提交 / 审批 / 发布 / 导入 / 导出 / 计算 / 锁定 / 启用 / 公示。
2. **每一个方法参数都要有同名 `@param`**（`HttpServletRequest` / `HttpServletResponse` 除外），并在说明里点明参数种类：
   - 路径变量 → `（路径参数，必填，取值 ≥1）`
   - 查询对象 → `（查询参数，@ModelAttribute，字段见 XxxQuery）`
   - `@RequestParam` → `（查询参数，可空，默认 …）`
   - `@RequestBody` → `（JSON 请求体，@Valid 校验）` + 逐字段说明
3. `@return` 不能写「返回结果」这种废话，必须写清：**data 里是什么**（VO 名 / 新 ID / 分页 `{total, records}` / 恒为 null）+ **业务失败码**。下载类接口写明「文件流写入 HttpServletResponse，无统一返回体，data 恒为 null」+ 文件名。
4. 失败码以 `com.kk.stumanager.common.result.ErrorCode` 与 Service 实际抛出的 `BusinessException` 为准：**不存在 → 404，越权/数据范围外 → 403，状态机不允许/参数非法 → 400**。
5. 接口下线不要直接删：先加 `@Deprecated` + Javadoc `@deprecated 原因，替代接口：…`。

### 2.3 DTO / VO 字段

每个字段上方都要有一行 `/** */`，内容包含 **业务含义 + 取值范围/枚举 + 是否可空 + 数据来源**：

```java
/** 学籍状态：0在读 1休学 2复学 3转学 4退学（来自 stu_student.status，不会为 null） */
private Integer status;

/** 学院名称（联表查询填充：edu_college.college_name，未关联时为 null） */
private String collegeName;

/** 身份证号（已脱敏：保留前 6 位与后 4 位） */
private String idCard;
```

- 枚举值**必须去实体/枚举类/`db/init.sql` 的 `sys_dict_data` 里核对**，不能凭印象写。
- 时间字段写清格式：`格式 yyyy-MM-dd HH:mm:ss（LocalDateTime，ISO-8601）`；纯日期 `yyyy-MM-dd`。
- 类级 Javadoc 第一行也改成纯模型名（如「系统用户响应模型」），业务说明放 `<p>`。
- VO 不要加 `@module`。

### 2.4 内部字段（数据权限 / 分页）

`XxxQuery` 里的这些字段**前端不传、由 Service 填充**，必须在注释里写清楚，避免前端误传：

| 字段 | 注释约定 |
|---|---|
| `offset` | `内部字段：前端勿传，Service 内部填充——LIMIT 偏移量 = (pageNum-1)*pageSize` |
| `userId` | `内部字段：前端勿传，Service 内部填充——学生本人数据范围` |
| `collegeId` | `内部字段：前端勿传，Service 内部填充——学院数据范围（dean/secretary 本院）` |
| `classIds` | `内部字段：前端勿传，Service 内部填充——班级数据范围（counselor 本班）` |
| `publishedOnly` / `publicizedOnly` | `内部字段：前端勿传，Service 内部填充——学生可见性过滤` |
| `filterCollegeId` / `filterClassId` | `前端筛选条件（不会被数据权限 applyScope 覆盖）` |

> 坑位提醒：**空的数据范围必须落成不可能值（`-1L` / `[-1L]`），绝不能“不拼条件”**，
> 否则会退化成“查全部”（见 `docs/04-踩坑记录.md` #22 / #28）。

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

## 五、Apifox 目录结构（20 个目录 / 20 个 Controller / 151 个接口）

| Apifox 目录 | Controller | 基础路径 | 接口数 |
|---|---|---|---|
| 系统维护/认证 | `AuthController` | `/auth` | 4 |
| 系统维护/用户管理 | `SysUserController` | `/system` | 10 |
| 系统维护/角色管理 | `SysRoleController` | `/system/role` | 6 |
| 系统维护/菜单权限 | `SysMenuController` | `/system/menu` | 3 |
| 系统维护/字典管理/字典类型 | `SysDictTypeController` | `/system/dict/type` | 5 |
| 系统维护/字典管理/字典数据 | `SysDictDataController` | `/system/dict/data` | 6 |
| 系统维护/参数管理 | `SysConfigController` | `/system/config` | 6 |
| 系统维护/站内消息 | `SysMessageController` | `/system/message` | 4 |
| 系统维护/日志管理 | `SysOperLogController` | `/system/operlog` | 1 |
| 系统维护/学院管理 | `EduCollegeController` | `/edu/college` | 7 |
| 系统维护/专业管理 | `EduMajorController` | `/edu/major` | 6 |
| 系统维护/班级管理 | `EduClassController` | `/edu/class` | 11 |
| 学生信息/学生档案 | `StuStudentController` | `/student` | 10 |
| 请假管理/请假申请 | `LeaveApplyController` | `/leave` | 4 |
| 违纪处分/违纪事件 | `DiscController` | `/disc` | 10 |
| 资助工作/资助项目 | `AidController` | `/aid` | 12 |
| 党团管理/党团档案 | `PartyController` | `/party` | 7 |
| 综合素质测评/测评方案 | `AssessController` | `/assess` | 17 |
| 评奖评优/奖项管理 | `AwardController` | `/award` | 14 |
| 危机处理/突发事件 | `CrisisController` | `/crisis` | 8 |

> 「系统维护/学院管理、专业管理、班级管理」三个目录刻意挂在「系统维护」下，
> 与 `sys_menu` 里 21/25/29 号菜单的父级保持一致（而「学生信息/学生档案」是业务菜单，单独一级目录）。

导入后的自查：Apifox 左侧应出现 **20 个目录**，接口总数 **151**；
随机点开「学生信息/学生档案 → 分页查询学生档案」，应看到 `filterCollegeId`/`filterClassId` 说明、
以及非内部字段标注的 `userId`/`classIds`/`offset`（这些带「前端勿传」前缀）。

---

## 六、新增/修改接口时的维护清单

1. 类上目录、`@module` 是否与菜单一致？
2. 方法首行是不是动宾短语？每个参数是否有 `@param`（含参数种类、必填/可空、取值范围）？
3. `@return` 是否写明 data 内容与失败码（404/403/400 别写反）？
4. 新增/改名 DTO、VO 字段后，是否补了 `/** */` 字段说明（`//` 不算）？
5. 内部字段是否标了「内部字段：前端勿传，Service 内部填充」？
6. 枚举值是否回 `db/init.sql` / 枚举类核对过？
7. 无法确证的地方写 `// TODO: [待确认]`，**不要编**。
8. 改完执行 `mvn -q compile`，Apifox 里点「重新解析项目」。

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
