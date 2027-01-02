package abyss;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.*;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
public final class GearRootFx extends Entity {
    static final EntityDataAccessor<Integer> KIND=SynchedEntityData.defineId(GearRootFx.class,EntityDataSerializers.INT);
    static final EntityDataAccessor<Float> DIST=SynchedEntityData.defineId(GearRootFx.class,EntityDataSerializers.FLOAT);
    static final EntityDataAccessor<Float> RISE=SynchedEntityData.defineId(GearRootFx.class,EntityDataSerializers.FLOAT);
    public GearRootFx(EntityType<GearRootFx> t,Level l){super(t,l);noPhysics=true;setNoGravity(true);}
    protected void defineSynchedData(SynchedEntityData.Builder b){b.define(KIND,0);b.define(DIST,0f);b.define(RISE,0f);}
    public void kind(int k){entityData.set(KIND,k);}
    public int kind(){return entityData.get(KIND);}
    public void drain(float dist,float rise){entityData.set(DIST,dist);entityData.set(RISE,rise);}
    public float distance(){return entityData.get(DIST);}
    public float rise(){return entityData.get(RISE);}
    protected void readAdditionalSaveData(ValueInput i){}
    protected void addAdditionalSaveData(ValueOutput o){}
    public boolean hurtServer(ServerLevel l,DamageSource d,float a){return false;}
    @Override public boolean shouldRenderAtSqrDistance(double d){return d<64*64;}
    public void tick(){super.tick();if(!level().isClientSide()&&tickCount>=(kind()==12?18:kind()>=8?32:kind()>=2?14:24))discard();}
}

