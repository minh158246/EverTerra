package com.everterra.next.c9;

import java.util.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeavesBlock;
import static net.minecraft.world.level.block.Blocks.*;
import static java.lang.Math.*;
import static com.everterra.next.c9.RealmBearer.*;

/** Immutable X/Z bins. The worker only ever sees the current chunk. A bough
 * is the union of overlapping balls along its centre line. Subtracting the
 * inner envelope leaves bark on both sides and a hollow interior. */
final class C9BearerBlocks {
    private C9BearerBlocks(){}
    private record Ball(double x,double y,double z,double radius){}
    private record Slice(int kind,int id,Ball[] balls){}
    private record Bin(Slice[] wood,Lobe[] crowns){}
    private static final int SHIFT=7;
    private static final Map<Long,Bin> INDEX=build();
    private static long key(int x,int z){return ((long)x<<32)^(z&0xffffffffL);}
    private static <T> void insert(Map<Long,List<T>> grid,double x,double z,double radius,T obj){
        int l=(int)floor(x-radius)>>SHIFT,r=(int)floor(x+radius)>>SHIFT;
        int b=(int)floor(z-radius)>>SHIFT,t=(int)floor(z+radius)>>SHIFT;
        for(int i=l;i<=r;i++)for(int j=b;j<=t;j++)
            grid.computeIfAbsent(key(i,j),k->new ArrayList<>()).add(obj);
    }
    private static Map<Long,Bin> build(){
        Map<Long,List<Slice>> grid=new HashMap<>();
        Map<Long,List<Lobe>> green=new HashMap<>();
        for(var path:LIMBS){
            var temp=new HashMap<Long,List<Ball>>();
            for(double f=0;;){
                var v=path.at(f);double radius=path.radius(f);
                insert(temp,v.x,v.z,radius+1,new Ball(v.x,v.y,v.z,radius));
                if(f==1)break;
                double speed=v.distanceTo(path.at(f+.001))*1000;
                f=min(1,f+min(.04,radius*.28/max(1,speed)));
            }
            temp.forEach((k,v)->grid.computeIfAbsent(k,n->new ArrayList<>())
                .add(new Slice(path.material(),path.realm(),v.toArray(Ball[]::new))));
        }
        for(var c:LEAVES)insert(green,c.center().x,c.center().z,c.radius()*1.15,c);
        var keys=new HashSet<>(grid.keySet());keys.addAll(green.keySet());
        var result=new HashMap<Long,Bin>();
        for(long k:keys)result.put(k,new Bin(grid.getOrDefault(k,List.of()).toArray(Slice[]::new),
            green.getOrDefault(k,List.of()).toArray(Lobe[]::new)));
        return Map.copyOf(result);
    }
    /** One immutable bin per tile fragment even when the tree is off a chunk boundary. */
    static void grow(C9World w,C9Terrain.Writer out,int x0,int z0){
        int offset=w.layout.settings.c9_y_origin_offset();
        for(int x=x0;x<x0+16;){
            int endX=min(x0+16,((x>>SHIFT)+1)<<SHIFT);
            for(int z=z0;z<z0+16;){
                int endZ=min(z0+16,((z>>SHIFT)+1)<<SHIFT);
                var bin=INDEX.get(key(x>>SHIFT,z>>SHIFT));
                if(bin!=null)for(int i=x;i<endX;i++)for(int j=z;j<endZ;j++){
                    if(i*i+j*j<74*74)continue;
                    column(out,w.seed,offset,bin,i,j);
                }
                z=endZ;
            }
            x=endX;
        }
    }
    private static void column(C9Terrain.Writer out,long seed,int offset,Bin bin,int x,int z){
        int maxY=min(14335,NineHeavens.MAX-offset-2);
        for(var cloud:bin.crowns){
            var p=cloud.center();
            double dx=(x-p.x)/cloud.radius(),dz=(z-p.z)/(.82*cloud.radius());
            double q=dx*dx+dz*dz;
            if(q>1.25)continue;
            double wind=.16*C9Land.noise(seed+cloud.realm(),x,z,86)+.07*C9Land.noise(seed+4,x,z,27);
            double f=1-q+wind;
            if(f<=0)continue;
            double h=cloud.height()*sqrt(f);
            int top=(int)round(p.y+h+wind*27),bottom=(int)round(p.y-h*.74+wind*37);
            int id=cloud.realm();
            var leaf=(id==4?SPRUCE_LEAVES:id==8?CHERRY_LEAVES:id==9?FLOWERING_AZALEA_LEAVES:id==5?MANGROVE_LEAVES:OAK_LEAVES)
                .defaultBlockState().setValue(LeavesBlock.PERSISTENT,true);
            // A lobed, closed shell with branching woody veins at its heart.
            int limit=min(maxY,id==9&&p.y>level(9)?maxY:level(id)-198);
            if(id==9&&p.y>level(9))bottom=max(bottom,level(9)+193);
            top=min(top,limit);
            if(top<bottom)continue;
            int thickness=min(9,3+(int)(3*abs(wind)*8));
            for(int i=0;i<thickness&&top-i>=bottom;i++){
                out.set(x,offset+top-i,z,leaf);
                if(bottom+i<top-thickness)out.set(x,offset+bottom+i,z,leaf);
            }
            if(q<.0017)out.span(x,offset+bottom,offset+top,z,id>=8?C9.CROWN_BARK:C9.BARK);
        }
        for(var s:bin.wood){
            int lo=Integer.MAX_VALUE,hi=Integer.MIN_VALUE,innerLo=lo,innerHi=hi;
            for(var ball:s.balls){
                double dx=x-ball.x,dz=z-ball.z,r=ball.radius;
                double d=dx*dx+dz*dz,h=r*r-d;
                if(h<0)continue;
                double half=sqrt(h);
                lo=min(lo,(int)floor(ball.y-half));hi=max(hi,(int)ceil(ball.y+half));
                double inner=r-min(5,1.7+r*.03);
                if(inner*inner>d){
                    double thickness=sqrt(inner*inner-d);
                    innerLo=min(innerLo,(int)ceil(ball.y-thickness));
                    innerHi=max(innerHi,(int)floor(ball.y+thickness));
                }
            }
            if(hi<lo)continue;
            var bark=s.kind==ROOT?C9.ROOT_BARK:s.kind==CROWN?C9.CROWN_BARK:C9.BARK;
            // Broad coherent grain lines. No block entities or lights in the shell.
            var grain=C9Land.noise(seed+771+s.id,x,z,17)>.63?C9.SAPWOOD:bark;
            if(innerLo>innerHi)span(out,x,z,offset,s.id,lo,min(hi,maxY),grain);
            else{
                span(out,x,z,offset,s.id,lo,min(innerLo-1,maxY),bark);
                span(out,x,z,offset,s.id,innerHi+1,min(hi,maxY),grain);
            }
        }
    }
    private static void span(C9Terrain.Writer out,int x,int z,int offset,int id,int lo,int hi,Block bark){
        if(lo>hi)return;
        // Non-default realm offsets must not move gap geometry into the Overworld.
        if(hi<0)hi=min(hi,-140-offset);
        else lo=max(lo,330-offset);
        lo=max(lo,max(-1966,NineHeavens.MIN-offset+1));
        if(lo>hi)return;
        // Protect the full playable space, the seal plane and all existing roads.
        // Outer supports can meet only the undersides, below terrain and settlement basements.
        int nearest=hi< -768?0:Math.clamp((hi+768)/1536,1,9);
        int floor=level(nearest);
        int clear=(id<0||x*x+z*z<820*820)?193:108;
        if(hi>=floor-clear&&lo<=floor+192){
            if(lo<floor-clear)write(out,x,z,offset,lo,floor-clear-1,floor,bark);
            lo=floor+193;
        }
        write(out,x,z,offset,lo,hi,floor,bark);
    }
    private static void write(C9Terrain.Writer out,int x,int z,int offset,int lo,int hi,int floor,Block bark){
        if(lo<=hi){
            // The frontier applies its seal later and only to empty cells.
            if(lo<=floor-192&&hi>=floor-192){
                out.span(x,offset+lo,offset+floor-193,z,bark);
                lo=floor-191;
            }
            out.span(x,offset+lo,offset+hi,z,bark);
        }
    }
}
