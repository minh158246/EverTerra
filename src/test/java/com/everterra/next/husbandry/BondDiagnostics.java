package com.everterra.next.husbandry;

import com.mojang.serialization.JsonOps;

import java.util.UUID;

public final class BondDiagnostics {
    public static void main(String[] args) {
        var keeper = new UUID(0, 1);
        var other = new UUID(0, 2);
        var bond = Bond.feed(null, keeper);
        require(!bond.ownedBy(keeper), "One feeding does not establish ownership");
        bond = Bond.feed(Bond.feed(bond, keeper), keeper);
        require(bond.ownedBy(keeper) && !bond.ownedBy(other), "Established ownership");
        require(Bond.feed(bond, other).equals(bond), "Feeding cannot steal a bonded animal");
        var following = bond.toggle();
        require(following.following() && !following.toggle().following(), "Follow and roam states");
        var saved = Bond.CODEC.encodeStart(JsonOps.INSTANCE, following).getOrThrow();
        require(following.equals(Bond.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow()), "Attachment round trip");
        System.out.println("PASS livestock trust, owner protection, follow toggle and persistence");
    }

    private static void require(boolean passed, String context) {
        if (!passed) throw new IllegalStateException(context);
    }
}
