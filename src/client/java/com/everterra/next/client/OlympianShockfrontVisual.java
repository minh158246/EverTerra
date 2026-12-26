package com.everterra.next.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4fc;

/** A radial blast is a travelling curved volume, not an expanding flat line.
 * Independent sector phases, a rolled-over luminous crest and trailing hot gas
 * make the edge fragment and dissipate instead of disappearing simultaneously. */
public final class OlympianShockfrontVisual {
    public static final Identifier TEXTURE=Identifier.fromNamespaceAndPath("everterra_next","textures/effect/shockfront_noise.png");
    private static final int N=112;
    private static final double TAU=Math.PI*2;
    private static final int[][] PALETTE={
        {0x4b200e,0xb45218,0xf7a02a,0xffe1a0,0xfff9e1},
        {0x200835,0x6122a0,0xc44dff,0xf0b4ff,0xf5e6ff},
        {0x0e2866,0x2455cf,0x479bff,0x93e1ff,0xdaf6ff},
        {0x083c54,0x0d7e9b,0x4ebbc9,0xa0eef2,0xd8f9ff},
        {0x370812,0x8d1530,0xf1444a,0xff9e63,0xffe4ae}};
    private static final double[] RANK={-1.62,-1.00,-.46,-.06,.24,.56};
    private static final double[] LIFT={.02,.16,.67,1.0,.42,.03};
    private static final double[] OPACITY={0,.24,.66,.98,.49,0};
    private static long geometryFrames, textureFrames;
    public static long geometryFrames(){return geometryFrames;}
    public static long textureFrames(){return textureFrames;}
    private OlympianShockfrontVisual(){}
    private static double smooth(double a){a=Math.clamp(a,0,1);return a*a*(3-2*a);}
    private static double hash(int n){double v=Math.sin(n*13.371+17.12)*43758.5453;return v-Math.floor(v);}
    private static double localPhase(double t,double angle){return Math.clamp(t+(Math.sin(angle*5+.2)+Math.sin(angle*11-1.1))*.019,0,1);}
    private static double radius(double max,double f){return max*(.08+.92*(1-Math.pow(1-f,2.15)));}
    private static double width(double max,double f){return Math.clamp(max*(.095+.065*Math.sin(Math.PI*f)),.12,1.20);}
    private static double height(double max,double f){return Math.clamp(max*.125,.23,1.60)*(.35+.65*Math.sin(Math.PI*Math.pow(f,.73)));}
    private static float fade(double f,double a,float alpha){
        double cutoff=.78+.15*(.5+.5*Math.sin(a*7+.5))+.06*Math.sin(a*13-2);
        return (float)(alpha*smooth(f/.11)*(1-smooth((f-cutoff)/Math.max(.03,1-cutoff))));
    }
    private static Vec3 at(Vec3 c,double max,double f,double a,int row){
        double t=localPhase(f,a); double r=radius(max,t),w=width(max,t),h=height(max,t);
        double turbulent=.62*Math.sin(a*7-t*9)+.21*Math.sin(a*19+t*14)+.17*Math.sin(a*37-t*21);
        double rolling=.70+.30*Math.sin(a*9+.8-t*8);
        double radial=Math.max(.04,r+w*(RANK[row]+.24*turbulent+Math.sin(a*4+t*5)*.18));
        double y=LIFT[row]*h*rolling+.06+.13*h*turbulent;
        return c.add(Math.cos(a)*radial,y,Math.sin(a)*radial);
    }
    public static void draw(Matrix4fc m,VertexConsumer v,Vec3 c,double max,double f,int theme,float alpha){
        if(f<0||f>=1||max<.25||alpha<.01)return;
        geometryFrames++;
        int[] colors=PALETTE[Math.clamp(theme,0,4)];
        // Smooth gradient through thick hot volume, no opaque annular wall.
        for(int i=0;i<N;i++){
            double a=i*TAU/N,b=(i+1)*TAU/N;
            float aa=fade(f,a,alpha),bb=fade(f,b,alpha);
            for(int j=0;j<RANK.length-1;j++){
                int c0=colors[Math.min(4,j)],c1=colors[Math.min(4,j+1)];
                Vec3 A=at(c,max,f,a,j),B=at(c,max,f,b,j),C=at(c,max,f,b,j+1),D=at(c,max,f,a,j+1);
                vertex(m,v,A,c0,aa*(float)OPACITY[j]*.83f);vertex(m,v,B,c0,bb*(float)OPACITY[j]*.83f);
                vertex(m,v,C,c1,bb*(float)OPACITY[j+1]*.83f);vertex(m,v,D,c1,aa*(float)OPACITY[j+1]*.83f);
            }
            // Thin folded, broken filaments integrated into the crest, not another ring.
            double shimmer=.50+.50*Math.sin(a*23+f*20);
            if(shimmer>.24){
                Vec3 A=at(c,max,f,a,3).add(0,.035,0),B=at(c,max,f,b,3).add(0,.035,0);
                Vec3 C=at(c,max,f,b,2).lerp(B,.78).add(0,.025,0),D=at(c,max,f,a,2).lerp(A,.78).add(0,.025,0);
                vertex(m,v,A,colors[4],aa*(float)shimmer);vertex(m,v,B,colors[4],bb*(float)shimmer);
                vertex(m,v,C,colors[2],0);vertex(m,v,D,colors[2],0);
            }
        }
        // Individual 3D hot wisps with unequal speeds and life, tethered to moving crest.
        for(int i=0;i<24;i++){
            double a=(i+hash(i*3)*.75)*TAU/24,t=Math.max(0,f-(hash(i+49)*.08));
            double r=radius(max,t),w=width(max,t),h=height(max,t);
            float vis=fade(t,a,alpha)*(.52f+.40f*(float)hash(i*5))* (float)(1-smooth((f-.62-hash(i)*.26)/.38));
            if(vis<.02f)continue;
            Vec3 out=new Vec3(Math.cos(a),0,Math.sin(a)),side=new Vec3(-out.z,0,out.x);
            Vec3 root=c.add(out.scale(r-w*.75)).add(0,.08,0);
            Vec3 shoulder=c.add(out.scale(r-w*.20)).add(side.scale(w*(hash(i+7)-.5))).add(0,h*(.50+hash(i+66)*.42),0);
            Vec3 crest=c.add(out.scale(r+w*(.15+hash(i+36)*.35))).add(side.scale(w*.21)).add(0,h*(.9+hash(i*7)*.55),0);
            Vec3 flank=side.scale(w*(.06+hash(i*11)*.12));
            vertex(m,v,root,colors[1],0);vertex(m,v,shoulder.add(flank),colors[2],vis*.72f);vertex(m,v,crest,colors[4],vis);vertex(m,v,shoulder.subtract(flank),colors[3],vis*.8f);
            vertex(m,v,root,colors[1],0);vertex(m,v,shoulder.subtract(flank),colors[3],vis*.8f);vertex(m,v,crest,colors[4],vis);vertex(m,v,shoulder.add(flank),colors[2],vis*.72f);
        }
    }
    /** Textured upper surface uses a generated 512x128 emissive turbulence map. */
    public static void drawTextured(PoseStack.Pose pose,VertexConsumer v,Vec3 c,double max,double f,int theme,float alpha){
        if(f<0||f>=1||alpha<.01)return;
        textureFrames++;
        int[] colors=PALETTE[Math.clamp(theme,0,4)];
        for(int i=0;i<N;i++){
            double a=i*TAU/N,b=(i+1)*TAU/N;
            float aa=fade(f,a,alpha),bb=fade(f,b,alpha);
            // Repeats align across the seam; no stretched single streak.
            float u0=i/(float)N*4,u1=(i+1)/(float)N*4;
            // UV texture wrap may clamp under some texture backends, so repeat in each quadrant explicitly.
            u0=(i%28)/28f;u1=(i%28+1)/28f;
            for(int j=1;j<=3;j++){
                Vec3 A=at(c,max,f,a,j).add(0,.025,0),B=at(c,max,f,b,j).add(0,.025,0),C=at(c,max,f,b,j+1).add(0,.025,0),D=at(c,max,f,a,j+1).add(0,.025,0);
                Vec3 normal=B.subtract(A).cross(D.subtract(A)).normalize();
                if(normal.lengthSqr()<1e-8)normal=new Vec3(0,1,0);
                float w0=(j-1)/3f,w1=j/3f;
                int c0=colors[Math.min(4,j+1)],c1=colors[Math.min(4,j+2)];
                tex(pose,v,A,u0,w0,c0,aa*.88f,normal);tex(pose,v,B,u1,w0,c0,bb*.88f,normal);tex(pose,v,C,u1,w1,c1,bb*.90f,normal);tex(pose,v,D,u0,w1,c1,aa*.90f,normal);
                normal=normal.scale(-1);
                tex(pose,v,D,u0,w1,c1,aa*.90f,normal);tex(pose,v,C,u1,w1,c1,bb*.90f,normal);tex(pose,v,B,u1,w0,c0,bb*.88f,normal);tex(pose,v,A,u0,w0,c0,aa*.88f,normal);
            }
        }
    }
    private static void vertex(Matrix4fc m,VertexConsumer v,Vec3 p,int col,float a){v.addVertex(m,(float)p.x,(float)p.y,(float)p.z).setColor(((col>>16)&255)/255f,((col>>8)&255)/255f,(col&255)/255f,Math.clamp(a,0,1));}
    private static void tex(PoseStack.Pose pose,VertexConsumer v,Vec3 p,float u,float w,int rgb,float alpha,Vec3 n){
        int color=(Math.round(Math.clamp(alpha,0,1)*255)<<24)|rgb;
        v.addVertex(pose,(float)p.x,(float)p.y,(float)p.z).setColor(color).setUv(u,w).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose,(float)n.x,(float)n.y,(float)n.z);
    }
}
