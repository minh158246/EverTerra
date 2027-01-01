"""Create standalone Fabric editions from the verified G runtime plus local source.
Never write into the input modules, user instances or saves."""
import collections,hashlib,json,re,sys,zipfile,subprocess,shutil
from pathlib import Path

home=Path(__file__).resolve().parent
root=home.parent
sys.path[:0]=[str(root/'lowspec-chunks-c9'),str(root/'tools/height14400')]
from build import compile_java
import verified_c9
base=root/'build/c9-verified-p25-g'
modules=base/'modules'
abyss=root/'root-abyss'
prefix='com/everterra/next/'
src=root/'src/main/java'/prefix
client=root/'src/client/java'/prefix
world=src/'worldgen'
def module(name):
    jar,=(modules.glob('everterra-'+name+'-*.jar'))
    return jar
def read(p):return p.read_text(encoding='utf-8-sig')
def put(p,s):
    p.parent.mkdir(parents=True,exist_ok=True)
    p.write_text(s,encoding='utf8')
def cut(text,start,end,new=''):
    a=text.index(start);b=text.index(end,a)
    return text[:a]+new+text[b:]
def between(text,a,b):return text[text.index(a):text.index(b,text.index(a))]
def data(d):return json.dumps(d,ensure_ascii=False,indent=1).encode()
def digest(p):return hashlib.sha256(p.read_bytes()).hexdigest()
def archive(path,files):
    with zipfile.ZipFile(path.with_suffix('.tmp'),'x',compression=zipfile.ZIP_DEFLATED) as out:
        for name,payload in sorted(files.items()):
            out.writestr(zipfile.ZipInfo(name,(2026,1,1,0,0,0)),payload,zipfile.ZIP_DEFLATED)
    path.with_suffix('.tmp').rename(path)
    print(path.name,path.stat().st_size,digest(path),flush=True)
def common(id,tag,main):
    ident='everterra_'+id
    meta=dict(schemaVersion=1,id=ident,version='0.1.0-'+tag,name='EverTerra '+id.title(),
        environment='*',license='All-Rights-Reserved',entrypoints={'main':[main]},
        depends={'fabricloader':'>=0.20.1','minecraft':'26.3','java':'>=25','fabric-api':'*'},
        breaks={n:'*' for n in ('everterra_next','everterra_c9','everterra_mythology','everterra_abyss')},
        mixins=[id+'.mixins.json'])
    # Use a vanilla flat generator as a substrate. The exclusive level key is the only generation switch.
    settings=dict(biome='minecraft:the_void',features=False,lakes=False,structure_overrides=[],
        layers=[dict(block='minecraft:'+b,height=h) for b,h in [('bedrock',1),('stone',123),('dirt',3),('grass_block',1)]])
    return meta,{'data/'+ident+'/dimension/grounds.json':data(dict(type='minecraft:overworld',
        generator=dict(type='minecraft:flat',settings=settings)))}
def prepare(tag):
    if not re.fullmatch('[a-z]+[0-9]+',tag):raise ValueError('Use a unique, simple release tag')
    verified_c9.verify(base)
    out=home/'build'/tag
    out.mkdir(parents=True,exist_ok=False)
    return out

