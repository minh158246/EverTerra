package com.everterra.next.client;
import com.everterra.next.mining.OlympianArmor96;
import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.ArmorRenderer;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import java.util.HashMap;
import java.util.Map;

/** Generated original Olympian wearer geometry. Fabric copies the actual
 * vanilla/PAL player transforms, then applies our separate armor joints. */
public final class OlympianArmor96Client {
 private static final Identifier ATLAS=Identifier.fromNamespaceAndPath("everterra_next","textures/entity/equipment/olympian_armor_atlas.png");
 private static final Identifier GLOW=Identifier.fromNamespaceAndPath("everterra_next","textures/entity/equipment/olympian_armor_emissive.png");
 private static final int[] CAP={5,10,5,100};
 private static final long[] FRAMES=new long[4];
 private OlympianArmor96Client(){}
 public static long frames(int piece){return FRAMES[Math.clamp(piece,0,3)];}
 public static void register(){
  ArmorRenderer.register(new Renderer(0),OlympianArmor96.OWLCREST_HELM);
  ArmorRenderer.register(new Renderer(1),OlympianArmor96.WARBORN_PLATE);
  ArmorRenderer.register(new Renderer(2),OlympianArmor96.DIVINE_FORGED_GREAVES);
  ArmorRenderer.register(new Renderer(3),OlympianArmor96.TALARIA);
 }
 private static int id(HumanoidRenderState s){return s instanceof AvatarRenderState a?a.id:-1;}
 private static float resource(HumanoidRenderState s,int k){
  return id(s)<0?0:(float)Math.clamp((double)OlympianArmor98Status.resource(id(s),k)/CAP[k],0,1);
 }
 private static boolean ascended(HumanoidRenderState s){return id(s)>=0&&OlympianArmor98Status.ascended(id(s));}
 private static final class Renderer implements ArmorRenderer{
  private final int kind;
  private final WearModel model,glowModel;
  Renderer(int k){kind=k;model=new WearModel(k);glowModel=new WearModel(k);}
  @Override public void render(PoseStack pose,SubmitNodeCollector collector,ItemStack stack,HumanoidRenderState state,EquipmentSlot slot,int light,HumanoidModel<HumanoidRenderState> context){
   FRAMES[kind]++;
   var render=stack.hasFoil()?RenderTypes.armorCutoutNoCullGlint(ATLAS):RenderTypes.armorCutoutNoCull(ATLAS);
   ArmorRenderer.submitTransformCopyingModel(context,state,model,state,true,collector.order(0),pose,render,light,OverlayTexture.NO_OVERLAY,-1,null,state.outlineColor);
   float q=resource(state,kind);boolean asc=ascended(state);
   if((q>0||asc)&&state.distanceToCameraSq<52*52){
    // Only the tiny gem/engraving/heat-channel/feather mask emits light.
    int alpha=(int)Math.clamp(50+q*150+(asc?45:0),0,240);
    ArmorRenderer.submitTransformCopyingModel(context,state,glowModel,state,true,collector.order(1),pose,RenderTypes.entityTranslucentEmissive(GLOW),LightCoordsUtil.FULL_BRIGHT,OverlayTexture.NO_OVERLAY,(alpha<<24)|0xffffff,null,state.outlineColor);
   }
  }
 }
 private static final class WearModel extends HumanoidModel<HumanoidRenderState>{
  private final int kind;private final Map<String,ModelPart> joints=new HashMap<>();
  WearModel(int k){super(geometry(k).bakeRoot());kind=k;
   if(k==0){remember(head,"crest_base");remember(head,"cheek_right");remember(head,"cheek_left");remember(head,"temple_right");remember(head,"temple_left");remember(joints.get("crest_base"),"crest_tip");}
   if(k==1){remember(rightArm,"pauldron_right");remember(leftArm,"pauldron_left");remember(rightArm,"cloth_right");remember(leftArm,"cloth_left");remember(body,"war_emblem");remember(body,"tasset_right");remember(body,"tasset_left");}
   if(k==2){remember(rightLeg,"heat_vent_right");remember(leftLeg,"heat_vent_left");remember(rightLeg,"knee_right");remember(leftLeg,"knee_left");}
   if(k==3){remember(rightLeg,"ankle_wing_right");remember(leftLeg,"ankle_wing_left");for(String side:new String[]{"right","left"})for(int j=0;j<6;j++)remember(joints.get("ankle_wing_"+side),"feather_"+side+"_"+j);}
  }
  private void remember(ModelPart parent,String name){joints.put(name,parent.getChild(name));}
  private void rotate(String key,float x,float y,float z){var p=joints.get(key);var rest=p.getInitialPose();p.xRot=rest.xRot()+x;p.yRot=rest.yRot()+y;p.zRot=rest.zRot()+z;}
  // TransformCopyingModel already resetPose/copied the player transforms.
  // Deliberately omit super.setupAnim: vanilla would undo the real combat pose.
  @Override public void setupAnim(HumanoidRenderState state){
   float age=state.ageInTicks,walk=state.walkAnimationPos,speed=Math.clamp(state.walkAnimationSpeed,0,1);
   float q=resource(state,kind),amp=ascended(state)?1:q;
   float sin=(float)Math.sin(age*.13),limb=(float)Math.sin(walk*.66);
   if(kind==0){
    rotate("crest_base",.018f*sin+.045f*limb*speed,0,0);rotate("crest_tip",.035f*sin+.070f*limb*speed,0,0);
    rotate("cheek_right",0,.075f*amp,.06f*amp);rotate("cheek_left",0,-.075f*amp,-.06f*amp);
    rotate("temple_right",0,-.12f*amp,0);rotate("temple_left",0,.12f*amp,0);
   }
   if(kind==1){
    float open=.16f*amp;rotate("pauldron_right",0,0,-open);rotate("pauldron_left",0,0,open);
    float cloth=.06f*sin+.14f*limb*speed;rotate("cloth_right",cloth,0,-.04f*limb*speed);rotate("cloth_left",-cloth,0,.04f*limb*speed);
    rotate("tasset_right",-.07f*limb*speed,0,-.04f*amp);rotate("tasset_left",.07f*limb*speed,0,.04f*amp);rotate("war_emblem",0,0,.012f*sin*amp);
   }
   if(kind==2){
    rotate("heat_vent_right",0,0,-.29f*amp);rotate("heat_vent_left",0,0,.29f*amp);rotate("knee_right",.07f*limb*speed,0,0);rotate("knee_left",-.07f*limb*speed,0,0);
   }
   if(kind==3){
    float drive=Math.clamp(.62f*speed+.7f*amp,0,1);
    if(state.isFallFlying||state.isVisuallySwimming)drive*=.20f;
    if(state.isCrouching)drive*=.45f;
    if(state.isPassenger)drive*=.32f;
    float flutter=state.distanceToCameraSq<56*56?(.023f+.055f*drive)*sin:0;
    for(int side:new int[]{-1,1}){
     String name=side<0?"right":"left";
     rotate("ankle_wing_"+name,-.12f*drive+.042f*speed*limb,side*(.64f*drive+flutter),side*(.18f*drive+flutter));
     for(int j=0;j<6;j++){
      float feather=(float)Math.sin(age*.24+j*.43);
      rotate("feather_"+name+"_"+j,-.07f*drive+flutter*feather,side*(drive*(.018f+.028f*j)+flutter*.55f*feather),side*.023f*drive*j);
     }
    }
   }
  }
 }
 private static CubeListBuilder box(CubeListBuilder b,int m,float x,float y,float z,float w,float h,float d){
  return b.texOffs((m%8)*64+3,(m/8)*64+3).addBox(x,y,z,w,h,d);
 }
 private static PartDefinition part(PartDefinition parent,String name,CubeListBuilder b,float x,float y,float z,float rx,float ry,float rz){
  return parent.addOrReplaceChild(name,b,PartPose.offsetAndRotation(x,y,z,rx,ry,rz));
 }
 public static LayerDefinition geometry(int kind){return switch(kind){case 0->make0();case 1->make1();case 2->make2();case 3->make3();default->throw new IllegalArgumentException("armor kind");};}

