package com.everterra.next.client;

import com.everterra.next.mining.OlympianArmor96;
import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.ArmorRenderer;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/** Custom raised, joint-attached armor geometry rather than a recolored vanilla mesh.
 * Uses the native Fabric armor renderer's transform-copy model so crouch, swim and
 * Better Combat's player animation use the same joint pose as the wearer. */
public final class OlympianArmor96Client {
    private static final Identifier ATLAS=Identifier.fromNamespaceAndPath("everterra_next","textures/entity/equipment/olympian_armor_atlas.png");
    private OlympianArmor96Client(){}
    public static void register(){
        ArmorRenderer.register(new Renderer(0),OlympianArmor96.OWLCREST_HELM);
        ArmorRenderer.register(new Renderer(1),OlympianArmor96.WARBORN_PLATE);
        ArmorRenderer.register(new Renderer(2),OlympianArmor96.DIVINE_FORGED_GREAVES);
        ArmorRenderer.register(new Renderer(3),OlympianArmor96.TALARIA);
    }
    private static final class Renderer implements ArmorRenderer{
        private final HumanoidModel<HumanoidRenderState> model;
        Renderer(int kind){model=new HumanoidModel<>(geometry(kind).bakeRoot());}
        @Override public void render(PoseStack pose,SubmitNodeCollector collector,ItemStack stack,HumanoidRenderState state,EquipmentSlot slot,int light,HumanoidModel<HumanoidRenderState> context){
            var render=stack.hasFoil()?RenderTypes.armorCutoutNoCullGlint(ATLAS):RenderTypes.armorCutoutNoCull(ATLAS);
            ArmorRenderer.submitTransformCopyingModel(context,state,model,state,false,collector.order(0),pose,render,light,OverlayTexture.NO_OVERLAY,-1,null,state.outlineColor);
        }
    }
    private static CubeListBuilder empty(){return CubeListBuilder.create();}
    private static CubeListBuilder box(CubeListBuilder b,int m,float x,float y,float z,float sx,float sy,float sz){
        return b.texOffs((m%4)*64,(m/4)*64).addBox(x,y,z,sx,sy,sz);
    }
    private static PartDefinition part(PartDefinition root,String n,CubeListBuilder b,float x,float y,float z){
        return root.addOrReplaceChild(n,b,PartPose.offset(x,y,z));
    }
    private static PartDefinition angled(PartDefinition parent,String n,CubeListBuilder b,float x,float y,float z,float xr,float yr,float zr){
        return parent.addOrReplaceChild(n,b,PartPose.offsetAndRotation(x,y,z,xr,yr,zr));
    }
    public static LayerDefinition geometry(int kind){
        var mesh=new MeshDefinition();var root=mesh.getRoot();
        CubeListBuilder head=empty(),body=empty(),right=empty(),left=empty(),rleg=empty(),lleg=empty();
        if(kind==0){
            // Open face, upper dome, raised eye-wing brow and separate segmented cheek guards.
            box(head,3,-4.5f,-8.55f,-4.25f,9,3.15f,8.5f);
            box(head,3,-4.62f,-6.7f,-2.8f,1.05f,6.0f,7.25f);
            box(head,3,3.57f,-6.7f,-2.8f,1.05f,6,7.25f);
            box(head,3,-3.65f,-6.4f,3.55f,7.3f,5.9f,1.1f);
            box(head,0,-4.63f,-6.65f,-4.66f,9.26f,1.0f,1.05f);
            box(head,1,-4.65f,-7.62f,-4.53f,9.3f,.55f,8.9f);
            box(head,5,-.4f,-6.3f,-5.05f,.8f,2.7f,.75f);
            for(int s:new int[]{-1,1}){
                float x=s<0?-4.65f:3.25f;
                box(head,0,x,-5.75f,-4.1f,1.4f,4.95f,1.25f);
                box(head,4,s<0?-3.25f:1.05f,-7.9f,-4.88f,2.2f,1.5f,.66f);
                box(head,12,s<0?-2.7f:1.6f,-7.57f,-5.15f,1.05f,.72f,.35f);
                box(head,6,s<0?-4.8f:3.7f,-4.8f,-3.56f,1.1f,2.9f,3.7f);
                box(head,0,s<0?-4.83f:4.2f,-3.95f,-2.9f,.63f,1.1f,4.1f);
            }
        }
        if(kind==1){
            // Broad bronze cuirass over black fabric; raised layered breastplates and red belt.
            box(body,6,-4.5f,-.3f,-2.7f,9,11.5f,5.4f);
            box(body,2,-4.38f,.1f,-3.2f,8.76f,5.0f,1.3f);
            box(body,0,-4.45f,-.1f,-3.5f,8.9f,.65f,1.15f);
            for(int i=0;i<4;i++){
                float w=8.2f-i*.35f;
                box(body,i%2==0?2:1,-w/2,5.1f+i*1.15f,-3.02f,w,1.14f,.88f);
            }
            box(body,7,-4.5f,10.2f,-3.1f,9,1.65f,6.2f);
            box(body,0,-1.55f,10.1f,-3.55f,3.1f,1.85f,.55f);
            box(body,14,-.8f,2.3f,-4.12f,1.6f,1.6f,.8f);
            box(body,7,-.55f,2.5f,-4.35f,1.1f,1.1f,.55f);
            for(var a:new CubeListBuilder[]{right,left}){
                box(a,6,-2.55f,-2.4f,-2.65f,5.1f,4.9f,5.3f);
                box(a,2,-2.9f,-2.9f,-2.9f,5.8f,2.35f,5.8f);
                box(a,0,-2.95f,-2.85f,-3.05f,5.9f,.48f,6.1f);
                box(a,14,-2.62f,-.3f,-2.82f,5.24f,1.5f,5.64f);
                box(a,2,-2.30f,1.20f,-2.6f,4.6f,1.25f,5.2f);
            }
        }
        if(kind==2){
            box(body,6,-4.12f,9.0f,-2.4f,8.24f,3.15f,4.8f);
            box(body,8,-4.15f,9.0f,-2.78f,8.3f,1.1f,5.56f);
            box(body,9,-1.4f,9.0f,-3.1f,2.8f,1.55f,.7f);
            for(var a:new CubeListBuilder[]{rleg,lleg}){
                box(a,6,-2.23f,-.2f,-2.40f,4.46f,8.1f,4.8f);
                box(a,10,-2.35f,.05f,-2.82f,4.7f,3.65f,1.05f);
                box(a,8,-2.33f,.12f,-3.07f,.54f,3.55f,.55f);
                box(a,8,1.79f,.12f,-3.07f,.54f,3.55f,.55f);
                box(a,9,-.45f,.42f,-3.22f,.9f,2.6f,.60f);
                box(a,8,-2.29f,3.65f,-2.83f,4.58f,2.2f,1.05f);
                box(a,10,-1.8f,3.86f,-3.43f,3.6f,1.52f,.83f);
                box(a,9,-.77f,4.2f,-3.66f,1.54f,.72f,.52f);
                box(a,10,-2.22f,5.8f,-2.85f,4.44f,2.45f,.9f);
                box(a,8,-2.28f,7.35f,-3.0f,4.56f,.8f,1.05f);
            }
        }
        if(kind==3){
            for(var a:new CubeListBuilder[]{rleg,lleg}){
                box(a,13,-2.20f,8,-2.45f,4.4f,3.9f,4.8f);
                box(a,11,-2.35f,9.8f,-3.1f,4.7f,2.45f,5.5f);
                box(a,0,-2.42f,11.73f,-3.18f,4.84f,.65f,5.66f);
                box(a,5,-2.38f,8.0f,-2.45f,4.76f,.92f,4.9f);
                box(a,4,-.55f,8.82f,-2.87f,1.1f,1.1f,.5f);
            }
        }
        var h=part(root,"head",head,0,0,0);h.addOrReplaceChild("hat",empty(),PartPose.ZERO);
        var torso=part(root,"body",body,0,0,0);
        var ra=part(root,"right_arm",right,-5,2,0);var la=part(root,"left_arm",left,5,2,0);
        var rl=part(root,"right_leg",rleg,-1.9f,12,0);var ll=part(root,"left_leg",lleg,1.9f,12,0);
        if(kind==0){
            // Graduated owl-wings plus a gold raised ridge/crest along the crown.
            for(int i=0;i<6;i++){
                float z=-3.4f+i*1.33f,y=-8.65f-(float)Math.sin(Math.PI*(i+.5)/6)*3.15f;
                boxSegment(h,"crest_"+i,0,-.8f,y,z,1.6f,-8.25f-y,1.28f,0,0,0);
                boxSegment(h,"plume_"+i,4,-.42f,y-.5f,z+.05f,.84f,.85f,1.13f,0,0,0);
            }
            for(int s:new int[]{-1,1})for(int i=0;i<3;i++){
                float sx=s<0?-3.9f-i*.12f:2.75f+i*.12f;
                boxSegment(h,"owl_"+s+"_"+i,5,sx,-7.9f-i*.61f,-4.85f,1.3f,.52f,.75f,0,0,s*.36f);
            }
        }
        if(kind==1){
            for(int s:new int[]{-1,1}){
                var a=s<0?ra:la;
                boxSegment(a,"pauldron_"+s,0,s<0?-3.2f:1.5f,-3.1f,-2.6f,1.7f,1.3f,5.1f,0,0,s*.28f);
                boxSegment(a,"pauldron_blade_"+s,14,s<0?-3.1f:1.7f,-1.7f,-2.5f,1.4f,2.15f,5.0f,0,0,s*.2f);
                boxSegment(torso,"chest_ridge_"+s,0,s<0?-3.8f:.65f,1.35f,-3.9f,3.15f,.52f,.65f,0,0,s*.37f);
            }
        }
        if(kind==2){
            for(int s:new int[]{-1,1}){
                var a=s<0?rl:ll;
                boxSegment(a,"forge_ridge_"+s,8,-.5f,5.75f,-3.23f,1.0f,2.2f,.48f,0,0,0);
                for(int j=0;j<3;j++)boxSegment(a,"rivet_"+s+"_"+j,9,s<0?-2.55f:1.95f,.65f+j*1.1f,-1.4f,.60f,.56f,.56f,0,0,0);
            }
        }
        if(kind==3){
            // Sculpted individual gold-rooted ivory feather vanes on both exterior ankles.
            for(int s:new int[]{-1,1}){
                var a=s<0?rl:ll;
                float x=s<0?-2.85f:2.15f;
                boxSegment(a,"wing_mount_"+s,0,x,8.4f,.3f,.8f,2.0f,2.0f,0,0,0);
                for(int j=0;j<5;j++){
                    float y=8.95f-j*.54f,z=.55f+j*.39f;
                    var b=empty();box(b,0,-.34f,-.50f,0,.68f,.8f,.9f);
                    box(b,5,-.25f,-.31f,.65f,.5f,.63f,2.5f+j*.25f);
                    box(b,12,-.17f,-.20f,2.8f+j*.18f,.34f,.40f,.8f);
                    angled(a,"wing_feather_"+s+"_"+j,b,s<0?x:x+.8f,y,z,-.24f-j*.085f,s*.34f,s*.09f);
                }
            }
        }
        return LayerDefinition.create(mesh,256,256);
    }
    private static void boxSegment(PartDefinition p,String n,int material,float x,float y,float z,float sx,float sy,float sz,float ax,float ay,float az){
        CubeListBuilder b=empty();box(b,material,0,0,0,sx,sy,sz);
        angled(p,n,b,x,y,z,ax,ay,az);
    }
}
