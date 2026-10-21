
# -*- coding: utf-8 -*-
import sys
from docx import Document
from docx.shared import Pt
from docx.oxml.ns import qn

SRC, DST = sys.argv[1], sys.argv[2]
doc = Document(SRC)
ps = list(doc.paragraphs)

def style_run(run, name='宋体', size=None, bold=None):
    run.font.name = name
    rPr = run._element.get_or_add_rPr()
    rFonts = rPr.find(qn('w:rFonts'))
    if rFonts is None:
        rFonts = rPr.makeelement(qn('w:rFonts'), {})
        rPr.append(rFonts)
    for a in ('w:ascii', 'w:hAnsi', 'w:eastAsia'):
        rFonts.set(qn(a), name)
    if size is not None:
        run.font.size = Pt(size)
    if bold is not None:
        run.font.bold = bold

def set_single(p, text, size=None, bold=None):
    for r in list(p.runs):
        r._element.getparent().remove(r._element)
    r = p.add_run(text); style_run(r, '宋体', size, bold)

def set_two(p, label, rest):
    for r in list(p.runs):
        r._element.getparent().remove(r._element)
    r1 = p.add_run(label); style_run(r1, '宋体', None, True)
    r2 = p.add_run(rest);  style_run(r2, '宋体', None, None)

# ---------- 封面 ----------
set_single(ps[8], '     题    目  基于SpringBoot的高校学工管理系统的设计与实现  ', size=16)

# ---------- 一、主要任务与目标 ----------
set_two(ps[17], '主要任务：',
 '本课题面向高校学生工作（学工）管理场景，设计并实现一个覆盖学籍管理、请假审批、违纪处分、资助管理、评奖评优、'
 '综合测评、党团发展、公寓管理、社团与学生会、活动管理、就业与征兵、重点建档与心理危机干预、宣传媒体、公告通知、'
 '数据看板等业务的学工管理系统。系统采用 Spring Boot 单体分层架构，持久层使用 MyBatis 以手写 XML 映射 SQL，'
 '数据库采用 MySQL 8；认证与权限采用 Sa-Token（Cookie 登录态 + 注解式按钮级权限）；前端采用 Vue 3 构建前后端分离的'
 '单页应用。在此基础上完成需求分析、系统设计、数据库设计、编码实现、系统测试与文档撰写等全部工作。')
set_two(ps[18], '主要目标：',
 '高校学工业务长期分散在多张 Excel 与线下表格中，审批链路不透明、过程留痕不足，权限与数据范围难以管控。'
 '本课题旨在建成一个多角色、多模块一体化的学工管理平台：以用户—角色—菜单三级 RBAC 模型实现按钮级权限控制，'
 '以“校级—院级—班级—本人—本组织”的数据范围在业务层强制收口，把请假、处分、资助、评奖、党团发展等'
 '审批类业务改造为状态机驱动的可追溯流程，并通过统一返回体、全局异常处理、操作日志、逻辑删除与回收站等'
 '公共能力形成可复用的工程底座，最终为学工管理提供数据准确、权限清晰、过程可查的信息化支撑。')
set_single(ps[19], '本研究的目标主要是以下三个：')
set_single(ps[20], '(1).业务目标：覆盖学工日常业务全流程，消除多表分散与重复填报，使学生、辅导员、院级管理者在同一平台完成申请、审批、统计与查询。')
set_single(ps[21], '(2).技术目标：以分层架构与 MyBatis 手写 XML 实现清晰的模块边界与可控的 SQL；以 Sa-Token 完成认证与权限校验；以状态机 + 乐观锁（CAS）保证并发下审批结果的正确性；以统一返回体与全局异常实现一致的接口体验。')
set_single(ps[22], '(3).质量目标：列表与计数口径一致、逻辑删除贯穿全模块、关键写操作留痕、敏感数据脱敏；越权与跨院访问统一按“不存在”处理，防止资源探测；系统可编译、可部署、可持续扩展。')

# ---------- 二、主要内容与基本要求 ----------
anchor = ps[62]  # 三、计划进度
for p in ps[25:62]:
    el = p._element; el.getparent().remove(el)

