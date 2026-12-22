# 《基于SpringBoot的高校学工管理系统的设计与实现》代码校准记录

> 本记录只记录论文副本的正文改写依据与校验结果。项目源码、pom.xml、配置文件、测试代码均未修改；未执行 git commit 或 push。

## 1. 文件、哈希与写入顺序

- 原稿：`docs/基于SpringBoot的高校学工管理系统的设计与实现-全文论述修订版.docx`，2773623 字节
- 原稿 SHA-256（校准前）：`90377459ABFA8DE86B4E87B146AC517E24571062AAE0C44AD7AD5F099B10EE13`
- 原稿 SHA-256（校准后复核）：`90377459ABFA8DE86B4E87B146AC517E24571062AAE0C44AD7AD5F099B10EE13`，校验结果：**原稿未变**
- 副本：`docs/基于SpringBoot的高校学工管理系统的设计与实现-全文论述修订版-代码校准稿.docx`，2436596 字节
- 副本 SHA-256（刚复制时）：`90377459ABFA8DE86B4E87B146AC517E24571062AAE0C44AD7AD5F099B10EE13`
- 副本 SHA-256（最终）：`51CC54ECAB5BB81F9355555E323119CE107E30743630039108E15801ABFBA658`
- 第一个写操作：用 PowerShell `Copy-Item` 将原稿复制为副本；复制前后哈希相同。之后只写副本与本记录。
- 校准日期：2026-12-22（Asia/Shanghai）。

## 2. 编辑方法与保全校验

编辑时只替换副本 `word/document.xml` 中目标段落的 `w:t` 文本节点，未用 python-docx 重新拼装文档，也未对表格、样式、图片、题注、域、页眉页脚、参考文献做任何重写。

| 校验项 | 原稿 | 副本 | 结论 |
|---|---:|---:|---|
| 正文段落数 | 474 | 474 | 相同 |
| 表格数 | 42 | 42 | 相同，且逐表 XML 字节一致 |
| 节数 | 4 | 4 | 相同 |
| 内嵌形状数 | 36 | 36 | 相同 |
| w:drawing / w:pict | 36 / 3 | 36 / 3 | 相同 |
| w:fldChar / w:instrText | 471 / 313 | 471 / 313 | 相同 |
| w:bookmarkStart | 177 | 177 | 相同 |
| TOC 域指令 | `TOC \o "1-3" \h \z \u` | `TOC \o "1-3" \h \z \u` | 相同 |
| ZIP 部件差异 | — | 仅 `word/document.xml` 变化；其余 77 个部件字节未变 | 通过 |

副本已用 python-docx 重新打开，并经 LibreOffice 渲染预览页（显示正常；预览环境缺少华文行楷、华文中宋、楷体_GB2312 并作字体替代，不改文档本身）。目录域及其缓存结果保留；因正文长度变化，目录页码缓存未重排，打开 Word 后由作者更新域即可。

### 第4章改动比例

- 第4章叙述段共 45 段，涉及改动 8 段：P301, P344, P353, P355, P362, P369, P387, P392；段数占比 17.78%。
- 以原稿第4章叙述字符 4329 为分母，按差异块统计的新增/替换插入字符为 862，占 19.91%；删除/替换移除字符 283，净增 579。
- 只改叙述性表述：未改代码片段，也未改方法名、锁、状态/级别CAS、名额校验、通知/异常边界与缓存组件实现；仅把与现行代码冲突的B维度、pending、缓存提交后清理时序、工具注册表和归档测试声明按实际分支改正。

## 3. 原稿主张—代码依据—判定—处理方式清单

| # | 主题 | 原稿主张（摘要） | 代码/测试依据 | 判定 | 处理方式 |
|---|---|---|---|---|---|
| 1 | B维度 | B尚未接入学业成绩，只能按0分参与并显示待接入；综测B需要接入学业成绩。 | AssessServiceImpl.java:136-157、300-386；AssessController.java:57-64；AssessDimensionCode.java:18-19、58-61；AssessCultureScoreMapper.xml:4-14；AssessCultureScoreTest.java:58-163；AssessCultureScoreSqlTest.java。 | 需改 | 摘要、2.2.4、2.2.7、4.6.1、4.6.3、6.1、6.2改写：B最终成绩由具备assess:culture:edit权限者按学生和学年录入并纳入数据范围校验；未录入才暂按0分并标记pending，录入0分有效；没有自动教务同步。 |
| 2 | AI辅助工具 | 工具注册表仅有时间查询、联网搜索等通用工具；业务记录读取工具尚未接入。 | AiBusinessToolService.java:25-42、73-179、181-371；AiToolRegistry.java:39-41、60-71、86-187；AiChatServiceImpl.java:182-259、283-309；application.yml:118-120；AiBusinessToolServiceTest.java、AiToolRegistrySecurityTest.java。 | 需改 | 摘要、2.2.7、4.9.1、4.9.2、6.1—6.3改写：列出8类只读业务工具，注明business-tools-enabled默认true、按权限和范围暴露、业务会话禁用web_search；工具不提交审批、不改分。 |
| 3 | 页面级AI接入 | 各业务页面扩展按接入方案；请假AI拟整理事由、提示材料缺项；AI材料整理留在后续。 | AppLayout.vue:102；AiAssistant.vue；useAiAssistant.ts:3-7；AidManageView.vue:949；AwardManageView.vue:594；PuImportServiceImpl.java:130-170；AiChatServiceImpl.java:182-259；前端未检索到请假/综测专用AI按钮。 | 需改 | 2.2.1—2.2.7、4.9.1、6.1、6.2：写清已接通的PU截图识别、全局悬浮助手、奖助/评优可审核行的“AI辅助核查”；其余写明仍属方案/后续，不写成已上线。 |
| 4 | 权限缓存清理 | 菜单授权先替换菜单关系再使缓存失效；缓存失效不天然属于同一事务；缓存服务异常后的行为需另测。 | SysMenuServiceImpl.java:64-76；UserPermCache.java:63-95；RedisCacheStore.java:84-110；SysMenuServiceTest.java:67-104。 | 需改（时序与失败后果） | 3.1.2、4.7.1、4.7.3：数据库事务内整组替换；evictAllUsers使用afterCommit注册，提交后才删Redis缓存；回滚不触发清理；删除失败只记日志、旧值受60秒TTL约束；不是同一原子事务。 |
| 5 | 综测结果表/快照 | assess_result、assess_result_dimension保存历史快照，实时查询读取快照；assess_scheme提供结果归属。 | src/main/java与src/main/resources/mapper中检索不到assess_result/assess_result_dimension/assess_scheme访问；init-full.sql:314-371保留表结构；AssessServiceImpl.java:78-157、207-386实时计算；AssessScoreVO.java无快照读取。 | 需改 | 2.2.4、3.1.2、3.1.3、3.3、4.6.x、6.2：脚本保留表结构，当前Java代码不读写；实时分与排名由参评花名册、status=3的PU明细、人工B成绩在内存计算，不保存/发布快照。 |
| 6 | 测试数字 | 455项全部通过、8个测试类93项重新执行、HTTP 19项、10/30/50线程450次请求等为当前实测。 | 原始仓库未发现target/surefire-reports；2026-12-22本地隔离库重跑最终报告target/surefire-reports/TEST-*.xml：tests=562、failures=0、errors=0、skipped=1。初次运行缺JVM参数时127个Mockito self-attach错误；附加-Djdk.attach.allowAttachSelf=true后通过。 | 需改（旧数字不能作当前实测） | 摘要、5.1—5.5、6.1—6.3：改为本轮562/561/1；HTTP、性能、前端脚本未复测的保留为“论文原测试记录”；表5-1、表A-1未改另列待处理。 |
| 7 | 技术版本 | Spring Boot 4.1.1、Java 17、MyBatis-Plus 3.5.17、Sa-Token 1.46.0、PDFBox 3.0.5、POI 5.2.5。 | pom.xml:6-8、31、55-57、86-94、121-123、150-153；pom.xml中easyexcel为4.0.3。 | 一致（正文未硬塞版本）；EasyExcel提示值4.0.403与pom 4.0.3不一致，以pom为准 | 保留原有版本句；未在正文新增版本；未改pom/源码。 |
| 8 | 学生档案归档 | 归档按可见范围与状态检查后更新，写归档日志；4.2.3称验收对应归档日志与历史申请查询。 | StuStudentServiceImpl.java:828-846、903-915；StuStudentMapper.xml:276-286；StuStudentServiceTest.java（22个@Test，无归档测试）；src/test/java无archive/归档匹配。 | 代码行为一致；测试归属表述不实，需改 | 4.2.3 P301改为现有用例只覆盖查询、建档、编辑、删除和Excel，归档场景需补测；未改归档代码/边界。 |
| 9 | 请假审批 | 状态+级别双重CAS；同意超过maxDays时有下一级则level+1仍审批中，否则批准；无通用工作流。 | LeaveApplyServiceImpl.java:217-284；LeaveStatus.java:18-30；LeaveApplyMapper.xml:106-112；LeaveApproveServiceTest.java（8项）、LeaveApplyServiceTest.java（10项）。 | 一致 | 2.2.2按代码补足细节并改述；摘要/6.1提及其CAS；其余保留。 |
| 10 | PU成绩录入 | 仅学生本人JPG/PNG截图、异步识别九类、审核生效；新批次替换旧生效。 | PuImportServiceImpl.java:130-170、219-259；PuImportMapper.xml:153-178；PuImportStatus.java:12-30；PuCategory.java:4-23；AssessPuQueryMapper.xml:34-62；PuImportRecognitionTest.java。 | 基本一致；需补状态与类别9口径 | 2.2.3、摘要、6.1、6.2：补充仅REVIEWING可审、驳回需备注、replaceActive+approve同事务、类别9不进入五维及puTotal。 |
| 11 | 资助审核 | reviewAid单级、困难认定独立；批准先锁项目行再查名额；review_level不代表逐级审批。 | AidServiceImpl.java:651-705、796-879；AidDifficultyStatus.java:15-20；AidApplicationStatus.java:72-84；AidServiceTest.java（16项）。 | 一致；2.2.5需补AI核查边界 | 2.2.5、摘要/6.1/6.2：reviewAid记review_level=1、名额锁与countApproved；困难认定两阶段；AI辅助核查NEEDS_MANUAL_REVIEW，不替代人工/规则。 |
| 12 | 评奖评优 | apply检查学院、时间、重复；后续接综测/资格；审核处理名额；AI只辅助理解要求、整理事迹。 | AwardServiceImpl.java:190-233、278-343；AwardApplicationStatus.java；AwardItemMapper.xml/findByIdForUpdate；AwardApplicationMapper.xml/findApprovedIdsForUpdate；AwardReviewQuotaTest.java（3项）、AwardReviewQuotaMysqlTest.java（1项）；AwardManageView.vue:594。 | 部分需改（申请检查与二审名额锁要分开；AI辅助非自动资格） | 2.2.6、摘要、6.1、6.2：apply只检查学院/项目状态/窗口/重复与驳回重报；二审通过前锁项目行查已批准人数；跨模块资格未实现；AI辅助核查只返回事实与人工复核结论。 |

## 4. 逐段修改记录

说明：段落号为 python-docx 顶层段落列表的 0 基序号；原句/改后句均取修改前后整段文本，便于逐字核对。对单个句子的最小替换，原句与改后句仍是整段原文/整段新文。

