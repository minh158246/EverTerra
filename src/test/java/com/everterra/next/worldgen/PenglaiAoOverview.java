package com.everterra.next.worldgen;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.*;
import javax.imageio.ImageIO;

/** Orthographic mesh view rendered from the exact density samples (not a concept illustration).
 * Seawater is omitted so the submerged features can be inspected at full scale. */
public final class PenglaiAoOverview{
    record V(double u,double v,double h,int sx,int sy,double depth,PenglaiAo.Surface ao,boolean land,boolean valid){}
    record Face(V a,V b,V c,V d,double depth){}
    static int clamp(double v){return (int)Math.max(0,Math.min(255,v));}
    static V vertex(PenglaiAo.Site site,PenglaiRegion m,PlanetTerrainDensity.Terrain t,double u,double v){
        int x=site.blockX(u,v),z=site.blockZ(u,v);
        double base=t.sample(PlanetTerrainDensity.HEIGHT,x,0,z),height=t.sample(PlanetTerrainDensity.MYTHIC_HEIGHT,x,0,z);
        var ao=m.ao(x,z);
        boolean land=height>=63.5,valid=land&&m.sample(x,z).island()==site.kind()||base<=52&&ao.kind()==site.kind()&&ao.weight()>.13;
        double dx=v*site.rz(),dy=u*site.rx();
        double tilt=.38,c=Math.cos(tilt),s=Math.sin(tilt);
        double horizontal=dx*c-dy*s,depth=dx*s+dy*c;
        int sx=(int)Math.round(700+horizontal*.83),sy=(int)Math.round(480+depth*.55-(height-63)*1.08);
        return new V(u,v,height,sx,sy,depth,ao,land,valid);
    }
    public static void main(String[] args)throws Exception{
        SharedConstants.tryDetectVersion();Bootstrap.bootStrap();
        long seed=42;var t=new PlanetTerrainDensity.Terrain(seed);var m=new PenglaiRegion(seed);
        var site=m.aoSites(1,0).getFirst();int n=141;
        V[][] grid=new V[n][n];for(int j=0;j<n;j++)for(int i=0;i<n;i++)grid[j][i]=vertex(site,m,t,(j-n/2.0)*3.64/(n-1),(i-n/2.0)*3.64/(n-1));
        var faces=new ArrayList<Face>();
        for(int j=0;j<n-1;j++)for(int i=0;i<n-1;i++){
            V a=grid[j][i],b=grid[j][i+1],c=grid[j+1][i+1],d=grid[j+1][i];
            if(!(a.valid&&b.valid&&c.valid&&d.valid))continue;
            faces.add(new Face(a,b,c,d,(a.depth+b.depth+c.depth+d.depth)/4));
        }
        faces.sort(Comparator.comparingDouble(Face::depth));
        BufferedImage img=new BufferedImage(1400,1040,BufferedImage.TYPE_INT_RGB);
        Graphics2D g=img.createGraphics();g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(new Color(16,35,47));g.fillRect(0,0,1400,1040);
        // Subtle ocean depth guides, not generated terrain.
        g.setColor(new Color(27,54,66));for(int y=110;y<950;y+=40)g.drawLine(40,y,1360,y);
        int landFaces=0,aoFaces=0;
        for(var f:faces){
            var a=f.a;double shade=Math.max(-.26,Math.min(.25,(f.b.h-a.h-f.d.h+a.h)*.022));
            boolean land=a.land&&f.b.land&&f.c.land&&f.d.land;
            int r,gg,b;
            if(land){landFaces++;double snow=Math.min(1,Math.max(0,(a.h-117)/145));r=(int)(124+104*snow);gg=(int)(150+76*snow);b=(int)(96+122*snow);}
            else{aoFaces++;double k=Math.max(0,Math.min(1,(a.h+10)/72));r=(int)(34+37*k);gg=(int)(68+76*k);b=(int)(70+48*k);
                if(a.ao.part()==PenglaiAo.Part.HEAD){r+=22;gg+=13;}
                if(a.ao.mouth()||a.ao.eye()){r=15;gg=29;b=31;}
            }
            g.setColor(new Color(clamp(r*(1+shade)),clamp(gg*(1+shade)),clamp(b*(1+shade))));
            int[] px={a.sx,f.b.sx,f.c.sx,f.d.sx},py={a.sy,f.b.sy,f.c.sy,f.d.sy};g.fillPolygon(px,py,4);
        }
        g.setColor(new Color(233,245,236));g.setFont(new Font("SansSerif",Font.BOLD,34));g.drawString("PENGLAI GREAT AO",35,47);
        g.setFont(new Font("SansSerif",Font.PLAIN,19));g.setColor(new Color(160,203,198));g.drawString("Seed 42 • exact worldgen terrain samples • seawater omitted for full-body view",39,78);
        g.setColor(new Color(233,245,236));g.setFont(new Font("SansSerif",Font.BOLD,18));
        label(g,vertex(site,m,t,1.44,0),"HEAD",1040,805);
        label(g,vertex(site,m,t,.55,1.25),"FRONT FLIPPER",1030,570);
        label(g,vertex(site,m,t,-.64,1.19),"REAR FLIPPER",1130,310);
        label(g,vertex(site,m,t,-1.36,.05),"TAIL",880,165);
        label(g,vertex(site,m,t,0,0),"EMERGENT ISLAND / SHELL",390,175);
        g.setColor(new Color(218,232,208));g.fillRect(38,952,20,14);g.setColor(Color.WHITE);g.setFont(new Font("SansSerif",Font.PLAIN,16));g.drawString("Island above sea",65,965);
        g.setColor(new Color(62,129,109));g.fillRect(265,952,20,14);g.setColor(Color.WHITE);g.drawString("Submerged Ao relief",292,965);
        g.setColor(new Color(174,204,198));g.drawString(String.format("Body envelope ~%.0f × %.0f blocks • still terrain, not moving entity",site.rx()*3.38,site.rz()*3.46),38,1002);
        g.dispose();ImageIO.write(img,"png",new File("penglai-ao-overview-seed42.png"));
        System.out.println("AO OVERVIEW PASS land faces="+landFaces+" submerged faces="+aoFaces);
    }
    static void label(Graphics2D g,V p,String text,int x,int y){
        g.setColor(new Color(212,234,221,195));g.setStroke(new BasicStroke(1.6f));g.drawLine(p.sx,p.sy,x,y-5);g.fillOval(p.sx-4,p.sy-4,8,8);g.setColor(new Color(239,249,244));g.drawString(text,x,y);
    }
}
