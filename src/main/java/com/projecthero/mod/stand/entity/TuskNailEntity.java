package com.projecthero.mod.stand.entity;

import com.projecthero.mod.stand.TuskMoves;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2: a spinning nail from Tusk (Johnny's own fingernail, so everyone sees it). It carries the Act that fired it (the look gets
 * stronger with it), its {@link #style} and the finger it left ({@code StandProjectileRenderers.Nail} draws it leaving that fingertip).
 * What a hit does is {@link TuskMoves#nailHit} / {@link TuskMoves#nailHitBlock}.
 */
public class TuskNailEntity extends ThrowableProjectile {
	/** A Nail Shot; a volley's nail; the Focused / Golden Rectangle Nail; the Golden Spin nail. */
	public static final int PLAIN = 0;
	public static final int VOLLEY = 1;
	public static final int FOCUS = 2;
	public static final int SPIN = 3;
	/** Out of a wormhole: a volley's nail in Acts 3-4, a missed nail flying back (Z). */
	public static final int HOLE = 4;
	public static final int RETURN = 5;
	/** Only for show: from the hand into the wormhole in front of it. */
	public static final int DECOY = 6;
	/** Ten-Nail Storm: out of the ring round him. */
	public static final int STORM = 7;
	/** v0.18.3: Act 4's Golden Rectangle (a tap of Shift+Z): ends the Spin Charge its own user left. */
	public static final int RECTANGLE = 8;

	/** Act | style &lt;&lt; 4 | finger &lt;&lt; 8. */
	private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(TuskNailEntity.class, EntityDataSerializers.INT);
	/** Out of the hand it flies about 130 blocks (2 a tick, slowing a little); out of a wormhole it is never far from its target. */
	public static final int LIFE = 104;
	public static final int HOLE_LIFE = 40;

	/** Damage this nail deals (set by whoever fires it). */
	public float damage = 6f;
	public int life = LIFE;
	/** A Golden Spin nail fired from the saddle: the full beatdown. */
	public boolean horse;
	private int homing = -1;
	private double turn;

	public TuskNailEntity(EntityType<? extends TuskNailEntity> type, Level level) {
		super(type, level);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(KIND, 1);
	}

	public void set(int act, int style, int finger) {
		entityData.set(KIND, act | style << 4 | finger << 8);
	}

	public int act() {
		return Math.max(1, Math.min(4, entityData.get(KIND) & 15));
	}

	public int style() {
		return entityData.get(KIND) >> 4 & 15;
	}

	public int finger() {
		return entityData.get(KIND) >> 8 & 15;
	}

	/** It left a hand (not a wormhole). */
	public boolean fromHand() {
		return style() != HOLE && style() != RETURN && style() != STORM;
	}

	/** Bends after {@code target}, {@code turn} of the way round each tick. */
	public void home(LivingEntity target, double turn) {
		this.homing = target.getId();
		this.turn = turn;
	}

	public boolean homes() {
		return homing >= 0;
	}

	@Override
	protected double getDefaultGravity() {
		return homing >= 0 ? 0.0 : 0.005;
	}

	@Override
	public void tick() {
		if (!level().isClientSide() && homing >= 0 && tickCount > 1) {
			if (level().getEntity(homing) instanceof LivingEntity t && t.isAlive()) {
				Vec3 v = getDeltaMovement();
				Vec3 to = t.getBoundingBox().getCenter().subtract(position());
				if (v.lengthSqr() > 1.0e-4 && to.lengthSqr() > 0.04) {
					setDeltaMovement(v.normalize().lerp(to.normalize(), turn).normalize().scale(v.length()));
					hasImpulse = true;
				}
			} else {
				homing = -1;
			}
		}
		// about to leave the part of the world that runs: it would hang there frozen, so it has missed
		boolean edge = level() instanceof net.minecraft.server.level.ServerLevel sl && !sl.isPositionEntityTicking(net.minecraft.core.BlockPos.containing(position().add(getDeltaMovement())));
		if (!edge) {
			super.tick();
		}
		if (!level().isClientSide() && !isRemoved() && (edge || tickCount > life)) {
			if (getOwner() instanceof ServerPlayer sp && sp.level() == level()) {
				TuskMoves.lost(sp, this);
			}
			discard();
		}
	}

	@Override
	protected boolean canHitEntity(Entity e) {
		return super.canHitEntity(e) && !(e instanceof TuskNailEntity) && e != getOwner() && style() != DECOY
				&& (!(getOwner() instanceof ServerPlayer sp) || com.projecthero.mod.stand.StandCombat.isTarget(sp, e));
	}

	@Override
	protected void onHitEntity(EntityHitResult hit) {
		super.onHitEntity(hit);
		if (!level().isClientSide() && getOwner() instanceof ServerPlayer sp && hit.getEntity() instanceof LivingEntity le) {
			TuskMoves.nailHit(sp, this, le);
		}
	}

	@Override
	protected void onHitBlock(BlockHitResult hit) {
		super.onHitBlock(hit);
		if (!level().isClientSide() && getOwner() instanceof ServerPlayer sp) {
			TuskMoves.nailHitBlock(sp, this, hit);
		}
	}

	@Override
	protected void onHit(HitResult hit) {
		super.onHit(hit);
		if (!level().isClientSide()) {
			discard();
		}
	}
}
