package com.projecthero.mod.asta.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7 a Fallen Mage of the Lost Grimoire Tower: a player-shaped mage in a torn robe (CLAUDE.md: regular mobs are player models with
 * detailed skins). Each was a mage of one attribute -- {@link #FIRE}, {@link #WIND} or {@link #THORN} -- and keeps its distance, casting
 * that spell every couple of seconds; up close it strikes with its staff hand.
 */
public class FallenMage extends Monster {
	public static final int FIRE = 0, WIND = 1, THORN = 2;
	private static final EntityDataAccessor<Integer> DATA_KIND = SynchedEntityData.defineId(FallenMage.class, EntityDataSerializers.INT);

	private int castCd = 40;

	public FallenMage(EntityType<? extends FallenMage> type, Level level) {
		super(type, level);
		this.xpReward = 12;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes()
				.add(Attributes.MAX_HEALTH, 40.0)
				.add(Attributes.MOVEMENT_SPEED, 0.26)
				.add(Attributes.ATTACK_DAMAGE, 5.0)
				.add(Attributes.ARMOR, 4.0)
				.add(Attributes.FOLLOW_RANGE, 28.0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(DATA_KIND, 0);
	}

	public int kind() {
		return entityData.get(DATA_KIND);
	}

	public void setKind(int kind) {
		entityData.set(DATA_KIND, Math.floorMod(kind, 3));
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.0, false) {
			@Override
			public boolean canUse() {
				LivingEntity t = getTarget();
				return t != null && distanceToSqr(t) < 16 && super.canUse();
			}
		});
		goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.8));
		goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 12f));
		goalSelector.addGoal(8, new RandomLookAroundGoal(this));
		targetSelector.addGoal(1, new HurtByTargetGoal(this));
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
	}

	@Override
	public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason, SpawnGroupData data) {
		if (kind() == 0 && random.nextInt(3) != 0) {
			setKind(random.nextInt(3));
		}
		return super.finalizeSpawn(level, difficulty, reason, data);
	}

	@Override
	protected void customServerAiStep() {
		super.customServerAiStep();
		if (!(level() instanceof ServerLevel server)) {
			return;
		}
		castCd--;
		LivingEntity t = getTarget();
		if (t == null || !t.isAlive()) {
			return;
		}
		double d = distanceToSqr(t);
		if (d > 9 && d < 26 * 26) {
			getLookControl().setLookAt(t, 30f, 30f);
			if (d < 64) {
				// back off a little to keep casting
				Vec3 away = position().subtract(t.position()).normalize();
				getNavigation().moveTo(getX() + away.x * 3, getY(), getZ() + away.z * 3, 1.0);
			}
		}
		if (castCd <= 0 && d < 24 * 24 && hasLineOfSight(t)) {
			castCd = 45 + random.nextInt(30);
			Vec3 from = getEyePosition().add(getLookAngle().scale(0.6));
			Vec3 dir = t.getEyePosition().subtract(from).normalize();
			int spell = kind() == FIRE ? AstaSpellProjectile.FIRE : kind() == WIND ? AstaSpellProjectile.WIND : AstaSpellProjectile.THORN;
			AstaSpellProjectile.cast(server, this, spell, 6f, from, dir, 1.0);
			swing(net.minecraft.world.InteractionHand.MAIN_HAND);
			playSound(kind() == FIRE ? SoundEvents.BLAZE_SHOOT : kind() == WIND ? SoundEvents.BREEZE_SHOOT : SoundEvents.EVOKER_CAST_SPELL, 0.8f, 1.1f);
		}
	}

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		tag.putInt("Kind", kind());
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		setKind(tag.getInt("Kind"));
	}

	@Override
	public boolean removeWhenFarAway(double distanceSq) {
		return false;
	}
}
