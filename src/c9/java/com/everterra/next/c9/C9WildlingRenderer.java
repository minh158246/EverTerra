package com.everterra.next.c9;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.*;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;

/** One baked, animated mesh per species. Four UV regions: hide, armor, trim, eyes. */
final class C9WildlingRenderer extends MobRenderer<C9Wildling,LivingEntityRenderState,C9WildlingRenderer.Shape> {
    private final Identifier skin;
    static void register(){
        for(var k:C9Wildling.Kind.values())
            EntityRenderers.register(C9Wildling.TYPES.get(k.ordinal()),ctx->new C9WildlingRenderer(ctx,k));
    }
    private C9WildlingRenderer(EntityRendererProvider.Context ctx,C9Wildling.Kind k){
        super(ctx,new Shape(k),k.width*.47f);
        skin=Identifier.parse("everterra_c9:textures/entity/"+k.key()+".png");
    }
    @Override public LivingEntityRenderState createRenderState(){return new LivingEntityRenderState();}
    @Override public Identifier getTextureLocation(LivingEntityRenderState state){return skin;}

    static final class Shape extends EntityModel<LivingEntityRenderState> {
        private final ModelPart head,left,right,backLeft,backRight,tail;
        private final boolean biped,skate;
        private static boolean upright(int i){return i==1||i==6||i==8;}
        private static CubeListBuilder box(int mat,float x,float y,float z,int w,int h,int d){
            return add(CubeListBuilder.create(),mat,x,y,z,w,h,d);
        }
        private static CubeListBuilder add(CubeListBuilder b,int mat,float x,float y,float z,int w,int h,int d){
            return b.texOffs(0,mat*32).addBox(x,y,z,w,h,d);
        }
        private static ModelPart bake(int i){
            var mesh=new MeshDefinition();var root=mesh.getRoot();
            boolean tall=upright(i),fish=i==5,low=i==0||i==3;
            int hip=tall?14:fish?5:low?6:i==4?13:i==7?11:10;
            int breadth=switch(i){case 0->11;case 3->10;case 4,7,6->12;case 5->14;case 8->6;default->8;};
            int height=tall?11:low||fish?5:i==7?10:8;
            int depth=tall?6:i==3?10:14;
            var body=box(0,-breadth/2f,-height/2f,-depth/2f,breadth,height,depth);
            if(i==0||i==3||i==7)for(int n=-1;n<=1;n++)
                add(body,1,-breadth/2f-.5f,-height/2f-1,n*3-1,breadth+1,3,2);
            if(tall){
                add(body,1,-breadth/2f-.5f,2,-3.5f,breadth+1,3,7);
                add(body,2,-1,2,-4,2,2,1);
                if(i==1)add(body,1,-5,-5,2,10,16,2);
                if(i==6)add(body,2,-7,-6,-4,14,3,8);
                if(i==8)for(int s:new int[]{-1,1})add(body,1,s*3-2,-6,2,4,13,2);
            }
            if(i==9)for(int s:new int[]{-1,1})add(body,2,s*4-1,-5,-5,2,3,9);
            root.addOrReplaceChild("body",body,PartPose.offset(0,24-hip,0));
            int face=i==3?5:i==7||i==4?9:fish?8:7;
            var skull=box(0,-face/2f,-3,-5,face,6,6);
            for(int s:new int[]{-1,1}){
                float px=s*(face/2f-1.5f);
                add(skull,3,px-1,-1.5f,-5.4f,2,1,1);
                switch(i){
                    case 0 -> add(skull,2,s*4-1,-2,-1,2,4,3);
                    case 1 -> add(skull,1,s*4-1,-4,-5,2,8,7);
                    case 2,9 -> add(skull,i==9?2:1,s*2-1,i==9?-9:-6,0,2,i==9?6:3,2);
                    case 3 -> add(skull,2,s*2-1,-5,-3,2,2,3);
                    case 4 -> {add(skull,2,s*5-1,-5,-4,3,3,6);add(skull,1,s*5-1,-3,-5,3,5,2);}
                    case 5 -> add(skull,2,s*4-1,1,-8,1,1,5);
                    case 6 -> add(skull,1,s*3-1,-2,-6,2,5,1);
                    case 7 -> add(skull,2,s*3-1,0,-8,2,4,2);
                    case 8 -> add(skull,2,s*3-1,-6,-1,1,4,1);
                }
            }

            if(i==6||i==1)add(skull,1,-4,-5,-5.5f,8,3,7);
            if(i==6)add(skull,2,-1,-8,-4,2,3,8);
            if(i==2||i==4||i==7||i==9)add(skull,1,-2,0,-8,4,3,4);
            root.addOrReplaceChild("head",skull,PartPose.offset(0,24-hip-(tall?8:fish?0:1),tall?0:-depth/2f));
            for(int n=0;n<4;n++){
                int s=n%2==0?1:-1;
                boolean front=n<2;
                int pivot=tall?(front?hip+4:hip-4):hip-1;
                float side=tall?(front?breadth/2f+1:2):breadth/2f-1;
                var leg=box(1,-1.5f,0,-1.5f,3,pivot,3);
                if(fish){
                    int span=front?7:4;
                    leg=box(front?1:2,s<0?-span:0,0,-3,span,1,front?8:5);
                }else if(tall&&front){
                    leg=box(0,-1.5f,0,-2,3,10,4);
                    if(i==8)add(leg,2,-1,7,-7,2,3,6);
                    if(i==6&&s==1)add(leg,1,-3,3,-4,6,11,2);
                    if(i==1&&s==-1)add(leg,2,-1,8,-5,2,4,3);
                }else if(i==3)add(leg,2,s>0?0:-4,0,-1,4,2,2);
                root.addOrReplaceChild("limb"+n,leg,PartPose.offset(s*side,24-pivot,tall?0:front?-3:4));
            }
            var tip=CubeListBuilder.create();
            if(!tall){
                int length=fish?11:i==7?3:7;
                add(tip,1,-1,0,0,2,2,length);
                if(i==9||fish||i==0)add(tip,2,-2,-1,length-2,4,3,3);
            }
            root.addOrReplaceChild("tail",tip,PartPose.offset(0,24-hip-1,depth/2f));
            return LayerDefinition.create(mesh,64,128).bakeRoot();
        }
        Shape(C9Wildling.Kind k){
            super(bake(k.ordinal()));
            biped=upright(k.ordinal());skate=k==C9Wildling.Kind.TIDE_SKATE;
            head=root.getChild("head");tail=root.getChild("tail");
            left=root.getChild("limb0");right=root.getChild("limb1");
            backLeft=root.getChild("limb2");backRight=root.getChild("limb3");
        }
        @Override public void setupAnim(LivingEntityRenderState s){
            super.setupAnim(s);
            head.yRot=(float)Math.toRadians(s.yRot);head.xRot=(float)Math.toRadians(s.xRot)*.65f;
            float wave=(float)Math.sin(s.ageInTicks*.18);
            float step=(float)Math.cos(s.walkAnimationPos*.68)*s.walkAnimationSpeed;
            if(skate){
                left.zRot=backLeft.zRot=wave*.38f;
                right.zRot=backRight.zRot=-left.zRot;
            }else{
                left.xRot=backRight.xRot=step;
                right.xRot=backLeft.xRot=-step;
                if(biped){left.xRot-=.38f;right.xRot-=.38f;}
            }
            tail.yRot=wave*(skate?.51f:.18f);
        }
    }
}
