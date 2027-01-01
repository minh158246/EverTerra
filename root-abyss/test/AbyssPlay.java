package abyss;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.phys.*;
import java.nio.file.Path;
import java.util.*;
import com.everterra.next.c9.*;
import java.util.concurrent.CompletableFuture;
import static abyss.Rig.Move.*;
import static abyss.RootAbyss.*;

public class AbyssPlay implements FabricClientGameTest {
    static void check(boolean ok,String msg){if(!ok)throw new IllegalStateException(msg);}
    static void shot(ClientGameTestContext c,String name){
        var f=new CompletableFuture<Void>();
        c.runOnClient(mc->Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(),img->{
            try(img){img.writeToFile(Path.of(name+".png"));f.complete(null);}catch(Exception e){f.completeExceptionally(e);}
        }));
        c.waitFor(mc->f.isDone(),200);f.join();System.out.println("ABYSS shot "+name);
    }
    public void runTest(ClientGameTestContext c){
        var key=ResourceKey.create(Registries.WORLD_PRESET,Identifier.parse("everterra_next:nine_heavens"));
        c.runOnClient(mc->{mc.options.renderDistance().set(3);mc.options.simulationDistance().set(5);
            mc.options.enableVsync().set(false);mc.options.framerateLimit().set(40);});
        try(var world=c.worldBuilder().setUseConsistentSettings(false).adjustSettings(s->{
            s.setName("Niflheim isolated QA");s.setSeed("42");s.setGameMode(SelectedGameMode.CREATIVE);s.setAllowCommands(true);
            s.setWorldType(s.getNormalPresetList().stream().filter(e->e.preset().is(key)).findFirst().orElseThrow());
        }).create()){
            var server=world.getServer();c.waitFor(mc->mc.player!=null&&mc.level!=null,4800);
            server.runCommand("gamerule minecraft:spawn_mobs false");
            server.runCommand("gamerule minecraft:send_command_feedback false");
            server.runCommand("execute as @a at @s run nidhogg enter");
            var o=server.computeOnServer(s->NiflheimChamber.center(C9World.of(s.overworld())));
            c.waitFor(mc->mc.player.getBlockY()==o.getY()+1&&mc.level.getBlockState(o).is(SCAR),3600);
            c.waitTicks(75);
            server.runCommand("execute as @a at @s run nidhogg awaken");
            c.waitTicks(28);
            check(server.computeOnServer(s->find(s.overworld(),o)!=null),"awaken");
            c.waitTicks(151);shot(c,"rootbound");
            server.runCommand("gamemode spectator @a");
            server.computeOnServer(s->s.overworld().players().getFirst().teleportTo(s.overworld(),
                    o.getX()+.5,o.getY()+14,o.getZ()+25.5,Set.of(),180f,28f,false));
            c.waitTicks(34);shot(c,"coil");
            // Authorize a test participant at the Nether Root, as C9 travel does.
            server.computeOnServer(s->{
                var l=s.overworld();var p=l.players().getFirst();var w=C9World.of(l);
                w.state.unlock(p.getUUID(),0);w.state.put("last:"+p.getUUID(),0);
                p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE,300));
                check(travel(p,l,o.offset(0,1,22),180),"well");
                find(l,o).cast(BLOOD,new Vec3(0,0,22));return 0;
            });
            server.runCommand("gamemode survival @a");
            c.waitTicks(88);
            server.computeOnServer(s->{
                var l=s.overworld();var d=find(l,o);
                check(d!=null&&d.move()==STAGGER,"Urd interrupted ritual");
                var p=l.players().getFirst();check(p.getHealth()==p.getMaxHealth(),"health before slam");
                d.cast(SLAM,new Vec3(0,0,22));return 0;
            });
            c.waitTicks(43);
            check(server.computeOnServer(s->{var p=s.overworld().players().getFirst();return p.isAlive()&&p.getHealth()<p.getMaxHealth();}),"slam damage");
            System.out.println("ABYSS survival ritual + slam PASS");
            server.runCommand("gamemode creative @a");
            server.computeOnServer(s->{
                var l=s.overworld();var p=l.players().getFirst();
                p.getAbilities().flying=true;p.onUpdateAbilities();
                return p.teleportTo(l,o.getX()+.5,o.getY()+17,o.getZ()+25.5,Set.of(),180f,31f,false);
            });
            int phase=1;
            for(int count=0;count<240;count++){
                int step=server.computeOnServer(s->{
                    var l=s.overworld();var p=l.players().getFirst();var d=find(l,o);
                    if(d==null)return -1;
                    var source=l.damageSources().playerAttack(p);
                    if(d.move()==LAST&&d.age()<54)return 10;
                    if(d.move()==LAST){
                        for(int i=20;i<=21;i++)if(d.parts[i]!=null)d.parts[i].hurtServer(l,source,5);
                        check(d.move()==STAGGER,"interrupt");System.out.println("ABYSS interrupted last root");return 11;
                    }
                    if(d.move()==DEATH)return 12;
                    if(d.parts[0]!=null)d.parts[0].hurtServer(l,source,50);
                    return d.phase();
                });
                check(step>0,"missing boss");
                if(step==10){shot(c,"last-root");c.waitTicks(56);}
                if(step==12){c.waitTicks(68);shot(c,"death");c.waitTicks(96);break;}
                if(step==phase+1&&step<=3){
                    phase=step;System.out.println("ABYSS phase "+phase);
                    if(phase==3)server.computeOnServer(s->{
                        var l=s.overworld();var d=find(l,o);var p=l.players().getFirst();
                        var f=d.pose(0);double angle=f.angle+1.21;
                        return p.teleportTo(l,o.getX()+.5+25*Math.sin(angle),o.getY()+20,o.getZ()+.5+25*Math.cos(angle),
                            Set.of(),(float)(180-Math.toDegrees(angle)),23f,false);
                    });
                    c.waitTicks(52);shot(c,"phase-"+phase);
                    if(phase==2){
                        server.computeOnServer(s->{var d=find(s.overworld(),o);d.cast(COLLAPSE,Vec3.ZERO);return 0;});
                        c.waitTicks(94);
                        check(server.computeOnServer(s->s.overworld().getBlockState(o.offset(0,0,12)).isAir()),"pit open");
                        c.waitTicks(60);
                        check(server.computeOnServer(s->s.overworld().getBlockState(o.offset(0,0,12)).is(CRUST)),"pit closed");
                    }
                    if(phase==3){
                        server.computeOnServer(s->{
                            var l=s.overworld();var d=find(l,o);var p=l.players().getFirst();
                            d.cast(DESCENT,new Vec3(0,0,18));
                            var f=d.pose(0);double angle=f.angle+1.6;
                            return p.teleportTo(l,o.getX()+.5+26*Math.sin(angle),o.getY()+21,o.getZ()+.5+26*Math.cos(angle),
                                Set.of(),(float)(180-Math.toDegrees(angle)),14f,false);
                        });
                        c.waitTicks(32);shot(c,"descent");c.waitTicks(102);
                    }
                }
                c.waitTicks(6);
            }
            check(server.computeOnServer(s->{
                var l=s.overworld();
                for(var v:NiflheimChamber.ROOTS)if(!l.getBlockState(o.offset(v[0],0,v[1])).is(SCAR))return false;
                return C9World.of(l).state.get(WON,0)==1&&find(l,o)==null&&
                    l.getEntitiesOfClass(ScalePart.class,new AABB(o).inflate(42)).isEmpty();
            }),"victory or cleanup");
            server.runCommand("execute as @a at @s run nidhogg leave");
            c.waitFor(mc->mc.player.getBlockY()>o.getY()+100,2400);
            System.out.println("ABYSS CLIENT PASS");
        }
    }
}
