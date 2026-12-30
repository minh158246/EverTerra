package com.everterra.next.c9;

/** Continuous layout checks, independent of block placement and chunk order. */
public final class BranchSurvey {
    public static void main(String[] args){
        int gates=0,slices=0,rejected=0;
        var patterns=new java.util.HashSet<String>();
        for(int id=0;id<10;id++)for(int site=0;site<2;site++){
            int a=site==0?10:20,b=site==0?24:22;
            for(int u=-a;u<=a;u++)for(int v=-b;v<=b;v++)if(!C9BranchDistricts.deck(id,site,u,v))throw new AssertionError("clipped plot "+id+" "+u+","+v);
            StringBuilder sig=new StringBuilder();int area=0;
            for(int u=-34;u<=34;u++)for(int v=-34;v<=34;v++){
                boolean f=C9BranchDistricts.deck(id,site,u,v);sig.append(f?'1':'0');if(f)area++;
            }
            patterns.add(sig.toString());if(area<1200||area>3400)throw new AssertionError("deck area "+area);
        }
        if(patterns.size()<10)throw new AssertionError("repeated deck profiles");
        System.out.println("C9 DECK PASS "+patterns.size()+" unique outlines, all plot bounds retained");
        for(int id=0;id<10;id++)for(int arm=0;arm<C9BranchDistricts.arms(id);arm++){
            for(int site=0;site<2;site++){
                int radius=C9BranchDistricts.siteRadius(id,site);
                double axis=arm*Math.TAU/C9BranchDistricts.arms(id)+TreeScale.bend(id,radius);
                int sx=C9BranchDistricts.siteX(id,arm,site),sz=C9BranchDistricts.siteZ(id,arm,site);
                for(int k=-31;k<=31;k++){
                    int x=sx+(int)Math.round(k*Math.cos(axis)),z=sz+(int)Math.round(k*Math.sin(axis));
                    double d=Math.hypot(x,z);
                    double bend=C9BranchDistricts.roadBend(id,d)+arm*Math.TAU/C9BranchDistricts.arms(id);
                    double off=Math.abs(Math.sin(Math.atan2(z,x)-bend)*d);
                    if(off>2||C9BranchDistricts.roadY(id,d)!=C9BranchDistricts.sectionY(id,radius)+4)
                        throw new AssertionError("gate "+id+"/"+arm+"/"+site+" at "+k+" off="+off);
                }
                gates+=2;
            }
            for(long seed:new long[]{0,42,1234567,-832,Long.MAX_VALUE,Long.MIN_VALUE}){
                int buildings=0,special=0;
                for(int u:new int[]{-12,12})for(int v:new int[]{-14,14}){
                    var p=C9Outposts.plot(seed,id,arm,u,v);
                    if(p!=C9Outposts.Plot.LANDSCAPE){
                        buildings++;
                        if(p!=C9Outposts.Plot.HOUSE)special++;
                    }
                }
                if(special<1||buildings!=new int[]{2,2,4,1,2,3,4,1,2,1}[id])throw new AssertionError("density "+id);
            }
        }
        for(int n=-1024;n<=1024;n++){
            double a=Math.PI*n/1024;
            short[] limits=TrunkBounds.limits(a);
            double lo=TreeScale.radius(TrunkBounds.FIRST,a);
            for(int i=0;i<TrunkBounds.COUNT;i++){
                double hi=TreeScale.radius(TrunkBounds.FIRST+(i+1)*64,a);
                if(limits[2*i]>Math.min(lo,hi)-12||limits[2*i+1]<Math.max(lo,hi))
                    throw new AssertionError("unsafe trunk rejection "+n+"/"+i);
                if(150<limits[2*i]||150>limits[2*i+1])rejected++;
                lo=hi;slices++;
            }
        }
        System.out.println("PASS "+gates+" gate axes, 6 seeds, "+slices+" shell bounds; rejected at distance 150: "+rejected);
    }
}
