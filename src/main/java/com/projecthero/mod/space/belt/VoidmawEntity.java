package com.projecthero.mod.space.belt;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.projecthero.mod.entity.BigHitboxes;
import com.projecthero.mod.event.EventBossBar;
import com.projecthero.mod.event.boss.BossTargets;
import com.projecthero.mod.event.boss.BossThreat;
import com.projecthero.mod.space.SpaceBlocks;
import com.projecthero.mod.space.SpaceBodies;
import com.projecthero.mod.space.SpaceDimensions;
import com.projecthero.mod.space.mars.worm.SandwormSpine;
import com.projecthero.mod.space.worldgen.SpaceRocks;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import org.joml.Vector3f;

/**
 * v0.18.2: <b>THE VOIDMAW</b>, the asteroid belt's mini boss: a crystal-plated space worm 44 blocks long that swims through the belt in zero
 * gravity (docs/SPACE_REFERENCE.md). Never saved.
 *
 * <p>Its body follows the exact path of its head ({@link SandwormSpine}, shared with the Mars Sandworm); nine {@link VoidmawPart} boxes
 * ride along it so every part can be hit. While it roams it tunnels straight through asteroids, carving the rock (only asteroid materials,
 * only inside the belt, never inside a structure, never with mobGriefing off). Once it has a target (the shared {@link BossThreat} table) it
 * circles and picks an attack:
 * <ul>
 * <li><b>Lunge</b>: rears back with its maw open, then darts at you. {@link #LUNGE_DAMAGE}.</li>
 * <li><b>Coil</b>: grabs you and wraps its body round you for {@link #COIL_TICKS} ticks, squeezing. Break free by dealing it
 * {@link #BREAK_FREE_DAMAGE} damage (you or your friends; it is then stunned with its maw open) or by dashing out.</li>
 * <li><b>Debris Spit</b>: volleys of asteroid chunks ({@link VoidmawDebrisEntity}).</li>
 * <li><b>Burrow Ambush</b>: dives into an asteroid near you, rumbles, and bursts out of it at you. {@link #BURST_DAMAGE}.</li>
 * </ul>
 * Its open maw takes half again as much damage. Below 40% health it is faster and spits more.
 */
