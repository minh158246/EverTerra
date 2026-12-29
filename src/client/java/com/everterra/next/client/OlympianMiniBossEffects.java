package com.everterra.next.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import static com.everterra.next.client.OlympianMiniBossModel.*;
import static com.everterra.next.client.OlympianMiniBossRenderer.Frame;

/** Arena VFX keyed to the server's exact attack clocks. Branching bolts,
 * three-dimensional water crests and vortices, stone arch apertures and
 * spectral chains; no client-side hit detection, block mutation, or entities. */
final class OlympianMiniBossEffects {
    private static final Matrix4f I=new Matrix4f();
    private static final Vec3 UP=v(0,1,0);
    private static final Paint ELECTRIC=new Paint(WHITE,0xffed24,255,true), HOT=new Paint(WHITE,0xff9d05,226,true), WHITE_HOT=new Paint(WHITE,0xfffff6,255,true),
            SMOKE=new Paint(IRON,0xb48c55,175,true), CLOUD=new Paint(IRON,0x35283c,190,true),
            DEEP=new Paint(NAVY,0x0879ad,205,true), AQUA=new Paint(WHITE,0x22d9e4,194,true), FOAM=new Paint(WHITE,0xe4fff9,244,true),
            TIDE_GLOW=new Paint(WHITE,0x49ffd7,222,true),
            SOUL=new Paint(WHITE,0x6affba,239,true), EMERALD=new Paint(WHITE,0x087d87,208,true), INFERNO=new Paint(WHITE,0xff477e,224,true),
            DARK=new Paint(IRON,0x321c4e,224,true), STONE=new Paint(IRON,0x82639d,255,true), VOID_DARK=new Paint(VOID,0x170c31,240,true),
            LAVA_DARK=new Paint(PURPLE,0x69325e,227,true);
    private static Vec3 flat(Vec3 p){Vec3 q=v(p.x,0,p.z);return q.lengthSqr()<.0001?v(0,0,1):q.normalize();}
    private static Vec3 rotate(Vec3 d,double deg){double a=Math.toRadians(deg);return v(d.x*Math.cos(a)-d.z*Math.sin(a),0,d.x*Math.sin(a)+d.z*Math.cos(a));}
    private static Vec3 radial(Vec3 o,Vec3 d,double a,double r){return o.add(rotate(d,a).scale(r));}
    private static double rand(int i,int j){double x=Math.sin(i*47.378+j*31.719)*15517.716;return x-Math.floor(x);}
    private static double pulse(double now,double when,double duration){if(now<when||now>when+duration)return 0;return 1-Frame.ease((now-when)/duration);}
    private static double fade(double start,double end,double t){return Math.min(Frame.ease((t-start)/3),1-Frame.ease((t-end+6)/6));}
    private static double cap(double x){return Math.clamp(x,0,1);}
    private static Vec3 raised(Vec3 o,double y){return o.add(0,y,0);}
    static Vec3 tip(Frame f){return OlympianMiniBossModel.weaponTip(f);}
    static Vec3 weaponRoot(Frame f){return OlympianMiniBossModel.weaponBase(f);}
    static Vec3 freePalm(Frame f){return OlympianMiniBossModel.palm(f,false);}
    static Vec3 local(Frame f,Vec3 world){return world==null?Vec3.ZERO:world.subtract(f.position());}
    static double smoothPulse(double time,double center,double before,double after){
        if(time<center-before||time>center+after)return 0;
        return time<center?Frame.ease((time-center+before)/Math.max(.001,before)):1-Frame.ease((time-center)/Math.max(.001,after));
    }
    static void draw(PoseStack.Pose pose,VertexConsumer out,Frame f,Vec3 eye,boolean detail){
        draw(new Mesh(pose,out,0,eye,detail,true,false),f);
    }
    static void drawElectric(PoseStack.Pose pose,VertexConsumer out,Frame f,Vec3 eye,boolean detail){
        draw(new Mesh(pose,out,0,eye,detail,true,false,true,false),f);
    }
    static void drawCloud(PoseStack.Pose pose,VertexConsumer out,Frame f,Vec3 eye,boolean detail){
        draw(new Mesh(pose,out,0,eye,detail,true,false,false,true),f);
    }
    private static void draw(Mesh m,Frame f){
        double age=f.age();
        if(f.intro()>0||f.transition()>0||f.death()>0){
            double p=f.intro()>0?1-f.intro()/(double)Math.max(1,f.introDuration()):f.death()>0?cap(f.death()/20.):1-f.transition()/27.;
            double envelope=Math.sin(PI*cap(p));
            Vec3 weapon=tip(f),palm=freePalm(f);
            // An authored materialization sequence (server's full intro
            // timeline): latent gathering, embodiment flash, calm aftermath.
            if(f.kind()==com.everterra.next.boss.OlympianMiniBossEntity.Kind.ZEUS){
                double build=Frame.ease(p/.34),release=smoothPulse(p,.49,.045,.105),residual=smoothPulse(p,.57,.11,.30);
                Vec3 center=v(0,.05,0),sky=v(0,9.5,0);
                canopy(m,sky,4.8*build,(.75*build)*(1-Frame.ease((p-.73)/.25)),age);
                for(int k=0;k<4;k++){
                    Vec3 q=radial(sky,v(0,0,1),k*90+age*1.1,1.8+1.3*build);
                    bolt(m,q,sky.add(0,-2.2,0),.042+.035*build,10,31+k*13+(int)age/4,envelope*.68,false);
                }
                if(release>.04){
                    bolt(m,sky,center,.32*release,26,49+(int)age/3,release,true);
                    thunderImpact(m,center,v(0,0,1),3.9,Math.max(0,(p-.49)*f.introDuration()),residual,41);
                }
                if(p>.32&&p<.89){bolt(m,weapon,palm,.045+release*.05,7,9+(int)age/3,envelope*.68,true);}
            }else if(f.kind()==com.everterra.next.boss.OlympianMiniBossEntity.Kind.HADES){
                double opening=Frame.ease(p/.34),manifest=smoothPulse(p,.46,.20,.38);
                for(int k=0;k<3;k++){Vec3 d=rotate(v(0,0,1),k*120+12);Vec3 at=radial(v(0,.06,0),d,0,3.7);
                    rift(m,at,d,1.2,4.5,opening,manifest*.83,age,k);
                    if(manifest>.04)soulTendril(m,at.add(0,2.1,0),weapon,.15,manifest*.68,age+k*2);}
                if(p>.44&&p<.92)soulPillar(m,v(0,0,0),1.35,3.1,manifest,age,17);
            }
        }
        if(f.kind()==com.everterra.next.boss.OlympianMiniBossEntity.Kind.ZEUS&&f.intro()<=0&&f.death()<=0)zeusMotion(m,f);
        if(f.kind()==com.everterra.next.boss.OlympianMiniBossEntity.Kind.HADES&&!f.casting()&&f.moveMode()==6)hadesStep(m,f);
        if(!f.casting()){
            if(f.moveMode()==8){double a=f.moveTick(),x=smoothPulse(a,10,3.4,5.2);
                if(x>.03){Vec3 t=tip(f),base=weaponRoot(f),d=flat(f.direction());
                    switch(f.kind()){
                        case ZEUS -> {bolt(m,base,t,.065,6,(int)f.age()/2,x,true);bolt(m,t,t.add(d.scale(1.7)),.050,5,21+(int)f.age(),x*.75,true);}
                        case HADES -> soulTendril(m,base,t.add(d.scale(1.7)),.17,x*.83,f.age());
                        default -> { /* water melee in liquid pass */ }
                    }
                }
            }
            return;
        }
        Vec3 o=f.origin().subtract(f.position()),q=f.target().subtract(f.position()),d=flat(f.direction()),h=f.home().subtract(f.position()),w=f.source().subtract(f.position());
        double a=f.activeAge(),warm=f.charge();
        if(a<0&&warm>.04)authoredWindup(m,f,o,q,d,h,w,warm);
        if(a<-f.windup()||a>=f.active()+16)return;
        double alpha=a<f.active()?1:pulse(a,f.active(),16);
        switch(f.kind()){
            case ZEUS -> zeus(m,f,o,q,d,h,a,warm,alpha);
            case POSEIDON -> poseidon(m,f,o,q,d,h,w,a,warm,alpha);
            case HADES -> hades(m,f,o,q,d,h,a,warm,alpha);
        }
    }


    /** Real traveled-path visuals. Strong tapered gold current, not extra damage.
     * Every endpoint follows actual body, movement origin, signed velocity and mode. */
    static void zeusMotion(Mesh m,Frame f){
        int mode=f.moveMode();
        if(f.casting()&&f.attack()==1)return; // Thunderstep owns its exact server clocks.
        double yaw=Math.toRadians(f.yaw());
        Vec3 facing=v(-Math.sin(yaw),0,Math.cos(yaw)),side=v(Math.cos(yaw),0,Math.sin(yaw));
        Vec3 vel=facing.scale(f.moveForward()).add(side.scale(f.moveSide()));
        if(mode==4){
            double phase=cap(f.moveTick()/Math.max(1.,f.moveDuration()));
            double wake=Frame.ease((phase+.12)/.23)*(1-Frame.ease((phase-.91)/.12));
            Vec3 now=v(0,.66,0),from=local(f,f.moveOrigin()).add(0,.28,0),travel=now.subtract(from);
            if(wake>.025&&travel.lengthSqr()>.015){
                Vec3 tangent=flat(travel);
                double path=Math.min(7.5,travel.length());
                Vec3 tail=now.subtract(travel.normalize().scale(path));
                // Broadest at the moving body's ankle/waist, tapered to the actual travelled path.
                // Three authored strands replace existing 3 bolts, less branch subdivision.
                zeusWake(m,tail,now,rotate(tangent,90),.43,8,1301,wake*.97);
                for(int k=-1;k<=1;k+=2){
                    Vec3 offset=rotate(tangent,k*90).scale(.91);
                    zeusWake(m,tail.add(offset),now.add(offset.scale(.54)),offset.normalize(),.22,5,1309+k,wake*.82);
                }
                if(m.cloud)m.puff(tail.add(0,-.15,0),.87,.34,0x806146,wake*.43,phase);
            }
        }else if(mode==3&&f.lift()>.055){
            // Vertical thrust/turning drift: two thick descending electrical ropes
            // fold back toward signed actual velocity, never pretend to strike ground.
            double lift=Frame.ease(f.lift()),motion=Frame.ease((f.speed()+Math.abs(f.vertical()))/.30);
            double q=(.46+.54*motion)*lift;
            for(int k=-1;k<=1;k+=2){
                Vec3 foot=v(0,.15,0).add(side.scale(k*.40));
                Vec3 down=foot.subtract(vel.scale(4.6)).add(0,-.75-1.65*q,0);
                zeusWake(m,down,foot,side.scale(k),.19+.055*q,6,1321+k+(int)f.age()/6,q*.91);
            }
            if(m.cloud&&q>.15)m.puff(v(0,-.42,0),.66,.27,0x7d6950,q*.29,f.age()*.07);
        }else if(mode==2&&f.speed()>.072&&Math.abs(f.moveSide())>.04){
            // Side-strafe is a distinct short heel-skimming drift, not a mini dash.
            // Two shallow curved wedges, no radiating strike or persistent ring.
            Vec3 lateral=side.scale(Math.signum(f.moveSide()));
            Vec3 foot=v(0,.15,0).add(lateral.scale(.57)),trail=foot.subtract(vel.scale(10.0));
            double x=Frame.ease((f.speed()-.060)/.20)*(.64+.36*Frame.ease(Math.abs(f.moveSide())/.18));
            zeusWake(m,trail,foot,facing,.24,5,1331+(int)f.age()/7,x*.93);
            zeusWake(m,trail.add(facing.scale(-.38)).add(0,.24,0),
                     foot.add(facing.scale(-.37)).add(0,.39,0),facing,.13,4,1347,x*.81);
        }
    }
    static void zeusWake(Mesh m,Vec3 tail,Vec3 head,Vec3 side,double width,int steps,int seed,double alpha){
        if(m.cloud||tail.distanceToSqr(head)<.004||alpha<.023)return;
        int n=m.detail?steps:Math.max(4,steps*2/3);
        Vec3 prev=tail;
        double length=head.distanceTo(tail),bend=Math.min(.35,length*.12);
        for(int i=1;i<=n;i++){
            double t=i/(double)n;
            Vec3 q=tail.lerp(head,t).add(side.scale((rand(seed,i)-.5)*bend*Math.sin(t*PI)))
                .add(0,.25*Math.sin(t*PI),0);
            double taper=.20+.80*Math.pow(t,.7);
            electricSegment(m,prev,q,width*taper,alpha*(.28+.72*t),true);
            prev=q;
        }
    }
    static void zeus(Mesh m,Frame f,Vec3 o,Vec3 q,Vec3 d,Vec3 h,double a,double warm,double al){
        double age=f.age();Vec3 weapon=tip(f),pommel=weaponRoot(f),palm=freePalm(f);
        switch(f.attack()){
            case 0 -> {
                // Sky Verdict: each locked footprint has one compact, isolated return stroke.
                // Three server hit times are 12,28,44, radius 3.4. No premature impact flash.
                if(a<0)return;
                int beat=(int)(a/16);double t=a-beat*16;
                if(beat<3&&t<12){
                    Vec3 sky=q.add(0,12.6,0);
                    canopy(m,sky,2.8,.42*al,age);
                    double lock=smoothPulse(t,11.8,3.2,.3);
                    if(lock>.02){
                        bolt(m,weapon,sky.add(0,-1.4,0),.048,10,401+beat*29,lock*.57*al,false);
                        bolt(m,sky,sky.add(0,-5.5,0),.07,9,421+beat*13,lock*.68*al,false);
                    }
                }
                for(int j=0;j<3;j++){
                    Vec3 world=j<f.strikes().length?f.strikes()[j]:null;
                    if(world==null&&j==beat)world=f.target();if(world==null)continue;
                    double since=a-(12+j*16),x=pulse(since,0,13)*al;if(x<=.02)continue;
                    Vec3 at=local(f,world),sky=at.add(0,12.5,0);
                    double stroke=goldReturn(since,7.6)*al;
                    if(stroke>.02){
                        canopy(m,sky,3.1,.52*x,age);
                        bolt(m,sky,at.add(0,.10,0),.49*(.62+.38*stroke),21,501+j*29,stroke,true);
                    }
                    thunderImpact(m,at,d,3.4,since,x,j,0);
                    impactShards(m,at,3.4,since,x*.76,HOT,SMOKE,10);
                }
            }
            case 1 -> {
                // Thunderstep: grounded directional fork, living wake behind actual traveled body,
                // then one landed rupture. Departure=2, movement=3..10, arrival=11.
                if(a<0)return;
                Vec3 from=local(f,f.moveOrigin()),dest=local(f,f.moveTarget());
                if(f.moveMode()!=4&&a<3)from=o;
                double depart=goldReturn(a-2,6)*al,arrive=pulse(a,11,12)*al;
                if(a>=2&&depart>.03){
                    bolt(m,from.add(0,2.9,0),from.add(0,.12,0),.18,11,611,depart,true);
                    thunderImpact(m,from,d,3.7,a-2,depart*.84,19,1);
                }
                if(a>=3&&a<=11){
                    Vec3 now=v(0,.72,0),tail=now.lerp(from,.74);double wake=smoothPulse(a,7,4.1,5.1)*al;
                    if(wake>.025){
                        zeusWake(m,tail.add(0,.18,0),now,rotate(d,90),.39,9,661,wake*.97);
                        bolt(m,now,weapon,.115,5,663,wake*.79,false);
                        for(int k=-1;k<=1;k+=2){
                            Vec3 side=rotate(d,k*90);
                            zeusWake(m,tail.add(side.scale(.63)),now.add(side.scale(.42)),side,.21,5,671+k,wake*.83);
                        }
                        if(m.cloud)m.puff(tail.add(0,.35,0),.8,.32,0x685946,wake*.34,age*.07);
                    }
                }
                if(arrive>.025){
                    // The desired dash point can be clipped by real collision; impact always uses current
                    // body if destination is different. Never paint damage through a blocked wall.
                    Vec3 at=dest.lengthSqr()<250?dest:v(0,.05,0);
                    double stroke=goldReturn(a-11,7.2)*al;
                    if(stroke>.02)bolt(m,at.add(0,6.5,0),at.add(0,.10,0),.37,15,683,stroke,true);
                    thunderImpact(m,at,d,4.4,a-11,arrive,17,1);
                }
            }
            case 2 -> {
                // Storm Crown: five distinct conductors in actual sectors, not a shared halo.
                // Radius 4..29 and 25-degree half sector; fire=8+20*j. Dark un-fired nodes,
                // intense active node, warm spent nodes. The physical corridor is left open.
                double charge=a<0?warm:1,fa=a<0?warm:al;
                for(int j=0;j<5;j++){
                    double angle=j*72+24,orbital=Math.sin(age*.10+j*1.49)*5.;
                    Vec3 conductor=radial(o,d,angle+orbital,10*charge).add(0,3.4+.72*Math.sin(age*.092+j*1.9),0);
                    double since=a-(8+20*j),fire=smoothPulse(a,8+20*j,2.4,8.5)*al;
                    double dormant=(a>=0&&since>9)?.34:.60;
                    lightningPylon(m,conductor,(1.22+.71*fire)*charge,fa*(dormant+(1-dormant)*fire),age,j);
                    if(a<0){
                        if(j%2==0)bolt(m,weapon,conductor,.028,9,701+j*19,fa*.46,false);
                    }else if(fire>.06){
                        bolt(m,weapon,conductor,.061,11,731+j*9,fire*.61,false);
                    }
                    double x=pulse(since,0,14)*al;
                    if(x>.025){
                        Vec3 floor=radial(o,d,angle,10).add(0,.12,0);double stroke=goldReturn(since,6.7)*al;
                        if(stroke>.03){
                            bolt(m,conductor.add(0,7.0,0),conductor,.36,15,751+j*17,stroke,true);
                            // Three actual in-sector outward paths; no extra branches outside the sector
                            // on flanks. Distinct fan of grounded spokes rather than a generic blast.
                            for(int k=-1;k<=1;k++){
                                Vec3 land=radial(o,d,angle+k*21.5,28.4).add(0,.16,0);
                                bolt(m,conductor,land,k==0?.24:.13,12,781+j*23+k,stroke*(k==0?.94:.79),k==0);
                                Vec3 inner=radial(o,d,angle+k*19,4.2).add(0,.14,0);
                                bolt(m,conductor,inner,.065,8,799+j*8+k,stroke*.67,false);
                            }
                        }
                        thunderImpact(m,floor,rotate(d,angle),3.2,since,x*.67,j*17,2);
                        zeusPressureArc(m,o,rotate(d,angle),4.2,28.8,24.5,since,x*.78,1461+j,2);
                    }
                }
            }
            case 3 -> {
                // Heavenfall: dense dark moving storm shelf; seven staggered targets get
                // short branched return strokes at 10,22,...82, radius 4.2. Existing lock timing.
                Vec3 bank=o.lerp(q,.45).add(0,15.6,0);
                double shelf=a<0?warm:Math.min(1,al);
                if(a>=-f.windup()+4&&a<91)canopy(m,bank,8.5+5.0*warm,shelf*.85,age);
                if(a<0)return;
                int beat=(int)(a/12);double t=a-beat*12;
                if(beat<7&&t<10){
                    Vec3 sky=q.add(0,13.2,0);
                    double lock=smoothPulse(t,9.8,2.9,.25);
                    if(lock>.025){
                        Vec3 lean=rotate(d,beat*57).scale(1.7);
                        bolt(m,sky.add(lean),sky.add(0,-3.3,0),.052,8,811+beat*21,lock*.62*al,false);
                        // Trace the raised casting hand to the bank; keeps the airborne
                        // command and the remote strike visibly connected without extra bolts.
                        bolt(m,palm,sky.add(0,-2.3,0),.066,10,851+beat*11,lock*.65*al,false);
                    }
                }
                for(int j=0;j<7;j++){
                    Vec3 world=j<f.strikes().length?f.strikes()[j]:null;
                    if(world==null&&j==beat)world=f.target();if(world==null)continue;
                    double since=a-(10+j*12),x=pulse(since,0,11)*al;if(x<=.025)continue;
                    Vec3 at=local(f,world),sky=at.add(0,14.5,0);double stroke=goldReturn(since,7.0)*al;
                    if(stroke>.02){
                        Vec3 lean=rotate(d,j*137.5).scale(1.2);
                        bolt(m,sky.add(lean),at.add(0,.10,0),.39,18,881+j*31,stroke,true);
                        Vec3 junction=sky.add(lean).add(0,-.6,0);
                        // Existing secondary stroke now reads as an airborne
                        // palm-to-cloud release, not unrelated extra ground damage.
                        bolt(m,palm,junction,.12,8,911+j*19,stroke*.78,false);
                    }
                    thunderImpact(m,at,d,4.2,since,x*.91,31+j,3);
                    impactShards(m,at,4.2,since,x*.63,HOT,SMOKE,7);
                }
            }
            case 4 -> {
                // Olympian Judgment: enormous dark cloud canopy converging to one bright
                // return stroke. Impact center=18 radius 6.8. Three annuli 32,48,64 with
                // radius 16,26,36, width 8 and opposing 29-degree escape wedges.
                Vec3 center=h.add(0,.10,0),sky=h.add(0,26.5,0);
                double collapse=smoothPulse(a,17,11,10);
                canopy(m,sky,16.4*(.45+.55*warm)*(1-.23*collapse),.91*al,age);
                Vec3 knot=sky.add(0,-4.0-2.2*collapse,0);
                double gather=smoothPulse(a,16.7,9.5,1.1);
                if(gather>.03){
                    for(int j=0;j<5;j++){
                        Vec3 at=radial(sky,d,j*72+age*.34,9.4+2.5*Math.sin(j));
                        bolt(m,at,knot,.055+.047*gather,12,951+j*13,gather*.57,true);
                    }
                    bolt(m,weapon,knot,.079,18,977,gather*.65,true);
                }
                double x=pulse(a,18,17)*al;
                if(x>.02){
                    double stroke=goldReturn(a-18,10.0)*al;
                    if(stroke>.02)bolt(m,knot,center,.92*(.62+.38*stroke),27,991,stroke,true);
                    thunderImpact(m,center,d,6.8,a-18,x,81,4);
                    impactShards(m,center,6.8,a-18,x*.85,HOT,SMOKE,17);
                }
                for(int when:new int[]{32,48,64}){
                    double since=a-when,y=pulse(since,0,11)*al;if(y<=.025)continue;
                    double radius=(when-16)/48.0*30+6;
                    zeusPressureArc(m,center,rotate(d,90),radius-8,radius,60.9,since,y,1501+when,4);
                    zeusPressureArc(m,center,rotate(d,-90),radius-8,radius,60.9,since,y,1521+when,4);
                    // Jagged advancing ground shock arcs cover the actual annulus and stop
                    // at the two authentic escape wedges. No continuous white screen.
                    for(int j=0;j<12;j++){
                        double angle=j*30.0+15.0;
                        double gap=Math.min(Math.abs(norm(angle)),Math.abs(norm(angle-180)));if(gap<29)continue;
                        Vec3 from=radial(center,d,angle,radius-7.6).add(0,.13,0),
                             to=radial(center,d,angle,radius-.18).add(0,.1,0),
                             crest=from.lerp(to,.55).add(0,.55+1.2*pulse(since,0,5),0);
                        double arc=goldReturn(since,7.2)*al;
                        if(arc>.02){
                            bolt(m,from,crest,.16,4,1031+when*2+j,arc*.89,false);
                            bolt(m,crest,to,.13,4,1047+when*2+j,arc*.84,false);
                        }
                        if(m.cloud&&j%2==0)m.puff(crest,1.55,1.0,0x78634b,y*.36,angle*.05);
                    }
                }
            }
        }
    }
    // A return stroke's white core is intentionally <2 ticks. Gold/amber persists after it.
    // Clients interpolate only the synchronized age; this envelope never advances a server hit.
    static double goldReturn(double since,double decay){
        if(since<0||since>=decay)return 0;
        return since<=1.45?1:1-Frame.ease((since-1.45)/Math.max(.1,decay-1.45));
    }
    static double norm(double a){return (a%360+540)%360-180;}
    /** Native lightning layer: hot return stroke, yellow ionized leader
     * and soft corona. Unlike entity material triangles, position+color
     * lightning has no metal texture or dark diffuse shading. */
    static void bolt(Mesh m,Vec3 from,Vec3 to,double width,int steps,int seed,double alpha,boolean branches){
        if(m.cloud||alpha<.018||width<.002||from.distanceToSqr(to)<.0001)return;
        Vec3 diff=to.subtract(from),axis=diff.normalize(),u=axis.cross(Math.abs(axis.y)>.9?v(1,0,0):UP).normalize(),w=axis.cross(u);
        double length=diff.length(),deviation=Math.min(2.45,length*.15);int n=m.detail?steps:Math.max(6,steps*2/3);
        Vec3[] points=new Vec3[n+1];points[0]=from;points[n]=to;
        for(int i=1;i<n;i++){double t=i/(double)n,amp=Math.pow(Math.sin(PI*t),.57);
            points[i]=from.lerp(to,t).add(u.scale((rand(seed,i)-.5)*deviation*amp+
                Math.sin(t*5.4+seed*.21)*deviation*.20*amp)).add(w.scale((rand(seed+19,i)-.5)*deviation*.94*amp));}
        double r=Math.max(.013,width*.66);
        for(int i=1;i<=n;i++){
            double tt=i/(double)n,rr=r*(.46+.40*rand(seed+29,i)+.26*Math.sin(PI*tt)+.14*tt);
            electricSegment(m,points[i-1],points[i],rr,alpha,true);
            // Secondary narrow path is spatially offset, flickering around
            // the hot spine rather than surrounding it with an opaque shell.
            if(branches&&i%3==0&&width>.11){double theta=i*1.55+seed*.15;
                Vec3 off=u.scale(Math.sin(theta)*rr*2.2).add(w.scale(Math.cos(theta)*rr*2.2));
                Vec3 end=u.scale(Math.sin(theta+1.4)*rr*2.2).add(w.scale(Math.cos(theta+1.4)*rr*2.2));
                electricSegment(m,points[i-1].add(off),points[i].add(end),rr*.19,alpha*.49,false);}
        }
        if(branches)for(int i=2;i<n-1;i+=OlympianMiniBossQuality.density()>.83&&m.detail?3:OlympianMiniBossQuality.density()>.65?4:6){
            Vec3 p=points[i],side=u.scale(rand(seed*2,i)>.5?1:-1).add(w.scale(rand(seed+10,i)*1.4-.7)).normalize();
            double spread=Math.min(5.5,length*.29)*(.6+.65*rand(seed+1,i));Vec3 q=p.add(side.scale(spread*.37)).add(diff.scale(.045));
            Vec3 t=q.add(side.scale(spread*.44)).add(axis.scale(spread*.55)).add(w.scale(rand(seed*2,i+50)*.8));
            Vec3 tip=t.add(side.scale(spread*.40)).add(axis.scale(spread*.38));
            electricSegment(m,p,q,r*.42,alpha*.74,false);electricSegment(m,q,t,r*.29,alpha*.60,false);
            electricSegment(m,t,tip,r*.13,alpha*.49,false);
            if(m.detail&&i%2==0){Vec3 fork=q.add(w.scale(spread*.65)).add(axis.scale(spread*.22));electricSegment(m,q,fork,r*.12,alpha*.43,false);}
        }
    }
    // Camera-distance opacity/width adaptation for ZEUS lightning only.
    // A bolt can cross the player's exact first-person camera position.
    // Calculate the nearest point on its *local segment* (not distance to
    // the caster): a distant caster's near-player strike still stays readable.
    static double segmentCameraDistance(Vec3 eye,Vec3 a,Vec3 b){
        Vec3 d=b.subtract(a);double len=d.lengthSqr();
        if(len<.000001)return eye.distanceTo(a);
        double t=Math.clamp(eye.subtract(a).dot(d)/len,0,1);
        return eye.distanceTo(a.add(d.scale(t)));
    }
    static double zeusNear(double d){return Frame.ease((d-.8)/4.2);}

