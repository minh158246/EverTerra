package com.everterra.next.worldgen.geography.island;

import com.everterra.next.worldgen.geography.GeographyConfig;
import com.everterra.next.worldgen.geography.GeographyEngine;
import com.everterra.next.worldgen.geography.ocean.TectonicPlateGenerator;
import java.util.*;

/**
 * Diagnostic-only network experiment. Reconstructs production anchor
 * selection exactly, then compares the current three-ellipse profile against
 * a type-aware morphology prototype. It never modifies production classes.
 */
public final class IslandMacroNetworkExperimentV15 {
    private static final long CELL_SALT=0x243F6A8885A308D3L, SHAPE_SALT=0x13198A2E03707344L;
    private static final long AXIS_SALT=0xA4093822299F31D0L, CANDIDATE_SALT=0x082EFA98EC4E6C89L;
    private static final long MODE_SALT=0x452821E638D01377L, TECTONIC_SALT=0x6A09E667F3BCC909L;
    private static final long[] SEEDS={123456789L,987654321L,20261112L,8675309L,314159265L};
    private static final int CANDIDATES=24, ANGLES=128, GEOMETRY_VERTICES=32, ITERATIONS=5, NULL_ROTATIONS=512;
    private static final Variant[] VARIANTS={
        new Variant("TYPE_AWARE_BASELINE",1.50,1.50,1.75,0.00),
        new Variant("SELECTED_RIDGE_WAVE_0.075",1.50,1.50,1.75,0.075)
    };    private static final long RIDGE_WAVE_SALT=0xB7E151628AED2A6BL;
    private static final double ACCEPT_THRESHOLD=.025;
    private IslandMacroNetworkExperimentV15(){}

    public static void main(String[] args){
        GeographyConfig cfg=GeographyConfig.defaults();
        System.out.println("ISLAND MACRO NETWORK EXPERIMENT V15");
        System.out.println("Seeds="+Arrays.toString(SEEDS)+" threshold="+ACCEPT_THRESHOLD);
        System.out.println("Anchor positions and origin classification reproduce production selection.");
        System.out.println("V15 adds a deterministic randomized-bearing null control to quantify whether observed trench/ridge strike alignment exceeds chance.");
        System.out.println("Component shapes and areas remain unchanged after group-area normalization; ridge wave amplitude is a fraction of configured island size.");
        System.out.println("Variants="+Arrays.toString(VARIANTS)+". Polygon overlap and edge clearance use 32-vertex decimated contours; macro network survey covers 161x161 cells.");
        System.out.println("Diagnostic only; no production source modified.");
        Totals[] aggregate=new Totals[VARIANTS.length];
        for(int i=0;i<aggregate.length;i++) aggregate[i]=new Totals();
        for(long seed:SEEDS){
            Totals[] sample=run(seed,cfg);
            System.out.printf("\nSEED %d groups=%d\n",seed,sample[0].groups);
            for(int i=0;i<sample.length;i++){aggregate[i].merge(sample[i]); printCompact(VARIANTS[i].label,sample[i]);}
        }
        System.out.println("\n================ AGGREGATE ================");
        for(int i=0;i<aggregate.length;i++) printCompact(VARIANTS[i].label,aggregate[i]);
        System.out.println("\nSURVEY COMPLETE");
    }

    private static Totals[] run(long worldSeed, GeographyConfig cfg){
        GeographyEngine engine=new GeographyEngine(worldSeed,cfg);
        long islandSeed=engine.seeds().islandSeed();
        TectonicPlateGenerator tect=new TectonicPlateGenerator(engine.seeds().oceanSeed()^TECTONIC_SALT,cfg.oceanBasinSizeKm()*1000.0*.62);
        double size=cfg.islandSizeKm()*1000.0, cellSize=size*2.8;
        Totals[] out=new Totals[VARIANTS.length];
        for(int i=0;i<out.length;i++) out[i]=new Totals();
        List<GroupPoint> macroPoints=new ArrayList<>();
        for(long cz=-80;cz<=80;cz++) for(long cx=-80;cx<=80;cx++){
            long cellHash=hash(islandSeed^CELL_SALT,cx,cz);
            if(unit(cellHash)>=cfg.islandDensity()) continue;
            long sh=hash(cellHash^SHAPE_SALT,cx,cz);
            double mode=unit(hash(sh^MODE_SALT,cx,cz));
            int type; double ax,az,tx,tz;
            if(mode<.50){ type=0; double[] h=hotspot(cx,cz,sh,cellSize); ax=h[0];az=h[1];tx=h[2];tz=h[3]; }
            else{
                boolean trenchMode=mode<.80; double best=Double.NEGATIVE_INFINITY,bx=0,bz=0,btx=0,btz=1;
                for(int c=0;c<CANDIDATES;c++){
                    long ch=hash(sh^CANDIDATE_SALT,cx+c,cz-c);
                    double x=(cx+.08+unit(ch)*.84)*cellSize;
                    double z=(cz+.08+unit(ch^0x9E3779B97F4A7C15L)*.84)*cellSize;
                    TectonicPlateGenerator.Sample s=tect.sample((int)Math.round(x),(int)Math.round(z));
                    double score=trenchMode?s.trenchFactor():s.ridgeFactor();
                    if(score>best){best=score;bx=x;bz=z;btx=-s.boundaryNormalZ();btz=s.boundaryNormalX();
                        if(btx<0||(btx==0&&btz<0)){btx=-btx;btz=-btz;}}
                }
                if(best<ACCEPT_THRESHOLD){type=0;double[] h=hotspot(cx,cz,sh,cellSize);ax=h[0];az=h[1];tx=h[2];tz=h[3];}
                else{type=trenchMode?1:2;ax=bx;az=bz;tx=btx;tz=btz;}
            }
            List<Shape> protoShapes=prototype(sh,cx,cz,size,ax,az,tx,tz,type);
            macroPoints.add(new GroupPoint(ax/1000.0,az/1000.0,type,tx,tz));
            double baseArea=baseline(sh,cx,cz,size,ax,az,tx,tz).stream().mapToDouble(v->v.area).sum();
            double protoArea=protoShapes.stream().mapToDouble(v->v.area).sum();
            double areaScale=Math.sqrt(baseArea/protoArea);
            List<Shape> normalizedProto=new ArrayList<>(protoShapes.size());
            for(Shape shape:protoShapes) normalizedProto.add(shape.scaled(areaScale,ax,az));
            double nx=-tz,nz=tx;
            for(int variant=0;variant<VARIANTS.length;variant++){
                Variant profile=VARIANTS[variant];
                double factor=profile.spacing(type);
                List<Shape> shapes=new ArrayList<>(normalizedProto.size());
                for(int part=0;part<normalizedProto.size();part++){
                    Shape shape=normalizedProto.get(part).withCenterSpacing(factor,ax,az);
                    if(type==2 && part>0 && profile.ridgeWave>0){
                        long ph=partHash(sh,cx,cz,part);
                        double sign=part==1?-1.0:1.0;
                        double magnitude=size*profile.ridgeWave*(.65+unit(ph^RIDGE_WAVE_SALT)*.70);
                        shape=shape.withCenterOffset(nx*sign*magnitude,nz*sign*magnitude);
                    }
                    shapes.add(shape);
                }
                Totals t=out[variant]; t.groups++;t.types[type]++;
                double area=0;
                for(Shape shape:shapes){t.all.add(shape);t.byType[type].add(shape);area+=shape.area;}
                t.groupArea+=area;
                t.groupAspectSum+=shapes.stream().mapToDouble(v->v.aspect).average().orElse(1.0);
                t.groupAspectCount++;
                t.groupAll.add(shapes);t.groupByType[type].add(shapes);
                t.layoutAll.add(shapes,ax,az,tx,tz);t.layoutByType[type].add(shapes,ax,az,tx,tz);
                t.components+=shapes.size();
            }
        }
        printMacro(seedLabel(worldSeed),macroPoints);
        return out;
    }

