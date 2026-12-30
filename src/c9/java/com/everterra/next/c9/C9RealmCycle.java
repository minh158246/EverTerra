package com.everterra.next.c9;

/**
 * A realm has a preferred band of sunlight, not a second Overworld clock.
 * Derive the local phase from persisted game time and the shared tree anchor.
 * No player identity, weather writes, chunk access or ticking unloaded realms.
 */
public record C9RealmCycle(int solarTick, float intensity, float daylight, int temperature) {
    public static int reach(int islandRadius,int id){
        return Math.max(islandRadius, TreeScale.length(id)+32);
    }

    public static boolean active(int radius,int id,long distanceSquared){
        if(id<0 || id>9)return false;
        long extent=reach(radius,id);
        return distanceSquared<=extent*extent;
    }

    private static double phase(long tick,long offset,int period){
        return Math.floorMod(Math.floorMod(tick,period)+offset,period)*(Math.TAU/period);
    }

    public static C9RealmCycle sample(C9LayerDefinition layer,int x,int z,long tick){
        int id=layer.layerId();
        var rule=layer.rule();
        long origin=31L*x-73L*z+7919L*id;
        double swing=Math.sin(phase(tick,origin,24000+id*1200));
        int solar=(int)Math.round(switch(rule.time()){
            case "night" -> 18000+3000*swing;
            case "dawn" -> 500+1200*swing;
            case "day" -> 6000+4200*swing;
            case "noon" -> 6000+950*swing;
            case "dusk" -> 11800+1250*swing;
            default -> throw new IllegalArgumentException("Unknown realm time "+rule.time());
        });
        solar=Math.floorMod(solar,24000);
        float light=(float)(.5+.5*Math.sin(Math.TAU*solar/24000));
        double front=.5+.34*Math.sin(phase(tick,origin*17,2900+id*241))
                         +.16*Math.cos(phase(tick,origin*5,937+id*62));
        float strength=(float)(front*front*(3-2*front));
        int temp=rule.temperature()+Math.round(5*(light-.5f)-3*strength);
        return new C9RealmCycle(solar,strength,light,temp);
    }

    public float angle(){return (float)((solarTick-6000)*(Math.TAU/24000));}
    public String describe(C9LayerDefinition layer){
        int minutes=((solarTick+6000)%24000)*60/1000;
        return String.format(java.util.Locale.ROOT,"%02d:%02d · %s %d%% · %d°C",
            minutes/60,minutes%60,layer.rule().weatherProfile(),Math.round(intensity*100),temperature);
    }
}
