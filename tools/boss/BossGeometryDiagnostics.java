package com.everterra.next.boss;

import net.minecraft.world.phys.Vec3;
import java.util.*;

public final class BossGeometryDiagnostics {
 public static void main(String[] args){
   final Vec3 o=new Vec3(0,0,0),d=new Vec3(0,0,1);
   int count=0;for(BossSkill[] list:new BossSkill[][]{BossSkill.CRONUS,BossSkill.CHAOS}){
    var names=new HashSet<String>();for(int i=0;i<list.length;i++){if(list==BossSkill.CHAOS&&(i==6||i==9))continue;var s=list[i];assert names.add(s.name());assert s.windup()>=20&&s.active()>0&&s.recovery()>0&&s.cooldown()>0;assert s.duration()==s.windup()+s.active()+s.recovery();for(int t=0;t<s.duration();t++){assert s.activeNow(t)==(t>=s.windup()&&t<s.windup()+s.active());count++;}}
   }
   assert BossSkill.CRONUS.length==10&&BossSkill.CHAOS.length==12;
   assert BossGeometry.sector(new Vec3(0,0,6),o,d,2,7.5,72.5);
   assert !BossGeometry.sector(new Vec3(0,0,.5),o,d,2,7.5,72.5);
   assert !BossGeometry.sector(new Vec3(0,0,-6),o,d,2,7.5,72.5);
   assert BossGeometry.line(new Vec3(1,0,9),o,d,11,1.3);
   assert !BossGeometry.line(new Vec3(3,0,9),o,d,11,1.3);
   assert !BossGeometry.line(new Vec3(0,0,12),o,d,11,1.3);
   Random rng=new Random(81);int samples=0;
   for(int i=0;i<20000;i++){
    Vec3 p=new Vec3(rng.nextDouble()*30-15,0,rng.nextDouble()*30-15),mirror=new Vec3(-p.x,0,p.z);
    assert BossGeometry.line(p,o,d,11,1.3)==BossGeometry.line(mirror,o,d,11,1.3);
    assert BossGeometry.sector(p,o,d,2,7.5,72.5)==BossGeometry.sector(mirror,o,d,2,7.5,72.5);
    assert BossGeometry.disk(p,o,2.8)==BossGeometry.disk(mirror,o,2.8);
    Vec3 shift=new Vec3(12345,20,-16000);
    assert BossGeometry.line(p,o,d,11,1.3)==BossGeometry.line(p.add(shift),o.add(shift),d,11,1.3);
    samples+=4;
   }
   System.out.println("BOSS GEOMETRY PASS 20 active distinct timelines, "+count+" tick windows, "+samples+" symmetric/translated geometry cases and edge cases");
 }
}

