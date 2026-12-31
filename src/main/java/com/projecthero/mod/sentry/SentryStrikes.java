package com.projecthero.mod.sentry;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.dampener.PowersOff;
import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.hero.power.AbilityHelpers;
import com.projecthero.mod.kryptonian.KryptonianCombat;
import com.projecthero.mod.sentry.data.SentryState;
import com.projecthero.mod.sentry.network.SentryFxPayload;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Sentry, moveset 3 (user: "he needs more melee moves and also energy moves and aoe moves please"; the list approved 2026-12-28):
 * the new moves, and the tap / hold keys they share with the old ones.
 * <ul>
 *   <li><b>R after the Haymaker, Chase</b>: he flies after what he launched and smashes it back into the ground.</li>
 *   <li><b>Hold R, Sun Breaker</b>: a charged punch, and a shockwave through everyone behind the one it hits.</li>
 *   <li><b>Tap C, Sky Drag</b>: grab, drag through the ground and whoever is in the way, slam. <b>Hold C, Golden Cyclone</b>: grab, spin, throw.</li>
 *   <li><b>X while flying, Comet</b>: straight through a whole group.</li>
 *   <li><b>Tap G, Photon Blasts</b>; <b>tap Shift+G, Light Lances</b>; <b>hold Z, Solar Storm</b>.</li>
 *   <li><b>Hold Shift+G, Light and Shadow</b>: a double of light and one of shadow leap off him and crash together on a marked spot.</li>
 * </ul>
 * A key with a tap and a hold waits {@link SentryConfig#HOLD_TICKS} at most: let go sooner and the tap goes off at once, on the release.
 *
 * <p>What he carries is only ever placed, tick by tick, on a spot it fits in ({@link #fit}), and nothing about it is changed (no gravity flag,
 * no effect): whenever this stops -- his death, his leaving, another dimension -- it is simply free, and never inside a block. Bosses, and
 * players where the server doesn't let powers hold players, are hit instead of carried.
 *
 * <p>Session state only, keyed by player id, ended by {@link #forget} and {@link #stop}.
 */
public final class SentryStrikes {
	private enum Kind {
		CHASE, DRAG, COMET, CYCLONE
	}

	/** The one move that has his body right now. */
	private static final class Act {
		final Kind kind;
		final long start;
		/** The creature it is about (-1 none), and whether it is in his hands. */
		int target = -1;
		boolean held;
		/** Sky Drag: when it had hold of it. Golden Cyclone: the key is still down. */
		long since;
		boolean keyDown = true;
		Vec3 dir;
		Vec3 last;
		int low;
		final Set<Integer> hit = new HashSet<>();

		Act(Kind kind, ServerPlayer p, Vec3 dir) {
			this.kind = kind;
			this.start = p.level().getGameTime();
			this.dir = dir;
			this.last = p.position();
		}
	}

	private record Spike(int entity, long until) {
	}

	private static final class Bolt {
		final int id;
		final Vec3 dir;
		final long until;
		Vec3 at;

		Bolt(int id, Vec3 at, Vec3 dir, long until) {
			this.id = id;
			this.at = at;
			this.dir = dir;
			this.until = until;
		}
	}

	/** A light lance: first standing behind him until {@code when}, then ({@code flying}) landing on its target at {@code when}. */
	private record Lance(int index, int target, long when, boolean flying) {
	}

	private static final class Run {
		/** A key that is down and not decided yet: a tap or a hold? */
		AbilitySlot slot;
		boolean shift;
		long pressed;
		/** Whom the Haymaker launched last (-1 nobody). */
		int chase = -1;
		boolean leftHand;
		/** Where a punch is stepping in to (null nowhere), and until when. */
		Vec3 lunge;
		long lungeUntil;
		long sheltered;
		Act act;
		final List<Spike> spikes = new ArrayList<>();
		final List<Bolt> bolts = new ArrayList<>();
		final List<Lance> lances = new ArrayList<>();
		long storm;
		Vec3 stormAt;
		final Map<Integer, Long> stormHit = new HashMap<>();
		/** Light and Shadow: since when (0 not running) and the marked spot. */
		long twin;
		Vec3 twinAt;
		net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> world;
	}

	private static final Map<UUID, Run> RUNS = new ConcurrentHashMap<>();
	private static int nextBolt;

	private SentryStrikes() {
	}

	static void clearSessionState() {
		RUNS.clear();
		nextBolt = 0;
	}

	static void forget(UUID id) {
		RUNS.remove(id);
	}

	private static Run run(ServerPlayer p) {
		return RUNS.computeIfAbsent(p.getUUID(), k -> new Run());
	}

	/** A step in on {@code t} that stops at arm's length (a plain shove carried him right past it). */
	static void lunge(ServerPlayer p, LivingEntity t) {
		Vec3 to = t.position().subtract(p.position());
		if (Math.abs(to.y) < 2.0) { // (lifted a little by the uppercut: he stays on his feet)
			to = new Vec3(to.x, 0, to.z);
		}
		double left = to.length() - 1.9;
		if (left <= 0.3) {
			return;
		}
		Run r = run(p);
		r.lunge = p.position().add(to.normalize().scale(left)); // where it stood: the blow may send it flying
		r.lungeUntil = p.level().getGameTime() + 8;
		stepIn(p, r);
	}

	private static void stepIn(ServerPlayer p, Run r) {
		Vec3 to = r.lunge.subtract(p.position());
		double left = to.length();
		if (left <= 0.4) {
			r.lunge = null;
			AbilityHelpers.launchSelf(p, Vec3.ZERO);
			return;
		}
		AbilityHelpers.launchSelf(p, to.normalize().scale(Math.min(2.4, left * 0.5)));
	}

	private static void tickLunge(ServerPlayer p, Run r, long now) {
		if (r.act != null || now > r.lungeUntil) {
			r.lunge = null;
			return;
		}
		stepIn(p, r);
	}

	/** Everything of these moves ends now, and whoever he holds is free. */
	static void stop(ServerPlayer p) {
		Run r = RUNS.remove(p.getUUID());
		if (r != null && r.act != null) {
			release(p, r.act);
		}
		SentryState s = Sentry.peek(p);
		if (s != null && s.strikesRunning()) {
			SentryState n = s.copy();
			n.clearStrikes();
			Sentry.save(p, n);
		}
	}

	// ---------------------------------------------------------------- what others ask

	/** A move is flying him along right now (his flight must not end because he touches the ground). */
	static boolean moving(ServerPlayer p) {
		Run r = RUNS.get(p.getUUID());
		return r != null && r.act != null;
	}

	/** The walls and the ground his own Chase, Sky Drag and Comet take him past never hurt him. */
	static boolean shelters(ServerPlayer p, DamageSource source) {
		Run r = RUNS.get(p.getUUID());
		return r != null && (r.act != null || p.level().getGameTime() < r.sheltered)
				&& (source.is(DamageTypes.IN_WALL) || source.is(DamageTypes.FLY_INTO_WALL) || source.is(DamageTypes.CRAMMING));
	}

	/** Who he holds in Sky Drag or Golden Cyclone (-1 nobody). Client-safe. */
	public static int holding(Player p) {
		SentryState s = Sentry.peek(p);
		return s == null ? -1 : s.heldId;
	}

	/** Chase is on: R now flies after the creature the Haymaker launched. Client-safe. */
	public static boolean canChase(Player p) {
		SentryState s = Sentry.peek(p);
		return s != null && s.chaseUntil > p.level().getGameTime();
	}

	/** Light enough, and allowed, to be carried. Public for the tests. */
	public static boolean canHold(ServerPlayer p, LivingEntity e) {
		return Sentry.areaVictim(p, e) && SentryMoves.liftable(e) && !KryptonianCombat.isBoss(e) && !e.isPassenger() && !e.isVehicle() && e.getBbWidth() <= 2.2f
				&& AbilityHelpers.isValidGrabTarget(e, p);
	}

	// ---------------------------------------------------------------- keys

	/** A Sentry key went down. True: it is ours to decide (a tap or a hold), nothing else happens yet. */
	static boolean press(ServerPlayer p, AbilitySlot slot, boolean shift) {
		Run r = run(p);
		if (r.slot == slot) {
			return true; // the key repeating while it is down
		}
		if (r.act != null && r.act.kind != Kind.COMET || Sentry.state(p).chargeStart != 0L) {
			return true; // his hands are full
		}
		if (r.slot != null) { // another key before he let the first one go: that one was a tap
			AbilitySlot first = r.slot;
			boolean firstShift = r.shift;
			r.slot = null;
			SentryAbilityManager.perform(p, SentryAbilityManager.sentryMoveFor(first, firstShift), first);
		}
		if (SentryAbilityManager.holdMoveFor(slot, shift) == null) {
			return false;
		}
		SentryState s = Sentry.state(p);
		if (s.sunsStart != 0L || s.letOutTrialStart != 0L || s.beamStart != 0L && slot == AbilitySlot.SLOT_2) {
			return true;
		}
		r = run(p);
		r.slot = slot;
		r.shift = shift;
		r.pressed = p.level().getGameTime();
		return true;
	}

	/** A key came up: undecided, it was a tap; held, what it held ends. */
	static void release(ServerPlayer p, AbilitySlot slot) {
		Run r = RUNS.get(p.getUUID());
		if (r == null) {
			return;
		}
		if (r.slot == slot) {
			boolean shift = r.shift;
			r.slot = null;
			SentryAbilityManager.perform(p, SentryAbilityManager.sentryMoveFor(slot, shift), slot);
			return;
		}
		if (slot == AbilitySlot.SLOT_1 && Sentry.state(p).chargeStart != 0L) {
			breaker(p);
		}
		if (slot == AbilitySlot.SLOT_6 && r.act != null && r.act.kind == Kind.CYCLONE) {
			r.act.keyDown = false;
		}
	}

	/** The key that is down counts as held from now on (public for the tests). */
	public static void decide(ServerPlayer p) {
		Run r = RUNS.get(p.getUUID());
		if (r != null && r.slot != null) {
			AbilitySlot slot = r.slot;
			r.slot = null;
			SentryAbilityManager.perform(p, SentryAbilityManager.holdMoveFor(slot, r.shift), slot);
		}
	}

	private static int holdTicks(AbilitySlot slot) {
		return slot == AbilitySlot.SLOT_5 ? SentryConfig.HOLD_TICKS_HEAL : SentryConfig.HOLD_TICKS;
	}

	// ---------------------------------------------------------------- shared

	static void anim(ServerPlayer p, int anim) {
		SentryState n = Sentry.state(p).copy();
		n.anim = anim;
		n.animAt = p.level().getGameTime();
		Sentry.save(p, n);
	}

	private static void endAnim(ServerPlayer p, int anim) {
		if (Sentry.state(p).anim == anim) {
			anim(p, SentryAnim.NONE);
		}
	}

	/** Pays for a move: the Sun, then its bit of Void. False: he can't, or the Void took him for it. */
	private static boolean pay(ServerPlayer p, float sun, float dark) {
		if (!Sentry.spendSun(p, sun)) {
			return false;
		}
		Sentry.addVoid(p, dark);
		return !Sentry.inTakeover(p);
	}

	private static Vec3 centre(LivingEntity e) {
		return e.position().add(0, e.getBbHeight() * 0.5, 0);
	}

	private static Vec3 flat(ServerPlayer p) {
		Vec3 look = p.getLookAngle(), f = new Vec3(look.x, 0, look.z);
		return f.lengthSqr() < 1.0e-4 ? Vec3.directionFromRotation(0f, p.getYRot()) : f.normalize();
	}

	/** Under his crosshair, else the nearest in front of him. */
	private static LivingEntity aimed(ServerPlayer p, double range, double degrees) {
		LivingEntity t = SentryMoves.target(p, range);
		if (t != null && Sentry.areaVictim(p, t)) {
			return t;
		}
		return KryptonianCombat.cone(p, p.getEyePosition(), p.getLookAngle(), range, degrees).stream()
				.filter(e -> Sentry.areaVictim(p, e) && p.hasLineOfSight(e)).min(Comparator.comparingDouble(p::distanceToSqr)).orElse(null);
	}

	private static void noTarget(ServerPlayer p) {
		Sentry.say(p, "message.projecthero.sentry.no_target", ChatFormatting.GRAY);
	}

	/** A blow's own flash. */
	static void burst(ServerLevel level, Vec3 at, float size) {
		SentryFx.send(level, SentryFxPayload.IMPACT, at, size, 9);
	}

	/** A blow that never shoves something too heavy to be thrown: a boss stays where it stands. */
	private static void firmHit(ServerPlayer p, LivingEntity e, float damage) {
		Vec3 was = e.getDeltaMovement();
		Sentry.hit(p, e, damage, false);
		if (e.isAlive() && !light(e)) {
			e.setDeltaMovement(was);
		}
	}

	private static boolean light(LivingEntity e) {
		return e.isAlive() && SentryMoves.liftable(e) && !KryptonianCombat.isBoss(e);
	}

	/** Somebody hits the ground hard: the crater (griefing rule), the ring, everyone near hurt and thrown back. */
	private static void ground(ServerPlayer p, Vec3 at, double radius, float damage, LivingEntity not) {
		ServerLevel level = p.serverLevel();
		BlockState st = level.getBlockState(BlockPos.containing(at.x, at.y - 0.3, at.z));
		if (!st.isAir()) {
			level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, st), at.x, at.y + 0.2, at.z, 50, radius * 0.35, 0.2, radius * 0.35, 0.2);
		}
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(radius, 2.5, radius),
				x -> x != not && Sentry.areaVictim(p, x) && x.distanceToSqr(at) <= radius * radius)) {
			Sentry.hit(p, e, damage, false);
			if (light(e)) {
				AbilityHelpers.knockbackFrom(e, at, 1.1);
				AbilityHelpers.push(e, new Vec3(0, 0.35, 0));
			}
		}
		SentryFx.send(level, SentryFxPayload.CRATER, at.add(0, 0.05, 0), (float) radius * 0.8f, 26);
		SentryFx.send(level, SentryFxPayload.RING, at.add(0, 0.1, 0), (float) radius, 12);
		burst(level, at.add(0, 0.5, 0), 1.6f);
		KryptonianCombat.shake(level, at, 0.6f, 12, 20);
		KryptonianCombat.crater(p, at.add(0, -0.5, 0), 1.6, SentryConfig.SLAM_CRATER_BLOCKS);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 1.1f, 1.0f);
	}

	/** {@code to} if {@code e} fits there, else a little higher, else where he stands himself (he always fits). */
	private static Vec3 fit(ServerPlayer p, LivingEntity e, Vec3 to) {
		AABB box = e.getBoundingBox().move(to.subtract(e.position())).deflate(0.02);
		for (double up = 0; up < 1.3; up += 0.4) {
			if (p.level().noCollision(e, box.move(0, up, 0))) {
				return to.add(0, up, 0);
			}
		}
		return p.position();
	}

	/** Where the one in his hands is, {@code age} ticks into the clip. Client-safe: every client keeps it there. */
	public static Vec3 holdSpot(Player p, LivingEntity e, int anim, float age) {
		boolean cyclone = anim == SentryAnim.CYCLONE;
		double d = (p.getBbWidth() + e.getBbWidth()) * 0.5 + (cyclone ? 0.75 : 0.55);
		Vec3 f = Vec3.directionFromRotation(0f, p.getYRot() + (cyclone ? SentryAnim.spin(age) : 0f));
		return p.position().add(f.scale(d)).add(0, cyclone ? Math.max(0.1, p.getEyeHeight() * 0.8 - e.getBbHeight() * 0.6) : 0.02, 0);
	}

	private static void take(ServerPlayer p, Act a, LivingEntity e, int anim) {
		a.held = true;
		a.target = e.getId();
		a.since = p.level().getGameTime();
		SentryState n = Sentry.state(p).copy();
		n.heldId = e.getId();
		n.anim = anim;
		n.animAt = a.since;
		Sentry.save(p, n);
		Sentry.sound(p, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.0f, 0.6f);
	}

	/** Out of his hands. Null if it is gone. */
	private static LivingEntity release(ServerPlayer p, Act a) {
		if (!a.held) {
			return null;
		}
		a.held = false;
		SentryState s = Sentry.peek(p);
		if (s != null && s.heldId >= 0) {
			SentryState n = s.copy();
			n.heldId = -1;
			Sentry.save(p, n);
		}
		if (!(p.level().getEntity(a.target) instanceof LivingEntity e)) {
			return null;
		}
		e.setDeltaMovement(Vec3.ZERO);
		e.resetFallDistance();
		e.hurtMarked = true;
		return e;
	}

	private static void carry(ServerPlayer p, LivingEntity e, int anim, float age) {
		Vec3 at = fit(p, e, holdSpot(p, e, anim, age));
		if (e instanceof ServerPlayer held) {
			held.teleportTo(at.x, at.y, at.z);
		} else {
			float yaw = (float) Math.toDegrees(Math.atan2(-(p.getX() - at.x), p.getZ() - at.z));
			e.moveTo(at.x, at.y, at.z, yaw, 0);
			e.setYHeadRot(yaw);
			e.setYBodyRot(yaw);
		}
		e.setDeltaMovement(Vec3.ZERO);
		e.resetFallDistance();
		if (e instanceof Mob m) {
			m.getNavigation().stop();
		}
	}

	private static void begin(ServerPlayer p, Run r, Act a) {
		r.act = a;
		p.resetFallDistance();
	}

	private static void end(ServerPlayer p, Run r, Vec3 after) {
		Act a = r.act;
		if (a == null) {
			return;
		}
		release(p, a);
		r.act = null;
		r.sheltered = p.level().getGameTime() + 10;
		p.resetFallDistance();
		if (after != null) {
			AbilityHelpers.launchSelf(p, after);
		}
	}

	// ---------------------------------------------------------------- R: Chase

	/** The Haymaker sent {@code t} flying: for a moment R goes after it. */
	static void launched(ServerPlayer p, LivingEntity t) {
		run(p).chase = t.getId();
		SentryState n = Sentry.state(p).copy();
		n.chaseUntil = p.level().getGameTime() + SentryConfig.CHASE_WINDOW;
		Sentry.save(p, n);
	}

	static LivingEntity chased(ServerPlayer p) {
		Run r = RUNS.get(p.getUUID());
		return r != null && r.chase >= 0 && canChase(p) && p.level().getEntity(r.chase) instanceof LivingEntity e && Sentry.areaVictim(p, e)
				&& e.distanceTo(p) <= SentryConfig.CHASE_RANGE ? e : null;
	}

	private static void endChaseWindow(ServerPlayer p) {
		run(p).chase = -1;
		SentryState n = Sentry.state(p).copy();
		n.chaseUntil = 0L;
		Sentry.save(p, n);
	}

	static boolean chase(ServerPlayer p) {
		LivingEntity t = chased(p);
		if (t == null || !pay(p, SentryConfig.CHASE_COST, SentryConfig.CHASE_VOID)) {
			return false;
		}
		endChaseWindow(p);
		Act a = new Act(Kind.CHASE, p, centre(t).subtract(p.position()).normalize());
		a.target = t.getId();
		begin(p, run(p), a);
		anim(p, SentryAnim.CHASE);
		SentryFx.send(p.serverLevel(), SentryFxPayload.BOOM, p.position().add(0, 1.0, 0), 1.8f, 9, p.position().add(0, 1.0, 0).add(a.dir), p.getId());
		SentryFx.send(p.serverLevel(), SentryFxPayload.COMET, p.position(), 0.5f, 30, null, p.getId());
		Sentry.sound(p, SoundEvents.WARDEN_SONIC_BOOM, 0.4f, 1.9f);
		return true;
	}

	private static void tickChase(ServerPlayer p, Run r, Act a, long now) {
		if (!(p.level().getEntity(a.target) instanceof LivingEntity t) || !t.isAlive() || now - a.start > SentryConfig.CHASE_TICKS) {
			endAnim(p, SentryAnim.CHASE);
			end(p, r, Vec3.ZERO);
			return;
		}
		// onto it from just above, so the blow goes down
		Vec3 to = centre(t).add(0, 0.7, 0).subtract(p.position().add(0, 0.9, 0));
		double far = to.length();
		if (far > 2.0 + t.getBbWidth() * 0.5) {
			AbilityHelpers.launchSelf(p, to.scale(Math.min(SentryConfig.CHASE_SPEED, Math.max(0.5, (far - 1.2) * 0.7)) / far));
			return;
		}
		ServerLevel level = p.serverLevel();
		anim(p, SentryAnim.SMASH);
		end(p, r, new Vec3(0, 0.15, 0));
		SentryMoves.endLaunch(p);
		Sentry.hit(p, t, SentryConfig.CHASE_DAMAGE, false);
		burst(level, centre(t), 1.5f);
		if (!t.isAlive()) {
			SentryMoves.disintegrate(level, t);
			return;
		}
		if (light(t)) {
			t.setDeltaMovement(a.dir.x * 0.3, -SentryConfig.CHASE_SPIKE_SPEED, a.dir.z * 0.3);
			t.hurtMarked = true;
			r.spikes.add(new Spike(t.getId(), now + 40));
			SentryFx.send(level, SentryFxPayload.COMET, centre(t), 0.6f, 14, null, t.getId());
		}
		Sentry.sound(p, SoundEvents.PLAYER_ATTACK_CRIT, 1.2f, 0.6f);
		Sentry.sound(p, SoundEvents.GENERIC_EXPLODE, 0.6f, 1.5f);
	}

	private static void tickSpikes(ServerPlayer p, Run r, long now) {
		List<LivingEntity> down = new ArrayList<>();
		for (Iterator<Spike> it = r.spikes.iterator(); it.hasNext();) {
			Spike s = it.next();
			if (!(p.level().getEntity(s.entity) instanceof LivingEntity e) || !e.isAlive() || now > s.until) {
				it.remove();
			} else if (e.onGround() || e.verticalCollisionBelow || e.isInWater()) {
				it.remove();
				down.add(e);
			}
		}
		for (LivingEntity e : down) {
			e.resetFallDistance();
			Sentry.hit(p, e, SentryConfig.CHASE_GROUND_DAMAGE, false);
			ground(p, e.position(), SentryConfig.CHASE_GROUND_RADIUS, SentryConfig.CHASE_GROUND_DAMAGE, e);
		}
	}

	// ---------------------------------------------------------------- Hold R: Sun Breaker

	static boolean startBreaker(ServerPlayer p) {
		if (!Sentry.hasSun(p, SentryConfig.BREAKER_COST)) {
			Sentry.say(p, "message.projecthero.sentry.no_sun", ChatFormatting.GRAY);
			return false;
		}
		long now = Math.max(1L, p.level().getGameTime());
		SentryState n = Sentry.state(p).copy();
		n.chargeStart = now;
		n.anim = SentryAnim.BREAKER_CHARGE;
		n.animAt = now;
		Sentry.save(p, n);
		SentryFx.send(p.serverLevel(), SentryFxPayload.CHARGE, p.position().add(0, 1.0, 0), 1f, SentryConfig.BREAKER_MAX_TICKS + 5, null, p.getId());
		Sentry.sound(p, SoundEvents.BEACON_POWER_SELECT, 0.8f, 1.2f);
		return true;
	}

	/** How full Sun Breaker is, 0..1. Client-safe. */
	public static float charge(SentryState s, float now) {
		return s == null || s.chargeStart == 0L ? 0f : Math.max(0.02f, Math.min(1f, (now - s.chargeStart) / SentryConfig.BREAKER_FULL_TICKS));
	}

	/** Sun Breaker lets go, as strong as it got. */
	private static void breaker(ServerPlayer p) {
		float f = charge(Sentry.state(p), p.level().getGameTime());
		SentryState n = Sentry.state(p).copy();
		n.chargeStart = 0L;
		n.anim = SentryAnim.NONE;
		Sentry.save(p, n);
		if (!pay(p, SentryConfig.BREAKER_COST, SentryConfig.BREAKER_VOID)) {
			return;
		}
		sunBreaker(p, f);
	}

	/** The punch at charge {@code f} (0..1), and the shockwave behind it. Returns how many it hit (tests). */
	public static int sunBreaker(ServerPlayer p, float f) {
		ServerLevel level = p.serverLevel();
		Sentry.startCooldown(p, SentryAbilityManager.SUN_BREAKER, SentryConfig.BREAKER_COOLDOWN);
		anim(p, SentryAnim.BREAKER);
		Vec3 look = p.getLookAngle();
		LivingEntity t = aimed(p, SentryConfig.BREAKER_REACH, 70);
		float damage = SentryConfig.BREAKER_MIN_DAMAGE + (SentryConfig.BREAKER_DAMAGE - SentryConfig.BREAKER_MIN_DAMAGE) * f;
		Vec3 from = p.getEyePosition().add(look.scale(1.2)).add(0, -0.3, 0);
		int hit = 0;
		if (t != null) {
			Vec3 to = centre(t).subtract(p.position().add(0, 0.9, 0));
			if (to.length() > 2.5) { // a last step to where it stood (it is about to fly)
				AbilityHelpers.launchSelf(p, to.normalize().scale(Math.min(1.0, (to.length() - 1.9) * 0.35)));
			}
			look = to.lengthSqr() < 0.01 ? look : to.normalize();
			from = centre(t);
			if (Sentry.hit(p, t, damage, false)) {
				hit++;
			}
			if (!t.isAlive()) {
				SentryMoves.disintegrate(level, t);
			} else if (light(t)) {
				t.setDeltaMovement(look.x * (1.4 + 1.8 * f), 0.35 + Math.max(0, look.y), look.z * (1.4 + 1.8 * f));
				t.hurtMarked = true;
			}
		} else {
			AbilityHelpers.launchSelf(p, p.getDeltaMovement().scale(0.4).add(look.scale(0.5)));
		}
		double length = SentryConfig.BREAKER_WAVE * (0.5 + 0.5 * f);
		LivingEntity first = t;
		for (LivingEntity e : KryptonianCombat.cone(p, from.subtract(look.scale(0.5)), look, length, SentryConfig.BREAKER_WAVE_DEGREES)) {
			if (e == first || !Sentry.areaVictim(p, e)) {
				continue;
			}
			if (Sentry.hit(p, e, damage * SentryConfig.BREAKER_WAVE_SHARE, false)) {
				hit++;
			}
			if (light(e)) {
				AbilityHelpers.push(e, new Vec3(look.x * 1.5, 0.4, look.z * 1.5));
			}
		}
		SentryFx.send(level, SentryFxPayload.SHOCK, from, (float) length, 16, from.add(look), p.getId());
		burst(level, from, 1.4f + 1.4f * f);
		KryptonianCombat.shake(level, from, 0.3f + 0.5f * f, 12, 20);
		Sentry.sound(p, SoundEvents.GENERIC_EXPLODE, 1.0f, 1.3f - 0.4f * f);
		Sentry.sound(p, SoundEvents.WARDEN_SONIC_BOOM, 0.4f + 0.4f * f, 1.5f);
		return hit;
	}

	// ---------------------------------------------------------------- Tap C: Sky Drag

	static boolean skyDrag(ServerPlayer p) {
		LivingEntity t = aimed(p, SentryConfig.DRAG_REACH, 40);
		if (t == null) {
			noTarget(p);
			return false;
		}
		if (!pay(p, SentryConfig.DRAG_COST, SentryConfig.DRAG_VOID)) {
			return false;
		}
		Act a = new Act(Kind.DRAG, p, flat(p));
		a.target = t.getId();
		begin(p, run(p), a);
		anim(p, SentryAnim.REACH);
		SentryFx.send(p.serverLevel(), SentryFxPayload.COMET, p.position(), 0.45f, 12, null, p.getId());
		Sentry.sound(p, SoundEvents.WIND_CHARGE_BURST, 0.9f, 1.4f);
		return true;
	}

	private static void tickDrag(ServerPlayer p, Run r, Act a, long now) {
		if (!(p.level().getEntity(a.target) instanceof LivingEntity t) || !t.isAlive() || !a.held && now - a.start > 12) {
			endAnim(p, a.held ? SentryAnim.DRAG : SentryAnim.REACH);
			end(p, r, a.dir.scale(0.2));
			return;
		}
		ServerLevel level = p.serverLevel();
		if (!a.held) {
			Vec3 to = centre(t).subtract(p.position().add(0, 0.9, 0));
			double far = to.length();
			if (far > 2.0 + t.getBbWidth() * 0.5) {
				AbilityHelpers.launchSelf(p, to.scale(Math.min(2.2, Math.max(0.5, (far - 1.2) * 0.6)) / far));
				return;
			}
			if (!canHold(p, t)) {
				bossSlam(p, r, t);
				return;
			}
			take(p, a, t, SentryAnim.DRAG);
			a.dir = flat(p);
			a.hit.add(t.getId());
		}
		// steered by his look, along the ground (straight down to it first)
		Vec3 want = flat(p);
		a.dir = a.dir.scale(0.8).add(want.scale(0.2));
		a.dir = a.dir.lengthSqr() < 1.0e-4 ? want : a.dir.normalize();
		AABB box = p.getBoundingBox();
		boolean low = !level.noCollision(p, box.move(0, -0.7, 0));
		if (low) {
			a.low++;
		}
		boolean wall = low && !level.noCollision(p, box.deflate(0.05, 0, 0.05).move(a.dir.scale(0.8)).move(0, 0.05, 0));
		boolean step = wall && level.noCollision(p, box.deflate(0.05, 0, 0.05).move(a.dir.scale(0.8)).move(0, 1.1, 0));
		if (a.low >= SentryConfig.DRAG_TICKS || wall && !step || now - a.since > SentryConfig.DRAG_TICKS + 50) {
			carry(p, t, SentryAnim.DRAG, 0);
			dragSlam(p, r, t);
			return;
		}
		double v = SentryConfig.DRAG_SPEED;
		AbilityHelpers.launchSelf(p, new Vec3(a.dir.x * v, step ? 0.6 : low ? -0.08 : -1.3, a.dir.z * v));
		carry(p, t, SentryAnim.DRAG, 0);
		if (!low) {
			return;
		}
		if (a.low % SentryConfig.DRAG_INTERVAL == 0) {
			Sentry.hit(p, t, SentryConfig.DRAG_TICK_DAMAGE, false);
			BlockState st = level.getBlockState(BlockPos.containing(t.getX(), t.getY() - 0.4, t.getZ()));
			if (!st.isAir()) {
				level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, st), t.getX(), t.getY() + 0.1, t.getZ(), 26, 0.35, 0.15, 0.35, 0.25);
				Sentry.sound(p, st.getSoundType().getBreakSound(), 1.0f, 0.7f);
			}
		}
		if (a.low % 2 == 0) {
			SentryFx.send(level, SentryFxPayload.SCRAPE, t.position().add(0, 0.04, 0), 0.5f, 40, t.position().add(0, 0.04, 0).subtract(a.dir.scale(v * 2.2)), p.getId());
		}
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box.minmax(t.getBoundingBox()).inflate(0.8, 0.3, 0.8),
				x -> !a.hit.contains(x.getId()) && Sentry.areaVictim(p, x))) {
			a.hit.add(e.getId());
			Sentry.hit(p, e, SentryConfig.DRAG_PATH_DAMAGE, false);
			burst(level, centre(e), 0.9f);
			if (light(e)) {
				Vec3 side = new Vec3(-a.dir.z, 0, a.dir.x);
				double which = centre(e).subtract(p.position()).dot(side) < 0 ? -0.9 : 0.9;
				AbilityHelpers.push(e, a.dir.scale(0.8).add(side.scale(which)).add(0, 0.55, 0));
			}
		}
	}

	private static void dragSlam(ServerPlayer p, Run r, LivingEntity t) {
		anim(p, SentryAnim.SLAM);
		end(p, r, Vec3.ZERO);
		Sentry.hit(p, t, SentryConfig.DRAG_SLAM_DAMAGE, false);
		ground(p, t.position(), SentryConfig.DRAG_SLAM_RADIUS, SentryConfig.DRAG_PATH_DAMAGE, t);
		if (!t.isAlive()) {
			SentryMoves.disintegrate(p.serverLevel(), t);
		}
	}

	/** Too big to drag: hammered into the ground where it stands. */
	private static void bossSlam(ServerPlayer p, Run r, LivingEntity t) {
		anim(p, SentryAnim.SLAM);
		end(p, r, Vec3.ZERO);
		firmHit(p, t, SentryConfig.DRAG_BOSS_DAMAGE);
		AbilityHelpers.applyControl(t, MobEffects.MOVEMENT_SLOWDOWN, SentryConfig.HURL_BOSS_SLOW_TICKS, 2);
		ground(p, t.position(), SentryConfig.DRAG_SLAM_RADIUS, SentryConfig.DRAG_PATH_DAMAGE, t);
	}

	// ---------------------------------------------------------------- X in the air: Comet

	static boolean comet(ServerPlayer p) {
		Run r = run(p);
		if (r.act != null || !pay(p, SentryConfig.COMET_COST, SentryConfig.COMET_VOID)) {
			return false;
		}
		Act a = new Act(Kind.COMET, p, p.getLookAngle());
		begin(p, r, a);
		anim(p, SentryAnim.COMET);
		ServerLevel level = p.serverLevel();
		SentryFx.send(level, SentryFxPayload.RAM, p.position(), 1.6f, SentryConfig.COMET_TICKS + 4, null, p.getId());
		SentryFx.send(level, SentryFxPayload.BOOM, p.position().add(0, 1.0, 0), 3f, 10, p.position().add(0, 1.0, 0).add(a.dir), p.getId());
		Sentry.sound(p, SoundEvents.WARDEN_SONIC_BOOM, 0.7f, 1.4f);
		Sentry.sound(p, SoundEvents.FIREWORK_ROCKET_LAUNCH, 1.0f, 0.6f);
		return true;
	}

	private static void tickComet(ServerPlayer p, Run r, Act a, long now) {
		ServerLevel level = p.serverLevel();
		Vec3 mid = p.position().add(0, 0.9, 0), moved = p.position().subtract(a.last);
		a.dir = a.dir.scale(0.85).add(p.getLookAngle().scale(0.15)).normalize();
		// (swept: he covers more ground in a tick than he is wide)
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().expandTowards(moved.scale(-1)).expandTowards(a.dir).inflate(1.3),
				x -> !a.hit.contains(x.getId()) && Sentry.areaVictim(p, x))) {
			a.hit.add(e.getId());
			Sentry.hit(p, e, SentryConfig.COMET_DAMAGE, false);
			burst(level, centre(e), 1.2f);
			Sentry.sound(p, SoundEvents.PLAYER_ATTACK_STRONG, 1.0f, 0.7f);
			if (light(e)) {
				Vec3 off = centre(e).subtract(mid);
				off = off.subtract(a.dir.scale(off.dot(a.dir)));
				off = off.lengthSqr() < 0.01 ? new Vec3(-a.dir.z, 0, a.dir.x) : off.normalize();
				AbilityHelpers.push(e, off.scale(1.0).add(a.dir.scale(1.0)).add(0, 0.45, 0));
			}
		}
		a.last = p.position();
		boolean wall = level.clip(new ClipContext(mid, mid.add(a.dir.scale(SentryConfig.COMET_SPEED + 0.6)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p))
				.getType() != HitResult.Type.MISS;
		if (wall || now - a.start >= SentryConfig.COMET_TICKS) {
			endAnim(p, SentryAnim.COMET);
			end(p, r, wall ? Vec3.ZERO : a.dir.scale(0.6));
			return;
		}
		AbilityHelpers.launchSelf(p, a.dir.scale(SentryConfig.COMET_SPEED));
	}

	// ---------------------------------------------------------------- Hold C: Golden Cyclone

	static boolean cyclone(ServerPlayer p) {
		LivingEntity t = aimed(p, SentryConfig.CYCLONE_REACH, 60);
		if (t == null) {
			noTarget(p);
			return false;
		}
		if (!pay(p, SentryConfig.CYCLONE_COST, SentryConfig.CYCLONE_VOID)) {
			return false;
		}
		Act a = new Act(Kind.CYCLONE, p, flat(p));
		a.target = t.getId();
		begin(p, run(p), a);
		if (canHold(p, t)) {
			take(p, a, t, SentryAnim.CYCLONE);
		} else {
			anim(p, SentryAnim.CYCLONE); // too big to swing: he is the storm, right beside it
		}
		SentryFx.send(p.serverLevel(), SentryFxPayload.CYCLONE, p.position(), (float) SentryConfig.CYCLONE_RADIUS, SentryConfig.CYCLONE_TICKS + 2, null, p.getId());
		Sentry.sound(p, SoundEvents.BREEZE_WIND_CHARGE_BURST, 1.0f, 0.8f);
		return true;
	}

	private static void tickCyclone(ServerPlayer p, Run r, Act a, long now) {
		long age = now - a.start;
		if (!(p.level().getEntity(a.target) instanceof LivingEntity t) || !t.isAlive()) {
			endAnim(p, SentryAnim.CYCLONE);
			end(p, r, null);
			return;
		}
		Vec3 v = p.getDeltaMovement();
		AbilityHelpers.launchSelf(p, new Vec3(v.x * 0.4, Sentry.selfFlying(p) ? 0 : Math.min(0, v.y), v.z * 0.4));
		if (a.held) {
			carry(p, t, SentryAnim.CYCLONE, age + 1);
		}
		if (age > 2 && age % SentryConfig.CYCLONE_INTERVAL == 0) {
			ServerLevel level = p.serverLevel();
			if (a.held) {
				Sentry.hit(p, t, SentryConfig.CYCLONE_HELD_DAMAGE, false);
			}
			double rr = SentryConfig.CYCLONE_RADIUS;
			for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(rr, 1.0, rr),
					x -> !(a.held && x == t) && Sentry.areaVictim(p, x) && x.distanceToSqr(p) <= (rr + x.getBbWidth() * 0.5) * (rr + x.getBbWidth() * 0.5))) {
				firmHit(p, e, SentryConfig.CYCLONE_DAMAGE);
				burst(level, centre(e), 0.7f);
				if (light(e)) { // carried round with the spin
					Vec3 out = e.position().subtract(p.position()).multiply(1, 0, 1);
					out = out.lengthSqr() < 0.01 ? a.dir : out.normalize();
					AbilityHelpers.push(e, new Vec3(-out.z, 0, out.x).scale(0.45).add(out.scale(0.12)).add(0, 0.2, 0));
				}
			}
			Sentry.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0f, 0.7f + 0.01f * age);
		}
		if (age < SentryConfig.CYCLONE_TICKS && (a.keyDown || age < SentryConfig.CYCLONE_MIN_TICKS)) {
			return;
		}
		boolean had = a.held;
		if (had) { // let go in front of him, along his look
			Vec3 at = fit(p, t, p.position().add(flat(p).scale(1.4)).add(0, 0.5, 0));
			t.teleportTo(at.x, at.y, at.z);
		}
		anim(p, SentryAnim.THROW);
		end(p, r, null);
		firmHit(p, t, had ? SentryConfig.CYCLONE_THROW_DAMAGE : SentryConfig.CYCLONE_BOSS_DAMAGE);
		burst(p.serverLevel(), centre(t), 1.4f);
		if (had && t.isAlive()) {
			t.setDeltaMovement(p.getLookAngle().scale(SentryConfig.CYCLONE_THROW_SPEED).add(0, 0.3, 0));
			t.hurtMarked = true;
			SentryMoves.trackLaunch(p, t);
		}
		Sentry.sound(p, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.1f, 0.6f);
		Sentry.sound(p, SoundEvents.FIREWORK_ROCKET_LAUNCH, 1.0f, 0.7f);
	}

	// ---------------------------------------------------------------- Tap G: Photon Blasts

	static boolean photonBlast(ServerPlayer p) {
		if (!pay(p, SentryConfig.BLAST_COST, SentryConfig.BLAST_VOID)) {
			return false;
		}
		Run r = run(p);
		ServerLevel level = p.serverLevel();
		boolean left = r.leftHand;
		r.leftHand = !left;
		Vec3 look = p.getLookAngle(), eye = p.getEyePosition(), end = eye.add(look.scale(SentryConfig.BLAST_RANGE));
		BlockHitResult bh = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		Vec3 aim = bh.getType() == HitResult.Type.MISS ? end : bh.getLocation();
		Vec3 right = Vec3.directionFromRotation(0f, p.getYRot() + 90f);
		Vec3 from = eye.add(look.scale(0.5)).add(right.scale(left ? -0.32 : 0.32)).add(0, -0.3, 0);
		if (level.clip(new ClipContext(eye, from, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() != HitResult.Type.MISS) {
			from = eye;
		}
		Vec3 way = aim.subtract(from);
		int ticks = Math.max(1, (int) Math.ceil(way.length() / SentryConfig.BLAST_SPEED));
		int id = nextBolt = (nextBolt + 1) % 1_000_000;
		r.bolts.add(new Bolt(id, from, way.normalize(), level.getGameTime() + ticks));
		anim(p, left ? SentryAnim.BLAST_L : SentryAnim.BLAST_R);
		SentryFx.send(level, SentryFxPayload.BLAST, from, id, ticks, aim, p.getId());
		Sentry.sound(p, SoundEvents.FIREWORK_ROCKET_BLAST, 0.7f, 1.7f + 0.2f * p.getRandom().nextFloat());
		Sentry.sound(p, SoundEvents.AMETHYST_BLOCK_HIT, 0.8f, 1.6f);
		return true;
	}

	private static void tickBolts(ServerPlayer p, Run r, long now) {
		for (Bolt b : List.copyOf(r.bolts)) {
			Vec3 to = b.at.add(b.dir.scale(SentryConfig.BLAST_SPEED));
			HitResult wall = p.level().clip(new ClipContext(b.at, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
			if (wall.getType() != HitResult.Type.MISS) {
				to = wall.getLocation();
			}
			LivingEntity best = null;
			Vec3 at = null;
			for (LivingEntity e : p.serverLevel().getEntitiesOfClass(LivingEntity.class, new AABB(b.at, to).inflate(0.6), x -> Sentry.areaVictim(p, x))) {
				AABB box = e.getBoundingBox().inflate(0.3);
				Vec3 h = box.contains(b.at) ? b.at : box.clip(b.at, to).orElse(null);
				if (h != null && (at == null || h.distanceToSqr(b.at) < at.distanceToSqr(b.at))) {
					best = e;
					at = h;
				}
			}
			if (best == null && wall.getType() == HitResult.Type.MISS && now < b.until) {
				b.at = to;
				continue;
			}
			r.bolts.remove(b);
			at = at == null ? to : at;
			SentryFx.send(p.serverLevel(), SentryFxPayload.BLAST_HIT, at, (float) SentryConfig.BLAST_RADIUS, 10, new Vec3(b.id, 0, 0), p.getId());
			p.level().playSound(null, at.x, at.y, at.z, SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, 0.8f, 1.1f);
			if (best != null) {
				Sentry.hit(p, best, SentryConfig.BLAST_DAMAGE, false);
				if (light(best)) {
					AbilityHelpers.push(best, b.dir.scale(0.25));
				}
			}
			double rr = SentryConfig.BLAST_RADIUS;
			Vec3 c = at;
			LivingEntity hit = best;
			for (LivingEntity e : p.serverLevel().getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(rr),
					x -> x != hit && Sentry.areaVictim(p, x) && x.getBoundingBox().distanceToSqr(c) <= rr * rr)) {
				Sentry.hit(p, e, SentryConfig.BLAST_SPLASH_DAMAGE, false);
			}
		}
	}

	// ---------------------------------------------------------------- Tap Shift+G: Light Lances

	/** Whom the lances pick: what he looks at, then the enemies in front of him nearest his look (automatic, so only threats). */
	private static List<LivingEntity> lanceTargets(ServerPlayer p) {
		double range = SentryConfig.LANCE_RANGE;
		Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
		List<LivingEntity> out = new ArrayList<>();
		LivingEntity aimed = SentryMoves.target(p, range);
		if (aimed != null && Sentry.areaVictim(p, aimed)) {
			out.add(aimed);
		}
		HeroTargets.hostiles(p.level(), p, p.getBoundingBox().inflate(range)).stream()
				.filter(e -> e != aimed && Sentry.areaVictim(p, e) && e.distanceTo(p) <= range && centre(e).subtract(eye).normalize().dot(look) > 0.35 && p.hasLineOfSight(e))
				.sorted(Comparator.comparingDouble(e -> -centre(e).subtract(eye).normalize().dot(look))).limit(SentryConfig.LANCES).forEach(out::add);
		return out.size() > SentryConfig.LANCES ? out.subList(0, SentryConfig.LANCES) : out;
	}

	static boolean lightLances(ServerPlayer p) {
		List<LivingEntity> targets = lanceTargets(p);
		if (targets.isEmpty()) {
			noTarget(p);
			return false;
		}
		if (!pay(p, SentryConfig.LANCE_COST, SentryConfig.LANCE_VOID)) {
			return false;
		}
		Run r = run(p);
		long now = p.level().getGameTime();
		for (int i = 0; i < SentryConfig.LANCES; i++) {
			r.lances.add(new Lance(i, targets.get(i % targets.size()).getId(), now + SentryConfig.LANCE_FORM_TICKS + i * SentryConfig.LANCE_GAP, false));
		}
		anim(p, SentryAnim.LANCES);
		SentryFx.send(p.serverLevel(), SentryFxPayload.LANCES, p.position(), SentryConfig.LANCES,
				SentryConfig.LANCE_FORM_TICKS + SentryConfig.LANCES * SentryConfig.LANCE_GAP, null, p.getId());
		Sentry.sound(p, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.2f, 1.5f);
		Sentry.sound(p, SoundEvents.BEACON_POWER_SELECT, 0.6f, 1.9f);
		return true;
	}

	/** Where lance {@code i} stands behind him: a fan over his shoulders. Client-safe (both draw and send from here). */
	public static Vec3 lanceSpot(Vec3 foot, float bodyYaw, int i) {
		Vec3 back = Vec3.directionFromRotation(0f, bodyYaw + 180f), side = Vec3.directionFromRotation(0f, bodyYaw + 90f);
		double a = Math.toRadians(-75 + 150.0 * i / (SentryConfig.LANCES - 1));
		return foot.add(0, 1.55, 0).add(back.scale(0.75)).add(side.scale(Math.sin(a) * 1.45)).add(0, Math.cos(a) * 1.15, 0);
	}

	private static void tickLances(ServerPlayer p, Run r, long now) {
		List<Lance> fly = new ArrayList<>();
		for (Lance l : List.copyOf(r.lances)) {
			if (now < l.when) {
				continue;
			}
			r.lances.remove(l);
			ServerLevel level = p.serverLevel();
			LivingEntity t = level.getEntity(l.target) instanceof LivingEntity e && Sentry.areaVictim(p, e) ? e : null;
			if (!l.flying) {
				if (t == null) { // its target is gone: another one
					List<LivingEntity> left = lanceTargets(p);
					t = left.isEmpty() ? null : left.get(l.index % left.size());
				}
				Vec3 from = lanceSpot(p.position(), p.getYRot(), l.index);
				Vec3 to = t != null ? centre(t) : p.getEyePosition().add(p.getLookAngle().scale(SentryConfig.LANCE_RANGE));
				int ticks = Math.max(3, Math.min(14, (int) Math.ceil(from.distanceTo(to) / SentryConfig.LANCE_SPEED)));
				if (t != null) {
					fly.add(new Lance(l.index, t.getId(), now + ticks, true));
				}
				SentryFx.send(level, SentryFxPayload.LANCE_FLY, from, l.index, ticks, to, t == null ? -1 : t.getId());
				Sentry.sound(p, SoundEvents.TRIDENT_THROW, 0.9f, 1.5f);
			} else if (t != null && t.distanceTo(p) <= SentryConfig.LANCE_RANGE * 1.6) {
				Sentry.hit(p, t, SentryConfig.LANCE_DAMAGE, false);
				burst(level, centre(t), 0.9f);
				level.playSound(null, t.getX(), t.getY(), t.getZ(), SoundEvents.TRIDENT_HIT, SoundSource.PLAYERS, 0.9f, 1.4f);
			}
		}
		r.lances.addAll(fly);
	}

	/** How many lances still stand or fly (tests). */
	public static int lances(Player p) {
		Run r = RUNS.get(p.getUUID());
		return r == null ? 0 : r.lances.size();
	}

	// ---------------------------------------------------------------- Hold Z: Solar Storm

	/** The ground he looks at, within the storm's reach. */
	private static Vec3 stormSpot(ServerPlayer p) {
		Vec3 eye = p.getEyePosition(), end = eye.add(p.getLookAngle().scale(SentryConfig.STORM_RANGE));
		BlockHitResult bh = p.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		Vec3 at = bh.getType() == HitResult.Type.MISS ? end : bh.getLocation().subtract(p.getLookAngle().scale(0.3));
		return floor(p, at, 40);
	}

	private static Vec3 floor(ServerPlayer p, Vec3 at, double down) {
		BlockHitResult g = p.level().clip(new ClipContext(at, at.add(0, -down, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, p));
		return g.getType() == HitResult.Type.MISS ? at : g.getLocation();
	}

	static boolean solarStorm(ServerPlayer p) {
		Run r = run(p);
		if (r.storm != 0L || !pay(p, SentryConfig.STORM_COST, SentryConfig.STORM_VOID)) {
			return false;
		}
		r.storm = Math.max(1L, p.level().getGameTime());
		r.stormAt = stormSpot(p);
		r.stormHit.clear();
		anim(p, SentryAnim.STORM);
		Sentry.sound(p, SoundEvents.BEACON_ACTIVATE, 1.4f, 1.3f);
		return true;
	}

	/** The storm's middle right now, or null (tests). */
	public static Vec3 stormAt(Player p) {
		Run r = RUNS.get(p.getUUID());
		return r == null || r.storm == 0L ? null : r.stormAt;
	}

	private static void tickStorm(ServerPlayer p, Run r, long now) {
		long age = now - r.storm;
		if (age > SentryConfig.STORM_TICKS) {
			r.storm = 0L;
			return;
		}
		ServerLevel level = p.serverLevel();
		Vec3 to = stormSpot(p).subtract(r.stormAt);
		double far = to.length();
		r.stormAt = far <= SentryConfig.STORM_DRIFT ? r.stormAt.add(to) : r.stormAt.add(to.scale(SentryConfig.STORM_DRIFT / far));
		double radius = SentryConfig.STORM_RADIUS;
		if (age % 5 == 0 && age < SentryConfig.STORM_TICKS - 3) {
			SentryFx.send(level, SentryFxPayload.STORM_AREA, r.stormAt.add(0, 0.06, 0), (float) radius, 9);
		}
		if (age < SentryConfig.STORM_DELAY || age % SentryConfig.STORM_INTERVAL != 0) {
			return;
		}
		// one beam onto whoever has waited longest, and one anywhere
		Vec3 c = r.stormAt;
		LivingEntity due = level.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(radius, 6, radius),
				e -> Sentry.areaVictim(p, e) && e.position().subtract(c).horizontalDistanceSqr() <= radius * radius
						&& now - r.stormHit.getOrDefault(e.getId(), -1000L) >= SentryConfig.STORM_REPEAT).stream()
				.min(Comparator.comparingLong(e -> r.stormHit.getOrDefault(e.getId(), -1000L))).orElse(null);
		if (due != null) {
			beam(p, r, due.position(), now);
		}
		double a = p.getRandom().nextDouble() * Math.PI * 2, d = Math.sqrt(p.getRandom().nextDouble()) * radius;
		beam(p, r, floor(p, c.add(Math.cos(a) * d, 4, Math.sin(a) * d), 12), now);
	}

	/** One beam of sunlight comes down on {@code at} (from under the roof, where there is one). */
	private static void beam(ServerPlayer p, Run r, Vec3 at, long now) {
		ServerLevel level = p.serverLevel();
		Vec3 up = at.add(0, 26, 0);
		BlockHitResult roof = level.clip(new ClipContext(at.add(0, 0.5, 0), up, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		SentryFx.send(level, SentryFxPayload.SUNBEAM, at, (float) SentryConfig.STORM_BEAM_RADIUS, 12, roof.getType() == HitResult.Type.MISS ? up : roof.getLocation(), -1);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, 0.8f, 0.9f + 0.4f * p.getRandom().nextFloat());
		double rr = SentryConfig.STORM_BEAM_RADIUS;
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(rr, 2.5, rr), e -> Sentry.areaVictim(p, e)
				&& now - r.stormHit.getOrDefault(e.getId(), -1000L) >= SentryConfig.STORM_REPEAT)) {
			r.stormHit.put(e.getId(), now);
			Sentry.hit(p, e, SentryConfig.STORM_DAMAGE, false);
			e.igniteForSeconds(2f);
		}
	}

	// ---------------------------------------------------------------- Hold Shift+G: Light and Shadow

	static boolean lightAndShadow(ServerPlayer p) {
		Run r = run(p);
		LivingEntity t = aimed(p, SentryConfig.TWIN_RANGE, 12);
		Vec3 at;
		if (t != null) {
			at = floor(p, t.position().add(0, 0.2, 0), 4); // (one flying high: the ring hangs under its feet)
		} else {
			Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
			BlockHitResult bh = p.level().clip(new ClipContext(eye, eye.add(look.scale(SentryConfig.TWIN_RANGE)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
			if (bh.getType() == HitResult.Type.MISS) {
				noTarget(p);
				return false;
			}
			at = floor(p, bh.getLocation().subtract(look.scale(0.3)), 6);
		}
		if (r.twin != 0L || !pay(p, SentryConfig.TWIN_COST, SentryConfig.TWIN_VOID)) {
			return false;
		}
		r.twin = Math.max(1L, p.level().getGameTime());
		r.twinAt = at;
		anim(p, SentryAnim.TWIN);
		SentryFx.send(p.serverLevel(), SentryFxPayload.TWIN, p.position(), (float) SentryConfig.TWIN_RADIUS, SentryConfig.TWIN_HIT_TICKS, at, p.getId());
		Sentry.sound(p, SoundEvents.BEACON_POWER_SELECT, 1.0f, 1.5f);
		Sentry.sound(p, SoundEvents.WARDEN_HEARTBEAT, 1.2f, 0.8f);
		return true;
	}

	/** The marked spot, or null (tests). */
	public static Vec3 twinAt(Player p) {
		Run r = RUNS.get(p.getUUID());
		return r == null || r.twin == 0L ? null : r.twinAt;
	}

	/**
	 * Where the double of light ({@code side} 1) or of shadow (-1) has its feet, {@code age} ticks in: out of him in an arc to its own side
	 * of the spot, a moment in the air there, then down onto it. The clients draw them there; the server only needs the end.
	 */
	public static Vec3 twinSpot(Vec3 from, Vec3 spot, int side, float age) {
		Vec3 way = new Vec3(spot.x - from.x, 0, spot.z - from.z);
		way = way.lengthSqr() < 0.04 ? new Vec3(0, 0, 1) : way.normalize();
		Vec3 stand = spot.add(new Vec3(-way.z, 0, way.x).scale(side * 6.0)).add(0, 3.4, 0);
		if (age <= SentryConfig.TWIN_OUT_TICKS) {
			double k = Math.max(0f, age) / SentryConfig.TWIN_OUT_TICKS;
			k = 1 - (1 - k) * (1 - k);
			Vec3 over = from.lerp(stand, 0.5).add(new Vec3(-way.z, 0, way.x).scale(side * 3.0)).add(0, 2.5, 0);
			return from.lerp(over, k).lerp(over.lerp(stand, k), k);
		}
		if (age <= SentryConfig.TWIN_DIVE_TICKS) {
			double k = (age - SentryConfig.TWIN_OUT_TICKS) / (double) (SentryConfig.TWIN_DIVE_TICKS - SentryConfig.TWIN_OUT_TICKS);
			return stand.add(stand.subtract(spot).multiply(1, 0.4, 1).scale(0.12 * k * k)); // drawing back for it
		}
		double k = Math.min(1.0, (age - SentryConfig.TWIN_DIVE_TICKS) / (double) (SentryConfig.TWIN_HIT_TICKS - SentryConfig.TWIN_DIVE_TICKS));
		return stand.add(stand.subtract(spot).multiply(1, 0.4, 1).scale(0.12)).lerp(spot, k * k);
	}

	private static void tickTwin(ServerPlayer p, Run r, long now) {
		long age = now - r.twin;
		ServerLevel level = p.serverLevel();
		Vec3 at = r.twinAt;
		if (age == SentryConfig.TWIN_DIVE_TICKS) {
			level.playSound(null, at.x, at.y, at.z, SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 1.6f, 0.6f);
		}
		if (age < SentryConfig.TWIN_HIT_TICKS) {
			return;
		}
		r.twin = 0L;
		double radius = SentryConfig.TWIN_RADIUS;
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(radius, 3, radius),
				x -> Sentry.areaVictim(p, x) && x.position().subtract(at).horizontalDistanceSqr() <= radius * radius)) {
			Vec3 was = e.getDeltaMovement();
			if (e instanceof Player) { // (a player's hit window would swallow the second blow)
				Sentry.hit(p, e, Math.min(2f * SentryConfig.TWIN_DAMAGE, e.getMaxHealth() * SentryConfig.TWIN_PLAYER_SHARE / Sentry.temptation(p)), false);
			} else {
				Sentry.hit(p, e, SentryConfig.TWIN_DAMAGE, false);
				Sentry.hit(p, e, SentryConfig.TWIN_DAMAGE, true);
			}
			if (!e.isAlive()) {
				SentryMoves.disintegrate(level, e);
			} else if (light(e)) {
				AbilityHelpers.knockbackFrom(e, at, 0.5);
				AbilityHelpers.push(e, new Vec3(0, 0.55, 0));
			} else {
				e.setDeltaMovement(was);
			}
		}
		SentryFx.send(level, SentryFxPayload.TWIN_HIT, at, (float) radius, 18, at, p.getId());
		KryptonianCombat.shake(level, at, 0.6f, 12, 20);
		KryptonianCombat.crater(p, at.add(0, -0.5, 0), 1.6, SentryConfig.SLAM_CRATER_BLOCKS);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 1.2f, 0.8f);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 0.5f, 1.5f);
	}

	// ---------------------------------------------------------------- tick

	static void tick(ServerPlayer p) {
		Run r = RUNS.get(p.getUUID());
		SentryState s = Sentry.state(p);
		if (r == null) {
			if (s.strikesRunning() && s.anim != SentryAnim.NONE && p.level().getGameTime() - s.animAt > SentryAnim.length(s.anim)) {
				stop(p);
			}
			return;
		}
		var here = p.level().dimension();
		if (r.world == null) {
			r.world = here;
		}
		Act a = r.act;
		if (!p.isAlive() || p.isSpectator() || p.isSleeping() || PowersOff.off(p) || r.world != here || a != null && (p.isPassenger() || p.position().distanceTo(a.last) > 16)) {
			stop(p);
			return;
		}
		long now = p.level().getGameTime();
		if (r.slot != null && now - r.pressed >= holdTicks(r.slot)) {
			decide(p);
			if (RUNS.get(p.getUUID()) != r) {
				return; // (the Void took him for it)
			}
		}
		s = Sentry.state(p);
		if (s.chargeStart != 0L) {
			long age = now - s.chargeStart;
			if (age == SentryConfig.BREAKER_FULL_TICKS) {
				Sentry.sound(p, SoundEvents.BEACON_POWER_SELECT, 1.0f, 2.0f);
			} else if (age % 10 == 0) {
				Sentry.sound(p, SoundEvents.BEACON_AMBIENT, 0.7f, 1.2f + Math.min(0.8f, age * 0.02f));
			}
			if (age >= SentryConfig.BREAKER_MAX_TICKS) {
				breaker(p);
			}
		}
		if (r.lunge != null) {
			tickLunge(p, r, now);
		}
		if (!r.spikes.isEmpty()) {
			tickSpikes(p, r, now);
		}
		if (!r.bolts.isEmpty()) {
			tickBolts(p, r, now);
		}
		if (!r.lances.isEmpty()) {
			tickLances(p, r, now);
		}
		if (r.storm != 0L) {
			tickStorm(p, r, now);
		}
		if (r.twin != 0L) {
			tickTwin(p, r, now);
		}
		a = r.act;
		if (a != null) {
			p.resetFallDistance();
			Vec3 before = p.position();
			switch (a.kind) {
				case CHASE -> tickChase(p, r, a, now);
				case DRAG -> tickDrag(p, r, a, now);
				case COMET -> tickComet(p, r, a, now);
				case CYCLONE -> tickCyclone(p, r, a, now);
			}
			a.last = before;
		}
	}
}
