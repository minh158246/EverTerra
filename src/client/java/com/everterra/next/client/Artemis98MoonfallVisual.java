package com.everterra.next.client;

import com.everterra.next.mining.Artemis98MoonfallPayload;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import java.util.*;
import org.joml.Vector3f;
import org.joml.Matrix4f;
import java.util.function.IntSupplier;
import static com.everterra.next.client.ApeironGeometry.*;

/** Original lunar sphere, terrain-colliding shot presentation and spatial
 * crescent blades. Server packets establish history, not damage authority. */
public final class Artemis98MoonfallVisual {
    private static final Identifier MATERIAL=Identifier.fromNamespaceAndPath("everterra_next","textures/effect/artemis98_moonfall_material.png");
    private static final Identifier SURFACE=Identifier.fromNamespaceAndPath("everterra_next","textures/effect/artemis110_blue_moon.png");
    private static final Identifier SURFACE_LOW=Identifier.fromNamespaceAndPath("everterra_next","textures/effect/artemis111_blue_moon_low.png");
    private static final int MOON=0xf4f9ff, IVORY=0xfffef8, BLUE=0x90d8ff, SLATE=0x657f9f, LILAC=0xdad2ff, MIST=0xc7eaff;
    private static ClientLevel world;
    private static IntSupplier visualQuality=()->2;
    public static void bindQuality(IntSupplier quality){visualQuality=Objects.requireNonNull(quality);}
    private static int quality(){return Math.clamp(visualQuality.getAsInt(),0,3);}
    private record Effect(Artemis98MoonfallPayload p,long born){}
    private static final ArrayList<Effect> effects=new ArrayList<>();
    private static final long[] counts=new long[7];
    private static final double INVOCATION_RELEASE=24,INVOCATION_ARRIVAL=41;
    private record InvocationKey(int caster,int serial){}
    private record BowOrigin(Vec3 tip,Vec3 nock,Vec3 axis,double age){}
    private record MoonFlight(Vec3 origin,Vec3 control1,Vec3 control2,Vec3 arrival,
                              double initialLength,double radius){}
    private static final Map<InvocationKey,BowOrigin> bowOrigins=new HashMap<>();
    private static final Map<InvocationKey,MoonFlight> moonFlights=new HashMap<>();
    private static InvocationKey key(Artemis98MoonfallPayload p){return new InvocationKey(p.caster(),p.serial());}
    private record HandView(Vec3 position,Matrix4f view,Matrix4f inverse,double ratio,long tick){}
    private static HandView handView;
    private static long captureAttempts,validCaptures,depthRejected,missingView;
    private static double lastCapturedAge=-1,lastHudTipZ,lastHudNockZ;
    public static String invocationCaptureDiagnostics(){
        return "attempts="+captureAttempts+", valid="+validCaptures+", depthRejected="+depthRejected+
                ", missingView="+missingView+", lastAge="+lastCapturedAge+", hudTipZ="+lastHudTipZ+", hudNockZ="+lastHudNockZ;
    }
    private static Vec3 transform(Matrix4f matrix,Vec3 p){
        Vector3f q=matrix.transformPosition(new Vector3f((float)p.x,(float)p.y,(float)p.z));
        return new Vec3(q.x,q.y,q.z);
    }
    private static Vec3 handPoint(PoseStack pose,Vec3 p){return transform(pose.last().pose(),p);}
    /** In 26.3 GameRenderer seeds the hands' PoseStack with inverse
     * viewRotationMatrix. Its submitted positions are world-relative!
     * Recover exact HUD-camera coordinates using the same extracted matrix,
     * validate near depth in HUD coordinates, correct HUD/world projection
     * FOV, then invert once to world-relative position. */
    private static Vec3 toHudSpace(HandView view,Vec3 worldRelative){return transform(view.view,worldRelative);}
    private static Vec3 hudToWorld(HandView view,Vec3 hud){
        return view.position.add(transform(view.inverse,new Vec3(hud.x*view.ratio,hud.y*view.ratio,hud.z)));
    }
    private static void rememberHandView(net.minecraft.client.renderer.state.level.CameraRenderState camera){
        if(world==null||camera==null||camera.viewRotationMatrix==null||camera.pos==null)return;
        Matrix4f v=new Matrix4f(camera.viewRotationMatrix),inv=new Matrix4f(v).invert();
        double hudTan=Math.tan(Math.toRadians(camera.hudFov)*.5);
        double worldTan=camera.projectionMatrix!=null?1/Math.abs(camera.projectionMatrix.m11()):Double.NaN;
        double ratio=worldTan/hudTan;
        if(!Double.isFinite(ratio)||ratio<.05)ratio=1;
        handView=new HandView(camera.pos,v,inv,Math.clamp(ratio,.55,1.7),world.getGameTime());
    }
    /** Native @At SUBMIT AFTER sees the exact corrected item matrix.
     * Apply native baked display transform to exact model-space shaft
     * coordinates, then the submitted outer matrix. No synthetic hands or
     * replacement/cancellation of vanilla use/render is needed. */
    private static Vec3 bakedPoint(Artemis106FirstPersonPose.Frame frame,double shaftPixels){
        double d=shaftPixels*Artemis105AimPose.SCALE/16,diagonal=d*Math.sqrt(.5);
        var p=new Vector3f((float)diagonal,(float)-diagonal,0);
        Artemis105AimPose.bakedRotation(frame.stage(),frame.right()).transform(p);
        return Artemis105AimPose.bakedGrip(frame.stage(),frame.right()).add(p.x,p.y,p.z);
    }
    public static void captureNativeSubmittedBowFrame(int id,Artemis106FirstPersonPose.Frame frame,PoseStack pose,float partial){
        if(world==null||frame==null||frame.mode()!=Artemis106FirstPersonPose.R||frame.stage()<1)return;
        var mc=Minecraft.getInstance();
        if(mc.player==null||mc.player.getId()!=id||mc.getCameraEntity()!=mc.player||!mc.options.getCameraType().isFirstPerson())return;
        for(var e:effects)if(e.p.mode()==0&&e.p.caster()==id){
            double age=world.getGameTime()+partial-e.born;
            if(age<12||age>=INVOCATION_RELEASE)continue;
            captureAttempts++;
            HandView v=handView;
            if(v==null||Math.abs(world.getGameTime()-v.tick)>2){missingView++;return;}
            double q=frame.stage()/20.0,charge=q*q*(3-2*q);
            Vec3 tip=toHudSpace(v,handPoint(pose,bakedPoint(frame,3.72+.94*charge)));
            Vec3 nock=toHudSpace(v,handPoint(pose,bakedPoint(frame,-.41-5.7*charge)));
            lastHudTipZ=tip.z;lastHudNockZ=nock.z;
            if(tip.z>=-.24||nock.z>=-.24){depthRejected++;return;}
            Vec3 wt=hudToWorld(v,tip),wn=hudToWorld(v,nock);
            if(!Double.isFinite(wt.x)||!Double.isFinite(wt.y)||!Double.isFinite(wt.z)||wt.distanceToSqr(wn)<.0001){depthRejected++;return;}
            bowOrigins.put(key(e.p),new BowOrigin(wt,wn,unit(wt.subtract(wn)),age));
            validCaptures++;lastCapturedAge=age;
            return;
        }
    }

