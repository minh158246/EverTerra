package com.everterra.next.c9;

/** Single pre-feature island surface used by the site survey and by the block writer. */
final class C9Land {
    static long hash(long seed,int x,int z){
        long v=seed+x*0x9e3779b97f4a7c15L+z*0x632be59bd9b4e019L;
        v=(v^(v>>>30))*0xbf58476d1ce4e5b9L;
        v=(v^(v>>>27))*0x94d049bb133111ebL;
        return v^(v>>>31);
    }
    static double value(long seed,int x,int z){return (hash(seed,x,z)>>>11)*0x1.0p-52-1;}
    static double smooth(double x){x=Math.clamp(x,0,1);return x*x*(3-2*x);}
    static double noise(long seed,double x,double z,double size){
        x/=size;z/=size;
        int a=(int)Math.floor(x),b=(int)Math.floor(z);
        double u=smooth(x-a),v=smooth(z-b);
        return (value(seed,a,b)*(1-u)+value(seed,a+1,b)*u)*(1-v)
              +(value(seed,a,b+1)*(1-u)+value(seed,a+1,b+1)*u)*v;
    }

    static final int VOID=-999;
    static int elevation(long worldSeed,int radius,int id,int x,int z){
        // Keep the entire 19x19 shrine platform coherent even on a sparse Taixu island.
        if(Math.abs(x-48)<=9&&Math.abs(z)<=9)return 0;
        long seed=worldSeed+id*1999L;
        double d=Math.hypot(x,z);
        if(d>radius*(.92+.07*noise(seed,x,z,120)))return VOID;
        double n=noise(seed,x,z,98),fine=noise(seed+1,x,z,28),mix=n+.32*fine;
        boolean path=(x>0&&x<=TreeScale.COURT&&Math.abs(z)<=4)||d<=35;
        if(!path&&id!=0&&id!=5&&d>55&&mix<(id==3?.10:id==9?-.04:-.57))return VOID;
        double spine=1-Math.abs(noise(seed+76,x+fine*17,z,82)),ridge=spine*spine*spine;
        double relief=switch(id){
            case 0 -> mix*28-10+Math.max(0,ridge-.66)*27;
            case 1 -> mix*15+8*ridge-10*Math.max(0,1-7*Math.abs(noise(seed+800,x,z,67)));
            case 2 -> mix*10+fine*3;
            case 3 -> 14*n+6*fine;
            case 4 -> 22*n+ridge*(85+30*fine)+9*fine;
            case 5 -> mix*38-16;
            case 6 -> n*12+ridge*14;
            case 7 -> n*27+ridge*50+fine*13;
            case 8 -> mix*18+4*fine;
            default -> mix*13+8*ridge;
        };
        if(id==5&&Math.hypot(x+84,z-10)<34)relief=-24;
        if(path||Math.abs(x-48)<=9&&Math.abs(z)<=9)return 0;
        return (int)(relief*smooth((d-32)/42)*(x>0&&x<=TreeScale.COURT?smooth((Math.abs(z)-4)/20.0):1));
    }
}