| 段落号 | 位置 | 改动摘要 | 仍待作者核实 |
|---:|---|---|---|
| 22 | 摘要第1段 | 原摘要以“资料分散”泛述开篇 | 否 |
| 23 | 摘要第2段 | 原摘要仅列技术栈与模块名称 | 否 |
| 24 | 摘要第3段 | 原摘要把AI写为“为流程说明和材料整理预留”、把旧测试数字作为当前结果 | 部分待核实：旧HTTP、性能和前端脚本未在本轮复测，已在正文标注为原记录 |
| 27 | Abstract 第1段 | 英文摘要待中文事实定稿后按英文表达重心重写，不逐句直译 | 否 |
| 28 | Abstract 第2段 | 对应段落23的代码事实，改为按“身份—权限—并发—计分来源”组织英文段落，避免与中文逐句对应。 | 否 |
| 29 | Abstract 第3段 | 对应段落24，保留AI边界和结果表口径，并把测试重跑与旧记录分开表述。 | 部分待核实：同段落24 |
| 149 | 2.2.1 学生档案管理 | 原文“本模块不安排AI处理个人档案”与现行AI只读查询能力不符，且未说明哪些AI动作受限 | 否 |
| 151 | 2.2.2 请假管理 | 原段落把请假AI写成拟用于事由整理、材料缺项提示，现行代码没有该页面流程 | 否 |
| 153 | 2.2.3 PU成绩录入 | 原文未说明仅REVIEWING可审、驳回需备注、替换与生效同事务及类别9的映射结果 | 否 |
| 155 | 2.2.4 综合素质测评 | 原文“方案和结果表另用于保存相关记录”“AI可在取得确定分值后辅助解释”已不准确 | 否 |
| 157 | 2.2.5 奖助学金管理 | 原文将政策问答、材料缺项提示写成AI目标用途，未反映已上线的“AI辅助核查” | 否 |
| 159 | 2.2.6 评奖评优管理 | 原文把学院、时间、重复与名额并列为申请检查，并称AI只辅助理解要求、整理事迹，与现行代码不一致 | 否 |
| 161 | 2.2.7 AI辅助 | 原文仅写五类场景共用能力、失败回退 | 否 |
| 177 | 3.1.2 生成列与结果表说明 | 原文把测评快照当作已用途明确的冗余数据 | 否 |
| 189 | 3.1.2 用户角色关联表说明 | 把笼统的“修改后需使权限缓存失效”改为当前组件的真实路径：事务提交后清理、后续回源读取 | 否 |
| 207 | 3.1.2 测评方案表说明 | 原文称方案表提供结果记录的归属 | 否 |
| 209 | 3.1.2 测评结果表说明 | 原文把assess_result描述为历史复核快照 | 否 |
| 211 | 3.1.2 测评结果维度表说明 | 原文称维度结果保存快照供复核 | 否 |
| 228 | 3.1.2 密钥与冗余数据说明 | 原文把“发布结果”列为与申请金额并列的快照 | 否 |
| 234 | 3.1.2 规范化与审核关联说明 | 原文笼统说审核记录以类型和编号关联、测评结果以方案等组织 | 否 |
| 235 | 3.1.2 快照字段说明 | 原文把测评维度分、发布排名与申请金额并列为保存的快照 | 否 |
| 237 | 3.1.3 一致性与迁移边界 | 原文继续把测评快照和导入来源并列 | 否 |
| 247 | 3.3 核心业务概要设计 | 原文说AI“在此之外组织任务材料，不负责提交业务事务” | 否 |
| 301 | 4.2.3 学生档案验收说明 | 原文称验收覆盖归档日志和历史申请查询，现有测试类没有归档用例 | 是：归档场景需要补测后再声称验收 |
| 344 | 4.6.1 综测汇总与B维度 | 原文把B维度写成“尚未接入学业成绩、按零参与、待接入” | 否 |
| 353 | 4.6.3 pending与映射版本 | 原文称pending表示数据源尚未接入、分类映射版本随结果解释 | 否 |
| 355 | 4.6.3 PU负值口径 | 原文“PU合计小于零时截为零”易被理解为总分整体截断 | 否 |
| 362 | 4.7.1 菜单授权与缓存清理 | 原文把菜单替换与缓存失效写成先后两个同层动作 | 否 |
| 369 | 4.7.3 数据库事务与缓存 | 原文“缓存失效并不天然属于同一事务”不够准确 | 否 |
| 387 | 4.9.1 AI业务应用分工 | 原文把业务页面AI统一说成按接入方案扩展，漏掉已上线的全局助手、PU识别和奖助/评优辅助核查 | 否 |
| 392 | 4.9.2 请求授权与工具注册表 | 原文“工具注册表仅保留时间查询、联网搜索”与代码不符 | 否 |
| 403 | 5.1 测试环境第1段 | 原第5.1节写在旧报告上的“8类93项、其余复用”口径 | 是：论文如保留原测试环境描述，需作者确认是否接受本地隔离库重跑口径 |
| 404 | 5.1 测试环境第2段 | 原文环境为远程MySQL与Redis 8.4.8 | 是：原远程环境/Redis实例未复用，需作者确认论文采用哪套环境记录 |
| 405 | 5.1 测试环境第3段 | 原文把真实MySQL双事务、Redis与HTTP用例都写成已完成 | 是：HTTP流程与文件导出仍需原记录/重测支持 |
| 407 | 5.2 测试用例设计第1段 | 把“统计以实际报告为准”具体到本轮报告，并明确不再沿用旧汇总数字 | 是：表5-1未随本轮报告逐项修订 |
| 410 | 5.2 测试用例设计第2段 | 把旧“455项全部通过”改为本轮562/561/1的Surefire汇总，保持表5-1不逐项等同的说明。 | 否 |
| 412 | 5.3 系统功能测试引言 | 原“8个测试类93项+455项全部通过”不能作为当前实测 | 是：图5-1仍为原测试截图，建议作者选择保留标注或重拍 |
| 415 | 5.3 图5-1至图5-4说明 | 原文说“当前结果以本节列出...为准” | 是：建议重拍与当前报告一致的界面截图 |
| 417 | 5.3.1 第1段 | 原数字与本轮一致 | 否 |
| 418 | 5.3.1 第2段 | 原18项=10+8、16项均与本轮一致 | 否 |
| 422 | 5.3.2 第1段 | 原稿只写综测五项 | 否 |
| 423 | 5.3.2 第2段 | 原4+4项通过与本轮一致（模拟3+真并发1） | 否 |
| 429 | 5.3.3 第1段 | 原AI组件23项、Redis 1项数字已过时 | 是：前端构建与页面脚本未重跑，若论文要称当前结果需作者补跑 |
| 430 | 5.3.3 第2段 | 原各模块数字与本轮报告一致 | 否 |
| 432 | 5.4 性能测试第1段 | 测试数字规则要求区分原记录与当前实测 | 是：需作者提供原性能测试原始记录或重测 |
| 435 | 5.4 性能测试第2段 | 保留全部毫秒、吞吐量、样本与错误数，仅加“论文原性能测试记录”来源标注，并将“观察耗时”限定修改得更明确，不改变数值。 | 是：同上，原数值尚无本轮报告支持 |
| 436 | 5.4 性能测试第3段 | 原文用“当前HTTP分位数与吞吐量采用本节实测值”与未复测状态冲突 | 是：HTTP流程与数据库采样需补跑或提供原始报告 |
| 438 | 5.5 测试结论 | 改为分别报告本轮Maven结果与原HTTP/性能记录，不将未复测数字当当前结论，保留适用条件限定。 | 是：原HTTP、性能和旧汇总的原始报告需作者留存 |
| 441 | 6.1 研究工作与阶段成果第1段 | 原文为“本文从……出发、系统通过……”的总分式 | 否 |
| 442 | 6.1 研究工作与阶段成果第2段 | 原文重在PU来源 | 否 |
| 444 | 6.2 不足与后续工作第1段 | 原文仍写“B维度需要接入学业成绩”，容易被理解为B没有录入路径 | 否 |
| 445 | 6.2 不足与后续工作第2段 | 保留后续补测试、版本一致和隔离升级的限定 | 否 |
| 447 | 6.3 AI辅助开发使用情况第1段 | 完整保留Codex开发辅助披露、人工核验责任及开发辅助与用户AI功能的区分，仅重组句式 | 是：Codex使用范围与披露口径属作者责任，需本人确认 |
| 448 | 6.3 第2段 | 把“通过、失败及异常分别记录”落到本轮重跑的跳过项/环境限制和旧记录标注，保留结论的条件限定。 | 否 |

### 段落 22：摘要第1段

**原句**

> 摘要：学生资助审核需要同时核对档案、困难认定和申请记录，综合素质测评则依赖学年及分值来源。资料分散在不同记录中时，同一信息往往需要多次确认，审核结论也难以回溯到原始材料。本文围绕这些具体业务，设计并实现了一套基于Spring Boot的高校学工管理系统。

**改后句**

> 摘要：高校学工事务常把同一名学生的材料分散在档案、困难认定、申请和评审记录中。资助审核要核对项目期限、困难等级和名额占用，综合素质测评则要按学年、五维权重和分值来源重新汇总；资料之间缺少稳定关联时，工作人员只能反复回查，审核结论和历史成绩也难以还原到原始依据。本文围绕这些具体业务，设计并实现了一套基于Spring Boot的高校学工管理系统，讨论范围限定在学生档案、请假、PU成绩录入、综合素质测评、奖助学金、评奖评优和AI辅助。

**代码依据**：AssessServiceImpl.java:78-133、207-386（测评按学年读取实时来源）；AidServiceImpl.java:480-555（资助申请核对项目、困难认定与期限）；第2章所列七项业务范围。

**修改理由**：原摘要以“资料分散”泛述开篇；改为资助审核与综测核算的具体核对动作，并限定讨论范围。未新增系统不具备的业务名称。

**是否仍待作者核实**：否

### 段落 23：摘要第2段

**原句**

> 系统采用前后端分离架构，后端由Spring Boot组织服务，通过MyBatis相关组件访问MySQL，前端使用Vue 3和TypeScript。论文重点讨论学生档案、请假、PU成绩录入、综合素质测评、奖助学金、评奖评优及AI辅助七项业务。学生标识用于关联各类记录，访问范围由角色和组织归属共同确定；审批过程保存状态与处理记录，评价结果保留可复核的数据来源。AI承担截图信息提取，并为流程说明和材料整理预留接入方式，正式审核与分值计算仍由业务程序和审核人员完成。

**改后句**

> 系统以学生档案主键连接请假、资助、评优和测评记录。登录账号、角色权限及学院或班级归属分别保存：菜单权限限定账号可以调用哪些操作，服务层在查询和写入时再核对目标学生是否落在当前班级、学院或本人范围。请假审批以status和current_level共同作为条件更新依据；资助批准先锁定项目行，再统计已批准人数并校验名额；PU截图审核先释放同一学生同一学年的旧生效批次，再使当前批次生效。综合素质测评由A、B、C、D、E五维组成，权重依次为20%、40%、10%、10%和20%，每次查询按参评花名册、status为3的PU明细和assess_culture_score中的B成绩即时计算，不保存结果快照。B成绩由具备assess:culture:edit权限的人员通过saveCultureScore按学生和学年录入；未录入时暂按0分计入并返回pending标记，录入0分与未录入由此区分。

**代码依据**：AssessServiceImpl.java:78-157、300-386、459-486；AssessCultureScoreMapper.xml:4-14；AssessController.java:47-64；LeaveApplyServiceImpl.java:217-284；AidServiceImpl.java:796-879；AwardServiceImpl.java:278-343；PuImportServiceImpl.java:130-170、219-259；AssessPuQueryMapper.xml:6-30、34-62；AssessDimensionCode.java:14-25。

**修改理由**：原摘要仅列技术栈与模块名称；改为说明主键关联、权限与数据范围、并发CAS、名额锁、PU批次替换、实时计分和B维度人工录入。所有方法名、权限点、表名均对应现行代码。

**是否仍待作者核实**：否

### 段落 24：摘要第3段

**原句**

> 当前PU成绩以PU口袋校园截图OCR识别录入为来源，审核生效后参与测评，同一学生同一学年的新批次替换旧批次。测试覆盖455个实例，各测试类最近一次执行结果均通过，无断言失败、执行异常或跳过。综测五项用例核对了48.30分、38.00分、无截图基础分、排名及替换后不重复计分。HTTP流程19项断言通过，10、30、50线程下的450次混合只读请求均成功。上述结果说明受测状态和接口符合预期，结论限定在所列数据及负载条件内。

**改后句**

> AI辅助围绕现有数据和权限展开，不另设一套业务规则。PU截图经视觉模型提取姓名、学号、学年和九类分值后仍进入教师审核；全局悬浮助手提供制度问答、知识库检索和流式对话，并向教职工按权限开放八类只读业务工具；奖助学金与评优管理页的“AI辅助核查”只汇总权限内可见的处分、评奖与综测事实，返回NEEDS_MANUAL_REVIEW，不代替资格认定或审批。assess_result等结果表只保留在初始化脚本中，当前Java代码未读写，实时成绩不写入快照。测试部分区分论文原记录与本轮隔离库重跑：本轮Maven报告562个实例中561项通过、1项Redis向量集成跳过，失败和错误为0；论文原记录中的455项汇总、HTTP 19项断言和性能采样未在本轮复测，均在第5章标明来源和适用条件。

