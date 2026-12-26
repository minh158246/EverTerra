package com.everterra.next.client;

import com.everterra.next.mining.KunlunRelicVisualPayload;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4fc;
import java.util.*;

import static com.everterra.next.mining.KunlunRelicVisualPayload.*;

/** Kunlun relic energy as native world-space lightning tubes and faceted solids.
 * No gameplay decisions, model replacement or generic particle emitter. */
public final class KunlunRelicVisuals {
    private static final Vec3 UP=new Vec3(0,1,0);
    private static final int DARK=0x241944, VIOLET=0x9857e4, LAVENDER=0xd7b6ff, PALE=0xf9f2ff,
            GOLD=0xf4d57e, ICE=0xb5f1ff, GLACIER=0x408ed1, TEAL=0x5bcedd, NAVY=0x184b78;
    private static final int MAX_EVENTS=40, MAX_AURAS=32, MAX_VISIBLE=16;
    private static ClientLevel active;
    private static final List<Effect> effects=new ArrayList<>();
    private static final Map<Integer,Effect> auras=new LinkedHashMap<>();
    private static final long[] RECEIVED=new long[11];
    private record Effect(KunlunRelicVisualPayload p,long born){}
    private record Draw(KunlunRelicVisualPayload p,Vec3 center,double age,double now,float height,float alpha){}
    private KunlunRelicVisuals(){}
    /** Audit hooks: count only packets accepted for the current dimension. */
    public static long received(int kind){return kind>=0&&kind<RECEIVED.length?RECEIVED[kind]:0;}
    public static int activeCount(int kind){
        if(kind==FROST_AURA)return auras.size();
        return (int)effects.stream().filter(e->e.p.kind()==kind).count();
    }

