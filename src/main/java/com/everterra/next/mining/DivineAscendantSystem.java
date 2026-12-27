package com.everterra.next.mining;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import java.util.*;

/** Shared server-authoritative timeline for Aion and Apeiron. One active cast, persistent per-player cooldowns,
 * no kills or resource gate, bounded reversible state, no untrusted input target/health. */
public final class DivineAscendantSystem {
    private DivineAscendantSystem(){}
    public static final String[][] NAMES={
        {"Moment of Decay","Temporal Lock","Temporal Paradox","Epoch Acceleration","End of Ages","Temporal Reversal","Chrono Step","Future Severance","Eternal Recurrence","Absolute Time Zero"},
        {"Astral Rupture","Primordial Disorder","Event Horizon","Cosmic Unmaking","World Seam","Primordial Genesis","Chaos Sea","Law Dissolution","Causality Break","Probability Collapse","Primordial Convergence","Before Existence"}};
    public static final int[][] DURATION={{110,120,125,160,200,90,60,100,140,240},{126,140,128,170,180,116,150,120,112,126,182,260}};
    public static final int[][] RELEASE={{18,20,15,14,32,22,14,24,18,34},{14,16,20,24,26,18,20,16,18,26,32,38}};
    public static final int[][] RADIUS={{8,12,10,7,24,5,4,10,12,28},{22,20,16,16,18,16,22,18,18,18,24,34}};
    public static final int[][] COOLDOWN={{240,500,360,700,1800,700,160,400,800,2400},{300,400,500,700,900,400,700,600,500,500,1000,2400}};
    private static final List<List<AttachmentType<Long>>> READY=new ArrayList<>();
    private static final Map<ServerPlayer,Cast> CASTS=new WeakHashMap<>();
    private static final Map<ServerPlayer,History> HISTORY=new WeakHashMap<>();
    private static final Map<ServerPlayer,Power> POWER=new WeakHashMap<>();
    private static long serial;
    public record Snapshot(Vec3 pos,Vec3 motion,float hp,long tick){}
    private static final class History {final ServerLevel level;final ArrayDeque<Snapshot> past=new ArrayDeque<>();History(ServerLevel l){level=l;}}
    private static final class Power {int[] meter={0,0},last={-1,-1}; long[] lastGain={0,0};}
    private static final class Cast {
        final ServerLevel level;final ItemStack item;final int slot,kind,mode; final long begin,expires,id;
        final float power;final Vec3 origin;Vec3 soundCenter;boolean accepted;long lastImpactSound=-100000,lastLockSound=-100000;final ArrayList<Runnable> cleanup=new ArrayList<>();
        Cast(ServerPlayer p,int k,int m,long tick,float power){level=p.level();item=p.getMainHandItem();slot=p.getInventory().getSelectedSlot();kind=k;mode=m;begin=tick;expires=tick+DURATION[k][m];id=++serial;this.power=power;origin=p.position();soundCenter=origin;}
    }
    public record Input(int mode) implements CustomPacketPayload{
        public static final Type<Input> TYPE=new Type<>(Identifier.fromNamespaceAndPath("everterra_next","ascendant_weapon_input_v1"));
        public static final StreamCodec<FriendlyByteBuf,Input> CODEC=new StreamCodec<>(){
            public Input decode(FriendlyByteBuf b){return new Input(b.readVarInt());}
            public void encode(FriendlyByteBuf b,Input p){b.writeVarInt(p.mode);}
        };
        public Type<Input> type(){return TYPE;}
    }
    public record Meter(int kind,int charge,int[] cooldowns,int activeMode,int activeRemaining) implements CustomPacketPayload{
        public static final Type<Meter> TYPE=new Type<>(Identifier.fromNamespaceAndPath("everterra_next","ascendant_weapon_meter_v1"));
        public static final StreamCodec<FriendlyByteBuf,Meter> CODEC=new StreamCodec<>(){
            public Meter decode(FriendlyByteBuf b){int kind=b.readVarInt(),charge=b.readVarInt(),n=b.readVarInt();if(n<0||n>12)throw new IllegalArgumentException("invalid meter");int[] cds=new int[n];for(int i=0;i<n;i++)cds[i]=b.readVarInt();return new Meter(kind,charge,cds,b.readVarInt(),b.readVarInt());}
            public void encode(FriendlyByteBuf b,Meter p){b.writeVarInt(p.kind);b.writeVarInt(p.charge);b.writeVarInt(p.cooldowns.length);for(int x:p.cooldowns)b.writeVarInt(x);b.writeVarInt(p.activeMode);b.writeVarInt(p.activeRemaining);}
        };
        public Type<Meter> type(){return TYPE;}
    }
    public static void register(){
        for(int k=0;k<NAMES.length;k++){List<AttachmentType<Long>> row=new ArrayList<>();for(int m=0;m<NAMES[k].length;m++)
            row.add(AttachmentRegistry.createPersistent(Identifier.fromNamespaceAndPath("everterra_next","ascendant_ready_"+k+"_"+m),Codec.LONG));READY.add(List.copyOf(row));}
        PayloadTypeRegistry.serverboundPlay().register(Input.TYPE,Input.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Meter.TYPE,Meter.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Input.TYPE,(msg,ctx)->{if(LegendaryReforged94.handles(OlympianWeapons.kind(ctx.player().getMainHandItem())))LegendaryReforged94.cast(ctx.player(),msg.mode);else cast(ctx.player(),msg.mode);});
        ServerTickEvents.END_SERVER_TICK.register(DivineAscendantSystem::tick);
    }
    private static long now(ServerPlayer p){return p.level().getServer().overworld().getGameTime();}
    public static boolean cast(ServerPlayer p,int mode){
        int kind=OlympianWeapons.kind(p.getMainHandItem());
        if(kind<0||kind>1||mode<0||mode>=NAMES[kind].length||p.isSpectator()||!p.isAlive())return false;
        long tick=now(p);Cast previous=CASTS.get(p);
        if(previous!=null){if(active(p,previous.kind,previous.mode)){p.sendOverlayMessage(Component.literal("Current divine manifestation is still active."));return false;}finish(p,previous);}
        var timer=READY.get(kind).get(mode);long remaining=p.getAttachedOrElse(timer,0L)-tick;
        if(remaining>0){p.sendOverlayMessage(Component.literal(NAMES[kind][mode]+" recharges in "+((remaining+19)/20)+"s"));return false;}
        Power power=POWER.computeIfAbsent(p,k->new Power());float factor=1+Math.min(.25f,power.meter[kind]*.0025f);
        Cast c=new Cast(p,kind,mode,tick,factor);CASTS.put(p,c);
        boolean accepted;
        try{accepted=kind==0?AionAbilities.cast(c.level,p,mode):ApeironAbilities.cast(c.level,p,mode);}
        catch(RuntimeException ex){finish(p,c);throw ex;}
        if(!accepted){finish(p,c);return false;}
        c.accepted=true;
        if(kind==0)AionSounds.play(c.level,p.position(),mode,false,.85f);
        else MythicSounds.phase(c.level,p.position(),kind,mode,"cast",mode>=10?1.12f:.94f);
        // Actual manifestation release; the director's normal scheduling
        // rejects stale, cancelled or equipment-switched casts.
        schedule(c.level,p,kind,mode,RELEASE[kind][mode],()->MythicSounds.phase(c.level,kind==0&&mode==3?p.position():c.soundCenter,kind,mode,"release",kind==1&&mode>=10?1.05f:.90f));
        p.setAttached(timer,tick+COOLDOWN[kind][mode]);
        if(!p.isCreative())c.item.hurtAndBreak(1,p,InteractionHand.MAIN_HAND);
        p.awardStat(Stats.ITEM_USED.get(c.item.getItem()));
        if(power.last[kind]!=mode)gain(p,kind,mode>=5?16:12);else gain(p,kind,4);power.last[kind]=mode;
        OlympianCastPosePayload.send(p,kind,mode,DURATION[kind][mode],RELEASE[kind][mode]);
        p.sendOverlayMessage(Component.literal(NAMES[kind][mode]+" | "+(kind==0?"Temporal Charge":"Primordial Instability")+" "+power.meter[kind]+"/100"));
        return true;
    }
    public static boolean active(ServerPlayer p,int kind,int mode){
        Cast c=CASTS.get(p);return c!=null&&c.kind==kind&&c.mode==mode&&p.isAlive()&&!p.isRemoved()&&!p.isSpectator()&&p.level()==c.level
            &&p.getInventory().getSelectedSlot()==c.slot&&p.getMainHandItem()==c.item&&!c.item.isEmpty()&&now(p)<c.expires;
    }
    public static void schedule(ServerLevel l,ServerPlayer p,int kind,int mode,int delay,Runnable action){
        Cast c=CASTS.get(p);if(c==null||c.level!=l||c.kind!=kind||c.mode!=mode)return;
        OlympianAbilities.schedule(l,delay,()->{if(CASTS.get(p)==c&&active(p,kind,mode))action.run();});
    }
    public static void onCleanup(ServerPlayer p,Runnable action){Cast c=CASTS.get(p);if(c!=null&&c.cleanup.size()<64)c.cleanup.add(action);}
    private static void finish(ServerPlayer p,Cast c){
        if(CASTS.get(p)!=c)return;CASTS.remove(p);
        if(c.accepted&&p.isAlive()&&!p.isRemoved()&&p.level()==c.level){
            if(now(p)>=c.expires)MythicSounds.phase(c.level,c.kind==0&&c.mode==3?p.position():c.soundCenter,c.kind,c.mode,"after",.72f);
            else MythicSounds.cancel(c.level,p.position(),c.kind);
        }
        for(Runnable action:c.cleanup)try{action.run();}catch(RuntimeException ignored){}
        OlympianSpellVisualPayload.send(c.level,p,c.kind,96,c.origin,new Vec3(0,0,1),.25f,1);
    }
    public static void visual(ServerLevel l,ServerPlayer p,int kind,int mode,int stage,Vec3 center,Vec3 direction,float radius,int duration){
        if(!active(p,kind,mode)||!l.hasChunkAt(BlockPos.containing(center)))return;
        int style=(kind==0?40:60)+mode+(stage==1?(kind==0?10:12):stage==2?(kind==0?0:24):0);
        OlympianSpellVisualPayload.send(l,p,kind,style,center,direction,radius,duration);
        var c=CASTS.get(p);if(c==null)return;
        if(stage==0)c.soundCenter=center;
        if(!c.accepted)return;
        long n=now(p);
        // One spatial sound at each genuine impact phase, never one per mob.
        // Aion's two teleport visual endpoints share an impact, played at arrival.
        if(stage==1&&n-c.lastImpactSound>=(kind==1&&mode==0?8:12)){
            if(kind==0&&(mode==5||mode==6)&&center.distanceToSqr(p.position())>.8)return;
            c.lastImpactSound=n;
            if(kind==0){if(mode==5||mode==6)c.soundCenter=center;AionSounds.play(l,center,mode,true,1.15f);}
            else MythicSounds.phase(l,center,kind,mode,"impact",mode>=10?1.30f:1.13f);
        }else if(kind==1&&stage==2&&n-c.lastLockSound>=9){
            c.lastLockSound=n;MythicSounds.phase(l,center,kind,mode,"lock",.78f);
        }
    }
    public static List<LivingEntity> targets(ServerLevel l,ServerPlayer p,Vec3 at,double radius){
        double r=Math.clamp(radius,.2,38),rr=r*r;
        return l.getEntitiesOfClass(LivingEntity.class,new AABB(at.add(-r,-r,-r),at.add(r,r,r)),e->OlympianAbilities.valid(p,e)&&e.position().distanceToSqr(at)<=rr&&l.hasChunkAt(e.blockPosition())&&clear(l,p,at.add(0,.6,0),e.getBoundingBox().getCenter()))
            .stream().sorted(Comparator.comparingDouble(e->e.position().distanceToSqr(at))).limit(32).toList();
    }
    public static boolean clear(ServerLevel l,ServerPlayer p,Vec3 a,Vec3 b){if(!l.hasChunkAt(BlockPos.containing(a))||!l.hasChunkAt(BlockPos.containing(b)))return false;return l.clip(new ClipContext(a,b,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p)).getType()==HitResult.Type.MISS;}
    public static void damage(ServerLevel l,ServerPlayer p,LivingEntity e,float amount){
        Cast c=CASTS.get(p);if(c==null||!active(p,c.kind,c.mode)||l!=c.level||!OlympianAbilities.valid(p,e)||!Float.isFinite(amount)||amount<=0)return;
        float applied=Math.min(64,amount*c.power);if(e.hurtServer(l,l.damageSources().indirectMagic(p,p),applied)){gain(p,c.kind,1);if(c.kind==0&&c.mode!=8)AionAbilities.recordImpact(p,e,applied,c.mode);}
    }
    public static boolean safeMove(ServerLevel l,ServerPlayer p,Vec3 at){
        if(p.level()!=l||!Double.isFinite(at.x)||!Double.isFinite(at.y)||!Double.isFinite(at.z)||p.position().distanceToSqr(at)>32*32)return false;
        BlockPos pos=BlockPos.containing(at);
        if(!l.hasChunkAt(pos)||!l.getWorldBorder().isWithinBounds(pos)||!l.noCollision(p,p.getBoundingBox().move(at.subtract(p.position()))))return false;
        if(!l.getBlockState(pos.below()).isFaceSturdy(l,pos.below(),net.minecraft.core.Direction.UP)&&!p.getAbilities().flying&&!l.getFluidState(pos).is(net.minecraft.tags.FluidTags.WATER))return false;
        boolean ok=p.teleportTo(l,at.x,at.y,at.z,Set.of(),p.getYRot(),p.getXRot(),false);if(ok)p.resetFallDistance();return ok;
    }
    public static Snapshot historical(ServerPlayer p,int ticks){
        History h=HISTORY.get(p);if(h==null||h.level!=p.level()||ticks<1||ticks>120)return null;
        long wanted=now(p)-ticks;Snapshot best=null;
        for(Snapshot s:h.past)if(s.tick<=wanted&&(best==null||s.tick>best.tick))best=s;
        return best;
    }
    public static void accelerateCooldowns(ServerPlayer p,int ticks){long t=now(p);for(int i=0;i<NAMES[0].length;i++){if(i==3||i==4||i==9)continue;var timer=READY.get(0).get(i);long ready=p.getAttachedOrElse(timer,0L);if(ready>t)p.setAttached(timer,Math.max(t,ready-Math.clamp(ticks,0,40)));}}
    public static void onMelee(ServerPlayer p,int kind){if(kind==0||kind==1)gain(p,kind,3);}
    private static void gain(ServerPlayer p,int kind,int amount){Power q=POWER.computeIfAbsent(p,k->new Power());q.meter[kind]=Math.min(100,q.meter[kind]+Math.max(0,amount));q.lastGain[kind]=now(p);}
    private static void tick(MinecraftServer server){
        Set<ServerPlayer> live=new HashSet<>(server.getPlayerList().getPlayers());
        for(var entry:new ArrayList<>(CASTS.entrySet()))if(!live.contains(entry.getKey())||!active(entry.getKey(),entry.getValue().kind,entry.getValue().mode))finish(entry.getKey(),entry.getValue());
        HISTORY.keySet().removeIf(p->!live.contains(p)||!p.isAlive());POWER.keySet().removeIf(p->!live.contains(p)||!p.isAlive());
        for(ServerPlayer p:live){
            if(!p.isAlive()||p.isSpectator())continue;
            long t=now(p);int kind=OlympianWeapons.kind(p.getMainHandItem());
            if(kind==0&&t%2==0){History h=HISTORY.get(p);if(h==null||h.level!=p.level()){h=new History(p.level());HISTORY.put(p,h);}
                if(p.onGround()&&p.level().noCollision(p,p.getBoundingBox()))h.past.add(new Snapshot(p.position(),p.getDeltaMovement(),p.getHealth(),t));while(!h.past.isEmpty()&&h.past.getFirst().tick<t-124)h.past.removeFirst();while(h.past.size()>65)h.past.removeFirst();}
            Power q=POWER.get(p);if(q!=null&&t%20==0)for(int k=0;k<2;k++)if(t-q.lastGain[k]>200)q.meter[k]=Math.max(0,q.meter[k]-2);
            if(kind>=0&&kind<2&&t%10==0&&ServerPlayNetworking.canSend(p,Meter.TYPE)){int[] cd=new int[NAMES[kind].length];for(int i=0;i<cd.length;i++)cd[i]=(int)Math.clamp(p.getAttachedOrElse(READY.get(kind).get(i),0L)-t,0,COOLDOWN[kind][i]);Cast active=CASTS.get(p);ServerPlayNetworking.send(p,new Meter(kind,q==null?0:q.meter[kind],cd,active==null?-1:active.mode,active==null?0:(int)Math.max(0,active.expires-t)));}
        }
    }
}