**代码依据**：AiBusinessToolService.java:25-42、73-179、181-371；AiToolRegistry.java:39-71、86-187；AiChatServiceImpl.java:182-259、283-309；AppLayout.vue:102；AiAssistant.vue；useAiAssistant.ts:3-7；AidManageView.vue:949；AwardManageView.vue:594；AssessServiceImpl.java:78-157；src/main/java和src/main/resources/mapper中检索不到assess_result系列运行期读写；target/surefire-reports最终汇总。

**修改理由**：原摘要把AI写为“为流程说明和材料整理预留”、把旧测试数字作为当前结果；改为已接入的PU识别、全局助手、奖助/评优辅助核查，并写明结果表不参与运行期读写、测试重跑的新旧口径。

**是否仍待作者核实**：部分待核实：旧HTTP、性能和前端脚本未在本轮复测，已在正文标注为原记录

### 段落 27：Abstract 第1段

**原句**

> Abstract: Financial aid reviews require staff to check student records, hardship assessments and application histories together. Comprehensive assessment also depends on the academic year and the source of each score. When these records are kept separately, information must be checked repeatedly and decisions are harder to trace back to the submitted evidence. This thesis describes the design and implementation of a university student affairs management system based on Spring Boot to support these tasks.

**改后句**

> Abstract: Financial aid review and comprehensive assessment depend on evidence held in different records: student profiles, hardship recognition, applications, review opinions and score sources. When those records are disconnected, staff repeat checks and later decisions become difficult to trace. This thesis designs and implements a university student affairs management system around these tasks. The backend uses Spring Boot 4.1.1 and Java 17, accesses MySQL through MyBatis-Plus and hand-written Mapper SQL, and serves a Vue 3 and TypeScript front end. The discussion concentrates on student records, leave, PU score entry, comprehensive assessment, financial aid, awards and AI assistance.

**代码依据**：依据同中文摘要第1段：AssessServiceImpl.java:78-133、207-386；AidServiceImpl.java:480-555；第2章业务范围。

**修改理由**：英文摘要待中文事实定稿后按英文表达重心重写，不逐句直译；保留相同业务范围与问题起点。

**是否仍待作者核实**：否

### 段落 28：Abstract 第2段

**原句**

> The system uses a separate frontend and backend. Spring Boot organizes the services, MyBatis-related components provide access to MySQL, and Vue 3 with TypeScript supports the interface. The thesis focuses on student records, leave requests, PU score entry, comprehensive assessment, financial aid, awards and AI assistance. Student identifiers link records across modules, while roles and organizational membership determine access. Workflow states and review histories record how requests are handled. AI extracts information from score screenshots; assistance with explanations and application materials remains partly planned. Business rules and authorized reviewers, rather than generated text, determine scores and approval outcomes.

**改后句**

> Student records are keyed by a student identifier that links leave, aid, award and assessment data. Account identity, role permissions and class or college membership are stored separately. Menu permissions define which actions an account may call, while service methods check whether each target record lies in the caller's class, college or personal scope. Leave approval uses status together with current_level as the condition for update. Approval of an aid application locks the fund item before counting approved applications against its quota. Approval of a PU screenshot batch first marks the previous active batch for the same student and academic year as replaced, then activates the new batch. Comprehensive assessment is computed on demand from the eligible roster, PU details whose batch status is 3, and a final B-dimension score in assess_culture_score. Staff holding assess:culture:edit record that score through saveCultureScore for a student and academic year. An unrecorded score is provisionally counted as zero and flagged pending, so a real zero remains distinguishable from missing data. No assessment result snapshot is written.

**代码依据**：依据同中文摘要第2段：AssessServiceImpl.java、AssessCultureScoreMapper.xml、LeaveApplyServiceImpl.java、AidServiceImpl.java、AwardServiceImpl.java、PuImportServiceImpl.java、AssessPuQueryMapper.xml、AssessDimensionCode.java；具体行号见段落23。

**修改理由**：对应段落23的代码事实，改为按“身份—权限—并发—计分来源”组织英文段落，避免与中文逐句对应。

**是否仍待作者核实**：否

### 段落 29：Abstract 第3段

**原句**

> Approved PU screenshot batches supply assessment scores, with a new batch replacing the previous one for the same student and academic year. The regression covers 455 test instances. The latest result for each test class shows that all instances passed, with no assertion failures, execution errors or skipped tests. Five assessment tests checked scores of 48.30 and 38.00, the base score without screenshots, ranking consistency and replacement without double counting. All 19 HTTP workflow assertions passed, as did 450 mixed read-only requests sampled at 10, 30 and 50 threads. These results support the tested states and interfaces under the stated data and load conditions rather than establish unrestricted production capacity.

**改后句**

> AI is arranged as an auxiliary layer over the same records and permissions. A vision service extracts name, student number, academic year and nine score categories from a PU screenshot, but a teacher still reviews every batch. A shared assistant answers policy questions, searches the knowledge base, streams replies and exposes eight read-only business tools to authorized staff with the permissions and data scope required for each tool. On the aid and award review pages, an “AI-assisted check” reports the discipline, award and assessment facts visible to the reviewer and returns NEEDS_MANUAL_REVIEW; it neither decides eligibility nor approves an application. Tables such as assess_result remain only in the initialization script and are not read or written by current Java code. The testing chapter distinguishes the thesis's earlier test record from a rerun on a local isolated database. The rerun executed 562 Maven test instances: 561 passed and one Redis 8 vector integration test was skipped for lack of a supporting Redis instance, with no failures or errors. Earlier aggregate counts and the HTTP and performance measurements were not reproduced in this rerun and are identified accordingly.

**代码依据**：依据同中文摘要第3段：AiBusinessToolService.java、AiToolRegistry.java、AiChatServiceImpl.java、前端AiAssistant.vue/AidManageView.vue/AwardManageView.vue/useAiAssistant.ts、Surefire最终报告；具体行号见段落24。

**修改理由**：对应段落24，保留AI边界和结果表口径，并把测试重跑与旧记录分开表述。

**是否仍待作者核实**：部分待核实：同段落24

### 段落 149：2.2.1 学生档案管理

**原句**

> F01—F03对应档案查询、导入和归档。档案通过主键关联账号与班级，导入时检查必填项、业务编号和组织归属，并返回失败原因。归档保存批次、操作人及原因，不切断历史申请的关联。列表与导出共用服务端数据范围；本模块不安排AI处理个人档案。

**改后句**

> 资助审核要回到学生档案核对学号、班级和学籍状态，档案查询因此承担跨模块关联。导入时检查必填项、业务编号和组织归属，并将失败原因返回页面；归档先核对可归档状态与当前用户可见范围，更新成功后才写入批次、操作人和原因，历史申请仍通过原学生主键关联。列表与导出共用服务端数据范围。AI助手仅向具有system:student:list权限的教职工开放基本信息与寝室只读查询，档案导入、修改和归档不由AI执行。F01—F03对应上述查询、导入与归档。

**代码依据**：StuStudentServiceImpl.java:97-112、686-698、828-846、903-915；StuStudentController.java:79-83、309-323（导出范围与分页查询一致）；AiBusinessToolService.java:81-82、105-112、205-215（基本/寝室查询权限）；StuStudentExcelTest.java、StuStudentServiceTest.java。

**修改理由**：原文“本模块不安排AI处理个人档案”与现行AI只读查询能力不符，且未说明哪些AI动作受限；改为区分只读查询与档案写入，并补充归档的可见范围、可归档状态和事务后置日志。

**是否仍待作者核实**：否

### 段落 151：2.2.2 请假管理

**原句**

> F04—F06覆盖请假提交、撤回和审批。学生填写类型、时间及事由，审批层级按流程配置确定。系统在更新前核对当前状态、操作岗位和学生归属，撤回与审批同时发生时只接受其中一次合法更新。AI辅助拟用于整理事由、提示材料缺项和说明流程，不代替教师作出结论。

**改后句**

> 学生提交请假后直接进入审批中，类型、起止时间和事由由本人填写；审批层级和本级天数阈值取自leave_flow_level。approve()在更新前核对当前状态、当前级别对应的审批角色和学生数据范围；同意且超过本级maxDays时，有下一级才把current_level加1并保持审批中，否则批准。撤回与审批并发时，状态和level的共同CAS只允许一次合法更新成功。AI助手为具有leave:approve权限的教职工提供请假记录只读查询，可按与请假起止区间重叠的日期范围、状态和学号筛选；它不整理事由、不检查附件，也不提交审批。F04—F06对应提交、撤回和审批。

**代码依据**：LeaveApplyServiceImpl.java:217-284；LeaveStatus.java:18-30；LeaveApplyMapper.xml:106-112；AiBusinessToolService.java:77-82、113-129、216-248。

**修改理由**：原段落把请假AI写成拟用于事由整理、材料缺项提示，现行代码没有该页面流程；改为只读记录查询及其权限，并补充状态与级别双重CAS、阈值和下一级判断。

**是否仍待作者核实**：否

### 段落 153：2.2.3 PU成绩录入

**原句**

> F07—F08处理PU截图上传和审核。每次上传形成独立批次，服务端异步提取九类分值，并检查姓名、学号和学年。教师确认后该批次才参与综测；同一学生同一学年的新批次生效时替换旧批次，防止分数重复累加。本文讨论接口及审核实现，不涉及视觉模型训练或识别准确率实验。

**改后句**

> 学生本人上传JPG或PNG格式的PU口袋校园截图，每次上传建立pu_import批次；同一学生同一学年同时只能存在一条待处理记录。服务端异步调用视觉模型识别姓名、学号、学年和九类分值，分别写入批次与pu_import_category。教师审核只接受待审核状态的记录，驳回要填写原因；批准事务先把该生该学年旧的status=3批次改为已替换，再把当前批次改为已生效，任一步失败整体回滚。综测只汇总status=3、映射到五个维度的明细；类别9在V2映射中dimension_code为NULL，不进入五维及puTotal。F07—F08对应上传和审核；模型训练与识别准确率评测不在本文范围。

**代码依据**：PuImportServiceImpl.java:130-170、219-259；PuImportMapper.xml:153-178；PuImportStatus.java:12-30；PuCategory.java:4-23；AssessPuQueryMapper.xml:34-62；AssessServiceTest.java中puTotal=88.00及类别9不重复计入断言。

**修改理由**：原文未说明仅REVIEWING可审、驳回需备注、替换与生效同事务及类别9的映射结果；改为与代码一致的状态与取数边界。

**是否仍待作者核实**：否

### 段落 155：2.2.4 综合素质测评

**原句**

> F09—F11关注测评汇总、结果解释和排名。计算按学年及学生范围组织，维度明细保留总分的来源；方案和结果表另用于保存相关记录。对于尚未接入的数据，页面需要标明缺失状态。AI可在取得确定分值后辅助解释组成，但总分与名次仍按程序规则生成。

**改后句**

> 综测查询按学年、学院、班级或本人范围确定参评花名册，每次读取时由AssessServiceImpl按已生效PU与人工B成绩实时计算总分和班级、学院排名，当前不保存成绩快照。A、C、D、E把基础分60与已生效PU相加，B维度由具备assess:culture:edit权限的授权人员通过saveCultureScore按学生和学年录入最终成绩；未录入时暂按0分计入并返回pending=true，录入0分与未录入由pending区分。assess_scheme、assess_result及assess_result_dimension等表只保留在初始化脚本中，当前Java代码未读写。AI助手可通过query_assessment复用同一计分方法返回总分、排名和维度明细，并提示B成绩是否缺失；它不自行重算排名，也不修改B成绩。F09—F11对应汇总、解释和排名。

**代码依据**：AssessServiceImpl.java:78-157、207-386、459-486；AssessCultureScoreMapper.xml:4-14；AssessDimensionCode.java:14-25；src/main/java和mapper中检索不到assess_scheme、assess_result及assess_result_dimension的读写；AiBusinessToolService.java:278-283、403-417。

**修改理由**：原文“方案和结果表另用于保存相关记录”“AI可在取得确定分值后辅助解释”已不准确；改为实时计算、B维度人工录入、结果表仅脚本保留，并按代码说明AI查询工具的能力。

**是否仍待作者核实**：否

### 段落 157：2.2.5 奖助学金管理

**原句**

