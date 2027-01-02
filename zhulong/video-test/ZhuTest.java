package bell;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.phys.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import static bell.ZhuMod.*;

public class ZhuTest implements FabricClientGameTest{
    static void check(boolean cond,String msg){if(!cond)throw new IllegalStateException(msg);}
    static void shot(ClientGameTestContext c,String name){
        var f=new CompletableFuture<Void>();
        c.runOnClient(mc->Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(),img->{
            try(img){img.writeToFile(Path.of(name+".png"));f.complete(null);}catch(Exception e){f.completeExceptionally(e);}
        }));c.waitFor(mc->f.isDone(),240);f.join();
    }
    static volatile int capturePhase=0;
    static final java.util.concurrent.atomic.AtomicBoolean pending=new java.util.concurrent.atomic.AtomicBoolean();
    static final java.util.concurrent.atomic.AtomicInteger videoIndex=new java.util.concurrent.atomic.AtomicInteger();
    static final java.util.concurrent.ConcurrentLinkedQueue<String> times=new java.util.concurrent.ConcurrentLinkedQueue<>();
    static void startCapture(){
        try{java.nio.file.Files.createDirectories(Path.of("zhulong-video-frames"));}catch(Exception e){throw new RuntimeException(e);}
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(mc->{
            int phase=capturePhase;
            if(phase==0||mc.player==null||mc.player.tickCount%3!=0||!pending.compareAndSet(false,true))return;
            int n=videoIndex.incrementAndGet();long time=System.nanoTime();
            Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(),img->{
                try(img){String name=String.format("%02d-%05d.png",phase,n);img.writeToFile(Path.of("zhulong-video-frames",name));
                    times.add(phase+"\t"+n+"\t"+time+"\t"+name);
                }catch(Exception e){throw new RuntimeException(e);}finally{pending.set(false);}
            });
        });
    }
    static void stopCapture(ClientGameTestContext c){
        capturePhase=0;c.waitFor(mc->!pending.get(),300);
        try{java.nio.file.Files.write(Path.of("zhulong-video-frames","times.tsv"),times);}catch(Exception e){throw new RuntimeException(e);}
    }
    static void verifyMotion(){
        double step=0,paw=0,clearance=Double.POSITIVE_INFINITY,transition=0;int n=0;
        var target=new Vec3(0,0,11);
        check(Math.abs(Orbit.LINKS*Orbit.LINK-128.79)<1e-6,"body length preserved");
        for(int stage=1;stage<=3;stage++)for(var art:Art.ALL){
            if(art.phase>stage)continue;Orbit last=null;
            for(int t=0;t<art.end;t++){
                var f=new Orbit(art,t,49+t+stage*314,stage,1,target);
                for(int j=1;j<=Orbit.LINKS;j++){
                    check(Math.abs(f.spine[j].distanceTo(f.spine[j-1])-Orbit.LINK)<1e-6,"body joint distance");
                    if(j>54)clearance=Math.min(clearance,f.spine[j].distanceTo(f.spine[0])-Orbit.width(j)-Orbit.width(0));
                    if(last!=null)step=Math.max(step,f.spine[j].distanceTo(last.spine[j]));
                }
                for(int j=0;j<4;j++){
                    var l=f.legs[j];check(Math.abs(l.root().distanceTo(l.elbow())-2.28*l.size())<1e-6&&Math.abs(l.wrist().distanceTo(l.elbow())-2.33*l.size())<1e-6,"limb length");
                    check(l.palm().y>.65,"paw under floor");
                    if(last!=null)paw=Math.max(paw,l.palm().distanceTo(last.legs[j].palm()));
                }
                last=f;n++;
            }
            for(var next:Art.ALL){
                if(next.phase>stage)continue;
                int tm=art.end,clock=49+tm+stage*314;
                Orbit old=new Orbit(art,tm,clock,stage,1,target);
                Orbit prev=new Orbit(next,0,clock,stage,art.eyes,target,old);
                for(int j=0;j<=Orbit.LINKS;j++)check(prev.spine[j].distanceTo(old.spine[j])<1e-6,"transition snaps");
                for(int tt=1;tt<=26;tt++){
                    Orbit oldMoving=new Orbit(art,tm+tt,clock+tt,stage,1,target);
                    Orbit f=new Orbit(next,tt,clock+tt,stage,art.eyes,target,oldMoving);
                    for(int j=0;j<=Orbit.LINKS;j++)transition=Math.max(transition,prev.spine[j].distanceTo(f.spine[j]));
                    prev=f;
                }
            }
        }
        check(clearance>0,"tail touches head");
        System.out.println("ZHU MOTION PASS frames="+n+" maxStep="+step+" maxPaw="+paw+" clearance="+clearance+" transitionMax="+transition);
    }
    static void cam(ClientGameTestContext c,int id,boolean close){
        view(c,id,close?0:-1,close?.69:.71,close?18:56,close?2:31);
    }
    static void horizon(ClientGameTestContext c,BlockPos b,String name){
        c.runOnClient(mc->{
            var a=new net.minecraft.world.entity.decoration.ArmorStand(mc.level,0,0,0);
            a.snapTo(b.getX()+.5,b.getY()+12,b.getZ()+38.5,180,-8);
            a.setYHeadRot(180);a.yHeadRotO=180;mc.setCameraEntity(a);
        });
        c.waitTicks(3);shot(c,"taixu-"+name);
    }
    static void view(ClientGameTestContext c,int id,int joint,double angle,double range,double lift){
        c.runOnClient(mc->{
            var w=(Dragon)mc.level.getEntity(id);var r=w.orbit(0);
            Vec3 focus=w.position().add(joint<0?new Vec3(0,8,0):r.spine[joint]);
            Vec3 eye=focus.add(Orbit.at(r.yaw+angle,range,lift));
            if(joint>=0)for(double a:new double[]{angle,-angle,.43,-.43,0}){
                Vec3 candidate=focus.add(Orbit.at(r.yaw+a,range,lift));
                if(mc.level.clip(new net.minecraft.world.level.ClipContext(focus,candidate,
                    net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,w)).getType()!=HitResult.Type.MISS)continue;
                boolean hidden=false;
                for(int j=0;j<r.spine.length;j++){
                    if(Math.abs(j-joint)<5)continue;
                    for(double u=.15;u<=1;u+=.08)
                        if(focus.lerp(candidate,u).distanceTo(w.position().add(r.spine[j]))<Orbit.width(j)+2)hidden=true;
                }
                if(!hidden){eye=candidate;break;}
            }
            Vec3 d=focus.subtract(eye);
            float yaw=(float)Math.toDegrees(Math.atan2(-d.x,d.z));
            float pitch=(float)Math.toDegrees(Math.atan2(-d.y,d.horizontalDistance()));
            var a=new net.minecraft.world.entity.decoration.ArmorStand(mc.level,0,0,0);
            a.snapTo(eye.x,eye.y-1.67,eye.z,yaw,pitch);a.setYHeadRot(yaw);a.yHeadRotO=yaw;mc.setCameraEntity(a);
        });
    }
    static void tp(ServerPlayer p,BlockPos b){
        var l=p.level();l.getChunkAt(b);
        check(p.teleportTo(l,b.getX()+.5,b.getY(),b.getZ()+.5,Set.of(),180,0,false),"tp");
        p.setDeltaMovement(Vec3.ZERO);p.resetFallDistance();
    }
    public void runTest(ClientGameTestContext c){
        verifyMotion();startCapture();
        var key=ResourceKey.create(Registries.WORLD_PRESET,Identifier.parse("everterra_next:nine_heavens"));
        c.runOnClient(mc->{mc.options.renderDistance().set(5);mc.options.simulationDistance().set(5);
            mc.options.enableVsync().set(false);mc.options.framerateLimit().set(40);});
        try(var world=c.worldBuilder().setUseConsistentSettings(false).adjustSettings(s->{
            s.setName("Bell QA");s.setSeed("42");s.setGameMode(SelectedGameMode.SURVIVAL);s.setAllowCommands(true);
            s.setWorldType(s.getNormalPresetList().stream().filter(e->e.preset().is(key)).findFirst().orElseThrow());
        }).create()){
            var server=world.getServer();c.waitFor(mc->mc.player!=null&&mc.level!=null,4800);
            server.runCommand("gamerule minecraft:spawn_mobs false");
            server.runCommand("execute as @a at @s run c9 layer 3");
            c.waitFor(mc->Math.abs(mc.player.getBlockY()-4609)<=4,3400);
            c.waitTicks(12);
            server.runCommand("execute as @a at @s run zhulong enter");
            var b=server.computeOnServer(s->center(s.getPlayerList().getPlayers().getFirst().level()));
            c.waitFor(mc->mc.level.getBlockState(b.above()).is(Blocks.BELL),3200);c.waitTicks(30);
            System.out.println("ZHU Taixu "+b);
            server.computeOnServer(s->{var p=s.getPlayerList().getPlayers().getFirst();check(!p.isCreative(),"Survival");
                p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1024);p.setHealth(1024);tp(p,b.offset(0,1,3));return 1;});
            c.waitTicks(24);
            c.runOnClient(mc->net.minecraft.client.KeyMapping.click(mc.options.keyToggleGui.getDefaultKey()));
            horizon(c,b,"before");
            c.runOnClient(mc->{mc.setCameraEntity(mc.player);
                mc.gameMode.useItemOn(mc.player,InteractionHand.MAIN_HAND,new BlockHitResult(Vec3.atCenterOf(b.above()),Direction.SOUTH,b.above(),false));});
            c.waitTicks(25);
            int id=server.computeOnServer(s->{var p=s.getPlayerList().getPlayers().getFirst();
                var w=p.level().getEntitiesOfClass(Dragon.class,new AABB(b).inflate(7));check(w.size()==1,"right click bell");
                check(awaken(p)==0,"one encounter");return w.getFirst().getId();});
            c.waitFor(mc->mc.level.getEntity(id) instanceof Dragon,500);c.waitTicks(35);
            cam(c,id,true);c.waitTicks(4);shot(c,"face");
            view(c,id,0,0,19,1);c.waitTicks(3);shot(c,"front");
            view(c,id,4,-1.14,26,1);c.waitTicks(3);shot(c,"profile");
            view(c,id,Orbit.SHOULDERS,1.4,19,-2);c.waitTicks(3);shot(c,"forelegs");
            view(c,id,Orbit.HIPS,1.62,15,-1);c.waitTicks(3);shot(c,"hindlegs");
            cam(c,id,false);c.waitTicks(4);shot(c,"awaken");
            view(c,id,-1,-1.15,22,55);c.waitTicks(3);shot(c,"coil");
            capturePhase=1;cam(c,id,true);c.waitTicks(26);
            view(c,id,-1,-1.15,30,48);c.waitTicks(48);stopCapture(c);
            long start=System.nanoTime();
            for(int i=1;i<=12;i++){
                var a=Art.ALL[i];
                if(i==5||i==9){
                    server.computeOnServer(s->{var p=s.getPlayerList().getPlayers().getFirst();var w=(Dragon)p.level().getEntity(id);
                        check(w.contacts[Dragon.PAWS-1].hurtServer(p.level(),p.damageSources().playerAttack(p),525),"extended tail contact");
                        System.out.println("ZHU damage -> "+w.hp());return 1;});
                    c.waitFor(mc->((Dragon)mc.level.getEntity(id)).phase()==a.phase,410);
                    cam(c,id,false);capturePhase=a.phase==2?30:31;c.waitTicks(48);shot(c,"phase-"+a.phase);c.waitTicks(44);stopCapture(c);
                }
                server.computeOnServer(s->{var p=s.getPlayerList().getPlayers().getFirst();var w=(Dragon)p.level().getEntity(id);
                    check(w.phase()==a.phase,"phase "+a.phase);p.setHealth(1024);tp(p,b.offset(0,1,11));w.start(a,p);return 1;});
                capturePhase=10+i;
                cam(c,id,true);c.waitTicks(22);shot(c,a.key()+"-face");
                if(i==4)view(c,id,0,-1.32,34,10);
                else if(i==3)view(c,id,-1,-1.14,37,46);
                else cam(c,id,false);
                c.waitTicks(Math.max(1,a.hit-24));shot(c,a.key());
                c.waitTicks(Math.max(2,a.end-a.hit-8));stopCapture(c);
                if(i==1||i==2||i==9)horizon(c,b,a.key());
                System.out.println("ZHU ART "+a+" hp="+server.computeOnServer(s->s.getPlayerList().getPlayers().getFirst().getHealth()));
            }
            System.out.println("ZHU loop seconds "+(System.nanoTime()-start)/1e9);
            server.computeOnServer(s->{var p=s.getPlayerList().getPlayers().getFirst();var w=(Dragon)p.level().getEntity(id);
                check(w.contacts[0].hurtServer(p.level(),p.damageSources().playerAttack(p),1200),"finish");return 1;});
            cam(c,id,false);capturePhase=40;c.waitTicks(50);cam(c,id,true);c.waitTicks(3);shot(c,"fall");c.waitTicks(75);stopCapture(c);
            server.computeOnServer(s->{var l=s.getPlayerList().getPlayers().getFirst().level();
                check(Trial.of(l).state.equals("won")&&l.getEntity(id)==null&&l.getEntitiesOfClass(Contact.class,new AABB(b).inflate(100)).isEmpty(),"cleanup");return 1;});
            c.runOnClient(mc->mc.setCameraEntity(mc.player));
            server.runCommand("execute as @a at @s run zhulong leave");
            c.waitFor(mc->Math.abs(mc.player.getZ()-b.getZ()+1824)<8,1800);
            System.out.println("ZHU CLIENT PASS");
        }
    }
}
