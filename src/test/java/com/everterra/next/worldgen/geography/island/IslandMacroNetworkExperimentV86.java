package com.everterra.next.worldgen.geography.island;

import com.everterra.next.worldgen.geography.GeographyConfig;
import com.everterra.next.worldgen.geography.GeographyEngine;
import com.everterra.next.worldgen.geography.ocean.TectonicPlateGenerator;
import java.util.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;

/** V84 diagnostic only: classify segment relations and measure interior near-parallel overlap robustly. */
public final class IslandMacroNetworkExperimentV86 {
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
    private static List<ChainPath> lastAcceptedPaths=List.of();
    private IslandMacroNetworkExperimentV86(){}

    public static void main(String[] args) throws Exception {
        Path output = Path.of("V86_RESULTS.txt").toAbsolutePath();
        PrintStream console = System.out;
        try (PrintStream file = new PrintStream(
                Files.newOutputStream(output, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING),
                true, StandardCharsets.UTF_8);
             PrintStream tee = new PrintStream(new TeeOutputStream(console, file), true, StandardCharsets.UTF_8)) {
            System.setOut(tee);
            try {
                runDiagnostics(args);
            } finally {
                tee.flush();
                System.setOut(console);
            }
        }
        console.println("V86 results saved to: " + output);
    }

