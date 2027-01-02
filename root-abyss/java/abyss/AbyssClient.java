package abyss;

import com.google.gson.*;
import com.mojang.blaze3d.vertex.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.phys.*;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import static java.lang.Math.*;
import static abyss.Hazards.*;
import static abyss.Rig.Move.*;
import static com.everterra.next.c9.NiflheimChamber.WELLS;

public final class AbyssClient implements ClientModInitializer {
    public void onInitializeClient(){
        EntityRenderers.register(RootAbyss.DRAGON,Renderer::new);
        EntityRenderers.register(RootAbyss.PLATE,Hidden::new);
        EntityRenderers.register(RootAbyss.JOINT,Hidden::new);
        RootGearClient.register();
    }
    static class Hidden extends EntityRenderer<ScalePart,EntityRenderState>{
        Hidden(EntityRendererProvider.Context c){super(c);}
        public EntityRenderState createRenderState(){return new EntityRenderState();}
    }
    static class Frame extends EntityRenderState{Rig rig;int nodes;}
    static final class Renderer extends EntityRenderer<Nidhogg,Frame> {
        final List<Piece> mesh=load();
        Renderer(EntityRendererProvider.Context c){super(c);shadowRadius=0;}
        @Override public Frame createRenderState(){return new Frame();}
        @Override protected AABB getBoundingBoxForCulling(Nidhogg d,float partial){return d.getBoundingBox().inflate(40);}
        @Override public void extractRenderState(Nidhogg d,Frame frame,float part){
            super.extractRenderState(d,frame,part);frame.rig=d.pose(part);frame.nodes=d.nodes();
        }
        @Override public void submit(Frame frame,PoseStack stack,SubmitNodeCollector nodes,CameraRenderState camera){
            Rig r=frame.rig;int mask=frame.nodes;
            nodes.submitCustomGeometry(stack,RenderTypes.entityTranslucent(RootAbyss.id("textures/entity/nidhogg.png")),
                (pose,v)->new Canvas(pose,v,r).draw(mesh,mask));
            nodes.submitCustomGeometry(stack,RenderTypes.entityTranslucent(RootAbyss.id("textures/effect/abyss_vfx.png")),
                (pose,v)->new AbyssFx(pose,v,r).draw(mask));
        }
    }

