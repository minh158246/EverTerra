package com.everterra.next.client;

import com.everterra.next.mining.ApeironSpatialGate;
import com.everterra.next.mining.OlympianWeapons;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import java.util.*;
import static com.everterra.next.client.ApeironGeometry.*;

/** World-anchored split-open spatial fracture with depth banks, stars,
 * branching luminous edges and floating debris. No flat billboard. */
public final class ApeironSpatialGateClient {
    private static KeyMapping key;
    private static ClientLevel active;
    private static final LinkedHashMap<GateKey,Effect> EFFECTS=new LinkedHashMap<>();
    private static long renderedFrames;
    private static final LinkedHashMap<Integer,Passage> PASSAGES=new LinkedHashMap<>();
    private record Passage(ApeironSpatialGate.Transit packet,long born){}
    private record GateKey(int owner,int serial,int side){}
    private record Effect(ApeironSpatialGate.Visual packet,long born,double initial){}
    private ApeironSpatialGateClient(){}
    public static String keyLabel(){return key==null?"H":key.getTranslatedKeyMessage().getString();}
    public static long renderedFrames(){return renderedFrames;}
    public static void register(){
        var category=KeyMapping.Category.register(Identifier.fromNamespaceAndPath("everterra_next","apeiron_travel"));
        key=KeyMappingHelper.registerKeyMapping(new KeyMapping("key.everterra_next.apeiron_spatial_gate",InputConstants.Type.KEYBOARD,InputConstants.KEY_H,category));
        ClientTickEvents.END_CLIENT_TICK.register(mc->{
            touch(mc.level);
            if(active!=null){
                EFFECTS.values().removeIf(e->active.getGameTime()-e.born>e.packet.duration());
                PASSAGES.values().removeIf(e->active.getGameTime()-e.born>ApeironSpatialGate.TRANSIT_TICKS);
            }
            boolean pressed=false;while(key.consumeClick())pressed=true;
            if(!pressed||mc.player==null||mc.level==null||mc.gui.screen()!=null||mc.player.isSpectator()
                    ||OlympianWeapons.kind(mc.player.getMainHandItem())!=1||!ClientPlayNetworking.canSend(ApeironSpatialGate.Input.TYPE))return;
            if(mc.player.isShiftKeyDown()||mc.options.keyShift.isDown()){
                var realms=mc.player.connection.levels().stream().filter(k->!k.equals(mc.level.dimension()))
                        .sorted(Comparator.comparing(k->k.identifier().toString())).toList();
                mc.gui.setScreen(new RealmScreen(realms));return;
            }
            request("");
        });
        ClientPlayNetworking.registerGlobalReceiver(ApeironSpatialGate.Visual.TYPE,(p,ctx)->{
            ClientLevel l=ctx.client().level;
            if(l==null||!p.valid()||!l.dimension().identifier().toString().equals(p.dimension()))return;
            touch(l);
            GateKey k=new GateKey(p.owner(),p.serial(),p.side());
            Effect before=EFFECTS.get(k);if(before!=null&&before.packet.closing()&&!p.closing())return;
            double initial=1;
            if(p.closing()&&before!=null)initial=before.packet.closing()?before.initial:opening(false,Math.max(0,l.getGameTime()-before.born),before.packet.duration());
            EFFECTS.put(k,new Effect(p,l.getGameTime()-p.age(),initial));
            while(EFFECTS.size()>48)EFFECTS.remove(EFFECTS.keySet().iterator().next());
        });
        ClientPlayNetworking.registerGlobalReceiver(ApeironSpatialGate.Transit.TYPE,(p,ctx)->{
            ClientLevel l=ctx.client().level;
            if(l==null||!p.valid()||!l.dimension().identifier().toString().equals(p.dimension()))return;
            touch(l);PASSAGES.put(p.serial(),new Passage(p,l.getGameTime()));
            while(PASSAGES.size()>16)PASSAGES.remove(PASSAGES.keySet().iterator().next());
        });
        LevelRenderEvents.COLLECT_SUBMITS.register(ctx->{
            if(active==null||active!=Minecraft.getInstance().level||(EFFECTS.isEmpty()&&PASSAGES.isEmpty()))return;
            var camera=ctx.levelState().cameraRenderState;Vec3 cam=camera.pos;
            double time=active.getGameTime()+camera.cameraEntityPartialTicks;
            var visible=EFFECTS.values().stream().filter(e->e.packet.foot().distanceToSqr(cam)<90*90)
                    .sorted(Comparator.comparingDouble(e->e.packet.foot().distanceToSqr(cam))).limit(8).toList();
            if(visible.isEmpty()&&PASSAGES.isEmpty())return;
            ctx.submitNodeCollector().submitCustomGeometry(ctx.poseStack(),RenderTypes.entityTranslucentEmissive(ApeironSpellVisual.MATERIAL),(pose,v)->{
                for(Effect e:visible){double age=Math.max(0,time-e.born);if(age<=e.packet.duration())draw(pose,v,e.packet,age,cam,e.initial);}
            });
            // Final hot, narrow contour uses the untextured luminous quad pass;
            // the dark textured cavity is never overdrawn by a flat disc.
            ctx.submitNodeCollector().submitCustomGeometry(ctx.poseStack(),RenderTypes.debugQuads(),(pose,v)->{
                for(Effect e:visible){double age=Math.max(0,time-e.born);if(age<=e.packet.duration())drawRim(pose,v,e.packet,age,cam,e.initial);}
                for(Passage p:PASSAGES.values()){
                    double age=Math.max(0,time-p.born);
                    if(age<=ApeironSpatialGate.TRANSIT_TICKS)drawPassage(pose,v,p.packet,age,cam);
                }
            });
        });
    }
    private static void touch(ClientLevel world){if(active!=world){active=world;EFFECTS.clear();PASSAGES.clear();}}
    private static void request(String destination){
        if(ClientPlayNetworking.canSend(ApeironSpatialGate.Input.TYPE))ClientPlayNetworking.send(new ApeironSpatialGate.Input(destination));
    }
    static double opening(boolean closing,double age,int duration){
        return closing?1-ease(duration==ApeironSpatialGate.ARRIVAL_TICKS?Math.max(0,(age-9)/(duration-9)):age/duration):ease(age/ApeironSpatialGate.OPEN_TICKS)*Math.max(0,Math.min(1,(duration-age)/8));
    }
    static void draw(PoseStack.Pose pose,VertexConsumer out,ApeironSpatialGate.Visual p,double age,Vec3 cam,double initial){
        double open=opening(p.closing(),age,p.duration())*(p.closing()?initial:1);if(open<=.003)return;
        Vec3 c=p.foot().subtract(cam).add(0,1.76,0),axis=flat(p.normal());
        // Same vertical plane from either side, never rotated into a billboard.
        Vec3 outward=axis.dot(c)>0?axis.scale(-1):axis;
        Plane vertical=new Plane(Y,outward.cross(Y).normalize(),outward);
        Vec3 side=vertical.v();int seed=p.serial()*17+p.side()*137;
        int edge=p.realm()?GOLD:ICE,deep=p.realm()?0x382359:COBALT;
        int interior=p.realm()?0x742d83:INDIGO;
        if(p.realm()){
            if(p.target().equals("minecraft:the_nether")){edge=0xffb476;deep=0x632038;interior=0xde315c;}
            else if(p.target().equals("minecraft:the_end")){edge=0xc5b1ff;deep=0x392260;interior=0x8664e1;}
            else if(p.target().equals("minecraft:overworld")){edge=0x95e0ec;deep=0x1e416a;interior=0x4ba7b1;}
        }
        double breathe=.975+.025*Math.sin(age*.19+seed);
        double length=(.16+1.69*Math.sqrt(open))*breathe,halfWidth=(.035+.94*open)*breathe;
        double cameraDistance=c.length();
        Mesh g=new Mesh(pose,out,.96f,age,cam,cameraDistance);
        // A pinprick becomes a vertical filament, then the banks tear apart.
        if(open<.82)g.beam(c.subtract(Y.scale(length*.99)),c.add(Y.scale(length*.99)),.012+.014*open,WHITE,(float)(.88*(1-ease(open/.82))),5);
        g.rift(c,vertical,length,halfWidth,Math.max(.012,open),age,edge,deep,.97f,seed);
        if(open>.25){
            for(int j=0;j<16;j++){
                double y=(hash(j,seed)-.5)*length*1.38;
                double envelope=Math.sqrt(Math.max(0,1-y*y/(length*length)));
                double tx=(hash(j+21,seed)-.5)*halfWidth*1.04*envelope;
                Vec3 s=c.add(Y.scale(y)).add(side.scale(tx)).subtract(outward.scale(.20+.46*hash(seed,j)));
                double r=.017+.026*hash(j+8,seed);
                g.beam(s.subtract(Y.scale(r)),s.add(Y.scale(r)),r*.23,WHITE,.8f,4);
                g.beam(s.subtract(side.scale(r)),s.add(side.scale(r)),r*.23,mix(edge,WHITE,.38),.8f,4);
            }
            for(int j=0;j<8;j++){
                double sign=j%2==0?-1:1;
                double y=(hash(seed,j)-.5)*length*1.86;
                double env=Math.sqrt(Math.max(.02,1-y*y/(length*length)));
                double spread=halfWidth*(1.08+.31*hash(seed,j+7))*env;
                double flow=Math.sin(age*.09+j*1.8)*.13;
                Vec3 s=c.add(Y.scale(y+flow)).add(side.scale(sign*spread))
                        .add(outward.scale(.17+.21*Math.sin(age*.12+j)));
                g.crystal(s,unit(Y.add(side.scale(sign*.42))),(.027+.025*hash(j,seed))*open,
                        (.12+.09*hash(seed,j+4))*open,age*.11+j,seed+j,OBSIDIAN,edge,.88f);
            }
            for(int j=0;j<3;j++){
                double y=(.22+.23*j)*length,phase=.5+.5*Math.sin(age*.19+j*1.9);
                Vec3 start=c.add(Y.scale(y)).add(side.scale(halfWidth*.76));
                Vec3 bend=start.add(side.scale(.15+.24*phase)).add(Y.scale(.12));
                Vec3 end=bend.add(side.scale(.28)).add(outward.scale(.14)).add(Y.scale(.17));
                g.beam(start,bend,.018*open,edge,.74f,4);g.beam(bend,end,.012*open,mix(edge,interior,.36),.57f,4);
                Vec3 s=c.subtract(Y.scale(y)).subtract(side.scale(halfWidth*.76));
                Vec3 b=s.subtract(side.scale(.16+.22*phase)).subtract(Y.scale(.10));
                g.beam(s,b,.017*open,edge,.72f,4);g.beam(b,b.subtract(side.scale(.28)).add(outward.scale(.16)).subtract(Y.scale(.12)),.009*open,mix(edge,interior,.38),.5f,4);
            }
        }
        renderedFrames++;
    }

