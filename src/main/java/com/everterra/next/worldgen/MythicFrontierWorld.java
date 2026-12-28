package com.everterra.next.worldgen;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.Commands;import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.effect.*;import net.minecraft.world.level.block.*;import net.minecraft.world.level.block.state.BlockState;
import java.util.*;import java.util.concurrent.ConcurrentHashMap;

/** Small original seed-owned monuments, distinct architectural silhouettes, natural supports and seeded one-time loot.
 * A regional site is selected from the immutable height model, never from neighboring generated chunks. */
public final class MythicFrontierWorld{
 public record Site(MythicFrontier.Zone zone,int x,int y,int z,int radius){}
 private record Key(int x,int z){}
 private static final class Model{
  final MythicFrontier f;final KunlunRegion k;final PenglaiRegion p;
  final Map<Key,List<Site>> cells=new ConcurrentHashMap<>();
  Model(long seed){f=new MythicFrontier(seed);k=new KunlunRegion(seed);p=new PenglaiRegion(seed);}
 }
 private static final Map<ServerLevel,Model> MODELS=new WeakHashMap<>();
 private static Model model(ServerLevel l){synchronized(MODELS){return MODELS.computeIfAbsent(l,q->new Model(q.getSeed()));}}
 public static String structureId(MythicFrontier.Zone z){return switch(z){
  case GOLDEN_FIELDS->"elysium_hero_temple";case ZEPHYR_HILLS->"elysium_wind_colonnade";case REMEMBRANCE_VALE->"elysium_memorial";
  case BRONZE_RIM->"tartarus_bronze_gate";case ABYSS->"tartarus_titan_vault";case ASHEN_SPURS->"tartarus_ash_obelisk";
  case MIST_SHORE->"avalon_stone_circle";case APPLE_VALE->"avalon_chapel";case GLASS_TOR->"avalon_tor_keep";case URD_MEADOW->"yggdrasil_urd_shrine";case MIMIR_HOLLOW->"yggdrasil_mimir_well";case HVERGELMIR_RIDGE->"yggdrasil_hvergelmir_hall";};}
 private static boolean enabled(ServerLevel l){var g=l.getChunkSource().getGenerator();return PlanetTerrainDensity.usesMythic(g)&&g.getBiomeSource().possibleBiomes().stream().anyMatch(MythicFrontierSearch::isFrontier);}
 public static List<Site> sites(ServerLevel l,int cx,int cz){
  var m=model(l);return m.cells.computeIfAbsent(new Key(cx,cz),q->select(l,m,q.x,q.z));
 }
 public static final int LANDMARK_MIN_SPACING=512;
 @FunctionalInterface interface HeightProbe { double sample(String key,int x,int z); }
 private record ScoredSite(Site site,double score){}
 private static List<Site> select(ServerLevel l,Model m,int cx,int cz){
  var state=l.getChunkSource().randomState();
  return selectSites(m.f,m.k,m.p,cx,cz,(key,x,z)->state.sampleBlockValueUncached(key.equals("base")?PlanetTerrainDensity.HEIGHT:PlanetTerrainDensity.MYTHIC_HEIGHT,x,0,z));
 }
 // The entire cell is selected once, not from chunk load order. Keep one candidate group per biome.
 static List<Site> selectSites(MythicFrontier frontier,KunlunRegion kunlun,PenglaiRegion penglai,int cx,int cz,HeightProbe probe){
  var candidates=new EnumMap<MythicFrontier.Zone,List<ScoredSite>>(MythicFrontier.Zone.class);
  for(int[] a:frontier.candidates(cx,cz)){
   int x=a[0],z=a[1];var s=frontier.sample(x,z);if(s.weight()<.9||s.zone()==null||s.pool()>.01)continue;var zone=s.zone();
   double base=probe.sample("base",x,z)-63;
   double kw=base>12?kunlun.sample(x,z).weight():0,pw=base<-8?penglai.sample(x,z).weight():0;
   if(s.blend(base,kw,pw)<.9)continue;
   double h=probe.sample("mythic",x,z);if(h<68||s.biome(h,base,kw,pw)!=zone)continue;
   int radius=zone==MythicFrontier.Zone.GOLDEN_FIELDS||zone==MythicFrontier.Zone.APPLE_VALE?10:7;
   double lo=h,hi=h;boolean ok=true;
   for(int dx:new int[]{-radius,0,radius})for(int dz:new int[]{-radius,0,radius}){
    var q=frontier.sample(x+dx,z+dz);if(q.zone()!=zone||q.weight()<.85||q.pool()>.01){ok=false;continue;}
    double aBase=probe.sample("base",x+dx,z+dz)-63;
    double w=q.blend(aBase,aBase>12?kunlun.sample(x+dx,z+dz).weight():0,aBase<-8?penglai.sample(x+dx,z+dz).weight():0);
    if(w<.85){ok=false;continue;}
    double y=probe.sample("mythic",x+dx,z+dz);lo=Math.min(lo,y);hi=Math.max(hi,y);
   }
   if(!ok||lo<67||hi-lo>7)continue;
   double score=(hi-lo)*2+Math.abs(h-s.target())*.3+(1-s.weight())*10+Math.floorMod(31L*x+z,100)*.013;
   candidates.computeIfAbsent(zone,k->new ArrayList<>()).add(new ScoredSite(new Site(zone,x,(int)Math.round(h),z,radius),score));
  }
  for(var list:candidates.values())list.sort(Comparator.comparingDouble(ScoredSite::score).thenComparingInt(v->v.site.x).thenComparingInt(v->v.site.z));
  // Try every ordering of the three local zones; maximize represented zones, then
  // minimize terrain disturbance. Never force a monument into an exclusion radius.
  var order=new ArrayList<>(candidates.keySet());
  var best=new ArrayList<ScoredSite>();double[] bestScore={Double.POSITIVE_INFINITY};
  chooseOrder(order,0,candidates,best,bestScore);
  return best.stream().map(ScoredSite::site).sorted(Comparator.comparingInt(v->v.zone.ordinal())).toList();
 }
 private static void chooseOrder(List<MythicFrontier.Zone> order,int i,Map<MythicFrontier.Zone,List<ScoredSite>> candidates,List<ScoredSite> best,double[] bestScore){
  if(i<order.size()){
   for(int j=i;j<order.size();j++){Collections.swap(order,i,j);chooseOrder(order,i+1,candidates,best,bestScore);Collections.swap(order,i,j);}
   return;
  }
  var selected=new ArrayList<ScoredSite>();double score=0;
  for(var zone:order)for(var c:candidates.get(zone)){
   boolean far=true;
   for(var p:selected)if(Math.hypot((double)c.site.x-p.site.x,(double)c.site.z-p.site.z)<LANDMARK_MIN_SPACING){far=false;break;}
   if(far){selected.add(c);score+=c.score;break;}
  }
  if(selected.size()>best.size()||selected.size()==best.size()&&score<bestScore[0]){
   best.clear();best.addAll(selected);bestScore[0]=score;
  }
 }
 public static Site nearest(ServerLevel level,BlockPos origin,MythicFrontier.Zone zone){
  if(!enabled(level))return null;int span=MythicFrontier.SPAN;
  int cx=Math.floorDiv(origin.getX(),span),cz=Math.floorDiv(origin.getZ(),span);var m=model(level);Site best=null;long dist=Long.MAX_VALUE;
  for(int r=0;r<=8;r++){
   for(int z=cz-r;z<=cz+r;z++)for(int x=cx-r;x<=cx+r;x++){
    if(Math.max(Math.abs(x-cx),Math.abs(z-cz))!=r||m.f.realm(x,z)!=zone.realm)continue;
    for(var s:sites(level,x,z))if(s.zone==zone){long dx=(long)s.x-origin.getX(),dz=(long)s.z-origin.getZ(),d=dx*dx+dz*dz;if(d<dist&&level.getWorldBorder().isWithinBounds(new BlockPos(s.x,s.y,s.z))){best=s;dist=d;}}
   }
   if(best!=null&&r>=2&&dist<(long)(r-1)*span*(r-1)*span)break;
  }return best;
 }
 private static final Map<String,Block> PALETTE=new ConcurrentHashMap<>(); private static Block b(String id){return PALETTE.computeIfAbsent(id,k->BuiltInRegistries.BLOCK.getValue(Identifier.parse("minecraft:"+k)));}
 private static BlockState design(Site s,int x,int y,int z){
  int ax=Math.abs(x),az=Math.abs(z);double d=Math.hypot(x,z);var zone=s.zone;
  Block stone=b("smooth_quartz"),trim=b("chiseled_quartz_block"),post=b("quartz_pillar"),roof=b("smooth_quartz"),floor=b("polished_diorite");
  if(zone.realm==MythicFrontier.Realm.TARTARUS){stone=b("polished_blackstone_bricks");trim=b("chiseled_polished_blackstone");post=b("polished_basalt");roof=b("waxed_weathered_cut_copper");floor=b("polished_blackstone");}
  if(zone.realm==MythicFrontier.Realm.YGGDRASIL){stone=b("stone_bricks");trim=b("chiseled_stone_bricks");post=b("spruce_log");roof=b("dark_oak_planks");floor=b("mossy_stone_bricks");}
  if(zone.realm==MythicFrontier.Realm.AVALON){stone=b("stone_bricks");trim=b("mossy_stone_bricks");post=b("chiseled_stone_bricks");roof=b("dark_prismarine");floor=b("mossy_cobblestone");}
  Block block=null;
  switch(zone){
   case GOLDEN_FIELDS -> { // peripteral temple, gabled stepped roof
    if(y==0&&ax<=8&&az<=6)block=floor;
    if(y==1&&ax<=7&&az<=5)block=stone;
    if(y>=2&&y<=6&&ax<=7&&az<=5&&((ax==7&&Math.floorMod(z+5,5)==0)||(az==5&&Math.floorMod(x+7,3)==0)))block=y==2||y==6?trim:post;
    if(y==7&&ax<=8&&az<=6)block=stone;
    if(y>=8&&y<=11&&ax<=8&&az<=7-(y-8)*2)block=roof;
    if(y==2&&x==0&&z==0)block=Blocks.CHEST;
   }
   case ZEPHYR_HILLS -> { // open colonnade; no solid platform beyond the passage
    if(y==0&&ax<=5&&az<=3)block=floor;
    if(ax==5&&az<=3&&Math.floorMod(z+3,3)==0&&y>=1&&y<=5)block=y==1||y==5?trim:post;
    if(y==6&&ax==5&&az<=4)block=stone;
    if(y==1&&x==0&&z==2)block=Blocks.CHEST;
    if(y==1&&x==0&&z==-2)block=trim;
   }
   case REMEMBRANCE_VALE -> { // circular hero memorial and sparse columns
    if(y==0&&d<5.4)block=floor;
    if(y==1&&d<2.5)block=trim;
    if(y>=2&&y<=5&&ax==0&&az==0)block=post;
    if(y==6&&d<1.5)block=stone;
    if(y>=1&&y<=3&&((ax==4&&az<=1)||(az==4&&ax==0)))block=stone;
    if(y==1&&x==1&&z==2)block=Blocks.CHEST;
   }
   case BRONZE_RIM -> { // oxidised bronze analogue: two gate piers and lintel
    if(y==0&&ax<=6&&az<=3)block=floor;
    if(y>=1&&y<=8&&ax>=3&&ax<=5&&az<=2)block=y==1||y==8?trim:stone;
    if(y>=7&&y<=9&&ax<=5&&az<=1)block=roof;
    if(y==10&&ax<=3&&az==0)block=roof;
    if(y==1&&x==0&&z==2)block=Blocks.CHEST;
   }
   case ABYSS -> { // open titan vault, barred walls, accessible doorway
    if(y==0&&ax<=5&&az<=4)block=floor;
    if(y>=1&&y<=4&&(ax==5&&az<=4||az==4&&ax<=5)&&!(z==-4&&ax<=1))
      block=(y==1||y==4||ax==5&&az==4)?stone:Blocks.IRON_BARS;
    if(y==5&&ax<=5&&az<=4)block=stone;
    if(y==6&&ax<=4&&az<=3)block=trim;
    if(y==1&&x==0&&z==2)block=Blocks.CHEST;
   }
   case ASHEN_SPURS -> {
    if(y==0&&d<4.6)block=floor;
    if(y>=1&&y<=2&&ax<=2&&az<=2)block=stone;
    if(y>=3&&y<=10&&ax<=1&&az<=1)block=post;
    if(y==11&&ax<=1&&az<=1)block=roof;
    if(y==12&&x==0&&z==0)block=Blocks.CRYING_OBSIDIAN;
    if(y==1&&x==0&&z==-3)block=Blocks.CHEST;
   }
   case MIST_SHORE -> { // weathered megalith ring, only sparse foundation footprints
    if(y==0&&(Math.abs(d-4)<1||d<2))block=floor;
    if(y>=1&&y<=3&&((ax==4&&az==0)||(az==4&&ax==0)||(ax==3&&az==3)))block=(Math.floorMod(x+z,3)==0?trim:stone);
    if(y==1&&x==0&&z==0)block=Blocks.CHEST;
   }
   case APPLE_VALE -> { // narrow chapel, pointed stepped roof, broken window openings
    if(y==0&&ax<=5&&az<=8)block=floor;
    if(y>=1&&y<=5&&(ax==5&&az<=8||az==8&&ax<=5)&&!(z==-8&&ax<=1&&y<4)&&!(ax==5&&az%4==0&&y>=2&&y<=4))block=Math.floorMod(x+z+y,5)==0?trim:stone;
    if(y>=6&&y<=10&&az<=9&&ax<=6-(y-6))block=roof;
    if(y==11&&az<=2&&ax<=1)block=stone;
    if(y==1&&x==0&&z==5)block=Blocks.CHEST;
   }
   case GLASS_TOR -> {
    if(y==0&&ax<=5&&az<=5)block=floor;
    if(y>=1&&y<=10&&(ax==4&&az<=4||az==4&&ax<=4)&&!(z==-4&&ax<=1&&y<4)&&!(y==7&&ax==0&&az==4))block=Math.floorMod(x+z+y,6)==0?trim:stone;
    if(y==6&&ax<=3&&az<=3)block=floor;
    if(y==11&&ax<=5&&az<=5)block=stone;
    if(y==12&&(ax==5||az==5)&&(ax+az)%2==0)block=trim;
    if(y==1&&x==0&&z==2)block=Blocks.CHEST;
   }
   case URD_MEADOW -> { // ring of rune stones around a raised dais
    if(y==0&&d<4.8)block=floor;
    if(y==1&&d<=2)block=trim;
    if(y>=1&&y<=4&&((ax==4&&az==0)||(ax==0&&az==4)))block=y==3?trim:stone;
    if(y==2&&x==0&&z==0)block=Blocks.CHEST;
   }
   case MIMIR_HOLLOW -> { // covered masonry well
    if(y==0&&ax<=5&&az<=5)block=floor;
    if(y==1&&ax<=2&&az<=2&&(ax==2||az==2))block=trim;
    if(y==1&&ax<2&&az<2)block=Blocks.WATER;
    if(y>=1&&y<=5&&ax==3&&az==3)block=post;
    if(y>=6&&y<=8&&az<=4&&ax<=4-(y-6))block=roof;
    if(y==1&&x==0&&z==4)block=Blocks.CHEST;
   }
   case HVERGELMIR_RIDGE -> { // Norse-inspired steep-roof stone and timber hall
    if(y==0&&ax<=5&&az<=7)block=floor;
    if(y>=1&&y<=4&&(ax==5&&az<=7||az==7&&ax<=5)&&!(z==-7&&ax<=1&&y<4))block=(ax==5&&az%3==0)?post:stone;
    if(y>=5&&y<=10&&az<=8&&ax<=6-(y-5))block=roof;
    if(y==1&&x==0&&z==5)block=Blocks.CHEST;
   }
  }return block==null?null:block.defaultBlockState();
 }
 public static boolean protectedColumn(ServerLevel l,int x,int z){
  var m=model(l);var f=m.f.sample(x,z);if(f.weight()<.10)return false;
  double base=l.getChunkSource().randomState().sampleBlockValueUncached(PlanetTerrainDensity.HEIGHT,x,0,z)-63;
  return f.blend(base,base>12?m.k.sample(x,z).weight():0,base<-8?m.p.sample(x,z).weight():0)>.12;
 }
 public static boolean protectedChunk(ServerLevel l,net.minecraft.world.level.ChunkPos c){
  if(!enabled(l))return false;
  for(int dx:new int[]{0,8,15})for(int dz:new int[]{0,8,15})if(protectedColumn(l,c.getMinBlockX()+dx,c.getMinBlockZ()+dz))return true;
  return false;
 }
 private static boolean pools(WorldGenRegion world,Model m){
  var level=world.getLevel();var c=world.getCenter();if(m.f.sample(c.getMiddleBlockX(),c.getMiddleBlockZ()).weight()<.65)return false;
  boolean changed=false;var state=level.getChunkSource().randomState();
  for(int z=c.getMinBlockZ();z<=c.getMaxBlockZ();z++)for(int x=c.getMinBlockX();x<=c.getMaxBlockX();x++){
   var s=m.f.sample(x,z);if(s.pool()<.72||s.stage()==0)continue;
   double base=state.sampleBlockValueUncached(PlanetTerrainDensity.HEIGHT,x,0,z)-63;
   if(s.blend(base,base>12?m.k.sample(x,z).weight():0,base<-8?m.p.sample(x,z).weight():0)<.98)continue;
   int bed=world.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR,x,z)-1;
   double h=state.sampleBlockValueUncached(PlanetTerrainDensity.MYTHIC_HEIGHT,x,0,z);
   if(bed>=s.stage()||bed<s.stage()-8||h>s.stage()+.1)continue;
   var liquid=(s.realm()==MythicFrontier.Realm.TARTARUS?Blocks.LAVA:Blocks.WATER).defaultBlockState();
   for(int y=bed+1;y<=s.stage();y++){var pos=new BlockPos(x,y,z);if(world.getBlockState(pos).isAir())changed|=world.setBlock(pos,liquid,2,0);}
  }return changed;
 }
 public static boolean place(WorldGenRegion world){
  var l=world.getLevel();if(!enabled(l))return false;
  var chunk=world.getCenter();int mx=chunk.getMiddleBlockX(),mz=chunk.getMiddleBlockZ();
  var m=model(l);if(m.f.sample(mx,mz).weight()<.7)return false;
  var sites=sites(l,Math.floorDiv(mx,MythicFrontier.SPAN),Math.floorDiv(mz,MythicFrontier.SPAN));boolean changed=pools(world,m);
  changed|=OlympianMiniBossSites.placeHades(world);
  for(var s:sites){if(Math.abs(s.x-mx)>s.radius+15||Math.abs(s.z-mz)>s.radius+15)continue;
   for(int z=chunk.getMinBlockZ();z<=chunk.getMaxBlockZ();z++)for(int x=chunk.getMinBlockX();x<=chunk.getMaxBlockX();x++){
    int lx=x-s.x,lz=z-s.z;if(Math.abs(lx)>s.radius+5||Math.abs(lz)>s.radius+5)continue;
    int dd=6;
    if(design(s,lx,0,lz)!=null)dd=0;
    else for(int dz=-5;dz<=5;dz++)for(int dx=-5;dx<=5;dx++){int d=(int)Math.ceil(Math.hypot(dx,dz));if(d<dd&&design(s,lx+dx,0,lz+dz)!=null)dd=d;}
    if(dd<=5)changed|=PenglaiFoundation.blend(world,x,z,s.y,dd,5,false);
    for(int dy=0;dy<=12;dy++){var block=design(s,lx,dy,lz);if(block==null)continue;var pos=new BlockPos(x,s.y+dy,z);
     changed|=world.setBlock(pos,block,2,0);if(block.is(Blocks.CHEST))PenglaiLoot.assign(world,pos,structureId(s.zone));}
   }
  }return changed;
 }
 public static void register(){
  if(com.everterra.next.ModuleRuntime.mythology())CommandRegistrationCallback.EVENT.register((dispatcher,access,env)->{
   var root=Commands.literal("everterra");var frontier=Commands.literal("myths");var locate=Commands.literal("locate");
   for(var zone:MythicFrontier.Zone.values())locate.then(Commands.literal(structureId(zone)).executes(c->{var source=c.getSource();var site=nearest(source.getLevel(),BlockPos.containing(source.getPosition()),zone);
    if(site==null){source.sendFailure(Component.literal("No accessible "+structureId(zone)+" in the search area."));return 0;}
    source.sendSuccess(()->Component.literal(structureId(zone)+" at ["+site.x+", "+(site.y+1)+", "+site.z+"]"),false);return 1;}));
   dispatcher.register(root.then(frontier.then(locate)));
  });
  ServerTickEvents.END_LEVEL_TICK.register(l->{
   if(l.getGameTime()%20!=0||!enabled(l))return;
   for(var p:l.players()){if(p.isSpectator()||!p.isAlive())continue;
    String id=l.getBiome(p.blockPosition()).unwrapKey().map(q->q.identifier().toString()).orElse("");
    if(id.equals("everterra_next:elysium_zephyr_hills")&&!p.onGround()&&p.getDeltaMovement().y<-.15&&!p.isFallFlying())
     p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING,50,0,true,false));
    // The tor's mist briefly grants night vision while walking among ancient stones.
    if(id.equals("everterra_next:avalon_glass_tor"))
     p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION,240,0,true,false));
   }
  });
 }
}



