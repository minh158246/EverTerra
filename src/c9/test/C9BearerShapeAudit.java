package com.everterra.next.c9;

import java.util.Locale;

/** No Minecraft world required. Exercise the exact packaged core maths. */
public final class C9BearerShapeAudit {
    static void check(boolean pass,String reason){if(!pass)throw new AssertionError(reason);}
    public static void main(String[] args){
        long[] seeds={42,-91234567,875321,0,20261231,Long.MIN_VALUE};
        int count=0;
        for(long seed:seeds){
            for(int id=1;id<=9;id++){
                var center=RealmBearer.CORES.get(id);
                for(int dx=-24;dx<=24;dx++)for(int dz=-24;dz<=24;dz++){
                    int x=center.x()+dx,z=center.z()+dz;
                    int h=C9OuterTerrain.elevation(seed,736,id,x,z);
                    int a=RealmBearer.height(seed,id,x,z,736,h);
                    int b=RealmBearer.height(seed,id,x,z,736,C9OuterTerrain.elevation(seed,736,id,x,z));
                    check(a==b&&a>=-85&&a<=122,"core "+id+" seed "+seed);
                    int base=RealmBearer.underbelly(seed,id,x,z,a-24);
                    check(base>=-191&&base<a,"underside "+id);
                    count++;
                }
                check(RealmBearer.height(seed,id,8000,-2100,736,42)==42,"far land modified");
            }
        }
        double maxDelta=0,min=Double.POSITIVE_INFINITY,max=0;
        for(int y=-1650;y<=14143;y+=13)for(int i=0;i<=180;i++){
            double a=i*Math.PI/90;
            double r=BearerBole.radius(y,a);
            check(Double.isFinite(r)&&r>0&&r<=1090,"bad envelope "+r);
            maxDelta=Math.max(maxDelta,Math.abs(r-BearerBole.radius(y,a+2*Math.PI)));
            min=Math.min(min,r);max=Math.max(max,r);
        }
        check(maxDelta<1e-7,"polar seam "+maxDelta);
        for(var path:RealmBearer.LIMBS)for(int i=0;i<=64;i++){
            var q=path.at(i/64.);
            check(q.horizontalDistance()+path.radius(i/64.)<5476,"limb outside generation radius");
        }
        for(var p:RealmBearer.LEAVES)check(p.center().horizontalDistance()+p.radius()*1.15<5476,"crown clipped");
        System.out.printf(Locale.ROOT,"C9 BEARER SHAPE PASS seeds=%d coreSamples=%d limbs=%d leafLobes=%d radii=%.1f..%.1f polarDelta=%g%n",
            seeds.length,count,RealmBearer.LIMBS.size(),RealmBearer.LEAVES.size(),min,max,maxDelta);
    }
}
