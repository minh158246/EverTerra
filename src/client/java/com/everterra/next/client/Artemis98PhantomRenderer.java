package com.everterra.next.client;

import com.everterra.next.mining.Artemis98Hound;
import com.everterra.next.mining.Artemis98PhantomHunt;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import static com.everterra.next.client.ApeironGeometry.*;

/** Original, articulated silver hunting hound. Each render is driven by
 * interpolated actual native locomotion and synchronized strike/lifetime state.
 * No vanilla wolf geometry is used; the long-legged sighthound anatomy is
 * constructed from elliptical lofts, skeletal joints and layered tapered fur. */
public final class Artemis98PhantomRenderer extends EntityRenderer<Artemis98Hound,Artemis98PhantomRenderer.State>{
    private static final Identifier MATERIAL=Identifier.fromNamespaceAndPath("everterra_next","textures/entity/artemis_phantom_material.png");
    private static final int SLATE=0x547caa,ICE=0xa7d6ef,SILVER=0xe1f2ff,WHITE=0xf2fbff,CYAN=0x8cdfff,INK=0x284b7b,LILAC=0xc6b8f0;
    private static volatile long geometryFrames,runFrames,attackFrames;
    public Artemis98PhantomRenderer(EntityRendererProvider.Context c){super(c);shadowRadius=.22f;}
    public static void register(){EntityRenderers.register(Artemis98PhantomHunt.HOUND,Artemis98PhantomRenderer::new);}
    public static long geometryFrames(){return geometryFrames;}
    public static long runFrames(){return runFrames;}
    public static long attackFrames(){return attackFrames;}
    public static final class State extends EntityRenderState{
        double life,phase,speed,headYaw,jaw,leap;
        float yaw;
        int action;
        boolean full,third;
    }
    @Override public State createRenderState(){return new State();}
    @Override public void extractRenderState(Artemis98Hound e,State s,float partial){
        super.extractRenderState(e,s,partial);
        s.life=e.life()+partial;
        s.phase=e.walkAnimation.position(partial)*1.08;
        s.speed=Math.clamp(e.walkAnimation.speed(partial)*2.4,0,1);
        s.yaw=Mth.rotLerp(partial,e.yBodyRotO,e.yBodyRot);
        s.headYaw=Math.toRadians(Math.clamp(Mth.wrapDegrees(Mth.rotLerp(partial,e.yHeadRotO,e.yHeadRot)-s.yaw),-38,38));
        s.action=e.action();
        s.jaw=s.action>0&&s.action<=7?Math.sin(Math.PI*(1-s.action/8.0)):.03*(1+Math.sin(s.life*.25));
        s.leap=e.onGround()?0:Math.clamp(e.getDeltaMovement().y*2+.45,0,1);
        s.full=e.enhanced();s.third=e.third();
    }
    @Override public void submit(State s,PoseStack pose,SubmitNodeCollector collector,CameraRenderState camera){
        final double d=camera.pos==null?0:camera.pos.distanceToSqr(new Vec3(s.x,s.y,s.z));
        final boolean detail=d<(Artemis98Quality.get()==0?10*10:Artemis98Quality.get()==1?20*20:32*32);
        if(d<(Artemis98Quality.get()==0?40*40:Artemis98Quality.get()==1?56*56:72*72)&&!s.isInvisible){
            collector.submitCustomGeometry(pose,RenderTypes.entityTranslucent(MATERIAL),(p,v)->{draw(p,v,s,false,detail);geometryFrames++;if(s.speed>.16)runFrames++;if(s.action>0)attackFrames++;});
            collector.submitCustomGeometry(pose,RenderTypes.entityTranslucentEmissive(MATERIAL),(p,v)->draw(p,v,s,true,detail));
        }
        super.submit(s,pose,collector,camera);
    }
    private static Vec3 p(double x,double y,double z){return new Vec3(x,y,z);}
    private static final class Hound{
        final Mesh g;final State s;final double formation,fade,sy,cy,scale;final boolean glow,detail;
        Hound(PoseStack.Pose pose,VertexConsumer v,State s,boolean glow,boolean detail){
            this.s=s;this.glow=glow;this.detail=detail;
            formation=ease(s.life/9);fade=1-ease((s.life-146)/14);
            double angle=Math.toRadians(-s.yaw);sy=Math.sin(angle);cy=Math.cos(angle);scale=s.third?1.09:1;
            g=new Mesh(pose,v,(float)Math.min(1,formation*fade));
        }
        Vec3 at(Vec3 a){
            double y=a.y*scale;
            // Dissolution begins at paws, then torso and finally crown.
            if(s.life>146)y+=.025*ease((s.life-146)/14)*(1+a.y);
            return p((a.x*cy+a.z*sy)*scale,y,(-a.x*sy+a.z*cy)*scale);
        }
        float visible(Vec3 a,float opacity){
            if(s.life<9)return opacity*(float)ease((formation*1.45-a.y*.42+.18)/.62);
            if(s.life>146)return opacity*(float)ease((a.y-(s.life-146)*.092+.38)/.50);
            return opacity;
        }
        void quad(Vec3 a,Vec3 b,Vec3 c,Vec3 d,int color,float opacity){
            float v=visible(a.add(b).add(c).add(d).scale(.25),opacity);
            if(v>.005f)g.q(at(a),at(b),at(c),at(d),color,v);
        }
        void line(Vec3 a,Vec3 b,double radius,int color,float opacity){
            float v=visible(a.lerp(b,.5),opacity);
            if(v>.005f)g.beam(at(a),at(b),radius*scale,color,v,glow?4:5);
        }
        void prism(Vec3 a,Vec3 b,double wa,double wb,int color,float opacity,int n){
            if(a.distanceToSqr(b)<1e-8)return;
            var plane=basis(b.subtract(a));
            for(int i=0;i<n;i++){
                double aa=i*TAU/n,bb=(i+1)*TAU/n;
                Vec3 a0=a.add(plane.point(aa,wa,0)),a1=a.add(plane.point(bb,wa,0)),b1=b.add(plane.point(bb,wb,0)),b0=b.add(plane.point(aa,wb,0));
                quad(a0,a1,b1,b0,mix(color,WHITE,.10+.10*Math.sin(aa)),opacity);
            }
        }
        void shard(Vec3 a,Vec3 b,Vec3 side,double width,int color,float opacity){
            Vec3 mid=a.lerp(b,.35),u=unit(side),n=unit(b.subtract(a).cross(u));
            Vec3 l=mid.add(u.scale(width)),r=mid.subtract(u.scale(width)),ridge=mid.add(n.scale(width*.32));
            quad(a,l,b,ridge,color,opacity);quad(a,r,b,ridge,mix(color,SLATE,.22),opacity);quad(a,ridge,b,l,color,opacity*.65f);
        }
        void crystal(Vec3 center,Vec3 axis,double w,double h,int color,float opacity,int seed){
            float v=visible(center,opacity);if(v>.005f)g.crystal(at(center),at(center.add(axis)).subtract(at(center)),w*scale,h*scale,s.life*.03,seed,SLATE,color,v);
        }
        // Longitudinal hull rings are elliptical sections, not reskinned cubes.
        void hull(double[][] rows,int n,int color,float opacity){
            Vec3[][] rings=new Vec3[rows.length][n];
            for(int i=0;i<rows.length;i++){double[] a=rows[i];for(int k=0;k<n;k++){double angle=k*TAU/n;rings[i][k]=p(a[0]+Math.cos(angle)*a[3],a[1]+Math.sin(angle)*a[4],a[2]);}}
            for(int i=0;i<rings.length-1;i++)for(int k=0;k<n;k++){
                int j=(k+1)%n;double lighting=(1+Math.sin((k+.5)*TAU/n))*.5;
                quad(rings[i][k],rings[i][j],rings[i+1][j],rings[i+1][k],mix(color,WHITE,.22*lighting),opacity);
            }
        }
        Vec3 head(Vec3 local){
            // Subtle independent head tracking and muzzle movement.
            double y=-s.headYaw,si=Math.sin(y),co=Math.cos(y);Vec3 t=local.subtract(p(0,.95,.67));
            return p(0,.95,.67).add(t.x*co+t.z*si,t.y,-t.x*si+t.z*co);
        }
        void leg(int side,boolean rear,double bob,double phase){
            double z=rear?-.42:.46,baseY=rear?.73:.78,x=side*(rear?.17:.20);
            double step=Math.sin(phase),lift=Math.max(0,Math.cos(phase))*s.speed;
            double stride=.26*s.speed*step,yLift=.20*lift;
            Vec3 shoulder=p(x,baseY+bob,z);
            Vec3 knee=p(x+side*.018,.39+bob*.56+(s.leap*.11),z+(rear?-.13:.055)+stride*.65+s.leap*(rear?-.10:.13));
            Vec3 hock=p(x,.179+yLift*.63+s.leap*.19,z+(rear?.025:-.012)+stride*.93+s.leap*(rear?-.03:.23));
            Vec3 paw=p(x,.065+yLift+s.leap*.14,z+stride+s.leap*(rear?-.09:.30));
            if(!glow){
                prism(shoulder,knee,rear?.11:.087,.053,SILVER,.76f,8);
                prism(knee,hock,.055,.037,ICE,.78f,7);
                prism(hock,paw,.041,.048,SILVER,.82f,6);
                prism(paw.add(0,-.018,-.03),paw.add(0,-.015,.105),.064,.045,ICE,.76f,6);
                // Fine fur at upper leg follows the articulated joint.
                if(detail)for(int i=0;i<4;i++){double f=i/4.;Vec3 a=shoulder.lerp(knee,f).add(side*.055,0,-.044);shard(a,a.add(side*.055,-.17,-.095),X,.044,ICE,.54f);}
            }else{
                line(shoulder,knee,.019,CYAN,.63f);line(knee,hock,.012,WHITE,.72f);line(hock,paw,.011,SILVER,.81f);
                line(paw.add(-.035,0,.05),paw.add(.035,0,.05),.015,CYAN,.70f);
                if(s.speed>.30&&detail){Vec3 end=paw.add(0,-.009,-(.07+.23*s.speed));line(paw,end,.012,CYAN,.25f);}
            }
        }
        void draw(){
            double bob=.032*s.speed*Math.sin(s.phase*2)+s.leap*.045;
            double breathing=.009*Math.sin(s.life*.21);
            if(!glow){
                // Lean sighthound volume: rounded chest, sculpted waist, tapered rump.
                hull(new double[][]{{0,.77+bob,-.72,.001,.001},{0,.75+bob,-.55,.157,.17},
                    {0,.78+bob,-.34,.188,.180},{0,.81+bob,-.07,.138,.142},
                    {0,.81+bob,.19,.192,.236},{0,.79+bob,.48,.218+breathing,.265+breathing},
                    {0,.85+bob,.64,.144,.177},{0,1.01+bob,.79,.096,.105}},detail?12:8,ICE,.83f);
                // Sloping neck and wedge-shaped muzzle, jaw is an independent joint.
                prism(p(0,.93+bob,.50),head(p(0,1.06+bob,.79)),.15,.111,SILVER,.83f,10);
                Vec3 brow=head(p(0,1.08+bob,.83)),snout=head(p(0,1.035+bob,1.14));
                prism(brow,snout,.128,.047,SILVER,.89f,10);
                prism(snout,head(p(0,1.025+bob,1.205)),.048,.038,SLATE,.88f,8);
                Vec3 jawBase=head(p(0,1.018+bob,.82)),jawTip=head(p(0,.99+bob-.095*s.jaw,1.13));
                prism(jawBase,jawTip,.093,.040,ICE,.70f,8);
                // Curved, narrow ears and feathered mane, long enough to read as a
                // supernatural scent-hound instead of a vanilla wolf.
                for(int sign:new int[]{-1,1}){
                    Vec3 ear=head(p(sign*.09,1.12+bob,.78)),tip=head(p(sign*(.17+.018*Math.sin(s.life*.30)),1.34+bob,.62));
                    shard(ear,tip,sideAxis(sign),.070,SILVER,.85f);
                    shard(ear.add(sign*.015,-.013,0),tip.add(0,-.045,.017),sideAxis(sign),.034,ICE,.81f);
                    for(int i=0;i<(detail?8:4);i++){double f=i/(double)(detail?8:4);Vec3 a=p(sign*(.11+.065*Math.sin(f*Math.PI)),1.04+bob-.34*f,.67-.35*f);
                        Vec3 b=a.add(sign*(.12+.05*f),-.09-.05*f,-.14-(s.third?.13:.04));
                        shard(a,b,Y,.059,i%3==0?WHITE:SILVER,.66f);
                    }
                    // Fine shoulder/rump fur feathers follow spine motion.
                    if(detail)for(int i=0;i<9;i++){double f=i/9.;Vec3 a=p(sign*(.144+.04*Math.sin(f*5)),.72+bob+.10*Math.sin(f*Math.PI),-.55+f*.98);
                        shard(a,a.add(sign*.070,-.10,-.13),Y,.037,ICE,.62f);}
                }
            }else{
                // Narrow illuminated rib/spine forms and crest cresting light, no
                // generic sphere, disc or neon outline of a cube.
                Vec3[] spine={p(0,.85+bob,-.60),p(0,.94+bob,-.36),p(0,.96+bob,-.08),p(0,1.00+bob,.25),p(0,1.04+bob,.53),head(p(0,1.12+bob,.78))};
                for(int i=1;i<spine.length;i++)line(spine[i-1],spine[i],.015,CYAN,.79f);
                for(int sign:new int[]{-1,1}){
                    Vec3 eye=head(p(sign*.09,1.115+bob,.935));
                    line(eye.add(0,-.006,-.037),eye.add(0,.006,.034),.022,WHITE,1);
                    line(head(p(sign*.052,1.041+bob,1.17)),head(p(sign*.069,1.066+bob,1.01)),.008,CYAN,.76f);
                    // Distinct three-dimensional crescent shoulder brand.
                    for(int j=1;j<=16;j++){
                        double a=-1.25+(j-1)*2.5/16,bb=-1.25+j*2.5/16,r=s.third?.16:.125;
                        Vec3 u=p(sign*(.218+.019*Math.sin(a)),.78+bob+Math.sin(a)*r,.42+(Math.cos(a)-.45)*r);
                        Vec3 v=p(sign*(.218+.019*Math.sin(bb)),.78+bob+Math.sin(bb)*r,.42+(Math.cos(bb)-.45)*r);
                        line(u,v,.012,LILAC,.9f);
                    }
                    if(detail)for(int i=0;i<4;i++){
                        double z=-.42+i*.20;line(p(sign*.16,.84+bob,z),p(sign*.196,.63+bob,z-.095),.008,CYAN,.52f);
                    }
                }
            }
            for(int side:new int[]{-1,1}){
                leg(side,false,bob,s.phase+(side==1?Math.PI:0));
                leg(side,true,bob,s.phase+(side==1?0:Math.PI));
            }
            // Long tapering tail flows with the actual stride and turning.
            Vec3 prior=p(0,.78+bob,-.61);
            for(int i=1;i<=11;i++){double f=i/11.;Vec3 next=p(Math.sin(s.phase*.55-f*3+s.life*.12)*.13*f,.77+bob+Math.sin(f*2.6)*.11-f*.46,-.61-f*.60);
                if(glow)line(prior,next,.018*(1-f)+.004,CYAN,.70f*(float)(1-f*.70));
                else prism(prior,next,.075*(1-(i-1)/11.)+.008,.071*(1-f)+.004,SILVER,.72f*(float)(1-f*.57),7);
                prior=next;
            }
            if(glow&&detail&&s.speed>.30){
                for(int i=0;i<4;i++){double f=i/4.;Vec3 a=p((i%2==0?1:-1)*.12,.62+bob,-.53-f*.19);
                    line(a,a.add(0,.035,-.21*s.speed),.010,CYAN,(float)(.26*s.speed*(1-f*.6)));}
            }
            if(glow&&s.action>0&&s.action<=7){
                double t=1-s.action/7.,alpha=envelope(t);
                for(int side:new int[]{-1,1})for(int i=0;i<12;i++){
                    double a=-.95+i*1.9/12,b=-.95+(i+1)*1.9/12,r=.30+.48*t;
                    Vec3 u=head(p(side*(.12+Math.sin(a)*r),.91+.13*Math.cos(a),1.08+r*Math.cos(a)));
                    Vec3 v=head(p(side*(.12+Math.sin(b)*r),.91+.13*Math.cos(b),1.08+r*Math.cos(b)));
                    line(u,v,.019*alpha+.004,WHITE,(float)(.88*alpha));
                }
            }
            if(glow&&(s.life<9||s.life>146)){
                double t=s.life<9?s.life/9.:(s.life-146)/14.,alpha=envelope(t);
                // Distinct upward woven strips only during formation/dissolution.
                for(int k=0;k<(detail?12:6);k++){double a=k*TAU/12+s.life*.19;Vec3 q=p(Math.cos(a)*.19,.08+1.08*t,-.38+(k%4)*.26);
                    Vec3 end=q.add(.07*Math.cos(a+.6),.16,.12*Math.sin(a));line(q,end,.012,CYAN,(float)(.60*alpha));
                }
            }
        }
        private Vec3 sideAxis(int sign){return new Vec3(sign,0,0);}
    }
    private static void draw(PoseStack.Pose pose,VertexConsumer v,State s,boolean glow,boolean detail){
        Hound h=new Hound(pose,v,s,glow,detail);h.draw();
        // The first sliver is a real 3D silver arrow reaching the ground and
        // dissolving into the first woven strands of the emerging animal.
        if(glow&&s.life<5){
            double t=ease(s.life/4),fade=1-ease((s.life-3)/2),y=1.74*(1-t)+.08;
            Mesh arrow=new Mesh(pose,v,(float)fade);
            Vec3 tip=h.at(p(0,y,0)),tail=h.at(p(0,y+.65,-.12)),axis=unit(tip.subtract(tail));
            arrow.beam(tip.add(axis.scale(-.09)),tail,.020,WHITE,.92f,6);
            arrow.crystal(tip,axis,.059,.18,0,41,SLATE,WHITE,.97f);
            for(int i=0;i<3;i++){double a=i*TAU/3;Vec3 q=tail.add(Math.cos(a)*.09,-.10,Math.sin(a)*.09);arrow.beam(tail,q,.014,CYAN,.82f,4);}
        }
    }
}