    public static void register(){
        ClientPlayNetworking.registerGlobalReceiver(KunlunRelicVisualPayload.TYPE,(packet,context)->{
            ClientLevel w=context.client().level;
            if(w==null||!packet.valid()||!w.dimension().identifier().toString().equals(packet.dimension()))return;
            touch(w);RECEIVED[packet.kind()]++;
            if(packet.kind()==FROST_AURA){
                if(packet.layers()==0||packet.entityId()<0){auras.remove(packet.entityId());return;}
                if(!auras.containsKey(packet.entityId())&&auras.size()>=MAX_AURAS)auras.remove(auras.keySet().iterator().next());
                auras.put(packet.entityId(),new Effect(packet,w.getGameTime()));return;
            }
            if(packet.kind()==MARK_CLEAR){effects.removeIf(e->e.p.kind()==STORM_MARK&&e.p.entityId()==packet.entityId());return;}
            if(packet.kind()==STORM_MARK)effects.removeIf(e->e.p.kind()==STORM_MARK&&e.p.entityId()==packet.entityId());
            if(effects.size()>=MAX_EVENTS)effects.removeFirst();
            effects.add(new Effect(packet,w.getGameTime()));
        });
        ClientTickEvents.END_CLIENT_TICK.register(mc->{
            touch(mc.level);if(active==null)return;long now=active.getGameTime();
            effects.removeIf(e->now-e.born()>e.p.duration()+1);
            auras.values().removeIf(e->now-e.born()>e.p.duration()+1);
        });
        LevelRenderEvents.COLLECT_SUBMITS.register(context->{
            if(active==null||active!=Minecraft.getInstance().level||(effects.isEmpty()&&auras.isEmpty()))return;
            var camera=context.levelState().cameraRenderState;float tick=camera.cameraEntityPartialTicks;
            Vec3 cam=camera.pos;double now=active.getGameTime()+tick;
            List<Draw> view=new ArrayList<>();
            List<Effect> all=new ArrayList<>(effects);all.addAll(auras.values());
            for(Effect e:all){
                var p=e.p;double age=Math.max(0,now-e.born);
                if(age>p.duration())continue;
                Vec3 center=p.center();float height=1.8f;
                if(p.entityId()>=0){
                    var body=active.getEntity(p.entityId());
                    if(body==null||body.isRemoved()||!body.isAlive())continue;
                    center=body.getPosition(tick);height=Math.clamp(body.getBbHeight(),.75f,4f);
                }
                center=center.subtract(cam);if(center.lengthSqr()>80*80)continue;
                float opacity=p.kind()==FROST_AURA?Math.min(1,(float)(p.duration()-age)/5f)
                        :(float)Math.clamp(Math.min(.70+age*.20,(p.duration()-age)/4.5),0,1);
                if(p.entityId()>=0&&center.length()<1.35)opacity*=.54f;
                view.add(new Draw(p,center,age,now,height,opacity));
            }
            List<Draw> frame=view.stream().sorted(Comparator.comparingDouble(d->d.center.lengthSqr())).limit(MAX_VISIBLE).toList();
            if(frame.isEmpty())return;
            context.submitNodeCollector().submitCustomGeometry(context.poseStack(),RenderTypes.debugQuads(),(pose,v)->{
                for(Draw draw:frame)solids(pose.pose(),v,draw);
            });
            context.submitNodeCollector().submitCustomGeometry(context.poseStack(),RenderTypes.lightning(),(pose,v)->{
                for(Draw draw:frame)electric(pose.pose(),v,draw);
            });
        });
    }
    private static void touch(ClientLevel w){if(active!=w){active=w;effects.clear();auras.clear();}}
    private static double clamp(double t){return Math.clamp(t,0,1);}
    private static double ease(double t){t=clamp(t);return t*t*(3-2*t);}
    private static Vec3 flat(Vec3 v){Vec3 f=new Vec3(v.x,0,v.z);return f.lengthSqr()<.0001?new Vec3(0,0,1):f.normalize();}
    private static double hash(int i,int j){double s=Math.sin(i*19.753+j*137.25+28.173)*43758.5453;return s-Math.floor(s);}
    private static Vec3 radial(double theta,double r){return new Vec3(Math.cos(theta)*r,0,Math.sin(theta)*r);}
    private static boolean arcane(int variant,int i){return variant==ARCANE||(variant==MIXED&&i%2==1);}
    private static void solids(Matrix4fc m,VertexConsumer v,Draw d){
        switch(d.p.kind()){
            case DECREE_AIM -> aimSolid(m,v,d);
            case DECREE_HIT -> impactSolid(m,v,d);
            case STORM_MARK -> markSolid(m,v,d);
            case DECREE_CAST -> casterSolid(m,v,d);
            case THUNDER_ABSORB -> absorbSolid(m,v,d);
            case THUNDER_BURST -> burstSolid(m,v,d);
            case FROST_AURA -> frostAura(m,v,d);
            case FROST_CHARGE -> frostCharge(m,v,d);
            case FROST_WARD -> frostWard(m,v,d);
            default -> {}
        }
    }
    private static void electric(Matrix4fc m,VertexConsumer v,Draw d){
        switch(d.p.kind()){
            case DECREE_AIM -> aimArcs(m,v,d);
            case DECREE_HIT -> impactArcs(m,v,d);
            case STORM_MARK -> markArcs(m,v,d);
            case DECREE_CAST -> casterArcs(m,v,d);
            case THUNDER_ABSORB -> absorbArcs(m,v,d);
            case THUNDER_BURST -> burstArcs(m,v,d);
            case ORE_ARC -> oreArc(m,v,d);
            default -> {}
        }
    }

