"""Actual loopback dedicated server + real Minecraft client handshake/travel test. Fresh isolated dirs."""
from pathlib import Path
import os,sys,json,zipfile,shutil,subprocess,time,socket,re,uuid,hashlib
project=Path(__file__).resolve().parents[3];os.chdir(project)
backend='opengl' if '--opengl' in sys.argv[3:] else 'vulkan'
ver,run=sys.argv[1:3]
if not re.fullmatch(r'[0-9]+(?:\.[0-9]+)?',ver) or not re.fullmatch(r'[a-z0-9-]+',run):
 raise ValueError('Invalid version or run name')
build=project/'build'/f'c9-p{ver}';base=project/'build/preview132-inventory-a/everterra-next-1.0.0-preview-132-inventory-art.jar'
addon=next((build/'modules').glob('everterra-c9-*.jar'))
root=build/('network-'+run);root.mkdir(exist_ok=False)
srv=root/'server';cli=root/'client'
jdk=Path(r'C:\Program Files\Eclipse Adoptium\jdk-25.0.5.8-hotspot')/'bin'
launch=json.loads(Path('build/alpha-client-launch.json').read_text(encoding='utf-8-sig'))
deps=';'.join(s for s in launch['classpath'].split(';') if not s.startswith((str(project/'build/classes'),str(project/'build/resources'))))
def args(p,a):p.write_text('\n'.join(json.dumps(str(x),ensure_ascii=False) for x in a)+'\n',encoding='utf8')
for d,kind,cl in [(srv,'server','C9NetworkServer'),(cli,'client','C9NetworkClient')]:
 d.mkdir();(d/'mods').mkdir();(d/'classes').mkdir()
 args(d/'compile.args',['-proc:none','--release','25','-encoding','UTF-8','-cp',f'{addon};{base};{deps}','-d',d/'classes',Path(__file__).with_name(cl+'.java')])
 subprocess.run([jdk/'javac.exe','@'+str(d/'compile.args')],check=True)
 entry={'server':['com.everterra.next.c9.C9NetworkServer']} if kind=='server' else {'fabric-client-gametest':['everterra.alpha.C9NetworkClient']}
 with zipfile.ZipFile(d/'mods'/'c9-network-test.jar','w',zipfile.ZIP_DEFLATED) as z:
  for f in (d/'classes').rglob('*.class'):z.write(f,f.relative_to(d/'classes').as_posix())
  z.writestr('fabric.mod.json',json.dumps(dict(schemaVersion=1,id='everterra_c9_network_'+kind,version='1',environment=kind,entrypoints=entry)))
 for f in (build/'modules').glob('*.jar'):shutil.copyfile(f,d/'mods'/f.name)
 shutil.copyfile(build/'everterra-height14400.profile',d/'everterra-height14400.profile')
