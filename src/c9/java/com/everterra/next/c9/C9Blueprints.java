package com.everterra.next.c9;

import java.io.*;
import java.util.zip.GZIPInputStream;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

/**
 * Small immutable column palettes baked from three BuildSchem CC BY 4.0
 * schematics. Native blocks only; no downloaded NBT, entities, code or loot.
 * Exact sources and adaptation details in /c9/blueprints/credits.json.
 */
final class C9Blueprints {
    static final int R=42,W=2*R+1;
    private record Template(short[][] columns,BlockState[][] states,int entries){}
    private static final Template[] ALL=new Template[10];
    private static final Template MARKET;
    static {for(int id:new int[]{2,4,6})ALL[id]=load(id,"realm-"+id);MARKET=load(2,"realm-2-market");}
    static boolean has(int id){return id>=0&&id<ALL.length&&ALL[id]!=null;}
    static boolean paint(C9Shrines.Column c,int id,int u,int v,int turn,int style){
        if(!has(id)||Math.abs(u)>R||Math.abs(v)>R)return false;
        Template t=id==2&&style!=0?MARKET:ALL[id];
        short[] a=t.columns[(u+R)*W+v+R];if(a==null)return false;
        BlockState[] states=t.states[Math.floorMod(turn,4)];
        for(int i=0;i<a.length;i+=3){
            int y=a[i]&65535,count=a[i+1]&65535,index=a[i+2]&65535;
            BlockState s=states[index];
            for(int j=0;j<count;j++)c.out.set(c.x,c.y+y+j,c.z,s);
        }
        return true;
    }
    private static Template load(int id,String name){
        try(var stream=C9Blueprints.class.getResourceAsStream("/c9/blueprints/"+name+".bin.gz")){
            if(stream==null)throw new IOException("missing blueprint "+id);
            try(var f=new DataInputStream(new BufferedInputStream(new GZIPInputStream(stream)))){
                if(f.readInt()!=0x43394250)throw new IOException("C9BP header");
                boolean reverse=f.readBoolean();int n=f.readUnsignedShort();if(n==0||n>512)throw new IOException("palette");
                BlockState[][] states=new BlockState[4][n];
                for(int i=0;i<n;i++){
                    BlockState b=parse(f.readUTF());
                    for(int t=0;t<4;t++)states[t][i]=b.rotate(rotation(t+(reverse?2:0)));
                }
                int columns=f.readUnsignedShort();if(columns>W*W)throw new IOException("columns");
                short[][] data=new short[W*W][];int entries=0;
                for(int i=0;i<columns;i++){
                    int u=f.readShort(),v=f.readShort(),runs=f.readUnsignedShort();
                    if(Math.abs(u)>R||Math.abs(v)>R||runs>128)throw new IOException("column bounds");
                    int index=(u+R)*W+v+R;if(data[index]!=null)throw new IOException("duplicate column");
                    short[] a=new short[runs*3];
                    int last=-1;
                    for(int k=0;k<a.length;k+=3){
                        int y=f.readUnsignedShort(),len=f.readUnsignedShort(),pal=f.readUnsignedShort();
                        if(y<=last||len==0||y+len>128||pal>=n)throw new IOException("run bounds");
                        a[k]=(short)y;a[k+1]=(short)len;a[k+2]=(short)pal;last=y+len-1;entries+=len;
                    }
                    data[index]=a;
                }
                if(f.read()!=-1)throw new IOException("trailing blueprint data");
                System.out.println("C9 BLUEPRINT PASS realm="+id+" name="+name+" blocks="+entries+" columns="+columns+" palette="+n+" author=BuildSchem CC_BY_4_0");
                return new Template(data,states,entries);
            }
        }catch(IOException e){throw new IllegalStateException("C9 licensed blueprint "+id,e);}
    }
    private static Rotation rotation(int t){return switch(Math.floorMod(t,4)){case 1->Rotation.CLOCKWISE_90;case 2->Rotation.CLOCKWISE_180;case 3->Rotation.COUNTERCLOCKWISE_90;default->Rotation.NONE;};}
    private static BlockState parse(String spec){
        int sep=spec.indexOf('[');
        String name=sep<0?spec:spec.substring(0,sep);
        if(name.equals("minecraft:grass"))name="minecraft:short_grass";
        var b=BuiltInRegistries.BLOCK.getValue(Identifier.parse(name));
        if(b==null||b==Blocks.AIR){System.out.println("C9 BLUEPRINT remapped unknown "+name);b=Blocks.STONE_BRICKS;}
        BlockState state=b.defaultBlockState();
        if(sep>=0&&spec.endsWith("]")){
            for(String pair:spec.substring(sep+1,spec.length()-1).split(",")){
                int eq=pair.indexOf('=');if(eq<1)continue;
                var p=b.getStateDefinition().getProperty(pair.substring(0,eq));
                if(p!=null)state=property(state,p,pair.substring(eq+1));
            }
        }
        return state;
    }
    private static <T extends Comparable<T>> BlockState property(BlockState s,Property<T> property,String val){
        return property.getValue(val).map(v->s.setValue(property,v)).orElse(s);
    }
}
