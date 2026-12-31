package com.everterra.next.c9;

import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.block.entity.*;
import java.util.Arrays;

/** Server-authoritative, exact generated positions only. Normal skystone
 * anywhere else behaves normally. Expedition puzzles never gate the nine realms. */
final class C9ExpeditionInteraction {
    static void register(){
        UseBlockCallback.EVENT.register((player,l,hand,hit)->{
            if(!(player instanceof ServerPlayer p)||hand!=InteractionHand.MAIN_HAND||p.isSpectator())return InteractionResult.PASS;
            var pos=hit.getBlockPos();var w=C9World.of(p.level());if(w==null)return InteractionResult.PASS;
            int id=w.layout.realm(pos.getY());
            if(id<0||id>9||!l.getBlockState(pos).is(C9Materials.SKY[id]))return InteractionResult.PASS;
            return activate(w,p,pos,id)?InteractionResult.SUCCESS:InteractionResult.PASS;
        });
    }
    static boolean activate(C9World w,ServerPlayer p,BlockPos pos,int id){
        if(!p.isAlive()||p.distanceToSqr(Vec3.atCenterOf(pos))>36)return false;
        for(var s:w.expeditions){
            if(s.realm()!=id||pos.getY()!=s.top()+C9DungeonPlan.FLOOR+1)continue;
            int u=s.u(pos.getX()-w.tree.x()),v=s.v(pos.getZ()-w.tree.z());
            int station=s.plan().stationAt(u,v);var a=s.plan().altar();boolean altar=u==a.u()&&v==a.v();
            if(station<0&&!altar)continue;
            if(p.isCreative()){say(p,"Survival expedition; creative preview only.");return true;}
            if((w.state.unlocked(p.getUUID())&(1<<id))==0){say(p,"This realm is not unlocked.");return true;}
            var task=C9ExpeditionChallenge.task(id,s.seed());
            String key="p14422:expedition:"+id+":"+p.getUUID();
            int state=w.state.get(key,0),start=w.state.get(key+":time",0);
            if(state==C9ExpeditionChallenge.CLAIMED){say(p,"Expedition already claimed.");return true;}
            if(altar){
                if(!task.complete(state)){
                    p.sendSystemMessage(Component.literal(task.profile().title()+": "+task.instructions()+" Progress "+task.status(state)+"."));
                    return true;
                }
                var item=BuiltInRegistries.ITEM.getValue(Identifier.parse(task.profile().reward()));
                if(item==null||item==Items.AIR){say(p,"Expedition reward unavailable.");return true;}
                // Preflight every main inventory slot before inserting the complete reward.
                // This is one server-thread transaction; a full inventory cannot partially claim.
                var reward=new ItemStack(item,task.profile().rewardCount());int space=0;
                for(var slot:p.getInventory().getNonEquipmentItems()){
                    if(slot.isEmpty())space+=reward.getMaxStackSize();
                    else if(ItemStack.isSameItemSameComponents(slot,reward))space+=Math.max(0,slot.getMaxStackSize()-slot.getCount());
                }
                if(space<reward.getCount()){say(p,"Make room for all expedition rewards.");return true;}
                int count=reward.getCount();
                if(!p.getInventory().add(reward)||!reward.isEmpty())throw new IllegalStateException("Expedition reward capacity changed");
                w.state.put(key,C9ExpeditionChallenge.CLAIMED);
                p.level().playSound(null,pos,SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.PLAYERS,1,.8f);
                say(p,task.profile().title()+" completed · "+count+" reward item(s).");
                return true;
            }
            int tick=(int)p.level().getGameTime()&C9ExpeditionChallenge.TICK_MASK;
            var result=C9ExpeditionChallenge.activate(task,state,start,station,p.isShiftKeyDown(),tick);
            w.state.put(key,result.state());w.state.put(key+":time",result.start());
            String name=task.profile().station()[station];
            switch(result.code()){
                case "ready"->{say(p,"All marks active. Return to the altar.");p.level().playSound(null,pos,SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.PLAYERS,.8f,1.2f);}
                case "accepted"->{int remaining=task.profile().limitTicks()>0?Math.max(0,(task.profile().limitTicks()-C9ExpeditionChallenge.elapsed(tick,result.start())+19)/20):-1;
                    say(p,name+" · "+task.status(result.state())+(remaining>=0?" · "+remaining+"s":""));p.level().playSound(null,pos,SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.PLAYERS,.55f,1);}
                case "repeat"->say(p,name+" already active.");
                case "crouch"->say(p,"Sneak and right-click "+name+".");
                case "expired"->say(p,"Valve window expired. Restart at the first station.");
                case "wrong"->say(p,"Wrong mark; route reset. Read the altar.");
                default->say(p,"Expedition already claimed.");
            }
            return true;
        }
        return false;
    }
    private static void say(ServerPlayer p,String msg){p.sendOverlayMessage(Component.literal(msg));}
    /** Native sign metadata generated only on the initial column write. */
    static void label(SignBlockEntity sign,C9ExpeditionChallenge.Task task,int station){
        var lines=Arrays.stream(C9ExpeditionChallenge.sign(task,station)).map(x->(Component)Component.literal(x)).toList();
        var text=new SignText(lines,lines,DyeColor.WHITE,true);
        // ProtoChunk block entities do not have a Level. setText() sends block
        // updates and crashes in that state, so load the native serialized data.
        var reporter=new net.minecraft.util.ProblemReporter.Collector();
        var registries=net.minecraft.core.RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        var out=net.minecraft.world.level.storage.TagValueOutput.createWithContext(reporter,registries);
        out.store("front_text",SignText.CODEC,text);out.store("back_text",SignText.CODEC,text);out.putBoolean("is_waxed",true);
        sign.loadCustomOnly(net.minecraft.world.level.storage.TagValueInput.create(reporter,registries,out.buildResult()));
        if(!reporter.isEmpty())throw new IllegalStateException(reporter.getReport());
        sign.setChanged();
    }
}
