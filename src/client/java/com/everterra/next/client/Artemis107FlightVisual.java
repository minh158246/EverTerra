package com.everterra.next.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;
import java.util.*;
import static com.everterra.next.client.ApeironGeometry.*;

/** A soft lunar tracer: welded, camera-oriented translucent filaments that
 * follow only observed projectile positions. No rigid spinning fins/rings,
 * no new projectile, and no camera screen overlay. Coordinates are local to
 * the current renderer (world camera or entity). */
public final class Artemis107FlightVisual {
    static final Identifier MATERIAL=Identifier.fromNamespaceAndPath("everterra_next","textures/effect/moonhunter107_flight.png");
    private static final int WHITE=0xf8feff, SILVER=0xc9f4ff, CYAN=0x4ed7ed,LILAC=0xa78cf7,BLUE=0x648af1;
    private static long heldGlowFrames;
    public static long heldGlowFrames(){return heldGlowFrames;}
    private Artemis107FlightVisual(){}
    private static Vec3 safe(Vec3 v,Vec3 fallback){return v.lengthSqr()>1e-9?v.normalize():fallback;}
    /** Retain the latest real trail and cap its spatial length. */
    static List<Vec3> shorten(List<Vec3> source,double distance){
        if(source.isEmpty())return List.of();ArrayList<Vec3> reverse=new ArrayList<>();
        Vec3 last=source.getLast();reverse.add(last);double left=distance;
        for(int i=source.size()-2;i>=0&&left>.001;i--){Vec3 p=source.get(i);double len=p.distanceTo(last);if(len<.006)continue;if(len>12)break;if(len>left){reverse.add(last.lerp(p,left/len));break;}reverse.add(p);left-=len;last=p;}
        Collections.reverse(reverse);return reverse;
    }
    /** One corner-cut subdivision for flowing curved wake; endpoints are kept. */
    private static List<Vec3> soften(List<Vec3> p,int quality){
        if(quality==0||p.size()<3)return p;ArrayList<Vec3> q=new ArrayList<>();q.add(p.getFirst());
        for(int i=1;i<p.size();i++){q.add(p.get(i-1).lerp(p.get(i),.25));q.add(p.get(i-1).lerp(p.get(i),.75));}q.add(p.getLast());return q;
    }
    private static double near(Vec3 a,Vec3 b,Vec3 eye){Vec3 d=b.subtract(a);double t=d.lengthSqr()<1e-9?0:sat(eye.subtract(a).dot(d)/d.lengthSqr());return a.add(d.scale(t)).distanceTo(eye);}
    private static float visibility(Vec3 p,Vec3 eye){return (float)ease((p.distanceTo(eye)-1.55)/2.15);}
    private static void vertex(PoseStack.Pose pose,VertexConsumer v,Vec3 p,int rgb,float alpha,float u,float t,Vec3 normal){
        v.addVertex(pose,(float)p.x,(float)p.y,(float)p.z).setColor((Math.round(255*Math.clamp(alpha,0,1))<<24)|rgb)
            .setUv(u,t).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose,(float)normal.x,(float)normal.y,(float)normal.z);
    }
    private static void quad(PoseStack.Pose pose,VertexConsumer v,Vec3 a,Vec3 b,Vec3 c,Vec3 d,int c0,int c1,float a0,float a1,float u0,float u1){
        Vec3 n=safe(b.subtract(a).cross(d.subtract(a)),Y);
        vertex(pose,v,a,c0,a0,u0,0,n);vertex(pose,v,b,c1,a1,u1,0,n);vertex(pose,v,c,c1,a1,u1,1,n);vertex(pose,v,d,c0,a0,u0,1,n);
        Vec3 back=n.scale(-1);vertex(pose,v,d,c0,a0,u0,1,back);vertex(pose,v,c,c1,a1,u1,1,back);vertex(pose,v,b,c1,a1,u1,0,back);vertex(pose,v,a,c0,a0,u0,0,back);
    }
    private static Vec3 tangent(List<Vec3> p,int i,Vec3 fallback){return safe(p.get(Math.min(p.size()-1,i+1)).subtract(p.get(Math.max(0,i-1))),fallback);}
    private static boolean ribbon(PoseStack.Pose pose,VertexConsumer v,List<Vec3> path,Vec3 eye,Vec3 axis,double radius,float alpha,int tail,int head,boolean crossed,boolean bulge){
        if(path.size()<2||alpha<.012f)return false;int n=path.size();double[] arc=new double[n];double sum=0;
        for(int i=1;i<n;i++){sum+=path.get(i).distanceTo(path.get(i-1));arc[i]=sum;}if(sum<.006)return false;
        Vec3[] a=new Vec3[n],b=new Vec3[n];float[] opacity=new float[n],u=new float[n];int[] color=new int[n];
        Vec3 old=null;
        for(int i=0;i<n;i++){
            Vec3 p=path.get(i),t=tangent(path,i,axis),look=safe(eye.subtract(p),Y),side=safe(t.cross(look),safe(t.cross(Y),X));
            if(crossed)side=safe(t.cross(side),Y);if(old!=null&&old.dot(side)<0)side=side.scale(-1);old=side;
            double q=arc[i]/sum,shape=bulge?Math.max(.025,Math.pow(Math.max(0,Math.sin(Math.PI*q)),.72)):(.045+.955*Math.pow(q,.82));
            a[i]=p.add(side.scale(radius*shape));b[i]=p.subtract(side.scale(radius*shape));
            u[i]=(float)q;color[i]=mix(tail,head,ease(q));
            opacity[i]=(float)(alpha*(bulge?.36+.64*Math.sin(Math.PI*q):Math.pow(q,.76))*visibility(p,eye));
        }
        boolean drawn=false;
        for(int i=1;i<n;i++){
            if(near(path.get(i-1),path.get(i),eye)<1.35||Math.max(opacity[i-1],opacity[i])<.012f)continue;
            quad(pose,v,a[i-1],a[i],b[i],b[i-1],color[i-1],color[i],opacity[i-1],opacity[i],u[i-1],u[i]);drawn=true;
        }return drawn;
    }
    static boolean flight(PoseStack.Pose pose,VertexConsumer v,List<Vec3> source,Vec3 eye,Vec3 direction,double age,float fade,boolean stronger,int quality,boolean comet){
        if(source.isEmpty()||fade<.01f)return false;
        Vec3 axis=safe(direction, Z),head=source.getLast();
        if(source.size()>1)axis=safe(head.subtract(source.get(source.size()-2)),axis);
        double strength=(stronger?1.22:1)*(comet?1.32:1),limit=(comet?7.5:5.5)*strength;
        List<Vec3> path=soften(shorten(source,limit),quality);
        int outer=comet?BLUE:0x4ebfdc,wisp=comet?LILAC:0x8cecd8;
        boolean drawn=false;
        if(path.size()>1){
            drawn|=ribbon(pose,v,path,eye,axis,.17*strength,fade*.56f,outer,SILVER,false,false);
            drawn|=ribbon(pose,v,path,eye,axis,.062*strength,fade*.94f,CYAN,WHITE,false,false);
            if(quality>=1)drawn|=ribbon(pose,v,path,eye,axis,.040*strength,fade*.85f,wisp,SILVER,true,false);
            // Two very light wisps peel behind the core. Their small phase
            // changes make a continuous flowing wake rather than a rigid coil.
            if(quality>=2&&path.size()>3){
                int strands=quality>=3?2:1;
                for(int k=0;k<strands;k++){
                    ArrayList<Vec3> wisps=new ArrayList<>();
                    for(int i=0;i<path.size();i++){
                        Vec3 p=path.get(i),t=tangent(path,i,axis);double f=i/(double)(path.size()-1);
                        Vec3 side=safe(t.cross(safe(eye.subtract(p),Y)),X),other=safe(t.cross(side),Y);
                        double phase=k*Math.PI*1.2+age*.25+f*3.7,spread=.105*strength*(1-f)*envelope(f);
                        wisps.add(p.add(side.scale(spread*Math.sin(phase))).add(other.scale(spread*.55*Math.cos(phase*.9))));
                    }
                    drawn|=ribbon(pose,v,wisps,eye,axis,.043*strength,fade*.34f,outer,wisp,false,false);
                }
            }
        }
        // Short arrowhead glow, actual projectile centre, not a large model
        // crossing the camera. Fade per segment and remain narrow near aim.
        List<Vec3> bolt=List.of(head.subtract(axis.scale(.30*strength)),head,head.add(axis.scale(.23*strength)));
        drawn|=ribbon(pose,v,bolt,eye,axis,.115*strength,fade*.82f,outer,WHITE,false,true);
        drawn|=ribbon(pose,v,bolt,eye,axis,.046*strength,fade*.95f,SILVER,WHITE,true,true);
        return drawn;
    }
    /** Compact release flash on the confirmed projectile's world origin. */
    static boolean release(PoseStack.Pose pose,VertexConsumer v,Vec3 origin,Vec3 eye,Vec3 direction,double age,boolean strong){
        if(age>5)return false;Vec3 d=safe(direction,Z);float a=(float)(1-ease(age/5));double n=(strong?1.25:1)*(.38+.43*ease(age/5));
        return ribbon(pose,v,List.of(origin,origin.add(d.scale(n*.42)),origin.add(d.scale(n))),eye,d,.11,a*.80f,CYAN,WHITE,false,true);
    }
    /** Terminal silver sparks, small and quickly dissolving; no repeat rings. */
    static void burst(PoseStack.Pose pose,VertexConsumer v,Vec3 centre,Vec3 eye,Vec3 axis,double age,double life,boolean stronger,int quality,boolean comet){
        double t=sat(age/Math.max(1,life)),fade=(1-ease(t));if(fade<.02)return;
        int count=quality>=3?14:quality==2?11:quality==1?8:5;
        double radius=(comet?1.42:.92)*(stronger?1.22:1)*ease(t);
        for(int i=0;i<count;i++){
            Vec3 d=dir(i*GOLDEN,2*hash(i,91)-1),c=centre.add(d.scale(radius*(.55+.45*hash(i,92))));
            double len=.14+.46*(1-t);Vec3 p=c.subtract(d.scale(len));
            Vec3 curl=c.add(safe(d.cross(Y),X).scale(.06*Math.sin(i+age*.22)));
            int tint=i%3==0?LILAC:CYAN;
            ribbon(pose,v,List.of(p,p.lerp(curl,.55),curl),eye,d,.055*(1-.36*t),(float)(fade*.86),tint,WHITE,false,true);
        }
        if(t<.35){double pulse=1-ease(t/.35),len=.25+.35*t;Vec3 d=safe(axis,Z);
            ribbon(pose,v,List.of(centre.subtract(d.scale(len)),centre,centre.add(d.scale(len*.45))),eye,d,.18*(1-t),(float)(pulse*.82),CYAN,WHITE,true,true);}
    }
    /** Artemis' distinct magical release: broad silver-cyan curved ribbons
     * with feathered transparency, shaped in space and never on a flat disc. */
    static void sovereignBolt(PoseStack.Pose pose,VertexConsumer v,Vec3 head,Vec3 axis,double age,boolean charged,boolean empowered){
        if(head.lengthSqr()<2.4)return;Vec3 d=safe(axis,Z),u=safe(d.cross(Y),X),z=safe(d.cross(u),Y);
        double length=charged?5.2:empowered?2.35:1.45,spread=charged?.62:empowered?.32:.20;
        for(int side=0;side<2;side++){ArrayList<Vec3> path=new ArrayList<>();
            for(int i=0;i<=14;i++){double t=i/14.,a=side*Math.PI+age*.28+t*1.8;
                Vec3 p=head.subtract(d.scale(length*(1-t))).add(u.scale(Math.cos(a)*spread*Math.sin(Math.PI*t))).add(z.scale(Math.sin(a)*spread*Math.sin(Math.PI*t)));path.add(p);}
            ribbon(pose,v,path,Vec3.ZERO,d,charged?.36:.12,charged?.90f:.74f,charged?0x3156b8:LILAC,WHITE,false,true);
            ribbon(pose,v,path,Vec3.ZERO,d,charged?.105:.042,.94f,CYAN,WHITE,true,true);
        }
    }
    static void sovereignImpact(PoseStack.Pose pose,VertexConsumer v,Vec3 center,Vec3 axis,double age,double life,float power,boolean charged){
        double q=sat(age/Math.max(1,life)),front=ease(age/(charged?10:5)),fade=1-ease((q-.27)/.73);if(fade<.015)return;
        Vec3 d=safe(axis,Z),u=safe(d.cross(Y),X),w=safe(d.cross(u),Y);
        int petals=charged?5:2;double radius=charged?(2.5+3*power):1.10;
        for(int j=0;j<petals;j++){
            double rotation=j*TAU/petals+age*.055,span=charged?2.8:1.7,r=radius*(.09+.91*front)*(1-.045*(j%2));
            Vec3 across=u.scale(Math.cos(rotation)).add(w.scale(Math.sin(rotation))),up=safe(d.cross(across),Y);
            ArrayList<Vec3> path=new ArrayList<>();
            for(int i=0;i<=32;i++){double t=i/32.,a=-span/2+span*t;
                path.add(center.add(across.scale(Math.cos(a)*r)).add(up.scale(Math.sin(a)*r)).add(d.scale(r*.3*Math.sin(Math.PI*t+j*.6))));}
            float a=(float)(fade*(charged?.85:.68));
            ribbon(pose,v,path,Vec3.ZERO,d,(charged?.48:.16)*(1-q*.45),a*.72f,BLUE,CYAN,false,true);
            ribbon(pose,v,path,Vec3.ZERO,d,(charged?.15:.07)*(1-q*.50),a,WHITE,SILVER,true,true);
        }
        if(charged&&age<11){double glow=1-ease(age/11),r=.20+1.45*ease(age/6);
            for(Vec3 n:List.of(d,u,w)){
                List<Vec3> p=List.of(center.subtract(n.scale(r)),center,center.add(n.scale(r)));
                ribbon(pose,v,p,Vec3.ZERO,n,r*.38,(float)(glow*.78),CYAN,WHITE,false,true);
                ribbon(pose,v,p,Vec3.ZERO,n,r*.14,(float)(glow*.95),SILVER,WHITE,true,true);
            }
        }
    }
    /** A small, genuinely streaming light attached to the held item geometry.
     * Called only by the real native item submission, no hand renderer override.
     * The same baked model matrix that the vanilla item uses keeps the string,
     * nock and point exactly aligned at each draw stage. */
    public static void submitHeldGlow(PoseStack pose,SubmitNodeCollector nodes,Artemis106FirstPersonPose.Frame f,float partial){
        if(f==null||f.stage()<=0||f.draw()<.075f)return;
        var level=Minecraft.getInstance().level;if(level==null)return;
        final double phase=level.getGameTime()+partial;var local=Minecraft.getInstance().player;
        final boolean sovereign=(f.mode()==Artemis106FirstPersonPose.V&&local!=null&&Artemis110LunarVisual.isCharging(local.getId()))||f.mode()==Artemis106FirstPersonPose.ULT;
        var b=Artemis105AimPose.bakedGrip(f.stage(),f.right());
        pose.pushPose();pose.translate(b.x,b.y,b.z);pose.rotate(Artemis105AimPose.bakedRotation(f.stage(),f.right()));
        float s=Artemis105AimPose.SCALE;pose.scale(s,s,s);
        nodes.submitCustomGeometry(pose,RenderTypes.entityTranslucentEmissive(MATERIAL),(p,v)->{
            if(heldLocal(p,v,f,phase,sovereign))heldGlowFrames++;
        });
        pose.popPose();
    }
    private static boolean heldLocal(PoseStack.Pose pose,VertexConsumer v,Artemis106FirstPersonPose.Frame f,double time,boolean sovereign){
        double q=ease(f.draw()),charge=ease(f.stage()/20.),pull=5.7*charge;
        double h=Math.sqrt(.5);Vec3 axis=new Vec3(h,-h,0),limb=new Vec3(h,h,0),eye=new Vec3(0,0,5);
        Vec3 nock=axis.scale((-.41-pull)/16),head=axis.scale((3.72+.94*charge)/16);
        double len=nock.distanceTo(head),pulse=.74+.26*Math.sin(time*.59);
        int color=f.mode()==Artemis106FirstPersonPose.X?0x88a5ff:f.mode()==Artemis106FirstPersonPose.R?0xbad8ff:f.mode()==Artemis106FirstPersonPose.Z?0x77b4ff:CYAN;
        List<Vec3> centre=List.of(nock,nock.lerp(head,.38),nock.lerp(head,.76),head);
        float alpha=(float)(.22+.68*q);double w=.021+.070*q*pulse;
        boolean drawn=ribbon(pose,v,centre,eye,axis,w,alpha*.65f,color,SILVER,false,true);
        drawn|=ribbon(pose,v,centre,eye,axis,w*.37,alpha*.95f,SILVER,WHITE,true,true);
        // Travelling charge packets run from the two limb tips down the
        // actual string, feed the nock, then sweep towards the arrowhead.
        Vec3 mid=axis.scale((-.41-.28*pull)/16.);
        for(int sign:new int[]{-1,1}){
            Vec3 tip=mid.add(limb.scale(sign*(11.1-.13*pull)/16.));
            double phase=time*.105+(sign>0?.42:0),t=phase-Math.floor(phase);
            Vec3 a=tip.lerp(nock,Math.max(0,t-.18)),b=tip.lerp(nock,t),c=tip.lerp(nock,Math.min(1,t+.17));
            if(q>.25)drawn|=ribbon(pose,v,List.of(a,b,c),eye,safe(nock.subtract(tip),axis),.012+.024*q,alpha*.84f,color,WHITE,false,true);
        }
        double stream=time*.13-Math.floor(time*.13);Vec3 core=nock.lerp(head,stream);
        drawn|=ribbon(pose,v,List.of(core.subtract(axis.scale(.16*len)),core,core.add(axis.scale(.12*len))),eye,axis,.020+.028*q,alpha*.75f,color,WHITE,false,true);
        if(q>.62){float a=(float)(alpha*.60*ease((q-.62)/.38));double ext=.09+.055*pulse;
            List<Vec3> flare=List.of(head.subtract(axis.scale(.13)),head,head.add(axis.scale(ext)));
            drawn|=ribbon(pose,v,flare,eye,axis,.060+.025*pulse,a,color,WHITE,false,true);
            drawn|=ribbon(pose,v,flare,eye,axis,.027+.013*pulse,a*.95f,WHITE,SILVER,true,true);
        }
        if(sovereign&&q>.10){
            // Intensifying blue-white aura follows the exact P111 crescent
            // spine and nock positions, not the screen. Normal fire unchanged.
            float power=(float)ease((q-.10)/.90),a=.35f+.57f*power;
            double[] sx={.12,.44-.03*pull,1.46-.06*pull,2.63-.10*pull,3.12-.15*pull,2.73-.19*pull,1.67-.22*pull,.47-.25*pull,-.72-.28*pull,-.41-.28*pull};
            double[] sy={1.45,2.18,3.25,4.51,5.87,7.13,8.43,9.50,10.55-.12*pull,11.1-.13*pull};
            for(int sign:new int[]{-1,1}){
                ArrayList<Vec3> path=new ArrayList<>();
                for(int i=0;i<sx.length;i++)path.add(axis.scale((sx[i]+.34*power)/16).add(limb.scale(sign*sy[i]/16)).add(0,0,.025));
                drawn|=ribbon(pose,v,path,eye,axis,.052+.093*power,a*.72f,0x367de9,CYAN,false,true);
                drawn|=ribbon(pose,v,path,eye,axis,.026+.031*power,a,ICE,WHITE,true,true);
                // Curved filaments flow from each tip toward the stored nock.
                var last=path.getLast();ArrayList<Vec3> gather=new ArrayList<>();
                for(int i=0;i<=15;i++){double t=i/15.;gather.add(last.lerp(nock,t).add(axis.scale(.07*Math.sin(Math.PI*t+time*.14))).add(0,0,.03*Math.sin(Math.PI*t)));}
                drawn|=ribbon(pose,v,gather,eye,axis,.026+.044*power,a*.72f,CYAN,WHITE,false,true);
            }
            for(int j=0;j<3;j++){ArrayList<Vec3> spiral=new ArrayList<>();for(int i=0;i<=22;i++){
                double t=i/22.,angle=time*.43+j*TAU/3+t*5.1,rad=(.070+.18*power)*Math.sin(Math.PI*t);
                spiral.add(nock.lerp(head,t).add(limb.scale(Math.cos(angle)*rad)).add(0,0,Math.sin(angle)*rad));}
                drawn|=ribbon(pose,v,spiral,eye,axis,.035+.065*power,a*.78f,j==1?0x9aafff:CYAN,WHITE,j%2==0,true);
            }
            if(f.mode()==Artemis106FirstPersonPose.ULT){
                for(int j=0;j<3;j++){
                    ArrayList<Vec3> path=new ArrayList<>();
                    for(int i=0;i<=24;i++){double t=i/24.,a0=time*.55+j*TAU/3+t*7.1,rad=(.15+.24*power)*Math.sin(Math.PI*t);
                        path.add(nock.lerp(head,t).add(limb.scale(Math.cos(a0)*rad)).add(0,0,Math.sin(a0)*rad));}
                    int tint=j==0?0x80d7ff:j==1?0xffcf8d:0xe784bc;
                    drawn|=ribbon(pose,v,path,eye,axis,.09+.10*power,(.40f+.56f*power),tint,WHITE,true,true);
                }
                drawn|=ribbon(pose,v,centre,eye,axis,.16+.14*power,a,CYAN,WHITE,false,true);
            }
            drawn|=ribbon(pose,v,centre,eye,axis,.095+.15*power,a*.72f,0x4f99ff,WHITE,true,true);
            drawn|=ribbon(pose,v,centre,eye,axis,.039+.064*power,a,ICE,WHITE,false,true);
            if(power>.78){List<Vec3> flare=List.of(head.subtract(axis.scale(.22)),head,head.add(axis.scale(.20)));drawn|=ribbon(pose,v,flare,eye,axis,.18*power,.92f,CYAN,WHITE,false,true);drawn|=ribbon(pose,v,flare,eye,axis,.075*power,.96f,WHITE,SILVER,true,true);}
        }
        return drawn;
    }

    static void syzygyArc(PoseStack.Pose pose,VertexConsumer v,Vec3 center,Vec3 axis,double r,double width,double phase,double span,int color,float alpha,int steps){
        if(alpha<.015||r<.03)return;Vec3 d=safe(axis,Y),u=safe(d.cross(Y),X),w=safe(d.cross(u),Z);ArrayList<Vec3> points=new ArrayList<>();
        for(int i=0;i<=steps;i++){double t=i/(double)steps,a=phase+t*span;double rr=r*(1+.035*Math.sin(a*3+phase));points.add(center.add(u.scale(Math.cos(a)*rr)).add(w.scale(Math.sin(a)*rr)).add(d.scale(r*.06*Math.sin(Math.PI*t))));}
        ribbon(pose,v,points,Vec3.ZERO,d,width,alpha*.75f,color,SILVER,false,true);
        ribbon(pose,v,points,Vec3.ZERO,d,width*.24,alpha*.94f,color,WHITE,true,true);
    }
    static void syzygyStream(PoseStack.Pose pose,VertexConsumer v,Vec3 from,Vec3 to,int index,double age,int color,float alpha){
        Vec3 d=safe(to.subtract(from),Z),u=safe(d.cross(Y),X),w=safe(d.cross(u),Y);double dist=from.distanceTo(to),strength=.35+.65*ease((age-70)/60);
        for(int j=0;j<3;j++){
            ArrayList<Vec3> points=new ArrayList<>();for(int i=0;i<=40;i++){
                double t=i/40.,angle=age*.04+j*TAU/3+t*2.6,env=Math.sin(Math.PI*t);
                points.add(from.lerp(to,t).add(u.scale(env*Math.cos(angle)*dist*.10)).add(w.scale(env*Math.sin(angle)*dist*.067)));
            }
            ribbon(pose,v,points,Vec3.ZERO,d,(1.35+j*.32)*strength,alpha*.83f,color,SILVER,false,true);
            ribbon(pose,v,points,Vec3.ZERO,d,.25*strength,alpha*.97f,color,WHITE,true,true);
            for(int k=0;k<3;k++){double f=age*(.030+.010*strength)+k/3.+index*.12;f-=Math.floor(f);int center=(int)(f*40),lo=Math.max(0,center-3),hi=Math.min(40,center+3);
                if(hi>lo){var pulse=points.subList(lo,hi+1);ribbon(pose,v,pulse,Vec3.ZERO,d,(1.1+1.1*strength),alpha*.94f,color,WHITE,true,true);}
            }
        }
    }
    static void syzygyProjectile(PoseStack.Pose pose,VertexConsumer v,Vec3 head,Vec3 dir,double age){
        if(head.lengthSqr()<3)return;Vec3 d=safe(dir,Z),u=safe(d.cross(Y),X),w=safe(d.cross(u),Y);
        for(int j=0;j<3;j++){double a=j*TAU/3+age*.24;ArrayList<Vec3> p=new ArrayList<>();
            for(int i=0;i<=34;i++){double t=i/34.,angle=a+t*3.7,env=Math.sin(Math.PI*t);
                p.add(head.subtract(d.scale(24*(1-t))).add(u.scale(2.15*Math.cos(angle)*env)).add(w.scale(2.15*Math.sin(angle)*env)));}
            int col=j==1?0xffce83:j==2?0xe775b0:0x84dbff;
            ribbon(pose,v,p,Vec3.ZERO,d,.94,.88f,col,WHITE,false,true);ribbon(pose,v,p,Vec3.ZERO,d,.21,.95f,col,WHITE,true,true);
            syzygyArc(pose,v,head.subtract(d.scale(1.5+j*.9)),d,.82+j*.28,.18,a,1.8,col,.88f,28);
        }
        List<Vec3> shaft=List.of(head.subtract(d.scale(6.5)),head.subtract(d.scale(1.1)),head.add(d.scale(.76)));
        ribbon(pose,v,shaft,Vec3.ZERO,d,.72,.88f,BLUE,CYAN,false,true);
        ribbon(pose,v,shaft,Vec3.ZERO,d,.40,.84f,0x539fff,ICE,true,true);
    }
    static void syzygyRelease(PoseStack.Pose pose,VertexConsumer v,Vec3 origin,Vec3 axis,double age){
        double q=ease(age/8),a=1-q;Vec3 d=safe(axis,Z);
        List<Vec3> path=List.of(origin,origin.add(d.scale(1.3)),origin.add(d.scale(3.5+q*2.3)));
        ribbon(pose,v,path,Vec3.ZERO,d,1.1+q*.5,(float)(a*.92),0x79c9ff,WHITE,false,true);
        for(int i=0;i<3;i++)syzygyArc(pose,v,origin.add(d.scale(.65+i*.40)),d,(.32+1.55*q)*(1+i*.24),.18,i*2.1+age*.23,2.9,i==1?0xffd183:i==2?0xe487ba:CYAN,(float)(a*.87),32);
    }
    /** Emissive shockfronts are soft feathered ribbons on spatial curves;
     * a small hot center fades into saturated blue, never an opaque dome. */
    static void cataclysmGlow(PoseStack.Pose pose,VertexConsumer v,Vec3 at,Vec3 axis,double age,double radius){
        int quality=Artemis98Quality.get();double q=age-9;
        if(age<17){
            double f=1-ease(age/17),r=1.2+radius*.13*ease(age/10);
            for(Vec3 n:List.of(X,Y,Z,unit(axis))){
                List<Vec3> hot=List.of(at.subtract(n.scale(r)),at,at.add(n.scale(r)));
                ribbon(pose,v,hot,Vec3.ZERO,n,r*.30,(float)(f*.94),0x539fff,0xf3f7ff,false,true);
                ribbon(pose,v,hot,Vec3.ZERO,n,r*.12,(float)f,0x86d7ff,0xffffff,true,true);
            }
        }
        if(q<0)return;int layers=quality>=2?6:3,steps=quality>=2?64:32;
        for(int j=0;j<layers;j++){
            double dt=q-j*5.;if(dt<0||dt>62)continue;
            double t=ease(dt/27),r=radius*t,fade=(1-ease((dt-12)/50.));
            if(r<.05)continue;
            double spin=j*TAU/layers+age*.025;
            Vec3 n=unit(new Vec3(Math.cos(spin)*.72,.62+.1*(j%3),Math.sin(spin)*.72));
            int color=j%4==1?0xffd27a:j%4==2?0xd65070:0x539fff;
            for(int k=0;k<2;k++){
                double a0=spin+k*Math.PI,span=2.8;
                syzygyArc(pose,v,at,n,r,(.75+.65*(1-t))*fade,a0,span,color,(float)(fade*.90),steps/2);
                syzygyArc(pose,v,at,n,r*.997,.16+.22*(1-t),a0+.05,span*.94,0xdce8f4,(float)(fade*.96),steps/2);
            }
        }
        for(int j=0;j<3;j++){
            double dt=q-j*12.;if(dt<=0||dt>58)continue;double t=ease(dt/29),fade=1-ease((dt-20)/38),r=radius*t;
            for(int k=0;k<5;k++)
                syzygyArc(pose,v,at.add(0,.10+j*.18,0),Y,r,.42+.42*(1-t),k*TAU/5+age*.013+j,.99,0x86d7ff,(float)(fade*.92),steps/5+5);
        }
    }
    static void syzygyImpact(PoseStack.Pose pose,VertexConsumer v,Vec3 at,Vec3 axis,double age){
        double t=sat(age/36),fade=1-ease(t),r=32*ease(age/20.);if(fade<.01)return;Vec3 d=safe(axis,Z);
        if(age<10){double rr=1+8*ease(age/7.);for(Vec3 n:List.of(d,X,Y,Z)){List<Vec3> path=List.of(at.subtract(n.scale(rr)),at,at.add(n.scale(rr)));ribbon(pose,v,path,Vec3.ZERO,n,rr*.45,(float)(1-ease(age/10)),CYAN,WHITE,false,true);}}
        for(int j=0;j<8;j++){double spin=j*TAU/8+age*.025;Vec3 normal=safe(new Vec3(Math.cos(spin)*.55,.65+.1*(j%3),Math.sin(spin)*.55),Y);
            int color=j%4==1?0xffc878:j%4==2?0xe478a5:0x85d8ff;
            double q=ease((age-j*.75)/18),rad=32*q*(.82+.04*(j%4));
            syzygyArc(pose,v,at.add(0,.15+j*.08,0),normal,rad,.65+1.55*(1-t),spin,2.15,color,(float)(fade*.85),48);
        }
    }

}
