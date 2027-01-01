package com.everterra.next.c9;

import java.util.*;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.Commands;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

/** Restricted crossing to the extra Primordial Void above Layer 9; it is NOT another unlockable layer. */
public final class C9ChaosTravel {
    private record Pending(BlockPos destination,long deadline,boolean admin){}
    private static final Map<UUID,Pending> PENDING=new HashMap<>();
    static String key(UUID u){return "chaosVisitV1:"+u;}
    public static boolean allowed(C9World w,UUID uid,double x,double y,double z){
        return w.mythic.enabled&&w.state.get(key(uid),0)==1&&w.mythic.inChaos(x,y,z);
    }
    static void clear(){PENDING.clear();}
    static void disconnect(UUID u){PENDING.remove(u);}
    static void reset(C9World w,UUID u){w.state.put(key(u),0);PENDING.remove(u);}
    private static boolean crown(C9World w,ServerPlayer p){
        UUID u=p.getUUID();
        return w.nodeAt(p.blockPosition())==9&&w.state.last(u)==9&&(w.state.unlocked(u)&(1<<9))!=0;
    }
    private static boolean admin(ServerPlayer p){return p.isCreative()||p.isSpectator();}
    private static void say(ServerPlayer p,String message){p.sendSystemMessage(Component.literal(message));}
    private static void request(ServerLevel l,BlockPos dest){l.getChunkSource().addTicketWithRadius(TicketType.ENDER_PEARL,new net.minecraft.world.level.ChunkPos(dest.getX()>>4,dest.getZ()>>4),1);}
    private static boolean teleport(C9World w,ServerPlayer p,BlockPos dest,boolean chaos,int realm){
        var l=p.level();
        if(!l.hasChunkAt(dest)||!l.getWorldBorder().isWithinBounds(dest)||!p.isAlive()||p.isPassenger()||p.isVehicle())return false;
        if(!l.getBlockState(dest.below()).isSolid()||!l.getBlockState(dest).isAir()||!l.getBlockState(dest.above()).isAir()||
            !l.noCollision(null,new AABB(dest).expandTowards(0,1,0)))return false;
        UUID uid=p.getUUID(); C9Travel.moving.add(uid);
        try{
            if(!p.teleportTo(l,dest.getX()+.5,dest.getY(),dest.getZ()+.5,Set.of(),180f,0f,false))return false;
            w.state.put("last:"+uid,realm);
            w.state.put(key(uid),chaos?1:0);
            p.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);p.resetFallDistance();
            C9View.send(w,p,0);return true;
        }finally{C9Travel.moving.remove(uid);}
    }
    public static int enter(ServerPlayer p){
        var w=C9World.of(p.level());if(w==null||!w.mythic.enabled)return 0;
        var s=w.mythic.named("chaos");if(s==null){say(p,"The vertical offset leaves no space above the Crown.");return 0;}
        if(!admin(p)&&!crown(w,p)){say(p,"Reach the Crown Yggdrasil node first.");return 0;}
        if(!p.isAlive()||p.isPassenger()||p.isVehicle()||C9Travel.rides.containsKey(p.getUUID()))return 0;
        if(allowed(w,p.getUUID(),p.getX(),p.getY(),p.getZ()))return 1;
        var dest=w.mythic.worldPos(s).offset(0,1,72);
        if(p.level().hasChunkAt(dest)&&teleport(w,p,dest,true,9)){say(p,"Primordial Void");return 1;}
        PENDING.put(p.getUUID(),new Pending(dest,p.level().getGameTime()+1200,admin(p)));
        request(p.level(),dest);say(p,"The roots are opening a path beyond the Crown...");return 1;
    }
    public static int leave(ServerPlayer p){
        var w=C9World.of(p.level());if(w==null||!w.mythic.enabled||!allowed(w,p.getUUID(),p.getX(),p.getY(),p.getZ()))return 0;
        reset(w,p.getUUID());w.state.put("last:"+p.getUUID(),9);
        C9Travel.rescue(p,w);return 1;
    }
    /** Called inside native C9Travel.tick before ordinary realm validation. */
    static boolean tick(C9World w,ServerPlayer p,long t){
        if(!w.mythic.enabled)return false;
        var uid=p.getUUID();var pending=PENDING.get(uid);
        if(pending!=null){
            if(t>pending.deadline||(!admin(p)&&!crown(w,p))||p.isPassenger()||p.isVehicle()){
                PENDING.remove(uid);say(p,"The Primordial passage closed.");
            }else if(p.level().hasChunkAt(pending.destination)){
                PENDING.remove(uid);
                if(teleport(w,p,pending.destination,true,9)){say(p,"Primordial Void");return true;}
                say(p,"The Primordial landing is obstructed.");
            }else if(t%20==0)request(p.level(),pending.destination);
        }
        if(allowed(w,uid,p.getX(),p.getY(),p.getZ()))return true;
        if(w.state.get(key(uid),0)==1){
            reset(w,uid); w.state.put("last:"+uid,9);
            if(!admin(p)){C9Travel.rescue(p,w);return true;}
        }
        return false;
    }
    private static int locate(CommandSourceStack c,String id){
        var w=C9World.of(c.getLevel());if(w==null||!w.mythic.enabled){c.sendFailure(Component.literal("Create a fresh mythic-layout C9 world."));return 0;}
        if(id.equals("nidhogg")){c.sendSuccess(()->Component.literal("Nidhogg: Nether Root Abyss add-on, use /nidhogg locate."),false);return 1;}
        var pos=w.mythic.bossPos(id);if(pos==null){c.sendFailure(Component.literal("Unknown landmark."));return 0;}
        var s=w.mythic.named(id);String realm=id.equals("chaos")?"Primordial Void (above Crown)":id.equals("hades")?"Underworld":id.equals("zeus")?"Olympus":w.layout.layer(s.realm()).displayName();
        c.sendSuccess(()->Component.literal(id+" | "+realm+" | "+pos.toShortString()),false);return 1;
    }
    private static int visit(CommandSourceStack c,String id)throws com.mojang.brigadier.exceptions.CommandSyntaxException{
        var p=c.getPlayerOrException();var w=C9World.of(p.level());if(w==null||!w.mythic.enabled||!admin(p))return 0;
        if(id.equals("chaos"))return enter(p);
        var pos=w.mythic.bossPos(id);if(pos==null)return 0;
        var s=w.mythic.named(id);int realm=id.equals("hades")?1:id.equals("zeus")?6:s.realm();
        // Administrator camera, not a Survival access shortcut.
        p.level().getChunkAt(pos);
        reset(w,p.getUUID());
        return p.teleportTo(p.level(),pos.getX()+.5,pos.getY()+10,pos.getZ()+.5,Set.of(),180f,20f,false)?1:0;
    }
    static void register(){
        CommandRegistrationCallback.EVENT.register((d,ctx,env)->{
            var root=Commands.literal("c9");
            var boss=Commands.literal("boss");
            for(String id:List.of("hades","zeus","poseidon","chronos","chaos","nidhogg"))boss.then(Commands.literal(id).executes(c->locate(c.getSource(),id)));
            root.then(boss);
            var monument=Commands.literal("monument");
            var visit=Commands.literal("mythicvisit").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS));
            for(String id:List.of("hades","zeus","poseidon","chronos","chaos","pantheon","athena","poseidon_oracle","apollo","hera",
                    "penglai_palace","fangzhang_skywatch","yingzhou_moon_pavilion","penglai_waygate","penglai_watchtower","penglai_way_shrine","penglai_hermitage","penglai_sunken_reliquary",
                    "elysium_hero_temple","elysium_wind_colonnade","elysium_memorial","tartarus_bronze_gate","tartarus_titan_vault","tartarus_ash_obelisk",
                    "avalon_stone_circle","avalon_chapel","avalon_tor_keep","yggdrasil_urd_shrine","yggdrasil_mimir_well","yggdrasil_hvergelmir_hall")){
                monument.then(Commands.literal(id).executes(c->locate(c.getSource(),id)));
                visit.then(Commands.literal(id).executes(c->visit(c.getSource(),id)));
            }
            root.then(Commands.literal("locate").then(monument)).then(visit);
            root.then(Commands.literal("chaos").then(Commands.literal("enter").executes(c->enter(c.getSource().getPlayerOrException())))
                .then(Commands.literal("leave").executes(c->leave(c.getSource().getPlayerOrException()))));
            d.register(root);
        });
    }
}

