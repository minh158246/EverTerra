package com.everterra.next.client;

import com.everterra.next.boss.TemporalCollapse;
import com.google.gson.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.joml.Quaternionf;

/** Samples the GeckoLib animation on the existing EverTerra joint hierarchy. */
final class CollapsePose {
    record Track(String bone,double[] at,float[][] angles){}
    private static final List<Track> TRACKS=load();
    private static List<Track> load(){
        var tracks=new ArrayList<Track>();
        try(var input=CollapsePose.class.getResourceAsStream("/assets/everterra_next/geckolib/animations/chronos.animation.json")){
            var clip=JsonParser.parseReader(new InputStreamReader(Objects.requireNonNull(input),StandardCharsets.UTF_8))
                .getAsJsonObject().getAsJsonObject("animations").getAsJsonObject(TemporalCollapse.CLIP);
            for(var e:clip.getAsJsonObject("bones").entrySet()){
                var frames=new TreeMap<Double,JsonArray>();
                e.getValue().getAsJsonObject().getAsJsonObject("rotation").entrySet()
                    .forEach(k->frames.put(Double.parseDouble(k.getKey())*20,k.getValue().getAsJsonArray()));
                double[] at=new double[frames.size()];float[][] a=new float[frames.size()][3];int i=0;
                for(var frame:frames.entrySet()){
                    at[i]=frame.getKey();
                    for(int j=0;j<3;j++)a[i][j]=(float)Math.toRadians(frame.getValue().get(j).getAsDouble()*(j==1?1:-1));
                    i++;
                }
                tracks.add(new Track(e.getKey(),at,a));
            }
        }catch(IOException ex){throw new UncheckedIOException(ex);}
        return List.copyOf(tracks);
    }
    static void apply(double tick,Map<String,Integer> ids,Quaternionf[] joints){
        final float weight=(float)(TemporalCollapse.ease(tick/7)*TemporalCollapse.ease((TemporalCollapse.END-tick)/12));
        Quaternionf target=new Quaternionf();
        for(var tr:TRACKS){
            int j=0;while(j+1<tr.at.length&&tr.at[j+1]<=tick)j++;
            int k=Math.min(j+1,tr.at.length-1);
            float r=k==j?0:(float)Math.max(0,(tick-tr.at[j])/(tr.at[k]-tr.at[j]));
            var a=tr.angles[j];var b=tr.angles[k];
            target.rotationZYX(a[2]+(b[2]-a[2])*r,a[1]+(b[1]-a[1])*r,a[0]+(b[0]-a[0])*r);
            var q=joints[ids.get(tr.bone)];
            if(tr.bone.endsWith("_ring")||tr.bone.equals("rear_hands"))q.mul(target);
            else q.slerp(target,weight);
        }
    }
}
