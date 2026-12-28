package com.everterra.next.client;

import com.everterra.next.mining.Artemis98CrescentPayload;
import com.everterra.next.mining.Artemis98CrescentHunt;
import net.minecraft.world.entity.HumanoidArm;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.phys.Vec3;
import java.util.*;
import static com.everterra.next.client.ApeironGeometry.*;

/** An independent three-dimensional lunar-arrow renderer. Geometry follows only real
 * observed projectiles. The parent bow owns its item model, recoil and hand transforms. */
public final class Artemis98CrescentHuntVisual {
    private static final Identifier MATERIAL=Identifier.fromNamespaceAndPath("everterra_next","textures/effect/artemis107_crescent_energy.png");
    private static final int MOON=0xf4faff,IVORY=0xdce6f2,BLADE=0x8bbfe8,VIOLET=0xc1afeb,NAVY=0x26354f;
    private static ClientLevel world;
    private static final ArrayList<Effect> effects=new ArrayList<>();
    private static final Map<Integer,Effect> charge=new HashMap<>();
    private record Release(long born, boolean full){}
    private static final Map<Integer,Release> release=new HashMap<>();
    private static final long[] FRAMES=new long[4];
    private static java.util.function.IntSupplier quality=()->3;
    public static void setQuality(java.util.function.IntSupplier supplier){quality=Objects.requireNonNull(supplier);}
    private static int quality(){return Math.clamp(quality.getAsInt(),0,3);}
    private static int steps(int low,int medium,int high,int ultra){return switch(quality()){case 0->low;case 1->medium;case 2->high;default->ultra;};}
    private static final class Effect{
        final Artemis98CrescentPayload msg;final long born;
        final ArrayDeque<Vec3> trail=new ArrayDeque<>();
        long seen=-1;boolean terminal;Vec3 lastDirection;
        Effect(Artemis98CrescentPayload msg,long tick){this.msg=msg;born=tick;lastDirection=msg.direction();if(msg.phase()==1)trail.add(msg.center());}
    }
    private Artemis98CrescentHuntVisual(){}
    public static long frames(int mode){return mode>=0&&mode<FRAMES.length?FRAMES[mode]:0;}
    private static void touch(ClientLevel l){if(world!=l){world=l;effects.clear();charge.clear();release.clear();}}
    public static float chargeProgress(int entityId,float partial){
        Effect e=charge.get(entityId);
        return e==null||world==null?0:(float)sat((world.getGameTime()+partial-e.born)/Artemis98CrescentHunt.DRAW_TICKS);
    }
    public static float releaseProgress(int id,float partial){Release t=release.get(id);return t==null||world==null?0:(float)(1-ease((world.getGameTime()+partial-t.born())/9.));}
    public static Artemis100PursuitVisual.Frame poseFrame(int id,float partial){
        if(world==null||!(world.getEntity(id) instanceof LivingEntity a))return null;
        Effect e=charge.get(id);Release r=release.get(id);
        if(e==null&&r==null)return null;
        float draw=chargeProgress(id,partial),kick=releaseProgress(id,partial);
        return new Artemis100PursuitVisual.Frame(draw,kick,a.getMainArm()==HumanoidArm.RIGHT,e!=null?e.msg.full():r.full());
    }
    public static void register(){
        ClientPlayNetworking.registerGlobalReceiver(Artemis98CrescentPayload.TYPE,(m,ctx)->{
            ClientLevel l=ctx.client().level;if(l==null||!m.valid()||!m.dimension().equals(l.dimension().identifier().toString()))return;
            touch(l);
            if(m.phase()==4||m.phase()==1&&m.variant()==0){Effect prior=charge.remove(m.caster());if(prior!=null)effects.remove(prior);}
            if(m.phase()==4){release.remove(m.caster());return;}
            if(m.phase()==1&&m.variant()==0)release.put(m.caster(),new Release(l.getGameTime(),m.full()));
            if(m.phase()==3){
                // The terminal coordinate comes from the genuine server collision.
                // Stitch it into matching history; never let a stale tracked arrow fly onward.
                for(Effect f:effects)if(f.msg.phase()==1&&f.msg.arrow()==m.arrow()){
                    if(f.trail.isEmpty()||f.trail.peekLast().distanceToSqr(m.center())>.0025)f.trail.addLast(m.center());
                    while(f.trail.size()>7)f.trail.removeFirst();
                    f.lastDirection=m.direction();f.seen=l.getGameTime();f.terminal=true;
                }
            }
            if(effects.size()>=96){Effect old=effects.remove(0);charge.values().removeIf(v->v==old);}
            Effect e=new Effect(m,l.getGameTime());effects.add(e);
            if(m.phase()==0)charge.put(m.caster(),e);
        });
        ClientTickEvents.END_CLIENT_TICK.register(mc->{
            touch(mc.level);if(world==null)return;long now=world.getGameTime();
            release.entrySet().removeIf(v->now-v.getValue().born()>9);
            effects.removeIf(e->{
                boolean expired=now-e.born>e.msg.ticks()||e.msg.phase()==1&&e.seen>=0&&now-e.seen>8;
                if(expired)charge.values().removeIf(v->v==e);
                return expired;
            });
            for(Effect e:effects)if(e.msg.phase()==1){
                if(!e.terminal&&world.getEntity(e.msg.arrow()) instanceof AbstractArrow a&&!a.isRemoved()&&a.getDeltaMovement().lengthSqr()>.06){
                    e.lastDirection=unit(a.getDeltaMovement());e.seen=now;Vec3 p=a.position();
                    if(e.trail.isEmpty()||p.distanceToSqr(e.trail.peekLast())>.02){e.trail.addLast(p);while(e.trail.size()>7)e.trail.removeFirst();}
                }else if(!e.terminal&&e.seen<0&&now-e.born>3)e.trail.clear();
            }
        });
        LevelRenderEvents.COLLECT_SUBMITS.register(ctx->{
            if(world==null||world!=Minecraft.getInstance().level||effects.isEmpty())return;
            var state=ctx.levelState().cameraRenderState;Vec3 camera=state.pos;float partial=state.cameraEntityPartialTicks;double now=world.getGameTime()+partial;
            int distance=steps(64,80,96,112);
            var active=effects.stream().filter(e->now-e.born<=e.msg.ticks()&&origin(e,partial).distanceToSqr(camera)<distance*distance).sorted(Comparator.comparingDouble(e->origin(e,partial).distanceToSqr(camera))).limit(steps(12,18,24,30)).toList();
            if(active.isEmpty())return;
            ctx.submitNodeCollector().submitCustomGeometry(ctx.poseStack(),RenderTypes.entityTranslucentEmissive(MATERIAL),
                (pose,v)->{LunarMesh mesh=new LunarMesh(pose,v,steps(18000,36000,62000,90000));for(Effect e:active)draw(mesh,e,camera,now,partial);});
        });
    }
    private static Vec3 origin(Effect e,float partial){
        if(e.msg.phase()==1&&world.getEntity(e.msg.arrow()) instanceof AbstractArrow a)return a.getPosition(partial);
        if(e.msg.phase()==0&&world.getEntity(e.msg.caster()) instanceof LivingEntity a)return a.getEyePosition(partial);
        if(!e.trail.isEmpty())return e.trail.peekLast();
        return e.msg.center();
    }
    private static final int PEARL=0xf9fcff, LAVENDER=0xbba8fa, SAPPHIRE=0x3768bf, MINT=0xb6faf5, GOLD=0xf9d99a, INDIGO=0x525aa5;
    private static void draw(LunarMesh g,Effect e,Vec3 cam,double now,float partial){
        final var m=e.msg;double age=Math.max(0,now-e.born);Vec3 d=unit(m.direction());
        double f=sat(age/m.ticks());float alpha=(float)(1-ease((f-.50)/.50));boolean full=m.full();
        if(m.phase()==0){
            if(!(world.getEntity(m.caster()) instanceof LivingEntity player))return;
            double q=ease(age/Artemis98CrescentHunt.DRAW_TICKS);if(q<=.025)return;
            var mc=Minecraft.getInstance();boolean local=mc.player!=null&&mc.player.getId()==m.caster()&&mc.options.getCameraType().isFirstPerson();
            FRAMES[0]++;
            // The item-space bow owns local nock and string. Only remote motes here.
            if(local)return;
            d=unit(player.getLookAngle());Plane b=basis(d);
            Vec3 muzzle=Artemis98CrescentHunt.muzzle(player,partial).subtract(cam);
            Vec3 nock=muzzle.subtract(d.scale(.35+.18*q));
            for(int i=0;i<steps(3,5,8,12);i++){
                double t=(age*.21+i*.618)%1,an=i*2.399+age*.03;
                Vec3 at=nock.add(b.point(an,.22*(1-t)*q,0)).add(d.scale(-.20+.48*t));
                float light=(float)(.72*q*Math.sin(Math.PI*t));
                g.glow(at,.04+.028*q,i%3==0?GOLD:MINT,light);
                g.shard(at,unit(nock.subtract(at).add(d.scale(.13))),.009+.008*q,.045+.06*q,PEARL,light*.85f,an);
            }
            return;
        }
        if(m.phase()==1){
            var entity=world.getEntity(m.arrow());Vec3 head;
            boolean live=!e.terminal&&entity instanceof AbstractArrow a&&!a.isRemoved()&&a.getDeltaMovement().lengthSqr()>.06;
            if(live){AbstractArrow a=(AbstractArrow)entity;head=a.getPosition(partial).subtract(cam);d=unit(a.getDeltaMovement());}
            else if(!e.trail.isEmpty()){head=e.trail.peekLast().subtract(cam);d=e.lastDirection;}else return;
            FRAMES[1]++;
            double scale=full?1.55:1.25;
            List<Vec3> observed=new ArrayList<>(e.trail);
            if(live)observed.add(((AbstractArrow)entity).getPosition(partial));
            float fade=live?1:(float)(1-ease((now-e.seen)/7.));
            if(e.seen<0)fade=1;
            Vec3[] p=continuous(observed,cam);
            if(p.length>1){
                int n=p.length;double[] core=new double[n],aura=new double[n],opacity=new double[n],mist=new double[n];
                Plane b=basis(d);
                for(int i=0;i<n;i++){
                    double t=i/(double)(n-1),strength=Math.pow(t,1.36);
                    core[i]=scale*(.006+.065*strength);
                    aura[i]=scale*(.02+.44*Math.pow(t,.9));
                    // Old tail dissolves before recent head. With a terminal packet no head is recreated.
                    double erosion=live?1:ease((t-(1-fade)*.72)/.28);
                    opacity[i]=fade*strength*erosion;
                    mist[i]=opacity[i]*.66;
                }
                // The soft plume follows only actual recorded positions, with a fine white core.
                // Feathered strips soften its width in projection instead of building a solid hose.
                g.ribbon(p,b.u(),aura,mist,full?LAVENDER:BLADE,.88f);
                g.ribbon(p,b.v(),aura,mist,full?LAVENDER:MINT,.71f);
                g.tube(p,b.u(),core,opacity,PEARL,0,.97f,.90,steps(5,6,8,10));
                int strandCount=full?3:2;
                for(int j=0;j<strandCount;j++){
                    Vec3[] strand=new Vec3[n];double[] width=new double[n],light=new double[n];
                    for(int i=0;i<n;i++){
                        double t=i/(double)(n-1),env=Math.pow(envelope(t),.80),spin=j*TAU/strandCount+age*.08+t*2.2;
                        // Short, gently wandering plasma streamlines; vanish into the core at the tip.
                        strand[i]=p[i].add(b.point(spin,scale*(.12+.055*Math.sin(t*6+j))*env,0));
                        width[i]=scale*(.003+.022*env);light[i]=opacity[i]*env;
                    }
                    g.ribbon(strand,b.u(),width,light,j==0?PEARL:full?LAVENDER:MINT,.88f);
                }
                // Spark locations anchored to sampled history; no repeated solid feathers.
                if(quality()>0)for(int i=4;i<n-2;i+=steps(9,8,6,5)){
                    double t=i/(double)(n-1),an=i*2.399+e.born*.035,env=envelope(t);
                    Vec3 at=p[i].add(b.point(an,scale*(.10+.28*env),0));
                    float light=(float)(opacity[i]*(.5+.4*hash(m.arrow(),i)));
                    g.glow(at,.045+.06*env,PEARL,light*.67f);
                    g.shard(at,d,.012*scale,.12*scale,PEARL,light*.85f,an);
                }
            }
            if(live&&head.lengthSqr()>=4.6)moonArrow(g,head,d,scale,full,fade,age);
            return;
        }
        Vec3 c=m.center().subtract(cam);Plane b=basis(d);
        if(m.phase()==2){
            FRAMES[2]++;double q=ease(age/4.5);
            // A tiny forward flick from the exact server muzzle; suppress nearby large flashes.
            if(c.lengthSqr()<2.8)return;
            g.glow(c.add(d.scale(.12+.24*q)),.12+.24*q,MINT,(float)(.80*(1-q)));
            for(int k=0;k<steps(3,4,5,7);k++){
                double an=k*TAU/steps(3,4,5,7),s=hash(k,m.arrow());
                Vec3 direction=unit(d.scale(.82).add(b.point(an,.40+s*.30,0)));
                g.shard(c.add(direction.scale(.08+.56*q)),direction,.010+.009*s,.08+.24*q,PEARL,(float)(alpha*(1-q)),an);
            }
            return;
        }
        if(m.phase()==3){
            FRAMES[3]++;
            double q=ease(age/10.5),radius=full?4.4:3.4,rad=radius*(.09+.91*q);
            float bloom=(float)(1-ease((age-10)/17.));
            int waveColor=full?LAVENDER:MINT;
            // Bright brief compression, soft light around a dense white energy kernel.
            // No rotating solid orb: core decays into the expanding front.
            if(age<12){
                double flash=1-ease(age/11.0),hot=(.16+1.65*ease(age/6.0))*(full?1.18:1);
                g.glow(c,hot*1.80,waveColor,(float)(flash*.83));
                g.glow(c,hot*.75,PEARL,(float)(flash*.95));
                g.glow(c,hot*.32,PEARL,(float)flash);
                for(int k=0;k<steps(6,8,10,14);k++){
                    double an=k*2.399,noise=hash(k,m.arrow());
                    Vec3 axis=unit(b.point(an,1,0).add(d.scale((noise-.5)*.85)));
                    Vec3 start=c.add(axis.scale(rad*.08)),end=c.add(axis.scale(rad*(.25+.32*noise)));
                    double[] w={.04*flash,.007};double[] a={flash,.04*flash};
                    g.ribbon(new Vec3[]{start,end},basis(axis).u(),w,a,PEARL,.96f);
                }
            }
            // One large crescent wave front, tilted into depth and opened on one side.
            // Behind it are two receding fragments of that same curved wave, not separate rings.
            for(int layer=0;layer<(full?3:2);layer++){
                double delay=layer*2.3,flow=ease((age-delay)/10.5);
                if(age<delay)continue;
                double r=radius*(.10+.90*flow)*(1-.18*layer),span=layer==0?2.50:1.36-.08*layer;
                double spin=.22+layer*1.12;Vec3 across=b.point(spin,1,0),vert=unit(d.cross(across));
                int n=steps(24,36,48,64);Vec3[] path=new Vec3[n],inner=new Vec3[n];
                double[] width=new double[n],white=new double[n],opacity=new double[n],halo=new double[n];
                for(int i=0;i<n;i++){
                    double t=i/(double)(n-1),an=-span+2*span*t,env=Math.pow(envelope(t),.73);
                    Vec3 radial=across.scale(Math.sin(an)).add(vert.scale(Math.cos(an)));
                    double wobble=1+.07*Math.sin(3*an+layer*.9)*env+.025*Math.sin(7*an+age*.15);
                    path[i]=c.add(radial.scale(r*wobble)).add(d.scale(r*(.18+.23*Math.cos(an)+.16*Math.sin(an))));
                    inner[i]=c.add(radial.scale(r*wobble-.080*(.4+flow))).add(d.scale(r*(.18+.23*Math.cos(an)+.16*Math.sin(an))-.045));
                    width[i]=r*(.018+.129*env);white[i]=r*(.007+.034*env);
                    halo[i]=width[i]*1.75;opacity[i]=env*(layer==0?1:.62);
                }
                g.ribbon(path,d,halo,opacity,layer==0?waveColor:BLADE,bloom*.46f);
                g.ribbon(path,d,width,opacity,layer==0?BLADE:full?LAVENDER:MINT,bloom*.90f);
                g.ribbon(inner,d,white,opacity,PEARL,bloom*.98f);
                // Splintered fine energy filaments curl gently behind the strong front.
                if(quality()>0&&layer==0){
                    for(int j=0;j<3;j++){
                        int nn=steps(9,13,18,25);Vec3[] curl=new Vec3[nn];double[] ws=new double[nn],aa=new double[nn];
                        double mid=-1.35+j*1.35;
                        for(int i=0;i<nn;i++){
                            double t=i/(double)(nn-1),a0=mid+(t-.5)*.78,env=envelope(t);
                            Vec3 radial=across.scale(Math.sin(a0)).add(vert.scale(Math.cos(a0)));
                            curl[i]=c.add(radial.scale(r*(.80+.16*t+.06*env))).add(d.scale(r*(.22+.14*Math.cos(a0)-.13*env)));
                            ws[i]=.008+.028*env;aa[i]=env;
                        }
                        g.ribbon(curl,d,ws,aa,PEARL,bloom*.73f);
                    }
                }
            }
            // Fine, bright moon dust separates from the single impact, follows
            // a decelerating outward path and settles downward; no creature or shot.
            int dust=steps(16,28,42,60)+(full?8:0);
            double drift=1-Math.exp(-age*.18);
            for(int i=0;i<dust;i++){
                double az=i*2.399,noise=hash(m.arrow()+19,i),lift=hash(i+37,m.arrow()),phase=hash(i,m.arrow()+77);
                Vec3 axis=unit(b.point(az,.8+.4*noise,0).add(d.scale((lift-.37)*1.1)));
                double reach=radius*drift*(.22+.82*noise);
                Vec3 at=c.add(axis.scale(reach)).add(0,age*.035*(lift-.2)-.0027*age*age,0);
                float light=(float)(bloom*(.32+.65*noise)*(.78+.22*Math.sin(phase*TAU+age*.34)));
                double size=(.035+.11*lift)*(full?1.16:1)*(1-.25*q);
                g.glow(at,size*2.2,i%4==0?waveColor:PEARL,light*.78f);
                if(i%3==0&&age<16){
                    double length=.06+.22*noise*(1-sat(age/16.0));
                    g.shard(at,axis,.009+.012*noise,length,PEARL,light,az);
                }
            }
        }
    }

