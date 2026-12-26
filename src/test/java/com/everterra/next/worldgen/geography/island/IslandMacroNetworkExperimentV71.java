package com.everterra.next.worldgen.geography.island;

import com.everterra.next.worldgen.geography.GeographyConfig;
import com.everterra.next.worldgen.geography.GeographyEngine;
import com.everterra.next.worldgen.geography.ocean.TectonicPlateGenerator;
import java.util.*;

/** V71 diagnostic only: validate V69 gap candidates along the full corridor and by tangent. */
public final class IslandMacroNetworkExperimentV71 {
    private static final long CELL=0x243F6A8885A308D3L, SHAPE=0x13198A2E03707344L,
            CAND=0x082EFA98EC4E6C89L, MODE=0x452821E638D01377L, TECT=0x6A09E667F3BCC909L;
    private static final long[] SEEDS={20261126L,20261201L,31415926L,27182818L,16180339L,86753090L};
    private static final int MIN=-80,MAX=80,CANDIDATES=24,MAX_GENERATED=6000,MAX_ADDITIONS=2000;
    private static final double VALID=.025,CONNECT=600,DUP=250,MAX_PAIR=2400,NN_MAX=3000,
            PATH_STEP=50,PATH_PASS=.80,LOCAL_WINDOW=200,LOCAL_STEP=25,LOCAL_ALIGN_PASS=.80,CONTINUITY_PASS=45;
    private static final double[] FRACTIONS={.25,.50,.75},RADII={400,600,800,1000};
    private IslandMacroNetworkExperimentV71(){}

    public static void main(String[] args){
        GeographyConfig cfg=GeographyConfig.defaults();
        List<Anchor> pb=new ArrayList<>(),pa=new ArrayList<>(),pp=new ArrayList<>(),ps=new ArrayList<>();
        System.out.println("ISLAND MACRO NETWORK EXPERIMENT V71");
        System.out.println("V69 GAP CANDIDATES: FULL-PATH VALIDITY + PATH-LOCAL TANGENT COHERENCE + RADIUS SWEEP");
        System.out.printf(Locale.ROOT,"connect=%.0fkm pathStep=%.0fkm pathPass=%.2f localWindow=%.0fkm localStep=%.0fkm alignPass=%.2f continuityP90<=%.0fdeg%n",CONNECT,PATH_STEP,PATH_PASS,LOCAL_WINDOW,LOCAL_STEP,LOCAL_ALIGN_PASS,CONTINUITY_PASS);
        System.out.println("Diagnostic only; production source unchanged.");
        for(long seed:SEEDS){
            List<Anchor> base=sample(seed,cfg);
            Generated g=generate(seed,cfg,base);
            List<Anchor> all=bridge(base,g.all),path=bridge(base,g.path),strict=bridge(base,g.strict);
            pb.addAll(base);pa.addAll(all);pp.addAll(path);ps.addAll(strict);
            System.out.printf(Locale.ROOT,"%n===== SEED %d =====%n",seed);
            report("BASELINE",base);report("V69_POINT_VALID",all);report("V71_PATH_VALID",path);report("V71_PATH_AND_LOCAL_TANGENT",strict);
            System.out.printf(Locale.ROOT,"GEN pairs=%d inRange=%d raw=%d duplicate=%d samples=%d pointValid=%d pathTested=%d pathPass=%d localTangentPass=%d generated=%d/%d/%d capped=%s%n",
                    g.pairs,g.inRange,g.raw,g.duplicate,g.samples,g.valid,g.tested,g.pathPass,g.localTangentPass,g.all.size(),g.path.size(),g.strict.size(),g.capped);
            System.out.printf(Locale.ROOT,"PATH_RATIO p10/p50/p90=%.3f/%.3f/%.3f LOCAL_ALIGN_RATIO p50=%.3f LOCAL_ERROR_P90=%.1fdeg FIELD_TURN_P90=%.1fdeg%n",
                    pct(g.ratios,.1),pct(g.ratios,.5),pct(g.ratios,.9),pct(g.alignRatios,.5),pct(g.localP90,.9),pct(g.continuityP90,.9));
            radii("BASELINE",base);radii("V69_POINT_VALID",all);radii("V71_PATH_VALID",path);radii("V71_PATH_AND_LOCAL_TANGENT",strict);
        }
        System.out.println("\n===== POOLED (NO CROSS-SEED EDGES) =====");
        report("BASELINE",pb);report("V69_POINT_VALID",pa);report("V71_PATH_VALID",pp);report("V71_PATH_AND_LOCAL_TANGENT",ps);
        radii("BASELINE",pb);radii("V69_POINT_VALID",pa);radii("V71_PATH_VALID",pp);radii("V71_PATH_AND_LOCAL_TANGENT",ps);
        System.out.println("V71 COMPLETE");
    }

