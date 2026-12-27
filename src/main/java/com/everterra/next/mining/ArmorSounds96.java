package com.everterra.next.mining;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

/** Brief non-musical feedback only on significant armor events. */
final class ArmorSounds96 {
    private static final String[] NAMES={"owl_guard","war_momentum","talaria_glide"};
    private static final SoundEvent[] EVENTS=new SoundEvent[3];
    static void register(){for(int i=0;i<NAMES.length;i++){var id=Identifier.fromNamespaceAndPath("everterra_next","armor."+NAMES[i]);EVENTS[i]=Registry.register(BuiltInRegistries.SOUND_EVENT,id,SoundEvent.createFixedRangeEvent(id,24));}}
    static void play(ServerPlayer p,int mode,float volume){if(mode>=0&&mode<EVENTS.length&&EVENTS[mode]!=null)p.level().playSound(null,p.blockPosition(),EVENTS[mode],SoundSource.PLAYERS,volume,1);}
}
