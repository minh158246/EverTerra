
from pathlib import Path
import zipfile,copy,hashlib,shutil,json
root=Path.cwd();base=root/"playable/Art418-integrated-checkpoint/mods";dest=root/"build/perf419-final/modules";dest.mkdir(parents=True,exist_ok=True)
sha=lambda x:hashlib.sha256(x).hexdigest()
col=root/"build/perf419-collision/classes";cha=root/"build/perf419-chaos/classes"
def cls(d,pat):return {p.relative_to(d).as_posix():p.read_bytes() for p in d.rglob(pat)}
collision=cls(col,"OlympianStatues*.class");chaos=cls(cha,"OlympusBossModels*.class");chaos.update(cls(cha,"OlympusBossRenderer*.class"))
assert len(collision)==8 and len(chaos)>=5
assert not set(collision)&set(chaos)
patch={**collision,**chaos};report=[]
trimroot=root/"build/perf419-assets";m=json.loads((trimroot/"perf419-assets-manifest.json").read_text())
pruned=trimroot/m["output"];assert sha(pruned.read_bytes())==m["output_sha256"]
for p in sorted(base.glob("*.jar")):
 if "-core-" in p.name:
  q=dest/(p.stem+"-Perf419.jar")
  with zipfile.ZipFile(p) as z,zipfile.ZipFile(q,"w") as w:
    # All existing classes stay unless explicitly owned by the two patches.
    for n in z.infolist():w.writestr(copy.copy(n),patch.get(n.filename,z.read(n.filename)))
    for n,data in patch.items():
      if n not in z.namelist():w.writestr(n,data,zipfile.ZIP_DEFLATED)
  with zipfile.ZipFile(p) as a,zipfile.ZipFile(q) as b:
    assert b.testzip() is None
    assert set(b.namelist())==set(a.namelist())|set(patch)
    diff={n for n in a.namelist() if a.read(n)!=b.read(n)}
    assert diff<=patch.keys() and all(b.read(k)==v for k,v in patch.items())
    assert b.read("fabric.mod.json")==a.read("fabric.mod.json")
  report.append(dict(file=q.name,base=p.name,changes=sorted(diff),new_classes=sorted(set(patch)-set(a.namelist())) if False else sorted(set(patch)-set(zipfile.ZipFile(p).namelist())),sha256=sha(q.read_bytes())))
 elif "-mythology-" in p.name:
  assert sha(p.read_bytes())==m["baseline_sha256"]
  q=dest/(p.stem.replace("-Art418","")+"-Perf419.jar")
  shutil.copy2(pruned,q)
  assert sha(q.read_bytes())==m["output_sha256"]
  report.append(dict(file=q.name,base=p.name,removed=m["removed_count"],sha256=sha(q.read_bytes())))
 else:
  q=dest/p.name;shutil.copy2(p,q);assert sha(q.read_bytes())==sha(p.read_bytes());report.append(dict(file=q.name,base=p.name,unchanged=True,sha256=sha(q.read_bytes())))
assert len(report)==6 and len(list(dest.glob("*.jar")))==6
(root/"build/perf419-final/module-manifest.json").write_text(json.dumps(report,indent=2))
(root/"build/perf419-final/SHA256.txt").write_text("".join(r["sha256"]+"  "+r["file"]+"\n" for r in report))
print("Perf419 integration:",len(collision),"collision classes,",len(chaos),"Chaos classes, 252 pruned assets")
print(json.dumps(report,indent=2))