    private static String seedLabel(long seed){return "MACRO SEED "+seed;}

    private record GroupPoint(double x,double z,int type,double tx,double tz){}
    private static void printMacro(String label,List<GroupPoint> points){
        System.out.printf("\n%s domain=161x161 groups=%d\n",label,points.size());
        double[] nearest=new double[points.size()]; Arrays.fill(nearest,Double.POSITIVE_INFINITY);
        double[] radii={250,500,1000,2000}; long[][] counts=new long[3][radii.length];
        // Spatial hash keeps the expanded-domain survey near-linear instead of all-pairs quadratic.
        final double binSize=1000.0; Map<Long,List<Integer>> bins=new HashMap<>();
        for(int i=0;i<points.size();i++){GroupPoint p=points.get(i);long bx=(long)Math.floor(p.x/binSize),bz=(long)Math.floor(p.z/binSize);bins.computeIfAbsent(hash(0x6A09E667F3BCC909L,bx,bz),k->new ArrayList<>()).add(i);}
        for(int i=0;i<points.size();i++){GroupPoint p=points.get(i);long bx=(long)Math.floor(p.x/binSize),bz=(long)Math.floor(p.z/binSize);
            for(long dz=-3;dz<=3;dz++)for(long dx=-3;dx<=3;dx++){List<Integer> bucket=bins.get(hash(0x6A09E667F3BCC909L,bx+dx,bz+dz));if(bucket==null)continue;for(int j:bucket){if(i==j)continue;GroupPoint q=points.get(j);double d=Math.hypot(p.x-q.x,p.z-q.z);if(d<nearest[i])nearest[i]=d;if(p.type==q.type)for(int r=0;r<radii.length;r++)if(d<=radii[r])counts[p.type][r]++;}}
        }
        double[] sorted=Arrays.stream(nearest).filter(Double::isFinite).sorted().toArray();
        System.out.printf("  nearest-center-km P10/median/P90=%.1f/%.1f/%.1f\n",percentile(sorted,.10),percentile(sorted,.50),percentile(sorted,.90));
        String[] names={"HOTSPOT","TRENCH","RIDGE"};
        for(int t=0;t<3;t++){final int typeIndex=t;long n=points.stream().filter(p->p.type==typeIndex).count();System.out.printf("  %-7s groups=%d same-type-neighbors-within-km",names[t],n);for(int r=0;r<radii.length;r++){long directed=counts[t][r];System.out.printf(" %d:%.2f",(int)radii[r],n==0?0:(double)directed/n);}System.out.println();}
        // 10x10 equal-area macro windows: coefficient of variation of group counts.
        int[][] tiles=new int[10][10];double minX=Double.POSITIVE_INFINITY,maxX=Double.NEGATIVE_INFINITY,minZ=Double.POSITIVE_INFINITY,maxZ=Double.NEGATIVE_INFINITY;
        for(GroupPoint p:points){minX=Math.min(minX,p.x);maxX=Math.max(maxX,p.x);minZ=Math.min(minZ,p.z);maxZ=Math.max(maxZ,p.z);}
        for(GroupPoint p:points){int x=Math.min(9,(int)(10*(p.x-minX)/(maxX-minX+1e-9))),z=Math.min(9,(int)(10*(p.z-minZ)/(maxZ-minZ+1e-9)));tiles[z][x]++;}
        double mean=points.size()/100.0,var=0;for(int[] row:tiles)for(int v:row)var+=(v-mean)*(v-mean);double cv=mean==0?0:Math.sqrt(var/100.0)/mean;
        System.out.printf("  macro-grid=10x10 meanGroupsPerWindow=%.2f CV=%.4f min=%d max=%d\n",mean,cv,Arrays.stream(tiles).flatMapToInt(Arrays::stream).min().orElse(0),Arrays.stream(tiles).flatMapToInt(Arrays::stream).max().orElse(0));
        printNetwork(points, bins, binSize);
    }
    private static void printNetwork(List<GroupPoint> points, Map<Long,List<Integer>> bins, double binSize){
        String[] names={"HOTSPOT","TRENCH","RIDGE"};
        int n=points.size(); double[][] nearest=new double[3][n];
        for(double[] a:nearest) Arrays.fill(a,Double.POSITIVE_INFINITY);
        int[] thresholds={500,1000,2000}; int[][] parent=new int[3][thresholds.length*n];
        int[][] sizes=new int[3][thresholds.length*n];
        for(int t=0;t<3;t++) for(int r=0;r<thresholds.length;r++) for(int i=0;i<n;i++){parent[t][r*n+i]=r*n+i;sizes[t][r*n+i]=1;}
        long[][] bands=new long[3][5]; // 0-250, 250-500, 500-1000, 1000-2000, 2000-4000 km
        // For trench/ridge pairs, classify the line between anchors against their local mean tectonic tangent.
        long[][][] alignment=new long[3][thresholds.length][3]; // observed: along <=30deg, oblique, across >=60deg
        long[][][] nullAlignment=new long[3][thresholds.length][3]; // pooled randomized pair bearings, same pair set and local axes
        long[][][][] nullRepAlignment=new long[3][thresholds.length][NULL_ROTATIONS][3]; // replicate-level null statistics
        double[][] agreementSum=new double[3][thresholds.length];
        for(int i=0;i<n;i++){
            GroupPoint p=points.get(i); long bx=(long)Math.floor(p.x/binSize),bz=(long)Math.floor(p.z/binSize);
            for(long dz=-4;dz<=4;dz++) for(long dx=-4;dx<=4;dx++){
                List<Integer> bucket=bins.get(hash(0x6A09E667F3BCC909L,bx+dx,bz+dz)); if(bucket==null) continue;
                for(int j:bucket){if(j<=i)continue;GroupPoint q=points.get(j);if(p.type!=q.type)continue;
                    double d=Math.hypot(p.x-q.x,p.z-q.z);int t=p.type;
                    if(d<nearest[t][i])nearest[t][i]=d;if(d<nearest[t][j])nearest[t][j]=d;
                    int band=d<250?0:d<500?1:d<1000?2:d<2000?3:d<4000?4:-1;if(band>=0)bands[t][band]++;
                    double tangentDot=Math.abs(p.tx*q.tx+p.tz*q.tz);
                    double mtX=p.tx+q.tx,mtZ=p.tz+q.tz;
                    if(p.tx*q.tx+p.tz*q.tz<0){mtX=p.tx-q.tx;mtZ=p.tz-q.tz;}
                    double mtLen=Math.hypot(mtX,mtZ);
                    double ux=(q.x-p.x)/d,uz=(q.z-p.z)/d;
                    double along=mtLen<1e-9?0:Math.abs((ux*mtX+uz*mtZ)/mtLen);
                    double angle=Math.toDegrees(Math.acos(Math.max(-1,Math.min(1,along))));
                    for(int r=0;r<thresholds.length;r++)if(d<=thresholds[r]){
                        union(parent[t],sizes[t],r*n+i,r*n+j,n);
                        if(t>0){
                            int bin=angle<=30?0:angle>=60?2:1;
                            alignment[t][r][bin]++; agreementSum[t][r]+=tangentDot;
                            // Null: preserve this pair, its distance, and both local strike axes,
                            // but rotate only the pair-bearing by deterministic random angles.
                            // This tests directional alignment against chance without changing pair selection.
                            double bearing=Math.atan2(uz,ux);
                            long pairSeed=hash(0x3C6EF372FE94F82BL ^ ((long)t<<48) ^ ((long)r<<32),i,j);
                            for(int rep=0;rep<NULL_ROTATIONS;rep++){
                                double randomBearing=bearing+unit(hash(pairSeed,rep,0xA54FF53A5F1D36F1L))*Math.PI;
                                double rx=Math.cos(randomBearing),rz=Math.sin(randomBearing);
                                double randomAlong=mtLen<1e-9?0:Math.abs((rx*mtX+rz*mtZ)/mtLen);
                                double randomAngle=Math.toDegrees(Math.acos(Math.max(-1,Math.min(1,randomAlong))));
                                int nullBin=randomAngle<=30?0:randomAngle>=60?2:1;
                                nullAlignment[t][r][nullBin]++;
                                nullRepAlignment[t][r][rep][nullBin]++;
                            }
                        }
                    }
                }
            }
        }
        for(int t=0;t<3;t++){
            int count=0;for(GroupPoint p:points)if(p.type==t)count++;
            double[] vals=new double[count];int k=0;for(int i=0;i<n;i++)if(points.get(i).type==t&&Double.isFinite(nearest[t][i]))vals[k++]=nearest[t][i];
            vals=Arrays.copyOf(vals,k);Arrays.sort(vals);
            System.out.printf("  NETWORK %-7s nearestSameType P10/median/P90=%.1f/%.1f/%.1f km\n",names[t],percentile(vals,.10),percentile(vals,.50),percentile(vals,.90));
            System.out.printf("    pairBands(0-250,250-500,500-1000,1000-2000,2000-4000km)=%s\n",Arrays.toString(bands[t]));
            for(int r=0;r<thresholds.length;r++){
                Map<Integer,Integer> clusters=new HashMap<>();int isolated=0,largest=0;
                for(int i=0;i<n;i++)if(points.get(i).type==t){int root=find(parent[t],r*n+i,n);int c=clusters.merge(root,1,Integer::sum);if(c==1)isolated++;largest=Math.max(largest,c);}
                System.out.printf("    connected@%dkm clusters=%d isolated=%.2f%% largestCluster=%d (%.2f%% of type)\n",thresholds[r],clusters.size(),count==0?0:100.0*isolated/count,largest,count==0?0:100.0*largest/count);
                if(t>0){long total=alignment[t][r][0]+alignment[t][r][1]+alignment[t][r][2];
                    long nullTotal=nullAlignment[t][r][0]+nullAlignment[t][r][1]+nullAlignment[t][r][2];
                    System.out.printf("    strikeAlignment@%dkm observed along<=30=%.1f%% oblique=%.1f%% across>=60=%.1f%% meanAxisAgreement=%.3f pairs=%d\n",thresholds[r],total==0?0:100.0*alignment[t][r][0]/total,total==0?0:100.0*alignment[t][r][1]/total,total==0?0:100.0*alignment[t][r][2]/total,total==0?0:agreementSum[t][r]/total,total);
                    double nullMean=0,nullM2=0; int nullExtreme=0;
                    for(int rep=0;rep<NULL_ROTATIONS;rep++){
                        long repTotal=nullRepAlignment[t][r][rep][0]+nullRepAlignment[t][r][rep][1]+nullRepAlignment[t][r][rep][2];
                        double rate=repTotal==0?0:nullRepAlignment[t][r][rep][0]/(double)repTotal;
                        double delta=rate-nullMean; nullMean+=delta/(rep+1); nullM2+=delta*(rate-nullMean);
                        if(total>0 && rate>=alignment[t][r][0]/(double)total)nullExtreme++;
                    }
                    double nullSd=NULL_ROTATIONS>1?Math.sqrt(nullM2/(NULL_ROTATIONS-1)):0;
                    double empiricalP=total==0?1.0:(1.0+nullExtreme)/(NULL_ROTATIONS+1.0);
                    double pooledNullAlong=nullTotal==0?0:nullAlignment[t][r][0]/(double)nullTotal;
                    System.out.printf("      NULL_ROTATED_BEARINGS reps=%d pooledAlong=%.1f%% replicateMean=%.1f%% replicateSD=%.2f%% empiricalP_upper=%.5f enrichmentAlong=%.2fx\n",NULL_ROTATIONS,100.0*pooledNullAlong,100.0*nullMean,100.0*nullSd,empiricalP,pooledNullAlong==0?0:(alignment[t][r][0]/(double)total)/pooledNullAlong);
                }
            }
        }
    }
    private static int find(int[] parent,int index,int stride){int root=index;while(parent[root]!=root)root=parent[root];while(parent[index]!=index){int next=parent[index];parent[index]=root;index=next;}return root;}
    private static void union(int[] parent,int[] sizes,int a,int b,int stride){int ra=find(parent,a,stride),rb=find(parent,b,stride);if(ra==rb)return;if(sizes[ra]<sizes[rb]){int x=ra;ra=rb;rb=x;}parent[rb]=ra;sizes[ra]+=sizes[rb];}
    private static double percentile(double[] a,double q){if(a.length==0)return 0;return a[Math.max(0,Math.min(a.length-1,(int)Math.ceil(q*a.length)-1))];}

