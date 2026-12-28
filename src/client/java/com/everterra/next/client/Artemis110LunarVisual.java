package com.everterra.next.client;

import com.everterra.next.mining.Artemis110LunarSkill;
import com.everterra.next.mining.Artemis110LunarSkill.Event;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import java.util.*;
import static com.everterra.next.client.ApeironGeometry.*;

/** Original stylized lunar HUD, world moon and magical light trails.
 * The reticle is visual only, never locks or changes target selection. */
public final class Artemis110LunarVisual {
 private static final Identifier MOON=Identifier.fromNamespaceAndPath("everterra_next","textures/effect/artemis110_blue_moon.png");
 static final Identifier HALO=Identifier.fromNamespaceAndPath("everterra_next","textures/effect/artemis110_moon_halo.png");
 private static final Identifier MATERIAL=Identifier.fromNamespaceAndPath("everterra_next","textures/effect/artemis98_moonfall_material.png");
 private static ClientLevel world;
 private record Scene(Event p,long born,double priorCharge){}
 private static final Map<Integer,Scene> stances=new HashMap<>();
 private static final ArrayList<Scene> effects=new ArrayList<>();
 private static long ready,moonFrames,reticleFrames,shotFrames,impactFrames;
 public static long moonFrames(){return moonFrames;}public static long reticleFrames(){return reticleFrames;}public static long shotFrames(){return shotFrames;}public static long impactFrames(){return impactFrames;}
 private Artemis110LunarVisual(){}
 private static void touch(ClientLevel l){if(world!=l){world=l;stances.clear();effects.clear();ready=0;}}
 private static double age(Scene e,float partial){return world==null?0:Math.max(0,world.getGameTime()+partial-e.born);}
 public record Gesture(float draw,float stance,float recoil,float follow){}
 public static Gesture pose(int id,float partial){
  Scene e=stances.get(id);if(e==null)return null;double t=age(e,partial);
  if(e.p.phase()==Artemis110LunarSkill.START){return new Gesture((float)ease(t/Artemis110LunarSkill.FULL),(float)ease(t/6),0,0);}
  if(e.p.phase()==Artemis110LunarSkill.QUICK){
   if(t>Artemis110LunarSkill.RAPID_DURATION+6)return null;double cycle=(t+3)%4;float tension=(float)ease((cycle-.70)/2.65),kick=(float)(cycle<1.2?1-ease(cycle/1.2):0);
   return new Gesture(t>Artemis110LunarSkill.RAPID_DURATION-1?0:tension,(float)(1-ease((t-Artemis110LunarSkill.RAPID_DURATION)/6)),kick,(float)ease((t-Artemis110LunarSkill.RAPID_DURATION)/6));
  }
  if(e.p.phase()==Artemis110LunarSkill.CHARGED){if(t>10)return null;return new Gesture(0,(float)(1-ease(t/10)),(float)(1-ease(t/6)),(float)ease(t/10));}
  return null;
 }
 public static boolean isCharging(int id){var e=stances.get(id);return e!=null&&e.p.phase()==Artemis110LunarSkill.START&&age(e,0)>=Artemis110LunarSkill.HOLD;}
 public static float draw(int id,float partial){var g=pose(id,partial);return g==null?0:g.draw;}
 public static void register(){
  ClientPlayNetworking.registerGlobalReceiver(Event.TYPE,(p,ctx)->{
   var l=ctx.client().level;if(l==null||!p.valid()||!p.dimension().equals(l.dimension().identifier().toString()))return;touch(l);
   long now=l.getGameTime();int phase=p.phase();
   if(phase<=Artemis110LunarSkill.CHARGED){
    Scene before=stances.get(p.caster());double previous=before==null?0:age(before,0);
    if(stances.size()>=32&&!stances.containsKey(p.caster()))return;
    stances.put(p.caster(),new Scene(p,now,previous));
    if(phase!=0&&ctx.client().player!=null&&p.caster()==ctx.client().player.getId())ready=now+p.ticks();
   }else if(phase==Artemis110LunarSkill.CANCEL)stances.remove(p.caster());
   else{
    if(phase==Artemis110LunarSkill.IMPACT)effects.removeIf(e->e.p.phase()==Artemis110LunarSkill.SHOT&&e.p.serial()==p.serial()&&e.p.caster()==p.caster());
    if(effects.size()>=96)effects.removeFirst();effects.add(new Scene(p,now,0));
   }
  });
  ClientTickEvents.END_CLIENT_TICK.register(mc->{touch(mc.level);if(world!=null){stances.values().removeIf(e->age(e,0)>(e.p.phase()==0?Artemis110LunarSkill.MAX_HOLD:e.p.phase()==Artemis110LunarSkill.QUICK?Artemis110LunarSkill.RAPID_DURATION+8:24));effects.removeIf(e->age(e,0)>e.p.ticks());}});
  LevelRenderEvents.COLLECT_SUBMITS.register(ctx->{
   if(world==null||world!=Minecraft.getInstance().level||(stances.isEmpty()&&effects.isEmpty()))return;
   var camera=ctx.levelState().cameraRenderState;Vec3 cam=camera.pos;float partial=camera.cameraEntityPartialTicks;
   var moons=stances.values().stream().filter(e->(e.p.phase()==0&&age(e,partial)>=Artemis110LunarSkill.HOLD)||(e.p.phase()==Artemis110LunarSkill.CHARGED&&age(e,partial)<18)).limit(3).toList();
   if(!moons.isEmpty()){
    ctx.submitNodeCollector().submitCustomGeometry(ctx.poseStack(),RenderTypes.entityTranslucentEmissive(HALO),(pose,v)->{for(var e:moons)halo(pose,v,e,cam,partial);});
    ctx.submitNodeCollector().submitCustomGeometry(ctx.poseStack(),RenderTypes.entityTranslucentEmissive(MOON),(pose,v)->{for(var e:moons)moon(pose,v,e,cam,partial);});
    ctx.submitNodeCollector().submitCustomGeometry(ctx.poseStack(),RenderTypes.entityTranslucentEmissive(MATERIAL),(pose,v)->{for(var e:moons)corona(pose,v,e,cam,partial);});
   }
   if(!stances.isEmpty()){
    var casting=List.copyOf(stances.values());
    ctx.submitNodeCollector().submitCustomGeometry(ctx.poseStack(),RenderTypes.entityTranslucentEmissive(MATERIAL),(pose,v)->{
     Mesh g=new Mesh(pose,v,1);for(var e:casting)targeting(g,e,cam,partial);
    });
   }
   if(!effects.isEmpty()){
    var snapshot=List.copyOf(effects);
    ctx.submitNodeCollector().submitCustomGeometry(ctx.poseStack(),RenderTypes.entityTranslucentEmissive(Artemis107FlightVisual.MATERIAL),(pose,v)->{
     for(var e:snapshot){
      double t=age(e,partial);var p=e.p;if(p.at().distanceToSqr(cam)>110*110)continue;
      Vec3 origin=p.at().subtract(cam);boolean strong=p.power()>=.12f,empowered=p.power()>0&&!strong;
      if(p.phase()==Artemis110LunarSkill.SHOT){
       double speed=strong?2.6:2.25,head=Math.min(strong?72:48,t*speed),tail=Math.max(0,head-(strong?9:6));
       if(head<=.04)continue;ArrayList<Vec3> trail=new ArrayList<>();for(int i=0;i<=12;i++)trail.add(origin.add(p.direction().scale(tail+(head-tail)*i/12)));
       if(Artemis107FlightVisual.flight(pose,v,trail,Vec3.ZERO,p.direction(),t,1,strong||empowered,3,strong))shotFrames++;
       Artemis107FlightVisual.release(pose,v,origin,Vec3.ZERO,p.direction(),t,strong||empowered);
       if(!strong)Artemis107FlightVisual.sovereignBolt(pose,v,trail.getLast(),p.direction(),t,false,empowered);
      }else{Artemis107FlightVisual.burst(pose,v,origin,Vec3.ZERO,p.direction(),t,p.ticks(),strong||empowered,3,strong);Artemis107FlightVisual.sovereignImpact(pose,v,origin,p.direction(),t,p.ticks(),p.power(),strong);impactFrames++;}
     }
    });
    ctx.submitNodeCollector().submitCustomGeometry(ctx.poseStack(),RenderTypes.entityTranslucentEmissive(Artemis114Fx.MATERIAL),(pose,v)->{
     int quality=Artemis98Quality.get();Artemis114Fx g=new Artemis114Fx(pose,v,quality);
     for(var e:snapshot){
      var p=e.p;double t=age(e,partial);if(p.at().distanceToSqr(cam)>110*110)continue;Vec3 origin=p.at().subtract(cam);
      boolean strong=p.power()>=.12f,empowered=p.power()>0&&!strong;
      if(p.phase()==Artemis110LunarSkill.SHOT){
       double distance=Math.min(strong?72:48,t*(strong?2.6:2.25));if(distance<.15)continue;
       Vec3 head=origin.add(p.direction().scale(distance));
       if(head.length()>2.1)g.lunarArrow(head,p.direction(),t,strong?.48:empowered?.29:.19,quality,strong);
       if(t<6&&strong)g.arc(origin,basis(p.direction()),.5+2.1*ease(t/6),.20,t*.15,TAU*.89,Artemis114Fx.ICE,1-ease(t/6),24);
      }else if(strong){double f=ease(t/p.ticks());g.wave(origin.add(0,-.35,0),(2.5+3*p.power())*f,.20+.8*(1-f),t,Artemis114Fx.ICE,1-f,quality>=2?1:0);}
     }
     g.end();
    });
    ctx.submitNodeCollector().submitCustomGeometry(ctx.poseStack(),RenderTypes.entityTranslucentEmissive(MATERIAL),(pose,v)->{
     Mesh g=new Mesh(pose,v,1);
     for(var e:snapshot){
      if(e.p.phase()!=Artemis110LunarSkill.IMPACT||e.p.power()<.12f)continue;
      double t=ease(age(e,partial)/e.p.ticks()),r=(2.5+3*e.p.power())*t;float a=(float)((1-t)*.8);Vec3 at=e.p.at().subtract(cam);
      g.shock(at.add(0,-.30,0),r,.55*(1-t)+.15,age(e,partial)*.14,t,0xdefaff,0x559ff0,a*.76f,56);
      for(int j=0;j<30;j++){double ang=j*GOLDEN;Vec3 d=unit(new Vec3(Math.cos(ang),.14+.77*hash(j,5),Math.sin(ang)));
       Vec3 p=at.add(d.scale(r*(.55+.45*hash(j,9))));g.beam(p.subtract(d.scale(.7*(1-t))),p,.018,0xadeeff,a*.75f,4);}

     }
    });
   }
  });
 }
 private static void targeting(Mesh g,Scene e,Vec3 cam,float partial){
  if(!(world.getEntity(e.p.caster()) instanceof LivingEntity p))return;
  var mc=Minecraft.getInstance();
  if(mc.player!=null&&p.getId()==mc.player.getId()&&mc.options.getCameraType().isFirstPerson())return;
  double t=age(e,partial);if(e.p.phase()!=0||t<Artemis110LunarSkill.HOLD)return;
  double q=ease((t-Artemis110LunarSkill.HOLD)/(Artemis110LunarSkill.FULL-Artemis110LunarSkill.HOLD));
  Vec3 d=unit(p.getLookAngle()),at=com.everterra.next.mining.Artemis98CrescentHunt.muzzle(p,partial).subtract(cam);Plane plane=basis(d);
  if(at.lengthSqr()>70*70)return;
  for(int j=0;j<2;j++){
   double r=(.46-j*.10)*(1.10-.20*q),z=.30+j*(.32-.11*q),rotation=t*(j%2==0?.06:-.045);
   Vec3 center=at.add(d.scale(z));float alpha=(float)(.23+.40*q);
   for(int k=0;k<4;k++){
    double ang=rotation+k*TAU/4;
    for(int i=0;i<11;i++){double a=ang+i*TAU/4*.74/11,b=ang+(i+1)*TAU/4*.74/11;
     g.beam(center.add(plane.point(a,r,0)),center.add(plane.point(b,r,0)),.009,0xa2deff,alpha,3);}
    g.beam(center.add(plane.point(ang,r+.045,0)),center.add(plane.point(ang,r-.025,0)),.013,WHITE,alpha,3);
   }
  }
  if(q>.08){
   Vec3 flat=new Vec3(d.x,0,d.z).normalize(),right=unit(d.cross(Y));
   // Moonlight starts from the visible near surface, not the distant center.
   // A few tiny traveling sparks trace the draw, avoiding opaque spaghetti.
   Vec3 start=p.position().subtract(flat.scale(6.9)).add(0,5.8,0).subtract(cam);
   for(int i=0;i<3;i++){
    double f=(t*.075+i*.29)%1;Vec3 prev=null;
    for(int j=0;j<=6;j++){double k=Math.clamp(f+j*.028,0,1);
     Vec3 point=start.lerp(at,k).add(right.scale(Math.sin(Math.PI*k)*(i-1)*.9)).add(0,Math.sin(Math.PI*k)*.5,0);
     if(prev!=null)g.beam(prev,point,.027+.027*Math.sin(Math.PI*j/6),0x9de6ff,(float)(.40+.52*q),5);
     prev=point;
    }
   }
  }

 }
 private record Globe(Vec3 center,Vec3 facing,double radius,float alpha,double time){}
 private static Globe globe(Scene e,Vec3 cam,float partial){
  if(!(world.getEntity(e.p.caster()) instanceof LivingEntity p))return null;
  double t=age(e,partial),duration=e.p.phase()==0?t:e.priorCharge;
  double q=ease((duration-Artemis110LunarSkill.HOLD)/22),fade=e.p.phase()==0?1:1-ease(t/18);
  Vec3 f=p.getLookAngle();f=new Vec3(f.x,0,f.z);if(f.lengthSqr()<.001)f=new Vec3(0,0,1);f=f.normalize();
  Vec3 center=p.position().subtract(f.scale(14.5)).add(0,8.3,0).subtract(cam);
  double radius=7.8*q;
  if(radius<.05||center.length()>105||center.length()<radius*.85)return null;
  return new Globe(center,f,radius,(float)(q*fade),t);
 }
 private static void moon(PoseStack.Pose pose,VertexConsumer v,Scene e,Vec3 cam,float partial){
  var b=globe(e,cam,partial);if(b==null||b.alpha<.01)return;
  Artemis98MoonfallVisual.renderVerdictMoon(pose,v,b.center,b.facing,b.radius,b.alpha,b.time);moonFrames++;
 }
 private static void halo(PoseStack.Pose pose,VertexConsumer v,Scene e,Vec3 cam,float partial){
  var b=globe(e,cam,partial);if(b==null||b.alpha<.01)return;
  drawHalo(pose,v,b.center,b.radius,b.alpha);
 }
 static void drawHalo(PoseStack.Pose pose,VertexConsumer v,Vec3 center,double radius,float alpha){
  if(radius<.05||alpha<.01||center.length()<radius*.85)return;Vec3 n=unit(center.scale(-1)),side=unit(n.cross(Y)),up=unit(side.cross(n));
  if(side.lengthSqr()<.001){side=X;up=unit(side.cross(n));}
  double width=radius*1.34;Vec3 at=center;
  Vec3[] pts={at.subtract(side.scale(width)).subtract(up.scale(width)),at.add(side.scale(width)).subtract(up.scale(width)),at.add(side.scale(width)).add(up.scale(width)),at.subtract(side.scale(width)).add(up.scale(width))};
  float[][] uv={{0,1},{1,1},{1,0},{0,0}};
  int col=(Math.round(alpha*255)<<24)|0xffffff;
  for(int i=0;i<4;i++){Vec3 p=pts[i];v.addVertex(pose,(float)p.x,(float)p.y,(float)p.z).setColor(col).setUv(uv[i][0],uv[i][1]).setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).setLight(net.minecraft.util.LightCoordsUtil.FULL_BRIGHT).setNormal(pose,(float)n.x,(float)n.y,(float)n.z);}

 }
 private static void corona(PoseStack.Pose pose,VertexConsumer v,Scene e,Vec3 cam,float partial){
  var b=globe(e,cam,partial);if(b==null||b.alpha<.01)return;
  Mesh g=new Mesh(pose,v,1);Vec3 axis=b.facing,side=axis.cross(Y).normalize();
  for(int j=0;j<3;j++){
   double radius=b.radius*(1.02+j*.034),depth=-.10-j*.08;float a=b.alpha*(.72f-j*.19f);
   for(int i=0;i<80;i++){double t=i*TAU/80,n=(i+1)*TAU/80;
    if(j==2&&(i/4)%2==1)continue;
    Vec3 p=b.center.add(side.scale(Math.cos(t)*radius)).add(0,Math.sin(t)*radius,0).add(axis.scale(depth));
    Vec3 q=b.center.add(side.scale(Math.cos(n)*radius)).add(0,Math.sin(n)*radius,0).add(axis.scale(depth));
    g.beam(p,q,.023+j*.014,j==0?0xe3f9ff:0x77abf5,a,4);
   }
  }
  for(int j=0;j<5;j++){double turn=b.time*.028+j*TAU/5;g.filamentArc(b.center,basis(b.facing.add(side.scale(.18*Math.sin(turn)))),b.radius*(1.05+j*.035),.16,turn,1.35,b.time,0x76bcff,b.alpha*.39f,28);}
  for(int i=0;i<68;i++){double t=i*GOLDEN+b.time*.012,rr=b.radius*(1.05+.32*hash(i,1));
   Vec3 p=b.center.add(side.scale(Math.cos(t)*rr)).add(0,Math.sin(t)*rr,0).add(axis.scale(-.18));
   double k=.055+.15*hash(i,2);g.beam(p.add(0,-k,0),p.add(0,k,0),.040,ICE,b.alpha*.91f,4);g.beam(p.add(side.scale(-k*.5)),p.add(side.scale(k*.5)),.032,WHITE,b.alpha*.85f,4);
  }
 }
 private static void line(GuiGraphicsExtractor g,int cx,int cy,double a,double r,double b,double s,int color){
  int x=(int)Math.round(cx+Math.cos(a)*r),y=(int)Math.round(cy+Math.sin(a)*r),xx=(int)Math.round(cx+Math.cos(b)*s),yy=(int)Math.round(cy+Math.sin(b)*s);
  int n=Math.max(1,Math.max(Math.abs(xx-x),Math.abs(yy-y)));
  for(int i=0;i<=n;i++){int px=x+(xx-x)*i/n,py=y+(yy-y)*i/n;g.fill(px,py,px+1,py+1,color);}
 }
 public static void camera(net.minecraft.client.renderer.state.level.CameraRenderState camera){
  var local=Minecraft.getInstance().player;if(local==null||world==null||camera.viewRotationMatrix==null||!Minecraft.getInstance().options.getCameraType().isFirstPerson())return;
  var e=stances.get(local.getId());if(e==null||e.p.phase()!=Artemis110LunarSkill.CHARGED)return;
  double t=age(e,camera.cameraEntityPartialTicks);if(t>=0&&t<5){float kick=(float)(Math.sin(t*Math.PI/5)*.021*(.45+.55*e.p.power()));camera.viewRotationMatrix.rotateX(-kick);}
 }
 public static void hud(GuiGraphicsExtractor g,Minecraft mc,String key){
  if(world==null||mc.player==null)return;int cd=(int)Math.max(0,ready-world.getGameTime());
  String label=key+" Lunar Sovereignty"+(cd>0?" "+((cd+19)/20)+"s":" (Tap / Hold)");
  g.text(mc.font,label,6,g.guiHeight()-85,cd>0?0xff9eacc2:0xffc7eaff,true);
  Scene e=stances.get(mc.player.getId());if(e==null||e.p.phase()!=0||age(e,0)<Artemis110LunarSkill.HOLD)return;
  double t=age(e,mc.getDeltaTracker().getGameTimeDeltaPartialTick(false)),q=sat((t-Artemis110LunarSkill.HOLD)/(Artemis110LunarSkill.FULL-Artemis110LunarSkill.HOLD));
  if(!mc.options.getCameraType().isFirstPerson())return;reticleFrames++;
  int cx=g.guiWidth(),cy=g.guiHeight();double r=Math.clamp(g.guiHeight()*.18,31,60)*2,inner=r*.57;var matrix=g.pose();matrix.pushMatrix();matrix.scale(.5f,.5f);
  int pale=0xffc6f8ff,blue=0xb06ce9ff,dark=0x605591bb;
  for(int i=0;i<192;i++){double a=i*TAU/192,b=(i+1)*TAU/192;if(i%48>4&&i%48<43)line(g,cx,cy,a,r,b,r,blue);if(i%24>2)line(g,cx,cy,a,inner,b,inner,dark);}
  for(int i=0;i<60;i++){double a=-Math.PI/2+i*TAU/60;line(g,cx,cy,a,r-14,a,r-6,i<q*60?pale:dark);}
  for(int j=0;j<4;j++){double a=j*TAU/4;line(g,cx,cy,a,r+8,a,r+24,pale);line(g,cx,cy,a-.07,r+12,a,r+4,blue);line(g,cx,cy,a+.07,r+12,a,r+4,blue);}
  for(int i=0;i<36;i++){double a=i*TAU/36+t*.025;line(g,cx,cy,a,inner+8,a+.026,inner+8,blue);}
  matrix.popMatrix();cx/=2;cy/=2;r/=2;String text=q>=1?"FULL MOON JUDGMENT":"LUNAR CHARGE "+(int)(q*100)+"%";g.text(mc.font,text,cx-mc.font.width(text)/2,cy+(int)r+17,pale,true);
 }
}
