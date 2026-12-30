"""Split the verified P144.5 release into independent height engine and C9 addon.
P144.5 artifacts and sources are untouched; gameplay classes are copied byte-for-byte.
"""
from pathlib import Path
import json, zipfile, hashlib, subprocess, shutil, os, sys
root=Path(__file__).resolve().parents[3]
os.chdir(root)
src=Path(__file__).resolve().parent
old=root/'build/c9-p144.5/modules'
out=Path(sys.argv[sys.argv.index('--out')+1]).resolve() if '--out' in sys.argv else root/'build/height-engine-v1'
mods=out/'mods'; classes=out/'classes'
mods.mkdir(parents=True,exist_ok=True); classes.mkdir(exist_ok=True)
jdk=Path(r'C:\Program Files\Eclipse Adoptium\jdk-25.0.5.8-hotspot/bin')
def sha(p):return hashlib.sha256(p.read_bytes()).hexdigest()
def writejson(z,name,data):z.writestr(name,json.dumps(data,indent=2)+'\n')
def javac(dest,cp,files):
    dest.mkdir(parents=True,exist_ok=True)
    args=out/'javac.args'
    args.write_text('\n'.join(json.dumps(str(x)) for x in ['-proc:none','--release','25','-encoding','UTF-8','-cp',cp,'-d',dest,*files])+'\n',encoding='utf-8')
    subprocess.run([jdk/'javac.exe','@'+str(args)],check=True)
launch=json.loads((root/'build/alpha-client-launch.json').read_text(encoding='utf-8-sig'))
deps=';'.join(s for s in launch['classpath'].split(';') if not s.startswith((str(root/'build/classes'),str(root/'build/resources'))))
engine_src=src.parent
names='HeightPlugin HeightPreLaunch WorldBorderMixin BlockPosMarker ChunkDataMarker LevelMarker NetworkMarker LanGuardMixin'.split()
javac(classes,deps,[*(engine_src/(n+'.java') for n in names),src/'HeightProfileGuard.java',src/'ConnectGuardMixin.java',src/'SaveGuardMixin.java',src/'CreateWorldGuardMixin.java',src/'OpenWorldGuardMixin.java'])
engine=mods/'everterra-height-engine-1.0.0+storagefix.2-mc26.3.jar'
mix=json.loads((engine_src/'height14400.mixins.json').read_text())
mix['client']+=['CreateWorldGuardMixin','OpenWorldGuardMixin']
meta=dict(schemaVersion=1,id='everterra_height14400',name='EverTerra Height Engine',version='1.0.0+storagefix.2',environment='*',mixins=['height14400.mixins.json'],depends={'fabricloader':'>=0.20.1','minecraft':'26.3','java':'>=25'},entrypoints={'preLaunch':['com.everterra.height14400.HeightPreLaunch']})
common=next(Path(p) for p in deps.split(';') if 'minecraft-common-' in Path(p).name and p.endswith('.jar'))
with zipfile.ZipFile(common) as mc:
    dimension=json.loads(mc.read('data/minecraft/dimension_type/overworld.json'))
dimension.update(min_y=-2032,height=16432,logical_height=16432)
with zipfile.ZipFile(engine,'w',zipfile.ZIP_DEFLATED) as z:
    for p in sorted(classes.rglob('*.class')):z.write(p,p.relative_to(classes).as_posix())
    writejson(z,'fabric.mod.json',meta)
    writejson(z,'height14400.mixins.json',mix)
    writejson(z,'data/minecraft/dimension_type/overworld.json',dimension)
if '--engine-only' in sys.argv:
    print('STANDALONE BUILD PASS',sha(engine));sys.exit(0)
old_c9=old/'everterra-c9-1.0.0-preview.144.5.jar'
assert sha(old_c9)=='fa137d15f5326af7f2a1174e7cf3156e8924989c1cfc6a7ce992fa3c935b3eb4'
c9=mods/'everterra-c9-1.0.0-preview.144.6.jar'
with zipfile.ZipFile(old_c9) as a,zipfile.ZipFile(c9,'w',zipfile.ZIP_DEFLATED) as b:
    m=json.loads(a.read('fabric.mod.json'))
    m['version']='1.0.0-preview.144.6'
    m['name']='EverTerra Nine Heavens - Yggdrasil'
    m['mixins']=['c9.mixins.json']
    m['entrypoints'].pop('preLaunch')
    m['depends']['everterra_height14400']='=1.0.0'
    m.pop('breaks',None)
    for i in a.infolist():
        if i.filename.startswith('com/everterra/height14400/') or i.filename in ('fabric.mod.json','height14400.mixins.json'):continue
        b.writestr(i,a.read(i))
    writejson(b,'fabric.mod.json',m)
with zipfile.ZipFile(old_c9) as a,zipfile.ZipFile(c9) as b,zipfile.ZipFile(engine) as e:
    assert not any(n.startswith('com/everterra/height14400/') for n in b.namelist())
    assert not(set(b.namelist()) & set(e.namelist()) - {'fabric.mod.json'})
    assert all(a.read(n)==b.read(n) for n in b.namelist() if n!='fabric.mod.json')
    assert 'everterra_next' not in json.loads(e.read('fabric.mod.json'))['depends']
for p in old.glob('*.jar'):
    if p!=old_c9:
        shutil.copyfile(p,mods/p.name)
        assert sha(mods/p.name)==sha(p)
manifest={p.name:sha(p) for p in sorted(mods.glob('*.jar'))}
assert len(manifest)==6
(out/'manifest.json').write_text(json.dumps(manifest,indent=2)+'\n')
print('SPLIT BUILD PASS',json.dumps(manifest,indent=2))