    private static List<Shape> baseline(long sh,long cx,long cz,double size,double ax,double az,double tx,double tz){
        List<Shape> out=new ArrayList<>(3);
        for(int p=0;p<3;p++){
            long ph=partHash(sh,cx,cz,p);
            double off=p==0?0:(p==1?-1:1)*size*(.22+unit(ph)*.12);
            double rx=p==0?size*(.19+unit(ph)*.10):size*(.07+unit(ph)*.075);
            double rz=p==0?size*(.13+unit(ph^0x94D049BB133111EBL)*.08):size*(.05+unit(ph^0x94D049BB133111EBL)*.065);
            double px=ax+tx*off,pz=az+tz*off;
            out.add(contour(rx,rz,tx,tz,ph,size*.12,.10,0,px,pz));
        }
        return out;
    }

    private static List<Shape> prototype(long sh,long cx,long cz,double size,double ax,double az,double tx,double tz,int type){
        List<Shape> out=new ArrayList<>();
        double nx=-tz,nz=tx;
        if(type==0){ // Hotspot: shield-like central island and a looser, unequal satellite cluster.
            long p0=partHash(sh,cx,cz,0);
            double rx=size*(.20+unit(p0)*.13), rz=size*(.15+unit(p0^0x94D049BB133111EBL)*.11);
            out.add(contour(rx,rz,tx,tz,p0,size*(.075+unit(p0^0x632BE59BD9B4E019L)*.10),.18,1,ax,az));
            for(int p=1;p<=2;p++){
                long ph=partHash(sh,cx,cz,p);
                double sign=p==1?-1:1;
                double along=size*(.25+unit(ph)*.16);
                double across=(unit(ph^0xD6E8FEB86659FD93L)-.5)*size*.18;
                double angle=(unit(ph^0xA5A3564E27F8862BL)-.5)*.35;
                double rxS=size*(.045+unit(ph)*.075),rzS=size*(.04+unit(ph^0x94D049BB133111EBL)*.07);
                double sx=tx*Math.cos(angle)-tz*Math.sin(angle),sz=tx*Math.sin(angle)+tz*Math.cos(angle);
                double px=ax+tx*sign*along+nx*across,pz=az+tz*sign*along+nz*across;
                out.add(contour(rxS,rzS,sx,sz,ph,size*.09,.16,1,px,pz));
            }
        } else if(type==1){ // Trench: four unequal islands along a gently curved volcanic arc.
            for(int p=0;p<4;p++){
                long ph=partHash(sh,cx,cz,p);
                double u=p-1.5;
                double along=u*size*(.145+unit(ph)*.025);
                double curve=(u*u-1.25)*size*(.025+unit(sh^0x9E3779B97F4A7C15L)*.018);
                double px=ax+tx*along+nx*curve, pz=az+tz*along+nz*curve;
                double rx=size*(p==0||p==3?.055:.09)*( .78+unit(ph)*.55);
                double rz=size*(.045+unit(ph^0x94D049BB133111EBL)*.055);
                double angle=(unit(ph^0xD6E8FEB86659FD93L)-.5)*.22;
                double sx=tx*Math.cos(angle)-tz*Math.sin(angle),sz=tx*Math.sin(angle)+tz*Math.cos(angle);
                out.add(contour(rx,rz,sx,sz,ph,size*.085,.20,1,px,pz));
            }
        } else { // Ridge: long, narrow central island and two narrow ridge-aligned satellites.
            for(int p=0;p<3;p++){
                long ph=partHash(sh,cx,cz,p);
                double sign=p==1?-1:p==2?1:0;
                double along=sign*size*(.25+unit(ph)*.12);
                double px=ax+tx*along,pz=az+tz*along;
                double rx=size*(p==0?.27:.095)*( .78+unit(ph)*.55);
                double rz=size*(p==0?.075:.045)*( .8+unit(ph^0x94D049BB133111EBL)*.6);
                out.add(contour(rx,rz,tx,tz,ph,size*.075,.17,1,px,pz));
            }
        }
        return out;
    }

