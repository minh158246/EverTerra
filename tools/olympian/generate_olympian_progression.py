"""Reproducible native 26.3 Olympus progression assets. No external model/texture sources."""
from pathlib import Path
import json, random, struct, zlib, math
ROOT=Path(__file__).resolve().parents[2]
RES=ROOT/"src/main/resources"
DATA=RES/"data/everterra_next"
ASSET=RES/"assets/everterra_next"
NS="everterra_next:"
def put(path,obj):
    path.parent.mkdir(parents=True,exist_ok=True)
    path.write_text(json.dumps(obj,indent=2,ensure_ascii=False)+"\n",encoding="utf-8")
def pack(path,obj):
    put(DATA/path,obj)
def asset(path,obj):
    put(ASSET/path,obj)
def item(name):
    return NS+name
def ore_tag(path,key):
    p=RES/"data/minecraft/tags/block"/path
    o=json.loads(p.read_text(encoding="utf-8-sig")) if p.exists() else {"replace":False,"values":[]}
    if item(key) not in o["values"]: o["values"].append(item(key));put(p,o)

ore="aether_crystal_ore"
pack(Path("worldgen/feature/ore_aether_crystal.json"),{
    "type":"minecraft:ore","size":5,"discard_chance_on_air_exposure":0.08,
    "targets":[{"target":{"predicate_type":"minecraft:tag_match","tag":"minecraft:stone_ore_replaceables"},
                "state":item(ore)}]})
pack(Path("worldgen/placed_feature/ore_aether_crystal.json"),{
    "feature":item("ore_aether_crystal"),"placement":[
      {"type":"minecraft:count","count":{"type":"minecraft:uniform","min_inclusive":3,"max_inclusive":5}},
      {"type":"minecraft:in_square"},
      {"type":"minecraft:height_range","height":{"type":"minecraft:uniform","min_inclusive":{"absolute":78},"max_inclusive":{"absolute":210}}},
      {"type":"minecraft:biome"}]})
pack(Path("loot_table/blocks/aether_crystal_ore.json"),{
    "type":"minecraft:block","pools":[{"rolls":1,"entries":[{"type":"minecraft:alternatives","children":[
      {"type":"minecraft:item","condition":"minecraft:tool/can_silk_touch","name":item(ore)},
      {"type":"minecraft:item","name":item("aether_crystal"),"modifier":[
        {"type":"minecraft:apply_bonus","enchantment":"minecraft:fortune","formula":"minecraft:ore_drops"},
        {"type":"minecraft:explosion_decay"}]}]}]}],"random_sequence":item("blocks/"+ore)})
ore_tag("mineable/pickaxe.json",ore)
ore_tag("needs_diamond_tool.json",ore)
asset(Path("models/block/aether_crystal_ore.json"),{"parent":"minecraft:block/cube_all","textures":{"all":item("block/"+ore)}})
asset(Path("items/aether_crystal_ore.json"),{"model":{"type":"minecraft:model","model":item("block/"+ore)}})
asset(Path("blockstates/aether_crystal_ore.json"),{"variants":{"":{"model":item("block/"+ore)}}})
for name in ("aether_crystal","adamant_ingot","divine_ichor","zeus_seal","poseidon_seal","hades_seal","titan_heart","chaos_core"):
    asset(Path("models/item")/(name+".json"),{"parent":"minecraft:item/generated","textures":{"layer0":item("item/"+name)}})
    asset(Path("items")/(name+".json"),{"model":{"type":"minecraft:model","model":item("item/"+name)}})
M="minecraft:"
def recipe(name,pattern,key,count=1):
    assert len(pattern)==3 and all(len(s)==3 for s in pattern)
    assert set("".join(pattern))-{" "}==set(key)
    pack(Path("recipe")/(name+".json"),{
      "type":"minecraft:crafting_shaped","category":"misc","pattern":pattern,"key":key,"result":{"id":item(name),"count":count}})
