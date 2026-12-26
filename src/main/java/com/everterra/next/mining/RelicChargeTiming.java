package com.everterra.next.mining;

/** Both relics retain charge for 30s from the latest successful gain, then shed
 * the oldest remaining layer every 3s. Game-time deadlines survive save/reload. */
public final class RelicChargeTiming {
    public static final int HOLD_TICKS=600, DECAY_TICKS=60, MAX_LAYERS=10;
    public static final int MAX_DECAY_TICKS=HOLD_TICKS+(MAX_LAYERS-1)*DECAY_TICKS;
    private RelicChargeTiming(){}
    public static long deadline(long now,int index){return now+HOLD_TICKS+(long)index*DECAY_TICKS;}
}