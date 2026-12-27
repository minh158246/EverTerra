package com.everterra.next.client;

import com.everterra.next.mining.OlympianCastPosePayload;
import com.everterra.next.mining.OlympianWeapons;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4fc;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import static com.everterra.next.client.AionGeometry.*;

/** Aion, an articulated native 3-D time scythe. The six blade sections
 * continuously move in grip coordinates, independent of whole-item animation.
 * No boss mesh, copied model or animated texture impersonating geometry. */
public final class AionWeaponModel {
    public record State(ItemDisplayContext context,int entity,int skill,double tick,double age,double duration,double release,double equip){}
    public static final RenderStateDataKey<State> STATE=RenderStateDataKey.create(()->"everterra:aion_articulated_model");
    private record Cast(OlympianCastPosePayload p,long start){}
    private record Equipment(double start,double last){}
    private static final Map<Integer,Cast> CASTS=new HashMap<>();
    private static final Map<Integer,Equipment> EQUIP=new HashMap<>();
    private static ClientLevel level;
    private static final Vec3 CORE=p(0,1.02,0);
    private static final AtomicLong FRAMES=new AtomicLong();
    private AionWeaponModel(){}
    public static long geometryFrames(){return FRAMES.get();}
    public static void cancel(int entityId){CASTS.remove(entityId);}
    private static void touch(){
        ClientLevel l=Minecraft.getInstance().level;
        if(level!=l){level=l;CASTS.clear();EQUIP.clear();}
    }
    public static void cast(OlympianCastPosePayload msg,long tick){
        touch();if(level==null||msg.kind()!=0||msg.mode()<0||msg.mode()>9)return;
        CASTS.put(msg.entity(),new Cast(msg,tick));
    }
    public static State state(ItemStack stack,ItemDisplayContext context,ItemOwner owner){
        if(OlympianWeapons.kind(stack)!=0)return null;
        boolean first=context==ItemDisplayContext.FIRST_PERSON_LEFT_HAND||context==ItemDisplayContext.FIRST_PERSON_RIGHT_HAND;
        boolean held=first||context==ItemDisplayContext.THIRD_PERSON_LEFT_HAND||context==ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
        if(!held)return null; // baked, matching 3-D asset for GUI/drop/frame.
        touch();var mc=Minecraft.getInstance();if(level==null)return null;
        int id=owner instanceof Entity e?e.getId():first&&mc.player!=null?mc.player.getId():-1;
        double tick=level.getGameTime()+mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Cast c=CASTS.get(id);double age=0,duration=1,release=1;int skill=-1;
        if(c!=null){age=tick-c.start();if(age>=0&&age<c.p().duration()){skill=c.p().mode();duration=c.p().duration();release=c.p().release();}
            else if(age>=c.p().duration())CASTS.remove(id);}
        Equipment old=EQUIP.get(id);
        if(old==null||tick-old.last()>5||tick<old.start())old=new Equipment(tick,tick);
        else old=new Equipment(old.start(),tick);
        EQUIP.put(id,old);
        if((long)tick%80==0){CASTS.values().removeIf(x->tick-x.start()>x.p().duration()+20);EQUIP.values().removeIf(x->tick-x.last()>250);}
        return new State(context,id,skill,tick,age,duration,release,Math.clamp((tick-old.start())/13,0,1));
    }
    /** Return true only for held scythes; caller cancels original baked draw. */
    public static boolean submit(PoseStack pose,SubmitNodeCollector nodes,State state){
        if(state==null)return false;
        boolean first=state.context()==ItemDisplayContext.FIRST_PERSON_LEFT_HAND||state.context()==ItemDisplayContext.FIRST_PERSON_RIGHT_HAND;
        boolean left=state.context()==ItemDisplayContext.FIRST_PERSON_LEFT_HAND||state.context()==ItemDisplayContext.THIRD_PERSON_LEFT_HAND;
        float side=left?-1:1;
        pose.pushPose();
        if(first){
            pose.translate(-.055*side,.11,.075);
            pose.rotateDegrees(Axis.YP,-20*side);pose.rotateDegrees(Axis.ZP,-10*side);pose.rotateDegrees(Axis.XP,3);
            pose.scale(.60f,.60f,.60f);
        }else{
            pose.translate(-.012*side,.08,.062);
            pose.rotateDegrees(Axis.YP,130*side);pose.rotateDegrees(Axis.ZP,-12*side);
            pose.scale(.84f,.84f,.84f);
        }
        if(left)pose.scale(-1,1,1);
        nodes.submitCustomGeometry(pose,RenderTypes.entityCutout(AionMaterialPass.ATLAS),(p,v)->AionMaterialPass.with(p,false,()->draw(p.pose(),v,state)));
        nodes.submitCustomGeometry(pose,RenderTypes.entityTranslucentEmissive(AionMaterialPass.ATLAS),(p,v)->AionMaterialPass.with(p,true,()->draw(p.pose(),v,state)));
        pose.popPose();
        return true;
    }
    private static int color(int skill){return switch(skill){
        case 0->ASH;case 2,7,8->VIOLET;case 4->WHITE;case 5->mix(CYAN,VIOLET,.32);case 9->PALE;default->CYAN;
    };}
    /** 0 reaper, 1 clock, 2 paradox, 3 eternity. */
    private static int form(int skill){return switch(skill){
        case 1,3,5,6->1;case 2,7,8->2;case 4,9->3;default->0;
    };}
    private static double active(State f){
        if(f.skill()<0)return 0;
        double up=smooth(f.age()/Math.max(4,Math.min(14,f.release()*.83))),down=smooth((f.duration()-f.age())/Math.min(18,f.duration()*.2));
        return up*down;
    }
    private static void draw(Matrix4fc m,VertexConsumer v,State f){
        FRAMES.incrementAndGet();
        double t=f.tick(),a=active(f),effectPhase=f.skill()<0?0:f.age()/f.duration();
        double bell=Math.exp(-Math.pow((f.age()-f.release())/5.5,2))*a;
        int type=form(f.skill()),color=color(f.skill());
        double clockRate=f.skill()==3?.63:(f.skill()==5?-.25:.10);
        double spin=t*.045+f.age()*clockRate*a;
        if(f.skill()==1||f.skill()==9)spin=t*.045+(Math.min(f.age(),f.release())*.16)*a*(1-smooth((effectPhase-.83)/.17));
        // Narrow dark grip; taper, not repetitive identical bands.
        bar(m,v,p(0,-1.12,0),p(0,.82,0),.105,INDIGO,1);
        bar(m,v,p(0,-.98,0),p(0,-.24,0),.135,DARK,1);
        for(int side=-1;side<=1;side+=2){
            bar(m,v,p(side*.055,-.97,0),p(side*.055,.80,0),.027,SILVER,1);
            bar(m,v,p(side*.067,-.23,.018),p(side*.034,.78,.035),.026,GOLD,1);
            for(int j=0;j<13;j++){
                double y=-.89+j*.15,surge=.48+.52*Math.sin(t*.18-j*.83);
                Vec3 q=p(side*.068,y,.043),w=q.add(0,.083+.03*surge,0);
                bar(m,v,q,w,.013+(.016*a*surge),mix(MID,color,.4+.6*surge),.92f);
            }
        }
        for(double y:new double[]{-1.10,-.28,.70,.83})arc(m,v,p(0,y,0),X,Z,.073,.044,.075,0,TAU,10,y==-.28?GOLD:IVORY,1);
        // Small independent astronomical pommel.
        Vec3 end=p(0,-1.25,0);
        crystal(m,v,end,.11,.18,Y,color,1);
        arc(m,v,end,X,Z,.153,.030,.04,-spin*1.3,TAU,18,SILVER,1);
        arc(m,v,end,rot(X,.71,spin,0),rot(Y,.71,spin,0),.15,.017,.023,spin*.8,TAU,18,color,.9f);
        // Central core always identifiable; structural arms attach it to the grip.
        bar(m,v,p(0,.70,0),CORE,.17,GOLD,1);
        crystal(m,v,CORE,.17+.055*a,.25+.065*a,Y,INDIGO,1);
        crystal(m,v,CORE,.10+.035*bell,.18+.04*bell,rot(Y,.31,spin,.1),color,1);
        for(int i=0;i<3;i++){
            double angle=spin*(i==0?1:i==1?-1.6:2.2)+i*1.56;
            Vec3 u=rot(X,.23+i*.45,angle,.16+i*.33),w=rot(Y,.23+i*.45,angle,.16+i*.33);
            double radius=.22+i*.045+a*(type==1?.07:.025);
            for(int j=0;j<3;j++)arc(m,v,CORE,u,w,radius,.036-i*.006,.032-i*.003,angle+j*TAU/3,TAU/3-.13,12,i==0?IVORY:i==1?GOLD:color,1);
            for(int j=0;j<4;j++){
                double t0=angle+j*TAU/4;Vec3 pos=point(CORE,u,w,t0,radius);
                bar(m,v,pos,point(CORE,u,w,t0,radius-.058),.022,i==2?WHITE:SILVER,.96f);
                if(i==2&&j%2==0)crystal(m,v,pos,.025,.057,u.cross(w),color,.92f);
            }
        }
        double equip=smooth(f.equip());float alpha=1;
        // Six thick celestial blade plates, each with its own pivot and a
        // narrow effect seam. Clock transformation turns them into a circular
        // mechanism rather than just rotating the full held weapon.
        for(int i=0;i<6;i++){
            double lo=-.19+i*.287+.018,hi=-.19+(i+1)*.287-.018;
            double u0=i/6.,u1=(i+1)/6.;
            double r0=1.12-.10*u0*u0,r1=1.12-.10*u1*u1;
            double width0=.33*Math.pow(1-u0,.64)+.035,width1=.33*Math.pow(1-u1,.64)+.008;
            Vec3 center=p(.08,.42,0);
            Vec3 a0=bladePt(center,lo,r0),b0=bladePt(center,hi,r1),c0=bladePt(center,hi,r1-width1),d0=bladePt(center,lo,r0-width0);
            Vec3 pivot=a0.add(b0).add(c0).add(d0).scale(.25);
            double drift=.020*Math.sin(t*.086+i*1.29),osc=.025*Math.sin(t*.051+i*.79);
            Vec3 normal=CORE.subtract(pivot).normalize().scale(-drift);
            Vec3 target=pivot.add(normal).add(0,osc,.012*Math.cos(t*.11+i));
            target=CORE.lerp(target,equip).add(0,.16*(1-equip)*Math.sin(i),.12*(1-equip)*Math.cos(i));
            double rx=.03*Math.sin(t*.09+i),ry=.03*Math.cos(spin+i),rz=.05*Math.sin(t*.10+i);
            if(type==1){
                double q=i*TAU/6+spin*1.1,rr=.53+.12*a+.06*Math.sin(t*.15+i);
                Vec3 next=point(CORE,X,Y,q,rr).add(0,0,.10*Math.sin(q*2));
                target=target.lerp(next,a);rz+=(q+Math.PI*.20-lo)*a;ry+=.25*Math.sin(q)*a;
            }else if(type==2){
                target=target.add(.071*a*Math.sin(i),.11*a*Math.cos(i),(.18+.04*i)*a*Math.sin(i*2.1+spin));
                rx+=.28*a*Math.sin(i+spin);ry+=.38*a*Math.cos(i+spin);rz+=.12*a*Math.sin(spin+i);
            }else if(type==3){
                Vec3 radial=pivot.subtract(CORE);target=target.add(radial.scale(.24*a+.10*bell)).add(0,.075*a*Math.sin(i*1.6),.06*a*Math.sin(spin+i));
                rz-=.14*a*Math.sin(i*.58);ry+=.13*a*Math.sin(i+spin);
            }else if(f.skill()==0){target=target.add(0,.08*a*(1-u0),.045*a*Math.sin(i));rz+=.13*a*Math.cos(i*.39);}
            double scale=1+(type==3?.13*a:0);
            Vec3[] corners=new Vec3[4];Vec3[] src={a0,b0,c0,d0};
            for(int k=0;k<4;k++)corners[k]=target.add(rot(src[k].subtract(pivot).scale(scale),rx,ry,rz));
            thickBlade(m,v,corners,rot(Z,rx,ry,rz),.075+.027*a,color,alpha);
            if(equip>.9&&i>0){
                Vec3 seed=target.add(rot(src[0].subtract(pivot),rx,ry,rz));crystal(m,v,seed,.026+.015*a,.043+.015*a,rot(Z,rx,ry,rz),color,.91f);
            }
            // Paradox duplicate blade exists as two diverging translucent
            // curved spectral layers, not stacked static textures.
            if(type==2&&a>.02){
                for(int side:new int[]{-1,1}){
                    Vec3[] ghost=new Vec3[4];
                    for(int k=0;k<4;k++)ghost[k]=CORE.add(rot(corners[k].subtract(CORE),.13*side*a,.24*side*a,.14*side*a)).add(0,0,.18*side*a);
                    thickBlade(m,v,ghost,rot(Z,.13*side*a,.24*side*a,0),.021,side==1?CYAN:VIOLET,(float)(a*.36));
                }
            }
            if(type==3&&a>.04){
                Vec3[] ghost=new Vec3[4];
                for(int k=0;k<4;k++)ghost[k]=CORE.add(corners[k].subtract(CORE).scale(1.22)).add(0,0,.14*Math.sin(i+spin));
                thickBlade(m,v,ghost,rot(Z,rx,ry,rz),.032,WHITE,(float)(a*.44));
            }
        }
        // Lower profile open rings activate only when the physical form calls
        // for them, and remain small enough to avoid first-person clipping.
        if(type==1&&a>.02){
            double r=.54+.12*a;
            for(int k=0;k<3;k++){
                Vec3 u=rot(X,.35+k*.42,spin*.35+k,0),w=rot(Y,.35+k*.42,spin*.35+k,0);
                arc(m,v,CORE,u,w,r+k*.07,.020+.014*a,.024,spin+k*2.1,5.1,36,k==0?WHITE:color,(float)(a*.76));
            }
        }
        if(type==3&&a>.05)for(int k=0;k<3;k++){
            double q=spin*.9+k*TAU/3;
            Vec3 at=CORE.add(.33*Math.cos(q),.18*Math.sin(q*2),.33*Math.sin(q));
            crystal(m,v,at,.05,.18+.10*bell,Y,k==0?WHITE:color,(float)(a*.88));
        }
    }
    private static Vec3 bladePt(Vec3 c,double angle,double r){return c.add(-Math.sin(angle)*r,Math.cos(angle)*r,0);}
    /** Bevelled solid wedge, two outer metal faces and inset energy vein. */
    private static void thickBlade(Matrix4fc m,VertexConsumer v,Vec3[] q,Vec3 n,double depth,int color,float op){
        Vec3 normal=n.normalize().scale(depth*.5),mid=q[0].add(q[1]).add(q[2]).add(q[3]).scale(.25);
        Vec3[] f=new Vec3[4],b=new Vec3[4],in=new Vec3[4];
        for(int i=0;i<4;i++){f[i]=q[i].lerp(mid,.16).add(normal);b[i]=q[i].lerp(mid,.16).subtract(normal);in[i]=q[i].lerp(mid,.36).add(normal.scale(1.13));}
        quad(m,v,f[0],f[1],f[2],f[3],IVORY,op);
        quad(m,v,b[3],b[2],b[1],b[0],SILVER,op);
        for(int i=0;i<4;i++){
            int j=(i+1)&3;quad(m,v,q[i],q[j],f[j],f[i],i==0?WHITE:SILVER,op);
            quad(m,v,q[j],q[i],b[i],b[j],i==0?SILVER:shade(INDIGO,1.8),op);
        }
        quad(m,v,in[0],in[1],in[2],in[3],DARK,op);
        Vec3 p0=in[0].lerp(in[3],.48),p1=in[1].lerp(in[2],.48);
        bar(m,v,p0,p1,.016,color,op);
        bar(m,v,f[0].lerp(f[3],.19),f[1].lerp(f[2],.19),.013,GOLD,op*.92f);
    }
}
