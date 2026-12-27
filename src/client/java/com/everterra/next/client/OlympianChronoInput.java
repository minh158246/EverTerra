package com.everterra.next.client;

import com.everterra.next.mining.OlympianChronoParadox;
import com.everterra.next.mining.OlympianExtraTechniques;
import com.everterra.next.mining.OlympianWeapons;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

/** Five rebindable skill slots. Existing mouse controls remain available. */
public final class OlympianChronoInput {
    private static KeyMapping primaryKey,alternateKey,paradoxKey,secondaryKey,ultimateKey,pageKey;private static int page,lastKind=-1,charge,activeMode=-1,activeRemaining;private static int[] cds=new int[0];private static long received;
    private OlympianChronoInput(){}
    private static KeyMapping bind(String id,int key,KeyMapping.Category category){
        return KeyMappingHelper.registerKeyMapping(new KeyMapping("key.everterra_next."+id,InputConstants.Type.KEYBOARD,key,category));
    }
    private static boolean consume(KeyMapping key){boolean pressed=false;while(key.consumeClick())pressed=true;return pressed;}
    public static void register(){
        var category=KeyMapping.Category.register(Identifier.fromNamespaceAndPath("everterra_next","divine_skills"));
        primaryKey=bind("divine_primary",InputConstants.KEY_V,category);
        alternateKey=bind("divine_alternate",InputConstants.KEY_B,category);
        paradoxKey=bind("temporal_paradox",InputConstants.KEY_R,category);
        secondaryKey=bind("divine_secondary",InputConstants.KEY_Z,category);
        ultimateKey=bind("divine_ultimate",InputConstants.KEY_X,category);pageKey=bind("divine_page",InputConstants.KEY_G,category);ClientPlayNetworking.registerGlobalReceiver(com.everterra.next.mining.DivineAscendantSystem.Meter.TYPE,(msg,ctx)->{if(msg.kind()==lastKind){charge=Math.clamp(msg.charge(),0,100);cds=msg.cooldowns().clone();activeMode=msg.activeMode();activeRemaining=msg.activeRemaining();received=ctx.client().level==null?0:ctx.client().level.getGameTime();}});
        net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("everterra_next","ascendant_weapon_hud"),(g,dt)->hud(g));
        ClientTickEvents.END_CLIENT_TICK.register(mc->{
            boolean nextPage=consume(pageKey);boolean primary=consume(primaryKey),alt=consume(alternateKey),third=consume(paradoxKey),fourth=consume(secondaryKey),fifth=consume(ultimateKey);
            if(mc.player==null||mc.level==null||mc.gui.screen()!=null||mc.player.isSpectator())return;
            int kind=OlympianWeapons.kind(mc.player.getMainHandItem());
            if(kind!=lastKind){page=0;charge=0;cds=new int[0];activeMode=-1;activeRemaining=0;lastKind=kind;}if(kind<0)return;
            if(kind<2&&ClientPlayNetworking.canSend(com.everterra.next.mining.DivineAscendantSystem.Input.TYPE)){var names=com.everterra.next.mining.DivineAscendantSystem.NAMES[kind];if(nextPage){page=(page+1)%((names.length+4)/5);StringBuilder sb=new StringBuilder("Page "+(page+1)+" | "+charge+"/100: ");String[] keys={"V","B","R","Z","X"};for(int n=0;n<5&&page*5+n<names.length;n++)sb.append(keys[n]).append(": ").append(names[page*5+n]).append("  ");mc.player.sendOverlayMessage(net.minecraft.network.chat.Component.literal(sb.toString()));}int slot=primary?0:alt?1:third?2:fourth?3:fifth?4:-1;int mode=page*5+slot;if(slot>=0&&mode<names.length)ClientPlayNetworking.send(new com.everterra.next.mining.DivineAscendantSystem.Input(mode));return;}
            if(ClientPlayNetworking.canSend(OlympianExtraTechniques.Input.TYPE)){
                int mode=primary?4:alt?5:third&&kind==4?6:third&&kind==1?1:fourth&&(kind==0||kind==1||kind==3)?2:fifth&&(kind==0||kind==1)?3:0;
                if(mode!=0){ClientPlayNetworking.send(new OlympianExtraTechniques.Input(mode));return;}
            }
            if(third&&(kind==0||kind==3)&&ClientPlayNetworking.canSend(OlympianChronoParadox.CastPayload.TYPE))
                ClientPlayNetworking.send(OlympianChronoParadox.CastPayload.INSTANCE);
        });
    }
    private static void hud(net.minecraft.client.gui.GuiGraphicsExtractor g){
        var mc=net.minecraft.client.Minecraft.getInstance();if(mc.level==null||mc.player==null||mc.player.isSpectator()||mc.gui.screen()!=null)return;
        int kind=OlympianWeapons.kind(mc.player.getMainHandItem());if(kind<0||kind>1||lastKind!=kind)return;
        int x=8,y=32,w=180;var names=com.everterra.next.mining.DivineAscendantSystem.NAMES[kind];
        int rows=Math.min(5,names.length-page*5),height=37+12*rows,accent=kind==0?0xff6ee9ff:0xffdb98ff;
        g.fill(x,y,x+w,y+height,0xc0131522);g.outline(x,y,x+w,y+height,0x904e6075);
        g.text(mc.font,kind==0?"AION  ·  TEMPORAL CHARGE":"APEIRON  ·  INSTABILITY",x+6,y+5,accent);
        g.fill(x+6,y+19,x+w-6,y+23,0xff333445);g.fill(x+6,y+19,x+6+(w-12)*charge/100,y+23,accent);
        String pg="Page "+(page+1)+"/"+((names.length+4)/5)+"  "+pageKey.getTranslatedKeyMessage().getString()+"   "+charge+"/100";
        g.text(mc.font,pg,x+6,y+26,0xffe7ebf2);
        KeyMapping[] keys={primaryKey,alternateKey,paradoxKey,secondaryKey,ultimateKey};long elapsed=Math.max(0,mc.level.getGameTime()-received);
        for(int j=0;j<rows;j++){int mode=page*5+j,rem=mode<cds.length?Math.max(0,cds[mode]-(int)elapsed):0;int yy=y+38+j*12;
            String key=keys[j].getTranslatedKeyMessage().getString();String status=mode==activeMode&&activeRemaining>elapsed?"ACTIVE":rem>0?((rem+19)/20)+"s":"READY";
            g.text(mc.font,key+" "+names[mode],x+6,yy,rem>0?0xffa5afc3:0xfff4f7ff);
            g.text(mc.font,status,x+w-6-mc.font.width(status),yy,status.equals("READY")?0xff78e5b6:accent);
        }
    }
}