    private static double baseRadius(Artemis98MoonfallPayload p){
        return p.compact()?Math.max(.12,Math.min(1.2,p.control().y-p.start().y)*.43):p.full()?8.5:7.4;
    }
    /** Flight starts at the real tip; control tangent agrees with the drawn
     * shaft, and arrival stops at the illuminated near-side lunar surface. */
    private static MoonFlight planFlight(Vec3 origin,Vec3 axis,double initialLength,Vec3 moon,double radius){
        Vec3 towards=unit(moon.subtract(origin)),arrival=moon.subtract(towards.scale(radius*.995));
        double dist=origin.distanceTo(arrival);
        if(dist<.03){arrival=moon;dist=origin.distanceTo(arrival);}
        Vec3 c1=origin.add(axis.scale(Math.min(5.4,dist*.22)));
        Vec3 c2=arrival.subtract(towards.scale(Math.min(5.8,dist*.23)));
        return new MoonFlight(origin,c1,c2,arrival,Math.clamp(initialLength,.24,1.4),radius);
    }
    private static Vec3 path(MoonFlight f,double t){
        t=sat(t);double s=1-t;
        return f.origin.scale(s*s*s).add(f.control1.scale(3*s*s*t)).add(f.control2.scale(3*s*t*t)).add(f.arrival.scale(t*t*t));
    }
    private static MoonFlight invocationFlight(Artemis98MoonfallPayload p,float partial){
        var k=key(p);MoonFlight prior=moonFlights.get(k);if(prior!=null)return prior;
        BowOrigin cached=bowOrigins.get(k);
        Vec3 tip,tail,axis;
        if(cached!=null){
            tip=cached.tip;tail=cached.nock;axis=cached.axis;anchoredLaunches++;
        }else{
            // Remote and third-person players still visibly shoot from their
            // grip. Their real avatar/skin pose owns the held bow model.
            Vec3 eye=p.end();boolean right=true;
            if(world!=null&&world.getEntity(p.caster()) instanceof LivingEntity e){eye=e.getEyePosition(partial);right=e.getMainArm()==net.minecraft.world.entity.HumanoidArm.RIGHT;}
            axis=unit(p.control().subtract(eye));
            Vec3 side=unit(axis.cross(Y));
            Vec3 grip=eye.add(axis.scale(.73)).add(side.scale(right?.34:-.34)).add(0,-.26,0);
            tip=grip.add(axis.scale(.28));tail=grip.subtract(axis.scale(.25));
        }
        var f=planFlight(tip,axis,tip.distanceTo(tail),p.control(),baseRadius(p)*ease((INVOCATION_ARRIVAL-7)/35));
        moonFlights.put(k,f);return f;
    }
    public static long anchoredLaunches(){return anchoredLaunches;}
    private static long anchoredLaunches,invocationFlightFrames,responseFrames;
    public static long invocationFlightFrames(){return invocationFlightFrames;}
    public static long responseFrames(){return responseFrames;}
    /** Continuous handoff from compact held arrow to brilliant ascending
     * comet. The trail follows sampled path, never a straight disconnected beam. */
    private static void ascendingInvocation(Mesh g,MoonFlight flight,Vec3 cam,double age,boolean full){
        double f=sat((age-INVOCATION_RELEASE)/(INVOCATION_ARRIVAL-INVOCATION_RELEASE));
        if(f>=1)return;
        double q=.88*f+.12*f*f;
        Vec3 tip=path(flight,q),axis=unit(path(flight,Math.min(1,q+.012)).subtract(path(flight,Math.max(0,q-.012))));
        double distance=tip.distanceTo(flight.origin),away=tip.distanceTo(cam),grow=ease(distance/6);
        double len=Math.min(Math.max(.10,away-.34),flight.initialLength+(full?1.95:1.55)*grow);
        float a=(float)(.95*ease((away-.40)/.35)*(1-.55*ease((f-.92)/.08)));
        if(len>.15&&a>.02){
            invocationFlightFrames++;
            arrow(g,tip.subtract(cam),axis,len,.035+.11*grow,a,full,grow>.30);
        }
        // Tapered platinum/cyan ribbon and delicate lavender striation.
        int steps=quality()>=2?16:8;
        for(int i=1;i<=steps;i++){
            double tailQ=Math.max(0,q-i*.016),lastQ=Math.max(0,q-(i-1)*.016);
            if(lastQ-tailQ<.0001)break;
            Vec3 aa=path(flight,lastQ).subtract(cam),bb=path(flight,tailQ).subtract(cam);
            float opacity=(float)(a*(1-i/(double)(steps+1))*.83);
            double clear=ease((Math.min(aa.length(),bb.length())-.55)/.9);
            if(clear<.015)continue;
            double w=(.027+.12*grow)*Math.pow(opacity,.7)*clear;
            g.beam(aa,bb,w,BLUE,(float)(opacity*.72*clear),6);
            g.beam(aa,bb,w*.34,IVORY,(float)(opacity*.97*clear),5);
            if(grow>.40&&quality()>=2){
                Vec3 along=unit(aa.subtract(bb));var b=basis(along);
                double turn=q*TAU*1.8-i*.47,r=.16*grow*opacity;
                Vec3 x=aa.add(b.point(turn,r,0)),y=bb.add(b.point(turn-.47,r*.8,0));
                g.beam(x,y,w*.22,LILAC,opacity*.82f,4);
            }
        }
    }
    /** The arriving invocation energises the real lunar globe. Curved
     * emissive rays follow its spherical surface, then release 3D ice/silver
     * ejecta. No flat ground circle or duplicated held arrow. */
    private static void lunarArrival(Mesh g,Artemis98MoonfallPayload p,MoonFlight flight,Vec3 cam,double age){
        double f=sat((age-INVOCATION_ARRIVAL)/18);
        if(f>=1||p.compact())return;
        double radius=baseRadius(p)*ease((age-7)/35);
        if(radius<.1)return;
        Vec3 c=p.control().subtract(cam),n=unit(flight.arrival.subtract(p.control()));
        if(n.lengthSqr()<.01)return;
        Vec3 impact=c.add(n.scale(radius*1.009));
        double spread=ease(f),opacity=(1-f)*ease((age-INVOCATION_ARRIVAL+1)/2);
        if(opacity<.015)return;
        responseFrames++;
        var b=basis(n);int rays=quality()>=2?13:7,steps=quality()>=2?17:10;
        for(int k=0;k<rays;k++){
            double turn=k*TAU/rays+k*.113,arc=(.12+spread*(.67+.30*hash(k,8)));
            Vec3 radial=b.point(turn,1,0);
            Vec3 prior=impact;
            for(int j=1;j<=steps;j++){
                double t=j/(double)steps,a=arc*t;
                double twist=turn+.12*Math.sin(t*Math.PI)*Math.sin(k*1.79);
                Vec3 along=b.point(twist,1,0);
                Vec3 v=c.add(n.scale(Math.cos(a)).add(along.scale(Math.sin(a))).scale(radius*(1.009+.012*Math.sin(Math.PI*t))));
                float glow=(float)(opacity*Math.sin(Math.PI*(.10+.86*t)));
                double w=radius*(.004+.006*envelope(t))*(1-.6*f);
                g.beam(prior,v,w,BLUE,glow*.75f,5);
                g.beam(prior,v,w*.31,IVORY,glow,4);
                prior=v;
            }
            // Ejecta as sculpted translucent ice crystals, not flat sprites.
            if(k%2==0){
                Vec3 away=unit(n.scale(.64).add(radial.scale(.76)));
                Vec3 pos=c.add(away.scale(radius*(1+.15*f))).add(n.scale(.16+.10*f));
                double len=(.25+.22*hash(k,2))*(1-.70*f);
                g.crystal(pos,away,.045+.045*(1-f),len,age*.18+k,5,k%3==0?LILAC:BLUE,IVORY,(float)(opacity*.84));
                g.beam(pos.subtract(away.scale(.32+.38*f)),pos,.025*(1-f),MOON,(float)(opacity*.67),4);
            }
        }
        if(f<.23){
            float flash=(float)(opacity*(1-f/.23));
            g.crystal(impact,n,radius*.043*(1-f),radius*.15*(1-f),age*.17,7,BLUE,IVORY,flash);
        }
    }

