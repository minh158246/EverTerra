package com.everterra.next.client;

import com.everterra.next.mining.Artemis98Skills;
import com.everterra.next.mining.Moonhunter96;
import com.mojang.serialization.MapCodec;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.properties.numeric.RangeSelectItemModelProperty;
import net.minecraft.client.renderer.item.properties.numeric.RangeSelectItemModelProperties;
import net.minecraft.client.renderer.item.properties.numeric.UseDuration;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import java.util.*;

public final class Artemis98Client {
    private record State(Artemis98Skills.Meter msg,long tick){}
    private static final Map<Integer,State> states=new HashMap<>();
    private static ClientLevel world;
    private Artemis98Client(){}
    private static void touch(ClientLevel l){if(world!=l){world=l;states.clear();}}
    public static int focus(int id){var s=states.get(id);return s==null?0:s.msg.focus();}
    public static double drawFactor(int id){var s=states.get(id);return s==null?1:s.msg.draw();}
    public static void register(){
        Artemis100PursuitVisual.register();Artemis110LunarVisual.register();Artemis112SyzygyVisual.register();
        RangeSelectItemModelProperties.ID_MAPPER.put(Identifier.fromNamespaceAndPath("everterra_next","artemis_draw"),DrawProperty.CODEC);
        RangeSelectItemModelProperties.ID_MAPPER.put(Identifier.fromNamespaceAndPath("everterra_next","artemis_focus"),FocusProperty.CODEC);
        ClientPlayNetworking.registerGlobalReceiver(Artemis98Skills.Meter.TYPE,(p,ctx)->{
            var l=ctx.client().level;if(l==null||!p.valid())return;touch(l);
            if(states.size()>=128&&!states.containsKey(p.entity()))states.entrySet().stream().min(Comparator.comparingLong(e->e.getValue().tick)).ifPresent(e->states.remove(e.getKey()));
            states.put(p.entity(),new State(p,l.getGameTime()));
        });
        ClientTickEvents.END_CLIENT_TICK.register(mc->{touch(mc.level);if(world!=null)states.values().removeIf(s->world.getGameTime()-s.tick>45);});
    }
    public static double progress(LivingEntity p,ItemStack stack,float partial){
        double normal=p.isUsingItem()&&p.getUseItem().is(Moonhunter96.BOW)?Math.clamp(p.getTicksUsingItem(partial)*drawFactor(p.getId())/20.,0,1):0;
        double z=Artemis98CrescentHuntVisual.chargeProgress(p.getId(),partial);
        double r=Artemis102MoonInvocationPose.drawProgress(p.getId(),partial);
        return Math.max(Artemis112SyzygyVisual.draw(p.getId(),partial),Math.max(Artemis110LunarVisual.draw(p.getId(),partial),Math.max(Artemis100PursuitVisual.chargeProgress(p.getId(),partial),Math.max(normal,Math.max(z,r)))));
    }
    public record DrawProperty() implements RangeSelectItemModelProperty{
        public static final MapCodec<DrawProperty> CODEC=MapCodec.unit(new DrawProperty());
        public float get(ItemStack stack,ClientLevel l,ItemOwner owner,int seed){
            LivingEntity p=owner==null?null:owner.asLivingEntity();
            if(p==null)return 0;
            float partial=Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
            float q=(float)progress(p,stack,partial);
            Moonhunter98Visual.noteHeldDrawModel(q);
            return q;
        }
        public MapCodec<DrawProperty> type(){return CODEC;}
    }
    public record FocusProperty() implements RangeSelectItemModelProperty{
        public static final MapCodec<FocusProperty> CODEC=MapCodec.unit(new FocusProperty());
        public float get(ItemStack stack,ClientLevel l,ItemOwner owner,int seed){LivingEntity p=owner==null?null:owner.asLivingEntity();return p==null?0:focus(p.getId());}
        public MapCodec<FocusProperty> type(){return CODEC;}
    }
    public static void input(int mode){if(mode>=0&&ClientPlayNetworking.canSend(Artemis98Skills.Input.TYPE))ClientPlayNetworking.send(new Artemis98Skills.Input(mode));}
    public static void hud(GuiGraphicsExtractor g,Minecraft mc,String z,String x,String r){
        var s=states.get(mc.player.getId());int focus=s==null?0:s.msg.focus();StringBuilder phase=new StringBuilder();
        for(int i=0;i<5;i++)phase.append(i<focus?"● ":"○ ");
        int cx=g.guiWidth()/2,yy=g.guiHeight()-49;String focusText=phase+"  Lunar Focus "+focus+"/5";
        g.text(mc.font,focusText,cx-mc.font.width(focusText)/2,yy,0xffb8e8ff,true);
        long elapsed=s==null?0:Math.max(0,world.getGameTime()-s.tick);
        int[] cd=s==null?new int[3]:new int[]{s.msg.z(),s.msg.x(),s.msg.r()};
        String[] labels={z+" Crescent Hunt",x+" Lunar Pursuit",r+" Moonfall"};
        int top=g.guiHeight()-73;
        for(int i=0;i<3;i++){int rem=Math.max(0,cd[i]-(int)elapsed);g.text(mc.font,labels[i]+(rem>0?" "+((rem+19)/20)+"s":""),6,top+i*(mc.font.lineHeight+1),rem>0?0xff9eacc2:0xffc7eaff,true);}
        if(mc.player.isUsingItem()&&mc.player.getUseItem().is(Moonhunter96.BOW)){
            int t=mc.player.getTicksUsingItem();int threshold=(int)Math.ceil(20/drawFactor(mc.player.getId()));int window=s==null?5:s.msg.window();
            if(t>=threshold&&t<threshold+window){String ready="Perfect Release";g.text(mc.font,ready,cx-mc.font.width(ready)/2,yy-12,0xffffffff,true);}
        }
    }
}
