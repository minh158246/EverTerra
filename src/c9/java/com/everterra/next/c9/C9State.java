package com.everterra.next.c9;

import com.mojang.serialization.Codec;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.*;
import java.util.*;

public final class C9State extends SavedData {
    private static final SavedDataType<C9State> TYPE=new SavedDataType<>(
        Identifier.parse("everterra_next:c9_world"),C9State::new,
        Codec.unboundedMap(Codec.STRING,Codec.INT).xmap(C9State::new,d->Map.copyOf(d.values)),
        net.minecraft.util.datafix.DataFixTypes.SAVED_DATA_COMMAND_STORAGE);
    private final Map<String,Integer> values;
    public C9State(){this(Map.of());}
    private C9State(Map<String,Integer> values){this.values=new HashMap<>(values);}
    public static C9State get(ServerLevel level){return level.getDataStorage().computeIfAbsent(TYPE);}
    public int get(String key,int fallback){return values.getOrDefault(key,fallback);}
    public void put(String key,int value){if(get(key,~value)!=value){values.put(key,value);setDirty();}}
    public int unlocked(UUID player){return get("open:"+player,1<<2);}
    public void unlock(UUID player,int id){put("open:"+player,unlocked(player)|(1<<id));}
    public int last(UUID player){return get("last:"+player,-1);}
    public int fragments(UUID player){return get("clues:"+player,0);}
}
