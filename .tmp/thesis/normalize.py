import io, os
d = r'D:\Remi\Desktop\Temp\stuManager\.tmp\thesis'
for n in ['kaiti','renwu_existing','wenxian']:
    p = os.path.join(d, n + '.txt')
    t = open(p, encoding='utf-8').read()
    t = t.replace('\r\n','\n').replace('\r','\n')
    t = '\n'.join([ln.strip() for ln in t.split('\n') if ln.strip()])
    open(os.path.join(d, n + '.norm.txt'), 'w', encoding='utf-8').write(t)
    print(n, 'chars', len(t))