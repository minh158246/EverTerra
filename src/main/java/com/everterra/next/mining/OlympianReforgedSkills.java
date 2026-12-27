package com.everterra.next.mining;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.*;
import net.minecraft.world.level.ClipContext;
import java.util.*;
import static com.everterra.next.mining.OlympianAbilities.*;

/** Distinct divine movesets. World terrain is never destructively replaced by combat effects. */
public final class OlympianReforgedSkills {
    private OlympianReforgedSkills(){}
    static boolean cast(ServerLevel l,ServerPlayer p,ItemStack stack,int k,boolean alt,int charge){
        Vec3 d=p.getLookAngle().normalize(),origin=p.position(),target=aim(l,p,24);
        switch(k){
            case 0 -> {
                if(alt)return OlympianMythicSkills.cast(l,p,stack,k,true,charge); // time reversal retained
                sever(l,p,origin,d);
            }
            case 1 -> {
                if(alt){genesis(l,p,target,d);}
                else return OlympianAstralRupture.cast(l,p,target,d);
            }
            case 3 -> {
                if(alt){
                    var src=OlympianOceanDominion.liftSource(l,p);
                    if(src!=null){if(src.connectedColumns()<4)jet(l,p,src.center(),target,d,src.radius());else leviathan(l,p,src.center(),d,src.radius(),charge);}
                    else {fault(l,p,origin,d,22,2.7+charge*.45,35,true);}
                }else{
                    var src=OlympianOceanDominion.liftSource(l,p);
                    if(src!=null)jet(l,p,src.center(),target,d,src.radius());
                    else fault(l,p,origin,d,13,2.8,30,false);
                }
            }
            case 4 -> {
                if(alt){tartarus(l,p,target,d);}
                else harvest(l,p,origin,target,d);
            }
            default -> {return false;}
        }
        return true;
    }
    private static boolean present(ServerLevel l,ServerPlayer p,Vec3 c){return p.level()==l&&p.isAlive()&&p.position().distanceToSqr(c)<72*72&&l.hasChunkAt(BlockPos.containing(c));}
    private static Vec3 flat(Vec3 v){Vec3 x=new Vec3(v.x,0,v.z);return x.lengthSqr()<.0001?new Vec3(0,0,1):x.normalize();}
    private static void cue(ServerLevel l,Vec3 c,SoundEvent s,float v,float pitch){l.playSound(null,c.x,c.y,c.z,s,SoundSource.PLAYERS,v,pitch);}
    private static void gfx(ServerLevel l,ServerPlayer p,int kind,int style,Vec3 c,Vec3 dir,float radius,int duration){OlympianSpellVisualPayload.send(l,p,kind,style,c,dir,radius,duration);}
    private static Vec3 torso(LivingEntity e){return e.position().add(0,e.getBbHeight()*.55,0);}
    private static boolean sight(ServerLevel l,ServerPlayer p,Vec3 a,Vec3 b){return l.clip(new ClipContext(a,b,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p)).getType()!=HitResult.Type.BLOCK;}
    // A wide close-range immortal-severing slash, then a separate traveling judgment cut.
    private static void sever(ServerLevel l,ServerPlayer p,Vec3 c,Vec3 dir){
        Vec3 d=flat(dir);cue(l,c,SoundEvents.BEACON_POWER_SELECT,1f,.5f);
        gfx(l,p,0,7,c.add(0,1.2,0),d,7,18);
        Set<UUID> hit=new HashSet<>();
        schedule(l,6,()->{
            if(!present(l,p,c))return;cue(l,c,SoundEvents.PLAYER_ATTACK_SWEEP,1.8f,.53f);
            for(LivingEntity e:targets(l,p,c,7)){
                Vec3 delta=torso(e).subtract(c.add(0,1,0));if(delta.normalize().dot(d)<-.30||!sight(l,p,c.add(0,1,0),torso(e)))continue;
                if(hit.add(e.getUUID())){damage(l,p,e,40);e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS,140,2));e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,60,2));}
            }
        });
        schedule(l,20,()->{
            if(!present(l,p,c))return;gfx(l,p,0,8,c.add(0,1.1,0),d,22,15);
            Set<UUID> wave=new HashSet<>();for(int j=1;j<=12;j++){final Vec3 a=c.add(d.scale(j*1.7)).add(0,1,0);
                schedule(l,j,()->{if(!present(l,p,a)||!sight(l,p,c.add(0,1,0),a))return;for(var e:targets(l,p,a,3.6))if(wave.add(e.getUUID()))damage(l,p,e,hit.contains(e.getUUID())?35:38);});
            }
        });
    }
    // Primordial Disorder: reality splits into independent cells. Their coordinates
    // are rewritten twice, then the broken spatial structure falls apart. Not an
    // Event Horizon; nothing is attracted to a singularity. All terrain stays intact.
    private static void genesis(ServerLevel l,ServerPlayer p,Vec3 c,Vec3 d){
        final double radius=10.5;
        final Vec3 forward=flat(d),side=new Vec3(-forward.z,0,forward.x);
        final Set<UUID> trapped=new LinkedHashSet<>(),rewrittenProjectiles=new HashSet<>();
        final class Rewrite {
            boolean safe(LivingEntity e,Vec3 at){
                BlockPos feet=BlockPos.containing(at),floor=BlockPos.containing(at.x,at.y-.055,at.z);
                AABB box=e.getBoundingBox().move(at.subtract(e.position()));
                if(!l.isInWorldBounds(feet)||!l.isInWorldBounds(BlockPos.containing(box.maxX,box.maxY,box.maxZ))
                        ||!l.getWorldBorder().isWithinBounds(box)||at.distanceToSqr(c)>radius*radius
                        ||!l.hasChunkAt(BlockPos.containing(box.minX,box.minY,box.minZ))
                        ||!l.hasChunkAt(BlockPos.containing(box.maxX,box.minY,box.minZ))
                        ||!l.hasChunkAt(BlockPos.containing(box.minX,box.minY,box.maxZ))
                        ||!l.hasChunkAt(BlockPos.containing(box.maxX,box.minY,box.maxZ)))return false;
                var f=l.getBlockState(floor);var a=l.getBlockState(feet);var h=l.getBlockState(feet.above());
                if(!f.isFaceSturdy(l,floor,net.minecraft.core.Direction.UP)
                        ||!l.getFluidState(feet).isEmpty()||!l.getFluidState(feet.above()).isEmpty()
                        ||f.is(net.minecraft.world.level.block.Blocks.MAGMA_BLOCK)
                        ||f.is(net.minecraft.world.level.block.Blocks.CAMPFIRE)
                        ||f.is(net.minecraft.world.level.block.Blocks.SOUL_CAMPFIRE)
                        ||f.is(net.minecraft.world.level.block.Blocks.CACTUS)
                        ||f.is(net.minecraft.world.level.block.Blocks.POINTED_DRIPSTONE)
                        ||f.is(net.minecraft.world.level.block.Blocks.POWDER_SNOW)
                        ||a.is(net.minecraft.world.level.block.Blocks.FIRE)||a.is(net.minecraft.world.level.block.Blocks.SOUL_FIRE)
                        ||h.is(net.minecraft.world.level.block.Blocks.FIRE)||h.is(net.minecraft.world.level.block.Blocks.SOUL_FIRE))return false;
                // A fold cannot relocate a body through a solid wall or into a hazard.
                return l.noCollision(e,box)&&sight(l,p,torso(e),at.add(0,e.getBbHeight()*.55,0));
            }
            void relocate(LivingEntity e,int phase,int visualIndex){
                if(e.isPassenger()||e.isVehicle())return;
                Vec3 start=e.position(),before=torso(e);
                Vec3 axis=phase==0?side:forward,orth=phase==0?forward:side;
                int sign=(e.getUUID().getLeastSignificantBits()&1)==0?1:-1;
                if(start.subtract(c).dot(axis)*sign>radius*.42)sign=-sign;
                boolean moved=false;
                for(int attempt=0;attempt<4&&!moved;attempt++){
                    int signed=attempt%2==0?sign:-sign;
                    double span=attempt<2?4.5:2.9;
                    Vec3 requested=start.add(axis.scale(signed*span)).add(orth.scale((phase==0?.9:-1.25)*signed));
                    for(int dy:new int[]{0,1,-1}){
                        BlockPos cell=BlockPos.containing(requested.x,requested.y+dy,requested.z);
                        Vec3 at=Vec3.atBottomCenterOf(cell);
                        if(at.distanceToSqr(start)<1.8||!safe(e,at))continue;
                        if(e instanceof ServerPlayer victim){
                            moved=victim.teleportTo(l,at.x,at.y,at.z,Set.of(),victim.getYRot(),victim.getXRot(),false);
                        }else{e.teleportTo(at.x,at.y,at.z);moved=e.position().distanceToSqr(at)<.1;}
                        if(moved)break;
                    }
                }
                if(moved){
                    e.setDeltaMovement(Vec3.ZERO);e.resetFallDistance();
                    Vec3 delta=torso(e).subtract(before);
                    if(visualIndex<5)gfx(l,p,1,29,before,delta,(float)Math.clamp(delta.length(),1,10),16);
                }else{
                    // Uneven ground or enclosed cells: apply a small directional
                    // recoil rather than teleporting into an unsafe destination.
                    push(e,axis.scale(sign),.55,.13);
                }
            }
            void deflectProjectiles(int phase){
                for(Entity e:l.getEntities(p,new AABB(c,c).inflate(radius),
                        q->q instanceof Projectile pr&&pr.getOwner()!=p&&q.isAlive()
                        &&q.position().distanceToSqr(c)<radius*radius).stream().limit(48).toList()){
                    if(rewrittenProjectiles.size()>=64)break;
                    if(!rewrittenProjectiles.add(e.getUUID())||!sight(l,p,c,e.position()))continue;
                    Vec3 vel=e.getDeltaMovement();
                    if(vel.lengthSqr()>.01)e.setDeltaMovement(new Vec3(vel.z*(phase==0?1:-1),Math.max(.12,vel.y),vel.x*(phase==0?-1:1)).scale(.8));
                }
            }
        }
        var rewrite=new Rewrite();
        gfx(l,p,1,28,c,forward,(float)radius,104);
        cue(l,c,SoundEvents.END_PORTAL_SPAWN,1.5f,.43f);
        p.sendOverlayMessage(Component.literal("Primordial Disorder"));
        // The first fissures bind exposed victims to independent spatial cells.
        schedule(l,8,()->{
            if(!present(l,p,c))return;
            for(var e:targets(l,p,c,radius)){
                if(!sight(l,p,p.getEyePosition(),torso(e)))continue;
                trapped.add(e.getUUID());damage(l,p,e,28);
                e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,35,2,false,false));
            }
            cue(l,c,SoundEvents.AMETHYST_BLOCK_RESONATE,1.25f,.48f);
        });
        for(int tick=12;tick<=100;tick+=4){
            final int time=tick;
            schedule(l,time,()->{
                if(!present(l,p,c))return;
                // Alternate independent axes: inertia is intermittently sheared
                // sideways, not accelerated toward the cast target.
                boolean crossing=time==36||time==72;
                int phase=time<60?0:1,index=0;
                for(UUID id:trapped){
                    Entity ent=l.getEntity(id);
                    if(!(ent instanceof LivingEntity e)||!valid(p,e)||e.position().distanceToSqr(c)>(radius+1)*(radius+1))continue;
                    if(crossing){
                        rewrite.relocate(e,phase,index++);
                        damage(l,p,e,time==36?32:34);
                        e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS,18,0,false,false));
                    }else{
                        Vec3 vel=e.getDeltaMovement();
                        Vec3 axis=phase==0?side:forward;
                        double component=vel.dot(axis);
                        Vec3 folded=vel.subtract(axis.scale(component*1.5)).scale(.45);
                        e.setDeltaMovement(new Vec3(folded.x,Math.clamp(vel.y,-.8,.12),folded.z));
                        e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,9,1,false,false));
                    }
                }
                if(crossing){
                    rewrite.deflectProjectiles(phase);
                    cue(l,c,SoundEvents.ENDERMAN_TELEPORT,1.3f,phase==0?.55f:.78f);
                    cue(l,c,SoundEvents.WARDEN_SONIC_CHARGE,1.0f,.54f);
                }
            });
        }
        schedule(l,104,()->{
            if(!present(l,p,c))return;
            gfx(l,p,1,30,c,forward,(float)radius,27);
            cue(l,c,SoundEvents.WARDEN_SONIC_BOOM,1.65f,.52f);
            cue(l,c,SoundEvents.AMETHYST_BLOCK_BREAK,1.9f,.45f);
            for(UUID id:trapped){
                Entity ent=l.getEntity(id);
                if(ent instanceof LivingEntity e&&valid(p,e)&&e.position().distanceToSqr(c)<(radius+1)*(radius+1)){
                    damage(l,p,e,40);
                    if(e.isAlive()){
                        e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS,60,1,false,false));
                        e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,40,2,false,false));
                    }
                }
            }
        });
    }
    // Seismic fissure is a narrow, advancing fault rather than a circle; displaces bodies, not blocks.
    private static void fault(ServerLevel l,ServerPlayer p,Vec3 c,Vec3 dir,double range,double width,float power,boolean deep){
        Vec3 f=flat(dir);gfx(l,p,3,7,c,f,(float)range,35);cue(l,c,SoundEvents.WARDEN_SONIC_BOOM,1.3f,.48f);
        Set<UUID> hit=new HashSet<>();
        for(int n=1;n<=14;n++){int i=n;Vec3 point=c.add(f.scale(range*i/14));
            schedule(l,i*2,()->{if(!present(l,p,point)||!sight(l,p,c.add(0,1,0),point.add(0,1,0)))return;
                for(var e:targets(l,p,point,width))if(hit.add(e.getUUID())){damage(l,p,e,power);push(e,e.position().subtract(point),.8,deep?1.2:.7);e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,45,2));if(deep)schedule(l,16,()->{if(present(l,p,point)&&valid(p,e)&&e.position().distanceToSqr(point)<64)damage(l,p,e,22);});}
            });
        }
    }
    // Uses actual nearby water: a directed narrow, rising hydraulic jet.
    private static void jet(ServerLevel l,ServerPlayer p,Vec3 src,Vec3 target,Vec3 d,double radius){
        Vec3 from=src.add(0,.3,0),delta=target.subtract(from);
        if(delta.lengthSqr()<.5)delta=d.scale(12);
        final Vec3 heading=delta.normalize();final double range=Math.min(radius<1.0?7:24,Math.max(3,delta.length()));
        gfx(l,p,3,8,from,heading,(float)range,28);cue(l,src,SoundEvents.PLAYER_SPLASH_HIGH_SPEED,1.45f,.7f);
        Set<UUID> hit=new HashSet<>();
        for(int j=1;j<=12;j++){Vec3 at=from.add(heading.scale(range*j/12));
            schedule(l,j*2,()->{if(!present(l,p,at)||!sight(l,p,from,at))return;double rr=Math.min(4,Math.max(.6,radius*.85+.30));for(Entity e:l.getEntities(p,new AABB(at,at).inflate(rr),e->e.isAlive()&&!e.isSpectator()&&!e.isPassenger()).stream().limit(48).toList())if(hit.add(e.getUUID())){if(e instanceof LivingEntity le&&valid(p,le))damage(l,p,le,(float)Math.clamp(12+radius*5,14,34));e.setDeltaMovement(e.getDeltaMovement().scale(.4).add(heading.scale(1.2)).add(0,.55,0));e.push(0,0,0);if(e instanceof ServerPlayer sp)sp.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(e));}});
        }
    }
    // Vast raised water crest moves in a chosen direction, with physical flow behind it.
    private static void leviathan(ServerLevel l,ServerPlayer p,Vec3 src,Vec3 d,double radius,int charge){
        Vec3 f=flat(d);double range=16+radius*3,width=radius+2,height=radius*1.5;
        gfx(l,p,3,9,src,f,(float)range,60);cue(l,src,SoundEvents.CONDUIT_ACTIVATE,1.7f,.55f);
        Set<UUID> hit=new HashSet<>();
        for(int j=0;j<24;j++){int i=j;Vec3 at=src.add(f.scale(range*i/24));schedule(l,8+j*2,()->{
            if(!present(l,p,at))return;
            for(Entity e:l.getEntities(p,new AABB(at,at).inflate(width,height,width),e->e.isAlive()&&!e.isSpectator()&&!e.isPassenger()).stream().limit(64).toList()){
                Vec3 raw=e.position().subtract(at);if(Math.abs(raw.dot(f))>2.3)continue;
                if(e instanceof LivingEntity le&&valid(p,le)&&hit.add(e.getUUID()))damage(l,p,le,37+charge);
                Vec3 motion=e.getDeltaMovement().scale(.4).add(f.scale(.95)).add(0,.55,0);e.setDeltaMovement(motion);e.push(0,0,0);
                if(e instanceof ServerPlayer swimmer)swimmer.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(e));
            }
            if(i%8==0)cue(l,at,SoundEvents.PLAYER_SPLASH_HIGH_SPEED,1.5f,.55f);
        });}
    }
    // Soul tether: marked enemies have their soul pulled toward the bident; the owner recovers life.
    private static void harvest(ServerLevel l,ServerPlayer p,Vec3 c,Vec3 target,Vec3 d){
        Vec3 origin=p.getEyePosition();var victims=targets(l,p,target,5).stream().filter(e->sight(l,p,origin,torso(e))).limit(5).toList();
        LegendarySounds.play(l,c,"hades.soul_harvest.cast",1.0f);
        for(var e:victims){
            Vec3 a=torso(e),delta=origin.subtract(a);gfx(l,p,4,7,a,delta,(float)Math.clamp(delta.length(),1,30),38);
            e.addEffect(new MobEffectInstance(MobEffects.WITHER,100,1));
            for(int i=0;i<4;i++)schedule(l,4+i*8,()->{if(!present(l,p,c)||!valid(p,e))return;push(e,c.subtract(e.position()),.35,.07);});
            boolean lead=e==victims.getFirst();schedule(l,29,()->{if(present(l,p,c)){if(lead)LegendarySounds.play(l,target,"hades.soul_harvest.impact",1.08f);if(valid(p,e)){damage(l,p,e,36);p.heal(2.5f);}}});
        }
        if(victims.isEmpty())gfx(l,p,4,7,target,d.scale(-1),8,25);
    }
    // Open the Underworld below the target: a vertical pit, downward drag and judgment.
    private static void tartarus(ServerLevel l,ServerPlayer p,Vec3 c,Vec3 d){
        Vec3 ground=c.add(0,-.6,0);gfx(l,p,4,8,ground,d,8,76);LegendarySounds.play(l,ground,"hades.tartarus_judgment.cast",.75f);
        Set<UUID> hit=new HashSet<>();
        for(int i=0;i<18;i++){int phase=i;schedule(l,i*4+1,()->{
            if(!present(l,p,c))return;
            for(var e:targets(l,p,c,7.5)){
                Vec3 delta=c.subtract(e.position());push(e,delta,.35,-.45);
                e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,12,4));
                if(hit.add(e.getUUID())){damage(l,p,e,28);e.addEffect(new MobEffectInstance(MobEffects.WITHER,150,2));}
                if(phase==16)damage(l,p,e,40);
            }
            if(phase==0)LegendarySounds.play(l,ground,"hades.tartarus_judgment.rift",.76f);
            if(phase==16){gfx(l,p,4,9,ground,new Vec3(0,1,0),7,18);LegendarySounds.play(l,ground,"hades.tartarus_judgment.judgment",1.2f);}
        });}
    }
}
