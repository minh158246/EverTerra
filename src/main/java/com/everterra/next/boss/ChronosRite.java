package com.everterra.next.boss;

import com.everterra.next.ModuleRuntime;
import com.everterra.next.worldgen.OlympusRegion;
import com.everterra.next.worldgen.OlympusTemples;
import com.everterra.next.worldgen.PlanetTerrainDensity;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.*;
import net.minecraft.core.registries.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.*;
import java.util.*;

/** A deterministic, per-temple three-clock puzzle. Dials are durable block states; the spectacle
 * is transient until a normal encounter actually begins. No item or kill farming required. */
public final class ChronosRite {
    private ChronosRite(){}
    private static final String[] IDS={"past","present","future"},NAMES={"First Dial","Second Dial","Third Dial"},MODES={"Reverse","Freeze","Accelerate"};
    private static final String[] HINTS={"What has passed must return.","The hand must stand still.","The next moment must arrive sooner."};
    private static final int[][] OFFSET={{-47,25},{47,25},{0,35}};
    private static final IntegerProperty MODE=IntegerProperty.create("mode",0,2);
    private static final BooleanProperty TUNED=BooleanProperty.create("tuned");
    private static final Block[] DIALS=new Block[3];
    private static final int[] COLOR={0xf9b564,0x9af0ff,0xbca6ff};
    private static final Map<ServerLevel,Map<BlockPos,Sequence>> ACTIVE=new WeakHashMap<>();
    private record Sequence(UUID owner,OlympusRegion.Site site,int age){}
    private static final int DURATION=104;
    public static void register(){
        for(int i=0;i<3;i++){
            var key=ResourceKey.create(Registries.BLOCK,Identifier.fromNamespaceAndPath("everterra_next","chronal_clock_"+IDS[i]));
            DIALS[i]=Registry.register(BuiltInRegistries.BLOCK,key,new Dial(i,BlockBehaviour.Properties.of().strength(-1,3600000).pushReaction(PushReaction.IMMOVEABLE)
                .sound(SoundType.AMETHYST).lightLevel(s->s.getValue(TUNED)?15:5).noOcclusion().setId(key)));
        }
        ServerTickEvents.END_LEVEL_TICK.register(ChronosRite::tick);
    }
    public static boolean pedestalAt(int x,int z){for(int[] o:OFFSET)if(x==o[0]&&z==o[1])return true;return false;}
    public static BlockState blockAt(int x,int y,int z){if(y!=1)return null;for(int i=0;i<3;i++)if(x==OFFSET[i][0]&&z==OFFSET[i][1]&&DIALS[i]!=null)return DIALS[i].defaultBlockState();return null;}
    private static BlockPos center(OlympusRegion.Site s){return new BlockPos(s.x(),s.y()+1,s.z());}
    private static BlockPos pos(OlympusRegion.Site s,int i){return new BlockPos(s.x()+OFFSET[i][0],s.y()+1,s.z()+OFFSET[i][1]);}
    private static OlympusRegion.Site find(ServerLevel l,BlockPos p){
        if(!ModuleRuntime.world()||!PlanetTerrainDensity.usesOlympus(l.getChunkSource().getGenerator()))return null;
        for(var s:OlympusRegion.model(l).nearbySites(p.getX(),p.getZ(),128))
            if(s.kind()==6&&Math.abs(p.getX()-s.x())<=66&&Math.abs(p.getZ()-s.z())<=43&&Math.abs(p.getY()-s.y())<=8)return s;
        return null;
    }
    /** A stable independent combination, seeded at each citadel. The clues determine the solution without guessing. */
    public static int[] solution(long seed,int x,int z){
        long h=seed^((long)x*0x9E3779B97F4A7C15L)^((long)z*0xD1B54A32D192ED03L)^0xC10C4A17L;
        h=(h^(h>>>30))*0xbf58476d1ce4e5b9L;h=(h^(h>>>27))*0x94d049bb133111ebL;h^=h>>>31;
        int[] ans=new int[3];for(int i=0;i<3;i++){long v=h+0x9E3779B97F4A7C15L*(i+1);v=(v^(v>>>30))*0xbf58476d1ce4e5b9L;v=(v^(v>>>27))*0x94d049bb133111ebL;v^=v>>>31;ans[i]=(int)Math.floorMod(v,3);}return ans;
    }
    private static int[] solution(ServerLevel l,OlympusRegion.Site s){return solution(l.getSeed(),s.x(),s.z());}
    private static boolean validPlayer(ServerLevel l,ServerPlayer p,OlympusRegion.Site s){
        return p.level()==l&&p.isAlive()&&!p.isCreative()&&!p.isSpectator()&&p.position().distanceToSqr(Vec3.atCenterOf(center(s)))<95*95;
    }
    private static boolean ready(ServerLevel l,OlympusRegion.Site s){
        BlockPos c=center(s);if(!l.hasChunkAt(c)||!l.getBlockState(c).is(OlympusBosses.CRONUS_ALTAR))return false;
        for(int i=0;i<3;i++){BlockPos p=pos(s,i);if(!l.hasChunkAt(p)||!l.getBlockState(p).is(DIALS[i]))return false;}
        return true;
    }
    private static int correct(ServerLevel l,OlympusRegion.Site s){
        int n=0;int[] sol=solution(l,s);for(int i=0;i<3;i++){var p=pos(s,i);if(!l.hasChunkAt(p))continue;var bs=l.getBlockState(p);
            if(bs.is(DIALS[i])&&bs.getValue(TUNED)&&bs.getValue(MODE)==sol[i])n++;}return n;
    }
    private static void say(ServerPlayer p,String s){p.sendOverlayMessage(Component.literal(s));}
    private static boolean occupied(ServerLevel l,OlympusRegion.Site s){
        Vec3 c=Vec3.atCenterOf(center(s));return !l.getEntitiesOfClass(OlympusBossEntity.class,new AABB(c,c).inflate(260),b->b.isAlive()&&!b.isChaos()&&b.home().distSqr(center(s))<90*90).isEmpty();
    }
    public static InteractionResult focus(ServerLevel l,ServerPlayer p,BlockPos b){
        var site=find(l,b);if(site==null||!b.equals(center(site))){say(p,"The temporal rite belongs to its original Chronos citadel.");return InteractionResult.FAIL;}
        if(!validPlayer(l,p,site)){say(p,"The clocks answer living Survival or Adventure challengers.");return InteractionResult.FAIL;}
        int[] sol=solution(l,site);
        // Last dialect explicitly given by an acrostic-free readable clue. Revisit infinite times.
        p.sendOverlayMessage(Component.literal("Threefold Time Rite | "+correct(l,site)+"/3 attuned"));
        p.sendSystemMessage(Component.literal("Chronal inscriptions:"));
        for(int i=0;i<3;i++)p.sendSystemMessage(Component.literal(NAMES[i]+": "+HINTS[sol[i]]));
        p.sendSystemMessage(Component.literal("Right-click each dial to cycle. Sneak-use a dial to reread its inscription."));
        if(correct(l,site)==3)begin(l,site,p);
        return InteractionResult.SUCCESS_SERVER;
    }
    private static final class Dial extends Block{
        final int index;
        Dial(int i,Properties p){super(p);index=i;registerDefaultState(stateDefinition.any().setValue(MODE,0).setValue(TUNED,false));}
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(MODE,TUNED);}
        @Override protected VoxelShape getShape(BlockState state,BlockGetter level,BlockPos pos,CollisionContext context){return Block.box(1,0,1,15,12,15);}
        @Override protected float getDestroyProgress(BlockState s,Player p,BlockGetter l,BlockPos b){return p.isCreative()?super.getDestroyProgress(s,p,l,b):0;}
        @Override protected InteractionResult useWithoutItem(BlockState state,Level level,BlockPos b,Player player,BlockHitResult hit){
            if(!(level instanceof ServerLevel l)||!(player instanceof ServerPlayer p))return InteractionResult.SUCCESS;
            return choose(l,p,b,state);
        }
        @Override protected InteractionResult useItemOn(ItemStack stack,BlockState state,Level level,BlockPos b,Player player,InteractionHand hand,BlockHitResult hit){
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        private InteractionResult choose(ServerLevel l,ServerPlayer p,BlockPos b,BlockState state){
            var site=find(l,b);if(site==null||!b.equals(pos(site,index))||!validPlayer(l,p,site)||p.position().distanceToSqr(Vec3.atCenterOf(b))>64){say(p,"This dial must be attuned in its own citadel.");return InteractionResult.FAIL;}
            int want=solution(l,site)[index];if(p.isShiftKeyDown()){say(p,NAMES[index]+": "+HINTS[want]+" Now: "+MODES[state.getValue(MODE)]+".");return InteractionResult.SUCCESS_SERVER;}
            if(occupied(l,site)){say(p,"Chronos is already awake.");return InteractionResult.FAIL;}
            if(ACTIVE.computeIfAbsent(l,k->new HashMap<>()).containsKey(center(site))){say(p,"Time is already opening.");return InteractionResult.FAIL;}
            // The initial reverse pointer is unlit; a deliberate cycle must reach each inscription.
            int next=(state.getValue(MODE)+1)%3;
            boolean on=next==want;
            l.setBlock(b,state.setValue(MODE,next).setValue(TUNED,on),3);
            Vec3 at=Vec3.atCenterOf(b).add(0,.4,0);
            BossEncounterSounds.life(l,at,false,on?"awakening_0":"movement",on?.9f:.55f);
            spark(l,new DustParticleOptions(COLOR[next],1.3f),at,on?24:8,.35);
            say(p,NAMES[index]+" = "+MODES[next]+(on?" | Attuned":" | Inscription: "+HINTS[want])+" ("+correct(l,site)+"/3)");
            if(correct(l,site)==3)begin(l,site,p);
            return InteractionResult.SUCCESS_SERVER;
        }
    }
    private static void begin(ServerLevel l,OlympusRegion.Site s,ServerPlayer p){
        if(!ready(l,s)){say(p,"Return to the center so all three clock chambers are loaded. The settings are preserved.");return;}
        if(!validPlayer(l,p,s)||correct(l,s)!=3||occupied(l,s))return;
        if(BossLedger.get(l).number("active",p.getUUID())>0){say(p,"Finish or leave the current encounter before opening time.");return;}
        Map<BlockPos,Sequence> map=ACTIVE.computeIfAbsent(l,x->new HashMap<>());
        if(map.putIfAbsent(center(s),new Sequence(p.getUUID(),s,0))==null)say(p,"The three moments align. Time is folding...");
    }
    private static void tick(ServerLevel l){
        Map<BlockPos,Sequence> map=ACTIVE.get(l);if(map==null||map.isEmpty())return;
        Iterator<Map.Entry<BlockPos,Sequence>> entries=map.entrySet().iterator();
        while(entries.hasNext()){
            var e=entries.next();Sequence r=e.getValue();var site=r.site;var p=l.getServer().getPlayerList().getPlayer(r.owner);
            if(p==null||!validPlayer(l,p,site)||!ready(l,site)||correct(l,site)!=3||occupied(l,site)){entries.remove();continue;}
            int age=r.age+1;Vec3 at=Vec3.atCenterOf(center(site));
            if(age==1)BossEncounterSounds.life(l,at,false,"offering",1.15f);
            if(age==32)BossEncounterSounds.life(l,at,false,"awakening_1",1.25f);
            if(age==64)BossEncounterSounds.life(l,at,false,"awakening_2",1.35f);
            if(age==91)BossEncounterSounds.life(l,at,false,"awakening_3",1.5f);
            if(age%5==0)scene(l,site,at,age);
            if(age<DURATION){e.setValue(new Sequence(r.owner,site,age));continue;}
            entries.remove();var ledger=BossLedger.get(l);
            if(ledger.number("active",r.owner)>0){say(p,"Your clock settings remain attuned.");continue;}
            Vec3 wanted=new Vec3(site.x()+.5,site.y()+1,site.z()+OlympusTemples.bossArenaSpawnZ(6)+.5);
            OlympusBossEntity boss=OlympusBosses.spawn(l,p,false,wanted,false,false,center(site));
            if(boss==null){say(p,"The arena is obstructed or unloaded. All clock settings remain attuned.");continue;}
            if(!ledger.open(r.owner,boss.getUUID(),OlympusBosses.clock(l))){boss.discard();continue;}
            ledger.write("escrow",r.owner,0);ledger.write("virtual_escrow",r.owner,0);
            for(int i=0;i<3;i++)l.setBlock(pos(site,i),DIALS[i].defaultBlockState(),3);
            say(p,"Chronos has returned. The three clocks are reset.");
        }
    }
    private static void spark(ServerLevel l,ParticleOptions opt,Vec3 at,int count,double spread){
        for(ServerPlayer p:l.players())if(p.position().distanceToSqr(at)<135*135)
            l.sendParticles(p,opt,true,true,at.x,at.y,at.z,count,spread,spread,spread,0);
    }
    private static Vec3 flip(Vec3 v,double rotation){double c=Math.cos(rotation),s=Math.sin(rotation);return new Vec3(v.x,v.y*c-v.z*s,v.y*s+v.z*c);}
    private static void scene(ServerLevel l,OlympusRegion.Site site,Vec3 center,int age){
        Vec3 hourglass=center.add(0,17,0);
        double progress=Math.min(1,age/25d);
        double q=Math.clamp((age-33)/38d,0,1);double turn=Math.PI*(q*q*(3-2*q));
        // 3D luminous hourglass: narrow waist, rounded chambers, bronze cage and rotating clock crowns.
        DustParticleOptions rim=new DustParticleOptions(0xffcd76,1.6f),glass=new DustParticleOptions(0xa0eaff,1.25f),sand=new DustParticleOptions(0x4ba5ff,1.55f),light=new DustParticleOptions(0xffffff,1.1f);
        for(int h=-5;h<=5;h++){
            double y=h*1.85*progress;double r=(1.0+Math.pow(Math.abs(h)/5d,.82)*5.7)*progress;
            if(h==-5||h==5)r=7.3*progress;
            int count=h==0?8:h==5||h==-5?16:8;
            for(int k=0;k<count;k++){
                double a=k*Math.TAU/count+((h&1)==0?0:Math.PI/count);
                Vec3 local=new Vec3(Math.cos(a)*r,y,Math.sin(a)*r);
                Vec3 p=hourglass.add(flip(local,turn));
                spark(l,h==5||h==-5||h==0?rim:glass,p,1,.035);
            }
        }
        // Three gilded upright frame struts, each follows the same rigid flip.
        for(int i=0;i<3;i++){double a=i*Math.TAU/3;for(int j=-3;j<=3;j++){Vec3 v=new Vec3(Math.cos(a)*7.4*progress,j*2.9*progress,Math.sin(a)*7.4*progress);spark(l,rim,hourglass.add(flip(v,turn)),1,.035);}}
        // Blue temporal sand traverses and then reverses its chamber. During the moment
        // of stillness the flow stops; the suspended bright points remain stationary.
        for(int i=0;i<22;i++){
            double s=age>=70&&age<88?.5:((age*.031+i/22d)%1);if(age<33)s=1-s;
            double yy=(s-.5)*17*progress;double radius=(.22+Math.abs(yy)*.17)*progress;double a=i*2.399963;
            Vec3 v=new Vec3(Math.cos(a)*radius,yy,Math.sin(a)*radius);
            spark(l,i%5==0?light:sand,hourglass.add(flip(v,turn)),1,.09);
        }
        // Dial-specific trails curve toward the elevated hourglass, not generic flat warnings.
        for(int i=0;i<3;i++){
            Vec3 base=Vec3.atCenterOf(pos(site,i)).add(0,.65,0);double extent=Math.min(1,age/40d);
            for(int k=0;k<=10;k++){double t=extent*k/10d;Vec3 v=base.lerp(hourglass,t).add(0,5*Math.sin(Math.PI*t),0);spark(l,new DustParticleOptions(COLOR[i],1.5f),v,2,.09);}
        }
        if(age>=70&&age<88){for(int i=0;i<12;i++){double a=i*Math.TAU/12;Vec3 p=center.add(Math.cos(a)*15,3+2*Math.sin(a*3),Math.sin(a)*15);spark(l,light,p,2,.08);}}
        if(age>=90){double r=3+(age-90)*1.1;for(int i=0;i<28;i++){double a=i*Math.TAU/28;Vec3 p=center.add(Math.cos(a)*r,.8+Math.sin(a*4)*.25,Math.sin(a)*r);spark(l,rim,p,2,.13);}}
    }
}