def arena_sources(folder):
    # Keep the original combat, cooldown, victory and reward paths; replace only site lookup.
    for name in ['ChronosRite','FourfoldRite','OlympusBosses','MiniBossEncounters']:
        s=read(src/'boss'/(name+'.java')).replace('OlympusRegion','Battlefields')
        s=s.replace('import com.everterra.next.worldgen.PlanetTerrainDensity;','')
        s=s.replace('PlanetTerrainDensity.usesOlympus(l.getChunkSource().getGenerator())','Battlefields.here(l)')
        s=re.sub(r'Battlefields\.model\(l\)\.nearbySites\([^;\n]+?,(?:64|128)\)','Battlefields.TEMPLES',s)
        s=s.replace('!ModuleRuntime.world()||','!com.everterra.next.worldgen.Battlefields.here(l)||')
        s=s.replace('if(!ModuleRuntime.world())return;','if(!Battlefields.here(l))return;')
        if name=='OlympusBosses':
            s=cut(s,'if(!com.everterra.next.ModuleRuntime.world())','if(!Battlefields.here(l))')
            s=cut(s,'if(com.everterra.next.ModuleRuntime.world())return ChronosRite.focus','}return InteractionResult.SUCCESS;', 'return ChronosRite.focus(l,p,pos);\n            ')
            s=cut(s,'if(chaos||com.everterra.next.ModuleRuntime.world())','    static int clock', '''if(level instanceof ServerLevel l&&player instanceof ServerPlayer p)
                return chaos?FourfoldRite.focus(l,p,pos):ChronosRite.focus(l,p,pos);
            return InteractionResult.SUCCESS;
        }
    }
''')
        put(folder/(name+'.java'),s)
    s=read(world/'OlympianMiniBossSites.java').replace('OlympusRegion.Site','Battlefields.Site')
    s=cut(s,'private static final class HadesModel','private static boolean hadesFootprint','''public static Site at(ServerLevel level,BlockPos at){
        if(Battlefields.here(level))for(var s:Battlefields.COURTS)if(s.contains(at,8)&&s.generated(level))return s;
        return null;
    }
    ''')
    s=cut(s,'var level=world.getLevel();if(!validFrontier','if(Math.abs(mx-center', '''var c=world.getCenter();int mx=c.getMiddleBlockX(),mz=c.getMiddleBlockZ();
        var center=Battlefields.COURTS.get(2).floor();
        ''')
    s=cut(s,'int distance=footprint?','if(!footprint)continue;')
    put(folder/'OlympianMiniBossSites.java',s)
    s=read(world/'OlympusTemples.java').replace('OlympusRegion.Site','Battlefields.Site')
    s=cut(s,'public static void register()', 'private static List<Hall>')
    s=cut(s,'private static BlockState athena(', 'public static boolean place(','''private static BlockState layout(Battlefields.Site s,List<Hall> halls,int x,int y,int z){
        return s.kind()==5?chaos(x,y,z):cronus(x,y,z);
    }
    ''')
    s=cut(s,'ServerLevel level=world.getLevel();','boolean changed=false;', 'var c=world.getCenter();var nearby=Battlefields.TEMPLES;\n        ')
    s=cut(s,'int distance=Math.max','boolean arena=bossArenaInterior')
    put(folder/'OlympusTemples.java',s)
    s=read(abyss/'java/com/everterra/next/c9/NiflheimChamber.java')
    s=cut(s,'public static BlockPos center','public static final int[][] ROOTS',
        'public static final BlockPos ORIGIN=new BlockPos(1032,0,520);\n    '+
        between(read(root/'src/c9/java/com/everterra/next/c9/C9Land.java'),'static long hash(', '\n    }')+'\n    }\n    ')
    s=s.replace('C9World w, ChunkAccess c','net.minecraft.server.level.WorldGenRegion region').replace('var o=center(w);','var o=ORIGIN;var c=region.getCenter();')
    s=s.replace('c.getPos().','c.').replace('new C9Terrain.Writer(c,x0,z0)','new RootStone(region,o)').replace('C9Terrain.hash(w.seed','hash(region.getSeed()').replace('C9.','RootStone.')
    put(folder/'NiflheimChamber.java',s)
    s=read(abyss/'java/abyss/RootAbyss.java')
    s=cut(s,'ServerLevel l=p.level();var w=', 'if(!l.hasChunkAt(o)', '''ServerLevel l=p.level();var o=NiflheimChamber.ORIGIN;var entry=o.offset(0,1,22);
        if(op.equals("locate")){say(p,"Niflheim Root Abyss • "+entry.toShortString());return 1;}
        if(op.equals("enter"))return myth.travel.Passage.visit(p,entry);
        if(op.equals("leave"))return myth.travel.Passage.visit(p,null);
        if(l.dimension()!=myth.travel.Passage.LAND||!inside(p.position(),Vec3.atBottomCenterOf(o.above())))
            return say(p,"Enter the Abyss first.");
        ''')
    put(folder/'RootAbyss.java',s.replace('w.state.get(WON,0)!=0','com.everterra.next.boss.AbyssState.won(l)'))
    s=read(abyss/'java/abyss/Nidhogg.java')
    put(folder/'Nidhogg.java',cut(s,'var w=C9World.of(l);','for(var v:ROOTS)for(int x=-2;', 'if(com.everterra.next.boss.AbyssState.win(l)){\n            '))

