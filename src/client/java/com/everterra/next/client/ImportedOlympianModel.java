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
import static com.everterra.next.client.OlympianMiniBossRenderer.Frame;

/** The three supplied Blockbench GLBs, exact rigid native quads and original UVs.
 * Pose timing is driven by the existing P124 synchronized combat frame; only
 * the visual skeleton is retargeted. Weapon, palms and effects share this rig. */
final class ImportedOlympianModel {
    private static final String[] KINDS={"zeus","poseidon","hades"};
    static final Identifier[] ALBEDO=identifiers("_albedo.png"), EMISSIVE=identifiers("_emissive.png");
    private static Identifier[] identifiers(String suffix){return Arrays.stream(KINDS).map(k->Identifier.fromNamespaceAndPath("everterra_next","textures/entity/royal125/"+k+suffix)).toArray(Identifier[]::new);}
    record Bone(String name,int parent,Vector3f offset){}
    record Face(int bone,boolean glow,float[] verts,int segment){}
    record Channel(int bone,float[] times,Quaternionf[] values){}
    record Mesh(Bone[] bones,Face[] faces,Channel[] channels,Vec3 tip,Vec3 base,Map<String,Integer> index){}
    record Rig(Mesh mesh,Matrix4f[] world,Matrix4f[] lower,Matrix4f[] foot){}
    record Cached(Frame frame,Rig rig){}
    private static final Mesh[] MESHES=Arrays.stream(KINDS).map(ImportedOlympianModel::load).toArray(Mesh[]::new);
    private static final ThreadLocal<Cached> CACHE=new ThreadLocal<>();
    private static Mesh load(String k){
        try(var in=new DataInputStream(new BufferedInputStream(Objects.requireNonNull(ImportedOlympianModel.class.getResourceAsStream("/assets/everterra_next/models/entity/royal125/"+k+".bin"))))){
            if(in.readInt()!=0x524f5931||in.readUnsignedShort()!=1)throw new IOException("Invalid imported royal mesh "+k);
            int n=in.readUnsignedShort();if(n!=14)throw new IOException("Unexpected rig size "+n);
            Bone[] bones=new Bone[n];Map<String,Integer> index=new HashMap<>();
            for(int i=0;i<n;i++){String name=in.readUTF();int parent=in.readShort();if(parent>=i)throw new IOException("Bone order");bones[i]=new Bone(name,parent,new Vector3f(in.readFloat(),in.readFloat(),in.readFloat()));index.put(name,i);}
            int count=in.readInt();if(count<2000||count>4000)throw new IOException("Incorrect model quads");Face[] faces=new Face[count];
            for(int i=0;i<count;i++){int bone=in.readUnsignedShort();boolean glow=in.readUnsignedByte()!=0;float[] q=new float[32];for(int j=0;j<32;j++)q[j]=in.readFloat();faces[i]=new Face(bone,glow,q,0);}
            // Six successive faces form a whole original cuboid. Assign existing boots,
            // shins and fists to supplemental joints; no new geometry or UV changes.
            if(count%6!=0)throw new IOException("Imported cuboid topology");
            int[] cuboidIndex=new int[n];
            for(int i=0;i<count;i+=6){Face a=faces[i];String name=bones[a.bone].name;int cube=cuboidIndex[a.bone]++;float hi=-Float.MAX_VALUE;
                for(int j=i;j<i+6;j++){Face b=faces[j];if(b.bone!=a.bone||b.glow!=a.glow)throw new IOException("Split original cube");for(int v=1;v<32;v+=8)hi=Math.max(hi,b.verts[v]);}
                // The hanging skirt's gold trim belongs to the thigh (cubes 10..18).
                // Keep it together rather than bending low trim fragments with the boot.
                int segment=name.endsWith("_leg")?(cube>=2&&cube<=4?2:cube==1||cube>=5&&cube<=9||cube==19?1:0):name.endsWith("_forearm")&&cube>=8&&cube<=13?1:0;
                if(name.endsWith("_leg")&&segment==2&&hi> -1.29f||name.endsWith("_forearm")&&segment==1&&hi>-.455f)throw new IOException("Joint geometry changed");
                if(segment!=0)for(int j=i;j<i+6;j++){Face b=faces[j];faces[j]=new Face(b.bone,b.glow,b.verts,segment);}
            }
            Vec3 tip=new Vec3(in.readFloat(),in.readFloat(),in.readFloat()),base=new Vec3(in.readFloat(),in.readFloat(),in.readFloat());
            int nc=in.readUnsignedShort();Channel[] channels=new Channel[nc];for(int i=0;i<nc;i++){int bone=in.readUnsignedShort(),nk=in.readUnsignedShort();float[] times=new float[nk];Quaternionf[] values=new Quaternionf[nk];for(int j=0;j<nk;j++){times[j]=in.readFloat();values[j]=new Quaternionf(in.readFloat(),in.readFloat(),in.readFloat(),in.readFloat());}channels[i]=new Channel(bone,times,values);}
            if(in.read()!=-1)throw new IOException("Unexpected trailing mesh bytes");return new Mesh(bones,faces,channels,tip,base,Map.copyOf(index));
        }catch(Exception e){throw new ExceptionInInitializerError(e);}
    }
    private static void sourceRotation(Matrix4f m,double x,double y,double z){m.rotateY((float)y).rotateZ((float)-z).rotateX((float)-x);}
    private static Quaternionf idle(Channel c,double seconds){
        float end=c.times[c.times.length-1],t=end>0?(float)(seconds%end):0;int i=0;while(i+1<c.times.length&&c.times[i+1]<=t)i++;
        int j=Math.min(i+1,c.times.length-1);float u=i==j?0:(t-c.times[i])/Math.max(.0001f,c.times[j]-c.times[i]);return new Quaternionf(c.values[i]).slerp(c.values[j],u);
    }
    static Rig rig(Frame f){
        Cached c=CACHE.get();if(c!=null&&c.frame==f)return c.rig;
        Mesh mesh=MESHES[f.kind().ordinal()];var q=OlympianMiniBossModel.exactPose(f);Matrix4f[] world=new Matrix4f[mesh.bones.length],lower=new Matrix4f[mesh.bones.length],foot=new Matrix4f[mesh.bones.length];
        // Author's Blockbench front is -Z and right hand +X; native combat
        // world uses the inverse. The 0.76 scale fits the existing 3-block boss.
        Matrix4f root=OlympianMiniBossModel.rootTransform(f).rotateY((float)Math.PI).scale(.76f);
        for(int i=0;i<world.length;i++){
            Bone b=mesh.bones[i];Matrix4f m=new Matrix4f(b.parent<0?root:b.name.equals("weapon")?lower[b.parent]:world[b.parent]).translate(b.offset);
            switch(b.name){
                case "hips" -> {
                    boolean king=f.kind()==com.everterra.next.boss.OlympianMiniBossEntity.Kind.ZEUS;
                    double transfer=king?Frame.ease(f.effort())*(1-Frame.ease((f.speed()-.06)/.34)):0;
                    double bias=Math.clamp((q.rKnee()-q.lKnee())*.33-q.rz()*.20,-.18,.18)*transfer;
                    double push=Math.clamp(-q.rx()*.20,-.13,.13)*transfer;
                    m.translate((float)(-.032*Math.sin(f.stride())-.042*f.moveSide()+bias),(float)(q.dy()/.76),(float)push);
                    sourceRotation(m,0,q.ry()*(king?.42:.22),-q.rz()*.4);
                }
                case "body" -> sourceRotation(m,q.rx(),q.ry()*(f.kind()==com.everterra.next.boss.OlympianMiniBossEntity.Kind.ZEUS?.58:.78),q.rz());
                case "head" -> sourceRotation(m,q.neck()+q.head(),q.ry()*.16+f.turn()*.17-f.moveSide()*.07,-q.rz()*.25);
                case "right_leg" -> {double side=f.kind()==com.everterra.next.boss.OlympianMiniBossEntity.Kind.ZEUS?Math.clamp(f.moveSide()*2.6,-1,1):0;sourceRotation(m,q.rHip(),.08*side,-.028-.035*f.moveSide()-.17*side*(.50+.50*Math.sin(f.stride())));}
                case "left_leg" -> {double side=f.kind()==com.everterra.next.boss.OlympianMiniBossEntity.Kind.ZEUS?Math.clamp(f.moveSide()*2.6,-1,1):0;sourceRotation(m,q.lHip(),.08*side,.028-.035*f.moveSide()-.17*side*(.50-.50*Math.sin(f.stride())));}
                case "right_arm" -> sourceRotation(m,q.rShoulder(),-q.rTwist(),-(q.rSpread()-.29));
                case "left_arm" -> sourceRotation(m,q.lShoulder(),q.lTwist(),q.lSpread()-.29);
                case "right_forearm" -> sourceRotation(m,q.rElbow(),0,0);
                case "left_forearm" -> sourceRotation(m,q.lElbow(),0,0);
                case "weapon" -> {
                    double ready=f.kind()==com.everterra.next.boss.OlympianMiniBossEntity.Kind.ZEUS?.46:.10,cast=Frame.ease(f.effort());
                    double pole=f.kind()==com.everterra.next.boss.OlympianMiniBossEntity.Kind.ZEUS?switch(f.attack()){
                        case 0->.82;case 1->1.47;case 2->.23;case 3->.10;case 4->.52;default->.46;}:f.kind()==com.everterra.next.boss.OlympianMiniBossEntity.Kind.POSEIDON&&(f.attack()==2||f.attack()==4)?.60:f.kind()==com.everterra.next.boss.OlympianMiniBossEntity.Kind.HADES&&(f.attack()==1||f.attack()==3||f.attack()==4)?.65:Math.PI*.42;
                    sourceRotation(m,q.rWrist()+ready+(pole-ready)*cast-wristAngle(q.rWrist(),f.effort()),-.07,.06);
                }
                case "beard" -> sourceRotation(m,.035*f.effort(),0,.018*Math.sin(f.age()*.09));
                case "cloak" -> sourceRotation(m,.12*f.moveForward()+.09*q.cloth(),0,.045*f.moveSide());
                case "halo" -> sourceRotation(m,0,.03*f.turn(),.022*Math.sin(f.age()*.07));
                default -> {}
            }
            for(Channel channel:mesh.channels)if(channel.bone==i)m.rotate(idle(channel,f.age()/20.));
            world[i]=m;
            if(b.name.endsWith("_leg")){
                boolean right=b.name.startsWith("right");double knee=right?q.rKnee():q.lKnee(),ankle=right?q.rAnkle():q.lAnkle();
                Matrix4f shin=new Matrix4f(m).translate(0,-.86f,0);sourceRotation(shin,Math.clamp(knee,-.10,f.kind()==com.everterra.next.boss.OlympianMiniBossEntity.Kind.ZEUS?.74:.62),0,0);shin.translate(0,.86f,0);lower[i]=shin;
                Matrix4f boot=new Matrix4f(shin).translate(0,-1.32f,0);sourceRotation(boot,Math.clamp(ankle,-.28,.28),0,0);foot[i]=boot.translate(0,1.32f,0);
            }else if(b.name.endsWith("_forearm")){
                double wrist=b.name.startsWith("right")?q.rWrist():q.lWrist();Matrix4f hand=new Matrix4f(m).translate(0,-.475f,-.10f);sourceRotation(hand,wristAngle(wrist,f.effort()),0,0);lower[i]=hand.translate(0,.475f,.10f);
            }else lower[i]=m;
        }
        Rig r=new Rig(mesh,world,lower,foot);CACHE.set(new Cached(f,r));return r;
    }
    private static Vec3 at(Rig r,String bone,Vec3 v){var m=r.world[r.mesh.index.get(bone)];Vector3f p=m.transformPosition(new Vector3f((float)v.x,(float)v.y,(float)v.z));return new Vec3(p.x,p.y,p.z);}
    static Vec3 tip(Frame f){Rig r=rig(f);return at(r,"weapon",r.mesh.tip);}
    static Vec3 base(Frame f){Rig r=rig(f);return at(r,"weapon",r.mesh.base);}
    private static double wristAngle(double angle,double effort){return Math.clamp(angle*.72,-.34,.34);}
    static Vec3 palm(Frame f,boolean weaponHand){Rig r=rig(f);var m=r.lower[r.mesh.index.get(weaponHand?"right_forearm":"left_forearm")];Vector3f p=m.transformPosition(new Vector3f(weaponHand?.125f:-.125f,-.625f,-.19f));return new Vec3(p.x,p.y,p.z);}
    static void draw(PoseStack.Pose pose,VertexConsumer consumer,Frame f,boolean glow){
        Rig r=rig(f);Vector3f p=new Vector3f(),n=new Vector3f();int tint=f.hurt()>0?0xffffd5d5:0xffffffff;
        for(Face face:r.mesh.faces){
            if(glow&&!face.glow)continue;
            Matrix4f m=face.segment==2?r.foot[face.bone]:face.segment==1?r.lower[face.bone]:r.world[face.bone];float[] a=face.verts;
            for(int i=0;i<32;i+=8){p.set(a[i],a[i+1],a[i+2]);m.transformPosition(p);n.set(a[i+3],a[i+4],a[i+5]);m.transformDirection(n).normalize();
                consumer.addVertex(pose,p.x,p.y,p.z).setColor(glow?0xffffffff:tint).setUv(a[i+6],a[i+7]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(glow?LightCoordsUtil.FULL_BRIGHT:f.light()).setNormal(pose,n.x,n.y,n.z);
            }
        }
    }
}