    private static List<Anchor> sample(long seed,GeographyConfig cfg){
        GeographyEngine e=new GeographyEngine(seed,cfg);
        TectonicPlateGenerator t=tectonic(e,cfg);long islandSeed=e.seeds().islandSeed();
        double cellSize=cfg.islandSizeKm()*1000*2.8;List<Anchor> out=new ArrayList<>();
        for(long z=MIN;z<=MAX;z++)for(long x=MIN;x<=MAX;x++){
            long h=hash(islandSeed^CELL,x,z);if(unit(h)>=cfg.islandDensity())continue;
            long sh=hash(h^SHAPE,x,z);double mode=unit(hash(sh^MODE,x,z));if(mode<.5)continue;
            Type type=mode<.8?Type.TRENCH:Type.RIDGE;Candidate best=null;
            for(int c=0;c<CANDIDATES;c++){
                double px=(x+.08+unit(hash(sh^CAND^0xD1B54A32D192ED03L,x+c,z-c))*.84)*cellSize;
                double pz=(z+.08+unit(hash(sh^CAND^0x94D049BB133111EBL,x+c,z-c))*.84)*cellSize;
                Candidate v=evaluate(t,type,px,pz);if(v!=null&&(best==null||v.score>best.score))best=v;
            }
            if(best!=null)out.add(new Anchor(seed,x,z,type,best.x,best.z,best.tx,best.tz,best.score));
        }return out;
    }

    private static Generated generate(long seed,GeographyConfig cfg,List<Anchor> base){
        GeographyEngine e=new GeographyEngine(seed,cfg);TectonicPlateGenerator t=tectonic(e,cfg);
        Components graph=components(base,CONNECT);Set<Long> seen=new HashSet<>();
        List<Anchor> all=new ArrayList<>(),path=new ArrayList<>(),strict=new ArrayList<>();
        List<Double> ratios=new ArrayList<>(),alignRatios=new ArrayList<>(),localP90=new ArrayList<>(),continuityP90=new ArrayList<>();
        int pairs=0,inRange=0,raw=0,dup=0,samples=0,valid=0,tested=0,pathPass=0,localTangentPass=0;boolean capped=false;
        outer:for(Type type:Type.values())for(int i=0;i<base.size();i++){
            Anchor a=base.get(i);if(a.type!=type)continue;
            for(int j=i+1;j<base.size();j++){
                Anchor b=base.get(j);if(b.type!=type||graph.root[i]==graph.root[j])continue;pairs++;
                double dx=b.x-a.x,dz=b.z-a.z,dist=Math.hypot(dx,dz)/1000;
                if(dist<=CONNECT||dist>MAX_PAIR)continue;inRange++;
                double ratio=pathValidity(t,type,a.x,a.z,b.x,b.z);
                for(double f:FRACTIONS){
                    raw++;double x=a.x+dx*f,z=a.z+dz*f;
                    if(!seen.add(posKey(x,z,type)))continue;
                    if(nearest(x,z,type,base)<DUP){dup++;continue;}samples++;
                    Candidate c=evaluate(t,type,x,z);if(c==null)continue;valid++;tested++;ratios.add(ratio);
                    TangentAudit audit=auditLocalTangents(t,type,a.x,a.z,b.x,b.z,x,z,c.tx,c.tz);
                    alignRatios.add(audit.alignedRatio);localP90.add(audit.errorP90);continuityP90.add(audit.continuityP90);
                    Anchor n=new Anchor(seed,Long.MIN_VALUE+all.size(),Long.MAX_VALUE-all.size(),type,c.x,c.z,c.tx,c.tz,c.score);
                    all.add(n);
                    if(ratio>=PATH_PASS){pathPass++;path.add(n);
                        if(audit.alignedRatio>=LOCAL_ALIGN_PASS && audit.continuityP90<=CONTINUITY_PASS){localTangentPass++;strict.add(n);}}
                    if(all.size()>=MAX_GENERATED){capped=true;break outer;}
                }
            }
        }
        return new Generated(all,path,strict,pairs,inRange,raw,dup,samples,valid,tested,pathPass,localTangentPass,capped,ratios,alignRatios,localP90,continuityP90);
    }

