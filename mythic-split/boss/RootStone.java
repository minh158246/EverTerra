package com.everterra.next.c9;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.resources.*;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;

public record RootStone(WorldGenRegion region,BlockPos origin) {
    static Block ROOT_BARK,SAPWOOD;
    public static void register(){
        ROOT_BARK=wood("nether_root_bark"); SAPWOOD=wood("living_sapwood");
    }
    private static Block wood(String name){
        var key=ResourceKey.create(Registries.BLOCK,Identifier.fromNamespaceAndPath("everterra_next",name));
        return Registry.register(BuiltInRegistries.BLOCK,key,new Block(BlockBehaviour.Properties.of().strength(-1,3600000)
            .sound(SoundType.WOOD).noLootTable().setId(key)));
    }
    private BlockPos pos(int x,int y,int z){return new BlockPos(origin.getX()+x,y,origin.getZ()+z);}
    void set(int x,int y,int z,Block b){region.setBlock(pos(x,y,z),b.defaultBlockState(),2,0);}
    BlockState get(int x,int y,int z){return region.getBlockState(pos(x,y,z));}
    void span(int x,int start,int end,int z,Block b){for(int y=start;y<=end;y++)set(x,y,z,b);}
}
