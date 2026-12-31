package com.everterra.next.c9;

/** Large-scale character of each outer stratum. The central seam retains the old height exactly. */
public final class C9OuterTerrain {
    private C9OuterTerrain(){}
    public static int elevation(long worldSeed,int radius,int id,int x,int z){
        int h=C9Land.elevation(worldSeed,32_000_000,id,x,z);
        if(h==C9Land.VOID)return h;
        double d=Math.hypot(x,z),fade=C9Land.smooth((d-radius-24)/320.);
        if(fade==0)return h;
        long seed=worldSeed+1999L*id;
        double broad=C9Land.noise(seed+905,x,z,360),medium=C9Land.noise(seed+49,x,z,140);
        double ravine=1-Math.min(1,10*Math.abs(C9Land.noise(seed+307,x,z,165)));
        double peaks=Math.pow(1-Math.abs(C9Land.noise(seed+971,x,z,210)),3);
        double relief=switch(id){
            case 1 -> 12*broad-24*ravine+6*medium; // Styx gullies and bone terraces
            case 2 -> 17*broad+4*medium;         // broad, rolling pastoral meadows
            case 3 -> 18*broad+9*medium;         // staggered End island elevations
            case 4 -> 22*broad+20*peaks;         // serrated high snow ranges
            case 5 -> 26*broad+10*medium;        // deep channels separating sea islands
            case 6 -> 12*broad+Math.floor((medium+1)*4)*2-8; // marble terraces
            case 7 -> 32*broad+20*peaks-13*ravine; // wilder ridges and ravines
            case 8 -> 11*broad-7*ravine;          // sheltered forest valleys
            case 9 -> 24*broad+12*peaks;         // luminous suspended escarpments
            default -> 0;
        };
        return Math.clamp(h+(int)Math.round(fade*relief),-85,122);
    }
    public static int depth(int id,double ridge,double fine){
        int base=switch(id){case 1,3,9->19;case 4,7->26;case 5->24;default->22;};
        return Math.clamp(base+(int)(6*ridge+3*fine),18,34);
    }
}
