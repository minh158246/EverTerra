package com.everterra.next.worldgen;

import com.everterra.next.boss.OlympusBossEntity;
import com.everterra.next.boss.OlympusBosses;
import com.everterra.next.mining.OlympianStatues;
import net.fabricmc.api.DedicatedServerModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Audits real generated temple blocks, never a synthetic /fill arena. */
public final class OlympusArenaServerAudit implements DedicatedServerModInitializer{
    static void check(boolean condition,String message){if(!condition)throw new IllegalStateException(message);}
    static BlockPos pos(OlympusRegion.Site s,int x,int y,int z){return new BlockPos(s.x()+x,s.y()+y,s.z()+z);}
    static String key(OlympusRegion.Site s){return OlympusTemples.IDS[s.kind()];}
    static void load(ServerLevel l,OlympusRegion.Site s){
        for(int cz=Math.floorDiv(s.z()-s.rz()-2,16);cz<=Math.floorDiv(s.z()+s.rz()+2,16);cz++){
            for(int cx=Math.floorDiv(s.x()-s.rx()-2,16);cx<=Math.floorDiv(s.x()+s.rx()+2,16);cx++)l.getChunk(cx,cz);
        }
    }
    static int color(BlockState b){
        String id=BuiltInRegistries.BLOCK.getKey(b.getBlock()).toString();
        if(b.isAir())return 0x22252d;
        if(id.contains("sea_lantern"))return 0xb4fdfc;
        if(id.contains("copper"))return 0xb8794c;
        if(id.contains("amethyst"))return 0x9c67bc;
        if(id.contains("crying_obsidian"))return 0x713ca0;
        if(id.contains("obsidian"))return 0x262036;
        if(id.contains("blackstone"))return 0x423b4a;
        if(id.contains("deepslate"))return 0x55505c;
        if(id.contains("tuff"))return 0x84817a;
        if(id.contains("basalt"))return 0x53515a;
        if(id.contains("statue"))return 0xd3bc85;
        if(id.contains("chest"))return 0xf3ba4d;
        if(id.contains("altar"))return 0xffdb63;
        return 0x777f67;
    }
    static void map(ServerLevel l,OlympusRegion.Site s)throws Exception{
        int scale=5,margin=22,w=(2*s.rx()+1)*scale,h=(2*s.rz()+1)*scale;
        var im=new BufferedImage(w+margin*2,h+80,BufferedImage.TYPE_INT_RGB);
        Graphics2D g=im.createGraphics();g.setColor(new Color(0x151923));g.fillRect(0,0,im.getWidth(),im.getHeight());
        for(int z=-s.rz();z<=s.rz();z++)for(int x=-s.rx();x<=s.rx();x++){
            var floor=l.getBlockState(pos(s,x,0,z));
            var f=l.getBlockState(pos(s,x,1,z));
            g.setColor(new Color(color(f.isAir()?floor:f)));g.fillRect(margin+(x+s.rx())*scale,margin+(z+s.rz())*scale,scale,scale);
        }
        int hw=OlympusTemples.bossArenaHalfWidth(s.kind()),hd=OlympusTemples.bossArenaHalfDepth(s.kind());
        g.setColor(new Color(0x8de4e2));g.drawRect(margin+(s.rx()-hw)*scale,margin+(s.rz()-hd)*scale,(2*hw+1)*scale-1,(2*hd+1)*scale-1);
        int mx=margin+s.rx()*scale,my=margin+(s.rz()+OlympusTemples.bossArenaSpawnZ(s.kind()))*scale;
        g.setColor(new Color(0xf4f4ea));g.drawOval(mx-5,my-5,14,14);
        int altarY=margin+(s.rz()+OlympusTemples.bossArenaAltarZ(s.kind()))*scale;
        g.setColor(new Color(0xffb750));g.drawOval(mx-5,altarY-5,14,14);
        g.setColor(Color.WHITE);g.setFont(new Font("SansSerif",Font.BOLD,14));
        g.drawString(OlympusTemples.NAMES[s.kind()]+"  |  actual seed 42",margin,h+42);
        g.setFont(new Font("SansSerif",Font.PLAIN,12));
        g.drawString((hw*2+1)+" x "+(hd*2+1)+" open floor; white = boss spawn, amber = central altar, cyan = arena edge",margin,h+61);
        g.dispose();ImageIO.write(im,"png",new File("arena-"+key(s)+"-actual-plan.png"));
    }
    static void inspect(ServerLevel l,OlympusRegion.Site s)throws Exception{
        load(l,s);
        int hw=OlympusTemples.bossArenaHalfWidth(s.kind()),hd=OlympusTemples.bossArenaHalfDepth(s.kind());
        int tested=(2*hw+1)*(2*hd+1);var q=new BlockPos.MutableBlockPos();
        int altarZ=OlympusTemples.bossArenaAltarZ(s.kind());BlockPos altar=pos(s,0,1,altarZ);
        var altarBlock=s.kind()==5?OlympusBosses.CHAOS_ALTAR:OlympusBosses.CRONUS_ALTAR;
        for(int z=-hd;z<=hd;z++)for(int x=-hw;x<=hw;x++){
            q.set(s.x()+x,s.y(),s.z()+z);
            var floor=l.getBlockState(q);
            check(floor.isSolidRender()&&floor.getFluidState().isEmpty(),"Floor is not full solid "+q+" "+floor);
            for(int y=1;y<=50;y++){q.set(s.x()+x,s.y()+y,s.z()+z);var b=l.getBlockState(q);
                if(x==0&&z==altarZ&&y==1)check(b.is(altarBlock),"Only center altar expected");
                else check(b.isAir(),"Obstacle in primary duel area "+key(s)+" at local "+x+","+y+","+z+" "+b);
            }
        }
        check(l.getBlockState(altar).is(altarBlock),"Missing new centered altar "+altar);
        check(!l.getBlockState(pos(s,25,1,s.kind()==5?21:27)).is(altarBlock),"Old altar generated as duplicate");
        check(!l.getBlockState(pos(s,0,1,s.kind()==5?43:39)).is(altarBlock),"B vestibule altar generated as duplicate");
        for(int z=-5;z<=5;z++)for(int x=-5;x<=5;x++){
            if(x==0&&z==0)continue;
            check(l.getBlockState(pos(s,x,0,z)).isSolidRender(),"Approach floor gap");
            for(int y=1;y<=4;y++)check(l.getBlockState(pos(s,x,y,z)).isAir(),"Approach corridor obstacle "+x+","+y+","+z);
        }
        check(l.getBlockState(altar.below()).isSolidRender(),"Altar foundation");
        check(l.getBlockState(altar).getDestroySpeed(l,altar)<0,"Altar should use unbreakable hardness");
        check(altarBlock.getExplosionResistance()>=3600000f,"Altar should resist explosions");
        check(l.getBlockState(altar).getPistonPushReaction()==net.minecraft.world.level.material.PushReaction.IMMOVEABLE,"Altar should resist pistons");
        var boss=(s.kind()==5?OlympusBosses.CHAOS:OlympusBosses.CRONUS).create(l,EntitySpawnReason.TRIGGERED);
        check(boss!=null,"spawn constructor");
        for(int[] sample:new int[][]{{0,OlympusTemples.bossArenaSpawnZ(s.kind())},{hw-5,0},{-hw+5,0},{0,hd-5},{0,-hd+5}}){
            boss.setPos(s.x()+sample[0]+.5,s.y()+1,s.z()+sample[1]+.5);
            check(l.noCollision(boss,boss.getBoundingBox()),"Boss collision at spawn/movement sample "+sample[0]+","+sample[1]);
        }
        for(var p:OlympusTemples.chestPositions(s))check(l.getBlockEntity(p) instanceof RandomizableContainerBlockEntity,"Missing temple chest at "+p);
        for(var statue:OlympusTemples.statues(s)){
            BlockPos anchor=pos(s,statue.x(),statue.y(),statue.z());
            check(l.getBlockState(anchor).is(OlympianStatues.block(statue.god())),"Missing monument "+statue.god()+" "+anchor);
        }
        check(OlympusTemples.chestLoot(s).size()==4,"Loot count changed");
        check(OlympusTemples.chestLoot(s).getFirst().equals("olympus_"+key(s)),"Main temple loot changed");
        map(l,s);
        System.out.printf("BOSS ARENA PASS %s floor=%dx%d tested=%d clear=50(center altar exempt) protected=unbreakable+blast3.6M+pistonImmoveable altar=%s spawn=%s statues=%d chests=%d%n",key(s),2*hw+1,2*hd+1,tested,altar,pos(s,0,1,OlympusTemples.bossArenaSpawnZ(s.kind())),OlympusTemples.statues(s).size(),OlympusTemples.chestPositions(s).size());
    }
    @Override public void onInitializeServer(){
        ServerLifecycleEvents.SERVER_STARTED.register(s->{try{
            var l=s.overworld();var main=OlympusTemples.nearest(l,new BlockPos(0,100,0),0,131072);
            check(main!=null,"Olympus locator");
            var sites=OlympusRegion.model(l).sites(Math.floorDiv(main.x(),OlympusRegion.REGION_SPACING),Math.floorDiv(main.z(),OlympusRegion.REGION_SPACING));
            check(sites.size()==7,"Olympus sites");
            inspect(l,sites.get(6));inspect(l,sites.get(5));
            System.out.println("ALPHA PASS olympus-boss-arenas real generated floors, vertical clearance, chests, statues, altar and movement routes");
        }catch(Throwable t){System.err.println("BOSS ARENA AUDIT FAIL "+t);t.printStackTrace();}finally{s.halt(false);}});
    }
}




