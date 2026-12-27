package com.everterra.next.client;
import com.mojang.blaze3d.vertex.*;
import com.everterra.next.mining.OlympianSpellVisualPayload;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import java.security.MessageDigest;
import java.util.HexFormat;
public final class AionCageVisibilityAudit {
    static final class V extends AionMeshAudit.V {
        final MessageDigest h;int lastArgb;long nearAlpha;
        V(){try{h=MessageDigest.getInstance("SHA-256");}catch(Exception e){throw new RuntimeException(e);}}
        void feed(int i){h.update((byte)i);h.update((byte)(i>>>8));h.update((byte)(i>>>16));h.update((byte)(i>>>24));}
        void f(float x){feed(Float.floatToIntBits(x));}
        @Override public VertexConsumer addVertex(float x,float y,float z){super.addVertex(x,y,z);f(x);f(y);f(z);return this;}
        @Override public VertexConsumer setColor(int i){feed(i);lastArgb=i;if((i>>>24)<110)nearAlpha++;return this;}
        @Override public VertexConsumer setUv(float x,float y){super.setUv(x,y);f(x);f(y);return this;}
        @Override public VertexConsumer setNormal(float x,float y,float z){super.setNormal(x,y,z);f(x);f(y);f(z);return this;}
        @Override public VertexConsumer setUv1(int x,int y){feed(x);feed(y);return this;}
        @Override public VertexConsumer setUv2(int x,int y){feed(x);feed(y);return this;}
        String hash(){return HexFormat.of().formatHex(h.digest());}
    }
    static V cast(int mode,Vec3 center){V v=new V();PoseStack s=new PoseStack();int r=mode==1?12:28,dt=mode==1?120:240,age=mode==1?65:130;var p=new OlympianSpellVisualPayload("minecraft:overworld",0,40+mode,Vec3.ZERO,new Vec3(0,0,1),r,dt);
        for(boolean e:new boolean[]{false,true})AionMaterialPass.with(s.last(),e,()->AionSpellVisual.draw(new Matrix4f(),v,p,age,center,1));return v;
    }
    static V quad(double z,boolean fade){V v=new V();PoseStack s=new PoseStack();Vec3 a=new Vec3(-.45,-.6,z),b=new Vec3(.45,-.6,z),c=new Vec3(.45,.6,z),d=new Vec3(-.45,.6,z);
        for(boolean e:new boolean[]{false,true})AionMaterialPass.with(s.last(),e,()->{Runnable r=()->AionMaterialPass.quad(v,a,b,c,d,0x192239,.94f);if(fade)AionMaterialPass.withCageVisibility(r);else r.run();});return v;
    }
    public static void main(String[] args){if(args.length>0&&args[0].equals("hash")){for(int mode:new int[]{1,9}){V distant=cast(mode,new Vec3(100,30,110)),near=cast(mode,new Vec3(0,-1.6,mode==1?12:28));System.out.println("AION CAGE HASH mode="+mode+" far="+distant.hash()+" vertices="+distant.count+" near="+near.hash()+" nearAlpha="+near.nearAlpha+" nearVertices="+near.count);}return;}
        int previous=-1;for(double z:new double[]{.2,.8,1.2,1.8,2.4,3,5}){V a=quad(z,true),b=quad(z,false);int alpha=a.lastArgb>>>24;if(a.count!=b.count||alpha<previous||alpha>(b.lastArgb>>>24))throw new AssertionError("visibility monotonic/count mismatch");if(z>=3&&!a.hash().equals(b.hash()))throw new AssertionError("distant bytes changed");if(z<1&&alpha>35)throw new AssertionError("near bar insufficient fade");previous=alpha;System.out.println("AION CAGE ALPHA PASS distance="+z+" alpha="+alpha);}
        var outside=quad(1,false);if((outside.lastArgb>>>24)<235)throw new AssertionError("fade scope leaked");System.out.println("AION CAGE VISIBILITY SCOPE PASS");
    }
}
