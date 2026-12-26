package com.everterra.next.client;

import com.everterra.next.mining.OlympianSpellVisualPayload;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4fc;

/** Hand-authored solid chronal architecture and spectral echoes. All frames
 * are fixed in world-space. No projectile crescents or expanding impact circles. */
public final class OlympianCronusRebornVisual {
    private static final int GOLD=0xffb443, PALE=0xffead1, IVORY=0xfff8df, BRONZE=0x99491e, DARK=0x3b2318;
    private static final int AETHER=0x70d6d5, GLASS=0x438d8e, SHADOW=0x223b43;
    private static final Vec3 UP=new Vec3(0,1,0);
    private OlympianCronusRebornVisual(){}
    public static void draw(Matrix4fc m,VertexConsumer v,OlympianSpellVisualPayload p,double age,Vec3 c,float alpha){
        double f=Math.clamp(age/p.duration(),0,1),r=p.radius();
        float a=Math.clamp(alpha,0f,1f);
        Vec3 d=flat(p.direction()),s=UP.cross(d).normalize();
        switch(p.style()){
            case 12->decay(m,v,c,d,s,r,f,a);
            case 13->agePrism(m,v,c,d,s,r,f,a);
            case 14->echo(m,v,c,d,s,r,f,a);
            case 15->sanctuary(m,v,c,d,s,r,f,a);
            case 16->collapse(m,v,c,d,s,r,f,a);
            default->{}
        }
    }
    private static Vec3 flat(Vec3 d){Vec3 f=new Vec3(d.x,0,d.z);return f.lengthSqr()>.001?f.normalize():new Vec3(0,0,1);}
    private static double smooth(double t){t=Math.clamp(t,0,1);return t*t*(3-2*t);}
    private static Vec3 local(Vec3 c,Vec3 d,Vec3 s,double x,double y,double z){return c.add(s.scale(x)).add(UP.scale(y)).add(d.scale(z));}
    private static float glow(double f){return(float)(.72+.28*Math.sin(f*11.7)*Math.sin(f*11.7));}
    private static Vec3 corner(Vec3 c,Vec3 d,Vec3 s,int i,double w,double y){
        return local(c,d,s,(i==0||i==3?-1:1)*w,y,(i<2?-1:1)*w);
    }

    /** Moment of Decay: four engraved anchors imprison the instant; a
     * suspended hourglass counts down while separate amber chips age and fall. */
    private static void decay(Matrix4fc m,VertexConsumer v,Vec3 c,Vec3 d,Vec3 s,double r,double f,float a){
        Vec3 base=c.add(0,-.78,0);
        double w=r*.55,height=3.3;
        float build=(float)smooth(f*7);
        for(int i=0;i<4;i++){
            Vec3 p=corner(base,d,s,i,w,0);
            obelisk(m,v,p,d,s,.22,height,build,a);
            Vec3 q=corner(base,d,s,(i+1)%4,w,height*.83);
            Vec3 top=p.add(0,height*.83,0);
            beam(m,v,top,q,.036,BRONZE,a*.64f);
            for(int j=0;j<5;j++){
                double u=(j+.5)/5;
                Vec3 segment=top.lerp(q,u);
                beam(m,v,segment.add(0,.16,0),segment.add(0,-.12,0),.018,GOLD,a*.68f);
            }
        }
        Vec3 h=base.add(0,2.4,0);
        hourglass(m,v,h,d,s,1.14,1.50,f,a*.94f);
        // Four stable sheets of translucent time-glass. Only their internal
        // fractures age, the enclosing space never expands.
        for(int i=0;i<4;i++){
            Vec3 left=corner(base,d,s,i,w*.98,.18),right=corner(base,d,s,(i+1)%4,w*.98,.18);
            Vec3 hall=left.add(0,height*.77,0),halr=right.add(0,height*.77,0);
            double span=.30+.68*smooth(f*4);
            face(m,v,left.lerp(right,.06),right.lerp(left,.06),halr.lerp(hall,.06),hall.lerp(halr,.06),GLASS,a*.055f*build);
            for(int q=0;q<4;q++){
                double u=(q+1)/5.0;
                Vec3 root=left.lerp(right,u).add(0,.2,0),tip=root.add(0,height*.62*span,0);
                beam(m,v,root,tip,.015,PALE,a*.19f*build);
            }
        }
    }