    /** Three independent blades mark a fixed strike point; tall conducting leaders
     * descend in the final eighth of the telegraph. Not a paper-circle decal. */
    private static void aimSolid(Matrix4fc m,VertexConsumer v,Draw d){
        double f=clamp(d.age/d.p.duration()),r=d.p.radius(),grow=ease(d.age/8);
        Vec3 c=d.center.add(0,.12,0);
        for(int k=0;k<3;k++){
            double theta=k*Math.PI*2/3+.45,outer=r*(.88-.12*f);
            Vec3 base=c.add(radial(theta,outer)),in=radial(theta,-1),side=radial(theta+Math.PI/2,1);
            Vec3 tip=base.add(0,(1.0+f*.54)*grow,0);
            Vec3 foot=base.add(in.scale(.1)),left=base.add(side.scale(.29)),right=base.subtract(side.scale(.29));
            Vec3 crown=tip.add(in.scale(.10));
            tri(m,v,foot,crown,left,DARK,d.alpha*.76f);tri(m,v,foot,right,crown,VIOLET,d.alpha*.82f);
            beam(m,v,left,crown,.027,LAVENDER,d.alpha);beam(m,v,right,crown,.018,GOLD,d.alpha*.85f);
            Vec3 stem=base.add(in.scale(.54)).add(0,.03,0),join=base.add(in.scale(r*.64)).add(0,.03,0);
            quad(m,v,stem.add(side.scale(.08)),stem.subtract(side.scale(.08)),join.subtract(side.scale(.018)),join.add(side.scale(.018)),
                    VIOLET,d.alpha*.45f);
            beam(m,v,stem,join,.015,GOLD,d.alpha*.75f);
            // Inset glyph fragments are actual horizontal surfaces with additional depth at their edges.
            for(int j=0;j<3;j++){
                Vec3 at=base.add(in.scale(.32+j*.33)).add(0,.09,0);
                beam(m,v,at.add(side.scale(.13)),at.subtract(side.scale(.13)),.012,LAVENDER,d.alpha*(.50f+.14f*j));
            }
        }
        Vec3 lens=c.add(0,.20+.27*f,0);
        crystal(m,v,lens,.15+.09*f,.30+.20*f,d.age*.14,DARK,VIOLET,LAVENDER,d.alpha*.94f);
        if(f>.72){
            double q=ease((f-.72)/.28);
            // Thin luminous slit at the exact strike point, never an impact until the server summons the bolt.
            beam(m,v,c.add(0,.02,0),c.add(0,1.0+q*.85,0),.045*q,PALE,d.alpha*.72f);
        }
    }
    private static void aimArcs(Matrix4fc m,VertexConsumer v,Draw d){
        double f=clamp(d.age/d.p.duration()),r=d.p.radius(),grow=ease(d.age/8);
        Vec3 center=d.center.add(0,.25+.23*f,0);int seed=(int)(d.age/2);
        for(int k=0;k<3;k++){
            double theta=k*Math.PI*2/3+.45;
            Vec3 from=d.center.add(radial(theta,r*(.88-.12*f))).add(0,(1.0+f*.54)*grow+.13,0);
            bolt(m,v,from,center,5,.18,.023f+.018f*(float)f,d.alpha*(.58f+.31f*(float)f),true,seed+k*17);
        }
        if(f>.55){
            // Several short leaders extend down from above; the full native lightning entity follows at tick 30.
            double fall=ease((f-.55)/.45);Vec3 high=d.center.add(0,8.5,0),lower=d.center.add(0,8.5-7.4*fall,0);
            bolt(m,v,high.add(radial(.7,.42)),lower,9,.42,.035f,d.alpha*(.33f+.40f*(float)fall),true,14+seed);
        }
    }

