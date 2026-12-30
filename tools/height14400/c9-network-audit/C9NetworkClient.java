package everterra.alpha;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import com.everterra.next.c9.C9;
public final class C9NetworkClient implements FabricClientGameTest{
    static void ck(boolean yes,String why){if(!yes)throw new IllegalStateException(why);}
    public void runTest(ClientGameTestContext c){
        int port=Integer.getInteger("c9.networkPort",25581);String addr="127.0.0.1:"+port;
        var inspection=new java.util.concurrent.atomic.AtomicReference<String>();
        c.runOnClient(mc->{
            net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.GAME.register((message,overlay)->{
                String line=message.getString();
                if(line.contains("Mortal Midgard")&&line.contains("breeze ")&&line.contains("%")&&line.contains("Vitality "))
                    inspection.set(line);
            });
            mc.options.renderDistance().set(2);mc.options.simulationDistance().set(5);mc.options.framerateLimit().set(30);
            ConnectScreen.startConnecting(new TitleScreen(),mc,ServerAddress.parseString(addr),new ServerData("C9 audit",addr,ServerData.Type.LAN),false,null);
        });
        c.waitFor(mc->mc.player!=null&&mc.level!=null,3600);
        ck(c.computeOnClient(mc->!mc.player.connection.getConnection().isMemoryConnection()&&mc.level.getMinY()==-2032&&mc.level.getMaxY()==14399),"real network height handshake");
        c.waitFor(mc->{if(mc.player==null||mc.level==null)return false;var b=mc.level.getBlockState(mc.player.blockPosition().below());return mc.player.getY()>60&&mc.player.getY()<320&&(b.is(C9.HEART)||b.is(C9.APERTURE));},3600);
        System.out.println("C9 NETWORK CLIENT Heart synced");
        // A teleport sends chunks before the server receives the client's loaded/position
        // acknowledgement. Wait for the actual game screen and settled position.
        c.waitFor(mc->mc.player!=null&&mc.player.onGround()&&mc.gui.screen()==null,1200);
        c.waitTicks(60);
        ck(c.computeOnClient(mc->{
            var root=mc.player.connection.getCommands().getRoot().getChild("c9");
            return root!=null&&root.getChild("travel")!=null&&root.getChild("return")!=null&&root.getChild("inspect")!=null&&
                root.getChild("unlock")==null&&root.getChild("layer")==null&&root.getChild("validate_seals")==null;
        }),"non-operator command tree");
        System.out.println("C9 NETWORK CLIENT scoped commands PASS");
        for(int retry=0;retry<3;retry++){
            if(c.computeOnClient(mc->Math.abs(mc.player.getY()-3073)<.1))break;
            c.runOnClient(mc->{
                var p=mc.player.blockPosition().below();
                if(mc.player.getY()>320||!mc.level.getBlockState(p).is(C9.HEART)&&!mc.level.getBlockState(p).is(C9.APERTURE))return;
                var result=mc.gameMode.useItemOn(mc.player,net.minecraft.world.InteractionHand.MAIN_HAND,
                    new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(p).add(0,.499,0),net.minecraft.core.Direction.UP,p,false));
                System.out.println("C9 NETWORK CLICK "+p+" result="+result+" pos="+mc.player.position());
            });
            c.waitTicks(120);
        }
        c.waitFor(mc->mc.player!=null&&Math.abs(mc.player.getY()-3073)<.1,1200);
        ck(c.computeOnClient(mc->mc.player.isAlive()),"network Midgard arrival");System.out.println("C9 NETWORK CLIENT Midgard PASS");
        c.waitFor(mc->mc.player!=null&&mc.player.onGround()&&mc.gui.screen()==null,1200);
        c.runOnClient(mc->mc.player.connection.sendCommand("c9 inspect"));
        c.waitFor(mc->inspection.get()!=null,600);
        System.out.println("C9 NETWORK INSPECT PASS "+inspection.get());
        c.waitTicks(50);
        for(int retry=0;retry<3;retry++){
            if(c.computeOnClient(mc->mc.player.getY()>60&&mc.player.getY()<320))break;
            c.runOnClient(mc->{
                if(Math.abs(mc.player.getY()-3073)>.1)return;
                var p=mc.player.blockPosition().below();
                if(!mc.level.getBlockState(p).is(C9.HEART)&&!mc.level.getBlockState(p).is(C9.APERTURE))return;
                var result=mc.gameMode.useItemOn(mc.player,net.minecraft.world.InteractionHand.MAIN_HAND,
                    new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(p).add(0,.499,0),net.minecraft.core.Direction.UP,p,false));
                System.out.println("C9 NETWORK RETURN CLICK "+p+" result="+result);
            });
            c.waitTicks(120);
        }
        c.waitFor(mc->mc.player!=null&&mc.player.getY()>60&&mc.player.getY()<320,1200);
        ck(c.computeOnClient(mc->mc.player.isAlive()),"network return");
        c.waitFor(mc->mc.player!=null&&mc.level!=null&&mc.player.onGround()&&mc.gui.screen()==null
            &&mc.level.getBlockState(mc.player.blockPosition().below()).is(C9.HEART),1200);
        System.out.println("C9 NETWORK CLIENT Heart return synced");
        c.waitTicks(20);
        c.runOnClient(mc->mc.player.connection.getConnection().disconnect(net.minecraft.network.chat.Component.literal("C9 QA complete")));
        c.waitFor(mc->mc.player==null&&mc.level==null,600);
        c.runOnClient(mc->mc.setScreenAndShow(new TitleScreen()));
        c.waitFor(mc->mc.gui.screen() instanceof TitleScreen,100);
        System.out.println("C9 NETWORK CLIENT PASS real TCP, physical altitude, travel, return and clean disconnect");
    }
}
