package com.everterra.next.client;

import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.LoggerFactory;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Locale;
import java.util.Properties;

/** Client-only Olympian effects budget. Never changes hitboxes, damage, clocks or model assets. */
public final class OlympianMiniBossQuality {
    private static final org.slf4j.Logger LOG=LoggerFactory.getLogger("everterra_next/olympian-quality");
    private static int quality=3;
    private static double shake=1;
    private OlympianMiniBossQuality(){}
    public static int level(){return quality;}
    public static double density(){return switch(quality){case 0->.40;case 1->.62;case 2->.82;default->1;};}
    /** Essential silhouettes use the lower LOD rather than disappearing. */
    public static boolean fine(double distanceSq){double radius=switch(quality){case 0->13;case 1->20;case 2->28;default->36;};return distanceSq<radius*radius;}
    /** Optional detail only — never gates actual attack front, danger zones, or primary animation. */
    public static boolean secondary(double distanceSq){double radius=switch(quality){case 0->9;case 1->16;case 2->26;default->40;};return distanceSq<radius*radius;}
    public static double cameraShake(){return shake;}
    public static void register(){
        var path=FabricLoader.getInstance().getConfigDir().resolve("everterra-olympian-client.properties");
        Properties p=new Properties();
        try{
            if(Files.isRegularFile(path)){try(var in=Files.newBufferedReader(path)){p.load(in);}}
            else{
                Files.createDirectories(path.getParent());p.setProperty("quality","ULTRA");p.setProperty("cameraShake","1.0");
                try(var out=Files.newBufferedWriter(path)){p.store(out,"Olympian miniboss client-only visuals. quality: LOW, MEDIUM, HIGH, ULTRA. cameraShake: 0.0 (off) to 1.0 (full). Restart client after changing. All combat silhouettes and attacks remain visible on LOW.");}
            }
            quality=switch(p.getProperty("quality","ULTRA").trim().toUpperCase(Locale.ROOT)){case "LOW"->0;case "MEDIUM"->1;case "HIGH"->2;case "ULTRA"->3;default->{LOG.warn("Unknown Olympian quality; using HIGH");yield 2;}};
            try{double q=Double.parseDouble(p.getProperty("cameraShake","1.0"));shake=Double.isFinite(q)?Math.clamp(q,0,1):1;}catch(NumberFormatException ignored){shake=1;}
        }catch(IOException|SecurityException e){LOG.warn("Cannot load Olympian client settings; using safe defaults",e);}
    }
}
