package com.everterra.next.c9;
import java.util.*;

/** Shared native and distant-tree geometry. A small bounded spatial index keeps
 * per-column grove work independent of the total number of branches. */
public final class C9CrownGroves {
    public record Grove(int tier,int arm,int x,int z,int branchY,int bottom,int radius,int height) {
        public double forkAngle(int fork){return arm*.77+tier*.46+fork*Math.TAU/3;}
        public double forkLength(){return radius*.56;}
        public int fittedHeight(int offset){
            return Math.min(height,(Math.min(490,NineHeavens.MAX-offset-13824-10)-bottom)/2);
        }
    }
    private static final List<Grove> ALL;
    private static final Map<Long,List<Grove>> GRID;
    private static long key(int x,int z){return ((long)x<<32) | (z&0xffffffffL);}
    private static double jitter(int tier,int arm,int site,int k){
        long n=(tier+1)*98317L+(arm+3)*71471L+(site+7)*46681L+k*1747L;
        n=(n^(n>>>16))*0x45d9f3bL;n=(n^(n>>>16))*0x45d9f3bL;
        return (n&65535)/65535.0;
    }
    static {
        var all=new ArrayList<Grove>();var grid=new HashMap<Long,List<Grove>>();
        for(int tier=0;tier<TreeScale.UPPER_CROWN_TIERS;tier++){
            int count=TreeScale.crownArms(tier),len=TreeScale.crownLength(tier);
            for(int arm=0;arm<count;arm++)for(int site=0;site<3;site++){
                double fraction=.30+site*.28+.09*(jitter(tier,arm,site,1)-.5);
                double r=fraction*len,a=arm*Math.TAU/count+TreeScale.crownBend(tier,r);
                int x=(int)Math.round(r*Math.cos(a)),z=(int)Math.round(r*Math.sin(a));
                int branch=TreeScale.crownHeight(tier,r);
                int radius=(int)((tier==0?95:tier==1?78:48)+jitter(tier,arm,site,2)*(tier==2?46:83));
                int h=(int)((tier==0?57:tier==1?40:23)+jitter(tier,arm,site,3)*(tier==2?25:44));
                int bottom=branch+12+(int)(jitter(tier,arm,site,4)*14);
                var g=new Grove(tier,arm,x,z,branch,bottom,radius,h);
                all.add(g);
                for(int gx=Math.floorDiv(x-radius,128);gx<=Math.floorDiv(x+radius,128);gx++)
                for(int gz=Math.floorDiv(z-radius,128);gz<=Math.floorDiv(z+radius,128);gz++)
                    grid.computeIfAbsent(key(gx,gz),ignored->new ArrayList<>()).add(g);
            }
        }
        ALL=List.copyOf(all);
        grid.replaceAll((k,v)->List.copyOf(v));GRID=Map.copyOf(grid);
    }
    public static List<Grove> all(){return ALL;}
    public static List<Grove> near(int x,int z){return GRID.getOrDefault(key(Math.floorDiv(x,128),Math.floorDiv(z,128)),List.of());}
}
