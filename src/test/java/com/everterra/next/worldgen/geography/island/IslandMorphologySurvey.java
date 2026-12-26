package com.everterra.next.worldgen.geography.island;

import com.everterra.next.worldgen.geography.GeographyConfig;
import com.everterra.next.worldgen.geography.GeographyEngine;
import com.everterra.next.worldgen.geography.ocean.TectonicPlateGenerator;
import java.util.*;

/** Diagnostic-only survey of island-group geometry, orientation and spatial distribution. */
public final class IslandMorphologySurvey {
    private static final long CELL_SALT=0x243F6A8885A308D3L, SHAPE_SALT=0x13198A2E03707344L;
    private static final long AXIS_SALT=0xA4093822299F31D0L, CANDIDATE_SALT=0x082EFA98EC4E6C89L;
    private static final long MODE_SALT=0x452821E638D01377L, TECTONIC_SALT=0x6A09E667F3BCC909L;
    private static final long[] SEEDS={123456789L,987654321L,20261112L,8675309L,314159265L};
    private static final double[] THRESHOLDS={0.025,0.075};
    private static final int CANDIDATES=24, ORIENTATION_BINS=8, TILE_BINS=9;
    private IslandMorphologySurvey(){}

    public static void main(String[] args) {
        GeographyConfig cfg=GeographyConfig.defaults();
        System.out.println("ISLAND GROUP MORPHOLOGY & REGIONAL DISTRIBUTION SURVEY");
        System.out.println("Seeds="+Arrays.toString(SEEDS)+" thresholds="+Arrays.toString(THRESHOLDS));
        System.out.println("Window: source cells -40..40; distances in km; geometry uses production ellipse formulas.");
        System.out.println("Metrics describe generated group geometry/centers, not rasterized coastlines or actual land area.");
        System.out.println("No production source modified.");
        for(double threshold:THRESHOLDS){
            System.out.printf("\n========== THRESHOLD %.3f ==========%n",threshold);
            Acc all=new Acc();
            for(long seed:SEEDS){Result r=run(seed,cfg,threshold);all.merge(r.acc);
                System.out.printf("SEED %d groups=%d hotspot=%d trench=%d ridge=%d | mean span=%.1fkm width=%.1fkm elongation=%.2f satellite/main area=%.3f | orientation entropy H=%.3f%n",
                    seed,r.acc.n,r.hot,r.trench,r.ridge,r.acc.span.mean()/1000,r.acc.width.mean()/1000,r.acc.elong.mean(),r.acc.areaRatio.mean(),entropy(r.acc.orient));
                System.out.printf("  regional 9x9 tiles: active=%d/81 countCV=%.3f maxTile=%d | orientation bins=%s%n",r.activeTiles,r.tileCv,r.maxTile,Arrays.toString(r.acc.orient));
                System.out.printf("  HOTSPOT n=%d span=%.1fkm width=%.1fkm elong=%.2f H=%.3f | TRENCH n=%d span=%.1fkm width=%.1fkm elong=%.2f H=%.3f | RIDGE n=%d span=%.1fkm width=%.1fkm elong=%.2f H=%.3f%n",
                    r.hot,r.hotSpan/1000,r.hotWidth/1000,r.hotElong,r.hotEntropy,r.trench,r.trenchSpan/1000,r.trenchWidth/1000,r.trenchElong,r.trenchEntropy,r.ridge,r.ridgeSpan/1000,r.ridgeWidth/1000,r.ridgeElong,r.ridgeEntropy);
            }
            System.out.printf("AGGREGATE threshold=%.3f groups=%d hotspot=%d trench=%d ridge=%d meanSpan=%.1fkm meanWidth=%.1fkm meanElongation=%.2f meanSatelliteMainArea=%.3f orientationEntropy=%.3f%n",
                threshold,all.n,all.hot,all.trench,all.ridge,all.span.mean()/1000,all.width.mean()/1000,all.elong.mean(),all.areaRatio.mean(),entropy(all.orient));
            System.out.println("  aggregate orientation bins="+Arrays.toString(all.orient));
        }
        System.out.println("\nSURVEY COMPLETE");
    }

