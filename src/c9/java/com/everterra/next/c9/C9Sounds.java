package com.everterra.next.c9;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import java.util.HashMap;
import java.util.Map;
final class C9Sounds {
    private static final Map<String,SoundEvent> CUES=new HashMap<>();
    static void init(){
        for(String key:java.util.List.of("ascension_charge","ascension_flow","ascension_arrive","ascension_cancel"))register(key,36);
        for(int i=0;i<=9;i++)register("realm_"+i,40);
    }
    static void register(String key,float range){
        var id=Identifier.parse("everterra_c9:"+key);
        CUES.put(key,Registry.register(BuiltInRegistries.SOUND_EVENT,id,SoundEvent.createFixedRangeEvent(id,range)));
    }
    static SoundEvent cue(String key){return CUES.get(key);}
}