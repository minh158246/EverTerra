package com.everterra.next;

import com.mojang.serialization.MapCodec;
import net.fabricmc.fabric.api.resource.conditions.v1.ResourceCondition;
import net.fabricmc.fabric.api.resource.conditions.v1.ResourceConditionType;
import net.fabricmc.fabric.api.resource.conditions.v1.ResourceConditions;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;

/** Rare vanilla-world progression routes only when Mythology is installed without World. */
public final class StandaloneMythology implements ResourceCondition {
    private static final StandaloneMythology INSTANCE = new StandaloneMythology();
    private static final ResourceConditionType<StandaloneMythology> TYPE = ResourceConditionType.create(
            Identifier.parse("everterra_next:standalone_mythology"), MapCodec.unit(INSTANCE));
    private StandaloneMythology() {}
    public static void register() { ResourceConditions.register(TYPE); }
    public ResourceConditionType<?> getType() { return TYPE; }
    public boolean test(RegistryOps.RegistryInfoLookup registries) {
        return ModuleRuntime.modular() && ModuleRuntime.mythology() && !ModuleRuntime.world();
    }
}
