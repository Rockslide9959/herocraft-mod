package com.projecthero.mod.dinocharge.entity;

import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * v0.18.2: a Vivix, Sledge's foot soldier, sent at the Energem Trial's Messenger. The player model in a detailed skin
 * ({@code textures/entity/dinocharge/vivix.png}; the Brute wears {@code vivix_brute.png}, a size bigger and much tougher).
 * Goes for the Messenger first, then whoever hits it. Not saved past the trial: a Vivix without its trial despawns.
 */
public class VivixEntity extends Monster {
	private static final EntityDataAccessor<Boolean> BRUTE = SynchedEntityData.defineId(VivixEntity.class, EntityDataSerializers.BOOLEAN);

	private @Nullable UUID messenger;
	private int lonely;

	public VivixEntity(EntityType<? extends VivixEntity> type, Level level) {
		super(type, level);
		xpReward = 5;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 20.0)
				.add(Attributes.ATTACK_DAMAGE, 3.0)
				.add(Attributes.MOVEMENT_SPEED, 0.3)
				.add(Attributes.FOLLOW_RANGE, 48.0)
				.add(Attributes.ARMOR, 4.0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(BRUTE, false);
	}

	public boolean brute() {
		return entityData.get(BRUTE);
	}

	/** Makes this one the wave's Brute: 90 health, hits for 9, a size bigger (the renderer scales it 1.25). */
	public void makeBrute() {
		entityData.set(BRUTE, true);
		getAttribute(Attributes.MAX_HEALTH).setBaseValue(60.0);
		getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(6.0);
		getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0.6);
		setHealth(getMaxHealth());
	}

	public void hunt(Villager target) {
		messenger = target.getUUID();
		setTarget(target);
		setPersistenceRequired();
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.1, false));
		goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.8));
		goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8f));
		goalSelector.addGoal(8, new RandomLookAroundGoal(this));
		targetSelector.addGoal(1, new HurtByTargetGoal(this));
		targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Player.class, true));
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide() || messenger == null) {
			return;
		}
		Entity m = ((ServerLevel) level()).getEntity(messenger);
		if (m instanceof LivingEntity le && le.isAlive()) {
			lonely = 0;
			// the Messenger first, unless someone is actually fighting it
			if (getTarget() == null || !getTarget().isAlive() || (getLastHurtByMob() == null && getTarget() != le)) {
				setTarget(le);
			}
		} else if (++lonely > 200) {
			discard(); // the trial is over
		}
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return messenger == null;
	}

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		tag.putBoolean("Brute", brute());
		if (messenger != null) {
			tag.putUUID("Messenger", messenger);
		}
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		if (tag.getBoolean("Brute")) {
			entityData.set(BRUTE, true);
		}
		if (tag.hasUUID("Messenger")) {
			messenger = tag.getUUID("Messenger");
		}
	}

	@Override
	public @Nullable net.minecraft.world.entity.SpawnGroupData finalizeSpawn(net.minecraft.world.level.ServerLevelAccessor level,
			DifficultyInstance difficulty, net.minecraft.world.entity.MobSpawnType reason, @Nullable net.minecraft.world.entity.SpawnGroupData data) {
		return super.finalizeSpawn(level, difficulty, reason, data);
	}
}
