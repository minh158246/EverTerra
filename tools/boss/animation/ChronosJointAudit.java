package com.everterra.next.client;
import com.everterra.next.boss.ChronosLaw;import org.joml.Matrix4f;import java.security.MessageDigest;import java.nio.ByteBuffer;import java.util.HexFormat;
public class ChronosJointAudit {
 static final String[] N={"pelvis","spine","thorax","neck","head","upper_arm_R","forearm_R","hand_R","upper_arm_L","forearm_L","hand_L","thigh_R","shin_R","foot_R","thigh_L","shin_L","foot_L"};
 static Matrix4f[] pose(int skill,double t,int end,int warn){var f=CastChoreographyAudit.frame(false,1,skill,t,end,warn,end-warn);return ChronosBossModel.rig(f,OlympusBossModels.sampleArms(f),OlympusBossModels.sampleBody(f)).world();}
 public static void main(String[] a)throws Exception {var bone=ChronosBossModel.class.getDeclaredMethod("bone",String.class);bone.setAccessible(true);int[] ids=new int[N.length];for(int j=0;j<N.length;j++)ids[j]=(int)bone.invoke(null,N[j]);
  var hash=MessageDigest.getInstance("SHA-256");for(double t=0;t<100;t+=.25){for(var m:pose(0,t,100,30)){float[] v=m.get(new float[16]);for(float x:v){if(!Float.isFinite(x))throw new IllegalStateException("nonfinite");hash.update(ByteBuffer.allocate(4).putInt(Float.floatToIntBits(x)).array());}}}String locked=HexFormat.of().formatHex(hash.digest());if(!locked.equals("52f9f5ece0db8e4c9a51f4a6f841a46bda23ceecca2fd9e378e36d98826d5630"))throw new IllegalStateException("locked collapse changed");System.out.println("LOCKED COLLAPSE SHA "+locked);
  for(int skill=1;skill<=9;skill++){int end=ChronosLaw.end(skill),warn=Math.max(10,ChronosLaw.impacts(skill)[0]-15);var last=pose(skill,0,end,warn);double[] travel=new double[ids.length];double max=0;String maxBone="";double maxTick=0;
   for(double t=.25;t<=end;t+=.25){var now=pose(skill,t,end,warn);for(int j=0;j<ids.length;j++){float[] v=now[ids[j]].get(new float[16]),p=last[ids[j]].get(new float[16]);double delta=0;for(int k=0;k<16;k++){if(!Float.isFinite(v[k]))throw new IllegalStateException("nonfinite "+skill);delta=Math.max(delta,Math.abs(v[k]-p[k]));}travel[j]+=delta;if(delta>max){max=delta;maxBone=N[j];maxTick=t;}}last=now;}
   double min=java.util.Arrays.stream(travel).min().orElseThrow();if(min<.05||max>.90)throw new IllegalStateException("joint movement "+skill+" min="+min+" step="+max);System.out.printf("CHRONOS JOINT PASS %02d 17 moving joint matrices minTravel %.3f maxQuarterStep %.3f%n",skill,min,max);System.out.println(" peak "+maxBone+" at "+maxTick);
  }
 }
}
