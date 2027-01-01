package com.everterra.next.c9;

import com.everterra.next.mining.StormveinWorld;
import com.everterra.next.worldgen.OlympianMiniBossSites;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.resources.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.level.levelgen.Heightmap;
import java.util.*;
import java.util.concurrent.atomic.LongAdder;

import static net.minecraft.world.level.block.Blocks.*;

public final class C9Terrain {
    private final C9World w;
    private final Palette[] palettes=new Palette[10];
    private record Palette(Block top,Block base,Block flora,Holder<Biome> biome){}
    public final LongAdder nanos=new LongAdder(),chunks=new LongAdder(),writes=new LongAdder();
    public C9Terrain(C9World world,ServerLevel l){
        w=world;
        for(var layer:w.layout.layers){
            var r=layer.rule();
            palettes[layer.layerId()]=new Palette(block(r.surface()),block(r.rock()),block(r.foliage()),
                l.registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(ResourceKey.create(Registries.BIOME,Identifier.parse(r.biomeSet()))));
        }
    }
    private static Block block(String id){
        var b=BuiltInRegistries.BLOCK.getValue(Identifier.parse(id));
        if(b==null||b==AIR)throw new IllegalArgumentException("Missing C9 material "+id);
        return b;
    }
    static long hash(long seed,int x,int z){return C9Land.hash(seed,x,z);}
    static double smooth(double x){return C9Land.smooth(x);}
    static double noise(long seed,double x,double z,double size){return C9Land.noise(seed,x,z,size);}
    public static String courtKind(int id){return switch(id){case 1->"hades";case 5->"poseidon";case 6->"zeus";default->null;};}
    public static OlympianMiniBossSites.Site arena(C9World w,int id){
        if(id==5&&w.mythic.enabled)return w.mythic.poseidon();
        String kind=courtKind(id);
        if(kind==null)return null;
        var floor=w.node(id).offset(TreeScale.COURT,0,0);
        return new OlympianMiniBossSites.Site(kind,floor,id==6?43:47,id==6?34:35);
    }
    // All coordinates below are local to the immutable world anchor. Never write a neighbor chunk.
    public void generate(ChunkAccess c){
        var p=c.getPos();
        int x0=p.getMinBlockX()-w.tree.x(),z0=p.getMinBlockZ()-w.tree.z();
        long r=TreeScale.CROWN+24L;
        long d2=(long)x0*x0+(long)z0*z0;
        var mythic=w.mythic.nearby(x0,z0);
        if(d2>r*r){
            C9Discovery.grow(w,c);
            if((!w.realmBearer||d2>5500L*5500)&&mythic.isEmpty())return;
        }
        long start=System.nanoTime();
        var writer=new Writer(c,x0,z0);
        if(w.realmBearer&&d2<=5500L*5500)C9BearerBlocks.grow(w,writer,x0,z0);
        if(d2>r*r&&writer.count==0&&mythic.isEmpty())return;
        if((long)x0*x0+(long)z0*z0<=Math.pow(w.layout.settings.realmRadius()+24,2))for(var layer:w.layout.layers){
            int id=layer.layerId();
            Holder<Biome> biome=palettes[id].biome;
            // All 24 sections in a stratum have the same biome. Resolve it once
            // but give each section its own writable palette (including /fillbiome).
            int first=c.getSectionIndex(layer.lowerBoundaryY());
            var sample=c.getSection(first);
            sample.fillBiomesFromNoise((qx,qy,qz)->biome,p.x()*4,layer.lowerBoundaryY()>>2,p.z()*4);
            for(int i=first+1;i<=c.getSectionIndex(layer.upperBoundaryY());i++)
                ((com.everterra.next.c9.mixin.C9BiomeSection)(Object)c.getSection(i)).c9$setBiomes(sample.getBiomes().copy());
            var veins=C9Progression.plan(w.seed,id,x0,z0);
            for(int x=x0;x<x0+16;x++)for(int z=z0;z<z0+16;z++)column(writer,id,x,z,veins);
        }
        if(d2<=r*r){
            for(int x=x0;x<x0+16;x++)for(int z=z0;z<z0+16;z++)
            {
                if(w.realmBearer)BearerBole.grow(w,writer,x,z);
                Yggdrasil.grow(w,writer,x,z);
                C9BranchDistricts.grow(w,writer,x,z);
                if(w.expeditions.length!=0)C9ExpeditionSupport.column(w,writer,x,z);
            }
        }
        writer.finishCover(w);
        if(!mythic.isEmpty()){
            for(int x=x0;x<x0+16;x++)for(int z=z0;z<z0+16;z++)w.mythic.draw(writer,mythic,x,z);
            if(d2>Math.pow(w.layout.settings.realmRadius()+24,2)){
                var done=new HashSet<Integer>();
                for(var s:mythic)if(s.family()!=3&&done.add(s.realm())){
                    var layer=w.layout.layer(s.realm());var biome=palettes[s.realm()].biome;
                    int first=c.getSectionIndex(layer.lowerBoundaryY());var sample=c.getSection(first);
                    sample.fillBiomesFromNoise((qx,qy,qz)->biome,p.x()*4,layer.lowerBoundaryY()>>2,p.z()*4);
                    for(int i=first+1;i<=c.getSectionIndex(layer.upperBoundaryY());i++)
                        ((com.everterra.next.c9.mixin.C9BiomeSection)(Object)c.getSection(i)).c9$setBiomes(sample.getBiomes().copy());
                }
            }
        }
        if(writer.count>0){
            // Prime once after direct palette writes, before light initialization.
            prime(c);
            writes.add(writer.count);
        }
        chunks.increment();nanos.add(System.nanoTime()-start);
    }
    // Resolve each heightmap against the actual blocks, skipping completely
    // empty sections between floors. No interception of vanilla height updates.
    static void prime(ChunkAccess c){
        var types=Heightmap.Types.values();
        var maps=new com.everterra.next.c9.mixin.C9HeightAccess[types.length];
        for(int i=0;i<types.length;i++)
            maps[i]=(com.everterra.next.c9.mixin.C9HeightAccess)(Object)c.getOrCreateHeightmapUnprimed(types[i]);
        var sections=c.getSections();
        int[] used=new int[sections.length];int count=0;
        for(int i=sections.length-1;i>=0;i--)if(!sections[i].hasOnlyAir())used[count++]=i;
        for(int z=0;z<16;z++)for(int x=0;x<16;x++){
            int remaining=(1<<types.length)-1;
            for(int n=0;n<count&&remaining!=0;n++){
                int index=used[n],base=c.getMinY()+16*index;
                var section=sections[index];
                for(int y=15;y>=0&&remaining!=0;y--){
                    BlockState b=section.getBlockState(x,y,z);
                    if(b.isAir())continue;
                    for(int bits=remaining;bits!=0;bits&=bits-1){
                        int i=Integer.numberOfTrailingZeros(bits);
                        if(types[i].isOpaque().test(b)){
                            maps[i].c9$height(x,z,base+y+1);
                            remaining&=~(1<<i);
                        }
                    }
                }
            }
            for(int bits=remaining;bits!=0;bits&=bits-1)
                maps[Integer.numberOfTrailingZeros(bits)].c9$height(x,z,c.getMinY());
        }
    }
    static final class Writer implements C9ColumnSink {
        final ChunkAccess c;
        final int x0,z0;
        int count;
        private record Cover(int id,int x,int top,int z,Block floor,boolean water){}
        private final List<Cover> cover=new ArrayList<>();
        void queueCover(C9World w,int id,int x,int top,int z,boolean water){
            if(C9GroundCover.selected(w,id,x,z,water))cover.add(new Cover(id,x,top,z,get(x,top,z).getBlock(),water));
        }
        void finishCover(C9World w){
            for(var r:cover){
                int protect=C9ExpeditionSupport.protectedTop(w,r.id,r.x,r.z);
                if(protect!=Integer.MIN_VALUE&&r.top>=protect-20&&r.top<=protect+24)continue;
                // Yggdrasil, villages, pools and other landscape features are now
                // final for this initial chunk; never place a plant on replaced soil.
                if(get(r.x,r.top,r.z).getBlock()!=r.floor)continue;
                var above=get(r.x,r.top+1,r.z);
                if(r.water){
                    if(!above.getFluidState().is(r.id==0?net.minecraft.tags.FluidTags.LAVA:net.minecraft.tags.FluidTags.WATER))continue;
                    C9GroundCover.water(this,w,r.id,r.x,r.top,r.z);
                }else if(above.isAir())C9GroundCover.dry(this,w,r.id,r.x,r.top,r.z,r.floor);
            }
            cover.clear();
        }
        Writer(ChunkAccess c,int x0,int z0){this.c=c;this.x0=x0;this.z0=z0;}
        BlockState get(int x,int y,int z){return c.getSection(c.getSectionIndex(y)).getBlockState(x-x0,y&15,z-z0);}
        public void set(int x,int y,int z,Block b){set(x,y,z,b.defaultBlockState());}
        public void set(int x,int y,int z,BlockState s){
            if(x<x0||x>=x0+16||z<z0||z>=z0+16)throw new IllegalArgumentException("C9 neighbor write");
            var section=c.getSection(c.getSectionIndex(y));
            if(s.isAir()&&section.hasOnlyAir()&&!section.maybeHas(st->st!=s))return;
            BlockState old=section.setBlockState(x-x0,y&15,z-z0,s,false);
            entityAt(x,y,z,old,s);
            count++;
        }
        private void entityAt(int x,int y,int z,BlockState old,BlockState state){
            if(old.getBlock()==state.getBlock()||!old.hasBlockEntity()&&!state.hasBlockEntity())return;
            var pos=new BlockPos(c.getPos().getMinBlockX()+x-x0,y,c.getPos().getMinBlockZ()+z-z0);
            if(old.hasBlockEntity())c.removeBlockEntity(pos);
            // Import no external block-entity NBT: initialize a native empty furniture block only.
            if(state.getBlock() instanceof EntityBlock eb){
                var fresh=eb.newBlockEntity(pos,state);
                if(fresh!=null)c.setBlockEntity(fresh);
            }
        }
        public void span(int x,int y1,int y2,int z,Block b){
            BlockState s=b.defaultBlockState();
            if(x<x0||x>=x0+16||z<z0||z>=z0+16)throw new IllegalArgumentException("C9 neighbor span");
            for(int y=y1;y<=y2;){
                var section=c.getSection(c.getSectionIndex(y));
                int last=Math.min(y2,y|15);
                if(!(s.isAir()&&section.hasOnlyAir()&&!section.maybeHas(st->st!=s))){
                    for(int k=y;k<=last;k++){
                        BlockState old=section.setBlockState(x-x0,k&15,z-z0,s,false);
                        entityAt(x,k,z,old,s);count++;
                    }
                }
                y=last+1;
            }
        }
    }
    private void column(Writer out,int id,int x,int z,List<C9Progression.Vein> veins){
        int y=w.floor(id);
        double d=Math.hypot(x,z);
        long seed=w.seed+id*1999L;
        var p=palettes[id];
        double edge=w.layout.settings.realmRadius()*(.92+.07*noise(seed,x,z,120));
        if(d>edge)return;
        // Physical Celestial Seal across the finite realm footprint. No infinite world-sized plane.
        // The central bore is deliberately open; the protected lining marks the only passage.
        if(d>=7)out.set(x,w.layout.layer(id).lowerBoundaryY(),z,C9.SEAL);
        if(courtKind(id)!=null&&!(id==5&&w.mythic.enabled)&&Math.abs(x-TreeScale.COURT)<=51&&Math.abs(z)<=45){
            for(int dy=0;dy<=52;dy++){
                var b=com.everterra.next.worldgen.C9Courts.at(id,x-TreeScale.COURT,dy,z);
                if(b!=null)out.set(x,y+dy,z,b);
            }
            out.span(x,y-10,y-1,z,p.base);
            return;
        }
        int natural=C9Land.elevation(w.seed,w.layout.settings.realmRadius(),id,x,z);
        var site=w.sites.at(id,x,z);
        var field=w.fields.at(id,x,z);
        if(C9Progression.pad(w.seed,site,x,z)){C9Progression.drawPad(w,out,site,x,z);return;}
        boolean wet=id==0||id==5;
        boolean footprint=site!=null&&Math.max(Math.abs(x-site.x()),Math.abs(z-site.z()))<=site.radius();
        int delta=site==null?natural:C9Landmarks.terrace(site,x,z,natural);
        if(field!=null&&natural!=C9Land.VOID){
            double excess=Math.max(Math.abs(x-field.x()),Math.abs(z-field.z()))-field.radius();
            delta=(int)Math.round(field.y()+(natural-field.y())*smooth(excess/5.));
        }
        if(delta==C9Land.VOID)return;
        boolean path=(x>0&&x<=TreeScale.COURT&&Math.abs(z)<=4)||d<=35;
        double fine=noise(seed+1,x,z,28),mix=noise(seed,x,z,98)+.32*fine;
        double spine=1-Math.abs(noise(seed+76,x+fine*17,z,82)),ridge=spine*spine*spine;
        int top=y+delta,base=Math.min(y-7,top-4)-(int)(10+9*mix+8*ridge);
        if(wet)base=Math.min(base,y-56);
        if(footprint){
            if(wet&&natural<delta){
                out.span(x,base,y+natural,z,p.base);
                out.span(x,y+natural+1,y,z,id==0?LAVA:WATER);
            }else out.span(x,base,top-1,z,p.base);
            C9Landmarks.build(out,site,x,z,top,natural);
            return;
        }
        // Shallow outcrops. Keep the vein host unchanged from depth 4 down.
        int cover=field!=null?2:path?0:fine<-.42?1:ridge>.64?3:2;
        out.span(x,base,top-cover-1,z,p.base);
        if(cover>0)out.span(x,top-cover,top-1,z,C9Materials.STRATA[id]);
        if(field!=null&&Math.max(Math.abs(x-field.x()),Math.abs(z-field.z()))<=field.radius()){
            C9Landmarks.field(out,field,x,top,z,C9Landscape.surface(id,delta,fine,ridge,p.top));
            return;
        }
        if(site==null&&!path&&!(Math.abs(x-48)<=9&&Math.abs(z)<=9))C9Progression.minerals(out,veins,x,z,base,top,p.base);
        Block floor=path?(Math.abs(z)==4?POLISHED_TUFF:ROOTED_DIRT):C9Landscape.surface(id,delta,fine,ridge,p.top);
        if(id==4&&delta>32&&(hash(seed,x,z)&127)==0&&StormveinWorld.ORE!=null)
            out.set(x,top,z,StormveinWorld.ORE.defaultBlockState().setValue(StormveinWorld.NATURAL,true));
        else out.set(x,top,z,floor);
        if(Math.abs(x-48)<=9&&Math.abs(z)<=9){
            C9Shrines.draw(out,id,x,top,z);return;
        }
        if(path)return;
        if(wet&&top<y){
            out.span(x,top+1,y,z,id==0?LAVA:WATER);
            if(w.expeditions.length!=0&&site==null&&field==null)out.queueCover(w,id,x,top,z,true);
            return;
        }
        if(site==null&&field==null&&d>63){
            if(w.expeditions.length!=0)out.queueCover(w,id,x,top,z,false);
            C9Landscape.grow(out,w,id,x,top,z);
        }
    }
}

