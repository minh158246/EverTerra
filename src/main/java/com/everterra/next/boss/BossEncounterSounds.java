package com.everterra.next.boss;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;

/**
 * Preview92 encounter-specific original SFX. All playback decisions remain on
 * the server tick that already owns the cast, lock, impact and encounter
 * lifecycle. No client-side duplicate player, pitch-shifted generic cue or
 * ambient music changes. Temporal Collapse's original five events are separate.
 */
public final class BossEncounterSounds {
    private BossEncounterSounds(){}
    private static final String[] CHRONOS={null,"clockwork_judgment","hourglass_cataclysm","reversal_domain","broken_timeline","cosmic_time_rift","absolute_time_zero","age_erasure","infinite_loop","chrono_eclipse"};
    private static final String[] CHAOS={"primordial_genesis","celestial_ruin","unstable_creation","primordial_pulse","eightfold_chaos","genesis_cataclysm","reality_fracture","abyssal_singularity","dimensional_inversion","spatial_cataclysm","mirror_of_possibilities","world_devourer","chaos_sea","law_dissolution","causality_break","probability_collapse","entropy_storm","formless_incarnation","return_to_origin","void_bloom","primordial_convergence","annihilation_of_laws","rebirth_of_cosmos","before_existence"};
    private static final String[] LIFE={"offering","awakening_0","awakening_1","awakening_2","awakening_3","phase_2","phase_3","phase_4","stagger","hurt","death","movement","shift_depart","shift_arrive"};
    private static final String[] STAGES={"cast","impact","after"};
    private static final Map<String,SoundEvent> EVENTS=new HashMap<>();
    private static final Map<String,LongAdder> PLAYS=new ConcurrentHashMap<>();
    private static String family(boolean chaos){return "boss.encounter."+(chaos?"chaos":"chronos")+".";}
    private static boolean lock(boolean chaos,int index){return chaos?ChaosOriginLaw.get(index).locked()>0:index==1;}
    /** Pure address/range inventory for data pack and harness verification. */
    public static Map<String,Integer> inventory(){
        Map<String,Integer> out=new LinkedHashMap<>();
        for(boolean chaos:new boolean[]{false,true}){
            String[] ids=chaos?CHAOS:CHRONOS;
            for(int i=0;i<ids.length;i++)if(ids[i]!=null){
                String head=family(chaos)+ids[i]+".";
                out.put(head+"cast",72);out.put(head+"impact",88);out.put(head+"after",60);
                if(lock(chaos,i))out.put(head+"lock",56);
            }
            for(String name:LIFE){
                int range=name.equals("death")||name.startsWith("phase")?88:name.startsWith("awakening")||name.equals("offering")?76:name.startsWith("shift")?64:44;
                out.put(family(chaos)+name,range);
            }
        }
        return Collections.unmodifiableMap(out);
    }
    public static void register(){
        if(!EVENTS.isEmpty())return;
        inventory().forEach((name,range)->{
            Identifier key=Identifier.fromNamespaceAndPath("everterra_next",name);
            EVENTS.put(name,Registry.register(BuiltInRegistries.SOUND_EVENT,key,SoundEvent.createFixedRangeEvent(key,range)));
        });
    }
    public static String skillKey(boolean chaos,int index,String cue){
        String[] ids=chaos?CHAOS:CHRONOS;
        if(index<0||index>=ids.length||ids[index]==null)return null;
        if(cue.equals("lock")&&!lock(chaos,index))return null;
        if(!cue.equals("lock")&&!List.of(STAGES).contains(cue))return null;
        return family(chaos)+ids[index]+"."+cue;
    }
    /** Count of authoritative server sound requests, not captured client audio. */
    public static long playCount(boolean chaos,int index,String stage){return count(skillKey(chaos,index,stage));}
    public static long lifeCount(boolean chaos,String stage){return count(family(chaos)+stage);}
    private static long count(String name){if(name==null)return 0;LongAdder v=PLAYS.get(name);return v==null?0:v.sum();}
    static void skill(ServerLevel level,Vec3 where,boolean chaos,int index,String stage,float volume){
        play(level,where,skillKey(chaos,index,stage),volume);
    }
    static void life(ServerLevel level,Vec3 where,boolean chaos,String cue,float volume){
        play(level,where,family(chaos)+cue,volume);
    }
    private static void play(ServerLevel level,Vec3 where,String name,float volume){
        if(name==null||where==null||!Double.isFinite(where.x)||!Double.isFinite(where.y)||!Double.isFinite(where.z))return;
        SoundEvent event=EVENTS.get(name);
        if(event!=null){level.playSound(null,where.x,where.y,where.z,event,SoundSource.HOSTILE,volume,1f);
            PLAYS.computeIfAbsent(name,k->new LongAdder()).increment();
        }
    }
}
