package com.everterra.next.client;

import com.everterra.next.mining.OlympianPoseidonReborn;
import com.everterra.next.mining.OlympianSpellVisualPayload;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;
import java.util.*;
import static com.everterra.next.mining.OlympianPoseidonReborn.*;

/** Actual native animated Minecraft water atlas on dense, shaded 3-D water
 * volumes: tapered sea-serpent and leviathan bodies, rolling tsunami shell,
 * and foam edges. No screen-space sprites or generic colored rings. */
public final class OlympianPoseidonRebornVisual {
    private OlympianPoseidonRebornVisual(){}
    private record Effect(OlympianSpellVisualPayload packet,long born){}
    private static ClientLevel world;
    private static final List<Effect> ACTIVE=new ArrayList<>();
    private static volatile int quads;
    private static final Vec3 UP=new Vec3(0,1,0);
    public static int renderedQuads(){return quads;}
    public static void add(OlympianSpellVisualPayload p,ClientLevel l){
        if(p.kind()!=3||p.style()<JET||p.style()>FAULT)return;
        if(p.style()==FAULT){OlympianEarthquakeVisual.add(p,l);return;}
        touch(l);if(ACTIVE.size()>=8)ACTIVE.remove(0);ACTIVE.add(new Effect(p,l.getGameTime()));
    }
    public static double heightOffset(ClientLevel l,double x,double z,double tick){
        if(l!=world)return 0;double h=0;
        for(Effect e:ACTIVE){var p=e.packet;if(p.style()==BREAKER)
            h+=tsunamiHeight(p.center(),p.direction(),p.radius(),p.duration(),tick-e.born,x,z);}
        return Math.clamp(h,-2.5,8.5);
    }
    public static void register(){
        ClientTickEvents.END_CLIENT_TICK.register(mc->{
            touch(mc.level);if(world!=null)ACTIVE.removeIf(e->world.getGameTime()-e.born>e.packet.duration()+2);
        });
        LevelRenderEvents.COLLECT_SUBMITS.register(ctx->{
            var mc=Minecraft.getInstance();if(world==null||world!=mc.level||ACTIVE.isEmpty()){quads=0;return;}
            Vec3 camera=ctx.levelState().cameraRenderState.pos;
            double time=world.getGameTime()+ctx.levelState().cameraRenderState.cameraEntityPartialTicks;
            var active=ACTIVE.stream().filter(e->e.packet.center().distanceToSqr(camera)<128*128)
                .sorted(Comparator.comparingDouble(e->e.packet.center().distanceToSqr(camera))).limit(4).toList();
            var atlas=mc.getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS);
            var flow=atlas.getSprite(Identifier.withDefaultNamespace("block/water_flow"));
            var still=atlas.getSprite(Identifier.withDefaultNamespace("block/water_still"));
            var colors=active.stream().map(e->{
                int tint=BiomeColors.getAverageWaterColor(world,BlockPos.containing(e.packet.center()));
                return tint&0xffffff;
            }).toList();
            ctx.submitNodeCollector().submitCustomGeometry(ctx.poseStack(),RenderTypes.translucentMovingBlock(),(pose,v)->{
                int count=0;
                for(int i=0;i<active.size();i++){
                    Effect effect=active.get(i);var p=effect.packet;double age=time-effect.born;
                    if(age<0||age>p.duration()||p.style()==FAULT)continue;
                    double lod=p.center().distanceToSqr(camera)<60*60?1:.65;
                    Vec3 base=p.center().subtract(camera);
                    double fade=Math.clamp(Math.min((age+.7)/5,(p.duration()-age)/6),0,1);
                    int color=tint(colors.get(i),1.02,.05,Math.min(.94,.40+fade*.52));
                    if(p.style()==BREAKER)count+=crest(pose,v,flow,still,p,base,age,fade,color,lod);
                    else count+=serpent(pose,v,flow,still,p,base,age,fade,color,lod);
                }
                quads=count;
            });
            ctx.submitNodeCollector().submitCustomGeometry(ctx.poseStack(),RenderTypes.debugQuads(),(pose,v)->{
                for(Effect e:active){var p=e.packet;double age=time-e.born;
                    if(p.style()==FAULT&&age>=0&&age<=p.duration())fault(pose,v,p,p.center().subtract(camera),age);}
            });
        });
    }
    private static void touch(ClientLevel l){if(world!=l){world=l;ACTIVE.clear();quads=0;}}
    /** Tube centerline follows the exact server travel with a longer tapering
     * trailing body. A distinct raised dragon snout and fins are sculpted into water. */
    private static int serpent(PoseStack.Pose pose,VertexConsumer v,TextureAtlasSprite flow,TextureAtlasSprite still,
                               OlympianSpellVisualPayload p,Vec3 base,double age,double fade,int color,double lod){
        int style=p.style();double r=serpentRadius(style,p.radius());
        double f=travelFraction(style,age,p.duration());
        double length=style==JET?Math.min(5,p.radius()*.40):style==LEVIATHAN?Math.min(15,p.radius()*.73):Math.min(13,p.radius()*.65);
        double tail=Math.max(0,f-length/p.radius());
        if(f<=.002){
            // Water gathers out of the same source; small pools produce small volumes.
            return seed(pose,v,flow,base,r*Math.max(.1,fade*.90),age,color);
        }
        int along=(int)(52*lod),around=(int)(28*lod),count=0;
        Vec3[] centers=new Vec3[along+1],sides=new Vec3[along+1],normals=new Vec3[along+1];
        for(int j=0;j<=along;j++){
            double t=tail+(f-tail)*j/along;
            Vec3 c=path(style,base,p.direction(),p.radius(),t);
            Vec3 next=path(style,base,p.direction(),p.radius(),Math.min(1,t+.005));
            Vec3 prev=path(style,base,p.direction(),p.radius(),Math.max(0,t-.005));
            Vec3 axis=next.subtract(prev).normalize();
            if(axis.lengthSqr()<.001)axis=p.direction().normalize();
            Vec3 side=axis.cross(UP).normalize();if(side.lengthSqr()<.001)side=new Vec3(1,0,0);
            sides[j]=side;normals[j]=side.cross(axis).normalize();centers[j]=c;
        }
        for(int j=0;j<along;j++)for(int i=0;i<around;i++){
            double a=i*Math.TAU/around,b=(i+1)*Math.TAU/around;
            Vec3 p0=section(centers,sides,normals,j,along,a,r,style,age,fade),
                 p1=section(centers,sides,normals,j,along,b,r,style,age,fade),
                 p2=section(centers,sides,normals,j+1,along,b,r,style,age,fade),
                 p3=section(centers,sides,normals,j+1,along,a,r,style,age,fade);
            double brightness=.93+.15*Math.sin(a)+.10*Math.sin(j*.30-age*.17);
            boolean foam=style!=JET&&j>along*.65&&Math.sin(a)>.89;
            face(pose,v,foam?still:flow,p0,p1,p2,p3,foam?tint(color,1.1,.76,.91*fade):tint(color,brightness,0,.86*fade),i,j,6);
            count++;
        }
        // Prominent swept dorsal water fins, sparse high-contrast white foam caps.
        if(style!=JET){
            for(int k=0;k<6;k++){
                int j=(int)(along*(.34+k*.085)),j2=Math.min(along,j+3);
                double size=r*(.32+.75*Math.sin(k*Math.PI/7))*fade;
                Vec3 a=centers[j].add(normals[j].scale(r*.58*fade)),b=centers[j2].add(normals[j2].scale(r*.63*fade));
                Vec3 tip=a.lerp(b,.25).add(normals[j].scale(size)).add(sides[j].scale(.10*r));
                face(pose,v,still,a,b,tip,tip.add(sides[j].scale(.16*r)),tint(color,1.1,.44,.88*fade),k,0,2);count++;
            }
            // Two tapered cheek blades form a leviathan-like snout, not a plain orb.
            int head=(int)(along*.88),tipIndex=along;
            for(int sign:new int[]{-1,1}){
                Vec3 a=centers[head].add(sides[head].scale(sign*r*.47)).add(normals[head].scale(.06*r));
                Vec3 b=centers[head].add(sides[head].scale(sign*r*.91)).add(normals[head].scale(.22*r));
                Vec3 c=centers[tipIndex].add(sides[tipIndex].scale(sign*r*.15));
                Vec3 d=a.add(normals[head].scale(-.28*r));
                face(pose,v,flow,a,b,c,d,tint(color,1.04,.26,.91*fade),0,0,2);count++;
                // Bright eyes, gill slit and swept horns sculpted from the same water volume.
                Vec3 axis=centers[tipIndex].subtract(centers[head]).normalize();
                if(axis.lengthSqr()<.01)axis=p.direction().normalize();
                Vec3 outward=sides[head].scale(sign),up=normals[head];
                Vec3 eye=centers[head].add(outward.scale(r*.93)).add(up.scale(.32*r));
                Vec3 e0=eye.subtract(axis.scale(.25*r)),e1=eye.add(axis.scale(.28*r)),e2=eye.add(up.scale(.17*r)),e3=eye.subtract(up.scale(.09*r));
                face(pose,v,still,e0,e2,e1,e3,tint(color,1.1,.98,.98*fade),0,0,2);count++;
                Vec3 pupil=eye.add(outward.scale(.022*r));
                face(pose,v,still,pupil.subtract(axis.scale(.08*r)),pupil.add(up.scale(.1*r)),pupil.add(axis.scale(.09*r)),pupil.subtract(up.scale(.08*r)),tint(color,.20,0,.96*fade),0,0,2);count++;
                Vec3 horn=centers[head].add(outward.scale(.42*r)).add(up.scale(.53*r));
                Vec3 hornMid=horn.add(up.scale(.56*r)).subtract(axis.scale(.22*r)),hornTip=horn.add(up.scale(.98*r)).subtract(axis.scale(.64*r));
                face(pose,v,still,horn.add(outward.scale(.19*r)),horn.subtract(outward.scale(.13*r)),hornMid,hornMid.add(outward.scale(.075*r)),tint(color,.98,.65,.90*fade),0,0,2);count++;
                face(pose,v,still,hornMid,hornMid.add(outward.scale(.075*r)),hornTip,hornTip,tint(color,1.10,.86,.9*fade),0,0,2);count++;
            }
        }
        return count;
    }
    private static Vec3 section(Vec3[] center,Vec3[] side,Vec3[] normal,int j,int n,double theta,double r,int style,double age,double fade){
        double t=j/(double)n;
        // Tail narrow, muscular translucent body, broad jaws and pointed snout.
        double shape=style==JET?(.23+.77*Math.sin(Math.PI*t)*.85):
            Math.min(1.0,.14+t*2.6)*(t>.88?Math.max(.11,1-(t-.88)/.12*.89):(.72+.23*Math.sin(Math.PI*t)));
        if(style!=JET&&t>.76&&t<.91)shape*=1.18;
        double wobble=1+.066*Math.sin(theta*5+t*19-age*.21)+.038*Math.cos(theta*7-t*25+age*.17);
        double width=r*shape*wobble*Math.max(.25,fade);
        double tall=width*(style==JET?.75:.76);
        return center[j].add(side[j].scale(Math.cos(theta)*width)).add(normal[j].scale(Math.sin(theta)*tall));
    }
    private static int seed(PoseStack.Pose pose,VertexConsumer v,TextureAtlasSprite tex,Vec3 c,double r,double age,int color){
        int n=24,m=9,count=0;
        for(int j=0;j<m;j++)for(int i=0;i<n;i++){
            Vec3 a=bulge(c,r,i*Math.TAU/n,j/(double)m),b=bulge(c,r,(i+1)*Math.TAU/n,j/(double)m),
                d=bulge(c,r,i*Math.TAU/n,(j+1)/(double)m),e=bulge(c,r,(i+1)*Math.TAU/n,(j+1)/(double)m);
            face(pose,v,tex,a,b,e,d,color,i,j,4);count++;
        }
        return count;
    }
    private static Vec3 bulge(Vec3 c,double r,double a,double t){
        return c.add(Math.cos(a)*r*Math.cos(t*Math.PI/2),Math.sin(t*Math.PI/2)*r*.82,Math.sin(a)*r*Math.cos(t*Math.PI/2));
    }
    /** 3-dimensional crest: front slope, curling lip, hollow overhang, rolling
     * back face and foamy shoulders. Same travel speed and hit volume as server. */
    private static int crest(PoseStack.Pose pose,VertexConsumer v,TextureAtlasSprite flow,TextureAtlasSprite still,
                             OlympianSpellVisualPayload p,Vec3 base,double age,double fade,int color,double lod){
        double f=travelFraction(BREAKER,age,p.duration());boolean back=age>p.duration()-17;
        if(back)f=Math.clamp(1-(age-(p.duration()-17))/17,0,1);
        Vec3 d=flat(p.direction()),side=d.cross(UP).normalize();
        Vec3 center=base.add(d.scale(p.radius()*f));
        double w=waveWidth(p.radius()),h=waveHeight(p.radius())*Math.clamp((age+1)/10,0,1)*fade;
        if(back){d=d.scale(-1);h*=.52;}
        int span=(int)(64*lod),vertical=(int)(30*lod),count=0;
        for(int j=0;j<span;j++){
            double a=-1+2.0*j/span,b=-1+2.0*(j+1)/span;
            for(int k=0;k<vertical;k++){
                double t=k/(double)vertical,u=(k+1)/(double)vertical;
                Vec3 p0=crestPoint(center,side,d,a,t,w,h,age),p1=crestPoint(center,side,d,b,t,w,h,age),
                     p2=crestPoint(center,side,d,b,u,w,h,age),p3=crestPoint(center,side,d,a,u,w,h,age);
                boolean foam=t>.84;
                int col=foam?tint(color,1.15,.76,.96*fade):tint(color,.82+.32*Math.sin(t*Math.PI*.9),.02,.90*fade);
                face(pose,v,foam?still:flow,p0,p1,p2,p3,col,j,k,5);count++;
                // Back water wedge, connected at the crest, creating a volume rather than a sheet.
                Vec3 q0=backPoint(center,side,d,a,t,w,h,age),q1=backPoint(center,side,d,b,t,w,h,age),
                     q2=backPoint(center,side,d,b,u,w,h,age),q3=backPoint(center,side,d,a,u,w,h,age);
                face(pose,v,flow,q3,q2,q1,q0,tint(color,.80+.13*t,.02,.83*fade),j,k,5);count++;
            }
        }
        // Short foamy wind-sheared crests and layered crest scallops along the lip.
        for(int i=0;i<31;i++){
            double a=-.94+i*.06,b=a+.065;
            Vec3 c0=crestPoint(center,side,d,a,.89,w,h,age),c1=crestPoint(center,side,d,b,.89,w,h,age);
            Vec3 c2=crestPoint(center,side,d,b,1,w,h,age).add(d.scale(.22+.24*Math.sin(i*2+age*.2)));
            Vec3 c3=crestPoint(center,side,d,a,1,w,h,age).add(0,.19*h*Math.max(0,Math.sin(i*2.1-age*.24)),0);
            face(pose,v,still,c0,c1,c2,c3,tint(color,1.10,.84,.95*fade),i,0,3);count++;
        }
        return count;
    }
    private static Vec3 crestPoint(Vec3 c,Vec3 side,Vec3 d,double a,double t,double w,double h,double age){
        double edge=Math.pow(Math.clamp((1-Math.abs(a))/.24,0,1),.62);
        double ripple=.11*Math.sin(a*17-age*.23)+.05*Math.cos(a*31+age*.19);
        // Crest rises backward, rolls over into a pointed forward lip.
        double curl=h*(.08*t-.50*Math.sin(Math.PI*t)+.75*t*t*t);
        double y=h*edge*(Math.sin(t*Math.PI*.64)*1.04)+ripple*t*edge;
        return c.add(side.scale(a*w)).add(d.scale(curl+ripple*t)).add(0,y,0);
    }
    private static Vec3 backPoint(Vec3 c,Vec3 side,Vec3 d,double a,double t,double w,double h,double age){
        double edge=Math.pow(Math.clamp((1-Math.abs(a))/.24,0,1),.62);
        Vec3 tip=crestPoint(c,side,d,a,1,w,h,age);
        Vec3 tail=c.add(side.scale(a*w)).add(d.scale(-h*1.35*edge));
        double y=h*edge*Math.sin(Math.PI*t*.5)*.19;
        return tail.lerp(tip,t).add(0,y*(1-t),0);
    }
    private static int tint(int color,double brightness,double white,double alpha){
        int r=(color>>>16)&255,g=(color>>>8)&255,b=color&255;
        r=(int)Math.clamp(r*brightness*(1-white)+255*white,0,255);
        g=(int)Math.clamp(g*brightness*(1-white)+255*white,0,255);
        b=(int)Math.clamp(b*brightness*(1-white)+255*white,0,255);
        return ((int)(Math.clamp(alpha,0,1)*255)<<24)|(r<<16)|(g<<8)|b;
    }
    private static void face(PoseStack.Pose pose,VertexConsumer v,TextureAtlasSprite tex,Vec3 a,Vec3 b,Vec3 c,Vec3 d,int color,int i,int j,int tile){
        Vec3 n=b.subtract(a).cross(d.subtract(a)).normalize();if(n.lengthSqr()<.00001)n=UP;
        float u0=tex.getU((i%tile)/(float)tile),u1=tex.getU((i%tile+1)/(float)tile),
              v0=tex.getV((j%tile)/(float)tile),v1=tex.getV((j%tile+1)/(float)tile);
        vertex(pose,v,a,u0,v0,n,color);vertex(pose,v,b,u1,v0,n,color);vertex(pose,v,c,u1,v1,n,color);vertex(pose,v,d,u0,v1,n,color);
        Vec3 back=n.scale(-1);
        vertex(pose,v,d,u0,v1,back,color);vertex(pose,v,c,u1,v1,back,color);vertex(pose,v,b,u1,v0,back,color);vertex(pose,v,a,u0,v0,back,color);
    }
    private static void vertex(PoseStack.Pose pose,VertexConsumer v,Vec3 p,float u,float w,Vec3 n,int color){
        v.addVertex(pose,(float)p.x,(float)p.y,(float)p.z).setColor(color).setUv(u,w).setOverlay(OverlayTexture.NO_OVERLAY)
            .setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose,(float)n.x,(float)n.y,(float)n.z);
    }
    private static void fault(PoseStack.Pose pose,VertexConsumer v,OlympianSpellVisualPayload p,Vec3 c,double age){
        if(age<4)return;double f=Math.clamp((age-4)/(p.duration()-7),0,1),r=p.radius()*f;
        int alpha=(int)(Math.min(1,(p.duration()-age)/5)*210);
        for(int i=0;i<18;i++){
            double a=i*Math.TAU/18+.17*Math.sin(i*5.2),b=a+.12;
            Vec3 x=c.add(Math.cos(a)*r,.02,Math.sin(a)*r),y=c.add(Math.cos(b)*(r+1.6),.15,Math.sin(b)*(r+1.6));
            Vec3 z=y.add(-Math.sin(b)*.12,0,Math.cos(b)*.12),w=x.add(-Math.sin(a)*.08,0,Math.cos(a)*.08);
            for(Vec3 q:new Vec3[]{x,y,z,w})v.addVertex(pose.pose(),(float)q.x,(float)q.y,(float)q.z).setColor((alpha<<24)|0x5d4936);
        }
    }
}
