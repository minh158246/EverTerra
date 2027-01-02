package abyss;
import java.util.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import com.google.gson.*;
import org.joml.Quaternionf;
import com.mojang.blaze3d.vertex.*;
import net.fabricmc.fabric.api.client.rendering.v1.ArmorRenderer;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.entity.state.*;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import org.joml.Vector3f;
import static java.lang.Math.*;

/** Native wearable skeletal wings and ephemeral root effects; no boss renderer edits. */
public final class RootGearClient {
    static final Identifier ATLAS=RootAbyss.id("textures/entity/equipment/corpsewing_atlas.png");
    public static long wingsFrames,openFrames,foldFrames,rootFrames,clawSlashFrames,fissureFrames,bindFrames,drainFrames;
    private record WingMotion(float spread,float age,float tuck){}
    private static final Map<Integer,WingMotion> OPEN=new HashMap<>();
    static final Identifier BOSS_ATLAS=RootAbyss.id("textures/entity/nidhogg.png");
    record BossWing(int side,int tile,Vector3f[] corners){}
    static final List<BossWing> BOSS_WINGS=readBossWings();

    public static void register(){
        RootGearFlightClient.register();
        ArmorRenderer.register(new Wings(),RootGear.WINGS);
        RootGearBackClient.register();
        RootGearClawClient.register();
        EntityRenderers.register(RootGear.ROOTS,RootVisual::new);
    }
    static class Wings implements ArmorRenderer {
        public void render(PoseStack pose,SubmitNodeCollector collector,ItemStack item,HumanoidRenderState state,EquipmentSlot slot,int light,HumanoidModel<HumanoidRenderState> context){
            if(slot!=EquipmentSlot.CHEST)return;
            wingsFrames++;
            int id=state instanceof AvatarRenderState a?a.id:-1;
            boolean powered=RootGearFlightClient.powered(id),diving=RootGearFlightClient.diving(id),airborne=powered||diving||state.isFallFlying;
            float goal=airborne?1:state.isCrouching?.18f:.03f;
            if(OPEN.size()>128)OPEN.clear();
            boolean boost=RootGearFlightClient.boosting(id),cruise=RootGearFlightClient.cruising(id);
            float targetTuck=diving?1:boost?.24f:state.isFallFlying?Math.max(0,Math.min(1,(state.xRot-24)/54f)):0;
            var old=OPEN.getOrDefault(id,new WingMotion(goal,state.ageInTicks,targetTuck));
            float dt=max(.001f,min(2f,state.ageInTicks-old.age));
            float ease=1-(float)exp(-dt*(airborne?.37f:.23f));
            float open=old.spread+(goal-old.spread)*ease;
            float tuck=old.tuck+(targetTuck-old.tuck)*ease;
            OPEN.put(id,new WingMotion(open,state.ageInTicks,tuck));
            if(open>.75f)openFrames++;if(open<.15f)foldFrames++;
            float flutter=(float)sin(state.ageInTicks*(boost?.54:powered?.34:.19))*(boost?.52f:powered?(cruise?.23f:.43f):(.018f+.065f*open));
            pose.pushPose();context.body.translateAndRotate(pose);pose.scale(1f/16,1f/16,1f/16);
            collector.submitCustomGeometry(pose,RenderTypes.entityTranslucent(BOSS_ATLAS),(p,v)->new Mesh(p,v,light).articulatedWings(open,flutter,tuck));
            pose.popPose();
        }
    }
    static Vector3f readVec(JsonArray a){
        return pt(a.get(0).getAsFloat(),a.get(1).getAsFloat(),a.get(2).getAsFloat());
    }
    static List<BossWing> readBossWings(){
        var wings=new ArrayList<BossWing>();
        try(var in=RootGearClient.class.getResourceAsStream("/assets/everterra_abyss/geckolib/models/nidhogg.geo.json");
            var reader=new InputStreamReader(Objects.requireNonNull(in),StandardCharsets.UTF_8)){
            var geo=JsonParser.parseReader(reader).getAsJsonObject().getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject();
            for(var element:geo.getAsJsonArray("bones")){
                var b=element.getAsJsonObject();String name=b.get("name").getAsString();
                if(!name.startsWith("wing_"))continue;
                int side=name.endsWith("left")?-1:1;
                var pivot=readVec(b.getAsJsonArray("pivot"));
                for(var cube:b.getAsJsonArray("cubes")){
                    var c=cube.getAsJsonObject();
                    var origin=readVec(c.getAsJsonArray("origin"));var size=readVec(c.getAsJsonArray("size"));
                    var base=readVec(c.getAsJsonArray("pivot"));
                    var rot=readVec(c.getAsJsonArray("rotation")).mul((float)(PI/180));
                    var q=new Quaternionf().rotationZYX(rot.z,rot.y,rot.x);
                    var uv=c.getAsJsonObject("uv").getAsJsonObject("north").getAsJsonArray("uv");
                    int tile=uv.get(0).getAsInt()/16+uv.get(1).getAsInt()/4;
                    var corners=new Vector3f[8];
                    for(int i=0;i<8;i++){
                        var p=new Vector3f(origin).add((i&1)*size.x,(i>>1&1)*size.y,(i>>2&1)*size.z)
                            .sub(base).rotate(q).add(base).sub(pivot).sub(side*22f,37f,-10f);
                        corners[i]=pt(side*p.x*.093f,p.y*.093f,-p.z*.093f);
                    }
                    wings.add(new BossWing(side,tile,corners));
                }
            }
        }catch(IOException e){throw new UncheckedIOException(e);}
        if(wings.size()!=100)throw new IllegalStateException("Nidhogg wing geometry "+wings.size());
        // The boss has a long bare root arm; on a humanoid that reads as an
        // empty gap. Retarget three tapered copies of the original inner
        // taloned rib bay along each root arm, progressively longer outward.
        // The same original membrane, aged rib and broken claw textures follow
        // the existing fold curve. No generic triangular Ender-style patch.
        var original=List.copyOf(wings);
        float[] centers={1.25f,2.95f,4.65f},length={.36f,.57f,.81f};
        for(int offset:new int[]{0,50}){
            for(int bay=0;bay<3;bay++){
                for(int index=4;index<=7;index++){
                    var part=original.get(offset+index);var points=new Vector3f[8];
                    for(int i=0;i<8;i++){
                        var p=part.corners[i];
                        float x=centers[bay]+(p.x-6.14f)*1.05f;
                        float dy=Mesh.curve(p.x,Mesh.X,Mesh.TOP_Y)-p.y;
                        float dz=p.z-Mesh.curve(p.x,Mesh.X,Mesh.TOP_Z);
                        float y=Mesh.curve(x,Mesh.X,Mesh.TOP_Y)-dy*length[bay];
                        float z=Mesh.curve(x,Mesh.X,Mesh.TOP_Z)+dz*length[bay];
                        points[i]=pt(x,y,z);
                    }
                    wings.add(new BossWing(part.side,part.tile,points));
                }
            }
        }
        if(wings.size()!=124)throw new IllegalStateException("Nidhogg proximal webbing "+wings.size());
        return List.copyOf(wings);
    }
    static class RootFrame extends EntityRenderState{float age,yaw,distance,rise;int kind;}
    static class RootVisual extends EntityRenderer<GearRootFx,RootFrame>{
        RootVisual(EntityRendererProvider.Context c){super(c);shadowRadius=0;}
        public RootFrame createRenderState(){return new RootFrame();}
        @Override protected AABB getBoundingBoxForCulling(GearRootFx e,float partial){return e.getBoundingBox().inflate(7);}
        @Override public void extractRenderState(GearRootFx e,RootFrame f,float partial){super.extractRenderState(e,f,partial);f.age=e.tickCount+partial;f.kind=e.kind();f.yaw=e.getYRot();f.distance=e.distance();f.rise=e.rise();}
        @Override public void submit(RootFrame frame,PoseStack pose,SubmitNodeCollector nodes,CameraRenderState cam){
            nodes.submitCustomGeometry(pose,RenderTypes.entityTranslucent(ATLAS),(p,v)->{
                var mesh=new Mesh(p,v,0xd000d0);if(frame.kind==12){drainFrames++;mesh.drainThreads(frame.age,frame.yaw,frame.distance,frame.rise);}
                else if(frame.kind==8){fissureFrames++;mesh.fissures(frame.age,frame.yaw);}
                else if(frame.kind>=9){bindFrames++;rootFrames++;mesh.bindRoots(frame.age,frame.kind-9,frame.yaw);}
                else if(frame.kind>=2){clawSlashFrames++;mesh.clawCuts(frame.age,frame.yaw,frame.kind-2);}
                else{rootFrames++;mesh.roots(frame.age,frame.kind,frame.yaw);}
            });
        }
    }
    static Vector3f pt(float x,float y,float z){return new Vector3f(x,y,z);}
    static Vector3f mix(Vector3f a,Vector3f b,float t){return new Vector3f(a).lerp(b,t);}
    static final class Mesh{
        final PoseStack.Pose pose;final VertexConsumer v;final int light;
        Mesh(PoseStack.Pose p,VertexConsumer v,int l){this.pose=p;this.v=v;light=l;}
        void quad(Vector3f a,Vector3f b,Vector3f c,Vector3f d,int tile,int alpha,boolean glow){
            var n=new Vector3f(b).sub(a).cross(new Vector3f(c).sub(a));
            if(n.lengthSquared()<1e-10)return;n.normalize();
            float u=(tile%4)*.25f+.002f,w=(tile/4)*.25f+.002f;
            int tint=(int)max(85,min(255,221+30*n.y-14*n.x));
            int color=(alpha<<24)|tint*0x10101;Vector3f[] q={a,b,c,d};
            for(int i=0;i<4;i++){
                var p=q[i];v.addVertex(pose,p.x,p.y,p.z).setColor(color)
                    .setUv(u+(i==1||i==2?.245f:0),w+(i>=2?.245f:0)).setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(glow?0xf000f0:light).setNormal(pose,n.x,n.y,n.z);
            }
        }
        void tri(Vector3f a,Vector3f b,Vector3f c,int tile,int alpha){quad(a,b,c,c,tile,alpha,false);quad(c,b,a,a,tile,alpha,false);}
        void box(float x,float y,float z,float w,float h,float d,int mat){
            Vector3f[] q=new Vector3f[8];for(int k=0;k<8;k++)q[k]=pt(x+((k&1)==1?w:0),y+((k&2)==2?h:0),z+((k&4)==4?d:0));
            int[][] sides={{0,4,6,2},{1,3,7,5},{0,1,5,4},{2,6,7,3},{0,2,3,1},{4,5,7,6}};
            for(var s:sides)quad(q[s[0]],q[s[1]],q[s[2]],q[s[3]],mat,255,false);
        }
        // Rectangular tapered bone/root beam with a physical cross-section.
        void beam(Vector3f a,Vector3f b,float ra,float rb,int mat,boolean glow,int alpha){
            var dir=new Vector3f(b).sub(a);if(dir.lengthSquared()<1e-6)return;dir.normalize();
            var ref=abs(dir.z)<.94?pt(0,0,1):pt(1,0,0);
            var u=new Vector3f(dir).cross(ref).normalize();
            var w=new Vector3f(dir).cross(u).normalize();
            Vector3f[] p=new Vector3f[4],q=new Vector3f[4];
            int[] us={-1,1,1,-1},ws={-1,-1,1,1};
            for(int k=0;k<4;k++){
                p[k]=new Vector3f(a).fma(ra*us[k],u).fma(ra*ws[k],w);
                q[k]=new Vector3f(b).fma(rb*us[k],u).fma(rb*ws[k],w);
            }
            for(int k=0;k<4;k++){int j=(k+1)%4;quad(p[k],p[j],q[j],q[k],mat,alpha,glow);}
            quad(p[3],p[2],p[1],p[0],mat,alpha,glow);quad(q[0],q[1],q[2],q[3],mat,alpha,glow);
        }
        // Original boss wing ribs are retargeted over a continuous, multi-joint
        // shoulder/elbow/wrist curve. Each original textured cuboid is retained.
        static final float[] X={0,4,11,18,24,27},TOP_Y={-1.7f,.45f,5.3f,6.4f,4.45f,3.1f},TOP_Z={-.2f,0,.7f,1.5f,2.1f,2.5f};
        static final float[] FX={0,5.6f,12.5f,20,27},FOLD_X={2.8f,6.95f,6.7f,7.9f,7.5f},FOLD_Y={2.3f,-1.05f,3.6f,9.5f,13.2f},FOLD_Z={3.35f,4.45f,5.8f,6.4f,7.1f};
        static float curve(float v,float[] xs,float[] ys){
            int i=0;while(i<xs.length-2&&v>xs[i+1])i++;
            float a=(v-xs[i])/(xs[i+1]-xs[i]);
            return ys[i]+(ys[i+1]-ys[i])*a;
        }
        Vector3f retarget(Vector3f p,int side,float f,float flutter,float tuck){
            float x=p.x,y=p.y,z=p.z;
            float dy=curve(x,X,TOP_Y)-y,dz=z-curve(x,X,TOP_Z);
            float fx=curve(x,FX,FOLD_X)-.32f*dy-.12f*dz;
            float fy=curve(x,FX,FOLD_Y)+.22f*dy+.18f*dz;
            float fz=curve(x,FX,FOLD_Z)+.19f*dy+.23f*dz;
            // Open is the scaled boss wing, tilted around its actual long axis.
            // The pitch correction maintains the raised arch of the boss ribs.
            float ox=2.8f+x*1.65f,oy=2.3f+(-y*.89f+z*.456f)*1.26f+max(0,dy*.32f+dz*.15f),oz=3.35f+(y*.456f+z*.89f)*1.32f;
            fx=2.8f+(fx-2.8f)*1.20f;fy=2.3f+(fy-2.3f)*1.25f+max(0,dy*.07f+dz*.025f);fz=3.35f+(fz-3.35f)*1.08f;
            // Slight dive sweep and residual tip flutter without resizing the full wing.
            float spread=f*(1-.25f*tuck);
            return pt(side*(fx+(ox-fx)*spread),fy+(oy-fy)*spread+flutter*x*.27f*spread,
                fz+(oz-fz)*spread+tuck*spread*x*.11f);
        }
        void articulatedWings(float f,float flutter,float tuck){
            // Nidhogg's actual vertebral armor adapted into a small skeletal
            // dorsal carapace. Deep sockets physically join the wing roots.
            // Each raised rib and dorsal spike has thickness, separate bevels
            // and tapered bone, not a flat overlay or solid rectangular pack.
            for(int i=0;i<5;i++){
                float y=.65f+i*1.70f;
                float width=.86f-i*.09f,depth=3.85f-i*.13f;
                var a=pt(0,y,2.05f);var b=pt(0,y+.56f,depth);
                beam(a,b,width*.72f,width,1,false,255);
                beam(b,pt(0,y+1.37f,3.1f-i*.075f),width,width*.54f,2,false,255);
                beam(b,pt(0,y-.33f,depth+.82f),width*.39f,.075f,15,false,255);
                if(i<4)beam(pt(0,y+.52f,depth+.12f),pt(0,y+.95f,depth-.13f),.16f,.055f,9,false,255);
                if(i==1||i==2)beam(pt(0,y+.48f,depth+.20f),pt(0,y+.71f,depth+.15f),.095f,.045f,10,true,240);
            }
            for(int s:new int[]{-1,1}){
                // Three paired, curved rib plates, swept out into the torso
                // then back into the articulated shoulder socket. Air gaps
                // deliberately keep the underlying player visible.
                for(int i=0;i<4;i++){
                    float y=1.4f+i*1.72f,span=3.25f-i*.38f;
                    var r=pt(s*.47f,y,3.58f-i*.12f);
                    var elbow=pt(s*span*.63f,y-.40f,3.78f-i*.12f);
                    var t=pt(s*span,y+.34f,2.51f);
                    beam(r,elbow,.45f-i*.04f,.32f-i*.035f,2,false,255);
                    beam(elbow,t,.32f-i*.035f,.115f,15,false,255);
                    beam(new Vector3f(elbow).add(0,-.17f,.19f),new Vector3f(t).add(0,-.06f,.07f),.10f,.025f,4,false,255);
                }
                var base=pt(s*2.78f,2.95f,1.80f);
                var socket=pt(s*2.90f,2.85f,3.38f);
                beam(base,socket,.83f,.66f,1,false,255);
                beam(pt(s*2.75f,1.52f,2.02f),socket,.46f,.58f,2,false,255);
                beam(pt(s*2.75f,4.32f,2.02f),socket,.42f,.50f,1,false,255);
                beam(pt(s*2.90f,2.30f,3.24f),pt(s*2.90f,3.42f,3.25f),.12f,.07f,15,false,255);
                beam(pt(s*2.76f,2.15f,3.65f),pt(s*3.1f,.90f,3.55f),.29f,.025f,4,false,255);
            }
            int[][] faces={{0,4,6,2},{1,3,7,5},{0,1,5,4},{2,6,7,3},{0,2,3,1},{4,5,7,6}};
            for(var wing:BOSS_WINGS){
                var corners=new Vector3f[8];
                for(int j=0;j<8;j++)corners[j]=retarget(wing.corners[j],wing.side,f,flutter,tuck);
                int alpha=wing.tile==14?220:255;
                for(int[] face:faces)quad(corners[face[0]],corners[face[1]],corners[face[2]],corners[face[3]],wing.tile,alpha,wing.tile>=6&&wing.tile<=10);
            }
        }
        // Three narrow gouges sweeping diagonally around the target. Each cut
        // has a dark sap ribbon and raised ivory-magenta edge, not a flat disk.
        Vector3f cutPoint(float t,int j,float yaw,int cut){
            float a=(float)(-Math.toRadians(yaw));
            int style=cut/2;float side=(cut%2==0)?1:-1;
            float x=side*((t-.5f)*1.58f+(j-1)*.15f);
            float y=(style==0?.54f-1.09f*t:style==2?-.50f+1.03f*t:.11f-.18f*t)+(j-1)*.21f+(float)sin(t*PI)*.13f;
            float z=-.18f+.27f*(float)sin(t*PI);
            return pt(x*(float)cos(a)+z*(float)sin(a),y,z*(float)cos(a)-x*(float)sin(a));
        }
        void clawCuts(float age,float yaw,int cut){
            float end=min(1,(age+1)/3f),fade=max(0,min(1,(11-age)/7f));if(fade<=0)return;
            int alpha=(int)(220*fade);
            for(int j=0;j<3;j++){
                for(int i=0;i<20;i++){
                    float t0=i/20f,t1=min(end,(i+1)/20f);if(t1<=t0)continue;
                    var a=cutPoint(t0,j,yaw,cut);var b=cutPoint(t1,j,yaw,cut);
                    float wa=.052f*(float)sin(PI*t0)*fade+.002f;
                    float wb=.052f*(float)sin(PI*t1)*fade+.002f;
                    var a0=new Vector3f(a).add(0,-wa,0);var a1=new Vector3f(a).add(0,wa,0);
                    var b0=new Vector3f(b).add(0,-wb,0);var b1=new Vector3f(b).add(0,wb,0);
                    quad(a0,a1,b1,b0,6,alpha,false);quad(b0,b1,a1,a0,6,alpha,false);
                    var ea=new Vector3f(a).add(0,wa*.62f,0);var eb=new Vector3f(b).add(0,wb*.62f,0);
                    beam(ea,eb,wa*.13f,wb*.13f,8,true,(int)(245*fade));
                }
            }
        }
        Vector3f local(float x,float y,float z,float yaw){
            float a=(float)Math.toRadians(-yaw);
            return pt(x*(float)cos(a)+z*(float)sin(a),y,z*(float)cos(a)-x*(float)sin(a));
        }
        // Three hooked gashes from EACH talon, propagating along the ground.
        // Dark recess, illuminated violet core, and rising chipped fragments.
        Vector3f fissurePoint(float t,int j,int side,float yaw){
            float x=side*(.17f+.18f*j+(.62f+.07f*j)*(float)sin(t*PI*.70)+.055f*(float)sin(t*28+j*1.7));
            return local(x,.038f+.012f*(float)sin(t*17+j),.48f+5.20f*t,yaw);
        }
        void fissures(float age,float yaw){
            float end=min(1,age/8f),fade=max(0,min(1,(30-age)/14f));
            if(end<=0||fade<=0)return;
            for(int side:new int[]{-1,1})for(int j=0;j<3;j++){
                for(int i=0;i<26;i++){
                    float t0=i/26f,t1=min(end,(i+1)/26f);if(t1<=t0)continue;
                    var a=fissurePoint(t0,j,side,yaw);var b=fissurePoint(t1,j,side,yaw);
                    float width=(.027f+.042f*(float)sin(PI*t0))*(.78f+.22f*fade);
                    beam(a,b,width,width*.84f,14,false,(int)(238*fade));
                    var a2=new Vector3f(a).add(0,.034f,0);var b2=new Vector3f(b).add(0,.034f,0);
                    float pulse=.6f+.4f*(float)sin(age*.88f-t0*13);
                    beam(a2,b2,width*.43f,width*.29f,8,true,(int)((155+85*pulse)*fade));
                    if(j==1&&i%4==0&&age>4&&age<18){
                        float lift=.18f*(float)sin(PI*(age-4)/14);
                        Vector3f c=new Vector3f(a).add(side*.09f,.11f+lift,.07f);
                        beam(c,new Vector3f(c).add(side*.07f,.065f,.035f),.037f,.014f,2,false,(int)(200*fade));
                    }
                }
            }
        }
        Vector3f rootKnot(float t,float theta,float growth,float close,float yaw,int j){
            float rad=1.13f-(.76f+.24f*close)*t;
            float turn=theta+.43f*t+.09f*(float)sin(t*8+j);
            float rise=(.025f+.75f*(float)sin(t*PI*.78))*growth;
            if(t<.17f)rise=.035f+rise*t/.17f;
            return local(rad*(float)cos(turn),rise,rad*(float)sin(turn),yaw);
        }
        // Continuous tapered 4-sided roots share the exact same knot edges.
        // No separately capped, disconnected pillar segments.
        Vector3f[] rootRing(Vector3f p,Vector3f tangent,float r){
            var dir=new Vector3f(tangent).normalize();
            var u=new Vector3f(dir).cross(pt(0,1,0));
            if(u.lengthSquared()<1e-6)u.set(1,0,0);else u.normalize();
            var v=new Vector3f(dir).cross(u).normalize();
            return new Vector3f[]{new Vector3f(p).fma(-r,u).fma(-r,v),new Vector3f(p).fma(r,u).fma(-r,v),new Vector3f(p).fma(r,u).fma(r,v),new Vector3f(p).fma(-r,u).fma(r,v)};
        }
        void bindRoots(float age,int delay,float yaw){
            float a=age-delay*1.6f;if(a<=0)return;
            float grow=min(1,a/6f),close=max(0,min(1,(a-5)/5f));
            float fade=max(0,min(1,(30-a)/12f));if(fade<=0)return;
            int alpha=(int)(242*fade);
            for(int j=0;j<5;j++){
                float theta=(float)(j*2*PI/5+.23f*(j%2));
                Vector3f[] prev=null;Vector3f former=null;
                for(int i=0;i<=8;i++){
                    float t=min(grow,i/8f);
                    Vector3f p=rootKnot(t,theta,grow,close,yaw,j);
                    Vector3f tangent=new Vector3f(rootKnot(min(1,t+.025f),theta,grow,close,yaw,j)).sub(rootKnot(max(0,t-.025f),theta,grow,close,yaw,j));
                    float r=.105f*(1-t)+.011f;
                    var next=rootRing(p,tangent,r);
                    if(prev!=null){
                         for(int k=0;k<4;k++)quad(prev[k],prev[(k+1)%4],next[(k+1)%4],next[k],t>.83f?15:0,alpha,false);
                         var va=new Vector3f(former).add(0,.04f,0);var vb=new Vector3f(p).add(0,.038f,0);
                         beam(va,vb,.010f,.008f,8,true,(int)(221*fade));
                    }
                    if(i==2||i==5){
                        float q=theta+.45f;
                        var fork=local((1-t)*(float)cos(q),p.y+.11f,(1-t)*(float)sin(q),yaw);
                        beam(p,fork,.044f,.003f,15,false,alpha);
                    }
                    prev=next;former=p;if(t>=grow)break;
                }
                if(grow>.88f){
                    var p=rootKnot(.87f,theta,grow,close,yaw,j);var tip=rootKnot(1,theta,grow,close,yaw,j);tip.y+=.06f;
                    beam(p,tip,.037f,.003f,4,false,alpha);
                }
            }
            for(int j=0;j<4;j++){
                float angle=(float)(j*2*PI/4+.3);
                var a0=local(.64f*(float)cos(angle),.029f,.64f*(float)sin(angle),yaw);
                var a1=local((.64f+.57f*grow)*(float)cos(angle+.15f),.055f,(.64f+.57f*grow)*(float)sin(angle+.15f),yaw);
                beam(a0,a1,.043f,.005f,0,false,(int)(220*fade));
            }
        }
        // Three streams of sap race from the actual struck mob to the
        // player's position, synchronized with a successful life-drain event.
        void drainThreads(float age,float yaw,float distance,float rise){
            float progress=min(1,age/11f),fade=max(0,min(1,(17-age)/4f));
            if(distance<.05f||fade<=0)return;
            for(int j=0;j<3;j++){
                float start=max(0,progress-.38f),end=min(1,progress+.14f);
                for(int i=0;i<10;i++){
                    float t0=start+(end-start)*i/10,t1=start+(end-start)*(i+1)/10;
                    if(t1<=t0)continue;
                    float spread=(j-1)*.17f*(float)sin(PI*t0);
                    Vector3f a=local(spread,t0*rise+.32f*(float)sin(PI*t0),distance*t0,yaw);
                    Vector3f b=local((j-1)*.17f*(float)sin(PI*t1),t1*rise+.32f*(float)sin(PI*t1),distance*t1,yaw);
                    beam(a,b,.023f,.018f,7,true,(int)(195*fade));
                    if(i==9)beam(a,b,.052f,.024f,8,true,(int)(245*fade));
                }
            }
        }
        void roots(float age,int kind,float yaw){
            float growth=(float)sin(min(1,age/7.0)*PI*.5);float fade=max(0,min(1,(24-age)/7f));
            if(growth<.001||fade<=0)return;
            int arms=kind==0?5:11;
            for(int j=0;j<arms;j++){
                double theta=2*PI*j/arms-yaw*PI/180+.17*(j%2);
                float cx=(float)cos(theta),cz=(float)sin(theta);
                float rad=kind==0?.34f:1.2f+(j%3)*.40f;
                Vector3f a=pt(cx*rad,.025f,cz*rad);
                Vector3f b=pt(cx*(rad+.30f*growth),.55f*growth,cz*(rad+.30f*growth));
                Vector3f c=pt(cx*(rad+.05f*growth),1.29f*growth*(kind==0?1:.60f),cz*(rad+.05f*growth));
                Vector3f d=pt(cx*(rad-.35f*growth),1.64f*growth*(kind==0?1:.60f),cz*(rad-.35f*growth));
                int alpha=(int)(235*fade);
                beam(a,b,.13f*growth,.11f*growth,0,false,alpha);
                beam(b,c,.10f*growth,.075f*growth,1,false,alpha);
                beam(c,d,.07f*growth,.015f,3,false,alpha);
                beam(b,mix(b,c,.72f),.035f,.020f,7,true,alpha);
                var e=new Vector3f(c).add(cx*.27f,.25f*growth,cz*.27f);beam(c,e,.055f,.01f,4,false,alpha);
                if(kind==1){var outer=pt(cx*(rad+2.2f*growth),.03f,cz*(rad+2.2f*growth));beam(a,outer,.085f,.015f,9,true,alpha);}
            }
        }
    }
}












