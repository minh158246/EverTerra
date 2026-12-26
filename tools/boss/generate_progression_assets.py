from pathlib import Path
import json,math,random,struct,zlib
a=Path("src/main/resources/assets/everterra_next")
r=Path("src/main/resources/data/everterra_next")
lang=Path("src/client/resources/assets/everterra_next/lang/en_us.json")
titles={"oath_seal":"Oath Seal","tide_seal":"Tide Seal","dawn_seal":"Dawn Seal","titan_writ":"Titan Writ","titans_witness":"Titan's Witness","void_germ":"Void Germ","origin_sigil":"Origin Sigil","titan_alloy":"Titan Alloy","clockwork_shard":"Clockwork Shard","origin_glass":"Origin Glass","collapsed_star":"Collapsed Star"}
colors={"oath_seal":("332642","906ecd","eee0ad"),"tide_seal":("254a58","55c8d4","ffffc6"),"dawn_seal":("833a21","ffaf56","fff9ac"),"titan_writ":("513321","aa6a36","e9cc77"),"titans_witness":("332c30","c28337","fff3b8"),"void_germ":("291d43","9258eb","e7ceff"),"origin_sigil":("301d47","da8bff","fff2f5"),"titan_alloy":("574344","bc8a55","ffe2a4"),"clockwork_shard":("4a3731","bb7c45","ffe4af"),"origin_glass":("132849","6c9fce","e2ebff"),"collapsed_star":("2b183b","b658dc","fff0c2")}
def output(path,value):
    path.parent.mkdir(parents=True,exist_ok=True);path.write_text(json.dumps(value,ensure_ascii=False,indent=2)+"\n",encoding="utf8")
