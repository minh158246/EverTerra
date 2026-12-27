package com.everterra.next.client;

import com.mojang.blaze3d.vertex.*;
import net.minecraft.world.phys.Vec3;
import net.minecraft.util.LightCoordsUtil;
import java.io.*;
import java.nio.file.*;
import java.util.*;

/** Offline export of the actual native renderer's neutral phase-4 pose.
 * GLB is a static review asset, not a replacement for the native rig. */
public final class ChaosReferenceExport {
    record V(float x,float y,float z,float nx,float ny,float nz,float u,float v,int color,int light){}
    static class Collector implements VertexConsumer {
        final ArrayList<V> verts=new ArrayList<>();float x,y,z,nx,ny,nz,u,v;int color,light;boolean active;
        void flush(){if(active){for(float q:new float[]{x,y,z,nx,ny,nz,u,v})if(!Float.isFinite(q))throw new IllegalStateException("non-finite model");if(u<0||u>1||v<0||v>1)throw new IllegalStateException("UV range");verts.add(new V(x,y,z,nx,ny,nz,u,v,color,light));}}
        public VertexConsumer addVertex(float a,float b,float c){flush();active=true;x=a;y=b;z=c;nx=ny=nz=u=v=0;color=0xffffffff;light=0;return this;}
        public VertexConsumer setColor(int r,int g,int b,int a){color=(a<<24)|(r<<16)|(g<<8)|b;return this;}
        public VertexConsumer setColor(int n){color=n;return this;}
        public VertexConsumer setUv(float a,float b){u=a;v=b;return this;}
        public VertexConsumer setUv1(int a,int b){return this;}
        public VertexConsumer setUv2(int a,int b){light=a|(b<<16);return this;}
        public VertexConsumer setUv3(float a,float b){return this;}
        public VertexConsumer setNormal(float a,float b,float c){nx=a;ny=b;nz=c;return this;}
        public VertexConsumer setLineWidth(float w){return this;}
        void finish(){flush();active=false;if(verts.size()%4!=0)throw new IllegalStateException("incomplete quad");}
    }
    static OlympusBossRenderer.Frame frame(int ph,double age,int attack,double tick,int duration,int warning,int active){
        Vec3 z=Vec3.ZERO;return new OlympusBossRenderer.Frame(true,ph,attack,tick,duration,warning,active,age,0,0,0,0,0,LightCoordsUtil.FULL_BRIGHT,0,0,0,0,0,false,z,z,z,new Vec3(0,0,1),z,0,false,false,z,z,new Vec3[0],new Vec3[0],1,0,0);
    }
    public static void main(String[] args)throws Exception {
        Path out=Path.of(args[0]);Files.createDirectories(out);
        for(int ph=1;ph<=4;ph++) {
            Collector c=new Collector();OlympusBossModels.drawChaosOrigin(new PoseStack().last(),c,frame(ph,12,-1,0,0,1,0));c.finish();
            double minX=1e9,minY=1e9,minZ=1e9,maxX=-1e9,maxY=-1e9,maxZ=-1e9;
            for(V v:c.verts){minX=Math.min(minX,v.x);minY=Math.min(minY,v.y);minZ=Math.min(minZ,v.z);maxX=Math.max(maxX,v.x);maxY=Math.max(maxY,v.y);maxZ=Math.max(maxZ,v.z);}
            if(c.verts.size()<16000||c.verts.size()>200000||maxY-minY<10||maxY-minY>16)throw new IllegalStateException("unexpected model bounds or budget");
            Collector opaque=new Collector(),spectral=new Collector(),far=new Collector();
            OlympusBossModels.drawChaosOrigin(new PoseStack().last(),opaque,frame(ph,12,-1,0,0,1,0),true,1);opaque.finish();
            OlympusBossModels.drawChaosOrigin(new PoseStack().last(),spectral,frame(ph,12,-1,0,0,1,0),true,2);spectral.finish();
            OlympusBossModels.drawChaosOrigin(new PoseStack().last(),far,frame(ph,12,-1,0,0,1,0),false,0);far.finish();
            if(opaque.verts.size()+spectral.verts.size()!=c.verts.size()||spectral.verts.size()==0||far.verts.size()>=c.verts.size()||spectral.verts.stream().anyMatch(v->(v.color>>>24)==255))throw new IllegalStateException("invalid transparency partition or LOD");
            System.out.printf("CHAOS MATERIAL PASS phase=%d opaque=%d spectral=%d far=%d%n",ph,opaque.verts.size(),spectral.verts.size(),far.verts.size());
            try(DataOutputStream d=new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(out.resolve("phase-"+ph+".bin"))))){
                d.writeInt(c.verts.size());for(V v:c.verts){d.writeFloat(v.x);d.writeFloat(v.y);d.writeFloat(v.z);d.writeFloat(v.nx);d.writeFloat(v.ny);d.writeFloat(v.nz);d.writeFloat(v.u);d.writeFloat(v.v);d.writeInt(v.color);d.writeInt(v.light);}
            }
            System.out.printf("CHAOS REFERENCE pose phase=%d vertices=%d bounds [%.3f,%.3f,%.3f] -> [%.3f,%.3f,%.3f]%n",ph,c.verts.size(),minX,minY,minZ,maxX,maxY,maxZ);
        }
        for(int i=0;i<24;i++){var law=com.everterra.next.boss.ChaosOriginLaw.get(i);var c=new Collector();OlympusBossModels.drawChaosOrigin(new PoseStack().last(),c,frame(law.phase(),law.impacts()[0],i,law.impacts()[0],law.end(),law.warning(),law.end()-law.warning()));c.finish();if(c.verts.size()>200000||c.verts.size()<16000)throw new IllegalStateException("cast mesh budget "+i);System.out.println("CHAOS REFERENCE cast "+i+" vertices "+c.verts.size());}
        System.out.println("ALPHA PASS 4 phase neutral and 24 event poses finite textured native mesh");
    }
}
