package com.everterra.next.c9;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;

// Vertical authorization is independent of the horizontal extent of the islands.
public final class CelestialSeal {
    public static boolean protectedCell(C9World w,BlockPos p){
        long r2=w.tree.squared(p.getX(),p.getZ());
        int y=p.getY(),id=w.layout.realm(y);
        if(r2<=49 && Math.abs(y-w.floor(id))<=5)return true;
        return r2<=144&&id>=0&&y<=w.layout.layer(id).lowerBoundaryY()+2;
    }
    public static boolean boundary(NineHeavens g,int y){
        int id=g.realm(y);
        return id>=0 && (y==g.layer(id).lowerBoundaryY()||y==g.layer(id).upperBoundaryY());
    }
    public static boolean allowed(NineHeavens g,int authorized,int y){
        if(authorized==-1)return y>g.layer(0).upperBoundaryY() && y<g.layer(1).lowerBoundaryY();
        return authorized>=0&&authorized<=9&&g.layer(authorized).contains(y);
    }
    public static boolean transitionBlocked(Player p,ServerLevel level,double y){return transitionBlocked(p,level,p.getX(),y,p.getZ());}
    public static boolean transitionBlocked(Player p,ServerLevel level,double x,double y,double z){
        C9World w=C9World.of(level);
        if(w==null||p.isCreative()||p.isSpectator())return false;
        return !C9ChaosTravel.allowed(w,p.getUUID(),x,y,z)&&!allowed(w.layout,w.state.last(p.getUUID()),(int)Math.floor(y));
    }
}
