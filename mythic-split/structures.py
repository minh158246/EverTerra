"""Independent exploration edition of the G temples, sanctuaries and frontier monuments.
Reuse original voxel design and separate registries; do not touch original C9 or save files."""
from assemble import *
S=home/'structures'
NS='everterra_structures'
P='myth.explore'
A='assets/everterra_next/'
D='data/everterra_next/loot_table/chests/'
def translated(src_text):
    return src_text.replace('package com.everterra.next.mining;',f'package {P};').replace('package com.everterra.next.worldgen;',f'package {P};').replace('import com.everterra.next.mining.OlympianStatues;','').replace('import com.everterra.next.EverTerraNext;','').replace('EverTerraNext.MOD_ID','"everterra_structures"')
def generate(out):
    f=out/'structures-generated'
    f.mkdir()
    # Retain exact baked sectional models and collision geometry, independent registry namespace.
    for name in ['OlympianStatues','OlympianStatueGeometry','ChronosStatueGeometry']:
        put(f/(name+'.java'),translated(read(src/'mining'/(name+'.java'))))
    put(f/'Passage.java',read(home/'shared/Passage.java').replace('package myth.travel;',f'package {P};').replace('everterra_bosses',NS))
    put(f/'PenglaiFoundation.java',translated(read(world/'PenglaiFoundation.java')))
    # Preserve all non-arena Hellenic architectural geometry and original statue/chest placements.
    s=translated(read(world/'OlympusTemples.java')).replace('OlympusRegion.Site','ExploreSites.Site')
    s=cut(s,'public static void register()', 'private static List<Hall>')
    s=re.sub(r'^\s*if\(OlympianMiniBossSites\.courtFootprint[^\n]+\n','\n',s,flags=re.M)
    s=cut(s,'ServerLevel level=world.getLevel();','boolean changed=false;', '''var level=world.getLevel();if(!ExploreSites.here(level))return false;
        var c=world.getCenter();var nearby=ExploreSites.nearby(level,c.getMiddleBlockX(),c.getMiddleBlockZ(),0,5);
        ''')
    s=s.replace('bossArenaInterior(s.kind(),lx,lz)?50:OlympianMiniBossSites.courtFootprint(s.kind(),lx,lz)?32:footprint(s,lx,lz)?5:0','footprint(s,lx,lz)?44:0')
    s=cut(s,'boolean arena=bossArenaInterior','for(int dy=0;dy<=structureHeight;dy++)','int structureHeight=44;\n                ')
    s=re.sub(r'^\s*BlockState ritual=com\.everterra\.next\.boss\.OlympusBosses[^\n]+\n','\n',s,flags=re.M)
    put(f/'OlympusTemples.java',s.replace('PenglaiLoot.assign','ExploreLoot.assign'))
    # Original three Daoist sanctuaries, same hand-authored buildings, paths and chests.
    s=translated(read(world/'PenglaiStructureWorld.java')).replace('import com.everterra.next.mining.PenglaiRelicsWorld;','')
    s=cut(s,'public static void register()', 'private static Rotation rotation', '''public static boolean place(WorldGenRegion world){
        var level=world.getLevel();if(!ExploreSites.here(level))return false;
        var chunk=world.getCenter();boolean changed=false;
        for(var site:ExploreSites.nearby(level,chunk.getMiddleBlockX(),chunk.getMiddleBlockZ(),5,8)){
            int kind=site.kind()-5;var design=Designs.ALL[kind];
            for(int z=chunk.getMinBlockZ();z<=chunk.getMaxBlockZ();z++)for(int x=chunk.getMinBlockX();x<=chunk.getMaxBlockX();x++){
                int lx=x-site.x(),lz=z-site.z();
                if(Math.abs(lx)>design.radiusX+7||Math.abs(lz)>design.radiusZ+7)continue;
                int distance=8;
                for(int dz=-7;dz<=7;dz++)for(int dx=-7;dx<=7;dx++){
                    int dd=(int)Math.ceil(Math.hypot(dx,dz));if(dd>=distance||dd>7)continue;
                    if(design.blocks.containsKey(new P(lx+dx,0,lz+dz))||design.blocks.containsKey(new P(lx+dx,1,lz+dz)))distance=dd;
                }
                changed|=PenglaiFoundation.blend(world,x,z,site.y(),distance,7,false);
                if(distance==0)for(int dy=1;dy<=44;dy++){
                    var pos=new BlockPos(x,site.y()+dy,z);
                    if(!world.getBlockState(pos).isAir())changed|=world.setBlock(pos,Blocks.AIR.defaultBlockState(),2,0);
                }
            }
            for(var entry:design.blocks.entrySet()){
                var p=entry.getKey();int x=site.x()+p.x,z=site.z()+p.z,y=site.y()+p.y;
                if(x<chunk.getMinBlockX()||x>chunk.getMaxBlockX()||z<chunk.getMinBlockZ()||z>chunk.getMaxBlockZ())continue;
                var target=new BlockPos(x,y,z);
                changed|=world.setBlock(target,entry.getValue(),2,0);
                if(entry.getValue().is(Blocks.CHEST))ExploreLoot.assign(world,target,ExploreSites.IDS[site.kind()]);
            }
        }
        return changed;
    }
    ''')
    s=s.replace('PenglaiRelicsWorld.ALTAR.defaultBlockState().setValue(PenglaiRelicsWorld.ISLAND,kind).setValue(PenglaiRelicsWorld.NATURAL,true)','ExploreLoot.altar(kind)')
    put(f/'PenglaiStructureWorld.java',s)
    # The twelve regional monuments were procedural pure functions. Reuse these actual designs.
    original=read(world/'MythicFrontierWorld.java')
    enums=between(read(world/'MythicFrontier.java'),'public enum Realm','public record Sample')
    design=between(original,'private static final Map<String,Block> PALETTE','public static boolean protectedColumn')
    ids=between(original,'public static String structureId','private static boolean enabled').replace('MythicFrontier.Zone','Zone')
    put(f/'FrontierMonuments.java',f'package {P};\n'+'''import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
public final class FrontierMonuments {
'''+enums+'''public record Site(Zone zone,int x,int y,int z,int radius){}
'''+ids+design.replace('MythicFrontier.','')+'''
 public static boolean place(WorldGenRegion world){
  var l=world.getLevel();if(!ExploreSites.here(l))return false;
  var chunk=world.getCenter();boolean changed=false;
  for(var pt:ExploreSites.nearby(l,chunk.getMiddleBlockX(),chunk.getMiddleBlockZ(),8,20)){
   var zone=Zone.values()[pt.kind()-8];int radius=zone==Zone.GOLDEN_FIELDS||zone==Zone.APPLE_VALE?10:7;
   var s=new Site(zone,pt.x(),pt.y(),pt.z(),radius);
   for(int z=chunk.getMinBlockZ();z<=chunk.getMaxBlockZ();z++)for(int x=chunk.getMinBlockX();x<=chunk.getMaxBlockX();x++){
    int lx=x-s.x,lz=z-s.z;if(Math.abs(lx)>s.radius+5||Math.abs(lz)>s.radius+5)continue;
    int dd=6;
    if(design(s,lx,0,lz)!=null)dd=0;
    else for(int dz=-5;dz<=5;dz++)for(int dx=-5;dx<=5;dx++){int d=(int)Math.ceil(Math.hypot(dx,dz));if(d<dd&&design(s,lx+dx,0,lz+dz)!=null)dd=d;}
    if(dd<=5)changed|=PenglaiFoundation.blend(world,x,z,s.y,dd,5,false);
    if(dd==0)for(int dy=1;dy<=13;dy++){var pos=new BlockPos(x,s.y+dy,z);if(!world.getBlockState(pos).isAir())changed|=world.setBlock(pos,Blocks.AIR.defaultBlockState(),2,0);}
    for(int dy=0;dy<=12;dy++){var block=design(s,lx,dy,lz);if(block==null)continue;var pos=new BlockPos(x,s.y+dy,z);
     changed|=world.setBlock(pos,block,2,0);if(block.is(Blocks.CHEST))ExploreLoot.assign(world,pos,structureId(s.zone));}
   }
  }return changed;
 }
}
''')
    # The five smaller Penglai discovery buildings, retaining their seeded island palettes.
    s=translated(read(world/'PenglaiDiscoveryWorld.java'))
    s=cut(s,'public static void register()', 'private static Rotation rotation', """public static boolean place(WorldGenRegion world){
        var l=world.getLevel();if(!ExploreSites.here(l))return false;
        var c=world.getCenter();boolean changed=false;
        for(var site:ExploreSites.nearby(l,c.getMiddleBlockX(),c.getMiddleBlockZ(),20,25)){
            int kind=site.kind()-20;
            int island=Math.floorMod((int)(l.getSeed()^site.kind()),3);
            var d=Designs.ALL[island][kind];boolean wet=kind==4;
            for(int z=c.getMinBlockZ();z<=c.getMaxBlockZ();z++)for(int x=c.getMinBlockX();x<=c.getMaxBlockX();x++){
                int dx=x-site.x(),dz=z-site.z(),r=Math.max(Math.abs(dx),Math.abs(dz));
                if(wet){
                    // A shallow terraced pool keeps the original underwater ruin accessible even on dry vanilla terrain.
                    if(r>8)continue;
                    changed|=PenglaiFoundation.blend(world,x,z,site.y(),0,6,false);
                    for(int dy=0;dy<=5;dy++){
                        var target=new BlockPos(x,site.y()+dy,z);
                        var state=dy==0?Blocks.PRISMARINE.defaultBlockState():r==8?Blocks.STONE_BRICKS.defaultBlockState():
                            dy<=4?Blocks.WATER.defaultBlockState():Blocks.AIR.defaultBlockState();
                        changed|=world.setBlock(target,state,2,0);
                    }
                }else{
                    if(Math.abs(dx)>d.rx+6||Math.abs(dz)>d.rz+6)continue;
                    int distance=7;
                    for(int a=-6;a<=6;a++)for(int b=-6;b<=6;b++){
                        int dd=(int)Math.ceil(Math.hypot(a,b));if(dd>=distance||dd>6)continue;
                        if(d.blocks.containsKey(new P(dx+a,0,dz+b))||d.blocks.containsKey(new P(dx+a,1,dz+b)))distance=dd;
                    }
                    changed|=PenglaiFoundation.blend(world,x,z,site.y(),distance,6,false);
                    if(distance==0)for(int dy=1;dy<=16;dy++){var target=new BlockPos(x,site.y()+dy,z);if(!world.getBlockState(target).isAir())changed|=world.setBlock(target,Blocks.AIR.defaultBlockState(),2,0);}
                }
            }
            for(var entry:d.blocks.entrySet()){
                var p=entry.getKey();int x=site.x()+p.x,z=site.z()+p.z;
                if(x<c.getMinBlockX()||x>c.getMaxBlockX()||z<c.getMinBlockZ()||z>c.getMaxBlockZ())continue;
                var target=new BlockPos(x,site.y()+p.y,z);var st=entry.getValue();
                if(wet&&st.hasProperty(BlockStateProperties.WATERLOGGED))st=st.setValue(BlockStateProperties.WATERLOGGED,true);
                changed|=world.setBlock(target,st,2,0);
                if(st.is(Blocks.CHEST))ExploreLoot.assign(world,target,"penglai_"+IDS[kind]);
            }
        }
        return changed;
    }
    """)
    put(f/'PenglaiDiscoveryWorld.java',s)
    return f

