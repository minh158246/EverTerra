package everterra.alpha.mixin;
import everterra.alpha.AlphaClientTest;

import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** QA-only true external third-person camera. Never changes player position,
 * input, view yaw/pitch, server targeting, time, or any actor. */
@Mixin(value=Camera.class,remap=false)
public abstract class ArenaReviewCamera {
 @Shadow(remap=false) protected abstract void setPosition(Vec3 p);
 @Shadow(remap=false) protected abstract void setRotation(float yaw,float pitch);
 @Unique private Vec3 p127Camera;
 @Unique private Vec3 p127Look;
 @Unique private int p127Last=-1;
 @Inject(method="alignWithEntity",at=@At("TAIL"),remap=false)
 private void p127SideCamera(float partial,CallbackInfo ci){
  Minecraft mc=Minecraft.getInstance();int id=AlphaClientTest.activeBoss;
  if(AlphaClientTest.proofCamera!=null&&AlphaClientTest.proofFocus!=null){Vec3 a=AlphaClientTest.proofCamera,b=AlphaClientTest.proofFocus.subtract(a);setPosition(a);setRotation((float)-Math.toDegrees(Math.atan2(b.x,b.z)),(float)-Math.toDegrees(Math.atan2(b.y,b.horizontalDistance())));return;}
  if(mc.player==null||mc.level==null||id<0||mc.getCameraEntity()!=mc.player||mc.options.getCameraType()!=CameraType.THIRD_PERSON_BACK){p127Camera=null;p127Look=null;p127Last=-1;return;}
  var b=AlphaClientTest.boss(mc,id);if(b==null||!b.isAlive())return;
  Vec3 actor=mc.player.position(),boss=b.position(),diff=actor.subtract(boss),axis=new Vec3(diff.x,0,diff.z);double distance=axis.horizontalDistance();
  if(distance<.08)axis=new Vec3(0,0,1);else axis=axis.scale(1/distance);Vec3 side=new Vec3(-axis.z,0,axis.x);
  // Camera looks from the side, keeping the boss and player on separate
  // horizontal parts of frame rather than player body blocking the boss.
  int kind=b.getKind().ordinal(),attack=b.attackIndex();
  // Higher oblique shot for Hades' portals and Poseidon's travelling flood; retain a
  // close enough side view to show the entire boss rig and its opponent.
  boolean large=(kind==2&&(attack==2||attack==4))||(kind==1&&(attack==1||attack==4));
  double extra=large?3.5:0;
  Vec3 look=boss.lerp(actor,.29).add(0,large?1.85:1.45,0),want=look.add(side.scale(Math.clamp(4.8+distance*.30,6.4,13.2)+extra)).add(axis.scale(2.1)).add(0,Math.clamp(2.5+distance*.15,3.0,6.7)+(large?4.2:0),0);
  var hit=mc.level.clip(new ClipContext(look,want,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,mc.player));if(hit.getType()==HitResult.Type.BLOCK)want=look.lerp(hit.getLocation(),.96);
  if(p127Camera==null||p127Last!=id||p127Camera.distanceTo(want)>22){p127Camera=want;p127Look=look;}else{boolean dash=b.movementMode()==4||b.movementMode()==6;p127Camera=p127Camera.lerp(want,dash?.065:.13);p127Look=p127Look.lerp(look,dash?.13:.20);}p127Last=id;
  Vec3 d=p127Look.subtract(p127Camera);setPosition(p127Camera);setRotation((float)-Math.toDegrees(Math.atan2(d.x,d.z)),(float)-Math.toDegrees(Math.atan2(d.y,d.horizontalDistance())));
 }
}
