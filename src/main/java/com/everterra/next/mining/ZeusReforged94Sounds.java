package com.everterra.next.mining;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import java.util.*;
import java.util.concurrent.atomic.AtomicLongArray;

/** Original non-musical thunder cues with fixed server broadcast distance. */
public final class ZeusReforged94Sounds{
    public static final String[] NAMES={"sky_verdict","thunderstep","storm_crown","heavenfall","olympian_judgment"};
    private static final String[][] PHASES={{"cast","impact","after"},{"cast","release","impact","after"},{"cast","arc","after"},{"cast","charge","impact","after"},{"cast","charge","impact","arc","after"}};
    private record Entry(SoundEvent event,int index){}
    private static final Map<String,Entry> EVENTS=new HashMap<>();
    private static final AtomicLongArray PLAYED=new AtomicLongArray(19);
    private ZeusReforged94Sounds(){}
    private static int distance(int mode,String phase){
        if(mode==1)return 36;if(mode==2)return phase.equals("arc")?44:38;if(mode==3)return 64;if(mode==4)return 80;return 52;
    }
    public static void register(){
        int i=0;for(int mode=0;mode<NAMES.length;mode++)for(String phase:PHASES[mode]){
            String key=NAMES[mode]+"."+phase;Identifier id=Identifier.fromNamespaceAndPath("everterra_next","zeus94."+key);
            EVENTS.put(key,new Entry(Registry.register(BuiltInRegistries.SOUND_EVENT,id,SoundEvent.createFixedRangeEvent(id,distance(mode,phase))),i++));
        }
    }
    public static long played(int mode,String phase){if(mode<0||mode>=5)return 0;var e=EVENTS.get(NAMES[mode]+"."+phase);return e==null?0:PLAYED.get(e.index);}
    public static void play(ServerLevel l,Vec3 p,int mode,String phase,float volume){
        if(mode<0||mode>=5||p==null||!Double.isFinite(p.lengthSqr())||!Float.isFinite(volume)||!l.hasChunkAt(BlockPos.containing(p)))return;
        Entry e=EVENTS.get(NAMES[mode]+"."+phase);if(e==null)return;l.playSound(null,p.x,p.y,p.z,e.event,SoundSource.PLAYERS,Math.clamp(volume,0,1.5f),1f);PLAYED.incrementAndGet(e.index);
    }
}