    /** Same coordinates as the native torn bank, slightly raised to leave the
     * star aperture unobstructed. Brightness is independent of atlas tint. */
    static void drawRim(PoseStack.Pose pose,VertexConsumer out,ApeironSpatialGate.Visual p,double age,Vec3 cam,double initial){
        double open=opening(p.closing(),age,p.duration())*(p.closing()?initial:1);
        if(open<.015)return;
        Vec3 c=p.foot().subtract(cam).add(0,1.76,0),axis=flat(p.normal()),outward=axis.dot(c)>0?axis.scale(-1):axis;
        Vec3 side=outward.cross(Y).normalize();int seed=p.serial()*17+p.side()*137;
        double breathe=.975+.025*Math.sin(age*.19+seed),root=Math.sqrt(open);
        double length=(.16+1.69*root)*breathe,halfWidth=(.035+.94*open)*breathe;
        double breadth=halfWidth*root,reach=length*(.35+.65*root),dist=c.length();
        float alpha=(float)(.98*ease((dist-.28)/1.18));
        Mesh mesh=new Mesh(pose.pose(),out,alpha);
        int energy=p.realm()?GOLD:p.side()==1?0x5dffde:0x779fff;
        if(p.realm()){
            if(p.target().equals("minecraft:the_nether"))energy=0xff9d62;
            else if(p.target().equals("minecraft:the_end"))energy=0xb39bff;
            else if(p.target().equals("minecraft:overworld"))energy=0x7deafa;
        }
        int n=84;
        Vec3[] previous={null,null};
        for(int j=0;j<=n;j++){
            double f=j/(double)n,u=2*f-1,e=Math.pow(Math.max(0,Math.sin(f*Math.PI)),.49);
            double corr=.66*Math.sin(u*29+seed*.39)+.22*Math.sin(u*59-age*.08+seed*.13);
            double w=breadth*e*(.95+.16*Math.sin(u*8+seed)+.095*Math.sin(u*19+age*.07)+.040*corr);
            Vec3 mid=c.add(Y.scale(u*reach)).add(side.scale(breadth*e*(.20*Math.sin(u*4+seed)+.074*Math.sin(u*12+age*.04))))
                    .add(outward.scale(breadth*.057*e*Math.sin(u*7+age*.055)+.016+w*.085));
            for(int k=0;k<2;k++){
                double sign=k==0?-1:1;
                Vec3 lip=mid.add(side.scale(sign*w*(k==0?.91+.056*corr:1.04-.052*corr)));
                if(previous[k]!=null){
                    double pulse=Math.pow(.5+.5*Math.sin(age*.45-f*9.5+k*2.2),4);
                    double radius=(.022+.022*pulse)*open;
                    Vec3 p0=previous[k],p1=lip;
                    // Broad violet penumbra, narrow prismatic edge, and incandescent white core.
                    mesh.beam(p0.add(side.scale(sign*.041)),p1.add(side.scale(sign*.041)),radius*2.0,0x322074,.56f,4);
                    mesh.beam(p0.add(side.scale(sign*.024)),p1.add(side.scale(sign*.024)),radius*1.5,mix(energy,0x8a45ee,.48),.76f,4);
                    mesh.beam(previous[k],lip,radius,energy,.82f,4);
                    mesh.beam(previous[k].add(outward.scale(.009)),lip.add(outward.scale(.009)),radius*.62,
                            mix(energy,WHITE,.68+.29*pulse),.96f,4);
                }
                if(j>3&&j<n-3&&j%11==k*4&&open>.35){
                    double reachBranch=(.18+.29*hash(j+k,seed))*open;
                    Vec3 p0=lip,p1=lip.add(side.scale(sign*reachBranch*.5)).add(Y.scale(.08*Math.sin(j+age*.17))).add(outward.scale(.11));
                    Vec3 p2=p1.add(side.scale(sign*reachBranch*.5)).add(Y.scale(.10+.10*Math.sin(j*.8))).add(outward.scale(-.07));
                    mesh.beam(p0,p1,.012*open,mix(energy,WHITE,.55),.9f,4);
                    mesh.beam(p1,p2,.008*open,energy,.76f,4);
                    mesh.beam(p1,p1.add(Y.scale(-.13*open)).add(side.scale(sign*.17*open)),.006*open,0xa88aff,.64f,4);
                }
                previous[k]=lip;
            }
        }
    }
    /** A thin traveling comet and broken arrival arches, grounded in actual server passage.
     * Camera-local fade avoids a solid flash through the player eye. */
    static void drawPassage(PoseStack.Pose pose,VertexConsumer out,ApeironSpatialGate.Transit p,double age,Vec3 cam){
        Vec3 a=p.from().subtract(cam).add(0,1.02,0),b=p.to().subtract(cam).add(0,1.02,0);
        Vec3 axis=unit(b.subtract(a)),side=flat(p.normal()).cross(Y).normalize(),front=flat(p.normal());
        double life=1-ease(age/ApeironSpatialGate.TRANSIT_TICKS);
        Mesh mesh=new Mesh(pose.pose(),out,1f);
        double progress=ease(age/7.0),end=Math.min(1,progress),start=Math.max(0,end-.28);
        if(age<12&&end>start){
            for(int i=0;i<30;i++){
                double t0=start+(end-start)*i/30,t1=start+(end-start)*(i+1)/30;
                Vec3 s=a.add(b.subtract(a).scale(t0)).add(side.scale(.17*Math.sin(t0*20))).add(Y.scale(.18*Math.sin(t0*19)));
                Vec3 e=a.add(b.subtract(a).scale(t1)).add(side.scale(.17*Math.sin(t1*20))).add(Y.scale(.18*Math.sin(t1*19)));
                float fade=(float)(life*ease(Math.min(s.length(),e.length())/.95)*(i+1)/30);
                mesh.beam(s,e,.042,0x6b60e8,fade*.68f,4);mesh.beam(s,e,.014,0xc7ffff,fade,4);
            }
        }
        if(age<21)for(int k=0;k<4;k++){
            double f=ease(age/13.0),rad=.55+1.55*f+k*.13;
            Vec3 prev=null;
            for(int j=0;j<=32;j++){
                double ang=-1.18+j*2.36/32+k*.17;
                Vec3 x=b.add(front.scale(rad*Math.cos(ang))).add(side.scale(rad*Math.sin(ang))).add(Y.scale((k-1.5)*.31+.22*Math.sin(ang*2+age*.12)));
                if(prev!=null){float alpha=(float)(life*Math.sin(j*Math.PI/33)*ease(Math.min(prev.length(),x.length())/.85));
                    mesh.beam(prev,x,.020*(.5+life),0x7167ff,alpha,4);
                    mesh.beam(prev,x,.008,0xbfffff,alpha,4);}
                prev=x;
            }
        }
    }