    /** A target's stolen seconds are represented by discrete angular
     * glass facets collapsing vertically past its frozen silhouette. */
    private static void agePrism(Matrix4fc m,VertexConsumer v,Vec3 c,Vec3 d,Vec3 s,double r,double f,float a){
        double pull=1-.65*smooth(Math.max(0,f-.35)/.65);
        for(int i=0;i<6;i++){
            double ang=i*Math.PI/3+.25;
            Vec3 radial=s.scale(Math.cos(ang)).add(d.scale(Math.sin(ang)));
            Vec3 side=UP.cross(radial).normalize();
            double width=r*(.18+(i%2)*.045);
            Vec3 p=c.add(radial.scale(r*.62*pull)).add(UP.scale(r*(.44-.58*f+(i%3-1)*.22)));
            Vec3 upper=p.add(UP.scale(r*.55)),lower=p.add(UP.scale(-r*.46));
            Vec3 left=p.add(side.scale(width)),right=p.subtract(side.scale(width));
            face(m,v,upper,right,lower,left,SHADOW,a*.28f);
            face(m,v,upper,left,lower,right,AETHER,a*.17f);
            beam(m,v,left,upper,.025,PALE,a*.9f);
            beam(m,v,upper,right,.021,GOLD,a*.84f);
            beam(m,v,right,lower,.014,AETHER,a*.72f);
            beam(m,v,lower,left,.014,GOLD,a*.62f);
        }
        for(int i=0;i<12;i++){
            double t=(i+.35)/12,angle=i*2.399963;
            double h=r*(.84-1.7*((f*1.25+t)%1));
            Vec3 p=c.add(d.scale(Math.sin(angle)*r*.32)).add(s.scale(Math.cos(angle)*r*.32)).add(0,h,0);
            double w=.023+r*.012;
            jewel(m,v,p,d,s,w,w*2.4,GOLD,a*.70f);
        }
    }

