package com.everterra.next.client;

import com.everterra.next.mining.OlympianCastPosePayload;
import com.everterra.next.mining.OlympianWeapons;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.HumanoidArm;
import org.joml.Vector3f;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Native optional PAL avatar animation layer. No static PAL dependency.
 * This is deliberately registered above BC's 2000 attack layer, but only
 * active for a matching server-authoritative EverTerra cast packet.
 */
public final class OlympianPalCastBridge {
    private static final Logger LOGGER=LoggerFactory.getLogger("everterra_next/olympian_pal_cast");
    public static final Identifier LAYER=Identifier.fromNamespaceAndPath("everterra_next","divine_cast_native");
    private static final int PRIORITY=2100;
    private static final Map<Integer,Active> CASTS=new HashMap<>();
    private static final List<java.lang.ref.WeakReference<Avatar>> AVATARS=Collections.synchronizedList(new ArrayList<>());
    private static final AtomicLong BONE_UPDATES=new AtomicLong();
    private static ClientLevel world;
    private static boolean enabled, attempted;
    private static Class<?> iAnimation,boneType,dataType;
    private static Field boneName,boneRotation;
    private static Method partialTick,firstPerson;
    private record Active(OlympianCastPosePayload packet,long start){}
    private record Pose(float mainX,float mainY,float mainZ,float offX,float offY,float offZ,float torsoX,float torsoY,float torsoZ){}
    private OlympianPalCastBridge(){}

    public static boolean isEnabled(){return enabled;}
    /** Useful for an actual client gametest; >0 proves PAL applied our bones. */
    public static long appliedBoneCount(){return BONE_UPDATES.get();}

    /**
     * Register before any player avatar is created. If PAL is absent or its
     * interface changes, retain the existing vanilla-render fallback.
     */
    public static void register(){
        if(attempted)return;
        attempted=true;
        if(!FabricLoader.getInstance().isModLoaded("player_animation_library"))return;
        try{
            ClassLoader loader=OlympianPalCastBridge.class.getClassLoader();
            iAnimation=Class.forName("com.zigythebird.playeranimcore.animation.layered.IAnimation",true,loader);
            boneType=Class.forName("com.zigythebird.playeranimcore.bones.PlayerAnimBone",true,loader);
            dataType=Class.forName("com.zigythebird.playeranimcore.animation.AnimationData",true,loader);
            Class<?> factory=Class.forName("com.zigythebird.playeranim.api.PlayerAnimationFactory",true,loader);
            boneName=boneType.getField("name");boneRotation=boneType.getField("rotation");
            partialTick=dataType.getMethod("getPartialTick");firstPerson=dataType.getMethod("isFirstPersonPass");
            if(!Vector3f.class.isAssignableFrom(boneRotation.getType()))throw new IllegalStateException("Unknown PAL bone rotation type");
            Object holder=factory.getField("ANIMATION_DATA_FACTORY").get(null);
            Object create=Proxy.newProxyInstance(loader,new Class<?>[]{factory},(proxy,method,args)->{
                if("invoke".equals(method.getName())&&args!=null&&args.length==1&&args[0] instanceof Avatar avatar){
                    synchronized(AVATARS){AVATARS.removeIf(ref->ref.get()==null);AVATARS.add(new java.lang.ref.WeakReference<>(avatar));}
                    return Proxy.newProxyInstance(loader,new Class<?>[]{iAnimation},new Layer(avatar));
                }
                return defaults(proxy,method,args);
            });
            holder.getClass().getMethod("registerFactory",Identifier.class,int.class,factory).invoke(holder,LAYER,PRIORITY,create);
            enabled=true;
            LOGGER.info("Installed optional PAL divine cast layer {} at priority {}",LAYER,PRIORITY);
            ClientTickEvents.END_CLIENT_TICK.register(mc->{
                touch(mc.level);
                if(world==null)return;
                long now=world.getGameTime();
                CASTS.values().removeIf(s->now-s.start()>=s.packet().duration());
            });
        }catch(ReflectiveOperationException|LinkageError|RuntimeException failure){
            enabled=false;
            LOGGER.warn("PAL divine cast bridge unavailable; using native humanoid fallback",failure);
        }
    }

