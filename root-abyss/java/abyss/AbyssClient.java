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
                else if(name.equals("throat"))q.rotateZ((float)(t*.092));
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
            effects(mask);
        }
        void ringFx(Vec3 origin,double radius,int k,int n,double h){
            for(int i=0;i<n;i++){
                double a=TAU*i/n+r.t*.019;
                var v=origin.add(ring(a,radius)).add(0,.18+.16*sin(3*a+r.t*.14),0);
                chip(v,k,.27,h*(1+.46*sin(i*9+r.t*.21)),.26,.93);
            }
        }
        void shade(Vec3 p,int k){
            chip(p,k,.44,1.02,.29,.72);chip(p.add(0,.79,0),4,.43,.43,.43,.82);
            for(int s:new int[]{-1,1}){
                chip(p.add(.31*s,.21,0),k,.18,.52,.19,.76);
                chip(p.add(.39*s,-.12,.13),k,.16,.39,.19,.61);
                chip(p.add(.13*s,-.71,0),k,.18,.62,.22,.53);
            }
        }
        void effects(int mask){
            double t=r.t,u=r.age-r.move.wind;
            int k=u<0?7:10;
            if(r.move==STAGGER||r.move==BREATH||r.move==SPIRAL){
                int a=r.move==STAGGER?17:r.move==BREATH?16:18;
                for(int n=a;n<=(a==18?19:a);n++)ringFx(r.hit(n),1.03,8,14,.27);
            }
            if(r.phase==3){
                double h=clamp(r.lift*.63,1.,6.);
                for(int i=0;i<40;i++){
                    var pos=r.hit(3).multiply(1,0,1).add(ring(i*2.4,(i%9)*h/7.)).add(0,.088,0);
                    chip(pos,14,1.6,.074,1.6,.34);
                }
                if(r.move==LAST||r.move==CHANGE||r.move==DESCENT){
                    for(int i=0;i<6;i++)for(int j=0;j<23;j++){
                        double a=i*TAU/6+.031*sin(j*7+i);
                        var pos=ring(a,5+j*.86).add(0,29+2*sin(i*5+j*.1),0);
                        chip(pos,j%3==0?7:10,1.04,.28,1.08,.77);
                    }
                }
            }
            for(int i=0;i<3;i++)if((mask&(1<<i))!=0&&u<0){
                Vec3 pos=node(i);
                ringFx(pos,1.1,8,10,.44);chip(pos,7,1.1,1.48,1.12,.91);
                if(r.move==BLOOD)shade(pos.add(0,1.73,0),12);
                for(int j=0;j<12;j++){
                    var vein=pos.lerp(r.hit(17),((j+t*.18)%12)/12.);
                    chip(vein,9,.14,.24,.14,.86);
                }
            }
            int mist=r.phase*9;
            for(int i=0;i<mist;i++){
                double f=(i*.357+t*.013)%1;
                var pos=r.hit(1+i%14).add(sin(i*5+f)*2.1,f*4,cos(i*3)*1.4);
                chip(pos,i%4==0?11:1,.15,.11,.21,(1-f)*.87);
            }
            switch(r.move){
                case INTRO -> {
                    if(r.age<75){
                        chip(new Vec3(0,1.65,4.21),7,1.9,.06+Rig.ease(r.age/40)*.62,.28,.97);
                        chip(new Vec3(0,1.65,4.39),8,.23,.77,.1,.95);
                    }
                    if(r.age>145)ringFx(Vec3.ZERO,(r.age-145)*.51,4,50,.55);
                }
                case BREAK,BITE,SLAM,EMERGE -> {
                    ringFx(r.aim,r.move==EMERGE?7:5.6,k,36,u>=0?2:.55);
                    if(r.move==EMERGE)for(int i=0;i<20;i++)chip(r.hit(i%15).multiply(1,0,1),9,.53,.65,.53,.76);
                }
                case SWEEP -> {for(int i=9;i<16;i++)ringFx(r.hit(i).multiply(1,0,1),2.6,k,10,.6);}
                case BREATH -> {
                    var f=cone(r);var side=f.cross(new Vec3(0,1,0)).normalize();var up=side.cross(f);
                    for(int i=0;i<112;i++){
                        double z=1+(u<0?i%28:(i+t*1.2)%28),a=i*2.39+t*.14;
                        double rad=(1.1+z*.40)*(u<0?1:(i%7+1)/7.);
                        var p=r.hit(16).add(f.scale(z)).add(side.scale(sin(a)*rad)).add(up.scale(cos(a)*rad));
                        double size=u<0?.19:.47+z*.03;
                        chip(p,u<0?12:i%4==0?4:11,size,size*.91,size,u<0?.8:.69);
                    }
                }
                case FLOOD -> {for(int j=0;j<3;j++){
                    var p=pool(r,j);ringFx(p,u<0?5:min(5,1+u*.24),13,32,u<0?.37:1.75);
                    if(u>=0)for(int i=0;i<44;i++){
                        var q=p.add(ring(i*2.4+t*.04,(i%11)*.42)).add(0,.4+.24*sin(t*.2+i),0);
                        chip(q,i%7==0?12:14,1.4,.6,1.45,.83);
                    }
                }}
                case SPIRAL -> {
                    for(int i=0;i<4;i++)for(int j=0;j<36;j++){
                        double a=i*PI/2+max(0,u)*.035+(j%3-1)*.31;
                        var p=ring(a,6+j*.48).add(0,.55+max(0,u%18)*.11,0);
                        chip(p,j%4==0?4:10,.68,1.2,.46,.77);
                        if(j==21)shade(p.add(0,2,0),11);
                    }
                }
                case MALICE -> {for(int i=0;i<3;i++){
                    for(int j=0;j<=36;j++)chip(track(r,i,j/36.).add(0,.44,0),k,.64,u<0?.54:2,.64,.76);
                    var v=track(r,i,(t*.03)%1).add(0,1,0);chip(v,10,.76,.48,.91,.93);
                    chip(v.add(0,.32,.5),7,.48,.55,.51,.92);chip(v.add(0,.44,-.56),9,.32,1.23,.39,.88);
                }}
                case COLLAPSE -> {for(int i=0;i<4;i++)if(u<i*10+6)ringFx(site(PITS[i]),3.1,k,23,.65);}
                case COIL -> ringFx(Vec3.ZERO,max(7,24-max(0,u)*.19),13,90,1.6);
                case DESCENT -> {
                    ringFx(r.aim,7,k,45,1.21);
                    for(int i=0;i<3;i++)if(u>12*i)ringFx(Vec3.ZERO,(u-i*12)*.66,4,64,.76);
                }
                case LAST,DEATH -> {
                    boolean death=r.move==DEATH;
                    for(var well:WELLS)ringFx(site(well),3.1,13,18,2);
                    for(int i=0;i<62;i++){
                        double f=(i*.137+t*.016)%1;
                        var p=ring(i*2.4+t*.036,death?17*(1-f):5+f*17).add(0,death?8*(1-f):f*19,0);
                        if(i%5==0)shade(p,11);else chip(p,9,.26,.77,.29,.76);
                    }
                    if(u<0&&!death){
                        double radius=.62+2.6*Rig.ease(r.age/135)*(1-Rig.ease((u+20)/20));
                        for(int j=-3;j<=3;j++){
                            double size=2*radius*sqrt(1-j*j/12.);
                            chip(r.hit(16).add(0,j*radius*.29,0),j%2==0?6:9,size,radius*.32,size,.94);
                        }
                    }else if(!death)ringFx(Vec3.ZERO,abs(u)*.75,7,64,3);
                    if(death){
                        double depth=Rig.ease(r.age/82);
                        for(int i=0;i<100;i++){
                            var p=r.hit(3).multiply(1,0,1).add(ring(t*.07+i*2.4,(i%11)*.64*depth));
                            chip(p.add(0,.1+(i%9)*.04,0),i%7==0?10:14,1.63,.38,1.63,.91);
                        }
                        ringFx(r.hit(3).multiply(1,0,1),6.5*depth,10,62,.83);
                    }
                }
                default -> {}
            }
        }
    }
}
