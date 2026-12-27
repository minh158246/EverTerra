package com.everterra.next.client;

import com.everterra.next.mining.OlympianSpellVisualPayload;
import com.everterra.next.mining.OlympianAstralRupture;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4fc;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Original world-space magic sigils, solid ribbons and emissive ray geometry.
 * These are actual submitted quads, not billboards, sprites or particle decals.
 * At most 32 live effects; nearest 10 render to keep dense combat bounded. */
public final class OlympianSpellVisuals {
    private static final int[] COLORS={0xe68a15,0x8018d9,0xffc21c,0x007e91,0xc91c27};
    private static final int[] CORE={0xffd477,0xda58ff,0xffffb6,0x87e9ee,0xff734c};
    private static final int MAX_SAVED=72, MAX_VISIBLE=20;
    private static final double TAU=Math.PI*2;
    private static ClientLevel active;
    private static final List<Effect> EFFECTS=new ArrayList<>();
    private static final java.util.concurrent.atomic.AtomicLongArray LEGENDARY94_DRAW=new java.util.concurrent.atomic.AtomicLongArray(40);
    private static final java.util.concurrent.atomic.AtomicLong HADES_REALM95_DRAW=new java.util.concurrent.atomic.AtomicLong();
    public static long hadesRealm95DrawCount(){return HADES_REALM95_DRAW.get();}
    public static long legendary94DrawCount(int kind,int style){return (kind==2||kind==4)&&style>=40&&style<60?LEGENDARY94_DRAW.get((kind==2?0:20)+style-40):0;}
    private static void noteLegendary94(OlympianSpellVisualPayload p){LEGENDARY94_DRAW.incrementAndGet((p.kind()==2?0:20)+p.style()-40);}

