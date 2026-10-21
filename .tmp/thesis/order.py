
import sys
from docx import Document
from docx.oxml.ns import qn
d = Document(sys.argv[1])
for i, ch in enumerate(d.element.body.iterchildren()):
    tag = ch.tag.split('}')[-1]
    if tag == 'p':
        t = ''.join(n.text or '' for n in ch.iter(qn('w:t')))
        print('[%02d] P  %s' % (i, t[:70]))
    elif tag == 'tbl':
        rows = ch.findall(qn('w:tr'))
        print('[%02d] TABLE rows=%d' % (i, len(rows)))
    else:
        print('[%02d] %s' % (i, tag))
