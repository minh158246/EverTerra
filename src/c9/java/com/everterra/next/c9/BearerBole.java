package com.everterra.next.c9;

import static java.lang.Math.*;

/** The old walkable inner bark is the heartwood. A separate fluted outer
 * shell gives the tree its asymmetric weight. Large arches open at realm
 * height. Both the far renderer and the local raster use the same polar grid. */
public final class BearerBole {
    private BearerBole(){}
    private static final int START=-1664,END=14144,STEP=64,N=128,ROWS=1+(END-START)/STEP;
    private static final float[][] R=new float[N][ROWS];
    private static final float[][] MIN=new float[N][(ROWS+7)/8],MAX=new float[N][(ROWS+7)/8];
    static {
        for(int i=0;i<N;i++)for(int j=0;j<ROWS;j++){
            int y=START+j*STEP;
            double a=i*2*PI/N;
            double f=clamp(y/13900.,0,1);
            double body=686-488*pow(f,.74);
            if(y<0)body=686+max(-1,y/1680.)*235;
            double lean=.22*cos(a-y*.00043-.38)+.082*sin(2*a+y*.00054);
            double furrow=.079*sin(5*a+y*.0011)+.057*cos(a*9+y*.00072)+.043*sin(17*a-y*.00094);
            double envelope=body*(1+lean+furrow);
            // Converge with existing root doors and the last upper crown.
            double blend=C9Land.smooth((abs(y)-300)/430.)*C9Land.smooth((END-y)/550.)*C9Land.smooth((y-START)/504.);
            R[i][j]=(float)(TreeScale.radius(y,a)*(1-blend)+envelope*blend);
        }
        for(int i=0;i<N;i++)for(int g=0;g<MIN[i].length;g++){
            float low=Float.MAX_VALUE,high=0;
            for(int j=8*g;j<ROWS&&j<=8*g+8;j++){
                float a=R[i][j],b=R[(i+1)%N][j];
                low=min(low,min(a,b));high=max(high,max(a,b));
            }
            MIN[i][g]=low-8;MAX[i][g]=high+1;
        }
    }
    private static double value(int i,double f,int j){
        return R[i][j]*(1-f)+R[(i+1)%N][j]*f;
    }
    public static double radius(int y,double angle){
        if(y<START||y>=END)return TreeScale.radius(y,angle);
        double u=angle*N/(2*PI),f=u-floor(u);
        int i=(int)floor(u)&(N-1),j=(y-START)/STEP;
        double t=(y-START-j*STEP)/(double)STEP;
        return value(i,f,j)*(1-t)+value(i,f,j+1)*t;
    }
    // Tall openings onto the original district spokes. These are full cutouts,
    // never a second solid wall over an arrival, room, trial, village or boss site.
    public static boolean open(int id,int dy,double angle){
        if(abs(dy)>305)return false;
        double phase=id==9?12:id==0?10:8;
        double arc=abs(sin(angle*phase*.5));
        return arc<.94*(1-C9Land.smooth((abs(dy)-149)/156.));
    }
    static void grow(C9World w,C9Terrain.Writer out,int x,int z){
        double d=hypot(x,z);
        if(d<84||d>1090)return;
        double angle=atan2(z,x),u=angle*N/(2*PI),f=u-floor(u);
        int i=(int)floor(u)&(N-1),offset=w.layout.settings.c9_y_origin_offset();
        for(int g=0;g<MIN[i].length;g++){
            if(d<MIN[i][g]||d>MAX[i][g])continue;
            double r0=value(i,f,g*8);
            for(int j=g*8;j<ROWS-1&&j<g*8+8;j++){
                int y=START+j*STEP;
                double r1=value(i,f,j+1),slope=(r1-r0)/STEP,origin=r0;
                r0=r1;
                if(d>max(origin,r1)||d<min(origin,r1)-6)continue;
                int lo=0,hi=STEP-1;
                if(abs(slope)>1e-8){
                    double a=(d-origin)/slope,b=(d+5-origin)/slope;
                    lo=max(0,(int)ceil(min(a,b)));hi=min(STEP-1,(int)floor(max(a,b)));
                }else if(origin<d||origin>d+5)continue;
                if(hi<lo)continue;
                int id=y< -768?0:clamp((y+768)/1536,1,9);
                int floor=RealmBearer.level(id);
                // No new surface wall or intersections with ordinary Minecraft terrain.
                if((y+offset<=337&&y+offset+63>=-142)||abs(y)<320)continue;
                if(abs(y-floor)<=266){
                    if(d>=w.layout.settings.realmRadius()*.84||w.sites.at(id,x,z)!=null||w.fields.at(id,x,z)!=null||
                        (abs(x-TreeScale.COURT)<78&&abs(z)<72)||w.mythic.reserved(id,x,z)||TreeScale.branch(id,x,z,d)<65||
                        C9ExpeditionSupport.protectedTop(w,id,x,z)!=Integer.MIN_VALUE)continue;
                }
                var bark=y<0?C9.ROOT_BARK:y>=11776?C9.CROWN_BARK:C9.BARK;
                double vein=sin(23*angle+y*.0011+.4*sin(y*.006+angle*7));
                if(vein>.93)bark=C9.SAPWOOD;
                for(int k=lo;k<=hi;k++){
                    int h=y+k,dy=h-floor;
                    if(h+offset>=NineHeavens.MAX||h+offset<=NineHeavens.MIN||dy==-192||open(id,dy,angle))continue;
                    out.set(x,h+offset,z,bark);
                }
            }
        }
    }
}
