package myth.travel;

import com.mojang.serialization.Codec;
import java.util.*;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.*;
import net.minecraft.util.datafix.DataFixTypes;

/** One return position per traveller. Both mods compile private copies with separate keys. */
public final class Passage extends SavedData {
    private static final String ID="everterra_bosses";
    public static final ResourceKey<Level> LAND=ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION,
        Identifier.fromNamespaceAndPath(ID,"grounds"));
    private static final SavedDataType<Passage> TYPE=new SavedDataType<>(Identifier.fromNamespaceAndPath(ID,"passage"),
        ()->new Passage(Map.of()), Codec.unboundedMap(Codec.STRING,BlockPos.CODEC).xmap(Passage::new,p->p.back),
        DataFixTypes.SAVED_DATA_COMMAND_STORAGE);
    private final Map<String,BlockPos> back;
    Passage(Map<String,BlockPos> saved){back=new HashMap<>(saved);}
    private static int fail(ServerPlayer p,String msg){p.sendSystemMessage(Component.literal(msg));return 0;}
    public static void register(String command, Map<String,BlockPos> destinations){
        CommandRegistrationCallback.EVENT.register((dispatcher,ctx,env)->{
            var root=Commands.literal(command);
            for(var e:destinations.entrySet())
                root.then(Commands.literal(e.getKey()).executes(c->visit(c.getSource().getPlayerOrException(),e.getValue())));
            root.then(Commands.literal("leave").executes(c->visit(c.getSource().getPlayerOrException(),null)));
            dispatcher.register(root);
        });
    }
    private static boolean clear(ServerLevel l,BlockPos b){
        if(!l.getWorldBorder().isWithinBounds(b)||l.isOutsideBuildHeight(b)||l.isOutsideBuildHeight(b.above()))return false;
        var floor=l.getBlockState(b.below());
        return floor.isFaceSturdy(l,b.below(),net.minecraft.core.Direction.UP)
            &&!floor.is(net.minecraft.world.level.block.Blocks.MAGMA_BLOCK)
            &&!floor.is(net.minecraft.world.level.block.Blocks.CACTUS)
            &&l.getBlockState(b).isAir()&&l.getBlockState(b.above()).isAir();
    }
    public static int visit(ServerPlayer p,BlockPos destination){
        var from=p.level();var server=from.getServer();
        boolean leaving=destination==null;
        if(!p.isAlive()||p.isPassenger()||p.isSleeping())return fail(p,"Stand up and dismount first.");
        if(leaving?from.dimension()!=LAND:(from!=server.overworld()&&from.dimension()!=LAND))
            return fail(p,leaving?"You are not in these grounds.":"Start from the Overworld.");
        ServerLevel to=leaving?server.overworld():server.getLevel(LAND);
        if(to==null)return fail(p,"Grounds unavailable. Create a new world with this mod enabled.");
        var data=server.overworld().getDataStorage().computeIfAbsent(TYPE);
        String key=p.getStringUUID();
        var origin=p.blockPosition().immutable();
        if(leaving)destination=data.back.get(key);
        if(destination==null)return fail(p,"No recorded return point. Use the entry command from the Overworld.");
        if(from==server.overworld()&&!clear(from,origin))return fail(p,"Stand on solid ground with air above you.");
        if(!to.getWorldBorder().isWithinBounds(destination))return fail(p,"Destination outside the world border.");
        to.getChunkAt(destination);
        for(int r=0;r<=6;r++)for(int dy:new int[]{0,1,-1,2,-2,3,-3,4})
            for(int x=-r;x<=r;x++)for(int z=-r;z<=r;z++){
                if(Math.max(Math.abs(x),Math.abs(z))!=r)continue;
                var b=destination.offset(x,dy,z);if(!clear(to,b))continue;
                if(!p.teleportTo(to,b.getX()+.5,b.getY(),b.getZ()+.5,Set.of(),180f,0f,false))return 0;
                p.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);p.resetFallDistance();
                if(leaving)data.back.remove(key);
                else if(from==server.overworld())data.back.put(key,origin);
                data.setDirty();return 1;
            }
        return fail(p,"No clear landing near the destination.");
    }
}
