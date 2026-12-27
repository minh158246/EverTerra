package com.everterra.next.boss;
/** Immutable phase-gated server timeline. Natural pose only before actual activation. */
public record BossSkill(String name,int phase,int windup,int active,int recovery,int cooldown,double minRange,double maxRange,int weight) {
    public int duration(){return windup+active+recovery;}
    public int activeAt(int age){return age-windup;}
    public boolean activeNow(int age){return age>=windup&&age<windup+active;}
    // All non-ultimate signatures are accessible immediately; phase III unlocks the battlefield ultimate.
    public static final BossSkill[] CRONUS={
        new BossSkill("Temporal Collapse",2,TemporalCollapse.IMPACT,TemporalCollapse.END_FIELD-TemporalCollapse.IMPACT,TemporalCollapse.END-TemporalCollapse.END_FIELD,TemporalCollapse.COOLDOWN,1,28,10),
        new BossSkill("Clockwork Judgment",1,24,64,16,155,.8,26,9),
        new BossSkill("Hourglass Cataclysm",1,32,82,14,190,.8,29,9),
        new BossSkill("Reversal Domain",1,36,30,16,160,.8,25,8),
        new BossSkill("Broken Timeline",1,32,40,14,170,.8,29,8),
        new BossSkill("Cosmic Time Rift",2,32,46,14,240,.8,30,8),
        new BossSkill("Absolute Time Zero",3,64,80,30,420,.8,36,10),
        new BossSkill("Age Erasure",1,28,48,15,150,.8,30,8),
        new BossSkill("Infinite Loop",1,20,60,16,185,.8,28,8),
        new BossSkill("Chrono Eclipse",2,18,86,12,260,.8,30,9)
    };
    public static final BossSkill[] CHAOS=ChaosOriginLaw.skills();
}
