package com.everterra.next.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import java.util.*;
import static com.everterra.next.client.ApeironGeometry.*;

/** Distinct short physical armor-passive accents built from articulated geometry.
 * No near-camera face effects, screen rings, or fake damage. */
public final class OlympianArmor98Vfx {
    private static final Identifier MATERIAL=Identifier.fromNamespaceAndPath("everterra_next","textures/effect/moonhunter98_material.png");
    private static final Map<Integer,long[]> changed=new HashMap<>();
    private static net.minecraft.client.multiplayer.ClientLevel world;
    private static final long[] COUNTS=new long[5];
    private OlympianArmor98Vfx(){}
    public static long frames(int kind){return COUNTS[Math.clamp(kind,0,4)];}
    static void touch(net.minecraft.client.multiplayer.ClientLevel l){if(world!=l){world=l;changed.clear();}}
    static void changed(int id,int kind,long time){changed.computeIfAbsent(id,k->new long[]{-99999,-99999,-99999,-99999,-99999})[kind]=time;}
    public static void register(){
        LevelRenderEvents.COLLECT_SUBMITS.register(ctx->{
            var mc=Minecraft.getInstance();touch(mc.level);if(world==null)return;
            var state=ctx.levelState().cameraRenderState;Vec3 cam=state.pos;float partial=state.cameraEntityPartialTicks;double now=world.getGameTime()+partial;
            changed.entrySet().removeIf(e->Arrays.stream(e.getValue()).allMatch(t->now-t>30));
            var players=world.players().stream().filter(p->p.distanceToSqr(cam)<32*32).filter(p->p!=mc.player||!mc.options.getCameraType().isFirstPerson()).limit(Artemis98Quality.get()==0?3:8).toList();
            if(players.isEmpty())return;
            ctx.submitNodeCollector().submitCustomGeometry(ctx.poseStack(),RenderTypes.entityTranslucentEmissive(MATERIAL),(pose,v)->{for(var p:players)draw(pose,v,p,cam,partial,now);});
        });
    }
    private static double impulse(int id,int kind,double now,int duration){long[] t=changed.get(id);return t==null?0:1-ease((now-t[kind])/duration);}
    private static void draw(PoseStack.Pose pose,VertexConsumer v,LivingEntity p,Vec3 cam,float partial,double now){
        var g=new Mesh(pose,v,1);int id=p.getId();
        Vec3 base=p.getPosition(partial).subtract(cam),front=flat(p.getLookAngle()),side=unit(front.cross(Y));
        int wisdom=OlympianArmor98Status.resource(id,0),fury=OlympianArmor98Status.resource(id,1),heat=OlympianArmor98Status.resource(id,2),momentum=OlympianArmor98Status.resource(id,3);
        double a=wisdom>=5?impulse(id,0,now,22):0;
        if(a>.01){COUNTS[0]++;Vec3 c=base.add(0,2.02+.18*(1-a),0).subtract(front.scale(.27));float opacity=(float)a;
            // Night owl: raised body, two distinct articulated feather wings, two sapphire eyes.
            g.crystal(c,Y,.11,.38,0,1,0x557da9,0xd8efff,opacity*.84f);
            for(int s:new int[]{-1,1}){
                g.crystal(c.add(side.scale(s*.075)).add(front.scale(.08)).add(0,.055,0),front,.035,.07,0,s,0x3563aa,0xa7d9ff,opacity);
                for(int j=0;j<5;j++){
                    double t=j/4.,rx=.22+.47*t,y=.08+.24*Math.sin(Math.PI*t);
                    Vec3 root=c.add(side.scale(s*.08)).add(0,.06,0);
                    Vec3 tip=c.add(side.scale(s*rx)).add(0,y-.18*t,0).subtract(front.scale(.12*t));
                    Vec3 mid=root.lerp(tip,.54).add(0,.075,0);
                    g.beam(root,mid,.025,0x8cbedc,opacity*.8f,4);g.beam(mid,tip,.018,0xe5f7ff,opacity,4);g.crystal(tip,unit(tip.subtract(root)),.027,.14,now*.03,j,0x7bade2,0xd8efff,opacity*.85f);
                }
            }
        }
        double b=fury>0?impulse(id,1,now,fury>=10?20:9):0;
        if(b>.01){COUNTS[1]++;float opacity=(float)(b*(.55+.45*fury/10.));
            for(int s:new int[]{-1,1}){
                Vec3 c=base.add(0,1.15,0).add(side.scale(s*.38));Vec3[] path=new Vec3[13];double[] w=new double[13];
                for(int j=0;j<13;j++){double t=j/12.;path[j]=c.add(side.scale(s*(.1+.11*Math.sin(Math.PI*t)))).add(front.scale(.19*Math.sin(t*Math.PI*2))).add(0,.54*t,0);w[j]=.018+.050*envelope(t)*fury/10.;}
                g.sweep(path,basis(side),w,0xa51c30,opacity*.85f);
                for(int j=1;j<path.length;j++)g.beam(path[j-1],path[j],.014,0xff7561,opacity*.95f,4);
                if(fury>=10)g.crystal(path[12],Y,.05,.20,now*.07,s,0x7f2533,0xff9376,opacity);
            }
        }
        double h=heat>0?impulse(id,2,now,heat>=5?20:9):0;
        if(h>.01){COUNTS[2]++;float alpha=(float)(h*(.5+.5*heat/5.));
            for(int s:new int[]{-1,1}){
                Vec3 c=base.add(side.scale(s*.15)).add(0,.65,0).add(front.scale(.19));
                for(int j=0;j<3;j++){Vec3 start=c.add(side.scale(s*.06*j)).add(0,j*.065,0),end=start.add(side.scale(s*.11)).add(0,.20+.06*j,0).subtract(front.scale(.07));g.beam(start,end,.016,0xffa74b,alpha,4);if(heat>=5)g.crystal(end,Y,.023,.13,now*.08,j,0xa84b21,0xffe0a0,alpha);}
            }
        }
        Vec3 move=p.getDeltaMovement();Vec3 back=move.horizontalDistanceSqr()>.005?flat(move).scale(-1):front.scale(-1);
        if(momentum>=50&&(move.horizontalDistanceSqr()>.005||p.isSprinting())){
            COUNTS[3]++;float opacity=momentum>=100?.85f:.52f;
            for(int s:new int[]{-1,1}){
                Vec3 c=base.add(side.scale(s*.19)).add(0,.12,0);
                Vec3[] path=new Vec3[19];double[] w=new double[19];double len=1.25+momentum*.012;
                for(int j=0;j<19;j++){double t=j/18.;path[j]=c.add(back.scale(len*t)).add(side.scale(s*.17*Math.sin(t*Math.PI))).add(0,.11+.075*Math.sin(t*5+now*.13),0);w[j]=.012+.025*(1-t);}
                g.sweep(path,basis(Y),w,0x9edfee,opacity);
                for(int j=1;j<19;j++)g.beam(path[j-1],path[j],.009*(1-j/20.),0xf5faff,opacity*(1-j/20.f),4);
            }
        }
        if(OlympianArmor98Status.ascended(id)){COUNTS[4]++;float opacity=(float)(.42+.15*Math.sin(now*.32));
            for(int s:new int[]{-1,1}){Vec3 last=base.add(side.scale(s*.18)).add(0,.2,0);for(int j=1;j<=8;j++){double t=j/8.;Vec3 next=base.add(side.scale(s*(.18+.22*Math.sin(t*Math.PI)))).add(front.scale(.09*Math.cos(t*Math.PI))).add(0,.2+1.58*t,0);g.beam(last,next,.022,0xffdf9a,opacity,4);last=next;}}
        }
    }
}