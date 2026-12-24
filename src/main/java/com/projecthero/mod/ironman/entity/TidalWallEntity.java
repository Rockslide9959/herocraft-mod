package com.projecthero.mod.ironman.entity;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import com.projecthero.mod.ironman.ability.EraOneMk34Access;
import com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: the Mk XIII Leviathan's Tidal Wall. A wave {@link #WIDTH} wide rolls straight ahead over the ground, hits every enemy it
 * reaches once and carries it along (a boss is hit, not carried). It is only drawn: no water block is ever placed. Never saved.
 */
public class TidalWallEntity extends Entity {
	public static final double WIDTH = 9.0;
	public static final double HEIGHT = 4.0;
	public static final double SPEED = 0.8;

	private UUID owner;
	private float damage;
	private double left;
	private final Set<Integer> hit = new HashSet<>();

	public TidalWallEntity(EntityType<? extends TidalWallEntity> type, Level level) {
		super(type, level);
		noPhysics = true;
		setNoGravity(true);
	}

	public static TidalWallEntity roll(ServerPlayer owner, Vec3 from, float yaw, double blocks, float damage) {
		TidalWallEntity w = new TidalWallEntity(IronManEntityTypes.TIDAL_WALL, owner.serverLevel());
		w.owner = owner.getUUID();
		w.damage = damage;
		w.left = blocks;
		w.moveTo(from.x, from.y, from.z, yaw, 0f);
		owner.serverLevel().addFreshEntity(w);
		return w;
	}

	public Vec3 heading() {
		return Vec3.directionFromRotation(0f, getYRot());
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide()) {
			return;
		}
		ServerLevel level = (ServerLevel) level();
		if (left <= 0 || !(level.getPlayerByUUID(owner) instanceof ServerPlayer p)) {
			spill(level);
			return;
		}
		Vec3 dir = heading();
		double step = Math.min(SPEED, left);
		left -= step;
		Vec3 next = position().add(dir.scale(step));
		// up a step or down a slope; a wall two blocks high ends it
		double y = floor(level, next);
		if (y > getY() + 1.6) {
			spill(level);
			return;
		}
		if (!isInWater()) {
			next = new Vec3(next.x, y < getY() - 3.0 ? getY() - 0.6 : y, next.z);
		}
		setPos(next.x, next.y, next.z);
		Vec3 side = new Vec3(-dir.z, 0, dir.x);
		AABB box = AABB.ofSize(next.add(0, HEIGHT / 2, 0), WIDTH + 4, HEIGHT + 2, WIDTH + 4);
		for (LivingEntity e : EraOneMk34Access.around(p, next.add(0, 1.5, 0), WIDTH)) {
			Vec3 to = e.position().subtract(next);
			if (!box.intersects(e.getBoundingBox()) || Math.abs(to.dot(side)) > WIDTH / 2 + e.getBbWidth() / 2 || Math.abs(to.dot(dir)) > 1.6 + e.getBbWidth() / 2) {
				continue;
			}
			if (hit.add(e.getId())) {
				EraOneMk34Access.hit(p, e, damage);
			}
			if (!EraOneMk5Moves.boss(e)) {
				e.setDeltaMovement(dir.x * SPEED, Math.max(0.08, e.getDeltaMovement().y * 0.4), dir.z * SPEED);
				e.resetFallDistance();
				e.hurtMarked = true;
			}
			if (e.isOnFire()) {
				e.clearFire();
			}
		}
		for (int i = -4; i <= 4; i++) {
			Vec3 foot = next.add(side.scale(i)).add(dir.scale(0.9));
			level.sendParticles(ParticleTypes.SPLASH, foot.x, foot.y + 0.3, foot.z, 4, 0.4, 0.2, 0.4, 0.2);
			if ((i + tickCount) % 3 == 0) {
				level.sendParticles(ParticleTypes.CLOUD, foot.x, foot.y + HEIGHT * 0.9, foot.z, 1, 0.3, 0.15, 0.3, 0.02);
			}
		}
		if (tickCount % 6 == 1) {
			level.playSound(null, getX(), getY(), getZ(), SoundEvents.PLAYER_SPLASH_HIGH_SPEED, SoundSource.PLAYERS, 0.9f, 0.6f);
		}
	}

	/** The top of the ground under {@code at}, looked for from two blocks above to four below. */
	private double floor(ServerLevel level, Vec3 at) {
		var ray = level.clip(new net.minecraft.world.level.ClipContext(at.add(0, 2.2, 0), at.add(0, -4, 0),
				net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, this));
		return ray.getType() == net.minecraft.world.phys.HitResult.Type.MISS ? at.y - 4 : ray.getLocation().y;
	}

	private void spill(ServerLevel level) {
		Vec3 dir = heading();
		Vec3 side = new Vec3(-dir.z, 0, dir.x);
		for (int i = -4; i <= 4; i++) {
			Vec3 at = position().add(side.scale(i));
			level.sendParticles(ParticleTypes.SPLASH, at.x, at.y + 1.5, at.z, 30, 0.6, 1.0, 0.6, 0.3);
			level.sendParticles(ParticleTypes.FALLING_WATER, at.x, at.y + 2, at.z, 8, 0.5, 1.0, 0.5, 0);
		}
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_SPLASH, SoundSource.PLAYERS, 1.2f, 0.7f);
		discard();
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
	}

	@Override
	public AABB getBoundingBoxForCulling() {
		return AABB.ofSize(position().add(0, HEIGHT / 2, 0), WIDTH + 2, HEIGHT + 2, WIDTH + 2);
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return distance < 128 * 128;
	}

	@Override
	public boolean isPickable() {
		return false;
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		return false;
	}

	@Override
	protected void readAdditionalSaveData(CompoundTag tag) {
	}

	@Override
	protected void addAdditionalSaveData(CompoundTag tag) {
	}
}
