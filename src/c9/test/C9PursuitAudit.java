package com.everterra.next.c9;

import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.phys.Vec3;
import java.util.ArrayList;

/** Temporary enclosed pools and a level capture lane. Only loaded in the dedicated test server.
 * The player is stationary. No setTarget, movement input or calls to attack methods.
 * Step only the test mob using the normal server entity tick and advance the melee goal clock.
 */
final class C9PursuitAudit {
    static void run(ServerLevel level,C9World world,boolean reload){
        var data=(ServerLevelData)level.getLevelData();
        long start=data.getGameTime();
        var failures=new ArrayList<Integer>();
        for(int id=0;id<10;id++){
            // Find an actually empty test volume, avoiding existing branch architecture.
            BlockPos p=null;
            var node=world.node(id);
            for(int[] offset:new int[][]{{137,121},{-137,121},{137,-121},{-137,-121},{293,227},{-293,227},{293,-227},{-293,-227}}){
                var base=node.offset(offset[0],125,offset[1]);
                for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++)
                    level.getChunk((base.getX()>>4)+dx,(base.getZ()>>4)+dz);
                for(int dy=0;dy<=55;dy+=5){
                    var q=base.above(dy);
                    if(BlockPos.betweenClosedStream(q.offset(-4,-2,-4),q.offset(10,4,4))
                        .allMatch(cell->level.getBlockState(cell).isAir())){p=q;break;}
                }
                if(p!=null)break;
            }
            if(p==null)throw new AssertionError("no clear lane realm "+id);
            var mob=C9Wildling.TYPES.get(id).create(level,EntitySpawnReason.COMMAND);
            if(mob==null)throw new AssertionError("create "+id);
            var actor=C9Audit.player(level,p,23+id);
            var cells=new ArrayList<BlockPos>();
            boolean pool=id==0||id==5;
            var substance=id==0?Blocks.LAVA:Blocks.WATER;
            try{
                for(int x=-4;x<=10;x++)for(int z=-4;z<=4;z++)for(int y=-2;y<=4;y++){
                    var pos=p.offset(x,y,z);
                    if(!level.getBlockState(pos).isAir())throw new AssertionError("lane occupied "+id+" "+pos);
                    boolean wall=y==-2||x==-4||x==10||Math.abs(z)==4;
                    if(!wall&&(!pool||y>1))continue;
                    cells.add(pos);
                    level.setBlock(pos,(wall?Blocks.STONE:substance).defaultBlockState(),18);
                }
                var base=p.below(pool?0:1);
                actor.snapTo(Vec3.atBottomCenterOf(base.east(6)));
                actor.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
                // This fixture executes before normal START_LEVEL_TICK. Refresh the actual occupied realm mask.
                Frontier.tick(level);
                if(Frontier.asleep(level,base.getY()))throw new AssertionError("realm still dormant "+id);
                mob.snapTo(base.getX()+.5,base.getY(),base.getZ()+.5,-90,0);
                if(!level.addFreshEntity(mob))throw new AssertionError("place "+id);
                int found=-1,hit=-1;
                double closest=mob.distanceTo(actor);
                for(int tick=1;tick<=180;tick++){
                    data.setGameTime(start+20+tick);
                    level.tickNonPassenger(mob);
                    if(mob.getTarget()==actor&&found<0)found=tick;
                    closest=Math.min(closest,mob.distanceTo(actor));
                    if(actor.getHealth()<actor.getMaxHealth()){hit=tick;break;}
                }
                System.out.println("C9 PURSUIT realm="+id+" target="+found+" hit="+hit+" nearest="+closest+" pos="+mob.position()+" reload="+reload);
                if(found<0||hit<found||closest>3)failures.add(id);
            }finally{
                mob.discard();
                level.removePlayerImmediately(actor,Entity.RemovalReason.DISCARDED);
                for(var pos:cells)level.setBlock(pos,Blocks.AIR.defaultBlockState(),18);
                data.setGameTime(start);
            }
        }
        if(!failures.isEmpty())throw new AssertionError("pursuit failed "+failures);
        System.out.println("C9 PURSUIT PASS ten realms reload="+reload);
    }
}
