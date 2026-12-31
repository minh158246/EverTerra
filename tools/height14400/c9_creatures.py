"""Original C9 entity atlases and native VillagerType clothing. Built with the addon."""
import json
import struct
import zlib
from random import Random
from c9_materials import CARVINGS

# type, Vietnamese name, ordinary drop, hide, dark plates, inlay, eyes
SPECIES=[
 ('cinder_newt','Kỳ giông than hồng','magma_cream','893527','3c2634','f17427','ffef86'),
 ('ferry_warden','Kẻ gác đò','bone','323944','162536','d8ccb6','81fff0'),
 ('thorn_hound','Chó săn gai','leather','865432','453125','74994b','ffde79'),
 ('rift_mite','Bọ khe nứt','amethyst_shard','362346','795794','c98ef4','a4fffc'),
 ('rime_ram','Cừu sừng băng','white_wool','d3e8ea','405264','72bbd7','245994'),
 ('tide_skate','Cá đuối triều','prismarine_shard','368c94','19395a','63e0b9','ffed8f'),
 ('sun_hoplite','Vệ binh mặt trời','copper_ingot','ebdbbe','594136','d79734','fff680'),
 ('tusk_boar','Lợn rừng nanh đá','porkchop','803f2a','392b2c','eed5ad','ffad49'),
 ('briar_mantis','Bọ ngựa hoa gai','string','708640','35483a','f891a5','ffedaf'),
 ('star_jackal','Chó rừng tinh tú','glowstone_dust','353765','151e3a','bd9b51','a3faff')]

def png(rows):
    def chunk(tag,data):
        return struct.pack('>I',len(data))+tag+data+struct.pack('>I',zlib.crc32(tag+data))
    raster=b''.join(b'\0'+b''.join(row) for row in rows)
    return (bytes.fromhex('89504e470d0a1a0a')+
            chunk(b'IHDR',struct.pack('>IIBBBBB',len(rows[0]),len(rows),8,6,0,0,0))+
            chunk(b'IDAT',zlib.compress(raster,9))+chunk(b'IEND',b''))

