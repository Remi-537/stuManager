import sys
from docx import Document
d = Document(sys.argv[1])
out = []
for name in ['Normal','Body Text Indent','Body Text','Table Grid','Normal Table']:
    try:
        st = d.styles[name]
        f = st.font
        out.append('STYLE %s: font=%s size=%s bold=%s' % (name, f.name, f.size.pt if f.size else None, f.bold))
        pf = st.paragraph_format
        out.append('   spacing before=%s after=%s line=%s first_line=%s' % (pf.space_before, pf.space_after, pf.line_spacing, pf.first_line_indent))
    except KeyError:
        out.append('STYLE %s: MISSING' % name)
print('\n'.join(out))