> F12—F14覆盖困难认定、奖助项目申请和审核。学生申请受项目期限、困难等级等条件限制，金额取自项目配置，批准时还需检查剩余名额。政策问答和材料缺项提示列为AI辅助的目标用途，困难等级及批准结果保留人工审核。

**改后句**

> 资助申请先确认项目处于开放状态、在起止日期内、所需困难等级满足，并检查是否重复申请；金额和困难等级取自项目与认定结果，作为提交快照写入aid_application。审核入口review()按biz_type分流：资助申请由reviewAid单级批准或驳回，review_level在申请审核中固定记为1；批准时先findByIdForUpdate锁定aid_fund_item项目行，再用countApprovedByFundItem统计已批准人数，名额大于0且已满即拒绝。困难认定使用PENDING_CLASS→PENDING_COLLEGE→PASSED/REJECTED的两阶段流转，需单独处理。奖助页面为有aid:review:add权限的审核行提供“AI辅助核查”，调用check_application_eligibility返回权限内可见的处分、评奖、综测事实，结论固定为NEEDS_MANUAL_REVIEW；困难等级和批准结果仍由人工及规则决定。F12—F14覆盖困难认定、项目申请与审核。

**代码依据**：AidServiceImpl.java:480-555、651-705、796-879；AidDifficultyStatus.java:15-20；AidApplicationStatus.java:72-84；AidFundItemMapper.java:35；AiBusinessToolService.java:89-91、167-177、284-355；AidManageView.vue:949；useAiAssistant.ts:3-7。

**修改理由**：原文将政策问答、材料缺项提示写成AI目标用途，未反映已上线的“AI辅助核查”；改为reviewAid单级、困难认定独立阶段、名额锁及只读核查边界。

**是否仍待作者核实**：否

### 段落 159：2.2.6 评奖评优管理

**原句**

> F15—F17对应评优项目、学生申请及审核。现有流程检查所属学院、申报时间、重复申请和名额，后续拟接入综测及相关资格条件。资格核验需要向申请人说明未满足的条件，并在审核前复核有关数据。AI只辅助理解要求和整理事迹材料，不决定申请资格。

**改后句**

> 评优项目限定所属学院、申报起止时间和名额。apply()先核对项目学院是否与学生所在学院一致，再检查项目是否处于APPLYING及是否在申报窗口内；已有一审或二审驳回记录的学生可在项目处于APPLYING或REVIEWING时重新提交为待一审，其他重复申请被拒绝。审核只允许项目处于REVIEWING时进入：待一审申请由辅导员或管理员处理，二审通过前会用findByIdForUpdate锁定award_item项目行，统计已通过人数，名额已满则拒绝。综测、违纪等跨模块资格条件尚未配置为版本化规则，也没有自动资格认定；评优管理页对有相应审核权限的申请行提供“AI辅助核查”，其结论为NEEDS_MANUAL_REVIEW，仅汇总权限内可见的处分、评奖、综测事实。F15—F17对应项目、申请与审核。

**代码依据**：AwardServiceImpl.java:190-233、278-343；AwardApplicationStatus.java；AwardItemMapper.xml的findByIdForUpdate；AwardApplicationMapper.xml的findApprovedIdsForUpdate/countApproved；AwardManageView.vue:594；AiBusinessToolService.java:167-177、284-355。

**修改理由**：原文把学院、时间、重复与名额并列为申请检查，并称AI只辅助理解要求、整理事迹，与现行代码不一致；改为区分apply()检查与二审通过前的名额锁，并如实写AI辅助核查返回NEEDS_MANUAL_REVIEW。

**是否仍待作者核实**：否

### 段落 161：2.2.7 AI辅助

**原句**

> F18—F22分别对应五类AI辅助场景，共用模型配置和请求处理能力。每次请求只组织当前任务所需信息，回答区分制度内容、系统记录和模型建议。遇到检索无结果、调用超时或模型不可用时，应返回相应状态，原有申请和审核入口继续保留。

**改后句**

> F18—F22列出的PU识别、请假、综测、奖助和评优五类用途并未各自建成独立子系统，而是共用模型配置、知识库检索、SSE流式对话和视觉识别服务。综测页面内的PU截图上传由识别服务提取九类分值后交教师审核；全局悬浮助手在应用布局中提供公开问答，并向教职工按权限开放八类只读业务工具。奖助学金和评优管理页的“AI辅助核查”针对具备审核权限的申请行，携带申请类型和编号调用check_application_eligibility，只汇总权限内可见的处分、评奖和综测事实，结论为NEEDS_MANUAL_REVIEW。模型调用与正式业务写入分离，工具不提交审批、不修改分数；检索无结果、无权限、查询失败或模型不可用时保留原申请和审核入口，并以状态或提示反馈给用户。

**代码依据**：AiToolRegistry.java:60-71；AiChatServiceImpl.java:182-259、283-309；AppLayout.vue:102；AiAssistant.vue；PuImportServiceImpl.java:130-170；useAiAssistant.ts:3-7；AidManageView.vue:949；AwardManageView.vue:594。

**修改理由**：原文仅写五类场景共用能力、失败回退；改为说明当前已接通的PU识别、全局悬浮助手、八类只读工具与奖助/评优辅助核查，并保留未接入场景的限定。

**是否仍待作者核实**：否

### 段落 177：3.1.2 生成列与结果表说明

**原句**

> 部分逻辑删除表通过生成列区分活跃数据与历史数据。记录删除后，生成列返回NULL，使旧记录保留的同时不再占用活跃编号的唯一值。该方式依赖MySQL的索引语义[10]。学生导入信息和测评快照则出于来源核对与历史复核保留冗余，后文分别解释其用途。

**改后句**

> 部分逻辑删除表通过生成列区分活跃数据与历史数据。记录删除后，生成列返回NULL，使旧记录保留的同时不再占用活跃编号的唯一值。该方式依赖MySQL的索引语义[10]。学生导入信息保留招生来源字段，便于核对原始资料；assess_result与assess_result_dimension等结果表只由初始化脚本保留结构，当前Java代码未读写这些表，实时综测成绩不写入结果快照。

**代码依据**：src/main/java、src/main/resources/mapper中检索不到assess_result/assess_result_dimension的读写；init-full.sql:314-371仅建表；AssessServiceImpl.java:207-386、440-455组装实时VO；保留原引文[10]。

**修改理由**：原文把测评快照当作已用途明确的冗余数据；改为结果表仅初始化脚本保留结构、运行期不读写。

**是否仍待作者核实**：否

### 段落 189：3.1.2 用户角色关联表说明

**原句**

> 用户和角色通过关联表建立多对多关系，组合唯一键避免同一授权重复保存。移除某条关系只撤销相应角色，不删除用户账号；修改后需使权限缓存失效，让后续请求读取新的授权。

**改后句**

> 用户和角色通过关联表建立多对多关系，组合唯一键避免同一授权重复保存。移除某条关系只撤销相应角色，不删除用户账号；用户角色或角色状态变更后，服务在数据库事务提交后清理相应用户或全部用户的角色与权限缓存，后续请求再回源读取新授权。

**代码依据**：UserPermCache.java:63-95；SysUserServiceImpl.java:143-184、364-436；SysRoleServiceImpl.java:96、128、146、188；RedisCacheStore.java:84-110。

**修改理由**：把笼统的“修改后需使权限缓存失效”改为当前组件的真实路径：事务提交后清理、后续回源读取；用户与角色两类写路径均已覆盖。

**是否仍待作者核实**：否

### 段落 207：3.1.2 测评方案表说明

**原句**

> 测评方案表保存方案及学年等信息，提供结果记录的归属。当前实时计算使用枚举中的五维权重，而非直接采用页面任意传入的权重。表结构可存储的配置与当前服务开放的计算方式需要分别理解。

**改后句**

> 初始化脚本保留了assess_scheme、assess_dimension等表，当前Java代码未读取这些方案配置。实时计算直接使用AssessDimensionCode枚举中的五个维度、权重和基础分：A、C、D、E基础分为60，B基础分为0。表结构可存储的配置与当前服务实际采用的口径需要分别理解。

**代码依据**：AssessDimensionCode.java:14-25；AssessServiceImpl.java:324-357；src/main/java和mapper中检索不到assess_scheme配置读取；init-full.sql中的assess_scheme建表。

**修改理由**：原文称方案表提供结果记录的归属；改为脚本保留assess_scheme/assess_dimension结构，实时计算用枚举，避免把脚本DDL当作运行期依赖。

**是否仍待作者核实**：否

### 段落 209：3.1.2 测评结果表说明

**原句**

> 结果表记录某次测评的总分及排名，主要用于历史复核，与实时成绩查询有所不同。PU来源更新后，实时计算可以变化；已保存或发布的历史结果则需通过明确的业务操作处理，避免旧结论失去对应依据。

**改后句**

> assess_result表由初始化脚本定义，字段覆盖方案、学生、总分、班级排名、学院排名和状态等；当前实时成绩由AssessServiceImpl.scorePage和scoreOf按参评花名册、status为3的PU明细及人工B成绩即时计算，不读取该表。Java代码中也未检索到向该表写入或发布结果的业务方法，论文不把它描述为已启用的历史快照功能。

**代码依据**：AssessServiceImpl.java:78-133、207-234、300-386；init-full.sql:314-332；src/main/java和mapper无结果表访问；AssessScoreVO.java。

**修改理由**：原文把assess_result描述为历史复核快照；改为列出实际字段范围并说明当前Java代码未读写、无发布方法。

**是否仍待作者核实**：否

### 段落 211：3.1.2 测评结果维度表说明

**原句**

> 维度结果保存原始PU分、基础分、权重和加权得分，使复核人员能够从总分追查各项组成。它与结果主表存在重复信息，但这里保留的是同一次计算的快照，不承担实时同步来源数据的职责。

**改后句**

> assess_result_dimension表定义了raw_value、base_score、score、weight、weighted_score等列，但当前Java代码没有读写它。实时查询返回的维度明细由AssessServiceImpl.buildLiveScoreRows在内存中组装，包含原始PU、基础分、权重和加权得分；这些对象不是写入数据库的快照，也不能从该表复核历史计算。

**代码依据**：AssessServiceImpl.java:300-386、440-455；init-full.sql:335-352；src/main/java和mapper无assess_result_dimension访问；AssessScoreDimensionVO.java。

**修改理由**：原文称维度结果保存快照供复核；改为表列由脚本定义，实时明细是内存对象，不能从该表复核历史计算。

**是否仍待作者核实**：否

### 段落 228：3.1.2 密钥与冗余数据说明

**原句**

> 模型服务的密钥只在服务端调用时使用，列表和论文不展示实际取值。数据库中的冗余还需按用途区分：申请金额和发布结果描述当时情况，学生当前归属则通过档案查询。二者更新要求不同，不能按同一种同步方式处理。

**改后句**

> 模型服务的密钥只在服务端调用时使用，列表和论文不展示实际取值。数据库中的冗余按用途区分：aid_application在提交时保存项目amount与困难等级，供后续审核解释当时条件；学生当前班级和学院仍通过档案与班级关联查询。前者是提交快照，后者跟随当前归属变化，不宜按同一种同步方式处理。

**代码依据**：AidServiceImpl.java:530-541（amount、difficultyLevel快照）；AssessPuQueryMapper.xml:6-30（当前学生班级/学院联表）；init-full.sql的aid_application列。

**修改理由**：原文把“发布结果”列为与申请金额并列的快照；改为只保留有代码依据的申请提交快照与当前归属查询，删除无运行期依据的发布快照表述。

**是否仍待作者核实**：否

### 段落 234：3.1.2 规范化与审核关联说明

**原句**

> 档案通过账号标识关联登录身份，申请通过学生和项目标识定位业务主体。测评结果再以方案、学生及维度组织明细。模型配置和知识文档分表保存，也避免文档名称随每个模型重复维护。这样的划分减少了非键属性之间的传递依赖。

**改后句**

> 档案通过user_id关联登录身份，申请以学生和项目主键定位业务主体，aid_review再以biz_type和biz_id关联资助申请或困难认定。assess_result、assess_result_dimension等结果表虽然在脚本中按方案、学生和维度设计，当前运行路径并不读写这些表。模型配置和知识文档分表保存，也避免文档名称随每个模型重复维护；这样的划分减少了非键属性之间的传递依赖。

