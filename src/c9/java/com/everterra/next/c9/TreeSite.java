package com.everterra.next.c9;

import java.util.SplittableRandom;
import java.util.function.Predicate;

// Coordinates live at local chunk (8,8). Adjacent chunks use the same origin.
public record TreeSite(int x,int z,int ground) {
    public static TreeSite select(long seed,int sx,int sz,NineHeavens.Settings config,Predicate<TreeSite> fits){
        var rng=new SplittableRandom(seed^0x243f6a8885a308d3L);
        for(int i=0;i<256;i++){
            double angle=rng.nextDouble()*Math.TAU;
            double r=i<160?config.preferredMin()+rng.nextDouble()*(config.preferredMax()-config.preferredMin()):
                config.minDistance()+rng.nextDouble()*(config.maxDistance()-config.minDistance());
            int x=((int)Math.floor(sx+r*Math.cos(angle))&~15)+8;
            int z=((int)Math.floor(sz+r*Math.sin(angle))&~15)+8;
            double d=Math.hypot(x-sx,z-sz);
            var test=new TreeSite(x,z,0);
            if(d>=config.minDistance()&&d<=config.maxDistance()&&fits.test(test))return test;
        }
        throw new IllegalStateException("C9 found no safe Yggdrasil site. Refusing ocean/structure fallback.");
    }
    public long squared(int wx,int wz){long dx=(long)x-wx,dz=(long)z-wz;return dx*dx+dz*dz;}
}