    static void electricSegment(Mesh m,Vec3 a,Vec3 b,double r,double alpha,boolean corona){
        if(m.cloud||r<.002||alpha<.018)return;
        Vec3 d=b.subtract(a);if(d.lengthSqr()<.000001)return;Vec3 unit=d.normalize();
        double distance=segmentCameraDistance(m.eye,a,b),far=zeusNear(distance);
        double intersect=Frame.ease((distance-.11)/.72),widthScale=.20+.80*far;
        double visibility=(.20+.80*far)*intersect;
        double hot=corona?Frame.ease((alpha-.57)/.43)*Frame.ease((r-.050)/.14):0;
        if(!m.electric){
            // Source-over pigment supplies real golden contrast even on a pale temple/sky.
            // Never create an additive white body; every path has amber edge, rich gold
            // midtone and a slim cream core only on a genuinely powerful return stroke.
            Vec3 mid=a.lerp(b,.5),side=unit.cross(m.eye.subtract(mid).normalize()).normalize();
            if(side.lengthSqr()<.001)side=unit.cross(Math.abs(unit.y)>.9?v(1,0,0):UP).normalize();
            double x=r*widthScale,opacity=alpha*visibility;
            if(opacity<.018||x<.001)return;
            Paint amber=new Paint(WHITE,0xa64d08,226,true),gold=new Paint(WHITE,0xffa313,246,true),
                  lemon=new Paint(WHITE,0xffd84a,246,true),cream=new Paint(WHITE,0xfff4c3,252,true);
            double inner=x*(.16+.10*hot),edge=x*1.21,midline=x*.72;
            // Mutually exclusive strips, rather than overlapping positive-additive layers.
            // Winding faces camera; no duplicated backside or glowing shell.
            for(int sign:new int[]{-1,1}){
                double k=sign;
                goldBand(m,a,b,side,k*edge,k*midline,amber.alpha(opacity*.90));
                goldBand(m,a,b,side,k*midline,k*inner,gold.alpha(opacity*.99));
            }
            goldBand(m,a,b,side,inner,-inner,lemon.alpha(opacity*.98));
            if(hot>.03){
                double nail=x*(.055+.065*hot);
                goldBand(m,a,b,side,nail,-nail,cream.alpha(opacity*hot));
            }
            return;
        }
        // Additive pass is only a delicate aura + short core glint; its total
        // luminance is bounded even in old NVIDIA/Intel blend implementations.
        if(visibility<.025||hot<.02&&!corona)return;
        Vec3 u=unit.cross(Math.abs(unit.y)>.92?v(1,0,0):UP).normalize(),w=unit.cross(u);
        for(int band=0;band<2;band++){
            if(band==0&&!corona||band==1&&hot<.035)continue;
            double size=r*(band==0?1.7:.145)*widthScale;
            float opacity=(float)(alpha*visibility*(band==0?.031+.037*hot:.18*hot));
            if(opacity<.012f)continue;
            float red=1,green=band==0?.35f:.80f,blue=band==0?.008f:.41f;
            Vec3 U=u.scale(size),W=w.scale(size);
            Vec3[] c={U.add(W),U.subtract(W),U.scale(-1).subtract(W),W.subtract(U)};
            for(int k=0;k<4;k++){Vec3 mb=c[k],mc=c[(k+1)%4];m.raw(a.add(mb),red,green,blue,opacity);m.raw(a.add(mc),red,green,blue,opacity);m.raw(b.add(mc),red,green,blue,opacity);m.raw(b.add(mb),red,green,blue,opacity);}
        }
    }
    static void goldBand(Mesh m,Vec3 a,Vec3 b,Vec3 side,double x,double y,Paint p){
        if(x==y)return;if(x<y){double t=x;x=y;y=t;}
        Vec3 outer=side.scale(x),inner=side.scale(y);
        m.quad(I,a.add(outer),b.add(outer),b.add(inner),a.add(inner),p,false);
    }