    /** Interpolation is for the visual centerline only: bounded BÃƒÂ©zier-like tension
     * cannot invent remote segments or cross a large native observation discontinuity. */
    private static Vec3[] continuous(List<Vec3> points,Vec3 camera){
        ArrayList<Vec3> clean=new ArrayList<>();
        for(Vec3 p:points){if(clean.isEmpty()||p.distanceToSqr(clean.getLast())>.0025)clean.add(p);}
        if(clean.size()<2)return new Vec3[0];
        // retain only latest contiguous samples; avoid any stale teleport streak.
        int from=0;for(int i=1;i<clean.size();i++)if(clean.get(i-1).distanceToSqr(clean.get(i))>36)from=i;
        ArrayList<Vec3> out=new ArrayList<>();
        int div=steps(2,3,4,6);
        for(int i=from;i<clean.size()-1;i++){
            Vec3 a=clean.get(i),b=clean.get(i+1),prev=clean.get(Math.max(from,i-1)),next=clean.get(Math.min(clean.size()-1,i+2));
            Vec3 h0=a.add(a.subtract(prev).scale(.16)).lerp(a.lerp(b,.33),.60);
            Vec3 h1=b.subtract(next.subtract(b).scale(.16)).lerp(a.lerp(b,.67),.60);
            for(int j=0;j<div;j++){double t=j/(double)div,z=1-t;out.add(a.scale(z*z*z).add(h0.scale(3*z*z*t)).add(h1.scale(3*z*t*t)).add(b.scale(t*t*t)).subtract(camera));}
        }
        out.add(clean.getLast().subtract(camera));return out.toArray(Vec3[]::new);
    }

