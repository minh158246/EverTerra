package com.everterra.next.c9;

import java.util.*;

/** One immutable, seed-local survey. No chunk lookups or generation order dependency. */
public final class C9Sites {
    public enum Scale {
        SMALL(4), MEDIUM(8), LARGE(15), GREAT(27);
        public final int r;
        Scale(int r){this.r=r;}
    }
    public record Site(int id,Scale scale,int radius,int x,int z,int y,int turn,int style) {
        public int u(int dx,int dz){return switch(turn){case 0->dx;case 1->dz;case 2->-dx;default->-dz;};}
        public int v(int dx,int dz){return switch(turn){case 0->dz;case 1->-dx;case 2->-dz;default->dx;};}
        public int apron(){return radius+5;}
    }
    // At default radius. The two inhabited capitals have denser satellite buildings.
    private static final int[][] COUNTS={
        {13,6,2,1},{20,9,3,1},{68,32,10,2},{8,4,1,1},{12,6,3,1},
        {28,15,5,1},{44,21,8,2},{9,4,2,1},{29,14,5,1},{11,5,2,1}};
    private final List<Site> all;
    private final Site[][] cells;
    private final int side,shift;
    public List<Site> all(){return all;}
    public C9Sites(long seed,int radius){this(seed,radius,false);}
    public C9Sites(long seed,int radius,boolean mythic){
        shift=radius/32+3;side=2*shift+1;
        List<Site> found=new ArrayList<>();
        for(int id=0;id<=9;id++){
            int first=found.size();
            var rng=new SplittableRandom(C9Land.hash(seed^0x51a27c81L,id,radius));
            for(int i=3;i>=0;i--){
                Scale scale=Scale.values()[i];
                int count=Math.max(1,(int)Math.round(COUNTS[id][i]*Math.min(1.5,Math.pow(radius/736.,2))));
                int desired=scale==Scale.GREAT&&(id==2||id==4||id==6)&&radius>=680?42:scale.r;
                int[] sizes=desired>scale.r?new int[]{desired,scale.r}:new int[]{desired};
                int limit=i==3?6000:i==2?1400:300;
                for(int r:sizes){
                for(int attempt=0;attempt<limit&&count>0;attempt++){
                    int x=rng.nextInt(-radius,radius),z=rng.nextInt(-radius,radius);
                    double d=Math.hypot(x,z);
                    if(d<Math.min(225,radius*.5)+1.45*r||d>radius*.845-1.45*r)continue;
                    if(Math.abs(z)<r+12&&x>0&&x<=TreeScale.COURT+r+16)continue;
                    if((id==1||id==5||id==6)&&Math.abs(x-TreeScale.COURT)<64+r&&Math.abs(z)<58+r)continue;
                    if(mythic&&C9MythicLayout.centralReserved(id,x,z,r+16))continue;
                    if(id==0&&d>395-r&&d<594+r)continue;
                    // Leave arm roads, fork roots and their districts intact.
                    double a=Math.atan2(z,x),step=Math.TAU/C9BranchDistricts.arms(id);
                    double along=Math.abs(Math.sin(Math.IEEEremainder(a-TreeScale.bend(id,d),step)))*d;
                    if(along<1.65*r+42||TreeScale.branch(id,x,z,d)<r+20)continue;
                    boolean free=true;
                    for(int k=first;k<found.size();k++){
                        Site q=found.get(k);int sep=q.radius+r+13;
                        if(Math.abs(q.x-x)<sep&&Math.abs(q.z-z)<sep){free=false;break;}
                    }
                    if(!free)continue;
                    int center=C9Land.elevation(seed,radius,id,x,z);
                    if(center==C9Land.VOID||center>83)continue;
                    if(id==5&&(center>0||center< -37))continue;
                    int deck=id==5?2:id==0?Math.max(3,center):center;
                    int lo=deck,hi=deck;
                    for(int dx=-r;dx<=r;dx+=r)for(int dz=-r;dz<=r;dz+=r){
                        int h=C9Land.elevation(seed,radius,id,x+dx,z+dz);
                        if(h==C9Land.VOID){free=false;continue;}
                        lo=Math.min(h,lo);hi=Math.max(h,hi);
                    }
                    if(!free||hi-deck>6+r/2||deck-lo>(id==5||id==0?58:10+r))continue;
                    int turn=Math.abs(x)>Math.abs(z)?(x>0?3:1):(z>0?0:2);
                    found.add(new Site(id,scale,r,x,z,deck,turn,rng.nextInt(3)));
                    count--;
                    attempt=-1;
                }
                if(count==0)break;
                }
            }
        }
        all=List.copyOf(found);
        var bins=new HashMap<Integer,List<Site>>();
        for(var q:all){
            int r=q.apron();
            for(int a=(q.x-r)>>5;a<=(q.x+r)>>5;a++)for(int b=(q.z-r)>>5;b<=(q.z+r)>>5;b++)
                bins.computeIfAbsent(key(q.id,a,b),k->new ArrayList<>()).add(q);
        }
        cells=new Site[10*side*side][];
        bins.forEach((k,list)->cells[k]=list.toArray(Site[]::new));
    }
    private int key(int id,int a,int b){return (id*side+a+shift)*side+b+shift;}
    public Site at(int id,int x,int z){
        int a=x>>5,b=z>>5;
        if(Math.abs(a)>shift||Math.abs(b)>shift)return null;
        var local=cells[key(id,a,b)];
        if(local!=null)for(Site q:local)if(Math.max(Math.abs(x-q.x),Math.abs(z-q.z))<=q.apron())return q;
        return null;
    }
}
