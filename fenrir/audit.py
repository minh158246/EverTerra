from build_wolf import *
sys.path.insert(0,str(root/'tools/height14400'))
import c9,verified_c9
from build import jdk
tag,mode,seed=sys.argv[1:4]
assert re.fullmatch('[a-z]+[0-9]+',tag) and mode in ('solo','c9')
seed=int(seed)
jar=home/'build'/tag/f'fenrir-{mode}-{tag}+mc26.3.jar'
work=root/'build/fenrir'/tag/f'{mode}{seed}'
work.mkdir(parents=True,exist_ok=False)
c9.root=work;c9.out=work/'modules';c9.out.mkdir()
if mode=='c9':verified_c9.stage(verified_c9.verify(base.parent),c9.out)
shutil.copy2(jar,c9.out/jar.name)
compile_java([home/'test/Audit.java'],work/'checks',[jar])
res=work/'testres';res.mkdir()
(res/'fabric.mod.json').write_text(json.dumps(dict(schemaVersion=1,id='fenrir_server_audit',version='1',environment='server',entrypoints={'server':['wolf.Audit']})))
pack(work/'checks',work/'audit.jar',res)
if mode=='c9':
    for reload in [False,True]:c9.server('wolf',reload,seed=seed)
else:
    folder=work/'server'
    shutil.copytree(c9.out,folder/'mods')
    shutil.copy2(work/'audit.jar',folder/'mods/audit.jar')
    fixture=root/'build/alpha-server-height133-guard-a'
    assert 'eula=true' in (fixture/'eula.txt').read_text()
    shutil.copyfile(fixture/'eula.txt',folder/'eula.txt')
    (folder/'server.properties').write_text(f'level-name=trial\nlevel-seed={seed}\nserver-ip=127.0.0.1\nserver-port=0\nonline-mode=true\nview-distance=2\nsimulation-distance=2\nmax-tick-time=240000\n')
    cp=next(s for s in (fixture/'create.args').read_text(encoding='utf-8-sig').splitlines() if len(s)>1000)
    for test in ['create','reload']:
        c9.args(folder/'server.args',['-Dc9.reload='+str(test=='reload').lower(),'-Xmx2200M','-XX:ActiveProcessorCount=4','-Dfabric.dli.config='+str(root/'.gradle/loom-cache/launch.cfg'),'-Dfabric.dli.env=server','-Dfabric.dli.main=net.fabricmc.loader.impl.launch.knot.KnotServer','-cp',json.loads(cp),'net.fabricmc.devlaunchinjector.Main','nogui'])
        log=folder/(test+'.log')
        with log.open('wb') as f:
            result=subprocess.run([jdk/'java.exe','@server.args'],cwd=folder,stdout=f,stderr=subprocess.STDOUT,timeout=440)
        txt=log.read_text(errors='replace')
        print('\n'.join(line for line in txt.splitlines() if 'FENRIR' in line or 'AUDIT PASS' in line))
        if result.returncode or 'C9 AUDIT PASS '+test not in txt:raise RuntimeError(str(log))
