package com.everterra.next.c9;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** Actual natural terrain survey, intentionally away from manmade areas.
 * All points are independent of snapshot/rendering output. */
public final class C9NatureClientProbe {
    public record Pair(int resident,int predator,BlockPos floor,String asset){}
    /** Staged portrait in an isolated world. Natural spawn tests run on the dedicated server. */
    public static Pair portrait(ServerLevel l,int id){
        var w=C9World.of(l);var site=w.expeditions[id];var actor=l.players().getFirst();
        int side=site.side();
        var center=new BlockPos(w.tree.x()+site.anchorX(),site.top()+1,w.tree.z()+site.anchorZ()+side*20);
        var wild=C9Wildling.TYPES.get(id).create(l,net.minecraft.world.entity.EntitySpawnReason.COMMAND);
        var entity=net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE
            .getValue(net.minecraft.resources.Identifier.parse("minecraft:villager")).create(l,net.minecraft.world.entity.EntitySpawnReason.COMMAND);
        if(wild==null||!(entity instanceof net.minecraft.world.entity.npc.villager.Villager artisan)
            ||!C9Residents.prepare(artisan,id))throw new AssertionError("portrait "+id);
        float yaw=side==1?0:180;
        for(var mob:java.util.List.of(wild,artisan)){
            var pos=center.offset((mob==wild?1:-1)*side,0,0);
            if(!l.getBlockState(pos.below()).isSolidRender())throw new AssertionError("bridge missing");
            mob.snapTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5,yaw,0);
            mob.setYHeadRot(yaw);mob.setYBodyRot(yaw);mob.setNoAi(true);
            if(!l.addFreshEntity(mob))throw new AssertionError("portrait spawn "+id);
        }
        if(!actor.teleportTo(l,center.getX()+.5,center.getY()+.08,center.getZ()+.5+4*side,
            java.util.Set.of(),side==1?180:0,10,false))throw new AssertionError("portrait camera");
        return new Pair(artisan.getId(),wild.getId(),center.below(),wild.kind.key());
    }
    public static boolean synced(net.minecraft.world.level.Level level,Pair pair,int id){
        return level.getEntity(pair.resident()) instanceof net.minecraft.world.entity.npc.villager.Villager v
            &&v.getVillagerData().type().is(C9Residents.outfit(id))
            &&level.getEntity(pair.predator()) instanceof C9Wildling mob&&mob.kind.ordinal()==id;
    }
    record Sample(int x,int z,int h,double score){}
    static Sample select(C9World w,int id){
        int radius=w.layout.settings.realmRadius();Sample best=null;
        for(int n=0;n<260;n++){
            double angle=n*2.399963229728653;
            double r=radius*((id==0?.68:.43)+(n%9)*.025);
            int x=(int)Math.round(r*Math.cos(angle)),z=(int)Math.round(r*Math.sin(angle));
            if(w.sites.at(id,x,z)!=null||w.fields.at(id,x,z)!=null||TreeScale.branch(id,x,z,r)<28)continue;
            int h=C9Land.elevation(w.seed,radius,id,x,z);
            if(h==C9Land.VOID||(id==0||id==5)&&h<3)continue;
            int lo=h,hi=h,wet=0,voids=0,dry=0;
            for(int dx=-24;dx<=24;dx+=12)for(int dz=-24;dz<=24;dz+=12){
                int q=C9Land.elevation(w.seed,radius,id,x+dx,z+dz);
                if(q==C9Land.VOID){voids++;continue;}
                lo=Math.min(lo,q);hi=Math.max(hi,q);
                if(q<0)wet++;else dry++;
            }
            if(voids>13||dry+wet<12||(id==0||id==5)&&wet==0)continue;
            double score=switch(id){
                case 0,5->wet*6+dry*2-Math.abs(h-5)*2;
                case 3->voids*4+(hi-lo)*2;
                // Stand on a usable footslope and show the real mountain profile,
                // rather than pointing directly into the steepest sampled cliff.
                case 4->Math.min(hi-lo,30)*.8+Math.min(hi-h,28)*.5-Math.abs(h-22)*.55-Math.max(0,hi-lo-40)*1.7-voids*3;
                case 7->Math.min(hi-lo,25)*.8-Math.abs(h-15)*.5-Math.max(0,hi-lo-30)*2-voids*3;
                case 2->dry*1.5-voids*4-Math.abs(h-7);
                case 6->dry*1.5-voids*2+h*.3;
                default->dry*1.5-voids*2+(hi-lo)*.8;
            };
            if(best==null||score>best.score)best=new Sample(x,z,h,score);
        }
        if(best==null)throw new IllegalStateException("No nature review point "+id);
        return best;
    }
    static boolean clear(ServerLevel l,BlockPos p){
        return l.getFluidState(p).isEmpty()&&l.getBlockState(p).getCollisionShape(l,p).isEmpty();
    }
    public static C9ExpeditionClientProbe.Angle camera(ServerLevel l,int id,boolean close){
        var w=C9World.of(l);var s=select(w,id);
        var center=w.node(id).offset(s.x,s.h,s.z);
        // Preload only the actual target's few chunks in the isolated camera fixture.
        for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++)
            l.getChunk((center.getX()>>4)+dx,(center.getZ()>>4)+dz);
        double len=Math.hypot(s.x,s.z),ux=s.x/len,uz=s.z/len;
        if(!close)return C9ExpeditionClientProbe.look(center.getX()+.5+ux*27,center.getY()+25,center.getZ()+.5+uz*27,
            center.getX()+.5,center.getY()+2,center.getZ()+.5,center);
        for(int r=0;r<=7;r++)for(int dx=-r;dx<=r;dx++)for(int dz=-r;dz<=r;dz++){
            if(Math.max(Math.abs(dx),Math.abs(dz))!=r)continue;
            int h=C9Land.elevation(w.seed,w.layout.settings.realmRadius(),id,s.x+dx,s.z+dz);
            if(h==C9Land.VOID||(id==0||id==5)&&h<1)continue;
            var p=w.node(id).offset(s.x+dx,h+1,s.z+dz);
            if(!l.getBlockState(p.below()).isSolidRender()||!clear(l,p)||!clear(l,p.above()))continue;
            var eye=new net.minecraft.world.phys.Vec3(p.getX()+.5,p.getY()+1.62,p.getZ()+.5);
            net.minecraft.world.phys.Vec3 target=null;double best=-1;
            double toward=Math.atan2(-uz,-ux);
            for(int i=0;i<8;i++){
                double a=toward+i*Math.PI/4;
                var end=eye.add(Math.cos(a)*16,-.6,Math.sin(a)*16);
                var ray=l.clip(new net.minecraft.world.level.ClipContext(eye,end,
                    net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,l.players().getFirst()));
                double score=eye.distanceTo(ray.getLocation())+1.5*Math.cos(a-toward);
                if(score>best){best=score;target=end;}
            }
            if(best<3)continue;
            var angle=C9ExpeditionClientProbe.look(eye.x,eye.y,eye.z,target.x,target.y,target.z,p.below());
            return new C9ExpeditionClientProbe.Angle(angle.x(),angle.y()-l.players().getFirst().getEyeHeight(),angle.z(),angle.yaw(),angle.pitch(),angle.probe());
        }
        return C9ExpeditionClientProbe.look(center.getX()+.5,center.getY()+5,center.getZ()+.5,
            center.getX()+.5-ux*19,center.getY()+1,center.getZ()+.5-uz*19,center);
    }
}
