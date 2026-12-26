package com.everterra.next.mining;
/** Packed natural and arcane active-layer counts, synced to nearby players. */
public interface LightningAuraCarrier {
    int everterra$auraCounts();
    void everterra$setAuraCounts(int packed);
}