# Adamant is forged with an expedition to Olympus, diamonds and a Nether heat source.
recipe("adamant_ingot",[" C ","IDI"," B "],{"C":item("aether_crystal"),"I":M+"iron_ingot","D":M+"diamond","B":M+"blaze_powder"},2)
recipe("zeus_thunderbolt",[" AS"," C ","AI "],{"A":item("adamant_ingot"),"S":item("zeus_seal"),"C":item("aether_crystal"),"I":item("divine_ichor")})
recipe("poseidon_trident",["ASA"," P "," I "],{"A":item("adamant_ingot"),"S":item("poseidon_seal"),"P":M+"prismarine_crystals","I":item("divine_ichor")})
recipe("hades_bident",["ASA"," O "," I "],{"A":item("adamant_ingot"),"S":item("hades_seal"),"O":M+"crying_obsidian","I":item("divine_ichor")})
# The Titan king is independent of the three Legendary weapons, but demands multiple boss/rare material resources.
recipe("cronus_scythe",["AHA","ANA","EBS"],{"A":item("adamant_ingot"),"H":item("titan_heart"),
    "N":M+"netherite_ingot","E":M+"echo_shard","B":M+"nether_star","S":item("divine_ichor")})
# The final Primordial Orb consumes all three forged sibling relics; Dragon's Breath and a Wither trophy gate it to proper late-game.
recipe("chaos_orb",["ZCP","ANA","DHD"],{"Z":item("zeus_thunderbolt"),"C":item("chaos_core"),"P":item("poseidon_trident"),
    "A":item("adamant_ingot"),"N":M+"nether_star","D":M+"dragon_breath","H":item("hades_bident")})
def count_pool(name,minn,maxx=None):
    e={"type":"minecraft:item","name":item(name)}
    if maxx is None: v=minn
    else: v={"type":"minecraft:uniform","min":minn,"max":maxx}
    if v!=1: e["modifier"]={"type":"minecraft:set_count","count":v}
    return {"rolls":1,"entries":[e]}
def chest(name,pools):
    p=DATA/"loot_table/chests"/("olympus_"+name+".json")
    o=json.loads(p.read_text(encoding="utf-8-sig"))
    # Keep every earlier pool unchanged, append only new pools. Idempotent reruns.
    exist={e.get("name") for po in o["pools"] for e in po.get("entries",[])}
    for po in pools:
        target=po["entries"][0]["name"]
        if target not in exist: o["pools"].append(po);exist.add(target)
    put(p,o)
chest("materials",[count_pool("divine_ichor",2,3)])
chest("pantheon",[count_pool("zeus_seal",2),count_pool("hades_seal",2)])
chest("poseidon",[count_pool("poseidon_seal",2)])
chest("cronus",[count_pool("titan_heart",1)])
chest("chaos",[count_pool("chaos_core",1)])

