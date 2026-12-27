package com.everterra.next.mining;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/** Original procedural, non-musical Aion cast/impact cues.
 * Existing twenty clips remain intact. Additional Mythic sounds register here. */
public final class AionSounds {
    private static final String[] NAMES={"decay","lock","paradox","epoch","end_ages","reversal","step","future","recurrence","zero"};
    private static final SoundEvent[][] EVENTS=new SoundEvent[10][2];
    private static final java.util.concurrent.atomic.AtomicLongArray PLAYED=new java.util.concurrent.atomic.AtomicLongArray(20);
    private AionSounds(){}
    public static void register(){
        for(int i=0;i<NAMES.length;i++)for(int phase=0;phase<2;phase++){
            var id=Identifier.fromNamespaceAndPath("everterra_next","aion."+NAMES[i]+"."+(phase==0?"cast":"impact"));
            EVENTS[i][phase]=Registry.register(BuiltInRegistries.SOUND_EVENT,id,SoundEvent.createFixedRangeEvent(id,i==4||i==9?56:36));
        }
        MythicSounds.register();
    }
    public static long played(int mode,boolean impact){return mode<0||mode>=EVENTS.length?0:PLAYED.get(mode*2+(impact?1:0));}
    public static void play(ServerLevel l,Vec3 at,int mode,boolean impact,float volume){
        if(mode<0||mode>=EVENTS.length||at==null||!Float.isFinite(volume)||!l.hasChunkAt(BlockPos.containing(at)))return;
        SoundEvent event=EVENTS[mode][impact?1:0];if(event==null)return;
        l.playSound(null,at.x,at.y,at.z,event,SoundSource.PLAYERS,Math.clamp(volume,0,1.8f),1.0f);
        PLAYED.incrementAndGet(mode*2+(impact?1:0));
    }
}