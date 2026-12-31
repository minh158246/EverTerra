package com.everterra.next.c9;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.entity.npc.villager.VillagerType;
import java.util.List;

/** Outfit is part of vanilla VillagerData, synchronized and saved with each newly created resident. */
final class C9Residents {
    private static final List<ResourceKey<VillagerProfession>> JOBS=List.of(
        VillagerProfession.ARMORER,VillagerProfession.CLERIC,VillagerProfession.FARMER,
        VillagerProfession.CARTOGRAPHER,VillagerProfession.TOOLSMITH,VillagerProfession.FISHERMAN,
        VillagerProfession.MASON,VillagerProfession.FLETCHER,VillagerProfession.SHEPHERD,
        VillagerProfession.LIBRARIAN);
    static ResourceKey<VillagerType> outfit(int id){
        return ResourceKey.create(Registries.VILLAGER_TYPE,Identifier.parse("everterra_c9:realm_"+id));
    }
    static void register(){
        for(int id=0;id<JOBS.size();id++)Registry.register(BuiltInRegistries.VILLAGER_TYPE,outfit(id),new VillagerType());
    }
    static boolean prepare(Villager v,int id){
        v.setVillagerData(v.getVillagerData().withType(v.registryAccess(),outfit(id))
            .withProfession(v.registryAccess(),JOBS.get(id)));
        v.setVillagerDataFinalized(true);
        v.setVillagerXp(1);
        v.setPersistenceRequired();
        return !v.getOffers().isEmpty();
    }
}
