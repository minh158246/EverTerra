package com.everterra.next.worldgen.geography.water;

/** World-coordinate wave packets. No player-local time or random phase reset. */
public final class SwellField {
    private SwellField() {}
    public static final int GRID=8;
    public record Node(double direction, double amplitude, boolean breaking) {}
    @FunctionalInterface public interface Lookup { Node at(int x,int z); }

    public static double nodeHeight(Node n, double x,double z,double tick,double rain,double thunder) {
        if(n==null || n.amplitude()<0.018) return 0;
        // A stable directional band prevents the remote wind survey from resetting the phase.
        double angle=Math.rint(n.direction()*16/Math.TAU)*Math.TAU/16;
        double along=x*Math.cos(angle)+z*Math.sin(angle);
        double cross=-x*Math.sin(angle)+z*Math.cos(angle);
        // Travelling wave groups with deterministic stochastic energy, independent of local weather.
        double wind=Math.max(0,n.amplitude());
        // A slow regional sea-state event can last long after the local wind changes.
        // Like a distant storm's swell, this term is independent of local weather.
        double regional=field((along-0.145*tick)/260.0,cross/220.0,0x1519c27aL);
        double climate=0.17+1.55*wind+0.24*Math.clamp(rain,0,1)+0.55*Math.clamp(thunder,0,1)
                +1.20*Math.pow(regional,5);
        double primary=packet(along,cross,tick,19,76,0.29,0.205,0x53a93f4dL);
        double secondary=packet(along+cross*0.21,cross,tick,29,113,0.36,0.245,0x9c678ab1L);
        double exposure=0.5+0.5*(1-Math.exp(-wind/0.065));
        return climate*exposure*(n.breaking()?1.12:1.0)*(primary+0.46*secondary);
    }
    private static double packet(double along,double cross,double tick,double wavelength,double groupLength,
                                 double speed,double groupSpeed,long salt){
        double a=(along-groupSpeed*tick)/groupLength;
        double b=cross/(groupLength*0.77);
        double random=field(a,b,salt), shift=field(a,b,salt^0x792f03aL);
        double energy=0.14+3.35*Math.pow(random,2.25);
        // Rare, local heavy swell. Weather affects typical energy but not its occurrence.
        energy+=2.25*Math.pow(field(a,b,salt^0x63efb42L),7);
        double bend=1.7*Math.sin(cross/19.0)+0.65*Math.sin(cross/7.0);
        double phase=Math.TAU*(along-speed*tick+bend)/wavelength+1.2*(shift-0.5);
        double group=Math.cos(Math.TAU*a+2.1*(shift-0.5));
        double envelope=smooth((group+0.23)/1.23);
        return energy*envelope*Math.pow(Math.max(0,Math.cos(phase)),1.5);
    }
    private static double field(double x,double z,long salt){
        long a=(long)Math.floor(x),b=(long)Math.floor(z);
        double fx=smooth(x-a),fz=smooth(z-b);
        double p=hash(a,b,salt)*(1-fx)+hash(a+1,b,salt)*fx;
        double q=hash(a,b+1,salt)*(1-fx)+hash(a+1,b+1,salt)*fx;
        return p*(1-fz)+q*fz;
    }
    private static double hash(long x,long z,long salt){
        long h=x*0x9e3779b97f4a7c15L^z*0xc2b2ae3d27d4eb4fL^salt;
        h=(h^(h>>>30))*0xbf58476d1ce4e5b9L;
        h=(h^(h>>>27))*0x94d049bb133111ebL;
        return ((h^(h>>>31))>>>11)*0x1.0p-53;
    }

    public static double height(Lookup lookup,double x,double z,double tick,double rain,double thunder) {
        int ax=(int)Math.floor((x-4)/GRID)*GRID+4, az=(int)Math.floor((z-4)/GRID)*GRID+4;
        double fx=smooth((x-ax)/GRID), fz=smooth((z-az)/GRID);
        double a=nodeHeight(lookup.at(ax,az),x,z,tick,rain,thunder);
        double b=nodeHeight(lookup.at(ax+GRID,az),x,z,tick,rain,thunder);
        double c=nodeHeight(lookup.at(ax,az+GRID),x,z,tick,rain,thunder);
        double d=nodeHeight(lookup.at(ax+GRID,az+GRID),x,z,tick,rain,thunder);
        return (a*(1-fx)+b*fx)*(1-fz)+(c*(1-fx)+d*fx)*fz;
    }
    public static Node from(WindWavePayload.Murky sample) {
        if(sample==null)return null;
        var w=sample.wave();
        return new Node(w.direction(),w.amplitude(),w.breaking());
    }
    private static double smooth(double t){t=Math.clamp(t,0,1);return t*t*(3-2*t);}
}