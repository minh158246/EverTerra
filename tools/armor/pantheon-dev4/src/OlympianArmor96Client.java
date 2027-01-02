package com.everterra.next.client;

import com.everterra.next.mining.OlympianArmor96;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import net.fabricmc.fabric.api.client.rendering.v1.ArmorRenderer;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import java.io.*;
import java.util.*;

/** Latest authored Olympian armor geometry, isolated visual integration candidate.
 * Actual Fabric context poses + normal entity illumination; no gameplay hooks. */
public final class OlympianArmor96Client {
    static final String[] NAME={"athena","ares","hephaestus","hermes"};
    static final String PREFIX="assets/everterra_next/divine_pantheon_latest/";
    static final String TEXTURE="textures/entity/divine_pantheon_latest/";
    static final float[] REST_X={0,0,-5,5,-2,2};
    static final float[] REST_Y={0,0,-2,-2,-12,-12};
    static final long[] FRAMES=new long[4];
    static final long[] DRAWN=new long[4];
    static final int[] TRIANGLES=new int[4];
    static final int MAX_VERTICES=180_000;
    static final int MAX_COORD=64;
    private OlympianArmor96Client(){}
    public static long frames(int k){return FRAMES[Math.clamp(k,0,3)];}
    public static long drawn(int k){return DRAWN[Math.clamp(k,0,3)];}
    public static int triangles(int k){return TRIANGLES[Math.clamp(k,0,3)];}
    public static void register(){
        ArmorRenderer.register(new Renderer(0),OlympianArmor96.OWLCREST_HELM);
        ArmorRenderer.register(new Renderer(1),OlympianArmor96.WARBORN_PLATE);
        ArmorRenderer.register(new Renderer(2),OlympianArmor96.DIVINE_FORGED_GREAVES);
        ArmorRenderer.register(new Renderer(3),OlympianArmor96.TALARIA);
    }
    record Vertex(float x,float y,float z,float nx,float ny,float nz,float u,float v,int argb) {
        void emit(PoseStack.Pose p,VertexConsumer out,int light,int alpha,boolean glow){
            float lift=glow?.00045f:0f;
            out.addVertex(p,x+nx*lift,y+ny*lift,z+nz*lift).setColor((argb&0xffffff)|(alpha<<24)).setUv(u,v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light).setNormal(p,nx,ny,nz);
        }
    }
    static Vertex readVertex(DataInputStream in,int joint)throws IOException {
        float x=in.readFloat(),y=in.readFloat(),z=in.readFloat();
        float nx=in.readFloat(),ny=in.readFloat(),nz=in.readFloat(),u=in.readFloat(),v=in.readFloat();
        int color=in.readInt();
        for(float f:new float[]{x,y,z,nx,ny,nz,u,v}) if(!Float.isFinite(f))throw new IOException("Non-finite mesh");
        if(Math.abs(x)>MAX_COORD||Math.abs(y)>MAX_COORD||Math.abs(z)>MAX_COORD||u<0||u>1||v<0||v>1)
            throw new IOException("Vertex outside native armor budget");
        float length=(float)Math.sqrt(nx*nx+ny*ny+nz*nz);
        if(length<.001f||length>2)throw new IOException("Invalid vertex normal");
        return new Vertex((x-REST_X[joint])/16f,-(y-REST_Y[joint])/16f,z/16f,nx/length,-ny/length,nz/length,u,v,color);
    }
    @SuppressWarnings("unchecked")
    static List<Vertex>[] load(int kind,boolean glow){
        var resource=PREFIX+NAME[kind]+(glow?".glow":".mesh");
        try(var raw=OlympianArmor96Client.class.getClassLoader().getResourceAsStream(resource)){
            if(raw==null)throw new IOException("Missing "+resource);
            try(var in=new DataInputStream(new BufferedInputStream(raw))){
                if(in.readInt()!=0x44504131)throw new IOException("Expected DPA1");
                int n=in.readInt();if((!glow&&n<=0)||n<0||n%3!=0||n>MAX_VERTICES)throw new IOException("Invalid vertex count: "+n);
                var groups=(List<Vertex>[])new List<?>[6];
                for(int j=0;j<6;j++)groups[j]=new ArrayList<>();
                for(int i=0;i<n;i+=3){
                    int j=in.readUnsignedByte();if(j>5)throw new IOException("Invalid joint");
                    Vertex a=readVertex(in,j);
                    if(in.readUnsignedByte()!=j)throw new IOException("Triangle spans joints");
                    Vertex b=readVertex(in,j);
                    if(in.readUnsignedByte()!=j)throw new IOException("Triangle spans joints");
                    Vertex c=readVertex(in,j);
                    // Y axis reflection reverses orientation. Flip b/c to preserve outward winding.
                    groups[j].add(a);groups[j].add(c);groups[j].add(b);
                }
                if(in.read()!=-1)throw new IOException("Trailing data");
                if(!glow)TRIANGLES[kind]=n/3;
                for(int j=0;j<6;j++)groups[j]=List.copyOf(groups[j]);
                if(!glow)System.out.println("Pantheon latest native "+NAME[kind]+" triangles="+n/3);
                return groups;
            }
        }catch(IOException e){throw new UncheckedIOException(e);}
    }
    static final int[] CAP={5,10,5,100};
    static final class Renderer implements ArmorRenderer {
        final int kind;
        final List<Vertex>[] groups,glowGroups;
        final Identifier texture;
        Renderer(int k){
            kind=k;groups=load(k,false);glowGroups=load(k,true);
            texture=Identifier.fromNamespaceAndPath("everterra_next",TEXTURE+NAME[k]+".png");
        }
        void submit(PoseStack pose,SubmitNodeCollector collector,HumanoidModel<HumanoidRenderState> context,List<Vertex>[] data,RenderType type,int light,int alpha,boolean glow){
            ModelPart[] parts={context.head,context.body,context.rightArm,context.leftArm,context.rightLeg,context.leftLeg};
            boolean quads=type.primitiveTopology()==PrimitiveTopology.QUADS;
            if(!quads&&type.primitiveTopology()!=PrimitiveTopology.TRIANGLES)
                throw new IllegalStateException("Unsupported armor topology "+type.primitiveTopology());
            pose.pushPose();context.root().translateAndRotate(pose);
            for(int j=0;j<6;j++){
                List<Vertex> vertices=data[j];if(vertices.isEmpty())continue;
                pose.pushPose();parts[j].translateAndRotate(pose);
                collector.order(glow?1:0).submitCustomGeometry(pose,type,(snapshot,consumer)->{
                    if(!glow)DRAWN[kind]++;
                    for(int v=0;v<vertices.size();v+=3){
                        vertices.get(v).emit(snapshot,consumer,light,alpha,glow);
                        vertices.get(v+1).emit(snapshot,consumer,light,alpha,glow);
                        Vertex last=vertices.get(v+2);last.emit(snapshot,consumer,light,alpha,glow);
                        if(quads)last.emit(snapshot,consumer,light,alpha,glow);
                    }
                });
                pose.popPose();
            }
            pose.popPose();
        }
        @Override public void render(PoseStack pose,SubmitNodeCollector collector,ItemStack stack,HumanoidRenderState state,
            EquipmentSlot slot,int light,HumanoidModel<HumanoidRenderState> context){
            FRAMES[kind]++;
            RenderType type=stack.hasFoil()?RenderTypes.armorCutoutNoCullGlint(texture):RenderTypes.armorCutoutNoCull(texture);
            submit(pose,collector,context,groups,type,light,255,false);
            // Preserve original resource-linked active-only glow behavior. The mesh
            // mask selects just authored gem, heat and inlay details.
            if(state instanceof AvatarRenderState a&&state.distanceToCameraSq<52*52){
                float q=(float)Math.clamp((double)OlympianArmor98Status.resource(a.id,kind)/CAP[kind],0,1);
                boolean asc=OlympianArmor98Status.ascended(a.id);
                if(q>0||asc){
                    int alpha=(int)Math.clamp(50+q*150+(asc?45:0),0,240);
                    submit(pose,collector,context,glowGroups,RenderTypes.entityTranslucentEmissive(texture),LightCoordsUtil.FULL_BRIGHT,alpha,true);
                }
            }
        }
    }
}
