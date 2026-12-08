package com.projecthero.mod.space.mars.fighters;

import com.projecthero.mod.event.boss.BossTargets;
import com.projecthero.mod.space.SpaceGravity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2 Mars: what the gladiators throw and shoot: a recruit's spear, Sylith's arrow, Kharak's great spear and his torn-up pillar.
 * Its damage is a share of the thrower's. Never saved.
 */
public class GladiatorShot extends Projectile {
	public static final int SPEAR = 0, ARROW = 1, GREAT_SPEAR = 2, PILLAR = 3;
	private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(GladiatorShot.class, EntityDataSerializers.INT);

	private float share = 1;
	private int stuck;
	/** Where the great spear came down, for Kharak to fetch. */
	private final java.util.Set<Integer> hit = new java.util.HashSet<>();

	public GladiatorShot(EntityType<? extends GladiatorShot> type, Level level) {
		super(type, level);
	}

	private static GladiatorShot make(TrialMob by, int kind, Vec3 from, float share) {
		GladiatorShot s = new GladiatorShot(MarsFighters.SHOT, by.level());
		s.setOwner(by);
		s.entityData.set(KIND, kind);
		s.share = share;
		s.refreshDimensions();
		s.setPos(from);
		return s;
	}

	private static GladiatorShot launch(GladiatorShot s, TrialMob by) {
		Vec3 v = s.getDeltaMovement();
		s.setYRot((float) Math.toDegrees(Math.atan2(v.x, v.z)));
		s.setXRot((float) Math.toDegrees(Math.atan2(v.y, v.horizontalDistance())));
		s.yRotO = s.getYRot();
		s.xRotO = s.getXRot();
		by.level().addFreshEntity(s);
		if (by.match != null) {
			by.match.arena().track(s, false);
		}
		return s;
	}

	/** Aimed at the chest, a little ahead of a runner. */
	private static Vec3 aim(LivingEntity v, Vec3 from, double speed, double lead) {
		double ticks = from.distanceTo(v.position()) / speed;
		Vec3 run = v.position().subtract(v.xOld, v.yOld, v.zOld).multiply(1, 0, 1);
		if (run.length() > 1) {
			run = run.normalize();
		}
		return v.getBoundingBox().getCenter().add(run.scale(ticks * lead));
	}

	static GladiatorShot spear(TrialMob by, LivingEntity v, float share) {
		Vec3 from = by.getEyePosition().add(by.facing().scale(0.6));
		GladiatorShot s = make(by, SPEAR, from, share);
		s.fly(aim(v, from, 1.3, 0.6), 1.3);
		by.sound(SoundEvents.TRIDENT_THROW.value(), 1, 0.9f);
		return launch(s, by);
	}

	static GladiatorShot arrow(TrialMob by, LivingEntity v, float share, double off) {
		Vec3 from = by.getEyePosition().add(by.facing().scale(0.7));
		GladiatorShot s = make(by, ARROW, from, share);
		Vec3 at = aim(v, from, 2.2, 0.7), side = at.subtract(from).cross(new Vec3(0, 1, 0)).normalize();
		s.fly(at.add(side.scale(off * from.distanceTo(at))), 2.2);
		by.sound(SoundEvents.ARROW_SHOOT, 1, 0.8f);
		return launch(s, by);
	}

	static GladiatorShot greatSpear(TrialMob by, Vec3 from, LivingEntity v, float share) {
		GladiatorShot s = make(by, GREAT_SPEAR, from, share);
		s.fly(aim(v, from, 2.4, 0.5), 2.4);
		by.sound(SoundEvents.TRIDENT_THROW.value(), 3, 0.5f);
		return launch(s, by);
	}

	static GladiatorShot pillar(TrialMob by, Vec3 from, Vec3 at, float share) {
		GladiatorShot s = make(by, PILLAR, from, share);
		s.fly(at, 1.5);
		by.sound(SoundEvents.BREEZE_JUMP, 3, 0.5f);
		return launch(s, by);
	}

	/** Set off so that it passes through {@code at} in spite of the fall. */
	private void fly(Vec3 at, double speed) {
		Vec3 d = at.subtract(position());
		double ticks = Math.max(1, d.horizontalDistance() / speed);
		setDeltaMovement(d.x / ticks, d.y / ticks + drop() * ticks / 2, d.z / ticks);
	}