    private Artemis98MoonfallVisual(){}
    public static long frames(int mode){return counts[Math.clamp(mode,0,6)];}
    public static int invocationTicks(int entityId){
        if(world==null)return -1;
        for(var e:effects)if(e.p.mode()==0&&e.p.caster()==entityId){int a=(int)(world.getGameTime()-e.born);if(a>=0&&a<24)return a;}
        return -1;
    }
    public static boolean casting(int entityId){return invocationTicks(entityId)>=0;}
    /** Pose context includes recovery, while invocationTicks keeps its original
     * 0..23 semantics for the spell/visual protocol. */
    public record InvocationContext(float age,Vec3 moon,boolean full){}
    public static InvocationContext invocationContext(int entityId,float partial){
        if(world==null||!Float.isFinite(partial))return null;
        for(var e:effects)if(e.p.mode()==0&&e.p.caster()==entityId){
            float age=(float)(world.getGameTime()-e.born)+partial;
            if(age>=0&&age<Artemis102MoonInvocationPose.END)return new InvocationContext(age,e.p.control(),e.p.full());
        }
        return null;
    }
    /** One restrained render-only camera impulse; never changes server aim. */
    public static void camera(net.minecraft.client.renderer.state.level.CameraRenderState camera){
        if(world==null||camera==null||camera.pos==null||camera.viewRotationMatrix==null)return;
        double now=world.getGameTime()+camera.cameraEntityPartialTicks,pitch=0,roll=0;
        var local=Minecraft.getInstance().player;
        for(var effect:effects){
            double age=now-effect.born;
            if(effect.p.mode()==2&&age>=0&&age<8){
                double dist=camera.pos.distanceTo(effect.p.start()),fall=Math.max(0,1-dist/18),a=(1-age/8)*fall*(quality()==0?.5:1);
                pitch+=Math.sin(age*1.6)*1.25*a;
                roll+=Math.sin(age*1.17+.5)*.42*a;
            }
            if(effect.p.mode()==0&&local!=null&&effect.p.caster()==local.getId()&&age>=20&&age<=27&&Minecraft.getInstance().options.getCameraType().isFirstPerson())pitch-=Math.sin((age-20)/7*Math.PI)*.7;
        }
        camera.viewRotationMatrix.rotateLocalX((float)Math.toRadians(Math.clamp(pitch,-1.8,1.8))).rotateLocalZ((float)Math.toRadians(Math.clamp(roll,-.8,.8)));
        rememberHandView(camera);
    }
    private static void touch(ClientLevel l){if(world!=l){world=l;effects.clear();bowOrigins.clear();moonFlights.clear();handView=null;}}
    private static boolean same(Effect e,Artemis98MoonfallPayload p){return e.p.serial()==p.serial()&&e.p.caster()==p.caster();}
    public static void register(){
        ClientPlayNetworking.registerGlobalReceiver(Artemis98MoonfallPayload.TYPE,(p,ctx)->{
            ClientLevel l=ctx.client().level;if(l==null||!p.valid()||!p.dimension().equals(l.dimension().identifier().toString()))return;
            touch(l);
            if(p.mode()==3){effects.removeIf(e->same(e,p));bowOrigins.remove(key(p));moonFlights.remove(key(p));return;}
            if(p.mode()==1){
                for(int i=0;i<effects.size();i++){var prior=effects.get(i);if(same(prior,p)&&prior.p.mode()==1&&prior.p.shot()==p.shot()){
                    effects.set(i,new Effect(p,prior.born));return;
                }}
            }
            if(p.mode()==5)effects.removeIf(e->same(e,p)&&e.p.shot()==p.shot()&&(e.p.mode()==1||e.p.mode()==6));
            if(effects.size()>=112){var old=effects.remove(0);if(old.p.mode()==0){bowOrigins.remove(key(old.p));moonFlights.remove(key(old.p));}}
            effects.add(new Effect(p,l.getGameTime()));
        });
        ClientTickEvents.END_CLIENT_TICK.register(mc->{touch(mc.level);if(world!=null)effects.removeIf(e->{boolean expired=world.getGameTime()-e.born>e.p.delay()+e.p.duration();if(expired&&e.p.mode()==0){bowOrigins.remove(key(e.p));moonFlights.remove(key(e.p));}return expired;});});
        LevelRenderEvents.COLLECT_SUBMITS.register(context->{
            if(world==null||world!=Minecraft.getInstance().level||effects.isEmpty())return;
            var camera=context.levelState().cameraRenderState;Vec3 cam=camera.pos;double now=world.getGameTime()+camera.cameraEntityPartialTicks;
            var active=effects.stream().filter(e->now-e.born<=e.p.delay()+e.p.duration()&&Math.min(cam.distanceToSqr(e.p.start()),cam.distanceToSqr(e.p.end()))<110*110)
                .sorted(Comparator.comparingDouble(e->Math.min(cam.distanceToSqr(e.p.start()),cam.distanceToSqr(e.p.end())))).limit(44).toList();
            if(active.isEmpty())return;
            var moons=active.stream().filter(e->e.p.mode()==0).limit(2).toList();
            if(!moons.isEmpty())context.submitNodeCollector().submitCustomGeometry(context.poseStack(),RenderTypes.entityTranslucentEmissive(Artemis110LunarVisual.HALO),(pose,v)->{
                for(var e:moons){double age=now-e.born;if(age<7||e.p.compact())continue;double rise=ease((age-7)/35),end=ease((age-128)/32),rad=baseRadius(e.p)*rise*(1-.50*end);
                    Artemis110LunarVisual.drawHalo(pose,v,e.p.control().subtract(cam),rad,(float)(rise*(1-end)));}
            });
            if(!moons.isEmpty())context.submitNodeCollector().submitCustomGeometry(context.poseStack(),RenderTypes.entityTranslucentCull(quality()<=1?SURFACE_LOW:SURFACE),(pose,v)->{
                for(var e:moons)moonSurface(pose,v,e.p,cam,now-e.born);
            });
            context.submitNodeCollector().submitCustomGeometry(context.poseStack(),RenderTypes.entityTranslucentEmissive(Artemis107FlightVisual.MATERIAL),(pose,v)->{
                for(var e:active)if(e.p.mode()==2||e.p.mode()==3){double age=now-e.born-e.p.delay();if(age>=0&&age<e.p.duration())Artemis107FlightVisual.sovereignImpact(pose,v,e.p.start().subtract(cam),unit(e.p.end().subtract(e.p.start())),age,e.p.duration(),e.p.full()?1:.65f,e.p.mode()==3);}
            });
            context.submitNodeCollector().submitCustomGeometry(context.poseStack(),RenderTypes.entityTranslucentEmissive(MATERIAL),(pose,v)->{
                for(var e:active)if(e.p.mode()!=0||moons.contains(e))draw(pose,v,e,cam,now,camera.cameraEntityPartialTicks);
            });
            if(active.stream().anyMatch(e->e.p.mode()==2))context.submitNodeCollector().submitCustomGeometry(context.poseStack(),RenderTypes.entityTranslucentEmissive(Artemis114Fx.MATERIAL),(pose,v)->{
                Artemis114Fx fx=new Artemis114Fx(pose,v,Artemis98Quality.get());for(var e:active)if(e.p.mode()==2){
                    double a=now-e.born-e.p.delay();if(a>=0&&a<e.p.duration())fx.lunarJudgment(e.p.start().subtract(cam),a,e.p.duration(),e.p.full()?7:6,Artemis98Quality.get());
                }fx.end();
            });
        });
    }
    private static void draw(PoseStack.Pose pose,VertexConsumer v,Effect e,Vec3 cam,double now,float partial){
        var p=e.p;double age=Math.max(0,now-e.born);
        if(!p.valid()||age>p.delay()+p.duration())return;
        counts[p.mode()]++;Mesh g=new Mesh(pose,v,1);
        switch(p.mode()){
            case 0->timeline(g,p,cam,age,partial);
            case 1,6->flight(g,p,cam,age);
            case 2->judgment(g,p,cam,age);
            case 4->warning(g,p.start().subtract(cam),age,p.full());
            case 5->impact(g,p,cam,age);
        }
    }
    private static void timeline(Mesh g,Artemis98MoonfallPayload p,Vec3 cam,double age,float partial){
        Vec3 c=p.start().subtract(cam),moon=p.control().subtract(cam),eye=p.end().subtract(cam);
        // Until tick 24, the glowing nocked arrow belongs exclusively to
        // the animated model. Release starts from its cached actual tip.
        if(age>=INVOCATION_RELEASE&&age<INVOCATION_ARRIVAL+18){
            MoonFlight shot=invocationFlight(p,partial);
            if(age<INVOCATION_ARRIVAL)ascendingInvocation(g,shot,cam,age,p.full());
            else lunarArrival(g,p,shot,cam,age);
        }
        if(age>=7){
            double rise=ease((age-7)/35),end=ease((age-128)/32);
            double radius=p.compact()?Math.max(.12,Math.min(1.2,p.control().y-p.start().y)*.43):p.full()?8.5:7.4;
            double r=radius*rise*(1-.50*end);
            if(r>.03&&end<.995){
                float opacity=(float)(rise*(1-end)*.98);
                if(!p.compact())corona(g,moon,r,age,opacity,p.full());
                // Pulsing launch crescents accent each real volley, not undirected,
                // static shafts. They remain around the globe and never indicate fake hits.
                if(!p.compact()&&age>40&&age<110){
                    double elapsed=age<72?age-50:age<94?age-72:age<105||!p.full()?age-94:age-105;
                    double pulse=Math.exp(-Math.pow((elapsed-1)/6,2));
                    if(pulse>.05){int blades=p.full()?6:7;for(int i=0;i<blades;i++){
                        double th=i*TAU/blades+age*.015;Vec3 d=dir(th,0),u=moon.add(d.scale(r*.64)).add(0,-r*.72,0);
                        crescent(g,u,d,Y,unit(d.cross(Y)),r*.22,.14+.08*pulse,(float)(pulse*.90),MOON);
                    }}
                }
            }
            if(age>=128&&age<=153){
                double f=sat((age-128)/25);float a=(float)(1-f);
                for(int i=0;i<(p.full()?15:11);i++){
                    double ang=i*2.399963+age*.03,y=-.55+.95*hash(i,12);
                    Vec3 d=dir(ang,y),pos=moon.add(d.scale(radius*(.6+f*1.6)));
                    crescent(g,pos,basis(d).u(),basis(d).v(),d,.16+.40*(1-f),.03,a*.7f,i%3==0?LILAC:MOON);
                    if(quality()>=1&&i%2==0){
                        Vec3 prior=moon.add(d.scale(radius*(.6+Math.max(0,f-.12)*1.6)));
                        g.crystal(pos,d,.045+.095*(1-f),.18+.62*(1-f),ang,5,BLUE,IVORY,a*.84f);
                        g.beam(prior,pos,.04*(1-f)+.009,LILAC,a*.72f,5);
                    }
                }
            }
        }
        if(p.full()&&age>=109&&age<134){
            double t=sat((age-109)/24),show=ease(t*6)*ease((1-t)*5);
            // Full moon manifests purely astronomical filigree; no animal silhouettes.
            if(!p.compact())constellation(g,c,t,age,(float)show);
        }
    }
    // Local lunar x/y/z frame: the recognizable near-side (u=.5) initially
    // faces the caster, whichever direction the spell is fired in. This frame
    // is world-fixed from payload coordinates, not rotated to each spectator.
    private record LunarFrame(Vec3 x,Vec3 y,Vec3 z,Vec3 lamp){
        Vec3 point(Vec3 c,double r,double theta,double lat){
            double cos=Math.cos(lat),a=Math.cos(theta)*cos*r,b=Math.sin(lat)*r,d=Math.sin(theta)*cos*r;
            return c.add(x.x*a+y.x*b+z.x*d,x.y*a+y.y*b+z.y*d,x.z*a+y.z*b+z.z*d);
        }
    }
    private static LunarFrame lunarFrame(Artemis98MoonfallPayload p){
        Vec3 facing=p.end().subtract(p.control());
        if(facing.lengthSqr()<.0001)facing=new Vec3(0,0,-1);
        facing=unit(facing);
        Vec3 x=facing.scale(-1);
        Vec3 up=Y.subtract(x.scale(Y.dot(x)));
        if(up.lengthSqr()<.001)up=new Vec3(0,0,1).subtract(x.scale(x.z));
        Vec3 y=unit(up),z=unit(x.cross(y));
        Vec3 lamp=unit(facing.scale(.85).add(y.scale(.47)).add(z.scale(-.30)));
        return new LunarFrame(x,y,z,lamp);
    }
    /** Genuine 4096x2048 LROC lunar map with real pre-baked LOLA crater
     * relief. Front-facing geometry is culled; no alpha stacking of the
     * back hemisphere. LOW/MID use the 1024x512 filtered material. */
    private static void moonSurface(PoseStack.Pose pose,VertexConsumer v,Artemis98MoonfallPayload p,Vec3 cam,double age){
        if(age<7)return;
        double rise=ease((age-7)/35),end=ease((age-128)/32),radius=p.compact()?Math.max(.12,Math.min(1.2,p.control().y-p.start().y)*.43):p.full()?8.5:7.4;
        double r=radius*rise*(1-.50*end);Vec3 c=p.control().subtract(cam);
        float alpha=(float)(rise*(1-end)*ease((c.length()-r*.55)/2.0));
        if(r<.03||alpha<.01)return;
        int q=quality(),n=q==0?24:q==1?40:q==2?64:96,m=n/2;
        if(c.length()>70||p.compact()){n=Math.min(n,40);m=n/2;}
        // Slow rotation preserves the near-side mares and distinctive ejecta rays.
        double spin=age*.0038;
        LunarFrame frame=lunarFrame(p);
        Vec3[][] points=new Vec3[n+1][m+1];
        for(int i=0;i<=n;i++)for(int j=0;j<=m;j++)points[i][j]=frame.point(c,r,i*TAU/n+spin,-Math.PI/2+j*Math.PI/m);
        for(int i=0;i<n;i++)for(int j=0;j<m;j++){
            lunarVertex(pose,v,c,frame.lamp,points[i][j],1-i/(double)n,1-j/(double)m,alpha);
            lunarVertex(pose,v,c,frame.lamp,points[i][j+1],1-i/(double)n,1-(j+1)/(double)m,alpha);
            lunarVertex(pose,v,c,frame.lamp,points[i+1][j+1],1-(i+1)/(double)n,1-(j+1)/(double)m,alpha);
            lunarVertex(pose,v,c,frame.lamp,points[i+1][j],1-(i+1)/(double)n,1-j/(double)m,alpha);
        }
    }
    public static void renderVerdictMoon(PoseStack.Pose pose,VertexConsumer v,Vec3 center,Vec3 facing,double radius,float alpha,double time){
        Vec3 x=unit(facing.scale(-1)),y=Y,z=unit(x.cross(y)),lamp=unit(facing.scale(.78).add(y.scale(.65)).add(z.scale(-.25)));
        LunarFrame frame=new LunarFrame(x,y,z,lamp);int n=quality()<=1?40:80,m=n/2;
        for(int i=0;i<n;i++)for(int j=0;j<m;j++){
            double a=i*TAU/n+time*.0018,b=(i+1)*TAU/n+time*.0018,c=-Math.PI/2+j*Math.PI/m,d=-Math.PI/2+(j+1)*Math.PI/m;
            verdictVertex(pose,v,center,facing,lamp,frame.point(center,radius,a,c),1-i/(double)n,1-j/(double)m,alpha);
            verdictVertex(pose,v,center,facing,lamp,frame.point(center,radius,a,d),1-i/(double)n,1-(j+1)/(double)m,alpha);
            verdictVertex(pose,v,center,facing,lamp,frame.point(center,radius,b,d),1-(i+1)/(double)n,1-(j+1)/(double)m,alpha);
            verdictVertex(pose,v,center,facing,lamp,frame.point(center,radius,b,c),1-(i+1)/(double)n,1-j/(double)m,alpha);
        }
    }

