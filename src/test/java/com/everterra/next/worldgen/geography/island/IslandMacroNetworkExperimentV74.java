package com.everterra.next.worldgen.geography.island;

import com.everterra.next.worldgen.geography.GeographyConfig;
import com.everterra.next.worldgen.geography.GeographyEngine;
import com.everterra.next.worldgen.geography.ocean.TectonicPlateGenerator;
import java.util.*;

/** V74 diagnostic only: audit topology and spatial structure of V72 multi-hop chains. */
public final class IslandMacroNetworkExperimentV74 {
    private static final long CELL=0x243F6A8885A308D3L, SHAPE=0x13198A2E03707344L,
            CAND=0x082EFA98EC4E6C89L, MODE=0x452821E638D01377L, TECT=0x6A09E667F3BCC909L;
    private static final long[] SEEDS={20261126L,20261201L,31415926L,27182818L,16180339L,86753090L};
    private static final int MIN=-80,MAX=80,CANDIDATES=24,MAX_GENERATED=6000,MAX_ADDITIONS=2000;
    private static final double VALID=.025,CONNECT=600,DUP=250,MAX_PAIR=2400,NN_MAX=3000,
            PATH_STEP=50,PATH_PASS=.80,LOCAL_WINDOW=200,LOCAL_STEP=25,LOCAL_ALIGN_PASS=.80,CONTINUITY_PASS=45;
    private static final double[] FRACTIONS={.25,.50,.75},RADII={400,600,800,1000};
    private static final double MIN_LONG_GAP=1200,MAX_LONG_GAP=5000,MAX_HOP=400,
            SEARCH_SIDE=250,SEARCH_ALONG=100,SEARCH_STEP=50,MAX_AXIS_ERROR=45;
    private static final int MAX_LONG_PAIRS=2500,MAX_CHAINS=1200;
    private static int lastAcceptedChains=0;
    private IslandMacroNetworkExperimentV74(){}

