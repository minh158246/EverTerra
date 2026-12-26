package com.everterra.next.client;
import com.everterra.next.mining.OlympianSpellVisualPayload;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;

/** 256px temporal cut surfaces and underworld-rift interior, matching the 3D hit geometry. */
public final class OlympianTemporalTextureVisual {
    public static final Identifier BLADE=Identifier.fromNamespaceAndPath("everterra_next","textures/effect/temporal_blade.png");
    public static final Identifier RIFT=Identifier.fromNamespaceAndPath("everterra_next","textures/effect/tartarus_rift.png");
    private static final Vec3 UP=new Vec3(0,1,0);
    private OlympianTemporalTextureVisual(){}
    public static void draw(PoseStack.Pose pose,VertexConsumer v,OlympianSpellVisualPayload p,double age,Vec3 c){
        double f=Math.clamp(age/p.duration(),0,1),r=p.radius();float a=(float)Math.clamp(Math.min(.55+age*.22,(1-f)*5),0,1);int color=(Math.round(a*255)<<24)|0xffffff;
        Vec3 forward=p.direction().normalize(),side=UP.cross(forward).normalize();if(side.lengthSqr()<.01)side=new Vec3(1,0,0);
        Vec3 vertical=forward.cross(side).normalize();double progress=f*f*(3-2*f);
        if(p.kind()==0&&p.style()==13){
            Vec3 head=c.add(forward.scale((progress*2-1)*r));Vec3 old=null,oldInner=null;
            for(int j=0;j<=64;j++){
                double t=j/64.0,u=t*2-1,shape=Math.sin(Math.PI*t);
                Vec3 edge=head.add(side.scale(u*2.65)).add(vertical.scale(1.12*shape+.98*u)).subtract(forward.scale(.75*Math.abs(u)*Math.abs(u))).add(forward.scale(.026));
                Vec3 inner=edge.subtract(forward.scale(.58*shape+.025)).subtract(vertical.scale(.82*shape+.12));
                if(old!=null)strip(pose,v,old,edge,inner,oldInner,(j-1)/64f,j/64f,color);
                old=edge;oldInner=inner;
            }
        }else if(p.kind()==0&&p.style()==15){
            Vec3 d=new Vec3(forward.x,0,forward.z).normalize();if(d.lengthSqr()<.01)d=new Vec3(0,0,1);Vec3 s=UP.cross(d).normalize();
            Vec3 head=c.add(UP.scale(2*r*(1-progress)+.35));Vec3 old=null,oldInner=null;
            for(int i=0;i<=64;i++){double t=i/64.0,u=t*2-1,curve=Math.sin(Math.PI*t);
                Vec3 outer=head.add(s.scale(u*r*.86)).add(UP.scale(.48*r*Math.pow(Math.abs(u),1.7))).add(d.scale(.3*curve+.026));
                Vec3 inner=outer.add(UP.scale(.46*r*curve+.025)).subtract(d.scale(.16));
                if(old!=null)strip(pose,v,old,outer,inner,oldInner,(i-1)/64f,i/64f,color);old=outer;oldInner=inner;
            }
        }else if(p.kind()==4&&p.style()==8){
            Vec3 d=new Vec3(forward.x,0,forward.z).normalize();if(d.lengthSqr()<.01)d=new Vec3(0,0,1);Vec3 s=UP.cross(d).normalize();double open=Math.min(1,age/15)*r;
            Vec3 base=c.add(0,.035,0),x=d.scale(open),y=s.scale(open*.58);
            strip(pose,v,base.subtract(x).subtract(y),base.add(x).subtract(y),base.add(x).add(y),base.subtract(x).add(y),0,1,color);
        }
    }
    private static void strip(PoseStack.Pose pose,VertexConsumer v,Vec3 a,Vec3 b,Vec3 c,Vec3 d,float u0,float u1,int color){
        Vec3 n=b.subtract(a).cross(d.subtract(a)).normalize();if(n.lengthSqr()<.01)n=UP;
        vertex(pose,v,a,u0,0,n,color);vertex(pose,v,b,u1,0,n,color);vertex(pose,v,c,u1,1,n,color);vertex(pose,v,d,u0,1,n,color);
        vertex(pose,v,d,u0,1,n.scale(-1),color);vertex(pose,v,c,u1,1,n.scale(-1),color);vertex(pose,v,b,u1,0,n.scale(-1),color);vertex(pose,v,a,u0,0,n.scale(-1),color);
    }
    private static void vertex(PoseStack.Pose pose,VertexConsumer v,Vec3 p,float u,float w,Vec3 n,int color){
        v.addVertex(pose,(float)p.x,(float)p.y,(float)p.z).setColor(color).setUv(u,w).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose,(float)n.x,(float)n.y,(float)n.z);
    }
}
