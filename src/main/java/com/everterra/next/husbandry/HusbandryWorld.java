package com.everterra.next.husbandry;

import com.everterra.next.EverTerraNext;
import com.everterra.next.simulation.SimulationScheduler;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.fabricmc.fabric.api.resource.v1.pack.PackActivationType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Animal;

public final class HusbandryWorld {
    private static final Identifier PACK = Identifier.fromNamespaceAndPath(EverTerraNext.MOD_ID, "husbandry");
    private static final TagKey<EntityType<?>> LIVESTOCK = TagKey.create(Registries.ENTITY_TYPE,
            Identifier.fromNamespaceAndPath(EverTerraNext.MOD_ID, "managed_livestock"));
    static final AttachmentType<Bond> BOND = AttachmentRegistry.createPersistent(
            Identifier.fromNamespaceAndPath(EverTerraNext.MOD_ID, "livestock_bond"), Bond.CODEC);

    private HusbandryWorld() {}

    public static void register() {
        var mod = FabricLoader.getInstance().getModContainer(EverTerraNext.MOD_ID).orElseThrow();
        if (!ResourceLoader.registerBuiltinPack(PACK, mod, PackActivationType.NORMAL)) {
            throw new IllegalStateException("Husbandry data pack is missing");
        }
        UseEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (!(player instanceof ServerPlayer keeper) || hand != InteractionHand.MAIN_HAND
                    || !(entity instanceof Animal animal) || !keeper.isShiftKeyDown()
                    || !keeper.getItemInHand(hand).isEmpty() || keeper.isSpectator()) {
                return InteractionResult.PASS;
            }
            return toggleFollowing(keeper, animal) ? InteractionResult.SUCCESS : InteractionResult.PASS;
        });
        SimulationScheduler.add("husbandry", 40, SimulationScheduler.Scope.EACH_DIMENSION, (level, tick) -> {
            if (!active(level)) {
                return;
            }
            for (var keeper : level.players()) {
                if (keeper.isSpectator() || !keeper.isAlive()) {
                    continue;
                }
                var animals = level.getEntitiesOfClass(Animal.class, keeper.getBoundingBox().inflate(18, 6, 18),
                        animal -> follows(animal, keeper));
                for (int i = 0; i < Math.min(8, animals.size()); i++) {
                    var animal = animals.get(i);
                    double distance = animal.distanceToSqr(keeper);
                    if (distance >= 16 && distance <= 324 && !animal.isInLove() && !animal.isLeashed()
                            && !animal.isPassenger() && !animal.isVehicle()) {
                        animal.getNavigation().moveTo(keeper, 1.05);
                    }
                }
            }
        });
    }

    private static boolean active(ServerLevel level) {
        return level.getServer().getPackRepository().getSelectedIds().contains(PACK.toString());
    }

    public static void fed(Animal animal, ServerPlayer player) {
        if (!active(player.level()) || player.isCreative() || player.isSpectator()
                || !animal.getType().builtInRegistryHolder().is(LIVESTOCK)) {
            return;
        }
        var prior = animal.getAttached(BOND);
        var next = Bond.feed(prior, player.getUUID());
        if (!next.equals(prior)) {
            animal.setAttached(BOND, next);
            player.sendOverlayMessage(Component.literal("Livestock trust " + next.trust() + "/" + Bond.TRUST_REQUIRED));
        }
    }

    static boolean toggleFollowing(ServerPlayer player, Animal animal) {
        var bond = animal.getAttached(BOND);
        if (!active(player.level()) || bond == null || !bond.ownedBy(player.getUUID())) {
            return false;
        }
        var next = bond.toggle();
        animal.setAttached(BOND, next);
        if (!next.following()) {
            animal.getNavigation().stop();
        }
        player.sendOverlayMessage(Component.literal(next.following() ? "Livestock following" : "Livestock roaming"));
        return true;
    }

    private static boolean follows(Animal animal, ServerPlayer keeper) {
        var bond = animal.getAttached(BOND);
        return animal.isAlive() && bond != null && bond.following() && bond.ownedBy(keeper.getUUID());
    }
}
