
# -*- coding: utf-8 -*-
import sys
from docx import Document
d = Document(sys.argv[1])
for i, p in enumerate(d.paragraphs):
    t = p.text.strip()
    if t:
        print('%02d | %s | %s' % (i, p.style.name, t[:64]))
