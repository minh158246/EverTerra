package com.everterra.next.c9;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.entity.npc.villager.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.Vec3;
import com.everterra.next.c9.C9Shrines.Column;

import static com.everterra.next.c9.C9FieldPolish.slab;
import static net.minecraft.world.level.block.Blocks.*;

/** A freestanding market square. Only its block writer runs on worldgen threads. */
final class C9Market {
    private static Block named(String path){
        var b=BuiltInRegistries.BLOCK.getValue(Identifier.parse("minecraft:"+path));
        if(b==null||b==AIR)throw new IllegalStateException(path);
        return b;
    }
    static final Block[] CANVAS={named("red_wool"),named("yellow_wool"),named("cyan_wool"),
        named("blue_wool"),named("green_wool"),named("orange_wool"),named("purple_wool"),named("brown_wool")};
    static final Block LINEN=named("white_wool");
    private static final Block[] GOODS={PUMPKIN,MELON,HAY_BLOCK,BARREL,BOOKSHELF,AMETHYST_BLOCK,
        named("cut_copper"),MOSS_BLOCK};
    private static final Block[] BENCH={COMPOSTER,LOOM,BARREL,FLETCHING_TABLE};
    static void draw(Column c,C9Sites.Site s,int u,int v,Block soil){
        int r=s.radius(),a=Math.abs(u),b=Math.abs(v),d=Math.max(a,b);
        int n=r-5;
        long detail=C9Land.hash(s.x()*37L+s.z(),u,v);
        boolean lane=a<=3||b<=3||d<=n-3;
        Block gravel=(detail&7)<3?ANDESITE:(detail&7)==7?COBBLESTONE:STONE_BRICKS;
        Block floor=d>=r-1&&a>3&&b>3?soil:lane?(a<=1||b<=1?C9Materials.MASONRY[2]:gravel):COARSE_DIRT;
        if(a==5&&b==5)floor=C9Materials.GROUND[2];
        c.at(0,floor);
        if(d<=3){fountain(c,u,v);return;}
        // North hall fronts the square. An open arch leads through to the loading gate.
        if(a<=7&&v>=r-9){guild(c,u,v-(r-5));return;}
        // Two tents facing the entrance, three on each flank. Clear perpendicular aisles.
        int pitch=r==19?8:10;
        if(v<0&&Math.abs(b-n)<=2&&Math.abs(a-8)<=3){
            stall(c,a-8,b-n,u<0?0:1,s.style());return;
        }
        if(Math.abs(a-n)<=2){
            int index=v< -4?-1:v>4?1:0;
            int t=v-index*pitch;
            if(Math.abs(t)<=3){stall(c,t,a-n,(u<0?3:6)+index,s.style());return;}
        }
        if(a==5&&b==6){
            c.at(1,C9Materials.FRIEZE[2]);c.at(2,C9Materials.LANTERN[2]);
        }else if(b==6&&a>=6&&a<=7)slab(c,1,SPRUCE_SLAB,false);
        if(a==5&&b==5)c.at(1,FLOWERING_AZALEA);
        // Cargo, two handcarts, and a smithy. Leave the centre of each lane unobstructed.
        if(a>=9&&a<=12&&v>=r-7&&v<=r-3){
            if(v==r-5||v==r-4){
                c.at(1,SPRUCE_PLANKS);c.at(2,u<0?HAY_BLOCK:BARREL);
                if((detail&3)==0)c.at(3,u<0?HAY_BLOCK:PUMPKIN);
            }else if((a==9||a==12)&&v!=r-3)c.at(1,STRIPPED_DARK_OAK_LOG);
            else if(v==r-3&&a%2==0)c.at(1,SPRUCE_FENCE);
        }
        if(u==-(r-3)&&v==r-3)c.fill(1,3,BRICKS);
        if(u==-(r-4)&&v==r-3)c.at(1,BLAST_FURNACE);
        if(u==-(r-5)&&v==r-3)c.at(1,ANVIL);
        // Raised planters with spreading shade trees break up the rectangular perimeter.
        int tx=a-(r-3),tz=v+r-3,q=tx*tx+tz*tz;
        if(q<=6){
            if(q>2)slab(c,1,STONE_BRICK_SLAB,false);
            if(q==0)c.fill(1,6,OAK_LOG);
            else if(q<3)c.at(1,AZALEA);
            if(q>0&&q<=5)c.leaf(5,OAK_LEAVES);
            if(q>0)c.leaf(6,OAK_LEAVES);
            if(q<=4)c.leaf(7,OAK_LEAVES);
            if(q<2)c.leaf(8,OAK_LEAVES);
        }
        // Pennants strung between four posts. Narrow supports, no ceiling over the plaza.
        if(v==-(r-1)&&a<=6){
            if(a==6){c.fill(1,7,DARK_OAK_FENCE);c.at(8,C9Materials.LANTERN[2]);}
            else{
                slab(c,7,SPRUCE_SLAB,false);
                if(a%2==1)c.at(6,CANVAS[Math.floorMod(u+s.style(),8)]);
            }
        }
    }
    private static void fountain(Column c,int u,int v){
        int a=Math.abs(u),b=Math.abs(v),q=a*a+b*b;
        if(q>12)return;
        if(q>5){
            c.at(1,(a+b)%2==0?MOSSY_STONE_BRICKS:STONE_BRICKS);
            if(a==0||b==0)slab(c,2,STONE_BRICK_SLAB,false);
        }else if(q==0){
            c.fill(1,3,CHISELED_STONE_BRICKS);c.at(4,C9Materials.SKY[2]);
            slab(c,5,STONE_BRICK_SLAB,false);
        }else{c.at(0,PRISMARINE_BRICKS);c.at(1,WATER);}
    }
    private static void stall(Column c,int t,int depth,int index,int style){
        int a=Math.abs(t);
        boolean corner=a==3&&Math.abs(depth)==2;
        if(depth>=0)c.at(0,index%2==0?SPRUCE_PLANKS:OAK_PLANKS);
        if(corner){c.at(1,STRIPPED_SPRUCE_LOG);c.fill(2,4,SPRUCE_FENCE);}
        if(depth==-1&&a<=2){
            c.at(1,a==2?BARREL:SPRUCE_PLANKS);
            if(t==-2)c.at(2,LANTERN);
            else if(t!=1)c.at(2,GOODS[(index+style+(t==2?1:0))%8]);
        }
        if(depth==2){
            if(t==0)c.at(1,BENCH[index%4]);
            if(a==2)c.fill(1,index%2+1,index%3==0?HAY_BLOCK:BARREL);
        }
        int h=5+(a<3?1:0)+(a==0&&index%2==0?1:0);
        Block cloth=(t&1)==0?CANVAS[(index+style)%8]:LINEN;
        c.at(h,cloth);
        if(depth==-2||depth==2){
            c.at(h-1,cloth);
            if(a==0&&h==7)c.at(5,SPRUCE_PLANKS);
            if(depth==-2&&a==2)c.at(h-2,cloth);
        }
        if(a==3&&depth==0)c.at(4,STRIPPED_SPRUCE_LOG);
    }
    private static void guild(Column c,int u,int v){
        int a=Math.abs(u),b=Math.abs(v);
        if(b>4)return;
        c.at(0,a<=2?C9Materials.MASONRY[2]:SPRUCE_PLANKS);
        if(a<=6&&b<=3){
            if(a==6||b==3){
                if(a>=3){
                    c.at(1,STONE_BRICKS);
                    c.fill(2,5,a==3||a==6?STRIPPED_DARK_OAK_LOG:OAK_PLANKS);
                    if(a==4||a==5)c.fill(3,4,GLASS);
                }
                c.at(6,DARK_OAK_PLANKS);
            }
            if(a==5&&v==1){c.at(1,CRAFTING_TABLE);c.at(2,LANTERN);}
            if(a==4&&v==2)c.fill(1,3,BOOKSHELF);
        }
        int roof=7+(7-a)/2;
        if(b<=3&&a<=6)c.fill(7,roof-1,SPRUCE_PLANKS);
        c.at(roof,DEEPSLATE_TILES);
        if((a&1)==0)slab(c,roof+1,DEEPSLATE_TILE_SLAB,false);
        if(a<=2&&v>=-3&&v<=1){
            c.fill(9,12,a==2?DARK_OAK_PLANKS:OAK_PLANKS);
            if(v==-3){
                if(a<=1)c.fill(10,12,SMOOTH_QUARTZ);
                if((u==0&&v==-3)){c.at(11,C9Materials.SKY[2]);c.at(12,BLACKSTONE);}
                if(u==1)c.at(11,BLACKSTONE);
            }
            int h=13+2-Math.max(a,Math.abs(v+1));
            c.fill(13,h,DEEPSLATE_TILES);
            if(h==15){c.at(16,SPRUCE_FENCE);c.at(17,C9Materials.LANTERN[2]);}
        }
        if(a==3&&v==-4){c.at(1,STONE_BRICKS);c.fill(2,6,STRIPPED_SPRUCE_LOG);c.at(7,C9Materials.FRIEZE[2]);}
    }

