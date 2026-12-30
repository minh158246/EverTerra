package com.everterra.next.c9;

import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.*;
import net.minecraft.resources.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockBehaviour;

/** The array index is the stable realm id. Only present when the C9 addon is installed. */
public final class C9Materials {
    static final String[] STEM={"cinder","umbra","meadow","rift","kunlun","lagoon","olympian","shanhai","sakura","astral"};
    public static final Block[] GROUND=new Block[10],MASONRY=new Block[10],SKY=new Block[10],FRIEZE=new Block[10];
    public static void register(){
        for(int i=0;i<10;i++){
            GROUND[i]=create(STEM[i]+"_earth",i==2||i==7||i==8?SoundType.ROOTED_DIRT:SoundType.TUFF,.9f,0);
            MASONRY[i]=create(STEM[i]+"_masonry",SoundType.DEEPSLATE_BRICKS,2.2f,0);
            SKY[i]=create(STEM[i]+"_skystone",SoundType.AMETHYST,1.3f,i==1||i==3?8:13);
            FRIEZE[i]=create(STEM[i]+"_frieze",SoundType.DEEPSLATE_BRICKS,2.2f,0);
        }
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.BUILDING_BLOCKS).register(out->{
            for(int i=0;i<10;i++){out.accept(GROUND[i]);out.accept(MASONRY[i]);out.accept(SKY[i]);out.accept(FRIEZE[i]);}
        });
    }
    private static Block create(String path,SoundType sound,float strength,int light){
        var id=Identifier.parse("everterra_c9:"+path);
        var key=ResourceKey.create(Registries.BLOCK,id);
        var b=Registry.register(BuiltInRegistries.BLOCK,key,new Block(BlockBehaviour.Properties.of()
            .strength(strength,4).sound(sound).lightLevel(s->light).setId(key)));
        var item=ResourceKey.create(Registries.ITEM,id);
        Registry.register(BuiltInRegistries.ITEM,item,new BlockItem(b,new Item.Properties().setId(item).useBlockDescriptionPrefix()));
        return b;
    }
}
