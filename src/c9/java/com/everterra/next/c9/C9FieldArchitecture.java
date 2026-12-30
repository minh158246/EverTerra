package com.everterra.next.c9;

import static net.minecraft.world.level.block.Blocks.*;
import net.minecraft.world.level.block.Block;
import com.everterra.next.c9.C9Shrines.Column;

/** Detailed 17x17 land landmarks. No custom block entities, biome changes or RNG calls.
 * All ornaments are integrated into the building or landscape.
 * Keep the shared entrance and its testable material samples intact. */
final class C9FieldArchitecture {
    private C9FieldArchitecture(){}
    private static Block named(String path){
        var b=net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(net.minecraft.resources.Identifier.parse("minecraft:"+path));
        if(b==null||b==AIR)throw new IllegalStateException("Missing landmark block "+path);
        return b;
    }
    private static final Block BLUE_WOOL=named("blue_wool"), RED_WOOL=named("red_wool"),
        YELLOW_WOOL=named("yellow_wool"), WHITE_WOOL=named("white_wool"),
        ORANGE_WOOL=named("orange_wool"), BROWN_WOOL=named("brown_wool"),
        PURPLE_STAINED_GLASS=named("purple_stained_glass"), LIGHT_BLUE_STAINED_GLASS=named("light_blue_stained_glass"),
        CYAN_STAINED_GLASS=named("cyan_stained_glass"), RED_TERRACOTTA=named("red_terracotta");
    static void draw(Column c,C9Sites.Site s,int u,int v){
        draw(c,s.id(),u,v,s.style(),true,s.turn());
    }
    static void draw(Column c,int id,int u,int v,int style,boolean field,int turn){
        int a=Math.abs(u),b=Math.abs(v);
        if(a>7||b>7||v<=-6||field&&a==5&&v==-5)return;
        Block stone=C9Materials.MASONRY[id], gem=C9Materials.SKY[id];
        switch(id){
            case 0 -> kiln(c,u,v,stone,gem);
            case 1 -> ossuary(c,u,v,stone,gem);
            case 2 -> market(c,u,v,stone,gem,style);
            case 3 -> rift(c,u,v,stone,gem);
            case 4 -> watch(c,u,v,stone,gem);
            case 5 -> beacon(c,u,v,stone,gem);
            case 6 -> forum(c,u,v,stone,gem);
            case 7 -> camp(c,u,v,stone,gem);
            case 8 -> grove(c,u,v,stone,gem);
            case 9 -> orrery(c,u,v,stone,gem);
        }
        C9FieldPolish.draw(c,id,u,v,style,turn);
    }
    private static void kiln(Column c,int u,int v,Block stone,Block gem){
        int a=Math.abs(u),b=Math.abs(v-2),m=Math.max(a,b);
        if(a<=6&&v>=-4&&v<=6)c.at(0,stone);
        if(m<=5)c.at(1,POLISHED_BLACKSTONE_BRICKS);
        if(m<=4){
            boolean door=a<=1&&v<=1;
            if(m==4&&!door)c.fill(2,5,RED_NETHER_BRICKS);
            if(m==4&&(!door||v>1))c.at(6,POLISHED_BLACKSTONE);
            if(m<=3)c.at(6,RED_NETHER_BRICKS);
            if(a==3&&b==3){c.fill(2,6,POLISHED_BASALT);c.at(5,gem);}
            if(a<=1&&v>=2&&v<=4){c.fill(2,3,stone);c.at(4,SHROOMLIGHT);}
            if(m<=2){if(m==2)c.fill(7,12,RED_NETHER_BRICKS);c.at(13,POLISHED_BLACKSTONE);}
            if(m==1){c.fill(13,16,POLISHED_BASALT);c.at(17,gem);}
        }
        if(a==6&&v==-2){c.fill(1,3,stone);c.at(4,gem);}
        if(a==4&&v==-3)c.at(1,u<0?ANVIL:SMITHING_TABLE);
    }
    private static void ossuary(Column c,int u,int v,Block stone,Block gem){
        int a=Math.abs(u),b=Math.abs(v-1),m=Math.max(a,b);
        if(a<=6&&v>=-4&&v<=6)c.at(0,stone);
        if(a==6&&v%3==0&&v>=-3){c.fill(1,3,DEEPSLATE_BRICKS);c.at(4,SOUL_LANTERN);}
        if(m<=5)c.at(1,POLISHED_BLACKSTONE);
        if(m==4){
            boolean open=v==-3&&a<2;
            if(!open)c.fill(2,5,a==4&&b==4?POLISHED_BASALT:DEEPSLATE_TILES);
            c.at(6,stone);
            if(!open&&(a==0||b==0))c.at(4,gem);
        }
        if(m<=5)c.at(7,DEEPSLATE_TILE_SLAB);
        if(m<=3)c.at(8,DEEPSLATE_TILES);
        if(m<=2)c.at(9,stone);
        if(m==0){c.fill(10,12,POLISHED_BASALT);c.at(13,gem);}
        if(v==3&&a<=2){c.fill(2,3,CHISELED_DEEPSLATE);c.at(4,a==0?CRYING_OBSIDIAN:SOUL_LANTERN);}
    }
    private static void market(Column c,int u,int v,Block stone,Block gem,int style){
        int a=Math.abs(u),b=Math.abs(v);
        if(a<=7&&v>=-4&&v<=6)c.at(0,a<=1?stone:SPRUCE_PLANKS);
        // Two rows of individual stalls, open to the central aisle.
        if(a>=2&&a<=7&&v>=-4&&v<=5){
            int local=a-2, bay=v<=0?0:1, dz=v-(bay==0?-2:3), bb=Math.abs(dz);
            Block cloth=(bay+style+(u<0?1:0))%3==0?BLUE_WOOL:(bay+style)%2==0?RED_WOOL:YELLOW_WOOL;
            if(bb<=2){
                if((local==0||local==4)&&bb==2){c.fill(1,5,STRIPPED_SPRUCE_LOG);c.at(1,stone);c.at(5,DARK_OAK_PLANKS);}
                if(local<=4){
                    int roof=5+(local==1||local==3?1:local==2?2:0);
                    c.at(roof,local%2==0?cloth:WHITE_WOOL);
                    if(bb==2)c.at(roof-1,local%2==0?cloth:WHITE_WOOL);
                }
                if(local==1&&bb<=1)c.at(1,SPRUCE_PLANKS);
                if(local==3&&bb==1)c.at(1,bay==0?BARREL:HAY_BLOCK);
                if(local==4&&dz==0)c.fill(1,2,SPRUCE_TRAPDOOR);
                if(local==0&&bb==2)c.at(3,LANTERN);
            }
        }
        // A small rear timber guild hall, framed by stone, overlooks the avenue.
        if(a<=2&&v>=4&&v<=7){
            if(a==2&&v==7){c.fill(1,5,STRIPPED_DARK_OAK_LOG);c.at(6,stone);}
            if(v==7&&a<=1)c.fill(1,3,SPRUCE_PLANKS);
            if(v>=5)c.at(6+(2-a),DARK_OAK_PLANKS);
            if(v==7&&a==0)c.at(9,gem);
        }
    }
    private static void rift(Column c,int u,int v,Block stone,Block gem){
        int a=Math.abs(u),b=Math.abs(v-1),q=u*u+(v-1)*(v-1);
        if(q<=42)c.at(0,q>=31?OBSIDIAN:stone);
        if(q>=32&&q<=42&&v>=-3)c.at(1,POLISHED_BLACKSTONE_SLAB);
        for(int h=1;h<=14;h++){
            int ring=u*u+(h-7)*(h-7);
            if(b<=1&&ring>=26&&ring<=42)c.at(h,ring>=36?PURPUR_BLOCK:stone);
            if(b==0&&ring>=19&&ring<=25)c.at(h,gem);
            if(b==0&&ring<19&&h>=3)c.at(h,PURPLE_STAINED_GLASS);
        }
        if(a==6&&v>=-2&&v<=4){if(v%3==1){c.fill(1,5,PURPUR_PILLAR);c.at(1,OBSIDIAN);c.at(6,gem);}}
        if(a<=2&&v==4)c.at(1,CHISELED_QUARTZ_BLOCK);
    }
    private static void watch(Column c,int u,int v,Block stone,Block gem){
        int a=Math.abs(u),b=Math.abs(v-1),m=Math.max(a,b);
        if(m<=6)c.at(0,stone);
        if(m<=5)c.at(1,DEEPSLATE_BRICKS);
        if(m==4&&!(v==-3&&a<=1)){
            c.fill(2,7,a==4&&b==4?STRIPPED_DARK_OAK_LOG:POLISHED_ANDESITE);
            if((a==0||b==0)&&v!=-3)c.fill(4,5,LIGHT_BLUE_STAINED_GLASS);
        }
        if(m<=5)c.at(8,DEEPSLATE_TILES);
        if(m==5&&Math.min(a,b)%2==0)c.at(9,DARK_OAK_FENCE);
        if(m==3){if(a==3&&b==3)c.fill(9,15,STRIPPED_DARK_OAK_LOG);
            else if(Math.min(a,b)==0)c.at(12,gem);
            else c.at(10,DARK_OAK_FENCE);}
        if(m<=4)c.at(15,stone);
        if(m<=5)c.at(16+(5-m)/2,DEEPSLATE_TILES);
        if(m<=2)c.at(19+(2-m),POLISHED_BLACKSTONE);
        if(m==0){c.fill(22,23,STRIPPED_DARK_OAK_LOG);c.at(24,gem);}
    }
    private static void beacon(Column c,int u,int v,Block stone,Block gem){
        int a=Math.abs(u),b=Math.abs(v-1),q=a*a+b*b;
        if(q<=45)c.at(0,stone);
        if(q<=32)c.at(1,DARK_PRISMARINE);
        if(q<=24)c.at(2,PRISMARINE_BRICKS);
        // Tapered round lighthouse: changes in section, recessed windows, cornice and glass lantern room.
        for(int h=3;h<=15;h++){
            int outer=h<=6?20:h<=11?16:13,inner=h<=6?10:h<=11?7:4;
            if(q>outer||q<inner)continue;
            if(v<1&&a<=1&&h<=5)continue;
            boolean slit=(h==7||h==8||h==12||h==13)&&(a==0||b==0);
            c.at(h,slit?CYAN_STAINED_GLASS:(h==6||h==11||h==15)?DARK_PRISMARINE:
                (a==b&&a>0)?stone:h>=7&&h<=10?SMOOTH_QUARTZ:PRISMARINE_BRICKS);
        }
        if(q<=25)c.at(16,DARK_PRISMARINE);
        if(q>=15&&q<=25&&((a+b)&1)==0)c.at(17,PRISMARINE_WALL);
        if(q>=6&&q<=13)c.fill(17,21,(a==0||b==0)?PRISMARINE_BRICKS:CYAN_STAINED_GLASS);
        if(q<=2)c.fill(18,20,SEA_LANTERN);
        if(q<=20)c.at(22,DARK_PRISMARINE);
        if(q<=13)c.at(23,PRISMARINE_BRICKS);
        if(q<=5)c.at(24,DARK_PRISMARINE);
        if(q<=1)c.at(25,stone);
        if(q==0){c.fill(26,27,PRISMARINE_BRICKS);c.at(28,gem);}
        if(a==5&&v==-2){c.at(1,u<0?BARREL:CARTOGRAPHY_TABLE);c.at(2,SEA_LANTERN);}
    }
    private static void forum(Column c,int u,int v,Block stone,Block gem){
        int a=Math.abs(u),b=Math.abs(v-1);
        if(a<=7&&b<=6)c.at(0,stone);
        if(a<=6&&b<=5)c.at(1,SMOOTH_QUARTZ);
        if(a<=5&&b<=4)c.at(2,QUARTZ_BRICKS);
        if((a==5&&b%2==0||b==4&&a%2==1)&&b<=4&&a<=5){
            c.at(3,CHISELED_QUARTZ_BLOCK);c.fill(4,8,QUARTZ_PILLAR);c.at(9,CHISELED_QUARTZ_BLOCK);
        }
        if(a<=6&&b<=5){
            c.at(10,stone);c.at(11,SMOOTH_QUARTZ);
            c.at(12+(6-a)/2,RED_TERRACOTTA);
            if(b==5&&a<=5)c.fill(12,11+(6-a)/2,QUARTZ_BRICKS);
            if(b==5&&a<=1)c.at(13,gem);
        }
        if(v==3&&a<=2){c.at(3,stone);if(a==0)c.at(4,gem);}
        if(v==-4&&a<=1)c.at(1,QUARTZ_SLAB);
    }
    private static void camp(Column c,int u,int v,Block stone,Block gem){
        int a=Math.abs(u),b=Math.abs(v);
        if(a<=7&&v>=-4&&v<=6)c.at(0,a<=1?stone:PACKED_MUD);
        if(a>=2&&a<=7&&b<=4){
            int x=a-4;
            if(Math.abs(x)<=2){
                c.at(5-Math.abs(x),u<0?ORANGE_WOOL:BROWN_WOOL);
                if(b==4&&Math.abs(x)==2)c.fill(1,3,JUNGLE_LOG);
                if(b==3&&x==0)c.at(1,HAY_BLOCK);
            }
        }
        if(a==0&&v>=1&&v<=3){c.at(1,stone);c.at(2,SHROOMLIGHT);}
        if(a==4&&v==2)c.at(1,PACKED_MUD);
        if(a==6&&v==5){c.fill(1,5,STRIPPED_JUNGLE_LOG);c.at(6,gem);}
    }
    private static final int[] GROVE_X={-3,3,0,0,1},GROVE_Z={0,1,-3,3,1},GROVE_Y={9,10,8,10,12};
    private static void grove(Column c,int u,int v,Block stone,Block gem){
        int a=Math.abs(u),b=Math.abs(v-1),q=u*u+(v-1)*(v-1),z=v-1;
        if(q<=48)c.at(0,q>=33?stone:MOSS_BLOCK);
        if(q>=32&&q<=43&&((a+b)%3==0)){
            c.at(1,stone);
            if((a+b)%2==0){c.at(2,C9Materials.FRIEZE[8]);c.at(3,gem);}
            else c.at(2,MOSSY_STONE_BRICK_SLAB);
        }
        // Root flare, trunk taper, actual branches spanning from the centre into overlapping blossom lobes.
        if(q<=2)c.fill(1,3,STRIPPED_CHERRY_LOG);
        if(q<=1)c.fill(4,8,CHERRY_LOG);
        if(u==0&&z==0)c.fill(1,11,CHERRY_LOG);
        if(a<=4&&b<=1)c.at(6+Math.max(0,a-2)/2,CHERRY_LOG);
        if(b<=4&&a<=1)c.at(7+Math.max(0,b-2)/2,CHERRY_LOG);
        if(a==3&&b==2){c.fill(1,3,STRIPPED_CHERRY_LOG);c.at(4,gem);}
        for(int y=5;y<=14;y++){
            boolean leaf=false;
            for(int k=0;k<GROVE_X.length;k++){
                double dx=(u-GROVE_X[k])/3.35,dz=(z-GROVE_Z[k])/3.2,dy=(y-GROVE_Y[k])/2.55;
                double n=dx*dx+dz*dz+dy*dy;
                if(n<=.91||n<=1.08&&Math.floorMod(u*31+v*23+y*13+k*17,5)<2){leaf=true;break;}
            }
            // Never erase the wood skeleton inside the canopy.
            if(leaf&&!(q<=1&&y<=8)&&!(u==0&&z==0&&y<=11)
               &&!(a<=4&&b<=1&&y==6+Math.max(0,a-2)/2)&&!(b<=4&&a<=1&&y==7+Math.max(0,b-2)/2))
                c.leaf(y,CHERRY_LEAVES);
        }
        if(q>=16&&q<=24&&v>-3&&a%2==0)c.at(1,FLOWERING_AZALEA);
    }
    private static void orrery(Column c,int u,int v,Block stone,Block gem){
        int a=Math.abs(u),b=Math.abs(v-1),q=a*a+b*b;
        if(q<=49)c.at(0,q>=36?CHISELED_QUARTZ_BLOCK:stone);
        if(q>=30&&q<=49&&((a+b)&1)==0)c.at(1,stone);
        if(q<=4)c.fill(1,3,POLISHED_BLACKSTONE);
        if(q<=1)c.fill(4,5,C9Materials.FRIEZE[9]);
        // Supported star globe with dark core and translucent gemstone shell.
        for(int h=5;h<=10;h++){
            double r=q+(h-7.5)*(h-7.5);
            if(r<=7.0)c.at(h,r<=2.0?gem:r>=4.0?PURPLE_STAINED_GLASS:AMETHYST_BLOCK);
        }
        for(int h=2;h<=15;h++){
            int r=q+(h-8)*(h-8);
            if((a==0||b==0)&&r>=33&&r<=51)c.at(h,(h%5==0&&(a<=1||b<=1))?gem:C9Materials.FRIEZE[9]);
            if(Math.abs(a-b)<=1&&r>=25&&r<=31)c.at(h,h%4==0?gem:AMETHYST_BLOCK);
        }
        if(q>=41&&q<=49&&(a==0||b==0)){c.fill(1,5,stone);c.at(6,gem);}
        if(q==0)c.at(16,gem);
    }

}
