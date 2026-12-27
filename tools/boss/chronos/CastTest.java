package com.everterra.next.client;

import static com.everterra.next.boss.TemporalCollapse.*;
import com.everterra.next.boss.BossSkill;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

public final class CastTest {
    static void check(boolean b){if(!b)throw new AssertionError();}
    static ChronosBossModel.Rig rig(double t){
        Vec3 o=Vec3.ZERO,goal=new Vec3(0,0,10),dir=new Vec3(0,0,1);
        var f=new OlympusBossRenderer.Frame(false,2,INDEX,t,END,IMPACT,END_FIELD-IMPACT,t,0,0,0,0,0,0,0,0,0,0,80,true,o,o,goal,dir,o,0,false,false,o,o);
        return ChronosBossModel.rig(f,OlympusBossModels.sampleArms(f),OlympusBossModels.sampleBody(f));
    }
    public static void main(String[] args){
        check(BossSkill.CRONUS.length==10&&BossSkill.CHAOS.length==9);
        var plan=BossSkill.CRONUS[INDEX];check(plan.phase()==2&&plan.duration()==END&&plan.cooldown()==600);
        check(inside(80,14,0,0)&&inside(80,-14,3.4,0)&&!inside(80,14.01,0,0));
        check(!inside(80,10,0,10)&&!inside(80,1,-3.41,0));
        check(inside(96,0,0,6)&&!inside(96,-6.001,0,0)&&!inside(156,0,0,0));
        check(shake(79,0)==0&&shake(80,2)>1&&shake(96,3)>.8&&shake(80,29)==0);
        for(int k=0;k<3;k++)for(int t=56;t<80;t++)check(dial(t+1,k)<dial(t,k));
        for(int i=0;i<360;i++){
            double theta=Math.toRadians(i);
            for(double r:new double[]{0,5.99,6.01,13.99,14.01,17}){
                int total=0;
                for(int t=0;t<END;t++)if(inside(t,r*Math.cos(theta),0,r*Math.sin(theta)))total+=damage(t);
                check(total==(r<6?26:r<14?18:0));
            }
        }
        for(double delay:new double[]{0,8,30}){
            double r=0;for(int t=0;t<80;t++)if(t>=delay)r+=.28*(1-.15*slowLevel(t));
            System.out.printf("Sprint after %.2f s -> %.2f blocks, damage %d%n",delay/20,r,r>14?0:18);
            check((r>14)==(delay<30));
        }
        for(String n:new String[]{"com.everterra.next.boss.OlympusBossEntity","com.everterra.next.boss.OlympusBosses","com.everterra.next.client.CollapseVisual","com.everterra.next.mixin.EarthquakeCameraMixin"}){
            try{Class.forName(n,false,CastTest.class.getClassLoader()).getDeclaredMethods();}catch(Exception e){throw new AssertionError(e);}
        }
        System.out.println("Loaded entity, registry, emitter and camera class signatures.");
        int max=0;int[] q={0};
        for(int i=0;i<=END*2;i++){
            q[0]=0;
            CollapseGeometry.draw((a,b,c,d,col,alpha)->{
                check(Double.isFinite(a.x()+b.y()+c.z()+d.x()+d.y()+c.x()+b.z()+a.z()));
                check(alpha>0&&alpha<=1);q[0]++;
            },i*.5,true);max=Math.max(max,q[0]);
            if(i<END_FIELD*2)check(q[0]>0);else check(q[0]==0);
        }
        System.out.println("Peak effect quads: "+max);
        System.out.println("Passed 2160 radial cases, 337 geometry samples, cooldown, height, shake and dodges.");
        for(int i=0;i<=END;i++){Matrix4f[] m=rig(i).world();check(m.length==64);for(var mat:m)check(mat.isFinite());}
        for(int hand:new int[]{22,34}){
            float rest=rig(7).world()[hand].m31(),lift=rig(74).world()[hand].m31(),slam=rig(80).world()[hand].m31();
            System.out.printf("handY low=%.2f high=%.2f impact=%.2f%n",rest,lift,slam);
            check(lift>rest+2&&lift>slam+1);
        }
        System.out.println("Passed actual Chronos 64-joint native rig, 169 time samples.");
    }
}
