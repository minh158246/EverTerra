package com.everterra.next.c9;

import java.util.SplittableRandom;

/** One terrain-fitted, independent site in a 256-block cell. No chunk tickets, RNG state or neighbor writes. */
public final class C9FrontierSites {
    public static final int GRID=256;
    public record Site(int id,int x,int z,int y,int radius,int turn,int variant,boolean coastal){
        int u(int dx,int dz){return switch(turn){case 0->dx;case 1->dz;case 2->-dx;default->-dz;};}
        int v(int dx,int dz){return switch(turn){case 0->dz;case 1->-dx;case 2->-dz;default->dx;};}
        public int distance(int x1,int z1){return Math.max(Math.abs(x1-x),Math.abs(z1-z));}
        public boolean contains(int x1,int z1){return distance(x1,z1)<=radius;}
        public String kind(){return switch(id){
            case 1->"Styx necropolis";case 2->"Timber hamlet";case 3->"Echo observatory";
            case 4->"Snow monastery";case 5->coastal?"Coastal beacon":"Tidal sanctuary";
            case 6->"Marble acropolis";case 7->"Fossil hunters' lodge";
            case 8->"Spirit garden";default->"Celestial observatory";
        };}
    }
    public static Site plan(long seed,int central,int id,int gx,int gz){
        if(id<1||id>9)return null;
        long h=C9Land.hash(seed^((long)id*0x528abbd7L),gx,gz);
        var rng=new SplittableRandom(h);
        // Keep sizeable unbuilt wilderness and avoid template repetition.
        if(rng.nextInt(100)<(id==2||id==6?20:32))return null;
        Site best=null;int bestScore=Integer.MIN_VALUE;
        for(int k=0;k<24;k++){
            int r=k<10?(rng.nextBoolean()?19:15):11;
            int x=gx*GRID+rng.nextInt(40,GRID-40),z=gz*GRID+rng.nextInt(40,GRID-40);
            double d=Math.hypot(x,z);
            if(d<central+100+r||d<TreeScale.length(id)+r+70&&TreeScale.branch(id,x,z,d)<r+42)continue;
            int y=C9OuterTerrain.elevation(seed,central,id,x,z);
            if(y==C9Land.VOID||y>105||id==5&&y<3)continue;
            // Sample a coarse grid first, then verify every block in the actual footprint.
            if(!fit(seed,central,id,x,z,y,r,4))continue;
            if(!fit(seed,central,id,x,z,y,r,1))continue;
            int turn=rng.nextInt(4),coast=0;
            if(id==5){
                for(int a=0;a<4;a++){
                    int wx=x+(a==1?1:a==3?-1:0)*(r+14);
                    int wz=z+(a==0?-1:a==2?1:0)*(r+14);
                    int sea=C9OuterTerrain.elevation(seed,central,id,wx,wz);
                    if(sea!=C9Land.VOID&&sea<0){coast=1;turn=a==0?0:a==1?1:a==2?2:3;break;}
                }
            }
            int score=r*7+coast*90-(id==5?Math.abs(y-6):Math.abs(y)/3);
            if(score>bestScore){bestScore=score;best=new Site(id,x,z,y,r,turn,(int)(h>>>31)&1,coast==1);}
            if(r==19&&(id!=5||coast==1))break;
        }
        return best;
    }
    private static boolean fit(long seed,int central,int id,int x,int z,int y,int r,int step){
        int slope=id==4||id==7?12:id==1||id==3||id==9?9:7;
        for(int u=-r;u<=r;u+=step)for(int v=-r;v<=r;v+=step){
            int h=C9OuterTerrain.elevation(seed,central,id,x+u,z+v);
            if(h==C9Land.VOID||Math.abs(h-y)>slope||id==5&&h<1)return false;
        }
        return true;
    }
    static int terrace(Site s,int x,int z,int natural){
        if(s==null)return natural;
        int d=s.distance(x,z)-s.radius();
        if(d<=0)return s.y();
        if(natural==C9Land.VOID||d>4)return natural;
        return (int)Math.round(s.y()+(natural-s.y())*C9Land.smooth(d/4.));
    }
}
