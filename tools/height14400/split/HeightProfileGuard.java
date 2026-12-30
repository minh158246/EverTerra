package com.everterra.height14400;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import net.fabricmc.loader.api.FabricLoader;

/** Installing the mod opts into a different coordinate encoding. Worlds never opt in implicitly. */
public final class HeightProfileGuard {
    public static final String C9_FORMAT="EverTerra-C9-P144:24/16/24;section-int;X/Z=8000000";
    public static final String STANDALONE_FORMAT="EverTerra-HeightEngine-v1:24/16/24;section-int;X/Z=8000000";
    public static final String PROFILE="everterra-height14400.profile";
    public static final String WORLD="everterra-height14400.world";
    private static Path root;
    private static String format;
    private HeightProfileGuard(){}
    public static synchronized void requireProfile(){
        if(root!=null)return;
        var loader=FabricLoader.getInstance();
        boolean c9=loader.isModLoaded("everterra_c9");
        if(loader.getEnvironmentType()==net.fabricmc.api.EnvType.SERVER &&
           !(c9 && Boolean.getBoolean("everterra.c9.dedicated")) &&
           !(loader.isModLoaded("everterra_height_engine_audit") && Boolean.getBoolean("everterra.height.auditDedicated")))
            throw new IllegalStateException("Height Engine standalone is singleplayer only; C9 dedicated needs its matching handshake and explicit server flag.");
        try{
            Path r=loader.getGameDir().toRealPath();
            String desired=c9?C9_FORMAT:STANDALONE_FORMAT;
            Path marker=r.resolve(PROFILE);
            // First launch: authorize this instance only. Existing worlds are separately checked before access.
            if(!Files.exists(marker,LinkOption.NOFOLLOW_LINKS))
                Files.writeString(marker,desired+"\n",StandardCharsets.UTF_8,StandardOpenOption.CREATE_NEW);
            if(!Files.isRegularFile(marker,LinkOption.NOFOLLOW_LINKS)||!Files.readString(marker,StandardCharsets.UTF_8).trim().equals(desired))
                throw new IllegalStateException("Wrong Height Engine profile mode. Create a separate new instance; never edit markers to force old saves.");
            root=r;format=desired;
            System.out.println("HEIGHT ENGINE PROFILE PASS mode="+(c9?"C9":"standalone"));
        }catch(IOException e){throw new IllegalStateException("Height Engine profile verification failed",e);}
    }
    public static synchronized void prepareWorld(Path path){
        requireProfile();
        try{
            Path p=path.toAbsolutePath().normalize();
            if(!p.startsWith(root)||p.equals(root))throw new IllegalStateException("Height Engine world must be inside its isolated game directory: "+p);
            Path probe=p;
            while(!Files.exists(probe,LinkOption.NOFOLLOW_LINKS))probe=probe.getParent();
            if(!probe.toRealPath().startsWith(root))throw new IllegalStateException("Height Engine world path escapes isolated profile");
            Path marker=p.resolve(WORLD);
            if(Files.exists(marker,LinkOption.NOFOLLOW_LINKS)){
                if(!Files.isRegularFile(marker,LinkOption.NOFOLLOW_LINKS)||!Files.readString(marker,StandardCharsets.UTF_8).trim().equals(format))
                    throw new IllegalStateException("Wrong Height Engine save format or mode. Do not open a C9 world without C9.");
                return;
            }
            if(Files.isDirectory(p)){
                try(var entries=Files.list(p)){
                    if(entries.anyMatch(q->!q.getFileName().toString().equals("datapacks")))
                        throw new IllegalStateException("Refusing existing unmarked Minecraft world: "+p+". Make a NEW world.");
                }
            }
            Files.createDirectories(p);
            Files.writeString(marker,format+"\n",StandardCharsets.UTF_8,StandardOpenOption.CREATE_NEW);
            System.out.println("HEIGHT ENGINE NEW WORLD FORMAT "+p.getFileName());
        }catch(IOException e){throw new IllegalStateException("Height Engine could not validate world",e);}
    }
}