    private record Effect(OlympianSpellVisualPayload p,long born,long refreshed){Effect(OlympianSpellVisualPayload p,long born){this(p,born,born);}}
    private record Plane(Vec3 u,Vec3 v,Vec3 n) {
        Vec3 point(double a,double r,double lift){return u.scale(r*Math.cos(a)).add(v.scale(r*Math.sin(a))).add(n.scale(lift));}
    }
    private static final Plane GROUND=new Plane(new Vec3(1,0,0),new Vec3(0,0,1),new Vec3(0,1,0));
    private OlympianSpellVisuals(){}
    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(OlympianSpellVisualPayload.TYPE,(packet,context)->{
            var world=context.client().level;
            if(world==null || !packet.valid() || !world.dimension().identifier().toString().equals(packet.dimension())) return;
            touch(world);if(packet.style()==96&&(packet.kind()<2||packet.kind()==2||packet.kind()==4)){EFFECTS.removeIf(e->e.p.kind()==packet.kind()&&e.p.caster()==packet.caster()&&e.p.style()>=40);OlympianCastPoseClient.cancel(packet.caster());return;}
            if(packet.kind()==1&&packet.style()==35){
                // Actual server impact terminates the closest predicted in-flight star,
                // including early block/entity collisions, instead of showing it pass through.
                double now=world.getGameTime();
                EFFECTS.stream().filter(e->e.p.kind()==1&&e.p.style()==34)
                    .filter(e->Math.abs(now-e.born())<=e.p.duration()+2)
                    .map(e->new java.util.AbstractMap.SimpleImmutableEntry<>(e,OlympianAstralRupture.point(e.p.center(),e.p.center().add(e.p.direction().scale(e.p.radius())),(now-e.born())/e.p.duration()).distanceToSqr(packet.center())))
                    .filter(e->e.getValue()<10.0).min(Comparator.comparingDouble(e->e.getValue())).ifPresent(e->EFFECTS.remove(e.getKey()));
            }
            if(packet.kind()==3&&packet.style()>=23){OlympianPoseidonRebornVisual.add(packet,world);return;}
            if(packet.kind()==3&&packet.style()>=8){OlympianWaterLiftClient.addSpell(packet,world);return;}
            if(packet.kind()==2&&packet.style()==48)EFFECTS.removeIf(e->e.p.kind()==2&&e.p.style()==48&&e.p.caster()==packet.caster());
            if(packet.kind()==4&&packet.style()==6){
                // A persistent realm gate is refreshed every ten server ticks;
                // keep its animation birth, but renew visibility expiry.
                var previous=EFFECTS.stream().filter(e->e.p.kind()==4&&e.p.style()==6&&e.p.caster()==packet.caster()
                    &&e.p.center().distanceToSqr(packet.center())<.16).findFirst().orElse(null);
                if(previous!=null){EFFECTS.remove(previous);EFFECTS.add(new Effect(packet,previous.born(),world.getGameTime()));return;}
            }else if(packet.style()==6) EFFECTS.removeIf(e->e.p.style()==6 && e.p.kind()==packet.kind()
                    && e.p.center().distanceToSqr(packet.center())<.16);
            if(EFFECTS.size()>=MAX_SAVED)EFFECTS.remove(0);
            EFFECTS.add(new Effect(packet,world.getGameTime()));
        });
        ClientTickEvents.END_CLIENT_TICK.register(mc->{
            touch(mc.level);
            if(active!=null)EFFECTS.removeIf(e->active.getGameTime()-e.refreshed()>e.p.duration()+1);
        });
        LevelRenderEvents.COLLECT_SUBMITS.register(context->{
            var mc=Minecraft.getInstance();
            if(active==null||active!=mc.level||EFFECTS.isEmpty())return;
            var camera=context.levelState().cameraRenderState;
            Vec3 cam=camera.pos;
            double now=active.getGameTime()+camera.cameraEntityPartialTicks;
            // Immutable frame snapshot; custom geometry may execute after collection.
            List<Effect> frame=EFFECTS.stream().filter(e->e.p.center().distanceToSqr(cam)<112*112 &&
                    now-e.refreshed()<=e.p.duration()+1).sorted(Comparator.comparingDouble(e->e.p.center().distanceToSqr(cam)))
                    .limit(EFFECTS.stream().anyMatch(e->e.p.kind()==1&&e.p.style()>=33&&e.p.style()<=35)?14:MAX_VISIBLE).toList();
            if(frame.isEmpty())return;
            for(int style:new int[]{17,19}){var textured=frame.stream().filter(e->e.p.kind()==1&&e.p.style()==style).toList();if(!textured.isEmpty())context.submitNodeCollector().submitCustomGeometry(context.poseStack(),RenderTypes.entityTranslucentEmissive(style==17?OlympianCosmicTextureVisual.DISK:OlympianCosmicTextureVisual.GALAXY),(pose,v)->{for(var e:textured)OlympianCosmicTextureVisual.draw(pose,v,e.p,Math.max(0,now-e.born()),e.p.center().subtract(cam));});}
            var planets=frame.stream().filter(e->e.p.kind()==1&&e.p.style()==19).toList();
            if(!planets.isEmpty())for(int idx=0;idx<3;idx++){final int planet=idx;context.submitNodeCollector().submitCustomGeometry(context.poseStack(),RenderTypes.entityCutout(OlympianPlanetTextureVisual.texture(planet)),(pose,v)->{for(var e:planets)OlympianPlanetTextureVisual.draw(pose,v,e.p,Math.max(0,now-e.born()),e.p.center().subtract(cam),planet);});}
            var cosmicLayers=frame.stream().filter(e->e.p.kind()==1&&e.p.style()==31).toList();
            if(!cosmicLayers.isEmpty())for(int idx=1;idx<3;idx++){
                final int material=idx;
                context.submitNodeCollector().submitCustomGeometry(context.poseStack(),RenderTypes.entityTranslucentEmissive(OlympianCosmosLayerVisual.texture(material)),(pose,v)->{
                    for(var e:cosmicLayers)OlympianCosmosLayerVisual.drawTextured(pose,v,e.p,Math.max(0,now-e.born()),e.p.center().subtract(cam),material);
                });
            }
            var fallingStars=frame.stream().filter(e->e.p.kind()==1&&e.p.style()==34).toList();
            if(!fallingStars.isEmpty())context.submitNodeCollector().submitCustomGeometry(context.poseStack(),RenderTypes.entityTranslucentEmissive(OlympianAstralRuptureVisual.STAR_TEXTURE),(pose,v)->{
                for(var e:fallingStars)OlympianAstralRuptureVisual.drawTextured(pose,v,e.p,Math.max(0,now-e.born()),e.p.center().subtract(cam));
            });
            var spatialRifts=frame.stream().filter(e->e.p.kind()==1&&(e.p.style()==7||e.p.style()==22||e.p.style()==33)).toList();
            if(!spatialRifts.isEmpty())context.submitNodeCollector().submitCustomGeometry(context.poseStack(),RenderTypes.entityTranslucentEmissive(OlympianSpatialRiftVisual.COSMOS),(pose,v)->{
                for(var e:spatialRifts)OlympianSpatialRiftVisual.drawTextured(pose,v,e.p,Math.max(0,now-e.born()),e.p.center().subtract(cam));
            });
            var tornSpace=frame.stream().filter(e->e.p.kind()==1&&e.p.style()==28).toList();
            if(!tornSpace.isEmpty())context.submitNodeCollector().submitCustomGeometry(context.poseStack(),RenderTypes.entityTranslucentEmissive(OlympianRealityCollapseVisual.TORN_SPACE),(pose,v)->{
                for(var e:tornSpace)OlympianRealityCollapseVisual.drawTextured(pose,v,e.p,Math.max(0,now-e.born()),e.p.center().subtract(cam));
            });
            var fronts=frame.stream().filter(e->blast(e.p,Math.max(0,now-e.born()),e.p.center().subtract(cam))!=null).toList();
            if(!fronts.isEmpty())context.submitNodeCollector().submitCustomGeometry(context.poseStack(),RenderTypes.entityTranslucentEmissive(OlympianShockfrontVisual.TEXTURE),(pose,v)->{
                for(var e:fronts){double age=Math.max(0,now-e.born());var b=blast(e.p,age,e.p.center().subtract(cam));if(b!=null)OlympianShockfrontVisual.drawTextured(pose,v,b.center,b.radius,b.progress,e.p.kind(),opacity(e.p,age));}
            });
            var rifts=frame.stream().filter(e->e.p.kind()==4&&e.p.style()==8).toList();
            if(!rifts.isEmpty())context.submitNodeCollector().submitCustomGeometry(context.poseStack(),RenderTypes.entityTranslucentEmissive(OlympianTemporalTextureVisual.RIFT),(pose,v)->{for(var e:rifts)OlympianTemporalTextureVisual.draw(pose,v,e.p,Math.max(0,now-e.born()),e.p.center().subtract(cam));});
            var aion=frame.stream().filter(e->e.p.kind()==0&&e.p.style()>=40&&e.p.style()<60).toList();if(!aion.isEmpty()){context.submitNodeCollector().submitCustomGeometry(context.poseStack(),RenderTypes.entityCutout(AionMaterialPass.ATLAS),(pose,v)->AionMaterialPass.with(pose,false,()->{for(var e:aion){double age=Math.max(0,now-e.born());AionSpellVisual.draw(pose.pose(),v,e.p,age,e.p.center().subtract(cam),opacity(e.p,age));}}));context.submitNodeCollector().submitCustomGeometry(context.poseStack(),RenderTypes.entityTranslucentEmissive(AionMaterialPass.ATLAS),(pose,v)->AionMaterialPass.with(pose,true,()->{for(var e:aion){double age=Math.max(0,now-e.born());AionSpellVisual.draw(pose.pose(),v,e.p,age,e.p.center().subtract(cam),opacity(e.p,age));}}));}
            var apeiron=frame.stream().filter(e->e.p.kind()==1&&e.p.style()>=60&&e.p.style()<96).toList();if(!apeiron.isEmpty())context.submitNodeCollector().submitCustomGeometry(context.poseStack(),RenderTypes.entityTranslucentEmissive(ApeironSpellVisual.MATERIAL),(pose,v)->{for(var e:apeiron){double age=Math.max(0,now-e.born());ApeironSpellVisual.drawMaterial(pose,v,e.p,age,e.p.center().subtract(cam),opacity(e.p,age));}});
            var hades94=frame.stream().filter(e->e.p.kind()==4&&(e.p.style()==6||e.p.style()>=40&&e.p.style()<60)).toList();
            if(!hades94.isEmpty())context.submitNodeCollector().submitCustomGeometry(context.poseStack(),RenderTypes.entityTranslucentEmissive(HadesReforged94Visual.MATERIAL),(pose,v)->{
                for(var e:hades94){
                    double age=Math.max(0,now-e.born());Vec3 center=e.p.center().subtract(cam);
                    if(e.p.style()==6){
                        double sinceRefresh=Math.max(0,now-e.refreshed());
                        float a=(float)Math.clamp(Math.min(age/3.0,(e.p.duration()-sinceRefresh)/7.0),0,1);
                        HadesReforged94Visual.drawRealmGateMaterial(pose,v,e.p,age,center,a);HADES_REALM95_DRAW.incrementAndGet();
                    }
                    else{HadesReforged94Visual.drawMaterial(pose,v,e.p,age,center,opacity(e.p,age));noteLegendary94(e.p);}
                }
            });
            context.submitNodeCollector().submitCustomGeometry(context.poseStack(),RenderTypes.debugQuads(),
                (pose,vertices)->{
                    for(var effect:frame) {if(effect.p.kind()==1&&effect.p.style()>=60&&effect.p.style()<96||(effect.p.kind()==0||effect.p.kind()==4)&&effect.p.style()>=40&&effect.p.style()<60||effect.p.kind()==4&&effect.p.style()==6)continue;
                        double age=Math.max(0,now-effect.born());
                        if(age<=effect.p.duration()){
                            Vec3 origin=effect.p.center();
                            if(effect.p.kind()==2&&effect.p.style()==48&&mc.level!=null){
                                var caster=mc.level.getEntity(effect.p.caster());
                                if(caster!=null&&!caster.isRemoved())origin=caster.getPosition(camera.cameraEntityPartialTicks);
                            }
                            draw(pose.pose(),vertices,effect.p,age,origin.subtract(cam));
                        }
                    }
                });
        });
    }
    /** Local post-impact camera impulse derived from the same authoritative
     * impact packet as the mesh. Never modifies actual look/aim. */
    public static void shakeLegendary94(net.minecraft.client.renderer.state.level.CameraRenderState camera){
        var mc=Minecraft.getInstance();if(active==null||active!=mc.level||mc.isPaused())return;
        double scale=mc.options.screenEffectScale().get()*mc.options.damageTiltStrength().get();
        if(scale<=0)return;
        double now=active.getGameTime()+camera.cameraEntityPartialTicks,pitch=0,roll=0;
        for(var e:EFFECTS){
            int k=e.p.kind(),s=e.p.style();
            double strength=k==2?(s==58?2.9:s==42||s==54?1.3:s==46?1.0:0):k==4?(s==49?2.7:s==45||s==47?1.7:s==48?1.0:0):0;
            if(strength<=0)continue;
            double age=now-e.born(),limit=14;
            if(age<0||age>=limit)continue;
            double amp=strength*Math.pow(1-age/limit,2)*Math.max(0,1-camera.pos.distanceTo(e.p.center())/(Math.min(36,e.p.radius())+15));
            pitch+=amp*Math.sin(age*1.65);roll+=amp*.56*Math.cos(age*2.1);
        }
        camera.viewRotationMatrix.rotateLocalX((float)Math.toRadians(scale*Math.clamp(pitch,-3,3))).rotateLocalZ((float)Math.toRadians(scale*Math.clamp(roll,-1.7,1.7)));
    }
    private static void touch(ClientLevel world){if(active!=world){active=world;EFFECTS.clear();}}
    private static Plane facing(Vec3 d){
        Vec3 n=d.normalize();
        if(n.lengthSqr()<.01)n=new Vec3(0,0,1);
        Vec3 u=n.cross(Math.abs(n.y)>.9?new Vec3(0,0,1):new Vec3(0,1,0)).normalize();
        return new Plane(u,n.cross(u).normalize(),n);
    }
    private static Plane tilted(double a,double tilt) {
        Vec3 u=new Vec3(Math.cos(a),0,Math.sin(a));
        Vec3 v=new Vec3(-Math.sin(a)*Math.cos(tilt),Math.sin(tilt),Math.cos(a)*Math.cos(tilt));
        return new Plane(u,v,u.cross(v).normalize());
    }
    private record Blast(Vec3 center,double radius,double progress){}
    private static float opacity(OlympianSpellVisualPayload p,double age){double f=age/p.duration();return (float)Math.clamp(Math.min(.55+age*.22,(1-f)*5.0),0,1);}
    private static Blast blast(OlympianSpellVisualPayload p,double age,Vec3 c){
        int k=p.kind(),style=p.style();
        double length=p.duration(),radius=p.radius();Vec3 center=c;
        if(k==1&&(style==18||style==20||style==30||style==32||style==35||style==10||style==3)){
            if(style==18||style==30||style==32){center=c.add(0,-.75,0);length=Math.min(length,style==32?24:20);}
            if(style==20)length=Math.min(length,25);
            if(style==35)length=Math.min(length,21);
            if(style==3&&radius<3)radius*=.85;
        }else if(k==0&&(style==3&&radius>=4||style==16&&p.duration()==25)){
            center=c.add(0,-.7,0);length=Math.min(length,21);
        }else return null;
        double f=age/length;if(f>=1)return null;return new Blast(center,radius,f);
    }
    private static void draw(Matrix4fc m,VertexConsumer v,OlympianSpellVisualPayload p,double age,Vec3 c){
        int k=p.kind();double f=age/p.duration(),r=p.radius();
        float opacity=opacity(p,age);
        if(opacity<=0)return;if(k==0&&p.style()>=40&&p.style()<60){AionSpellVisual.draw(m,v,p,age,c,opacity);return;}if(k==1&&p.style()>=60&&p.style()<96){ApeironSpellVisual.draw(m,v,p,age,c,opacity);return;}
        if(p.style()>=40&&p.style()<60){if(k==2){ZeusReforged94Visual.draw(m,v,p,age,c,opacity);noteLegendary94(p);return;}if(k==4){HadesReforged94Visual.draw(m,v,p,age,c,opacity);return;}}
        var shock=blast(p,age,c);
        if(shock!=null)OlympianShockfrontVisual.draw(m,v,shock.center,shock.radius,shock.progress,k,opacity);
        if(k==1&&(p.style()==34||p.style()==35)){OlympianAstralRuptureVisual.draw(m,v,p,age,c,opacity);return;}
        if(k==1&&(p.style()==7||p.style()==22||p.style()==33)){OlympianSpatialRiftVisual.draw(m,v,p,age,c,opacity);return;}
        if(k==1&&(p.style()==31||p.style()==32)){OlympianCosmosLayerVisual.draw(m,v,p,age,c,opacity);return;}
        if(k==1&&p.style()>=28&&p.style()<=30){OlympianRealityCollapseVisual.draw(m,v,p,age,c,opacity);return;}
        if(p.kind()==0&&p.style()>=12&&p.style()<=16){OlympianCronusRebornVisual.draw(m,v,p,age,c,opacity);return;}
        if(p.kind()==1&&p.style()>=17&&p.style()<=22){OlympianChaosRebornVisual.draw(m,v,p,age,c,opacity);return;}
        if(p.style()>=7){reforged(m,v,p,age,c,opacity);return;}
        if(p.style()==6){portal(m,v,c,p.direction(),r,age,opacity);return;}
        if(p.style()==2||p.style()==4){projectile(m,v,p,c,f,opacity);return;}
        if(p.style()==5){compactImpact(m,v,k,c,age,f,r,opacity,p.direction());return;}
        if(p.style()==3){impact(m,v,k,c,age,f,r,opacity,p.direction());return;}
        boolean alt=p.style()==1;
        double rise=.5+.5*Math.min(1,age/5);
        r*=rise;
        Vec3 floor=c.add(0,.15,0);
        Vec3 d=p.direction();
        switch(k){
            case 0 -> clock(m,v,floor,r,age,f,opacity,alt);
            case 1 -> voidCore(m,v,floor,r,age,f,opacity,alt);
            case 2 -> thunder(m,v,floor,r,age,f,opacity,alt);
            case 3 -> tide(m,v,floor,d,r,age,f,opacity,alt);
            case 4 -> gate(m,v,floor,d,r,age,f,opacity,alt);
        }
    }
    private static void reforged(Matrix4fc m,VertexConsumer v,OlympianSpellVisualPayload p,double age,Vec3 c,float alpha){
        int k=p.kind(),style=p.style();double f=age/p.duration(),r=p.radius();Vec3 d=p.direction().normalize();
        Vec3 side=d.cross(new Vec3(0,1,0)).normalize();if(side.lengthSqr()<.001)side=new Vec3(1,0,0);
        Vec3 up=side.cross(d).normalize();
        if(k==0&&style==11){
            Vec3 base=c.add(0,.1,0),top=c.add(0,1.9,0);for(int j=0;j<4;j++){double a=j*Math.PI/2+Math.PI/4;Vec3 q=new Vec3(Math.cos(a)*.42,0,Math.sin(a)*.42);line(m,v,base.add(q),top.add(q),.045,0xffdc76,alpha);line(m,v,top.add(q),top.add(0,.45,0),.045,0xffc756,alpha);}return;
        }
        if(k==0){
            // A curved, edged, thick scythe-shaped cutting plane.
            Vec3 origin=style==7?c:c.add(d.scale(r*f));double radius=style==7?r*(.3+.7*Math.min(1,age/7)):3.4;
            double sweep=style==7?Math.min(1,age/9)*2.5:2.1;
            for(int j=0;j<24;j++){
                double a=-sweep/2+sweep*j/24,b=-sweep/2+sweep*(j+1)/24;
                Vec3 a0=origin.add(d.scale(Math.cos(a)*radius)).add(side.scale(Math.sin(a)*radius)).add(0,.20*Math.sin(a),0);
                Vec3 b0=origin.add(d.scale(Math.cos(b)*radius)).add(side.scale(Math.sin(b)*radius)).add(0,.20*Math.sin(b),0);
                Vec3 a1=origin.add(d.scale(Math.cos(a)*radius*.66)).add(side.scale(Math.sin(a)*radius*.66)).add(0,-.32,0);
                Vec3 b1=origin.add(d.scale(Math.cos(b)*radius*.66)).add(side.scale(Math.sin(b)*radius*.66)).add(0,-.32,0);
                quad(m,v,a0,b0,b1,a1,0x9e4312,alpha);line(m,v,a0,b0,.095,0xffd56e,alpha);
                quad(m,v,a0.add(0,.12,0),b0.add(0,.12,0),b0,a0,0xffe7a0,alpha);
            }
        }else if(k==1){
            if(style==7){ // A vertical jagged rift: dark interior, sharply delineated violet edges.
                double height=r*1.4*Math.min(1,age/10),w=r*(.20+.22*Math.sin(Math.PI*f));
                for(int j=0;j<12;j++){
                    double a=-1+2.0*j/12,b=-1+2.0*(j+1)/12;
                    double aa=Math.sin(j*2.17+age*.09)*w*.28,bb=Math.sin((j+1)*2.17+age*.09)*w*.28;
                    Vec3 a0=c.add(up.scale(a*height)).add(side.scale(aa-w*Math.sin(Math.PI*j/12)));
                    Vec3 a1=c.add(up.scale(a*height)).add(side.scale(aa+w*Math.sin(Math.PI*j/12)));
                    Vec3 b0=c.add(up.scale(b*height)).add(side.scale(bb-w*Math.sin(Math.PI*(j+1)/12)));
                    Vec3 b1=c.add(up.scale(b*height)).add(side.scale(bb+w*Math.sin(Math.PI*(j+1)/12)));
                    quad(m,v,a0,b0,b1,a1,0x090617,alpha);line(m,v,a0,b0,.10,0xba4bff,alpha);line(m,v,a1,b1,.10,0x733bce,alpha);
                }
            }else if(style==8){ // One angular, warped spatial shell that folds in on itself.
                double scale=Math.min(1,age/12.0)*(f<.64?1:Math.max(.11,1-((f-.64)/.36)));
                Vec3 center=c.add(0,2,0);double rr=r*scale;
                // A single dense, unstable core inside the warped boundary: no elemental overlays.
                double core=Math.min(rr*.76,Math.max(.55,r*(.11+.18*Math.sin(Math.PI*f))));
                Vec3 nucleus=center.add(.3*Math.sin(age*.17),.35*Math.cos(age*.12),.26*Math.sin(age*.20));
                for(int j=0;j<14;j++)for(int i=0;i<28;i++){
                    double a=i*Math.TAU/28,b=(i+1)*Math.TAU/28,t=-Math.PI/2+j*Math.PI/14,u=t+Math.PI/14;
                    Vec3 a0=chaosPoint(nucleus,core,a,t,age*1.8),a1=chaosPoint(nucleus,core,b,t,age*1.8),b1=chaosPoint(nucleus,core,b,u,age*1.8),b0=chaosPoint(nucleus,core,a,u,age*1.8);
                    quad(m,v,a0,a1,b1,b0,(i+j)%3==0?0x220b3e:0x080313,alpha*.98f);
                    if((i+j*3)%5==0)line(m,v,a0,b0,.055,0xd16fff,alpha);
                }
                for(int j=0;j<16;j++)for(int i=0;i<32;i++){
                    double a=i*Math.TAU/32,b=(i+1)*Math.TAU/32,t=-Math.PI/2+j*Math.PI/16,u=t+Math.PI/16;
                    Vec3 v0=chaosPoint(center,rr,a,t,age),v1=chaosPoint(center,rr,b,t,age),v2=chaosPoint(center,rr,b,u,age),v3=chaosPoint(center,rr,a,u,age);
                    int rgb=(j+i)%3==0?0x291242:0x10091d;
                    quad(m,v,v0,v1,v2,v3,rgb,alpha*.36f);
                    if(i%2==0)line(m,v,v0,v3,.075,0x9a32ed,alpha*.85f);
                    if(j%2==0)line(m,v,v0,v1,.04,0x5b249b,alpha*.58f);
                }
            }else if(style==10){
                // The irregular volumetric blast is submitted independently by blast().
                double t=Math.max(.1,1-f);
                diamond(m,v,c.add(0,.6,0),1.1*t,2.0*t,0x451365,alpha*.74f);
            }
        }else if(k==3){
            // Ground fault: two jagged, uplifted sides moving out from the trident.
            double length=r*Math.min(1,age/28);
            for(int j=0;j<18;j++){
                double a=length*j/18,b=length*(j+1)/18,w=.12+Math.abs(Math.sin(j*2.75))*.75;
                Vec3 p0=c.add(d.scale(a)).add(side.scale(w)).add(0,.06,0),p1=c.add(d.scale(b)).add(side.scale(w*.65)).add(0,.06,0);
                Vec3 p2=c.add(d.scale(b)).subtract(side.scale(w*.75)).add(0,.06,0),p3=c.add(d.scale(a)).subtract(side.scale(w)).add(0,.06,0);
                quad(m,v,p0,p1,p2,p3,0x111d20,alpha);
                Vec3 peak=p0.add(side.scale(.8)).add(0,.55+Math.abs(Math.sin(j))*1.6,0);
                quad(m,v,p0,p1,peak,peak,0x51585c,alpha*.96f);
                line(m,v,p0,p1,.09,0x40e7ed,alpha);
            }
        }else if(k==4){
            if(style==7){ // Individually interlocking chain tethers from the soul to the bident.
                double length=r*Math.min(1,age/9);
                for(int j=0;j<18;j++){double a=length*j/18,b=length*(j+1)/18;
                    Vec3 center=c.add(d.scale((a+b)*.5));Vec3 u=(j%2==0?side:up).scale(.25);
                    Vec3 aa=c.add(d.scale(a)),bb=c.add(d.scale(b));
                    line(m,v,aa,center.add(u),.09,0xd22c49,alpha);line(m,v,center.add(u),bb,.09,0xd22c49,alpha);
                    line(m,v,aa,center.subtract(u),.09,0x651222,alpha);line(m,v,center.subtract(u),bb,.09,0x651222,alpha);
                }
            }else if(style==8){
                // Fissure mouth with teeth on the ground; not a radial magic sigil.
                double open=Math.min(1,age/15)*r;Vec3 fwd=new Vec3(d.x,0,d.z).normalize();if(fwd.lengthSqr()<.01)fwd=new Vec3(0,0,1);
                Vec3 axis=new Vec3(-fwd.z,0,fwd.x);
                for(int j=0;j<16;j++){double a=-1+2.0*j/16,b=-1+2.0*(j+1)/16;
                    double w=Math.sin(Math.PI*j/16)*open*.55+.05,x=Math.sin(Math.PI*(j+1)/16)*open*.55+.05;
                    Vec3 a0=c.add(fwd.scale(a*open)).add(axis.scale(w)),a1=c.add(fwd.scale(a*open)).subtract(axis.scale(w));
                    Vec3 b0=c.add(fwd.scale(b*open)).add(axis.scale(x)),b1=c.add(fwd.scale(b*open)).subtract(axis.scale(x));
                    quad(m,v,a0,b0,b1,a1,0x080509,alpha);line(m,v,a0,b0,.13,0xe03651,alpha);line(m,v,a1,b1,.13,0xad1836,alpha);
                    Vec3 tooth=a0.add(0,.7+Math.abs(Math.sin(j*3))*1.4,0).add(axis.scale(.45));
                    quad(m,v,a0,b0,tooth,tooth,0x410d18,alpha);
                }
            }else{
                // Stygian pillars snap upward after the pit closes.
                for(int j=0;j<7;j++){double t=j*Math.PI*2/7;
                    Vec3 base=c.add(Math.cos(t)*r*.55,0,Math.sin(t)*r*.55),top=base.add(0,Math.sin(Math.PI*f)*6,0);
                    line(m,v,base,top,.3,0x5b0b1c,alpha);line(m,v,base,top,.06,0xff6460,alpha);}
            }
        }
    }
    private static Vec3 chaosPoint(Vec3 c,double r,double a,double t,double age){
        double distort=1+.11*Math.sin(a*3+t*5-age*.14)+.08*Math.cos(a*7-t*2+age*.12);
        double theta=a+.18*Math.sin(t*3+age*.045),rad=r*Math.cos(t)*distort;
        return c.add(rad*Math.cos(theta),r*.76*Math.sin(t)*distort,rad*Math.sin(theta));
    }
    private static void clock(Matrix4fc m,VertexConsumer v,Vec3 c,double r,double age,double f,float a,boolean alt){
        double spin=-age*.14,w=Math.clamp(r*.023,.055,.18);
        // Only the Titan of time has a clock: angular, engraved, with hands moving independently.
        for(int j=0;j<12;j++){
            double a0=(j-.46)*TAU/12,a1=(j+.46)*TAU/12;
            Vec3 o0=c.add(GROUND.point(a0,r,0)),o1=c.add(GROUND.point(a1,r,0)),
                 i0=c.add(GROUND.point(a0,r*.79,0)),i1=c.add(GROUND.point(a1,r*.79,0));
            quad(m,v,o0,o1,i1,i0,j%3==0?0x803119:0x412030,a*.94f);
            line(m,v,o0,o1,w*2.1,0xc16a24,a);
            line(m,v,i0,i1,w*1.0,CORE[0],a);
            double theta=j*TAU/12;
            line(m,v,c.add(GROUND.point(theta,r*.80,.025)),c.add(GROUND.point(theta,r*(j%3==0?.99:.90),.025)),w*1.5,CORE[0],a);
            // Tall three-dimensional calendar numerals etched into the outer bronze panels.
            rune(m,v,c,GROUND,theta,r*.69,r*.075,w*.65,CORE[0],a*.9f,j%4);
        }
        for(int hand=0;hand<2;hand++){
            double theta=spin*(hand==0?1:.21)-Math.PI/2;
            Vec3 tip=c.add(GROUND.point(theta,r*(hand==0?.79:.54),.06));
            Vec3 left=c.add(GROUND.point(theta+Math.PI/2,r*.07,.045)),right=c.add(GROUND.point(theta-Math.PI/2,r*.07,.045));
            quad(m,v,c,left,tip,right,0x4c1725,a);
            line(m,v,left,tip,w*.85,CORE[0],a);line(m,v,right,tip,w*.85,COLORS[0],a);
            line(m,v,c,tip,w*(hand==0?.8:1.4),COLORS[0],a);
        }
        diamond(m,v,c.add(0,.13,0),r*.18,r*.13,0x762333,a);
        diamond(m,v,c.add(0,r*.13,0),r*.10,r*.12,CORE[0],a);
        if(alt){
            // Six disconnected temporal shards lift and split during the spell; no second generic ring.
            for(int j=0;j<6;j++){
                double theta=j*TAU/6+age*.035;
                double lift=.80+r*.44*(1+Math.sin(age*.10+j));
                Vec3 mid=c.add(GROUND.point(theta,r*(.47+.25*Math.sin(f*Math.PI)),lift));
                Vec3 u=GROUND.point(theta,.36*r,0),up=new Vec3(0,r*.55,0);
                Vec3 p=mid.add(up),q=mid.add(u),s=mid.subtract(up.scale(.65)),t=mid.subtract(u.scale(.45));
                quad(m,v,p,q,s,t,j%2==0?0x401827:0x812733,a*.87f);line(m,v,p,q,w*1.4,CORE[0],a);line(m,v,q,s,w*1.3,COLORS[0],a);
                line(m,v,s,t,w*.7,COLORS[0],a*.65f);
            }
            // The clock hands and stationary time shards communicate rewind without a blade effect.
        }
    }
    private static void voidCore(Matrix4fc m,VertexConsumer v,Vec3 c,double r,double age,double f,float a,boolean alt){
        // One focal object with deliberate negative space. The server summons the actual two avatars;
        // there are no visual doubles in this mesh.
        double end=alt?112:66;
        if(age>=end)return; // final impact arrives independently on style 3, at the actual hit.
        double base=Math.clamp(r*.19,1.20,1.95);
        double grow=.42+.58*Math.min(1,age/7);
        double collapseStart=alt?85:52;
        double phase=Math.clamp((age-collapseStart)/(end-collapseStart),0,1);
        double compression=1-.91*phase*phase;
        double s=base*grow*compression;
        Vec3 focus=c.add(0,Math.max(1.05,base*1.04),0);
        // Fade the core if it is intersecting a near player camera, rather than obscuring the screen.
        float visibility=(float)Math.clamp((focus.length()-s+.35)/.85,.25,1);
        float bodyAlpha=a*visibility;
        sphere(m,v,focus,s,0x090711,Math.min(1,bodyAlpha*1.14f));
        Plane lens=facing(focus.scale(-1));
        circle(m,v,focus,lens,s*1.02,0,Math.max(.026,s*.044),0x6c13b4,bodyAlpha,36);
        // A thin rim on the far side only, not several overlapping lens circles.
        arc(m,v,focus,lens,s*1.09,-1.1,1.85,0,Math.max(.022,s*.018),0xdd6df9,bodyAlpha*.93f,14);
        Plane orbit=tilted(.66+age*.013,.24);
        double ring=s*1.58;
        // One lean, physical accretion ring on a tilted plane.
        for(int n=0;n<28;n++){
            double t=n*TAU/28,u=(n+1)*TAU/28;
            Vec3 o0=focus.add(orbit.point(t,ring,0)),o1=focus.add(orbit.point(u,ring,0));
            Vec3 i0=focus.add(orbit.point(t,ring*.93,0)),i1=focus.add(orbit.point(u,ring*.93,0));
            quad(m,v,o0,o1,i1,i0,0x28143d,a*.80f);
            line(m,v,o0,o1,Math.max(.018,s*.025),0x8c2ad5,a*.89f);
        }
        // First domain cycle: show ONE elemental gem at a time. It enters the orbit, follows
        // one clean arc and sinks into the central sphere before the next phase begins.
        if(alt&&age>=5&&age<53){
            int element=(int)((age-5)/16);
            double t=((age-5)%16)/16.0;
            int col=new int[]{0xffbe35,0x29cbe6,0xe63d42}[element];
            double ang=-Math.PI*.8+t*TAU*.74+element*.43;
            double radial=t<.24?ring*(1.45-.45*t/.24):t>.80?ring*(1-.53*(t-.80)/.20):ring;
            Vec3 at=focus.add(orbit.point(ang,radial,.10));
            double gem=Math.max(.17,s*.18)*(t>.85?Math.max(.25,(1-t)/.15):1);
            diamond(m,v,at,gem,gem*1.34,col,a);
            arc(m,v,focus,orbit,ring,ang-.9,.9,.03,Math.max(.024,s*.034),col,a*.94f,8);
        }
        // A single contracting ring marks the imminent rupture, without rays, duplicates or particles.
        if(phase>0){
            double k=base*(1.65-1.47*phase);
            arc(m,v,focus,orbit,k,-age*.035,TAU*.84,0,Math.max(.025,base*.036),0xbc5ae8,a*.88f,24);
        }
    }
    private static void sphere(Matrix4fc m,VertexConsumer v,Vec3 c,double r,int color,float alpha){
        if(r<.03)return;
        int count=18,bands=9;
        for(int j=0;j<bands;j++){
            double a=Math.PI*j/bands-Math.PI/2,b=Math.PI*(j+1)/bands-Math.PI/2;
            for(int i=0;i<count;i++){
                double t=i*TAU/count,u=(i+1)*TAU/count;
                Vec3 va=spherePoint(c,r,a,t),vb=spherePoint(c,r,a,u),vc=spherePoint(c,r,b,u),vd=spherePoint(c,r,b,t);
                // Dark sphere is intentionally opaque in its own volume; contrast comes from violet rims.
                int col=j%2==0?color:0x10091c;
                quad(m,v,va,vb,vc,vd,col,alpha);
            }
        }
    }
    private static Vec3 spherePoint(Vec3 c,double r,double angle,double az){double h=Math.cos(angle)*r;return c.add(h*Math.cos(az),r*Math.sin(angle),h*Math.sin(az));}
    private static void thunder(Matrix4fc m,VertexConsumer v,Vec3 c,double r,double age,double f,float alpha,boolean alt){
        double height=Math.clamp(4.0+r*1.3,5.0,14.0),w=Math.clamp(r*.047,.09,.34);
        int count=alt?5:2;
        for(int j=0;j<count;j++){
            double angle=j*TAU/count+1.4;
            Vec3 target=j==0?c:c.add(GROUND.point(angle,r*(alt?.65:.41),.03));
            Vec3 top=target.add(Math.cos(angle)*1.5,height*(j==0?1:.72),Math.sin(angle)*1.5);
            float flicker=(float)(.67+.33*Math.sin(age*2.2+j));
            forkBolt(m,v,target,top,w*(j==0?1:.66),alpha*Math.max(.48f,flicker),j+(int)Math.floor(age/3)*7);
            // Branching electric fractures appear on ground with abrupt directional turns.
            double spread=r*(.5+.45*Math.min(1,age*.24));
            for(int i=0;i<3;i++){
                double th=angle+i*TAU/3;
                Vec3 end=target.add(GROUND.point(th,spread*.48,.055));
                bolt(m,v,target.add(0,.06,0),end,w*.28,COLORS[2],alpha*.75f,j*3+i);
                Vec3 fork=end.add(GROUND.point(th+.64,spread*.21,.02));
                line(m,v,end,fork,w*.18,CORE[2],alpha*.72f);
            }
        }
    }
    private static void forkBolt(Matrix4fc m,VertexConsumer v,Vec3 bottom,Vec3 top,double w,float a,int seed){
        Vec3 d=top.subtract(bottom);Vec3 prev=bottom;
        for(int i=1;i<=7;i++){
            double t=i/7.0,amp=Math.min(1.2,d.length()*.10);
            Vec3 q=bottom.add(d.scale(t)).add(i==7?0:Math.sin(i*3.37+seed*1.21)*amp,0,i==7?0:Math.cos(i*4.9+seed*2.07)*amp);
            line(m,v,prev,q,w*2.5,0xff9c13,a*.75f);line(m,v,prev,q,w*.95,CORE[2],a);
            if(i==3||i==5){
                Vec3 branch=q.add(Math.cos(seed+i)*d.length()*.16,-d.y*.30,Math.sin(seed+i)*d.length()*.16);
                bolt(m,v,q,branch,w*.45,COLORS[2],a*.80f,seed+i);
            }
            prev=q;
        }
    }
    private static Vec3 horizontal(Vec3 d){Vec3 h=new Vec3(d.x,0,d.z);return h.lengthSqr()<.001?new Vec3(0,0,1):h.normalize();}
    private static void tide(Matrix4fc m,VertexConsumer v,Vec3 c,Vec3 direction,double r,double age,double f,float a,boolean alt){
        Vec3 d=horizontal(direction);
        // Poseidon summons a curling, translucent wall of actual water-shaped geometry.
        if(!alt)waterWall(m,v,c.add(d.scale(r*(f-.28))),d,Math.max(1.2,r*.84),Math.max(.85,r*.48),f,a);
        else {
            // Whirlpool ONLY for the alternate: broad descending ribbons roll into the centre.
            for(int j=0;j<3;j++){
                Vec3 prev=null,lower=null;
                double theta=j*TAU/3-age*.11;
                for(int i=0;i<=30;i++){
                    double t=i/30.0,ang=theta+t*TAU*1.15,rad=r*(.90-.70*t);
                    double y=r*.44*(1-t);
                    Vec3 p=c.add(Math.cos(ang)*rad,y,Math.sin(ang)*rad);
                    Vec3 q=p.add(Math.cos(ang)*r*.10,-Math.max(.16,r*.12),Math.sin(ang)*r*.10);
                    if(prev!=null){quad(m,v,prev,p,q,lower,0x087b89,a*.70f);line(m,v,prev,p,Math.max(.045,r*.018),CORE[3],a*.87f);}
                    prev=p;lower=q;
                }
            }
            // Short radial jets give the vortex a strong outward splash when the tide returns.
            if(f>.72) for(int j=0;j<6;j++){
                double ang=j*TAU/6;
                Vec3 out=new Vec3(Math.cos(ang),0,Math.sin(ang));
                waterWall(m,v,c.add(out.scale(r*.46)),out,r*.28,r*.24,f,a*.65f);
            }
        }
    }
    private static void waterWall(Matrix4fc m,VertexConsumer v,Vec3 c,Vec3 d,double halfWidth,double h,double f,float a){
        Vec3 side=new Vec3(-d.z,0,d.x);
        // Curled cross section, from bottom/back to crest overhang and white water lip.
        double[] height={0,.27,.65,1.0,1.08,.82},forward={-.20,-.28,-.10,.10,.39,.59};
        Vec3[][] grid=new Vec3[6][13];
        for(int i=0;i<6;i++)for(int j=0;j<=12;j++){
            double x=j/6.0-1,edge=.56+.44*Math.cos(x*Math.PI*.5);
            double swell=Math.sin(x*9+f*9)*.065*h;
            grid[i][j]=c.add(side.scale(x*halfWidth)).add(d.scale(forward[i]*h+swell)).add(0,height[i]*h*edge,0);
        }
        for(int i=0;i<5;i++)for(int j=0;j<12;j++){
            int col=i>=3?0x00bac1:i==0?0x075178:0x008ca3;
            quad(m,v,grid[i][j],grid[i][j+1],grid[i+1][j+1],grid[i+1][j],col,a*(i>=3?.78f:.65f));
        }
        for(int j=0;j<12;j++){
            line(m,v,grid[4][j],grid[4][j+1],Math.max(.05,h*.045),CORE[3],a*.93f);
            line(m,v,grid[5][j],grid[5][j+1],Math.max(.025,h*.025),COLORS[3],a*.80f);
            if(j%3==0)line(m,v,grid[3][j],grid[5][j],Math.max(.022,h*.018),CORE[3],a*.50f);
        }
    }
    private static void gate(Matrix4fc m,VertexConsumer v,Vec3 c,Vec3 direction,double r,double age,double f,float alpha,boolean alt){
        Vec3 d=horizontal(direction),side=new Vec3(-d.z,0,d.x);
        double w=Math.max(.85,r*.48),h=Math.clamp(r*(alt?1.5:1.0),2.3,9.5),th=Math.max(.045,r*.022);
        Vec3 l=c.subtract(side.scale(w)),rr=c.add(side.scale(w));
        for(Vec3 base:new Vec3[]{l,rr}){
            Vec3 crown=base.add(0,h*.78,0);
            pillar(m,v,base,crown,side,d,th*3,0x541426,alpha);
            // Broken bident-shaped capitals with individually forked red tips.
            for(int sgn:new int[]{-1,1}){
                Vec3 fork=crown.add(side.scale(sgn*w*.22)),tip=fork.add(0,h*.25,0);
                line(m,v,crown,fork,th*1.6,CORE[4],alpha);line(m,v,fork,tip,th*1.6,COLORS[4],alpha);
                line(m,v,tip,tip.add(0,h*.10,0),th,CORE[4],alpha);
            }
        }
        Vec3 apex=c.add(0,h*1.03,0),left=l.add(0,h*.70,0),right=rr.add(0,h*.70,0);
        line(m,v,left,apex,th*2.3,CORE[4],alpha);line(m,v,right,apex,th*2.3,CORE[4],alpha);
        Vec3 mid=c.add(0,h*.70,0);
        quad(m,v,left,right,apex,apex,0x371023,alpha*.86f);
        quad(m,v,l,rr,right,left,0x190614,alpha*.76f);
        diamond(m,v,mid,h*.11,h*.15,COLORS[4],alpha*.9f);
        // Chained souls reach outward from both halves of the gate.
        int rows=alt?3:1;
        for(int j=0;j<rows;j++){
            double ang=(j-1)*.68;
            Vec3 aim=d.scale(Math.cos(ang)).add(side.scale(Math.sin(ang))).normalize();
            Vec3 anchor=c.add(side.scale((j-1)*w*.72)).add(0,h*.46,0);
            double reach=r*(.50+1.1*Math.sin(f*Math.PI*.75));
            chain(m,v,anchor,aim,reach,th,age,alpha);
            if(alt)wraith(m,v,anchor.add(aim.scale(reach*.62)).add(0,-h*.25,0),d,Math.max(.65,h*.27),COLORS[4],alpha*.83f);
        }
    }
    private static void portal(Matrix4fc m,VertexConsumer v,Vec3 base,Vec3 direction,double radius,double age,float a){
        Vec3 d=horizontal(direction),side=new Vec3(-d.z,0,d.x);
        double w=Math.clamp(radius,.65,1.65),h=3.1,th=.19;
        Vec3 L=base.subtract(side.scale(w)),R=base.add(side.scale(w));
        Vec3 lt=L.add(0,h*.78,0),rt=R.add(0,h*.78,0),apex=base.add(0,h,0);
        quad(m,v,L,R,rt,lt,0x110711,a*.92f);quad(m,v,lt,rt,apex,apex,0x19091c,a*.94f);
        for(Vec3 edge:new Vec3[]{L,R})pillar(m,v,edge,edge.add(0,h*.80,0),side,d,th,0x321021,a);
        line(m,v,lt,apex,th*1.45,0x380c19,a);line(m,v,rt,apex,th*1.45,0x380c19,a);
        line(m,v,lt,apex,th*.34,CORE[4],a*.9f);line(m,v,rt,apex,th*.34,COLORS[4],a*.9f);
        // Red fractured slits seem to move across the opening; persistent dark background.
        for(int i=0;i<6;i++){
            double f=i/6.0;
            double x=Math.sin(age*.09+i*2.2)*w*.7;
            Vec3 q=base.add(side.scale(x)).add(d.scale(.035)).add(0,.36+f*2.15,0);
            Vec3 t=q.add(side.scale(Math.sin(i*3.2)*.18)).add(0,.24,0);
            line(m,v,q,t,.035,i%2==0?0xda2349:0x7d133e,a*.88f);
        }
    }
    private static void pillar(Matrix4fc m,VertexConsumer v,Vec3 b,Vec3 t,Vec3 side,Vec3 d,double w,int col,float alpha){
        Vec3 u=side.scale(w),s=d.scale(w);
        Vec3[] q={u.add(s),u.subtract(s),s.subtract(u),s.add(u.scale(-1))};
        quad(m,v,b.add(u),b.subtract(u),t.subtract(u),t.add(u),col,alpha*.72f);
        quad(m,v,b.add(s),b.subtract(s),t.subtract(s),t.add(s),col,alpha*.65f);
        for(int j:new int[]{-1,1})line(m,v,b.add(u.scale(j)),t.add(u.scale(j)),w*.27,COLORS[4],alpha*.86f);
        line(m,v,b.add(s),t.add(s),w*.24,CORE[4],alpha*.65f);
    }
    private static void chain(Matrix4fc m,VertexConsumer v,Vec3 origin,Vec3 d,double reach,double w,double age,float a){
        Plane q=facing(d);int n=14;
        for(int i=0;i<n;i++){
            double f=i/(double)n,off=.18*Math.sin(f*7-age*.15);
            Vec3 c=origin.add(d.scale(reach*f)).add(0,-1.1*Math.sin(f*Math.PI)+off,0);
            Vec3 width=(i%2==0?q.u:q.v).scale(Math.max(.10,w*1.6)),length=d.scale(Math.max(.15,reach/n*.60));
            Vec3[] p={c.subtract(length),c.add(width),c.add(length),c.subtract(width)};
            for(int j=0;j<4;j++)line(m,v,p[j],p[(j+1)%4],w*.55,i%3==0?CORE[4]:COLORS[4],a*.87f);
        }
    }
    private static void wraith(Matrix4fc m,VertexConsumer v,Vec3 c,Vec3 direction,double s,int col,float a){
        Vec3 d=horizontal(direction),side=new Vec3(-d.z,0,d.x);
        Vec3 head=c.add(0,s*.85,0),shoulder=c.add(0,s*.44,0),hem=c.add(0,-s*.75,0);
        diamond(m,v,head,s*.15,s*.22,col,a*.92f);
        Vec3 left=shoulder.subtract(side.scale(s*.32)),right=shoulder.add(side.scale(s*.32));
        quad(m,v,left,right,hem.add(side.scale(s*.18)),hem.subtract(side.scale(s*.18)),col,a*.52f);
        line(m,v,left,hem.subtract(side.scale(s*.18)),s*.035,col,a);line(m,v,right,hem.add(side.scale(s*.18)),s*.035,col,a);
        line(m,v,left,left.subtract(side.scale(s*.35)).add(0,-s*.38,0),s*.075,col,a*.69f);
        line(m,v,right,right.add(side.scale(s*.35)).add(0,-s*.38,0),s*.075,col,a*.69f);
    }
    private static void diamond(Matrix4fc m,VertexConsumer v,Vec3 c,double r,double h,int col,float alpha){
        Vec3 top=c.add(0,h,0),bottom=c.add(0,-h,0);
        for(int i=0;i<4;i++){
            Vec3 a=c.add(GROUND.point(i*TAU/4,r,0)),b=c.add(GROUND.point((i+1)*TAU/4,r,0));
            quad(m,v,top,a,b,top,col,alpha*.72f);quad(m,v,bottom,b,a,bottom,col,alpha*.60f);
        }
    }
    private static void crescent(Matrix4fc m,VertexConsumer v,Vec3 c,Vec3 d,double size,float alpha,int k){
        Plane q=facing(d);Vec3 prev=null,inner=null;
        for(int j=0;j<=22;j++){
            double t=j/22.0,u=t*2-1;
            Vec3 outer=c.add(q.u.scale(u*size)).add(d.scale(-size*.42*Math.sin(t*Math.PI))).add(q.v.scale(.24*size*Math.sin(t*Math.PI)));
            Vec3 inset=outer.add(d.scale(-size*.28*Math.sin(t*Math.PI))).add(q.v.scale(-.10*size*Math.sin(t*Math.PI)));
            if(prev!=null){
                quad(m,v,prev,outer,inset,inner,k==0?0x5e192e:COLORS[k],alpha*.94f);
                line(m,v,prev,outer,k==0?.13:.075,CORE[k],alpha);
                line(m,v,inner,inset,k==0?.10:.04,COLORS[k],alpha);
            }
            prev=outer;inner=inset;
        }
    }
    private static void projectile(Matrix4fc m,VertexConsumer v,OlympianSpellVisualPayload p,Vec3 c,double f,float alpha){
        int k=p.kind();Vec3 d=p.direction().normalize();Plane q=facing(d);
        Vec3 head=c.add(d.scale(p.radius()*f));boolean compact=p.style()==4;
        if(k==0){crescent(m,v,head,d,3.1,alpha,0);return;}
        if(k==2){
            // Fast jagged gold current rather than a glowing projectile orb.
            double len=compact?.85:2.9,w=compact?.055:.12;
            Vec3 tail=head.subtract(d.scale(len));
            bolt(m,v,tail,head,w*1.9,0xff9d10,alpha*.42f,2);
            bolt(m,v,tail,head,w,COLORS[2],alpha,2);
            bolt(m,v,tail,head,w*.43,CORE[2],alpha,2);
            for(int j=0;j<3;j++){
                Vec3 start=tail.lerp(head,.26+j*.22),tip=start.add(d.scale(len*.37)).add(q.point(j*2.39996,.16+(compact?.08:.30),0));
                bolt(m,v,start,tip,w*.47,COLORS[2],alpha*.84f,7+j);
            }
            return;
        }
        if(k==1){
            double s=compact?.27:1.05;
            diamond(m,v,head,s,s*1.18,0x6524aa,alpha*.83f);
            for(int j=0;j<3;j++){
                Plane orbit=tilted(j*TAU/3+f*4,.65+j*.39);
                arc(m,v,head,orbit,s*1.12+j*s*.12,f*3+j,Math.PI*1.60,0,compact?.025:.06,new int[]{CORE[1],0x4bd9e8,0xffc755}[j],alpha*.92f,12);
            }
            return;
        }
        if(k==3){waterWall(m,v,head,horizontal(d),compact?.6:Math.clamp(p.radius()*.21,2.4,4.1),compact?.45:Math.clamp(p.radius()*.15,1.8,2.8),f,alpha);return;}
        // Infernal bident-shaped head on a dark spear of crimson energy.
        Vec3 back=head.subtract(d.scale(1.3));line(m,v,back,head,.10,COLORS[4],alpha*.84f);
        for(int sign:new int[]{-1,1}){
            Vec3 flank=head.add(q.u.scale(sign*.5));
            line(m,v,head,flank,.10,COLORS[4],alpha);line(m,v,flank,flank.add(d.scale(.56)),.08,CORE[4],alpha);
        }
    }
    private static void compactImpact(Matrix4fc m,VertexConsumer v,int k,Vec3 c,double age,double f,double max,float alpha,Vec3 direction){
        double r=max*(.27+.80*f);
        if(k==1){
            for(int j=0;j<6;j++){
                double theta=j*TAU/6+age*.20;
                Vec3 head=c.add(GROUND.point(theta,r,Math.sin(theta*2)*r*.65));
                diamond(m,v,head,.09+.07*(1-f),.18+.10*(1-f),j%2==0?COLORS[1]:CORE[1],alpha);
                line(m,v,head,c.add(GROUND.point(theta,r*.30,0)),.026,COLORS[1],alpha*.67f);
            }
            diamond(m,v,c,r*.36*(1-f),r*.45*(1-f),CORE[1],alpha*.76f);
        } else if(k==2){
            Vec3 d=direction.normalize();Plane q=facing(d);
            bolt(m,v,c.subtract(d.scale(r*.7)),c.add(d.scale(r*.2)),.057,CORE[2],alpha,5);
            for(int j=0;j<4;j++){
                Vec3 tip=c.add(q.point(j*TAU/4+age*.12,r,0));
                bolt(m,v,c,tip,.032,COLORS[2],alpha*.84f,j);
            }
        } else impact(m,v,k,c,age,f,r,alpha,direction);
    }
    private static void impact(Matrix4fc m,VertexConsumer v,int k,Vec3 c,double age,double f,double max,float alpha,Vec3 direction){
        double r=Math.max(.24,max*(.28+.80*f));
        switch(k){
            case 0 -> {
                // Local time fragments turn into gold dust; large rewind impacts also have the new shockfront.
                double size=Math.min(max,5.0);
                for(int j=0;j<7;j++){
                    double q=j*2.39996323;
                    Vec3 at=c.add(GROUND.point(q,size*(.16+.48*f),.16+Math.sin(j*2.1)*size*.12+size*.30*f));
                    Vec3 top=at.add(0,.13+size*.18*(1-f),0);
                    Vec3 edge=at.add(GROUND.point(q+1.1,.08+size*.08*(1-f),0));
                    quad(m,v,at,edge,top,top,0xc77c23,alpha*.68f);
                    line(m,v,edge,top,.025,CORE[0],alpha*.81f);
                }
            }
            case 1 -> {
                // Fractured core, with the independent textured travelling shockfront.
                if(f<.42)diamond(m,v,c.add(0,.25,0),Math.min(1.3,max*.25)*(1-f/.42),Math.min(1.9,max*.32)*(1-f/.42),0x9d55e0,alpha*.85f);
            }
            case 2 -> forkBolt(m,v,c,c.add(0,Math.max(1.4,4.4*(1-f)),0),Math.max(.055,r*.03),alpha,5);
            case 3 -> waterWall(m,v,c,horizontal(direction),Math.max(.5,r),Math.max(.3,r*.8),f,alpha);
            case 4 -> {for(int j=0;j<3;j++){double q=j*TAU/3;Vec3 end=c.add(GROUND.point(q,r,.7*r));
                chain(m,v,c.add(0,.3,0),horizontal(end.subtract(c)),r,.05,age,alpha);}}
        }
    }
    private static void quad(Matrix4fc m,VertexConsumer v,Vec3 a,Vec3 b,Vec3 c,Vec3 d,int color,float alpha){
        float r=((color>>16)&255)/255f,g=((color>>8)&255)/255f,bl=(color&255)/255f;
        vertex(m,v,a,r,g,bl,alpha);vertex(m,v,b,r,g,bl,alpha);vertex(m,v,c,r,g,bl,alpha);vertex(m,v,d,r,g,bl,alpha);
    }
    private static void trident(Matrix4fc m,VertexConsumer v,Vec3 c,Plane q,double a,double size,double w,int col,float alpha){
        Vec3 forward=q.point(a,size,0);Vec3 flank=q.point(a+Math.PI/2,size*.43,0);
        line(m,v,c,c.add(forward),w,col,alpha);
        Vec3 t=c.add(forward.scale(.5));
        line(m,v,t,t.add(flank),w,col,alpha);line(m,v,t,t.subtract(flank),w,col,alpha);
        line(m,v,t.add(flank),c.add(forward).add(flank),w,col,alpha);
        line(m,v,t.subtract(flank),c.add(forward).subtract(flank),w,col,alpha);
    }
    private static void rays(Matrix4fc m,VertexConsumer v,Vec3 c,Plane q,double r,double spin,int n,double height,double w,int col,float a){
        for(int i=0;i<n;i++){
            double angle=spin+i*TAU/n;
            Vec3 p=c.add(q.point(angle,r*.80,0)),top=p.add(0,height*(i%2==0?1:.73),0);
            line(m,v,p,top,w,col,a);line(m,v,top,c.add(q.point(angle,r*.88,0)),w*.75,col,a*.7f);
        }
    }
    private static void rune(Matrix4fc m,VertexConsumer v,Vec3 c,Plane q,double a,double r,double height,double w,int col,float alpha,int type){
        Vec3 o=c.add(q.point(a,r,0));Vec3 radial=q.point(a,height,0),tangent=q.point(a+Math.PI/2,height*.65,0);
        Vec3 top=o.add(radial),bottom=o.subtract(radial);
        line(m,v,top,bottom,w,col,alpha);
        switch(type){
            case 0 -> {line(m,v,top,o.add(tangent),w,col,alpha);line(m,v,o.add(tangent),bottom,w,col,alpha);}
            case 1 -> {line(m,v,o.subtract(tangent),o.add(tangent),w,col,alpha);line(m,v,top,o.add(tangent),w,col,alpha);}
            case 2 -> {line(m,v,bottom,o.subtract(tangent),w,col,alpha);line(m,v,o.subtract(tangent),top,w,col,alpha);}
            default -> {line(m,v,top,o.subtract(tangent),w,col,alpha);line(m,v,top,o.add(tangent),w,col,alpha);}
        }
    }
    private static void polygon(Matrix4fc m,VertexConsumer v,Vec3 c,Plane q,int n,int skip,double r,double spin,double w,int col,float a){
        for(int j=0;j<n;j++)line(m,v,c.add(q.point(j*TAU/n+spin,r,0)),c.add(q.point(((j+skip)%n)*TAU/n+spin,r,0)),w,col,a);
    }
    private static void circle(Matrix4fc m,VertexConsumer v,Vec3 c,Plane q,double r,double start,double w,int col,float a,int n){arc(m,v,c,q,r,start,TAU,0,w,col,a,n);}
    private static void arc(Matrix4fc m,VertexConsumer v,Vec3 c,Plane q,double r,double start,double span,double lift,double w,int col,float a,int n){
        Vec3 prev=c.add(q.point(start,r,lift));
        for(int i=1;i<=n;i++){
            Vec3 next=c.add(q.point(start+span*i/n,r,lift));line(m,v,prev,next,w,col,a);prev=next;
        }
    }
    private static void bolt(Matrix4fc m,VertexConsumer v,Vec3 a,Vec3 b,double w,int col,float alpha,int seed){
        Vec3 d=b.subtract(a),u=facing(d).u;Vec3 prev=a;
        for(int i=1;i<=6;i++){
            double t=i/6.0;Vec3 p=a.add(d.scale(t)).add(u.scale(i==6?0:Math.sin(seed*2.9+i*5.4)*Math.min(.48,d.length()*.12)));
            line(m,v,prev,p,w,col,alpha);prev=p;
        }
    }
    private static void line(Matrix4fc m,VertexConsumer v,Vec3 a,Vec3 b,double w,int col,float opacity){
        Vec3 d=b.subtract(a);if(d.lengthSqr()<1e-8)return;
        Plane q=facing(d);Vec3 u=q.u.scale(w),s=q.v.scale(w);
        // Two crossing ribbons form a real, two-sided luminous 3D line from any view.
        float r=((col>>16)&255)/255f,g=((col>>8)&255)/255f,blue=(col&255)/255f;
        ribbon(m,v,a,b,u,r,g,blue,opacity);
        ribbon(m,v,a,b,s,r,g,blue,opacity);
    }
    private static void ribbon(Matrix4fc m,VertexConsumer v,Vec3 a,Vec3 b,Vec3 u,float r,float g,float bl,float alpha){
        vertex(m,v,a.add(u),r,g,bl,alpha);vertex(m,v,a.subtract(u),r,g,bl,alpha);
        vertex(m,v,b.subtract(u),r,g,bl,alpha);vertex(m,v,b.add(u),r,g,bl,alpha);
    }
    private static void vertex(Matrix4fc m,VertexConsumer v,Vec3 p,float r,float g,float b,float a){v.addVertex(m,(float)p.x,(float)p.y,(float)p.z).setColor(r,g,b,a);}
}