**代码依据**：AidReviewMapper.xml；AidServiceImpl.java:683-691（bizType、bizId）；init-full.sql中aid_review结构；src/main/java和mapper无assess_result系列访问。

**修改理由**：原文笼统说审核记录以类型和编号关联、测评结果以方案等组织；改为aid_review的biz_type/biz_id及结果表仅脚本保留。

**是否仍待作者核实**：否

### 段落 235：3.1.2 快照字段说明

**原句**

> 规范化并不意味着删除全部快照字段。申请金额、测评维度分和发布排名需要解释当时的结论，因此保存提交或计算时的值；后来的来源变化不直接覆盖历史记录。各类业务编号是否唯一，则按活跃记录范围和具体约束判断，而非统一视为全局身份。

**改后句**

> 规范化并不意味着删除全部快照字段。aid_application的金额和困难等级是提交时的快照，pu_import与pu_import_category保留截图来源、识别结果和审核结论，供计分追溯；项目调整或来源变化不直接改写这些记录。测评的维度分和排名当前只在查询时计算，未写入assess_result及assess_result_dimension。各类业务编号是否唯一，则按活跃记录范围和具体约束判断，不统一视为全局身份。

**代码依据**：AidServiceImpl.java:530-541；PuImportServiceImpl.java:130-170、219-259；AssessServiceImpl.java:300-386；init-full.sql:314-371、2297。

**修改理由**：原文把测评维度分、发布排名与申请金额并列为保存的快照；改为只对有代码依据的aid_application、PU批次/分类明细作快照说明，并明确测评仅实时计算。

**是否仍待作者核实**：否

### 段落 237：3.1.3 一致性与迁移边界

**原句**

> 申请与审批过程采用一对多关系，增加审批层级时无需为每一级另加意见字段。组织信息以主键连接，名称调整也不要求修改所有申请。导入来源字段和测评快照有所不同，它们保留冗余是为了复核，不以实时更新为目标。

**改后句**

> 申请与审批过程采用一对多关系，增加审批层级时无需为每一级另加意见字段。组织信息以主键连接，名称调整也不要求修改所有申请。学生导入来源字段保留原值，是为了核对招生资料，不以跟随当前基础数据更新为目标；测评结果表则只保留在初始化脚本中，当前Java代码未读写。

**代码依据**：AssessServiceImpl.java:78-157（实时生成）；src/main/java和mapper无结果表访问；StuStudentServiceImpl.java的招生导入字段与导入流程。

**修改理由**：原文继续把测评快照和导入来源并列；改为导入来源保留原值、测评结果表只在脚本中，避免与运行期事实混淆。

**是否仍待作者核实**：否

### 段落 247：3.3 核心业务概要设计

**原句**

> 各模块共用学生档案标识，但分别维护自己的处理状态。PU审核确认的明细进入测评计算，请假和资助则保留独立的申请与审核记录。需要跨模块取得数据时通过服务接口读取，AI请求在此之外组织任务材料，不负责提交业务事务。

**改后句**

> 各模块共用学生档案标识，但分别维护自己的处理状态。PU审核确认的明细进入测评计算，请假和资助则保留独立的申请与审核记录。跨模块取数通过服务方法完成；AI助手通过AiBusinessQueryMapper和AssessService读取授权范围内的记录，返回查询结果，不提交申请、审批或分数变更。

**代码依据**：AiBusinessToolService.java:20-24、403-417；AiChatServiceImpl.java:283-309；AssessServiceImpl.java:190-234；AiBusinessToolService.java:181-183（readOnly事务）。

**修改理由**：原文说AI“在此之外组织任务材料，不负责提交业务事务”；现行AI工具可只读查询业务记录，故改为说明其通过Mapper/AssessService读取、仍不提交业务写入。

**是否仍待作者核实**：否

### 段落 301：4.2.3 学生档案验收说明

**原句**

> 本模块验收对应第5章的查询、导入及归档场景。检查内容包括归档日志能否正确返回，以及归档后历史申请是否仍能通过原学生标识查询。

**改后句**

> 本模块现有自动化用例覆盖查询、建档、编辑、删除和Excel导入导出；现有测试类未见归档场景用例，归档日志返回及归档后历史申请查询仍需补充验证。

**代码依据**：StuStudentServiceTest.java（22个@Test，无归档测试）；src/test/java中grep不到archive/归档；StuStudentServiceImpl.java:828-846、903-915；StuStudentMapper.xml:276-286。

**修改理由**：原文称验收覆盖归档日志和历史申请查询，现有测试类没有归档用例；改为如实说明已覆盖的查询/建档/编辑/删除/Excel范围，并标出归档需补测。

**是否仍待作者核实**：是：归档场景需要补测后再声称验收

### 段落 344：4.6.1 综测汇总与B维度

**原句**

> 测评使用A、B、C、D、E五个维度，权重分别为20%、40%、10%、10%和20%。A、C、D、E在基础分上累加已审核生效的PU成绩；文化素质维度B尚未接入学业成绩，当前按零参与计算，并在结果中显示待接入状态。

**改后句**

> 测评使用A、B、C、D、E五个维度，权重分别为20%、40%、10%、10%和20%。A、C、D、E在基础分60上累加已审核生效的PU成绩，负的维度合计按零计入；B维度不读取PU，也不自动从教务系统同步，具备assess:culture:edit权限的人员通过saveCultureScore按学生和学年录入最终成绩。未录入时暂按0分计入并返回pending提示，录入0分则是有效成绩。

**代码依据**：AssessServiceImpl.java:136-157、300-386；AssessDimensionCode.java:14-25、58-61；AssessCultureScoreTest.java:58-163；AssessCultureScoreSqlTest.java；AssessController.java:57-64。

**修改理由**：原文把B维度写成“尚未接入学业成绩、按零参与、待接入”；改为区分“未实现自动同步”与“已实现人工录入最终成绩”，并写清权限、校验、pending与有效0分。

**是否仍待作者核实**：否

### 段落 353：4.6.3 pending与映射版本

**原句**

> 维度中的pending表示该项数据源尚未接入，与查询失败无关。PU维度保留各类别明细，再汇总为维度分；用户能够据此查看总分变化来自哪一类成绩。分类映射版本随计算结果解释其采用的规则。

**改后句**

> 维度中的pending只表示B维度最终成绩未录入，与查询失败无关。PU维度保留各类别的puScore与itemCount明细，再汇总为维度分；用户能够据此查看总分变化来自哪一类成绩。查询按AssessMappingVersion.CURRENT关联assess_pu_category_mapping，映射版本没有随成绩VO返回。

**代码依据**：AssessServiceImpl.java:300-386；AssessMappingVersion.java:8-10；AssessScoreVO.java、AssessScoreDimensionVO.java（无mappingVersion字段）；AssessPuQueryMapper.xml:44-48。

**修改理由**：原文称pending表示数据源尚未接入、分类映射版本随结果解释；现行pending仅指B维度未录入，VO不返回映射版本；改为按现行字段与固定CURRENT版本说明。

**是否仍待作者核实**：否

### 段落 355：4.6.3 PU负值口径

**原句**

> 当前综测测试已按截图批次和九类明细重建数据来源，替换生效、不重复计分及本人查询范围在第5章说明。计算中PU合计小于零时截为零，这一规则虽已写入代码，正式使用前仍需与适用制度核对。

**改后句**

> 当前综测测试已按截图批次和九类明细重建数据来源，替换生效、不重复计分及本人查询范围在第5章说明。各PU维度原始合计小于零时按零计入，这一规则虽已写入代码，正式使用前仍需与适用制度核对。

**代码依据**：AssessServiceImpl.java:336-354（各PU维度rawSum小于0归零）；AssessServiceTest.java相关断言。

**修改理由**：原文“PU合计小于零时截为零”易被理解为总分整体截断；实际是各PU维度原始合计先归零，改为准确表述。

**是否仍待作者核实**：否

### 段落 362：4.7.1 菜单授权与缓存清理

**原句**

> 菜单授权先替换角色菜单关系，再使权限缓存失效。前一步改变数据库事实，后一步让已有会话在后续校验时读取新权限。当前实现直接清除全部用户缓存，以降低遗漏撤权的风险；用户规模扩大后，可再按角色持有者缩小失效范围。

**改后句**

> 菜单授权在同一个数据库事务内整组替换角色菜单关系。权限缓存由UserPermCache.evictAllUsers()注册afterCommit回调，数据库提交后才清理，回滚不会触发清理。当前实现直接清除全部用户缓存，以降低遗漏撤权的风险；Redis删除失败只记录日志，旧值受60秒TTL约束；用户规模扩大后，可再按角色持有者缩小失效范围。

**代码依据**：SysMenuServiceImpl.java:64-76；UserPermCache.java:63-95；RedisCacheStore.java:84-110；SysMenuServiceTest.java:67-104。

**修改理由**：原文把菜单替换与缓存失效写成先后两个同层动作；改为说明事务内整组替换、afterCommit注册与提交后Redis删除，同时保留原有全量清理和后续缩小范围的说明。

**是否仍待作者核实**：否

### 段落 369：4.7.3 数据库事务与缓存

**原句**

> 数据库回滚只覆盖本地写入，缓存失效并不天然属于同一事务。若缓存服务异常，权限何时重新读取、用户收到何种反馈还需单独测试。授权修改成功与缓存处理成功应分别核对，不能仅凭数据库记录推定会话已经更新。

**改后句**

> 数据库回滚不会触发afterCommit清理，Redis删除也不与数据库写入构成同一个原子事务；清理失败发生在提交后，需另行重试或核对。授权修改成功与缓存处理成功应分别核对，不能仅凭数据库记录推定会话已经更新。

**代码依据**：UserPermCache.java:63-95；RedisCacheStore.java:84-110；SysMenuServiceTest.java（未覆盖afterCommit清理失败场景）。

**修改理由**：原文“缓存失效并不天然属于同一事务”不够准确；改为回滚不触发清理、Redis删除不是同一原子事务、失败发生在提交后需重试/核对。

**是否仍待作者核实**：否

### 段落 387：4.9.1 AI业务应用分工

**原句**

> AI作为公共服务为页面提供模型配置、知识检索、流式对话和PU识别。论文将PU、请假、综测、奖助和评优五类用途分开讨论：现有基础能力以组件回归结果说明，各业务页面的扩展则按接入方案说明，不把方案等同于已经上线的流程。

**改后句**

> AI作为公共服务为页面提供模型配置、知识检索、流式对话和PU识别。当前已接通的页面入口包括综测页面内的PU截图识别、应用布局中的全局助手，以及奖助学金和评优管理页对可审核申请行提供的“AI辅助核查”；其余用途仍按方案说明，不把方案等同于已经上线的流程。

**代码依据**：AppLayout.vue:102；AiAssistant.vue；PuImportServiceImpl.java:130-170；useAiAssistant.ts:3-7；AidManageView.vue:949；AwardManageView.vue:594；AiToolRegistry.java:60-71。

**修改理由**：原文把业务页面AI统一说成按接入方案扩展，漏掉已上线的全局助手、PU识别和奖助/评优辅助核查；改为区分已接通入口与仍属方案的部分。

**是否仍待作者核实**：否

### 段落 392：4.9.2 请求授权与工具注册表

**原句**

> 业务场景接入时，请求拟携带场景和记录编号，用户身份由服务端会话取得。服务先核对记录是否可见，再整理模型输入；浏览器提交的标识不能代替授权。当前工具注册表仅保留时间查询、联网搜索等通用工具，读取受限业务记录的工具仍需另行接入检查。

**改后句**

> 用户身份由服务端会话取得。AiChatServiceImpl在请求进入和每次工具调用前重新解析授权，AiToolRegistry只暴露当前角色允许的工具定义并在执行前复核。浏览器提交的学号或申请编号不能代替授权，工具按当前身份的学院、班级或个人范围重新收窄查询。当前工具注册表除get_current_time和web_search外，在app.ai.assistant.business-tools-enabled默认true时，按权限向教职工暴露resolve_student、query_student_basic、query_student_dorm、query_leave_records、query_discipline_records、query_assessment、query_award_records、check_application_eligibility八类只读工具；业务会话禁用web_search，工具不提交审批或改分。

**代码依据**：AiChatServiceImpl.java:92-104、211-309；AiAccessContextResolver.java:28-59；AiToolRegistry.java:39-41、60-71、86-187、199-232；AiBusinessToolService.java:25-42、181-371；application.yml:118-120；AiToolRegistrySecurityTest.java、AiBusinessToolServiceTest.java。