    private static double pathValidity(TectonicPlateGenerator t,Type type,double ax,double az,double bx,double bz){
        double length=Math.hypot(bx-ax,bz-az);int steps=Math.max(1,(int)Math.ceil(length/(PATH_STEP*1000)));
        int valid=0;for(int k=0;k<=steps;k++){double f=(double)k/steps;
            TectonicPlateGenerator.Sample s=t.sample((int)Math.round(ax+(bx-ax)*f),(int)Math.round(az+(bz-az)*f));
            if(clamp(type==Type.RIDGE?s.ridgeFactor():s.trenchFactor())>=VALID)valid++;
        }return (double)valid/(steps+1);
    }
    /**
     * Samples the tectonic boundary tangent field in a +/-200 km corridor window
     * around the candidate. Tangents are unoriented axes, so 0 and 180 degrees
     * are equivalent. Also measures adjacent-field turning along the local window.
     */
    private static TangentAudit auditLocalTangents(TectonicPlateGenerator t,Type type,
            double ax,double az,double bx,double bz,double candidateX,double candidateZ,
            double candidateTx,double candidateTz){
        double dx=bx-ax,dz=bz-az,length=Math.hypot(dx,dz);
        if(length<1.0)return new TangentAudit(0,Double.NaN,Double.NaN,0);
        double ux=dx/length,uz=dz/length;
        double candidateAlong=(candidateX-ax)*ux+(candidateZ-az)*uz;
        List<Double> errors=new ArrayList<>(),turns=new ArrayList<>();
        Set<Long> visited=new HashSet<>();
        double previousTx=0,previousTz=0;boolean havePrevious=false;
        int aligned=0,steps=(int)Math.floor(LOCAL_WINDOW/LOCAL_STEP);
        for(int k=-steps;k<=steps;k++){
            if(k==0)continue;
            double along=Math.max(0,Math.min(length,candidateAlong+k*LOCAL_STEP*1000.0));
            double px=ax+ux*along,pz=az+uz*along;
            // Clamping can map multiple offsets to an endpoint; sample each location once.
            if(!visited.add(Math.round(along)))continue;
            TectonicPlateGenerator.Sample sample=t.sample((int)Math.round(px),(int)Math.round(pz));
            double factor=clamp(type==Type.RIDGE?sample.ridgeFactor():sample.trenchFactor());
            if(factor<VALID)continue;
            double tx=-sample.boundaryNormalZ(),tz=sample.boundaryNormalX(),norm=Math.hypot(tx,tz);
            if(norm<1e-12)continue;
            tx/=norm;tz/=norm;
            double error=axisError(candidateTx,candidateTz,tx,tz);
            errors.add(error);if(error<=45.0)aligned++;
            if(havePrevious)turns.add(axisError(previousTx,previousTz,tx,tz));
            previousTx=tx;previousTz=tz;havePrevious=true;
        }
        double ratio=errors.isEmpty()?0:(double)aligned/errors.size();
        return new TangentAudit(ratio,pct(errors,.90),pct(turns,.90),errors.size());
    }

