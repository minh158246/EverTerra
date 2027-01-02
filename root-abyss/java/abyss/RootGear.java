package abyss;
import java.util.*;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.*;
import net.minecraft.core.registries.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.util.Unit;
import net.minecraft.world.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.equipment.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;

public final class RootGear {
    public static Item CLAW,WINGS;
    public static EntityType<GearRootFx> ROOTS;
    static final Identifier ROT=RootAbyss.id("dread_rot");
    static final DustParticleOptions SAP=new DustParticleOptions(0x9c528c,.72f);
    static final DustParticleOptions ASH=new DustParticleOptions(0x34594e,.5f);
    static final Map<ServerPlayer,State> STATES=new WeakHashMap<>();
    static final Map<LivingEntity,Long> CORRODED=new WeakHashMap<>();
    static final int ROT_TICKS=100,CLAW_CD=140,DIVE_CD=300;
    static class State {
        ServerLevel level;
        UUID prey;int marks,expire,lastHit=-100;
        Cast cast;
        boolean shift,dive;int diveEnd;
    }
    record Cast(int start,InteractionHand hand,Vec3 origin,List<Vec3> roots){}
    public record CastPose(int entity) implements net.minecraft.network.protocol.common.custom.CustomPacketPayload{
        public static final Type<CastPose> TYPE=new Type<>(RootAbyss.id("gnarled_cast"));
        public static final net.minecraft.network.codec.StreamCodec<net.minecraft.network.FriendlyByteBuf,CastPose> CODEC=new net.minecraft.network.codec.StreamCodec<>(){
            public CastPose decode(net.minecraft.network.FriendlyByteBuf b){return new CastPose(b.readVarInt());}
            public void encode(net.minecraft.network.FriendlyByteBuf b,CastPose p){b.writeVarInt(p.entity);}
        };
        public Type<CastPose> type(){return TYPE;}
    }
    static State state(ServerPlayer p){
        var s=STATES.computeIfAbsent(p,k->new State());
        if(s.level!=p.level()){s.level=p.level();s.prey=null;s.marks=0;s.cast=null;s.dive=false;s.shift=false;s.lastHit=-100;}
        if(p.tickCount>s.expire){s.prey=null;s.marks=0;}
        return s;
    }
    static boolean paired(ServerPlayer p){return p.getMainHandItem().is(CLAW)&&p.getOffhandItem().is(CLAW);}
    static void say(ServerPlayer p,String s){p.sendOverlayMessage(Component.literal(s).withStyle(ChatFormatting.GOLD));}
    static ItemStack wingStack(net.minecraft.world.entity.player.Player p){var chest=p.getItemBySlot(EquipmentSlot.CHEST);return chest.is(WINGS)?chest:RootGearBack.find(p); }
    static void damageWing(ServerPlayer p,ItemStack wing,int n){if(p.getItemBySlot(EquipmentSlot.CHEST)==wing)wing.hurtAndBreak(n,p,EquipmentSlot.CHEST);else RootGearBack.damage(p,wing,n);}
    public static void register(){
        var key=ResourceKey.create(Registries.ITEM,RootAbyss.id("rootgnawer"));
        CLAW=Registry.register(BuiltInRegistries.ITEM,key,new GearItem(new Item.Properties().setId(key).rarity(Rarity.RARE).sword(ToolMaterial.NETHERITE,8.0f,-2.25f),true));
        var wingKey=ResourceKey.create(Registries.ITEM,RootAbyss.id("corpsewing"));
        WINGS=Registry.register(BuiltInRegistries.ITEM,wingKey,new GearItem(new Item.Properties().setId(wingKey).rarity(Rarity.RARE).durability(432).repairable(Items.PHANTOM_MEMBRANE)
            .component(DataComponents.GLIDER,Unit.INSTANCE)
            .component(DataComponents.EQUIPPABLE,Equippable.builder(EquipmentSlot.CHEST).setAsset(ResourceKey.create(EquipmentAssets.ROOT_ID,RootAbyss.id("corpsewing"))).build()),false));
        var fx=ResourceKey.create(Registries.ENTITY_TYPE,RootAbyss.id("gear_roots"));
        ROOTS=Registry.register(BuiltInRegistries.ENTITY_TYPE,fx,EntityType.Builder.of(GearRootFx::new,MobCategory.MISC).sized(.1f,.1f).noSave().noSummon().clientTrackingRange(8).updateInterval(1).build(fx));
        RootGearFlight.register();
        net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.clientboundPlay().register(CastPose.TYPE,CastPose.CODEC);
        ServerTickEvents.END_SERVER_TICK.register(server->{
            CORRODED.entrySet().removeIf(entry->{
                LivingEntity target=entry.getKey();
                if(target==null)return true;
                if(!target.isAlive()||target.level().getGameTime()>entry.getValue()){
                    var armor=target.getAttribute(Attributes.ARMOR);if(armor!=null)armor.removeModifier(ROT);return true;
                }
                return false;
            });
            for(ServerPlayer p:server.getPlayerList().getPlayers()){
                var wing=wingStack(p);
                if(!STATES.containsKey(p)&&wing.isEmpty()&&!RootGearFlight.owns(p)&&!RootGearFlight.speedLease(p))continue;
                var s=state(p);RootGearFlight.tick(p,wing,s.dive);
                if(!p.isAlive()||p.isSpectator()){s.cast=null;s.dive=false;RootGearFlight.sync(p,wing,false);continue;}
                if(s.cast!=null)tickClaw(p,s);
                tickWing(p,s);
                RootGearFlight.sync(p,wingStack(p),s.dive);
            }
        });
    }
    static final class GearItem extends Item{
        final boolean claw;
        GearItem(Properties p,boolean c){super(p);claw=c;}
        @Override public Component getName(ItemStack stack){return super.getName(stack).copy().withStyle(ChatFormatting.GOLD);}
        @Override public void appendHoverText(ItemStack stack,TooltipContext c,net.minecraft.world.item.component.TooltipDisplay d,java.util.function.Consumer<Component> out,TooltipFlag flag){
            out.accept(Component.literal("Legendary").withStyle(ChatFormatting.GOLD));
            if(claw){
                out.accept(Component.literal("Dread Rot: 3 melee marks soften armor by 3 for 5s.").withStyle(ChatFormatting.DARK_PURPLE));
                out.accept(Component.literal("Equip both talons. Use: Gnarled Hunger, rooting slash + life drain; 7s cooldown.").withStyle(ChatFormatting.GRAY));
            }else{
                out.accept(Component.literal("Chest or Trinkets Back. Left Alt: takeoff / Abyssal Surge. Steer with mouse; Sprint: fast flight.").withStyle(ChatFormatting.GRAY));
                out.accept(Component.literal("Gravefall: Sprint + Shift in free flight; Shift while gliding. 15s cooldown.").withStyle(ChatFormatting.DARK_PURPLE));
            }
        }
        @Override public void postHurtEnemy(ItemStack stack,LivingEntity target,LivingEntity attacker){
            super.postHurtEnemy(stack,target,attacker);
            if(claw&&attacker instanceof ServerPlayer p)mark(p,target);
        }
        @Override public InteractionResult use(Level level,Player p,InteractionHand h){
            if(!claw)return super.use(level,p,h);
            if(!(p instanceof ServerPlayer sp))return InteractionResult.SUCCESS;
            if(!paired(sp)){say(sp,"Equip both Rootgnawer talons.");return InteractionResult.FAIL;}
            return begin(sp,h)?InteractionResult.SUCCESS:InteractionResult.FAIL;
        }
    }
    static void mark(ServerPlayer p,LivingEntity target){
        if(!(target instanceof Mob)||!target.isAlive()||p.isAlliedTo(target))return;
        State s=state(p);if(p.tickCount-s.lastHit<5||s.cast!=null)return;
        s.lastHit=p.tickCount;
        if(!target.getUUID().equals(s.prey)){s.prey=target.getUUID();s.marks=0;}
        s.marks=Math.min(3,s.marks+1);s.expire=p.tickCount+ROT_TICKS;
        say(p,"Dread Rot  "+s.marks+"/3");
        var l=p.level();var at=target.position().add(0,target.getBbHeight()*.6,0);
        l.sendParticles(SAP,at.x,at.y,at.z,2+s.marks*2,.15,.22,.15,.04);
        var toward=new Vec3(p.getX()-target.getX(),0,p.getZ()-target.getZ()).normalize();spawn(l,at.add(toward.scale(target.getBbWidth()*.5+.26)),clawCutKind(p),p.getYRot());
        if(s.marks==3){
            var armor=target.getAttribute(Attributes.ARMOR);
            if(armor!=null){armor.addOrUpdateTransientModifier(new AttributeModifier(ROT,-3.0,AttributeModifier.Operation.ADD_VALUE));CORRODED.put(target,l.getGameTime()+ROT_TICKS);}
            l.sendParticles(ASH,at.x,at.y,at.z,8,.25,.25,.25,.06);
            l.playSound(null,at.x,at.y,at.z,SoundEvents.DEEPSLATE_BREAK,SoundSource.PLAYERS,.65f,.67f);
        }
    }
    // BC sets the active combo on the server before the accepted hit.
    // Read that exact attack and hand, not a client-supplied effect or mark count.
    public static long[] cutKinds=new long[6];
    static int clawCutKind(ServerPlayer p){
        int style=1;boolean left=p.getMainArm()==HumanoidArm.LEFT;
        if(net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("bettercombat")){
            try{
                Object a=p.getClass().getMethod("getCurrentAttack").invoke(p);
                if(a!=null){
                    Object atk=a.getClass().getMethod("attack").invoke(a);
                    String anim=(String)atk.getClass().getMethod("animation").invoke(atk);
                    style=anim.contains("rake_down")?0:anim.contains("rake_up")?2:1;
                    if((Boolean)a.getClass().getMethod("isOffHand").invoke(a))left=!left;
                }
            }catch(ReflectiveOperationException|LinkageError ignored){}
        }
        int k=style*2+(left?1:0);cutKinds[k]++;return 2+k;
    }
    static Vec3 ground(ServerPlayer p,Vec3 v){
        var l=p.level();var pos=BlockPos.containing(v.x,p.getY()+1.0,v.z);
        for(int i=0;i<5;i++,pos=pos.below()){
            if(!l.hasChunkAt(pos))return null;
            if(l.getBlockState(pos).isAir()&&l.getBlockState(pos.below()).isSolid())return Vec3.atBottomCenterOf(pos);
        }
        return null;
    }
    static boolean begin(ServerPlayer p,InteractionHand hand){
        State s=state(p);var st=p.getItemInHand(hand);
        if(!paired(p)||s.cast!=null||p.isSpectator()||!p.isAlive()||p.getCooldowns().isOnCooldown(st))return false;
        Vec3 dir=p.getLookAngle();dir=new Vec3(dir.x,0,dir.z);
        if(dir.lengthSqr()<.001)return false;
        dir=dir.normalize();var side=new Vec3(dir.z,0,-dir.x);
        List<Vec3> roots=new ArrayList<>();
        for(int i=0;i<3;i++){
            Vec3 top=ground(p,p.position().add(dir.scale(1.8+1.65*i)).add(side.scale((i==1?-.52:.52))));
            if(top!=null&&!roots.contains(top))roots.add(top);
        }
        if(roots.isEmpty()){say(p,"No exposed earth for Gnarled Hunger.");return false;}
        s.cast=new Cast(p.tickCount,hand,p.position(),List.copyOf(roots));p.getCooldowns().addCooldown(st,CLAW_CD);
        say(p,"Gnarled Hunger");
        p.level().playSound(null,p.getX(),p.getY(),p.getZ(),SoundEvents.DEEPSLATE_BREAK,SoundSource.PLAYERS,.95f,.55f);
        var footprint=ground(p,p.position());
        if(footprint!=null)spawn(p.level(),footprint,8,p.getYRot());
        for(int i=0;i<roots.size();i++){
            Vec3 at=roots.get(i);spawn(p.level(),at,9+i,p.getYRot());
            p.level().sendParticles(SAP,at.x,at.y+.08,at.z,5,.4,.09,.4,.02);
        }
        var pose=new CastPose(p.getId());
        for(var viewer:p.level().players())if(viewer.distanceToSqr(p)<=64*64&&net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.canSend(viewer,CastPose.TYPE))
            net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(viewer,pose);
        return true;
    }
    static void tickClaw(ServerPlayer p,State s){
        var c=s.cast;if(!paired(p)||p.position().distanceToSqr(c.origin)>36){s.cast=null;return;}
        int age=p.tickCount-c.start;if(age==8){
            p.swingAndResetAttackStrength(c.hand,net.minecraft.world.item.component.SwingAnimation.DEFAULT,true);
            p.level().playSound(null,p.getX(),p.getY(),p.getZ(),SoundEvents.PLAYER_ATTACK_SWEEP,SoundSource.PLAYERS,1.05f,.62f);
            p.level().playSound(null,p.getX(),p.getY(),p.getZ(),SoundEvents.DEEPSLATE_BREAK,SoundSource.PLAYERS,1.05f,.48f);
            Set<UUID> struck=new HashSet<>();float life=0;
            for(Vec3 pos:c.roots){
                for(Mob mob:p.level().getEntitiesOfClass(Mob.class,new AABB(pos.x-1.35,pos.y-.5,pos.z-1.35,pos.x+1.35,pos.y+2.6,pos.z+1.35),
                    m->m.isAlive()&&!p.isAlliedTo(m)&&(m instanceof Enemy||m.getUUID().equals(s.prey)))){
                    if(!struck.add(mob.getUUID())||!p.hasLineOfSight(mob))continue;
                    float before=mob.getHealth();boolean rot=mob.getUUID().equals(s.prey)&&s.marks>0;
                    if(mob.hurtServer(p.level(),p.damageSources().playerAttack(p),rot?12+s.marks:12)){
                        mob.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,36,3));
                        float drained=Math.max(0,before-mob.getHealth())*.18f;
                        life+=drained;
                        if(drained>0)spawnDrain(p,mob);
                        if(rot){s.prey=null;s.marks=0;}
                        p.level().sendParticles(SAP,mob.getX(),mob.getY()+.4,mob.getZ(),9,.25,.35,.25,.06);
                        p.level().sendParticles(ASH,mob.getX(),mob.getY()+.2,mob.getZ(),7,.27,.18,.27,.04);
                    }
                }
            }
            if(life>0)p.heal(Math.min(life,4f));
            say(p,"Gnarled Hunger  •  "+struck.size()+" caught");
        }
        if(age>=18)s.cast=null;
    }
    static void tickWing(ServerPlayer p,State s){
        var wing=wingStack(p);
        boolean wearing=wing.is(WINGS),shift=p.isShiftKeyDown(),pressed=shift&&!s.shift;s.shift=shift;
        if(!wearing||p.isInWater()||p.isSpectator()){s.dive=false;return;}
        if(pressed&&(p.isFallFlying()||RootGearFlight.powered(p,wing)&&p.getLastClientInput().sprint())&&!p.getCooldowns().isOnCooldown(wing)){
            s.dive=true;s.diveEnd=p.tickCount+40;p.getCooldowns().addCooldown(wing,DIVE_CD);
            RootGearFlight.stopForDive(p);damageWing(p,wing,2);say(p,"Gravefall  •  Dive!");
            p.level().playSound(null,p.getX(),p.getY(),p.getZ(),SoundEvents.PLAYER_ATTACK_SWEEP,SoundSource.PLAYERS,.85f,.55f);
        }
        if(!s.dive)return;
        if(p.onGround()){
            s.dive=false;p.resetFallDistance();
            Vec3 at=p.position();spawn(p.level(),at,1,p.getYRot());
            var l=p.level();int hits=0;
            for(Mob m:l.getEntitiesOfClass(Mob.class,p.getBoundingBox().inflate(5.0,2.2,5.0),x->x.isAlive()&&!p.isAlliedTo(x)&&x instanceof Enemy)){
                if(m.position().distanceToSqr(at)>25||!p.hasLineOfSight(m))continue;
                if(m.hurtServer(l,p.damageSources().playerAttack(p),11)){hits++;}
            }
            l.playSound(null,at.x,at.y,at.z,SoundEvents.DEEPSLATE_BREAK,SoundSource.PLAYERS,1.3f,.5f);say(p,"Gravefall  •  "+hits+" struck");
            return;
        }
        if(p.tickCount>s.diveEnd||!wearing){s.dive=false;return;}
        var v=p.getDeltaMovement();p.setDeltaMovement(v.x,Math.max(-1.28,Math.min(v.y,-.95)),v.z);p.syncVelocity=true;p.resetFallDistance();
        if(p.tickCount%2==0)p.level().sendParticles(ASH,p.getX(),p.getY()+.7,p.getZ(),4,.4,.3,.4,.06);
    }
    static void spawnDrain(ServerPlayer p,Mob target){
        var l=p.level();var origin=target.position().add(0,target.getBbHeight()*.55,0);
        var delta=p.position().add(0,1.0,0).subtract(origin);
        var e=ROOTS.create(l,EntitySpawnReason.TRIGGERED);if(e==null)return;
        e.kind(12);e.setPos(origin);e.setYRot((float)Math.toDegrees(Math.atan2(-delta.x,delta.z)));
        e.drain((float)Math.sqrt(delta.x*delta.x+delta.z*delta.z),(float)delta.y);l.addFreshEntity(e);
    }
    static void spawn(ServerLevel l,Vec3 at,int kind,float yaw){
        var e=ROOTS.create(l,EntitySpawnReason.TRIGGERED);
        if(e==null)return;e.kind(kind);e.setPos(at);e.setYRot(yaw);l.addFreshEntity(e);
    }
}