fixture=project/'build/alpha-server-height133-guard-a'
shutil.copyfile(fixture/'eula.txt',srv/'eula.txt')
shutil.copyfile(project/'build/alpha-client-item132-inventory-review-b/options.txt',cli/'options.txt')
with socket.socket() as sock:sock.bind(('127.0.0.1',0));port=sock.getsockname()[1]
(srv/'server.properties').write_text(f'level-name=world_c9_network\nlevel-seed=42\nlevel-type=everterra_next:nine_heavens\nserver-ip=127.0.0.1\nserver-port={port}\nonline-mode=false\nwhite-list=true\nenforce-whitelist=true\npause-when-empty-seconds=0\nenable-rcon=false\nview-distance=2\nsimulation-distance=2\nmax-world-size=8000000\nmax-tick-time=240000\nspawn-protection=0\n')
(srv/'whitelist.json').write_text(json.dumps([{'name':'C9NetQA','uuid':str(uuid.UUID(bytes=hashlib.md5(b'OfflinePlayer:C9NetQA').digest(),version=3))}]))
realcp=next(s for s in (fixture/'create.args').read_text(encoding='utf-8-sig').splitlines() if len(s)>1000)
args(srv/'server.args',['-Deverterra.height14400=true','-Deverterra.c9.dedicated=true','-Dc9.auditNetwork=true','-Xmx3400M','-XX:+ExitOnOutOfMemoryError','-XX:ActiveProcessorCount=3','-Deverterra.alpha.headOnly=true','-Deverterra.alpha.lightweightStatues=true','-Dfabric.dli.config='+str(project/'.gradle/loom-cache/launch.cfg'),'-Dfabric.dli.env=server','-Dfabric.dli.main=net.fabricmc.loader.impl.launch.knot.KnotServer','-cp',json.loads(realcp),'net.fabricmc.devlaunchinjector.Main','nogui'])
a=launch['jvm']+['-Xmx4G','-XX:ActiveProcessorCount=3','-Deverterra.height14400=true','-Dfabric.client.gametest','-Dfabric.client.gametest.modid=everterra_c9_network_client',f'-Dc9.networkPort={port}','-Deverterra.alpha.profile=height14400','-Deverterra.alpha.headOnly=true','-Deverterra.alpha.lightweightStatues=true','-Dorg.lwjgl.system.allocator=system',f'-Dorg.lwjgl.system.SharedLibraryExtractPath={cli}/natives','-Dfabric.dli.config='+str(project/'.gradle/loom-cache/launch.cfg'),'-Dfabric.dli.env=client','-Dfabric.dli.main=net.fabricmc.loader.impl.launch.knot.KnotClient']
a += [f'-D{k}={v}' for k,v in launch['props'].items()]
a+=['-cp',deps,launch['main']]+launch['args']+['--gameDir',cli,'--username','C9NetQA','--accessToken','0','--width','1000','--height','650','--graphicsBackend',backend]
args(cli/'client.args',a)
with (srv/'server.log').open('wb') as sl,(cli/'client.log').open('wb') as cl:
 server=subprocess.Popen([jdk/'java.exe','@server.args'],cwd=srv,stdout=sl,stderr=subprocess.STDOUT,stdin=subprocess.PIPE)
 try:
  for _ in range(120):
   if server.poll()!=None:raise RuntimeError('server exited before join')
   if 'Done (' in (srv/'server.log').read_text(errors='replace'):break
   time.sleep(1)
  else:raise RuntimeError('server startup timeout')
  client=subprocess.Popen([jdk/'java.exe','@client.args'],cwd=cli,stdout=cl,stderr=subprocess.STDOUT)
  try:
   cr=client.wait(timeout=360)
   content=(cli/'client.log').read_text(errors='replace')
   if cr or 'C9 NETWORK CLIENT PASS' not in content:
    (root/'client-failure.json').write_text(json.dumps(dict(backend=backend,clientExit=cr,exitHex=f'0x{cr & 0xffffffff:08x}'),indent=2))
    raise RuntimeError(f'client failed ({backend} exit={cr}, 0x{cr & 0xffffffff:08x}), inspect client.log')
   sr=server.wait(timeout=120)
   if sr or 'C9 NETWORK SERVER PASS' not in (srv/'server.log').read_text(errors='replace'):raise RuntimeError(f'server pass missing ({sr})')
  finally:
   if client.poll() is None:client.terminate();client.wait(timeout=30)
 finally:
  if server.poll() is None:
   try:server.stdin.write(b'stop\n');server.stdin.flush();server.wait(timeout=60)
   except Exception:server.terminate();server.wait(timeout=30)
# This receipt is written only after both processes have exited normally.
files={}
for p in sorted((build/'modules').glob('*.jar')):
 def sha(f):return hashlib.sha256(f.read_bytes()).hexdigest()
 files[p.name]=sha(p)
 if files[p.name]!=sha(srv/'mods'/p.name) or files[p.name]!=sha(cli/'mods'/p.name):
  raise RuntimeError('network fixture JAR mismatch: '+p.name)
(root/'verified.json').write_text(json.dumps(dict(backend=backend,modules=files,clientExit=cr,serverExit=sr),indent=2))
print('PASS real TCP handshake and dedicated travel; server/client exact native module version',ver)