**修改理由**：原文“工具注册表仅保留时间查询、联网搜索”与代码不符；改为八类只读业务工具、默认开关、权限暴露、业务会话禁用web_search及只读边界。原文“拟携带场景和记录编号”的表述也改为当前请求身份与工具授权路径。

**是否仍待作者核实**：否

### 段落 403：5.1 测试环境第1段

**原句**

> 测试分为业务回归、真实数据库并发、基础组件验证和HTTP调用四部分。测试库按基线初始化后加载基础账号及组织、成员、危机事件样例。针对数据前提和现行规则调整的8个测试类重新执行93项用例，其余结果采用各测试类最近一次执行报告，重复运行不重复累计。HTTP流程使用独立端口启动隔离后端，与日常服务分开。

**改后句**

> 本轮测试在本地隔离库重新运行Maven测试，Surefire报告覆盖业务回归、真实数据库并发和基础组件验证；HTTP流程脚本、前端构建脚本与性能采样不在本轮Maven执行范围内，相关结果沿用论文原测试记录。测试库stuwork_manager_test由init-full.sql建表并加载基础种子，再补入测试账号、组织、成员和危机事件样例；application-test.yml把数据源指向localhost的隔离库并关闭Redis相关开关。本轮以mvn -B test运行，并在命令行附加-Djdk.attach.allowAttachSelf=true，使Mockito的Byte Buddy inline mock maker能够完成自附加；pom.xml和源码均未修改。完整汇总见本轮Surefire报告。

**代码依据**：本轮最终运行：target/surefire-reports/TEST-*.xml；src/test/resources/application-test.yml:15-24；src/test/resources/fixtures/README.md；temp日志mvn-test-final.log；命令行附加-Djdk.attach.allowAttachSelf=true；pom.xml未改。

**修改理由**：原第5.1节写在旧报告上的“8类93项、其余复用”口径；改为记录本轮在本地隔离库实际运行Maven、参数、数据库与Redis开关条件。

**是否仍待作者核实**：是：论文如保留原测试环境描述，需作者确认是否接受本地隔离库重跑口径

### 段落 404：5.1 测试环境第2段

**原句**

> 客户端使用Windows 11，处理器为Intel Core i7-13650HX，内存约23.8 GB。后端使用Java 17.0.5、Maven 3.9.6、Spring Boot 4.1.1和Surefire 3.5.6，JUnit Jupiter与Mockito用于断言及模拟。远程MySQL版本为8.0.46，隔离库包含73张业务表。样例另补充7个社团学生账号及档案、5个组织、9条成员岗位关系和2个危机事件；Redis向量测试使用8.4.8实例及随机专用键。业务库不参与测试写入。

**改后句**

> 本轮测试客户端为Windows 11，处理器Intel Core i7-13650HX，内存约23.8 GB；后端使用Java 17.0.5、Maven 3.9.6、Spring Boot 4.1.1和Surefire 3.5.6，JUnit Jupiter与Mockito承担断言及模拟。隔离库运行在本地MySQL 8.0.46上，init-full.sql创建73张业务表和1张ddl_migration_done迁移记录表；样例另补充7个社团学生账号及档案、5个组织、9条成员岗位关系和2个危机事件。application-test.yml关闭Redis会话与业务缓存，AiVectorStoreRedisTest因本机没有支持向量命令的Redis 8而跳过；论文原记录的Redis 8.4.8实例和远程MySQL环境未在本轮复用。

**代码依据**：application-test.yml:15-24；pom.xml:6-8、31、55-57、119-123、149-153；final Surefire；实测information_schema.tables在stuwork_manager_test为74（含ddl_migration_done，排除后73张业务表）；fixtures/README.md。

**修改理由**：原文环境为远程MySQL与Redis 8.4.8；本轮实际为本地MySQL 8.0.46、Redis关闭、1张迁移记录表另计，故改为本轮真实环境并说明未复用原环境。

**是否仍待作者核实**：是：原远程环境/Redis实例未复用，需作者确认论文采用哪套环境记录

### 段落 405：5.1 测试环境第3段

**原句**

> 业务用例采用test配置，数据源通过进程环境变量指定到隔离库。Service与Mapper测试检查返回值、持久化状态和异常，多数写入在用例结束后回滚。真实MySQL双事务用例验证评优名额竞争，Redis用例完成向量写入、检索和删除；HTTP用例另检查认证、首次改密、申请、审批及文件导出。不同层次的测试分别保存结果。

**改后句**

> 业务用例采用test配置，数据源由application-test.yml指向隔离库；Service与Mapper用例核对返回值、数据库写入和业务异常，多数写入在用例结束后回滚。真实MySQL双事务用例在设置AWARD_CONCURRENCY_JDBC_URL后纳入本轮，用来验证评优名额竞争；Redis向量集成用例因本机缺少Redis 8向量能力被跳过。HTTP流程与文件导出的论文原测试结果见5.4；不同层次的结果分开保存。

**代码依据**：application-test.yml；AwardReviewQuotaMysqlTest.java:30-39（@EnabledIfEnvironmentVariable）；AiVectorStoreRedisTest.java:32-44（Assess.skip条件）；final Surefire；5.4原稿。

**修改理由**：原文把真实MySQL双事务、Redis与HTTP用例都写成已完成；本轮设置AWARD_CONCURRENCY_JDBC_URL后并发用例通过，Redis集成跳过，HTTP/性能未重跑，改为分别说明。

**是否仍待作者核实**：是：HTTP流程与文件导出仍需原记录/重测支持

### 段落 407：5.2 测试用例设计第1段

**原句**

> 表5-1按22条典型场景组织需求、前置数据、操作步骤和实际结果。测试先检查场景资料是否齐全，再核对现行规则和实际写入，避免把缺少样例误判为业务失败。奖项窗口、菜单名称及征兵日期分别按已确认的状态和展示要求设置预期，统计以实际报告为准。

**改后句**

> 表5-1按22条典型场景组织需求、前置数据、操作步骤和实际结果，场景编号与JUnit类并非一一对应。本轮执行前先核对账号、组织、成员、危机事件等样例是否齐全，再检查现行规则和实际写入。奖项申报窗口、菜单显示名称和征兵日期等断言分别使用代码确认的状态、名称和日期格式；具体执行成绩以第5.3节引用的本轮Surefire报告为准，不再沿用论文原测试记录中的汇总数字。

**代码依据**：final Surefire reports；表5-1（未改）；test classes与test profile。

**修改理由**：把“统计以实际报告为准”具体到本轮报告，并明确不再沿用旧汇总数字；表5-1仍为原场景表。

**是否仍待作者核实**：是：表5-1未随本轮报告逐项修订

### 段落 410：5.2 测试用例设计第2段

**原句**

> 各测试类最近一次执行结果合计455个实例，455项全部通过，断言失败、执行异常和跳过均为0。表5-1按业务场景归纳，不与JUnit实例数逐项等同。PU测试在数据库中建立截图批次和九类明细，经PuImportService.approve生效后核对综测分值，测试分值由夹具给定。

**改后句**

> 本轮Maven测试的Surefire报告合计562个测试实例，其中561项通过、0项失败、0项错误、1项跳过；跳过的AiVectorStoreRedisTest要求本机Redis 8向量命令支持，本轮环境未提供。表5-1按业务场景归纳，不与JUnit实例数逐项等同。PU测试在隔离库中建立截图批次和九类明细，经PuImportService.approve生效后核对综测分值，测试分值由夹具给定。

**代码依据**：final Surefire reports：tests=562, failures=0, errors=0, skipped=1；AssessServiceTest、PuImport相关测试。

**修改理由**：把旧“455项全部通过”改为本轮562/561/1的Surefire汇总，保持表5-1不逐项等同的说明。

**是否仍待作者核实**：否

### 段落 412：5.3 系统功能测试引言

**原句**

> 补齐样例并调整已确认的测试预期后，8个相关测试类的93项用例全部通过，Maven以BUILD SUCCESS结束。将各测试类最近一次报告合并，455个测试实例均通过。组织与成员使用完整的账号、档案和岗位关系，危机查询具备事件和处置记录，仪表盘回退用例自行建档；征兵日期统一为yyyy-MM-dd，菜单断言使用“奖助学金管理”。图5-1展示报告执行界面，统计采用本节汇总结果。

**改后句**

> 在本地隔离库补齐账号、档案、组织与成员、危机事件样例后，本轮Maven执行到BUILD SUCCESS；Surefire报告562个实例中通过561项、跳过1项，没有失败或错误。跳过的是仅在本机有Redis 8向量服务时执行的AiVectorStoreRedisTest。论文原测试记录中的93项、455项等汇总不再作为当前实测数字；HTTP流程和性能采样因本轮未复测，仍在5.4注明为论文原测试记录。图5-1展示原报告执行界面，统计不按截图重复计数。

**代码依据**：本轮最终日志mvn-test-final.log；final Surefire reports；原稿5.3旧数字来源仅见原稿。

**修改理由**：原“8个测试类93项+455项全部通过”不能作为当前实测；改为本轮562项、561通过、1跳过，并把旧汇总与未复测部分明确归入论文原测试记录。

**是否仍待作者核实**：是：图5-1仍为原测试截图，建议作者选择保留标注或重拍

### 段落 415：5.3 图5-1至图5-4说明

**原句**

> 图5-1至图5-4展示报告读取、综测断言和隔离数据结构检查的操作界面。图示保留原有内容，当前结果以本节列出的实例统计、异常及报告文件为准；界面展示不作为额外测试实例重复计数。

**改后句**

> 图5-1至图5-4为论文原测试记录的界面截图，用于说明报告读取、综测断言和隔离数据结构检查的操作方式；本轮没有逐页重拍截图，报告数值以第5.3节和Surefire汇总为准。界面展示的旧结果不作为额外实例或当前结果重复引用。

**代码依据**：原稿图片与图注；本轮未重拍；final Surefire reports。

**修改理由**：原文说“当前结果以本节列出...为准”；由于图未更新，改为明确图片是论文原记录，数值以本轮Surefire汇总为准。

**是否仍待作者核实**：是：建议重拍与当前报告一致的界面截图

### 段落 417：5.3.1 第1段

**原句**

> 学生档案服务22项全部通过。手机号按现行业务规则完整返回，详情与列表采用相同预期；身份证仍按原规则脱敏。对星号占位值的防覆盖检查作为旧客户端兼容保护保留。学生Excel导入导出7项全部通过，覆盖有效行处理、错误反馈和文件生成。

**改后句**

> 学生档案服务测试22项在本轮全部通过。手机号按现行规则在列表与详情中完整返回，身份证仍脱敏；对星号占位值的防覆盖保护继续保留。学生Excel导入导出7项全部通过，覆盖有效行处理、错误反馈和文件生成。

**代码依据**：StuStudentServiceTest.java（22个@Test）；StuStudentExcelTest.java（7个@Test）；final Surefire reports（两测试类均通过）。

**修改理由**：原数字与本轮一致；按B9去排比，合并陈述并保持手机号、身份证与旧客户端兼容事实。

**是否仍待作者核实**：否

### 段落 418：5.3.1 第2段

**原句**

> 请假申请和审批18项中18项通过、0项断言失败、0项执行异常、0项跳过；资助16项中16项通过、0项断言失败、0项执行异常、0项跳过。这些用例通过时间、节点、数据范围、困难等级及名额条件检查相应分支，并结合数据库状态及通知记录判断是否成功。

**改后句**

> 请假申请与审批18项、资助16项在本轮均全部通过，失败、错误和跳过均为0。用例覆盖时间计算、审批层级、数据范围、困难等级和名额条件，并结合数据库状态及通知记录核对结果。

**代码依据**：LeaveApplyServiceTest.java（10个@Test）；LeaveApproveServiceTest.java（8个@Test）；AidServiceTest.java（16个@Test）；final Surefire reports。

**修改理由**：原18项=10+8、16项均与本轮一致；合并零失败/零异常排比为一处汇总，保留测试覆盖点。

**是否仍待作者核实**：否

### 段落 422：5.3.2 第1段

**原句**

> 综测五项测试均通过。原夹具仍向已取消的来源写入积分，因而只能得到36.00基础分；修改后直接建立截图批次和分类明细，并经正式审核服务生效。A、C、D、E的PU值为15、8、45、20时得到48.30分，仅A有10分时得到38.00分。其余断言核对无截图的36.00分、旧批次替换及本人范围和排名一致性。待审核、驳回、识别失败、已替换、跨学年和类别9等排除条件也在计分场景中检查，图5-3为IDEA复测记录。

