package com.everterra.next.c9;

/** Horizontal radii in blocks. Coherent fluting around a tapering, hollow shell. */
public final class TreeScale {
    public static final int ROOT_RADIUS=510, ROOT_SPREAD=1120, CROWN=2150, COURT=244;
    public static double radius(int y,double angle){
        double f=Math.clamp((y-1536)/12288.0,0,1);
        double nominal=166-89*f+7*Math.sin(y*.0011);
        if(y<1536)nominal=166+344*Math.pow((1536.-Math.max(-1536,y))/3072.,2.5);
        double twist=y*.00068;
        double ribs=Math.cos(angle*9+twist)*.055+Math.cos(angle*17-twist)*.028+Math.sin(angle*4+twist*.6)*.04;
        ribs+=.09*Math.pow(Math.max(0,Math.cos(angle*3+twist*.77)),6)-.035;
        double collar=y>=1536?25*Math.exp(-Math.pow((Math.floorMod(y+768,1536)-768)/260.,2)):0;
        double lean=18*Math.sin(y*.00073)*Math.cos(angle+y*.00019)+8*Math.sin(y*.0018+angle*2);
        double radius=Math.clamp((nominal+collar)*(1+ribs)+lean,64,y>=1536?192:590);
        if(y>13926)radius*=1-.73*Math.clamp((y-13926)/350.,0,1);
        return radius;
    }
    /** Normal view only draws the camera's actual realm. Developer overview is opt-in. */
    public static int visibleRealm(double logicalY){
        if(logicalY>=-1728&&logicalY< -1344)return 0;
        int n=(int)Math.floor((logicalY+192)/1536.0);
        return n>=1&&n<=9&&logicalY>=n*1536-192&&logicalY<n*1536+192?n:-1;
    }
    public static boolean visibleLayer(double logicalY,int id,boolean overview){
        return overview||visibleRealm(logicalY)==id;
    }
    public static int length(int id){return id==9?CROWN:id==8?1380:id==0?ROOT_SPREAD:540+id*47;}
    public static double bend(int id,double d){return .08*Math.sin(d*.009+id)+.04*Math.sin(d*.017);}
    public static double branch(int id,int x,int z,double d){
        int arms=id==9?12:id==0?10:8;
        double theta=Math.atan2(z,x);
        double curve=bend(id,d);
        double offset=Math.abs(Math.sin((theta-curve)*arms/2))*2*d/arms;
        double fork=Math.max(0,d-length(id)*.42);
        double split=Math.abs(offset-fork*.19)+11;
        return Math.min(offset,split);
    }
    /** Secondary branch strata of the actual top crown. These are tree structures,
     * not an additional realm: its logical 384-block layer is unchanged. */
    public static final int UPPER_CROWN_TIERS=3;
    public static int crownLength(int tier){return switch(tier){case 0->1870;case 1->1320;default->760;};}
    public static int crownArms(int tier){return switch(tier){case 0->10;case 1->8;default->6;};}
    public static double crownBend(int tier,double d){return .24+tier*.37+.11*Math.sin(d*.008+tier)+.05*Math.sin(d*.017);}
    public static int crownHeight(int tier,double d){
        double f=Math.clamp(d/crownLength(tier),0,1);
        int start=145+tier*91;
        return start+(int)Math.round(73*f+20*Math.sin(f*Math.PI)+10*Math.sin(d*.009+tier)*f);
    }
    public static double crownRadius(int tier,double d){return (33-tier*5)*(1-Math.clamp(d/crownLength(tier),0,1))+6;}
    public static double crownOffset(int tier,int x,int z,double d){
        double a=Math.atan2(z,x)-crownBend(tier,d);
        return Math.abs(Math.sin(a*crownArms(tier)/2))*2*d/crownArms(tier);
    }
}
