package com.projecthero.mod.abyssalrig.entity;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.ZombieAttackGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Drowned;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;

/**
 * v0.18.7 Abyssal Research Rig: a <b>mutated specimen</b> -- one of Doctor Benthos's failed experiments, a person half
 * turned into a deep-sea thing. Player model, detailed skin: the <b>Angler</b> (scaled grey-green hide, a lure on the
 * brow, needle teeth; bites slow you) or the <b>Eel</b> (slick blue-black, yellow eyes, faster; bites jolt for
 * {@link #EEL_SHOCK} more). Swims like a drowned.
 * <p><b>Dormant</b> specimens float in the specimen tanks with no AI; they wake when hurt or when they are no longer
 * in water (their tank was broken), with a burst of bubbles.
 */
public class RigMutant extends Drowned {
	private static final EntityDataAccessor<Boolean> DATA_EEL = SynchedEntityData.defineId(RigMutant.class, EntityDataSerializers.BOOLEAN);
	// v0.18.7 borrowed skins (The Skindex, shipped publicly like every other skin; the _glow layers are made from them):
	//   textures/entity/abyssal_rig/mutant_angler.png <- https://www.minecraftskins.com/skin/21251313/anglerfish--deep-sea-explorers-/
	//   textures/entity/abyssal_rig/mutant_eel.png <- https://www.minecraftskins.com/skin/22930265/green-eel/
	public static final ResourceLocation ANGLER = ProjectHeroMod.id("textures/entity/abyssal_rig/mutant_angler.png");
	public static final ResourceLocation EEL = ProjectHeroMod.id("textures/entity/abyssal_rig/mutant_eel.png");
	public static final float EEL_SHOCK = 2.0f;

	private boolean dormant;

	public RigMutant(EntityType<? extends RigMutant> type, Level level) {
		super(type, level);
		this.xpReward = 8;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Drowned.createAttributes()
				.add(Attributes.MAX_HEALTH, 30.0)
				.add(Attributes.ARMOR, 4.0)
				.add(Attributes.ATTACK_DAMAGE, 5.0)
				.add(Attributes.MOVEMENT_SPEED, 0.24)
				.add(Attributes.FOLLOW_RANGE, 24.0)
				.add(Attributes.SPAWN_REINFORCEMENTS_CHANCE, 0.0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_EEL, false);
	}

	public boolean eel() {
		return entityData.get(DATA_EEL);
	}

	public void setEel(boolean eel) {
		entityData.set(DATA_EEL, eel);
		var speed = getAttribute(Attributes.MOVEMENT_SPEED);
		if (speed != null) {
			speed.setBaseValue(eel ? 0.29 : 0.24);
		}
	}

	public boolean dormant() {
		return dormant;
	}

	public void setDormant(boolean dormant) {
		this.dormant = dormant;
		setNoAi(dormant);
		setSilent(dormant);
	}

	/** Wakes a dormant specimen (public for tests and the boss's summon). */
	public void wake() {
		if (!dormant) {
			return;
		}
		setDormant(false);
		if (level() instanceof ServerLevel server) {
			server.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, getX(), getY() + 1, getZ(), 30, 0.4, 0.8, 0.4, 0.1);
			server.playSound(null, getX(), getY(), getZ(), SoundEvents.DROWNED_AMBIENT_WATER, SoundSource.HOSTILE, 1.5f, 0.6f);
		}
	}

	@Override
	public void tick() {
		super.tick();
		if (dormant && !level().isClientSide()) {
			setDeltaMovement(0, 0, 0);
			if (tickCount % 10 == 0 && !isInWaterOrBubble()) {
				wake();
			}
		}
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		boolean hit = super.hurt(source, amount);
		if (hit) {
			wake();
		}
		return hit;
	}

	@Override
	protected void addBehaviourGoals() {
		goalSelector.addGoal(2, new ZombieAttackGoal(this, 1.15, false));
		goalSelector.addGoal(5, new MoveTowardsRestrictionGoal(this, 1.0));
		goalSelector.addGoal(7, new RandomStrollGoal(this, 0.8));
		targetSelector.addGoal(1, new HurtByTargetGoal(this));
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
	}

	@Override
	public boolean okTarget(LivingEntity target) {
		return target != null;
	}

	@Override
	public boolean doHurtTarget(Entity target) {
		boolean hit = super.doHurtTarget(target);
		if (hit && target instanceof LivingEntity living) {
			if (eel()) {
				living.invulnerableTime = 0;
				living.hurt(damageSources().lightningBolt(), EEL_SHOCK);
				if (level() instanceof ServerLevel server) {
					server.sendParticles(ParticleTypes.ELECTRIC_SPARK, living.getX(), living.getY() + 1, living.getZ(), 10, 0.3, 0.5, 0.3, 0.2);
				}
			} else {
				living.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 0), this);
			}
		}
		return hit;
	}

	@Override
	public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason, SpawnGroupData data) {
		SpawnGroupData out = super.finalizeSpawn(level, difficulty, reason, data);
		setBaby(false);
		setCanPickUpLoot(false);
		for (EquipmentSlot s : EquipmentSlot.values()) {
			setItemSlot(s, ItemStack.EMPTY);
		}
		return out;
	}

	@Override
	protected void populateDefaultEquipmentSlots(RandomSource random, DifficultyInstance difficulty) {
	}

	@Override
	protected void randomizeReinforcementsChance() {
	}

	@Override
	protected void handleAttributes(float difficulty) {
	}

	@Override
	protected boolean isSunSensitive() {
		return false;
	}

	@Override
	public boolean removeWhenFarAway(double distanceSq) {
		return false;
	}

	@Override
	protected ItemStack getSkull() {
		return ItemStack.EMPTY;
	}

	@Override
	public float getVoicePitch() {
		return eel() ? 1.3f : 0.7f;
	}

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		tag.putBoolean("Eel", eel());
		tag.putBoolean("Dormant", dormant);
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		setEel(tag.getBoolean("Eel"));
		setDormant(tag.getBoolean("Dormant"));
	}
}
