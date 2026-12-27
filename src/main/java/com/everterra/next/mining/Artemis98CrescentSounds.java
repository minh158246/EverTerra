package com.everterra.next.mining;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
public final class Artemis98CrescentSounds {
    private static final String[] N={"draw","release","split","impact","flight"};
    private static final SoundEvent[] S=new SoundEvent[5];
    public static void register(){for(int i=0;i<N.length;i++){var id=Identifier.fromNamespaceAndPath("everterra_next","artemis.crescent."+N[i]);S[i]=Registry.register(BuiltInRegistries.SOUND_EVENT,id,SoundEvent.createFixedRangeEvent(id,48));}}
    public static void play(ServerLevel l,Vec3 pos,int i,float vol){if(S[i]!=null)l.playSound(null,pos.x,pos.y,pos.z,S[i],SoundSource.PLAYERS,vol,1);}
}