package com.everterra.next.c9;
import java.util.*;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.EmptyBlockGetter;
public class C9BranchExpeditionAudit{
 public static void main(String[] args){SharedConstants.tryDetectVersion();Bootstrap.bootStrap();
  for(int i=0;i<10;i++){C9Materials.LANTERN[i]=Blocks.SEA_LANTERN;C9Materials.FRIEZE[i]=Blocks.CHISELED_TUFF;C9Materials.SKY[i]=Blocks.AMETHYST_BLOCK;}C9.VAULT=Blocks.LODESTONE;C9.BARK=Blocks.OAK_LOG;C9.ROOT_BARK=Blocks.CRIMSON_STEM;C9.CROWN_BARK=Blocks.WARPED_STEM;C9.SAPWOOD=Blocks.STRIPPED_OAK_LOG;
  int variants=0,visited=0,cache=0,stationSigns=0;var registries=net.minecraft.core.RegistryAccess.fromRegistryOfRegistries(net.minecraft.core.registries.BuiltInRegistries.REGISTRY);
  for(int id=0;id<10;id++)for(int seed=0;seed<20;seed++){
   int floor=id==0?-1536:id*1536;var s=C9BranchExpedition.plan(seed*37991L,id,floor);int arm=s.side()==1?0:C9BranchDistricts.arms(id)/2;double b=arm*Math.TAU/C9BranchDistricts.arms(id)+TreeScale.bend(id,C9BranchDistricts.siteRadius(id,1));
   for(int i=-2;i<=2;i++){int dx=i,dz=6*s.side();int u=(int)Math.round(Math.cos(b)*dx+Math.sin(b)*dz),v=(int)Math.round(-Math.sin(b)*dx+Math.cos(b)*dz);if(!C9BranchDistricts.deck(id,1,u,v))throw new AssertionError("bridge not connected "+id);}
   if(s.top()-19<floor-192||s.top()+24>floor+191)throw new AssertionError("band bounds "+id);
   Map<BlockPos,BlockState> map=new HashMap<>();
   int z0=Math.min(s.anchorZ()-8,s.z()-22),z1=Math.max(s.anchorZ()+8,s.z()+22);
   for(int x=s.x()-22;x<=s.x()+22;x++)for(int z=z0;z<=z1;z++)C9BranchExpedition.draw((a,y,c,st)->map.put(new BlockPos(a,y,c),st),s,x,z,false);
   for(int d=6;d<=C9BranchExpedition.OFFSET-C9BranchExpedition.R;d++){
    var p=new BlockPos(s.anchorX(),s.top(),s.anchorZ()+d*s.side());
    var f=map.get(p);if(f==null||f.getCollisionShape(EmptyBlockGetter.INSTANCE,p).isEmpty())throw new AssertionError("bridge floor "+id+" "+p);
    for(int dy=1;dy<=2;dy++){var st=map.get(p.above(dy));if(st!=null&&!st.isAir())throw new AssertionError("bridge blocked "+id+" "+p+" "+st);}
   }
   // Use the plan's walk surface against the FINAL assembled native palette, not its own abstract role.
   for(int v=-19;v<=-7;v++)for(int u=-1;u<=1;u++){
    int f=s.plan().walkFloor(u,v);var p=new BlockPos(s.worldX(u),s.top()+f,s.worldZ(v));var st=map.get(p);
    if(st==null||st.getCollisionShape(EmptyBlockGetter.INSTANCE,p).isEmpty())throw new AssertionError("missing staircase "+id+" "+p);
    for(int dy=1;dy<=2;dy++){st=map.get(p.above(dy));if(st!=null&&!st.isAir())throw new AssertionError("blocked descent "+id+" "+p+" "+st);}
   }
   if(id==5){
    var shaft=new BlockPos(s.x(),s.top(),s.worldZ(11));
    for(int j=1;j<=11;j++){
     var rung=map.get(shaft.above(j));
     if(rung==null||!rung.is(Blocks.LADDER)||!map.get(shaft.above(j).offset(0,0,s.side())).isSolidRender())
      throw new AssertionError("ladder support "+j);
    }
    for(int dz=-6;dz<=2;dz++)for(int j=1;j<=2;j++){
     var step=shaft.offset(0,j+(dz<0?0:11),s.side()*dz);
     if(!map.getOrDefault(step,Blocks.AIR.defaultBlockState()).isAir())throw new AssertionError("blocked ladder access "+step);
    }
   }
   Set<BlockPos> visitedSet=new HashSet<>();
   ArrayDeque<BlockPos> queue=new ArrayDeque<>();
   for(var e:map.entrySet())if(e.getKey().getY()==s.top()&&!e.getValue().isAir()){queue.add(e.getKey());visitedSet.add(e.getKey());}
   while(!queue.isEmpty()){var p=queue.remove();for(var dir:net.minecraft.core.Direction.values()){
      var q=p.relative(dir);var st=map.get(q);
      if(st!=null&&q.getY()>=s.top()&&!st.isAir()&&visitedSet.add(q))queue.add(q);
   }}
   var orphan=map.entrySet().stream().filter(e->e.getKey().getY()>s.top()&&!e.getValue().isAir()&&!visitedSet.contains(e.getKey())).toList();
   if(!orphan.isEmpty())throw new AssertionError("realm="+id+" seed="+seed+" orphan="+orphan.size()+" e.g. "+orphan.getFirst());
   // Ensure all three labels + altar label are on the actual physical pedestal,
   // and serialize their real native SignBlockEntity payload (no level needed).
   var task=C9ExpeditionChallenge.task(id,s.seed());
   for(int i=-1;i<3;i++){
      var loc=i<0?s.plan().altar():s.plan().station(i);
      var base=new BlockPos(s.worldX(loc.u()),s.top()+C9DungeonPlan.FLOOR+1,s.worldZ(loc.v()));
      var label=base.above();
      if(!map.get(base).is(C9Materials.SKY[id]))throw new AssertionError("station base "+id);
      var labelState=map.get(label);
      if(!(labelState.getBlock() instanceof net.minecraft.world.level.block.EntityBlock eb)||!(eb.newBlockEntity(label,labelState) instanceof net.minecraft.world.level.block.entity.SignBlockEntity sign))throw new AssertionError("station label "+id);
      C9ExpeditionInteraction.label(sign,task,i);
      var copy=(net.minecraft.world.level.block.entity.SignBlockEntity)net.minecraft.world.level.block.entity.BlockEntity.loadStatic(label,labelState,sign.saveWithFullMetadata(registries),registries);
      if(copy==null||!copy.isWaxed())throw new AssertionError("sign persist "+id);
      for(var slot:net.minecraft.world.level.block.entity.SignTextSlot.values()){
         if(!copy.getText(slot).hasGlowingText())throw new AssertionError("sign glow "+id);
         var lines=copy.getText(slot).getMessages(false);
         var expected=C9ExpeditionChallenge.sign(task,i);
         for(int n=0;n<4;n++)if(!lines.get(n).getString().equals(expected[n]))throw new AssertionError("sign text "+id);
      }stationSigns++;
   }
   int caches=0;for(var e:map.entrySet())if(e.getValue().is(Blocks.BARREL))caches++;
   if(caches!=1)throw new AssertionError("unexpected cache count "+id+" "+caches);cache+=caches;variants++;visited+=map.size();
  }
  Bootstrap.realStdoutPrintln("BRANCH ANNEX NATIVE BLOCKSTATE PASS variants="+variants+" stagedCells="+visited+" uniqueCaches="+cache+" stationSigns="+stationSigns+" orphanAboveDeck=0"+" (custom blocks substituted, P20 exact old deck, no actual world)");
 }
}
