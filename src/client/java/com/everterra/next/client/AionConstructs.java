package com.everterra.next.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4fc;
import static com.everterra.next.client.AionGeometry.*;

/** Substantial original clockwork constructs and detached volume fragments.
 * These are cosmetic descendants/hovering machines, never new damage hitboxes. */
final class AionConstructs {
    private static final int FRAME=0x202c43, PLATE=0xb5cadf, EDGE=0xf2f7ff, INLAY=0xd0ad6c;
    private AionConstructs(){}
    static double ageHeight(double r,double build,double age){
        // The armillary's heavy spindle descends into the existing first
        // End of Ages pulse at age170; no early additional attack.
        double drop=smooth((age-137)/33);return r*(.37+.13*build)*(1-.72*drop);
    }
    private static Vec3[] axes(Vec3 axis,double spin){
        Vec3 n=axis.lengthSqr()<.0001?Y:axis.normalize(),u=n.cross(Math.abs(n.y)>.9?X:Y).normalize(),w=n.cross(u).normalize();
        double cs=Math.cos(spin),sn=Math.sin(spin);return new Vec3[]{u.scale(cs).add(w.scale(sn)),w.scale(cs).subtract(u.scale(sn)),n};
    }
    private static Vec3 corner(Vec3 c,Vec3[] f,double r,double h,double angle){return point(c.add(f[2].scale(h)),f[0],f[1],angle,r);}
    /** Chamfered spindle profile: multiple connected depth levels, faceted
     * side faces with continuous UV across their length, no flat billboard. */
    private static void profile(Matrix4fc m,VertexConsumer v,Vec3 c,Vec3[] f,int sides,double radius,double height,double[] y,double[] radii,int[] colors,float opacity){
        if(radius<=.003||height<=.003||opacity<=.01f)return;
        for(int k=0;k<y.length-1;k++)for(int j=0;j<sides;j++){
            double q=TAU*j/sides,b=TAU*(j+1)/sides;
            Vec3 a0=corner(c,f,radius*radii[k],height*y[k],q),a1=corner(c,f,radius*radii[k],height*y[k],b),b1=corner(c,f,radius*radii[k+1],height*y[k+1],b),b0=corner(c,f,radius*radii[k+1],height*y[k+1],q);
            int col=shade(colors[k%colors.length],j%2==0?1:.90);
            mapped(m,v,a0,a1,b1,b0,col,opacity,0,1);
        }
        Vec3 bottom=c.add(f[2].scale(height*y[0])),top=c.add(f[2].scale(height*y[y.length-1]));
        for(int j=0;j<sides;j++){
            double q=TAU*j/sides,b=TAU*(j+1)/sides;
            tri(m,v,bottom,corner(c,f,radius*radii[0],height*y[0],b),corner(c,f,radius*radii[0],height*y[0],q),shade(colors[0],.77),opacity);
            int last=y.length-1;tri(m,v,top,corner(c,f,radius*radii[last],height*y[last],q),corner(c,f,radius*radii[last],height*y[last],b),colors[(last-1)%colors.length],opacity);
        }
    }
    /** Large suspended time core. Flared octagonal endcaps enclose an inset
     * compressed-time lens, segmented luminous ribs and an actual dark casing. */
    static void relic(Matrix4fc m,VertexConsumer v,Vec3 c,double radius,double height,Vec3 axis,double spin,int energy,float opacity,boolean crown){
        if(radius<.016||height<.02)return;Vec3[] f=axes(axis,spin);
        double[] y={-1,-.83,-.56,-.40,.40,.56,.83,1},r={.10,.56,.92,1,1,.92,.56,.10};
        int[] color={EDGE,PLATE,INLAY,FRAME,INLAY,PLATE,EDGE};
        profile(m,v,c,f,8,radius,height,y,r,color,opacity);
        // Six three-dimensional glowing windows on alternating side faces;
        // individual beveled framing is created by the neighboring metal bands.
        for(int j=0;j<8;j++){
            double q=TAU*(j+.5)/8;Vec3 normal=f[0].scale(Math.cos(q)).add(f[1].scale(Math.sin(q))),tangent=f[0].scale(-Math.sin(q)).add(f[1].scale(Math.cos(q)));
            Vec3 at=c.add(normal.scale(radius*.931));double width=radius*.16;
            box(m,v,at,tangent,f[2],normal,width,height*.31,radius*.045,energy,opacity*.91f);
            bar(m,v,at.add(f[2].scale(-height*.27)).add(normal.scale(radius*.055)),at.add(f[2].scale(height*.27)).add(normal.scale(radius*.055)),radius*.047,EDGE,opacity*.98f);
            if(crown&&j%2==0){
                Vec3 tip=c.add(normal.scale(radius*1.24));
                bar(m,v,at.add(f[2].scale(-height*.56)),tip,radius*.092,PLATE,opacity);
                bar(m,v,tip,at.add(f[2].scale(height*.56)),radius*.092,PLATE,opacity);
                crystal(m,v,tip,radius*.115,height*.15,f[2],energy,opacity);
            }
        }
        if(crown){
            for(int k=-1;k<=1;k+=2){Vec3 at=c.add(f[2].scale(k*height*.58));arc(m,v,at,f[0],f[1],radius*.94,radius*.09,radius*.065,spin,TAU,32,INLAY,opacity*.98f);}
        }
    }
    /** Small detached chamfered segment: a solid asymmetric piece of
     * crystal/metal, tumbling through its own 3D local axis. */
    static void shard(Matrix4fc m,VertexConsumer v,Vec3 c,double radius,double length,Vec3 axis,double spin,int energy,float opacity){
        if(radius<.012||length<.02)return;Vec3[] f=axes(axis,spin);
        profile(m,v,c,f,5,radius,length,new double[]{-1,-.40,.44,1},new double[]{.14,.90,1,.22},new int[]{PLATE,energy,shade(energy,.64)},opacity);
    }
    /** Actual curved hourglass volume, beveled collars and machined feet.
     * Twelve-sided glass has connected varying radii, not a 2D hourglass. */
    static void hourglass(Matrix4fc m,VertexConsumer v,Vec3 c,double radius,double height,double tilt,double phase,int col,float opacity){
        if(radius<.04||height<.12)return;Vec3 u=rot(X,0,0,tilt),w=Z.scale(-1),n=u.cross(w).normalize();
        Vec3[] f={u,w,n};double half=height*.5;
        double[] y={-.87,-.68,-.36,-.13,0,.13,.36,.68,.87},r={.79,.82,.49,.19,.11,.19,.49,.82,.79};
        profile(m,v,c,f,12,radius,half,y,r,new int[]{mix(col,PALE,.32)},opacity*.23f);
        for(int k=-1;k<=1;k+=2){
            Vec3 cap=c.add(n.scale(k*half*.92));
            profile(m,v,cap,f,12,radius,half*.115,new double[]{-1,-.62,.62,1},new double[]{.84,1.03,1.03,.84},new int[]{EDGE,FRAME,PLATE},opacity*.96f);
            arc(m,v,cap.add(n.scale(k*half*.08)),u,w,radius*.88,radius*.07,radius*.055,phase,TAU,32,INLAY,opacity*.93f);
        }
        // Four thick struts with genuine chamfered hardware, leaving open glass.
        for(int j=0;j<4;j++){
            double q=j*TAU/4+phase*.28,rr=radius*.99;
            Vec3 top=corner(c,f,rr,half*.83,q),bottom=corner(c,f,rr,-half*.83,q);
            bar(m,v,top,bottom,radius*.067,FRAME,opacity*.92f);
            bar(m,v,top.add(u.scale(.014)),bottom.add(u.scale(.014)),radius*.027,PLATE,opacity*.97f);
            shard(m,v,top,radius*.075,radius*.11,n,q,INLAY,opacity*.92f);
            shard(m,v,bottom,radius*.075,radius*.11,n,q,INLAY,opacity*.92f);
        }
        // Visible volume of flowing material in both chambers. The actual
        // spiral stream is supplied by the independent time-detail layer.
        double cycle=.5+.5*Math.sin(phase*.62),lower=.22+.33*cycle,upper=.22+.33*(1-cycle);
        profile(m,v,c.add(n.scale(-half*.69)),f,10,radius*.62,half*.25,new double[]{-.60,0,lower},new double[]{.95,.73,.07},new int[]{shade(col,.70),mix(col,PALE,.38)},opacity*.80f);
        profile(m,v,c.add(n.scale(half*.69)),f,10,radius*.60,half*.25,new double[]{-upper,0,.60},new double[]{.07,.68,.95},new int[]{mix(col,PALE,.38),shade(col,.65)},opacity*.64f);
    }
}
