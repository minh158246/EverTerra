"""Build the storage compatibility fix against the exact P144.18 Height Engine.
Five other production JARs and all original code outside the guard remain byte-identical.
"""
import hashlib,json,shutil,subprocess,sys,zipfile
from pathlib import Path
root=Path(__file__).resolve().parents[3]
base=root/'build/c9-verified-p18-asura-a/modules'
out=root/'build/c9-height-storagefix2'
assert not out.exists(), "Use a fresh candidate directory"
mods=out/'modules'; mods.mkdir(parents=True)
classes=out/'classes'; classes.mkdir()
jdk=Path(r'C:\Program Files\Eclipse Adoptium\jdk-25.0.5.8-hotspot\bin')
def sha(p):return hashlib.sha256(p.read_bytes()).hexdigest()
old=base/'everterra-height-engine-1.0.0-mc26.3.jar'
assert sha(old)=='dad761292276813c535d11bbd8d6222609cb52f7c22ad976e7c3bf3d3ad768f8'
launch=json.loads((root/'build/alpha-client-launch.json').read_text(encoding='utf-8-sig'))
src=Path(__file__).resolve().parent
deps=';'.join(p for p in launch['classpath'].split(';') if not p.startswith((str(root/'build/classes'),str(root/'build/resources'))))
files=['HeightProfileGuard.java','SaveGuardMixin.java','CreateWorldGuardMixin.java','OpenWorldGuardMixin.java']
args=out/'compile.args'
args.write_text('\n'.join(json.dumps(str(s)) for s in ['-proc:none','--release','25','-encoding','UTF-8','-cp',deps,'-d',classes,*[src/f for f in files]])+'\n',encoding='utf-8')
subprocess.run([jdk/'javac.exe','@'+str(args)],check=True)
patched=mods/'everterra-height-engine-1.0.0+storagefix.2-mc26.3.jar'
newclasses={p.relative_to(classes).as_posix():p.read_bytes() for p in classes.rglob('*.class')}
with zipfile.ZipFile(old) as a,zipfile.ZipFile(patched,'w',zipfile.ZIP_DEFLATED) as b:
    metadata=json.loads(a.read('fabric.mod.json'));metadata['version']='1.0.0+storagefix.2'
    mix=json.loads(a.read('height14400.mixins.json'))
    mix['client']+=['CreateWorldGuardMixin','OpenWorldGuardMixin']
    for i in a.infolist():
        if i.filename in ('fabric.mod.json','height14400.mixins.json') or i.filename in newclasses:continue
        b.writestr(i,a.read(i))
    for n,data in newclasses.items():b.writestr(n,data)
    b.writestr('fabric.mod.json',json.dumps(metadata,indent=2)+'\n')
    b.writestr('height14400.mixins.json',json.dumps(mix,indent=2)+'\n')
with zipfile.ZipFile(old) as a,zipfile.ZipFile(patched) as b:
    changed=[n for n in a.namelist() if a.read(n)!=b.read(n)]
    assert set(changed)<={'fabric.mod.json','height14400.mixins.json',*newclasses}
    assert a.read('data/minecraft/dimension_type/overworld.json')==b.read('data/minecraft/dimension_type/overworld.json')
for p in base.glob('*.jar'):
    if p!=old:
        shutil.copyfile(p,mods/p.name)
        assert sha(p)==sha(mods/p.name)
(out/'SHA256.txt').write_text(''.join(sha(p)+'  '+p.name+'\n' for p in sorted(mods.glob('*.jar'))))
print('HEIGHT STORAGE FIX BUILD PASS',sha(patched),changed)
