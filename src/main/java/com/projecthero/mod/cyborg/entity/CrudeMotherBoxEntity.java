package com.projecthero.mod.cyborg.entity;

import java.util.UUID;

import com.projecthero.mod.cyborg.CyborgConfig;
import com.projecthero.mod.cyborg.CyborgOrigin;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 Cyborg revamp: the crude Mother Box after it blew up in its maker's hands ({@link CyborgOrigin}). It lies on the ground
 * whirring, sparking and arcing blue, faster and faster; about 10 s after the blast it shoots energy tendrils to its owner, latches
 * on and drags itself across the ground to him; then it rides on his chest while it builds the Cyborg body onto him, and merges in.
 * Drawn by the client {@code CrudeMotherBoxRenderer} (the box, its arcs and the tendrils). Never saved ({@code noSave}): the owner's
 * attachment is the truth, and a missing box is simply put back beside him. Can't be hit, pushed or picked up.
 */
public class CrudeMotherBoxEntity extends Entity {
	public static final int LYING = 0, REACHING = 1, ATTACHED = 2;

	private static final EntityDataAccessor<Integer> OWNER_ID = SynchedEntityData.defineId(CrudeMotherBoxEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> MODE = SynchedEntityData.defineId(CrudeMotherBoxEntity.class, EntityDataSerializers.INT);

	private UUID owner;
	/** Client: game time the mode last changed (the tendrils shoot out from it). */
	public long modeChangedAt;
	private int lastMode = LYING;

	public CrudeMotherBoxEntity(EntityType<? extends CrudeMotherBoxEntity> type, Level level) {
		super(type, level);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(OWNER_ID, -1);
		builder.define(MODE, LYING);
	}

	public void setOwner(ServerPlayer p) {
		this.owner = p.getUUID();
		this.entityData.set(OWNER_ID, p.getId());
	}

	/** The owner on either side (null if not in this level / not known yet). */
	public Player owner() {
		Entity e = level().getEntity(this.entityData.get(OWNER_ID));
		return e instanceof Player p ? p : null;
	}

	public int mode() {
		return this.entityData.get(MODE);
	}

	/** The tendrils shoot out to him. */
	public void reachOut() {
		if (mode() == LYING) {
			this.entityData.set(MODE, REACHING);
			level().playSound(null, getX(), getY(), getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.2f, 1.6f);
			level().playSound(null, getX(), getY(), getZ(), SoundEvents.TRIDENT_RIPTIDE_1.value(), SoundSource.PLAYERS, 0.8f, 1.6f);
		}
	}

	/** It is on his chest, building. */
	public void attach() {
		if (mode() != ATTACHED) {
			this.entityData.set(MODE, ATTACHED);
		}
	}

	@Override
	public void tick() {
		super.tick();
		if (mode() != lastMode) {
			lastMode = mode();
			modeChangedAt = level().getGameTime();
		}
		if (level().isClientSide) {
			tickClient();
			return;
		}
		ServerPlayer o = owner == null ? null : (ServerPlayer) ((ServerLevel) level()).getPlayerByUUID(owner);
		if (o == null || !CyborgOrigin.wants(o, this)) {
			discard();
			return;
		}
		if (o.getId() != this.entityData.get(OWNER_ID)) {
			this.entityData.set(OWNER_ID, o.getId()); // a respawn gives him a new entity id
		}
		switch (mode()) {
			case ATTACHED -> tickAttached(o);
			case REACHING -> tickReaching(o);
			default -> tickLying(o);
		}
	}

	/** Lying where the blast threw it: falls, slides to a stop, whirs faster and faster. */
	private void tickLying(ServerPlayer o) {
		Vec3 v = getDeltaMovement().add(0, -0.04, 0);
		move(MoverType.SELF, v);
		v = getDeltaMovement();
		setDeltaMovement(onGround() ? new Vec3(v.x * 0.55, 0, v.z * 0.55) : v.scale(0.98));
		float urgency = CyborgOrigin.urgency(o, 0f);
		int every = Math.max(4, Math.round(Mth.lerp(urgency, 26f, 5f)));
		if (tickCount % every == 0) {
			level().playSound(null, getX(), getY(), getZ(), SoundEvents.BEACON_AMBIENT, SoundSource.NEUTRAL, 0.9f, 0.9f + urgency);
			level().playSound(null, getX(), getY(), getZ(), SoundEvents.CONDUIT_AMBIENT_SHORT, SoundSource.NEUTRAL, 0.5f, 1.4f + urgency * 0.6f);
		}
		if (tickCount % Math.max(2, every / 2) == 0) {
			((ServerLevel) level()).sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 0.25, getZ(), 2 + Math.round(urgency * 4), 0.2, 0.15,
					0.2, 0.15);
		}
	}

