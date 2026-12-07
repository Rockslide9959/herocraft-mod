package com.projecthero.mod.space.eclipsetoad;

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
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2: one of the Eclipse Toad's extra hit-boxes. Its own box is one square pillar in the middle; these cover the snout, the
 * arms, the legs and the rump, wherever it turns. Every hit goes to the toad itself, whose normal half second of hurt time keeps an
 * area attack that touches five boxes at one hit. Never saved.
 */
public class EclipseToadPart extends Mob implements BigHitboxes.Big {
	/** Blocks to its right, up and forward from the toad, and the box's width and height. */
	public enum Kind {
		SNOUT_R(5, 1, 6, 8, 12), SNOUT_L(-5, 1, 6, 8, 12), ARM_R(13, 0, 1.2, 7, 9.5), ARM_L(-13, 0, 1.2, 7, 9.5), LEG_R(11, 0, -7, 7.5, 9.5), LEG_L(-11, 0, -7, 7.5, 9.5),
		RUMP(0, 0, -10, 8, 9);

		final double right, up, forward;
		final float width, height;

		Kind(double right, double up, double forward, double width, double height) {
			this.right = right;
			this.up = up;
			this.forward = forward;
			this.width = (float) width;
			this.height = (float) height;
		}
	}

	private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(EclipseToadPart.class, EntityDataSerializers.INT);

	private EclipseToadEntity owner;

	public EclipseToadPart(EntityType<? extends EclipseToadPart> type, Level level) {
		super(type, level);
		setNoGravity(true);
		noPhysics = true;
	}

	static EclipseToadPart of(EclipseToadEntity owner, Kind kind) {
		EclipseToadPart p = new EclipseToadPart(EclipseToads.PART, owner.level());
		p.owner = owner;
		p.entityData.set(KIND, kind.ordinal());
		p.refreshDimensions();
		p.follow();
		return p;
	}

	public Kind kind() {
		return Kind.values()[Math.floorMod(entityData.get(KIND), Kind.values().length)];
	}

	public EclipseToadEntity owner() {
		return owner;
	}

	void follow() {
		Kind k = kind();
		setPos(owner.local(k.right, k.up, k.forward));
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		super.defineSynchedData(b);
		b.define(KIND, 0);
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
		super.onSyncedDataUpdated(key);
		if (KIND.equals(key)) {
			refreshDimensions();
		}
	}

	@Override
	public EntityDimensions getDefaultDimensions(Pose pose) {
		Kind k = entityData == null ? Kind.RUMP : kind();
		return EntityDimensions.scalable(k.width, k.height);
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
	public void travel(Vec3 input) {
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (level().isClientSide || isRemoved()) {
			return false;
		}
		return source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) ? super.hurt(source, amount) : owner != null && owner.hurtPart(this, source, amount);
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
