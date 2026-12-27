package everterra.alpha;
import com.everterra.next.mining.*;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.fabricmc.api.DedicatedServerModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import java.util.*;

/** Exact dedicated Minecraft server actual Aion cast API, no fake combat
 * simulation. Embedded test player supplies deterministic grounded history
 * in an isolated disposable flat arena; no GPU or user save. */
public final class AionServerAudit implements DedicatedServerModInitializer {
    private static final UUID ID=UUID.fromString("36ab55ab-1b20-4f6f-8d9c-8c54a9b26f51");
    private ServerLevel l;private ServerPlayer p;private int state,wait,mode,age,beforeUses,phaseStart;
    private final List<LivingEntity> golems=new ArrayList<>();private AbstractArrow arrow;
    private double hp,armor,move,attack,endOfAgesDamage;private boolean armorSeen,buffSeen,freezeSeen;
    private Vec3 anchor,start;private float pastHp;
    static void check(boolean ok,String msg){if(!ok)throw new IllegalStateException(msg);}
    static void pass(String txt){System.out.println("AION89 PASS "+txt);}
    public void onInitializeServer(){
        ServerLifecycleEvents.SERVER_STARTED.register(s->{try{setup(s);}catch(Throwable t){fail(s,t);}});
        ServerTickEvents.END_SERVER_TICK.register(s->{try{if(state>0&&state!=99)tick(s);}catch(Throwable t){fail(s,t);}});
    }
    private void fail(MinecraftServer s,Throwable t){state=99;System.err.println("AION89 FAIL "+t);t.printStackTrace();s.halt(false);}
    private void setup(MinecraftServer s){
        l=s.overworld();for(int z=-3;z<=3;z++)for(int x=-3;x<=3;x++){l.setChunkForced(x,z,true);l.getChunk(x,z);}
        for(int z=-39;z<=39;z++)for(int x=-39;x<=39;x++)l.setBlock(new BlockPos(x,109,z),Blocks.POLISHED_DEEPSLATE.defaultBlockState(),3);
        var profile=new GameProfile(ID,"AionAudit");var cookie=CommonListenerCookie.createInitial(profile,false);
        p=new ServerPlayer(s,l,profile,cookie.clientInformation());var conn=new Connection(PacketFlow.SERVERBOUND);new EmbeddedChannel(conn);s.getPlayerList().placeNewPlayer(conn,p,cookie);
        p.setGameMode(GameType.SURVIVAL);p.setNoGravity(true);p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(40);p.setHealth(40);
        equip();pos(new Vec3(.5,110,-9.5));s.tickRateManager().setTickRate(80f);state=1;wait=30;mode=0;
    }
    private void equip(){p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(OlympianWeapons.CHRONOS_SCYTHE));}
    private void pos(Vec3 at){p.teleportTo(l,at.x,at.y,at.z,Set.of(),0,7,false);p.setDeltaMovement(Vec3.ZERO);p.setOnGround(true);p.resetFallDistance();}
    private int uses(){return p.getStats().getValue(Stats.ITEM_USED.get(OlympianWeapons.CHRONOS_SCYTHE));}
    private double hp(){return golems.stream().filter(Entity::isAlive).mapToDouble(LivingEntity::getHealth).sum();}
    private void prepare(){
        for(var g:golems)if(g.isAlive())g.discard();golems.clear();if(arrow!=null&&!arrow.isRemoved())arrow.discard();arrow=null;
        p.removeAllEffects();equip();p.setHealth(40);
        anchor=new Vec3(.5,110,mode==3?-5.5:mode==9?-4.5:-9.5);pos(anchor);
        for(double[] off:new double[][]{{0,-.7},{-3,-2},{-3,3},{4,1},{3,5},{-3,-7}}){
            var g=EntityTypes.IRON_GOLEM.create(l,EntitySpawnReason.COMMAND);check(g!=null,"golem spawn");
            g.setNoAi(true);g.setPlayerCreated(true);g.setPos(.5+off[0],110,.5+off[1]);
            g.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400);g.setHealth(400);
            if(mode==0)g.getAttribute(Attributes.ARMOR).setBaseValue(20);
            check(l.addFreshEntity(g),"golem entity add");golems.add(g);
        }
        armor=mode==0?20:0;move=p.getAttributeValue(Attributes.MOVEMENT_SPEED);attack=p.getAttributeValue(Attributes.ATTACK_SPEED);
        armorSeen=buffSeen=freezeSeen=false;age=0;pastHp=40;
        if(mode==5||mode==6){state=2;wait=mode==5?82:55;}
        else if(mode==8){
            pos(golems.getFirst().position().add(2.1,0,0));p.attack(golems.getFirst());pos(anchor);
            state=4;wait=8;
        }else{state=4;wait=5;}
    }
    private void beginCast(){
        hp=hp();start=p.position();beforeUses=uses();
        check(DivineAscendantSystem.cast(p,mode),"cast API rejected "+mode);check(DivineAscendantSystem.active(p,0,mode),"active state missing");
        check(!DivineAscendantSystem.cast(p,mode)&&uses()==beforeUses+1,"duplicate active cast accepted");
        age=0;state=5;
    }
    private void tick(MinecraftServer s){
        p.setOnGround(true);p.setNoGravity(true);
        if(state==1){if(wait-->0)return;prepare();return;}
        if(state==2){if(wait-->0)return;pos(anchor.add(4,0,3));if(mode==5)p.setHealth(21);wait=6;state=4;return;}
        if(state==4){if(wait-->0)return;beginCast();return;}
        if(state==5){
            age++;
            int duration=DivineAscendantSystem.DURATION[0][mode];
            if(mode==0&&age>=34&&age<90)armorSeen|=golems.stream().anyMatch(g->g.isAlive()&&g.getAttributeValue(Attributes.ARMOR)<19.9);
            if(mode==1&&age==24){
                arrow=EntityTypes.ARROW.create(l,EntitySpawnReason.COMMAND);check(arrow!=null,"projectile spawn");
                arrow.setOwner(golems.getFirst());arrow.setPos(1.8,113,.5);arrow.setDeltaMovement(.10,.02,.02);
                l.addFreshEntity(arrow);
            }
            if(mode==1&&age>26&&age<92&&arrow!=null&&!arrow.isRemoved())freezeSeen|=arrow.isNoGravity()&&arrow.getDeltaMovement().lengthSqr()<.01;
            if(mode==3&&age>=21&&age<145){
                buffSeen|=p.getAttributeValue(Attributes.MOVEMENT_SPEED)>move+.04&&p.getAttributeValue(Attributes.ATTACK_SPEED)>attack+1;
                if(age%18==0)pos(anchor.add(Math.sin(age*.10)*2,0,3.1));
            }
            if(mode==7&&age<66)check(Math.abs(hp()-hp)<.1,"future damage before release tick72");
            if(mode!=5&&mode!=6&&age%19==0&&age>=25&&age<duration*.65){var g=golems.get(2);if(g.isAlive())g.setPos(-2.5+Math.sin(age*.07)*2.8,110,3.5+Math.cos(age*.06)*1.8);}
            if(age<duration+5)return;
            check(!DivineAscendantSystem.active(p,0,mode),"cast lifetime did not end");
            if(mode!=5&&mode!=6)check(hp()<hp-.5,"no actual target damage mode "+mode+" hp "+hp+" -> "+hp());
            if(mode==4)endOfAgesDamage=hp-hp();
            if(mode==9){double ultimateDamage=hp-hp();check(ultimateDamage>endOfAgesDamage*1.15,"Absolute Time Zero must exceed End of Ages by at least 15 percent: "+ultimateDamage+" versus "+endOfAgesDamage);pass("Ultimate authority balance "+ultimateDamage+" versus "+endOfAgesDamage);}
            if(mode==0)check(armorSeen&&golems.stream().filter(Entity::isAlive).allMatch(g->Math.abs(g.getAttributeValue(Attributes.ARMOR)-armor)<.001),"decay armor not applied/restored");
            if(mode==1)check(freezeSeen&&(arrow==null||arrow.isRemoved()||!arrow.isNoGravity()),"lock projectile not frozen/restored");
            if(mode==3)check(buffSeen&&Math.abs(p.getAttributeValue(Attributes.MOVEMENT_SPEED)-move)<.001&&Math.abs(p.getAttributeValue(Attributes.ATTACK_SPEED)-attack)<.001,"epoch buff cleanup failed");
            if(mode==5||mode==6){check(p.position().distanceToSqr(anchor)<.65,"rewind failed "+mode+" current "+p.position()+" historic "+anchor);if(mode==5)check(p.getHealth()>=pastHp-.1,"reversal health not restored "+p.getHealth());}
            check(uses()==beforeUses+1&&!DivineAscendantSystem.cast(p,mode),"cooldown duplicate accepted "+mode);
            pass(DivineAscendantSystem.NAMES[0][mode]+" actual target HP "+hp+" -> "+hp()+", position "+p.position()+", cooldown denied");
            if(++mode<10){state=1;wait=6;return;}
            anchor=new Vec3(.5,110,-9.5);pos(anchor);equip();state=6;wait=55;return;
        }
        if(state==6){
            if(wait-->0)return;
            pos(anchor.add(5,0,3));l.setBlock(BlockPos.containing(anchor),Blocks.OBSIDIAN.defaultBlockState(),3);
            state=7;wait=6;return;
        }
        if(state==7){
            if(wait-->0)return;
            check(DivineAscendantSystem.cast(p,6),"blocked-step cast fixture");
            start=p.position();state=8;wait=30;return;
        }
        if(state==8){
            if(wait-->0)return;check(p.position().distanceToSqr(start)<.6,"unsafe teleport into occupied anchor");
            l.setBlock(BlockPos.containing(anchor),Blocks.AIR.defaultBlockState(),3);pass("unsafe Chrono Step destination denied");
            state=9;wait=55;return;
        }
        if(state==9){
            if(wait-->0)return;pos(new Vec3(.5,110,-6.5));move=p.getAttributeValue(Attributes.MOVEMENT_SPEED);
            check(DivineAscendantSystem.cast(p,3),"epoch interrupt fixture");state=10;wait=25;return;
        }
        if(state==10){
            if(wait-->0)return;check(p.getAttributeValue(Attributes.MOVEMENT_SPEED)>move+.04,"epoch interrupt buff missing");
            p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);state=11;wait=6;return;
        }
        if(state==11){
            if(wait-->0)return;check(!DivineAscendantSystem.active(p,0,3)&&Math.abs(p.getAttributeValue(Attributes.MOVEMENT_SPEED)-move)<.001,"swap interruption left active/buff");
            pass("swap interruption canceled active cast and restored attribute");
            System.out.println("ALPHA PASS aion-dedicated-weapon 10 real server spells, armor, projectile freeze, cooldown, history, no early damage, cancellation");
            state=99;s.halt(false);
        }
    }
}
