package com.everterra.next.worldgen;

import com.everterra.next.mining.OlympianStatues;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import java.util.*;

/** Original Hellenic monumental sanctuaries. Structures are carved into their seed-owned summit terraces.
 * Every chunk writes its own columns, including the multiblock statues. Architecture and chest placements are deterministic. */
public final class OlympusTemples {
    private OlympusTemples(){}
    public static final String[] IDS={"pantheon","athena","poseidon","apollo","hera","chaos","chronos"};
    public static final String[] NAMES={"Grand Olympian Pantheon","Citadel of Athena","Oracle of the Earthshaker","Theatre of Apollo and Hermes","Tholos of Hera and Hestia","Primordial Sanctum of Chaos","Citadel of Primordial Time, Chronos"};
    private record Chest(int x,int y,int z,String loot){}
    public record Statue(int x,int y,int z,OlympianStatues.God god,Direction facing){}
    private record Hall(int cx,int cz,int rx,int rz,int shaft,int top,int roofRise,int base,int roofType){}
    private static final class Palette {
        static Block b(String n){return BuiltInRegistries.BLOCK.getValue(Identifier.parse("minecraft:"+n));}
        static final BlockState DARK=Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState(), OBSIDIAN=Blocks.OBSIDIAN.defaultBlockState(), CRYING=Blocks.CRYING_OBSIDIAN.defaultBlockState(), AMETHYST=Blocks.AMETHYST_BLOCK.defaultBlockState(), DEEP=Blocks.DEEPSLATE_BRICKS.defaultBlockState(), BASALT=Blocks.POLISHED_BASALT.defaultBlockState(), BLACK=Blocks.BLACKSTONE.defaultBlockState(),
            MARBLE=b("smooth_quartz").defaultBlockState(), QUARTZ=b("quartz_block").defaultBlockState(), PILLAR=b("quartz_pillar").defaultBlockState(),
            CHISEL=b("chiseled_quartz_block").defaultBlockState(), CALCITE=Blocks.CALCITE.defaultBlockState(), DIORITE=b("polished_diorite").defaultBlockState(),
            TUFF=Blocks.TUFF.defaultBlockState(), STONE=b("smooth_stone").defaultBlockState(),
            AMBER=b("yellow_terracotta").defaultBlockState(), CORAL=b("red_terracotta").defaultBlockState(), INDIGO=b("blue_terracotta").defaultBlockState(),
            TEAL=b("cyan_terracotta").defaultBlockState(), LILAC=b("purple_terracotta").defaultBlockState(), WHITE=b("white_terracotta").defaultBlockState(),
            COPPER=b("waxed_exposed_cut_copper").defaultBlockState(), VERDIGRIS=b("waxed_oxidized_cut_copper").defaultBlockState(), PRISM=b("dark_prismarine").defaultBlockState(),
            LIGHT=Blocks.SEA_LANTERN.defaultBlockState(), FIRE=Blocks.SHROOMLIGHT.defaultBlockState(), AIR=Blocks.AIR.defaultBlockState(),
            CHEST=Blocks.CHEST.defaultBlockState(), WATER=Blocks.WATER.defaultBlockState();
        static BlockState color(int kind){return switch(kind){case 1->INDIGO;case 2->TEAL;case 3->CORAL;case 4->LILAC;default->INDIGO;};}
        static BlockState roof(int kind){return switch(kind){case 1->INDIGO;case 2->VERDIGRIS;case 3->COPPER;case 4->LILAC;default->PRISM;};}
    }
    public static void register(){
        CommandRegistrationCallback.EVENT.register((dispatcher,access,env)->{
            var locate=Commands.literal("locate");
            for(int i=0;i<IDS.length+1;i++){final int kind=Math.min(i,IDS.length-1);String command=i==IDS.length?"cronus":IDS[kind];
                locate.then(Commands.literal(command).executes(ctx->{
                    var source=ctx.getSource();var s=nearest(source.getLevel(),BlockPos.containing(source.getPosition()),kind,131072);
                    if(s==null){source.sendFailure(Component.literal("No accessible "+NAMES[kind]+" in the search area."));return 0;}
                    int approach=s.z()+Math.max(8,s.rz()-3);
                    source.sendSuccess(()->Component.literal(NAMES[kind]+" entrance at ["+s.x()+", "+(s.y()+3)+", "+approach+"]"),false);return 1;
                }));
            }
            dispatcher.register(Commands.literal("everterra").then(Commands.literal("olympus").then(locate)));
        });
    }
    private record Cell(int x,int z,long d){}
    public static OlympusRegion.Site nearest(ServerLevel l,BlockPos origin,int kind,int radius){
        if(!PlanetTerrainDensity.usesOlympus(l.getChunkSource().getGenerator()))return null;
        var m=OlympusRegion.model(l);int span=OlympusRegion.REGION_SPACING;
        long best=(long)radius*radius;var list=new ArrayList<Cell>();OlympusRegion.Site result=null;
        for(int z=Math.floorDiv(origin.getZ()-radius,span);z<=Math.floorDiv(origin.getZ()+radius,span);z++)
            for(int x=Math.floorDiv(origin.getX()-radius,span);x<=Math.floorDiv(origin.getX()+radius,span);x++){
                long dx=Math.max(0,Math.abs((long)x*span+span/2-origin.getX())-span/2),dz=Math.max(0,Math.abs((long)z*span+span/2-origin.getZ())-span/2),d=dx*dx+dz*dz;
                if(d<best)list.add(new Cell(x,z,d));
            }
        list.sort(Comparator.comparingLong(Cell::d));
        for(var c:list){if(c.d>=best)break;
            if(kind>=0&&m.templeKind(c.x,c.z)!=kind)continue;
            for(var s:m.sites(c.x,c.z)){if(kind>=0&&s.kind()!=kind)continue;
                long dx=(long)s.x()-origin.getX(),dz=(long)s.z()-origin.getZ(),d=dx*dx+dz*dz;
                if(d<best&&l.getWorldBorder().isWithinBounds(new BlockPos(s.x(),s.y(),s.z()))){best=d;result=s;}
            }
        }return result;
    }
    /** Nearest distinct sacred complexes, in kind order. Each occupies a separate massif. */
    public static List<OlympusRegion.Site> catalog(ServerLevel level,BlockPos origin,int radius){
        var out=new ArrayList<OlympusRegion.Site>();
        for(int kind=0;kind<IDS.length;kind++){var s=nearest(level,origin,kind,radius);if(s!=null)out.add(s);}
        return List.copyOf(out);
    }
    private static List<Hall> halls(OlympusRegion.Site s){
        if(s.kind()>=5)return List.of();
        if(s.kind()==0)return List.of(new Hall(0,-2,30,25,18,27,11,3,0),
             new Hall(-42,1,12,18,12,21,6,2,1),new Hall(42,1,12,18,12,21,6,2,2));
        return List.of(new Hall(0,-1,Math.min(32,s.rx()-6),Math.min(19,s.rz()-6),17,26,9,3,s.kind()));
    }
    public static List<BlockPos> chestPositions(OlympusRegion.Site s){return chests(s).stream().map(c->new BlockPos(s.x()+c.x,s.y()+c.y,s.z()+c.z)).toList();}
    public static List<String> chestLoot(OlympusRegion.Site s){return chests(s).stream().map(Chest::loot).toList();}
    private static List<Chest> chests(OlympusRegion.Site s){
        String id="olympus_"+IDS[s.kind()];
        if(s.kind()==5)return List.of(new Chest(-13,1,-40,id),new Chest(-60,2,-4,"olympus_materials"),new Chest(60,2,-4,"olympus_materials"),new Chest(-20,1,43,"olympus_materials"));
        if(s.kind()==6)return List.of(new Chest(-12,1,-35,id),new Chest(-52,4,-8,"olympus_materials"),new Chest(52,4,-8,"olympus_materials"),new Chest(-16,1,37,"olympus_materials"));
        if(s.kind()==0)return List.of(new Chest(0,4,-9,id),new Chest(-15,4,-9,"olympus_materials"),new Chest(15,4,-9,"olympus_materials"),
            new Chest(-42,3,-1,"olympus_materials"),new Chest(42,3,-9,"olympus_materials"));
        return List.of(new Chest(0,4,s.kind()==4?9:1,id),new Chest(-13,4,0,"olympus_materials"),new Chest(13,4,0,"olympus_materials"));
    }
    public static List<Statue> statues(OlympusRegion.Site s){
        var z=Direction.SOUTH;var e=Direction.EAST;var w=Direction.WEST;
        if(s.kind()==5)return List.of(new Statue(0,5,-42,OlympianStatues.God.CHAOS,z),new Statue(-28,1,-42,OlympianStatues.God.CHRONOS,z),
            new Statue(-60,2,-12,OlympianStatues.God.ZEUS,e),new Statue(60,2,-12,OlympianStatues.God.POSEIDON,w),new Statue(20,2,43,OlympianStatues.God.HADES,Direction.NORTH));
        if(s.kind()==6)return List.of(new Statue(0,5,-38,OlympianStatues.God.CHRONOS,z));
        if(s.kind()==0)return List.of(
            new Statue(-4,5,-14,OlympianStatues.God.ZEUS,z),new Statue(4,5,-14,OlympianStatues.God.HERA,z),
            new Statue(-14,5,-13,OlympianStatues.God.ATHENA,e),new Statue(14,5,-13,OlympianStatues.God.POSEIDON,w),
            new Statue(-14,5,-7,OlympianStatues.God.APOLLO,e),new Statue(14,5,-7,OlympianStatues.God.HERMES,w),
            new Statue(-14,5,-1,OlympianStatues.God.HESTIA,e),new Statue(14,5,-1,OlympianStatues.God.ARES,w),
            new Statue(-14,5,5,OlympianStatues.God.ARTEMIS,e),new Statue(14,5,5,OlympianStatues.God.HEPHAESTUS,w),
            new Statue(-14,5,11,OlympianStatues.God.APHRODITE,e),new Statue(14,5,11,OlympianStatues.God.DEMETER,w),
            new Statue(-42,4,-7,OlympianStatues.God.HADES,z),new Statue(42,4,-10,OlympianStatues.God.DIONYSUS,z));
        return switch(s.kind()){
            case 1->List.of(new Statue(0,5,-7,OlympianStatues.God.ATHENA,z));
            case 2->List.of(new Statue(0,5,-7,OlympianStatues.God.POSEIDON,z));
            case 3->List.of(new Statue(-11,5,-7,OlympianStatues.God.APOLLO,z),new Statue(11,5,-7,OlympianStatues.God.HERMES,z));
            default->List.of(new Statue(-11,5,-7,OlympianStatues.God.HERA,z),new Statue(11,5,-7,OlympianStatues.God.HESTIA,z));
        };
    }
    private static boolean within(int x,int z,int rx,int rz){return Math.abs(x)<=rx&&Math.abs(z)<=rz;}
    private static BlockState mosaic(int x,int z,int kind){
        int ax=Math.abs(x),az=Math.abs(z);
        if(Math.abs(ax-az)<=1&&ax<12&&az<12)return Palette.AMBER;
        if((ax==8||az==8)&&ax<=8&&az<=8)return Palette.color(kind);
        if((ax==10||az==10)&&ax<=10&&az<=10)return Palette.CHISEL;
        if((ax<3||az<3)&&Math.floorMod(x+z,7)==0)return Palette.color(kind);
        if(Math.floorMod(x,8)==0||Math.floorMod(z,8)==0)return Palette.DIORITE;
        return (Math.floorMod(x+z,8)==0)?Palette.QUARTZ:Palette.MARBLE;
    }
    // Ensure every visible structural column is rooted in the stylobate, with gold-colored capitals and fluted profiles.
    private static int gridDistance(int a,int start,int end,int step){
        if(a<start)return start-a;if(a>end)return a-end;
        int n=Math.floorMod(a-start,step);return Math.min(n,step-n);
    }
    private static BlockState hall(Hall h,int x,int y,int z,int kind){
        int lx=x-h.cx,lz=z-h.cz,ax=Math.abs(lx),az=Math.abs(lz);
        int rx=h.rx,rz=h.rz,b=h.base,beam=h.top;
        if(ax>rx+3||az>rz+3||y<0||y>beam+h.roofRise+5)return null;
        // Three stepped continuous courses with a patterned upper pavement.
        if(y<=b){
            int inset=y==0?0:y==1?1:y==2?2:3;
            if(ax<=rx+2-inset&&az<=rz+2-inset){
                if(y==b)return mosaic(lx,lz,kind);
                return y==1?Palette.CHISEL:Palette.MARBLE;
            }
        }
        int side=rx-4,end=rz-4,spacing=h.rx>20?8:6,smallRadius=h.rx>20?2:1;
        int dX=Math.abs(ax-side),dZ=Math.abs(az-end);
        int gX=gridDistance(lx,-side,side,spacing),gZ=gridDistance(lz,-end,end,spacing);
        double col=Math.min(Math.hypot(dX,gZ),Math.hypot(dZ,gX));
        // Corner columns are not omitted when the final span is irregular.
        col=Math.min(col,Math.hypot(dX,dZ));
        int cap=smallRadius+1;
        if(y>b&&y<=beam-2){
            if(y==b+1&&col<=cap+.2)return Palette.DIORITE;
            if(y==b+2&&col<=cap)return Palette.CHISEL;
            if(y==beam-4&&col<=smallRadius+.35)return Palette.AMBER;
            if((y==beam-3||y==beam-2)&&col<=cap+.1)return y==beam-3?Palette.CHISEL:Palette.MARBLE;
            if(col<=smallRadius+.25)return (Math.floorMod(lx+lz,4)==0&&col>=smallRadius-.6)?Palette.CALCITE:Palette.PILLAR;
        }
        // Sanctuary side wall set well behind the colonnade; high open arch slots and a monumental central portal.
        if(h.rx>20&&y>b&&y<=beam-3){
            int ix=rx-12,iz=rz-9;
            if((ax==ix&&az<=iz)||(lz==-iz&&ax<=ix)||(lz==iz&&ax<=ix)){
                boolean door=lz==iz&&ax<=5&&y<=b+11;
                boolean window=ax==ix&&Math.floorMod(lz+iz,10)>=3&&Math.floorMod(lz+iz,10)<=6&&y>=b+8&&y<=b+15;
                if(!door&&!window){
                    boolean lamp=(y==b+6||y==b+12||y==b+18)&&((ax==ix&&Math.floorMod(lz+iz,7)<=1)||(lz==-iz&&Math.floorMod(lx+ix,7)<=1));
                    if(lamp)return Palette.LIGHT;
                    if(y==b+1||y==beam-3)return Palette.AMBER;
                    if(y==b+4||y==beam-6)return Palette.CHISEL;
                    return Math.floorMod(lx+lz+y,8)==0?Palette.CALCITE:Palette.MARBLE;
                }
            }
            if(lz==iz&&ax>=5&&ax<=6&&y<=b+13)return y==b+13?Palette.AMBER:Palette.PILLAR;
        }
        // Entablature: a structured architrave, colored triglyphs, cornice and tiny inset lights.
        if(ax<=rx+1&&az<=rz+1&&y>=beam-1&&y<=beam+2){
            boolean rim=ax>=rx-1||az>=rz-1;
            if(rim||y==beam+2){
                if(y==beam)return (Math.floorMod(lx+lz,5)<=1)?Palette.AMBER:Palette.color(kind);
                if(y==beam-1&&Math.floorMod(lx+lz,8)==0)return Palette.LIGHT;
                return y==beam+1?Palette.CHISEL:Palette.MARBLE;
            }
        }
        // Hollow gabled roof, with terracotta/copper tiles, contrasting ridge and front/rear pediments.
        int roofBase=beam+3;int ridge=roofBase+h.roofRise;
        if(ax<=rx+2&&az<=rz+1){
            int slope=roofBase+(int)Math.round(h.roofRise*(1-ax/(double)(rx+2)));
            if(y==slope||y==slope+1){
                if(ax>=rx||az>=rz||ax==0)return Palette.AMBER;
                return Math.floorMod(lz+lx,9)==0?Palette.CHISEL:Palette.roof(h.roofType);
            }
            if(az>=rz-1&&y>=roofBase&&y<slope){
                if(y==roofBase||Math.abs(y-(slope-1))<=1)return Palette.MARBLE;
                // Triangular tympanum with relief-like golden sun and alternating colored panels.
                int d= Math.abs(lx)+Math.abs(y-(roofBase+Math.max(2,h.roofRise/2)));
                if(d<=2)return Palette.AMBER;
                return Math.floorMod(lx,5)==0?Palette.CHISEL:Palette.color(kind);
            }
            if(y==ridge+2&&ax==0&&az>=rz-2)return Palette.AMBER;
        }
        return null;
    }
    private static boolean footprint(OlympusRegion.Site site,int x,int z){
        int ax=Math.abs(x),az=Math.abs(z);
        if(site.kind()==5)return bossArenaInterior(5,x,z)||Math.hypot(x/1.48,z)<=51&&ax<=site.rx()&&az<=site.rz()-1||ax<=8&&z>=0&&z<=site.rz();
        if(site.kind()==6)return bossArenaInterior(6,x,z)||ax<=site.rx()-3&&az<=site.rz()-2&&ax+az<site.rx()+site.rz()-9;
        // Keep the original shrine footprint, joining the new open court
        // by a broad processional avenue. No duplicate summit structure.
        if(site.kind()==0||site.kind()==2){
            int rx=site.kind()==0?57:39,rz=site.kind()==0?35:24;
            if(OlympianMiniBossSites.courtFootprint(site.kind(),x,z))return true;
            if(ax<=rx-2&&az<=rz-2&&ax+az<rx+rz-10)return true;
            return ax<=9&&z>=0&&z<=rz;
        }
        // An intentional courtyard, with unpaved natural corners at the perimeter.
        if(ax<=site.rx()-2&&az<=site.rz()-2&&ax+az<site.rx()+site.rz()-10)return true;
        return ax<=9&&z>=0&&z<=site.rz();
    }