    private static Shape contour(double rx,double rz,double ax,double az,long seed,double scale,double amp,int noiseMode,double centerX,double centerZ){
        double[] px=new double[ANGLES],pz=new double[ANGLES],radial=new double[ANGLES];
        for(int i=0;i<ANGLES;i++){
            double a=2*Math.PI*i/ANGLES,wx=Math.cos(a),wz=Math.sin(a);
            double lx=wx*ax+wz*az,lz=-wx*az+wz*ax;
            double base=1/Math.sqrt(lx*lx/(rx*rx)+lz*lz/(rz*rz)),r=base;
            for(int k=0;k<ITERATIONS;k++){
                double n=noise(wx*r,wz*r,scale,seed);
                if(noiseMode==1)n=.72*n+.28*noise(wx*r,wz*r,scale*.37,seed^0xD1B54A32D192ED03L);
                r=base*(1+ n*amp);
            }
            px[i]=wx*r;pz[i]=wz*r;radial[i]=r/base;
        }
        double twice=0,per=0,mean=0;
        for(int i=0;i<ANGLES;i++){int j=(i+1)%ANGLES;twice+=px[i]*pz[j]-px[j]*pz[i];per+=Math.hypot(px[j]-px[i],pz[j]-pz[i]);mean+=radial[i];}
        double area=Math.abs(twice)*.5,md=mean/ANGLES,var=0;
        for(double v:radial)var+=(v-md)*(v-md);
        double std=Math.sqrt(var/ANGLES),circ=4*Math.PI*area/(per*per);
        double major=Math.max(rx,rz),minor=Math.min(rx,rz);
        double[] worldX=new double[GEOMETRY_VERTICES],worldZ=new double[GEOMETRY_VERTICES];
        for(int i=0;i<GEOMETRY_VERTICES;i++){int sample=i*(ANGLES/GEOMETRY_VERTICES);worldX[i]=centerX+px[sample];worldZ[i]=centerZ+pz[sample];}
        return new Shape(area/1e6,per/1000,circ,major/minor,std,centerX,centerZ,worldX,worldZ);
    }

