package com.everterra.next.client;

import com.everterra.next.mining.PenglaiRelicsWorld;
import com.everterra.next.mining.PenglaiSpiritPayload;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import java.util.*;

/** World-space Penglai spiritual geometry, never particle billboards. */
public final class PenglaiAuraVisuals {
    private static final int RANGE=12,HEIGHT=6,LIMIT=3,MAX_EVENTS=16;
    private static final Map<BlockPos,Integer> ALTARS=new HashMap<>();
    private static final List<Event> EVENTS=new ArrayList<>();
    private static ClientLevel active;
    private static long lastScan=Long.MIN_VALUE;
    private static int held=-1;
    private static long geometryFrames;
    private record Event(PenglaiSpiritPayload p,long born){}
    private record Draw(int kind,int island,Vec3 at,Vec3 bearing,double age,int duration){}
    private PenglaiAuraVisuals(){}
    public static int kind(ItemStack stack){
        for(int i=0;i<3;i++)if(stack.is(PenglaiRelicsWorld.SEALS[i]))return i;
        if(stack.is(PenglaiRelicsWorld.PEARL))return 3;
        if(stack.is(PenglaiRelicsWorld.ELIXIR))return 4;
        return -1;
    }
    private static int heldKind(Player p){int k=kind(p.getMainHandItem());return k>=0?k:kind(p.getOffhandItem());}
    public static int activeAltarCount(){return ALTARS.size();}
    public static boolean activeHeldRing(){return held>=0;}
    public static long geometryFrames(){return geometryFrames;}
    public static int activeSpiritCount(){return EVENTS.size();}
    private static void clear(){ALTARS.clear();EVENTS.clear();held=-1;lastScan=Long.MIN_VALUE;}
    private static void touch(ClientLevel l){if(l!=active){clear();active=l;}}
    private static boolean natural(ClientLevel l,BlockPos p){
        if(!l.isLoaded(p))return false;
        var s=l.getBlockState(p);return s.is(PenglaiRelicsWorld.ALTAR)&&s.getValue(PenglaiRelicsWorld.NATURAL);
    }
    static void register(){
        ClientPlayNetworking.registerGlobalReceiver(PenglaiSpiritPayload.TYPE,(p,context)->{
            ClientLevel l=context.client().level;
            if(l==null||!p.valid()||!l.dimension().identifier().toString().equals(p.dimension()))return;
            touch(l);
            EVENTS.removeIf(e->e.p.kind()==p.kind()&&(p.owner()>=0?e.p.owner()==p.owner():e.p.center().distanceToSqr(p.center())<.1));
            if(EVENTS.size()>=MAX_EVENTS)EVENTS.remove(0);
            EVENTS.add(new Event(p,l.getGameTime()));
        });
        ClientTickEvents.END_CLIENT_TICK.register(mc->{
            touch(mc.level);var l=mc.level;var p=mc.player;
            if(l==null||p==null){clear();return;}
            EVENTS.removeIf(e->l.getGameTime()-e.born>e.p.duration()+1);
            held=p.isSpectator()?-1:heldKind(p);
            if(mc.options.particles().get()==ParticleStatus.MINIMAL){held=-1;ALTARS.clear();lastScan=Long.MIN_VALUE;return;}
            long t=l.getGameTime();
            if(lastScan!=Long.MIN_VALUE&&t>=lastScan&&t-lastScan<20)return;
            lastScan=t;var center=p.blockPosition();var found=new ArrayList<BlockPos>();
            for(var cursor:BlockPos.betweenClosed(center.offset(-RANGE,-HEIGHT,-RANGE),center.offset(RANGE,HEIGHT,RANGE))){
                if(natural(l,cursor))found.add(cursor.immutable());
            }
            found.sort(Comparator.comparingDouble(pos->pos.distSqr(center)));
            int limit=mc.options.particles().get()==ParticleStatus.DECREASED?1:LIMIT;
            ALTARS.clear();
            for(int i=0;i<Math.min(limit,found.size());i++){var pos=found.get(i);ALTARS.put(pos,l.getBlockState(pos).getValue(PenglaiRelicsWorld.ISLAND));}
        });
        LevelRenderEvents.COLLECT_SUBMITS.register(context->{
            var mc=Minecraft.getInstance();if(active==null||active!=mc.level||mc.player==null)return;
            var camera=context.levelState().cameraRenderState;Vec3 cam=camera.pos;
            double now=active.getGameTime()+camera.cameraEntityPartialTicks;
            var list=new ArrayList<Draw>();
            for(var e:EVENTS){
                var p=e.p;double age=now-e.born;
                if(age<0||age>p.duration())continue;
                Vec3 at=p.center();
                if(p.owner()>=0){var owner=active.getEntity(p.owner());if(owner==null||owner.isRemoved())continue;at=owner.position();}
                if(at.distanceToSqr(cam)>56*56)continue;
                list.add(new Draw(p.kind(),p.island(),at.subtract(cam),p.bearing(),age,p.duration()));
            }
            for(var e:ALTARS.entrySet()){
                if(!natural(active,e.getKey()))continue;
                Vec3 at=Vec3.atCenterOf(e.getKey()).add(0,.65,0);
                if(list.stream().anyMatch(d->d.kind==PenglaiSpiritPayload.ALTAR&&d.at.distanceToSqr(at.subtract(cam))<.3))continue;
                if(at.distanceToSqr(cam)<32*32)list.add(new Draw(3,e.getValue(),at.subtract(cam),Vec3.ZERO,now%2400,2400));
            }
            if(held>=0&&!EVENTS.stream().anyMatch(e->e.p.owner()==mc.player.getId()))list.add(new Draw(4,held,mc.player.position().subtract(cam),Vec3.ZERO,now%2400,2400));
            if(list.isEmpty())return;
            var frame=List.copyOf(list);
            context.submitNodeCollector().submitCustomGeometry(context.poseStack(),RenderTypes.debugQuads(),(pose,vertices)->{
                geometryFrames++;
                for(var d:frame)PenglaiSpiritGeometry.draw(pose.pose(),vertices,d.kind,d.island,d.at,d.bearing,d.age,d.duration);
            });
        });
    }
}