    static void thunderImpact(Mesh m,Vec3 o,Vec3 d,double radius,double time,double alpha,int seed){
        thunderImpact(m,o,d,radius,time,alpha,seed,0);
    }
    static void thunderImpact(Mesh m,Vec3 o,Vec3 d,double radius,double time,double alpha,int seed,int style){
        if(time<0||alpha<.025)return;
        double age=Math.max(0,time),rise=Frame.ease(age/3.0),spread=.68+.32*Frame.ease(age/4.0);
        double flash=goldReturn(age,5.4),residual=alpha*(1-Frame.ease(age/13.));
        if(m.cloud){
            for(int j=0;j<6;j++){
                double angle=j*60+seed*4;
                Vec3 p=radial(o,d,angle,radius*(.26+.64*spread)).add(0,.20+.48*rise,0);
                double q=zeusNear(m.eye.distanceTo(p)),dim=.25+.75*q;
                m.puff(p,(.74+radius*.19)*dim,(.34+radius*.10)*dim,0x74604a,residual*.46*(.24+.76*q),j*.51);
            }
            if(flash>.03){
                Vec3 p=o.add(0,.22+radius*.12*rise,0);double q=zeusNear(m.eye.distanceTo(p)),sz=.15+.85*q;
                m.puff(p,(.40+radius*.13)*sz,(.27+radius*.16)*sz,0xf9ab31,alpha*flash*.50*(.16+.84*q),0);
            }
            return;
        }
        // Impact styles deliberately use different pressure shapes and bank.
        // Sky/Heavenfall/Judgment cover true disk radii; Crown contact is only a
        // directional cosmetic node, the actual sector shown separately.
        if(style==2)zeusPressureArc(m,o,d,0,radius,75,age,residual,seed,2);
        else if(style==1){
            zeusPressureArc(m,o,d,0,radius,104,age,residual,seed,1);
            zeusPressureArc(m,o,rotate(d,180),0,radius,73,age,residual*.71,seed+6,1);
        }else zeusPressureArc(m,o,d,0,radius,180,age,residual,seed,style);
        // The actual hit's contact fragments/rays appear immediately, then give
        // way to the geometric wave (not a set of constantly glowing particles).
        int n=Math.max(4,(int)((m.detail?7:5)*OlympianMiniBossQuality.density()));
        for(int k=0;k<n;k++){
            double angle=k*360./n+seed*17;
            Vec3 at=radial(o,d,angle,radius*(.89+.10*rand(seed,k))).add(0,.11,0);
            if(flash>.025)bolt(m,o.add(0,.15,0),at,.077+radius*.012,5,seed+k*13,flash*alpha*.81,k%4==0);
            Vec3 shard=radial(o,d,angle+8,radius*.63*spread).add(0,.15+rise*(.75+1.8*rand(seed+30,k)),0);
            Matrix4f tr=rt(I,shard.x,shard.y,shard.z,k+age*.18,k*1.23,age*.17);
            double vis=zeusNear(m.eye.distanceTo(shard)),sz=.24+.76*vis;
            if(vis>.025)m.gem(tr,v(0,0,0),(.13+radius*.032)*sz,(.15+radius*.063)*sz,(.10+radius*.020)*sz,new Paint(IRON,0x795f43,218,true).alpha(residual*(.25+.75*vis)));
        }
        if(flash>.035)for(int j=0;j<3;j++){
            Vec3 from=radial(o,d,j*120+seed*7,radius*.09).add(0,.12,0),
                 top=radial(o,d,j*120+seed*7,radius*.23).add(0,.75+radius*.26,0);
            bolt(m,from,top,.11+radius*.020,5,seed+j*13,flash*alpha*.80,false);
        }
    }
    /**
     * A visible advancing pressure BANK, not a filled disc: dark amber base,
     * tapered rising front and molten narrow upper lip. Extent and safe wedges
     * are constrained by the caller's real collision radius / sector bounds.
     * Only three simple bands per sector, replacing the old residual bolt meshes.
     */
    static void zeusPressureArc(Mesh m,Vec3 center,Vec3 direction,double inner,double outer,double half,double age,double alpha,int seed,int style){
        if(m.electric||m.cloud||alpha<.025||outer<=inner||age<0||age>12)return;
        double span=outer-inner,u=Frame.ease(age/(style==4?6.6:5.4));
        double front=inner+span*(.34+.66*u);
        double back=Math.max(inner,front-Math.min(span*.32,1.15+span*.12));
        double flash=1-Frame.ease(age/12.0);
        double height=(.47+Math.min(1.70,span*.35))*(.69+.31*Math.sin(PI*cap((age+.9)/8.0)));
        if(style==1)height*=.66;else if(style==3)height*=.84;else if(style==4)height*=1.23;
        int n=Math.max(4,(int)((m.detail?16:11)*OlympianMiniBossQuality.density()*(half/180.)));
        Paint root=new Paint(WHITE,0x783b14,194,true),body=new Paint(WHITE,0xde861c,224,true),
              rim=new Paint(WHITE,0xf8bc42,228,true);
        for(int i=0;i<n;i++){
            double a=-half+2*half*i/n,b=-half+2*half*(i+1)/n;
            double h1=height*(.68+.32*rand(seed,i)),h2=height*(.68+.32*rand(seed,i+1));
            Vec3 p=radial(center,direction,a,back).add(0,.04,0),q=radial(center,direction,b,back).add(0,.04,0),
                 r=radial(center,direction,b,front).add(0,.055,0),t=radial(center,direction,a,front).add(0,.055,0),
                 cr1=radial(center,direction,a,back+(front-back)*.65).add(0,h1,0),
                 cr2=radial(center,direction,b,back+(front-back)*.65).add(0,h2,0);
            double visibility=.26+.74*zeusNear(m.eye.distanceTo(cr1.lerp(cr2,.5)));
            double f=alpha*flash*visibility;
            if(f<.024)continue;
            m.quad(I,p,q,cr2,cr1,root.alpha(f*.89),true);
            // Foreface is split into warm sloping pressure and a very small bright lip.
            Vec3 m1=cr1.lerp(t,.15),m2=cr2.lerp(r,.15);
            m.quad(I,m1,m2,r,t,body.alpha(f*.80),true);
            m.quad(I,cr1,cr2,m2,m1,rim.alpha(f*.93),true);
        }
    }
    static void authoredWindup(Mesh m,Frame f,Vec3 o,Vec3 q,Vec3 d,Vec3 home,Vec3 w,double c){
        double age=f.age(),r=.38+c*1.2;Vec3 weapon=tip(f),grip=weaponRoot(f),palm=freePalm(f);
        switch(f.kind()){
            case ZEUS -> {
                switch(f.attack()){
                    case 0 -> {
                        // A focused, compact lightning spear aimed through the weapon.
                        bolt(m,grip,weapon,.078+.080*c,7,1111,c*.91,false);
                        Vec3 point=weapon.add(0,.75+.65*c,0);
                        bolt(m,point,weapon,.078,5,1117,c*.77,false);
                    }
                    case 1 -> {
                        // Low directional charge along the moving body's actual feet and shaft.
                        bolt(m,grip,weapon,.085+.072*c,7,1121,c*.90,false);
                        for(int sign:new int[]{-1,1}){
                            Vec3 side=rotate(d,sign*90);
                            Vec3 foot=v(0,.18,0).add(side.scale(.46)),back=foot.add(d.scale(-1.4*c));
                            zeusWake(m,back,foot,side,.112,5,1129+sign,c*.84);
                        }
                    }
                    case 2 -> {
                        // Crown power lives in the five conductors; this one hand link is
                        // the control rather than duplicated circles or a full-body aura.
                        bolt(m,palm,weapon,.082+.050*c,6,1141,c*.90,false);
                    }
                    case 3 -> {
                        // Heavenfall directs electricity upwards into its moving storm shelf.
                        Vec3 sky=o.lerp(q,.45).add(0,11.8,0);
                        Vec3 point=sky.lerp(palm,.56).add(rotate(d,90).scale(.45));
                        bolt(m,palm,point,.074+.032*c,8,1151,c*.77,false);
                        if(c>.55)bolt(m,point,sky,.088,7,1159,(c-.55)*1.6,false);
                    }
                    case 4 -> {
                        // Ultimate has the quietest windup, then one much wider branch-free
                        // contact. Convergence from two dark cloud pockets, gold weapon edge.
                        Vec3 focus=weapon.add(0,1.9+c*1.3,0);
                        bolt(m,grip,weapon,.104+.055*c,7,1171,c*.91,false);
                        bolt(m,palm,weapon,.062+.040*c,5,1177,c*.73,false);
                        for(int sign:new int[]{-1,1}){
                            Vec3 at=focus.add(rotate(d,sign*90).scale(1.5+2.0*(1-c)));
                            bolt(m,at,focus,.078,6,1181+sign,c*.65,false);
                        }
                        if(c>.38)bolt(m,focus,weapon,.118,7,1189,c*.75,false);
                    }
                }
            }
            case POSEIDON -> { /* separate liquid pass */ }
            case HADES -> {
                Vec3 near=weapon.add(0,.16,0);
                for(int j=0;j<3;j++){double ang=j*120+age*4;Vec3 from=radial(o.add(0,.08,0),d,ang,.65+1.35*c).add(0,.18,0),
                    to=j==1?palm:near; soulTendril(m,from,to,.10+.10*c,c*.82,age+j*3);}
                soulTendril(m,grip,weapon,.11*c,c*.76,age+8);
                if(f.attack()==2||f.attack()==4)rift(m,o.add(d.scale(-2.1)),d,.90,3.45,c*.87,c*.66,age,81);
            }
        }
    }
    /** Thin soul-light filament on the native emissive position/color
     * layer, independent of ambient purple fog and untextured metal. Orange
     * Zeus and spectral Hades keep separate colors and silhouettes. */
    static void spectralSegment(Mesh m,Vec3 a,Vec3 b,double width,double alpha,boolean violet){
        if(!m.electric||width<.004||alpha<.02)return;
        Vec3 unit=b.subtract(a).normalize();if(a.distanceToSqr(b)<.000001)return;
        Vec3 u=unit.cross(Math.abs(unit.y)>.91?v(1,0,0):UP).normalize(),w=unit.cross(u);
        // Restrained two-layer edge, narrow mint core over a desaturated
        // emerald/lilac fringe. Unlike actual lightning, it uses smooth
        // authored curves and only small halos.
        for(int pass=0;pass<2;pass++){
            double r=width*(pass==0?1.9:.64);
            float red=violet?(pass==0?.63f:.88f):(pass==0?.16f:.62f);
            float green=violet?(pass==0?.27f:.55f):(pass==0?.78f:1f);
            float blue=violet?(pass==0?.77f:.98f):(pass==0?.52f:.82f);
            float opacity=(float)(alpha*(pass==0?.22:.86));
            Vec3 U=u.scale(r),W=w.scale(r);Vec3[] c={U.add(W),U.subtract(W),U.scale(-1).subtract(W),W.subtract(U)};
            for(int k=0;k<4;k++){Vec3 p=c[k],q=c[(k+1)%4];m.raw(a.add(p),red,green,blue,opacity);m.raw(a.add(q),red,green,blue,opacity);m.raw(b.add(q),red,green,blue,opacity);m.raw(b.add(p),red,green,blue,opacity);}
        }
    }
    static void soulTendril(Mesh m,Vec3 from,Vec3 to,double width,double alpha,double age){
        if(alpha<.02)return;
        Vec3 dir=flat(to.subtract(from)),side=rotate(dir,90),p=from,old=side.scale(width*.55);
        for(int i=1;i<=10;i++){double t=i/10.;Vec3 q=from.lerp(to,t).add(side.scale(.35*Math.sin(t*7+age*.2)*Math.sin(t*PI))).add(0,Math.sin(t*PI)*.77,0);
            double r=width*(1-.74*t),angle=t*3+age*.08;Vec3 w=side.scale(r*Math.cos(angle)).add(0,r*Math.sin(angle),0);
            if(m.cloud){if(i%3==0)m.puff(q,r*3.7+.11,r*2.2+.13,0x538e74,alpha*.45*(1-.42*t),t*PI);}
            else if(m.electric){spectralSegment(m,p.add(old.scale(.37)),q.add(w.scale(.37)),.022+r*.12,alpha*.78,false);
                if(i%3==0)spectralSegment(m,p,p.add(side.scale(.13)).add(0,.19,0),.018+r*.07,alpha*.53,true);}
            else{
                // Thin, tapered, torn silken wisps rather than green hoses.
                m.quad(I,p.subtract(old),p.add(old),q.add(w),q.subtract(w),EMERALD.alpha(alpha*.64),true);
                m.shaft(I,p.add(old.scale(.37)),q.add(w.scale(.37)),r*.093,r*.052,SOUL.alpha(alpha*.88),4);
                if(i%3==0)m.shaft(I,p,p.add(side.scale(.13)).add(0,.19,0),r*.078,.002,INFERNO.alpha(alpha*.68),4);
            }
            p=q;old=w;
        }
    }
    /** Five living thunder conductors, not gems: a forked central leader
     * and orbiting charged split arms. Each one flickers and twists with the
     * same conductor index; its gameplay position and sector are unchanged. */

    static void lightningPylon(Mesh m,Vec3 p,double r,double f,double age,int k){
        if(m.cloud||r<.03||f<.01)return;
        Vec3 d=rotate(v(0,0,1),age*4.4+k*71),side=rotate(d,90);
        Vec3 high=p.add(0,r*1.0,0),middle=p.add(side.scale(r*.19)),low=p.add(0,-r*.95,0);
        Vec3 bend=p.add(side.scale(-r*.27)).add(0,-r*.17,0);
        bolt(m,high,middle,.19*r,5,1211+k*21,f,false);
        bolt(m,middle,bend,.22*r,4,1231+k*11,f,false);
        bolt(m,bend,low,.145*r,5,1251+k*17,f,false);
        if(f>.35)for(int j=0;j<2;j++){
            Vec3 axis=rotate(d,j*180+age*2.5),tip=p.add(axis.scale(r*.66)).add(0,r*.57,0),
                 at=p.add(axis.scale(r*.37)).add(0,r*.21,0);
            bolt(m,tip,at,.061*r,4,1261+k*27+j*17,f*.79,false);
            bolt(m,at,middle,.052*r,4,1281+k*19+j*7,f*.79,false);
        }
        // One short moving slanted arc; no fixed decorative ring.
        double phase=age*4.5+k*160;Vec3 prev=radial(p,d,phase,r*.50).add(0,-r*.20,0);
        for(int j=1;j<=5;j++){
            double angle=phase+j*33;
            Vec3 next=radial(p,d,angle,r*(.57+.06*Math.sin(j+k))).add(0,r*(-.20+j*.103),0);
            electricSegment(m,prev,next,.041*r,f*.63,false);prev=next;
        }
    }
    record Vapor(Vec3 p,double rx,double ry,int color,double alpha,double angle){}
    static void canopy(Mesh m,Vec3 p,double radius,double alpha,double age){
        if(radius<.05||alpha<.015)return;
        if(m.electric){
            // Branches buried in the moving clouds illuminate their cavities.
            // Different layers and seeded routes are not a flat horizontal ring.
            for(int k=0;k<3;k++){double a=k*2.094+age*.05;
                Vec3 u=p.add(Math.cos(a)*radius*.68,-radius*.10,Math.sin(a)*radius*.68),w=p.add(Math.cos(a+.73)*radius*.33,-radius*.23,Math.sin(a+.73)*radius*.63);
                bolt(m,u,w,.033+radius*.009,8,17+k*19+(int)age/4,alpha*(.30+.20*Math.sin(age*.31+k)),false);}
            return;
        }
        if(!m.cloud)return;
        // Three independent stratified billow clusters. Soft alpha masks
        // make a true volume in depth, not visually solid spherical rocks.
        java.util.ArrayList<Vapor> cloud=new java.util.ArrayList<>();
        int count=Math.max(9,(int)((m.detail?18:12)*OlympianMiniBossQuality.density()));
        for(int layer=0;layer<3;layer++)for(int j=0;j<count;j++){
            double t=j*2.399963+layer*.77+age*.014*(layer==1?-1:1);
            double dist=radius*(.16+.82*Math.sqrt(rand(j+layer*17,31)));
            Vec3 q=p.add(Math.cos(t)*dist,(layer-1)*radius*.17+radius*.11*Math.sin(j*1.7+age*.045),Math.sin(t)*dist);
            double size=radius*(.22+.18*rand(j+22,layer+39));
            int color=layer==0?0x302c39:layer==1?0x3d3947:0x655c68;
            double fade=layer==0?.59:layer==1?.62:.35;
            cloud.add(new Vapor(q,size*(1.08+.24*rand(j,14)),size*(.52+.17*rand(j,15)),color,alpha*fade,t*.46));
        }
        // Per-cloud depth ordering is independent of entity yaw/animation.
        cloud.sort((x,y)->Double.compare(y.p.distanceToSqr(m.eye),x.p.distanceToSqr(m.eye)));
        for(var c:cloud)m.puff(c.p,c.rx,c.ry,c.color,c.alpha,c.angle);
        for(int j=0;j<4;j++){double a=j*1.57+age*.032;Vec3 q=p.add(Math.cos(a)*radius*.36,-radius*.24,Math.sin(a)*radius*.36);
            m.puff(q,radius*.30,radius*.16,0x9b6933,alpha*.12*(.5+.5*Math.sin(age*.31+j)),a);}
    }
    static void impactShards(Mesh m,Vec3 at,double radius,double time,double alpha,Paint lit,Paint stone,int count){
        if(alpha<.01)return;for(int j=0;j<(m.detail?count:count/2);j++){
            double s=Math.max(0,time),theta=j*137.5;Vec3 p=radial(at,v(0,0,1),theta,(.35+.65*rand(j,19))*radius*Math.min(1,s/8.))
                .add(0,.15+(s*.35-s*s*.021)*(.35+.7*rand(j,22)),0);
            Matrix4f t=rt(I,p.x,p.y,p.z,j+s*.12,j*1.8,s*.08+j);double size=.08+.19*rand(j,36),opacity=alpha;
            if(lit==HOT){double near=zeusNear(m.eye.distanceTo(p));size*=.23+.77*near;opacity*=.18+.82*near;if(near<.018)continue;}
            m.gem(t,v(0,0,0),size,size*1.5,size*.7,stone.alpha(opacity));m.shaft(t,v(0,0,0),v(0,size*2,0),size*.23,.002,lit.alpha(opacity),4);
        }
    }

