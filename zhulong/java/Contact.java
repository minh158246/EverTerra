package bell;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
public final class Contact extends Entity{
    Dragon owner;
    static final EntityDataAccessor<Float> SIZE=SynchedEntityData.defineId(Contact.class,EntityDataSerializers.FLOAT);
    public Contact(EntityType<Contact> t,Level l){super(t,l);noPhysics=true;setNoGravity(true);}
    protected void defineSynchedData(SynchedEntityData.Builder b){b.define(SIZE,3.6f);}
    public void onSyncedDataUpdated(EntityDataAccessor<?> key){
        super.onSyncedDataUpdated(key);
        if(key==SIZE)refreshDimensions();
    }
    public EntityDimensions getDimensions(Pose pose){
        float width=entityData.get(SIZE);return EntityDimensions.scalable(width,width);
    }
    protected void readAdditionalSaveData(ValueInput v){}
    protected void addAdditionalSaveData(ValueOutput v){}
    public boolean isPickable(){return true;}
    public boolean canBeHitByProjectile(){return true;}
    public boolean hurtServer(ServerLevel l,DamageSource s,float amount){return owner!=null&&owner.isAlive()&&owner.hurtServer(l,s,amount);}
    public void tick(){super.tick();if(!level().isClientSide()&&(owner==null||owner.isRemoved()))discard();}
}
