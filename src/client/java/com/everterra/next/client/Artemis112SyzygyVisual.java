package com.everterra.next.client;

import com.everterra.next.mining.Artemis112Syzygy;
import com.everterra.next.mining.Artemis112Syzygy.Event;
import com.mojang.blaze3d.vertex.*;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import java.util.*;
import static com.everterra.next.client.ApeironGeometry.*;

/** Celestial event renderer. Three real textured, animated spheres with
 * depth, original localized nebula light, orbit ribbons and eclipse. */
public final class Artemis112SyzygyVisual {
 private static final Identifier[] SURFACES={id("artemis110_blue_moon"),id("artemis112_solar_echo"),id("artemis112_crimson_moon")};
 private static final Identifier HAZE=id("artemis112_nebula_haze"),HALO=Artemis110LunarVisual.HALO,SOLAR_HALO=id("artemis112_solar_corona");
 private static Identifier id(String s){return Identifier.fromNamespaceAndPath("everterra_next","textures/effect/"+s+".png");}
 private static final int[] TINT={0x91d5ff,0xffca72,0xf47b9c};
 private static final Map<Integer,Scene> scenes=new HashMap<>();
 private static ClientLevel world;private static long ready,planetFrames,overlapFrames,arrowFrames,impactFrames;
 public static long planetFrames(){return planetFrames;}public static long overlapFrames(){return overlapFrames;}public static long arrowFrames(){return arrowFrames;}public static long impactFrames(){return impactFrames;}
 private static final class Scene{final Event start;final long born;Event launch,impact;long launched,impacted,ended=-1;Scene(Event p,long now){start=p;born=now;}}
 private record Body(Vec3 pos,double radius,float opacity,float darkness,int kind,double age){}
 public record Gesture(float draw,float stance,float recoil,float follow,float lift){}
 private Artemis112SyzygyVisual(){}
 private static double age(Scene s,float partial){return world==null?0:Math.max(0,world.getGameTime()+partial-s.born);}
 private static void touch(ClientLevel l){if(l!=world){world=l;scenes.clear();ready=0;}}
 public static Gesture pose(int id,float partial){Scene s=scenes.get(id);if(s==null||s.ended>=0)return null;double t=age(s,partial);
  if(t>144)return null;float draw=(float)ease((t-78)/50),stance=(float)(ease(t/12)*(1-ease((t-132)/12))),lift=(float)ease((t-28)/24),recoil=t>=130?(float)(1-ease((t-130)/8)):0;
  if(t>=130)draw=0;return new Gesture(draw,stance,recoil,(float)ease((t-130)/14),lift);
 }
 public static float draw(int id,float partial){var x=pose(id,partial);return x==null?0:x.draw;}
 public static void register(){
  ClientPlayNetworking.registerGlobalReceiver(Event.TYPE,(p,ctx)->{
   var l=ctx.client().level;if(l==null||!p.valid()||!p.dimension().equals(l.dimension().identifier().toString()))return;touch(l);long now=l.getGameTime();
   if(p.phase()==Artemis112Syzygy.START){if(scenes.size()>=4&&!scenes.containsKey(p.caster()))return;scenes.put(p.caster(),new Scene(p,now));if(ctx.client().player!=null&&p.caster()==ctx.client().player.getId())ready=now+Artemis112Syzygy.COOLDOWN;return;}
   Scene s=scenes.get(p.caster());if(s==null||s.start.serial()!=p.serial())return;
   if(p.phase()==Artemis112Syzygy.LAUNCH){s.launch=p;s.launched=now;}
   else if(p.phase()==Artemis112Syzygy.IMPACT){s.impact=p;s.impacted=now;}
   else if(p.phase()==Artemis112Syzygy.END)s.ended=now;
  });
  ClientTickEvents.END_CLIENT_TICK.register(mc->{touch(mc.level);if(world!=null)scenes.values().removeIf(s->age(s,0)>430||s.ended>=0&&world.getGameTime()-s.ended>18);});
  LevelRenderEvents.COLLECT_SUBMITS.register(ctx->{
   if(world==null||world!=Minecraft.getInstance().level||scenes.isEmpty())return;
   var camera=ctx.levelState().cameraRenderState;Vec3 cam=camera.pos;float part=camera.cameraEntityPartialTicks;
   var current=scenes.values().stream().filter(s->(s.start.at().distanceToSqr(cam)<250*250||s.impact!=null&&s.impact.at().distanceToSqr(cam)<200*200)).limit(2).toList();if(current.isEmpty())return;
   List<Body> bodies=new ArrayList<>();for(Scene s:current)bodies.addAll(bodies(s,cam,part));
   // Soft localized colored haze behind the geometry, not a global sky replacement.
   ctx.submitNodeCollector().submitCustomGeometry(ctx.poseStack(),RenderTypes.entityTranslucentEmissive(HAZE),(pose,v)->{
    for(Body b:bodies){Vec3 n=unit(b.pos.scale(-1)),at=b.pos.subtract(n.scale(b.radius*.8));quad(pose,v,at,b.radius*2.9,TINT[b.kind],b.opacity*.87f);}
   });
   ctx.submitNodeCollector().submitCustomGeometry(ctx.poseStack(),RenderTypes.entityTranslucentEmissive(HALO),(pose,v)->{
    for(Body b:bodies){if(b.kind==0)Artemis110LunarVisual.drawHalo(pose,v,b.pos,b.radius,b.opacity);
     else if(b.kind==2)quad(pose,v,b.pos,b.radius*1.34,TINT[b.kind],b.opacity);}
   });
   ctx.submitNodeCollector().submitCustomGeometry(ctx.poseStack(),RenderTypes.entityTranslucentEmissive(SOLAR_HALO),(pose,v)->{
    for(Body b:bodies)if(b.kind==1)quad(pose,v,b.pos,b.radius*1.42,0xffd8a3,b.opacity);
   });
   for(int k:new int[]{1,0,2}){final int kind=k;
    ctx.submitNodeCollector().submitCustomGeometry(ctx.poseStack(),RenderTypes.entityTranslucentEmissive(SURFACES[k]),(pose,v)->{
     for(Body b:bodies)if(b.kind==kind){Body occult=b.kind==1?bodies.stream().filter(x->x.kind==0&&x.opacity>.35&&x.pos.length()<b.pos.length()+b.radius).min(Comparator.comparingDouble(x->x.pos.distanceToSqr(b.pos))).orElse(null):null;sphere(pose,v,b,occult);planetFrames++;}
    });
   }
   ctx.submitNodeCollector().submitCustomGeometry(ctx.poseStack(),RenderTypes.entityTranslucentEmissive(Artemis107FlightVisual.MATERIAL),(pose,v)->{
    for(Body b:bodies)orbits(pose,v,b);
    for(Scene s:current)effects(pose,v,s,cam,part);
   });
   ctx.submitNodeCollector().submitCustomGeometry(ctx.poseStack(),RenderTypes.entityTranslucentEmissive(Artemis114Fx.MATERIAL),(pose,v)->{
    for(Scene s:current)solidEffects(pose,v,s,cam,part);
   });
   ctx.submitNodeCollector().submitCustomGeometry(ctx.poseStack(),RenderTypes.entityTranslucentEmissive(Artemis114Plasma.MATERIAL),(pose,v)->{
    for(Scene s:current)plasmaEffects(pose,v,s,cam,part);
   });
   ctx.submitNodeCollector().submitCustomGeometry(ctx.poseStack(),RenderTypes.entityTranslucentEmissive(Artemis114Plasma.LOTUS_MATERIAL),(pose,v)->{
    for(Scene scene:current)if(scene.impact!=null){
     double t=world.getGameTime()+part-scene.impacted,r=Math.clamp(scene.impact.age(),40,100);Vec3 at=scene.impact.at().subtract(cam);
     if(t>=0&&t<36&&at.length()<r+100){int quality=Artemis98Quality.get();new Artemis114Plasma(pose,v,quality).lotus(at,t<20?t*.6:12+t-20,r,quality);}
    }
   });
   ctx.submitNodeCollector().submitCustomGeometry(ctx.poseStack(),RenderTypes.entityTranslucentEmissive(id("artemis114_burstglow")),(pose,v)->{
    for(Scene scene:current)if(scene.launch!=null&&scene.impact==null){
     double t=Math.max(0,world.getGameTime()+part-scene.launched);Vec3 d=unit(scene.launch.direction());
     Vec3 head=scene.launch.at().subtract(cam).add(d.scale(Math.min(Artemis112Syzygy.RANGE,t*Artemis112Syzygy.SPEED)));
     if(head.length()>3.5){quad(pose,v,head,.66,0xa6e9ff,.80f);quad(pose,v,head.subtract(d.scale(5.8)),.52,0x73baff,.36f);}
    }
    for(Scene scene:current)if(scene.impact!=null){
     double t=world.getGameTime()+part-scene.impacted,r=Math.clamp(scene.impact.age(),40,100);Vec3 at=scene.impact.at().subtract(cam);
     if(t<5)quad(pose,v,at,Math.min(4,at.length()*.15),0x86d7ff,(float)(.72*(1-ease(t/5))));
     double q=t-20;if(q>=0&&q<11){
      double k=ease(q/11),fade=1-k,sz=Math.min(r*(.035+.15*ease(q/6)),at.length()*.48);
      quad(pose,v,at.add(0,sz*.25,0),sz,0x90caff,(float)(.94*fade));
     }
    }
   });
  });
 }
 private static List<Body> bodies(Scene s,Vec3 cam,float partial){
  double t=age(s,partial),fade=s.ended>=0?1-ease((world.getGameTime()+partial-s.ended)/18.):1-ease((t-174)/40);
  if(fade<.01)return List.of();Vec3 d=unit(s.start.direction()),side=unit(d.cross(Y)),root=s.start.at().subtract(cam);
  // Arrange at different depths, move toward conjunction between 100-130.
  double absorb=ease((t-105)/25),sync=ease((t-82)/46),q0=ease((t-16)/30),q1=ease((t-25)/31),q2=ease((t-68)/28);
  ArrayList<Body> b=new ArrayList<>();
  Vec3 sun=root.subtract(d.scale(65)).add(0,34,0).add(side.scale(-25+6*sync));
  Vec3 moon=root.subtract(d.scale(57-3*sync)).add(0,35-1*sync,0).add(side.scale(25-44*sync));
  Vec3 red=root.subtract(d.scale(42)).add(0,17+2*sync,0).add(side.scale(7-3*sync));
  // Both centers separate at manifestation, silhouette alignment creates
  // an eclipse without changing the actual game's daylight or weather.
  if(q1>.015)b.add(new Body(sun,34*q1*(1-.12*absorb),(float)(q1*fade),(float)(.28*absorb),1,t));
  if(q0>.015)b.add(new Body(moon,29*q0*(1-.08*absorb),(float)(q0*fade),(float)(.65*sync+.2*absorb),0,t));
  if(q2>.015)b.add(new Body(red,21*q2*(1-.17*absorb),(float)(q2*fade),(float)(.38*absorb),2,t));
  if(sync>.85&&b.size()==3)overlapFrames++;
  return b;
 }
 private static void quad(PoseStack.Pose pose,VertexConsumer v,Vec3 c,double radius,int color,float a){
  if(c.length()<1||a<.01)return;Vec3 n=unit(c.scale(-1)),u=unit(n.cross(Y)),w=unit(u.cross(n));if(u.lengthSqr()<.001){u=X;w=unit(u.cross(n));}
  Vec3[] pts={c.subtract(u.scale(radius)).subtract(w.scale(radius)),c.add(u.scale(radius)).subtract(w.scale(radius)),c.add(u.scale(radius)).add(w.scale(radius)),c.subtract(u.scale(radius)).add(w.scale(radius))};
  int col=(Math.round(Math.clamp(a,0,1)*255)<<24)|color;float[][] uv={{0,1},{1,1},{1,0},{0,0}};
  for(int i=0;i<4;i++){Vec3 p=pts[i];v.addVertex(pose,(float)p.x,(float)p.y,(float)p.z).setColor(col).setUv(uv[i][0],uv[i][1]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose,(float)n.x,(float)n.y,(float)n.z);}
 }
 private static Vec3 spherePoint(Vec3 c,double r,double lon,double lat){double v=Math.cos(lat);return c.add(r*Math.cos(lon)*v,r*Math.sin(lat),r*Math.sin(lon)*v);}
 private static void sphere(PoseStack.Pose pose,VertexConsumer v,Body b,Body occult){
  if(b.radius<.1||b.pos.length()<b.radius*.90)return;int n=Artemis98Quality.get()>=3?48:Artemis98Quality.get()==2?40:28,m=n/2;
  Vec3 lamp=unit(b.pos.scale(-1).add(0,b.radius*.75,0));double spin=b.age*(b.kind==1?.004:.002);
  for(int i=0;i<n;i++)for(int j=0;j<m;j++){
   double a=i*TAU/n+spin,z=(i+1)*TAU/n+spin,l=-Math.PI/2+j*Math.PI/m,h=-Math.PI/2+(j+1)*Math.PI/m;
   vertex(pose,v,b,occult,lamp,spherePoint(b.pos,b.radius,a,l),1-i/(double)n,1-j/(double)m);
   vertex(pose,v,b,occult,lamp,spherePoint(b.pos,b.radius,a,h),1-i/(double)n,1-(j+1)/(double)m);
   vertex(pose,v,b,occult,lamp,spherePoint(b.pos,b.radius,z,h),1-(i+1)/(double)n,1-(j+1)/(double)m);
   vertex(pose,v,b,occult,lamp,spherePoint(b.pos,b.radius,z,l),1-(i+1)/(double)n,1-j/(double)m);
  }
 }
 private static void vertex(PoseStack.Pose pose,VertexConsumer v,Body b,Body occult,Vec3 lamp,Vec3 p,double u,double w){
  Vec3 n=unit(p.subtract(b.pos)),facing=unit(b.pos.scale(-1));double shade=b.kind==1?1:(.63+.37*Math.sqrt(Math.max(0,n.dot(lamp))));
  double eclipse=1-b.darkness*(1-Math.pow(1-Math.abs(n.dot(facing)),3));int light=(int)Math.clamp(255*shade*eclipse,0,255);
  double alpha=b.opacity;
  // Exact camera-ray occultation, so the near moon masks the solar surface
  // even on a translucent renderer that batches materials out of order.
  if(occult!=null){
    Vec3 ray=unit(p);double along=occult.pos.dot(ray),len=p.length();
    if(along>0&&along<len){double perp=Math.sqrt(Math.max(0,occult.pos.lengthSqr()-along*along));
      double edge=occult.radius-perp;if(edge>-.15){double near=along-Math.sqrt(Math.max(0,occult.radius*occult.radius-perp*perp));
       if(near<len)alpha*=1-ease((edge+.15)/.30)*occult.opacity;}}
  }
  int col=(Math.round((float)(255*alpha))<<24)|(light<<16)|(light<<8)|light;
  v.addVertex(pose,(float)p.x,(float)p.y,(float)p.z).setColor(col).setUv((float)u,(float)w).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose,(float)n.x,(float)n.y,(float)n.z);
 }
 private static void orbits(PoseStack.Pose pose,VertexConsumer v,Body b){
  int color=TINT[b.kind];double alpha=b.opacity;int layers=Artemis98Quality.get()>=2?4:2;
  for(int i=0;i<layers;i++){
   Vec3 n=unit(new Vec3(Math.cos(i*2.1+b.age*.008)*.65,.48+i*.14,Math.sin(i*2.1+b.age*.008)*.65));
   Artemis107FlightVisual.syzygyArc(pose,v,b.pos,n,b.radius*(1.12+i*.12),b.radius*(.042+.014*(i%2)),b.age*.018+i*TAU/layers,1.85+i*.32,color,(float)(alpha*(.76-i*.07)),64);
  }
  if(b.kind==1){
   for(int i=0;i<7;i++){double a=i*TAU/7+b.age*.013;Vec3 normal=unit(b.pos.scale(-1).add(Math.sin(a)*11,Math.cos(a)*9,0));
    Artemis107FlightVisual.syzygyArc(pose,v,b.pos,normal,b.radius*(1.03+.14*Math.sin(i*2.4+b.age*.05)),b.radius*.060,a,.68,0xffd28a,b.opacity*.68f,26);}
  }
 }
 private static void effects(PoseStack.Pose pose,VertexConsumer v,Scene s,Vec3 cam,float part){
  double t=age(s,part);var player=world.getEntity(s.start.caster());
  Vec3 p=player instanceof LivingEntity l?l.getPosition(part).subtract(cam):s.start.at().subtract(cam);Vec3 d=s.start.direction();
  if(t<130){
   double r=4.5*ease(t/16),a=ease(t/10)*(1-ease((t-115)/15));
   // 3D arcs under and around the archer; color accents converge near release.
   for(int j=0;j<4;j++){Vec3 center=p.add(0,.22+j*.47,0),normal=unit(new Vec3(.22*Math.cos(j*1.5),1,.22*Math.sin(j*1.5)));
    Artemis107FlightVisual.syzygyArc(pose,v,center,normal,r*(.8+j*.12),.12,t*.065+j*1.4,2.4,0x95dfff,(float)(a*.72),42);}
   if(t>=69){
    var bodies=bodies(s,cam,part);Vec3 tip=player instanceof LivingEntity caster?com.everterra.next.mining.Artemis98CrescentHunt.muzzle(caster,part).subtract(cam):p.add(d.scale(.72)).add(0,1.3,0);
    for(Body b:bodies){Vec3 from=b.pos.add(unit(tip.subtract(b.pos)).scale(b.radius*.95));
     double absorption=ease((t-70)/60.);/* P114 solid stream submitted once in the bounded geometry pass. */}
   }
  }
  if(s.launch!=null&&s.impact==null){
   double q=Math.max(0,world.getGameTime()+part-s.launched);Vec3 origin=s.launch.at().subtract(cam),axis=s.launch.direction(),head=origin.add(axis.scale(Math.min(Artemis112Syzygy.RANGE,q*Artemis112Syzygy.SPEED)));
   double far=Math.min(Artemis112Syzygy.RANGE,q*Artemis112Syzygy.SPEED),near=Math.max(0,far-36);ArrayList<Vec3> path=new ArrayList<>();for(int i=0;i<=18;i++)path.add(origin.add(axis.scale(near+(far-near)*i/18)));
   if(q<7)Artemis107FlightVisual.release(pose,v,origin,Vec3.ZERO,axis,q,true);arrowFrames++;
  }
  if(s.impact!=null){
   double q=Math.max(0,world.getGameTime()+part-s.impacted);Vec3 at=s.impact.at().subtract(cam),axis=s.impact.direction();if(q<Artemis112Syzygy.AFTERMATH){
    impactFrames++;
   }
  }
 }
 public static void camera(net.minecraft.client.renderer.state.level.CameraRenderState camera){
  if(world==null||Minecraft.getInstance().player==null)return;
  Scene s=scenes.get(Minecraft.getInstance().player.getId());if(s==null)return;
  double t=age(s,camera.cameraEntityPartialTicks),kick=t>=130&&t<138?(1-ease((t-130)/8))*.055:0;
  if(s.impact!=null){double q=world.getGameTime()+camera.cameraEntityPartialTicks-s.impacted-17;
   if(q>=0&&q<12)kick+=.045*(1-ease(q/12))*Math.sin(q*.92);}
  if(kick!=0)camera.viewRotationMatrix.rotateX((float)-kick);
 }
 private static void plasmaEffects(PoseStack.Pose pose,VertexConsumer v,Scene s,Vec3 cam,float partial){
  double t=age(s,partial);int quality=Artemis98Quality.get();Artemis114Plasma plasma=new Artemis114Plasma(pose,v,quality);
  if(t>=69&&t<130){
   var e=world.getEntity(s.start.caster());if(e instanceof LivingEntity l){Vec3 to=com.everterra.next.mining.Artemis98CrescentHunt.muzzle(l,partial).subtract(cam);double charge=ease((t-69)/52),compress=ease((t-122)/8);
    for(Body b:bodies(s,cam,partial))plasma.stream(b.pos.add(unit(to.subtract(b.pos)).scale(b.radius*.96)),to,b.kind,t,charge,compress,quality);
   }
  }
  if(s.launch!=null&&s.impact==null){
   double q=Math.max(0,world.getGameTime()+partial-s.launched);Vec3 d=unit(s.launch.direction()),at=s.launch.at().subtract(cam).add(d.scale(Math.min(Artemis112Syzygy.RANGE,q*Artemis112Syzygy.SPEED)));
   if(at.length()>3)plasma.arrow(at,d,q,1,quality);
  }
  if(s.impact!=null){double q=Math.max(0,world.getGameTime()+partial-s.impacted);Vec3 at=s.impact.at().subtract(cam);double r=Math.clamp(s.impact.age(),40,100);
   if(q<Artemis112Syzygy.AFTERMATH&&at.length()<r+140)plasma.blast(at,q,r,quality);}
 }
 private static void solidEffects(PoseStack.Pose pose,VertexConsumer v,Scene s,Vec3 cam,float partial){
  double t=age(s,partial);int quality=Artemis98Quality.get();
  Artemis114Fx g=new Artemis114Fx(pose,v,quality);
  if(s.launch!=null&&s.impact==null){
   double q=Math.max(0,world.getGameTime()+partial-s.launched);
   Vec3 at=s.launch.at().subtract(cam),d=unit(s.launch.direction()),head=at.add(d.scale(Math.min(Artemis112Syzygy.RANGE,q*Artemis112Syzygy.SPEED)));
   if(head.length()>2.7){
    g.arrow(head,d,q,1,quality);
    Plane plane=basis(d);double far=Math.min(Artemis112Syzygy.RANGE,q*Artemis112Syzygy.SPEED),length=Math.min(44,far);
    for(int j=0;j<3;j++){Vec3 old=null;int steps=quality>=2?26:14;for(int i=0;i<=steps;i++){double f=i/(double)steps;
     Vec3 p=head.subtract(d.scale(6+length*(1-f))).add(plane.point(q*.13+j*TAU/3+f*3.8,(.62+.38*(1-f))*envelope(f),0));
     if(old!=null)g.slender(old,p,.085*envelope(f)+.018,Artemis114Fx.PALETTE[j],.68*f);old=p;}
    }
    // No in-flight pressure rings: a clean recognizable arrow silhouette.
   }
   if(q<10){double f=ease(q/10);for(int j=0;j<2;j++)g.arc(at.add(d.scale(.25+j*.3)),basis(d),.7+3.3*f,.14,q*.2+j,TAU*.69,Artemis114Fx.ICE,.72*(1-f),24);}
  }
  if(t>=69&&t<130){
   var e=world.getEntity(s.start.caster());
   if(e instanceof LivingEntity l){Vec3 to=com.everterra.next.mining.Artemis98CrescentHunt.muzzle(l,partial).subtract(cam);
    double charge=ease((t-69)/52),compression=ease((t-122)/8);
    for(Body b:bodies(s,cam,partial))g.stream(b.pos.add(unit(to.subtract(b.pos)).scale(b.radius*.96)),to,b.kind,t,charge,compression,quality);
   }
  }
  if(t>=78&&t<130){
   var e=world.getEntity(s.start.caster());if(e instanceof LivingEntity l && (Minecraft.getInstance().player==null||l!=Minecraft.getInstance().player||!Minecraft.getInstance().options.getCameraType().isFirstPerson())){
    Vec3 d=unit(l.getLookAngle());double q=ease((t-78)/52),compress=ease((t-122)/8),scale=.14+.36*q;
    Vec3 at=com.everterra.next.mining.Artemis98CrescentHunt.muzzle(l,partial).subtract(cam).add(d.scale(5.8*scale));
    if(at.length()>3.3)g.arrow(at,d,t,scale,quality);
    if(compress>.01&&at.length()>2.5)g.arc(at,basis(d),2.5*(1-.73*compress),.16,t*.22,TAU*.9,Artemis114Fx.ICE,.8,28);
   }
  }
  if(s.impact!=null){
   double q=Math.max(0,world.getGameTime()+partial-s.impacted),r=Math.clamp(s.impact.age(),40,100);
   Vec3 at=s.impact.at().subtract(cam);if(q<Artemis112Syzygy.AFTERMATH&&at.length()<r+150)g.impact(at,q,r,quality);
  }
  g.end();
 }
 public static void hud(GuiGraphicsExtractor g,Minecraft mc,String key){
  if(world==null||mc.player==null)return;int cd=(int)Math.max(0,ready-world.getGameTime());String text=key+" The Final Eclipse"+(cd>0?" "+((cd+19)/20)+"s":" (Focus 5/5)");
  g.text(mc.font,text,6,g.guiHeight()-97,cd>0?0xffaab9d2:0xffe3d0a2,true);
  Scene s=scenes.get(mc.player.getId());if(s==null||s.ended>=0)return;double t=age(s,0);
  String phase=t<16?"CELESTIAL AWAKENING":t<44?"MANIFESTATION OF THE HEAVENS":t<70?"ASCENSION OF ARTEMIS":t<100?"CELESTIAL CONVERGENCE":t<122?"ABSOLUTE ECLIPSE":t<130?"ABSOLUTE COMPRESSION":"HEAVENLY JUDGMENT";
  g.text(mc.font,phase,(g.guiWidth()-mc.font.width(phase))/2,g.guiHeight()/2-58,0xffcfeaff,true);
  if(t>=100&&t<130&&mc.options.getCameraType().isFirstPerson()){
   int x=g.guiWidth()/2,y=g.guiHeight()/2;double r=36-12*ease((t-100)/30);
   for(int i=0;i<72;i++){double a=i*TAU/72;if(i%18<3)continue;int px=x+(int)(Math.cos(a)*r),py=y+(int)(Math.sin(a)*r);g.fill(px,py,px+1,py+1,0xffb6e9ff);}
  }
 }
}
