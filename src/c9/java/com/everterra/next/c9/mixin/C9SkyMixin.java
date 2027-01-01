package com.everterra.next.c9.mixin;

import com.everterra.next.client.C9Horizon;
import com.everterra.next.client.C9SkyStyle;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Final;
import java.util.function.Supplier;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import net.minecraft.world.level.MoonPhase;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Different celestial silhouettes within the native sky pass, not a second sky renderer. */
@Mixin(SkyRenderer.class)
abstract class C9SkyMixin {
    @Unique private boolean c9$primordial;
    @Shadow private void renderSun(RenderPass pass,float alpha,PoseStack pose){throw new AssertionError();}
    @Shadow private void renderMoon(RenderPass pass,MoonPhase phase,float alpha,PoseStack pose){throw new AssertionError();}
    @Shadow private void renderStars(RenderPass pass,float alpha,PoseStack pose){throw new AssertionError();}
    @Shadow @Final private TextureAtlas celestialsAtlas;
    @Shadow @Final private RenderSystem.AutoStorageIndexBuffer quadIndices;
    @Shadow private static GpuBuffer buildCelestialQuad(String label,TextureAtlasSprite sprite){throw new AssertionError();}
    @Shadow private Matrix4f applyCelestialBodyTransform(PoseStack pose,float height,float size){throw new AssertionError();}
    @Shadow private void drawCelestialBody(Supplier<String> label,RenderPass pass,GpuBufferSlice transform,GpuBuffer indices,GpuBuffer vertices,int first){throw new AssertionError();}
    @Unique private final GpuBuffer[] c9$artBuffers=new GpuBuffer[21];
    @Unique private final TextureAtlasSprite[] c9$artSprites=new TextureAtlasSprite[21];
    @Unique private int c9$lastArt=-1;
    @Unique private double c9$skyClock;
    @Unique private long c9$taixuLast=-1;
    @Unique private boolean c9$art(RenderPass pass,PoseStack pose,int id,boolean atmosphere,float alpha) {
        int slot=id+(atmosphere?10:0);
        var key=Identifier.parse("everterra_c9:c9_"+(atmosphere?"atmos_":"body_")+id);
        return c9$artTexture(pass,pose,slot,key,alpha);
    }
    @Unique private boolean c9$artTexture(RenderPass pass,PoseStack pose,int slot,Identifier key,float alpha){
        var sprite=celestialsAtlas.getSprite(key);
        if(!sprite.contents().name().equals(key))return false;
        if(c9$artBuffers[slot]==null||c9$artSprites[slot]!=sprite){
            if(c9$artBuffers[slot]!=null&&!c9$artBuffers[slot].isClosed())c9$artBuffers[slot].close();
            c9$artBuffers[slot]=buildCelestialQuad("C9 sky art "+slot,sprite);c9$artSprites[slot]=sprite;
        }
        var matrix=applyCelestialBodyTransform(pose,100f,30f);
        var data=RenderSystem.getDynamicUniforms().writeTransform(matrix,new Vector4f(1,1,1,alpha));
        drawCelestialBody(()->"C9 sky art",pass,data,quadIndices.getBuffer(6),c9$artBuffers[slot],0);
        return true;
    }
    @Inject(method="close",at=@At("HEAD"))
    private void c9$closeArt(CallbackInfo ci){
        for(int i=0;i<c9$artBuffers.length;i++){if(c9$artBuffers[i]!=null&&!c9$artBuffers[i].isClosed())c9$artBuffers[i].close();c9$artBuffers[i]=null;c9$artSprites[i]=null;}
    }
    @Unique private static final MoonPhase[] c9$moonPhases=MoonPhase.values();
    @Unique private int c9$lastSky=-1;
    @Unique private int c9$lastCelestial=-1;
    @Unique private int c9$realm=-1;
    @Unique private int c9$celestialTint=0xffffff;
    @Unique private boolean c9$tintCelestial;
    @Inject(method="extractRenderState",at=@At("RETURN"))
    private void c9$realmSky(ClientLevel level,float partial,Camera camera,SkyRenderState state,CallbackInfo ci){
        c9$realm=-1;
        c9$primordial=C9Horizon.chaosAt(level,camera.position());
        if(c9$primordial){state.skyColor=new Vector3f(.014f,.008f,.035f);state.starBrightness=1;state.rainBrightness=1;state.starAngle=(level.getGameTime()%240000+partial)/240000f*6.283185f;state.sunriseAndSunsetColor=new Vector4f(0,0,0,0);return;}
        int id=C9Horizon.realmFor(level,camera.position());
        if(id<0||state.skyColor==null){c9$lastSky=-1;c9$lastCelestial=-1;return;}
        var local=C9Horizon.cycle(level,id);
        if(local==null)return;
        c9$realm=id;
        c9$skyClock=(level.getGameTime()%240000)+partial;
        var style=C9SkyStyle.of(id);
        int tint=style.sky();
        state.skyColor=new Vector3f(state.skyColor).lerp(new Vector3f(((tint>>16)&255)/255f,((tint>>8)&255)/255f,(tint&255)/255f),style.blend())
            .mul((style.skyFloor()+style.skyDayGain()*local.daylight())*(1-.19f*local.intensity()));
        state.sunAngle=local.angle();
        state.moonAngle=state.sunAngle+(float)Math.PI;
        state.starAngle=state.sunAngle;
        state.starBrightness=C9SkyStyle.stars(local.daylight(),local.intensity(),style);
        state.rainBrightness=1-.38f*local.intensity();
        float horizon=1-Math.abs(local.daylight()*2-1);
        int sunset=style.sunset();
        state.sunriseAndSunsetColor=new Vector4f(((sunset>>16)&255)/255f,((sunset>>8)&255)/255f,(sunset&255)/255f,
            style.glow()*horizon*horizon);
        if(Boolean.getBoolean("c9.auditLighting")&&c9$lastSky!=id){
            c9$lastSky=id;
            System.out.println("C9 SKY PASS realm="+id+" solar="+local.solarTick()+" strength="+local.intensity()+" angle="+state.sunAngle+
                " style="+style.name()+" bodies="+style.bodies().length);
        }
    }
    /**
     * Vanilla's native sky buffers/shader are reused, with no extra render targets.
     * At most three body draw calls (or two overlapped for a pixel halo) + one star pass.
     * Outside the active C9 stratum the original method executes untouched.
     */
    @Inject(method="renderSunMoonAndStars",at=@At("HEAD"),cancellable=true)
    private void c9$celestials(RenderPass pass,PoseStack pose,float sunAngle,float moonAngle,float starAngle,
                               MoonPhase phase,float brightness,float stars,CallbackInfo ci){
        if(c9$primordial){pose.pushPose();try{pose.rotateDegrees(Axis.YP,starAngle*57.29578f);pose.rotateDegrees(Axis.XP,26);renderStars(pass,.96f,pose);}finally{pose.popPose();}ci.cancel();return;}
        if(c9$realm<0)return;
        var style=C9SkyStyle.of(c9$realm);
        c9$tintCelestial=true;
        boolean atmosphereDrawn=false,bodyDrawn=false;
        try {
            if(c9$realm==3){
                // Deep sky drifts independently of time-of-day and the foreground fissures.
                double t=c9$skyClock;
                pose.pushPose();
                try {
                    pose.rotateDegrees(Axis.YP,style.starAzimuth()+starAngle*1.1f+(float)(7*Math.sin(t*.0027)));
                    pose.rotateDegrees(Axis.XP,8+(float)(3*Math.sin(t*.0031)));
                    pose.rotateDegrees(Axis.YP,style.starTilt()-14+(float)(5*Math.sin(t*.0014)));
                    pose.scale(4.6f,1f,3.65f);
                    boolean dust=c9$artTexture(pass,pose,20,Identifier.parse("everterra_c9:c9_taixu_dust"),.73f);
                    if(Boolean.getBoolean("c9.auditLighting")&&dust&&(long)t/48!=c9$taixuLast){
                        c9$taixuLast=(long)t/48;
                        System.out.println("C9 TAIXU MOTION PASS tick="+(long)t+" drift="+Math.sin(t*.0027));
                    }
                }finally{pose.popPose();}
            }
            pose.pushPose();
            try{
                float dx=c9$realm==3?(float)(8*Math.sin(c9$skyClock*.008)):0;
                pose.rotateDegrees(Axis.YP,style.starAzimuth()+starAngle*1.1f+dx);
                pose.rotateDegrees(Axis.XP,12+2*(c9$realm%3)+(c9$realm==3?(float)(4*Math.sin(c9$skyClock*.0103)):0));
                pose.rotateDegrees(Axis.YP,style.starTilt());
                if(c9$realm==3){
                    pose.rotateDegrees(Axis.YP,(float)(5*Math.sin(c9$skyClock*.0067)));
                    float breath=(float)(1+.035*Math.sin(c9$skyClock*.023));
                    pose.scale(3.65f*breath,1f,2.85f*breath);
                }else pose.scale(3.65f,1f,2.85f);
                atmosphereDrawn=c9$art(pass,pose,c9$realm,true,Math.max(.42f,brightness)*.93f);
            }finally{pose.popPose();}
            int bodyIndex=0;
            for(var body:style.bodies()){
                boolean primary=bodyIndex++==0;
                c9$celestialTint=body.tint();
                pose.pushPose();
                try {
                    pose.rotateDegrees(Axis.YP,-90f+body.azimuth());
                    pose.rotate(Axis.XP,C9SkyStyle.angle(body,sunAngle,moonAngle));
                    pose.rotateDegrees(Axis.YP,body.roll());
                    pose.scale(body.size(),1f,body.size());
                    float alpha=brightness*body.opacity();
                    if(primary){
                        pose.scale(c9$realm==2?1.22f:1.70f,1f,c9$realm==2?1.22f:1.70f);
                        bodyDrawn=c9$art(pass,pose,c9$realm,false,alpha);
                    }
                    if(!primary||!bodyDrawn){
                        if(body.moon())renderMoon(pass,body.phase()<0?phase:c9$moonPhases[body.phase()],alpha,pose);
                        else renderSun(pass,alpha,pose);
                    }
                } finally { pose.popPose(); }
            }
            if(stars>.001f){
                c9$celestialTint=style.starTint();
                pose.pushPose();
                try {
                    pose.rotateDegrees(Axis.YP,-90f+style.starAzimuth());
                    pose.rotate(Axis.XP,starAngle);
                    pose.rotateDegrees(Axis.ZP,style.starTilt());
                    renderStars(pass,stars,pose);
                } finally { pose.popPose(); }
            }
        } finally {
            c9$tintCelestial=false;
            c9$celestialTint=0xffffff;
        }
        if(Boolean.getBoolean("c9.auditLighting")&&c9$lastArt!=c9$realm){
            c9$lastArt=c9$realm;
            System.out.println("C9 SKY ART "+(bodyDrawn&&atmosphereDrawn?"PASS":"MISSING")+" realm="+c9$realm+" body="+bodyDrawn+" atmosphere="+atmosphereDrawn);
        }
        if(Boolean.getBoolean("c9.auditLighting")&&c9$lastCelestial!=c9$realm) {
            c9$lastCelestial=c9$realm;
            System.out.println("C9 CELESTIAL PASS realm="+c9$realm+" style="+style.name()+" bodies="+style.bodies().length+
                " nativeStars="+(stars>.001f));
        }
        ci.cancel();
    }
    @ModifyArg(method={"renderSun","renderMoon","renderStars"},
        at=@At(value="INVOKE",target="Lnet/minecraft/client/renderer/DynamicGpuData;writeTransform(Lorg/joml/Matrix4f;Lorg/joml/Vector4f;)Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice;"), index=1)
    private Vector4f c9$colorCelestial(Vector4f original){
        if(!c9$tintCelestial)return original;
        int tint=c9$celestialTint;
        return original.set(original.x*((tint>>16)&255)/255f,original.y*((tint>>8)&255)/255f,
            original.z*(tint&255)/255f,original.w);
    }
}

