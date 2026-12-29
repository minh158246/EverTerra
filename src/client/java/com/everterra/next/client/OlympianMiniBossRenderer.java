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
    static final Identifier ATLAS=Identifier.fromNamespaceAndPath("everterra_next","textures/entity/olympian_royal_hd_atlas.png");
    static final Identifier[] ROYAL_ALBEDO=royalTextures("_albedo.png"),ROYAL_EMISSIVE=royalTextures("_emissive.png");
    private static Identifier[] royalTextures(String suffix){return new Identifier[]{Identifier.fromNamespaceAndPath("everterra_next","textures/entity/royal122/zeus"+suffix),Identifier.fromNamespaceAndPath("everterra_next","textures/entity/royal122/poseidon"+suffix),Identifier.fromNamespaceAndPath("everterra_next","textures/entity/royal122/hades"+suffix)};}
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
                 OlympianMiniBossModel.Pose pose,Vec3[] strikes,double moveForward,double moveSide,double vertical,double turn,double teleport,double alert,double swing,int moveMode,double moveTick,double moveDuration,Vec3 moveOrigin,Vec3 moveTarget,boolean chainAttached){
        boolean casting(){return attack>=0&&duration>0;}
        double waterScale(){return wet?1:.65;}
        double charge(){return casting()?ease(tick/Math.max(1,windup)):0;}
        double activeAge(){return tick-windup;}
        double impact(){return clamp(activeAge()/Math.max(1,active));}
        double recover(){return casting()?ease((tick-windup-active)/Math.max(1,duration-windup-active)):0;}
        static double clamp(double x){return Math.max(0,Math.min(1,x));}
        static double ease(double x){x=clamp(x);return x*x*(3-2*x);}
    }
    private static final class Motion {
        Vec3 last;double stamp=-1,stride,speed,bank,lift,clock,effort,forward,side,vertical,turn,teleport,alert,swing;
        int key=-7,raw=-1,poseKey=-9;float yaw;
        double poseChange=-100; OlympianMiniBossModel.Pose poseFrom;
        OlympianMiniBossModel.Pose pose;
        int strikeSkill=-9,strikeRaw=-1;Vec3[] strikeLocks=new Vec3[0];
        int chainPlayer=-1;
        Vec3 chainFallback;
        // TARGET is server-authored as a block snapshot. Refine its visual
        // endpoint only for an unambiguous matching player. Never change
        // the simulated tether, player movement, or select a new target.
        Vec3 chainTarget(OlympianMiniBossEntity entity,Vec3 snapshot,float partial,double dt){
            if(entity.getKind()!=OlympianMiniBossEntity.Kind.HADES||entity.attackIndex()!=1||!entity.chainAttached()){
                chainPlayer=-1;chainFallback=null;return snapshot;
            }
            net.minecraft.world.entity.player.Player matched=null;
            if(chainPlayer>=0){
                for(var player:entity.level().players())if(player.getId()==chainPlayer&&!player.isSpectator()&&player.isAlive()&&player.position().distanceToSqr(snapshot)<4.41){matched=player;break;}
            }
            if(matched==null){
                chainPlayer=-1;
                var cell=net.minecraft.core.BlockPos.containing(snapshot);
                int count=0;
                for(var player:entity.level().players()){
                    if(player.isSpectator()||!player.isAlive())continue;
                    if(net.minecraft.core.BlockPos.containing(player.position()).equals(cell)||net.minecraft.core.BlockPos.containing(player.getPosition(0)).equals(cell)){
                        count++;matched=player;
                    }
                }
                if(count!=1)matched=null;
                else chainPlayer=matched.getId();
            }
            if(matched!=null){chainFallback=matched.getPosition(partial);return chainFallback;}
            // Multiplayer ambiguity/short tracking gap: use the authoritative
            // cell, with bounded interpolation to avoid one-block visual jumps.
            if(chainFallback==null||chainFallback.distanceToSqr(snapshot)>4)chainFallback=snapshot;
            else chainFallback=chainFallback.lerp(snapshot,1-Math.exp(-Math.max(.01,dt)*1.75));
            return chainFallback;
        }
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
        void sample(Vec3 pos,double time,float desiredYaw,boolean airborne,int atk,int rawTick,double melee,boolean hurt,boolean waking){
            if(last==null||time<stamp){
                last=pos;stamp=time;yaw=desiredYaw;clock=Math.max(0,rawTick);key=atk;raw=rawTick;return;
            }
            double dt=Math.clamp(time-stamp,0,2.25);if(dt<.00001)return;
            Vec3 delta=pos.subtract(last);boolean tele=delta.lengthSqr()>16;
            double blend=1-Math.exp(-dt*.65),ds=tele?0:delta.horizontalDistance();
            double targetSpeed=Math.clamp(ds/dt,0,.70);
            speed+=(targetSpeed-speed)*blend;
            double yawError=Mth.wrapDegrees(desiredYaw-yaw);
            double yawStep=Math.clamp(yawError*blend,-18*dt,18*dt);
            if(tele&&Math.abs(yawError)>55)yawStep=Math.clamp(yawError*.42,-40*dt,40*dt);
            yaw+=yawStep;
            double r=Math.toRadians(yaw),vx=tele?0:delta.x/dt,vz=tele?0:delta.z/dt;
            // Decompose actual displacement in facing-relative frame, not
            // always-forward animation. Backpedals and orbit-strafes stay signed.
            forward+=(Math.clamp(-Math.sin(r)*vx+Math.cos(r)*vz,-.75,.75)-forward)*blend;
            side+=(Math.clamp(Math.cos(r)*vx+Math.sin(r)*vz,-.75,.75)-side)*blend;
            vertical+=(Math.clamp(tele?0:delta.y/dt,-.55,.55)-vertical)*blend;
            turn+=(Math.clamp(yawStep/(dt*14),-1,1)-turn)*blend;
            bank+=(Math.clamp(yawError/46.+side*1.8,-1,1)-bank)*blend;
            lift+=((airborne?1:0)-lift)*(1-Math.exp(-dt*(airborne?.34:.65)));
            teleport=tele?1:teleport*Math.exp(-dt*.29);
            double walkDir=Math.abs(forward)>.065?Math.signum(forward):1;
            if(!tele){double plantedDistance=ds+Math.abs(yawStep)*.0058;
                stride=(stride+walkDir*plantedDistance*4.48)%(Math.PI*2);
            }
            double wantAlert=atk>=0||hurt||melee>.01||targetSpeed>.025?1:waking?.65:0;
            alert+=(wantAlert-alert)*(1-Math.exp(-dt*(wantAlert>alert?.5:.027)));
            swing=melee;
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
        if(attack>=0&&entity.getKind()!=OlympianMiniBossEntity.Kind.ZEUS)yaw=(float)Math.toDegrees(-Math.atan2(d.x,d.z));
        Motion m=MOTION.computeIfAbsent(entity,k->new Motion());
        double old=m.stamp;m.sample(p,state.ageInTicks,yaw,!entity.onGround(),attack,entity.attackTick(),entity.movementMode()==8?Math.clamp((entity.movementTick()+partial)/Math.max(1.,entity.movementDuration()),0,1):0,entity.hurtTime>0,entity.introTicks()>0);
        double dt=old<0?2:Math.clamp(state.ageInTicks-old,0,2.25);
        t=m.chainTarget(entity,t,partial,dt);
        double effectiveTick=attack>=0?Math.max(m.clock,entity.attackTick()+partial*.6):0;
        int wind=entity.windupTicks(),active=entity.activeTicks(),dur=entity.attackDuration();
        double e=attack>=0?Frame.ease(effectiveTick/Math.max(1,wind))*(1-Frame.ease((effectiveTick-wind-active)/Math.max(1,dur-wind-active))):0;
        m.effort+=(e-m.effort)*(1-Math.exp(-Math.max(dt,.01)*(attack>=0?.78:.48)));
        Vec3 home=entity.home()==null?p:Vec3.atBottomCenterOf(entity.home());
        Vec3[] strikes=m.strikeHistory(entity.getKind(),attack,entity.attackTick(),wind,t);
        Frame f=new Frame(entity.getKind(),entity.phase(),attack,effectiveTick,wind,active,dur,
            entity.introTicks(),entity.introDuration(),entity.transitionTicks(),entity.hurtTime,entity.deathTime,m.yaw,state.ageInTicks,
            m.stride,m.speed,m.bank,m.lift,m.effort,state.lightCoords,p,o,t,d,w,entity.hasWaterSource(),home,null,strikes,m.forward,m.side,m.vertical,m.turn,m.teleport,m.alert,m.swing,
            entity.movementMode(),entity.movementTick()+partial,entity.movementDuration(),
            entity.moveOrigin()==null?p:entity.moveOrigin(),entity.moveTarget()==null?p:entity.moveTarget(),entity.chainAttached());
        OlympianMiniBossModel.Pose desired=OlympianMiniBossModel.sample(f);
        // A timed blend from the prior pose preserves body/weapon continuity
        // when a cast changes, while foot planting remains distance driven.
        int poseKey=f.intro()>0?-3:f.death()>0?-2:attack>=0?attack: f.moveMode()>=3&&f.moveMode()<=8 ? -20-f.moveMode():-1;
        if(m.pose==null){m.pose=desired;m.poseFrom=desired;}
        if(poseKey!=m.poseKey){m.poseKey=poseKey;m.poseChange=f.age();m.poseFrom=m.pose;}
        boolean shadowPose=f.kind()==OlympianMiniBossEntity.Kind.HADES&&f.moveMode()==6&&!f.casting();
        double mix=Frame.ease((f.age()-m.poseChange)/(shadowPose?1.7:attack>=0?4.0:5.0));
        OlympianMiniBossModel.Pose cross=m.poseFrom==null?desired:m.poseFrom.mix(desired,mix);
        // Active impact key poses already interpolated at the exact
        // synchronized event time. Only transitions need inertial filtering;
        // repeated strike events must not be delayed by an extra blend.
        double tracking=attack>=0&&f.activeAge()>=0?1:1-Math.exp(-Math.max(dt,.01)*2.0);
        m.pose=m.pose.mix(cross,tracking);
        state.frame=new Frame(f.kind,f.phase,f.attack,f.tick,f.windup,f.active,f.duration,f.intro,f.introDuration,f.transition,f.hurt,f.death,
                f.yaw,f.age,f.stride,f.speed,f.bank,f.lift,f.effort,f.light,f.position,f.origin,f.target,f.direction,f.source,f.wet,f.home,m.pose,f.strikes,f.moveForward,f.moveSide,f.vertical,f.turn,f.teleport,f.alert,f.swing,f.moveMode,f.moveTick,f.moveDuration,f.moveOrigin,f.moveTarget,f.chainAttached);
    }
    @Override protected AABB getBoundingBoxForCulling(OlympianMiniBossEntity e,float partial){
        return super.getBoundingBoxForCulling(e,partial).inflate(e.attackIndex()>=0?46:7,35,e.attackIndex()>=0?46:7);
    }
    @Override public void submit(State s,PoseStack pose,SubmitNodeCollector nodes,CameraRenderState camera){
        Frame f=s.frame;
        if(f!=null&&!s.isInvisible){
            Vec3 eye=camera.pos==null?new Vec3(0,4,10):camera.pos.subtract(f.position);
            boolean modelFine=eye.lengthSqr()<1024,effectFine=OlympianMiniBossQuality.fine(eye.lengthSqr());
            nodes.submitCustomGeometry(pose,RenderTypes.entityCutout(ImportedOlympianModel.ALBEDO[f.kind().ordinal()]),(p,v)->{ImportedOlympianModel.draw(p,v,f,false);modelFrames++;});
            nodes.submitCustomGeometry(pose,RenderTypes.entityTranslucentEmissive(ImportedOlympianModel.EMISSIVE[f.kind().ordinal()]),(p,v)->ImportedOlympianModel.draw(p,v,f,true));
            if(f.kind()==OlympianMiniBossEntity.Kind.HADES&&f.moveMode()==6||f.casting()||f.intro>0||f.transition>0||f.death>0||f.kind()==OlympianMiniBossEntity.Kind.ZEUS&&(f.moveMode()==2||f.moveMode()==3||f.moveMode()==4)||f.kind()==OlympianMiniBossEntity.Kind.POSEIDON&&f.moveMode()==8){
                if(f.kind()==OlympianMiniBossEntity.Kind.ZEUS||f.kind()==OlympianMiniBossEntity.Kind.HADES)
                    nodes.submitCustomGeometry(pose,RenderTypes.entityTranslucentEmissive(STORM_CLOUD),(p,v)->OlympianMiniBossEffects.drawCloud(p,v,f,eye,effectFine));
                if(f.kind()==OlympianMiniBossEntity.Kind.ZEUS||f.kind()==OlympianMiniBossEntity.Kind.HADES)
                    nodes.submitCustomGeometry(pose,RenderTypes.lightning(),(p,v)->OlympianMiniBossEffects.drawElectric(p,v,f,eye,effectFine));
                if(f.kind()==OlympianMiniBossEntity.Kind.POSEIDON)
                    nodes.submitCustomGeometry(pose,RenderTypes.entityTranslucentEmissive(WATER_ATLAS),(p,v)->OlympianMiniBossEffects.drawWater(p,v,f,eye,effectFine));
                nodes.submitCustomGeometry(pose,RenderTypes.entityTranslucentEmissive(VFX_ATLAS),(p,v)->{OlympianMiniBossEffects.draw(p,v,f,eye,effectFine);effectFrames++;});
            }
        }
        super.submit(s,pose,nodes,camera);
    }
}