    public static void main(String[] args){
        GeographyConfig cfg=GeographyConfig.defaults();
        List<Anchor> pooledBase=new ArrayList<>(),pooledV69=new ArrayList<>(),pooledV72=new ArrayList<>();
        AuditTotals pooledAudit=new AuditTotals();
        TopologyTotals pooledTopology=new TopologyTotals();
        System.out.println("ISLAND MACRO NETWORK EXPERIMENT V74");
        System.out.println("V72 CHAIN TOPOLOGY AUDIT | DIAGNOSTIC ONLY");
        System.out.printf(Locale.ROOT,
                "connect=%.0fkm longGap=[%.0f,%.0f]km targetHop<=%.0fkm lateralSearch=%.0fkm step=%.0fkm valid>=%.3f tangent<=%.0fdeg%n",
                CONNECT,MIN_LONG_GAP,MAX_LONG_GAP,MAX_HOP,SEARCH_SIDE,SEARCH_STEP,VALID,MAX_AXIS_ERROR);
        System.out.println("V69/V72 comparators retained; production source unchanged.");
        for(long seed:SEEDS){
            List<Anchor> base=sample(seed,cfg);
            Generated v69=generateV69(seed,cfg,base);
            List<Anchor> v69Graph=bridge(base,v69.all);
            ChainResult chain=generateChains(seed,cfg,base);
            pooledAudit.add(chain.audit);
            TopologyTotals topology=auditTopology(base,chain.chains);
            pooledTopology.add(topology);
            List<Anchor> v72Graph=applyChains(base,chain.chains);
            pooledBase.addAll(base);pooledV69.addAll(v69Graph);pooledV72.addAll(v72Graph);
            System.out.printf(Locale.ROOT,"%n===== SEED %d =====%n",seed);
            report("BASELINE",base);
            report("V69_POINT_BRIDGE",v69Graph);
            report("V72_MULTI_HOP_CHAIN",v72Graph);
            System.out.printf(Locale.ROOT,
                    "V69 generated=%d acceptedBridgeAnchors=%d | V72 examinedPairs=%d eligiblePairs=%d builtChains=%d rejectedNoPath=%d rejectedDuplicate=%d acceptedChains=%d addedNodes=%d capped=%s%n",
                    v69.all.size(),v69Graph.size()-base.size(),chain.pairsExamined,chain.eligiblePairs,
                    chain.builtChains,chain.noPath,chain.duplicateRejected,lastAcceptedChains,
                    v72Graph.size()-base.size(),chain.capped);
            printAudit("V73_CHAIN_QUALITY",chain.audit);
            printTopology("V74_CHAIN_TOPOLOGY",topology);
            radii("BASELINE",base);radii("V69_POINT_BRIDGE",v69Graph);radii("V72_MULTI_HOP_CHAIN",v72Graph);
        }
        System.out.println("\n===== POOLED (NO CROSS-SEED EDGES) =====");
        report("BASELINE",pooledBase);report("V69_POINT_BRIDGE",pooledV69);report("V72_MULTI_HOP_CHAIN",pooledV72);
        radii("BASELINE",pooledBase);radii("V69_POINT_BRIDGE",pooledV69);radii("V72_MULTI_HOP_CHAIN",pooledV72);
        printAudit("POOLED_V73_CHAIN_QUALITY",pooledAudit);
        printTopology("POOLED_V74_CHAIN_TOPOLOGY",pooledTopology);
        System.out.println("V74 COMPLETE");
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

    private static Generated generateV69(long seed,GeographyConfig cfg,List<Anchor> base){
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

    /**
     * V72: enumerate nearest inter-component anchor pairs with long gaps, then
     * construct a sequence of tectonically valid intermediate nodes. Each hop
     * must be <= MAX_HOP and each candidate tangent must follow the endpoint
     * corridor as an undirected axis.
     */
    private static ChainResult generateChains(long seed,GeographyConfig cfg,List<Anchor> base){
        GeographyEngine engine=new GeographyEngine(seed,cfg);
        TectonicPlateGenerator tect=tectonic(engine,cfg);
        Components graph=components(base,CONNECT);
        List<LongPair> pairs=new ArrayList<>();
        int examined=0;
        for(Type type:Type.values()){
            for(int i=0;i<base.size();i++){
                Anchor a=base.get(i);if(a.type!=type)continue;
                for(int j=i+1;j<base.size();j++){
                    Anchor b=base.get(j);if(b.type!=type||graph.root[i]==graph.root[j])continue;
                    examined++;
                    double d=dist(a.x,a.z,b.x,b.z)/1000.0;
                    if(d>=MIN_LONG_GAP&&d<=MAX_LONG_GAP)pairs.add(new LongPair(i,j,d));
                }
            }
        }
        pairs.sort(Comparator.comparingDouble(LongPair::distanceKm));
        if(pairs.size()>MAX_LONG_PAIRS)pairs=new ArrayList<>(pairs.subList(0,MAX_LONG_PAIRS));

        List<List<Anchor>> chains=new ArrayList<>();
        int built=0,noPath=0,duplicateRejected=0;
        boolean capped=false;
        AuditTotals audit=new AuditTotals();
        Set<Long> generatedKeys=new HashSet<>();
        for(LongPair pair:pairs){
            if(built>=MAX_CHAINS){capped=true;break;}
            Anchor a=base.get(pair.a),b=base.get(pair.b);
            List<Anchor> chain=buildChain(seed,tect,a,b,generatedKeys);
            if(chain==null){noPath++;continue;}
            boolean duplicate=false;
            for(Anchor node:chain){
                if(nearest(node.x,node.z,node.type,base)<DUP){duplicate=true;break;}
            }
            if(duplicate){duplicateRejected++;continue;}
            audit.add(auditChain(tect,a,b,chain));
            chains.add(chain);built++;
        }
        return new ChainResult(chains,examined,pairs.size(),built,noPath,duplicateRejected,0,capped,audit);
    }


    /** Audit every complete chain, including both endpoint segments. */
    private static ChainAudit auditChain(TectonicPlateGenerator tect,Anchor a,Anchor b,List<Anchor> chain){
        List<Anchor> path=new ArrayList<>();path.add(a);path.addAll(chain);path.add(b);
        double endpoint=dist(a.x,a.z,b.x,b.z),pathLength=0,maxHop=0;
        int valid=0,total=0,axisGood=0,axisTotal=0;
        List<Double> axisErrors=new ArrayList<>(),turns=new ArrayList<>();
        double prevTx=0,prevTz=0;boolean havePrev=false;
        for(int i=1;i<path.size();i++){
            Anchor p=path.get(i-1),q=path.get(i);
            double dx=q.x-p.x,dz=q.z-p.z,seg=Math.hypot(dx,dz);
            pathLength+=seg;maxHop=Math.max(maxHop,seg);
            int steps=Math.max(1,(int)Math.ceil(seg/(25_000.0)));
            for(int k=0;k<=steps;k++){
                if(i>1 && k==0) continue;
                double f=(double)k/steps;
                double x=p.x+dx*f,z=p.z+dz*f;
                TectonicPlateGenerator.Sample sm=tect.sample((int)Math.round(x),(int)Math.round(z));
                double factor=clamp(a.type==Type.RIDGE?sm.ridgeFactor():sm.trenchFactor());
                total++;if(factor>=VALID)valid++;
                if(factor<VALID)continue;
                double tx=-sm.boundaryNormalZ(),tz=sm.boundaryNormalX(),n=Math.hypot(tx,tz);
                if(n<1e-12)continue;tx/=n;tz/=n;
                if(havePrev)turns.add(axisError(prevTx,prevTz,tx,tz));
                prevTx=tx;prevTz=tz;havePrev=true;
            }
        }
        // Compare each generated node's stored tangent to the local boundary field
        // in a +/-100 km window along the actual polyline.
        for(int i=0;i<chain.size();i++){
            Anchor node=chain.get(i);
            Anchor left=path.get(i),right=path.get(i+2);
            double dx=right.x-left.x,dz=right.z-left.z,len=Math.hypot(dx,dz);
            if(len<1)continue;
            double ux=dx/len,uz=dz/len;
            for(int k=-4;k<=4;k++){
                double x=node.x+ux*k*25_000.0,z=node.z+uz*k*25_000.0;
                TectonicPlateGenerator.Sample sm=tect.sample((int)Math.round(x),(int)Math.round(z));
                double factor=clamp(a.type==Type.RIDGE?sm.ridgeFactor():sm.trenchFactor());
                if(factor<VALID)continue;
                double tx=-sm.boundaryNormalZ(),tz=sm.boundaryNormalX(),n=Math.hypot(tx,tz);
                if(n<1e-12)continue;tx/=n;tz/=n;
                double e=axisError(node.tx,node.tz,tx,tz);
                axisErrors.add(e);axisTotal++;if(e<=45.0)axisGood++;
            }
        }
        return new ChainAudit(chain.size(),total==0?0:(double)valid/total,
                axisTotal==0?0:(double)axisGood/axisTotal,pct(axisErrors,.90),
                pct(turns,.90),endpoint<=0?Double.NaN:pathLength/endpoint,maxHop/1000.0);
    }


    /**
     * V74 topology audit. This examines the generated chain set before the
     * atomic component-joining filter in applyChains, so crossings here are
     * candidate-network topology, not necessarily final accepted topology.
     */
    private static TopologyTotals auditTopology(List<Anchor> base,List<List<Anchor>> chains){
        TopologyTotals out=new TopologyTotals();
        out.chainCount=chains.size();
        List<Segment> segments=new ArrayList<>();
        List<Double> chainLengths=new ArrayList<>(),hopLengths=new ArrayList<>(),detours=new ArrayList<>(),nodeSpacing=new ArrayList<>();
        Map<Integer,Integer> endpointDegree=new HashMap<>();
        int attached=0,unattached=0;
        List<Anchor> generatedNodes=new ArrayList<>();
        List<Integer> generatedOwner=new ArrayList<>();

        for(int ci=0;ci<chains.size();ci++){
            List<Anchor> chain=chains.get(ci);
            if(chain.isEmpty())continue;
            Anchor first=chain.get(0),last=chain.get(chain.size()-1);
            int ai=nearestIndex(first,base,CONNECT),bi=nearestIndex(last,base,CONNECT);
            if(ai>=0){attached++;endpointDegree.merge(ai,1,Integer::sum);}else unattached++;
            if(bi>=0){attached++;endpointDegree.merge(bi,1,Integer::sum);}else unattached++;

            // The chain endpoints are the nearest base anchors actually within CONNECT.
            Anchor start=ai>=0?base.get(ai):null,end=bi>=0?base.get(bi):null;
            if(start!=null && end!=null){
                List<Anchor> path=new ArrayList<>();path.add(start);path.addAll(chain);path.add(end);
                double length=0;
                for(int k=1;k<path.size();k++){
                    Anchor p=path.get(k-1),q=path.get(k);
                    double d=dist(p.x,p.z,q.x,q.z);
                    length+=d;hopLengths.add(d/1000.0);
                    segments.add(new Segment(p.x,p.z,q.x,q.z,ci,chain.get(0).type,k-1));
                }
                double chord=dist(start.x,start.z,end.x,end.z);
                chainLengths.add(length/1000.0);
                if(chord>0)detours.add(length/chord);
            }
            for(Anchor n:chain){generatedNodes.add(n);generatedOwner.add(ci);}
        }

        out.attachedEndpoints=attached;out.unattachedEndpoints=unattached;
        out.junctionCount=0;out.maxEndpointDegree=0;
        for(int d:endpointDegree.values()){
            out.maxEndpointDegree=Math.max(out.maxEndpointDegree,d);
            if(d>=3)out.junctionCount++;
            out.endpointDegrees.add((double)d);
        }

        // Exact proper intersections; shared endpoints and collinear overlaps are
        // intentionally not counted as proper crossings.
        for(int i=0;i<segments.size();i++){
            Segment a=segments.get(i);
            for(int j=i+1;j<segments.size();j++){
                Segment b=segments.get(j);
                if(a.chainId==b.chainId && Math.abs(a.segmentIndex-b.segmentIndex)<=1)continue;
                if(a.type==b.type)out.sameTypePairs++;else out.crossTypePairs++;
                if(!bboxOverlap(a,b))continue;
                int hit=properIntersection(a,b);
                if(hit==1){if(a.type==b.type)out.sameTypeCrossings++;else out.crossTypeCrossings++;}
            }
        }

        // Nearest generated-node spacing across different chains of the same type.
        for(int i=0;i<generatedNodes.size();i++){
            Anchor a=generatedNodes.get(i);double best=Double.POSITIVE_INFINITY;
            for(int j=0;j<generatedNodes.size();j++){
                if(i==j || generatedOwner.get(i).equals(generatedOwner.get(j)))continue;
                Anchor b=generatedNodes.get(j);if(a.type!=b.type)continue;
                best=Math.min(best,dist(a.x,a.z,b.x,b.z)/1000.0);
            }
            if(Double.isFinite(best))nodeSpacing.add(best);
        }
        out.chainLengths.addAll(chainLengths);out.hopLengths.addAll(hopLengths);
        out.detours.addAll(detours);out.nodeSpacing.addAll(nodeSpacing);
        return out;
    }

    private static boolean bboxOverlap(Segment a,Segment b){
        double eps=1e-6;
        return Math.max(Math.min(a.x1,a.x2),Math.min(b.x1,b.x2))<=Math.min(Math.max(a.x1,a.x2),Math.max(b.x1,b.x2))+eps
            && Math.max(Math.min(a.z1,a.z2),Math.min(b.z1,b.z2))<=Math.min(Math.max(a.z1,a.z2),Math.max(b.z1,b.z2))+eps;
    }

    /** 1 = proper interior crossing, 0 = no proper crossing / endpoint touch / overlap. */
    private static int properIntersection(Segment a,Segment b){
        double o1=orient(a.x1,a.z1,a.x2,a.z2,b.x1,b.z1);
        double o2=orient(a.x1,a.z1,a.x2,a.z2,b.x2,b.z2);
        double o3=orient(b.x1,b.z1,b.x2,b.z2,a.x1,a.z1);
        double o4=orient(b.x1,b.z1,b.x2,b.z2,a.x2,a.z2);
        double eps=1e-7;
        return ((o1>eps&&o2< -eps)||(o1< -eps&&o2>eps))
            && ((o3>eps&&o4< -eps)||(o3< -eps&&o4>eps)) ? 1 : 0;
    }
    private static double orient(double ax,double az,double bx,double bz,double cx,double cz){
        return (bx-ax)*(cz-az)-(bz-az)*(cx-ax);
    }

    private static void printTopology(String label,TopologyTotals t){
        System.out.printf(Locale.ROOT,
            "%s chains=%d endpointsAttached=%d unattached=%d endpointJunctions(degree>=3)=%d maxEndpointDegree=%d sameTypeCrossings=%d crossTypeCrossings=%d chainLengthP50/P95=%.1f/%.1fkm hopP50/P95=%.1f/%.1fkm detourP50/P95=%.3f/%.3f nodeSpacingP50/P95=%.1f/%.1fkm%n",
            label,t.chainCount,t.attachedEndpoints,t.unattachedEndpoints,t.junctionCount,t.maxEndpointDegree,
            t.sameTypeCrossings,t.crossTypeCrossings,pct(t.chainLengths,.50),pct(t.chainLengths,.95),
            pct(t.hopLengths,.50),pct(t.hopLengths,.95),pct(t.detours,.50),pct(t.detours,.95),
            pct(t.nodeSpacing,.50),pct(t.nodeSpacing,.95));
    }

    private static final class TopologyTotals{
        int chainCount,attachedEndpoints,unattachedEndpoints,junctionCount,maxEndpointDegree;
        int sameTypePairs,crossTypePairs,sameTypeCrossings,crossTypeCrossings;
        final List<Double> endpointDegrees=new ArrayList<>(),chainLengths=new ArrayList<>(),
            hopLengths=new ArrayList<>(),detours=new ArrayList<>(),nodeSpacing=new ArrayList<>();
        void add(TopologyTotals x){
            chainCount+=x.chainCount;attachedEndpoints+=x.attachedEndpoints;unattachedEndpoints+=x.unattachedEndpoints;
            junctionCount+=x.junctionCount;maxEndpointDegree=Math.max(maxEndpointDegree,x.maxEndpointDegree);
            sameTypePairs+=x.sameTypePairs;crossTypePairs+=x.crossTypePairs;
            sameTypeCrossings+=x.sameTypeCrossings;crossTypeCrossings+=x.crossTypeCrossings;
            endpointDegrees.addAll(x.endpointDegrees);chainLengths.addAll(x.chainLengths);
            hopLengths.addAll(x.hopLengths);detours.addAll(x.detours);nodeSpacing.addAll(x.nodeSpacing);
        }
    }
    private record Segment(double x1,double z1,double x2,double z2,int chainId,Type type,int segmentIndex){}

    private static void printAudit(String label,AuditTotals t){
        System.out.printf(Locale.ROOT,
                "%s chains=%d nodes=%d pathValidMean=%.3f tangentAlignedMean=%.3f tangentErrorP90=%.2fdeg fieldTurnP90=%.2fdeg detourP50/P95=%.3f/%.3f maxHopP95=%.1fkm%n",
                label,t.count,t.nodes,mean(t.pathValidity),mean(t.tangentAligned),
                pct(t.tangentErrorP90,.90),pct(t.fieldTurnP90,.90),
                pct(t.detour,.50),pct(t.detour,.95),pct(t.maxHop,.95));
    }
    private static double mean(List<Double> v){
        if(v.isEmpty())return Double.NaN;
        double sum=0;for(double x:v)sum+=x;return sum/v.size();
    }
    private static final class AuditTotals{
        int count,nodes;
        final List<Double> pathValidity=new ArrayList<>(),tangentAligned=new ArrayList<>(),
                tangentErrorP90=new ArrayList<>(),fieldTurnP90=new ArrayList<>(),
                detour=new ArrayList<>(),maxHop=new ArrayList<>();
        void add(ChainAudit a){
            count++;nodes+=a.nodes;pathValidity.add(a.pathValidity);tangentAligned.add(a.tangentAligned);
            if(Double.isFinite(a.tangentErrorP90))tangentErrorP90.add(a.tangentErrorP90);
            if(Double.isFinite(a.fieldTurnP90))fieldTurnP90.add(a.fieldTurnP90);
            if(Double.isFinite(a.detour))detour.add(a.detour);
            maxHop.add(a.maxHopKm);
        }
        void add(AuditTotals a){
            count+=a.count;nodes+=a.nodes;pathValidity.addAll(a.pathValidity);
            tangentAligned.addAll(a.tangentAligned);tangentErrorP90.addAll(a.tangentErrorP90);
            fieldTurnP90.addAll(a.fieldTurnP90);detour.addAll(a.detour);maxHop.addAll(a.maxHop);
        }
    }
    private record ChainAudit(int nodes,double pathValidity,double tangentAligned,
            double tangentErrorP90,double fieldTurnP90,double detour,double maxHopKm){}

    private static List<Anchor> buildChain(long seed,TectonicPlateGenerator tect,
                                           Anchor a,Anchor b,Set<Long> generatedKeys){
        double dx=b.x-a.x,dz=b.z-a.z,length=Math.hypot(dx,dz);
        double distanceKm=length/1000.0;
        int hops=(int)Math.ceil(distanceKm/MAX_HOP);
        if(hops<2)return null;
        double ux=dx/length,uz=dz/length;
        List<Anchor> chain=new ArrayList<>();
        for(int h=1;h<hops;h++){
            double fraction=(double)h/hops;
            double targetX=a.x+dx*fraction,targetZ=a.z+dz*fraction;
            Candidate best=null;double bestCost=Double.POSITIVE_INFINITY;
            // Search a bounded corridor around each desired hop location.
            for(double along=-SEARCH_ALONG;along<=SEARCH_ALONG+1e-6;along+=SEARCH_STEP){
                for(double side=-SEARCH_SIDE;side<=SEARCH_SIDE+1e-6;side+=SEARCH_STEP){
                    double x=targetX+ux*along*1000.0-uz*side*1000.0;
                    double z=targetZ+uz*along*1000.0+ux*side*1000.0;
                    Candidate c=evaluate(tect,a.type,x,z);
                    if(c==null)continue;
                    double axisError=axisError(c.tx,c.tz,ux,uz);
                    if(axisError>MAX_AXIS_ERROR)continue;
                    long key=posKey(c.x,c.z,a.type);
                    if(generatedKeys.contains(key))continue;
                    double cost=Math.abs(along)+Math.abs(side)*1.15+(1.0-c.score)*80.0+axisError*2.0;
                    if(cost<bestCost){bestCost=cost;best=c;}
                }
            }
            if(best==null)return null;
            long key=posKey(best.x,best.z,a.type);
            if(!generatedKeys.add(key))return null;
            chain.add(new Anchor(seed,Long.MIN_VALUE+generatedKeys.size(),
                    Long.MAX_VALUE-generatedKeys.size(),a.type,best.x,best.z,
                    best.tx,best.tz,best.score));
        }
        // Verify the completed chain, including both endpoint hops.
        double px=a.x,pz=a.z;
        for(Anchor node:chain){
            if(dist(px,pz,node.x,node.z)/1000.0>MAX_HOP+1e-6)return null;
            px=node.x;pz=node.z;
        }
        if(dist(px,pz,b.x,b.z)/1000.0>MAX_HOP+1e-6)return null;
        return chain;
    }

    /**
     * Chains are accepted atomically only when they join two currently distinct
     * components. The graph is recomputed after each accepted chain.
     */
    private static List<Anchor> applyChains(List<Anchor> base,List<List<Anchor>> chains){
        List<Anchor> selected=new ArrayList<>(base);
        int accepted=0;
        for(List<Anchor> chain:chains){
            if(chain.isEmpty())continue;
            Components graph=components(selected,CONNECT);
            Anchor first=chain.get(0),last=chain.get(chain.size()-1);
            int firstRoot=nearestIndex(first,selected,CONNECT);
            int lastRoot=nearestIndex(last,selected,CONNECT);
            if(firstRoot<0||lastRoot<0)continue;
            if(graph.root[firstRoot]==graph.root[lastRoot])continue;
            boolean clear=true;
            for(Anchor node:chain){
                if(nearest(node.x,node.z,node.type,selected)<DUP){clear=false;break;}
            }
            if(!clear)continue;
            selected.addAll(chain);
            accepted++;
        }
        lastAcceptedChains=accepted;
        return selected;
    }

    private static int nearestIndex(Anchor point,List<Anchor> anchors,double maxKm){
        int best=-1;double bestDistance=maxKm*1000.0;
        for(int i=0;i<anchors.size();i++){
            Anchor a=anchors.get(i);if(a.type!=point.type)continue;
            double d=dist(point.x,point.z,a.x,a.z);
            if(d<=bestDistance){bestDistance=d;best=i;}
        }
        return best;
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
    private record LongPair(int a,int b,double distanceKm){}
    private record ChainResult(List<List<Anchor>> chains,int pairsExamined,int eligiblePairs,
                               int builtChains,int noPath,int duplicateRejected,int acceptedChains,boolean capped,AuditTotals audit){}
    private record Generated(List<Anchor>all,List<Anchor>path,List<Anchor>strict,int pairs,int inRange,int raw,int duplicate,int samples,int valid,int tested,int pathPass,int localTangentPass,boolean capped,List<Double>ratios,List<Double>alignRatios,List<Double>localP90,List<Double>continuityP90){}
}