    /** Contact corona: thin broken terrain-facing wedges, hot inner lip and
     * individually tilted fragments rising from the actual bolt's landing point. */
    private static void impactSolid(Matrix4fc m,VertexConsumer v,Draw d){
        Vec3 c=d.center.add(0,.09,0);double f=clamp(d.age/d.p.duration());
        float a=d.alpha;double r=d.p.radius(),travel=ease(Math.min(1,d.age/19));
        if(d.age<8){
            double k=1-d.age/8,sz=.67*k+.10;
            crystal(m,v,c.add(0,.45+1.05*k,0),sz,1.30*k,d.age*.20,VIOLET,LAVENDER,PALE,a*.96f);
            beam(m,v,c,c.add(0,2.6*k+.15,0),.07*k,PALE,a);
        }
        if(d.age<24){
            double front=.55+r*travel;
            for(int j=0;j<45;j++){
                if(j%9==7&&f>.15)continue;
                double aa=j*Math.PI*2/45,bb=(j+1)*Math.PI*2/45;
                double jag=.11*Math.sin(j*3.8)+.06*Math.cos(j*1.9+f*5),w=.12+.14*hash(j,4);
                double h=(.31+.22*hash(j,2))*(1-f);
                Vec3 inner=c.add(radial(aa,front-w+jag)),next=c.add(radial(bb,front-w));
                Vec3 edge=c.add(radial(aa,front+jag)).add(0,h,0),edge2=c.add(radial(bb,front)).add(0,h*.79,0);
                quad(m,v,inner,next,edge2,edge,j%4==0?GOLD:DARK,a*.44f);
                Vec3 gl=inner.lerp(edge,.78),gn=next.lerp(edge2,.78);
                quad(m,v,gl,gn,edge2,edge,VIOLET,a*.55f);
                if(j%3!=1)beam(m,v,edge,edge2,.018,LAVENDER,a*.87f);
            }
        }
        for(int j=0;j<10;j++){
            double theta=j*2.399963+hash(j,9)*.51;
            double rise=.18+Math.sin(f*Math.PI)*(0.75+hash(j,4)*.75),out=.38+travel*(1.7+hash(j,8)*2.2);
            Vec3 at=c.add(radial(theta,out)).add(0,rise,0);
            crystal(m,v,at,.12*(1-.5*f),.26*(1-.6*f),theta+d.age*.17,DARK,VIOLET,LAVENDER,a*.66f);
        }
    }
    private static void impactArcs(Matrix4fc m,VertexConsumer v,Draw d){
        double f=clamp(d.age/d.p.duration()),travel=ease(Math.min(1,d.age/18));
        Vec3 p=d.center.add(0,.17,0);int seed=(int)(d.age/2);
        for(int k=0;k<7;k++){
            double theta=k*Math.PI*2/7+.30,reach=(.85+d.p.radius()*travel)*(.67+.24*hash(k,8));
            Vec3 bend=p.add(radial(theta+.20,reach*.45)).add(0,.30+hash(k,5)*.18,0),
                    end=p.add(radial(theta,reach)).add(0,.18,0);
            bolt(m,v,p,bend,4,.16,.036f,d.alpha*(1-(float)f*.57f),true,17*k+seed);
            bolt(m,v,bend,end,5,.14,.020f,d.alpha*.81f,true,97+k+seed);
            if(k%2==0)bolt(m,v,bend,bend.add(radial(theta+.90,1.03)).add(0,.12,0),4,.13,.013f,d.alpha*.64f,true,k+31+seed);
        }
    }
    private static Vec3 body(Draw d){return d.center.add(0,d.height*.56,0);}
    private static void markSolid(Matrix4fc m,VertexConsumer v,Draw d){
        Vec3 c=body(d),n=flat(d.p.direction()),u=UP.cross(n).normalize();
        double beat=.72+.15*Math.sin(d.age*.35),s=.31*beat;
        for(int i=-1;i<=1;i+=2){
            Vec3 a=c.add(u.scale(i*.38)).add(0,.28,0),b=c.add(u.scale(i*.12)).add(0,-.07,0),
                    x=c.add(u.scale(i*.36)).add(0,-.26,0);
            beam(m,v,a,b,.028,VIOLET,d.alpha*.66f);beam(m,v,b,x,.024,LAVENDER,d.alpha*.82f);
        }
        crystal(m,v,c.add(n.scale(.42)),.095*s/.31,.19*s/.31,d.age*.08,DARK,VIOLET,GOLD,d.alpha*.83f);
    }
    private static void markArcs(Matrix4fc m,VertexConsumer v,Draw d){
        Vec3 c=body(d),n=flat(d.p.direction()),u=UP.cross(n).normalize();int seed=(int)(d.age/3);
        for(int i=-1;i<=1;i+=2){
            Vec3 a=c.add(u.scale(.48*i)).add(0,-.28,0),b=c.add(u.scale(.40*i)).add(0,.31,0).add(n.scale(.15));
            bolt(m,v,a,b,5,.12,.013f,d.alpha*.65f,true,seed+7*i);
        }
    }
    private static Vec3 castingPoint(Draw d){
        Vec3 n=flat(d.p.direction()),u=UP.cross(n).normalize();return d.center.add(n.scale(.42)).add(u.scale(-.38)).add(0,d.height*.62,0);
    }
    private static void casterSolid(Matrix4fc m,VertexConsumer v,Draw d){
        Vec3 c=castingPoint(d),n=d.p.direction().normalize(),u=UP.cross(flat(n)).normalize();
        double f=clamp(d.age/d.p.duration());
        for(int k=0;k<3;k++){
            Vec3 x=c.add(u.scale((k-1)*.20)).add(n.scale(.21+.54*f)).add(0,k%2==0?.10:.22,0);
            crystal(m,v,x,.085*(1-.44*f),.18*(1-.38*f),d.age*.21+k,DARK,VIOLET,LAVENDER,d.alpha*.72f);
        }
    }
    private static void casterArcs(Matrix4fc m,VertexConsumer v,Draw d){
        Vec3 c=castingPoint(d),n=d.p.direction().normalize(),u=UP.cross(flat(n)).normalize();
        double f=clamp(d.age/d.p.duration());int seed=(int)(d.age/2);
        for(int k=0;k<3;k++){
            Vec3 from=c.add(u.scale((k-1)*.26)).add(0,-.30+k*.14,0),
                    to=c.add(n.scale(.6+1.0*f)).add(u.scale((k-1)*.20)).add(0,.35+(k%2)*.15,0);
            bolt(m,v,from,to,6,.13,.025f,d.alpha*.92f,true,seed+11*k);
        }
    }
    private static void absorbSolid(Matrix4fc m,VertexConsumer v,Draw d){
        Vec3 c=body(d);double f=clamp(d.age/d.p.duration());
        int n=d.p.layers()==10?6:3;int glow=d.p.variant()==ARCANE?LAVENDER:ICE;
        for(int j=0;j<n;j++){
            double theta=j*Math.PI*2/n+d.age*.13;
            Vec3 x=c.add(radial(theta,1.10-.62*ease(f))).add(0,-.32+.45*f,0);
            crystal(m,v,x,.085,.21,d.age*.17+theta,DARK,d.p.variant()==ARCANE?VIOLET:GLACIER,glow,d.alpha*.65f);
        }
    }
    private static void absorbArcs(Matrix4fc m,VertexConsumer v,Draw d){
        Vec3 c=body(d);double f=clamp(d.age/d.p.duration());int seed=(int)(d.age/2);
        int n=d.p.layers()==10?7:4;
        for(int i=0;i<n;i++){
            double theta=i*Math.PI*2/n+.22*Math.sin(d.age*.4);
            double range=1.42-.85*ease(f);
            Vec3 from=c.add(radial(theta,range)).add(0,.76-.82*f,0),to=c.add(radial(theta+.48,.31)).add(0,-.21,0);
            bolt(m,v,from,to,7,.13,.028f,d.alpha*.94f,arcane(d.p.variant(),i),seed+13*i);
        }
    }
    private static void burstSolid(Matrix4fc m,VertexConsumer v,Draw d){
        Vec3 c=body(d),n=flat(d.p.direction());double f=clamp(d.age/d.p.duration());
        for(int j=0;j<5;j++){
            Vec3 x=c.add(radial(j*2.399,.33+1.56*ease(f))).add(n.scale(.25)).add(0,.15+.77*Math.sin(f*Math.PI),0);
            boolean arc=arcane(d.p.variant(),j);crystal(m,v,x,.12*(1-f*.68),.30*(1-.6*f),d.age*.18+j,DARK,arc?VIOLET:GLACIER,arc?LAVENDER:ICE,d.alpha*.82f);
        }
    }
    private static void burstArcs(Matrix4fc m,VertexConsumer v,Draw d){
        Vec3 c=body(d),n=flat(d.p.direction());double f=clamp(d.age/d.p.duration());int seed=(int)(d.age/2);
        for(int j=0;j<7;j++){
            double theta=j*2.39996+.41,reach=d.p.radius()*(.24+.76*ease(f))*(.60+.28*hash(j,2));
            Vec3 to=c.add(radial(theta,reach)).add(n.scale(.33)).add(0,.42+hash(j,8)*.65,0);
            bolt(m,v,c,to,6,.25,.031f,d.alpha*.97f,arcane(d.p.variant(),j),seed+j*11);
        }
    }
    private static void oreArc(Matrix4fc m,VertexConsumer v,Draw d){
        Vec3 c=d.center,to=c.add(d.p.direction().scale(d.p.radius()));
        double f=clamp(d.age/d.p.duration());int seed=(int)(d.age/2);
        bolt(m,v,c,to,12,.31,.043f,d.alpha*(1-(float)f*.30f),true,seed);
    }

