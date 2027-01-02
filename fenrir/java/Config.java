package wolf;
import java.nio.file.*;
import java.util.Properties;
import net.fabricmc.loader.api.FabricLoader;
public final class Config {
    private static final Properties p=new Properties();
    private static double number(String key,double d,double lo,double hi){
        try{double v=Double.parseDouble(p.getProperty(key));return Double.isFinite(v)?Math.clamp(v,lo,hi):d;}
        catch(Exception e){return d;}
    }
    static {
        var path=FabricLoader.getInstance().getConfigDir().resolve("fenrir.properties");
        try{
            if(Files.notExists(path))Files.writeString(path,"health=3000\nperExtraPlayer=0.38\ndamage=1.0\nmaxFury=0.14\nofferings=1\nquality=medium\nshake=0.55\ndebug=false\n",StandardOpenOption.CREATE_NEW);
            try(var in=Files.newInputStream(path)){p.load(in);}
        }catch(java.io.IOException e){System.err.println("Fenrir config: "+e);}
    }
    static final float HP=(float)number("health",3000,500,50000),MULTI=(float)number("perExtraPlayer",.38,0,2),
        DAMAGE=(float)number("damage",1,.1,3),FURY=(float)number("maxFury",.14,0,.35),SHAKE=(float)number("shake",.55,0,1);
    static final int COST=(int)number("offerings",1,0,8);
    static final boolean DEBUG=Boolean.parseBoolean(p.getProperty("debug","false"));
    static final int QUALITY=switch(p.getProperty("quality","medium")){case "low"->0;case "high"->2;default->1;};
}
