package com.projecthero.mod.ironman.entity;

import java.util.UUID;

import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.ability.IronManComicAccess;
import com.projecthero.mod.ironman.ability.era1.sneakc.EraOneSneakC;
import com.projecthero.mod.ironman.ability.era1.sneakc.Mk4DepthCharge;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user) the Mk IV's {@link Mk4DepthCharge Depth Charge}: a steel-banded barrel bomb. Sinks in water trailing bubbles, falls and
 * rolls on land; goes off on its fuse or against the first enemy it touches. Never saved, never hurt, and simply gone if its owner
 * logs out, dies or changes dimension.
 */
public class DepthChargeEntity extends Entity {
	private UUID owner;
	/** Client: how far the barrel has rolled (degrees), this tick and last. */
	public float roll;
	public float rollO;

	public DepthChargeEntity(EntityType<? extends DepthChargeEntity> type, Level level) {
		super(type, level);
	}

	public static DepthChargeEntity drop(ServerPlayer owner, Vec3 at, Vec3 velocity) {
		DepthChargeEntity e = new DepthChargeEntity(IronManEntityTypes.DEPTH_CHARGE, owner.level());
		e.owner = owner.getUUID();
		e.moveTo(at.x, at.y, at.z, owner.getYRot(), 0f);
		e.setDeltaMovement(velocity);
		owner.level().addFreshEntity(e);
		return e;
	}

	public UUID ownerId() {
		return owner;
	}

	/** 0..1 of the fuse burnt. */
	public float fuse(float partial) {
		return Mth.clamp((tickCount + partial) / Mk4DepthCharge.FUSE_TICKS, 0f, 1f);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
	}

	@Override
	public void tick() {
		super.tick();
		Vec3 v = getDeltaMovement();
		boolean wet = isInWater();
		v = wet ? new Vec3(v.x * 0.9, Math.max(v.y - 0.03, -0.22), v.z * 0.9) : v.add(0, -0.05, 0);
		double wasX = getX(), wasZ = getZ();
		double fall = v.y;
		setDeltaMovement(v);
		move(MoverType.SELF, v);
		if (onGround()) {
			Vec3 after = getDeltaMovement();
			// a short iron bounce, then it rolls out
			setDeltaMovement(after.x * 0.95, fall < -0.25 && !wet ? -fall * 0.25 : 0, after.z * 0.95);
		}
		if (level() instanceof ServerLevel sl) {
			serverTick(sl, wet, fall);
		} else {
			rollO = roll;
			roll += (float) Math.toDegrees(Math.hypot(getX() - wasX, getZ() - wasZ) / 0.35);
			if (wet) {
				level().addParticle(ParticleTypes.BUBBLE, getX(), getY() + 0.5, getZ(), (random.nextDouble() - 0.5) * 0.1, 0.15,
						(random.nextDouble() - 0.5) * 0.1);
			}
		}
	}

