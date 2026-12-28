package com.everterra.next.client;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;
import static com.everterra.next.client.ApeironGeometry.*;

/** Textured three-dimensional cataclysm - one material, bounded vertices.
 * Fine plasma structure is sampled on the GPU, not recomputed per vertex. */
final class Artemis114Plasma {
 static final Identifier LOTUS_MATERIAL=Identifier.fromNamespaceAndPath("everterra_next","textures/effect/artemis114_lotus.png");
 static final Identifier MATERIAL=Identifier.fromNamespaceAndPath("everterra_next","textures/effect/artemis114_plasma.png");
 private final PoseStack.Pose pose;private final VertexConsumer v;private int budget,kind;
 Artemis114Plasma(PoseStack.Pose p,VertexConsumer out,int quality){pose=p;v=out;budget=quality>=2?7800:quality==1?4600:3000;}
 private static int color(double alpha,double light){int c=(int)Math.clamp(212+43*light,0,255);int a=(int)Math.round(255*sat(alpha));return a<<24|c<<16|c<<8|255;}
 private void pt(Vec3 p,Vec3 normal,float u,float t,int c){
  v.addVertex(pose,(float)p.x,(float)p.y,(float)p.z).setColor(c).setUv(u,(kind+.001f+.998f*t)/3f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose,(float)normal.x,(float)normal.y,(float)normal.z);
 }
 private void quad(Vec3 a,Vec3 b,Vec3 c,Vec3 d,double u0,double u1,double v0,double v1,double a0,double a1){
  if(budget<4)return;budget-=4;Vec3 n=unit(b.subtract(a).cross(d.subtract(a)));
  float shade=(float)(.40+.60*Math.abs(n.dot(unit(new Vec3(.35,.82,.39)))));
  int ca=color(a0*(.09+.91*ease((a.length()-1.6)/4)),shade),cb=color(a0*(.09+.91*ease((b.length()-1.6)/4)),shade);
  int cc=color(a1*(.09+.91*ease((c.length()-1.6)/4)),shade),cd=color(a1*(.09+.91*ease((d.length()-1.6)/4)),shade);
  pt(a,n,(float)u0,(float)v0,ca);pt(b,n,(float)u1,(float)v0,cb);pt(c,n,(float)u1,(float)v1,cc);pt(d,n,(float)u0,(float)v1,cd);
 }
 /** Real continuous 3D tube with taper, rounded profile and explicit UVs. */
 private void tube(Vec3[] path,double[] radius,double[] alpha,int sides){
  if(path.length<2)return;Vec3[][] rings=new Vec3[path.length][sides];
  for(int j=0;j<path.length;j++){
   Vec3 tangent=unit(path[Math.min(path.length-1,j+1)].subtract(path[Math.max(0,j-1)]));Plane p=basis(tangent);
   for(int k=0;k<sides;k++)rings[j][k]=path[j].add(p.point(k*TAU/sides,radius[j],0));
  }
  for(int j=0;j<path.length-1;j++){
   if(path[j].length()<2.4||path[j+1].length()<2.4)continue;
   for(int k=0;k<sides;k++){int kk=(k+1)%sides;quad(rings[j][k],rings[j][kk],rings[j+1][kk],rings[j+1][k],k/(double)sides,(k+1)/(double)sides,j/(double)(path.length-1),(j+1)/(double)(path.length-1),alpha[j],alpha[j+1]);}
  }
 }
 void arrow(Vec3 head,Vec3 direction,double age,double scale,int quality){
  Vec3 d=unit(direction);double s=scale;Plane p=basis(d);
  // Fine textured aura wraps the silver arrow, never replacing its silhouette.
  Vec3[] spine={head.subtract(d.scale(7.3*s)),head.subtract(d.scale(5.9*s)),head.subtract(d.scale(2.0*s)),head.subtract(d.scale(1.6*s)),head};
  double[] widths={.095*s,.105*s,.12*s,.10*s,.008*s},a={.25,.36,.48,.38,.60};
  tube(spine,widths,a,quality>=2?10:6);
  int strands=quality>=2?3:2,n=quality>=2?12:8;
  for(int j=0;j<strands;j++){
   kind=j;Vec3[] path=new Vec3[n+1];double[] rad=new double[n+1],alpha=new double[n+1];
   for(int k=0;k<=n;k++){double f=k/(double)n,angle=j*TAU/strands+f*TAU*1.35+age*.21;
    path[k]=head.subtract(d.scale((1-f)*9.4*s)).add(p.point(angle,(.13+.38*envelope(f))*s,0));
    rad[k]=(.012+.052*envelope(f))*s;alpha[k]=.30+.41*f;
   }
   tube(path,rad,alpha,4);
  }kind=0;
 }
 void stream(Vec3 from,Vec3 to,int source,double age,double charge,double compression,int quality){
  kind=source;int n=quality>=2?23:14;Vec3 axis=unit(to.subtract(from));Plane p=basis(axis);double dist=from.distanceTo(to);
  for(int j=0;j<2;j++){Vec3[] pts=new Vec3[n+1];double[] widths=new double[n+1],alphas=new double[n+1];
   for(int i=0;i<=n;i++){double f=i/(double)n,a=age*.045+j*Math.PI+f*4.3;
    pts[i]=from.lerp(to,f).add(p.point(a,dist*.066*envelope(f),0));
    double pulse=.70+.30*Math.sin((f-age*.045)*TAU*2.4);
    widths[i]=(.12+.34*charge)*(.18+.82*envelope(f))*(1-.62*compression);
    alphas[i]=(.35+.38*charge)*pulse*(1-.45*compression);
   }tube(pts,widths,alphas,quality>=2?6:4);
  }kind=0;
 }
 private void globe(Vec3 c,double radius,double age,double intensity,int quality,boolean inner){
  if(radius<.3||intensity<.03||c.length()<radius+1.6)return;
  int n=quality>=2?40:24,m=n/2;Vec3 eye=unit(c.scale(-1));double spin=age*.036;
  for(int lat=0;lat<m;lat++){double y0=-1+2*lat/(double)m,y1=-1+2*(lat+1)/(double)m;
   for(int lon=0;lon<n;lon++){
    double a0=spin+lon*TAU/n,a1=spin+(lon+1)*TAU/n;
    Vec3 n0=dir(a0,y0),n1=dir(a1,y0),n2=dir(a1,y1),n3=dir(a0,y1);
    if(n0.add(n1).add(n2).add(n3).dot(eye)<0)continue;
    // A fractured shell has moving fissures, exposing the hot interior.
    double fracture=Math.sin(lon*.72+lat*1.1+age*.17)+.42*Math.sin(lon*1.81-lat*.61);
    if(!inner&&fracture>1.0-.65*ease(age/18))continue;
    double r0=radius*(1+.075*Math.sin(a0*5+age*.24+y0*8)),r1=radius*(1+.075*Math.sin(a1*5+age*.24+y0*8));
    double r2=radius*(1+.075*Math.sin(a1*5+age*.24+y1*8)),r3=radius*(1+.075*Math.sin(a0*5+age*.24+y1*8));
    quad(c.add(n0.scale(r0)),c.add(n1.scale(r1)),c.add(n2.scale(r2)),c.add(n3.scale(r3)),lon/(double)n,(lon+1)/(double)n,lat/(double)m,(lat+1)/(double)m,intensity,intensity);
   }
  }
 }
 /** Explosion debris is moving, short-lived and irregular: no flower
  * arms, permanent symmetry, or giant opaque orb. */
 static Vec3 fragment(Vec3 at,int j,double t,double radius){
  double delay=hash(j,74)*7,life=20+hash(j,34)*30,f=ease((t-delay)/life);
  double angle=j*GOLDEN+.72*(hash(j,14)-.5),elevation=.04+.64*hash(j,67);
  Vec3 d=dir(angle,elevation),side=unit(d.cross(Y));double dist=radius*(.08+.72*hash(j,53))*f;
  return at.add(d.scale(dist)).add(side.scale(radius*.064*Math.sin(Math.PI*f)*(hash(j,41)-.5))).add(0,radius*.07*envelope(f),0);
 }
 /** Shared curved petal volume for the brief lunar-flame lotus. The nexus
  * blooms only at impact; the fragments lose their flower shape as they fly. */
 static int petals(int tier){return tier==0?7:5;}
 static Vec3 petalPoint(Vec3 at,int tier,int petal,double age,double radius,double f,double side){
  double opening=ease(age/8),burst=ease((age-15)/13);
  double rotation=petal*TAU/petals(tier)+tier*.43+age*.014;
  double len=radius*(tier==0?.164:.108)*(.48+.52*opening)*(1+.32*burst);
  double shift=radius*(.002+.004*tier)+radius*(.01+.045*hash(petal+17*tier,92))*burst;
  double curl=rotation+.20*Math.sin(f*Math.PI)+burst*(hash(petal+17*tier,21)-.5)*.23;
  Vec3 r=dir(curl,0),t=dir(curl+Math.PI/2,0);
  // Broad convex lens profile, tapered at both ends. The pointed tip turns
  // upward. The two sides curl up to make an unmistakable cupped lotus petal.
  double w=len*((tier==0?.37:.42)*Math.pow(Math.max(0,Math.sin(f*Math.PI)),.72)+.065*(1-f));
  double h=(tier==0?.47:.94)+(.39*(1-opening));
  double y=.065+tier*.16+len*(.048*f+h*Math.pow(f,2.85)+.24*side*side*Math.sin(f*Math.PI))
      +burst*radius*(.008+.018*hash(petal+17*tier,48));
  return at.add(r.scale(shift+len*f)).add(t.scale(w*side)).add(0,y,0);
 }
 static double lotusFade(double age){return ease(age/3)*(1-ease((age-15)/13));}
 void lotus(Vec3 at,double age,double radius,int quality){
  double fade=lotusFade(age);if(fade<.02)return;
  int n=quality>=2?14:quality>=1?11:8,across=quality>=2?7:quality>=1?5:4;
  // Render outer crown then inner petals, with actual curved cross sections.
  for(int tier=0;tier<2;tier++)for(int j=0;j<petals(tier);j++){
   kind=tier==0?0:(j==1||j==4?1:2);
   for(int i=0;i<n;i++){
    double f=i/(double)n,g=(i+1)/(double)n;
    for(int k=0;k<across;k++){
     double u=k/(double)across,U=(k+1)/(double)across,side=u*2-1,side2=U*2-1;
     Vec3 a=petalPoint(at,tier,j,age,radius,f,side),b=petalPoint(at,tier,j,age,radius,f,side2);
     Vec3 c=petalPoint(at,tier,j,age,radius,g,side2),d=petalPoint(at,tier,j,age,radius,g,side);
     double alpha=fade*(.57+.24*Math.sin(Math.PI*f)),beta=fade*(.57+.24*Math.sin(Math.PI*g));
     quad(a,b,c,d,u,U,f,g,alpha,beta);
     // Below the polished upper face, a separate thinner shaded shell.
     if(k==0||k==across-1){
      Vec3 down=new Vec3(0,-.07-.18*Math.sin(Math.PI*f),0),down2=new Vec3(0,-.07-.18*Math.sin(Math.PI*g),0);
      quad(d.add(down2),c.add(down2),b.add(down),a.add(down),u,U,g,f,beta*.88,alpha*.88);
     }
    }
   }
   kind=0;
  }
 }
 /** A thick, rolling annular volume carries the detonation outward. Unlike
  * a magic-circle decal, it has a moving crest, inner and outer faces,
  * feathered alpha and flowing texture on a curved three-dimensional mesh. */
 private void detonationFront(Vec3 at,double t,double radius,int quality,int wave){
  if(t<0||t>42)return;
  double f=ease(t/26),alpha=ease(t/2.7)*(1-ease((t-22)/20));
  if(alpha<.025)return;
  int n=quality>=2?64:36,m=quality>=2?8:5;kind=0;
  double r=Math.max(.5,radius*(.025+.975*f)),w=radius*(.015+.029*Math.sin(Math.PI*f));
  double h=radius*(.023+.056*Math.sin(Math.PI*f))* (1-.24*wave);
  double spin=t*.021+wave*1.5;
  for(int i=0;i<n;i++){
   double a=spin+i*TAU/n,b=spin+(i+1)*TAU/n;
   for(int k=0;k<m;k++){
    double x=k/(double)m,y=(k+1)/(double)m;
    Vec3 A=frontPoint(at,r,w,h,a,t,x),B=frontPoint(at,r,w,h,b,t,x),
     C=frontPoint(at,r,w,h,b,t,y),D=frontPoint(at,r,w,h,a,t,y);
    double strength=wave==0?1:.68;
    double ap=alpha*strength*(.02+.50*Math.pow(Math.sin(Math.PI*x),2.15)),
           bp=alpha*strength*(.02+.50*Math.pow(Math.sin(Math.PI*y),2.15));
    // Same volume continuously unwraps the texture rather than tiling circles.
    kind=wave==1&&k==m/2?1:0;
    quad(A,B,C,D,i/(double)n,(i+1)/(double)n,x,y,ap,bp);
   }
  }kind=0;
 }
 private static Vec3 frontPoint(Vec3 at,double r,double w,double h,double a,double t,double f){
  double turbulence=.88+.15*Math.sin(a*7-t*.31)+.10*Math.sin(a*13+t*.19);
  double rr=r+(1-2*f)*w+.22*w*Math.sin(a*9+t*.25+f*3);
  double y=.08+h*Math.pow(Math.max(0,Math.sin(Math.PI*f)),.83)*turbulence;
  return at.add(Math.cos(a)*rr,y,Math.sin(a)*rr);
 }
 void blast(Vec3 at,double age,double radius,int quality){
  if(age<20)return;
  double t=age-20;
  // The lotus is not hidden inside a huge orb. Its hot heart flashes,
  // then dissolves into rapidly expanding flame shards and the pressure front.
  detonationFront(at,t,radius,quality,0);
  detonationFront(at,t-13,radius,quality,1);
  if(quality>=2)detonationFront(at,t-25,radius,quality,2);
  int count=quality>=2?18:11;
  for(int j=0;j<count;j++){
   double delay=hash(j,74)*7,life=20+hash(j,34)*30,local=t-delay;
   if(local<0||local>life+26)continue;
   double fade=ease(local/4)*(1-ease((local-life*.70)/(life*.30+26))),f=ease(local/life);
   if(fade<.025)continue;
   Vec3 head=fragment(at,j,t,radius),past=fragment(at,j,Math.max(delay,t-5-3*hash(j,87)),radius),axis=unit(head.subtract(past));
   if(head.distanceToSqr(past)<.02)continue;
   kind=j%12==3?1:0;
   // Individual short plasma tails separate from their launch origin.
   int n=quality>=2?7:4;Vec3[] pts=new Vec3[n+1];double[] widths=new double[n+1],alpha=new double[n+1];
   for(int k=0;k<=n;k++){double q=k/(double)n;
    pts[k]=fragment(at,j,Math.max(delay,t-(1-q)*(5+3*hash(j,87))),radius);
    widths[k]=(.045+.47*(.35+hash(j,23))*Math.pow(Math.sin(Math.PI*q),.72))*fade;
    alpha[k]=fade*(.03+.77*q);
   }
   tube(pts,widths,alpha,quality>=2?5:4);
   double size=(.24+.64*hash(j,6))*fade;
   tube(new Vec3[]{head.subtract(axis.scale(size*1.7)),head,head.add(axis.scale(size*.8))},new double[]{.045,size*.63,.035},new double[]{fade*.62,fade*.87,fade*.65},5);
   kind=0;
  }
  // Low lunar embers rise and slowly disappear; no static pinwheel pattern.
  if(t>=40&&t<148){double f=ease((t-40)/25),fade=f*(1-ease((t-89)/59));int n=quality>=2?19:9;
   for(int j=0;j<n;j++){
    double a=j*GOLDEN+t*.018,rr=radius*(.07+.58*hash(j,79));Vec3 d=dir(a,0);
    Vec3 head=at.add(d.scale(rr)).add(0,.65+radius*.055*hash(j,64)*f,0),tip=head.add(0,.9+2.7*hash(j,3),0).add(d.scale(.7));
    kind=j%9==2?1:j%9==6?2:0;
    tube(new Vec3[]{head,head.lerp(tip,.45),tip},new double[]{.018,.19+.20*hash(j,81),.012},new double[]{fade*.14,fade*.54,fade*.1},5);kind=0;
   }
  }
 }

}
