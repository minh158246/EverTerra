"""Check packaged assets separately from Minecraft launch, then export the 3D source files for review."""
from pathlib import Path
import re,sys,json,hashlib,zipfile,subprocess
base=Path(__file__).resolve().parent
tag=sys.argv[1]
if not re.fullmatch('[a-z]+[0-9]+',tag):raise ValueError(tag)
where=base/'build'/tag
path=next(where.glob('everterra-root-abyss*.jar'))
prefix='assets/everterra_abyss/'
with zipfile.ZipFile(path) as jar:
    assert jar.testzip() is None
    assert not any(n.endswith(('AbyssPlay.class','AbyssAudit.class')) for n in jar.namelist())
    for name in jar.namelist():
        if name.endswith('.json'):json.loads(jar.read(name))
    geo='geckolib/models/nidhogg.geo.json'
    anim='geckolib/animations/nidhogg.animation.json'
    bones=json.loads(jar.read(prefix+geo))['minecraft:geometry'][0]['bones']
    names={b['name'] for b in bones}
    assert len(names)==len(bones)
    assert all(b.get('parent','root') in names for b in bones)
    clips=json.loads(jar.read(prefix+anim))['animations']
    for k,v in clips.items():
        assert k.startswith('animation.nidhogg_') and set(v['bones'])<=names and v['animation_length']>0
        for b,tracks in v['bones'].items():
            for track,keys in tracks.items():
                assert max(float(t) for t in keys)<=v['animation_length']
    events=json.loads(jar.read(prefix+'sounds.json'))
    for key,data in events.items():
        audio=jar.read(prefix+'sounds/'+key+'.ogg')
        assert audio.startswith(b'OggS') and data['sounds']==['everterra_abyss:'+key]
        subprocess.run(['ffmpeg','-v','error','-xerror','-i','pipe:0','-f','null','-'],input=audio,check=True)
    assert len(events)==25 and len(clips)==34
    registered=re.search(r'for\(String cue:"([^"]+)"\.split', (base/'java/abyss/RootAbyss.java').read_text(encoding='utf8')).group(1).split()
    assert set(events)=={"nidhogg_"+cue for cue in registered}
    print(len(bones),'bones',sum(len(b['cubes']) for b in bones),'cuboids',len(clips),'clips',len(events),'OGG decoded')
    dest=where/'nidhogg-model'
    dest.mkdir(exist_ok=True)
    for entry in [geo,anim,'textures/entity/nidhogg.png']:
        content=jar.read(prefix+entry)
        p=dest/Path(entry).name
        if p.exists() and p.read_bytes()!=content:raise ValueError('A local model was edited')
        if not p.exists():p.write_bytes(content)
print('PASS',path,hashlib.sha256(path.read_bytes()).hexdigest())
