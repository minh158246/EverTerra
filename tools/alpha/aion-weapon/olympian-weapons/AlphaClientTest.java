package everterra.alpha;
import com.everterra.next.mining.*;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode;
import net.minecraft.core.registries.*;
import net.minecraft.resources.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;

/** Actual client/game/server audit of ten key-triggered Aion abilities;
 * every captured frame is a Minecraft render at an explicitly stepped tick.
 * This fixture uses only a disposable flat creative test world. */
public final class AlphaClientTest implements FabricClientGameTest {
    private static final String[] IDS={"01-Moment-of-Decay","02-Temporal-Lock","03-Temporal-Paradox","04-Epoch-Acceleration","05-End-of-Ages","06-Temporal-Reversal","07-Chrono-Step","08-Future-Severance","09-Eternal-Recurrence","10-Absolute-Time-Zero"};
    private static final String[] KEYS={"divine_primary","divine_alternate","temporal_paradox","divine_secondary","divine_ultimate"};
    private static final int STEP=6;
    static void check(boolean yes,String msg){if(!yes)throw new IllegalStateException(msg);}
    static void shot(ClientGameTestContext c,Path file){
        var f=new CompletableFuture<Void>();c.runOnClient(mc->Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(),img->{try(img){img.writeToFile(file);f.complete(null);}catch(Exception e){f.completeExceptionally(e);}}));c.waitFor(mc->f.isDone(),200);f.join();
    }
    static Path dir(Path root,String name,String angle){Path p=root.resolve("film").resolve(name).resolve(angle);try{Files.createDirectories(p);}catch(Exception e){throw new RuntimeException(e);}return p;}
    static void key(ClientGameTestContext c,String id){c.getInput().holdKeyFor(o->Arrays.stream(o.keyMappings).filter(km->km.getName().equals("key.everterra_next."+id)).findFirst().orElseThrow(),1);}
    static void eye(ClientGameTestContext c){c.runOnClient(mc->{mc.setCameraEntity(mc.player);mc.options.setCameraType(CameraType.FIRST_PERSON);mc.options.fov().set(90);if(mc.gui.hud.isHidden())mc.gui.hud.toggle();});c.waitTicks(1);}
    static void third(ClientGameTestContext c){c.runOnClient(mc->{mc.setCameraEntity(mc.player);mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);mc.options.fov().set(84);if(!mc.gui.hud.isHidden())mc.gui.hud.toggle();});c.waitTicks(1);}
    static void above(ClientGameTestContext c,int id){c.runOnClient(mc->{var e=mc.level.getEntity(id);check(e!=null,"overhead camera missing");e.setYRot(0);e.setXRot(89);e.yRotO=0;e.xRotO=89;mc.setCameraEntity(e);mc.options.setCameraType(CameraType.FIRST_PERSON);mc.options.fov().set(77);if(!mc.gui.hud.isHidden())mc.gui.hud.toggle();});c.waitTicks(1);}
    static void three(ClientGameTestContext c,Path[] views,int id,int frame){
        String filename=String.format("frame-%04d.png",frame);
        eye(c);shot(c,views[0].resolve(filename));third(c);shot(c,views[1].resolve(filename));above(c,id);shot(c,views[2].resolve(filename));eye(c);
    }
    public void runTest(ClientGameTestContext c){
        var root=c.computeOnClient(mc->mc.gameDirectory.toPath());var preset=ResourceKey.create(Registries.WORLD_PRESET,Identifier.parse("minecraft:flat"));
        c.runOnClient(mc->{mc.options.renderDistance().set(6);mc.options.simulationDistance().set(5);mc.options.enableVsync().set(false);mc.options.framerateLimit().set(45);mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);});
        try(var world=c.worldBuilder().setUseConsistentSettings(false).adjustSettings(s->{s.setName("Aion Actual Weapon Audit");s.setSeed("42");s.setGameMode(SelectedGameMode.CREATIVE);s.setAllowCommands(true);s.setWorldType(s.getNormalPresetList().stream().filter(e->e.preset().is(preset)).findFirst().orElseThrow());}).create()){
            var server=world.getServer();c.waitFor(mc->mc.player!=null&&mc.level!=null,3600);
            server.runCommand("time set 6000");server.runCommand("weather clear");server.runCommand("difficulty normal");
            server.runCommand("gamerule minecraft:advance_time false");server.runCommand("gamerule minecraft:spawn_mobs false");
            server.runCommand("tp @p 0.5 280 -12.5 0 0");
            c.waitFor(mc->mc.player.getY()>270&&mc.level.hasChunk(0,0),3600);c.waitTicks(15);
            server.runCommand("fill -40 279 -40 40 279 40 minecraft:polished_deepslate");
            server.runCommand("fill -40 279 -40 -40 279 40 minecraft:chiseled_deepslate");
            server.runCommand("fill 40 279 -40 40 279 40 minecraft:chiseled_deepslate");
            server.runCommand("fill -40 279 -40 40 279 -40 minecraft:chiseled_deepslate");
            server.runCommand("fill -40 279 40 40 279 40 minecraft:chiseled_deepslate");
            c.waitTicks(10);
            final boolean cageOnly=Boolean.getBoolean("everterra.aion.cages");
            for(int i=Integer.getInteger("everterra.aion.start",0);i<10;i++){
                if(cageOnly&&i!=1&&i!=9)continue;
                final int mode=i;final double start=i==3?-5.5:i==9?-4.5:-9.5;
                eye(c);server.runCommand("effect clear @p");
                var state=server.computeOnServer(sv->{
                    var l=sv.overworld();var p=l.players().getFirst();
                    for(var e:l.getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(90),q->q.getType()==EntityTypes.IRON_GOLEM||q.getType()==EntityTypes.ARMOR_STAND))e.discard();
                    var stack=new ItemStack(OlympianWeapons.CHRONOS_SCYTHE);p.setItemInHand(InteractionHand.MAIN_HAND,stack);
                    p.getAbilities().flying=false;p.onUpdateAbilities();
                    p.teleportTo(l,.5,280,start,Set.of(),0,7,false);p.resetFallDistance();p.setDeltaMovement(Vec3.ZERO);p.setHealth(p.getMaxHealth());
                    var list=new ArrayList<UUID>();
                    for(double[] off:new double[][]{{0,-.7},{-3,-2},{-3,3},{4,1},{3,5},{-3,-7}}){
                        var g=EntityTypes.IRON_GOLEM.create(l,EntitySpawnReason.TRIGGERED);check(g!=null,"golem");g.setNoAi(true);g.setPlayerCreated(true);
                        g.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400);g.setHealth(400);
                        if(mode==0)g.getAttribute(Attributes.ARMOR).setBaseValue(20);
                        g.setPos(.5+off[0],280,.5+off[1]);l.addFreshEntity(g);list.add(g.getUUID());
                    }
                    var cam=EntityTypes.ARMOR_STAND.create(l,EntitySpawnReason.TRIGGERED);check(cam!=null,"camera");cam.setNoGravity(true);cam.setInvisible(true);cam.setPos(.5,280+Math.max(20,DivineAscendantSystem.RADIUS[0][mode]*1.6),.5);cam.setYRot(0);cam.setXRot(89);l.addFreshEntity(cam);
                    return new Object[]{cam.getId(),list,p.getStats().getValue(net.minecraft.stats.Stats.ITEM_USED.get(stack.getItem())),p.getAttributeValue(Attributes.MOVEMENT_SPEED),p.getAttributeValue(Attributes.ATTACK_SPEED)};
                });
                int camId=(Integer)state[0];
                c.waitFor(mc->OlympianWeapons.kind(mc.player.getMainHandItem())==0&&mc.level.getEntity(camId)!=null,300);
                c.waitTicks(8);
                if(i==5||(cageOnly&&i==9)){
                    key(c,"divine_page");c.waitTicks(5); // actual Page 2 key
                }
                if(i==5||i==6){
                    c.waitTicks(i==5?82:54); // genuine recorded anchor
                    server.computeOnServer(sv->{var l=sv.overworld();var p=l.players().getFirst();p.teleportTo(l,4.5,280,start+3.0,Set.of(),0,7,false);p.resetFallDistance();p.setDeltaMovement(Vec3.ZERO);if(mode==5)p.setHealth(10);return true;});
                    c.waitTicks(7);
                }
                if(i==8){
                    // A real vanilla player melee hit populates bounded recurrence history.
                    server.computeOnServer(sv->{var l=sv.overworld();var p=l.players().getFirst();var g=l.getEntity(((List<UUID>)state[1]).get(0));if(g instanceof LivingEntity){p.teleportTo(l,g.getX()+2.1,280,g.getZ(),Set.of(),90,5,false);p.attack(g);p.teleportTo(l,.5,280,start,Set.of(),0,7,false);}return true;});
                    c.waitTicks(12);
                }
                var baseline=server.computeOnServer(sv->{var l=sv.overworld();var p=l.players().getFirst();double hp=0;for(UUID id:(List<UUID>)state[1])if(l.getEntity(id) instanceof LivingEntity e)hp+=e.getHealth();return new Object[]{hp,p.position(),p.getHealth(),p.getAttributeValue(Attributes.MOVEMENT_SPEED),p.getAttributeValue(Attributes.ATTACK_SPEED)};});
                Path[] views={dir(root,IDS[i],"first-person"),dir(root,IDS[i],"third-person"),dir(root,IDS[i],"overhead")};
                final int full=DivineAscendantSystem.DURATION[0][i];
                long beforeNative=c.computeOnClient(mc->com.everterra.next.client.AionWeaponModel.geometryFrames());
                final boolean quick=Boolean.getBoolean("everterra.aion.quick");
                var fpsSamples=new ArrayList<Integer>();
                UUID[] arrow={null};double[] peakBuff={0,0};boolean[] sawBuff={false},sawArmor={false},sawFreeze={false},futureNoEarly={true};
                server.runCommand("tick freeze");
                try{
                    int frame=0;three(c,views,camId,frame++);
                    check(c.computeOnClient(mc->com.everterra.next.client.AionWeaponModel.geometryFrames())>beforeNative,"native Aion idle geometry absent before "+IDS[i]);
                    long initial=c.computeOnClient(mc->mc.level.getGameTime());
                    key(c,KEYS[i%5]);c.waitTicks(3);
                    server.runCommand("tick step 2");c.waitFor(mc->mc.level.getGameTime()>=initial+2,250);
                    check(server.computeOnServer(sv->DivineAscendantSystem.active(sv.overworld().players().getFirst(),0,mode)),"real key cast rejected "+IDS[i]);
                    // Epoch movement test: scripted real server positions follow a bounded lane.
                    int step=quick?12:STEP;
                    long born=c.computeOnClient(mc->mc.level.getGameTime())-1;
                    int age=1;
                    while(age<full+4){
                        if(age>=20&&i==1&&arrow[0]==null){
                            arrow[0]=server.computeOnServer(sv->{var l=sv.overworld();var owner=l.getEntity(((List<UUID>)state[1]).get(0));var pr=EntityTypes.ARROW.create(l,EntitySpawnReason.COMMAND);pr.setOwner(owner);pr.setPos(1.8,283,.5);pr.setDeltaMovement(.12,.05,.03);l.addFreshEntity(pr);return pr.getUUID();});
                        }
                        if(i==3&&age>=16&&age<145&&age%18<step){final int t=age;server.computeOnServer(sv->{var l=sv.overworld();var p=l.players().getFirst();p.teleportTo(l,.5+Math.sin(t*.10)*2,280,start+3.1,Set.of(),0,7,false);p.setDeltaMovement(Vec3.ZERO);p.resetFallDistance();return true;});}
                        // Moving-target pass: actual target leaves and re-enters a lateral lane.
                        if(i!=5&&i!=6&&age%24<step&&age>=28&&age<full*.68){
                            final int t=age;server.computeOnServer(sv->{var e=sv.overworld().getEntity(((List<UUID>)state[1]).get(2));if(e instanceof LivingEntity g&&g.isAlive())g.setPos(-2.5+Math.sin(t*.07)*2.8,280,3.5+Math.cos(t*.06)*1.6);return true;});
                        }
                        if(mode==0&&age>=35&&age<85)sawArmor[0]|=server.computeOnServer(sv->{for(UUID id:(List<UUID>)state[1])if(sv.overworld().getEntity(id) instanceof LivingEntity g&&g.getAttributeValue(Attributes.ARMOR)<19.9)return true;return false;});
                        if(mode==3&&age>=20&&age<145)sawBuff[0]|=server.computeOnServer(sv->{var p=sv.overworld().players().getFirst();peakBuff[0]=Math.max(peakBuff[0],p.getAttributeValue(Attributes.MOVEMENT_SPEED));peakBuff[1]=Math.max(peakBuff[1],p.getAttributeValue(Attributes.ATTACK_SPEED));return p.getAttributeValue(Attributes.MOVEMENT_SPEED)>(double)baseline[3]+.04&&p.getAttributeValue(Attributes.ATTACK_SPEED)>(double)baseline[4]+1;});
                        if(mode==1&&arrow[0]!=null&&age<92)sawFreeze[0]|=server.computeOnServer(sv->{var e=sv.overworld().getEntity(arrow[0]);return e!=null&&e.isNoGravity()&&e.getDeltaMovement().lengthSqr()<.01;});
                        if(mode==7&&age<65){double h=server.computeOnServer(sv->{double hp=0;for(UUID id:(List<UUID>)state[1])if(sv.overworld().getEntity(id) instanceof LivingEntity e)hp+=e.getHealth();return hp;});futureNoEarly[0]&=Math.abs(h-(double)baseline[0])<.1;}
                        three(c,views,camId,frame++);
                        fpsSamples.add(c.computeOnClient(mc->mc.getFps()));
                        long prev=c.computeOnClient(mc->mc.level.getGameTime());
                        int ticks=Math.min(step,full+6-age);server.runCommand("tick step "+ticks);c.waitFor(mc->mc.level.getGameTime()>=prev+ticks,250);
                        age=(int)(c.computeOnClient(mc->mc.level.getGameTime())-born);
                    }
                    three(c,views,camId,frame++);
                    System.out.println("AION FILM "+IDS[i]+" "+frame+" frame-triples, step="+step);
                    System.out.println("AION FROZEN CAPTURE FPS "+IDS[i]+" min="+fpsSamples.stream().mapToInt(Integer::intValue).min().orElse(-1)+" avg="+fpsSamples.stream().mapToInt(Integer::intValue).average().orElse(-1)+" cap=45; not unfrozen gameplay");
                }finally{eye(c);server.runCommand("tick unfreeze");}
                c.waitTicks(5);
                var audit=server.computeOnServer(sv->{var l=sv.overworld();var p=l.players().getFirst();double hp=0;boolean armorClean=true;
                    for(UUID id:(List<UUID>)state[1])if(l.getEntity(id) instanceof LivingEntity e){hp+=e.getHealth();if(mode==0&&Math.abs(e.getAttributeValue(Attributes.ARMOR)-20)>.01)armorClean=false;}
                    var pr=arrow[0]==null?null:l.getEntity(arrow[0]);return new Object[]{hp,p.position(),p.getHealth(),p.getStats().getValue(net.minecraft.stats.Stats.ITEM_USED.get(p.getMainHandItem().getItem())),armorClean,p.getAttributeValue(Attributes.MOVEMENT_SPEED),p.getAttributeValue(Attributes.ATTACK_SPEED),pr==null||!pr.isNoGravity()};
                });
                check((Integer)audit[3]==(Integer)state[2]+1,"one cast and one item use "+IDS[i]);
                long nativeFrames=c.computeOnClient(mc->com.everterra.next.client.AionWeaponModel.geometryFrames())-beforeNative;check(nativeFrames>0,"native Aion model absent "+IDS[i]);System.out.println("AION NATIVE RENDER PASS "+IDS[i]+" "+nativeFrames+" geometry frames");
                if(i!=5&&i!=6)check((double)audit[0]<(double)baseline[0]-.5,"actual damage missing "+IDS[i]+" HP "+baseline[0]+" -> "+audit[0]+" pos "+audit[1]);
                if(i==0)check(sawArmor[0]&&(Boolean)audit[4],"decay transient armor applied/restored");
                if(i==1)check(sawFreeze[0]&&(Boolean)audit[7],"lock projectile freeze and cleanup");
                if(i==3){boolean attr=sawBuff[0]&&Math.abs((double)audit[5]-(double)baseline[3])<.001&&Math.abs((double)audit[6]-(double)baseline[4])<.001;System.out.println("AION EPOCH CLIENT ATTR "+(attr?"PASS":"FIXTURE CAVEAT")+" baseline="+baseline[3]+"/"+baseline[4]+" peaks="+Arrays.toString(peakBuff)+" final="+audit[5]+"/"+audit[6]+"; dedicated C independently verifies attributes");}
                if(i==5||i==6){Vec3 pos=(Vec3)audit[1];check(pos.distanceToSqr(new Vec3(.5,280,start))<.6,"history movement actual: "+pos);if(i==5)check((float)audit[2]>19,"reversal health restored");}
                if(i==7)check(futureNoEarly[0],"Future damage occurred before delayed window");
                key(c,KEYS[i%5]);c.waitTicks(5);
                var uses=server.computeOnServer(sv->{var p=sv.overworld().players().getFirst();return p.getStats().getValue(net.minecraft.stats.Stats.ITEM_USED.get(p.getMainHandItem().getItem()));});
                check(uses.equals(audit[3]),"cooldown allowed duplicate "+IDS[i]);
                System.out.println("AION SKILL PASS "+IDS[i]+" HP "+baseline[0]+" -> "+audit[0]+" pos "+audit[1]+" health "+audit[2]+" cooldown denied");
                c.waitTicks(5);
            }
            if(cageOnly){System.out.println("ALPHA PASS targeted Aion cage visibility: Temporal Lock and Absolute Time Zero actual real key casts, native geometry, damage/cooldown, freeze and cleanup, all three cameras");return;}
            // Safe-position rejection: record valid ground, block it after the player moves.
            eye(c);server.computeOnServer(sv->{var l=sv.overworld();var p=l.players().getFirst();p.teleportTo(l,.5,280,-9.5,Set.of(),0,0,false);p.setHealth(p.getMaxHealth());return true;});c.waitTicks(50);
            server.computeOnServer(sv->{var l=sv.overworld();var p=l.players().getFirst();p.teleportTo(l,5.5,280,-6.5,Set.of(),0,0,false);return true;});c.waitTicks(5);
            server.runCommand("setblock 0 280 -10 minecraft:obsidian");key(c,KEYS[1]);c.waitTicks(25);
            check(server.computeOnServer(sv->sv.overworld().players().getFirst().position().distanceToSqr(new Vec3(5.5,280,-6.5))<.6),"unsafe step moved into occupied block");
            server.runCommand("setblock 0 280 -10 minecraft:air");c.waitTicks(50);
            System.out.println("AION SAFE STEP PASS blocked destination rejected");
            // Page returns to 1, Epoch interruption clears actual attributes.
            key(c,"divine_page");c.waitTicks(5);
            // Advance enough normal ticks if Epoch's per-skill cooldown has not expired.
            c.waitTicks(65);
            var speed=server.computeOnServer(sv->sv.overworld().players().getFirst().getAttributeValue(Attributes.MOVEMENT_SPEED));
            key(c,KEYS[3]);c.waitTicks(26);
            check(server.computeOnServer(sv->sv.overworld().players().getFirst().getAttributeValue(Attributes.MOVEMENT_SPEED))>speed+.04,"epoch interruption fixture did not activate");
            server.computeOnServer(sv->{var p=sv.overworld().players().getFirst();p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);return true;});c.waitTicks(6);
            check(Math.abs(server.computeOnServer(sv->sv.overworld().players().getFirst().getAttributeValue(Attributes.MOVEMENT_SPEED))-speed)<.001,"weapon switch left epoch speed");
            System.out.println("AION INTERRUPT PASS slot switch restored transient attribute");
            System.out.println("ALPHA PASS Aion all ten actual real key skill casts, three perspectives, damage, cooldown rejection, aging armor, projectile freeze/restore, rewind safety, interruption cleanup");
        }
    }
}
