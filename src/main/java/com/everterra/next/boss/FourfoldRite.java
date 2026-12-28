package com.everterra.next.boss;

import com.everterra.next.ModuleRuntime;
import com.everterra.next.worldgen.OlympusRegion;
import com.everterra.next.worldgen.OlympusTemples;
import com.everterra.next.worldgen.PlanetTerrainDensity;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.*;
import net.minecraft.core.particles.*;
import net.minecraft.core.registries.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.*;
import java.util.*;

/** Four victories, four physical sockets, one persistent offering transaction.
 * No chance-based germ, no old-altar bypass, no world edits by the VFX. */
public final class FourfoldRite {
    private FourfoldRite(){}
    private static final String[] GOD={"Zeus","Poseidon","Hades","Chronos"};
    private static final String[] TOKEN={"thunderheart","abyssal_pearl","stygian_soul","crown_of_eternity"};
    private static final String[] BLOCK={"zeus_votive","poseidon_votive","hades_votive","chronos_votive"};
    private static final int[][] OFFSET={{-53,-12},{53,-12},{20,38},{-28,-37}};
    private static final int[] COLOR={0xffd64b,0x20d6dc,0x49dfa4,0xf4b672};
    private static final int[] ACCENT={0xfff5bb,0x1265bb,0x9335c8,0xb5d9ff};
    public static final Item[] TROPHY=new Item[4];
    private static final Block[] SOCKET=new Block[4];
    private static final BooleanProperty LIT=BooleanProperty.create("lit");
    private static final Map<ServerLevel,Map<BlockPos,Sequence>> running=new WeakHashMap<>();
    private static final SoundEvent[] VOTIVE_SOUNDS=new SoundEvent[4];
    private static SoundEvent CONVERGENCE;
    private record Sequence(UUID owner,OlympusRegion.Site site,int age){}
    private static Identifier id(String name){return Identifier.fromNamespaceAndPath("everterra_next",name);}
    public static void register(){
        for(int i=0;i<4;i++){
            var ik=ResourceKey.create(Registries.ITEM,id(TOKEN[i]));
            TROPHY[i]=Registry.register(BuiltInRegistries.ITEM,ik,new Item(new Item.Properties().setId(ik).rarity(Rarity.EPIC).stacksTo(16)));
            var bk=ResourceKey.create(Registries.BLOCK,id(BLOCK[i]));
            SOCKET[i]=Registry.register(BuiltInRegistries.BLOCK,bk,new Votive(i,BlockBehaviour.Properties.of().strength(-1,3600000).pushReaction(PushReaction.IMMOVEABLE).sound(SoundType.AMETHYST).noOcclusion().lightLevel(s->s.getValue(LIT)?15:3).setId(bk)));
            VOTIVE_SOUNDS[i]=Registry.register(BuiltInRegistries.SOUND_EVENT,id("boss.rite."+GOD[i].toLowerCase(Locale.ROOT)),SoundEvent.createVariableRangeEvent(id("boss.rite."+GOD[i].toLowerCase(Locale.ROOT))));
        }
        CONVERGENCE=Registry.register(BuiltInRegistries.SOUND_EVENT,id("boss.rite.convergence"),SoundEvent.createVariableRangeEvent(id("boss.rite.convergence")));
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.INGREDIENTS).register(o->{for(Item it:TROPHY)o.accept(it);});
        ServerTickEvents.END_LEVEL_TICK.register(FourfoldRite::tick);
    }
    public static boolean pedestalAt(int x,int z){for(int[] o:OFFSET)if(x==o[0]&&z==o[1])return true;return false;}
    public static BlockState blockAt(int x,int y,int z){
        if(y!=1)return null;for(int i=0;i<4;i++)if(x==OFFSET[i][0]&&z==OFFSET[i][1]&&SOCKET[i]!=null)return SOCKET[i].defaultBlockState();return null;
    }
    private static BlockPos pos(OlympusRegion.Site site,int i){return new BlockPos(site.x()+OFFSET[i][0],site.y()+1,site.z()+OFFSET[i][1]);}
    private static BlockPos center(OlympusRegion.Site site){return new BlockPos(site.x(),site.y()+1,site.z());}
    private static String key(ServerLevel l,OlympusRegion.Site s){return "fourfold:"+l.dimension().identifier()+":"+s.x()+":"+s.y()+":"+s.z();}
    private static String trophyKey(int i){return "pending_fourfold_"+i;}
    private static String victoryKey(int i){return i==3?"won_cronus":"won_miniboss_"+i;}
    static void award(ServerLevel l,Vec3 where,UUID uid,int i){
        BossLedger ledger=BossLedger.get(l);
        if(i<3)ledger.add(victoryKey(i),uid,1);
        // One real loot object per qualified victory. If the chunk cannot accept
        // it, preserve the reward as an inventory claim instead.
        ItemEntity it=new ItemEntity(l,where.x,where.y+1,where.z,new ItemStack(TROPHY[i]));
        it.setDefaultPickUpDelay();it.setTarget(uid);
        if(!l.addFreshEntity(it))ledger.add(trophyKey(i),uid,1);
    }
    static void refundEscrow(BossLedger d,UUID who){int mask=d.number("fourfold_escrow",who);for(int i=0;i<4;i++)if((mask&(1<<i))!=0)d.add(trophyKey(i),who,1);d.write("fourfold_escrow",who,0);}
    static void deliver(ServerLevel l,ServerPlayer p){
        BossLedger d=BossLedger.get(l);for(int i=0;i<4;i++){
            int n=d.number(trophyKey(i),p.getUUID());if(n==0)continue;
            ItemStack s=new ItemStack(TROPHY[i],Math.min(16,n));int before=s.getCount();p.getInventory().add(s);d.write(trophyKey(i),p.getUUID(),n-(before-s.getCount()));
        }
    }
    private static OlympusRegion.Site find(ServerLevel l,BlockPos b){
        if(!ModuleRuntime.world()||!PlanetTerrainDensity.usesOlympus(l.getChunkSource().getGenerator()))return null;
        for(var s:OlympusRegion.model(l).nearbySites(b.getX(),b.getZ(),128))
            if(s.kind()==5&&Math.abs(b.getX()-s.x())<=90&&Math.abs(b.getZ()-s.z())<=64&&Math.abs(b.getY()-s.y())<=55)return s;
        return null;
    }
    private static void say(ServerPlayer p,String t){p.sendOverlayMessage(Component.literal(t));}
    private static boolean ready(ServerLevel l,OlympusRegion.Site s){
        if(!l.hasChunkAt(center(s))||!l.getBlockState(center(s)).is(OlympusBosses.CHAOS_ALTAR))return false;
        for(int i=0;i<4;i++)if(!l.hasChunkAt(pos(s,i))||!l.getBlockState(pos(s,i)).is(SOCKET[i]))return false;
        return true;
    }
    static InteractionResult focus(ServerLevel l,ServerPlayer p,BlockPos b){
        var s=find(l,b);if(s==null){say(p,"The Fourfold Rite belongs to the Primordial Sanctum.");return InteractionResult.FAIL;}
        var d=BossLedger.get(l);String k=key(l,s);UUID owner=d.ritualOwner(k);
        if(p.isShiftKeyDown()&&p.getMainHandItem().isEmpty()&&p.getUUID().equals(owner)){
            refund(l,s,p,d,k);return InteractionResult.SUCCESS_SERVER;
        }
        if(owner!=null&&!p.getUUID().equals(owner)){say(p,"Another challenger is attuning this sanctum.");return InteractionResult.FAIL;}
        int n=Integer.bitCount(d.number(k,p.getUUID()));
        if(n==4){begin(l,s,p);say(p,"The four divine powers are ready to converge.");}
        else say(p,"Fourfold Rite: "+n+"/4. Offer trophies at the four gods' votive pedestals. Sneak-use empty handed to reclaim offerings.");
        return InteractionResult.SUCCESS_SERVER;
    }
    private static void refund(ServerLevel l,OlympusRegion.Site s,ServerPlayer p,BossLedger d,String k){
        int mask=d.number(k,p.getUUID());d.write(k,p.getUUID(),0);
        for(int i=0;i<4;i++)if((mask&(1<<i))!=0)d.add(trophyKey(i),p.getUUID(),1);
        running.computeIfAbsent(l,x->new HashMap<>()).remove(center(s));
        setLights(l,s,0);deliver(l,p);say(p,"Offerings returned.");
    }
    private static final class Votive extends Block {
        final int index;
        Votive(int index,Properties props){super(props);this.index=index;registerDefaultState(stateDefinition.any().setValue(LIT,false));}
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(LIT);}
        @Override protected float getDestroyProgress(BlockState s,Player p,BlockGetter l,BlockPos pos){return p.isCreative()?super.getDestroyProgress(s,p,l,pos):0;}
        @Override protected InteractionResult useWithoutItem(BlockState state,Level level,BlockPos b,Player player,BlockHitResult hit){
            if(level instanceof ServerLevel l&&player instanceof ServerPlayer p)return focus(l,p,b);return InteractionResult.SUCCESS;
        }
        @Override protected InteractionResult useItemOn(ItemStack stack,BlockState state,Level level,BlockPos b,Player player,InteractionHand hand,BlockHitResult hit){
            if(!(level instanceof ServerLevel l)||!(player instanceof ServerPlayer p))return InteractionResult.SUCCESS;
            var s=find(l,b);if(s==null||!b.equals(pos(s,index))||p.isSpectator()||p.isCreative()){say(p,"Offerings require a real survival victory in their original sanctum.");return InteractionResult.FAIL;}
            if(!stack.is(TROPHY[index])){say(p,"This votive accepts only "+GOD[index]+"'s victory trophy.");return InteractionResult.FAIL;}
            var d=BossLedger.get(l);UUID who=p.getUUID();String k=key(l,s);UUID owner=d.ritualOwner(k);
            if(owner!=null&&!owner.equals(who)){say(p,"Another challenger is attuning this sanctum.");return InteractionResult.FAIL;}
            int mask=d.number(k,who);if((mask&(1<<index))!=0){say(p,GOD[index]+" is already attuned.");return InteractionResult.FAIL;}
            if(d.number(victoryKey(index),who)==0){say(p,"Defeat "+GOD[index]+" yourself before offering its trophy.");return InteractionResult.FAIL;}
            if(d.number("active",who)>0){say(p,"Finish or leave your current encounter first.");return InteractionResult.FAIL;}
            if(!l.getEntitiesOfClass(OlympusBossEntity.class,new AABB(Vec3.atCenterOf(center(s)),Vec3.atCenterOf(center(s))).inflate(260),e->e.isAlive()&&e.isChaos()&&e.home().distSqr(center(s))<90*90).isEmpty()){say(p,"Chaos is already awake.");return InteractionResult.FAIL;}
            stack.shrink(1);mask|=1<<index;d.write(k,who,mask);setLights(l,s,mask);
            Vec3 v=Vec3.atCenterOf(b).add(0,.65,0);l.playSound(null,b,VOTIVE_SOUNDS[index],SoundSource.BLOCKS,1.4f,1f);burst(l,v,index,24);
            say(p,GOD[index]+" attuned ("+Integer.bitCount(mask)+"/4).");
            if(mask==15)begin(l,s,p);
            return InteractionResult.SUCCESS_SERVER;
        }
    }
    private static void setLights(ServerLevel l,OlympusRegion.Site s,int mask){
        for(int i=0;i<4;i++){BlockPos p=pos(s,i);if(l.hasChunkAt(p)&&l.getBlockState(p).is(SOCKET[i])){
            BlockState b=l.getBlockState(p);boolean on=(mask&(1<<i))!=0;if(b.getValue(LIT)!=on)l.setBlock(p,b.setValue(LIT,on),3);
        }}
    }
    private static void begin(ServerLevel l,OlympusRegion.Site s,ServerPlayer p){
        if(p.isCreative()||p.isSpectator()||!ready(l,s)||!p.isAlive())return;
        running.computeIfAbsent(l,x->new HashMap<>()).putIfAbsent(center(s),new Sequence(p.getUUID(),s,0));
    }
    private static void tick(ServerLevel l){
        if(!ModuleRuntime.world())return;
        Map<BlockPos,Sequence> active=running.computeIfAbsent(l,x->new HashMap<>());
        if(l.getGameTime()%20==0)for(ServerPlayer p:l.players()){
            if(p.isCreative()||p.isSpectator()||!p.isAlive())continue;var s=find(l,p.blockPosition());if(s==null)continue;
            var d=BossLedger.get(l);String k=key(l,s);UUID owner=d.ritualOwner(k);if(owner==null){setLights(l,s,0);}else{
                int m=d.number(k,owner);setLights(l,s,m);if(owner.equals(p.getUUID())&&m==15)begin(l,s,p);
            }
        }
        Iterator<Map.Entry<BlockPos,Sequence>> it=active.entrySet().iterator();
        while(it.hasNext()){
            var entry=it.next();Sequence r=entry.getValue();var s=r.site();var d=BossLedger.get(l);String k=key(l,s);
            ServerPlayer p=l.getServer().getPlayerList().getPlayer(r.owner());
            if(p==null||p.level()!=l||!p.isAlive()||p.isCreative()||p.isSpectator()||p.position().distanceToSqr(Vec3.atCenterOf(center(s)))>110*110||d.number(k,r.owner())!=15||!ready(l,s)){it.remove();continue;}
            int age=r.age()+1;Vec3 c=Vec3.atCenterOf(center(s));
            if(age==1){say(p,"The four origins awaken...");}
            if(age%5==0)scene(l,s,c,age);
            if(age==76)l.playSound(null,center(s),CONVERGENCE,SoundSource.BLOCKS,3.5f,1f);
            if(age<116){entry.setValue(new Sequence(r.owner(),s,age));continue;}
            if(d.number("active",r.owner())>0){it.remove();continue;}
            Vec3 wanted=new Vec3(s.x()+.5,s.y()+1,s.z()+OlympusTemples.bossArenaSpawnZ(5)+.5);
            OlympusBossEntity boss=OlympusBosses.spawn(l,p,true,wanted,false,false,center(s));
            if(boss==null){say(p,"Arena blocked. Your four offerings remain attuned.");it.remove();continue;}
            if(!d.open(r.owner(),boss.getUUID(),OlympusBosses.clock(l))){boss.discard();it.remove();continue;}
            d.write(k,r.owner(),0);d.write("fourfold_escrow",r.owner(),15);d.write("escrow",r.owner(),0);d.write("virtual_escrow",r.owner(),0);setLights(l,s,0);
            say(p,"Chaos has awakened from the four divine victories.");it.remove();
        }
    }
    private static void spark(ServerLevel l,ParticleOptions opt,Vec3 at,int count,double spread,double speed){
        for(ServerPlayer p:l.players())if(p.position().distanceToSqr(at)<155*155)
            l.sendParticles(p,opt,true,true,at.x,at.y,at.z,count,spread,spread,spread,speed);
    }
    private static void burst(ServerLevel l,Vec3 at,int i,int count){spark(l,new DustParticleOptions(COLOR[i],1.35f),at,count,.6,.06);spark(l,new DustParticleOptions(ACCENT[i],.9f),at,count/2,.4,.05);}
    private static void scene(ServerLevel l,OlympusRegion.Site s,Vec3 c,int age){
        Vec3 convergence=c.add(0,35,0);
        for(int i=0;i<4;i++){
            int local=age-i*10;if(local<=0)continue;
            Vec3 base=Vec3.atCenterOf(pos(s,i)).add(0,.5,0);
            var main=new DustParticleOptions(COLOR[i],1.45f);var rim=new DustParticleOptions(ACCENT[i],1.05f);
            double h=Math.min(34,local*.85);
            for(int j=0;j<=18;j++){
                double q=j/18d,y=h*q,a=q*13+age*.12+i*1.5;double rad=switch(i){case 0->.22+Math.sin(a*3)*.36;case 1->1.25*(1-q)+.3;case 2->.8+Math.sin(q*9)*.34;default->j%3==0?1.25:.5;};
                Vec3 at=base.add(Math.cos(a)*rad,y,Math.sin(a)*rad);
                spark(l,main,at,1,.065,0);
                if(j%3==0)spark(l,rim,base.add(Math.cos(a+Math.PI)*rad,y,Math.sin(a+Math.PI)*rad),1,.12,0);
            }
            ParticleOptions motif=switch(i){case 0->ParticleTypes.ELECTRIC_SPARK;case 1->ParticleTypes.SPLASH;case 2->ParticleTypes.SOUL_FIRE_FLAME;default->ParticleTypes.ENCHANT;};
            spark(l,motif,base.add(0,h*.5,0),13,.7,.15);
            if(local>40){double e=Math.min(1,(local-40)/35d);Vec3 top=base.add(0,34,0);
                for(int j=0;j<=13;j++){double q=e*j/13d;Vec3 at=top.lerp(convergence,q).add(0,Math.sin(q*Math.PI)*5,0);spark(l,main,at,2,.15,0);}
            }
        }
        if(age>70){
            double r=6*(116-age)/46d+1;
            for(int j=0;j<20;j++){double a=j*Math.TAU/20+age*.08;double b=a*2.2;Vec3 p=convergence.add(Math.cos(a)*r,Math.sin(b)*r*.65,Math.sin(a)*r);
                spark(l,new DustParticleOptions(j%2==0?0x6325c9:0xd6a8ff,1.7f),p,2,.1,0);}
            spark(l,ParticleTypes.REVERSE_PORTAL,convergence,20,.7,.08);
        }
    }
}
