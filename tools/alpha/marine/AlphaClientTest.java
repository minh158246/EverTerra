package everterra.alpha;
import com.everterra.next.client.OceanSwellAnimation;
import com.everterra.next.worldgen.geography.ocean.OceanCurrentWorld;
import com.everterra.next.worldgen.geography.water.*;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.FluidTags;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/** World-clock jumps in an isolated test world only: natural phase evolution without real-time delay. */
public final class AlphaClientTest implements FabricClientGameTest{
    public void runTest(ClientGameTestContext client){
        var root=client.computeOnClient(mc->mc.gameDirectory.toPath());
        var preset=ResourceKey.create(Registries.WORLD_PRESET,Identifier.parse("everterra_next:terrain_survey"));
        client.runOnClient(mc->{mc.options.renderDistance().set(6);mc.options.simulationDistance().set(5);
            mc.options.enableVsync().set(false);mc.options.framerateLimit().set(40);
            mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);});
        try(var world=client.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings->{
            settings.setName("Marine dynamics independent test");settings.setSeed("-4248324556238751128");
            settings.setGameMode(SelectedGameMode.CREATIVE);settings.setAllowCommands(true);
            settings.setWorldType(settings.getNormalPresetList().stream().filter(e->e.preset().is(preset)).findFirst().orElseThrow());
        }).create()){
            var server=world.getServer();
            int x=-1675,z=-5331;
            server.runCommand("gamemode spectator @a");server.runCommand("weather clear 1000000");server.runCommand("time set 4500");
            server.runCommand("tp @a "+x+" 75 "+z+" 0 40");
            client.waitFor(mc->mc.player!=null&&Math.abs(mc.player.getX()-x)<2&&mc.level.hasChunk(x>>4,z>>4),2400);
            client.waitFor(mc->OceanSwellAnimation.renderedQuads()>100&&MarineWorld.salt(mc.level)!=0,1800);
            client.waitTicks(100);
            var layers=server.computeOnServer(mc->{
                var l=mc.overworld();int y=l.getSeaLevel()-1;
                int best=0;BlockPos p=null;
                for(int dz=-20;dz<=20;dz+=4)for(int dx=-20;dx<=20;dx+=4){
                    var q=new BlockPos(x+dx,y,z+dz);
                    if(!MarineCoast.open(l,q))continue;
                    int d=MarineCoast.columnDepth(l,q);
                    if(d>best){best=d;p=q;}
                }if(p==null||best<25)return new double[0];
                var a=OceanCurrentWorld.layer(l,p,false);var b=OceanCurrentWorld.layer(l,p.below(Math.max(1,(int)(best*.44))),false);
                var c=OceanCurrentWorld.layer(l,p.below(Math.max(1,(int)(best*.89))),false);
                if(a==null||b==null||c==null)return new double[0];
                return new double[]{p.getX(),p.getZ(),best,a.vx(),a.vz(),a.temperature(),b.vx(),b.vy(),b.vz(),b.temperature(),c.vx(),c.vz(),c.temperature()};
            });
            if(layers.length==0)throw new IllegalStateException("No prepared deep ocean site");
            System.out.println("MARINE LAYERS "+java.util.Arrays.toString(layers));
            if(layers[3]*layers[10]+layers[4]*layers[11]>=0||layers[5]<=layers[9]||layers[9]<=layers[12])
                throw new IllegalStateException("Actual deep current didn't reverse/cool");
            var stormTarget=server.computeOnServer(mc->{
                var l=mc.overworld();long salt=MarineWorld.salt(l),start=l.getGameTime()+100,bestT=start;double best=0;int xx=x,zz=z;
                for(int dz=-72;dz<=72;dz+=24)for(int dx=-72;dx<=72;dx+=24){
                    var p=new BlockPos(x+dx,l.getSeaLevel()-1,z+dz);
                    if(!MarineCoast.open(l,p))continue;
                    for(long t=start;t<start+320000;t+=115){
                        double s=MarineDynamics.storm(salt,p.getX(),p.getZ(),t).strength();
                        if(s>best){best=s;bestT=t;xx=p.getX();zz=p.getZ();}
                    }
                }
                System.out.println("MARINE LOCAL storm peak="+best+" at tick "+bestT+" x="+xx+" z="+zz);
                return best>.32?new long[]{bestT,xx,zz}:new long[0];
            });
            if(stormTarget.length==0)throw new IllegalStateException("No local storm in sampled region/lifetime");
            long stormTime=stormTarget[0];int stormX=(int)stormTarget[1],stormZ=(int)stormTarget[2];
            server.runCommand("tp @a "+stormX+" 75 "+stormZ+" 0 30");client.waitTicks(40);
            server.computeOnServer(mc->{mc.getWorldData().overworldData().setGameTime(stormTime);return 0;});
            client.waitFor(mc->Math.abs(mc.level.getGameTime()-stormTime)<200,600);
            client.waitTicks(45);
            var storm=client.computeOnClient(mc->new double[]{mc.level.getRainLevel(1),MarineWorld.weather(mc.level,stormX,stormZ,mc.level.getGameTime()).rain(),MarineWorld.weather(mc.level,stormX,stormZ,mc.level.getGameTime()).storm().strength()});
            System.out.println("MARINE LOCAL clear-global and local "+java.util.Arrays.toString(storm));
            if(storm[0]>.05||storm[1]<.25)throw new IllegalStateException("Local storm not independent of global weather");
            shot(client,root,"regional-storm");
            int bx=1493,bz=-7059;
            server.runCommand("weather thunder 1000000");
            server.runCommand("tp @a "+bx+" 77 "+bz+" 0 60");
            client.waitFor(mc->mc.player!=null&&Math.abs(mc.player.getX()-bx)<2&&mc.level.hasChunk(bx>>4,bz>>4),2400);
            client.waitTicks(120);
            var sites=server.computeOnServer(mc->{
                var l=mc.overworld();int wet=0,dry=0,shallow=0;double best=-99;int[] pick=new int[]{bx,bz,0,0,0};
                for(int dz=-30;dz<=30;dz++)for(int dx=-30;dx<=30;dx++){
                    int xx=bx+dx,zz=bz+dz;var s=MarineCoast.site(l,xx,zz);
                    if(s==null)continue;
                    if(s.wet()){wet++;if(s.floor()>=l.getSeaLevel()-1)shallow++;continue;}
                    dry++;double score=10-s.floor()-(s.distance()*.45);
                    if(score>best){best=score;pick[0]=xx;pick[1]=zz;}
                }pick[2]=wet;pick[3]=dry;pick[4]=shallow;return pick;
            });
            System.out.println("MARINE COAST natural geometry "+java.util.Arrays.toString(sites));
            if(sites[2]<20||sites[3]<1)throw new IllegalStateException("No connected natural shore found");
            int cx=sites[0],cz=sites[1];
            server.runCommand("tp @a "+cx+" 74 "+cz+" 0 60");
            client.waitTicks(60);
            long[] phases=server.computeOnServer(mc->{
                var l=mc.overworld();long start=l.getGameTime()+100;long salt=MarineWorld.salt(l);long low=start,high=start;
                double lo=99,hi=-99;for(long t=start;t<start+48000;t+=50){double h=MarineDynamics.tide(salt,cx,cz,t).height();if(h<lo){lo=h;low=t;}}
                for(long t=low+100;t<low+30000;t+=50){double h=MarineDynamics.tide(salt,cx,cz,t).height();if(h>hi){hi=h;high=t;}}
                System.out.println("MARINE COAST test phases low="+lo+" high="+hi);return new long[]{low,high};
            });
            server.runCommand("weather clear 1000000");
            server.computeOnServer(mc->{mc.getWorldData().overworldData().setGameTime(phases[0]);return 0;});
            client.waitFor(mc->Math.abs(mc.level.getGameTime()-phases[0])<200,600);client.waitTicks(60);
            int exposed=0;
            for(int i=0;i<25;i++){client.waitTicks(4);exposed=Math.max(exposed,client.computeOnClient(mc->OceanSwellAnimation.exposedQuads()));}
            var low=server.computeOnServer(mc->MarineDynamics.tide(MarineWorld.salt(mc.overworld()),cx,cz,mc.overworld().getGameTime()).height());
            System.out.println("MARINE LOW tide="+low+" exposed quads="+exposed);shot(client,root,"low-tide");
            server.runCommand("weather thunder 1000000");
            server.computeOnServer(mc->{mc.getWorldData().overworldData().setGameTime(phases[1]);return 0;});
            client.waitFor(mc->Math.abs(mc.level.getGameTime()-phases[1])<200,600);client.waitTicks(60);
            int floodMax=0,floodMin=99999,actualMax=0,actualMin=99999;
            var csv=new StringBuilder("tick,clientRunup,serverRunup\n");
            for(int i=0;i<65;i++){
                client.waitTicks(4);
                var draw=client.computeOnClient(mc->new long[]{mc.level.getGameTime(),OceanSwellAnimation.runupQuads()});
                int actual=server.computeOnServer(mc->{var l=mc.overworld();int wet=0;long t=l.getGameTime();
                    for(int dz=-14;dz<=14;dz++)for(int dx=-14;dx<=14;dx++){
                        int xx=cx+dx,zz=cz+dz;
                        var s=MarineCoast.site(l,xx,zz);
                        if(s!=null&&!s.wet()&&Double.isFinite(OceanSwellWorld.waterOffset(l,xx+.5,zz+.5,t)))wet++;
                    }return wet;
                });
                if(draw[1]>floodMax){floodMax=(int)draw[1];if(floodMax>5)shot(client,root,"high-tide-"+floodMax);}
                floodMin=Math.min(floodMin,(int)draw[1]);actualMax=Math.max(actualMax,actual);actualMin=Math.min(actualMin,actual);
                csv.append(draw[0]+","+draw[1]+","+actual+"\n");
            }
            double high=server.computeOnServer(mc->MarineDynamics.tide(MarineWorld.salt(mc.overworld()),cx,cz,mc.overworld().getGameTime()).height());
            System.out.println("MARINE HIGH tide="+high+" runup client="+floodMin+".."+floodMax+" server="+actualMin+".."+actualMax);
            try{Files.writeString(root.resolve("marine-coast.csv"),csv);}catch(Exception e){throw new RuntimeException(e);}
            if(low>-.45||high<.45||floodMax<1||actualMax<1||actualMax<=actualMin)
                throw new IllegalStateException("Coastal tide or run-up failed to vary");
            System.out.println("ALPHA PASS marine-dynamics");
        }
    }
    static void shot(ClientGameTestContext client,Path root,String name){
        client.runOnClient(mc->Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(),image->{
            try(image){image.writeToFile(root.resolve(name+".png"));}catch(Exception e){throw new RuntimeException(e);}
        }));
    }
}
