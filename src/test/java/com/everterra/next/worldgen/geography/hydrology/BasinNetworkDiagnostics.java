package com.everterra.next.worldgen.geography.hydrology;
import com.everterra.next.worldgen.geography.hydrology.*;
import java.util.*;
public class BasinNetworkDiagnostics {
 record P(int x,int z){}
 static P pos(HydrologyMap.Cell c){return new P(c.blockX(),c.blockZ());}
 static P next(HydrologyMap m,HydrologyMap.Cell c){return c.downstream()<0?null:pos(m.cell(c.downstream()));}
 record N(HydrologyMap.Cell c,P next){}
 static void need(boolean b,String s){if(!b)throw new IllegalStateException(s);}
 static BasinNetwork make(long seed){
  return new BasinNetwork((x,z)->{
   double v=63+Math.max(-35,Math.min(100,x/90.0))+6*Math.sin(z*.002+seed)+5*Math.cos(x*.004+seed*3)+3*Math.sin(x*.016+z*.009);
   return new HydrologyGenerator.Terrain(v,x>=0||v>62);}, (x,z)->new FreshwaterEcology.Climate(520,.6,.78),62500,.08);
 }
 static HydrologyMap window(BasinNetwork n,int x,int z){return n.window(new HydrologyRegion(x*512-304,z*512-304,36,36,32));}
 static Map<P,N> take(BasinNetwork n,List<P> order){
  var result=new HashMap<P,N>();
  for(P p:order){
   var m=window(n,p.x,p.z);
   for(int z=10;z<26;z++)for(int x=10;x<26;x++){
    var c=m.cell(x,z);result.put(pos(c),new N(c,next(m,c)));
   }
  }return result;
 }
 static void closedLake(){
  var n=new BasinNetwork((x,z)->new HydrologyGenerator.Terrain(90+Math.min(100,Math.hypot(x-1024,z-1024)/60),true),
      (x,z)->new FreshwaterEcology.Climate(500,.5,.8),62500,.08);
  var order=new ArrayList<P>();for(int z=0;z<4;z++)for(int x=0;x<4;x++)order.add(new P(x,z));
  var nodes=take(n,order);int sinks=0,lakes=0;
  for(var e:nodes.entrySet()){
   var v=e.getValue();if(v.c.ecosystem().habitat()==FreshwaterEcology.Habitat.LAKE)lakes++;
   if(v.next==null&&v.c.outlet()==HydrologyMap.Outlet.INLAND_BASIN){sinks++;need(v.c.ecosystem().habitat()==FreshwaterEcology.Habitat.LAKE,"closed sink needs retention");}
  }
  need(sinks==1&&lakes>0,"one true bowl terminal");
  System.out.println("BASIN CLOSED LAKE PASS sink="+sinks+" retained cells="+lakes);
 }
 public static void main(String[] args){
  closedLake();
  for(long seed:new long[]{42,12345,987654321}){
   long start=System.nanoTime();var order=new ArrayList<P>();
   for(int z=-3;z<=3;z++)for(int x=-1;x<=6;x++)order.add(new P(x,z));
   var n=make(seed);var a=take(n,order);
   Collections.reverse(order);var b=take(make(seed),order);
   int land=0,links=0,seams=0,mouths=0,closed=0,actualCross=0;
   var state=new HashMap<P,Boolean>();
   for(var e:a.entrySet()){
    var p=e.getKey();var s=e.getValue();var t=b.get(p);
    need(t!=null&&Objects.equals(s.next,t.next)&&s.c.filledMeters()==t.c.filledMeters()&&s.c.contributingLandCells()==t.c.contributingLandCells()&&s.c.discharge()==t.c.discharge(),"order changed at "+p);
    if(s.c.ecosystem().habitat()==FreshwaterEcology.Habitat.OCEAN)continue;
    land++;
    if(s.next==null){if(s.c.outlet()==HydrologyMap.Outlet.INLAND_BASIN)closed++;continue;}
    var q=a.get(s.next);if(q==null)continue;links++;
    if(Math.floorDiv(p.x,512)!=Math.floorDiv(s.next.x,512)||Math.floorDiv(p.z,512)!=Math.floorDiv(s.next.z,512))seams++;
    if(Math.floorDiv(p.x,2048)!=Math.floorDiv(s.next.x,2048)||Math.floorDiv(p.z,2048)!=Math.floorDiv(s.next.z,2048))actualCross++;
    need(q.c.contributingLandCells()>=s.c.contributingLandCells(),"area drop "+p);
    need(q.c.discharge()+1e-12>=s.c.discharge(),"flux drop "+p);
    need(q.c.filledMeters()<=s.c.filledMeters()+1e-12,"uphill "+p);
    if(q.c.ecosystem().habitat()==FreshwaterEcology.Habitat.OCEAN)mouths++;
    var seen=new HashSet<P>();var r=p;
    while(a.containsKey(r)&&!state.containsKey(r)){
     need(seen.add(r),"cycle "+r);var e2=a.get(r);if(e2.next==null)break;r=e2.next;
    }for(var v:seen)state.put(v,true);
   }
   need(seams>0&&actualCross>0&&mouths>0,"unexercised seams/coast");
   System.out.printf(Locale.ROOT,"BASIN SYNTH PASS seed=%d land=%d links=%d seams512=%d seams2048=%d mouths=%d closed=%d orderStable=true cycles=0 uphill=0 areaDrop=0 ms=%.0f%n",seed,land,links,seams,actualCross,mouths,closed,(System.nanoTime()-start)/1e6);
  }
 }
}
