package abyss;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.lang.reflect.Proxy;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3f;
import org.joml.Quaternionf;

/** Dorsal claws attach to the actual animated arm, not the handheld item
 * pivot. Better Combat/vanilla can move the arm without separating the glove. */
public final class RootGearClawClient {
    static final Identifier ATLAS=RootAbyss.id("textures/item/legendary_atlas.png");
    public static long leftFrames,rightFrames,firstLeftFrames,firstRightFrames,realAttackEvents,firstAttackFrames,firstSweepFrames,firstCastFrames,thirdCastFrames;
    record Stroke(float start,float duration,float hit,int style,HumanoidArm arm){}
    static volatile Stroke stroke;
    static final java.util.Map<Integer,Long> CASTS=new java.util.HashMap<>();
    static net.minecraft.client.multiplayer.ClientLevel castWorld;
    static void touchCastWorld(net.minecraft.client.multiplayer.ClientLevel l){if(castWorld!=l){castWorld=l;CASTS.clear();}}
    static float castAge(int id){
        var l=Minecraft.getInstance().level;touchCastWorld(l);
        if(l==null)return -1;Long a=CASTS.get(id);if(a==null)return -1;
        float t=l.getGameTime()-a;if(t>20){CASTS.remove(id);return -1;}return t;
    }
    public static void register(){
        registerAttackEvents();
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.registerGlobalReceiver(RootGear.CastPose.TYPE,(packet,ctx)->{
            var l=ctx.client().level;if(l==null)return;touchCastWorld(l);
            if(CASTS.size()>128)CASTS.clear();
            CASTS.put(packet.entity(),l.getGameTime());if(ctx.client().player!=null&&ctx.client().player.getId()==packet.entity())stroke=null;
        });
        LivingEntityRenderLayerRegistrationCallback.EVENT.register((type,renderer,helper,context)->{
            if(renderer instanceof AvatarRenderer<?> avatar)helper.register(new TalonLayer(avatar));
        });
    }
    static class TalonLayer extends RenderLayer<AvatarRenderState,PlayerModel>{
        TalonLayer(AvatarRenderer<?> parent){super(parent);}
        @Override public void submit(PoseStack pose,SubmitNodeCollector nodes,int light,AvatarRenderState st,float yRot,float xRot){
            if(st.isInvisible||st.isSpectator)return;
            var mc=Minecraft.getInstance();
            if(mc.player!=null&&st.id==mc.player.getId()&&mc.options.getCameraType().isFirstPerson())return;
            hand(pose,nodes,light,st.rightHandItemStack,HumanoidArm.RIGHT);
            hand(pose,nodes,light,st.leftHandItemStack,HumanoidArm.LEFT);
        }
        void hand(PoseStack pose,SubmitNodeCollector nodes,int light,ItemStack stack,HumanoidArm arm){
            if(!stack.is(RootGear.CLAW))return;
            boolean right=arm==HumanoidArm.RIGHT;
            if(right)rightFrames++;else leftFrames++;
            pose.pushPose();
            var model=getParentModel();
            (right?model.rightArm:model.leftArm).translateAndRotate(pose);
            pose.scale(1f/16,1f/16,1f/16);
            pose.translate(right?-.75f:.75f,0,0);
            nodes.submitCustomGeometry(pose,RenderTypes.entityTranslucent(ATLAS),(p,v)->claw(new RootGearClient.Mesh(p,v,light),right?-1:1));
            pose.popPose();
        }
    }
    /** Optional, real Better Combat attack start. Reflection keeps the addon
     * optional; no synthetic repeated swings while merely holding attack. */
    static void registerAttackEvents(){
        if(!FabricLoader.getInstance().isModLoaded("bettercombat"))return;
        try{
            var events=Class.forName("net.bettercombat.api.client.BetterCombatClientEvents");
            var listener=Class.forName("net.bettercombat.api.client.BetterCombatClientEvents$PlayerAttackStart");
            Object publisher=events.getField("ATTACK_START").get(null);
            Object callback=Proxy.newProxyInstance(listener.getClassLoader(),new Class<?>[]{listener},(self,method,args)->{
                if(!method.getName().equals("onPlayerAttackStart")||args==null||args.length!=2)return null;
                if(!(args[0] instanceof LocalPlayer p))return null;
                Object h=args[1];var t=h.getClass();
                ItemStack stack=(ItemStack)t.getMethod("itemStack").invoke(h);
                if(!stack.is(RootGear.CLAW))return null;
                boolean off=(Boolean)t.getMethod("isOffHand").invoke(h);
                Object atk=t.getMethod("attack").invoke(h);
                String anim=(String)atk.getClass().getMethod("animation").invoke(atk);
                float hit=(float)((Number)t.getMethod("upswingRate").invoke(h)).doubleValue();
                if(!Float.isFinite(hit)||hit<.15f||hit>.85f)hit=.45f;
                int style=anim.contains("rake_up")||anim.contains("uppercut")?2:anim.contains("rake_down")?0:1;
                float speed=(float)p.getAttributeValue(Attributes.ATTACK_SPEED);
                float duration=Math.clamp(20f/Math.max(.6f,speed)*.88f,7f,24f);
                stroke=new Stroke(p.tickCount,duration,hit,style,off?p.getMainArm().getOpposite():p.getMainArm());
                realAttackEvents++;
                return null;
            });
            publisher.getClass().getMethod("register",Object.class).invoke(publisher,callback);
        }catch(ReflectiveOperationException|LinkageError e){System.err.println("[Rootgnawer] optional BC attack event "+e);}
    }
    static float ease(float u){u=Math.clamp(u,0,1);return u*u*(3-2*u);}
    /** Real gauntlets in first person independent of BC's hidden-hand frames.
     * BC still owns actual attack timing/hit and all third-person arm motion. */
    public static void firstPersonPair(PoseStack pose,SubmitNodeCollector nodes,PlayerRenderState prs,FirstPersonHandsAndItemsRenderState hands,float partial){
        var mc=Minecraft.getInstance();var p=mc.player;
        if(p==null||prs.avatarRenderState==null||hands.isScoping||p.isSpectator())return;
        var st=prs.avatarRenderState;
        var main=p.getMainArm();
        float cast=castAge(p.getId());if(cast>=0)cast+=partial;
        Stroke active=cast>=0?null:stroke;
        float age=p.tickCount+Math.clamp(partial,0f,1f);
        if(active!=null&&(age-active.start<0||age-active.start>=active.duration)){stroke=null;active=null;}
        // Native fallback for users not running Better Combat.
        if(cast<0&&active==null&&st.swingAnimation>.002f&&st.swingAnimation<.99f){
            boolean off=hands.attackHand==net.minecraft.world.InteractionHand.OFF_HAND;
            ItemStack item=off?p.getOffhandItem():p.getMainHandItem();
            if(item.is(RootGear.CLAW))active=new Stroke(age-st.swingAnimation*9,9,.44f,1,off?main.getOpposite():main);
        }
        if(p.getMainHandItem().is(RootGear.CLAW))firstHand(pose,nodes,st.lightCoords,main,age,active,st.skin,cast);
        if(p.getOffhandItem().is(RootGear.CLAW))firstHand(pose,nodes,st.lightCoords,main.getOpposite(),age,active,st.skin,cast);
    }
    // Camera-space authored attack poses: windup, impact, drag-through,
    // then recovery. x is mirrored by hand, not a symmetric forward poke.
    record HandPose(float x,float y,float z,float roll,float yaw,float pitch,float twist){}
    static final HandPose REST=new HandPose(.36f,-.35f,-.80f,-6,4,-60,20);
    static final HandPose[][] RAKES={
        {new HandPose(.53f,-.09f,-.82f,-24,-18,-77,8),
         new HandPose(.15f,-.11f,-1.00f,29,45,-61,65),
         new HandPose(-.18f,-.43f,-.86f,58,63,-31,87)}, // downward rip
        {new HandPose(.55f,-.23f,-.81f,-21,-24,-58,8),
         new HandPose(.08f,-.13f,-1.01f,22,48,-65,77),
         new HandPose(-.25f,-.25f,-.84f,49,70,-49,100)}, // cross-body sweep
        {new HandPose(.46f,-.46f,-.82f,-15,-11,-34,10),
         new HandPose(.13f,-.16f,-1.03f,22,30,-63,45),
         new HandPose(-.13f,.09f,-.84f,42,40,-87,76)} // upward hook
    };
    static float lerp(float a,float b,float t){return a+(b-a)*t;}
    static HandPose blend(HandPose a,HandPose b,float u){
        float t=ease(u);
        return new HandPose(lerp(a.x,b.x,t),lerp(a.y,b.y,t),lerp(a.z,b.z,t),lerp(a.roll,b.roll,t),lerp(a.yaw,b.yaw,t),lerp(a.pitch,b.pitch,t),lerp(a.twist,b.twist,t));
    }
    static void firstHand(PoseStack pose,SubmitNodeCollector nodes,int light,HumanoidArm arm,float age,Stroke active,net.minecraft.world.entity.player.PlayerSkin skin,float cast){
        boolean right=arm==HumanoidArm.RIGHT;int side=right?1:-1;
        if(right)firstRightFrames++;else firstLeftFrames++;
        HandPose h=REST;
        if(cast>=0&&cast<19){
            HandPose raise=new HandPose(.47f,-.06f,-.86f,-25,-18,-78,14);
            HandPose cross=new HandPose(.16f,-.11f,-1.01f,31,38,-68,68);
            HandPose rip=new HandPose(.46f,-.40f,-.92f,-12,-18,-28,48);
            if(cast<4)h=blend(REST,raise,cast/4);
            else if(cast<7)h=blend(raise,cross,(cast-4)/3);
            else if(cast<11)h=blend(cross,rip,(cast-7)/4);
            else h=blend(rip,REST,(cast-11)/8);
            firstCastFrames++;
        }else if(active!=null){
            float phase=Math.clamp((age-active.start)/active.duration,0,1);
            if(active.arm==arm){
                HandPose[] poses=RAKES[active.style];
                float startCut=active.hit*.70f,endCut=active.hit+(1-active.hit)*.40f;
                if(phase<startCut)h=blend(REST,poses[0],phase/startCut);
                else if(phase<active.hit)h=blend(poses[0],poses[1],(phase-startCut)/(active.hit-startCut));
                else if(phase<endCut)h=blend(poses[1],poses[2],(phase-active.hit)/(endCut-active.hit));
                else h=blend(poses[2],REST,(phase-endCut)/(1-endCut));
                firstAttackFrames++;
                if(h.x<.04f)firstSweepFrames++;
            }else{
                float guard=(float)Math.sin(Math.PI*phase);
                h=blend(REST,new HandPose(.44f,-.39f,-.72f,-14,-6,-52,15),guard);
            }
        }
        // Two fixed-length segments connect the wrist to a camera-relative
        // shoulder. The target is reach-clamped instead of stretching skin.
        float movement=cast>=0?(float)Math.sin(Math.PI*Math.clamp(cast/19,0,1)):active!=null?(float)Math.sin(Math.PI*Math.clamp((age-active.start)/active.duration,0,1)):0;
        Quaternionf requested=new Quaternionf().rotateZ((float)Math.toRadians(side*h.roll))
            .rotateY((float)Math.toRadians(side*h.yaw)).rotateX((float)Math.toRadians(h.pitch))
            .rotateY((float)Math.toRadians(180f-side*h.twist));
        Vector3f wantedAxis=requested.transform(pt(0,1,0));
        Vector3f center=pt(side*h.x,h.y,h.z);
        float insertion=(8.5f-.89f)*.043f;
        Vector3f wrist=new Vector3f(center).fma(-insertion,wantedAxis);
        Vector3f shoulder=pt(side*(.45f-.10f*movement),-.71f+.055f*movement,-.22f-.15f*movement);
        final float upper=.282f,lower=.223f;
        Vector3f aim=new Vector3f(wrist).sub(shoulder);
        float length=Math.clamp(aim.length(),.08f,upper+lower-.005f);
        aim.normalize();wrist.set(shoulder).fma(length,aim);
        float along=(upper*upper-lower*lower+length*length)/(2*length);
        float bend=(float)Math.sqrt(Math.max(0,upper*upper-along*along));
        Vector3f mid=new Vector3f(shoulder).fma(along,aim);
        Vector3f bendAxis=pt(side*.73f,-1f,.25f);
        bendAxis.fma(-bendAxis.dot(aim),aim);
        if(bendAxis.lengthSquared()<1e-6f){bendAxis.set(side*.7f,-1,.25f);bendAxis.fma(-bendAxis.dot(aim),aim);}
        bendAxis.normalize();
        Vector3f elbow=new Vector3f(mid).fma(bend,bendAxis);
        Vector3f axis=new Vector3f(wrist).sub(elbow).normalize();
        Quaternionf correction=new Quaternionf().rotationTo(wantedAxis,axis);
        Quaternionf aligned=correction.mul(requested,new Quaternionf());
        // At rest keep the approved wrist roll; blend the joint correction
        // gradually so attack starts/recovery don't pop.
        Quaternionf orientation=new Quaternionf(requested).slerp(aligned,.28f*movement);
        Vector3f drawAxis=orientation.transform(pt(0,1,0));
        center.set(wrist).fma(insertion,drawAxis);
        // Body follows the strike, but prevent the camera-near cuff from
        // expanding over the entire screen. Translate the whole chain:
        // bone lengths do not change.
        float push=Math.min(0,-.79f-center.z);
        float across=Math.clamp(center.x,-.58f,.58f)-center.x;
        center.add(across,0,push);shoulder.add(across,0,push);
        elbow.add(across,0,push);wrist.add(across,0,push);
        if(skin!=null){
            Vector3f s0=new Vector3f(shoulder),e0=new Vector3f(elbow),w0=new Vector3f(wrist);
            nodes.submitCustomGeometry(pose,RenderTypes.entityTranslucent(skin.body().texturePath()),(p,v)->{
                skinSegment(p,v,light,right,s0,e0,0,6);
                skinSegment(p,v,light,right,e0,w0,6,12);
            });
        }
        pose.pushPose();
        pose.translate(center.x,center.y,center.z);
        pose.rotate(orientation);
        pose.scale(.043f,.043f,.043f);
        pose.translate(0,-8.5f,0);
        nodes.submitCustomGeometry(pose,RenderTypes.entityTranslucent(ATLAS),(p,v)->{
            var m=new RootGearClient.Mesh(p,v,light);
            // The forearm continues behind the camera in wide follow-through;
            // never expose a floating, abruptly cut-off gauntlet.
            m.box(-2.0f,.8f,-2.04f,4.0f,3.65f,4.08f,0);
            m.box(-2.16f,2.42f,-2.22f,4.32f,.6f,4.44f,1);
            m.box(-2.18f,3.27f,-2.23f,4.36f,.34f,4.46f,15);
            claw(m,right?-1:1);
        });
        pose.popPose();
    }
    public static void applyCastPose(PlayerModel m,AvatarRenderState s){
        float age=castAge(s.id);
        if(age<0||age>=19||!s.rightHandItemStack.is(RootGear.CLAW)||!s.leftHandItemStack.is(RootGear.CLAW))return;
        float pitch,roll,yaw,torso,w;
        if(age<4){w=ease(age/4);pitch=lerp(0,-1.94f,w);roll=lerp(0,.65f,w);yaw=lerp(0,.18f,w);torso=-.13f*w;}
        else if(age<7){w=ease((age-4)/3);pitch=lerp(-1.94f,-1.35f,w);roll=lerp(.65f,-.37f,w);yaw=lerp(.18f,-.38f,w);torso=lerp(-.13f,.13f,w);}
        else if(age<11){w=ease((age-7)/4);pitch=lerp(-1.35f,-.25f,w);roll=lerp(-.37f,.52f,w);yaw=lerp(-.38f,.15f,w);torso=lerp(.13f,.37f,w);}
        else{w=ease((age-11)/8);pitch=lerp(-.25f,0,w);roll=lerp(.52f,0,w);yaw=lerp(.15f,0,w);torso=lerp(.37f,0,w);}
        m.rightArm.setRotation(pitch,yaw,roll);
        m.leftArm.setRotation(pitch,-yaw,-roll);
        m.rightSleeve.setRotation(pitch,yaw,roll);m.leftSleeve.setRotation(pitch,-yaw,-roll);
        m.body.xRot=torso;
        thirdCastFrames++;
    }
    static void skinSegment(PoseStack.Pose pose,com.mojang.blaze3d.vertex.VertexConsumer v,int light,boolean right,Vector3f a,Vector3f b,int v0,int v1){
        float u0=right?40:32,t0=right?20:52;
        Vector3f d=new Vector3f(b).sub(a).normalize();
        Vector3f ref=Math.abs(d.x)<.93f?pt(1,0,0):pt(0,0,1);
        Vector3f x=new Vector3f(ref).fma(-ref.dot(d),d).normalize(),z=new Vector3f(d).cross(x).normalize();
        float r=.081f;
        // Both segments overlap by a few pixels at the elbow for a closed joint.
        Vector3f p0=new Vector3f(a).fma(-.018f,d),p1=new Vector3f(b).fma(.018f,d);
        Vector3f[] q=new Vector3f[8];
        int[] sx={-1,1,1,-1},sz={-1,-1,1,1};
        for(int k=0;k<4;k++){
            q[k]=new Vector3f(p0).fma(r*sx[k],x).fma(r*sz[k],z);
            q[k+4]=new Vector3f(p1).fma(r*sx[k],x).fma(r*sz[k],z);
        }
        float[] us={u0+4,u0+8,u0+12,u0};
        for(int f=0;f<4;f++){
            int g=(f+1)%4;
            Vector3f[] face={q[f],q[g],q[g+4],q[f+4]};
            Vector3f n=new Vector3f(face[1]).sub(face[0]).cross(new Vector3f(face[2]).sub(face[0])).normalize();
            for(int k=0;k<4;k++){
                Vector3f t=face[k];
                float uu=(us[f]+((k==1||k==2)?4:0))/64f,vv=(t0+(k>=2?v1:v0))/64f;
                v.addVertex(pose,t.x,t.y,t.z).setColor(0xffffffff).setUv(uu,vv)
                    .setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose,n.x,n.y,n.z);
            }
        }
    }
    static Vector3f pt(float x,float y,float z){return new Vector3f(x,y,z);}
    static void bone(RootGearClient.Mesh m,float x,float y,float z,float xx,float yy,float zz,float a,float b,int tile){
        m.beam(pt(x,y,z),pt(xx,yy,zz),a,b,tile,false,255);
    }
    static void claw(RootGearClient.Mesh m,int side){
        // Dark fitted hide beneath a sculpted fossil exoskeleton.
        m.box(-2.20f,4.40f,-2.27f,4.40f,1.10f,4.54f,0);
        m.box(-2.13f,5.48f,-2.32f,4.26f,4.10f,.58f,0);
        m.box(-2.15f,5.48f,-1.74f,.55f,3.70f,3.61f,1);
        m.box(1.60f,5.48f,-1.74f,.55f,3.70f,3.61f,1);
        m.box(-1.70f,8.50f,1.92f,3.40f,1.06f,.48f,0);
        // Interlocking elongated fossil ribs: curved around the real
        // cuff cross section (front, corners, sides, and return at the back).
        for(int i=0;i<4;i++){
            float y=5.05f+i*1.13f,w=2.08f-i*.035f;
            bone(m,0,y-.19f,-2.59f,0,y+.45f,-2.84f,.44f,.32f,4);
            for(int r:new int[]{-1,1}){
                float yr=y+.23f;
                bone(m,0,y,-2.69f,r*1.19f,y-.22f,-2.79f,.30f,.24f,4);
                bone(m,r*1.19f,y-.22f,-2.79f,r*w,yr,-2.60f,.25f,.22f,4);
                bone(m,r*w,yr,-2.60f,r*2.43f,yr+.13f,-1.83f,.22f,.23f,4);
                bone(m,r*2.43f,yr+.13f,-1.83f,r*2.46f,yr+.24f,-.47f,.23f,.20f,4);
                bone(m,r*2.46f,yr+.24f,-.47f,r*2.39f,yr+.41f,.92f,.20f,.14f,4);
                bone(m,r*2.39f,yr+.41f,.92f,r*2.00f,yr+.55f,1.91f,.14f,.075f,15);
                bone(m,r*2.00f,yr+.55f,1.91f,r*1.25f,yr+.60f,2.30f,.075f,.035f,4);
                // Short darker mineral grooves along the bony cortex.
                bone(m,r*1.19f,y-.10f,-2.92f,r*w,yr+.11f,-2.71f,.080f,.045f,15);
            }
        }
        // Three separated large talons along the OUTER side of each wrist.
        // The hand front stays clear; left/right are true mirrors.
        for(int i=0;i<3;i++){
            float z=(i-1)*1.47f,len=i==1?6.75f:(i==0?5.95f:5.65f);
            float x0=side*2.39f,x1=side*3.58f,x2=side*4.24f,x3=side*3.90f,x4=side*2.79f;
            float y0=8.64f,y1=y0+len*.31f,y2=y0+len*.64f,y3=y0+len*.85f,y4=y0+len;
            // Bony sockets are embedded in the cuff, not floating blades.
            bone(m,side*1.93f,6.55f,z,side*2.72f,8.48f,z,.47f,.53f,15);
            bone(m,side*2.20f,7.67f,z,x0,y0,z,.62f,.55f,4);
            bone(m,x0,y0,z,x1,y1,z,.57f,.47f,4);
            bone(m,x1,y1,z,x2,y2,z,.47f,.35f,4);
            bone(m,x2,y2,z,x3,y3,z,.35f,.21f,4);
            bone(m,x3,y3,z,x4,y4,z,.21f,.024f,4);
            // Weathered longitudinal bone seam and root grooves.
            bone(m,x0+side*.38f,y0+.20f,z-.17f,x1+side*.29f,y1,z-.16f,.12f,.10f,15);
            bone(m,x1+side*.29f,y1,z-.16f,x2+side*.18f,y2,z-.12f,.10f,.035f,15);
            bone(m,side*2.54f,7.28f,z-.45f,side*2.70f,8.18f,z-.30f,.13f,.07f,9);
        }
        // Bone wrist brace, short spurs and a restrained abyssal seam.
        bone(m,-2.08f,4.69f,-2.35f,2.08f,4.69f,-2.35f,.36f,.36f,15);
        bone(m,side*2.08f,5.10f,-1.80f,side*2.60f,6.35f,-2.06f,.37f,.06f,4);
        bone(m,side*2.08f,5.10f,1.80f,side*2.60f,6.35f,2.06f,.37f,.06f,4);
        m.beam(pt(0,6.56f,-2.98f),pt(0,7.17f,-2.99f),.10f,.065f,10,true,255);
    }
}
