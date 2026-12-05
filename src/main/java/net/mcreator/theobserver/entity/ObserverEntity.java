package net.mcreator.theobserver.entity;

import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;

import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.*;

import net.mcreator.theobserver.registry.TheObserverModEntities;

public class ObserverEntity extends PathfinderMob {
	private static final net.minecraft.network.syncher.EntityDataAccessor<Integer> REPLAY_PLAYER =
        net.minecraft.network.syncher.SynchedEntityData.defineId(ObserverEntity.class, net.minecraft.network.syncher.EntityDataSerializers.INT);
    private static final net.minecraft.network.syncher.EntityDataAccessor<String> CLIP =
        net.minecraft.network.syncher.SynchedEntityData.defineId(ObserverEntity.class,net.minecraft.network.syncher.EntityDataSerializers.STRING);
    private static final net.minecraft.network.syncher.EntityDataAccessor<Long> CLIP_START =
        net.minecraft.network.syncher.SynchedEntityData.defineId(ObserverEntity.class,net.minecraft.network.syncher.EntityDataSerializers.LONG);
    public void playClip(String name){getEntityData().set(CLIP,name);getEntityData().set(CLIP_START,level().getGameTime());}
    public String clipName(){return getEntityData().get(CLIP);}
    public float clipSeconds(float partial){
        long start=getEntityData().get(CLIP_START);
        return Math.max(0,(start==0?tickCount:level().getGameTime()-start)+partial)/20f;
    }
    @Override protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder data) {
        super.defineSynchedData(data);
        data.define(FORM,0);data.define(REPLAY_PLAYER,0);data.define(CLIP,"veille");data.define(CLIP_START,0L);
    }
    private static final net.minecraft.network.syncher.EntityDataAccessor<Integer> FORM =
        net.minecraft.network.syncher.SynchedEntityData.defineId(ObserverEntity.class,net.minecraft.network.syncher.EntityDataSerializers.INT);
    private int lastForm,formChangedAt;
    private float previousShape;
    public float shape(float partial){
        float t=Math.clamp((tickCount-formChangedAt+partial)/24f,0f,1f);
        return previousShape+(lastForm-previousShape)*t*t*(3-2*t);
    }
    @Override public void onSyncedDataUpdated(net.minecraft.network.syncher.EntityDataAccessor<?> key){
        super.onSyncedDataUpdated(key);
        if(key==FORM){previousShape=shape(0);lastForm=form();formChangedAt=tickCount;}
    }
    public void setForm(int value){getEntityData().set(FORM,Math.clamp(value,0,2));}
    public int form(){return getEntityData().get(FORM);}
    private boolean temporary;
    public void markTemporary(){temporary=true;}
    @Override public boolean shouldBeSaved(){return !temporary && super.shouldBeSaved();}
    public void setAppearanceOwner(int id){getEntityData().set(REPLAY_PLAYER,id);}
    public int appearanceOwner(){return getEntityData().get(REPLAY_PLAYER);}

    public ObserverEntity(EntityType<ObserverEntity> type, Level world) {
		super(type, world);
		xpReward = 0;
		setNoAi(false);
	}

	@Override
	protected void registerGoals() {
		super.registerGoals();
		this.goalSelector.addGoal(2,new net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal(this,.65));
        this.goalSelector.addGoal(1, new net.minecraft.world.entity.ai.goal.LookAtPlayerGoal(
                this, net.minecraft.world.entity.player.Player.class, 24f));
    }

    public static void init(RegisterSpawnPlacementsEvent event) {
        event.register(TheObserverModEntities.OBSERVER.get(), SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mob::checkMobSpawnRules,
                RegisterSpawnPlacementsEvent.Operation.REPLACE);
    }
	public static AttributeSupplier.Builder createAttributes() {
		AttributeSupplier.Builder builder = Mob.createMobAttributes();
		builder = builder.add(Attributes.MOVEMENT_SPEED, 0.3);
		builder = builder.add(Attributes.MAX_HEALTH, 36);
		builder = builder.add(Attributes.ARMOR, 0);
		builder = builder.add(Attributes.ATTACK_DAMAGE, 3);
		builder = builder.add(Attributes.FOLLOW_RANGE, 16);
		builder = builder.add(Attributes.STEP_HEIGHT, 0.6);
		return builder;
	}
}