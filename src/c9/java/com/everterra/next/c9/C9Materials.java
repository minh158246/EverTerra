package com.everterra.next.c9;

import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.*;
import net.minecraft.resources.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.shapes.*;
import java.io.*;

/** The array index is the stable realm id. Only present when the C9 addon is installed. */
public final class C9Materials {
    static final String[] STEM={"cinder","umbra","meadow","rift","kunlun","lagoon","olympian","shanhai","sakura","astral"};
    public static final Block[] GROUND=new Block[10],MASONRY=new Block[10],SKY=new Block[10],FRIEZE=new Block[10];
    public static final Block[] STRATA=new Block[10],LANTERN=new Block[10];
    public static void register(){
        for(int i=0;i<10;i++){
            GROUND[i]=create(STEM[i]+"_earth",i==2||i==7||i==8?SoundType.ROOTED_DIRT:SoundType.TUFF,.9f,0);
            MASONRY[i]=create(STEM[i]+"_masonry",SoundType.DEEPSLATE_BRICKS,2.2f,0);
            SKY[i]=create(STEM[i]+"_skystone",SoundType.AMETHYST,1.3f,i==1||i==3?8:13);
            FRIEZE[i]=create(STEM[i]+"_frieze",SoundType.DEEPSLATE_BRICKS,2.2f,0);
        }
        // Append, keeping the 40 original registrations in order. Both sides use
        // the same baked boxes as the item and world models, even without a GPU.
        try(var in=new DataInputStream(C9Materials.class.getResourceAsStream("/c9/lanterns.bin"))){
            for(int i=0;i<10;i++){
                STRATA[i]=create(STEM[i]+"_strata",SoundType.TUFF,1.65f,0);
                VoxelShape form=Shapes.empty();
                for(int n=in.readUnsignedByte();n>0;n--)
                    form=Shapes.or(form,Block.box(in.readUnsignedByte(),in.readUnsignedByte(),in.readUnsignedByte(),
                        in.readUnsignedByte(),in.readUnsignedByte(),in.readUnsignedByte()));
                if(form.isEmpty())throw new IOException("Empty C9 lantern "+i);
                LANTERN[i]=create(STEM[i]+"_lantern",SoundType.AMETHYST,1.1f,14,form.optimize());
            }
            if(in.read()!=-1)throw new IOException("Unexpected C9 lantern data");
        }catch(IOException e){throw new UncheckedIOException(e);}
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.BUILDING_BLOCKS).register(out->{
            for(int i=0;i<10;i++){
                out.accept(GROUND[i]);out.accept(STRATA[i]);out.accept(MASONRY[i]);
                out.accept(FRIEZE[i]);out.accept(SKY[i]);out.accept(LANTERN[i]);
            }
        });
    }
    private static Block create(String path,SoundType sound,float strength,int light){
        return create(path,sound,strength,light,null);
    }
    private static Block create(String path,SoundType sound,float strength,int light,VoxelShape form){
        var id=Identifier.parse("everterra_c9:"+path);
        var key=ResourceKey.create(Registries.BLOCK,id);
        var props=BlockBehaviour.Properties.of().strength(strength,4).sound(sound).lightLevel(s->light).setId(key);
        if(path.endsWith("_frieze"))props.noOcclusion();
        Block block=form==null?new Block(props):new Block(props.noOcclusion()){
            @Override protected VoxelShape getShape(BlockState s,BlockGetter world,BlockPos p,CollisionContext ctx){
                return form;
            }
        };
        var b=Registry.register(BuiltInRegistries.BLOCK,key,block);
        var item=ResourceKey.create(Registries.ITEM,id);
        Registry.register(BuiltInRegistries.ITEM,item,new BlockItem(b,new Item.Properties().setId(item).useBlockDescriptionPrefix()));
        return b;
    }
}