    /** A translucent block-bodied temporal snapshot, anchored at the
     * previous position instead of shooting a blade from the weapon. */
    private static void echo(Matrix4fc m,VertexConsumer v,Vec3 c,Vec3 d,Vec3 s,double r,double f,float a){
        float op=a*(float)(1-.75*smooth(f));
        Vec3 tilt=c.add(d.scale(.12*(1-f)));
        double stride=Math.sin(f*3.0+.7)*.15;
        // Head and chest, arm/leg segments with a real side silhouette.
        ghostBox(m,v,local(tilt,d,s,0,1.58,0),d,s,.24,.24,.25,op);
        ghostBox(m,v,local(tilt,d,s,0,1.12,0),d,s,.31,.30,.16,op);
        ghostBox(m,v,local(tilt,d,s,-.41,1.13,stride),d,s,.095,.34,.11,op*.92f);
        ghostBox(m,v,local(tilt,d,s,.41,1.13,-stride),d,s,.095,.34,.11,op*.92f);
        ghostBox(m,v,local(tilt,d,s,-.16,.47,-stride),d,s,.14,.36,.14,op*.9f);
        ghostBox(m,v,local(tilt,d,s,.16,.47,stride),d,s,.14,.36,.14,op*.9f);
        // Inlaid golden memory veins, no conical projectile/trail.
        beam(m,v,local(tilt,d,s,-.22,1.35,.17),local(tilt,d,s,.22,.94,.17),.019,PALE,op*.86f);
        beam(m,v,local(tilt,d,s,-.22,.94,.17),local(tilt,d,s,.22,1.35,.17),.019,PALE,op*.86f);
        for(int j=0;j<7;j++){
            double u=(j+.4)/7;
            Vec3 p=local(c,d,s,Math.sin(j*2.4)*.47,u*1.9,-.11-f*.38);
            jewel(m,v,p,d,s,.035,.09,GOLD,op*.70f);
        }
    }
    private static void ghostBox(Matrix4fc m,VertexConsumer v,Vec3 c,Vec3 d,Vec3 s,double x,double y,double z,float a){
        Vec3[] b=new Vec3[8];
        for(int i=0;i<4;i++){
            double xx=(i==0||i==3?-1:1)*x,zz=(i<2?-1:1)*z;
            b[i]=local(c,d,s,xx,-y,zz);b[i+4]=local(c,d,s,xx,y,zz);
        }
        for(int i=0;i<4;i++){
            int j=(i+1)%4;
            face(m,v,b[i],b[j],b[j+4],b[i+4],i%2==0?SHADOW:AETHER,a*.19f);
            beam(m,v,b[i],b[i+4],.017,i%2==0?GOLD:PALE,a*.72f);
            beam(m,v,b[i+4],b[j+4],.014,IVORY,a*.63f);
            beam(m,v,b[i],b[j],.012,GLASS,a*.52f);
        }
        face(m,v,b[4],b[5],b[6],b[7],AETHER,a*.23f);
        face(m,v,b[0],b[3],b[2],b[1],DARK,a*.14f);
    }

    /** End of Ages: fixed stasis architecture, immense suspended vessel,
     * eight carved obelisks and actual vertical sheets of arrested time. */
    private static void sanctuary(Matrix4fc m,VertexConsumer v,Vec3 c,Vec3 d,Vec3 s,double r,double f,float a){
        Vec3 base=c.add(0,-.92,0);
        double w=r*.59,height=r*.86;
        float settle=(float)smooth(f*5.5),pulse=glow(f);
        for(int i=0;i<4;i++){
            Vec3 root=corner(base,d,s,i,w,0),top=root.add(0,height,0);
            obelisk(m,v,root,d,s,r*.075,height,settle,a);
            Vec3 other=corner(base,d,s,(i+1)%4,w,0);
            Vec3 topOther=other.add(0,height,0);
            Vec3 crown=top.lerp(topOther,.5).add(0,height*.16,0);
            beam(m,v,top,crown,.075,DARK,a*.81f);
            beam(m,v,crown,topOther,.075,DARK,a*.81f);
            beam(m,v,top.add(0,.04,0),crown.add(0,.04,0),.035,IVORY,a*.9f);
            beam(m,v,crown.add(0,.04,0),topOther.add(0,.04,0),.035,IVORY,a*.9f);
            Vec3 midpoint=root.lerp(other,.5);
            obelisk(m,v,midpoint,d,s,r*.044,height*.53,settle,a*.72f);
            // Two sides of glass and faint hanging runes leave the battlefield readable.
            Vec3 wallBottom=root.lerp(other,.12).add(0,.2,0),wallEnd=root.lerp(other,.88).add(0,.2,0);
            Vec3 wallTop=wallBottom.add(0,height*.79,0),wallTopEnd=wallEnd.add(0,height*.79,0);
            face(m,v,wallBottom,wallEnd,wallTopEnd,wallTop,GLASS,a*.062f*settle);
            for(int k=0;k<7;k++){
                double u=(k+.5)/7;
                Vec3 bottom=wallBottom.lerp(wallEnd,u),tip=wallTop.lerp(wallTopEnd,u);
                double stop=.40+.45*Math.sin(k*2.6+i);
                beam(m,v,bottom.lerp(tip,.09),bottom.lerp(tip,Math.max(.25,stop)),.020,GOLD,a*.24f);
                jewel(m,v,bottom.lerp(tip,.63+.08*Math.cos(k)),d,s,.06,.16,AETHER,a*.65f*pulse);
            }
        }
        // An axial hourglass taller than the caster, with glass panels and sand
        // sculpture. Unlike a magic ring its volume is readable from any angle.
        hourglass(m,v,base.add(0,height*.43,0),d,s,r*.26,height*.41,f,a);
        // Suspended time crystals at the corners drift only a little vertically.
        for(int i=0;i<4;i++){
            Vec3 p=corner(base,d,s,i,w*.67,height*.61+.13*Math.sin(f*9+i));
            jewel(m,v,p,d,s,.20,.68,PALE,a*.86f);
            jewel(m,v,p,d,s,.13,.48,AETHER,a*.80f);
        }
    }

