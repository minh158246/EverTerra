package com.everterra.next.client;

import com.everterra.next.mining.OlympianSpellVisualPayload;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;

/** Original 256px emissive textures on the actual inclined accretion and galaxy planes. */
public final class OlympianCosmicTextureVisual {
    public static final Identifier DISK=Identifier.fromNamespaceAndPath("everterra_next","textures/effect/stellar_accretion.png");
    public static final Identifier GALAXY=Identifier.fromNamespaceAndPath("everterra_next","textures/effect/spiral_nebula.png");
    private OlympianCosmicTextureVisual(){}
    public static void draw(PoseStack.Pose pose,VertexConsumer v,OlympianSpellVisualPayload p,double age,Vec3 c){
        double radius,tilt,angle;float alpha;
        double fade=Math.clamp(Math.min(age/9.0,(p.duration()-age)/10.0),0,1);
        if(p.style()==17){
            if(age>=96)return;
            double build=.28+.72*Math.min(1,age/9.0),collapse=age<=76?1:Math.max(.10,1-.90*Math.pow((age-76)/20,1.5));
            radius=1.9*build*collapse*2.85;tilt=.67;angle=.6+age*.007;alpha=(float)(.96*fade);
        }else if(p.style()==19){
            if(age>=78)return;
            radius=p.radius()*.66*(.35+.65*Math.min(1,age/10.0));tilt=.78;angle=.36+age*.007;alpha=(float)(.86*fade);
            c=c.add(0,1.35,0);
        }else return;
        Vec3 u=new Vec3(Math.cos(angle),0,Math.sin(angle)),w=new Vec3(-Math.sin(angle)*Math.cos(tilt),Math.sin(tilt),Math.cos(angle)*Math.cos(tilt));
        Vec3 n=u.cross(w).normalize();c=c.add(n.scale(.025));
        Vec3 a=c.subtract(u.scale(radius)).subtract(w.scale(radius)),b=c.add(u.scale(radius)).subtract(w.scale(radius)),d=c.subtract(u.scale(radius)).add(w.scale(radius)),e=c.add(u.scale(radius)).add(w.scale(radius));
        int color=(Math.round(alpha*255)<<24)|0xffffff;
        vertex(pose,v,a,0,0,n,color);vertex(pose,v,b,1,0,n,color);vertex(pose,v,e,1,1,n,color);vertex(pose,v,d,0,1,n,color);
        vertex(pose,v,d,0,1,n.scale(-1),color);vertex(pose,v,e,1,1,n.scale(-1),color);vertex(pose,v,b,1,0,n.scale(-1),color);vertex(pose,v,a,0,0,n.scale(-1),color);
    }
    private static void vertex(PoseStack.Pose pose,VertexConsumer v,Vec3 p,float u,float w,Vec3 n,int color){
        v.addVertex(pose,(float)p.x,(float)p.y,(float)p.z).setColor(color).setUv(u,w).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose,(float)n.x,(float)n.y,(float)n.z);
    }
}