    /** Each existing Frostforce layer is represented by its own real ice prism. */
    private static void frostAura(Matrix4fc m,VertexConsumer v,Draw d){
        Vec3 c=d.center;int count=d.p.layers();
        // Each crystal occupies one of ten stable slots. Removing one layer
        // removes a single slot; the rest don't jump around during decay.
        for(int j=0;j<count;j++){
            double theta=j*Math.PI*2/10+d.now*.047,
                    orbit=.69+(j%2)*.075,lev=.40+(j%2)*.44+.075*Math.sin(d.now*.12+j*2);
            Vec3 p=c.add(radial(theta,orbit)).add(0,lev*d.height,0);
            float a=d.alpha*(.68f+.12f*(float)Math.sin(d.now*.11+j));
            crystal(m,v,p,.077+.008*(j%3),.23+.04*(j%2),theta+d.now*.045,NAVY,GLACIER,ICE,a);
        }
        if(count==10){
            for(int i=-1;i<=1;i+=2){
                Vec3 p=c.add(0,d.height*.88,0).add(radial(d.now*.047+1.5*i,.65));
                crystal(m,v,p,.10,.30,d.now*.09+i,NAVY,TEAL,ICE,d.alpha*.75f);
            }
        }
    }
    private static void frostCharge(Matrix4fc m,VertexConsumer v,Draw d){
        Vec3 c=d.center;double f=clamp(d.age/d.p.duration()),r=1.12-.53*ease(f);
        int n=3+(d.p.layers()==10?3:0);
        for(int j=0;j<n;j++){
            double theta=j*Math.PI*2/n+d.age*.09;
            Vec3 x=c.add(radial(theta,r)).add(0,d.height*(.17+.37*f)+.11*Math.sin(theta*2),0);
            crystal(m,v,x,.09+.05*f,.14+.16*f,d.age*.24+j,NAVY,GLACIER,ICE,d.alpha*.86f);
            Vec3 from=x.add(0,-.30,0);beam(m,v,from,x,.022,TEAL,d.alpha*.55f);
        }
    }

