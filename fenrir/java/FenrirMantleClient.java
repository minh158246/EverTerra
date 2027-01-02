package wolf;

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

/** Legendary Fenrir mantle. Native player bone transforms, texture/material relief and selective physical depth. */
final class FenrirMantleClient {
    static final Identifier ATLAS=WolfMod.id("textures/entity/equipment/fenrir_mantle_atlas.png");
    static long frames;
    public static void register(){ArmorRenderer.register(new Renderer(),WolfMod.ITEMS.get("mantle"));}
    static class Renderer implements ArmorRenderer {
        final WearModel model=new WearModel();
        public void render(PoseStack pose,SubmitNodeCollector collector,ItemStack stack,HumanoidRenderState state,EquipmentSlot slot,int light,HumanoidModel<HumanoidRenderState> context){
            if(slot!=EquipmentSlot.CHEST)return;
            frames++;
            var type=stack.hasFoil()?RenderTypes.armorCutoutNoCullGlint(ATLAS):RenderTypes.armorCutoutNoCull(ATLAS);
            ArmorRenderer.submitTransformCopyingModel(context,state,model,state,true,collector.order(0),pose,type,light,OverlayTexture.NO_OVERLAY,-1,null,state.outlineColor);
        }
    }
    static class WearModel extends HumanoidModel<HumanoidRenderState>{
        WearModel(){super(geometry().bakeRoot());}
        // Copying renderer transfers real vanilla/animation transforms. No independent limb pose.
        @Override public void setupAnim(HumanoidRenderState state){}
    }
    static CubeListBuilder box(CubeListBuilder b,int mat,float x,float y,float z,float w,float h,float d){
        return b.texOffs((mat%8)*64+3,(mat/8)*64+3).addBox(x,y,z,w,h,d);
    }
    static PartDefinition part(PartDefinition parent,String name,CubeListBuilder b,float x,float y,float z,float rx,float ry,float rz){
        return parent.addOrReplaceChild(name,b,PartPose.offsetAndRotation(x,y,z,rx,ry,rz));
    }
    static CubeListBuilder b(){return CubeListBuilder.create();}
    static CubeListBuilder tuft(float width,float len,float depth,int color,int tip,int face){
        // Face is -1 at the chest and +1 at the back. All tufts grow downward
        // and outward from the furbed; no repeated metal-like teeth.
        var t=b();
        float z=-depth*.5f;
        box(t,0,-width*.55f,0,z,width*1.10f,len*.43f,depth);
        box(t,color,-width*.50f,len*.22f,z+face*.09f,width,len*.49f,depth*.80f);
        box(t,color,-width*.35f,len*.62f,z+face*.16f,width*.70f,len*.28f,depth*.54f);
        box(t,tip,-width*.23f,len*.79f,z+face*.19f,width*.46f,len*.21f,depth*.36f);
        float o=face<0?z-.12f:z+depth*.76f;
        box(t,tip,-width*.16f,len*.40f,o,width*.28f,len*.27f,.17f);
        return t;
    }
    static LayerDefinition geometry(){
        var mesh=new MeshDefinition();var root=mesh.getRoot();
        var head=part(root,"head",b(),0,0,0,0,0,0);part(head,"hat",b(),0,0,0,0,0,0);
        var B=b();
        // Flexible charcoal leather cuirass under the fur, with distinct vertebral plates.
        box(B,0,-4.42f,-.18f,-2.44f,8.84f,11.7f,4.88f);
        box(B,12,-4.47f,8.85f,-2.52f,8.94f,1.52f,5.04f);
        box(B,5,-4.16f,10.55f,-2.52f,8.32f,.50f,5.04f);
        box(B,1,-3.87f,7.30f,-2.87f,7.74f,1.67f,.54f);
        box(B,2,-3.28f,8.48f,-2.77f,6.56f,.48f,.42f);
        box(B,0,-3.96f,1.05f,2.18f,7.92f,9.21f,.57f);
        for(int j=0;j<3;j++){
            float width=4.4f-j*.62f;
            box(B,1,-width/2,3.75f+j*1.67f,2.65f,width,1.28f,.54f);
            box(B,2,-width/2+.15f,3.73f+j*1.67f,3.12f,width-.30f,.24f,.16f);
        }
        // Broad textured chest breastpieces, slanted in toward the sealed oaths.
        var body=part(root,"body",B,0,0,0,0,0,0);
        for(int s:new int[]{-1,1}){
            var plate=b();
            box(plate,1,s<0?-2.75f:0f,-.2f,-.56f,2.75f,4.5f,1.04f);
            box(plate,2,s<0?-2.78f:2.47f,-.23f,-.80f,.30f,4.27f,.28f);
            box(plate,5,s<0?-2.40f:0f,3.72f,-.78f,2.40f,.36f,.22f);
            box(plate,2,s<0?-2.42f:0f,.12f,-.68f,2.42f,.26f,.17f);
            part(body,"breast_"+s,plate,s*1.0f,2.8f,-2.48f,0,0,s*.14f);
            // A short hunter's wolfskin mantle wrapped over a fitted leather/metal chest.
            // The open neckline stays away from the player face. Broad dark beds and
            // irregular, swept silver guard hairs form the thick pelt silhouette.
            var neck=b();
            box(neck,0,s<0?-4.23f:0,-1.1f,-1.06f,4.23f,2.2f,3.42f);
            box(neck,13,s<0?-3.86f:0,-1.21f,-1.26f,3.86f,1.35f,2.80f);
            part(body,"neck_"+s,neck,0,.47f,-1.66f,.05f,0,-s*.09f);
            for(int j=0;j<4;j++){
                float x=s*(.73f+j*.94f),len=new float[]{2.25f,3.34f,3.78f,2.97f}[j];
                int shade=j%3==0?13:2,tip=j%2==0?14:13;
                part(body,"chest_pelt_"+s+"_"+j,tuft(1.42f,len,1.44f,shade,tip,-1),
                    x,.35f+j*.13f,-2.78f,-.32f,0,-s*(.12f+j*.06f));
            }
            // Two longer tails of pelt frame the chest, rather than covering the seal or
            // turning the silhouette into a flat chestplate with a patterned border.
            for(int j=0;j<3;j++){
                float x=s*(2.42f+j*.55f),len=new float[]{3.70f,3.48f,2.92f}[j];
                part(body,"bib_pelt_"+s+"_"+j,tuft(1.20f,len,1.26f,j==1?13:2,j%2==0?14:13,-1),
                    x,2.32f+j*.38f,-2.75f,-.18f,0,s*.09f);
            }
            // Layered triangular wolf hide down the upper back. Narrower lower tufts
            // overlap, so the rear is recognizably a pelt even without effects.
            var rearbed=b();
            box(rearbed,13,s<0?-4.52f:0f,-.72f,-.25f,4.52f,4.15f,1.12f);
            box(rearbed,13,s<0?-3.55f:0f,2.45f,-.04f,3.55f,3.2f,1.24f);
            part(body,"rear_pelt_bed_"+s,rearbed,0,.25f,2.56f,.06f,0,0);
            for(int j=0;j<4;j++){
                float len=new float[]{6.25f,6.63f,5.61f,4.02f}[j];
                part(body,"rear_pelt_primary_"+s+"_"+j,tuft(1.65f,len,1.54f,j==1?13:2,j%2==0?14:13,1),
                    s*(.61f+j*1.11f),.10f+j*.23f,3.83f,.22f,0,-s*.09f);
            }
            for(int j=0;j<3;j++){
                float len=new float[]{4.21f,3.65f,3.12f}[j];
                part(body,"rear_pelt_lower_"+s+"_"+j,tuft(1.44f,len,1.12f,j%2==0?13:2,j==1?14:13,1),
                    s*(.61f+j*.97f),4.44f-j*.27f,3.45f,.20f,0,s*.04f);
            }
            var pin=b();box(pin,5,-.70f,-.70f,-.32f,1.40f,1.40f,.75f);
            box(pin,7,-.48f,-.48f,-.52f,.96f,.96f,.35f);
            box(pin,9,-.26f,-.26f,-.64f,.52f,.52f,.20f);
            part(body,"pin_"+s,pin,s*2.64f,3.50f,-2.92f,0,0,.785f);
            var strap=b();box(strap,12,-.29f,0,-.28f,.58f,4.3f,.5f);
            box(strap,6,-.35f,3.22f,-.42f,.70f,.32f,.25f);
            part(body,"oath_strap_"+s,strap,s*2.4f,3.95f,-2.88f,0,0,-s*.25f);
        }
        // A small forged oath seal, rune and restrained crimson inlay.
        var emblem=b();
        box(emblem,5,-1.0f,-1.0f,-.35f,2,2,.6f);
        box(emblem,1,-.74f,-.74f,-.48f,1.48f,1.48f,.37f);
        box(emblem,9,-.46f,-.46f,-.60f,.92f,.92f,.26f);
        box(emblem,7,-.13f,-.71f,-.75f,.26f,1.42f,.18f);
        part(body,"oath_emblem",emblem,0,6.22f,-3.02f,0,0,.785f);
        for(int s:new int[]{-1,1}){
            String label=s<0?"right_arm":"left_arm";float cx=s;
            var A=b();
            box(A,12,cx-2.24f,4.15f,-2.28f,4.48f,4.50f,4.56f);
            // The upper fur wrap follows the arm with vanilla attack poses.
            box(A,0,cx-2.65f,-2.80f,-2.85f,5.30f,3.15f,5.70f);
            box(A,13,cx-2.45f,.65f,-2.60f,4.90f,1.53f,5.20f);
            box(A,12,cx-2.12f,2.10f,-2.15f,4.24f,.75f,4.30f);
            box(A,0,cx-2.25f,4.95f,-2.42f,4.5f,4.13f,4.84f);
            box(A,2,cx-2.20f,5.25f,-2.75f,4.4f,.68f,.52f);
            box(A,1,cx-2.05f,6.1f,-2.80f,4.10f,2.62f,.58f);
            box(A,6,cx-2.13f,8.48f,-2.91f,4.26f,.38f,.60f);
            var arm=part(root,label,A,s*5,2,0,0,0,0);
            var shoulder=b();
            box(shoulder,0,-2.39f,-.58f,-2.57f,4.78f,1.60f,5.14f);
            box(shoulder,13,-2.15f,-.8f,-2.40f,4.30f,1.03f,4.80f);
            part(arm,"pelt_shoulder",shoulder,cx+s*.40f,-2.35f,0,0,0,-s*.13f);
            for(int j=0;j<4;j++){
                float x=cx+(j-1.5f)*1.26f;
                // Overlapping tufts on the shoulder crown sweep backwards like a real mane.
                var cap=b();
                box(cap,13,-.70f,-.4f,-1.30f,1.40f,1.22f,3.10f);
                box(cap,j%2==0?14:2,-.48f,-.52f,-1.41f,.96f,.78f,1.56f);
                box(cap,13,-.47f,.15f,1.16f,.94f,.63f,1.25f);
                part(arm,"pelt_top_"+j,cap,x,-2.95f+(j%2)*.16f,0,-.21f,0,-s*.17f);
                float fLen=new float[]{3.18f,4.15f,3.42f,3.84f}[j];
                float rLen=new float[]{3.74f,4.58f,3.96f,3.31f}[j];
                part(arm,"pelt_front_"+j,tuft(1.48f,fLen,1.44f,j%2==0?13:2,j%3==0?14:13,-1),
                    x,-2.58f+(j%2)*.18f,-2.94f,-.35f,0,-s*.15f);
                part(arm,"pelt_rear_"+j,tuft(1.48f,rLen,1.44f,j%2==0?2:13,j%3==0?14:13,1),
                    x,-2.62f+(j%2)*.18f,2.89f,.30f,0,-s*.10f);
            }
            // The outside edge is shaggy too, not an exposed flat shoulder cube.
            for(int j=0;j<3;j++){
                float z=-1.8f+j*1.78f;
                part(arm,"pelt_outside_"+j,tuft(1.62f,3.70f+(j==1?.64f:0),1.30f,j%2==0?13:2,j==1?14:13,1),
                    cx+s*2.54f,-2.08f,z,0,s*1.5708f,-s*.28f);
            }
            var outer=b();box(outer,1,-.52f,0,-1.92f,1.05f,3.9f,3.84f);
            box(outer,2,-.66f,.1f,-1.65f,1.32f,.58f,3.3f);
            box(outer,5,-.68f,3.22f,-1.55f,1.36f,.39f,3.1f);
            part(arm,"outer_bracer",outer,cx+s*2.18f,4.4f,0,0,0,-s*.04f);
        }
        part(root,"right_leg",b(),-1.9f,12,0,0,0,0);part(root,"left_leg",b(),1.9f,12,0,0,0,0);
        return LayerDefinition.create(mesh,512,128);
    }
}

