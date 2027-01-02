"""Check both packages, rig references, unique sound payloads and equipment recipes."""
import hashlib,json,re,sys,zipfile
from pathlib import Path
root=Path(__file__).resolve().parent
tag=sys.argv[1]
assert re.fullmatch('[a-z]+[0-9]+',tag)
base=root/'build'/tag
bb=json.loads((base/'editable/fenrir.bbmodel').read_text(encoding='utf8'))
moves=[n.lower() for n in re.findall(r'^    ([A-Z_]+)\(', (root/'java/Move.java').read_text(),re.M)[1:16]]
assert len(set(moves))==15
common=None
hashes=[]
for edition in ['solo','c9']:
    jar=base/f'fenrir-{edition}-{tag}+mc26.3.jar'
    with zipfile.ZipFile(jar) as z:
        files=set(z.namelist())
        assert z.testzip() is None and len(files)==len(z.namelist())
        assert not any('TrialPlay' in f or 'Audit.class' in f for f in files)
        assert ('data/fenrir/dimension/midgard.json' in files)==(edition=='solo')
        assert ('wolf/mixin/LyngviReserveMixin.class' in files)==(edition=='c9')
        data={f:json.loads(z.read(f)) for f in files if f.endswith('.json')}
        prefix='assets/fenrir/'
        geo=data[prefix+'geckolib/models/fenrir.geo.json']['minecraft:geometry'][0]['bones']
        bones={b['name'] for b in geo}
        assert len(bones)==len(geo) and all(b.get('parent','root') in bones for b in geo)
        assert all(f'cuff{i}' in bones and f'paw{i}' in bones for i in range(4))
        cubes=sum(len(b['cubes']) for b in geo)
        assert cubes==len(bb['elements'])
        animations=data[prefix+'geckolib/animations/fenrir.animation.json']['animations']
        assert all('animation.fenrir.'+m in animations for m in moves)
        assert all(set(a['bones'])<=bones for a in animations.values())
        cues=data[prefix+'sounds.json']
        payloads={}
        for name,entry in cues.items():
            key=entry['sounds'][0]['name'].split(':')[1]
            payload=z.read(prefix+'sounds/'+key+'.ogg')
            assert payload.startswith(b'OggS')
            # Compare compressed packets independently of Ogg serials, checksums and comments.
            at=0;parts=[]
            while at<len(payload):
                assert payload[at:at+4]==b'OggS'
                count=payload[at+26]
                start=at+27+count
                at=start+sum(payload[start-count:start])
                parts.append(payload[start:at])
            payloads[name]=hashlib.sha256(b''.join(parts[2:])).digest()
        assert len(set(payloads.values()))==len(cues)==92
        assert all(m+'_'+k in cues for m in moves for k in ('wind','strike','impact','echo'))
        recipes=[v for k,v in data.items() if k.startswith('data/fenrir/recipe/')]
        assert len(recipes)==5
        for recipe in recipes:
            for entry in recipe['ingredients']+[recipe['result']['id']]:
                if entry.startswith('fenrir:'):
                    assert prefix+'items/'+entry.split(':')[1]+'.json' in files
        current={n:hashlib.sha256(z.read(n)).digest() for n in files if n.startswith(prefix) or n.startswith('wolf/') and n.split('/')[-1].split('.')[0] in ['Fenrir','Motion','Move','WolfClient']}
        if common is not None:assert current==common
        common=current
        print(edition,len(bones),'bones',cubes,'cubes',len(animations),'clips',len(cues),'distinct Ogg payloads',len(recipes),'recipes')
    hashes.append(hashlib.sha256(jar.read_bytes()).hexdigest()+'  '+jar.name)
print(*hashes,sep='\n')
(base/'SHA256.txt').write_text('\n'.join(hashes)+'\n',encoding='ascii')
