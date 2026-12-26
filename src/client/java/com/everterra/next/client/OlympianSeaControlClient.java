package com.everterra.next.client;

import com.everterra.next.mining.OlympianSeaControlPayload;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.multiplayer.ClientLevel;
import java.util.BitSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Exact, bounded replica of transient Poseidon ocean domains, never changes blocks. */
public final class OlympianSeaControlClient {
    private OlympianSeaControlClient(){}
    private record Active(OlympianSeaControlPayload p,BitSet mask,long localStart,long seen){}
    private static ClientLevel world;
    private static final Map<UUID,Active> FIELDS=new LinkedHashMap<>();
    public static void register(){
        ClientPlayNetworking.registerGlobalReceiver(OlympianSeaControlPayload.TYPE,(packet,context)->{
            ClientLevel current=context.client().level;
            if(current==null||!packet.valid()||!current.dimension().identifier().toString().equals(packet.dimension()))return;
            touch(current);
            if(packet.clear()){FIELDS.remove(packet.owner());return;}
            FIELDS.put(packet.owner(),new Active(packet,BitSet.valueOf(packet.wetMask()),current.getGameTime()-packet.age(),current.getGameTime()));
            while(FIELDS.size()>6)FIELDS.remove(FIELDS.keySet().iterator().next());
        });
        ClientTickEvents.END_CLIENT_TICK.register(mc->{
            touch(mc.level);
            if(world!=null){long tick=world.getGameTime();FIELDS.values().removeIf(f->tick-f.localStart()>=f.p().duration()||tick-f.seen()>24);}
        });
    }
    private static void touch(ClientLevel current){if(current!=world){FIELDS.clear();world=current;}}
    public static double heightOffset(ClientLevel current,double x,double z,double tick){
        if(current==null||current!=world||FIELDS.isEmpty())return 0;
        double result=0;
        for(Active f:FIELDS.values()){
            var p=f.p();
            if(p.wet(f.mask(),x,z))result+=OlympianSeaControlPayload.height(x-p.center().x,z-p.center().z,
                p.heading(),p.radius(),p.charge(),p.charged(),tick-f.localStart(),p.duration(),true);
        }
        return Math.clamp(result,-3.0,4.5);
    }
}
