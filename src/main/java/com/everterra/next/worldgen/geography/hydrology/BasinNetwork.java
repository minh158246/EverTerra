package com.everterra.next.worldgen.geography.hydrology;

import java.util.*;
import com.everterra.next.worldgen.geography.hydrology.HydrologyMap.Cell;
import com.everterra.next.worldgen.geography.hydrology.HydrologyMap.Outlet;
import com.everterra.next.worldgen.geography.hydrology.FreshwaterEcology.Climate;
import com.everterra.next.worldgen.geography.hydrology.FreshwaterEcology.Habitat;
import com.everterra.next.worldgen.geography.hydrology.FreshwaterEcology.Ecosystem;

/**
 * A canonical two-scale watershed for streamed terrain.
 * A 2048-block owner basin is independent of chunk/load order. Each owner
 * has one deterministic spill to a strictly lower ranked neighbour, or a
 * marine/closed-basin outlet. Priority flood extends the downstream spill
 * grade into the local basin. Flux accumulates across the same owner DAG.
 * Consumers use overlapping read-only windows, never independent routing.
 */
public final class BasinNetwork {
    private static final int STEP=32, N=64, COUNT=N*N;
    private static final int[] DX={-1,0,1,-1,1,-1,0,1}, DZ={-1,-1,-1,0,0,1,1,1};
    private static final int[] MX={0,1,0,-1}, MZ={-1,0,1,0};
    private static final int SAT=2_000_000;
    private static final double YEAR=365.25*86400.0;
    private final HydrologyGenerator.TerrainSampler terrain;
    private final FreshwaterEcology.ClimateSampler climate;
    private final double dischargeScale,slopeScale;
    record K(int x,int z){}
    record P(int x,int z){}
    record Summary(long rank,double low,boolean sea){}
    record Plan(K parent,int gate,int target){}
    record QueueCell(int cell,double grade,double cost){}
    record Base(K key,Plan plan,boolean[] land,double[] raw,double[] filled,int[] receiver,int[] order,int[] root,boolean[] lake,Outlet[] outlet){}
    record Flow(Base base,int[] area,double[] q,Climate[] climate){}
    private final LinkedHashMap<K,Summary> summaries=cache(512);
    private final LinkedHashMap<K,Plan> plans=cache(384);
    private final LinkedHashMap<K,Base> bases=cache(96);
    private final LinkedHashMap<K,Flow> flows=cache(96);
    private final LinkedHashMap<K,Ecosystem[]> habitats=cache(96);
    // Small terrain memo for cheap shared boundary/summary probes; full owner arrays are separately cached.
    private final LinkedHashMap<P,HydrologyGenerator.Terrain> edgeCache=cache(32768);
    private static <K,V> LinkedHashMap<K,V> cache(int limit){
        return new LinkedHashMap<>(16,.75f,true){protected boolean removeEldestEntry(Map.Entry<K,V> e){return size()>limit;}};
    }
    public BasinNetwork(HydrologyGenerator.TerrainSampler t,FreshwaterEcology.ClimateSampler c,double ds,double ss){
        terrain=Objects.requireNonNull(t);climate=Objects.requireNonNull(c);dischargeScale=ds;slopeScale=ss;
    }
    private static K owner(int gx,int gz){return new K(Math.floorDiv(gx,N),Math.floorDiv(gz,N));}
    private static int idx(int gx,int gz){return Math.floorMod(gz,N)*N+Math.floorMod(gx,N);}
    private static int gx(K k,int i){return k.x*N+i%N;}
    private static int gz(K k,int i){return k.z*N+i/N;}
    private static int block(int grid){return grid*STEP+STEP/2;}
    private static long hash(long x,long z){
        long n=x*0x9E3779B97F4A7C15L^z*0xC2B2AE3D27D4EB4FL;
        n^=n>>>30;n*=0xBF58476D1CE4E5B9L;n^=n>>>27;n*=0x94D049BB133111EBL;return n^(n>>>31);
    }
    private HydrologyGenerator.Terrain probe(int gx,int gz){
        var p=new P(gx,gz);var v=edgeCache.get(p);if(v==null){v=terrain.sample(block(gx),block(gz));edgeCache.put(p,v);}return v;
    }
    private Summary summary(K k){
        var old=summaries.get(k);if(old!=null)return old;
        double[] h=new double[49];int at=0;boolean sea=false;
        for(int z=0;z<7;z++)for(int x=0;x<7;x++){
            int i=(z*(N-1)/6)*N+x*(N-1)/6;
            var t=probe(gx(k,i),gz(k,i));h[at++]=t.elevationMeters();sea|=!t.land();
        }
        Arrays.sort(h);
        // Low quartile finds drainage valleys rather than sending rivers toward a high average plateau.
        // Quantized tie rank is finite; every edge strictly decreases this immutable value.
        double low=h[12];long rank=sea?Long.MIN_VALUE:Math.round(low*2)*16+(hash(k.x,k.z)&15);
        var result=new Summary(rank,low,sea);summaries.put(k,result);return result;
    }
    private Plan plan(K k){
        var old=plans.get(k);if(old!=null)return old;
        Summary own=summary(k);
        Plan best=new Plan(null,-1,-1);
        double cost=Double.POSITIVE_INFINITY;
        if(!own.sea)for(int dir=0;dir<4;dir++){
            var neighbour=new K(k.x+MX[dir],k.z+MZ[dir]);var other=summary(neighbour);
            if(other.rank>=own.rank)continue;
            for(int q=0;q<N;q++){
                int a=switch(dir){case 0->q;case 1->q*N+N-1;case 2->(N-1)*N+q;default->q*N;};
                int b=switch(dir){case 0->(N-1)*N+q;case 1->q*N;case 2->q;default->q*N+N-1;};
                var ta=probe(gx(k,a),gz(k,a));var tb=probe(gx(neighbour,b),gz(neighbour,b));
                // Pick a lowest real saddle on the shared border, not an arbitrary edge cell.
                double saddle=Math.max(ta.elevationMeters(),tb.elevationMeters());
                double score=saddle+.035*Math.abs(ta.elevationMeters()-tb.elevationMeters())+
                        .003*Math.abs(q-(N-1)*.5)+(other.sea?-2.0:0);
                if(score<cost){cost=score;best=new Plan(neighbour,a,b);}
            }
        }
        plans.put(k,best);return best;
    }
    private static int neighbour(int i,int d){
        int x=i%N+DX[d],z=i/N+DZ[d];return x<0||x>=N||z<0||z>=N?-1:z*N+x;
    }
    private Base base(K k){
        var old=bases.get(k);if(old!=null)return old;
        Plan p=plan(k);
        double[] raw=new double[COUNT],filled=new double[COUNT];
        boolean[] land=new boolean[COUNT],settled=new boolean[COUNT],seed=new boolean[COUNT],lake=new boolean[COUNT];
        double[] cost=new double[COUNT];Arrays.fill(cost,Double.POSITIVE_INFINITY);
        int[] receive=new int[COUNT],order=new int[COUNT],rank=new int[COUNT],root=new int[COUNT];
        Outlet[] type=new Outlet[COUNT];
        Arrays.fill(receive,-1);
        int min=0,nSea=0;
        for(int i=0;i<COUNT;i++){
            var t=probe(gx(k,i),gz(k,i));raw[i]=filled[i]=t.elevationMeters();land[i]=t.land();
            if(!land[i])nSea++;
            if(raw[i]<raw[min])min=i;
        }
        boolean cross=p.parent!=null&&land[p.gate];
        if(cross){
            var downstream=base(p.parent);
            filled[p.gate]=Math.max(raw[p.gate],downstream.filled[p.target]);
        }
        var pq=new PriorityQueue<QueueCell>(Comparator.<QueueCell>comparingDouble(e->land[e.cell]?e.grade:Double.NEGATIVE_INFINITY)
                .thenComparingDouble(QueueCell::cost).thenComparingLong(e->hash(gx(k,e.cell),gz(k,e.cell))));
        for(int i=0;i<COUNT;i++)if(!land[i]){
            seed[i]=true;cost[i]=0;type[i]=Outlet.OCEAN;pq.add(new QueueCell(i,filled[i],0));
        }
        if(cross){seed[p.gate]=true;cost[p.gate]=0;type[p.gate]=Outlet.REGION_EDGE;pq.add(new QueueCell(p.gate,filled[p.gate],0));}
        int terminal=-1;
        if(pq.isEmpty()){
            // Genuine local retention terminal. No artificial ocean at owner boundaries.
            terminal=min;filled[min]=raw[min]+2.75;type[min]=Outlet.INLAND_BASIN;seed[min]=true;cost[min]=0;
            pq.add(new QueueCell(min,filled[min],0));
        }
        // Lexicographic priority flood. Equal spill elevations are resolved by path cost, not raster index.
        // Prefer low, naturally converging channels on flats and use a continuous small roughness term
        // to avoid visible parallel diagonal combs across otherwise identical cells.
        int q=0;
        while(q<COUNT){
            var e=pq.remove();int i=e.cell;
            if(settled[i]||e.grade!=filled[i]||e.cost!=cost[i])continue;
            settled[i]=true;rank[i]=q;order[q++]=i;
            for(int d=0;d<8;d++){
                int n=neighbour(i,d);if(n<0||settled[n]||seed[n])continue;
                double g=Math.max(raw[n],filled[i]);
                double depth=Math.max(0,g-raw[n]);
                double x=gx(k,n),z=gz(k,n);
                double waviness=.15*Math.sin(x*.29+z*.17)+.10*Math.sin(x*.13-z*.33)+.08*Math.cos(x*.57+z*.41);
                double stepCost=Math.hypot(DX[d],DZ[d])*(1.0+.65/(1+depth)+waviness+
                        .12*Math.max(0,raw[n]-raw[i]));
                double nc=cost[i]+stepCost;
                if(cost[n]==Double.POSITIVE_INFINITY||g<filled[n]||(g==filled[n]&&nc<cost[n])){
                    filled[n]=g;cost[n]=nc;receive[n]=i;pq.add(new QueueCell(n,g,nc));
                }
            }
        }
        for(int i:order){
            if(receive[i]>=0){
                double best=0;
                for(int d=0;d<8;d++){
                    int n=neighbour(i,d);if(n<0||rank[n]>=rank[i])continue;
                    double drop=(filled[i]-filled[n])/Math.hypot(DX[d],DZ[d]);
                    if(drop>best){best=drop;receive[i]=n;}
                }
            }
            int n=receive[i];root[i]=n<0?i:root[n];type[i]=n<0?type[i]:type[n];
            // Closed depression retention is locally bounded; avoid filling an arbitrary whole owner plateau.
            if(terminal>=0&&root[i]==terminal){
                int dx=i%N-terminal%N,dz=i/N-terminal/N;
                lake[i]=(dx*dx+dz*dz<=5&&filled[i]-raw[i]>=1.25);
            }
        }
        var result=new Base(k,p,land,raw,filled,receive,order,root,lake,type);
        bases.put(k,result);return result;
    }
    private static int add(int a,int b){return (int)Math.min(SAT,(long)a+b);}
    private Flow flow(K k){
        var old=flows.get(k);if(old!=null)return old;
        var b=base(k);var area=new int[COUNT];var q=new double[COUNT];var weather=new Climate[COUNT];
        for(int i=0;i<COUNT;i++)if(b.land[i]){
            weather[i]=climate.sample(block(gx(k,i)),block(gz(k,i)));
            area[i]=1;q[i]=weather[i].runoffMillimeters()/1000/YEAR*STEP*STEP;
        }
        // Inflows are solved on the reverse, strictly increasing rank graph.
        // No tile-order heuristics or overwriting another owner's catchment.
        for(int d=0;d<4;d++){
            var from=new K(k.x+MX[d],k.z+MZ[d]);var p=plan(from);
            if(!k.equals(p.parent))continue;
            var incoming=flow(from);
            if(!incoming.base.land[p.gate])continue;
            area[p.target]=add(area[p.target],incoming.area[p.gate]);
            q[p.target]+=incoming.q[p.gate];
        }
        for(int pos=COUNT-1;pos>=0;pos--){
            int i=b.order[pos],n=b.receiver[i];
            if(n>=0){area[n]=add(area[n],area[i]);q[n]+=q[i];}
        }
        var result=new Flow(b,area,q,weather);flows.put(k,result);return result;
    }
    private Ecosystem[] eco(Flow f){
        var k=f.base.key;var old=habitats.get(k);if(old!=null)return old;
        Habitat[] water=new Habitat[COUNT];Ecosystem[] out=new Ecosystem[COUNT];var b=f.base;
        for(int i=0;i<COUNT;i++){
            if(!b.land[i])water[i]=Habitat.OCEAN;
            else if(b.lake[i])water[i]=Habitat.LAKE;
            else{
                // Priority fill is a routing grade, not a mandate to flood the entire depression.
                water[i]=FreshwaterEcology.aquatic(0,f.q[i]*dischargeScale,f.area[i],f.climate[i]);
            }
        }
        for(int i=0;i<COUNT;i++){
            if(!b.land[i]){out[i]=FreshwaterEcology.OCEAN;continue;}
            double slope=0;boolean near=false;
            for(int d=0;d<8;d++){
                int n=neighbour(i,d);if(n<0)continue;
                if(b.land[n])slope=Math.max(slope,Math.abs(b.raw[i]-b.raw[n])/(STEP*Math.hypot(DX[d],DZ[d])));
                near|=FreshwaterEcology.isChannel(water[n]);
            }
            out[i]=FreshwaterEcology.classify(water[i],slope*slopeScale,near,f.climate[i]);
        }
        habitats.put(k,out);return out;
    }
    private static int receiverIn(HydrologyRegion r,int x,int z){
        int c=(x-r.originX())/STEP,row=(z-r.originZ())/STEP;
        if(x<r.originX()||z<r.originZ()||c>=r.width()||row>=r.height())return -1;
        return r.index(c,row);
    }
    /** View cells are copies of their owner, including canonical cross-owner receiver and accumulated flow. */
    public synchronized HydrologyMap window(HydrologyRegion r){
        if(r.stepBlocks()!=STEP||Math.floorMod(r.originX(),STEP)!=STEP/2||Math.floorMod(r.originZ(),STEP)!=STEP/2)
            throw new IllegalArgumentException("Basin grid must use aligned 32-block cells");
        Cell[] cells=new Cell[r.cellCount()];int[] downstream=new int[cells.length];Outlet[] localKind=new Outlet[cells.length];
        double[] elevation=new double[cells.length],grade=new double[cells.length],discharge=new double[cells.length];
        int[] area=new int[cells.length];Ecosystem[] ecos=new Ecosystem[cells.length];
        var local=new HashMap<K,Flow>();var localEco=new HashMap<K,Ecosystem[]>();
        for(int i=0;i<cells.length;i++){
            int x=Math.floorDiv(r.blockX(i),STEP),z=Math.floorDiv(r.blockZ(i),STEP);var k=owner(x,z);
            var f=local.get(k);if(f==null){f=flow(k);local.put(k,f);localEco.put(k,eco(f));}
            var b=f.base;int n=idx(x,z),to=b.receiver[n];int ox,oz;
            if(to>=0){ox=block(gx(k,to));oz=block(gz(k,to));}
            else if(b.plan.parent!=null&&n==b.plan.gate&&b.land[n]){
                ox=block(gx(b.plan.parent,b.plan.target));oz=block(gz(b.plan.parent,b.plan.target));
            }else{ox=Integer.MIN_VALUE;oz=Integer.MIN_VALUE;}
            downstream[i]=ox==Integer.MIN_VALUE?-1:receiverIn(r,ox,oz);
            localKind[i]=ox!=Integer.MIN_VALUE&&downstream[i]<0?Outlet.REGION_EDGE:b.outlet[n];
            elevation[i]=b.raw[n];grade[i]=b.filled[n];area[i]=f.area[n];discharge[i]=f.q[n];ecos[i]=localEco.get(k)[n];
        }
        int[] end=new int[cells.length];Arrays.fill(end,-1);
        for(int i=0;i<cells.length;i++){
            if(end[i]>=0)continue;var path=new ArrayList<Integer>();int n=i;
            while(end[n]<0&&downstream[n]>=0){path.add(n);n=downstream[n];}
            int e=end[n]>=0?end[n]:n;end[n]=e;for(int q:path)end[q]=e;
        }
        for(int i=0;i<cells.length;i++){
            cells[i]=new Cell(r.blockX(i),r.blockZ(i),elevation[i],grade[i],downstream[i],end[i],
                localKind[end[i]],area[i],discharge[i],ecos[i]);
        }
        return new HydrologyMap(r,cells);
    }
}
