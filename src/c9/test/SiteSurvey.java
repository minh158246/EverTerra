package com.everterra.next.c9;
import java.util.*;

public final class SiteSurvey {
    public static void main(String[] args){
        int total=0,edges=0;
        for(long seed:new long[]{42,-91234567,0,52819,Long.MAX_VALUE,875321})for(int radius:new int[]{400,736,1600}){
            C9Sites a=new C9Sites(seed,radius),b=new C9Sites(seed,radius);
            if(!a.all().equals(b.all()))throw new AssertionError("unstable survey");
            int[][] counts=new int[10][4];
            for(var p:a.all()){
                total++;counts[p.id()][p.scale().ordinal()]++;
                int r=p.radius();
                for(int dx=-r;dx<=r;dx++)for(int dz=-r;dz<=r;dz++){
                    int x=p.x()+dx,z=p.z()+dz;
                    if((x&15)==0||(z&15)==0)edges++;
                    if(a.at(p.id(),x,z)!=p||!p.equals(b.at(p.id(),x,z)))throw new AssertionError("site index "+p);
                    if(Math.abs(p.u(dx,dz))>r||Math.abs(p.v(dx,dz))>r)throw new AssertionError("rotation");
                }
            }
            if(radius==736||seed==42)System.out.println("C9 SITES "+seed+"/"+radius+" "+Arrays.deepToString(counts));
            if(radius==736)for(int i=0;i<10;i++)for(int k=0;k<4;k++)if(counts[i][k]==0)throw new AssertionError("missing scale "+seed+" "+i+" "+k);
        }
        System.out.println("PASS "+total+" sites, "+edges+" seam columns, repeated 6 seeds x 3 radii");
    }
}
