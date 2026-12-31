package com.everterra.next.c9;
import java.util.*;
import java.util.function.ToIntFunction;
/** Deterministic, bounded selection of native fauna. Caller validates the physical spawn point,
 * local mob counts, collision, fluid, light and gamerules; selection does not spawn anything. */
public final class C9EcologyPlan {
 public enum Habitat { GROUND, WATER, LAVA, CANOPY, STONE, SNOW, FLOWER, CAVE }
 public record Species(String id,Habitat habitat,boolean hostile,int weight,int localCap,int groupMin,int groupMax) {
   public Species{if(weight<=0||groupMin<1||groupMin>groupMax||groupMax>localCap||localCap>5)throw new IllegalArgumentException(id);}
 }
 public record Sample(int realm,Habitat habitat,boolean safeSite,boolean peaceful,boolean day,float weather,long seed,int localMobs,int localCap){}
 public record Choice(String id,int count,boolean hostile,Habitat habitat){}
 private static Species s(String id,Habitat h,boolean hostile,int w,int cap,int min,int max){return new Species("minecraft:"+id,h,hostile,w,cap,min,max);}
 private static final List<List<Species>> REALMS=List.of(
  List.of(s("strider",Habitat.LAVA,false,8,4,1,2),s("zombified_piglin",Habitat.GROUND,true,6,4,1,2),s("magma_cube",Habitat.STONE,true,6,3,1,2),s("blaze",Habitat.CAVE,true,3,2,1,1)),
  List.of(s("skeleton",Habitat.GROUND,true,7,4,1,2),s("skeleton",Habitat.CAVE,true,4,3,1,2),s("bat",Habitat.CAVE,false,4,4,1,2),s("allay",Habitat.CANOPY,false,2,2,1,1)),
  List.of(s("sheep",Habitat.GROUND,false,8,5,2,3),s("cow",Habitat.GROUND,false,6,5,2,3),s("rabbit",Habitat.GROUND,false,6,4,1,2),s("bee",Habitat.FLOWER,false,8,4,1,2),s("zombie",Habitat.GROUND,true,2,3,1,1)),
  List.of(s("enderman",Habitat.STONE,true,9,4,1,2),s("endermite",Habitat.CAVE,true,2,2,1,1),s("enderman",Habitat.GROUND,true,6,3,1,1),s("allay",Habitat.CANOPY,false,3,2,1,1)),
  List.of(s("goat",Habitat.STONE,false,8,4,1,2),s("goat",Habitat.GROUND,false,5,4,1,2),s("rabbit",Habitat.GROUND,false,4,4,1,2),s("rabbit",Habitat.SNOW,false,6,4,1,2),s("polar_bear",Habitat.SNOW,false,3,2,1,1),s("stray",Habitat.SNOW,true,4,3,1,2),s("fox",Habitat.CANOPY,false,3,2,1,1)),
  List.of(s("cod",Habitat.WATER,false,8,5,2,3),s("tropical_fish",Habitat.WATER,false,7,5,2,3),s("squid",Habitat.WATER,false,4,4,1,2),s("drowned",Habitat.WATER,true,3,3,1,1),s("turtle",Habitat.GROUND,false,5,3,1,2)),
  List.of(s("horse",Habitat.GROUND,false,7,4,1,2),s("sheep",Habitat.GROUND,false,5,4,1,2),s("bee",Habitat.FLOWER,false,5,4,1,2),s("chicken",Habitat.STONE,false,3,4,1,2)),
  List.of(s("wolf",Habitat.GROUND,false,7,4,1,2),s("pig",Habitat.GROUND,false,4,3,1,2),s("armadillo",Habitat.STONE,false,5,3,1,2),s("spider",Habitat.CAVE,true,7,3,1,2),s("pillager",Habitat.GROUND,true,3,3,1,2)),
  List.of(s("allay",Habitat.CANOPY,false,6,3,1,2),s("fox",Habitat.GROUND,false,7,4,1,2),s("bee",Habitat.FLOWER,false,8,4,1,2),s("axolotl",Habitat.WATER,false,7,4,1,2),s("frog",Habitat.WATER,false,4,3,1,2)),
  List.of(s("allay",Habitat.CANOPY,false,8,3,1,2),s("enderman",Habitat.STONE,true,3,3,1,1),s("goat",Habitat.STONE,false,6,3,1,2),s("glow_squid",Habitat.WATER,false,5,4,1,2)));
 public static List<Species> profile(int realm){return REALMS.get(realm);}
 public static Optional<Choice> choose(Sample a,ToIntFunction<String> count){
   if(a.realm()<0||a.realm()>9||a.safeSite()||a.localMobs()>=a.localCap()||a.localCap()<1)return Optional.empty();
   var candidates=new ArrayList<Species>();var weights=new ArrayList<Integer>();int total=0;
   for(var p:REALMS.get(a.realm())){if(p.habitat()!=a.habitat()||p.hostile()&&a.peaceful())continue;
      // Avoid midday land hostiles in the mortal layer, but permanently dark realms remain dangerous.
      if(p.hostile()&&a.day()&&a.realm()==2&&a.habitat()!=Habitat.CAVE)continue;
      int free=Math.min(p.localCap()-Math.max(0,count.applyAsInt(p.id())),a.localCap()-a.localMobs());if(free<p.groupMin())continue;
      int weight=p.weight();if(p.hostile()&&a.weather()>.7f)weight+=2;
      total+=weight;candidates.add(p);weights.add(weight);}
   if(total==0)return Optional.empty();var rng=new SplittableRandom(a.seed());int ticket=rng.nextInt(total);int i=0;while(ticket>=weights.get(i)){ticket-=weights.get(i);i++;}var p=candidates.get(i);
   int bound=Math.min(p.groupMax(),Math.min(p.localCap()-Math.max(0,count.applyAsInt(p.id())),a.localCap()-a.localMobs()));
   return Optional.of(new Choice(p.id(),rng.nextInt(p.groupMin(),bound+1),p.hostile(),p.habitat()));
 }
 public static void main(String[] args){int decisions=0;var signatures=new HashSet<Set<String>>();for(int realm=0;realm<10;realm++){
    Set<String> selected=new HashSet<>();for(Habitat h:Habitat.values())for(int seed=0;seed<80;seed++)for(boolean peaceful:new boolean[]{false,true}){
      var a=new Sample(realm,h,false,peaceful,false,.8f,seed,0,5);var x=choose(a,k->0);decisions++;
      if(x.isPresent()){var v=x.get();if(v.habitat()!=h||peaceful&&v.hostile()||v.count()>5)throw new AssertionError(v);selected.add(v.id());}
      if(choose(new Sample(realm,h,true,peaceful,false,1,seed,0,5),k->0).isPresent()||choose(new Sample(realm,h,false,peaceful,false,1,seed,4,4),k->0).isPresent()||choose(a,k->5).isPresent())throw new AssertionError("cap/safe leak");
    }
    if(selected.size()<3)throw new AssertionError("sparse realm "+realm);signatures.add(selected);
    System.out.println("realm="+realm+" native choices="+selected);
 }if(signatures.size()!=10)throw new AssertionError("reused profile");System.out.println("ECOLOGY PLAN PASS decisions="+decisions+" profiles="+signatures.size());}
}