    /** Collapse travels inward as fragmented glass and rising dust, NEVER
     * an expanding halo. Each pane folds into the center of its fixed domain. */
    private static void collapse(Matrix4fc m,VertexConsumer v,Vec3 c,Vec3 d,Vec3 s,double r,double f,float a){
        Vec3 base=c.add(0,-.65,0);
        double w=r*.59,h=r*.69;
        for(int k=0;k<4;k++){
            Vec3 a0=corner(base,d,s,k,w,0),b0=corner(base,d,s,(k+1)%4,w,0);
            Vec3 horizontal=b0.subtract(a0).normalize(),normal=UP.cross(horizontal).normalize();
            for(int row=0;row<4;row++)for(int col=0;col<4;col++){
                double seed=Math.sin(17*row+31*col+13*k);
                double u=(col+.5)/4.0,y=(row+.5)*h/4;
                Vec3 p=a0.lerp(b0,u).add(0,y,0);
                double fold=smooth(f)*(.63+.22*seed);
                p=p.lerp(c.add(0,h*.20,0),fold).add(normal.scale(seed*.25*f));
                double wid=w*.19*(1-.78*f),hei=h*.105*(1-.72*f);
                Vec3 x=horizontal.scale(wid),v0=UP.scale(hei),skew=normal.scale(wid*Math.sin(f*4+row+col));
                Vec3 q0=p.subtract(x).subtract(v0),q1=p.add(x).subtract(v0).add(skew),
                     q2=p.add(x).add(v0).add(skew),q3=p.subtract(x).add(v0);
                face(m,v,q0,q1,q2,q3,(row+col)%2==0?BRONZE:GLASS,a*.19f);
                beam(m,v,q0,q2,.016,GOLD,a*.68f);
                beam(m,v,q0,q1,.025,PALE,a*.81f);
                beam(m,v,q3,q2,.019,AETHER,a*.59f);
            }
        }
        for(int j=0;j<38;j++){
            double ang=j*2.399963,u=(j+.6)/38;
            Vec3 p=local(base,d,s,Math.cos(ang)*w*(1-f)*u,h*(u+f*.28),Math.sin(ang)*w*(1-f)*u);
            double size=.028+.050*(1-u);
            jewel(m,v,p,d,s,size,size*2.45,j%4==0?AETHER:GOLD,a*.68f);
        }
    }

