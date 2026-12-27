package com.everterra.next.mining;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

/** Original procedural non-musical combat cues, initiated only by accepted server actions. */
public final class LegendarySounds {
    private static final String[] NAMES={
        "zeus.shot.cast",
        "zeus.shot.impact",
        "zeus.thunderbolt.cast",
        "zeus.thunderbolt.release",
        "zeus.thunderbolt.impact",
        "zeus.celestial_storm.cast",
        "zeus.celestial_storm.strike",
        "zeus.celestial_storm.tail",
        "zeus.steam",
        "poseidon.aquifer_spear.cast",
        "poseidon.aquifer_spear.impact",
        "poseidon.thalassic_serpent.cast",
        "poseidon.thalassic_serpent.impact",
        "poseidon.ocean_breaker.cast",
        "poseidon.ocean_breaker.impact",
        "poseidon.ocean_breaker.backwash",
        "poseidon.leviathans_maw.cast",
        "poseidon.leviathans_maw.impact",
        "poseidon.earth_shaker.cast",
        "poseidon.earth_shaker.impact",
        "poseidon.earth_shaker_wrath.cast",
        "poseidon.earth_shaker_wrath.impact",
        "poseidon.earth_shaker_wrath.tail",
        "poseidon.brine_pulse.cast",
        "poseidon.brine_pulse.impact",
        "poseidon.current_pulse.cast",
        "poseidon.current_pulse.impact",
        "poseidon.tidal_grasp.cast",
        "poseidon.tidal_grasp.release",
        "poseidon.tidal_grasp.return",
        "poseidon.tidal_grasp.splash",
        "poseidon.condensed_brine.cast",
        "poseidon.condensed_brine.release",
        "poseidon.condensed_brine.return",
        "poseidon.condensed_brine.splash",
        "poseidon.call_the_waves.cast",
        "poseidon.call_the_waves.crest",
        "poseidon.call_the_waves.tail",
        "poseidon.river_current.cast",
        "poseidon.river_current.crest",
        "poseidon.river_current.tail",
        "poseidon.lake_current.cast",
        "poseidon.lake_current.crest",
        "poseidon.lake_current.tail",
        "poseidon.ocean_dominion.cast",
        "poseidon.ocean_dominion.crest",
        "poseidon.ocean_dominion.vortex",
        "poseidon.ocean_dominion.tail",
        "poseidon.trident_hit",
        "hades.bident_hit",
        "hades.soul_harvest.cast",
        "hades.soul_harvest.impact",
        "hades.tartarus_judgment.cast",
        "hades.tartarus_judgment.rift",
        "hades.tartarus_judgment.judgment",
        "hades.underworld_gate.open",
        "hades.underworld_gate.restore",
        "hades.underworld_gate.depart",
        "hades.underworld_gate.arrive",
        "hades.underworld_gate.return",
        "skybreaker.thunder_decree.cast",
        "skybreaker.thunder_decree.impact",
        "skybreaker.arc_thread.cast",
        "skybreaker.arc_thread.impact",
        "skybreaker.storm_mark.apply",
        "skybreaker.storm_mark.discharge"
    };
    // Same positional attenuation as each OGG definition, including distant spell endpoints.
    private static final int[] RANGE={
        24,24,24,24,64,64,24,64,24,24,24,44,44,64,64,64,
        44,44,24,44,64,64,64,24,24,24,24,44,24,44,24,44,
        24,24,24,64,64,64,44,44,24,44,44,44,64,64,64,64,
        24,24,44,44,64,64,64,44,44,24,44,44,44,24,24,24,
        24,24
    };
    private static final Map<String,SoundEvent> EVENTS=new HashMap<>();
    private record Steam(ServerLevel level,long tick){}
    private static final Map<ServerPlayer,Steam> LAST_STEAM=new WeakHashMap<>(),LAST_MARK=new WeakHashMap<>();
    private LegendarySounds(){}
    public static void register(){
        if(RANGE.length!=NAMES.length)throw new IllegalStateException("Legendary sound range manifest mismatch");
        for(int i=0;i<NAMES.length;i++){
            String name=NAMES[i];
            var id=Identifier.fromNamespaceAndPath("everterra_next","legendary."+name);
            // Variable-range server packets default to 16*volume and can drop genuine remote
            // impacts even though sounds.json permits them. Fixed range matches the asset.
            EVENTS.put(name,Registry.register(BuiltInRegistries.SOUND_EVENT,id,SoundEvent.createFixedRangeEvent(id,RANGE[i])));
        }
    }
    public static void play(ServerLevel level,Vec3 at,String name,float volume){
        if(level==null||at==null||!Double.isFinite(at.lengthSqr())||!Float.isFinite(volume)
                ||!level.hasChunkAt(BlockPos.containing(at)))return;
        SoundEvent event=EVENTS.get(name);
        if(event!=null)level.playSound(null,at.x,at.y,at.z,event,SoundSource.PLAYERS,Math.clamp(volume,0f,1.5f),1f);
    }
    /** One steam cue per caster per twelve ticks, regardless of connected-water victim count. */
    public static void steam(ServerLevel level,ServerPlayer owner,Vec3 at){
        long now=level.getGameTime();Steam last=LAST_STEAM.get(owner);
        if(last!=null&&last.level==level&&now>=last.tick&&now-last.tick<12)return;
        LAST_STEAM.put(owner,new Steam(level,now));
        play(level,at,"zeus.steam",.68f);
    }
    /** Sweeping melee can mark several targets in one tick; play at most one apply cue per caster. */
    public static void mark(ServerPlayer owner,Vec3 at){
        ServerLevel level=owner.level();long now=level.getGameTime();Steam last=LAST_MARK.get(owner);
        if(last!=null&&last.level==level&&now>=last.tick&&now-last.tick<4)return;
        LAST_MARK.put(owner,new Steam(level,now));
        play(level,at,"skybreaker.storm_mark.apply",.72f);
    }
}
