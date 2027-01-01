package com.projecthero.mod.ironman.entity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.ability.EraOneMk34Access;
import com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves;
import com.projecthero.mod.ironman.ability.era1.EraThreeBarriers;
import com.projecthero.mod.ironman.ability.era1.IronManArmoury;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user: "the mark 11 needs more abilities that use its barrier abilities"): the Mk XI Sentinel's wheel barriers, in the Aegis
 * Dome's look and by its rules -- they stop what enemies do and let the owner's side through, and each has its own hit points. The
 * {@link #WALL} stands, the {@link #DISC} is thrown and comes back, the {@link #CAGE} holds one enemy, the {@link #LINK} rides on a friend.
 * {@link #SHARDS} is what a broken one (the dome included) falls apart into. Numbers in {@link EraThreeBarriers}; never saved.
 */
public class BarrierEntity extends Entity {
	public static final int WALL = 0, DISC = 1, CAGE = 2, LINK = 3, SHARDS = 4;
	/** How long the pieces of a broken barrier fly. */
	public static final int SHARD_TICKS = 18;
	private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(BarrierEntity.class, EntityDataSerializers.INT);
	/** Wall: its width; the others: their radius. */
	private static final EntityDataAccessor<Float> WIDTH = SynchedEntityData.defineId(BarrierEntity.class, EntityDataSerializers.FLOAT);
	/** Wall and cage: their height. Shards: the broken wall's or cage's height, 0 for a ball. */
	private static final EntityDataAccessor<Float> HEIGHT = SynchedEntityData.defineId(BarrierEntity.class, EntityDataSerializers.FLOAT);
	/** Hit points left, 0..1. */
	private static final EntityDataAccessor<Float> HEALTH = SynchedEntityData.defineId(BarrierEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Integer> LIFE = SynchedEntityData.defineId(BarrierEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> OWNER = SynchedEntityData.defineId(BarrierEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> TARGET = SynchedEntityData.defineId(BarrierEntity.class, EntityDataSerializers.INT);

	private UUID owner;
	private float hp = 1f, maxHp = 1f;
	// disc
	private Vec3 way = Vec3.ZERO;
	private double flown;
	private int bounces;
	private boolean returning;
	private LivingEntity next;
	private final Set<Integer> struck = new HashSet<>();

	public BarrierEntity(EntityType<? extends BarrierEntity> type, Level level) {
		super(type, level);
		noPhysics = true;
		setNoGravity(true);
	}

	private static BarrierEntity make(ServerLevel level, ServerPlayer owner, int kind, Vec3 at, float yaw, float width, float height, float hp, int ticks) {
		BarrierEntity b = new BarrierEntity(IronManEntityTypes.BARRIER, level);
		b.owner = owner == null ? null : owner.getUUID();
		b.hp = hp;
		b.maxHp = hp;
		SynchedEntityData d = b.getEntityData();
		d.set(KIND, kind);
		d.set(WIDTH, width);
		d.set(HEIGHT, height);
		d.set(LIFE, ticks);
		d.set(OWNER, owner == null ? -1 : owner.getId());
		b.moveTo(at.x, at.y, at.z, yaw, 0f);
		return b;
	}

	// ================================================================== raising them

	/** The Barrier Wall, its middle's foot at {@code at}, across the way {@code yaw} faces. */
	public static BarrierEntity wall(ServerPlayer owner, Vec3 at, float yaw) {
		BarrierEntity b = make(owner.serverLevel(), owner, WALL, at, yaw, EraThreeBarriers.WALL_WIDTH, EraThreeBarriers.WALL_HEIGHT, EraThreeBarriers.WALL_HP, EraThreeBarriers.WALL_TICKS);
		owner.serverLevel().addFreshEntity(b);
		IronManSounds.play(b, IronManSounds.SHIELD_UP, 1.2f, 0.85f);
		b.level().playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_BLOCK_RESONATE, net.minecraft.sounds.SoundSource.PLAYERS, 1.4f, 0.7f);
		return b;
	}

	/** The Barrier Disc, off the owner's arm along {@code dir}. */
	public static BarrierEntity disc(ServerPlayer owner, Vec3 from, Vec3 dir, LivingEntity first) {
		BarrierEntity b = make(owner.serverLevel(), owner, DISC, from, owner.getYRot(), EraThreeBarriers.DISC_RADIUS, 0f, 1f, EraThreeBarriers.DISC_MAX_TICKS);
		b.way = dir.normalize();
		b.next = first;
		owner.serverLevel().addFreshEntity(b);
		IronManSounds.play(b, IronManSounds.DASH, 0.8f, 1.5f);
		b.level().playSound(null, from.x, from.y, from.z, SoundEvents.TRIDENT_THROW.value(), net.minecraft.sounds.SoundSource.PLAYERS, 0.8f, 1.3f);
		return b;
	}

	/** The Barrier Cage round {@code t} (bosses: {@link EraThreeBarriers#CAGE_BOSS_TICKS} only). */
	public static BarrierEntity cage(ServerPlayer owner, LivingEntity t) {
		boolean boss = EraOneMk5Moves.boss(t);
		float r = Math.max(1.1f, t.getBbWidth() * 0.75f + 0.45f), h = Math.max(2.4f, t.getBbHeight() + 0.5f);
		BarrierEntity b = make(owner.serverLevel(), owner, CAGE, t.position(), owner.getYRot(), r, h, EraThreeBarriers.CAGE_HP,
				boss ? EraThreeBarriers.CAGE_BOSS_TICKS : EraThreeBarriers.CAGE_TICKS);
		b.getEntityData().set(TARGET, t.getId());
		owner.serverLevel().addFreshEntity(b);
		IronManSounds.play(b, IronManSounds.CLAMP, 1.2f, 0.7f);
		IronManSounds.play(b, IronManSounds.SHIELD_UP, 0.9f, 1.3f);
		return b;
	}

	/** The Guardian Link on {@code friend} (or the owner); the owner's last one goes out. */
	public static BarrierEntity link(ServerPlayer owner, LivingEntity friend) {
		for (Entity e : owner.serverLevel().getAllEntities()) {
			if (e instanceof BarrierEntity old && old.kind() == LINK && owner.getUUID().equals(old.owner)) {
				old.discard();
			}
		}
		float r = Math.max(1.3f, Math.max(friend.getBbWidth(), friend.getBbHeight()) * 0.5f + 0.5f);
		BarrierEntity b = make(owner.serverLevel(), owner, LINK, friend.position().add(0, friend.getBbHeight() * 0.5, 0), 0f, r, 0f, EraThreeBarriers.LINK_HP, EraThreeBarriers.LINK_TICKS);
		b.getEntityData().set(TARGET, friend.getId());
		owner.serverLevel().addFreshEntity(b);
		IronManSounds.play(b, IronManSounds.SHIELD_UP, 1.0f, 1.5f);
		b.level().playSound(null, friend.getX(), friend.getY(), friend.getZ(), SoundEvents.BEACON_POWER_SELECT, net.minecraft.sounds.SoundSource.PLAYERS, 0.8f, 1.5f);
		return b;
	}

	/** A barrier falls apart: {@code height} 0 = a ball of radius {@code width} round {@code at}, else a wall or cage standing on it. */
	public static void shatter(ServerLevel level, Vec3 at, float yaw, float width, float height, boolean wall) {
		BarrierEntity b = make(level, null, SHARDS, at, yaw, width, height, 1f, SHARD_TICKS);
		b.getEntityData().set(TARGET, wall ? 1 : 0);
		level.addFreshEntity(b);
		Vec3 c = at.add(0, height * 0.5, 0);
		double s = Math.max(0.4, width * (wall ? 0.3 : 0.55));
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 30, s, Math.max(s, height * 0.3), s, 0.25);
		level.sendParticles(IronManArmoury.SHIELD_STYLE.dustBig(), c.x, c.y, c.z, 24, s, Math.max(s, height * 0.3), s, 0);
		EraOneMk34Access.soundAt(level, c, SoundEvents.GLASS_BREAK, 1.4f, 0.7f);
		EraOneMk34Access.soundAt(level, c, SoundEvents.AMETHYST_CLUSTER_BREAK, 1.4f, 0.8f);
		EraOneMk34Access.soundAt(level, c, IronManSounds.SHIELD_DOWN, 1.0f, 1.0f);
	}

	// ================================================================== reads (either side)

	public int kind() {
		return getEntityData().get(KIND);
	}

	public float width() {
		return getEntityData().get(WIDTH);
	}

	public float height() {
		return getEntityData().get(HEIGHT);
	}

	/** Hit points left as a share. */
	public float health() {
		return getEntityData().get(HEALTH);
	}

	public float hitPoints() {
		return hp;
	}

	public int life() {
		return getEntityData().get(LIFE);
	}

	/** The entity id of whoever raised it. */
	public int ownerEntityId() {
		return getEntityData().get(OWNER);
	}

	/** The caged enemy or linked friend. */
	public int targetEntityId() {
		return getEntityData().get(TARGET);
	}

	/** Shards of something flat? */
	public boolean flat() {
		return kind() == SHARDS && getEntityData().get(TARGET) == 1;
	}

	public boolean returning() {
		return returning;
	}

	public int hits() {
		return struck.size();
	}

	// ================================================================== the rules they share

	private ServerPlayer ownerPlayer() {
		return owner != null && level().getPlayerByUUID(owner) instanceof ServerPlayer p ? p : null;
	}

	private boolean enemy(Entity e) {
		ServerPlayer p = ownerPlayer();
		return p != null ? HeroTargets.isHostile(p, e) : e instanceof net.minecraft.world.entity.monster.Enemy;
	}

	/** Which side of the wall is {@code at} on (blocks off its plane, + = the far side)? */
	public double side(Vec3 at) {
		return at.subtract(position()).dot(Vec3.directionFromRotation(0f, getYRot()));
	}

	/** Is {@code at} level with the wall's face, give or take {@code margin}? */
	private boolean onFace(Vec3 at, double margin) {
		Vec3 f = Vec3.directionFromRotation(0f, getYRot()), d = at.subtract(position());
		return Math.abs(d.x * -f.z + d.z * f.x) <= width() * 0.5 + margin && d.y >= -0.6 - margin && d.y <= height() + margin;
	}

	/** Does the line from {@code a} to {@code b} go through the wall? Where, or null. */
	private Vec3 crosses(Vec3 a, Vec3 b) {
		double sa = side(a), sb = side(b);
		if (sa * sb > 0 || Math.abs(sa - sb) < 1.0e-6) {
			return null;
		}
		Vec3 at = a.lerp(b, sa / (sa - sb));
		return onFace(at, 0.0) ? at : null;
	}

	/** {@code AegisDomeEntity}'s damage hook: does a barrier take this hit for {@code victim}? */
	static boolean absorb(LivingEntity victim, DamageSource source, float amount) {
		Entity attacker = source.getEntity();
		if (amount <= 0f || attacker == null || attacker == victim) {
			return false;
		}
		Vec3 body = victim.position().add(0, victim.getBbHeight() * 0.5, 0);
		for (BarrierEntity b : victim.level().getEntitiesOfClass(BarrierEntity.class, victim.getBoundingBox().inflate(EraThreeBarriers.WALL_REACH), Entity::isAlive)) {
			switch (b.kind()) {
				case LINK -> {
					if (b.targetEntityId() == victim.getId() && b.enemy(attacker)) {
						b.damage(amount, attacker.getEyePosition());
						return true;
					}
				}
				case CAGE -> {
					if (b.targetEntityId() == attacker.getId()) { // whatever it does in there, it does to the cage
						b.damage(amount, body);
						return true;
					}
				}
				case WALL -> {
					Vec3 at = b.crosses(attacker.getEyePosition(), body);
					if (at != null && b.enemy(attacker) && !b.enemy(victim)) {
						b.damage(amount, at);
						return true;
					}
				}
				default -> {
				}
			}
		}
		return false;
	}

	/** Takes {@code amount} off it, with a flash where it was hit. */
	public void damage(float amount, Vec3 from) {
		Vec3 at = from;
		if (kind() == LINK || kind() == CAGE) {
			Vec3 mid = position().add(0, height() * 0.5, 0), d = from.subtract(mid);
			at = d.lengthSqr() < 1.0e-4 ? mid : mid.add(d.normalize().scale(width()));
		}
		ServerLevel level = (ServerLevel) level();
		level.sendParticles(IronManArmoury.SHIELD_STYLE.dustBig(), at.x, at.y, at.z, 8, 0.2, 0.2, 0.2, 0.02);
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 6, 0.15, 0.15, 0.15, 0.12);
		IronManSounds.play(this, IronManSounds.SHIELD_DEFLECT, 0.7f, 1.1f);
		wear(amount);
	}

	private void wear(float amount) {
		hp = Math.max(0f, hp - amount);
		getEntityData().set(HEALTH, hp / maxHp);
		if (hp <= 0f && !isRemoved()) {
			shatter((ServerLevel) level(), position(), getYRot(), width(), height(), kind() == WALL);
			discard();
		}
	}

	/** Its time is up: it goes out quietly. */
	private void fade() {
		IronManSounds.play(this, IronManSounds.SHIELD_DOWN, 0.8f, 1.2f);
		discard();
	}

	// ================================================================== tick

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide()) {
			return;
		}
		if (tickCount >= life()) {
			if (kind() == SHARDS || kind() == DISC) {
				discard();
			} else {
				fade();
			}
			return;
		}
		ServerLevel level = (ServerLevel) level();
		switch (kind()) {
			case WALL -> tickWall(level);
			case DISC -> tickDisc(level);
			case CAGE -> tickCage(level);
			case LINK -> tickLink(level);
			default -> {
			}
		}
		if (!isRemoved() && kind() != SHARDS && kind() != DISC && tickCount % 40 == 0) {
			IronManSounds.play(this, IronManSounds.SHIELD_HUM, 0.4f, 1.0f);
		}
	}

	private static float shotDamage(Projectile shot) {
		return shot instanceof AbstractArrow a ? (float) Math.max(1.0, Math.min(60.0, a.getBaseDamage() * shot.getDeltaMovement().length())) : EraThreeBarriers.SHOT_DAMAGE;
	}

	private static boolean stuck(Projectile shot) {
		return shot instanceof AbstractArrow && shot.getDeltaMovement().lengthSqr() < 0.01;
	}

	private void tickWall(ServerLevel level) {
		Vec3 f = Vec3.directionFromRotation(0f, getYRot());
		AABB box = AABB.ofSize(position().add(0, height() * 0.5, 0), width() + 3, height() + 2, width() + 3);
		float worn = 0f;
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, e -> e.isAlive() && enemy(e))) {
			double s = side(e.position()), depth = 0.35 + e.getBbWidth() * 0.5;
			if (Math.abs(s) > depth || !onFace(e.position(), e.getBbWidth() * 0.4)) {
				continue;
			}
			if (EraOneMk5Moves.boss(e)) {
				worn += EraThreeBarriers.WALL_BOSS_WEAR / 20f; // it can't be held back; it leans on the wall
				continue;
			}
			Vec3 v = e.getDeltaMovement(), away = f.scale(s >= 0 ? 1 : -1);
			Vec3 along = v.subtract(f.scale(v.dot(f)));
			e.setDeltaMovement(along.scale(0.6).add(away.scale(0.28)));
			e.hurtMarked = true;
			worn += EraThreeBarriers.WALL_PUSH_WEAR / 20f;
			if (tickCount % 6 == 0) {
				Vec3 at = e.position().add(0, e.getBbHeight() * 0.6, 0).subtract(f.scale(s));
				level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 2, 0.1, 0.2, 0.1, 0.05);
			}
		}
		if (worn > 0f) {
			wear(worn);
			if (isRemoved()) {
				return;
			}
		}
		for (Projectile shot : level.getEntitiesOfClass(Projectile.class, box.inflate(4), s -> !s.isRemoved())) {
			if (stuck(shot) || shot.getOwner() == null || !enemy(shot.getOwner())) {
				continue;
			}
			Vec3 at = crosses(new Vec3(shot.xo, shot.yo, shot.zo), shot.position().add(shot.getDeltaMovement()));
			if (at != null) {
				float dmg = shotDamage(shot);
				shot.discard();
				damage(dmg, at);
				if (isRemoved()) {
					return;
				}
			}
		}
	}

	// ---- the disc

	private void tickDisc(ServerLevel level) {
		ServerPlayer p = ownerPlayer();
		if (p == null || !p.isAlive()) {
			discard();
			return;
		}
		Vec3 from = position();
		if (!returning && next != null && (!next.isAlive() || next.level() != level)) {
			next = pick(p);
			returning = next == null;
		}
		if (tickCount > EraThreeBarriers.DISC_MAX_TICKS - 40) {
			returning = true;
		}
		Vec3 aim = returning ? EraOneMk34Access.chest(p) : next != null ? EraOneMk34Access.centre(next) : null;
		double step = EraThreeBarriers.DISC_SPEED;
		if (aim != null) {
			Vec3 to = aim.subtract(from);
			if (returning && to.length() <= step + 0.4) {
				IronManSounds.play(p, IronManSounds.CLAMP, 0.7f, 1.5f); // back on the arm
				IronManSounds.play(p, IronManSounds.SHIELD_DEFLECT, 0.4f, 1.6f);
				discard();
				return;
			}
			way = to.lengthSqr() < 1.0e-4 ? way : to.normalize();
			step = Math.min(step, Math.max(0.3, to.length()));
		} else {
			BlockHitResult wall = level.clip(new ClipContext(from, from.add(way.scale(step + 0.3)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
			if (wall.getType() != HitResult.Type.MISS || flown > EraThreeBarriers.DISC_RANGE) {
				if (wall.getType() != HitResult.Type.MISS) {
					IronManSounds.play(this, IronManSounds.SHIELD_DEFLECT, 0.8f, 1.3f);
					level.sendParticles(ParticleTypes.ELECTRIC_SPARK, from.x, from.y, from.z, 10, 0.2, 0.2, 0.2, 0.15);
				}
				next = pick(p);
				returning = next == null;
				return;
			}
		}
		Vec3 to = from.add(way.scale(step));
		setPos(to.x, to.y, to.z);
		flown += step;
		if (returning) {
			return;
		}
		for (LivingEntity e : EraOneMk34Access.along(p, from, to, 0.7)) {
			if (e != next && next != null && !HeroTargets.isHostile(p, e) || !struck.add(e.getId())) {
				continue; // on a bounce it only clips enemies on the way
			}
			EraOneMk34Access.hit(p, e, EraThreeBarriers.DISC_DAMAGE);
			EraOneMk34Access.shove(e, from, 0.55, 0.15);
			Vec3 c = EraOneMk34Access.centre(e);
			level.sendParticles(IronManArmoury.SHIELD_STYLE.dustBig(), c.x, c.y, c.z, 10, 0.25, 0.25, 0.25, 0.02);
			level.sendParticles(ParticleTypes.CRIT, c.x, c.y, c.z, 10, 0.2, 0.2, 0.2, 0.3);
			IronManSounds.play(this, IronManSounds.SHIELD_DEFLECT, 1.0f, 1.0f + 0.12f * bounces);
			IronManSounds.play(this, IronManSounds.CLAP_CLANG, 0.5f, 1.4f);
			if (++bounces >= EraThreeBarriers.DISC_HITS) {
				returning = true;
				return;
			}
			next = pick(p);
			returning = next == null;
			return;
		}
	}

	/** The nearest enemy it hasn't hit yet, in reach and in sight of the disc. */
	private LivingEntity pick(ServerPlayer p) {
		List<LivingEntity> near = new ArrayList<>(com.projecthero.mod.ironman.IronManTargetFilter.picks(level(), p, HeroTargets.around(position(), EraThreeBarriers.DISC_BOUNCE)));
		near.removeIf(e -> struck.contains(e.getId()) || EraOneMk34Access.centre(e).distanceTo(position()) > EraThreeBarriers.DISC_BOUNCE
				|| level().clip(new ClipContext(position(), EraOneMk34Access.centre(e), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() != HitResult.Type.MISS);
		return near.stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(this))).orElse(null);
	}

	// ---- the cage

	private void tickCage(ServerLevel level) {
		if (!(level.getEntity(targetEntityId()) instanceof LivingEntity t) || !t.isAlive() || t.distanceToSqr(this) > 100) {
			fade();
			return;
		}
		t.setDeltaMovement(Vec3.ZERO);
		t.hurtMarked = true;
		t.resetFallDistance();
		if (t instanceof Mob mob) {
			if (tickCount % 10 == 1) {
				EraOneMk34Access.stun(mob, 11);
			}
			if (!EraOneMk5Moves.boss(t) && t.distanceToSqr(this) > 0.01) {
				t.setPos(position());
			}
		} else if (t instanceof Player) {
			if (tickCount % 10 == 1) {
				t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 12, 9, false, false, true));
			}
			if (t.distanceToSqr(this) > 0.35) {
				t.teleportTo(getX(), getY(), getZ());
			}
		}
		AABB box = AABB.ofSize(position().add(0, height() * 0.5, 0), width() * 2 + 2, height() + 2, width() * 2 + 2);
		for (Projectile shot : level.getEntitiesOfClass(Projectile.class, box, s -> !s.isRemoved() && s.getOwner() == t && !stuck(s))) {
			float dmg = shotDamage(shot);
			Vec3 at = shot.position();
			shot.discard();
			damage(dmg, at);
			if (isRemoved()) {
				return;
			}
		}
	}

	// ---- the link

	private void tickLink(ServerLevel level) {
		ServerPlayer p = ownerPlayer();
		if (p == null || !(level.getEntity(targetEntityId()) instanceof LivingEntity t) || !t.isAlive()) {
			fade();
			return;
		}
		setPos(t.getX(), t.getY() + t.getBbHeight() * 0.5, t.getZ());
		double r = width() + 0.5;
		for (Projectile shot : level.getEntitiesOfClass(Projectile.class, AABB.ofSize(position(), r * 2, r * 2, r * 2).inflate(3), s -> !s.isRemoved() && !stuck(s))) {
			Entity by = shot.getOwner();
			if (by == null || !enemy(by)) {
				continue;
			}
			Vec3 a = shot.position(), v = shot.getDeltaMovement();
			double k = v.lengthSqr() < 1.0e-6 ? 0 : Math.max(0, Math.min(1, position().subtract(a).dot(v) / v.lengthSqr()));
			if (a.add(v.scale(k)).distanceTo(position()) <= r) {
				float dmg = shotDamage(shot);
				shot.discard();
				damage(dmg, a);
				if (isRemoved()) {
					return;
				}
			}
		}
	}

	// ================================================================== entity

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(KIND, WALL);
		builder.define(WIDTH, 1f);
		builder.define(HEIGHT, 1f);
		builder.define(HEALTH, 1f);
		builder.define(LIFE, 200);
		builder.define(OWNER, -1);
		builder.define(TARGET, -1);
	}

	@Override
	public AABB getBoundingBoxForCulling() {
		double w = width() * 2 + 4;
		return kind() == LINK ? AABB.ofSize(position(), 70, 40, 70) // its line back to the owner
				: AABB.ofSize(position().add(0, height() * 0.5, 0), w, height() + w, w);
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
