package com.everterra.next.client;

import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import javax.imageio.ImageIO;

/** Software orthographic review of the exact exported geometry with UVs,
 * using CPU depth buffer. Not an in-game frame. */
public final class ChaosReferenceReview {
    record V(float x,float y,float z,float nx,float ny,float nz,float u,float v,int color){}
    record P(double x,double y,double z,V v){}
    static V[] load(Path p)throws IOException {
        try(var d=new DataInputStream(new BufferedInputStream(Files.newInputStream(p)))){
            V[] q=new V[d.readInt()];for(int i=0;i<q.length;i++){q[i]=new V(d.readFloat(),d.readFloat(),d.readFloat(),d.readFloat(),d.readFloat(),d.readFloat(),d.readFloat(),d.readFloat(),d.readInt());d.readInt();}return q;
        }
    }
    static BufferedImage render(V[] verts,BufferedImage tex,double angle,double pitch,int size){
        double a=Math.toRadians(angle),b=Math.toRadians(pitch),ca=Math.cos(a),sa=Math.sin(a),cb=Math.cos(b),sb=Math.sin(b);
        P[] p=new P[verts.length];double xmin=1e9,xmax=-1e9,ymin=1e9,ymax=-1e9;
        for(int i=0;i<p.length;i++){V v=verts[i];double x=ca*v.x-sa*v.z,w=sa*v.x+ca*v.z,y=cb*v.y-sb*w,z=sb*v.y+cb*w;p[i]=new P(x,y,z,v);xmin=Math.min(xmin,x);xmax=Math.max(xmax,x);ymin=Math.min(ymin,y);ymax=Math.max(ymax,y);}
        double scale=(size-60)/Math.max(xmax-xmin,ymax-ymin),mx=(xmin+xmax)*.5,my=(ymin+ymax)*.5;
        for(int i=0;i<p.length;i++){P q=p[i];p[i]=new P(size*.5+(q.x-mx)*scale,size*.5-(q.y-my)*scale,q.z,q.v);}
        int[] pixels=new int[size*size];double[] depth=new double[pixels.length];java.util.Arrays.fill(pixels,0xff111725);java.util.Arrays.fill(depth,-1e30);
        var transparent=new java.util.ArrayList<Integer>();
        for(int i=0;i<p.length;i+=4){if((p[i].v.color>>>24)<255){transparent.add(i);continue;}tri(p[i],p[i+1],p[i+2],tex,size,pixels,depth,false);tri(p[i],p[i+2],p[i+3],tex,size,pixels,depth,false);}
        transparent.sort(java.util.Comparator.comparingDouble(i->(p[i].z+p[i+1].z+p[i+2].z+p[i+3].z)*.25));
        for(int i:transparent){tri(p[i],p[i+1],p[i+2],tex,size,pixels,depth,true);tri(p[i],p[i+2],p[i+3],tex,size,pixels,depth,true);}
        BufferedImage im=new BufferedImage(size,size,BufferedImage.TYPE_INT_RGB);im.setRGB(0,0,size,size,pixels,0,size);return im;
    }
    static void tri(P a,P b,P c,BufferedImage tex,int size,int[] pix,double[] depth,boolean transparent){
        double sx=b.x-a.x,sy=b.y-a.y,tx=c.x-a.x,ty=c.y-a.y,det=sx*ty-sy*tx;if(Math.abs(det)<1e-7)return;
        int x0=Math.max(0,(int)Math.floor(Math.min(a.x,Math.min(b.x,c.x)))),x1=Math.min(size-1,(int)Math.ceil(Math.max(a.x,Math.max(b.x,c.x))));
        int y0=Math.max(0,(int)Math.floor(Math.min(a.y,Math.min(b.y,c.y)))),y1=Math.min(size-1,(int)Math.ceil(Math.max(a.y,Math.max(b.y,c.y))));
        int mul=a.v.color;int tile=(int)(a.v.u*4)+4*(int)(a.v.v*4);boolean glow=tile==5||tile==10||tile>=12&&tile<=14;
        double shade=glow?1.:.79+.21*Math.max(0,a.v.ny*.55+a.v.nz*.64-a.v.nx*.28);
        for(int y=y0;y<=y1;y++)for(int x=x0;x<=x1;x++){
            double dx=x+.5-a.x,dy=y+.5-a.y,j=(dx*ty-dy*tx)/det,k=(sx*dy-sy*dx)/det,i=1-j-k;
            if(i<-.0001||j<-.0001||k<-.0001)continue;double z=a.z*i+b.z*j+c.z*k;int pos=y*size+x;if(z<=depth[pos])continue;if(!transparent)depth[pos]=z;
            double u=a.v.u*i+b.v.u*j+c.v.u*k,v=a.v.v*i+b.v.v*j+c.v.v*k;int tx0=Math.clamp((int)(u*tex.getWidth()),0,tex.getWidth()-1),ty0=Math.clamp((int)(v*tex.getHeight()),0,tex.getHeight()-1);
            int t=tex.getRGB(tx0,ty0);int r=Math.min(255,(int)((t>>16&255)*(mul>>16&255)/255.*shade)),g=Math.min(255,(int)((t>>8&255)*(mul>>8&255)/255.*shade)),bl=Math.min(255,(int)((t&255)*(mul&255)/255.*shade));
            if(transparent){int old=pix[pos];double alpha=(mul>>>24)/255.;r=(int)(r*alpha+(old>>16&255)*(1-alpha));g=(int)(g*alpha+(old>>8&255)*(1-alpha));bl=(int)(bl*alpha+(old&255)*(1-alpha));}pix[pos]=0xff000000|r<<16|g<<8|bl;
        }
    }
    public static void main(String[] args)throws Exception{
        V[] q=load(Path.of(args[0]));BufferedImage texture=ImageIO.read(Path.of(args[1]).toFile());Path out=Path.of(args[2]);Files.createDirectories(out);
        ImageIO.write(render(q,texture,0,0,1280),"png",out.resolve("Chaos-reference-front.png").toFile());
        ImageIO.write(render(q,texture,34,5,1280),"png",out.resolve("Chaos-reference-three-quarter.png").toFile());
        ImageIO.write(render(q,texture,180,3,1280),"png",out.resolve("Chaos-reference-back.png").toFile());
    }
}
