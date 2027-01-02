from pathlib import Path
import hashlib,sys,zipfile,shutil,json
root=Path(__file__).resolve().parents[2]
base=root/'build/c9-mythic-realms-dev4-unified/release'
d=root/'build/river-stitch-dev4'
sys.path.insert(0,str(root/'lowspec-chunks'))
from build import compile_java
tag=sys.argv[1]
out=d/tag
out.mkdir(exist_ok=False)
classes=out/'classes'
extra=sorted(base.glob('*.jar'))
source=root/'src/main/java/com/everterra/next/worldgen/geography/hydrology'
compile_java([source/n for n in ('BasinNetwork.java','HydrologyMap.java','FreshwaterWorldFeature.java','AlpineChannel.java')],classes,extra)
p=next(base.glob('everterra-core-*.jar'))
target=out/'release';target.mkdir()

candidate=target/f'everterra-core-1.0.0-preview.132.1-Perf419-RiverStitch-{tag}.jar'
entries={x.relative_to(classes).as_posix():x.read_bytes() for x in classes.rglob('*.class')}
with zipfile.ZipFile(p) as a,zipfile.ZipFile(candidate,'w') as b:
 for f in a.infolist():
  b.writestr(f,entries.pop(f.filename,a.read(f.filename)))
 for name,raw in entries.items():b.writestr(name,raw,compress_type=zipfile.ZIP_DEFLATED)
with zipfile.ZipFile(p) as a,zipfile.ZipFile(candidate) as b:
 assert b.testzip() is None
 changed=[n for n in a.namelist() if a.read(n)!=b.read(n)]
 added=set(b.namelist())-set(a.namelist())
 assert all('/hydrology/' in n and n.endswith('.class') for n in changed+list(added))
 print('CHANGED',changed,'ADDED',len(added))
for f in extra:
 if f!=p:shutil.copy2(f,target/f.name)
(target/'SHA256.txt').write_text(''.join(hashlib.sha256(f.read_bytes()).hexdigest()+'  '+f.name+'\n' for f in sorted(target.glob('*.jar'))))
print('Candidate',candidate)

