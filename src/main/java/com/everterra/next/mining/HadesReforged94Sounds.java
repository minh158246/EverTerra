package com.everterra.next.mining;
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
/** Hades' own original encounter sound map; aligned to real server stages. */
public final class HadesReforged94Sounds{
 private static final String[] IDS={"stygian_cleave","soul_chain","underworld_gate","styx_eruption","kings_sentence"};
 private static final List<String> CUES=List.of("cast","active","impact","after");
 private static final Map<String,SoundEvent> EVENTS=new HashMap<>();
 private static final Map<String,LongAdder> PLAYS=new ConcurrentHashMap<>();
 private HadesReforged94Sounds(){}
 public static String key(int mode,String cue){return mode>=0&&mode<IDS.length&&CUES.contains(cue)?"hades94."+IDS[mode]+"."+cue:null;}
 public static Map<String,Integer> inventory(){var out=new LinkedHashMap<String,Integer>();for(int i=0;i<IDS.length;i++)for(String stage:CUES)out.put(key(i,stage),stage.equals("impact")?72:stage.equals("cast")?56:48);return Collections.unmodifiableMap(out);}
 public static void register(){if(!EVENTS.isEmpty())return;inventory().forEach((name,range)->{var id=Identifier.fromNamespaceAndPath("everterra_next",name);EVENTS.put(name,Registry.register(BuiltInRegistries.SOUND_EVENT,id,SoundEvent.createFixedRangeEvent(id,range)));});}
 public static long playCount(int mode,String cue){String name=key(mode,cue);if(name==null)return 0;var n=PLAYS.get(name);return n==null?0:n.sum();}
 static void play(ServerLevel level,Vec3 at,int mode,String stage,float volume){String name=key(mode,stage);if(name==null)return;var event=EVENTS.get(name);if(event!=null){level.playSound(null,at.x,at.y,at.z,event,SoundSource.PLAYERS,volume,1f);PLAYS.computeIfAbsent(name,n->new LongAdder()).increment();}}
}
