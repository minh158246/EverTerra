package wolf;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.state.level.CameraRenderState;
public final class Shake{
    public static void apply(CameraRenderState state){
        var mc=Minecraft.getInstance();
        if(Config.SHAKE==0||mc.level==null||mc.player==null||state.viewRotationMatrix==null)return;
        for(var w:mc.level.getEntitiesOfClass(Fenrir.class,mc.player.getBoundingBox().inflate(50))){
            int d=w.age()-(w.move()==Move.RAGNAROK_END_OF_THE_GODS&&w.age()>190?232:w.move().nextImpact(w.age()));if(d<0||d>7||w.move()==Move.PROWL)continue;
            float intensity=Config.SHAKE*(1-d/8f)*Math.max(0,1-w.distanceTo(mc.player)/50f);
            state.viewRotationMatrix.rotateLocalX(.026f*intensity*(float)Math.sin(d*2.37));
        }
    }
}
