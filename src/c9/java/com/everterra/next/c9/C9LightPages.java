package com.everterra.next.c9;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.chunk.DataLayer;
import java.util.Arrays;

/** A light publication normally clones an entire map of section references.
 * Split C9's two very tall maps by horizontal position. Each publication
 * shares untouched pages until the writer changes their membership. Vanilla
 * still owns DataLayer copying, dirty bits, sky heights and propagation. */
public final class C9LightPages {
    public interface Owner {
        C9LightPages c9$pages();
        void c9$pages(C9LightPages pages);
    }
    private static final int COUNT=256;
    private final Long2ObjectOpenHashMap<DataLayer>[] maps;
    private final boolean[] shared=new boolean[COUNT];

    @SuppressWarnings("unchecked")
    public C9LightPages(){maps=new Long2ObjectOpenHashMap[COUNT];}
    private C9LightPages(C9LightPages source){
        maps=source.maps.clone();
        Arrays.fill(shared,true);
        Arrays.fill(source.shared,true);
    }
    public C9LightPages publish(){return new C9LightPages(this);}
    private static int page(long key){
        // Group adjacent 2x2 columns. Negative and far coordinates retain
        // the complete packed key inside each page.
        return ((SectionPos.x(key)>>1)&15)|(((SectionPos.z(key)>>1)&15)<<4);
    }
    private Long2ObjectOpenHashMap<DataLayer> writable(int n){
        if(maps[n]==null)maps[n]=new Long2ObjectOpenHashMap<>();
        else if(shared[n])maps[n]=maps[n].clone();
        shared[n]=false;
        return maps[n];
    }
    public DataLayer get(long key){
        var p=maps[page(key)];
        return p==null?null:p.get(key);
    }
    public DataLayer put(long key,DataLayer value){return writable(page(key)).put(key,value);}
    public DataLayer remove(long key){
        int n=page(key);
        if(maps[n]==null||!maps[n].containsKey(key))return null;
        var result=writable(n).remove(key);
        if(maps[n].isEmpty())maps[n]=null;
        return result;
    }
}
