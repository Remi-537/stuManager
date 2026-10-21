
# -*- coding: utf-8 -*-
import sys, copy
from docx import Document
from docx.shared import Pt
from docx.oxml.ns import qn
from docx.enum.text import WD_ALIGN_PARAGRAPH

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
    rFonts.set(qn('w:ascii'), name)
    rFonts.set(qn('w:hAnsi'), name)
    rFonts.set(qn('w:eastAsia'), name)
    if size is not None:
        run.font.size = Pt(size)
    if bold is not None:
        run.font.bold = bold

def clear_runs(p):
    for r in list(p.runs):
        r._element.getparent().remove(r._element)

def set_single(p, text, name='宋体', size=None, bold=None):
    clear_runs(p)
    r = p.add_run(text)
    style_run(r, name, size, bold)

def set_two(p, label, rest, name='宋体'):
    clear_runs(p)
    r1 = p.add_run(label); style_run(r1, name, None, True)
    r2 = p.add_run(rest);  style_run(r2, name, None, None)

def ins_before(anchor, text, style='Normal', bold=False, first_indent=None):
    p = anchor.insert_paragraph_before('', style=style)
    r = p.add_run(text)
    style_run(r, '宋体', None, bold if bold else None)
    if first_indent is not None:
        p.paragraph_format.first_line_indent = Pt(first_indent)
    return p

# ---------- 1. header fields ----------
set_single(ps[8],  '     题    目  分布式在线评测系统的设计与实现  ', size=16)
set_single(ps[11], '班    级        23软件工程技术（本科）1班	  	 ', size=16)
set_single(ps[12], '学    号             0000000000    				    ', size=16)
set_single(ps[13], '学生姓名               张三      					 ', size=16)
set_single(ps[14], '指导教师      李某（职称）、王某（企业）  		 ', size=16)

# ---------- 2. 一、主要任务与目标 ----------
set_two(ps[17], '主要任务：',
 '本课题面向 ACM 集训队日常训练与竞赛组织场景，设计并实现一个分布式在线评测系统（OJ）。'
 '前端采用 Vue 框架实现，后端以 SpringBoot 为基础框架，采用 SpringCloud 微服务架构与 MyBatis-Plus 持久层框架开发；'
 '引入 Redis 作为缓存与排行榜存储，使用 RabbitMQ 消息队列对评测流程进行解耦，'
 '采用 MinIO 对象存储统一管理题目图片、用户头像等辅助资料，并以 Docker + go-judge 构建代码执行沙箱保障评测安全。'
 '在此基础上完成需求分析、系统设计、数据库设计、编码实现、系统测试与文档撰写等全部工作。')
set_two(ps[18], '主要目标：',
 '在线评测系统在编程学习、训练与竞赛领域扮演着至关重要的角色，旨在为用户打造集代码提交、评测反馈、比赛参与、'
 '专项练习（题单）与知识拓展（多平台信息整合）于一体的综合性平台，同时方便管理员对整个系统进行高效管理。'
 '根据需求分析，系统功能划分为用户与权限、题目、题单、评测、比赛、爬虫与多平台数据整合、数据统计与展示、'
 '资料存储、后台管理等模块，既能妥善处理代码提交、评测结果展示与反馈、比赛相关操作、题单管理以及信息整合浏览，'
 '又能支撑管理员对用户信息、评测任务、比赛设置、题单维护与爬虫配置的集中管理。')
set_single(ps[19], '本研究的目标主要是以下三个：')
set_single(ps[20], '(1).用户侧：用户可顺利注册登录、维护个人信息、提交代码并获取准确及时的评测结果，参与各类编程比赛与专项练习，浏览整合后的多平台训练与竞赛信息。')
set_single(ps[21], '(2).管理侧：管理人员可在后台全面管理用户与教练权限、题目与评测数据、比赛安排、题单内容以及爬虫任务与公告设置。')
ins_before(ps[22], '(3).系统侧：系统具备分布式部署与水平扩展能力，评测任务异步解耦、沙箱隔离，能在多用户并发提交场景下保持稳定；数据持久化可靠，接口鉴权与越权防护完备。')

# ---------- 3. 二、主要内容与基本要求 ----------
# 删除旧模块内容 ps[24]..ps[46]（保留 p23 （一）主要内容）
anchor = ps[47]  # 三、计划进度
for i in range(24, 47):
    el = ps[i]._element
    el.getparent().remove(el)

