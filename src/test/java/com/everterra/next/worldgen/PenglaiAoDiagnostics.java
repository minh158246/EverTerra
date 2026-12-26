package com.everterra.next.worldgen;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.*;

public final class PenglaiAoDiagnostics{
    static void check(boolean ok,String text){if(!ok)throw new IllegalStateException(text);}
    public static void main(String[] args)throws Exception{
        SharedConstants.tryDetectVersion();Bootstrap.bootStrap();
        long[] seeds={42,-4248324556238751128L,-6340309361014843595L,987654321,12345};
        for(long seed:seeds){
            var m=new PenglaiRegion(seed);var terrain=new PlanetTerrainDensity.Terrain(seed);
            var survey=PenglaiDiagnostics.find(m,terrain,seed);var sites=m.aoSites(survey.cx(),survey.cz());
            check(sites.size()==3,"missing Ao sites on "+seed);
            for(var s:sites){
                var counts=new EnumMap<PenglaiAo.Part,Integer>(PenglaiAo.Part.class);
                for(int y=0;y<97;y++)for(int x=0;x<97;x++){
                    double u=(48-y)*.036,v=(x-48)*.036;var a=s.sample(s.blockX(u,v),s.blockZ(u,v));
                    if(a.weight()>.18)counts.merge(a.part(),1,Integer::sum);
                    if(a.present())check(a.top()<85&&(a.top()<63||a.part()==PenglaiAo.Part.HEAD||a.part()==PenglaiAo.Part.NECK),"unexpected emergent Ao part");
                }
                for(var part:PenglaiAo.Part.values())if(part!=PenglaiAo.Part.NONE)check(counts.getOrDefault(part,0)>5,"missing "+part+" on "+s.kind());
                int hx=s.blockX(1.44,0),hz=s.blockZ(1.44,0);
                double base=terrain.sample(PlanetTerrainDensity.HEIGHT,hx,0,hz),h=terrain.sample(PlanetTerrainDensity.MYTHIC_HEIGHT,hx,0,hz);
                var actual=m.ao(hx,hz);
                check(actual.kind()==s.kind()&&actual.part()==PenglaiAo.Part.HEAD,"head overlap "+s);
                check(base<52&&h>66&&h<85,"head not emerging correctly "+s+" base="+base+" h="+h);
                for(double neckU:new double[]{.88,.96,1.04,1.12,1.20,1.28,1.36}){
                    int nx=s.blockX(neckU,0),nz=s.blockZ(neckU,0);
                    double hh=terrain.sample(PlanetTerrainDensity.MYTHIC_HEIGHT,nx,0,nz);
                    check(hh>63,"AO Neck continuity "+s.kind()+" u="+neckU+" y="+hh);
                }
                for(double sign:new double[]{-1,1}){
                    int ex=s.blockX(1.43,.162*sign),ez=s.blockZ(1.43,.162*sign);
                    double eh=terrain.sample(PlanetTerrainDensity.MYTHIC_HEIGHT,ex,0,ez);
                    check(eh>65&&eh<85,"AO Eye emergence "+s.kind()+" y="+eh);
                }
                int mx=s.blockX(1.6012,0),mz=s.blockZ(1.6012,0);
                double mh=terrain.sample(PlanetTerrainDensity.MYTHIC_HEIGHT,mx,0,mz);
                check(mh>65&&m.ao(mx,mz).mouth(),"AO mouth emergence "+s.kind()+" y="+mh);
                for(double sign:new double[]{-1,1}){
                    int nx=s.blockX(1.555,.064*sign),nz=s.blockZ(1.555,.064*sign);
                    double nh=terrain.sample(PlanetTerrainDensity.MYTHIC_HEIGHT,nx,0,nz);
                    check(nh>65&&m.ao(nx,nz).mouth(),"AO nostril emergence "+s.kind()+" y="+nh);
                }
                System.out.printf("AO HEAD PASS seed=%d kind=%d at %d %.1f %d, span %.0fx%.0f, mask=%s%n",seed,s.kind(),hx,h,hz,s.rx()*3.38,s.rz()*3.46,counts);
            }
            var discoveries=m.discoveries(survey.cx(),survey.cz());
            int[] types=new int[5];int valid=0;
            for(var d:discoveries){
                types[d.kind()]++;
                double lo=999,hi=-999;boolean gate=true;
                for(int dx:new int[]{-d.radius(),0,d.radius()})for(int dz:new int[]{-d.radius(),0,d.radius()}){
                    gate&=terrain.sample(PlanetTerrainDensity.HEIGHT,d.x()+dx,0,d.z()+dz)<=43;
                    double y=terrain.sample(PlanetTerrainDensity.MYTHIC_HEIGHT,d.x()+dx,0,d.z()+dz);lo=Math.min(lo,y);hi=Math.max(hi,y);
                }
                boolean okay=gate&&(d.kind()==4?Math.ceil(hi)<=53&&lo>15&&hi-lo<10:lo>=72&&hi<=224&&hi-lo<=16);
                if(okay)valid++;else System.out.println("DISCOVERY REJECT "+d+" lo="+lo+" hi="+hi+" gate="+gate);
            }
            System.out.println("DISCOVERY MODEL seed="+seed+" types="+Arrays.toString(types)+" valid="+valid);
            for(int k=0;k<5;k++)check(types[k]==3,"missing discovery type "+k+" on "+seed);
            check(valid==15,"discovery terrain rejected one or more of 15 on "+seed);
            if(seed==42)render(m,terrain,sites);
        }
        System.out.println("AO PASS 15 heads, 5 seeds, all seven body parts plus shell, emerging heads and submerged paddles.");
    }
    static void render(PenglaiRegion m,PlanetTerrainDensity.Terrain t,java.util.List<PenglaiAo.Site> sites)throws Exception{
        int panel=258,w=3*panel,h=350;BufferedImage image=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
        Graphics2D g=image.createGraphics();g.setColor(new Color(14,30,40));g.fillRect(0,0,w,h);g.setFont(new Font("SansSerif",Font.BOLD,18));g.setColor(new Color(222,237,227));g.drawString("GREAT AO — seed 42 / underwater relief and emergent islands",14,26);
        String[] names={"Penglai Great Ao","Fangzhang Great Ao","Yingzhou Great Ao"};int n=161,scale=1;
        for(var s:sites){
            int off=s.kind()*panel+(panel-n)/2,oy=69;
            long land=0,ao=0,sea=0;
            for(int j=0;j<n;j++)for(int i=0;i<n;i++){
                double u=(n/2.0-j)*3.60/n,v=(i-n/2.0)*3.60/n;
                int x=s.blockX(u,v),z=s.blockZ(u,v);var shape=m.ao(x,z);
                double base=t.sample(PlanetTerrainDensity.HEIGHT,x,0,z),top=t.sample(PlanetTerrainDensity.MYTHIC_HEIGHT,x,0,z);
                int color=0x213e58;
                if(top>=63.5&&shape.kind()==s.kind()&&(shape.part()==PenglaiAo.Part.HEAD||shape.part()==PenglaiAo.Part.NECK)&&Math.abs(top-shape.top())<8){land++;color=(shape.eye()?new Color(12,21,22):new Color(162,167,145)).getRGB();
                }else if(top>=63.5){
                    land++;int c=(int)Math.min(60,Math.max(0,(top-64)*.4));color=new Color(155+c,173+c,136+c).getRGB();
                }else if(base<52&&shape.kind()==s.kind()&&shape.weight()>.16){
                    ao++;float depth=(float)MthClamp((top+20)/80.0);
                    int r=(int)(31+47*depth),gg=(int)(63+81*depth),b=(int)(67+50*depth);
                    if(shape.part()==PenglaiAo.Part.HEAD){r+=32;gg+=24;}
                    if(shape.eye()){r=12;gg=21;b=22;}
                    if(shape.mouth()){r=20;gg=25;b=28;}
                    color=new Color(r,gg,b).getRGB();
                    check(top<63.5,"ao visual emerged unexpectedly");
                }else sea++;
                image.setRGB(off+i,oy+j,color);
            }
            g.setColor(new Color(212,236,225));g.setFont(new Font("SansSerif",Font.BOLD,15));g.drawString(names[s.kind()],s.kind()*panel+17,54);
            g.setFont(new Font("SansSerif",Font.PLAIN,12));
            g.drawString(String.format("Span ~%.0f x %.0f blocks",s.rx()*3.38,s.rz()*3.46),s.kind()*panel+17,252);
            g.drawString("Head faces upward in diagram",s.kind()*panel+17,270);
            System.out.printf("AO MAP kind=%d emergent=%d submerged=%d sea=%d%n",s.kind(),land,ao,sea);
        }
        g.setFont(new Font("SansSerif",Font.PLAIN,14));g.setColor(new Color(155,180,170));g.fillRect(18,304,15,12);g.setColor(Color.WHITE);g.drawString("Land above water",39,315);g.setColor(new Color(70,138,113));g.fillRect(195,304,15,12);g.setColor(Color.WHITE);g.drawString("Ao submerged body",216,315);g.setColor(new Color(33,62,88));g.fillRect(391,304,15,12);g.setColor(Color.WHITE);g.drawString("Unmodified sea",412,315);
        g.dispose();ImageIO.write(image,"png",new File("penglai-ao-seed42.png"));
    }
    static double MthClamp(double n){return Math.max(0,Math.min(1,n));}
}