    private static Candidate evaluate(TectonicPlateGenerator t,Type type,double x,double z){
        TectonicPlateGenerator.Sample s=t.sample((int)Math.round(x),(int)Math.round(z));
        double score=clamp(type==Type.RIDGE?s.ridgeFactor():s.trenchFactor());if(score<VALID)return null;
        double tx=-s.boundaryNormalZ(),tz=s.boundaryNormalX(),len=Math.hypot(tx,tz);
        if(len>1e-12){tx/=len;tz/=len;}else{tx=1;tz=0;}return new Candidate(x,z,score,tx,tz);
    }
    private static List<Anchor> bridge(List<Anchor> base,List<Anchor> candidates){
        List<Anchor> selected=new ArrayList<>(base),pool=new ArrayList<>();
        for(Anchor c:candidates)if(nearest(c.x,c.z,c.type,base)>DUP)pool.add(c);
        for(int added=0;added<MAX_ADDITIONS;){
            Components g=components(selected,CONNECT);Anchor best=null;int bt=1,bn=0;double bs=Double.POSITIVE_INFINITY;
            for(Anchor c:pool){Set<Integer> touched=new HashSet<>();int neighbors=0;double sum=0;
                for(int i=0;i<selected.size();i++){Anchor a=selected.get(i);if(a.type!=c.type)continue;
                    double d=dist(c.x,c.z,a.x,a.z)/1000;if(d<=CONNECT){touched.add(g.root[i]);neighbors++;sum+=d;}}
                if(touched.size()<2)continue;
                if(touched.size()>bt||(touched.size()==bt&&neighbors>bn)||(touched.size()==bt&&neighbors==bn&&sum<bs)){
                    best=c;bt=touched.size();bn=neighbors;bs=sum;}
            }if(best==null)break;selected.add(best);pool.remove(best);added++;
        }return selected;
    }
    private static void radii(String name,List<Anchor> a){
        System.out.println("RADIUS "+name);
        for(double r:RADII){Metrics m=measure(a,r);System.out.printf(Locale.ROOT,"  %.0fkm components=%d isolated=%d largest=%d%n",r,m.components,m.isolated,m.largest);}
    }
    private static Components components(List<Anchor> a,double radius){
        int n=a.size();int[] p=new int[n],s=new int[n];for(int i=0;i<n;i++){p[i]=i;s[i]=1;}
        for(int i=0;i<n;i++)for(int j=i+1;j<n;j++)if(a.get(i).type==a.get(j).type&&dist(a.get(i).x,a.get(i).z,a.get(j).x,a.get(j).z)<=radius*1000)union(p,s,i,j);
        int[] root=new int[n];for(int i=0;i<n;i++)root[i]=find(p,i);return new Components(root,roots(root));
    }
    private static Metrics measure(List<Anchor> a,double radius){
        int n=a.size();int[] p=new int[n],s=new int[n],degree=new int[n];for(int i=0;i<n;i++){p[i]=i;s[i]=1;}
        List<Double> nn=new ArrayList<>();int over6=0,over12=0,no=0;
        for(int i=0;i<n;i++){double best=Double.POSITIVE_INFINITY;Anchor x=a.get(i);
            for(int j=0;j<n;j++)if(i!=j&&a.get(j).type==x.type){double d=dist(x.x,x.z,a.get(j).x,a.get(j).z)/1000;
                if(d<best)best=d;if(j>i&&d<=radius){union(p,s,i,j);degree[i]++;degree[j]++;}}
            if(Double.isFinite(best)&&best<=NN_MAX){nn.add(best);if(best>600)over6++;if(best>1200)over12++;}else no++;
        }int isolated=0;for(int d:degree)if(d==0)isolated++;
        return new Metrics(nn,rootsFrom(p),isolated,largest(p,s),over6,over12,no);
    }
    private static void report(String label,List<Anchor> a){
        Metrics m=measure(a,CONNECT);int ridge=0;for(Anchor x:a)if(x.type==Type.RIDGE)ridge++;
        System.out.printf(Locale.ROOT,"%s anchors=%d ridge=%d trench=%d NN_p50/p95=%.1f/%.1fkm >600=%d >1200=%d noNN3Mm=%d components=%d isolated=%d largest=%d%n",
                label,a.size(),ridge,a.size()-ridge,pct(m.nn,.5),pct(m.nn,.95),m.over600,m.over1200,m.noNeighbor,m.components,m.isolated,m.largest);
    }
    private static TectonicPlateGenerator tectonic(GeographyEngine e,GeographyConfig c){return new TectonicPlateGenerator(e.seeds().oceanSeed()^TECT,c.oceanBasinSizeKm()*1000*.62);}
    private static double nearest(double x,double z,Type t,List<Anchor>a){double b=Double.POSITIVE_INFINITY;for(Anchor n:a)if(n.type==t)b=Math.min(b,dist(x,z,n.x,n.z)/1000);return b;}
    private static double axisError(double ax,double az,double bx,double bz){return Math.toDegrees(Math.acos(Math.max(-1,Math.min(1,Math.abs(ax*bx+az*bz)))));}
    private static long posKey(double x,double z,Type t){return mix(Math.round(x/1000)*0x9E3779B97F4A7C15L^Math.round(z/1000)*0xC2B2AE3D27D4EB4FL^t.ordinal());}
    private static int roots(int[]r){Set<Integer>s=new HashSet<>();for(int x:r)s.add(x);return s.size();}
    private static int rootsFrom(int[]p){Set<Integer>s=new HashSet<>();for(int i=0;i<p.length;i++)s.add(find(p,i));return s.size();}
    private static int largest(int[]p,int[]s){int m=0;for(int i=0;i<p.length;i++)if(find(p,i)==i)m=Math.max(m,s[i]);return m;}
    private static int find(int[]p,int x){while(p[x]!=x){p[x]=p[p[x]];x=p[x];}return x;}
    private static void union(int[]p,int[]s,int a,int b){a=find(p,a);b=find(p,b);if(a==b)return;if(s[a]<s[b]){int t=a;a=b;b=t;}p[b]=a;s[a]+=s[b];}
    private static double dist(double x,double z,double xx,double zz){return Math.hypot(x-xx,z-zz);}
    private static double pct(List<Double>v,double q){if(v.isEmpty())return Double.NaN;double[]a=v.stream().mapToDouble(Double::doubleValue).toArray();Arrays.sort(a);return a[Math.max(0,Math.min(a.length-1,(int)Math.ceil(q*a.length)-1))];}
    private static double clamp(double v){return Math.max(0,Math.min(1,v));}
    private static long hash(long b,long x,long z){return mix(b^(x*0x9E3779B97F4A7C15L)^(z*0xC2B2AE3D27D4EB4FL));}
    private static long mix(long v){v=(v^(v>>>30))*0xBF58476D1CE4E5B9L;v=(v^(v>>>27))*0x94D049BB133111EBL;return v^(v>>>31);}
    private static double unit(long v){return(v>>>11)*0x1.0p-53;}
    private enum Type{RIDGE,TRENCH}
    private record Candidate(double x,double z,double score,double tx,double tz){}
    private record Anchor(long seed,long cx,long cz,Type type,double x,double z,double tx,double tz,double score){}
    private record Components(int[]root,int count){}
    private record Metrics(List<Double>nn,int components,int isolated,int largest,int over600,int over1200,int noNeighbor){}
    private record TangentAudit(double alignedRatio,double errorP90,double continuityP90,int samples){}
    private record Generated(List<Anchor>all,List<Anchor>path,List<Anchor>strict,int pairs,int inRange,int raw,int duplicate,int samples,int valid,int tested,int pathPass,int localTangentPass,boolean capped,List<Double>ratios,List<Double>alignRatios,List<Double>localP90,List<Double>continuityP90){}
}
