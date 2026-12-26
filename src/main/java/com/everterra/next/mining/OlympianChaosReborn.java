package com.everterra.next.mining;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import java.util.Set;
import java.util.HashSet;
import java.util.UUID;
import java.util.Comparator;
import static com.everterra.next.mining.OlympianAbilities.*;

/** Independent primordial laws, new R/Z/X actions for Chaos. No other gods or summoned avatars. */
public final class OlympianChaosReborn {
    private OlympianChaosReborn() {}
    public static final int R_COST=0,Z_COST=0,X_COST=0;
    public static final int R_COOLDOWN=260,Z_COOLDOWN=320,X_COOLDOWN=360;
    private static final double EVENT_RADIUS=13, STAR_RADIUS=7;

    public static boolean cast(ServerLevel l,ServerPlayer p,ItemStack s,int mode,int charge) {
        if(l!=p.level()||!p.isAlive()||OlympianWeapons.kind(s)!=1)return false;
        if(mode<1||mode>3)return false;
        Vec3 dir=p.getLookAngle().normalize(), at=aim(l,p,mode==3?28:24);
        if(!present(l,p,at,48))return false;
        if(mode==3) {
            Vec3 start=p.position();
            Vec3 end=landing(l,p,at,dir);
            if(end==null||start.distanceToSqr(end)<4)return false;
            // The warp itself is reversible in game and never creates chunks or changes blocks.
            if(!p.teleportTo(l,end.x,end.y,end.z,Set.of(),p.getYRot(),p.getXRot(),false))return false;
            p.setDeltaMovement(Vec3.ZERO);p.resetFallDistance();
            seam(l,p,start,end);
            return true;
        }
        if(mode==1)horizon(l,p,at,dir);
        else if(mode==2)stellar(l,p,at,dir);
        else return false;
        return true;
    }

    private static boolean present(ServerLevel l,ServerPlayer p,Vec3 c,double range) {
        return p.level()==l&&p.isAlive()&&!p.isRemoved()&&p.position().distanceToSqr(c)<=range*range
                &&l.hasChunkAt(BlockPos.containing(c))&&l.getWorldBorder().isWithinBounds(BlockPos.containing(c));
    }
    private static void cue(ServerLevel l,Vec3 at,SoundEvent s,float volume,float pitch) {
        l.playSound(null,at.x,at.y,at.z,s,SoundSource.PLAYERS,volume,pitch);
    }
    private static void gfx(ServerLevel l,ServerPlayer p,int style,Vec3 c,Vec3 d,float radius,int duration) {
        OlympianSpellVisualPayload.send(l,p,1,style,c,d,radius,duration);
    }
    private static Vec3 torso(LivingEntity e) {return e.position().add(0,e.getBbHeight()*.55,0);}
    private static boolean clear(ServerLevel l,ServerPlayer p,Vec3 a,Vec3 b){
        return l.clip(new ClipContext(a,b,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p)).getType()!=HitResult.Type.BLOCK;
    }
    private static Vec3 clamp(Vec3 v,double max) {return v.lengthSqr()>max*max?v.normalize().scale(max):v;}

