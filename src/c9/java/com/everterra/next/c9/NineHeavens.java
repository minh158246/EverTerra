package com.everterra.next.c9;

import java.nio.file.*;
import java.io.*;
import java.util.*;
import com.google.gson.Gson;

public final class NineHeavens {
    public static final int MIN=-2032, MAX=14399, GAP=1152, STEP=1536, THICKNESS=384;
    public static final int SURFACE=-1;
    public record Settings(int c9_y_origin_offset,int minDistance,int preferredMin,int preferredMax,
                            int maxDistance,int realmRadius){}
    public record Entry(int id,String name,int logicalCenter,C9LayerDefinition.Profile rule){}
    public final Settings settings;
    public final List<C9LayerDefinition> layers;
    public NineHeavens(Settings s,Entry[] data){
        settings=s;
        if(s.minDistance<2048||s.minDistance>s.preferredMin||s.preferredMin>s.preferredMax||
            s.preferredMax>s.maxDistance||s.maxDistance>1000000||s.realmRadius<400||s.realmRadius>1600||
            Math.abs((long)s.c9_y_origin_offset)>384||s.c9_y_origin_offset%16!=0)
            throw new IllegalArgumentException("Unsafe C9 placement settings");
        layers=Arrays.stream(data).map(e->{
            int y=toWorldY(e.logicalCenter);
            return new C9LayerDefinition(e.id,e.name,e.logicalCenter,y,THICKNESS,y-192,y+191,e.rule);
        }).toList();
        validate();
    }
    public int toWorldY(int logicalDepth){return Math.addExact(settings.c9_y_origin_offset,logicalDepth);}
    public C9LayerDefinition layer(int id){return layers.get(id);}
    public int realm(int y){
        int id=Math.floorDiv(y-settings.c9_y_origin_offset+192,STEP);
        if(id==-1)id=0;
        return id>=0 && id<=9 && layer(id).contains(y)?id:SURFACE;
    }
    public void validate(){
        if(layers.size()!=10)throw new IllegalArgumentException("Need nine tiers and Nether Root");
        for(int i=0;i<10;i++){
            var l=layer(i);var r=l.rule();
            if(r.time()==null||!java.util.Set.of("dawn","day","noon","dusk","night").contains(r.time())||
               r.weatherProfile()==null||!java.util.Set.of("ash","soul","breeze","rift","thunder","tide","storm","spores","pollen","stars").contains(r.weatherProfile()))
                throw new IllegalArgumentException("Invalid environment profile at layer "+i);
            if(l.layerId()!=i||l.logicalCenterDepth()!=(i==0?-STEP:i*STEP)||
                l.lowerBoundaryY()<MIN||l.upperBoundaryY()>MAX||
                l.upperBoundaryY()-l.lowerBoundaryY()+1!=THICKNESS||
                i>1 && l.lowerBoundaryY()-layer(i-1).upperBoundaryY()-1!=GAP||
                r.requiredUnlock() < -1 || r.requiredUnlock()>9 ||
                r.structureSpacing()<48||r.structureSpacing()>512||
                !(r.gravityProfile()>0&&r.gravityProfile()<=2)||!(r.damage()>=0&&r.damage()<=8)||
                r.eastWestRatio()<0||r.eastWestRatio()>100||r.light()<0||r.light()>15)
                throw new IllegalArgumentException("Invalid layer "+i);
            int parent=i;
            for(int n=0;parent>=0;n++){
                if(n>=10||parent>9)throw new IllegalArgumentException("Circular C9 unlock chain");
                parent=layer(parent).rule().requiredUnlock();
            }
        }
    }
    public static NineHeavens load(Path file) throws IOException {
        Gson gson=new Gson();
        try(InputStream in=Objects.requireNonNull(NineHeavens.class.getResourceAsStream("/c9/realms.json"))){
            var data=gson.fromJson(new InputStreamReader(in,java.nio.charset.StandardCharsets.UTF_8),Entry[].class);
            Settings defaults=new Settings(0,10000,12000,18000,25000,736);
            if(file==null)return new NineHeavens(defaults,data);
            if(!Files.exists(file)){
                Files.createDirectories(file.getParent());
                Files.writeString(file,gson.toJson(defaults),StandardOpenOption.CREATE_NEW);
            }
            return new NineHeavens(gson.fromJson(Files.readString(file),Settings.class),data);
        }
    }
    public String report(){
        var t=new StringBuilder("# C9 geometry · Nine Heavens\n\n");
        t.append("Minecraft 26.3 · P144 isolated Overworld. Inclusive Y −2032..14399, height 16432, 1027 sections. ")
            .append("The stock P132 preset ends at 2031 and cannot hold tiers 2–9. ")
            .append("The existing height prototype uses positive altitude, not negative depth. ")
            .append("Mapping is `toWorldY(d) = d + c9_y_origin_offset`, offset ").append(settings.c9_y_origin_offset)
            .append(". Change the offset only before world creation. Nether Root is an extra lower realm, outside the nine.\n\n")
            .append("|Layer|Name|Logical|Center Y|Lower|Upper|Thickness|Empty gap to next|\n|---|---|---|---|---|---|---|---|\n");
        for(var l:layers)t.append("|"+l.layerId()+"|"+l.displayName()+"|"+l.logicalCenterDepth()+"|"+l.actualCenterY()+"|"+
            l.lowerBoundaryY()+"|"+l.upperBoundaryY()+"|"+l.thickness()+"|"+(l.layerId()==0?"ordinary surface":l.layerId()==9?"—":GAP)+"|\n");
        return t.append("\nThe eight gaps are air except for the protected World Tree crossing. The surface remains at its native altitude.\n").toString();
    }
}
