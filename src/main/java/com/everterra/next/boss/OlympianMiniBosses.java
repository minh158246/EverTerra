package com.everterra.next.boss;

import com.everterra.next.EverTerraNext;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import java.util.*;
import java.util.function.BiConsumer;
import java.util.function.Predicate;

/** Separate registration from the two primordial deities. */
public final class OlympianMiniBosses {
    public static EntityType<OlympianMiniBossEntity> ZEUS, POSEIDON, HADES;
    public static BiConsumer<OlympianMiniBossEntity,Set<UUID>> VICTORY=(b,ids)->{};
    public static BiConsumer<OlympianMiniBossEntity,Boolean> ENCOUNTER_END=(b,v)->{};
    public static Predicate<OlympianMiniBossEntity> VALID=b->true;
    private static final Map<String,SoundEvent> CUES=new HashMap<>();
    private OlympianMiniBosses(){}
    private static Identifier id(String name){return Identifier.fromNamespaceAndPath(EverTerraNext.MOD_ID,name);}
    private static EntityType<OlympianMiniBossEntity> type(OlympianMiniBossEntity.Kind k){
        var key=ResourceKey.create(Registries.ENTITY_TYPE,id(k.name().toLowerCase(Locale.ROOT)+"_miniboss"));
        var t=Registry.register(BuiltInRegistries.ENTITY_TYPE,key,EntityType.Builder.of(OlympianMiniBossEntity::new,MobCategory.MONSTER)
            .sized(k==OlympianMiniBossEntity.Kind.POSEIDON?1.65f:1.48f,k==OlympianMiniBossEntity.Kind.POSEIDON?3.2f:3f)
            .clientTrackingRange(14).updateInterval(1).fireImmune().build(key));
        FabricDefaultAttributeRegistry.register(t,OlympianMiniBossEntity.attributes(k));
        return t;
    }
    public static void register(){
        ZEUS=type(OlympianMiniBossEntity.Kind.ZEUS); POSEIDON=type(OlympianMiniBossEntity.Kind.POSEIDON); HADES=type(OlympianMiniBossEntity.Kind.HADES);
        for(var k:OlympianMiniBossEntity.Kind.values()){
            for(int i=0;i<5;i++)for(String s:List.of("charge","impact"))registerCue(k,i+"."+s);
            for(String s:List.of("awaken","phase","death"))registerCue(k,s);
        }
    }
    private static String cueName(OlympianMiniBossEntity.Kind k,String suffix){return "boss."+k.name().toLowerCase(Locale.ROOT)+"."+suffix;}
    private static void registerCue(OlympianMiniBossEntity.Kind k,String suffix){String name=cueName(k,suffix);var id=id(name);CUES.put(name,Registry.register(BuiltInRegistries.SOUND_EVENT,id,SoundEvent.createFixedRangeEvent(id,suffix.endsWith("impact")||suffix.equals("death")?72:60)));}
    static SoundEvent cue(OlympianMiniBossEntity.Kind k,String suffix){return CUES.get(cueName(k,suffix));}
    public static EntityType<OlympianMiniBossEntity> typeOf(OlympianMiniBossEntity.Kind k){return switch(k){case ZEUS->ZEUS;case POSEIDON->POSEIDON;case HADES->HADES;};}
}
