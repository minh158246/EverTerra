package com.everterra.next.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;

/** Standalone native item material pass for Aion. Caller scopes it to a
 * held model callback; ordinary skill debugQuads never enter this context. */
public final class AionMaterialPass {
    public static final Identifier ATLAS=Identifier.fromNamespaceAndPath("everterra_next","textures/item/aion_native_materials.png");
    private record Pass(PoseStack.Pose pose,boolean emissive){}
    private static final ThreadLocal<Pass> MATERIAL=new ThreadLocal<>();
    private AionMaterialPass(){}
    public static void with(PoseStack.Pose pose,boolean emissive,Runnable draw){
        Pass old=MATERIAL.get();MATERIAL.set(new Pass(pose,emissive));
        try{draw.run();}finally{if(old==null)MATERIAL.remove();else MATERIAL.set(old);}
    }
    private static int material(int c){
        int r=c>>16&255,g=c>>8&255,b=c&255;
        int high=Math.max(r,Math.max(g,b));
        if(high<90)return 0; // shadow alloy
        if(b>r*1.24&&g>r*1.23&&g>100)return 4; // cyan
        if(b>g*1.22&&b>r*1.18&&b>100)return 5; // chrono blue
        if(b>g*1.26&&r>g*1.12&&b>100)return 6; // paradox violet
        if(r>g*1.07&&g>b*1.25)return 3; // structural gold
        if(high>230&&b>=r&&g>=r&&b-r<28)return 7; // white energy
        if(r>=g&&g>=b&&high>=165)return 1; // ivory plating
        return 2; // polished silver
    }
    /** Returns false only outside an item pass. True means the custom
     * geometry callback should not emit its ordinary position/color quad. */
    public static boolean quad(VertexConsumer v,Vec3 a,Vec3 b,Vec3 c,Vec3 d,int color,float opacity){
        Pass pass=MATERIAL.get();if(pass==null)return false;
        if(opacity<=.006f)return true;
        int tile=material(color);boolean light=tile>=4||opacity<.90f;
        if(pass.emissive()!=light)return true;
        Vec3 n=b.subtract(a).cross(d.subtract(a)).normalize();if(n.lengthSqr()<1e-7)n=new Vec3(0,1,0);
        float u0=(float)((tile%4*64+1.5)/256.0),u1=(float)((tile%4*64+62.5)/256.0);
        float w0=(float)((tile/4*64+1.5)/256.0),w1=(float)((tile/4*64+62.5)/256.0);
        int packed=light?LightCoordsUtil.FULL_BRIGHT:LightCoordsUtil.pack(12,12);
        int rgba=((int)(Math.clamp(opacity,0,1)*255)<<24)|(color&0xffffff);
        vertex(pass.pose(),v,a,n,u0,w1,rgba,packed);
        vertex(pass.pose(),v,b,n,u1,w1,rgba,packed);
        vertex(pass.pose(),v,c,n,u1,w0,rgba,packed);
        vertex(pass.pose(),v,d,n,u0,w0,rgba,packed);
        return true;
    }
    private static void vertex(PoseStack.Pose pose,VertexConsumer v,Vec3 p,Vec3 n,float u,float w,int rgba,int light){
        v.addVertex(pose,(float)p.x,(float)p.y,(float)p.z).setColor(rgba).setUv(u,w)
            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose,(float)n.x,(float)n.y,(float)n.z);
    }
}
