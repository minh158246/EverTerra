package com.everterra.next.client;

import com.everterra.next.boss.OlympusBossEntity;
import com.everterra.next.boss.ChaosFlightDynamics;
import com.everterra.next.boss.OlympusBosses;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import java.util.WeakHashMap;
import java.util.Map;

/** Original native boss meshes and synchronized attack windows. The client pose
 * follows smoothly interpolated actual entity motion, not AI target teleport. */
public final class OlympusBossRenderer extends EntityRenderer<OlympusBossEntity, OlympusBossRenderer.State> {
    private static final Identifier CHAOS_ATLAS=Identifier.fromNamespaceAndPath("everterra_next","textures/entity/chaos_origin_atlas.png");
    private static final Identifier ATLAS=Identifier.fromNamespaceAndPath("everterra_next","textures/entity/olympus_boss_atlas.png");
    private static volatile long geometryFrames,cueFrames;
    private static final Map<OlympusBossEntity,Motion> MOTION=new WeakHashMap<>();
    /** Continuous client pose integrator from rendered position. Weak keys
     * invalidate automatically on entity removal/world unload. */
    private static final class Motion {
        Vec3 position; double stamp=-1,stride,speed,bank,accel; float yaw; final ChaosFlightDynamics.Pose flight=new ChaosFlightDynamics.Pose();
        int layerKey=Integer.MIN_VALUE,clockKey=-2,lastRaw=-1; double swap,lastEffort,fromEffort;
        double castClock,clockStamp=-1,orbit,poseStamp=-1;
        boolean restarted;
        OlympusBossModels.ArmPose lastArms,fromArms;
        OlympusBossModels.BodyPose lastBody,fromBody;
        void sample(Vec3 p,double now,float desiredYaw){
            if(position==null||now<stamp){
                position=p;stamp=now;speed=bank=accel=0;yaw=desiredYaw;stride=0;
                layerKey=Integer.MIN_VALUE;lastArms=null;lastBody=null;poseStamp=-1;orbit=now*.041;
                clockKey=-2;clockStamp=-1;return;
            }
            double delta=now-stamp;if(delta<.0001)return;
            // State Swap is a deliberate discontinuity of position, not of pose.
            if(p.distanceToSqr(position)>49){
                position=p;stamp=now;speed=0;accel=0;return;
            }
            double dt=Math.clamp(delta,.015,3.0),dist=p.subtract(position).horizontalDistance();
            double measured=Math.clamp(dist/dt,0,.95),blend=1-Math.exp(-dt*.78);
            double before=speed;speed+=(measured-speed)*blend;
            stride=(stride+Math.min(2.5,dist)*(Math.PI*2/3.35))%(Math.PI*2);
            accel+=(Math.clamp((speed-before)/dt*4,-1,1)-accel)*blend;
            double angle=Mth.wrapDegrees(desiredYaw-yaw);bank+=(Math.clamp(angle/58.,-1,1)-bank)*(1-Math.exp(-dt*.60));
            yaw=Mth.rotLerp((float)(1-Math.exp(-dt*.72)),yaw,desiredYaw);
            position=p;stamp=now;
        }
        double attackClock(int key,int raw,int windup,double partial,double age){
            double observed=Math.max(0,raw)+partial;
            boolean changed=clockKey!=key||raw<lastRaw-2||clockStamp<0;
            restarted=changed;
            if(changed){castClock=observed;clockKey=key;}
            else if(key>=0){
                double dt=Math.clamp(age-clockStamp,0,2.25),predict=castClock+dt;
                // A synced attack tick can repeat or skip in a busy client. The
                // visual clock is monotonic and bounded to the current event.
                double corrected=predict+Math.clamp(observed-predict,-.50,.60);
                double upper=raw+.96;
                if(raw<windup)upper=Math.min(upper,windup-.001);
                double lower=raw>=windup?Math.max(windup,raw-.50):Math.max(0,raw-.50);
                castClock=Math.max(castClock,Math.clamp(corrected,lower,Math.max(lower,upper)));
            }else castClock=observed;
            lastRaw=raw;clockStamp=age;return castClock;
        }
        PoseLayer pose(Frame f){
            int key=f.intro()>0?-3:f.transition()>0?-2:f.attack();
            OlympusBossModels.ArmPose target=f.chaos()?null:OlympusBossModels.sampleArms(f);
            OlympusBossModels.BodyPose body=OlympusBossModels.sampleBody(f);
            double dt=poseStamp<0?0:Math.clamp(f.age()-poseStamp,0,3);poseStamp=f.age();
            if(lastBody!=null)orbit+=dt*lastBody.spinRate();
            if(layerKey==Integer.MIN_VALUE){layerKey=key;lastArms=target;lastEffort=f.effort();fromArms=target;fromEffort=lastEffort;lastBody=body;fromBody=body;swap=f.age()-10;}
            if(layerKey!=key||(restarted&&key>=0)){
                layerKey=key;fromArms=lastArms;fromEffort=lastEffort;fromBody=lastBody;swap=f.age();
            }
            // Crossfade only the pose transition, not the entire skill. A
            // longer fade than the revised startup masked and delayed impacts.
            double duration=key>=0?Math.min(2.4,f.windup()*.27):3.25;
            double x=Frame.clamp((f.age()-swap)/Math.max(1,duration)),blend=x*x*(3-2*x);
            if(target!=null)lastArms=fromArms==null?target:fromArms.linearBlend(target,blend);
            lastBody=fromBody==null?body:fromBody.blend(body,blend);
            lastEffort=fromEffort+(f.effort()-fromEffort)*blend;
            return new PoseLayer(lastArms,lastEffort,lastBody,orbit);
        }
    }
    private record PoseLayer(OlympusBossModels.ArmPose arms,double effort,OlympusBossModels.BodyPose body,double orbit){}
    public static long geometryFrames(){return geometryFrames;}
    public static long cueFrames(){return cueFrames;}
    public static void register(){
        EntityRenderers.register(OlympusBosses.CHRONOS,OlympusBossRenderer::new);
        EntityRenderers.register(OlympusBosses.LEGACY_CRONUS,OlympusBossRenderer::new);
        EntityRenderers.register(OlympusBosses.CHAOS,OlympusBossRenderer::new);
    }
    public OlympusBossRenderer(EntityRendererProvider.Context c){super(c);shadowRadius=1.25f;shadowStrength=.65f;}
    @Override public State createRenderState(){return new State();}
    public static final class State extends EntityRenderState {Frame frame;PoseLayer layer;ChaosFlightDynamics.Cue flight;}
    static record Frame(boolean chaos,int phase,int attack,double tick,int duration,int windup,int active,
                        double age,float yaw,float walk,float speed,float bank,float accel,int light,int hurt,int death,int transition,int intro,int introDuration,boolean guard,Vec3 pos,Vec3 origin,Vec3 target,Vec3 direction,Vec3 ritualAnchor,int effectCount,boolean counterTriggered,boolean anchorTriggered,Vec3 swapOrigin,Vec3 swapDestination,Vec3[] gearTargets,Vec3[] chaosTargets,int chaosSeed,int instability,int chaosShift){
        boolean casting(){return attack>=0&&duration>0;}
        double warm(){return casting()?clamp(tick/Math.max(1,windup)):0;}
        double hit(){return casting()?clamp((tick-windup)/Math.max(1,active)):0;}
        double recovery(){return casting()?clamp((tick-windup-active)/Math.max(1,duration-windup-active)):0;}
        boolean striking(){return casting()&&tick>=windup&&tick<windup+active;}
        double effort(){return casting()?ease(warm())*(1-ease(recovery())):0;}
        double transitionProgress(){return transition>0?clamp(1-transition/(chaos?40.:42.)):0;}
        double transitionPulse(){return transition>0?Math.sin(Math.PI*transitionProgress()):0;}
        double introProgress(){return intro>0?clamp(1-intro/(double)Math.max(1,introDuration)):1;}
        static double clamp(double x){return Math.max(0,Math.min(1,x));}
        static double ease(double x){x=clamp(x);return x*x*(3-2*x);}
    }
    @Override public void extractRenderState(OlympusBossEntity entity,State state,float partial){
        super.extractRenderState(entity,state,partial);
        Vec3 pos=new Vec3(state.x,state.y,state.z);
        Vec3 origin=entity.attackOrigin(),target=entity.attackTarget(),dir=entity.attackDirection();
        if(origin==null)origin=pos;if(target==null)target=pos;
        if(dir==null||dir.horizontalDistanceSqr()<.001)dir=new Vec3(-Math.sin(Math.toRadians(entity.getYRot())),0,Math.cos(Math.toRadians(entity.getYRot())));
        else dir=new Vec3(dir.x,0,dir.z).normalize();
        int index=entity.attackIndex();
        float yaw=Mth.rotLerp(partial,entity.yBodyRotO,entity.yBodyRot);
        if(index>=0&&!entity.isChaos())yaw=(float)Math.toDegrees(-Math.atan2(dir.x,dir.z));
        Motion motion=MOTION.computeIfAbsent(entity,key->new Motion());motion.sample(pos,state.ageInTicks,yaw);
        double castTick=motion.attackClock(index,entity.attackTick(),entity.windupTicks(),partial,state.ageInTicks);
        state.frame=new Frame(entity.isChaos(),entity.phase(),index,castTick,
                entity.attackDuration(),entity.windupTicks(),entity.activeTicks(),state.ageInTicks,motion.yaw,
                (float)motion.stride,(float)motion.speed,(float)motion.bank,(float)motion.accel,state.lightCoords,
                entity.hurtTime,entity.deathTime,entity.transitionTicks(),entity.introTicks(),entity.introDuration(),entity.guardActive(),pos,origin,target,dir,entity.ritualAnchor(),entity.effectCount(),entity.counterTriggered(),entity.anchorTriggered(),entity.swapOrigin(),entity.swapDestination(),entity.gearTargets(),entity.chaosTargets(),entity.chaosSeed(),entity.instability(),entity.chaosShift());
        state.layer=motion.pose(state.frame);state.flight=entity.isChaos()?motion.flight.sample(pos.x,pos.y,pos.z,state.ageInTicks,motion.yaw):ChaosFlightDynamics.Cue.REST;
    }
    @Override protected AABB getBoundingBoxForCulling(OlympusBossEntity e,float partial){
        int index=e.attackIndex();double extent=e.isChaos()?e.isCasting()?100:22:e.isCasting()?(index==6?98:index>=7?64:49):e.introTicks()>0?35:10;
        return super.getBoundingBoxForCulling(e,partial).inflate(extent,20,extent);
    }
    @Override public void submit(State s,PoseStack pose,SubmitNodeCollector nodes,CameraRenderState camera){
        final Frame f=s.frame;final PoseLayer layer=s.layer;final ChaosFlightDynamics.Cue flight=s.flight;
        if(f!=null&&!s.isInvisible){
            if(f.chaos()){final boolean highDetail=camera.pos==null||camera.pos.distanceToSqr(f.pos())<32*32;final Vec3 modelEye=camera.pos==null?new Vec3(0,6,18):camera.pos.subtract(f.pos());nodes.submitCustomGeometry(pose,RenderTypes.entityCutout(CHAOS_ATLAS), (p,v)->{OlympusBossModels.drawChaosOrigin(p,v,f,highDetail,1,modelEye,flight);geometryFrames++;});nodes.submitCustomGeometry(pose,RenderTypes.entityTranslucentEmissive(CHAOS_ATLAS),(p,v)->OlympusBossModels.drawChaosOrigin(p,v,f,highDetail,2,modelEye,flight));}
            else {
                final var rig=ChronosBossModel.rig(f,layer==null?null:layer.arms(),layer==null?OlympusBossModels.sampleBody(f):layer.body());
                nodes.submitCustomGeometry(pose,RenderTypes.entityCutout(ChronosBossModel.ATLAS),(p,v)->{ChronosBossModel.draw(p,v,f,rig,0);geometryFrames++;});
                nodes.submitCustomGeometry(pose,RenderTypes.entityTranslucent(ChronosBossModel.ATLAS),(p,v)->ChronosBossModel.draw(p,v,f,rig,1));
                nodes.submitCustomGeometry(pose,RenderTypes.entityTranslucentEmissive(ChronosBossModel.GLOW),(p,v)->ChronosBossModel.draw(p,v,f,rig,2));
            }

            final Vec3 eye=camera.pos.subtract(f.pos());
            if(f.chaos()&&f.chaosShift()>0)nodes.submitCustomGeometry(pose,RenderTypes.entityTranslucentEmissive(OlympusAscendantVfx.CHAOS_TEXTURE),(p,v)->OlympusAscendantVfx.drawChaosShift(p,v,f,eye));
            // No shield bubble or preparatory floor diagram. Natural charge
            // and active spell geometry are in-world, not an explicit warning HUD.
            if(f.intro()>0)nodes.submitCustomGeometry(pose,RenderTypes.entityTranslucentEmissive(OlympusBossSpectralVisual.TEXTURE),(p,v)->OlympusBossSpectralVisual.draw(p,v,f,eye));
            if(f.casting()&&!f.chaos()&&f.attack()==com.everterra.next.boss.TemporalCollapse.INDEX){
                final Vec3 relative=f.target().subtract(f.pos());
                nodes.submitCustomGeometry(pose,RenderTypes.entityTranslucentEmissive(CollapseVisual.TEXTURE),(p,v)->{CollapseVisual.draw(p,v,relative,f.tick(),eye);cueFrames++;});
            }else if(f.casting())nodes.submitCustomGeometry(pose,RenderTypes.entityTranslucentEmissive(f.chaos()?OlympusAscendantVfx.CHAOS_TEXTURE:OlympusAscendantVfx.TIME_TEXTURE),(p,v)->{OlympusAscendantVfx.draw(p,v,f,eye);cueFrames++;});
            if(f.transition()>0||f.intro()>0)nodes.submitCustomGeometry(pose,RenderTypes.debugQuads(),(p,v)->{OlympusBossCues.draw(p.pose(),v,f,eye);cueFrames++;});
        }
        super.submit(s,pose,nodes,camera);
    }
}
