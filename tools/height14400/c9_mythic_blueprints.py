from pathlib import Path
r=Path('src/main/java/com/everterra/next/worldgen')
dst=Path('src/c9/java/com/everterra/next/c9')
for original,name,discovery in [('PenglaiStructureWorld','C9PenglaiBlueprint',False),('PenglaiDiscoveryWorld','C9PenglaiDiscoveryBlueprint',True)]:
 s=(r/(original+'.java')).read_text(encoding='utf-8-sig')
 start=s.index('    private static Rotation rotation')
 tail=s[start:].replace('    private static Rotation','    private static Rotation',1)
 wrapper='''package com.everterra.next.c9;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import com.everterra.next.mining.PenglaiRelicsWorld;
import java.util.*;
/** Original block geometry extracted from the native WorldGenRegion implementation; placement is C9-owned. */
final class '''+name+''' {
 private record P(int x,int y,int z){}
 '''
 if discovery:
  wrapper+='''private record Design(int rx,int rz,Map<P,BlockState> blocks){}
 private static final class Designs{
    static final Design[][] ALL=new Design[3][5];
    static{for(int i=0;i<3;i++)for(int k=0;k<5;k++)ALL[i][k]=build(i,k);}
 }
 static BlockState at(int kind,int variant,int x,int y,int z){
   BlockState st=Designs.ALL[variant][kind].blocks.get(new P(x,y,z));
   if(st!=null&&kind==4&&st.hasProperty(BlockStateProperties.WATERLOGGED))st=st.setValue(BlockStateProperties.WATERLOGGED,true);
   return st;
 }
 '''
 else:
  wrapper+='''private record Design(int radiusX,int radiusZ,Map<P,BlockState> blocks){}
 private static final class Designs{static final Design[] ALL={palace(),pagoda(),moonPavilion()};}
 static BlockState at(int kind,int x,int y,int z){return Designs.ALL[kind].blocks.get(new P(x,y,z));}
 '''
 (dst/(name+'.java')).write_text(wrapper+tail,encoding='utf8')