    static void poseidon(Mesh m,Frame f,Vec3 o,Vec3 q,Vec3 d,Vec3 h,Vec3 source,double a,double warm,double al){
        if(a<0||m.electric)return;
        double factor=f.waterScale();
        if(f.attack()==0&&a>=2&&a<=32){
            double front=Math.min(14*factor,Math.max(0,a-2)*.55*factor);
            double half=(4+front*.25)*factor,pressure=smoothPulse(a,7,5,25)*al;
            Vec3 at=o.add(d.scale(front));
            if(!m.cloud&&a<9)impactShards(m,at,Math.min(half,3.6),a-2,pressure*.46,FOAM,DEEP,6);
        }else if(f.attack()==2){
            for(int beat=0;beat<3;beat++){int when=4+beat*12;double x=pulse(a,when,14)*al;if(x<=0)continue;
                double outer=beat*7+9,inner=beat*7;double radius=outer-(outer-inner)*.38*Frame.ease((a-when)/7.);
                int count=Math.max(9,(int)(18*OlympianMiniBossQuality.density()));
                for(int k=0;k<count;k++){
                    double angle=k*360./count+12;if(Math.min(Math.abs(norm(angle)),Math.abs(norm(angle-180)))<18)continue;
                    Vec3 p=radial(o,d,angle,radius).add(0,.10,0);
                    if(m.cloud){m.puff(p.add(0,.40+.7*x,0),1.1+radius*.025,.48+.48*x,0x85887a,x*.47,angle*.05);continue;}
                    impactShards(m,p,2.3,a-when,x,FOAM,SMOKE,4);
                    groundFissure(m,p,rotate(d,angle),Math.min(4.0,outer-inner+1),x,f.age(),k);
                }
            }
        }
    }
    static void drawWater(PoseStack.Pose pose,VertexConsumer out,Frame f,Vec3 eye,boolean fine){
        WaterMesh m=new WaterMesh(pose,out,eye,fine,f.age(),f.position());
        double age=f.age();Vec3 weapon=tip(f),grip=weaponRoot(f),palm=freePalm(f);
        if(f.intro()>0||f.death()>0){
            double p=f.intro()>0?1-f.intro()/(double)Math.max(1,f.introDuration()):cap(f.death()/20.);
            double collect=Frame.ease(p/.32),x=smoothPulse(p,.46,.24,.41);
            Vec3 center=v(0,.08,0);
            for(int k=0;k<3;k++){
                Vec3 d=rotate(v(0,0,1),k*120+age*.55),from=radial(center,d,0,3.1);
                m.stream(from,weapon,1.1*collect,x*.82,k);
                if(p>.40)m.pressureFront(center,d,.3+3.1*Frame.ease((p-.40)/.32),2.7,2.4*x,x*.9,0,false);
            }
        }
        if(!f.casting()||f.attack()<0){
            if(f.moveMode()==8){
                // Melee uses the server's synchronized locked movement aim,
                // not the previous cast direction. Actual damage at tick 11,
                // ±54 degrees, reach 4.7. Wrist-connected thrust / sweep.
                double t=f.moveTick();Vec3 d=flat(f.moveTarget().subtract(f.moveOrigin()));
                double charge=smoothPulse(t,9,5,3),x=smoothPulse(t,11,1.25,4.3);
                if(charge>.025)m.stream(grip,weapon,.36,charge*.82,14);
                if(x>.025){
                    Vec3 foot=v(0,.025,0);double radius=4.7;Vec3 end=foot.add(d.scale(3.7)).add(0,1.05,0);
                    m.command(grip,weapon,end,.46,x*.92,15);
                    m.flood(foot,d,0,radius,-54,54,.22,x*.72,14);
                    m.radialFront(foot,d,2.85,radius,-54,54,1.65,x*.96,17);
                }
            }
            return;
        }
        Vec3 o=local(f,f.origin()),q=local(f,f.target()),d=flat(f.direction()),h=local(f,f.home());
        Vec3 source=f.wet()?local(f,f.source()):o;double factor=f.waterScale(),a=f.activeAge(),warm=f.charge(),alpha=a<f.active()?1:pulse(a,f.active(),14);
        if(a<0&&warm>.04){
            // Water lifts out of the actual sampled reservoir and reaches the
            // posed trident/palm. Long routes use traveling liquid packets.
            Vec3 target=f.attack()==1?q:weapon;
            if(f.wet()&&source.distanceToSqr(target)<2000)m.stream(source,target,(.42+warm*.87)*factor,warm*.92,1);
            else m.stream(grip,weapon,.43*factor,warm*.83,1);
            Vec3 side=rotate(d,90);
            if(f.attack()==0||f.attack()==3||f.attack()==4){
                m.stream(palm.add(side.scale(.65*warm)),weapon,.31+.43*warm,warm*.84,8);
            }
        }
        switch(f.attack()){
            case 0 -> {
                // The actual server front moves every tick at .55 blocks/tick
                // (wet scaled); the high-pressure spear-shaped crest and its
                // turbulent wake travel with it, not two unrelated pulses.
                if(a<0){if(warm>.22)m.crest(weapon.add(d.scale(.30)),d,.5+warm,-55,55,.65*warm*factor,warm*.72,4);return;}
                if(a>=2&&a<=37){
                    double t=Math.min(26,Math.max(0,a-2)),front=Math.min(14*factor,t*.55*factor);
                    double end=a>28?pulse(a,28,9):1;var band=com.everterra.next.boss.PoseidonWaterShape.linearBand(0,a,factor);
                    double back=band.back(),half=band.half(),height=band.height();
                    m.sweptFront(o,d,back,band.lead(),half,height,end*alpha,0,0,true,11);
                    if(a<=13)m.command(grip,weapon,o.add(d.scale(front)).add(0,.70+height*.33,0),.75*factor,pulse(a,2,12)*alpha,11);
                    if(a>7)m.wash(o,d,Math.max(0,front-4.1*factor),back,half*.92,end*.35*alpha,0,0,19);
                }
            }
            case 1 -> {
                // Server pull is centered at attackTarget (actual player
                // snapshot), not a remotely sampled reservoir. The source
                // water remains physically connected through traveling packets.
                double grow=a<0?warm:1;if(grow<.035)return;
                double r=14*factor*grow;
                m.whirlpool(q.add(0,.06,0),r,6.9*factor*grow,alpha*grow);
                if(f.wet()&&source.distanceToSqr(q)>1)m.stream(source,q.add(0,1.15,0),1.18*factor,.72*alpha*grow,6);
                double x=0,guide=smoothPulse(a,0,2,8);for(int when:new int[]{20,45,70,95}){
                    x=Math.max(x,pulse(a,when,11));guide=Math.max(guide,smoothPulse(a,when,2,8));}
                // Short control-current stays on the posed trident and terminates
                // at the real vortex center; no additional force or broad AOE.
                if(guide>.025)m.command(grip,weapon,q.add(0,.24,0),(.30+.32*guide)*factor,alpha*guide*.97,6);
                if(x>0){
                    // The 4.5-block damaging core is a downward implosion, not a jet.
                    m.flood(q,d,0,4.5*factor,0,360,.38*factor,x*.83,17);
                    m.rollingSpiral(q,d,4.5*factor,.84*factor,x*.76,age*.23);
                }
            }
            case 2 -> {
                if(a<0){if(warm>.6)m.stream(weapon,o.add(d.scale(.8)).add(0,.15,0),.41*factor,warm*.75,4);return;}
                // A visible trident strike feeds the actual Earth-Shaker origin
                // at each authored beat, then collapses into the ground ring.
                for(int beat=0;beat<3;beat++){int when=4+12*beat;double knock=smoothPulse(a,when,1.0,7.0)*alpha;
                    if(knock>.025)m.command(grip,weapon,o.add(d.scale(.42)).add(0,.12,0),.62*factor*knock,knock*.96,41+beat);
                    double x=pulse(a,when,14)*alpha;if(x<=0)continue;
                    double inner=beat*7,outer=inner+9,radius=outer-(outer-inner)*.38*Frame.ease((a-when)/7.);
                    int count=Math.max(7,(int)(12*OlympianMiniBossQuality.density()));
                    for(int k=0;k<count;k++){double angle=k*360./count+15;if(Math.min(Math.abs(norm(angle)),Math.abs(norm(angle-180)))<25)continue;
                        Vec3 p=radial(o,d,angle,Math.min(radius,outer-1.8*factor));
                        if(f.wet())m.geyser(p,rotate(d,angle),(3.1+2.4*rand(k,beat))*factor,x,k+beat*15);
                    }
                    if(f.wet()){
                        // A broad saturated annular footprint shows the entire actual ring.
                        m.flood(o,d,Math.max(3,inner),outer,18,162,.43*factor,x*.90,beat);
                        m.flood(o,d,Math.max(3,inner),outer,198,342,.43*factor,x*.90,beat+8);
                        if(inner<3)m.flood(o,d,inner,Math.min(3,outer),0,360,.40*factor,x*.84,beat+16);
                        m.radialFront(o,d,Math.max(inner,radius-2.2),Math.min(outer,radius+1.4),18,162,2.25*factor,x*.83,beat);
                        m.radialFront(o,d,Math.max(inner,radius-2.2),Math.min(outer,radius+1.4),198,342,2.25*factor,x*.83,beat+8);
                    }else m.geyser(o.add(d.scale(radius)),d,1.5*factor,x*.38,beat);
                }
            }
            case 3 -> {
                double half=16*factor,notch=3.8*factor;
                if(a<0){
                    // An irregular bank swells from the actual trident to
                    // the launch edge, then rolls with the moving front.
                    if(warm>.20){m.sweptFront(o,d,-1.3,1.3,half,4.2*factor*warm,warm*.67,notch,2.4*factor,false,33);
                        m.command(grip,weapon,o.add(d.scale(.15)).add(0,1.2,0),.80*factor,warm*.87,33);}
                    return;
                }
                if(a>=8&&a<=70){
                    double t=Math.min(54, Math.max(0,a-8)),front=t*.43*factor,fin=a>62?pulse(a,62,8):1;
                    var band=com.everterra.next.boss.PoseidonWaterShape.linearBand(3,a,factor);double back=band.back();
                    m.sweptFront(o,d,back,band.lead(),band.half(),band.height(),alpha*fin,band.gap(),band.gapHalf(),false,33);
                    double drive=0;for(int beat:new int[]{8,20,32,44,56,62})drive=Math.max(drive,smoothPulse(a,beat,1,6));
                    // Narrow driving current reaches the rear quarter of the
                    // actual moving crest; it never bridges its escape notch.
                    if(drive>.025){double lane=-Math.min(2.4*factor,band.half()*.35);
                        Vec3 heel=o.add(d.scale(Math.max(back,band.lead()-2.0*factor))).add(rotate(d,90).scale(lane)).add(0,.32+.16*band.height(),0);
                        m.command(grip,weapon,heel,.50*factor,drive*alpha*.91,33);}
                    if(a>18)m.wash(o,d,Math.max(0,front-5.8*factor),back,half,alpha*fin*.38,notch,2.4*factor,39);
                }
            }
            case 4 -> {
                if(a<0){if(f.wet())m.stream(source,h.add(0,3.8*warm,0),1.28*factor,warm*.84,16);return;}
                for(int beat=0;beat<5;beat++){
                    int when=12+beat*26;double dt=a-when;if(dt<-7||dt>25)continue;Vec3 axis=rotate(d,beat*31);
                    var band=com.everterra.next.boss.PoseidonWaterShape.worldFloodBand(dt,factor);
                    double back=band.back(),front=band.front(),height=band.height();
                    if(dt<0){double swell=Frame.ease((dt+7)/7.);m.flood(h,axis,0,front,0,360,.17*factor,swell*.46,beat);m.command(grip,weapon,h.add(0,1.0*swell,0),.70*factor,swell*.78,beat+20);continue;}
                    // The damaging crest travels outward every tick. Residual
                    // water is shallow and visibly calmer, never a hidden hitbox.
                    double fade=dt>22?pulse(dt,22,3):1,op=alpha*fade;
                    // Only a short trident-guidance current at the radial
                    // release: the closed shared profile below is unchanged.
                    double command=smoothPulse(dt,0,1.0,7.0);
                    if(command>.025)m.command(grip,weapon,h.add(0,.22,0),.64*factor,command*alpha*.97,beat+20);
                    if(dt<=22){
                        if(back<3)m.radialFront(h,axis,back,Math.min(3,front),0,360,height,op,beat+10);
                        if(front>3){m.radialFront(h,axis,Math.max(3,back),front,36,144,height,op,beat);m.radialFront(h,axis,Math.max(3,back),front,216,324,height,op,beat+5);}
                    }
                    double washEnd=dt>22?front:back,washStart=Math.max(0,washEnd-9.5*factor);
                    if(washEnd>washStart+.05){
                        if(washStart<3)m.flood(h,axis,washStart,Math.min(3,washEnd),0,360,.20*factor,op*.57,beat+10);
                        if(washEnd>3){m.flood(h,axis,Math.max(3,washStart),washEnd,36,144,.28*factor,op*.63,beat);m.flood(h,axis,Math.max(3,washStart),washEnd,216,324,.28*factor,op*.63,beat+5);}
                    }
                }
                if(f.wet()&&a<109)m.stream(source,h.add(0,2.9,0),1.2*factor,alpha*.59,6);
            }
        }
    }
    /** Contiguous, deformed volumes bound to the server's swept footprints.
     * The crest has a closed curled cross-section with a folded lip, variable
     * flow thickness, real side faces and a shallow, non-damaging residual wash.
     * Whirlpool is a continuous concave vortex surface, never a stack of bands. */
    private static final class WaterMesh{
        final PoseStack.Pose pose;final VertexConsumer out;final Vec3 eye,worldOrigin;final boolean fine;final double age;
        WaterMesh(PoseStack.Pose p,VertexConsumer o,Vec3 eye,boolean fine,double age,Vec3 worldOrigin){this.pose=p;this.out=o;this.eye=eye;this.fine=fine;this.age=age;this.worldOrigin=worldOrigin;}
        void vert(Vec3 p,Vec3 n,float u,float w,int rgba){out.addVertex(pose,(float)p.x,(float)p.y,(float)p.z).setColor(rgba).setUv(u,w).setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).setLight(net.minecraft.util.LightCoordsUtil.FULL_BRIGHT).setNormal(pose,(float)n.x,(float)n.y,(float)n.z);}
        double fract(double a){return a-Math.floor(a);}
        double triangleDistance(Vec3 point,Vec3 a,Vec3 b,Vec3 c){
            Vec3 ab=b.subtract(a),ac=c.subtract(a),ap=point.subtract(a);
            double aa=ab.dot(ab),bb=ab.dot(ac),cc=ac.dot(ac),ad=ab.dot(ap),cd=ac.dot(ap),det=aa*cc-bb*bb;
            if(det>1e-8){double v=(cc*ad-bb*cd)/det,w=(aa*cd-bb*ad)/det;if(v>=0&&w>=0&&v+w<=1)return point.distanceTo(a.add(ab.scale(v)).add(ac.scale(w)));}
            return Math.min(segmentCameraDistance(point,a,b),Math.min(segmentCameraDistance(point,b,c),segmentCameraDistance(point,c,a)));
        }
        double waterDistance(Vec3 a,Vec3 b,Vec3 c,Vec3 d){return Math.min(triangleDistance(eye,a,b,c),triangleDistance(eye,a,c,d));}
        double waterFar(double d){return Frame.ease((d-.65)/4.4);}
        int mix(int a,int b,double t){t=cap(t);return (int)((a>>16&255)*(1-t)+(b>>16&255)*t)<<16|(int)((a>>8&255)*(1-t)+(b>>8&255)*t)<<8|(int)((a&255)*(1-t)+(b&255)*t);}
        void face(Vec3 a,Vec3 b,Vec3 c,Vec3 d,int tile,int color,double alpha,double u,double w){
            if(alpha<.012)return;Vec3 n=b.subtract(a).cross(c.subtract(a)).normalize();if(n.lengthSqr()<.00001)n=c.subtract(a).cross(d.subtract(a)).normalize();if(n.lengthSqr()<.00001)return;
            // True saturated bodies in the distance. Near the camera only,
            // fade vertical mass, not its shallow foot or warning footprint.
            double near=waterFar(waterDistance(a,b,c,d));double top=Math.max(Math.max(a.y,b.y),Math.max(c.y,d.y));
            double footing=1-Frame.ease((top-eye.y+.72)/.70),floor=tile>=2?.43:.12+.36*footing;
            alpha*=floor+(1-floor)*near;if(alpha<.012)return;
            double light=tile>=2?.99:.60+.40*Math.abs(n.dot(v(.36,.82,.44)));
            int r=(int)((color>>16&255)*light),g=(int)((color>>8&255)*light),b1=(int)((color&255)*light);
            int rgba=(int)Math.clamp(alpha*255,0,255)<<24|r<<16|g<<8|b1;
            // All four verts follow the same continuous moving flow, without
            // sampling outside their atlas tile. Geometry supplies the depth.
            float U=(float)(tile%2*.5+.014+.19*fract(u)),W=(float)(tile/2*.5+.014+.19*fract(w)),du=.245f,dw=.245f;
            vert(a,n,U,W,rgba);vert(b,n,U+du,W,rgba);vert(c,n,U+du,W+dw,rgba);vert(d,n,U,W+dw,rgba);
            // Entity translucent emissive uses a no-cull pipeline; one quad,
            // no duplicate back face that doubles alpha and makes glass slabs.
        }
        Vec3 normalAt(Vec3[][] grid,int i,int j){
            int im=grid.length-1,jm=grid[i].length-1;
            boolean wrapI=grid[0][j].distanceToSqr(grid[im][j])<1e-7,
                    wrapJ=grid[i][0].distanceToSqr(grid[i][jm])<1e-7;
            int a0=i==0&&wrapI?im-1:Math.max(0,i-1),a1=i==im&&wrapI?1:Math.min(im,i+1);
            int b0=j==0&&wrapJ?jm-1:Math.max(0,j-1),b1=j==jm&&wrapJ?1:Math.min(jm,j+1);
            Vec3 n=grid[a1][j].subtract(grid[a0][j]).cross(grid[i][b1].subtract(grid[i][b0])).normalize();
            return n.lengthSqr()<.001?UP:n;
        }
        Vec3[][] normals(Vec3[][] grid){
            Vec3[][] n=new Vec3[grid.length][grid[0].length];
            for(int i=0;i<n.length;i++)for(int j=0;j<n[i].length;j++)n[i][j]=normalAt(grid,i,j);
            return n;
        }
        double froth(Vec3 p,double crest,int seed){
            Vec3 q=p.add(worldOrigin);
            // Continuous long curled foam tongues, ripped by traveling
            // surface ripples. No additional particles or hazard displacement.
            double bend=.94*Math.sin(q.z*.27-age*.11+seed*.37);
            double band=.55+.31*Math.sin(q.x*.32+q.z*.47+q.y*1.28-age*.28+seed+bend)
                +.14*Math.sin(q.x*.85-q.z*.78+q.y*2.01-age*.41);
            // Broad linked foam streaks break at coherent low-pressure gaps.
            return cap(crest*Frame.ease((band-.15)/.67));
        }
        void smoothVertex(Vec3 p,Vec3 n,int color,double alpha,double foam,boolean white){
            Vec3 q=p.add(worldOrigin),vdir=eye.subtract(p).normalize();
            double signed=n.dot(vdir),fresnel=Math.pow(1-Math.abs(signed),1.62),glint=Math.abs(n.dot(v(.36,.82,.44)));
            double veins=.5+.5*Math.sin(q.x*.39+q.z*.27+q.y*1.78-age*.33+.80*Math.sin(q.z*.39-age*.17));
            double brightness=.78+.23*glint+.12*fresnel;
            // One coherent water skin, whitecap mixed into each shared vertex.
            // Back-facing water remains visible, but not as a second dark pane.
            int wet=mix(color,0xb8f6ed,.25*fresnel+.11*veins);
            wet=mix(wet,0xf7fffb,Math.pow(foam,.74)*.94);
            double near=waterFar(eye.distanceTo(p)),footing=1-Frame.ease((p.y-eye.y+.72)/.70),floor=.22+.38*footing;
            double front=.39+.61*Frame.ease((signed+.04)/.54);
            double skin=(.62+.19*fresnel+.15*foam+.04*veins)*front;
            double opacity=alpha*(floor+(1-floor)*near)*skin;
            int rr=Math.min(255,(int)((wet>>16&255)*brightness)),gg=Math.min(255,(int)((wet>>8&255)*brightness)),bb=Math.min(255,(int)((wet&255)*brightness));
            // Brighter water quadrant, UVs continuous for identical world
            // positions. No per-cell atlas patch or stripe reset.
            float u=(float)(.52+.455*(.5+.5*Math.sin(q.x*.17+q.z*.105+q.y*.11-age*.060))),
                  w=(float)(.022+.452*(.5+.5*Math.sin(q.z*.16-q.x*.09+q.y*.20+age*.065)));
            vert(p,n,u,w,(int)Math.clamp(opacity*255,0,255)<<24|rr<<16|gg<<8|bb);
        }
        void surfaceGrid(Vec3[][] g,Vec3[][] n,int[][] material,double[][] crest,double alpha,int seed){
            if(alpha<.02)return;
            // Welded values per grid vertex. Previously each quad received one
            // color, producing a joined-panel checker at every shared corner.
            double[][] foam=new double[g.length][g[0].length];
            for(int i=0;i<g.length;i++)for(int j=0;j<g[i].length;j++)foam[i][j]=froth(g[i][j],crest[i][j],seed);
            for(int i=0;i<g.length-1;i++)for(int j=0;j<g[i].length-1;j++){
                surfaceVertex(g,n,material,foam,i,j,alpha);surfaceVertex(g,n,material,foam,i+1,j,alpha);
                surfaceVertex(g,n,material,foam,i+1,j+1,alpha);surfaceVertex(g,n,material,foam,i,j+1,alpha);
            }
        }
        void surfaceVertex(Vec3[][] g,Vec3[][] n,int[][] material,double[][] foam,int i,int j,double alpha){
            smoothVertex(g[i][j],n[i][j],material[i][j],alpha,foam[i][j],false);
        }
        void fluid(Vec3 a,Vec3 b,Vec3 c,Vec3 d,int color,double opacity,double seed){face(a,b,c,d,0,color,Math.min(1,opacity),seed*.051-age*.027,age*.031+seed*.137);}
        void foam(Vec3 a,Vec3 b,Vec3 c,Vec3 d,double alpha,double seed){face(a,b,c,d,2,0xeafff8,Math.min(1,alpha),seed*.15,age*.049+seed*.11);}
        void vapor(Vec3 p,double radius,double alpha,int seed,boolean mist){
            if(alpha<.035||radius<.025)return;double near=waterFar(eye.distanceTo(p));radius*=.48+.52*near;alpha*=.52+.48*near;
            Vec3 normal=eye.subtract(p).normalize(),u=normal.cross(UP).normalize();if(u.lengthSqr()<.001)u=v(1,0,0);
            Vec3 va=normal.cross(u).normalize();double a=seed*2.39+age*.028,cc=Math.cos(a),ss=Math.sin(a);
            Vec3 x=u.scale(cc).add(va.scale(ss)).scale(radius),y=va.scale(cc).subtract(u.scale(ss)).scale(radius*(.47+.24*rand(seed,17)));
            int rgba=(int)Math.clamp(alpha*255,0,255)<<24|(mist?0xbbe1dd:0xeafff9);float a0=.51f,a1=.99f;
            vert(p.subtract(x).subtract(y),normal,a0,.99f,rgba);vert(p.add(x).subtract(y),normal,a1,.99f,rgba);
            vert(p.add(x).add(y),normal,a1,.51f,rgba);vert(p.subtract(x).add(y),normal,a0,.51f,rgba);
        }
        void foamPuff(Vec3 p,double radius,double alpha,int seed){vapor(p,radius,alpha,seed,false);}
        void mist(Vec3 p,double radius,double alpha,int seed){vapor(p,radius,alpha*.42,seed,true);}
        Vec3 liquidPath(Vec3 a,Vec3 b,double t,double width,int seed){
            double length=a.distanceTo(b);Vec3 dir=flat(b.subtract(a)),side=rotate(dir,90);double arch=Math.sin(PI*t);
            return a.lerp(b,t).add(side.scale(arch*(Math.sin(t*4.7+seed*.32)*Math.min(3.8,length*.13)+.24*width*Math.sin(age*.17+t*10.2))))
                    .add(0,arch*(.30+Math.min(4.7,length*.16)),0);
        }
        /** Closed, turbulent stream anchored to the real weapon tip. */
        void stream(Vec3 a,Vec3 b,double width,double alpha,int seed){
            if(alpha<.025||width<.04||a.distanceToSqr(b)<.05)return;
            double length=a.distanceTo(b);int steps=Math.max(5,Math.min(fine?22:15,(int)(length*.8)+5));
            Vec3[] points=new Vec3[steps+1];double[] radii=new double[steps+1];
            for(int j=0;j<=steps;j++){double t=j/(double)steps;points[j]=liquidPath(a,b,t,width,seed);
                double swell=Math.pow(Math.sin(PI*t),.52);double surge=.83+.17*Math.sin(t*29-age*.45+seed)+.09*Math.sin(t*53-age*.73+seed);
                radii[j]=Math.max(.025,width*(.12+.82*swell)*surge);}
            tube(points,radii,alpha,seed);if(length>1.5){foamPuff(a.add(0,.09,0),width*.64,alpha*.63,seed+4);mist(b,width*.54,alpha*.85,seed+9);}
        }
        void command(Vec3 grip,Vec3 tip,Vec3 target,double width,double alpha,int seed){
            if(alpha<.025||width<.04||tip.distanceToSqr(target)<.025)return;
            double length=tip.distanceTo(target);int steps=Math.max(5,Math.min(fine?22:15,(int)(length*.8)+5));
            Vec3 direction=tip.subtract(grip).normalize();
            if(direction.lengthSqr()<.001)direction=target.subtract(tip).normalize();
            Vec3 launch=tip.add(direction.scale(Math.min(2.2,.30+length*.22)));
            Vec3 merge=target.add(flat(tip.subtract(target)).scale(Math.min(length*.25,2.0))).add(0,Math.min(1.65,length*.14),0);
            Vec3[] points=new Vec3[steps+1];double[] radii=new double[steps+1];
            for(int j=0;j<=steps;j++){
                double t=j/(double)steps,z=1-t;
                points[j]=tip.scale(z*z*z).add(launch.scale(3*z*z*t)).add(merge.scale(3*z*t*t)).add(target.scale(t*t*t));
                // Measurable socket contact at t=0; natural taper and one
                // contracting pressure swell flowing toward the present hit.
                double squeeze=.46+.44*Math.sin(PI*t),surge=.90+.10*Math.sin(t*20-age*.57+seed);
                radii[j]=Math.max(.040,width*(squeeze+.12*Math.exp(-6*t))*surge);
            }
            tube(points,radii,alpha,seed);
            if(length>1.5){foamPuff(tip,width*.58,alpha*.66,seed+4);mist(target,width*.62,alpha*.83,seed+9);}
        }
        void tube(Vec3[] points,double[] radii,double alpha,int seed){
            int n=fine?10:8,len=points.length;Vec3[][] grid=new Vec3[len][n+1];
            for(int j=0;j<len;j++){
                Vec3 tangent=points[Math.min(j+1,len-1)].subtract(points[Math.max(0,j-1)]).normalize();if(tangent.lengthSqr()<.01)tangent=UP;
                Vec3 right=tangent.cross(Math.abs(tangent.y)>.90?v(1,0,0):UP).normalize(),up=right.cross(tangent).normalize();
                double r=radii[j]*(.55+.45*waterFar(eye.distanceTo(points[j])));
                for(int k=0;k<=n;k++){double theta=k*TAU/n,phase=theta+j*.49-age*.19+seed;
                    double wave=(1+.13*Math.sin(phase*3)+.07*Math.sin(theta*5+j*.87+age*.28));
                    grid[j][k]=points[j].add(right.scale(Math.cos(theta)*r*wave)).add(up.scale(Math.sin(theta)*r*wave));}
            }
            Vec3[][] ns=normals(grid);
            int[][] mat=new int[len][n+1];double[][] crest=new double[len][n+1];
            for(int j=0;j<len;j++)for(int k=0;k<=n;k++){
                double h=.5+.5*Math.sin(k*TAU/n),glint=.09*Math.sin(j*.65+k*TAU/n*3-age*.29+seed);
                mat[j][k]=mix(0x1494a7,0xa9f4e6,.26+.60*h+glint);
                crest[j][k]=h*.28;
            }
            for(int j=0;j<len;j++){ns[j][n]=ns[j][0];mat[j][n]=mat[j][0];crest[j][n]=crest[j][0];}
            surfaceGrid(grid,ns,mat,crest,alpha*.96,seed);
            for(int k=0;k<n;k++){
                int next=(k+1)%n;Vec3 a=grid[0][k],b=grid[0][next],c=points[0],d=a.lerp(c,.5);fluid(a,b,c,d,0x23869a,alpha*.78,seed+k);
                int j=len-1;Vec3 e=grid[j][k],f=grid[j][next],g=points[j];fluid(e,g,f,f.lerp(g,.5),0x35b5bf,alpha*.80,seed+k);
            }
        }
        // Cross-section. The peak folds forwards and then curls back toward
        // the trough, complete with a front lip, a return face and bottom cap.
        private static final double[] PX=com.everterra.next.boss.PoseidonWaterShape.PX;
        private static final double[] PY=com.everterra.next.boss.PoseidonWaterShape.PY;
        Vec3 profile(Vec3 base,Vec3 dir,double span,double h,int k,double lane,int seed){
            double a=com.everterra.next.boss.PoseidonWaterShape.profileX(k,lane,seed,age),y=com.everterra.next.boss.PoseidonWaterShape.profileY(h,k,lane,seed,age);
            return base.add(dir.scale(span*a)).add(0,y,0);
        }
        int waterColor(int k,double lane,int seed){
            double t=.21+.70*PY[k]+.07*Math.sin(lane*.52+age*.15+seed);
            if(k>18&&k<31)t*=.76; // shadow below the rolled lip
            return mix(0x0b5572,0x9ce8dd,t);
        }
        void crestGrid(Vec3[][] grid,double alpha,int seed,Vec3 dir,Vec3 radialOrigin){
            Vec3[][] ns=normals(grid);int peak=0;for(int k=1;k<PY.length;k++)if(PY[k]>PY[peak])peak=k;
            int[][] mat=new int[grid.length][PX.length];double[][] crest=new double[grid.length][PX.length];
            for(int i=0;i<grid.length;i++)for(int k=0;k<PX.length;k++){
                Vec3 p=grid[i][k].add(worldOrigin);
                mat[i][k]=waterColor(k,p.x*.53+p.z*.71,seed);
                // Curl carries the strongest foamy skin, squeezed down the
                // falling face; spill is varied continuously per vertex.
                double tongue=.83+.17*Math.sin(p.x*.39+p.z*.27-age*.24+seed);
                crest[i][k]=Frame.ease((PY[k]-.41)/.43)*tongue;
            }
            surfaceGrid(grid,ns,mat,crest,alpha*.98,seed);
            for(int i=0;i<grid.length-1;i+=fine?4:5){
                double shift=.50+.37*Math.sin(age*.10+i*.68+seed*.51);
                Vec3 lip=grid[i][peak].lerp(grid[i+1][peak],shift),heel=grid[i][3].lerp(grid[i+1][3],shift);
                double ht=Math.max(.28,lip.y-heel.y),surge=.66+.34*Math.sin(i*.69-age*.29+seed);
                Vec3 along=radialOrigin==null?dir:flat(lip.subtract(radialOrigin));
                // Same emitter count. Broaden the crest at the visible folded
                // lip; longer ballistic spray, a lower trailing mist skirt.
                foamPuff(lip,.14+.17*ht,alpha*(.70+.24*surge),seed+i*3);
                spray(lip,along,ht*(.58+.19*surge),alpha*.92,seed+i);
                mist(heel.add(along.scale(-.32*ht)).add(0,.13*ht,0),.49+.30*ht,alpha*.82,seed+i*11);
            }
        }
        void capProfile(Vec3[] a,double alpha,int seed){
            Vec3 center=a[0].lerp(a[6],.47);
            Vec3 n=a[8].subtract(a[0]).cross(a[16].subtract(a[0])).normalize();
            if(n.lengthSqr()<.001)n=UP;n=n.dot(eye.subtract(center))<0?n.scale(-1):n;
            for(int k=0;k<a.length-1;k++){
                Vec3 p=a[k],q=a[k+1];
                smoothVertex(p,n,waterColor(k,0,seed),alpha*.76,Frame.ease((PY[k]-.53)/.42)*.58,false);
                smoothVertex(q,n,waterColor(k+1,0,seed),alpha*.76,Frame.ease((PY[k+1]-.53)/.42)*.58,false);
                smoothVertex(center,n,0x22849b,alpha*.69,.12,false);smoothVertex(center,n,0x22849b,alpha*.69,.12,false);
            }
        }
        void sweptFront(Vec3 o,Vec3 dir,double back,double lead,double half,double ht,double alpha,double gap,double gapHalf,boolean spear,int seed){
            if(alpha<.025||ht<.05||half<.12||lead<=back)return;Vec3 side=rotate(dir,90);
            if(gapHalf>0){linearPart(o,dir,side,back,lead,-half,Math.min(half,gap-gapHalf),half,ht,alpha,spear,seed);linearPart(o,dir,side,back,lead,Math.max(-half,gap+gapHalf),half,half,ht,alpha,spear,seed+7);}
            else linearPart(o,dir,side,back,lead,-half,half,half,ht,alpha,spear,seed);
        }
        void linearPart(Vec3 o,Vec3 dir,Vec3 side,double back,double lead,double lo,double hi,double half,double ht,double alpha,boolean spear,int seed){
            if(hi-lo<.06)return;double quality=OlympianMiniBossQuality.density();int n=Math.max(8,Math.min(fine?38:27,(int)((hi-lo)*(fine?1.48:1.06)*(.80+.20*quality))+6));
            Vec3[][] grid=new Vec3[n+1][PX.length];for(int j=0;j<=n;j++){
                double lane=lo+(hi-lo)*j/n,t=j/(double)n;double high=com.everterra.next.boss.PoseidonWaterShape.laneHeight(ht,lane,half,t,spear,seed,age);
                Vec3 base=o.add(dir.scale(back)).add(side.scale(lane)).add(0,.025,0);
                for(int k=0;k<PX.length;k++)grid[j][k]=profile(base,dir,lead-back,high,k,lane,seed);
            }
            capProfile(grid[0],alpha,seed);crestGrid(grid,alpha,seed,dir,null);capProfile(grid[n],alpha,seed+7);
        }
        void pressureFront(Vec3 o,Vec3 dir,double front,double half,double ht,double alpha,double notch,boolean spear){sweptFront(o,dir,front-1.3,front+1.3,half,ht,alpha,notch,notch==0?0:2.4*notch/3.8,spear,9);}
        void wash(Vec3 o,Vec3 dir,double back,double lead,double half,double alpha,double gap,double gapHalf,int seed){
            if(lead<=back||alpha<.025)return;Vec3 side=rotate(dir,90);
            double[] intervals=gapHalf>0?new double[]{-half,gap-gapHalf,gap+gapHalf,half}:new double[]{-half,half};
            for(int part=0;part<intervals.length;part+=2){double lo=intervals[part],hi=intervals[part+1];if(hi<=lo)continue;int n=Math.max(5,(int)((hi-lo)*.65));
                Vec3[][] grid=new Vec3[2][n+1];int[][] mat=new int[2][n+1];double[][] crest=new double[2][n+1];
                for(int j=0;j<=n;j++){double x=lo+(hi-lo)*j/n,w=.5+.5*Math.sin(x*.46+age*.23+seed);
                    for(int row=0;row<2;row++){
                        grid[row][j]=o.add(dir.scale(row==0?back:lead)).add(side.scale(x)).add(0,.045+.06*w+.013*row,0);
                        mat[row][j]=mix(0x4198ad,0xb2e7dc,.30+.45*w);
                        crest[row][j]=(.22+.45*Frame.ease((w-.32)/.5))*(row==0?.58:1.0);
                    }
                }
                Vec3[][] ns=normals(grid);for(int i=0;i<ns.length;i++)for(int k=0;k<ns[i].length;k++)if(ns[i][k].y<0)ns[i][k]=ns[i][k].scale(-1); surfaceGrid(grid,ns,mat,crest,alpha*.76,seed);
            }
        }
        void radialFront(Vec3 o,Vec3 d,double lo,double hi,double start,double end,double ht,double alpha,int seed){
            if(alpha<.025||hi-lo<.08||hi<.06||end<=start)return;int n=Math.max(12,Math.min(fine?46:31,(int)(hi*(end-start)/116)+8));
            Vec3[][] grid=new Vec3[n+1][PX.length];for(int j=0;j<=n;j++){double angle=start+(end-start)*j/n,lane=angle*.12;
                Vec3 dir=rotate(d,angle),base=o.add(dir.scale(Math.max(0,lo))).add(0,.035,0);
                double h=com.everterra.next.boss.PoseidonWaterShape.radialHeight(ht,start,end,angle,seed,age);
                for(int k=0;k<PX.length;k++)grid[j][k]=profile(base,dir,hi-Math.max(0,lo),h,k,lane,seed);
            }
            if(end-start<359)capProfile(grid[0],alpha,seed);crestGrid(grid,alpha,seed,d,o);if(end-start<359)capProfile(grid[n],alpha,seed+1);
        }
        void crest(Vec3 o,Vec3 d,double r,double start,double end,double ht,double alpha,int seed){radialFront(o,d,Math.max(.02,r-Math.min(1.35,ht*.65)),r+Math.min(.7,ht*.25),start,end,ht,alpha,seed);}
        /** Shallow, turbulent entire AOE footprint (not a floating ring). */
        void flood(Vec3 o,Vec3 dir,double lo,double hi,double start,double end,double depth,double alpha,int seed){
            if(hi-lo<.05||alpha<.025)return;int rings=Math.max(2,Math.min(7,(int)((hi-lo)/3)+1)),n=Math.max(8,Math.min(fine?44:28,(int)(hi*(end-start)/123)+9));
            Vec3[][] grid=new Vec3[rings+1][n+1];for(int j=0;j<=rings;j++)for(int k=0;k<=n;k++){
                double t=j/(double)rings,a=start+(end-start)*k/n,r=lo+(hi-lo)*t;
                double y=.035+depth*(.20+.48*Math.sin(PI*t)+.11*Math.sin(a*.23-r*.35-age*.26+seed)+.10*Math.sin(a*.53+r*.81+age*.31));
                grid[j][k]=radial(o,dir,a,r).add(0,Math.max(.025,y),0);
            }
            int[][] mat=new int[rings+1][n+1];double[][] crest=new double[rings+1][n+1];
            for(int j=0;j<=rings;j++)for(int k=0;k<=n;k++){
                Vec3 p=grid[j][k].add(worldOrigin);
                double flow=.48+.24*Math.sin(p.x*.39+p.z*.41-age*.23+seed);
                mat[j][k]=mix(0x13839a,0xa6e5d9,flow);
                crest[j][k]=.18+.44*Frame.ease((flow-.38)/.42);
            }
            Vec3[][] ns=normals(grid);for(int i=0;i<ns.length;i++)for(int j=0;j<ns[i].length;j++)if(ns[i][j].y<0)ns[i][j]=ns[i][j].scale(-1);
            surfaceGrid(grid,ns,mat,crest,alpha*.87,seed);
        }
        void rollingSpiral(Vec3 o,Vec3 d,double r,double height,double alpha,double time){for(int j=0;j<3;j++){double start=time*25+j*120;radialFront(o,d,Math.max(.04,r*.52),r*.96,start,start+74,height*(.83-j*.14),alpha,j+14);}}
        Vec3 vortexPoint(Vec3 o,double r,double height,double t,double theta){
            // Rotation follows server perp(inward); foam travels inward AND
            // down this continuous concave bowl while the core stays below rim.
            double h=com.everterra.next.boss.PoseidonWaterShape.vortexSurface(height,t,theta,age);
            return o.add(Math.cos(theta)*r*t,h,Math.sin(theta)*r*t);
        }
        void whirlpool(Vec3 o,double r,double height,double alpha){
            if(r<.2||alpha<.025)return;double quality=OlympianMiniBossQuality.density();int n=Math.max(26,(int)((fine?56:39)*(.81+.19*quality))),rings=fine?13:10;
            Vec3[][] grid=new Vec3[rings+1][n+1];for(int j=0;j<=rings;j++)for(int k=0;k<=n;k++)grid[j][k]=vortexPoint(o,r,height,j/(double)rings,k*TAU/n);
            int[][] mat=new int[rings+1][n+1];double[][] crest=new double[rings+1][n+1];
            for(int j=0;j<=rings;j++)for(int k=0;k<=n;k++){
                double t=j/(double)rings,theta=k*TAU/n;
                double phase=theta*3+t*9+age*.18,roll=.5+.5*Math.sin(phase),w=.13+.70*t+.18*roll;
                mat[j][k]=mix(0x124d69,0x8dd6d0,w);
                crest[j][k]=Frame.ease((roll-.36)/.57)*Frame.ease(t/.22);
            }
            for(int j=0;j<=rings;j++){mat[j][n]=mat[j][0];crest[j][n]=crest[j][0];}
            Vec3[][] ns=normals(grid);for(int i=0;i<ns.length;i++)for(int j=0;j<ns[i].length;j++)if(ns[i][j].y<0)ns[i][j]=ns[i][j].scale(-1);
            surfaceGrid(grid,ns,mat,crest,alpha*.96,13);
            for(int k=0;k<n;k++){
                Vec3 lipA=grid[rings][k],lipB=grid[rings][k+1];
                Vec3 lowA=v(lipA.x,o.y+.03,lipA.z),lowB=v(lipB.x,o.y+.03,lipB.z);
                Vec3 normal=flat(lipA.lerp(lipB,.5).subtract(o));
                smoothVertex(lipA,normal,mat[rings][k],alpha*.72,.38,false);
                smoothVertex(lipB,normal,mat[rings][k+1],alpha*.72,.38,false);
                smoothVertex(lowB,normal,0x318ea0,alpha*.53,.06,false);
                smoothVertex(lowA,normal,0x318ea0,alpha*.53,.06,false);
            }
            // Discrete foam concentrations travel in the actual inward and
            // clockwise direction, becoming smaller at the suction core.
            for(int j=0;j<3;j++)for(int k=0;k<7;k++){
                double t=1-fract(k/7.0+age*.021+j*.117),angle=j*TAU/3+t*TAU*1.2-age*.125;
                Vec3 p=vortexPoint(o,r,height,t,angle).add(0,.08,0);
                foamPuff(p,.21+(.36+r*.028)*t,alpha*.78,j*17+k);if(k%3==0)mist(p.add(0,.13+height*.035*t,0),.26+r*.045*t,alpha*.57,j*19+k);
            }
        }
        void geyser(Vec3 p,Vec3 dir,double h,double alpha,int seed){
            if(alpha<.025||h<.04)return;foamPuff(p.add(0,.10,0),h*.24,alpha*.89,seed);
            int count=fine?2:1,steps=fine?9:7;for(int j=0;j<count;j++){
                Vec3 axis=rotate(dir,j*147+seed*13),side=rotate(axis,90);Vec3[] line=new Vec3[steps+1];double[] radius=new double[steps+1];
                for(int i=0;i<=steps;i++){double t=i/(double)steps;line[i]=p.add(axis.scale(h*(.13*t+.31*t*t))).add(0,h*Math.sin(t*PI*.66),0).add(side.scale(Math.sin(age*.22+j+t*6)*h*.075*t));radius[i]=Math.max(.035,h*(.21-.175*t)*(.85+.16*Math.sin(t*7-age*.31+j)));}
                tube(line,radius,alpha,seed+j*11);spray(line[steps],axis,h*.44,alpha,seed+j*3);mist(line[steps].add(0,.2,0),h*.16,alpha*.86,seed+j*4);
            }
        }
        void drop(Vec3 p,Vec3 tangent,double r,double length,double alpha,int seed){
            Vec3 axis=tangent.normalize();if(axis.lengthSqr()<.001)axis=UP;Vec3 side=axis.cross(Math.abs(axis.y)>.94?v(1,0,0):UP).normalize(),up=side.cross(axis).normalize();
            Vec3 head=p.add(axis.scale(length*.46)),tail=p.subtract(axis.scale(length*.54));int n=5;
            for(int k=0;k<n;k++){double angle=k*TAU/n,b=(k+1)*TAU/n;Vec3 a=p.add(side.scale(Math.cos(angle)*r)).add(up.scale(Math.sin(angle)*r)),c=p.add(side.scale(Math.cos(b)*r)).add(up.scale(Math.sin(b)*r));
                face(head,a,c,c,0,0x96eaea,alpha,seed+k*.17,age*.07);face(tail,c,a,a,0,0x3baabf,alpha*.88,seed+k*.17,age*.09);}
        }
        void spray(Vec3 p,Vec3 d,double size,double alpha,int seed){
            if(alpha<.025||size<.07)return;Vec3 side=rotate(d,90);int n=fine?3:2;
            for(int i=0;i<n;i++){
                double t=fract(age*.081+rand(seed,i)*.81),ang=rand(seed+i,4)*2-1,up=size*(.08+2.30*t-2.60*t*t);
                Vec3 a=p.add(d.scale(size*(.06+t*1.28))).add(side.scale(size*t*ang*.89)).add(0,up,0),velocity=d.scale(1.28).add(side.scale(ang*.89)).add(0,2.30-5.20*t,0);
                double life=Frame.ease(t/.10)*(1-Frame.ease((t-.69)/.31));
                double radius=size*(.043+.029*rand(seed,i+8))*(1-.51*t);
                drop(a,velocity,radius,size*(.15+.24*(1-t)),alpha*life,seed+i*13);
                if(i==0)mist(a,size*(.26+.15*t),alpha*.72*Frame.ease(t/.25)*(1-Frame.ease((t-.76)/.24)),seed+i*11);
            }
        }
    }
    static void groundFissure(Mesh m,Vec3 origin,Vec3 d,double radius,double alpha,double age,int seed){
        if(alpha<.02)return;Vec3 p=origin;
        for(int i=1;i<=6;i++){Vec3 q=origin.add(d.scale(radius*i/6.)).add(rotate(d,90).scale((rand(seed,i)-.5)*.58)).add(0,.10,0);
            m.shaft(I,p,q,.13*(1-i/8.),.06,DEEP.alpha(alpha*.87),5);m.shaft(I,p.add(0,.055,0),q.add(0,.055,0),.035,.025,FOAM.alpha(alpha*.92),4);
            if(i%2==0){Vec3 b=q.add(0,1.3*alpha,0).add(rotate(d,90).scale(.36));m.gem(rt(I,b.x,b.y,b.z,i*.67,age*.09,seed*.4),v(0,0,0),.24,.52,.17,SMOKE.alpha(alpha*.90));}p=q;}
    }
    // Short shadow-step is a movement, not another damaging gate spell:
    // compress, traverse the actual path, then open a low split veil at arrival.
    static void hadesStep(Mesh m,Frame f){
        double t=f.moveTick(),age=f.age();
        Vec3 from=local(f,f.moveOrigin()),to=local(f,f.moveTarget()),axis=flat(to.subtract(from));
        double van=smoothPulse(t,3,3,5.6),land=smoothPulse(t,9,1.6,4.8);
        if(van>.025)shadowFold(m,from,axis,van,age,false);
        if(land>.025)shadowFold(m,t<9?to:v(0,0,0),axis,land,age,true);
        double travel=Frame.ease((t-3.0)/1.5)*(1-Frame.ease((t-9.6)/3.4));
        // Server displacement occurs only from moveTick 3..9. The wake ends
        // at the current body; no effect implies an early teleport.
        if(travel>.02){
            Vec3 now=v(0,.28,0),past=from.add(0,.10,0),span=now.subtract(past);
            if(span.lengthSqr()>.08){
                Vec3 tail=now.subtract(span.normalize().scale(Math.min(6.4,span.length())));
                shadowWake(m,tail,now,axis,travel,age);
            }
            if(m.cloud){m.puff(now.add(0,.40,0),1.10,1.15,0x291b36,travel*.64,age*.15);m.puff(now,.83,.37,0x4a897b,travel*.49,age*.1);}
        }
    }
    static void shadowFold(Mesh m,Vec3 base,Vec3 axis,double alpha,double age,boolean arrival){
        Vec3 side=rotate(axis,90);
        if(m.cloud){m.puff(base.add(0,.27,0),1.34,.52,0x322040,alpha*.73,age*.1);return;}
        // Two narrow curved jaws, visibly split rather than a giant opaque
        // doorway. They expose Hades throughout the crouch/landing animation.
        for(int sign:new int[]{-1,1}){
            Vec3 prev=base.add(side.scale(sign*1.07)).add(0,.055,0);
            for(int j=1;j<=8;j++){
                double t=j/8.,u=Math.sin(t*PI*.58),span=1.27*(1-u*.72);
                Vec3 next=base.add(side.scale(sign*span)).add(axis.scale((arrival?-1:1)*.48*Math.sin(t*PI))).add(0,3.15*t*(.48+.52*alpha),0);
                double r=(.17+.27*Math.sin(t*PI))*alpha*(1-.66*t);
                if(m.electric)spectralSegment(m,prev,next,.060+r*.22,alpha*.94,j>5);
                else{
                    m.shaft(I,prev,next,r,Math.max(.018,r*.77),DARK.alpha(alpha*.86),6);
                    m.shaft(I,prev.add(side.scale(-sign*r*.68)),next.add(side.scale(-sign*r*.56)),r*.23,r*.16,SOUL.alpha(alpha*.91),5);
                }
                prev=next;
            }
        }
    }
    static void shadowWake(Mesh m,Vec3 tail,Vec3 head,Vec3 axis,double alpha,double age){
        if(m.cloud)return;
        Vec3 side=rotate(axis,90);Vec3 prev=tail;
        double old=.02;
        for(int j=1;j<=9;j++){
            double t=j/9.,r=.035+.83*Math.pow(t,.78),sway=Math.sin(t*PI)*.34*Math.sin(t*4.1-age*.17);
            Vec3 now=tail.lerp(head,t).add(side.scale(sway)).add(0,Math.sin(t*PI)*.22,0);
            Vec3 l=prev.add(side.scale(old)),rr=prev.subtract(side.scale(old)),n=now.add(side.scale(r)),nn=now.subtract(side.scale(r));
            double x=alpha*(.48+.52*t);
            // A sculpted three-dimensional mantle hugs the real traveled
            // route and grows toward the moving body's lower back. No copy
            // of the boss or phantom endpoint ahead of its actual travel.
            Vec3 ridge=prev.add(0,old*2.65,0),high=now.add(0,r*2.65,0);
            if(m.electric){spectralSegment(m,l,n,.038+.067*t,x*.94,false);spectralSegment(m,ridge,high,.024+.055*t,x*.86,true);}
            else{
                m.quad(I,l,n,high,ridge,VOID_DARK.alpha(x*.95),true);
                m.quad(I,ridge,high,nn,rr,DARK.alpha(x*.84),true);
                m.shaft(I,l,n,.040,.038,SOUL.alpha(x*.90),5);
                m.shaft(I,ridge,high,.025,.036,INFERNO.alpha(x*.66),4);
            }
            prev=now;old=r;
        }
    }
    static void hades(Mesh m,Frame f,Vec3 o,Vec3 q,Vec3 d,Vec3 h,double a,double warm,double al){
        double age=f.age();Vec3 weapon=tip(f),grip=weaponRoot(f),palm=freePalm(f);
        switch(f.attack()){
            case 0 -> {
                // Two true angular sweeps: server wedges are ±22° at their
                // current angle and radius 15. The blade follows the bident
                // and leaves a short trailing afterimage of the previous arc.
                if(a<0){soulTendril(m,grip,weapon,.10+.12*warm,warm*.84,age);return;}
                for(int sign:new int[]{1,-1}){
                    int start=sign==1?4:20,end=start+8;
                    double t=cap((a-start)/8.),angle=sign==1?-82+138*t:82-138*t;
                    if(a<start||a>end+5)continue;
                    double show=a<=end?1:pulse(a,end,5),x=show*al;
                    Vec3 dir=rotate(d,angle),edge=radial(o,dir,0,15).add(0,.46,0);
                    // Bident motion connects the blade visually to the
                    // actual strike frame, never a disjoint magic circle.
                    if(a<=end){
                        Vec3 middle=weapon.lerp(edge,.50).add(0,.89,0),tip=weapon;
                        if(!m.cloud){
                            // Single curved forged edge linking the actual
                            // tracked bident tip to the server wedge. Broad
                            // tapered bevel, dark belly and a thin edge.
                            Vec3 s=rotate(dir,90);Vec3 prev=tip;double old=.055;
                            for(int k=1;k<=5;k++){
                                double u=k/5.,thick=.055+.59*Math.sin(PI*u);
                                Vec3 next=tip.lerp(middle,u).lerp(middle.lerp(edge,u),u);
                                Vec3 A=prev.add(s.scale(old*.70)),B=prev.subtract(s.scale(old*.46)),
                                    C=next.add(s.scale(thick*.70)),D=next.subtract(s.scale(thick*.46));
                                Vec3 R=prev.add(0,old*1.1,0),S=next.add(0,thick*1.1,0);
                                if(m.electric){spectralSegment(m,R,S,.055+.036*u,x*.95,false);}
                                else{
                                    m.quad(I,A,C,S,R,DARK.alpha(x*.94),true);
                                    m.quad(I,R,S,D,B,EMERALD.alpha(x*.82),true);
                                    m.quad(I,B,D,C,A,VOID_DARK.alpha(x*.90),true);
                                    m.shaft(I,R,S,.052+.02*u,.059+.02*u,SOUL.alpha(x*.88),6);
                                }
                                prev=next;old=thick;
                            }
                        }
                    }
                    abyssCleave(m,o,dir,15,-22,22,3.65,x,age);
                    abyssCleave(m,o,dir,8.3,-20,20,2.12,x*.61,age);
                    if(a>=start+2){
                        double old=cap((a-start-2.4)/8.),oldAngle=sign==1?-82+138*old:82-138*old;
                        abyssCleave(m,o,rotate(d,oldAngle),12.9,-16,16,1.9,x*.48,age-2.4);
                    }
                    if(!m.cloud&&!m.electric&&a>start+3)impactShards(m,radial(o,dir,0,10),4.0,a-start,x*.74,SOUL,DARK,8);
                    if(m.cloud)m.puff(edge.add(0,.72,0),1.4,.55,0x695075,x*.62,angle*.02);
                }
            }
            case 1 -> {
                Vec3 body=q.add(0,1.05,0);
                if(a<0){soulTendril(m,grip,palm,.12+warm*.07,warm*.87,age);return;}
                if(a<5){double p=Frame.ease(a/5.);chain(m,palm,palm.lerp(body,p),age,.84*al,.35+p*.52);return;}
                // The tether follows the live server target while attached,
                // and visibly vanishes when server LOS/range breaks it.
                if(f.chainAttached()){
                    double len=palm.distanceTo(body),reel=0;
                    for(int beat:new int[]{18,42,60})reel=Math.max(reel,smoothPulse(a,beat,3.4,6.5));
                    // Real server pull cadence: every third tick after attach,
                    // stronger impulse at 18/42/60. Slack visibly returns.
                    double step=.5+.5*Math.cos(TAU*(a/3.)),engaged=Frame.ease((len-3.2)/2.5);
                    // Distance updates each render at the exact interpolated
                    // target. Close retreat slackens; taut at the pull and
                    // fully extended target. The 3-tick pull stays authored.
                    double taut=Math.clamp(.08+.42*Frame.ease((len-2.4)/10)+(.30*step+.43*reel)*engaged,.08,.98);
                    chain(m,palm,body,age,al*.98,taut);
                    soulTendril(m,weapon,palm,.12,al*.65,age);
                    double jolt=0;for(int tick:new int[]{18,42,60})jolt=Math.max(jolt,pulse(a,tick,10));
                    if(jolt>0){
                        Vec3 shaft=body.subtract(palm),tip1=palm.add(shaft.scale(.26+.70*(1-jolt)));
                        // A narrow contact flare points back along the real tether.
                        // The target's server pull remains unchanged.
                        spectralSegment(m,body,tip1,.080,jolt*.95,false);
                        soulPillar(m,q,.72,2.35,jolt*.85,age,1);
                        soulTendril(m,body.add(0,.18,0),body.lerp(palm,.20).add(0,.46,0),.30,jolt*.88,age);
                    }
                }else{
                    // Break recoil remains local to the caster; no imaginary
                    // chain targets or arena-spanning decorative anchors.
                    soulTendril(m,palm,palm.add(d.scale(.8).add(0,-.3,0)),.12,al*.43,age);
                }
            }
            case 2 -> {
                // Readable departure and arrival portals for the actual
                // short shadow displacement. Offensive gates remain at the
                // server's two lock positions and fire at 22 and 48.
                Vec3 from=local(f,f.moveOrigin()),dest=local(f,f.moveTarget());
                if(a<0)from=o;
                double depart=smoothPulse(a,6,5.5,7.5),arrival=smoothPulse(a,16,8,8);
                if(depart>.025)rift(m,from,d,1.2,4.3,Math.max(.10,depart),depart*.87,age,81);
                if(arrival>.025&&dest.lengthSqr()<350)rift(m,dest,d,1.2,4.3,Math.max(.10,arrival),arrival*.90,age,82);
                if(a>=6&&a<=16){soulTendril(m,from.add(0,.64,0),v(0,.96,0),.28,al*.82,age);
                    soulTendril(m,v(0,.5,0),weapon,.15,al*.84,age+4);}
                for(int j=0;j<2;j++){
                    int strike=j==0?22:48;Vec3 p=q.add(rotate(d,j==0?65:-65).scale(5)),dir=rotate(d,j==0?-40:40);
                    double open=Frame.ease((a-(strike-12))/7.5),gateAl=smoothPulse(a,strike,12,16)*al;
                    if(gateAl>.025)rift(m,p,dir,2.3,6.6,open,gateAl,age,j);
                    double x=pulse(a,strike,14)*al;
                    if(x>0){
                        double rad=Math.min(10,2+(a-strike)*1.12);
                        // Organic shadow blast rises at the portal threshold,
                        // then sweeps outward to its real ten-block hit area.
                        for(int k=0;k<3;k++){double theta=k*120+14;Vec3 to=radial(p,dir,theta,rad*.82);
                            soulTendril(m,p.add(0,2.1,0),to.add(0,.6,0),.25,x*.82,age+k);soulPillar(m,to,.48,2.25,x*.70,age,k);}
                        // The actual gate damages a disk, unlike Cleave. Three
                        // organic lobes cover all azimuths, not false safe gaps.
                        for(int k=0;k<3;k++)abyssCleave(m,p,rotate(dir,k*120),rad,-62,62,2.7,x*.83,age+k*.17);
                        impactShards(m,p,8,a-strike,x,SOUL,DARK,14);
                    }
                }
            }
            case 3 -> {
                if(a<0){soulTendril(m,weapon,o.add(d.scale(.8)).add(0,.22,0),.18,warm*.87,age);return;}
                for(int beat=0;beat<5;beat++){
                    int when=8+15*beat;double dt=a-when;
                    if(dt<-4||dt>15)continue;Vec3 axis=rotate(d,beat*26),side=rotate(axis,90);
                    double swell=dt<0?Frame.ease((dt+4)/4.)*.64:pulse(dt,0,15),x=swell*al;
                    if(x<.025)continue;
                    for(int j=-2;j<=2;j++){
                        Vec3 p=o.add(side.scale(j*7));
                        river(m,p,axis,21.5,2.3,3.7*x,x,age,j+beat*5);
                        if(dt>=0){int count=OlympianMiniBossQuality.density()>.7?3:2;
                            for(int k=0;k<count;k++)soulPillar(m,p.add(axis.scale(-14+28.*k/Math.max(1,count-1))),.61,3.8,x*.83,age,k+j*10);}
                    }
                }
            }
            case 4 -> {
                Vec3 throne=h.add(0,2.25,0);
                double gather=smoothPulse(a,97,17,5);
                int count=5;for(int j=0;j<count;j++){
                    double theta=j*72+15,delay=j*1.5;
                    double open=a<0?Frame.ease((f.tick()-delay)/Math.max(1,f.windup()-5)):1;
                    double fa=al*(a<0?open:1-.88*Frame.ease((a-97)/9.));
                    Vec3 p=radial(h,d,theta,22);rift(m,p,rotate(d,theta+180),2.4,7.9,open,fa*.88,age,j);
                    if(a>=-6&&a<101){
                        Vec3 mouth=p.add(0,3.25,0),to=throne.add(0,1.15*gather,0);
                        double conduit=(.48+.42*gather)*fa;
                        soulTendril(m,mouth,to,.16+.30*gather,conduit,age+j*3);
                        if(gather>.25){Vec3 inner=mouth.lerp(to,.48);spectralSegment(m,inner,to,.060+.085*gather,conduit*.91,j%2==0);}
                    }
                }
                for(int when:new int[]{40,82}){
                    double dt=a-when,x=pulse(a,when,21)*al;
                    if(dt<-6||dt>21)continue;Vec3 axis=rotate(d,when==82?42:0);
                    double grow=dt<0?Frame.ease((dt+6)/6.):1.,r=34*(.34+.66*grow);
                    if(dt<0){double look=.58*grow*al;
                        abyssCleave(m,h,axis,r,35,145,3.1,look,age);
                        abyssCleave(m,h,axis,r,215,325,3.1,look,age);continue;}
                    if(x>0){
                        abyssCleave(m,h,axis,r,35,145,5.1,x,age);
                        abyssCleave(m,h,axis,r,215,325,5.1,x,age);
                        abyssCleave(m,h,axis,r*.58,40,140,2.5,x*.66,age);
                        abyssCleave(m,h,axis,r*.58,220,320,2.5,x*.66,age);
                    }
                }
                // King's Sentence unmistakably culminates in a focused
                // implosion. The gate streams converge into a dark spectral
                // core above the ritual center, then a two-direction verdict.
                if(gather>.035){
                    Vec3 core=throne.add(0,1.40+gather*.72,0);
                    double compression=Frame.ease((a-88)/11.);
                    double shell=(2.2-1.54*compression)*gather;
                    // A collapsing singularity is sculpted dark material,
                    // not another particle burst. Four existing tendrils
                    // coil around the visibly shrinking shell until a100.
                    soulPillar(m,h,.85+gather*.62,3.2+gather*4.3,gather*.89,age,44);
                    if(m.cloud)m.puff(core,shell*1.35,.75+shell*.58,0x644375,gather*.51,age*.08);
                    else if(!m.electric&&shell>.04){
                        m.gem(rt(I,core.x,core.y,core.z,age*.035,-age*.055,age*.026),v(0,0,0),shell,shell*1.32,shell,VOID_DARK.alpha(gather*.97));
                        m.gem(rt(I,core.x,core.y,core.z,-age*.028,age*.072,age*.032),v(0,0,0),shell*.65,shell*1.46,shell*.65,EMERALD.alpha(gather*.72));
                    }
                    for(int j=0;j<4;j++){Vec3 from=radial(throne,d,j*90+age*3,(1.0+gather*3.5)*(1-.76*compression)).add(0,.20+.45*compression,0);
                        soulTendril(m,from,core,.15+.19*gather,gather*.91,age+j);}
                }
                // Draw the actual last pull as converging 3-D coils inside
                // the same two 42-degree sectors that erupt at tick 100.
                if(a>=88&&a<100){
                    double u=Frame.ease((a-88)/12.),fadeIn=Frame.ease((a-88)/3.),r=24*(1-.86*u);
                    for(int sign:new int[]{-1,1}){
                        Vec3 axis=rotate(d,sign*90);
                        abyssCleave(m,h,axis,r,-42,42,2.8+1.7*u,fadeIn*.8,age);
                        for(int j=-1;j<=1;j++){
                            Vec3 p=radial(h,axis,j*27,r).add(0,1.0+1.8*u,0);
                            soulTendril(m,p,throne,.19+.13*u,fadeIn*.88,age+j*4);
                        }
                    }
                }
                double x=pulse(a,100,17)*al;
                if(x>0){
                    double dt=a-100,front=24*(.18+.82*Frame.ease(dt/9.)),contact=pulse(a,100,8)*al;
                    if(m.cloud){m.puff(throne.add(0,1.6,0),3.4*x,2.8*x,0x574467,x*.53,age*.18);}
                    // One tall tapered umbral fissure at the exact final
                    // impact clock, layered dark body with a narrow luminous
                    // core. It opens and retracts into existing aftermath.
                    soulPillar(m,h,2.0+1.42*x,13.0,x*.98,age,928);
                    double rise=(1-.76*Frame.ease(dt/17.))*Math.max(.46,contact);
                    Vec3 foot=h.add(0,.25,0),spire=h.add(0,1.0+10.5*rise,0);
                    if(!m.cloud){
                        if(!m.electric){m.shaft(I,foot,spire,.56*x+.10,.045,VOID_DARK.alpha(x*.93),8);m.shaft(I,foot.add(0,.12,0),spire,.13+.17*contact,.018,SOUL.alpha(x*.90),6);}
                        else spectralSegment(m,foot,spire,.105+.12*contact,x*.90,false);
                    }
                    for(int sign:new int[]{-1,1}){Vec3 dir=rotate(d,sign*90);
                        // Exact 24-block verdict sectors flash at a100;
                        // a rolled inner front then catches up and dies away.
                        abyssCleave(m,h,dir,24,-42,42,8.30,contact,age);
                        abyssCleave(m,h,dir,front,-39,39,8.10*x+1.0,x*.92,age-3);
                        soulTendril(m,throne,radial(h,dir,0,front).add(0,1.8,0),.36,x*.96,age+sign);}
                    impactShards(m,h,12,dt,x,INFERNO,STONE,18);
                }
            }
        }
    }
    static void abyssCleave(Mesh m,Vec3 o,Vec3 d,double radius,double start,double end,double height,double alpha,double age){
        if(radius<.12||alpha<.02)return;
        double span=end-start;
        if(m.cloud){
            int count=m.detail?11:7;for(int j=0;j<count;j++){double f=(j+.5)/count,a=start+span*f;
                double taper=(span>320?.8:Math.sin(PI*f))*.75+.18;
                Vec3 p=radial(o,d,a,radius-.35).add(0,height*.38*taper+.20,0);
                m.puff(p,1.2+height*.57*taper,.47+height*.29*taper,0x663c6b,alpha*.54,a*.03+age*.06);
                if(j%3==0)m.puff(p.add(0,.36*height,0),height*.32,.25+height*.17,0x579e7d,alpha*.36,taper*2.8);
            }return;
        }
        int n=Math.max(15,Math.min(m.detail?59:33,(int)(radius*span/80)+8));
        // A swept black crescent with a rolled thin spectral cutting edge,
        // inner dark core and tapering trailing cloth; never a toothed wall.
        Paint voidShade=new Paint(IRON,0x312039,252,true),violet=new Paint(PURPLE,0xaf5a99,232,true),
                edge=new Paint(WHITE,0xaaffd6,247,true),inner=new Paint(WHITE,0xdc9fcf,217,true);
        double[] offsets={-1.86,-1.24,-.76,-.29,-.07,0};
        double[] heights={.03,.13,.53,.94,.66,.19};
        for(int i=0;i<n;i++){
            double f=i/(double)n,g=(i+1)/(double)n,a=start+span*f,b=start+span*g;
            double ta=span>=320?.89:(.11+.89*Math.pow(Math.sin(PI*f),.66));double tb=span>=320?.89:(.11+.89*Math.pow(Math.sin(PI*g),.66));
            double h1=height*ta*(.88+.08*Math.sin(a*.11-age*.15)),h2=height*tb*(.88+.08*Math.sin(b*.11-age*.15));
            for(int row=0;row<offsets.length-1;row++){
                double ra=radius+offsets[row]*height*.64*ta,rb=radius+offsets[row]*height*.64*tb;
                Vec3 A=radial(o,d,a,Math.max(.035,ra)).add(0,h1*heights[row],0),B=radial(o,d,b,Math.max(.035,rb)).add(0,h2*heights[row],0);
                Vec3 C=radial(o,d,b,Math.max(.035,radius+offsets[row+1]*height*.64*tb)).add(0,h2*heights[row+1],0),
                     D=radial(o,d,a,Math.max(.035,radius+offsets[row+1]*height*.64*ta)).add(0,h1*heights[row+1],0);
                double opa=alpha*(.5+.5*Math.min(ta,tb))*(.85+.12*Math.sin(a*.10+age*.14+row));
                m.quad(I,A,B,C,D,(row<=1?voidShade:row<=3?violet:EMERALD).alpha(opa*(row==4?.67:.90)),true);
                if(row==3){
                    // Thin broken luminous blade and spectral hairline; soft
                    // glows at the crest, no cyan-filled rectangular faces.
                    m.shaft(I,A,B,.064*height*ta,.056*height*tb,edge.alpha(opa*.97),6);
                    if(i%3!=1)m.shaft(I,D,C,.027*height*ta,.022*height*tb,inner.alpha(opa*.87),5);
                    spectralSegment(m,A,B,.080*height*Math.max(.33,ta),opa*.94,false);
                    if(i%3!=1)spectralSegment(m,D,C,.046*height*Math.max(.35,ta),opa*.81,true);
                }
            }
            // Close the cross-section with its underside and end bevels,
            // making a true solid curved crescent rather than a flat ribbon.
            double ra0=Math.max(.035,radius+offsets[0]*height*.64*ta),rb0=Math.max(.035,radius+offsets[0]*height*.64*tb);
            double ra1=Math.max(.035,radius+offsets[5]*height*.64*ta),rb1=Math.max(.035,radius+offsets[5]*height*.64*tb);
            Vec3 A=radial(o,d,a,ra0).add(0,h1*heights[0],0),B=radial(o,d,b,rb0).add(0,h2*heights[0],0);
            Vec3 C=radial(o,d,b,rb1).add(0,h2*heights[5],0),D=radial(o,d,a,ra1).add(0,h1*heights[5],0);
            Vec3 AA=radial(o,d,a,radius-.16*height*ta).add(0,.035,0),BB=radial(o,d,b,radius-.16*height*tb).add(0,.035,0);
            m.quad(I,A,B,BB,AA,voidShade.alpha(alpha*.91),true);m.quad(I,AA,BB,C,D,DARK.alpha(alpha*.92),true);
            if(i==0||i==n-1){double angle=i==0?a:b,hh=i==0?h1:h2,tt=i==0?ta:tb;
                for(int j=0;j<5;j++){Vec3 P=radial(o,d,angle,Math.max(.035,radius+offsets[j]*height*.64*tt)).add(0,hh*heights[j],0),
                        Q=radial(o,d,angle,Math.max(.035,radius+offsets[j+1]*height*.64*tt)).add(0,hh*heights[j+1],0);
                    Vec3 c=radial(o,d,angle,radius-.16*height*tt).add(0,.035,0);m.quad(I,P,Q,c,c,voidShade.alpha(alpha*.9),true);}
            }
            if(i%(m.detail?7:9)==0){
                Vec3 p=radial(o,d,a,radius-.52).add(0,h1*.46,0),q=p.add(rotate(d,a-15).scale(height*.55)).add(0,height*.42,0);
                soulTendril(m,p,q,.09+height*.038,alpha*.67,age+i);
                // Sparse fragments torn loose by the sweep; never large
                // uniform spikes. Color remains dark obsidian.
                Vec3 sh=p.add(0,height*.12,0);m.gem(rt(I,sh.x,sh.y,sh.z,.32+i*.6,i*.8,age*.07),v(0,0,0),.14+height*.028,.25+height*.055,.13+height*.021,voidShade.alpha(alpha*.84));
            }
        }
    }
    /** Monumental split obsidian gateway: two jagged pillars with a tall
     * pointed arch and a recessed space between them. The portal is a
     * cavity, never a solid doughnut or circular disc. Interior light leaks
     * through an independently rendered soft volume well behind the rim. */
    static void rift(Mesh m,Vec3 base,Vec3 d,double radius,double height,double open,double alpha,double age,int seed){
        if(open<.035||alpha<.02)return;
        Vec3 across=rotate(d,90);double rx=radius*open,depth=.43+radius*.12;
        if(m.cloud){
            // A deep dark corridor; stacked microbillows drift inside and
            // a few wisps spill through the opening onto the floor.
            int n=Math.max(5,(int)((m.detail?15:9)*OlympianMiniBossQuality.density()));
            for(int i=0;i<n;i++){
                double z=(age*.009+rand(seed+1,i))%1,yy=.09+.78*rand(seed+9,i);
                Vec3 p=base.add(across.scale((rand(i,seed)-.5)*rx*1.27*Math.sin(PI*yy))).add(d.scale(-depth*(1.3+z*1.6))).add(0,height*yy,0);
                int color=i%4==0?0x649880:i%3==0?0x885b87:0x271831;
                m.puff(p,rx*(.36+.15*rand(seed,i)),height*(.10+.06*rand(i,4)),color,alpha*(i%4==0?.30:.35),i*.72+age*.011);
            }
            for(int j=0;j<4;j++){double t=(age*.025+rand(seed+7,j))%1;Vec3 p=base.add(across.scale((rand(j,seed+9)-.5)*rx*1.40)).add(d.scale(t*rx*.72)).add(0,.20+t*.85,0);
                m.puff(p,rx*.58+1.1*t,.43+.31*t,0x579177,alpha*.39*(1-.65*t),j*.19);}
            return;
        }
        Paint blackStone=new Paint(IRON,0x292238,248,true),wornStone=new Paint(IRON,0x635167,240,true),
                deepStone=new Paint(VOID,0x29213b,241,true),redFault=new Paint(WHITE,0xca3562,224,true),
                coldEdge=new Paint(WHITE,0x83ffd0,235,true);
        int rows=Math.max(8,(int)((m.detail?15:10)*(.72+.28*OlympianMiniBossQuality.density())));
        Vec3[][] inner=new Vec3[2][rows+1],outer=new Vec3[2][rows+1];
        for(int side=0;side<2;side++){
            double sign=side==0?-1:1;
            for(int j=0;j<=rows;j++){
                double t=j/(double)rows,ir=rand(seed+side*19,j)-.5;
                // Tall, angular torn architecture: near-vertical sides and
                // a steep broken pointed upper lintel, never an oval wheel.
                double curve=t<.15?.65+.32*Frame.ease(t/.15):t<=.68?.90+.07*Math.sin(t*7+seed):.04+.93*(1-Frame.ease((t-.68)/.32));
                // Leaning cracked pillars, top arches towards a single sharp
                // point; opening remains tall with unequal fracture facets.
                double x=(rx*curve+rx*.15*ir)*sign;
                if(j==rows)x=sign*rx*.04;if(j==0)x=sign*rx*.66;
                double y=t*height,z=.18*Math.sin(t*5.1+seed)+.08*ir;
                inner[side][j]=base.add(across.scale(x)).add(d.scale(z)).add(0,y,0);
                double thick=.22+rx*(.11+.07*rand(seed+9,j));
                outer[side][j]=inner[side][j].add(across.scale(sign*thick)).add(d.scale(.09+.12*ir)).add(0,(j==rows?.22:0),0);
            }
            for(int j=0;j<rows;j++){
                Vec3 A=inner[side][j],B=inner[side][j+1],C=outer[side][j+1],D=outer[side][j];
                Vec3 E=C.add(d.scale(-depth)),F=D.add(d.scale(-depth)),backA=A.add(d.scale(-depth)),backB=B.add(d.scale(-depth));
                // Broad obsidian faces + visible back bevel facing sideways.
                m.quad(I,A,B,C,D,wornStone.alpha(alpha*.98),true);
                m.quad(I,D,C,E,F,blackStone.alpha(alpha*.97),true);
                m.quad(I,A,backA,backB,B,deepStone.alpha(alpha*.94),true);
                m.quad(I,backA,F,E,backB,blackStone.alpha(alpha*.94),true);
                // Fractured individual rock segments with split border
                // channels; low polygon count yet genuinely extruded depth.
                if(j%2==0){Vec3 p=D.lerp(C,.54).add(across.scale(sign*(.14+rx*.07))).add(d.scale(.06)),r=p.add(0,.23+height*.035,0);
                    m.quad(I,D,p,r,C,blackStone.alpha(alpha*.88),true);
                    m.quad(I,D,F,p.add(d.scale(-depth*.72)),p,wornStone.alpha(alpha*.94),true);}
                m.shaft(I,A.add(d.scale(.025)),B.add(d.scale(.025)),.047+rx*.016,.040+rx*.013,coldEdge.alpha(alpha*(.72+.25*Math.sin(age*.13+j+side))),5);
                spectralSegment(m,A.add(d.scale(.045)),B.add(d.scale(.045)),.055+rx*.016,alpha*(.78+.20*Math.sin(age*.13+j+side)),false);
                if(j%2==0)spectralSegment(m,backA.add(d.scale(-.13)),backB.add(d.scale(-.13)),.027+rx*.009,alpha*.68,true);
                if(j%3==1){Vec3 mid=A.lerp(B,.45).add(across.scale(sign*.13)),far=C.lerp(D,.40);
                    Vec3 kink=mid.lerp(far,.56).add(0,.09,0);
                    m.line(I,new Vec3[]{mid,kink,far,far.add(d.scale(-depth*.72))},.024+rx*.009,redFault.alpha(alpha*.92));
                    spectralSegment(m,mid,kink,.024+rx*.008,alpha*.74,true);spectralSegment(m,kink,far,.021+rx*.007,alpha*.70,true);}
                if(j%4==0&&j>0){Vec3 from=outer[side][j],to=from.add(across.scale(sign*(.18+rx*.15))).add(0,.20+height*.06,0).add(d.scale(-.2));
                    m.shaft(I,from,to,.14+rx*.045,.006,blackStone.alpha(alpha),5);}
            }
        }
        // Aperture is a receding cathedral passage, not a billboard.
        // Four nested arches taper towards a far black throat, with real
        // shadowed side walls, overhead vault and floor depth. Parallax
        // survives a side view as the eye moves past the front architecture.
        int layers=4;Vec3[][] rear=new Vec3[2][rows+1];
        for(int side=0;side<2;side++)for(int j=0;j<=rows;j++)rear[side][j]=inner[side][j];
        Paint tunnelBlack=new Paint(VOID,0x171629,250,true),tunnelStone=new Paint(IRON,0x5c3d66,250,true),tunnelRim=new Paint(WHITE,0x8ef1c5,232,true),
                recessRim=new Paint(WHITE,0xbe80cb,218,true);
        Paint throatStone=new Paint(IRON,0x39344a,249,true),thresholdLight=new Paint(IRON,0x71657d,238,true);
        for(int layer=1;layer<=layers;layer++){
            double u=layer/(double)layers, shrink=1-.63*u, recess=depth*(.36+4.45*u);
            Vec3[][] next=new Vec3[2][rows+1];
            Vec3 pivot=base.add(0,height*.44,0);
            for(int side=0;side<2;side++)for(int j=0;j<=rows;j++){
                Vec3 rel=inner[side][j].subtract(pivot);
                next[side][j]=pivot.add(rel.scale(shrink)).add(d.scale(-recess)).add(across.scale(rx*.04*Math.sin(age*.09+layer*.6)));
            }
            for(int side=0;side<2;side++)for(int j=0;j<rows;j++){
                Vec3 A=rear[side][j],B=rear[side][j+1],C=next[side][j+1],D=next[side][j];
                // Sloping inner walls alternate obsidian and violet
                // thresholds, receding toward a dark central throat;
                // each inner edge has much stronger parallax contrast.
                Paint wall=layer==1?tunnelStone:layer==2?throatStone:tunnelBlack;
                Paint bevel=layer==1?thresholdLight:layer==2?tunnelStone:throatStone;
                // Inner jamb has a raised inset lip, not merely a painted
                // outline. Layer edges contract axially into the actual core.
                Vec3 Q=A.lerp(D,.71),P=B.lerp(C,.71);
                m.quad(I,A,B,P,Q,wall.alpha(alpha*(.83+.027*layer)),true);
                m.quad(I,Q,P,C,D,bevel.alpha(alpha*(.91+.02*layer)),true);
                Paint trim=layer%2==0?recessRim:tunnelRim;
                m.shaft(I,D,C,.046+rx*.015,.046+rx*.015,trim.alpha(alpha*(.94-.20*u)*(.91+.09*Math.sin(age*.10+j+layer))),5);
                if(j%3==0)spectralSegment(m,D,C,.045+rx*.013,alpha*(.80-.27*u),layer%2==0);
            }
            // Oblique floor and ceiling facets give stable depth cues
            // even under emmissive rendering instead of a flat dark center.
            m.quad(I,rear[0][0],rear[1][0],next[1][0],next[0][0],(layer%2==1?throatStone:tunnelBlack).alpha(alpha*.95),true);
            m.quad(I,rear[0][rows],rear[1][rows],next[1][rows],next[0][rows],tunnelBlack.alpha(alpha*.95),true);
            if(layer<=3)m.shaft(I,next[0][0],next[1][0],.035+rx*.014,.035+rx*.014,(layer%2==0?recessRim:tunnelRim).alpha(alpha*.84),5);
            for(int j=1;j<rows-1;j+=3){
                double w=.3+.4*rand(seed+layer,j);Vec3 c=rear[0][j].lerp(rear[1][j],w),q=next[0][j].lerp(next[1][j],w);
                spectralSegment(m,c,q,.018+rx*.008,alpha*(.40-.05*layer),true);
            }
            rear=next;
        }
        // The far throat breathes in bands INSIDE the final arch;
        // no exterior opaque billboard, preserving the boss silhouette.
        for(int j=0;j<rows;j++){
            // Fold the very last plane into a central dark slot, with two
            // concave back facets behind the innermost ring, rather than a
            // bright flat solid disc. Reveals a narrow animating soul fissure.
            Vec3 L=rear[0][j],R=rear[1][j],T=rear[0][j+1],U=rear[1][j+1];
            double t=j/(double)rows,b=(j+1.)/rows;
            Vec3 P=L.lerp(R,.48+.08*Math.sin(t*8+seed)).add(d.scale(-depth*.81)),
                 Q=T.lerp(U,.48+.08*Math.sin(b*8+seed)).add(d.scale(-depth*.81));
            double light=.45+.55*Math.sin(j*.76-age*.085+seed)*Math.sin(j*.76-age*.085+seed);
            m.quad(I,L,P,Q,T,tunnelBlack.alpha(alpha*.96),true);
            m.quad(I,P,R,U,Q,throatStone.alpha(alpha*.84),true);
            if(j>1&&j<rows-2){
                Vec3 center=P.add(d.scale(.045)),end=Q.add(d.scale(.045));
                m.shaft(I,center,end,.027+rx*.020*light,.026+rx*.020*light,recessRim.alpha(alpha*.72*light),5);
                spectralSegment(m,center,end,.038+rx*.012*light,alpha*.82*light,true);
            }
        }
        // Broken pointed lintel and threshold, visually distinct from
        // cosmic rifts and clock rings.
        Vec3 top=base.add(0,height*1.07,0),left=outer[0][rows-2],right=outer[1][rows-2];
        m.shaft(I,left,top,.18+rx*.04,.045,blackStone.alpha(alpha),6);m.shaft(I,right,top,.18+rx*.04,.045,blackStone.alpha(alpha),6);
        m.shaft(I,left.add(d.scale(.04)),top.add(d.scale(.05)),.025,.008,redFault.alpha(alpha*.94),5);
        m.shaft(I,right.add(d.scale(.04)),top.add(d.scale(.05)),.025,.008,coldEdge.alpha(alpha*.92),5);
        spectralSegment(m,right.add(d.scale(.04)),top.add(d.scale(.05)),.043,alpha*.87,false);
        spectralSegment(m,left.add(d.scale(.04)),top.add(d.scale(.05)),.034,alpha*.72,true);
        for(int i=0;i<4;i++){double t=(age*.033+i*.23)%1,side=i%2==0?1:-1;
            Vec3 p=base.add(across.scale(side*rx*(.22+.39*Math.sin(t*PI)))).add(0,height*(.12+.65*t),0).add(d.scale(-.14-depth*.10));
            Vec3 q=p.add(across.scale(side*rx*.22)).add(d.scale(.95*t+.25)).add(0,.32+.25*t,0);
            soulTendril(m,p,q,.13+rx*.045,alpha*(1-.5*t),age+i*3);}
    }
    static void soulClaw(Mesh m,Vec3 at,Vec3 d,double height,double fade,double age,int seed){
        if(fade<.025||height<.2)return;Vec3 axis=rotate(d,12*Math.sin(seed)),side=rotate(axis,90);
        Vec3 wrist=at.add(0,height*.34,0),palm=wrist.add(axis.scale(.12*height)).add(0,height*.34,0);
        m.shaft(I,at,wrist,height*.17,height*.125,DARK.alpha(fade*.91),8);
        m.shaft(I,wrist,palm,height*.13,height*.19,EMERALD.alpha(fade*.84),8);
        for(int k=0;k<4;k++){Vec3 start=palm.add(side.scale((k-1.5)*height*.10)),knuckle=start.add(0,height*(.26+.04*Math.sin(k)),0).add(axis.scale(.07*height)),tip=knuckle.add(axis.scale(.14*height)).add(0,-.11*height,0);
            m.shaft(I,start,knuckle,height*.047,height*.045,SOUL.alpha(fade*.93),6);m.shaft(I,knuckle,tip,height*.045,.004,SOUL.alpha(fade*.88),6);}
        Vec3 thumb=palm.add(side.scale(height*.19)).add(0,height*.13,0);m.shaft(I,wrist,thumb,height*.062,height*.041,EMERALD.alpha(fade*.92),7);m.shaft(I,thumb,thumb.add(axis.scale(.16*height)).add(0,.12*height,0),height*.042,.002,SOUL.alpha(fade*.94),6);
    }
    static Vec3 chainCurve(Vec3 from,Vec3 to,Vec3 side,double t,double age,double tension){
        double envelope=Math.sin(PI*t),len=from.distanceTo(to);
        double slack=1-tension,sag=Math.min(3.0,.26*len)*Math.pow(slack,1.24)+.055;
        double bowl=4*t*(1-t),wave=envelope*slack;
        // Pull wave travels from target into the hand, then settles. Both
        // endpoints remain exact; curved midsection cannot detach.
        double recoil=envelope*.18*Math.sin(t*8.5+age*.60)*slack;
        return from.lerp(to,t).add(0,-sag*bowl+recoil,0)
            .add(side.scale(wave*(.58+len*.071)*Math.sin(t*5.5+age*.31)));
    }
    static void chain(Mesh m,Vec3 from,Vec3 to,double age,double alpha){chain(m,from,to,age,alpha,.52);}
    static void chain(Mesh m,Vec3 from,Vec3 to,double age,double alpha,double tension){
        if(m.cloud)return;
        double distance=from.distanceTo(to);if(distance<.06||alpha<.02)return;
        int count=Math.min(m.detail?31:21,Math.max(4,(int)(distance*2.12)));
        Vec3 axis=to.subtract(from).normalize(),side=axis.cross(UP).normalize();if(side.lengthSqr()<.01)side=v(1,0,0);
        Vec3 normal=axis.cross(side);
        Paint iron=new Paint(IRON,0x786b7d,252,true),mint=new Paint(WHITE,0xa4ffca,242,true),
            lilac=new Paint(WHITE,0xc5a7db,238,true);
        for(int j=0;j<count;j++){
            double t=(j+.5)/count;Vec3 c=chainCurve(from,to,side,t,age,tension);
            Vec3 tangent=chainCurve(from,to,side,Math.min(1,t+.015),age,tension).subtract(chainCurve(from,to,side,Math.max(0,t-.015),age,tension)).normalize();
            Vec3 localSide=tangent.cross(UP).normalize();if(localSide.lengthSqr()<.01)localSide=side;
            Vec3 localNormal=tangent.cross(localSide).normalize();
            // Each alternating oval remains visible at arena scale: larger
            // dark forged link with a distinct bright mint or lilac edge.
            Vec3 s=j%2==0?localSide:localNormal;int segments=m.detail?10:8;
            double wide=.26+.023*Math.sin(age*.07+j),len=distance/count*.82;
            boolean violet=j%5==0;double pulse=.65+.35*Math.pow(.5+.5*Math.cos(age*.28+j*.53),2)*(.60+.40*tension);
            for(int k=0;k<segments;k++){
                double a=k*TAU/segments,b=(k+1)*TAU/segments;Vec3 p=c.add(tangent.scale(len*Math.cos(a))).add(s.scale(wide*Math.sin(a))),q=c.add(tangent.scale(len*Math.cos(b))).add(s.scale(wide*Math.sin(b)));
                m.shaft(I,p,q,.093,.084,iron.alpha(alpha*.98),7);
                Vec3 off=s.scale(.034*Math.sin((a+b)*.5));m.shaft(I,p.add(off),q.add(off),.033,.029,(violet?lilac:mint).alpha(alpha*.91),5);
                spectralSegment(m,p.add(off),q.add(off),.045,alpha*pulse,violet);
            }
        }
    }
    static void soulPillar(Mesh m,Vec3 p,double width,double height,double alpha,double age,int k){
        if(alpha<.02)return;
        // Low fractured iron/obsidian anchor with drifting cold soul flame;
        // no opaque green pointed cone.
        double h=height*(.52+.10*Math.sin(age*.08+k));
        if(m.cloud){
            for(int j=0;j<4;j++){double t=(age*.038+rand(k,j))%1;Vec3 q=radial(p,v(0,0,1),j*90+age*1.2,width*(.25+.35*t)).add(0,.16+t*h,0);
                m.puff(q,width*(.70+.42*t),h*.19,0x61a17c,alpha*(.54-.29*t),t*2.8+k);}
            m.puff(p.add(0,.20,0),width*2.3,width*.55,0x436c55,alpha*.52,k);return;
        }
        Paint iron=new Paint(IRON,0x3d3048,246,true);
        for(int j=0;j<5;j++){Vec3 a=radial(p,v(0,0,1),j*72+k*11,width*.68).add(0,.07,0),b=a.add(0,width*(.31+.24*rand(k,j)),0);
            m.shaft(I,a,b,width*.28,width*.12,iron.alpha(alpha*.94),6);}
        for(int j=0;j<3;j++){double t=j*2.094+age*.11;Vec3 a=p.add(Math.sin(t)*width*.48,.16,Math.cos(t)*width*.48),b=p.add(Math.sin(t+.9)*width*.5,h*(.68+.19*rand(k,j)),Math.cos(t+.9)*width*.54);
            soulTendril(m,a,b,width*.22,alpha*.93,age+j*2);}
    }
    static void river(Mesh m,Vec3 p,Vec3 axis,double half,double width,double height,double alpha,double age,int seed){
        if(alpha<.025)return;
        Vec3 side=rotate(axis,90);
        // Five physically separated river lanes use exactly their gameplay
        // widths, but are flowing layered bodies, not uniform zigzag walls.
        if(m.cloud){
            for(int j=0;j<8;j++){
                double phase=(j+((age*.035)%1))/8.;Vec3 q=p.add(axis.scale(-half+2*half*phase)).add(0,.18+height*.16,0);
                m.puff(q,width*.78+1.0,height*.28+.28,0x65436b,alpha*.45,j*.44+age*.03);
                if(j%2==0)m.puff(q.add(0,height*.34,0),width*.56,height*.27,0x589780,alpha*.35,j*.65);
            }return;
        }
        Paint deep=new Paint(IRON,0x3e233b,245,true),shade=new Paint(PURPLE,0x694261,220,true),
            surface=new Paint(PURPLE,0xa25b8e,192,true),soul=new Paint(WHITE,0x92f7c6,240,true),lilac=new Paint(WHITE,0xcbabd8,224,true);
        int n=m.detail?34:22;
        double[] spread={-1,-.78,-.42,0,.42,.78,1},rise={.02,.08,.27,.36,.27,.08,.02};
        for(int i=0;i<n;i++){
            double t=i/(double)n,u=(i+1)/(double)n,x=-half+2*half*t,z=-half+2*half*u;
            // rolling, low pressure swell running lengthwise; curved cross
            // section shoulders and receding dark center are visible.
            double pa=.50+.50*Math.sin(x*.56-age*.33+seed),pb=.50+.50*Math.sin(z*.56-age*.33+seed);
            double ha=height*(.55+.35*pa),hb=height*(.55+.35*pb);
            double laneOffsetA=width*(.19*Math.sin(x*.37+seed)+.07*Math.sin(x*.91-age*.09)),laneOffsetB=width*(.19*Math.sin(z*.37+seed)+.07*Math.sin(z*.91-age*.09));
            double wa=width-Math.abs(laneOffsetA),wb=width-Math.abs(laneOffsetB);
            Vec3 A0=p.add(axis.scale(x)).add(side.scale(laneOffsetA)),B0=p.add(axis.scale(z)).add(side.scale(laneOffsetB));
            for(int j=0;j<spread.length-1;j++){
                Vec3 A=A0.add(side.scale(wa*spread[j])).add(0,.09+ha*rise[j],0),
                     B=B0.add(side.scale(wb*spread[j])).add(0,.09+hb*rise[j],0),
                     C=B0.add(side.scale(wb*spread[j+1])).add(0,.09+hb*rise[j+1],0),
                     D=A0.add(side.scale(wa*spread[j+1])).add(0,.09+ha*rise[j+1],0);
                Paint mat=j==0||j==5?deep:j==1||j==4?shade:surface;
                if(j!=0&&j!=5||(i+seed*2)%5!=0)m.quad(I,A,B,C,D,mat.alpha(alpha*(.62+.22*pa)),true);
                // Intermittent spectral pressure on both banks, leaving the
                // dark moving current in the center. No solid neon sheet.
                if(j==0||j==4){
                    double pulse=.60+.40*Math.sin(x*.61-age*.46+j+seed*1.7);
                    if(pulse>.29){Vec3 q=A.lerp(D,.7),r=B.lerp(C,.7);
                        m.shaft(I,q,r,.055,.037,soul.alpha(alpha*pulse),5);
                        spectralSegment(m,q,r,.070,alpha*pulse*.92,false);}
                }
                if(j==2&&i%4==0){
                    Vec3 q=A.lerp(D,.51),r=B.lerp(C,.51);
                    m.shaft(I,q,r,.028,.023,lilac.alpha(alpha*.73),4);
                    spectralSegment(m,q,r,.035,alpha*.70,true);
                }
            }
            // Separate soul waves and wisps rise from the river in staggered
            // clusters. Each occupies its real lane width, never bridging a
            // safe gap, and dissipates before the next directional beat.
            if(i%(m.detail?5:6)==0){
                double j=(i+seed)*.97+age*.15,offset=Math.sin(j)*width*.50;
                Vec3 q=A0.add(side.scale(Math.clamp(offset,-wa*.57,wa*.57))).add(0,.18+ha*.18,0);
                Vec3 high=q.add(axis.scale(.75+.25*Math.sin(j))).add(side.scale(.16*Math.cos(j))).add(0,height*(.40+.23*Math.sin(j)*Math.sin(j)),0);
                soulTendril(m,q,high,.21+height*.035,alpha*.88,age+i+seed);
                Vec3 q2=q.add(side.scale(width*.15)),r=q2.add(axis.scale(.65)).add(0,height*.25,0);
                soulTendril(m,q2,r,.12+height*.026,alpha*.72,age+i+seed+7);
            }
        }
    }
}
