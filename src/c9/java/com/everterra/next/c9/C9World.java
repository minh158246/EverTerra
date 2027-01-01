package com.everterra.next.c9;

import com.everterra.next.worldgen.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.status.ChunkStatus;

public final class C9World {
    private static final Map<ServerLevel,C9World> ACTIVE=new ConcurrentHashMap<>();
    public final NineHeavens layout;
    public final TreeSite tree;
    public final C9State state;
    public final long seed;
    public final boolean realmBearer;
    public final boolean livingStreets;
    public final C9MythicLayout mythic;
    public final C9Terrain terrain;
    public final C9Sites sites;
    public final C9FieldSites fields;
    final C9BranchExpedition.Site[] expeditions;
    public final int originX,originZ;
    public static C9World of(ServerLevel l){return ACTIVE.get(l);}
    public static void close(ServerLevel l){ACTIVE.remove(l);}
    private C9World(ServerLevel level,NineHeavens g){
        state=C9State.get(level);seed=level.getSeed();layout=g;
        var spawn=level.getRespawnData().pos();
        originX=state.get("spawnX",spawn.getX());originZ=state.get("spawnZ",spawn.getZ());
        int version=state.get("format",0);
        if(version==0){
            var t=TreeSite.select(seed,originX,originZ,g.settings,p->fits(level,p));
            int ground=Math.clamp((int)Math.round(height(level,t.x(),t.z()))+5,72,215);
            tree=new TreeSite(t.x(),t.z(),ground);
            state.put("x",tree.x());state.put("z",tree.z());state.put("ground",ground);
            state.put("spawnX",originX);state.put("spawnZ",originZ);
            state.put("offset",g.settings.c9_y_origin_offset());state.put("radius",g.settings.realmRadius());
            state.put("format",1);
            state.put(C9ExpeditionSupport.FORMAT,1);
            state.put("realmBearerV1",1);
            state.put("livingStreetsV1",1);
            state.put(C9MythicLayout.FORMAT,1);
        }else{
            if(version!=1||state.get("offset",Integer.MIN_VALUE)!=g.settings.c9_y_origin_offset()||
               state.get("radius",0)!=g.settings.realmRadius())throw new IllegalStateException("C9 save geometry mismatch");
            tree=new TreeSite(state.get("x",0),state.get("z",0),state.get("ground",0));
            if(tree.ground()<72||tree.ground()>215)throw new IllegalStateException("Missing C9 tree record");
        }
        realmBearer=state.get("realmBearerV1",0)==1;
        livingStreets=state.get("livingStreetsV1",0)==1;
        boolean layoutV1=state.get(C9MythicLayout.FORMAT,0)==1;
        sites=new C9Sites(seed,g.settings.realmRadius(),layoutV1);
        fields=new C9FieldSites(seed,g.settings.realmRadius(),sites,layoutV1);
        expeditions=C9ExpeditionSupport.build(this);
        mythic=new C9MythicLayout(this);
        terrain=new C9Terrain(this,level);
    }
    private static double height(ServerLevel l,int x,int z){
        var field=PlanetTerrainDensity.surfaceField(l.getChunkSource().getGenerator());
        return l.getChunkSource().randomState().sampleBlockValueUncached(field,x,0,z);
    }
    private static boolean fits(ServerLevel l,TreeSite p){
        int x=p.x(),z=p.z();
        if(!l.getWorldBorder().isWithinBounds(x,z,1024))return false;
        for(int dx=-32;dx<=32;dx+=32)for(int dz=-32;dz<=32;dz+=32){
            double y=height(l,x+dx,z+dz);
            if(y<70||y>180||OlympusRegion.protectedColumn(l,x+dx,z+dz))return false;
        }
        if(!OlympusRegion.model(l).nearbySites(x,z,256).isEmpty())return false;
        for(int a=-2;a<=2;a++)for(int b=-2;b<=2;b++){
            var c=l.getChunk((x>>4)+a,(z>>4)+b,ChunkStatus.STRUCTURE_STARTS,true);
            if(c==null||c.getAllStarts().values().stream().anyMatch(s->s.isValid()&&
                s.getBoundingBox().intersects(x-36,z-36,x+36,z+36)))return false;
        }
        return true;
    }
    public static void open(ServerLevel l,NineHeavens layout){
        if(!l.dimension().equals(Level.OVERWORLD)||l.getMinY()!=NineHeavens.MIN||l.getMaxY()!=NineHeavens.MAX||
           !PlanetTerrainDensity.usesOlympus(l.getChunkSource().getGenerator()))return;
        boolean fresh=C9State.get(l).get("format",0)==0;
        C9World world=new C9World(l,layout);
        ACTIVE.put(l,world);
        Frontier.open(l,world,fresh);
        System.out.println("C9 loaded one persistent Yggdrasil. Seed-local geometry validated.");
    }
    public int floor(int id){return id<0?tree.ground():layout.layer(id).actualCenterY();}
    public BlockPos node(int id){return new BlockPos(tree.x(),floor(id),tree.z());}
    public int nodeAt(BlockPos p){
        if(tree.squared(p.getX(),p.getZ())>49)return -2;
        int id=layout.realm(p.getY());
        return Math.abs(p.getY()-floor(id))<=5?id:-2;
    }
}
