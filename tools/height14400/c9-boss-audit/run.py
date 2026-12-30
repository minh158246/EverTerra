"""Dedicated native regression against exact C9 module pack; isolated new world."""
from pathlib import Path
import json,os,sys,shutil,subprocess,zipfile,hashlib,re
project=Path(__file__).resolve().parents[3]
version=sys.argv[1];run=sys.argv[2]
assert re.fullmatch(r'[0-9]+',version) and re.fullmatch(r'[a-z0-9-]+',run)
os.chdir(project)
build=project/'build'/f'c9-p{version}'
d=build/('boss-'+run);d.mkdir(parents=True,exist_ok=False);(d/'mods').mkdir();(d/'classes').mkdir()
jdk=Path(r'C:\Program Files\Eclipse Adoptium\jdk-25.0.5.8-hotspot')/'bin'
launch=json.loads(Path('build/alpha-client-launch.json').read_text(encoding='utf-8-sig'))
deps=';'.join(s for s in launch['classpath'].split(';') if not s.startswith((str(project/'build/classes'),str(project/'build/resources'))))
base=project/'build/preview132-inventory-a/everterra-next-1.0.0-preview-132-inventory-art.jar'
addon=next((build/'modules').glob('everterra-c9-*.jar'))
def args(p,a):p.write_text('\n'.join(json.dumps(str(x),ensure_ascii=False) for x in a)+'\n',encoding='utf8')
args(d/'compile.args',['-proc:none','--release','25','-encoding','UTF-8','-cp',f'{addon};{base};{deps}','-d',d/'classes',Path(__file__).with_name('C9OlympianAudit.java')])
subprocess.run([jdk/'javac.exe','@'+str(d/'compile.args')],check=True)
with zipfile.ZipFile(d/'mods'/'audit-c9-boss.jar','w',zipfile.ZIP_DEFLATED) as z:
 for f in (d/'classes').rglob('*.class'):z.write(f,f.relative_to(d/'classes').as_posix())
 z.writestr('fabric.mod.json',json.dumps(dict(schemaVersion=1,id='everterra_c9_boss_audit',version='1',environment='server',entrypoints={'server':['com.everterra.next.boss.C9OlympianAudit']})))
for f in (build/'modules').glob('*.jar'):shutil.copyfile(f,d/'mods'/f.name)
fixture=project/'build/alpha-server-height133-guard-a'
shutil.copyfile(fixture/'eula.txt',d/'eula.txt')
shutil.copyfile(build/'everterra-height14400.profile',d/'everterra-height14400.profile')
(d/'server.properties').write_text('level-name=world_c9_boss\nlevel-seed=42\nlevel-type=everterra_next:nine_heavens\nserver-ip=127.0.0.1\nserver-port=0\nonline-mode=true\nenable-rcon=false\nview-distance=2\nsimulation-distance=2\nmax-world-size=8000000\nmax-tick-time=240000\nspawn-protection=0\n')
realcp=next(s for s in (fixture/'create.args').read_text(encoding='utf-8-sig').splitlines() if len(s)>1000)
args(d/'server.args',['-Deverterra.height14400=true','-Deverterra.c9.dedicated=true','-Deverterra.qa.combatTicks=4800','-Xmx5000M','-XX:+ExitOnOutOfMemoryError','-XX:ActiveProcessorCount=4','-Deverterra.alpha.headOnly=true','-Deverterra.alpha.lightweightStatues=true','-Dfabric.dli.config='+str(project/'.gradle/loom-cache/launch.cfg'),'-Dfabric.dli.env=server','-Dfabric.dli.main=net.fabricmc.loader.impl.launch.knot.KnotServer','-cp',json.loads(realcp),'net.fabricmc.devlaunchinjector.Main','nogui'])
with (d/'combat.log').open('wb') as log:
 result=subprocess.run([jdk/'java.exe','@server.args'],cwd=d,stdout=log,stderr=subprocess.STDOUT,timeout=1200)
txt=(d/'combat.log').read_text(errors='replace');print(txt[-3000:])
if result.returncode or 'C9 HIGH REALM COMBAT PASS' not in txt:raise RuntimeError('Check '+str(d/'combat.log'))