def equipment(folder):
    # Keep the actual order of G's equipment registration (including skill bindings).
    s=read(src/'EverTerraNext.java')
    init=between(s,'com.everterra.next.mining.OlympianStatues.register();','\n        }')+'\n'+between(s,'com.everterra.next.mining.NephriteOreWorld.register();','            MiningWorld.register();')
    init='\n'.join(x for x in init.splitlines() if 'PenglaiStructureWorld' not in x)
    put(folder/'EverTerraNext.java','''package com.everterra.next;
public final class EverTerraNext implements net.fabricmc.api.ModInitializer {
    public static final String MOD_ID="everterra_next";
    public static final org.slf4j.Logger LOGGER=org.slf4j.LoggerFactory.getLogger("everterra_bosses");
    public void onInitialize(){
        com.everterra.next.worldgen.WorldSounds.register();
        com.everterra.next.mining.LegendarySounds.register();
        StandaloneMythology.register();
        '''+init+'''
        com.everterra.next.c9.RootStone.register();
        com.everterra.next.worldgen.Battlefields.register();
        EverTerraCreativeTabs.register();
    }
}''')
    put(folder/'ModuleRuntime.java','''package com.everterra.next;
public final class ModuleRuntime {
    public static boolean modular(){return true;}
    public static boolean world(){return false;}
    public static boolean mythology(){return true;}
    public static boolean ocean(){return false;}
}''')
    init=between(read(client/'client/EverTerraNextClient.java'),'OlympusBossRenderer.register();','\n        }')
    put(folder/'BossClient.java','''package com.everterra.next.client;
public final class BossClient implements net.fabricmc.api.ClientModInitializer {
    public void onInitializeClient(){
        '''+init+'''
    }
}''')
    s=read(world/'WorldSounds.java').split('    private static void ambient(')[0]+'}\n'
    sounds=json.loads(zipfile.ZipFile(module('mythology')).read('assets/everterra_next/sounds.json'))
    available=','.join('"'+k[6:]+'"' for k in sounds if k.startswith('world.'))
    s=s.replace('String name=NAMES[i];','String name=NAMES[i];if(!java.util.Set.of('+available+').contains(name))continue;')
    put(folder/'WorldSounds.java',s.replace('if(com.everterra.next.ModuleRuntime.world())ServerTickEvents.END_LEVEL_TICK.register(WorldSounds::ambient);',''))
    s=read(world/'KunlunNephriteFilter.java')
    put(folder/'KunlunNephriteFilter.java',re.sub('return context.getLevel\\(\\).*?;', 'return true;',s))
    s=read(src/'mining/PenglaiRelicsWorld.java')
    s=re.sub('import com.everterra.next.worldgen.Penglai.*?;','',s)
    s=cut(s,'var found=PenglaiStructureWorld.', 'boolean wet=')
    s=cut(s,'if(found==null&&!wet)', 'WARD.put(sp,', 'if(!wet)return InteractionResult.FAIL;\n            ')
    put(folder/'PenglaiRelicsWorld.java',cut(s,'Vec3 bearing=found', 'PenglaiSpiritPayload.send(server,sp,PenglaiSpiritPayload.PEARL','Vec3 bearing=Vec3.ZERO;\n            '))

