package everterra.alpha;
import com.everterra.next.worldgen.*;
import com.everterra.next.mining.LightningStyle;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.*;
import java.nio.file.*;
import java.util.*;

public final class AlphaClientTest implements FabricClientGameTest {
 static void check(boolean b,String msg){if(!b)throw new IllegalStateException(msg);}
 static void shot(ClientGameTestContext c,Path p){c.runOnClient(mc->Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(),img->{try(img){img.writeToFile(p);}catch(Exception e){throw new RuntimeException(e);}}));}
 public void runTest(ClientGameTestContext c){
   var root=c.computeOnClient(mc->mc.gameDirectory.toPath());try{Files.createDirectories(root.resolve("storm-frames"));}catch(Exception e){throw new RuntimeException(e);}
   var rng=RandomSource.create(17);
   for(int mode=0;mode<=2;mode++){int lo=99,hi=0;for(int i=0;i<400;i++){int n=KunlunWorld.burstSize(mode,rng),ticks=KunlunWorld.interval(mode,rng);lo=Math.min(lo,n);hi=Math.max(hi,n);check(mode==2?ticks>=42&&ticks<=84:mode==1?ticks>=70&&ticks<=130:ticks>=100&&ticks<=180,"interval bounds");}check(lo==(mode==2?4:1)&&hi==(mode==2?10:3),"burst size random range");}
   var preset=ResourceKey.create(Registries.WORLD_PRESET,Identifier.parse("everterra_next:everterra"));
   c.runOnClient(mc->{mc.options.renderDistance().set(5);mc.options.simulationDistance().set(5);mc.options.framerateLimit().set(45);mc.options.enableVsync().set(false);mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);});
   try(var world=c.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings->{settings.setName("EverTerra Thunderfall storm test");settings.setSeed("-4248324556238751128");settings.setGameMode(SelectedGameMode.CREATIVE);settings.setAllowCommands(true);settings.setWorldType(settings.getNormalPresetList().stream().filter(e->e.preset().is(preset)).findFirst().orElseThrow());}).create()){
     var server=world.getServer();c.waitFor(mc->mc.player!=null&&mc.level!=null,2000);
     server.runCommand("weather thunder 100000");server.runCommand("gamemode spectator @a");
     var site=new BlockPos(-3072,142,-14592);
     var outside=server.computeOnServer(s->{var l=s.overworld();
        for(int radius=24;radius<=800;radius+=8)for(int a=0;a<32;a++){
            double ang=a*Math.PI/16;
            int x=site.getX()+(int)Math.round(radius*Math.cos(ang)),z=site.getZ()+(int)Math.round(radius*Math.sin(ang));
            if(KunlunWorld.zoneAt(l,x,z)==KunlunRegion.Zone.THUNDER)continue;
            int xx=site.getX()+(int)Math.round((radius+20)*Math.cos(ang)),zz=site.getZ()+(int)Math.round((radius+20)*Math.sin(ang));
            if(KunlunWorld.zoneAt(l,xx,zz)==KunlunRegion.Zone.THUNDER)continue;
            int y=(int)l.getChunkSource().randomState().sampleBlockValueUncached(PlanetTerrainDensity.KUNLUN_HEIGHT,xx,0,zz)+15;
            System.out.println("STORM selected boundary distance "+radius+" outside "+xx+" "+y+" "+zz);
            return new BlockPos(xx,y,zz);
        }
        throw new IllegalStateException("no model boundary location");
     });
     double yaw=Math.toDegrees(Math.atan2(-(site.getX()-outside.getX()),site.getZ()-outside.getZ()));
     server.runCommand("tp @a "+outside.getX()+" "+outside.getY()+" "+outside.getZ()+" "+yaw+" 5");
     c.waitFor(mc->mc.player!=null&&Math.abs(mc.player.getX()-outside.getX())<2&&mc.level.hasChunk(outside.getX()>>4,outside.getZ()>>4),2000);c.waitTicks(100);
     server.computeOnServer(s->{var l=s.overworld();check(!l.getBiome(l.players().getFirst().blockPosition()).is(KunlunWorld.THUNDER),"observer must be outside");System.out.println("STORM OUTSIDE observer "+outside);return true;});
     boolean outsideVisual=false, outsideServer=false;
     for(int i=0;i<85;i++){
        c.waitTicks(2);
        int serverCount=server.computeOnServer(s->{var l=s.overworld();int n=0;for(Entity e:l.getAllEntities())if(e instanceof LightningBolt b&&((LightningStyle)b).everterra$stormStrength()==2){
            check(l.getBiome(b.blockPosition()).is(KunlunWorld.THUNDER),"regional lightning outside target biome");n++;
        }return n;});
        int clientCount=c.computeOnClient(mc->{int n=0;for(Entity e:mc.level.entitiesForRendering())if(e instanceof LightningBolt b&&((LightningStyle)b).everterra$stormStrength()==2)n++;return n;});
        if(serverCount>=4)outsideServer=true;
        if(clientCount>=4){if(!outsideVisual)shot(c,root.resolve("outside-valley.png"));outsideVisual=true;}
        if(outsideVisual&&outsideServer)break;
     }
     check(outsideServer,"no automatic severe burst while observer outside");
     check(outsideVisual,"outside observer did not receive severe lightning");
     System.out.println("STORM PASS automatic real bolts inside valley visible to outside observer");
     System.out.println("ALPHA PASS kunlun-storm");
   }
 }
}