# Simple deterministic, non-interpolated original Minecraft pixel textures.
class Pixels:
    def __init__(self,n,base=(0,0,0,0)):
        self.n=n;self.p=[[base for x in range(n)] for y in range(n)]
    def px(self,x,y,c):
        x=int(x);y=int(y)
        if 0<=x<self.n and 0<=y<self.n:self.p[y][x]=tuple(c)+(255,) if len(c)==3 else tuple(c)
    def poly(self,vertices,c):
        loX=max(0,min(v[0] for v in vertices));hiX=min(self.n-1,max(v[0] for v in vertices))
        loY=max(0,min(v[1] for v in vertices));hiY=min(self.n-1,max(v[1] for v in vertices))
        for y in range(loY,hiY+1):
            for x in range(loX,hiX+1):
                a=False;j=len(vertices)-1
                for i,p in enumerate(vertices):
                    q=vertices[j]
                    if ((p[1]>y+.5)!=(q[1]>y+.5)) and x+.5<(q[0]-p[0])*(y+.5-p[1])/(q[1]-p[1])+p[0]:a=not a
                    j=i
                if a:self.px(x,y,c)
    def line(self,x1,y1,x2,y2,c,width=1):
        n=max(abs(x2-x1),abs(y2-y1),1)
        for i in range(n+1):
            x=round(x1+(x2-x1)*i/n);y=round(y1+(y2-y1)*i/n)
            for u in range(width):
                for v in range(width):self.px(x+u-(width-1)//2,y+v-(width-1)//2,c)
    def rect(self,x,z,w,h,c):
        for y in range(z,z+h):
            for u in range(x,x+w):self.px(u,y,c)
    def circle(self,x,y,r,c):
        for yy in range(max(0,y-r),min(self.n,y+r+1)):
            for xx in range(max(0,x-r),min(self.n,x+r+1)):
                if (x-xx)**2+(y-yy)**2<=r*r:self.px(xx,yy,c)
    def save(self,path):
        path.parent.mkdir(parents=True,exist_ok=True)
        def chunk(tag,data):
            return struct.pack(">I",len(data))+tag+data+struct.pack(">I",zlib.crc32(tag+data)&0xffffffff)
        data=b"".join(b"\x00"+bytes(v for c in row for v in c) for row in self.p)
        path.write_bytes(b"\x89PNG\r\n\x1a\n"+chunk(b"IHDR",struct.pack(">IIBBBBB",self.n,self.n,8,6,0,0,0))+chunk(b"IDAT",zlib.compress(data,9))+chunk(b"IEND",b""))
INK=(23,22,39)
GOLD=(203,151,72);HIGOLD=(253,226,156);SGOLD=(126,68,40)
CRYSTAL=(158,241,243);CYAN=(64,171,193);DEEP=(35,74,113)
def save(p,name,block=False):p.save(ASSET/"textures"/("block" if block else "item")/(name+".png"))
# Stone with embedded Aether lodes. Original pixel workflow matched in scale to vanilla blocks.
r=random.Random(9013);p=Pixels(16)
for y in range(16):
    for x in range(16):
        v=r.choice([97,103,106,115,121,122,128,133]);p.px(x,y,(v,v+1,v+5))
for x,y in [(2,3),(10,2),(8,9),(3,12),(13,13)]:
    p.poly([(x-1,y-2),(x+2,y-1),(x+3,y+1),(x,y+3),(x-2,y+1)],DEEP)
    p.poly([(x,y-2),(x+2,y),(x+1,y+2),(x-1,y+1)],CYAN)
    p.line(x,y-1,x,y+1,CRYSTAL);p.px(x+1,y,(226,252,251))
save(p,ore,True)
# Faceted crystalline shard.
p=Pixels(32);p.poly([(6,23),(11,12),(20,3),(25,6),(26,16),(19,29),(10,29)],INK)
p.poly([(8,23),(13,13),(20,5),(24,8),(23,17),(18,27),(11,27)],CYAN)
p.poly([(13,15),(20,5),(19,20),(11,27),(9,23)],CRYSTAL)
p.poly([(19,20),(24,8),(23,17),(18,27)],DEEP)
p.line(13,15,20,5,(234,255,255));p.line(19,20,19,26,(115,217,231))
p.px(22,9,HIGOLD);save(p,"aether_crystal")
# Sculpted gray-purple ingot of adamant; gold edge echoes temple materials.
p=Pixels(32);p.poly([(3,15),(11,7),(25,7),(29,13),(28,22),(20,27),(4,25)],INK)
p.poly([(5,15),(12,9),(24,9),(27,13),(23,18),(7,19)],(118,117,140))
p.poly([(5,17),(7,20),(23,20),(27,15),(26,22),(20,25),(5,23)],(68,57,94))
p.line(8,16,15,10,(192,181,213));p.line(11,19,22,18,GOLD);p.line(22,18,25,14,GOLD)
p.rect(9,21,10,2,(99,87,131));p.px(24,13,HIGOLD);save(p,"adamant_ingot")
# Tiny stoppered gold ichor ampoule.
p=Pixels(32);p.poly([(12,3),(20,3),(22,8),(21,14),(26,23),(23,28),(9,28),(6,23),(11,14),(10,8)],INK)
p.rect(12,4,8,4,SGOLD);p.rect(12,5,8,2,GOLD);p.rect(13,8,6,5,(125,202,204))
p.poly([(12,13),(20,13),(23,22),(22,26),(10,26),(9,22)],(195,137,41))
p.poly([(12,18),(19,16),(22,20),(21,25),(11,25)],GOLD);p.line(12,15,10,22,(246,230,170))
p.circle(18,22,2,HIGOLD);p.px(14,19,(255,248,214));save(p,"divine_ichor")
# Relief medallions with individual mythology icon, never interchangeable.
def seal(name,base,symbol):
    p=Pixels(32);p.poly([(13,2),(19,2),(28,10),(29,20),(22,28),(10,28),(3,20),(4,10)],INK)
    p.poly([(13,4),(19,4),(26,11),(27,20),(21,26),(11,26),(5,20),(6,11)],SGOLD)
    p.circle(16,15,11,GOLD);p.circle(16,15,8,INK);p.circle(16,15,7,base)
    p.line(7,10,13,5,HIGOLD);p.px(22,7,HIGOLD);p.px(25,12,HIGOLD)
    if symbol=="bolt":
        p.poly([(17,7),(11,16),(15,16),(13,24),(22,13),(17,13),(20,7)],HIGOLD)
    elif symbol=="trident":
        p.line(16,8,16,23,HIGOLD,2);p.line(10,9,10,15,HIGOLD,2);p.line(22,9,22,15,HIGOLD,2)
        p.line(10,15,22,15,HIGOLD,2);p.px(16,8,(245,255,255))
    else:
        p.line(11,8,11,16,HIGOLD,2);p.line(21,8,21,16,HIGOLD,2);p.line(11,16,21,16,HIGOLD,2);p.line(16,16,16,24,HIGOLD,2)
    save(p,name)
seal("zeus_seal",(69,79,125),"bolt")
seal("poseidon_seal",(27,94,128),"trident")
seal("hades_seal",(107,36,59),"bident")
# Titan Heart: ancient bronze ribbed shell with amber incandescent core.
p=Pixels(32);p.poly([(6,6),(12,4),(16,9),(20,4),(26,6),(29,13),(25,22),(16,30),(7,22),(3,13)],INK)
p.poly([(7,8),(12,6),(16,11),(20,6),(25,8),(27,14),(23,21),(16,27),(9,21),(5,14)],SGOLD)
p.poly([(11,10),(16,15),(21,10),(23,15),(20,20),(16,25),(12,20),(9,15)],(225,91,37))
p.poly([(13,13),(16,17),(19,13),(20,17),(16,23),(12,17)],HIGOLD);p.line(9,9,6,15,GOLD);p.line(25,9,23,17,GOLD);save(p,"titan_heart")
# Primordial Chaos Core: dimensional raw singularity, distinct from its finished weapon.
p=Pixels(32);p.poly([(15,2),(25,7),(29,15),(26,24),(16,30),(6,25),(3,15),(7,6)],INK)
p.circle(16,16,11,(38,20,63));p.circle(16,16,8,(73,38,121));p.circle(16,16,6,(9,7,24))
p.line(8,9,12,7,(166,76,224));p.line(12,7,18,9,(166,76,224));p.line(19,21,24,19,(166,76,224))
p.line(24,19,26,13,(231,175,251));p.line(10,19,12,21,(231,175,251));p.line(15,11,17,15,(236,199,255))
p.px(18,8,HIGOLD);p.px(8,17,(114,243,247));p.px(23,23,(236,66,100));save(p,"chaos_core")

localization={
 "block.everterra_next.aether_crystal_ore":"Aether Crystal Ore",
 "item.everterra_next.aether_crystal":"Aether Crystal",
 "item.everterra_next.adamant_ingot":"Adamant Ingot",
 "item.everterra_next.divine_ichor":"Divine Ichor",
 "item.everterra_next.zeus_seal":"Keraunic Seal",
 "item.everterra_next.poseidon_seal":"Thalassic Seal",
 "item.everterra_next.hades_seal":"Stygian Seal",
 "item.everterra_next.titan_heart":"Titan Heart",
 "item.everterra_next.chaos_core":"Chaos Core"
}
put(ROOT/"tools/olympian/olympian_materials_lang_fragment.json",localization)
print("Olympian progression materials, loot pools, six recipes and textures generated.")
# Discover crafting recipes automatically after obtaining the signature ingredient.
for recipe_name,source in {
    "adamant_ingot":"aether_crystal",
    "zeus_thunderbolt":"zeus_seal",
    "poseidon_trident":"poseidon_seal",
    "hades_bident":"hades_seal",
    "cronus_scythe":"titan_heart",
    "chaos_orb":"chaos_core",
}.items():
    pack(Path("advancement/recipes/olympian")/(recipe_name+".json"),{
      "parent":"minecraft:recipes/root","criteria":{
        "has_material":{"trigger":"minecraft:inventory_changed","conditions":{"items":[{"items":item(source)}]}},
        "has_the_recipe":{"trigger":"minecraft:recipe_unlocked","conditions":{"recipes":item(recipe_name)}}},
      "requirements":[["has_material","has_the_recipe"]],"rewards":{"recipes":[item(recipe_name)]}})