    private static PairGeometry pairGeometry(Shape a,Shape b){
        double best=Double.POSITIVE_INFINITY;
        for(int i=0;i<a.px.length;i++){int i2=(i+1)%a.px.length;
            for(int j=0;j<b.px.length;j++){int j2=(j+1)%b.px.length;
                double ax=a.px[i],az=a.pz[i],bx=a.px[i2],bz=a.pz[i2];
                double cx=b.px[j],cz=b.pz[j],dx=b.px[j2],dz=b.pz[j2];
                if(segmentsIntersect(ax,az,bx,bz,cx,cz,dx,dz))return new PairGeometry(0,true);
                best=Math.min(best,Math.min(Math.min(pointSegment(ax,az,cx,cz,dx,dz),pointSegment(bx,bz,cx,cz,dx,dz)),
                    Math.min(pointSegment(cx,cz,ax,az,bx,bz),pointSegment(dx,dz,ax,az,bx,bz))));
            }
        }
        boolean contained=pointInPolygon(a.px[0],a.pz[0],b)||pointInPolygon(b.px[0],b.pz[0],a);
        return new PairGeometry(contained?0:best/1000.0,contained);
    }
    private static boolean pointInPolygon(double x,double z,Shape p){boolean inside=false;for(int i=0,j=p.px.length-1;i<p.px.length;j=i++){
        if(((p.pz[i]>z)!=(p.pz[j]>z))&&(x<(p.px[j]-p.px[i])*(z-p.pz[i])/(p.pz[j]-p.pz[i])+p.px[i]))inside=!inside;
    }return inside;}
    private static boolean segmentsIntersect(double ax,double az,double bx,double bz,double cx,double cz,double dx,double dz){
        double o1=orient(ax,az,bx,bz,cx,cz),o2=orient(ax,az,bx,bz,dx,dz),o3=orient(cx,cz,dx,dz,ax,az),o4=orient(cx,cz,dx,dz,bx,bz);
        return ((o1>0&&o2<0)||(o1<0&&o2>0))&&((o3>0&&o4<0)||(o3<0&&o4>0)) ||
            (Math.abs(o1)<1e-7&&onSegment(ax,az,bx,bz,cx,cz))||(Math.abs(o2)<1e-7&&onSegment(ax,az,bx,bz,dx,dz))||
            (Math.abs(o3)<1e-7&&onSegment(cx,cz,dx,dz,ax,az))||(Math.abs(o4)<1e-7&&onSegment(cx,cz,dx,dz,bx,bz));
    }
    private static double orient(double ax,double az,double bx,double bz,double cx,double cz){return (bx-ax)*(cz-az)-(bz-az)*(cx-ax);}
    private static boolean onSegment(double ax,double az,double bx,double bz,double x,double z){return x>=Math.min(ax,bx)-1e-7&&x<=Math.max(ax,bx)+1e-7&&z>=Math.min(az,bz)-1e-7&&z<=Math.max(az,bz)+1e-7;}
    private static double segmentDistance(double ax,double az,double bx,double bz,double cx,double cz,double dx,double dz){
        if(segmentsIntersect(ax,az,bx,bz,cx,cz,dx,dz))return 0;
        return Math.min(Math.min(pointSegment(ax,az,cx,cz,dx,dz),pointSegment(bx,bz,cx,cz,dx,dz)),Math.min(pointSegment(cx,cz,ax,az,bx,bz),pointSegment(dx,dz,ax,az,bx,bz)));
    }
    private static double pointSegment(double x,double z,double ax,double az,double bx,double bz){double vx=bx-ax,vz=bz-az,len=vx*vx+vz*vz;if(len==0)return Math.hypot(x-ax,z-az);double t=Math.max(0,Math.min(1,((x-ax)*vx+(z-az)*vz)/len));return Math.hypot(x-(ax+t*vx),z-(az+t*vz));}

