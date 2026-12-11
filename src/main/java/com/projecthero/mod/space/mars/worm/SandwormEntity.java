package com.projecthero.mod.space.mars.worm;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.projecthero.mod.allmight.AllMightShockwave;
import com.projecthero.mod.entity.BigHitboxes;
import com.projecthero.mod.event.EventBossBar;
import com.projecthero.mod.event.boss.BossTargets;
import com.projecthero.mod.event.boss.BossThreat;
import com.projecthero.mod.space.SpaceBlocks;
import com.projecthero.mod.space.mars.api.MarsTrials;
import com.projecthero.mod.space.mars.rover.RoverVehicle;
import com.projecthero.mod.space.mars.worm.SandwormSpine.Zone;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import org.joml.Vector3f;

/**
 * v0.18.2: <b>THE SANDWORM</b> of the Crimson Dunes, 60 blocks long (docs/MARS_WORM_ROVER_REFERENCE.md). Noise or a Thumper brings it
 * ({@link WormHunt}); it is never saved and never changes a block.
 *
 * <p>It moves itself: every attack is a path for its head, and the body follows that exact path ({@link SandwormSpine}). The boxes of
 * {@link SandwormPart}s say something was hit; the line of the swing or shot against the real shape of the body says what: armour takes
 * nothing, the glowing gaps and the open mouth do.
 */
