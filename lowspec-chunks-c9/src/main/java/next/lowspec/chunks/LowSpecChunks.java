package next.lowspec.chunks;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.TicketType;
import com.everterra.next.c9.LowSpecFrontierBridge;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** One optional bounded job per server. No persistent tickets. */
public final class LowSpecChunks implements ModInitializer {
    private static final Logger LOG=LoggerFactory.getLogger("LowSpec Chunks");
    static final TicketType WARM=new TicketType(1201,TicketType.FLAG_LOADING);
    static Preparation job;
    private static long began;
    @Override public void onInitialize() {
        Registry.register(BuiltInRegistries.TICKET_TYPE,Identifier.parse("lowspec_chunks:warm"),WARM);
        ServerTickEvents.START_SERVER_TICK.register(server->began=System.nanoTime());
        ServerTickEvents.END_SERVER_TICK.register(server->{
            if(job==null||job.done())return;
            job.tick(System.nanoTime()-began);
            if(job.done())LOG.info("{}",job.status());
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(server->{
            if(job!=null&&!job.done())job.cancel();
            job=null;
            LOG.info("{}",stats());
        });
        CommandRegistrationCallback.EVENT.register((dispatcher,access,env)->{
            var cmd=Commands.literal("lschunks").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS));
            cmd.executes(c->report(c.getSource()));
            cmd.then(Commands.literal("status").executes(c->report(c.getSource())));
            cmd.then(Commands.literal("start").then(Commands.argument("radius",IntegerArgumentType.integer(0,16))
                .executes(c->{
                    var source=c.getSource();var at=source.getPosition();
                    return start(source,(int)Math.floor(at.x),(int)Math.floor(at.z),IntegerArgumentType.getInteger(c,"radius"));
                })));
            cmd.then(Commands.literal("at").then(Commands.argument("x",IntegerArgumentType.integer(-29999984,29999984))
                .then(Commands.argument("z",IntegerArgumentType.integer(-29999984,29999984))
                .then(Commands.argument("radius",IntegerArgumentType.integer(0,16))
                .executes(c->start(c.getSource(),IntegerArgumentType.getInteger(c,"x"),
                    IntegerArgumentType.getInteger(c,"z"),IntegerArgumentType.getInteger(c,"radius")))))));
            // Explicit per-realm command, bounded to 81 XZ columns on tall C9.
            cmd.then(Commands.literal("realm").then(Commands.argument("id",IntegerArgumentType.integer(1,9))
                .then(Commands.argument("x",IntegerArgumentType.integer(-7999984,7999984))
                .then(Commands.argument("z",IntegerArgumentType.integer(-7999984,7999984))
                .then(Commands.argument("radius",IntegerArgumentType.integer(0,4))
                .executes(c->startRealm(c.getSource(),IntegerArgumentType.getInteger(c,"id"),
                    IntegerArgumentType.getInteger(c,"x"),IntegerArgumentType.getInteger(c,"z"),
                    IntegerArgumentType.getInteger(c,"radius"))))))));
            for(String action:new String[]{"pause","resume","cancel"})
                cmd.then(Commands.literal(action).executes(c->{
                    if(job==null||job.done())return error(c.getSource(),"No active chunk preparation");
                    if(action.equals("cancel"))job.cancel();
                    else job.paused=action.equals("pause");
                    return report(c.getSource());
                }));
            dispatcher.register(cmd);
        });
        LOG.info("Initialized. {}",stats());
    }
    private static int start(CommandSourceStack source,int x,int z,int radius){
        if(job!=null&&!job.done())return error(source,"Another region is already being prepared");
        try{job=new Preparation(source.getLevel(),x,z,radius);}
        catch(IllegalArgumentException e){return error(source,e.getMessage());}
        return report(source);
    }
    private static int startRealm(CommandSourceStack source,int realm,int x,int z,int radius){
        if(job!=null&&!job.done())return error(source,"Another region is already being prepared");
        // Gate before any C9 classes are resolved in a standalone environment.
        var mod=net.fabricmc.loader.api.FabricLoader.getInstance().getModContainer("everterra_c9");
        if(mod.isEmpty()||!mod.get().getMetadata().getVersion().getFriendlyString().equals("1.0.0-preview.144.25"))
            return error(source,"Realm preparation requires EverTerra C9 P144.25; use normal start/at for other worlds");
        try{job=new Preparation(source.getLevel(),x,z,radius,realm);}
        catch(IllegalArgumentException e){return error(source,e.getMessage());}
        return report(source);
    }
    private static int error(CommandSourceStack source,String text){
        source.sendFailure(Component.literal(text));return 0;
    }
    private static String stats(){
        return "sparseHeights="+SparseHeights.ENABLED+" scans="+SparseHeights.calls.sum()+
            " skippedSections="+SparseHeights.skipped.sum();
    }
    private static int report(CommandSourceStack source){
        var message=(job==null?"idle":job.status())+" | "+stats();
        source.sendSuccess(()->Component.literal(message),false);
        return 1;
    }
}
