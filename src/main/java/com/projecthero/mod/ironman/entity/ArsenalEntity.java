package com.projecthero.mod.ironman.entity;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.ability.EraOneMk34Access;
import com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves;
import com.projecthero.mod.ironman.ability.era1.EraFourExtremis;
import com.projecthero.mod.ironman.ability.era1.EraThreeArsenal;
import com.projecthero.mod.ironman.ability.era1.EraThreeStarbound;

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
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: whatever a Sentry Age wheel weapon leaves in the world ({@link EraThreeArsenal} has the numbers and fires them): the Wraith's
 * smoke, shock darts and decoy drone, the Starbound's gravity well, solar flare and meteor, the Legion Command's drone swarm and
 * airstrike. It ends when its owner is gone, breaks no blocks and is never saved.
 */
public class ArsenalEntity extends Entity {
	public static final int SMOKE = 0, DART = 1, DECOY = 2, WELL = 3, FLARE = 4, METEOR = 5, SWARM = 6, STRIKE = 7, BURST = 8;
	/** The Mk XVI Extremis: waves along a way (its look only), the Nanosprites' cloud, the Full-Form Repulsor, a magnet's pull on something. */
	public static final int SONIC = 9, SPRITES = 10, NOVA = 11, MAGNET = 12, PLATES = 13, WAVE = 14;
	/** The Mk XVII to XX's, kind 20 and up: {@link EraFourWorld}. */
	public static final int BOLT = 20, CRESCENT = 21, SAW = 22, ARC = 23, RAIL = 24, POP = 25;
	/** The Mk XVIII's: a sticking blob, the Living Blade, Smother, a flying spike, Metal Rain, a tendril, Mind Shock, and a wearer whose lights changed colour. */
	public static final int LIVING_BLADE = 27, SMOTHER = 28, TENDRIL = 31, AURA = 33;
	/** The Mk XIX's: a bolt that grows on its way, and an arrow of light. */
	public static final int PULSE = 34, ARROW = 35;
	/** The Mk XX's: a giant's leg, a beam from orbit, two giant hands, a thrown lance, crushing gravity, a shock ring and a falling meteor. */
	public static final int LEG = 36, COLUMN = 37, HANDS = 38, STAR_LANCE = 39, CRUSH = 40, SHOCK_RING = 41, FALLING = 42;
	/** The Mk XVIII's Living Jaws. */
	public static final int JAWS = 43;
	private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(ArsenalEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> LIFE = SynchedEntityData.defineId(ArsenalEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> OWNER = SynchedEntityData.defineId(ArsenalEntity.class, EntityDataSerializers.INT);
	/** Dart: what it is stuck in. Swarm: what it last shot. Decoy: its image. */
	private static final EntityDataAccessor<Integer> TARGET = SynchedEntityData.defineId(ArsenalEntity.class, EntityDataSerializers.INT);
	/** Swarm: shots fired. Strike: 1 = a suit flies it. */
	private static final EntityDataAccessor<Integer> COUNT = SynchedEntityData.defineId(ArsenalEntity.class, EntityDataSerializers.INT);
	/** Meteor: how grown it is, 0..1. Strike: how high the run is. */
	private static final EntityDataAccessor<Float> SIZE = SynchedEntityData.defineId(ArsenalEntity.class, EntityDataSerializers.FLOAT);

	private UUID owner;
	Vec3 way = Vec3.ZERO, goal = Vec3.ZERO, start = Vec3.ZERO;
	LivingEntity homing;
	EraFourWorld.Shot shot;
	private int stuckTicks = -1;
	double flown;
	final Map<Integer, Integer> hits = new HashMap<>();
	/** Client: when the swarm last fired (its age). */
	public int shotAt = -1;
	private int seen;

	public ArsenalEntity(EntityType<? extends ArsenalEntity> type, Level level) {
		super(type, level);
		noPhysics = true;
		setNoGravity(true);
	}

	static ArsenalEntity make(ServerPlayer p, int kind, Vec3 at, int life) {
		ArsenalEntity a = new ArsenalEntity(IronManEntityTypes.ARSENAL, p.serverLevel());
		a.owner = p.getUUID();
		a.getEntityData().set(KIND, kind);
		a.getEntityData().set(LIFE, life);
		a.getEntityData().set(OWNER, p.getId());
		a.moveTo(at.x, at.y, at.z, p.getYRot(), 0f);
		a.start = at;
		return a;
	}

	static ArsenalEntity add(ServerPlayer p, ArsenalEntity a) {
		p.serverLevel().addFreshEntity(a);
		return a;
	}

	public static ArsenalEntity spawn(ServerPlayer p, int kind, Vec3 at, int life) {
		return add(p, make(p, kind, at, life));
	}

	public static ArsenalEntity dart(ServerPlayer p, Vec3 from, Vec3 dir, LivingEntity target) {
		ArsenalEntity a = make(p, DART, from, (int) (EraThreeArsenal.DART_RANGE / EraThreeArsenal.DART_SPEED) + 6);
		a.way = dir;
		a.homing = target;
		a.face(dir);
		return add(p, a);
	}

	public static ArsenalEntity decoy(ServerPlayer p, Vec3 from, IronManHoloDecoyEntity image) {
		ArsenalEntity a = make(p, DECOY, from, EraThreeArsenal.DRONE_TICKS);
		a.homing = image;
		a.getEntityData().set(TARGET, image.getId());
		return add(p, a);
	}

	public static ArsenalEntity well(ServerPlayer p, Vec3 from, Vec3 at) {
		ArsenalEntity a = make(p, WELL, from, EraThreeArsenal.WELL_FLIGHT_TICKS + EraThreeArsenal.WELL_TICKS);
		a.goal = at;
		return add(p, a);
	}

	public static ArsenalEntity meteor(ServerPlayer p, Vec3 from, Vec3 dir) {
		ArsenalEntity a = make(p, METEOR, from, 80);
		a.way = dir;
		a.face(dir);
		return add(p, a);
	}

	public static ArsenalEntity strike(ServerPlayer p, Vec3 at, Vec3 way, boolean suit) {
		ArsenalEntity a = make(p, STRIKE, at, EraThreeArsenal.STRIKE_WARN_TICKS + EraThreeArsenal.STRIKE_RUN_TICKS + 4);
		a.way = way;
		a.face(way);
		a.getEntityData().set(COUNT, suit ? 1 : 0);
		// under a roof it comes in below it
		BlockHitResult up = p.serverLevel().clip(new ClipContext(at.add(0, 1, 0), at.add(0, EraThreeArsenal.STRIKE_HEIGHT + 2, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		a.getEntityData().set(SIZE, (float) (up.getType() == HitResult.Type.MISS ? EraThreeArsenal.STRIKE_HEIGHT : Math.max(2.5, up.getLocation().y - at.y - 2.2)));
		return add(p, a);
	}

	/** v0.18.11 Extremis: only a look; the damage is the move's own. {@code size}: how big it gets. */
	public static ArsenalEntity show(ServerPlayer p, int kind, Vec3 at, Vec3 way, int life, float size) {
		ArsenalEntity a = make(p, kind, at, life);
		if (way.lengthSqr() > 1.0e-6) {
			a.face(way);
		}
		a.getEntityData().set(SIZE, size);
		return add(p, a);
	}

	/** Lines of force between the wearer and {@code e}; {@code in}: it pulls. */
	public static ArsenalEntity magnet(ServerPlayer p, LivingEntity e, boolean in, int life) {
		ArsenalEntity a = make(p, MAGNET, p.position(), life);
		a.getEntityData().set(TARGET, e.getId());
		a.getEntityData().set(COUNT, in ? 1 : 0);
		return add(p, a);
	}

	void look(int count, int target, float size) {
		getEntityData().set(COUNT, count);
		getEntityData().set(TARGET, target);
		getEntityData().set(SIZE, size);
	}

	/** It is gone in {@code ticks}. */
	void lifeLeft(int ticks) {
		getEntityData().set(LIFE, tickCount + ticks);
	}

	void face(Vec3 d) {
		setYRot((float) (net.minecraft.util.Mth.atan2(d.z, d.x) * net.minecraft.util.Mth.RAD_TO_DEG) - 90f);
		setXRot((float) -(net.minecraft.util.Mth.atan2(d.y, d.horizontalDistance()) * net.minecraft.util.Mth.RAD_TO_DEG));
	}

	// ================================================================== reads (either side)

	public int kind() {
		return getEntityData().get(KIND);
	}

	public int life() {
		return getEntityData().get(LIFE);
	}

	public int ownerEntityId() {
		return getEntityData().get(OWNER);
	}

	public int targetEntityId() {
		return getEntityData().get(TARGET);
	}

	public int count() {
		return getEntityData().get(COUNT);
	}

	public float size() {
		return getEntityData().get(SIZE);
	}

	/** The way the strike runs. */
	public Vec3 along() {
		return Vec3.directionFromRotation(0f, getYRot());
	}

	/** Where the strike's flier is, {@code age} ticks in. */
	public Vec3 flier(double age) {
		return EraThreeArsenal.strikePath(position(), along(), size(), age);
	}

	/** Where drone {@code i} of the swarm is, relative to its owner's feet. */
	public static Vec3 swarmSpot(int i, double age) {
		double a = age * 0.11 + i * Math.PI * 2 / EraThreeArsenal.SWARM_DRONES, r = 1.7 + 0.25 * Math.sin(age * 0.09 + i * 1.7);
		return new Vec3(Math.cos(a) * r, 1.75 + 0.45 * Math.sin(age * 0.13 + i * 2.1), Math.sin(a) * r);
	}

	// ================================================================== tick

	private ServerPlayer ownerPlayer() {
		return owner != null && level().getPlayerByUUID(owner) instanceof ServerPlayer p && p.isAlive() ? p : null;
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide()) {
			if (count() != seen) {
				seen = count();
				shotAt = tickCount;
			}
			return;
		}
		ServerPlayer p = ownerPlayer();
		if (p == null) {
			discard();
			return;
		}
		ServerLevel level = (ServerLevel) level();
		if (kind() >= BOLT) {
			EraFourWorld.tick(this, level, p);
			if (!isRemoved() && tickCount >= life()) {
				discard();
			}
			return;
		}
		switch (kind()) {
			case SMOKE -> tickSmoke(level, p);
			case DART -> tickDart(level, p);
			case DECOY -> tickDecoy(level, p);
			case WELL -> tickWell(level, p);
			case FLARE -> tickFlare(level, p);
			case METEOR -> tickMeteor(level, p);
			case SWARM -> tickSwarm(level, p);
			case STRIKE -> tickStrike(level, p);
			case SPRITES -> {
				if (tickCount % 20 == 5) {
					for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(position().add(0, 1.5, 0), EraFourExtremis.SPRITES_RADIUS * 2, 7,
							EraFourExtremis.SPRITES_RADIUS * 2), e -> e.isAlive() && in(e, EraFourExtremis.SPRITES_RADIUS) && HeroTargets.isHostile(p, e))) {
						EraFourExtremis.choke(p, e);
					}
					IronManSounds.play(this, SoundEvents.BEE_LOOP_AGGRESSIVE, 0.5f, 1.9f);
				}
			}
			case PLATES -> {
				setPos(p.getX(), p.getY(), p.getZ());
				if (!EraFourExtremis.SUIT.equals(com.projecthero.mod.ironman.IronManArmor.wornSuitId(p)) || !com.projecthero.mod.ironman.ability.era1.ExtremisArsenal.platesOut(p)) {
					discard();
				}
			}
			case NOVA, MAGNET -> setPos(p.getX(), p.getY() + (kind() == NOVA ? 1.0 : 0.0), p.getZ());
			case BURST, SONIC, WAVE -> {
			}
			default -> discard();
		}
		if (!isRemoved() && tickCount >= life()) {
			if (kind() == SWARM) {
				IronManSounds.play(p, IronManSounds.CLAMP, 0.7f, 1.5f);
			}
			discard();
		}
	}

	// ---- the Wraith

	private void tickSmoke(ServerLevel level, ServerPlayer p) {
		double r = EraThreeArsenal.SMOKE_RADIUS;
		if (tickCount % 3 == 0) {
			level.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 1.0, getZ(), 6, r * 0.45, 0.8, r * 0.45, 0.01);
		}
		if (tickCount % 5 != 0) {
			return;
		}
		AABB box = AABB.ofSize(position().add(0, 1.5, 0), r * 2, 7, r * 2);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, e -> e.isAlive() && in(e, r) && HeroTargets.isHostile(p, e))) {
			e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 0, false, false, true), p);
			e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 1, false, false, true), p);
			if (e instanceof Mob m && !EraOneMk5Moves.boss(m)) {
				m.setTarget(null);
				m.getNavigation().stop();
			}
		}
		// you, your squad and pets in it are out of sight
		for (Mob m : level.getEntitiesOfClass(Mob.class, box.inflate(28), m -> m.isAlive() && m.getTarget() != null && !EraOneMk5Moves.boss(m) && HeroTargets.isHostile(p, m))) {
			LivingEntity t = m.getTarget();
			if (in(t, r) && !HeroTargets.isHostile(p, t) && m.distanceTo(t) > EraThreeArsenal.SMOKE_NOTICE) {
				m.setTarget(null);
				m.getNavigation().stop();
			}
		}
	}

	private boolean in(Entity e, double r) {
		return e.position().subtract(position()).horizontalDistance() <= r && Math.abs(e.getY() - getY()) < 4;
	}

	private void tickDart(ServerLevel level, ServerPlayer p) {
		if (stuckTicks >= 0) {
			if (homing == null || !homing.isAlive() || homing.level() != level) {
				discard();
				return;
			}
			Vec3 c = EraOneMk34Access.centre(homing).add(goal);
			setPos(c.x, c.y, c.z);
			if (++stuckTicks % EraThreeArsenal.DART_SHOCK_EVERY == 0) {
				EraOneMk34Access.hit(p, homing, EraThreeArsenal.DART_SHOCK);
				if (!EraOneMk5Moves.boss(homing)) {
					homing.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 12, 5, false, false, true), p);
				}
				level.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 14, 0.35, 0.5, 0.35, 0.25);
				IronManSounds.play(this, IronManSounds.SURGE_CRACKLE, 0.5f, 1.7f);
			}
			return;
		}
		Vec3 from = position();
		if (homing != null && homing.isAlive()) {
			Vec3 want = EraOneMk34Access.centre(homing).subtract(from);
			double bend = want.length() <= EraThreeArsenal.DART_SPEED * 1.5 ? 1.0 : Math.min(1.0, 0.35 + tickCount * 0.15); // never past it
			way = way.scale(1 - bend).add(want.normalize().scale(bend)).normalize();
			face(way);
		}
		Vec3 to = from.add(way.scale(EraThreeArsenal.DART_SPEED));
		BlockHitResult wall = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		if (wall.getType() != HitResult.Type.MISS) {
			to = wall.getLocation();
		}
		List<LivingEntity> on = EraOneMk34Access.along(p, from, to, 0.35);
		if (!on.isEmpty()) {
			homing = on.get(0);
			EraOneMk34Access.hit(p, homing, EraThreeArsenal.DART_DAMAGE);
			stuckTicks = 0;
			goal = new Vec3((random.nextDouble() - 0.5) * homing.getBbWidth() * 0.6, (random.nextDouble() - 0.3) * homing.getBbHeight() * 0.4, 0)
					.subtract(way.scale(homing.getBbWidth() * 0.45));
			getEntityData().set(TARGET, homing.getId());
			getEntityData().set(LIFE, tickCount + EraThreeArsenal.DART_SHOCKS * EraThreeArsenal.DART_SHOCK_EVERY + 2);
			IronManSounds.play(this, IronManSounds.ENERGY_IMPACT, 0.4f, 1.8f);
			return;
		}
		setPos(to.x, to.y, to.z);
		if (wall.getType() != HitResult.Type.MISS) {
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, to.x, to.y, to.z, 8, 0.1, 0.1, 0.1, 0.15);
			discard();
		}
	}

	private void tickDecoy(ServerLevel level, ServerPlayer p) {
		boolean lost = homing == null || homing.isRemoved() || !homing.isAlive();
		if (!lost) {
			Vec3 want = homing.position().add(0.35 * Math.sin(tickCount * 0.13), 2.5 + 0.12 * Math.sin(tickCount * 0.21), 0.35 * Math.cos(tickCount * 0.13));
			Vec3 at = position().add(want.subtract(position()).scale(0.25));
			setPos(at.x, at.y, at.z);
		}
		if (tickCount % 20 == 1) {
			IronManSounds.play(this, SoundEvents.BEE_LOOP_AGGRESSIVE, 0.25f, 1.9f);
		}
		int left = life() - tickCount;
		if (!lost && left <= 20 && left % 5 == 0) {
			IronManSounds.play(this, IronManSounds.SCAN_CHIRP, 0.8f, 1.2f + (20 - left) * 0.03f); // about to go
		}
		if (lost || left <= 1) {
			Vec3 at = lost ? position().add(0, -1.5, 0) : homing.position().add(0, 1, 0);
			EraThreeArsenal.blast(p, level, at, EraThreeArsenal.DRONE_RADIUS, EraThreeArsenal.DRONE_DAMAGE, 0.9);
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 50, 1.2, 0.8, 1.2, 0.4);
			level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y, at.z, 24, 1.2, 0.6, 1.2, 0.05);
			EraOneMk34Access.soundAt(level, at, SoundEvents.GENERIC_EXPLODE, 1.0f, 1.4f);
			EraOneMk34Access.soundAt(level, at, IronManSounds.SURGE_END, 1.0f, 1.2f);
			if (homing instanceof IronManHoloDecoyEntity image) {
				image.vanish();
			}
			discard();
		}
	}

	// ---- the Starbound

	private void tickWell(ServerLevel level, ServerPlayer p) {
		if (tickCount <= EraThreeArsenal.WELL_FLIGHT_TICKS) {
			Vec3 at = start.lerp(goal, tickCount / (double) EraThreeArsenal.WELL_FLIGHT_TICKS);
			setPos(at.x, at.y, at.z);
			if (tickCount == EraThreeArsenal.WELL_FLIGHT_TICKS) {
				EraOneMk34Access.soundAt(level, at, SoundEvents.BEACON_ACTIVATE, 1.4f, 0.5f);
				EraOneMk34Access.soundAt(level, at, SoundEvents.PORTAL_TRIGGER, 0.4f, 1.7f);
			}
			return;
		}
		Vec3 c = position();
		boolean last = tickCount >= life() - 1;
		int age = tickCount - EraThreeArsenal.WELL_FLIGHT_TICKS;
		for (LivingEntity e : EraOneMk34Access.around(p, c, EraThreeArsenal.WELL_RADIUS)) {
			double d = EraOneMk34Access.centre(e).distanceTo(c);
			if (last) {
				if (d <= EraThreeArsenal.WELL_CORE + 1.0) {
					EraOneMk34Access.hit(p, e, EraThreeArsenal.WELL_COLLAPSE);
				}
				if (!EraOneMk5Moves.boss(e)) {
					EraOneMk34Access.shove(e, c, 1.0, 0.45);
				}
				continue;
			}
			if (!EraOneMk5Moves.boss(e)) {
				EraOneMk34Access.pull(e, c.subtract(0, e.getBbHeight() * 0.5, 0), 0.22 + 0.25 * (1 - d / EraThreeArsenal.WELL_RADIUS));
				e.resetFallDistance();
			}
			if (age % EraThreeArsenal.WELL_HIT_EVERY == 0) {
				EraOneMk34Access.hit(p, e, EraThreeArsenal.WELL_DAMAGE);
			}
		}
		if (age % 20 == 0 && !last) {
			EraOneMk34Access.soundAt(level, c, SoundEvents.CONDUIT_AMBIENT, 1.4f, 0.5f);
		}
		if (tickCount % 2 == 0) {
			double a = tickCount * 0.5;
			for (int i = 0; i < 3; i++) {
				double b = a + i * Math.PI * 2 / 3, r = EraThreeArsenal.WELL_RADIUS * 0.8;
				level.sendParticles(ParticleTypes.REVERSE_PORTAL, c.x + Math.cos(b) * r, c.y, c.z + Math.sin(b) * r, 0, -Math.cos(b), 0, -Math.sin(b), 0.35);
			}
		}
		if (last) {
			level.sendParticles(ParticleTypes.EXPLOSION, c.x, c.y, c.z, 2, 0.4, 0.4, 0.4, 0);
			level.sendParticles(ParticleTypes.REVERSE_PORTAL, c.x, c.y, c.z, 80, 0.4, 0.4, 0.4, 0.6);
			EraOneMk34Access.soundAt(level, c, SoundEvents.WARDEN_SONIC_BOOM, 0.9f, 0.7f);
			EraOneMk34Access.soundAt(level, c, SoundEvents.RESPAWN_ANCHOR_DEPLETE, 1.2f, 0.7f);
		}
	}

	private void tickFlare(ServerLevel level, ServerPlayer p) {
		Vec3 c = EraOneMk34Access.chest(p);
		if (tickCount <= EraThreeArsenal.FLARE_CHARGE_TICKS) {
			setPos(c.x, c.y, c.z);
		}
		if (tickCount != EraThreeArsenal.FLARE_CHARGE_TICKS) {
			return;
		}
		boolean sun = sunOn(level, p);
		float dmg = EraThreeArsenal.FLARE_DAMAGE * (sun ? EraThreeArsenal.FLARE_SUN : 1f);
		for (LivingEntity e : EraOneMk34Access.around(p, c, EraThreeArsenal.FLARE_RADIUS)) {
			if (e.hasLineOfSight(p) || p.hasLineOfSight(e)) {
				EraOneMk34Access.hit(p, e, dmg);
				e.setRemainingFireTicks(Math.max(e.getRemainingFireTicks(), EraThreeArsenal.FLARE_FIRE_TICKS));
				e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, EraThreeArsenal.FLARE_BLIND_TICKS, 0, false, true, true), p);
				EraOneMk34Access.shove(e, c, 0.5, 0.15);
			}
		}
		getEntityData().set(SIZE, sun ? 1.2f : 1f);
		level.sendParticles(ParticleTypes.FLASH, c.x, c.y, c.z, 2, 0.2, 0.2, 0.2, 0);
		level.sendParticles(ParticleTypes.FLAME, c.x, c.y, c.z, 60, 0.6, 0.6, 0.6, 0.45);
		EraOneMk34Access.sound(p, SoundEvents.TOTEM_USE, 0.7f, 1.5f);
		EraOneMk34Access.sound(p, SoundEvents.FIRECHARGE_USE, 1.4f, 0.6f);
		EraOneMk34Access.sound(p, IronManSounds.SURGE, 1.0f, 1.3f);
	}

	/** Daylight on the owner, under the open sky. */
	public static boolean sunOn(ServerLevel level, ServerPlayer p) {
		return EraThreeStarbound.regenFactor(p) > 1f;
	}

	/** A ball of fire {@code size} blocks wide each way: only the look of it, the damage is the caller's. */
	private static void burst(ServerPlayer p, ServerLevel level, Vec3 at, float size) {
		ArsenalEntity burst = make(p, BURST, at, 18);
		burst.getEntityData().set(SIZE, size);
		level.addFreshEntity(burst);
	}

	private void tickMeteor(ServerLevel level, ServerPlayer p) {
		Vec3 from = position(), to = from.add(way.scale(EraThreeArsenal.METEOR_SPEED));
		BlockHitResult wall = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		boolean land = wall.getType() != HitResult.Type.MISS;
		if (land) {
			to = wall.getLocation();
		}
		float grown = (float) Math.min(1.0, flown / EraThreeArsenal.METEOR_GROW);
		List<LivingEntity> on = EraOneMk34Access.along(p, from, to, 0.35 + grown * 0.7);
		if (!on.isEmpty()) {
			land = true;
			to = EraOneMk34Access.centre(on.get(0));
		}
		setPos(to.x, to.y, to.z);
		flown += EraThreeArsenal.METEOR_SPEED;
		getEntityData().set(SIZE, grown);
		level.sendParticles(ParticleTypes.FLAME, from.x, from.y, from.z, 3 + (int) (grown * 6), 0.1 + grown * 0.4, 0.1 + grown * 0.4, 0.1 + grown * 0.4, 0.02);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, from.x, from.y, from.z, 2 + (int) (grown * 3), 0.1 + grown * 0.4, 0.1 + grown * 0.4, 0.1 + grown * 0.4, 0.01);
		if (land || flown > EraThreeArsenal.METEOR_RANGE) {
			double r = EraThreeArsenal.METEOR_RADIUS_MIN + (EraThreeArsenal.METEOR_RADIUS_MAX - EraThreeArsenal.METEOR_RADIUS_MIN) * grown;
			float dmg = EraThreeArsenal.METEOR_DAMAGE_MIN + (EraThreeArsenal.METEOR_DAMAGE_MAX - EraThreeArsenal.METEOR_DAMAGE_MIN) * grown;
			EraThreeArsenal.blast(p, level, to, r, dmg, 0.8 + grown * 0.6);
			for (LivingEntity e : EraOneMk34Access.around(p, to, r)) {
				e.setRemainingFireTicks(Math.max(e.getRemainingFireTicks(), 80));
			}
			level.sendParticles(ParticleTypes.LAVA, to.x, to.y, to.z, 10 + (int) (grown * 20), r * 0.3, 0.3, r * 0.3, 0);
			level.sendParticles(ParticleTypes.FLAME, to.x, to.y, to.z, 40, r * 0.3, 0.4, r * 0.3, 0.15);
			burst(p, level, to, (float) r);
			EraOneMk34Access.soundAt(level, to, SoundEvents.GENERIC_EXPLODE, 1.2f + grown, 1.0f - grown * 0.4f);
			EraOneMk34Access.soundAt(level, to, SoundEvents.DEEPSLATE_BREAK, 1.5f, 0.6f);
			discard();
		}
	}

	// ---- the Legion Command

	private void tickSwarm(ServerLevel level, ServerPlayer p) {
		if (!p.isAlive() || !com.projecthero.mod.ironman.ability.era1.EraThreeLegion.SUIT.equals(com.projecthero.mod.ironman.IronManArmor.wornSuitId(p))) {
			discard(); // back in their racks with the suit
			return;
		}
		setPos(p.getX(), p.getY(), p.getZ());
		if (tickCount % 30 == 1) {
			IronManSounds.play(p, SoundEvents.BEE_LOOP_AGGRESSIVE, 0.25f, 1.6f);
		}
		if (tickCount < 12 || tickCount % EraThreeArsenal.SWARM_EVERY != 0) {
			return;
		}
		int i = count() % EraThreeArsenal.SWARM_DRONES;
		Vec3 from = position().add(swarmSpot(i, tickCount));
		LivingEntity best = null;
		for (LivingEntity e : com.projecthero.mod.ironman.IronManTargetFilter.picks(level, p, HeroTargets.around(p.position(), EraThreeArsenal.SWARM_RANGE))) {
			if (e instanceof IronManHoloDecoyEntity || e.distanceTo(p) > EraThreeArsenal.SWARM_RANGE || best != null && best.distanceToSqr(p) <= e.distanceToSqr(p)
					|| level.clip(new ClipContext(from, EraOneMk34Access.centre(e), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() != HitResult.Type.MISS) {
				continue;
			}
			best = e;
		}
		if (best == null) {
			return;
		}
		getEntityData().set(TARGET, best.getId());
		getEntityData().set(COUNT, count() + 1);
		EraOneMk34Access.hit(p, best, EraThreeArsenal.SWARM_DAMAGE);
		Vec3 c = EraOneMk34Access.centre(best);
		level.sendParticles(ParticleTypes.CRIT, c.x, c.y, c.z, 4, 0.15, 0.2, 0.15, 0.2);
		EraOneMk34Access.soundAt(level, from, IronManSounds.REPULSOR_ZAP, 0.35f, 1.8f);
	}

	private void tickStrike(ServerLevel level, ServerPlayer p) {
		int run = tickCount - EraThreeArsenal.STRIKE_WARN_TICKS;
		Vec3 along = along(), at = position();
		if (run < 0) {
			if (tickCount % 6 == 1) {
				EraOneMk34Access.soundAt(level, at, IronManSounds.SCAN_CHIRP, 0.9f, 0.9f + tickCount * 0.02f);
			}
			return;
		}
		if (run == 0) {
			EraOneMk34Access.soundAt(level, at, IronManSounds.SUPERSONIC, 1.4f, 1.1f);
		}
		// eight shots, one under the flier each time it is over the next spot of the line
		double u = (run * 2.0 / EraThreeArsenal.STRIKE_RUN_TICKS - 1) * EraThreeArsenal.STRIKE_APPROACH;
		double gap = EraThreeArsenal.STRIKE_LENGTH / (EraThreeArsenal.STRIKE_SHOTS - 1);
		while (stuckTicks + 1 < EraThreeArsenal.STRIKE_SHOTS && u >= -EraThreeArsenal.STRIKE_LENGTH / 2 + (stuckTicks + 1) * gap) {
			stuckTicks++;
			Vec3 hit = EraOneMk34Access.groundAt(p, at.add(along.scale(-EraThreeArsenal.STRIKE_LENGTH / 2 + stuckTicks * gap)).add(0, 2.0, 0));
			for (LivingEntity e : EraOneMk34Access.around(p, hit.add(0, 0.6, 0), EraThreeArsenal.STRIKE_RADIUS)) {
				if (hits.merge(e.getId(), 1, Integer::sum) <= EraThreeArsenal.STRIKE_MAX_HITS) {
					EraOneMk34Access.hit(p, e, EraThreeArsenal.STRIKE_DAMAGE);
					EraOneMk34Access.shove(e, hit, 0.35, 0.2);
				}
			}
			burst(p, level, hit.add(0, 0.7, 0), 1.9f);
			level.sendParticles(ParticleTypes.EXPLOSION, hit.x, hit.y + 0.4, hit.z, 1, 0, 0, 0, 0);
			level.sendParticles(ParticleTypes.FLAME, hit.x, hit.y + 0.2, hit.z, 14, 0.5, 0.2, 0.5, 0.08);
			level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, hit.x, hit.y + 0.3, hit.z, 3, 0.4, 0.1, 0.4, 0.02);
			EraOneMk34Access.soundAt(level, hit, SoundEvents.GENERIC_EXPLODE, 0.8f, 1.3f);
			EraOneMk34Access.soundAt(level, hit, IronManSounds.MINIGUN_FIRE, 0.8f, 0.8f);
		}
	}

	/** Gametests: shots landed (strike) or fired (swarm). */
	public int shots() {
		return kind() == STRIKE ? stuckTicks + 1 : count();
	}

	// ================================================================== entity

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(KIND, SMOKE);
		builder.define(LIFE, 100);
		builder.define(OWNER, -1);
		builder.define(TARGET, -1);
		builder.define(COUNT, 0);
		builder.define(SIZE, 0f);
	}

	@Override
	public AABB getBoundingBoxForCulling() {
		double w = switch (kind()) {
			case DART, DECOY -> 3;
			case METEOR -> 12;
			case STRIKE -> 60;
			case SWARM, MAGNET, JAWS -> 40;
			case RAIL -> 110;
			case LEG, COLUMN, FALLING -> 90;
			default -> 24;
		};
		return AABB.ofSize(position(), w, w, w);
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