public class VoidmawEntity extends Monster implements BigHitboxes.Big {
	private static final EntityDataAccessor<Integer> ACT = SynchedEntityData.defineId(VoidmawEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> OPEN = SynchedEntityData.defineId(VoidmawEntity.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Integer> CAPTIVE = SynchedEntityData.defineId(VoidmawEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Vector3f> HOLD = SynchedEntityData.defineId(VoidmawEntity.class, EntityDataSerializers.VECTOR3);

	/** Jaw hinge to tail tip; the head's radius. */
	public static final double LENGTH = 44, HEAD_R = 2.6;
	public static final int PARTS = 9;
	public static final float HEALTH = 650, ARMOR = 8;
	public static final float LUNGE_DAMAGE = 14, BURST_DAMAGE = 16, GRAB_DAMAGE = 4, SQUEEZE_DAMAGE = 3, SPIT_DAMAGE = 7, TOUCH_DAMAGE = 4;
	public static final int COIL_TICKS = 50, SQUEEZE_EVERY = 10, STUN_TICKS = 40;
	/** Damage it must take while it holds someone before it lets go. */
	public static final float BREAK_FREE_DAMAGE = 30;
	/** A captive who gets this far from the hold point (or moves faster than {@link #DASH_SPEED} in one tick) has dashed out. */
	public static final double ESCAPE_DISTANCE = 3.5, DASH_SPEED = 1.2;
	public static final double DETECT = 64, RANGE = 96, BAR_RADIUS = 96;
	public static final float MAW_MULTIPLIER = 1.5f, ENRAGED_BELOW = 0.4f;
	public static final int EXPERIENCE = 120, DEATH_TICKS = 70;

	public enum Act {
		ROAM, HUNT, LUNGE, COIL, SPIT, BURROW, STUNNED, DEATH
	}

	public static final List<Act> ATTACKS = List.of(Act.LUNGE, Act.COIL, Act.SPIT, Act.BURROW);

	public final SandwormSpine spine = new SandwormSpine();
	/** Client: how far the maw is open, 0 to 1. */
	public float jaw, jawO;

	private final BossThreat threat = new BossThreat(this).range(RANGE).filter(this::fair).holdWhile(() -> act() == Act.COIL || act() == Act.LUNGE || act() == Act.BURROW);
	private final List<VoidmawPart> parts = new ArrayList<>();
	private final List<ServerPlayer> newcomers = new ArrayList<>();
	private final Set<UUID> fighters = new HashSet<>();
	private EventBossBar bossBar;
	private Vec3 home, vel = new Vec3(0, 0, 0.3), goal, after, burrowAt, lastCaptivePos;
	private LivingEntity captive;
	private Act forced, lastAttack = Act.ROAM;
	private int t, stage, gap = 40, lonely, swallowed;
	private float coilTaken;
	private boolean bit, wasInside;
	private double orbit;

	public VoidmawEntity(EntityType<? extends VoidmawEntity> type, Level level) {
		super(type, level);
		noPhysics = true;
		setNoGravity(true);
		noCulling = true;
		xpReward = 0;
		orbit = level.random.nextDouble() * Math.PI * 2;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, HEALTH).add(Attributes.ARMOR, ARMOR).add(Attributes.KNOCKBACK_RESISTANCE, 1)
				.add(Attributes.FOLLOW_RANGE, RANGE);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder d) {
		super.defineSynchedData(d);
		d.define(ACT, Act.ROAM.ordinal());
		d.define(OPEN, false);
		d.define(CAPTIVE, -1);
		d.define(HOLD, new Vector3f());
	}

	/** How thick the body is {@code s} blocks behind the jaw hinge. */
	public static double radius(double s) {
		if (s < 3) {
			return HEAD_R;
		}
		double f = Mth.clamp(s / LENGTH, 0, 1);
		return 2.35 * (1 - 0.72 * Math.pow(f, 1.4));
	}

	public Act act() {
		return Act.values()[Mth.clamp(entityData.get(ACT), 0, Act.values().length - 1)];
	}

	public boolean open() {
		return entityData.get(OPEN);
	}

	public int captiveId() {
		return entityData.get(CAPTIVE);
	}

	public LivingEntity captive() {
		return captive;
	}

	public BossThreat threat() {
		return threat;
	}

	public List<VoidmawPart> parts() {
		return List.copyOf(parts);
	}

	public boolean enraged() {
		return getHealth() < getMaxHealth() * ENRAGED_BELOW;
	}

	/** Before it is added to the world: where it is, and the way it faces. */
	public void begin(Vec3 at, Vec3 lookAt) {
		setPos(at);
		home = at;
		Vec3 way = lookAt.subtract(at);
		vel = way.lengthSqr() < 1e-4 ? new Vec3(0, 0, 0.3) : way.normalize().scale(0.3);
		spine.reset(at, vel.scale(-1));
	}

	/** {@code /phvoidmaw attack}: this attack next. */
	public void force(Act a) {
		forced = a;
		gap = Math.min(gap, 5);
	}

	private void start(Act next) {
		entityData.set(ACT, next.ordinal());
		entityData.set(OPEN, false);
		t = 0;
		stage = 0;
		bit = false;
	}

	private void open(boolean o) {
		if (open() != o) {
			entityData.set(OPEN, o);
		}
	}

	// ---------------------------------------------------------------- who it fights

	/** Somebody it may fight: alive, a fair target for a boss, in this world and within range. */
	public boolean fair(LivingEntity e) {
		return e != null && e.level() == level() && BossTargets.isVictim(this, e) && e.distanceToSqr(this) < RANGE * RANGE;
	}

	private LivingEntity acquire(ServerLevel server) {
		threat.tick();
		LivingEntity e = getTarget();
		if (e != null && !fair(e)) {
			setTarget(e = null);
		}
		if (e == null) {
			double best = DETECT * DETECT;
			for (ServerPlayer p : server.players()) {
				double d = p.distanceToSqr(this);
				if (d < best && fair(p)) {
					best = d;
					e = p;
				}
			}
			if (e != null) {
				setTarget(e);
			}
		}
		return e;
	}

	private static Vec3 middle(LivingEntity e) {
		return e.position().add(0, e.getBbHeight() * 0.5, 0);
	}

	// ---------------------------------------------------------------- moving

	/** The front of the maw. */
	public Vec3 maw() {
		return position().add(heading().scale(2.4));
	}

	private Vec3 heading() {
		return vel.lengthSqr() < 1e-6 ? spine.empty() ? new Vec3(0, 0, 1) : spine.way(0, 0) : vel.normalize();
	}

	/** Swims toward {@code to}: never faster than {@code speed}, turning by {@code turn} of the difference each tick, with a slow sway. */
	private void steer(Vec3 to, double speed, double turn) {
		if (enraged()) {
			speed *= 1.15;
		}
		Vec3 d = to.subtract(position());
		double dist = d.length();
		Vec3 want = dist < 1e-3 ? vel : d.scale(Math.min(speed, dist) / dist);
		vel = vel.add(want.subtract(vel).scale(turn));
		Vec3 w = heading(), side = w.cross(new Vec3(0, 1, 0));
		side = side.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : side.normalize();
		move(vel.add(side.scale(Math.sin(tickCount * 0.15) * 0.08 * vel.length())));
	}

	private void move(Vec3 by) {
		setPos(position().add(by));
		if (by.lengthSqr() > 1e-5) {
			setYRot((float) (Mth.atan2(by.z, by.x) * Mth.RAD_TO_DEG) - 90);
			setXRot((float) (-Mth.atan2(by.y, by.horizontalDistance()) * Mth.RAD_TO_DEG));
			yHeadRot = yBodyRot = getYRot();
		}
	}

	// ---------------------------------------------------------------- tick

	@Override
	public void tick() {
		super.tick();
		setDeltaMovement(Vec3.ZERO);
		if (level().isClientSide) {
			spine.push(position());
			jawO = jaw;
			float want = open() ? 0.85f + 0.15f * Mth.sin(tickCount * 0.5f) : 0.08f;
			jaw += (want - jaw) * 0.3f;
			int cap = captiveId();
			if (cap >= 0) {
				Vec3 hold = new Vec3(entityData.get(HOLD));
				for (Player p : level().players()) {
					if (p.getId() == cap && p.isLocalPlayer()) { // held fast: the client keeps you at the hold point, a dash still beats it
						p.setDeltaMovement(hold.subtract(p.position()).scale(0.4));
					}
				}
			}
		}
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (!(level() instanceof ServerLevel server) || isRemoved() || isNoAi()) {
			return;
		}
		if (home == null) { // /summon or the egg
			begin(position(), position().add(0, 0, 10));
		}
		t++;
		LivingEntity target = act() == Act.DEATH ? null : acquire(server);
		switch (act()) {
			case ROAM -> roam(server, target);
			case HUNT -> hunt(server, target);
			case LUNGE -> lunge(server, target);
			case COIL -> coil(server);
			case SPIT -> spit(server, target);
			case BURROW -> burrow(server, target);
			case STUNNED -> {
				open(true);
				vel = vel.scale(0.9);
				move(vel);
				if (t % 4 == 0) {
					server.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 1, getZ(), 10, 1.5, 1.5, 1.5, 0.05);
				}
				if (t > STUN_TICKS) {
					back();
				}
			}
			case DEATH -> death(server);
		}
		if (isRemoved()) {
			return;
		}
		spine.push(position());
		fit(server);
		newcomers.removeIf(p -> {
			if (ServerPlayNetworking.canSend(p, BeltWorm.Path.TYPE)) {
				ServerPlayNetworking.send(p, new BeltWorm.Path(getId(), spine.path().stream().map(Vec3::toVector3f).toList()));
			}
			return true;
		});
		if (act() != Act.DEATH) {
			carve(server);
			if (tickCount % 10 == 0) {
				touch(server);
			}
			bar(server);
			lonely = server.getNearestPlayer(this, 160) == null ? lonely + 1 : 0;
			if (lonely > 1200) {
				discard();
			}
		}
	}

	private void back() {
		start(Act.HUNT);
		gap = (enraged() ? 35 : 55) + random.nextInt(30);
	}

	private void roam(ServerLevel server, LivingEntity target) {
		if (target != null) {
			start(Act.HUNT);
			gap = 30;
			sound(server, SoundEvents.WARDEN_ROAR, 4, 0.6f);
			return;
		}
		if (goal == null || position().distanceToSqr(goal) < 16 || t > 600) {
			goal = after != null ? after : waypoint(server);
			after = null;
			t = 0;
		}
		steer(goal, 0.45, 0.06);
	}

	/** Where to roam next: through a nearby asteroid (and out its far side), or just somewhere in the dark near home. */
	private Vec3 waypoint(ServerLevel server) {
		SpaceRocks rocks = BeltWorm.rocks(server);
		Vec3 p = position();
		if (rocks != null) {
			List<SpaceRocks.Asteroid> near = new ArrayList<>();
			rocks.asteroidsNear((int) p.x - 100, (int) p.x + 100, (int) p.z - 100, (int) p.z + 100, a -> {
				double d = Math.sqrt(sq(a.x() - p.x) + sq(a.y() - p.y) + sq(a.z() - p.z));
				if (a.r() >= 6 && d > 30 && d < 110 && Math.abs(a.y() - p.y) < 70 && home.distanceToSqr(a.x(), a.y(), a.z()) < 250 * 250) {
					near.add(a);
				}
			});
			if (!near.isEmpty()) {
				SpaceRocks.Asteroid a = near.get(random.nextInt(near.size()));
				Vec3 c = new Vec3(a.x(), a.y(), a.z());
				after = c.add(c.subtract(p).normalize().scale(a.r() + 14));
				return c;
			}
		}
		Vec3 d = new Vec3(random.nextGaussian(), random.nextGaussian() * 0.4, random.nextGaussian());
		Vec3 to = p.add(d.normalize().scale(30 + random.nextDouble() * 30));
		if (to.distanceToSqr(home) > 120 * 120 || rocks != null && !SpaceBodies.inBelt(to.x, to.y, to.z)) {
			to = home.add(d.normalize().scale(20));
		}
		return to;
	}

	private static double sq(double v) {
		return v * v;
	}

	private void hunt(ServerLevel server, LivingEntity target) {
		if (target == null) {
			start(Act.ROAM);
			goal = null;
			return;
		}
		orbit += 0.03;
		Vec3 c = middle(target), g = c.add(Math.cos(orbit) * 22, Math.sin(orbit * 0.7) * 8, Math.sin(orbit) * 22);
		steer(g, 0.65, 0.08);
		if (--gap <= 0) {
			Act next = choose(target);
			lastAttack = next;
			start(next);
			if (next == Act.BURROW) {
				burrowAt = burrowSpot(server, target);
			}
		}
	}

	private Act choose(LivingEntity target) {
		if (forced != null) {
			Act a = forced;
			forced = null;
			return a;
		}
		double d = distanceTo(target);
		double[] w = { 3, 2, d > 12 ? 2.2 : 0.6, 1.6 };
		double sum = 0;
		for (int i = 0; i < w.length; i++) {
			if (ATTACKS.get(i) == lastAttack) {
				w[i] *= 0.25;
			}
			sum += w[i];
		}
		double r = random.nextDouble() * sum;
		for (int i = 0; i < w.length; i++) {
			r -= w[i];
			if (r <= 0) {
				return ATTACKS.get(i);
			}
		}
		return Act.LUNGE;
	}

	// ---------------------------------------------------------------- attacks

	private void lunge(ServerLevel server, LivingEntity target) {
		if (target == null) {
			back();
			return;
		}
		Vec3 c = middle(target);
		if (t <= 16) { // rears back, maw open
			open(true);
			Vec3 away = position().subtract(c);
			steer(position().add(away.lengthSqr() < 1e-4 ? new Vec3(0, 1, 0) : away.normalize().scale(6)), 0.2, 0.2);
			if (t == 1) {
				sound(server, SoundEvents.RAVAGER_ROAR, 4, 0.5f);
			}
			return;
		}
		steer(c.add(target.getDeltaMovement().scale(6)), 1.5, 0.35);
		if (!bit && maw().distanceToSqr(c) < 3.4 * 3.4) {
			bit = true;
			hit(target, LUNGE_DAMAGE, heading().scale(1.4));
			sound(server, SoundEvents.EVOKER_FANGS_ATTACK, 3, 0.5f);
		}
		if (t > 46 || bit && t > 22) {
			back();
		}
	}

	private void coil(ServerLevel server) {
		if (stage == 0) {
			LivingEntity target = getTarget();
			if (target == null || t > 80) {
				back();
				return;
			}
			open(true);
			Vec3 c = middle(target);
			steer(c, 0.95, 0.25);
			if (maw().distanceToSqr(c) < 4.5 * 4.5) {
				grab(target);
			}
			return;
		}
		LivingEntity v = captive;
		Vec3 hold = new Vec3(entityData.get(HOLD));
		if (v == null || !v.isAlive() || v.isRemoved() || v.level() != level() || !BossTargets.isVictim(this, v)) {
			release(false);
			back();
			return;
		}
		// the head circles the captive, so the body winds round them
		double a = t * 0.38, rad = 3.4;
		Vec3 centre = hold.add(0, v.getBbHeight() * 0.5, 0);
		Vec3 to = centre.add(Math.cos(a) * rad, Math.sin(t * 0.2) * 1.4, Math.sin(a) * rad);
		vel = to.subtract(position());
		if (vel.lengthSqr() > 4) {
			vel = vel.normalize().scale(2);
		}
		move(vel);
		Vec3 now = v.position();
		double moved = lastCaptivePos == null ? 0 : now.distanceTo(lastCaptivePos);
		lastCaptivePos = now;
		if (coilTaken >= BREAK_FREE_DAMAGE) {
			release(true);
			if (v instanceof ServerPlayer p) {
				p.displayClientMessage(Component.translatable("entity.projecthero.voidmaw.broke_free").withStyle(ChatFormatting.AQUA), true);
			}
			sound(server, SoundEvents.AMETHYST_CLUSTER_BREAK, 3, 0.6f);
			start(Act.STUNNED);
			return;
		}
		if (now.distanceTo(hold) > ESCAPE_DISTANCE || moved > DASH_SPEED && t > 2) {
			release(true);
			if (v instanceof ServerPlayer p) {
				p.displayClientMessage(Component.translatable("entity.projecthero.voidmaw.escaped").withStyle(ChatFormatting.AQUA), true);
			}
			back();
			return;
		}
		if (!(v instanceof Player)) {
			v.teleportTo(hold.x, hold.y, hold.z);
		} else if (now.distanceTo(hold) > 1.6) {
			v.teleportTo(hold.x, hold.y, hold.z);
			lastCaptivePos = hold;
		}
		v.setDeltaMovement(Vec3.ZERO);
		v.hurtMarked = true;
		if (t % SQUEEZE_EVERY == 0) {
			v.invulnerableTime = 0;
			v.hurt(damageSources().mobAttack(this), SQUEEZE_DAMAGE);
			server.sendParticles(ParticleTypes.CRIT, v.getX(), v.getY() + 1, v.getZ(), 12, 0.5, 0.6, 0.5, 0.2);
			sound(server, SoundEvents.AMETHYST_BLOCK_RESONATE, 2, 0.5f);
		}
		if (t >= COIL_TICKS) {
			release(false);
			Vec3 out = now.subtract(position());
			out = out.lengthSqr() < 1e-4 ? new Vec3(0, 1, 0) : out.normalize();
			v.setDeltaMovement(out.scale(1.2));
			v.hurtMarked = true;
			back();
		}
	}

	/** Seizes {@code v} and starts squeezing (also for tests). False when it can't. */
	public boolean grab(LivingEntity v) {
		if (v == null || !BossTargets.isVictim(this, v) || level().isClientSide) {
			return false;
		}
		if (act() != Act.COIL) {
			start(Act.COIL);
		}
		stage = 1;
		t = 0;
		captive = v;
		coilTaken = 0;
		lastCaptivePos = v.position();
		entityData.set(CAPTIVE, v.getId());
		entityData.set(HOLD, v.position().toVector3f());
		open(true);
		v.invulnerableTime = 0;
		v.hurt(damageSources().mobAttack(this), GRAB_DAMAGE);
		if (v instanceof ServerPlayer p) {
			p.displayClientMessage(Component.translatable("entity.projecthero.voidmaw.grabbed").withStyle(ChatFormatting.LIGHT_PURPLE), true);
		}
		if (level() instanceof ServerLevel server) {
			sound(server, SoundEvents.WARDEN_ATTACK_IMPACT, 3, 0.6f);
		}
		return true;
	}

	/** Lets go of whoever it holds. */
	public void release(boolean brokeFree) {
		captive = null;
		lastCaptivePos = null;
		coilTaken = 0;
		entityData.set(CAPTIVE, -1);
	}

	private void spit(ServerLevel server, LivingEntity target) {
		if (target == null) {
			back();
			return;
		}
		Vec3 c = middle(target), off = position().subtract(c);
		off = off.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : off.normalize();
		steer(c.add(off.scale(20)), 0.3, 0.1);
		if (t >= 6) {
			open(true);
		}
		if (t == 14 || t == 24 || t == 34) {
			int n = enraged() ? 4 : 3;
			Vec3 from = maw();
			for (int i = 0; i < n; i++) {
				Vec3 d = c.subtract(from).normalize().add(random.nextGaussian() * 0.06, random.nextGaussian() * 0.06, random.nextGaussian() * 0.06).normalize();
				server.addFreshEntity(new VoidmawDebrisEntity(server, this, from.add(d.scale(1.5)), d.scale(1.3), SPIT_DAMAGE));
			}
			sound(server, SoundEvents.LLAMA_SPIT, 3, 0.4f);
			sound(server, SoundEvents.TUFF_BREAK, 3, 0.5f);
		}
		if (t > 44) {
			back();
		}
	}

	/** An asteroid 10..45 blocks from the target to hide in; else a dark spot 40 blocks off (it dives away and comes back). */
	private Vec3 burrowSpot(ServerLevel server, LivingEntity target) {
		Vec3 c = middle(target);
		SpaceRocks rocks = BeltWorm.rocks(server);
		if (rocks != null) {
			SpaceRocks.Asteroid[] best = { null };
			double[] bestD = { Double.MAX_VALUE };
			rocks.asteroidsNear((int) c.x - 45, (int) c.x + 45, (int) c.z - 45, (int) c.z + 45, a -> {
				double d = c.distanceTo(new Vec3(a.x(), a.y(), a.z()));
				if (a.r() >= 6 && d > a.r() + 6 && d < 45 && d < bestD[0]) {
					bestD[0] = d;
					best[0] = a;
				}
			});
			if (best[0] != null) {
				return new Vec3(best[0].x(), best[0].y(), best[0].z());
			}
		}
		Vec3 d = position().subtract(c);
		d = d.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : d.normalize();
		return c.add(d.scale(40));
	}

	private void burrow(ServerLevel server, LivingEntity target) {
		if (target == null || burrowAt == null) {
			back();
			return;
		}
		Vec3 c = middle(target);
		switch (stage) {
			case 0 -> { // dive in
				steer(burrowAt, 1.0, 0.15);
				if (position().distanceToSqr(burrowAt) < 2.5 * 2.5 || t > 120) {
					stage = 1;
					t = 0;
				}
			}
			case 1 -> { // lie in wait, rumbling
				Vec3 to = burrowAt.add(Math.cos(t * 0.3) * 1.5, Math.sin(t * 0.21), Math.sin(t * 0.3) * 1.5);
				vel = to.subtract(position()).scale(0.5);
				move(vel);
				if (t % 5 == 0) {
					Vec3 face = burrowAt.add(c.subtract(burrowAt).normalize().scale(6));
					BlockState s = level().getBlockState(BlockPos.containing(face));
					server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, s.isAir() ? SpaceBlocks.ASTEROID_ROCK.defaultBlockState() : s), face.x, face.y, face.z, 16, 2, 2, 2, 0.1);
					sound(server, SoundEvents.WARDEN_HEARTBEAT, 3, 0.5f);
				}
				if (t > (enraged() ? 28 : 40)) {
					stage = 2;
					t = 0;
					open(true);
					sound(server, SoundEvents.WARDEN_EMERGE, 4, 0.7f);
				}
			}
			default -> { // bursts out at you
				steer(c.add(target.getDeltaMovement().scale(4)), 1.7, 0.5);
				if (!bit && maw().distanceToSqr(c) < 3.6 * 3.6) {
					bit = true;
					hit(target, BURST_DAMAGE, heading().scale(1.6));
					sound(server, SoundEvents.EVOKER_FANGS_ATTACK, 3, 0.4f);
				}
				if (t > 30 || bit && t > 12) {
					back();
				}
			}
		}
	}

	private void hit(LivingEntity v, float damage, Vec3 push) {
		if (v.hurt(damageSources().mobAttack(this), damage)) {
			v.push(push.x, push.y, push.z);
			v.hurtMarked = true;
		}
	}

	/** Bumping into the body hurts a little and pushes you off it. */
	private void touch(ServerLevel server) {
		Set<LivingEntity> done = new HashSet<>();
		for (VoidmawPart part : parts) {
			for (LivingEntity v : server.getEntitiesOfClass(LivingEntity.class, part.getBoundingBox(), this::fair)) {
				if (v != captive && done.add(v)) {
					double s = spine.nearest(v.position());
					Vec3 away = v.position().subtract(spine.at(Math.min(s, LENGTH)));
					hit(v, TOUCH_DAMAGE, away.lengthSqr() < 1e-4 ? new Vec3(0, 0.6, 0) : away.normalize().scale(0.6));
				}
			}
		}
	}

	// ---------------------------------------------------------------- carving

	/** Asteroid materials it may chew through. */
	private static Set<Block> diet;

	public static Set<Block> diet() {
		if (diet == null) {
			Set<Block> d = new HashSet<>();
			for (SpaceRocks.Kind k : SpaceRocks.Kind.values()) {
				d.addAll(SpaceRocks.palette(k));
			}
			d.add(SpaceBlocks.FROZEN_METHANE);
			diet = d;
		}
		return diet;
	}

	/** May it carve here? Only asteroid materials, only in the belt of the space dimension, never in a structure, never with mobGriefing off. */
	public static boolean carvable(ServerLevel level, BlockPos pos, BlockState s) {
		return level.dimension() == SpaceDimensions.SPACE && SpaceBodies.inBelt(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) && !s.isAir() && !s.hasBlockEntity()
				&& diet().contains(s.getBlock());
	}

	private void carve(ServerLevel server) {
		if (level().dimension() != SpaceDimensions.SPACE || !server.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) {
			return;
		}
		Vec3 m = maw();
		BlockPos centre = BlockPos.containing(m);
		boolean inside = !level().getBlockState(centre).isAir() || !level().getBlockState(blockPosition()).isAir();
		if (inside && server.structureManager().getStructureWithPieceAt(centre, h -> true).isValid()) {
			wasInside = inside;
			return;
		}
		if (inside) {
			double r = act() == Act.BURROW ? 2.7 : 2.2;
			int n = Mth.ceil(r);
			BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
			BlockState shown = null;
			for (int x = -n; x <= n; x++) {
				for (int y = -n; y <= n; y++) {
					for (int z = -n; z <= n; z++) {
						if (x * x + y * y + z * z > r * r) {
							continue;
						}
						q.set(centre.getX() + x, centre.getY() + y, centre.getZ() + z);
						BlockState s = level().getBlockState(q);
						if (carvable(server, q, s)) {
							if (VoidmawPickaxe.isOre(s) || s.is(SpaceBlocks.FROZEN_METHANE)) {
								swallowed++;
							}
							shown = s;
							level().setBlock(q, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
						}
					}
				}
			}
			if (shown != null && tickCount % 2 == 0) {
				server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, shown), m.x, m.y, m.z, 10, 1.6, 1.6, 1.6, 0.15);
			}
			if (shown != null && tickCount % 8 == 0) {
				sound(server, SoundEvents.TUFF_BREAK, 2.5f, 0.5f);
			}
		} else if (wasInside) { // just burst out of the rock
			server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, SpaceBlocks.ASTEROID_ROCK.defaultBlockState()), m.x, m.y, m.z, 80, 2.5, 2.5, 2.5, 0.4);
			sound(server, SoundEvents.GENERIC_EXPLODE.value(), 3, 0.6f);
			if (act() == Act.BURROW) {
				for (int i = 0; i < 5; i++) {
					Vec3 d = heading().add(random.nextGaussian() * 0.6, random.nextGaussian() * 0.6, random.nextGaussian() * 0.6).normalize();
					server.addFreshEntity(new VoidmawDebrisEntity(server, this, m.add(d.scale(2.5)), d.scale(0.7), SPIT_DAMAGE * 0.7f));
				}
			}
		}
		wasInside = inside;
	}

	// ---------------------------------------------------------------- the body's boxes

	private AABB box(double s0, double s1) {
		AABB b = null;
		for (int i = 0; i <= 3; i++) {
			double s = Mth.lerp(i / 3.0, s0, s1), r = radius(Math.max(0, s)) + 0.3;
			Vec3 p = spine.at(s);
			AABB c = new AABB(p, p).inflate(r);
			b = b == null ? c : b.minmax(c);
		}
		return b;
	}

	private void fit(ServerLevel server) {
		if (spine.empty()) {
			return;
		}
		double seg = (LENGTH - 2.5) / (PARTS - 1);
		for (int i = 0; i < PARTS; i++) {
			AABB want = i == 0 ? box(-2.6, 2.5) : box(2.5 + (i - 1) * seg, 2.5 + i * seg);
			if (i == parts.size() || parts.get(i).isRemoved() || !parts.get(i).isAlive()) {
				VoidmawPart p = new VoidmawPart(this, i, want);
				server.addFreshEntity(p);
				if (i == parts.size()) {
					parts.add(p);
				} else {
					parts.set(i, p).discard();
				}
			} else {
				parts.get(i).fit(want);
			}
		}
	}

	boolean owns(VoidmawPart part) {
		return parts.contains(part);
	}

	boolean hurtPart(VoidmawPart part, DamageSource source, float amount) {
		return hurt(source, part.index == 0 && open() ? amount * MAW_MULTIPLIER : amount);
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (act() == Act.DEATH || level().isClientSide) {
			return false;
		}
		Entity by = source.getEntity();
		if (by instanceof VoidmawEntity || BigHitboxes.body(by) == this) {
			return false;
		}
		float before = getHealth();
		boolean ok = super.hurt(source, amount);
		float dealt = before - getHealth();
		if (ok && dealt > 0) {
			threat.record(source, dealt);
			if (by instanceof ServerPlayer p) {
				fighters.add(p.getUUID());
			}
			if (act() == Act.COIL) {
				coilTaken += dealt;
			}
		}
		return ok;
	}

	@Override
	public boolean isInWall() {
		return false;
	}

	// ---------------------------------------------------------------- boss bar, sounds

	private void bar(ServerLevel server) {
		if (bossBar == null) {
			bossBar = new EventBossBar(getUUID(), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_10, false);
		}
		if (tickCount % 5 == 0) {
			bossBar.update(server, blockPosition(), BAR_RADIUS, getType().getDescription().copy().withStyle(ChatFormatting.LIGHT_PURPLE), getHealth() / getMaxHealth());
		}
	}

	private void sound(ServerLevel server, SoundEvent s, float volume, float pitch) {
		server.playSound(null, getX(), getY(), getZ(), s, SoundSource.HOSTILE, volume, pitch);
	}

	private void sparkle(ServerLevel server, ParticleOptions p, int n) {
		for (double s = 0; s < LENGTH; s += 4) {
			Vec3 at = spine.at(s);
			server.sendParticles(p, at.x, at.y, at.z, n, radius(s) * 0.6, radius(s) * 0.6, radius(s) * 0.6, 0.05);
		}
	}

	// ---------------------------------------------------------------- death

	@Override
	public void die(DamageSource source) {
		if (act() == Act.DEATH) {
			return;
		}
		if (source.getEntity() instanceof ServerPlayer p) {
			fighters.add(p.getUUID());
		}
		super.die(source); // kill credit, stats, advancement triggers
		if (!(level() instanceof ServerLevel server)) {
			return;
		}
		release(false);
		start(Act.DEATH);
		open(true);
		if (bossBar != null) {
			bossBar.clear(server);
		}
		sound(server, SoundEvents.WARDEN_DEATH, 5, 0.5f);
		BeltWorm.died(server, position());
		for (UUID id : fighters) {
			ServerPlayer p = server.getServer().getPlayerList().getPlayer(id);
			if (p != null && p.level() == server && p.distanceToSqr(this) < 200 * 200) {
				BeltWorm.reward(p, position(), swallowed);
			}
		}
	}

	private void death(ServerLevel server) {
		vel = vel.scale(0.94);
		move(vel);
		if (t % 4 == 0) {
			sparkle(server, ParticleTypes.END_ROD, 3);
			sparkle(server, ParticleTypes.REVERSE_PORTAL, 4);
		}
		if (t % 15 == 0) {
			sound(server, SoundEvents.AMETHYST_BLOCK_BREAK, 4, 0.5f);
		}
		if (t >= DEATH_TICKS) {
			sparkle(server, ParticleTypes.EXPLOSION, 1);
			sound(server, SoundEvents.GENERIC_EXPLODE.value(), 5, 0.6f);
			remove(RemovalReason.KILLED);
		}
	}

	@Override
	protected void tickDeath() {
		deathTime = Math.min(deathTime + 1, DEATH_TICKS);
	}

	@Override
	public void remove(RemovalReason reason) {
		if (level() instanceof ServerLevel server && !isRemoved()) {
			if (bossBar != null) {
				bossBar.clear(server);
			}
			release(false);
			List<VoidmawPart> old = List.copyOf(parts);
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
	public void travel(Vec3 input) {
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
	public boolean shouldBeSaved() {
		return false;
	}

	@Override
	public boolean causeFallDamage(float d, float m, DamageSource s) {
		return false;
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double d) {
		return d < 256 * 256;
	}

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
	}
}
