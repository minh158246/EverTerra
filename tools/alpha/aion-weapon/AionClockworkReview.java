package com.everterra.next.client;
import com.mojang.blaze3d.vertex.*;
import com.everterra.next.mining.OlympianSpellVisualPayload;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import java.awt.*;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.io.File;
import java.util.*;
public final class AionClockworkReview {
    record Face(float[] xyz,int rgba){}
    static class V extends AionMeshAudit.V {
        final ArrayList<Face> faces=new ArrayList<>();float[] xyz=new float[12];int index=0,color;
        @Override public VertexConsumer addVertex(float x,float y,float z){if(index==12){faces.add(new Face(xyz,color));xyz=new float[12];index=0;}xyz[index++]=x;xyz[index++]=y;xyz[index++]=z;return this;}
        @Override public VertexConsumer setColor(int n){color=n;return this;}
        void flush(){if(index==12){faces.add(new Face(xyz,color));index=0;}}
    }
    record Poly(Polygon p,int rgba,double depth){}
    static BufferedImage render(int mode,int ticks,double r,int duration){
        var eye=new Vec3(r*1.18,r*.89,-r*1.83);var forward=eye.scale(-1).normalize();var right=forward.cross(new Vec3(0,1,0)).normalize();var up=right.cross(forward).normalize();
        V v=new V();PoseStack pose=new PoseStack();var payload=new OlympianSpellVisualPayload("minecraft:overworld",0,mode+40,Vec3.ZERO,new Vec3(0,0,1),(float)r,duration);
        for(boolean em:new boolean[]{false,true})AionMaterialPass.with(pose.last(),em,()->AionSpellVisual.draw(new Matrix4f(),v,payload,ticks,eye.scale(-1),1));v.flush();
        int W=700,H=480;BufferedImage img=new BufferedImage(W,H,BufferedImage.TYPE_INT_RGB);Graphics2D g=img.createGraphics();g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);g.setColor(new Color(14,20,36));g.fillRect(0,0,W,H);
        ArrayList<Poly> polys=new ArrayList<>();for(Face f:v.faces){Polygon p=new Polygon();double depth=0;boolean skip=false;for(int k=0;k<4;k++){Vec3 q=new Vec3(f.xyz[k*3],f.xyz[k*3+1]-r*.28,f.xyz[k*3+2]);double d=q.dot(forward);if(d<=.02){skip=true;break;}depth+=d;p.addPoint((int)(W*.5+q.dot(right)*490/d),(int)(H*.48-q.dot(up)*490/d));}if(!skip)polys.add(new Poly(p,f.rgba,depth*.25));}
        polys.sort(Comparator.comparingDouble(Poly::depth).reversed());for(var p:polys){g.setColor(new Color(p.rgba,true));g.fillPolygon(p.p);}
        g.setColor(Color.WHITE);g.setFont(new Font("Dialog",Font.BOLD,16));g.drawString("CPU MESH REVIEW (no textures)  |  mode "+mode+"  |  tick "+ticks,12,24);g.dispose();return img;
    }
    public static void main(String[] args)throws Exception{int[] modes={1,1,1,4,4,4,9,9,9},times={20,65,105,45,148,178,44,130,198},dur={120,120,120,200,200,200,240,240,240};double[] radius={12,12,12,24,24,24,28,28,28};BufferedImage out=new BufferedImage(2100,1440,BufferedImage.TYPE_INT_RGB);Graphics2D g=out.createGraphics();for(int i=0;i<modes.length;i++)g.drawImage(render(modes[i],times[i],radius[i],dur[i]),i%3*700,i/3*480,null);g.dispose();ImageIO.write(out,"PNG",new File(args[0]));}
}
