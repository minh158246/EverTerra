package com.everterra.next.client;

import com.everterra.next.mining.OlympianArmor96;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import java.util.*;
import static com.everterra.next.client.ApeironGeometry.*;

/** Native skywalk movement, synced by server; purely cosmetic ground-like gait and
 * live, foot-attached wind accents; no persistent traces. No collision platforms, client movement or damage changes. */
public final class OlympianSkywalkClient {
    private static final Identifier MATERIAL=Identifier.fromNamespaceAndPath("everterra_next","textures/effect/moonhunter98_material.png");
    private static final Map<Integer,Gait> GAITS=new HashMap<>();
    private static net.minecraft.client.multiplayer.ClientLevel world;
    private static long frames,poseFrames;
    private static final class Gait{
        Vec3 last;double phase,previous,amp;long tick;int step;Vec3 heading=new Vec3(0,0,1);
        Gait(Vec3 p,long n){last=p;tick=n;}
    }
    private record Step(Vec3 at,Vec3 heading,int foot,double pulse){}
    private OlympianSkywalkClient(){}
    public static long frames(){return frames;}
    public static long poseFrames(){return poseFrames;}
    private static boolean sky(Player p){
        var mc=Minecraft.getInstance();
        return p.getItemBySlot(EquipmentSlot.FEET).is(OlympianArmor96.TALARIA)&&!p.onGround()&&!p.isFallFlying()&&!p.isSwimming()
            &&(p==mc.player?p.getAbilities().flying:OlympianArmor98Status.skywalking(p.getId()));
    }
    public static void register(){
        ClientTickEvents.END_CLIENT_TICK.register(mc->{
            if(world!=mc.level){world=mc.level;GAITS.clear();}
            if(world==null)return;
            long n=world.getGameTime();
            for(var p:world.players()){
                int id=p.getId();if(!sky(p)){GAITS.remove(id);continue;}
                Gait g=GAITS.computeIfAbsent(id,k->new Gait(p.position(),n));Vec3 d=p.position().subtract(g.last);g.last=p.position();g.previous=g.phase;g.tick=n;
                double speed=Math.sqrt(d.x*d.x+d.z*d.z);
                if(speed>1.2) speed=0;
                if(speed>.012)g.heading=unit(new Vec3(d.x,0,d.z));
                g.amp=g.amp*.70+Math.clamp(speed/.23,0,1)*.30;
                if(speed>.012)g.phase+=Math.clamp(speed*5.6,.08,1.12);
                g.step=(int)Math.floor(g.phase/Math.PI);
            }
            GAITS.entrySet().removeIf(e->n-e.getValue().tick>4);
        });
        LevelRenderEvents.COLLECT_SUBMITS.register(ctx->{
            var mc=Minecraft.getInstance();if(world==null||mc.level!=world)return;
            var state=ctx.levelState().cameraRenderState;Vec3 cam=state.pos;double now=world.getGameTime()+state.cameraEntityPartialTicks;
            // Every accent is rebuilt at current foot location on this frame. No path,
            // world-space history, impact rings, temporary blocks or retained water marks.
            List<Step> visible=new ArrayList<>();
            for(var p:world.players()){
                Gait gait=GAITS.get(p.getId());if(gait==null||!sky(p)||p.distanceToSqr(cam)>48*48||visible.size()>=24)continue;
                Vec3 heading=gait.heading,side=unit(heading.cross(Y)),base=p.getPosition(state.cameraEntityPartialTicks);
                for(int foot:new int[]{-1,1}){
                    double phase=gait.previous+(gait.phase-gait.previous)*state.cameraEntityPartialTicks+(foot<0?Math.PI:0),stride=Math.cos(phase)*.19*gait.amp,raise=Math.max(0,Math.sin(phase))*.10*gait.amp;
                    Vec3 at=base.add(side.scale(foot*.16)).add(heading.scale(stride)).add(0,.04+raise,0);
                    visible.add(new Step(at,heading,foot,.48+.45*Math.cos(phase)*gait.amp));
                }
            }
            if(visible.isEmpty())return;
            ctx.submitNodeCollector().submitCustomGeometry(ctx.poseStack(),RenderTypes.entityTranslucentEmissive(MATERIAL),(pose,v)->{
                var g=new Mesh(pose,v,1);
                for(var step:visible){frames++;double q=Math.clamp(step.pulse,0,1),r=.11+.055*q,alpha=.40+.32*q;Vec3 c=step.at.subtract(cam),front=step.heading,side=unit(front.cross(Y));
                    // Two open, curved heel sigils and a central elongated footprint, not flat opaque platform.
                    int n=Artemis98Quality.get()>=3?26:14;
                    for(int sign:new int[]{-1,1}){
                        Vec3[] pts=new Vec3[n+1];double[] w=new double[n+1];
                        for(int i=0;i<=n;i++){double t=i/(double)n,a=-Math.PI*.78+t*Math.PI*1.56;pts[i]=c.add(side.scale(sign*(.045+r*.55*Math.cos(a)))).add(front.scale(r*1.28*Math.sin(a))).add(0,.01+.04*Math.sin(Math.PI*t),0);w[i]=.009+.018*envelope(t);}
                        g.sweep(pts,basis(Y),w,0x74d9ed,(float)(alpha*.65));
                        for(int i=1;i<=n;i++)g.beam(pts[i-1],pts[i],.008,0xf5fcff,(float)(alpha*.92),4);
                    }
                    for(int k=0;k<3;k++){
                        Vec3 a=c.add(side.scale((k-1)*r*.32)).add(front.scale(-r*.65));
                        Vec3 b=a.add(front.scale(-.20-.09*q)).add(0,.035+.045*q,0);
                        g.beam(a,b,.012*(1-q)+.004,k==1?0xf8dca1:0xa6edff,(float)(alpha*.63),4);
                    }
                    if(Artemis98Quality.get()>=2)g.crystal(c.add(0,.02,0),front,.027,.16,0,step.foot,0x6fbccc,0xf5fcff,(float)(alpha*.86));
                }
            });
        });
    }
    public static void pose(HumanoidModel<?> model,HumanoidRenderState state,int id){
        Gait g=GAITS.get(id);if(g==null||state.isPassenger||state.isFallFlying||state.isVisuallySwimming)return;
        poseFrames++;double partial=state.ageInTicks-Math.floor(state.ageInTicks),t=g.previous+(g.phase-g.previous)*partial,amp=.85*g.amp;
        model.rightLeg.xRot=(float)(Math.cos(t)*amp);
        model.leftLeg.xRot=(float)(-Math.cos(t)*amp);
        model.rightLeg.zRot=.025f;model.leftLeg.zRot=-.025f;
        if(!state.isUsingItem&&state.swingAnimation<.001f){
            model.rightArm.xRot=(float)(-Math.cos(t)*amp*.65);
            model.leftArm.xRot=(float)(Math.cos(t)*amp*.65);
        }
        model.body.xRot=(float)(.09*g.amp);
    }
}
