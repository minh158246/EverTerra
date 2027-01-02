package abyss;
import java.util.*;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.model.player.PlayerModel;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;

/** Remote avatar state uses an expiring packet, local avatar also reads native controls. */
public final class RootGearFlightClient {
    record Seen(int flags,long time){}
    static final Map<Integer,Seen> ACTIVE=new HashMap<>();
    static ClientLevel world;
    static KeyMapping activateKey;
    record PoseBlend(float amount,float age){}
    static final Map<Integer,PoseBlend> POSES=new HashMap<>(),LEGS=new HashMap<>();
    public static long stabilizedLegFrames;public static float maxStabilizedLegDelta;
    static void touch(ClientLevel l){if(world!=l){world=l;ACTIVE.clear();POSES.clear();LEGS.clear();}}
    static void register(){
        var category=KeyMapping.Category.register(RootAbyss.id("wing_controls"));
        activateKey=KeyMappingHelper.registerKeyMapping(new KeyMapping("key.everterra_abyss.corpsewing_activate",InputConstants.Type.KEYBOARD,InputConstants.KEY_LALT,category));
        ClientPlayNetworking.registerGlobalReceiver(RootGearFlight.Status.TYPE,(p,ctx)->{
            var l=ctx.client().level;if(l==null)return;touch(l);
            if(p.flags()==0)ACTIVE.remove(p.entity());else{
                if(ACTIVE.size()>=128&&!ACTIVE.containsKey(p.entity()))ACTIVE.clear();
                ACTIVE.put(p.entity(),new Seen(p.flags(),l.getGameTime()));
            }
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler,mc)->{world=null;ACTIVE.clear();POSES.clear();LEGS.clear();});
        ClientTickEvents.END_CLIENT_TICK.register(mc->{touch(mc.level);if(world!=null)ACTIVE.values().removeIf(v->world.getGameTime()-v.time>30);boolean pressed=false;while(activateKey.consumeClick())pressed=true;if(pressed&&mc.player!=null&&mc.gui.screen()==null&&!mc.player.isSpectator()&&ClientPlayNetworking.canSend(RootGearFlight.Activate.TYPE))ClientPlayNetworking.send(new RootGearFlight.Activate());});
    }
    static boolean powered(int id){var s=ACTIVE.get(id);return s!=null&&(s.flags&1)!=0;}
    static boolean lifting(int id){var s=ACTIVE.get(id);return s!=null&&(s.flags&32)!=0;}
    static boolean sprinting(int id){var s=ACTIVE.get(id);return s!=null&&(s.flags&64)!=0;}
    public static long directedTicks,boostTicks,sprintTicks;
    /** Original mouse-directed motion, matching native Player.travel collision
     * semantics. The server authorizes the state and bounds native fly speed;
     * only the local predicted avatar moves here, not remote entities. */
    public static boolean travel(Player p){
        var mc=Minecraft.getInstance();
        if(mc.player!=p||!powered(p.getId())||!p.getAbilities().flying||!p.isAlive()||p.isPassenger()||p.isInWater())return false;
        boolean boost=boosting(p.getId()),sprint=sprinting(p.getId()),lift=lifting(p.getId());
        double speed=boost?.99:sprint?.72:.48;
        var goal=p.getLookAngle().scale(speed);
        if(lift)goal=new Vec3(goal.x,Math.max(.30,goal.y),goal.z);
        var old=p.getDeltaMovement();
        Vec3 motion=old.lerp(goal,boost?.22:.17);
        if(motion.length()>1.15)motion=motion.normalize().scale(1.15);
        p.setDeltaMovement(motion);
        p.move(MoverType.SELF,motion);
        if(p.horizontalCollision)motion=new Vec3(0,motion.y,0);
        if(p.verticalCollision)motion=new Vec3(motion.x,0,motion.z);
        p.setDeltaMovement(motion);
        p.resetFallDistance();
        directedTicks++;if(boost)boostTicks++;else if(sprint)sprintTicks++;
        return true;
    }
    static boolean cruising(int id){var s=ACTIVE.get(id);return s!=null&&(s.flags&8)!=0;}
    static boolean boosting(int id){var s=ACTIVE.get(id);return s!=null&&(s.flags&16)!=0;}
    static boolean back(int id){var s=ACTIVE.get(id);return s!=null&&(s.flags&4)!=0;}
    static boolean diving(int id){var s=ACTIVE.get(id);return s!=null&&(s.flags&2)!=0;}

    // Visual-only pose: native movement remains authoritative and collision stays
    // vanilla. Hover is upright; cruise/boost smoothly assume a flight pose.
    public static void applyPose(AvatarRenderState state){
        int id=state.id;boolean custom=cruising(id)||diving(id);
        // Body pose and leg pose blend separately: takeoff is already airborne.
        boolean flying=powered(id)||diving(id);
        if(LEGS.size()>128)LEGS.clear();
        var lp=LEGS.getOrDefault(id,new PoseBlend(0,state.ageInTicks));
        float legDt=Math.max(.001f,Math.min(2,state.ageInTicks-lp.age));
        float leg=lp.amount+((flying?1:0)-lp.amount)*(1-(float)Math.exp(-legDt*(flying?.62f:.32f)));
        if(leg>.015f||flying){LEGS.put(id,new PoseBlend(leg,state.ageInTicks));state.walkAnimationSpeed*=1-leg;}else LEGS.remove(id);
        if(state.isFallFlying&&!custom){POSES.remove(id);return;}
        if(POSES.size()>128)POSES.clear();
        var prior=POSES.getOrDefault(id,new PoseBlend(0,state.ageInTicks));
        float dt=Math.max(.001f,Math.min(2,state.ageInTicks-prior.age));
        float target=custom?1:0;
        float amount=prior.amount+(target-prior.amount)*(1-(float)Math.exp(-dt*.32f));
        if(amount<.02f&&!custom){POSES.remove(id);return;}
        POSES.put(id,new PoseBlend(amount,state.ageInTicks));
        state.isFallFlying=true;
        state.fallFlyingTimeInTicks=10f*(float)Math.sqrt(amount);
        state.shouldApplyFlyingYRot=false;state.flyingYRot=0;
    }
    /** PlayerModel tail: replace alternating walk/sprint hips with a paired
     * aerodynamic leg position. The overlay and equipped greaves follow the
     * same parent model parts; no drift between skin and armor. */
    public static void applyLegPose(PlayerModel model,AvatarRenderState state){
        var pose=LEGS.get(state.id);if(pose==null)return;
        float w=Math.clamp(pose.amount,0,1);
        float pitch=lifting(state.id)?.18f:boosting(state.id)?.09f:diving(state.id)?.025f:.045f;
        float outward=boosting(state.id)?.018f:.055f;
        model.leftLeg.xRot+=(pitch-model.leftLeg.xRot)*w;
        model.rightLeg.xRot+=(pitch-model.rightLeg.xRot)*w;
        model.leftLeg.yRot+=(.025f-model.leftLeg.yRot)*w;
        model.rightLeg.yRot+=(-.025f-model.rightLeg.yRot)*w;
        model.leftLeg.zRot+=(-outward-model.leftLeg.zRot)*w;
        model.rightLeg.zRot+=(outward-model.rightLeg.zRot)*w;
        if(w>.985f&&(powered(state.id)||diving(state.id))){
            stabilizedLegFrames++;
            maxStabilizedLegDelta=Math.max(maxStabilizedLegDelta,Math.abs(model.leftLeg.xRot-model.rightLeg.xRot));
        }
    }
}
