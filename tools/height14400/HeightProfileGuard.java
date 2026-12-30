package com.everterra.height14400;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import net.fabricmc.loader.api.FabricLoader;

/** The 24/16/24 coordinate format is intentionally opt-in and cannot open an unmarked old world. */
public final class HeightProfileGuard {
    public static final String FORMAT="EverTerra-Height14400-v1:24/16/24;section-int;X/Z=8000000";
    public static final String PROFILE="everterra-height14400.profile";
    public static final String WORLD="everterra-height14400.world";
    private static Path root;
    private HeightProfileGuard(){}
    public static synchronized void requireProfile(){
        if(root!=null)return;
        if(FabricLoader.getInstance().getEnvironmentType()==net.fabricmc.api.EnvType.SERVER&&!Boolean.getBoolean("everterra.height14400.testDedicated"))throw new IllegalStateException("Height14400 preview is singleplayer only until a multiplayer format handshake is implemented.");
        if(!Boolean.getBoolean("everterra.height14400"))throw new IllegalStateException("EverTerra Height14400 must use a separate profile with JVM argument -Deverterra.height14400=true");
        try{
            Path r=FabricLoader.getInstance().getGameDir().toRealPath();
            Path marker=r.resolve(PROFILE);
            if(!Files.isRegularFile(marker,LinkOption.NOFOLLOW_LINKS)||!Files.readString(marker,StandardCharsets.UTF_8).trim().equals(FORMAT))throw new IllegalStateException("Missing dedicated Height14400 profile marker. Do not load ordinary saves.");
            root=r;
        }catch(IOException e){throw new IllegalStateException("Height14400 profile verification failed",e);}
    }
    public static synchronized void prepareWorld(Path path){
        requireProfile();
        try{
            Path p=path.toAbsolutePath().normalize();
            if(!p.startsWith(root)||p.equals(root))throw new IllegalStateException("Height14400 world must be inside its isolated game directory: "+p);
            // Reject symlink/substitution through an existing parent, before creating any marker.
            Path probe=p;
            while(!Files.exists(probe,LinkOption.NOFOLLOW_LINKS))probe=probe.getParent();
            if(!probe.toRealPath().startsWith(root))throw new IllegalStateException("Height14400 world path escapes isolated profile");
            Path marker=p.resolve(WORLD);
            if(Files.exists(marker,LinkOption.NOFOLLOW_LINKS)){
                if(!Files.isRegularFile(marker,LinkOption.NOFOLLOW_LINKS)||!Files.readString(marker,StandardCharsets.UTF_8).trim().equals(FORMAT))throw new IllegalStateException("Wrong Height14400 save format");
                return;
            }
            if(Files.isDirectory(p)){
                try(var entries=Files.list(p)){
                    if(entries.anyMatch(q->!q.getFileName().toString().equals("datapacks")))throw new IllegalStateException("Refusing existing unmarked Minecraft world: "+p+". Make a NEW world.");
                }
            }
            Files.createDirectories(p);
            Files.writeString(marker,FORMAT+"\n",StandardCharsets.UTF_8,StandardOpenOption.CREATE_NEW);
            System.out.println("HEIGHT14400 NEW WORLD FORMAT "+p.getFileName());
        }catch(IOException e){throw new IllegalStateException("Height14400 could not validate world",e);}
    }
}

