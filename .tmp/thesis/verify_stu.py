
# -*- coding: utf-8 -*-
import sys
from docx import Document
d = Document(sys.argv[1])
ps = [p.text.strip() for p in d.paragraphs]
body = '\n'.join(ps)
print('paragraphs:', len(d.paragraphs), '| tables:', len(d.tables), '| table rows:', len(d.tables[0].rows))
need = ['基于SpringBoot的高校学工管理系统的设计与实现','信息学院','软件工程技术','23软件工程技术（本科）1班',
        '一、主要任务与目标','二、主要内容与基本要求','三、计划进度','四、主要参考文献',
        '系统管理与权限模块','学籍管理模块','请假管理模块','违纪处分模块','资助管理模块','评奖评优模块',
        '综合测评模块','党团发展模块','公寓管理模块','组织与社团模块','活动管理模块','就业与征兵模块',
        '重点关注与心理危机干预模块','宣传媒体与公告模块','数据看板模块','公共能力与回收站',
        'Spring Boot','MyBatis','MySQL 8','Sa-Token','Vue 3','BCrypt','CAS',
        '指导教师','教学院长']
for n in need:
    print(('OK   ' if n in body else 'MISS ') + n)
idx = ps.index('四、主要参考文献')
refs = [x for x in ps[idx+1:] if x and not x.startswith('指导教师') and not x.startswith('教学院长')]
print('refs:', len(refs))
for r in refs: print('  -', r[:70])
print('table rows:', [' | '.join(c.text.strip() for c in d.tables[0].rows[i].cells) for i in (0, 11)])
