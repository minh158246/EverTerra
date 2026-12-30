package com.everterra.next.worldgen;
import net.minecraft.world.level.block.state.BlockState;
/** Bridge P132's own floor signatures and architectural detail without copying any encounter. */
public final class C9Courts {
    private C9Courts(){}
    public static BlockState at(int id,int x,int y,int z){
        if(id==1)return OlympianMiniBossSites.hadesBlock(x,y,z);
        return OlympianMiniBossSites.courtBlock(id==6?0:2,x,y,z+(id==6?72:65));
    }
}
