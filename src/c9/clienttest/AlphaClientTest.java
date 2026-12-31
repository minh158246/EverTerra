package everterra.alpha;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.*;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import java.nio.file.Path;
import java.util.Set;
import com.everterra.next.c9.*;
import net.minecraft.world.level.GameType;
import java.util.concurrent.CompletableFuture;

public final class AlphaClientTest implements FabricClientGameTest {
 static void check(boolean ok,String msg){if(!ok)throw new IllegalStateException(msg);}
 static void shot(ClientGameTestContext c,String name){var f=new CompletableFuture<Void>();c.runOnClient(mc->Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(),img->{try(img){img.writeToFile(Path.of(name));f.complete(null);}catch(Exception e){f.completeExceptionally(e);}}));c.waitFor(mc->f.isDone(),200);f.join();}

 record ReviewSpot(BlockPos center,double angle,double distance,double height,double target){}
 record ReviewFrame(byte[] rgba,int width,int height){}
 static ReviewFrame frame(ClientGameTestContext c){
     var f=new CompletableFuture<ReviewFrame>();
     c.runOnClient(mc->Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(),img->{
         try(img){
             int w=img.getWidth(),h=img.getHeight();
             var raw=img.getPixelBytes();raw.rewind();
             check(raw.remaining()==w*h*4,"review RGBA dimensions");
             byte[] b=new byte[raw.remaining()];raw.get(b);f.complete(new ReviewFrame(b,w,h));
         }catch(Throwable e){f.completeExceptionally(e);}
     }));
     c.waitFor(mc->f.isDone(),200);return f.join();
 }
 static double[] orbit(ReviewSpot sp,double t){
     double a=sp.angle()+(-.32+.64*t),r=sp.distance()*(1.04-.08*t);
     double cx=Math.cos(a)*r,cz=Math.sin(a)*r;
     var q=sp.center();
     return new double[]{q.getX()+.5+cx,q.getY()+sp.height()+1.5*Math.sin(Math.PI*t),q.getZ()+.5+cz,
         Math.toDegrees(Math.atan2(cx,-cz)),Math.toDegrees(Math.atan2(sp.height()+1.5*Math.sin(Math.PI*t)-sp.target(),r))};
 }
 static void jump(TestServerContext server,double[] v){
     server.computeOnServer(s->{
         var l=s.overworld();var p=l.players().getFirst();
         check(p.teleportTo(l,v[0],v[1],v[2],Set.of(),(float)v[3],(float)v[4],false),"review teleport");
         return true;
     });
 }
 static void nature(ClientGameTestContext c,TestServerContext server){
    server.runCommand("gamerule minecraft:send_command_feedback false");server.runCommand("gamemode spectator @a");
    for(int id:new int[]{7,9,1,5,8,2,4,3,6,0}){
        for(int mode=0;mode<2;mode++){
            boolean close=mode==1;
            var a=server.computeOnServer(s->{
                var l=s.overworld();var q=C9NatureClientProbe.camera(l,id,close);var p=l.players().getFirst();
                check(p.teleportTo(l,q.x(),q.y(),q.z(),Set.of(),q.yaw(),q.pitch(),false),"nature camera "+id);return q;
            });
            c.waitFor(mc->mc.player!=null&&mc.player.distanceToSqr(a.x(),a.y(),a.z())<5&&!mc.level.getBlockState(a.probe()).isAir(),2400);
            c.waitTicks(close?60:110);
            shot(c,"nature-"+(close?"ground":"landscape")+"-"+id+".png");
        }
        System.out.println("C9 NATURE CLIENT VIEW "+id);
    }
    System.out.println("C9 NATURE CLIENT PASS 10 realms");
 }
 static String overlay(net.minecraft.client.Minecraft mc){
    try{
        var field=net.minecraft.client.gui.Hud.class.getDeclaredField("overlayMessageString");
        field.setAccessible(true);
        var text=(net.minecraft.network.chat.Component)field.get(mc.gui.hud);
        return text==null?"":text.getString();
    }catch(ReflectiveOperationException e){throw new IllegalStateException(e);}
 }
 static void compass(ClientGameTestContext c,TestServerContext server){
    var hand=net.minecraft.world.InteractionHand.MAIN_HAND;
    var before=server.computeOnServer(s->{
        var p=s.overworld().players().getFirst();
        p.setItemInHand(hand,new net.minecraft.world.item.ItemStack(C9.COMPASS));
        return p.blockPosition();
    });
    c.waitFor(mc->mc.player.getMainHandItem().is(C9.COMPASS),300);
    for(boolean crouched:new boolean[]{true,false}){
        try{
            c.runOnClient(mc->mc.options.keyShift.setDown(crouched));
            c.waitTicks(15);
            check(server.computeOnServer(s->s.overworld().players().getFirst().isShiftKeyDown())==crouched,"compass posture");
            c.runOnClient(mc->mc.gameMode.useItem(mc.player,hand));
            // The previous altar notification starts with the same task title.
            // Wait for the compass packet, including the actual direction and distance.
            c.waitFor(mc->crouched?overlay(mc).matches("Waystation supplies.* [NSEW]{1,3} [0-9]+ blocks.*")
                :overlay(mc).startsWith("World Tree "),300);
            String result=c.computeOnClient(AlphaClientTest::overlay);
            check(!crouched||result.contains(" blocks"),"missing bearing "+result);
            check(server.computeOnServer(s->s.overworld().players().getFirst().blockPosition().equals(before)),"compass moved player");
            System.out.println("C9 NORN INPUT PASS sneak="+crouched+" "+result);
        }finally{c.runOnClient(mc->mc.options.keyShift.setDown(false));}
    }
 }
 static void expeditions(ClientGameTestContext c,TestServerContext server){
    server.runCommand("gamerule minecraft:send_command_feedback false");
    server.runCommand("gamemode spectator @a");
    // Finish beside the Midgard trial so the Survival player never has to
    // wait for another long teleport into a cold chunk after the photo tour.
    boolean treeProbe=Boolean.getBoolean("c9.bearerTest");
    int[] tour=treeProbe?new int[]{2}:new int[]{7,9,1,5,8,4,3,6,0,2};
    for(int id:tour){
        for(int inside=0;inside<2;inside++){
            var interior=inside==1;
            long started=System.nanoTime();
            var a=server.computeOnServer(s->{
                var l=s.overworld();var p=l.players().getFirst();
                var q=interior?C9ExpeditionClientProbe.interior(l,id):C9ExpeditionClientProbe.exterior(l,id);
                check(p.teleportTo(l,q.x(),q.y(),q.z(),Set.of(),q.yaw(),q.pitch(),false),"expedition camera "+id);
                return q;
            });
            c.waitFor(mc->mc.player!=null&&mc.player.distanceToSqr(a.x(),a.y(),a.z())<5&&!mc.level.getBlockState(a.probe()).isAir(),2400);
            long arrived=System.nanoTime();
            c.waitTicks(inside==0?105:60);
            System.out.printf(java.util.Locale.ROOT,"C9 EXPEDITION ROUTE realm=%d interior=%s ackMs=%.1f settleMs=%.1f capped40=%d%n",
                id,interior,(arrived-started)/1e6,(System.nanoTime()-arrived)/1e6,c.computeOnClient(mc->mc.getFps()));
            if(interior)c.runOnClient(mc->{
                var eye=mc.player.getEyePosition();
                var ray=mc.level.clip(new net.minecraft.world.level.ClipContext(eye,eye.add(0,9,0),
                    net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,mc.player));
                check(mc.level.getBlockState(net.minecraft.core.BlockPos.containing(eye)).isAir()
                    &&ray.getType()==net.minecraft.world.phys.HitResult.Type.BLOCK
                    &&mc.level.getBlockState(ray.getBlockPos()).isSolidRender(),"expedition roof "+id+" "+ray);
                System.out.println("C9 INTERIOR ROOF PASS realm="+id+" roof="+ray.getBlockPos());
            });
            shot(c,"expedition-"+(interior?"interior":"exterior")+"-"+id+".png");
        }
        System.out.println("C9 EXPEDITION CLIENT VIEW "+id);
        if(Boolean.getBoolean("c9.portraits")){
            var pair=server.computeOnServer(s->C9NatureClientProbe.portrait(s.overworld(),id));
            c.waitFor(mc->C9NatureClientProbe.synced(mc.level,pair,id)&&mc.player.distanceToSqr(Vec3.atCenterOf(pair.floor()))<40,1600);
            c.waitTicks(35);
            c.runOnClient(mc->{
                for(String path:new String[]{pair.asset(),"villager/type/realm_"+id}){
                    var texture=Identifier.parse("everterra_c9:textures/entity/"+path+".png");
                    check(mc.getResourceManager().getResource(texture).isPresent(),"missing "+texture);
                }
            });
            shot(c,"residents-"+id+".png");
            server.computeOnServer(s->{var l=s.overworld();l.getEntity(pair.predator()).discard();l.getEntity(pair.resident()).discard();return true;});
            System.out.println("C9 PORTRAIT PASS realm="+id+" "+pair.asset());
        }
    }
    // A real client interaction packet for the Midgard survey, not direct invocation of the server helper.
    server.computeOnServer(s->{C9ExpeditionClientProbe.enableSurvivalTest(s.overworld());return true;});
    server.runCommand("gamemode survival @a");
    for(int station:new int[]{0,1,2,-1}){
        var a=server.computeOnServer(s->{
            var l=s.overworld();var p=l.players().getFirst();var q=C9ExpeditionClientProbe.clickTarget(l,station);
            check(p.teleportTo(l,q.feet().getX()+.5,q.feet().getY(),q.feet().getZ()+.5,Set.of(),q.yaw(),24,false),"station approach");
            return q;
        });
        c.waitFor(mc->mc.player!=null&&mc.player.blockPosition().equals(a.feet())&&!mc.level.getBlockState(a.stone()).isAir(),1600);
        c.waitTicks(12);
        c.runOnClient(mc->{
            var hit=Vec3.atCenterOf(a.stone()).add(a.face().getStepX()*.499,0,a.face().getStepZ()*.499);
            mc.gameMode.useItemOn(mc.player,net.minecraft.world.InteractionHand.MAIN_HAND,new net.minecraft.world.phys.BlockHitResult(hit,a.face(),a.stone(),false));
        });
        int expected=station==0?1:station==1?3:station==2?7:127;
        boolean accepted=false;
        for(int n=0;n<30&&!accepted;n++){c.waitTicks(4);accepted=server.computeOnServer(s->C9ExpeditionClientProbe.progress(s.overworld())==expected);}
        check(accepted,"native expedition interaction packet "+station);
    }
    System.out.println("C9 EXPEDITION CLIENT PACKET PASS real station/altar clicks");
    compass(c,server);
    var walk=server.computeOnServer(s->C9ExpeditionClientProbe.walkStart(s.overworld()));
    c.waitFor(mc->mc.player!=null&&mc.player.distanceToSqr(walk.x(),walk.y(),walk.z())<2,1600);
    try{
        c.runOnClient(mc->mc.options.keyUp.setDown(true));
        c.waitTicks(85);
    }finally{c.runOnClient(mc->mc.options.keyUp.setDown(false));}
    check(c.computeOnClient(mc->mc.player.isAlive()&&Math.abs(mc.player.getZ()-walk.z())>=4&&mc.player.getY()<=walk.y()-3),"actual survival stair descent");
    System.out.println("C9 EXPEDITION CLIENT WALK PASS native movement down stairs");
    System.out.println(treeProbe?"C9 BEARER MIDGARD PLAY PASS":"C9 EXPEDITION CLIENT PASS 10 realms");
 }
 static void review(ClientGameTestContext c,TestServerContext server,String group){
     check(java.util.List.of("land","branch","legacy-small","legacy-medium","legacy-large","legacy-great").contains(group),"review group");
     server.runCommand("gamerule minecraft:send_command_feedback false");
     server.runCommand("gamemode spectator @a");
     final int scale=group.startsWith("legacy-")?java.util.List.of("small","medium","large","great").indexOf(group.substring(7)):0;
     final int frames=48,fps=12;
     java.io.OutputStream sink=null; Process encoder=null;int width=0,height=0,total=0;
     try(var timeline=java.nio.file.Files.newBufferedWriter(Path.of("review-"+group+"-timeline.csv"))){
        timeline.write("realm,first_frame,frames,center_x,center_y,center_z\n");
        for(int id=0;id<10;id++){
            final int i=id;
            var sp=server.computeOnServer(s->{
                var l=s.overworld();var w=C9World.of(l);
                if(group.equals("branch")){
                    int d=C9BranchDistricts.siteRadius(i,1);
                    var q=w.node(i).offset(C9BranchDistricts.siteX(i,2,1),
                        C9BranchDistricts.sectionY(i,d)+4,C9BranchDistricts.siteZ(i,2,1));
                    double a=2*Math.TAU/C9BranchDistricts.arms(i)+TreeScale.bend(i,d);
                    return new ReviewSpot(q,a+.5,29,40,5);
                }
                var site=group.equals("land")?w.fields.in(i).getFirst():
                    w.sites.all().stream().filter(p->p.id()==i&&p.scale()==C9Sites.Scale.values()[scale]).findFirst().orElseThrow();
                var q=w.node(i).offset(site.x(),site.y(),site.z());
                int vx=site.v(1,0),vz=site.v(0,1),ux=site.u(1,0),uz=site.u(0,1);
                double a=Math.atan2(-vz+.5*uz,-vx+.5*ux);
                if(group.equals("land"))return new ReviewSpot(q,a, i==4||i==5?23:19, i==4?33:i==5?26:19,i==4||i==5?11:5);
                int r=site.radius();
                return new ReviewSpot(q,a,Math.max(11,r*1.25+6),Math.max(12,r*.9+14),Math.max(3,r*.32));
            });
            var first=orbit(sp,0);jump(server,first);
            c.waitFor(mc->mc.player!=null&&mc.player.distanceToSqr(first[0],first[1],first[2])<4
                &&!mc.level.getBlockState(sp.center()).isAir(),2400);
            c.waitTicks(90);
            int start=total;
            for(int k=0;k<frames;k++){
                double[] v=orbit(sp,k/(double)(frames-1));
                // Move the actual spectator camera along a small, smooth native path.
                // Client sends normal spectator movement; repair any position correction.
                c.runOnClient(mc->{mc.player.setPos(v[0],v[1],v[2]);mc.player.setYRot((float)v[3]);mc.player.setXRot((float)v[4]);});
                c.waitTicks(1);
                if(!c.computeOnClient(mc->mc.player.distanceToSqr(v[0],v[1],v[2])<4)){
                    jump(server,v);c.waitFor(mc->mc.player.distanceToSqr(v[0],v[1],v[2])<4,400);
                }
                var f=frame(c);
                if(encoder==null){
                    width=f.width();height=f.height();
                    encoder=new ProcessBuilder("C:/ffmpeg/bin/ffmpeg.exe","-y","-v","error","-f","rawvideo","-pix_fmt","rgba",
                         "-s",width+"x"+height,"-r",""+fps,"-i","pipe:0","-an","-c:v","libx264","-preset","ultrafast",
                         "-crf","20","-threads","2","-pix_fmt","yuv420p","-movflags","+faststart","review-"+group+"-native.mp4")
                         .redirectError(Path.of("review-"+group+"-encoder.log").toFile()).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
                    sink=new java.io.BufferedOutputStream(encoder.getOutputStream(),1<<20);
                }
                check(f.width()==width&&f.height()==height,"review framebuffer changed");
                sink.write(f.rgba());total++;
            }
            timeline.write(i+","+start+","+frames+","+sp.center().getX()+","+sp.center().getY()+","+sp.center().getZ()+"\n");
            timeline.flush();
            System.out.println("C9 REVIEW CLIP group="+group+" realm="+i+" frames="+frames+" center="+sp.center());
        }
        sink.close();sink=null;
        check(encoder.waitFor(80,java.util.concurrent.TimeUnit.SECONDS)&&encoder.exitValue()==0,"review encoder failed");
        check(total==480&&java.nio.file.Files.size(Path.of("review-"+group+"-native.mp4"))>10000,"review frames missing");
        System.out.println("C9 REVIEW PASS "+group+" frames="+total+" fps="+fps+" size="+width+"x"+height);
     }catch(Exception e){throw new RuntimeException("C9 native review "+group,e);}
     finally{
        if(sink!=null)try{sink.close();}catch(Exception ignored){}
        if(encoder!=null&&encoder.isAlive())encoder.destroy();
     }
 }

 static void frontierRoute(ClientGameTestContext c,TestSingleplayerContext world){
     var server=world.getServer();
     boolean enabled=server.computeOnServer(s->C9World.of(s.overworld()).state.get("outerRealmsV1",0)==1);
     check(enabled,"expected integrated Frontier");
     server.runCommand("gamemode spectator @a");
     int[] path=server.computeOnServer(s->{
         var w=C9World.of(s.overworld());
         for(int z=-4096;z<-3500;z+=24){
             boolean valid=true;
             for(int x=8192;x<=8256;x+=32)for(int id:new int[]{2,4,5}){
                 int h=Frontier.relativeHeight(w,id,x,z);
                 var site=Frontier.siteAt(id,x,z);
                 if(h== -999||(site!=null&&site.distance(x,z)<=site.radius()+5)){valid=false;break;}
             }
             if(valid)return new int[]{8192,z};
         }
         throw new IllegalStateException("no common route");
     });
     int step=0;
     for(int[] stop:new int[][]{{2,0},{2,32},{2,64},{4,64},{5,64},{2,64}}){
         int id=stop[0],x=path[0]+stop[1],z=path[1];
         var floor=server.computeOnServer(s->{var w=C9World.of(s.overworld());return w.node(id).offset(x,Frontier.relativeHeight(w,id,x,z),z);});
         var upper=server.computeOnServer(s->{var w=C9World.of(s.overworld());return w.node(4).offset(x,Frontier.relativeHeight(w,4,x,z)-1,z);});
         var eye=floor.above(id==5?52:25);
         long t=System.nanoTime();
         server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();return p.teleportTo(l,eye.getX()+.5,eye.getY(),eye.getZ()+.5,Set.of(),90,52,false);});
         c.waitFor(mc->mc.player.blockPosition().equals(eye)&&mc.level.hasChunkAt(floor)
                 &&mc.level.getBlockState(floor.below()).is(C9Materials.STRATA[id]),2400);
         double arrival=(System.nanoTime()-t)/1e6;
         c.waitTicks(70);
         if(step==2)check(c.computeOnClient(mc->mc.level.getBlockState(upper).isAir()),"upper tier premature");
         if(step==5)check(c.computeOnClient(mc->mc.level.getBlockState(upper).is(C9Materials.STRATA[4])),"tier lost");
         shot(c,"outer-"+step+".png");
         System.out.printf(java.util.Locale.ROOT,"C9 OUTER lab=true step=%d layer=%d ackMs=%.1f totalMs=%.1f fps=%d%n",
             step++,id,arrival,(System.nanoTime()-t)/1e6,c.computeOnClient(mc->mc.getFps()));
     }
     System.out.println("C9 FRONTIER ROUTE PASS lab=true");
 }
 static void outerSites(ClientGameTestContext c,TestSingleplayerContext world){
     var server=world.getServer();
     server.runCommand("gamerule minecraft:send_command_feedback false");
     server.runCommand("gamerule minecraft:spawn_mobs false");
     server.runCommand("gamemode spectator @a");
     for(int i:new int[]{2,4,5,1,3,6,7,8,9}){
         var site=server.computeOnServer(s->{var w=C9World.of(s.overworld());return Frontier.findSite(w,i,8192,-4096);});
         check(site!=null,"missing outer landmark "+i);
         var center=server.computeOnServer(s->C9World.of(s.overworld()).node(i).offset(site.x(),site.y(),site.z()));
         int d=site.radius()+9,dx=site.turn()==1?d:site.turn()==3?-d:0,dz=site.turn()==0?-d:site.turn()==2?d:0;
         var eye=center.offset(dx,Math.min(35,site.radius()+15),dz);
         float yaw=site.turn()==3?-90:site.turn()*90;
         server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();return p.teleportTo(l,eye.getX()+.5,eye.getY(),eye.getZ()+.5,Set.of(),yaw,32,false);});
         c.waitFor(mc->mc.player.blockPosition().equals(eye)&&mc.level.hasChunkAt(center)&&!mc.level.getBlockState(center).isAir(),2400);
         c.waitTicks(120);
         check(c.computeOnClient(mc->!mc.level.getBlockState(center).isAir()),"outer site vanished "+i);
         shot(c,"outer-site-"+i+".png");
         System.out.println("C9 OUTER SITE VIEW PASS "+i+" "+site.kind()+" radius="+site.radius()+" center="+center);
     }
     System.out.println("C9 OUTER SITES PASS 9");
 }
 static int markerPixels(ReviewFrame f){
     int n=0;
     for(int y=f.height()/3;y<2*f.height()/3;y++)for(int x=f.width()/3;x<2*f.width()/3;x++){
         int k=4*(y*f.width()+x);
         int r=f.rgba()[k]&255,g=f.rgba()[k+1]&255,b=f.rgba()[k+2]&255;
         if(r>=16&&b>=16&&g<r*.70&&g<b*.70&&r-g>=8&&b-g>=8)n++;
     }
     return n;
 }
 static void skyIsolation(ClientGameTestContext c,TestSingleplayerContext world){
     var server=world.getServer();
     server.runCommand("gamemode spectator @a");
     var marker=server.computeOnServer(s->{
         var w=C9World.of(s.overworld());
         return w.node(1).offset(400,768+16,333);
     });
     var below=marker.below(24);var above=marker.below(12);
     var material=Blocks.CONCRETE.magenta();
     server.computeOnServer(s->{
         var l=s.overworld();var p=l.players().getFirst();
         return p.teleportTo(l,below.getX()+.5,below.getY(),below.getZ()+.5,Set.of(),0,-90,false);
     });
     c.waitFor(mc->mc.player.blockPosition().equals(below)&&mc.level.hasChunkAt(marker),2400);
     server.computeOnServer(s->{
         var l=s.overworld();
         for(int x=-4;x<=4;x++)for(int z=-4;z<=4;z++){
             var at=marker.offset(x,0,z);
             l.getChunkAt(at);l.setBlockAndUpdate(at,material.defaultBlockState());
         }
         return true;
     });
     c.waitFor(mc->mc.level.getBlockState(marker).is(material),1200);
     c.waitTicks(90);
     check(c.computeOnClient(mc->!com.everterra.next.client.C9Horizon.sectionVisible(mc.level,mc.gameRenderer.mainCamera().position(),(marker.getY()>>4)<<4)),"foreign marker predicate");
     shot(c,"isolation-foreign-hidden.png");
     int hidden=markerPixels(frame(c));
     server.computeOnServer(s->{
         var l=s.overworld();var p=l.players().getFirst();
         return p.teleportTo(l,above.getX()+.5,above.getY(),above.getZ()+.5,Set.of(),0,-90,false);
     });
     c.waitFor(mc->mc.player.blockPosition().equals(above),1200);
     c.waitTicks(90);
     check(c.computeOnClient(mc->com.everterra.next.client.C9Horizon.sectionVisible(mc.level,mc.gameRenderer.mainCamera().position(),(marker.getY()>>4)<<4)),"same sky band marker predicate");
     shot(c,"isolation-same-visible.png");
     int visible=markerPixels(frame(c));
     check(visible>250&&hidden<Math.max(40,visible/30),"render isolation marker hidden="+hidden+" visible="+visible);
     server.computeOnServer(s->{var l=s.overworld();for(int x=-4;x<=4;x++)for(int z=-4;z<=4;z++)l.setBlockAndUpdate(marker.offset(x,0,z),Blocks.AIR.defaultBlockState());return true;});
     System.out.println("C9 SKY ISOLATION RENDER PASS foreignPixels="+hidden+" sameBandPixels="+visible);
 }
 // Frame-to-frame intervals in the native renderer, without screenshot readback.
 // All capture state belongs to the render thread; a new sample starts at each vista.
 private static final java.util.ArrayList<Long> bearerIntervals=new java.util.ArrayList<>();
 private static long lastBearerFrame=0;
 private static boolean captureBearerFrames=false;
 static void bearerPerfRegister(){
     net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents.COLLECT_SUBMITS.register(ctx->{
         if(!captureBearerFrames)return;
         long now=System.nanoTime();
         if(lastBearerFrame!=0&&bearerIntervals.size()<10000)bearerIntervals.add(now-lastBearerFrame);
         lastBearerFrame=now;
     });
 }
 static void bearerPerfCapture(ClientGameTestContext c,int view){
     c.runOnClient(mc->{bearerIntervals.clear();lastBearerFrame=0;captureBearerFrames=true;});
     c.waitTicks(100);
     var values=c.computeOnClient(mc->{captureBearerFrames=false;return bearerIntervals.stream().mapToLong(Long::longValue).sorted().toArray();});
     check(values.length>=5,"insufficient bearer frame samples view="+view);
     double avg=java.util.Arrays.stream(values).average().orElseThrow()/1e6;
     double p95=values[Math.min(values.length-1,(int)Math.ceil(values.length*.95)-1)]/1e6;
     double p99=values[Math.min(values.length-1,(int)Math.ceil(values.length*.99)-1)]/1e6;
     long over50=java.util.Arrays.stream(values).filter(v->v>50_000_000L).count();
     long over100=java.util.Arrays.stream(values).filter(v->v>100_000_000L).count();
     System.out.printf(java.util.Locale.ROOT,"C9 BEARER PERF view=%d frames=%d meanMs=%.2f p95Ms=%.2f p99Ms=%.2f over50=%d over100=%d%n",view,values.length,avg,p95,p99,over50,over100);
 }
 static int[] bearerNear(int realm){
     var v=RealmBearer.LIMBS.get(7*realm).at(.52);
     int bx=(int)Math.round(v.x),bz=(int)Math.round(v.z),by=(int)Math.round(v.y);
     return new int[]{bx+15,by+97,bz-12,bx-27,by+78,bz-44};
 }
 static void bearer(ClientGameTestContext c,TestServerContext server){
    server.runCommand("gamemode spectator @a");
    server.runCommand("gamerule minecraft:send_command_feedback false");
    var center=server.computeOnServer(s->{
        var w=C9World.of(s.overworld());
        check(w.realmBearer,"fresh tree stamp");
        return new BlockPos(w.tree.x(),w.layout.settings.c9_y_origin_offset(),w.tree.z());
    });
    // Spectator-only diagnostic overview. Normal band isolation is restored
    // before all local photos, including the physical shell test.
    var trunk=RealmBearer.LIMBS.get(14);
    var v=trunk.at(.52);
    int bx=(int)Math.round(v.x),bz=(int)Math.round(v.z);
    int[][] eyes={{0,6340,15100,0,6230,0},{4550,3420,3110,1080,2900,810},
        {bx+15,(int)v.y+97,bz-12,bx-27,(int)v.y+78,bz-44},{-960,6310,2600,-1610,5890,1090},
        {2660,14130,2730,0,14030,0}};
    boolean perf=Boolean.getBoolean("c9.bearerPerf");
    if(perf){
        var extended=java.util.Arrays.copyOf(eyes,eyes.length+2);
        extended[eyes.length]=bearerNear(5);extended[eyes.length+1]=bearerNear(9);eyes=extended;
        c.runOnClient(mc->bearerPerfRegister());
    }
    for(int i=0;i<eyes.length;i++){
        var q=eyes[i];boolean overview=i==0;
        System.setProperty("c9.auditOverview",String.valueOf(overview));
        double dx=q[3]-q[0],dz=q[5]-q[2];
        float yaw=(float)Math.toDegrees(Math.atan2(-dx,dz)),pitch=(float)-Math.toDegrees(Math.atan2(q[4]-q[1],Math.hypot(dx,dz)));
        var eye=center.offset(q[0],q[1],q[2]);
        long t=System.nanoTime();
        server.computeOnServer(s->{
            var l=s.overworld();var p=l.players().getFirst();
            check(p.teleportTo(l,eye.getX()+.5,eye.getY(),eye.getZ()+.5,Set.of(),yaw,pitch,false),"bearer camera");
            C9View.send(C9World.of(l),p,0);return true;
        });
        c.waitFor(mc->mc.player!=null&&mc.player.distanceToSqr(Vec3.atCenterOf(eye))<4
            &&com.everterra.next.client.C9Horizon.hasBearer(mc.level),2400);
        long arrival=System.nanoTime();
        if(i==2){
            var sample=server.computeOnServer(s->{
                var l=s.overworld();int hits=0;
                BlockPos top=null;
                for(int k=170;k>=-170;k--){
                    var p=center.offset(bx,(int)v.y+k,bz);
                    var b=l.getBlockState(p);
                    if(b.is(C9.BARK)||b.is(C9.SAPWOOD)){if(top==null)top=p;hits++;}
                }
                check(top!=null&&hits>=4&&hits<140,"hollow bough "+hits);
                System.out.println("C9 BEARER SERVER SHELL PASS hits="+hits+" at="+top);
                return top;
            });
            c.waitFor(mc->mc.level.getBlockState(sample).is(C9.BARK)||mc.level.getBlockState(sample).is(C9.SAPWOOD),1800);
            System.out.println("C9 BEARER CLIENT BARK PASS "+sample);
        }
        c.waitTicks(overview?235:110);
        if(perf){c.waitTicks(80);bearerPerfCapture(c,i);}
        shot(c,"bearer-"+i+".png");
        System.out.printf(java.util.Locale.ROOT,"C9 BEARER FRAME view=%d overview=%s ackMs=%.1f capped40=%d%n",
            i,overview,(arrival-t)/1e6,c.computeOnClient(mc->mc.getFps()));
    }
    System.clearProperty("c9.auditOverview");
    System.out.println("C9 BEARER CLIENT PASS");
 }
 @Override public void runTest(ClientGameTestContext c){
  var key=ResourceKey.create(Registries.WORLD_PRESET,Identifier.parse("everterra_next:nine_heavens"));
  c.runOnClient(mc->{mc.options.renderDistance().set(Boolean.getBoolean("c9.bearerPerf")?4:System.getProperty("c9.reviewGroup")!=null?4:Boolean.getBoolean("c9.exteriors")?4:(Boolean.getBoolean("c9.land")||Boolean.getBoolean("c9.expeditions")||Boolean.getBoolean("c9.nature")||Boolean.getBoolean("c9.outerSites"))?4:Boolean.getBoolean("c9.districts")?3:2);mc.options.simulationDistance().set(5);mc.options.enableVsync().set(false);mc.options.framerateLimit().set(Boolean.getBoolean("c9.bearerPerf")?60:40);if(Boolean.getBoolean("c9.auditLighting")||Boolean.getBoolean("c9.outerSites"))mc.options.cloudStatus().set(net.minecraft.client.CloudStatus.FAST);});
  try(var world=c.worldBuilder().setUseConsistentSettings(false).adjustSettings(s->{s.setName("Nine Heavens P144 isolated");s.setSeed(System.getProperty("c9.testSeed","42"));s.setGameMode(SelectedGameMode.CREATIVE);s.setAllowCommands(true);s.setWorldType(s.getNormalPresetList().stream().filter(e->e.preset().is(key)).findFirst().orElseThrow());}).create()){
   var server=world.getServer();c.waitFor(mc->mc.player!=null&&mc.level!=null,4800);
   check(c.computeOnClient(mc->mc.level.getMinY()==-2032&&mc.level.getMaxY()==14399&&mc.level.getHeight()==16432),"client dimension sync");
   check(c.computeOnClient(mc->{
       var sm=mc.getSoundManager();
       for(String name:java.util.List.of("ascension_charge","ascension_flow","ascension_arrive","ascension_cancel"))
           if(sm.getSoundEvent(Identifier.parse("everterra_c9:"+name))==null)return false;
       for(int i=0;i<=9;i++)if(sm.getSoundEvent(Identifier.parse("everterra_c9:realm_"+i))==null)return false;
       return true;
   }),"14 custom sound definitions");
   System.out.println("C9 CLIENT PASS all 14 custom sound events loaded");
   if(Boolean.getBoolean("c9.vista")||Boolean.getBoolean("c9.districts")||Boolean.getBoolean("c9.expeditions")||Boolean.getBoolean("c9.nature")||Boolean.getBoolean("c9.bearerTest"))server.runCommand("gamerule minecraft:send_command_feedback false");
   server.runCommand("time set 6000");server.runCommand("weather clear");server.runCommand("gamerule minecraft:spawn_mobs false");
   server.runCommand("execute as @a at @s run everterra c9 locate yggdrasil");
   if(Boolean.getBoolean("c9.isolationOnly")){skyIsolation(c,world);return;}
   if(Boolean.getBoolean("c9.bearerTest")){
       bearer(c,server);skyIsolation(c,world);expeditions(c,server);return;
   }
   if(Boolean.getBoolean("c9.nature")){nature(c,server);return;}
   if(Boolean.getBoolean("c9.expeditions")){expeditions(c,server);return;}
   if(Boolean.getBoolean("c9.outerSites")){outerSites(c,world);if(Boolean.getBoolean("c9.frontierRoute"))frontierRoute(c,world);skyIsolation(c,world);return;}
    if(Boolean.getBoolean("c9.frontierRoute")&&!Boolean.getBoolean("c9.vistaOnly")){frontierRoute(c,world);return;}
   String reviewGroup=System.getProperty("c9.reviewGroup");
   if(reviewGroup!=null){review(c,server,reviewGroup);return;}
   if(Boolean.getBoolean("c9.progressionVisual")){
      for(String name:java.util.List.of("materials","accessories","blocks","boss_rituals","armor")){
         c.runOnClient(mc->{
             var tab=net.minecraft.core.registries.BuiltInRegistries.CREATIVE_MODE_TAB.getValue(Identifier.parse("everterra_next:"+name));
             var screen=new net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen(mc.player,mc.player.connection.enabledFeatures(),true);
             mc.gui.setScreen(screen);
             var api=(net.fabricmc.fabric.api.client.creativetab.v1.FabricCreativeModeInventoryScreen)screen;
             api.setSelectedTab(tab);check(api.getSelectedTab()==tab,"actual tab "+name);
         });
         c.waitTicks(15);shot(c,"progression-"+name+".png");
      }
      c.runOnClient(mc->mc.gui.setScreen(null));
      // Native armor on the real player's body, front and rear, no invented render.
      check(server.computeOnServer(s->{
          var p=s.overworld().players().getFirst();
          var slots=new net.minecraft.world.entity.EquipmentSlot[]{net.minecraft.world.entity.EquipmentSlot.HEAD,net.minecraft.world.entity.EquipmentSlot.CHEST,net.minecraft.world.entity.EquipmentSlot.LEGS,net.minecraft.world.entity.EquipmentSlot.FEET};
          String[] ids={"owlcrest_helm","warborn_plate","divine_forged_greaves","talaria"};
          for(int i=0;i<slots.length;i++){
              var item=net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(Identifier.parse("everterra_next:"+ids[i]));
              p.setItemSlot(slots[i],new net.minecraft.world.item.ItemStack(item));
              if(!p.getItemBySlot(slots[i]).is(item))return false;
          }return true;
      }),"all four armor equipped");
      c.runOnClient(mc->mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT));
      c.waitTicks(25);shot(c,"progression-armor-front.png");
      c.runOnClient(mc->mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK));
      c.waitTicks(25);shot(c,"progression-armor-back.png");
      c.runOnClient(mc->mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
      server.runCommand("gamemode spectator @a");
      for(int id:new int[]{4,5,6,9}){
        var at=server.computeOnServer(s->{
            var l=s.overworld();var w=C9World.of(l);var p=l.players().getFirst();
            var q=w.sites.all().stream().filter(z->z.id()==id&&z.scale()==C9Sites.Scale.GREAT).findFirst().orElseThrow();
            var center=w.node(id).offset(q.x(),q.y(),q.z());
            int du=q.u(1,0),dz=q.u(0,1),vu=q.v(1,0),vz=q.v(0,1);
            var cache=center.offset(du+(q.radius()+3)*vu,1,dz+(q.radius()+3)*vz);
            double cx=vu*8+du*4,cz=vz*8+dz*4;
            float yaw=(float)Math.toDegrees(Math.atan2(cx,-cz));
            p.teleportTo(l,cache.getX()+.5+cx,cache.getY()+7,cache.getZ()+.5+cz,Set.of(),yaw,30f,false);
            return cache;
        });
        c.waitFor(mc->mc.level.getBlockState(at).is(Blocks.CHEST),2400);
        c.waitTicks(80);shot(c,"progression-cache-"+id+".png");
      }
      System.out.println("C9 PROGRESSION VISUAL PASS 5 inventory tabs, 2 armor views and 4 native caches");
      return;
   }
   if(Boolean.getBoolean("c9.districts")){
       server.runCommand("execute as @a at @s run c9 vista");
       c.waitFor(mc->mc.player.blockPosition().equals(new BlockPos(-14742,192,8712))
           &&mc.player.getAbilities().flying,2400);
       c.waitTicks(120);
       check(c.computeOnClient(mc->mc.level.getBlockState(mc.player.blockPosition()).isAir()
           &&Math.abs(mc.player.getYRot()-90)<1),"vista outside, looking west");
       shot(c,"outside-tree.png");
       System.out.println("C9 VISTA COMMAND PASS creative flight and orientation");
       server.runCommand("gamemode spectator @a");
       if(Boolean.getBoolean("c9.land")){
           for(int id:new int[]{3,2,5,4,1,6,7,8,9,0}){
               var site=server.computeOnServer(s->C9World.of(s.overworld()).fields.in(id).getFirst());
               var center=server.computeOnServer(s->C9World.of(s.overworld()).node(id).offset(site.x(),site.y(),site.z()));
               int vx=site.v(1,0),vz=site.v(0,1),ux=site.u(1,0),uz=site.u(0,1);
               var dest=center.offset(-site.radius()*vx,6,-site.radius()*vz);
               var loc=C9Approach.light(id);
               var lamp=center.offset(ux*loc.u()+vx*loc.v(),loc.height(),uz*loc.u()+vz*loc.v());
               int shore=id==5?-4:-5;
               var earth=center.offset(ux*5+vx*shore,0,uz*5+vz*shore);
               if(id==2)server.runCommand("gamerule minecraft:spawn_mobs true");
               server.runCommand("execute as @a at @s run c9 vista "+id);
               c.waitFor(mc->mc.player.blockPosition().equals(dest)&&mc.level.getBlockState(lamp).is(C9Materials.LANTERN[id])
                   &&mc.level.getBlockState(earth.below()).is(C9Materials.STRATA[id])
                   &&mc.level.getBlockState(earth).is(C9Materials.GROUND[id])
                   &&mc.level.getBlockState(dest.below(6)).is(C9Materials.MASONRY[id]),2400);
               int cx=ux*13-vx*22,cz=uz*13-vz*22;
               var eye=center.offset(cx,id==2?39:id==4?36:id==5?34:26,cz);
               float reviewPitch=(float)Math.toDegrees(Math.atan2(eye.getY()-center.getY()-(id==4||id==5?12:7),Math.hypot(cx,cz)));
               c.waitTicks(22);
               shot(c,"land-entry-"+id+".png");
               if(id==2){
                   var stand=center.offset(-ux*6-vx*13,1,-uz*6-vz*13);
                   server.computeOnServer(s->{
                       var l=s.overworld();var p=l.players().getFirst();
                       return p.teleportTo(l,stand.getX()+.5,stand.getY(),stand.getZ()+.5,Set.of(),
                           (float)Math.toDegrees(Math.atan2(ux*.35+vx,-.35*uz-vz)),1f,false);
                   });
                   c.waitFor(mc->mc.player.blockPosition().equals(stand),1200);
                    server.runCommand("gamemode creative @a");
                    c.waitTicks(160);
                   shot(c,"market-stall.png");
                   int vendors=server.computeOnServer(s->s.overworld().getEntitiesOfClass(
                       net.minecraft.world.entity.npc.villager.Villager.class,new net.minecraft.world.phys.AABB(center).inflate(32,7,32),
                       t->!t.getOffers().isEmpty()).size());
                   check(vendors==4,"market requires four active trading vendors: "+vendors);
                    System.out.println("C9 MARKET CLIENT PASS diameter="+(site.radius()*2+1)+" vendors="+vendors);
                    server.runCommand("gamemode spectator @a");
                   server.runCommand("gamerule minecraft:spawn_mobs false");
               }
               int viewBack=id==2?16:10;
               var close=center.offset(-vx*viewBack,1,-vz*viewBack);
               server.computeOnServer(s->{
                   var l=s.overworld();var p=l.players().getFirst();
                   return p.teleportTo(l,close.getX()+.5,close.getY()+.5,close.getZ()+.5,Set.of(),
                       (float)Math.toDegrees(Math.atan2(-(id==2?.07:.35)*ux-vx,(id==2?.07:.35)*uz+vz)),0f,false);
               });
               c.waitFor(mc->mc.player.blockPosition().equals(close),1200);
               c.waitTicks(42);
               shot(c,"material-"+id+".png");
               System.out.println("C9 MATERIAL VIEW "+id+" entrance");
               if(Boolean.getBoolean("c9.auditLighting")){
                   int foreign=((center.getY()+(id==9?-1536:1536))>>4)<<4;
                   check(c.computeOnClient(mc->com.everterra.next.client.C9Horizon.realmFor(mc.level,mc.gameRenderer.mainCamera().position())==id
                       &&!com.everterra.next.client.C9Horizon.sectionVisible(mc.level,mc.gameRenderer.mainCamera().position(),foreign)),"native foreign section predicate "+id);
                   c.runOnClient(mc->{mc.player.setXRot(-65f);});
                   c.waitTicks(20);shot(c,"sky-"+id+".png");
                   if(id==3){
                       var before=frame(c);
                       c.waitTicks(38);shot(c,"sky-3-motion-b.png");
                       var after=frame(c);int changed=0;
                       for(int yy=before.height()/7;yy<before.height()/2;yy++)for(int xx=before.width()/6;xx<5*before.width()/6;xx++){
                           int k=4*(yy*before.width()+xx);
                           int delta=Math.abs((before.rgba()[k]&255)-(after.rgba()[k]&255))+Math.abs((before.rgba()[k+1]&255)-(after.rgba()[k+1]&255))+Math.abs((before.rgba()[k+2]&255)-(after.rgba()[k+2]&255));
                           if(delta>35)changed++;
                       }
                       check(changed>400,"Taixu motion pixels "+changed);System.out.println("C9 TAIXU FRAMES PASS changed="+changed);
                   }
                   System.out.println("C9 SKY VISIBILITY PASS realm="+id+" foreignSection="+foreign);
               }
               server.computeOnServer(s->{
                   var l=s.overworld();var p=l.players().getFirst();
                   return p.teleportTo(l,eye.getX()+.5,eye.getY(),eye.getZ()+.5,Set.of(),
                       (float)Math.toDegrees(Math.atan2(cx,-cz)),reviewPitch,false);
               });
               c.waitFor(mc->mc.player.blockPosition().equals(eye)&&mc.level.getBlockState(center.offset(7,0,7)).isAir()==false
                   &&!mc.level.getBlockState(center.offset(-7,0,-7)).isAir()
                   &&!mc.level.getBlockState(center.offset(-7,0,7)).isAir()
                   &&!mc.level.getBlockState(center.offset(7,0,-7)).isAir(),1800);
               c.waitTicks(95);
               shot(c,"land-"+id+".png");
               System.out.println("C9 LAND VIEW "+id+" "+center+" locations="+server.computeOnServer(s->C9World.of(s.overworld()).fields.in(id).size()));
           }
           System.out.println("C9 LAND PASS");
           return;
       }
       for(int id:new int[]{2,4,5,6,8,9,7,3,1,0}){
           long start=System.nanoTime();
           if(id==2)server.runCommand("gamerule minecraft:spawn_mobs true");
           server.runCommand("c9 locate district "+id+" 2");
           var at=server.computeOnServer(s->{
               var l=s.overworld();var w=C9World.of(l);var p=l.players().getFirst();
               int d=C9BranchDistricts.siteRadius(id,1);
               var center=w.node(id).offset(C9BranchDistricts.siteX(id,2,1),
                   C9BranchDistricts.sectionY(id,d)+4,C9BranchDistricts.siteZ(id,2,1));
               double a=2*Math.TAU/C9BranchDistricts.arms(id)+TreeScale.bend(id,d);
               double cx=24*Math.cos(a)-16*Math.sin(a),cz=24*Math.sin(a)+16*Math.cos(a);
               float yaw=(float)Math.toDegrees(Math.atan2(cx,-cz));
               check(p.teleportTo(l,center.getX()+.5+cx,center.getY()+42,center.getZ()+.5+cz,
                   Set.of(),yaw,53,false),"district camera "+id);
               return center;
           });
           c.waitFor(mc->mc.player!=null&&mc.player.getBlockY()==at.getY()+42
               &&mc.level.getBlockState(at).getLightEmission()>0,2400);
           System.out.println("C9 ARRIVAL realm="+id+" centerVisibleMs="+(System.nanoTime()-start)/1_000_000);
           c.waitTicks(id==2?205:85);
           check(c.computeOnClient(mc->mc.level.getBlockState(at.above()).isAir()
               &&mc.level.getBlockState(at.above(2)).isAir()),"district center "+id);
           shot(c,"district-"+id+".png");
           server.computeOnServer(s->{
               var l=s.overworld();var w=C9World.of(l);var p=l.players().getFirst();
               int d=C9BranchDistricts.siteRadius(id,1);
               double axis=2*Math.TAU/C9BranchDistricts.arms(id)+TreeScale.bend(id,d);
               double cx=-22*Math.cos(axis),cz=-22*Math.sin(axis);
               float yaw=(float)Math.toDegrees(Math.atan2(cx,-cz));
               return p.teleportTo(l,at.getX()+.5+cx,at.getY()+6,at.getZ()+.5+cz,Set.of(),yaw,4,false);
           });
           c.waitFor(mc->mc.player.getBlockY()==at.getY()+6,1800);c.waitTicks(36);
           shot(c,"district-street-"+id+".png");
           if(id==2){
               var box=new net.minecraft.world.phys.AABB(at).inflate(32,6,32);
               int[] visitors=server.computeOnServer(s->{
                   var people=s.overworld().getEntitiesOfClass(net.minecraft.world.entity.npc.villager.Villager.class,box);
                   int jobs=0,buyers=0;
                   for(var person:people){
                       if(person.entityTags().contains("c9_vendor")&&!person.getOffers().isEmpty())jobs++;
                       if(person.entityTags().contains("c9_browse_bough_2"))buyers++;
                   }
                   return new int[]{jobs,buyers};
               });
               check(visitors[0]==4&&visitors[1]==2,"bough bazaar server population");
               var expected=server.computeOnServer(s->{
                   var l=s.overworld();var p=l.players().getFirst();
                   var people=l.getEntitiesOfClass(net.minecraft.world.entity.npc.villager.Villager.class,box);
                   var ids=new java.util.HashSet<java.util.UUID>();
                   for(var person:people){
                       if(person.entityTags().contains("c9_vendor")&&!person.getOffers().isEmpty() || person.entityTags().contains("c9_browse_bough_2")){
                           ids.add(person.getUUID());
                           System.out.println("C9 BAZAAR SERVER NPC "+person.getUUID()+" "+person.blockPosition());
                       }
                   }
                   check(p.teleportTo(l,at.getX()+.5,at.getY()+6,at.getZ()+.5,Set.of(),0,20,false),"bazaar central camera");
                   return ids;
               });
               check(expected.size()==6,"six distinct persistent market NPCs");
               c.waitFor(mc->mc.player!=null&&mc.player.distanceToSqr(at.getX()+.5,at.getY()+6,at.getZ()+.5)<4,800);
               // Check exact UUIDs from the centre, not an edge camera at the 3-chunk tracking boundary.
               c.waitFor(mc->mc.level.getEntitiesOfClass(net.minecraft.world.entity.npc.villager.Villager.class,box)
                   .stream().map(v->v.getUUID()).collect(java.util.stream.Collectors.toSet()).containsAll(expected),400);
               var visible=c.computeOnClient(mc->mc.level.getEntitiesOfClass(net.minecraft.world.entity.npc.villager.Villager.class,box)
                   .stream().map(v->v.getUUID()).collect(java.util.stream.Collectors.toSet()));
               System.out.println("C9 STREET MARKET vendors="+visitors[0]+" buyers="+visitors[1]+" client="+visible.size()+" matched="+expected.stream().filter(visible::contains).count());
               check(visible.containsAll(expected),"bough bazaar exact client population");
               shot(c,"district-market-center-2.png");
               server.runCommand("gamerule minecraft:spawn_mobs false");
           }
           System.out.println("C9 DISTRICT VIEW "+id+" "+at.above());
       }
       if(Boolean.getBoolean("c9.auditLighting"))skyIsolation(c,world);
        System.out.println("C9 DISTRICTS PASS");
       return;
   }
   if(Boolean.getBoolean("c9.exteriors")){
       server.runCommand("gamerule minecraft:send_command_feedback false");
       server.runCommand("gamemode spectator @a");
       int[] sizes={2,1,3,2,3,1,3,0,2,2};
       for(int id:new int[]{2,6,8,5,7,1,0,4,3,9}){
           var scale=C9Sites.Scale.values()[sizes[id]];
           int siteRadius=server.computeOnServer(s->C9World.of(s.overworld()).sites.all().stream().filter(site->site.id()==id&&site.scale()==scale).findFirst().orElseThrow().radius());
           var at=server.computeOnServer(s->{
               var l=s.overworld();var w=C9World.of(l);var p=l.players().getFirst();
               var q=w.sites.all().stream().filter(site->site.id()==id&&site.scale()==scale).findFirst().orElseThrow();
               var center=w.node(id).offset(q.x(),q.y(),q.z());
               int d=siteRadius>=42?55:Math.min(42,siteRadius+7),h=siteRadius>=42?60:Math.max(10,siteRadius/2+10);
               int dx=q.v(1,0),dz=q.v(0,1),ux=q.u(1,0),uz=q.u(0,1);
               double cx=-d*dx+d*.58*ux,cz=-d*dz+d*.58*uz;
               float yaw=(float)Math.toDegrees(Math.atan2(cx,-cz));
               float pitch=(float)Math.toDegrees(Math.atan2(h-(siteRadius>=42?25:Math.max(4,siteRadius*.20)),Math.hypot(cx,cz)));
               p.teleportTo(l,center.getX()+.5+cx,center.getY()+h,center.getZ()+.5+cz,Set.of(),yaw,pitch,false);
               return center;
           });
           c.waitFor(mc->mc.player!=null&&mc.player.getBlockY()==at.getY()+(siteRadius>=42?60:Math.max(10,siteRadius/2+10))
               &&mc.level.getBlockState(at).getLightEmission()>0,2400);
           c.waitTicks(110);
           check(c.computeOnClient(mc->mc.level.getBlockState(at.above()).isAir()&&mc.level.getBlockState(at.above(2)).isAir()),"site center clearance "+id);
           shot(c,"landmark-"+id+".png");
           server.computeOnServer(s->{
               var l=s.overworld();var p=l.players().getFirst();var w=C9World.of(l);
               var q=w.sites.all().stream().filter(site->site.id()==id&&site.scale()==scale).findFirst().orElseThrow();
               int dx=q.v(1,0),dz=q.v(0,1);
               float yaw=(float)Math.toDegrees(Math.atan2(-dx,dz));
               return p.teleportTo(l,at.getX()+.5-(siteRadius+2)*dx,at.getY()+3,at.getZ()+.5-(siteRadius+2)*dz,Set.of(),yaw,-5,false);
           });
           c.waitTicks(80);shot(c,"landmark-front-"+id+".png");
           if(siteRadius>=42){
               server.computeOnServer(s->{
                   var l=s.overworld();var p=l.players().getFirst();var w=C9World.of(l);
                   var q=w.sites.all().stream().filter(site->site.id()==id&&site.scale()==scale).findFirst().orElseThrow();
                   int dx=q.v(1,0),dz=q.v(0,1);
                   float yaw=(float)Math.toDegrees(Math.atan2(-dx,dz));
                   return p.teleportTo(l,at.getX()+.5-15*dx,at.getY()+(id==6?5:3),at.getZ()+.5-15*dz,Set.of(),yaw,1,false);
               });
               c.waitTicks(60);shot(c,"landmark-interior-"+id+".png");
           }
           System.out.println("C9 LANDMARK PASS "+id+" "+scale+" "+at);
       }
       System.out.println("C9 EXTERIORS PASS 10 physical landmarks");
       return;
   }
   if(Boolean.getBoolean("c9.vista")){
       server.runCommand("gamemode spectator @a");
       var terrain=server.computeOnServer(s->C9World.of(s.overworld()).terrain);
       for(int[] point:new int[][]{{2600,13950,4},{2600,7770,3},{1700,12390,4},{420,6220,7},{450,192,4},{(int)TreeScale.radius(6300,0)+20,6300,-10}}){
           long start=System.nanoTime(),chunks=terrain.chunks.sum(),work=terrain.nanos.sum();
           var at=server.computeOnServer(s->{
               var l=s.overworld();var w=C9World.of(l);var p=l.players().getFirst();
               var eye=new BlockPos(w.tree.x()+point[0],point[1],w.tree.z());
               p.teleportTo(l,eye.getX()+.5,eye.getY(),eye.getZ()+.5,Set.of(),90,point[2],false);
               return eye;
           });
           c.waitFor(mc->Math.abs(mc.player.getY()-at.getY())<.5,1200);
           long arrive=System.nanoTime();
           c.waitTicks(135);shot(c,"vista-"+point[1]+(point[0]<300?"-close":"")+".png");System.out.println("C9 VISTA FPS y="+point[1]+" distance="+point[0]+" capped40="+c.computeOnClient(mc->mc.getFps()));
           System.out.printf(java.util.Locale.ROOT,"C9 ROUTE y=%d ackMs=%.1f totalMs=%.1f chunks=%d terrainWorkMs=%.1f%n",point[1],(arrive-start)/1e6,(System.nanoTime()-start)/1e6,terrain.chunks.sum()-chunks,(terrain.nanos.sum()-work)/1e6);
           if(point[1]==13950){
               check(server.computeOnServer(s->{
                   var l=s.overworld();var w=C9World.of(l);int tier=1;
                   double r=820,a=TreeScale.crownBend(tier,r);
                   int dx=(int)Math.round(r*Math.cos(a)),dz=(int)Math.round(r*Math.sin(a));
                   double d=Math.hypot(dx,dz),off=TreeScale.crownOffset(tier,dx,dz,d),width=TreeScale.crownRadius(tier,d);
                   int h=(int)Math.sqrt(Math.max(0,width*width-off*off)),yc=w.floor(9)+TreeScale.crownHeight(tier,d);
                   var p=new BlockPos(w.tree.x()+dx,yc+h,w.tree.z()+dz);
                   l.getChunk(p.getX()>>4,p.getZ()>>4);
                   boolean real=p.getY()>w.floor(9)+192&&p.getY()<NineHeavens.MAX&&l.getBlockState(p).is(C9.CROWN_BARK)&&l.getBlockState(p.below()).is(C9.CROWN_BARK);
                   if(real)System.out.println("C9 NATIVE UPPER CROWN STRATUM PASS "+p);
                   // Test the actual hollow vault with a local native chunk; two leaf
                   // shells must bound empty vertical space, not a decorative proxy.
                   var grove=C9CrownGroves.all().stream().filter(g->g.tier()==1&&g.arm()==0)
                           .min(java.util.Comparator.comparingInt(g->Math.abs(g.x()-dx)+Math.abs(g.z()-dz))).orElseThrow();
                   int gx=grove.x()+grove.radius()/4,gz=grove.z();
                   var sample=new BlockPos(w.tree.x()+gx,w.floor(9)+grove.bottom(),w.tree.z()+gz);
                   l.getChunk(sample.getX()>>4,sample.getZ()>>4);
                   int hfit=grove.fittedHeight(w.layout.settings.c9_y_origin_offset());
                   int leaf=0,first=-1,last=-1,air=0;
                   for(int yy=0;yy<=2*hfit;yy++)if(l.getBlockState(sample.above(yy)).is(net.minecraft.world.level.block.Blocks.AZALEA_LEAVES)){
                       if(first<0)first=yy;last=yy;leaf++;
                   }
                   for(int yy=first+1;yy<last;yy++)if(l.getBlockState(sample.above(yy)).isAir())air++;
                   boolean hollow=leaf>=4&&last-first>hfit&&air>hfit/2;
                   if(hollow)System.out.println("C9 NATIVE GROVE PASS leaves="+leaf+" span="+(last-first)+" air="+air+" "+sample);
                   return real&&hollow;
               }),"real generated upper crown branch above top layer");
           }
           if(point[1]==192){
               check(server.computeOnServer(s->{
                   var l=s.overworld();var w=C9World.of(l);
                   double rad=450,angle=TreeScale.bend(0,rad);
                   int dx=(int)Math.round(rad*Math.cos(angle)),dz=(int)Math.round(rad*Math.sin(angle));
                   double d=Math.hypot(dx,dz),f=d/590.,width=46*(1-f)+7,off=TreeScale.branch(0,dx,dz,d);
                   int rootY=w.tree.ground()+(int)Math.round(108*(1-f)*(1-f)-26*f),h=(int)Math.sqrt(Math.max(0,width*width-off*off));
                   var p=new BlockPos(w.tree.x()+dx,rootY+h,w.tree.z()+dz);
                   l.getChunk(p.getX()>>4,p.getZ()>>4);
                   boolean real=l.getBlockState(p).is(C9.ROOT_BARK)&&l.getBlockState(p.below()).is(C9.ROOT_BARK);
                   if(real)System.out.println("C9 NATIVE GROUND BUTTRESS PASS "+p);
                   return real;
               }),"real generated textured ground buttress");
           }
       }
       System.out.println("C9 horizon current-layer-only captures completed");
       if(Boolean.getBoolean("c9.vistaOnly")){
           // This disposable world closes now. A feedback packet from a final command
           // can race the disconnect. Only restore chat for a continuing gameplay run.
           System.out.println("VISTA PASS P144 C9 six camera positions");
           if(Boolean.getBoolean("c9.frontierRoute"))frontierRoute(c,world);
           return;
       }
       server.runCommand("gamerule minecraft:send_command_feedback true");
       server.runCommand("gamemode creative @a");
   }
   server.runCommand("execute as @a at @s run everterra c9 layer -1");
   var base=server.computeOnServer(s->C9World.of(s.overworld()).node(-1));
   c.waitFor(mc->mc.player.blockPosition().equals(base.above())&&mc.level.getBlockState(base).is(C9.HEART),900);
   c.waitTicks(130);
   shot(c,"heart.png");
   server.runCommand("execute as @a at @s run everterra c9 validate_tree");
   server.runCommand("execute as @a at @s run everterra c9 validate_seals");
   server.runCommand("gamemode survival @a");
   check(server.computeOnServer(s->{
      var l=s.overworld();var p=l.players().getFirst();
      C9Travel.compass(p);
      return !p.isCreative()&&!C9Travel.begin(p,9)&&C9World.of(l).state.fragments(p.getUUID())==0;
   }),"compass or locked travel");
   for(int id:new int[]{2,1,0,3,4,5,6,7,8,9,-1}){
      var to=server.computeOnServer(s->C9World.of(s.overworld()).node(id));
      if(id==2){
          server.runCommand("execute as @a at @s run everterra c9 test_travel");
          c.waitTicks(20);
          shot(c,"ascension.png");
      }
      else server.runCommand("execute as @a at @s run everterra c9 travel "+id);
      c.waitFor(mc->mc.player.blockPosition().equals(to.above())&&mc.level.getBlockState(to).is(C9.HEART),500);
      c.waitTicks(14);
      check(c.computeOnClient(mc->mc.player.isAlive()&&mc.player.onGround()),"unsafe arrival "+id);
      System.out.println("C9 CLIENT REAL NODE "+id+" "+to);
      if(id>=0){
          server.runCommand("execute as @a at @s run c9 inspect");
          shot(c,"node-"+id+".png");
      }
      if(id==8){
          var district=server.computeOnServer(s->{
              var l=s.overworld();var p=l.players().getFirst();var w=C9World.of(l);
              int arm=2,site=1,d=C9BranchDistricts.siteRadius(id,site);
              var pos=to.offset(C9BranchDistricts.siteX(id,arm,site),C9BranchDistricts.roadY(id,d)+1,C9BranchDistricts.siteZ(id,arm,site));
              l.getChunk(pos.getX()>>4,pos.getZ()>>4);
              if(!l.getBlockState(pos.below()).isSolidRender()||!l.getBlockState(pos).isAir())throw new IllegalStateException("branch road obstructed");
              double a=arm*Math.TAU/C9BranchDistricts.arms(id)+TreeScale.bend(id,d)+Math.PI/2;
              float yaw=(float)Math.toDegrees(Math.atan2(-Math.cos(a),Math.sin(a)));
              if(!p.teleportTo(l,pos.getX()+.5,pos.getY(),pos.getZ()+.5,Set.of(),yaw,0,false))throw new IllegalStateException("branch teleport");
              return pos;
          });
          c.waitFor(mc->mc.player.blockPosition().equals(district),900);
          c.waitTicks(100);shot(c,"branch-village-8.png");
          server.runCommand("gamerule minecraft:spawn_mobs true");
          // Only production ticks may spawn the resident, including on outer branches.
          c.waitFor(mc->!mc.level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class,new net.minecraft.world.phys.AABB(mc.player.blockPosition()).inflate(30),e->e.getType()==net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.parse("minecraft:allay"))&&e.hasCustomName()&&e.getName().getString().equals("World Tree Resident")).isEmpty(),800);
          check(server.computeOnServer(s->C9World.of(s.overworld()).state.get("districtNPC:8:2",0)==1),"population record");
          System.out.println("C9 LIVE DISTRICT PASS natural tick "+district);
          System.out.println("C9 CLIENT RESIDENT PASS real tracked World Tree Resident");shot(c,"resident-8.png");
          server.runCommand("gamerule minecraft:spawn_mobs false");
          check(c.computeOnClient(mc->mc.player.onGround()&&mc.player.isAlive()),"walkable branch village");
          check(server.computeOnServer(s->{
              var l=s.overworld();var w=C9World.of(l);int arm=2,site=1,d=C9BranchDistricts.siteRadius(id,site);
              double a=arm*Math.TAU/C9BranchDistricts.arms(id)+TreeScale.bend(id,d);
              int sx=C9BranchDistricts.siteX(id,arm,site),sz=C9BranchDistricts.siteZ(id,arm,site);
              int x=sx+(int)Math.round(Math.cos(a)*12-Math.sin(a)*14);
              int z=sz+(int)Math.round(Math.sin(a)*12+Math.cos(a)*14);
              int yy=w.floor(id)+C9BranchDistricts.sectionY(id,d)+4;
              boolean east=C9BranchDistricts.eastern(w.seed,id,arm,w.layout.layer(id).rule().eastWestRatio());
              var roof=new BlockPos(w.tree.x()+x,yy+(east?14:9),w.tree.z()+z);
              l.getChunk(roof.getX()>>4,roof.getZ()>>4);
              boolean hasRoof=l.getBlockState(roof).is(net.minecraft.world.level.block.Blocks.WARPED_PLANKS);
              if(hasRoof)System.out.println("C9 NATIVE CULTURAL ROOF PASS "+(east?"Eastern":"Western")+" "+roof);
              return hasRoof;
          }),"physical realm-specific roof geometry");
          server.runCommand("gamemode spectator @a");
          server.computeOnServer(s->{
              var l=s.overworld();var p=l.players().getFirst();var w=C9World.of(l);
              int arm=2,d=C9BranchDistricts.siteRadius(id,1);
              double a=arm*Math.TAU/C9BranchDistricts.arms(id)+TreeScale.bend(id,d);
              double dx=-Math.sin(a)*23,dz=Math.cos(a)*23;
              float yaw=(float)Math.toDegrees(Math.atan2(dx,-dz));
              return p.teleportTo(l,district.getX()+.5+dx,district.getY()+26,district.getZ()+.5+dz,Set.of(),yaw,43,false);
          });
          c.waitTicks(240);
          check(c.computeOnClient(mc->mc.level.getBlockState(mc.player.blockPosition()).isAir()),"roof camera clear of foliage");
          shot(c,"branch-village-8-roofs.png");
          server.runCommand("gamemode survival @a");
          server.computeOnServer(s->{
              var l=s.overworld();var p=l.players().getFirst();
              return p.teleportTo(l,to.getX()+.5,to.getY()+1,to.getZ()+.5,Set.of(),-90,0,false);
          });
          c.waitFor(mc->mc.player.blockPosition().equals(to.above()),900);
      }
      if(id>=0){
          check(server.computeOnServer(s->{
              var l=s.overworld();var p=l.players().getFirst();var w=C9World.of(l);
              if(p.teleportTo(l,to.getX(),to.getY()+220,to.getZ(),Set.of(),0,0,false))return false;
              var sigil=to.east(48).above();l.getChunk(sigil.getX()>>4,sigil.getZ()>>4);
              if(!l.getBlockState(sigil).is(C9.SHRINE))return false;
              p.teleportTo(l,sigil.getX()-1.5,sigil.getY(),sigil.getZ()+.5,Set.of(),-90,0,false);
              C9Travel.interact(p,sigil,true);
              p.teleportTo(l,to.getX()+.5,to.getY()+1,to.getZ()+.5,Set.of(),-90,0,false);
              return w.state.get("sigil:"+p.getUUID()+":"+id,0)==1;
          }),"sigil or boundary "+id);
          c.waitTicks(12);
      }
   }
   if(Boolean.getBoolean("c9.shrines")){
       server.runCommand("gamerule minecraft:send_command_feedback false");
       server.runCommand("gamemode spectator @a");
       for(int id:new int[]{2,1,0,3,4,5,6,7,8,9}){
           var shrine=server.computeOnServer(s->{
               var l=s.overworld();var p=l.players().getFirst();var node=C9World.of(l).node(id);
               var altar=node.east(48).above();
               l.getChunk(altar.getX()>>4,altar.getZ()>>4);
               check(l.getBlockState(altar).is(C9.SHRINE),"shrine absent "+id);
               p.teleportTo(l,node.getX()+32.5,node.getY()+4,node.getZ()+2.5,Set.of(),-97.125f,-9,false);
               return altar;
           });
           c.waitFor(mc->mc.player!=null&&mc.player.getBlockY()==shrine.getY()+3&&mc.level.getBlockState(shrine).is(C9.SHRINE),1800);
           c.waitTicks(60);
           check(c.computeOnClient(mc->mc.level.getBlockState(mc.player.blockPosition().above()).isAir()),"blocked shrine camera "+id);
           shot(c,"shrine-"+id+".png");
           System.out.println("C9 SHRINE VIEW PASS "+id+" "+shrine);
       }
   }
   System.out.println("ALPHA PASS P144 C9 client all realms and return");
  }
 }
}