    /** Flat, unobstructed primary duel spaces; all permanent features stand
     * beyond these bounds. Temple footprints and terraces are unchanged. */
    public static int bossArenaHalfWidth(int kind){return kind==5?52:kind==6?46:0;}
    public static int bossArenaHalfDepth(int kind){return kind==5?37:kind==6?34:0;}
    public static boolean bossArenaInterior(int kind,int x,int z){
        return (kind==5||kind==6)&&within(x,z,bossArenaHalfWidth(kind),bossArenaHalfDepth(kind));
    }
    public static int bossArenaAltarZ(int kind){return 0;}
    public static int bossArenaSpawnZ(int kind){return kind==5||kind==6?-12:0;}

    private static BlockState bossArenaPavement(int kind,int x,int z){
        int ax=Math.abs(x),az=Math.abs(z),hw=bossArenaHalfWidth(kind),hd=bossArenaHalfDepth(kind);
        double r=Math.hypot(x,z),theta=Math.atan2(z,x),edge=Math.min(hw-ax,hd-az);
        if(kind==5){
            // Broken orbital inlays and subdued stellar tiles, all full-height
            // pavement blocks. No hazard or warning indicator is implied.
            if(edge==0)return Math.floorMod(x+z,11)==0?Palette.LIGHT:Palette.CRYING;
            if(edge<=1)return Palette.DEEP;
            if((Math.abs(r-10)<.6||Math.abs(r-21)<.65)&&Math.abs(Math.sin(theta*4+.4))>.28)return Palette.CRYING;
            if(r<5&&Math.abs(Math.sin(theta*4))<.12)return Palette.AMETHYST;
            if(r>6&&r<20&&Math.floorMod(x*7+z*11,73)==0)return Palette.AMETHYST;
            return Math.floorMod(x+z,9)==0?Palette.DEEP:Palette.DARK;
        }
        // Quiet, engraved bronze clockwork language: deep stone tiles,
        // twelve short inlaid hour marks and a flush, non-obstructing rim.
        if(edge==0)return Math.floorMod(x+z,10)==0?Palette.LIGHT:Palette.COPPER;
        if(edge<=1)return Palette.TUFF;
        if(Math.abs(r-22)<.75&&Math.abs(Math.sin(theta*6))<.24)return Palette.COPPER;
        if(Math.abs(r-13)<.55||r<5&&Math.abs(ax-az)<=1)return Palette.TUFF;
        if(Math.abs(r-6)<.65)return Palette.COPPER;
        return Math.floorMod(x,9)==0||Math.floorMod(z,9)==0?Palette.TUFF:Palette.DEEP;
    }