    /** R Event Horizon: distance-dependent acceleration, momentum capture, safe item release and a final collapse. */
    private static void horizon(ServerLevel l,ServerPlayer p,Vec3 aim,Vec3 dir) {
        final Vec3 c=aim.add(0,1.3,0);
        gfx(l,p,17,c,dir,(float)EVENT_RADIUS,104);
        cue(l,c,SoundEvents.WARDEN_SONIC_CHARGE,1.65f,.50f);
        // Pull every two ticks; query/callback count is strictly bounded; no world modifications.
        for(int i=0;i<46;i++){
            final int tick=4+i*2;
            schedule(l,tick,()->{
                if(!present(l,p,c,56))return;
                double compression=tick<76?1:Math.max(.18,1-(tick-76)/24.0);
                for(Entity e:l.getEntities(p,new AABB(c,c).inflate(EVENT_RADIUS),
                        e->e.isAlive()&&!e.isRemoved()&&!e.isPassenger()&&!e.isSpectator()
                        &&(e instanceof LivingEntity le&&valid(p,le)||e instanceof ItemEntity
                        ||e instanceof Projectile pr&&pr.getOwner()!=p
                        ||e instanceof AbstractBoat&&!e.isVehicle()))
                        .stream().sorted(Comparator.comparingDouble(e->e.position().distanceToSqr(c))).limit(64).toList()){
                    Vec3 delta=c.subtract(e instanceof LivingEntity le?torso(le):e.position());
                    double distance=delta.length();
                    if(distance>EVENT_RADIUS||distance<.04)continue;
                    // Inverse-distance field with a softened finite center; stronger during compression.
                    double gravity=Math.min(.74,(.28+tick*.0035)*(4.6/(distance+1.5)));
                    if(e instanceof Projectile pr){
                        // Swallow incoming hostile projectiles at horizon without altering terrain/inventory.
                        if(distance<1.05&&clear(l,p,e.position(),c)){pr.discard();continue;}
                        e.setDeltaMovement(clamp(e.getDeltaMovement().scale(.80).add(delta.normalize().scale(gravity*1.8)),2.2));
                    }else{
                        double minRadius=e instanceof ItemEntity?.55:1.0;
                        Vec3 v=e.getDeltaMovement().scale(.79);
                        if(distance>minRadius)v=v.add(delta.normalize().scale(gravity));
                        else {
                            // A gentle tangential orbit keeps items and combat targets from stacking precisely.
                            Vec3 tangent=new Vec3(-delta.z,0,delta.x).normalize();
                            v=v.add(tangent.scale(.15*compression));
                        }
                        e.setDeltaMovement(clamp(v,1.45));e.push(0,0,0);
                    }
                    if(e instanceof LivingEntity le){
                        le.resetFallDistance();
                        if(tick%20==4 && distance<7.0 && clear(l,p,c,torso(le))){
                            damage(l,p,le,12+tick*.09f);
                            le.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,34,1,false,false));
                        }
                    }
                }
            });
        }
        schedule(l,96,()->{
            if(!present(l,p,c,56))return;
            gfx(l,p,18,c,dir,(float)EVENT_RADIUS,24);
            cue(l,c,SoundEvents.WARDEN_SONIC_BOOM,2f,.46f);
            for(LivingEntity e:targets(l,p,c,EVENT_RADIUS)){
                if(!clear(l,p,c,torso(e)))continue;
                damage(l,p,e,e.position().distanceToSqr(c)<16?40:27);
                push(e,e.position().subtract(c),1.10,.26);e.resetFallDistance();
            }
            // Never delete items. Let the terminal gravitational rebound scatter them gently.
            for(Entity e:l.getEntities(p,new AABB(c,c).inflate(6),e->e instanceof ItemEntity).stream().limit(32).toList()){
                Vec3 away=e.position().subtract(c);if(away.lengthSqr()<.01)away=new Vec3(0,1,0);
                e.setDeltaMovement(clamp(away.normalize().scale(.48).add(0,.18,0),.65));
            }
        });
    }

    /** Shared deterministic orbit geometry for exact server/client star impact positions. */
    public static Vec3 starPoint(Vec3 center,double radius,int index,double age) {
        double t=age*.036+index*Math.PI*2/3;
        return center.add(Math.cos(t)*radius,1.3+.54*Math.sin(t*2+index),Math.sin(t)*radius);
    }

    /** Deterministic elevated cosmic tiers, shared by the server and the renderer. */
    public static Vec3 stellarPoint(Vec3 center,double age){
        return center.add(0,6.1+.36*Math.sin(age*.075),0);
    }
    public static Vec3 galaxyPoint(Vec3 center,double radius,int index,double age){
        double a=.38+index*Math.PI*2/3+age*.013;
        double orbit=radius*(.67+index*.035);
        return center.add(Math.cos(a)*orbit,9.1+index*1.35+.55*Math.sin(age*.044+index*1.4),Math.sin(a)*orbit);
    }
    /** Z Cosmic Unmaking: a fractured cosmic domain; local physical laws shift as the
     * galaxies interpenetrate, then all of space releases in a single collapse. */
    private static void stellar(ServerLevel l,ServerPlayer p,Vec3 c,Vec3 dir){
        final double cosmicRadius=13;
        gfx(l,p,31,c,dir,(float)cosmicRadius,156);
        cue(l,c,SoundEvents.BEACON_ACTIVATE,1.5f,.53f);
        // Six alternating directional fields, distinct from Event Horizon's radial pull.
        // No persistent gravity changes, teleports, terrain edits or celestial explosions.
        for(int tick=8;tick<144;tick+=4){
            final int t=tick,phase=t/24;
            schedule(l,t,()->{
                if(!present(l,p,c,56))return;
                final boolean pulse=t%24==8;
                if(pulse)cue(l,c,SoundEvents.WARDEN_SONIC_BOOM,1.15f,.48f+phase*.055f);
                final double turn=phase*2.399963+(c.x*.031+c.z*.049);
                Vec3 fieldOrigin=c.add(0,1.0,0);
                for(LivingEntity e:targets(l,p,c,cosmicRadius)){
                    if(!clear(l,p,fieldOrigin,torso(e)))continue;
                    Vec3 loc=e.position().subtract(c);
                    double angle=Math.atan2(loc.z,loc.x);
                    double sector=Math.sin(angle*3+turn+phase*.78);
                    double shear=turn+(sector<0?Math.PI:0)+.48*Math.sin(loc.length()*.68+phase);
                    // The moving gradient contains adjacent opposed streams, not an orbit or suction.
                    double horizontal=.26+.22*Math.abs(sector);
                    double vertical=(phase%3==1?.29:phase%3==2?-.07:.13)+.10*sector;
                    double edge=Math.max(.35,1-loc.length()/cosmicRadius*.65);
                    Vec3 motion=e.getDeltaMovement().scale(.75).add(Math.cos(shear)*horizontal*edge,vertical*edge,Math.sin(shear)*horizontal*edge);
                    e.setDeltaMovement(clamp(motion,1.05));e.push(0,0,0);
                    if(vertical>0)e.resetFallDistance();
                    if(pulse){
                        damage(l,p,e,loc.lengthSqr()<16?24:sector>-.36?18:12);
                        if(e.isAlive())e.addEffect(new MobEffectInstance(MobEffects.GLOWING,28,0,false,false));
                    }
                }
                // Adjacent loose items drift with the same shifting sectors;
                // the field never deletes, damages or consumes dropped items.
                for(Entity e:l.getEntities(p,new AABB(c,c).inflate(cosmicRadius),
                        e->e instanceof ItemEntity&&e.isAlive()&&!e.isRemoved()).stream()
                        .sorted(Comparator.comparingDouble(e->e.position().distanceToSqr(c))).limit(32).toList()){
                    Vec3 loc=e.position().subtract(c);
                    if(loc.lengthSqr()>cosmicRadius*cosmicRadius||!clear(l,p,fieldOrigin,e.position()))continue;
                    double sector=Math.sin(Math.atan2(loc.z,loc.x)*3+turn+phase*.78);
                    double shear=turn+(sector<0?Math.PI:0)+.48*Math.sin(loc.length()*.68+phase);
                    Vec3 move=e.getDeltaMovement().scale(.68).add(Math.cos(shear)*.18,.05+.07*sector,Math.sin(shear)*.18);
                    e.setDeltaMovement(clamp(move,.55));e.push(0,0,0);
                }
            });
        }
        schedule(l,144,()->{
            if(!present(l,p,c,56))return;
            gfx(l,p,32,c,dir,(float)cosmicRadius,28);
            cue(l,c,SoundEvents.GENERIC_EXPLODE.value(),2.0f,.42f);
            for(LivingEntity e:targets(l,p,c,cosmicRadius)){
                if(!clear(l,p,c.add(0,1,0),torso(e)))continue;
                damage(l,p,e,e.position().distanceToSqr(c)<45?40:34);
                push(e,e.position().subtract(c),1.18,.50);
            }
        });
    }

    /** X World Seam: a supported, collision-checked local fold to an aimed landing, with one cut along the path. */
    private static Vec3 landing(ServerLevel l,ServerPlayer p,Vec3 target,Vec3 dir) {
        BlockPos center=BlockPos.containing(target.subtract(dir.scale(.6)));
        Vec3 best=null;double bestDistance=Double.MAX_VALUE;
        for(int y=-3;y<=3;y++)for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++){
            BlockPos q=center.offset(x,y,z);
            if(!l.hasChunkAt(q)||!l.isInWorldBounds(q)||!l.isInWorldBounds(q.above())||!l.isInWorldBounds(q.below())
                    ||!l.getWorldBorder().isWithinBounds(q))continue;
            var floor=l.getBlockState(q.below());var feet=l.getBlockState(q);var head=l.getBlockState(q.above());
            if(!floor.isFaceSturdy(l,q.below(),Direction.UP)||!feet.isAir()||!head.isAir()
                    ||!l.getFluidState(q).isEmpty()||!l.getFluidState(q.above()).isEmpty()
                    ||floor.is(Blocks.MAGMA_BLOCK)||floor.is(Blocks.CAMPFIRE)||floor.is(Blocks.SOUL_CAMPFIRE)
                    ||floor.is(Blocks.POINTED_DRIPSTONE)||floor.is(Blocks.POWDER_SNOW)||floor.is(Blocks.CACTUS))continue;
            Vec3 at=Vec3.atBottomCenterOf(q);
            AABB box=p.getBoundingBox().move(at.subtract(p.position()));
            if(!l.getWorldBorder().isWithinBounds(box)||!l.noCollision(p,box))continue;
            double distance=at.distanceToSqr(target);
            if(distance<bestDistance&&p.position().distanceToSqr(at)<30*30){bestDistance=distance;best=at;}
        }
        return best;
    }
    private static void seam(ServerLevel l,ServerPlayer p,Vec3 from,Vec3 to){
        Vec3 a=from.add(0,1.1,0),b=to.add(0,1.1,0),d=b.subtract(a).normalize();
        double len=a.distanceTo(b);
        gfx(l,p,21,a,d,(float)len,24);gfx(l,p,22,to,d,3.6f,40);
        cue(l,from,SoundEvents.ENDERMAN_TELEPORT,1.6f,.58f);
        cue(l,to,SoundEvents.WARDEN_SONIC_BOOM,1.35f,.80f);
        Set<UUID> visited=new HashSet<>();
        for(int j=0;j<=10;j++){
            Vec3 mark=a.lerp(b,j/10.0);
            if(!l.hasChunkAt(BlockPos.containing(mark)))continue;
            for(LivingEntity e:targets(l,p,mark,2.8)){
                if(!visited.add(e.getUUID())||!clear(l,p,mark,torso(e)))continue;
                damage(l,p,e,30);
                e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,45,2,false,false));
            }
        }
        for(LivingEntity e:targets(l,p,to,4.5)){
            if(visited.add(e.getUUID())&&clear(l,p,b,torso(e)))damage(l,p,e,35);
            push(e,e.position().subtract(to),1.05,.22);
        }
    }
}

