"""Check the exact standalone Nidhogg test world after clean shutdown, read-only."""
from pathlib import Path
import gzip,zlib,re,sys
tag=sys.argv[1]
assert re.fullmatch(r'dev[0-9]+',tag)
home=Path(__file__).resolve().parents[1]
world=home/'build/mythic-split'/tag/'client-dragon1/saves/Standalone dragon QA'
p,=world.rglob('boss_ledger.dat')
assert b'\x03\x00\x11nidhoggDefeatedV1\x00\x00\x00\x01' in gzip.decompress(p.read_bytes())
p,=[p for p in world.rglob('r.2.1.mca') if 'everterra_bosses' in p.parts and 'entities' in p.parts]
raw=p.read_bytes();records=[]
for i in range(0,4096,4):
    start=int.from_bytes(raw[i:i+3],'big')*4096
    if not start:continue
    size=int.from_bytes(raw[start:start+4],'big')
    assert raw[start+4]==2
    records.append(zlib.decompress(raw[start+5:start+4+size]))
ids={s.decode() for record in records for s in re.findall(rb'everterra_abyss:([a-z_]+)',record)}
assert {'nidhogg_scale','nidhogg_fang','rootheart_shard','corpse_wing_fragment'}<=ids
assert not {'nidhogg','nidhogg_joint','nidhogg_plate'}&ids
print('Saved victory, four drops and no live boss parts PASS',sorted(ids))