    // Native trades. Each vendor is created once when their stall is actually loaded.
    static void traders(ServerLevel l,C9World w){
        if(!l.getGameRules().get(GameRules.SPAWN_MOBS))return;
        for(var p:l.players()){
            if(w.livingStreets&&p.isAlive())bough(l,w,p.blockPosition());
            if(!p.isAlive()||Math.abs(p.getY()-w.floor(2))>55)continue;
            var s=w.fields.at(2,p.getBlockX()-w.tree.x(),p.getBlockZ()-w.tree.z());
            if(s==null||s.radius()<19)continue;
            populate(l,w,s);
            if(w.livingStreets){
                var center=w.node(2).offset(s.x(),s.y()+1,s.z());
                visitors(l,w,"square_"+s.x()+"_"+s.z(),center,7,8,0);
            }
        }
    }
    static int populate(ServerLevel l,C9World w,C9Sites.Site s){
        int n=s.radius()-5,added=0;
        var origin=w.node(2).offset(s.x(),s.y(),s.z());
        String prefix="market:"+s.x()+":"+s.z()+":";
        for(int slot=0;slot<4;slot++){
            if(w.state.get(prefix+slot,0)!=0)continue;
            int u=switch(slot){case 0->-8;case 1->8;case 2->-n;default->n;};
            int v=slot<2?-n:0;
            BlockPos at=origin.offset(s.u(1,0)*u+s.v(1,0)*v,1,s.u(0,1)*u+s.v(0,1)*v);
            if(arrive(l,w,at,prefix+slot,slot,null))added++;
        }
        return added;
    }