	private double drop() {
		return (kind() == PILLAR ? 0.06 : 0.02) * Math.max(0.3, SpaceGravity.factor(level(), getX(), getY(), getZ()));
	}

	public int kind() {
		return entityData.get(KIND);
	}

	public boolean stuck() {
		return stuck > 0 || level().isClientSide && getDeltaMovement().lengthSqr() < 1e-4;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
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
	public EntityDimensions getDimensions(Pose pose) {
		float w = switch (kind()) {
			case PILLAR -> 2.4f;
			case GREAT_SPEAR -> 0.8f;
			default -> 0.35f;
		};
		return EntityDimensions.fixed(w, w);
	}

	@Override
	public void tick() {
		super.tick();
		if (!level().isClientSide && (tickCount > 200 || getOwner() == null || getOwner().isRemoved())) {
			discard();
			return;
		}
		if (stuck > 0) {
			if (++stuck > (kind() == GREAT_SPEAR ? 40 : 60)) {
				discard();
			}
			return;
		}
		Vec3 v = getDeltaMovement();
		if (level() instanceof ServerLevel server) {
			HitResult wall = ProjectileUtil.getHitResultOnMoveVector(this, e -> false);
			for (LivingEntity e : BossTargets.victims(level(), getOwner(), getBoundingBox().expandTowards(v).inflate(kind() == PILLAR ? 0.6 : 0.2))) {
				if (hit.add(e.getId()) && getOwner() instanceof TrialMob m) {
					onHit(new EntityHitResult(e));
					if (e.hurt(damageSources().mobProjectile(this, m), (float) m.getAttributeValue(Attributes.ATTACK_DAMAGE) * share) && kind() >= GREAT_SPEAR) {
						m.shove(e, v, 1.1, 0.35);
					}
					if (kind() == SPEAR || kind() == ARROW) {
						discard();
						return;
					}
					if (kind() == PILLAR) {
						burst(server);
						return;
					}
				}
			}
			if (wall.getType() == HitResult.Type.BLOCK) {
				onHitBlock((BlockHitResult) wall);
				Vec3 at = wall.getLocation().subtract(v.normalize().scale(0.1));
				setPos(at);
				if (kind() == PILLAR) {
					burst(server);
					return;
				}
				setDeltaMovement(Vec3.ZERO);
				stuck = 1;
				level().playSound(null, getX(), getY(), getZ(), kind() == ARROW ? SoundEvents.ARROW_HIT : SoundEvents.TRIDENT_HIT_GROUND, SoundSource.HOSTILE, kind() == GREAT_SPEAR ? 3 : 1,
						kind() == GREAT_SPEAR ? 0.5f : 1);
				return;
			}
		} else if (kind() == PILLAR) {
			level().addParticle(ParticleTypes.CLOUD, getX(), getY() + 1.2, getZ(), 0, 0, 0);
		}
		if (stuck()) {
			return;
		}
		setPos(position().add(v));
		setDeltaMovement(v.x, v.y - drop(), v.z);
		if (kind() != PILLAR) {
			setXRot((float) Math.toDegrees(Math.atan2(v.y, v.horizontalDistance())));
		}
	}

	/** The pillar shatters. */
	private void burst(ServerLevel level) {
		Vec3 at = position();
		TrialMob.dust(level, at, 80, 1.5, 0.4);
		TrialMob.far(level, ParticleTypes.EXPLOSION, at, 3, 1, 1, 1, 0);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.DEEPSLATE_BREAK, SoundSource.HOSTILE, 4, 0.5f);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 2, 0.7f);
		if (getOwner() instanceof TrialMob m) {
			for (LivingEntity e : BossTargets.victims(level, m, getBoundingBox().inflate(3.5))) {
				if (hit.add(e.getId())) {
					m.strike(e, share * 0.6f, 0.8, 0.4, e.position().subtract(at));
				}
			}
		}
		discard();
	}

	@Override
	protected boolean canHitEntity(Entity e) {
		return false;
	}

	@Override
	public boolean isPickable() {
		return false;
	}

	@Override
	public boolean shouldBeSaved() {
		return false;
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double d) {
		return d < 160 * 160;
	}

	@Override
	protected void addAdditionalSaveData(CompoundTag tag) {
	}

	@Override
	protected void readAdditionalSaveData(CompoundTag tag) {
	}
}
