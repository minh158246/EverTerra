package com.everterra.next.boss;
import com.everterra.next.ModuleRuntime;
import com.everterra.next.worldgen.OlympianMiniBossSites;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.phys.*;
import java.util.*;

/** A site's persisted UUID lease prevents duplicate bosses after chunk reload.
 * Old unloaded encounters are invalidated before a new one can appear. */
public final class MiniBossEncounters {
    private MiniBossEncounters(){}
    private static String key(ServerLevel l,OlympianMiniBossEntity.Kind k,BlockPos p){
        return "mini_site:"+l.dimension().identifier()+":"+k.name()+":"+p.getX()+":"+p.getY()+":"+p.getZ();
    }
    private static String key(ServerLevel l,OlympianMiniBossEntity b){return key(l,b.getKind(),b.home());}
    public static void register(){
        OlympianMiniBosses.VALID=b->{
            if(!(b.level() instanceof ServerLevel l))return false;
            var d=BossLedger.get(l);String k=key(l,b);
            if(d.number(k,b.getUUID())==0)return false;
            if(l.getGameTime()%20==0)d.write(k,b.getUUID(),Math.max(1,OlympusBosses.clock(l)));
            return true;
        };
        OlympianMiniBosses.VICTORY=(b,ids)->{
            if(!(b.level() instanceof ServerLevel l))return;
            var d=BossLedger.get(l);
            if(d.number(key(l,b),b.getUUID())==0||!d.settle(b.getUUID()))return;
            for(UUID id:ids){
                FourfoldRite.award(l,b.position(),id,b.getKind().ordinal());
                ServerPlayer p=l.getServer().getPlayerList().getPlayer(id);
                if(p!=null)p.sendOverlayMessage(Component.literal(b.title()+" defeated. Divine victory trophy dropped."));
            }
        };
        OlympianMiniBosses.ENCOUNTER_END=(b,won)->{
            if(!(b.level() instanceof ServerLevel l))return;
            var d=BossLedger.get(l);String k=key(l,b);
            if(d.number(k,b.getUUID())>0){d.write(k,b.getUUID(),0);d.write(k+":cooldown",OlympusBosses.clock(l)+(won?1200:200));}
        };
        ServerTickEvents.END_LEVEL_TICK.register(MiniBossEncounters::tick);
    }
    private static void tick(ServerLevel l){
        if(!ModuleRuntime.world()||l.getGameTime()%20!=0)return;
        for(ServerPlayer p:l.players()){
            if(!p.isAlive()||p.isCreative()||p.isSpectator())continue;
            var s=OlympianMiniBossSites.at(l,p.blockPosition());
            if(s==null||p.position().distanceToSqr(Vec3.atBottomCenterOf(s.spawn()))>20*20)continue;
            var k=OlympianMiniBossEntity.Kind.valueOf(s.kind().toUpperCase(Locale.ROOT));String key=key(l,k,s.spawn());
            var d=BossLedger.get(l);int now=OlympusBosses.clock(l);
            if(d.number(key+":cooldown")>now)continue;
            UUID existing=d.ritualOwner(key);
            if(existing!=null){
                // Never spawn a clone while its current lease is alive.
                if(now-d.number(key,existing)<260)continue;
                if(!l.getEntitiesOfClass(OlympianMiniBossEntity.class,new AABB(s.spawn()).inflate(112),e->e.isAlive()&&e.getUUID().equals(existing)).isEmpty())continue;
                d.write(key,existing,0);
            }
            if(!s.generated(l)||!l.hasChunkAt(s.spawn())||!l.getWorldBorder().isWithinBounds(s.spawn()))continue;
            var b=OlympianMiniBosses.typeOf(k).create(l,EntitySpawnReason.TRIGGERED);
            if(b==null)continue;
            Vec3 at=Vec3.atBottomCenterOf(s.spawn());b.setPos(at);
            if(l.getBlockState(s.floor()).isAir()||!l.getFluidState(s.spawn()).isEmpty()||!l.noCollision(b,b.getBoundingBox()))continue;
            b.configure(s.spawn());Vec3 dir=p.position().subtract(at);float yaw=(float)Math.toDegrees(Math.atan2(-dir.x,dir.z));b.setYRot(yaw);b.setYHeadRot(yaw);b.setYBodyRot(yaw);
            d.write(key,b.getUUID(),Math.max(1,now));
            if(!l.addFreshEntity(b)){d.write(key,b.getUUID(),0);continue;}
            p.sendOverlayMessage(Component.literal(b.title()+" has awakened."));
        }
    }
}