    private static Result run(long worldSeed,GeographyConfig cfg,double threshold){
        GeographyEngine engine=new GeographyEngine(worldSeed,cfg);long islandSeed=engine.seeds().islandSeed();
        TectonicPlateGenerator tect=new TectonicPlateGenerator(engine.seeds().oceanSeed()^TECTONIC_SALT,cfg.oceanBasinSizeKm()*1000.0*.62);
        double size=cfg.islandSizeKm()*1000.0,cellSize=size*2.8; Acc acc=new Acc(),hotAcc=new Acc(),trAcc=new Acc(),riAcc=new Acc();
        int hot=0,trench=0,ridge=0;int[][] tiles=new int[TILE_BINS][TILE_BINS];
        for(long cz=-40;cz<=40;cz++)for(long cx=-40;cx<=40;cx++){
            long cellHash=hash(islandSeed^CELL_SALT,cx,cz);if(unit(cellHash)>=cfg.islandDensity())continue;
            long sh=hash(cellHash^SHAPE_SALT,cx,cz);double mode=unit(hash(sh^MODE_SALT,cx,cz));String type;double ax,az,tx,tz;
            if(mode<.50){type="HOTSPOT";double[] h=hotspot(cx,cz,sh,cellSize);ax=h[0];az=h[1];tx=h[2];tz=h[3];}
            else{boolean targetTrench=mode<.80;double best=Double.NEGATIVE_INFINITY,bx=0,bz=0,btx=0,btz=1;
                for(int c=0;c<CANDIDATES;c++){long ch=hash(sh^CANDIDATE_SALT,cx+c,cz-c);double x=(cx+.08+unit(ch)*.84)*cellSize,z=(cz+.08+unit(ch^0x9E3779B97F4A7C15L)*.84)*cellSize;
                    TectonicPlateGenerator.Sample s=tect.sample((int)Math.round(x),(int)Math.round(z));double score=targetTrench?s.trenchFactor():s.ridgeFactor();
                    if(score>best){best=score;bx=x;bz=z;btx=-s.boundaryNormalZ();btz=s.boundaryNormalX();if(btx<0||(btx==0&&btz<0)){btx=-btx;btz=-btz;}}
                }
                if(best<threshold){type="HOTSPOT";double[] h=hotspot(cx,cz,sh,cellSize);ax=h[0];az=h[1];tx=h[2];tz=h[3];}
                else{type=targetTrench?"TRENCH":"RIDGE";ax=bx;az=bz;tx=btx;tz=btz;}
            }
            double[] partRx=new double[3],partRz=new double[3];double maxOffset=0;double mainArea=0,satArea=0;
            for(int p=0;p<3;p++){long ph=hash(sh^(0xD1B54A32D192ED03L*(p+1L)),cx+p,cz-p);
                double off=p==0?0:(p==1?-1:1)*size*(.22+unit(ph)*.12);
                partRx[p]=p==0?size*(.19+unit(ph)*.10):size*(.07+unit(ph)*.075);
                partRz[p]=p==0?size*(.13+unit(ph^0x94D049BB133111EBL)*.08):size*(.05+unit(ph^0x94D049BB133111EBL)*.065);
                maxOffset=Math.max(maxOffset,Math.abs(off));double area=Math.PI*partRx[p]*partRz[p];if(p==0)mainArea=area;else satArea+=area;
            }
            double span=2*(maxOffset+partRx[0]),width=2*Math.max(partRz[0],Math.max(partRz[1],partRz[2]));double elong=span/width;
            double angle=Math.atan2(tz,tx);if(angle<0)angle+=Math.PI;if(angle>=Math.PI)angle-=Math.PI;
            int bin=Math.min(ORIENTATION_BINS-1,(int)(angle/Math.PI*ORIENTATION_BINS));
            acc.add(type,span,width,elong,satArea/mainArea,bin);
            if(type.equals("HOTSPOT")){hot++;hotAcc.add(type,span,width,elong,satArea/mainArea,bin);}else if(type.equals("TRENCH")){trench++;trAcc.add(type,span,width,elong,satArea/mainArea,bin);}else{ridge++;riAcc.add(type,span,width,elong,satArea/mainArea,bin);}
            int ix=Math.min(TILE_BINS-1,(int)((cx+40)/81.0*TILE_BINS)),iz=Math.min(TILE_BINS-1,(int)((cz+40)/81.0*TILE_BINS));tiles[iz][ix]++;
        }
        int active=0,max=0,total=0;double sumSq=0;for(int[] row:tiles)for(int n:row){if(n>0)active++;max=Math.max(max,n);total+=n;sumSq+=(double)n*n;}
        double mean=total/(double)(TILE_BINS*TILE_BINS),cv=mean==0?0:Math.sqrt(sumSq/(TILE_BINS*TILE_BINS)-mean*mean)/mean;
        return new Result(acc,hot,trench,ridge,active,max,cv,hotAcc.span.mean(),hotAcc.width.mean(),hotAcc.elong.mean(),entropy(hotAcc.orient),trAcc.span.mean(),trAcc.width.mean(),trAcc.elong.mean(),entropy(trAcc.orient),riAcc.span.mean(),riAcc.width.mean(),riAcc.elong.mean(),entropy(riAcc.orient));
    }
    private static double entropy(int[] bins){int n=Arrays.stream(bins).sum();if(n==0)return 0;double h=0;for(int v:bins)if(v>0){double p=v/(double)n;h-=p*Math.log(p);}return h/Math.log(bins.length);}
    private static double[] hotspot(long cx,long cz,long sh,double cs){double x=(cx+.22+unit(hash(sh^0x9E3779B97F4A7C15L,cx,cz))*.56)*cs,z=(cz+.22+unit(hash(sh^0xC2B2AE3D27D4EB4FL,cz,cx))*.56)*cs,ang=unit(hash(sh^AXIS_SALT,cx,cz))*Math.PI;return new double[]{x,z,Math.cos(ang),Math.sin(ang)};}
    private static long hash(long b,long x,long z){return mix64(b^(x*0x9E3779B97F4A7C15L)^(z*0xC2B2AE3D27D4EB4FL));}
    private static long mix64(long v){v=(v^(v>>>30))*0xBF58476D1CE4E5B9L;v=(v^(v>>>27))*0x94D049BB133111EBL;return v^(v>>>31);}
    private static double unit(long v){return (v>>>11)*0x1.0p-53;}
    private static final class Stats {
        double sum; int n;
        void add(double v){sum+=v;n++;}
        void merge(Stats other){sum+=other.sum;n+=other.n;}
        double mean(){return n==0?0:sum/n;}
    }
    private static final class Acc {
        int n,hot,trench,ridge;
        Stats span=new Stats(),width=new Stats(),elong=new Stats(),areaRatio=new Stats();
        int[] orient=new int[ORIENTATION_BINS];
        void add(String t,double s,double w,double e,double ar,int b){
            n++;
            if(t.equals("HOTSPOT"))hot++;else if(t.equals("TRENCH"))trench++;else ridge++;
            span.add(s);width.add(w);elong.add(e);areaRatio.add(ar);orient[b]++;
        }
        void merge(Acc other){
            n+=other.n;hot+=other.hot;trench+=other.trench;ridge+=other.ridge;
            span.merge(other.span);width.merge(other.width);elong.merge(other.elong);areaRatio.merge(other.areaRatio);
            for(int i=0;i<orient.length;i++)orient[i]+=other.orient[i];
        }
    }
    private record Result(Acc acc,int hot,int trench,int ridge,int activeTiles,int maxTile,double tileCv,double hotSpan,double hotWidth,double hotElong,double hotEntropy,double trenchSpan,double trenchWidth,double trenchElong,double trenchEntropy,double ridgeSpan,double ridgeWidth,double ridgeElong,double ridgeEntropy){}
}
