package com.everterra.next.client;

import com.everterra.next.c9.NineHeavens;
import com.everterra.next.c9.TreeScale;
import net.minecraft.world.phys.Vec3;
import static com.everterra.next.client.ApeironGeometry.*;

/** Leaf skirts follow the same winding limbs and height limits as Yggdrasil.
 * Sample cross sections along the bough instead of placing isolated polyhedra. */
final class C9Canopy {
    private C9Canopy() {}

    // tier -1 is a main limb. Nonnegative tiers are the three upper strata.
    static void draw(C9HorizonMesh mesh, HorizonProjection projection, Vec3 center,
                     int id, int tier, int arm, int detail, int offset,
                     int fog, double mist, float opacity) {
        boolean upper=tier>=0;
        int arms=upper?TreeScale.crownArms(tier):(id==9?12:8);
        int length=upper?TreeScale.crownLength(tier):TreeScale.length(id);
        int floor=1536*id;
        int ceiling=upper?Math.min(NineHeavens.MAX-offset-10,floor+490):floor+189;
        double s=projection.scale(),start=upper?.16:.22;
        int steps=(int)Math.ceil(length*(1-start)/(detail==0?62.:detail==1?42.:32.));
        int key=arm+37*id+17*tier;
        int shadow=mix(0x133630,0x34523a,hash(key,5));
        int sun=tier==2?0xc1ce7e:mix(0x41845d,0x97b559,hash(key,7));
        Vec3[] previous=null;
        for(int k=0;k<=steps;k++){
            double f=start+(1-start)*k/steps, r=f*length;
            double a=arm*TAU/arms+(upper?TreeScale.crownBend(tier,r):TreeScale.bend(id,r));
            double y=floor+(upper?TreeScale.crownHeight(tier,r):55+90*f+11*Math.sin(r*.012+id));
            if(y>ceiling-6)break;
            double wood=upper?TreeScale.crownRadius(tier,r):34*(1-f)+5;
            double wave=Math.sin(r*.033+id+Math.cos(a*13));
            double fringe=upper?wood+36+17*Math.sin(r*.022+tier):wood+63+24*wave;
            double noise=2*hash(key,(int)Math.round(r/36))-1;
            Vec3 axis=center.add(Math.cos(a)*r*s,y*s,Math.sin(a)*r*s);
            // Keep the primary leaf mantle separate from the forks. The empty space
            // between them is visible against the sky, especially when looking end-on.
            double eye=axis.horizontalDistance()/s;
            double w=Math.min(.086*eye,Math.max(12,fringe+14*noise));
            if(!projection.distant(axis.horizontalDistance(),Math.max(wood,w)*1.18+28)){
                previous=null;
                continue;
            }
            double rise=upper?41+16*Math.sin(r*.019+a*7+tier)+15*noise:
                    43+15*Math.cos(r*.027+a*4)+13*noise;
            double top=Math.min(ceiling-y,Math.max(wood+2,Math.min(eye*.038,rise)));
            double taper=k==steps||k==0?0:k==1||k==steps-1?.55:.82+.18*wave;
            top*=taper;
            double left=w*taper*(.84+.31*hash(key,k+91)),right=w*taper*(.84+.31*hash(key,k+47));
            double lipL=top*(.14+.45*hash(key,k+65)),lipR=top*(.19+.44*hash(key,k-12));
            Vec3 across=new Vec3(-Math.sin(a)*s,0,Math.cos(a)*s);
            Vec3[] row={
                axis.add(across.scale(-left)).add(0,lipL*s,0),
                axis.add(across.scale(-left*.54)).add(0,top*(.53+.46*hash(key,k))*s,0),
                axis.add(across.scale(.19*noise*w*taper)).add(0,top*s,0),
                axis.add(across.scale(right*.6)).add(0,top*(.57+.38*hash(key,k+4))*s,0),
                axis.add(across.scale(right)).add(0,lipR*s,0),
                axis.add(0,-7*taper*s,0)
            };
            if(previous!=null){
                double haze=Math.clamp(mist+.12*(axis.horizontalDistance()/projection.loaded()-1),.02,.7);
                for(int i=0;i<row.length;i++){
                    int j=(i+1)%row.length;
                    double light=switch(i){case 1,2->.76;case 0,3->.52;default->.18;};
                    int tint=mix(mix(shadow,sun,light+.19*noise+.12*Math.sin(i*3.7+a)),fog,haze);
                    mesh.quad(previous[i],row[i],row[j],previous[j],tint,opacity,1);
                }
                if(noise>.53&&taper>.6){
                    int i=hash(key,k-9)>.5?0:4;
                    Vec3 p=row[i],q=previous[i];
                    Vec3 mid=p.lerp(q,.38).add(0,-s*Math.min(eye*.037,14+16*noise),0);
                    mesh.quad(q,p,mid.lerp(p,.25),mid,mix(shadow,fog,haze),opacity,1);
                }
            }
            previous=row;
        }
    }
}