 private static LayerDefinition make0(){
  var mesh=new MeshDefinition();var r=mesh.getRoot();
  var b0=CubeListBuilder.create(); // head
  box(b0,4,-4.27000f,-9.00000f,-4.32000f,8.54000f,2.64000f,8.64000f);
  box(b0,0,-3.63000f,-9.57000f,-3.53000f,7.26000f,1.22000f,7.06000f);
  var p0=part(r,"head",b0,0f,0f,0f,0f,0f,0f);
  var b1=CubeListBuilder.create(); // hat
  var p1=part(p0,"hat",b1,0f,0f,0f,0f,0f,0f);
  var b2=CubeListBuilder.create(); // body
  var p2=part(r,"body",b2,0f,0f,0f,0f,0f,0f);
  var b3=CubeListBuilder.create(); // right_arm
  var p3=part(r,"right_arm",b3,-5.00000f,2.00000f,0f,0f,0f,0f);
  var b4=CubeListBuilder.create(); // left_arm
  var p4=part(r,"left_arm",b4,5.00000f,2.00000f,0f,0f,0f,0f);
  var b5=CubeListBuilder.create(); // right_leg
  var p5=part(r,"right_leg",b5,-1.90000f,12.00000f,0f,0f,0f,0f);
  var b6=CubeListBuilder.create(); // left_leg
  var p6=part(r,"left_leg",b6,1.90000f,12.00000f,0f,0f,0f,0f);
  var b7=CubeListBuilder.create(); // vault_top
  box(b7,0,-2.70000f,-0.43500f,-3.35000f,5.40000f,0.87000f,6.70000f);
  var p7=part(p0,"vault_top",b7,0f,-9.64000f,0.28000f,-0.12217f,0f,0f);
  var b8=CubeListBuilder.create(); // vault_bevel_right
  box(b8,0,-0.82500f,-1.21000f,-3.80000f,1.65000f,2.42000f,7.60000f);
  var p8=part(p0,"vault_bevel_right",b8,-4.17000f,-8.37000f,0.15000f,0f,0f,0.59341f);
  var b9=CubeListBuilder.create(); // temple_shell_right
  box(b9,4,-0.75000f,-2.84000f,-3.77500f,1.50000f,5.68000f,7.55000f);
  var p9=part(p0,"temple_shell_right",b9,-4.10000f,-5.15000f,0.48000f,0f,0f,-0.10472f);
  var b10=CubeListBuilder.create(); // temple_facet_right
  box(b10,0,-0.46000f,-2.21500f,-2.57500f,0.92000f,4.43000f,5.15000f);
  var p10=part(p0,"temple_facet_right",b10,-4.72000f,-5.81000f,0.95000f,0f,0f,-0.17453f);
  var b11=CubeListBuilder.create(); // nape_curve_right
  box(b11,0,-1.79000f,-3.04000f,-0.66000f,3.58000f,6.08000f,1.32000f);
  var p11=part(p0,"nape_curve_right",b11,-2.75000f,-4.35000f,3.80000f,0f,-0.36652f,-0.12217f);
  var b12=CubeListBuilder.create(); // nape_tip_right
  box(b12,4,-1.14000f,-1.04000f,-0.68000f,2.28000f,2.08000f,1.36000f);
  var p12=part(p0,"nape_tip_right",b12,-3.50000f,-1.82000f,4.13000f,-0.31416f,-0.54105f,-0.38397f);
  var b13=CubeListBuilder.create(); // owl_brow_right0
  box(b13,0,-0.51500f,-0.85700f,-0.61000f,1.03000f,1.71500f,1.22000f);
  var p13=part(p0,"owl_brow_right0",b13,-0.98500f,-7.85000f,-5.29000f,-0.28871f,0f,2.05891f);
  var b14=CubeListBuilder.create(); // owl_brow_right1
  box(b14,0,-0.38100f,-0.97700f,-0.45100f,0.76200f,1.95400f,0.90300f);
  var p14=part(p0,"owl_brow_right1",b14,-2.28500f,-8.42500f,-5.42000f,0.07631f,0f,1.92882f);
  var b15=CubeListBuilder.create(); // owl_brow_right2
  box(b15,0,-0.24700f,-1.09800f,-0.29300f,0.49400f,2.19700f,0.58600f);
  var p15=part(p0,"owl_brow_right2",b15,-3.85500f,-8.60500f,-5.01500f,0.38955f,0f,1.45751f);
  var b16=CubeListBuilder.create(); // owl_brow_gold_right0
  box(b16,1,-0.12500f,-0.76300f,-0.17000f,0.25000f,1.52600f,0.34000f);
  var p16=part(p0,"owl_brow_gold_right0",b16,-0.99000f,-8.08000f,-5.93000f,-0.17537f,0f,2.08994f);
  var b17=CubeListBuilder.create(); // owl_brow_gold_right1
  box(b17,1,-0.09200f,-1.02600f,-0.12600f,0.18500f,2.05300f,0.25200f);
  var p17=part(p0,"owl_brow_gold_right1",b17,-2.26000f,-8.65000f,-5.94500f,0.10179f,0f,1.92675f);
  var b18=CubeListBuilder.create(); // owl_brow_gold_right2
  box(b18,1,-0.06000f,-1.07900f,-0.08200f,0.12000f,2.15900f,0.16300f);
  var p18=part(p0,"owl_brow_gold_right2",b18,-3.82500f,-8.79000f,-5.47000f,0.45399f,0f,1.38199f);
  var b19=CubeListBuilder.create(); // owl_socket_right
  box(b19,4,-1.07000f,-0.58000f,-0.58000f,2.14000f,1.16000f,1.16000f);
  var p19=part(p0,"owl_socket_right",b19,-2.54000f,-7.78000f,-4.94000f,0f,-0.22689f,-0.29671f);
  var b20=CubeListBuilder.create(); // owl_eye_right
  box(b20,3,-0.45000f,-0.25000f,-0.24000f,0.90000f,0.50000f,0.48000f);
  var p20=part(p0,"owl_eye_right",b20,-2.72000f,-7.78000f,-5.60000f,0f,-0.31416f,-0.27925f);
  var b21=CubeListBuilder.create(); // cheek_right
  var p21=part(p0,"cheek_right",b21,-4.10000f,-5.82000f,-3.58000f,0f,0f,0.09000f);
  var b22=CubeListBuilder.create(); // cheek_root_right
  box(b22,0,-0.94500f,-1.11000f,-1.33500f,1.89000f,2.22000f,2.67000f);
  var p22=part(p21,"cheek_root_right",b22,0f,0.50000f,0f,0f,-0.24435f,0f);
  var b23=CubeListBuilder.create(); // cheek_slope_right
  box(b23,4,-0.73500f,-1.81000f,-1.07500f,1.47000f,3.62000f,2.15000f);
  var p23=part(p21,"cheek_slope_right",b23,0.17000f,2.34000f,-0.55000f,0f,0f,0.33161f);
  var b24=CubeListBuilder.create(); // cheek_tip_right
  box(b24,0,-0.62000f,-1.00000f,-0.73500f,1.24000f,2.00000f,1.47000f);
  var p24=part(p21,"cheek_tip_right",b24,0.59000f,3.93000f,-0.99000f,0f,0f,0.40143f);
  var b25=CubeListBuilder.create(); // cheek_edge_right0
  box(b25,1,-0.16000f,-0.99600f,-0.22000f,0.32000f,1.99200f,0.44000f);
  var p25=part(p21,"cheek_edge_right0",b25,-0.44000f,0.48500f,-1.57500f,-0.38808f,0f,0.05364f);
  var b26=CubeListBuilder.create(); // cheek_edge_right1
  box(b26,1,-0.11800f,-1.06500f,-0.16300f,0.23700f,2.12900f,0.32600f);
  var p26=part(p21,"cheek_edge_right1",b26,-0.16000f,2.04000f,-1.80000f,0.09160f,0f,-0.37624f);
  var b27=CubeListBuilder.create(); // cheek_edge_right2
  box(b27,1,-0.07700f,-1.18400f,-0.10600f,0.15400f,2.36800f,0.21100f);
  var p27=part(p21,"cheek_edge_right2",b27,0.49000f,3.77000f,-1.54000f,0.18212f,0f,-0.34440f);
  var b28=CubeListBuilder.create(); // cheek_rivet_right
  box(b28,2,-0.33500f,-0.33500f,-0.13000f,0.67000f,0.67000f,0.26000f);
  var p28=part(p21,"cheek_rivet_right",b28,0f,0.09000f,-1.45000f,0f,0f,0.78540f);
  var b29=CubeListBuilder.create(); // temple_right
  var p29=part(p0,"temple_right",b29,-4.15000f,-7.90000f,0.12000f,0f,-0.12000f,0f);
  var b30=CubeListBuilder.create(); // crown_hook_right0
  box(b30,0,-0.85000f,-0.95300f,-0.80000f,1.70000f,1.90700f,1.60000f);
  var p30=part(p29,"crown_hook_right0",b30,-0.56000f,-0.14000f,0.17000f,0.22461f,0f,2.28963f);
  var b31=CubeListBuilder.create(); // crown_hook_right1
  box(b31,0,-0.70300f,-1.07500f,-0.66100f,1.40500f,2.15000f,1.32300f);
  var p31=part(p29,"crown_hook_right1",b31,-1.57500f,-1.36500f,0.53000f,0.21636f,0f,2.58729f);
  var b32=CubeListBuilder.create(); // crown_hook_right2
  box(b32,0,-0.55500f,-0.99400f,-0.52300f,1.11100f,1.98900f,1.04500f);
  var p32=part(p29,"crown_hook_right2",b32,-2.14500f,-2.81000f,1.08000f,0.46406f,0f,2.98102f);
  var b33=CubeListBuilder.create(); // crown_hook_right3
  box(b33,0,-0.40800f,-0.95400f,-0.38400f,0.81600f,1.90700f,0.76800f);
  var p33=part(p29,"crown_hook_right3",b33,-1.96000f,-4.09000f,1.85000f,0.56684f,0f,-2.65711f);
  var b34=CubeListBuilder.create(); // crown_edge_right0
  box(b34,1,-0.18000f,-0.93900f,-0.24000f,0.36000f,1.87700f,0.48000f);
  var p34=part(p29,"crown_edge_right0",b34,-0.81500f,-0.35000f,-0.49500f,0.39055f,0f,2.18685f);
  var b35=CubeListBuilder.create(); // crown_edge_right1
  box(b35,1,-0.14900f,-1.05300f,-0.19800f,0.29800f,2.10600f,0.39700f);
  var p35=part(p29,"crown_edge_right1",b35,-1.80500f,-1.48500f,-0.05500f,0.18057f,0f,2.61733f);
  var b36=CubeListBuilder.create(); // crown_edge_right2
  box(b36,1,-0.11800f,-0.94600f,-0.15700f,0.23500f,1.89200f,0.31400f);
  var p36=part(p29,"crown_edge_right2",b36,-2.29500f,-2.84500f,0.52000f,0.58920f,0f,3.03797f);
  var b37=CubeListBuilder.create(); // crown_edge_right3
  box(b37,1,-0.08600f,-1.04100f,-0.11500f,0.17300f,2.08200f,0.23000f);
  var p37=part(p29,"crown_edge_right3",b37,-2.02500f,-4.11000f,1.39000f,0.55712f,0f,-2.65937f);
  var b38=CubeListBuilder.create(); // crown_inner_right0
  box(b38,7,-0.42500f,-1.12200f,-0.40500f,0.85000f,2.24500f,0.81000f);
  var p38=part(p29,"crown_inner_right0",b38,-0.36500f,-1.07000f,0.48500f,0.18880f,0f,2.73168f);
  var b39=CubeListBuilder.create(); // crown_inner_right1
  box(b39,7,-0.31500f,-0.95800f,-0.30000f,0.62900f,1.91600f,0.59900f);
  var p39=part(p29,"crown_inner_right1",b39,-0.85500f,-2.61000f,0.95000f,0.38724f,0f,2.96488f);
  var b40=CubeListBuilder.create(); // crown_inner_right2
  box(b40,7,-0.20400f,-0.72500f,-0.19400f,0.40800f,1.44900f,0.38900f);
  var p40=part(p29,"crown_inner_right2",b40,-0.68000f,-3.67500f,1.49000f,0.48669f,0f,-2.45363f);
  var b41=CubeListBuilder.create(); // blue_temporal_crystal_right
  box(b41,3,-0.28000f,-0.47000f,-0.19000f,0.56000f,0.94000f,0.38000f);
  var p41=part(p29,"blue_temporal_crystal_right",b41,-1.12000f,-1.38000f,-0.54000f,0f,0f,-0.47124f);
  var b42=CubeListBuilder.create(); // vault_bevel_left
  box(b42,0,-0.82500f,-1.21000f,-3.80000f,1.65000f,2.42000f,7.60000f);
  var p42=part(p0,"vault_bevel_left",b42,4.17000f,-8.37000f,0.15000f,0f,0f,-0.59341f);
  var b43=CubeListBuilder.create(); // temple_shell_left
  box(b43,4,-0.75000f,-2.84000f,-3.77500f,1.50000f,5.68000f,7.55000f);
  var p43=part(p0,"temple_shell_left",b43,4.10000f,-5.15000f,0.48000f,0f,0f,0.10472f);
  var b44=CubeListBuilder.create(); // temple_facet_left
  box(b44,0,-0.46000f,-2.21500f,-2.57500f,0.92000f,4.43000f,5.15000f);
  var p44=part(p0,"temple_facet_left",b44,4.72000f,-5.81000f,0.95000f,0f,0f,0.17453f);
  var b45=CubeListBuilder.create(); // nape_curve_left
  box(b45,0,-1.79000f,-3.04000f,-0.66000f,3.58000f,6.08000f,1.32000f);
  var p45=part(p0,"nape_curve_left",b45,2.75000f,-4.35000f,3.80000f,0f,0.36652f,0.12217f);
  var b46=CubeListBuilder.create(); // nape_tip_left
  box(b46,4,-1.14000f,-1.04000f,-0.68000f,2.28000f,2.08000f,1.36000f);
  var p46=part(p0,"nape_tip_left",b46,3.50000f,-1.82000f,4.13000f,-0.31416f,0.54105f,0.38397f);
  var b47=CubeListBuilder.create(); // owl_brow_left0
  box(b47,0,-0.51500f,-0.85700f,-0.61000f,1.03000f,1.71500f,1.22000f);
  var p47=part(p0,"owl_brow_left0",b47,0.98500f,-7.85000f,-5.29000f,-0.28871f,0f,-2.05891f);
  var b48=CubeListBuilder.create(); // owl_brow_left1
  box(b48,0,-0.38100f,-0.97700f,-0.45100f,0.76200f,1.95400f,0.90300f);
  var p48=part(p0,"owl_brow_left1",b48,2.28500f,-8.42500f,-5.42000f,0.07631f,0f,-1.92882f);
  var b49=CubeListBuilder.create(); // owl_brow_left2
  box(b49,0,-0.24700f,-1.09800f,-0.29300f,0.49400f,2.19700f,0.58600f);
  var p49=part(p0,"owl_brow_left2",b49,3.85500f,-8.60500f,-5.01500f,0.38955f,0f,-1.45751f);
  var b50=CubeListBuilder.create(); // owl_brow_gold_left0
  box(b50,1,-0.12500f,-0.76300f,-0.17000f,0.25000f,1.52600f,0.34000f);
  var p50=part(p0,"owl_brow_gold_left0",b50,0.99000f,-8.08000f,-5.93000f,-0.17537f,0f,-2.08994f);
  var b51=CubeListBuilder.create(); // owl_brow_gold_left1
  box(b51,1,-0.09200f,-1.02600f,-0.12600f,0.18500f,2.05300f,0.25200f);
  var p51=part(p0,"owl_brow_gold_left1",b51,2.26000f,-8.65000f,-5.94500f,0.10179f,0f,-1.92675f);
  var b52=CubeListBuilder.create(); // owl_brow_gold_left2
  box(b52,1,-0.06000f,-1.07900f,-0.08200f,0.12000f,2.15900f,0.16300f);
  var p52=part(p0,"owl_brow_gold_left2",b52,3.82500f,-8.79000f,-5.47000f,0.45399f,0f,-1.38199f);
  var b53=CubeListBuilder.create(); // owl_socket_left
  box(b53,4,-1.07000f,-0.58000f,-0.58000f,2.14000f,1.16000f,1.16000f);
  var p53=part(p0,"owl_socket_left",b53,2.54000f,-7.78000f,-4.94000f,0f,0.22689f,0.29671f);
  var b54=CubeListBuilder.create(); // owl_eye_left
  box(b54,3,-0.45000f,-0.25000f,-0.24000f,0.90000f,0.50000f,0.48000f);
  var p54=part(p0,"owl_eye_left",b54,2.72000f,-7.78000f,-5.60000f,0f,0.31416f,0.27925f);
  var b55=CubeListBuilder.create(); // cheek_left
  var p55=part(p0,"cheek_left",b55,4.10000f,-5.82000f,-3.58000f,0f,0f,-0.09000f);
  var b56=CubeListBuilder.create(); // cheek_root_left
  box(b56,0,-0.94500f,-1.11000f,-1.33500f,1.89000f,2.22000f,2.67000f);
  var p56=part(p55,"cheek_root_left",b56,0f,0.50000f,0f,0f,0.24435f,0f);
  var b57=CubeListBuilder.create(); // cheek_slope_left
  box(b57,4,-0.73500f,-1.81000f,-1.07500f,1.47000f,3.62000f,2.15000f);
  var p57=part(p55,"cheek_slope_left",b57,-0.17000f,2.34000f,-0.55000f,0f,0f,-0.33161f);
  var b58=CubeListBuilder.create(); // cheek_tip_left
  box(b58,0,-0.62000f,-1.00000f,-0.73500f,1.24000f,2.00000f,1.47000f);
  var p58=part(p55,"cheek_tip_left",b58,-0.59000f,3.93000f,-0.99000f,0f,0f,-0.40143f);
  var b59=CubeListBuilder.create(); // cheek_edge_left0
  box(b59,1,-0.16000f,-0.99600f,-0.22000f,0.32000f,1.99200f,0.44000f);
  var p59=part(p55,"cheek_edge_left0",b59,0.44000f,0.48500f,-1.57500f,-0.38808f,0f,-0.05364f);
  var b60=CubeListBuilder.create(); // cheek_edge_left1
  box(b60,1,-0.11800f,-1.06500f,-0.16300f,0.23700f,2.12900f,0.32600f);
  var p60=part(p55,"cheek_edge_left1",b60,0.16000f,2.04000f,-1.80000f,0.09160f,0f,0.37624f);
  var b61=CubeListBuilder.create(); // cheek_edge_left2
  box(b61,1,-0.07700f,-1.18400f,-0.10600f,0.15400f,2.36800f,0.21100f);
  var p61=part(p55,"cheek_edge_left2",b61,-0.49000f,3.77000f,-1.54000f,0.18212f,0f,0.34440f);
  var b62=CubeListBuilder.create(); // cheek_rivet_left
  box(b62,2,-0.33500f,-0.33500f,-0.13000f,0.67000f,0.67000f,0.26000f);
  var p62=part(p55,"cheek_rivet_left",b62,0f,0.09000f,-1.45000f,0f,0f,0.78540f);
  var b63=CubeListBuilder.create(); // temple_left
  var p63=part(p0,"temple_left",b63,4.15000f,-7.90000f,0.12000f,0f,0.12000f,0f);
  var b64=CubeListBuilder.create(); // crown_hook_left0
  box(b64,0,-0.85000f,-0.95300f,-0.80000f,1.70000f,1.90700f,1.60000f);
  var p64=part(p63,"crown_hook_left0",b64,0.56000f,-0.14000f,0.17000f,0.22461f,0f,-2.28963f);
  var b65=CubeListBuilder.create(); // crown_hook_left1
  box(b65,0,-0.70300f,-1.07500f,-0.66100f,1.40500f,2.15000f,1.32300f);
  var p65=part(p63,"crown_hook_left1",b65,1.57500f,-1.36500f,0.53000f,0.21636f,0f,-2.58729f);
  var b66=CubeListBuilder.create(); // crown_hook_left2
  box(b66,0,-0.55500f,-0.99400f,-0.52300f,1.11100f,1.98900f,1.04500f);
  var p66=part(p63,"crown_hook_left2",b66,2.14500f,-2.81000f,1.08000f,0.46406f,0f,-2.98102f);
  var b67=CubeListBuilder.create(); // crown_hook_left3
  box(b67,0,-0.40800f,-0.95400f,-0.38400f,0.81600f,1.90700f,0.76800f);
  var p67=part(p63,"crown_hook_left3",b67,1.96000f,-4.09000f,1.85000f,0.56684f,0f,2.65711f);
  var b68=CubeListBuilder.create(); // crown_edge_left0
  box(b68,1,-0.18000f,-0.93900f,-0.24000f,0.36000f,1.87700f,0.48000f);
  var p68=part(p63,"crown_edge_left0",b68,0.81500f,-0.35000f,-0.49500f,0.39055f,0f,-2.18685f);
  var b69=CubeListBuilder.create(); // crown_edge_left1
  box(b69,1,-0.14900f,-1.05300f,-0.19800f,0.29800f,2.10600f,0.39700f);
  var p69=part(p63,"crown_edge_left1",b69,1.80500f,-1.48500f,-0.05500f,0.18057f,0f,-2.61733f);
  var b70=CubeListBuilder.create(); // crown_edge_left2
  box(b70,1,-0.11800f,-0.94600f,-0.15700f,0.23500f,1.89200f,0.31400f);
  var p70=part(p63,"crown_edge_left2",b70,2.29500f,-2.84500f,0.52000f,0.58920f,0f,-3.03797f);
  var b71=CubeListBuilder.create(); // crown_edge_left3
  box(b71,1,-0.08600f,-1.04100f,-0.11500f,0.17300f,2.08200f,0.23000f);
  var p71=part(p63,"crown_edge_left3",b71,2.02500f,-4.11000f,1.39000f,0.55712f,0f,2.65937f);
  var b72=CubeListBuilder.create(); // crown_inner_left0
  box(b72,7,-0.42500f,-1.12200f,-0.40500f,0.85000f,2.24500f,0.81000f);
  var p72=part(p63,"crown_inner_left0",b72,0.36500f,-1.07000f,0.48500f,0.18880f,0f,-2.73168f);
  var b73=CubeListBuilder.create(); // crown_inner_left1
  box(b73,7,-0.31500f,-0.95800f,-0.30000f,0.62900f,1.91600f,0.59900f);
  var p73=part(p63,"crown_inner_left1",b73,0.85500f,-2.61000f,0.95000f,0.38724f,0f,-2.96488f);
  var b74=CubeListBuilder.create(); // crown_inner_left2
  box(b74,7,-0.20400f,-0.72500f,-0.19400f,0.40800f,1.44900f,0.38900f);
  var p74=part(p63,"crown_inner_left2",b74,0.68000f,-3.67500f,1.49000f,0.48669f,0f,2.45363f);
  var b75=CubeListBuilder.create(); // blue_temporal_crystal_left
  box(b75,3,-0.28000f,-0.47000f,-0.19000f,0.56000f,0.94000f,0.38000f);
  var p75=part(p63,"blue_temporal_crystal_left",b75,1.12000f,-1.38000f,-0.54000f,0f,0f,0.47124f);
  var b76=CubeListBuilder.create(); // beak_root
  box(b76,0,-0.63500f,-0.94000f,-0.91500f,1.27000f,1.88000f,1.83000f);
  var p76=part(p0,"beak_root",b76,0f,-7.36000f,-5.61000f,-0.41888f,0f,0f);
  var b77=CubeListBuilder.create(); // beak_hook
  box(b77,1,-0.43000f,-0.84500f,-0.51000f,0.86000f,1.69000f,1.02000f);
  var p77=part(p0,"beak_hook",b77,0f,-6.36000f,-6.01000f,0.38397f,0f,0f);
  var b78=CubeListBuilder.create(); // beak_tip
  box(b78,2,-0.24000f,-0.44500f,-0.33500f,0.48000f,0.89000f,0.67000f);
  var p78=part(p0,"beak_tip",b78,0f,-5.67000f,-5.84000f,0.62832f,0f,0f);
  var b79=CubeListBuilder.create(); // wisdom_socket
  box(b79,1,-0.78000f,-0.78000f,-0.44500f,1.56000f,1.56000f,0.89000f);
  var p79=part(p0,"wisdom_socket",b79,0f,-9.05000f,-4.61000f,0f,0f,0.78540f);
  var b80=CubeListBuilder.create(); // wisdom_sapphire
  box(b80,3,-0.52000f,-0.52000f,-0.32500f,1.04000f,1.04000f,0.65000f);
  var p80=part(p0,"wisdom_sapphire",b80,0f,-9.10000f,-5.09000f,0f,0f,0.78540f);
  var b81=CubeListBuilder.create(); // crest_base
  var p81=part(p0,"crest_base",b81,0f,-8.82000f,0.18000f,0f,0f,0f);
  var b82=CubeListBuilder.create(); // crown_keel0
  box(b82,0,-0.66000f,-1.16700f,-0.63000f,1.32000f,2.33400f,1.26000f);
  var p82=part(p81,"crown_keel0",b82,0f,-0.82500f,-2.94000f,0.94162f,0f,3.14159f);
  var b83=CubeListBuilder.create(); // crown_keel1
  box(b83,0,-0.54600f,-1.34900f,-0.52100f,1.09100f,2.69800f,1.04200f);
  var p83=part(p81,"crown_keel1",b83,0f,-1.75000f,-1.04500f,1.26405f,0f,3.14159f);
  var b84=CubeListBuilder.create(); // crown_keel2
  box(b84,0,-0.43100f,-1.32000f,-0.41200f,0.86200f,2.64100f,0.82300f);
  var p84=part(p81,"crown_keel2",b84,0f,-1.99000f,1.18500f,1.47333f,0f,0f);
  var b85=CubeListBuilder.create(); // crown_keel3
  box(b85,0,-0.31700f,-1.26300f,-0.30200f,0.63400f,2.52700f,0.60500f);
  var p85=part(p81,"crown_keel3",b85,0f,-1.28000f,3.20000f,0.97763f,0f,0f);
  var b86=CubeListBuilder.create(); // crown_ridge0
  box(b86,1,-0.19500f,-1.20000f,-0.24000f,0.39000f,2.39900f,0.48000f);
  var p86=part(p81,"crown_ridge0",b86,0f,-1.16500f,-3.39500f,0.89064f,0f,3.14159f);
  var b87=CubeListBuilder.create(); // crown_ridge1
  box(b87,1,-0.16100f,-1.60200f,-0.19800f,0.32200f,3.20400f,0.39700f);
  var p87=part(p81,"crown_ridge1",b87,0f,-2.26000f,-1.27500f,1.23897f,0f,3.14159f);
  var b88=CubeListBuilder.create(); // crown_ridge2
  box(b88,1,-0.12700f,-1.28000f,-0.15700f,0.25500f,2.56000f,0.31400f);
  var p88=part(p81,"crown_ridge2",b88,0f,-2.54000f,1.13500f,1.40489f,0f,0f);
  var b89=CubeListBuilder.create(); // crown_ridge3
  box(b89,1,-0.09400f,-1.53700f,-0.11500f,0.18700f,3.07400f,0.23000f);
  var p89=part(p81,"crown_ridge3",b89,0f,-1.53500f,3.27500f,0.91171f,0f,0f);
  var b90=CubeListBuilder.create(); // crest_tip
  var p90=part(p81,"crest_tip",b90,0f,-0.56000f,3.79000f,0f,0f,0f);
  var b91=CubeListBuilder.create(); // crest_sweep0
  box(b91,4,-0.45500f,-0.81000f,-0.52500f,0.91000f,1.62000f,1.05000f);
  var p91=part(p90,"crest_sweep0",b91,0f,0.00500f,0.62000f,1.56273f,0f,0f);
  var b92=CubeListBuilder.create(); // crest_sweep1
  box(b92,4,-0.33700f,-0.81600f,-0.38900f,0.67300f,1.63200f,0.77700f);
  var p92=part(p90,"crest_sweep1",b92,0f,0.28000f,1.80500f,1.12500f,0f,0f);
  var b93=CubeListBuilder.create(); // crest_sweep2
  box(b93,4,-0.21800f,-0.71900f,-0.25200f,0.43700f,1.43800f,0.50400f);
  var p93=part(p90,"crest_sweep2",b93,0f,0.95500f,2.71000f,0.69837f,0f,0f);
  return LayerDefinition.create(mesh,512,512);
 }
 private static LayerDefinition make1(){
  var mesh=new MeshDefinition();var r=mesh.getRoot();
  var b0=CubeListBuilder.create(); // head
  var p0=part(r,"head",b0,0f,0f,0f,0f,0f,0f);
  var b1=CubeListBuilder.create(); // hat
  var p1=part(p0,"hat",b1,0f,0f,0f,0f,0f,0f);
  var b2=CubeListBuilder.create(); // body
  box(b2,9,-4.40000f,-0.06000f,-2.67000f,0.85000f,11.58000f,5.34000f);
  box(b2,9,3.55000f,-0.06000f,-2.67000f,0.85000f,11.58000f,5.34000f);
  box(b2,9,-3.55000f,-0.06000f,1.82000f,7.10000f,11.58000f,0.85000f);
  box(b2,9,-3.55000f,-0.06000f,-2.67000f,7.10000f,11.58000f,0.85000f);
  var p2=part(r,"body",b2,0f,0f,0f,0f,0f,0f);
  var b3=CubeListBuilder.create(); // right_arm
  box(b3,9,-2.22000f,-1.82000f,-2.18000f,0.49000f,12.03000f,4.36000f);
  box(b3,9,1.73000f,-1.82000f,-2.18000f,0.49000f,12.03000f,4.36000f);
  box(b3,9,-1.73000f,-1.82000f,1.69000f,3.46000f,12.03000f,0.49000f);
  box(b3,9,-1.73000f,-1.82000f,-2.18000f,3.46000f,12.03000f,0.49000f);
  var p3=part(r,"right_arm",b3,-5.00000f,2.00000f,0f,0f,0f,0f);
  var b4=CubeListBuilder.create(); // left_arm
  box(b4,9,-2.22000f,-1.82000f,-2.18000f,0.49000f,12.03000f,4.36000f);
  box(b4,9,1.73000f,-1.82000f,-2.18000f,0.49000f,12.03000f,4.36000f);
  box(b4,9,-1.73000f,-1.82000f,1.69000f,3.46000f,12.03000f,0.49000f);
  box(b4,9,-1.73000f,-1.82000f,-2.18000f,3.46000f,12.03000f,0.49000f);
  var p4=part(r,"left_arm",b4,5.00000f,2.00000f,0f,0f,0f,0f);
  var b5=CubeListBuilder.create(); // right_leg
  var p5=part(r,"right_leg",b5,-1.90000f,12.00000f,0f,0f,0f,0f);
  var b6=CubeListBuilder.create(); // left_leg
  var p6=part(r,"left_leg",b6,1.90000f,12.00000f,0f,0f,0f,0f);
  var b7=CubeListBuilder.create(); // pectoral_right_face
  box(b7,8,-1.97000f,-2.04000f,-1.11000f,3.94000f,4.08000f,2.22000f);
  var p7=part(p2,"pectoral_right_face",b7,-2.04000f,2.10000f,-3.66000f,-0.17453f,-0.26180f,-0.29671f);
  var b8=CubeListBuilder.create(); // pectoral_right_flank
  box(b8,4,-0.92600f,-1.73400f,-1.22100f,1.85200f,3.46800f,2.44200f);
  var p8=part(p2,"pectoral_right_flank",b8,-3.93120f,2.32000f,-2.21700f,-0.12217f,-0.83776f,-0.29671f);
  var b9=CubeListBuilder.create(); // collar_right
  box(b9,9,-1.97000f,-0.78500f,-1.17000f,3.94000f,1.57000f,2.34000f);
  var p9=part(p2,"collar_right",b9,-2.64000f,0.31000f,-2.86000f,-0.31416f,-0.33161f,0.22689f);
  var b10=CubeListBuilder.create(); // lower_pectoral_right
  box(b10,9,-1.86500f,-1.84000f,-0.84000f,3.73000f,3.68000f,1.68000f);
  var p10=part(p2,"lower_pectoral_right",b10,-1.94000f,5.18000f,-3.62000f,0.17453f,-0.22689f,0.31416f);
  var b11=CubeListBuilder.create(); // waist_cup_right
  box(b11,8,-1.79500f,-1.48000f,-0.80000f,3.59000f,2.96000f,1.60000f);
  var p11=part(p2,"waist_cup_right",b11,-1.78000f,8.35000f,-3.13000f,0.22689f,-0.19199f,0.29671f);
  var b12=CubeListBuilder.create(); // breastplate_edge_right0
  box(b12,11,-0.15500f,-1.54400f,-0.22000f,0.31000f,3.08900f,0.44000f);
  var p12=part(p2,"breastplate_edge_right0",b12,-1.95000f,0.48500f,-4.07000f,-0.05170f,0f,1.63368f);
  var b13=CubeListBuilder.create(); // breastplate_edge_right1
  box(b13,11,-0.13500f,-1.08700f,-0.19100f,0.27000f,2.17300f,0.38300f);
  var p13=part(p2,"breastplate_edge_right1",b13,-3.87000f,0.96500f,-3.74000f,0.46236f,0f,0.78980f);
  var b14=CubeListBuilder.create(); // breastplate_edge_right2
  box(b14,11,-0.11500f,-1.81800f,-0.16300f,0.22900f,3.63500f,0.32600f);
  var p14=part(p2,"breastplate_edge_right2",b14,-4.25000f,3.05000f,-3.89000f,-0.34471f,0f,-0.12435f);
  var b15=CubeListBuilder.create(); // breastplate_edge_right3
  box(b15,11,-0.09500f,-1.34100f,-0.13400f,0.18900f,2.68300f,0.26800f);
  var p15=part(p2,"breastplate_edge_right3",b15,-3.17000f,5.28500f,-4.59000f,-0.13064f,0f,-0.89400f);
  var b16=CubeListBuilder.create(); // breastplate_edge_right4
  box(b16,11,-0.07400f,-1.88400f,-0.10600f,0.14900f,3.76900f,0.21100f);
  var p16=part(p2,"breastplate_edge_right4",b16,-1.46500f,7.42500f,-4.32000f,0.25048f,0f,-0.51952f);
  var b17=CubeListBuilder.create(); // chest_ruby_right0
  box(b17,12,-0.10000f,-0.93200f,-0.11000f,0.20000f,1.86400f,0.22000f);
  var p17=part(p2,"chest_ruby_right0",b17,-2.15000f,3.07500f,-4.81500f,-0.18301f,0f,1.85569f);
  var b18=CubeListBuilder.create(); // chest_ruby_right1
  box(b18,12,-0.04800f,-0.86300f,-0.05300f,0.09600f,1.72600f,0.10600f);
  var p18=part(p2,"chest_ruby_right1",b18,-3.29000f,2.50500f,-4.59500f,0.55570f,0f,2.26329f);
  var b19=CubeListBuilder.create(); // back_cup_right
  box(b19,8,-1.92500f,-2.61500f,-1.02000f,3.85000f,5.23000f,2.04000f);
  var p19=part(p2,"back_cup_right",b19,-2.03000f,2.66000f,3.49000f,0f,0.38397f,0.17453f);
  var b20=CubeListBuilder.create(); // back_lower_right
  box(b20,9,-1.81500f,-2.05000f,-0.97000f,3.63000f,4.10000f,1.94000f);
  var p20=part(p2,"back_lower_right",b20,-1.96000f,7.00000f,3.13000f,0.20944f,0.27925f,-0.24435f);
  var b21=CubeListBuilder.create(); // back_edge_right0
  box(b21,11,-0.13000f,-1.44000f,-0.19000f,0.26000f,2.87900f,0.38000f);
  var p21=part(p2,"back_edge_right0",b21,-1.89500f,0.59000f,3.65500f,0.08413f,0f,1.58686f);
  var b22=CubeListBuilder.create(); // back_edge_right1
  box(b22,11,-0.10700f,-1.22300f,-0.15700f,0.21500f,2.44600f,0.31400f);
  var p22=part(p2,"back_edge_right1",b22,-3.70000f,1.41000f,3.54000f,-0.21456f,0f,0.58800f);
  var b23=CubeListBuilder.create(); // back_edge_right2
  box(b23,11,-0.08500f,-2.12400f,-0.12400f,0.17000f,4.24700f,0.24800f);
  var p23=part(p2,"back_edge_right2",b23,-3.67000f,4.01500f,3.84500f,0.27496f,0f,-0.32260f);
  var b24=CubeListBuilder.create(); // back_edge_right3
  box(b24,11,-0.06200f,-2.36600f,-0.09100f,0.12500f,4.73200f,0.18200f);
  var p24=part(p2,"back_edge_right3",b24,-1.93500f,7.58000f,3.94000f,-0.19890f,0f,-0.56655f);
  var b25=CubeListBuilder.create(); // upper_arm_shell_right
  box(b25,8,-2.19500f,-2.27500f,-0.93500f,4.39000f,4.55000f,1.87000f);
  var p25=part(p3,"upper_arm_shell_right",b25,-0.28000f,2.00000f,-2.01000f,0.10472f,-0.20944f,-0.13963f);
  var b26=CubeListBuilder.create(); // upper_arm_back_right
  box(b26,8,-1.94500f,-2.16500f,-0.75000f,3.89000f,4.33000f,1.50000f);
  var p26=part(p3,"upper_arm_back_right",b26,0f,2.20000f,2.15000f,-0.13963f,0f,0f);
  var b27=CubeListBuilder.create(); // pauldron_right
  var p27=part(p3,"pauldron_right",b27,-0.13000f,-2.22000f,0f,0f,0f,-0.06000f);
  var b28=CubeListBuilder.create(); // shoulder_dome_right
  box(b28,8,-2.76500f,-1.44000f,-2.69000f,5.53000f,2.88000f,5.38000f);
  var p28=part(p27,"shoulder_dome_right",b28,-0.69000f,-0.76000f,0f,0f,0f,-0.33161f);
  var b29=CubeListBuilder.create(); // shoulder_cap_right
  box(b29,9,-2.08500f,-0.85500f,-2.18000f,4.17000f,1.71000f,4.36000f);
  var p29=part(p27,"shoulder_cap_right",b29,-0.62000f,-1.55000f,0.02000f,0f,0f,-0.41888f);
  var b30=CubeListBuilder.create(); // shoulder_flare_right
  box(b30,8,-1.01500f,-1.96500f,-2.54500f,2.03000f,3.93000f,5.09000f);
  var p30=part(p27,"shoulder_flare_right",b30,-3.03000f,-0.76000f,0.03000f,0f,0f,-0.66323f);
  var b31=CubeListBuilder.create(); // shoulder_tip_right
  box(b31,9,-0.79000f,-1.18000f,-1.81000f,1.58000f,2.36000f,3.62000f);
  var p31=part(p27,"shoulder_tip_right",b31,-4.09000f,-1.41000f,0.10000f,0f,0f,-1.01229f);
  var b32=CubeListBuilder.create(); // shoulder_front_right
  box(b32,8,-2.55000f,-1.25000f,-0.83500f,5.10000f,2.50000f,1.67000f);
  var p32=part(p27,"shoulder_front_right",b32,-0.89000f,0.01000f,-2.81000f,-0.38397f,-0.22689f,-0.31416f);
  var b33=CubeListBuilder.create(); // shoulder_back_right
  box(b33,8,-2.55000f,-1.25000f,-0.83500f,5.10000f,2.50000f,1.67000f);
  var p33=part(p27,"shoulder_back_right",b33,-0.89000f,0.01000f,2.81000f,0.38397f,0.22689f,-0.31416f);
  var b34=CubeListBuilder.create(); // shoulder_gold_right0
  box(b34,11,-0.16500f,-1.31100f,-0.25000f,0.33000f,2.62100f,0.50000f);
  var p34=part(p27,"shoulder_gold_right0",b34,0.82500f,-1.31000f,-2.84500f,-0.21127f,0f,2.04465f);
  var b35=CubeListBuilder.create(); // shoulder_gold_right1
  box(b35,11,-0.12200f,-1.60200f,-0.18500f,0.24400f,3.20300f,0.37000f);
  var p35=part(p27,"shoulder_gold_right1",b35,-1.51500f,-1.45000f,-3.09000f,-0.00708f,0f,1.31293f);
  var b36=CubeListBuilder.create(); // shoulder_gold_right2
  box(b36,11,-0.07900f,-1.41900f,-0.12000f,0.15800f,2.83700f,0.24000f);
  var p36=part(p27,"shoulder_gold_right2",b36,-3.79500f,-1.61500f,-2.47000f,0.53836f,0f,2.09171f);
  var b37=CubeListBuilder.create(); // shoulder_back_rim_right0
  box(b37,11,-0.15500f,-1.31100f,-0.24000f,0.31000f,2.62100f,0.48000f);
  var p37=part(p27,"shoulder_back_rim_right0",b37,0.82500f,-1.31000f,2.84500f,0.21127f,0f,2.04465f);
  var b38=CubeListBuilder.create(); // shoulder_back_rim_right1
  box(b38,11,-0.11500f,-1.60200f,-0.17800f,0.22900f,3.20300f,0.35500f);
  var p38=part(p27,"shoulder_back_rim_right1",b38,-1.51500f,-1.45000f,3.09000f,0.00708f,0f,1.31293f);
  var b39=CubeListBuilder.create(); // shoulder_back_rim_right2
  box(b39,11,-0.07400f,-1.41900f,-0.11500f,0.14900f,2.83700f,0.23000f);
  var p39=part(p27,"shoulder_back_rim_right2",b39,-3.79500f,-1.61500f,2.47000f,-0.53836f,0f,2.09171f);
  var b40=CubeListBuilder.create(); // shoulder_ember_right
  box(b40,12,-0.38000f,-0.25500f,-0.15000f,0.76000f,0.51000f,0.30000f);
  var p40=part(p27,"shoulder_ember_right",b40,-2.17000f,-0.99000f,-3.32000f,0f,0f,-0.41888f);
  var b41=CubeListBuilder.create(); // bracer_main_right
  box(b41,8,-2.26500f,-1.97000f,-1.02000f,4.53000f,3.94000f,2.04000f);
  var p41=part(p3,"bracer_main_right",b41,0f,7.99000f,-2.18000f,0.15708f,0f,0f);
  var b42=CubeListBuilder.create(); // bracer_tip_right
  box(b42,9,-1.89000f,-0.72500f,-0.74000f,3.78000f,1.45000f,1.48000f);
  var p42=part(p3,"bracer_tip_right",b42,0f,9.61000f,-2.00000f,0.26180f,0f,0f);
  var b43=CubeListBuilder.create(); // bracer_out_right
  box(b43,8,-0.78500f,-1.95500f,-2.11500f,1.57000f,3.91000f,4.23000f);
  var p43=part(p3,"bracer_out_right",b43,-2.11000f,8.03000f,0f,0f,0f,-0.13963f);
  var b44=CubeListBuilder.create(); // bracer_keel_right0
  box(b44,11,-0.13500f,-0.76500f,-0.19000f,0.27000f,1.53000f,0.38000f);
  var p44=part(p3,"bracer_keel_right0",b44,-0.15000f,6.52500f,-3.12000f,-0.31845f,0f,0.27830f);
  var b45=CubeListBuilder.create(); // bracer_keel_right1
  box(b45,11,-0.10000f,-0.98000f,-0.14100f,0.20000f,1.95900f,0.28100f);
  var p45=part(p3,"bracer_keel_right1",b45,-0.24500f,7.83500f,-3.36500f,-0.08241f,0f,-0.06995f);
  var b46=CubeListBuilder.create(); // bracer_keel_right2
  box(b46,11,-0.06500f,-1.01800f,-0.09100f,0.13000f,2.03700f,0.18200f);
  var p46=part(p3,"bracer_keel_right2",b46,-0.09500f,9.36000f,-3.07000f,0.44957f,0f,-0.12768f);
  var b47=CubeListBuilder.create(); // cloth_right
  var p47=part(p3,"cloth_right",b47,0f,0.94000f,2.43000f,0f,0f,0f);
  var b48=CubeListBuilder.create(); // shoulder_lining_right
  box(b48,14,-1.77000f,-1.33500f,-0.29500f,3.54000f,2.67000f,0.59000f);
  var p48=part(p47,"shoulder_lining_right",b48,0f,1.00000f,0.11000f,0.29671f,0f,0f);
  var b49=CubeListBuilder.create(); // tasset_right
  var p49=part(p2,"tasset_right",b49,-2.36000f,10.16000f,-2.45000f,0f,0f,-0.08000f);
  var b50=CubeListBuilder.create(); // hip_guard_right
  box(b50,8,-1.48000f,-1.05500f,-0.87500f,2.96000f,2.11000f,1.75000f);
  var p50=part(p49,"hip_guard_right",b50,0f,0.45000f,-0.23000f,0.27925f,0f,-0.12217f);
  var b51=CubeListBuilder.create(); // hip_tip_right
  box(b51,9,-1.14000f,-0.81000f,-0.63000f,2.28000f,1.62000f,1.26000f);
  var p51=part(p49,"hip_tip_right",b51,-0.20000f,1.93000f,-0.25000f,0.33161f,0f,-0.26180f);
  var b52=CubeListBuilder.create(); // hip_gold_right
  box(b52,11,-0.14500f,-1.13500f,-0.18500f,0.29000f,2.27000f,0.37000f);
  var p52=part(p49,"hip_gold_right",b52,-0.56000f,1.20000f,-1.11000f,0f,0f,0.27925f);
  var b53=CubeListBuilder.create(); // pectoral_left_face
  box(b53,8,-1.97000f,-2.04000f,-1.11000f,3.94000f,4.08000f,2.22000f);
  var p53=part(p2,"pectoral_left_face",b53,2.04000f,2.10000f,-3.66000f,-0.17453f,0.26180f,0.29671f);
  var b54=CubeListBuilder.create(); // pectoral_left_flank
  box(b54,4,-0.92600f,-1.73400f,-1.22100f,1.85200f,3.46800f,2.44200f);
  var p54=part(p2,"pectoral_left_flank",b54,3.93120f,2.32000f,-2.21700f,-0.12217f,0.83776f,0.29671f);
  var b55=CubeListBuilder.create(); // collar_left
  box(b55,9,-1.97000f,-0.78500f,-1.17000f,3.94000f,1.57000f,2.34000f);
  var p55=part(p2,"collar_left",b55,2.64000f,0.31000f,-2.86000f,-0.31416f,0.33161f,-0.22689f);
  var b56=CubeListBuilder.create(); // lower_pectoral_left
  box(b56,9,-1.86500f,-1.84000f,-0.84000f,3.73000f,3.68000f,1.68000f);
  var p56=part(p2,"lower_pectoral_left",b56,1.94000f,5.18000f,-3.62000f,0.17453f,0.22689f,-0.31416f);
  var b57=CubeListBuilder.create(); // waist_cup_left
  box(b57,8,-1.79500f,-1.48000f,-0.80000f,3.59000f,2.96000f,1.60000f);
  var p57=part(p2,"waist_cup_left",b57,1.78000f,8.35000f,-3.13000f,0.22689f,0.19199f,-0.29671f);
  var b58=CubeListBuilder.create(); // breastplate_edge_left0
  box(b58,11,-0.15500f,-1.54400f,-0.22000f,0.31000f,3.08900f,0.44000f);
  var p58=part(p2,"breastplate_edge_left0",b58,1.95000f,0.48500f,-4.07000f,-0.05170f,0f,-1.63368f);
  var b59=CubeListBuilder.create(); // breastplate_edge_left1
  box(b59,11,-0.13500f,-1.08700f,-0.19100f,0.27000f,2.17300f,0.38300f);
  var p59=part(p2,"breastplate_edge_left1",b59,3.87000f,0.96500f,-3.74000f,0.46236f,0f,-0.78980f);
  var b60=CubeListBuilder.create(); // breastplate_edge_left2
  box(b60,11,-0.11500f,-1.81800f,-0.16300f,0.22900f,3.63500f,0.32600f);
  var p60=part(p2,"breastplate_edge_left2",b60,4.25000f,3.05000f,-3.89000f,-0.34471f,0f,0.12435f);
  var b61=CubeListBuilder.create(); // breastplate_edge_left3
  box(b61,11,-0.09500f,-1.34100f,-0.13400f,0.18900f,2.68300f,0.26800f);
  var p61=part(p2,"breastplate_edge_left3",b61,3.17000f,5.28500f,-4.59000f,-0.13064f,0f,0.89400f);
  var b62=CubeListBuilder.create(); // breastplate_edge_left4
  box(b62,11,-0.07400f,-1.88400f,-0.10600f,0.14900f,3.76900f,0.21100f);
  var p62=part(p2,"breastplate_edge_left4",b62,1.46500f,7.42500f,-4.32000f,0.25048f,0f,0.51952f);
  var b63=CubeListBuilder.create(); // chest_ruby_left0
  box(b63,12,-0.10000f,-0.93200f,-0.11000f,0.20000f,1.86400f,0.22000f);
  var p63=part(p2,"chest_ruby_left0",b63,2.15000f,3.07500f,-4.81500f,-0.18301f,0f,-1.85569f);
  var b64=CubeListBuilder.create(); // chest_ruby_left1
  box(b64,12,-0.04800f,-0.86300f,-0.05300f,0.09600f,1.72600f,0.10600f);
  var p64=part(p2,"chest_ruby_left1",b64,3.29000f,2.50500f,-4.59500f,0.55570f,0f,-2.26329f);
  var b65=CubeListBuilder.create(); // back_cup_left
  box(b65,8,-1.92500f,-2.61500f,-1.02000f,3.85000f,5.23000f,2.04000f);
  var p65=part(p2,"back_cup_left",b65,2.03000f,2.66000f,3.49000f,0f,-0.38397f,-0.17453f);
  var b66=CubeListBuilder.create(); // back_lower_left
  box(b66,9,-1.81500f,-2.05000f,-0.97000f,3.63000f,4.10000f,1.94000f);
  var p66=part(p2,"back_lower_left",b66,1.96000f,7.00000f,3.13000f,0.20944f,-0.27925f,0.24435f);
  var b67=CubeListBuilder.create(); // back_edge_left0
  box(b67,11,-0.13000f,-1.44000f,-0.19000f,0.26000f,2.87900f,0.38000f);
  var p67=part(p2,"back_edge_left0",b67,1.89500f,0.59000f,3.65500f,0.08413f,0f,-1.58686f);
  var b68=CubeListBuilder.create(); // back_edge_left1
  box(b68,11,-0.10700f,-1.22300f,-0.15700f,0.21500f,2.44600f,0.31400f);
  var p68=part(p2,"back_edge_left1",b68,3.70000f,1.41000f,3.54000f,-0.21456f,0f,-0.58800f);
  var b69=CubeListBuilder.create(); // back_edge_left2
  box(b69,11,-0.08500f,-2.12400f,-0.12400f,0.17000f,4.24700f,0.24800f);
  var p69=part(p2,"back_edge_left2",b69,3.67000f,4.01500f,3.84500f,0.27496f,0f,0.32260f);
  var b70=CubeListBuilder.create(); // back_edge_left3
  box(b70,11,-0.06200f,-2.36600f,-0.09100f,0.12500f,4.73200f,0.18200f);
  var p70=part(p2,"back_edge_left3",b70,1.93500f,7.58000f,3.94000f,-0.19890f,0f,0.56655f);
  var b71=CubeListBuilder.create(); // upper_arm_shell_left
  box(b71,8,-2.19500f,-2.27500f,-0.93500f,4.39000f,4.55000f,1.87000f);
  var p71=part(p4,"upper_arm_shell_left",b71,0.28000f,2.00000f,-2.01000f,0.10472f,0.20944f,0.13963f);
  var b72=CubeListBuilder.create(); // upper_arm_back_left
  box(b72,8,-1.94500f,-2.16500f,-0.75000f,3.89000f,4.33000f,1.50000f);
  var p72=part(p4,"upper_arm_back_left",b72,0f,2.20000f,2.15000f,-0.13963f,0f,0f);
  var b73=CubeListBuilder.create(); // pauldron_left
  var p73=part(p4,"pauldron_left",b73,0.13000f,-2.22000f,0f,0f,0f,0.06000f);
  var b74=CubeListBuilder.create(); // shoulder_dome_left
  box(b74,8,-2.76500f,-1.44000f,-2.69000f,5.53000f,2.88000f,5.38000f);
  var p74=part(p73,"shoulder_dome_left",b74,0.69000f,-0.76000f,0f,0f,0f,0.33161f);
  var b75=CubeListBuilder.create(); // shoulder_cap_left
  box(b75,9,-2.08500f,-0.85500f,-2.18000f,4.17000f,1.71000f,4.36000f);
  var p75=part(p73,"shoulder_cap_left",b75,0.62000f,-1.55000f,0.02000f,0f,0f,0.41888f);
  var b76=CubeListBuilder.create(); // shoulder_flare_left
  box(b76,8,-1.01500f,-1.96500f,-2.54500f,2.03000f,3.93000f,5.09000f);
  var p76=part(p73,"shoulder_flare_left",b76,3.03000f,-0.76000f,0.03000f,0f,0f,0.66323f);
  var b77=CubeListBuilder.create(); // shoulder_tip_left
  box(b77,9,-0.79000f,-1.18000f,-1.81000f,1.58000f,2.36000f,3.62000f);
  var p77=part(p73,"shoulder_tip_left",b77,4.09000f,-1.41000f,0.10000f,0f,0f,1.01229f);
  var b78=CubeListBuilder.create(); // shoulder_front_left
  box(b78,8,-2.55000f,-1.25000f,-0.83500f,5.10000f,2.50000f,1.67000f);
  var p78=part(p73,"shoulder_front_left",b78,0.89000f,0.01000f,-2.81000f,-0.38397f,0.22689f,0.31416f);
  var b79=CubeListBuilder.create(); // shoulder_back_left
  box(b79,8,-2.55000f,-1.25000f,-0.83500f,5.10000f,2.50000f,1.67000f);
  var p79=part(p73,"shoulder_back_left",b79,0.89000f,0.01000f,2.81000f,0.38397f,-0.22689f,0.31416f);
  var b80=CubeListBuilder.create(); // shoulder_gold_left0
  box(b80,11,-0.16500f,-1.31100f,-0.25000f,0.33000f,2.62100f,0.50000f);
  var p80=part(p73,"shoulder_gold_left0",b80,-0.82500f,-1.31000f,-2.84500f,-0.21127f,0f,-2.04465f);
  var b81=CubeListBuilder.create(); // shoulder_gold_left1
  box(b81,11,-0.12200f,-1.60200f,-0.18500f,0.24400f,3.20300f,0.37000f);
  var p81=part(p73,"shoulder_gold_left1",b81,1.51500f,-1.45000f,-3.09000f,-0.00708f,0f,-1.31293f);
  var b82=CubeListBuilder.create(); // shoulder_gold_left2
  box(b82,11,-0.07900f,-1.41900f,-0.12000f,0.15800f,2.83700f,0.24000f);
  var p82=part(p73,"shoulder_gold_left2",b82,3.79500f,-1.61500f,-2.47000f,0.53836f,0f,-2.09171f);
  var b83=CubeListBuilder.create(); // shoulder_back_rim_left0
  box(b83,11,-0.15500f,-1.31100f,-0.24000f,0.31000f,2.62100f,0.48000f);
  var p83=part(p73,"shoulder_back_rim_left0",b83,-0.82500f,-1.31000f,2.84500f,0.21127f,0f,-2.04465f);
  var b84=CubeListBuilder.create(); // shoulder_back_rim_left1
  box(b84,11,-0.11500f,-1.60200f,-0.17800f,0.22900f,3.20300f,0.35500f);
  var p84=part(p73,"shoulder_back_rim_left1",b84,1.51500f,-1.45000f,3.09000f,0.00708f,0f,-1.31293f);
  var b85=CubeListBuilder.create(); // shoulder_back_rim_left2
  box(b85,11,-0.07400f,-1.41900f,-0.11500f,0.14900f,2.83700f,0.23000f);
  var p85=part(p73,"shoulder_back_rim_left2",b85,3.79500f,-1.61500f,2.47000f,-0.53836f,0f,-2.09171f);
  var b86=CubeListBuilder.create(); // shoulder_ember_left
  box(b86,12,-0.38000f,-0.25500f,-0.15000f,0.76000f,0.51000f,0.30000f);
  var p86=part(p73,"shoulder_ember_left",b86,2.17000f,-0.99000f,-3.32000f,0f,0f,0.41888f);
  var b87=CubeListBuilder.create(); // bracer_main_left
  box(b87,8,-2.26500f,-1.97000f,-1.02000f,4.53000f,3.94000f,2.04000f);
  var p87=part(p4,"bracer_main_left",b87,0f,7.99000f,-2.18000f,0.15708f,0f,0f);
  var b88=CubeListBuilder.create(); // bracer_tip_left
  box(b88,9,-1.89000f,-0.72500f,-0.74000f,3.78000f,1.45000f,1.48000f);
  var p88=part(p4,"bracer_tip_left",b88,0f,9.61000f,-2.00000f,0.26180f,0f,0f);
  var b89=CubeListBuilder.create(); // bracer_out_left
  box(b89,8,-0.78500f,-1.95500f,-2.11500f,1.57000f,3.91000f,4.23000f);
  var p89=part(p4,"bracer_out_left",b89,2.11000f,8.03000f,0f,0f,0f,0.13963f);
  var b90=CubeListBuilder.create(); // bracer_keel_left0
  box(b90,11,-0.13500f,-0.76500f,-0.19000f,0.27000f,1.53000f,0.38000f);
  var p90=part(p4,"bracer_keel_left0",b90,0.15000f,6.52500f,-3.12000f,-0.31845f,0f,-0.27830f);
  var b91=CubeListBuilder.create(); // bracer_keel_left1
  box(b91,11,-0.10000f,-0.98000f,-0.14100f,0.20000f,1.95900f,0.28100f);
  var p91=part(p4,"bracer_keel_left1",b91,0.24500f,7.83500f,-3.36500f,-0.08241f,0f,0.06995f);
  var b92=CubeListBuilder.create(); // bracer_keel_left2
  box(b92,11,-0.06500f,-1.01800f,-0.09100f,0.13000f,2.03700f,0.18200f);
  var p92=part(p4,"bracer_keel_left2",b92,0.09500f,9.36000f,-3.07000f,0.44957f,0f,0.12768f);
  var b93=CubeListBuilder.create(); // cloth_left
  var p93=part(p4,"cloth_left",b93,0f,0.94000f,2.43000f,0f,0f,0f);
  var b94=CubeListBuilder.create(); // shoulder_lining_left
  box(b94,14,-1.77000f,-1.33500f,-0.29500f,3.54000f,2.67000f,0.59000f);
  var p94=part(p93,"shoulder_lining_left",b94,0f,1.00000f,0.11000f,0.29671f,0f,0f);
  var b95=CubeListBuilder.create(); // tasset_left
  var p95=part(p2,"tasset_left",b95,2.36000f,10.16000f,-2.45000f,0f,0f,0.08000f);
  var b96=CubeListBuilder.create(); // hip_guard_left
  box(b96,8,-1.48000f,-1.05500f,-0.87500f,2.96000f,2.11000f,1.75000f);
  var p96=part(p95,"hip_guard_left",b96,0f,0.45000f,-0.23000f,0.27925f,0f,0.12217f);
  var b97=CubeListBuilder.create(); // hip_tip_left
  box(b97,9,-1.14000f,-0.81000f,-0.63000f,2.28000f,1.62000f,1.26000f);
  var p97=part(p95,"hip_tip_left",b97,0.20000f,1.93000f,-0.25000f,0.33161f,0f,0.26180f);
  var b98=CubeListBuilder.create(); // hip_gold_left
  box(b98,11,-0.14500f,-1.13500f,-0.18500f,0.29000f,2.27000f,0.37000f);
  var p98=part(p95,"hip_gold_left",b98,0.56000f,1.20000f,-1.11000f,0f,0f,-0.27925f);
  var b99=CubeListBuilder.create(); // collar_center
  box(b99,9,-0.70000f,-0.80000f,-0.81000f,1.40000f,1.60000f,1.62000f);
  var p99=part(p2,"collar_center",b99,0f,0.20000f,-3.20000f,0f,0f,0.78540f);
  var b100=CubeListBuilder.create(); // belt
  box(b100,9,-4.58500f,-0.84000f,-3.04500f,9.17000f,1.68000f,6.09000f);
  var p100=part(p2,"belt",b100,0f,10.51000f,-0.02000f,0f,0f,0f);
  var b101=CubeListBuilder.create(); // belt_clasp
  box(b101,11,-0.92500f,-0.70000f,-0.28500f,1.85000f,1.40000f,0.57000f);
  var p101=part(p2,"belt_clasp",b101,0f,10.53000f,-3.43000f,0f,0f,0.78540f);
  var b102=CubeListBuilder.create(); // back_spine
  box(b102,4,-0.81000f,-4.50000f,-0.77500f,1.62000f,9.00000f,1.55000f);
  var p102=part(p2,"back_spine",b102,0f,4.89000f,4.21000f,0.06981f,0f,0f);
  var b103=CubeListBuilder.create(); // back_gold_keel0
  box(b103,11,-0.13000f,-1.38400f,-0.20000f,0.26000f,2.76800f,0.40000f);
  var p103=part(p2,"back_gold_keel0",b103,0f,1.59000f,4.65000f,0.37740f,0f,0f);
  var b104=CubeListBuilder.create(); // back_gold_keel1
  box(b104,11,-0.10700f,-1.56600f,-0.16500f,0.21500f,3.13200f,0.33100f);
  var p104=part(p2,"back_gold_keel1",b104,0f,4.07500f,5.14500f,0.03998f,0f,0f);
  var b105=CubeListBuilder.create(); // back_gold_keel2
  box(b105,11,-0.08500f,-1.61700f,-0.13100f,0.17000f,3.23400f,0.26100f);
  var p105=part(p2,"back_gold_keel2",b105,0f,6.85000f,4.92500f,-0.19396f,0f,0f);
  var b106=CubeListBuilder.create(); // back_gold_keel3
  box(b106,11,-0.06200f,-1.24200f,-0.09600f,0.12500f,2.48400f,0.19200f);
  var p106=part(p2,"back_gold_keel3",b106,0f,9.23500f,4.28000f,-0.35933f,0f,0f);
  var b107=CubeListBuilder.create(); // war_emblem
  var p107=part(p2,"war_emblem",b107,0f,2.33000f,-4.78000f,0f,0f,0f);
  var b108=CubeListBuilder.create(); // boar_forehead
  box(b108,8,-1.07000f,-1.20000f,-0.88500f,2.14000f,2.40000f,1.77000f);
  var p108=part(p107,"boar_forehead",b108,0f,0.35000f,-0.47000f,-0.43633f,0f,0f);
  var b109=CubeListBuilder.create(); // boar_muzzle
  box(b109,9,-0.70000f,-0.58500f,-0.76000f,1.40000f,1.17000f,1.52000f);
  var p109=part(p107,"boar_muzzle",b109,0f,1.10000f,-1.62000f,0.29671f,0f,0f);
  var b110=CubeListBuilder.create(); // boar_nose
  box(b110,11,-0.62000f,-0.34500f,-0.20500f,1.24000f,0.69000f,0.41000f);
  var p110=part(p107,"boar_nose",b110,0f,1.24000f,-2.39000f,0.22689f,0f,0f);
  var b111=CubeListBuilder.create(); // boar_jaw_right
  box(b111,8,-0.56000f,-0.75000f,-0.82000f,1.12000f,1.50000f,1.64000f);
  var p111=part(p107,"boar_jaw_right",b111,-0.88000f,0.58000f,-0.67000f,0f,-0.45379f,-0.24435f);
  var b112=CubeListBuilder.create(); // boar_ear_right
  box(b112,8,-0.39500f,-0.69000f,-0.46000f,0.79000f,1.38000f,0.92000f);
  var p112=part(p107,"boar_ear_right",b112,-0.89000f,-0.72000f,-0.24000f,0f,0f,0.55851f);
  var b113=CubeListBuilder.create(); // boar_eye_right
  box(b113,12,-0.24000f,-0.14500f,-0.17500f,0.48000f,0.29000f,0.35000f);
  var p113=part(p107,"boar_eye_right",b113,-0.69000f,0.25000f,-1.50000f,0f,0f,-0.24435f);
  var b114=CubeListBuilder.create(); // boar_tusk_right0
  box(b114,11,-0.21500f,-0.56300f,-0.24500f,0.43000f,1.12600f,0.49000f);
  var p114=part(p107,"boar_tusk_right0",b114,-0.67500f,1.62500f,-1.81000f,-0.27150f,0f,0.60731f);
  var b115=CubeListBuilder.create(); // boar_tusk_right1
  box(b115,11,-0.15900f,-0.56800f,-0.18100f,0.31800f,1.13700f,0.36300f);
  var p115=part(p107,"boar_tusk_right1",b115,-1.12000f,1.83500f,-2.19000f,-0.83286f,0f,1.91118f);
  var b116=CubeListBuilder.create(); // boar_tusk_right2
  box(b116,11,-0.10300f,-0.56200f,-0.11800f,0.20600f,1.12300f,0.23500f);
  var p116=part(p107,"boar_tusk_right2",b116,-1.39500f,1.39000f,-2.55500f,-0.23081f,0f,3.04468f);
  var b117=CubeListBuilder.create(); // boar_jaw_left
  box(b117,8,-0.56000f,-0.75000f,-0.82000f,1.12000f,1.50000f,1.64000f);
  var p117=part(p107,"boar_jaw_left",b117,0.88000f,0.58000f,-0.67000f,0f,0.45379f,0.24435f);
  var b118=CubeListBuilder.create(); // boar_ear_left
  box(b118,8,-0.39500f,-0.69000f,-0.46000f,0.79000f,1.38000f,0.92000f);
  var p118=part(p107,"boar_ear_left",b118,0.89000f,-0.72000f,-0.24000f,0f,0f,-0.55851f);
  var b119=CubeListBuilder.create(); // boar_eye_left
  box(b119,12,-0.24000f,-0.14500f,-0.17500f,0.48000f,0.29000f,0.35000f);
  var p119=part(p107,"boar_eye_left",b119,0.69000f,0.25000f,-1.50000f,0f,0f,0.24435f);
  var b120=CubeListBuilder.create(); // boar_tusk_left0
  box(b120,11,-0.21500f,-0.56300f,-0.24500f,0.43000f,1.12600f,0.49000f);
  var p120=part(p107,"boar_tusk_left0",b120,0.67500f,1.62500f,-1.81000f,-0.27150f,0f,-0.60731f);
  var b121=CubeListBuilder.create(); // boar_tusk_left1
  box(b121,11,-0.15900f,-0.56800f,-0.18100f,0.31800f,1.13700f,0.36300f);
  var p121=part(p107,"boar_tusk_left1",b121,1.12000f,1.83500f,-2.19000f,-0.83286f,0f,-1.91118f);
  var b122=CubeListBuilder.create(); // boar_tusk_left2
  box(b122,11,-0.10300f,-0.56200f,-0.11800f,0.20600f,1.12300f,0.23500f);
  var p122=part(p107,"boar_tusk_left2",b122,1.39500f,1.39000f,-2.55500f,-0.23081f,0f,-3.04468f);
  return LayerDefinition.create(mesh,512,512);
 }
 private static LayerDefinition make2(){
  var mesh=new MeshDefinition();var r=mesh.getRoot();
  var b0=CubeListBuilder.create(); // head
  var p0=part(r,"head",b0,0f,0f,0f,0f,0f,0f);
  var b1=CubeListBuilder.create(); // hat
  var p1=part(p0,"hat",b1,0f,0f,0f,0f,0f,0f);
  var b2=CubeListBuilder.create(); // body
  box(b2,16,-4.24000f,9.45000f,-2.65000f,0.59000f,2.45000f,5.30000f);
  box(b2,16,3.65000f,9.45000f,-2.65000f,0.59000f,2.45000f,5.30000f);
  box(b2,16,-3.65000f,9.45000f,2.06000f,7.30000f,2.45000f,0.59000f);
  box(b2,16,-3.65000f,9.45000f,-2.65000f,7.30000f,2.45000f,0.59000f);
  var p2=part(r,"body",b2,0f,0f,0f,0f,0f,0f);
  var b3=CubeListBuilder.create(); // right_arm
  var p3=part(r,"right_arm",b3,-5.00000f,2.00000f,0f,0f,0f,0f);
  var b4=CubeListBuilder.create(); // left_arm
  var p4=part(r,"left_arm",b4,5.00000f,2.00000f,0f,0f,0f,0f);
  var b5=CubeListBuilder.create(); // right_leg
  box(b5,16,-2.26000f,-0.14000f,-2.30000f,0.70000f,8.79000f,4.60000f);
  box(b5,16,1.56000f,-0.14000f,-2.30000f,0.70000f,8.79000f,4.60000f);
  box(b5,16,-1.56000f,-0.14000f,1.60000f,3.12000f,8.79000f,0.70000f);
  box(b5,16,-1.56000f,-0.14000f,-2.30000f,3.12000f,8.79000f,0.70000f);
  var p5=part(r,"right_leg",b5,-1.90000f,12.00000f,0f,0f,0f,0f);
  var b6=CubeListBuilder.create(); // left_leg
  box(b6,16,-2.26000f,-0.14000f,-2.30000f,0.70000f,8.79000f,4.60000f);
  box(b6,16,1.56000f,-0.14000f,-2.30000f,0.70000f,8.79000f,4.60000f);
  box(b6,16,-1.56000f,-0.14000f,1.60000f,3.12000f,8.79000f,0.70000f);
  box(b6,16,-1.56000f,-0.14000f,-2.30000f,3.12000f,8.79000f,0.70000f);
  var p6=part(r,"left_leg",b6,1.90000f,12.00000f,0f,0f,0f,0f);
  var b7=CubeListBuilder.create(); // forge_belt
  box(b7,17,-1.43000f,-0.68500f,-0.38000f,2.86000f,1.37000f,0.76000f);
  var p7=part(p2,"forge_belt",b7,0f,10.75000f,-2.91000f,0f,0f,0f);
  var b8=CubeListBuilder.create(); // forge_belt_amber
  box(b8,20,-0.37500f,-0.37500f,-0.25000f,0.75000f,0.75000f,0.50000f);
  var p8=part(p2,"forge_belt_amber",b8,0f,10.67000f,-3.46000f,0f,0f,0.78540f);
  var b9=CubeListBuilder.create(); // thigh_cup_right
  box(b9,16,-2.13000f,-2.12500f,-0.89500f,4.26000f,4.25000f,1.79000f);
  var p9=part(p5,"thigh_cup_right",b9,-0.05000f,1.77000f,-2.69000f,-0.15708f,0f,-0.15708f);
  var b10=CubeListBuilder.create(); // thigh_bulge_right
  box(b10,23,-1.75000f,-1.51500f,-0.72000f,3.50000f,3.03000f,1.44000f);
  var p10=part(p5,"thigh_bulge_right",b10,-0.04000f,1.66000f,-3.49000f,-0.12217f,0f,-0.15708f);
  var b11=CubeListBuilder.create(); // thigh_outer_right
  box(b11,16,-0.76000f,-1.95500f,-1.96000f,1.52000f,3.91000f,3.92000f);
  var p11=part(p5,"thigh_outer_right",b11,-2.12000f,1.40000f,-0.94000f,0f,-0.31416f,-0.22689f);
  var b12=CubeListBuilder.create(); // thigh_hip_flare_right
  box(b12,16,-0.74500f,-0.96500f,-1.80500f,1.49000f,1.93000f,3.61000f);
  var p12=part(p5,"thigh_hip_flare_right",b12,-2.38000f,0.24000f,-0.43000f,0f,0f,-0.48869f);
  var b13=CubeListBuilder.create(); // thigh_inward_right
  box(b13,4,-0.57000f,-1.91000f,-0.93500f,1.14000f,3.82000f,1.87000f);
  var p13=part(p5,"thigh_inward_right",b13,1.50000f,2.10000f,-2.41000f,0f,0.31416f,-0.19199f);
  var b14=CubeListBuilder.create(); // thigh_back_right
  box(b14,16,-2.05500f,-2.11500f,-0.72000f,4.11000f,4.23000f,1.44000f);
  var p14=part(p5,"thigh_back_right",b14,0f,2.20000f,2.20000f,0.20944f,0f,0f);
  var b15=CubeListBuilder.create(); // thigh_gold_rim_right0
  box(b15,17,-0.14000f,-1.11200f,-0.19500f,0.28000f,2.22400f,0.39000f);
  var p15=part(p5,"thigh_gold_rim_right0",b15,0.68000f,-0.12500f,-3.33000f,-0.31998f,0f,1.67956f);
  var b16=CubeListBuilder.create(); // thigh_gold_rim_right1
  box(b16,17,-0.11600f,-1.40900f,-0.16100f,0.23100f,2.81700f,0.32200f);
  var p16=part(p5,"thigh_gold_rim_right1",b16,-1.35000f,-0.00500f,-3.31500f,0.25299f,0f,1.38753f);
  var b17=CubeListBuilder.create(); // thigh_gold_rim_right2
  box(b17,17,-0.09100f,-1.05900f,-0.12700f,0.18300f,2.11800f,0.25500f);
  var p17=part(p5,"thigh_gold_rim_right2",b17,-2.62000f,1.00000f,-2.66500f,0.40824f,0f,0.13835f);
  var b18=CubeListBuilder.create(); // thigh_gold_rim_right3
  box(b18,17,-0.06700f,-1.57600f,-0.09400f,0.13400f,3.15300f,0.18700f);
  var p18=part(p5,"thigh_gold_rim_right3",b18,-2.06500f,2.87500f,-2.87000f,-0.40795f,0f,-0.54985f);
  var b19=CubeListBuilder.create(); // thigh_forge_seam_right0
  box(b19,18,-0.12500f,-0.92000f,-0.13500f,0.25000f,1.84000f,0.27000f);
  var p19=part(p5,"thigh_forge_seam_right0",b19,-0.19500f,0.89000f,-4.23000f,-0.10978f,0f,0.73179f);
  var b20=CubeListBuilder.create(); // thigh_forge_seam_right1
  box(b20,18,-0.09200f,-0.84100f,-0.10000f,0.18500f,1.68200f,0.20000f);
  var p20=part(p5,"thigh_forge_seam_right1",b20,-0.39000f,2.01000f,-4.37000f,-0.09226f,0f,-0.46365f);
  var b21=CubeListBuilder.create(); // thigh_forge_seam_right2
  box(b21,18,-0.06000f,-0.84000f,-0.06500f,0.12000f,1.68000f,0.13000f);
  var p21=part(p5,"thigh_forge_seam_right2",b21,0.25000f,3.08000f,-4.18500f,0.38641f,0f,-0.62025f);
  var b22=CubeListBuilder.create(); // thigh_amber_right
  box(b22,20,-0.31500f,-0.39000f,-0.12500f,0.63000f,0.78000f,0.25000f);
  var p22=part(p5,"thigh_amber_right",b22,-0.68000f,1.48000f,-4.38000f,0f,0f,0.62832f);
  var b23=CubeListBuilder.create(); // knee_right
  var p23=part(p5,"knee_right",b23,0f,4.36000f,-2.64000f,0f,0f,0f);
  var b24=CubeListBuilder.create(); // knee_foundation_right
  box(b24,16,-2.21500f,-1.27500f,-0.83500f,4.43000f,2.55000f,1.67000f);
  var p24=part(p23,"knee_foundation_right",b24,0f,0.27000f,-0.45000f,-0.13963f,0f,0f);
  var b25=CubeListBuilder.create(); // knee_point_right
  box(b25,23,-1.51500f,-1.23500f,-0.68000f,3.03000f,2.47000f,1.36000f);
  var p25=part(p23,"knee_point_right",b25,0f,0.37000f,-1.30000f,0f,0f,0.78540f);
  var b26=CubeListBuilder.create(); // knee_crest_right
  box(b26,17,-0.94000f,-0.94000f,-0.45500f,1.88000f,1.88000f,0.91000f);
  var p26=part(p23,"knee_crest_right",b26,0f,0.39000f,-1.98000f,0f,0f,0.78540f);
  var b27=CubeListBuilder.create(); // knee_ember_right
  box(b27,20,-0.44000f,-0.44000f,-0.25000f,0.88000f,0.88000f,0.50000f);
  var p27=part(p23,"knee_ember_right",b27,0f,0.39000f,-2.48000f,0f,0f,0.78540f);
  var b28=CubeListBuilder.create(); // shin_shell_right
  box(b28,16,-2.16500f,-1.45000f,-1.05500f,4.33000f,2.90000f,2.11000f);
  var p28=part(p5,"shin_shell_right",b28,0f,6.91000f,-2.55000f,0.17453f,0f,0f);
  var b29=CubeListBuilder.create(); // shin_outer_right
  box(b29,23,-1.19500f,-1.45500f,-0.64500f,2.39000f,2.91000f,1.29000f);
  var p29=part(p5,"shin_outer_right",b29,-1.24000f,6.84000f,-3.12000f,0f,-0.47124f,0.19199f);
  var b30=CubeListBuilder.create(); // shin_inner_right
  box(b30,16,-1.17000f,-1.45500f,-0.64500f,2.34000f,2.91000f,1.29000f);
  var p30=part(p5,"shin_inner_right",b30,1.13000f,6.84000f,-3.10000f,0f,0.43633f,-0.19199f);
  var b31=CubeListBuilder.create(); // shin_beak_right
  box(b31,17,-0.57000f,-0.76500f,-0.45500f,1.14000f,1.53000f,0.91000f);
  var p31=part(p5,"shin_beak_right",b31,0f,7.95000f,-3.44000f,0.41888f,0f,0.78540f);
  var b32=CubeListBuilder.create(); // shin_channel_right0
  box(b32,19,-0.12000f,-0.64300f,-0.17000f,0.24000f,1.28700f,0.34000f);
  var p32=part(p5,"shin_channel_right0",b32,-0.09500f,6.20500f,-3.94500f,-0.18863f,0f,0.21501f);
  var b33=CubeListBuilder.create(); // shin_channel_right1
  box(b33,19,-0.05800f,-0.66300f,-0.08200f,0.11500f,1.32600f,0.16300f);
  var p33=part(p5,"shin_channel_right1",b33,-0.09500f,7.09000f,-3.92000f,0.23476f,0f,-0.20806f);
  var b34=CubeListBuilder.create(); // calf_shell_right
  box(b34,16,-1.99500f,-1.96000f,-0.82500f,3.99000f,3.92000f,1.65000f);
  var p34=part(p5,"calf_shell_right",b34,0f,6.49000f,2.35000f,0.17453f,0f,0f);
  var b35=CubeListBuilder.create(); // calf_ridge_right
  box(b35,23,-0.67500f,-1.55000f,-0.39500f,1.35000f,3.10000f,0.79000f);
  var p35=part(p5,"calf_ridge_right",b35,0f,6.85000f,3.25000f,0.26180f,0f,0f);
  var b36=CubeListBuilder.create(); // heat_vent_right
  var p36=part(p5,"heat_vent_right",b36,-2.19000f,2.44000f,0.31000f,0f,0f,0f);
  var b37=CubeListBuilder.create(); // vent_canister_right
  box(b37,16,-0.59000f,-1.49500f,-1.31500f,1.18000f,2.99000f,2.63000f);
  var p37=part(p36,"vent_canister_right",b37,-0.18000f,0f,0f,0f,0f,-0.20944f);
  var b38=CubeListBuilder.create(); // vent_lid_right
  box(b38,23,-0.37500f,-1.29000f,-1.06500f,0.75000f,2.58000f,2.13000f);
  var p38=part(p36,"vent_lid_right",b38,-0.67000f,-0.11000f,0.19000f,0f,0f,-0.19199f);
  var b39=CubeListBuilder.create(); // vent_core_right
  box(b39,18,-0.19000f,-0.60500f,-0.65000f,0.38000f,1.21000f,1.30000f);
  var p39=part(p36,"vent_core_right",b39,-0.94000f,0.16000f,0.19000f,0f,0f,-0.19199f);
  var b40=CubeListBuilder.create(); // vent_pipe_right0
  box(b40,17,-0.13500f,-0.50900f,-0.22000f,0.27000f,1.01900f,0.44000f);
  var p40=part(p36,"vent_pipe_right0",b40,-0.37500f,-1.29000f,-0.87000f,-0.28563f,0f,0.98279f);
  var b41=CubeListBuilder.create(); // vent_pipe_right1
  box(b41,17,-0.10000f,-1.03200f,-0.16300f,0.20000f,2.06500f,0.32600f);
  var p41=part(p36,"vent_pipe_right1",b41,-0.82500f,-0.30500f,-0.87500f,0.10109f,0f,0.23485f);
  var b42=CubeListBuilder.create(); // vent_pipe_right2
  box(b42,17,-0.06500f,-0.77700f,-0.10600f,0.13000f,1.55400f,0.21100f);
  var p42=part(p36,"vent_pipe_right2",b42,-0.73500f,1.00500f,-0.65500f,0.23209f,0f,-0.52240f);
  var b43=CubeListBuilder.create(); // thigh_cup_left
  box(b43,16,-2.13000f,-2.12500f,-0.89500f,4.26000f,4.25000f,1.79000f);
  var p43=part(p6,"thigh_cup_left",b43,0.05000f,1.77000f,-2.69000f,-0.15708f,0f,0.15708f);
  var b44=CubeListBuilder.create(); // thigh_bulge_left
  box(b44,23,-1.75000f,-1.51500f,-0.72000f,3.50000f,3.03000f,1.44000f);
  var p44=part(p6,"thigh_bulge_left",b44,0.04000f,1.66000f,-3.49000f,-0.12217f,0f,0.15708f);
  var b45=CubeListBuilder.create(); // thigh_outer_left
  box(b45,16,-0.76000f,-1.95500f,-1.96000f,1.52000f,3.91000f,3.92000f);
  var p45=part(p6,"thigh_outer_left",b45,2.12000f,1.40000f,-0.94000f,0f,0.31416f,0.22689f);
  var b46=CubeListBuilder.create(); // thigh_hip_flare_left
  box(b46,16,-0.74500f,-0.96500f,-1.80500f,1.49000f,1.93000f,3.61000f);
  var p46=part(p6,"thigh_hip_flare_left",b46,2.38000f,0.24000f,-0.43000f,0f,0f,0.48869f);
  var b47=CubeListBuilder.create(); // thigh_inward_left
  box(b47,4,-0.57000f,-1.91000f,-0.93500f,1.14000f,3.82000f,1.87000f);
  var p47=part(p6,"thigh_inward_left",b47,-1.50000f,2.10000f,-2.41000f,0f,-0.31416f,0.19199f);
  var b48=CubeListBuilder.create(); // thigh_back_left
  box(b48,16,-2.05500f,-2.11500f,-0.72000f,4.11000f,4.23000f,1.44000f);
  var p48=part(p6,"thigh_back_left",b48,0f,2.20000f,2.20000f,0.20944f,0f,0f);
  var b49=CubeListBuilder.create(); // thigh_gold_rim_left0
  box(b49,17,-0.14000f,-1.11200f,-0.19500f,0.28000f,2.22400f,0.39000f);
  var p49=part(p6,"thigh_gold_rim_left0",b49,-0.68000f,-0.12500f,-3.33000f,-0.31998f,0f,-1.67956f);
  var b50=CubeListBuilder.create(); // thigh_gold_rim_left1
  box(b50,17,-0.11600f,-1.40900f,-0.16100f,0.23100f,2.81700f,0.32200f);
  var p50=part(p6,"thigh_gold_rim_left1",b50,1.35000f,-0.00500f,-3.31500f,0.25299f,0f,-1.38753f);
  var b51=CubeListBuilder.create(); // thigh_gold_rim_left2
  box(b51,17,-0.09100f,-1.05900f,-0.12700f,0.18300f,2.11800f,0.25500f);
  var p51=part(p6,"thigh_gold_rim_left2",b51,2.62000f,1.00000f,-2.66500f,0.40824f,0f,-0.13835f);
  var b52=CubeListBuilder.create(); // thigh_gold_rim_left3
  box(b52,17,-0.06700f,-1.57600f,-0.09400f,0.13400f,3.15300f,0.18700f);
  var p52=part(p6,"thigh_gold_rim_left3",b52,2.06500f,2.87500f,-2.87000f,-0.40795f,0f,0.54985f);
  var b53=CubeListBuilder.create(); // thigh_forge_seam_left0
  box(b53,18,-0.12500f,-0.92000f,-0.13500f,0.25000f,1.84000f,0.27000f);
  var p53=part(p6,"thigh_forge_seam_left0",b53,0.19500f,0.89000f,-4.23000f,-0.10978f,0f,-0.73179f);
  var b54=CubeListBuilder.create(); // thigh_forge_seam_left1
  box(b54,18,-0.09200f,-0.84100f,-0.10000f,0.18500f,1.68200f,0.20000f);
  var p54=part(p6,"thigh_forge_seam_left1",b54,0.39000f,2.01000f,-4.37000f,-0.09226f,0f,0.46365f);
  var b55=CubeListBuilder.create(); // thigh_forge_seam_left2
  box(b55,18,-0.06000f,-0.84000f,-0.06500f,0.12000f,1.68000f,0.13000f);
  var p55=part(p6,"thigh_forge_seam_left2",b55,-0.25000f,3.08000f,-4.18500f,0.38641f,0f,0.62025f);
  var b56=CubeListBuilder.create(); // thigh_amber_left
  box(b56,20,-0.31500f,-0.39000f,-0.12500f,0.63000f,0.78000f,0.25000f);
  var p56=part(p6,"thigh_amber_left",b56,0.68000f,1.48000f,-4.38000f,0f,0f,0.62832f);
  var b57=CubeListBuilder.create(); // knee_left
  var p57=part(p6,"knee_left",b57,0f,4.36000f,-2.64000f,0f,0f,0f);
  var b58=CubeListBuilder.create(); // knee_foundation_left
  box(b58,16,-2.21500f,-1.27500f,-0.83500f,4.43000f,2.55000f,1.67000f);
  var p58=part(p57,"knee_foundation_left",b58,0f,0.27000f,-0.45000f,-0.13963f,0f,0f);
  var b59=CubeListBuilder.create(); // knee_point_left
  box(b59,23,-1.51500f,-1.23500f,-0.68000f,3.03000f,2.47000f,1.36000f);
  var p59=part(p57,"knee_point_left",b59,0f,0.37000f,-1.30000f,0f,0f,0.78540f);
  var b60=CubeListBuilder.create(); // knee_crest_left
  box(b60,17,-0.94000f,-0.94000f,-0.45500f,1.88000f,1.88000f,0.91000f);
  var p60=part(p57,"knee_crest_left",b60,0f,0.39000f,-1.98000f,0f,0f,0.78540f);
  var b61=CubeListBuilder.create(); // knee_ember_left
  box(b61,20,-0.44000f,-0.44000f,-0.25000f,0.88000f,0.88000f,0.50000f);
  var p61=part(p57,"knee_ember_left",b61,0f,0.39000f,-2.48000f,0f,0f,0.78540f);
  var b62=CubeListBuilder.create(); // shin_shell_left
  box(b62,16,-2.16500f,-1.45000f,-1.05500f,4.33000f,2.90000f,2.11000f);
  var p62=part(p6,"shin_shell_left",b62,0f,6.91000f,-2.55000f,0.17453f,0f,0f);
  var b63=CubeListBuilder.create(); // shin_outer_left
  box(b63,23,-1.19500f,-1.45500f,-0.64500f,2.39000f,2.91000f,1.29000f);
  var p63=part(p6,"shin_outer_left",b63,1.24000f,6.84000f,-3.12000f,0f,0.47124f,-0.19199f);
  var b64=CubeListBuilder.create(); // shin_inner_left
  box(b64,16,-1.17000f,-1.45500f,-0.64500f,2.34000f,2.91000f,1.29000f);
  var p64=part(p6,"shin_inner_left",b64,-1.13000f,6.84000f,-3.10000f,0f,-0.43633f,0.19199f);
  var b65=CubeListBuilder.create(); // shin_beak_left
  box(b65,17,-0.57000f,-0.76500f,-0.45500f,1.14000f,1.53000f,0.91000f);
  var p65=part(p6,"shin_beak_left",b65,0f,7.95000f,-3.44000f,0.41888f,0f,0.78540f);
  var b66=CubeListBuilder.create(); // shin_channel_left0
  box(b66,19,-0.12000f,-0.64300f,-0.17000f,0.24000f,1.28700f,0.34000f);
  var p66=part(p6,"shin_channel_left0",b66,0.09500f,6.20500f,-3.94500f,-0.18863f,0f,-0.21501f);
  var b67=CubeListBuilder.create(); // shin_channel_left1
  box(b67,19,-0.05800f,-0.66300f,-0.08200f,0.11500f,1.32600f,0.16300f);
  var p67=part(p6,"shin_channel_left1",b67,0.09500f,7.09000f,-3.92000f,0.23476f,0f,0.20806f);
  var b68=CubeListBuilder.create(); // calf_shell_left
  box(b68,16,-1.99500f,-1.96000f,-0.82500f,3.99000f,3.92000f,1.65000f);
  var p68=part(p6,"calf_shell_left",b68,0f,6.49000f,2.35000f,0.17453f,0f,0f);
  var b69=CubeListBuilder.create(); // calf_ridge_left
  box(b69,23,-0.67500f,-1.55000f,-0.39500f,1.35000f,3.10000f,0.79000f);
  var p69=part(p6,"calf_ridge_left",b69,0f,6.85000f,3.25000f,0.26180f,0f,0f);
  var b70=CubeListBuilder.create(); // heat_vent_left
  var p70=part(p6,"heat_vent_left",b70,2.19000f,2.44000f,0.31000f,0f,0f,0f);
  var b71=CubeListBuilder.create(); // vent_canister_left
  box(b71,16,-0.59000f,-1.49500f,-1.31500f,1.18000f,2.99000f,2.63000f);
  var p71=part(p70,"vent_canister_left",b71,0.18000f,0f,0f,0f,0f,0.20944f);
  var b72=CubeListBuilder.create(); // vent_lid_left
  box(b72,23,-0.37500f,-1.29000f,-1.06500f,0.75000f,2.58000f,2.13000f);
  var p72=part(p70,"vent_lid_left",b72,0.67000f,-0.11000f,0.19000f,0f,0f,0.19199f);
  var b73=CubeListBuilder.create(); // vent_core_left
  box(b73,18,-0.19000f,-0.60500f,-0.65000f,0.38000f,1.21000f,1.30000f);
  var p73=part(p70,"vent_core_left",b73,0.94000f,0.16000f,0.19000f,0f,0f,0.19199f);
  var b74=CubeListBuilder.create(); // vent_pipe_left0
  box(b74,17,-0.13500f,-0.50900f,-0.22000f,0.27000f,1.01900f,0.44000f);
  var p74=part(p70,"vent_pipe_left0",b74,0.37500f,-1.29000f,-0.87000f,-0.28563f,0f,-0.98279f);
  var b75=CubeListBuilder.create(); // vent_pipe_left1
  box(b75,17,-0.10000f,-1.03200f,-0.16300f,0.20000f,2.06500f,0.32600f);
  var p75=part(p70,"vent_pipe_left1",b75,0.82500f,-0.30500f,-0.87500f,0.10109f,0f,-0.23485f);
  var b76=CubeListBuilder.create(); // vent_pipe_left2
  box(b76,17,-0.06500f,-0.77700f,-0.10600f,0.13000f,1.55400f,0.21100f);
  var p76=part(p70,"vent_pipe_left2",b76,0.73500f,1.00500f,-0.65500f,0.23209f,0f,0.52240f);
  return LayerDefinition.create(mesh,512,512);
 }
 private static LayerDefinition make3(){
  var mesh=new MeshDefinition();var r=mesh.getRoot();
  var b0=CubeListBuilder.create(); // head
  var p0=part(r,"head",b0,0f,0f,0f,0f,0f,0f);
  var b1=CubeListBuilder.create(); // hat
  var p1=part(p0,"hat",b1,0f,0f,0f,0f,0f,0f);
  var b2=CubeListBuilder.create(); // body
  var p2=part(r,"body",b2,0f,0f,0f,0f,0f,0f);
  var b3=CubeListBuilder.create(); // right_arm
  var p3=part(r,"right_arm",b3,-5.00000f,2.00000f,0f,0f,0f,0f);
  var b4=CubeListBuilder.create(); // left_arm
  var p4=part(r,"left_arm",b4,5.00000f,2.00000f,0f,0f,0f,0f);
  var b5=CubeListBuilder.create(); // right_leg
  box(b5,28,-2.18000f,8.11000f,-2.35000f,0.68000f,3.72000f,4.70000f);
  box(b5,28,1.50000f,8.11000f,-2.35000f,0.68000f,3.72000f,4.70000f);
  box(b5,28,-1.50000f,8.11000f,1.67000f,3.00000f,3.72000f,0.68000f);
  box(b5,28,-1.50000f,8.11000f,-2.35000f,3.00000f,3.72000f,0.68000f);
  var p5=part(r,"right_leg",b5,-1.90000f,12.00000f,0f,0f,0f,0f);
  var b6=CubeListBuilder.create(); // left_leg
  box(b6,28,-2.18000f,8.11000f,-2.35000f,0.68000f,3.72000f,4.70000f);
  box(b6,28,1.50000f,8.11000f,-2.35000f,0.68000f,3.72000f,4.70000f);
  box(b6,28,-1.50000f,8.11000f,1.67000f,3.00000f,3.72000f,0.68000f);
  box(b6,28,-1.50000f,8.11000f,-2.35000f,3.00000f,3.72000f,0.68000f);
  var p6=part(r,"left_leg",b6,1.90000f,12.00000f,0f,0f,0f,0f);
  var b7=CubeListBuilder.create(); // sole_right
  box(b7,31,-2.36500f,-0.43500f,-3.33000f,4.73000f,0.87000f,6.66000f);
  var p7=part(p5,"sole_right",b7,0f,11.55000f,-0.47000f,0.03491f,0f,0f);
  var b8=CubeListBuilder.create(); // toe_right
  box(b8,28,-2.19500f,-0.95000f,-1.41500f,4.39000f,1.90000f,2.83000f);
  var p8=part(p5,"toe_right",b8,0f,10.74000f,-2.73000f,-0.29671f,0f,0f);
  var b9=CubeListBuilder.create(); // toe_bevel_right
  box(b9,25,-1.74500f,-0.50500f,-0.56000f,3.49000f,1.01000f,1.12000f);
  var p9=part(p5,"toe_bevel_right",b9,0f,10.60000f,-3.66000f,-0.27925f,0f,0f);
  var b10=CubeListBuilder.create(); // heel_right
  box(b10,28,-2.16000f,-1.36500f,-0.87000f,4.32000f,2.73000f,1.74000f);
  var p10=part(p5,"heel_right",b10,0f,10.38000f,2.09000f,0.15708f,0f,0f);
  var b11=CubeListBuilder.create(); // ankle_cuff_right
  box(b11,28,-2.13000f,-0.99500f,-0.70000f,4.26000f,1.99000f,1.40000f);
  var p11=part(p5,"ankle_cuff_right",b11,0f,8.80000f,-2.10000f,0.24435f,0f,0f);
  var b12=CubeListBuilder.create(); // ankle_cheek_right
  box(b12,28,-0.71500f,-1.26500f,-1.89500f,1.43000f,2.53000f,3.79000f);
  var p12=part(p5,"ankle_cheek_right",b12,-2.04000f,9.10000f,0.04000f,0f,-0.20944f,-0.20944f);
  var b13=CubeListBuilder.create(); // sole_rim_right0
  box(b13,26,-0.13500f,-1.18000f,-0.20000f,0.27000f,2.36100f,0.40000f);
  var p13=part(p5,"sole_rim_right0",b13,-0.95000f,11.47500f,-3.72000f,-0.27609f,0f,-1.49201f);
  var b14=CubeListBuilder.create(); // sole_rim_right1
  box(b14,26,-0.06500f,-1.18000f,-0.09600f,0.13000f,2.36100f,0.19200f);
  var p14=part(p5,"sole_rim_right1",b14,0.95000f,11.47500f,-3.72000f,0.27609f,0f,-1.64958f);
  var b15=CubeListBuilder.create(); // travel_ankle_edge_right0
  box(b15,26,-0.14500f,-1.02100f,-0.19500f,0.29000f,2.04100f,0.39000f);
  var p15=part(p5,"travel_ankle_edge_right0",b15,0.80500f,8.26500f,-2.77000f,-0.23082f,0f,1.66370f);
  var b16=CubeListBuilder.create(); // travel_ankle_edge_right1
  box(b16,26,-0.10700f,-1.10800f,-0.14400f,0.21500f,2.21700f,0.28900f);
  var p16=part(p5,"travel_ankle_edge_right1",b16,-0.88500f,8.34500f,-2.77000f,0.20840f,0f,1.39741f);
  var b17=CubeListBuilder.create(); // travel_ankle_edge_right2
  box(b17,26,-0.07000f,-1.02500f,-0.09400f,0.13900f,2.05000f,0.18700f);
  var p17=part(p5,"travel_ankle_edge_right2",b17,-2.22500f,8.99000f,-2.08000f,0.64206f,0f,0.74838f);
  var b18=CubeListBuilder.create(); // travel_buckle_right
  box(b18,26,-0.53000f,-0.53000f,-0.25500f,1.06000f,1.06000f,0.51000f);
  var p18=part(p5,"travel_buckle_right",b18,0f,9.61000f,-3.01000f,0f,0f,0.78540f);
  var b19=CubeListBuilder.create(); // travel_gem_right
  box(b19,27,-0.32500f,-0.32500f,-0.18000f,0.65000f,0.65000f,0.36000f);
  var p19=part(p5,"travel_gem_right",b19,0f,9.61000f,-3.36000f,0f,0f,0.78540f);
  var b20=CubeListBuilder.create(); // ankle_wing_right
  var p20=part(p5,"ankle_wing_right",b20,-2.20000f,9.15000f,0.28000f,0f,-0.12000f,0f);
  var b21=CubeListBuilder.create(); // wing_mount_right
  box(b21,28,-0.72000f,-1.13500f,-1.07500f,1.44000f,2.27000f,2.15000f);
  var p21=part(p20,"wing_mount_right",b21,-0.12000f,0f,0f,-0.24435f,0f,-0.24435f);
  var b22=CubeListBuilder.create(); // wing_mount_gold_right
  box(b22,26,-0.38500f,-0.52000f,-0.67500f,0.77000f,1.04000f,1.35000f);
  var p22=part(p20,"wing_mount_gold_right",b22,-0.54000f,-0.12000f,-0.13000f,0f,0f,-0.29671f);
  var b23=CubeListBuilder.create(); // wing_mount_gem_right
  box(b23,27,-0.19000f,-0.32000f,-0.37000f,0.38000f,0.64000f,0.74000f);
  var p23=part(p20,"wing_mount_gem_right",b23,-0.80000f,-0.14000f,-0.14000f,0f,0f,-0.29671f);
  var b24=CubeListBuilder.create(); // feather_right_0
  var p24=part(p20,"feather_right_0",b24,-0.29000f,-0.20000f,0.49000f,0f,-0.31416f,0f);
  var b25=CubeListBuilder.create(); // wing_feather_body_right00
  box(b25,29,-0.43000f,-0.55800f,-0.38500f,0.86000f,1.11700f,0.77000f);
  var p25=part(p24,"wing_feather_body_right00",b25,-0.09000f,-0.12000f,0.33635f,1.15130f,0f,2.49809f);
  var b26=CubeListBuilder.create(); // wing_feather_body_right01
  box(b26,29,-0.31800f,-0.60500f,-0.28500f,0.63600f,1.21100f,0.57000f);
  var p26=part(p24,"wing_feather_body_right01",b26,-0.23500f,-0.37000f,1.06330f,1.22402f,0f,2.74135f);
  var b27=CubeListBuilder.create(); // wing_feather_body_right02
  box(b27,29,-0.20600f,-0.62300f,-0.18500f,0.41300f,1.24600f,0.37000f);
  var p27=part(p24,"wing_feather_body_right02",b27,-0.18500f,-0.72000f,1.81195f,0.97305f,0f,-2.69629f);
  var b28=CubeListBuilder.create(); // wing_feather_back_right00
  box(b28,28,-0.29000f,-0.55800f,-0.27500f,0.58000f,1.11700f,0.55000f);
  var p28=part(p24,"wing_feather_back_right00",b28,0.13000f,0.01000f,0.33635f,1.15130f,0f,2.49809f);
  var b29=CubeListBuilder.create(); // wing_feather_back_right01
  box(b29,28,-0.21500f,-0.60500f,-0.20400f,0.42900f,1.21100f,0.40700f);
  var p29=part(p24,"wing_feather_back_right01",b29,-0.01500f,-0.24000f,1.06330f,1.22402f,0f,2.74135f);
  var b30=CubeListBuilder.create(); // wing_feather_back_right02
  box(b30,28,-0.13900f,-0.62300f,-0.13200f,0.27800f,1.24600f,0.26400f);
  var p30=part(p24,"wing_feather_back_right02",b30,0.03500f,-0.59000f,1.81195f,0.97305f,0f,-2.69629f);
  var b31=CubeListBuilder.create(); // wing_feather_highlight_right00
  box(b31,24,-0.16000f,-0.55800f,-0.18000f,0.32000f,1.11700f,0.36000f);
  var p31=part(p24,"wing_feather_highlight_right00",b31,-0.35000f,-0.32000f,0.33635f,1.15130f,0f,2.49809f);
  var b32=CubeListBuilder.create(); // wing_feather_highlight_right01
  box(b32,24,-0.11800f,-0.60500f,-0.13300f,0.23700f,1.21100f,0.26600f);
  var p32=part(p24,"wing_feather_highlight_right01",b32,-0.49500f,-0.57000f,1.06330f,1.22402f,0f,2.74135f);
  var b33=CubeListBuilder.create(); // wing_feather_highlight_right02
  box(b33,24,-0.07700f,-0.62300f,-0.08600f,0.15400f,1.24600f,0.17300f);
  var p33=part(p24,"wing_feather_highlight_right02",b33,-0.44500f,-0.92000f,1.81195f,0.97305f,0f,-2.69629f);
  var b34=CubeListBuilder.create(); // wing_feather_gild_right00
  box(b34,26,-0.07000f,-0.55800f,-0.08000f,0.14000f,1.11700f,0.16000f);
  var p34=part(p24,"wing_feather_gild_right00",b34,-0.34000f,-0.42000f,0.33635f,1.15130f,0f,2.49809f);
  var b35=CubeListBuilder.create(); // wing_feather_gild_right01
  box(b35,26,-0.03400f,-0.60500f,-0.03800f,0.06700f,1.21100f,0.07700f);
  var p35=part(p24,"wing_feather_gild_right01",b35,-0.48500f,-0.67000f,1.06330f,1.22402f,0f,2.74135f);
  var b36=CubeListBuilder.create(); // feather_right_1
  var p36=part(p20,"feather_right_1",b36,-0.45000f,-0.49000f,0.68000f,0f,-0.40143f,0f);
  var b37=CubeListBuilder.create(); // wing_feather_body_right10
  box(b37,29,-0.43000f,-0.62700f,-0.38500f,0.86000f,1.25500f,0.77000f);
  var p37=part(p36,"wing_feather_body_right10",b37,-0.09000f,-0.12000f,0.41075f,1.22066f,0f,2.49809f);
  var b38=CubeListBuilder.create(); // wing_feather_body_right11
  box(b38,29,-0.31800f,-0.69900f,-0.28500f,0.63600f,1.39900f,0.57000f);
  var p38=part(p36,"wing_feather_body_right11",b38,-0.23500f,-0.41000f,1.29850f,1.21239f,0f,2.82869f);
  var b39=CubeListBuilder.create(); // wing_feather_body_right12
  box(b39,29,-0.20600f,-0.69700f,-0.18500f,0.41300f,1.39500f,0.37000f);
  var p39=part(p36,"wing_feather_body_right12",b39,-0.18500f,-0.81500f,2.21275f,1.03876f,0f,-2.72140f);
  var b40=CubeListBuilder.create(); // wing_feather_back_right10
  box(b40,28,-0.29000f,-0.62700f,-0.27500f,0.58000f,1.25500f,0.55000f);
  var p40=part(p36,"wing_feather_back_right10",b40,0.13000f,0.01000f,0.41075f,1.22066f,0f,2.49809f);
  var b41=CubeListBuilder.create(); // wing_feather_back_right11
  box(b41,28,-0.21500f,-0.69900f,-0.20400f,0.42900f,1.39900f,0.40700f);
  var p41=part(p36,"wing_feather_back_right11",b41,-0.01500f,-0.28000f,1.29850f,1.21239f,0f,2.82869f);
  var b42=CubeListBuilder.create(); // wing_feather_back_right12
  box(b42,28,-0.13900f,-0.69700f,-0.13200f,0.27800f,1.39500f,0.26400f);
  var p42=part(p36,"wing_feather_back_right12",b42,0.03500f,-0.68500f,2.21275f,1.03876f,0f,-2.72140f);
  var b43=CubeListBuilder.create(); // wing_feather_highlight_right10
  box(b43,24,-0.16000f,-0.62700f,-0.18000f,0.32000f,1.25500f,0.36000f);
  var p43=part(p36,"wing_feather_highlight_right10",b43,-0.35000f,-0.32000f,0.41075f,1.22066f,0f,2.49809f);
  var b44=CubeListBuilder.create(); // wing_feather_highlight_right11
  box(b44,24,-0.11800f,-0.69900f,-0.13300f,0.23700f,1.39900f,0.26600f);
  var p44=part(p36,"wing_feather_highlight_right11",b44,-0.49500f,-0.61000f,1.29850f,1.21239f,0f,2.82869f);
  var b45=CubeListBuilder.create(); // wing_feather_highlight_right12
  box(b45,24,-0.07700f,-0.69700f,-0.08600f,0.15400f,1.39500f,0.17300f);
  var p45=part(p36,"wing_feather_highlight_right12",b45,-0.44500f,-1.01500f,2.21275f,1.03876f,0f,-2.72140f);
  var b46=CubeListBuilder.create(); // feather_right_2
  var p46=part(p20,"feather_right_2",b46,-0.61000f,-0.78000f,0.87000f,0f,-0.48869f,0f);
  var b47=CubeListBuilder.create(); // wing_feather_body_right20
  box(b47,29,-0.43000f,-0.69800f,-0.38500f,0.86000f,1.39600f,0.77000f);
  var p47=part(p46,"wing_feather_body_right20",b47,-0.09000f,-0.12000f,0.48515f,1.27094f,0f,2.49809f);
  var b48=CubeListBuilder.create(); // wing_feather_body_right21
  box(b48,29,-0.31800f,-0.79400f,-0.28500f,0.63600f,1.58800f,0.57000f);
  var p48=part(p46,"wing_feather_body_right21",b48,-0.23500f,-0.45000f,1.53370f,1.20302f,0f,2.88544f);
  var b49=CubeListBuilder.create(); // wing_feather_body_right22
  box(b49,29,-0.20600f,-0.77300f,-0.18500f,0.41300f,1.54700f,0.37000f);
  var p49=part(p46,"wing_feather_body_right22",b49,-0.18500f,-0.91000f,2.61355f,1.08732f,0f,-2.74396f);
  var b50=CubeListBuilder.create(); // wing_feather_back_right20
  box(b50,28,-0.29000f,-0.69800f,-0.27500f,0.58000f,1.39600f,0.55000f);
  var p50=part(p46,"wing_feather_back_right20",b50,0.13000f,0.01000f,0.48515f,1.27094f,0f,2.49809f);
  var b51=CubeListBuilder.create(); // wing_feather_back_right21
  box(b51,28,-0.21500f,-0.79400f,-0.20400f,0.42900f,1.58800f,0.40700f);
  var p51=part(p46,"wing_feather_back_right21",b51,-0.01500f,-0.32000f,1.53370f,1.20302f,0f,2.88544f);
  var b52=CubeListBuilder.create(); // wing_feather_back_right22
  box(b52,28,-0.13900f,-0.77300f,-0.13200f,0.27800f,1.54700f,0.26400f);
  var p52=part(p46,"wing_feather_back_right22",b52,0.03500f,-0.78000f,2.61355f,1.08732f,0f,-2.74396f);
  var b53=CubeListBuilder.create(); // wing_feather_highlight_right20
  box(b53,24,-0.16000f,-0.69800f,-0.18000f,0.32000f,1.39600f,0.36000f);
  var p53=part(p46,"wing_feather_highlight_right20",b53,-0.35000f,-0.32000f,0.48515f,1.27094f,0f,2.49809f);
  var b54=CubeListBuilder.create(); // wing_feather_highlight_right21
  box(b54,24,-0.11800f,-0.79400f,-0.13300f,0.23700f,1.58800f,0.26600f);
  var p54=part(p46,"wing_feather_highlight_right21",b54,-0.49500f,-0.65000f,1.53370f,1.20302f,0f,2.88544f);
  var b55=CubeListBuilder.create(); // wing_feather_highlight_right22
  box(b55,24,-0.07700f,-0.77300f,-0.08600f,0.15400f,1.54700f,0.17300f);
  var p55=part(p46,"wing_feather_highlight_right22",b55,-0.44500f,-1.11000f,2.61355f,1.08732f,0f,-2.74396f);
  var b56=CubeListBuilder.create(); // wing_feather_gild_right20
  box(b56,26,-0.07000f,-0.69800f,-0.08000f,0.14000f,1.39600f,0.16000f);
  var p56=part(p46,"wing_feather_gild_right20",b56,-0.34000f,-0.42000f,0.48515f,1.27094f,0f,2.49809f);
  var b57=CubeListBuilder.create(); // wing_feather_gild_right21
  box(b57,26,-0.03400f,-0.79400f,-0.03800f,0.06700f,1.58800f,0.07700f);
  var p57=part(p46,"wing_feather_gild_right21",b57,-0.48500f,-0.75000f,1.53370f,1.20302f,0f,2.88544f);
  var b58=CubeListBuilder.create(); // feather_right_3
  var p58=part(p20,"feather_right_3",b58,-0.77000f,-1.07000f,1.06000f,0f,-0.57596f,0f);
  var b59=CubeListBuilder.create(); // wing_feather_body_right30
  box(b59,29,-0.43000f,-0.76900f,-0.38500f,0.86000f,1.53900f,0.77000f);
  var p59=part(p58,"wing_feather_body_right30",b59,-0.09000f,-0.12000f,0.55955f,1.30888f,0f,2.49809f);
  var b60=CubeListBuilder.create(); // wing_feather_body_right31
  box(b60,29,-0.31800f,-0.88800f,-0.28500f,0.63600f,1.77700f,0.57000f);
  var p60=part(p58,"wing_feather_body_right31",b60,-0.23500f,-0.49000f,1.76890f,1.19553f,0f,2.92504f);
  var b61=CubeListBuilder.create(); // wing_feather_body_right32
  box(b61,29,-0.20600f,-0.85000f,-0.18500f,0.41300f,1.70100f,0.37000f);
  var p61=part(p58,"wing_feather_body_right32",b61,-0.18500f,-1.00500f,3.01435f,1.12446f,0f,-2.76434f);
  var b62=CubeListBuilder.create(); // wing_feather_back_right30
  box(b62,28,-0.29000f,-0.76900f,-0.27500f,0.58000f,1.53900f,0.55000f);
  var p62=part(p58,"wing_feather_back_right30",b62,0.13000f,0.01000f,0.55955f,1.30888f,0f,2.49809f);
  var b63=CubeListBuilder.create(); // wing_feather_back_right31
  box(b63,28,-0.21500f,-0.88800f,-0.20400f,0.42900f,1.77700f,0.40700f);
  var p63=part(p58,"wing_feather_back_right31",b63,-0.01500f,-0.36000f,1.76890f,1.19553f,0f,2.92504f);
  var b64=CubeListBuilder.create(); // wing_feather_back_right32
  box(b64,28,-0.13900f,-0.85000f,-0.13200f,0.27800f,1.70100f,0.26400f);
  var p64=part(p58,"wing_feather_back_right32",b64,0.03500f,-0.87500f,3.01435f,1.12446f,0f,-2.76434f);
  var b65=CubeListBuilder.create(); // wing_feather_highlight_right30
  box(b65,24,-0.16000f,-0.76900f,-0.18000f,0.32000f,1.53900f,0.36000f);
  var p65=part(p58,"wing_feather_highlight_right30",b65,-0.35000f,-0.32000f,0.55955f,1.30888f,0f,2.49809f);
  var b66=CubeListBuilder.create(); // wing_feather_highlight_right31
  box(b66,24,-0.11800f,-0.88800f,-0.13300f,0.23700f,1.77700f,0.26600f);
  var p66=part(p58,"wing_feather_highlight_right31",b66,-0.49500f,-0.69000f,1.76890f,1.19553f,0f,2.92504f);
  var b67=CubeListBuilder.create(); // wing_feather_highlight_right32
  box(b67,24,-0.07700f,-0.85000f,-0.08600f,0.15400f,1.70100f,0.17300f);
  var p67=part(p58,"wing_feather_highlight_right32",b67,-0.44500f,-1.20500f,3.01435f,1.12446f,0f,-2.76434f);
  var b68=CubeListBuilder.create(); // feather_right_4
  var p68=part(p20,"feather_right_4",b68,-0.93000f,-1.36000f,1.25000f,0f,-0.66323f,0f);
  var b69=CubeListBuilder.create(); // wing_feather_body_right40
  box(b69,29,-0.43000f,-0.84100f,-0.38500f,0.86000f,1.68300f,0.77000f);
  var p69=part(p68,"wing_feather_body_right40",b69,-0.09000f,-0.12000f,0.63395f,1.33846f,0f,2.49809f);
  var b70=CubeListBuilder.create(); // wing_feather_body_right41
  box(b70,29,-0.31800f,-0.98300f,-0.28500f,0.63600f,1.96600f,0.57000f);
  var p70=part(p68,"wing_feather_body_right41",b70,-0.23500f,-0.53000f,2.00410f,1.18948f,0f,2.95416f);
  var b71=CubeListBuilder.create(); // wing_feather_body_right42
  box(b71,29,-0.20600f,-0.92800f,-0.18500f,0.41300f,1.85600f,0.37000f);
  var p71=part(p68,"wing_feather_body_right42",b71,-0.18500f,-1.10000f,3.41515f,1.15368f,0f,-2.78282f);
  var b72=CubeListBuilder.create(); // wing_feather_back_right40
  box(b72,28,-0.29000f,-0.84100f,-0.27500f,0.58000f,1.68300f,0.55000f);
  var p72=part(p68,"wing_feather_back_right40",b72,0.13000f,0.01000f,0.63395f,1.33846f,0f,2.49809f);
  var b73=CubeListBuilder.create(); // wing_feather_back_right41
  box(b73,28,-0.21500f,-0.98300f,-0.20400f,0.42900f,1.96600f,0.40700f);
  var p73=part(p68,"wing_feather_back_right41",b73,-0.01500f,-0.40000f,2.00410f,1.18948f,0f,2.95416f);
  var b74=CubeListBuilder.create(); // wing_feather_back_right42
  box(b74,28,-0.13900f,-0.92800f,-0.13200f,0.27800f,1.85600f,0.26400f);
  var p74=part(p68,"wing_feather_back_right42",b74,0.03500f,-0.97000f,3.41515f,1.15368f,0f,-2.78282f);
  var b75=CubeListBuilder.create(); // wing_feather_highlight_right40
  box(b75,24,-0.16000f,-0.84100f,-0.18000f,0.32000f,1.68300f,0.36000f);
  var p75=part(p68,"wing_feather_highlight_right40",b75,-0.35000f,-0.32000f,0.63395f,1.33846f,0f,2.49809f);
  var b76=CubeListBuilder.create(); // wing_feather_highlight_right41
  box(b76,24,-0.11800f,-0.98300f,-0.13300f,0.23700f,1.96600f,0.26600f);
  var p76=part(p68,"wing_feather_highlight_right41",b76,-0.49500f,-0.73000f,2.00410f,1.18948f,0f,2.95416f);
  var b77=CubeListBuilder.create(); // wing_feather_highlight_right42
  box(b77,24,-0.07700f,-0.92800f,-0.08600f,0.15400f,1.85600f,0.17300f);
  var p77=part(p68,"wing_feather_highlight_right42",b77,-0.44500f,-1.30000f,3.41515f,1.15368f,0f,-2.78282f);
  var b78=CubeListBuilder.create(); // wing_feather_gild_right40
  box(b78,26,-0.07000f,-0.84100f,-0.08000f,0.14000f,1.68300f,0.16000f);
  var p78=part(p68,"wing_feather_gild_right40",b78,-0.34000f,-0.42000f,0.63395f,1.33846f,0f,2.49809f);
  var b79=CubeListBuilder.create(); // wing_feather_gild_right41
  box(b79,26,-0.03400f,-0.98300f,-0.03800f,0.06700f,1.96600f,0.07700f);
  var p79=part(p68,"wing_feather_gild_right41",b79,-0.48500f,-0.83000f,2.00410f,1.18948f,0f,2.95416f);
  var b80=CubeListBuilder.create(); // feather_right_5
  var p80=part(p20,"feather_right_5",b80,-1.09000f,-1.65000f,1.44000f,0f,-0.75049f,0f);
  var b81=CubeListBuilder.create(); // wing_feather_body_right50
  box(b81,29,-0.43000f,-0.91400f,-0.38500f,0.86000f,1.82800f,0.77000f);
  var p81=part(p80,"wing_feather_body_right50",b81,-0.09000f,-0.12000f,0.70835f,1.36212f,0f,2.49809f);
  var b82=CubeListBuilder.create(); // wing_feather_body_right51
  box(b82,29,-0.31800f,-1.07800f,-0.28500f,0.63600f,2.15600f,0.57000f);
  var p82=part(p80,"wing_feather_body_right51",b82,-0.23500f,-0.57000f,2.23930f,1.18453f,0f,2.97644f);
  var b83=CubeListBuilder.create(); // wing_feather_body_right52
  box(b83,29,-0.20600f,-1.00600f,-0.18500f,0.41300f,2.01300f,0.37000f);
  var p83=part(p80,"wing_feather_body_right52",b83,-0.18500f,-1.19500f,3.81595f,1.17720f,0f,-2.79964f);
  var b84=CubeListBuilder.create(); // wing_feather_back_right50
  box(b84,28,-0.29000f,-0.91400f,-0.27500f,0.58000f,1.82800f,0.55000f);
  var p84=part(p80,"wing_feather_back_right50",b84,0.13000f,0.01000f,0.70835f,1.36212f,0f,2.49809f);
  var b85=CubeListBuilder.create(); // wing_feather_back_right51
  box(b85,28,-0.21500f,-1.07800f,-0.20400f,0.42900f,2.15600f,0.40700f);
  var p85=part(p80,"wing_feather_back_right51",b85,-0.01500f,-0.44000f,2.23930f,1.18453f,0f,2.97644f);
  var b86=CubeListBuilder.create(); // wing_feather_back_right52
  box(b86,28,-0.13900f,-1.00600f,-0.13200f,0.27800f,2.01300f,0.26400f);
  var p86=part(p80,"wing_feather_back_right52",b86,0.03500f,-1.06500f,3.81595f,1.17720f,0f,-2.79964f);
  var b87=CubeListBuilder.create(); // wing_feather_highlight_right50
  box(b87,24,-0.16000f,-0.91400f,-0.18000f,0.32000f,1.82800f,0.36000f);
  var p87=part(p80,"wing_feather_highlight_right50",b87,-0.35000f,-0.32000f,0.70835f,1.36212f,0f,2.49809f);
  var b88=CubeListBuilder.create(); // wing_feather_highlight_right51
  box(b88,24,-0.11800f,-1.07800f,-0.13300f,0.23700f,2.15600f,0.26600f);
  var p88=part(p80,"wing_feather_highlight_right51",b88,-0.49500f,-0.77000f,2.23930f,1.18453f,0f,2.97644f);
  var b89=CubeListBuilder.create(); // wing_feather_highlight_right52
  box(b89,24,-0.07700f,-1.00600f,-0.08600f,0.15400f,2.01300f,0.17300f);
  var p89=part(p80,"wing_feather_highlight_right52",b89,-0.44500f,-1.39500f,3.81595f,1.17720f,0f,-2.79964f);
  var b90=CubeListBuilder.create(); // sole_left
  box(b90,31,-2.36500f,-0.43500f,-3.33000f,4.73000f,0.87000f,6.66000f);
  var p90=part(p6,"sole_left",b90,0f,11.55000f,-0.47000f,0.03491f,0f,0f);
  var b91=CubeListBuilder.create(); // toe_left
  box(b91,28,-2.19500f,-0.95000f,-1.41500f,4.39000f,1.90000f,2.83000f);
  var p91=part(p6,"toe_left",b91,0f,10.74000f,-2.73000f,-0.29671f,0f,0f);
  var b92=CubeListBuilder.create(); // toe_bevel_left
  box(b92,25,-1.74500f,-0.50500f,-0.56000f,3.49000f,1.01000f,1.12000f);
  var p92=part(p6,"toe_bevel_left",b92,0f,10.60000f,-3.66000f,-0.27925f,0f,0f);
  var b93=CubeListBuilder.create(); // heel_left
  box(b93,28,-2.16000f,-1.36500f,-0.87000f,4.32000f,2.73000f,1.74000f);
  var p93=part(p6,"heel_left",b93,0f,10.38000f,2.09000f,0.15708f,0f,0f);
  var b94=CubeListBuilder.create(); // ankle_cuff_left
  box(b94,28,-2.13000f,-0.99500f,-0.70000f,4.26000f,1.99000f,1.40000f);
  var p94=part(p6,"ankle_cuff_left",b94,0f,8.80000f,-2.10000f,0.24435f,0f,0f);
  var b95=CubeListBuilder.create(); // ankle_cheek_left
  box(b95,28,-0.71500f,-1.26500f,-1.89500f,1.43000f,2.53000f,3.79000f);
  var p95=part(p6,"ankle_cheek_left",b95,2.04000f,9.10000f,0.04000f,0f,0.20944f,0.20944f);
  var b96=CubeListBuilder.create(); // sole_rim_left0
  box(b96,26,-0.13500f,-1.18000f,-0.20000f,0.27000f,2.36100f,0.40000f);
  var p96=part(p6,"sole_rim_left0",b96,-0.95000f,11.47500f,-3.72000f,-0.27609f,0f,-1.49201f);
  var b97=CubeListBuilder.create(); // sole_rim_left1
  box(b97,26,-0.06500f,-1.18000f,-0.09600f,0.13000f,2.36100f,0.19200f);
  var p97=part(p6,"sole_rim_left1",b97,0.95000f,11.47500f,-3.72000f,0.27609f,0f,-1.64958f);
  var b98=CubeListBuilder.create(); // travel_ankle_edge_left0
  box(b98,26,-0.14500f,-1.02100f,-0.19500f,0.29000f,2.04100f,0.39000f);
  var p98=part(p6,"travel_ankle_edge_left0",b98,-0.80500f,8.26500f,-2.77000f,-0.23082f,0f,-1.66370f);
  var b99=CubeListBuilder.create(); // travel_ankle_edge_left1
  box(b99,26,-0.10700f,-1.10800f,-0.14400f,0.21500f,2.21700f,0.28900f);
  var p99=part(p6,"travel_ankle_edge_left1",b99,0.88500f,8.34500f,-2.77000f,0.20840f,0f,-1.39741f);
  var b100=CubeListBuilder.create(); // travel_ankle_edge_left2
  box(b100,26,-0.07000f,-1.02500f,-0.09400f,0.13900f,2.05000f,0.18700f);
  var p100=part(p6,"travel_ankle_edge_left2",b100,2.22500f,8.99000f,-2.08000f,0.64206f,0f,-0.74838f);
  var b101=CubeListBuilder.create(); // travel_buckle_left
  box(b101,26,-0.53000f,-0.53000f,-0.25500f,1.06000f,1.06000f,0.51000f);
  var p101=part(p6,"travel_buckle_left",b101,0f,9.61000f,-3.01000f,0f,0f,0.78540f);
  var b102=CubeListBuilder.create(); // travel_gem_left
  box(b102,27,-0.32500f,-0.32500f,-0.18000f,0.65000f,0.65000f,0.36000f);
  var p102=part(p6,"travel_gem_left",b102,0f,9.61000f,-3.36000f,0f,0f,0.78540f);
  var b103=CubeListBuilder.create(); // ankle_wing_left
  var p103=part(p6,"ankle_wing_left",b103,2.20000f,9.15000f,0.28000f,0f,0.12000f,0f);
  var b104=CubeListBuilder.create(); // wing_mount_left
  box(b104,28,-0.72000f,-1.13500f,-1.07500f,1.44000f,2.27000f,2.15000f);
  var p104=part(p103,"wing_mount_left",b104,0.12000f,0f,0f,-0.24435f,0f,0.24435f);
  var b105=CubeListBuilder.create(); // wing_mount_gold_left
  box(b105,26,-0.38500f,-0.52000f,-0.67500f,0.77000f,1.04000f,1.35000f);
  var p105=part(p103,"wing_mount_gold_left",b105,0.54000f,-0.12000f,-0.13000f,0f,0f,0.29671f);
  var b106=CubeListBuilder.create(); // wing_mount_gem_left
  box(b106,27,-0.19000f,-0.32000f,-0.37000f,0.38000f,0.64000f,0.74000f);
  var p106=part(p103,"wing_mount_gem_left",b106,0.80000f,-0.14000f,-0.14000f,0f,0f,0.29671f);
  var b107=CubeListBuilder.create(); // feather_left_0
  var p107=part(p103,"feather_left_0",b107,0.29000f,-0.20000f,0.49000f,0f,0.31416f,0f);
  var b108=CubeListBuilder.create(); // wing_feather_body_left00
  box(b108,29,-0.43000f,-0.55800f,-0.38500f,0.86000f,1.11700f,0.77000f);
  var p108=part(p107,"wing_feather_body_left00",b108,0.09000f,-0.12000f,0.33635f,1.15130f,0f,-2.49809f);
  var b109=CubeListBuilder.create(); // wing_feather_body_left01
  box(b109,29,-0.31800f,-0.60500f,-0.28500f,0.63600f,1.21100f,0.57000f);
  var p109=part(p107,"wing_feather_body_left01",b109,0.23500f,-0.37000f,1.06330f,1.22402f,0f,-2.74135f);
  var b110=CubeListBuilder.create(); // wing_feather_body_left02
  box(b110,29,-0.20600f,-0.62300f,-0.18500f,0.41300f,1.24600f,0.37000f);
  var p110=part(p107,"wing_feather_body_left02",b110,0.18500f,-0.72000f,1.81195f,0.97305f,0f,2.69629f);
  var b111=CubeListBuilder.create(); // wing_feather_back_left00
  box(b111,28,-0.29000f,-0.55800f,-0.27500f,0.58000f,1.11700f,0.55000f);
  var p111=part(p107,"wing_feather_back_left00",b111,-0.13000f,0.01000f,0.33635f,1.15130f,0f,-2.49809f);
  var b112=CubeListBuilder.create(); // wing_feather_back_left01
  box(b112,28,-0.21500f,-0.60500f,-0.20400f,0.42900f,1.21100f,0.40700f);
  var p112=part(p107,"wing_feather_back_left01",b112,0.01500f,-0.24000f,1.06330f,1.22402f,0f,-2.74135f);
  var b113=CubeListBuilder.create(); // wing_feather_back_left02
  box(b113,28,-0.13900f,-0.62300f,-0.13200f,0.27800f,1.24600f,0.26400f);
  var p113=part(p107,"wing_feather_back_left02",b113,-0.03500f,-0.59000f,1.81195f,0.97305f,0f,2.69629f);
  var b114=CubeListBuilder.create(); // wing_feather_highlight_left00
  box(b114,24,-0.16000f,-0.55800f,-0.18000f,0.32000f,1.11700f,0.36000f);
  var p114=part(p107,"wing_feather_highlight_left00",b114,0.35000f,-0.32000f,0.33635f,1.15130f,0f,-2.49809f);
  var b115=CubeListBuilder.create(); // wing_feather_highlight_left01
  box(b115,24,-0.11800f,-0.60500f,-0.13300f,0.23700f,1.21100f,0.26600f);
  var p115=part(p107,"wing_feather_highlight_left01",b115,0.49500f,-0.57000f,1.06330f,1.22402f,0f,-2.74135f);
  var b116=CubeListBuilder.create(); // wing_feather_highlight_left02
  box(b116,24,-0.07700f,-0.62300f,-0.08600f,0.15400f,1.24600f,0.17300f);
  var p116=part(p107,"wing_feather_highlight_left02",b116,0.44500f,-0.92000f,1.81195f,0.97305f,0f,2.69629f);
  var b117=CubeListBuilder.create(); // wing_feather_gild_left00
  box(b117,26,-0.07000f,-0.55800f,-0.08000f,0.14000f,1.11700f,0.16000f);
  var p117=part(p107,"wing_feather_gild_left00",b117,0.34000f,-0.42000f,0.33635f,1.15130f,0f,-2.49809f);
  var b118=CubeListBuilder.create(); // wing_feather_gild_left01
  box(b118,26,-0.03400f,-0.60500f,-0.03800f,0.06700f,1.21100f,0.07700f);
  var p118=part(p107,"wing_feather_gild_left01",b118,0.48500f,-0.67000f,1.06330f,1.22402f,0f,-2.74135f);
  var b119=CubeListBuilder.create(); // feather_left_1
  var p119=part(p103,"feather_left_1",b119,0.45000f,-0.49000f,0.68000f,0f,0.40143f,0f);
  var b120=CubeListBuilder.create(); // wing_feather_body_left10
  box(b120,29,-0.43000f,-0.62700f,-0.38500f,0.86000f,1.25500f,0.77000f);
  var p120=part(p119,"wing_feather_body_left10",b120,0.09000f,-0.12000f,0.41075f,1.22066f,0f,-2.49809f);
  var b121=CubeListBuilder.create(); // wing_feather_body_left11
  box(b121,29,-0.31800f,-0.69900f,-0.28500f,0.63600f,1.39900f,0.57000f);
  var p121=part(p119,"wing_feather_body_left11",b121,0.23500f,-0.41000f,1.29850f,1.21239f,0f,-2.82869f);
  var b122=CubeListBuilder.create(); // wing_feather_body_left12
  box(b122,29,-0.20600f,-0.69700f,-0.18500f,0.41300f,1.39500f,0.37000f);
  var p122=part(p119,"wing_feather_body_left12",b122,0.18500f,-0.81500f,2.21275f,1.03876f,0f,2.72140f);
  var b123=CubeListBuilder.create(); // wing_feather_back_left10
  box(b123,28,-0.29000f,-0.62700f,-0.27500f,0.58000f,1.25500f,0.55000f);
  var p123=part(p119,"wing_feather_back_left10",b123,-0.13000f,0.01000f,0.41075f,1.22066f,0f,-2.49809f);
  var b124=CubeListBuilder.create(); // wing_feather_back_left11
  box(b124,28,-0.21500f,-0.69900f,-0.20400f,0.42900f,1.39900f,0.40700f);
  var p124=part(p119,"wing_feather_back_left11",b124,0.01500f,-0.28000f,1.29850f,1.21239f,0f,-2.82869f);
  var b125=CubeListBuilder.create(); // wing_feather_back_left12
  box(b125,28,-0.13900f,-0.69700f,-0.13200f,0.27800f,1.39500f,0.26400f);
  var p125=part(p119,"wing_feather_back_left12",b125,-0.03500f,-0.68500f,2.21275f,1.03876f,0f,2.72140f);
  var b126=CubeListBuilder.create(); // wing_feather_highlight_left10
  box(b126,24,-0.16000f,-0.62700f,-0.18000f,0.32000f,1.25500f,0.36000f);
  var p126=part(p119,"wing_feather_highlight_left10",b126,0.35000f,-0.32000f,0.41075f,1.22066f,0f,-2.49809f);
  var b127=CubeListBuilder.create(); // wing_feather_highlight_left11
  box(b127,24,-0.11800f,-0.69900f,-0.13300f,0.23700f,1.39900f,0.26600f);
  var p127=part(p119,"wing_feather_highlight_left11",b127,0.49500f,-0.61000f,1.29850f,1.21239f,0f,-2.82869f);
  var b128=CubeListBuilder.create(); // wing_feather_highlight_left12
  box(b128,24,-0.07700f,-0.69700f,-0.08600f,0.15400f,1.39500f,0.17300f);
  var p128=part(p119,"wing_feather_highlight_left12",b128,0.44500f,-1.01500f,2.21275f,1.03876f,0f,2.72140f);
  var b129=CubeListBuilder.create(); // feather_left_2
  var p129=part(p103,"feather_left_2",b129,0.61000f,-0.78000f,0.87000f,0f,0.48869f,0f);
  var b130=CubeListBuilder.create(); // wing_feather_body_left20
  box(b130,29,-0.43000f,-0.69800f,-0.38500f,0.86000f,1.39600f,0.77000f);
  var p130=part(p129,"wing_feather_body_left20",b130,0.09000f,-0.12000f,0.48515f,1.27094f,0f,-2.49809f);
  var b131=CubeListBuilder.create(); // wing_feather_body_left21
  box(b131,29,-0.31800f,-0.79400f,-0.28500f,0.63600f,1.58800f,0.57000f);
  var p131=part(p129,"wing_feather_body_left21",b131,0.23500f,-0.45000f,1.53370f,1.20302f,0f,-2.88544f);
  var b132=CubeListBuilder.create(); // wing_feather_body_left22
  box(b132,29,-0.20600f,-0.77300f,-0.18500f,0.41300f,1.54700f,0.37000f);
  var p132=part(p129,"wing_feather_body_left22",b132,0.18500f,-0.91000f,2.61355f,1.08732f,0f,2.74396f);
  var b133=CubeListBuilder.create(); // wing_feather_back_left20
  box(b133,28,-0.29000f,-0.69800f,-0.27500f,0.58000f,1.39600f,0.55000f);
  var p133=part(p129,"wing_feather_back_left20",b133,-0.13000f,0.01000f,0.48515f,1.27094f,0f,-2.49809f);
  var b134=CubeListBuilder.create(); // wing_feather_back_left21
  box(b134,28,-0.21500f,-0.79400f,-0.20400f,0.42900f,1.58800f,0.40700f);
  var p134=part(p129,"wing_feather_back_left21",b134,0.01500f,-0.32000f,1.53370f,1.20302f,0f,-2.88544f);
  var b135=CubeListBuilder.create(); // wing_feather_back_left22
  box(b135,28,-0.13900f,-0.77300f,-0.13200f,0.27800f,1.54700f,0.26400f);
  var p135=part(p129,"wing_feather_back_left22",b135,-0.03500f,-0.78000f,2.61355f,1.08732f,0f,2.74396f);
  var b136=CubeListBuilder.create(); // wing_feather_highlight_left20
  box(b136,24,-0.16000f,-0.69800f,-0.18000f,0.32000f,1.39600f,0.36000f);
  var p136=part(p129,"wing_feather_highlight_left20",b136,0.35000f,-0.32000f,0.48515f,1.27094f,0f,-2.49809f);
  var b137=CubeListBuilder.create(); // wing_feather_highlight_left21
  box(b137,24,-0.11800f,-0.79400f,-0.13300f,0.23700f,1.58800f,0.26600f);
  var p137=part(p129,"wing_feather_highlight_left21",b137,0.49500f,-0.65000f,1.53370f,1.20302f,0f,-2.88544f);
  var b138=CubeListBuilder.create(); // wing_feather_highlight_left22
  box(b138,24,-0.07700f,-0.77300f,-0.08600f,0.15400f,1.54700f,0.17300f);
  var p138=part(p129,"wing_feather_highlight_left22",b138,0.44500f,-1.11000f,2.61355f,1.08732f,0f,2.74396f);
  var b139=CubeListBuilder.create(); // wing_feather_gild_left20
  box(b139,26,-0.07000f,-0.69800f,-0.08000f,0.14000f,1.39600f,0.16000f);
  var p139=part(p129,"wing_feather_gild_left20",b139,0.34000f,-0.42000f,0.48515f,1.27094f,0f,-2.49809f);
  var b140=CubeListBuilder.create(); // wing_feather_gild_left21
  box(b140,26,-0.03400f,-0.79400f,-0.03800f,0.06700f,1.58800f,0.07700f);
  var p140=part(p129,"wing_feather_gild_left21",b140,0.48500f,-0.75000f,1.53370f,1.20302f,0f,-2.88544f);
  var b141=CubeListBuilder.create(); // feather_left_3
  var p141=part(p103,"feather_left_3",b141,0.77000f,-1.07000f,1.06000f,0f,0.57596f,0f);
  var b142=CubeListBuilder.create(); // wing_feather_body_left30
  box(b142,29,-0.43000f,-0.76900f,-0.38500f,0.86000f,1.53900f,0.77000f);
  var p142=part(p141,"wing_feather_body_left30",b142,0.09000f,-0.12000f,0.55955f,1.30888f,0f,-2.49809f);
  var b143=CubeListBuilder.create(); // wing_feather_body_left31
  box(b143,29,-0.31800f,-0.88800f,-0.28500f,0.63600f,1.77700f,0.57000f);
  var p143=part(p141,"wing_feather_body_left31",b143,0.23500f,-0.49000f,1.76890f,1.19553f,0f,-2.92504f);
  var b144=CubeListBuilder.create(); // wing_feather_body_left32
  box(b144,29,-0.20600f,-0.85000f,-0.18500f,0.41300f,1.70100f,0.37000f);
  var p144=part(p141,"wing_feather_body_left32",b144,0.18500f,-1.00500f,3.01435f,1.12446f,0f,2.76434f);
  var b145=CubeListBuilder.create(); // wing_feather_back_left30
  box(b145,28,-0.29000f,-0.76900f,-0.27500f,0.58000f,1.53900f,0.55000f);
  var p145=part(p141,"wing_feather_back_left30",b145,-0.13000f,0.01000f,0.55955f,1.30888f,0f,-2.49809f);
  var b146=CubeListBuilder.create(); // wing_feather_back_left31
  box(b146,28,-0.21500f,-0.88800f,-0.20400f,0.42900f,1.77700f,0.40700f);
  var p146=part(p141,"wing_feather_back_left31",b146,0.01500f,-0.36000f,1.76890f,1.19553f,0f,-2.92504f);
  var b147=CubeListBuilder.create(); // wing_feather_back_left32
  box(b147,28,-0.13900f,-0.85000f,-0.13200f,0.27800f,1.70100f,0.26400f);
  var p147=part(p141,"wing_feather_back_left32",b147,-0.03500f,-0.87500f,3.01435f,1.12446f,0f,2.76434f);
  var b148=CubeListBuilder.create(); // wing_feather_highlight_left30
  box(b148,24,-0.16000f,-0.76900f,-0.18000f,0.32000f,1.53900f,0.36000f);
  var p148=part(p141,"wing_feather_highlight_left30",b148,0.35000f,-0.32000f,0.55955f,1.30888f,0f,-2.49809f);
  var b149=CubeListBuilder.create(); // wing_feather_highlight_left31
  box(b149,24,-0.11800f,-0.88800f,-0.13300f,0.23700f,1.77700f,0.26600f);
  var p149=part(p141,"wing_feather_highlight_left31",b149,0.49500f,-0.69000f,1.76890f,1.19553f,0f,-2.92504f);
  var b150=CubeListBuilder.create(); // wing_feather_highlight_left32
  box(b150,24,-0.07700f,-0.85000f,-0.08600f,0.15400f,1.70100f,0.17300f);
  var p150=part(p141,"wing_feather_highlight_left32",b150,0.44500f,-1.20500f,3.01435f,1.12446f,0f,2.76434f);
  var b151=CubeListBuilder.create(); // feather_left_4
  var p151=part(p103,"feather_left_4",b151,0.93000f,-1.36000f,1.25000f,0f,0.66323f,0f);
  var b152=CubeListBuilder.create(); // wing_feather_body_left40
  box(b152,29,-0.43000f,-0.84100f,-0.38500f,0.86000f,1.68300f,0.77000f);
  var p152=part(p151,"wing_feather_body_left40",b152,0.09000f,-0.12000f,0.63395f,1.33846f,0f,-2.49809f);
  var b153=CubeListBuilder.create(); // wing_feather_body_left41
  box(b153,29,-0.31800f,-0.98300f,-0.28500f,0.63600f,1.96600f,0.57000f);
  var p153=part(p151,"wing_feather_body_left41",b153,0.23500f,-0.53000f,2.00410f,1.18948f,0f,-2.95416f);
  var b154=CubeListBuilder.create(); // wing_feather_body_left42
  box(b154,29,-0.20600f,-0.92800f,-0.18500f,0.41300f,1.85600f,0.37000f);
  var p154=part(p151,"wing_feather_body_left42",b154,0.18500f,-1.10000f,3.41515f,1.15368f,0f,2.78282f);
  var b155=CubeListBuilder.create(); // wing_feather_back_left40
  box(b155,28,-0.29000f,-0.84100f,-0.27500f,0.58000f,1.68300f,0.55000f);
  var p155=part(p151,"wing_feather_back_left40",b155,-0.13000f,0.01000f,0.63395f,1.33846f,0f,-2.49809f);
  var b156=CubeListBuilder.create(); // wing_feather_back_left41
  box(b156,28,-0.21500f,-0.98300f,-0.20400f,0.42900f,1.96600f,0.40700f);
  var p156=part(p151,"wing_feather_back_left41",b156,0.01500f,-0.40000f,2.00410f,1.18948f,0f,-2.95416f);
  var b157=CubeListBuilder.create(); // wing_feather_back_left42
  box(b157,28,-0.13900f,-0.92800f,-0.13200f,0.27800f,1.85600f,0.26400f);
  var p157=part(p151,"wing_feather_back_left42",b157,-0.03500f,-0.97000f,3.41515f,1.15368f,0f,2.78282f);
  var b158=CubeListBuilder.create(); // wing_feather_highlight_left40
  box(b158,24,-0.16000f,-0.84100f,-0.18000f,0.32000f,1.68300f,0.36000f);
  var p158=part(p151,"wing_feather_highlight_left40",b158,0.35000f,-0.32000f,0.63395f,1.33846f,0f,-2.49809f);
  var b159=CubeListBuilder.create(); // wing_feather_highlight_left41
  box(b159,24,-0.11800f,-0.98300f,-0.13300f,0.23700f,1.96600f,0.26600f);
  var p159=part(p151,"wing_feather_highlight_left41",b159,0.49500f,-0.73000f,2.00410f,1.18948f,0f,-2.95416f);
  var b160=CubeListBuilder.create(); // wing_feather_highlight_left42
  box(b160,24,-0.07700f,-0.92800f,-0.08600f,0.15400f,1.85600f,0.17300f);
  var p160=part(p151,"wing_feather_highlight_left42",b160,0.44500f,-1.30000f,3.41515f,1.15368f,0f,2.78282f);
  var b161=CubeListBuilder.create(); // wing_feather_gild_left40
  box(b161,26,-0.07000f,-0.84100f,-0.08000f,0.14000f,1.68300f,0.16000f);
  var p161=part(p151,"wing_feather_gild_left40",b161,0.34000f,-0.42000f,0.63395f,1.33846f,0f,-2.49809f);
  var b162=CubeListBuilder.create(); // wing_feather_gild_left41
  box(b162,26,-0.03400f,-0.98300f,-0.03800f,0.06700f,1.96600f,0.07700f);
  var p162=part(p151,"wing_feather_gild_left41",b162,0.48500f,-0.83000f,2.00410f,1.18948f,0f,-2.95416f);
  var b163=CubeListBuilder.create(); // feather_left_5
  var p163=part(p103,"feather_left_5",b163,1.09000f,-1.65000f,1.44000f,0f,0.75049f,0f);
  var b164=CubeListBuilder.create(); // wing_feather_body_left50
  box(b164,29,-0.43000f,-0.91400f,-0.38500f,0.86000f,1.82800f,0.77000f);
  var p164=part(p163,"wing_feather_body_left50",b164,0.09000f,-0.12000f,0.70835f,1.36212f,0f,-2.49809f);
  var b165=CubeListBuilder.create(); // wing_feather_body_left51
  box(b165,29,-0.31800f,-1.07800f,-0.28500f,0.63600f,2.15600f,0.57000f);
  var p165=part(p163,"wing_feather_body_left51",b165,0.23500f,-0.57000f,2.23930f,1.18453f,0f,-2.97644f);
  var b166=CubeListBuilder.create(); // wing_feather_body_left52
  box(b166,29,-0.20600f,-1.00600f,-0.18500f,0.41300f,2.01300f,0.37000f);
  var p166=part(p163,"wing_feather_body_left52",b166,0.18500f,-1.19500f,3.81595f,1.17720f,0f,2.79964f);
  var b167=CubeListBuilder.create(); // wing_feather_back_left50
  box(b167,28,-0.29000f,-0.91400f,-0.27500f,0.58000f,1.82800f,0.55000f);
  var p167=part(p163,"wing_feather_back_left50",b167,-0.13000f,0.01000f,0.70835f,1.36212f,0f,-2.49809f);
  var b168=CubeListBuilder.create(); // wing_feather_back_left51
  box(b168,28,-0.21500f,-1.07800f,-0.20400f,0.42900f,2.15600f,0.40700f);
  var p168=part(p163,"wing_feather_back_left51",b168,0.01500f,-0.44000f,2.23930f,1.18453f,0f,-2.97644f);
  var b169=CubeListBuilder.create(); // wing_feather_back_left52
  box(b169,28,-0.13900f,-1.00600f,-0.13200f,0.27800f,2.01300f,0.26400f);
  var p169=part(p163,"wing_feather_back_left52",b169,-0.03500f,-1.06500f,3.81595f,1.17720f,0f,2.79964f);
  var b170=CubeListBuilder.create(); // wing_feather_highlight_left50
  box(b170,24,-0.16000f,-0.91400f,-0.18000f,0.32000f,1.82800f,0.36000f);
  var p170=part(p163,"wing_feather_highlight_left50",b170,0.35000f,-0.32000f,0.70835f,1.36212f,0f,-2.49809f);
  var b171=CubeListBuilder.create(); // wing_feather_highlight_left51
  box(b171,24,-0.11800f,-1.07800f,-0.13300f,0.23700f,2.15600f,0.26600f);
  var p171=part(p163,"wing_feather_highlight_left51",b171,0.49500f,-0.77000f,2.23930f,1.18453f,0f,-2.97644f);
  var b172=CubeListBuilder.create(); // wing_feather_highlight_left52
  box(b172,24,-0.07700f,-1.00600f,-0.08600f,0.15400f,2.01300f,0.17300f);
  var p172=part(p163,"wing_feather_highlight_left52",b172,0.44500f,-1.39500f,3.81595f,1.17720f,0f,2.79964f);
  return LayerDefinition.create(mesh,512,512);
 }
}
