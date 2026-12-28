package com.everterra.next.boss;

import com.mojang.serialization.Codec;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import java.util.*;

/** Bounded per-user counters and durable pending reward claims. No global static world state. */
final class BossLedger extends SavedData {
    private static final Codec<BossLedger> CODEC=Codec.unboundedMap(Codec.STRING,Codec.INT).xmap(BossLedger::new,s->s.values);
    private static final SavedDataType<BossLedger> TYPE=new SavedDataType<>(Identifier.fromNamespaceAndPath("everterra_next","boss_ledger"),BossLedger::new,CODEC,net.minecraft.util.datafix.DataFixTypes.SAVED_DATA_COMMAND_STORAGE);
    private final Map<String,Integer> values;
    BossLedger(){this(Map.of());}
    private BossLedger(Map<String,Integer> values){this.values=new HashMap<>(values);}
    static BossLedger get(ServerLevel level){return level.getServer().overworld().getDataStorage().computeIfAbsent(TYPE);}
    int number(String key){return values.getOrDefault(key,0);}
    void write(String key,int value){if(value<=0)values.remove(key);else values.put(key,value);setDirty();}
    void add(String key,int count){write(key,Math.min(4096,number(key)+count));}
    int number(String type,UUID player){return number(type+":"+player);}
    void write(String type,UUID player,int count){write(type+":"+player,count);}
    void add(String type,UUID player,int count){add(type+":"+player,count);}
    UUID ritualOwner(String key){
        String prefix=key+":";for(var e:values.entrySet())if(e.getKey().startsWith(prefix)&&e.getValue()>0){
            try{return UUID.fromString(e.getKey().substring(prefix.length()));}catch(IllegalArgumentException ignored){}
        }return null;
    }
    boolean open(UUID owner,UUID entity,int now){
        if(number("active",owner)>0)return false;
        write("active",owner,1);write("live:"+owner+":"+entity,1);write("heartbeat",owner,Math.max(1,now));return true;
    }
    boolean isOpen(UUID owner,UUID entity){return owner!=null&&number("live:"+owner+":"+entity)>0;}
    void heartbeat(UUID owner,UUID entity,int now){if(isOpen(owner,entity))write("heartbeat",owner,Math.max(1,now));}
    void close(UUID owner,UUID entity){if(owner==null)return;write("live:"+owner+":"+entity,0);write("active",owner,0);write("heartbeat",owner,0);}
    Set<UUID> expired(int now){Set<UUID> out=new HashSet<>();for(var e:values.entrySet())if(e.getKey().startsWith("heartbeat:")&&now-e.getValue()>240){try{out.add(UUID.fromString(e.getKey().substring(10)));}catch(IllegalArgumentException ignored){}}return out;}
    void expire(UUID owner){
        for(String k:new ArrayList<>(values.keySet()))if(k.startsWith("live:"+owner+":"))write(k,0);
        write("active",owner,0);write("heartbeat",owner,0);
    }
    boolean settle(UUID entity){String k="settled:"+entity;if(number(k)>0)return false;write(k,1);return true;}
}

