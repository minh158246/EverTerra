package com.everterra.next.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import java.io.*;
import java.util.*;
import static com.everterra.next.client.OlympusBossRenderer.Frame.*;

/** Exact rigid-skinned model from Minh's original Chronos GLB. Native Java
 * render path, no external animation mod needed. All joints are evaluated
 * once per frame; scythe/armor remain parented to their proper bones. */
final class ChronosBossModel {
    static final Identifier ATLAS=Identifier.fromNamespaceAndPath("everterra_next","textures/entity/chronos_atlas.png");
    static final Identifier GLOW=Identifier.fromNamespaceAndPath("everterra_next","textures/entity/chronos_emissive.png");
    private record Bone(String name,int parent,Vector3f offset,Vector3f bind){}
    private record Face(int bone,int flags,float[] v){}
    private record Channel(int bone,int type,float[] time,float[][] values){}
    private record Mesh(Bone[] bones,Face[] faces,Channel[] channels,Map<String,Integer> index){}
    private static final Mesh MESH=load();
    private static Mesh load(){
        try(var raw=ChronosBossModel.class.getResourceAsStream("/assets/everterra_next/models/entity/chronos_mesh.bin")){
            if(raw==null)throw new IOException("missing Chronos model");
            try(var in=new DataInputStream(new BufferedInputStream(raw))){
                if(in.readInt()!=0x4348524f||in.readUnsignedShort()!=1)throw new IOException("invalid Chronos model version");
                int count=in.readUnsignedShort();if(count!=64)throw new IOException("wrong bone count");
                Bone[] b=new Bone[count];Map<String,Integer> index=new HashMap<>();
                for(int i=0;i<count;i++){String name=in.readUTF();int parent=in.readShort();var offset=new Vector3f(in.readFloat(),in.readFloat(),in.readFloat());var bind=new Vector3f(offset);if(parent>=0)bind.add(b[parent].bind);b[i]=new Bone(name,parent,offset,bind);index.put(name,i);}
                int n=in.readInt();if(n!=4560)throw new IOException("wrong face count");
                Face[] faces=new Face[n];
                for(int i=0;i<n;i++){int bone=in.readUnsignedShort(),flags=in.readUnsignedByte();float[] v=new float[32];for(int k=0;k<32;k++)v[k]=in.readFloat();faces[i]=new Face(bone,flags,v);}
                int nc=in.readUnsignedShort();Channel[] channels=new Channel[nc];
                for(int i=0;i<nc;i++){int bone=in.readUnsignedShort(),type=in.readUnsignedByte(),keys=in.readUnsignedShort();float[] time=new float[keys];float[][] values=new float[keys][type==1?4:3];for(int k=0;k<keys;k++){time[k]=in.readFloat();for(int j=0;j<values[k].length;j++)values[k][j]=in.readFloat();}channels[i]=new Channel(bone,type,time,values);}
                if(in.read()!=-1)throw new IOException("unexpected trailing mesh data");
                return new Mesh(b,faces,channels,Map.copyOf(index));
            }
        }catch(IOException e){throw new ExceptionInInitializerError(e);}
    }
    static record Rig(Matrix4f[] world){}
    private static int bone(String name){return MESH.index.get(name);}
    private static void rotate(Quaternionf[] q,String name,float x,float y,float z){q[bone(name)].rotateXYZ(x,y,z);}
    private static void setRotation(Quaternionf[] q,String name,Quaternionf rotation){q[bone(name)].set(rotation);}
    private static Vector3f vec(Vec3 p,float s){return new Vector3f((float)p.x*s,(float)p.y*s,(float)p.z*s);}
    private static Quaternionf rotTo(Vector3f from,Vector3f to){if(to.lengthSquared()<.000001)return new Quaternionf();return new Quaternionf().rotationTo(new Vector3f(from).normalize(),new Vector3f(to).normalize());}
    /** Construct an oriented limb frame from the actual elbow plane. Unlike a shortest-arc rotation, this cannot spin 180 degrees when a forearm crosses the bind axis. */
    private static Quaternionf orientedLink(Vector3f direction,Vector3f planeNormal,int sign){
        Vector3f x=new Vector3f(direction).normalize().mul(sign);
        Vector3f z=new Vector3f(planeNormal).normalize().mul(-sign);
        Vector3f y=z.cross(x,new Vector3f()).normalize();
        z=x.cross(y,new Vector3f()).normalize();
        return new Quaternionf().setFromNormalized(new org.joml.Matrix3f().setColumn(0,x).setColumn(1,y).setColumn(2,z));
    }
    private static void jointArm(Quaternionf[] q,String side,int sign,Vec3 target,OlympusBossModels.ArmPose arms,boolean right,double cast){
        int upper=bone("upper_arm_"+side),lower=bone("forearm_"+side),hand=bone("hand_"+side);
        Vector3f origin=MESH.bones[upper].bind,aim=vec(target,1.27f).sub(origin);
        double l1=MESH.bones[lower].offset.length(),l2=MESH.bones[hand].offset.length();
        float length=(float)Math.clamp(aim.length(),Math.abs(l1-l2)+.04,l1+l2-.045);
        if(aim.lengthSquared()<.001)aim.set(sign,-1,0);aim.normalize();
        Vector3f bend=new Vector3f(sign*.63f,-.08f,-.65f);
        bend.fma(-bend.dot(aim),aim);if(bend.lengthSquared()<.001)bend.set(0,0,-1).fma(aim.z,aim);bend.normalize();
        float along=(float)((l1*l1-l2*l2+length*length)/(2*length));
        float height=(float)Math.sqrt(Math.max(0,l1*l1-along*along));
        Vector3f elbow=new Vector3f(aim).mul(along).fma(height,bend);
        Vector3f next=new Vector3f(aim).mul(length).sub(elbow),axis=new Vector3f(sign,0,0);
                Quaternionf a=rotTo(axis,elbow),globalLower=rotTo(axis,next);
        if(cast>0){
                        // Keep the cast wrist comfortably in front of the shoulder instead
            // of passing through the shoulder pivot and making the IK flip.
            Vector3f ca=vec(target,1.27f).sub(origin);
            float delta=ca.z-.46f;ca.z=.5f*(ca.z+.46f+(float)Math.sqrt(delta*delta+.06));
            float cl=(float)Math.clamp(ca.length(),Math.abs(l1-l2)+.04,l1+l2-.045);ca.normalize();
            Vector3f castBend=sign<0?new Vector3f(-.775f,-.530f,-.345f):new Vector3f(.931f,-.342f,-.131f);
            castBend.fma(-castBend.dot(ca),ca).normalize();
            float x=(float)((l1*l1-l2*l2+cl*cl)/(2*cl)),h=(float)Math.sqrt(Math.max(0,l1*l1-x*x));
            Vector3f e=new Vector3f(ca).mul(x).fma(h,castBend),n=new Vector3f(ca).mul(cl).sub(e),plane=e.cross(n,new Vector3f());
            a.slerp(orientedLink(e,plane,sign),(float)cast);globalLower.slerp(orientedLink(n,plane,sign),(float)cast);
        }
        q[upper].set(a);q[lower].set(new Quaternionf(a).invert().mul(globalLower));
        // The wrist compensates the arm's bend, retaining the authored
        // upright scythe and following the old validated cast pose angles.
        Quaternionf wrist=new Quaternionf();
        if(right)wrist.rotateY((float)(arms.yaw()-Math.PI+.34)).rotateX((float)(arms.pitch()-.14)).rotateZ((float)(arms.roll()+.13));
        else if(cast>0){
            // Open-hand spellcasting: pronounce the wrist independently of elbow flex.
            float extension=(float)Math.clamp((target.z-.55)*.65,-.55,.62);
            float raise=(float)Math.clamp((target.y-4.0)*.42,-.55,.62);
            Quaternionf spellWrist=new Quaternionf().rotateY((float)(-.40+extension*.92)).rotateX(.15f-raise*.78f).rotateZ(sign*(.20f+extension*.78f+raise*.24f));
            wrist.rotateX(.15f).rotateZ(sign*.20f).slerp(spellWrist,(float)cast);
        }else wrist.rotateX(.15f).rotateZ(sign*.20f);
        q[hand].set(new Quaternionf(globalLower).invert().mul(wrist));
    }
    static Rig rig(OlympusBossRenderer.Frame f,OlympusBossModels.ArmPose arms,OlympusBossModels.BodyPose body){
        if(arms==null)arms=OlympusBossModels.sampleArms(f);
        int n=MESH.bones.length;var pos=new Vector3f[n];var q=new Quaternionf[n];var scale=new Vector3f[n];
        for(int i=0;i<n;i++){pos[i]=new Vector3f(MESH.bones[i].offset);q[i]=new Quaternionf();scale[i]=new Vector3f(1);}
        float clock=(float)((f.age()/20.)%4);
        for(Channel c:MESH.channels){
            int j=0;while(j+1<c.time.length&&c.time[j+1]<=clock)j++;
            int k=Math.min(j+1,c.time.length-1);float t=k==j?0:(clock-c.time[j])/(c.time[k]-c.time[j]);float[] a=c.values[j],b=c.values[k];
            if(c.type==1)q[c.bone].set(a[0],a[1],a[2],a[3]).slerp(new Quaternionf(b[0],b[1],b[2],b[3]),t);
            else {Vector3f v=c.type==0?pos[c.bone]:scale[c.bone];v.set(a[0],a[1],a[2]).lerp(new Vector3f(b[0],b[1],b[2]),t);}
        }
        float walk=(float)(ease(clamp(f.speed()/.28))*body.footWeight()),wave=(float)Math.sin(f.walk());
        float crouch=(float)(body.crouch()+.35*f.transitionPulse());
        boolean cast=!f.chaos()&&f.attack()>0&&com.everterra.next.boss.ChronosLaw.enabled(f.attack());
        pos[bone("pelvis")].y-=crouch;
        pos[bone("pelvis")].x+=wave*walk*.10f;
        rotate(q,"pelvis",0,-.12f*wave*walk,0);
        rotate(q,"spine",(float)(body.lean()*.70+.09*walk), (float)(body.turn()*.58), (float)(body.roll()*.65));
        rotate(q,"thorax",(float)(body.lean()*.30), (float)(body.turn()*.42), (float)(body.roll()*.35+.07*f.bank()));
        if(cast){
            rotate(q,"neck",(float)(body.head()*.34),(float)(-body.turn()*.12),(float)(-body.roll()*.14));
            rotate(q,"head",(float)(body.head()*.66),(float)(-body.turn()*.23),(float)(-body.roll()*.08));
            pos[bone("pelvis")].x+=(float)(body.roll()*.15);
            pos[bone("pelvis")].z+=(float)(body.lean()*.12);
        }else rotate(q,"head",(float)body.head(),(float)(-body.turn()*.35),0);
        rotate(q,"jaw",(float)(-.06*f.effort()),0,0);
        for(int side:new int[]{-1,1}){
            String s=side<0?"R":"L";float stride=wave*walk*side;
            float planted=cast?(float)(Math.abs(body.turn())*.13+Math.max(0,side*body.roll())*.30+Math.max(0,body.lean())*.11):0;
            rotate(q,"thigh_"+s,-stride*.48f+.09f*crouch-planted*.30f,cast?(float)(side*body.turn()*.12):0,cast?(float)(side*planted*.30):0);
            rotate(q,"shin_"+s,Math.max(0,stride)*.75f+crouch*.25f+planted*.57f,0,0);
            rotate(q,"foot_"+s,-Math.max(0,stride)*.35f-planted*.27f,cast?(float)(side*body.turn()*.09):0,cast?(float)(-side*planted*.30):0);
            rotate(q,"robe_"+s,-stride*.20f,0,side*.035f);
            rotate(q,"cloak_"+s,(float)(.08*Math.sin(f.age()*.11+side)+walk*.16),0,side*.07f);
        }
        rotate(q,"mantle_hem",(float)(.07*Math.sin(f.age()*.09)+walk*.15),0,0);
        double blend=cast?ease(clamp(f.tick()/8.))*ease(clamp((f.duration()-f.tick())/10.)):0;
        jointArm(q,"R",-1,arms.right(),arms,true,blend);jointArm(q,"L",1,arms.left(),arms,false,blend);
        // Pauldrons counter part of the upper-arm rotation, maintaining
        // the shoulder armor silhouette instead of following a T-pose.
        q[bone("pauldron_R")].set(new Quaternionf(q[bone("upper_arm_R")]).invert().slerp(new Quaternionf(),.35f));
        q[bone("pauldron_L")].set(new Quaternionf(q[bone("upper_arm_L")]).invert().slerp(new Quaternionf(),.35f));
        if(!f.chaos()&&f.attack()==com.everterra.next.boss.TemporalCollapse.INDEX)
            CollapsePose.apply(f.tick(),MESH.index,q);
        Matrix4f root=new Matrix4f().rotateY((float)Math.toRadians(-f.yaw()));
        if(f.intro()>0)root.translate(0,(float)(-8*(1-ease(f.introProgress()*1.25))),0);
        float death=(float)clamp(f.death()/20.);
        if(death>0)root.translate(0,-death*.75f,0).rotateZ(death*.85f);
        Matrix4f[] world=new Matrix4f[n];
        for(int i=0;i<n;i++){int p=MESH.bones[i].parent;world[i]=new Matrix4f(p<0?root:world[p]).translate(pos[i]).rotate(q[i]).scale(scale[i]);}
        return new Rig(world);
    }
    static void draw(PoseStack.Pose pose,VertexConsumer consumer,OlympusBossRenderer.Frame f,Rig rig,int pass){
        int tint=f.hurt()>0?0xffffd5d5:0xffffffff;
        Vector3f v=new Vector3f(),normal=new Vector3f();
        for(Face face:MESH.faces){
            int material=face.flags&3;
            if(pass==0&&material!=0||pass==1&&material==0||pass==2&&(face.flags&4)==0)continue;
            Matrix4f m=rig.world[face.bone];float[] a=face.v;
            for(int i=0;i<32;i+=8){
                v.set(a[i],a[i+1],a[i+2]);m.transformPosition(v);
                normal.set(a[i+3],a[i+4],a[i+5]);m.transformDirection(normal).normalize();
                consumer.addVertex(pose,v.x,v.y,v.z).setColor(pass==2?0xffffffff:tint)
                    .setUv(a[i+6],a[i+7]).setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(pass==2?LightCoordsUtil.FULL_BRIGHT:f.light()).setNormal(pose,normal.x,normal.y,normal.z);
            }
        }
    }
}
