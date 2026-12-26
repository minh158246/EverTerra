package com.everterra.next.mining;

/** Visual source only; the vanilla bolt still owns all gameplay. */
public interface LightningStyle {
    boolean everterra$isArcane();
    void everterra$setArcane(boolean arcane);
    int everterra$flashLife();
    int everterra$stormStrength();
    void everterra$setStormStrength(int strength);
}