    /** A swift concentrated energy arrow: white-hot point, flowing blue
     * envelope and two short luminous vanes. No rotating crystalline pieces. */
    private static void moonArrow(LunarMesh g,Vec3 tip,Vec3 d,double s,boolean full,float a,double age){
        Plane b=basis(d);Vec3 tail=tip.subtract(d.scale(1.95*s));
        Vec3[] axis={tail,tail.add(d.scale(.24*s)),tip.subtract(d.scale(.84*s)),tip.subtract(d.scale(.42*s)),tip.subtract(d.scale(.13*s)),tip};
        double[] opacity={.08,.55,.89,1,1,.78};
        double[] core={.002*s,.020*s,.038*s,.052*s,.048*s,.002*s};
        double[] aura={.009*s,.068*s,.13*s,.18*s,.12*s,.006*s};
        g.ribbon(axis,b.u(),aura,opacity,full?LAVENDER:MINT,a*.82f);
        g.ribbon(axis,b.v(),aura,opacity,full?LAVENDER:BLADE,a*.70f);
        g.tube(axis,b.u(),core,opacity,PEARL,0,a,.88,steps(6,8,10,12));
        // Curved crescent blade cuts around the observed projectile tip.
        int arcN=steps(16,22,30,36);Vec3[] cut=new Vec3[arcN+1];double[] thick=new double[arcN+1],bright=new double[arcN+1];
        for(int j=0;j<=arcN;j++){double f=j/(double)arcN,ang=-1.45+2.9*f;
            cut[j]=tip.subtract(d.scale((.28+.65*(1-Math.cos(ang)))*s)).add(b.u().scale(Math.sin(ang)*.85*s)).add(b.v().scale(.12*s*envelope(f)));
            thick[j]=s*(.016+.11*envelope(f));bright[j]=.2+.8*envelope(f);
        }
        g.tube(cut,b.v(),thick,bright,full?SAPPHIRE:0x539fff,0,a,.92,steps(5,6,8,10));
        g.glow(tip.subtract(d.scale(.19*s)),.38*s,full?LAVENDER:MINT,a*.53f);
        g.glow(tip.subtract(d.scale(.16*s)),.16*s,PEARL,a*.82f);
        // Short feathered flows sweep back from the head into the same trail.
        for(int sign:new int[]{-1,1}){
            int n=steps(9,14,20,26);Vec3[] stream=new Vec3[n];double[] width=new double[n],light=new double[n];
            for(int i=0;i<n;i++){
                double t=i/(double)(n-1),env=envelope(t);
                stream[i]=tip.subtract(d.scale(s*(.17+.97*t))).add(b.u().scale(sign*s*.18*env))
                    .add(b.v().scale(s*.042*Math.sin(Math.PI*t)*Math.sin(age*.19)));
                width[i]=s*(.004+.047*env);light[i]=env;
            }
            g.ribbon(stream,b.v(),width,light,sign<0?MINT:PEARL,a*.85f);
        }
    }

