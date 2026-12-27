package com.everterra.next.client;

import com.everterra.next.boss.OlympusBossEntity;
import com.everterra.next.boss.TemporalCollapse;
import com.everterra.next.client.CollapseGeometry.P;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class CollapseVisual {
    public static final Identifier EFFECT=Identifier.fromNamespaceAndPath("everterra_next","temporal_fracture");
    static final Identifier TEXTURE=Identifier.fromNamespaceAndPath(EFFECT.getNamespace(),"textures/effect/"+EFFECT.getPath()+".png");
    static void draw(PoseStack.Pose pose,VertexConsumer v,Vec3 center,double age,Vec3 eye){
        CollapseGeometry.draw((a,b,c,d,rgb,alpha)->{
            int color=((int)(255*alpha)<<24)|rgb;
            P n=b.sub(a).cross(d.sub(a)).unit();
            put(pose,v,center,a,n,color,.03f,.03f);put(pose,v,center,b,n,color,.97f,.03f);
            put(pose,v,center,c,n,color,.97f,.97f);put(pose,v,center,d,n,color,.03f,.97f);
        },age,eye.distanceToSqr(center)<42*42);
    }
    private static void put(PoseStack.Pose pose,VertexConsumer v,Vec3 center,P p,P n,int color,float u,float w){
        v.addVertex(pose,(float)(p.x()+center.x),(float)(p.y()+center.y),(float)(p.z()+center.z))
            .setColor(color).setUv(u,w).setOverlay(OverlayTexture.NO_OVERLAY)
            .setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose,(float)n.x(),(float)n.y(),(float)n.z());
    }
    public static void shake(CameraRenderState camera){
        var game=Minecraft.getInstance();
        if(game.level==null||game.isPaused())return;
        double scale=game.options.screenEffectScale().get()*game.options.damageTiltStrength().get();
        if(scale<=0)return;
        Vec3 eye=camera.pos;
        double x=0,z=0;
        for(var boss:game.level.getEntitiesOfClass(OlympusBossEntity.class,new AABB(eye,eye).inflate(60),
            b->b.isAlive()&&!b.isChaos()&&b.attackIndex()==TemporalCollapse.INDEX)){
            double t=boss.attackTick()+camera.cameraEntityPartialTicks;
            double amp=TemporalCollapse.shake(t,eye.distanceTo(boss.attackTarget()));
            x+=amp*Math.sin(t*1.49);z+=amp*.61*Math.cos(t*1.98);
        }
        if(x!=0||z!=0)camera.viewRotationMatrix.rotateLocalX((float)Math.toRadians(scale*Math.clamp(x,-1.25,1.25)))
                .rotateLocalZ((float)Math.toRadians(scale*Math.clamp(z,-.8,.8)));
    }
}
