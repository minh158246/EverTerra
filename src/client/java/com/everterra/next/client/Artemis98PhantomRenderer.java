package com.everterra.next.client;

import com.everterra.next.mining.Artemis99Comet;
import com.everterra.next.mining.Artemis98PhantomHunt;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.Vec3;
import java.util.*;
import static com.everterra.next.client.ApeironGeometry.*;

/** Flowing moonlight comets and compact impact sparks. The wake follows
 * real networked projectile positions, not a fake animal or billboard. */
public final class Artemis98PhantomRenderer extends EntityRenderer<Artemis99Comet,Artemis98PhantomRenderer.State>{
    private static volatile long geometryFrames,flightFrames,impactFrames;
    public Artemis98PhantomRenderer(EntityRendererProvider.Context c){super(c);shadowRadius=0;}
    public static void register(){EntityRenderers.register(Artemis98PhantomHunt.COMET,Artemis98PhantomRenderer::new);}
    public static long geometryFrames(){return geometryFrames;}
    public static long runFrames(){return flightFrames;}
    public static long attackFrames(){return impactFrames;}
    public static final class State extends EntityRenderState{
        double age,burst,distance;boolean full;Vec3 cameraRelative=Vec3.ZERO;Vec3 direction=Z;List<Vec3> history=List.of();
    }
    @Override public State createRenderState(){return new State();}
    @Override public void extractRenderState(Artemis99Comet e,State s,float partial){
        super.extractRenderState(e,s,partial);s.age=e.age()+partial;s.burst=e.burst()==0?0:e.burst()+partial;s.full=e.enhanced();
        s.history=e.trail();Vec3 d=e.getDeltaMovement();
        if(d.lengthSqr()<.01&&s.history.size()>1)d=s.history.get(0).subtract(s.history.get(1));
        s.direction=unit(d);

    }
    @Override public void submit(State s,PoseStack pose,SubmitNodeCollector collector,CameraRenderState camera){
        double d=camera.pos==null?20:camera.pos.distanceToSqr(new Vec3(s.x,s.y,s.z));
        int quality=Artemis98Quality.get();
        if(d<72*72&&!s.isInvisible){
            s.distance=Math.sqrt(d);s.cameraRelative=camera.pos==null?new Vec3(0,0,10):camera.pos.subtract(position(s));
            int detail=d>40*40?Math.min(quality,1):quality;
            // The new comet is a luminous flowing shot rather than a rotating
            // metallic spear. Its ribbon follows genuine sampled guidance.
            collector.submitCustomGeometry(pose,RenderTypes.entityTranslucentEmissive(Artemis107FlightVisual.MATERIAL),(p,v)->{
                if(s.burst>0){
                    Artemis107FlightVisual.burst(p,v,Vec3.ZERO,s.cameraRelative,s.direction,s.burst-1,19,s.full,detail,true);
                    float fade=(float)(1-ease((s.burst-1)/6));
                    if(fade>.02f)Artemis107FlightVisual.flight(p,v,actualPath(s),s.cameraRelative,s.direction,s.age,fade*.72f,s.full,detail,true);
                    geometryFrames++;impactFrames++;
                }else if(Artemis107FlightVisual.flight(p,v,actualPath(s),s.cameraRelative,s.direction,s.age,1,s.full,detail,true)){
                    geometryFrames++;flightFrames++;
                }
            });
            if(d>3.5*3.5)collector.submitCustomGeometry(pose,RenderTypes.entityTranslucentEmissive(Artemis114Fx.MATERIAL),(p,v)->{
                Artemis114Fx fx=new Artemis114Fx(p,v,detail);
                if(s.burst>0)fx.huntImpact(Vec3.ZERO,s.direction,s.burst-1,s.full);
                else fx.lunarArrow(Vec3.ZERO,s.direction,s.age,s.full?.29:.23,detail,false);
                fx.end();
            });
        }
        super.submit(s,pose,collector,camera);
    }
    private static List<Vec3> actualPath(State s){
        Vec3 origin=position(s);ArrayList<Vec3> path=new ArrayList<>();int count=Math.min(s.history.size(),12);
        for(int i=count-1;i>=0;i--){Vec3 p=s.history.get(i).subtract(origin);if(p.lengthSqr()>145)continue;if(i==0&&p.dot(s.direction)>.25)continue;path.add(p);}
        path.add(Vec3.ZERO);return path;
    }
    private static Vec3 position(State s){return new Vec3(s.x,s.y,s.z);}
}
