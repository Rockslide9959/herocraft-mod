package com.projecthero.mod.space.mob;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import org.joml.Vector3f;

/**
 * v0.17.7 space phase 3: an energy bolt -- the Lunar Drone Sentinels' cyan shots and the Space Pirates' red blaster fire. A
 * straight, gravity-free projectile, fast but visible (1.3-1.6 blocks a tick, an arrow's speed), so you can strafe out of it; a
 * raised shield blocks it (it deals mob-projectile damage). It never hits another space mob (they shoot past each other) or a
 * creative player, and dies after {@link #MAX_LIFE} ticks. Drawn by {@code client.space.mob.SpaceBoltRenderer} as a glowing
 * streak in its {@link #color()}.
 */
public class SpaceBoltEntity extends Projectile {
	public static final int MAX_LIFE = 60;
	public static final int CYAN = 0x37E6FF;
	public static final int RED = 0xFF4A2A;

	private static final EntityDataAccessor<Integer> DATA_COLOR = SynchedEntityData.defineId(SpaceBoltEntity.class, EntityDataSerializers.INT);

	private float damage = 4.0f;

	public SpaceBoltEntity(EntityType<? extends SpaceBoltEntity> type, Level level) {
		super(type, level);
		setNoGravity(true);
	}

	/** Fires a bolt from {@code shooter} at {@code from} toward {@code at}, and adds it to the world. */
	public static SpaceBoltEntity fire(ServerLevel level, LivingEntity shooter, Vec3 from, Vec3 at, float speed, float inaccuracy, float damage,
			int color) {
		SpaceBoltEntity b = SpaceMobs.SPACE_BOLT.create(level);
		if (b == null) {
			return null;
		}
		b.setOwner(shooter);
		b.setPos(from.x, from.y, from.z);
		b.damage = damage;
		b.entityData.set(DATA_COLOR, color);
		Vec3 d = at.subtract(from);
		b.shoot(d.x, d.y, d.z, speed, inaccuracy);
		level.addFreshEntity(b);
		return b;
	}

	public int color() {
		return entityData.get(DATA_COLOR);
	}

	public float damage() {
		return damage;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(DATA_COLOR, CYAN);
	}

	@Override
	public void tick() {
		super.tick();
		Vec3 v = getDeltaMovement();
		boolean server = !level().isClientSide;
		if (v.lengthSqr() < 1.0e-6 || tickCount > MAX_LIFE) {
			if (server) {
				discard();
			}
			return;
		}
		HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
		if (hit.getType() != HitResult.Type.MISS) {
			if (server) {
				hitTargetOrDeflectSelf(hit);
				if (isRemoved()) {
					return;
				}
				v = getDeltaMovement();
			} else if (hit.getType() == HitResult.Type.BLOCK) {
				setPos(hit.getLocation());
				setDeltaMovement(Vec3.ZERO);
				return;
			}
		}
		setPos(getX() + v.x, getY() + v.y, getZ() + v.z);
	}

	@Override
	protected boolean canHitEntity(Entity e) {
		if (!(e instanceof LivingEntity) || !e.isAlive() || e.isSpectator()) {
			return false;
		}
		if (e instanceof SpaceHostile && getOwner() instanceof SpaceHostile) {
			return false;
		}
		if (getTags().contains(com.projecthero.mod.kree.KreeShip.CREW_TAG) && e.getTags().contains(com.projecthero.mod.kree.KreeShip.CREW_TAG)) {
			return false; // v0.18.7: Kree Warship fire passes its own crew
		}
		if (e instanceof Player p && p.isCreative()) {
			return false;
		}
		return super.canHitEntity(e);
	}

	@Override
	protected void onHitEntity(EntityHitResult result) {
		if (level() instanceof ServerLevel server && result.getEntity() instanceof LivingEntity target) {
			LivingEntity shooter = getOwner() instanceof LivingEntity l ? l : null;
			DamageSource src = damageSources().mobProjectile(this, shooter);
			target.hurt(src, damage);
			sparks(server, result.getLocation());
		}
	}

	@Override
	protected void onHitBlock(BlockHitResult result) {
		if (level() instanceof ServerLevel server) {
			sparks(server, result.getLocation());
		}
	}

	private void sparks(ServerLevel server, Vec3 at) {
		int c = color();
		Vector3f rgb = new Vector3f(((c >> 16) & 0xFF) / 255f, ((c >> 8) & 0xFF) / 255f, (c & 0xFF) / 255f);
		server.sendParticles(new DustParticleOptions(rgb, 1.2f), at.x, at.y, at.z, 6, 0.15, 0.15, 0.15, 0.0);
		server.playSound(null, at.x, at.y, at.z, SpaceMobSounds.BOLT_HIT, SoundSource.HOSTILE, 0.6f, 1.0f + server.random.nextFloat() * 0.3f);
	}

	@Override
	protected void onHit(HitResult result) {
		super.onHit(result);
		if (!level().isClientSide) {
			discard();
		}
	}

	@Override
	public boolean isPickable() {
		return false;
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return distance < 96.0 * 96.0;
	}
}
