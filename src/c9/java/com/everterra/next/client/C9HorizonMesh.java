package com.everterra.next.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.client.renderer.texture.OverlayTexture;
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
    private Vec3 background(Vec3 p){
        double len=p.length();
        return len<1e-6?p:p.scale(projection.skyDepth(len,farPlane)/len);
    }
    private static int tile(int color){
        int r=color>>16&255,g=color>>8&255,b=color&255;
        if(g>r*1.045&&g>b*.91)return 1;
        if(b>r*1.18&&g>r*1.17)return 2;
        if(Math.abs(r-g)<12&&Math.abs(g-b)<16)return 2;
        return 0;
    }
    private void point(Vec3 p,int rgb,float alpha,int tile,double u,double v,Vec3 n){
        p=background(p);
        if(!textured){
            vertices.addVertex(pose.pose(),(float)p.x,(float)p.y,(float)p.z)
                .setColor(rgb>>16&255,rgb>>8&255,rgb&255,Math.round(255*Math.clamp(alpha,0,1)));
            return;
        }
        int tx=tile&1,ty=tile>>1;
        float U=(float)((tx+.020+.960*u)*.5),V=(float)((ty+.020+.960*v)*.5);
        vertices.addVertex(pose,(float)p.x,(float)p.y,(float)p.z)
            .setUv(U,V).setColor((Math.round(255*Math.clamp(alpha,0,1))<<24)|rgb);
    }
    void q(Vec3 a,Vec3 b,Vec3 c,Vec3 d,int color,float alpha){quad(a,b,c,d,color,alpha,tile(color));}
    void quad(Vec3 a,Vec3 b,Vec3 c,Vec3 d,int color,float alpha,int tile){
        if(alpha<.012f)return;
        // Do not wrap a large background face through the local chunk volume.
        double inner=projection.loaded()*projection.scale()*.90;
        if(a.horizontalDistance()<inner||b.horizontalDistance()<inner||
           c.horizontalDistance()<inner||d.horizontalDistance()<inner)return;
        Vec3 n=unit(b.subtract(a).cross(d.subtract(a)));
        // Fullbright keeps the distant representation readable; shade explicitly with
        // the surface normal so the vertical bark, rounded branches and undersides differ.
        double light=.88+.12*Math.abs(n.x*.52+n.y*.78+n.z*.35);
        if(n.y<-.2)light*=.94;
        int tint=mix(0x242019,color,light);
        if(textured)tint=mix(tint,0xf5e4cc,.24);
        point(a,tint,alpha,tile,0,1,n);point(b,tint,alpha,tile,0,0,n);
        point(c,tint,alpha,tile,1,0,n);point(d,tint,alpha,tile,1,1,n);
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
                mix(mix(col,0xb59d70,tint),fog,mist),alpha,0);
        }
    }
    private Vec3 ring(Vec3 c,double angle,double r,double theta,int phase){
        double w=r*(1+.08*Math.sin(3*theta+phase*.81)+.035*Math.cos(7*theta+phase));
        return c.add(-Math.sin(angle)*w*Math.cos(theta),w*Math.sin(theta),Math.cos(angle)*w*Math.cos(theta));
    }
}
