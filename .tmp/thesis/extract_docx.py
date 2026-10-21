import sys
from docx import Document
path, out = sys.argv[1], sys.argv[2]
d = Document(path)
lines = []
for i, p in enumerate(d.paragraphs):
    t = p.text.strip()
    if t:
        try: st = p.style.name
        except Exception: st = '?'
        lines.append('[P%d] (%s) %s' % (i, st, t))
lines.append('')
lines.append('===== TABLES =====')
for ti, tb in enumerate(d.tables):
    lines.append('')
    lines.append('--- table %d: %d rows x %d cols ---' % (ti, len(tb.rows), len(tb.columns)))
    for ri, row in enumerate(tb.rows):
        cells = [c.text.replace(chr(10), ' / ').strip() for c in row.cells]
        lines.append('R%d: %s' % (ri, ' | '.join(cells)))
open(out, 'w', encoding='utf-8').write('\n'.join(lines))
print('wrote', out, 'chars', sum(len(x) for x in lines))