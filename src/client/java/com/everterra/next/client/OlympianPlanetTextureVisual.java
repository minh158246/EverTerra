package com.everterra.next.client;

import com.everterra.next.mining.OlympianChaosReborn;
import com.everterra.next.mining.OlympianSpellVisualPayload;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;

/** Original UV-mapped miniature planets. Used by the separate emissive textured render pass. */
public final class OlympianPlanetTextureVisual {
    private static final Identifier[] TEXTURES={
        Identifier.fromNamespaceAndPath("everterra_next","textures/effect/planet_rocky.png"),
        Identifier.fromNamespaceAndPath("everterra_next","textures/effect/planet_giant.png"),
        Identifier.fromNamespaceAndPath("everterra_next","textures/effect/planet_ice.png")
    };
    private static final int[] DEAD={20,42,64};
    private static final Vec3 LIGHT=new Vec3(-.6,.82,-.48).normalize();
    private OlympianPlanetTextureVisual(){}
    public static Identifier texture(int planet){return TEXTURES[Math.clamp(planet,0,2)];}
    public static double size(int index,double age){
        double base=new double[]{1.06,1.38,.99}[Math.clamp(index,0,2)];
        return base*(.44+.56*Math.min(1,age/7.0));
    }
    public static void draw(PoseStack.Pose pose,VertexConsumer vertices,OlympianSpellVisualPayload p,double age,Vec3 c,int planet){
        if(planet<0||planet>=3||p.kind()!=1||p.style()!=19||age>=DEAD[planet])return;
        Vec3 at=OlympianChaosReborn.starPoint(c,p.radius(),planet,age);
        double r=size(planet,age),rotation=age*(planet==1?.021:.032)+planet*1.78;
        double tilt=planet==1?.50:planet==2?.32:.19;
        // 48×24 sphere, continuous equirectangular UV seam; per-vertex hand-authored directional shading.
        int lon=48,lat=24;
        float alpha=(float)Math.clamp(.57+age*.17,0,1);
        for(int y=0;y<lat;y++)for(int x=0;x<lon;x++){
            float u=x/(float)lon,U=(x+1)/(float)lon;
            float top=1-y/(float)lat,bottom=1-(y+1)/(float)lat;
            double a=-Math.PI/2+y*Math.PI/lat,b=-Math.PI/2+(y+1)*Math.PI/lat;
            double t=x*Math.PI*2/lon+rotation,q=(x+1)*Math.PI*2/lon+rotation;
            Vec3 n0=normal(a,t,tilt),n1=normal(b,t,tilt),n2=normal(b,q,tilt),n3=normal(a,q,tilt);
            vertex(pose,vertices,at.add(n0.scale(r)),n0,u,top,alpha);
            vertex(pose,vertices,at.add(n1.scale(r)),n1,u,bottom,alpha);
            vertex(pose,vertices,at.add(n2.scale(r)),n2,U,bottom,alpha);
            vertex(pose,vertices,at.add(n3.scale(r)),n3,U,top,alpha);
        }
    }
    private static Vec3 normal(double lat,double lon,double tilt){
        double y=Math.sin(lat),h=Math.cos(lat),x=h*Math.cos(lon),z=h*Math.sin(lon);
        return new Vec3(x*Math.cos(tilt)-y*Math.sin(tilt),x*Math.sin(tilt)+y*Math.cos(tilt),z);
    }
    private static void vertex(PoseStack.Pose pose,VertexConsumer v,Vec3 at,Vec3 n,float u,float w,float alpha){
        double sun=.28+.72*Math.max(0,n.dot(LIGHT));
        int r=(int)(255*sun),g=(int)(249*sun),b=(int)(255*(.10+.90*sun));
        int color=((int)(255*alpha)<<24)|(r<<16)|(g<<8)|b;
        v.addVertex(pose,(float)at.x,(float)at.y,(float)at.z).setColor(color).setUv(u,w)
            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT)
            .setNormal(pose,(float)n.x,(float)n.y,(float)n.z);
    }
}