**改后句**

> 综测相关用例共15项，均在本轮通过：AssessServiceTest 5项、AssessCultureScoreTest 9项，另有AssessCultureScoreSqlTest 1项核对B成绩的按学年upsert、历史学年查询和范围过滤。A、C、D、E的PU值分别为15、8、45、20时总分48.30，仅A维10分时总分38.00，无截图的实时基础分为36.00；这些用例还核对截图批次经PuImportService.approve生效、旧批次被替换后不重复计分、跨学年和类别9不进入五维等条件。新增用例验证了B维度按40%计入：B录入85.50时加权34.20、总分70.20，B录入90时总分72.00并改变班级名次；0分录入的pending为false，未录入时为true；无编辑权限、越权学生、负分或超过两位小数的输入均被拒绝。

**代码依据**：AssessServiceTest.java（5个@Test）；AssessCultureScoreTest.java（9个@Test）；AssessCultureScoreSqlTest.java（1个@Test）；final Surefire reports；AssessCultureScoreTest.java:58-163；AssessServiceTest.java相关断言。

**修改理由**：原稿只写综测五项；现行测试新增B维度人工录入9项和SQL/映射1项，改为15项并按实测列出B成绩、权限和输入校验结果。

**是否仍待作者核实**：否

### 段落 423：5.3.2 第2段

**原句**

> 评优核心流程4项中4项通过、0项断言失败、0项执行异常、0项跳过；名额保护模拟与真实MySQL双事务测试4项中4项通过、0项断言失败、0项执行异常、0项跳过。奖项窗口用例先建立已发布项目，再将申报期限设为已结束，确认请求被时间条件拒绝且没有新增申请。双事务用例让两个请求在旧快照下竞争最后一个名额，检查仅一个批准成功。

**改后句**

> 评优核心流程4项、名额保护模拟3项和真实MySQL双事务用例1项在本轮均通过，失败、错误和跳过均为0。奖项窗口用例先建立已发布项目，再把申报期限设为已结束，确认申请被时间条件拒绝且没有新增记录；双事务用例让两个请求在旧快照下竞争最后一个名额，检查仅一个批准成功。

**代码依据**：AwardServiceTest.java（4个@Test）；AwardReviewQuotaTest.java（3个@Test）；AwardReviewQuotaMysqlTest.java（1个@Test，设置AWARD_CONCURRENCY_JDBC_URL后通过）；final Surefire reports。

**修改理由**：原4+4项通过与本轮一致（模拟3+真并发1）；去除重复“三零”排比，保留奖项窗口与双事务竞争检查内容。

**是否仍待作者核实**：否

### 段落 429：5.3.3 第1段

**原句**

> AI文档提取、请求构造、流式解析、文本分块、工具参数解析和向量计算23项中23项通过、0项断言失败、0项执行异常、0项跳过；Redis向量集成1项中1项通过、0项断言失败、0项执行异常、0项跳过。前端生产构建及导航、主题、操作可见性、页头四组脚本均完成，构建保留包体积提示。前端脚本不计入JUnit实例总数。

**改后句**

> AI相关测试共112项，本轮通过111项、跳过1项，失败和错误均为0；跳过的是需要本机Redis 8向量服务的AiVectorStoreRedisTest。其余用例覆盖文档提取、请求构造、流式解析、文本分块、工具参数解析、业务工具的权限与数据范围、对话流程、附件处理、向量计算等。前端生产构建及导航、主题、操作可见性、页头四组脚本没有在本轮重跑，其完成情况属于论文原测试记录，不计入JUnit实例总数。

**代码依据**：final Surefire reports：modules.ai共23个测试类、112项，111通过、1跳过；AiVectorStoreRedisTest.java:32-44为跳过条件；前端生产构建与页面脚本不在本轮Maven执行范围。

**修改理由**：原AI组件23项、Redis 1项数字已过时；改为112项与111通过/1跳过，并明确前端脚本未重跑、仍为原记录。

**是否仍待作者核实**：是：前端构建与页面脚本未重跑，若论文要称当前结果需作者补跑

### 段落 430：5.3.3 第2段

**原句**

> 组织及成员相关45项、危机处理13项、仪表盘3项、征兵27项和菜单5项均通过。就业升学35项、入党档案及发展同步31项也通过。组织样例脚本支持重复加载，测试库初始化工具统一加载账号、组织和事件，避免新建测试库后缺少前置数据。所有样例写入限定在隔离测试库，不修改业务环境。

**改后句**

> 组织及成员相关45项、危机处理13项、仪表盘3项、征兵27项和菜单5项在本轮均通过；就业升学35项、入党档案及发展同步31项也通过。组织样例脚本支持重复加载；本轮依照fixtures说明为隔离库补充账号、组织与事件样例，没有连接开发或生产库。

**代码依据**：final Surefire reports：org 4个测试类45项、CrisisServiceTest 13项、DashboardServiceTest 3项、EnlistServiceTest 27项、SysMenuServiceTest 5项、EmploymentServiceTest 35项、party 3个测试类31项；fixtures/README.md；本轮本地隔离库。

**修改理由**：原各模块数字与本轮报告一致；把“测试库初始化工具统一加载”改为本轮按fixtures说明加载，避免把已不在工作区的工具写成现成可用。

**是否仍待作者核实**：否

### 段落 432：5.4 性能测试第1段

**原句**

> 性能测试由本机HTTP客户端访问独立启动的后端，后端连接远程隔离MySQL。负载按相近比例混合学生列表、请假审批列表和违纪列表三类只读请求，先预热，再分别使用10、30、50个线程发出50、150、250次请求。计时覆盖本机HTTP、认证拦截、业务查询和数据库网络往返，不包含浏览器渲染及外部模型调用。

**改后句**

> 性能测试由本机HTTP客户端访问独立启动的后端，后端连接远程隔离MySQL；负载混合学生列表、请假审批列表和违纪列表三类只读请求，先预热，再分别以10、30、50个线程发出50、150、250次请求。计时覆盖本机HTTP、认证拦截、业务查询和数据库网络往返，不含浏览器渲染及外部模型调用。上述流程与参数属于论文原性能测试记录，本轮只重跑了Maven测试，未重新采集这组性能数据。

**代码依据**：原稿5.4记录；本轮未执行HTTP客户端负载脚本；无新性能报告。

**修改理由**：测试数字规则要求区分原记录与当前实测；保留原方法、线程和请求数描述，补明本轮只重跑Maven、未重新采样。

**是否仍待作者核实**：是：需作者提供原性能测试原始记录或重测

### 段落 435：5.4 性能测试第2段

**原句**

> 10线程时，P50、P95、P99分别为555.351、762.72、796.148毫秒，吞吐量为15.79次/秒，50个样本中0次错误；30线程时，P50、P95、P99分别为1262.505、1945.904、2094.685毫秒，吞吐量为21.23次/秒，150个样本中0次错误；50线程时，P50、P95、P99分别为1607.457、3542.25、3996.254毫秒，吞吐量为24.61次/秒，250个样本中0次错误。这些数值来自小规模隔离数据和单轮采样，用于观察线程增加后的请求耗时，不作为生产容量承诺。

**改后句**

> 论文原性能测试记录中，10线程时P50、P95、P99分别为555.351、762.72、796.148毫秒，吞吐量15.79次/秒，50个样本0错误；30线程时相应为1262.505、1945.904、2094.685毫秒，吞吐量21.23次/秒，150个样本0错误；50线程时为1607.457、3542.25、3996.254毫秒，吞吐量24.61次/秒，250个样本0错误。本轮未复测这组数据，且其来自小规模隔离数据和单轮采样，只能说明该次观测，不能当作生产容量承诺。

**代码依据**：原稿5.4记录；本轮未复测；无新性能报告。

**修改理由**：保留全部毫秒、吞吐量、样本与错误数，仅加“论文原性能测试记录”来源标注，并将“观察耗时”限定修改得更明确，不改变数值。

**是否仍待作者核实**：是：同上，原数值尚无本轮报告支持

### 段落 436：5.4 性能测试第3段

**原句**

> HTTP流程检查共记录19项断言，19项通过、0项失败，涉及登录、强制改密、学生建档、请假提交与批准、非法时间、越权拦截及Excel文件结构。图5-5保留数据库采样界面的示例，当前HTTP分位数与吞吐量采用本节实测值。接口耗时与外部模型生成质量分别评价，不相互替代。

**改后句**

> 论文原HTTP流程检查共记录19项断言，19项通过、0项失败，涉及登录、强制改密、学生建档、请假提交与批准、非法时间、越权拦截及Excel文件结构。本轮未复测HTTP流程与数据库采样，因此这些数字仅作为论文原测试记录；接口耗时与外部模型生成质量分别评价，不相互替代。

**代码依据**：原稿5.4记录；本轮未复测HTTP流程与数据库采样；无新报告。

**修改理由**：原文用“当前HTTP分位数与吞吐量采用本节实测值”与未复测状态冲突；改为原记录并保留19项断言内容。

**是否仍待作者核实**：是：HTTP流程与数据库采样需补跑或提供原始报告

### 段落 438：5.5 测试结论

**原句**

> 按各测试类最近一次报告汇总，455项全部通过，无断言失败、执行异常或跳过。其中，组织、危机、仪表盘、征兵和菜单相关93项在补齐场景数据及对齐规则后通过，PU计分、请假、资助和评优等按各自断言核对。HTTP流程19项断言和450次混合只读请求也通过。测试结论针对现有用例及样本条件，不用于推定外部模型回答质量或生产容量。

**改后句**

> 本轮Maven重跑共562项：561项通过、1项跳过，失败和错误均为0；跳过项为需要Redis 8向量服务的AiVectorStoreRedisTest。HTTP流程19项断言与10、30、50线程共450次混合只读请求，以及此前各测试类的455项汇总，属于论文原测试记录，本轮没有复测，故不作为当前实测结果。上述两类结果都只适用于各自的受测数据与条件，不能据此推定外部模型回答质量或生产环境容量。

**代码依据**：final Surefire reports；原稿5.3/5.4旧记录；本轮未复测HTTP与性能。

**修改理由**：改为分别报告本轮Maven结果与原HTTP/性能记录，不将未复测数字当当前结论，保留适用条件限定。

**是否仍待作者核实**：是：原HTTP、性能和旧汇总的原始报告需作者留存

### 段落 441：6.1 研究工作与阶段成果第1段

**原句**

> 本文从学生资料被多项业务反复使用的问题出发，选择七项核心业务说明需求、数据关系和实现过程。系统通过学生标识连接档案与申请，以角色权限和组织归属限制操作范围。实现讨论集中在审核记录、状态变化和数据来源如何对应，而不只是列出页面功能。

**改后句**

> 本文以学生档案为跨模块线索，讨论学生档案、请假、PU成绩录入、综合素质测评、奖助学金、评奖评优和AI辅助七项业务。各模块在档案标识之上分别维护申请、审核和状态记录：请假审批同时比较status与current_level，资助批准在锁定项目行后核对名额，评优在二审通过前检查项目状态和已批准人数。这些约束落在具体服务方法和SQL条件中，论文因此能够说明谁能操作、在什么条件下写入，以及并发或异常失败时会留下什么记录。

**代码依据**：StuStudentServiceImpl.java:828-846、903-915；LeaveApplyServiceImpl.java:217-284；AidServiceImpl.java:796-879；AwardServiceImpl.java:278-343；AssessServiceImpl.java:78-386。

**修改理由**：原文为“本文从……出发、系统通过……”的总分式；改为用档案关联、请假cas、资助名额锁、评优二审锁和综测取数概括实际约束。

**是否仍待作者核实**：否

### 段落 442：6.1 研究工作与阶段成果第2段

**原句**

> 本阶段调整的重点是PU来源。截图上传、异步识别、教师审核和新旧批次替换组成了可追溯的录入过程，综测直接使用生效明细计算，原活动发布和积分发放已移除。模型负责提取信息，教师确认来源，程序完成计分，各环节分别保留可检查的结果。

**改后句**

