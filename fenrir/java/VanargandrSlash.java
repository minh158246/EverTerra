package wolf;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.network.syncher.*;
/** Ephemeral, non-colliding visual pulse with synchronized caster identity.
 * Damage remains in VanargandrSkill; this entity is never saved or summonable. */
public final class VanargandrSlash extends Entity {
    private static final EntityDataAccessor<Integer> CASTER=SynchedEntityData.defineId(VanargandrSlash.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> MAIN=SynchedEntityData.defineId(VanargandrSlash.class,EntityDataSerializers.BOOLEAN);
    public VanargandrSlash(EntityType<VanargandrSlash> type,Level level){super(type,level);noPhysics=true;setNoGravity(true);}
    @Override protected void defineSynchedData(SynchedEntityData.Builder b){b.define(CASTER,-1);b.define(MAIN,true);}
    public void wielder(int id,boolean main){entityData.set(CASTER,id);entityData.set(MAIN,main);}
    public int caster(){return entityData.get(CASTER);}
    public boolean main(){return entityData.get(MAIN);}
    @Override protected void readAdditionalSaveData(ValueInput in){}
    @Override protected void addAdditionalSaveData(ValueOutput out){}
    @Override public boolean hurtServer(net.minecraft.server.level.ServerLevel level,net.minecraft.world.damagesource.DamageSource source,float amount){return false;}
    @Override public void tick(){super.tick();if(!level().isClientSide()&&tickCount>=19)discard();}
}

