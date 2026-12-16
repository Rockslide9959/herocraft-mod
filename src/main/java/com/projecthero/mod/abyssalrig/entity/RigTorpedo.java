package com.projecthero.mod.abyssalrig.entity;

import com.projecthero.mod.abyssalrig.RigMobs;
import com.projecthero.mod.abyssalrig.item.RigItems;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ItemSupplier;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7 Abyssal Research Rig: one of Doctor Benthos's <b>mini-torpedoes</b>. Slow ({@link #SPEED}, a little faster
 * under water) and lazily homing ({@link #TURN} of the gap a tick) for {@link #LIFE} ticks, so it can be outrun or dodged
 * round a pillar; anything it touches bursts it: {@link #damage} to everything within {@link #RADIUS} bar the rig's own.
 * Never breaks blocks. Drawn as its item with a bubble trail.
 */
public class RigTorpedo extends Projectile implements ItemSupplier {
	public static final double SPEED = 0.42;
	public static final double SPEED_WET = 0.55;
	public static final double TURN = 0.08;
	public static final int LIFE = 110;
	public static final double RADIUS = 2.5;

	private int targetId = -1;
	public float damage = 6.0f;
	private int age;

	public RigTorpedo(EntityType<? extends RigTorpedo> type, Level level) {
		super(type, level);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
	}

	public void setTarget(Entity target) {
		this.targetId = target == null ? -1 : target.getId();
	}

	@Override
	public ItemStack getItem() {
		return new ItemStack(RigItems.TORPEDO);
	}

	@Override
	public void tick() {
		super.tick();
		age++;
		Vec3 v = getDeltaMovement();
		double speed = isInWater() ? SPEED_WET : SPEED;
		if (level() instanceof ServerLevel server) {
			Entity target = targetId >= 0 ? server.getEntity(targetId) : null;
			if (target != null && target.isAlive()) {
				Vec3 to = target.position().add(0, target.getBbHeight() * 0.5, 0).subtract(position());
				if (to.lengthSqr() < 1.1 * 1.1) {
					burst(server);
					return;
				}
				Vec3 want = to.normalize().scale(speed);
				v = v.add(want.subtract(v).scale(TURN));
			}
			v = v.lengthSqr() < 1.0e-4 ? new Vec3(0, 0, speed) : v.normalize().scale(speed);
			HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
			if (hit.getType() != HitResult.Type.MISS || age > LIFE) {
				burst(server);
				return;
			}
		} else {
			level().addParticle(isInWater() ? ParticleTypes.BUBBLE : ParticleTypes.SMOKE, getX() - v.x, getY() - v.y, getZ() - v.z, 0, 0.02, 0);
		}
		setDeltaMovement(v);
		setPos(getX() + v.x, getY() + v.y, getZ() + v.z);
		ProjectileUtil.rotateTowardsMovement(this, 0.5f);
	}

	@Override
	protected boolean canHitEntity(Entity e) {
		return super.canHitEntity(e) && !RigMobs.isRigMob(e) && !(e instanceof RigTorpedo);
	}

	/** Bursts here. Returns how many were hurt. */
	public int burst(ServerLevel level) {
		Vec3 at = position();
		level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 1, 0, 0, 0, 0);
		level.sendParticles(ParticleTypes.BUBBLE_POP, at.x, at.y, at.z, 30, 0.8, 0.8, 0.8, 0.1);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 0.9f, 1.2f + random.nextFloat() * 0.2f);
		Entity owner = getOwner();
		int n = 0;
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(RADIUS),
				e -> e.isAlive() && !RigMobs.isRigMob(e) && !(e instanceof Player p && (p.isCreative() || p.isSpectator())))) {
			if (e.distanceToSqr(at) > (RADIUS + 0.6) * (RADIUS + 0.6)) {
				continue;
			}
			e.hurt(owner instanceof LivingEntity l ? damageSources().mobProjectile(this, l) : damageSources().explosion(this, null), damage);
			n++;
		}
		discard();
		return n;
	}

	@Override
	protected void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		tag.putFloat("Damage", damage);
	}

	@Override
	protected void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		damage = tag.getFloat("Damage");
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double d) {
		return d < 128 * 128;
	}
}
