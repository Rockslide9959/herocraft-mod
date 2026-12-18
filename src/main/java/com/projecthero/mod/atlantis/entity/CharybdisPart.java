package com.projecthero.mod.atlantis.entity;

import com.projecthero.mod.entity.BigHitboxes;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import org.joml.Vector3f;

/**
 * v0.18.7 rework: one of Charybdis's hit-boxes along her body (the Voidmaw's way, {@code VoidmawPart}). She fits them round her spine every tick and every
 * hit on one goes to her. Never saved.
 */
public class CharybdisPart extends Mob implements BigHitboxes.Big, BigHitboxes.Part, com.projecthero.mod.entity.GiantTracking.AlwaysTracked {
	/** A 72-block serpent: sent to and ticked on every client in range whatever its render distance ({@link com.projecthero.mod.entity.GiantTracking}). */
	@Override
	public boolean isAlwaysTicking() {
		return com.projecthero.mod.entity.GiantTracking.alwaysTicking(this, super.isAlwaysTicking());
	}

	private static final EntityDataAccessor<Vector3f> SIZE = SynchedEntityData.defineId(CharybdisPart.class, EntityDataSerializers.VECTOR3);

	private CharybdisBoss owner;
	int index;

	public CharybdisPart(EntityType<? extends CharybdisPart> type, Level level) {
		super(type, level);
		setNoGravity(true);
		noPhysics = true;
	}

	CharybdisPart(CharybdisBoss owner, int index, AABB box) {
		this(com.projecthero.mod.atlantis.AtlantisEntityTypes.CHARYBDIS_PART, owner.level());
		this.owner = owner;
		this.index = index;
		fit(box);
		setOldPosAndRot();
	}

	public CharybdisBoss owner() {
		return owner;
	}

	@Override
	public Entity body() {
		return owner;
	}

	void fit(AABB box) {
		Vector3f size = entityData.get(SIZE), want = new Vector3f((float) box.getXsize(), (float) box.getYsize(), (float) box.getZsize());
		if (size.distance(want) > 0.15f) {
			entityData.set(SIZE, want);
		}
		Vec3 at = box.getBottomCenter();
		if (at.distanceToSqr(position()) > 0.05 * 0.05) {
			setPos(at);
		}
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		super.defineSynchedData(b);
		b.define(SIZE, new Vector3f(1, 1, 1));
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
		super.onSyncedDataUpdated(key);
		if (SIZE.equals(key)) {
			refreshDimensions();
		}
	}

	@Override
	public EntityDimensions getDefaultDimensions(Pose pose) {
		Vector3f s = entityData.get(SIZE);
		return EntityDimensions.scalable(Math.max(s.x, s.z), s.y);
	}

	@Override
	protected AABB makeBoundingBox() {
		Vector3f s = entityData.get(SIZE);
		return new AABB(getX() - s.x / 2, getY(), getZ() - s.z / 2, getX() + s.x / 2, getY() + s.y, getZ() + s.z / 2);
	}

	@Override
	public void tick() {
		super.tick();
		if (!level().isClientSide && (owner == null || owner.isRemoved() || !owner.owns(this))) {
			discard();
		}
	}

	@Override
	public void aiStep() {
		if (level().isClientSide) {
			super.aiStep();
		}
	}

	@Override
	public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) {
		super.lerpTo(x, y, z, yRot, xRot, 1);
	}

	@Override
	public void travel(Vec3 input) {
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (level().isClientSide || isRemoved()) {
			return false;
		}
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return super.hurt(source, amount);
		}
		return owner != null && owner.hurtPart(this, source, amount);
	}

	@Override
	public boolean isInWall() {
		return false;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	protected void doPush(Entity e) {
	}

	@Override
	protected void pushEntities() {
	}

	@Override
	public boolean shouldBeSaved() {
		return false;
	}

	@Override
	public boolean canBeLeashed() {
		return false;
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double d) {
		return false;
	}

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
	}
}