    /** Called by the existing authoritative CastPose receiver, never by input. */
    public static void receive(OlympianCastPosePayload packet,ClientLevel level){
        if(!enabled||level==null||!packet.valid())return;
        touch(level);
        if(CASTS.size()>=128&&!CASTS.containsKey(packet.entity())){
            CASTS.entrySet().stream().min(Comparator.comparingLong(e->e.getValue().start()))
                    .map(Map.Entry::getKey).ifPresent(CASTS::remove);
        }
        CASTS.put(packet.entity(),new Active(packet,level.getGameTime()));
    }

    /** Skip the old post-setup model writes only when PAL actually owns this avatar's cast. */
    public static boolean handles(int entityId){
        if(!enabled||world==null)return false;
        var e=world.getEntity(entityId);
        if(!(e instanceof Avatar avatar)||active(avatar)==null)return false;synchronized(AVATARS){return AVATARS.stream().anyMatch(ref->ref.get()==avatar);}
    }
    public static void cancel(int id){CASTS.remove(id);}
    private static void touch(ClientLevel level){
        if(world!=level){world=level;CASTS.clear();}
    }
    private static Active active(Avatar avatar){
        if(!enabled||world==null||Minecraft.getInstance().level!=world||avatar.level()!=world
                ||avatar.isRemoved()||!avatar.isAlive()||avatar.isFallFlying()||avatar.isVisuallySwimming())return null;
        int id;try{id=avatar.getId();}catch(IllegalStateException notAssigned){return null;}
        Active s=CASTS.get(id);
        if(s==null)return null;
        long elapsed=world.getGameTime()-s.start();
        if(elapsed<0||elapsed>=s.packet().duration())return null;
        if(OlympianWeapons.kind(avatar.getMainHandItem())!=s.packet().kind()
                &&OlympianWeapons.kind(avatar.getOffhandItem())!=s.packet().kind()){
            // Equipment packet can arrive a tick late. A later switch cancels.
            if(elapsed>2)CASTS.remove(id);
            return null;
        }
        return s;
    }

    private static Object defaults(Object proxy,Method method,Object[] args)throws Throwable{
        if(method.getDeclaringClass()==Object.class){
            return switch(method.getName()){
                case "toString"->"EverTerra native PAL cast";
                case "hashCode"->System.identityHashCode(proxy);
                case "equals"->args!=null&&args.length==1&&proxy==args[0];
                default->null;
            };
        }
        if(method.isDefault())return InvocationHandler.invokeDefault(proxy,method,args==null?new Object[0]:args);
        throw new UnsupportedOperationException("Unexpected PAL method "+method.getName());
    }
    private static final class Layer implements InvocationHandler{
        private final Avatar avatar;
        private float partial;
        private boolean firstPersonPass;
        Layer(Avatar avatar){this.avatar=avatar;}
        @Override public Object invoke(Object proxy,Method method,Object[] args)throws Throwable{
            String name=method.getName();
            switch(name){
                case "isActive":return active(avatar)!=null;
                case "setupAnim":{
                    if(args!=null&&args.length==1&&dataType.isInstance(args[0])){
                        partial=((Number)partialTick.invoke(args[0])).floatValue();
                        firstPersonPass=(Boolean)firstPerson.invoke(args[0]);
                    }
                    return null;
                }
                case "get3DTransform":{
                    // The overload taking a bone is the actual layered transform;
                    // leave the string overload to its default implementation.
                    if(args!=null&&args.length==1&&boneType.isInstance(args[0])){
                        Active cast=active(avatar);
                        if(cast!=null&&!firstPersonPass)apply(avatar,cast,args[0],partial);
                        return null;
                    }
                    break;
                }
                default:break;
            }
            return defaults(proxy,method,args);
        }
    }

