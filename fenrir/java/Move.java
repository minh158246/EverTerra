package wolf;
// windup, contact, end, cooldown, first phase, preferred range
public enum Move {
    PROWL(0,0,16,0,1,0),
    GODBREAKER_FANG(18,25,41,120,1,18),
    RENDING_CLAWS(14,21,74,160,1,22),
    CALAMITY_POUNCE(19,51,74,240,1,70),
    GLEIPNIRS_WRATH(20,39,70,360,1,45),
    HOWL_OF_FIMBULWINTER(22,27,86,460,1,65),
    VANARGANDRS_HUNT(18,30,148,480,1,150),
    RIVER_OF_VAN(21,31,119,440,2,55),
    DIVINE_FLESH_REND(20,27,70,520,2,16),
    EARTHSHATTER_RAMPAGE(18,32,103,560,2,80),
    FETTERSTORM(22,48,134,680,2,82),
    RAVENOUS_TRENCH(20,38,116,660,2,66),
    ECLIPSE_HUNGER(25,56,156,1200,3,105),
    ODINS_DEMISE(36,60,92,960,3,65),
    DEVOUR_THE_NINE_REALMS(32,49,190,1400,3,120),
    RAGNAROK_END_OF_THE_GODS(35,67,286,2200,3,150),
    AWAKEN(0,50,96,0,1,0),SHATTER(15,61,90,0,2,0),UNBIND(23,84,120,0,3,0),
    STAGGER(0,0,26,0,1,0),FALL(0,39,102,0,1,0);
    public final int wind,hit,end,cooldown,phase,range;
    public static final Move[] ALL=values();
    Move(int w,int h,int e,int cooldown,int phase,int range){wind=w;hit=h;end=e;this.cooldown=cooldown;this.phase=phase;this.range=range;}
    public String id(){return name().toLowerCase(java.util.Locale.ROOT);}
    public String title(){
        StringBuilder b=new StringBuilder();
        for(var s:id().split("_"))b.append(Character.toUpperCase(s.charAt(0))).append(s.substring(1)).append(' ');
        return b.toString().trim();
    }
    public boolean skill(){return ordinal()>=1&&ordinal()<=15;}
    public boolean breakFree(){return this==SHATTER||this==UNBIND||this==AWAKEN;}
    public boolean jaw(){return this==GODBREAKER_FANG||this==VANARGANDRS_HUNT||this==DIVINE_FLESH_REND||this==ODINS_DEMISE;}
    public int nextImpact(double t){
        if(this==VANARGANDRS_HUNT||this==EARTHSHATTER_RAMPAGE||this==RAGNAROK_END_OF_THE_GODS){
            int period=this==VANARGANDRS_HUNT?45:this==EARTHSHATTER_RAMPAGE?24:35;
            return hit+period*Math.clamp((int)Math.floor((t-hit+period*.48)/period),0,2);
        }
        if(this==RENDING_CLAWS)return t<31?21:t<51?41:61;
        return hit;
    }
}
