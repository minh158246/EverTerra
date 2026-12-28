package com.everterra.next.client;

import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;
import static com.everterra.next.client.ApeironGeometry.*;

/** Bounded, analytic mesh submission using a single white material. No per-face
 * material-atlas hashing, duplicated translucent surfaces or per-block scans.
 * All positions are game-camera relative. Shape is independent of quality. */
final class Artemis114Fx {
 static final Identifier MATERIAL=Identifier.fromNamespaceAndPath("everterra_next","textures/effect/artemis114_white.png");
 static final int DEEP=0x102754, MID=0x254fba, BLUE=0x439bff, ICE=0x86d7ff, WHITE=0xf3f7ff, GOLD=0xffd27a, RED=0xd65070;
 static final int[] PALETTE={ICE,GOLD,RED};
 static final double[][] ANGLES=new double[3][];
 static {for(int i=0;i<3;i++){int n=24<<i;ANGLES[i]=new double[(n+1)*2];for(int j=0;j<=n;j++){ANGLES[i][2*j]=Math.cos(TAU*j/n);ANGLES[i][2*j+1]=Math.sin(TAU*j/n);}}}
 static long vertices,frames,maxFrameVertices;
 private final PoseStack.Pose pose;private final VertexConsumer out;private int budget,emitted;
 Artemis114Fx(PoseStack.Pose p,VertexConsumer v,int quality){pose=p;out=v;budget=quality>=2?6600:quality==1?4000:2600;}
 void end(){vertices+=emitted;frames++;maxFrameVertices=Math.max(maxFrameVertices,emitted);}
 private static int argb(int c,double a){return (Math.round((float)(255*sat(a)))<<24)|c;}
 private void v(Vec3 p,int c,Vec3 n){
  out.addVertex(pose,(float)p.x,(float)p.y,(float)p.z).setColor(c).setUv(.5f,.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose,(float)n.x,(float)n.y,(float)n.z);emitted++;
 }
 private void q(Vec3 a,Vec3 b,Vec3 c,Vec3 d,int ca,int cb,int cc,int cd){
  if(budget<4)return;budget-=4;Vec3 cross=b.subtract(a).cross(d.subtract(a)),n=cross.lengthSqr()>1e-8?cross.normalize():Y;
  v(a,ca,n);v(b,cb,n);v(c,cc,n);v(d,cd,n);
 }
 private void face(Vec3 a,Vec3 b,Vec3 c,Vec3 d,int color){
  q(a,b,c,d,argb(color,1),argb(color,1),argb(color,1),argb(color,1));
 }
 /** Saturated faceted shaft with bevels and a pale narrow edge; no ribbon can obscure it. */
 private void shaft(Vec3 a,Vec3 b,Plane p,double r0,double r1,int dark,int light,int sides){
  for(int k=0;k<sides;k++){double x=k*TAU/sides,y=(k+1)*TAU/sides;
    int col=mix(dark,light,.15+.85*Math.abs(Math.sin(x+.45)));
    face(a.add(p.point(x,r0,0)),a.add(p.point(y,r0,0)),b.add(p.point(y,r1,0)),b.add(p.point(x,r1,0)),col);
  }
 }
 void arrow(Vec3 head,Vec3 axis,double age,double scale,int quality){
  Vec3 d=unit(axis);Plane p=basis(d);
  Vec3 tail=head.subtract(d.scale(7.3*scale)),neck=head.subtract(d.scale(1.8*scale));
  // Eight-sided narrow core and overlapping metallic blade shoulders.
  shaft(tail,neck,p,.075*scale,.105*scale,0x347ec1,0xd9f6ff,8);
  shaft(neck,head,p,.085*scale,.012*scale,0x4389d7,WHITE,6);
  shaft(neck.subtract(d.scale(.18*scale)),neck,p,.13*scale,.21*scale,0x326bc6,0xb8ecff,8);
  for(int j=0;j<4;j++){
   double a=j*TAU/4;Vec3 u=p.point(a,1,0),s=p.point(a+Math.PI/2,1,0);
   Vec3 edge=neck.subtract(d.scale(.20*scale)).add(u.scale(.64*scale)),tip=head.add(d.scale(.18*scale));
   // Blade spine and visible ivory cutting edge, triangular faces.
   Vec3 shoulder=neck.subtract(d.scale(.69*scale)).add(u.scale(.12*scale));
   face(shoulder,edge,tip,tip,j%2==0?0xa6e9ff:0x4ba3ff);
   face(shoulder.add(s.scale(.06*scale)),edge,tip,tip,WHITE);
   Vec3 f0=tail.add(d.scale(.28*scale)),f1=tail.add(d.scale(1.95*scale)),wing=tail.add(d.scale(.93*scale)).add(u.scale(.48*scale));
   face(f0,wing,f1,f1,j%2==0?0x68b6ff:0x5594db);face(f0.add(s.scale(.055*scale)),wing.add(s.scale(.055*scale)),f1.add(s.scale(.055*scale)),f1.add(s.scale(.055*scale)),0xc6edff);
   // Thin continuous shaft rails remain visible between the rotating blades.
   Vec3 rail=tail.add(u.scale(.104*scale)),end=neck.add(u.scale(.15*scale));Vec3 w=s.scale(.024*scale);
   face(rail.subtract(w),rail.add(w),end.add(w),end.subtract(w),WHITE);
  }
  // Distinct crescent sweep shells outside the readable shaft.
  for(int j=0;j<2;j++){
   double phi=j*Math.PI+age*.18;Vec3 c=head.subtract(d.scale((2.0+j*.8)*scale));
   Plane r=basis(unit(d.add(p.point(phi,.38,0))));
   arc(c,r,(.52+j*.16)*scale,.07*scale,phi,1.50,ICE,.62,18);
  }
  // Three smooth helixes. Narrow tapered strips, not full-screen sheets.
  int n=quality>=2?28:16;
  for(int j=0;j<3;j++){
   double angle=age*.19+j*TAU/3;Vec3 old=null;
   for(int i=0;i<=n;i++){double f=i/(double)n;
    Vec3 at=head.subtract(d.scale((1-f)*9.6*scale)).add(p.point(angle+f*TAU*1.35,(.18+.42*envelope(f))*scale,0));
    if(old!=null)slender(old,at,(.035+.059*envelope(f))*scale,PALETTE[j],.87);
    old=at;
   }
  }
 }
 /** Full Moon Judgment's solid silver-blue arrow, subordinate to B. */
 void lunarArrow(Vec3 head,Vec3 axis,double age,double scale,int quality,boolean charged){
  Vec3 d=unit(axis);Plane p=basis(d);Vec3 tail=head.subtract(d.scale(5.8*scale)),neck=head.subtract(d.scale(1.40*scale));
  shaft(tail,neck,p,.17*scale,.27*scale,DEEP,BLUE,6);
  shaft(neck,head,p,.61*scale,.02*scale,MID,ICE,8);
  for(int j=0;j<4;j++){
   Vec3 u=p.point(j*TAU/4,1,0),side=p.point(j*TAU/4+Math.PI/2,.035*scale,0),tip=head.add(d.scale(.12*scale));
   Vec3 edge=neck.add(u.scale(.82*scale)),back=neck.subtract(d.scale(.46*scale)).add(u.scale(.30*scale));
   face(back,edge,tip,tip,j%2==0?ICE:BLUE);
   face(back.add(side),edge.add(side),tip,tip,WHITE);
   Vec3 f0=tail.add(d.scale(.25*scale)),wing=tail.add(d.scale(1.2*scale)).add(u.scale(.63*scale)),f1=tail.add(d.scale(1.85*scale));
   face(f0,wing,f1,f1,charged?ICE:MID);
  }
  if(charged)for(int j=0;j<2;j++)arc(head.subtract(d.scale((1.25+j*.8)*scale)),basis(unit(d.add(p.point(j*Math.PI+age*.15,.4,0)))),(1.2+j*.32)*scale,.09*scale,age*.14+j*2.3,2.6,BLUE,.85,16);
 }
 /** X mark breaks into four shaped silver crescent shards at real collisions. */
 void huntImpact(Vec3 at,Vec3 axis,double t,boolean full){
  double f=ease(t/16),a=1-f;if(a<.04)return;Plane p=basis(axis);
  for(int k=0;k<4;k++){double phase=k*TAU/4+t*.14;Vec3 c=at.add(p.point(phase,(.30+.95*f)*(full?1.25:1),0));
   Vec3 u=unit(p.point(phase,1,0)),v=unit(axis.cross(u));Vec3 last=null;
   for(int j=0;j<=9;j++){double q=j/9.,x=-1.15+q*2.3,r=(.65+.22*f)*(full?1.2:1);
    Vec3 pos=c.add(u.scale(Math.cos(x)*r)).add(v.scale(Math.sin(x)*r));
    if(last!=null){Vec3 w=unit(pos.subtract(c)).scale(.10*envelope(q)+.012);
      q(last.subtract(w),pos.subtract(w),pos.add(w),last.add(w),argb(BLUE,a*.24),argb(ICE,a*.52),argb(WHITE,a),argb(ICE,a*.72));}
    last=pos;
   }
  }
 }
 void lunarJudgment(Vec3 at,double age,double duration,double radius,int quality){
  double f=ease(age/Math.max(1,duration)),a=1-ease((f-.45)/.55);if(a<.02)return;
  double rise=ease(age/8),r=radius*rise;int n=quality>=2?8:5;
  for(int j=0;j<n;j++){
   double angle=j*TAU/n+age*.04;Vec3 root=at.add(dir(angle,0).scale(r*.50)),prev=root;
   for(int k=1;k<=7;k++){double t=k/7.;Vec3 p=root.add(dir(angle,0).scale(r*.22*t*t)).add(0,r*(1.15-.5*f)*envelope(t*.72),0);
    slender(prev,p,.14+.27*envelope(t),BLUE,a*.78);slender(prev,p,.05,WHITE,a*.9);prev=p;
   }
  }
  for(int j=0;j<2;j++){double q=ease((age-j*5)/15);if(q>.03)wave(at.add(0,j*.18,0),radius*q,.15+.7*(1-q),age,ICE,a*(1-.22*j),quality>=2?1:0);}
 }
 /** Two crossed feathered strips, four triangles (quads with independent opacity)
  * and explicit edge falloff. Camera-near geometry is suppressed, preserving aim. */
 void slender(Vec3 a,Vec3 b,double w,int c,double alpha){
  if(alpha<.025||a.distanceToSqr(b)<1e-8)return;
  Vec3 d=unit(b.subtract(a)),m=a.lerp(b,.5);
  double near=m.length();double fade=ease((near-1.2)/2.1)*alpha;if(fade<.02)return;
  Vec3 s=d.cross(m);if(s.lengthSqr()<1e-8)s=d.cross(Y);if(s.lengthSqr()<1e-8)s=X;s=unit(s).scale(w);
  int edge=argb(c,.02*fade),core=argb(c,.78*fade),hot=argb(mix(c,WHITE,.55),fade);
  q(a.subtract(s),b.subtract(s),b,a,edge,edge,hot,hot);
  q(a,b,b.add(s),a.add(s),hot,hot,edge,edge);
 }
 /** Oriented annular segment with a luminous crease and transparent edge. */
 void arc(Vec3 c,Plane p,double radius,double width,double phase,double span,int color,double alpha,int n){
  if(radius<.04||alpha<.02||budget<8)return;
  int hot=argb(mix(color,WHITE,.5),alpha),edge=argb(color,alpha*.035),deep=argb(color,alpha*.56);
  Vec3 a=null,b=null,m=null;
  for(int j=0;j<=n;j++){double f=j/(double)n,ang=phase+span*f,shape=.25+.75*envelope(f);
   Vec3 v=c.add(p.point(ang,radius,0)),lo=c.add(p.point(ang,radius-width*shape,width*.11)),hi=c.add(p.point(ang,radius+width*shape,-width*.1));
   if(a!=null&&v.length()>1.6&&m.length()>1.6){q(a,lo,v,m,edge,edge,hot,hot);q(m,v,hi,b,hot,hot,edge,edge);}
   a=lo;b=hi;m=v;
  }
 }
 /** Radial bowl front, visibly three dimensional yet hollow. The thin bright ridge
  * and feathered skirt are emitted once, instead of several opaque stacked sheets. */
 void wave(Vec3 c,double radius,double height,double age,int color,double alpha,int level){
  if(radius<.1||alpha<.02)return;double[] ang=ANGLES[Math.clamp(level,0,2)];int n=ang.length/2-1;
  for(int j=0;j<n;j++){
   double x=ang[j*2],z=ang[j*2+1],x2=ang[(j+1)*2],z2=ang[(j+1)*2+1];
   double h=height*(.73+.27*Math.sin(j*TAU/n*7+age*.14));
   double h2=height*(.73+.27*Math.sin((j+1)*TAU/n*7+age*.14));
   double w=Math.max(.16,Math.min(1.6,radius*.023));
   Vec3 a=c.add(x*(radius-w),.10,z*(radius-w)),b=c.add(x2*(radius-w),.10,z2*(radius-w));
   Vec3 m=c.add(x*radius,h+.12,z*radius),m2=c.add(x2*radius,h2+.12,z2*radius);
   Vec3 o=c.add(x*(radius+w),.08,z*(radius+w)),o2=c.add(x2*(radius+w),.08,z2*(radius+w));
   if(m.length()<1.8||m2.length()<1.8)continue;
   int edge=argb(color,0.015*alpha),rim=argb(mix(color,WHITE,.63),alpha);
   q(a,b,m2,m,edge,edge,rim,rim);q(m,m2,o2,o,rim,rim,edge,edge);
  }
 }
 /** Moving colored absorption stream with a narrow brilliant current.
  * Only bounded segments; compression visibly contracts its radius. */
 void stream(Vec3 from,Vec3 to,int kind,double age,double charge,double compress,int quality){
  Vec3 axis=unit(to.subtract(from)),side=basis(axis).u(),up=basis(axis).v();
  double distance=from.distanceTo(to);int n=quality>=2?25:16;
  for(int k=0;k<2;k++){Vec3 old=null;
   for(int i=0;i<=n;i++){double f=i/(double)n,turn=age*.055+k*Math.PI+f*4.4;
    Vec3 pos=from.lerp(to,f).add(side.scale(Math.sin(turn)*distance*.065*envelope(f))).add(up.scale(Math.cos(turn)*distance*.045*envelope(f)));
    if(old!=null){double pulse=.72+.28*Math.sin((f-age*.04)*TAU*2.3);
      double width=(.25+.37*charge)*(.25+.75*envelope(f))*(1-.65*compress);
      slender(old,pos,width,PALETTE[kind],(.48+.45*charge)*pulse*(1-.5*compress));
      slender(old,pos,width*.25,WHITE,.78*pulse*(1-.45*compress));
    }old=pos;
   }
  }
 }
 /** Front-facing translucent sphere mesh. Cull away hidden back surfaces
  * and keep a small blue shell separate from the dense white core. */
 void globe(Vec3 c,double radius,int color,double alpha,int slices,int stacks){
  if(radius<.10||alpha<.02||c.length()<radius+1.7)return;Vec3 eye=unit(c.scale(-1));
  for(int y=0;y<stacks;y++){double lo=-1+2*y/(double)stacks,hi=-1+2*(y+1)/(double)stacks;
    for(int x=0;x<slices;x++){
     Vec3 n0=dir(x*TAU/slices,lo),n1=dir((x+1)*TAU/slices,lo),n2=dir((x+1)*TAU/slices,hi),n3=dir(x*TAU/slices,hi);
     double front=n0.add(n1).add(n2).add(n3).dot(eye);if(front<=0)continue;
     int a=argb(mix(color,WHITE,.16+.44*Math.max(0,n0.dot(eye))),alpha*(.45+.55*Math.max(0,n0.dot(eye))));
     int b=argb(mix(color,WHITE,.16+.44*Math.max(0,n1.dot(eye))),alpha*(.45+.55*Math.max(0,n1.dot(eye))));
     int d=argb(mix(color,WHITE,.16+.44*Math.max(0,n2.dot(eye))),alpha*(.45+.55*Math.max(0,n2.dot(eye))));
     int e=argb(mix(color,WHITE,.16+.44*Math.max(0,n3.dot(eye))),alpha*(.45+.55*Math.max(0,n3.dot(eye))));
     q(c.add(n0.scale(radius)),c.add(n1.scale(radius)),c.add(n2.scale(radius)),c.add(n3.scale(radius)),a,b,d,e);
    }
  }
 }
 /** Sparse transient shell: rings on three planes give visible volume without
  * painting the entire screen with a translucent sphere. */
 /** Thin luminous petal creases, fading as the petal surface tears away. */
 private void lotusEdges(Vec3 at,double age,double radius,int quality){
  double fade=Artemis114Plasma.lotusFade(age);if(fade<.02)return;
  int n=quality>=2?9:6;
  for(int tier=0;tier<2;tier++)for(int j=0;j<Artemis114Plasma.petals(tier);j++){
   int color=tier==0?ICE:(j==1||j==4?GOLD:0xc4acff);
   for(int k=0;k<n;k++){
    double f=k/(double)n,g=(k+1)/(double)n;
    Vec3 a=Artemis114Plasma.petalPoint(at,tier,j,age,radius,f,0),b=Artemis114Plasma.petalPoint(at,tier,j,age,radius,g,0);
    slender(a,b,.025+.045*Math.sin(f*Math.PI),color,fade*.83);
    if(tier==0||quality>=2)for(int side=-1;side<=1;side+=2){
     a=Artemis114Plasma.petalPoint(at,tier,j,age,radius,f,side);
     b=Artemis114Plasma.petalPoint(at,tier,j,age,radius,g,side);
     slender(a,b,.060+.075*Math.sin(f*Math.PI),color,fade*1.0);
    }
   }
  }
 }
 /** Animated luminous flames hug the petal ridges before spilling upward.
  * Unlike the leaf surfaces, these are translucent tapering moving tongues. */
 private void lotusFlames(Vec3 at,double age,double radius,int quality){
  double alpha=Artemis114Plasma.lotusFade(age);if(alpha<.025)return;
  double release=ease((age-12)/10);int n=quality>=2?9:6;
  for(int tier=0;tier<2;tier++)for(int j=0;j<Artemis114Plasma.petals(tier);j++){
   Vec3 base=Artemis114Plasma.petalPoint(at,tier,j,age,radius,.57,0);
   Vec3 tip=Artemis114Plasma.petalPoint(at,tier,j,age,radius,.94,0);
   Vec3 radial=unit(new Vec3(tip.x-at.x,0,tip.z-at.z)),side=unit(radial.cross(Y));
   double ht=radius*(tier==0?.038:.058)*(.82+.18*Math.sin(age*.52+j*1.74))*(1+.5*release);
   int c=tier==0?ICE:(j==1||j==4?GOLD:0xc4acff);
   Vec3 old=base;int strands=1;
   for(int strand=0;strand<strands;strand++){
    old=base.add(side.scale((strand-.5)*.32));
    for(int k=1;k<=n;k++){double f=k/(double)n,mid=(k-.5)/(double)n;
     Vec3 next=base.lerp(tip,.55*f).add(0,ht*Math.pow(f,.86),0)
         .add(radial.scale(radius*.022*f*f*release))
         .add(side.scale(.45*Math.sin(f*5.7-age*.28+j+strand)*Math.sin(f*Math.PI)+(strand-.5)*.32));
     double w=(.055+.50*Math.pow(Math.sin(Math.PI*mid),.8))*(1-.38*f);
     slender(old,next,w,c,alpha*(.67-.36*f));old=next;
    }
   }
  }
 }
 /** Visible inward-moving plasma cursors align with the server's
  * attraction window. They curve down toward the lotus, then disappear. */
 private void inward(Vec3 at,double age,double radius,int quality){
  int n=quality>=2?18:10,steps=quality>=2?8:5;
  double alpha=ease(age/3)*(1-ease((age-15)/5));
  for(int j=0;j<n;j++){
   double angle=j*GOLDEN,phase=(age*.085+hash(j,89))%1;
   Vec3 old=null;
   for(int k=0;k<=steps;k++){
    double f=k/(double)steps,u=Math.clamp(phase-(1-f)*.16,0,1),r=radius*(.04+.69*(1-u)*(1-u)),a=angle+u*1.6;
    Vec3 point=at.add(Math.cos(a)*r,.18+radius*.08*envelope(u),Math.sin(a)*r);
    if(old!=null)slender(old,point,.055+.22*envelope(f),j%7==0?0xc4acff:ICE,alpha*.90);old=point;
   }
  }
 }
 void impact(Vec3 at,double t,double radius,int quality){
  int level=quality>=3?2:quality>=1?1:0,steps=quality>=2?32:20;
  if(t<20){
   double p=ease(t/20),r=(1-p)*3+.35;
   
   lotusEdges(at,t*.6,radius,quality);lotusFlames(at,t*.6,radius,quality);inward(at,t,radius,quality);
   // brief concentrated cross of bright inner plasma, not a giant opaque blob
   globe(at.add(0,.42,0),.37+.23*(1-p),WHITE,.92,20,10);
   for(Vec3 d:java.util.List.of(X,Y,Z))slender(at.add(0,.42,0).subtract(d.scale(r*.44)),at.add(0,.42,0).add(d.scale(r*.44)),r*.16,WHITE,.94);
   return;
  }
  double q=t-20;
  if(t<36){lotusEdges(at,12+q,radius,quality);lotusFlames(at,12+q,radius,quality);}
  if(q<25){
   double r=radius*(.05+.36*ease(q/22)),alpha=1-ease((q-5)/20);
   double ball=radius*(.015+.144*ease(q/10));
   if(q<12)globe(at.add(0,.45,0),Math.max(.25,ball*.14),WHITE,.95*(1-ease((q-4)/8)),24,12);
   
   
   for(int j=0;j<2;j++)arc(at,tilt(j*1.25,.46+j*.29),r,.14+.27*(1-ease(q/25)),j*.8+q*.03,TAU*.48,BLUE,alpha*.24,steps);
   if(q<11)for(Vec3 d:java.util.List.of(X,Y,Z))slender(at.subtract(d.scale(r*.42)),at.add(d.scale(r*.42)),r*.16,WHITE,.96*(1-ease(q/11)));
  }
  // Bright moving fragment streaks are separated from the central blast.
  int fragments=quality>=2?18:11;
  for(int j=0;j<fragments;j++){
   double delay=hash(j,74)*7,life=20+hash(j,34)*30,local=q-delay;
   if(local<0||local>life+26)continue;
   double fade=ease(local/4)*(1-ease((local-life*.70)/(life*.30+26)));
   Vec3 head=Artemis114Plasma.fragment(at,j,q,radius),mid=Artemis114Plasma.fragment(at,j,Math.max(delay,q-3),radius),tail=Artemis114Plasma.fragment(at,j,Math.max(delay,q-5),radius);
   int color=j%12==3?GOLD:j%12==8?0xb9adff:ICE;
   slender(tail,mid,.22+hash(j,94)*.30,color,fade*.55);
   slender(mid,head,.13+hash(j,18)*.14,WHITE,fade*.80);
  }
  // Three separate terrain-height shockfronts with colored tips, retain the full actual radius.
  for(int j=0;j<3;j++){double local=q-j*16;if(local<0||local>64)continue;
   double front=ease(local/27),alpha=1-ease((local-25)/39),r=radius*front;
   wave(at.add(0,.10+j*.08,0),r,.28+1.3*(1-front),t,j==0?ICE:j==1?0xf3d69b:0xb9adff,alpha*.66,level);
   arc(at,tilt(j*.4,.70),r,.13+.22*(1-front),q*.023+j,TAU*.57,j==0?ICE:j==1?0xf3d69b:0xb9adff,alpha*.18,steps);
  }
  if(q>=35&&q<148){
   double fade=ease((q-35)/16)*(1-ease((q-88)/60));
   // Residual crescent cracks and drifting low light; specifically no flower.
   int count=quality>=2?9:5;
   for(int j=0;j<count;j++){
    double angle=j*GOLDEN+q*.007,rr=radius*(.19+.64*hash(j,124));
    Vec3 center=at.add(Math.cos(angle)*rr,.14+.50*hash(j,125),Math.sin(angle)*rr);
    arc(center,basis(Y),2.1+4.4*hash(j,33),.22,angle+q*.015,1.15+hash(j,24),j%7==2?GOLD:ICE,fade*.60,steps/2);
   }
  }
 }
}
