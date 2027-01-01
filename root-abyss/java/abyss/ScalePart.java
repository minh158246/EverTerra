package abyss;

import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.*;

/** Temporary contact proxies. The server reconstructs them after loading the parent. */
public final class ScalePart extends Entity {
    Nidhogg owner;
    int index;
    public ScalePart(EntityType<ScalePart> t,Level l){super(t,l);noPhysics=true;setNoGravity(true);}
    protected void defineSynchedData(SynchedEntityData.Builder b){}
    protected void readAdditionalSaveData(ValueInput data){}
    protected void addAdditionalSaveData(ValueOutput data){}
    public boolean isPickable(){return true;}
    public boolean canBeHitByProjectile(){return true;}
    public boolean hurtServer(ServerLevel l,DamageSource s,float amount){
        return owner!=null&&owner.isAlive()&&owner.strike(l,index,s,amount);
    }
    public void tick(){
        super.tick();
        if(!level().isClientSide()&&(owner==null||!owner.isAlive()||owner.level()!=level()))discard();
    }
}
