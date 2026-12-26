package com.everterra.next.mining;

/**
 * Original 26.3 skill definitions. Presentation and combat share the same IDs,
 * timings and activation rules. The ability implementation owns variable
 * resource consumption (e.g. Hades's context-sensitive ore sight).
 */
public final class OlympianSkillRegistry {
    public enum Input { ATTACK, USE, SNEAK_USE }
    public enum Phase { WINDUP, RELEASE, ACTIVE, IMPACT, RECOVERY }
    public record Skill(int kind,String id,Input input,int cooldown,int minCharge,int duration,float reach) {
        public Skill {
            if(kind<0||kind>=5||id==null||cooldown<1||minCharge<0||duration<1||reach<0)
                throw new IllegalArgumentException("Invalid Olympian skill");
        }
    }
    private static final Skill[][] ACTIVE={
        {new Skill(0,"moment_of_decay",Input.USE,100,0,45,22),new Skill(0,"temporal_lock",Input.SNEAK_USE,250,0,102,14)},
        {new Skill(1,"astral_rupture",Input.USE,120,0,55,24),new Skill(1,"primordial_disorder",Input.SNEAK_USE,320,0,124,24)},
        {new Skill(2,"thunderbolt_throw",Input.USE,65,0,20,24),new Skill(2,"charged_discharge",Input.SNEAK_USE,150,0,28,32)},
        {new Skill(3,"thalassic_serpent",Input.USE,85,0,35,24),new Skill(3,"ocean_breaker",Input.SNEAK_USE,220,0,60,32)},
        {new Skill(4,"soul_harvest",Input.USE,95,0,38,24),new Skill(4,"tartarus_judgment",Input.SNEAK_USE,210,0,76,24)}
    };
    private OlympianSkillRegistry(){}
    public static Skill active(int kind,boolean alternate){return ACTIVE[kind][alternate?1:0];}
}

