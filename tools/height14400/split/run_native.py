from pathlib import Path
import json,shutil,subprocess,sys,zipfile
root=Path(__file__).resolve().parents[3]
out=root/'build/height-engine-v1'
src=Path(__file__).resolve().parent
old=root/'build/c9-p144.5/client-a'
java=Path(r'C:\Program Files\Eclipse Adoptium\jdk-25.0.5.8-hotspot/bin')
mode,run=sys.argv[1:3]
assert mode in ('standalone','c9') and run.isalnum()
d=out/(mode+'-'+run)
d.mkdir(exist_ok=False);(d/'mods').mkdir()
shutil.copyfile(old/'options.txt',d/'options.txt')
mods=out/'mods'
for p in mods.glob('*.jar'):
    if mode=='c9' or 'height-engine-' in p.name:shutil.copyfile(p,d/'mods'/p.name)
a=[json.loads(x) for x in (old/'client.args').read_text(encoding='utf-8-sig').splitlines() if x.strip()]
cp=a[a.index('-cp')+1]
test=d/'test'
test.mkdir()
def args(p,vals):p.write_text('\n'.join(json.dumps(str(x)) for x in vals)+'\n',encoding='utf-8')
args(d/'compile.args',['-proc:none','--release','25','-encoding','UTF-8','-cp',cp,'-d',test,src/'HeightNativeTest.java'])
subprocess.run([java/'javac.exe','@'+str(d/'compile.args')],check=True)
with zipfile.ZipFile(d/'mods/height-native-test.jar','w',zipfile.ZIP_DEFLATED) as z:
    for p in test.rglob('*.class'):z.write(p,p.relative_to(test).as_posix())
    z.writestr('fabric.mod.json',json.dumps(dict(schemaVersion=1,id='everterra_alpha_client_test',version='1',environment='client',entrypoints={'fabric-client-gametest':['everterra.alpha.HeightNativeTest']},depends={'fabric-api':'*','everterra_height14400':'*'})))
a=[x.replace(str(old),str(d)) for x in a if not x.startswith(('-Deverterra.height14400=','-Dc9.vista','-Dc9.auditLighting'))]
a=[('-Xmx3400M' if x=='-Xmx4G' else x) for x in a]
assert not (d/'everterra-height14400.profile').exists()
args(d/'client.args',a)
with (d/'stdout.txt').open('wb') as f:
    p=subprocess.run([java/'java.exe','@client.args'],cwd=d,stdout=f,stderr=subprocess.STDOUT,timeout=600,creationflags=subprocess.CREATE_NO_WINDOW)
log=(d/'stdout.txt').read_text(errors='replace')
print(log[-2500:])
assert p.returncode==0 and ('HEIGHT ENGINE NATIVE PASS '+('C9' if mode=='c9' else 'standalone')) in log
assert (d/'everterra-height14400.profile').is_file()
print('NATIVE VERIFIED',mode)