    /** Faceted solid metal pillar with bright engraved channels and
     * tapering caps. Width never inflates. */
    private static void obelisk(Matrix4fc m,VertexConsumer v,Vec3 c,Vec3 d,Vec3 s,double width,double h,float build,float a){
        double height=h*(.72+.28*build); // vertical reveal, not radial expansion
        prism(m,v,c,d,s,width*1.45,width*1.27,.20,BRONZE,a*.88f);
        prism(m,v,c.add(0,.20,0),d,s,width*1.05,width*.88,.22,DARK,a*.86f);
        prism(m,v,c.add(0,.42,0),d,s,width,width*.84,Math.max(.12,height-.84),BRONZE,a*.80f);
        prism(m,v,c.add(0,height-.4,0),d,s,width*.88,width*1.12,.18,GOLD,a*.90f);
        prism(m,v,c.add(0,height-.22,0),d,s,width*1.12,width*.54,.22,DARK,a*.94f);
        jewel(m,v,c.add(0,height+.16,0),d,s,width*.68,.38,PALE,a*.94f);
        for(int i=0;i<4;i++){
            Vec3 n=corner(c,d,s,i,width*.89,.51);
            beam(m,v,n,n.add(0,height-.98,0),.026,GOLD,a*.88f);
            Vec3 inward=n.subtract(c).multiply(1,0,1).normalize().scale(-width*.20);
            beam(m,v,n.add(inward),n.add(inward).add(0,height-.98,0),.014,AETHER,a*.65f);
            for(int j=0;j<5;j++){
                Vec3 cut=n.add(0,(height-.91)*(j+.5)/5,0);
                beam(m,v,cut,cut.add(inward).add(0,.10,0),.017,IVORY,a*.77f);
            }
        }
    }

    /** Squared-off hourglass with beveled gold endcaps, transparent
     * glass hour chambers, suspended sand column and engraved corner rails. */
    private static void hourglass(Matrix4fc m,VertexConsumer v,Vec3 c,Vec3 d,Vec3 s,double w,double h,double f,float a){
        double neck=w*.13,bottom=-h,top=h;
        prism(m,v,c.add(0,bottom-.11,0),d,s,w*1.15,w*1.08,.15,DARK,a*.92f);
        prism(m,v,c.add(0,bottom+.04,0),d,s,w*1.08,w*.93,.12,GOLD,a*.91f);
        prism(m,v,c.add(0,top-.15,0),d,s,w*.93,w*1.08,.12,GOLD,a*.91f);
        prism(m,v,c.add(0,top-.03,0),d,s,w*1.08,w*1.15,.15,DARK,a*.92f);
        for(int j=0;j<4;j++){
            Vec3 lo=corner(c,d,s,j,w,bottom+.14),hi=corner(c,d,s,j,w,top-.15);
            beam(m,v,lo,hi,.053,BRONZE,a*.91f);
            beam(m,v,lo.lerp(c,.025),hi.lerp(c,.025),.027,PALE,a*.93f);
            Vec3 j0=corner(c,d,s,(j+1)%4,w,bottom+.14),j1=corner(c,d,s,(j+1)%4,w,top-.15);
            Vec3 n0=corner(c,d,s,j,neck,0),n1=corner(c,d,s,(j+1)%4,neck,0);
            face(m,v,hi,j1,n1,n0,AETHER,a*.14f);face(m,v,lo,j0,n1,n0,GLASS,a*.18f);
            beam(m,v,hi,n0,.022,IVORY,a*.69f);beam(m,v,n0,lo,.022,IVORY,a*.69f);
        }
        // Sand as actual faceted solid trapezoids, not a generic aura.
        double remaining=1-.72*smooth(f),fill=.16+.58*smooth(f);
        prism(m,v,c.add(0,top-h*.74,0),d,s,w*.28,w*.75*remaining+.15,h*.30,GOLD,a*.78f);
        prism(m,v,c.add(0,bottom+.18,0),d,s,w*.79,w*.12,h*fill*.63,GOLD,a*.89f);
        beam(m,v,c.add(0,h*.24,0),c.add(0,-h*(.76-.44*fill),0),.045,IVORY,a*.83f);
        for(int i=0;i<18;i++){
            double t=(f*2.6+i/18.0)%1;
            Vec3 grain=c.add(0,h*.20-t*h*.84,0).add(s.scale(Math.sin(i*2.4)*neck*.60)).add(d.scale(Math.cos(i*2.4)*neck*.60));
            jewel(m,v,grain,d,s,.024+w*.014,.053+w*.033,PALE,a*.81f);
        }
    }

