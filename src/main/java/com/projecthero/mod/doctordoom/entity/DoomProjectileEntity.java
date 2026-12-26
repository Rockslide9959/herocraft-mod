package com.projecthero.mod.doctordoom.entity;

import java.util.UUID;

import com.projecthero.mod.doctordoom.DoomCombat;
import com.projecthero.mod.doctordoom.DoomFx;
import com.projecthero.mod.doctordoom.DoomTuning;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7: Doom's and the Doombots' shots, one entity with a kind:
 * <ul>
 *   <li>{@link #BOLT} -- a mystic bolt: slow (dodgeable), turns a little toward its target, 10;</li>
 *   <li>{@link #BLAST} -- a Doombot's wrist blaster, straight, 5;</li>
 *   <li>{@link #MISSILE} -- the barrage: an arc onto a marked spot, a 3-block blast that never breaks blocks;</li>
 *   <li>{@link #STAR} -- Starfall (phase 5): straight down onto a marked spot;</li>
 *   <li>{@link #CLONE_BOLT} -- a time clone's weaker bolt.</li>
 * </ul>
 * Never saved; nothing it does touches a block.
 */
public class DoomProjectileEntity extends Entity {
	/** v0.18.8: HEXFIRE -- the Dark Dimension gate's falling mystic fire (straight down, its landing ring drawn the whole way). */
	public static final byte BOLT = 0, BLAST = 1, MISSILE = 2, STAR = 3, CLONE_BOLT = 4, HEXFIRE = 5;
	private static final EntityDataAccessor<Byte> KIND = SynchedEntityData.defineId(DoomProjectileEntity.class, EntityDataSerializers.BYTE);

	private UUID ownerId, targetId;
	private Vec3 start = Vec3.ZERO, dest = Vec3.ZERO;
	private int flight = 20, age, maxAge = 100;
	private float damage;
	/** v0.18.11: fired for a player's side. {@link #homing}: how hard a bolt turns; {@link #limit}: may this blast hit that victim (again)? */
	private boolean playerShot;
	private double homing = 0.05;
	private java.util.function.Predicate<LivingEntity> limit;

	public DoomProjectileEntity(EntityType<? extends DoomProjectileEntity> type, Level level) {
		super(type, level);
		noPhysics = true;
	}

	/** A straight / homing shot from {@code from} toward {@code target} at {@code speed} blocks a tick. */
	public static DoomProjectileEntity shoot(ServerLevel level, LivingEntity owner, byte kind, Vec3 from, LivingEntity target, double speed, float damage) {
		DoomProjectileEntity p = DoomEntityTypes.PROJECTILE.create(level);
		p.setKind(kind);
		p.ownerId = owner.getUUID();
		p.playerShot = DoomCombat.playerSide(owner);
		p.targetId = target == null ? null : target.getUUID();
		Vec3 aim = target == null ? owner.getLookAngle() : target.position().add(0, target.getBbHeight() * 0.55, 0).subtract(from);
		p.setDeltaMovement(aim.normalize().scale(speed));
		p.moveTo(from.x, from.y, from.z);
		p.damage = damage;
		p.maxAge = 100;
		level.addFreshEntity(p);
		return p;
	}

	/** An arcing missile / a falling star onto {@code dest}, arriving in {@code flight} ticks. */
	public static DoomProjectileEntity lob(ServerLevel level, LivingEntity owner, byte kind, Vec3 from, Vec3 dest, int flight, float damage) {
		DoomProjectileEntity p = DoomEntityTypes.PROJECTILE.create(level);
		p.setKind(kind);
		p.ownerId = owner.getUUID();
		p.playerShot = DoomCombat.playerSide(owner);
		p.start = from;
		p.dest = dest;
		p.flight = Math.max(4, flight);
		p.damage = damage;
		p.maxAge = p.flight + 4;
		p.moveTo(from.x, from.y, from.z);
		level.addFreshEntity(p);
		return p;
	}

	/** v0.18.11: a player's bolts turn harder than Doom's (his are made to be dodged). */
	public DoomProjectileEntity homing(double turn) {
		homing = turn;
		return this;
	}

	/** v0.18.11: asked before each blast hit lands (a barrage may only hit one target so many times). */
	public DoomProjectileEntity limit(java.util.function.Predicate<LivingEntity> allow) {
		limit = allow;
		return this;
	}

	public byte kind() {
		return entityData.get(KIND);
	}

	private void setKind(byte k) {
		entityData.set(KIND, k);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(KIND, BOLT);
	}

	private LivingEntity owner(ServerLevel level) {
		return ownerId != null && level.getEntity(ownerId) instanceof LivingEntity l ? l : null;
	}

	@Override
	public void tick() {
		super.tick();
		if (!(level() instanceof ServerLevel level)) {
			return;
		}
		age++;
		if (age > maxAge || playerShot && owner(level) == null) {
			discard();
			return;
		}
		byte k = kind();
		Vec3 from = position();
		Vec3 to;
		if (k == MISSILE || k == STAR || k == HEXFIRE) {
			float t = Math.min(1f, age / (float) flight);
			Vec3 flat = start.lerp(dest, t);
			double arc = k == MISSILE ? Math.sin(t * Math.PI) * Math.max(4, start.distanceTo(dest) * 0.35) : 0;
			to = k == STAR || k == HEXFIRE ? start.lerp(dest, t * t) : flat.add(0, arc, 0);
			if (k == HEXFIRE && age % 3 == 0) {
				DoomFx.ring(level, DoomFx.RED, dest.add(0, 0.15, 0), 2.2, 14);
			}
			setPos(to.x, to.y, to.z);
			trail(level, k, to);
			if (t >= 1f) {
				explode(level, dest);
			}
			return;
		}
		Vec3 v = getDeltaMovement();
		if (k == BOLT && targetId != null && level.getEntity(targetId) instanceof LivingEntity t && t.isAlive()) {
			Vec3 want = t.position().add(0, t.getBbHeight() * 0.55, 0).subtract(from).normalize().scale(v.length());
			v = v.add(want.subtract(v).scale(homing)).normalize().scale(v.length());
			setDeltaMovement(v);
		}
		to = from.add(v);
		HitResult block = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
		if (block.getType() != HitResult.Type.MISS) {
			to = block.getLocation();
		}
		LivingEntity owner = owner(level);
		AABB sweep = new AABB(from, to).inflate(0.5);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, sweep, e -> DoomCombat.mayHit(owner, e))) {
			if (e.getBoundingBox().inflate(0.35).clip(from, to).isPresent() || e.getBoundingBox().inflate(0.35).contains(from)) {
				if (owner != null) {
					DoomCombat.hit(owner, e, damage, playerShot);
				} else {
					DoomCombat.hit(e, level.damageSources().magic(), damage, false);
				}
				impact(level, e.position().add(0, e.getBbHeight() * 0.5, 0));
				discard();
				return;
			}
		}
		setPos(to.x, to.y, to.z);
		trail(level, k, to);
		if (block.getType() != HitResult.Type.MISS) {
			impact(level, to);
			discard();
		}
	}

	private void trail(ServerLevel level, byte k, Vec3 at) {
		switch (k) {
			case BOLT, CLONE_BOLT -> {
				DoomFx.forced(level, DoomFx.GREEN, at.x, at.y, at.z, 3, 0.08, 0.08, 0.08, 0.0);
				DoomFx.forced(level, ParticleTypes.ENCHANT, at.x, at.y, at.z, 1, 0.05, 0.05, 0.05, 0.1);
			}
			case BLAST -> DoomFx.forced(level, DoomFx.RED, at.x, at.y, at.z, 2, 0.05, 0.05, 0.05, 0.0);
			case MISSILE -> {
				DoomFx.forced(level, ParticleTypes.SMOKE, at.x, at.y, at.z, 2, 0.05, 0.05, 0.05, 0.01);
				DoomFx.forced(level, ParticleTypes.FLAME, at.x, at.y, at.z, 1, 0.03, 0.03, 0.03, 0.0);
			}
			case STAR -> {
				DoomFx.forced(level, DoomFx.GOLD, at.x, at.y, at.z, 4, 0.2, 0.2, 0.2, 0.0);
				DoomFx.forced(level, ParticleTypes.END_ROD, at.x, at.y, at.z, 1, 0.1, 0.1, 0.1, 0.02);
			}
			case HEXFIRE -> {
				DoomFx.forced(level, DoomFx.GREEN_BIG, at.x, at.y, at.z, 3, 0.2, 0.2, 0.2, 0.0);
				DoomFx.forced(level, ParticleTypes.SOUL_FIRE_FLAME, at.x, at.y, at.z, 2, 0.1, 0.1, 0.1, 0.02);
			}
			default -> {
			}
		}
	}

	private void impact(ServerLevel level, Vec3 at) {
		byte k = kind();
		if (k == BLAST) {
			DoomFx.forced(level, ParticleTypes.CRIT, at.x, at.y, at.z, 6, 0.2, 0.2, 0.2, 0.2);
		} else {
			DoomFx.forced(level, DoomFx.GREEN_BIG, at.x, at.y, at.z, 10, 0.3, 0.3, 0.3, 0.05);
		}
		DoomFx.sound(level, at, k == BLAST ? SoundEvents.FIREWORK_ROCKET_BLAST : SoundEvents.EVOKER_CAST_SPELL, 0.6f, 1.4f);
	}

	private void explode(ServerLevel level, Vec3 at) {
		LivingEntity owner = owner(level);
		double r = kind() == STAR ? 2.5 : kind() == HEXFIRE ? 2.2 : 3.0;
		if (owner != null && playerShot) {
			for (LivingEntity v : DoomCombat.around(level, owner, at.add(0, 0.5, 0), r)) {
				if ((limit == null || limit.test(v)) && DoomCombat.hit(owner, v, damage, true)) {
					com.projecthero.mod.hero.power.AbilityHelpers.knockbackFrom(v, at, 0.4);
				}
			}
		} else if (owner != null) {
			DoomCombat.blast(level, owner, at, r, damage, 0.8);
		}
		DoomFx.blast(level, at, r);
		DoomFx.sound(level, at, SoundEvents.GENERIC_EXPLODE.value(), 1.2f, kind() == STAR ? 1.3f : 0.9f);
		discard();
	}

	@Override
	public boolean isPickable() {
		return false;
	}

	@Override
	protected void readAdditionalSaveData(CompoundTag tag) {
	}

	@Override
	protected void addAdditionalSaveData(CompoundTag tag) {
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double d) {
		return d < 128 * 128;
	}

	/** For tests / the barrage: the default missile damage. */
	public static float missileDamage() {
		return DoomTuning.MISSILE;
	}
}
