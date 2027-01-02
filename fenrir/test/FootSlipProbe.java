package wolf;
import net.minecraft.world.phys.Vec3;
public final class FootSlipProbe {
    public static void main(String[] args){
        boolean old=args.length>0&&args[0].equals("old");
        for(double direction:new double[]{1,-1}){
            double distanceSum=0,max=0;long plantedSamples=0,slides=0;
            for(double speed:new double[]{.35,.5,.75,1.15,1.50}){
                var solver=new WolfClient.Footing();
                Vec3[] last=new Vec3[4];boolean[] wasPlanted=new boolean[4];
                for(int k=0;k<800;k++){
                    double t=k*.25,moved=t*speed;
                    Vec3 at=new Vec3(0,64,moved*direction);
                    Motion r=old?new Motion(Move.PROWL,8,1,0,moved/8,speed,t):new Motion(Move.PROWL,8,1,0,moved/8,speed,t,direction);
                    Vec3[] locals=solver.solve(r,at);
                    for(int i=0;i<4;i++){
                        Vec3 pos=r.world(locals[i],at);
                        boolean plant=r.paw(i).y<.48002;
                        if(plant&&wasPlanted[i]&&last[i]!=null){
                            double drift=pos.subtract(last[i]).horizontalDistance();
                            distanceSum+=drift;max=Math.max(max,drift);plantedSamples++;if(drift>.10)slides++;
                        }
                        last[i]=pos;wasPlanted[i]=plant;
                    }
                }
            }
            System.out.printf("%s %s PLANTED_SAMPLES=%d MEAN_DRIFT_PER_QUARTERTICK=%.6f MAX_DRIFT=%.6f SLIDES_GT_0_1=%d%n",old?"OLD":"NEW",direction>0?"FORWARD":"BACK",plantedSamples,distanceSum/Math.max(1,plantedSamples),max,slides);
        }
    }
}
