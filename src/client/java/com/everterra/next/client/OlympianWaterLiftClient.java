package com.everterra.next.client;

import com.everterra.next.mining.OlympianWaterLift;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import net.minecraft.core.BlockPos;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;
import java.util.*;

/** Real volumetric surface using the Minecraft animated water sprite, not magic decals. */
public final class OlympianWaterLiftClient {
    private record Active(OlympianWaterLift.Packet packet,long received){}
    private static final Map<UUID,Active> ACTIVE=new LinkedHashMap<>();
    private record Spell(com.everterra.next.mining.OlympianSpellVisualPayload p,long start){}
    private static final List<Spell> SPELLS=new ArrayList<>();
    private static ClientLevel world;
    private static volatile int quads;
    private OlympianWaterLiftClient(){}
    public static int renderedQuads(){return quads;}
    public static double drawdown(ClientLevel level,double x,double z,double time){if(level!=world)return 0;double h=0;for(Active a:ACTIVE.values()){var p=a.packet;h+=OlympianWaterLift.drawdown(p.source(),p.radius(),x,z,p.age()+time-a.received,p.phase());}return h;}
    public static void addSpell(com.everterra.next.mining.OlympianSpellVisualPayload p,ClientLevel l){touch(l);if(SPELLS.size()>=8)SPELLS.remove(0);SPELLS.add(new Spell(p,l.getGameTime()));}
    public static void register(){
        ClientPlayNetworking.registerGlobalReceiver(OlympianWaterLift.Packet.TYPE,(packet,ctx)->{
            ClientLevel level=ctx.client().level;
            if(level==null||!packet.valid()||!level.dimension().identifier().toString().equals(packet.dimension()))return;
            touch(level);if(packet.phase()==3)ACTIVE.remove(packet.owner());else ACTIVE.put(packet.owner(),new Active(packet,level.getGameTime()));
        });
        ClientTickEvents.END_CLIENT_TICK.register(mc->{touch(mc.level);if(world!=null){ACTIVE.values().removeIf(f->world.getGameTime()-f.received>15);SPELLS.removeIf(f->world.getGameTime()-f.start>f.p.duration());}});
        LevelRenderEvents.COLLECT_SUBMITS.register(ctx->{
            var mc=Minecraft.getInstance();if(world==null||mc.level!=world||(ACTIVE.isEmpty()&&SPELLS.isEmpty())){quads=0;return;}
            Vec3 camera=ctx.levelState().cameraRenderState.pos;
            double time=world.getGameTime()+ctx.levelState().cameraRenderState.cameraEntityPartialTicks;
            var atlas=mc.getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS);
            var sprite=atlas.getSprite(Identifier.withDefaultNamespace("block/water_flow"));
            var spells=List.copyOf(SPELLS);
            var frame=List.copyOf(ACTIVE.values());
            var colorList=frame.stream().map(a->{int rgb=BiomeColors.getAverageWaterColor(world,BlockPos.containing(a.packet.source()));return 0xb8000000|(rgb&0xffffff);}).toList();
            ctx.submitNodeCollector().submitCustomGeometry(ctx.poseStack(),RenderTypes.translucentMovingBlock(),(pose,vertices)->{
                int rendered=0;
                for(int i=0;i<frame.size();i++){
                    Active a=frame.get(i);var f=a.packet;if(f.center().distanceToSqr(camera)>128*128)continue;
                    double t=Math.clamp(time-a.received,0,3);
                    Vec3 c=f.center().add(f.velocity().scale(t)).subtract(camera);
                    double age=f.age()+t,r=f.radius();int rgb=colorList.get(i);
                    // Rotating, subtly irregular volume with a connected rising neck.
                    rendered+=volume(pose,vertices,sprite,c,r,age,rgb,f.phase()==1,f.shape(),f.heading());
                    if(f.phase()==0&&age<24||f.phase()==2){
                        Vec3 root=f.source().subtract(camera);rendered+=neck(pose,vertices,sprite,root,c,r,age,rgb);
                    }
                }
                for(Spell sp:spells)rendered+=spell(pose,vertices,sprite,sp,time,camera);
                quads=rendered;
            });
        });
    }
    private static void touch(ClientLevel l){if(world!=l){world=l;ACTIVE.clear();SPELLS.clear();quads=0;}}
    private static int spell(PoseStack.Pose pose,VertexConsumer v,TextureAtlasSprite tex,Spell sp,double time,Vec3 camera){
        var p=sp.p;double age=time-sp.start;if(age<0||age>p.duration())return 0;
        Vec3 start=p.center().subtract(camera);Vec3 direction=p.direction();
        int color=0xb84b84d2;
        if(p.style()==8){
            double t=Math.clamp(age/24,0,1);Vec3 tip=start.add(direction.scale(p.radius()*t)),tail=start.add(direction.scale(Math.max(0,p.radius()*t-7)));
            double width=p.radius()<=7?.55:1.55;return body(pose,v,tex,tip,width,age,color,true)+neck(pose,v,tex,tail,tip,width*1.35,age,color);
        }
        // A broad crest draws up from the surface, bends forward, then moves across the sea.
        double phase=Math.clamp((age-8)/48,0,1),envelope=Math.min(1,Math.min(age/9,(p.duration()-age)/9));
        Vec3 center=start.add(direction.scale(p.radius()*phase));Vec3 side=new Vec3(-direction.z,0,direction.x).normalize();
        double width=Math.clamp((p.radius()-16)/3+2,3,8),height=Math.clamp(width*1.12,3,9)*envelope;int count=0;
        for(int j=0;j<18;j++){
            double a=-1+2.0*j/18,b=-1+2.0*(j+1)/18;
            for(int h=0;h<8;h++){
                double x=h/8.0,y=(h+1)/8.0;
                Vec3 p0=crest(center,side,direction,a,x,width,height,age),p1=crest(center,side,direction,b,x,width,height,age),p2=crest(center,side,direction,b,y,width,height,age),p3=crest(center,side,direction,a,y,width,height,age);
                Vec3 n=p1.subtract(p0).cross(p3.subtract(p0)).normalize();face(pose,v,tex,p0,p1,p2,p3,n,color);count++;
            }
        }
        return count;
    }
    private static Vec3 crest(Vec3 center,Vec3 side,Vec3 direction,double a,double h,double width,double height,double age){
        double edge=Math.sqrt(Math.max(0,1-a*a)),up=height*h*edge;
        double curving=height*(.65*h*h-.2*h)+.2*Math.sin(a*9-age*.14);
        return center.add(side.scale(a*width)).add(direction.scale(curving)).add(0,up,0);
    }
    private static int body(PoseStack.Pose pose,VertexConsumer v,TextureAtlasSprite tex,Vec3 center,double r,double age,int color,boolean flying){return volume(pose,v,tex,center,r,age,color,flying,1,new Vec3(0,0,1));}
    private static int volume(PoseStack.Pose pose,VertexConsumer v,TextureAtlasSprite tex,Vec3 center,double r,double age,int color,boolean flying,int shape,Vec3 heading){
        int count=0;
        int rings=r<1.2?14:24,segments=r<1.2?28:48;for(int j=0;j<rings;j++)for(int i=0;i<segments;i++){
            double a=i*Math.TAU/segments,b=(i+1)*Math.TAU/segments,t=-Math.PI/2+j*Math.PI/rings,u=t+Math.PI/rings;
            Vec3 p0=oriented(point(a,t,r,age,flying),shape,heading),p1=oriented(point(b,t,r,age,flying),shape,heading),p2=oriented(point(b,u,r,age,flying),shape,heading),p3=oriented(point(a,u,r,age,flying),shape,heading);
            Vec3 n=p1.subtract(p0).cross(p3.subtract(p0)).normalize();if(n.lengthSqr()<.01)n=p0.normalize();
            smoothFace(pose,v,tex,center,p0,p1,p2,p3,i,j,color);count++;
        }
        return count;
    }
    private static Vec3 oriented(Vec3 v,int shape,Vec3 d){if(shape!=2)return v;Vec3 z=new Vec3(d.x,0,d.z).normalize();if(z.lengthSqr()<.001)z=new Vec3(0,0,1);Vec3 x=new Vec3(-z.z,0,z.x);return x.scale(v.x*.85).add(z.scale(v.z*1.45)).add(0,v.y*.8,0);}
    private static Vec3 point(double a,double b,double r,double age,boolean flying){
        double wave=1+.07*Math.sin(a*5+b*4-age*.16)+.04*Math.cos(a*8-b*5+age*.22);
        double radial=r*Math.cos(b)*wave;return new Vec3(Math.cos(a)*radial,r*Math.sin(b)*(.84+.04*Math.sin(age*.2+a*3)),Math.sin(a)*radial*(flying?1.13:1));
    }
    private static int neck(PoseStack.Pose pose,VertexConsumer v,TextureAtlasSprite tex,Vec3 root,Vec3 center,double r,double age,int color){
        Vec3 end=center.add(0,-r*.4,0),d=end.subtract(root);if(d.lengthSqr()<.2||d.lengthSqr()>900)return 0;
        Vec3 dir=d.normalize();Vec3 u=dir.cross(new Vec3(1,0,0)).normalize();if(u.lengthSqr()<.01)u=dir.cross(new Vec3(0,0,1)).normalize();Vec3 w=dir.cross(u).normalize();
        for(int j=0;j<8;j++)for(int i=0;i<12;i++){
            double s=j/8.0,t=(j+1)/8.0,a=i*Math.TAU/12,b=(i+1)*Math.TAU/12;
            Vec3 p0=pipe(root,d,u,w,a,s,r,age),p1=pipe(root,d,u,w,b,s,r,age),p2=pipe(root,d,u,w,b,t,r,age),p3=pipe(root,d,u,w,a,t,r,age);
            face(pose,v,tex,p0,p1,p2,p3,p1.subtract(p0).cross(p3.subtract(p0)).normalize(),color);
        }
        return 96;
    }
    private static Vec3 pipe(Vec3 root,Vec3 d,Vec3 u,Vec3 w,double a,double t,double r,double age){
        double width=r*(.27+.42*Math.pow(1-t,2))*(1+.07*Math.sin(a*3+t*8-age*.18));
        double theta=a+t*.85+age*.025;
        return root.add(d.scale(t)).add(u.scale(Math.cos(theta)*width)).add(w.scale(Math.sin(theta)*width));
    }
    private static void smoothFace(PoseStack.Pose pose,VertexConsumer v,TextureAtlasSprite tex,Vec3 center,Vec3 a,Vec3 b,Vec3 c,Vec3 d,int i,int j,int color){
        float u0=tex.getU((i%8)/8f),u1=tex.getU((i%8+1)/8f),v0=tex.getV((j%6)/6f),v1=tex.getV((j%6+1)/6f);
        vertex(pose,v,center.add(a),u0,v0,a.normalize(),color);vertex(pose,v,center.add(b),u1,v0,b.normalize(),color);
        vertex(pose,v,center.add(c),u1,v1,c.normalize(),color);vertex(pose,v,center.add(d),u0,v1,d.normalize(),color);
        vertex(pose,v,center.add(d),u0,v1,d.normalize().scale(-1),color);vertex(pose,v,center.add(c),u1,v1,c.normalize().scale(-1),color);
        vertex(pose,v,center.add(b),u1,v0,b.normalize().scale(-1),color);vertex(pose,v,center.add(a),u0,v0,a.normalize().scale(-1),color);
    }
    private static void face(PoseStack.Pose pose,VertexConsumer v,TextureAtlasSprite tex,Vec3 a,Vec3 b,Vec3 c,Vec3 d,Vec3 n,int color){
        float u0=tex.getU0(),u1=tex.getU1(),v0=tex.getV0(),v1=tex.getV1();
        vertex(pose,v,a,u0,v0,n,color);vertex(pose,v,b,u1,v0,n,color);vertex(pose,v,c,u1,v1,n,color);vertex(pose,v,d,u0,v1,n,color);
        vertex(pose,v,d,u0,v1,n.scale(-1),color);vertex(pose,v,c,u1,v1,n.scale(-1),color);vertex(pose,v,b,u1,v0,n.scale(-1),color);vertex(pose,v,a,u0,v0,n.scale(-1),color);
    }
    private static void vertex(PoseStack.Pose pose,VertexConsumer v,Vec3 p,float u,float w,Vec3 n,int color){
        v.addVertex(pose,(float)p.x,(float)p.y,(float)p.z).setColor(color).setUv(u,w).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose,(float)n.x,(float)n.y,(float)n.z);
    }
}
