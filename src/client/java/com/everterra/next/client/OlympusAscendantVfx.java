package com.everterra.next.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;
import com.everterra.next.boss.ChronosLaw;
import com.everterra.next.boss.ChaosOriginLaw;
import com.everterra.next.boss.BossGeometry;
import static com.everterra.next.client.OlympusBossRenderer.Frame.*;

/** Ascendant combat effects. No preparatory floor diagrams or shield bubbles:
 * anticipation belongs to the actual boss pose and localized weapon/core glow.
 * During release the geometry itself reveals the damaging lanes/sectors and gaps.
 * The 2048px weapon-authored atlas and curved meshes preserve depth rather than drawing
 * neon debug outlines or repeating the weapon spells. */
final class OlympusAscendantVfx {
    static final Identifier TEXTURE=Identifier.fromNamespaceAndPath("everterra_next","textures/effect/olympus_ascendant_atlas.png");
    static final Identifier CHAOS_TEXTURE=Identifier.fromNamespaceAndPath("everterra_next","textures/effect/chaos_origin_vfx.png");
    static final Identifier TIME_TEXTURE=Identifier.fromNamespaceAndPath("everterra_next","textures/effect/chronos_time_atlas.png");
    private static final double PI=Math.PI,TAU=2*PI;
    private static final Vec3 UP=new Vec3(0,1,0);
    private static final int GOLD=0xffd174,HOT=0xff7745,RED=0xff5e47,WHITE=0xfff7e9,CYAN=0x75efff,BLUE=0x849dff,VIOLET=0xcd94ff,INDIGO=0x7c8cff,DARK=0x0d071a,TEAL=0x9cebe5;
    // Individual time-law signatures. Temporal Collapse is intentionally NOT in this table.
    // Primary metal / secondary energy / hot highlight / near-white core / shadow accent.
    private static final int[][] TIME_PALETTES={
        null,
        {0xffdc15,0xd9f4ff,0xff3c00,0xffffff,0x6948ff}, // glowing time machinery (gold/silver)
        {0x47a8ff,0x37faff,0x7c4aff,0xffffff,0x173b82}, // electric cyan glass
        {0xc9f5ff,0x36d8ff,0x632cff,0xffffff,0x335bff}, // reversed silver/cyan
        {0xe552ff,0x8ab1ff,0xff398d,0xffffff,0x562bff}, // magenta ruptures
        {0xa044ff,0x634aff,0xff45ba,0xffffff,0x4922ba}, // cosmic violet, not brown
        {0xffd900,0x83e5ff,0xff3600,0xffffff,0x6b25ff}, // absolute zero contrast
        {0xcaddff,0x8d4bff,0xff3157,0xffffff,0x513b87}, // decayed silver/crimson, no sand
        {0xe5ceff,0x34f5ff,0xc839ff,0xffffff,0x392cff}, // luminous time loop
        {0xffe000,0xad42ff,0xff3700,0xffffff,0x4e16c0}  // black sun, sharp yellow/gold
    };
    private static int timeTint(int index,int original){
        if(index<=0||index>=TIME_PALETTES.length)return original;
        int[] c=TIME_PALETTES[index];
        return switch(original){
            case GOLD -> c[0];case TEAL,CYAN -> c[1];case HOT,RED -> c[2];
            case WHITE -> c[3];case BLUE,VIOLET,INDIGO -> c[4];default -> original;
        };
    }
    private static int mixRgb(int a,int b,double t){double q=clamp(t);int r=(int)(((a>>16)&255)*(1-q)+((b>>16)&255)*q),g=(int)(((a>>8)&255)*(1-q)+((b>>8)&255)*q),v=(int)((a&255)*(1-q)+(b&255)*q);return (r<<16)|(g<<8)|v;}
    private static Vec3 p(double x,double y,double z){return new Vec3(x,y,z);}
    private static Vec3 side(Vec3 d){return p(-d.z,0,d.x);}
    private static Vec3 turn(Vec3 d,double a){return p(d.x*Math.cos(a)-d.z*Math.sin(a),0,d.x*Math.sin(a)+d.z*Math.cos(a));}
    private static Vec3 radial(Vec3 c,Vec3 d,double a,double r){return c.add(turn(d,a).scale(r));}
    private static double rnd(int k,int i){double x=Math.sin(k*63.315+i*137.671)*14559.7;return x-Math.floor(x);}
    private static double envelope(double t,double start,double end,double in,double out){
        if(t<start||t>=end+out)return 0;
        return (.38+.62*ease((t-start)/Math.max(.25,in)))*(1-ease((t-end)/Math.max(.25,out)));
    }
    static void drawChaosShift(PoseStack.Pose pose,VertexConsumer v,OlympusBossRenderer.Frame f,Vec3 eye){
        if(!f.chaos()||f.chaosShift()<=0)return;M m=new M(pose,v,eye,f.age(),-1);double t=1-f.chaosShift()/18.,fade=Math.sin(Math.PI*clamp(t));Vec3 d=f.direction();
        Vec3 from=f.swapOrigin().subtract(f.pos()).add(0,5,0),to=f.swapDestination().subtract(f.pos()).add(0,5,0);
        m.rift(from,d,2.6,4.5,ease(t*2),fade*.8,73);m.rift(to,d,2.6,4.5,ease(t*2),fade*.9,87);
    }
    static void draw(PoseStack.Pose pose,VertexConsumer v,OlympusBossRenderer.Frame f,Vec3 eye){
        if(!f.casting())return;M m=new M(pose,v,eye,f.age(),f.chaos()?-1:f.attack());
        double t=f.tick()-f.windup(),a=Math.max(0,Math.min(f.active()-1,t)),s=clamp(a/f.active());
        Vec3 o=f.origin().subtract(f.pos()).add(0,.12,0),q=f.target().subtract(f.pos()).add(0,.12,0),d=f.direction(),n=side(d);
        if(f.chaos()){m.chaosOrigin(f,o,q,d);return;}
        if(!f.chaos()&&ChronosLaw.enabled(f.attack())){m.timeLaw(f.attack(),o,q,d,f.tick(),f.gearTargets(),f.pos());return;}
        if(t<0){m.charge(f,d);return;}
        double fade=(.45+.55*ease(t/.85))*(t>=f.active()?1-ease((t-f.active())/Math.min(6.,Math.max(1,f.duration()-f.windup()-f.active()))):1);
        if(fade<=.015)return;
        if(!f.chaos()){
            switch(f.attack()){
                case 9 -> {
                    Vec3 old=f.swapOrigin().subtract(f.pos()).add(0,.12,0),dest=f.swapDestination().subtract(f.pos()).add(0,.12,0);
                    m.timeSkip(old,dest,q,d,a,fade,f.effectCount()>0);
                }
                case 1 -> m.repeatingClock(o,d,a,fade);
                case 2 -> m.hourglassDominion(o,d,s,fade);
                case 3 -> m.reversedTime(o,d,a,fade,f.effectCount());
                case 4 -> m.temporalAnchor(q,o,d,s,fade,f.anchorTriggered());
                case 5 -> {double strike=envelope(a,8,19,.7,4);if(f.counterTriggered()&&strike>.01)m.counterClock(o,d,clamp((a-8)/12.),fade*strike);}
                case 6 -> m.zeroHour(o,d,a,fade);
                case 7 -> m.acceleratedTime(o,d,a,fade);
                case 8 -> m.timeLoop(o,d,a,fade,f.effectCount());
            }
            return;
        }
        switch(f.attack()){
            case 0 -> m.indeterminateRift(o,d,a,fade);
            case 1 -> m.lawDevour(q,d,a,f.effectCount(),fade);
            case 2 -> {
                Vec3 old=f.swapOrigin().subtract(f.pos()).add(0,.12,0),dest=f.swapDestination().subtract(f.pos()).add(0,.12,0);
                m.stateSwap(old,dest,o,d,a,fade,f.effectCount()>0);
            }
            case 3 -> m.dissonantPulse(q,d,a,fade);
            case 4 -> m.acausalFissure(q,d,a,fade);
            case 5 -> m.limitCorrosion(o,d,a,fade);
            case 6 -> m.sectorCollapse(q,d,a,fade);
            case 7 -> m.hollowConstellation(q,d,a,fade);
            case 8 -> m.worldInversion(q,d,a,fade);
        }
    }
    private record M(PoseStack.Pose pose,VertexConsumer v,Vec3 eye,double age,int timeIndex){
        private static final int[][] CHAOS_COLORS={
            {0xfff0bd,0x8ef4d0,0xffffff,0xe8bc59}, {0xe93746,0xff9151,0xffffff,0x74132d},
            {0x6236db,0x60b4ff,0xd6d8ff,0x171026}, {0x3268e9,0x49dff5,0xc9f8ff,0x101d4c},
            {0xb567e9,0xef75b9,0xf1dbff,0x83d8e9}, {0x62775c,0xa5b879,0xd6c8a8,0x252c29},
            {0x205898,0x36ddeb,0xd46aff,0x091530}, {0xf4c761,0xda58ee,0xffffff,0x36ddeb}};
        void chaosOrigin(OlympusBossRenderer.Frame f,Vec3 o,Vec3 t,Vec3 d){
            int i=f.attack(),seed=f.chaosSeed();double a=f.tick();var plan=ChaosOriginLaw.get(i);int[] c=CHAOS_COLORS[plan.category()];
            double fade=ease(a/7.)*(1-ease((a-plan.end()+15)/15.));if(fade<.015)return;
            Vec3[] lock=f.chaosTargets().clone();for(int k=0;k<lock.length;k++)if(lock[k]!=null)lock[k]=lock[k].subtract(f.pos()).add(0,.12,0);
            double warm=ease(a/Math.max(1,plan.warning())),power=Math.min(1.0,.55+f.instability()*.0045);
            Vec3 core=o.add(0,8.1,0);double till=plan.impacts()[0];
            if(f.instability()>50)orbitDebris(core,d,5.2+power,a*.04,fade*.65,c,Math.min(12,4+f.instability()/12));
            // An independent volumetric signature per ability, with no Chronos dial/gear geometry.
            switch(i){
                case 0->planetSystem(core,d,4.0+warm*1.8,5,a*.08,fade,c,false);
                case 1->{Vec3 sky=o.lerp(t,.4).add(0,22,0);primordialOrb(sky,d,6.0*(1-ease((a-45)/110.)),a*.045,fade,c,seed,true);}
                case 2->{for(int k=0;k<4;k++){double ang=k*TAU/4+a*.028;Vec3 p=radial(core,d,ang,4.7).add(0,Math.sin(a*.10+k)*1.0,0);mutableSeed(p,d,1.3,a+k*17,fade,c);}}
                case 3->{primordialOrb(core,d,2.0+2.9*warm,a*.055,fade,c,seed,true);}
                case 4->{for(int k=0;k<8;k++){double ang=k*TAU/8+a*.023;Vec3 end=radial(o,d,ang,17).add(0,3.5+Math.sin(a*.04+k)*1.8,0);curvedTendril(core,end,d,1.6,fade,CHAOS_COLORS[k][0],seed+k);}}
                case 5->{Vec3 sky=o.lerp(t,.4).add(0,23,0);planetSystem(sky,d,9.5*warm,8,a*.05,fade,c,true);primordialOrb(sky,d,3.0+2.1*warm,-a*.03,fade,c,seed,true);}
                case 6->{for(int k=0;k<3;k++){Vec3 at=radial(core,d,k*TAU/3+a*.045,6.0);rift(at,turn(d,k+a*.025),1.65,3.8,warm,fade*.72,seed+k);}}
                case 7->{Vec3 at=t.add(0,5.0,0);eventHorizon(at,d,5.3,16,warm,fade,.85,0x67bfff);orbitDebris(at,d,9+3*warm,-a*.085,fade,c,18);}
                case 8->{for(int k=0;k<plan.locked();k++)if(lock[k]!=null&&a>=ChaosOriginLaw.lockTick(i,k)&&a<plan.impacts()[k]+7){Vec3 cen=lock[k].add(0,3,0);waveShell(cen,d,6.5,0,TAU,a*.025,fade*.48,c[1]);orbitDebris(cen,d,4.2,a*.08,fade,c,10);}}
                case 9->{for(int k=0;k<3;k++){Vec3 at=ChaosOriginLaw.pattern(o,t,d,k,seed,13).add(0,5,0);Vec3 toward=turn(d,k*TAU/3);rift(at.add(toward.scale(3*(1-warm))),toward,5.7,6.4,warm,fade*.9,seed+k);rift(at.subtract(toward.scale(3*(1-warm))),toward.scale(-1),3.2,5.4,warm,fade*.6,seed+k+9);}}
                case 10->{for(int k=0;k<4;k++){Vec3 at=ChaosOriginLaw.pattern(o,t,d,k,seed,10);double real=k==Math.floorMod(seed+(a>plan.impacts()[0]?1:0),3)?1:.42;rift(at.add(0,4.5,0),turn(d,k),2.5,5,warm,fade*real,seed+k);ghostAvatar(at,turn(d,k),fade*real,c);}}
                case 11->{Vec3 at=t.add(0,18,0);abyssWound(at,d,11*warm,a,fade,c,seed);for(int k=0;k<3;k++)eventHorizon(radial(t,d,k*TAU/3,10).add(0,2.4,0),d,2.8,7,warm,fade*.7,.4,c[0]);}
                case 12->{cosmicSea(o,d,30*warm,a,fade,c,seed);primordialOrb(core,d,2.7,a*.09,fade*.75,c,seed,false);}
                case 13->{for(int k=0;k<3;k++){Vec3 at=radial(core,d,k*TAU/3+a*.012,7.0).add(0,2,0);lawGlyph(at,d,2.8,a*.036+k,fade,c,k);}}
                case 14->{Vec3 previous=core;for(int k=0;k<lock.length;k++)if(lock[k]!=null&&a<plan.impacts()[k]+10){Vec3 at=lock[k].add(0,2.1,0);curvedTendril(previous,at,d,.7,fade,c[2],seed+k);lawGlyph(at,d,1.3,a*.06,fade,c,k);previous=at;}}
                case 15->{for(int k=0;k<4;k++){Vec3 dir=turn(d,k*PI/4);double yes=k==Math.floorMod(seed,4)?1:.38*(1-ease((a-54)/19.));for(int n=0;n<4;n++)angularWave(o,dir,4,28,n*PI/2+Math.floorMod(k==Math.floorMod(seed,4)?seed:k,2)*PI/4,n*PI/2+Math.floorMod(k==Math.floorMod(seed,4)?seed:k,2)*PI/4+PI/4,1.8,11,c[k%4],fade*yes*.56);}}
                case 16->{for(int k=0;k<3;k++){Vec3 at=radial(o,d,k*TAU/3+a*.025,12+k*3);primordialOrb(at.add(0,3.0,0),d,4.4,a*.06,fade*.77,c,seed+k,false);}}
                case 17->{for(int k=0;k<4;k++){double ang=k*TAU/4+a*.025;Vec3 at=radial(core,d,ang,7.0);spectralHand(at,turn(d,ang),2.6,fade,c);}}
                case 18->{primordialOrb(core,d,5.3*warm,a*.045,fade,c,seed,true);for(int k=0;k<25;k++){double a0=k*TAU/25+a*.01;Vec3 at=radial(o,d,a0,12+15*rnd(seed,k)).add(0,1+10*warm*rnd(k,seed),0);shard(at,UP,1.2*(1-warm*.65),2.6*(1-warm*.60),12,c[k%4],fade*.78);}}
                case 19->{for(int k=0;k<plan.locked();k++)if(lock[k]!=null){double e=clamp((a-ChaosOriginLaw.lockTick(i,k))/29.);if(a<plan.impacts()[k]+10)voidFlower(lock[k].add(0,.5,0),d,6.1,e,fade,c);}}
                case 20->{for(int k=0;k<4;k++){double ang=k*TAU/4+a*.055,r=11*(1-.50*warm);Vec3 at=radial(core,d,ang,r);int[] x=CHAOS_COLORS[k%2==0?0:1];primordialOrb(at,d,3.5,-a*.1,fade,x,seed+k,true);}}
                case 21->{for(int k=0;k<4;k++){double end=plan.impacts()[k];if(a<end+12){Vec3 at=o.add(0,6+k*3.4,0);lawGlyph(at,d,4.5+k*.6,a*.026*(k%2==0?1:-1),fade*(1-ease((a-end)/12.)),c,k);}}}
                case 22->{planetSystem(core,d,4+8*warm,8,a*.05,fade,c,true);waveShell(o,d,Math.max(2,36*ease(a/188.)),0,TAU,a*.03,fade*.22,c[1]);}
                case 23->{double r=18+42*ease(a/95.);waveShell(o,d,r,0,TAU,a*.025,fade*.20,c[3]);abyssWound(o.add(0,23,0),d,13*warm,a,fade,c,seed);cosmicSea(o,d,36,a*.8,fade*.65,CHAOS_COLORS[6],seed);planetSystem(core,d,9+5*warm,8,a*.044,fade*.79,c,true);}
            }
            // Each warning and impact uses identical server geometry, including safe wedges.
            for(int k=0;k<plan.impacts().length;k++){
                int hit=plan.impacts()[k];double warning=k<plan.locked()?ChaosOriginLaw.lockTick(i,k):hit-(i==23?80:i%6==5?60:34);
                if(a<warning||a>hit+17)continue;
                var zones=ChaosOriginLaw.zones(i,k,o,t,d,lock,seed);double prog=clamp((a-warning)/(hit-warning));
                for(var z:zones){
                    if(a<hit){zoneTelegraph(z,d,prog,fade,c[0]);if(k<plan.locked()&&i!=8&&i!=19)targetedObject(i,z.center(),d,prog,fade,c,seed+k);}
                    else {double dt=a-hit,alpha=fade*(1-ease(dt/17.));double rr=z.radius();
                        if(dt<8)zoneTelegraph(z,d,1,alpha,c[2]);
                        for(double[] span:dangerSpans(z)){
                            double r0=Math.max(z.inner(),rr*(.3+.7*ease(dt/12.)));
                            angularWave(z.center(),z.gap(),Math.max(z.inner(),r0-1.0),Math.max(z.inner()+.2,r0),span[0],span[1],2.2+Math.sin(dt/17.*PI)*3.0,11,c[0],alpha*.92);
                            waveShell(z.center(),z.gap(),r0,span[0],span[1],a*.02,alpha*.62,c[1]);
                            if(dt<12){double outer=Math.max(z.inner()+.3,r0*.95);angularWave(z.center(),z.gap(),Math.max(z.inner(),outer-.48),outer,span[0],span[1],3.6+2.4*Math.sin(dt/12.*PI),14,c[2],alpha*.46);double mid=Math.max(z.inner()+.3,r0*.72);waveShell(z.center(),z.gap(),mid,span[0],span[1],-a*.04,alpha*.40,c[3]);}
                        }
                        fragments(z.center(),d,rr,dt/17.,alpha,11,c[2],eye.distanceTo(z.center())<32?22:10,seed+k);
                        if(i==1||i==5||i==21||i==23)primordialOrb(z.center().add(0,1.5,0),d,Math.min(rr,5.3)*(1-ease(dt/12.)),a*.08,alpha*.94,c,seed+k,false);
                    }
                }
            }
        }
        double[][] dangerSpans(ChaosOriginLaw.Zone z){if(z.sectors()>0){double[][] spans=new double[z.sectors()/2][2];int n=0;for(int k=0;k<z.sectors();k++)if((k&1)==z.parity())spans[n++]=new double[]{k*TAU/z.sectors(),(k+1)*TAU/z.sectors()};return spans;}double gap=Math.toRadians(z.gapDegrees());return new double[][]{{gap,TAU-gap}};}
        void zoneTelegraph(ChaosOriginLaw.Zone z,Vec3 d,double p,double fade,int color){double r=z.radius();for(double[] span:dangerSpans(z)){
            double a=span[0],b=span[1];angularWave(z.center(),z.gap(),Math.max(0,r-.22),r+.1,a,b,.20+.35*p,11,color,fade*.92);
            if(z.inner()>0)angularWave(z.center(),z.gap(),Math.max(0,z.inner()-.16),z.inner()+.10,a,b,.15,11,color,fade*.72);
            int n=Math.max(3,(int)((b-a)*5));for(int j=0;j<n;j++){double ang=a+(b-a)*j/n;Vec3 A=radial(z.center(),z.gap(),ang,r-.34).add(0,.15,0),B=radial(z.center(),z.gap(),ang,r+.09).add(0,.65+.45*p,0);crest(A,B,.07,WHITE,fade*.82);}
        }}
        /** A dense core with a high-resolution, fractured irregular surface. Light is limited to veins, rims and debris, not the whole mass. */
        void primordialOrb(Vec3 c,Vec3 d,double r,double spin,double alpha,int[] colors,int seed,boolean major){
            if(r<.10||alpha<.025||eye!=null&&eye.distanceTo(c)<r+.32)return;
            boolean near=eye==null||eye.distanceTo(c)<28;boolean tiny=r<1.8;int N=near?(major?36:tiny?16:22):(major?20:14),M=near?(major?18:tiny?9:12):9;
            int shadow=0x1d132e,deep=0x574371,accent=colors[1],edge=colors[0];
            // Closed irregular dark celestial matter; subtly illuminated faceted ridges.
            for(int j=0;j<M;j++)for(int k=0;k<N;k++){
                double a=-PI/2+j*PI/M,b=-PI/2+(j+1)*PI/M,x=k*TAU/N+spin,y=(k+1)*TAU/N+spin;
                Vec3 A=orbPoint(c,r,a,x,seed),B=orbPoint(c,r,a,y,seed),C=orbPoint(c,r,b,y,seed),D=orbPoint(c,r,b,x,seed);
                double lum=.37+.46*Math.pow(.5+.5*Math.sin(j*1.8+k*.9+seed),2);
                double nebula=.5+.5*Math.sin(x*3+rnd(seed,4)*6+a*5);
                int tint=mixColor(shadow,deep,lum);tint=mixColor(tint,edge,.055+.17*Math.pow(nebula,4));
                if((j*7+k*31+seed)%23==0)tint=mixColor(deep,edge,.39);
                quad(A,B,C,D,k/(double)N,j/(double)M,(k+1.)/N,(j+1.)/M,10,tint,alpha*.99);
                // Asymmetric discontinuous crack network clinging to surface, not a ring.
                if((j*13+k*7+seed)%17==0){Vec3 U=A.lerp(C,.23),V=B.lerp(D,.6);crest(U,V,Math.max(.017,r*.037),mixColor(accent,WHITE,.30),alpha*.96);if(major)crest(U,U.lerp(D,.7),Math.max(.014,r*.020),WHITE,alpha*.85);}
            }
            // Visible torn energy channels across the dark mass, not a glowing solid sphere.
            int cracks=major?(near?10:5):(near&&!tiny?5:3);
            for(int j=0;j<cracks;j++){double lon=j*TAU/cracks+spin+.27*rnd(seed,j),lat=-1.1+2.2*rnd(j,seed);Vec3 prev=orbPoint(c,r*1.015,lat,lon,seed);
                for(int k=1;k<=7;k++){double u=k/7.;Vec3 next=orbPoint(c,r*1.017,lat+.65*u*Math.sin(j*1.9+seed),lon+u*.7+.08*Math.sin(k*2+seed),seed);
                    crest(prev,next,r*(.017+.014*Math.sin(u*PI)),mixColor(accent,WHITE,.24),alpha*.95);if(k%3==0)crest(prev,next,r*.010,WHITE,alpha*.91);prev=next;}
            }
            int layers=major?3:2;
            for(int axis=0;axis<layers;axis++){
                Vec3 u=turn(d,spin*(axis%2==0?1:-1)+axis*1.73),v=side(u).scale(.76-axis*.08).add(0,.65+axis*.15,0).normalize();
                double rad=r*(1.14+axis*.25),width=r*(.053+axis*.025);int steps=near?(major?32:tiny?14:20):14;
                for(int k=0;k<steps;k++){if((k+axis*2+seed)%8==1||(k+seed)%13==0)continue;
                    double a=k*TAU/steps+spin*(axis%2==0?1:-1),b=(k+.77)*TAU/steps+spin*(axis%2==0?1:-1);
                    Vec3 A=c.add(u.scale(rad*Math.cos(a))).add(v.scale(rad*Math.sin(a))),B=c.add(u.scale(rad*Math.cos(b))).add(v.scale(rad*Math.sin(b)));
                    tube(A,B,width,10,0x17101f,alpha*.93,5,.14);
                    crest(A.add(v.scale(width*.32)),B.add(v.scale(width*.32)),width*.25,axis==0?accent:edge,alpha*.65);
                }
            }
            int debris=major?(near?22:11):(near&&!tiny?8:4);
            for(int k=0;k<debris;k++){double a=k*TAU/debris+spin*(k%2==0?1:-1),rad=r*(1.3+.35*rnd(seed,k));Vec3 at=radial(c,d,a,rad).add(0,r*.83*Math.sin(a*2+k*.4+spin),0);
                Vec3 axis=UP.add(turn(d,a).scale(.7));double size=r*(.065+.065*rnd(k,seed));
                shard(at,axis,size,size*2.6,10,0x151027,alpha*.96);crest(at.subtract(axis.scale(size*.60)),at.add(axis.scale(size*.60)),size*.16,k%3==0?WHITE:accent,alpha*.82);
            }
        }
        Vec3 orbPoint(Vec3 c,double r,double a,double b,int seed){double h=.052*Math.sin(a*7+b*7+seed)+.028*Math.sin(b*13-a*8)+.014*Math.sin(a*23+b*19+seed);double q=r*(1+h);return c.add(Math.cos(a)*q*Math.cos(b),Math.sin(a)*q,Math.cos(a)*q*Math.sin(b));}
        int mixColor(int a,int b,double t){int R=(int)(((a>>16)&255)*(1-t)+((b>>16)&255)*t),G=(int)(((a>>8)&255)*(1-t)+((b>>8)&255)*t),B=(int)((a&255)*(1-t)+(b&255)*t);return R<<16|G<<8|B;}
        void planetaryBody(Vec3 c,Vec3 d,double r,double spin,double fade,int[] colors){primordialOrb(c,d,r*1.18,spin,fade,colors,(int)(c.x*97+c.z*43),false);}
        void planetSystem(Vec3 c,Vec3 d,double r,int count,double spin,double fade,int[] color,boolean huge){if(r<.2)return;primordialOrb(c,d,huge?3.3:1.7,spin,fade,color,31,true);for(int k=0;k<count;k++){double a=k*TAU/count+spin*(k%2==0?1:-1),rr=r*(.68+.32*(k%3)/2.);Vec3 at=radial(c,d,a,rr).add(0,Math.sin(a*(1+k%3))*(1.3+r*.23),0);planetaryBody(at,turn(d,a),.62+(huge?.27:.13)*(k%4),spin,fade,color);}}
        void orbitDebris(Vec3 c,Vec3 d,double r,double spin,double fade,int[] colors,int count){for(int j=0;j<count;j++){double ang=j*TAU/count+spin*(j%2==0?1:-1),rr=r*(.74+.26*rnd(j,33));Vec3 p=radial(c,d,ang,rr).add(0,Math.sin(ang*(1+j%3))*r*.27,0);shard(p,UP.add(turn(d,ang)),.17+.15*(j%3),.55+.27*(j%4),12,colors[j%4],fade*.88);}}
        void shatteredOrb(Vec3 c,Vec3 d,double r,double spin,double fade,int[] colors){for(int k=0;k<15;k++){double ang=k*TAU/15+spin;Vec3 at=radial(c,d,ang,r).add(0,Math.sin(k*2.3)*r*.65,0);shard(at,UP.add(turn(d,ang)),.55+.25*rnd(k,13),1.7+1.4*rnd(k,9),12,colors[k%4],fade*.94);}}
        void mutableSeed(Vec3 c,Vec3 d,double r,double tick,double fade,int[] color){primordialOrb(c,d,r*.9,tick*.04,fade,color,(int)tick,false);for(int k=0;k<7;k++){double a=k*TAU/7+tick*.04;Vec3 p=radial(c,d,a,r*(.8+.4*Math.sin(tick*.08+k))).add(0,Math.sin(tick*.10+k)*r*.7,0);tube(c,p,.15,12,color[k%4],fade*.85,5,0);shard(p,UP.add(turn(d,a)),.28,.9,12,color[k%4],fade*.95);}}
        void curvedTendril(Vec3 from,Vec3 to,Vec3 d,double bend,double fade,int color,int seed){Vec3 last=from;for(int k=1;k<=18;k++){double u=k/18.;Vec3 next=from.lerp(to,u).add(side(d).scale(Math.sin(u*PI*2+seed*.2)*bend*Math.sin(u*PI))).add(0,Math.sin(u*PI)*bend,0);tube(last,next,.15+.13*Math.sin(u*PI),11,color,fade*.83,5,0);crest(last,next,.10,WHITE,fade*.8);last=next;}}
        void waveShell(Vec3 c,Vec3 d,double r,double start,double end,double spin,double fade,int color){
            if(r<.20||fade<.025)return;
            int N=eye.distanceTo(c)<38?Math.max(28,(int)((end-start)*12)):Math.max(12,(int)((end-start)*5));int M=eye.distanceTo(c)<30?8:5;
            double height=r*.45;
            for(int j=0;j<N;j++)for(int k=0;k<M;k++){
                double a=start+(end-start)*j/N,b=start+(end-start)*(j+1.)/N,u=k*PI/2/M,v=(k+1.)*PI/2/M;
                double h=height*(.94+.06*Math.sin(a*5+spin)),H=height*(.94+.06*Math.sin(b*5+spin));
                Vec3 A=radial(c,d,a,r*Math.cos(u)).add(0,h*Math.sin(u),0),B=radial(c,d,b,r*Math.cos(u)).add(0,H*Math.sin(u),0),
                     C=radial(c,d,b,r*Math.cos(v)).add(0,H*Math.sin(v),0),D=radial(c,d,a,r*Math.cos(v)).add(0,h*Math.sin(v),0);
                double f=j/(double)N,F=(j+1.)/N,q=k/(double)M,Q=(k+1.)/M;
                double sw=.5+.5*Math.sin(a*8-spin+u*5),density=(.20+.25*sw)*Math.sin(PI*(.12+.83*q));
                double local=near(A,C,1.1);
                int tint=mixColor(color,WHITE,.12+.28*sw);
                // Continuous shell-space UV instead of repeated rectangular
                // panels. Dark transparent material reveals the boss behind it.
                quad(A,B,C,D,f,q,F,Q,13,tint,fade*density*local);
                if(j%6==0&&k%2==0)crest(A,D,.075,mixColor(color,WHITE,.34),fade*.62);
                if(k==0&&j%4!=3)crest(A,B,.065+.04*sw,mixColor(color,WHITE,.55),fade*.78);
            }
        }
        void cosmicSea(Vec3 c,Vec3 d,double r,double tick,double fade,int[] color,int seed){
            if(r<1)return;int N=48,M=8;
            for(int j=0;j<N;j++)for(int k=0;k<M;k++){
                double a=j*TAU/N,b=(j+1)*TAU/N,r1=r*k/M,r2=r*(k+1.)/M;
                Vec3 A=seaP(c,d,a,r1,tick),B=seaP(c,d,b,r1,tick),C=seaP(c,d,b,r2,tick),D=seaP(c,d,a,r2,tick);
                double f=j/(double)N,F=(j+1.)/N,q=k/(double)M,Q=(k+1.)/M,sw=.5+.5*Math.sin(a*4+q*19-tick*.07);
                quad(A,B,C,D,f,q,F,Q,8,mixColor(color[0],color[1],sw),fade*(.26+.18*sw)*near(A,C,.48));
                if(k%2==0&&j%5!=4)crest(D,C,.085,mixColor(color[1],WHITE,.47),fade*(.38+.36*sw));
            }
        }
        Vec3 seaP(Vec3 c,Vec3 d,double a,double r,double tick){return radial(c,d,a,r).add(0,.72+.72*Math.sin(r*.6-tick*.11+a*3)+.43*Math.cos(a*6+tick*.07),0);}
        void lawGlyph(Vec3 at,Vec3 d,double r,double spin,double fade,int[] c,int seed){for(int j=0;j<3;j++){Vec3 axis=turn(d,spin*(j%2==0?1:-1)+j*1.5),u=side(axis).scale(.7).add(0,.72,0).normalize();double rr=r*(1+j*.16);for(int k=0;k<6;k++){double a=k*TAU/6+spin,b=(k+1)*TAU/6+spin;Vec3 A=at.add(axis.scale(rr*Math.cos(a))).add(u.scale(rr*Math.sin(a))),B=at.add(axis.scale(rr*Math.cos(b))).add(u.scale(rr*Math.sin(b)));tube(A,B,.13,12,c[j%4],fade*.9,5,0);}}sphere(at,r*.27,2,c[2],fade*.85,.1);}
        void ghostAvatar(Vec3 p,Vec3 d,double fade,int[] c){Vec3 body=p.add(0,5.0,0);shard(body,UP,.96,3.4,13,c[0],fade*.65);sphere(body.add(0,2.4,0),.78,10,c[2],fade*.74,.1);for(int i=0;i<2;i++){int sign=i==0?-1:1;Vec3 hand=body.add(side(d).scale(sign*2.8)).add(0,-.7,0);tube(body,hand,.23,13,c[1],fade*.74,6,0);shard(hand,UP,.42,1.2,13,c[2],fade*.82);}}
        void spectralHand(Vec3 c,Vec3 d,double r,double fade,int[] colors){sphere(c,r*.43,13,colors[0],fade*.72,.17);for(int k=0;k<5;k++){Vec3 A=c.add(side(d).scale((k-2)*r*.28)),B=A.add(UP.scale(r*.82)),C=B.add(d.scale(r*.62));tube(A,B,r*.13,13,colors[k%4],fade*.84,6,0);tube(B,C,r*.095,13,colors[2],fade*.88,6,0);shard(C,d,r*.09,r*.26,11,WHITE,fade*.9);}}
        void abyssWound(Vec3 at,Vec3 d,double r,double a,double fade,int[] c,int seed){if(r<.3)return;sphere(at,r*.51,10,0x080512,fade*.88,.15);for(int k=0;k<11;k++){double ang=k*TAU/11-a*.025;Vec3 A=radial(at,d,ang,r*.6).add(0,Math.sin(ang)*r*.5,0),B=radial(at,d,ang+.35,r*1.1).add(0,Math.sin(ang+.35)*r*.38,0);curvedTendril(A,B,d,2.0,fade,c[k%4],seed+k);}orbitDebris(at,d,r*1.14,a*.035,fade,c,18);}
        void voidFlower(Vec3 c,Vec3 d,double r,double u,double fade,int[] color){sphere(c.add(0,1.0,0),.8+u*.65,10,0x080512,fade*.94,.1);for(int k=0;k<7;k++){double ang=k*TAU/7;Vec3 p=c.add(0,.3,0);for(int j=1;j<=10;j++){double t=j/10.,width=(.2+Math.sin(t*PI)*1.4)*u;Vec3 q=radial(c,d,ang+.25*Math.sin(t*PI),r*t*u).add(0,Math.sin(t*PI)*3.7*u,0);Vec3 side=turn(d,ang+PI/2).scale(width);quad(p.subtract(side),p.add(side),q.add(side),q.subtract(side),0,0,1,1,14,color[0],fade*.79);crest(p.add(side),q.add(side),.10,color[2],fade*.91);p=q;}}}
        void targetedObject(int i,Vec3 c,Vec3 d,double p,double fade,int[] color,int seed){
            // Each body's descent is tied exclusively to the already-locked
            // server target and impact tick. Late acceleration adds visual
            // weight without moving the landing point or changing hitboxes.
            double fall=Math.pow(clamp(p),2.10),y=17*(1-fall)+.8;
            Vec3 at=c.add(0,y,0);
            switch(i){
                case 0,5->{fallingCelestial(at,d,1.42+.62*p,age*.075+seed*.4,p,fade,color,seed,false);fallWake(at,d,1.42+.62*p,4.8+2.1*p,age*.07,p,fade,color,seed);}
                case 1->{fallingCelestial(at,d,1.61+.73*p,age*.105+seed*.7,p,fade,color,seed,true);fallWake(at,d,1.7+p*.7,7.0+3.1*p,age*.085,p,fade,color,seed);}
                case 2->mutableSeed(c.add(0,1.1+2*p,0),d,1.4+1.7*p,age,fade,color);
                case 6->rift(c.add(0,3.7,0),turn(d,seed*.3),2.2,4.4,ease(p),fade,seed);
                case 14->lawGlyph(c.add(0,2.5,0),d,1.9,age*.08,fade,color,seed);
                case 17->{descendingHand(at,d,2.9,p,fade,color,seed);fallWake(at,d,2.0,5.5+2*p,age*.06,p,fade,color,seed);}
                case 23->{fallingCrystal(at,d,1.62+.29*p,3.4+1.0*p,age*.11+seed,p,fade,color,seed);fallWake(at,d,1.55,7.6+3*p,age*.09,p,fade,color,seed);}
            }
        }
        // A layered, closed, irregular stone with a heavier downward nose,
        // rotating fractured surface, distinct hot seams and small glowing
        // material ejection. Dark mass remains 80% of its silhouette.
        Vec3 meteorPoint(Vec3 c,Vec3 d,double r,double lat,double lon,double spin,int seed){
            double noise=.12*Math.sin(lat*6+lon*5+seed*.57)+.07*Math.cos(lon*9-lat*7+seed)+.035*Math.sin(lon*13+lat*15);
            double rr=r*(1+noise),a=lon+spin,b=lat+.10*Math.sin(spin*.75+seed);
            Vec3 side=side(d);double oval=.81+.15*Math.cos(lon*2+seed);
            double x=Math.cos(b)*Math.cos(a)*rr*oval,z=Math.cos(b)*Math.sin(a)*rr*.91;
            double yy=Math.sin(b)*rr*1.13;
            return c.add(d.scale(x)).add(side.scale(z)).add(0,yy,0);
        }
        void fallingCelestial(Vec3 c,Vec3 d,double r,double spin,double progress,double fade,int[] colors,int seed,boolean ruin){
            if(r<.10||fade<.02||eye!=null&&eye.distanceTo(c)<r+.32)return;
            boolean close=eye==null||eye.distanceTo(c)<32;int N=close?22:14,M=close?12:8;
            int base=ruin?0x160e18:0x18142b,stone=ruin?0x493035:0x3d3a69,hot=ruin?0xff642c:colors[1],edge=ruin?0xffcf83:colors[0];
            for(int j=0;j<M;j++)for(int k=0;k<N;k++){
                double a=-PI/2+j*PI/M,b=-PI/2+(j+1.)*PI/M,x=k*TAU/N,y=(k+1.)*TAU/N;
                Vec3 A=meteorPoint(c,d,r,a,x,spin,seed),B=meteorPoint(c,d,r,a,y,spin,seed),C=meteorPoint(c,d,r,b,y,spin,seed),D=meteorPoint(c,d,r,b,x,spin,seed);
                double relief=.23+.66*rnd(seed+j*19,k*7+31);
                int tint=mixColor(base,stone,relief);quad(A,B,C,D,k/(double)N,j/(double)M,(k+1.)/N,(j+1.)/M,14,tint,fade*.98);
                if((j*11+k*5+seed)%19==0){
                    Vec3 A0=A.lerp(C,.24),B0=B.lerp(D,.66);
                    cosmicCrest(A0,B0,Math.max(.025,r*.047),hot,fade*.95);
                    if(close)cosmicCrest(A0,A0.lerp(D,.65),Math.max(.016,r*.026),edge,fade*.80);
                }
            }
            // Hot leading bow, deliberately fragmented; never a pale shell.
            int arcs=close?12:7;for(int j=0;j<arcs;j++){
                double a=j*TAU/arcs+spin*.17;
                Vec3 A=radial(c,d,a,r*.73).add(0,-r*.64,0),B=radial(c,d,a+.25,r*.85).add(0,-r*.36,0);
                cosmicCrest(A,B,r*(.025+.035*progress),j%4==0?WHITE:hot,fade*.93);
            }
            for(int j=0;j<(close?8:4);j++){
                double a=j*TAU/8+spin;Vec3 at=radial(c,d,a,r*(1.06+.23*rnd(seed,j))).add(0,.42*r+1.5*progress*rnd(j,seed),0);
                shard(at,UP.add(turn(d,a).scale(.4)),r*.07,r*.29,14,stone,fade*.93);
                cosmicCrest(at,at.add(0,r*.34,0),r*.036,j%3==0?edge:hot,fade*.85);
            }
        }
        // Smooth, connected tapered wake sheets, built behind the falling mass
        // with an emissive central filament and a wider colored envelope.
        void fallWake(Vec3 c,Vec3 d,double r,double length,double spin,double progress,double fade,int[] color,int seed){
            boolean close=eye==null||eye.distanceTo(c)<38;int n=close?24:12;
            for(int stream=0;stream<3;stream++){Vec3 prev=null;double w0=0;
                for(int j=0;j<=n;j++){
                    double u=j/(double)n,a=stream*TAU/3+u*3.2+spin,rad=r*(.63*(1-u)+.13);
                    Vec3 P=radial(c,d,a,rad).add(0,r*.40+u*length,0);double w=r*(.18*(1-u)+.025);
                    if(prev!=null){Vec3 lateral=turn(d,a+PI/2);
                        Vec3 A=prev.add(lateral.scale(w0)),B=P.add(lateral.scale(w)),C=P.subtract(lateral.scale(w)),D=prev.subtract(lateral.scale(w0));
                        quad(A,B,C,D,0,j/(double)n,1,(j+1.)/n,13,color[(stream+1)%3],fade*.64*(1-u));
                        cosmicCrest(prev,P,w*.28,stream==0?WHITE:color[stream%3],fade*.90*(1-u));
                    }prev=P;w0=w;
                }
            }
        }
        void fallingCrystal(Vec3 c,Vec3 d,double r,double height,double spin,double progress,double fade,int[] color,int seed){
            Vec3 axis=UP.add(turn(d,spin*.45).scale(.24)).normalize(),u=turn(d,spin),w=axis.cross(u).normalize();u=w.cross(axis).normalize();
            int N=eye==null||eye.distanceTo(c)<32?10:6;
            Vec3 bottom=c.subtract(axis.scale(height*.54)),top=c.add(axis.scale(height*.52));
            for(int j=0;j<N;j++){
                double a=j*TAU/N,b=(j+1.)*TAU/N,ra=r*(.78+.2*rnd(seed,j)),rb=r*(.78+.2*rnd(seed,(j+1)%N));
                Vec3 A=c.add(u.scale(Math.cos(a)*ra)).add(w.scale(Math.sin(a)*ra)).add(axis.scale(-height*.13)),B=c.add(u.scale(Math.cos(b)*rb)).add(w.scale(Math.sin(b)*rb)).add(axis.scale(-height*.13)),
                     C=c.add(u.scale(Math.cos(b)*rb*.76)).add(w.scale(Math.sin(b)*rb*.76)).add(axis.scale(height*.24)),D=c.add(u.scale(Math.cos(a)*ra*.76)).add(w.scale(Math.sin(a)*ra*.76)).add(axis.scale(height*.24));
                int dark=mixColor(0x1a1027,0x51456b,.26+.38*rnd(seed,j*3));
                quad(bottom,A,B,B,0,0,1,1,14,dark,fade*.98);quad(A,B,C,D,0,0,1,1,14,dark,fade*.98);quad(D,C,top,top,0,0,1,1,14,dark,fade*.98);
                if(j%2==0){cosmicCrest(bottom,A,r*.039,color[j%3],fade*.92);cosmicCrest(A,D,r*.050,WHITE,fade*.82);cosmicCrest(D,top,r*.030,color[2],fade*.90);}
            }
            // Core glows through cracks; rotating detached fragments lag
            // behind and keep the shard looking like a torn piece of reality.
            for(int j=0;j<5;j++){double a=spin+j*TAU/5;Vec3 P=c.add(u.scale(Math.cos(a)*r*1.16)).add(w.scale(Math.sin(a)*r*1.16)).add(axis.scale(height*.14*(j-2)));shard(P,axis,.10*r,.38*r,12,color[j%3],fade*.83);}
        }
        void descendingHand(Vec3 c,Vec3 d,double r,double p,double fade,int[] color,int seed){
            double spin=age*.04+seed*.35;Vec3 across=side(turn(d,spin)),axis=UP;
            sphere(c,r*.43,13,color[0],fade*.78,.13);tube(c.add(0,r*.25,0),c.add(0,r*1.05,0),r*.25,13,color[1],fade*.70,10,.15);
            for(int i=0;i<5;i++){
                double f=(i-2)/2.,len=r*(.80-.15*Math.abs(f)),grip=.20+.64*ease(p);
                Vec3 A=c.add(across.scale(f*r*.39)).add(0,-r*.31,0),
                    B=A.add(across.scale(f*r*.21)).add(0,-len*.51,0).add(d.scale(r*.11)),
                    C=B.add(across.scale(-f*r*.18*grip)).add(0,-len*.37,0).add(d.scale(r*.29*grip));
                tube(A,B,r*.10,13,color[1],fade*.85,8,.10);sphere(B,r*.105,13,color[0],fade*.75,.05);tube(B,C,r*.07,13,color[1],fade*.82,7,.10);cosmicCrest(A,B,r*.032,WHITE,fade*.82);cosmicCrest(B,C,r*.025,color[2],fade*.87);
            }
        }
        double near(Vec3 a,Vec3 b,double width){
            if(eye==null)return 1;Vec3 ab=b.subtract(a);double f=ab.lengthSqr()<.00001?0:clamp(eye.subtract(a).dot(ab)/ab.lengthSqr());
            return ease((eye.distanceTo(a.add(ab.scale(f)))-width*.65-.40)/1.45);
        }
        void vert(Vec3 q,double u,double w,int mat,int tint,double alpha,Vec3 n){
            float U=(float)((mat%4*512+4.5+503*clamp(u))/2048),W=(float)((mat/4*512+4.5+503*clamp(w))/2048);
            int rgb=timeTint(timeIndex,tint)&0xffffff;
            // View-dependent material sheen; dark event horizon stays dark.
            int r=rgb>>16&255,g=rgb>>8&255,b=rgb&255,max=Math.max(r,Math.max(g,b));
            if(max>78&&mat!=10&&eye!=null){
                double dx=eye.x-q.x,dy=eye.y-q.y,dz=eye.z-q.z,inv=1/Math.sqrt(Math.max(.0001,dx*dx+dy*dy+dz*dz));
                dx*=inv;dy*=inv;dz*=inv;
                double hx=dx-.32,hy=dy+.76,hz=dz+.56,hinv=1/Math.sqrt(Math.max(.0001,hx*hx+hy*hy+hz*hz));
                double h=Math.min(1,Math.abs((n.x*hx+n.y*hy+n.z*hz)*hinv));h*=h;h*=h;h*=h;h*=h;
                double grazing=1-Math.min(1,Math.abs(n.x*dx+n.y*dy+n.z*dz));grazing*=grazing;grazing*=grazing;
                double strength=(mat==12||mat==14)?.43:(mat==8||mat==9||mat==13?.28:.15);
                double running=.76+.24*Math.sin(age*.075+q.y*.35+q.x*.15-q.z*.14);
                double sheen=Math.min(.42,strength*h+.11*grazing*running);
                double lum=(r*.2126+g*.7152+b*.0722),sat=mat==12?1.06:1.17;
                r=(int)Math.clamp(lum+(r-lum)*sat+(255-r)*sheen,0,255);
                g=(int)Math.clamp(lum+(g-lum)*sat+(255-g)*sheen,0,255);
                b=(int)Math.clamp(lum+(b-lum)*sat+(255-b)*sheen,0,255);
                rgb=(r<<16)|(g<<8)|b;
            }
            if(timeIndex<0&&eye!=null){
                // Large spectral surfaces must not turn into opaque camera-facing walls.
                // Fade only inside the local near-camera volume; unchanged at range.
                double local=.10+.90*ease((eye.distanceTo(q)-.85)/2.8);
                alpha*=local;
            }
            int color=(Math.round((float)clamp(alpha)*255)<<24)|rgb;
            v.addVertex(pose,(float)q.x,(float)q.y,(float)q.z).setColor(color).setUv(U,W).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose,(float)n.x,(float)n.y,(float)n.z);
        }
        void quad(Vec3 a,Vec3 b,Vec3 c,Vec3 d,double u,double w,double U,double W,int mat,int tint,double alpha){
            if(alpha<.008)return;Vec3 n=b.subtract(a).cross(d.subtract(a)).normalize();if(n.lengthSqr()<1e-6)n=b.subtract(a).cross(c.subtract(a)).normalize();if(n.lengthSqr()<1e-6)n=c.subtract(a).cross(d.subtract(a)).normalize();if(n.lengthSqr()<1e-6)return;
            vert(a,u,w,mat,tint,alpha,n);vert(b,U,w,mat,tint,alpha,n);vert(c,U,W,mat,tint,alpha,n);vert(d,u,W,mat,tint,alpha,n);
            n=n.scale(-1);vert(d,u,W,mat,tint,alpha,n);vert(c,U,W,mat,tint,alpha,n);vert(b,U,w,mat,tint,alpha,n);vert(a,u,w,mat,tint,alpha,n);
        }
        void crest(Vec3 A,Vec3 B,double width,int tint,double fade){
            double vis=near(A,B,width);if(vis<.025||fade<.025)return;
            Vec3 dir=B.subtract(A).normalize();if(dir.lengthSqr()<.001)return;
            Vec3 u=dir.cross(Math.abs(dir.y)>.84?p(1,0,0):UP).normalize(),w=dir.cross(u).normalize();
            double alpha=fade*vis;
            for(Vec3 normal:new Vec3[]{u,w}){
                Vec3 broad=normal.scale(width),thin=normal.scale(width*.26);
                quad(A.subtract(broad),B.subtract(broad),B.add(broad),A.add(broad),0,0,1,1,11,tint,alpha*.76);
                quad(A.subtract(thin),B.subtract(thin),B.add(thin),A.add(thin),0,0,1,1,11,WHITE,alpha*.97);
            }
        }
        void chronoCrest(Vec3 A,Vec3 B,double width,int tint,double fade){
            // Camera proximity still applies inside crest(). Raise actual
            // active colour strength rather than turning on a warning glow.
            crest(A,B,width,tint,1-Math.pow(1-clamp(fade),3.0));
        }
        void cosmicCrest(Vec3 A,Vec3 B,double width,int tint,double fade){
            // A fine lightning-cut lip instead of a solid cyan tube.
            Vec3 axis=B.subtract(A);if(axis.lengthSqr()<.0001)return;
            double alpha=fade*near(A,B,width);if(alpha<.02)return;
            Vec3 n=axis.normalize(),normal=n.cross(Math.abs(n.y)>.91?p(1,0,0):UP).normalize();
            double seed=A.x*13.21+A.y*8.7+A.z*5.15;
            Vec3 kink=A.lerp(B,.47).add(normal.scale(width*.48*Math.sin(seed)));
            double w=Math.min(.15,width*.56),hot=Math.min(.035,w*.28);
            for(int part=0;part<2;part++){
                Vec3 P=part==0?A:kink,Q=part==0?kink:B;
                for(Vec3 u:new Vec3[]{normal,n.cross(normal).normalize()}){
                    Vec3 broad=u.scale(w*1.9),fine=u.scale(w*.70),core=u.scale(hot);
                    quad(P.subtract(broad),Q.subtract(broad),Q.add(broad),P.add(broad),0,0,1,1,11,VIOLET,alpha*.15);
                    quad(P.subtract(fine),Q.subtract(fine),Q.add(fine),P.add(fine),0,0,1,1,11,tint,alpha*.62);
                    quad(P.subtract(core),Q.subtract(core),Q.add(core),P.add(core),0,0,1,1,11,WHITE,alpha*.97);
                }
            }
        }
        void face(Vec3 a,Vec3 b,Vec3 c,int mat,int tint,double alpha){quad(a,b,c,c,0,0,1,1,mat,tint,alpha);}
        void shard(Vec3 c,Vec3 d,double width,double length,int mat,int tint,double alpha){
            if(near(c,c,width)<.015)return;Vec3 n=d.normalize(),u=n.cross(Math.abs(n.y)>.88?p(1,0,0):UP).normalize(),w=n.cross(u);
            Vec3 tip=c.add(n.scale(length)),tail=c.subtract(n.scale(length*.55));
            for(int j=0;j<5;j++){double a=j*TAU/5,b=(j+1)*TAU/5;Vec3 A=c.add(u.scale(Math.cos(a)*width)).add(w.scale(Math.sin(a)*width)),
                    B=c.add(u.scale(Math.cos(b)*width)).add(w.scale(Math.sin(b)*width));face(tip,A,B,mat,tint,alpha);face(tail,B,A,mat,tint,alpha*.89);}
        }
        void tube(Vec3 from,Vec3 to,double width,int mat,int tint,double alpha,int N,double twist){
            Vec3 axis=to.subtract(from);if(axis.lengthSqr()<.003)return;Vec3 n=axis.normalize(),u=n.cross(Math.abs(n.y)>.92?p(1,0,0):UP).normalize(),w=n.cross(u);
            for(int j=0;j<N;j++){double t=j/(double)N,T=(j+1)/(double)N;
                Vec3 A=from.add(axis.scale(t)),B=from.add(axis.scale(T));double vis=near(A,B,width);
                if(vis<.01)continue;
                int sides=6;for(int k=0;k<sides;k++){double a=k*TAU/sides+t*twist,b=(k+1.)*TAU/sides+t*twist,c=a+(T-t)*twist,d=b+(T-t)*twist;
                    Vec3 P=A.add(u.scale(Math.cos(a)*width)).add(w.scale(Math.sin(a)*width)),
                        Q=B.add(u.scale(Math.cos(c)*width)).add(w.scale(Math.sin(c)*width)),
                        R=B.add(u.scale(Math.cos(d)*width)).add(w.scale(Math.sin(d)*width)),
                        S=A.add(u.scale(Math.cos(b)*width)).add(w.scale(Math.sin(b)*width));
                    quad(P,Q,R,S,t,k/(double)sides,T,(k+1.)/sides,mat,tint,alpha*vis);
                }
            }
        }
        void ribbon(Vec3 from,Vec3 to,double width,double twist,int mat,int tint,double alpha,int ribbons){
            Vec3 d=to.subtract(from);if(d.lengthSqr()<.001)return;Vec3 n=d.normalize(),u=n.cross(Math.abs(n.y)>.9?p(1,0,0):UP).normalize(),w=n.cross(u);
            int N=Math.max(5,Math.min(21,(int)Math.ceil(d.length()*1.35+Math.abs(twist)*.65)));
            for(int k=0;k<ribbons;k++)for(int j=0;j<N;j++){double t=j/(double)N,T=(j+1)/(double)N,f=Math.sin(t*PI),F=Math.sin(T*PI);
                double a=twist*t+age*.07+k*TAU/ribbons,b=twist*T+age*.07+k*TAU/ribbons;
                Vec3 A=from.add(d.scale(t)).add(u.scale(Math.cos(a)*width*.38*f)).add(w.scale(Math.sin(a)*width*.38*f)),
                    B=from.add(d.scale(T)).add(u.scale(Math.cos(b)*width*.38*F)).add(w.scale(Math.sin(b)*width*.38*F));
                Vec3 U=u.scale(Math.sin(a)*width*(.13+.43*f)).add(w.scale(Math.cos(a)*width*(.13+.43*f))),
                    V=u.scale(Math.sin(b)*width*(.13+.43*F)).add(w.scale(Math.cos(b)*width*(.13+.43*F)));
                quad(A.subtract(U),B.subtract(V),B.add(V),A.add(U),t,0,T,1,mat,tint,alpha*near(A,B,width));
            }
        }
        Vec3 diskPoint(Vec3 c,Vec3 u,Vec3 w,double r,double a,double R,double warp){return c.add(u.scale(Math.cos(a)*r*R)).add(w.scale(Math.sin(a)*r*R)).add(u.cross(w).scale(warp*r*r*Math.sin(a*3)));}
        void disk(Vec3 c,Vec3 u,Vec3 w,double R,double warp,double spin,int mat,int tint,double alpha){
            if(R<.08||alpha<.01)return;int N=36,M=4;
            for(int i=0;i<N;i++)for(int j=0;j<M;j++){
                double a=i*TAU/N,b=(i+1)*TAU/N,r=j/(double)M,s=(j+1)/(double)M;
                Vec3 A=diskPoint(c,u,w,r,a,R,warp),B=diskPoint(c,u,w,s,a,R,warp),C=diskPoint(c,u,w,s,b,R,warp),D=diskPoint(c,u,w,r,b,R,warp);
                Vec3 normal=B.subtract(A).cross(D.subtract(A)).normalize();if(normal.lengthSqr()<1e-5)normal=u.cross(w).normalize();
                double vis=near(A,C,.24);if(vis<.008)continue;
                radialV(A,r,a+spin,mat,tint,alpha*vis,normal);radialV(B,s,a+spin,mat,tint,alpha*vis,normal);radialV(C,s,b+spin,mat,tint,alpha*vis,normal);radialV(D,r,b+spin,mat,tint,alpha*vis,normal);
                normal=normal.scale(-1);radialV(D,r,b+spin,mat,tint,alpha*vis,normal);radialV(C,s,b+spin,mat,tint,alpha*vis,normal);radialV(B,s,a+spin,mat,tint,alpha*vis,normal);radialV(A,r,a+spin,mat,tint,alpha*vis,normal);
            }
        }
        /** A genuine closed 3-D accretion torus; tube cross-section has
         * radial and axial depth, independent of camera orientation. */
        void accretionTorus(Vec3 c,Vec3 axis,Vec3 across,double R,double thickness,double spin,int tint,double fade){
            Vec3 U=axis.normalize(),W=across.subtract(U.scale(across.dot(U))).normalize(),normal=U.cross(W).normalize();
            int N=36,M=6;
            for(int i=0;i<N;i++){
                double a=i*TAU/N,b=(i+1.)*TAU/N;
                Vec3 A=U.scale(Math.cos(a)).add(W.scale(Math.sin(a))),B=U.scale(Math.cos(b)).add(W.scale(Math.sin(b)));
                double r=R*(1+.075*Math.sin(a*3+spin)),r2=R*(1+.075*Math.sin(b*3+spin));
                for(int j=0;j<M;j++){
                    double x=j*TAU/M,X=(j+1.)*TAU/M;
                    Vec3 P=c.add(A.scale(r+thickness*Math.cos(x))).add(normal.scale(thickness*.73*Math.sin(x)));
                    Vec3 Q=c.add(B.scale(r2+thickness*Math.cos(x))).add(normal.scale(thickness*.73*Math.sin(x)));
                    Vec3 T=c.add(B.scale(r2+thickness*Math.cos(X))).add(normal.scale(thickness*.73*Math.sin(X)));
                    Vec3 S=c.add(A.scale(r+thickness*Math.cos(X))).add(normal.scale(thickness*.73*Math.sin(X)));
                    double luminance=.50+.50*Math.pow(.5+.5*Math.sin(a*5+spin+x),2);
                    quad(P,Q,T,S,i/(double)N,j/(double)M,(i+1.)/N,(j+1.)/M,14,j%3==0?WHITE:tint,fade*luminance*near(P,T,thickness));
                }
            }
        }
        void radialV(Vec3 p,double r,double a,int mat,int tint,double alpha,Vec3 n){vert(p,.5+.5*r*Math.cos(a),.5+.5*r*Math.sin(a),mat,tint,alpha,n);}
        Vec3 spherePoint(Vec3 c,double R,double a,double b,double irregular){double r=R*(1+irregular*Math.sin(a*7+b*5));return c.add(Math.cos(a)*r*Math.cos(b),Math.sin(a)*r,Math.cos(a)*r*Math.sin(b));}
        void sphere(Vec3 c,double R,int mat,int tint,double alpha,double irregular){
            if(R<.04||eye!=null&&eye.distanceTo(c)<R+.25)return;
            int N=20,M=10;
            for(int i=0;i<N;i++)for(int j=0;j<M;j++){
                double a=-PI/2+j*PI/M,b=-PI/2+(j+1)*PI/M,s=i*TAU/N+age*.06,t=(i+1)*TAU/N+age*.06;
                quad(spherePoint(c,R,a,s,irregular),spherePoint(c,R,a,t,irregular),spherePoint(c,R,b,t,irregular),spherePoint(c,R,b,s,irregular),i/(double)N,j/(double)M,(i+1.)/N,(j+1.)/M,mat,tint,alpha);
            }
        }
        // A temporal shadow of a humanoid, assembled from coherent body parts,
        // never a particle cloud. Its center is the authoritative past snapshot.
        void humanEcho(Vec3 feet,Vec3 d,double scale,double alpha){
            Vec3 n=side(d);Vec3 hip=feet.add(0,.92*scale,0),chest=feet.add(0,1.38*scale,0),head=feet.add(0,1.82*scale,0);
            tube(hip,chest,.24*scale,13,TEAL,alpha*.78,3,.1);
            sphere(head,.23*scale,13,WHITE,alpha*.82,.035);
            for(int k:new int[]{-1,1}){
                Vec3 shoulder=chest.add(n.scale(.31*scale*k)),hand=shoulder.add(d.scale(.12*scale)).add(0,-.47*scale,0);
                tube(shoulder,hand,.10*scale,13,TEAL,alpha*.80,3,.12);
                tube(hip.add(n.scale(.14*k*scale)),feet.add(n.scale(.17*k*scale)).add(0,.08*scale,0),.12*scale,13,TEAL,alpha*.75,4,.08);
            }
        }
        // CHRONOS: clocks are actual volumetric machines, not generic
        // particles or flat rings. Front/back rim surfaces, engraved teeth,
        // mechanical hands and crystal hubs are sampled in world space.
        Vec3 dialPoint(Vec3 c,Vec3 u,Vec3 v,double a,double r,double z){
            return c.add(u.scale(Math.sin(a)*r)).add(v.scale(Math.cos(a)*r)).add(u.cross(v).scale(z));
        }
        void timeClock(Vec3 c,Vec3 u,Vec3 v,double r,double hand,double fade,boolean reverse){
            if(fade<.02||r<.12)return;
            if(timeIndex>0){imperialDial(c,u,v,r,hand,fade,reverse);return;}
            u=u.normalize();v=v.subtract(u.scale(u.dot(v))).normalize();Vec3 n=u.cross(v).normalize();
            double thick=Math.clamp(r*.095,.09,.62),rim=r*.78;int N=48;
            for(int j=0;j<N;j++){
                double a=j*TAU/N,b=(j+1.)*TAU/N;double R=r*(j%4==1?1.045:1),Q=r*((j+1)%4==1?1.045:1);
                Vec3 A=dialPoint(c,u,v,a,rim,thick),B=dialPoint(c,u,v,b,rim,thick),C=dialPoint(c,u,v,b,Q,thick),D=dialPoint(c,u,v,a,R,thick);
                Vec3 a0=A.subtract(n.scale(2*thick)),b0=B.subtract(n.scale(2*thick)),c0=C.subtract(n.scale(2*thick)),d0=D.subtract(n.scale(2*thick));
                quad(A,B,C,D,0,0,1,1,12,GOLD,fade*.96*near(A,C,.4));
                quad(d0,c0,b0,a0,0,0,1,1,12,GOLD,fade*.82*near(a0,c0,.4));
                quad(D,C,c0,d0,0,0,1,1,12,reverse?TEAL:GOLD,fade*.89*near(D,c0,.4));
                quad(B,A,a0,b0,0,0,1,1,13,TEAL,fade*.82*near(A,b0,.4));
                if(j%4==0){
                    double width=r*.045;Vec3 P=dialPoint(c,u,v,a,r*.62,thick*1.2),Q0=dialPoint(c,u,v,a,r*.93,thick*1.2);
                    tube(P,Q0,width,12,WHITE,fade*.96,2,0);
                    if(j%12==0)shard(Q0,n,width*.95,width*1.6,13,TEAL,fade*.98);
                }
                if(j%2==0)chronoCrest(A,B,Math.min(.12,r*.022),reverse?TEAL:GOLD,fade*.88);
            }
            // A transparent time-glass interior and two distinct solid clock hands.
            disk(c,u,v,rim*.99,.08,reverse?-hand:hand,13,TEAL,fade*.19);
            for(int k=0;k<2;k++){
                double a=(reverse?-1:1)*hand*(k==0?1:.22)+(k==0?0:1.3);double len=r*(k==0?.73:.49);
                Vec3 start=c.add(n.scale(thick*1.6)),finish=dialPoint(c,u,v,a,len,thick*1.6),axis=finish.subtract(start).normalize();
                tube(start,finish,r*(k==0?.050:.075),k==0?13:12,k==0?TEAL:GOLD,fade*.91,6,0);
                shard(finish,axis,r*.075,r*.12,12,WHITE,fade*.99);chronoCrest(start,finish,r*.022,WHITE,fade*.96);
            }
            sphere(c,r*.12,2,WHITE,fade*.96,.08);
        }
        // Original analog time machine: transparent, metallic rim, two independent hands,
        // tiny silver marks and luminous numerals. Visual inspiration only, no borrowed symbols.
        void imperialDial(Vec3 c,Vec3 u,Vec3 v,double r,double hand,double fade,boolean reverse){
            u=u.normalize();v=v.subtract(u.scale(u.dot(v))).normalize();Vec3 n=u.cross(v).normalize();
            double thickness=Math.clamp(r*.044,.035,.34);int N=r>=4?72:48;
            int bright=reverse?TEAL:GOLD;
            dialBand(c,u,v,r*.91,r,thickness,N,0x243149,fade*.88);
            dialBand(c,u,v,r*.83,r*.88,thickness*.40,N,0xd9efff,fade*.75);
            dialBand(c,u,v,r*.975,r*1.012,thickness*.24,N,bright,fade*.97);
            for(int j=0;j<N;j++){
                double a=j*TAU/N,b=(j+1.)*TAU/N;
                Vec3 A=dialPoint(c,u,v,a,r*.988,thickness),B=dialPoint(c,u,v,b,r*.988,thickness);
                if(j%2==0)chronoCrest(A,B,Math.max(.035,r*.015),bright,fade*.95);
                if(j%3==0)chronoCrest(A.subtract(n.scale(thickness*2)),B.subtract(n.scale(thickness*2)),Math.max(.025,r*.010),WHITE,fade*.86);
            }
            int marks=r>=3?60:24;for(int j=0;j<marks;j++){
                double a=j*TAU/marks;boolean major=j%(marks/12)==0;
                Vec3 A=dialPoint(c,u,v,a,r*(major?.72:.80),thickness*1.3),B=dialPoint(c,u,v,a,r*.854,thickness*1.3);
                tube(A,B,Math.max(.015,r*(major?.018:.008)),12,major?WHITE:0xb2c8e5,fade*(major?.97:.81),4,0);
            }
            if(r>=2.4)romanDial(c,u,v,r,thickness*1.55,fade*.94,bright);
            disk(c,u,v,r*.82,.015,hand,13,TEAL,fade*.055);
            for(int k=0;k<2;k++){
                double a=(reverse?-1:1)*hand*(k==0?1:.22)+(k==0?0:1.3);double len=r*(k==0?.80:.53);
                Vec3 start=c.add(n.scale(thickness*1.8)),tip=dialPoint(c,u,v,a,len,thickness*1.8),axis=tip.subtract(start).normalize();
                tube(start,tip,r*(k==0?.026:.048),12,0xdce6f4,fade*.98,6,0);
                chronoCrest(start,tip,Math.max(.04,r*.024),k==0?TEAL:GOLD,fade*.98);
                shard(tip,axis,r*.041,r*.105,12,WHITE,fade*.98);
            }
            sphere(c.add(n.scale(thickness*.5)),r*.078,2,WHITE,fade*.97,.01);
        }
        void dialBand(Vec3 c,Vec3 u,Vec3 v,double inner,double outer,double thick,int N,int tint,double alpha){
            for(int j=0;j<N;j++){
                double a=j*TAU/N,b=(j+1.)*TAU/N;Vec3 A=dialPoint(c,u,v,a,inner,thick),B=dialPoint(c,u,v,b,inner,thick),C=dialPoint(c,u,v,b,outer,thick),D=dialPoint(c,u,v,a,outer,thick);
                Vec3 n=u.cross(v).scale(2*thick),a0=A.subtract(n),b0=B.subtract(n),c0=C.subtract(n),d0=D.subtract(n);
                quad(A,B,C,D,0,0,1,1,12,tint,alpha);quad(d0,c0,b0,a0,0,0,1,1,12,tint,alpha*.88);
                quad(D,C,c0,d0,0,0,1,1,12,tint,alpha);quad(A,B,b0,a0,0,0,1,1,13,tint,alpha*.85);
            }
        }
        void romanDial(Vec3 c,Vec3 u,Vec3 v,double r,double depth,double alpha,int tint){
            String[] labels={"XII","I","II","III","IV","V","VI","VII","VIII","IX","X","XI"};Vec3 n=u.cross(v);
            for(int k=0;k<12;k++){
                double a=k*TAU/12;Vec3 radial=u.scale(Math.sin(a)).add(v.scale(Math.cos(a))),tangent=u.scale(Math.cos(a)).subtract(v.scale(Math.sin(a)));
                Vec3 base=c.add(radial.scale(r*.65)).add(n.scale(depth));String s=labels[k];double w=r*.037,h=r*.085;
                for(int ch=0;ch<s.length();ch++){
                    Vec3 center=base.add(tangent.scale((ch-(s.length()-1)*.5)*w*1.6));
                    Vec3 L=center.subtract(tangent.scale(w*.5)),R=center.add(tangent.scale(w*.5));Vec3 high=radial.scale(h*.5),low=high.scale(-1);
                    char letter=s.charAt(ch);
                    if(letter=='I')chronoCrest(center.add(low),center.add(high),Math.max(.015,r*.009),WHITE,alpha);
                    else if(letter=='V'){chronoCrest(L.add(high),center.add(low),Math.max(.015,r*.009),WHITE,alpha);chronoCrest(center.add(low),R.add(high),Math.max(.015,r*.009),WHITE,alpha);}
                    else{chronoCrest(L.add(high),R.add(low),Math.max(.015,r*.009),WHITE,alpha);chronoCrest(R.add(high),L.add(low),Math.max(.015,r*.009),WHITE,alpha);}
                }
            }
        }
        /** Damage-band sculpture and clear escape wedges. Tick marks have
         * thickness and a distinct rise/fold; no full floor warning graph. */
        void clockSector(Vec3 c,Vec3 d,double inner,double outer,double start,double end,double u,double fade,boolean reverse){
            if(fade<.02||end-start<.01||outer-inner<.12)return;
            double span=end-start,band=outer-inner,progress=.48+.52*ease(u*1.8),R=inner+band*progress;
            int N=Math.max(8,Math.min(52,(int)Math.ceil(span*8)));
            double h=.4+Math.min(4.8,outer*.15)*Math.sin(Math.PI*clamp(.12+.82*u));
            for(int i=0;i<N;i++){
                double a=start+span*i/N,b=start+span*(i+1.)/N;
                double r=Math.max(inner,R-band*.18),topR=Math.min(outer,R);
                Vec3 A=radial(c,d,a,inner).add(0,.16,0),B=radial(c,d,b,inner).add(0,.16,0),C=radial(c,d,b,outer).add(0,.18,0),D=radial(c,d,a,outer).add(0,.18,0);
                quad(A,B,C,D,0,0,1,1,13,reverse?GOLD:TEAL,fade*.16*near(A,C,.4));
                double rise=h*(i%4==0?1:.43);
                Vec3 P=radial(c,d,a,r).add(0,.22,0),Q=radial(c,d,b,r).add(0,.22,0),E=radial(c,d,b,topR).add(0,rise,0),F=radial(c,d,a,topR).add(0,rise,0);
                quad(P,Q,E,F,0,0,1,1,12,reverse?GOLD:WHITE,fade*.85*near(P,E,.6));
                Vec3 G=E.add(0,-rise+.25,0),H=F.add(0,-rise+.25,0);
                quad(F,E,G,H,0,0,1,1,13,TEAL,fade*.73*near(F,G,.42));
                chronoCrest(F,E,.14,reverse?TEAL:GOLD,fade*.97);
                if(i%4==0){
                    double ang=(a+b)*.5;
                    Vec3 point=radial(c,d,ang,Math.max(inner,R-band*.10)).add(0,rise*.56,0);
                    shard(point,UP.add(turn(d,ang).scale(.22)),Math.max(.12,Math.min(.48,outer*.023)),Math.max(.28,rise*.72),12,GOLD,fade*.90);
                }
            }
        }
        void timeSkip(Vec3 old,Vec3 dest,Vec3 q,Vec3 d,double a,double fade,boolean moved){
            if(a<2)return;double u=clamp((a-2)/14.),f=fade*(1-ease((a-10)/6.));
            if(moved&&f>.025){
                // Past and future are separately visible after the instant
                // skip. No beam or continuous damaging line between them.
                timeClock(old.add(0,4,0),side(d),UP,2.7*(1-.4*u),-age*.13,f,true);
                timeClock(dest.add(0,4,0),side(d),UP,3.2*(.6+.4*ease(u)),age*.16,f,false);
                for(int k=1;k<=3;k++){
                    Vec3 ghost=old.lerp(dest,k/4.);humanEcho(ghost,d,2.3,f*(.60-k*.10));
                }
            }
            clockSector(q,d,0,8,0,TAU,u,f,false);
            timeClock(q.add(0,4.6,0),d,side(d).scale(.76).add(0,.65,0),3.4,-age*.16,f,true);
        }
        void timeLaw(int i,Vec3 o,Vec3 t,Vec3 d,double age,Vec3[] gearTargets,Vec3 bossPos){
            double fade=ease(age/5.)*(1-ease((age-ChronosLaw.end(i)+12)/12.));if(fade<.012)return;
            int[] impacts=ChronosLaw.impacts(i);
            switch(i){
                case 1 -> {
                    for(int k=0;k<4;k++){
                        if(gearTargets[k]==null)continue;Vec3 c=gearTargets[k].subtract(bossPos).add(0,.12,0);double hit=impacts[k],start=ChronosLaw.gearLockTick(k),u=clamp((age-start)/29.);
                        if(age<start)continue;
                        double a=fade*(1-ease((age-hit)/10.));if(a<.02)continue;
                        marker(c,d,5.6,age*.10,k,a*(.6+.3*u));
                        if(age<=hit){double y=17*(1-Math.pow(u,2.05))+.9;gear(c.add(0,y,0),d,5.15,age*(.024+.008*k)*(k%2==0?1:-1),a,ease((u-.32)/.62));gearWake(c.add(0,y+1.10,0),d,5.15,age*.052,u,a,k);
                            gear(c.add(0,y+1.48,0),d,3.25,-age*.05,a*.9,ease((u-.32)/.62));}
                        else fragments(c,d,5.6,(age-hit)/10.,a,12,HOT,24,k+70);
                    }
                }
                case 2 -> {
                    double flip=ease((age-34)/12.),angle=flip*PI;
                    Vec3 c=o.add(0,13,0);Vec3 axis=new Vec3(0,Math.cos(angle),0).add(d.scale(Math.sin(angle)));
                    hourglass(c,d,axis,age,fade);
                    if(age>=86&&age<116){annulus(o,d,0,29,.18,13,CYAN,fade*.22*(1-ease((age-101)/15.)));fragments(o,d,25,1-clamp((age-86)/30.),fade*.57,13,CYAN,48,28);}
                }
                case 3 -> {
                    double u=ease(age/24.);marker(t,d,18, -age*.07,0,fade*.9);
                    temporalDome(t,d,18,u,fade*.72,age<58?-age:age);
                    // Tall transparent chronometer behind the caster, casting depth against the curved domain.
                    if(age<58){Vec3 c=o.subtract(d.scale(3.3)).add(0,8.0,0);double dial=7.3*ease(age/20.);
                        imperialDial(c,side(d),UP,dial,-age*.082,fade*.89,true);
                        for(int sign:new int[]{-1,1}){Vec3 at=c.add(side(d).scale(sign*6.9)).add(0,2.7,0);imperialDial(at,side(turn(d,sign*.31)),UP,2.35*u,age*.12*sign,fade*.77,true);}
                    }

                    for(int k=0;k<12;k++){
                        double a=k*TAU/12-age*.04;Vec3 c=radial(t,d,a,14-10*ease((age-25)/33.));
                        echoTitan(c,turn(d,a),u,fade*.19*(.55+.45*Math.sin(age*.23+k)));
                        Vec3 high=c.add(0,6.8,0),low=radial(t,d,a+.28,Math.max(1,13-10*u)).add(0,.5,0);
                        tube(low,high,.09,13,CYAN,fade*.55,6,age*.08);
                    }
                }
                case 4 -> {
                    for(int k=0;k<5;k++){
                        Vec3 c=ChronosLaw.fractureCenter(o,d,k,age);double a=k*.9+age*.035;
                        if(age<58){rift(c.add(0,5.4,0),turn(d,a),3.1,5.7,ease(age/28),fade,k+32);echoTitan(c.add(turn(d,a).scale(-.6)),turn(d,a),clamp(age/58),fade*.54);}
                        if(age>=32)marker(ChronosLaw.fractureCenter(o,d,k,32),d,5.7,age*.025,k,fade*.84);
                    }
                }
                case 5 -> {
                    double u=ease(age/32);Vec3 c=t.add(0,16,0);
                    if(age<=60){cosmicPortal(c,d,10.5,u,fade,age);for(int k=0;k<3;k++){Vec3 well=ChronosLaw.wellCenter(t,d,k);marker(well,d,11,-age*.09,k,fade*.75);eventHorizon(well.add(0,2,0),d,2.6,7,u,fade*.72,.4+u,VIOLET);}}
                    else fragments(t,d,26,(age-60)/23.,fade,14,VIOLET,48,45);
                }
                case 6 -> {
                    double u=ease(age/50.);double r=36*u;
                    if(age<82){
                        Vec3 c=o.subtract(d.scale(4.8)).add(0,12.6,0);double dial=9.8*ease(age/35.);
                        imperialDial(c,side(d),UP,dial,Math.min(age,52)*.085,fade*.91,age<35);
                        for(int sign:new int[]{-1,1})imperialDial(c.add(side(d).scale(sign*9.0)).add(0,3,0),side(turn(d,sign*.35)),UP,3.1*u,Math.min(age,52)*.12*sign,fade*.87,age<35);
                        temporalDome(o,d,r,u,fade*.95,Math.min(age,52));for(int k=0;k<4;k++)gear(o.add(0,9+k*3,0),d,Math.max(2,8-k*1.3),Math.min(age,52)*(.035-k*.006),fade*.83);marker(o,d,36,Math.min(age,52)*.04,1,fade*.85);}
                    else {if(age<94){double burst=fade*(1-ease((age-82)/12.));Vec3 c=o.subtract(d.scale(4.8)).add(0,12.6,0);
                        imperialDial(c,side(d),UP,9.8+3*ease((age-82)/12.),52*.085,burst,false);
                        for(int j=0;j<16;j++){double a=j*TAU/16;Vec3 from=dialPoint(c,side(d),UP,a,9.5,0),to=dialPoint(c,side(d),UP,a+.03,13.6+3*ease((age-82)/12.),0);chronoCrest(from,to,.26,HOT,burst*.98);}
                    }for(int k=0;k<9;k++){double a=k*TAU/9;Vec3 at=radial(o,d,a,12+12*ease((age-82)/44.));rift(at.add(0,4+2*rnd(k,9),0),turn(d,a),1.8,4.8,1,fade*.66,k+56);}fragments(o,d,36,clamp((age-82)/85.),fade*.78,13,CYAN,64,77);}
                }
                case 7 -> {
                    for(int k=0;k<3;k++){Vec3 c=ChronosLaw.ageCenter(o,t,d,k);marker(c,d,6,age*.035,k,fade*.88);double u=ease(age/60.);
                        for(int j=0;j<8;j++){double ang=j*TAU/8;Vec3 at=radial(c,d,ang,2.7+1.8*rnd(j,k));double h=1.8+3*rnd(j,k+11);
                            if(age<60){shard(at.add(0,h*.5,0),UP,.48*(1-.65*u),h*(1-.72*u),12,GOLD,fade*.76);timeClock(at.add(0,h+1,0),side(d),UP,.72,age*.04,fade*.48,false);}
                            else {fragments(at,d,2.8,(age-60)/20.,fade*.75,12,HOT,10,k*8+j);}}
                    }
                }
                case 8 -> {
                    int k=age<32?0:age<52?1:2;Vec3 gap=BossGeometry.rotate(d,k*64);double a=Math.toRadians(38);
                    angularWave(t,gap,19.35,20,a,TAU-a,2.4,12,GOLD,fade*.87);
                    for(int j=0;j<8;j++){double ang=a+(TAU-2*a)*(j+.5)/8;Vec3 at=radial(t,gap,ang,14.6);echoTitan(at,turn(gap,ang),clamp((age%20)/20.),fade*.28);}
                    marker(t,gap,new double[]{9,14,20}[k],age*.045,k,fade*.75);
                }
                case 9 -> {
                    Vec3 c=o.add(0,13+3*ease(age/32.),0);double u=ease(age/26.);if(age<90){
                        sphere(c,6.4*u,10,DARK,fade,.04);Vec3 up=UP;disk(c,side(d),up,9.7*u,1.5,age*.035,9,GOLD,fade*.85);
                        timeClock(c,side(d),up,9.8*u,age*.026,fade*.75,false);timeClock(c,d,up,8.2*u,-age*.036,fade*.76,true);
                        for(int j=0;j<12;j++){double a=j*TAU/12+age*.03;Vec3 at=radial(c,d,a,9.4).add(0,Math.sin(a)*1.8,0);shard(at,turn(d,a),.32,1.5,14,VIOLET,fade*.86);}
                        annulus(o,d,0,26,.12,10,DARK,fade*.46);
                    }else fragments(o,d,27,(age-90)/26.,fade,14,GOLD,48,100);
                }
            }
            // Exact shared server zones. Waves are volumetric walls, with a gap where the server is safe.
            for(int k=0;k<impacts.length;k++){
                double e=age-impacts[k];if(e<0||e>15)continue;double u=ease(e/14.),alpha=fade*(1-ease(e/15.));
                for(var z:i==1?ChronosLaw.gearZone(gearTargets[k]==null?null:gearTargets[k].subtract(bossPos).add(0,.12,0)):ChronosLaw.zones(i,k,o,t,d)){
                    double r=z.inner()+(z.radius()-z.inner())*Math.max(.18,u);double min=Math.max(z.inner(),r-1.1),max=Math.max(min+.18,r);
                    double gap=Math.toRadians(z.gapDegrees());Vec3 axis=z.gap();
                    clockSector(z.center(),axis,min,max,gap,TAU-gap,u,alpha*.95,i==3);
                    angularWave(z.center(),axis,min,max,gap,TAU-gap,2.6+2.3*Math.sin(u*PI),i==5||i==9?14:13,i==7?HOT:CYAN,alpha*.92);
                    temporalFlash(z.center(),axis,min,max,gap,TAU-gap,u,alpha,i);
                    // Damage is committed immediately in the shared authoritative disk. Flash its full edge
                    // at the same moment, then the inner layered wave expands as physical aftermath.
                    if(e<7){double flare=fade*(1-ease(e/7.)),full=z.radius(),rim=Math.max(z.inner(),full-Math.max(.7,full*.055));
                        if(full>rim+.12){
                            angularWave(z.center(),axis,rim,full,gap,TAU-gap,1.8+2.8*flare,i==5||i==4?14:9,i==1||i==6||i==9||i==7?HOT:TEAL,flare*.96);
                            temporalFlash(z.center(),axis,rim,full,gap,TAU-gap,.24,flare,i);
                        }
                    }


                    if(i==1||i==4||i==7)fragments(z.center(),axis,z.radius(),u,alpha,12,GOLD,24,k+80);
                }
            }
        }
        void temporalFlash(Vec3 c,Vec3 d,double inner,double outer,double a,double b,double u,double alpha,int i){
            int N=Math.max(16,(int)(58*(b-a)/TAU));int accent=i==1||i==6||i==9?HOT:TEAL;
            double r=Math.max(.25,outer),h=.25+2.6*Math.sin(u*PI);
            for(int j=0;j<N;j++){
                double x=a+(b-a)*j/N,y=a+(b-a)*(j+1.)/N;
                Vec3 A=radial(c,d,x,r).add(0,h,0),B=radial(c,d,y,r).add(0,h,0);
                chronoCrest(A,B,.14+.10*(1-u),GOLD,alpha*.99);
                if(j%2==0){Vec3 L=radial(c,d,x,Math.max(inner,r-.48)).add(0,h*.53,0),R=radial(c,d,y,Math.max(inner,r-.48)).add(0,h*.53,0);chronoCrest(L,R,.11,WHITE,alpha*.97);}
                if(j%4==0){Vec3 D=radial(c,d,x,Math.max(inner,r-.7)).add(0,.17,0);chronoCrest(D,A,.10,accent,alpha*.95);}
            }
            // Angular floor fissures only as VFX -- no block destruction.
            if(i==1||i==6||i==9||i==7)for(int j=0;j<18;j++){
                double angle=a+(b-a)*(j+.5)/18,rad=Math.max(inner+.3,r*(.35+.45*rnd(i,j)));
                Vec3 A=radial(c,d,angle,rad).add(0,.2,0),B=radial(c,d,angle+.045,Math.min(r,rad+1.2)).add(0,.19,0),C=radial(c,d,angle-.035,Math.min(r,rad+2.1)).add(0,.18,0);
                chronoCrest(A,B,.08,accent,alpha*.92);chronoCrest(B,C,.06,WHITE,alpha*.83);
            }
        }
        void marker(Vec3 c,Vec3 d,double r,double spin,int seed,double fade){
            if(r<.5)return;annulus(c,d,r-.20,r+.16,.10,12,GOLD,fade*.94);
            for(int k=0;k<40;k++){double a=k*TAU/40,b=(k+1.)*TAU/40;chronoCrest(radial(c,d,a,r).add(0,.18,0),radial(c,d,b,r).add(0,.18,0),.12,GOLD,fade*.95);}
            for(int j=0;j<60;j++){double angle=j*TAU/60+spin;boolean major=j%5==0;Vec3 A=radial(c,d,angle,r-(major?.62:.29)).add(0,.19,0),B=radial(c,d,angle,r+.12).add(0,.19,0);tube(A,B,major?.065:.032,12,WHITE,fade*(major?.97:.75),4,0);}
            if(timeIndex==1||timeIndex==3||timeIndex==6||timeIndex==8||timeIndex==9)romanDial(c.add(0,.18,0),d,side(d),r,0,fade*.74,GOLD);

        }
        void gear(Vec3 c,Vec3 d,double r,double angle,double fade){gear(c,d,r,angle,fade,1);}
        void gear(Vec3 c,Vec3 d,double r,double angle,double fade,double energy){
            int plasma=mixRgb(0x78dfff,0xffd32d,energy),metal=mixRgb(0xa4b9d2,0x77602c,energy),shadow=0x343849,champagne=mixRgb(0xe5f0ff,0xffe4a0,energy);
            boolean close=eye==null||eye.distanceTo(c)<35;int N=close?96:56;
            double inner=r*.56,thick=Math.max(.36,r*.235),bevel=r*.055;
            double[] yy={0,bevel,thick-bevel,thick};
            for(int j=0;j<N;j++){
                double a=angle+j*TAU/N,b=angle+(j+1.)*TAU/N;
                double ra=r*(j%4==0||j%4==3?.82:1),rb=r*((j+1)%4==0||(j+1)%4==3?.82:1);
                Vec3 inA=radial(c,d,a,inner+bevel*.45),inB=radial(c,d,b,inner+bevel*.45),outA=radial(c,d,a,ra-bevel),outB=radial(c,d,b,rb-bevel);
                quad(inA,inB,outB,outA,j/(double)N,0,(j+1.)/N,1,12,metal,fade*.96);
                quad(inA.add(0,thick,0),outA.add(0,thick,0),outB.add(0,thick,0),inB.add(0,thick,0),j/(double)N,0,(j+1.)/N,1,12,champagne,fade*.94);
                for(int k=0;k<3;k++){
                    double oa=k==0||k==2?bevel:0,ob=k==0||k==2?bevel:0;
                    double bottomRadius=k==0?ra-bevel:ra,topRadius=k==2?ra-bevel:ra;
                    double bottomR=k==0?rb-bevel:rb,topR=k==2?rb-bevel:rb;
                    Vec3 A=radial(c,d,a,bottomRadius).add(0,yy[k],0),B=radial(c,d,b,bottomR).add(0,yy[k],0),C=radial(c,d,b,topR).add(0,yy[k+1],0),D=radial(c,d,a,topRadius).add(0,yy[k+1],0);
                    quad(A,B,C,D,j/(double)N,k/3.,(j+1.)/N,(k+1.)/3,12,k==1?shadow:champagne,fade*.98);
                }
                Vec3 A=radial(c,d,a,inner),B=radial(c,d,b,inner);
                quad(A,B,B.add(0,thick,0),A.add(0,thick,0),j/(double)N,0,(j+1.)/N,1,12,shadow,fade*.96);
                if(j%4==1){chronoCrest(outA.add(0,thick,0),outB.add(0,thick,0),r*.035,plasma,fade*.99);chronoCrest(outA,outB,r*.025,plasma,fade*.92);}
                if(j%3==0){chronoCrest(inA.add(0,thick+.015,0),inB.add(0,thick+.015,0),r*.021,WHITE,fade*.92);}
            }
            // Six substantial drive spokes, two inset hubs, rotating alloy
            // collars with elevated bolts and narrow glowing grooves.
            for(int j=0;j<6;j++){
                double a=j*TAU/6+angle;Vec3 radial=turn(d,a),side=side(radial);
                Vec3 P=c.add(radial.scale(r*.19)).add(0,thick*.22,0),Q=c.add(radial.scale(r*.63)).add(0,thick*.22,0);
                double w=r*.095;Vec3 A=P.add(side.scale(w)),B=Q.add(side.scale(w*.73)),C=Q.subtract(side.scale(w*.73)),D=P.subtract(side.scale(w));
                double depth=thick*.58;
                quad(A,B,C,D,0,0,1,1,12,metal,fade*.97);quad(A.add(0,depth,0),D.add(0,depth,0),C.add(0,depth,0),B.add(0,depth,0),0,0,1,1,12,champagne,fade*.97);
                quad(A,B,B.add(0,depth,0),A.add(0,depth,0),0,0,1,1,12,shadow,fade*.98);quad(C,D,D.add(0,depth,0),C.add(0,depth,0),0,0,1,1,12,shadow,fade*.98);
                chronoCrest(P.add(0,depth+.025,0),Q.add(0,depth+.025,0),r*.026,plasma,fade*.97);
                Vec3 bolt=c.add(radial.scale(r*.50)).add(0,thick*.82,0);sphere(bolt,r*.055,12,champagne,fade*.91,.055);
            }
            tube(c.add(0,-.06,0),c.add(0,thick+.12,0),r*.21,12,metal,fade*.98,16,angle);
            tube(c.add(0,thick*.22,0),c.add(0,thick*.85,0),r*.27,12,shadow,fade*.94,16,-angle);
            sphere(c.add(0,thick+.19,0),r*.10,2,plasma,fade*.94,.06);
            if(close&&r>=4)imperialDial(c.add(0,-.15,0),d,side(d),r*.82,angle*1.8,fade*.79,false);else dialBand(c.add(0,-.06,0),d,side(d),r*.28,r*.34,.05,24,plasma,fade*.84);
            if(close&&r>=4)for(int j=0;j<3;j++){
                double a=angle*(j%2==0?1:-1)+j*TAU/3;Vec3 at=radial(c,d,a,r*.78).add(0,thick+.08,0);
                dialBand(at,d,side(d),r*.12,r*.20,.09,20,plasma,fade*.78);
            }
        }
        void gearWake(Vec3 c,Vec3 d,double r,double spin,double progress,double fade,int seed){
            if(progress<.08)return;
            int n=eye==null||eye.distanceTo(c)<34?22:12;
            for(int lane=0;lane<3;lane++){Vec3 prev=null;
                for(int j=0;j<=n;j++){
                    double u=j/(double)n,a=spin+lane*TAU/3+u*1.75,rr=r*(.88-.21*u);
                    Vec3 at=radial(c,d,a,rr).add(0,u*(1.5+4.2*progress),0);
                    if(prev!=null)chronoCrest(prev,at,.065*(1-u)+.014,lane==0?WHITE:lane==1?GOLD:CYAN,fade*(1-u)*progress);
                    prev=at;
                }
            }
        }        void hourglass(Vec3 c,Vec3 direction,Vec3 axis,double tick,double fade){
            Vec3 u=side(direction),v=axis.cross(u).normalize();double h=5.7,r=3.8;
            for(int sign:new int[]{-1,1}){
                Vec3 cap=c.add(axis.scale(sign*h));disk(cap,u,v,r,.2,tick*.03,12,GOLD,fade*.95);int N=48;
                for(int j=0;j<N;j++){double a=j*TAU/N,b=(j+1.)*TAU/N;Vec3 A=cap.add(u.scale(Math.cos(a)*r)).add(v.scale(Math.sin(a)*r)),B=cap.add(u.scale(Math.cos(b)*r)).add(v.scale(Math.sin(b)*r));Vec3 C=c.add(u.scale(Math.cos(b)*.45)).add(v.scale(Math.sin(b)*.45)),D=c.add(u.scale(Math.cos(a)*.45)).add(v.scale(Math.sin(a)*.45));quad(A,B,C,D,0,0,1,1,13,CYAN,fade*.36);if(j%8==0)tube(A,D,.11,12,GOLD,fade*.95,6,0);}
                double flow=tick<40?clamp(tick/40.):1-clamp((tick-40)/46.);double fill=sign>0?1-flow:flow;Vec3 sand=c.add(axis.scale(sign*(.2+fill*(h-1))));disk(sand,u,v,Math.max(.2,r*fill*.85),.35,tick*.05,13,CYAN,fade*.95);
            }
            for(int j=0;j<22;j++){double f=((tick*(tick<40?.06:-.075)+j/22.)%1+1)%1;Vec3 at=c.add(axis.scale((f-.5)*h*1.8)).add(u.scale(Math.sin(j*2.4)*.28)).add(v.scale(Math.cos(j*2.4)*.28));shard(at,axis,.12,.7,13,CYAN,fade*.92);}
        }
        void temporalDome(Vec3 c,Vec3 d,double r,double u,double fade,double spin){
            if(r<1)return;int N=48,M=9;
            for(int i=0;i<N;i++)for(int j=0;j<M;j++){
                double a=i*TAU/N+spin*.003,b=(i+1.)*TAU/N+spin*.003,p=j*PI/2/M,q=(j+1.)*PI/2/M;
                double cap=r*.52;Vec3 A=radial(c,d,a,r*Math.cos(p)).add(0,cap*Math.sin(p),0),B=radial(c,d,b,r*Math.cos(p)).add(0,cap*Math.sin(p),0),C=radial(c,d,b,r*Math.cos(q)).add(0,cap*Math.sin(q),0),D=radial(c,d,a,r*Math.cos(q)).add(0,cap*Math.sin(q),0);
                quad(A,B,C,D,0,0,1,1,13,CYAN,fade*(.10+.09*rnd(i,j)));if(i%8==0&&j%2==0)chronoCrest(A,D,.065,GOLD,fade*.70);
            }
            for(int k=0;k<3;k++)timeClock(c.add(0,1+k*1.4,0),d,side(d),Math.max(.1,r*(1-k*.14)),spin*.04*(k%2==0?1:-1),fade*.48,k%2==1);
        }
        void rift(Vec3 c,Vec3 d,double w,double h,double open,double fade,int seed){
            if(timeIndex<0){chaosRift(c,d,w,h,open,fade,seed);return;}
            Vec3 n=side(d);double W=w*Math.max(.08,open);int N=18;
            for(int j=0;j<N;j++){double a=-1+2.*j/N,b=-1+2.*(j+1)/N;double x=W*Math.pow(Math.max(0,1-a*a),.52)*(.68+.32*rnd(seed,j)),y=W*Math.pow(Math.max(0,1-b*b),.52)*(.68+.32*rnd(seed,j+1));Vec3 A=c.add(n.scale(-x)).add(0,a*h,0),B=c.add(n.scale(-y)).add(0,b*h,0),C=c.add(n.scale(y)).add(0,b*h,0),D=c.add(n.scale(x)).add(0,a*h,0),back=d.scale(.65);
                quad(A,B,C,D,0,j/(double)N,1,(j+1.)/N,14,VIOLET,fade*.95);quad(A.subtract(back),B.subtract(back),C.subtract(back),D.subtract(back),0,0,1,1,10,DARK,fade*.91);
                quad(A,B,B.subtract(back),A.subtract(back),0,0,1,1,14,CYAN,fade*.86);quad(D,C,C.subtract(back),D.subtract(back),0,0,1,1,14,BLUE,fade*.90);
                chronoCrest(A,B,.13,WHITE,fade*.97);chronoCrest(D,C,.13,GOLD,fade*.96);
            }
        }
        /** Raised luminous irregular lip with a recessed parallax nebula.
         * Shares no animation or color branch with Chronos' time rift. */
        void chaosRift(Vec3 c,Vec3 d,double w,double h,double open,double fade,int seed){
            if(open<.01||fade<.02||w<.02||h<.02)return;
            Vec3 axis=d.lengthSqr()<.001?p(0,0,1):d.normalize(),n=axis.cross(UP).normalize();
            if(n.lengthSqr()<.001)n=p(1,0,0);
            int N=eye!=null&&eye.distanceTo(c)<38?32:20;
            Vec3 prevL=null,prevR=null,prevBackL=null,prevBackR=null;
            for(int j=0;j<=N;j++){
                double f=j/(double)N,t=2*f-1,e=Math.pow(Math.max(0,1-t*t),.55);
                double r=w*Math.sqrt(open)*e*(.92+.13*Math.sin(t*7+seed)+.09*Math.sin(t*19+age*.07));
                Vec3 mid=c.add(0,t*h*(.45+.55*Math.sqrt(open)),0).add(n.scale(w*e*(.19*Math.sin(t*5+seed)+.10*Math.sin(t*14)))).add(axis.scale(w*.12*e*Math.sin(t*9+age*.035)));
                Vec3 L=mid.subtract(n.scale(r)),R=mid.add(n.scale(r)),LB=L.subtract(axis.scale(r*.26)),RB=R.subtract(axis.scale(r*.26));
                if(j>0){
                    double u=(j-1.)/N;
                    quad(prevBackL,LB,RB,prevBackR,0,u,1,f,14,0xc3c5ff,fade*.94);
                    quad(prevL,L,LB,prevBackL,0,u,1,f,14,0x6474c2,fade*.51);
                    quad(prevR,R,RB,prevBackR,0,u,1,f,14,0x9070d8,fade*.51);
                    // Cyan-violet energetic bank with a thin moving white glint.
                    double pulse=.5+.5*Math.sin(age*.13+j*.47+seed);
                    crest(prevL,L,Math.max(.07,w*.029),mixColor(CYAN,WHITE,.35+.28*pulse),fade*.98);
                    crest(prevR,R,Math.max(.07,w*.029),mixColor(VIOLET,WHITE,.35+.26*pulse),fade*.98);
                    if(j%6==2&&r>.18){
                        Vec3 star=LB.lerp(RB,.19+.62*rnd(seed,j)).add(axis.scale(r*.06));
                        double q=.025+.018*w;crest(star.add(UP.scale(-q)),star.add(UP.scale(q)),q*.38,WHITE,fade*.90);
                        crest(star.subtract(n.scale(q)),star.add(n.scale(q)),q*.38,WHITE,fade*.90);
                    }
                }
                prevL=L;prevR=R;prevBackL=LB;prevBackR=RB;
            }
        }
        void cosmicPortal(Vec3 c,Vec3 d,double r,double u,double fade,double tick){
            double R=r*Math.max(.12,u);Vec3 n=side(d);sphere(c,R*.40,10,DARK,fade,.03);disk(c,d,n,R,2.1,tick*.04,4,VIOLET,fade*.83);
            for(int j=0;j<3;j++){double a=tick*.015*(j%2==0?1:-1)+j;Vec3 axis=turn(d,a),up=side(axis).scale(.72).add(0,.68,0);timeClock(c,axis,up,R*(.71+j*.13),tick*.045,fade*.66,j==1);}
            for(int k=0;k<18;k++){double a=k*TAU/18+tick*.045;Vec3 p=radial(c,d,a,R*(1+.12*rnd(k,4))).add(0,2*Math.sin(a*2),0);shard(p,turn(d,a),.35,.9+1.6*rnd(k,8),14,WHITE,fade*.82);}
        }
        void fragments(Vec3 c,Vec3 d,double r,double u,double fade,int mat,int tint,int count,int seed){
            double q=clamp(u);for(int j=0;j<count;j++){double a=j*TAU/count+rnd(seed,j)*.12,dist=r*(.15+.85*q)*(.55+.45*rnd(seed+1,j));double y=.2+Math.sin(q*PI)*(1+4*rnd(j,seed));Vec3 at=radial(c,d,a,dist).add(0,y,0);shard(at,UP.add(turn(d,a).scale(.5)),.13+.22*rnd(j,seed+2),.4+1.15*rnd(j,seed+4),mat,tint,fade*(1-q*.55));}
        }
        void repeatingClock(Vec3 c,Vec3 d,double a,double fade){
            for(int beat=0;beat<2;beat++){
                double start=beat*20,alpha=envelope(a,start,start+9,.75,4);if(alpha<=.01)continue;
                double u=clamp((a-start)/12.);Vec3 axis=beat==0?d:d.scale(-1);
                clockSector(c,axis,.8,21,-PI/2,PI/2,u,fade*alpha,beat!=0);
                // One great two-handed clock measures each of the opposed
                // halves. Hands rotate reversed in the second beat.
                Vec3 top=c.add(0,9.1,0);
                timeClock(top,axis,side(axis).scale(.92).add(0,.40,0),5.7,age*.16+u*PI,fade*alpha,beat!=0);
                for(int j=0;j<6;j++){
                    double ang=-PI/2+PI*(j+.5)/6.;
                    Vec3 at=radial(c,axis,ang,16.4).add(0,2.8+4*Math.sin(u*PI),0);
                    timeClock(at,side(turn(axis,ang)),UP,1.12,u*TAU+j,fade*alpha*.85,beat!=0);
                }
            }
        }
        void reversedTime(Vec3 o,Vec3 d,double a,double fade,int count){
            double u=clamp(a/24.),rewind=1-ease((a-21)/6.);
            if(rewind>.01){
                ruinsReversed(o,d,u,count,fade*rewind);
                Vec3 at=o.add(0,8,0);timeClock(at,side(d),UP,3.5,age*.13+a*.2,fade*rewind,true);
                timeClock(at.add(0,-1.7,0),d,side(d),2.3,age*.16,fade*rewind*.72,true);
            }
            double burst=envelope(a,24,35,.7,4);
            if(burst>.01){double q=clamp((a-24)/14.);Vec3 axis=d.scale(-1);clockSector(o,axis,.8,21,-Math.toRadians(105),Math.toRadians(105),1-q,fade*burst,true);
                for(int i=0;i<7;i++){
                    double ang=Math.toRadians(-90+30*i);Vec3 p=radial(o,axis,ang,15.5*(1-.52*q)).add(0,2+3*Math.sin(q*PI),0);
                    timeClock(p,side(turn(axis,ang)),UP,1.4,q*TAU+i,fade*burst*.82,true);
                }}
        }
        void temporalAnchor(Vec3 q,Vec3 o,Vec3 d,double u,double fade,boolean trigger){
            pastAnchor(q,o,d,u,trigger,fade);
            Vec3 c=q.add(0,3.7,0);timeClock(c,side(d),UP,2.5,age*.05,fade*.86,trigger);
            if(trigger){
                timeClock(o.add(0,6.2,0),side(d),UP,2.4,age*.12,fade*.86,true);
                ribbon(q.add(0,1.4,0),c,.48,TAU*1.3,13,WHITE,fade*.82,3);
            }
        }
        void counterClock(Vec3 o,Vec3 d,double u,double fade){
            clockSector(o,d,.8,18,-PI/2,PI/2,u,fade,false);
            Vec3 c=o.add(d.scale(2.1)).add(0,6.4,0);
            timeClock(c,side(d),UP,3.4+u,age*.19,fade*.97,true);
            for(int k=0;k<8;k++){
                double a=k*TAU/8+u*.4;Vec3 P=dialPoint(c,side(d),UP,a,3.8+2*u,0);
                shard(P,P.subtract(c),.24,.84,12,WHITE,fade*.86);
            }
        }
        void zeroHour(Vec3 c,Vec3 d,double a,double fade){
            Vec3 top=c.add(0,14.8,0),n=side(d);
            // A monument-sized astronomical clock with stacked working gears.
            timeClock(top,d,n,8.6,age*.078+a*.19,fade*.98,false);
            timeClock(top.add(0,-2.8,0),turn(d,.62),UP,5.5,age*.091-a*.18,fade*.75,true);
            for(int sideSign:new int[]{-1,1}){
                Vec3 p=top.add(n.scale(sideSign*8.7)).add(0,-2.0,0);
                timeClock(p,d,UP,2.7,age*.13*sideSign,fade*.86,sideSign<0);
            }
            for(int beat=0;beat<3;beat++){
                double start=3+20*beat,vis=envelope(a,start,start+5,.7,5.5);if(vis<=.01)continue;
                double u=clamp((a-start)/10.),gap=Math.toRadians(30),alpha=fade*vis;Vec3 axis=turn(d,beat*Math.toRadians(35));
                clockSector(c,axis,4.5,36,gap,PI-gap,u,alpha,beat==2);
                clockSector(c,axis,4.5,36,PI+gap,TAU-gap,u,alpha,beat==2);
                clockSector(c,axis,0,4.5,0,TAU,u,alpha,false);
                for(int sideIndex=0;sideIndex<2;sideIndex++)for(int k=0;k<5;k++){
                    double ang=sideIndex*PI+gap+(PI-2*gap)*(k+.5)/5.;
                    Vec3 at=radial(c,axis,ang,20+(k%2)*9).add(0,4.8+2.6*Math.sin(u*PI),0);
                    timeClock(at,side(turn(axis,ang)),UP,2.9,u*TAU+beat,alpha*.92,beat==2);
                }
            }
        }
        void acceleratedTime(Vec3 c,Vec3 d,double a,double fade){
            double[] inner={.8,8,16},outer={12,24,34},angles={0,110,-110},width={90,100,100};
            for(int beat=0;beat<3;beat++){
                double start=beat*12,alpha=envelope(a,start,start+7,.7,4);if(alpha<=.01)continue;
                double u=clamp((a-start)/11.),half=Math.toRadians(width[beat]);Vec3 axis=turn(d,Math.toRadians(angles[beat]));
                clockSector(c,axis,inner[beat],outer[beat],-half,half,u,fade*alpha,false);
                // Successively faster time-echoes and mechanical wheels rush
                // through the actual damaging arc, not a straight slash.
                for(int j=0;j<4;j++){
                    double ang=-half*.82+half*1.64*clamp(u-j*.12);
                    Vec3 at=radial(c,axis,ang,inner[beat]+(outer[beat]-inner[beat])*.70).add(0,2.3+j*.48,0);
                    timeClock(at,side(turn(axis,ang)),UP,1.5+j*.22,age*.19*(1+beat)+j,fade*alpha*(.95-j*.15),false);
                    if(j<3)humanEcho(at.add(0,-2.2,0),turn(axis,ang),1.9,fade*alpha*(.53-j*.12));
                }
            }
        }
        void timeLoop(Vec3 c,Vec3 d,double a,double fade,int rewound){
            for(int beat=0;beat<2;beat++){
                double start=beat==0?4:22,alpha=envelope(a,start,start+6,.75,5);if(alpha<=.01)continue;
                double u=clamp((a-start)/11.);
                for(int k=beat;k<8;k+=2){
                    double A=k*PI/4,B=(k+1.)*PI/4;clockSector(c,d,4,25,A,B,u,fade*alpha,beat!=0);
                    for(int j=0;j<2;j++){
                        double ang=A+(B-A)*(j+.5)/2.;Vec3 at=radial(c,d,ang,14+j*5).add(0,4.4+j*1.7,0);
                        timeClock(at,side(turn(d,ang)),UP,1.8+j*.45,age*.15+j,fade*alpha,beat!=0);
                    }
                }
                clockSector(c,d,0,4,0,TAU,u,fade*alpha,beat!=0);
                Vec3 top=c.add(0,9.25,0);
                timeClock(top,turn(d,.32),side(turn(d,.32)).scale(.65).add(0,.76,0),4.4,age*.16,fade*alpha,beat!=0);
                timeClock(top.add(0,2.6,0),turn(d,-.5),UP,3.3,age*.13,fade*alpha*.92,beat==0);
                if(rewound>0)for(int j=0;j<Math.min(4,rewound);j++){Vec3 at=radial(c,d,j*TAU/Math.max(1,rewound),3).add(0,1,0);humanEcho(at,d,1.3,fade*alpha*.68);}
            }
        }
        void causalSever(Vec3 c,Vec3 d,double a,double fade){
            double u=clamp(a/16.),after=1-ease((a-7)/9.);
            // The past-position echo trails curve into the actual target disk.
            for(int i=3;i>=0;i--){
                double orbit=i*.48*(1-ease(a/7.)),r=i*.85*(1-ease(a/7.));
                Vec3 at=radial(c,d,orbit-PI*.4,r);
                humanEcho(at,turn(d,orbit),1.10+i*.04,fade*(i==0?.94:.68-i*.11)*after);
            }
            if(a>=2){
                double hit=clamp((a-2)/12.);
                curvedField(c,d,0,8,0,TAU,hit,fade*.91*after,true,1);
                scytheSweep(c,turn(d,hit*PI*.54),8,-PI*.82,PI*.82,hit,true,fade*.98*after);
                // Two asymmetric opposing temporal curved planes rise within
                // the actual disk and meet at the old location.
                for(int k:new int[]{-1,1})for(int j=0;j<18;j++){
                    double t=j/18.,T=(j+1.)/18.,ang=k*.42+t*PI*.82,b=k*.42+T*PI*.82;
                    Vec3 A=radial(c,d,ang,7.4).add(0,.24+2.1*Math.sin(PI*t)*Math.sin(PI*hit),0),
                         B=radial(c,d,b,7.4).add(0,.24+2.1*Math.sin(PI*T)*Math.sin(PI*hit),0),
                         D=radial(c,d,ang,3.1).add(0,.3,0),C=radial(c,d,b,3.1).add(0,.3,0);
                    quad(A,B,C,D,t,0,T,1,13,TEAL,fade*.68*after*near(A,C,.5));chronoCrest(A,B,.16,GOLD,fade*.91*after);
                }
            }
        }
        void temporalIncisions(Vec3 c,Vec3 d,double radius,double u,double fade){
            double q=clamp(u*1.6),height=.45+2.7*Math.sin(PI*q);
            // Four broad clock-glass fragments converge on the exact past
            // point. The arms leave clear space between each incision.
            for(int side:new int[]{-1,1})for(int dir:new int[]{-1,1}){
                Vec3 A=basis(c,d,dir*radius,0,.12),B=basis(c,d,0,side*radius,.12);
                Vec3 C=basis(c,d,dir*radius*.45,side*radius*.31,height),D=basis(c,d,dir*radius*.18,side*radius*.12,height*.45);
                // Dark interior with a hot fractured gold profile; all
                // vertices fit inside the existing 7.5-block diamond.
                face(A,C,D,12,GOLD,fade*.90*near(A,C,.45));face(B,C,D,13,TEAL,fade*.84*near(B,C,.45));
                chronoCrest(A,C,.19,GOLD,fade*.95);chronoCrest(C,B,.16,TEAL,fade*.89);
                chronoCrest(C,D,.12,WHITE,fade*.87);
            }
        }
        void mortalPendulum(Vec3 o,Vec3 d,double u,double fade,boolean reversed){
            double half=Math.toRadians(90),angle=-half+2*half*ease(u);
            Vec3 hinge=o.add(0,7.7,0),axis=turn(d,angle),tip=o.add(axis.scale(17.0)).add(0,.95+2.8*Math.pow(Math.abs(2*u-1),1.5),0);
            // A true overhead pendulum with sculpted metal blade and chain;
            // its delayed reflection hangs from the opposite side.
            tube(hinge,tip,.12,12,GOLD,fade*.90,15,PI*.4);
            for(int j=0;j<8;j++){Vec3 at=hinge.lerp(tip,(j+.5)/8.);shard(at,tip.subtract(hinge),.24,.31,12,WHITE,fade*.64);}
            Vec3 n=side(axis);Vec3 A=tip.add(n.scale(-3.5)),B=tip.add(n.scale(3.5)),C=tip.add(axis.scale(2.5)).add(0,-.55,0);
            for(int j=0;j<18;j++){double t=j/18.,T=(j+1.)/18.;Vec3 P=A.lerp(B,t).add(axis.scale(1.1*Math.sin(t*PI))),Q=A.lerp(B,T).add(axis.scale(1.1*Math.sin(T*PI)));
                Vec3 R=P.lerp(C,.68),S=Q.lerp(C,.68);quad(P,Q,S,R,0,t,1,T,12,reversed?TEAL:GOLD,fade*.92*near(P,Q,.8));}
            // Substantial dangerous radius; keep back angle open, rather than an all-round ring.
            scytheSweep(o,d,21,-half,half,u,reversed,fade*.82);
        }
        void hourglassDominion(Vec3 o,Vec3 d,double s,double fade){
            Vec3 n=side(d),center=o.add(0,9.3,0);double h=4.1,turn=age*.016;
            // Two inverted glass chambers, engraved bronze caps and a flowing sand spine.
            for(int sign:new int[]{-1,1}){
                Vec3 cap=center.add(0,sign*h,0);
                disk(cap,d,n,3.05,.16,turn,12,GOLD,fade*.86);
                int N=36;
                for(int j=0;j<N;j++){double a=j*TAU/N+turn,b=(j+1.)*TAU/N+turn;
                    Vec3 A=radial(cap,d,a,2.7),B=radial(cap,d,b,2.7),C=radial(center,d,b,.35),D=radial(center,d,a,.35);
                    quad(A,B,C,D,j/(double)N,0,(j+1.)/N,1,13,TEAL,fade*.38*near(A,C,.3));
                    if(j%9==0){Vec3 edge=radial(cap,d,a,3.05).add(0,sign*.4,0);tube(A,edge,.13,12,GOLD,fade*.95,2,0);Vec3 low=radial(center,d,a,3.05);tube(edge,low,.14,12,GOLD,fade*.83,7,.4);chronoCrest(edge,low,.085,GOLD,fade*.84);chronoCrest(A,D,.08,TEAL,fade*.68);}
                }
                Vec3 sand=center.add(0,sign*(h*(sign>0?1-s:s)+.20),0);
                disk(sand,d,n,Math.max(.25,2.45*(sign>0?1-s:s)),.38,turn,2,GOLD,fade*.80);
            }
            Vec3 sandTop=center.add(0,h-.4,0),sandBottom=center.add(0,-h+.45,0);ribbon(sandTop,sandBottom,.52,TAU*2,13,WHITE,fade*.85,3);chronoCrest(sandTop,sandBottom,.13,GOLD,fade*.86);
            // Two curved opposing danger fans. Both front/back 50-degree
            // escape wedges stay open outside the real r4.5 center disk.
            double gap=Math.toRadians(25),wave=.67+.16*Math.sin(age*.20);
            clockSector(o,d,4.5,16,gap,PI-gap,s,fade*wave,false);
            clockSector(o,d,4.5,16,PI+gap,TAU-gap,s,fade*wave,false);
            clockSector(o,d,0,4.5,0,TAU,s,fade*wave,false);
            timeClock(center.add(0,5.2,0),d,n,3.85,age*.03,fade*.85,false);
            // Sand grains and clock shards suspended at different heights;
            // time is locally arrested, not a billboard of particles.
            for(int sideIndex=0;sideIndex<2;sideIndex++)for(int j=0;j<5;j++){
                double ang=sideIndex*PI+gap+(PI-2*gap)*(j+.5)/5.;
                Vec3 at=radial(o,d,ang,9.3+(j%2)*4.7).add(0,2.5+2.1*rnd(j,sideIndex),0);
                timeClock(at,side(turn(d,ang)),UP,1.35,s*PI,fade*.78,true);
                shard(at.add(0,.2,0),UP,.23,.64,13,TEAL,fade*.85);
            }
        }
        void ruinsReversed(Vec3 o,Vec3 d,double s,int count,double fade){
            Vec3 center=o.add(0,3.2,0);
            double glow=.28+.65*s;
            // Broken temporal fragments run inward instead of outward.
            for(int j=0;j<18;j++){double angle=j*TAU/18+(1-s)*1.7,r=2.1+11*(1-s)*rnd(j,22);Vec3 c=radial(o,d,angle,r).add(0,.5+2.1*rnd(j,9),0);
                shard(c,center.subtract(c),.22+.25*rnd(j,3),.55,12,HOT,fade*.61);
                if(j%3==0)ribbon(c,center,.27,TAU,13,TEAL,glow*fade,2);}
            // One clearly arrow-shaped streak per actual redirected projectile (bounded).
            for(int j=0;j<Math.min(8,count);j++){Vec3 pos=radial(o,d,j*TAU/8+age*.038,2+8*(1-s)).add(0,2.3+j%3*.39,0);Vec3 to=center.subtract(pos).normalize();
                tube(pos,pos.add(to.scale(1.8)),.09,13,WHITE,fade*.94,6,0);shard(pos.add(to.scale(1.9)),to,.26,.50,12,GOLD,fade*.90);}
            sphere(center,.35+glow*.56,2,GOLD,fade*.83,.13);
        }
        void pastAnchor(Vec3 q,Vec3 o,Vec3 d,double s,boolean triggered,double fade){
            Vec3 n=side(d),c=q.add(0,.10,0);
            humanEcho(c,d,1.05,fade*(triggered?.44:.74));
            // Four distinct axial time splinters, not an enclosing circle.
            for(int j=0;j<4;j++){
                Vec3 axis=turn(d,j*PI*.5);double lift=.68+.22*Math.sin(age*.15+j);
                Vec3 A=c.add(axis.scale(2.8)).add(0,.18,0),B=A.add(0,lift,0);
                shard(B,UP,.27,.45,12,GOLD,fade*.85);tube(A,B,.10,12,WHITE,fade*.64,3,.25);
                ribbon(B,c.add(0,.90,0),.15,PI,13,TEAL,fade*.45,1);
            }
            Vec3 at=c.add(0,1.25,0),source=o.add(0,4.0,0);
            if(triggered){ribbon(source,at,.86,TAU*1.7,13,TEAL,fade*.96,3);for(int i=0;i<4;i++){Vec3 axis=turn(d,i*PI*.5);fracturedPanel(c,axis,.2,5,-.16,.16,s,fade*.60,true,i+13);}}
            else ribbon(source,at,.16,TAU,13,TEAL,fade*.46,2);
        }
        void reverseHarvest(Vec3 o,Vec3 d,double s,double fade){
            scytheSweep(o,d,21,-Math.toRadians(105),Math.toRadians(105),s,true,fade*.95);
            for(int j=0;j<11;j++){
                double a=Math.toRadians(-105+21*j);Vec3 axis=turn(d,a),P=o.add(axis.scale(19.8)).add(0,.7,0),Q=o.add(axis.scale(2+s*8)).add(0,3.1,0);
                ribbon(P,Q,.44,TAU,13,WHITE,fade*.8,2);shard(P,axis,.27,1.0,12,GOLD,fade*.80);
            }
        }
        void phaseRiposte(Vec3 o,Vec3 d,double s,double fade){
            double half=Math.toRadians(90);
            // Counter crosses at a bright focus and peels into an actual frontal sector.
            scytheSweep(o,d,18,-half,half,s,false,fade*.98);
            for(int j=-2;j<=2;j++){
                Vec3 axis=turn(d,j*half/2.1),p=o.add(axis.scale(13+4*s)).add(0,1.4,0);
                shard(p,axis,.25,.95,12,HOT,fade*.90);
            }
            Vec3 n=side(d);ribbon(o.add(n.scale(-4)).add(0,4.8,0),o.add(n.scale(4)).add(d.scale(9)).add(0,.4,0),1.15,PI,13,WHITE,fade*.86,3);
        }
        void epochVerdict(Vec3 c,Vec3 d,double a,double fade){
            for(int beat=0;beat<3;beat++){
                double start=3+20*beat,visible=envelope(a,start,start+5,.7,5.5);
                if(visible<=.01)continue;
                double u=clamp((a-start)/10.);Vec3 axis=turn(d,beat*Math.toRadians(35));
                double gap=Math.toRadians(30),alpha=fade*visible;
                curvedField(c,axis,4.5,36,gap,PI-gap,u,alpha,true,6+beat);
                curvedField(c,axis,4.5,36,PI+gap,TAU-gap,u,alpha,true,6+beat);
                curvedField(c,axis,0,4.5,0,TAU,u,alpha,true,6+beat);
                // Colossal clockwork teeth and engraved chronal blades
                // positioned at real arc intervals, not rectangular towers.
                for(int side:new int[]{0,1})for(int k=0;k<5;k++){
                    double ang=side*PI+gap+(PI-gap*2)*(k+.5)/5.;
                    double radius=23.5+(k%2)*7.0;
                    polarMonolith(c,axis,ang,radius,.12,4.5,36,9.2+(beat==2?2:0),u,alpha,true,k+beat*7);
                }
            }
            // A sculptural overhead clockwork seal uses engraved bronze,
            // tilted actual temporal texture and glowing winding mechanism.
            Vec3 top=c.add(0,10.6,0),n=side(d);
            double ang=age*.023;
            disk(top,d,n,4.9,.32,ang,12,GOLD,fade*.83);
            disk(top,turn(d,ang*.7),UP,4.1,.38,-ang,13,TEAL,fade*.67);
            for(int j=0;j<12;j++){
                Vec3 P=radial(top,d,j*TAU/12+ang,4.9),Q=radial(top,d,j*TAU/12+ang,3.8);
                chronoCrest(P,Q,.14,GOLD,fade*.92);
            }
            Vec3 hand=top.add(turn(d,a*.16).scale(4.6));chronoCrest(top,hand,.135,WHITE,fade*.96);
        }
        void clockMonolith(Vec3 c,Vec3 d,double x,double z,double halfWidth,double height,double u,double fade,int seed){
            if(fade<.025)return;
            double raised=.22+.78*ease(u*3.4),h=height*raised,tilt=(rnd(seed,5)-.5)*1.3;
            Vec3 A=basis(c,d,x-halfWidth*.22,z-halfWidth,.12),B=basis(c,d,x+halfWidth*.22,z+halfWidth,.12);
            Vec3 C=basis(c,d,x+tilt,z+halfWidth*.72,h*.82),D=basis(c,d,x+tilt,z-halfWidth*.72,h*.82);
            Vec3 tip=basis(c,d,x+tilt*.5,z,h),center=basis(c,d,x+.32,z,h*.48);
            // Bronze rails, glass dark facets, and a sharply illuminated
            // interior split. This is a broken temporal monument.
            quad(A,B,C,D,0,0,1,1,12,GOLD,fade*.80*near(A,C,.66));
            face(D,C,tip,12,GOLD,fade*.90*near(D,C,.50));
            face(A,center,D,13,TEAL,fade*.92*near(A,D,.51));face(B,C,center,13,TEAL,fade*.92*near(B,C,.51));
            chronoCrest(A,D,.18,GOLD,fade*.98);chronoCrest(B,C,.18,GOLD,fade*.98);
            chronoCrest(D,tip,.20,GOLD,fade*.94);chronoCrest(C,tip,.20,GOLD,fade*.94);
            chronoCrest(A.lerp(B,.5),center,.16,TEAL,fade*.98);chronoCrest(center,tip,.17,TEAL,fade*.98);
            for(int j=0;j<4;j++){
                double t=.22+.14*j;Vec3 left=A.lerp(D,t),right=B.lerp(C,t);
                Vec3 L=left.lerp(right,.24),R=left.lerp(right,.76);
                chronoCrest(L,R,.095,j%2==0?GOLD:TEAL,fade*.88);
            }
        }
        Vec3 basis(Vec3 c,Vec3 d,double x,double z,double y){
            return c.add(d.scale(x)).add(side(d).scale(z)).add(0,y,0);
        }
        /** Texture-rich rectilinear matter plane; all vertices stay in its
         * damage footprint. Ridges, fissured tiles and hinged vertical folds
         * provide depth without opaque floors or duplicate expanding rings.
         * Mesh complexity scales with the panel size, capped per axis. */
        void fracturedPanel(Vec3 c,Vec3 d,double x0,double x1,double z0,double z1,double u,double fade,boolean chrono,int seed){
            if(fade<.012||x1-x0<.025||z1-z0<.025)return;
            double fold=Math.sin(PI*clamp(u)),span=Math.max(x1-x0,z1-z0),H=.19+(chrono?2.7:3.5)*fold*(1+.58*ease((span-10)/26.));
            int N=Math.max(1,Math.min(8,(int)Math.ceil((x1-x0)/4.5))),M=Math.max(1,Math.min(5,(int)Math.ceil((z1-z0)/5.5)));
            int mat=chrono?12:14,edge=chrono?13:15,tint=chrono?GOLD:VIOLET,glow=chrono?TEAL:CYAN;
            for(int i=0;i<N;i++)for(int j=0;j<M;j++){
                double t=i/(double)N,T=(i+1.)/N,a=j/(double)M,b=(j+1.)/M;
                double X=x0+(x1-x0)*t,Y=x0+(x1-x0)*T,z=z0+(z1-z0)*a,Z=z0+(z1-z0)*b;
                double margin=Math.min(.1,Math.min((Y-X)*.09,(Z-z)*.09));
                X+=margin;Y-=margin;z+=margin;Z-=margin;
                double ridge=.70+.30*rnd(i*16+j,seed),h=H*ridge;
                Vec3 A=basis(c,d,X,z,.12),B=basis(c,d,Y,z,.12),C=basis(c,d,Y,Z,.12),D=basis(c,d,X,Z,.12),
                    F=basis(c,d,X+(Y-X)*.35,z+(Z-z)*.45,h),G=basis(c,d,Y-(Y-X)*.20,z+(Z-z)*.62,.45*h);
                double vis=near(A,C,.40),tone=.68+.32*rnd(i*16+j,seed+31);
                // Individual fractured slabs have their own broad faces and
                // continuous glowing bevels, preserving gaps even at distance.
                quad(A,B,G,F,0,0,1,1,mat,chrono?GOLD:WHITE,fade*(chrono?.91:.82)*tone*vis);
                quad(D,F,G,C,0,0,1,1,mat,chrono?WHITE:VIOLET,fade*(chrono?.78:.62)*vis);
                quad(A,B,C,D,0,0,1,1,edge,chrono?HOT:BLUE,fade*.25*vis);
                if(chrono){chronoCrest(F,G,.16+.11*fold,TEAL,fade*.97);if((i*3+j+seed)%2==0)chronoCrest(A,F,.085+.06*fold,GOLD,fade*.94);}
                else {crest(F,G,.10+.09*fold,glow,fade*.94);if((i*3+j+seed)%2==0)crest(A,F,.055+.045*fold,VIOLET,fade*.78);}
                if((i*3+j+seed)%4==0&&fold>.001){
                    Vec3 at=F.lerp(G,.50);shard(at,UP.add(d.scale(.18)),.12+.18*ridge,.45+.45*fold,mat,glow,fade*.68);}
            }
        }
        private record P2(double x,double z) {
            P2 lerp(P2 q,double t){return new P2(x+(q.x-x)*t,z+(q.z-z)*t);}
        }
        // Sutherland-Hodgman half-plane clipping to keep luminous geometry
        // on the actual damaging side of an oriented safe lane.
        java.util.List<P2> clipped(java.util.List<P2> poly,double ux,double uz,double bound){
            if(poly.isEmpty())return poly;var out=new java.util.ArrayList<P2>(poly.size()+2);
            P2 a=poly.getLast();double da=ux*a.x+uz*a.z-bound;
            for(P2 b:poly){double db=ux*b.x+uz*b.z-bound;
                if((da<=0)!=(db<=0))out.add(a.lerp(b,da/(da-db)));
                if(db<=0)out.add(b);a=b;da=db;
            }
            return out;
        }
        java.util.List<P2> rectangle(double x0,double x1,double z0,double z1){
            return java.util.List.of(new P2(x0,z0),new P2(x1,z0),new P2(x1,z1),new P2(x0,z1));
        }
        void foldedPoly(Vec3 c,Vec3 axis,java.util.List<P2> tile,double u,double fade,boolean chrono,int seed){
            if(tile.size()<3||fade<.012)return;
            double x=0,z=0;for(P2 p:tile){x+=p.x;z+=p.z;}x/=tile.size();z/=tile.size();
            double lift=.40+(chrono?2.3:5.2)*Math.sin(PI*clamp(u))*(.55+.45*rnd(seed,4));
            int mat=chrono?13:14,tint=chrono?TEAL:VIOLET,edge=chrono?GOLD:CYAN;
            Vec3 center=basis(c,axis,x,z,lift);
            for(int k=0;k<tile.size();k++){
                P2 a=tile.get(k),b=tile.get((k+1)%tile.size());
                Vec3 A=basis(c,axis,a.x,a.z,.12),B=basis(c,axis,b.x,b.z,.12),C=A.lerp(center,.63),D=B.lerp(center,.63);
                face(A,B,center,mat,chrono?TEAL:WHITE,fade*.84*near(A,B,.5));
                crest(C,D,.13,edge,fade*.96);
                if((k+seed)%2==0)crest(A,center,.083,chrono?GOLD:VIOLET,fade*.80);
            }
        }
        void diamondPanels(Vec3 c,Vec3 d,double radius,double coneDegrees,double u,double fade,boolean chrono,int seed){
            double cone=Math.tan(Math.toRadians(coneDegrees));int N=4;
            for(int sx:new int[]{-1,1})for(int sz:new int[]{-1,1})for(int i=0;i<N;i++)for(int j=0;j<N;j++){
                double x0=sx*radius*i/N,x1=sx*radius*(i+1.)/N,z0=sz*radius*j/N,z1=sz*radius*(j+1.)/N;
                var poly=clipped(rectangle(Math.min(x0,x1),Math.max(x0,x1),Math.min(z0,z1),Math.max(z0,z1)),sx,sz,radius);
                if(coneDegrees>0)poly=clipped(poly,cone,-sz,0);
                foldedPoly(c,d,poly,u,fade,chrono,seed+sx*7+sz*9+i*8+j);
            }
        }
        /** A curved, dimensional AOE: arc of hit terrain, moving wave lip,
         * broken sculptural blades and bright post-impact edges. Not an
         * artificial telegraph. The entire footprint stays between inner and
         * outer radii and within these server-supplied angles. */
        void curvedField(Vec3 c,Vec3 d,double inner,double outer,double begin,double end,double u,double fade,boolean chrono,int style){
            if(fade<.014||outer-inner<.08||end-begin<.01)return;
            if(!chrono){fractureField(c,d,inner,outer,begin,end,u,fade,style);return;}
            double q=clamp(u),pulse=Math.sin(PI*q),expand=.12+.88*ease(q*1.9);
            double waveRadius=inner+(outer-inner)*expand;
            int N=Math.max(12,Math.min(58,(int)Math.ceil((end-begin)*9.4)));
            int surf=chrono?13:8;
            int warm=chrono?GOLD:VIOLET,cool=chrono?TEAL:CYAN;
            for(int j=0;j<N;j++){
                double a=begin+(end-begin)*j/N,b=begin+(end-begin)*(j+1.)/N;
                double rib=.70+.30*Math.sin(a*5+style*.8+q*2.5),rib2=.70+.30*Math.sin(b*5+style*.8+q*2.5);
                double r=Math.max(inner,waveRadius-(outer-inner)*.26),R=Math.min(outer,waveRadius);
                Vec3 A=radial(c,d,a,inner).add(0,.13,0),B=radial(c,d,b,inner).add(0,.13,0),
                    C=radial(c,d,b,outer).add(0,.18,0),D=radial(c,d,a,outer).add(0,.18,0);
                double edgeHeight=(.35+Math.min(6.7,outer*.15)*pulse);
                Vec3 E=radial(c,d,a,R).add(0,.22+edgeHeight*rib,0),F=radial(c,d,b,R).add(0,.22+edgeHeight*rib2,0),
                    G=radial(c,d,a,r).add(0,.18,0),H=radial(c,d,b,r).add(0,.18,0);
                // Actual hit surface is translucent and close-camera aware;
                // the moving bright edge grows on impact, and curls back.
                quad(A,B,C,D,j/(double)N,0,(j+1.)/N,1,surf,chrono?TEAL:VIOLET,fade*.26*near(A,C,.35));
                quad(G,H,F,E,0,0,1,1,chrono?0:14,chrono?WHITE:WHITE,fade*.87*near(G,F,.80));
                Vec3 K=radial(c,d,a,Math.max(inner,R-(outer-inner)*.12)).add(0,.29+edgeHeight*.56*rib,0),L=radial(c,d,b,Math.max(inner,R-(outer-inner)*.12)).add(0,.29+edgeHeight*.56*rib2,0);
                quad(K,L,F,E,0,0,1,1,chrono?13:15,chrono?TEAL:VIOLET,fade*.54*near(K,F,.60));
                Vec3 ridgeA=radial(c,d,a,Math.max(inner,R-(outer-inner)*.06)).add(0,.25+edgeHeight*rib*.69,0);
                Vec3 ridgeB=radial(c,d,b,Math.max(inner,R-(outer-inner)*.06)).add(0,.25+edgeHeight*rib2*.69,0);
                Vec3 baseA=radial(c,d,a,R).add(0,.23,0),baseB=radial(c,d,b,R).add(0,.23,0);
                // Back face and tapered bevel create a cross-sectional
                // temporal shockwave, visible from the side as well as top.
                quad(E,F,baseB,baseA,0,0,1,1,12,GOLD,fade*.70*near(E,baseB,.5));
                quad(ridgeA,ridgeB,F,E,0,0,1,1,13,TEAL,fade*.73*near(ridgeA,F,.4));
                if(chrono)chronoCrest(E,F,.16+.12*pulse,warm,fade*.95);
                else cosmicCrest(E,F,.18+.14*pulse,cool,fade*.95);
                // Raised discontinuous metallic and cosmic shards ride a
                // secondary curved layer, never an all-flat expanding line.
                if(j%5==0){
                    double rad=(r+R)*.5;Vec3 P=radial(c,d,(a+b)*.5,rad).add(0,.25+.50*edgeHeight,0);
                    shard(P,UP.add(turn(d,a).scale(.25)),.26+.10*rib,.80+.50*pulse,chrono?12:11,cool,fade*.84);
                }
            }
        }
        /** Spatial window with asymmetric lightning-cut boundaries, deep
         * authored starfield interior, and secondary parallax nebula. Its
         * polar coordinates are bounded to the actual danger sector. */
        void spaceTear(Vec3 c,Vec3 d,double mid,double half,double radius,double low,double high,
                       double height,double u,double fade,int seed){
            if(fade<.018||half<.01)return;
            int N=12;double opening=.28+.72*Math.sin(PI*clamp(.15+.79*u)),H=height*opening;
            double hbase=.75+.6*Math.sin(seed*2.7),rad=Math.clamp(radius,low,high);
            Vec3[] upper=new Vec3[N+1],lower=new Vec3[N+1],backU=new Vec3[N+1],backL=new Vec3[N+1],inside=new Vec3[N+1];
            for(int j=0;j<=N;j++){
                double t=j/(double)N,a=mid+(2*t-1)*half,tip=Math.pow(Math.sin(PI*t),.55);
                double bend=(rnd(seed,j)-.5)*Math.min(2.5,(high-low)*.22)*tip;
                double r=Math.clamp(rad+bend,low,high);
                double depth=Math.min((high-low)*.20,Math.max(.35,H*.27))*tip;
                double center=H*(.46+.18*Math.sin(t*TAU+seed)+.08*Math.sin(t*PI*5+seed*.7))+hbase;
                double wide=H*tip*(.22+.55*rnd(seed+21,j));Vec3 P=radial(c,d,a,r);
                // Tilt every opening through radial depth as well as elevation.
                double rU=Math.clamp(r+depth*.63*Math.sin(seed*.57+t*PI),low,high);
                double rL=Math.clamp(r-depth*.48*Math.sin(seed*.57+t*PI),low,high);
                upper[j]=radial(c,d,a,rU).add(0,center+wide,0);
                lower[j]=radial(c,d,a,rL).add(0,Math.max(.24,center-wide*.72),0);
                double rBack=Math.clamp(r-depth,low,high);
                backU[j]=radial(c,d,a,rBack).add(0,center+wide*.68,0);
                backL[j]=radial(c,d,a,rBack).add(0,Math.max(.24,center-wide*.49),0);
                if(j==0||j==N){Vec3 point=P.add(0,center,0);upper[j]=point;lower[j]=point;backU[j]=point;backL[j]=point;}
                inside[j]=P.add(0,center,0);
            }
            for(int j=0;j<N;j++){
                double t=j/(double)N,T=(j+1.)/N;Vec3 A=lower[j],B=lower[j+1],C=upper[j+1],D=upper[j];
                double vis=near(A,C,.50);if(vis<.01)continue;
                Vec3 U=backU[j],V=backU[j+1],L=backL[j],R=backL[j+1];
                // Recessed starfield and contrasting folded walls: no flat
                // billboard covers the mouth. Oblique cameras see the cavity.
                quad(L,R,V,U,t,0,T,1,15,WHITE,fade*.95*vis);
                quad(A,B,R,L,t,0,T,1,14,BLUE,fade*.83*vis);
                quad(D,U,V,C,t,0,T,1,14,VIOLET,fade*.83*vis);
                Vec3 I=inside[j],J=inside[j+1];
                quad(A.lerp(L,.45),B.lerp(R,.45),V,U,t,.10,T,.90,14,j%3==0?VIOLET:WHITE,fade*.26*vis);
                cosmicCrest(A,B,.12,VIOLET,fade*.97);cosmicCrest(D,C,.14,j%3==1?CYAN:VIOLET,fade*.98);
                if(j%3==1&&j<N-1){
                    double a=mid+(2*(j+.4)/N-1)*half;
                    Vec3 edge=upper[j],tip=radial(c,d,a,Math.clamp(rad-.5-rnd(seed,j)*.65,low,high)).add(0,edge.y-c.y+H*(.13+.22*rnd(seed+33,j)),0);
                    Vec3 fork=edge.lerp(tip,.55).add(0,.14,0);
                    cosmicCrest(edge,fork,.075,BLUE,fade*.88);cosmicCrest(fork,tip,.045,WHITE,fade*.80);
                    if(j%6==1){Vec3 fragment=tip.add(0,.22+.32*rnd(seed,j),0);shard(fragment,UP.add(turn(d,a).scale(.45)),.16+.10*rnd(seed,j),.42+.35*rnd(seed+9,j),15,VIOLET,fade*.94);}
                }
            }
        }
        /** A wide tilted space pocket with actual beveled depth. Located
         * safely inside its radial sector with floating shards at different heights. */
        void floatingRift(Vec3 c,Vec3 d,double angle,double radius,double band,double height,double u,double fade,int seed){
            double r=Math.max(.25,Math.min(2.8,band*.17));
            Vec3 center=radial(c,d,angle,radius).add(0,height,0),rad=turn(d,angle),tangent=side(rad);
            Vec3 U=tangent.scale(.72).add(0,.69*Math.sin(seed*.8),0).add(rad.scale(.35*Math.cos(seed))).normalize();
            Vec3 V=rad.cross(U).normalize();
            if(V.lengthSqr()<.02)return;
            Vec3 normal=U.cross(V).normalize();
            int N=9;double open=.44+.56*Math.sin(PI*clamp(.12+.82*u));
            for(int j=0;j<N;j++){
                double t=j/(double)N,T=(j+1.)/N;
                double w=r*.64*open*Math.pow(Math.sin(t*PI),.68)*(.7+.5*rnd(seed,j));
                double W=r*.64*open*Math.pow(Math.sin(T*PI),.68)*(.7+.5*rnd(seed,j+1));
                Vec3 A=center.add(U.scale((2*t-1)*r)),B=center.add(U.scale((2*T-1)*r));
                Vec3 L=A.subtract(V.scale(w)),H=A.add(V.scale(w)),L2=B.subtract(V.scale(W)),H2=B.add(V.scale(W));
                Vec3 D=L.add(normal.scale(w*.55)),E=L2.add(normal.scale(W*.55)),F=H2.add(normal.scale(W*.55)),G=H.add(normal.scale(w*.55));
                quad(D,E,F,G,t,0,T,1,15,WHITE,fade*.94*near(D,F,.4));
                quad(L,L2,E,D,t,0,T,1,14,BLUE,fade*.86*near(L,E,.3));
                quad(H,G,F,H2,t,0,T,1,14,VIOLET,fade*.86*near(H,F,.3));
                cosmicCrest(L,L2,.10,BLUE,fade*.95);cosmicCrest(H,H2,.12,VIOLET,fade*.98);
                if(j%4==1)shard(H.add(normal.scale(.5)).add(0,.24,0),V,.17,.65,15,WHITE,fade*.78);
            }
        }
        void fractureField(Vec3 c,Vec3 d,double inner,double outer,double begin,double end,double u,double fade,int style){
            double q=clamp(u),span=end-begin,band=outer-inner;
            int N=Math.max(12,Math.min(42,(int)Math.ceil(span*7)));
            for(int j=0;j<N;j++){
                double t=j/(double)N,T=(j+1.)/N,a=begin+span*t,b=begin+span*T;
                Vec3 A=radial(c,d,a,inner).add(0,.15,0),B=radial(c,d,b,inner).add(0,.15,0),
                    C=radial(c,d,b,outer).add(0,.18,0),D=radial(c,d,a,outer).add(0,.18,0);
                quad(A,B,C,D,t,0,T,1,8,VIOLET,fade*.30*near(A,C,.4));
            }
            int K=Math.max(2,Math.min(10,(int)Math.ceil(span*outer/16.0)));
            for(int j=0;j<K;j++){
                int seed=37*style+17*j;
                double cell=span/K,mid=begin+cell*(j+.5)+cell*.17*(rnd(seed,1)-.5);
                double half=cell*(.34+.09*rnd(seed,2));
                double march=.26+.72*ease(q*(1.5+.5*rnd(seed,3)));
                double r=inner+band*Math.clamp(march-.10+.16*rnd(seed,4),.10,.95);
                double h=Math.min(11,Math.max(1.3,outer*(.16+.15*rnd(seed,5))));
                spaceTear(c,d,mid,half,r,inner,outer,h,q,fade*(.87+.13*rnd(seed,6)),seed);
                if(outer>15&&j%2==0){
                    double r2=inner+band*Math.clamp(march-.28,.12,.72);
                    spaceTear(c,d,mid-cell*.10,half*.62,r2,inner,outer,h*.68,q,fade*.72,seed+115);
                    // Higher, differently oriented openings, limited to the
                    // interior of the sector so escape lanes remain clear.
                    double margin=Math.min(band*.25,3.7),safeR=Math.clamp(inner+band*.57,inner+margin,outer-margin);
                    if(cell*safeR>7.4)floatingRift(c,d,mid,safeR,Math.min(band,cell*safeR*.8),h*(1.05+.45*rnd(seed,12)),q,fade*.88,seed+201);
                }
            }
        }
        /** Tangential semi-transparent gate on the arc; every point is
         * sampled in polar coordinates to avoid crossing the real safe gap. */
        void polarMonolith(Vec3 c,Vec3 d,double angle,double radius,double halfAngle,double lowRadius,double highRadius,double height,double u,double fade,boolean chrono,int style){
            if(!chrono){spaceTear(c,d,angle,halfAngle,radius,lowRadius,highRadius,height,u,fade,style+601);return;}
            if(fade<.025)return;double raised=.24+.76*ease(clamp(u)*3.3),h=height*raised;
            Vec3 A=radial(c,d,angle-halfAngle,Math.max(lowRadius,radius-1.15)).add(0,.16,0);
            Vec3 B=radial(c,d,angle+halfAngle,Math.max(lowRadius,radius-1.15)).add(0,.16,0);
            Vec3 C=radial(c,d,angle+halfAngle*.74,Math.min(highRadius,radius+.9)).add(0,h*.82,0);
            Vec3 D=radial(c,d,angle-halfAngle*.74,Math.min(highRadius,radius+.9)).add(0,h,0);
            Vec3 tip=radial(c,d,angle,Math.min(highRadius,radius+.35)).add(0,h*1.15,0),center=A.lerp(C,.48).add(0,.34,0);
            int mat=chrono?12:14,tint=chrono?GOLD:VIOLET;
            quad(A,B,C,D,0,0,1,1,mat,chrono?GOLD:WHITE,fade*.84*near(A,C,.7));
            face(D,C,tip,mat,tint,fade*.92*near(D,C,.6));
            Vec3 rear=radial(c,d,angle,Math.max(lowRadius,radius-.92)).add(0,h*.63,0);
            face(A,D,rear,12,GOLD,fade*.80*near(A,D,.45));
            face(B,rear,C,13,TEAL,fade*.82*near(B,C,.45));
            face(D,tip,rear,12,GOLD,fade*.87*near(D,tip,.4));
            face(C,rear,tip,13,TEAL,fade*.87*near(C,tip,.4));
            chronoCrest(rear,tip,.15,WHITE,fade*.94);
            face(A,D,center,chrono?13:14,chrono?TEAL:CYAN,fade*.82*near(A,D,.5));
            if(chrono){chronoCrest(A,D,.21,GOLD,fade*.98);chronoCrest(B,C,.21,GOLD,fade*.98);chronoCrest(D,tip,.23,TEAL,fade*.98);chronoCrest(tip,C,.23,TEAL,fade*.98);chronoCrest(center,tip,.16,GOLD,fade*.92);}
            else{cosmicCrest(A,D,.22,CYAN,fade*.98);cosmicCrest(B,C,.22,VIOLET,fade*.98);cosmicCrest(D,tip,.24,WHITE,fade*.98);cosmicCrest(tip,C,.24,WHITE,fade*.98);cosmicCrest(center,tip,.16,VIOLET,fade*.92);}
        }
        void marchLostAges(Vec3 c,Vec3 d,double a,double fade){
            double[] inner={.8,8,16},outer={12,24,34},angles={0,110,-110},width={90,100,100};
            for(int beat=0;beat<3;beat++){
                double start=beat*12,alpha=envelope(a,start,start+7,.65,5);if(alpha<=.01)continue;
                double u=clamp((a-start)/12.),half=Math.toRadians(width[beat]);Vec3 axis=turn(d,Math.toRadians(angles[beat]));
                curvedField(c,axis,inner[beat],outer[beat],-half,half,u,fade*alpha,true,7+beat);
                // Marching human-shaped temporal replicas follow the curved
                // sweep in three distinct positions. No straight line path.
                for(int j=0;j<3;j++){
                    double ang=-half*.70+half*1.4*clamp(u-j*.16);
                    double radius=inner[beat]+(outer[beat]-inner[beat])*.58;
                    Vec3 at=radial(c,axis,ang,radius).add(0,.05,0);
                    double f=fade*alpha*(.96-j*.13)*(1-ease((u-.88)/.12));
                    if(f>.02)echoTitan(at,turn(axis,ang+PI*.5),u,f);
                }
            }
        }
        void shatteredContinuum(Vec3 c,Vec3 d,double a,double fade){
            for(int beat=0;beat<2;beat++){
                double start=beat==0?4:22,alpha=envelope(a,start,start+6,.75,5);if(alpha<=.01)continue;
                double u=clamp((a-start)/11.);
                for(int k=beat;k<8;k+=2){
                    double A=k*PI/4,B=(k+1.)*PI/4;
                    curvedField(c,d,4,25,A,B,u,fade*alpha,true,8+k);
                    for(int j=0;j<2;j++)polarMonolith(c,d,A+(B-A)*(j+.5)/2.,j==0?13.5:21.0,.11,4,25,5.2+1.6*rnd(j,k),u,fade*alpha,true,k*3+j);
                }
                curvedField(c,d,0,4,0,TAU,u,fade*alpha,true,8);
            }
        }
        /** Curved blade volume with tapered inner edge and bright spine.
         * It is clipped to the authoritative wedge, with an engraved wake. */
        void scytheSweep(Vec3 c,Vec3 d,double radius,double start,double end,double u,boolean reverse,double fade){
            int N=42; double swing=clamp(u),lift=.57+1.70*Math.sin(PI*swing);
            for(int j=0;j<N;j++){
                double t=j/(double)N,T=(j+1.)/N,a=start+(end-start)*t,b=start+(end-start)*T;
                double q=Math.sin(PI*t),Q=Math.sin(PI*T);
                Vec3 A=radial(c,d,a,radius*(.78+.20*q)).add(0,.25+lift*q,0),B=radial(c,d,b,radius*(.78+.20*Q)).add(0,.25+lift*Q,0);
                Vec3 D=radial(c,d,a,radius*(.42+.23*q)).add(0,.10+.19*q,0),E=radial(c,d,b,radius*(.42+.23*Q)).add(0,.10+.19*Q,0);
                double streak=Math.pow(Math.max(0,1-Math.abs(t-swing)*1.7),.8);
                double alpha=fade*(.43+.40*streak)*(.30+.70*q);
                quad(D,E,B,A,t,0,T,1,reverse?13:9,reverse?WHITE:GOLD,Math.min(1,alpha*1.30)*near(A,E,.5));
                Vec3 ridgeA=A.lerp(D,.36).add(0,.42+.62*q,0),ridgeB=B.lerp(E,.36).add(0,.42+.62*Q,0);
                quad(A,B,ridgeB,ridgeA,t,0,T,1,12,reverse?TEAL:GOLD,alpha*.94*near(A,ridgeB,.42));
                quad(ridgeA,ridgeB,E,D,t,0,T,1,13,WHITE,alpha*.68*near(ridgeA,E,.42));
                chronoCrest(A,B,.16+.13*q,reverse?TEAL:GOLD,fade*(.78+.22*streak));
                if(j%6==0){Vec3 at=A.add(0,.24+q*.64,0);shard(at,turn(d,a).add(0,.56,0),.17,.61,12,reverse?TEAL:GOLD,fade*.72);}
            }
        }
        /** Fragmented clock faces in real sectors; the safe wedge is never
         * occupied by moving surfaces. Radial tooth and hand planes differ from
         * Chronus' attack-sweep and Chaos' dimensional walls. */
        void clockFracture(Vec3 c,Vec3 d,double radius,double gap,double u,double fade,boolean finalBeat){
            int N=36;double push=ease(u);
            for(int j=0;j<N;j++){
                double a=gap+(TAU-2*gap)*j/N,b=gap+(TAU-2*gap)*(j+1.)/N;
                double inner=radius*(.35+.39*push),outer=radius;
                Vec3 A=radial(c,d,a,inner).add(0,.08,0),B=radial(c,d,b,inner).add(0,.08,0);
                Vec3 C=radial(c,d,b,outer).add(0,.18,0),D=radial(c,d,a,outer).add(0,.18,0);
                Vec3 top=D.add(0,.35+2.6*(1-u)*rnd(j,9),0),T=C.add(0,.35+2.6*(1-u)*rnd(j+1,9),0);
                int tint=finalBeat?HOT:GOLD;
                quad(A,B,C,D,0,0,1,1,12,tint,fade*.30*near(A,C,.24));
                if(j%3!=1){quad(D,C,T,top,0,0,1,1,12,finalBeat?GOLD:TEAL,fade*.74*near(D,C,.42));
                    quad(top,T,T.add(0,.10,0),top.add(0,.10,0),0,0,1,1,0,WHITE,fade*.94*near(top,T,.25));}
                if(j%3==0){Vec3 at=radial(c,d,(a+b)*.5,outer*.90).add(0,.18,0);
                    shard(at,UP.add(turn(d,a).scale(.2)),.31,.95,12,tint,fade*.84);}
            }
        }
        // Visible volume tracks an authoritative sector, and never fills its safe gap.
        void angularWave(Vec3 c,Vec3 d,double inner,double outer,double start,double end,double height,int mat,int tint,double alpha){
            int N=Math.max(12,(int)Math.ceil(54*(end-start)/TAU));
            for(int j=0;j<N;j++){double t=j/(double)N,T=(j+1.)/N,a=start+(end-start)*t,b=start+(end-start)*T;
                Vec3 A=radial(c,d,a,inner),B=radial(c,d,b,inner),C=radial(c,d,b,outer),D=radial(c,d,a,outer);
                double h=height*(.40+.60*rnd(j,8)),H=height*(.40+.60*rnd(j+1,8));
                quad(A,B,C,D,t,0,T,1,mat,tint,alpha*.58*near(A,C,.24));
                quad(D,C,C.add(0,H,0),D.add(0,h,0),t,0,T,1,mat,tint,alpha*.86*near(D,C,.56));
                if(j%4==0)shard(D.add(0,h*.8,0),UP.add(turn(d,a).scale(.33)),.18,.65,mat,WHITE,alpha*.78);
            }
        }
        void indeterminateRift(Vec3 o,Vec3 d,double a,double fade){
            double u=clamp(a/18.),half=Math.toRadians(70);
            if(a>=3){
                curvedField(o,d,.8,32,-half,half,clamp((a-3)/14.),fade,false,0);
                double radius=19+12*ease(u),height=9.5+5.2*Math.sin(PI*u);
                spaceTear(o,d,-half*.44,half*.47,radius,.8,32,height,u,fade,217);
                spaceTear(o,d,half*.38,half*.40,radius-2.2,.8,32,height*.86,u,fade*.94,249);
            }
        }
        void lawDevour(Vec3 q,Vec3 d,double a,int count,double fade){
            Vec3 c=q.add(0,3.7,0),n=side(d);double u=clamp(a/30.);
            sphere(c,.85+.35*Math.sin(PI*u),10,DARK,fade*.91,.08);
            accretionTorus(c,turn(d,age*.035),UP,2.3*(1-.38*u),.40,age*.10,VIOLET,fade*.90);
            // Empty law-eating mouth made of rotating, non-closed dimensional plates.
            for(int j=0;j<7;j++){double ang=j*TAU/7-age*.06,rad=1.7+2.25*(1-u);
                Vec3 P=radial(c,d,ang,rad),Q=radial(c,d,ang+.64,rad),R=radial(c,d,ang+.30,.45).add(0,1.55,0);
                face(P,Q,R,14,WHITE,fade*.94*near(P,Q,.5));crest(P,R,.14,VIOLET,fade*.97);crest(P,Q,.11,CYAN,fade*.87);}
            for(int j=0;j<Math.min(6,count);j++){double a0=j*TAU/Math.max(1,count)+age*.05;Vec3 P=radial(c,d,a0,3.8*(1-u)+.65).add(0,-1.2+2.4*rnd(j,8),0);
                shard(P,c.subtract(P),.25,.78,7,WHITE,fade*.88);ribbon(P,c,.38,TAU,14,BLUE,fade*.85,2);}
            if(a>=18&&a<=29){double t=clamp((a-18)/11.),gap=Math.toRadians(35);curvedField(q,d,3.5,18,gap,TAU-gap,t,fade*.92,false,1);curvedField(q,d,0,3.5,0,TAU,t,fade*.91,false,1);}
        }
        void phantomChaos(Vec3 c,Vec3 d,double alpha){
            Vec3 core=c.add(0,2.45,0),n=side(d),head=c.add(0,4.6,0);
            sphere(core,1.05,14,DARK,alpha*.75,.16);shard(head,UP,.52,1.2,14,VIOLET,alpha*.85);
            for(int sign:new int[]{-1,1}){
                Vec3 root=core.add(n.scale(sign*.55)),elbow=root.add(n.scale(sign*1.8)).add(d.scale(-.3)).add(0,1.1,0),tip=elbow.add(n.scale(sign*2.25)).add(d.scale(-1.6)).add(0,-.65,0);
                face(root,elbow,tip,14,VIOLET,alpha*.75);ribbon(root,tip,.79,PI,15,CYAN,alpha*.78,2);
                shard(elbow,UP,.35,.94,14,VIOLET,alpha*.74);}
        }
        void stateSwap(Vec3 old,Vec3 dest,Vec3 o,Vec3 d,double a,double fade,boolean swapped){
            double switchFade=ease((a-10)/4.0);if(switchFade<.995){phantomChaos(dest,d,fade*.81*(1-switchFade));ribbon(old.add(0,2.45,0),dest.add(0,2.45,0),.46,TAU*2,14,VIOLET,fade*.72*(1-switchFade),2);}
            double t=clamp((a-12)/16.);if(swapped&&a>=12)phantomChaos(old,d,fade*(1-t)*switchFade*.73);
            double seam=envelope(a,12,17,.8,4);if(seam>.01)ribbon(old.add(0,2.45,0),dest.add(0,2.45,0),.83,TAU*3,15,CYAN,fade*.90*seam,3);
            if(a>=18&&a<=27){
                double u=clamp((a-18)/9.),half=PI*.5;
                curvedField(o,d,.8,24,-half,half,u,fade*.99,false,2);
                for(int k=0;k<4;k++){
                    double ang=-half+2*half*(k+.5)/4.;
                    polarMonolith(o,d,ang,19,.13,0,24,5.9,u,fade*.92,false,k+5);
                }
            }
        }
        void dissonantPulse(Vec3 c,Vec3 d,double a,double fade){
            int[] starts={0,17,38};double[] inner={0,7,15},outer={10,19,29};
            for(int beat=0;beat<3;beat++){
                double start=starts[beat],alpha=envelope(a,start,start+7,.75,5);if(alpha<=.01)continue;
                Vec3 axis=turn(d,beat*Math.toRadians(70));double u=clamp((a-start)/12.),gap=Math.toRadians(35);
                double low=beat==0?3.5:inner[beat];
                curvedField(c,axis,low,outer[beat],gap,TAU-gap,u,fade*alpha,false,3+beat);
                if(beat==0)curvedField(c,axis,0,3.5,0,TAU,u,fade*alpha,false,3);
                // A rippling curved stellar shockfront, one moving edge
                // through each annular damage band with open safety wedge.
                for(int j=0;j<7;j++){
                    double ang=gap+(TAU-2*gap)*(j+.5)/7.,r=low+(outer[beat]-low)*ease(u*1.8);
                    Vec3 at=radial(c,axis,ang,r).add(0,2.2+2.8*Math.sin(PI*u),0);
                    spaceTear(c,axis,ang,(TAU-2*gap)/22.,r,low,outer[beat],3.7+beat*2.4,u,fade*alpha*.85,305+beat*19+j);
                }
            }
        }
        void hollowConstellation(Vec3 target,Vec3 d,double a,double fade){
            int[] starts={2,14,26};double[] angles={-120,0,120};
            for(int beat=0;beat<3;beat++){
                double start=starts[beat],alpha=envelope(a,start,start+6,.65,5);
                if(alpha<=.01)continue;
                Vec3 axis=turn(d,Math.toRadians(angles[beat])),c=target.add(axis.scale(8));
                double u=clamp((a-start)/11.),radius=9.5;Vec3 core=c.add(0,3.4+1.4*Math.sin(PI*u),0);
                sphere(core,1.28+.38*Math.sin(PI*u),10,DARK,fade*alpha*.93,.055);
                Vec3 U=turn(axis,age*.025),W=side(U).scale(.64).add(0,.77,0);
                disk(core,U,W,3.9+.75*Math.sin(PI*u),.40,age*.077,4,WHITE,fade*alpha*.80);
                accretionTorus(core,U,W,2.95+.42*Math.sin(PI*u),.48,age*.10,VIOLET,fade*alpha*.96);
                disk(core,turn(U,PI*.72),UP,3.3,.32,-age*.063,5,VIOLET,fade*alpha*.65);
                curvedField(c,axis,0,radius,0,TAU,u,fade*alpha,false,7+beat);
                // Small vertical accretion lances converge from six curved
                // orbital positions in the actual 9.5-block damage well.
                for(int j=0;j<6;j++){
                    double ang=j*TAU/6+u*.88,r=8.4-5.7*ease(u);
                    Vec3 A=radial(c,axis,ang,r).add(0,.18+3.0*u,0),B=core;
                    ribbon(A,B,.64,PI*1.4,14,j%2==0?VIOLET:CYAN,fade*alpha*.90,2);
                    cosmicCrest(A,A.lerp(B,.58),.12,WHITE,fade*alpha*.95);
                    shard(A,UP.add(B.subtract(A).normalize()),.38,.88,11,CYAN,fade*alpha*.87);
                }
            }
        }
        void worldInversion(Vec3 c,Vec3 d,double a,double fade){
            for(int beat=0;beat<2;beat++){
                double start=beat==0?3:22,alpha=envelope(a,start,start+8,.75,5);
                if(alpha<=.01)continue;
                double u=clamp((a-start)/13.),half=PI*.5;Vec3 axis=beat==0?d:d.scale(-1);
                curvedField(c,axis,3,22,-half,half,u,fade*alpha,false,8+beat);
                curvedField(c,axis,0,3,0,TAU,u,fade*alpha,false,8);
                // Huge curved petals fold in a semi-disk. The opaque faces
                // are broken, heavily textured stellar shutters, not flat
                // straight corridors. Their world coordinates remain in the
                // selected semicircle and fold toward its true center.
                for(int j=0;j<5;j++){
                    double ang=-half+(half*2)*(j+.5)/5.;
                    polarMonolith(c,axis,ang,15.5,.19,3,22,7.8+2.2*rnd(j,beat+8),u,fade*alpha,false,j+beat*8);
                    double w=.23;
                    Vec3 A=radial(c,axis,ang-w,21.7).add(0,.16,0),B=radial(c,axis,ang+w,21.7).add(0,.16,0),
                        M=radial(c,axis,ang,5.1+4.4*(1-ease(u))).add(0,3.6+4.7*Math.sin(PI*u),0);
                    face(A,B,M,15,WHITE,fade*alpha*.85*near(A,M,.75));cosmicCrest(A,M,.21,VIOLET,fade*alpha*.97);cosmicCrest(M,B,.21,CYAN,fade*alpha*.97);
                }
            }
        }
        void acausalFissure(Vec3 c,Vec3 d,double a,double fade){
            double contact=envelope(a,0,2,.45,4),burst=envelope(a,20,29,.9,5);
            if(contact>.01){
                double u=clamp(a/6.);
                curvedField(c,d,0,3.2,0,TAU,u,fade*contact,false,4);
            }
            if(burst>.01){
                double u=clamp((a-20)/14.);
                double gap=Math.toRadians(40);
                curvedField(c,d,3.2,10,gap,TAU-gap,u,fade*burst,false,4);
                curvedField(c,d,0,3.2,0,TAU,u,fade*burst,false,4);
                for(int k=0;k<8;k++){
                    double ang=gap+(TAU-2*gap)*(k+.5)/8.;
                    polarMonolith(c,d,ang,7.8,.13,3.2,10,4.4,u,fade*burst,false,k+17);
                }
            }
        }
        void limitCorrosion(Vec3 o,Vec3 d,double a,double fade){
            double u=clamp(a/38.),half=Math.toRadians(95);
            curvedField(o,d,.8,30,-half,half,u,fade,false,5);
            // Corrosion peels a ragged lattice of overlapping depth windows.
            for(int j=0;j<6;j++){
                double ang=-half+2*half*(j+.5)/6.;
                double rad=10+15*rnd(509,j),h=4.5+7.5*rnd(501,j);
                spaceTear(o,d,ang,half*.13,rad,.8,30,h,u,fade*.92,515+j);
            }
        }
        void sectorCollapse(Vec3 c,Vec3 d,double a,double fade){
            double u=clamp(a/48.),gap=Math.toRadians(48);
            // Actual authored stellar-accretion texture on multiple warped
            // inclined planes, plus physically distinct nested luminous lips.
            Vec3 core=c.add(0,8.2,0);double contraction=1-.23*ease(u);
            sphere(core,4.25*contraction,10,DARK,fade*.94,.045);
            Vec3 axis=turn(d,.46+age*.011),w=side(axis).scale(.76).add(0,.65,0);
            disk(core,axis,w,9.1*contraction,.92,age*.071,4,WHITE,fade*.82);
            accretionTorus(core,axis,w,6.25*contraction,1.16*contraction,age*.092,VIOLET,fade*.97);
            accretionTorus(core,axis,side(axis),8.05*contraction,.56*contraction,-age*.07,CYAN,fade*.81);
            disk(core,axis,side(axis),7.9*contraction,.66,-age*.044,4,CYAN,fade*.83);
            disk(core.add(0,1.2,0),turn(axis,1.38),UP,7.2*contraction,.85,-age*.056,5,WHITE,fade*.79);
            for(int sign:new int[]{-1,1})for(int j=0;j<32;j++){
                double t=j/32.,T=(j+1.)/32.,theta=(.10+1.05*t)*PI,Theta=(.10+1.05*T)*PI;
                double r=(4.35+5.1*Math.sin(theta))*contraction,r2=(4.35+5.1*Math.sin(Theta))*contraction;
                Vec3 A=core.add(axis.scale(Math.cos(theta)*r)).add(w.scale(sign*Math.sin(theta)*r*.83));
                Vec3 B=core.add(axis.scale(Math.cos(Theta)*r2)).add(w.scale(sign*Math.sin(Theta)*r2*.83));
                Vec3 C=core.lerp(B,.60).add(0,sign*.32*Math.sin(Theta),0),D=core.lerp(A,.60).add(0,sign*.32*Math.sin(theta),0);
                quad(A,B,C,D,t,0,T,1,4,WHITE,fade*.89*near(A,C,.75));
                cosmicCrest(A,B,.25,sign>0?VIOLET:CYAN,fade*.99);
            }
            // Curved gravitational streams originate in the real r30 danger
            // area and do not enter the fixed 96-degree escape wedge at floor level.
            if(a<32){
                double vol=1-ease((a-27)/5.);
                for(int j=0;j<13;j++){
                    double angle=gap+(TAU-gap*2)*(j+.5)/13.,N=22;
                    for(int k=0;k<N;k++){
                        double t=k/N,T=(k+1.)/N,
                            aa=Math.clamp(angle+.31*t*t,gap+.02,TAU-gap-.02),
                            bb=Math.clamp(angle+.31*T*T,gap+.02,TAU-gap-.02);
                        Vec3 A=radial(c,d,aa,30-26.8*t).add(0,.35+7.2*t*t,0),
                            B=radial(c,d,bb,30-26.8*T).add(0,.35+7.2*T*T,0);
                        Vec3 off=UP.scale(.24+.72*Math.sin(PI*t));
                        quad(A.subtract(off),B.subtract(off),B.add(off),A.add(off),t,0,T,1,14,j%2==0?VIOLET:CYAN,fade*vol*.93*near(A,B,.75));
                        if(k%3==0)cosmicCrest(A,B,.17,j%2==0?VIOLET:CYAN,fade*vol*.94);
                    }
                    Vec3 at=radial(c,d,angle,3.2).add(0,7.55,0);
                    ribbon(at,core,.72,PI,15,CYAN,fade*vol*.89,2);cosmicCrest(at,core,.16,VIOLET,fade*vol*.93);
                }
            }
            double collapse=envelope(a,32,43,.8,7.0);
            if(collapse>.01){
                double q=clamp((a-32)/15.),alpha=fade*collapse;
                // Ultimate 76-block diameter, one fixed clear forward wedge.
                // Actual locked center remains dangerous regardless of wedge.
                curvedField(c,d,3.5,38,gap,TAU-gap,q,alpha,false,6);
                curvedField(c,d,0,3.5,0,TAU,q,alpha,false,6);
                for(int j=0;j<12;j++){
                    double ang=gap+(TAU-2*gap)*(j+.5)/12.,r=20.8+10*(j%2);
                    polarMonolith(c,d,ang,r,.11,3.5,38,9.0+2.2*rnd(j,6),q,alpha,false,j+76);
                }
            }
        }
        void voidMonolith(Vec3 c,Vec3 d,java.util.List<P2> tile,double u,double fade,int seed){
            if(tile.size()<3||fade<.025)return;
            double x=0,z=0;for(P2 p:tile){x+=p.x;z+=p.z;}x/=tile.size();z/=tile.size();
            P2 mid=new P2(x,z),a=tile.get(0).lerp(mid,.18),b=tile.get(tile.size()/2).lerp(mid,.18);
            Vec3 A=basis(c,d,a.x,a.z,.12),B=basis(c,d,b.x,b.z,.12);
            double h=2.1+7.9*Math.sin(PI*clamp(u+.11));
            Vec3 D=basis(c,d,a.lerp(mid,.22).x,a.lerp(mid,.22).z,h),
                C=basis(c,d,b.lerp(mid,.26).x,b.lerp(mid,.26).z,h*.74);
            Vec3 tip=basis(c,d,x,z,h*1.16);
            quad(A,B,C,D,0,0,1,1,14,WHITE,fade*.88*near(A,C,.8));
            face(D,C,tip,14,VIOLET,fade*.92*near(D,C,.6));
            cosmicCrest(A,D,.22,CYAN,fade*.99);cosmicCrest(B,C,.22,VIOLET,fade*.99);
            cosmicCrest(D,tip,.20,WHITE,fade*.98);cosmicCrest(tip,C,.20,WHITE,fade*.98);
        }
        void charge(OlympusBossRenderer.Frame f,Vec3 d){
            double q=ease(f.warm()),vis=.32+.65*q;
            if(f.chaos()){
                Vec3 c=p(0,2.65+.12*Math.sin(age*.16),0);double r=.48+.62*q;
                sphere(c,r,7,WHITE,.88*q,.08);disk(c,d,UP,r*1.55,.18,age*.13,4,CYAN,.72*q);
                for(int j=0;j<3;j++){Vec3 a=c.add(Math.cos(age*.06+j*TAU/3)*(1.25+.3*q),.76*Math.sin(age*.08+j),Math.sin(age*.06+j*TAU/3)*(1.25+.3*q));ribbon(a,c,.27+.18*q,TAU,6,CYAN,q*.88,1);crest(a,c,.10,VIOLET,q*.95);}
            }else{
                Vec3 n=side(d),grip=p(0,3.7,0).add(n.scale(-1.08)).add(d.scale(.38));
                sphere(grip,.18+.35*q,0,WHITE,vis*.82,.10);Vec3 tip=grip.add(0,2.3+.22*q,0);ribbon(grip,tip,.22+.13*q,TAU*1.3,9,HOT,q*.84,2);crest(grip,tip,.10,GOLD,q*.92);
            }
        }
        void harvest(Vec3 o,Vec3 d,double R,double angle,double s,double fade,boolean spectral){
            // Complete dangerous sector is visible on release as a hot curved slice,
            // leaving the actual open rear wedge entirely empty.
            double half=Math.toRadians(angle),pulse=.76+.24*Math.sin(s*PI);
            int N=44;
            for(int j=0;j<N;j++){double t=j/(double)N,T=(j+1.)/N,a=-half+2*half*t,b=-half+2*half*T;
                Vec3 A=radial(o,d,a,R).add(0,.48+1.9*Math.sin(t*PI),0),B=radial(o,d,b,R).add(0,.48+1.9*Math.sin(T*PI),0),
                    C=radial(o,d,b,R*(.46+.14*Math.sin(T*PI))).add(0,.20+.51*Math.sin(T*PI),0),
                    D=radial(o,d,a,R*(.46+.14*Math.sin(t*PI))).add(0,.20+.51*Math.sin(t*PI),0);
                quad(A,B,C,D,t,0,T,1,spectral?3:0,spectral?TEAL:GOLD,pulse*.83*fade);
                quad(A,B,B.add(0,.43*Math.sin(T*PI)+.12,0),A.add(0,.43*Math.sin(t*PI)+.12,0),t,.18,T,.72,0,WHITE,.93*fade);
                // Secondary low molten wake gives full-volume release, not 2-D sword projectile.
                Vec3 x=radial(o,d,a,R*.92),y=radial(o,d,b,R*.92);
                quad(x,y,radial(o,d,b,1.35),radial(o,d,a,1.35),t,.1,T,.9,9,HOT,.38*fade);
                if(j%7==0)shard(A.add(0,.23,0),UP.add(turn(d,a).scale(.3)),.14,.57,0,GOLD,.8*fade);
            }
        }
        void worldcleave(Vec3 o,Vec3 d,double len,double width,double s,double fade,int tint){
            Vec3 n=side(d);int N=28;double rise=.58+.42*Math.sin(s*PI);
            for(int j=0;j<N;j++){
                double t=j/(double)N,T=(j+1.)/N,offset=(rnd(j,8)-.5)*width*.65,offset2=(rnd(j+1,8)-.5)*width*.65;
                Vec3 A=o.add(d.scale(len*t)).add(n.scale(offset)),B=o.add(d.scale(len*T)).add(n.scale(offset2));
                double w=width*(.65+.34*rnd(j,2)),W=width*(.65+.34*rnd(j+1,2));
                quad(A.add(n.scale(width)),B.add(n.scale(width)),B.subtract(n.scale(width)),A.subtract(n.scale(width)),t,0,T,1,1,HOT,.87*fade);
                for(int k:new int[]{-1,1}){
                    double h=(.4+1.75*rnd(j,k))*rise;Vec3 edge=A.add(n.scale(k*w)),next=B.add(n.scale(k*W)),top=edge.add(n.scale(k*.44)).add(0,h,0),tt=next.add(n.scale(k*.26)).add(0,h*.55,0);
                    quad(edge,next,tt,top,0,.1,1,.9,1,tint,.84*fade);
                    quad(A,B,tt,top,0,.1,1,.9,9,GOLD,.34*fade);
                    if(j%5==k+1)shard(top.add(0,.45*Math.sin(s*PI),0),UP.add(n.scale(k*.43)),.26,.58*rise,1,tint,fade*.82);
                }
            }
        }
        void epochPursuit(Vec3 o,Vec3 d,double len,double w,double fade,double s){
            Vec3 n=side(d),front=o.add(d.scale(len));
            ribbon(o.add(0,.45,0),front.add(0,1.5,0),w*.8,TAU*1.15,0,GOLD,fade*.85,3);
            for(int k:new int[]{-1,1}){Vec3 a=o.add(n.scale(k*w*.75)),b=front.add(n.scale(k*w*.75));ribbon(a.add(0,.25,0),b.add(0,.60,0),.58,TAU,9,HOT,fade*.69,2);}
            // Dense curved rushing-shoulder wave rides the actual boss's traveled distance.
            harvest(front,d,w*1.25,75,s,fade*.8,false);
        }
        void guillotineLane(Vec3 o,Vec3 d,double len,int sideSign,double gap,double edge,double s,double fade){
            Vec3 n=side(d);double center=(gap+edge)*.5*sideSign,half=(edge-gap)*.5;
            // Tall serrated temporal blades crash down through one lane, not both.
            laneSurface(o,d,len,sideSign,gap,edge,1,HOT,fade*.54);
            for(int j=0;j<5;j++){
                Vec3 c=o.add(d.scale(2.0+j*3.7)).add(n.scale(center));double h=1.0+5.6*(1-ease(s));
                Vec3 A=c.add(n.scale(-half)).add(0,h*.50,0),B=c.add(n.scale(half)).add(0,h*.50,0),
                    C=c.add(d.scale(.75)).add(n.scale(half*.66)).add(0,h+2.9,0),D=c.add(d.scale(-.65)).add(n.scale(-half*.66)).add(0,h+2.9,0);
                quad(A,B,C,D,0,0,1,1,0,sideSign<0?TEAL:GOLD,fade*.84);
                quad(A,B,B.add(d.scale(.24)),A.add(d.scale(.24)),0,.2,1,.8,9,WHITE,fade*.95);
                if(s>.45)worldcleave(o.add(d.scale(j*4)).add(n.scale(center)),d,3.6,half,clamp((s-.45)/.55),fade*.72,GOLD);
            }
        }
        void laneSurface(Vec3 o,Vec3 d,double len,int sign,double gap,double edge,int mat,int tint,double alpha){
            Vec3 n=side(d);int N=24;
            for(int j=0;j<N;j++){double t=j/(double)N,T=(j+1.)/N;
                Vec3 a=o.add(d.scale(len*t)).add(n.scale(sign*gap)),b=o.add(d.scale(len*T)).add(n.scale(sign*gap)),
                    c=o.add(d.scale(len*T)).add(n.scale(sign*edge)),f=o.add(d.scale(len*t)).add(n.scale(sign*edge));
                quad(a,b,c,f,t,0,T,1,mat,tint,alpha);
            }
        }
        void frozenCentury(Vec3 q,Vec3 d,double inner,double outer,double s,double fade){
            int N=48;
            for(int j=0;j<N;j++){double a=j*TAU/N,b=(j+1.)*TAU/N;
                Vec3 A=radial(q,d,a,inner),B=radial(q,d,b,inner),C=radial(q,d,b,outer),D=radial(q,d,a,outer);
                quad(A,B,C,D,j/(double)N,0,(j+1.)/N,1,3,TEAL,fade*.76);
                double h=.75+2.7*rnd(j,2);Vec3 P=D.add(0,h,0),Q=C.add(0,h*.65,0);
                quad(D,C,Q,P,0,0,1,1,11,CYAN,fade*.57);
                if(j%3==0)shard(P,UP.add(turn(d,a).scale(.3)),.29,.83,11,WHITE,fade*.82);
            }
        }
        void echoTitan(Vec3 o,Vec3 d,double s,double fade){
            Vec3 n=side(d);double height=1.24;
            Vec3 head=o.add(0,5.6*height,0),chest=o.add(0,4.2*height,0),hip=o.add(0,2.2*height,0);
            shard(head,UP,.69,.88,11,WHITE,fade*.91);
            tube(hip,chest,.93,12,GOLD,fade*.76,4,PI);
            Vec3 L=chest.add(n.scale(-1.30)),R=chest.add(n.scale(1.30)),
                HL=hip.add(n.scale(-.65)),HR=hip.add(n.scale(.65));
            quad(HL,HR,R,L,0,0,1,1,13,WHITE,fade*.92*near(HL,R,.55));
            chronoCrest(L,R,.16,GOLD,fade*.96);chronoCrest(L,HL,.12,TEAL,fade*.96);chronoCrest(R,HR,.12,TEAL,fade*.96);
            for(int k:new int[]{-1,1}){
                Vec3 shoulder=chest.add(n.scale(k*1.30)),hand=shoulder.add(d.scale(1.25*s+.28)).add(0,-1.2,0);
                shard(shoulder,UP,.56,.65,12,GOLD,fade*.94);
                tube(shoulder,hand,.31,13,WHITE,fade*.80,4,PI);chronoCrest(shoulder,hand,.14,TEAL,fade*.96);
                Vec3 leg=hip.add(n.scale(k*.46)),foot=o.add(n.scale(k*.78)).add(d.scale(k*.48*Math.sin(s*TAU))).add(0,.25,0);
                // correct world-space forward vector for alternating stride
                tube(leg,foot,.35,13,WHITE,fade*.85,5,.2);chronoCrest(leg,foot,.12,GOLD,fade*.96);
                if(k==1){
                    Vec3 tip=hand.add(0,2.35,0);
                    tube(hand.add(0,-1.6,0),tip,.11,12,GOLD,fade*.83,5,.2);chronoCrest(hand,tip,.095,TEAL,fade*.96);
                    Vec3 end=tip.add(d.scale(2.3)).add(0,-.55,0),mid=tip.lerp(end,.46).add(0,.7,0);
                    face(tip,mid,end,12,GOLD,fade*.90*near(tip,end,.22));
                    chronoCrest(tip,mid,.12,GOLD,fade*.96);chronoCrest(mid,end,.13,TEAL,fade*.98);
                }
            }
        }
        void rewind(Vec3 q,Vec3 o,Vec3 d,double s,double fade){
            Vec3 c=q.add(0,.8,0),n=side(d);
            shard(c.add(0,.78,0),UP,.23,.33,3,TEAL,fade*.79);
            tube(c.subtract(p(0,.05,0)),c.add(0,.52,0),.27,3,TEAL,fade*.54,3,PI);
            for(int k:new int[]{-1,1}){tube(c.add(n.scale(k*.13)),q.add(n.scale(k*.22)).add(0,.08,0),.11,3,TEAL,fade*.79,3,.4);tube(c.add(n.scale(k*.15)).add(0,.40,0),c.add(n.scale(k*.46)),.10,3,TEAL,fade*.75,3,.4);}
            ribbon(o.add(0,3.5,0),c.add(0,.43,0),.68,TAU*2,3,TEAL,fade*.83,3);
        }
        // A ring with a real missing corridor along direction d. Draw only
        // angular slices whose lateral world coordinate lies outside the gap.
        void soulTribunal(Vec3 o,Vec3 d,double r,double gap,double s,double fade,double pulse){
            Vec3 n=side(d);for(int sideSign:new int[]{-1,1}){
                for(int j=0;j<22;j++){double a=-PI/2+j*PI/22,b=-PI/2+(j+1.)*PI/22;double sideA=Math.max(gap+.2,Math.cos(a)*r),sideB=Math.max(gap+.2,Math.cos(b)*r);
                    Vec3 A=o.add(d.scale(Math.sin(a)*r)).add(n.scale(sideSign*sideA)),B=o.add(d.scale(Math.sin(b)*r)).add(n.scale(sideSign*sideB));
                    Vec3 C=B.add(0,3.5+1.15*Math.sin(s*TAU+b),0),D=A.add(0,3.5+1.15*Math.sin(s*TAU+a),0);
                    quad(A,B,C,D,j/22.,0,(j+1.)/22.,1,3,sideSign<0?TEAL:GOLD,fade*(.38+.38*pulse));
                    if(pulse>.01){Vec3 X=o.add(d.scale(Math.sin(a)*r)).add(n.scale(sideSign*(gap+.04))),Y=o.add(d.scale(Math.sin(b)*r)).add(n.scale(sideSign*(gap+.04)));quad(A,B,Y,X,j/22.,0,(j+1.)/22.,1,3,sideSign<0?TEAL:GOLD,fade*.68*pulse);}
                    if(j%5==0){Vec3 point=A.add(0,2.4,0),target=o.add(n.scale(sideSign*(gap+.7))).add(d.scale(Math.sin(a)*r*.5)).add(0,2.5,0);ribbon(point,target,.75,TAU*1.5,3,TEAL,fade*(.35+.45*pulse),2);}
                }
            }
        }
        void titanfall(Vec3 o,Vec3 d,double r,double angle,double s,double fade,boolean second){
            harvest(o,d,r,angle,s,fade,second);double half=Math.toRadians(angle);int N=34;
            for(int j=0;j<N;j++){double a=-half+2*half*j/N,b=-half+2*half*(j+1.)/N;Vec3 A=radial(o,d,a,r),B=radial(o,d,b,r);
                Vec3 C=B.add(0,(1.7+2*Math.sin(s*PI))*(.52+.48*Math.sin(j*PI/N)),0),D=A.add(0,(1.7+2*Math.sin(s*PI))*(.52+.48*Math.sin((j+1.)*PI/N)),0);
                quad(A,B,C,D,j/(double)N,0,(j+1.)/N,1,9,second?RED:GOLD,fade*.78);
                if(j%5==0)shard(C.add(0,.38,0),UP.add(d.scale(.26)),.26,.85,1,HOT,fade*.81);}
        }
        void nullMeridian(Vec3 o,Vec3 d,double length,double radius,double s,double fade){
            Vec3 end=o.add(d.scale(length));
            double swell=.92+.08*Math.sin(s*PI);tube(o,end,radius*.72*swell,6,BLUE,.82*fade,34,TAU*2);
            tube(o,end,radius*.24,6,WHITE,.96*fade,34,TAU);
            ribbon(o,end,radius*1.15,TAU*2.8,6,CYAN,.94*fade,3);
            // A solid-looking luminous beam cross section, not a plain single line.
            for(int j=1;j<=6;j++){Vec3 c=o.add(d.scale(length*j/7.));shard(c,d,radius*.30,.65,7,CYAN,.88*fade);}
        }
        void eventHorizon(Vec3 c,Vec3 d,double r,double influence,double s,double fade,double pulse,int tint){
            double size=r*(.93+.07*Math.sin(s*TAU));
            Vec3 axis=turn(d,age*.012+.43),w=side(axis).scale(.65).add(0,.76,0);
            sphere(c,Math.min(3.2,size*.61),10,DARK,.94*fade,.04);
            disk(c,axis,w,size,.48*size,age*.075,4,tint,.91*fade);
            disk(c,turn(d,-age*.017-.53),UP,size*.78,.31*size,-age*.09,4,BLUE,.71*fade);
            disk(c,axis,side(axis),size*1.1,.5,age*.036,4,CYAN,.68*fade);
            if(timeIndex<0){
                double inner=Math.min(3.2,size*.61);
                accretionTorus(c,axis,w,inner*1.11,Math.max(.045,size*.032),age*.055,mixColor(tint,WHITE,.48),fade*.95);
                Vec3 tilted=turn(axis,.65),upper=side(tilted).scale(.42).add(0,.88,0);
                accretionTorus(c,tilted,upper,inner*1.39,Math.max(.03,size*.018),-age*.045,VIOLET,fade*.47);
            }
            // Winding matter streams converge from the true outer gravitational field.
            int N=31;
            for(int k=0;k<4;k++)for(int j=0;j<N;j++){
                double t=j/(double)N,T=(j+1.)/N,a=k*TAU/4+age*.054+t*3.8,b=k*TAU/4+age*.054+T*3.8;
                double radius=size*.55+(influence*.80-size*.55)*(1-t),R=size*.55+(influence*.80-size*.55)*(1-T);
                Vec3 A=c.add(Math.cos(a)*radius,.38+1.25*Math.sin(t*PI),Math.sin(a)*radius),B=c.add(Math.cos(b)*R,.38+1.25*Math.sin(T*PI),Math.sin(b)*R);
                double width=.14+.58*t;Vec3 up=p(0,width,0);quad(A.subtract(up),B.subtract(up),B.add(up),A.add(up),t,0,T,1,8,k%2==0?BLUE:tint,fade*.73*near(A,B,width));
                if(j%9==0)shard(A,B.subtract(A),.18+.21*t,.42,7,WHITE,fade*.75);
            }
            Vec3 jet=axis.cross(w).normalize();
            for(int k:new int[]{-1,1}){Vec3 a=c.add(jet.scale(k*size*.25)),b=c.add(jet.scale(k*size*(2.45+.50*pulse)));ribbon(a,b,.68,TAU*2,6,CYAN,fade*.96,3);}
            if(pulse>0)annulus(c.add(0,-1.1,0),d,3,7,2.8*pulse+1,8,tint,fade*.63*pulse);
        }
        void binaryMatter(Vec3 c,Vec3 d,double off,double fade,double s){
            Vec3 n=side(d);
            // Bright counter-rotating fields remain on either side. The center
            // safety lane is never covered by an artificial target highlight.
            for(int k:new int[]{-1,1})for(int j=0;j<3;j++){Vec3 a=c.add(n.scale(k*(off+1.7))).add(d.scale(-9+j*9)).add(0,2,0),b=c.add(n.scale(k*off)).add(0,1.2,0);
                ribbon(a,b,.66,TAU*2,8,k<0?CYAN:VIOLET,fade*.70,2);}
        }
        void astralLance(Vec3 c,Vec3 d,double r,double fade,double s,int k){
            shard(c,d,r*.54,r*1.98,7,WHITE,fade*.95);
            sphere(c,r*.56,7,k%2==0?CYAN:VIOLET,fade*.83,.12);
            Vec3 tail=c.subtract(d.scale(6.2));ribbon(tail,c,r*.94,TAU*1.7,6,k%2==0?CYAN:VIOLET,fade*.90,3);
        }
        void constellation(Vec3 c,Vec3 d,double local,double radius,double fade,int k){
            if(local<2){double progress=clamp((local+8)/10);Vec3 meteor=c.add(d.scale(-.8*(1-progress))).add(0,12.5*(1-progress)+1.5,0);
                sphere(meteor,radius*.39,7,WHITE,fade*.98,.14);
                shard(meteor,UP.scale(-1),radius*.25,radius*.58,7,GOLD,fade*.90);
                ribbon(meteor.add(0,7.5,0),meteor,1.35,TAU*2,6,k==1?CYAN:VIOLET,fade*.94,3);
            }
            if(local>=0){double f=clamp(local/11),open=.18+.82*ease(f+.2);annulus(c,d,radius*.20*open,radius*open,.6+2.5*Math.sin(f*PI),8,k==1?CYAN:VIOLET,fade*(1-f*.80));
                for(int j=0;j<9;j++){double a=j*TAU/9;Vec3 q=radial(c,d,a,radius*open*.75).add(0,.3+3.2*Math.sin(f*PI)*rnd(j,4),0);shard(q,turn(d,a).add(0,.65,0),.22,.65,7,WHITE,fade*(1-f));}}
        }
        void brokenOrbit(Vec3 o,Vec3 d,double len,int sign,double gap,double edge,double s,double fade){
            Vec3 n=side(d);double center=(edge+gap)*.5*sign,half=(edge-gap)*.5;int N=26;
            // One coherent lateral surge folds space through the actual active lane.
            laneSurface(o,d,len,sign,gap,edge,8,BLUE,fade*.60);
            for(int sheet=0;sheet<3;sheet++)for(int j=0;j<N;j++){
                double t=j/(double)N,T=(j+1.)/N;double wave=Math.sin(t*PI*3+age*.09+sheet*.63),W=Math.sin(T*PI*3+age*.09+sheet*.63);
                Vec3 A=o.add(d.scale(len*t)).add(n.scale(center+half*wave*.65)).add(0,.15+sheet*.75,0),
                    B=o.add(d.scale(len*T)).add(n.scale(center+half*W*.65)).add(0,.15+sheet*.75,0);
                Vec3 C=B.add(n.scale(sign*half*.66)).add(0,.9+Math.abs(W)*1.25,0),D=A.add(n.scale(sign*half*.66)).add(0,.9+Math.abs(wave)*1.25,0);
                quad(A,B,C,D,t,0,T,1,8,sheet==1?CYAN:VIOLET,fade*(.77-sheet*.14)*near(A,C,.6));
            }
        }
        void riftGuillotine(Vec3 c,Vec3 d,double len,double width,double s,double fade){
            Vec3 o=c.subtract(d.scale(len*.5)),n=side(d);int N=48;
            for(int j=0;j<N;j++){double t=j/(double)N,T=(j+1.)/N;
                Vec3 A=o.add(d.scale(len*t)),B=o.add(d.scale(len*T));double h=2.5+2.4*Math.sin(t*PI)+.7*rnd(j,3),H=2.5+2.4*Math.sin(T*PI)+.7*rnd(j+1,3);
                Vec3 P=A.add(n.scale((rnd(j,7)-.5)*width)).add(0,h*(.75+.25*Math.sin(s*PI)),0),Q=B.add(n.scale((rnd(j+1,7)-.5)*width)).add(0,H*(.75+.25*Math.sin(s*PI)),0);
                double vis=near(A.lerp(P,.5),B.lerp(Q,.5),width*.7);
                quad(A,B,Q,P,t,0,T,1,5,VIOLET,fade*.85*vis);
                quad(P,Q,Q.add(n.scale(.23)).add(0,.13,0),P.add(n.scale(.23)).add(0,.13,0),t,.15,T,.85,6,CYAN,fade*.98*vis);
                quad(A.add(n.scale(width)),B.add(n.scale(width)),B.subtract(n.scale(width)),A.subtract(n.scale(width)),t,0,T,1,6,BLUE,fade*.58);
                if(j%7==0)shard(P,UP.add(n.scale(.45)),.23,.62,11,WHITE,fade*.82);
            }
        }
        void paradoxBloom(Vec3 c,Vec3 d,double r,double s,double fade,int k){
            double open=.28+.72*ease(s*2),close=1-ease((s-.62)/.38);int N=12;
            for(int j=0;j<N;j++){
                double a=j*TAU/N,b=(j+1.)*TAU/N;Vec3 A=radial(c,d,a,r*open*.17).add(0,.3,0),B=radial(c,d,b,r*open*.17).add(0,.3,0),
                    C=radial(c,d,b,r*open).add(0,1.25+2.7*open*(.56+.44*rnd(j,2)),0),
                    D=radial(c,d,a,r*open).add(0,1.25+2.7*open*(.56+.44*rnd(j+1,2)),0);
                quad(A,B,C,D,0,0,1,1,5,k==0?VIOLET:CYAN,fade*close*.84*near(A,C,1));
                shard(D,UP.add(turn(d,a).scale(.6)),.22,.61,11,WHITE,fade*close*.85);
            }
            disk(c.add(0,.2,0),d,side(d),r*open,.22,age*.08,4,VIOLET,fade*close*.74);
        }
        void annulus(Vec3 c,Vec3 d,double inner,double outer,double height,int mat,int tint,double alpha){
            int N=64;for(int j=0;j<N;j++){double t=j/(double)N,T=(j+1.)/N,a=t*TAU,b=T*TAU;
                Vec3 A=radial(c,d,a,inner),B=radial(c,d,b,inner),C=radial(c,d,b,outer),D=radial(c,d,a,outer);
                quad(A,B,C,D,t,0,T,1,mat,tint,alpha*.72);
                double h=height*(.64+.36*Math.sin(a*5+age*.09)),H=height*(.64+.36*Math.sin(b*5+age*.09));
                quad(D,C,C.add(0,H,0),D.add(0,h,0),t,0,T,1,mat,tint,alpha*.84*near(D,C,.4));
                quad(D.add(0,h,0),C.add(0,H,0),C.add(0,H+.22,0),D.add(0,h+.22,0),t,.15,T,.85,6,WHITE,alpha*.81);
            }
        }
        void voidCollapse(Vec3 c,Vec3 d,double inner,double outer,double s,double fade){
            annulus(c,d,inner,outer,1.6+2.3*Math.sin(s*PI),8,VIOLET,fade*.93);
            for(int j=0;j<16;j++){double a=j*TAU/16+age*.02;Vec3 P=radial(c,d,a,outer-.2).add(0,.7,0),Q=radial(c,d,a,inner+.2).add(0,1.6+Math.sin(s*PI)*1.25,0);
                ribbon(P,Q,.45,TAU,6,CYAN,fade*.86,2);}
        }
        void cosmogenesis(Vec3 c,Vec3 d,double r1,double r2,double gap,double t,double fade){
            Vec3 n=side(d);
            // Volumetric interlocked galaxies in distinct tilted planes. Keep
            // the central playable corridor clear at ground level, not outlined.
            for(int k=0;k<3;k++){Vec3 axis=turn(d,k*1.82+age*.016),w=side(axis).scale(Math.cos(.58+.24*k)).add(0,Math.sin(.58+.24*k),0);
                Vec3 at=c.add(n.scale((k-1)*7.2)).add(0,8.5+k*4.0,0);
                disk(at,axis,w,7.1+k*.9,1.2+k*.31,age*(k%2==0?.027:-.035),k==1?5:4,k==1?CYAN:VIOLET,fade*.76);}
            double radius=t<15?r1:r2;double inner=t<15?0:5;
            if(t>=15&&t<34)return;
            if(t>=49)return;
            int N=60;
            for(int sign:new int[]{-1,1})for(int j=0;j<N;j++){
                double t0=j/(double)N,t1=(j+1.)/N,a=-PI/2+t0*PI,b=-PI/2+t1*PI;
                double x=Math.sin(a)*radius,y=Math.sin(b)*radius,lat=Math.max(gap+.08,Math.cos(a)*radius),lat2=Math.max(gap+.08,Math.cos(b)*radius);
                Vec3 A=c.add(d.scale(x)).add(n.scale(sign*lat)),B=c.add(d.scale(y)).add(n.scale(sign*lat2)),
                    D=c.add(d.scale(Math.sin(a)*inner)).add(n.scale(sign*Math.max(gap+.08,Math.cos(a)*inner))),
                    C=c.add(d.scale(Math.sin(b)*inner)).add(n.scale(sign*Math.max(gap+.08,Math.cos(b)*inner)));
                quad(A,B,C,D,t0,0,t1,1,8,sign<0?BLUE:VIOLET,fade*.62);
                Vec3 P=A.add(0,3.7+2.2*Math.sin(t0*PI),0),Q=B.add(0,3.7+2.2*Math.sin(t1*PI),0);
                quad(A,B,Q,P,t0,0,t1,1,5,sign<0?CYAN:VIOLET,fade*.71*near(A,Q,.6));
                if(j%9==0)shard(P,UP.add(n.scale(sign*.36)),.27,.94,11,WHITE,fade*.82);
            }
        }
    }
}

