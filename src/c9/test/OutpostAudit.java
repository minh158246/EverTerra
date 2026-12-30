package com.everterra.next.c9;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import static net.minecraft.world.level.block.Blocks.*;

/** Native, read-only QA on fresh isolated chunks. Check the same blocks again after restart. */
final class OutpostAudit {
    static BlockPos local(BlockPos center,double a,int u,int v){
        return center.offset((int)Math.round(Math.cos(a)*u-Math.sin(a)*v),0,
            (int)Math.round(Math.sin(a)*u+Math.cos(a)*v));
    }
    static void walk(ServerLevel l,BlockPos p){
        C9Audit.ck(l.getBlockState(p).isSolidRender()&&l.getBlockState(p.above()).isAir()
            &&l.getBlockState(p.above(2)).isAir(),"blocked passage "+p+" "+l.getBlockState(p)+" "+l.getBlockState(p.above()));
    }
    static void run(ServerLevel l,C9World w,boolean reload){
        int arm=2;
        for(int id=0;id<=9;id++){
            int d=C9BranchDistricts.siteRadius(id,1);
            double a=arm*Math.TAU/C9BranchDistricts.arms(id)+TreeScale.bend(id,d);
            var center=w.node(id).offset(C9BranchDistricts.siteX(id,arm,1),
                C9BranchDistricts.sectionY(id,d)+4,C9BranchDistricts.siteZ(id,arm,1));
            C9Audit.fetch(l,center);
            for(int u=-31;u<=31;u++)walk(l,local(center,a,u,0));
            for(int u=-26;u<=26;u++)for(int v=-2;v<=2;v++){
                var at=local(center,a,u,v);
                for(int dy=3;dy<=28;dy++){
                    var p=at.above(dy);
                    C9Audit.ck(l.getBlockState(p).isAir(),"bough above street "+id+" "+p+" "+l.getBlockState(p));
                }
            }
            int houses=0,landmarks=0;
            for(int u:new int[]{-12,12})for(int side:new int[]{-1,1}){
                var kind=C9Outposts.plot(w.seed,id,arm,u,side);
                if(kind==C9Outposts.Plot.HOUSE){
                    for(int v=5;v<=10;v++)walk(l,local(center,a,u,side*v));
                    houses++;
                }else if(kind!=C9Outposts.Plot.LANDSCAPE){
                    var marker=switch(id){
                        case 0->RED_NETHER_BRICKS;case 1->SOUL_LANTERN;case 2->HAY_BLOCK;
                        case 3->PURPUR_PILLAR;case 4->POLISHED_ANDESITE;case 5->SEA_LANTERN;
                        case 6->QUARTZ_PILLAR;case 7->PACKED_MUD;case 8->CHERRY_LEAVES;default->AMETHYST_BLOCK;
                    };
                    int blocks=0;
                    for(int x=-6;x<=6;x++)for(int z=-6;z<=6;z++){
                        var p=local(center,a,u+x,side*(14+z));
                        for(int h=1;h<=12;h++)if(l.getBlockState(p.above(h)).is(marker))blocks++;
                    }
                    C9Audit.ck(blocks>0,"missing "+kind+" at "+center);
                    landmarks++;
                }
            }
            C9Audit.ck(landmarks>0,"missing specialist plot");
            System.out.println("C9 OUTPOST PASS realm="+id+" center="+center.above()+" "+C9Outposts.name(id)+
                " landmarks="+landmarks+" houses="+houses+" reload="+reload);
        }
    }
    static BlockPos point(C9World w,C9Sites.Site p,int u,int v,int h){
        return w.node(p.id()).offset(p.x()+p.u(1,0)*u+p.v(1,0)*v,p.y()+h,p.z()+p.u(0,1)*u+p.v(0,1)*v);
    }
    static void fields(ServerLevel l,C9World w,boolean reload){
        for(int id=0;id<=9;id++){
            var p=w.fields.in(id).getFirst();
            var entry=point(w,p,0,-7,0);
            C9Audit.fetch(l,entry);
            walk(l,entry);
            // The new Penglai landing covers v=-5 with oak. Sample its inland edge.
            int shore=id==5?-4:-5;
            var positions=new java.util.ArrayList<>(java.util.List.of(point(w,p,5,shore,0),entry));
            var materials=new java.util.ArrayList<>(java.util.List.of(C9Materials.GROUND[id],C9Materials.MASONRY[id]));
            var sky=point(w,p,4,4,32+Math.floorMod(id*7,15));
            C9Audit.ck(l.getBlockState(sky).isAir(),"stray sky marker "+sky);
            for(var detail:java.util.List.of(C9Materials.SKY[id],C9Materials.FRIEZE[id])){
                BlockPos found=null;
                search: for(int u=-7;u<=7;u++)for(int v=-5;v<=7;v++)for(int h=0;h<=29;h++){
                    var at=point(w,p,u,v,h);
                    if(l.getBlockState(at).is(detail)){found=at;break search;}
                }
                C9Audit.ck(found!=null,"missing architectural detail "+detail);
                positions.add(found);materials.add(detail);
            }
            positions.add(point(w,p,5,shore,-1));materials.add(C9Materials.STRATA[id]);
            var loc=C9Approach.light(id);
            var light=point(w,p,loc.u(),loc.v(),loc.height());
            positions.add(light);materials.add(C9Materials.LANTERN[id]);
            var lamp=l.getBlockState(light);
            C9Audit.ck(lamp.getLightEmission()==14&&!lamp.isCollisionShapeFullBlock(l,light)
                &&!lamp.getCollisionShape(l,light).isEmpty(),"invalid lantern "+id);
            C9Audit.ck(!l.getBlockState(light.below()).isAir(),"unsupported light "+id);
            C9Audit.ck(l.getBlockState(point(w,p,4,-6,4)).is(C9Materials.LANTERN[id])==false,"repeated sample post "+id);
            for(int j=0;j<materials.size();j++){
                var pos=positions.get(j);var expected=materials.get(j);var state=l.getBlockState(pos);
                C9Audit.ck(state.is(expected),"wrong material "+id+" "+pos+" "+state);
                var drops=net.minecraft.world.level.block.Block.getDrops(state,l,pos,null,null,
                    new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_PICKAXE));
                C9Audit.ck(drops.size()==1&&drops.getFirst().is(expected.asItem()),"drop mismatch "+pos+" "+drops);
                var test=point(w,p,j-1,-7,3);
                if(!reload)C9Audit.ck(l.setBlockAndUpdate(test,state),"placement "+pos);
                C9Audit.ck(l.getBlockState(test).is(expected),"lost material "+test);
            }
            // Native geometry signatures: multi-stall market, tall tapering watch and lighthouse,
            // recessed portal, Greek colonnade, and individually themed smaller landmarks.
            int[][] probes=switch(id){
                case 0->new int[][]{{1,2,17},{2,2,12},{4,2,5}};
                case 1->new int[][]{{0,1,13},{4,1,6},{0,1,9}};
                case 2->new int[][]{{0,0,4},{8,5-p.radius(),6},{0,p.radius()-6,17},{8,3-p.radius(),5}};
                case 3->new int[][]{{0,1,13},{5,1,7},{0,1,7}};
                case 4->new int[][]{{0,1,24},{3,4,15},{2,1,19}};
                case 5->new int[][]{{0,1,28},{0,1,19},{3,1,20},{4,1,16}};
                case 6->new int[][]{{5,-3,8},{3,-3,8},{0,1,15}};
                case 7->new int[][]{{4,0,5},{-4,0,5},{6,5,6}};
                case 8->new int[][]{{0,1,12},{3,3,4},{-3,-1,4}};
                default->new int[][]{{0,1,16},{0,1,7},{0,1,15}};
            };
            for(int[] q:probes){
                var at=point(w,p,q[0],q[1],q[2]);
                C9Audit.ck(!l.getBlockState(at).isAir(),"missing landmark detail "+id+" "+at);
            }
            if(id==2){
                int n=p.radius()-5;
                for(int u:new int[]{-8,8})l.getChunkAt(point(w,p,u,-n,1));
                for(int u:new int[]{-n,n})l.getChunkAt(point(w,p,u,0,1));
                for(int v=-p.radius();v<=-4;v++)for(int u=-3;u<=3;u++)walk(l,point(w,p,u,v,0));
                int made=C9Market.populate(l,w,p);
                C9Audit.ck(made==(reload?0:4)&&C9Market.populate(l,w,p)==0,"vendor spawn count "+made);
                if(!reload){
                    var box=new net.minecraft.world.phys.AABB(point(w,p,0,0,0)).inflate(29,6,29);
                    var vendors=l.getEntitiesOfClass(net.minecraft.world.entity.npc.villager.Villager.class,box);
                    C9Audit.ck(vendors.stream().allMatch(t->!t.getOffers().isEmpty()&&t.getVillagerXp()>0),"visible vendor missing trades");
                    System.out.println("C9 MARKET native added="+made+" visible="+vendors.size()+"; saved NBT and active client audited separately");
                }
                System.out.println("C9 MARKET PASS diameter="+(2*p.radius()+1)+" aisle=7 added="+made+" reload="+reload);
            }
            System.out.println("C9 FIELD ARCHITECTURE PASS realm="+id+" probes="+probes.length+" reload="+reload);
            System.out.println("C9 FIELD PASS realm="+id+" ground="+entry+" sky="+sky+" drops="+materials.size()+" reload="+reload);
        }
    }
}
