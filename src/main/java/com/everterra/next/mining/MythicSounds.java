package com.everterra.next.mining;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/** Original procedural Mythic sound events, registered once with AionSounds.
 * All play calls are authoritative and positioned at actual cast or impact.
 * No periodic client playback or per-damage-sample audio. */
public final class MythicSounds {
    public static final String[] AION={"decay","lock","paradox","epoch","end_ages","reversal","step","future","recurrence","zero"};
    public static final String[] APEIRON={"astral_rupture","primordial_disorder","event_horizon","cosmic_unmaking","world_seam","primordial_genesis","chaos_sea","law_dissolution","causality_break","probability_collapse","primordial_convergence","before_existence"};
    private static final Set<Integer> LOCKS=Set.of(0,1,4,5,8,9,11);
    private static final Map<String,SoundEvent> EVENTS=new HashMap<>();
    private static final Map<String,AtomicLong> PLAYED=new ConcurrentHashMap<>();
    private MythicSounds(){}
    private static void add(String key,float distance){
        var id=Identifier.fromNamespaceAndPath("everterra_next",key);
        EVENTS.put(key,Registry.register(BuiltInRegistries.SOUND_EVENT,id,SoundEvent.createFixedRangeEvent(id,distance)));
    }
    public static void register(){
        for(int m=0;m<AION.length;m++)for(String phase:new String[]{"release","after"})add("aion."+AION[m]+"."+phase,m==4||m==9?56:40);
        for(int m=0;m<APEIRON.length;m++){
            for(String phase:new String[]{"cast","release","impact","after"})add("apeiron."+APEIRON[m]+"."+phase,m>=10?64:46);
            if(LOCKS.contains(m))add("apeiron."+APEIRON[m]+".lock",36);
        }
        add("aion.cancel",28);add("apeiron.cancel",32);add("aion.basic.impact",24);add("apeiron.basic.cast",26);add("apeiron.basic.impact",30);
    }
    public static int registered(){return EVENTS.size();}
    public static long played(String key){var n=PLAYED.get(key);return n==null?0:n.get();}
    public static boolean has(String key){return EVENTS.containsKey(key);}
    private static void play(ServerLevel l,Vec3 at,String key,float volume){
        if(at==null||!Double.isFinite(at.x)||!Double.isFinite(at.y)||!Double.isFinite(at.z)||!Float.isFinite(volume)||volume<=0||!l.hasChunkAt(BlockPos.containing(at)))return;
        SoundEvent event=EVENTS.get(key);if(event==null)return;
        l.playSound(null,at.x,at.y,at.z,event,SoundSource.PLAYERS,Math.clamp(volume,0,1.5f),1f);
        PLAYED.computeIfAbsent(key,k->new AtomicLong()).incrementAndGet();
    }
    public static void phase(ServerLevel l,Vec3 at,int kind,int mode,String phase,float volume){
        String[] names=kind==0?AION:kind==1?APEIRON:null;
        if(names==null||mode<0||mode>=names.length)return;
        play(l,at,(kind==0?"aion.":"apeiron.")+names[mode]+"."+phase,volume);
    }
    public static void cancel(ServerLevel l,Vec3 at,int kind){if(kind==0||kind==1)play(l,at,kind==0?"aion.cancel":"apeiron.cancel",.72f);}
    public static void basic(ServerLevel l,Vec3 at,int kind,boolean impact,float volume){if(kind==0||kind==1)play(l,at,(kind==0?"aion.":"apeiron.")+"basic."+(impact?"impact":"cast"),volume);}
}