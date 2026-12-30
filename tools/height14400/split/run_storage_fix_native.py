from pathlib import Path
import json,shutil,subprocess,sys,zipfile,re
root=Path(__file__).resolve().parents[3]
src=Path(__file__).resolve().parent
out=root/'build/c9-height-storagefix2'
old=root/'build/c9-p144.18/client-review18-land-r1'
jdk=Path(r'C:\Program Files\Eclipse Adoptium\jdk-25.0.5.8-hotspot\bin')
mode,run=sys.argv[1:3]
assert mode in ('standalone','c9') and re.fullmatch(r'[a-z0-9-]+',run)
d=out/(mode+'-'+run);d.mkdir(exist_ok=False)
(d/'mods').mkdir();(d/'test').mkdir()
external=d.resolve().with_name(d.name+'-external-saves');external.mkdir()
target=d.resolve().with_name(d.name+'-outside-target');target.mkdir()
# Native Windows junction fixture (no write is allowed through it).
ps='New-Item -ItemType Junction -Path '+ repr(str(external/'redirect'))+' -Target '+repr(str(target))
# PowerShell single-quoted literal strings (not Python escaping).
ps="New-Item -ItemType Junction -Path '"+str(external/'redirect')+"' -Target '"+str(target)+"' | Out-Null"
subprocess.run(['pwsh','-NoProfile','-Command',ps],check=True)
shutil.copyfile(old/'options.txt',d/'options.txt')
for p in (out/'modules').glob('*.jar'):
    if mode=='c9' or 'height-engine-' in p.name:shutil.copyfile(p,d/'mods'/p.name)
a=[json.loads(x) for x in (old/'client.args').read_text(encoding='utf-8-sig').splitlines() if x.strip()]
cp=a[a.index('-cp')+1]
def args(p,v):p.write_text('\n'.join(json.dumps(str(x)) for x in v)+'\n',encoding='utf8')
args(d/'compile.args',['-proc:none','--release','25','-encoding','UTF-8','-cp',cp,'-d',d/'test',src/'HeightStorageNativeTest.java'])
subprocess.run([jdk/'javac.exe','@'+str(d/'compile.args')],check=True)
with zipfile.ZipFile(d/'mods/height-storage-native-test.jar','w',zipfile.ZIP_DEFLATED) as z:
    for p in (d/'test').rglob('*.class'):z.write(p,p.relative_to(d/'test').as_posix())
    z.writestr('fabric.mod.json',json.dumps(dict(schemaVersion=1,id='everterra_alpha_client_test',version='1',environment='client',entrypoints={'fabric-client-gametest':['everterra.alpha.HeightStorageNativeTest']},depends={'fabric-api':'*','everterra_height14400':'*'})))
a=[x.replace(str(old),str(d)) for x in a if not x.startswith(('-Dc9.reviewGroup','-Dc9.vista','-Dc9.auditLighting'))]
args(d/'client.args',a)
with (d/'stdout.txt').open('wb') as f:
    p=subprocess.run([jdk/'java.exe','@client.args'],cwd=d,stdout=f,stderr=subprocess.STDOUT,timeout=900,creationflags=subprocess.CREATE_NO_WINDOW)
log=(d/'stdout.txt').read_text(errors='replace')
print(log[-3500:])
assert p.returncode==0 and ('HEIGHT STORAGE NATIVE PASS '+('C9' if mode=='c9' else mode)) in log, (p.returncode,d)
print('NATIVE VERIFIED',mode)
