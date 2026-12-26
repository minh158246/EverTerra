package everterra.alpha;
import com.everterra.next.client.OceanSwellAnimation;
import com.everterra.next.worldgen.geography.water.OceanSwellWorld;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import java.nio.file.Path;
import java.nio.file.Files;
import java.util.Locale;

public final class AlphaClientTest implements FabricClientGameTest {
    public void runTest(ClientGameTestContext client){
        var root=client.computeOnClient(mc->mc.gameDirectory.toPath());
        var preset=ResourceKey.create(Registries.WORLD_PRESET,Identifier.parse("everterra_next:terrain_survey"));
        client.runOnClient(mc->{mc.options.renderDistance().set(6);mc.options.simulationDistance().set(5);
            mc.options.enableVsync().set(false);mc.options.framerateLimit().set(45);
            mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);});
        try(var world=client.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings->{
            settings.setName("Swell occupied boat regression");
            settings.setSeed("2840588629480085028");settings.setGameMode(SelectedGameMode.CREATIVE);settings.setAllowCommands(true);
            settings.setWorldType(settings.getNormalPresetList().stream().filter(e->e.preset().is(preset)).findFirst().orElseThrow());
        }).create()){
            var server=world.getServer();
            int x=-163,z=-3742;
            server.runCommand("gamemode spectator @a");server.runCommand("weather thunder 100000");
            server.runCommand("time set 4500");server.runCommand("tp @a "+x+" 66 "+z+" 0 8");
            client.waitFor(mc->mc.player!=null&&Math.abs(mc.player.getX()-x)<2&&mc.level.hasChunk(x>>4,z>>4),2400);
            client.waitTicks(180);
            var target=server.computeOnServer(mc->{
                var l=mc.overworld();int y=l.getSeaLevel()-1;
                for(int r=0;r<=48;r++)for(int dz=-r;dz<=r;dz++)for(int dx=-r;dx<=r;dx++){
                    if(Math.max(Math.abs(dx),Math.abs(dz))!=r)continue;
                    var p=new BlockPos(x+dx,y,z+dz);
                    if(!l.isLoaded(p)||!OceanSwellWorld.marine(l,p)||!l.getFluidState(p).is(FluidTags.WATER)||!l.getBlockState(p.above()).isAir())continue;
                    boolean broad=true;for(int a=-3;a<=3;a+=3)for(int b=-3;b<=3;b+=3)
                        broad&=l.getFluidState(p.offset(a,0,b)).is(FluidTags.WATER);
                    if(broad)return new int[]{p.getX(),p.getZ()};
                } return new int[0];
            });
            if(target.length==0)throw new IllegalStateException("No open ocean near user coordinates");
            int bx=target[0],bz=target[1];
            System.out.println("BOAT SWELL seed=2840588629480085028 actual site="+bx+","+bz);
            server.runCommand("tp @a "+(bx+0.5)+" 69 "+(bz-7.5)+" 0 24");
            client.waitFor(mc->OceanSwellAnimation.renderedQuads()>100,1200);
            client.waitTicks(70);
            server.runCommand("summon minecraft:oak_boat "+(bx+0.5)+" 63 "+(bz+0.5)+" {Tags:[\"swell-boat\"]}");
            var free=new StringBuilder("tick,x,y,z,wave\n");
            double freeMin=999,freeMax=-999,freePeak=0;
            for(int i=0;i<105;i++){
                client.waitTicks(4);
                var a=server.computeOnServer(mc->{
                    for(var e:mc.overworld().getAllEntities())if(e instanceof AbstractBoat&&e.entityTags().contains("swell-boat"))
                        return new double[]{mc.overworld().getGameTime(),e.getX(),e.getY(),e.getZ(),
                            OceanSwellWorld.serverHeight(mc.overworld(),e.getX(),e.getZ(),mc.overworld().getGameTime())};
                    return new double[0];
                });
                if(a.length>0){freeMin=Math.min(freeMin,a[2]);freeMax=Math.max(freeMax,a[2]);freePeak=Math.max(freePeak,a[4]);
                    free.append(String.format(Locale.ROOT,"%.0f,%.4f,%.4f,%.4f,%.4f%n",a[0],a[1],a[2],a[3],a[4]));}
            }
            System.out.println("BOAT SWELL unoccupied min="+freeMin+" max="+freeMax+" peak="+freePeak);
            try{Files.writeString(root.resolve("unoccupied.csv"),free);}catch(Exception e){throw new RuntimeException(e);}
            if(freePeak>1&&freeMax-freeMin<0.65)throw new IllegalStateException("free boat did not follow waves");
            server.runCommand("gamemode creative @a");
            server.runCommand("ride @p mount @e[tag=swell-boat,limit=1]");
            client.waitFor(mc->mc.player.getVehicle() instanceof AbstractBoat,400);
            client.runOnClient(mc->mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
            double min=999,max=-999,peak=0,serverMin=999,serverMax=-999,err=0,pitch=0;
            int authoritative=0,high=0,highNear=0;
            var mounted=new StringBuilder("tick,x,y,z,clientWave,serverY,playerY,authority,slope\n");
            for(int i=0;i<125;i++){
                client.waitTicks(4);
                var a=client.computeOnClient(mc->{
                    if(!(mc.player.getVehicle() instanceof AbstractBoat b))return new double[0];
                    double t=mc.level.getGameTime(),x0=b.getX(),z0=b.getZ();
                    double h=OceanSwellAnimation.height(x0,z0,t);
                    double dx=(OceanSwellAnimation.height(x0+0.8,z0,t)-OceanSwellAnimation.height(x0-0.8,z0,t))/1.6;
                    double dz=(OceanSwellAnimation.height(x0,z0+0.8,t)-OceanSwellAnimation.height(x0,z0-0.8,t))/1.6;
                    return new double[]{t,x0,b.getY(),z0,h,mc.player.getY(),b.isLocalInstanceAuthoritative()?1:0,Math.hypot(dx,dz)};
                });
                if(a.length==0){try{Files.writeString(root.resolve("mounted-partial.csv"),mounted);}catch(Exception e){throw new RuntimeException(e);}throw new IllegalStateException("Rider ejected at sample "+i);}
                var sy=server.computeOnServer(mc->{
                    for(var e:mc.overworld().getAllEntities())if(e instanceof AbstractBoat&&e.entityTags().contains("swell-boat"))return e.getY();
                    return -999.0;
                });
                min=Math.min(min,a[2]);max=Math.max(max,a[2]);peak=Math.max(peak,a[4]);
                serverMin=Math.min(serverMin,sy);serverMax=Math.max(serverMax,sy);
                if(a[6]>0)authoritative++;
                pitch=Math.max(pitch,Math.toDegrees(Math.atan(a[7])));
                if(a[4]>1){high++;if(a[2]>63.15)highNear++;}
                mounted.append(String.format(Locale.ROOT,"%.0f,%.4f,%.4f,%.4f,%.4f,%.4f,%.4f,%.0f,%.4f%n",a[0],a[1],a[2],a[3],a[4],sy,a[5],a[6],a[7]));
                if(i%18==0){System.out.println("BOAT MOUNT sample "+i+" clientY="+a[2]+" serverY="+sy+" h="+a[4]+" authority="+a[6]);shot(client,root,"mounted-"+i);}
            }
            try{Files.writeString(root.resolve("mounted.csv"),mounted);}catch(Exception e){throw new RuntimeException(e);}
            System.out.println("BOAT SWELL occupied client min="+min+" max="+max+" server min="+serverMin+" max="+serverMax+
                " wavePeak="+peak+" authority samples="+authoritative+" high follow="+highNear+"/"+high+" slope angle="+pitch);
            if(authoritative<90||peak<1||max-min<0.75||serverMax-serverMin<0.55||highNear<high*0.5||max>66.4||min<61.7)
                throw new IllegalStateException("Occupied boat failed crest response");
            System.out.println("ALPHA PASS swell-boat");
        }
    }
    static void shot(ClientGameTestContext client,Path root,String name){
        client.runOnClient(mc->Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(),image->{
            try(image){image.writeToFile(root.resolve(name+".png"));}catch(Exception e){throw new RuntimeException(e);}
        }));
    }
}