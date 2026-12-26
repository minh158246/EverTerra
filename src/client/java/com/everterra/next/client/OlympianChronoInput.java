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
    private static KeyMapping primaryKey,alternateKey,paradoxKey,secondaryKey,ultimateKey;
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
        ultimateKey=bind("divine_ultimate",InputConstants.KEY_X,category);
        ClientTickEvents.END_CLIENT_TICK.register(mc->{
            boolean primary=consume(primaryKey),alt=consume(alternateKey),third=consume(paradoxKey),fourth=consume(secondaryKey),fifth=consume(ultimateKey);
            if(mc.player==null||mc.level==null||mc.gui.screen()!=null||mc.player.isSpectator())return;
            int kind=OlympianWeapons.kind(mc.player.getMainHandItem());
            if(kind<0)return;
            if(ClientPlayNetworking.canSend(OlympianExtraTechniques.Input.TYPE)){
                int mode=primary?4:alt?5:third&&kind==4?6:third&&kind==1?1:fourth&&(kind==0||kind==1||kind==3)?2:fifth&&(kind==0||kind==1)?3:0;
                if(mode!=0){ClientPlayNetworking.send(new OlympianExtraTechniques.Input(mode));return;}
            }
            if(third&&(kind==0||kind==3)&&ClientPlayNetworking.canSend(OlympianChronoParadox.CastPayload.TYPE))
                ClientPlayNetworking.send(OlympianChronoParadox.CastPayload.INSTANCE);
        });
    }
}