> 本阶段对PU来源和综测口径的调整最集中。学生本人只能上传JPG或PNG截图，服务端完成异步识别后进入待审核；教师批准时先把同一学生同一学年的旧生效批次标为已替换，再把当前批次设为生效，两步位于同一事务。综测只汇总status为3的PU明细并即时计算。B维度已提供人工录入路径：具备assess:culture:edit权限的人员可按学生和学年保存最终成绩，只有未录入时才暂按0分计入并标记pending。活动发布和积分发放已从当前实现移除；模型负责提取截图信息，教师确认来源，计分、排名和资格结论仍由业务规则或授权人员决定。

**代码依据**：PuImportServiceImpl.java:130-170、219-259；AssessServiceImpl.java:78-157、300-386；AssessCultureScoreMapper.xml；AssessController.java:57-64；PuImportMapper.xml:153-178。

**修改理由**：原文重在PU来源；补充B维度人工录入这一阶段实质变化，并保留模型提取、教师确认、程序计分的边界。

**是否仍待作者核实**：否

### 段落 444：6.2 不足与后续工作第1段

**原句**

> 当前需要完善的是业务能力边界。综测B维度需要接入学业成绩，评优需要继续接入跨模块资格判断，其他AI场景按接入方案推进。测试基线已补齐相关账号与业务样例；后续规则变化时，仍需同时更新场景数据、断言和说明，避免沿用旧名称或旧格式。

**改后句**

> 当前较明显的缺口在数据来源和资格规则。综测B维度虽可人工录入，但尚未自动从教务系统同步学业成绩，未录入时总分只是暂按0分的中间结果，不宜直接作为最终排序依据；评优的跨模块资格条件也没有版本化规则，审核前只能做名额与状态检查，处分、评奖和综测事实仅作为AI辅助核查材料供人工判断。请假材料缺项提示、评优事迹材料整理等AI场景尚未形成独立页面流程。测试基线已补齐账号、组织与危机事件样例；规则变化后仍需同步更新场景数据、断言和说明。

**代码依据**：AssessServiceImpl.java:136-157、300-386（B可人工录入但无教务同步代码）；AwardServiceImpl.java:190-233、278-343；AiBusinessToolService.java:25-42、167-177、284-355；src/main/java检索不到教务同步实现。

**修改理由**：原文仍写“B维度需要接入学业成绩”，容易被理解为B没有录入路径；改为准确区分“未自动同步”与“已人工录入”，并把AI未接入场景收窄为无独立页面流程的部分。

**是否仍待作者核实**：否

### 段落 445：6.2 不足与后续工作第2段

**原句**

> 后续工作先接入学业数据及跨模块条件，再为新增路径补充用例并执行回归。现有样例与测试脚本作为隔离环境的基础，HTTP采样用于比较相同数据和负载下的变化。源码、数据库、说明和截图按同一版本维护，部署升级仍先在隔离环境检查。

**改后句**

> 后续优先补上学业成绩与评优资格规则，再为新增判断路径补充用例并执行回归。现有样例与测试脚本作为隔离环境的基础；HTTP采样只能在相同数据和负载下用于比较变化，不能代替分级容量测试。源码、数据库、说明和截图应按修订后的同一版本维护，部署升级先在隔离环境核对。

**代码依据**：规划性表述，依据原稿与现有测试边界；本轮重跑结果见final Surefire reports。

**修改理由**：保留后续补测试、版本一致和隔离升级的限定；改“先……再……”节奏，并说明HTTP采样不能代替容量测试。

**是否仍待作者核实**：否

### 段落 447：6.3 AI辅助开发使用情况第1段

**原句**

> 开发过程中使用Codex辅助整理资料、检查代码、执行测试及校核文稿格式。工具输出需与源码、引用资料和执行记录核对后采用。开发辅助与系统提供给用户的AI功能不是同一对象，前者参与开发过程，后者仍按业务接入情况和测试结果说明。

**改后句**

> 开发过程中使用Codex辅助整理资料、检查代码、执行测试及校核文稿格式。工具输出均需与源码、引用资料和执行记录核对后采用。开发辅助与系统提供给用户的AI功能属于两条链路：前者服务于论文与实现过程，后者包括PU截图识别、全局助手及奖助、评优的参评辅助核查，其能力与限制按业务接入和测试结果说明。

**代码依据**：非代码事实；原稿6.3披露的Codex用途；系统面向用户AI能力依据见AiBusinessToolService.java、AiToolRegistry.java、AiChatServiceImpl.java及前端组件。

**修改理由**：完整保留Codex开发辅助披露、人工核验责任及开发辅助与用户AI功能的区分，仅重组句式；当前用户AI链路的举例按代码校正。

**是否仍待作者核实**：是：Codex使用范围与披露口径属作者责任，需本人确认

### 段落 448：6.3 第2段

**原句**

> 本设计围绕需求、数据关系、权限范围和流程实现展开，测试则用于核对规则在实际执行中的表现。通过、失败及异常分别记录，测试数据与业务数据分开；文中的结论限定在所列接口、状态和样本条件内。

**改后句**

> 本设计围绕需求、数据关系、权限范围和流程实现展开，测试用于核对规则在实际执行中的表现。通过、失败及异常分别记录，测试数据与业务数据分开；本轮重跑暴露的环境限制和未复测项已在第5章标明，文中的结论限定在所列接口、状态、数据与样本条件内。

**代码依据**：本记录第6节测试结果；全文事实校准摘要。

**修改理由**：把“通过、失败及异常分别记录”落到本轮重跑的跳过项/环境限制和旧记录标注，保留结论的条件限定。

**是否仍待作者核实**：否

## 5. 本轮测试重跑记录

- 原仓库状态：未发现 `target/surefire-reports` 或当前测试报告文件；论文中的455、93、19、450等数字只存在于原稿与检查报告。
- 测试库：按仓库 `src/main/resources/db/init-full.sql` 在本地 MySQL 8.0.46 创建 `stuwork_manager_test`，再加载 `src/main/resources/db/lesson28-e2e-accounts.sql` 与 `src/test/resources/fixtures/org-regression.sql`、`src/test/resources/fixtures/crisis-regression.sql`，并按测试库初始化脚本曾记录的步骤补入 dean 账号。未连接开发库或生产库。实测该库74张表，其中1张为 `ddl_migration_done`，业务表73张。
- 执行命令（临时本地 Maven 仓库与镜像设置仅用于依赖解析，不写入仓库）：

```powershell
$env:AWARD_CONCURRENCY_JDBC_URL='jdbc:mysql://127.0.0.1:3306/stuwork_manager_test?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC'
$env:AWARD_CONCURRENCY_DB_USER='root'
$env:AWARD_CONCURRENCY_DB_PASSWORD='123456'
mvn -B -Dmaven.repo.local=<临时仓库> -s maven-settings.xml "-DargLine=-Djdk.attach.allowAttachSelf=true" test
```

- 最终日志：`[INFO] Tests run: 562, Failures: 0, Errors: 0, Skipped: 1`；`BUILD SUCCESS`；Total time 01:06 min（2026-12-22）。
- 跳过项：`AiVectorStoreRedisTest`（Assumption failed：本机未提供 Redis 8 向量能力；本机127.0.0.1:6379无服务）。
- `AwardReviewQuotaMysqlTest` 在设置 `AWARD_CONCURRENCY_JDBC_URL` 后实际执行并通过；`AwardReviewQuotaTest` 3项通过；`AwardServiceTest` 4项通过。
- 初次运行未附加 `-Djdk.attach.allowAttachSelf=true`：562项中127项因 Mockito inline mock maker 无法自附加而报错，其中包含 AssessCultureScoreTest、AiBusinessToolServiceTest、PuImportRecognitionTest 等；该类错误全部相同，非业务断言失败。附加该JVM参数后同一批用例全部通过；未修改pom.xml。
- 分类核对：Assess 15项（AssessServiceTest 5、AssessCultureScoreTest 9、AssessCultureScoreSqlTest 1）全部通过；学生档案22项、Excel 7项、请假18项、资助16项、评优8项全部通过；AI 23个测试类112项中111项通过、1项跳过。组织及成员45、危机13、仪表盘3、征兵27、菜单5、就业35、入党31等均通过。
- 本轮未执行：HTTP流程19项断言脚本、前端生产构建与页面脚本、10/30/50线程性能采样。正文涉及这些数字处均标注“论文原测试记录”。
- 测试产生的 `target/` 为 Maven 构建输出，不在交付文件中列为修改；项目源码、pom.xml、src/main/resources、src/test 均未被本次任务改写。

## 6. 未改动但需作者处理的冲突与缺口

1. 测试环境口径：本轮在本地隔离 MySQL 8.0.46 的 stuwork_manager_test 库重跑，使用 -Djdk.attach.allowAttachSelf=true 后才通过 Mockito 单元测试；论文原记录中的远程 MySQL 与 Redis 8.4.8 环境未复用。作者需确认正文第5.1节采用哪套环境描述，以及是否需要在答辩材料中保留命令行参数说明。
2. 未复测数字：论文原测试记录中的 HTTP 19项断言、10/30/50线程450次混合只读请求、前端生产构建及四组页面脚本均没有本轮可核的报告；已按“论文原测试记录”标注。若要作为当前实测，需补跑并归档原始日志/报告。
3. Redis 8向量集成：AiVectorStoreRedisTest 在本轮因本机无Redis 8向量命令能力跳过；如论文要保留“Redis向量写入、检索、删除通过”的当前陈述，需提供可用环境并补跑。
4. 归档测试缺口：StuStudentServiceTest 的22项用例没有归档场景；4.2.3已如实注明“需补充验证”，建议为archive、batchArchive、归档日志和历史申请关联补自动化用例。
5. 表格与题注未改：表2-1仍写“综合素质测评……发布快照”；表2-2仍写“可追溯性……结果快照”；表4-5仍写“buildLiveScoreRows……B待接入”和“结果查询……读取快照”；表4-6对assignMenus/evictAllUsers只写“清缓存/失效”，未写afterCommit；表4-9仍把请假、综测、奖助、评优AI辅助列为“设计与接入方案”；表A-1仍保留“AI接入……五类场景的实际调用”和“测试……455项通过记录”。以上均在表格中，按本次“仅改叙述性段落”约束未动，请作者决定是否同步更新。
6. 图与图注：图5-1至图5-5及图5-3图注仍来自论文原测试记录，未重拍；正文已注明数值以本轮Surefire汇总为准。
7. 表5-1：22条场景的“实际结果”仍是旧记录，本轮Maven报告只给出测试类/实例级结果，未逐条映射到表5-1；作者可根据新报告更新场景表。
8. 封面与声明题名：封面和声明仍作“基于SpringBoot的高校智能辅助管理系统的设计与实现”，与内文“学工管理系统”不一致；未改动封面/声明样式，请作者核对。
9. AI使用披露：6.3中Codex用途与人工核验责任只能由作者确认；本轮仅按原披露重排句子，没有新增使用事实。
10. 学校制度参数：A20%/B40%/C10%/D10%/E20%、基础分60、B成绩录入上限、归档后在读状态转毕业（3）、请假天数阈值等仍应与学校现行制度核对；本轮仅证明代码如此实现，不证明制度认可。
11. 初始化脚本与DDL注释：init-full.sql头部写“73张表”，实测库中为74张（1张ddl_migration_done迁移记录表 + 73张业务表）；部分DDL COMMENT仍保留“CULTURE本期=0.00”“status 1待接入”“已发布”等旧模型说明。正文已按Java行为修正，源码/脚本未改。
12. 版本说明：任务提示中EasyExcel写为4.0.403，但当前pom.xml的easyexcel版本为4.0.3；正文未引用该版本，本次按pom.xml为准，未改版本号。

## 7. 校验结论

- 原稿 SHA-256 前后一致：`90377459ABFA8DE86B4E87B146AC517E24571062AAE0C44AD7AD5F099B10EE13`，**原稿未变**。
- 副本可通过 python-docx 打开并经 LibreOffice 渲染；段落474、表格42、节4、内嵌形状36、drawing 36、pict 3、fldChar 471、instrText 313、书签177与原稿一致；仅 `word/document.xml` 变化，42个表格 XML 全部逐字相同，TOC 域指令未改。
- 共改写叙述段落 54 段；第4章叙述段 45 段中改动 8 段（17.78%）；按差异块插入字符计为第4章原叙述字符的 19.91%，低于20%。
- 未执行 git add/commit/push；原稿、项目源码、pom.xml、配置、测试均保持原状。