    /** Choices are precisely the server-advertised dimensions, not arbitrary coordinates. */
    public static final class RealmScreen extends Screen {
        private final List<ResourceKey<Level>> realms;
        private int page;
        RealmScreen(List<ResourceKey<Level>> realms){super(Component.literal("Apeiron - Realm Gate"));this.realms=List.copyOf(realms);}
        private int rows(){return Math.max(1,Math.min(7,(height-104)/24));}
        @Override protected void init(){
            int rows=rows(),pages=Math.max(1,(realms.size()+rows-1)/rows);page=Math.clamp(page,0,pages-1);
            int wid=Math.min(width-16,230),x=(width-wid)/2,y=53;
            for(int i=page*rows;i<Math.min(realms.size(),(page+1)*rows);i++){
                var realm=realms.get(i);String id=realm.identifier().toString();
                addRenderableWidget(Button.builder(Component.literal(label(id)),b->{request(id);onClose();})
                        .bounds(x,y+(i-page*rows)*24,wid,20).build());
            }
            if(pages>1){
                var prev=addRenderableWidget(Button.builder(Component.literal("<"),b->{page--;rebuildWidgets();}).bounds(x,height-47,38,20).build());
                prev.active=page>0;
                var next=addRenderableWidget(Button.builder(Component.literal(">"),b->{page++;rebuildWidgets();}).bounds(x+wid-38,height-47,38,20).build());
                next.active=page+1<pages;
            }
            addRenderableWidget(Button.builder(Component.literal("Cancel"),b->onClose()).bounds((width-82)/2,height-24,82,20).build());
        }
        @Override public void extractRenderState(GuiGraphicsExtractor g,int mouseX,int mouseY,float partial){
            super.extractRenderState(g,mouseX,mouseY,partial);
            g.centeredText(font,title,width/2,11,0xffe1c4ff);
            g.centeredText(font,"Choose a realm, then walk into the opening.",width/2,28,0xffdce7ff);
            if(realms.isEmpty())g.centeredText(font,"No other realms available on this server.",width/2,62,0xffe5adac);
            else if(realms.size()>rows())g.centeredText(font,(page+1)+"/"+((realms.size()+rows()-1)/rows()),width/2,height-40,0xffdce7ff);
        }
        @Override public boolean isPauseScreen(){return false;}
        private static String label(String id){return switch(id){case "minecraft:overworld"->"Overworld";case "minecraft:the_nether"->"Nether";case "minecraft:the_end"->"The End";default->id;};}
    }
}
