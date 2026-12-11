package com.projecthero.mod.ultron.entity;

import com.projecthero.mod.ultron.UltronCombat;
import com.projecthero.mod.ultron.UltronEntityTypes;
import com.projecthero.mod.ultron.UltronFx;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.5: an Ultron <b>laser bolt</b> -- the Drone's repulsor shot and the Sniper Frame's shot, now a real projectile you
 * can see coming and step out of (it replaced their hit-scan beams). A red glowing orb with a red trail
 * ({@code UltronLaserBoltRenderer} plus dust behind it), {@link #big} for the Sniper's.
 *
 * <p><b>Aim</b> ({@link #shootLikeSkeleton}) is a vanilla skeleton's, number for number: aimed at a third of the target's
 * height, lifted by 0.2 x the horizontal distance to arc onto it, and scattered by {@code 14 - difficulty x 4}
 * ({@link #inaccuracy}: 10 / 6 / 2 on Easy / Normal / Hard) -- so it misses, more often the farther away you are. No lead.
 * An arrow falls 0.05 a tick at speed 1.6; a bolt falls {@code 0.05 x (speed / 1.6)^2}, which keeps the faster Sniper bolt
 * on the very same arc (just quicker), so the skeleton's lift lands it too.
 *
 * <p>It stops at the first block or valid target ({@link UltronCombat#canTarget}: other Ultron robots are flown through),
 * hurts as a mob projectile (a raised shield blocks it; the robots' x1.3 applies through the owner), and fizzles after
 * 5 seconds. Not a beam, so no beam clash.
 */
public class UltronLaserBoltEntity extends Projectile {
	private static final EntityDataAccessor<Boolean> DATA_BIG = SynchedEntityData.defineId(UltronLaserBoltEntity.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Float> DATA_FALL = SynchedEntityData.defineId(UltronLaserBoltEntity.class, EntityDataSerializers.FLOAT);

	/** A skeleton's arrow: speed 1.6, falls 0.05 a tick. */
	public static final double ARROW_SPEED = 1.6;
	public static final double ARROW_GRAVITY = 0.05;
	public static final int LIFE_TICKS = 100;

	private float damage = 5f;
	private int life;

	public UltronLaserBoltEntity(EntityType<? extends UltronLaserBoltEntity> type, Level level) {
		super(type, level);
		setNoGravity(true); // our own fall, see tick()
	}

	/** A skeleton's spread on {@code difficulty}: 14 - 4 x its id (Peaceful 14, Easy 10, Normal 6, Hard 2). */
	public static float inaccuracy(Difficulty difficulty) {
		return 14 - difficulty.getId() * 4;
	}

	/**
	 * Fires a bolt from {@code from} at {@code target} the way a skeleton looses an arrow. Returns the bolt (already in the
	 * world).
	 */
	public static UltronLaserBoltEntity shootLikeSkeleton(ServerLevel level, LivingEntity shooter, Vec3 from, LivingEntity target, float damage,
			double speed, boolean big) {
		UltronLaserBoltEntity bolt = new UltronLaserBoltEntity(UltronEntityTypes.LASER_BOLT, level);
		bolt.setOwner(shooter);
		bolt.damage = damage;
		bolt.entityData.set(DATA_BIG, big);
		double k = speed / ARROW_SPEED;
		bolt.entityData.set(DATA_FALL, (float) (ARROW_GRAVITY * k * k));
		bolt.moveTo(from.x, from.y, from.z, shooter.getYRot(), 0f);
		// AbstractSkeleton#performRangedAttack, with the bolt in the arrow's place
		double dx = target.getX() - bolt.getX();
		double dy = target.getY(0.3333333333333333) - bolt.getY();
		double dz = target.getZ() - bolt.getZ();
		double h = Math.sqrt(dx * dx + dz * dz);
		bolt.shoot(dx, dy + h * 0.2, dz, (float) speed, inaccuracy(level.getDifficulty()));
		level.addFreshEntity(bolt);
		return bolt;
	}

	public boolean big() {
		return entityData.get(DATA_BIG);
	}

	public float damage() {
		return damage;
	}

	/** Test hook: this bolt's per-tick fall. */
	public double gravity() {
		return entityData.get(DATA_FALL);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(DATA_BIG, false);
		builder.define(DATA_FALL, (float) ARROW_GRAVITY);
	}

	@Override
	public void tick() {
		super.tick();
		Vec3 v = getDeltaMovement();
		if (!level().isClientSide()) {
			HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
			if (hit.getType() != HitResult.Type.MISS) {
				onHit(hit);
				if (isRemoved()) {
					return;
				}
			}
		} else {
			// the red trail: a dust mote or two every tick along the last step
			int n = big() ? 3 : 2;
			for (int i = 0; i < n; i++) {
				double t = random.nextDouble();
				level().addParticle(big() ? UltronFx.RED : UltronFx.RED_SMALL, getX() - v.x * t, getY() + getBbHeight() * 0.5 - v.y * t,
						getZ() - v.z * t, 0, 0, 0);
			}
		}
		setPos(getX() + v.x, getY() + v.y, getZ() + v.z);
		setDeltaMovement(v.scale(0.99).add(0, -gravity(), 0));
		updateRotation();
		if (++life > LIFE_TICKS && !level().isClientSide()) {
			discard();
		}
	}

	@Override
	protected boolean canHitEntity(Entity e) {
		return super.canHitEntity(e) && UltronCombat.canTarget(e);
	}

	@Override
	protected void onHitEntity(EntityHitResult result) {
		if (level() instanceof ServerLevel server && result.getEntity() instanceof LivingEntity target) {
			Entity owner = getOwner();
			UltronCombat.hit(server, server.damageSources().mobProjectile(this, owner instanceof LivingEntity le ? le : null), target, damage);
		}
		burst(result.getLocation());
		discard();
	}

	@Override
	protected void onHitBlock(BlockHitResult result) {
		super.onHitBlock(result);
		burst(result.getLocation());
		discard();
	}

	private void burst(Vec3 at) {
		if (level() instanceof ServerLevel server) {
			server.sendParticles(big() ? UltronFx.RED_BIG : UltronFx.RED, at.x, at.y, at.z, big() ? 10 : 6, 0.15, 0.15, 0.15, 0.05);
			server.playSound(null, at.x, at.y, at.z, SoundEvents.FIRE_EXTINGUISH, SoundSource.HOSTILE, big() ? 0.7f : 0.4f, 1.8f);
		}
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return distance < 128 * 128;
	}

	@Override
	protected void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		tag.putFloat("Damage", damage);
		tag.putFloat("Fall", (float) gravity());
		tag.putBoolean("Big", big());
	}

	@Override
	protected void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		damage = tag.getFloat("Damage");
		entityData.set(DATA_FALL, tag.getFloat("Fall"));
		entityData.set(DATA_BIG, tag.getBoolean("Big"));
	}
}
