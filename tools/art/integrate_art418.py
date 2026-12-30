
"""Embed Art418 source assets into their owning mod JARs.
All gameplay classes, data, IDs, loader metadata and unrelated entries stay byte-identical.
Verified baseline and source; no resource pack or duplicate mod IDs.
"""
from pathlib import Path
import hashlib,json,zipfile,copy,shutil
root=Path(__file__).resolve().parents[2]
base=root/'build/c9-p144.14'; out=root/'build/art418-final';dest=out/'integrated-modules';dest.mkdir(exist_ok=True)
sha=lambda b:hashlib.sha256(b).hexdigest()
manifest={k:v for v,k in (l.split('  ') for l in (base/'SHA256.txt').read_text().splitlines())}
assert len(manifest)==6
rs=json.loads((out/'manifest.json').read_text());entry={}; owners={}
for r in rs:
    p=root/r['path'];data=p.read_bytes();assert sha(data)==r['sha256After'],p
    k=r['path'].split('/resources/')[1];entry[k]=data;owners[k]='c9' if r['path'].startswith('src/c9/') else 'mythology'
assert len(entry)==129
coverage=set();report=[]
for n,h in manifest.items():
    p=base/'modules'/n;assert sha(p.read_bytes())==h,p
    kind='c9' if '-c9-' in n else 'mythology' if '-mythology-' in n else None
    if not kind:
        shutil.copy2(p,dest/n);assert sha((dest/n).read_bytes())==h
        report.append({'filename':n,'changedEntries':0,'sha256':h})
        continue
    assets={k:v for k,v in entry.items() if owners[k]==kind};coverage.update(assets)
    fn=p.stem+'-Art418.jar';q=dest/fn
    with zipfile.ZipFile(p) as a:
        assert set(assets)<=set(a.namelist())
        assert len(a.namelist())==len(set(a.namelist()))
        with zipfile.ZipFile(q,'w') as w:
            w.comment=a.comment
            for x in a.infolist():
                w.writestr(copy.copy(x),assets.get(x.filename,a.read(x.filename)))
        with zipfile.ZipFile(q) as w:
            assert w.testzip() is None and set(a.namelist())==set(w.namelist())
            changed={k for k in a.namelist() if a.read(k)!=w.read(k)}
            expected={k for k,v in assets.items() if a.read(k)!=v}
            assert changed==expected and all(w.read(k)==v for k,v in assets.items())
            assert all(k.startswith('assets/everterra_next/') for k in changed)
            assert w.read('fabric.mod.json')==a.read('fabric.mod.json')
            report.append({'filename':fn,'baseline':n,'changedEntries':len(changed),'embeddedArtAssets':len(assets),'sha256':sha(q.read_bytes())})
assert coverage==set(entry)
assert len(list(dest.glob('*.jar')))==6
(out/'integrated-manifest.json').write_text(json.dumps(report,indent=2))
(out/'integrated-SHA256.txt').write_text(''.join(sha(p.read_bytes())+'  '+p.name+'\n' for p in sorted(dest.glob('*.jar'))))
print(json.dumps(report,indent=2))
print('INTEGRATION PASS: 129 exact source assets, 6 modules, gameplay and metadata unchanged')

