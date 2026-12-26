import re,sys,pathlib
m={}
for l in open(sys.argv[1]):
    t=l.split()
    if len(t)>=2:
        for a in t[:-1]:
            if re.match(r'(func|field)_\d+_',a) and not re.match(r'(func|field)_\d+_',t[-1]): m[a]=t[-1]
print(len(m),'names'); missing=set()
for f in pathlib.Path('src/main/java').rglob('*.java'):
    s=f.read_text()
    def r(x):
        if x.group(1): return x.group(1)
        n=x.group(2)
        if n not in m: missing.add(n)
        return m.get(n,n)
    f.write_text(re.sub(r'("(?:\\.|[^"\\])*")|\b((?:func|field)_\d+_\w+)',r,s))
print('unmapped',missing)
