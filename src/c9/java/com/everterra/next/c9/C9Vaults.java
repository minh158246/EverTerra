package com.everterra.next.c9;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.*;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.Vec3;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import java.util.*;

/** Bounded one-guardian trial at a physical Root Vault. Victory and one-time claim survive restart. */
public final class C9Vaults {
    private static final String TAG="everterra_c9_root_guardian";
    record Trial(UUID owner,BlockPos vault,int realm,long expiry,Mob guardian){}
    static final Map<UUID,Trial> fights=new HashMap<>();
    private static final Map<UUID,UUID> owners=new HashMap<>();
    static String key(UUID p,BlockPos vault){return "vault:"+p+":"+vault.getX()+":"+vault.getY()+":"+vault.getZ();}
    static void say(ServerPlayer p,String s){p.sendOverlayMessage(Component.literal(s));}
    static void cancel(UUID owner){
        UUID mob=owners.remove(owner);if(mob==null)return;
        var trial=fights.remove(mob);if(trial!=null&&!trial.guardian().isRemoved())trial.guardian().discard();
    }
    public static void register(){
        ServerLivingEntityEvents.AFTER_DEATH.register((e,source)->{
            Trial t=fights.remove(e.getUUID());if(t==null)return;
            owners.remove(t.owner());
            if(!(e.level() instanceof ServerLevel l))return;
            var w=C9World.of(l);var p=l.players().stream().filter(user->user.getUUID().equals(t.owner())).findFirst().orElse(null);
            if(w==null||p==null||p.level()!=l||!p.isAlive()||p.distanceToSqr(Vec3.atCenterOf(t.vault()))>32*32)return;
            if(source.getEntity()==null||!source.getEntity().getUUID().equals(t.owner()))return; // no environmental/fall damage cheese.
            w.state.put(key(t.owner(),t.vault()),1);
            say(p,"Root guardian defeated. Claim the World Root Fragment at the vault.");
        });
        ServerEntityEvents.ENTITY_LOAD.register((e,l)->{
            if(e.entityTags().contains(TAG)&&!fights.containsKey(e.getUUID()))e.discard();
        });
        ServerPlayConnectionEvents.DISCONNECT.register((h,s)->cancel(h.player.getUUID()));
        ServerLifecycleEvents.SERVER_STOPPING.register(s->{for(UUID p:List.copyOf(owners.keySet()))cancel(p);});
        ServerTickEvents.END_LEVEL_TICK.register(l->{
            if(fights.isEmpty())return;
            for(Trial t:List.copyOf(fights.values())){
                if(t.guardian().level()!=l)continue;
                var p=l.players().stream().filter(user->user.getUUID().equals(t.owner())).findFirst().orElse(null);
                if(p==null||p.level()!=l||!p.isAlive()||l.getGameTime()>t.expiry()||
                   p.distanceToSqr(Vec3.atCenterOf(t.vault()))>48*48||
                   t.guardian().distanceToSqr(Vec3.atCenterOf(t.vault()))>32*32||t.guardian().isRemoved())
                    cancel(t.owner());
            }
        });
    }
    static void interact(ServerPlayer p,BlockPos pos){
        var l=p.level();var w=C9World.of(l);
        if(w==null||!l.getBlockState(pos).is(C9.VAULT)||p.isSpectator()||!p.isAlive()||
            p.distanceToSqr(Vec3.atCenterOf(pos))>6*6)return;
        int id=w.layout.realm(pos.getY());
        if(id<0||!p.isCreative()&&(w.state.unlocked(p.getUUID())&(1<<id))==0)return;
        String key=key(p.getUUID(),pos);int status=w.state.get(key,0);
        if(status==2){say(p,"Root Vault already claimed.");return;}
        if(status==1){
            if(!p.getInventory().add(new ItemStack(C9.FRAGMENT))){say(p,"Make room in your inventory.");return;}
            C9Progression.reward(p,id);
            w.state.put(key,2);w.state.put("clues:"+p.getUUID(),w.state.fragments(p.getUUID())+1);
            w.state.put("vitality",Math.min(100,w.state.get("vitality",60)+2));w.state.put("sap:"+id,Math.min(100,w.state.get("sap:"+id,35)+8));
            l.playSound(null,pos,SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.PLAYERS,1,.7f);
            say(p,"World Root Fragment claimed.");return;
        }
        if(owners.containsKey(p.getUUID())||fights.size()>=8){say(p,"A root trial is already active.");return;}
        if(fights.values().stream().anyMatch(t->t.vault().distSqr(pos)<25*25)){say(p,"This vault is occupied.");return;}
        if(l.getDifficulty()==net.minecraft.world.Difficulty.PEACEFUL){say(p,"Root trials require a hostile difficulty.");return;}
        String typeId=switch(id){
            case 0->"wither_skeleton";case 1->"wither_skeleton";case 2->"husk";
            case 3->"shulker";case 4->"stray";case 5->"drowned";
            case 6,8,9->"vindicator";default->"pillager";};
        EntityType<?> type=net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getValue(net.minecraft.resources.Identifier.parse("minecraft:"+typeId));
        if(type==null)return;
        Entity e=type.create(l,EntitySpawnReason.TRIGGERED);
        if(!(e instanceof Mob mob))return;
        boolean placed=false;
        for(BlockPos a:List.of(pos.east(3),pos.west(3),pos.north(3),pos.south(3))){
            if(!l.hasChunkAt(a)||!l.getBlockState(a.below()).isSolidRender()||!l.getBlockState(a).isAir()||!l.getBlockState(a.above()).isAir())continue;
            mob.snapTo(Vec3.atBottomCenterOf(a));if(l.noCollision(mob,mob.getBoundingBox())){placed=true;break;}
        }
        if(!placed){say(p,"Root chamber obstructed.");return;}
        var hp=mob.getAttribute(Attributes.MAX_HEALTH);if(hp!=null)hp.setBaseValue(28+id*6);
        mob.setHealth(mob.getMaxHealth());
        var atk=mob.getAttribute(Attributes.ATTACK_DAMAGE);if(atk!=null)atk.setBaseValue(4+id*.6);
        mob.addTag(TAG);mob.setGlowingTag(true);mob.setPersistenceRequired();
        mob.setCustomName(Component.literal("Root Guardian · "+w.layout.layer(id).displayName()));
        mob.setTarget(p);
        UUID g=mob.getUUID();fights.put(g,new Trial(p.getUUID(),pos.immutable(),id,l.getGameTime()+20*180,mob));owners.put(p.getUUID(),g);
        if(!l.addFreshEntity(mob)){cancel(p.getUUID());say(p,"Root guardian failed to awaken.");return;}
        l.playSound(null,pos,SoundEvents.BEACON_ACTIVATE,SoundSource.PLAYERS,1,.55f);
        say(p,"Root Guardian awakened.");
    }
}