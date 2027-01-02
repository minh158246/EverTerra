package bell;
import java.util.Locale;
public enum Art {
    WakeUpFromMountZhong(0,55,102,0,1),
    DaybreakGaze(1,60,105,243,1),
    NightfallNineDarknesses(1,49,133,232,0),
    ScarletSerpentSweep(1,40,118,195,0),
    TorchBreath(1,48,110,213,1),
    WinterBreath(2,43,132,318,0),
    SummerBreath(2,51,121,303,1),
    HeavenSplittingWind(2,43,132,302,1),
    RedRainNorthernWilderness(2,50,139,336,0),
    EclipseJudgment(3,50,150,331,2),
    TorchOfNineDarknesses(3,49,192,454,2),
    PrimordialDaybreak(3,60,113,353,1),
    EternalNightCollapse(3,114,170,557,0),
    PhaseTransition(0,46,92,0,2),DeathCollapse(0,64,106,0,0);
    final int phase,hit,end,cooldown,eyes;
    static final Art[] ALL=values();
    Art(int p,int h,int e,int c,int light){phase=p;hit=h;end=e;cooldown=c;eyes=light;}
    String key(){return name().replaceAll("([a-z])([A-Z])","$1_$2").toLowerCase(Locale.ROOT);}
    String label(){return name().replaceAll("([a-z])([A-Z])","$1 $2");}
    boolean skill(){return phase!=0;}
}