    private static long partHash(long sh,long cx,long cz,int p){return hash(sh^(0xD1B54A32D192ED03L*(p+1L)),cx+p,cz-p);}
    private static double noise(double x,double z,double scale,long seed){long x0=(long)Math.floor(x/scale),z0=(long)Math.floor(z/scale);double fx=fade(x/scale-x0),fz=fade(z/scale-z0);double a=signed(hash(seed,x0,z0)),b=signed(hash(seed,x0+1,z0)),c=signed(hash(seed,x0,z0+1)),d=signed(hash(seed,x0+1,z0+1));return lerp(lerp(a,b,fx),lerp(c,d,fx),fz);}
    private static double fade(double v){return v*v*v*(v*(v*6-15)+10);} private static double lerp(double a,double b,double t){return a+(b-a)*t;}
    private static double[] hotspot(long cx,long cz,long sh,double cs){double x=(cx+.22+unit(hash(sh^0x9E3779B97F4A7C15L,cx,cz))*.56)*cs;double z=(cz+.22+unit(hash(sh^0xC2B2AE3D27D4EB4FL,cz,cx))*.56)*cs;double a=unit(hash(sh^AXIS_SALT,cx,cz))*Math.PI;return new double[]{x,z,Math.cos(a),Math.sin(a)};}
    private static long hash(long b,long x,long z){return mix64(b^(x*0x9E3779B97F4A7C15L)^(z*0xC2B2AE3D27D4EB4FL));}
    private static long mix64(long v){v=(v^(v>>>30))*0xBF58476D1CE4E5B9L;v=(v^(v>>>27))*0x94D049BB133111EBL;return v^(v>>>31);}
    private static double unit(long v){return (v>>>11)*0x1.0p-53;} private static double signed(long v){return unit(v)*2-1;}

    private static void printCompact(String label,Totals t){
        System.out.printf("%s groups=%d components=%d meanGroupArea=%.1fkm2\n",label,t.groups,t.components,t.groups==0?0:t.groupArea/t.groups);
        String[] labels={"HOTSPOT","TRENCH","RIDGE"};
        printLayout("  ALL",t.layoutAll);
        for(int i=0;i<3;i++){
            LayoutDistribution d=t.layoutByType[i];
            System.out.printf("  %-7s groups=%d overlap=%.2f%% minEdgeGap(p10/med/p90)=%.3f/%.3f/%.3f nearestEdgeGap=%.3f/%.3f/%.3f spanAlong=%.3f/%.3f/%.3f spanAcross=%.3f/%.3f/%.3f sizeRatio=%.3f/%.3f/%.3f\n",
                labels[i],t.types[i],d.n==0?0:100.0*d.overlapGroups/d.n,
                d.p(d.minEdgeGap,.10),d.p(d.minEdgeGap,.50),d.p(d.minEdgeGap,.90),
                d.p(d.nearestEdgeGap,.10),d.p(d.nearestEdgeGap,.50),d.p(d.nearestEdgeGap,.90),
                d.p(d.spanAlong,.10),d.p(d.spanAlong,.50),d.p(d.spanAlong,.90),
                d.p(d.spanAcross,.10),d.p(d.spanAcross,.50),d.p(d.spanAcross,.90),
                d.p(d.sizeRatio,.10),d.p(d.sizeRatio,.50),d.p(d.sizeRatio,.90));
        }
    }

