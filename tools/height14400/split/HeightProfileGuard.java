package com.everterra.height14400;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import net.fabricmc.loader.api.FabricLoader;

/** Coordinate encoding is opted into per game profile AND per save. */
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
            if(!Files.exists(marker,LinkOption.NOFOLLOW_LINKS))
                Files.writeString(marker,desired+"\n",StandardCharsets.UTF_8,StandardOpenOption.CREATE_NEW);
            if(!Files.isRegularFile(marker,LinkOption.NOFOLLOW_LINKS)||!Files.readString(marker,StandardCharsets.UTF_8).trim().equals(desired))
                throw new IllegalStateException("Wrong Height Engine profile mode. Create a separate new instance; never edit markers to force old saves.");
            root=r;format=desired;
            System.out.println("HEIGHT ENGINE PROFILE PASS mode="+(c9?"C9":"standalone"));
        }catch(IOException e){throw new IllegalStateException("Height Engine profile verification failed",e);}
    }

    /** Checked failure: both vanilla world-opening and world-creation flows handle IOException. */
    public static final class SaveRejected extends IOException {
        public SaveRejected(String message){super(message);}
        public SaveRejected(String message,Throwable cause){super(message,cause);}
    }

    /**
     * Storage root is supplied by the very LevelStorageSource about to open the save, not
     * inferred from Fabric's game directory. Launchers may separate these, including drives.
     * Only immediate children of that canonical storage root are legal; reject path escapes,
     * symlink/junction redirection, unmarked nonempty saves and mismatched coordinate formats.
     */
    public static synchronized void prepareWorld(Path path,Path storageRoot) throws IOException {
        requireProfile();
        try{
            Path declared=storageRoot.toAbsolutePath();
            Path requested=path.toAbsolutePath();
            if(requested.getParent()==null || !requested.getParent().equals(declared) || requested.getFileName().toString().equals(".") || requested.getFileName().toString().equals(".."))
                throw new SaveRejected("Invalid world location: use a direct child of the configured saves directory.");
            Path storage=declared.toRealPath();
            if(!Files.isDirectory(storage,LinkOption.NOFOLLOW_LINKS))
                throw new SaveRejected("The configured saves directory is not a directory.");
            Path p=storage.resolve(requested.getFileName());
            if(Files.exists(p,LinkOption.NOFOLLOW_LINKS)){
                if(!Files.isDirectory(p,LinkOption.NOFOLLOW_LINKS) || !p.toRealPath().equals(p))
                    throw new SaveRejected("World folder cannot be a redirect or link outside the configured saves directory.");
            }
            Path marker=p.resolve(WORLD);
            if(Files.exists(marker,LinkOption.NOFOLLOW_LINKS)){
                if(!Files.isRegularFile(marker,LinkOption.NOFOLLOW_LINKS)||!Files.readString(marker,StandardCharsets.UTF_8).trim().equals(format))
                    throw new SaveRejected("Wrong Height Engine save format or mode. Use its matching mod profile.");
                return;
            }
            if(Files.isDirectory(p,LinkOption.NOFOLLOW_LINKS)){
                try(var entries=Files.list(p)){
                    if(entries.anyMatch(q->!q.getFileName().toString().equals("datapacks") || !Files.isDirectory(q,LinkOption.NOFOLLOW_LINKS)))
                        throw new SaveRejected("Refusing existing unmarked Minecraft world. Create a NEW world; do not edit or add a marker to old saves.");
                }
            }else{
                Files.createDirectory(p);
            }
            if(!p.toRealPath().equals(p)) throw new SaveRejected("World folder changed location during preparation.");
            Files.writeString(marker,format+"\n",StandardCharsets.UTF_8,StandardOpenOption.CREATE_NEW);
            System.out.println("HEIGHT ENGINE NEW WORLD FORMAT "+p.getFileName()+" externalStorage="+!storage.startsWith(root));
        }catch(SaveRejected e){throw e;}
         catch(IOException e){throw new SaveRejected("Height Engine could not validate world storage: "+e.getMessage(),e);}
    }
}
