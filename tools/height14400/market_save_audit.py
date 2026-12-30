"""Verify four distinct native traders and saved offers in the first Midgard market.
Run on a stopped isolated world; does not modify the save."""
from pathlib import Path
import csv, gzip, sys, zlib
sys.dont_write_bytecode=True
sys.path.insert(0,str(Path(__file__).resolve().parents[1]/"olympian"))
from schematic_import import NBT
atlas,world=map(Path,sys.argv[1:3])
with atlas.open(encoding="utf-8-sig",newline="") as f:
    site=next(r for r in csv.DictReader(f) if r["realm"]=="2" and r["scale"]=="FIELD")
x,y,z=(int(site["world_"+a]) for a in "xyz")
root=world/"dimensions/minecraft/overworld/entities"
professions={}
for rx in range((x-32)//512,(x+32)//512+1):
    for rz in range((z-32)//512,(z+32)//512+1):
        p=root/f"r.{rx}.{rz}.mca"
        if not p.is_file():continue
        b=p.read_bytes()
        for i in range(0,4096,4):
            off=int.from_bytes(b[i:i+3],"big")*4096
            if not off:continue
            size=int.from_bytes(b[off:off+4],"big")
            kind=b[off+4];raw=b[off+5:off+4+size]
            if kind not in (1,2):continue
            data=NBT(zlib.decompress(raw) if kind==2 else gzip.decompress(raw)).root()
            for e in data.get("Entities",data.get("entities",[])):
                pos=e.get("Pos",e.get("pos",[]))
                if e.get("id")!="minecraft:villager" or not pos:continue
                if abs(pos[0]-x)>32 or abs(pos[1]-y)>8 or abs(pos[2]-z)>32:continue
                job=e["VillagerData"]["profession"]
                offers=e.get("Offers",{})
                recipes=offers.get("Recipes",offers.get("recipes",[]))
                assert e.get("Xp",0)>0 and recipes,(job,pos,offers)
                assert job not in professions,(job,pos,"duplicate")
                professions[job]=len(recipes)
assert set(professions)=={"minecraft:farmer","minecraft:shepherd","minecraft:fletcher","minecraft:fisherman"},professions
print("MARKET SAVE PASS four locked professions, offers and no duplicates",professions)