    /** Tapering square prism; faces and bevel line are deliberately
     * distinct, so the structure reads as a solid three-dimensional object. */
    private static void prism(Matrix4fc m,VertexConsumer v,Vec3 c,Vec3 d,Vec3 s,double w0,double w1,double h,int color,float a){
        for(int i=0;i<4;i++){
            Vec3 x=corner(c,d,s,i,w0,0),y=corner(c,d,s,(i+1)%4,w0,0);
            Vec3 z=corner(c,d,s,(i+1)%4,w1,h),q=corner(c,d,s,i,w1,h);
            face(m,v,x,y,z,q,i%2==0?color:dim(color,.73),a*.76f);
            beam(m,v,q,z,.015,GOLD,a*.56f);
        }
        face(m,v,corner(c,d,s,0,w1,h),corner(c,d,s,1,w1,h),corner(c,d,s,2,w1,h),corner(c,d,s,3,w1,h),color,a*.73f);
        face(m,v,corner(c,d,s,0,w0,0),corner(c,d,s,3,w0,0),corner(c,d,s,2,w0,0),corner(c,d,s,1,w0,0),dim(color,.60),a*.72f);
    }
    private static int dim(int color,double factor){return ((int)((color>>16&255)*factor)<<16)|((int)((color>>8&255)*factor)<<8)|(int)((color&255)*factor);}
    private static void jewel(Matrix4fc m,VertexConsumer v,Vec3 c,Vec3 d,Vec3 s,double w,double h,int color,float a){
        Vec3 top=c.add(0,h,0),bottom=c.add(0,-h,0);
        for(int j=0;j<4;j++){
            Vec3 p=corner(c,d,s,j,w,0),q=corner(c,d,s,(j+1)%4,w,0);
            face(m,v,top,p,q,top,j%2==0?color:dim(color,.65),a*.76f);
            face(m,v,bottom,q,p,bottom,j%2==0?dim(color,.64):color,a*.73f);
            if(j%2==0)beam(m,v,top,p,.010,IVORY,a*.77f);
        }
    }
    private static void beam(Matrix4fc m,VertexConsumer v,Vec3 a,Vec3 b,double w,int color,float alpha){
        Vec3 direction=b.subtract(a);
        if(direction.lengthSqr()<1e-8||alpha<=0)return;
        Vec3 n=direction.normalize();
        Vec3 axis=n.cross(Math.abs(n.y)>.9?new Vec3(1,0,0):UP).normalize().scale(w);
        Vec3 other=n.cross(axis).normalize().scale(w);
        ribbon(m,v,a,b,axis,color,alpha);ribbon(m,v,a,b,other,color,alpha);
    }
    private static void ribbon(Matrix4fc m,VertexConsumer v,Vec3 a,Vec3 b,Vec3 off,int col,float alpha){
        face(m,v,a.add(off),b.add(off),b.subtract(off),a.subtract(off),col,alpha);
    }
    private static void face(Matrix4fc m,VertexConsumer v,Vec3 a,Vec3 b,Vec3 c,Vec3 d,int color,float alpha){
        quad(m,v,a,b,c,d,color,alpha);quad(m,v,d,c,b,a,color,alpha);
    }
    private static void quad(Matrix4fc m,VertexConsumer v,Vec3 a,Vec3 b,Vec3 c,Vec3 d,int color,float alpha){
        float r=((color>>16)&255)/255f,g=((color>>8)&255)/255f,blue=(color&255)/255f;
        vertex(m,v,a,r,g,blue,alpha);vertex(m,v,b,r,g,blue,alpha);vertex(m,v,c,r,g,blue,alpha);vertex(m,v,d,r,g,blue,alpha);
    }
    private static void vertex(Matrix4fc m,VertexConsumer v,Vec3 p,float r,float g,float b,float a){
        v.addVertex(m,(float)p.x,(float)p.y,(float)p.z).setColor(r,g,b,a);
    }
}

