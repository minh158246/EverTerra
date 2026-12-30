package com.everterra.next.c9;

import java.util.*;

/** Secondary sites on native dry land. Do not consume the RNG or change the order of old loot sites. */
public final class C9FieldSites {
    private static final int[] TARGET={3,5,14,3,5,7,10,4,8,3};
    private final List<List<C9Sites.Site>> realms=new ArrayList<>();
    private final C9Sites.Site[] cells;
    private final int shift,side;
    public List<C9Sites.Site> in(int id){return realms.get(id);}
    private int key(int id,int a,int b){return (id*side+a+shift)*side+b+shift;}
    public C9Sites.Site at(int id,int x,int z){
        if(Math.abs(x>>4)>shift||Math.abs(z>>4)>shift)return null;
        var s=cells[key(id,x>>4,z>>4)];
        return s!=null&&Math.max(Math.abs(x-s.x()),Math.abs(z-s.z()))<=s.apron()?s:null;
    }
    public C9FieldSites(long seed,int radius,C9Sites old){
        shift=radius/16+2;side=2*shift+1;
        cells=new C9Sites.Site[10*side*side];
        for(int id=0;id<10;id++){
            var rng=new SplittableRandom(C9Land.hash(seed^0x6c616e64L,id,radius));
            var list=new ArrayList<C9Sites.Site>();
            List<C9Sites.Site> prior=new ArrayList<>();
            for(var q:old.all())if(q.id()==id)prior.add(q);
            int wanted=Math.max(1,(int)Math.round(TARGET[id]*Math.min(1.5,Math.pow(radius/736.,2))));
            int inner=Math.min(id==0?246:285,(int)(radius*.58)),outer=(int)(radius*(id==0?.92:.85))-19;
            // Best candidate sampling. The first location prefers distant ground,
            // subsequent ones favor gaps between settlements.
            for(int n=0;n<wanted;n++){
                C9Sites.Site chosen=null;
                double best=-1;
                for(int k=0;k<(id==0?6800:2400);k++){
                    if(k>=420&&chosen!=null)break;
                    int x=rng.nextInt(-outer,outer),z=rng.nextInt(-outer,outer);
                    double d=Math.hypot(x,z);
                    if(d<inner||d>outer||id==0&&d>370&&d<615)continue;
                    if(x>0&&x<325&&Math.abs(z)<78)continue;
                    double a=Math.IEEEremainder(Math.atan2(z,x)-TreeScale.bend(id,d),Math.TAU/C9BranchDistricts.arms(id));
                    if(Math.abs(Math.sin(a))*d<52||TreeScale.branch(id,x,z,d)<36)continue;
                    double score=list.isEmpty()?d:2*outer;
                    for(var s:list)score=Math.min(score,Math.hypot(x-s.x(),z-s.z()));
                    if(score<74)continue;
                    double gap=128;
                    for(var s:prior)gap=Math.min(gap,Math.max(Math.abs(s.x()-x),Math.abs(s.z()-z))-s.apron());
                    if(gap<23)continue;
                    score+=gap*.45;
                    if(score<=best)continue;
                    int h=C9Land.elevation(seed,radius,id,x,z);
                    if(h==C9Land.VOID||h>76||((id==0||id==5)&&h<2))continue;
                    if(!terrain(seed,radius,id,x,z,h))continue;
                    int turn=Math.abs(x)>Math.abs(z)?(x>0?3:1):(z>0?0:2);
                    chosen=new C9Sites.Site(id,C9Sites.Scale.MEDIUM,8,x,z,h,turn,n%3);
                    best=score;
                }
                if(chosen==null)break;
                list.add(chosen);
                for(int a=(chosen.x()-13)>>4;a<=(chosen.x()+13)>>4;a++)
                    for(int b=(chosen.z()-13)>>4;b<=(chosen.z()+13)>>4;b++){
                        int idx=key(id,a,b);
                        if(cells[idx]!=null)throw new IllegalStateException("Field lot overlap");
                        cells[idx]=chosen;
                    }
            }
            realms.add(List.copyOf(list));
        }
    }
    private static boolean terrain(long seed,int radius,int id,int x,int z,int height){
        for(int i=-8;i<=8;i++)for(int j=-8;j<=8;j++){
            int h=C9Land.elevation(seed,radius,id,x+i,z+j);
            if(h==C9Land.VOID||Math.abs(h-height)>(id==4||id==7?9:5)||((id==0||id==5)&&h<1))return false;
        }
        return true;
    }
}