    /** Frost Sovereign ward: tangible faceted frontal shield, splitting into
     * independently tumbling pieces when the damage cancellation has occurred. */
    private static void frostWard(Matrix4fc m,VertexConsumer v,Draw d){
        Vec3 n=flat(d.p.direction()),u=UP.cross(n).normalize();
        Vec3 hub=d.center.add(0,d.height*.58,0).add(n.scale(.88));
        double breakup=ease((d.age-7)/19),build=ease((d.age+1)/3),height=.47*d.height/1.8;
        // 7 interlocking hex-cut ice tiles; not a flat bubble or circular pulse.
        double[][] tiles={{0,0},{-.70,.48},{.70,.48},{-.70,-.48},{.70,-.48},{0,.97},{0,-.97}};
        for(int i=0;i<tiles.length;i++){
            double x=tiles[i][0],y=tiles[i][1],tilt=breakup*(i-3)*.30;
            Vec3 c=hub.add(u.scale(x*(1+.54*breakup))).add(UP.scale(y*height*(1+.38*breakup)-.43*breakup*breakup))
                    .add(n.scale(.10*(Math.abs(x)+Math.abs(y))+.21*breakup));
            Vec3 axis=u.scale(Math.cos(tilt)).add(n.scale(Math.sin(tilt))).normalize();
            Vec3 up=UP.scale(Math.cos(tilt*.8)).add(n.scale(Math.sin(tilt*.8))).normalize();
            hexPlate(m,v,c,axis,up,n,.42*build,.39*height/.47*build,d.alpha*(float)(1-.35*breakup),i);
        }
        if(d.age>6){
            int nChunks=9;
            for(int i=0;i<nChunks;i++){
                double theta=i*2.39996,dist=(.22+.83*breakup)*(.65+.4*hash(i,5));
                Vec3 c=hub.add(u.scale(Math.cos(theta)*dist)).add(UP.scale(Math.sin(theta)*dist-.6*breakup*breakup))
                        .add(n.scale(.10+.8*breakup));
                crystal(m,v,c,.075*(1-.46*breakup),.18*(1-.57*breakup),i+d.age*.22,NAVY,GLACIER,ICE,d.alpha*.86f);
            }
        }
    }
    private static void hexPlate(Matrix4fc m,VertexConsumer v,Vec3 c,Vec3 u,Vec3 w,Vec3 n,double r,double h,float a,int index){
        Vec3 front=c.add(n.scale(.10)),back=c.subtract(n.scale(.06));
        Vec3[] points=new Vec3[6],backs=new Vec3[6];
        for(int i=0;i<6;i++){
            double t=i*Math.PI/3;
            Vec3 edge=u.scale(Math.cos(t)*r).add(w.scale(Math.sin(t)*h));
            points[i]=front.add(edge);backs[i]=back.add(edge);
        }
        for(int i=0;i<6;i++){
            int j=(i+1)%6;
            tri(m,v,front.add(n.scale(.06)),points[i],points[j],i%2==0?GLACIER:TEAL,a*.53f);
            quad(m,v,points[i],points[j],backs[j],backs[i],NAVY,a*.70f);
            beam(m,v,points[i],points[j],.017,ICE,a*.91f);
        }
        // A real raised facet line in each tile and a shorter crystalline vein.
        Vec3 tip=front.add(n.scale(.065));
        beam(m,v,points[1],tip,.014,ICE,a*.84f);beam(m,v,tip,points[4],.013,PALE,a*.81f);
        beam(m,v,tip,front.add(u.scale(.16)).add(w.scale(.10)),.009,PALE,a*.72f);
    }
    private static void crystal(Matrix4fc m,VertexConsumer v,Vec3 c,double r,double h,double turn,int dark,int mid,int light,float a){
        Vec3 top=c.add(0,h*.86,0),bottom=c.add(0,-h*.52,0);
        for(int i=0;i<6;i++){
            double theta=turn+i*Math.PI/3,next=turn+(i+1)*Math.PI/3;
            Vec3 A=c.add(radial(theta,r)).add(0,h*.31,0),B=c.add(radial(next,r)).add(0,h*.31,0);
            Vec3 C=c.add(radial(theta,r*.91)).add(0,-h*.20,0),D=c.add(radial(next,r*.91)).add(0,-h*.20,0);
            tri(m,v,top,A,B,i%2==0?light:mid,a*.84f);
            quad(m,v,A,C,D,B,i%3==0?dark:mid,a*.84f);
            tri(m,v,bottom,D,C,i%2==0?dark:mid,a*.78f);
            if(i%2==0){beam(m,v,top,A,.012,light,a*.88f);beam(m,v,A,C,.010,light,a*.78f);}
        }
    }
    private static void bolt(Matrix4fc m,VertexConsumer v,Vec3 a,Vec3 b,int segments,double jitter,float width,float alpha,boolean arcane,int seed){
        Vec3 n=b.subtract(a).normalize();if(n.lengthSqr()<.001||alpha<=0)return;
        Vec3 u=n.cross(Math.abs(n.y)>.92?new Vec3(1,0,0):UP).normalize(),w=n.cross(u).normalize(),prev=a;
        for(int j=1;j<=segments;j++){
            double t=j/(double)segments,envelope=Math.sin(t*Math.PI);
            Vec3 x=a.lerp(b,t).add(u.scale((hash(seed,j)-.5)*jitter*2*envelope))
                    .add(w.scale((hash(j,seed+12)-.5)*jitter*2*envelope));
            LightningVisuals.segment(m,v,prev,x,width*(1-.38f*j/segments),alpha,arcane);prev=x;
        }
    }
    private static void beam(Matrix4fc m,VertexConsumer v,Vec3 a,Vec3 b,double w,int color,float alpha){
        Vec3 dir=b.subtract(a);if(dir.lengthSqr()<1e-8||alpha<=0)return;
        Vec3 n=dir.normalize(),q=n.cross(Math.abs(n.y)>.93?new Vec3(1,0,0):UP).normalize().scale(w),t=n.cross(q).normalize().scale(w);
        quad(m,v,a.add(q),a.subtract(q),b.subtract(q),b.add(q),color,alpha);
        quad(m,v,a.add(t),a.subtract(t),b.subtract(t),b.add(t),color,alpha);
    }
    private static void tri(Matrix4fc m,VertexConsumer v,Vec3 a,Vec3 b,Vec3 c,int color,float alpha){quad(m,v,a,b,c,c,color,alpha);}
    private static void quad(Matrix4fc m,VertexConsumer v,Vec3 a,Vec3 b,Vec3 c,Vec3 d,int color,float alpha){
        float r=((color>>16)&255)/255f,g=((color>>8)&255)/255f,bl=(color&255)/255f,op=Math.clamp(alpha,0f,1f);
        vertex(m,v,a,r,g,bl,op);vertex(m,v,b,r,g,bl,op);vertex(m,v,c,r,g,bl,op);vertex(m,v,d,r,g,bl,op);
    }
    private static void vertex(Matrix4fc m,VertexConsumer v,Vec3 p,float r,float g,float b,float a){v.addVertex(m,(float)p.x,(float)p.y,(float)p.z).setColor(r,g,b,a);}
}

