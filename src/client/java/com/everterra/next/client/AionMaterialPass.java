package com.everterra.next.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;

/** Standalone native item material pass for Aion. Caller scopes it to a
 * held or world skill callback; original high-resolution etched materials. */
public final class AionMaterialPass {
    public static final Identifier ATLAS=Identifier.fromNamespaceAndPath("everterra_next","textures/item/aion_native_materials.png");
    private record Pass(PoseStack.Pose pose,boolean emissive){}
    private static final ThreadLocal<Pass> MATERIAL=new ThreadLocal<>();
    private record Scene(double phase,double lx,double ly,double lz){}
    private static final ThreadLocal<Scene> SCENE=new ThreadLocal<>();
    private static final ThreadLocal<Boolean> CAGE_VISIBILITY=new ThreadLocal<>();
    /** Only mechanical cage ribs/hoops/bars use local camera-near visibility. No global transparency change. */
    public static void withCageVisibility(Runnable draw){Boolean old=CAGE_VISIBILITY.get();CAGE_VISIBILITY.set(Boolean.TRUE);try{draw.run();}finally{if(old==null)CAGE_VISIBILITY.remove();else CAGE_VISIBILITY.set(old);}}
    /** World-only deterministic animated highlight scope. Game age, not wall time. */
    public static void withScene(double age,int mode,Runnable draw){Scene old=SCENE.get();double theta=.55+mode*.20+age*.013;SCENE.set(new Scene(-age*.14+mode*.76,Math.cos(theta)*.68,.74,Math.sin(theta)*.68));try{draw.run();}finally{if(old==null)SCENE.remove();else SCENE.set(old);}}
    private AionMaterialPass(){}
    public static void with(PoseStack.Pose pose,boolean emissive,Runnable draw){
        Pass old=MATERIAL.get();MATERIAL.set(new Pass(pose,emissive));
        try{draw.run();}finally{if(old==null)MATERIAL.remove();else MATERIAL.set(old);}
    }
    private static int material(int c){
        int r=c>>16&255,g=c>>8&255,b=c&255;
        int high=Math.max(r,Math.max(g,b));
        if(high<90)return 0; // shadow alloy
        if(r>=235&&g>=130&&g<=194&&b<135)return 8; // amber time energy
        if(b>r*1.24&&g>r*1.23&&g>100)return 4; // cyan
        if(b>g*1.20&&r>g*1.07&&b>100)return 6; // paradox violet
        if(b>g*1.18&&b>r*1.14&&b>100)return 5; // chrono blue
        if(r>g*1.07&&g>b*1.25)return 3; // structural gold
        if(high>222&&b>=r&&g>=r&&b-r<35)return 7; // white energy
        if(r>=g&&g>=b&&high>=165)return 1; // ivory plating
        return 2; // polished silver
    }
    /** Returns false only outside an item pass. True means the custom
     * geometry callback should not emit its ordinary position/color quad. */
    public static boolean quad(VertexConsumer v,Vec3 a,Vec3 b,Vec3 c,Vec3 d,int color,float opacity){return quad(v,a,b,c,d,color,opacity,0,1);}
    public static boolean quad(VertexConsumer v,Vec3 a,Vec3 b,Vec3 c,Vec3 d,int color,float opacity,double from,double to){
        Pass pass=MATERIAL.get();if(pass==null)return false;
        if(opacity<=.006f)return true;
        if(Boolean.TRUE.equals(CAGE_VISIBILITY.get()))opacity*=localVisibility(a,b,c,d);
        if(opacity<=.006f)return true;
        int tile=material(color);boolean light=tile>=4||opacity<.90f;
        if(pass.emissive()!=light)return true;
        Vec3 n=b.subtract(a).cross(d.subtract(a)).normalize();if(n.lengthSqr()<1e-7)n=new Vec3(0,1,0);
        float u0=(float)((tile%4*256+3+250*from)/1024.0),u1=(float)((tile%4*256+3+250*to)/1024.0);
        float w0=(float)((tile/4*256+3)/1024.0),w1=(float)((tile/4*256+253)/1024.0);
        int packed=light?LightCoordsUtil.FULL_BRIGHT:LightCoordsUtil.pack(12,12);
        if(tile>=4){int target=switch(tile){case 4->0xa0feff;case 5->0x76baff;case 6->0xc49aff;case 8->0xffcb72;default->0xffffff;};color=AionGeometry.mix(color,target,.50);opacity=Math.min(1,opacity*1.30f);}
        Scene scene=SCENE.get();if(scene!=null)color=sheen(color,tile,n,(a.x+b.x+c.x+d.x)*.25,(a.y+b.y+c.y+d.y)*.25,(a.z+b.z+c.z+d.z)*.25,scene);
        int rgba=((int)(Math.clamp(opacity,0,1)*255)<<24)|(color&0xffffff);
        vertex(pass.pose(),v,a,n,u0,w1,rgba,packed);
        vertex(pass.pose(),v,b,n,u1,w1,rgba,packed);
        vertex(pass.pose(),v,c,n,u1,w0,rgba,packed);
        vertex(pass.pose(),v,d,n,u0,w0,rgba,packed);
        return true;
    }
    /** Conservative nearest AABB bound for an individual emitted quad in camera-relative coordinates. The entire distant surface is unchanged. No ray cast, no allocation. */
    static float localVisibility(Vec3 a,Vec3 b,Vec3 c,Vec3 d){
        double minX=Math.min(Math.min(a.x,b.x),Math.min(c.x,d.x)),maxX=Math.max(Math.max(a.x,b.x),Math.max(c.x,d.x));
        double minY=Math.min(Math.min(a.y,b.y),Math.min(c.y,d.y)),maxY=Math.max(Math.max(a.y,b.y),Math.max(c.y,d.y));
        double minZ=Math.min(Math.min(a.z,b.z),Math.min(c.z,d.z)),maxZ=Math.max(Math.max(a.z,b.z),Math.max(c.z,d.z));
        double x=Math.max(0,Math.max(minX,-maxX)),y=Math.max(0,Math.max(minY,-maxY)),z=Math.max(0,Math.max(minZ,-maxZ));
        double sq=x*x+y*y+z*z;if(sq>=9)return 1;
        double t=Math.clamp((Math.sqrt(sq)-.85)/2.15,0,1);return (float)(.08+.92*t*t*(3-2*t));
    }
    /** A small view-aware analytic reflection: normal and view vectors from actual 3D quads, a slowly rotating virtual light and a traveling narrow highlight. No fake bloom or external shader. */
    private static int sheen(int color,int tile,Vec3 normal,double x,double y,double z,Scene scene){
        double len=Math.sqrt(x*x+y*y+z*z),vx=0,vy=0,vz=1;
        if(len>.001){vx=-x/len;vy=-y/len;vz=-z/len;}
        double lx=scene.lx,ly=scene.ly,lz=scene.lz;
        double hx=lx+vx,hy=ly+vy,hz=lz+vz,hl=Math.sqrt(hx*hx+hy*hy+hz*hz);
        double ndv=Math.abs(normal.x*vx+normal.y*vy+normal.z*vz);
        double ndh=hl>.001?Math.abs((normal.x*hx+normal.y*hy+normal.z*hz)/hl):0;
        double fr=1-Math.clamp(ndv,0,1),fresnel=fr*fr*fr,q=Math.clamp(ndh,0,1),q2=q*q,q4=q2*q2,spec=q4*q4*q4*q2;
        // Slowly moving highlights travel along each 3D surface, not one broad constant white wash.
        double wave=.5+.5*Math.sin(x*.24+y*.31+z*.21+scene.phase);wave=wave*wave*wave*wave;
        int base,target;double shine;
        if(tile>=4){base=switch(tile){case 4->0x16d7f4;case 5->0x3a7dff;case 6->0xb253f2;case 8->0xff9c36;default->0xd6edff;};
            target=switch(tile){case 4->0xbdfaff;case 5->0xb3d9ff;case 6->0xefbaff;case 8->0xffe3a3;default->0xffffff;};
            int vivid=AionGeometry.mix(color,base,tile==7?.48:.68);shine=.05+.30*spec+.28*fresnel+.20*wave;return AionGeometry.mix(vivid,target,Math.min(.76,shine));}
        base=switch(tile){case 0->0x192239;case 1->0xbacde1;case 2->0x8198b8;default->0xc48a36;};
        target=tile==3?0xffe5a8:tile==0?0x7497c6:0xf6fbff;
        int metal=AionGeometry.mix(color,base,tile==0?.56:.42);
        double dark=.71+.17*Math.abs(normal.x*lx+normal.y*ly+normal.z*lz);metal=AionGeometry.shade(metal,dark);
        shine=(tile==0?.035:.06)+(tile==0?.34:.56)*spec+.13*fresnel+.13*wave;
        return AionGeometry.mix(metal,target,Math.min(.80,shine));
    }
    private static void vertex(PoseStack.Pose pose,VertexConsumer v,Vec3 p,Vec3 n,float u,float w,int rgba,int light){
        v.addVertex(pose,(float)p.x,(float)p.y,(float)p.z).setColor(rgba).setUv(u,w)
            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose,(float)n.x,(float)n.y,(float)n.z);
    }
}