content = [
 ('h', '系统管理与权限模块'),
 ('b', '实现用户、角色、菜单、数据字典、系统参数、站内消息与操作日志管理；采用用户—角色—菜单三级 RBAC 模型，权限标识规范为“模块:实体:动作”（如 system:user:list），后端以注解强制校验，前端按权限标识控制按钮显隐。'),
 ('b', '登录支持“用户名或学号/工号”双通道，采用 Cookie 登录态；支持账号启用/停用、被顶下线提示与密码加密存储。'),
 ('h', '学籍管理模块'),
 ('b', '学院、专业、班级与学生档案的维护；登录账号与业务档案分离，学号/工号以 sys_user 为唯一主权，档案通过 user_id 关联，避免双份数据漂移。'),
 ('b', '支持学生档案的 Excel 批量导入（逐行容错、先校验后入库）与导出（导出与查询使用同一套数据范围）。'),
 ('h', '请假管理模块'),
 ('b', '学生按请假类型提交申请，系统按天数阈值自动判定一级（辅导员）或两级（辅导员→学工书记）审批；每级批准/驳回均生成审批记录，驳回即终态且必须填写理由。'),
 ('b', '待审批期间学生可撤回，撤回与审批均以状态机 + CAS 更新，避免“撤回与审批赛跑”；审批通过后向学生发送站内通知，并提供审批时间线查询。'),
 ('h', '违纪处分模块'),
 ('b', '事件登记 → 处分决定（法定五级）→ 告知生效，未告知生效不计入处分；学生可对已生效且未解除的处分提出申诉，书记处理后联动维持/变更/撤销。'),
 ('b', '学生可申请解除处分，书记审批后置为已解除；事件状态由“最新一条决定”推导（待处理/已处分/已解除），处分期满由定时任务提醒且保证幂等。'),
 ('h', '资助管理模块'),
 ('b', '困难认定按“班级评议 → 学院认定”两级产出等级，等级作为后续资助准入条件；资助项目按院级维护名额、申请周期与可申请等级，发布后方可申请、评审中方可审批。'),
 ('b', '资助申请按“班级评议 → 学院审核 → 学院复审”三级顺序推进，级别与角色绑定，驳回必填意见；终审通过前校验名额（行锁 + 计数），保证不超发。'),
 ('h', '评奖评优模块'),
 ('b', '奖项按院级维护名额、申报窗口与资格条件（综测排名线、无未解除处分、年级专业限制），申报期外拒收；支持学生自荐与辅导员推荐，同一奖项同一学生仅一条。'),
 ('b', '采用单级审核：审核通过进入候选池、驳回即终态；定名单时按综测总分降序截断名额并生成获奖结果，随后进入公示、发文终态，公示后不可取消。'),
 ('h', '综合测评模块'),
 ('b', '按院级维护测评方案（指标树与权重），方案启用后锁定结构；支持自评、班评、辅导员评多主体打分并按权重合成总分，缺主体分数时按既定口径计算且不抛异常。'),
 ('b', '总分支持班级与学院两级排名并处理同分并列；结果经发布、公示后生效，学生仅可查看本人结果。'),
 ('h', '党团发展模块'),
 ('b', '学生递交入党申请书即建档并进入第一阶段流程，申请书作为首份材料；按五阶段、分步骤的材料图片审核制推进，每步限定材料张数并做图片地址白名单校验。'),
 ('b', '支持提交审核（校验当前阶段必答步骤材料齐全）、审批推进（校验必答步骤材料全部通过）、打回（必填意见并联动回退），阶段五推完即转为正式党员；身份由流程进度统一推导，避免多处口径不一致。'),
 ('h', '公寓管理模块'),
 ('b', '维护公寓楼栋、房间与床位信息，支持床位分配与退宿登记，提供住宿情况的查询与统计。'),
 ('h', '组织与社团模块'),
 ('b', '管理社团、学生会、团委三类组织及部门层级，部门只能挂载同类型上级；支持入社与任职申请、成立与解散审批，通过后自动建组织并将成员批量置为退出。'),
 ('b', '维护成员在册状态与负责人身份，正职负责人自动绑定社团负责人角色，社长仅能管理本组织。'),
 ('h', '活动管理模块'),
 ('b', '支持活动发布、取消与报名管理；报名采用原子占位（容量未满才自增）并配合唯一约束，保证并发下不超员；支持取消报名后再次报名，容量不得调整到低于已报名人数。'),
 ('h', '就业与征兵模块'),
 ('b', '就业去向登记与确认/驳回闭环，按毕业年度去重；征兵登记支持地方与学校两类入伍，按学年防重，状态机覆盖初审、复审与入伍。'),
 ('h', '重点建档与心理危机干预模块'),
 ('b', '对重点关注学生建档并记录跟进时间线；对心理与安全危机事件按等级上报、处置、办结与复盘，跟进记录须校验归属，防止跨院跨班写入。'),
 ('h', '宣传媒体与公告模块'),
 ('b', '媒体平台以数据字典动态维护，作品登记时保存平台名称快照，保证平台改名不影响历史统计；支持按学院统计宣传成果。'),
 ('b', '公告支持草稿、发布、撤回与删除，草稿对学生不可见（列表与详情双重校验）；已发布公告不可直接删除，删除与撤回均以状态条件更新。'),
 ('h', '数据看板模块'),
 ('b', '按登录人角色统计在职教师、在读学生、社团与学生会的数量，汇总请假与组织待办、未读消息与最新公告；统计口径排除软删与停用数据，并与对应列表页的数字保持一致。'),
 ('h', '公共能力与回收站'),
 ('b', '统一返回体与错误码、全局异常处理、参数校验、操作日志、逻辑删除贯穿各模块；为管理员提供回收站，支持对已软删的业务数据分页查看并恢复，恢复采用带条件的更新，避免重复恢复。'),
 ('b', '文件上传支持本地磁盘与对象存储双模式，按扩展名白名单校验并限制大小，图片地址入库前做白名单校验，查看接口做路径穿越防护。'),
 ('h', '（二）基本要求：'),
 ('b2', '1.角色与权限要求：系统管理员面向全校；院长与学工书记面向本院；辅导员面向本班；学生与学生管理员面向本人；社团负责人面向本组织。所有列表、详情与写操作必须在业务层二次校验数据范围，取不到范围时应“恒不匹配”而非放行全量；跨院、非本人与“不存在”返回一致文案，防止通过状态码探测资源。'),
 ('b2', '2.功能与质量要求：写操作须具备状态机校验，流转更新必须带读取时状态作为条件，影响行数为 0 时返回业务错误；列表查询与计数条件保持一致；逻辑删除在所有查询中生效；关键动作记录操作日志；异常统一翻译为业务话术，不泄露 SQL 片段与堆栈。'),
 ('b2', '3.技术要求：采用 Controller—Service—Mapper 分层架构，跨模块只允许通过 Service 接口调用；持久层使用 MyBatis 手写 XML，动态 SQL 一律使用预编译占位符；密码使用 BCrypt 加密；接口统一参数校验与返回体。'),
 ('b2', '4.性能与安全要求：分页设置上限并为主要查询列建立索引；防护 SQL 注入、XSS、越权访问与暴力破解；身份证、手机号等敏感字段在接口出参中脱敏；上传文件做类型白名单、大小限制与路径校验。'),
 ('b2', '5.文档与交付要求：提交需求分析、系统设计、数据库设计（约 60 张表）、接口文档、测试报告与部署说明；源码结构清晰、可编译运行，并提供数据库初始化脚本；按学校规范撰写毕业设计说明书并参加中期检查与答辩。'),
]