def art(i):
    rng=Random(1442200+i)
    colors=[bytes.fromhex(x) for x in SPECIES[i][3:]]
    def texel(index,shade=0):
        return bytes(max(0,min(255,c+shade)) for c in colors[index])+b'\xff'
    def skin(x,y):
        mat=y//32
        if mat==3:return texel(3)
        shade=rng.choice([-8,-4,0,0,3,7])
        # Broken stripes, scale highlights, stone flecks and astral spots.
        if mat==0:
            if i in (0,3,5) and (x+y//2)%7<2:shade-=21
            if i in (2,7,9) and (x//3+y//2)%4==0:shade+=16
            if i in (1,6) and y%5==0:shade-=26
            if i in (4,8) and (x-y)%6==0:shade-=18
            if i==9 and rng.randrange(37)==0:return texel(3)
        if mat==1 and y%6 in (0,1):shade+=18 if y%6 else -19
        return texel(mat,shade)
    hide=png([[skin(x,y) for x in range(64)] for y in range(128)])
    # Native 64x64 VillagerModel UV: type layer, not a replacement model.
    # Each realm has its own fabric, shadows, seam/metal trim and stitch colors.
    wardrobe=[
        ('6b3028','302128','d98842','f3cb7d'), # ash-cloth smith
        ('364650','202a39','77b8b1','d5ded2'), # underworld ferryman
        ('4f6940','384437','aa7c49','e3cf9c'), # Midgard farmer
        ('57416f','2b253c','ac8bc6','d7bfdc'), # Taixu mapmaker
        ('b8cbd3','56687f','547da5','edf5f4'), # Kunlun winter artisan
        ('277b83','224b62','9ad4bd','e5dfbf'), # Penglai fisher
        ('d9d0b8','6a4e35','c79b45','f8ebc9'), # Olympus linen / gold
        ('8d513a','46372d','b59663','e0cba2'), # Shanhai leather/hide
        ('6c8757','3c5a3c','d49aaf','f3d4db'), # spirit forest dyer
        ('504b7e','242d53','bba46b','b9e7e5'), # Crown astronomer
    ]
    colors=[bytes.fromhex(x) for x in wardrobe[i]]
    robe=[[bytes(4)]*64 for _ in range(64)]
    def pixel(x,y,idx,shade=0):
        robe[y][x]=texel(idx,shade)
    def panel(x,y,w,h,base,style=0):
        for v in range(h):
            for u in range(w):
                edge=u in (0,w-1) or v in (0,h-1)
                fold=(u+style*2)%5
                shade=(-14 if fold==0 else 7 if fold==1 else 0)+(3 if v%4==0 else 0)
                color=1 if edge else base
                if v in (h-3,h-2): color=2 if v==h-2 else 1
                if v==h-3 and u%3==1:color=3
                pixel(x+u,y+v,color,shade)
    # All six faces of the true underlying tunic, outer coat and boots.
    for ox,oy,w,h,d,base in [(16,20,8,12,6,0),(0,38,8,20,6,0),(0,22,4,12,4,1)]:
        panel(ox+d,oy,w,d,base,i%3);panel(ox+d+w,oy,w,d,base,i%3)
        x=ox
        for face,width in enumerate((d,w,d,w)):
            panel(x,oy+d,width,h,base,(i+face)%3);x+=width
    # Native jacket front: two closure lines and a broad belt, each motif clipped to the face.
    for v in range(2,18):
        for u in (2,5):
            if i%3==1 and v<8:u=3 if v<5 else u
            pixel(6+u,44+v,2 if (v+u)%4==0 else 1)
    for u in range(8):pixel(6+u,54,2 if u in (3,4) else 1)
    # The 4x8x4 upper sleeves share a complete UV cube. No bare forearms.
    panel(48,22,4,4,0);panel(52,22,4,4,0)
    for x in (44,48,52,56):panel(x,26,4,8,0,i%3)
    # Folded 8x4x4 arm cube: sides are cuffs, center two pixels of the 8px
    # faces are native hands. The old 2px strips left most sleeves flesh-colored.
    for x in (40,52):panel(x,42,4,4,0)
    for x,y,w,h in ((44,38,8,4),(52,38,8,4),(44,42,8,4),(56,42,8,4)):
        for v in range(h):
            for u in (0,1,2,5,6,7):
                pixel(x+u,y+v,2 if u in (2,5) else (1 if v==3 else 0),(-12 if v==0 else 3))
    # Short, distinct headband on the hat cube; face and eyes remain vanilla.
    panel(32,14,32,2,1)
    for x in range(32,64,5):pixel(x,14,2)
    for v,line in enumerate(CARVINGS[i]):
        for u,c in enumerate(line):
            if c=='#' and v<8 and u<8:
                pixel(6+u,55+v,2 if v%3 else 3)
                pixel(20+u,55+v,2 if v%3 else 3)
    return hide,png(robe)

def emit(jar):
    lang={'en_us':{},'vi_vn':{}}
    assets='assets/everterra_c9/textures/entity/'
    for i,(name,vi,drop,*_) in enumerate(SPECIES):
        hide,coat=art(i)
        jar.writestr(assets+name+'.png',hide)
        for npc in ('villager','zombie_villager'):
            jar.writestr(assets+f'{npc}/type/realm_{i}.png',coat)
        key='entity.everterra_c9.'+name
        lang['en_us'][key]=name.replace('_',' ').title()
        lang['vi_vn'][key]=vi
        loot={'type':'minecraft:entity','pools':[{'rolls':1,'entries':[
            {'type':'minecraft:item','name':'minecraft:'+drop}],
            'conditions':[{'condition':'minecraft:killed_by_player'},
                          {'condition':'minecraft:random_chance','chance':0.65}]}]}
        jar.writestr('data/everterra_c9/loot_table/entities/'+name+'.json',json.dumps(loot))
    for locale,labels in lang.items():
        jar.writestr('assets/everterra_c9_life/lang/'+locale+'.json',json.dumps(labels,ensure_ascii=False).encode())
