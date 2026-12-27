package com.everterra.next.client;

import com.everterra.next.mining.Moonhunter96;
import com.everterra.next.mining.Moonhunter98Payload;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import java.util.*;
import static com.everterra.next.client.ApeironGeometry.*;

/** Independent lunar archer visuals. All impacts come from confirmed server events.
 * The actual arrow remains a vanilla projectile and trajectory is sampled from it. */
public final class Moonhunter98Visual {
    private static final Identifier MATERIAL=Identifier.fromNamespaceAndPath("everterra_next","textures/effect/moonhunter98_material.png");
    private static final int MOON=0xe5f5ff,LILAC=0xb48df4,PLUM=0x6946ba,TEAL=0x6fdfdd,PALE=0xd1e6ff;
    private static ClientLevel world;
    private static final ArrayList<Effect> effects=new ArrayList<>();
    private static final Map<Integer,Long> releases=new HashMap<>();
    private static final long[] frames=new long[5];
    private static final class Effect {
        final Moonhunter98Payload p;final long born;final ArrayDeque<Vec3> trail=new ArrayDeque<>();
        Effect(Moonhunter98Payload p,long born){this.p=p;this.born=born;}
    }
    private Moonhunter98Visual(){}
    public static long frames(int mode){return frames[Math.clamp(mode,0,4)];}
    private static void touch(ClientLevel l){if(l!=world){world=l;effects.clear();releases.clear();}}
    public static void register(){
        ClientPlayNetworking.registerGlobalReceiver(Moonhunter98Payload.TYPE,(p,ctx)->{
            ClientLevel l=ctx.client().level;
            if(l==null||!p.valid()||!p.dimension().equals(l.dimension().identifier().toString()))return;
            touch(l);
            if(p.mode()==1){effects.removeIf(e->e.p.mode()==1&&e.p.caster()==p.caster()&&e.p.entity()==p.entity());while(effects.stream().filter(e->e.p.mode()==1&&e.p.caster()==p.caster()).count()>=6){for(int i=0;i<effects.size();i++){Effect e=effects.get(i);if(e.p.mode()==1&&e.p.caster()==p.caster()){effects.remove(i);break;}}}}
            if(p.mode()==0)releases.put(p.caster(),l.getGameTime());
            if(effects.size()>=64)effects.remove(0);
            effects.add(new Effect(p,l.getGameTime()));
        });
        ClientTickEvents.END_CLIENT_TICK.register(mc->{
            touch(mc.level);if(world==null)return;
            long t=world.getGameTime();
            releases.entrySet().removeIf(x->t-x.getValue()>12);
            effects.removeIf(e->t-e.born>e.p.duration()||(e.p.mode()==1&&t-e.born>6&&!(world.getEntity(e.p.entity()) instanceof LivingEntity le&&le.isAlive())));
            for(Effect e:effects)if(e.p.mode()==0){
                if(world.getEntity(e.p.entity()) instanceof AbstractArrow arrow&&arrow.getDeltaMovement().lengthSqr()>.08){
                    Vec3 pos=arrow.position();if(e.trail.isEmpty()||pos.distanceToSqr(e.trail.peekLast())>.015){e.trail.addLast(pos);while(e.trail.size()>7)e.trail.removeFirst();}
                }else if(!e.trail.isEmpty())e.trail.removeFirst();
            }
        });
        LevelRenderEvents.COLLECT_SUBMITS.register(context->{
            if(world==null||world!=Minecraft.getInstance().level)return;
            var camState=context.levelState().cameraRenderState;Vec3 cam=camState.pos;
            float partial=camState.cameraEntityPartialTicks;double now=world.getGameTime()+partial;
            var active=effects.stream().filter(e->now-e.born<=e.p.duration()&&cam.distanceToSqr(e.p.center())<100*100).limit(Artemis98Quality.get()==0?12:Artemis98Quality.get()==1?18:24).toList();
            var draw=world.players().stream().filter(p->p.isUsingItem()&&p.getUseItem().is(Moonhunter96.BOW)&&p.distanceToSqr(cam)<48*48)
               .limit(Artemis98Quality.get()==0?3:Artemis98Quality.get()==1?5:8).toList();
            if(active.isEmpty()&&draw.isEmpty())return;
            context.submitNodeCollector().submitCustomGeometry(context.poseStack(),RenderTypes.entityTranslucentEmissive(MATERIAL),(pose,v)->{
                for(var e:active)drawEffect(pose,v,e,cam,now,partial);
                for(var p:draw)drawCharge(pose,v,p,cam,partial);
            });
        });
    }
    private static void drawCharge(PoseStack.Pose pose,VertexConsumer v,LivingEntity p,Vec3 cam,float partial){
        double t=sat(p.getTicksUsingItem(partial)*Artemis98Client.drawFactor(p.getId())/20.0),q=ease(t);
        if(q<.05)return;frames[3]++;
        Vec3 forward=unit(p.getLookAngle()),side=unit(forward.cross(Y)),up=unit(side.cross(forward));
        Vec3 c=p.getEyePosition(partial).subtract(cam).add(forward.scale(.85)).add(side.scale(.28));
        Mesh g=new Mesh(pose,v,1);
        if(p==Minecraft.getInstance().player&&Minecraft.getInstance().options.getCameraType().isFirstPerson()){
            // Luminous, narrow lunar streams next to the actual hand. All vertices remain in the outer quarter of the view.
            float hand=p.getUsedItemHand().asArm(p.getMainArm())==HumanoidArm.RIGHT?1:-1;
            Vec3 lateral=side.scale(hand);
            Vec3 grip=p.getEyePosition(partial).subtract(cam).add(forward.scale(1.28)).add(lateral.scale(.88)).add(up.scale(-.16));
            double phase=world.getGameTime()*.21+partial*.21;
            for(int sign:new int[]{-1,1}){
                int n=Artemis98Quality.get()>=3?46:Artemis98Quality.get()>=2?32:22;Vec3[] pt=new Vec3[n+1];double[] widths=new double[n+1];
                for(int j=0;j<pt.length;j++){
                    double u=j/(double)n,angle=u*Math.PI;
                    pt[j]=grip.add(lateral.scale(.035+.14*Math.sin(angle))).add(up.scale(sign*(.025+.50*u*q))).add(forward.scale(.10*Math.sin(angle+phase)));
                    widths[j]=.009+.031*q*envelope(u);
                }
                g.sweep(pt,basis(forward),widths,0x75e6ec,(float)(.78*q));
                for(int j=1;j<pt.length;j++){
                    g.beam(pt[j-1],pt[j],.006+.008*q,0xedffff,(float)(.92*q),6);
                    if(Artemis98Quality.get()>=2){
                        double u=j/(double)n;
                        Vec3 off=forward.scale(.014+.026*Math.sin(u*Math.PI*3+phase));
                        g.beam(pt[j-1].add(off),pt[j].add(off),.004+.004*q,0x91f7ff,(float)(.65*q),4);
                        if(j%9==0&&q>.65)g.crystal(pt[j],up,.012,.064,phase,j,0x68dce8,0xedffff,(float)(.58*q));
                    }
                }
            }
            // Two tightly wound cyan threads along the emerging held arrow, no circle or muzzle sprite.
            for(int sideSign:new int[]{-1,1}){
                Vec3 last=grip.add(lateral.scale(.15)).add(up.scale(sideSign*.025));
                int strands=Artemis98Quality.get()>=3?32:14;
                for(int j=1;j<=strands;j++){
                    double u=j/(double)strands,a=u*Math.PI*2+phase;
                    Vec3 next=grip.add(lateral.scale(.15-.20*u)).add(forward.scale(.66*u)).add(up.scale(sideSign*.050*Math.sin(a)*q));
                    g.beam(last,next,.009+.016*q*envelope(u),sideSign>0?0x9ffbff:0xe7faff,(float)(q*.85),5);last=next;
                }
            }
            return;
        }
        // Two sculpted crescents unfurl above/below the nocked arrow. No full circle.
        for(int sign:new int[]{-1,1}){
            int n=Artemis98Quality.get()>=3?44:Artemis98Quality.get()>=2?28:18;Vec3[] path=new Vec3[n+1];double[] w=new double[n+1];
            for(int i=0;i<=n;i++){double s=i/(double)n,a=.2+s*1.8*q;path[i]=c.add(up.scale(sign*(.09+.62*Math.sin(a))).add(side.scale(.22*Math.cos(a))).add(forward.scale(.15*Math.sin(s*Math.PI))));w[i]=.014+.065*envelope(s)*q;}
            g.sweep(path,basis(forward),w,LILAC,(float)(.70*q));
            for(int i=1;i<=n;i++)g.beam(path[i-1],path[i],.012+.009*q,MOON,(float)(.9*q),4);
            if(t>.75)g.crystal(path[n],up,.045,.19,partial*.35,sign,PLUM,MOON,(float)q);
        }
        if(t>.85)g.crystal(c.add(forward.scale(.25)),forward,.075,.26,world.getGameTime()*.10,9,TEAL,MOON,1);
    }
    private static void drawEffect(PoseStack.Pose pose,VertexConsumer v,Effect e,Vec3 cam,double now,float partial){
        var p=e.p;double age=Math.max(0,now-e.born);Mesh g=new Mesh(pose,v,1);
        if(p.mode()==0){
            // Genuine release snap then track the actual projectile, not an invented trajectory.
            boolean first=mLocal(p.caster());
            if(age<9&&!first){frames[0]++;Vec3 forward=unit(p.direction()),side=unit(forward.cross(Y)),up=unit(side.cross(forward));Vec3 c=p.center().subtract(cam).add(forward.scale(1.25));
                double q=ease(age/9),r=.12+.37*q;float a=(float)(1-q);
                for(int sign:new int[]{-1,1}){
                    int n=Artemis98Quality.get()>=3?40:20;Vec3[] pts=new Vec3[n+1];double[] w=new double[n+1];
                    for(int j=0;j<=n;j++){double s=j/(double)n;pts[j]=c.add(forward.scale(q*.62+.11*Math.sin(Math.PI*s))).add(side.scale(sign*(.12+r*(.40+.60*Math.sin(Math.PI*s))))).add(up.scale(r*(s-.5)));w[j]=.012+.037*envelope(s);}
                    g.sweep(pts,basis(forward),w,p.marks()==3?LILAC:TEAL,a);
                    for(int j=1;j<=n;j++)g.beam(pts[j-1],pts[j],.012,MOON,a,6);
                }
            }
            if(e.trail.size()>=2){
                frames[4]++;
                List<Vec3> pts=new ArrayList<>(e.trail);
                if(world.getEntity(p.entity()) instanceof AbstractArrow arrow&&arrow.getDeltaMovement().lengthSqr()>.08)pts.add(arrow.getPosition(partial));
                Vec3 direction=unit(pts.getLast().subtract(pts.getFirst()));var b=basis(direction);
                for(int j=1;j<pts.size();j++){
                    double t=j/(double)pts.size();Vec3 a=pts.get(j-1).subtract(cam),z=pts.get(j).subtract(cam);if(first&&(a.lengthSqr()<10||z.lengthSqr()<10))continue;
                    float alpha=(float)(t*.93);g.beam(a,z,.018+.055*t,MOON,alpha,6);
                    for(int side:new int[]{-1,1}){
                        Vec3 off=b.u().scale(side*(.065+.12*(1-t))).add(b.v().scale(.075*Math.sin(j*.7+age*.2)));
                        g.beam(a.add(off),z.add(off.scale(.50)),.018+.035*t,p.marks()==3?LILAC:0x8e71dc,alpha*.91f,6);
                        if(Artemis98Quality.get()>=2){
                            Vec3 last=a.add(off);
                            int steps=Artemis98Quality.get()>=3?7:4;
                            for(int k=1;k<=steps;k++){
                                double u=k/(double)steps,turn=(j+u)*1.8+age*.32+side*Math.PI;
                                Vec3 qv=a.lerp(z,u).add(b.u().scale(.08*Math.cos(turn))).add(b.v().scale(.08*Math.sin(turn)));
                                g.beam(last,qv,.007+.011*t,0xc2a1ff,alpha*.76f,5);last=qv;
                            }
                        }
                    }
                }
                Vec3 head=pts.getLast().subtract(cam);if(!first||head.lengthSqr()>10){g.crystal(head,direction,.092,.52,age*.10,p.entity(),PLUM,MOON,.93f);if(head.lengthSqr()>36){for(int sideSign:new int[]{-1,1}){Vec3 v0=head.subtract(direction.scale(.48)).add(b.u().scale(sideSign*.14));Vec3 v1=head.add(direction.scale(.10));g.beam(v0,v1,.027,0xc49bff,.84f,5);}}}
            }
            return;
        }
        Vec3 center=p.center();double width=.70;
        if(world.getEntity(p.entity()) instanceof LivingEntity t&&t.isAlive()){center=t.getPosition(partial).add(0,p.mode()==1?t.getBbHeight()+.26:t.getBbHeight()*.64,0);width=p.mode()==1?.28:Math.clamp(t.getBbWidth()*.72,.42,1.5);}
        Vec3 c=center.subtract(cam);Vec3 forward=unit(p.direction()),side=unit(forward.cross(Y)),up=unit(side.cross(forward));
        if(p.mode()==1){
            frames[1]++;float a=(float)(.78*ease(age/4)*ease((p.duration()-age)/14));double r=width+.12*p.marks();
            // A suspended heraldic crescent around the marked prey, with one jewel per stack.
            crescent(g,c,side,up,forward,r,-1.28,1.28,.055,LILAC,a,age*.06);
            for(int k=0;k<p.marks();k++){
                double x=(k-(p.marks()-1)/2.)*.31;
                Vec3 at=c.add(up.scale(r+.23+.05*Math.sin(age*.24+k))).add(side.scale(x));g.crystal(at,up,.065,.22,age*.04,k,PLUM,MOON,a);
            }
            return;
        }
        if(p.mode()==2){
            frames[2]++;double f=sat(age/p.duration()),open=ease(age/7),implode=ease((f-.48)/.52);
            float a=(float)(Math.min(1,age/2+0.2)*(1-implode));double r=width*(.6+2.4*open)*(1-.48*implode);
            // Perfect shot: a restrained silver slash and swept feather forms, not an ultimate.
            crescent(g,c,side,up,forward,r*.52,-1.35,1.35,.055,PALE,a,age*.12);
            for(int i=0;i<5;i++){double ang=i*TAU/5+age*.04;
                Vec3 radial=side.scale(Math.cos(ang)).add(up.scale(Math.sin(ang)));
                Vec3 tip=c.add(radial.scale(r*.45)).add(forward.scale(.2+f*.5));
                Vec3 tail=c.add(radial.scale(r*.13)).add(forward.scale(-.14));
                g.beam(tail,tip,.018,MOON,a,4);
                g.crystal(tip,unit(tip.subtract(tail)),.035,.15,age*.10,i,LILAC,MOON,a);
            }
        }
    }
    private static void crescent(Mesh g,Vec3 c,Vec3 u,Vec3 up,Vec3 normal,double r,double start,double end,double thickness,int color,float alpha,double phase){
        int n=Artemis98Quality.get()>=3?64:Artemis98Quality.get()>=2?44:32;Vec3[] pts=new Vec3[n+1];double[] w=new double[n+1];
        for(int i=0;i<=n;i++){double s=i/(double)n,ang=start+(end-start)*s;pts[i]=c.add(u.scale(r*Math.cos(ang)-r*.36)).add(up.scale(r*Math.sin(ang))).add(normal.scale(.08*r*Math.sin(s*Math.PI+phase)));w[i]=.01+thickness*envelope(s);}
        g.sweep(pts,basis(normal),w,color,alpha);
        for(int i=1;i<=n;i++)g.beam(pts[i-1],pts[i],.012,MOON,alpha,6);
    }
    public static boolean trackedArrow(int id){return effects.stream().anyMatch(e->e.p.mode()==0&&e.p.entity()==id);}
    public static boolean localArrow(int id){var mc=Minecraft.getInstance();return mc.player!=null&&effects.stream().anyMatch(e->e.p.mode()==0&&e.p.entity()==id&&e.p.caster()==mc.player.getId());}
    private static boolean mLocal(int caster){var mc=Minecraft.getInstance();return mc.player!=null&&mc.player.getId()==caster&&mc.options.getCameraType().isFirstPerson();}
    public static boolean transforms(ItemStack stack){return stack!=null&&stack.is(Moonhunter96.BOW);}
    private static double recoil(int id,float partial){Long tick=releases.get(id);return tick==null||world==null?0:1-ease((world.getGameTime()+partial-tick)/7);}
    public static void firstPerson(PoseStack pose,ItemStack stack,InteractionHand hand,float partial){
        var p=Minecraft.getInstance().player;if(p==null||!transforms(stack))return;
        double q=ease(Artemis98Client.progress(p,stack,partial));
        double kick=Math.max(recoil(p.getId(),partial),Artemis98CrescentHuntVisual.releaseProgress(p.getId(),partial));float sign=hand.asArm(p.getMainArm())==HumanoidArm.RIGHT?1:-1;
        pose.translate(sign*.042*q,.055*q+.025*kick,.095*q+.11*kick);
        pose.rotateDegrees(Axis.ZP,(float)(-sign*5*q+sign*3*kick));pose.rotateDegrees(Axis.XP,(float)(-3*q+9*kick));int invocation=Artemis98MoonfallVisual.invocationTicks(p.getId());if(invocation>=0)pose.rotateDegrees(Axis.XP,-27f*(float)q);
    }
    public static void thirdPerson(HumanoidModel<?> model,HumanoidRenderState state,int id){
        if(state.isFallFlying||state.isVisuallySwimming)return;
        HumanoidArm arm=state.useItemHand==null?state.mainArm:state.useItemHand.asArm(state.mainArm);
        ItemStack stack=arm==HumanoidArm.RIGHT?state.rightHandItemStack:state.leftHandItemStack;
        if(!transforms(stack)){arm=state.mainArm;stack=arm==HumanoidArm.RIGHT?state.rightHandItemStack:state.leftHandItemStack;if(!transforms(stack))return;}
        double n=state.isUsingItem?ease(state.ticksUsingItem(arm)*Artemis98Client.drawFactor(id)/20.):0;int r=Artemis98MoonfallVisual.invocationTicks(id);double q=Math.max(n,Math.max(Artemis98CrescentHuntVisual.chargeProgress(id,0),r<0?0:Math.clamp(r/16.,0,1))),kick=Math.max(recoil(id,0),Artemis98CrescentHuntVisual.releaseProgress(id,0));if(q<=0&&kick<=0)return;
        float sign=arm==HumanoidArm.RIGHT?1:-1;
        model.body.yRot+=(float)(sign*.10*q);model.body.xRot+=(float)(.06*q);
        var hand=model.getArm(arm);var support=model.getArm(arm.getOpposite());
        hand.zRot+=(float)(sign*.07*q-sign*.09*kick);hand.xRot-=(float)(.045*q+.17*kick);
        support.zRot-=(float)(sign*.10*q);support.yRot+=(float)(sign*.085*q);if(r>=0){hand.xRot-=(float)(.64*q);support.xRot-=(float)(.52*q);}
    }
}