    private static void verdictVertex(PoseStack.Pose pose,VertexConsumer v,Vec3 center,Vec3 facing,Vec3 lamp,Vec3 p,double u,double w,float alpha){
        Vec3 n=unit(p.subtract(center));double light=.84+.16*Math.max(0,n.dot(lamp)),limb=Math.pow(1-Math.abs(n.dot(facing)),2);
        int col=(Math.round(255*alpha)<<24)|((int)(255*light)<<16)|((int)(255*(.93+.07*limb))<<8)|255;
        v.addVertex(pose,(float)p.x,(float)p.y,(float)p.z).setColor(col).setUv((float)u,(float)w).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose,(float)n.x,(float)n.y,(float)n.z);
    }

    private static void lunarVertex(PoseStack.Pose pose,VertexConsumer v,Vec3 c,Vec3 lamp,Vec3 p,double u,double w,float a){
        Vec3 n=unit(p.subtract(c));
        double incident=Math.max(0,n.dot(lamp));
        // Deep blue-silver shadow, direct pearly light and slight limb shading.
        // Geometry smooth normals carry the light; all small terrain detail is
        // baked, so this costs no additional shader passes or height texture.
        double light=.88+.12*Math.sqrt(incident);
        int red=(int)(250*light),green=(int)(253*light),blue=(int)(255*(.88+.12*incident));
        int col=(Math.round(255*a)<<24)|(red<<16)|(green<<8)|blue;
        v.addVertex(pose,(float)p.x,(float)p.y,(float)p.z).setColor(col).setUv((float)u,(float)w).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose,(float)n.x,(float)n.y,(float)n.z);
    }

    private static void flight(Mesh g,Artemis98MoonfallPayload p,Vec3 cam,double age){
        boolean finalArrow=p.mode()==6;
        double q=sat((age-p.delay())/p.duration()),form=ease(age/Math.max(1,p.delay()));
        Vec3 a=p.start(),b=p.control(),c=p.end(),at=Artemis98MoonfallPayload.path(a,b,c,q);
        Vec3 axis=unit(Artemis98MoonfallPayload.path(a,b,c,Math.min(1,q+.025)).subtract(Artemis98MoonfallPayload.path(a,b,c,Math.max(0,q-.025))));
        double length=finalArrow?(p.full()?5.4:4.9):2.45+(.48*hash(p.shot(),4));
        double close=ease((at.distanceTo(cam)-.55)/1.5);
        arrow(g,at.subtract(cam),axis,length*(.20+.80*form),finalArrow?.31:.15,(float)(form*close),p.full(),finalArrow);
        if(form>.12&&!p.compact()){
            Vec3 luminous=at.subtract(cam).subtract(axis.scale(length*.24));
            g.crystal(luminous,axis,(finalArrow?.55:.29)*form,length*.45,age*.11,31,BLUE,IVORY,(float)(form*close*.85));
        }
        if(age>=p.delay()){
            double distance=at.distanceTo(cam),near=ease((distance-.8)/2.4);
            int n=quality()==0?(finalArrow?6:3):quality()==1?(finalArrow?10:5):quality()==2?(finalArrow?18:12):(finalArrow?24:16);
            if(distance>60)n=Math.min(n,7);
            Vec3 prev=at.subtract(cam);double dt=finalArrow?.025:.032;
            for(int i=1;i<=n;i++){
                double t=q-i*dt;if(t<0)t=0;
                Vec3 pos=Artemis98MoonfallPayload.path(a,b,c,t).subtract(cam);
                float fade=(float)((1-i/(double)(n+1))*near);double taper=Math.pow(fade,.65);
                g.beam(prev,pos,(finalArrow?.36:.21)*taper,BLUE,fade*.62f,6);
                g.beam(prev,pos,(finalArrow?.16:.09)*taper,IVORY,fade*.98f,5);
                if(quality()>=2&&i<n-2&&distance<60){
                    var plane=basis(axis);double turn=q*TAU*1.7-i*.37;
                    for(int side:new int[]{-1,1}){
                        double radius=(finalArrow?.57:.27)*fade*side;
                        Vec3 aa=prev.add(plane.point(turn,radius,0)),bb=pos.add(plane.point(turn-.37,radius*.95,0));
                        g.beam(aa,bb,(finalArrow?.065:.034)*fade,LILAC,fade*.88f,4);
                    }
                }
                if(i%3==0&&prev.distanceToSqr(pos)>.0001){
                    var basis=basis(axis);Vec3 s=basis.u().scale((i%2==0?1:-1)*.08*length),e=pos.add(s).subtract(axis.scale(.10*length));
                    g.beam(pos,e,.022,MOON,fade*.75f,4);
                }
                prev=pos;
            }
        }
    }
    /** Three-dimensional spearhead, shaft and individually swept fletching. */
    private static void arrow(Mesh g,Vec3 tip,Vec3 axis,double l,double w,float a,boolean full,boolean large){
        var p=basis(axis);Vec3 rear=tip.subtract(axis.scale(l)),base=tip.subtract(axis.scale(.28*l));
        g.beam(rear,base,w*.38,BLUE,a*.90f,6);
        g.beam(rear,tip,w*.15,IVORY,a,5);
        g.crystal(tip.subtract(axis.scale(l*.10)),axis,w*1.20,l*.24,0,17,SLATE,IVORY,a);
        int blades=large?(full?4:3):2;
        for(int k=0;k<blades;k++){
            double angle=k*TAU/blades;Vec3 radial=p.point(angle,1,0),n=unit(axis.cross(radial));
            Vec3 p0=tip.subtract(axis.scale(.07*l)),p1=p0.add(radial.scale(w*2.5)).subtract(axis.scale(.17*l));
            Vec3 p2=tip.subtract(axis.scale(.33*l)).add(radial.scale(w*.55)),p3=base;
            g.q(p0,p1,p2,p3,mix(BLUE,IVORY,.45),a*.89f);
            g.beam(p0,p1,w*.11,IVORY,a,4);g.beam(p1,p2,w*.095,LILAC,a,4);
            if(quality()>=2){
                // Layered bevels catch silver light while the central blade stays deep blue.
                Vec3 ridge=p0.lerp(p2,.58).add(radial.scale(w*.30)).add(n.scale(w*.18));
                g.q(p0,p1,ridge,p0,mix(SLATE,BLUE,.42),a*.94f);
                g.q(p1,p2,ridge,p1,mix(BLUE,IVORY,.62),a*.90f);
                g.beam(p0,ridge,w*.042,MOON,a*.85f,4);g.beam(ridge,p2,w*.045,IVORY,a*.80f,4);
            }
            if(large){Vec3 cn=tip.subtract(axis.scale(.17*l));crescent(g,cn,radial,axis,n,w*1.65,w*.15,a*.9f,BLUE);}
        }
        for(int k=0;k<3;k++){
            Vec3 side=p.point(k*TAU/3+.15,1,0);
            for(int i=0;i<4;i++){
                double d=i*.035*l;Vec3 b=rear.add(axis.scale(.28*l-d)),f=rear.add(axis.scale(.06*l-d*.2)).add(side.scale(w*(2.0-i*.31)));
                g.q(b,b.add(side.scale(w*.15)),f, f.subtract(axis.scale(.045*l)),i%2==0?MOON:BLUE,a*.73f);
                g.beam(b,f,w*.065,IVORY,a*.90f,4);
            }
        }
    }
    private static void crescent(Mesh g,Vec3 c,Vec3 u,Vec3 up,Vec3 normal,double r,double thickness,float alpha,int color){
        if(r<.025||alpha<.02)return;Vec3[] pts=new Vec3[19];double[] w=new double[19];
        for(int i=0;i<19;i++){double t=i/18.,a=-1.40+2.8*t;pts[i]=c.add(u.scale(r*Math.cos(a)-r*.43)).add(up.scale(r*Math.sin(a))).add(normal.scale(.09*r*Math.sin(Math.PI*t)));w[i]=.006+thickness*envelope(t);}
        g.sweep(pts,basis(normal),w,color,alpha);
        for(int i=1;i<19;i++)g.beam(pts[i-1],pts[i],Math.max(.004,thickness*.22),IVORY,alpha*.9f,4);
    }
    private static void warning(Mesh g,Vec3 c,double age,boolean full){
        float a=(float)(.46+.43*Math.sin(age*.31)*Math.sin(age*.31));double r=6;
        // Six slim silver arrowheads on the safe boundary. No full magical disc.
        for(int i=0;i<8;i++){
            double th=i*TAU/8;Vec3 d=dir(th,0),x=c.add(d.scale(r)),inner=x.subtract(d.scale(.60));
            Vec3 tangent=unit(Y.cross(d));
            g.beam(x.add(tangent.scale(.35)),inner,.055,MOON,a,4);g.beam(x.subtract(tangent.scale(.35)),inner,.055,MOON,a,4);
            g.beam(x.add(0,.08,0),x.add(0,.7,0),.026,BLUE,a*.85f,4);
        }
        // Narrow short beacon at the fixed impact point, readable underground.
        g.beam(c.add(0,.14,0),c.add(0,2.8,0),.029,LILAC,a*.65f,4);
    }
    private static void impact(Mesh g,Artemis98MoonfallPayload p,Vec3 cam,double age){
        if(p.duration()<4)return;
        Vec3 pos=p.start().subtract(cam),axis=unit(p.start().subtract(p.control())),side=basis(axis).u();
        double f=sat(age/p.duration()),burst=ease(age/5);float a=(float)((1-f)*ease((pos.length()-.55)/1.65));
        int petals=quality()>=2?6:4;
        // Compact starburst strikes are anchored to each real collision packet.
        double size=(p.full()?1.95:1.55)*(.45+.70*burst);
        if(age<13)for(int k=0;k<petals;k++){
            Vec3 d=dir(k*TAU/petals+p.shot()*.51,0),t=unit(d.cross(Y));
            Vec3 centre=pos.add(d.scale(size*.42)).add(0,.22+.3*burst,0);
            crescent(g,centre,d,Y,t,size*.48,.14+.075*(1-burst),a*.98f,k%2==0?MOON:BLUE);
            Vec3 tip=pos.add(d.scale(size*.85)).add(0,.17+size*.55*(1-f),0);
            g.crystal(tip,unit(tip.subtract(pos)),.11*(1-f)+.02,.50*(1-f)+.07,k,5,BLUE,IVORY,a*.90f);
            g.beam(pos.add(0,.05,0),tip,.055*(1-f),IVORY,a*.8f,5);
        }
        if(age<8){Vec3 flash=pos.subtract(axis.scale(.9*(1-f)));g.beam(pos,flash,.20*(1-f),BLUE,a*.85f,8);g.beam(pos,flash,.075*(1-f),IVORY,a,6);}
        // Persist an embedded silver shaft that fades independently of the splash.
        if(f<.85)arrow(g,pos,axis,1.15,.07,a*.74f,p.full(),false);
    }
    private static void judgment(Mesh g,Artemis98MoonfallPayload p,Vec3 cam,double age){
        Vec3 c=p.start().subtract(cam);double f=sat(age/p.duration()),open=ease((age+1)/7);float a=(float)(.99*(1-f));
        double radius=(p.full()?6.7:5.8)*open;
        // Powerful vertical lunar plume with a tapered rather than cylindrical core.
        int spokes=quality()==3?16:quality()==2?12:8;
        float near=(float)ease((c.length()-.9)/2.5);a*=near;
        for(int i=0;i<spokes;i++){
            double th=i*TAU/spokes+age*.045;Vec3 d=dir(th,0);
            Vec3 start=c.add(d.scale(.24+f*.6)),end=c.add(d.scale(.64+f*2.4)).add(0,(p.compact()?2.1:9.4)*open*(1-.62*f),0);
            if(start.distanceToSqr(end)>.0001){g.beam(start,end,.16+.23*(1-f),i%3==0?MOON:BLUE,a*.90f,6);g.beam(start,end,.048,IVORY,a*.97f,4);}
        }
        // A fast high-energy moonburst core opens before the outward petals.
        if(age<13){double h=(p.compact()?1.7:6.7)*open,alpha=1-age/13;Vec3 top=c.add(0,h,0);g.crystal(c.add(0,h*.4,0),Y,(1.25-.40*f)*open,h,age*.16,9,BLUE,IVORY,(float)(a*alpha*.90));g.beam(c,top,.20,IVORY,(float)(a*alpha),8);}
        if(radius>.05){
            int petals=quality()==3?12:quality()==2?9:5;
            for(int k=0;k<petals;k++){
                double th=k*TAU/petals+f*.2;
                Vec3 d=dir(th,0),s=unit(d.cross(Y)),mid=c.add(d.scale(radius*.42)).add(0,radius*.11,0);
                crescent(g,mid,d,Y,s,radius*.61,.10+.24*(1-f),a*.97f,k%2==0?MOON:BLUE);
                // A localized curved spatial air displacement, not a flat seal.
                Vec3[] pts=new Vec3[15];double[] w=new double[15];
                for(int j=0;j<15;j++){double u=j/14.,angle=u*1.5;pts[j]=c.add(d.scale(radius*Math.sin(angle))).add(0,radius*.58*Math.cos(angle),0);w[j]=.015+.045*envelope(u);}
                g.sweep(pts,basis(s),w,MIST,a*.72f);
                if(quality()>=2){
                    Vec3 tip=c.add(d.scale(radius*.97)).add(0,radius*.14,0),stem=c.add(d.scale(radius*.28)).add(0,radius*.03,0);
                    g.crystal(tip,Y,.075+.04*(1-f),.55*(1-f)+.1,th,5,SLATE,MOON,a*.76f);
                    g.beam(stem,tip,.022,BLUE,a*.48f,4);
                }
            }
        }
        // Three successive scalloped shock fronts expand radially; torn crescent
        // segments with luminous crests and transparent tails, never a flat disc.
        if(!p.compact())for(int layer=0;layer<3;layer++){
            double q=ease((age-layer*3)/14);if(q<.03||q>.995)continue;
            double rr=(p.full()?7.0:6.0)*q;float opacity=(float)(a*(1-q)*.94);int lobes=quality()>=2?9:6,steps=quality()>=2?12:8;
            for(int k=0;k<lobes;k++){
                double th=k*TAU/lobes+layer*.31;Vec3[] points=new Vec3[steps+1];double[] width=new double[steps+1];
                for(int j=0;j<=steps;j++){
                    double t=j/(double)steps,ang=th+(t-.5)*TAU/lobes*.83,petal=envelope(t),rad=rr*(.83+.17*petal);
                    points[j]=c.add(Math.cos(ang)*rad,.12+.72*petal*(1-q),Math.sin(ang)*rad);width[j]=.022+.23*petal*(1-q);
                }
                g.sweep(points,basis(Y),width,layer==1?LILAC:BLUE,opacity);
                for(int j=2;j<=steps;j+=2)g.beam(points[j-2],points[j],.045*(1-q),IVORY,opacity,4);
            }
        }
        for(int j=0;j<13;j++){
            double th=j*2.399963,rr=radius*(.2+.65*hash(j,14));Vec3 d=dir(th,0),tip=c.add(d.scale(rr)).add(0,.25+f*(1.2+hash(j,2)),0);
            Vec3 tail=c.add(d.scale(rr*.55)).add(0,.1,0);
            g.beam(tail,tip,.023,MOON,a*.70f,4);
            g.q(tip,tip.add(d.scale(.24)),tip.add(d.scale(.11)).add(0,.32,0),tip.add(0,.12,0),IVORY,a*.65f);
        }
    }
    /** Crescent-shaped radial corona petals, bevels and star crystals orbit with the actual moon.
     * Only the celestial sculpture is large: no full-screen alpha overlay. */
    private static void corona(Mesh g,Vec3 c,double r,double age,float a,boolean full){
        double distance=c.length();double near=ease((distance-r*.9)/3.0);a*=near;
        if(a<.015)return;
        int q=quality(),petals=q==0?3:q==1?5:q==2?7:9;
        if(distance>68)petals=Math.min(petals,5);
        // A bright eclipse crescent lives just outside the actual lunar silhouette.
        // It is a curved volumetric lens with graduated falloff, not an opaque shell.
        // Pearl surface remains unobstructed. The crescent's opening rotates over time.
        var face=basis(unit(c.scale(-1)));int segments=q==3?80:q==2?64:40;
        for(int side=0;side<2;side++){
            double start=age*.019+side*Math.PI,span=side==0?4.0:1.75;
            for(int i=0;i<segments;i++){
                double u=i/(double)segments,v=(i+1)/(double)segments,t0=start+span*u,t1=start+span*v;
                double e0=envelope(u),e1=envelope(v),r0=r*(1.014+.018*e0),r1=r*(1.014+.018*e1);
                Vec3 inner0=c.add(face.point(t0,r0,r*.05)),inner1=c.add(face.point(t1,r1,r*.05));
                Vec3 crest0=c.add(face.point(t0,r0+r*.08*e0,r*.10*e0)),crest1=c.add(face.point(t1,r1+r*.08*e1,r*.10*e1));
                Vec3 edge0=c.add(face.point(t0,r0+r*.27*e0,-r*.045)),edge1=c.add(face.point(t1,r1+r*.27*e1,-r*.045));
                float f=(float)(a*(side==0?.92:.62)*Math.max(e0,e1));
                g.grad(inner0,inner1,crest1,crest0,IVORY,BLUE,f*.97f,f*.70f);
                g.grad(crest0,crest1,edge1,edge0,BLUE,LILAC,f*.45f,0);
                if(i%2==0)g.beam(inner0,inner1,r*.012,IVORY,f,5);
            }
        }
        Plane orbital=tilt(age*.021,1.05+.21*Math.sin(age*.047));
        for(int k=0;k<petals;k++){
            double turn=k*TAU/petals+age*.012,shape=1+.05*Math.sin(k*2.7+age*.08),size=r*(full?.64:.51)*shape;
            Vec3 radial=orbital.point(turn,1,0),tangent=unit(orbital.n().cross(radial));
            Vec3 origin=c.add(radial.scale(r*1.12));int steps=q>=2?22:12;
            Vec3[] points=new Vec3[steps+1];double[] widths=new double[steps+1];
            for(int j=0;j<=steps;j++){
                double t=j/(double)steps,curve=Math.sin(Math.PI*t);
                points[j]=origin.add(tangent.scale((t-.5)*size*1.20)).add(radial.scale(curve*size*.43)).add(orbital.n().scale(Math.sin(t*TAU)*size*.23));
                widths[j]=r*(.004+.043*curve*curve);
            }
            g.sweep(points,orbital,widths,k%3==0?LILAC:BLUE,a*.83f);
            for(int j=2;j<=steps;j+=2)g.beam(points[j-2],points[j],r*.003,IVORY,a*.82f,4);
            if(q>=2){
                Vec3 tip=points[steps/2].add(radial.scale(r*.045));g.crystal(tip,radial,r*.036,r*.17,turn,6,SLATE,MOON,a*.93f);
            }
        }
        if(q>=1){
            // Unequal lifted orbital segments, with twelve articulated lunar phase points.
            Plane second=tilt(-age*.007+1.1,.62);int arcs=q>=2?6:3;
            for(int k=0;k<arcs;k++){
                int steps=q>=2?15:9;Vec3[] points=new Vec3[steps+1];double[] widths=new double[steps+1];
                for(int i=0;i<=steps;i++){
                    double t=i/(double)steps,th=k*TAU/arcs+t*(TAU/arcs*.76)+age*.009;
                    points[i]=c.add(second.point(th,r*(1.25+.09*Math.sin(t*Math.PI)),r*.08*Math.sin(t*TAU)));widths[i]=r*(.002+.007*envelope(t));
                }
                g.sweep(points,second,widths,MOON,a*.48f);
                Vec3 middle=points[steps/2];g.crystal(middle,unit(middle.subtract(c)),r*.012,r*.075,k,5,BLUE,IVORY,a*.66f);
            }
        }
    }
    /** Two intersecting three-dimensional constellations fold in toward Moonfall Judgment.
     * Astronomical, abstract petals, orbital arcs and stars only; never creature silhouettes. */
    private static void constellation(Mesh g,Vec3 c,double t,double age,float alpha){
        if(alpha<.015)return;
        double near=ease((c.length()-2.0)/3.0);alpha*=near;
        int q=quality(),layers=q>=2?3:2,petals=q>=2?7:5,steps=q>=2?18:12;
        for(int layer=0;layer<layers;layer++){
            double r=(12.4-layer*2.0)*(1-.67*ease(t)),h=2.2+layer*1.45;
            for(int k=0;k<petals;k++){
                Vec3[] points=new Vec3[steps+1];double[] width=new double[steps+1];
                for(int i=0;i<=steps;i++){
                    double u=i/(double)steps,th=k*TAU/petals+u*TAU/petals*.81+age*(layer%2==0?.015:-.019),wave=Math.sin(Math.PI*u);
                    double rr=r*(.7+.30*wave);points[i]=c.add(Math.cos(th)*rr,h*wave+.15,Math.sin(th)*rr);
                    width[i]=.015+.065*wave;
                }
                g.sweep(points,basis(Y),width,layer==1?LILAC:BLUE,alpha*.72f);
                for(int i=2;i<=steps;i+=2)g.beam(points[i-2],points[i],.013,IVORY,alpha*.76f,4);
                Vec3 peak=points[steps/2];g.crystal(peak,Y,.10,.35+layer*.13,k,6,SLATE,MOON,alpha*.92f);
                if(layer==layers-1&&q>=2){Vec3 above=peak.add(0,.55,0);g.beam(peak,above,.018,IVORY,alpha*.66f,4);}
            }
        }
    }
}
