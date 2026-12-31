package com.everterra.next.c9;

import com.everterra.next.client.C9SkyStyle;
import java.util.HashSet;
import java.util.Arrays;
import java.util.Locale;

/** Pure profile validation; no client classloader, GL device, world or render loop. */
public final class C9SkyStyleAudit {
    private static void ck(boolean condition,String message) {
        if(!condition)throw new AssertionError(message);
    }
    public static void main(String[] args) {
        var names=new HashSet<String>();
        var sky=new HashSet<Integer>();
        var fog=new HashSet<Integer>();
        var signatures=new HashSet<String>();
        var cloudSignatures=new HashSet<Integer>();
        for(int id=0;id<10;id++){
            var style=C9SkyStyle.of(id);
            var cloud=C9SkyStyle.cloud(id);
            int center=C9SkyStyle.center(id);
            ck(cloudSignatures.add(cloud.tint())&&cloud.alpha()>0&&cloud.alpha()<=1&&cloud.rangeChunks()<=18,"native cloud profile "+id);
            ck(C9SkyStyle.cloudHeight(id,0)>center&&C9SkyStyle.cloudHeight(id,0)<center+768,"cloud outside realm "+id);
            ck(C9SkyStyle.realmAt(center)==id&&C9SkyStyle.realmAt(center+570)==id,"sky above terrain "+id);
            ck(C9SkyStyle.sectionVisible(center,center+114)&&C9SkyStyle.sectionVisible(center+570,center-184),"preserve current tree/terrain "+id);
            for(int other=0;other<10;other++)if(id!=other){
                int y=C9SkyStyle.center(other);
                ck(!C9SkyStyle.sectionVisible(center,y)&&!C9SkyStyle.sectionVisible(center+570,y-184),"foreign terrain visible "+id+" -> "+other);
            }
            ck(!C9SkyStyle.sectionVisible(center,64),"ordinary ground leaked into realm "+id);
            ck(names.add(style.name())&&sky.add(style.sky())&&fog.add(style.fog()),"repeated realm sky "+id);
            ck(style.bodies().length>=1&&style.bodies().length<=3,"sprite performance bound "+id);
            ck(style.fogClear()>style.fogStorm()&&style.fogStorm()>100,"fog range "+id);
            ck(style.fogStart()>0&&style.fogStart()<1,"fog start "+id);
            ck(style.skyFloor()+style.skyDayGain()<=1.001f,"overbright sky "+id);
            String signature=Arrays.stream(style.bodies()).map(b->b.moon()+":"+b.anchor()+":"+b.azimuth()+":"+b.angle()+":"+b.size()+":"+b.phase()).reduce("",(a,b)->a+"/"+b);
            ck(signatures.add(signature),"recolored celestial geometry "+id);
            for(var b:style.bodies()){
                ck(b.opacity()>0&&b.opacity()<=1&&b.size()>=.3f&&b.size()<=2,"sphere/sprite bounds "+id);
                ck(!b.moon()||b.phase()>=-1&&b.phase()<8,"native moon atlas phase "+id);
                ck(Float.isFinite(C9SkyStyle.angle(b,-1.4f,1.75f)),"non-finite rotation "+id);
            }
            for(float intensity:new float[]{0,.25f,.5f,.75f,1}){
                float visible=C9SkyStyle.visibility(intensity,style);
                ck(visible>=style.fogStorm()-.01f&&visible<=style.fogClear()+.01f,"storm visibility "+id);
                for(float light:new float[]{0,.25f,.5f,.75f,1}){
                    float stars=C9SkyStyle.stars(light,intensity,style);
                    ck(Float.isFinite(stars)&&stars>=0&&stars<=1,"star brightness "+id);
                }
            }
            System.out.printf(Locale.ROOT,"C9 SKY STYLE PASS %d %s %d bodies sky=%06x fog=%06x clear=%.0f storm=%.0f%n",
                id,style.name(),style.bodies().length,style.sky(),style.fog(),style.fogClear(),style.fogStorm());
        }
        ck(C9SkyStyle.realmAt(64)==-1&&C9SkyStyle.sectionVisible(64,320),"ordinary surface preserved");
        ck(C9SkyStyle.clearAir(2)&&C9SkyStyle.clearAir(6)&&!C9SkyStyle.clearAir(1)&&!C9SkyStyle.clearAir(3),"clear/fog identity");
        ck(Arrays.stream(C9SkyStyle.of(6).bodies()).noneMatch(C9SkyStyle.Body::moon),"Olympus solar identity");
        ck(Arrays.stream(C9SkyStyle.of(3).bodies()).allMatch(C9SkyStyle.Body::moon)&&C9SkyStyle.of(3).bodies().length==2,"Taixu binary moons");
        ck(Arrays.stream(C9SkyStyle.of(9).bodies()).allMatch(C9SkyStyle.Body::moon)&&C9SkyStyle.of(9).bodies().length==3,"Crown triple moons");
        ck(C9SkyStyle.of(2).bodies()[1].phase()==-1,"Midgard native phase");
        System.out.println("PASS all 10 unique sky/cloud profiles, isolated section bands, and bounded vanilla draws");
    }
}
