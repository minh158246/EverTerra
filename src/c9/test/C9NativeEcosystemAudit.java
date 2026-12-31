package com.everterra.next.c9;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.*;
import java.util.*;

/** Probe production ecology on actually generated realm terrain, not simulated spawn states.
 * Only the isolated dedicated fixture invokes this. */
public class C9NativeEcosystemAudit {
    static Entity roundTrip(ServerLevel l,Mob mob){
        var report=new net.minecraft.util.ProblemReporter.Collector();
        var tag=net.minecraft.world.level.storage.TagValueOutput.createWithContext(report,l.registryAccess());
        if(!mob.save(tag))throw new AssertionError("not saveable "+mob);
        var copy=net.minecraft.world.entity.EntityType.loadEntityRecursive(
            net.minecraft.world.level.storage.TagValueInput.create(report,l.registryAccess(),tag.buildResult()),
            l,net.minecraft.world.entity.EntitySpawnReason.LOAD,e->e);
        if(!report.isEmpty()||copy==null||copy.getType()!=mob.getType()||!copy.getUUID().equals(mob.getUUID()))
            throw new AssertionError("mob roundtrip "+mob+" "+report.getReport());
        return copy;
    }
    // At the Crown, goats require STONE. A single turf-only circle cannot
    // exercise the passive spawn path. Retain it and also visit a rocky ridge.
    static BlockPos choose(C9World w,int id,boolean rocky){
        int radius=w.layout.settings.realmRadius();
        for(int n=0;n<180;n++){
            double a=n*2.3999632297;int r=112+(n%5)*29;
            int x=(int)Math.round(r*Math.cos(a)),z=(int)Math.round(r*Math.sin(a));
            if(w.sites.at(id,x,z)!=null||w.fields.at(id,x,z)!=null||Math.abs(x-TreeScale.COURT)<85&&Math.abs(z)<80)continue;
            int h=C9Land.elevation(w.seed,radius,id,x,z);if(h==C9Land.VOID)continue;
            boolean wet=id==0||id==5;if(wet&&h>-7)continue;
            int valid=0;for(int dx=-16;dx<=16;dx+=16)for(int dz=-16;dz<=16;dz+=16){
                int q=C9Land.elevation(w.seed,radius,id,x+dx,z+dz);
                if(q!=C9Land.VOID&&(wet?q<-5:Math.abs(q-h)<=9))valid++;
            }
            if(valid<7)continue;
            if(rocky){
                int rocks=0;
                long seed=w.seed+id*1999L;
                for(int dx=-22;dx<=22;dx+=2)for(int dz=-22;dz<=22;dz+=2){
                    int d=dx*dx+dz*dz;if(d<196||d>484)continue;
                    int i=x+dx,j=z+dz,alt=C9Land.elevation(w.seed,radius,id,i,j);
                    if(alt<h-7||alt>h+5||w.sites.at(id,i,j)!=null||w.fields.at(id,i,j)!=null)continue;
                    double fine=C9Land.noise(seed+1,i,j,28);
                    double g=1-Math.abs(C9Land.noise(seed+76,i+fine*17,j,82));
                    if(C9Landscape.surface(id,alt,fine,g*g*g,C9Materials.GROUND[id])==C9Materials.STRATA[id])rocks++;
                }
                if(rocks<18)continue;
            }
            return w.node(id).offset(x,wet?-3:h+1,z);
        }throw new AssertionError("no ecology sample "+id);
    }
    static void run(ServerLevel l,C9World w,boolean reload){
        if(Boolean.parseBoolean(System.getenv("C9_PURSUIT_ONLY"))){
            C9PursuitAudit.run(l,w,reload);
            return;
        }
        int successful=0,total=0,invalidTotal=0;
        for(int id=0;id<10;id++){
            var p=choose(w,id,false);
            Set<String> species=new TreeSet<>();int produced=0;boolean wild=false;
            for(int site=0;site<(id==9?2:1);site++){
                if(site==1)p=choose(w,id,true);
                for(int dx=-2;dx<=2;dx++)for(int dz=-2;dz<=2;dz++)l.getChunk((p.getX()>>4)+dx,(p.getZ()>>4)+dz);
                if(id==9){
                    int stone=0;
                    for(int dx=-23;dx<=23;dx++)for(int dz=-23;dz<=23;dz++){
                        double r=Math.hypot(dx,dz);
                        if(r<13||r>23)continue;
                        for(int dy=-7;dy<=5;dy++){
                            var at=p.offset(dx,dy,dz);
                            if(l.getBlockState(at.below()).is(C9Materials.STRATA[id])&&l.getBlockState(at).isAir()&&l.getBlockState(at.above()).isAir())stone++;
                        }
                    }
                    System.out.println("C9 CROWN HABITAT site="+site+" exposedStrata="+stone+" at="+p.toShortString());
                }
                var a=C9Audit.player(l,p,14550+id+site*100);var box=new AABB(p).inflate(32);
                try{
                    w.state.unlock(a.getUUID(),id);w.state.put("last:"+a.getUUID(),id);a.snapTo(Vec3.atBottomCenterOf(p));
                    a.connection.handleAcceptPlayerLoad(new net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket());
                    if(!a.connection.hasClientLoaded())throw new AssertionError("player still loading "+id);
                    for(int n=0;n<180;n++){
                        var before=l.getEntitiesOfClass(Mob.class,box,Mob::isAlive).stream().map(Entity::getUUID).collect(java.util.stream.Collectors.toSet());
                        int made=C9NativeEcology.tick(l,w,a,id,10000L+320L*n);
                        var fresh=l.getEntitiesOfClass(Mob.class,box,Mob::isAlive).stream().filter(m->!before.contains(m.getUUID())).toList();
                        if(fresh.size()!=made||before.size()+fresh.size()>5&&made>0)throw new AssertionError("cap/native mismatch realm "+id+" made="+made+" entities="+fresh.size()+" before="+before.size());
                        for(var m:fresh){String type=BuiltInRegistries.ENTITY_TYPE.getKey(m.getType()).toString();
                            if(m instanceof C9Wildling predator){
                                if(predator.kind.ordinal()!=id||predator.getType()!=C9Wildling.TYPES.get(id)
                                    ||predator.getLootTable().isEmpty()||predator.distanceToSqr(a)<144)
                                    throw new AssertionError("wrong predator "+id+" "+type);
                                if(!wild){
                                    roundTrip(l,m);
                                    if(!predator.doHurtTarget(l,a)||a.getHealth()>=a.getMaxHealth())throw new AssertionError("attack "+id+" health="+a.getHealth()+" immune="+a.isInvulnerableTo(l,l.damageSources().mobAttack(predator)));
                                    a.setHealth(a.getMaxHealth());a.clearFire();
                                }
                                wild=true;
                            }else if(C9EcologyPlan.profile(id).stream().noneMatch(q->q.id().equals(type)))throw new AssertionError("wrong fauna "+id+" "+type);
                            species.add(type);m.discard();}
                        produced+=made;
                        if(wild&&species.size()>=2&&produced>=6)break;
                    }
                }finally{l.removePlayerImmediately(a,Entity.RemovalReason.DISCARDED);}
                if(wild&&species.size()>=2)break;
            }
            if(!wild||species.size()<2)throw new AssertionError("missing predator or native fauna "+id+" "+species);
            int cover=0,invalid=0;
            var expected=Set.of(net.minecraft.world.level.block.Blocks.SHORT_GRASS,net.minecraft.world.level.block.Blocks.FERN,net.minecraft.world.level.block.Blocks.PINK_PETALS,
                net.minecraft.world.level.block.Blocks.SMALL_AMETHYST_BUD,net.minecraft.world.level.block.Blocks.MEDIUM_AMETHYST_BUD,net.minecraft.world.level.block.Blocks.AMETHYST_CLUSTER,
                net.minecraft.world.level.block.Blocks.CRIMSON_ROOTS,net.minecraft.world.level.block.Blocks.WARPED_ROOTS,net.minecraft.world.level.block.Blocks.NETHER_WART,
                net.minecraft.world.level.block.Blocks.CRIMSON_FUNGUS,net.minecraft.world.level.block.Blocks.WARPED_FUNGUS,net.minecraft.world.level.block.Blocks.SOUL_FIRE,
                net.minecraft.world.level.block.Blocks.SNOW,net.minecraft.world.level.block.Blocks.OXEYE_DAISY,net.minecraft.world.level.block.Blocks.CORNFLOWER,
                net.minecraft.world.level.block.Blocks.POPPY,net.minecraft.world.level.block.Blocks.ALLIUM,net.minecraft.world.level.block.Blocks.DANDELION,
                net.minecraft.world.level.block.Blocks.CHORUS_FLOWER,net.minecraft.world.level.block.Blocks.SEAGRASS,net.minecraft.world.level.block.Blocks.KELP,net.minecraft.world.level.block.Blocks.KELP_PLANT,
                net.minecraft.world.level.block.Blocks.BLUE_ORCHID,net.minecraft.world.level.block.Blocks.LILY_OF_THE_VALLEY,net.minecraft.world.level.block.Blocks.AZURE_BLUET,
                net.minecraft.world.level.block.Blocks.MOSS_CARPET,net.minecraft.world.level.block.Blocks.DEAD_BUSH,net.minecraft.world.level.block.Blocks.SWEET_BERRY_BUSH,
                net.minecraft.world.level.block.Blocks.TORCHFLOWER,net.minecraft.world.level.block.Blocks.FLOWERING_AZALEA);
            for(int dx=-16;dx<=16;dx++)for(int dz=-16;dz<=16;dz++){
                int x=p.getX()+dx-w.tree.x(),z=p.getZ()+dz-w.tree.z();
                int h=C9Land.elevation(w.seed,w.layout.settings.realmRadius(),id,x,z);
                if(h==C9Land.VOID)continue;
                var top=w.node(id).offset(x,h,z);
                if(id==0&&l.getBlockState(top).is(net.minecraft.world.level.block.Blocks.MAGMA_BLOCK))cover++;
                var q=top.above();var bs=l.getBlockState(q);
                if(expected.contains(bs.getBlock())){cover++;if(!bs.canSurvive(l,q)){invalid++;System.out.println("C9 INVALID COVER realm="+id+" block="+bs+" base="+l.getBlockState(q.below())+" pos="+q.toShortString());}}
            }
            total+=produced;if(produced>0)successful++;
            System.out.println("C9 ECOLOGY NATIVE realm="+id+" produced="+produced+" types="+species+" groundCover="+cover+" invalidCover="+invalid+" at="+p.toShortString()+" reload="+reload);
            invalidTotal+=invalid;
        }
        System.out.println("C9 ECOLOGY NATIVE RESULT nonempty="+successful+"/10 mobs="+total+" reload="+reload);
        if(invalidTotal>0)throw new AssertionError("invalid physical cover total "+invalidTotal);
        if(successful!=10)throw new AssertionError("Native ecology absent in "+(10-successful)+" realms");
        C9Audit.ecoAudit(l,w,reload);
        if(Boolean.parseBoolean(System.getenv("C9_INCLUDE_PURSUIT")))C9PursuitAudit.run(l,w,reload);
    }
}
