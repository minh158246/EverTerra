package com.everterra.next.client;

import com.mojang.blaze3d.vertex.*;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.LightningBoltRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4fc;

/** Seeded three-dimensional branching leaders, bright cores and soft colored coronas.
 * Uses Minecraft's native lightning render layer; no shaders or screen-flash override. */
public final class LightningVisuals {
    public record Style(boolean arcane,int flashLife,int strength){}
    public static final RenderStateDataKey<Style> STYLE=RenderStateDataKey.create(()->"everterra:lightning_style");
    private static final Style VANILLA=new Style(false,1,0);
    private LightningVisuals(){}
    public static void submit(LightningBoltRenderState state,PoseStack pose,SubmitNodeCollector nodes){
        Style style=state.getDataOrDefault(STYLE,VANILLA);
        long seed=state.seed;
        float age=state.ageInTicks;
        float intensity=style.flashLife()>=0? (style.flashLife()>=1?1f:.66f) : (style.arcane()?.22f:style.strength()>0?.12f:.045f);
        nodes.submitCustomGeometry(pose,RenderTypes.lightning(),(p,v)->render(p.pose(),v,seed,age,style.arcane(),intensity,style.strength()));
    }
    private static double signed(RandomSource r){return r.nextDouble()*2-1;}
    private static void render(Matrix4fc m,VertexConsumer v,long seed,float age,boolean arcane,float alpha,int strength){
        RandomSource r=RandomSource.createThreadLocalInstance(seed);
        int n=strength==2?42:36; float scale=strength==2?1.78f:strength==1?1.35f:1f;
        Vec3[] p=new Vec3[n+1];p[0]=Vec3.ZERO;
        double x=0,z=0,y=0;
        double windX=signed(r)*.7,windZ=signed(r)*.7;
        for(int i=1;i<=n;i++){
            y+=2.7+r.nextDouble()*1.8;
            x+=windX+signed(r)*(arcane?2.6:3.4);
            z+=windZ+signed(r)*(arcane?2.6:3.4);
            p[i]=new Vec3(x,y,z);
        }
        // Initial leader advances sky-to-ground, then the actual return stroke lights the whole branch.
        int lowest=age<.50f?(int)((1-age/.50f)*(n-1)):0;
        for(int i=lowest;i<n;i++) {
            float width=(arcane?.22f:.17f)*scale*(1f-.36f*i/n);
            segment(m,v,p[i],p[i+1],width,alpha,arcane);
        }
        for(int i=5;i<n-3;i+=(strength==2?2:3)+r.nextInt(strength==2?3:4)){
            Vec3 start=p[i];
            double angle=r.nextDouble()*Math.PI*2;
            double dx=Math.cos(angle),dz=Math.sin(angle);
            int count=3+r.nextInt(6);
            Vec3 a=start;
            for(int j=0;j<count;j++){
                Vec3 b=a.add(dx*(1.1+r.nextDouble()*2.5)+signed(r)*1.4,-(1.1+r.nextDouble()*2.9),dz*(1.1+r.nextDouble()*2.5)+signed(r)*1.4);
                if(i>=lowest&&b.y>.2)segment(m,v,a,b,(arcane?.12f:.095f)*scale*(1f-.66f*j/count),alpha*.78f,arcane);
                if(j==1&&b.y>5&&r.nextBoolean()){
                    Vec3 c=b.add(dz*3,-2,-dx*3),d=c.add(dx*2+dz,-3,dz*2-dx);
                    if(i>=lowest){segment(m,v,b,c,.036f,alpha*.61f,arcane);segment(m,v,c,d,.018f,alpha*.4f,arcane);}
                }
                a=b;
            }
        }
        if((arcane||strength==2)&&lowest==0){
            // Violet residual discharges crawling out from the exact point of contact.
            double spin=age*.38;
            float groundAlpha=alpha*(arcane?.72f:.48f);
            for(int ray=0;ray<6;ray++){
                double a=ray*Math.PI/3+spin;
                Vec3 prev=new Vec3(0,.14,0);
                for(int j=1;j<=5;j++){
                    double radius=j*.49*(arcane?1:1.45),turn=a+signed(r)*.22;
                    Vec3 next=new Vec3(Math.cos(turn)*radius,.12+r.nextDouble()*.28,Math.sin(turn)*radius);
                    segment(m,v,prev,next,.073f*(1-j*.12f),groundAlpha, arcane);
                    prev=next;
                }
            }
        }
    }
    static void segment(Matrix4fc m,VertexConsumer v,Vec3 a,Vec3 b,float radius,float intensity,boolean arcane){
        Vec3 d=b.subtract(a);
        if(d.lengthSqr()<.0001)return;
        Vec3 u=d.cross(Math.abs(d.y)>d.length()*.92?new Vec3(1,0,0):new Vec3(0,1,0)).normalize();
        Vec3 w=d.cross(u).normalize();
        // Three layered bands: soft outer glow, colored corona, pale hot core.
        float[] rgb=arcane?new float[]{.54f,.22f,1f}:new float[]{.36f,.65f,1f};
        for(int band=0;band<3;band++){
            float size=radius*(band==0?4.0f:band==1?1.95f:1f);
            float r=band==2?(arcane?.91f:.94f):rgb[0],g=band==2?(arcane?.73f:.98f):rgb[1],blue=1f;
            float alpha=intensity*(band==0?.11f:band==1?.27f:.86f);
            // Closed tube: no back-face gaps when viewing the bolt from another angle.
            Vec3 sideU,sideW;
            if(Math.abs(d.y)>=d.length()*.35){sideU=new Vec3(size,0,0);sideW=new Vec3(0,0,size);}
            else {sideU=u.scale(size);sideW=w.scale(size);}
            Vec3[] cross={sideU.add(sideW),sideU.subtract(sideW),sideU.scale(-1).subtract(sideW),sideW.subtract(sideU)};
            for(int k=0;k<4;k++){
                Vec3 c=cross[k],e=cross[(k+1)%4];
                vertex(m,v,a.add(c),r,g,blue,alpha);vertex(m,v,a.add(e),r,g,blue,alpha);
                vertex(m,v,b.add(e),r,g,blue,alpha);vertex(m,v,b.add(c),r,g,blue,alpha);
            }
        }
    }
    private static void ribbon(Matrix4fc m,VertexConsumer v,Vec3 a,Vec3 b,Vec3 side,float r,float g,float blue,float alpha){
        vertex(m,v,a.add(side),r,g,blue,alpha);vertex(m,v,a.subtract(side),r,g,blue,alpha);
        vertex(m,v,b.subtract(side),r,g,blue,alpha);vertex(m,v,b.add(side),r,g,blue,alpha);
    }
    private static void vertex(Matrix4fc m,VertexConsumer v,Vec3 p,float r,float g,float b,float a){
        v.addVertex(m,(float)p.x,(float)p.y,(float)p.z).setColor(r,g,b,a);
    }
}