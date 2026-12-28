package com.everterra.next.worldgen;

import com.everterra.next.mining.KunlunRelicVisualPayload;
import com.everterra.next.mining.PenglaiSpiritPayload;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import java.util.*;

public final class WorldSounds {
    private WorldSounds(){}
    private static final String[] NAMES={"wave_break","ocean_swell","whirlpool","valley_thunder","valley_storm","arc_discharge","thunder_absorb_natural","thunder_absorb_arcane","thunder_burst","frost_charge","frost_ward","sanctuary_exchange","tideward_pearl","longevity_elixir","spirit_spring","elysium_wind","avalon_mist","kunlun_thermal","olympus_wind","river_rapids","river_cascade","lake_seiche"};
    // Must match the attenuation_distance in preview92_world_entries.json.
    // Server packet radius is otherwise only 16 * max(1, volume), too short
    // for the already sampled ocean/river/valley geometry.
    private static final int[] RANGES={36,40,64,176,192,24,20,20,36,16,24,24,24,18,22,24,22,24,24,28,32,28};
    private static final Map<String,SoundEvent> EVENTS=new HashMap<>();
    private static final Map<ServerLevel,Map<String,Long>> RECENT=new WeakHashMap<>();
    public static void register(){
        for(int i=0;i<NAMES.length;i++){
            String name=NAMES[i];
            var id=Identifier.fromNamespaceAndPath("everterra_next","world."+name);
            EVENTS.put(name,Registry.register(BuiltInRegistries.SOUND_EVENT,id,SoundEvent.createFixedRangeEvent(id,RANGES[i])));
        }
        if(com.everterra.next.ModuleRuntime.world())ServerTickEvents.END_LEVEL_TICK.register(WorldSounds::ambient);
    }
    // Spatial cooldown groups coalesce multiple observers and overlapping patches.
    public static void cue(ServerLevel level,String name,BlockPos at,SoundSource category,float volume,int cooldown,int cell){
        if(!level.hasChunkAt(at)||!Float.isFinite(volume)||volume<=0)return;
        var event=EVENTS.get(name); if(event==null)return;
        long now=level.getGameTime();
        var recent=RECENT.computeIfAbsent(level,k->new HashMap<>());
        if(recent.size()>512)recent.values().removeIf(t->now-t>600||now<t);
        int x=Math.floorDiv(at.getX(),cell),y=Math.floorDiv(at.getY(),cell),z=Math.floorDiv(at.getZ(),cell);
        String key=name+":"+x+":"+y+":"+z;
        if(cooldown>0){
            int span=cell>=32?1:0;
            for(int dx=-span;dx<=span;dx++)for(int dy=-span;dy<=span;dy++)for(int dz=-span;dz<=span;dz++){
                Long clock=recent.get(name+":"+(x+dx)+":"+(y+dy)+":"+(z+dz));
                if(clock!=null&&clock>now-cooldown&&clock<=now)return;
            }
            if(recent.size()>2048)recent.clear();recent.put(key,now);
        }
        level.playSound(null,at,event,category,Math.clamp(volume,.01f,1.7f),1.0f);
    }
    public static void wave(ServerLevel l,BlockPos p,double amplitude,boolean breaking){
        if(breaking)cue(l,"wave_break",p,SoundSource.AMBIENT,(float)Math.clamp(.28+amplitude*.8,.28,.65),100,48);
        else if(amplitude>.1)cue(l,"ocean_swell",p,SoundSource.AMBIENT,(float)Math.clamp(.19+amplitude*.45,.19,.45),180,64);
    }
    public static void rapid(ServerLevel l,BlockPos p,double strength){
        if(strength>=.06)cue(l,"river_rapids",p,SoundSource.AMBIENT,(float)Math.clamp(.36+strength*.35,.36,.65),92,32);
    }
    public static void cascade(ServerLevel l,BlockPos p,boolean actualFall){
        cue(l,"river_cascade",p,SoundSource.AMBIENT,actualFall?.74f:.43f,104,32);
    }
    public static void seiche(ServerLevel l,BlockPos p,double height){
        if(height>=.055)cue(l,"lake_seiche",p,SoundSource.AMBIENT,(float)Math.clamp(.28+height,.28,.57),140,48);
    }
    public static void whirlpool(ServerLevel l,BlockPos p,float strength){
        cue(l,"whirlpool",p,SoundSource.AMBIENT,Math.clamp(.46f+strength*.6f,.46f,1.45f),112,64);
    }
    public static void thunder(ServerLevel l,BlockPos p,boolean storm){
        cue(l,storm?"valley_storm":"valley_thunder",p,SoundSource.WEATHER,storm?1.55f:1.18f,40,96);
    }
    public static void oreHazard(ServerLevel l,BlockPos p){
        cue(l,"arc_discharge",p,SoundSource.BLOCKS,.82f,22,8);
    }
    public static void relic(ServerLevel l,int kind,Vec3 center,int layers,int variant){
        String s=switch(kind){
            case KunlunRelicVisualPayload.THUNDER_ABSORB -> variant==KunlunRelicVisualPayload.ARCANE?"thunder_absorb_arcane":"thunder_absorb_natural";
            case KunlunRelicVisualPayload.THUNDER_BURST -> "thunder_burst";
            case KunlunRelicVisualPayload.FROST_CHARGE -> "frost_charge";
            case KunlunRelicVisualPayload.FROST_WARD -> "frost_ward";
            
            default -> null;
        };
        if(s!=null)cue(l,s,BlockPos.containing(center),SoundSource.PLAYERS,
            kind==KunlunRelicVisualPayload.FROST_CHARGE?.4f:kind==KunlunRelicVisualPayload.THUNDER_BURST?1f:.68f,kind==KunlunRelicVisualPayload.FROST_CHARGE?18:6,4);
    }
    public static void spirit(ServerLevel l,int kind,Vec3 center){
        String s=switch(kind){
            case PenglaiSpiritPayload.ALTAR -> "sanctuary_exchange";
            case PenglaiSpiritPayload.PEARL -> "tideward_pearl";
            case PenglaiSpiritPayload.ELIXIR -> "longevity_elixir";
            default -> null;
        };
        if(s!=null)cue(l,s,BlockPos.containing(center),SoundSource.PLAYERS,.72f,6,4);
    }
    private static void ambient(ServerLevel l){
        long now=l.getGameTime();if(now%80!=0)return;
        for(var p:l.players()){
            if(p.isSpectator()||!p.isAlive()||!l.hasChunkAt(p.blockPosition()))continue;
            BlockPos at=p.blockPosition();
            String b=l.getBiome(at).unwrapKey().map(k->k.identifier().toString()).orElse("");
            if(!b.startsWith("everterra_next:"))continue;
            String name=null;
            if(l.getBiome(at).is(PenglaiWorld.SPIRIT))name="spirit_spring";
            else if(b.endsWith("elysium_zephyr_hills"))name="elysium_wind";
            else if(b.endsWith("avalon_glass_tor"))name="avalon_mist";
            else if(l.getBiome(at).is(KunlunWorld.THERMAL))name="kunlun_thermal";
            else if(b.contains("olympus_")&&!b.contains("sanctum")&&!b.contains("citadel"))name="olympus_wind";
            if(name!=null&&l.canSeeSky(at))cue(l,name,at,SoundSource.AMBIENT,.29f,320,64);
        }
    }
}

