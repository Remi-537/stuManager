
# -*- coding: utf-8 -*-
import sys
from docx import Document
from docx.shared import Pt
from docx.oxml.ns import qn

SRC, DST = sys.argv[1], sys.argv[2]
d = Document(SRC)
ps = list(d.paragraphs)

def wipe(p):
    # 删除段落内所有 run（含 hyperlink/ins 等嵌套 run）
    for r in p._element.findall('.//' + qn('w:r')):
        r.getparent().remove(r)

def put(p, text, size=None, bold=None):
    wipe(p)
    r = p.add_run(text)
    r.font.name = '宋体'
    rPr = r._element.get_or_add_rPr()
    rFonts = rPr.find(qn('w:rFonts'))
    if rFonts is None:
        rFonts = rPr.makeelement(qn('w:rFonts'), {}); rPr.append(rFonts)
    for a in ('w:ascii', 'w:hAnsi', 'w:eastAsia'):
        rFonts.set(qn(a), '宋体')
    if size is not None: r.font.size = Pt(size)
    if bold is not None: r.font.bold = bold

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

idx = next(i for i, p in enumerate(ps) if p.text.strip() == '四、主要参考文献')
refs = []
for p in ps[idx+1:]:
    t = p.text.strip()
    if t.startswith('指导教师') or t.startswith('教学院长'):
        break
    if t:
        refs.append(p)
print('found refs paragraphs:', len(refs))
for i, p in enumerate(refs):
    put(p, new_refs[i] if i < len(new_refs) else '')
for p in refs[len(new_refs):]:
    el = p._element; el.getparent().remove(el)

d.save(DST)
print('saved', DST)

# 全文残留检查
d2 = Document(DST)
text = '\n'.join(p.text for p in d2.paragraphs)
bad = ['ACM', 'OJ', '评测', '题单', 'go-judge', 'MinIO', 'RabbitMQ', 'SpringCloud', '分布式在线评测', '在线评测']
found = [b for b in bad if b in text]
print('LEFTOVER:', found if found else 'none')
print('total chars:', len(text))