    /** Primordial open-air amphitheatre. Keep the original elliptical
     * cosmic ring and entrance; monumental shrine is behind the duelling
     * floor, not in it. */
    private static BlockState chaos(int x,int y,int z){
        double r=Math.hypot(x/1.48,z);
        int ax=Math.abs(x),az=Math.abs(z);
        double theta=Math.atan2(z,x/1.48);
        if(bossArenaInterior(5,x,z))return y==0?bossArenaPavement(5,x,z):null;
        if(y==0&&r<=51&&ax<=75&&az<=49){
            if(Math.abs(r-49)<1.2||Math.abs(r-43)<1.3)return Palette.CRYING;
            if(Math.abs(Math.sin(theta*6))<.06&&r>=12)return Palette.AMETHYST;
            if(ax<=4&&z>=38)return Math.floorMod(z,6)==0?Palette.AMETHYST:Palette.DEEP;
            if(Math.floorMod(x+z,11)==0)return Palette.DEEP;
            return Palette.DARK;
        }
        // Recessed rear shrine on broad terraced steps. Its portal remains
        // immense and frames Chaos but is entirely outside centre combat.
        if(y>=1&&y<=4&&ax<=11-y&&z>=-47+y/2&&z<=-38-y/2)
            return ax==11-y||z==-38-y/2?Palette.CRYING:y==4?Palette.AMETHYST:Palette.OBSIDIAN;
        if(y==1&&((Math.abs(ax-60)<=5&&Math.abs(z+12)<=5)||(Math.abs(x-20)<=6&&Math.abs(z-43)<=4)))return Palette.DEEP;
        if(r>=43&&r<=53){
            double nearest=100;int index=0;
            for(int i=0;i<12;i++){if(i==3||i==9)continue;double a=i*Math.TAU/12;double d=Math.hypot(x-1.48*48*Math.cos(a),z-48*Math.sin(a));if(d<nearest){nearest=d;index=i;}}
            int height=42+(index%3)*6;
            if(y>=1&&y<=height){
                double rad=y<4?4.0:y>height-3?3.2:2.6;
                if(nearest<=rad)return y==height||y==3?Palette.CRYING:nearest>rad-.8?Palette.DEEP:Palette.OBSIDIAN;
            }
        }
        if(y>=37&&y<=40&&Math.abs(r-48)<1.7&&Math.cos(theta*3)>-.75)return y==39?Palette.AMETHYST:Palette.DARK;
        if(y>=47&&y<=49&&Math.abs(r-48)<1.15&&Math.cos(theta*3)>.16)return y==49?Palette.CRYING:Palette.DEEP;
        if(Math.abs(z+45)<=2&&ax<=15&&y>=5&&y<=36){
            double d=Math.hypot(x,y-20);
            if(Math.abs(d-13.5)<1.5)return y%5==0?Palette.AMETHYST:Palette.OBSIDIAN;
            if(ax>=12&&ax<=15&&y<=20)return y%5==0?Palette.CRYING:Palette.DEEP;
        }
        if(z>=45&&z<=49&&ax<=14&&y>=1&&y<=24){
            if(ax>=10&&ax<=14)return y%4==0?Palette.CRYING:Palette.DARK;
            if(y>=19&&y<=23&&ax<=11)return y==21?Palette.AMETHYST:Palette.DEEP;
        }
        // Segmented observation benches beyond both side edges.
        if(ax>=54&&ax<=56&&az<=20&&Math.floorMod(z+2,10)<7&&y>=1&&y<=(ax==56?2:1))
            return y==2?Palette.CRYING:Palette.DEEP;
        return null;
    }