def rgb(c):return tuple(bytes.fromhex(c))+(255,) if isinstance(c,str) else c
class Canvas:
    def __init__(self): self.data=bytearray(32*32*4)
    def pix(self,x,y,c):
        x,y=int(x),int(y)
        if 0<=x<32 and 0<=y<32:self.data[4*(y*32+x):4*(y*32+x)+4]=bytes(rgb(c))
    def line(self,pts,c,w=1):
        for (x,y),(xx,yy) in zip(pts,pts[1:]):
            n=max(abs(xx-x),abs(yy-y),1)*2
            for i in range(n+1):
                a=round(x+(xx-x)*i/n);b=round(y+(yy-y)*i/n)
                for dy in range(-(w//2),w//2+1):
                    for dx in range(-(w//2),w//2+1):self.pix(a+dx,b+dy,c)
    def poly(self,pts,c):
        for y in range(32):
            for x in range(32):
                hit=False
                for (a,b),(u,v) in zip(pts,pts[1:]+pts[:1]):
                    if (b>y)!=(v>y) and x<(u-a)*(y-b)/(v-b)+a:hit=not hit
                if hit:self.pix(x,y,c)
    def circle(self,cx,cy,r,c,edge=False):
        for y in range(32):
            for x in range(32):
                dis=math.hypot(x-cx,y-cy)
                if (r-1.4<=dis<=r if edge else dis<=r):self.pix(x,y,c)
    def save(self,path):
        def chunk(k,b):return struct.pack(">I",len(b))+k+b+struct.pack(">I",zlib.crc32(k+b)&0xffffffff)
        path.parent.mkdir(parents=True,exist_ok=True)
        raw=b"".join(b"\0"+bytes(self.data[i*128:(i+1)*128]) for i in range(32))
        path.write_bytes(b"\x89PNG\r\n\x1a\n"+chunk(b"IHDR",struct.pack(">IIBBBBB",32,32,8,6,0,0,0))+chunk(b"IDAT",zlib.compress(raw))+chunk(b"IEND",b""))
hexagon=[(16,2),(28,9),(28,22),(16,30),(4,22),(4,9)]
for name in titles:
    dark,mid,light=colors[name];im=Canvas()
    if name.endswith("_seal") or name=="origin_sigil":
        im.poly(hexagon,dark);im.line(hexagon+[hexagon[0]],light,2);im.poly([(16,7),(24,12),(23,20),(16,25),(9,20),(8,12)],mid)
        if name=="oath_seal":im.poly([(16,10),(21,17),(16,24),(11,17)],dark);im.line([(8,15),(16,18),(24,15)],light,2)
        elif name=="tide_seal":im.line([(8,16),(13,12),(18,18),(23,12)],light,3);im.line([(8,21),(13,17),(18,23),(23,17)],dark,2)
        elif name=="dawn_seal":im.circle(16,16,4,light);im.line([(16,6),(16,25)],light);im.line([(7,16),(25,16)],light)
        else:im.circle(16,16,7,dark);im.circle(16,16,7,light,True);im.line([(16,5),(16,27)],light);im.line([(5,16),(27,16)],light)
    elif name=="titan_writ":
        im.poly([(5,4),(26,4),(29,9),(26,12),(26,25),(29,28),(22,30),(6,30),(3,25),(6,22),(6,10),(3,7)],dark)
        im.poly([(7,8),(23,8),(23,26),(7,26)],mid)
        for y,x in [(11,18),(14,22),(17,17),(20,20)]:im.line([(10,y),(x,y)],light)
        im.circle(23,24,5,light);im.circle(23,24,3,"7d2940")
    elif name=="titans_witness":
        im.poly([(5,6),(10,13),(16,3),(22,13),(27,6),(25,24),(7,24)],dark);im.poly([(8,10),(11,16),(16,8),(21,16),(24,10),(23,21),(9,21)],mid);im.line([(9,24),(23,24)],light,3);im.circle(16,18,2,light)
    elif name=="void_germ":
        im.poly([(16,1),(24,6),(29,14),(25,24),(16,31),(6,23),(3,14),(8,5)],dark)
        im.circle(16,16,12,light,True);im.circle(16,16,9,mid,True);im.circle(16,16,6,"0a0714");im.line([(16,8),(11,15),(18,19),(14,25)],light,2)
    elif name=="titan_alloy":
        im.poly([(2,18),(8,8),(24,5),(30,15),(25,25),(8,27)],dark);im.poly([(8,10),(23,8),(28,15),(12,18)],light);im.poly([(12,18),(28,15),(23,23),(8,25)],mid)
    elif name=="clockwork_shard":
        im.poly([(16,1),(23,6),(21,12),(30,18),(22,25),(16,30),(10,24),(2,19),(9,10),(7,5)],dark);im.circle(16,16,9,mid);im.circle(16,16,9,light,True);im.circle(16,16,5,dark);im.line([(16,11),(16,17),(21,19)],light,2)
    elif name=="origin_glass":
        im.poly([(16,1),(29,10),(26,24),(16,31),(6,24),(3,10)],dark);im.poly([(16,4),(26,11),(16,29),(7,11)],mid);im.poly([(16,4),(16,29),(7,11)],light);im.line([(16,4),(26,11),(16,29)],light)
    else:
        im.poly([(16,1),(19,11),(29,6),(22,16),(31,21),(20,22),(16,31),(12,22),(1,21),(10,16),(3,6),(13,11)],dark);im.poly([(16,3),(18,14),(28,10),(21,19),(16,28),(11,19),(4,10),(14,14)],mid);im.circle(16,16,6,light);im.circle(16,16,2,dark)
    im.save(a/"textures/item"/(name+".png"))
    output(a/"models/item"/(name+".json"),{"parent":"minecraft:item/generated","textures":{"layer0":"everterra_next:item/"+name}})
    output(a/"items"/(name+".json"),{"model":{"type":"minecraft:model","model":"everterra_next:item/"+name}})
for name,chaos in [("altar_of_succession",False),("altar_of_the_first_gap",True)]:
    base=(36,26,55) if chaos else (53,40,33);bright="8d4be0" if chaos else "dfa64c";glow="e4c2ff" if chaos else "ffe387"
    im=Canvas();rng=random.Random(24+chaos)
    for y in range(32):
        for x in range(32):
            n=rng.randint(-5,8);im.pix(x,y,tuple(max(0,min(255,c+n)) for c in base)+(255,))
    im.line([(0,0),(31,0),(31,31),(0,31),(0,0)],bright,2);im.line([(3,3),(28,3),(28,28),(3,28),(3,3)],glow);im.line([(16,4),(27,16),(16,27),(4,16),(16,4)],bright,2);im.circle(16,16,7,glow,True);im.circle(16,16,3,bright)
    im.line([(16,4),(12,12),(21,17),(14,27)] if chaos else [(16,7),(16,16),(22,20)],glow,2)
    im.save(a/"textures/block"/(name+".png"))
    def e(start,end):return {"from":start,"to":end,"faces":{face:{"texture":"#all","uv":[0,0,16,16]} for face in ["north","south","east","west","up","down"]}}
    elems=[e([0,0,0],[16,2,16]),e([1,2,1],[15,4,15]),e([3,4,3],[13,12,13]),e([1,12,1],[15,14,15]),e([0,14,0],[16,16,16])]
    for x in (2,12):
        for z in (2,12):elems.append(e([x,4,z],[x+2,12,z+2]))
    output(a/"models/block"/(name+".json"),{"textures":{"all":"everterra_next:block/"+name,"particle":"everterra_next:block/"+name},"elements":elems})
    output(a/"blockstates"/(name+".json"),{"variants":{"":{"model":"everterra_next:block/"+name}}})
    output(a/"items"/(name+".json"),{"model":{"type":"minecraft:model","model":"everterra_next:block/"+name}})
    output(r/"loot_table/blocks"/(name+".json"),{"type":"minecraft:block","pools":[{"rolls":1,"entries":[{"type":"minecraft:item","name":"everterra_next:"+name}]}]})
    output(r/"recipe"/(name+".json"),{"type":"minecraft:crafting_shaped","category":"misc","pattern":["AAA","TCT","AAA"],"key":{"A":"minecraft:polished_blackstone_bricks","T":"minecraft:amethyst_shard" if chaos else "minecraft:copper_ingot","C":"everterra_next:adamant_ingot"},"result":{"id":"everterra_next:"+name,"count":1}})
for temple,seal in [("athena","oath_seal"),("poseidon","tide_seal"),("apollo","dawn_seal")]:
    path=r/"loot_table/chests"/("olympus_"+temple+".json");data=json.loads(path.read_text(encoding="utf-8-sig"))
    if not any(e.get("name")=="everterra_next:"+seal for pool in data["pools"] for e in pool["entries"]):data["pools"].append({"rolls":1,"entries":[{"type":"minecraft:item","name":"everterra_next:"+seal}]})
    output(path,data)
output(r/"recipe/titan_writ.json",{"type":"minecraft:crafting_shaped","category":"misc","pattern":["OTD","APA"," E "],"key":{"O":"everterra_next:oath_seal","T":"everterra_next:tide_seal","D":"everterra_next:dawn_seal","A":"everterra_next:adamant_ingot","P":"minecraft:paper","E":"minecraft:echo_shard"},"result":{"id":"everterra_next:titan_writ","count":1}})
data=json.loads(lang.read_text(encoding="utf-8-sig"));data.update({"item.everterra_next."+n:v for n,v in titles.items()});data.update({"entity.everterra_next.cronus":"Cronus, Titan King","entity.everterra_next.chaos":"Chaos, Primordial Void","block.everterra_next.altar_of_succession":"Altar of Succession","block.everterra_next.altar_of_the_first_gap":"Altar of the First Gap"});output(lang,data)
print("Boss icons, altar models, recipes and temple loot created.")

