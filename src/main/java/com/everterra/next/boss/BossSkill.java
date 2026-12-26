package com.everterra.next.boss;
/** Immutable phase-gated server timeline. Natural pose only before actual activation. */
public record BossSkill(String name,int phase,int windup,int active,int recovery,int cooldown,double minRange,double maxRange,int weight) {
    public int duration(){return windup+active+recovery;}
    public int activeAt(int age){return age-windup;}
    public boolean activeNow(int age){return age>=windup&&age<windup+active;}
    // All non-ultimate signatures are accessible immediately; phase III unlocks the battlefield ultimate.
    public static final BossSkill[] CRONUS={
        new BossSkill("Causal Sever",1,8,16,6,44,.8,26,9),
        new BossSkill("Mortal Pendulum",1,11,34,8,70,.8,19,8),
        new BossSkill("Hourglass Dominion",1,9,38,7,85,.8,18,7),
        new BossSkill("Ruins Reversed",1,10,36,8,100,.8,19,7),
        new BossSkill("Past Anchor",1,8,64,8,140,.8,24,7),
        new BossSkill("Phase Riposte",1,10,22,7,70,.8,16,8),
        new BossSkill("Epoch Verdict",3,15,48,12,178,.8,36,10),
        new BossSkill("March of Lost Ages",1,10,34,8,82,.8,33,8),
        new BossSkill("Shattered Continuum",1,12,32,9,96,.8,25,8)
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
