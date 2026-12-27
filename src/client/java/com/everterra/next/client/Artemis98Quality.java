package com.everterra.next.client;
import net.fabricmc.loader.api.FabricLoader;
import java.nio.file.*;
import java.io.*;
import java.util.Properties;
/** Client-only visuals. Changing quality never changes gameplay. */
public final class Artemis98Quality{
    private static int quality=3;
    private Artemis98Quality(){}
    public static int get(){return quality;}
    public static void register(){
        try{
            var path=FabricLoader.getInstance().getConfigDir().resolve("everterra-artemis99-client.properties");
            Properties p=new Properties();
            if(Files.exists(path)){try(var in=Files.newBufferedReader(path)){p.load(in);}}
            else{p.setProperty("quality","ULTRA");try(var out=Files.newBufferedWriter(path)){p.store(out,"LOW, MEDIUM, HIGH, ULTRA. Client visuals only.");}}
            quality=switch(p.getProperty("quality","ULTRA").toUpperCase(java.util.Locale.ROOT)){case "LOW"->0;case "MEDIUM"->1;case "ULTRA"->3;default->2;};
        }catch(IOException ignored){}
    }
}