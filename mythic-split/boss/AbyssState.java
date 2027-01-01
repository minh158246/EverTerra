package com.everterra.next.boss;
import net.minecraft.server.level.ServerLevel;
import static abyss.RootAbyss.WON;

public final class AbyssState {
    public static boolean won(ServerLevel l){return BossLedger.get(l).number(WON)!=0;}
    public static boolean win(ServerLevel l){
        if(l.dimension()!=myth.travel.Passage.LAND||won(l))return false;
        BossLedger.get(l).write(WON,1);return true;
    }
}