def pack_structures(out):
    f=generate(out)
    classes=out/'structures-runtime'
    compile_java([*S.glob('*.java'),*f.glob('*.java')],classes,[])
    tag=out.name
    meta,files=common('structures',tag,P+'.ExploreSites')
    meta['name']='EverTerra Structures'
    files['fabric.mod.json']=data(meta)
    files['structures.mixins.json']=data(dict(required=True,package=P+".mixin",mixins=['ExploreMixin'],injectors={'defaultRequire':1}))
    # Vanilla normal noise substrate, isolated from any existing Overworld.
    files['data/'+NS+'/dimension/grounds.json']=data(dict(type='minecraft:overworld',generator=dict(type='minecraft:noise',settings='minecraft:overworld',biome_source=dict(type='minecraft:fixed',biome='minecraft:plains'))))
    files.update({p.relative_to(classes).as_posix():p.read_bytes() for p in classes.rglob('*.class')})
    model_prefixes=('blockstates/statue_','items/statue_','models/item/statue_','models/block/olympian/','textures/block/olympian/')
    def fix_items(v):
        if isinstance(v,dict):
            if v.get('type')=='minecraft:item' and v.get('name','').startswith('everterra_next:'):
                name=v['name'].split(':')[1]
                v['name']='minecraft:emerald' if name.endswith('_emblem') or name.endswith('_seal') else 'minecraft:amethyst_shard' if 'cloudjade' in name else 'minecraft:gold_ingot'
            for item in v.values():fix_items(item)
        elif isinstance(v,list):
            for item in v:fix_items(item)
    with zipfile.ZipFile(module('mythology')) as jar:
        for n in jar.namelist():
            if n.startswith(A) and n[len(A):].startswith(model_prefixes):
                payload=jar.read(n)
                if n.endswith('.json'):payload=payload.replace(b'everterra_next:',NS.encode()+b':')
                files[n.replace(A,'assets/'+NS+'/')]=payload
            if n.startswith(D) and n.endswith('.json') and not n.endswith(('olympus_chaos.json','olympus_chronos.json','olympus_cronus.json')):
                doc=json.loads(jar.read(n));fix_items(doc)
                files[n.replace('data/everterra_next/','data/'+NS+'/')]=data(doc)
            if n.startswith('META-INF/') and 'attribution' in n:files[n]=jar.read(n)
    with zipfile.ZipFile(module('core')) as jar:
        for n in jar.namelist():
            if '/lang/' in n and n.endswith('.json'):
                lang=json.loads(jar.read(n));filtered={k.replace('everterra_next',NS):v for k,v in lang.items() if 'statue_' in k}
                if filtered:files[n.replace('everterra_next',NS)]=data(filtered)
    archive(out/('everterra-structures-'+tag+'+mc26.3.jar'),files)
if __name__=='__main__':
    out=home/'build'/sys.argv[1]
    if not out.is_dir():raise ValueError('Build Bosses first with the same tag')
    pack_structures(out)
