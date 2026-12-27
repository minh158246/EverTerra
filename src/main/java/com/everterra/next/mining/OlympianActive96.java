package com.everterra.next.mining;
import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.*;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.stats.Stats;
import net.minecraft.world.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import java.util.*;
import java.util.function.Consumer;

/** Four Epic utility relics. All effect, eligibility and cooldown decisions
 * are performed server-side; no world edits, item changes, or target packets. */
public final class OlympianActive96 {
    public static final String[] IDS={"lyre_of_the_sun","thyrsian_chalice","pandoras_pithos","fatebound_spindle"};
    public static final Item[] ITEMS=new Item[4];
    public static final int[] COOLDOWNS={600,700,500,700};
    public static final int MARK_TICKS=300;
    private static final List<AttachmentType<Long>> READY=new ArrayList<>();
    private static final Map<ServerPlayer,Anchor> ANCHORS=new WeakHashMap<>();
    private static final Map<Mob,Confusion> CONFUSED=new WeakHashMap<>();
    private static final Map<String,SoundEvent> SOUNDS=new LinkedHashMap<>();
    private static final Map<String,Long> COUNTS=new HashMap<>();
    private static final String[] SOUND_IDS={"lyre.renewal","chalice.revelry","pithos.open","pithos.blessing","pithos.curse","spindle.mark","spindle.return","spindle.expire"};
    // Ordinary hostile species with no explosive / griefing attacks, no bosses,
    // summons, mod-controlled or owned mobs. Confusion never targets a player.
    private static final Set<String> HOSTILES=Set.of("zombie","husk","drowned","zombie_villager","skeleton","stray","bogged","spider","cave_spider","pillager","vindicator","silverfish","endermite","slime","magma_cube","piglin_brute","hoglin","zoglin","phantom","guardian","elder_guardian","shulker");
    private record Anchor(ServerLevel level,BlockPos pos,long expires){}
    private record Confusion(ServerLevel level,LivingEntity prior,Mob target,long expires){}
    private OlympianActive96(){}
    private static Identifier id(String p){return Identifier.fromNamespaceAndPath("everterra_next",p);}
    public static String eventId(String key){return "active96."+key;}
    public static List<String> soundIds(){return Arrays.stream(SOUND_IDS).map(OlympianActive96::eventId).toList();}
    public static long count(String key){return COUNTS.getOrDefault(key,0L);}
    public static void register(){
        for(int i=0;i<IDS.length;i++){
            var key=ResourceKey.create(Registries.ITEM,id(IDS[i]));
            ITEMS[i]=Registry.register(BuiltInRegistries.ITEM,key,new ActiveItem(new Item.Properties().setId(key).stacksTo(1).rarity(Rarity.EPIC),i));
            READY.add(AttachmentRegistry.createPersistent(id("active96_ready_"+i),Codec.LONG));
        }
        for(String key:SOUND_IDS){var name=id(eventId(key));SOUNDS.put(key,Registry.register(BuiltInRegistries.SOUND_EVENT,name,SoundEvent.createFixedRangeEvent(name,48)));}
        OlympianActive96Payload.register();
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(out->{for(Item item:ITEMS)out.accept(item);});
        ServerTickEvents.END_SERVER_TICK.register(OlympianActive96::tick);
    }
    private static void sound(ServerLevel l,Vec3 c,String key,float volume){
        SoundEvent event=SOUNDS.get(key);if(event!=null){l.playSound(null,c.x,c.y,c.z,event,SoundSource.PLAYERS,volume,1f);COUNTS.merge(key,1L,Long::sum);}
    }
    private static long now(ServerPlayer p){return p.level().getServer().overworld().getGameTime();}
    private static void message(ServerPlayer p,String text){p.sendOverlayMessage(Component.literal(text));}
    private static void gfx(ServerLevel l,ServerPlayer p,int style,Vec3 c,double r,int ticks){OlympianActive96Payload.send(l,p,style,c,(float)r,ticks);}
    private static boolean clear(ServerLevel l,ServerPlayer p,Vec3 a,Vec3 b){
        int n=Math.max(1,(int)Math.ceil(a.distanceTo(b)/2));
        for(int i=0;i<=n;i++)if(!l.hasChunkAt(BlockPos.containing(a.lerp(b,i/(double)n))))return false;
        var hit=l.clip(new ClipContext(a,b,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
        return hit.getType()!=HitResult.Type.BLOCK||hit.getLocation().distanceToSqr(b)<.05;
    }
    private static boolean friendly(ServerPlayer p,LivingEntity e){
        if(e==p)return true;
        if(e instanceof Player)return p.isAlliedTo(e)||e.isAlliedTo(p);
        if(e instanceof OwnableEntity o){
            var owner=o.getOwner();return owner==p||owner instanceof Player pl&&p.isAlliedTo(pl);
        }
        return p.isAlliedTo(e)||e.isAlliedTo(p);
    }
    private static boolean eligibleHostile(ServerPlayer p,Mob e){
        Identifier type=BuiltInRegistries.ENTITY_TYPE.getKey(e.getType());
        return e.isAlive()&&!e.isRemoved()&&!e.isSpectator()&&!(e instanceof OwnableEntity)&&!friendly(p,e)&&type.getNamespace().equals("minecraft")&&HOSTILES.contains(type.getPath());
    }
    private static void lyre(ServerPlayer p){
        ServerLevel l=p.level();Vec3 c=p.position();List<LivingEntity> nearby=l.getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(10),e->friendly(p,e)&&e.isAlive()&&!e.isSpectator()&&e.position().distanceToSqr(c)<=100&&clear(l,p,p.getEyePosition(),e.getEyePosition()));
        nearby=new ArrayList<>(nearby);if(!nearby.contains(p))nearby.add(p);
        int cleansed=0;
        for(LivingEntity e:nearby){
            e.heal(8);
            for(var effect:List.copyOf(e.getActiveEffects()))if(effect.getEffect().value().getCategory()==MobEffectCategory.HARMFUL){if(e.removeEffect(effect.getEffect()))cleansed++;}
            gfx(l,p,1,e.position(),.8,26);
        }
        gfx(l,p,0,c,10,44);sound(l,c,"lyre.renewal",1f);message(p,"Renewal: "+nearby.size()+" allies, "+cleansed+" ailments cleansed.");
    }
    private static void chalice(ServerPlayer p){
        ServerLevel l=p.level();Vec3 c=p.position();long end=now(p)+120;
        var hostiles=l.getEntitiesOfClass(Mob.class,p.getBoundingBox().inflate(10),e->eligibleHostile(p,e)&&e.position().distanceToSqr(c)<=100&&clear(l,p,p.getEyePosition(),e.getEyePosition())).stream().sorted(Comparator.comparingDouble(e->e.position().distanceToSqr(c))).limit(12).toList();
        int affected=0;
        for(Mob e:hostiles){
            Mob target=hostiles.stream().filter(q->q!=e&&q.position().distanceToSqr(e.position())<=64&&clear(l,p,e.getEyePosition(),q.getEyePosition())).min(Comparator.comparingDouble(q->q.position().distanceToSqr(e.position()))).orElse(null);
            if(target==null||CONFUSED.containsKey(e))continue;
            var status=new Confusion(l,e.getTarget(),target,end);CONFUSED.put(e,status);
            e.setTarget(target);
            // Slowness briefly conveys intoxication; normal AI retains attack behavior.
            e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,120,0,false,false));gfx(l,p,3,e.position(),.9,120);affected++;
        }
        gfx(l,p,2,c,10,46);sound(l,c,"chalice.revelry",1f);message(p,"Revelry: "+affected+" hostile minds disrupted.");
    }
    private static void effect(ServerPlayer p,Holder<MobEffect> e,int ticks,int level){p.addEffect(new MobEffectInstance(e,ticks,level,false,true));}
    private static void pithos(ServerPlayer p){
        ServerLevel l=p.level();Vec3 c=p.position();int roll=p.getRandom().nextInt(100);
        sound(l,c,"pithos.open",.65f);String result;
        if(roll<20){p.heal(8);effect(p,MobEffects.REGENERATION,120,1);result="Mercy: healing";}
        else if(roll<40){effect(p,MobEffects.RESISTANCE,240,1);result="Resolve: resistance";}
        else if(roll<55){effect(p,MobEffects.SPEED,300,1);effect(p,MobEffects.STRENGTH,200,0);result="Courage: speed and strength";}
        else if(roll<72){effect(p,MobEffects.POISON,100,1);result="Affliction: poison";}
        else if(roll<88){effect(p,MobEffects.WEAKNESS,180,1);effect(p,MobEffects.SLOWNESS,180,1);result="Despair: weakness and slowness";}
        else{effect(p,MobEffects.DARKNESS,120,0);effect(p,MobEffects.WITHER,80,0);result="Ruin: darkness and wither";}
        int style=roll<55?4:5;gfx(l,p,style,c,5,52);sound(l,c,roll<55?"pithos.blessing":"pithos.curse",.94f);message(p,result+" ("+(roll<55?"blessing":"curse")+")");
    }
    private static boolean safe(ServerLevel l,ServerPlayer p,BlockPos b){
        if(!l.isInWorldBounds(b)||!l.isInWorldBounds(b.above())||!l.isInWorldBounds(b.below())||!l.getWorldBorder().isWithinBounds(b)||l.getChunkSource().getChunkNow(b.getX()>>4,b.getZ()>>4)==null)return false;
        var f=l.getBlockState(b);var h=l.getBlockState(b.above());var floor=l.getBlockState(b.below());
        if(!f.isAir()||!h.isAir()||!f.getFluidState().isEmpty()||!h.getFluidState().isEmpty()||!floor.getFluidState().isEmpty()||floor.is(Blocks.MAGMA_BLOCK)||floor.is(Blocks.CACTUS)||floor.is(Blocks.CAMPFIRE)||floor.is(Blocks.SOUL_CAMPFIRE)||floor.is(Blocks.POINTED_DRIPSTONE)||floor.is(Blocks.POWDER_SNOW)||floor.is(Blocks.WITHER_ROSE)||!floor.isFaceSturdy(l,b.below(),Direction.UP))return false;
        double x=b.getX()+.5,z=b.getZ()+.5,y=b.getY();AABB box=new AABB(x-.31,y,z-.31,x+.31,y+1.86,z+.31);
        return l.getWorldBorder().isWithinBounds(box)&&l.noCollision(p,box);
    }
    private static boolean loadedPath(ServerLevel l,Vec3 a,Vec3 b){
        // Never ask the chunk provider for unloaded chunks. Explicitly bound
        // return distance; line may cross solid blocks but never unready chunks.
        if(a.distanceToSqr(b)>160*160)return false;
        for(int x=((int)Math.floor(Math.min(a.x,b.x)))>>4;x<=((int)Math.floor(Math.max(a.x,b.x))>>4);x++)for(int z=((int)Math.floor(Math.min(a.z,b.z)))>>4;z<=((int)Math.floor(Math.max(a.z,b.z))>>4);z++)if(l.getChunkSource().getChunkNow(x,z)==null)return false; int n=Math.max(1,(int)Math.ceil(a.distanceTo(b)/4));
        for(int i=0;i<=n;i++){BlockPos q=BlockPos.containing(a.lerp(b,i/(double)n));if(!l.isInWorldBounds(q)||!l.getWorldBorder().isWithinBounds(q)||l.getChunkSource().getChunkNow(q.getX()>>4,q.getZ()>>4)==null)return false;}
        return true;
    }
    private static boolean spindle(ServerPlayer p,ItemStack stack){
        ServerLevel l=p.level();long t=now(p);Anchor a=ANCHORS.get(p);
        if(a!=null&&t<a.expires&&a.level==l){
            Vec3 from=p.position(),to=Vec3.atBottomCenterOf(a.pos);
            if(p.isPassenger()||!safe(l,p,a.pos)||!loadedPath(l,from,to)){message(p,"Fate cannot return to that position safely.");return false;}
            if(!p.teleportTo(l,to.x,to.y,to.z,Set.of(),p.getYRot(),p.getXRot(),false)){message(p,"Fate could not return.");return false;}
            ANCHORS.remove(p);p.setDeltaMovement(Vec3.ZERO);p.resetFallDistance();gfx(l,p,7,from,2,24);gfx(l,p,7,to,2,24);gfx(l,p,9,to,1,1);
            sound(l,from,"spindle.return",.85f);sound(l,to,"spindle.return",.85f);
            long remaining=Math.max(1,p.getAttachedOrElse(READY.get(3),0L)-t);p.getCooldowns().addCooldown(stack,(int)remaining);
            message(p,"Fatebound return. Your health and inventory are unchanged.");return true;
        }
        if(a!=null)ANCHORS.remove(p);
        if(t<p.getAttachedOrElse(READY.get(3),0L)){message(p,"Spindle recharges in "+((p.getAttachedOrElse(READY.get(3),0L)-t+19)/20)+"s");return false;}
        BlockPos b=p.blockPosition();if(!p.onGround()||p.isPassenger()||!safe(l,p,b)){message(p,"Stand on a safe, solid surface to mark your fate.");return false;}
        ANCHORS.put(p,new Anchor(l,b.immutable(),t+MARK_TICKS));p.setAttached(READY.get(3),t+COOLDOWNS[3]);
        // Long-lived anchor refreshed visually by a separate message: no item,
        // health, position or cooldown rewinding is saved.
        gfx(l,p,6,Vec3.atBottomCenterOf(b),1.35,MARK_TICKS);sound(l,p.position(),"spindle.mark",1f);message(p,"Fate marked. Right-click to return within 15 seconds.");return true;
    }
    private static void tick(MinecraftServer server){
        long t=server.overworld().getGameTime();
        for(var it=ANCHORS.entrySet().iterator();it.hasNext();){
            var e=it.next();ServerPlayer p=e.getKey();Anchor a=e.getValue();
            if(p.isRemoved()||!p.isAlive()||p.level()!=a.level||t>=a.expires){
                if(!p.isRemoved()&&p.isAlive()){
                    if(p.level()==a.level){gfx(a.level,p,9,Vec3.atBottomCenterOf(a.pos),1,1);sound(a.level,Vec3.atBottomCenterOf(a.pos),"spindle.expire",.68f);}
                    int left=(int)Math.max(1,p.getAttachedOrElse(READY.get(3),0L)-t);p.getCooldowns().addCooldown(ITEMS[3].getDefaultInstance(),left);message(p,"Fate mark expired.");
                }it.remove();
            }
        }
        for(var it=CONFUSED.entrySet().iterator();it.hasNext();){
            var e=it.next();Mob mob=e.getKey();Confusion c=e.getValue();
            boolean active=t<c.expires&&mob.isAlive()&&!mob.isRemoved()&&mob.level()==c.level&&c.target.isAlive()&&!c.target.isRemoved()&&c.target.level()==c.level&&mob.position().distanceToSqr(c.target.position())<=100;
            if(active){if(t%4==0&&mob.getTarget()!=c.target)mob.setTarget(c.target);}
            else{if(mob.isAlive()&&mob.getTarget()==c.target)mob.setTarget(c.prior!=null&&c.prior.isAlive()&&c.prior.level()==mob.level()?c.prior:null);it.remove();}
        }
    }
    private static final class ActiveItem extends Item{
        private final int kind;
        ActiveItem(Properties p,int kind){super(p);this.kind=kind;}
        @Override public Component getName(ItemStack s){return super.getName(s).copy().withStyle(ChatFormatting.LIGHT_PURPLE);}
        @Override public InteractionResult use(Level level,Player player,InteractionHand hand){
            ItemStack s=player.getItemInHand(hand);
            if(level.isClientSide())return InteractionResult.SUCCESS;
            if(!(player instanceof ServerPlayer p)||!p.isAlive()||p.isSpectator())return InteractionResult.FAIL;
            if(kind==3){if(!spindle(p,s))return InteractionResult.FAIL;p.awardStat(Stats.ITEM_USED.get(this));return InteractionResult.CONSUME;}
            long t=now(p),remaining=p.getAttachedOrElse(READY.get(kind),0L)-t;
            if(remaining>0){message(p,"Relic recharges in "+((remaining+19)/20)+"s");return InteractionResult.FAIL;}
            switch(kind){case 0->lyre(p);case 1->chalice(p);case 2->pithos(p);default->{return InteractionResult.FAIL;}}
            p.setAttached(READY.get(kind),t+COOLDOWNS[kind]);p.getCooldowns().addCooldown(s,COOLDOWNS[kind]);p.awardStat(Stats.ITEM_USED.get(this));return InteractionResult.CONSUME;
        }
        @Override public void appendHoverText(ItemStack stack,TooltipContext c,TooltipDisplay d,Consumer<Component> out,TooltipFlag f){
            out.accept(Component.literal("EPIC — Active Relic").withStyle(ChatFormatting.LIGHT_PURPLE));
            String desc=switch(kind){case 0->"Right-click: heal 4 hearts and cleanse harmful effects for self and allies within 10 blocks.";case 1->"Right-click: confound eligible untamed hostile mobs for 6 seconds. No players, pets or bosses.";case 2->"Right-click: open for a random blessing (55%) or curse (45%).";default->"Right-click on safe ground to mark; right-click again within 15s to return in the same dimension.";};
            out.accept(Component.literal(desc).withStyle(ChatFormatting.GRAY));out.accept(Component.literal("Cooldown: "+COOLDOWNS[kind]/20+" seconds"+(kind==3?" from mark":"")).withStyle(ChatFormatting.AQUA));
        }
    }
}
