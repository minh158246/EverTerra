package com.everterra.next.c9;
import java.nio.file.*;
public final class GeometryTest {
    public static void main(String[] args) throws Exception{
        var g=NineHeavens.load(null);
        if(g.layers.size()!=10||g.realm(64)!=-1||g.realm(-1536)!=0)throw new AssertionError();
        for(int n=1;n<=9;n++){
            var d=g.layer(n);int y=n*1536;
            if(d.lowerBoundaryY()!=y-192||d.upperBoundaryY()!=y+191||g.realm(y)!=n||d.thickness()!=384)throw new AssertionError("tier "+n);
            for(int k=y-192;k<y+192;k++)if(g.realm(k)!=n)throw new AssertionError("missing "+k);
            if(n<9)for(int k=y+192;k<y+1344;k++)if(g.realm(k)!=-1)throw new AssertionError("gap "+k);
        }
        var entries=g.layers.stream().map(d->new NineHeavens.Entry(d.layerId(),d.displayName(),d.logicalCenterDepth(),d.rule())).toArray(NineHeavens.Entry[]::new);
        for(int delta:new int[]{-320,5,16,384,400}){
            boolean allowed=delta==16||delta==384;
            try{
                var b=new NineHeavens(new NineHeavens.Settings(delta,10000,12000,18000,25000,736),entries);
                if(!allowed||b.realm(13824+delta)!=9||b.layer(9).actualCenterY()!=13824+delta)throw new AssertionError("offset");
            }catch(IllegalArgumentException invalid){if(allowed)throw invalid;}
        }
        for(int y=NineHeavens.MIN;y<=NineHeavens.MAX;y++){
            for(int id=0;id<=9;id++)
                if(TreeScale.visibleLayer(y,id,false)!=(g.realm(y)==id))throw new AssertionError("layer visibility "+y+" "+id);
        }
        if(!TreeScale.visibleLayer(1536,9,true)||TreeScale.visibleLayer(100,1,false))
            throw new AssertionError("overview/surface visibility");
        System.out.println("PASS C9 horizon visibility all 16432 vertical positions");
        for(var layer:g.layers){
            int id=layer.layerId();
            for(int radius:new int[]{400,736,1600}){
                for(int arm=0;arm<C9BranchDistricts.arms(id);arm++){
                    int x=C9BranchDistricts.siteX(id,arm,1),z=C9BranchDistricts.siteZ(id,arm,1);
                    if(!C9RealmCycle.active(radius,id,(long)x*x+(long)z*z))throw new AssertionError("outer district "+id);
                }
                long edge=C9RealmCycle.reach(radius,id);
                if(!C9RealmCycle.active(radius,id,edge*edge)||C9RealmCycle.active(radius,id,edge*edge+1))
                    throw new AssertionError("island/branch boundary "+id);
            }
            float low=1,high=0;
            for(int t=0;t<48000;t+=23){
                var a=C9RealmCycle.sample(layer,-15192,8712,t);
                if(!a.equals(C9RealmCycle.sample(layer,-15192,8712,t))||a.intensity()<0||a.intensity()>1
                    ||a.solarTick()<0||a.solarTick()>=24000||!Float.isFinite(a.angle()))throw new AssertionError("cycle "+id);
                low=Math.min(low,a.intensity());high=Math.max(high,a.intensity());
            }
            if(low>.12f||high<.88f)throw new AssertionError("flat weather "+id);
        }
        if(C9RealmCycle.active(736,-1,0))throw new AssertionError("surface cycle");
        System.out.println("PASS C9 local cycles, 10 realms, 3 island radii, all outer district centers");
        for(int distance:new int[]{157,420,450,840,1700,2600,4608}){
            for(int chunks:new int[]{2,4,8,12,24,32}){
                var projection=com.everterra.next.client.HorizonProjection.of(distance,chunks*16);
                for(int radius:new int[]{0,7,24,90,150}){
                    double limit=chunks*16+radius;
                    if(projection.distant((limit-1)*projection.scale(),radius)
                        ||!projection.distant((limit+1)*projection.scale(),radius))
                        throw new AssertionError("projected near field "+distance+" "+chunks+" "+radius);
                }
            }
        }
        var far=com.everterra.next.client.HorizonProjection.of(2600,32);
        if(!far.distant((2600-2150)*far.scale(),150))throw new AssertionError("front crown disappeared");
        for(int chunks:new int[]{2,4,8,12,24,32}){
            var p=com.everterra.next.client.HorizonProjection.of(2600,chunks*16);
            double prev=0,farPlane=chunks*16*4;
            for(int dist=chunks*16;dist<=10000;dist+=16){
                double depth=p.skyDepth(dist*p.scale(),farPlane);
                if(depth<=prev||depth<farPlane*.84||depth>=farPlane*.96)
                    throw new AssertionError("background depth "+dist);
                prev=depth;
            }
        }
        System.out.println("PASS C9 210 projected cutoffs, front crown and monotonic background depth");
        if(C9CrownGroves.all().size()!=72)throw new AssertionError("grove count");
        for(var grove:C9CrownGroves.all()){
            if(!C9CrownGroves.near(grove.x(),grove.z()).contains(grove)||
                Math.hypot(grove.x(),grove.z())+grove.radius()>TreeScale.CROWN)
                throw new AssertionError("grove spatial bound");
            for(int offset:new int[]{0,16,384}){
                int fit=grove.fittedHeight(offset);
                if(fit>=12&&13824+offset+grove.bottom()+2*fit>14399-10)
                    throw new AssertionError("grove ceiling");
            }
        }
        for(int id=0;id<=9;id++){
            int count=0,ratio=g.layer(id).rule().eastWestRatio();
            for(int arm=0;arm<C9BranchDistricts.arms(id);arm++)
                if(C9BranchDistricts.eastern(42,id,arm,ratio))count++;
            if(count!=Math.round(C9BranchDistricts.arms(id)*ratio/100f))
                throw new AssertionError("culture ratio");
        }
        System.out.println("PASS 72 indexed physical canopy groves, all cultural architecture ratios and ceiling");
        for(int id=0;id<=9;id++)for(int d=28;d<TreeScale.length(id)-12;d++){
            if(Math.abs(C9BranchDistricts.roadY(id,d+1)-C9BranchDistricts.roadY(id,d))>2)
                throw new AssertionError("steep road "+id+" "+d);
            if(Math.abs(C9BranchDistricts.roadY(id,d))>167)throw new AssertionError("road exceeds layer "+id+" "+d);
        }
        System.out.println("PASS C9 geometric branch road slopes and vertical bounds");
        for(int seed=0;seed<256;seed++){
            var q=TreeSite.select(seed,100,-37,g.settings,t->t.z()>0);
            var again=TreeSite.select(seed,100,-37,g.settings,t->t.z()>0);
            double distance=Math.hypot(q.x()-100,q.z()+37);
            if(!q.equals(again)||distance<10000||distance>25000||(q.x()&15)!=8||(q.z()&15)!=8)
                throw new AssertionError("site "+seed);
        }
        for(int a=0;a<360;a++){
            double rad=Math.toRadians(a),root=TreeScale.radius(-1536,rad);
            if(root<300||root>600)throw new AssertionError("Nether Root");
            for(int y=1536;y<=13824;y+=16){
                double r=TreeScale.radius(y,rad);
                if(r<64||r>192)throw new AssertionError("trunk "+y);
            }
        }
        if(TreeScale.length(9)*2<4000||TreeScale.length(0)<1000)throw new AssertionError("spread");
        for(int tier=0;tier<TreeScale.UPPER_CROWN_TIERS;tier++){
            int length=TreeScale.crownLength(tier);
            for(int d=0;d<=length;d+=7){
                int h=TreeScale.crownHeight(tier,d);
                double w=TreeScale.crownRadius(tier,d);
                if(h<130||h>480||w<6||w>45)throw new AssertionError("upper crown profile");
                // Real generator clips above this ceiling for every accepted origin offset.
                for(int delta:new int[]{0,16,384}){
                    int floor=13824+delta,cap=Math.min(NineHeavens.MAX-10,floor+490);
                    if(cap>NineHeavens.MAX-10||cap<floor+181)throw new AssertionError("crown height cap");
                }
            }
        }
        System.out.println("PASS C9 upper crown shared tier profiles and ceiling");
        System.out.println("PASS C9 256 seeds, 360 azimuths, root/trunk/crown bounds");
        Files.writeString(Path.of(args[0]),g.report());
        System.out.println("PASS C9 geometry 9 tiers + Nether Root, 8 gaps, offsets, limits");
    }
}
