package com.everterra.next.client;

import com.everterra.next.mining.Moonhunter96;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Genuine first-person archer pose, expressed in camera-local coordinates.
 * This class only samples actual native use and confirmed ability timelines.
 * The renderer supplies the real avatar skin arms and native item model;
 * this class does not modify camera, use-item state, projectile or gameplay.
 */
public final class Artemis106FirstPersonPose {
    public static final int IDLE=0,NORMAL=1,NORMAL_RELEASE=2,X=3,Z=4,R=5,V=6,ULT=7;
    public static final float SCALE=.88f;
    private static final double H=Math.sqrt(.5);
    // One local visual-use sample, not a gameplay charge or extra packet.
    // The last actual string anchor allows an organic real release gesture.
    private static int lastNormalUser=-1,lastNormalTick=-1000;
    private static boolean lastNormalRight;
    private static float lastNormalDraw;
    private Artemis106FirstPersonPose(){}
    public record Frame(int mode,boolean right,int stage,float scale,float draw,float recoil,float stance,
                        boolean supportVisible,Vec3 grip,Quaternionf rotation,Vec3 nock,
                        Vec3 gripHand,Vec3 supportHand,Vec3 arrow,Vec3 limb){}
    private static float smooth(float t){t=Math.clamp(t,0,1);return t*t*(3-2*t);}
    private static Vector3f v(Vec3 p){return new Vector3f((float)p.x,(float)p.y,(float)p.z);}
    private static Quaternionf axes(Vec3 d,Vec3 u){
        Vec3 xx=d.add(u).scale(H),yy=u.subtract(d).scale(H),zz=d.cross(u);
        Matrix3f m=new Matrix3f().setColumn(0,v(xx)).setColumn(1,v(yy)).setColumn(2,v(zz));
        return new Quaternionf().setFromNormalized(m);
    }
    private static Vec3 idle(boolean right){return new Vec3((right?1:-1)*.49,-.300,-1.00);}
    private static Vec3 aimed(boolean right){return new Vec3((right?1:-1)*.40,-.235,-.92);}
    private static Vec3 towardReticle(Vec3 grip,boolean right){
        // Primarily forward, mild inward inclination (20â€“24 degrees).
        double dx=(right?-1:1)*.36,dy=dx*grip.y/grip.x;
        dy=Math.clamp(dy,-.22,.22);
        return new Vec3(dx,dy,-Math.sqrt(Math.max(.001,1-dx*dx-dy*dy))).normalize();
    }
    private static Vec3 upright(Vec3 grip,Vec3 d,int stage,float scale){
        double pull=5.7*smooth(stage/20f);
        // Both true primary tips share the same rearward offset on the shaft;
        // make their projected vertical line exact, not a 45-degree tilt.
        Vec3 l=grip.add(d.scale((-.41-pull*.28)*scale/16));
        Vec3 u=d.cross(new Vec3(l.z,0,-l.x)).normalize();
        if(u.lengthSqr()<.01)u=new Vec3(0,1,0).subtract(d.scale(d.y)).normalize();
        if(u.y<0)u=u.scale(-1);
        return u;
    }
    private static Vec3 axialRoll(Vec3 d,Vec3 u,double deg){
        double a=Math.toRadians(deg);
        return u.scale(Math.cos(a)).add(d.cross(u).scale(Math.sin(a))).normalize();
    }
    /** Pure mode sampling. X roll is around the real shaft, R elevation
     * from the summoned Moon's view-space direction, all other modes forward.
     */
    public static Frame sample(int mode,boolean right,int stage,float draw,float recoil,float stance,
                               float follow,boolean supportAllowed,float elevation,float yaw,float roll){
        stage=Math.clamp(stage,0,20);draw=Math.clamp(draw,0,1);recoil=Math.clamp(recoil,0,1);
        stance=Math.clamp(stance,0,1);follow=Math.clamp(follow,0,1);
        double sign=right?1:-1;
        float scale=SCALE;
        Vec3 g=idle(right).lerp(aimed(right),stance);
        if(mode==NORMAL||mode==Z||mode==V||mode==ULT){
            // A modest actual pull toward the cheek as tension grows;
            // real draw model and hands remain anchored together.
            // Separate arm lift from the actual moving string. At early
            // tension the grip reaches forward, then settles slightly
            // back as the real draw finishes.
            g=g.add(sign*.016*draw,-.012*draw,-.035*(1-draw)*stance+.035*draw+.040*recoil);
            if(mode==Z)g=g.add(-sign*.032*stance,-.005*draw,.025*draw);
            if(mode==ULT){g=g.add(-sign*.045*stance,.055*stance+.044*recoil,.025*draw+.07*recoil);scale=SCALE+.045f*draw;}
            if(mode==V)g=g.add(0,.025*recoil,.042*recoil);
        }else if(mode==NORMAL_RELEASE){
            g=g.add(sign*.014*recoil,.012*recoil,.045*recoil);
        }else if(mode==X){
            // Deliberately low / horizontal only on Lunar Pursuit.
            Vec3 low=new Vec3(sign*.445,-.325,-1.03);
            // Stay in one low ready position between actual arrows.
            // Only the small string pull and wrist release move each volley.
            float lowWeight=smooth(stance/.64f);
            g=idle(right).lerp(low,lowWeight).add(0,.012*recoil,.035*draw+.022*recoil);
            scale=SCALE-.03f*stance;
        }else if(mode==R){
            // Upward Moonfall invocation: raise the bow gently, leave space
            // above it for the actual lunar globe and keep hands in frame.
            Vec3 high=new Vec3(sign*.400,-.205,-1.00);
            g=idle(right).lerp(high,stance).add(0,.018*draw+.018*recoil,.035*draw+.045*recoil);
            scale=SCALE-.04f*stance;
        }
        Vec3 d=towardReticle(g,right);
        if(mode==X){
            // X rolls below the crosshair without forcing the shaft to pitch
            // steeply upward from a low grip. It still points forward and
            // the actual server volley follows the player's ordinary aim.
            Vec3 lowAxis=new Vec3(-sign*.34,.03,-Math.sqrt(1-.34*.34-.03*.03));
            d=d.lerp(lowAxis,stance).normalize();
        }
        if(mode==R){
            double el=Math.toRadians(Math.clamp(elevation,-8,42));
            double az=Math.toRadians(Math.clamp(yaw,-18,18));
            Vec3 moon=new Vec3(Math.sin(az)*Math.cos(el),Math.sin(el),-Math.cos(az)*Math.cos(el));
            d=d.lerp(moon,stance).normalize();
        }
        Vec3 u=upright(g,d,stage,scale);
        if(mode==X)u=axialRoll(d,u,-roll);
        Vec3 nock=g.add(d.scale((-.41-5.7*smooth(stage/20f))*scale/16));
        // Main fist beside the real handle. The draw fist remains close to
        // the actual moving nock, then follows through toward cheek/lower
        // edge after confirmed release. The near-lens arm need not extend
        // physically from a fake second camera or invisible torso.
        Vec3 gripping=g.add(-sign*.029,-.083,.038);
        Vec3 handNock=nock;
        if(mode==NORMAL_RELEASE&&recoil>.015f){
            // String has already returned in the model. The real draw hand
            // begins at its last actual anchor and settles separately.
            double trailingPull=5.7*smooth(draw)*recoil;
            handNock=g.add(d.scale((-.41-trailingPull)*scale/16));
        }else if((mode==X||mode==R||mode==Z||mode==V||mode==ULT)&&stage==0&&(recoil>.015f||follow>.015f)){
            // The actual fired model arrow disappears on launch; release
            // hand retains a short virtual previous anchor, not a second
            // visible held arrow, and settles on the follow-through.
            double trailingPull=5.7*Math.max(draw,Math.max(recoil,follow*.70));
            handNock=g.add(d.scale((-.41-trailingPull)*scale/16));
        }
        Vec3 pulling=handNock.add(sign*(.009+.08*follow),-.083-.28*(1-stance)-.12*follow,.043+.13*follow+.046*recoil);
        boolean two=supportAllowed&&mode!=IDLE&&(stance>.055f||draw>.04f||recoil>.05f);
        return new Frame(mode,right,stage,scale,draw,recoil,stance,two,g,axes(d,u),nock,gripping,pulling,d,u);
    }
    /** Live sample only from a real held native bow and current confirmed cast. */
    public static Frame frame(LivingEntity p,ItemStack stack,InteractionHand hand,float partial){
        if(p==null||stack==null||!stack.is(Moonhunter96.BOW))return null;
        boolean right=hand.asArm(p.getMainArm())==HumanoidArm.RIGHT;
        ItemStack off=hand==InteractionHand.MAIN_HAND?p.getOffhandItem():p.getMainHandItem();
        boolean free=off.isEmpty()||off.is(ItemTags.ARROWS);
        int stage=Artemis105AimPose.modelStage(p,stack);
        if(p.isUsingItem()){
            if(p.getUsedItemHand()!=hand||!p.getUseItem().is(Moonhunter96.BOW))return null;
            float used=Math.max(0,p.getTicksUsingItem(partial));
            float draw=(float)Math.clamp(used*Artemis98Client.drawFactor(p.getId())/20.0,0,1);
            lastNormalUser=p.getId();lastNormalRight=right;lastNormalDraw=draw;lastNormalTick=p.tickCount;
            return sample(NORMAL,right,stage,draw,0,smooth(used/6.5f),0,free,0,0,0);
        }
        if(hand==InteractionHand.MAIN_HAND){
            var ult=Artemis112SyzygyVisual.pose(p.getId(),partial);if(ult!=null)return sample(ULT,right,stage,ult.draw(),ult.recoil(),ult.stance(),ult.follow(),free,0,0,0);
            var v=Artemis110LunarVisual.pose(p.getId(),partial);
            if(v!=null)return sample(V,right,stage,v.draw(),v.recoil(),v.stance(),v.follow(),free,0,0,0);
            var r=Artemis102MoonInvocationPose.pose(p.getId(),partial);
            if(r!=null)return sample(R,right,stage,r.draw(),r.recoil(),r.lift(),r.follow(),free,r.elevationDegrees(),r.yawDegrees(),0);
            var x=Artemis100PursuitVisual.xFrame(p.getId(),partial);
            var gesture=Artemis100PursuitVisual.xGesture(p.getId(),partial);
            if(x!=null&&gesture!=null)return sample(X,right,stage,x.draw(),x.release(),x.stance(),x.follow(),free,0,0,gesture.roll());
            var z=Artemis98CrescentHuntVisual.poseFrame(p.getId(),partial);
            if(z!=null)return sample(Z,right,stage,z.draw(),z.release(),z.stance(),z.follow(),free,0,0,0);
        }
        float recoil=Moonhunter98Visual.normalReleaseProgress(p.getId(),partial);
        if(recoil>.015f){
            float remembered=lastNormalUser==p.getId()&&lastNormalRight==right&&p.tickCount-lastNormalTick<14?lastNormalDraw:0;
            float follow=(float)Math.sin(Math.PI*(1-recoil))*(.65f+.35f*recoil);
            return sample(NORMAL_RELEASE,right,stage,remembered,recoil,smooth(recoil),follow,free,0,0,0);
        }
        return sample(IDLE,right,stage,0,0,0,0,free,0,0,0);
    }
}
