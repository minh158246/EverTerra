package com.everterra.next.client;

import com.everterra.next.c9.RealmBearer;
import net.minecraft.world.phys.Vec3;
import java.util.IdentityHashMap;
import static com.everterra.next.client.ApeironGeometry.*;

/** Lazily cached world-local spline geometry. No camera, GPU buffer or chunk references. */
final class BearerMeshRings {
    record Rings(Vec3[][] rings,double[] heights,int segments,double[] grain){}
    private static final IdentityHashMap<RealmBearer.Limb,Rings[]> CACHE=new IdentityHashMap<>();
    static Rings of(RealmBearer.Limb path,int lod){
        var tiers=CACHE.computeIfAbsent(path,k->new Rings[4]);
        if(tiers[lod]==null)tiers[lod]=build(path,lod);
        return tiers[lod];
    }
    private static Rings build(RealmBearer.Limb path,int lod){
        double length=path.a().distanceTo(path.b())+path.b().distanceTo(path.c())+path.c().distanceTo(path.d());
        int steps=switch(lod){case 0->Math.clamp((int)(length/200),6,21);case 1->Math.clamp((int)(length/150),8,30);case 2->Math.clamp((int)(length/95),12,46);default->Math.clamp((int)(length/38),24,108);};
        int segments=switch(lod){case 0->8;case 1->8;case 2->10;default->12;};
        Vec3[][] rings=new Vec3[steps+1][segments];double[] heights=new double[steps+1],grain=new double[segments];
        for(int k=0;k<segments;k++)grain[k]=.35+.23*Math.sin(k*TAU/segments)+.14*Math.sin(k*4.5);
        for(int j=0;j<=steps;j++){
            double t=(double)j/steps;Vec3 mid=path.at(t),dir=path.tangent(t),across=dir.cross(Y).normalize();
            if(across.lengthSqr()<.01)across=dir.cross(new Vec3(1,0,0)).normalize();
            Vec3 up=across.cross(dir).normalize();heights[j]=mid.y;
            for(int k=0;k<segments;k++){
                double a=k*TAU/segments,r=path.radius(t)*(lod==3?1.005:1+.045*Math.cos(3*a+t*2)+.025*Math.sin(5*a-t));
                rings[j][k]=mid.add(across.scale(Math.cos(a)*r)).add(up.scale(Math.sin(a)*r));
            }
        }
        return new Rings(rings,heights,segments,grain);
    }
    private BearerMeshRings(){}
}
