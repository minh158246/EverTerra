"""Build P144.19 architecture only; use the verified Height Engine Storage Hotfix 2."""
from pathlib import Path
import sys,json,shutil,zipfile,hashlib,os
from verified_c9 import verify
import c9
from c9_friezes import emit
root=c9.project
label=sys.argv[1]
assert label.isalnum() or label.replace('-','').isalnum()
folder=root/'build'/('c9-verified-'+label)
base=verify(root/'build/c9-height-storagefix2')
assert c9.digest(base['everterra_c9'])=='8c613bbeda8d67796e23d7c1da019966174a73e512219a8171f43442f21be6f2'
assert c9.digest(base['everterra_height14400'])=='d18542f0dd6703cbc6d46a0b83abd7b94576acbf9e7070de170130d6fb39da80'
assert c9.revision=='144.19'
c9.root=folder;out=folder/'modules';out.mkdir(parents=True,exist_ok=False)
for mid,p in base.items():
    if mid!='everterra_c9':shutil.copyfile(p,out/p.name);assert c9.digest(p)==c9.digest(out/p.name)
c9.base=';'.join(str(p) for p in out.glob('*.jar'))
classes=folder/'classes';c9.compile_to(classes,sorted((c9.src/'java').rglob('*.java')))
langpath='assets/everterra_c9/lang/'
new=['c9/blueprints/realm-2-market.bin.gz','c9/blueprints/market-credits.json']
with zipfile.ZipFile(base['everterra_c9']) as old,zipfile.ZipFile(out/c9.addon,'w',zipfile.ZIP_DEFLATED) as z:
    langs={x:json.loads(old.read(langpath+x+'.json')) for x in ('en_us','vi_vn')}
    for name in old.namelist():
        if name.endswith('.class') or name.endswith('/') or name in [langpath+x+'.json' for x in langs]:continue
        data=(c9.src/'resources'/name).read_bytes() if name=='fabric.mod.json' else old.read(name)
        z.writestr(name,data)
    for p in sorted(classes.rglob('*.class')):z.write(p,p.relative_to(classes).as_posix())
    for n in new:z.write(c9.src/'resources'/n,n)
    emit(z,langs)
    assert len(z.namelist())==len(set(z.namelist()))
(folder/'SHA256.txt').write_text(''.join(c9.digest(p)+'  '+p.name+'\n' for p in sorted(out.glob('*.jar'))))
verify(folder)
print('P144.19 candidate',c9.digest(out/c9.addon))
