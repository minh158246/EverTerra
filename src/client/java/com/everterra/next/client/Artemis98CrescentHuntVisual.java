package com.everterra.next.client;

import com.everterra.next.mining.Artemis98CrescentPayload;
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
    private static final Identifier MATERIAL=Identifier.fromNamespaceAndPath("everterra_next","textures/effect/artemis_crescent99_material.png");
    private static final int MOON=0xf4faff,IVORY=0xdce6f2,BLADE=0x8bbfe8,VIOLET=0xc1afeb,NAVY=0x26354f;
    private static ClientLevel world;
    private static final ArrayList<Effect> effects=new ArrayList<>();
    private static final Map<Integer,Effect> charge=new HashMap<>();
    private static final Map<Integer,Long> release=new HashMap<>();
    private static final long[] FRAMES=new long[4];
    private static java.util.function.IntSupplier quality=()->3;
    public static void setQuality(java.util.function.IntSupplier supplier){quality=Objects.requireNonNull(supplier);}
    private static int quality(){return Math.clamp(quality.getAsInt(),0,3);}
    private static int steps(int low,int medium,int high,int ultra){return switch(quality()){case 0->low;case 1->medium;case 2->high;default->ultra;};}
    private static final class Effect{
        final Artemis98CrescentPayload msg;final long born;
        final ArrayDeque<Vec3> trail=new ArrayDeque<>();
        long seen=-1;Vec3 lastDirection;
        Effect(Artemis98CrescentPayload msg,long tick){this.msg=msg;born=tick;lastDirection=msg.direction();}
    }
    private Artemis98CrescentHuntVisual(){}
    public static long frames(int mode){return mode>=0&&mode<FRAMES.length?FRAMES[mode]:0;}
    private static void touch(ClientLevel l){if(world!=l){world=l;effects.clear();charge.clear();release.clear();}}
    public static float chargeProgress(int entityId,float partial){
        Effect e=charge.get(entityId);
        return e==null||world==null?0:(float)sat((world.getGameTime()+partial-e.born)/9.);
    }
    public static float releaseProgress(int id,float partial){Long t=release.get(id);return t==null||world==null?0:(float)(1-ease((world.getGameTime()+partial-t)/7.));}
    public static void register(){
        ClientPlayNetworking.registerGlobalReceiver(Artemis98CrescentPayload.TYPE,(m,ctx)->{
            ClientLevel l=ctx.client().level;if(l==null||!m.valid()||!m.dimension().equals(l.dimension().identifier().toString()))return;
            touch(l);
            if(m.phase()==4||m.phase()==1&&m.variant()==0){Effect prior=charge.remove(m.caster());if(prior!=null)effects.remove(prior);}
            if(m.phase()==4)return;
            if(m.phase()==1&&m.variant()==0)release.put(m.caster(),l.getGameTime());
            if(effects.size()>=96){Effect old=effects.remove(0);charge.values().removeIf(v->v==old);}
            Effect e=new Effect(m,l.getGameTime());effects.add(e);
            if(m.phase()==0)charge.put(m.caster(),e);
        });
        ClientTickEvents.END_CLIENT_TICK.register(mc->{
            touch(mc.level);if(world==null)return;long now=world.getGameTime();
            release.entrySet().removeIf(v->now-v.getValue()>9);
            effects.removeIf(e->{
                boolean expired=now-e.born>e.msg.ticks()||e.msg.phase()==1&&e.seen>=0&&now-e.seen>8;
                if(expired)charge.values().removeIf(v->v==e);
                return expired;
            });
            for(Effect e:effects)if(e.msg.phase()==1){
                if(world.getEntity(e.msg.arrow()) instanceof AbstractArrow a&&!a.isRemoved()&&a.getDeltaMovement().lengthSqr()>.06){
                    e.lastDirection=unit(a.getDeltaMovement());e.seen=now;Vec3 p=a.position();
                    if(e.trail.isEmpty()||p.distanceToSqr(e.trail.peekLast())>.02){e.trail.addLast(p);while(e.trail.size()>9)e.trail.removeFirst();}
                }else if(!e.trail.isEmpty())e.trail.removeFirst();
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
    private static final int PEARL=0xf9fcff, LAVENDER=0xbba8fa, SAPPHIRE=0x3b69a6, MINT=0xb6faf5;
    private static void draw(LunarMesh g,Effect e,Vec3 cam,double now,float partial){
        final var m=e.msg;double age=Math.max(0,now-e.born);Vec3 d=unit(m.direction());
        double f=sat(age/m.ticks());float alpha=(float)(1-ease((f-.72)/.28));
        boolean full=m.full();
        if(m.phase()==0){
            if(!(world.getEntity(m.caster()) instanceof LivingEntity player))return;
            double q=ease(age/9.);if(q<=.01)return;
            var mc=Minecraft.getInstance();boolean local=mc.player!=null&&mc.player.getId()==m.caster()&&mc.options.getCameraType().isFirstPerson();
            if(local)return;FRAMES[0]++;
            d=unit(player.getLookAngle());Plane b=basis(d);
            Vec3 c=player.getEyePosition(partial).subtract(cam).add(d.scale(.95)).add(b.u().scale(.25));
            for(int sign:new int[]{-1,1}){
                int n=steps(13,21,32,42);Vec3[] p=new Vec3[n];
                for(int i=0;i<n;i++){double t=i/(double)(n-1),a=.12+t*1.65*q;
                    p[i]=c.add(b.v().scale(sign*(.14+.64*Math.sin(a)))).add(b.u().scale(.13*Math.cos(a))).add(d.scale(.41*t*q));}
                g.blade(p,b.n(),.08*q,full?LAVENDER:BLADE,(float)(q*.94),true);
            }
            arrow(g,c.add(d.scale(.31)),d,.26+.58*q,full,(float)q,age);return;
        }
        if(m.phase()==1){
            var entity=world.getEntity(m.arrow());Vec3 head;boolean live=entity instanceof AbstractArrow a&&!a.isRemoved()&&a.getDeltaMovement().lengthSqr()>.06;
            if(live){AbstractArrow a=(AbstractArrow)entity;head=a.getPosition(partial).subtract(cam);d=unit(a.getDeltaMovement());}
            else if(!e.trail.isEmpty()){head=e.trail.peekLast().subtract(cam);d=e.lastDirection;}else return;
            FRAMES[1]++;
            double scale=(m.variant()==0?1.12:.79)*(full?1.20:1);
            List<Vec3> observed=new ArrayList<>(e.trail);
            if(live)observed.add(((AbstractArrow)entity).getPosition(partial));
            float fade=(float)(e.seen<0?1:1-ease((world.getGameTime()-e.seen)/8.));
            Vec3[] p=continuous(observed,cam);
            if(p.length>1){
                int n=p.length;double[] widths=new double[n],opacity=new double[n];
                for(int i=0;i<n;i++){double t=i/(double)(n-1);widths[i]=scale*(.008+.035*t);opacity[i]=fade*Math.pow(t,.7);}
                // Analytic longitudinal UV; layered prismatic streamlines share one native trajectory.
                g.tube(p,basis(d).u(),widths,opacity,PEARL,0,.90f,1,steps(4,6,8,10));
                for(int j=0;j<steps(1,2,3,4);j++){
                    Vec3[] strand=new Vec3[n];double[] sw=new double[n];
                    for(int i=0;i<n;i++){double t=i/(double)(n-1);Vec3 tan=unit(p[Math.min(n-1,i+1)].subtract(p[Math.max(0,i-1)]));
                        Plane b=basis(tan);double a=j*TAU/steps(1,2,3,4)+t*TAU*1.16+age*.085;
                        strand[i]=p[i].add(b.point(a,scale*(.025+.17*envelope(t)*(1-t*.5)),0));
                        sw[i]=scale*(.008+.029*envelope(t));}
                    g.tube(strand,basis(d).v(),sw,opacity,j%2==0?BLADE:LAVENDER,1,.65f,.54,steps(4,5,6,8));
                }
                if(quality()>1)for(int i=3;i<n-1;i+=steps(6,6,7,5)){
                    double t=i/(double)(n-1);Plane b=basis(unit(p[i+1].subtract(p[i-1])));double a=i*2.399+age*.07;
                    Vec3 at=p[i].add(b.point(a,.14+.11*envelope(t),0));
                    g.shard(at,unit(p[i+1].subtract(p[i-1])),.018*scale,.09*scale,PEARL,(float)(fade*t*.65),age*.04+i);
                }
            }
            if(live&&head.lengthSqr()>=7.0)arrow(g,head,d,scale,full,fade,age);
            return;
        }
        Vec3 c=m.center().subtract(cam);Plane b=basis(d);
        if(m.phase()==2){
            FRAMES[2]++;
            double q=ease(age/7),opening=.14+1.16*q;
            // A bifurcating or pentafurcating fan with a bright branch node, silver
            // curved blade petals, firefly filaments and unique tapered branch tails.
            int branch=full?2:1;
            for(int i=-branch;i<=branch;i++){
                double angle=i*.40;Vec3 axis=unit(d.scale(Math.cos(angle)).add(b.u().scale(Math.sin(angle))));
                int n=steps(15,23,33,43);Vec3[] p=new Vec3[n];
                for(int k=0;k<n;k++){double t=k/(double)(n-1);
                    p[k]=c.add(axis.scale(.02+opening*t)).add(b.v().scale((i%2==0?1:-1)*.24*envelope(t))).add(b.u().scale(i*.10*envelope(t)));}
                g.blade(p,b.v(),(.046+.032*q)*(full?1.16:1),i%2==0?LAVENDER:BLADE,alpha,true);
                if(quality()>0)g.shard(p[n-1],axis,.045,.20,PEARL,alpha,age*.17+i);
            }
            int count=steps(5,9,14,22);
            for(int i=0;i<count;i++){
                double a=i*2.399,q0=hash(m.arrow(),i),reach=q*(.35+q0*.68);
                Vec3 axis=unit(d.scale(.8).add(b.point(a,.75+q0,0)));
                g.shard(c.add(axis.scale(reach)),axis,.018+q0*.02,.07+q0*.15,i%3==0?MINT:PEARL,alpha*.83f,a+age*.2);
            }return;
        }
        if(m.phase()==3){
            FRAMES[3]++;
            double q=ease(age/7),rad=(.28+1.12*q)*(full?1.30:1);
            // A directional, bowed cut: nested cut surfaces tilt across one another.
            // No complete disc, rune circle or opaque explosion ball.
            for(int layer=0;layer<steps(1,2,3,3);layer++){
                int n=steps(18,30,45,60);Vec3[] p=new Vec3[n];double r=rad*(1-layer*.16);
                double twist=(layer==0?0:layer==1?.36:-.36);
                for(int k=0;k<n;k++){double t=k/(double)(n-1),an=-1.61+3.22*t;
                    p[k]=c.add(b.u().scale(r*Math.sin(an))).add(b.v().scale(r*(Math.cos(an)-.50)))
                        .add(d.scale(.20*q+layer*.12+twist*Math.sin(an)*q));}
                g.blade(p,d,.09+q*.075,layer==0?BLADE:layer==1?LAVENDER:MINT,alpha*(1-.16f*layer),true);
            }
            int count=steps(5,9,15,24);
            for(int i=0;i<count;i++){
                double k=hash(m.arrow()+17,i),an=(hash(i,m.arrow()+71)-.5)*3.1;
                Vec3 r=b.u().scale(Math.sin(an)).add(b.v().scale(Math.cos(an))).add(d.scale(-.16+.34*k));
                Vec3 at=c.add(r.scale(rad*(.30+.66*k)));
                g.shard(at,unit(r),.018+.028*k,.095+.24*k, i%4==0?MINT:PEARL,alpha*(.6f+.4f*(float)k),age*.13+i);
            }
        }
    }

    /** Interpolation is for the visual centerline only: bounded Bézier-like tension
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

    private static void arrow(LunarMesh g,Vec3 tip,Vec3 d,double s,boolean full,float a,double age){
        Plane b=basis(d);Vec3 tail=tip.subtract(d.scale(1.24*s));
        Vec3[] shaft={tail,tip.subtract(d.scale(.70*s)),tip.subtract(d.scale(.20*s)),tip};
        g.tube(shaft,b.u(),new double[]{.025*s,.040*s,.046*s,.012*s},new double[]{1,1,1,1},PEARL,0,a,1,steps(6,8,10,14));
        g.shard(tip.subtract(d.scale(.04*s)),d,.097*s,.34*s,PEARL,a,age*.03);
        for(int side:new int[]{-1,1}){
            int n=steps(15,25,36,48);Vec3[] p=new Vec3[n];
            for(int i=0;i<n;i++){double t=i/(double)(n-1);
                p[i]=tip.subtract(d.scale(s*(.04+.42*t))).add(b.u().scale(side*s*.31*Math.sin(Math.PI*t*.86))).add(b.v().scale(s*.045*envelope(t)));}
            g.blade(p,b.v(),.067*s,full?LAVENDER:BLADE,a,true);
        }
        for(int k=0;k<3;k++){
            double angle=k*TAU/3+age*.025;Vec3 r=b.point(angle,1,0),normal=unit(r.cross(d));
            int n=steps(8,13,20,28);Vec3[] p=new Vec3[n];
            for(int i=0;i<n;i++){double t=i/(double)(n-1);p[i]=tail.add(d.scale(s*(.25-.34*t))).add(r.scale(s*(.035+.24*t*t)));}
            g.blade(p,normal,.063*s,PEARL,a*.88f,false);
        }
    }

    /** Actual swept, UV-mapped ellipses with taper, silver bevel and prismatic inlay.
     * Explicit normals, bounded quad issue count and first-person near fade. */
    private static final class LunarMesh {
        final PoseStack.Pose pose;final VertexConsumer out;final int limit;int vertices;
        LunarMesh(PoseStack.Pose pose,VertexConsumer out,int limit){this.pose=pose;this.out=out;this.limit=limit;}
        void vert(Vec3 p,Vec3 n,int col,float a,int tile,double u,double v){
            double fade=ease((p.length()-1.35)/1.75);
            double shine=.56+.44*Math.pow(Math.abs(unit(new Vec3(.45,.77,.31)).dot(n)),4);
            int c=mix(col,PEARL,shine*.26);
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