public class SandwormEntity extends Monster implements BigHitboxes.Big {
	private static final EntityDataAccessor<Integer> ACT = SynchedEntityData.defineId(SandwormEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> OPEN = SynchedEntityData.defineId(SandwormEntity.class, EntityDataSerializers.BOOLEAN);
	/** The whirlpool's middle; y -9999 = none. */
	private static final EntityDataAccessor<Vector3f> WHIRL = SynchedEntityData.defineId(SandwormEntity.class, EntityDataSerializers.VECTOR3);
	/** Blocks the dead body has sunk. */
	private static final EntityDataAccessor<Float> SUNK = SynchedEntityData.defineId(SandwormEntity.class, EntityDataSerializers.FLOAT);
	private static final Vector3f NO_WHIRL = new Vector3f(0, -9999, 0);
	public static final double WHIRL_RADIUS = 15;
	private static final int PARTS = 24;

	public enum Act {
		ARRIVE, LURK, BURST, BREACH, LUNGE, SPIT, SKY, WHIRL, CIRCLE, ROAR, LEAVE, DEATH
	}

	private record Blow(Entity by, Entity direct, Holder<DamageType> type) {
	}

	private static final class Wave {
		final Vec3 centre;
		final Set<Integer> hit = new HashSet<>();
		double radius;

		Wave(Vec3 centre, double radius) {
			this.centre = centre;
			this.radius = radius;
		}
	}

	public final SandwormSpine spine = new SandwormSpine();
	/** Client: how far the jaws are open, 0 to 1. */
	public float jaw, jawO;

	private final BossThreat threat = new BossThreat(this).range(110).filter(this::fair).holdWhile(() -> act() != Act.LURK);
	private final List<SandwormPart> parts = new ArrayList<>();
	private final List<ServerPlayer> newcomers = new ArrayList<>();
	private final Set<UUID> fighters = new HashSet<>();
	private final List<Wave> waves = new ArrayList<>();
	private final Map<Blow, Map<Entity, Integer>> blows = new HashMap<>();
	private final Map<Integer, Integer> touched = new HashMap<>();
	private final Map<UUID, Integer> hinted = new HashMap<>();
	private long blowTick;
	private EventBossBar bossBar;
	private BlockPos home;
	/** Summoned by a command: any ground will do. */
	private boolean anywhere;
	/** It came to a Thumper, so staying quiet doesn't send it away. */
	private boolean called;
	private int t, stage, gap = 40, phase = 1, crowd = 1, alone, quiet, clang, splash;
	private Act last = Act.LURK;
	private Vec3 mark = Vec3.ZERO, spot = Vec3.ZERO;
	/** The curve the head follows: from, bend, to. */
	private Vec3 a, c, b;
	private int pathTicks, pathAt;
	private boolean easeOut;
	private float acted;
	private double lap;

	public SandwormEntity(EntityType<? extends SandwormEntity> type, Level level) {
		super(type, level);
		noPhysics = true;
		setNoGravity(true);
		noCulling = true;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, SandwormConfig.stats().health).add(Attributes.ARMOR, SandwormConfig.stats().armor)
				.add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.FOLLOW_RANGE, 96);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder d) {
		super.defineSynchedData(d);
		d.define(ACT, Act.ARRIVE.ordinal());
		d.define(OPEN, false);
		d.define(WHIRL, NO_WHIRL);
		d.define(SUNK, 0f);
	}

	public Act act() {
		return Act.values()[entityData.get(ACT)];
	}

	public boolean open() {
		return entityData.get(OPEN);
	}

	public float sunk() {
		return entityData.get(SUNK);
	}

	public int phase() {
		return phase;
	}

	public BossThreat threat() {
		return threat;
	}

	public List<SandwormPart> parts() {
		return List.copyOf(parts);
	}

	/** Before it is added to the world: where it comes up from, and what it comes for. */
	public void begin(BlockPos home, Vec3 from, boolean called, boolean anywhere) {
		this.home = home;
		this.called = called;
		this.anywhere = anywhere;
		setPos(from);
		spine.reset(from, from.subtract(home.getCenter()).multiply(1, 0, 1).add(0, -8, 0));
	}

	private void start(Act next) {
		last = act() == Act.LURK ? last : act();
		entityData.set(ACT, next.ordinal());
		entityData.set(OPEN, false);
		entityData.set(WHIRL, NO_WHIRL);
		t = 0;
		stage = 0;
		pathTicks = 0;
		acted = 0;
	}

	private void stage(int n) {
		stage = n;
		t = 0;
	}

	private void open(boolean o) {
		entityData.set(OPEN, o);
	}

	// ---------------------------------------------------------------- the ground

	private double top(Vec3 p) {
		return WormGround.top(level(), p.x, p.z);
	}

	private Vec3 ground(Vec3 p) {
		return new Vec3(p.x, top(p), p.z);
	}

	private boolean deep(Vec3 p) {
		return anywhere || WormGround.deep(level(), p.x, p.z);
	}

	/** Is this part of the body out of the sand? */
	public boolean exposed(double s) {
		Vec3 p = spine.at(s);
		return p.y + SandwormSpine.radius(s) > top(p) + 0.4;
	}

	/** Somebody it may fight: near its hunting ground, not too high over it, not under it, and no prisoner of the Trials. */
	public boolean fair(LivingEntity e) {
		if (home == null || e.level() != level() || !BossTargets.isVictim(this, e) || e instanceof Player p && MarsTrials.captive(p)) {
			return false;
		}
		double dx = e.getX() - home.getX(), dz = e.getZ() - home.getZ(), r = SandwormConfig.stats().arenaRadius, up = e.getY() - top(e.position());
		return dx * dx + dz * dz <= r * r && up > -4 && up < SandwormConfig.stats().arenaHeight;
	}

	private List<LivingEntity> victims(Vec3 at, double radius, double down, double up) {
		return level().getEntitiesOfClass(LivingEntity.class, new AABB(at.x - radius, at.y - down, at.z - radius, at.x + radius, at.y + up, at.z + radius),
				v -> fair(v) && v.position().subtract(at).horizontalDistance() <= radius + v.getBbWidth() * 0.5);
	}

	/** Deep sand about {@code dist} blocks from {@code from}, on the worm's own side if it can be. Null = none. */
	private Vec3 hole(Vec3 from, double dist) {
		double base = Mth.atan2(getZ() - from.z, getX() - from.x);
		for (int ring = 0; ring < 3; ring++) {
			for (int i = 0; i < 12; i++) {
				double g = base + (i % 2 == 0 ? i / 2 : -i / 2 - 1) * Math.PI / 6, r = dist + ring * 10;
				Vec3 p = new Vec3(from.x + Math.cos(g) * r, 0, from.z + Math.sin(g) * r);
				if (deep(p)) {
					return ground(p);
				}
			}
		}
		return null;
	}

	// ---------------------------------------------------------------- moving

	private void path(Vec3 bend, Vec3 to, int ticks, boolean easeOut) {
		a = position();
		c = bend;
		b = to;
		pathTicks = ticks;
		pathAt = 0;
		this.easeOut = easeOut;
	}

	/** One tick along the curve. True once it is there. */
	private boolean follow() {
		if (pathTicks == 0) {
			return true;
		}
		double k = ++pathAt / (double) pathTicks, e = easeOut ? 1 - (1 - k) * (1 - k) : k, q = 1 - e;
		setPos(a.scale(q * q).add(c.scale(2 * q * e)).add(b.scale(e * e)));
		if (pathAt >= pathTicks) {
			pathTicks = 0;
			return true;
		}
		return false;
	}

	/** Swims under the sand toward {@code to} at this depth, turning like something long. True when close. */
	private boolean swim(Vec3 to, double depth, double speed) {
		Vec3 p = position(), want = new Vec3(to.x, 0, to.z), flat = want.subtract(p.x, 0, p.z);
		double left = flat.length();
		Vec3 way = spine.way(0, 0).multiply(1, 0, 1), go = left < 0.2 ? way : flat.normalize();
		way = way.lengthSqr() < 0.04 ? go : way.normalize();
		Vec3 dir = way.lerp(go, left < 10 ? 0.5 : 0.16);
		dir = dir.lengthSqr() < 0.01 ? new Vec3(-go.z, 0, go.x) : dir.normalize();
		double v = Math.min(speed, left), y = WormGround.low(level(), p.x, p.z);
		for (int i = 5; i <= 10; i += 5) { // down the face of a dune it goes deeper in time, so it doesn't slide out into the open
			y = Math.min(y, WormGround.low(level(), p.x + dir.x * i, p.z + dir.z * i));
		}
		setPos(p.x + dir.x * v, p.y + Mth.clamp((y - depth - p.y) * 0.25, -1.6, 0.6), p.z + dir.z * v);
		return left < 2.5;
	}

	/** Rears up out of the sand, curling toward {@code at}. */
	private void rear(Vec3 at, double height, int ticks) {
		Vec3 p = position(), g = ground(p), f = at.subtract(p).multiply(1, 0, 1);
		f = f.lengthSqr() < 1 ? new Vec3(1, 0, 0) : f.normalize();
		path(new Vec3(p.x + f.x, g.y + height * 1.7, p.z + f.z), new Vec3(p.x + f.x * 8, g.y + height, p.z + f.z * 8), ticks, true);
	}

	/** Back under, over the top of its own arch. */
	private void dive() {
		Vec3 p = position(), w = spine.way(0, 0), f = w.multiply(1, 0, 1);
		f = f.lengthSqr() < 0.03 ? new Vec3(Math.cos(tickCount), 0, Math.sin(tickCount)) : f.normalize();
		double h = Math.max(0, p.y - top(p));
		boolean low = h < 4;
		Vec3 to = ground(p.add(f.scale(low ? 13 : 10 + h * 0.25))).add(0, -13, 0);
		Vec3 bend = low ? new Vec3(p.x + f.x * 7, p.y + 1.5, p.z + f.z * 7) : p.add(w.scale(3 + h * 0.2)).add(f.scale(5 + h * 0.15)).add(0, 2, 0);
		start(Act.LURK);
		path(bend, to, (int) (18 + h * 0.8), false);
		gap = SandwormConfig.attacks().rest[Mth.clamp(phase - 1, 0, 2)];
	}

	private boolean hurtEnough() {
		return acted >= getMaxHealth() * SandwormConfig.stats().diveAfter;
	}

	// ---------------------------------------------------------------- tick

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide) {
			spine.push(position());
			jawO = jaw;
			float want = open() ? act() == Act.DEATH || act() == Act.ROAR ? 0.85f + 0.15f * Mth.sin(tickCount * 0.9f) : 0.9f + 0.1f * Mth.sin(tickCount * 0.35f) : 0.03f;
			jaw += (want - jaw) * 0.3f;
			Vector3f w = entityData.get(WHIRL);
			if (w.y > -9000) {
				for (Player p : level().players()) {
					if (p.isLocalPlayer() && !p.getAbilities().invulnerable && !p.isSpectator() && !p.isPassenger()) {
						pull(p, new Vec3(w));
					}
				}
			}
		}
	}

	/** The whirlpool: draws you in and round while you are on the sand. Sprinting out or jumping beats it. */
	private static void pull(Player p, Vec3 middle) {
		Vec3 d = middle.subtract(p.position()).multiply(1, 0, 1);
		double far = d.length();
		if (far < 0.8 || far > WHIRL_RADIUS || Math.abs(p.getY() - middle.y) > 5 || !p.onGround()) {
			return;
		}
		Vec3 in = d.scale(1 / far);
		double k = 0.055 + 0.03 * (1 - far / WHIRL_RADIUS);
		p.setDeltaMovement(p.getDeltaMovement().add(in.x * k - in.z * k * 0.7, 0, in.z * k + in.x * k * 0.7));
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (!(level() instanceof ServerLevel server) || isRemoved() || isNoAi()) {
			return;
		}
		if (home == null) { // /summon or the egg
			begin(blockPosition(), position().add(0, -14, 0), true, true);
		}
		t++;
		LivingEntity target = act() == Act.DEATH || act() == Act.LEAVE ? null : acquire(server);
		double was = getY() - top(position());
		switch (act()) {
			case ARRIVE -> arrive(server);
			case LURK -> lurk(server, target);
			case BURST, WHIRL, SKY -> burst(server, target);
			case BREACH -> breach(server, target);
			case LUNGE, SPIT, ROAR -> rearUp(server, target);
			case CIRCLE -> circle(server, target);
			case LEAVE -> {
				setPos(getX(), getY() - 0.6, getZ());
				if (t > 90) {
					discard();
				}
			}
			case DEATH -> death(server);
		}
		if (isRemoved()) {
			return;
		}
		spine.push(position());
		double is = getY() - top(position());
		if (was * is < 0 && spine.step() > 0.3 && splash < tickCount) { // in or out of the sand
			splash = tickCount + 8;
			plume(server, ground(position()), 160, 3.2);
			sound(server, position(), SoundEvents.WARDEN_EMERGE, 3, 1.4f);
		}
		fit(server);
		newcomers.removeIf(p -> {
			if (ServerPlayNetworking.canSend(p, MarsWorm.Path.TYPE)) {
				ServerPlayNetworking.send(p, new MarsWorm.Path(getId(), spine.path().stream().map(Vec3::toVector3f).toList()));
			}
			return true;
		});
		sift(server);
		ripple(server);
		if (act() != Act.DEATH && act() != Act.LEAVE) {
			touch();
			if (act() != Act.ARRIVE) {
				bar(server);
			}
			if (tickCount % 20 == 0) {
				grow(server);
			}
		}
	}

	private LivingEntity acquire(ServerLevel server) {
		threat.tick();
		LivingEntity e = getTarget();
		if (e != null && !fair(e)) {
			setTarget(e = null);
		}
		if (e == null) {
			double best = Double.MAX_VALUE;
			for (ServerPlayer p : server.players()) {
				double d = p.distanceToSqr(home.getCenter());
				if (d < best && fair(p)) {
					best = d;
					e = p;
				}
			}
			setTarget(e);
		}
		alone = e == null ? alone + 1 : 0;
		if (alone > SandwormConfig.stats().resetTicks) {
			leave(server, "lost");
		}
		return e;
	}

	/** Gives up and goes back down. */
	public void leave(ServerLevel server, String why) {
		if (act() != Act.LEAVE && act() != Act.DEATH) {
			tell(server, why, ChatFormatting.GRAY);
			over(server);
			start(Act.LEAVE);
		}
	}

	// ---------------------------------------------------------------- the attacks

	/** The hunt: a ridge comes over the dunes. Everyone quiet for 8 seconds and it loses you. */
	private void arrive(ServerLevel server) {
		Vec3 at = home.getCenter();
		boolean there = swim(at, 4.5, 0.85);
		if (t % 30 == 1) {
			AllMightShockwave.shake(server, position(), 0.5f, 20);
			sound(server, ground(position()), SoundEvents.WARDEN_DIG, 4, 0.6f);
		}
		quiet = called || WormHunt.loud(server, at, 48) ? 0 : quiet + 1;
		if (quiet > 160) {
			leave(server, "quiet");
		} else if (there || t > 260) {
			tell(server, "hint", ChatFormatting.GOLD);
			start(Act.BURST);
			mark = ground(at);
			stage(1);
		}
	}

	private void lurk(ServerLevel server, LivingEntity target) {
		if (pathTicks > 0) {
			follow();
			return;
		}
		if (target == null) {
			swim(home.getCenter().add(Math.cos(tickCount * 0.02) * 20, 0, Math.sin(tickCount * 0.02) * 20), 7, 0.6);
			return;
		}
		double g = Mth.atan2(getZ() - target.getZ(), getX() - target.getX()) + 0.5;
		swim(target.position().add(Math.cos(g) * 22, 0, Math.sin(g) * 22), 4.5, 1.05);
		if (--gap > 0) {
			return;
		}
		int want = phaseFor(getHealth() / getMaxHealth());
		if (want > phase) {
			phase++;
			tell(server, "phase" + phase, ChatFormatting.GOLD);
			start(Act.ROAR);
			return;
		}
		start(choose(target));
	}

	private Act choose(LivingEntity target) {
		List<Act> can = new ArrayList<>();
		double up = target.getY() - top(target.position());
		boolean sand = deep(target.position());
		if (up > 6) {
			add(can, Act.SPIT, 3);
			add(can, Act.SKY, sand ? 5 : 0);
		} else if (!sand) {
			add(can, Act.SPIT, 5);
		} else {
			add(can, Act.BURST, 4);
			add(can, Act.BREACH, 4);
			add(can, Act.LUNGE, 5);
			add(can, Act.CIRCLE, 3);
			add(can, Act.SPIT, 1);
			add(can, Act.WHIRL, phase > 1 ? 4 : 0);
		}
		can.removeIf(x -> x == last && can.stream().anyMatch(y -> y != last));
		return can.get(random.nextInt(can.size()));
	}

	private static void add(List<Act> can, Act a, int weight) {
		for (int i = 0; i < weight; i++) {
			can.add(a);
		}
	}

	/** For the tests, the films and {@code /phsandworm attack}. */
	public void force(Act a) {
		if (act() != Act.DEATH && act() != Act.LEAVE) {
			start(a);
		}
	}

	/** Up from below: a ring (Burst), a whirlpool first (Whirl), or straight up after somebody in the air (Sky). */
	private void burst(ServerLevel server, LivingEntity target) {
		boolean sky = act() == Act.SKY, whirl = act() == Act.WHIRL;
		int lock = whirl ? 1 : 26, go = whirl ? 96 : 48;
		switch (stage) {
			case 0, 1 -> { // 1 = the spot was picked for us
				if (stage == 0 && t <= lock && target != null) {
					spot = target.getBoundingBox().getCenter();
					mark = ground(target.position());
				}
				if (t == 1 && stage == 0 && target == null) {
					dive();
					return;
				}
				swim(mark, 13, 2.2);
				if (whirl) {
					whirl(server);
				}
				double r = whirl ? 4.5 : 4.5 + Math.max(0, lock - t) * 0.12;
				if (t % 2 == 0) {
					ring(server, ParticleTypes.FLAME, mark, r, 22);
					far(server, sand(mark), mark.add(0, 0.2, 0), 24, r * 0.5, 0.1, r * 0.5, 0.15);
					if (sky) { // the warning has to be seen from up there
						ring(server, ParticleTypes.FLAME, spot.add(0, -0.5, 0), 3, 14);
						far(server, ParticleTypes.CLOUD, mark.lerp(spot, random.nextDouble()), 2, 0.4, 0.4, 0.4, 0);
					}
				}
				if (t % 12 == 1) {
					sound(server, sky ? spot : mark, SoundEvents.WARDEN_HEARTBEAT, 4, 0.7f + t * 0.008f);
					AllMightShockwave.shake(server, mark, 0.5f, 12);
				}
				if (t >= go) {
					entityData.set(WHIRL, NO_WHIRL);
					double h = sky ? Mth.clamp(spot.y - mark.y, 8, 45) : 12;
					Vec3 from = position();
					path(new Vec3(mark.x, Math.min(from.y, mark.y - 8), mark.z), new Vec3(sky ? spot.x : mark.x, mark.y + h, sky ? spot.z : mark.z), (int) (11 + h / 3.5), true);
					open(true);
					stage(2);
				}
			}
			case 2 -> {
				double before = getY();
				boolean done = follow();
				if (before < mark.y && getY() >= mark.y) {
					sound(server, mark, SoundEvents.RAVAGER_ROAR, 5, 0.5f);
					AllMightShockwave.shake(server, mark, 1.6f, 16);
					plume(server, mark, 260, 4);
					rocks(server, mark, 16, 4);
					WormHunt.eat(server, mark);
					for (LivingEntity v : victims(mark, 4.6, 4, 7)) {
						if (strike(v, SandwormConfig.attacks().burst)) {
							throwOff(v, v.position().subtract(mark), 0.7, 1.1);
						}
					}
				}
				if (done) {
					if (sky) {
						sound(server, position(), SoundEvents.EVOKER_FANGS_ATTACK, 4, 0.5f);
						for (LivingEntity v : victims(position(), 5, 5, 7)) {
							if (strike(v, SandwormConfig.attacks().sky)) {
								throwOff(v, v.position().subtract(position()), 0.5, -1.4);
							}
						}
					}
					stage(3);
				}
			}
			default -> {
				if (t > (sky ? 30 : 60) || hurtEnough()) {
					dive();
				}
			}
		}
	}

	private void whirl(ServerLevel server) {
		entityData.set(WHIRL, mark.toVector3f());
		for (int i = 0; i < 10; i++) {
			double g = tickCount * 0.16 + i * Math.PI / 5, r = WHIRL_RADIUS * (1 - (t * 0.03 + i * 0.1) % 1);
			Vec3 p = ground(mark.add(Math.cos(g) * r, 0, Math.sin(g) * r));
			far(server, sand(p), p.add(0, 0.2, 0), 8, 0.5, 0.1, 0.5, 0.1);
		}
		if (t % 3 == 0) {
			ring(server, ParticleTypes.CLOUD, mark, WHIRL_RADIUS, 30);
		}
	}

	/** Leaps over the target in a high arc and crashes down on the marked spot; the whole body follows through the air. */
	private void breach(ServerLevel server, LivingEntity target) {
		switch (stage) {
			case 0 -> {
				if (t == 1) {
					spot = target == null ? null : hole(target.position(), 24);
				}
				if (spot == null || target == null) {
					dive();
				} else if (swim(spot, 9, 1.8) || t > 60) {
					mark = ground(target.position());
					if (!deep(mark)) {
						dive();
						return;
					}
					stage(1);
				}
			}
			case 1 -> {
				Vec3 from = mark.subtract(position()).multiply(1, 0, 1).normalize();
				setPos(position().add(from.scale(0.25)).add(0, -0.1, 0));
				warn(server, 6);
				if (t >= 24) {
					Vec3 p = position(), to = mark.add(from.scale(2)).add(0, -11, 0);
					path(new Vec3((p.x + to.x) / 2, Math.max(top(p), mark.y) + 40, (p.z + to.z) / 2), to, 40, false);
					open(true);
					sound(server, ground(p), SoundEvents.RAVAGER_ROAR, 5, 0.6f);
					stage(2);
				}
			}
			default -> {
				warn(server, 6);
				double before = getY();
				boolean done = follow();
				if (t > 12 && before > mark.y && getY() <= mark.y) {
					open(false);
					crash(server, mark, 6, SandwormConfig.attacks().crash);
				}
				if (done) { // head down; the rest of it still pours through the air
					start(Act.LURK);
					last = Act.BREACH;
					gap = SandwormConfig.attacks().rest[Mth.clamp(phase - 1, 0, 2)] + 20;
				}
			}
		}
	}

	private void warn(ServerLevel server, double r) {
		if (t % 2 == 0) {
			ring(server, ParticleTypes.FLAME, mark, r, 26);
		}
	}

	/** Rears up in front of you: then strikes along a marked line and lies there stuck (Lunge), spits (Spit) or roars (Roar). */
	private void rearUp(ServerLevel server, LivingEntity target) {
		Act what = act();
		switch (stage) {
			case 0 -> {
				if (t == 1) {
					spot = target == null ? null : hole(target.position(), what == Act.LUNGE ? 22 : 26);
				}
				if (spot == null || target == null) {
					dive();
				} else if (swim(spot, 10, 1.8) || t > 60) {
					rear(target.position(), 10, 26);
					stage(1);
				}
			}
			case 1 -> {
				if (follow()) {
					open(true);
					sound(server, position(), what == Act.SPIT ? SoundEvents.RAVAGER_STUNNED : SoundEvents.RAVAGER_ROAR, 5, what == Act.ROAR ? 0.45f : 0.6f);
					stage(2);
				}
			}
			case 2 -> {
				if (hurtEnough()) {
					dive();
				} else if (what == Act.ROAR) {
					if (t % 8 == 1) {
						AllMightShockwave.shake(server, position(), 0.9f, 10);
						Vec3 m = position().add(spine.way(0, 0).scale(5));
						far(server, ParticleTypes.CLOUD, m, 30, 1.5, 1.5, 1.5, 0.3);
					}
					if (t > 60) {
						dive();
					}
				} else if (what == Act.SPIT) {
					if (t == 16 || t == 32 || t == 48) {
						spit(server);
					}
					if (t > 70) {
						dive();
					}
				} else {
					if (t <= 20 && target != null) {
						mark = ground(target.position());
					}
					Vec3 from = ground(position());
					if (t % 2 == 0) { // the line it will come down on
						for (double k = 0; k <= 1; k += 0.07) {
							far(server, ParticleTypes.FLAME, ground(from.lerp(mark, k)).add(0, 0.2, 0), 1, 0.3, 0, 0.3, 0);
						}
						warn(server, 5);
					}
					if (t >= 36) {
						Vec3 to = ground(mark).add(0, 1.9, 0), p = position();
						path(new Vec3(Mth.lerp(0.55, p.x, to.x), Math.max(p.y, to.y) + 1, Mth.lerp(0.55, p.z, to.z)), to, 11, false);
						stage(3);
					}
				}
			}
			case 3 -> {
				if (follow()) {
					// the last stretch is flat along the sand, so it comes to rest lying on it with its mouth open
					Vec3 f = mark.subtract(spine.at(8)).multiply(1, 0, 1);
					f = f.lengthSqr() < 0.1 ? new Vec3(1, 0, 0) : f.normalize();
					crash(server, mark, 5, SandwormConfig.attacks().lunge);
					Vec3 p = position();
					path(p.add(f.scale(3)), ground(p.add(f.scale(6))).add(0, 2.1, 0), 9, true);
					tell(server, "stuck", ChatFormatting.YELLOW);
					acted = 0;
					stage(4);
				}
			}
			default -> {
				follow();
				if (t % 10 == 0) {
					far(server, ParticleTypes.CRIT, position().add(0, 3, 0), 10, 2, 0.5, 2, 0.1);
				}
				if (t > 110 || acted >= getMaxHealth() * SandwormConfig.stats().diveAfter * 1.4) {
					dive();
				}
			}
		}
	}

	/** Globs of molten sand at everyone in the fight (four at most), thrown ahead of where they are going. */
	private void spit(ServerLevel server) {
		Vec3 m = position().add(spine.way(0, 0).scale(5));
		int n = 0;
		for (LivingEntity v : server.getEntitiesOfClass(LivingEntity.class, new AABB(position(), position()).inflate(96), this::fair)) {
			if (v instanceof Player || v == getTarget()) {
				if (n++ >= 4) {
					break;
				}
				Vec3 at = v.getBoundingBox().getCenter();
				double speed = 1.25, time = at.distanceTo(m) / speed;
				Vec3 lead = v.getKnownMovement().multiply(1, 0.5, 1).scale(Math.min(time, 20) * 0.7);
				WormSpitEntity g = new WormSpitEntity(MarsWorm.SPIT, server);
				g.setOwner(this);
				g.setPos(m);
				Vec3 d = at.add(lead.length() > 8 ? lead.normalize().scale(8) : lead).subtract(m).normalize();
				g.shoot(d.x, d.y, d.z, (float) speed, 1);
				server.addFreshEntity(g);
			}
		}
		sound(server, m, SoundEvents.LLAMA_SPIT, 4, 0.4f);
		far(server, ParticleTypes.LAVA, m, 12, 1, 1, 1, 0);
	}

	/** Swims a ring round you with its back out of the sand: keep clear of it, and hit the gaps as they pass. */
	private void circle(ServerLevel server, LivingEntity target) {
		switch (stage) {
			case 0 -> {
				if (t == 1) {
					mark = target == null ? null : ground(target.position());
				}
				if (mark == null) {
					dive();
					return;
				}
				double g = Mth.atan2(getZ() - mark.z, getX() - mark.x);
				if (swim(mark.add(Math.cos(g) * 14, 0, Math.sin(g) * 14), 6, 1.6) || t > 60) {
					lap = Mth.atan2(getZ() - mark.z, getX() - mark.x);
					stage(1);
				}
			}
			default -> {
				double speed = 0.6, r = 14 - Math.max(0, t - 60) * 0.03 + (phase == 3 ? -2 : 0);
				lap += speed / r;
				Vec3 p = position(), want = new Vec3(mark.x + Math.cos(lap) * r, 0, mark.z + Math.sin(lap) * r), step = want.subtract(p.x, 0, p.z);
				step = step.length() > speed * 1.6 ? step.normalize().scale(speed * 1.6) : step;
				double y = top(p.add(step)) + 1.2;
				setPos(p.x + step.x, p.y + Mth.clamp((y - p.y) * 0.18, -0.5, 0.5), p.z + step.z);
				if (t % 20 == 0) {
					sound(server, p, SoundEvents.SAND_BREAK, 4, 0.5f);
				}
				if (t > 190 || hurtEnough()) {
					dive();
				}
			}
		}
	}

	// ---------------------------------------------------------------- hitting people

	boolean strike(LivingEntity v, float damage) {
		if (v.getBbHeight() > 5) {
			damage *= SandwormConfig.attacks().giants;
		}
		if (v.getVehicle() instanceof RoverVehicle) {
			damage *= 0.5f; // the cabin takes the worst of it
		}
		if (v instanceof ServerPlayer p) {
			fighters.add(p.getUUID());
			damage = Math.min(damage, p.getMaxHealth() * SandwormConfig.attacks().maxHitFraction);
		}
		return v.hurt(damageSources().mobAttack(this), damage);
	}

	private static void throwOff(LivingEntity v, Vec3 out, double side, double up) {
		Vec3 o = out.multiply(1, 0, 1);
		o = o.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : o.normalize();
		if (v.getVehicle() instanceof RoverVehicle r) {
			r.toss(o.x * side, up * 0.8, o.z * side);
			return;
		}
		v.setDeltaMovement(o.x * side, up, o.z * side);
		v.hurtMarked = true;
	}

	/** The moving body knocks you aside; the resting one just isn't something you can stand in. */
	private void touch() {
		AABB all = null;
		for (SandwormPart p : parts) {
			if (exposed(p.s)) {
				all = all == null ? p.getBoundingBox() : all.minmax(p.getBoundingBox());
			}
		}
		if (all == null) {
			return;
		}
		boolean fast = spine.step() > 0.4;
		for (LivingEntity v : level().getEntitiesOfClass(LivingEntity.class, all.inflate(0.5), this::fair)) {
			Vec3 at = v.getBoundingBox().getCenter();
			double s = spine.nearest(at);
			Vec3 out = at.subtract(spine.at(s));
			if (out.length() > SandwormSpine.radius(s) + v.getBbWidth() * 0.5 || !exposed(s) || touched.getOrDefault(v.getId(), 0) > tickCount) {
				continue;
			}
			if (fast && strike(v, SandwormConfig.attacks().body)) {
				touched.put(v.getId(), tickCount + 20);
				throwOff(v, out, 0.9, 0.45);
			} else if (!fast) {
				touched.put(v.getId(), tickCount + 4);
				throwOff(v, out, 0.35, 0.15);
			}
		}
	}

	private void crash(ServerLevel server, Vec3 at, double radius, float damage) {
		sound(server, at, SoundEvents.GENERIC_EXPLODE.value(), 5, 0.5f);
		sound(server, at, SoundEvents.WARDEN_EMERGE, 4, 0.7f);
		AllMightShockwave.shake(server, at, 1.7f, 18);
		plume(server, at, 260, radius * 0.7);
		rocks(server, at, 18, radius);
		for (LivingEntity v : victims(at, radius, 4, 6)) {
			if (strike(v, damage)) {
				throwOff(v, v.position().subtract(at), 0.9, 0.6);
			}
		}
		waves.add(new Wave(at, radius));
	}

	/** The ring of sand that runs out from a crash: jump it. */
	private void ripple(ServerLevel server) {
		for (var it = waves.iterator(); it.hasNext();) {
			Wave w = it.next();
			w.radius += 0.85;
			if (w.radius > SandwormConfig.attacks().shockwaveRadius || act() == Act.DEATH) {
				it.remove();
				continue;
			}
			int n = (int) (w.radius * 3);
			for (int i = 0; i < n; i++) {
				double g = Math.PI * 2 * i / n;
				Vec3 p = ground(w.centre.add(Math.cos(g) * w.radius, 0, Math.sin(g) * w.radius));
				far(server, sand(p), p.add(0, 0.4, 0), 3, 0.2, 0.35, 0.2, 0.2);
			}
			for (LivingEntity v : victims(w.centre, w.radius + 2, 8, 8)) {
				double d = v.position().subtract(w.centre).horizontalDistance();
				if (v.getY() - top(v.position()) < 1 && d > w.radius - 1.6 && d < w.radius + 0.7 && !w.hit.contains(v.getId()) && strike(v, SandwormConfig.attacks().shockwave)) {
					w.hit.add(v.getId());
					throwOff(v, v.position().subtract(w.centre), 0.7, 0.4);
				}
			}
		}
	}

	// ---------------------------------------------------------------- being hit

	private void fit(ServerLevel server) {
		setBoundingBox(makeBoundingBox());
		double len = SandwormSpine.LENGTH / (PARTS - 1);
		for (int i = 0; i < PARTS; i++) {
			AABB want = i == 0 ? jaws() : spine.box((i - 1) * len, i * len);
			if (i == parts.size() || parts.get(i).isRemoved() || !parts.get(i).isAlive()) {
				SandwormPart p = new SandwormPart(this, want);
				p.invulnerableTime = invulnerableTime;
				if (i == parts.size()) {
					parts.add(p);
				} else {
					parts.set(i, p).discard();
				}
				server.addFreshEntity(p);
			} else {
				parts.get(i).fit(want);
			}
			parts.get(i).s = i == 0 ? -2 : (i - 0.5) * len;
		}
	}

	private AABB jaws() {
		Vec3 w = spine.way(0, 0), p = position().add(w.scale(open() ? 2 : 2.6));
		return new AABB(p, p).inflate(open() ? 3.6 : 2.9);
	}

	boolean owns(SandwormPart part) {
		return parts.contains(part);
	}

	/** For the tests: hold this shape, hit-boxes and all. */
	public void hold(ServerLevel server, boolean open) {
		open(open);
		setPos(spine.at(0));
		fit(server);
	}

	/** Inside the neck: the parts are what people hit. */
	@Override
	protected AABB makeBoundingBox() {
		return new AABB(position(), position()).inflate(1);
	}

	boolean hurtPart(SandwormPart part, DamageSource source, float amount) {
		return hit(part, part.s, source, amount);
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		return source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) ? super.hurt(source, amount) : hit(this, 0, source, amount);
	}

	/** One attack reaching several boxes in a tick is one hit (as for the Eclipse Toad). */
	private boolean again(Entity box, DamageSource source) {
		if (blowTick != level().getGameTime()) {
			blowTick = level().getGameTime();
			blows.clear();
		}
		Map<Entity, Integer> seen = blows.computeIfAbsent(new Blow(source.getEntity(), source.getDirectEntity(), source.typeHolder()), k -> new HashMap<>());
		int most = seen.values().stream().mapToInt(i -> i).max().orElse(0);
		return seen.merge(box, 1, Integer::sum) <= most;
	}

	/**
	 * How much of a hit on this box gets through: 0 = armour (or thin air beside the body). Swings and beams go where the attacker looks,
	 * projectiles where they fly; blasts, shockwaves and the like reach the gaps at a fraction.
	 */
	public float through(Entity box, DamageSource source) {
		SandwormConfig.Stats s = SandwormConfig.stats();
		Entity by = source.getEntity(), direct = source.getDirectEntity();
		Zone z;
		if (source.is(DamageTypeTags.IS_EXPLOSION)) {
			return s.blast;
		} else if (direct instanceof Projectile p) {
			Vec3 v = p.getDeltaMovement();
			v = v.lengthSqr() < 1e-4 ? p.getLookAngle() : v;
			z = spine.ray(p.position().subtract(v.normalize().scale(4)), v, 14, open());
			return z == Zone.MOUTH ? s.mouth : z == Zone.SOFT ? 1 : z == Zone.MISS ? s.blast : 0;
		} else if (by instanceof Player p) {
			Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
			z = spine.ray(eye, look, 128, open());
			boolean aimed = box.getBoundingBox().inflate(0.3).contains(eye) || box.getBoundingBox().inflate(0.3).clip(eye, eye.add(look.scale(128))).isPresent();
			return z == Zone.MOUTH ? s.mouth : z == Zone.SOFT ? 1 : z == Zone.ARMOUR ? 0 : aimed ? 0 : s.blast;
		}
		return s.blast;
	}

	private boolean hit(Entity box, double at, DamageSource source, float amount) {
		Act act = act();
		if (!(level() instanceof ServerLevel server) || act == Act.DEATH || act == Act.LEAVE || source.getEntity() == this || source.getEntity() == null && source.getDirectEntity() == null || !exposed(at)) {
			return false;
		}
		float through = through(box, source);
		if (through <= 0) {
			deflect(server, box, source);
			return false;
		}
		boolean again = again(box, source);
		int keep = invulnerableTime;
		if (again) {
			if (source.is(DamageTypeTags.BYPASSES_COOLDOWN)) {
				return false;
			}
			for (SandwormPart p : parts) {
				keep = Math.max(keep, p.invulnerableTime);
			}
			invulnerableTime = 20;
		} else {
			for (SandwormPart p : parts) {
				if (p.invulnerableTime < invulnerableTime - 2) {
					invulnerableTime = p.invulnerableTime;
				}
			}
		}
		if (source.getEntity() instanceof LivingEntity l && !fair(l)) {
			through *= SandwormConfig.stats().outside;
		}
		boolean done = super.hurt(source, amount * through);
		if (again) {
			invulnerableTime = keep;
		}
		for (SandwormPart p : parts) {
			p.invulnerableTime = invulnerableTime;
		}
		return done;
	}

	/** Off the armour: sparks, a clang, and now and then a word about where to aim. */
	private void deflect(ServerLevel server, Entity box, DamageSource source) {
		if (clang > tickCount) {
			return;
		}
		clang = tickCount + 5;
		Vec3 at = source.getDirectEntity() instanceof Projectile p ? p.position() : box.getBoundingBox().getCenter();
		if (source.getEntity() instanceof Player p) {
			at = box.getBoundingBox().clip(p.getEyePosition(), p.getEyePosition().add(p.getLookAngle().scale(128))).orElse(at);
			if (hinted.getOrDefault(p.getUUID(), 0) <= tickCount) {
				hinted.put(p.getUUID(), tickCount + 200);
				p.displayClientMessage(Component.translatable("entity.projecthero.sandworm.armour").withStyle(ChatFormatting.YELLOW), true);
			}
		}
		server.playSound(null, at.x, at.y, at.z, SoundEvents.SHIELD_BLOCK, SoundSource.HOSTILE, 1.5f, 0.6f);
		far(server, ParticleTypes.CRIT, at, 14, 0.3, 0.3, 0.3, 0.4);
	}

	@Override
	protected void actuallyHurt(DamageSource source, float amount) {
		float before = getHealth();
		super.actuallyHurt(source, amount);
		if (level().isClientSide) {
			return;
		}
		if (!source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && phase < 3) {
			float floor = (float) (getMaxHealth() * (phase == 1 ? SandwormConfig.stats().phase2At : SandwormConfig.stats().phase3At));
			if (getHealth() < floor) {
				setHealth(floor); // every phase gets played
			}
		}
		threat.record(source, amount);
		acted += before - getHealth();
		if (source.getEntity() instanceof ServerPlayer p) {
			fighters.add(p.getUUID());
		}
	}

	public static int phaseFor(float fraction) {
		return fraction <= (float) SandwormConfig.stats().phase3At + 1e-4f ? 3 : fraction <= (float) SandwormConfig.stats().phase2At + 1e-4f ? 2 : 1;
	}

	/** More fighters, more health; it never shrinks again during the fight. */
	private void grow(ServerLevel server) {
		int n = 0;
		for (ServerPlayer p : server.players()) {
			n += fair(p) ? 1 : 0;
		}
		crowd = Math.max(crowd, Math.min(8, n));
		double want = SandwormConfig.stats().health * (1 + SandwormConfig.stats().healthPerPlayer * (crowd - 1));
		var max = getAttribute(Attributes.MAX_HEALTH);
		if (max != null && want > max.getBaseValue() + 0.5) {
			float f = getHealth() / getMaxHealth();
			max.setBaseValue(want);
			setHealth(getMaxHealth() * f);
		}
	}

	// ---------------------------------------------------------------- what people see and hear

	private void tell(ServerLevel server, String key, ChatFormatting colour) {
		for (ServerPlayer p : server.players()) {
			if (fair(p)) {
				p.displayClientMessage(Component.translatable("entity.projecthero.sandworm." + key).withStyle(colour), true);
			}
		}
	}

	private void bar(ServerLevel server) {
		if (bossBar == null) {
			bossBar = new EventBossBar(getUUID(), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10, false);
		}
		bossBar.update(server, home, SandwormConfig.stats().arenaRadius + 16, getType().getDescription().copy().withStyle(ChatFormatting.GOLD), getHealth() / getMaxHealth());
	}

	private static void sound(ServerLevel server, Vec3 at, SoundEvent s, float volume, float pitch) {
		server.playSound(null, at.x, at.y, at.z, s, SoundSource.HOSTILE, volume, pitch);
	}

	private static void far(ServerLevel server, ParticleOptions p, Vec3 at, int n, double dx, double dy, double dz, double speed) {
		for (ServerPlayer who : server.players()) {
			if (who.distanceToSqr(at) < 128 * 128) {
				server.sendParticles(who, p, true, at.x, at.y, at.z, n, dx, dy, dz, speed);
			}
		}
	}

	private BlockState block(Vec3 at) {
		BlockState s = level().getBlockState(BlockPos.containing(at.x, top(at) - 0.5, at.z));
		return s.isAir() || s.hasBlockEntity() ? SpaceBlocks.CRIMSON_SAND.defaultBlockState() : s;
	}

	private BlockParticleOption sand(Vec3 at) {
		return new BlockParticleOption(ParticleTypes.BLOCK, block(at));
	}

	private void plume(ServerLevel server, Vec3 at, int n, double spread) {
		far(server, sand(at), at.add(0, 0.4, 0), n, spread, 0.6, spread, 0.4);
		far(server, new BlockParticleOption(ParticleTypes.DUST_PILLAR, block(at)), at.add(0, 0.2, 0), n / 2, spread, 0.2, spread, 0.6);
		far(server, ParticleTypes.POOF, at.add(0, 0.6, 0), n / 6, spread, 0.4, spread, 0.08);
	}

	private void ring(ServerLevel server, ParticleOptions p, Vec3 at, double radius, int n) {
		double off = tickCount * 0.05;
		for (int i = 0; i < n; i++) {
			double g = off + Math.PI * 2 * i / n;
			Vec3 q = at.add(Math.cos(g) * radius, 0, Math.sin(g) * radius), on = Math.abs(top(q) - at.y) < 6 ? ground(q) : q;
			far(server, p, on.add(0, 0.25, 0), 1, 0, 0, 0, 0);
		}
	}

	/** Sand runs off the body where it leaves the ground. */
	private void sift(ServerLevel server) {
		if (tickCount % 3 != 0) {
			return;
		}
		boolean moving = spine.step() > 0.1;
		for (double s = 0; s < SandwormSpine.LENGTH; s += 2) {
			Vec3 p = spine.at(s);
			double d = p.y - top(p);
			if (Math.abs(d) < 3) {
				far(server, sand(p), ground(p).add(0, 0.2, 0), moving ? 10 : 2, 2, 0.3, 2, 0.1);
			} else if (d > 3 && moving && random.nextInt(3) == 0) {
				far(server, new BlockParticleOption(ParticleTypes.FALLING_DUST, block(p)), p.add(0, -2, 0), 3, 1.5, 0.5, 1.5, 0);
			}
		}
	}

	/** Lumps of sand thrown up: falling blocks that never land as blocks or drop anything. */
	private void rocks(ServerLevel server, Vec3 at, int n, double radius) {
		for (int i = 0; i < n; i++) {
			FallingBlockEntity rock = EntityType.FALLING_BLOCK.create(server);
			if (rock == null) {
				return;
			}
			double g = random.nextDouble() * Math.PI * 2, r = radius * (0.4 + random.nextDouble() * 0.6), out = 0.12 + random.nextDouble() * 0.25;
			Vec3 p = ground(at.add(Math.cos(g) * r, 0, Math.sin(g) * r));
			CompoundTag tag = new CompoundTag();
			tag.put("BlockState", NbtUtils.writeBlockState(block(p)));
			tag.putInt("Time", 1);
			tag.putBoolean("DropItem", false);
			tag.putBoolean("CancelDrop", true);
			rock.load(tag);
			rock.setUUID(UUID.randomUUID());
			rock.moveTo(p.x, p.y + 0.3, p.z);
			rock.setStartPos(BlockPos.containing(p));
			rock.setDeltaMovement(Math.cos(g) * out, 0.25 + random.nextDouble() * 0.35, Math.sin(g) * out);
			server.addFreshEntity(rock);
		}
	}

	// ---------------------------------------------------------------- the end

	private void over(ServerLevel server) {
		waves.clear();
		if (bossBar != null) {
			bossBar.clear(server);
		}
		// v0.18.5: the quiet spell is per player: its fighters and whoever is still on the dunes nearby
		Set<UUID> who = new HashSet<>(fighters);
		for (ServerPlayer p : server.players()) {
			if (p.distanceToSqr(this) <= 200 * 200) {
				who.add(p.getUUID());
			}
		}
		WormHunt.ended(server, who);
	}

	@Override
	public void die(DamageSource source) {
		if (act() == Act.DEATH || !(level() instanceof ServerLevel server)) {
			return;
		}
		over(server);
		start(Act.DEATH);
		sound(server, position(), SoundEvents.RAVAGER_DEATH, 6, 0.4f);
		WormData.get(server.getServer()).owe(fighters, server.getServer().overworld().getGameTime() + 150);
	}

	/** Rears up one last time, falls along the sand, lies there, sinks. */
	private void death(ServerLevel server) {
		switch (stage) {
			case 0 -> {
				Vec3 f = spine.way(0, 0).multiply(1, 0, 1);
				f = f.lengthSqr() < 0.03 ? new Vec3(1, 0, 0) : f.normalize();
				Vec3 p = position(), g = ground(p);
				mark = f;
				path(new Vec3(p.x, Math.max(p.y, g.y) + 14, p.z), new Vec3(p.x + f.x * 6, g.y + 15, p.z + f.z * 6), 34, true);
				open(true);
				stage(1);
			}
			case 1 -> {
				follow();
				if (t % 12 == 0) {
					sound(server, position(), SoundEvents.RAVAGER_HURT, 5, 0.4f);
					AllMightShockwave.shake(server, position(), 0.7f, 12);
					far(server, ParticleTypes.LAVA, position(), 20, 2, 2, 2, 0);
				}
				if (t > 70) {
					Vec3 p = position();
					path(p.add(mark.scale(11)).add(0, 1, 0), ground(p.add(mark.scale(17))).add(0, 2, 0), 22, false);
					stage(2);
				}
			}
			case 2 -> {
				if (follow()) {
					Vec3 p = position();
					sound(server, p, SoundEvents.GENERIC_EXPLODE.value(), 6, 0.5f);
					AllMightShockwave.shake(server, p, 1.8f, 24);
					plume(server, ground(p), 300, 5);
					rocks(server, p, 16, 5);
					path(p.add(mark.scale(6)), ground(p.add(mark.scale(12))).add(0, 2, 0), 20, true);
					stage(3);
				}
			}
			default -> {
				follow();
				if (t == 40) {
					open(false);
				}
				if (t > 70) {
					entityData.set(SUNK, (t - 70) * 0.11f);
					if (t % 4 == 0) {
						for (double s = 0; s < SandwormSpine.LENGTH; s += 3) {
							if (exposed(s)) {
								far(server, sand(spine.at(s)), ground(spine.at(s)).add(0, 0.2, 0), 10, 2.4, 0.2, 2.4, 0.1);
							}
						}
					}
				}
				if (t > 250) {
					remove(RemovalReason.KILLED);
				}
			}
		}
	}

	@Override
	protected void tickDeath() {
	}

	@Override
	public void remove(RemovalReason reason) {
		if (level() instanceof ServerLevel server && !isRemoved()) {
			if (bossBar != null) {
				bossBar.clear(server);
			}
			List<SandwormPart> old = List.copyOf(parts);
			parts.clear();
			old.forEach(Entity::discard);
		}
		super.remove(reason);
	}

	// ---------------------------------------------------------------- vanilla knobs

	@Override
	public void startSeenByPlayer(ServerPlayer p) {
		super.startSeenByPlayer(p);
		newcomers.add(p);
	}

	@Override
	protected void registerGoals() {
	}

	@Override
	public boolean removeWhenFarAway(double d) {
		return false;
	}

	@Override
	protected boolean shouldDespawnInPeaceful() {
		return false;
	}

	@Override
	public boolean shouldBeSaved() {
		return false;
	}

	@Override
	public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
		return false;
	}

	@Override
	public boolean isInWall() {
		return false;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	protected void doPush(Entity e) {
	}

	@Override
	protected void pushEntities() {
	}

	@Override
	public boolean canBeLeashed() {
		return false;
	}

	@Override
	public boolean doHurtTarget(Entity target) {
		return false;
	}

	@Override
	protected boolean canRide(Entity vehicle) {
		return false;
	}

	@Override
	public boolean addEffect(MobEffectInstance effect, Entity source) {
		return false;
	}

	@Override
	public void travel(Vec3 input) {
		setDeltaMovement(Vec3.ZERO);
	}

	@Override
	public boolean isPickable() {
		return false;
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return null;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.RAVAGER_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return null;
	}

	@Override
	protected float getSoundVolume() {
		return 2.5f;
	}

	@Override
	public float getVoicePitch() {
		return 0.5f;
	}

	@Override
	public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) {
		super.lerpTo(x, y, z, yRot, xRot, 1);
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double d) {
		return d < 220 * 220;
	}
}
