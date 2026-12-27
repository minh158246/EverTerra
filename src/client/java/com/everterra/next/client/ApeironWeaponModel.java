package com.everterra.next.client;

import com.everterra.next.mining.OlympianCastPosePayload;
import com.everterra.next.mining.OlympianWeapons;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import java.util.HashMap;
import java.util.Map;
import static com.everterra.next.client.ApeironGeometry.*;

/** Real 3D replacement for the original orb. Each individual shell fragment is
 * interpolated between orbital idle and the cast's six distinct manifestations.
 * The renderer owns no combat state: cast-start is server-authoritative. */
public final class ApeironWeaponModel {
    public static final RenderStateDataKey<State> STATE=RenderStateDataKey.create(()->"everterra:apeiron_model");
    public enum Form { CORE, GENESIS, ANNIHILATION, VOID, FRACTURE, REALITY, ABSOLUTE }
    private record Cast(int mode,int duration,int release,long born){}
    private record Seen(long equipped,long last){}
    public record State(ItemDisplayContext context,double tick,int mode,double age,int duration,int release,double equip,Vec3 inertia){}
    private static final int N=18;
    private static final Identifier MATERIAL=Identifier.fromNamespaceAndPath("everterra_next","textures/item/apeiron_material.png");
    private static final Vec3 C=Vec3.ZERO;
    private static ClientLevel world;
    private static final Map<Integer,Cast> CASTS=new HashMap<>();
    private static final Map<Integer,Seen> SEEN=new HashMap<>();
    private static final long[] frames=new long[12];
    private static long idleFrames;
    private ApeironWeaponModel(){}
    public static long geometryFrames(int mode){return mode<0?idleFrames:frames[Math.clamp(mode,0,11)];}
    private static void touch(ClientLevel l){if(world!=l){world=l;CASTS.clear();SEEN.clear();}}
    public static void cast(OlympianCastPosePayload p,long tick){
        var mc=Minecraft.getInstance();touch(mc.level);
        if(p.kind()==1&&p.mode()>=0&&p.mode()<12){CASTS.put(p.entity(),new Cast(p.mode(),p.duration(),p.release(),tick));}
    }
    public static void cancel(int entityId){CASTS.remove(entityId);}
    public static State state(ItemStack stack,ItemDisplayContext ctx,ItemOwner owner){
        if(OlympianWeapons.kind(stack)!=1)return null;
        var mc=Minecraft.getInstance();touch(mc.level);
        // A baked three-dimensional fallback provides inventory icon/cache compatibility.
        if(mc.level==null||ctx==ItemDisplayContext.GUI)return null;
        var entity=owner==null?null:owner.asLivingEntity();
        if(entity==null&&ctx.firstPerson())entity=mc.player;
        int id=entity==null?-1:entity.getId();long now=world.getGameTime();
        CASTS.entrySet().removeIf(e->now-e.getValue().born>e.getValue().duration+10);
        SEEN.entrySet().removeIf(e->now-e.getValue().last>160);
        Seen seen=SEEN.get(id);
        long equipped=seen==null||now-seen.last>8?now:seen.equipped;SEEN.put(id,new Seen(equipped,now));
        double t=now+mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Cast c=CASTS.get(id);
        Vec3 drift=entity==null?Vec3.ZERO:entity.getDeltaMovement();
        return new State(ctx,t,c==null?-1:c.mode,c==null?0:Math.max(0,t-c.born),c==null?1:c.duration,c==null?1:c.release,ease((t-equipped+1)/14),drift);
    }
    public static boolean submit(PoseStack pose,SubmitNodeCollector nodes,State state){
        if(state==null)return false;
        float side=state.context.leftHand()?-1:1;
        pose.pushPose();
        if(state.context.firstPerson()){
            pose.translate(-.065*side,.20,.07);
            pose.rotateDegrees(Axis.YP,-21*side);pose.rotateDegrees(Axis.XP,11);
            pose.scale(.67f,.67f,.67f);
        }else if(state.context==ItemDisplayContext.GROUND){
            pose.translate(0,.12,0);pose.scale(.48f,.48f,.48f);
        }else if(state.context==ItemDisplayContext.FIXED){
            pose.rotateDegrees(Axis.YP,-18);pose.scale(.86f,.86f,.86f);
        }else{
            pose.translate(0,.24,.06);pose.rotateDegrees(Axis.YP,-26*side);pose.rotateDegrees(Axis.XP,18);
            pose.scale(.76f,.76f,.76f);
        }
        if(side<0)pose.scale(-1,1,1);
        nodes.submitCustomGeometry(pose,RenderTypes.entityTranslucentEmissive(MATERIAL),(p,v)->draw(new Mesh(p,v,1),state));
        pose.popPose();
        return true;
    }
    /** Used only by the H-cast third-person held-item layer. The caller
     * places the actual model at the midpoint of the two posed palms.
     * The ordinary third-person hand offset must NOT be applied twice. */
    public static boolean submitGateCradle(PoseStack pose,SubmitNodeCollector nodes,State state){
        if(state==null||state.context.firstPerson()||state.context==ItemDisplayContext.GUI)return false;
        nodes.submitCustomGeometry(pose,RenderTypes.entityTranslucentEmissive(MATERIAL),(p,v)->draw(new Mesh(p,v,1),state));
        return true;
    }
    public static Form form(int mode){
        return switch(mode){case 0,5->Form.GENESIS;case 3->Form.ANNIHILATION;case 2->Form.VOID;
            case 4,8->Form.FRACTURE;case 1,7,9->Form.REALITY;case 6,10,11->Form.ABSOLUTE;default->Form.CORE;};
    }
    private static final int[][] PALETTES={
        {OBSIDIAN,SILVER,GOLD},{COBALT,ICE,WHITE},{BLACK,CRIMSON,ORANGE},{BLACK,INDIGO,SILVER},
        {COBALT,CYAN,WHITE},{0x40345a,MAGENTA,ICE},{BLACK,CRIMSON,GOLD}
    };
    private static double shapeBlend(State s){
        if(s.mode<0)return 0;
        // Anticipation, physical separation, acceleration, hold, smooth recovery.
        double grow=ease(s.age/Math.max(10,s.release-2));
        double recover=1-ease((s.age-Math.max(s.release+8,s.duration*.72))/Math.max(10,s.duration*.28));
        return grow*recover;
    }
    private static Vec3 idle(int i,double tick){
        double y=1-2*(i+.5)/N,a=i*GOLDEN+tick*(i%2==0?.019:-.023);
        Vec3 p=dir(a,y).scale(.39+.025*Math.sin(tick*.09+i*1.6));
        return new Vec3(p.x+.020*Math.sin(tick*.11+i*2),p.y+.027*Math.cos(tick*.095+i),p.z+.023*Math.sin(tick*.07+i*1.4));
    }
    private static Vec3 target(Form form,int i,double t,int mode){
        double a=i*GOLDEN+t*.04;
        return switch(form){
            case CORE->idle(i,t);
            case GENESIS->{
                if(i<6)yield new Vec3((i%2==0?1:-1)*(.14-.014*i),.57+i*.059,Math.sin(i*2)*.055);
                if(i<12)yield new Vec3(Math.sin(a)*.066,-.58+(i-6)*.18,Math.cos(a)*.066);
                yield new Vec3(Math.cos(a)*.20,.40+.08*Math.sin(i*2+t*.04),Math.sin(a)*.20);
            }
            case ANNIHILATION->{
                if(i<12){int r=i/3,k=i%3;yield new Vec3((k-1)*(.18+.03*r),.15+r*.22,Math.sin(i*1.5)*.07);}
                yield new Vec3(Math.sin(a)*.1,-.48+(i-12)*.12,Math.cos(a)*.06);
            }
            case VOID->dir(a,1-2*(i+.5)/N).scale(.18+.045*Math.sin(t*.19+i));
            case FRACTURE->{
                int sign=i%2==0?1:-1,j=i/2;
                double yy=-.17+j*.092;yield new Vec3(sign*(.29+.12*Math.sin(j*.45)),yy,.10*Math.sin(j*.7));
            }
            case REALITY->{
                double theta=a+(mode==9?.6*Math.sin(t*.25+i):0);
                yield new Vec3(Math.cos(theta)*(.22+.09*Math.sin(i)),(i/6-1)*.16+.07*Math.sin(theta),Math.sin(theta)*.28);
            }
            case ABSOLUTE->{
                if(mode==10){int sign=i%2==0?1:-1;yield new Vec3(sign*.30+.16*Math.cos(a),.14*Math.sin(a),.16*Math.sin(a));}
                yield dir(a*.9,1-2*(i+.5)/N).scale(.56+.08*Math.sin(t*.11+i));
            }
        };
    }
    private static int[] palette(State s,Form form){
        int[] base=PALETTES[form.ordinal()];
        if(s.mode==5)return new int[]{0xc2baa1,MINT,GOLD};
        if(s.mode==6)return new int[]{0x11354b,0x38d8d1,MAGENTA};
        if(s.mode==7)return new int[]{0x64727b,GOLD,WHITE};
        if(s.mode==8)return new int[]{BLACK,CRIMSON,WHITE};
        if(s.mode==10)return new int[]{BLACK,CRIMSON,GOLD};
        return base;
    }
    private static void draw(Mesh g,State s){
        double t=s.tick;Form form=form(s.mode);double transform=shapeBlend(s);
        if(s.mode<0)idleFrames++;else frames[Math.clamp(s.mode,0,11)]++;
        int[] pal=palette(s,form);double equip=Math.max(.04,s.equip);
        boolean first=s.context.firstPerson();
        double cap=first?.69:.86;
        // Compact first-person manifestation; the full-scale silhouette manifests at the spell target.
        double compression=s.mode==2?1-.4*transform:1;
        double recoil=s.mode<0?0:Math.exp(-Math.max(0,s.age-s.release)/4.0)*(s.age>=s.release?.045:0);
        Vec3 center=C.add(0,.026*Math.sin(t*.09)-recoil,0).subtract(new Vec3(s.inertia.x*.08,s.inertia.y*.08,s.inertia.z*.08));
        double birth=.11*(.8+.2*Math.sin(t*.11))*equip*compression;
        g.sphere(center,birth,BLACK,1,14,8,t*.025);
        g.sphere(center.add(.012*Math.cos(t*.3),.007*Math.sin(t*.2),.009),birth*.48,mix(GOLD,pal[2],transform),1,12,6,t*.05);
        // Internal stars and creation/annihilation seed; bounded individual solid geometry.
        for(int i=0;i<7;i++){
            double phase=.5+.5*Math.sin(t*.12+i*1.83),a=i*GOLDEN+t*(i%2==0?.07:-.06);
            Vec3 at=center.add(dir(a,1-2*(i+.5)/7).scale((.075+.11*phase)*equip*compression));
            g.crystal(at,dir(a,.3),.011*phase+.005,.022*phase+.012,t*.05+i,i,mix(OBSIDIAN,pal[0],transform),mix(WHITE,pal[1],transform),.85f);
            if(i%2==0)g.beam(center.lerp(at,.36),at,.006*(.4+phase),mix(MINT,pal[1],transform),.50f,4);
        }
        for(int i=0;i<N;i++){
            Vec3 p=idle(i,t),q=target(form,i,t,s.mode);
            double side=transform*envelope(sat(s.age/Math.max(1,s.release)))*(.09+.03*Math.sin(i*1.6));
            Vec3 point=p.lerp(q,transform).add(dir(i*GOLDEN+t*.08,Math.sin(i*.7)*.65).scale(side));
            if(point.length()>cap)point=point.normalize().scale(cap);
            point=point.scale(equip);
            Vec3 axis=unit(point.add(Math.sin(t*.06+i)*.045,.06*Math.cos(i*1.7+t*.04),.02));
            double dissol=.80+.20*Math.sin(t*.11+i*2.6);
            double size=(.082+.019*hash(i,7))*equip*dissol;
            double ht=(.12+.045*hash(i,11))*equip;
            if(form==Form.GENESIS||form==Form.ANNIHILATION||form==Form.FRACTURE)ht*=1+.42*transform;
            int dark=mix(i%4==0?0x494154:OBSIDIAN,pal[0],transform),bright=mix(i%3==0?GOLD:i%3==1?ICE:MAGENTA,pal[1],transform);
            if(s.mode==10&&i%2==0){dark=mix(dark,0xaa947c,transform);bright=mix(bright,MINT,transform);}
            g.crystal(center.add(point),axis,size,ht,t*(i%2==0?.035:-.042)+i*.7,i,dark,bright,1);
            if(i%3==0){
                Vec3 a=center.add(point.scale(.87)),b=center.add(point.scale(.54)).add(axis.scale(.024));
                g.beam(a,b,.006+transform*.005,mix(bright,WHITE,.42),.68f,4);
            }
        }
        // Deliberately incomplete, tilted, independently moving orbits. Not clock rings.
        for(int j=0;j<3;j++){
            Plane p=tilt(t*(j%2==0?.018:-.025)+j*2.1,.55+j*.51+.17*Math.sin(t*.041+j));
            double radius=(.27+j*.065)*equip*(s.mode==2?compression:1);
            double start=t*(j%2==0?.08:-.055)+j*.71,span=2.2+.56*Math.sin(t*.04+j*1.6);
            g.orbit(center,p,radius,.009*(1+transform),start,span,t,mix(j==1?MINT:SILVER,pal[2],transform),.78f,18);
        }
        if(transform>.05){
            int arc=pal[2];float a=(float)transform;
            if(form==Form.GENESIS){g.beam(center.add(0,-.54,0),center.add(0,.62,0),.025,arc,a,6);g.crystal(center.add(0,.57,0),Y,.15*a,.28*a,t*.1,3,COBALT,WHITE,a);}
            else if(form==Form.ANNIHILATION){g.beam(center.add(0,-.46,0),center.add(0,.61,0),.044,CRIMSON,a,6);g.crystal(center.add(.04,.34,0),Y,.20*a,.42*a,t*.06,11,BLACK,ORANGE,a);}
            else if(form==Form.VOID){g.sphere(center,.16*transform,BLACK,a,16,8,t*.03);g.spiral(center,tilt(t*.07,.9),.30, .06,t*.14,1.2,.018,SILVER,a,22,true);}
            else if(form==Form.FRACTURE){for(int k:new int[]{-1,1})g.orbit(center.add(k*.18,0,0),tilt(k*.7,1.42),.26*transform,.026,k*.7,3.9,t,ICE,a,20);}
            else if(form==Form.REALITY){for(int k=0;k<4;k++)g.crystal(center.add(dir(t*.08+k*TAU/4,.25).scale(.28)),Y,.045*a,.095*a,t*.15+k,k,MAGENTA,SILVER,a);}
            else if(form==Form.ABSOLUTE){g.spiral(center,tilt(t*.025,1.15),.48*transform,.12,t*.12,1.1,.018,CYAN,a,24,true);}
        }
    }
}


