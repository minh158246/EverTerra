package wolf;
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
import static wolf.Move.*;
import static wolf.Motion.*;

public final class WolfClient implements ClientModInitializer {
    public void onInitializeClient(){
        EntityRenderers.register(WolfMod.WOLF,Renderer::new);
        EntityRenderers.register(WolfMod.PART,Invisible::new);
        FenrirMantleClient.register();
        VanargandrSkillClient.register();
    }
    static class Invisible extends EntityRenderer<Contact,EntityRenderState>{
        Invisible(EntityRendererProvider.Context c){super(c);}
        public EntityRenderState createRenderState(){return new EntityRenderState();}
    }
    static class Frame extends EntityRenderState {Motion rig;Vec3 aim;double distance;Vec3[] feet;}
    // Lock stance contacts in world space. Release on toe lift, pounce or an attack.
    static final class Footing{
        final Vec3[] planted=new Vec3[4];
        Vec3 lastPosition;double lastYaw,lastSize;
        Move lastMove;
        Vec3[] solve(Motion r,Vec3 at){
            var local=new Vec3[4];
            // Clear stale world-space contact after teleports, sudden rotations,
            // phase scaling or any move transition. Never pull a limb across the arena.
            double angle=atan2(sin(r.yaw-lastYaw),cos(r.yaw-lastYaw));
            if(lastPosition!=null&&(at.distanceToSqr(lastPosition)>r.size*r.size*7.0||
                  abs(angle)>.75||abs(r.size-lastSize)>.025||r.move!=lastMove))
                Arrays.fill(planted,null);
            for(int i=0;i<4;i++){
                var paw=r.paw(i);var desired=r.world(paw,at);
                boolean swing=paw.y>.53||r.leap>.01||r.move==RENDING_CLAWS&&i<2||r.move==FALL;
                if(swing)planted[i]=null;
                else if(planted[i]==null||planted[i].distanceToSqr(desired)>r.size*r.size*9.0)planted[i]=desired;
                else if(planted[i].distanceToSqr(desired)>3.1*r.size*r.size)
                    planted[i]=planted[i].lerp(desired,.35);
                var raw=planted[i]==null?paw:planted[i].subtract(at).yRot((float)-r.yaw).scale(1/r.size);
                local[i]=r.limitPaw(i,raw);
                // Move an over-constrained contact only as far as the reachable
                // joint requires, keeping the toe planted in ground Y.
                if(planted[i]!=null&&local[i].distanceToSqr(raw)>1e-8)planted[i]=r.world(local[i],at);
            }
            lastPosition=at;lastYaw=r.yaw;lastSize=r.size;lastMove=r.move;
            return local;
        }
    }
    static class Renderer extends EntityRenderer<Fenrir,Frame>{
        final Map<String,List<Piece>> mesh=load();
        final Map<Fenrir,Footing> contacts=new WeakHashMap<>();
        Renderer(EntityRendererProvider.Context c){super(c);shadowRadius=3;}
        public Frame createRenderState(){return new Frame();}
        protected AABB getBoundingBoxForCulling(Fenrir w,float partial){return w.getBoundingBox().inflate(w.move().skill()?125:24);}
        public void extractRenderState(Fenrir w,Frame f,float p){
            super.extractRenderState(w,f,p);f.rig=w.pose(p);
            f.feet=contacts.computeIfAbsent(w,k->new Footing()).solve(f.rig,w.getPosition(p));
            f.aim=w.goal().subtract(w.getPosition(p));
            var player=net.minecraft.client.Minecraft.getInstance().player;f.distance=player==null?0:w.distanceTo(player);
        }
        public void submit(Frame f,PoseStack stack,SubmitNodeCollector nodes,CameraRenderState camera){
            Motion m=f.rig;var at=f.aim;double d=f.distance;var feet=f.feet;
            // The approved fur/armor palette never participates in an
            // effect draw. A second vertex-only pass has its own pigments.
            nodes.submitCustomGeometry(stack,RenderTypes.entityTranslucent(WolfMod.id("textures/entity/fenrir.png")),
                (pose,v)->new Canvas(pose,v,mesh,d,feet).drawBody(m));
            if(m.move!=PROWL||m.phase==3||m.speed>1.05)
                nodes.submitCustomGeometry(stack,RenderTypes.entityTranslucent(WolfMod.id("textures/entity/fenrir_effects.png")),
                    (pose,v)->new Canvas(pose,v,mesh,d,feet).drawEffects(m,at));
        }
    }
    record Piece(int tile,Vector3f[] corners){}
    static Vector3f vector(JsonArray a){return new Vector3f(a.get(0).getAsFloat(),a.get(1).getAsFloat(),a.get(2).getAsFloat());}
    static final int[][] FACES={{0,4,6,2},{1,3,7,5},{0,1,5,4},{2,6,7,3},{0,2,3,1},{4,5,7,6}};
    static Map<String,List<Piece>> load(){
        var parts=new HashMap<String,List<Piece>>();
        try(var stream=WolfClient.class.getResourceAsStream("/assets/fenrir/geckolib/models/fenrir.geo.json");
            var reader=new InputStreamReader(Objects.requireNonNull(stream),StandardCharsets.UTF_8)){
            var geo=JsonParser.parseReader(reader).getAsJsonObject().getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject();
            for(var item:geo.getAsJsonArray("bones")){
                var bone=item.getAsJsonObject();String name=bone.get("name").getAsString();
                var pivot=vector(bone.getAsJsonArray("pivot"));var list=parts.computeIfAbsent(name,k->new ArrayList<>());
                for(var cube:bone.getAsJsonArray("cubes")){
                    var c=cube.getAsJsonObject();var uv=c.getAsJsonObject("uv").getAsJsonObject("north").getAsJsonArray("uv");
                    var origin=vector(c.getAsJsonArray("origin"));var size=vector(c.getAsJsonArray("size"));
                    var rot=vector(c.getAsJsonArray("rotation")).mul((float)(PI/180));var base=vector(c.getAsJsonArray("pivot"));
                    var q=new Quaternionf().rotationZYX(rot.z,rot.y,rot.x);
                    var corners=new Vector3f[8];
                    for(int i=0;i<8;i++)corners[i]=new Vector3f(origin).add((i&1)*size.x,(i>>1&1)*size.y,(i>>2)*size.z).sub(base).rotate(q).add(base).sub(pivot).div(16);
                    list.add(new Piece(uv.get(0).getAsInt()/128+uv.get(1).getAsInt()/128*4,corners));
                }
            }
        }catch(IOException e){throw new UncheckedIOException(e);}
        return parts;
    }
    static final class Canvas {
        final PoseStack.Pose pose;final VertexConsumer v;final Map<String,List<Piece>> mesh;
        final Vector3f[] pts=new Vector3f[8];final Vector3f a=new Vector3f(),b=new Vector3f();
        final int quality;
        final double distance;
        Vec3 root=Vec3.ZERO;double turn,scale,fade;
        int spectral,phase;
        final Vec3[] feet;
        Canvas(PoseStack.Pose p,VertexConsumer consumer,Map<String,List<Piece>> map,double distance,Vec3[] feet){
            this.feet=feet;
            pose=p;v=consumer;mesh=map;this.distance=distance;
            quality=distance>95?0:Config.QUALITY;
            for(int i=0;i<8;i++)pts[i]=new Vector3f();
        }
        void cube(int tile,double alpha){
            if(alpha<.01)return;
            float tx=(tile%4)*.25f+.002f,ty=(tile/4)*.25f+.002f;
            boolean light=tile==4||tile==7||tile==9||tile>=12;
            for(int[] face:FACES){
                a.set(pts[face[1]]).sub(pts[face[0]]);b.set(pts[face[2]]).sub(pts[face[0]]);
                a.cross(b).normalize();
                int tint=(int)clamp((.83+a.y*.16-a.x*.06)*(light?1.18:1)*255,0.,255.);
                int color=((int)(255*alpha)<<24)|tint*0x10101;
                for(int j=0;j<4;j++){
                    var p=pts[face[j]];
                    v.addVertex(pose,p.x,p.y,p.z).setColor(color).setUv(tx+(j==1||j==2?.246f:0),ty+(j<2?.246f:0))
                        .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light?0xf000f0:0xd000d0).setNormal(pose,a.x,a.y,a.z);
                }
            }
        }
        void joint(String bone,Vec3 p,double pitch,double yaw,double roll){
            joint(bone,p,new Quaternionf().rotationYXZ((float)yaw,(float)pitch,(float)roll),1);
        }
        void joint(String bone,Vec3 p,Quaternionf q,double sy){
            var list=mesh.get(bone);int skip=0;var r=new Quaternionf().rotationY((float)turn);
            for(var piece:list){
                int k=piece.tile;
                if(k==9&&phase==1)continue;
                if(k==7&&phase==3)k=14;
                if((quality==0||spectral!=0)&&(bone.startsWith("mane")||bone.startsWith("tail"))&&skip++%2==1)continue;
                for(int j=0;j<8;j++)pts[j].set(piece.corners[j]).mul(1,(float)sy,1).rotate(q)
                    .add((float)p.x,(float)p.y,(float)p.z).mul((float)scale).rotate(r).add((float)root.x,(float)root.y,(float)root.z);
                cube(spectral==0?k:k==5?0:k==6?6:spectral,fade);
            }
        }
        // Shared cross sections at each joint. Both segments use exactly the
        // same edge, even at maximum flexion. Tangents follow the angle bisector.
        Vec3 local(Vec3 p){return p.scale(scale).yRot((float)turn).add(root);}
        void stripVertex(Vec3 p,float u,float w,int color,boolean lit){
            v.addVertex(pose,(float)p.x,(float)p.y,(float)p.z).setColor(color).setUv(u,w)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(lit?0xf000f0:0xd000d0).setNormal(pose,a.x,a.y,a.z);
        }
        void panel(Vec3 p,Vec3 q,Vec3 r,Vec3 s,int k,double opacity){
            if(opacity<.006)return;
            a.set((float)(q.x-p.x),(float)(q.y-p.y),(float)(q.z-p.z));
            b.set((float)(s.x-p.x),(float)(s.y-p.y),(float)(s.z-p.z));
            a.cross(b);if(a.lengthSquared()<1e-10)return;a.normalize();
            boolean lit=k==4||k==7||k==9||k>=12;
            int light=lit?255:(int)clamp(220+32*a.y-12*a.x,0,255);
            int color=((int)(255*unit(opacity))<<24)|light*0x10101;
            float x=k%4*.25f+.003f,y=k/4*.25f+.003f;
            stripVertex(p,x,y,color,lit);stripVertex(q,x+.244f,y,color,lit);
            stripVertex(r,x+.244f,y+.244f,color,lit);stripVertex(s,x,y+.244f,color,lit);
        }
        void hide(Vec3[] path,double[] wide,double[] deep,int... materials){
            Vec3[] old=null;
            int sides=quality==0||spectral!=0?6:10;
            Vec3 right=new Vec3(1,0,0);
            for(int i=0;i<path.length;i++){
                var tangent=path[min(path.length-1,i+1)].subtract(path[max(0,i-1)]).normalize();
                Vec3 normal=tangent.cross(right).normalize();
                if(normal.lengthSqr()<.01)normal=tangent.cross(new Vec3(0,1,0)).normalize();
                right=normal.cross(tangent).normalize();
                var ring=new Vec3[sides];
                for(int j=0;j<sides;j++){
                    double angle=2*PI*j/sides;
                    ring[j]=local(path[i].add(right.scale(wide[i]*cos(angle))).add(normal.scale(deep[i]*sin(angle))));
                }
                if(old!=null)for(int j=0;j<sides;j++){
                    int next=(j+1)%sides;
                    panel(old[j],old[next],ring[next],ring[j],spectral!=0?spectral:materials[i-1],fade);
                }
                old=ring;
            }
        }
        void limbCoat(Vec3[] path,double[] wide,double[] deep,int side){
            int n=quality==0||spectral!=0?8:12;
            Vec3[] prev=null;Vec3 right=new Vec3(1,0,0);
            for(int i=0;i<path.length;i++){
                var tangent=path[min(path.length-1,i+1)].subtract(path[max(0,i-1)]).normalize();
                var normal=tangent.cross(right).normalize();
                if(normal.lengthSqr()<.01)normal=tangent.cross(new Vec3(0,0,1)).normalize();
                right=normal.cross(tangent).normalize();
                Vec3[] ring=new Vec3[n];
                for(int j=0;j<n;j++){
                    double a=2*PI*j/n,outer=max(0,cos(a)*side);
                    // Deliberate sculpted contour, not random spikes: staggered
                    // axial fur tips at shoulder, elbow and fetlock seams.
                    double cut=(i==3||i==5||i==8||i==10)?(.10+.13*outer)*(j%2==0?1:-.25):0;
                    double profile=1.+((j%3==1)?.035:0.)*(i<10?1:0);
                    ring[j]=local(path[i].add(tangent.scale(cut))
                        .add(right.scale(wide[i]*cos(a)*profile)).add(normal.scale(deep[i]*sin(a)*profile)));
                }
                if(prev!=null)for(int j=0;j<n;j++){
                    int k=(j+1)%n;double outer=cos((j+.5)*2*PI/n)*side;
                    int mat=spectral!=0?spectral:outer<-.50?0:outer>.20&&i>2&&i<5&&j%3==1?2:1;
                    if(spectral==0&&outer>.15&&(i==5||i==9)&&j%4==1)mat=2;
                    panel(prev[j],prev[k],ring[k],ring[j],mat,fade);
                }
                prev=ring;
            }
        }
        void limb(Motion r,int i,Vec3 hip,Vec3 knee,Vec3 hock,Vec3 paw){
            boolean front=i<2;int legSide=i%2==0?-1:1;
            double bend=unit((6-hip.distanceTo(hock))*.21);
            Vec3[] path={hip.add(-legSide*.43,1.03,0),hip.add(-legSide*.08,.08,0),
                hip.lerp(knee,.18).add(legSide*.10,0,front?.04:-.20),
                hip.lerp(knee,.39).add(legSide*.16,0,front?.13:-.27),
                hip.lerp(knee,.69).add(legSide*.07,0,front?.10:-.13),
                knee,knee.lerp(hock,.20).add(legSide*.06,0,front?.085:.03),
                knee.lerp(hock,.44).add(legSide*.08,0,front?.12:.04),
                knee.lerp(hock,.73).add(legSide*.03,0,0),hock,
                hock.lerp(paw,.48).add(0,.13,0),paw};
            double[] widths=front?new double[]{.90,1.40,1.46,1.39,1.17,1.01+.13*bend,1.08,1.03,.88,.72,.74,.89}
                                   :new double[]{.96,1.52,1.64,1.59,1.39,1.04+.12*bend,1.06,1.00,.83,.69,.74,.87};
            double[] depths=front?new double[]{1.31,1.72,1.81,1.68,1.45,1.27,1.32,1.16,.99,.82,.80,.94}
                                   :new double[]{1.44,1.81,2.01,1.91,1.66,1.29,1.29,1.12,.99,.83,.81,.93};
            limbCoat(path,widths,depths,legSide);
            // Directional shoulder, calf and fetlock tufts. Each point is
            // derived from the same fixed-length chain as the limb (no separate
            // rotation or sliding fur). Short tapered wedges, not smooth tubing.
            int side=i%2==0?-1:1;
            var across=new Vec3(0,0,-side);
            int count=quality==0||spectral!=0?1:2;
            for(int j=0;j<count;j++){
                double t=.24+.28*j;
                var p=hip.lerp(knee,t).add(side*(1.38-.09*j),0,.31-.39*j);
                var tip=hip.lerp(knee,t+.34).add(side*(1.77-.17*j),-.20,-.20);
                tuft(p,tip,across,.85-.10*j,.32,j==0?2:1);
                if(quality>0&&spectral==0){
                    var q=knee.lerp(hock,.18+.28*j).add(side*(.99-.04*j),0,.19);
                    var end=knee.lerp(hock,.49+.27*j).add(side*(1.32-.12*j),-.16,-.07);
                    tuft(q,end,across,.63-.05*j,.26,2);
                }
            }
            if(quality>0&&spectral==0){
                // Paired chest-facing guard hairs flow along the calf instead of
                // looking like pasted diamond markings on the outer side.
                for(int j=0;j<2;j++){
                    var q=knee.lerp(hock,.12+.29*j).add(side*.12,0,1.10-.08*j);
                    var end=knee.lerp(hock,.44+.29*j).add(side*.13,-.08,1.42-.13*j);
                    tuft(q,end,new Vec3(1,0,0),.89-.12*j,.23,2);
                }
                var a=hock.lerp(paw,.26).add(side*.53,0,.16);
                var b=hock.lerp(paw,.74).add(side*.66,.05,-.08);
                tuft(a,b,across,.48,.21,2);
            }
            // Lay the fetlock fur across the ankle ring, leave the claws free.
            if(r.phase<3)joint("cuff"+i,paw.lerp(hock,.47),0,0,0);
            sculptPaw(paw,r.pawPitch(i));
        }
        Vec3 pawVertex(Vec3 pivot,double pitch,Vec3 v){return local(pivot.add(new Vec3(v.x*1.17,v.y*1.06,v.z*1.10).xRot((float)-pitch)));}
        Vec3[] toeRing(double x,double y,double half,double rear,double front,double cut){
            return new Vec3[]{new Vec3(x-half+cut,y,rear),new Vec3(x+half-cut,y,rear),
              new Vec3(x+half,y,rear+cut),new Vec3(x+half,y,front-cut),
              new Vec3(x+half-cut,y,front),new Vec3(x-half+cut,y,front),
              new Vec3(x-half,y,front-cut),new Vec3(x-half,y,rear+cut)};
        }
        void pawVolume(Vec3 p,double pitch,Vec3[][] sections,int base,int cap){
            for(int band=0;band<sections.length-1;band++){
                for(int j=0;j<8;j++){
                    int k=(j+1)%8;
                    // Dark underside and cool raised texture with brighter diagonal bevel faces.
                    int tile=spectral!=0?spectral:(band==0?base:j%2==0?cap:base);
                    panel(pawVertex(p,pitch,sections[band][j]),pawVertex(p,pitch,sections[band+1][j]),
                        pawVertex(p,pitch,sections[band+1][k]),pawVertex(p,pitch,sections[band][k]),tile,fade);
                }
            }
            for(int band:new int[]{0,sections.length-1}){
                var ring=sections[band];
                Vec3 center=Vec3.ZERO;
                for(var v:ring)center=center.add(v.scale(.125));
                var c=pawVertex(p,pitch,center);
                for(int j=0;j<8;j++){
                    var a=pawVertex(p,pitch,ring[j]);var b=pawVertex(p,pitch,ring[(j+1)%8]);
                    if(band==0)panel(c,a,b,b,spectral!=0?spectral:0,fade);
                    else panel(c,b,a,a,spectral!=0?spectral:cap,fade);
                }
            }
        }
        void sculptPaw(Vec3 paw,double pitch){
            pawVolume(paw,pitch,new Vec3[][]{
                toeRing(0,-.39,.68,-.69,.73,.23),toeRing(0,-.19,.80,-.76,.84,.30),
                toeRing(0,.19,.75,-.59,.72,.26),toeRing(0,.37,.57,-.48,.55,.24)},1,2);
            for(int digit=0;digit<4;digit++){
                double x=(digit-1.5)*.42;boolean outer=digit==0||digit==3;
                double end=outer?1.31:1.44;
                pawVolume(paw,pitch,new Vec3[][]{
                    toeRing(x,-.37,.18,.53,end-.08,.065),toeRing(x*1.035,-.15,.20,.49,end,.10),
                    toeRing(x,.15,.16,.60,end-.16,.09)},1,2);
                // Angular keratin claws; broader base and sharp oblique tip.
                var a=new Vec3(x-.105,-.11,end-.14);var b=new Vec3(x+.105,-.11,end-.14);
                var c=new Vec3(x-.092,-.28,end-.10);var d=new Vec3(x+.092,-.28,end-.10);
                var tip=new Vec3(x*1.04,-.35,end+.34);
                Vec3 A=pawVertex(paw,pitch,a),B=pawVertex(paw,pitch,b),C=pawVertex(paw,pitch,c),D=pawVertex(paw,pitch,d),T=pawVertex(paw,pitch,tip);
                int k=spectral!=0?spectral:5,edge=spectral!=0?spectral:3;
                panel(A,B,T,T,edge,fade);panel(B,D,T,T,k,fade);
                panel(D,C,T,T,k,fade);panel(C,A,T,T,k,fade);
                panel(A,C,D,B,k,fade);
            }
        }
        void face(Motion r){
            double nod=-r.roar*.49+.12*r.reach;
            joint("head",r.head,nod,0,0);
            joint("upper_jaw",r.head,nod,0,0);
            joint("lower_jaw",r.head.add(new Vec3(0,-.7,1).xRot((float)-nod)),nod+r.open*.69,0,0);
            for(int s:new int[]{-1,1})joint(s<0?"ear_left":"ear_right",r.head.add(1.24*s,1.25,-.75),-.1-.36*r.coil,.22*sin(r.clock*.16+s),-s*(.16+r.reach*.64));
        }
        void tuft(Vec3 from,Vec3 end,Vec3 across,double width,double height,int tile){
            var dir=end.subtract(from).normalize();
            var side=across.subtract(dir.scale(across.dot(dir))).normalize();
            if(side.lengthSqr()<.01)side=new Vec3(0,1,0);
            var normal=dir.cross(side).normalize();
            var l=local(from.add(side.scale(width*.5))); var rr=local(from.subtract(side.scale(width*.5)));
            var ridge=local(from.lerp(end,.26).add(normal.scale(height)));
            var midL=local(from.lerp(end,.61).add(side.scale(width*.31)));
            var midR=local(from.lerp(end,.61).subtract(side.scale(width*.31)));
            var tip=local(end);var keel=local(from.lerp(end,.56).add(normal.scale(height*.37)));
            int base=spectral==0?tile:spectral,light=spectral==0?min(4,tile+1):spectral;
            panel(l,ridge,keel,midL,light,fade);
            panel(ridge,rr,midR,keel,base,fade);
            panel(midL,keel,tip,tip,light,fade);
            panel(keel,midR,tip,tip,base,fade);
            panel(rr,l,midL,midR,base,fade);
            panel(midR,midL,tip,tip,base,fade);
        }
        void sculptRuff(Motion r){
            var axis=r.head.subtract(r.shoulder).normalize();
            var down=new Vec3(0,-1,0);
            for(int sign:new int[]{-1,1}){
                for(int tier=0;tier<3;tier++){
                    int count=quality==0||spectral!=0?3:4;
                    for(int q=0;q<count;q++){
                        double t=.24+q*.15+tier*.035, yy=1.64-tier*.89;
                        var p=r.shoulder.lerp(r.head,t).add(sign*(2.30-tier*.04),yy,-.1);
                        double sweep=1.27-tier*.11+q*.13;
                        var tip=p.subtract(axis.scale(sweep)).add(sign*(.51+.08*tier),-.62-.13*tier,0);
                        tuft(p,tip,new Vec3(0,1,-.25),.98-.09*tier,.38+.04*tier,tier==0?2:1);
                    }
                }
            }
            // Chest bib: layered downward fur covers the exposed faceted throat.
            // It follows the neck axis, not the world Y axis when the head crouches.
            var forward=axis.cross(new Vec3(1,0,0)).normalize().scale(-1);
            for(int tier=0;tier<4;tier++){
                double t=.13+tier*.18;
                var center=r.shoulder.lerp(r.head,t).add(forward.scale(2.50-.24*tier));
                int count=tier==0?2:3;
                for(int j=0;j<count;j++){
                    double x=(j-(count-1)*.5)*(.78+.05*tier);
                    var p=center.add(x,0,0);
                    var tip=p.subtract(axis.scale(.92+.09*tier)).add(forward.scale(.41)).add(x*.12,-.37,0);
                    tuft(p,tip,new Vec3(1,0,0),1.00-.09*tier,.37,tier>1?2:1);
                }
            }
            // Dorsal mane apex, lower and tapered toward the back rather than a row of bars.
            for(int q=0;q<5;q++){
                var p=r.shoulder.lerp(r.head,.08+q*.18).add(0,2.05-.10*q,0);
                tuft(p,p.subtract(axis.scale(1.33)).add(0,.30,-.25),new Vec3(1,0,0),1.38-.11*q,.37,2);
            }
        }
        // Fit binding bands directly to the deforming body cross-section. A
        // fixed larger ring floats; a smaller one disappears into the fur.
        void binding(Motion r,int index,Vec3 center,Vec3 tangent,double width,double height){
            var axis=tangent.normalize();var across=new Vec3(1,0,0);
            var up=axis.cross(across).normalize();across=up.cross(axis).normalize();
            int count=quality==0?6:10;
            double extent=index==2?.18:.26,outer=.18;
            int tile=index==0?0:index==1?10:11;
            var forward=axis.scale(extent);
            for(int i=0;i<count;i++){
                double a=i*2*PI/count,b=(i+1)*2*PI/count;
                var l=center.add(across.scale((width+outer)*cos(a)*bellyWidth(a))).add(up.scale((height+outer)*sin(a)*(1-.06*max(0,-sin(a)))));
                var m=center.add(across.scale((width+outer)*cos(b)*bellyWidth(b))).add(up.scale((height+outer)*sin(b)*(1-.06*max(0,-sin(b)))));
                var li=center.add(across.scale((width-.035)*cos(a)*bellyWidth(a))).add(up.scale((height-.035)*sin(a)*(1-.06*max(0,-sin(a)))));
                var mi=center.add(across.scale((width-.035)*cos(b)*bellyWidth(b))).add(up.scale((height-.035)*sin(b)*(1-.06*max(0,-sin(b)))));
                panel(local(l.add(forward)),local(m.add(forward)),local(m.subtract(forward)),local(l.subtract(forward)),
                    index==2?(i%3==0?12:11):tile,fade);
                panel(local(li.add(forward)),local(mi.add(forward)),local(m.add(forward)),local(l.add(forward)),index==2?12:tile,fade);
                panel(local(l.subtract(forward)),local(m.subtract(forward)),local(mi.subtract(forward)),local(li.subtract(forward)),index==2?12:tile,fade);
                // One bright oath mark centred on each bronze segment, not disconnected decoration.
                if(index>0&&i%2==0){
                    var mid=l.lerp(m,.5).add(l.lerp(m,.5).subtract(center).normalize().scale(.015));
                    var side=m.subtract(l).normalize().scale(.15);
                    var edge=axis.scale(.08);
                    panel(local(mid.add(side).add(edge)),local(mid.subtract(side).add(edge)),
                          local(mid.subtract(side).subtract(edge)),local(mid.add(side).subtract(edge)),12,fade);
                }
            }
            if(index<2){
                double sign=index==0?1:-1;
                for(int j=0;j<3;j++){
                    var point=center.add(across.scale(sign*(width+.22+.12*sin(j+r.clock*.13))))
                        .add(0,-.65-j*.77,0).subtract(axis.scale(.19*j));
                    var x=(j%2==0?across:axis).scale(.28);
                    var y=new Vec3(0,.39,0);
                    Vec3[] loop={point.add(x).add(y),point.subtract(x).add(y),point.subtract(x).subtract(y),point.add(x).subtract(y)};
                    for(int k=0;k<4;k++){
                        var a0=loop[k];var b0=loop[(k+1)%4];
                        var a1=a0.lerp(point,.28);var b1=b0.lerp(point,.28);
                        panel(local(a0),local(b0),local(b1),local(a1),tile,fade);
                        panel(local(a1),local(b1),local(b0),local(a0),tile,fade);
                    }
                }
            }
        }
        // A single anatomically shaped thorax/neck coat. The ventral profile
        // narrows to a soft sternum (not a rectangular chest plate), both
        // shoulders merge into this same skin, no solid cuboid overlay.
        double bellyWidth(double a){return sin(a)<0?1.0-.23*abs(sin(a)):1.0;}
        void bodyCoat(Vec3[] path,double[] wide,double[] deep){
            int n=quality==0||spectral!=0?6:10;
            Vec3[] prev=null;Vec3 right=new Vec3(1,0,0);
            for(int i=0;i<path.length;i++){
                var direction=path[min(path.length-1,i+1)].subtract(path[max(0,i-1)]).normalize();
                var up=direction.cross(right).normalize();if(up.lengthSqr()<.01)up=direction.cross(new Vec3(0,0,1)).normalize();
                right=up.cross(direction).normalize();Vec3[] ring=new Vec3[n];
                for(int j=0;j<n;j++){
                    double a=2*PI*j/n,under=max(0,-sin(a));
                    // A narrowing ribcage below the upper muscular shoulder,
                    // sternum is gently deeper in the center, not a square slab.
                    ring[j]=local(path[i].add(right.scale(wide[i]*cos(a)*bellyWidth(a)))
                       .add(up.scale(deep[i]*sin(a)*(1-.06*under))));
                }
                if(prev!=null)for(int j=0;j<n;j++){
                    int k=(j+1)%n;double y=sin((j+.5)*2*PI/n);
                    int mat=spectral!=0?spectral:y<-.5?0:y>.45?2:1;
                    panel(prev[j],prev[k],ring[k],ring[j],mat,fade);
                }
                prev=ring;
            }
        }
        void bodyScars(Motion r,Vec3[] centers,double[] widths){
            if(spectral!=0||r.phase==1)return;
            // Small embedded fractured divine seals follow the actual body
            // section rather than the old static cubes.
            for(int i=0;i<centers.length;i++)for(int side:new int[]{-1,1}){
                var p=centers[i].add(side*(widths[i]+.035),.24,.03);
                var q=p.add(0,.28,.23);var b=p.add(0,-.29,-.13);
                ribbon(local(q),local(p),new Vec3(.015*side,0,.09).yRot((float)turn),9,.86*fade);
                ribbon(local(p),local(b),new Vec3(.015*side,0,.075).yRot((float)turn),r.phase==3?14:9,.82*fade);
            }
        }
        void animal(Motion r,Vec3 origin,double yaw,double sz,int tint,double alpha){
            root=origin;scale=sz;turn=yaw;spectral=tint;fade=alpha;phase=r.phase;
            double u=r.clock,step=sin(r.gait*PI*2),flex=clamp(r.speed,0.,1.);
            Vec3 loin=r.hip.lerp(r.shoulder,.32).add(.25*step*flex,.34,0);
            Vec3 ribs=r.hip.lerp(r.shoulder,.65).add(.16*step*flex,.09,0);
            Vec3 nape=r.shoulder.lerp(r.head,.36),ruff=r.shoulder.lerp(r.head,.73);
            var throat=r.shoulder.lerp(r.head,.18).add(0,.03,0);
            bodyCoat(new Vec3[]{r.hip.add(0,.14,-1.74),r.hip,loin,ribs,r.shoulder,throat,nape,ruff,r.head},
                new double[]{.78,2.25,1.83,2.47,2.76,2.72,2.60,2.02,1.66},
                new double[]{.91,2.30,1.89,2.62,2.94,2.82,2.74,2.13,1.65});
            bodyScars(r,new Vec3[]{r.hip,loin,ribs},new double[]{2.25,1.83,2.47});
            // Recover the original layered, intimidating ruff, now anchored
            // by three subtly articulated mantle layers on the bent neck.
            // The dynamic ventral chest skin and IK remain untouched.
            sculptRuff(r);
            double neck=-atan2(r.head.y-r.shoulder.y,r.head.z-r.shoulder.z);
            var mantle=nape.add(0,.20,-.43);
            double breath=.034*sin(u*.25);
            joint("mane_upper",mantle.add(0,.06,0),.76*(neck+.47)+breath,.045*step*flex,.025*sin(u*.19));
            joint("mane",mantle,.70*(neck+.47)+breath*.65,.05*step*flex,.025*sin(u*.19-.35));
            joint("mane_lower",mantle.add(0,-.07,0),.63*(neck+.47)+breath*.35,.045*step*flex,.024*sin(u*.19-.72));
            // A few deep swept guard-hair wedges carry the original dramatic
            // shoulder/back volume into the new continuous torso.
            if(quality>0||spectral==0){
                for(int sign:new int[]{-1,1})for(int q=0;q<3;q++){
                    var c=r.hip.lerp(r.shoulder,.25+q*.25);
                    var hair=c.add(sign*(1.91+.19*q),.55+.17*q,.42);
                    var tip=hair.add(sign*.44,-.32,-1.22-.10*q);
                    tuft(hair,tip,new Vec3(0,1,0),1.03+.05*q,.37,q==2?2:1);
                }
            }
            face(r);
            Vec3 tail=r.hip.add(0,.22,-1.15);
            Vec3[] brush=new Vec3[7];
            for(int j=0;j<6;j++){
                double ang=.19*sin(u*.105-j*.48)+.24*step*flex;
                double lift=clamp(-.57+.23*flex+.09*sin(u*.16-j*.48)+j*.055+r.fall*.63-.21*r.pounceLaunch()+.18*r.pounceReach(),-.79,.38);
                brush[j]=tail;joint("tail"+j,tail,lift,ang,0);tail=tail.add(-sin(ang)*cos(lift)*1.15,sin(lift)*1.15,-cos(ang)*cos(lift)*1.15);
            }
            brush[6]=tail;
            hide(brush,new double[]{.81,.91,1.03,1.1,.94,.69,.16},new double[]{.89,1.01,1.11,1.18,1.02,.71,.14},1,1,1,2,2,3);
            for(int i=0;i<4;i++){
                var pose=r.leg(i,tint==0?feet[i]:r.paw(i));
                limb(r,i,pose.hip(),pose.knee(),pose.hock(),pose.paw());
            }
            if(tint==0){
                if(phase==1||r.move==SHATTER&&r.t<61){
                    binding(r,0,nape,ruff.subtract(r.shoulder),2.60,2.74);
                    binding(r,1,r.shoulder,nape.subtract(ribs),2.76,2.94);
                }
                if(phase<3||r.move==UNBIND&&r.t<84||r.move==FALL)
                    binding(r,2,ribs,r.shoulder.subtract(loin),2.47,2.62);
            }
        }
        void shard(Vec3 p,int k,double w,double h,double d,double alpha,double ang){
            for(int j=0;j<8;j++){
                double x=((j&1)-.5)*w,z=((j>>2)-.5)*d;
                pts[j].set((float)(p.x+x*cos(ang)+z*sin(ang)),(float)(p.y+((j>>1&1)-.5)*h),(float)(p.z+z*cos(ang)-x*sin(ang)));
            }
            cube(k,alpha);
        }
        // Ribbons use only vertex geometry. Their endpoints are pose samples
        // from the same timeline used for the swept server damage checks.
        void ribbon(Vec3 p,Vec3 q,Vec3 offset,int tile,double alpha){
            Vec3 r=q.add(offset),s=p.add(offset);
            panel(p,q,r,s,tile,alpha);
            panel(s,r,q,p,tile,alpha);
        }
        void streak(Vec3 p,Vec3 q,double width,int tile,double opacity){
            if(quality>0){
                ribbon(p.add(0,-width*1.65,0),q.add(0,-width*1.65,0),new Vec3(0,3.6*width,0),4,.75*opacity);
                ribbon(p.add(0,-width*.68,0),q.add(0,-width*.68,0),new Vec3(0,1.8*width,0),tile,.70*opacity);
            }
            ribbon(p.add(0,-width*.21,0),q.add(0,-width*.21,0),new Vec3(0,width*.96,0),tile,.97*opacity);
            ribbon(p,q,q.subtract(p).cross(new Vec3(0,1,0)).normalize().scale(width*.64),12,.71*opacity);
        }
        void slashes(Motion r){
            int which=r.move==RENDING_CLAWS? (r.t<31?0:1):-1;
            double d=r.t-r.move.nextImpact(r.t);
            if(d< -12||d>7)return;
            int samples=quality==0?6:10;
            Vec3[] last=new Vec3[which<0?2:3];
            for(int j=0;j<=samples;j++){
                double age=j*7./samples;
                var old=new Motion(r.move,r.t-age,r.phase,r.yaw,r.gait-r.speed*age/8,r.speed,r.clock-age,r.direction);
                double visible=(1-j/(double)(samples+1))*pulse(d+1,11);
                for(int k=0;k<last.length;k++){
                    var end=which<0?old.jaw.add((k*2-1)*1.23,.51,.65):old.paw(which).add(.46*(k-1),-.04,1.76);
                    end=end.add(0,0,-r.speed*age/r.size);
                    var p=r.world(end,Vec3.ZERO);
                    if(j>0)streak(last[k],p,(which<0?1.05:.72)*(1-.47*j/samples),r.phase==3||which>=0?14:7,visible);
                    if(quality>0&&j%3==1&&d>=-1){
                        var fleck=p.add(p.subtract(r.world(r.head,Vec3.ZERO)).normalize().scale(.25+.14*j));
                        shard(fleck,j%2==0?12:(r.phase==3?14:7),.15,.20,.37,.73*visible,r.yaw);
                    }
                    last[k]=p;
                }
            }
        }
        // Three expanding, curved claw blades; their principal sweep is the
        // same 7.8-block-radius forward crescent checked on the server.
        void clawBlades(Motion r,double d){
            if(d< -8||d>8||r.t>50)return;
            double life=pulse(d,9),swing=ease((d+8)/12.);
            double direction=r.t<31?-1:1,rad=clawRadius(r.size);
            Vec3 center=clawCenter(r).multiply(1,0,1);
            int n=quality==0?8:14;
            for(int lane=0;lane<3;lane++){
                Vec3 prev=null;double prevW=0;
                for(int i=0;i<=n;i++){
                    double f=i/(double)n,span=clawHalfAngle()*2;
                    double a=r.yaw+direction*(-clawHalfAngle()+span*f);
                    double radius=rad+(lane-1)*.55*r.size;
                    double height=(.42+3.5*sin(PI*f)+.65*lane)*r.size;
                    Vec3 q=center.add(polar(a,radius)).add(0,height,0);
                    double width=(.24+1.20*sin(PI*f))*r.size;
                    double visible=life*ease((swing-f+.23)/.28);
                    if(prev!=null&&visible>.01){
                        Vec3 p=prev;
                        ribbon(p.add(0,-prevW*1.5,0),q.add(0,-width*1.5,0),new Vec3(0,2.8*width,0),4,visible*.80);
                        panel(p.add(0,-prevW*.46,0),q.add(0,-width*.46,0),q.add(0,width*.45,0),p.add(0,prevW*.45,0),14,visible*.88);
                        ribbon(p.add(0,width*.30,0),q.add(0,width*.30,0),new Vec3(0,width*.17,0),12,visible*.97);
                        if(quality>0&&i%4==0)shard(q.add(polar(a,.52)),12,.17,.30,.38,visible*.72,a);
                    }
                    prev=q;prevW=width;
                }
            }
        }
        // Fang impacts originate from the real moving jaw, never from a
        // separate spectral head. Short curved pressure wakes and embers.
        void biteWake(Motion r,double d){
            if(d< -5||d>8)return;
            Vec3 jaw=r.world(r.jaw,Vec3.ZERO);
            double life=pulse(d-1,8),f=ease((d+5)/8.);
            int n=quality==0?6:10;
            for(int sign:new int[]{-1,1}){
                Vec3 old=null;
                for(int j=0;j<=n;j++){
                    double u=j/(double)n;
                    double angle=r.yaw+sign*(.27+u*1.20);
                    Vec3 q=jaw.add(polar(angle, (1.15+2.25*f)*r.size)).add(0,(.45+1.35*sin(PI*u))*r.size,0);
                    if(old!=null)streak(old,q,(.72+.37*sin(PI*u))*r.size,r.phase==3?14:7,life*(1-.44*u));
                    old=q;
                }
            }
            if(d>=0&&quality>0)for(int j=0;j<9;j++){
                double a=r.yaw+(j-4)*.25;
                Vec3 at=jaw.add(polar(a,(.5+d*.29)*r.size)).add(0,.25+d*.16,0);
                shard(at,j%3==0?12:14,.23,.28,.46,life*.80,a);
            }
        }
        void breathPulse(Motion r,double d){
            if(d< -5||d>25)return;
            Vec3 throat=r.world(r.jaw,Vec3.ZERO);
            int n=quality==0?9:17;
            double life=1-ease((d-16)/10);
            for(int wave=0;wave<3;wave++){
                double age=d-wave*5;if(age<0||age>18)continue;
                double rad=2.2+age*1.12;
                Vec3 last=null;
                for(int j=0;j<=n;j++){
                    double a=r.yaw-1.14+j*2.28/n;
                    Vec3 at=throat.add(polar(a,rad)).add(0,-.16*age+.26*sin(j*.8),0);
                    if(last!=null){
                        Vec3 h=new Vec3(0,1.5+.08*age,0);
                        ribbon(last,at,h,13,.24*life*(1-age/19));
                        ribbon(last.add(0,h.y*.61,0),at.add(0,h.y*.61,0),new Vec3(0,.19,0),15,.82*life*(1-age/19));
                    }
                    last=at;
                }
            }
        }
        void rubble(Vec3 center,double rad,int tile,double life){
            if(life<0||life>1||rad<.4)return;
            int count=30+quality*15;
            Vec3 last=null;
            for(int j=0;j<count;j++){
                double a=PI*2*j/count,h=sin(PI*life);
                Vec3 at=center.add(polar(a,rad+.4*sin(7*a))).add(0,.12+.22*h,0);
                if(last!=null&&j%9!=0){
                    ribbon(last,at,polar(a,-min(rad*.35,1.27+.38*sin(8*a))).add(0,.48*h,0),tile,.54*(1-life));
                    ribbon(last,at,new Vec3(0,.19+h*.4,0),tile==15?15:12,.63*(1-life));
                }
                last=at;
                if(j%3==0){
                    double f=abs(sin(j*4.91+.6));
                    shard(at.add(polar(a,(f-.5)*3)).add(0,h*(1+f*2),0),j%2==0?2:tile,.18+.38*f,.23+f*.35,.28,.93*(1-life),a+life*4);
                }
            }
        }
        // A forged chain is actual hollow, beveled links, alternating planes.
        // No wolf silhouettes, borrowed celestial projectiles, or proxy mobs.
        void link(Vec3 c,Vec3 direction,double size,boolean twist,int metal,int rim,double opacity){
            if(opacity<.01)return;
            Vec3 u=direction.normalize();if(u.lengthSqr()<.01)u=new Vec3(0,0,1);
            Vec3 v=u.cross(new Vec3(0,1,0)).normalize();
            if(v.lengthSqr()<.01)v=new Vec3(1,0,0);
            if(twist)v=u.cross(v).normalize();
            Vec3 n=u.cross(v).normalize().scale(size*.13);
            int steps=quality==0?6:8;
            for(int j=0;j<steps;j++){
                double a=2*PI*j/steps,b=2*PI*(j+1)/steps;
                Vec3 x=c.add(u.scale(size*.70*cos(a))).add(v.scale(size*.43*sin(a)));
                Vec3 y=c.add(u.scale(size*.70*cos(b))).add(v.scale(size*.43*sin(b)));
                Vec3 ix=c.lerp(x,.59),iy=c.lerp(y,.59);
                panel(x.add(n),y.add(n),iy.add(n),ix.add(n),rim,opacity);
                if(j%2==0){
                    Vec3 x2=x.lerp(ix,.25).add(n.scale(1.06)),y2=y.lerp(iy,.25).add(n.scale(1.06));
                    panel(x2,y2,y2.lerp(iy.add(n),.24),x2.lerp(ix.add(n),.24),12,.88*opacity);
                }
                panel(ix.subtract(n),iy.subtract(n),y.subtract(n),x.subtract(n),metal,opacity);
                panel(x.subtract(n),y.subtract(n),y.add(n),x.add(n),metal,opacity);
                panel(ix.add(n),iy.add(n),iy.subtract(n),ix.subtract(n),metal,opacity);
            }
        }
        void chainSpan(Vec3 a,Vec3 b,double sag,double width,int material,int rim,double opacity){
            double distance=a.distanceTo(b);int count=(int)clamp(distance/(width*(quality==0?1.50:1.10)),2,quality==0?15:28);
            for(int j=0;j<count;j++){
                double f=(j+.5)/count;
                Vec3 c=a.lerp(b,f).add(0,-sag*sin(PI*f),0);
                Vec3 d=b.subtract(a).add(0,-sag*PI*cos(PI*f),0);
                link(c,d,width,j%2==0,material,rim,opacity);
            }
        }
        // Sharp broken basalt wedges with a luminous inner fracture. Each
        // peak is a closed solid, not a particle card or a flat texture.
        void fangRock(Vec3 foot,double angle,double height,double wide,int rock,int glow,double opacity){
            if(height<.025||opacity<.015)return;
            Vec3 along=polar(angle,wide*.70),across=polar(angle+PI/2,wide*.52);
            Vec3 a=foot.add(along),b=foot.add(across),c=foot.subtract(along),d=foot.subtract(across);
            Vec3 tip=foot.add(along.scale(.58)).add(0,height,0);
            panel(a,b,tip,tip,rock,opacity);
            panel(b,c,tip,tip,rock,opacity);
            panel(c,d,tip,tip,glow,opacity*.87);
            panel(d,a,tip,tip,rock,opacity);
            Vec3 edge=b.lerp(c,.45);
            panel(edge.add(0,.05,0),edge.lerp(tip,.70).add(across.scale(.06)),tip,tip,glow,.95*opacity);
        }
        void rivenSpire(Vec3 foot,double yaw,double h,double width,int hot,double alpha){
            if(h<.12||alpha<.01)return;
            int n=quality==0?5:6;
            Vec3[][] ring=new Vec3[3][n];
            double[] height={.05,h*.50,h*.79};
            double[] radii={width*.57,width*.43,width*.22};
            for(int k=0;k<3;k++)for(int j=0;j<n;j++){
                double a=yaw+j*2*PI/n+.08*k;
                double r=radii[k]*(.83+.23*abs(sin(j*3.67+yaw)));
                ring[k][j]=foot.add(polar(a,r)).add(polar(yaw,h*k*.07)).add(0,height[k]+(k==0?0:.10*h*sin(j*3.1)),0);
            }
            Vec3 top=foot.add(polar(yaw,h*.22)).add(0,h,0);
            for(int j=0;j<n;j++){
                int k=(j+1)%n;
                panel(ring[0][j],ring[0][k],ring[1][k],ring[1][j],j%2==0?2:3,alpha);
                panel(ring[1][j],ring[1][k],ring[2][k],ring[2][j],j%2==0?1:2,alpha);
                panel(ring[2][j],ring[2][k],top,top,2,alpha);
                if(j%2==0){
                    Vec3 l=ring[0][j].lerp(ring[0][k],.54).add(0,.025,0);
                    Vec3 q=ring[1][j].lerp(ring[1][k],.43);
                    Vec3 r=ring[2][j].lerp(ring[2][k],.57);
                    Vec3 side=ring[0][k].subtract(ring[0][j]).normalize();
                    ribbon(l,q,side.scale(.17*width),hot,.92*alpha);
                    ribbon(q,r,side.scale(.10*width),12,.93*alpha);
                }
            }
            if(quality>0){
                for(int j=0;j<3;j++){
                    Vec3 g=foot.add(polar(yaw+j*2*PI/3,width*.7)).add(0,h*.36,0);
                    shard(g,j==0?12:14,.065*width,.09*h,.065*width,.72*alpha,yaw+j);
                }
            }
        }
        void glowFootprint(Vec3 a,Vec3 b,Vec3 lateral,double w,double alpha){
            // Ground shadow gives contrast in ordinary daytime lighting.
            panel(a.subtract(lateral.scale(w*1.22)),b.subtract(lateral.scale(w*1.22)),
                  b.add(lateral.scale(w*1.22)),a.add(lateral.scale(w*1.22)),5,.56*alpha);
            panel(a.subtract(lateral.scale(w*.96)).add(0,.015,0),b.subtract(lateral.scale(w*.96)).add(0,.015,0),
                  b.add(lateral.scale(w*.96)).add(0,.015,0),a.add(lateral.scale(w*.96)).add(0,.015,0),4,.86*alpha);
            ribbon(a.add(0,.025,0),b.add(0,.025,0),lateral.scale(w*.22),14,.93*alpha);
            ribbon(a.add(0,.035,0),b.add(0,.035,0),lateral.scale(w*.075),12,.92*alpha);
        }
        // A radial impact shatters the floor in directional fans. The height
        // is limited and timed with the physical shockwave damage radius.
        void impactFurrows(Vec3 center,double radius,int dark,int hot,double f,double heft){
            if(f<0||f>1||radius<.15)return;
            int n=quality==0?18:quality==1?30:42;
            double impulse=sin(PI*unit(f*1.40)),life=1-f;
            for(int j=0;j<n;j++){
                double a=j*2*PI/n+.08*sin(j*4.2);
                Vec3 direction=polar(a,1),across=polar(a+PI/2,1);
                double fr=radius*(.96+.035*cos(j*3.1));
                Vec3 p=center.add(direction.scale(fr)).add(0,.12,0);
                Vec3 q=p.subtract(direction.scale(1.4+2.0*heft));
                Vec3 rr=p.add(direction.scale(1.1+1.6*heft));
                double h=(.24+.82*abs(sin(j*4.3)))*impulse*heft;
                panel(q.subtract(across.scale(.16)),p.subtract(across.scale(.42)),rr.add(0,.14,0),p.add(across.scale(.42)),hot,.8*life);
                glowFootprint(q.add(0,.03,0),rr.add(0,.03,0),across,.65+.35*heft,life*.78);
                if(j%3==0)rivenSpire(p.add(0,.06,0),a,.45+h*1.75,1.28+.84*heft,hot,life);
                else fangRock(p.add(0,.06,0),a,.22+h,1.05+.8*heft,dark,hot,life);
                if(quality>0&&j%3==0){
                    shard(p.add(0,impulse*(1.1+j%4)*heft,0),j%2==0?dark:hot,.37,.48,.64,life,a+f*4);
                    fangRock(q,a+PI/4,.32+h*.55,.75,dark,hot,life*.74);
                }
            }
        }
        void chainCage(Motion r,Vec3 aim){
            double t=r.t,close=ease((t-20)/19.),exit=ease((t-49)/21.);
            double rad=13-8*close+7*exit;
            for(int j=0;j<5;j++){
                double a=j*2*PI/5;
                Vec3 anchor=aim.add(polar(a,13)),hook=aim.add(polar(a,rad)).add(0,1.1+4.8*sin(PI*close),0);
                rivenSpire(anchor,a+PI,3.5+1.7*close,3.0,r.phase==3?14:7,.94*(1-exit));
                glowFootprint(anchor.add(polar(a,-2.5)).add(0,.08,0),anchor.add(polar(a,1.7)).add(0,.08,0),polar(a+PI/2,1),1.6,.76*(1-exit));
                Vec3 next=aim.add(polar(a+2*PI/5,rad)).add(0,hook.y-aim.y,0);
                chainSpan(anchor.add(0,2.2,0),hook,.4+.6*(1-close),1.60,10,12,.94*(1-exit));
                chainSpan(hook,next,.6*(1-close),1.75,10,r.phase==3?14:12,.97*(1-exit));
                ribbon(hook.add(0,-.23,0),next.add(0,-.23,0),new Vec3(0,.46,0),4,.83*(1-exit));
            }
            if(t>=39)impactFurrows(aim,5.0+3.0*unit((t-39)/10),2,12,(t-39)/22.,.85);
        }
        void frostWall(Vec3 center,double radius,double life,double clock){
            if(life<0||life>1||radius<.1)return;
            int n=quality==0?21:quality==1?34:46;
            double f=1-life;
            for(int j=0;j<n;j++){
                double a=2*PI*j/n,b=2*PI*(j+1)/n;
                double h=f*(1.5+1.2*abs(sin(j*2.36+clock*.10)));
                Vec3 p=center.add(polar(a,radius)).add(0,.15,0);
                Vec3 q=center.add(polar(b,radius)).add(0,.15,0);
                Vec3 p2=p.subtract(polar(a,1.15)).add(0,h,0),q2=q.subtract(polar(b,1.15)).add(0,h*.85,0);
                panel(p,q,q2,p2,15,.55*f);
                panel(p2,q2,q,p,13,.42*f);
                if(j%3==0)fangRock(p,a,h*1.3,.8,13,15,.82*f);
                if(quality>0&&j%2==1)shard(p2.add(polar(a,.4)),15,.12,.8,.19,.42*f,a);
            }
        }
        void patternFx(Motion r,Vec3 aim){
            Move m=r.move;double t=r.t;
            Vec3 center=m==RAVENOUS_TRENCH?Vec3.ZERO:aim;
            for(int i=0;i<patternCount(m);i++){
                double dt=t-patternTick(m,i),duration=patternDuration(m),len=patternLength(m);
                boolean devour=m==DEVOUR_THE_NINE_REALMS;
                if(dt< -29||(!devour&&dt>duration+15)||(devour&&t>179))continue;
                double opacity=dt<0?.48+.30*ease((dt+29)/29):1-ease((dt-duration)/15);
                if(devour&&dt>duration)opacity=max(opacity,.45*(1-ease((t-165)/14)));
                int accent=m==FETTERSTORM?12:m==RAVENOUS_TRENCH?7:m==ECLIPSE_HUNGER?14:9;
                int rock=m==RAVENOUS_TRENCH?3:2;
                if(m==FETTERSTORM){
                    Vec3 a=center.add(patternPoint(m,i,r.yaw,-len/2,dt)).add(0,1.1,0);
                    Vec3 b=center.add(patternPoint(m,i,r.yaw,len/2,dt)).add(0,1.1,0);
                    if(dt<0){
                        rivenSpire(a.add(0,-1.0,0),r.yaw,3.8,2.8,7,opacity);
                        rivenSpire(b.add(0,-1.0,0),r.yaw,3.8,2.8,7,opacity);
                        if(dt>-12)chainSpan(a,b,.5,1.75,10,12,.81*opacity);
                    }else{
                        chainSpan(a,b,.32,1.95,10,dt<duration?12:11,.98*opacity);
                        Vec3 lateral=polar(patternAngle(m,i,r.yaw)+PI/2,1);
                        Vec3 groundA=a.add(0,-1.03,0),groundB=b.add(0,-1.03,0);
                        glowFootprint(groundA,groundB,lateral,patternWidth(m),opacity);
                        if(dt<duration){
                            ribbon(a.subtract(lateral.scale(2.0)),b.subtract(lateral.scale(2.0)),new Vec3(0,2.65,0),4,.63*opacity);
                            ribbon(a,b,new Vec3(0,.30,0),14,.83*opacity);
                            Vec3 throat=r.world(r.head.add(0,-1.3,-.6),Vec3.ZERO);
                            Vec3 contact=a.lerp(b,.5);
                            if(quality>0)chainSpan(throat,contact,3.4,1.32,10,7,.64*opacity);
                        }
                        int n=quality==0?8:15;
                        for(int j=0;j<n;j++){
                            Vec3 at=a.lerp(b,(j+.5)/n).add(0,-1,0);
                            if(j%3==0)rivenSpire(at,patternAngle(m,i,r.yaw)+PI/2,.85+1.2*abs(sin(j)),1.4,7,opacity*.88);
                            else fangRock(at,patternAngle(m,i,r.yaw)+PI/2,.5+.6*abs(sin(j)),.7,2,7,opacity*.72);
                        }
                    }
                    continue;
                }
                int n=quality==0?9:15;
                double front=patternFront(m,dt),w=patternWidth(m);
                double angle=patternAngle(m,i,r.yaw);
                Vec3 lateral=polar(angle+PI/2,1);
                for(int j=1;j<=n;j++){
                    double z1=len*(j-1)/n,z2=len*j/n;
                    Vec3 a=center.add(patternPoint(m,i,r.yaw,z1,dt)).add(0,.14,0);
                    Vec3 b=center.add(patternPoint(m,i,r.yaw,z2,dt)).add(0,.14,0);
                    double dist=abs((z1+z2)/2-front);
                    boolean activated=dt>=0&&(m==DEVOUR_THE_NINE_REALMS?z2>=front:z1<=front);
                    boolean crest=dt>=0&&dt<=duration&&dist<4.8;
                    // The warning is a narrow continuous fissure; the
                    // damaging front rises out of that exact marked path.
                    double rim=dt<0?.15:activated?.32:.12;
                    panel(a.subtract(lateral.scale(rim)),b.subtract(lateral.scale(rim)),
                          b.add(lateral.scale(rim)),a.add(lateral.scale(rim)),accent,opacity*(dt<0?.7:.85));
                    if(dt<0&&j%4==0){
                        fangRock(b,angle,.42,.62,rock,accent,.66*opacity);
                    }
                    if(activated&&dt>=0){
                        glowFootprint(a,b,lateral,w,opacity*(crest?.98:.50));
                        Vec3 mid=a.lerp(b,.5);
                        for(int sign:new int[]{-1,1}){
                            Vec3 edge=mid.add(lateral.scale(sign*(w*.52+.16*sin(j*3.4))));
                            double h=(crest?1.7+.7*abs(sin(j*3.1+i)):.25+.24*sin(j*2.3)*sin(j*2.3))*opacity;
                            if(m==RAGNAROK_END_OF_THE_GODS)h*=1.55;
                            if(crest&&j%2==0)rivenSpire(edge,angle+sign*.60,h*1.7,1.6+w*.40,accent,.94*opacity);
                            else fangRock(edge,angle+sign*.60,h,1.25+w*.35,rock,accent,.91*opacity);
                        }
                        if(m==RAVENOUS_TRENCH){
                            // Three sharp parallel claw cuts, low fractured
                            // ridges and pieces kicked away from the gouge.
                            for(int k=-1;k<=1;k++){
                                Vec3 q1=a.add(lateral.scale(k*w*.57)),q2=b.add(lateral.scale(k*w*.57));
                                ribbon(q1,q2,lateral.scale(.14),7,.87*opacity);
                                if(crest)ribbon(q1.add(0,.12,0),q2.add(0,.16,0),new Vec3(0,.68,0),12,.56*opacity);
                            }
                            if(crest&&quality>0){
                                for(int sign:new int[]{-1,1})shard(mid.add(lateral.scale(sign*(w+1.35))).add(0,.7+.8*abs(sin(j+t)),0),3,.58,.28,.80,.82*opacity,angle+sign*.8);
                            }
                        }else if(m==ECLIPSE_HUNGER&&crest){
                            // Eclipsed angular blackout curtains with a hot
                            // edge. The safe angular channels stay open.
                            Vec3 p=a.add(lateral.scale(-w*.82)),q=b.add(lateral.scale(w*.82));
                            double h=4.3+2.9*abs(sin(j+1.7*i));
                            Vec3 p2=p.add(new Vec3(.32,h,0)),q2=q.add(new Vec3(-.28,h*.65,0));
                            panel(p,q,q2,p2,5,.88*opacity);
                            panel(p.add(lateral.scale(-.24)),q.add(lateral.scale(.24)),q2.add(0,.44,0),p2.add(0,.42,0),4,.79*opacity);
                            ribbon(p2,q2,new Vec3(0,.32,0),14,.96*opacity);
                            ribbon(p2.add(0,.12,0),q2.add(0,.12,0),new Vec3(0,.11,0),12,.89*opacity);
                            ribbon(p,p2,lateral.scale(.10),14,.76*opacity);
                        }else if((m==DEVOUR_THE_NINE_REALMS||m==RAGNAROK_END_OF_THE_GODS)&&crest){
                            // Massive slab wedges on each broken path, with
                            // black stone top faces and gold/blood-lit faults.
                            double h=m==RAGNAROK_END_OF_THE_GODS?5.4:3.7;
                            Vec3 f1=a.subtract(lateral.scale(w*.85)),f2=a.add(lateral.scale(w*.85));
                            Vec3 f3=b.add(lateral.scale(w*1.07)).add(0,h,0),f4=b.subtract(lateral.scale(w*1.07)).add(0,h*.8,0);
                            panel(f1,f2,f3,f4,2,.94*opacity);
                            panel(f2,b.add(lateral.scale(w)),f3,f3,accent,.77*opacity);
                            panel(f4,f3,f3.add(0,-.28,0),f4.add(0,-.28,0),accent,.94*opacity);
                            if(quality>0)shard(mid.add(0,h+1.2,0),3,.95,.56,1.26,.82*opacity,angle+.8);
                        }
                        if(crest){
                            Vec3 x=a.subtract(lateral.scale(w)),y=b.subtract(lateral.scale(w)),z=b.add(lateral.scale(w)),v=a.add(lateral.scale(w));
                            panel(x,y,z,v,accent,.27*opacity);
                            if(quality>0)shard(mid.add(0,1.2+.5*sin(t*.5+j),0),accent,.28,.66,.27,.72*opacity,angle);
                        }
                    }
                }
            }
            if(m==DEVOUR_THE_NINE_REALMS&&t>=137&&t<183){
                double rise=ease((t-137)/21),collapse=ease((t-159)/8),life=1-ease((t-166)/17);
                for(int j=0;j<9;j++){
                    double a=j*2*PI/9;
                    Vec3 at=aim.add(polar(a,20-8*rise-10*collapse));
                    // Nine separated fragments of Midgard rise and then
                    // converge. Each slab has an actual angular volume.
                    double h=(2+10*rise)*(1-.72*collapse)*life;
                    rivenSpire(at,a+PI,h,3.6+1.8*rise,14,life*.97);
                    Vec3 back=at.add(polar(a,2.6));
                    if(quality>0)rivenSpire(back,a+PI,.65*h,2.7,7,life*.90);
                    Vec3 edge=aim.add(polar(a,20-8*rise)).add(0,.16,0);
                    glowFootprint(edge,aim.add(0,.16,0),polar(a+PI/2,1),1.6,life*.91);
                    if(t>=160&&t<179){
                        double burst=ease((t-160)/19);
                        Vec3 fragment=aim.add(polar(a,3+14*burst)).add(0,9*sin(PI*burst),0);
                        shard(fragment,j%3==0?14:2,1.4,2.0,1.2,life,a+burst*4);
                    }
                }
                if(t>=161)impactFurrows(aim,13*ease((t-161)/5),2,14,(t-161)/22,2.6);
            }
        }
        // The wolf itself is always the visual source. Oath energy clings
        // to the neck, shoulders and fangs, then escapes in curved streams
        // during the important casts. No separate creature or giant head.
        void oathPressure(Motion r){
            Move m=r.move;double t=r.t;
            if(m!=FETTERSTORM&&m!=ECLIPSE_HUNGER&&m!=DEVOUR_THE_NINE_REALMS&&m!=RAGNAROK_END_OF_THE_GODS&&m!=HOWL_OF_FIMBULWINTER)return;
            double beat=switch(m){
                case FETTERSTORM->max(pulse(t-43,21),max(pulse(t-67,17),pulse(t-89,17)));
                case ECLIPSE_HUNGER->max(pulse(t-51,24),max(pulse(t-78,15),pulse(t-104,15)));
                case DEVOUR_THE_NINE_REALMS->max(.85*pulse(t-38,24),pulse(t-157,23));
                case RAGNAROK_END_OF_THE_GODS->max(pulse(t-44,27),max(.8*pulse(t-177,34),pulse(t-230,22)));
                default->pulse(t-28,24);
            };
            if(beat<.015)return;
            int tile=m==HOWL_OF_FIMBULWINTER?15:r.phase==3?14:7;
            for(int sign:new int[]{-1,1}){
                int layers=quality==0?2:3;
                for(int layer=0;layer<layers;layer++){
                    Vec3 prev=null;
                    int count=quality==0?7:12;
                    for(int i=0;i<=count;i++){
                        double f=i/(double)count;
                        Vec3 local=r.hip.lerp(r.head,f);
                        double wind=sin(PI*f)*(1.35+.48*layer);
                        local=local.add(sign*(1.45+wind+.36*sin(t*.25+f*6+layer)),.8+layer*.62+sin(PI*f)*1.5,0);
                        Vec3 q=r.world(local,Vec3.ZERO);
                        double width=(.18+.42*sin(PI*f))*(1+.20*layer);
                        if(prev!=null){
                            ribbon(prev.add(0,-width,0),q.add(0,-width,0),new Vec3(0,width*2.2,0),4,.72*beat);
                            ribbon(prev,q,new Vec3(0,width*.40,0),tile,.93*beat);
                            if(layer==0)ribbon(prev.add(0,width*.14,0),q.add(0,width*.14,0),new Vec3(0,.075,0),12,.96*beat);
                        }
                        if(quality>0&&i%4==1&&layer==0)shard(q.add(0,.40*beat,0),tile,.13,.27,.16,.70*beat,r.yaw+f);
                        prev=q;
                    }
                }
            }
        }
        void extinction(Motion r,Vec3 aim){
            double t=r.t;
            if(t<58){
                double f=ease((t-30)/28);
                for(int i=0;i<9;i++){
                    double a=i*2*PI/9;
                    Vec3 at=polar(a,5+17*f).add(0,4+5*sin(PI*f)+i%3,0);
                    link(at,polar(a+.6,1).add(0,.5,0),1.8,i%2==0,10,12,.92*(1-f));
                }
            }
            // Ragnarök's sky darkens as ancient fetters physically tear
            // outward. Falling links become the nine floor fractures.
            if(t>=137&&t<232){
                double f=ease((t-137)/63),breakage=ease((t-197)/35);
                for(int j=0;j<8;j++){
                    double a=j*PI/4+.25;
                    Vec3 anchor=aim.add(polar(a,29)).add(0,.1,0);
                    Vec3 top=aim.add(polar(a,20-10*f)).add(0,7+22*f,0);
                    Vec3 crown=aim.add(polar(a,7-3*f)).add(0,12+23*f,0);
                    rivenSpire(anchor,a,5.2+3*f,4.0,14,.94*(1-breakage));
                    if(t<199){chainSpan(anchor.add(0,3,0),top,2.1,2.2,10,12,.97);
                        chainSpan(top,crown,.8,2.03,10,14,.94);
                        ribbon(top,crown,new Vec3(0,.74,0),4,.82);}
                    else for(int k=0;k<5;k++){
                        double angle=a+.17*k;
                        Vec3 sh=top.lerp(crown,k/5.).add(polar(angle,breakage*(4+k*2))).add(0,-breakage*breakage*(5+k*3),0);
                        link(sh,polar(angle,1).add(0,breakage,0),1.55,k%2==0,10,12,.9*(1-breakage));
                    }
                }
            }
            if(t>=232&&t<=282){
                double f=unit((t-232)/50.);
                impactFurrows(aim,18*ease((t-232)/4.),2,14,(t-232)/16.,2.5);
                double upheaval=sin(PI*unit((t-232)/23.));
                if(upheaval>0)for(int j=0;j<10;j++){
                    double a=j*2*PI/10+.19;
                    Vec3 c=aim.add(polar(a,10+6*sin(j*2.7)*sin(j*2.7)));
                    rivenSpire(c,a,upheaval*(8+j%4*2),4.7,14,.96*(1-f));
                }
                if(t>=236)impactFurrows(aim,(t-232)*1.94,2,14,(t-236)/23.,1.9);
                for(int j=0;j<(quality==0?18:32);j++){
                    double a=j*2.4;
                    Vec3 at=aim.add(polar(a,4+f*(14+j%19))).add(0,sin(PI*f)*(4+j%13),0);
                    fangRock(at,a,.7+1.7*sin(PI*f),.5,2,14,1-f);
                }
            }
        }
        void drawBody(Motion r){
            animal(r,Vec3.ZERO,r.yaw,r.size,0,r.move==FALL?1-ease((r.t-72)/29):1);
        }
        void drawEffects(Motion r,Vec3 aim){
            double t=r.t;Move m=r.move;double d=t-m.nextImpact(t);
            root=Vec3.ZERO;scale=r.size;turn=r.yaw;fade=1;phase=r.phase;
            if(r.speed>1.05&&quality>0&&m!=FALL){
                for(int side:new int[]{-1,1})for(int i=1;i<7;i++){
                    Vec3 trail=r.world(r.head.add(1.45*side,.54+.04*i,2.2-.65*i),Vec3.ZERO);
                    shard(trail,r.phase==3?14:7,.21,.14,.75,(7-i)*.106,r.yaw);
                }
            }
            oathPressure(r);
            if(m.jaw()||m==RENDING_CLAWS)slashes(r);
            if(m==RENDING_CLAWS)clawBlades(r,d);
            if(m.jaw())biteWake(r,d);
            if(m==CALAMITY_POUNCE){
                if(d<0){
                    for(int i=0;i<12;i++){
                        double a=i*PI/6;
                        Vec3 at=aim.add(polar(a,7.0+4.0*ease((t-19)/32)));
                        fangRock(at,a+.25,.45+.22*sin(t*.35+i)*sin(t*.35+i),.8,2,12,.7*ease(t/10));
                    }
                    if(t>=r.move.wind&&quality>0){
                        var tail=r.world(r.hip.add(0,0,-2.0),Vec3.ZERO);
                        for(int i=0;i<4;i++)streak(tail.add(polar(r.yaw,-i*1.8)),tail.add(polar(r.yaw,-(i+1)*1.8)).add(0,.25*i,0),.35,12,.38);
                    }
                } else impactFurrows(Vec3.ZERO,1.45*d,2,12,d/13,1.5);
            }
            if(m==RIVER_OF_VAN){
                for(int i=-1;i<=1;i++)for(int j=8;j<=min(55,8+(t-31)*1.6);j++){
                    var at=stream(j,i).yRot((float)r.yaw);
                    var to=stream(j+1,i).yRot((float)r.yaw);
                    var side=new Vec3(1.64,0,0).yRot((float)r.yaw);
                    ribbon(at.subtract(side),to.subtract(side),side.scale(2),5,.93);
                    double crest=.26+.63*abs(sin(j*.45-t*.43+i*2.0));
                    Vec3 cp=at.add(0,crest,0),cq=to.add(0,crest*.82,0);
                    panel(at.subtract(side),to.subtract(side),cq,cp,10,.77);
                    panel(cp,cq,to.add(side),at.add(side),11,.79);
                    if(j%3==0&&quality>0)fangRock(cp,r.yaw,.52,.45,10,12,.47);
                    for(int s:new int[]{-1,1}){
                        Vec3 a=side.scale(s*.9).add(0,.12,0);
                        ribbon(at.add(a),to.add(a),side.scale(s*.12),12,.64+.25*sin(j*.4-t*.35));
                    }
                    if(j%5==(int)(t*.65)%5)shard(at.add(0,.18,.03),12,.15,.09,1.36,.76,r.yaw);
                }
            }
            if(m==GLEIPNIRS_WRATH)chainCage(r,aim);
            if(m==HOWL_OF_FIMBULWINTER){
                breathPulse(r,d);
                frostWall(Vec3.ZERO,d*1.4,d/48,t);
                if(d>=3&&quality>0)frostWall(Vec3.ZERO,(d-3)*1.4,d/48,t*.8);
            }
            if(m==EARTHSHATTER_RAMPAGE||m==RAGNAROK_END_OF_THE_GODS)
                impactFurrows(Vec3.ZERO,d*1.65,2,14,d/10,1.65);
            if(m.breakFree()||m==FALL)impactFurrows(Vec3.ZERO,d*.83,2,12,d/28,.86);
            if(m==RENDING_CLAWS&&t>=61)impactFurrows(Vec3.ZERO,(t-56)*1.35,2,7,(t-61)/7,.95);
            if(m==DIVINE_FLESH_REND&&d>=0&&d<27){
                Vec3 jaw=r.world(r.jaw,Vec3.ZERO);
                for(int i=0;i<4;i++){
                    Vec3 at=jaw.multiply(1,0,1).add(polar(r.yaw,-i*1.35)).add(0,.12,0);
                    if(i%2==0)fangRock(at,r.yaw,.46,.72,2,14,.62*(1-d/27));
                    if(quality>0)shard(jaw.add(polar(r.yaw,-i*.55)).add(.25*i,-.5,.1),14,.14,.36,.22,.65*(1-d/27),r.yaw);
                }
            }
            if(m==ODINS_DEMISE&&d>=0&&d<12){
                Vec3 jaw=r.world(r.jaw,Vec3.ZERO).multiply(1,0,1);
                impactFurrows(jaw,d*.45,2,14,d/12,.8);
            }
            if(m==RAGNAROK_END_OF_THE_GODS)extinction(r,aim);
            if(r.phase==3){
                double fade=m==FALL?1-ease(t/77):m==UNBIND?ease((t-47)/37):1;
                boolean activeSky=m==ECLIPSE_HUNGER||m==DEVOUR_THE_NINE_REALMS||m==RAGNAROK_END_OF_THE_GODS;
                Vec3 sun=activeSky?aim.add(polar(r.yaw,-16)).add(0,49,0):new Vec3(0,65,-72);
                Vec3 right=polar(r.yaw+PI/2,1);
                for(int j=0;j<48;j++){
                    double x=j*PI/24,y=(j+1)*PI/24;
                    Vec3 l=right.scale(cos(x)).add(0,sin(x),0),n=right.scale(cos(y)).add(0,sin(y),0);
                    Vec3 inner=sun.add(l.scale(13)),next=sun.add(n.scale(13));
                    panel(sun.add(l.scale(.03)),inner,next,sun.add(n.scale(.03)),5,fade);
                    panel(inner,sun.add(l.scale(13.8)),sun.add(n.scale(13.8)),next,12,fade);
                    panel(sun.add(l.scale(13.8)),sun.add(l.scale(15.4)),sun.add(n.scale(15.4)),sun.add(n.scale(13.8)),14,.87*fade);
                    double plume=16.2+sin(j*3+t*.17)*1.9;
                    panel(inner,sun.add(l.scale(plume+2.0)),sun.add(n.scale(17.0)),next,4,fade*.86);
                    if(j%3==0)panel(sun.add(l.scale(14.2)),sun.add(l.scale(plume+1.4)),sun.add(n.scale(15.8)),next,9,fade*.76);
                }
            }
            if(m==FALL&&t>=55){
                double f=(t-55)/47;
                for(int i=0;i<30+quality*28;i++){
                    var at=new Vec3(3*sin(2*i)+f*5,1+f*(5+i%11),11*sin(i*.36)-f*4);
                    shard(at,i%6==0?12:i%3==0?4:1,.42,.16,.8,sin(PI*f),i+f*6);
                }
            }
            patternFx(r,aim);
        }
    }
}
