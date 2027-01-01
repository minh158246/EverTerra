"""Read only the seed 42 integrated test fixture after Minecraft exits."""
import gzip,re,sys,zlib
from pathlib import Path
tag,trial=sys.argv[1:]
if not all(re.fullmatch('[a-z0-9-]+',name) for name in (tag,trial)):raise ValueError('Unsafe label')
test=Path(__file__).resolve().parents[1]/'build/root-abyss'/tag/('client-'+trial)
assert 'ABYSS CLIENT PASS' in (test/'stdout.txt').read_text(errors='replace')
world=test/'saves/Niflheim isolated QA/dimensions/minecraft/overworld'
data=gzip.decompress((world/'data/everterra_next/c9_world.dat').read_bytes())
assert b'\x03\x00\x11nidhoggDefeatedV1\x00\x00\x00\x01' in data
region=(world/'entities/r.-30.17.mca').read_bytes()
records=[]
for i in range(0,4096,4):
    start=int.from_bytes(region[i:i+3],'big')*4096
    if not start:continue
    size=int.from_bytes(region[start:start+4],'big')
    assert region[start+4]==2
    records.append(zlib.decompress(region[start+5:start+4+size]))
ids={s.decode() for record in records for s in re.findall(rb'everterra_abyss:([a-z_]+)',record)}
print('Victory flag = 1. Abyss IDs in arena entity region:',sorted(ids))
assert {'nidhogg_scale','nidhogg_fang','rootheart_shard','corpse_wing_fragment'}<=ids
assert not {'nidhogg','nidhogg_joint','nidhogg_plate'}&ids
