package com.everterra.next.c9;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.phys.Vec3;
import java.util.*;

/** Native isolated world audit: real stored player state, blocks, labels and loot. */
public final class C9ExpeditionAudit {
    static void ck(boolean value,String failure){if(!value)throw new AssertionError(failure);}
    record Cell(int u,int v){}
    static BlockPos pos(C9World w,C9BranchExpedition.Site s,int u,int dy,int v){
        return new BlockPos(w.tree.x()+s.worldX(u),s.top()+dy,w.tree.z()+s.worldZ(v));
    }
    static boolean empty(ServerLevel l,BlockPos p){
        return l.getFluidState(p).isEmpty()&&l.getBlockState(p).getCollisionShape(l,p).isEmpty();
    }
    static int route(ServerLevel l,C9World w,C9BranchExpedition.Site s){
        var plan=s.plan();var queue=new ArrayDeque<Cell>();var seen=new HashSet<Cell>();
        var first=new Cell(0,-C9BranchExpedition.R);queue.add(first);seen.add(first);
        while(!queue.isEmpty()){
            var a=queue.remove();int f=plan.walkFloor(a.u,a.v);
            var floor=pos(w,s,a.u,f,a.v);
            ck(!l.getBlockState(floor).getCollisionShape(l,floor).isEmpty(),"route floor "+s.realm()+" "+floor);
            for(int[] d:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}){
                var b=new Cell(a.u+d[0],a.v+d[1]);int g=plan.walkFloor(b.u,b.v);
                if(g==Integer.MIN_VALUE||Math.abs(g-f)>1||seen.contains(b))continue;
                var q=pos(w,s,b.u,g,b.v);
                if(l.getBlockState(q).getCollisionShape(l,q).isEmpty()||!empty(l,q.above())||!empty(l,q.above(2)))continue;
                if(g>f&&!empty(l,floor.above(3)))continue;
                seen.add(b);queue.add(b);
            }
        }
        for(var room:plan.rooms())ck(seen.contains(new Cell(plan.worldU(room.x()),room.z())),"blocked room "+s.realm()+" "+room);
        // Under the actual roof, every non-stair walk cell has real closed overhead.
        for(var a:seen){int f=plan.walkFloor(a.u,a.v);if(f!=C9DungeonPlan.FLOOR||a.v<-C9BranchExpedition.R+13)continue;
            boolean roof=false;for(int y=f+3;y<=-1;y++){
                var q=pos(w,s,a.u,y,a.v);if(l.getBlockState(q).isSolidRender()){roof=true;break;}
            }
            ck(roof,"open roof "+s.realm()+" "+a);
        }
        for(int i=-1;i<3;i++){
            var station=i<0?plan.altar():plan.station(i);boolean adjacent=false;
            for(int[] d:new int[][]{{1,0},{-1,0},{0,1},{0,-1}})adjacent|=seen.contains(new Cell(station.u()+d[0],station.v()+d[1]));
            ck(adjacent,"unreachable station "+s.realm()+" "+i);
        }
        for(int d=6;d<=C9BranchExpedition.OFFSET-C9BranchExpedition.R;d++){
            var q=new BlockPos(w.tree.x()+s.anchorX(),s.top(),w.tree.z()+s.anchorZ()+d*s.side());
            ck(!l.getBlockState(q).getCollisionShape(l,q).isEmpty()&&empty(l,q.above())&&empty(l,q.above(2)),"bridge blocked "+s.realm()+" "+q);
        }
        return seen.size();
    }
    static void canopyLights(ServerLevel l,C9World w,C9BranchExpedition.Site s){
        if(s.realm()<8)return;
        int centerX=w.tree.x()+s.x(),centerZ=w.tree.z()+s.z(),top=s.top();
        for(int cx=(centerX-31)>>4;cx<=(centerX+31)>>4;cx++)
            for(int cz=(centerZ-31)>>4;cz<=(centerZ+31)>>4;cz++)l.getChunk(cx,cz);
        int checked=0;
        var cursor=new BlockPos.MutableBlockPos();
        for(int dx=-29;dx<=29;dx++)for(int dz=-29;dz<=29;dz++){
            double edge=Math.hypot(dx,dz);boolean footprint=Math.abs(dx)<=19&&Math.abs(dz)<=19;
            if(!footprint&&edge>=29)continue;
            int clearance=footprint?24:(int)Math.max(4,24-2*(edge-19));
            for(int dy=1;dy<=clearance;dy++){
                cursor.set(centerX+dx,top+dy,centerZ+dz);
                if(!l.getBlockState(cursor).is(net.minecraft.world.level.block.Blocks.SHROOMLIGHT))continue;
                checked++;boolean attached=false;
                for(var d:net.minecraft.core.Direction.values())if(!l.getBlockState(cursor.relative(d)).isAir()){attached=true;break;}
                ck(attached,"orphan canopy light realm="+s.realm()+" at "+cursor);
            }
        }
        System.out.println("C9 EXPEDITION CANOPY PASS realm="+s.realm()+" supportedLights="+checked);
    }
    static void run(ServerLevel l,C9World w,boolean reload){
        ck(w!=null&&w.expeditions.length==10,"ten expeditions");
        if(Boolean.parseBoolean(System.getenv("C9_OLD_P22"))){
            ck(reload&&!w.realmBearer&&Frontier.enabled(w),"P22 geometry retrofitted");
            System.out.println("C9 OLD P22 STAMP PASS");
        }
        if(Boolean.parseBoolean(System.getenv("C9_BEARER_TEST"))){
            C9BearerAudit.run(l,w,reload);
            // The synchronous fixture has no unload ticks. Keep the two large
            // sweeps separate so their full sets of distant chunks don't accumulate.
            return;
        }
        int reached=0,signs=0,loots=0,claims=0;
        for(var s:w.expeditions){
            int id=s.realm();var plan=s.plan();var task=C9ExpeditionChallenge.task(id,s.seed());
            int x1=w.tree.x()+Math.min(s.x()-20,s.anchorX()-4),x2=w.tree.x()+Math.max(s.x()+20,s.anchorX()+4);
            int z1=w.tree.z()+Math.min(s.z()-20,s.anchorZ()-4),z2=w.tree.z()+Math.max(s.z()+20,s.anchorZ()+4);
            for(int cx=x1>>4;cx<=x2>>4;cx++)for(int cz=z1>>4;cz<=z2>>4;cz++)l.getChunk(cx,cz);
            int cells=route(l,w,s);reached+=cells;
            canopyLights(l,w,s);
            if(id==2&&w.livingStreets){
                var square=pos(w,s,0,1,0);
                int spawned=C9Market.bough(l,w,square);
                ck(spawned==(reload?0:6)&&C9Market.bough(l,w,square)==0,"hall vendor count "+spawned);
                System.out.println("C9 MARKET HALL PASS added="+spawned+" reload="+reload);
            }
            var marks=new BlockPos[3];BlockPos altar=null,cache=null;
            for(int i=-1;i<3;i++){
                var point=i<0?plan.altar():plan.station(i);var base=pos(w,s,point.u(),C9DungeonPlan.FLOOR+1,point.v());
                ck(l.getBlockState(base).is(C9Materials.SKY[id]),"generated stone "+id+" "+i);
                ck(l.getBlockEntity(base.above()) instanceof SignBlockEntity,"native label "+id+" "+i);
                var sign=(SignBlockEntity)l.getBlockEntity(base.above());ck(sign.isWaxed(),"waxed "+id);
                for(var slot:SignTextSlot.values()){
                    var actual=sign.getText(slot).getMessages(false);var expected=C9ExpeditionChallenge.sign(task,i);
                    for(int k=0;k<4;k++)ck(actual.get(k).getString().equals(expected[k]),"sign content "+id+" "+i);
                }
                if(i<0)altar=base;else marks[i]=base;signs++;
            }
            for(int u=-C9BranchExpedition.R;u<=C9BranchExpedition.R;u++)for(int v=-C9BranchExpedition.R;v<=C9BranchExpedition.R;v++)
                if(plan.role(u,C9DungeonPlan.FLOOR+1,v)==C9DungeonPlan.Role.CACHE)cache=pos(w,s,u,C9DungeonPlan.FLOOR+1,v);
            ck(cache!=null&&l.getBlockEntity(cache) instanceof RandomizableContainerBlockEntity,"physical cache "+id);
            var barrel=(RandomizableContainerBlockEntity)l.getBlockEntity(cache);
            if(!reload)ck(barrel.getLootTable()!=null&&barrel.getLootTable().identifier().toString().equals("everterra_next:chests/c9/expedition/realm_"+id),"initial table "+id+" "+barrel.getLootTable());
            else ck(barrel.getLootTable()==null,"regenerated spent cache "+id);
            int count=0,hash=1;
            for(int slot=0;slot<barrel.getContainerSize();slot++){
                var stack=barrel.getItem(slot);if(stack.isEmpty())continue;
                count+=stack.getCount();hash=31*hash+BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().hashCode();hash=31*hash+stack.getCount();
            }
            ck(barrel.getLootTable()==null&&count>=4&&count<=13,"native unpack "+id+" total="+count);
            String cacheKey="audit:p22:cache:"+id;if(!reload)w.state.put(cacheKey,hash);else ck(w.state.get(cacheKey,~hash)==hash,"cache changed on restart "+id);
            loots++;
            var a=C9Audit.player(l,altar,14422+id);
            String key="p14422:expedition:"+id+":"+a.getUUID();
            try{
                w.state.unlock(a.getUUID(),id);w.state.put("last:"+a.getUUID(),id);
                var town=w.node(id).offset(s.anchorX(),s.top()+1-w.floor(id),s.anchorZ());
                a.snapTo(Vec3.atBottomCenterOf(town));
                int arm=s.side()==1?0:C9BranchDistricts.arms(id)/2;
                String residentKey=(id==2||id==4||id==5?"districtNPC:":"districtArtisan:")+id+":"+arm;
                long tick=180-Math.floorMod(a.getId(),180);
                if(!reload){
                    var m=C9DistrictPopulation.tick(l,w,a,id,tick);
                    ck(m instanceof net.minecraft.world.entity.npc.villager.Villager,"missing artisan "+id);
                    var v=(net.minecraft.world.entity.npc.villager.Villager)m;
                    var saved=(net.minecraft.world.entity.npc.villager.Villager)C9NativeEcosystemAudit.roundTrip(l,v);
                    ck(saved.getVillagerData().type().is(C9Residents.outfit(id))&&saved.getVillagerData().profession().equals(v.getVillagerData().profession())
                        &&saved.getVillagerXp()>0&&!saved.getOffers().isEmpty()&&saved.getOffers().size()==v.getOffers().size(),"saved artisan "+id);
                }
                ck(w.state.get(residentKey,0)==1&&!(C9DistrictPopulation.tick(l,w,a,id,tick) instanceof net.minecraft.world.entity.npc.villager.Villager),"duplicate artisan "+id);
                System.out.println("C9 ARTISAN PASS realm="+id+" reload="+reload);
                a.snapTo(Vec3.atBottomCenterOf(altar.east()));a.setShiftKeyDown(true);
                if(!reload){
                    ck(w.state.get(key,0)==0,"initial progress "+id);
                    ck(C9ExpeditionInteraction.activate(w,a,altar,id)&&w.state.get(key,0)==0,"altar clue "+id);
                    int[] steps=task.survey()?task.clue():task.order();
                    for(int mark:steps){a.snapTo(Vec3.atBottomCenterOf(marks[mark].east()));ck(C9ExpeditionInteraction.activate(w,a,marks[mark],id),"station click "+id);}
                    ck(task.complete(w.state.get(key,0)),"route not completed "+id);
                    a.snapTo(Vec3.atBottomCenterOf(altar.east()));
                    for(int i=0;i<a.getInventory().getNonEquipmentItems().size();i++)a.getInventory().setItem(i,new ItemStack(Items.COBBLESTONE,64));
                    C9ExpeditionInteraction.activate(w,a,altar,id);ck(task.complete(w.state.get(key,0)),"full inventory paid "+id);
                    if(task.profile().rewardCount()>1){
                        var item=BuiltInRegistries.ITEM.getValue(Identifier.parse(task.profile().reward()));
                        var partial=new ItemStack(item);partial.setCount(partial.getMaxStackSize()-1);
                        a.getInventory().setItem(0,partial);
                        C9ExpeditionInteraction.activate(w,a,altar,id);
                        ck(task.complete(w.state.get(key,0))&&partial.getCount()==partial.getMaxStackSize()-1,"partial payment "+id);
                    }
                    a.getInventory().clearContent();
                    var reward=BuiltInRegistries.ITEM.getValue(Identifier.parse(task.profile().reward()));
                    ck(C9ExpeditionInteraction.activate(w,a,altar,id)&&w.state.get(key,0)==C9ExpeditionChallenge.CLAIMED,"reward claim "+id);
                    ck(a.getInventory().countItem(reward)==task.profile().rewardCount(),"wrong reward count "+id);
                    C9ExpeditionInteraction.activate(w,a,altar,id);ck(a.getInventory().countItem(reward)==task.profile().rewardCount(),"duplicate reward "+id);
                }else{
                    ck(w.state.get(key,0)==C9ExpeditionChallenge.CLAIMED,"claim not saved "+id);
                    a.getInventory().clearContent();C9ExpeditionInteraction.activate(w,a,altar,id);
                    ck(a.getInventory().isEmpty(),"duplicate after restart "+id);
                }
                claims++;
            }finally{l.removePlayerImmediately(a,Entity.RemovalReason.DISCARDED);}
            System.out.println("C9 EXPEDITION PASS realm="+id+" route="+cells+" loot="+count+" reload="+reload+" at="+altar.toShortString());
        }
        System.out.println("C9 EXPEDITION FULL PASS routeCells="+reached+" signs="+signs+" loot="+loots+" claims="+claims+" reload="+reload);
    }
}
