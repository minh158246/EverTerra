from pathlib import Path
import sys,subprocess,shutil,hashlib,json,zipfile,os
home=Path(__file__).resolve().parent;root=home.parent
sys.path.insert(0,str(root/'lowspec-chunks'))
from build import compile_java,pack
tag=sys.argv[1] if len(sys.argv)>1 else 'alpha27'
assert tag in ('alpha27','alpha28','alpha29','alpha30','alpha31','alpha32','alpha33','alpha34','alpha35','alpha36','alpha37','alpha38','alpha39','alpha40','alpha41')
dest=home/'build'/tag;dest.mkdir(exist_ok=False)
prior=home/'build/alpha26'
base=root/'build/c9-verified-p25-g/modules'
def sha(p):return hashlib.sha256(p.read_bytes()).hexdigest()
oldc9=prior/'fenrir-c9-alpha26+mc26.3.jar'
assert sha(oldc9)=='4c8bfbe863c0028e69d656d7bc7c5fea9982328a38db74a7be31280eab9b3625'
for ver in ('c9','solo'):
    work=dest/ver
    res=work/'res'
    shutil.copytree(prior/ver/'res',res)
    subprocess.run([sys.executable,home/'gear_art.py',res],check=True)
    m=res/'fabric.mod.json';data=json.loads(m.read_text());data['version']='0.1.0-'+tag;m.write_text(json.dumps(data))
    mix=res/'fenrir.mixins.json';cfg=json.loads(mix.read_text());cfg['client']+=['VanargandrFirstPersonMixin','VanargandrHumanoidMixin'];mix.write_text(json.dumps(cfg))
    sources=list((home/'java').glob('*.java'))+list((home/ver).glob('*.java'))
    extra=sorted(base.glob('*.jar')) if ver=='c9' else []
    classes=work/'classes';compile_java(sources,classes,extra)
    # Preserve unchanged inner boss-renderer classes; only the entrypoint gains a registration.
    with zipfile.ZipFile(prior/f'fenrir-{ver}-alpha26+mc26.3.jar') as old:
        for n in old.namelist():
            if n.startswith('wolf/WolfClient$') and n.endswith('.class'):(classes/n).write_bytes(old.read(n))
    jar=dest/f'fenrir-{ver}-{tag}+mc26.3.jar';pack(classes,jar,res)
    with zipfile.ZipFile(prior/f'fenrir-{ver}-alpha26+mc26.3.jar') as old,zipfile.ZipFile(jar) as new:
        removed=set(old.namelist())-set(new.namelist())
        expected_removed={f'assets/fenrir/{path}/{item}.{ext}' for item in ('gleipnir','heart_of_ragnarok') for path,ext in [('items','json'),('models/item','json'),('textures/item','png')]}|{f'data/fenrir/recipe/{item}.json' for item in ('gleipnir','heart_of_ragnarok')}
        assert removed==expected_removed,removed
        changed=[n for n in old.namelist() if n in new.namelist() and old.read(n)!=new.read(n)]
        # Every non-wearable boss asset, sound, animation, skill class and recipe must be identical.
        for n in changed:
            ok=n in ['fabric.mod.json','wolf/WolfMod.class','wolf/Relic.class','wolf/WolfClient.class','assets/fenrir/lang/en_us.json','fenrir.mixins.json'] or n.startswith('assets/fenrir/textures/item/') or n.startswith('assets/fenrir/models/item/') or n.startswith('assets/fenrir/items/')
            if not ok:raise AssertionError('Unexpected changed '+n)
        added=set(new.namelist())-set(old.namelist())
        assert all(n.startswith(('wolf/FenrirMantleClient','wolf/VanargandrSkill','wolf/VanargandrSlash','wolf/mixin/Vanargandr','data/fenrir/weapon_attributes/','assets/fenrir/player_animations/','assets/fenrir/textures/item/','assets/fenrir/textures/entity/equipment/','assets/fenrir/models/item/')) for n in added),added
        assert new.testzip() is None
        print('CHANGED',changed,'ADDED',sorted(added))
    print(jar,sha(jar))
(dest/'SHA256.txt').write_text(''.join(f'{sha(p)}  {p.name}\n' for p in sorted(dest.glob('*.jar'))))

