package com.everterra.next.c9;

import java.util.*;
public final class C9OuterSurvey {
    private static void ck(boolean c,String m){if(!c)throw new AssertionError(m);}
    public static void main(String[] args){
        int total=0;int[] per=new int[10];
        for(long seed:new long[]{42,875321,-91234567})for(int id=1;id<=9;id++){
            var sites=new ArrayList<C9FrontierSites.Site>();
            for(int gx=28;gx<33;gx++)for(int gz=-18;gz<-13;gz++){
                var q=C9FrontierSites.plan(seed,736,id,gx,gz);
                if(q==null)continue;
                ck(q.equals(C9FrontierSites.plan(seed,736,id,gx,gz)),"nondeterministic");
                ck(q.x()-q.radius()>=gx*256&&q.x()+q.radius()<(gx+1)*256&&q.z()-q.radius()>=gz*256&&q.z()+q.radius()<(gz+1)*256,"cell bounds");
                for(var a:sites)ck(Math.max(Math.abs(a.x()-q.x()),Math.abs(a.z()-q.z()))>a.radius()+q.radius()+20,"site overlap");
                for(int x=q.x()-q.radius();x<=q.x()+q.radius();x++)for(int z=q.z()-q.radius();z<=q.z()+q.radius();z++){
                    int h=C9OuterTerrain.elevation(seed,736,id,x,z);
                    ck(h!=C9Land.VOID&&Math.abs(h-q.y())<=12,"unsupported site");
                    ck(C9FrontierSites.terrace(q,x,z,h)==q.y(),"flat footprint");
                }
                sites.add(q);total++;per[id]++;
            }
            ck(!sites.isEmpty(),"empty outer realm "+id+" seed "+seed);
            System.out.println("OUTER SURVEY seed="+seed+" realm="+id+" sites="+sites.size());
        }
        System.out.println("OUTER SURVEY PASS "+total+" deterministic terrain-fitted sites "+Arrays.toString(per));
    }
}
