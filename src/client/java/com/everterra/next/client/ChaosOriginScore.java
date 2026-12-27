package com.everterra.next.client;
import com.everterra.next.boss.OlympusBossEntity;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.AABB;
/** Four original synchronized additive music stems; scoped to the active encounter. */
public final class ChaosOriginScore {
    private static final Stem[] TRACKS=new Stem[4];private static int phase,refresh;
    private static OlympusBossEntity active;
    private ChaosOriginScore(){}
    public static void register(){ClientTickEvents.END_CLIENT_TICK.register(ChaosOriginScore::tick);}
    private static void tick(Minecraft mc){
        if(mc.level==null||mc.player==null||mc.player.isSpectator()){clear(mc);return;}
        if(++refresh%10!=0&&active!=null&&active.isAlive())return;
        var pos=mc.player.position();OlympusBossEntity nearest=null;double dist=Double.POSITIVE_INFINITY;
        for(var b:mc.level.getEntitiesOfClass(OlympusBossEntity.class,new AABB(pos,pos).inflate(58),x->x.isAlive()&&x.isChaos())){double d=b.position().distanceToSqr(pos);if(d<dist){dist=d;nearest=b;}}
        if(nearest==null||dist>58*58){clear(mc);return;}
        if(nearest!=active){clear(mc);active=nearest;for(int j=0;j<4;j++){TRACKS[j]=new Stem(j);mc.getSoundManager().play(TRACKS[j]);}}
        phase=Math.clamp(nearest.phase(),1,4);mc.getMusicManager().stopPlaying();
        // Resource reload or user music setting change may invalidate instances; restart as a group.
        if(refresh%80==0&&TRACKS[0]!=null&&TRACKS[0].isStopped()){for(int j=0;j<4;j++){if(TRACKS[j]!=null)mc.getSoundManager().stop(TRACKS[j]);TRACKS[j]=new Stem(j);mc.getSoundManager().play(TRACKS[j]);}}
    }
    private static void clear(Minecraft mc){phase=0;active=null;for(int j=0;j<4;j++)if(TRACKS[j]!=null){mc.getSoundManager().stop(TRACKS[j]);TRACKS[j]=null;}}
    private static final class Stem extends AbstractTickableSoundInstance{
        final int layer;Stem(int layer){super(SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath("everterra_next","chaos.origin.music."+layer)),SoundSource.MUSIC,RandomSource.create());this.layer=layer;looping=true;delay=0;relative=true;attenuation=SoundInstance.Attenuation.NONE;volume=.001f;pitch=1;}
        @Override public boolean canStartSilent(){return true;}
        @Override public void tick(){if(active==null||phase==0){stop();return;}float[] gains={.44f,.28f,.31f,.34f};float goal=phase>layer?gains[layer]:.001f;volume+=Math.clamp(goal-volume,-.022f,.022f);}
    }
}
