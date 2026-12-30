
import zipfile,hashlib,shutil,copy,json
from pathlib import Path
base=Path("playable/Art418-integrated-checkpoint/mods");out=Path("build/perf419-collision/modules");out.mkdir(parents=True,exist_ok=True)
hashv=lambda p:hashlib.sha256(p.read_bytes()).hexdigest()
classes=Path("build/perf419-collision/classes")
patch={p.relative_to(classes).as_posix():p.read_bytes() for p in classes.rglob("OlympianStatues*.class")}
assert len(patch)==8,patch
for p in base.glob("*.jar"):
 if "-core-" not in p.name:shutil.copy2(p,out/p.name);continue
 q=out/(p.stem+"-Perf419-collision.jar")
 with zipfile.ZipFile(p) as z,zipfile.ZipFile(q,"w") as w:
  assert set(patch)<=set(z.namelist())
  for i in z.infolist():w.writestr(copy.copy(i),patch.get(i.filename,z.read(i.filename)))
 with zipfile.ZipFile(p) as a,zipfile.ZipFile(q) as b:
  assert b.testzip() is None and set(a.namelist())==set(b.namelist());diff={n for n in a.namelist() if a.read(n)!=b.read(n)};assert diff<=patch.keys()
  print("Collision patched class entries",diff)
 print(q,hashv(q))
assert len(list(out.glob("*.jar")))==6

