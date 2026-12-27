package com.everterra.next.client;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.world.phys.Vec3;
import java.util.*;
public final class AionGlossAudit {
    static final class V extends AionMeshAudit.V {
        final List<Integer> tint=new ArrayList<>();
        @Override public VertexConsumer setColor(int n){tint.add(n);return this;}
    }
    static List<Integer> sample(double age,int mode,int color,float op){V v=new V();PoseStack p=new PoseStack();
       for(boolean em:new boolean[]{false,true}) AionMaterialPass.with(p.last(),em,()->AionMaterialPass.withScene(age,mode,()->{
           AionMaterialPass.quad(v,new Vec3(1,1,9),new Vec3(2,1,9),new Vec3(2,2,9),new Vec3(1,2,9),color,op);
           AionMaterialPass.quad(v,new Vec3(1,1,9),new Vec3(1,1,10),new Vec3(1,2,10),new Vec3(1,2,9),color,op);
       }));return v.tint;}
    public static void main(String[] args){int[] colors={0x43d9f5,0x3558ce,0x9c59e8,0xf7b46e,0xaebbc9,0xd9b45f,0x19152e};
       for(int i=0;i<colors.length;i++){
           Set<Integer> motion=new HashSet<>();boolean normalDifference=false;
           for(int t=0;t<=64;t+=8){var frame=sample(t,i,colors[i],.91f);if(frame.size()!=8)throw new AssertionError("Mesh sample count "+i);motion.add(frame.get(0));normalDifference|=!frame.get(0).equals(frame.get(4));}
           if(motion.size()<3||!normalDifference)throw new AssertionError("No time/normal contrast "+i);
           System.out.printf("AION GLOSS PASS color=%06x animated tints=%d surface normal contrast=%s%n",colors[i],motion.size(),normalDifference);
       }
    }
}