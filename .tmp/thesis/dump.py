import sys
from docx import Document
from docx.shared import Pt
p = sys.argv[1]
d = Document(p)
out = []
s = d.sections[0]
out.append('SECTION page=%sx%s margins L%s R%s T%s B%s' % (s.page_width, s.page_height, s.left_margin, s.right_margin, s.top_margin, s.bottom_margin))
out.append('BODY children=%d' % len(d.element.body))
out.append('PARAGRAPHS %d' % len(d.paragraphs))
for i, para in enumerate(d.paragraphs):
    t = para.text
    fonts = []
    for r in para.runs[:4]:
        fonts.append('%s/%s/%s' % (r.font.name, r.font.size.pt if r.font.size else None, r.font.bold))
    out.append('[%03d] style=%s align=%s | %s | runs=%d | %s' % (i, para.style.name, para.alignment, t.replace(chr(10),' '), len(para.runs), ';'.join(fonts)))
out.append('TABLES %d' % len(d.tables))
for ti, tb in enumerate(d.tables):
    out.append('TABLE %d %dx%d style=%s' % (ti, len(tb.rows), len(tb.columns), tb.style.name if tb.style else None))
    for ri, row in enumerate(tb.rows):
        out.append('  R%d: %s' % (ri, ' | '.join(c.text.replace(chr(10),' / ') for c in row.cells)))
open(sys.argv[2],'w',encoding='utf-8').write('\n'.join(out))
print('dumped', len(out), 'lines')