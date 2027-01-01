package com.everterra.next.c9.mixin;
import com.everterra.next.c9.*;
import com.everterra.next.worldgen.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import java.util.*;
/** Only disable original surface placements in fresh nine-heavens worlds. */
@Mixin({OlympusTemples.class,PenglaiStructureWorld.class,MythicFrontierWorld.class})
abstract class C9SurfaceRelocation {
 @Inject(method="place",at=@At("HEAD"),cancellable=true)
 private static void c9$place(WorldGenRegion region,CallbackInfoReturnable<Boolean> cb){
   var w=C9World.of(region.getLevel());if(w!=null&&w.mythic.enabled)cb.setReturnValue(false);
 }
}
@Mixin(PenglaiDiscoveryWorld.class)
abstract class C9SurfaceDiscovery {
 @Inject(method="place",at=@At("HEAD"),cancellable=true)
 private static void c9$place(WorldGenRegion region,PenglaiRegion model,CallbackInfoReturnable<Boolean> cb){
   var w=C9World.of(region.getLevel());if(w!=null&&w.mythic.enabled)cb.setReturnValue(false);
 }
}
@Mixin(PenglaiStructureWorld.class)
abstract class C9PenglaiLocate {
 @Inject(method="nearest",at=@At("HEAD"),cancellable=true)
 private static void c9$nearest(ServerLevel l,BlockPos origin,int kind,int radius,CallbackInfoReturnable<PenglaiRegion.Sanctuary> cb){
   var w=C9World.of(l);if(w==null||!w.mythic.enabled)return;
   var s=w.mythic.sites.stream().filter(q->q.family()==1&&(kind<0||q.kind()==kind))
      .filter(q->w.mythic.worldPos(q).distToCenterSqr(origin.getX()+.5,origin.getY()+.5,origin.getZ()+.5)<=((double)radius*radius))
      .min(Comparator.comparingDouble(q->w.mythic.worldPos(q).distToCenterSqr(origin.getX()+.5,origin.getY()+.5,origin.getZ()+.5))).orElse(null);
   if(s==null){cb.setReturnValue(null);return;}var p=w.mythic.worldPos(s);
   cb.setReturnValue(new PenglaiRegion.Sanctuary(p.getX(),p.getY(),p.getZ(),s.kind(),0,s.rx()));
 }
}

@Mixin(OlympusTemples.class)
abstract class C9OlympusLocate {
 @Inject(method="nearest",at=@At("HEAD"),cancellable=true)
 private static void c9$nearest(ServerLevel l,BlockPos origin,int kind,int radius,CallbackInfoReturnable<OlympusRegion.Site> cb){
   var w=C9World.of(l);if(w==null||!w.mythic.enabled)return;
   var site=w.mythic.sites.stream().filter(q->(q.family()==0||q.family()==3)&&(kind<0||q.kind()==kind))
      .filter(q->w.mythic.worldPos(q).distToCenterSqr(origin.getX()+.5,origin.getY()+.5,origin.getZ()+.5)<=((double)radius*radius))
      .min(Comparator.comparingDouble(q->w.mythic.worldPos(q).distToCenterSqr(origin.getX()+.5,origin.getY()+.5,origin.getZ()+.5))).orElse(null);
   cb.setReturnValue(site==null?null:w.mythic.temple(site.name()));
 }
}
@Mixin(PenglaiDiscoveryWorld.class)
abstract class C9DiscoveryLocate {
 @Inject(method="nearest",at=@At("HEAD"),cancellable=true)
 private static void c9$nearest(ServerLevel l,BlockPos origin,int kind,int radius,CallbackInfoReturnable<PenglaiRegion.Discovery> cb){
   var w=C9World.of(l);if(w==null||!w.mythic.enabled)return;
   var site=w.mythic.sites.stream().filter(q->q.family()==5&&(kind<0||q.kind()==kind))
      .filter(q->w.mythic.worldPos(q).distToCenterSqr(origin.getX()+.5,origin.getY()+.5,origin.getZ()+.5)<=((double)radius*radius))
      .min(Comparator.comparingDouble(q->w.mythic.worldPos(q).distToCenterSqr(origin.getX()+.5,origin.getY()+.5,origin.getZ()+.5))).orElse(null);
   if(site==null){cb.setReturnValue(null);return;}var p=w.mythic.worldPos(site);
   cb.setReturnValue(new PenglaiRegion.Discovery(p.getX(),p.getY(),p.getZ(),site.variant(),site.kind(),0,site.rx()));
 }
 @Inject(method="floor",at=@At("HEAD"),cancellable=true)
 private static void c9$floor(ServerLevel l,PenglaiRegion.Discovery d,CallbackInfoReturnable<Integer> cb){
    var w=C9World.of(l);if(w!=null&&w.mythic.enabled)cb.setReturnValue(d.y());
 }
}
@Mixin(MythicFrontierWorld.class)
abstract class C9FrontierLocate {
 @Inject(method="nearest",at=@At("HEAD"),cancellable=true)
 private static void c9$nearest(ServerLevel l,BlockPos origin,MythicFrontier.Zone zone,CallbackInfoReturnable<MythicFrontierWorld.Site> cb){
    var w=C9World.of(l);if(w==null||!w.mythic.enabled)return;
    var site=w.mythic.named(MythicFrontierWorld.structureId(zone));
    if(site==null){cb.setReturnValue(null);return;}var p=w.mythic.worldPos(site);
    cb.setReturnValue(new MythicFrontierWorld.Site(zone,p.getX(),p.getY(),p.getZ(),site.rx()));
 }
}
