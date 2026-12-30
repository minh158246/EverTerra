package com.everterra.next.c9;

import java.util.Locale;

/** Export deterministic landmark centers for the given seed, tree anchor, radius and Y offset. */
public final class SiteAtlas {
    public static void main(String[] args) {
        if(args.length!=5&&(args.length!=6||!args[5].equals("--fields")))throw new IllegalArgumentException("seed anchorX anchorZ radius yOffset [--fields]");
        long seed=Long.parseLong(args[0]);
        int ax=Integer.parseInt(args[1]),az=Integer.parseInt(args[2]),radius=Integer.parseInt(args[3]),offset=Integer.parseInt(args[4]);
        if(radius<400||radius>1600||Math.abs(offset)>384||offset%16!=0)throw new IllegalArgumentException("layout");
        System.out.println("realm,scale,relative_x,relative_z,world_x,world_y,world_z,diameter,turn,variant");
        var sites=new C9Sites(seed,radius);
        for(var p:sites.all()) {
            int y=(p.id()==0?-1536:p.id()*1536)+offset+p.y()+1;
            System.out.printf(Locale.ROOT,"%d,%s,%d,%d,%d,%d,%d,%d,%d,%d%n",p.id(),p.scale(),p.x(),p.z(),ax+p.x(),y,az+p.z(),2*p.radius()+1,p.turn(),p.style());
        }
        if(args.length==6){
            var fields=new C9FieldSites(seed,radius,sites);
            for(int id=0;id<10;id++)for(var p:fields.in(id)){
                int y=(id==0?-1536:id*1536)+offset+p.y()+1;
                System.out.printf(Locale.ROOT,"%d,FIELD,%d,%d,%d,%d,%d,%d,%d,%d%n",id,p.x(),p.z(),ax+p.x(),y,az+p.z(),p.radius()*2+1,p.turn(),p.style());
            }
        }
    }
}
