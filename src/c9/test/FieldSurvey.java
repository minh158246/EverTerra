package com.everterra.next.c9;

import java.util.*;

public final class FieldSurvey {
    public static void main(String[] args){
        int all=0,none=0;
        for(long seed:new long[]{42,-91234567,0,52819,Long.MAX_VALUE,875321})for(int radius:new int[]{400,736,1600}){
            var old=new C9Sites(seed,radius);
            var fields=new C9FieldSites(seed,radius,old);
            var again=new C9FieldSites(seed,radius,old);
            int[] counts=new int[10];
            for(int id=0;id<10;id++){
                var places=fields.in(id);
                counts[id]=places.size();
                if(radius==736&&places.isEmpty())none++;
                if(!places.equals(again.in(id)))throw new AssertionError("unstable");
                for(var p:places){
                    all++;
                    if(Math.hypot(p.x(),p.z())<Math.min(id==0?246:285,(int)(radius*.58)))throw new AssertionError("central");
                    for(var q:places)if(q!=p&&Math.hypot(q.x()-p.x(),q.z()-p.z())<74)throw new AssertionError("crowded");
                    if(id==2&&p.radius()<19)throw new AssertionError("market too small");
                    int pad=p.apron();
                    for(int u=-pad;u<=pad;u++)for(int v=-pad;v<=pad;v++){
                        int x=p.x()+u,z=p.z()+v;
                        if(fields.at(id,x,z)!=p||old.at(id,x,z)!=null)throw new AssertionError("overlap or seam");
                        if(Math.max(Math.abs(u),Math.abs(v))<=p.radius()){
                            int y=C9Land.elevation(seed,radius,id,x,z);
                            if(y==C9Land.VOID||((id==0||id==5)&&y<1))throw new AssertionError("wet or unsupported");
                        }
                    }
                }
            }
            if(seed==42||radius==736)System.out.println("FIELD "+seed+"/"+radius+" "+Arrays.toString(counts));
        }
        if(none>0)throw new AssertionError("missing realms "+none);
        System.out.println("PASS "+all+" dry sites, 6 seeds x 3 radii, spacing, support and chunk seams");
    }
}