content = [
 ('h', '用户与权限模块'),
 ('b', '访客可浏览公开的题目、题单与比赛信息；注册用户（ACM 集训队成员）可维护头像、昵称、密码等个人信息，关注其他用户并查看其通过题数、参赛情况等动态。'),
 ('b', '教练可查看所辖成员的训练数据与竞赛表现；系统管理员负责用户、教练的账号管理与角色权限分配，支持账号启用、禁用与密码重置。'),
 ('h', '登录与认证模块'),
 ('b', '用户输入账号与密码进入在线评测系统（OJ），登录后按角色跳转至前台或后台；支持登录态保持、退出登录与密码修改。'),
 ('b', '管理人员登录后可进入后台管理，对题目列表、比赛信息、题单内容、用户权限等基础信息进行增删改查操作；接口统一鉴权，越权请求一律拒绝。'),
 ('h', '题目模块'),
 ('b', '管理员可创建题目、编辑题面与样例、上传评测数据，并为私有题目设置题目白名单；题库中的题目可被比赛、题单引用。'),
 ('b', '题目支持按算法类型、难度、来源等标签检索；支持从第三方平台按题目 ID 拉取题面与样例（评测数据仍需自行上传）。'),
 ('h', '题单（专项练习）模块'),
 ('b', '管理员可创建、编辑、删除题单，对题库中的题目进行分类归纳；每份题单维护独立排行榜，记录用户的做题情况并进行排名。'),
 ('h', '评测模块'),
 ('b', '用户可在题目详情页提交代码并查看详细评测结果与反馈信息；系统支持多种编程语言。'),
 ('b', '提交经 RabbitMQ 消息队列异步分发，由评测服务在 Docker + go-judge 沙箱内编译运行，按预设测试点比对输出并回写判题结果，实现提交与评测解耦、评测任务有序处理。'),
 ('b', '评测结果展示状态、耗时、内存占用与详情代码，便于用户定位问题并优化代码。'),
 ('h', '比赛模块'),
 ('b', '用户可以报名参加系统发布的编程比赛，查看比赛详情（比赛规则、时间、题目等）、比赛排名以及在比赛中的提交记录与评测情况，并查看实时排行榜。'),
 ('b', '管理员可创建比赛、设置比赛规则与相关参数，并在赛前赛后发布公告。'),
 ('h', '爬虫与多平台数据整合模块'),
 ('b', '自动爬虫程序根据用户在本平台提供的信息，定时在第三方平台爬取用户的通过题数、Rating 分数等信息，并将多个平台的比赛汇总展示、保存每场比赛的排名结果。'),
 ('b', '爬虫提供题目拉取功能，指定平台与题目 ID 后可将题目题面、样例信息保存至平台；第三方平台比赛结果经整合后发布到公告中。'),
 ('h', '数据统计与展示模块'),
 ('b', '对题目通过率、用户训练记录、竞赛结果等数据进行统计与可视化展示，支持按标签、时间、竞赛级别等维度快速检索，为训练分析与竞赛评估提供依据。'),
 ('h', '资料存储模块'),
 ('b', '使用 MinIO 对象存储统一管理题目图片、用户头像、竞赛结果附件等资料；训练赛、题目与竞赛结果等业务实体仅保存资料 url，便于按需获取与统一管理。'),
 ('h', '后台管理模块'),
 ('b', '管理员对用户、题目、比赛、题单、评测数据、公告与爬虫任务进行集中管理，提供操作审计与异常处理，保障系统安全有序运行。'),
 ('h2', '（二）基本要求：'),
 ('b2', '根据实际应用场景，将本系统用户分为访客、普通用户（ACM 集训队成员）、教练与系统管理员，各角色功能如下：'),
 ('b2', '(1)访客：可浏览公开题目、题单与比赛信息，注册后方可提交代码与参赛。'),
 ('b2', '(2)普通用户（ACM 集训队成员）：登录后可更新头像、昵称等个人信息；能提交代码并查看提交记录、评测结果与反馈以优化代码；可报名参赛，赛前了解比赛详情，赛中多次提交并查看实时情况，赛后知晓成绩与排名；也能使用题单专项练习，完成后查看做题情况及题单排名，了解自身知识点掌握水平。'),
 ('b2', '(3)教练：可查看所辖成员的训练记录、通过题数与竞赛成绩，据此调整训练计划。'),
 ('b2', '(4)系统管理员：负责平台中题目列表、比赛信息、题单内容、用户权限及评测数据等基础信息的全面管理，包括题目审核、比赛计划与规则设置、题单维护优化、用户权限管控以及爬虫任务配置，保障系统安全与正常运行。'),
 ('h2', '（三）技术与交付要求：'),
 ('b2', '1.技术要求：采用前后端分离架构；后端基于 SpringBoot + SpringCloud 微服务与 MyBatis-Plus，前端采用 Vue；使用 Redis 提供缓存与排行榜能力，RabbitMQ 实现评测流程异步解耦，MinIO 提供对象存储，Docker + go-judge 提供代码执行沙箱；接口遵循 RESTful 风格，统一返回体与错误码，具备参数校验、全局异常处理、事务控制、日志记录与接口文档。'),
 ('b2', '2.性能与安全要求：支持多用户并发提交与实时排名，评测服务可水平扩展；沙箱隔离恶意代码，防止其影响系统运行；防护 SQL 注入、XSS、越权访问与暴力破解，密码加盐哈希存储，敏感操作留痕。'),
 ('b2', '3.文档与交付要求：提交需求分析、系统设计、数据库设计、接口文档、测试报告与部署说明；源码结构清晰、可编译运行，并提供数据库初始化与部署脚本；按学校规范撰写毕业设计说明书并参加中期检查与答辩。'),
]

first = True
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

# ---------- 4. 参考文献：替换明显无关的条目 ----------
set_single(ps[59], 'Wasik S, Antczak M, Badura J, Laskowski A, Sternal T. A Survey on Online Judge Systems and Their Applications[J]. ACM Computing Surveys, 2018, 51(1). DOI: 10.1145/3143560.')

# ---------- 5. 签署区 ----------
def sig(text):
    p = doc.add_paragraph()
    p.alignment = WD_ALIGN_PARAGRAPH.RIGHT
    r = p.add_run(text); style_run(r, '宋体', 12, None)
    return p
doc.add_paragraph()
sig('指导教师                              年   月    日')
sig('教学院长                              年   月    日')

doc.save(DST)
print('saved', DST)
