"""Package only a verified P144.12 build. Verify exact six-module manifests and actual test evidence."""
from pathlib import Path
import hashlib,json,zipfile,re,shutil,sys
root=Path(__file__).resolve().parents[2]
build=root/'build/c9-p144.12'
def sha(p):return hashlib.sha256(p.read_bytes()).hexdigest()
mods=sorted((build/'modules').glob('*.jar'));manifest={p.name:sha(p) for p in mods}
assert len(manifest)==6 and (build/'SHA256.txt').read_text().strip()=='\n'.join(h+'  '+n for n,h in manifest.items())
def checkmod(p):
    for n,h in manifest.items():assert sha(p/'mods'/n)==h,(p,n)
def expect(log,tokens):
    s=log.read_text(encoding='utf8',errors='replace')
    for token in tokens:assert token in s,(log,token)
    assert not any(x in s for x in ('C9 FAIL','OutOfMemoryError','Encountered an unexpected exception','Game crashed'))
    return s
art=build/'client-art';client=build/'client-final';server=build/'qa-final';safety=build/'qa-safety-a';network=build/'network-a'
for d in (art,client,server,safety,network/'client',network/'server'):checkmod(d)
artlog=expect(art/'stdout.txt',['C9 EXTERIORS PASS 10 physical landmarks','Stopping!'])
for id in range(10):assert f'C9 LANDMARK PASS {id} ' in artlog
native=expect(client/'stdout.txt',['ALPHA PASS P144 C9 client all realms and return','C9 NATIVE CULTURAL ROOF PASS','C9 LIVE DISTRICT PASS','C9 horizon current-layer-only captures completed','Stopping!'])
for id in range(10):
    assert f'C9 CLIENT REAL NODE {id} ' in native and f'C9 SHRINE VIEW PASS {id} ' in native
for mode in ('create','reload'):
    expect(server/(mode+'.log'),[f'C9 AUDIT PASS {mode}','C9 PATH PASS','C9 SITE PASS GREAT','C9 VAULT PASS','C9 CYCLE PASS','C9 MULTI PASS'] + (['C9 HEIGHT PASS'] if mode == 'create' else []))
    expect(safety/(mode+'.log'),[f'C9 AUDIT PASS {mode}','C9 SAFETY PASS','C9 PATH PASS'])
receipt=json.loads((network/'verified.json').read_text())
assert receipt['modules']==manifest and receipt['clientExit']==0 and receipt['serverExit']==0
audit=(build/'native-blueprint-art-audit.txt').read_text(encoding='utf-8-sig',errors='replace')
assert audit.count('100.000%')>=3 and audit.count('material differences: []')>=3
reload_check=(build/'native-blueprint-reload-audit.txt').read_text(encoding='utf-8-sig',errors='replace')
assert '100.000%' in reload_check and 'material differences: []' in reload_check
shots=sorted(art.glob('landmark*.png'));assert len(shots)==23
for p in shots:assert p.stat().st_size>1024
views=sorted(client.glob('shrine-*.png'));assert len(views)==10
def warnings(log):
    a=[int(x) for x in re.findall(r'Running (\d+)ms or \d+ ticks behind',log)]
    return max(a) if a else 0
proof=[
    'P144.12 final: exact six-module manifest checked against all native fixtures.',
    'Native test: 10 landmark exteriors (13 extra front/interior angles) at render4; 10 Norn shrines and all 11 arrivals/return, OpenGL.',
    'Native server seed42 create/reload, negative seed safety create/reload and real non-OP loopback TCP receipt.',
    'Previous P144.11 launch once failed with native access violation before world; P144.9 Vulkan failed at startup. Final P144.12 claims OpenGL runs only.',
    f'Largest server-behind warning, render4 art: {warnings(artlog)/1000:.2f}s; render2 full route: {warnings(native)/1000:.2f}s. These are worst observed tick lag, not general benchmarks.',
    'Native exact imported block-state audit (explicit properties and material names, omitted default values not rechecked):',audit,
    'Native replay after create/reload (sampled loaded chunks):',reload_check,
    'Seed42 has 411 landmarks. Current art visits one per realm and checks all four size classes, not every location.',
    'No GTK/shader/max-render or large multiplayer claim. Two vanilla portals unchanged.'
]
report=build/'C9-P144.12-QA.txt';report.write_text('\n'.join(proof)+'\n',encoding='utf8')
archive=build/f'EverTerra-C9-P144.12-{manifest[next(n for n in manifest if "everterra-c9-" in n)][:10]}.zip'
with zipfile.ZipFile(archive,'w',zipfile.ZIP_STORED) as z:
    for p in mods:z.write(p,'mods/'+p.name)
    for p in [build/'SHA256.txt',build/'README-VI.txt',build/'C9-Site-Atlas-Seed42.html',build/'C9-Sites-Seed42.csv',report,root/'C9_ARCHITECTURE_SOURCES.md']:
        z.write(p,p.name)
    for p in shots:z.write(p,'qa/landmarks/'+p.name)
    for p in views:z.write(p,'qa/shrines/'+p.name)
    for p in sorted(client.glob('vista-*.png')):z.write(p,'qa/vistas/'+p.name)
    z.write(network/'verified.json','qa/network-receipt.json')
with zipfile.ZipFile(archive) as z:
    assert z.testzip() is None
    for n,h in manifest.items():assert hashlib.sha256(z.read('mods/'+n)).hexdigest()==h
checkpoint=build/'EverTerra-C9-P144.12-Source-Checkpoint.zip'
with zipfile.ZipFile(checkpoint,'w',zipfile.ZIP_DEFLATED) as z:
    for p in sorted((root/'src/c9').rglob('*')):
        if p.is_file():z.write(p,p.relative_to(root).as_posix())
    for q in ['tools/height14400','tools/art/c9_bake_licensed.py','tools/art/c9_native_blueprint_audit.py','tools/art/c9-reference-buildschem','tools/olympian/schematic_import.py']:
        t=root/q
        for p in ([t] if t.is_file() else t.rglob('*')):
            if p.is_file() and '__pycache__' not in p.parts:z.write(p,p.relative_to(root).as_posix())
    for p in [build/'SHA256.txt',report,root/'C9_ARCHITECTURE_SOURCES.md',build/'README-VI.txt']:z.write(p,p.name)
with zipfile.ZipFile(checkpoint) as z:assert z.testzip() is None
print('PACKAGE PASS',archive.name,archive.stat().st_size,sha(archive))
print('SOURCE PASS',checkpoint.name,checkpoint.stat().st_size,sha(checkpoint))

