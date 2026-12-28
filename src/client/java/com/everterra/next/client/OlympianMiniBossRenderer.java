package com.everterra.next.client;

import com.everterra.next.boss.OlympianMiniBossEntity;
import com.everterra.next.boss.OlympianMiniBosses;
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

/** Each attack is driven by server-synchronized age and coordinates; the model
 * blends locomotion and cast poses continuously and uses no player renderer. */
public final class OlympianMiniBossRenderer extends EntityRenderer<OlympianMiniBossEntity, OlympianMiniBossRenderer.State> {
    static final Identifier ATLAS=Identifier.fromNamespaceAndPath("everterra_next","textures/entity/olympian_miniboss_atlas.png");
    static final Identifier VFX_ATLAS=Identifier.fromNamespaceAndPath("everterra_next","textures/entity/olympian_miniboss_atlas.png");
    static final Identifier STORM_CLOUD=Identifier.fromNamespaceAndPath("everterra_next","textures/entity/olympian_storm_vapor.png");
    static final Identifier WATER_ATLAS=Identifier.fromNamespaceAndPath("everterra_next","textures/entity/olympian_water_vfx.png");
    private static final WeakHashMap<OlympianMiniBossEntity,Motion> MOTION=new WeakHashMap<>();
    public static volatile long modelFrames,effectFrames;
    public static void register(){
        EntityRenderers.register(OlympianMiniBosses.ZEUS,OlympianMiniBossRenderer::new);
        EntityRenderers.register(OlympianMiniBosses.POSEIDON,OlympianMiniBossRenderer::new);
        EntityRenderers.register(OlympianMiniBosses.HADES,OlympianMiniBossRenderer::new);
    }
    public OlympianMiniBossRenderer(EntityRendererProvider.Context context){super(context);shadowRadius=.66f;shadowStrength=.78f;}
    @Override public State createRenderState(){return new State();}
    public static final class State extends EntityRenderState {Frame frame;}
    record Frame(OlympianMiniBossEntity.Kind kind,int phase,int attack,double tick,int windup,int active,int duration,
                 int intro,int introDuration,int transition,int hurt,int death,float yaw,double age,double stride,double speed,double bank,double lift,double effort,
                 int light,Vec3 position,Vec3 origin,Vec3 target,Vec3 direction,Vec3 source,boolean wet,Vec3 home,
                 OlympianMiniBossModel.Pose pose,Vec3[] strikes){
        boolean casting(){return attack>=0&&duration>0;}
        double charge(){return casting()?ease(tick/Math.max(1,windup)):0;}
        double activeAge(){return tick-windup;}
        double impact(){return clamp(activeAge()/Math.max(1,active));}
        double recover(){return casting()?ease((tick-windup-active)/Math.max(1,duration-windup-active)):0;}
        static double clamp(double x){return Math.max(0,Math.min(1,x));}
        static double ease(double x){x=clamp(x);return x*x*(3-2*x);}
    }
    private static final class Motion {
        Vec3 last;double stamp=-1,stride,speed,bank,lift,clock,effort;
        int key=-7,raw=-1,poseKey=-9;float yaw;
        double poseChange=-100; OlympianMiniBossModel.Pose poseFrom;
        OlympianMiniBossModel.Pose pose;
        int strikeSkill=-9,strikeRaw=-1;Vec3[] strikeLocks=new Vec3[0];
        Vec3[] strikeHistory(OlympianMiniBossEntity.Kind kind,int skill,int rawAge,int windup,Vec3 target){
            // A visual-only memory of server synchronized target snapshots.
            // At the next lock we retain the previous impact position for
            // the after-discharge instead of moving a completed strike.
            if(skill!=strikeSkill||rawAge<strikeRaw){strikeSkill=skill;strikeLocks=new Vec3[(skill==0?3:skill==3?7:0)];}
            strikeRaw=rawAge;
            if(kind!=OlympianMiniBossEntity.Kind.ZEUS||skill!=0&&skill!=3)return new Vec3[0];
            int active=rawAge-windup,interval=skill==0?16:12,beat=active/interval;
            if(active>=0&&beat>=0&&beat<strikeLocks.length)strikeLocks[beat]=target;
            return strikeLocks.clone();
        }
        void sample(Vec3 pos,double time,float desiredYaw,boolean airborne,int atk,int rawTick){
            if(last==null||time<stamp){last=pos;stamp=time;yaw=desiredYaw;clock=Math.max(0,rawTick);key=atk;raw=rawTick;return;}
            double dt=Math.clamp(time-stamp,0,2.25);if(dt<.00001)return;
            Vec3 delta=pos.subtract(last);boolean tele=delta.lengthSqr()>16;
            double blend=1-Math.exp(-dt*.7),ds=tele?0:delta.horizontalDistance();
            speed+=(Math.clamp(ds/dt,0,.65)-speed)*blend;
            if(!tele)stride=(stride+ds*4.48)%(Math.PI*2);
            bank+=(Math.clamp(Mth.wrapDegrees(desiredYaw-yaw)/48.,-1,1)-bank)*blend;
            yaw=Mth.rotLerp((float)blend,yaw,desiredYaw);
            lift+=((airborne?1:0)-lift)*(1-Math.exp(-dt*.28));
            if(atk!=key||rawTick<raw-2){clock=Math.max(0,rawTick);}
            else if(atk>=0)clock=Math.max(clock,Math.clamp(clock+dt+Math.clamp(rawTick-clock,-.3,.65),Math.max(0,rawTick-.65),rawTick+.98));
            else clock=0;
            raw=rawTick;key=atk;last=pos;stamp=time;
        }
    }
    @Override public void extractRenderState(OlympianMiniBossEntity entity,State state,float partial){
        super.extractRenderState(entity,state,partial);
        Vec3 p=new Vec3(state.x,state.y,state.z),o=entity.attackOrigin(),t=entity.attackTarget(),d=entity.attackDirection(),w=entity.waterSource();
        if(o==null)o=p;if(t==null)t=p;if(w==null)w=o;
        if(d==null||d.horizontalDistanceSqr()<.00001)d=new Vec3(-Math.sin(Math.toRadians(entity.getYRot())),0,Math.cos(Math.toRadians(entity.getYRot())));
        else d=new Vec3(d.x,0,d.z).normalize();
        int attack=entity.attackIndex();
        float yaw=Mth.rotLerp(partial,entity.yBodyRotO,entity.yBodyRot);
        if(attack>=0)yaw=(float)Math.toDegrees(-Math.atan2(d.x,d.z));
        Motion m=MOTION.computeIfAbsent(entity,k->new Motion());
        double old=m.stamp;m.sample(p,state.ageInTicks,yaw,!entity.onGround(),attack,entity.attackTick());
        double dt=old<0?2:Math.clamp(state.ageInTicks-old,0,2.25);
        double effectiveTick=attack>=0?Math.max(m.clock,entity.attackTick()+partial*.6):0;
        int wind=entity.windupTicks(),active=entity.activeTicks(),dur=entity.attackDuration();
        double e=attack>=0?Frame.ease(effectiveTick/Math.max(1,wind))*(1-Frame.ease((effectiveTick-wind-active)/Math.max(1,dur-wind-active))):0;
        m.effort+=(e-m.effort)*(1-Math.exp(-Math.max(dt,.01)*(attack>=0?.78:.48)));
        Vec3 home=entity.home()==null?p:Vec3.atBottomCenterOf(entity.home());
        Vec3[] strikes=m.strikeHistory(entity.getKind(),attack,entity.attackTick(),wind,t);
        Frame f=new Frame(entity.getKind(),entity.phase(),attack,effectiveTick,wind,active,dur,
            entity.introTicks(),entity.introDuration(),entity.transitionTicks(),entity.hurtTime,entity.deathTime,m.yaw,state.ageInTicks,
            m.stride,m.speed,m.bank,m.lift,m.effort,state.lightCoords,p,o,t,d,w,entity.hasWaterSource(),home,null,strikes);
        OlympianMiniBossModel.Pose desired=OlympianMiniBossModel.sample(f);
        // A timed blend from the prior pose preserves body/weapon continuity
        // when a cast changes, while foot planting remains distance driven.
        int poseKey=f.intro()>0?-3:f.death()>0?-2:attack;
        if(m.pose==null){m.pose=desired;m.poseFrom=desired;}
        if(poseKey!=m.poseKey){m.poseKey=poseKey;m.poseChange=f.age();m.poseFrom=m.pose;}
        double mix=Frame.ease((f.age()-m.poseChange)/(attack>=0?3.5:4.5));
        OlympianMiniBossModel.Pose cross=m.poseFrom==null?desired:m.poseFrom.mix(desired,mix);
        m.pose=m.pose.mix(cross,1-Math.exp(-Math.max(dt,.01)*(attack>=0?1.06:2.5)));
        state.frame=new Frame(f.kind,f.phase,f.attack,f.tick,f.windup,f.active,f.duration,f.intro,f.introDuration,f.transition,f.hurt,f.death,
                f.yaw,f.age,f.stride,f.speed,f.bank,f.lift,f.effort,f.light,f.position,f.origin,f.target,f.direction,f.source,f.wet,f.home,m.pose,f.strikes);
    }
    @Override protected AABB getBoundingBoxForCulling(OlympianMiniBossEntity e,float partial){
        return super.getBoundingBoxForCulling(e,partial).inflate(e.attackIndex()>=0?46:7,35,e.attackIndex()>=0?46:7);
    }
    @Override public void submit(State s,PoseStack pose,SubmitNodeCollector nodes,CameraRenderState camera){
        Frame f=s.frame;
        if(f!=null&&!s.isInvisible){
            Vec3 eye=camera.pos==null?new Vec3(0,4,10):camera.pos.subtract(f.position);
            boolean fine=eye.lengthSqr()<1024;
            nodes.submitCustomGeometry(pose,RenderTypes.entityCutout(ATLAS),(p,v)->{OlympianMiniBossModel.draw(p,v,f,eye,fine,false);modelFrames++;});
            nodes.submitCustomGeometry(pose,RenderTypes.entityTranslucentEmissive(ATLAS),(p,v)->OlympianMiniBossModel.draw(p,v,f,eye,fine,true));
            if(f.casting()||f.intro>0||f.transition>0||f.death>0){
                if(f.kind()==OlympianMiniBossEntity.Kind.ZEUS||f.kind()==OlympianMiniBossEntity.Kind.HADES)
                    nodes.submitCustomGeometry(pose,RenderTypes.entityTranslucentEmissive(STORM_CLOUD),(p,v)->OlympianMiniBossEffects.drawCloud(p,v,f,eye,fine));
                if(f.kind()==OlympianMiniBossEntity.Kind.ZEUS||f.kind()==OlympianMiniBossEntity.Kind.HADES)
                    nodes.submitCustomGeometry(pose,RenderTypes.lightning(),(p,v)->OlympianMiniBossEffects.drawElectric(p,v,f,eye,fine));
                if(f.kind()==OlympianMiniBossEntity.Kind.POSEIDON)
                    nodes.submitCustomGeometry(pose,RenderTypes.entityTranslucentEmissive(WATER_ATLAS),(p,v)->OlympianMiniBossEffects.drawWater(p,v,f,eye,fine));
                nodes.submitCustomGeometry(pose,RenderTypes.entityTranslucentEmissive(VFX_ATLAS),(p,v)->{OlympianMiniBossEffects.draw(p,v,f,eye,fine);effectFrames++;});
            }
        }
        super.submit(s,pose,nodes,camera);
    }
}