	/** The tendrils have latched on: it drags itself across the ground to him, in jerks. */
	private void tickReaching(ServerPlayer o) {
		Vec3 to = o.position().subtract(position());
		Vec3 flat = new Vec3(to.x, 0, to.z);
		double dist = flat.length();
		if (dist > CyborgConfig.CRUDE_TENDRIL_REACH || Math.abs(to.y) > 12.0) {
			// too far for the tendrils: it hops closer first (never lost)
			Vec3 near = o.position().subtract(flat.normalize().scale(4.0)).add(0, 0.5, 0);
			moveTo(near.x, near.y, near.z, getYRot(), 0f);
			setDeltaMovement(Vec3.ZERO);
			return;
		}
		if (dist < 1.1 && Math.abs(to.y) < 2.0) {
			CyborgOrigin.reached(o);
			return;
		}
		long age = level().getGameTime() - modeChangedAt;
		// a beat of being hauled, a beat of catching: the pulse of the tendrils
		double pull = CyborgConfig.CRUDE_DRAG_SPEED * (0.55 + 0.45 * Math.max(0.0, Math.sin(age * 0.6)));
		Vec3 dir = dist < 1.0e-3 ? Vec3.ZERO : flat.normalize();
		Vec3 v = new Vec3(dir.x * pull, getDeltaMovement().y - 0.04, dir.z * pull);
		if (to.y > 0.6 && horizontalCollision) {
			v = new Vec3(v.x, 0.42, v.z); // hauled up a step
		}
		move(MoverType.SELF, v);
		setYRot((float) (Mth.atan2(dir.z, dir.x) * Mth.RAD_TO_DEG) - 90f);
		if (tickCount % 3 == 0) {
			BlockState under = level().getBlockState(BlockPos.containing(getX(), getY() - 0.2, getZ()));
			ServerLevel sl = (ServerLevel) level();
			if (!under.isAir()) {
				sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, under), getX(), getY() + 0.05, getZ(), 3, 0.15, 0.02, 0.15, 0.05);
			}
			sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 0.2, getZ(), 2, 0.1, 0.1, 0.1, 0.1);
		}
		if (tickCount % 5 == 0) {
			level().playSound(null, getX(), getY(), getZ(), SoundEvents.GRINDSTONE_USE, SoundSource.NEUTRAL, 0.35f, 0.6f);
			level().playSound(null, getX(), getY(), getZ(), SoundEvents.CHAIN_STEP, SoundSource.NEUTRAL, 0.6f, 0.8f);
		}
	}

	/** On his chest while it builds him. */
	private void tickAttached(ServerPlayer o) {
		Vec3 look = Vec3.directionFromRotation(0f, o.yBodyRot);
		boolean lying = CyborgOrigin.maimed(o);
		Vec3 at = lying ? o.position().add(look.scale(0.15)).add(0, 0.35, 0) : o.position().add(look.scale(0.32)).add(0, 1.15, 0);
		setPos(at.x, at.y, at.z);
		setDeltaMovement(Vec3.ZERO);
		setYRot(o.yBodyRot);
	}

	/** Client: little sparks off the casing (the arcs and tendrils are the renderer's). */
	private void tickClient() {
		if (mode() != ATTACHED && random.nextInt(4) == 0) {
			level().addParticle(ParticleTypes.ELECTRIC_SPARK, getX() + (random.nextDouble() - 0.5) * 0.4, getY() + 0.2 + random.nextDouble() * 0.2,
					getZ() + (random.nextDouble() - 0.5) * 0.4, (random.nextDouble() - 0.5) * 0.2, random.nextDouble() * 0.15,
					(random.nextDouble() - 0.5) * 0.2);
		}
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		return false;
	}

	@Override
	public boolean isPickable() {
		return false;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	public float maxUpStep() {
		return 1.0f;
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return distance < 96.0 * 96.0;
	}

	@Override
	protected void readAdditionalSaveData(CompoundTag tag) {
		if (tag.hasUUID("Owner")) {
			owner = tag.getUUID("Owner");
		}
	}

	@Override
	protected void addAdditionalSaveData(CompoundTag tag) {
		if (owner != null) {
			tag.putUUID("Owner", owner);
		}
	}

	/** For gametests: what it is doing. */
	public static String modeName(int mode) {
		return switch (mode) {
			case REACHING -> "reaching";
			case ATTACHED -> "attached";
			default -> "lying";
		};
	}

}
