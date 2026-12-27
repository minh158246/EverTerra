package com.everterra.next.client;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Six independent two-link IK chains. All coordinates are in the articulated
 * chest frame, so a shoulder, elbow, wrist and hand never rotate together
 * as one rigid object. Quaternion transforms avoid Euler-dependent folding. */
final class ChaosArmRig {
    private static final double L1=1.73,L2=1.54;
    private static final Vec3 DOWN=new Vec3(0,-1,0);
    private ChaosArmRig(){}
    record Solve(Vec3 shoulder,Vec3 elbow,Vec3 wrist,Vec3 aim,double hingeAngle) {}
    record Matrices(Matrix4f shoulder,Matrix4f upper,Matrix4f elbow,Matrix4f fore,Matrix4f wrist,Solve joints) {}
    static Solve solve(int side,int tier,double sx,double sy,double sz,BossCastChoreography.Joint j,double gait,double cycle){
        boolean primary=tier==0;
        // Scapular glide is an actual independent track: raised hands move
        // the shoulder upward/outward and twist moves it forward/back.
        double up=primary?.15*Math.max(0,j.lift()):.08*Math.max(0,j.lift());
        Vec3 shoulder=new Vec3(sx+side*.10*j.fan(),sy+up,sz+.13*j.twist());
        // Spherical hand goal: neutral physical wrist hangs down; spectral
        // hands start open to the side. Casts can lift, cross, aim and slam.
        double polar=primary?.31+j.lift()*.96:tier==1?1.80+j.lift()*.43:1.49+j.lift()*.49;
        polar=Math.clamp(polar+side*.11*gait*Math.sin(cycle),.12,2.75);
        double azimuth=primary?.30+j.fan()*1.18+j.twist()*.22:1.36+j.fan()*.39+j.twist()*.27;
        azimuth=Math.clamp(azimuth,-.50,2.11);
        Vec3 aim=new Vec3(side*Math.sin(polar)*Math.sin(azimuth),-Math.cos(polar),Math.sin(polar)*Math.cos(azimuth)).normalize();
        // Physically meaningful angle -> distance. Prevent any straight
        // hinge, and allow a cast to noticeably bend then extend the elbow.
        double bend=Math.clamp(j.elbow()*.90+(primary?.12:.18),.56,2.24);
        double reach=Math.sqrt(L1*L1+L2*L2+2*L1*L2*Math.cos(bend));
        double along=(L1*L1-L2*L2+reach*reach)/(2*reach);
        double bulge=Math.sqrt(Math.max(0,L1*L1-along*along));
        // The elbow pole is a visible bend, not an ambiguous axis. Physical
        // elbows point outward; spectral elbows sink below raised hands.
        // Since polar is clamped away from vertical the camera-independent
        // tangent basis never degenerates or flips at a pole. Rotate the
        // elbow plane analytically, preserving visible elbow direction.
        Vec3 tangent=aim.cross(new Vec3(0,1,0)).normalize(),upPlane=tangent.cross(aim).normalize();
        double poleAngle=primary?-.38+.42*j.twist():-1.09+.35*j.twist();
        Vec3 pole=tangent.scale(-side*Math.cos(poleAngle)).add(upPlane.scale(Math.sin(poleAngle))).normalize();
        Vec3 elbow=shoulder.add(aim.scale(along)).add(pole.scale(bulge)),wrist=shoulder.add(aim.scale(reach));
        double angle=Math.acos(Math.clamp(elbow.subtract(shoulder).normalize().dot(wrist.subtract(elbow).normalize()),-1,1));
        return new Solve(shoulder,elbow,wrist,aim,angle);
    }
    private static Quaternionf pointDown(Vec3 dir){return new Quaternionf().rotationTo(new Vector3f(0,-1,0),new Vector3f((float)dir.x,(float)dir.y,(float)dir.z));}
    private static Matrix4f link(Matrix4f torso,Vec3 pos,Vec3 direction,double width,double twist){
        Matrix4f m=new Matrix4f(torso).translate((float)pos.x,(float)pos.y,(float)pos.z).rotate(pointDown(direction));
        if(Math.abs(twist)>.001)m.rotateY((float)twist);
        return m.scale((float)width,1,(float)width);
    }
    static Matrices matrices(Matrix4f torso,int side,int tier,double sx,double sy,double sz,double width,BossCastChoreography.Joint j,double gait,double cycle,double age){
        Solve s=solve(side,tier,sx,sy,sz,j,gait,cycle);
        Vec3 u=s.elbow.subtract(s.shoulder).normalize(),l=s.wrist.subtract(s.elbow).normalize();
        Matrix4f shoulder=link(torso,s.shoulder,u,width,side*(j.twist()*.29+.06*Math.sin(age*.06+tier)));
        Matrix4f upper=new Matrix4f(shoulder).translate(0,-.57f,0);
        Matrix4f elbow=link(torso,s.elbow,l,width,side*j.twist()*.18);
        Matrix4f fore=new Matrix4f(elbow).translate(0,-.38f,0);
        // Wrist is an independent joint. Its pitch, roll, and pronation
        // are not inherited from a rigid lower-arm rotation alone.
        Matrix4f wrist=link(torso,s.wrist,l,width,side*(.30*j.twist()+.12*Math.sin(age*.11+tier)));
        wrist.rotateX((float)(j.wrist()+.12*Math.sin(age*.09+tier+side))).rotateZ((float)(side*(.23*j.fan()+.12*Math.sin(age*.08+tier))));
        return new Matrices(shoulder,upper,elbow,fore,wrist,s);
    }
}
