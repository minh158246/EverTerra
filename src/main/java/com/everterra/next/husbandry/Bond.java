package com.everterra.next.husbandry;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;

import java.util.UUID;

record Bond(UUID keeper, int trust, boolean following) {
    static final int TRUST_REQUIRED = 3;
    static final Codec<Bond> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            UUIDUtil.CODEC.fieldOf("keeper").forGetter(Bond::keeper),
            Codec.intRange(1, TRUST_REQUIRED).fieldOf("trust").forGetter(Bond::trust),
            Codec.BOOL.fieldOf("following").forGetter(Bond::following)
    ).apply(instance, Bond::new));

    static Bond feed(Bond previous, UUID keeper) {
        if (previous == null || (!previous.keeper().equals(keeper) && previous.trust() < TRUST_REQUIRED)) {
            return new Bond(keeper, 1, false);
        }
        if (previous.trust() == TRUST_REQUIRED) {
            return previous;
        }
        return new Bond(keeper, previous.trust() + 1, false);
    }

    boolean ownedBy(UUID player) {
        return trust >= TRUST_REQUIRED && keeper.equals(player);
    }

    Bond toggle() {
        return new Bond(keeper, trust, !following);
    }
}
