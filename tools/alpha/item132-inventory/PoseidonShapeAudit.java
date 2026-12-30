package com.everterra.next.boss;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Assert actual client profile points lie inside authoritative AABB contact;
 * verify moving leading/rear edges, elevation, exact safe lanes and both scales. */
public final class PoseidonShapeAudit {
    static int checks;
    static void ck(boolean q,String m){checks++;if(!q)throw new AssertionError(m);}
    static AABB tiny(Vec3 p){return new AABB(p.x-.025,p.y-.025,p.z-.025,p.x+.025,p.y+.025,p.z+.025);}
    static Vec3 at(Vec3 o,Vec3 d,double x,double lane,double y){return o.add(d.scale(x)).add(BossGeometry.perp(d).scale(lane)).add(0,y,0);}
    static Vec3 radial(Vec3 o,Vec3 d,double r,double angle,double y){return o.add(BossGeometry.rotate(d,angle).scale(r)).add(0,y,0);}
    public static void main(String[] args){
        Vec3 o=Vec3.ZERO;for(double factor:new double[]{.65,1})for(int tick=0;tick<=240;tick+=17)for(double rot:new double[]{0,37,134,271}){
            Vec3 d=BossGeometry.rotate(new Vec3(0,0,1),rot);
            for(int skill:new int[]{0,3})for(double age:new double[]{skill==0?2:8,skill==0?5:18,skill==0?14:40,skill==0?28:62}){
                var band=PoseidonWaterShape.linearBand(skill,age,factor);double half=band.half(),gap=band.gap(),gh=band.gapHalf();double[] lanes=skill==3?new double[]{-half*.82,-half*.4,0,gap+gh+factor*2}:new double[]{-half*.8,-half*.35,0,half*.5,half*.87};
                for(double lane:lanes){boolean left=skill==3&&lane<gap-gh;double lo=skill==0?-half:left?-half:gap+gh,hi=skill==0?half:left?gap-gh:half;int seed=left||skill==0?band.seed():band.seed()+7;
                    double h=PoseidonWaterShape.laneHeight(band.height(),lane,half,(lane-lo)/(hi-lo),band.spear(),seed,tick);
                    for(int k:new int[]{4,10,16,19,24,32,36}){double x=band.back()+(band.lead()-band.back())*PoseidonWaterShape.profileX(k,lane,seed,tick),y=.025+PoseidonWaterShape.profileY(h,k,lane,seed,tick);
                        ck(PoseidonWaterShape.intersects(tiny(at(o,d,x,lane,y)),o,d,band,tick),"linear mesh vertex missed: skill="+skill+" k="+k+" lane="+lane+" age="+age+" tick="+tick);}
                }
                double x=(band.back()+band.lead())*.5;
                ck(!PoseidonWaterShape.intersects(tiny(at(o,d,band.lead()+.2,0,.15)),o,d,band,tick),"ahead of wave hit");
                ck(!PoseidonWaterShape.intersects(tiny(at(o,d,band.back()-.2,0,.15)),o,d,band,tick),"behind wave hit");
                ck(!PoseidonWaterShape.intersects(tiny(at(o,d,x,half+.2,.15)),o,d,band,tick),"out of width hit");
                ck(!PoseidonWaterShape.intersects(tiny(at(o,d,x,0,band.height()+.5)),o,d,band,tick),"above visible wave hit");
                if(skill==3)ck(!PoseidonWaterShape.intersects(tiny(at(o,d,x,gap,.15)),o,d,band,tick),"safe notch hit");
            }
            for(int dt:new int[]{0,1,3,7,12,17,22}){
                var band=PoseidonWaterShape.worldFloodBand(dt,factor);double lo=Math.max(3,band.back()),hi=band.front();int seed=2;
                if(hi>lo+.1)for(double angle:new double[]{51,78,103,136,227,257,280,316}){
                    int localSeed=angle<180?seed:seed+5;double start=angle<180?36:216,end=angle<180?144:324,h=PoseidonWaterShape.radialHeight(band.height(),start,end,angle,localSeed,tick);
                    for(int k:new int[]{4,10,16,19,24,32,36}){double x=lo+(hi-lo)*PoseidonWaterShape.profileX(k,angle*.12,localSeed,tick),y=.035+PoseidonWaterShape.profileY(h,k,angle*.12,localSeed,tick);
                        ck(PoseidonWaterShape.floodIntersects(tiny(radial(o,d,x,angle,y)),o,d,band,seed,tick),"radial mesh vertex missed dt="+dt+" angle="+angle+" k="+k+" tick="+tick);}
                }
                if(band.back()<3){double l=band.back(),u=Math.min(3,band.front());if(u-l>.1)for(double angle:new double[]{0,75,185,285}){
                    double h=PoseidonWaterShape.radialHeight(band.height(),0,360,angle,seed+10,tick);int k=16;double r=l+(u-l)*PoseidonWaterShape.profileX(k,angle*.12,seed+10,tick),y=.035+PoseidonWaterShape.profileY(h,k,angle*.12,seed+10,tick);
                    ck(PoseidonWaterShape.floodIntersects(tiny(radial(o,d,r,angle,y)),o,d,band,seed,tick),"initial circle mesh surface missed");}}
                if(hi>lo+.4){double r=(lo+hi)*.5;for(double angle:new double[]{0,14,166,180,198,344})ck(!PoseidonWaterShape.floodIntersects(tiny(radial(o,d,r,angle,.12)),o,d,band,seed,tick),"flood dodge sector hit");}
                ck(!PoseidonWaterShape.floodIntersects(tiny(radial(o,d,band.front()+.25,90,.12)),o,d,band,seed,tick),"flood ahead hit");
                if(band.back()>.3)ck(!PoseidonWaterShape.floodIntersects(tiny(radial(o,d,band.back()-.25,90,.12)),o,d,band,seed,tick),"flood wake hit");
                ck(!PoseidonWaterShape.floodIntersects(tiny(radial(o,d,(band.back()+band.front())*.5,90,band.height()+.5)),o,d,band,seed,tick),"flood above hit");
            }
        }
        for(double factor:new double[]{.65,1})for(double r:new double[]{6,12,22,32}){Vec3 d=new Vec3(0,0,1);double reach=r*factor;boolean hit=false;double last=0;int first=-1;
            for(int dt=0;dt<=22;dt++){var b=PoseidonWaterShape.worldFloodBand(dt,factor);ck(b.front()>=last,"front moved backwards");last=b.front();boolean q=PoseidonWaterShape.floodIntersects(tiny(radial(o,d,reach,90,.10)),o,d,b,0,50+dt);if(q){ck(b.front()>=reach-.03,"premature contact");if(first<0)first=dt;hit=true;}}
            ck(hit,"moving front never reached ground witness r="+reach);System.out.printf("flood f=%.2f r=%.2f first actual contact t=%d%n",factor,reach,first);
        }
        System.out.println("P128 shape PASS "+checks+" shared rendered-surface, swept-edge, notch, moving radial sector and elevation checks; profile vertices="+PoseidonWaterShape.PX.length);
    }
}