    private static void apply(Avatar avatar,Active cast,Object bone,float partial)throws IllegalAccessException{
        String name=(String)boneName.get(bone);
        if(!name.equals("right_arm")&&!name.equals("left_arm")&&!name.equals("torso"))return;
        float time=world.getGameTime()-cast.start()+Math.clamp(partial,0f,1f);
        var packet=cast.packet();
        if(time<0||time>=packet.duration())return;
        float release=packet.release(),end=packet.duration();
        Pose wind=windup(packet.kind(),packet.mode()),strike=released(packet.kind(),packet.mode());
        Pose pose;
        float weight;
        if(packet.kind()==1&&packet.mode()==SpatialGateGesture.MODE){
            var g=SpatialGateGesture.sample(time,packet.duration(),packet.release());
            pose=new Pose(g.mainPitch(),g.mainYaw(),g.mainRoll(),g.offPitch(),g.offYaw(),g.offRoll(),g.torsoPitch(),g.torsoYaw(),0);
            weight=g.weight();
        }else if(time<release){
            // Fade from the underlying idle/BC hold into the preparation pose.
            pose=wind;weight=smooth(Math.clamp(time/Math.min(5f,Math.max(1f,release)),0f,1f));
        }else{
            float swing=Math.min(4f,Math.max(1f,(end-release)*.45f));
            pose=mix(wind,strike,smooth(Math.clamp((time-release)/swing,0f,1f)));
            float fade=Math.min(6f,Math.max(1f,end-release-swing));
            weight=smooth(Math.clamp((end-time)/fade,0f,1f));
        }
        if(weight<.001f)return;
        Vector3f rot=(Vector3f)boneRotation.get(bone);
        boolean heldMain=OlympianWeapons.kind(avatar.getMainHandItem())==packet.kind();
        HumanoidArm mainArm=heldMain?avatar.getMainArm():
                (avatar.getMainArm()==HumanoidArm.RIGHT?HumanoidArm.LEFT:HumanoidArm.RIGHT);
        float mirror=mainArm==HumanoidArm.RIGHT?1f:-1f;
        if(name.equals("torso")){
            rot.x=blend(rot.x,pose.torsoX,weight);
            rot.y=blend(rot.y,pose.torsoY*mirror,weight);
            rot.z=blend(rot.z,pose.torsoZ*mirror,weight);
        }else{
            boolean isMain=name.equals(mainArm==HumanoidArm.RIGHT?"right_arm":"left_arm");
            if(isMain){
                rot.x=blend(rot.x,pose.mainX,weight);
                rot.y=blend(rot.y,pose.mainY*mirror,weight);
                rot.z=blend(rot.z,pose.mainZ*mirror,weight);
            }else{
                // Don't animate a shield or other item in the second hand into
                // a spell gesture. A free support hand can join the cast.
                if(!(heldMain?avatar.getOffhandItem():avatar.getMainHandItem()).isEmpty())return;
                rot.x=blend(rot.x,pose.offX,weight);
                rot.y=blend(rot.y,pose.offY*mirror,weight);
                rot.z=blend(rot.z,pose.offZ*mirror,weight);
            }
        }
        BONE_UPDATES.incrementAndGet();if(packet.kind()==1&&packet.mode()==SpatialGateGesture.MODE)OlympianCastPoseClient.noteGateThirdPerson();
    }
    private static float smooth(float t){return t*t*(3-2*t);}
    private static float blend(float x,float y,float w){return x+(y-x)*w;}
    private static Pose mix(Pose a,Pose b,float t){
        return new Pose(blend(a.mainX,b.mainX,t),blend(a.mainY,b.mainY,t),blend(a.mainZ,b.mainZ,t),
                blend(a.offX,b.offX,t),blend(a.offY,b.offY,t),blend(a.offZ,b.offZ,t),
                blend(a.torsoX,b.torsoX,t),blend(a.torsoY,b.torsoY,t),blend(a.torsoZ,b.torsoZ,t));
    }
    // All rotations in radians, independently authored for the weapon motifs.
    private static Pose windup(int k,int mode){float[] g=AscendantPlayerGestures.get(k,mode,false);if(g!=null)return new Pose(g[0],g[1],g[2],g[3],g[4],g[5],g[7],g[6],0);
        return switch(k){
            case 0->switch(mode){
                case 1->new Pose(-2.15f,.12f,.45f,-1.25f,-.5f,-.3f,-.12f,.30f,-.05f);
                case 2->new Pose(-1.25f,.65f,.50f,-1.20f,-.45f,-.32f,.10f,.30f,.08f);
                case 3->new Pose(-2.58f,.14f,.24f,-2.24f,-.36f,-.22f,-.19f,.12f,.03f);
                case 4->new Pose(-1.30f,.32f,.36f,-1.13f,-.36f,-.32f,.08f,.06f,0);
                default->new Pose(-1.38f,.12f,.30f,-1.47f,-.41f,-.28f,-.06f,.06f,.02f);
            };
            case 1->mode==1||mode>=2?new Pose(-1.92f,.44f,.50f,-1.92f,-.44f,-.50f,-.12f,.03f,0):
                    new Pose(-1.05f,.70f,.32f,-.95f,-.47f,-.22f,-.04f,.16f,.06f);
            case 2->mode==1||mode>=2?new Pose(-2.50f,.16f,.30f,-1.10f,-.42f,-.26f,-.18f,.36f,.06f):
                    new Pose(-1.80f,.57f,.75f,-1.28f,-.34f,-.15f,.02f,.40f,.12f);
            case 3->mode>=2?new Pose(-1.93f,.24f,.30f,-1.55f,-.43f,-.22f,-.13f,.25f,-.06f):
                    new Pose(-1.28f,.45f,.38f,-.86f,-.55f,-.17f,.08f,.32f,.05f);
            case 4->mode==1?new Pose(-2.12f,.43f,.40f,-1.26f,-.45f,-.30f,-.16f,.20f,.02f):
                    new Pose(-.58f,.82f,.48f,-.92f,-.30f,-.23f,.12f,.38f,.08f);
            default->new Pose(-1.1f,.4f,.3f,-.9f,-.3f,-.2f,0,0,0);
        };
    }
    private static Pose released(int k,int mode){
        if(k==2||k==4){float[] g=AscendantPlayerGestures.get(k,mode,true);if(g!=null)return new Pose(g[0],g[1],g[2],g[3],g[4],g[5],g[7],g[6],0);}
        return switch(k){
            case 0->switch(mode){
                case 1->new Pose(-.62f,-.24f,-.20f,-1.60f,.02f,-.27f,.10f,-.25f,-.03f);
                case 2->new Pose(-.94f,-.70f,-.44f,-1.16f,-.18f,-.20f,.12f,-.45f,-.09f);
                case 3->new Pose(-1.88f,.12f,.48f,-1.65f,-.42f,-.44f,-.04f,.08f,0);
                case 4->new Pose(-.75f,.10f,.25f,-1.08f,-.27f,-.18f,.12f,.03f,0);
                default->new Pose(-1.65f,.08f,.12f,-1.12f,-.41f,-.19f,.08f,-.03f,0);
            };
            case 1->mode==1||mode>=2?new Pose(-1.08f,1.02f,.63f,-1.08f,-1.02f,-.63f,.03f,.0f,0):
                    new Pose(-1.67f,-.14f,.02f,-.84f,-.4f,-.22f,.07f,-.16f,-.05f);
            case 2->mode==1||mode>=2?new Pose(-1.28f,-.28f,-.42f,-.85f,-.18f,-.18f,.29f,-.40f,-.11f):
                    new Pose(-1.46f,-.48f,-.33f,-.68f,-.24f,-.13f,.22f,-.51f,-.12f);
            case 3->mode>=2?new Pose(-.63f,-.16f,-.16f,-1.20f,-.35f,-.20f,.27f,-.18f,-.04f):
                    new Pose(-1.60f,-.39f,-.25f,-1.08f,-.43f,-.24f,.22f,-.33f,-.05f);
            case 4->mode==1?new Pose(-.60f,-.22f,-.23f,-1.15f,-.38f,-.25f,.32f,-.20f,-.04f):
                    new Pose(-1.60f,-.44f,-.32f,-.76f,-.3f,-.17f,.18f,-.34f,-.09f);
            default->new Pose(-1.6f,-.2f,-.15f,-.8f,-.3f,-.2f,.1f,-.2f,0);
        };
    }
}