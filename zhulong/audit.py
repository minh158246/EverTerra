from build import base,root,tools,deps
import sys,json,shutil,re
sys.path.insert(0,str(root/'tools/height14400'))
import c9
tag=sys.argv[1];seed=int(sys.argv[2])
assert re.fullmatch(r'[a-z]+[0-9]+',tag)
jar=base/'build'/tag/f'zhulong-taixu-{tag}+mc26.3.jar'
work=root/'build/zhulong'/tag/f'server{seed}'
work.mkdir(parents=True,exist_ok=False)
c9.root=work;c9.out=work/'modules';c9.out.mkdir()
for f in [jar,*deps]:shutil.copy2(f,c9.out/f.name)
tools.compile_java([base/'test/Audit.java'],work/'checks',[jar,*deps])
res=work/'testres';res.mkdir()
(res/'fabric.mod.json').write_text(json.dumps(dict(schemaVersion=1,id='zhulong_server_audit',version='1',environment='server',entrypoints={'server':['bell.Audit']})))
tools.pack(work/'checks',work/'audit.jar',res)
for reload in (False,True):c9.server('bell',reload,seed=seed)
