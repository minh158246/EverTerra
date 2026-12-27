package com.everterra.next.mining;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;
import java.nio.file.*;
import java.io.*;
import java.util.*;

/** Artemis resources are awarded only by confirmed native arrow damage or marked hostile kills.
 * No pre-hit grant, no passive animals, and no duplicate reward per projectile. */
public final class Artemis98Passive {
    public static final String FULL="everterra_artemis_full",PERFECT="everterra_artemis_perfect",AWARDED="everterra_artemis_focus_awarded";
    private static final Map<ServerPlayer,State> STATES=new WeakHashMap<>();
    private static final Map<AbstractArrow,Shot> SHOTS=new WeakHashMap<>();
    private static final class State{
        int focus;long expiry;final LinkedHashMap<UUID,Mark> marks=new LinkedHashMap<>();
        net.minecraft.resources.ResourceKey<Level> level;
    }
    private record Mark(long expires){}
    private record Shot(Vec3 origin,int focus,int phase,boolean full,boolean perfect){}
    private static final Properties CFG=new Properties();
    private static long gained,perfectHits,longHits,markedKills;
    private Artemis98Passive(){}
    private static double number(String key,double fallback,double lo,double hi){
        try{return Math.clamp(Double.parseDouble(CFG.getProperty(key,Double.toString(fallback))),lo,hi);}catch(Exception e){return fallback;}
    }
    public static int maxFocus(){return 5;}
    public static int window(){return (int)number("perfect_window_ticks",5,2,10);}
    public static double focusDamage(){return number("focus_damage_per_stack",.04,0,.08);}
    public static double focusSpeed(){return number("focus_projectile_speed_per_stack",.05,0,.09);}
    public static double focusDraw(){return number("focus_draw_speed_per_stack",.03,0,.09);}
    public static double perfectDamage(){return number("perfect_damage_bonus",.25,0,.60);}
    public static double perfectVelocity(){return number("perfect_velocity_bonus",.20,0,.45);}
    public static double markedAbilityBonus(){return number("mark_ability_damage_bonus",.12,0,.30);}
    public static int markTicks(){return (int)number("mark_ticks",240,20,600);}
    public static long gainCount(){return gained;}
    public static long perfectHitCount(){return perfectHits;}
    public static long longHitCount(){return longHits;}
    public static long markedKillCount(){return markedKills;}
    public static void register(){
        Path cfg=FabricLoader.getInstance().getConfigDir().resolve("everterra-artemis98.properties");
        try{
            if(Files.exists(cfg)){try(var r=Files.newBufferedReader(cfg)){CFG.load(r);}}
            else{CFG.setProperty("perfect_window_ticks","5");CFG.setProperty("focus_damage_per_stack","0.04");CFG.setProperty("focus_projectile_speed_per_stack","0.05");CFG.setProperty("focus_draw_speed_per_stack","0.03");CFG.setProperty("perfect_damage_bonus","0.25");CFG.setProperty("perfect_velocity_bonus","0.20");CFG.setProperty("mark_ability_damage_bonus","0.12");CFG.setProperty("mark_ticks","240");CFG.setProperty("focus_hold_ticks","600");CFG.setProperty("focus_decay_interval","100");CFG.setProperty("long_range_blocks","24");try(var w=Files.newBufferedWriter(cfg)){CFG.store(w,"EverTerra Eternal Moonhunt gameplay configuration");}}
        }catch(IOException ignored){}
        ServerTickEvents.END_LEVEL_TICK.register(l->{
            for(ServerPlayer p:l.players()){
                State s=STATES.get(p);if(s==null)continue;
                if(!p.isAlive()||p.isSpectator()){STATES.remove(p);continue;}
                levelCheck(p,s);
                long t=l.getGameTime();
                if(s.focus>0&&t>=s.expiry){s.focus--;s.expiry=t+(long)number("focus_decay_interval",100,20,600);}
                s.marks.entrySet().removeIf(e->e.getValue().expires<=t);
            }
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((victim,source)->{
            if(!(source.getEntity() instanceof ServerPlayer p)||!isHostileType(p,victim)||!marked(p,victim))return;
            var st=STATES.get(p);if(st!=null)st.marks.remove(victim.getUUID());
            if(source.getDirectEntity() instanceof AbstractArrow a&&Moonhunter96.isMoonhunter(a)){
                if(a.entityTags().contains(AWARDED))return;
                a.addTag(AWARDED);
            }
            addFocus(p);markedKills++;
        });
    }
    private static boolean isHostileType(ServerPlayer p,LivingEntity t){
        return t!=p&&!p.isAlliedTo(t)&&!t.isAlliedTo(p)&&(t instanceof Enemy||t instanceof Mob m&&m.getTarget()==p);
    }
    public static boolean hostile(ServerPlayer p,LivingEntity t){return isHostileType(p,t)&&OlympianAbilities.valid(p,t);}
    private static void levelCheck(ServerPlayer p,State s){if(!p.level().dimension().equals(s.level)){s.level=p.level().dimension();s.marks.clear();}}
    private static State state(ServerPlayer p){State s=STATES.computeIfAbsent(p,k->new State());levelCheck(p,s);return s;}
    public static int focus(ServerPlayer p){return state(p).focus;}
    public static int markCount(ServerPlayer p){return state(p).marks.size();}
    public static boolean full(ServerPlayer p){return focus(p)>=5;}
    public static boolean consume(ServerPlayer p){State s=state(p);if(s.focus<5)return false;s.focus=0;s.expiry=0;return true;}
    private static void addFocus(ServerPlayer p){
        State s=state(p);s.focus=Math.min(5,s.focus+1);s.expiry=p.level().getGameTime()+(long)number("focus_hold_ticks",600,100,2400);gained++;
        p.sendOverlayMessage(Component.literal("Lunar Focus "+s.focus+"/5").withStyle(ChatFormatting.AQUA));
    }
    // Minecraft's ordinary lunar cycle; custom dimensions without a visible moon have no extra bonus.
    public static int phase(ServerPlayer p){
        if(!p.level().dimension().equals(Level.OVERWORLD))return -1;
        return Math.floorMod((int)Math.floorDiv(p.level().getOverworldClockTime(),24000L),8);
    }
    private static boolean waxing(int phase){return phase>=5&&phase<=7;}
    private static boolean waning(int phase){return phase>=1&&phase<=3;}
    public static double drawFactor(ServerPlayer p){int ph=phase(p);return 1+focus(p)*focusDraw()+(ph==0?.10:waxing(ph)?.05:0);}
    public static double velocityFactor(ServerPlayer p,boolean perfect){return (1+focus(p)*focusSpeed()+(waning(phase(p))?.05:0))*(perfect?1+perfectVelocity():1);}
    public static void track(AbstractArrow a,ServerPlayer p,boolean full,boolean perfect){
        if(full)a.addTag(FULL);if(perfect)a.addTag(PERFECT);
        SHOTS.put(a,new Shot(p.getEyePosition(),focus(p),phase(p),full,perfect));
    }
    public static double arrowMultiplier(AbstractArrow a,ServerPlayer p){
        Shot s=SHOTS.get(a);
        if(s==null)return a.entityTags().contains(PERFECT)?1+perfectDamage():1;
        return (1+s.focus*focusDamage())*(s.phase==0?1.10:1)*(s.perfect?1+perfectDamage():1);
    }
    public static boolean marked(ServerPlayer p,LivingEntity t){Mark m=state(p).marks.get(t.getUUID());return t.level()==p.level()&&m!=null&&m.expires>p.level().getGameTime();}
    public static void mark(ServerPlayer p,LivingEntity t){
        if(!hostile(p,t)||t.level()!=p.level()||!(p.level() instanceof ServerLevel l))return;
        State s=state(p);s.marks.remove(t.getUUID());while(s.marks.size()>=6)s.marks.remove(s.marks.keySet().iterator().next());
        s.marks.put(t.getUUID(),new Mark(l.getGameTime()+markTicks()));
        Moonhunter98Payload.send(l,p,1,t.getId(),t.position().add(0,t.getBbHeight()*.65,0),t.position().subtract(p.position()),1,markTicks());
    }
    public static void onArrowHit(ServerPlayer p,LivingEntity target,AbstractArrow a){
        if(!isHostileType(p,target)||!(p.level() instanceof ServerLevel l)||target.level()!=p.level())return;
        Shot s=SHOTS.get(a);boolean full=a.entityTags().contains(FULL),perfect=a.entityTags().contains(PERFECT);
        if(full&&target.isAlive())mark(p,target);
        boolean distant=full&&s!=null&&s.origin.distanceTo(target.position())>=number("long_range_blocks",24,12,64);
        if(perfect)perfectHits++;
        if(distant)longHits++;
        if((perfect||distant)&&!a.entityTags().contains(AWARDED)){a.addTag(AWARDED);addFocus(p);}
        if(perfect){Moonhunter98Payload.send(l,p,2,target.getId(),target.position().add(0,target.getBbHeight()*.65,0),a.getDeltaMovement().normalize(),1,16);Moonhunter96Sounds.play(l,target.position(),2,.65f);}
        else if(full)Moonhunter96Sounds.play(l,target.position(),1,.40f);
    }
}