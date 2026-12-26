package com.everterra.next.client;

import com.everterra.next.mining.OlympianSpellVisualPayload;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;
import java.util.*;

/** A real world-space earthquake scene: terrain-sampled native block slabs,
 * fractured surface, bounded local view shake. No persistent world changes. */
public final class OlympianEarthquakeVisual {
    private record Slab(Vec3 point,double angle,double width,double length,double height,double delay,Identifier tex){}
    private record Crack(Vec3 a,Vec3 b,double delay,double width){}
    private record Effect(OlympianSpellVisualPayload p,long born,List<Slab> slabs,List<Crack> cracks){}
    private static ClientLevel world;
    private static final List<Effect> ACTIVE=new ArrayList<>();
    private static volatile int slabsDrawn;
    private static long shakeFrames;
    private OlympianEarthquakeVisual(){}
    public static int renderedSlabs(){return slabsDrawn;}
    public static long shakeFrames(){return shakeFrames;}
    public static void markShake(){shakeFrames++;}
    public static void add(OlympianSpellVisualPayload p,ClientLevel level){
        if(level==null||p.kind()!=3||p.style()!=27)return;touch(level);
        if(ACTIVE.size()>=5)ACTIVE.remove(0);
        long seed=Double.doubleToLongBits(p.center().x*13.1+p.center().z*2.17+p.center().y*.07);
        Random rng=new Random(seed);List<Slab> slabs=new ArrayList<>();List<Crack> cracks=new ArrayList<>();
        double r=p.radius();int spokes=r>10?10:8,steps=r>10?6:5;
        double start=Math.atan2(p.direction().z,p.direction().x);
        for(int j=0;j<spokes;j++){
            double heading=start+j*Math.TAU/spokes+(.28*rng.nextDouble()-.14);
            Vec3 prev=surface(level,p.center(),p.center().x,p.center().z);
            for(int i=1;i<=steps;i++){
                double dist=r*i/steps,ang=heading+.15*Math.sin(i*1.8+j*1.1);
                Vec3 point=surface(level,p.center(),p.center().x+Math.cos(ang)*dist,p.center().z+Math.sin(ang)*dist);
                if(point==null){prev=null;continue;}
                double delay=4+(p.duration()-7)*dist/r;
                if(prev!=null)cracks.add(new Crack(prev,point,Math.max(4,delay-3),.22+.28*rng.nextDouble()));
                prev=point;
                // Alternating slabs sit on opposite sides of the actual fissure.
                for(int side:new int[]{-1,1}){
                    double shift=.72+rng.nextDouble()*.7;
                    Vec3 q=surface(level,p.center(),point.x-Math.sin(ang)*shift*side,point.z+Math.cos(ang)*shift*side);
                    if(q==null)continue;
                    double width=.58+rng.nextDouble()*.55,length=.76+rng.nextDouble()*.63;
                    double h=(r>10?1.25:0.80)+rng.nextDouble()*(r>10?1.35:.9);
                    slabs.add(new Slab(q,ang+.3*rng.nextDouble(),width,length,h,delay+side*.7,texture(level,q)));
                    if(slabs.size()>=104)break;
                }
            }
        }
        ACTIVE.add(new Effect(p,level.getGameTime(),List.copyOf(slabs),List.copyOf(cracks)));
    }
    private static Vec3 surface(ClientLevel l,Vec3 ref,double x,double z){
        int ix=(int)Math.floor(x),iz=(int)Math.floor(z),y=(int)Math.floor(ref.y);
        for(int off=3;off>=-5;off--){
            BlockPos floor=new BlockPos(ix,y+off-1,iz);if(!l.isLoaded(floor))return null;
            var state=l.getBlockState(floor);if(state.isAir()||!state.getFluidState().isEmpty()||state.getCollisionShape(l,floor).isEmpty())continue;
            if(!l.getBlockState(floor.above()).getCollisionShape(l,floor.above()).isEmpty())continue;
            return new Vec3(x,floor.getY()+1.015,z);
        }
        return null;
    }
    private static Identifier texture(ClientLevel l,Vec3 q){
        String id=BuiltInRegistries.BLOCK.getKey(l.getBlockState(BlockPos.containing(q.add(0,-.16,0))).getBlock()).getPath();
        String tex=id.contains("grass")?"grass_block_top":id.contains("sand")?"sand":id.contains("dirt")||id.contains("mud")?"dirt":
                id.contains("polished_deepslate")?"polished_deepslate":id.contains("deepslate")?"deepslate":id.contains("netherrack")?"netherrack":id.contains("snow")?"snow":id.contains("gravel")?"gravel":"stone";
        return Identifier.withDefaultNamespace("block/"+tex);
    }
    private static void touch(ClientLevel l){if(world!=l){world=l;ACTIVE.clear();slabsDrawn=0;}}
    public static void register(){
        ClientTickEvents.END_CLIENT_TICK.register(mc->{touch(mc.level);if(world!=null)ACTIVE.removeIf(e->world.getGameTime()-e.born>e.p.duration()+20);});
        LevelRenderEvents.COLLECT_SUBMITS.register(ctx->{
            var mc=Minecraft.getInstance();if(world==null||world!=mc.level||ACTIVE.isEmpty()){slabsDrawn=0;return;}
            Vec3 cam=ctx.levelState().cameraRenderState.pos;double time=world.getGameTime()+ctx.levelState().cameraRenderState.cameraEntityPartialTicks;
            var effects=ACTIVE.stream().filter(e->e.p.center().distanceToSqr(cam)<96*96).toList();
            var atlas=mc.getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS);
            ctx.submitNodeCollector().submitCustomGeometry(ctx.poseStack(),RenderTypes.debugQuads(),(pose,v)->{
                for(Effect e:effects){double age=time-e.born;
                    for(Crack c:e.cracks){if(age<c.delay||age>e.p.duration()+16)continue;
                        double f=Math.clamp((age-c.delay)/4,0,1),fade=Math.clamp((e.p.duration()+16-age)/9,0,1);
                        Vec3 a=c.a.subtract(cam),b=c.b.subtract(cam),d=b.subtract(a),side=new Vec3(-d.z,0,d.x).normalize().scale(c.width*f);
                        Vec3 a0=a.add(side.scale(.18)),a1=a.subtract(side.scale(.18)),b0=b.add(side),b1=b.subtract(side);
                        colored(pose,v,a0,b0,b1,a1,(int)(225*fade)<<24|0x150f0c);
                        colored(pose,v,a0,b0,b0.add(side.scale(.38)).add(0,.07,0),a0.add(0,.04,0),(int)(210*fade)<<24|0x6c5945);
                    }
                }
            });
            ctx.submitNodeCollector().submitCustomGeometry(ctx.poseStack(),RenderTypes.solidMovingBlock(),(pose,v)->{
                int count=0;
                for(Effect e:effects){double age=time-e.born;
                    for(Slab slab:e.slabs){double t=age-slab.delay;if(t<0||t>20)continue;
                        double lift=slab.height*Math.pow(Math.sin(Math.PI*Math.clamp(t/20,0,1)),.78);
                        if(lift<.08)continue;
                        TextureAtlasSprite tex=atlas.getSprite(slab.tex);
                        renderSlab(pose,v,tex,slab,cam,lift,t);count++;
                    }
                }
                slabsDrawn=count;
            });
        });
    }
    private static void renderSlab(PoseStack.Pose pose,VertexConsumer v,TextureAtlasSprite tex,Slab slab,Vec3 cam,double rise,double age){
        Vec3 c=slab.point.subtract(cam),axis=new Vec3(Math.cos(slab.angle),0,Math.sin(slab.angle)),side=new Vec3(-axis.z,0,axis.x);
        Vec3[] bottom=new Vec3[5],top=new Vec3[5];
        for(int j=0;j<5;j++){
            double a=j*Math.TAU/5+.17,irregular=.82+.16*Math.sin(j*2.37+slab.angle);
            Vec3 local=axis.scale(Math.cos(a)*slab.length*irregular).add(side.scale(Math.sin(a)*slab.width*irregular));
            bottom[j]=c.add(local.scale(.86)).add(0,-.10,0);
            double tilt=.27*rise*Math.sin(a+slab.angle);
            top[j]=c.add(local).add(axis.scale(.13*rise)).add(0,rise+tilt,0);
        }
        Vec3 topCenter=c.add(axis.scale(.13*rise)).add(0,rise,0);
        for(int j=0;j<5;j++){int n=(j+1)%5;Vec3 normal=top[n].subtract(top[j]).cross(topCenter.subtract(top[j])).normalize();if(normal.y<0)normal=normal.scale(-1);
            face(pose,v,tex,top[j],top[n],topCenter,topCenter,normal,0xffe2e2e2);
            Vec3 sideN=bottom[n].subtract(bottom[j]).cross(top[j].subtract(bottom[j])).normalize();
            int shade=175+Math.round(35*(float)Math.cos(j*1.2));int col=0xff000000|(shade<<16)|(shade<<8)|shade;
            face(pose,v,tex,bottom[j],bottom[n],top[n],top[j],sideN,col);
        }
    }
    private static void colored(PoseStack.Pose pose,VertexConsumer v,Vec3 a,Vec3 b,Vec3 c,Vec3 d,int color){
        for(Vec3 x:new Vec3[]{a,b,c,d})v.addVertex(pose.pose(),(float)x.x,(float)x.y,(float)x.z).setColor(color);
    }
    private static void face(PoseStack.Pose pose,VertexConsumer v,TextureAtlasSprite t,Vec3 a,Vec3 b,Vec3 c,Vec3 d,Vec3 n,int color){
        vertex(pose,v,a,t.getU0(),t.getV0(),n,color);vertex(pose,v,b,t.getU1(),t.getV0(),n,color);vertex(pose,v,c,t.getU1(),t.getV1(),n,color);vertex(pose,v,d,t.getU0(),t.getV1(),n,color);
    }
    private static void vertex(PoseStack.Pose p,VertexConsumer v,Vec3 x,float u,float w,Vec3 n,int c){
        v.addVertex(p,(float)x.x,(float)x.y,(float)x.z).setColor(c).setUv(u,w).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(p,(float)n.x,(float)n.y,(float)n.z);
    }
    /** Local 0.4–2.5 degree quake shake; never alters player look/position or global tick rate. */
    public static Vec3 shake(Vec3 cam,double partial){
        if(world==null)return Vec3.ZERO;
        double now=world.getGameTime()+partial;double roll=0,pitch=0;
        for(Effect e:ACTIVE){
            double age=now-e.born;if(age<3||age>e.p.duration()+8)continue;
            double d=Math.hypot(cam.x-e.p.center().x,cam.z-e.p.center().z),front=e.p.radius()*Math.clamp((age-4)/(e.p.duration()-7),0,1);
            if(d>e.p.radius()+7||Math.abs(cam.y-e.p.center().y)>14)continue;
            double scale=(e.p.radius()>10?2.25:1.45)*(.52+.48*Math.exp(-Math.pow((d-front)/4,2)))*Math.clamp((e.p.duration()+8-age)/10,0,1)*Math.clamp(1-d/(e.p.radius()+9),0,1);
            roll+=Math.sin(age*1.65)*scale;pitch+=Math.cos(age*1.18)*scale*.47;
        }
        return new Vec3(Math.clamp(pitch,-1.2,1.2),0,Math.clamp(roll,-2.6,2.6));
    }
}
