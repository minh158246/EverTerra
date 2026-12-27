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
    public static final BossSkill[] CHAOS={
        new BossSkill("Indeterminate Rift",1,9,18,7,43,.8,34,9),
        new BossSkill("Law Devour",1,11,30,8,85,.8,30,8),
        new BossSkill("State Swap",1,9,28,8,73,.8,28,8),
        new BossSkill("Dissonant Pulse",1,10,46,8,102,.8,28,8),
        new BossSkill("Acausal Fissure",1,8,30,7,84,.8,28,7),
        new BossSkill("Limit Corrosion",1,9,38,8,108,.8,30,7),
        new BossSkill("Void Collapse",3,20,48,13,182,.8,38,10),
        new BossSkill("Hollow Constellation",1,10,34,8,86,.8,34,8),
        new BossSkill("World Inversion",1,12,34,9,102,.8,30,8)
    };
}
