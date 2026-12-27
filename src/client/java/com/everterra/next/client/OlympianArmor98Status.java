package com.everterra.next.client;
import com.everterra.next.mining.OlympianArmor98System;
import com.everterra.next.mining.OlympianArmor96;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import java.util.*;

public final class OlympianArmor98Status {
    private record State(OlympianArmor98System.Status p,long tick){}
    private static final Map<Integer,State> records=new HashMap<>();
    private static ClientLevel world;
    private OlympianArmor98Status(){}
    private static void touch(ClientLevel l){if(world!=l){world=l;records.clear();}}
    public static int resource(int id,int index){var s=records.get(id);if(s==null)return 0;return switch(index){case 0->s.p.athena();case 1->s.p.ares();case 2->s.p.heat();case 3->s.p.momentum();default->0;};}
    public static boolean ascended(int id){var s=records.get(id);return s!=null&&s.p.ascended();}
    public static boolean skywalking(int id){var s=records.get(id);return s!=null&&s.p.skywalking();}
    public static void register(){
        ClientPlayNetworking.registerGlobalReceiver(OlympianArmor98System.Status.TYPE,(p,ctx)->{var l=ctx.client().level;if(l==null||!p.valid())return;touch(l);OlympianArmor98Vfx.touch(l);var prev=records.get(p.entity());if(prev!=null){if(p.athena()>prev.p.athena())OlympianArmor98Vfx.changed(p.entity(),0,l.getGameTime());if(p.ares()>prev.p.ares())OlympianArmor98Vfx.changed(p.entity(),1,l.getGameTime());if(p.heat()>prev.p.heat())OlympianArmor98Vfx.changed(p.entity(),2,l.getGameTime());if(p.momentum()>prev.p.momentum())OlympianArmor98Vfx.changed(p.entity(),3,l.getGameTime());}if(records.size()>=128&&!records.containsKey(p.entity()))records.entrySet().stream().min(Comparator.comparingLong(e->e.getValue().tick)).ifPresent(e->records.remove(e.getKey()));records.put(p.entity(),new State(p,l.getGameTime()));});
        OlympianArmor98Vfx.register();OlympianSkywalkClient.register();
        ClientTickEvents.END_CLIENT_TICK.register(mc->{touch(mc.level);if(world!=null)records.values().removeIf(s->world.getGameTime()-s.tick>25);});
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("everterra_next","armor98_hud"),(g,dt)->{
            var mc=Minecraft.getInstance();if(mc.level==null||mc.player==null||mc.gui.hud.isHidden()||mc.gui.screen()!=null||mc.player.isSpectator())return;
            var p=mc.player;int id=p.getId(),y=7;
            var pose=g.pose();pose.pushMatrix();
            try{
                pose.translate(g.guiWidth()-6,7);pose.scale(.75f,.75f);
                String[] labels={"Adaptation "+resource(id,0)+"/5","War Fury "+resource(id,1)+"/10","Forge Heat "+resource(id,2)+"/5","Momentum "+resource(id,3)+"/100"};
                int[] colors={0xff95bdff,0xffff7d85,0xffffba65,0xffaff4ff};
                boolean[] worn={p.getItemBySlot(EquipmentSlot.HEAD).is(OlympianArmor96.OWLCREST_HELM),p.getItemBySlot(EquipmentSlot.CHEST).is(OlympianArmor96.WARBORN_PLATE),p.getItemBySlot(EquipmentSlot.LEGS).is(OlympianArmor96.DIVINE_FORGED_GREAVES),p.getItemBySlot(EquipmentSlot.FEET).is(OlympianArmor96.TALARIA)};
                int bits=0;for(int i=0;i<4;i++)if(worn[i]){g.text(mc.font,labels[i],-mc.font.width(labels[i]),y,colors[i],true);y+=11;bits++;}
                if(worn[3]&&p.getAbilities().flying){String sky="Skywalk";g.text(mc.font,sky,-mc.font.width(sky),y,0xffd7f8ff,true);y+=11;}
                if(bits==4&&ascended(id)){String label="Olympian Ascension";g.text(mc.font,label,-mc.font.width(label),y,0xffffdf8b,true);}
            }finally{pose.popMatrix();}
        });
    }
}