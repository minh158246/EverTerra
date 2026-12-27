package com.everterra.next.mining;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.resources.Identifier;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import java.util.*;

/** The two reforged Legendary weapons have independent persistent skill cooldowns.
 * A single authoritative manifestation owns delayed work. Switching weapon, leaving
 * the dimension, dying or disconnecting cancels its effects and scheduled damage. */
public final class LegendaryReforged94 {
    private LegendaryReforged94(){}
    public static final String[][] NAMES={ZeusReforged94.NAMES,HadesReforged94.NAMES};
    public static final int[][] DURATION={ZeusReforged94.DURATION,HadesReforged94.DURATION};
    public static final int[][] RELEASE={ZeusReforged94.RELEASE,HadesReforged94.RELEASE};
    public static final int[][] COOLDOWN={ZeusReforged94.COOLDOWN,HadesReforged94.COOLDOWN};
    private static final List<List<AttachmentType<Long>>> READY=new ArrayList<>();
    private record Cast(ServerLevel level, ItemStack item,int slot,int kind,int mode,long expires,Vec3 origin){}
    private static final Map<ServerPlayer,Cast> CASTS=new WeakHashMap<>();
    public static boolean handles(int kind){return kind==2||kind==4;}
    private static int row(int kind){return kind==2?0:1;}
    public static String name(int kind,int mode){return NAMES[row(kind)][mode];}
    public static int cooldown(int kind,int mode){return COOLDOWN[row(kind)][mode];}
    private static long now(ServerPlayer p){return p.level().getServer().overworld().getGameTime();}
    public static void register(){
        for(int k=0;k<2;k++){List<AttachmentType<Long>> row=new ArrayList<>();
            for(int m=0;m<5;m++)row.add(AttachmentRegistry.createPersistent(Identifier.fromNamespaceAndPath("everterra_next","legendary94_ready_"+k+"_"+m),Codec.LONG));
            READY.add(List.copyOf(row));
        }
        ZeusReforged94Sounds.register();HadesReforged94Sounds.register();
        ServerTickEvents.END_SERVER_TICK.register(LegendaryReforged94::tick);
    }
    public static boolean active(ServerPlayer p,int kind,int mode){
        Cast c=CASTS.get(p);
        return c!=null&&c.kind==kind&&c.mode==mode&&p.isAlive()&&!p.isRemoved()&&!p.isSpectator()
            &&p.level()==c.level&&p.getInventory().getSelectedSlot()==c.slot&&p.getMainHandItem()==c.item
            &&!c.item.isEmpty()&&now(p)<c.expires;
    }
    public static boolean busy(ServerPlayer p){Cast c=CASTS.get(p);return c!=null&&active(p,c.kind,c.mode);}
    public static boolean cast(ServerPlayer p,int mode){
        ItemStack stack=p.getMainHandItem();int kind=OlympianWeapons.kind(stack);
        if(!handles(kind)||mode<0||mode>=5||!p.isAlive()||p.isSpectator())return false;
        Cast prev=CASTS.get(p);
        if(prev!=null){if(active(p,prev.kind,prev.mode))return false;finish(p,prev);}
        int row=row(kind);long tick=now(p);var timer=READY.get(row).get(mode);
        long remaining=p.getAttachedOrElse(timer,0L)-tick;
        if(remaining>0){p.sendOverlayMessage(Component.literal(name(kind,mode)+" recharges in "+((remaining+19)/20)+"s"));return false;}
        Cast c=new Cast(p.level(),stack,p.getInventory().getSelectedSlot(),kind,mode,tick+DURATION[row][mode],p.position());
        CASTS.put(p,c);
        boolean accepted;
        try{accepted=kind==2?ZeusReforged94.cast(c.level,p,stack,mode):HadesReforged94.cast(c.level,p,stack,mode);}
        catch(RuntimeException exception){finish(p,c);throw exception;}
        if(!accepted){finish(p,c);return false;}
        p.setAttached(timer,tick+COOLDOWN[row][mode]);
        if(!p.isCreative())stack.hurtAndBreak(1,p,InteractionHand.MAIN_HAND);
        p.awardStat(Stats.ITEM_USED.get(stack.getItem()));
        OlympianCastPosePayload.send(p,kind,mode,DURATION[row][mode],RELEASE[row][mode]);
        p.sendOverlayMessage(Component.literal(name(kind,mode)));
        sync(p,kind,tick);
        return true;
    }
    public static void schedule(ServerLevel l,ServerPlayer p,int kind,int mode,int delay,Runnable action){
        Cast c=CASTS.get(p);
        if(c==null||c.level!=l||c.kind!=kind||c.mode!=mode)return;
        OlympianAbilities.schedule(l,delay,()->{if(CASTS.get(p)==c&&active(p,kind,mode))action.run();});
    }
    private static void finish(ServerPlayer p,Cast c){
        if(CASTS.get(p)!=c)return;
        CASTS.remove(p);
        // A normal completion may leave a brief harmless afterimage. Interrupted
        // casts explicitly remove only this caster's new effects.
        if(!p.isAlive()||p.isRemoved()||p.level()!=c.level||now(p)<c.expires)
            OlympianSpellVisualPayload.send(c.level,p,c.kind,96,c.origin,new Vec3(0,1,0),.25f,1);
    }
    private static void sync(ServerPlayer p,int kind,long tick){
        if(!ServerPlayNetworking.canSend(p,DivineAscendantSystem.Meter.TYPE))return;
        int row=row(kind);int[] cd=new int[5];
        for(int i=0;i<5;i++)cd[i]=(int)Math.clamp(p.getAttachedOrElse(READY.get(row).get(i),0L)-tick,0,COOLDOWN[row][i]);
        Cast c=CASTS.get(p);boolean a=c!=null&&c.kind==kind&&active(p,kind,c.mode);
        ServerPlayNetworking.send(p,new DivineAscendantSystem.Meter(kind,0,cd,a?c.mode:-1,a?(int)Math.max(0,c.expires-tick):0));
    }
    private static void tick(MinecraftServer server){
        Set<ServerPlayer> live=new HashSet<>(server.getPlayerList().getPlayers());
        for(var e:new ArrayList<>(CASTS.entrySet()))if(!live.contains(e.getKey())||!active(e.getKey(),e.getValue().kind,e.getValue().mode))finish(e.getKey(),e.getValue());
        for(ServerPlayer p:live){int k=OlympianWeapons.kind(p.getMainHandItem());long t=now(p);if(handles(k)&&p.isAlive()&&!p.isSpectator()&&t%5==0)sync(p,k,t);}
    }
}
