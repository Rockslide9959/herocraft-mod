package com.projecthero.mod.ironman.entity;

import java.util.Optional;
import java.util.UUID;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 (user) Mk II Golden Avenger, Shift+Z Image Reproducer: a gold holographic copy of its owner (the client draws the
 * owner's own player model and skin, translucent gold, flickering -- {@code client.ironman.IronManHoloDecoyRenderer}). It
 * stands where it was projected, never attacks, cannot be hurt, and every few ticks the hostile mobs near it that were after
 * its owner (or idle close by) go for it instead. It vanishes with a flicker after its time ({@code EraOneMk2Moves.DECOY_TICKS}),
 * or at once when its owner leaves, dies or changes dimension; mobs still on it lose their target. Never saved
 * ({@code noSave}), no loot, no xp.
 */
public class IronManHoloDecoyEntity extends PathfinderMob {
	private static final EntityDataAccessor<Optional<UUID>> OWNER =
			SynchedEntityData.defineId(IronManHoloDecoyEntity.class, EntityDataSerializers.OPTIONAL_UUID);
	private static final EntityDataAccessor<Integer> MAX_LIFE =
			SynchedEntityData.defineId(IronManHoloDecoyEntity.class, EntityDataSerializers.INT);
	private static final DustParticleOptions GOLD = new DustParticleOptions(new org.joml.Vector3f(1f, 0.82f, 0.3f), 1.0f);
	/** Hostile mobs within this of the hologram are lured (the owner's {@code EraOneMk2Moves.DECOY_LURE_RANGE}). */
	public static final double LURE_RANGE = 16.0;
	/** Idle hostiles this close turn on it too. */
	public static final double IDLE_LURE_RANGE = 10.0;
	public static final int LURE_EVERY = 5;

	private int life;

	public IronManHoloDecoyEntity(EntityType<? extends PathfinderMob> type, Level level) {
		super(type, level);
		for (EquipmentSlot slot : EquipmentSlot.values()) {
			setDropChance(slot, 0.0f);
		}
		setCanPickUpLoot(false);
		setPersistenceRequired();
		setInvulnerable(true);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20.0).add(Attributes.MOVEMENT_SPEED, 0.0)
				.add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
	}

	/** Project one for {@code owner} at {@code at}, facing where they face, living {@code ticks}. Lures straight away. */
	public static IronManHoloDecoyEntity spawn(ServerLevel level, ServerPlayer owner, Vec3 at, int ticks) {
		IronManHoloDecoyEntity d = IronManEntityTypes.HOLO_DECOY.create(level);
		if (d == null) {
			return null;
		}
		d.entityData.set(OWNER, Optional.of(owner.getUUID()));
		d.entityData.set(MAX_LIFE, ticks);
		d.moveTo(at.x, at.y, at.z, owner.getYRot(), 0f);
		d.setYHeadRot(owner.getYRot());
		d.yBodyRot = owner.getYRot();
		level.addFreshEntity(d);
		d.lure();
		return d;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(OWNER, Optional.empty());
		builder.define(MAX_LIFE, 120);
	}

	@Override
	protected void registerGoals() {
		// a hologram: it stands, it never attacks
	}

	public Optional<UUID> ownerId() {
		return entityData.get(OWNER);
	}

	public int maxLife() {
		return entityData.get(MAX_LIFE);
	}

	public ServerPlayer owner() {
		if (!(level() instanceof ServerLevel sl)) {
			return null;
		}
		return ownerId().map(id -> sl.getServer().getPlayerList().getPlayer(id)).orElse(null);
	}

	@Override
	public void tick() {
		super.tick();
		setDeltaMovement(0, Math.min(0, getDeltaMovement().y), 0);
		if (level().isClientSide) {
			return;
		}
		life++;
		ServerPlayer owner = owner();
		if (life > maxLife() || owner == null || !owner.isAlive() || owner.level() != level()) {
			vanish();
			return;
		}
		if (life % LURE_EVERY == 0) {
			lure();
		}
		if (life % 6 == 0 && level() instanceof ServerLevel sl) {
			sl.sendParticles(GOLD, getX(), getY() + 1.0, getZ(), 1, 0.25, 0.6, 0.25, 0.0);
		}
	}

	/** Hostile mobs near it that are after its owner (or idle close by) go for it instead. */
	public void lure() {
		ServerPlayer owner = owner();
		if (owner == null) {
			return;
		}
		for (Mob mob : level().getEntitiesOfClass(Mob.class, getBoundingBox().inflate(LURE_RANGE),
				m -> m.isAlive() && !(m instanceof IronManHoloDecoyEntity) && com.projecthero.mod.combat.HeroTargets.isHostile(owner, m))) {
			LivingEntity target = mob.getTarget();
			boolean afterOwner = target == owner;
			boolean idleNear = target == null && mob.distanceToSqr(this) < IDLE_LURE_RANGE * IDLE_LURE_RANGE;
			if (afterOwner || idleNear) {
				mob.setTarget(this);
			}
		}
	}

	/** Gone in a gold flicker; whatever was on it loses its target. */
	public void vanish() {
		if (isRemoved()) {
			return;
		}
		if (level() instanceof ServerLevel sl) {
			Vec3 c = position().add(0, 1.0, 0);
			sl.sendParticles(GOLD, c.x, c.y, c.z, 24, 0.3, 0.6, 0.3, 0.0);
			sl.sendParticles(ParticleTypes.END_ROD, c.x, c.y, c.z, 10, 0.25, 0.5, 0.25, 0.03);
			sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 12, 0.3, 0.6, 0.3, 0.1);
			sl.playSound(null, getX(), getY(), getZ(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 0.7f, 1.7f);
			for (Mob mob : sl.getEntitiesOfClass(Mob.class, getBoundingBox().inflate(LURE_RANGE * 2), m -> m.getTarget() == this)) {
				mob.setTarget(null);
			}
		}
		discard();
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (!level().isClientSide && !isRemoved() && level() instanceof ServerLevel sl) {
			// the blow passes through light: a spark and a flicker, nothing more
			sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 1.0, getZ(), 8, 0.3, 0.5, 0.3, 0.1);
			sl.sendParticles(GOLD, getX(), getY() + 1.0, getZ(), 6, 0.3, 0.5, 0.3, 0.0);
		}
		return false;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	protected void doPush(Entity entity) {
	}

	@Override
	public boolean isAlliedTo(Entity other) {
		return ownerId().map(id -> id.equals(other.getUUID())).orElse(false) || super.isAlliedTo(other);
	}

	@Override
	protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
	}

	@Override
	protected void dropFromLootTable(DamageSource source, boolean recentlyHit) {
	}

	@Override
	protected int getBaseExperienceReward() {
		return 0;
	}

	@Override
	public boolean canBeLeashed() {
		return false;
	}

	@Override
	public boolean removeWhenFarAway(double distanceSqr) {
		return false;
	}

	@Override
	public boolean canPickUpLoot() {
		return false;
	}

	@Override
	public boolean shouldShowName() {
		return false;
	}
}