def pack_bosses(out):
    tag=out.name
    folder=out/'generated'
    arena_sources(folder);equipment(folder)
    dragon=next((abyss/'build/alpha3').glob('everterra-root-abyss-*.jar'))
    if digest(dragon)!='363b0148b8699a4b9193c6f4697494958c0849c8b16bee2387a6e05ef1b2f7cd':raise ValueError('Wrong dragon')
    core=module('core')
    myth=module('mythology')
    sources=[*(home/'shared').glob('*.java'),*(home/'boss').glob('*.java'),*folder.glob('*.java')]
    classes=out/'runtime'
    compile_java(sources,classes,[core,myth,dragon])
    meta,files=common('bosses',tag,'com.everterra.next.EverTerraNext')
    meta['entrypoints']['main'].append('abyss.RootAbyss')
    meta['entrypoints']['client']=['com.everterra.next.client.BossClient','abyss.AbyssClient']
    meta['mixins'].append('everterra_mythology.mixins.json')
    files['fabric.mod.json']=data(meta)
    files['bosses.mixins.json']=data(dict(required=True,package='myth.duel.mixin',mixins=['GroundsMixin'],injectors={'defaultRequire':1}))
    with zipfile.ZipFile(myth) as jar:
        for n in jar.namelist():
            if n=='fabric.mod.json' or (n.startswith('META-INF/') and 'attribution' not in n) or n.endswith('/'):continue
            # Preserve the original loot tables for the optional standalone Structures edition.
            files[n]=jar.read(n)
    with zipfile.ZipFile(module('c9')) as jar:
        for n in jar.namelist():
            if 'nether_root_bark' in n or 'living_sapwood' in n:files[n]=jar.read(n)
    with zipfile.ZipFile(dragon) as jar:
        for n in jar.namelist():
            if n.startswith(('assets/','data/','abyss/')) and not n.startswith('abyss/mixin/'):files[n]=jar.read(n)
    files.update({p.relative_to(classes).as_posix():p.read_bytes() for p in classes.rglob('*.class')})
    # Only the transitive G runtime used by the equipment / boss entrypoints. No simulation engine.
    with zipfile.ZipFile(core) as jar:
        for n in jar.namelist():
            if '/lang/' in n:files[n]=jar.read(n)
        mixins=json.loads(jar.read('everterra_next.mixins.json'))
        for key in ('mixins','client'):
            mixins[key]=[v for v in mixins[key] if v.startswith('Lightning')]
            for v in mixins[key]:
                n=prefix+'mixin/'+v+'.class';files[n]=jar.read(n)
        files['storm.mixins.json']=data(mixins)
        meta['mixins'].append('storm.mixins.json')
        files['fabric.mod.json']=data(meta)
        queue=collections.deque([n for n in files if n.endswith('.class')])
        for name in ['worldgen/PenglaiLoot']:
            n=prefix+name+'.class';files[n]=jar.read(n);queue.append(n)
        while queue:
            n=queue.popleft()
            for ref in re.findall(rb'com/everterra/next/[\w$/]+',files[n]):
                dep=ref.decode()+'.class'
                if dep in files or dep not in jar.NameToInfo:continue
                files[dep]=jar.read(dep);queue.append(dep)
        # Compiled inner classes referenced by reflection must also be kept.
        for n in jar.namelist():
            if '$' in n and n.split('$')[0]+'.class' in files and n not in files:
                if files[n.split('$')[0]+'.class']==jar.read(n.split('$')[0]+'.class'):files[n]=jar.read(n)
    print('class families',collections.Counter(n.split('/')[3] for n in files if n.startswith(prefix)))
    bad=[n for n in files if any(x in n for x in ('PlanetTerrainDensity','C9Terrain','SimulationScheduler','MythicFrontierWorld'))]
    if bad:raise ValueError(bad[:7])
    archive(out/('everterra-bosses-'+tag+'+mc26.3.jar'),files)
if __name__=='__main__':pack_bosses(prepare(sys.argv[1]))