for kind, text in content:
    if kind == 'h':
        p = anchor.insert_paragraph_before('', style='Normal')
        r = p.add_run(text); style_run(r, '宋体', None, None)
    elif kind == 'h2':
        p = anchor.insert_paragraph_before('', style='Normal')
        r = p.add_run(text); style_run(r, '宋体', None, True)
    else:
        p = anchor.insert_paragraph_before('', style='Body Text Indent')
        r = p.add_run(text); style_run(r, '宋体', None, None)

# ---------- 四、主要参考文献 ----------
refs = ps[64:79]
new_refs = [
 '周志明. 深入理解Java虚拟机：JVM高级特性与最佳实践[M]. 第3版. 北京: 机械工业出版社, 2019.',
 '姜承尧. MySQL技术内幕：InnoDB存储引擎[M]. 第2版. 北京: 机械工业出版社, 2013.',
 'Craig Walls. Spring实战[M]. 第6版. 北京: 人民邮电出版社, 2022.',
 '汪云飞. Java EE开发的颠覆者：Spring Boot实战[M]. 北京: 电子工业出版社, 2016.',
 'Sandhu R S, Coyne E J, Feinstein H L, et al. Role-Based Access Control Models[J]. IEEE Computer, 1996, 29(2): 38-47.',
 'Ferraiolo D F, Kuhn D R. Role-Based Access Control[C]. Proceedings of the 15th National Computer Security Conference. Baltimore: NIST, 1992: 554-563.',
 'Fielding R T. Architectural Styles and the Design of Network-based Software Architectures[D]. Irvine: University of California, 2000.',
 'Spring Team. Spring Boot Reference Documentation[EB/OL]. https://docs.spring.io/spring-boot/, 2026.',
 'MyBatis. MyBatis 3 Documentation[EB/OL]. https://mybatis.org/mybatis-3/, 2026.',
 'Sa-Token. Sa-Token 官方文档[EB/OL]. https://sa-token.cc/, 2026.',
 'Oracle Corporation. MySQL 8.0 Reference Manual[EB/OL]. https://dev.mysql.com/doc/refman/8.0/en/, 2026.',
 'Vue.js Team. Vue.js 官方文档[EB/OL]. https://cn.vuejs.org/, 2026.',
]
for i, txt in enumerate(new_refs):
    set_single(refs[i], txt)
for p in refs[len(new_refs):]:
    el = p._element; el.getparent().remove(el)

doc.save(DST)
print('saved', DST)