    /** Actual swept, UV-mapped ellipses with taper, silver bevel and prismatic inlay.
     * Explicit normals, bounded quad issue count and first-person near fade. */
    private static final class LunarMesh {
        final PoseStack.Pose pose;final VertexConsumer out;final int limit;int vertices;
        LunarMesh(PoseStack.Pose pose,VertexConsumer out,int limit){this.pose=pose;this.out=out;this.limit=limit;}
        void vert(Vec3 p,Vec3 n,int col,float a,int tile,double u,double v){
            double fade=ease((p.length()-1.35)/1.75);
            double shine=.44+.56*Math.pow(Math.abs(unit(new Vec3(.45,.77,.31)).dot(n)),3);
            int c=mix(col,PEARL,tile==0?.28+.40*shine:tile==3?.15:.09+.15*shine);
            int argb=(((int)Math.round(255*Math.clamp(a*fade,0,1)))<<24)|c;
            out.addVertex(pose,(float)p.x,(float)p.y,(float)p.z).setColor(argb)
               .setUv((float)((tile%2+.018+.964*u)/2),(float)((tile/2+.018+.964*v)/2))
               .setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY)
               .setLight(net.minecraft.util.LightCoordsUtil.FULL_BRIGHT).setNormal(pose,(float)n.x,(float)n.y,(float)n.z);
            vertices++;
        }
        void tube(Vec3[] p,Vec3 hint,double[] width,double[] opacity,int color,int tile,float alpha,double depth,int sides){
            int count=p.length;if(count<2||alpha<.014||vertices+count*sides*4>limit)return;
            Vec3[][] ring=new Vec3[count][sides],normal=new Vec3[count][sides];
            Vec3 prev=null;
            for(int i=0;i<count;i++){
                Vec3 tangent=unit(p[Math.min(count-1,i+1)].subtract(p[Math.max(0,i-1)]));
                Vec3 seed=prev==null?hint:prev;
                Vec3 side=seed.subtract(tangent.scale(seed.dot(tangent)));
                if(side.lengthSqr()<1e-6)side=basis(tangent).u();else side=unit(side);
                Vec3 up=unit(tangent.cross(side));prev=side;
                for(int j=0;j<sides;j++){double an=j*TAU/sides;Vec3 offset=side.scale(Math.cos(an)).add(up.scale(Math.sin(an)*depth));
                    ring[i][j]=p[i].add(offset.scale(width[i]));normal[i][j]=unit(side.scale(Math.cos(an)).add(up.scale(Math.sin(an)/Math.max(.08,depth))));}
            }
            for(int i=0;i<count-1;i++)for(int j=0;j<sides;j++){
                int k=(j+1)%sides;double u=i/(double)(count-1),u1=(i+1)/(double)(count-1),v=j/(double)sides,v1=(j+1)/(double)sides;
                float a=alpha*(float)opacity[i],b=alpha*(float)opacity[i+1];
                vert(ring[i][j],normal[i][j],color,a,tile,u,v);vert(ring[i][k],normal[i][k],color,a,tile,u,v1);
                vert(ring[i+1][k],normal[i+1][k],color,b,tile,u1,v1);vert(ring[i+1][j],normal[i+1][j],color,b,tile,u1,v);
            }
        }
        /** A feathered luminous strip in a physical plane with a camera-facing
         * stabilizer when the supplied width axis happens to align to the tangent. */
        void ribbon(Vec3[] p,Vec3 hint,double[] width,double[] opacity,int color,float alpha){
            int n=p.length;if(n<2||alpha<.012||vertices+(n-1)*4>limit)return;
            Vec3[] left=new Vec3[n],right=new Vec3[n],normals=new Vec3[n];Vec3 prev=null;
            for(int i=0;i<n;i++){
                Vec3 tangent=unit(p[Math.min(n-1,i+1)].subtract(p[Math.max(0,i-1)]));
                Vec3 side=hint.subtract(tangent.scale(hint.dot(tangent)));
                // For the impact arc, d is often the depth direction; bias toward
                // a camera-facing ribbon while retaining the true 3D curve centerline.
                Vec3 view=unit(p[i].scale(-1)),face=unit(tangent.cross(view));
                if(side.lengthSqr()<1e-7)side=face;else side=unit(side);
                if(face.lengthSqr()>.1){if(face.dot(side)<0)face=face.scale(-1);side=unit(side.scale(.42).add(face.scale(.58)));}
                if(side.lengthSqr()<1e-7)side=basis(tangent).u();
                if(prev!=null&&prev.dot(side)<0)side=side.scale(-1);prev=side;
                left[i]=p[i].subtract(side.scale(width[i]));right[i]=p[i].add(side.scale(width[i]));
                normals[i]=unit(side.cross(tangent));
            }
            for(int i=0;i<n-1;i++){
                double u=i/(double)(n-1),u1=(i+1)/(double)(n-1);float a=alpha*(float)opacity[i],b=alpha*(float)opacity[i+1];
                if(normals[i].dot(p[i].scale(-1))>=0){
                    vert(left[i],normals[i],color,a,2,u,0);vert(right[i],normals[i],color,a,2,u,1);
                    vert(right[i+1],normals[i+1],color,b,2,u1,1);vert(left[i+1],normals[i+1],color,b,2,u1,0);
                }else{
                    Vec3 aNormal=normals[i].scale(-1),bNormal=normals[i+1].scale(-1);
                    vert(right[i],aNormal,color,a,2,u,1);vert(left[i],aNormal,color,a,2,u,0);
                    vert(left[i+1],bNormal,color,b,2,u1,0);vert(right[i+1],bNormal,color,b,2,u1,1);
                }
            }
        }
        /** Soft per-particle light, not a giant opaque sprite: transparent radial
         * atlas tile, exact world-space center, no occlusion of the sight nearby. */
        void glow(Vec3 at,double radius,int color,float alpha){
            if(radius<.001||alpha<.014||vertices+4>limit)return;
            Vec3 n=unit(at.scale(-1));Plane b=basis(n);Vec3 x=b.u().scale(radius),y=b.v().scale(radius);
            vert(at.subtract(x).subtract(y),n,color,alpha,3,0,0);
            vert(at.add(x).subtract(y),n,color,alpha,3,1,0);
            vert(at.add(x).add(y),n,color,alpha,3,1,1);
            vert(at.subtract(x).add(y),n,color,alpha,3,0,1);
        }
        void blade(Vec3[] p,Vec3 normal,double w,int col,float alpha,boolean rich){
            int n=p.length;double[] width=new double[n],opacity=new double[n],filament=new double[n];
            for(int i=0;i<n;i++){double t=i/(double)(n-1);width[i]=w*(.07+.93*Math.pow(envelope(t),.80));opacity[i]=.30+.70*envelope(t);filament[i]=width[i]*.20;}
            Vec3 side=unit(normal.cross(p[n-1].subtract(p[0])));
            tube(p,side,width,opacity,col,2,alpha,.34,steps(6,8,10,12));
            tube(p,side,filament,opacity,PEARL,0,alpha*.95f,.75,steps(4,5,6,8));
            if(rich&&quality()>0){
                double[] fringe=new double[n];for(int i=0;i<n;i++)fringe[i]=width[i]*1.40;
                tube(p,side,fringe,opacity,col,1,alpha*.29f,.43,steps(4,5,6,8));
            }
        }
        void shard(Vec3 c,Vec3 axis,double w,double len,int col,float a,double spin){
            Plane b=basis(axis);Vec3[] p={c.subtract(axis.scale(len*.44)),c.subtract(axis.scale(len*.12)),c.add(axis.scale(len*.44))};
            tube(p,b.point(spin,1,0),new double[]{.002,w,.001},new double[]{.65,1,.78},col,3,a,.70,steps(4,5,6,8));
        }
    }
}
