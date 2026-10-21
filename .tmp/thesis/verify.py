
# -*- coding: utf-8 -*-
import sys
from docx import Document
p = sys.argv[1]
d = Document(p)
ps = [x.text.strip() for x in d.paragraphs]
body = '\n'.join(ps)
print('paragraphs:', len(d.paragraphs))
print('tables:', len(d.tables), '| table0 rows:', len(d.tables[0].rows) if d.tables else 0)
checks = [
 ('题目', '分布式在线评测系统的设计与实现'),
 ('班级', '23软件工程技术（本科）1班'),
 ('学号', '0000000000'),
 ('姓名', '张三'),
 ('指导教师', '李某（职称）、王某（企业）'),
 ('学院', '信息学院'),
 ('发放日期', '2026年10月'),
 ('一、主要任务与目标', '一、主要任务与目标'),
 ('二、主要内容与基本要求', '二、主要内容与基本要求'),
 ('（一）主要内容', '（一）主要内容'),
 ('（二）基本要求', '（二）基本要求'),
 ('（三）技术与交付要求', '（三）技术与交付要求'),
 ('三、计划进度', '三、计划进度'),
 ('四、主要参考文献', '四、主要参考文献'),
 ('MinIO', 'MinIO'),
 ('go-judge', 'go-judge'),
 ('RabbitMQ', 'RabbitMQ'),
 ('Redis', 'Redis'),
 ('SpringCloud', 'SpringCloud'),
 ('MyBatis-Plus', 'MyBatis-Plus'),
 ('参考文献 Wasik', 'Wasik S'),
 ('署名 指导教师', '指导教师'),
 ('署名 教学院长', '教学院长'),
]
for name, needle in checks:
    print(('OK   ' if needle in body else 'MISS ') + name)
# 进度表首尾
t = d.tables[0]
print('table row0:', ' | '.join(c.text.strip() for c in t.rows[0].cells))
print('table row11:', ' | '.join(c.text.strip() for c in t.rows[11].cells))
# 参考文献条数（四、之后、署名之前的非空段落）
idx = next(i for i, x in enumerate(ps) if x == '四、主要参考文献')
refs = [x for x in ps[idx+1:] if x and x != '指导教师' and not x.startswith('指导教师') and not x.startswith('教学院长')]
print('references count:', len(refs))
print('first ref:', refs[0][:60])
print('last ref:', refs[-1][:60])
