import re,sys,pathlib,json
m={}
for l in open(sys.argv[1]):
    t=l.split()
    if not t: continue
    if t[0]=='MD:': a,b=t[1],t[3]
    elif t[0]=='FD:': a,b=(t[1],t[2]) if len(t)==3 else (t[1],t[3])
    else: continue
    m[a.rsplit('/',1)[1]]=b.rsplit('/',1)[1]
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
for c,e in json.load(open('tools/old.refmap.json'))['mappings'].items():
    f=pathlib.Path('src/main/java/'+c+'.java'); s=f.read_text()
    for k,v in e.items():
        new=m[re.search(r'func_\w+',v).group()]; old=re.sub(r'.*;(?=\w+\()','',k).split('(')[0]
        if new!=old:
            nk=k.replace(old+'(',new+'(') if '(' in k else new
            print('hook',c,k,'->',nk,s.count('"'+k+'"')); s=s.replace('"'+k+'"','"'+nk+'"')
    f.write_text(s)
