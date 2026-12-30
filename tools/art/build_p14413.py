"""P144.13 exact P144.12 baseline overlay; no boss/weapon bytes modified."""
from pathlib import Path
import copy,importlib.util,hashlib,json,zipfile,shutil,subprocess
root=Path(__file__).resolve().parents[2]
spec=importlib.util.spec_from_file_location('c9build',root/'tools/height14400/c9.py')
c9=importlib.util.module_from_spec(spec);spec.loader.exec_module(c9)
old=root/'build/c9-p144.12/modules'
out=c9.out;out.mkdir(parents=True,exist_ok=True)
assert c9.revision=='144.13'
expected={name:h for h,name in (x.split('  ') for x in (old.parent/'SHA256.txt').read_text().splitlines())}
for name,h in expected.items():assert c9.digest(old/name)==h
patch=c9.root/'heavenstorm-classes';patch.mkdir(exist_ok=True)
c9.compile_to(patch,[root/'src/main/java/com/everterra/next/mining/HeavenstormWorld.java'])
allow={}
for i in json.loads((root/'build/progression-visual/manifest.json').read_text()):
    p=root/i['path']
    assert c9.digest(p)==i['sha256After'],p
    if i['path'].startswith('src/main/'):
        allow[i['path'].split('/resources/')[1]]=p.read_bytes()
for name in ['olympus_chronos','olympus_cronus','olympus_chaos']:
    rel='data/everterra_next/loot_table/chests/'+name+'.json'
    allow[rel]=(root/'src/main/resources'/rel).read_bytes()
for name in ['standalone_titan_heart','standalone_chaos_core']:
    rel='data/everterra_next/recipe/'+name+'.json'
    allow[rel]=(root/'src/main/resources'/rel).read_bytes()
core={}
for p in patch.rglob('*.class'):
    rel=p.relative_to(patch).as_posix()
    assert rel.startswith('com/everterra/next/mining/HeavenstormWorld'),rel
    core[rel]=p.read_bytes()
langkey='assets/everterra_next/lang/en_us.json'
shutil.copy2(next(old.glob('*height-engine*.jar')),out/next(old.glob('*height-engine*.jar')).name)
changes={}
for p in sorted(old.glob('*132.jar')):
    with zipfile.ZipFile(p) as a:
        meta=json.loads(a.read('fabric.mod.json'))
        replacement=(dict(core) if meta['id']=='everterra_next' else dict(allow) if meta['id']=='everterra_mythology' else {})
        meta['version']='1.0.0-preview.132.1'
        for k in ['everterra_next','everterra_core_modular']:
            if k in meta.get('depends',{}):meta['depends'][k]='=1.0.0-preview.132.1'
        replacement['fabric.mod.json']=json.dumps(meta,indent=2).encode()
        if meta['id']=='everterra_next':
            lang=json.loads(a.read(langkey))
            source=json.loads((root/'src/client/resources'/langkey).read_text(encoding='utf-8-sig'))
            lang['tooltip.everterra_next.heavenstorm.layer_effect']=source['tooltip.everterra_next.heavenstorm.layer_effect']
            replacement[langkey]=json.dumps(lang,ensure_ascii=False,indent=2).encode()
        target=out/p.name.replace('132.jar','132.1.jar')
        with zipfile.ZipFile(target,'w',zipfile.ZIP_DEFLATED) as b:
            for entry in a.infolist():
                b.writestr(copy.copy(entry),replacement.get(entry.filename,a.read(entry.filename)))
            for n,data in replacement.items():
                if n not in a.namelist():b.writestr(n,data)
        with zipfile.ZipFile(target) as b:
            an,bn=set(a.namelist()),set(b.namelist());diff=[n for n in an|bn if n not in an or n not in bn or a.read(n)!=b.read(n)]
            assert set(diff)<=set(replacement),diff
            assert b.testzip() is None
            changes[target.name]=sorted(diff)
c9.compile_to(c9.root/'classes',sorted((c9.src/'java').rglob('*.java')))
c9.jar(out/c9.addon,c9.root/'classes',c9.src/'resources')
(c9.root/'everterra-height14400.profile').write_text(c9.profile+'\n',encoding='ascii')
c9.audit()
(c9.root/'SHA256.txt').write_text(''.join(c9.digest(p)+'  '+p.name+'\n' for p in sorted(out.glob('*.jar'))))
(c9.root/'module-changes.json').write_text(json.dumps(changes,indent=2)+'\n')
print('P144.13 BUILD PASS; changes',[(n,len(x)) for n,x in changes.items()])

