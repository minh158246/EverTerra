package com.everterra.next.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.everterra.next.c9.C9View;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import static com.everterra.next.client.ApeironGeometry.*;

/** A dedicated, textured landmark mesh. The generated atlas is luminance-only; the
 * biome palette, local lighting and distance haze remain deterministic vertex tints.
 * No additional chunk loads, particles, animated blocks or material passes. */
final class C9HorizonMesh {
    static final Identifier ATLAS=Identifier.parse("everterra_next:textures/entity/yggdrasil_horizon.png");
    // Native position/texture/color shader has no automatic entity fog.
    // C9 already computes distance haze in world-space, so the background depth
    // can remain behind nearby terrain without losing its material.
    static final net.minecraft.client.renderer.rendertype.RenderType BACKGROUND =
        net.minecraft.client.renderer.rendertype.RenderType.create("c9_horizon",
            net.minecraft.client.renderer.rendertype.RenderSetup.builder(
                net.minecraft.client.renderer.RenderPipelines.register(
                    com.mojang.renderpearl.api.pipeline.RenderPipeline.builder(
                        net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED_SNIPPET)
                    .withLocation(Identifier.parse("everterra_next:pipeline/c9_horizon"))
                    .withCull(false)
                    .withDepthStencilState(com.mojang.renderpearl.api.pipeline.DepthStencilState.DEFAULT)
                    .withColorTargetState(com.mojang.renderpearl.api.pipeline.ColorTargetState.DEFAULT)
                    .build()))
                .withTexture("Sampler0",ATLAS).createRenderSetup());
    static void init() { /* initialize pipeline before resource loading */ }
    private final PoseStack.Pose pose;
    private final VertexConsumer vertices;
    private final boolean textured;
    private final HorizonProjection projection;
    private final double farPlane;
    C9HorizonMesh(PoseStack.Pose pose,VertexConsumer vertices,boolean textured,HorizonProjection projection,double farPlane){
        this.pose=pose;this.vertices=vertices;this.textured=textured;this.projection=projection;this.farPlane=farPlane;
    }
    // Positions are eye-relative, before the current frame's pose. An exact
    // hit can reuse them even when the player turns. Never cache world, pose,
    // buffer, or transit animation. Overflow falls back to immediate drawing.
    private record Key(Vec3 eye,C9View view,double near,double far,boolean textured,boolean overview){}
    private static final class Batch {
        Key ready;
        int used;
        int[] data=new int[6*4096];
        void append(float x,float y,float z,float u,float v,int color){
            if(used<0)return;
            if(used==data.length){
                if(used>=6*262144){used=-1;return;}
                data=java.util.Arrays.copyOf(data,used*2);
            }
            data[used++]=Float.floatToRawIntBits(x);data[used++]=Float.floatToRawIntBits(y);
            data[used++]=Float.floatToRawIntBits(z);data[used++]=Float.floatToRawIntBits(u);
            data[used++]=Float.floatToRawIntBits(v);data[used++]=color;
        }
    }
    private static final ThreadLocal<Batch> LAST=ThreadLocal.withInitial(Batch::new);
    private final Batch batch=LAST.get();
    private Key key;
    boolean replay(Vec3 eye,C9View view,double near,boolean overview){
        key=new Key(eye,view,near,farPlane,textured,overview);
        if(!key.equals(batch.ready)){
            batch.ready=null;
            batch.used=0;
            return false;
        }
        int[] a=batch.data;
        for(int i=0;i<batch.used;i+=6)
            submit(Float.intBitsToFloat(a[i]),Float.intBitsToFloat(a[i+1]),Float.intBitsToFloat(a[i+2]),
                Float.intBitsToFloat(a[i+3]),Float.intBitsToFloat(a[i+4]),a[i+5]);
        return true;
    }
    void finish(){if(batch.used>=0)batch.ready=key;}
    private void submit(float x,float y,float z,float u,float v,int color){
        if(textured)vertices.addVertex(pose,x,y,z).setUv(u,v).setColor(color);
        else vertices.addVertex(pose.pose(),x,y,z).setColor(color>>16&255,color>>8&255,color&255,color>>>24);
    }
    private static int tile(int color){
        int r=color>>16&255,g=color>>8&255,b=color&255;
        if(g>r*1.045&&g>b*.91)return 1;
        if(b>r*1.18&&g>r*1.17)return 2;
        if(Math.abs(r-g)<12&&Math.abs(g-b)<16)return 2;
        return 0;
    }
    private void point(Vec3 p,int rgb,float alpha,int tile,double u,double v){
        double len=p.length(),k=len<1e-6?1:projection.skyDepth(len,farPlane)/len;
        float x=(float)(p.x*k),y=(float)(p.y*k),z=(float)(p.z*k);
        int tx=tile&1,ty=tile>>1;
        boolean farBearer=key!=null&&key.view().bearer()&&(key.overview()||len/projection.scale()>2800);
        float U=farBearer?.77f:(float)((tx+.020+.960*u)*.5);
        float V=farBearer?.76f:(float)((ty+.020+.960*v)*.5);
        int color=(Math.round(255*Math.clamp(alpha,0,1))<<24)|(rgb&0xffffff);
        batch.append(x,y,z,U,V,color);
        submit(x,y,z,U,V,color);
    }
    void q(Vec3 a,Vec3 b,Vec3 c,Vec3 d,int color,float alpha){quad(a,b,c,d,color,alpha,tile(color));}
    void quad(Vec3 a,Vec3 b,Vec3 c,Vec3 d,int color,float alpha,int tile){
        if(alpha<.012f)return;
        // This proxy writes at far depth, behind real blocks. Keep a small overlap
        // with the physical limb at the seam; rejecting a whole long face for one
        // near corner removed entire support segments. Preserve the legacy rule
        // for worlds that never opted into Realm Bearer.
        boolean bearer=key!=null&&key.view().bearer();
        double inner=projection.loaded()*projection.scale()*(bearer?.32:.90);
        double cutoff=inner*inner;
        boolean an=a.x*a.x+a.z*a.z<cutoff,bn=b.x*b.x+b.z*b.z<cutoff;
        boolean cn=c.x*c.x+c.z*c.z<cutoff,dn=d.x*d.x+d.z*d.z<cutoff;
        if(bearer?(an&&bn&&cn&&dn):(an||bn||cn||dn))return;
        // A face nearly through the eye cannot be projected safely. Local blocks
        // cover this tiny region; leave it to the native renderer.
        if(bearer&&Math.min(Math.min(a.lengthSqr(),b.lengthSqr()),Math.min(c.lengthSqr(),d.lengthSqr()))<4*projection.scale()*projection.scale())return;
        Vec3 n=unit(b.subtract(a).cross(d.subtract(a)));
        // Fullbright keeps the distant representation readable; shade explicitly with
        // the surface normal so the vertical bark, rounded branches and undersides differ.
        double light=.76+.24*Math.abs(n.x*.52+n.y*.78+n.z*.35);
        if(n.y<-.2)light*=.84;
        int tint=mix(0x242019,color,light);
        if(textured)tint=mix(tint,switch(tile){case 1->0x77956a;case 2->0xb8bcc2;default->0xb9a181;},.065);
        point(a,tint,alpha,tile,0,1);point(b,tint,alpha,tile,0,0);
        point(c,tint,alpha,tile,1,0);point(d,tint,alpha,tile,1,1);
        // Both debug quads and the textured background pipeline are two-sided.
        // Do not emit the same face twice. This frees budget for rounded foliage.
    }
    void beam(Vec3 a,Vec3 b,double radius,int color,float alpha,int sectors){
        if(radius<.001||a.distanceToSqr(b)<1e-9)return;
        var plane=basis(b.subtract(a));
        for(int i=0;i<sectors;i++){
            Vec3 u=plane.point(i*TAU/sectors,radius,0),v=plane.point((i+1)*TAU/sectors,radius,0);
            q(a.add(u),b.add(u),b.add(v),a.add(v),mix(color,0xb79c77,.08*(i%2)),alpha);
        }
    }
    /** Shared rings follow the true curved branch axis instead of separate disconnected prisms. */
    void branch(Vec3 a,Vec3 b,double angleA,double angleB,double radiusA,double radiusB,
                int col,int fog,double mist,float alpha,int sectors,int phase){
        if(a.distanceToSqr(b)<1e-9)return;
        for(int i=0;i<sectors;i++){
            double u=i*TAU/sectors,v=(i+1)*TAU/sectors;
            double tint=.16+.30*(.5+.5*Math.sin(u))+.15*(.5+.5*Math.cos(u*3+phase*.74));
            quad(ring(a,angleA,radiusA,u,phase),ring(b,angleB,radiusB,u,phase),
                ring(b,angleB,radiusB,v,phase),ring(a,angleA,radiusA,v,phase),
                mix(mix(col,0x94734f,tint*.67),fog,mist),alpha,0);
        }
    }
    private Vec3 ring(Vec3 c,double angle,double r,double theta,int phase){
        double w=r*(1+.08*Math.sin(3*theta+phase*.81)+.035*Math.cos(7*theta+phase));
        return c.add(-Math.sin(angle)*w*Math.cos(theta),w*Math.sin(theta),Math.cos(angle)*w*Math.cos(theta));
    }
}