    /** Titan fortress, now a broad open military arena surrounded by the
     * original cyclopean outer walls, gate towers, galleries and a high
     * rear throne sanctuary. */
    private static BlockState cronus(int x,int y,int z){
        int ax=Math.abs(x),az=Math.abs(z);
        if(bossArenaInterior(6,x,z))return y==0?bossArenaPavement(6,x,z):null;
        if(y==0&&ax<=62&&az<=40&&ax+az<97){
            if(Math.abs(ax-57)<1||Math.abs(az-37)<1)return Palette.COPPER;
            if(ax<=5&&z>=35)return Math.floorMod(z,6)==0?Palette.COPPER:Palette.STONE;
            if(Math.floorMod(x,8)==0||Math.floorMod(z,8)==0)return Palette.TUFF;
            return Palette.DEEP;
        }
        // Rear shrine floor, with two courses of descending steps.
        if(y>=1&&y<=4&&ax<=13-y&&z>=-40&&z<=-35-(y-1)/2){
            boolean edge=ax==13-y||z==-35-(y-1)/2;return edge?Palette.COPPER:y==4?Palette.TUFF:Palette.DARK;
        }
        // Recessed Chronos shrine. Open the wall in front of the physical
        // sculpture; the rear remains a dark bronze frame outside the duel floor.
        if(ax<=8&&z>=-41&&z<=-35&&y>=1&&y<=19){
            if(z==-41||ax>=7||y>=17)return y==17||ax==7?Palette.COPPER:Palette.DEEP;
            if(y<=4&&z<=-36)return y==4?Palette.TUFF:Palette.DARK;
            return Palette.AIR;
        }
        // Cyclopean outer walls, towering antique-bronze buttresses and crenellations.
        if(y>=1&&y<=19&&((ax>=57&&ax<=60&&az<=39)||(az>=36&&az<=39&&ax<=60))){
            if(z>0&&ax<=10&&y<=16)return null;
            if(y==19&&Math.floorMod(x+z,4)>1)return null;
            if(y==17||y==18)return Palette.COPPER;
            if(Math.floorMod(ax+az,12)==0&&y<=16)return Palette.BASALT;
            return Math.floorMod(x+z+y,7)==0?Palette.TUFF:Palette.DEEP;
        }
        int dist=Math.min(Math.max(Math.abs(ax-55),Math.abs(az-35)),Math.max(Math.abs(ax-15),Math.abs(z-39)));
        if(y>=1&&y<=35){
            int towerWidth=y>=33?3:y>=29||z>=35?4:5;
            if(dist<=towerWidth){
                if(y==35&&Math.floorMod(x+z,3)==0)return null;
                if(dist==towerWidth||y<=2||y>=27||y==12||y==22)
                    return y==10||y==21||y==30||y==34?Palette.COPPER:Math.floorMod(x+z+y,9)==0?Palette.TUFF:Palette.DEEP;
                if(y%7==0)return Palette.TUFF;
            }
        }
        if(ax<=15&&z>=36&&z<=40&&y>=16&&y<=28){
            double d=Math.hypot(x,(y-17)*1.15);
            if(Math.abs(d-12)<1.6||y>=25&&ax<=12)return y==25||y==27?Palette.COPPER:Palette.DEEP;
            if(y>=22&&ax<=2)return Palette.AMBER;
        }
        // Flanking elongated galleries and high stepped copper roofs.
        if(ax>=48&&ax<=55&&az<=21){
            if(y>=1&&y<=3)return y==3?Palette.TUFF:Palette.DARK;
            if(y>=4&&y<=21){
                double col=Math.hypot(Math.min(Math.abs(ax-49),Math.abs(ax-54)),gridDistance(z,-18,18,9));
                if(col<=2)return y>=19||y<=5?Palette.COPPER:Palette.BASALT;
                if(ax==55&&z%7!=0)return y==8||y==18?Palette.COPPER:Palette.DEEP;
            }
            if(y>=22&&y<=26&&az<=22&&(y<=24||ax>=50&&ax<=53))return y==23?Palette.COPPER:Palette.DEEP;
        }
        // Tiered spectator benches, far outside the arena rectangle.
        if(ax>=47&&ax<=48&&az<=19&&Math.floorMod(z+1,9)<7&&y>=1&&y<=(ax==48?2:1))
            return y==2?Palette.COPPER:Palette.TUFF;
        // Rear ceremonial screen: fluted black ribs and warm lights set
        // around the high statue, with stair-stepped copper crown above.
        if(z>=-40&&z<=-35&&ax<=29){
            if(y>=5&&y<=31){
                double col=Math.hypot(gridDistance(x,-24,24,12),Math.abs(z+37));
                if(col<=2.0&&ax>=12)return y<=7||y>=28?Palette.COPPER:Palette.BASALT;
                if(z==-40){if((y==12||y==18||y==24)&&Math.floorMod(x+z,7)<2)return Palette.FIRE;
                    if(y%6==0)return Palette.COPPER;return Palette.DEEP;}
            }
            if(z==-39&&ax<=12&&y>=20&&y<=33){
                double outer=Math.hypot(x+2,y-26),inner=Math.hypot(x+5.5,y-28);
                if(outer<=9&&inner>=6.2)return Palette.COPPER;
                if(Math.abs(outer-10)<.9)return Palette.TUFF;
            }
            if(y>=30&&y<=33)return y==31?Palette.COPPER:Palette.DEEP;
            int roof=34+(int)Math.round(13*(1-ax/30.0));
            if(y==roof||y==roof+1)return ax==0||z==-35?Palette.COPPER:Palette.DARK;
            if(y>=34&&y<roof&&(z==-40||z==-35))return Math.abs(y-roof)<2?Palette.COPPER:Palette.DEEP;
            if(ax<=3&&y>=48&&y<=50)return y==50?Palette.AMBER:Palette.COPPER;
        }
        return null;
    }
    /** Acropolis-inspired marble sanctuary: stepped stylobate, deep six-column
     * pronaos, peristyle and clerestory cella, with a polychrome owl pediment.
     * Two lower Ionic-like stoas frame the entrance instead of a fortified box. */
    private static BlockState athena(int x,int y,int z){
        int ax=Math.abs(x),az=Math.abs(z);
        // The paved precinct has a corner-cut outline and a meander-like border.
        if(y==0&&ax<=37&&az<=23&&ax+az<=56){
            if(ax>=36||az>=22)return Math.floorMod(x+z,5)<2?Palette.INDIGO:Palette.CHISEL;
            if(ax<=11&&z>=12)return Math.floorMod(x+z,9)==0?Palette.AMBER:Palette.MARBLE;
            return Math.floorMod(x,7)==0||Math.floorMod(z,7)==0?Palette.DIORITE:Palette.MARBLE;
        }
        // Three solid, projecting courses rise toward the portico; broad stair
        // treads and true stair nosings carry the entrance all the way to y=4.
        if(y>=1&&y<=3&&ax<=28-y&&z>=-21+y&&z<=17-y){
            if(y==3)return mosaic(x,z,1);
            return y==2?Palette.CHISEL:Palette.MARBLE;
        }
        if(ax<=11&&z>=14&&z<=23&&y>=1&&y<=3){
            int tread=z<=16?3:z<=19?2:1;
            if(y<=tread){
                if(y==tread&&(z==16||z==19||z==23))
                    return Blocks.QUARTZ_STAIRS.defaultBlockState().setValue(StairBlock.FACING,Direction.NORTH);
                return y==tread?Palette.MARBLE:Palette.DIORITE;
            }
        }
        // Six immense Doric columns on both ends; the side colonnades create
        // genuine walkable ambulatories, not engaged columns applied to a wall.
        double front=Math.hypot(Math.min(Math.abs(ax-7),Math.min(Math.abs(ax-15),Math.abs(ax-23))),Math.min(Math.abs(z-13),Math.abs(z+17)));
        double side=Math.hypot(Math.abs(ax-23),gridDistance(z,-17,13,10));
        double c=Math.min(front,side);
        if(y>=4&&y<=24){
            double radius=y<=5||y>=23?2.8:y==6||y==22?2.3:2.0;
            if(c<=radius){
                if(y==4||y==24)return Palette.MARBLE;
                if(y==5||y==23)return Palette.CHISEL;
                if(y==22)return Palette.AMBER;
                return c>1.35&&(x+z)%2==0?Palette.CALCITE:Palette.PILLAR;
            }
        }
        // Inner cella with a 13-block-high portal, side window bays, mouldings
        // and a broad, unobstructed central processional axis toward the statue.
        if(y>=4&&y<=22&&((ax==18&&z>=-14&&z<=7)||(z==-14||z==7)&&ax<=18)){
            boolean portal=z==7&&ax<=5&&y<=18;
            boolean aperture=ax==18&&Math.floorMod(z+14,8)>=2&&Math.floorMod(z+14,8)<=5&&y>=11&&y<=19;
            if(!portal&&!aperture){
                if(y==4||y==21)return Palette.AMBER;
                if(y==8||y==20)return Palette.CHISEL;
                if(ax==18&&Math.floorMod(z+14,8)==0)return Palette.PILLAR;
                if(z==-14&&ax<=14&&y>=10&&y<=19){
                    double shield=Math.hypot(x/1.5,y-14.5);
                    if(shield<4.6)return shield>3.4||ax<=1?Palette.AMBER:Palette.INDIGO;
                    if(Math.abs(ax-11)<=1&&y>=11&&y<=18)return y==15?Palette.LIGHT:Palette.COPPER;
                }
                return Math.floorMod(x+3*z+y,11)==0?Palette.CALCITE:Palette.MARBLE;
            }
        }
        // Subtly ribbed portal jambs, internal columns and suspended light beams.
        if(z>=7&&z<=8&&ax>=6&&ax<=7&&y>=4&&y<=20)return y>=19?Palette.CHISEL:y==5?Palette.AMBER:Palette.PILLAR;
        if(z>=7&&z<=8&&ax<=7&&y>=19&&y<=20)return y==20?Palette.AMBER:Palette.CHISEL;
        double inner=Math.hypot(Math.abs(ax-10),gridDistance(z,-10,2,6));
        if(y>=4&&y<=22&&inner<=((y<=5||y>=21)?1.65:1.1)){
            return y==5||y==22?Palette.CHISEL:y==20?Palette.AMBER:Palette.PILLAR;
        }
        if(y==23&&ax<=14&&z>=-13&&z<=6&&(ax==10||Math.floorMod(z+10,6)==0))
            return ax==10&&Math.floorMod(z+10,6)==3?Palette.LIGHT:Palette.CHISEL;
        // Raised statue dais and shield-shaped mosaic; the main chest at
        // (0,4,1) and its two side chests retain their original positions.
        if(y==4&&ax<=6&&z>=-12&&z<=-4)return ax==6||z==-4?Palette.AMBER:Palette.DIORITE;
        if(y==5&&ax<=6&&z>=-12&&z<=-4&&(ax==6||z==-12)&&Math.floorMod(x+z,4)==0)return Palette.LIGHT;
        if(y==4&&z==-2&&ax>=4&&ax<=6)return Palette.CHISEL;
        if(y==5&&z==-2&&ax==5)return Palette.FIRE;
        // Deep architrave, richly modelled Doric triglyphs and cornices.
        if(y>=25&&y<=28&&ax<=27&&z>=-20&&z<=16){
            boolean rim=ax>=22||z>=11||z<=-15;
            if(rim){
                if(y==25)return Palette.MARBLE;
                if(y==26)return Math.floorMod(x+z,7)<2?Palette.CHISEL:Palette.INDIGO;
                if(y==27)return Palette.AMBER;
                return Palette.MARBLE;
            }
            if(y==28&&((ax>=16)||(z<-12)||(z>7)))return Palette.CHISEL;
        }
        // Gabled roof with deliberately stepped scale, contrasting roof tiles,
        // bronze ridge, white rake cornice and colored tympana.
        int roof=29+(int)Math.round(11*(1-ax/28.0));
        if(ax<=28&&z>=-21&&z<=17){
            if(y==roof||y==roof+1){
                if(ax==0||z<=-19||z>=15)return ax==0?Palette.AMBER:Palette.MARBLE;
                return Math.floorMod(z,6)==0?Palette.PILLAR:Palette.INDIGO;
            }
            if((z>=15||z<=-19)&&y>=29&&y<roof){
                if(y==29||y>=roof-1)return Palette.CHISEL;
                // Owl of Athena: broad wings, tapered body, squared ears and
                // bright eyes; the surrounding circular disks are shield reliefs.
                int oy=y-30;
                boolean owl=(ax<=5&&oy>=1&&oy<=7)||(ax<=2&&oy==8)||(ax>=4&&ax<=5&&oy>=7&&oy<=8)
                    ||(ax>=5&&ax<=12&&oy>=1&&oy<=4-(ax-5)/3);
                if(owl){
                    if(oy==6&&(ax==2||ax==3))return Palette.LIGHT;
                    if(oy==4&&ax<=1)return Palette.COPPER;
                    if(oy==1&&ax<=2)return Palette.CHISEL;
                    return (ax<=3||oy>=6)?Palette.AMBER:(Math.floorMod(x+y,3)==0?Palette.CHISEL:Palette.COPPER);
                }
                double disk=Math.hypot(ax-13,(y-31)*1.4);
                if(disk<=2.4)return disk>=1.5?Palette.AMBER:Palette.MARBLE;
                return Palette.INDIGO;
            }
        }
        // Three-dimensional acroteria crown the roof at its end points.
        if((z==17||z==-21)&&y>=41&&y<=43&&ax<=43-y)return y==43?Palette.AMBER:Palette.CHISEL;
        if((z==17||z==-21)&&y>=30&&y<=32&&Math.abs(ax-27)<=32-y)return Palette.AMBER;
        // Open, lower side stoas lend the main temple a stepped silhouette.
        // Colonnades shield the long promenade while still letting daylight in.
        if(ax>=28&&ax<=37&&z>=-17&&z<=12){
            int wx=ax-32;
            if(y>=1&&y<=2)return y==2?mosaic(wx,z,1):Palette.DIORITE;
            double wing=Math.hypot(Math.min(Math.abs(ax-29),Math.abs(ax-36)),gridDistance(z,-15,9,8));
            if(y>=3&&y<=16&&wing<=((y<=4||y>=15)?1.6:1.15))return y==4||y==16?Palette.CHISEL:y==14?Palette.AMBER:Palette.PILLAR;
            if(y>=17&&y<=19)return y==18?Palette.INDIGO:Palette.MARBLE;
            int wingRoof=20+(int)Math.round(4*(1-Math.abs(wx)/5.0));
            if(y==wingRoof||y==wingRoof+1)return z==-17||z==12||wx==0?Palette.CHISEL:Palette.INDIGO;
            if((z==-17||z==12)&&y>=20&&y<wingRoof)return Palette.INDIGO;
        }
        // Freestanding entrance lamps match the doors and pediment.
        if(Math.abs(ax-15)<=1&&Math.abs(z-21)<=1&&y>=1&&y<=5)
            return y==4?Palette.LIGHT:y==5?Palette.AMBER:y==1?Palette.DIORITE:Palette.CHISEL;
        return null;
    }
    /** Open water court with paired reflection pools and an unmistakable monumental trident gateway. */
    private static BlockState poseidon(int x,int y,int z){
        int ax=Math.abs(x),az=Math.abs(z);double r=Math.hypot(x/1.45,z);
        boolean pool=ax>=19&&ax<=34&&z>=-10&&z<=17;
        if(y==0&&ax<=37&&az<=22&&ax+az<54){
            if(pool)return Palette.TEAL;
            if(Math.abs(r-19)<1.2||Math.abs(r-24)<1.0)return Palette.PRISM;
            return Math.floorMod(x+z,7)==0?Palette.DIORITE:Palette.MARBLE;
        }
        if(pool&&y==1)return ax==19||ax==34||z==-10||z==17?Palette.PRISM:Palette.WATER;
        if(pool&&y==2&&(ax==19||ax==34||z==-10||z==17))return Palette.MARBLE;
        if(y>=1&&y<=3&&x>=-15&&x<=15&&z>=-13&&z<=7)return y==3?mosaic(x,z,2):Palette.MARBLE;
        // A dry three-pronged colossal trident monument frames the central figure from behind.
        if(Math.abs(z+18)<=1){
            if(ax<=2&&y>=1&&y<=34)return y>=31?Palette.AMBER:Palette.VERDIGRIS;
            if(ax<=11&&y>=18&&y<=21)return Palette.VERDIGRIS;
            if(Math.abs(ax-11)<=1&&y>=20&&y<=34)return y>=31?Palette.AMBER:Palette.VERDIGRIS;
            if(y>=35&&y<=37&&(ax<=1||Math.abs(ax-11)<=1))return Palette.AMBER;
        }
        // Curving sea colonnade and raised terraces, not an enclosed temple roof.
        if(z<=-11||ax>=35){
            double cd=100;
            for(int i=0;i<9;i++){double a=Math.PI+(i*Math.PI/8);
                cd=Math.min(cd,Math.hypot(x-35*Math.cos(a),z-19*Math.sin(a)));}
            if(y>=1&&y<=19&&cd<=2.5)return y<=2||y>=17?Palette.CHISEL:Palette.PILLAR;
            if(y>=20&&y<=22&&Math.abs(r-24.2)<=1.5)return y==21?Palette.TEAL:Palette.MARBLE;
        }
        // Front water gate, joined to the sanctuary by an open, broad promenade.
        if(Math.abs(ax-13)<=2&&Math.abs(z-20)<=2&&y>=1&&y<=18)return y>=17?Palette.AMBER:Palette.PILLAR;
        if(ax<=15&&Math.abs(z-20)<=2&&y>=19&&y<=21)return y==20?Palette.VERDIGRIS:Palette.MARBLE;
        if(ax<=6&&z>=8&&z<=14&&y>=1&&y<=3&&y<=3-(z-8)/3)return Palette.MARBLE;
        return null;
    }
    /** Delphi-inspired theatre sanctuary: a tiered semicircular cavea with aisles,
     * deep stage, a skene façade, and a solar emblem behind the two musician/messenger gods. */
    private static BlockState apollo(int x,int y,int z){
        int ax=Math.abs(x),az=Math.abs(z);double r=Math.hypot(x/1.38,z+8);
        if(y==0&&ax<=37&&az<=22&&ax+az<53)return Math.floorMod(x+z,7)==0?Palette.DIORITE:Palette.MARBLE;
        // Seats curve around the open plaza, interrupted by three proper radial passageways.
        if(z>=2&&r>=13&&r<=30.5&&ax>3&&Math.abs(ax-(z+8)*.8)>1.5){
            int tier=Math.min(10,1+(int)Math.floor((r-13)/2));
            if(y>=1&&y<=tier)return y==tier?Palette.MARBLE:Palette.DIORITE;
        }
        // Wide stage with multiple steps.
        if(y>=1&&y<=3&&ax<=26&&z>=-15&&z<=-1)return y==3?mosaic(x,z,3):Palette.CHISEL;
        if(ax<=12&&z>=0&&z<=6&&y>=1&&y<=3&&y<=3-z/2)return Palette.MARBLE;
        // Scenic wall and wings. Tall niches carry a golden Apollo sun disk.
        if(z>=-20&&z<=-15&&ax<=29){
            int h=ax>=24?25:34;
            if(y>=1&&y<=h){
                double sun=Math.hypot(x,y-22);
                if(sun<5.6||Math.abs(sun-8)<.9&&Math.floorMod(x+y,3)!=0)return Palette.AMBER;
                if(y==15||y==29)return Palette.CORAL;
                if(z==-15&&Math.floorMod(x+29,9)==0)return Palette.PILLAR;
                if(z==-15&&(y==9||y==25)&&Math.floorMod(x+29,9)==4)return Palette.LIGHT;
                return (y==h||Math.floorMod(x+z+y,13)==0)?Palette.CHISEL:Palette.MARBLE;
            }
            if(y>=h+1&&y<=h+3&&ax<=29)return y==h+2?Palette.COPPER:Palette.MARBLE;
        }
        // Open stage-side towers and neat rooflets, unlike the throne palace.
        if(ax>=24&&ax<=32&&z>=-14&&z<=-3){
            int edge=Math.min(Math.min(ax-24,32-ax),Math.min(z+14,-3-z));
            if(y<=2||y>=3&&y<=20&&edge==0)return y==20?Palette.AMBER:Palette.MARBLE;
            if(y>=21&&y<=26&&ax>=24+y-21&&ax<=32-(y-21)/2)return Palette.COPPER;
        }
        return null;
    }
    /** Tholos of Hera and Hestia: grand circular sanctuary with a layered vaulted dome,
     * open colonnade, central sacred hearth and paired deity alcoves. */
    private static BlockState hera(int x,int y,int z){
        int ax=Math.abs(x),az=Math.abs(z);double r=Math.hypot(x/1.43,z);
        if(y==0&&r<=25.5)return Math.abs(r-24)<1?Palette.LILAC:Palette.MARBLE;
        if(y>=1&&y<=3&&r<=24-y*.75)return y==3?(Math.abs(r-13)<1||Math.abs(r-19)<1?Palette.LILAC:mosaic(x,z,4)):Palette.CHISEL;
        double cd=100;
        if(r>=18&&r<=25)for(int i=0;i<14;i++){double a=i*Math.TAU/14;cd=Math.min(cd,Math.hypot(x-1.43*21*Math.cos(a),z-21*Math.sin(a)));}
        if(y>=4&&y<=22&&cd<=2.3)return y<=5||y>=20?Palette.CHISEL:Palette.PILLAR;
        if(y>=23&&y<=26&&r>=18&&r<=23)return y==24?Palette.LILAC:Palette.MARBLE;
        // Enclosed central cella, with an open entrance and tall windows between ribs.
        if(r>=15.5&&r<=16.5&&y>=4&&y<=23){
            if(z>0&&ax<5&&y<=14)return null;
            double a=Math.atan2(z,x/1.43);
            if(y>=11&&y<=17&&Math.abs(Math.sin(a*5))>.83)return null;
            if(y==8||y==20)return Math.floorMod(x+z,6)<2?Palette.LIGHT:Palette.CHISEL;
            return Palette.MARBLE;
        }
        if(r<=23&&r>=2.3){
            int dome=27+(int)Math.round(14*Math.sqrt(Math.max(0,1-r*r/(23*23))));
            if(y==dome||y==dome+1)return Math.abs(Math.sin(Math.atan2(z,x/1.43)*7))<.12||r>21?Palette.AMBER:Palette.LILAC;
            if(y==26&&r>19)return Palette.MARBLE;
        }
        if(r<=3.5&&r>=2.3&&y>=40&&y<=42)return Palette.AMBER;
        // Constant sacred hearth, surrounded by a non-flammable stone and gold-colored rim.
        if(y==4&&r<4)return r>=2.6?Palette.AMBER:Palette.DIORITE;
        if(y==5&&r<2.5)return Palette.FIRE;
        if(y==6&&r<1.6)return Blocks.CAMPFIRE.defaultBlockState();
        if(ax<=6&&z>=20&&z<=24&&y>=1&&y<=3&&y<=3-(z-20)/2)return Palette.MARBLE;
        return null;
    }
    private static BlockState layout(OlympusRegion.Site s,List<Hall> halls,int x,int y,int z){
        int kind=s.kind(),ax=Math.abs(x),az=Math.abs(z),rx=kind==0?57:s.rx(),rz=kind==0?35:s.rz();
        if(OlympianMiniBossSites.courtFootprint(kind,x,z))return OlympianMiniBossSites.courtBlock(kind,x,y,z);
        if(kind==1)return athena(x,y,z);if(kind==2)return poseidon(x,y,z);if(kind==3)return apollo(x,y,z);if(kind==4)return hera(x,y,z);if(kind==5)return chaos(x,y,z);if(kind==6)return cronus(x,y,z);
        BlockState answer=null;
        if(y==0&&footprint(s,x,z)){
            boolean edge=ax>=rx-4||az>=rz-4;
            if(edge)return (Math.floorMod(x+z,5)==0)?Palette.AMBER:Palette.DIORITE;
            if(ax<=10&&z>0)return mosaic(x,z,kind);
            return (Math.floorMod(x,6)==0||Math.floorMod(z,6)==0)?Palette.DIORITE:Palette.MARBLE;
        }
        // Broad central staircase reaches the temple stylobate at y=3.
        int front=kind==0?23:16;
        if(ax<=9&&z>=front-2&&z<=rz-1&&y>=1&&y<=3){
            int step=Math.max(0,3-(z-front+2)/4);
            if(y<=step)return y==step?Palette.MARBLE:Palette.DIORITE;
        }
        // Two shallow reflecting pools, with a solid outer rim and full bottom.
        if(kind==2&&z>=rz-9&&z<=rz-3&&ax>=15&&ax<=23){
            if(y==1&&(z==rz-9||z==rz-3||ax==15||ax==23))return Palette.CHISEL;
            if(y==1)return Palette.WATER;
            if(y==0)return Palette.TEAL;
        }
        for(var h:halls){var b=hall(h,x,y,z,kind);if(b!=null)answer=b;}
        // Pedestals are placed beneath every decorative statue; the anchor sits above.
        return answer;
    }
    public static boolean place(WorldGenRegion world){
        ServerLevel level=world.getLevel();if(!PlanetTerrainDensity.usesOlympus(level.getChunkSource().getGenerator()))return false;
        var c=world.getCenter();var m=OlympusRegion.model(level);var nearby=m.nearbySites(c.getMiddleBlockX(),c.getMiddleBlockZ(),24);
        boolean changed=false;
        for(var s:nearby){
            if(Math.abs(c.getMiddleBlockX()-s.x())>s.rx()+24||Math.abs(c.getMiddleBlockZ()-s.z())>s.rz()+24)continue;
            var halls=halls(s);var statues=statues(s);var chests=chests(s);
            for(int z=c.getMinBlockZ();z<=c.getMaxBlockZ();z++)for(int x=c.getMinBlockX();x<=c.getMaxBlockX();x++){
                int lx=x-s.x(),lz=z-s.z();if(Math.abs(lx)>s.rx()+12||Math.abs(lz)>s.rz()+12)continue;
                int distance=Math.max(Math.max(0,Math.abs(lx)-(s.rx()-2)),Math.max(0,Math.abs(lz)-(s.rz()-2)));
                if(footprint(s,lx,lz))distance=0;else distance=Math.max(1,distance);
                if(distance<=12)changed|=PenglaiFoundation.blend(world,x,z,s.y(),distance,12,false);
                // Clear the building volume from natural terrain or stray snow; do not clear the courtyard air outside.
                int clearHeight=bossArenaInterior(s.kind(),lx,lz)?50:OlympianMiniBossSites.courtFootprint(s.kind(),lx,lz)?32:footprint(s,lx,lz)?5:0;
                for(int dy=1;dy<=clearHeight;dy++){
                    var pos=new BlockPos(x,s.y()+dy,z);var old=world.getBlockState(pos);
                    if(!old.isAir()&&!old.is(Blocks.BEDROCK))changed|=world.setBlock(pos,Palette.AIR,2,0);
                }
                boolean arena=bossArenaInterior(s.kind(),lx,lz);
                // Exactly one permanent block in the wide duel space: the central altar.
                int structureHeight=arena?((lx==0&&lz==bossArenaAltarZ(s.kind())||s.kind()==5&&com.everterra.next.boss.FourfoldRite.pedestalAt(lx,lz)||s.kind()==6&&com.everterra.next.boss.ChronosRite.pedestalAt(lx,lz))?1:0):s.kind()==5?55:s.kind()==6?51:44;
                for(int dy=0;dy<=structureHeight;dy++){
                    BlockState block=layout(s,halls,lx,dy,lz);
                    for(var st:statues){
                        int sx=Math.abs(lx-st.x),sz=Math.abs(lz-st.z);
                        boolean monument=st.god==OlympianStatues.God.HADES||st.god==OlympianStatues.God.CHRONOS, cosmic=st.god==OlympianStatues.God.CHAOS; int pedestalX=monument?6:cosmic?4:2,pedestalZ=monument||cosmic?3:2,stanchion=monument?6:cosmic?4:3; if(dy==st.y-1&&sx<=pedestalX&&sz<=pedestalZ)block=sx==pedestalX&&sz==pedestalZ?Palette.LIGHT:s.kind()==5?Palette.OBSIDIAN:s.kind()==6?Palette.TUFF:Palette.CHISEL;
                        // Illuminated votive stanchions flank the pedestal and carry light up the sculpture.
                        if(dy>=st.y&&dy<=st.y+4){
                            boolean side=st.facing.getAxis()==Direction.Axis.Z?sx==stanchion&&sz==0:sz==stanchion&&sx==0;
                            if(side)block=dy==st.y+3?Palette.LIGHT:dy==st.y+4?Palette.AMBER:s.kind()>=5?Palette.DEEP:Palette.CHISEL;
                        }
                    }
                    for(var chest:chests)if(lx==chest.x&&lz==chest.z){if(dy==chest.y)block=Palette.CHEST;else if(dy<chest.y&&(block==null||dy==chest.y-1))block=s.kind()>=5?Palette.DEEP:Palette.MARBLE;else if(dy==chest.y+1)block=Palette.AIR;}
                    BlockState ritual=com.everterra.next.boss.OlympusBosses.altarAt(s.kind(),lx,dy,lz);if(ritual!=null)block=ritual;
                    if(block==null)continue;
                    var pos=new BlockPos(x,s.y()+dy,z);
                    changed|=world.setBlock(pos,block,2,0);
                    if(block.is(Blocks.CHEST))for(var chest:chests)if(lx==chest.x&&dy==chest.y&&lz==chest.z)PenglaiLoot.assign(world,pos,chest.loot);
                }
            }
            // Each statue writes only the pieces owned by this generation chunk.
            for(var st:statues){
                int reach=st.god==OlympianStatues.God.HADES||st.god==OlympianStatues.God.CHRONOS?15:12; if(Math.abs(c.getMiddleBlockX()-(s.x()+st.x))>reach||Math.abs(c.getMiddleBlockZ()-(s.z()+st.z))>reach)continue;
                changed|=OlympianStatues.place(world,new BlockPos(s.x()+st.x,s.y()+st.y,s.z()+st.z),st.god,st.facing);
            }
        }
        return changed;
    }
}




