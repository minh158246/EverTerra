package com.everterra.next.mining;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
public final class Moonhunter96Sounds{
    private static final SoundEvent[] EVENTS=new SoundEvent[5];
    private static final String[] NAMES={"loose","mark","pursuit","draw","full_draw"};
    public static void register(){for(int i=0;i<NAMES.length;i++){Identifier id=Identifier.fromNamespaceAndPath("everterra_next","moonhunter."+NAMES[i]);EVENTS[i]=Registry.register(BuiltInRegistries.SOUND_EVENT,id,SoundEvent.createFixedRangeEvent(id,24));}}
    public static void play(ServerLevel l,Vec3 p,int i,float volume){if(EVENTS[i]!=null)l.playSound(null,p.x,p.y,p.z,EVENTS[i],SoundSource.PLAYERS,volume,1f);}
}