    private static BlockPos local(BlockPos center,double angle,int u,int v){
        return center.offset((int)Math.round(Math.cos(angle)*u-Math.sin(angle)*v),0,
            (int)Math.round(Math.sin(angle)*u+Math.cos(angle)*v));
    }
    // The two bough bazaars are well above the lowland market's height
    // check. Claims are per stall across visits, players and restarts.
    static int bough(ServerLevel l,C9World w,BlockPos player){
        int d=C9BranchDistricts.siteRadius(2,1);
        int h=C9BranchDistricts.sectionY(2,d)+5;
        if(!w.livingStreets||Math.abs(player.getY()-w.floor(2)-h)>46)return 0;
        var base=w.node(2).above(h);
        double x=player.getX()-base.getX(),z=player.getZ()-base.getZ();
        if(Math.abs(Math.hypot(x,z)-d)>100)return 0;
        double step=Math.TAU/C9BranchDistricts.arms(2),bend=TreeScale.bend(2,d);
        int arm=Math.floorMod((int)Math.round((Math.atan2(z,x)-bend)/step),C9BranchDistricts.arms(2));
        var center=base.offset(C9BranchDistricts.siteX(2,arm,1),0,C9BranchDistricts.siteZ(2,arm,1));
        int count=0;
        if(center.distSqr(player)<=54*54){
            String key="bough_"+arm;
            int occupation=0;
            for(int u:new int[]{-12,12})for(int side:new int[]{-1,1}){
                if(C9Outposts.plot(w.seed,2,arm,u,side)!=C9Outposts.Plot.MARKET)continue;
                for(int bay=0;bay<2;bay++){
                    int slot=(u<0?4:0)+(side<0?2:0)+bay;
                    var at=local(center,arm*step+bend,u+(bay==0?-4:4),side*(bay==0?10:17));
                    // The angle can round a booth back onto a counter.
                    if(arrive(l,w,at,key+":"+slot,occupation,null)||
                        arrive(l,w,local(center,arm*step+bend,u+(bay==0?-5:5),side*(bay==0?10:17)),
                            key+":"+slot,occupation,null))count++;
                    occupation++;
                }
            }
            count+=visitors(l,w,key,center,10,1,arm*step+bend);
        }
        if(w.expeditions.length>2){
            var hall=w.expeditions[2];
            var gate=new BlockPos(w.tree.x()+hall.x(),hall.top()+1,w.tree.z()+hall.z());
            if(gate.distSqr(player)<=42*42){
                for(int slot=0;slot<4;slot++){
                    int u=slot<2?-10:10,v=(slot&1)==0?-7:7;
                    if(arrive(l,w,gate.offset(u*hall.side(),0,v*hall.side()),"hall:"+slot,slot,null))count++;
                }
                count+=visitors(l,w,"hall",gate,2,6,0);
            }
        }
        return count;
    }
    private static boolean open(ServerLevel l,BlockPos at){
        return l.hasChunkAt(at)&&l.getBlockState(at.below()).isSolidRender()
            &&l.getBlockState(at).isAir()&&l.getBlockState(at.above()).isAir();
    }
    private static boolean arrive(ServerLevel l,C9World w,BlockPos at,String key,int slot,String shopper){
        if(w.state.get(key,0)!=0||!open(l,at))return false;
        var type=BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.parse("minecraft:villager"));
        if(!(type.create(l,EntitySpawnReason.STRUCTURE) instanceof Villager trader))return false;
        trader.snapTo(Vec3.atBottomCenterOf(at));
        if(!l.noCollision(trader,trader.getBoundingBox())||!l.getEntities(trader,trader.getBoundingBox()).isEmpty())return false;
        var job=switch(slot){
            case 0->VillagerProfession.FARMER;case 1->VillagerProfession.SHEPHERD;
            case 2->VillagerProfession.FLETCHER;case 3->VillagerProfession.FISHERMAN;
            default->VillagerProfession.NITWIT;
        };
        var data=trader.getVillagerData().withProfession(l.registryAccess(),job);
        if(w.expeditions.length>0)data=data.withType(l.registryAccess(),C9Residents.outfit(2));
        trader.setVillagerData(data);
        trader.setVillagerDataFinalized(true);
        if(shopper==null){
            trader.setVillagerXp(1);
            if(trader.getOffers().isEmpty())return false;
            trader.addTag("c9_vendor");
        }else trader.addTag(shopper);
        trader.setPersistenceRequired();
        if(!l.addFreshEntity(trader))return false;
        w.state.put(key,1);
        return true;
    }
    private static int visitors(ServerLevel l,C9World w,String key,BlockPos center,int x,int z,double angle){
        String tag="c9_browse_"+key;
        int added=0;
        for(int i=0;i<2;i++){
            String claim=tag+":"+i;
            if(w.state.get(claim,0)!=0)continue;
            int sign=i==0?-1:1;
            if(arrive(l,w,local(center,angle,x*sign,z*sign),claim,-1,tag)
                ||arrive(l,w,local(center,angle,x*sign,0),claim,-1,tag)
                ||arrive(l,w,local(center,angle,(x+1)*sign,-z*sign),claim,-1,tag))added++;
        }
        // Occasional short walks for our own customers only. Keep normal AI,
        // trading, panic, sleep and collision handling under vanilla control.
        if(l.getGameTime()%120==0){
            for(var v:l.getEntitiesOfClass(Villager.class,new AABB(center).inflate(21,4,21),t->t.entityTags().contains(tag))){
                if(v.isSleeping()||v.isTrading()||v.getLastHurtByMob()!=null)continue;
                int stop=Math.floorMod((int)(l.getGameTime()/120)+v.getId(),4);
                var dest=local(center,angle,stop<2?-x:x,(stop==0||stop==3)?-z:z);
                if(open(l,dest))v.getBrain().setMemory(MemoryModuleType.WALK_TARGET,new WalkTarget(dest,.54f,1));
            }
        }
        return added;
    }
}