    private static void print(String name,Totals t){
        System.out.printf("%s groups=%d components=%d meanGroupArea=%.1fkm2 meanComponentAspect=%.3f%n",name,t.groups,t.components,t.groups==0?0:t.groupArea/t.groups,t.groupAspectCount==0?0:t.groupAspectSum/t.groupAspectCount);
        printStats("ALL",t.all);
        String[] labels={"HOTSPOT","TRENCH","RIDGE"};
        printGroupDistribution("  GROUPS ALL",t.groupAll);
        printLayout("  LAYOUT ALL",t.layoutAll);
        for(int i=0;i<3;i++){
            System.out.println("  "+labels[i]+" groups="+t.types[i]);
            printStats("    COMPONENTS",t.byType[i]);
            printGroupDistribution("    GROUP PROFILE",t.groupByType[i]);
            printLayout("    LAYOUT",t.layoutByType[i]);
        }
    }
    private static void printStats(String label,Stats s){System.out.printf("  %-14s n=%d area=%.1fkm2 perimeter=%.1fkm circularity=%.3f aspect=%.3f radialStd=%.4f%n",label,s.n,s.mean(s.area),s.mean(s.perimeter),s.mean(s.circularity),s.mean(s.aspect),s.mean(s.radialStd));}
    private static void printGroupDistribution(String label,Distribution d){
        System.out.printf("%s n=%d components P10/med/P90=%.0f/%.0f/%.0f aspect=%.3f/%.3f/%.3f circularity=%.3f/%.3f/%.3f radialStd=%.4f/%.4f/%.4f area=%.1f/%.1f/%.1fkm2%n",
            label,d.n,d.p(d.components,.10),d.p(d.components,.50),d.p(d.components,.90),
            d.p(d.aspect,.10),d.p(d.aspect,.50),d.p(d.aspect,.90),
            d.p(d.circularity,.10),d.p(d.circularity,.50),d.p(d.circularity,.90),
            d.p(d.radialStd,.10),d.p(d.radialStd,.50),d.p(d.radialStd,.90),
            d.p(d.area,.10),d.p(d.area,.50),d.p(d.area,.90));
    }
    private static void printLayout(String label,LayoutDistribution d){
        System.out.printf("%s n=%d spanAlong=%.3f/%.3f/%.3f spanAcross=%.3f/%.3f/%.3f nearestCenter=%.3f/%.3f/%.3f nearestPairEdgeGap=%.3f/%.3f/%.3f minPairEdgeGap=%.3f/%.3f/%.3f overlapGroups=%.2f%% sizeRatio=%.3f/%.3f/%.3f sagitta=%.3f/%.3f/%.3f (edge gaps use sampled polygons; normalized by sqrt(group area))%n",
            label,d.n,d.p(d.spanAlong,.10),d.p(d.spanAlong,.50),d.p(d.spanAlong,.90),
            d.p(d.spanAcross,.10),d.p(d.spanAcross,.50),d.p(d.spanAcross,.90),
            d.p(d.nearest,.10),d.p(d.nearest,.50),d.p(d.nearest,.90),
            d.p(d.nearestEdgeGap,.10),d.p(d.nearestEdgeGap,.50),d.p(d.nearestEdgeGap,.90),
            d.p(d.minEdgeGap,.10),d.p(d.minEdgeGap,.50),d.p(d.minEdgeGap,.90),
            d.n==0?0:100.0*d.overlapGroups/d.n,
            d.p(d.sizeRatio,.10),d.p(d.sizeRatio,.50),d.p(d.sizeRatio,.90),
            d.p(d.sagitta,.10),d.p(d.sagitta,.50),d.p(d.sagitta,.90));
    }
    private static final class LayoutDistribution{
        int n,overlapGroups; final List<Double> spanAlong=new ArrayList<>(),spanAcross=new ArrayList<>(),nearest=new ArrayList<>(),nearestEdgeGap=new ArrayList<>(),minEdgeGap=new ArrayList<>(),sizeRatio=new ArrayList<>(),sagitta=new ArrayList<>();
        void add(List<Shape> shapes,double ax,double az,double tx,double tz){
            int k=shapes.size(); double area=shapes.stream().mapToDouble(v->v.area).sum(); double norm=Math.sqrt(Math.max(area,1e-9));
            double nx=-tz,nz=tx,minA=Double.POSITIVE_INFINITY,maxA=Double.NEGATIVE_INFINITY,minC=Double.POSITIVE_INFINITY,maxC=Double.NEGATIVE_INFINITY,near=Double.POSITIVE_INFINITY,nearestEdge=0,minEdge=Double.POSITIVE_INFINITY; int overlaps=0;
            double[] along=new double[k],across=new double[k];
            double minRadius=Double.POSITIVE_INFINITY,maxRadius=0;
            for(Shape shape:shapes){double r=Math.sqrt(shape.area/Math.PI);minRadius=Math.min(minRadius,r);maxRadius=Math.max(maxRadius,r);}
            for(int i=0;i<k;i++){Shape a=shapes.get(i);double dx=(a.x-ax)/1000.0,dz=(a.z-az)/1000.0;along[i]=dx*tx+dz*tz;across[i]=dx*nx+dz*nz;minA=Math.min(minA,along[i]);maxA=Math.max(maxA,along[i]);minC=Math.min(minC,across[i]);maxC=Math.max(maxC,across[i]);
                for(int j=0;j<i;j++){Shape b=shapes.get(j);double distance=Math.hypot((a.x-b.x)/1000.0,(a.z-b.z)/1000.0);PairGeometry pair=pairGeometry(a,b);double edge=pair.distanceKm;if(pair.overlap)overlaps++;if(distance<near){near=distance;nearestEdge=edge;}minEdge=Math.min(minEdge,edge);}}
            double sag=0;
            if(k==4){Shape first=shapes.get(0),last=shapes.get(k-1);double dx=last.x-first.x,dz=last.z-first.z,len=Math.hypot(dx,dz);if(len>0){for(int i=1;i<k-1;i++){Shape q=shapes.get(i);double cross=Math.abs(dx*(q.z-first.z)-dz*(q.x-first.x));sag=Math.max(sag,cross/len/1000.0);}}}
            n++;if(overlaps>0)overlapGroups++;spanAlong.add((maxA-minA)/norm);spanAcross.add((maxC-minC)/norm);nearest.add((Double.isFinite(near)?near:0)/norm);nearestEdgeGap.add((Double.isFinite(near)?nearestEdge:0)/norm);minEdgeGap.add((Double.isFinite(minEdge)?minEdge:0)/norm);sizeRatio.add(minRadius>0?maxRadius/minRadius:0);sagitta.add(sag/norm);
        }
        void merge(LayoutDistribution x){n+=x.n;overlapGroups+=x.overlapGroups;spanAlong.addAll(x.spanAlong);spanAcross.addAll(x.spanAcross);nearest.addAll(x.nearest);nearestEdgeGap.addAll(x.nearestEdgeGap);minEdgeGap.addAll(x.minEdgeGap);sizeRatio.addAll(x.sizeRatio);sagitta.addAll(x.sagitta);}
        double p(List<Double> v,double q){if(v.isEmpty())return 0;List<Double>a=new ArrayList<>(v);Collections.sort(a);int i=(int)Math.ceil(q*a.size())-1;return a.get(Math.max(0,Math.min(a.size()-1,i)));}
    }
    private static final class Distribution{
        int n; final List<Double> components=new ArrayList<>(),aspect=new ArrayList<>(),circularity=new ArrayList<>(),radialStd=new ArrayList<>(),area=new ArrayList<>();
        void add(List<Shape> shapes){double a=0,b=0,c=0,d=0;for(Shape s:shapes){a+=s.area;b+=s.aspect;c+=s.circularity;d+=s.radialStd;}int k=shapes.size();n++;components.add((double)k);aspect.add(b/k);circularity.add(c/k);radialStd.add(d/k);area.add(a);}
        void merge(Distribution x){n+=x.n;components.addAll(x.components);aspect.addAll(x.aspect);circularity.addAll(x.circularity);radialStd.addAll(x.radialStd);area.addAll(x.area);}
        double p(List<Double> values,double q){if(values.isEmpty())return 0;List<Double> v=new ArrayList<>(values);Collections.sort(v);int i=(int)Math.ceil(q*v.size())-1;return v.get(Math.max(0,Math.min(v.size()-1,i)));}
    }
    private static final class Stats{int n;double area,perimeter,circularity,aspect,radialStd;void add(Shape s){n++;area+=s.area;perimeter+=s.perimeter;circularity+=s.circularity;aspect+=s.aspect;radialStd+=s.radialStd;}void merge(Stats s){n+=s.n;area+=s.area;perimeter+=s.perimeter;circularity+=s.circularity;aspect+=s.aspect;radialStd+=s.radialStd;}double mean(double x){return n==0?0:x/n;}}
    private static final class Totals{
        int groups,components,groupAspectCount;int[] types=new int[3];double groupArea,groupAspectSum;Stats all=new Stats();Stats[] byType={new Stats(),new Stats(),new Stats()};
        Distribution groupAll=new Distribution();Distribution[] groupByType={new Distribution(),new Distribution(),new Distribution()};
        LayoutDistribution layoutAll=new LayoutDistribution();LayoutDistribution[] layoutByType={new LayoutDistribution(),new LayoutDistribution(),new LayoutDistribution()};
        void merge(Totals t){groups+=t.groups;components+=t.components;groupArea+=t.groupArea;groupAspectSum+=t.groupAspectSum;groupAspectCount+=t.groupAspectCount;all.merge(t.all);groupAll.merge(t.groupAll);layoutAll.merge(t.layoutAll);for(int i=0;i<3;i++){types[i]+=t.types[i];byType[i].merge(t.byType[i]);groupByType[i].merge(t.groupByType[i]);layoutByType[i].merge(t.layoutByType[i]);}}
    }
    private record Shape(double area,double perimeter,double circularity,double aspect,double radialStd,double x,double z,double[] px,double[] pz){ Shape scaled(double f,double ax,double az){double[] sx=new double[px.length],sz=new double[pz.length];for(int i=0;i<px.length;i++){sx[i]=ax+(px[i]-ax)*f;sz[i]=az+(pz[i]-az)*f;}return new Shape(area*f*f,perimeter*f,circularity,aspect,radialStd,ax+(x-ax)*f,az+(z-az)*f,sx,sz); } Shape withCenterSpacing(double f,double ax,double az){double nx=ax+(x-ax)*f,nz=az+(z-az)*f,dx=nx-x,dz=nz-z;return withCenterOffset(dx,dz);} Shape withCenterOffset(double dx,double dz){double[] sx=new double[px.length],sz=new double[pz.length];for(int i=0;i<px.length;i++){sx[i]=px[i]+dx;sz[i]=pz[i]+dz;}return new Shape(area,perimeter,circularity,aspect,radialStd,x+dx,z+dz,sx,sz);} }
    private record Variant(String label,double hotspotSpacing,double trenchSpacing,double ridgeSpacing,double ridgeWave){
        double spacing(int type){return type==0?hotspotSpacing:type==1?trenchSpacing:ridgeSpacing;}
        @Override public String toString(){return label+"[H="+hotspotSpacing+",T="+trenchSpacing+",R="+ridgeSpacing+",ridgeWave="+ridgeWave+"]";}
    }
    private record PairGeometry(double distanceKm,boolean overlap){}
}
