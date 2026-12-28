package com.everterra.next.client;

/** Pure-timing audit: no Minecraft window, no custom hand or camera synthesis. */
public final class MoonInvocationPoseAudit {
    private static Artemis102MoonInvocationPose.Frame at(float t){return Artemis102MoonInvocationPose.sample(t,25,4,true,true);}
    private static void check(boolean condition,String desc){if(!condition)throw new AssertionError(desc);}
    public static void main(String[] args){
        check(at(-1)==null&&at(34)==null,"bounded pose lifetime");
        check(at(0).lift()==0&&at(0).draw()==0,"neutral start");
        check(at(4).lift()>=.5&&at(4).draw()==0,"lift before nock");
        check(at(8).lift()==1&&at(8).draw()>0&&at(8).draw()<.2,"lift before draw tension");
        check(at(18).draw()==1&&at(23.99f).draw()==1&&at(23.99f).recoil()==0,"full hold to exact release");
        check(at(24).draw()==1&&at(24).recoil()>.7&&at(24).follow()==0,"release attack");
        check(at(26).draw()==0&&at(26).lift()==1,"snap before lowering");
        check(at(30).lift()>.55&&at(30).lift()<.65&&at(30).recover()>.35&&at(30).follow()>.40,"smooth return");
        check(at(33.99f).lift()<.001&&at(33.99f).recoil()==0,"neutral end");
        var left=Artemis102MoonInvocationPose.sample(20,80,-80,false,false);
        check(!left.right()&&!left.full()&&left.elevationDegrees()==42&&left.yawDegrees()==-18,"clamped mirrored frame");
        float prior=0;
        for(int i=0;i<3400;i++){
            float t=i/100f;var f=at(t);
            for(float n:new float[]{f.lift(),f.draw(),f.recoil(),f.recover(),f.follow()})
                check(Float.isFinite(n)&&n>=0&&n<=1,"finite bounded pose");
            check(Math.abs(prior-f.lift())<.01,"continuous lift");
            prior=f.lift();
        }
        System.out.println("Moonfall R invocation: lift/draw/hold/release/recover + left-handed aim PASS (3400 samples)");
    }
}
