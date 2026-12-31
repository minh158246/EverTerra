package com.everterra.next.c9;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/** Test-only native camera targets. No production accessors or protocol changes. */
public final class C9ExpeditionClientProbe {
    public record Angle(double x,double y,double z,float yaw,float pitch,BlockPos probe){}
    static Angle look(double x,double y,double z,double a,double b,double c,BlockPos probe){
        double dx=a-x,dz=c-z,dy=b-y;
        return new Angle(x,y,z,(float)Math.toDegrees(Math.atan2(-dx,dz)),(float)-Math.toDegrees(Math.atan2(dy,Math.hypot(dx,dz))),probe);
    }
    static BlockPos at(C9World w,C9BranchExpedition.Site e,int u,int dy,int v){
        return new BlockPos(w.tree.x()+e.worldX(u),e.top()+dy,w.tree.z()+e.worldZ(v));
    }
    public static Angle exterior(ServerLevel l,int id){
        var w=C9World.of(l);var e=w.expeditions[id];
        var b=at(w,e,3,0,0);
        double x=w.tree.x()+e.x(),z=w.tree.z()+e.z();
        if(id==9){
            // Crown's thick canopy can obscure fixed aerial cameras. Select a
            // real unobstructed view by checking the native voxel ray, not by
            // removing leaves or modifying the actual world.
            var focus=new Vec3(x,e.top()+5,z);
            Vec3 best=null;double bestScore=-1;
            for(int h:new int[]{14,23,30})for(int i=0;i<8;i++){
                double a=i*Math.PI/4;
                var eye=new Vec3(x+27*Math.cos(a),e.top()+h,z+27*Math.sin(a));
                var p=BlockPos.containing(eye);
                l.getChunk(p.getX()>>4,p.getZ()>>4);
                if(!l.getBlockState(p).isAir()||!l.getBlockState(p.below()).isAir())continue;
                var ray=l.clip(new net.minecraft.world.level.ClipContext(eye,focus,
                    net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,l.players().getFirst()));
                double distance=ray.getLocation().distanceTo(focus);
                double score=40-distance;
                if(score>bestScore){bestScore=score;best=eye;}
                if(distance<5)break;
            }
            if(best!=null){var angle=look(best.x,best.y,best.z,focus.x,focus.y,focus.z,b);
                return new Angle(angle.x(),angle.y()-l.players().getFirst().getEyeHeight(),angle.z(),angle.yaw(),angle.pitch(),b);}
        }
        double offset=id==8?14:29;
        return look(x+e.side()*offset,e.top()+(id==8?15:26),z-e.side()*offset,x,e.top()+4,z,b);
    }
    public record ClickTarget(BlockPos stone,BlockPos feet,net.minecraft.core.Direction face,float yaw){}
    public static ClickTarget clickTarget(ServerLevel l,int station){
        var w=C9World.of(l);var e=w.expeditions[2];var plan=e.plan();
        var point=station<0?plan.altar():plan.station(station);
        var stone=at(w,e,point.u(),C9DungeonPlan.FLOOR+1,point.v());
        for(var dir:net.minecraft.core.Direction.Plane.HORIZONTAL){
            var feet=stone.relative(dir);
            if(l.getBlockState(feet).getCollisionShape(l,feet).isEmpty()
                &&l.getBlockState(feet.above()).getCollisionShape(l,feet.above()).isEmpty()
                &&l.getBlockState(feet.below()).isSolidRender()){
                float yaw=(float)Math.toDegrees(Math.atan2(dir.getStepX(),-dir.getStepZ()));
                return new ClickTarget(stone,feet,dir,yaw);
            }
        }throw new IllegalStateException("No station approach");
    }
    public static Angle walkStart(ServerLevel l){
        var w=C9World.of(l);var e=w.expeditions[2];var player=l.players().getFirst();
        var pos=at(w,e,0,1,-C9BranchExpedition.R);
        var a=new Angle(pos.getX()+.5,pos.getY(),pos.getZ()+.5,e.side()==1?0:180,15,pos.below());
        if(!player.teleportTo(l,a.x(),a.y(),a.z(),java.util.Set.of(),a.yaw(),a.pitch(),false))throw new IllegalStateException("walk start");
        return a;
    }
    public static int progress(ServerLevel l){
        var w=C9World.of(l);var p=l.players().getFirst();
        return w.state.get("p14422:expedition:2:"+p.getUUID(),0);
    }
    public static void enableSurvivalTest(ServerLevel l){
        var p=l.players().getFirst();var w=C9World.of(l);
        w.state.unlock(p.getUUID(),2);w.state.put("last:"+p.getUUID(),2);p.getInventory().clearContent();
    }
    public static Angle interior(ServerLevel l,int id){
        var w=C9World.of(l);var e=w.expeditions[id];var p=e.plan();var st=p.station(2);
        var stone=at(w,e,st.u(),C9DungeonPlan.FLOOR+1,st.v());
        var hall=p.rooms().get(2);
        var camera=at(w,e,p.worldU(hall.x()-2),C9DungeonPlan.FLOOR+2,hall.z()+1);
        var eye=look(camera.getX()+.5,camera.getY()+.55,camera.getZ()+.5,stone.getX()+.5,stone.getY()+1,stone.getZ()+.5,stone);
        return new Angle(eye.x,eye.y-l.players().getFirst().getEyeHeight(),eye.z,eye.yaw,eye.pitch,stone);
    }
}