    private static void runDiagnostics(String[] args) {
        GeographyConfig cfg=GeographyConfig.defaults();
        List<Anchor> pooledBase=new ArrayList<>(),pooledV69=new ArrayList<>(),pooledV72=new ArrayList<>();
        AuditTotals pooledAudit=new AuditTotals();
        TopologyTotals pooledTopology=new TopologyTotals();
        System.out.println("ISLAND MACRO NETWORK EXPERIMENT V86");
        System.out.println("V86 INHERITS V85 + PER-ARM 0-400KM FIELD CONTINUITY AND TRIPLE-JUNCTION CLASSIFICATION | DIAGNOSTIC ONLY");
        System.out.println("Arm verdict samples now include 0/10/20km plus retained 25/50/100/200/400km; independent center-to-20km field audit.");
        System.out.println("VALID: field-valid>=80%, aligned45>=80%, errorP90<=30deg; WEAK: >=50%, >=50%, <=45deg; else INVALID.");
        System.out.println("Geometric endpoint degree and field-coherent junction verdicts are reported separately.");
        System.out.printf(Locale.ROOT,
                "connect=%.0fkm longGap=[%.0f,%.0f]km targetHop<=%.0fkm lateralSearch=%.0fkm step=%.0fkm valid>=%.3f tangent<=%.0fdeg%n",
                CONNECT,MIN_LONG_GAP,MAX_LONG_GAP,MAX_HOP,SEARCH_SIDE,SEARCH_STEP,VALID,MAX_AXIS_ERROR);
        System.out.println("V69/V72 comparators retained; production source unchanged.");
        System.out.println("LIMITATION: TectonicPlateGenerator.Sample exposes ridge/trench factors and boundary normal only; V86 reports field-signature attribution proxies, not plate IDs or relative-velocity vectors.");
        for(long seed:SEEDS){
            final long currentSeed = seed;
            List<Anchor> base=sample(currentSeed,cfg);
            Generated v69=generateV69(currentSeed,cfg,base);
            List<Anchor> v69Graph=bridge(base,v69.all);
            ChainResult chain=generateChains(currentSeed,cfg,base);
            pooledAudit.add(chain.audit);
            List<Anchor> v72Graph=applyChains(base,chain.chains);
            TopologyTotals topology=auditTopology(base,lastAcceptedPaths,currentSeed);
            pooledTopology.add(topology);
            pooledBase.addAll(base);pooledV69.addAll(v69Graph);pooledV72.addAll(v72Graph);
            System.out.printf(Locale.ROOT,"%n===== SEED %d =====%n",currentSeed);
            System.out.printf(Locale.ROOT,"V84_SEED_SCOPE expectedSeed=%d baseAnchors=%d acceptedChains=%d%n",
                    currentSeed,base.size(),lastAcceptedPaths.size());
            report("BASELINE",base);
            report("V69_POINT_BRIDGE",v69Graph);
            report("V72_MULTI_HOP_CHAIN",v72Graph);
            System.out.printf(Locale.ROOT,
                    "V69 generated=%d acceptedBridgeAnchors=%d | V72 examinedPairs=%d eligiblePairs=%d builtChains=%d rejectedNoPath=%d rejectedDuplicate=%d acceptedChains=%d addedNodes=%d capped=%s%n",
                    v69.all.size(),v69Graph.size()-base.size(),chain.pairsExamined,chain.eligiblePairs,
                    chain.builtChains,chain.noPath,chain.duplicateRejected,lastAcceptedChains,
                    v72Graph.size()-base.size(),chain.capped);
            printAudit("V73_CHAIN_QUALITY",chain.audit);
            printTopology("V84_ACCEPTED_CHAIN_TOPOLOGY",topology);
            radii("BASELINE",base);radii("V69_POINT_BRIDGE",v69Graph);radii("V72_MULTI_HOP_CHAIN",v72Graph);
        }
        System.out.println("\n===== POOLED (NO CROSS-SEED EDGES) =====");
        report("BASELINE",pooledBase);report("V69_POINT_BRIDGE",pooledV69);report("V72_MULTI_HOP_CHAIN",pooledV72);
        radii("BASELINE",pooledBase);radii("V69_POINT_BRIDGE",pooledV69);radii("V72_MULTI_HOP_CHAIN",pooledV72);
        printAudit("POOLED_V73_CHAIN_QUALITY",pooledAudit);
        printTopology("POOLED_V84_ACCEPTED_CHAIN_TOPOLOGY",pooledTopology);
        System.out.println("V86 COMPLETE");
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

        List<ChainPath> chains=new ArrayList<>();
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
            chains.add(new ChainPath(a,b,chain));built++;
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
     * V84 topology audit of the accepted chain set after the atomic filter.
     */

    /**
     * V84 audits only chains that survived applyChains. Endpoints are the exact
     * source anchors used to build each chain (not nearest-anchor reconstructions).
     */
    private static final double ENDPOINT_TRIM_METERS=25_000.0;
    private static final double MIN_PARALLEL_INTERIOR_METERS=50_000.0;
    private static final double RELATION_EPS=1e-7;

    private static TopologyTotals auditTopology(List<Anchor> base,List<ChainPath> chains,long expectedSeed){
        TopologyTotals out=new TopologyTotals();out.chainCount=chains.size();
        for(int ci=0;ci<chains.size();ci++){
            ChainPath cp=chains.get(ci);
            if(cp.start.seed!=expectedSeed || cp.end.seed!=expectedSeed ||
               cp.nodes.stream().anyMatch(node -> node.seed!=expectedSeed)){
                throw new IllegalStateException(String.format(Locale.ROOT,
                    "V84_SEED_SCOPE_VIOLATION expected=%d chainIndex=%d start=%d end=%d",
                    expectedSeed,ci,cp.start.seed,cp.end.seed));
            }
        }
        System.out.printf(Locale.ROOT,"V84_TOPOLOGY_SEED_SCOPE expectedSeed=%d verifiedChains=%d%n",
                expectedSeed,chains.size());
        TectonicPlateGenerator tect=null;
        if(!chains.isEmpty()) tect=tectonic(new GeographyEngine(chains.get(0).start.seed,GeographyConfig.defaults()),GeographyConfig.defaults());
        List<Segment> segments=new ArrayList<>();
        Map<Anchor,List<Branch>> junctions=new IdentityHashMap<>();
        List<Double> chainLengths=new ArrayList<>(),hopLengths=new ArrayList<>(),detours=new ArrayList<>(),nodeSpacing=new ArrayList<>();
        List<Anchor> generatedNodes=new ArrayList<>();List<Integer> generatedOwner=new ArrayList<>();
        for(int ci=0;ci<chains.size();ci++){
            ChainPath cp=chains.get(ci);List<Anchor> path=new ArrayList<>();path.add(cp.start);path.addAll(cp.nodes);path.add(cp.end);
            double length=0;
            for(int k=1;k<path.size();k++){
                Anchor p=path.get(k-1),q=path.get(k);double d=dist(p.x,p.z,q.x,q.z);length+=d;hopLengths.add(d/1000.0);
                segments.add(new Segment(p.x,p.z,q.x,q.z,ci,cp.start.type,k-1));
            }
            double chord=dist(cp.start.x,cp.start.z,cp.end.x,cp.end.z);chainLengths.add(length/1000.0);if(chord>0)detours.add(length/chord);
            Anchor first=cp.nodes.get(0),last=cp.nodes.get(cp.nodes.size()-1);
            junctions.computeIfAbsent(cp.start,k->new ArrayList<>()).add(new Branch(ci,Math.atan2(first.z-cp.start.z,first.x-cp.start.x),cp.start.type,true));
            junctions.computeIfAbsent(cp.end,k->new ArrayList<>()).add(new Branch(ci,Math.atan2(last.z-cp.end.z,last.x-cp.end.x),cp.end.type,false));
            for(Anchor n:cp.nodes){generatedNodes.add(n);generatedOwner.add(ci);}
        }
        out.attachedEndpoints=chains.size()*2;
        System.out.printf(Locale.ROOT,"V84_DETAIL_BEGIN seed=%d acceptedChains=%d endpointTrim=%.0fkm minParallelInterior=%.0fkm%n",expectedSeed,chains.size(),ENDPOINT_TRIM_METERS/1000.0,MIN_PARALLEL_INTERIOR_METERS/1000.0);
        for(Map.Entry<Anchor,List<Branch>> entry:junctions.entrySet()){
            Anchor anchor=entry.getKey();List<Branch> branches=entry.getValue();if(branches.size()<3)continue;
            out.junctionCount++;out.maxEndpointDegree=Math.max(out.maxEndpointDegree,branches.size());
            List<Double> bearings=new ArrayList<>();for(Branch b:branches)bearings.add(normalizeDegrees(Math.toDegrees(b.angle)));Collections.sort(bearings);
            double minGap=180,maxGap=0;for(int i=0;i<bearings.size();i++){double gap=(i+1<bearings.size()?bearings.get(i+1):bearings.get(0)+360)-bearings.get(i);minGap=Math.min(minGap,gap);maxGap=Math.max(maxGap,gap);}
            System.out.printf(Locale.ROOT,"V84_JUNCTION type=%s degree=%d x=%.1fkm z=%.1fkm minGap=%.1fdeg maxGap=%.1fdeg bearings=%s class=%s anchorCell=(%d,%d) score=%.4f%n",anchor.type,branches.size(),anchor.x/1000.0,anchor.z/1000.0,minGap,maxGap,bearings,classifyJunction(bearings),anchor.cx,anchor.cz,anchor.score);
            for(Branch br:branches) System.out.printf(Locale.ROOT,"V84_JUNCTION_ARM chain=%d type=%s bearing=%.2fdeg%n",br.chainId,br.type,normalizeDegrees(Math.toDegrees(br.angle)));
            if(tect!=null) {
                printFieldTrace("JUNCTION_CENTER",tect,anchor.x,anchor.z,anchor.type,0,0);
                printJunctionArmTraces(tect,anchor,branches,chains);
                printFineJunctionArmTrace(tect,anchor,branches,chains);
                if(anchor.seed==27182818L && anchor.type==Type.RIDGE &&
                   branches.stream().anyMatch(b -> b.chainId==49 || b.chainId==152)) {
                    System.out.printf(Locale.ROOT,
                        "V84_TARGET_JUNCTION seed=%d type=%s x=%.2fkm z=%.2fkm arms=%s%n",
                        anchor.seed,anchor.type,anchor.x/1000.0,anchor.z/1000.0,
                        branches.stream().map(b -> Integer.toString(b.chainId)).toList());
                }
                validateJunctionArms(tect,anchor,branches,chains);
                validateJunctionField(tect,anchor,branches,chains);
                runJunctionForensicsV83(tect,anchor,branches,chains);
                runJunctionForensicsV84(tect,anchor,branches,chains);
                runJunctionBoundaryAttributionV86(tect,anchor,branches,chains);
            }
        }

        int printedRelations=0;
        for(int i=0;i<segments.size();i++){
            Segment a=segments.get(i);
            for(int j=i+1;j<segments.size();j++){
                Segment b=segments.get(j);
                if(a.chainId==b.chainId&&Math.abs(a.segmentIndex-b.segmentIndex)<=1)continue;
                if(!bboxOverlap(a,b))continue;
                SegmentRelation rel=segmentRelation(a,b);if(rel.kind==RelationKind.NONE)continue;
                boolean self=a.chainId==b.chainId;boolean same=!self&&a.type==b.type;
                if(rel.kind==RelationKind.PROPER){
                    if(self)out.selfCrossings++;else if(same)out.sameTypeCrossings++;else out.crossTypeCrossings++;
                    if(tect!=null) printProperCrossingTrace(tect,a,b,rel,chains);
                }else if(rel.kind==RelationKind.ENDPOINT_TOUCH){out.endpointContacts++;}
                else if(rel.kind==RelationKind.COLLINEAR_OVERLAP){out.collinearOverlaps++;out.collinearOverlapKm.add(rel.overlapMeters/1000.0);}
                if(printedRelations<250){
                    System.out.printf(Locale.ROOT,"V84_RELATION kind=%s x=%.1fkm z=%.1fkm angle=%.2fdeg overlap=%.1fkm chainA=%d segA=%d typeA=%s chainB=%d segB=%d typeB=%s t=%.4f u=%.4f%n",
                        rel.kind,rel.x/1000.0,rel.z/1000.0,axisError(a.x2-a.x1,a.z2-a.z1,b.x2-b.x1,b.z2-b.z1),rel.overlapMeters/1000.0,a.chainId,a.segmentIndex,a.type,b.chainId,b.segmentIndex,b.type,rel.t,rel.u);
                    printedRelations++;
                }
            }
        }

        int nearPrinted=0;
        for(int i=0;i<segments.size();i++){
            Segment a=segments.get(i);for(int j=i+1;j<segments.size();j++){
                Segment b=segments.get(j);if(a.chainId==b.chainId||a.type!=b.type||!bboxNear(a,b,50_000.0))continue;
                if(segmentRelation(a,b).kind!=RelationKind.NONE)continue;
                double angle=axisError(a.x2-a.x1,a.z2-a.z1,b.x2-b.x1,b.z2-b.z1);if(angle>15.0)continue;
                ParallelAudit pa=interiorParallelAudit(a,b,ENDPOINT_TRIM_METERS);
                if(pa.interiorOverlapMeters<MIN_PARALLEL_INTERIOR_METERS||pa.separationMeters>50_000.0)continue;
                out.nearParallelPairs++;out.parallelSeparationKm.add(pa.separationMeters/1000.0);out.parallelOverlapKm.add(pa.interiorOverlapMeters/1000.0);
                if(nearPrinted<250){
                    System.out.printf(Locale.ROOT,"V84_NEAR_PARALLEL separation=%.1fkm angle=%.2fdeg interiorOverlap=%.1fkm chainA=%d segA=%d chainB=%d segB=%d type=%s%n",
                        pa.separationMeters/1000.0,angle,pa.interiorOverlapMeters/1000.0,a.chainId,a.segmentIndex,b.chainId,b.segmentIndex,a.type);nearPrinted++;
                }
            }
        }

        if(expectedSeed==27182818L){
            // Chain IDs are indices in this seed's accepted-chain list. Each request
            // is checked against the full (seed,type,index) key before any trace is emitted.
            for(int id:new int[]{49,152,153,96,97})
                printSelectedChainTrace(tect,chains,expectedSeed,Type.RIDGE,id);
        }

        for(int i=0;i<generatedNodes.size();i++){
            Anchor a=generatedNodes.get(i);double best=Double.POSITIVE_INFINITY;
            for(int j=0;j<generatedNodes.size();j++)if(i!=j&&!generatedOwner.get(i).equals(generatedOwner.get(j))){Anchor b=generatedNodes.get(j);if(a.type==b.type)best=Math.min(best,dist(a.x,a.z,b.x,b.z)/1000.0);}
            if(Double.isFinite(best))nodeSpacing.add(best);
        }
        out.chainLengths.addAll(chainLengths);out.hopLengths.addAll(hopLengths);out.detours.addAll(detours);out.nodeSpacing.addAll(nodeSpacing);
        System.out.printf(Locale.ROOT,"V84_DETAIL_COUNTS properCrossings=%d self=%d sameType=%d crossType=%d endpointContacts=%d collinearOverlaps=%d nearParallelInteriorPairs=%d relationsPrinted=%d nearParallelPrinted=%d junctionsDegree3Plus=%d%n",
            out.selfCrossings+out.sameTypeCrossings+out.crossTypeCrossings,out.selfCrossings,out.sameTypeCrossings,out.crossTypeCrossings,out.endpointContacts,out.collinearOverlaps,out.nearParallelPairs,printedRelations,nearPrinted,out.junctionCount);
        System.out.printf(Locale.ROOT,"V84_PARALLEL_STATS separationP50/P95=%.1f/%.1fkm interiorOverlapP50/P95=%.1f/%.1fkm collinearOverlapP50/P95=%.1f/%.1fkm%n",
            pct(out.parallelSeparationKm,.50),pct(out.parallelSeparationKm,.95),pct(out.parallelOverlapKm,.50),pct(out.parallelOverlapKm,.95),pct(out.collinearOverlapKm,.50),pct(out.collinearOverlapKm,.95));
        System.out.println("V84_DETAIL_END");return out;
    }

    private static void printProperCrossingTrace(TectonicPlateGenerator tect,Segment a,Segment b,SegmentRelation r,List<ChainPath> chains){
        System.out.printf(Locale.ROOT,"V84_CROSSING_TRACE_BEGIN x=%.3fkm z=%.3fkm chainA=%d segA=%d %s chainB=%d segB=%d %s angle=%.3fdeg scan=continuous-polyline +/-400km step=10km%n",
                r.x/1000,r.z/1000,a.chainId,a.segmentIndex,a.type,b.chainId,b.segmentIndex,b.type,
                axisError(a.x2-a.x1,a.z2-a.z1,b.x2-b.x1,b.z2-b.z1));
        printContinuousChainTrace("A",a.chainId,tect,chains.get(a.chainId),r.x,r.z,400_000,10_000);
        printContinuousChainTrace("B",b.chainId,tect,chains.get(b.chainId),r.x,r.z,400_000,10_000);
        System.out.println("V84_CROSSING_TRACE_END");
    }

    private static List<Anchor> chainPoints(ChainPath cp){
        List<Anchor> path=new ArrayList<>();path.add(cp.start);path.addAll(cp.nodes);path.add(cp.end);return path;
    }

    private static void printContinuousChainTrace(String side,int chainId,TectonicPlateGenerator tect,ChainPath cp,
                                                   double targetX,double targetZ,double radius,double step){
        List<Anchor> path=chainPoints(cp);double[] cumulative=new double[path.size()];
        for(int i=1;i<path.size();i++)cumulative[i]=cumulative[i-1]+dist(path.get(i-1).x,path.get(i-1).z,path.get(i).x,path.get(i).z);
        double best=Double.POSITIVE_INFINITY,bestAlong=0;int bestSeg=-1;double bestT=0;
        for(int i=0;i<path.size()-1;i++){
            Anchor p=path.get(i),q=path.get(i+1);double dx=q.x-p.x,dz=q.z-p.z,len2=dx*dx+dz*dz;
            double t=len2<1e-12?0:((targetX-p.x)*dx+(targetZ-p.z)*dz)/len2;t=Math.max(0,Math.min(1,t));
            double x=p.x+t*dx,z=p.z+t*dz,d=dist(x,z,targetX,targetZ);
            if(d<best){best=d;bestAlong=cumulative[i]+t*Math.sqrt(len2);bestSeg=i;bestT=t;}
        }
        System.out.printf(Locale.ROOT,"V84_CHAIN_PROJECTION side=%s chain=%d type=%s nearestDistance=%.3fkm chainDistance=%.3fkm segment=%d t=%.5f totalLength=%.3fkm%n",
                side,chainId,cp.start.type,best/1000,bestAlong/1000,bestSeg,bestT,cumulative[cumulative.length-1]/1000);
        for(double offset=-radius;offset<=radius+0.1;offset+=step){
            double at=bestAlong+offset;if(at<0||at>cumulative[cumulative.length-1])continue;
            PolylinePoint pp=pointAt(path,cumulative,at);TectonicPlateGenerator.Sample sm=tect.sample((int)Math.round(pp.x),(int)Math.round(pp.z));
            double tx=-sm.boundaryNormalZ(),tz=sm.boundaryNormalX();
            double dx=path.get(pp.segment+1).x-path.get(pp.segment).x,dz=path.get(pp.segment+1).z-path.get(pp.segment).z;
            System.out.printf(Locale.ROOT,"V84_CHAIN_SCAN side=%s offsetKm=%+d chainKm=%.2f segment=%d x=%.2fkm z=%.2fkm ridge=%.5f trench=%.5f normal=(%.5f,%.5f) pathAxisError=%.2fdeg%n",
                    side,Math.round(offset/1000),at/1000,pp.segment,pp.x/1000,pp.z/1000,clamp(sm.ridgeFactor()),clamp(sm.trenchFactor()),
                    sm.boundaryNormalX(),sm.boundaryNormalZ(),axisError(dx,dz,tx,tz));
        }
    }

    private static void printJunctionArmTraces(TectonicPlateGenerator tect,Anchor anchor,List<Branch> branches,List<ChainPath> chains){
        int[] distancesKm={0,25,50,100,200,400};
        for(Branch branch:branches){
            ChainPath cp=chains.get(branch.chainId);List<Anchor> path=chainPoints(cp);
            if(!branch.fromStart)Collections.reverse(path);
            double[] cumulative=new double[path.size()];
            for(int i=1;i<path.size();i++)cumulative[i]=cumulative[i-1]+dist(path.get(i-1).x,path.get(i-1).z,path.get(i).x,path.get(i).z);
            for(int distanceKm:distancesKm){
                double at=distanceKm*1000.0;if(at>cumulative[cumulative.length-1])continue;
                PolylinePoint pp=pointAt(path,cumulative,at);TectonicPlateGenerator.Sample sm=tect.sample((int)Math.round(pp.x),(int)Math.round(pp.z));
                double tx=-sm.boundaryNormalZ(),tz=sm.boundaryNormalX();
                Anchor p=path.get(pp.segment),q=path.get(pp.segment+1);
                System.out.printf(Locale.ROOT,"V84_JUNCTION_ARM_SCAN chain=%d type=%s bearing=%.2fdeg distance=%dkm actualSegment=%d x=%.2fkm z=%.2fkm ridge=%.5f trench=%.5f normal=(%.5f,%.5f) armAxisError=%.2fdeg%n",
                        branch.chainId,branch.type,normalizeDegrees(Math.toDegrees(branch.angle)),distanceKm,pp.segment,
                        pp.x/1000.0,pp.z/1000.0,clamp(sm.ridgeFactor()),clamp(sm.trenchFactor()),
                        sm.boundaryNormalX(),sm.boundaryNormalZ(),axisError(q.x-p.x,q.z-p.z,tx,tz));
            }
        }
    }


    /** Fine spatial scan around each endpoint. The path is oriented outward from the junction,
     * so the first segment is the endpoint tangent and subsequent segments show where it turns.
     */
    private static void printFineJunctionArmTrace(TectonicPlateGenerator tect,Anchor anchor,
                                                  List<Branch> branches,List<ChainPath> chains){
        for(Branch branch:branches){
            ChainPath cp=chains.get(branch.chainId);List<Anchor> path=chainPoints(cp);
            if(!branch.fromStart)Collections.reverse(path);
            double[] cumulative=new double[path.size()];
            for(int i=1;i<path.size();i++) cumulative[i]=cumulative[i-1]+dist(path.get(i-1).x,path.get(i-1).z,path.get(i).x,path.get(i).z);
            double endpointDx=path.get(1).x-path.get(0).x, endpointDz=path.get(1).z-path.get(0).z;
            System.out.printf(Locale.ROOT,
                "V84_ENDPOINT_TANGENT chain=%d type=%s fromStart=%s bearing=%.2fdeg firstSegmentKm=%.2f%n",
                branch.chainId,branch.type,branch.fromStart,normalizeDegrees(Math.toDegrees(Math.atan2(endpointDz,endpointDx))),
                Math.hypot(endpointDx,endpointDz)/1000.0);
            for(int distanceKm=0;distanceKm<=200;distanceKm+=10){
                double at=distanceKm*1000.0;if(at>cumulative[cumulative.length-1])break;
                PolylinePoint pp=pointAt(path,cumulative,at);
                TectonicPlateGenerator.Sample sm=tect.sample((int)Math.round(pp.x),(int)Math.round(pp.z));
                Anchor p=path.get(pp.segment),q=path.get(pp.segment+1);
                double expected=clamp(anchor.type==Type.RIDGE?sm.ridgeFactor():sm.trenchFactor());
                double error=axisError(q.x-p.x,q.z-p.z,-sm.boundaryNormalZ(),sm.boundaryNormalX());
                System.out.printf(Locale.ROOT,
                    "V84_FINE_ARM_SCAN chain=%d type=%s offsetKm=%d segment=%d segmentT=%.4f x=%.2fkm z=%.2fkm ridge=%.5f trench=%.5f expectedFactor=%.5f tangentError=%.2fdeg%n",
                    branch.chainId,branch.type,distanceKm,pp.segment,pp.t(),pp.x/1000.0,pp.z/1000.0,
                    clamp(sm.ridgeFactor()),clamp(sm.trenchFactor()),expected,error);
            }
        }
    }

    /**
     * V84 validates each junction arm away from the shared endpoint.
     * The center sample is reported separately and is NOT used to pass/fail
     * the junction because a junction may sit on a narrow field transition.
     */
    private static void validateJunctionArms(TectonicPlateGenerator tect,Anchor anchor,
                                              List<Branch> branches,List<ChainPath> chains){
        final int[] offsetsKm={0,10,20,25,50,100,200,400};
        int validArms=0,weakArms=0,invalidArms=0;
        List<Double> allErrors=new ArrayList<>();
        int allSamples=0,allFieldValid=0,allAligned=0;

        TectonicPlateGenerator.Sample center=tect.sample((int)Math.round(anchor.x),(int)Math.round(anchor.z));
        double centerFactor=clamp(anchor.type==Type.RIDGE?center.ridgeFactor():center.trenchFactor());
        System.out.printf(Locale.ROOT,
                "V84_JUNCTION_CENTER type=%s x=%.2fkm z=%.2fkm expectedFactor=%.5f threshold=%.3f (center excluded from arm verdict)%n",
                anchor.type,anchor.x/1000.0,anchor.z/1000.0,centerFactor,VALID);

        for(Branch branch:branches){
            ChainPath cp=chains.get(branch.chainId);
            List<Anchor> path=chainPoints(cp);
            if(!branch.fromStart)Collections.reverse(path);
            double[] cumulative=new double[path.size()];
            for(int i=1;i<path.size();i++)
                cumulative[i]=cumulative[i-1]+dist(path.get(i-1).x,path.get(i-1).z,path.get(i).x,path.get(i).z);

            List<Double> errors=new ArrayList<>();
            int fieldValid=0,aligned=0,samples=0;
            for(int offsetKm:offsetsKm){
                double at=offsetKm*1000.0;
                if(at>cumulative[cumulative.length-1])continue;
                PolylinePoint pp=pointAt(path,cumulative,at);
                TectonicPlateGenerator.Sample sm=tect.sample((int)Math.round(pp.x),(int)Math.round(pp.z));
                double factor=clamp(anchor.type==Type.RIDGE?sm.ridgeFactor():sm.trenchFactor());
                Anchor p=path.get(pp.segment),q=path.get(pp.segment+1);
                double error=axisError(q.x-p.x,q.z-p.z,-sm.boundaryNormalZ(),sm.boundaryNormalX());
                samples++;allSamples++;
                if(factor>=VALID){
                    fieldValid++;allFieldValid++;
                    errors.add(error);allErrors.add(error);
                    if(error<=45.0){aligned++;allAligned++;}
                }
                System.out.printf(Locale.ROOT,
                        "V84_ARM_SAMPLE chain=%d type=%s offset=%dkm factor=%.5f axisError=%.2fdeg fieldValid=%s aligned45=%s%n",
                        branch.chainId,branch.type,offsetKm,factor,error,factor>=VALID,factor>=VALID&&error<=45.0);
            }
            double validRatio=samples==0?0:(double)fieldValid/samples;
            double alignedRatio=fieldValid==0?0:(double)aligned/fieldValid;
            double p90=pct(errors,.90);
            String verdict;
            if(validRatio>=.80&&alignedRatio>=.80&&Double.isFinite(p90)&&p90<=30.0){
                verdict="VALID";validArms++;
            }else if(validRatio>=.50&&alignedRatio>=.50&&Double.isFinite(p90)&&p90<=45.0){
                verdict="WEAK";weakArms++;
            }else{
                verdict="INVALID";invalidArms++;
            }
            System.out.printf(Locale.ROOT,
                    "V84_ARM_VALID chain=%d samples=%d fieldValid=%d validRatio=%.3f aligned45=%d alignedRatio=%.3f errorP90=%.2fdeg verdict=%s%n",
                    branch.chainId,samples,fieldValid,validRatio,aligned,alignedRatio,p90,verdict);
        }

        String overall;
        if(validArms==branches.size())overall="VALID";
        else if(invalidArms==0&&(validArms+weakArms)==branches.size())overall="WEAK";
        else overall="INVALID";
        double pooledValid=allSamples==0?0:(double)allFieldValid/allSamples;
        double pooledAligned=allFieldValid==0?0:(double)allAligned/allFieldValid;
        boolean junctionValid=invalidArms==0 && weakArms==0 && validArms==branches.size();
        boolean junctionWeak=invalidArms==0 && !junctionValid;
        boolean topologyValid=branches.size()==3;
        System.out.printf(Locale.ROOT,
                "V84_JUNCTION_VALID seed=%d type=%s x=%.2fkm z=%.2fkm arms=%d valid=%d weak=%d invalid=%d pooledFieldValid=%.3f pooledAligned45=%.3f pooledErrorP90=%.2fdeg verdict=%s%n",
                anchor.seed,anchor.type,anchor.x/1000.0,anchor.z/1000.0,branches.size(),validArms,weakArms,invalidArms,
                pooledValid,pooledAligned,pct(allErrors,.90),junctionValid?"VALID":(junctionWeak?"WEAK":"INVALID"));
        System.out.printf(Locale.ROOT,
                "V84_TOPOLOGY_VALID seed=%d type=%s x=%.2fkm z=%.2fkm endpointDegree=%d exactTriple=%s verdict=%s%n",
                anchor.seed,anchor.type,anchor.x/1000.0,anchor.z/1000.0,branches.size(),topologyValid,topologyValid?"VALID":"INVALID");
    }

    /**
     * Independently audits field support and boundary-normal stability at the
     * junction center and along each arm at 0, 10 and 20 km. This verdict is
     * deliberately separate from geometric topology and arm alignment verdicts.
     */
    private static void validateJunctionField(TectonicPlateGenerator tect,Anchor anchor,
                                              List<Branch> branches,List<ChainPath> chains){
        TectonicPlateGenerator.Sample center=tect.sample((int)Math.round(anchor.x),(int)Math.round(anchor.z));
        double centerFactor=clamp(anchor.type==Type.RIDGE?center.ridgeFactor():center.trenchFactor());
        double centerNx=center.boundaryNormalX(),centerNz=center.boundaryNormalZ();
        boolean centerNormalValid=Math.hypot(centerNx,centerNz)>=1e-12;
        List<Double> normalErrors=new ArrayList<>();
        int totalSamples=1,fieldValid=centerFactor>=VALID?1:0;
        int normalPairs=0,stablePairs=0;

        for(Branch branch:branches){
            ChainPath cp=chains.get(branch.chainId);
            List<Anchor> path=chainPoints(cp);
            if(!branch.fromStart)Collections.reverse(path);
            double[] cumulative=new double[path.size()];
            for(int i=1;i<path.size();i++)
                cumulative[i]=cumulative[i-1]+dist(path.get(i-1).x,path.get(i-1).z,path.get(i).x,path.get(i).z);

            double previousNx=Double.NaN,previousNz=Double.NaN;
            boolean previousValid=false;
            for(int offsetKm:new int[]{0,10,20}){
                double at=offsetKm*1000.0;
                if(at>cumulative[cumulative.length-1])continue;
                PolylinePoint pp=pointAt(path,cumulative,at);
                TectonicPlateGenerator.Sample sm=tect.sample((int)Math.round(pp.x),(int)Math.round(pp.z));
                double factor=clamp(anchor.type==Type.RIDGE?sm.ridgeFactor():sm.trenchFactor());
                double nx=sm.boundaryNormalX(),nz=sm.boundaryNormalZ();
                boolean fieldOk=factor>=VALID;
                boolean normalOk=Math.hypot(nx,nz)>=1e-12;
                totalSamples++;
                if(fieldOk)fieldValid++;
                if(fieldOk&&normalOk){
                    if(centerFactor>=VALID&&centerNormalValid){
                        double error=axisError(nx,nz,centerNx,centerNz);
                        normalErrors.add(error);normalPairs++;if(error<=30.0)stablePairs++;
                    }else if(previousValid){
                        double error=axisError(nx,nz,previousNx,previousNz);
                        normalErrors.add(error);normalPairs++;if(error<=30.0)stablePairs++;
                    }
                }
                previousValid=fieldOk&&normalOk;
                if(previousValid){previousNx=nx;previousNz=nz;}
                System.out.printf(Locale.ROOT,
                    "V84_JUNCTION_FIELD_SAMPLE seed=%d type=%s chain=%d offset=%dkm factor=%.5f fieldValid=%s normalValid=%s%n",
                    anchor.seed,anchor.type,branch.chainId,offsetKm,factor,fieldOk,normalOk);
            }
        }

        double validRatio=totalSamples==0?0:(double)fieldValid/totalSamples;
        double stableRatio=normalPairs==0?0:(double)stablePairs/normalPairs;
        double normalP90=pct(normalErrors,.90);
        String verdict;
        if(centerFactor>=VALID&&validRatio>=.80&&normalPairs>0&&stableRatio>=.80&&
                Double.isFinite(normalP90)&&normalP90<=30.0){
            verdict="VALID";
        }else if(validRatio>=.50&&normalPairs>0&&stableRatio>=.50&&
                Double.isFinite(normalP90)&&normalP90<=45.0){
            verdict="WEAK";
        }else{
            verdict="INVALID";
        }
        System.out.printf(Locale.ROOT,
            "V84_JUNCTION_FIELD_VALID seed=%d type=%s x=%.2fkm z=%.2fkm centerFactor=%.5f centerFieldValid=%s samples=%d fieldValid=%d validRatio=%.3f normalPairs=%d stablePairs=%d stableRatio=%.3f normalTurnP90=%.2fdeg verdict=%s%n",
            anchor.seed,anchor.type,anchor.x/1000.0,anchor.z/1000.0,centerFactor,centerFactor>=VALID,
            totalSamples,fieldValid,validRatio,normalPairs,stablePairs,stableRatio,normalP90,verdict);
    }


    /**
     * V84 forensic-only diagnostics. Does not alter chain generation, filtering,
     * accepted topology, or the V82 verdict thresholds.
     *
     * 1) Dense 2.5 km samples along the first 30 km of each outward-oriented arm.
     * 2) A 5 km square field map over +/-30 km around the junction.
     * 3) Reports chain tangent, field tangent, factor support and normal turning
     *    independently so a field defect is not confused with a chain defect.
     */
    private static void runJunctionForensicsV83(TectonicPlateGenerator tect,Anchor anchor,
                                                List<Branch> branches,List<ChainPath> chains){
        System.out.printf(Locale.ROOT,
            "V84_FORENSICS_BEGIN seed=%d type=%s centerX=%.2fkm centerZ=%.2fkm armRange=0..30km armStep=2.5km grid=+/-30km gridStep=5km%n",
            anchor.seed,anchor.type,anchor.x/1000.0,anchor.z/1000.0);

        for(Branch branch:branches){
            ChainPath cp=chains.get(branch.chainId);
            List<Anchor> path=chainPoints(cp);
            if(!branch.fromStart)Collections.reverse(path);
            double[] cumulative=new double[path.size()];
            for(int i=1;i<path.size();i++)
                cumulative[i]=cumulative[i-1]+dist(path.get(i-1).x,path.get(i-1).z,path.get(i).x,path.get(i).z);
            double total=cumulative[cumulative.length-1];

            List<Double> factors=new ArrayList<>(),tangentErrors=new ArrayList<>(),normalTurns=new ArrayList<>(),chainTurns=new ArrayList<>();
            int valid=0,transitions=0,previousValid=-1;
            double firstValid=Double.NaN,lastValid=Double.NaN;
            double previousNx=Double.NaN,previousNz=Double.NaN,previousTx=Double.NaN,previousTz=Double.NaN;
            boolean havePreviousNormal=false,havePreviousTangent=false;

            for(int sampleIndex=0;sampleIndex<=12;sampleIndex++){
                double at=sampleIndex*2500.0;
                if(at>total)break;
                PolylinePoint pp=pointAt(path,cumulative,at);
                double before=Math.max(0,at-1250.0),after=Math.min(total,at+1250.0);
                PolylinePoint p0=pointAt(path,cumulative,before),p1=pointAt(path,cumulative,after);
                double chainTx=p1.x-p0.x,chainTz=p1.z-p0.z;
                TectonicPlateGenerator.Sample sm=tect.sample((int)Math.round(pp.x),(int)Math.round(pp.z));
                double factor=clamp(anchor.type==Type.RIDGE?sm.ridgeFactor():sm.trenchFactor());
                double nx=sm.boundaryNormalX(),nz=sm.boundaryNormalZ(),normalLength=Math.hypot(nx,nz);
                double fieldTx=-nz,fieldTz=nx;
                double tangentError=normalLength<1e-12?Double.NaN:axisError(chainTx,chainTz,fieldTx,fieldTz);
                boolean fieldOk=factor>=VALID;
                factors.add(factor);
                if(fieldOk){valid++;if(!Double.isFinite(firstValid))firstValid=at/1000.0;lastValid=at/1000.0;}
                int validInt=fieldOk?1:0;
                if(previousValid>=0&&previousValid!=validInt)transitions++;
                previousValid=validInt;
                if(fieldOk&&Double.isFinite(tangentError))tangentErrors.add(tangentError);
                if(normalLength>=1e-12&&havePreviousNormal)normalTurns.add(axisError(previousNx,previousNz,nx,nz));
                if(normalLength>=1e-12){previousNx=nx;previousNz=nz;havePreviousNormal=true;}
                double chainLength=Math.hypot(chainTx,chainTz);
                if(chainLength>1e-9){
                    chainTx/=chainLength;chainTz/=chainLength;
                    if(havePreviousTangent)chainTurns.add(axisError(previousTx,previousTz,chainTx,chainTz));
                    previousTx=chainTx;previousTz=chainTz;havePreviousTangent=true;
                }
                System.out.printf(Locale.ROOT,
                    "V84_ARM_DENSE_SAMPLE seed=%d type=%s chain=%d offsetKm=%.1f segment=%d segmentT=%.4f x=%.2fkm z=%.2fkm factor=%.5f fieldValid=%s normalMag=%.5f normal=(%.5f,%.5f) chainTangent=(%.5f,%.5f) fieldTangentError=%s%n",
                    anchor.seed,anchor.type,branch.chainId,at/1000.0,pp.segment,pp.t(),pp.x/1000.0,pp.z/1000.0,
                    factor,fieldOk,normalLength,nx,nz,
                    chainLength>1e-9?chainTx:Double.NaN,chainLength>1e-9?chainTz:Double.NaN,
                    Double.isFinite(tangentError)?String.format(Locale.ROOT,"%.2fdeg",tangentError):"NA");
            }
            int armSamples=factors.size();
            System.out.printf(Locale.ROOT,
                "V84_ARM_DENSE_SUMMARY seed=%d type=%s chain=%d samples=%d fieldValid=%d validRatio=%.3f transitions=%d firstValidKm=%s lastValidKm=%s factorP10/P50/P90=%.5f/%.5f/%.5f tangentErrorP50/P90=%.2f/%.2fdeg normalTurnP90=%.2fdeg chainTurnP90=%.2fdeg%n",
                anchor.seed,anchor.type,branch.chainId,armSamples,valid,armSamples==0?0:(double)valid/armSamples,
                transitions,Double.isFinite(firstValid)?String.format(Locale.ROOT,"%.1f",firstValid):"NA",
                Double.isFinite(lastValid)?String.format(Locale.ROOT,"%.1f",lastValid):"NA",
                pct(factors,.10),pct(factors,.50),pct(factors,.90),
                pct(tangentErrors,.50),pct(tangentErrors,.90),pct(normalTurns,.90),pct(chainTurns,.90));
        }

        final int cells=13;
        final double[][] factorGrid=new double[cells][cells];
        final double[][] nxGrid=new double[cells][cells];
        final double[][] nzGrid=new double[cells][cells];
        final boolean[][] normalGrid=new boolean[cells][cells];
        List<Double> gridFactors=new ArrayList<>(),gridNormalTurns=new ArrayList<>();
        int gridValid=0,gridNormalValid=0;
        for(int iz=0;iz<cells;iz++){
            double dz=(iz-6)*5000.0;
            for(int ix=0;ix<cells;ix++){
                double dx=(ix-6)*5000.0;
                double x=anchor.x+dx,z=anchor.z+dz;
                TectonicPlateGenerator.Sample sm=tect.sample((int)Math.round(x),(int)Math.round(z));
                double factor=clamp(anchor.type==Type.RIDGE?sm.ridgeFactor():sm.trenchFactor());
                double nx=sm.boundaryNormalX(),nz=sm.boundaryNormalZ(),nm=Math.hypot(nx,nz);
                factorGrid[iz][ix]=factor;nxGrid[iz][ix]=nx;nzGrid[iz][ix]=nz;
                normalGrid[iz][ix]=nm>=1e-12;
                gridFactors.add(factor);
                if(factor>=VALID)gridValid++;
                if(nm>=1e-12)gridNormalValid++;
                System.out.printf(Locale.ROOT,
                    "V84_FIELD_GRID_SAMPLE seed=%d type=%s dxKm=%+d dzKm=%+d factor=%.5f fieldValid=%s normalMag=%.5f normal=(%.5f,%.5f)%n",
                    anchor.seed,anchor.type,(int)(dx/1000),(int)(dz/1000),factor,factor>=VALID,nm,nx,nz);
            }
        }
        for(int iz=0;iz<cells;iz++)for(int ix=0;ix<cells;ix++){
            if(!normalGrid[iz][ix])continue;
            if(ix+1<cells&&normalGrid[iz][ix+1])
                gridNormalTurns.add(axisError(nxGrid[iz][ix],nzGrid[iz][ix],nxGrid[iz][ix+1],nzGrid[iz][ix+1]));
            if(iz+1<cells&&normalGrid[iz+1][ix])
                gridNormalTurns.add(axisError(nxGrid[iz][ix],nzGrid[iz][ix],nxGrid[iz+1][ix],nzGrid[iz+1][ix]));
        }
        TectonicPlateGenerator.Sample center=tect.sample((int)Math.round(anchor.x),(int)Math.round(anchor.z));
        double centerFactor=clamp(anchor.type==Type.RIDGE?center.ridgeFactor():center.trenchFactor());
        System.out.printf(Locale.ROOT,
            "V84_FIELD_GRID_SUMMARY seed=%d type=%s centerFactor=%.5f cells=%d fieldValid=%d validRatio=%.3f normalValid=%d normalTurnP50/P90=%.2f/%.2fdeg factorP10/P50/P90=%.5f/%.5f/%.5f%n",
            anchor.seed,anchor.type,centerFactor,cells*cells,gridValid,(double)gridValid/(cells*cells),gridNormalValid,
            pct(gridNormalTurns,.50),pct(gridNormalTurns,.90),
            pct(gridFactors,.10),pct(gridFactors,.50),pct(gridFactors,.90));
        System.out.printf(Locale.ROOT,"V84_FORENSICS_END seed=%d type=%s%n",anchor.seed,anchor.type);
    }


    /**
     * V84 forensic-only extension:
     * - 0.5 km arm sampling to expose narrow field transitions.
     * - Signed normal turns (unlike axisError, these retain 180-degree flips).
     * - Dense 2 km field grid with maximum adjacent factor/normal discontinuities.
     * - Endpoint-to-endpoint chord and first/last segment audit, including stored
     *   candidate tangent versus actual segment tangent.
     *
     * No candidate generation, chain acceptance, or topology logic is changed.
     */
    private static void runJunctionForensicsV84(TectonicPlateGenerator tect,Anchor anchor,
                                                 List<Branch> branches,List<ChainPath> chains) {
        System.out.printf(Locale.ROOT,
            "V84_FORENSICS_BEGIN seed=%d type=%s centerX=%.2fkm centerZ=%.2fkm armStep=0.5km armRange=25km grid=+/-30km gridStep=2km%n",
            anchor.seed,anchor.type,anchor.x/1000.0,anchor.z/1000.0);
        System.out.printf(Locale.ROOT,
            "V84_CHAIN_BUILD_POLICY maxAxisErrorDeg=%.1f searchAlongKm=%.1f searchSideKm=%.1f searchStepKm=%.1f maxHopKm=%.1f costAxisWeight=2.0%n",
            MAX_AXIS_ERROR,SEARCH_ALONG,SEARCH_SIDE,SEARCH_STEP,MAX_HOP);

        for (Branch branch : branches) {
            ChainPath cp=chains.get(branch.chainId);
            List<Anchor> path=chainPoints(cp);
            if(!branch.fromStart)Collections.reverse(path);
            double[] cumulative=new double[path.size()];
            for(int i=1;i<path.size();i++)
                cumulative[i]=cumulative[i-1]+dist(path.get(i-1).x,path.get(i-1).z,path.get(i).x,path.get(i).z);
            double total=cumulative[cumulative.length-1];
            Anchor outwardEnd=path.get(path.size()-1);
            double chordX=outwardEnd.x-anchor.x,chordZ=outwardEnd.z-anchor.z;
            double chordBearing=normalizeDegrees(Math.toDegrees(Math.atan2(chordZ,chordX)));

            System.out.printf(Locale.ROOT,
                "V84_CHAIN_ENDPOINT_AUDIT seed=%d type=%s chain=%d fromStart=%s start=(%.3f,%.3f) end=(%.3f,%.3f) junction=(%.3f,%.3f) farEndpoint=(%.3f,%.3f) chordKm=%.2f chordBearing=%.2fdeg outwardBearing=%.2fdeg nodes=%d%n",
                anchor.seed,anchor.type,branch.chainId,branch.fromStart,
                cp.start.x/1000.0,cp.start.z/1000.0,cp.end.x/1000.0,cp.end.z/1000.0,
                anchor.x/1000.0,anchor.z/1000.0,outwardEnd.x/1000.0,outwardEnd.z/1000.0,
                total/1000.0,chordBearing,normalizeDegrees(Math.toDegrees(branch.angle)),cp.nodes.size());

            int printed=0;
            for(int i=0;i<path.size()-1;i++) {
                Anchor p=path.get(i),q=path.get(i+1);
                double dx=q.x-p.x,dz=q.z-p.z;
                double segmentBearing=normalizeDegrees(Math.toDegrees(Math.atan2(dz,dx)));
                TectonicPlateGenerator.Sample sm=tect.sample((int)Math.round(p.x),(int)Math.round(p.z));
                double nx=sm.boundaryNormalX(),nz=sm.boundaryNormalZ();
                double factor=clamp(anchor.type==Type.RIDGE?sm.ridgeFactor():sm.trenchFactor());
                double storedError=axisError(dx,dz,q.tx,q.tz);
                double fieldError=axisError(dx,dz,-nz,nx);
                if(printed<6 || i>=path.size()-4) {
                    System.out.printf(Locale.ROOT,
                        "V84_CHAIN_SEGMENT_AUDIT seed=%d type=%s chain=%d outwardSegment=%d fromKm=%.2f toKm=%.2f hopKm=%.2f bearing=%.2fdeg storedNodeTangent=(%.5f,%.5f) storedTangentError=%.2fdeg fieldFactor=%.5f normal=(%.5f,%.5f) fieldAxisError=%.2fdeg%n",
                        anchor.seed,anchor.type,branch.chainId,i,cumulative[i]/1000.0,cumulative[i+1]/1000.0,
                        Math.hypot(dx,dz)/1000.0,segmentBearing,q.tx,q.tz,storedError,factor,nx,nz,fieldError);
                    printed++;
                }
            }

            List<Double> factors=new ArrayList<>(),axisTurns=new ArrayList<>(),signedTurns=new ArrayList<>(),axisErrors=new ArrayList<>();
            double prevNx=Double.NaN,prevNz=Double.NaN,prevFactor=Double.NaN;
            boolean havePrev=false;
            double maxFactorDelta=-1,maxAxisTurn=-1,maxSignedTurn=-1;
            double factorAt=Double.NaN,axisAt=Double.NaN,signedAt=Double.NaN;
            int factorTransitions=0,previousValid=-1,signFlipPairs=0;
            for(int k=0;k<=50;k++) {
                double at=k*500.0;
                if(at>total)break;
                PolylinePoint pp=pointAt(path,cumulative,at);
                PolylinePoint p0=pointAt(path,cumulative,Math.max(0,at-250.0));
                PolylinePoint p1=pointAt(path,cumulative,Math.min(total,at+250.0));
                double cx=p1.x-p0.x,cz=p1.z-p0.z;
                TectonicPlateGenerator.Sample sm=tect.sample((int)Math.round(pp.x),(int)Math.round(pp.z));
                double factor=clamp(anchor.type==Type.RIDGE?sm.ridgeFactor():sm.trenchFactor());
                double nx=sm.boundaryNormalX(),nz=sm.boundaryNormalZ(),nm=Math.hypot(nx,nz);
                double chainError=axisError(cx,cz,-nz,nx);
                factors.add(factor);if(factor>=VALID)axisErrors.add(chainError);
                int isValid=factor>=VALID?1:0;
                if(previousValid>=0&&previousValid!=isValid)factorTransitions++;
                previousValid=isValid;
                if(havePrev&&nm>=1e-12) {
                    double delta=Math.abs(factor-prevFactor);
                    double axisTurn=axisError(prevNx,prevNz,nx,nz);
                    double signedTurn=Math.abs(signedAngleDegrees(prevNx,prevNz,nx,nz));
                    axisTurns.add(axisTurn);signedTurns.add(signedTurn);
                    if(delta>maxFactorDelta){maxFactorDelta=delta;factorAt=at/1000.0;}
                    if(axisTurn>maxAxisTurn){maxAxisTurn=axisTurn;axisAt=at/1000.0;}
                    if(signedTurn>maxSignedTurn){maxSignedTurn=signedTurn;signedAt=at/1000.0;}
                    if(prevNx*nx+prevNz*nz<0)signFlipPairs++;
                }
                if(nm>=1e-12){prevNx=nx;prevNz=nz;prevFactor=factor;havePrev=true;}
                System.out.printf(Locale.ROOT,
                    "V84_ARM_ULTRADENSE seed=%d type=%s chain=%d offsetKm=%.1f x=%.3fkm z=%.3fkm factor=%.6f fieldValid=%s normal=(%.6f,%.6f) chainFieldAxisError=%.2fdeg%n",
                    anchor.seed,anchor.type,branch.chainId,at/1000.0,pp.x/1000.0,pp.z/1000.0,
                    factor,factor>=VALID,nx,nz,chainError);
            }
            System.out.printf(Locale.ROOT,
                "V84_ARM_ULTRADENSE_SUMMARY seed=%d type=%s chain=%d samples=%d factorTransitions=%d signFlipPairs=%d maxFactorDelta=%.6f atKm=%.1f maxAxisNormalTurn=%.2fdeg atKm=%.1f maxSignedNormalTurn=%.2fdeg atKm=%.1f axisTurnP90=%.2fdeg signedTurnP90=%.2fdeg chainFieldErrorP50/P90=%.2f/%.2fdeg factorP10/P50/P90=%.6f/%.6f/%.6f%n",
                anchor.seed,anchor.type,branch.chainId,factors.size(),factorTransitions,signFlipPairs,
                maxFactorDelta,factorAt,maxAxisTurn,axisAt,maxSignedTurn,signedAt,
                pct(axisTurns,.90),pct(signedTurns,.90),pct(axisErrors,.50),pct(axisErrors,.90),
                pct(factors,.10),pct(factors,.50),pct(factors,.90));
        }

        final int cells=31;
        final double step=2000.0;
        double[][] factor=new double[cells][cells],nx=new double[cells][cells],nz=new double[cells][cells];
        boolean[][] normalValid=new boolean[cells][cells];
        int validCount=0,normalCount=0;
        for(int iz=0;iz<cells;iz++)for(int ix=0;ix<cells;ix++) {
            double dx=(ix-15)*step,dz=(iz-15)*step;
            TectonicPlateGenerator.Sample sm=tect.sample((int)Math.round(anchor.x+dx),(int)Math.round(anchor.z+dz));
            factor[iz][ix]=clamp(anchor.type==Type.RIDGE?sm.ridgeFactor():sm.trenchFactor());
            nx[iz][ix]=sm.boundaryNormalX();nz[iz][ix]=sm.boundaryNormalZ();
            normalValid[iz][ix]=Math.hypot(nx[iz][ix],nz[iz][ix])>=1e-12;
            if(factor[iz][ix]>=VALID)validCount++;
            if(normalValid[iz][ix])normalCount++;
        }
        double maxDelta=-1,maxAxis=-1,maxSigned=-1;
        int deltaX=0,deltaZ=0,axisX=0,axisZ=0,signedX=0,signedZ=0;
        String deltaDir="NA",axisDir="NA",signedDir="NA";
        int signFlips=0,edges=0;
        List<Double> allDeltas=new ArrayList<>(),allAxisTurns=new ArrayList<>(),allSignedTurns=new ArrayList<>();
        for(int iz=0;iz<cells;iz++)for(int ix=0;ix<cells;ix++) {
            for(int d=0;d<2;d++) {
                int jx=ix+(d==0?1:0),jz=iz+(d==1?1:0);
                if(jx>=cells||jz>=cells||!normalValid[iz][ix]||!normalValid[jz][jx])continue;
                double df=Math.abs(factor[iz][ix]-factor[jz][jx]);
                double at=axisError(nx[iz][ix],nz[iz][ix],nx[jz][jx],nz[jz][jx]);
                double st=Math.abs(signedAngleDegrees(nx[iz][ix],nz[iz][ix],nx[jz][jx],nz[jz][jx]));
                allDeltas.add(df);allAxisTurns.add(at);allSignedTurns.add(st);edges++;
                if(nx[iz][ix]*nx[jz][jx]+nz[iz][ix]*nz[jz][jx]<0)signFlips++;
                if(df>maxDelta){maxDelta=df;deltaX=ix;deltaZ=iz;deltaDir=d==0?"EAST":"SOUTH";}
                if(at>maxAxis){maxAxis=at;axisX=ix;axisZ=iz;axisDir=d==0?"EAST":"SOUTH";}
                if(st>maxSigned){maxSigned=st;signedX=ix;signedZ=iz;signedDir=d==0?"EAST":"SOUTH";}
            }
        }
        System.out.printf(Locale.ROOT,
            "V84_FIELD_GRID_SUMMARY seed=%d type=%s cells=%d fieldValid=%d validRatio=%.3f normalValid=%d edges=%d signFlipEdges=%d factorDeltaP50/P90=%.6f/%.6f axisTurnP50/P90=%.2f/%.2fdeg signedTurnP50/P90=%.2f/%.2fdeg%n",
            anchor.seed,anchor.type,cells*cells,validCount,(double)validCount/(cells*cells),normalCount,edges,signFlips,
            pct(allDeltas,.50),pct(allDeltas,.90),pct(allAxisTurns,.50),pct(allAxisTurns,.90),
            pct(allSignedTurns,.50),pct(allSignedTurns,.90));
        printGridMaximum("FACTOR_DELTA",anchor,deltaX,deltaZ,deltaDir,maxDelta,
            factor[deltaZ][deltaX],
            factor[deltaZ+(deltaDir.equals("SOUTH")?1:0)][deltaX+(deltaDir.equals("EAST")?1:0)]);
        printNormalGridMaximum("NORMAL_AXIS_TURN",anchor,axisX,axisZ,axisDir,maxAxis,nx,nz);
        printNormalGridMaximum("NORMAL_SIGNED_TURN",anchor,signedX,signedZ,signedDir,maxSigned,nx,nz);
        System.out.printf(Locale.ROOT,"V84_FORENSICS_END seed=%d type=%s%n",anchor.seed,anchor.type);
    }

    private static void printGridMaximum(String kind,Anchor anchor,int ix,int iz,String direction,
                                         double value,double a,double b) {
        double x=(ix-15)*2.0,z=(iz-15)*2.0;
        System.out.printf(Locale.ROOT,
            "V84_FIELD_GRID_MAX kind=%s seed=%d type=%s fromOffset=(%.1f,%.1f)km direction=%s value=%.6f endpointA=%.6f endpointB=%.6f%n",
            kind,anchor.seed,anchor.type,x,z,direction,value,a,b);
    }


    private static void printNormalGridMaximum(String kind,Anchor anchor,int ix,int iz,String direction,
                                                double value,double[][] nx,double[][] nz) {
        int jx=ix+(direction.equals("EAST")?1:0),jz=iz+(direction.equals("SOUTH")?1:0);
        System.out.printf(Locale.ROOT,
            "V84_FIELD_GRID_MAX kind=%s seed=%d type=%s fromOffset=(%.1f,%.1f)km direction=%s value=%.3fdeg normalA=(%.6f,%.6f) normalB=(%.6f,%.6f)%n",
            kind,anchor.seed,anchor.type,(ix-15)*2.0,(iz-15)*2.0,direction,value,
            nx[iz][ix],nz[iz][ix],nx[jz][jx],nz[jz][jx]);
    }

    private static double signedAngleDegrees(double ax,double az,double bx,double bz) {
        if(Math.hypot(ax,az)<1e-12||Math.hypot(bx,bz)<1e-12)return Double.NaN;
        return Math.toDegrees(Math.atan2(ax*bz-az*bx,ax*bx+az*bz));
    }

    private static void printSelectedChainTrace(TectonicPlateGenerator tect,List<ChainPath> chains,
                                                long expectedSeed,Type expectedType,int chainId){
        if(chainId<0 || chainId>=chains.size()) {
            System.out.printf(Locale.ROOT,
                "V84_SELECTED_CHAIN_KEY_NOT_FOUND requested=(%d,%s,%d) chainCount=%d reason=INDEX_OUT_OF_RANGE%n",
                expectedSeed,expectedType,chainId,chains.size());
            return;
        }
        ChainPath cp=chains.get(chainId);
        boolean exactKey=cp.start.seed==expectedSeed && cp.end.seed==expectedSeed &&
                cp.start.type==expectedType && cp.end.type==expectedType &&
                cp.nodes.stream().allMatch(node -> node.seed==expectedSeed && node.type==expectedType);
        if(!exactKey) {
            System.out.printf(Locale.ROOT,
                "V84_SELECTED_CHAIN_KEY_NOT_FOUND requested=(%d,%s,%d) actual=(%d,%s,%d) reason=COMPOSITE_KEY_MISMATCH TRACE=SKIPPED%n",
                expectedSeed,expectedType,chainId,cp.start.seed,cp.start.type,chainId);
            return;
        }
        List<Anchor> path=chainPoints(cp);
        double[] cumulative=new double[path.size()];
        for(int i=1;i<path.size();i++)
            cumulative[i]=cumulative[i-1]+dist(path.get(i-1).x,path.get(i-1).z,path.get(i).x,path.get(i).z);
        double total=cumulative[cumulative.length-1];
        System.out.printf(Locale.ROOT,
            "V84_SELECTED_CHAIN_BEGIN seed=%d type=%s chainId=%d totalLength=%.2fkm nodes=%d%n",
            expectedSeed,expectedType,chainId,total/1000,cp.nodes.size());
        for(double at=0;at<=total;at+=25_000){
            PolylinePoint pp=pointAt(path,cumulative,at);
            TectonicPlateGenerator.Sample sm=tect.sample((int)Math.round(pp.x),(int)Math.round(pp.z));
            Anchor p=path.get(pp.segment),q=path.get(pp.segment+1);
            double tx=-sm.boundaryNormalZ(),tz=sm.boundaryNormalX();
            System.out.printf(Locale.ROOT,
                "V84_SELECTED_CHAIN_SCAN seed=%d type=%s chainId=%d distanceKm=%.2f segment=%d x=%.2fkm z=%.2fkm ridge=%.5f trench=%.5f normal=(%.5f,%.5f) pathAxisError=%.2fdeg%n",
                expectedSeed,expectedType,chainId,at/1000,pp.segment,pp.x/1000,pp.z/1000,
                clamp(sm.ridgeFactor()),clamp(sm.trenchFactor()),sm.boundaryNormalX(),sm.boundaryNormalZ(),
                axisError(q.x-p.x,q.z-p.z,tx,tz));
        }
        if(total%25_000>1) {
            PolylinePoint pp=pointAt(path,cumulative,total);
            TectonicPlateGenerator.Sample sm=tect.sample((int)Math.round(pp.x),(int)Math.round(pp.z));
            System.out.printf(Locale.ROOT,
                "V84_SELECTED_CHAIN_SCAN seed=%d type=%s chainId=%d distanceKm=%.2f segment=%d x=%.2fkm z=%.2fkm ridge=%.5f trench=%.5f%n",
                expectedSeed,expectedType,chainId,total/1000,pp.segment,pp.x/1000,pp.z/1000,
                clamp(sm.ridgeFactor()),clamp(sm.trenchFactor()));
        }
        System.out.println("V84_SELECTED_CHAIN_END");
    }

    private static PolylinePoint pointAt(List<Anchor> path,double[] cumulative,double distance){
        int i=0;while(i<cumulative.length-2&&cumulative[i+1]<distance)i++;
        Anchor p=path.get(i),q=path.get(i+1);double len=cumulative[i+1]-cumulative[i];
        double t=len<1e-9?0:Math.max(0,Math.min(1,(distance-cumulative[i])/len));
        return new PolylinePoint(p.x+(q.x-p.x)*t,p.z+(q.z-p.z)*t,i,t);
    }

    private record PolylinePoint(double x,double z,int segment,double t){}

    /**
     * V86 diagnostic-only per-arm field continuation audit.
     * Measures each geometric arm independently from the junction to 400 km,
     * detects the first sustained loss of target-field support/alignment, and
     * compares field-axis and two-sided factor signatures between arms.
     * These are field-continuity proxies only: Sample has no plate IDs or
     * relative-velocity vectors, so this cannot prove tectonic plate identity.
     */
    private static void runJunctionBoundaryAttributionV86(TectonicPlateGenerator tect, Anchor anchor,
                                                           List<Branch> branches, List<ChainPath> chains) {
        final int[] alongKm = {0, 5, 10, 20, 40, 80, 120, 160, 240, 320, 400};
        final int[] acrossKm = {5, 15, 30};
        final double factorThreshold = VALID;
        final double alignmentThreshold = 45.0;
        final List<V86ArmAudit> audits = new ArrayList<>();
        TectonicPlateGenerator.Sample center = tect.sample((int)Math.round(anchor.x), (int)Math.round(anchor.z));
        double cnx=center.boundaryNormalX(), cnz=center.boundaryNormalZ(), cn=Math.hypot(cnx,cnz);
        if(cn>1e-12){cnx/=cn;cnz/=cn;}
        System.out.printf(Locale.ROOT,
            "V86_TRIPLE_BEGIN seed=%d type=%s x=%.2fkm z=%.2fkm arms=%d centerTargetFactor=%.5f centerNormalValid=%s%n",
            anchor.seed,anchor.type,anchor.x/1000.0,anchor.z/1000.0,branches.size(),
            clamp(anchor.type==Type.RIDGE?center.ridgeFactor():center.trenchFactor()),cn>1e-12);

        for(Branch branch:branches){
            ChainPath cp=chains.get(branch.chainId);
            List<Anchor> path=chainPoints(cp);
            if(!branch.fromStart)Collections.reverse(path);
            double[] cumulative=new double[path.size()];
            for(int i=1;i<path.size();i++)
                cumulative[i]=cumulative[i-1]+dist(path.get(i-1).x,path.get(i-1).z,path.get(i).x,path.get(i).z);
            double total=cumulative[cumulative.length-1];
            List<V86Point> points=new ArrayList<>();
            List<Double> validErrors=new ArrayList<>(), normalTurns=new ArrayList<>();
            int validCount=0, alignedCount=0, normalCount=0;
            double targetSum=0, ridgeSum=0, trenchSum=0, nxSum=0, nzSum=0;
            int firstValid=-1, firstSustainedExit=-1, currentRun=0, maxRun=0;
            int consecutiveBad=0, pendingBadDistance=-1; boolean entered=false, exited=false;
            for(int distanceKm:alongKm){
                double at=distanceKm*1000.0;
                if(at>total)continue;
                PolylinePoint pp=pointAt(path,cumulative,at);
                Anchor p=path.get(pp.segment),q=path.get(pp.segment+1);
                double ax=q.x-p.x,az=q.z-p.z,al=Math.hypot(ax,az);
                if(al>1e-12){ax/=al;az/=al;}
                TectonicPlateGenerator.Sample sm=tect.sample((int)Math.round(pp.x),(int)Math.round(pp.z));
                double target=clamp(anchor.type==Type.RIDGE?sm.ridgeFactor():sm.trenchFactor());
                double ridge=clamp(sm.ridgeFactor()),trench=clamp(sm.trenchFactor());
                double nx=sm.boundaryNormalX(),nz=sm.boundaryNormalZ(),nl=Math.hypot(nx,nz);
                boolean normalOk=nl>1e-12;
                if(normalOk){nx/=nl;nz/=nl;}
                double alignment=normalOk?axisError(ax,az,-nz,nx):Double.NaN;
                boolean fieldOk=target>=factorThreshold;
                boolean aligned=fieldOk&&normalOk&&Double.isFinite(alignment)&&alignment<=alignmentThreshold;
                points.add(new V86Point(distanceKm,target,ridge,trench,nx,nz,normalOk,alignment,fieldOk,aligned));
                if(fieldOk){validCount++;targetSum+=target;if(firstValid<0)firstValid=distanceKm;}
                if(aligned){alignedCount++;validErrors.add(alignment);}
                if(normalOk){normalCount++;nxSum+=nx;nzSum+=nz;if(cn>1e-12)normalTurns.add(axisError(nx,nz,cnx,cnz));}
                if(distanceKm>=20){
                    if(aligned){currentRun++;maxRun=Math.max(maxRun,currentRun);consecutiveBad=0;entered=true;}
                    else if(entered&&!exited){
                        if(consecutiveBad==0)pendingBadDistance=distanceKm;
                        consecutiveBad++;
                        if(consecutiveBad>=2){firstSustainedExit=pendingBadDistance;exited=true;}
                    }
                }
                System.out.printf(Locale.ROOT,
                    "V86_ARM_POINT seed=%d type=%s chain=%d alongKm=%d target=%.5f ridge=%.5f trench=%.5f normalValid=%s normal=(%.5f,%.5f) alignmentError=%.2f fieldValid=%s aligned=%s%n",
                    anchor.seed,branch.type,branch.chainId,distanceKm,target,ridge,trench,normalOk,nx,nz,alignment,fieldOk,aligned);
                if(normalOk){
                    for(int sideKm:acrossKm){
                        double d=sideKm*1000.0;
                        TectonicPlateGenerator.Sample minus=tect.sample((int)Math.round(pp.x-nx*d),(int)Math.round(pp.z-nz*d));
                        TectonicPlateGenerator.Sample plus=tect.sample((int)Math.round(pp.x+nx*d),(int)Math.round(pp.z+nz*d));
                        double mr=clamp(minus.ridgeFactor()),mt=clamp(minus.trenchFactor());
                        double pr=clamp(plus.ridgeFactor()),pt=clamp(plus.trenchFactor());
                        System.out.printf(Locale.ROOT,
                            "V86_TWO_SIDED seed=%d type=%s chain=%d alongKm=%d acrossKm=%d minusRidge=%.5f minusTrench=%.5f plusRidge=%.5f plusTrench=%.5f ridgeDelta=%.5f trenchDelta=%.5f%n",
                            anchor.seed,branch.type,branch.chainId,distanceKm,sideKm,mr,mt,pr,pt,Math.abs(pr-mr),Math.abs(pt-mt));
                    }
                }
            }
            int analyzed=0,alignedAnalyzed=0;
            for(V86Point pt:points)if(pt.distanceKm>=20){analyzed++;if(pt.aligned)alignedAnalyzed++;}
            double support=analyzed==0?0:(double)points.stream().filter(pt->pt.distanceKm>=20&&pt.fieldValid).count()/analyzed;
            double alignment=analyzed==0?0:(double)alignedAnalyzed/analyzed;
            double validAlignment=points.stream().filter(pt->pt.distanceKm>=20&&pt.fieldValid&&pt.normalValid).count()==0?0:
                (double)points.stream().filter(pt->pt.distanceKm>=20&&pt.aligned).count()/
                points.stream().filter(pt->pt.distanceKm>=20&&pt.fieldValid&&pt.normalValid).count();
            boolean coherent=analyzed>=5&&support>=0.50&&alignment>=0.60&&maxRun>=2&&normalCount>=4;
            double meanNx=nxSum,meanNz=nzSum,meanNorm=Math.hypot(meanNx,meanNz);
            if(meanNorm>1e-12){meanNx/=meanNorm;meanNz/=meanNorm;}
            V86ArmAudit audit=new V86ArmAudit(branch.chainId,branch.angle,points,coherent,support,alignment,validAlignment,
                firstValid,firstSustainedExit,maxRun,meanNx,meanNz,normalCount,
                points.stream().mapToDouble(V86Point::ridge).average().orElse(0),
                points.stream().mapToDouble(V86Point::trench).average().orElse(0));
            audits.add(audit);
            System.out.printf(Locale.ROOT,
                "V86_ARM_SUMMARY seed=%d type=%s chain=%d samples=%d analyzed20to400=%d fieldSupport=%.3f alignedCoverage=%.3f alignedAmongValid=%.3f firstValidKm=%s firstSustainedExitKm=%s maxAlignedRunSamples=%d normalSamples=%d normalTurnP90=%.2fdeg coherent=%s%n",
                anchor.seed,branch.type,branch.chainId,points.size(),analyzed,support,alignment,validAlignment,
                firstValid<0?"NA":Integer.toString(firstValid),firstSustainedExit<0?"NONE":Integer.toString(firstSustainedExit),
                maxRun,normalCount,pct(normalTurns,.90),coherent);
        }

        int coherentArms=(int)audits.stream().filter(a->a.coherent).count();
        int distinctPairs=0,comparedPairs=0;
        for(int i=0;i<audits.size();i++)for(int j=i+1;j<audits.size();j++){
            V86ArmAudit a=audits.get(i),b=audits.get(j);
            double axisDifference=(a.normalCount>0&&b.normalCount>0)?axisError(a.meanNx,a.meanNz,b.meanNx,b.meanNz):Double.NaN;
            List<Double> factorDistances=new ArrayList<>();
            for(V86Point pa:a.points)for(V86Point pb:b.points)
                if(pa.distanceKm==pb.distanceKm){
                    double fa=anchor.type==Type.RIDGE?pa.ridge:pa.trench;
                    double fb=anchor.type==Type.RIDGE?pb.ridge:pb.trench;
                    factorDistances.add(Math.abs(fa-fb));
                }
            double factorDelta=pct(factorDistances,.50);
            boolean distinct=Double.isFinite(axisDifference)&&axisDifference>=20.0 || factorDelta>=0.15;
            if(Double.isFinite(axisDifference))comparedPairs++;
            if(distinct)distinctPairs++;
            System.out.printf(Locale.ROOT,
                "V86_ARM_PAIR seed=%d type=%s chainA=%d chainB=%d meanNormalAxisDifference=%.2fdeg medianTargetFactorDifference=%.5f distinctFieldSignatureProxy=%s%n",
                anchor.seed,anchor.type,a.chainId,b.chainId,axisDifference,factorDelta,distinct);
        }
        String classification;
        if(audits.size()!=3 || audits.stream().anyMatch(a->a.points.size()<5) || comparedPairs<3){
            classification="UNVERIFIABLE_TRIPLE";
        }else if(coherentArms==3 && distinctPairs>=2){
            classification="FIELD_COHERENT_TRIPLE";
        }else if(coherentArms<=1){
            classification="GEOMETRIC_TRIPLE";
        }else{
            classification="UNVERIFIABLE_TRIPLE";
        }
        System.out.printf(Locale.ROOT,
            "V86_TRIPLE_CLASSIFICATION seed=%d type=%s geometricArms=%d coherentArms=%d distinctFieldSignaturePairs=%d/%d classification=%s plateIdentityAvailable=false%n",
            anchor.seed,anchor.type,audits.size(),coherentArms,distinctPairs,comparedPairs,classification);
        System.out.printf(Locale.ROOT,
            "V86_INTERPRETATION seed=%d type=%s note=field-signature-proxy-only; distinctFieldSignaturePairs do_not_establish_distinct_plate_pairs%n",
            anchor.seed,anchor.type);
        System.out.println("V86_TRIPLE_END");
    }

    private record V86Point(int distanceKm,double target,double ridge,double trench,
                            double nx,double nz,boolean normalValid,double alignmentError,
                            boolean fieldValid,boolean aligned) {}
    private record V86ArmAudit(int chainId,double bearing,List<V86Point> points,boolean coherent,
                               double support,double alignment,double validAlignment,int firstValidKm,
                               int firstExitKm,int maxRun,double meanNx,double meanNz,int normalCount,
                               double meanRidge,double meanTrench) {}

    private static void printFieldTrace(String label,TectonicPlateGenerator tect,double x,double z,Type type,double dx,double dz){
        TectonicPlateGenerator.Sample sm=tect.sample((int)Math.round(x),(int)Math.round(z));
        double tx=-sm.boundaryNormalZ(),tz=sm.boundaryNormalX();
        double err=(Math.hypot(dx,dz)>1e-9)?axisError(dx,dz,tx,tz):Double.NaN;
        System.out.printf(Locale.ROOT,"V84_FIELD label=%s x=%.2fkm z=%.2fkm ridge=%.5f trench=%.5f normal=(%.5f,%.5f) fieldTangent=(%.5f,%.5f) tangentError=%s%n",label,x/1000,z/1000,clamp(sm.ridgeFactor()),clamp(sm.trenchFactor()),sm.boundaryNormalX(),sm.boundaryNormalZ(),tx,tz,Double.isFinite(err)?String.format(Locale.ROOT,"%.2fdeg",err):"NA");
    }

    private static String classifyJunction(List<Double> bearings){
        if(bearings.size()==3){
            double[] gaps=new double[3];
            for(int i=0;i<3;i++)gaps[i]=(i<2?bearings.get(i+1):bearings.get(0)+360)-bearings.get(i);
            Arrays.sort(gaps);
            if(gaps[0]>=90&&gaps[2]<=150)return "THREE_ARM_BALANCED";
            if(gaps[0]<30)return "THREE_ARM_CLUSTERED";
            return "THREE_ARM_ASYMMETRIC";
        }
        if(bearings.size()==4)return "FOUR_ARM";
        return "MULTI_ARM";
    }
    private static double normalizeDegrees(double d){d%=360;if(d<0)d+=360;return d;}
    private static boolean bboxOverlap(Segment a,Segment b){
        double eps=1e-6;
        return Math.max(Math.min(a.x1,a.x2),Math.min(b.x1,b.x2))<=Math.min(Math.max(a.x1,a.x2),Math.max(b.x1,b.x2))+eps
            &&Math.max(Math.min(a.z1,a.z2),Math.min(b.z1,b.z2))<=Math.min(Math.max(a.z1,a.z2),Math.max(b.z1,b.z2))+eps;
    }
    private static boolean bboxNear(Segment a,Segment b,double margin){
        return Math.max(Math.min(a.x1,a.x2),Math.min(b.x1,b.x2))<=Math.min(Math.max(a.x1,a.x2),Math.max(b.x1,b.x2))+margin
            &&Math.max(Math.min(a.z1,a.z2),Math.min(b.z1,b.z2))<=Math.min(Math.max(a.z1,a.z2),Math.max(b.z1,b.z2))+margin;
    }
    private static SegmentRelation segmentRelation(Segment a,Segment b){
        double rx=a.x2-a.x1,rz=a.z2-a.z1,sx=b.x2-b.x1,sz=b.z2-b.z1;
        double rlen=Math.hypot(rx,rz),slen=Math.hypot(sx,sz);if(rlen<1e-9||slen<1e-9)return SegmentRelation.none();
        double qx=b.x1-a.x1,qz=b.z1-a.z1,den=cross(rx,rz,sx,sz);
        double parallelTol=RELATION_EPS*rlen*slen;
        if(Math.abs(den)<=parallelTol){
            double col=cross(qx,qz,rx,rz);
            if(Math.abs(col)>RELATION_EPS*rlen*Math.max(1.0,Math.hypot(qx,qz)))return SegmentRelation.none();
            double rr=rx*rx+rz*rz;double t0=(qx*rx+qz*rz)/rr;
            double t1=t0+(sx*rx+sz*rz)/rr;double lo=Math.max(0,Math.min(t0,t1)),hi=Math.min(1,Math.max(t0,t1));
            if(hi<lo-RELATION_EPS)return SegmentRelation.none();
            double overlap=Math.max(0,hi-lo)*rlen;double t=(lo+hi)*.5;double x=a.x1+t*rx,z=a.z1+t*rz;
            if(overlap>1.0)return new SegmentRelation(RelationKind.COLLINEAR_OVERLAP,x,z,t,Double.NaN,overlap);
            double u=projectParam(x,z,b);return new SegmentRelation(RelationKind.ENDPOINT_TOUCH,x,z,t,u,0);
        }
        double t=cross(qx,qz,sx,sz)/den,u=cross(qx,qz,rx,rz)/den;
        if(t<-RELATION_EPS||t>1+RELATION_EPS||u<-RELATION_EPS||u>1+RELATION_EPS)return SegmentRelation.none();
        t=Math.max(0,Math.min(1,t));u=Math.max(0,Math.min(1,u));double x=a.x1+t*rx,z=a.z1+t*rz;
        boolean interior=t>RELATION_EPS&&t<1-RELATION_EPS&&u>RELATION_EPS&&u<1-RELATION_EPS;
        return new SegmentRelation(interior?RelationKind.PROPER:RelationKind.ENDPOINT_TOUCH,x,z,t,u,0);
    }
    private static double cross(double ax,double az,double bx,double bz){return ax*bz-az*bx;}
    private static double projectParam(double x,double z,Segment s){double dx=s.x2-s.x1,dz=s.z2-s.z1,den=dx*dx+dz*dz;return den<1e-12?0:((x-s.x1)*dx+(z-s.z1)*dz)/den;}
    private static ParallelAudit interiorParallelAudit(Segment a,Segment b,double trim){
        double adx=a.x2-a.x1,adz=a.z2-a.z1,alen=Math.hypot(adx,adz);if(alen<2*trim)return new ParallelAudit(Double.POSITIVE_INFINITY,0);
        double ux=adx/alen,uz=adz/alen;
        double a0=0,a1=alen;
        double b0=(b.x1-a.x1)*ux+(b.z1-a.z1)*uz,b1=(b.x2-a.x1)*ux+(b.z2-a.z1)*uz;
        double blo=Math.min(b0,b1)+trim,bhi=Math.max(b0,b1)-trim;
        double lo=Math.max(a0+trim,blo),hi=Math.min(a1-trim,bhi);double overlap=Math.max(0,hi-lo);
        if(overlap<=0)return new ParallelAudit(Double.POSITIVE_INFINITY,0);
        double mid=(lo+hi)*.5;
        double ax=a.x1+ux*mid,az=a.z1+uz*mid;
        double bx,bz;double blen=Math.hypot(b.x2-b.x1,b.z2-b.z1);if(blen<1e-9)return new ParallelAudit(Double.POSITIVE_INFINITY,0);
        double bux=(b.x2-b.x1)/blen,buz=(b.z2-b.z1)/blen;
        double proj=(ax-b.x1)*bux+(az-b.z1)*buz;proj=Math.max(trim,Math.min(blen-trim,proj));
        bx=b.x1+bux*proj;bz=b.z1+buz*proj;
        double separation=Math.abs(cross(bx-ax,bz-az,ux,uz));
        return new ParallelAudit(separation,overlap);
    }
    private static double pointSegmentDistance(double px,double pz,Segment s){
        double dx=s.x2-s.x1,dz=s.z2-s.z1,den=dx*dx+dz*dz;if(den<1e-12)return dist(px,pz,s.x1,s.z1);
        double t=Math.max(0,Math.min(1,((px-s.x1)*dx+(pz-s.z1)*dz)/den));return dist(px,pz,s.x1+t*dx,s.z1+t*dz);
    }
    private static double segmentDistance(Segment a,Segment b){
        SegmentRelation r=segmentRelation(a,b);if(r.kind!=RelationKind.NONE)return 0;
        return Math.min(Math.min(pointSegmentDistance(a.x1,a.z1,b),pointSegmentDistance(a.x2,a.z2,b)),Math.min(pointSegmentDistance(b.x1,b.z1,a),pointSegmentDistance(b.x2,b.z2,a)));
    }
    private static void printTopology(String label,TopologyTotals t){
        System.out.printf(Locale.ROOT,
            "%s chains=%d endpointsAttached=%d unattached=%d endpointJunctions(degree>=3)=%d maxEndpointDegree=%d selfCrossings=%d sameTypeCrossings=%d crossTypeCrossings=%d nearParallelPairs=%d endpointContacts=%d collinearOverlaps=%d chainLengthP50/P95=%.1f/%.1fkm hopP50/P95=%.1f/%.1fkm detourP50/P95=%.3f/%.3f nodeSpacingP50/P95=%.1f/%.1fkm%n",
            label,t.chainCount,t.attachedEndpoints,t.unattachedEndpoints,t.junctionCount,t.maxEndpointDegree,
            t.selfCrossings,t.sameTypeCrossings,t.crossTypeCrossings,t.nearParallelPairs,t.endpointContacts,t.collinearOverlaps,pct(t.chainLengths,.50),pct(t.chainLengths,.95),
            pct(t.hopLengths,.50),pct(t.hopLengths,.95),pct(t.detours,.50),pct(t.detours,.95),
            pct(t.nodeSpacing,.50),pct(t.nodeSpacing,.95));
    }

    private static final class TopologyTotals{
        int chainCount,attachedEndpoints,unattachedEndpoints,junctionCount,maxEndpointDegree;
        int selfCrossings,sameTypeCrossings,crossTypeCrossings,nearParallelPairs,endpointContacts,collinearOverlaps;
        final List<Double> endpointDegrees=new ArrayList<>(),chainLengths=new ArrayList<>(),
            hopLengths=new ArrayList<>(),detours=new ArrayList<>(),nodeSpacing=new ArrayList<>(),
            parallelSeparationKm=new ArrayList<>(),parallelOverlapKm=new ArrayList<>(),collinearOverlapKm=new ArrayList<>();
        void add(TopologyTotals x){
            chainCount+=x.chainCount;attachedEndpoints+=x.attachedEndpoints;unattachedEndpoints+=x.unattachedEndpoints;
            junctionCount+=x.junctionCount;maxEndpointDegree=Math.max(maxEndpointDegree,x.maxEndpointDegree);
            selfCrossings+=x.selfCrossings;sameTypeCrossings+=x.sameTypeCrossings;
            crossTypeCrossings+=x.crossTypeCrossings;nearParallelPairs+=x.nearParallelPairs;endpointContacts+=x.endpointContacts;collinearOverlaps+=x.collinearOverlaps;
            endpointDegrees.addAll(x.endpointDegrees);chainLengths.addAll(x.chainLengths);parallelSeparationKm.addAll(x.parallelSeparationKm);
            parallelOverlapKm.addAll(x.parallelOverlapKm);collinearOverlapKm.addAll(x.collinearOverlapKm);
            hopLengths.addAll(x.hopLengths);detours.addAll(x.detours);nodeSpacing.addAll(x.nodeSpacing);
        }
    }
    private enum RelationKind{NONE,PROPER,ENDPOINT_TOUCH,COLLINEAR_OVERLAP}
    private record SegmentRelation(RelationKind kind,double x,double z,double t,double u,double overlapMeters){static SegmentRelation none(){return new SegmentRelation(RelationKind.NONE,Double.NaN,Double.NaN,Double.NaN,Double.NaN,0);}}
    private record ParallelAudit(double separationMeters,double interiorOverlapMeters){}
    private record Segment(double x1,double z1,double x2,double z2,int chainId,Type type,int segmentIndex){}
    private record Branch(int chainId,double angle,Type type,boolean fromStart){}
    private record ChainPath(Anchor start,Anchor end,List<Anchor> nodes){}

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

    private static List<Anchor> applyChains(List<Anchor> base,List<ChainPath> chains){
        List<Anchor> selected=new ArrayList<>(base);
        List<ChainPath> acceptedPaths=new ArrayList<>();
        int accepted=0;
        for(ChainPath cp:chains){
            List<Anchor> chain=cp.nodes;
            if(chain.isEmpty())continue;
            Components graph=components(selected,CONNECT);
            int firstRoot=nearestIndex(cp.start,selected,CONNECT);
            int lastRoot=nearestIndex(cp.end,selected,CONNECT);
            if(firstRoot<0||lastRoot<0)continue;
            if(graph.root[firstRoot]==graph.root[lastRoot])continue;
            boolean clear=true;
            for(Anchor node:chain){
                if(nearest(node.x,node.z,node.type,selected)<DUP){clear=false;break;}
            }
            if(!clear)continue;
            selected.addAll(chain);
            acceptedPaths.add(cp);
            accepted++;
        }
        lastAcceptedChains=accepted;
        lastAcceptedPaths=List.copyOf(acceptedPaths);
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
    private static double axisError(double ax,double az,double bx,double bz){
        double an=Math.hypot(ax,az),bn=Math.hypot(bx,bz);if(an<1e-12||bn<1e-12)return 90.0;
        double dot=Math.abs((ax*bx+az*bz)/(an*bn));
        return Math.toDegrees(Math.acos(Math.max(-1,Math.min(1,dot))));
    }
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
    private static final class TeeOutputStream extends OutputStream {
        private final OutputStream first;
        private final OutputStream second;
        private TeeOutputStream(OutputStream first, OutputStream second) {
            this.first = first;
            this.second = second;
        }
        @Override public void write(int value) throws IOException {
            first.write(value);
            second.write(value);
        }
        @Override public void write(byte[] bytes, int offset, int length) throws IOException {
            first.write(bytes, offset, length);
            second.write(bytes, offset, length);
        }
        @Override public void flush() throws IOException {
            first.flush();
            second.flush();
        }
    }

    private enum Type{RIDGE,TRENCH}
    private record Candidate(double x,double z,double score,double tx,double tz){}
    private record Anchor(long seed,long cx,long cz,Type type,double x,double z,double tx,double tz,double score){}
    private record Components(int[]root,int count){}
    private record Metrics(List<Double>nn,int components,int isolated,int largest,int over600,int over1200,int noNeighbor){}
    private record TangentAudit(double alignedRatio,double errorP90,double continuityP90,int samples){}
    private record LongPair(int a,int b,double distanceKm){}
    private record ChainResult(List<ChainPath> chains,int pairsExamined,int eligiblePairs,
                               int builtChains,int noPath,int duplicateRejected,int acceptedChains,boolean capped,AuditTotals audit){}
    private record Generated(List<Anchor>all,List<Anchor>path,List<Anchor>strict,int pairs,int inRange,int raw,int duplicate,int samples,int valid,int tested,int pathPass,int localTangentPass,boolean capped,List<Double>ratios,List<Double>alignRatios,List<Double>localP90,List<Double>continuityP90){}
}