    private record Piece(String bone,int link,int tile,Vector3f[] corners){}
    private static Vector3f read(JsonArray a){
        return new Vector3f(a.get(0).getAsFloat(),a.get(1).getAsFloat(),a.get(2).getAsFloat());
    }
    private static final int[][] FACES={{0,4,6,2},{1,3,7,5},{0,1,5,4},{2,6,7,3},{0,2,3,1},{4,5,7,6}};
    private static List<Piece> load(){
        var parts=new ArrayList<Piece>();
        try(var stream=AbyssClient.class.getResourceAsStream("/assets/everterra_abyss/geckolib/models/nidhogg.geo.json");
            var reader=new InputStreamReader(Objects.requireNonNull(stream),StandardCharsets.UTF_8)){
            var geo=JsonParser.parseReader(reader).getAsJsonObject().getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject();
            for(var item:geo.getAsJsonArray("bones")){
                var bone=item.getAsJsonObject();String name=bone.get("name").getAsString();
                var pivot=read(bone.getAsJsonArray("pivot"));
                int link=name.startsWith("spine_")||name.startsWith("leg_")?Integer.parseInt(name.split("_")[1]):
                    name.startsWith("wing")||name.equals("rootheart")?3:0;
                for(var cube:bone.getAsJsonArray("cubes")){
                    var c=cube.getAsJsonObject();var uv=c.getAsJsonObject("uv").getAsJsonObject("north").getAsJsonArray("uv");
                    var origin=read(c.getAsJsonArray("origin"));var size=read(c.getAsJsonArray("size"));
                    var rot=read(c.getAsJsonArray("rotation")).mul((float)(PI/180));
                    var base=read(c.getAsJsonArray("pivot"));
                    var q=new Quaternionf().rotationZYX(rot.z,rot.y,rot.x);
                    var points=new Vector3f[8];
                    for(int j=0;j<8;j++)points[j]=new Vector3f(origin).add((j&1)*size.x,(j>>1&1)*size.y,(j>>2)*size.z)
                            .sub(base).rotate(q).add(base).sub(pivot).div(16);
                    parts.add(new Piece(name,link,uv.get(0).getAsInt()/16+uv.get(1).getAsInt()/4,points));
                }
            }
        }catch(IOException e){throw new UncheckedIOException(e);}
        return List.copyOf(parts);
    }
    private static final class Canvas {
        final PoseStack.Pose pose;
        final VertexConsumer v;
        final Rig r;
        final Vector3f[] pts=new Vector3f[8];
        final Vector3f a=new Vector3f(),b=new Vector3f();
        Canvas(PoseStack.Pose pose,VertexConsumer v,Rig r){
            this.pose=pose;this.v=v;this.r=r;
            for(int i=0;i<8;i++)pts[i]=new Vector3f();
        }
        void cube(int tile,double glow,double alpha){
            float tx=(tile%4)*.25f+.002f,ty=(tile/4)*.25f+.002f;
            for(int[] face:FACES){
                a.set(pts[face[1]]).sub(pts[face[0]]);b.set(pts[face[2]]).sub(pts[face[0]]);
                a.cross(b).normalize();
                int tint=(int)clamp((.86+a.y*.18-a.x*.055)*glow*255,0.,255.);
                int color=((int)(255*alpha)<<24)|tint*0x10101;
                for(int j=0;j<4;j++){
                    var p=pts[face[j]];
                    v.addVertex(pose,p.x,p.y,p.z).setColor(color).setUv(tx+(j==1||j==2?.246f:0),ty+(j<2?.246f:0))
                        .setOverlay(OverlayTexture.NO_OVERLAY).setLight(glow>=1.2?0xf000f0:0xd000d0).setNormal(pose,a.x,a.y,a.z);
                }
            }
        }
        void chip(Vec3 pos,int k,double sx,double sy,double sz,double alpha){
            for(int j=0;j<8;j++)pts[j].set((float)(pos.x+((j&1)-.5)*sx),(float)(pos.y+((j>>1&1)-.5)*sy),(float)(pos.z+((j>>2)-.5)*sz));
            cube(k,1.38,alpha);
        }
        void draw(List<Piece> mesh,int mask){
            var m=r.move;double t=r.t;
            for(var part:mesh){
                String name=part.bone;int k=part.tile;
                if(name.equals("rage")&&r.phase!=3||name.equals("tongue")&&r.jaw<.35&&m!=MALICE)continue;
                var link=r.body[part.link];
                boolean wing=name.startsWith("wing"),eye=name.equals("pupils"),core=name.equals("rootheart");
                int s=name.endsWith("left")?-1:1;
                double pulse=sin(t*(m==BLOOD?.66:.18));
                var q=new Quaternionf().rotationY((float)link.yaw()).rotateX((float)-link.pitch());
                double scale=1,dx=0,dy=0;
                if(wing){
                    double open=r.spread;
                    q.rotateY((float)(s*(1.24-open*1.01))).rotateZ((float)(s*(r.flex+.16*open)));
                    dx=1.08*s*(1-open);dy=.69;
                    scale=.51+.49*open;
                }else if(name.equals("jaw"))q.rotateX((float)(r.jaw*.53));
                else if(name.equals("throat"))q.rotateZ((float)(.055*sin(t*.13)+.04*r.jaw));
                else if(name.startsWith("leg")){
                    q.rotateX((float)(s*.32*sin(t*.13+part.link)));
                    dy=.33*max(0,s*sin(t*.13+part.link));
                }else if(core)scale=1.04+.09*pulse+(m==STAGGER?.27:0);
                else if(part.link>0)scale=1+.029*sin(t*.11-part.link*.48);
                if(eye&&r.phase==3)k=k==8?10:7;
                if(wing&&m==SPIRAL&&k==15)k=8;
                if(m==DEATH&&r.age>65&&k>=6&&k<=11)k=1;
                var pos=link.p();
                for(int j=0;j<8;j++){
                    var p=pts[j].set(part.corners[j]).mul((float)scale);
                    if(eye&&k==8)p.x=copySign(1.72f+(abs(p.x)-1.72f)*(float)(.6+.4*r.jaw),p.x);
                    if(wing&&k==14)p.y+=(float)(sin(p.x*.75+t*.21)*.14);
                    p.rotate(q).add((float)(pos.x+dx),(float)(pos.y+dy),(float)pos.z);
                }
                cube(k,k>=6&&k<=10?1.65:1.09,wing&&k==14?.49:1);
            }
            // VFX are rendered in the dedicated atlas pass.
        }
    }
}
