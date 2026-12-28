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
    private static KeyMapping primaryKey,alternateKey,paradoxKey,secondaryKey,ultimateKey,pageKey;private static boolean artemisHeld;private static int page,lastKind=-1,charge,activeMode=-1,activeRemaining;private static int[] cds=new int[0];private static long received;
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
            if(mc.player==null||mc.level==null||mc.gui.screen()!=null||mc.player.isSpectator()){if(artemisHeld){Artemis98Client.input(5);artemisHeld=false;}return;}
            if(mc.player.getMainHandItem().is(com.everterra.next.mining.Moonhunter96.BOW)){
                if(primary&&!artemisHeld){Artemis98Client.input(3);artemisHeld=true;}
                if(artemisHeld&&!primaryKey.isDown()){Artemis98Client.input(4);artemisHeld=false;}
                if(alt){if(artemisHeld){Artemis98Client.input(5);artemisHeld=false;}else Artemis98Client.input(6);return;}
                if(fourth||fifth||third){if(artemisHeld){Artemis98Client.input(5);artemisHeld=false;}else Artemis98Client.input(fourth?0:fifth?1:2);}return;
            }
            if(artemisHeld){Artemis98Client.input(5);artemisHeld=false;}
            int kind=OlympianWeapons.kind(mc.player.getMainHandItem());
            if(kind!=lastKind){page=0;charge=0;cds=new int[0];activeMode=-1;activeRemaining=0;lastKind=kind;}if(kind<0)return;
            if(kind<2&&ClientPlayNetworking.canSend(com.everterra.next.mining.DivineAscendantSystem.Input.TYPE)){var names=com.everterra.next.mining.DivineAscendantSystem.NAMES[kind];if(nextPage){page=(page+1)%((names.length+4)/5);}int slot=primary?0:alt?1:third?2:fourth?3:fifth?4:-1;int mode=page*5+slot;if(slot>=0&&mode<names.length)ClientPlayNetworking.send(new com.everterra.next.mining.DivineAscendantSystem.Input(mode));return;}
            if(com.everterra.next.mining.LegendaryReforged94.handles(kind)&&ClientPlayNetworking.canSend(com.everterra.next.mining.DivineAscendantSystem.Input.TYPE)){
                int slot=primary?0:alt?1:third?2:fourth?3:fifth?4:-1;
                if(slot>=0)ClientPlayNetworking.send(new com.everterra.next.mining.DivineAscendantSystem.Input(slot));return;
            }
            if(ClientPlayNetworking.canSend(OlympianExtraTechniques.Input.TYPE)){
                int mode=primary?4:alt?5:third&&kind==4?6:third&&kind==1?1:fourth&&(kind==0||kind==1||kind==3)?2:fifth&&(kind==0||kind==1)?3:0;
                if(mode!=0){ClientPlayNetworking.send(new OlympianExtraTechniques.Input(mode));return;}
            }
            if(third&&(kind==0||kind==3)&&ClientPlayNetworking.canSend(OlympianChronoParadox.CastPayload.TYPE))
                ClientPlayNetworking.send(OlympianChronoParadox.CastPayload.INSTANCE);
        });
    }
    private static void hud(net.minecraft.client.gui.GuiGraphicsExtractor g) {
        var mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.player.isSpectator()
                || mc.gui.screen() != null || mc.gui.hud.isHidden()) return;
        var stack = mc.player.getMainHandItem();
        if(stack.is(com.everterra.next.mining.Moonhunter96.BOW)){Artemis98Client.hud(g,mc,secondaryKey.getTranslatedKeyMessage().getString(),ultimateKey.getTranslatedKeyMessage().getString(),paradoxKey.getTranslatedKeyMessage().getString());Artemis110LunarVisual.hud(g,mc,primaryKey.getTranslatedKeyMessage().getString());Artemis112SyzygyVisual.hud(g,mc,alternateKey.getTranslatedKeyMessage().getString());return;}
        int kind = OlympianWeapons.kind(stack);
        if (com.everterra.next.mining.LegendaryReforged94.handles(kind)) {
            drawReforgedHud(g,mc,kind);return;
        }
        if (kind < 0 || kind > 1) {
            drawExtraWeaponHud(g,mc,kind,stack);
            return;
        }
        if (lastKind != kind) return;

        var names = com.everterra.next.mining.DivineAscendantSystem.NAMES[kind];
        int first = page * 5, rows = Math.min(5, names.length - first);
        int gap = mc.font.lineHeight + 1, hintRows = kind == 1 ? 1 : 0;
        float scale = 0.72f;
        float left = 6f, bottom = g.guiHeight() - 50f;
        // Keep compact text out of the held main-hand weapon's silhouette and
        // the central hotbar. Fit in the left part of the screen even at small GUI sizes.
        int available = (int) Math.floor(Math.min(g.guiWidth() * .40f - left, 154f) / scale);
        float top = bottom - ((rows + hintRows) * gap + mc.font.lineHeight) * scale;
        if (rows <= 0 || top < 6f || available <= 0) return;

        int accent = kind == 0 ? 0xffa9e4ff : 0xffe4acff;
        String label = kind == 0 ? "Aion" : "Apeiron";
        String header = label + " " + (page + 1) + "/" + ((names.length + 4) / 5)
                + " [" + pageKey.getTranslatedKeyMessage().getString() + "]";
        var pose = g.pose();
        pose.pushMatrix();
        try {
            pose.translate(left, top);
            pose.scale(scale, scale);
            drawHudText(g, mc.font, header, 0, 0, available, accent);

            KeyMapping[] keys = {primaryKey, alternateKey, paradoxKey, secondaryKey, ultimateKey};
            long elapsed = Math.max(0, mc.level.getGameTime() - received);
            for (int j = 0; j < rows; j++) {
                int mode = first + j;
                int rem = mode < cds.length ? Math.max(0, cds[mode] - (int) elapsed) : 0;
                boolean active = mode == activeMode && activeRemaining > elapsed;
                String suffix = active ? "  ACTIVE" : rem > 0 ? "  " + ((rem + 19) / 20) + "s" : "";
                String key = keys[j].getTranslatedKeyMessage().getString();
                int labelWidth = Math.max(0, available - mc.font.width(suffix));
                String row = fitHudText(mc.font, key + " " + names[mode], labelWidth) + suffix;
                int color = active ? accent : rem > 0 ? 0xffaeb8ca : 0xfff4f7ff;
                drawHudText(g, mc.font, row, 0, (j + 1) * gap, available, color);
            }
            if (kind == 1) {
                String gate = ApeironSpatialGateClient.keyLabel();
                drawHudText(g, mc.font, gate + " Gate / Shift+" + gate + " Realm", 0, (rows+1)*gap, available, accent);
            }
        } finally {
            pose.popMatrix();
        }
    }

    // Other combat relics expose their real controls rather than fake slots or
    // guessed timers. Primary/alternate use actual vanilla item cooldown groups;
    // the independent server-only techniques are deliberately not assigned fake seconds.
    private record WeaponHint(String text, boolean itemCooldown) {}
    private record WeaponHints(String title, int accent, java.util.List<WeaponHint> rows) {}
    private static String compactKey(KeyMapping mapping) {
        if (mapping == null || mapping.isUnbound()) return "";
        // Minecraft 26.3 uses SDL numbering (1=left, 2=middle, 3=right).
        // Match mapped constants, not old GLFW indices or localized strings.
        if (mapping.matches(InputConstants.Type.MOUSE.getOrCreate(InputConstants.MOUSE_BUTTON_LEFT))) return "LMB";
        if (mapping.matches(InputConstants.Type.MOUSE.getOrCreate(InputConstants.MOUSE_BUTTON_RIGHT))) return "RMB";
        if (mapping.matches(InputConstants.Type.MOUSE.getOrCreate(InputConstants.MOUSE_BUTTON_MIDDLE))) return "MMB";
        for (int button=InputConstants.MOUSE_BUTTON_4; button<=InputConstants.MOUSE_BUTTON_8; button++) {
            if (mapping.matches(InputConstants.Type.MOUSE.getOrCreate(button))) return "M"+button;
        }
        if (mapping.matches(InputConstants.Type.KEYBOARD.getOrCreate(InputConstants.KEY_LSHIFT))
                || mapping.matches(InputConstants.Type.KEYBOARD.getOrCreate(InputConstants.KEY_RSHIFT))) return "Shift";
        return mapping.getTranslatedKeyMessage().getString();
    }
    private static String aliases(String first, String second) {
        return first.isEmpty()?second:second.isEmpty()||first.equals(second)?first:first+"/"+second;
    }
    private static String modified(String first, String second) {
        return first.isEmpty()||second.isEmpty()?"":first+"+"+second;
    }
    private static void addHint(java.util.List<WeaponHint> rows, String controls, String name, boolean itemCooldown) {
        if (!controls.isEmpty()) rows.add(new WeaponHint(controls+" "+name,itemCooldown));
    }
    private static WeaponHints extraWeaponHints(net.minecraft.client.Minecraft mc, int kind,
                                                 net.minecraft.world.item.ItemStack stack) {
        String use=compactKey(mc.options.keyUse), sneak=compactKey(mc.options.keyShift);
        String altUse=modified(sneak,use), attack=compactKey(mc.options.keyAttack);
        boolean keySkills=ClientPlayNetworking.canSend(OlympianExtraTechniques.Input.TYPE);
        String primary=aliases(keySkills?compactKey(primaryKey):"",use);
        String alt=aliases(keySkills?compactKey(alternateKey):"",altUse);
        var rows=new java.util.ArrayList<WeaponHint>();
        String title;
        int accent;
        switch(kind) {
            case 2 -> {
                title="Keraunos";accent=0xfff5d184;
                if(ClientPlayNetworking.canSend(com.everterra.next.mining.OlympianRangedCombat.FirePayload.TYPE))
                    addHint(rows,attack,"Lightning shot",false);
                addHint(rows,primary,"Thunderbolt Throw",true);
                addHint(rows,alt,"Celestial Storm",true);
            }
            case 3 -> {
                title="Tidesovereign";accent=0xff77d8ed;
                if(!primary.isEmpty()){
                    addHint(rows,primary,"Thalassic Serpent",true);
                    rows.add(new WeaponHint("  Aquifer Spear / Earth-Shaker",true));
                }
                if(!alt.isEmpty()){
                    addHint(rows,alt,"Ocean Breaker",true);
                    rows.add(new WeaponHint("  Leviathan's Maw / Earth-Shaker Wrath",true));
                }
                if(ClientPlayNetworking.canSend(OlympianChronoParadox.CastPayload.TYPE))
                    addHint(rows,compactKey(paradoxKey),"Tidal Grasp / Condensed Brine",false);
                if(keySkills) addHint(rows,compactKey(secondaryKey),"Call the Waves / Current/Brine Pulse",false);
            }
            case 4 -> {
                title="Stygian Bident";accent=0xffec9b9e;
                addHint(rows,primary,"Soul Harvest",true);
                addHint(rows,alt,"Tartarus Judgment",true);
                String gateMouse=altUse.isEmpty()?"":altUse+" down";
                addHint(rows,aliases(keySkills?compactKey(paradoxKey):"",gateMouse),"Underworld Gate",false);
            }
            default -> {
                var decree=com.everterra.next.mining.StormveinWorld.DECREE;
                if (decree==null || !stack.is(decree)) return null;
                title="Skybreaker Orb";accent=0xff91dfff;
                addHint(rows,use,"Thunder Decree",true);
                addHint(rows,altUse,"Arc Thread",true);
                addHint(rows,attack,"Storm Mark",false);
            }
        }
        return rows.isEmpty()?null:new WeaponHints(title,accent,java.util.List.copyOf(rows));
    }
    private static void drawExtraWeaponHud(net.minecraft.client.gui.GuiGraphicsExtractor g,
                                           net.minecraft.client.Minecraft mc,int kind,
                                           net.minecraft.world.item.ItemStack stack) {
        var hints=extraWeaponHints(mc,kind,stack);
        if(hints==null)return;
        int gap=mc.font.lineHeight+1;
        float scale=.72f,left=6f,bottom=g.guiHeight()-50f;
        int available=(int)Math.floor(Math.min(g.guiWidth()*.40f-left,154f)/scale);
        float top=bottom-(hints.rows().size()*gap+mc.font.lineHeight)*scale;
        if(top<6f||available<=0)return;
        boolean sharedCooling=mc.player.getCooldowns().isOnCooldown(stack);
        var pose=g.pose();
        pose.pushMatrix();
        try {
            pose.translate(left,top);
            pose.scale(scale,scale);
            drawHudText(g,mc.font,hints.title(),0,0,available,hints.accent());
            for(int j=0;j<hints.rows().size();j++){
                var row=hints.rows().get(j);
                boolean cooling=sharedCooling&&row.itemCooldown();
                String suffix=cooling&&!row.text().startsWith("  ")?"  CD":"";
                String text=fitHudText(mc.font,row.text(),Math.max(0,available-mc.font.width(suffix)))+suffix;
                drawHudText(g,mc.font,text,0,(j+1)*gap,available,cooling?0xffaeb8ca:0xfff4f7ff);
            }
        } finally {
            pose.popMatrix();
        }
    }

    private static void drawReforgedHud(net.minecraft.client.gui.GuiGraphicsExtractor g,net.minecraft.client.Minecraft mc,int kind){
        if(lastKind!=kind)return;
        String[] names=com.everterra.next.mining.LegendaryReforged94.NAMES[kind==2?0:1];
        KeyMapping[] keys={primaryKey,alternateKey,paradoxKey,secondaryKey,ultimateKey};
        String basic=compactKey(mc.options.keyAttack), use=compactKey(mc.options.keyUse);
        int gap=mc.font.lineHeight+1,accent=kind==2?0xffffda93:0xffa4ebc6;
        float scale=.72f,left=6f,bottom=g.guiHeight()-50f;
        int available=(int)Math.floor(Math.min(g.guiWidth()*.42f-left,170f)/scale);
        int rows=8;float top=bottom-(rows*gap+mc.font.lineHeight)*scale;
        if(top<6||available<=0)return;
        var pose=g.pose();pose.pushMatrix();
        try{
            pose.translate(left,top);pose.scale(scale,scale);
            drawHudText(g,mc.font,kind==2?"Keraunos":"Stygian Bident",0,0,available,accent);
            drawHudText(g,mc.font,basic+(kind==2?" Lightning shot":" Melee"),0,gap,available,0xffc3c8d1);
            long elapsed=Math.max(0,mc.level.getGameTime()-received);
            for(int i=0;i<5;i++){
                String controls=compactKey(keys[i]);
                if(i==0)controls=aliases(controls,use);
                if(i==1)controls=aliases(controls,modified(compactKey(mc.options.keyShift),use));
                int rem=i<cds.length?Math.max(0,cds[i]-(int)elapsed):0;
                boolean casting=i==activeMode&&activeRemaining>elapsed;
                String suffix=casting?" ACTIVE":rem>0?" "+((rem+19)/20)+"s":"";
                String line=fitHudText(mc.font,controls+" "+names[i],Math.max(0,available-mc.font.width(suffix)))+suffix;
                drawHudText(g,mc.font,line,0,(i+2)*gap,available,casting?accent:rem>0?0xffaeb8ca:0xfff4f7ff);
            }
            if(kind==4)drawHudText(g,mc.font,modified(compactKey(mc.options.keyShift),use)+" down: Realm travel",0,7*gap,available,accent);
        }finally{pose.popMatrix();}
    }

    private static String fitHudText(net.minecraft.client.gui.Font font, String text, int width) {
        if (width <= 0) return "";
        if (font.width(text) <= width) return text;
        String dots = "...";
        if (font.width(dots) >= width) return font.plainSubstrByWidth(text, width);
        return font.plainSubstrByWidth(text, width - font.width(dots)) + dots;
    }

    private static void drawHudText(net.minecraft.client.gui.GuiGraphicsExtractor g,
                                    net.minecraft.client.gui.Font font, String text,
                                    int left, int y, int width, int color) {
        String line = fitHudText(font, text, width);
        if (!line.isEmpty()) g.text(font, line, left, y, color, true);
    }
}
