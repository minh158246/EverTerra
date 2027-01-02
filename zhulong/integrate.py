"""Assemble approved Mythic Realms dev4 without touching worlds or live launcher."""
from pathlib import Path
import hashlib, json, shutil, zipfile, io
ROOT=Path(__file__).resolve().parent.parent
BASE=ROOT/'build/c9-mythic-realms-dev3-nidhogg-legendary-alpha41/release'
ZHU=ROOT/'zhulong/build/alpha5/zhulong-taixu-alpha5+mc26.3.jar'
GECKO=ROOT/'build/zhulong/deps/geckolib-fabric-26.3-5.5.7.jar'
OUT=ROOT/'build/c9-mythic-realms-dev4-unified'
RELEASE=OUT/'release'
def sha(p): return hashlib.sha256(p.read_bytes()).hexdigest()
expected={line.split()[1]:line.split()[0].lower() for line in (BASE/'SHA256.txt').read_text().splitlines() if line}
assert len(expected)==7
assert sha(ZHU)=='37cf1a2f45b111122840c428b18c5f5899f7939f6aa618a263bc1cc77e2b7617'
assert hashlib.sha512(GECKO.read_bytes()).hexdigest()=='c7c89bd6c5f2801ef1575e2e1212202f5a3eff480d73503beff12b1d60dfb751112fccf36e36c243b26b6b492261cef12d8b2c1a92a734bb0b621daa8c158fc5'
RELEASE.mkdir(parents=True,exist_ok=False)
for p in BASE.glob('*.jar'):
    assert sha(p)==expected[p.name]
    if not p.name.startswith('everterra-c9-'):
        shutil.copy2(p, RELEASE/p.name)
        continue
    target=RELEASE/'everterra-c9-1.0.0-preview.144.25-MythicRealms-dev4-Unified.jar'
    child='META-INF/jars/'+ZHU.name
    with zipfile.ZipFile(p) as a,zipfile.ZipFile(target,'w') as b:
        md=json.loads(a.read('fabric.mod.json'))
        assert len(md['jars'])==2 and child not in a.namelist()
        md['jars'].append({'file':child})
        md['custom']['everterra:release']='MythicRealms-dev4-Unified'
        for info in a.infolist():
            b.writestr(info,json.dumps(md,separators=(',',':')).encode() if info.filename=='fabric.mod.json' else a.read(info.filename))
        b.writestr(child,ZHU.read_bytes(),compress_type=zipfile.ZIP_STORED)
    with zipfile.ZipFile(p) as a,zipfile.ZipFile(target) as b:
        assert b.testzip() is None and b.read(child)==ZHU.read_bytes()
        assert set(b.namelist())-set(a.namelist())=={child}
        assert all(b.read(n)==a.read(n) for n in a.namelist() if n!='fabric.mod.json')
        for entry in json.loads(b.read('fabric.mod.json'))['jars']:
            with zipfile.ZipFile(io.BytesIO(b.read(entry['file']))) as c:
                cm=json.loads(c.read('fabric.mod.json'))
                assert c.testzip() is None
                print('Embedded',cm['id'],cm['version'])
shutil.copy2(GECKO,RELEASE/GECKO.name)
jars=sorted(RELEASE.glob('*.jar'))
assert len(jars)==8 and all(zipfile.ZipFile(p).testzip() is None for p in jars)
(RELEASE/'SHA256.txt').write_text(''.join(f'{sha(p)}  {p.name}\n' for p in jars))
(RELEASE/'README.txt').write_text("""EverTerra C9 P144.25 Mythic Realms dev4 Unified
Minecraft 26.3 / Fabric Loader >= 0.20.1 / Java 25
Install ALL eight JARs in the instance's mods folder; do not copy the ZIP into mods.
Remove older EverTerra versions and separate Fenrir, Root Abyss and Zhulong alpha JARs from this instance before installing.
Fenrir alpha41, Nidhogg/Root Abyss alpha41 (boss alpha9, Corpsewing and Rootgnawer), and Zhulong alpha5 are embedded in C9.
Core Perf419 includes the latest Athena, Ares, Hephaestus, Hermes armor models.
GeckoLib 5.5.7 and Fabric API 0.166.0+26.3 are included and required.
Back up saves; new worlds recommended for placement changes. Old releases and saves are untouched by this build.
""",encoding='utf8')
pack=OUT/'EverTerra-C9-P144.25-MythicRealms-dev4-Unified-FULL-INSTALL.zip'
with zipfile.ZipFile(pack,'w',compression=zipfile.ZIP_DEFLATED,compresslevel=3) as z:
    for p in sorted(RELEASE.iterdir()):z.write(p,p.name)
with zipfile.ZipFile(pack) as z:
    assert z.testzip() is None
    assert sum(n.endswith('.jar') for n in z.namelist())==8
    assert all(hashlib.sha256(z.read(p.name)).hexdigest()==sha(p) for p in jars)
(OUT/'FULL-INSTALL-SHA256.txt').write_text(f'{sha(pack)}  {pack.name}\n')
print('FULL-INSTALL VERIFIED',pack,pack.stat().st_size,sha(pack))
