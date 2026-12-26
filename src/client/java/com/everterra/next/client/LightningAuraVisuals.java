package com.everterra.next.client;
import com.mojang.blaze3d.vertex.*;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4fc;

/** Miniature electric bolts are actual native 3D geometry, not sprites or particles. */
public final class LightningAuraVisuals {
    public static final RenderStateDataKey<Integer> LAYERS=RenderStateDataKey.create(()->"everterra:lightning_aura_layers");
    private LightningAuraVisuals(){}
    public static void submit(PoseStack pose,SubmitNodeCollector nodes,int packed,float age,float height){
        nodes.submitCustomGeometry(pose,RenderTypes.lightning(),(p,v)->draw(p.pose(),v,packed,age,height));
    }
    private static double noise(RandomSource r){return 2*r.nextDouble()-1;}
    private static void draw(Matrix4fc pose,VertexConsumer v,int packed,float age,float height){
        for(int kind=0;kind<2;kind++){
            int count=kind==0?(packed&15):((packed>>>4)&15);
            if(count==0)continue;
            boolean arcane=kind==1;
            int arcs=2+(count-1)/3;
            for(int a=0;a<arcs;a++){
                double phase=age*(arcane?-.12:.10)+kind*Math.PI/2+a*Math.PI*2/arcs;
                long interval=(long)Math.floor((age+a*.61)/2.5);
                var r=RandomSource.createThreadLocalInstance(interval*391813L+kind*2191L+a*773L);
                double start=(a%2==0?.18:.40)*height;
                double rise=(.35+.2*r.nextDouble())*height;
                double radius=.61+.12*r.nextDouble();
                float bright=.74f+.26f*r.nextFloat();
                Vec3 prev=new Vec3(Math.cos(phase)*radius,start,Math.sin(phase)*radius);
                for(int j=1;j<=7;j++){
                    double f=j/7.0;
                    double angle=phase+f*(arcane?1.15:-1.05)+noise(r)*.35;
                    double rr=radius+noise(r)*.13;
                    Vec3 next=new Vec3(Math.cos(angle)*rr,start+f*rise+noise(r)*.05,Math.sin(angle)*rr);
                    LightningVisuals.segment(pose,v,prev,next,(arcane?.024f:.018f)*(1-.35f*j/7f),bright,arcane);
                    if(j==3||j==5){
                        Vec3 fork=next.add(Math.cos(angle)*.20,.13+noise(r)*.15,Math.sin(angle)*.20);
                        Vec3 end=fork.add(Math.cos(angle+.65)*.16,.11,Math.sin(angle+.65)*.16);
                        LightningVisuals.segment(pose,v,next,fork,.012f,bright*.7f,arcane);
                        LightningVisuals.segment(pose,v,fork,end,.006f,bright*.5f,arcane);
                    }
                    prev=next;
                }
            }
        }
    }
}