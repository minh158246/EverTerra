package com.everterra.next.boss;

import com.everterra.next.EverTerraNext;
import com.everterra.next.worldgen.OlympusRegion;
import com.everterra.next.worldgen.OlympusTemples;
import com.everterra.next.worldgen.PlanetTerrainDensity;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.commands.Commands;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.*;
import java.util.*;

public final class OlympusBosses {
    public static EntityType<OlympusBossEntity> CHRONOS,CRONUS,LEGACY_CRONUS,CHAOS;
    public static Block CRONUS_ALTAR,CHAOS_ALTAR;
    public static Item OATH_SEAL,TIDE_SEAL,DAWN_SEAL,TITAN_WRIT,TITAN_WITNESS,VOID_GERM,ORIGIN_SIGIL,TITAN_ALLOY,CLOCKWORK_SHARD,ORIGIN_GLASS,COLLAPSED_STAR;
    private OlympusBosses(){}
    private static Identifier id(String s){return Identifier.fromNamespaceAndPath(EverTerraNext.MOD_ID,s);}
    private static EntityType<OlympusBossEntity> type(String name,float width,float height){
        var k=ResourceKey.create(Registries.ENTITY_TYPE,id(name));
        return Registry.register(BuiltInRegistries.ENTITY_TYPE,k,EntityType.Builder.of(OlympusBossEntity::new,MobCategory.MONSTER).sized(width,height).clientTrackingRange(14).updateInterval(1).fireImmune().build(k));
    }
    private static Item item(String name,Rarity rarity,int stack){var key=ResourceKey.create(Registries.ITEM,id(name));return Registry.register(BuiltInRegistries.ITEM,key,new Item(new Item.Properties().setId(key).rarity(rarity).stacksTo(stack)));}
    private static Block altar(String name,boolean chaos){
        var key=ResourceKey.create(Registries.BLOCK,id(name));var itemKey=ResourceKey.create(Registries.ITEM,id(name));
        Block b=Registry.register(BuiltInRegistries.BLOCK,key,new AltarBlock(chaos,BlockBehaviour.Properties.of().strength(-1f,3600000f).pushReaction(PushReaction.IMMOVEABLE).lightLevel(s->10).sound(SoundType.AMETHYST).setId(key)));
        Registry.register(BuiltInRegistries.ITEM,itemKey,new BlockItem(b,new Item.Properties().setId(itemKey).useBlockDescriptionPrefix()));return b;
    }
    static Holder<net.minecraft.world.effect.MobEffect> AGE_ERASURE,CHAOS_ENTROPY;
    static final Map<String,SoundEvent> CHAOS_SOUNDS=new HashMap<>();
    static final Map<String,SoundEvent> COLLAPSE_SOUNDS=new HashMap<>();
    public static void register(){
        AGE_ERASURE=Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT,id("age_erasure"),new net.minecraft.world.effect.MobEffect(net.minecraft.world.effect.MobEffectCategory.HARMFUL,0xc7a56b){});
        CHAOS_ENTROPY=Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT,id("chaos_entropy"),new net.minecraft.world.effect.MobEffect(net.minecraft.world.effect.MobEffectCategory.HARMFUL,0x7fbd74){}.addAttributeModifier(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR,id("chaos_entropy_armor"),-1.5,net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE));
        for(String cue:List.of("summon","tick","contract","impact","implode")){
            Identifier key=id("chronos.temporal_collapse."+cue);
            COLLAPSE_SOUNDS.put(cue,Registry.register(BuiltInRegistries.SOUND_EVENT,key,SoundEvent.createVariableRangeEvent(key)));
        }
        for(int i=0;i<8;i++)for(String cue:List.of("charge","impact")){
            String name=i+"."+cue;Identifier key=id("chaos.origin."+name);CHAOS_SOUNDS.put(name,Registry.register(BuiltInRegistries.SOUND_EVENT,key,SoundEvent.createVariableRangeEvent(key)));
        }
        BossEncounterSounds.register();
        FourfoldRite.register();
        ChronosRite.register();
        CHRONOS=type("chronos",2.8f,7.9f); CRONUS=CHRONOS; LEGACY_CRONUS=type("cronus",2.8f,7.9f);CHAOS=type("chaos",4.2f,11.8f);
        FabricDefaultAttributeRegistry.register(CHRONOS,OlympusBossEntity.attributes(false));FabricDefaultAttributeRegistry.register(LEGACY_CRONUS,OlympusBossEntity.attributes(false));FabricDefaultAttributeRegistry.register(CHAOS,OlympusBossEntity.attributes(true));
        CRONUS_ALTAR=altar("altar_of_succession",false);CHAOS_ALTAR=altar("altar_of_the_first_gap",true);
        OATH_SEAL=item("oath_seal",Rarity.RARE,16);TIDE_SEAL=item("tide_seal",Rarity.RARE,16);DAWN_SEAL=item("dawn_seal",Rarity.RARE,16);
        TITAN_WRIT=item("titan_writ",Rarity.EPIC,1);TITAN_WITNESS=item("titans_witness",Rarity.EPIC,1);
        VOID_GERM=item("void_germ",Rarity.EPIC,1);ORIGIN_SIGIL=item("origin_sigil",Rarity.EPIC,1);
        TITAN_ALLOY=item("titan_alloy",Rarity.RARE,64);CLOCKWORK_SHARD=item("clockwork_shard",Rarity.RARE,64);ORIGIN_GLASS=item("origin_glass",Rarity.EPIC,64);COLLAPSED_STAR=item("collapsed_star",Rarity.EPIC,64);
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.INGREDIENTS).register(out->{for(var i:List.of(OATH_SEAL,TIDE_SEAL,DAWN_SEAL,TITAN_WRIT,TITAN_WITNESS,VOID_GERM,ORIGIN_SIGIL,TITAN_ALLOY,CLOCKWORK_SHARD,ORIGIN_GLASS,COLLAPSED_STAR))out.accept(i);});
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS).register(out->{out.accept(CRONUS_ALTAR);out.accept(CHAOS_ALTAR);});
        ServerTickEvents.END_LEVEL_TICK.register(l->{if(l.getGameTime()%40==0){
            if(l==l.getServer().overworld()){var ledger=BossLedger.get(l);int now=clock(l);for(UUID uid:ledger.expired(now)){
                ledger.expire(uid);refund(ledger,uid);
                var p=l.getServer().getPlayerList().getPlayer(uid);if(p!=null)say(p,"Unloaded encounter expired. Your offering is preserved.");
            }}for(var p:l.players())deliver(l,p);
        }});
        commands();
    }
    public static BlockState altarAt(int kind,int x,int y,int z){
        // Preview84 dedicated arena markers; old worlds retain their previously generated altars.
        if(kind==5){BlockState b=FourfoldRite.blockAt(x,y,z);if(b!=null)return b;}
        if(kind==6){BlockState b=ChronosRite.blockAt(x,y,z);if(b!=null)return b;}
        if(kind==5&&x==0&&z==OlympusTemples.bossArenaAltarZ(kind)&&y==1&&CHAOS_ALTAR!=null)return CHAOS_ALTAR.defaultBlockState();
        if(kind==6&&x==0&&z==OlympusTemples.bossArenaAltarZ(kind)&&y==1&&CRONUS_ALTAR!=null)return CRONUS_ALTAR.defaultBlockState();
        return null;
    }
    private static OlympusRegion.Site exactSite(ServerLevel l,BlockPos pos,boolean chaos){
        if(!com.everterra.next.ModuleRuntime.world()) {
            // Standalone Mythology: a manually crafted altar in a loaded Overworld arena.
            if(!l.dimension().equals(Level.OVERWORLD)||!l.hasChunkAt(pos)||!l.getBlockState(pos).is(chaos?CHAOS_ALTAR:CRONUS_ALTAR))return null;
            int kind=chaos?5:6;return new OlympusRegion.Site(kind,pos.getX(),pos.getY()-1,pos.getZ(),OlympusTemples.bossArenaHalfWidth(kind),OlympusTemples.bossArenaHalfDepth(kind),0);
        }
        if(!PlanetTerrainDensity.usesOlympus(l.getChunkSource().getGenerator()))return null;
        int kind=chaos?5:6;for(var s:OlympusRegion.model(l).nearbySites(pos.getX(),pos.getZ(),64)){
            if(s.kind()!=kind||pos.getY()!=s.y()+1)continue;
            boolean primary=pos.getX()==s.x()&&pos.getZ()==s.z()+OlympusTemples.bossArenaAltarZ(kind);
            boolean vestibule=pos.getX()==s.x()&&pos.getZ()==s.z()+(chaos?43:39);
            boolean legacy=pos.getX()==s.x()+25&&pos.getZ()==s.z()+(chaos?21:27);
            if(primary)return s;
            if(vestibule||legacy){
                // A real central altar wins. Historic markers serve genuinely old generated worlds,
                // not a crafted bypass in a modern or mixed-generation temple. Never force a chunk.
                BlockPos center=new BlockPos(s.x(),s.y()+1,s.z()+OlympusTemples.bossArenaAltarZ(kind));
                if(!l.hasChunkAt(center))return null;
                BlockState at=l.getBlockState(center);
                if(!at.is(CRONUS_ALTAR)&&!at.is(CHAOS_ALTAR))return s;
            }
        }return null;
    }
    private static OlympusBossEntity nearest(ServerLevel l,Vec3 at,double radius){
        return l.getEntitiesOfClass(OlympusBossEntity.class,new AABB(at,at).inflate(radius),b->b.isAlive()).stream().min(Comparator.comparingDouble(b->b.position().distanceToSqr(at))).orElse(null);
    }
    private static boolean has(ServerPlayer p,Item i){return p.getInventory().contains(new ItemStack(i));}
    private static boolean consume(ServerPlayer p,Item i,int count){int found=0;for(int j=0;j<p.getInventory().getContainerSize();j++){var s=p.getInventory().getItem(j);if(s.is(i))found+=s.getCount();}if(found<count)return false;
        for(int j=0;j<p.getInventory().getContainerSize()&&count>0;j++){var s=p.getInventory().getItem(j);if(s.is(i)){int n=Math.min(count,s.getCount());s.shrink(n);count-=n;}}return true;}
    private static void say(ServerPlayer p,String s){p.sendOverlayMessage(Component.literal(s));}
    private static boolean safeSpawn(ServerLevel l,OlympusBossEntity b,Vec3 at){
        ChunkPos center=new ChunkPos(Math.floorDiv((int)Math.floor(at.x),16),Math.floorDiv((int)Math.floor(at.z),16));for(int dz=-1;dz<=1;dz++)for(int dx=-1;dx<=1;dx++)if(!l.hasChunkAt(new BlockPos((center.x()+dx)*16,BlockPos.containing(at).getY(),(center.z()+dz)*16)))return false;
        var p=BlockPos.containing(at);if(!l.getWorldBorder().isWithinBounds(p)||l.getBlockState(p.below()).isAir()||!l.getFluidState(p).isEmpty())return false;
        b.setPos(at);return l.noCollision(b,b.getBoundingBox());
    }
    static OlympusBossEntity spawn(ServerLevel l,ServerPlayer p,boolean chaos,Vec3 desired,boolean debug,boolean creativePreview,BlockPos ritual){
        if(nearest(l,desired,54)!=null)return null;
        // A pursued boss can now be far from the altar. Its home is still site-bound;
        // never allow a second real encounter in the same loaded temple.
        if((!debug||creativePreview)&&!l.getEntitiesOfClass(OlympusBossEntity.class,new AABB(desired,desired).inflate(260),b->b.isAlive()&&(!b.debug()||b.creativePreview())&&BossGeometry.distance(Vec3.atCenterOf(b.home()),desired)<54).isEmpty())return null;
        var boss=(chaos?CHAOS:CRONUS).create(l,EntitySpawnReason.TRIGGERED);if(boss==null)return null;
        Vec3 result=null;outer:for(int r:new int[]{0,3,5,8})for(int j=0;j<(r==0?1:8);j++)for(int dy:new int[]{0,1,-1,2,-2,3,-3,4,-4,5,-5}){
            double a=j*Math.PI/4;var at=new Vec3(Math.floor(desired.x+r*Math.cos(a))+.5,Math.floor(desired.y+dy),Math.floor(desired.z+r*Math.sin(a))+.5);
            if(safeSpawn(l,boss,at)){result=at;break outer;}
        }
        if(result==null)return null;
        boss.configure(BlockPos.containing(result),p.getUUID(),debug);boss.configureRitual(ritual);if(creativePreview)boss.markCreativePreview();
        Vec3 toward=BossGeometry.flat(p.position().subtract(result));float yaw=(float)Math.toDegrees(Math.atan2(-toward.x,toward.z));
        boss.setYRot(yaw);boss.setYHeadRot(yaw);boss.setYBodyRot(yaw);
        if(!l.addFreshEntity(boss))return null;
        BossEncounterSounds.life(l,Vec3.atCenterOf(ritual),chaos,"offering",.82f);
        return boss;
    }
    private static final class AltarBlock extends Block {
        private final boolean chaos;
        AltarBlock(boolean chaos,Properties props){super(props);this.chaos=chaos;}
        @Override protected float getDestroyProgress(BlockState state,Player player,net.minecraft.world.level.BlockGetter level,BlockPos pos){if(!player.isCreative())return 0;return super.getDestroyProgress(state,player,level,pos);}
        @Override protected InteractionResult useWithoutItem(BlockState state,Level level,BlockPos pos,Player player,BlockHitResult hit){
            if(level instanceof ServerLevel l&&player instanceof ServerPlayer p){
                if(exactSite(l,pos,chaos)==null){say(p,"This altar must occupy its original Olympus temple ritual marker.");return InteractionResult.FAIL;}
                deliver(l,p);
                if(chaos)return FourfoldRite.focus(l,p,pos);
                if(com.everterra.next.ModuleRuntime.world())return ChronosRite.focus(l,p,pos);
                if(p.isCreative()){
                    if(p.isShiftKeyDown()&&p.getMainHandItem().isEmpty()){
                        var preview=l.getEntitiesOfClass(OlympusBossEntity.class,new AABB(Vec3.atCenterOf(pos),Vec3.atCenterOf(pos)).inflate(260),b->b.isAlive()&&b.previewOwnedBy(p.getUUID())&&b.isChaos()==chaos&&b.ritualOrigin().distanceTo(Vec3.atBottomCenterOf(pos))<1.2).stream().findFirst().orElse(null);
                        if(preview!=null&&preview.dismissCreativePreview(p.getUUID())){say(p,"Creative practice encounter dismissed.");return InteractionResult.SUCCESS_SERVER;}
                    }
                    say(p,(chaos?"Offer Void Germ or Origin Sigil":"Offer Chronal Writ")+" to summon for practice in Creative. Sneak-use with an empty hand to dismiss your practice boss.");return InteractionResult.SUCCESS_SERVER;
                }
                if(chaos&&p.isShiftKeyDown()&&p.getMainHandItem().isEmpty()){
                    var ledger=BossLedger.get(l);UUID uid=p.getUUID();
                    boolean canRematch=ledger.number("won_chaos",uid)>0&&!has(p,ORIGIN_SIGIL);
                    boolean canGerm=ledger.number("germ",uid)>0&&!has(p,VOID_GERM);
                    if(canRematch||canGerm)return invoke(l,p,pos,null,canRematch,true);
                }
                say(p,chaos?"Altar of the First Gap: offer Void Germ or Origin Sigil. Lost a bound token? Sneak-use with empty main hand.":"Altar of Eternity: offer a Chronal Writ forged from the Athena, Poseidon and Apollo seals.");
            }return InteractionResult.SUCCESS;
        }
        @Override protected InteractionResult useItemOn(ItemStack stack,BlockState state,Level level,BlockPos pos,Player player,InteractionHand hand,BlockHitResult hit){
            if(chaos||com.everterra.next.ModuleRuntime.world()){if(level instanceof ServerLevel l&&player instanceof ServerPlayer p)return chaos?FourfoldRite.focus(l,p,pos):ChronosRite.focus(l,p,pos);return InteractionResult.SUCCESS;}
            if(!stack.is(chaos?VOID_GERM:TITAN_WRIT)&&!(chaos&&stack.is(ORIGIN_SIGIL)))return InteractionResult.TRY_WITH_EMPTY_HAND;
            if(!(level instanceof ServerLevel l)||!(player instanceof ServerPlayer p))return InteractionResult.SUCCESS;
            return invoke(l,p,pos,stack,chaos&&stack.is(ORIGIN_SIGIL),false);
        }
        private InteractionResult invoke(ServerLevel l,ServerPlayer p,BlockPos pos,ItemStack stack,boolean rematch,boolean boundOnly){
            if(chaos)return FourfoldRite.focus(l,p,pos);
            if(com.everterra.next.ModuleRuntime.world())return ChronosRite.focus(l,p,pos);
            if(p.position().distanceToSqr(Vec3.atCenterOf(pos))>49){say(p,"Stand near the altar.");return InteractionResult.FAIL;}
            var site=exactSite(l,pos,chaos);if(site==null){say(p,"The altar is outside its original Olympus temple marker.");return InteractionResult.FAIL;}
            if(p.isSpectator()){say(p,"Spectators cannot invoke this altar.");return InteractionResult.FAIL;}
            boolean practice=p.isCreative();
            var ledger=BossLedger.get(l);UUID uid=p.getUUID();
            if(!practice&&chaos&&(ledger.number("won_cronus",uid)==0||(!rematch&&ledger.number("germ",uid)==0)||(rematch&&ledger.number("won_chaos",uid)==0))){say(p,"This offering is not bound to a qualifying Chronos or Chaos victory.");return InteractionResult.FAIL;}
            if(ledger.number("active",uid)>0){say(p,"You already have an unresolved encounter. Return to that arena.");return InteractionResult.FAIL;}
            boolean legacy=pos.getX()==site.x()+25;
            boolean modern=pos.getX()==site.x()&&pos.getZ()==site.z()+OlympusTemples.bossArenaAltarZ(site.kind());
            Vec3 desired=legacy
                ?new Vec3(site.x()+(chaos?25:15)+.5,site.y()+1,site.z()+(chaos?13:25)+.5)
                :new Vec3(site.x()+.5,site.y()+1,site.z()+(modern?OlympusTemples.bossArenaSpawnZ(site.kind()):0)+.5);
            var boss=spawn(l,p,chaos,desired,practice,practice,pos);if(boss==null){say(p,"Arena occupied, unloaded, or obstructed. No offering consumed.");return InteractionResult.FAIL;}
            // Creative items are obtainable from their normal creative tab. No legitimate encounter
            // record, escrow or drops are earned; switching to Survival allows testing the AI.
            if(practice){say(p,boss.title()+" awakens. Creative practice (no rewards; offering retained).");return InteractionResult.SUCCESS_SERVER;}
            if(!ledger.open(uid,boss.getUUID(),clock(l))){boss.discard();return InteractionResult.FAIL;}
            if(chaos&&!rematch){
                ledger.write("germ",uid,0);ledger.write("pending_germ",uid,0);
                if(stack!=null)stack.shrink(1);
                ledger.write("escrow",uid,1);ledger.write("virtual_escrow",uid,boundOnly?1:0);
            }else{ledger.write("escrow",uid,0);ledger.write("virtual_escrow",uid,0);}
            say(p,boss.title()+" awakens. Stay in the arena.");return InteractionResult.SUCCESS_SERVER;
        }
    }
    static int clock(ServerLevel l){return (int)Math.min(Integer.MAX_VALUE,l.getServer().overworld().getGameTime());}
    static boolean valid(ServerLevel l,OlympusBossEntity b,UUID owner){return b.debug()||BossLedger.get(l).isOpen(owner,b.getUUID());}
    static void pulse(ServerLevel l,OlympusBossEntity b,UUID owner){if(!b.debug()&&owner!=null)BossLedger.get(l).heartbeat(owner,b.getUUID(),clock(l));}
    private static void refund(BossLedger d,UUID owner){FourfoldRite.refundEscrow(d,owner);if(d.number("escrow",owner)>0){d.write("germ",owner,1);if(d.number("virtual_escrow",owner)==0)d.add("pending_germ",owner,1);}d.write("escrow",owner,0);d.write("virtual_escrow",owner,0);}
    static void abandon(ServerLevel l,OlympusBossEntity b,UUID owner){
        if(b.debug()||owner==null)return;var ledger=BossLedger.get(l);
        if(!ledger.isOpen(owner,b.getUUID())||!ledger.settle(b.getUUID()))return;
        ledger.close(owner,b.getUUID());refund(ledger,owner);
        var p=l.getServer().getPlayerList().getPlayer(owner);if(p!=null){deliver(l,p);say(p,"Encounter reset. Your summoning rights are preserved.");}
    }
    static void victory(ServerLevel l,OlympusBossEntity boss,UUID owner,Map<UUID,Double> damage,DamageSource source){
        if(owner==null||boss.debug())return;var ledger=BossLedger.get(l);if(!ledger.isOpen(owner,boss.getUUID())||!ledger.settle(boss.getUUID()))return;
        ledger.close(owner,boss.getUUID());ledger.write("fourfold_escrow",owner,0);ledger.write("escrow",owner,0);ledger.write("virtual_escrow",owner,0);
        var qualified=new LinkedHashSet<UUID>();damage.forEach((u,d)->{if(d>=boss.effectiveMaxHealth()*.03)qualified.add(u);});
        if(damage.getOrDefault(owner,0.0)>0)qualified.add(owner);
        if(source.getEntity() instanceof ServerPlayer sp&&damage.getOrDefault(sp.getUUID(),0.0)>0)qualified.add(sp.getUUID());
        for(UUID uid:qualified){
            if(boss.isChaos()){
                if(ledger.number("won_cronus",uid)==0)continue;
                if(ledger.number("won_chaos",uid)==0)ledger.add("pending_sigil",uid,1);ledger.write("won_chaos",uid,1);ledger.add("origin_glass",uid,2+l.getRandom().nextInt(2));ledger.add("collapsed_star",uid,1);
            }else{
                if(ledger.number("won_cronus",uid)==0)ledger.add("pending_witness",uid,1);ledger.write("won_cronus",uid,1);ledger.add("titan_alloy",uid,2+l.getRandom().nextInt(3));ledger.add("clockwork_shard",uid,1);
                FourfoldRite.award(l,boss.position(),uid,3);
            }
            var player=l.getServer().getPlayerList().getPlayer(uid);
            if(player!=null){deliver(l,player);say(player,boss.title()+" defeated. "+(boss.isChaos()?"Origin Sigil unlocked.":"Crown of Eternity awarded for the Fourfold Rite."));}
        }
    }
    private static void claimCounter(BossLedger d,ServerPlayer p,String key,Item item){
        int n=d.number(key,p.getUUID());if(n<=0)return;ItemStack s=new ItemStack(item,Math.min(new ItemStack(item).getMaxStackSize(),n));int offered=s.getCount();p.getInventory().add(s);int got=offered-s.getCount();
        if(got>0)d.write(key,p.getUUID(),n-got);
    }
    private static void deliver(ServerLevel l,ServerPlayer p){
        if(p.isCreative()||p.isSpectator())return;BossLedger d=BossLedger.get(l);
        FourfoldRite.deliver(l,p);
        claimCounter(d,p,"pending_witness",TITAN_WITNESS);claimCounter(d,p,"pending_sigil",ORIGIN_SIGIL);claimCounter(d,p,"pending_germ",VOID_GERM);
        claimCounter(d,p,"titan_alloy",TITAN_ALLOY);claimCounter(d,p,"clockwork_shard",CLOCKWORK_SHARD);claimCounter(d,p,"origin_glass",ORIGIN_GLASS);claimCounter(d,p,"collapsed_star",COLLAPSED_STAR);
    }
    private static void commands(){
        CommandRegistrationCallback.EVENT.register((dispatcher,access,env)->{
            var root=Commands.literal("boss").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS));
            var test=Commands.literal("test");
            for(String name:new String[]{"chronos","chaos","cronus"}){boolean chaos=name.equals("chaos");test.then(Commands.literal(name).executes(ctx->{
                ServerPlayer p=ctx.getSource().getPlayerOrException();Vec3 desired=p.position().add(BossGeometry.flat(p.getLookAngle()).scale(10));
                var b=spawn(p.level(),p,chaos,desired,true,false,p.blockPosition());if(b==null){ctx.getSource().sendFailure(Component.literal("No safe loaded space for debug boss, or encounter already nearby."));return 0;}
                ctx.getSource().sendSuccess(()->Component.literal("Debug "+b.title()+" id="+b.getId()+" at "+b.blockPosition()),false);return b.getId();
            }));}
            root.then(test);
            root.then(Commands.literal("cast").then(Commands.argument("index",IntegerArgumentType.integer(0,23)).executes(ctx->{var p=ctx.getSource().getPlayerOrException();var b=nearest(p.level(),p.position(),80);int i=IntegerArgumentType.getInteger(ctx,"index");return b!=null&&b.debugCast(p,i)?1:0;})));
            root.then(Commands.literal("phase").then(Commands.argument("phase",IntegerArgumentType.integer(1,5)).executes(ctx->{var p=ctx.getSource().getPlayerOrException();var b=nearest(p.level(),p.position(),80);if(b==null||!b.debug())return 0;b.debugPhase(IntegerArgumentType.getInteger(ctx,"phase"));return 1;})));
            root.then(Commands.literal("status").executes(ctx->{var p=ctx.getSource().getPlayerOrException();var b=nearest(p.level(),p.position(),80);if(b==null)return 0;ctx.getSource().sendSuccess(()->Component.literal(b.title()+" HP="+b.effectiveHealth()+"/"+b.effectiveMaxHealth()+" Phase="+b.phase()+" Attack="+b.attackIndex()+" Tick="+b.attackTick()+" ConfirmedHits="+b.confirmedHits()+" Debug="+b.debug()),false);return 1;}));
            root.then(Commands.literal("reset").executes(ctx->{var p=ctx.getSource().getPlayerOrException();var b=nearest(p.level(),p.position(),80);if(b==null||!b.debug())return 0;b.debugReset();return 1;}));
            dispatcher.register(Commands.literal("everterra").then(root));
        });
    }
}


