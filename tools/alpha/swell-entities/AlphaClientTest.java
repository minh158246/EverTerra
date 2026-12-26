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
        client.runOnClient(mc->{mc.options.renderDistance().set(6);mc.options.simulationDistance().set(5);mc.options.enableVsync().set(false);mc.options.framerateLimit().set(45);});
        try(var world=client.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings->{
            settings.setName("Random ocean swell entity regression");settings.setSeed("2840588629480085028");
            settings.setGameMode(SelectedGameMode.CREATIVE);settings.setAllowCommands(true);
            settings.setWorldType(settings.getNormalPresetList().stream().filter(e->e.preset().is(preset)).findFirst().orElseThrow());
        }).create()){
            var server=world.getServer();
            int x=-163,z=-3742;
            server.runCommand("gamemode spectator @a");server.runCommand("weather thunder 100000");server.runCommand("time set 4500");
            server.runCommand("tp @a "+x+" 66 "+z+" 0 8");
            client.waitFor(mc->mc.player!=null&&Math.abs(mc.player.getX()-x)<2&&mc.level.hasChunk(x>>4,z>>4),2400);
            client.waitTicks(180);
            var target=server.computeOnServer(mc->{
                var l=mc.overworld();int y=l.getSeaLevel()-1;double best=-1;int[] result=new int[0];
                for(int dz=-36;dz<=36;dz+=6)for(int dx=-36;dx<=36;dx+=6){
                    var p=new BlockPos(x+dx,y,z+dz);
                    if(!l.isLoaded(p)||!OceanSwellWorld.marine(l,p)||!l.getFluidState(p).is(FluidTags.WATER)||!l.getBlockState(p.above()).isAir())continue;
                    boolean broad=true;for(int a=-4;a<=4;a+=4)for(int b=-4;b<=4;b+=4)
                        broad&=l.getFluidState(p.offset(a,0,b)).is(FluidTags.WATER);
                    if(!broad)continue;
                    double h=0;for(int t=0;t<500;t+=12)h=Math.max(h,OceanSwellWorld.serverHeight(l,p.getX()+0.5,p.getZ()+0.5,l.getGameTime()+t));
                    if(h>best){best=h;result=new int[]{p.getX(),p.getZ(),y};}
                }System.out.println("ENTITY SURVEY predicted peak="+best);return result;
            });
            if(target.length==0)throw new IllegalStateException("No marine test site");
            double bx=target[0]+0.5,bz=target[1]+0.5,by=target[2]+0.6;
            System.out.println("ENTITY SWELL test site="+bx+","+by+","+bz);
            server.runCommand("tp @a "+bx+" 65 "+bz+" 0 10");
            client.waitFor(mc->OceanSwellAnimation.renderedQuads()>100,1200);client.waitTicks(65);
            // Choose a real approaching crest after loading, rather than letting a
            // dropped item drift away before the randomly timed crest arrives.
            var crest=server.computeOnServer(mc->{
                var l=mc.overworld();long t=l.getGameTime();double best=-1;double[] out=null;
                for(int dz=-14;dz<=14;dz+=2)for(int dx=-14;dx<=14;dx+=2){
                    double xx=bx+dx,zz=bz+dz;var p=BlockPos.containing(xx,by,zz);
                    if(!l.isLoaded(p)||!OceanSwellWorld.marine(l,p)||!l.getFluidState(p).is(FluidTags.WATER))continue;
                    double now=OceanSwellWorld.serverHeight(l,xx,zz,t);
                    double next=OceanSwellWorld.serverHeight(l,xx,zz,t+8);
                    double later=OceanSwellWorld.serverHeight(l,xx,zz,t+16);
                    double score=now+next*2+later;
                    if(score>best){best=score;out=new double[]{xx,zz,now,next,later};}
                }return out;
            });
            if(crest==null)throw new IllegalStateException("No crest test site");
            System.out.println("ITEM CREST site="+crest[0]+","+crest[1]+" forecast="+crest[2]+","+crest[3]+","+crest[4]);
            server.runCommand("summon minecraft:item "+crest[0]+" "+by+" "+crest[1]+" {Item:{id:\"minecraft:diamond\",count:1},PickupDelay:32767,Tags:[\"swell-item\"]}");
            server.runCommand("summon minecraft:pig "+(bx-1)+" "+by+" "+bz+" {Invulnerable:1b,Tags:[\"swell-mob\"]}");
            server.runCommand("summon minecraft:oak_boat "+bx+" "+(by+0.3)+" "+(bz+3)+" {Tags:[\"swell-boat\"]}");
            server.runCommand("gamemode survival @a");server.runCommand("effect give @p minecraft:water_breathing 120 0 true");
            server.runCommand("tp @a "+bx+" "+by+" "+(bz-1)+" 0 10");
            client.runOnClient(mc->mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
            double[] low={999,999,999,999},high={-999,-999,-999,-999},peak={0,0,0,0},maxHorizontal={0,0,0,0};
            double[][] first=new double[4][2];
            var csv=new StringBuilder("tick,kind,x,y,z,wave,vx,vy,vz\n");
            int samples=0;
            for(int i=0;i<120;i++){
                client.waitTicks(4);
                var list=server.computeOnServer(mc->{
                    var l=mc.overworld();double[][] rows=new double[4][];
                    var player=l.players().getFirst();var v=player.getDeltaMovement();
                    rows[0]=new double[]{l.getGameTime(),player.getX(),player.getY(),player.getZ(),OceanSwellWorld.serverHeight(l,player.getX(),player.getZ(),l.getGameTime()),v.x,v.y,v.z};
                    for(var e:l.getAllEntities()){
                        var tags=e.entityTags();int k=tags.contains("swell-mob")?1:tags.contains("swell-item")?2:tags.contains("swell-boat")?3:-1;
                        if(k<0)continue;var d=e.getDeltaMovement();
                        rows[k]=new double[]{l.getGameTime(),e.getX(),e.getY(),e.getZ(),OceanSwellWorld.serverHeight(l,e.getX(),e.getZ(),l.getGameTime()),d.x,d.y,d.z};
                    }return rows;
                });
                for(int k=0;k<4;k++){var r=list[k];if(r==null)throw new IllegalStateException("missing entity "+k);
                    if(i==0){first[k][0]=r[1];first[k][1]=r[3];}
                    low[k]=Math.min(low[k],r[2]);high[k]=Math.max(high[k],r[2]);peak[k]=Math.max(peak[k],r[4]);
                    maxHorizontal[k]=Math.max(maxHorizontal[k],Math.hypot(r[1]-first[k][0],r[3]-first[k][1]));
                    csv.append(String.format(Locale.ROOT,"%.0f,%d,%.4f,%.4f,%.4f,%.4f,%.4f,%.4f,%.4f%n",r[0],k,r[1],r[2],r[3],r[4],r[5],r[6],r[7]));}
                samples++;
                if(i%30==0){System.out.println("ENTITY SAMPLE "+i+" player="+list[0][2]+" mob="+list[1][2]+" item="+list[2][2]+" boat="+list[3][2]+" h="+list[0][4]);shot(client,root,"entity-"+i);}
            }
            try{Files.writeString(root.resolve("entities.csv"),csv);}catch(Exception e){throw new RuntimeException(e);}
            for(int k=0;k<4;k++)System.out.println("ENTITY RESULT kind="+k+" samples="+samples+" yMin="+low[k]+" yMax="+high[k]+" peak="+peak[k]+" horizontal="+maxHorizontal[k]);
            for(int k=0;k<4;k++)if(peak[k]<0.6||high[k]-low[k]<0.25||maxHorizontal[k]<0.1)throw new IllegalStateException("Insufficient wave response for kind "+k);
            System.out.println("ALPHA PASS swell-entities");
        }
    }
    static void shot(ClientGameTestContext client,Path root,String name){
        client.runOnClient(mc->Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(),image->{
            try(image){image.writeToFile(root.resolve(name+".png"));}catch(Exception e){throw new RuntimeException(e);}
        }));
    }
}