	private void serverTick(ServerLevel sl, boolean wet, double fall) {
		ServerPlayer p = owner == null ? null : sl.getServer().getPlayerList().getPlayer(owner);
		if (p == null || p.level() != sl || !p.isAlive() || getY() < sl.getMinBuildHeight()) {
			discard();
			return;
		}
		if (onGround() && fall < -0.25 && !wet) {
			sl.playSound(null, getX(), getY(), getZ(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.35f, 0.7f);
		}
		// the fuse ticks faster as it runs down
		int left = Mk4DepthCharge.FUSE_TICKS - tickCount;
		if (left > 0 && left % (left > 24 ? 10 : left > 10 ? 5 : 2) == 0) {
			sl.playSound(null, getX(), getY(), getZ(), SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.PLAYERS, 0.5f, 1.4f - left * 0.012f);
		}
		if (left <= 0 || tickCount >= Mk4DepthCharge.ARM_TICKS && touched(p)) {
			explode(sl, p);
		}
	}

	private boolean touched(ServerPlayer p) {
		for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(Mk4DepthCharge.TOUCH_RANGE), e -> e != p)) {
			if (HeroTargets.isHostile(p, e)) {
				return true;
			}
		}
		return false;
	}

	/** Goes off. Public for the gametests; returns how many it hurt. */
	public int explode(ServerLevel sl, ServerPlayer p) {
		discard();
		Vec3 c = position().add(0, 0.35, 0);
		boolean wet = sl.getFluidState(BlockPos.containing(c)).is(FluidTags.WATER);
		double radius = wet ? Mk4DepthCharge.WATER_RADIUS : Mk4DepthCharge.RADIUS;
		int n = 0;
		for (LivingEntity e : IronManComicAccess.around(p, c, radius)) {
			// measured to the nearest point of its body, so a big target is not let off for having its middle further away
			double dist = Math.sqrt(e.getBoundingBox().distanceToSqr(c));
			if (IronManComicAccess.hit(p, e, Mk4DepthCharge.damageAt(dist, wet))) {
				IronManComicAccess.shove(e, c, Mk4DepthCharge.KNOCK, wet ? Mk4DepthCharge.LIFT * 1.5 : Mk4DepthCharge.LIFT);
				e.clearFire();
				n++;
			}
		}
		if (HydroTorpedoEntity.breaksBlocks(sl)) {
			Explosion ex = sl.explode(this, null, HydroTorpedoEntity.BLAST, c.x, c.y, c.z, Mk4DepthCharge.BLOCK_POWER, false,
					Level.ExplosionInteraction.MOB, ParticleTypes.EXPLOSION, ParticleTypes.EXPLOSION_EMITTER, SoundEvents.GENERIC_EXPLODE);
			if (wet) {
				HydroTorpedoEntity.refill(sl, ex.getToBlow());
			}
		} else {
			sl.playSound(null, c.x, c.y, c.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.4f, 0.8f);
			sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, c.x, c.y, c.z, 1, 0, 0, 0, 0);
		}
		water(sl, c, radius, wet);
		IronManComicAccess.drawBeam(p, c, c.add(0, radius, 0), EraOneSneakC.BEAM_WATER_BURST);
		IronManSounds.playAt(sl, c.x, c.y, c.z, IronManSounds.SONIC_CLAP, 0.8f, 0.5f);
		sl.playSound(null, c.x, c.y, c.z, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, SoundSource.PLAYERS, 1.6f, 0.5f);
		return n;
	}

	private static void water(ServerLevel sl, Vec3 c, double radius, boolean wet) {
		double spread = radius * 0.4;
		if (wet) {
			sl.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, c.x, c.y, c.z, 120, spread, spread * 0.7, spread, 0.5);
			sl.sendParticles(ParticleTypes.BUBBLE, c.x, c.y, c.z, 100, spread, spread, spread, 0.4);
			sl.playSound(null, c.x, c.y, c.z, SoundEvents.BUBBLE_COLUMN_UPWARDS_INSIDE, SoundSource.PLAYERS, 1.6f, 0.5f);
			// near the surface it throws a column of water up out of it
			BlockPos.MutableBlockPos at = BlockPos.containing(c).mutable();
			for (int up = 0; up < 8; up++) {
				if (!sl.getFluidState(at).is(FluidTags.WATER)) {
					if (sl.getBlockState(at).getCollisionShape(sl, at).isEmpty()) {
						column(sl, new Vec3(c.x, at.getY(), c.z), 8 - up);
					}
					break;
				}
				at.move(0, 1, 0);
			}
		} else {
			column(sl, c, 5);
			sl.sendParticles(ParticleTypes.SPLASH, c.x, c.y, c.z, 120, spread, 0.3, spread, 0.4);
			sl.sendParticles(ParticleTypes.CLOUD, c.x, c.y, c.z, 24, spread * 0.6, 0.2, spread * 0.6, 0.12);
		}
	}

	private static void column(ServerLevel sl, Vec3 base, int height) {
		for (int i = 0; i < height; i++) {
			sl.sendParticles(ParticleTypes.CLOUD, base.x, base.y + i * 0.7, base.z, 7, 0.35, 0.25, 0.35, 0.03);
			sl.sendParticles(ParticleTypes.FALLING_WATER, base.x, base.y + i * 0.8, base.z, 14, 0.6, 0.3, 0.6, 0);
			sl.sendParticles(ParticleTypes.SPLASH, base.x, base.y + i * 0.5, base.z, 12, 0.5, 0.2, 0.5, 0.3);
		}
	}

	@Override
	public boolean shouldBeSaved() {
		return false;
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
	protected void readAdditionalSaveData(CompoundTag tag) {
	}

	@Override
	protected void addAdditionalSaveData(CompoundTag tag) {
	}
}
