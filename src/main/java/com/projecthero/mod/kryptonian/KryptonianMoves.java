package com.projecthero.mod.kryptonian;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.hero.power.AbilityHelpers;
import com.projecthero.mod.hero.power.p04.SuperSpeedTimeSlow;
import com.projecthero.mod.kryptonian.data.KryptonianState;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * The Kryptonian's v0.18.11 moves (the user's revamp: "make him have more moves basically and also make him more fun"):
 * <ul>
 *   <li><b>R</b>: tap for a four-blow combo ending in an uppercut; hold for a charged punch. The two never both fire: a tap is
 *       read when the key comes up, a hold once it has been down {@link KryptonianConfig#CHARGE_TAP_TICKS} ticks.</li>
 *   <li><b>In flight</b>: R a flying punch, C fast passes through everything near.</li>
 *   <li><b>V held</b>: Super Speed, the shared per-dimension time slow ({@link SuperSpeedTimeSlow}) for 5 s. A tap is X-Ray Vision.</li>
 *   <li><b>Holding someone</b> (Shift+V): R pummels, G burns its face, X flies it up and slams it down. The first blow starts a
 *       clock ({@link KryptonianConfig#GRAB_FIGHT_TICKS}); a held player can also tap Sneak to break out at any time.</li>
 * </ul>
 * Every move pays through {@link KryptonianAbilities#begin}, so kryptonite, the Solar Flare burn-out, cooldowns and an empty bar stop
 * them all; {@link KryptonianAbilities#clear} ends them on death, logout and world change.
 */
public final class KryptonianMoves {
	private static final class Combo {
		int step;
		long lastBlow;
		boolean queued;
	}

	private static final class FlyPunch {
		final long start;
		final int targetId;
		Vec3 dir;
		Vec3 last;
		double travelled;
		int stalled;

		FlyPunch(long start, int targetId, Vec3 dir, Vec3 last) {
			this.start = start;
			this.targetId = targetId;
			this.dir = dir;
			this.last = last;
		}
	}

	private static final class Passes {
		final long start;
		final List<Integer> targets;
		int done;
		int targetId = -1;
		long passStart;
		boolean struck;
		Vec3 dir = Vec3.ZERO;

		Passes(long start, List<Integer> targets) {
			this.start = start;
			this.targets = targets;
		}
	}

	private static final Map<UUID, Combo> COMBOS = new ConcurrentHashMap<>();
	/** Game time R / V went down, while it is still an open question whether it is a tap or a hold. */
	private static final Map<UUID, Long> PUNCH_HELD = new ConcurrentHashMap<>();
	private static final Map<UUID, Long> SIGHT_HELD = new ConcurrentHashMap<>();
	private static final Map<UUID, FlyPunch> FLY_PUNCHES = new ConcurrentHashMap<>();
	private static final Map<UUID, Passes> PASSES = new ConcurrentHashMap<>();

	private KryptonianMoves() {
	}

	static void clearSessionState() {
		COMBOS.clear();
		PUNCH_HELD.clear();
		SIGHT_HELD.clear();
		FLY_PUNCHES.clear();
		PASSES.clear();
	}

	/** Everything here ends (death, logout, world change, kryptonite, burn-out). The hold itself is {@link #endHold}'s. */
	static void clear(ServerPlayer p) {
		UUID id = p.getUUID();
		COMBOS.remove(id);
		PUNCH_HELD.remove(id);
		SIGHT_HELD.remove(id);
		FLY_PUNCHES.remove(id);
		PASSES.remove(id);
		KryptonianState s = Kryptonian.state(p);
		if (s.superSpeedEnds != 0L) {
			endSuperSpeed(p);
		}
		s = Kryptonian.state(p);
		if (s.chargeKind != KryptonianState.CHARGE_NONE) {
			setCharge(p, KryptonianState.CHARGE_NONE);
		}
	}

	static boolean running(ServerPlayer p, String id, KryptonianAbilities.Grab g) {
		UUID u = p.getUUID();
		return switch (id) {
			case KryptonianAbilities.CHARGED_PUNCH -> PUNCH_HELD.containsKey(u);
			case KryptonianAbilities.FLYING_PUNCH -> FLY_PUNCHES.containsKey(u);
			case KryptonianAbilities.AIR_PASSES -> PASSES.containsKey(u);
			case KryptonianAbilities.SUPER_SPEED -> Kryptonian.state(p).superSpeedEnds != 0L;
			case KryptonianAbilities.PUMMEL -> g != null && g.pummelling;
			case KryptonianAbilities.FACE_BLAST -> faceBlasting(g);
			case KryptonianAbilities.CARRY_SLAM -> g != null && g.slam != 0;
			default -> false;
		};
	}

	/** A move is flying his body: no other key does anything until it is over. */
	static boolean busy(ServerPlayer p) {
		KryptonianAbilities.Grab g = KryptonianAbilities.grab(p);
		return FLY_PUNCHES.containsKey(p.getUUID()) || PASSES.containsKey(p.getUUID()) || g != null && g.slam != 0;
	}

	private static ServerLevel level(ServerPlayer p) {
		return (ServerLevel) p.level();
	}

	private static Vec3 middle(Entity e) {
		return e.position().add(0, e.getBbHeight() * 0.5, 0);
	}

	private static void sound(ServerLevel level, Vec3 at, net.minecraft.sounds.SoundEvent sound, float volume, float pitch) {
		level.playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch);
	}

	static void setCharge(ServerPlayer p, int kind) {
		KryptonianState n = Kryptonian.state(p).copy();
		n.chargeKind = kind;
		n.chargeStart = kind == KryptonianState.CHARGE_NONE ? 0L : p.level().getGameTime();
		Kryptonian.save(p, n);
	}

	static void setHeld(ServerPlayer p, int entityId, long ends) {
		KryptonianState s = Kryptonian.state(p);
		if (s.heldId != entityId || s.grabEnds != ends) {
			KryptonianState n = s.copy();
			n.heldId = entityId;
			n.heldChunk = false;
			n.grabEnds = ends;
			Kryptonian.save(p, n);
		}
	}

	// ---------------------------------------------------------------- R: tap or hold

	static void pressPunch(ServerPlayer p) {
		KryptonianAbilities.Grab g = KryptonianAbilities.grab(p);
		if (g != null) {
			g.pummelling = true;
			return;
		}
		if (KryptonianFeats.hasChunk(p)) {
			KryptonianFeats.throwChunk(p);
			return;
		}
		if (Kryptonian.heatVisionActive(p)) {
			KryptonianFeats.sweep(p); // R while the beams burn
			return;
		}
		if (Kryptonian.isFlying(p)) {
			flyingPunch(p);
			return;
		}
		if (!Kryptonian.canAct(p)) {
			return;
		}
		PUNCH_HELD.put(p.getUUID(), p.level().getGameTime());
		setCharge(p, KryptonianState.CHARGE_PUNCH);
	}

	static void releasePunch(ServerPlayer p) {
		KryptonianAbilities.Grab g = KryptonianAbilities.grab(p);
		if (g != null) {
			g.pummelling = false;
		}
		Long since = PUNCH_HELD.remove(p.getUUID());
		if (since == null) {
			return;
		}
		setCharge(p, KryptonianState.CHARGE_NONE);
		long held = p.level().getGameTime() - since;
		if (held < KryptonianConfig.CHARGE_TAP_TICKS) {
			combo(p);
		} else {
			chargedPunch(p, (held - KryptonianConfig.CHARGE_TAP_TICKS)
					/ (float) (KryptonianConfig.CHARGE_FULL_TICKS - KryptonianConfig.CHARGE_TAP_TICKS));
		}
	}

	private static void tickPunchHeld(ServerPlayer p, long since, long now) {
		long held = now - since;
		if (!Kryptonian.empowered(p) || KryptonianAbilities.holding(p)) {
			PUNCH_HELD.remove(p.getUUID());
			setCharge(p, KryptonianState.CHARGE_NONE);
			return;
		}
		if (held >= KryptonianConfig.CHARGE_MAX_TICKS) {
			releasePunch(p);
			return;
		}
		if (held < KryptonianConfig.CHARGE_TAP_TICKS) {
			return;
		}
		ServerLevel level = level(p);
		if (held == KryptonianConfig.CHARGE_TAP_TICKS) {
			sound(level, p.position(), SoundEvents.BEACON_AMBIENT, 1.0f, 1.6f);
		} else if (held == KryptonianConfig.CHARGE_FULL_TICKS) {
			sound(level, p.position(), SoundEvents.PLAYER_ATTACK_CRIT, 1.0f, 0.6f); // ready
			KryptonianCombat.ring(level, ParticleTypes.CLOUD, p.position().add(0, 0.15, 0), 1.2, 14);
		}
		if (held % 3 == 0) {
			// sunlight gathers in the drawn-back fist
			Vec3 look = Vec3.directionFromRotation(0, p.getYRot());
			Vec3 right = new Vec3(-look.z, 0, look.x).scale(p.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT ? 0.5 : -0.5);
			Vec3 fist = p.position().add(0, 1.05, 0).add(right).subtract(look.scale(0.35));
			level.sendParticles(Kryptonian.SUN_GOLD, fist.x, fist.y, fist.z, held >= KryptonianConfig.CHARGE_FULL_TICKS ? 4 : 2, 0.15, 0.15, 0.15, 0.0);
		}
	}

	// ---------------------------------------------------------------- R (tap): the combo

	/** The next blow: paid for with the first one; a tap too soon after the last blow is remembered and lands on time. */
	static void combo(ServerPlayer p) {
		if (!Kryptonian.canAct(p)) {
			return;
		}
		long now = p.level().getGameTime();
		Combo c = COMBOS.get(p.getUUID());
		if (c == null) {
			if (!KryptonianAbilities.begin(p, KryptonianAbilities.PUNCH, KryptonianConfig.PUNCH_COST)) {
				return;
			}
			c = new Combo();
			COMBOS.put(p.getUUID(), c);
		} else if (now - c.lastBlow < KryptonianConfig.COMBO_GAP) {
			c.queued = true;
			return;
		}
		blow(p, c, now);
	}

	private static void tickCombo(ServerPlayer p, Combo c, long now) {
		if (c.queued && now - c.lastBlow >= KryptonianConfig.COMBO_GAP) {
			blow(p, c, now);
		} else if (now - c.lastBlow > KryptonianConfig.COMBO_WINDOW && !PUNCH_HELD.containsKey(p.getUUID())) {
			COMBOS.remove(p.getUUID());
			KryptonianAbilities.cooldown(p, KryptonianAbilities.PUNCH, KryptonianConfig.COMBO_LAPSE_COOLDOWN * c.step);
		}
	}

	/** What a blow is aimed at: the creature under the crosshair, or the nearest one just in front. */
	private static LivingEntity aimed(ServerPlayer p, double range, double degrees) {
		LivingEntity t = AbilityHelpers.raycastEntity(p, range);
		if (t != null && KryptonianCombat.isTarget(p, t) && !KryptonianAbilities.isCarriedBy(p, t)) {
			return t;
		}
		LivingEntity best = null;
		for (LivingEntity e : KryptonianCombat.cone(p, p.getEyePosition(), p.getLookAngle(), range - 1.0, degrees)) {
			if (!KryptonianAbilities.isCarriedBy(p, e) && p.hasLineOfSight(e) && (best == null || p.distanceToSqr(e) < p.distanceToSqr(best))) {
				best = e;
			}
		}
		return best;
	}

	private static void blow(ServerPlayer p, Combo c, long now) {
		int i = c.step++;
		c.lastBlow = now;
		c.queued = false;
		boolean last = c.step >= KryptonianConfig.COMBO_DAMAGE.length;
		Kryptonian.setAnim(p, KryptonianState.ANIM_JAB + i);
		ServerLevel level = level(p);
		Vec3 look = p.getLookAngle();
		LivingEntity target = aimed(p, KryptonianConfig.PUNCH_RANGE, 70.0);
		Vec3 at = target != null ? target.position().add(0, target.getBbHeight() * 0.65, 0) : p.getEyePosition().add(look.scale(2.0));
		if (target != null) {
			Vec3 to = target.position().subtract(p.position());
			double gap = Math.hypot(to.x, to.z) - 1.6 - target.getBbWidth() * 0.5;
			if (gap > 0.3 && p.onGround()) {
				Vec3 step = new Vec3(to.x, 0, to.z).normalize().scale(Math.min(1.7, gap * 0.31)); // a step in, stopping just short (a real client feels the push for two ticks)
				AbilityHelpers.launchSelf(p, step);
			}
			for (LivingEntity e : KryptonianCombat.cone(p, p.getEyePosition(), look, 4.0, 90.0)) {
				if (e != target && !KryptonianAbilities.isCarriedBy(p, e)) {
					hitInCombo(p, e, KryptonianConfig.COMBO_DAMAGE[i] * KryptonianConfig.COMBO_SPLASH, last, look);
				}
			}
			hitInCombo(p, target, KryptonianConfig.COMBO_DAMAGE[i], last, look);
			level.sendParticles(ParticleTypes.CLOUD, at.x, at.y, at.z, last ? 14 : 5, 0.2, 0.2, 0.2, last ? 0.14 : 0.08);
			sound(level, at, SoundEvents.PLAYER_ATTACK_STRONG, 1.2f, 0.75f + i * 0.08f);
			sound(level, at, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 0.9f, last ? 0.5f : 0.9f);
			KryptonianCombat.shake(level, at, last ? 0.4f : 0.12f, last ? 9 : 4, 12.0);
		} else {
			level.sendParticles(ParticleTypes.CLOUD, at.x, at.y, at.z, 2, 0.1, 0.1, 0.1, 0.02);
			sound(level, at, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0f, 0.7f + i * 0.1f);
		}
		if (last) {
			if (target != null) {
				level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
				KryptonianCombat.ring(level, ParticleTypes.CLOUD, at, 1.4, 16);
				sound(level, at, SoundEvents.GENERIC_EXPLODE.value(), 0.9f, 1.5f);
			}
			COMBOS.remove(p.getUUID());
			KryptonianAbilities.cooldown(p, KryptonianAbilities.PUNCH, KryptonianConfig.PUNCH_COOLDOWN);
		}
	}

	/** One blow on one creature: the first three hold it in place, the uppercut lifts it off its feet. Bosses only take the damage. */
	private static void hitInCombo(ServerPlayer p, LivingEntity e, float damage, boolean last, Vec3 look) {
		boolean landed = KryptonianCombat.strike(p, e, p.position(), damage, 0.0, 0.0, true);
		if (landed) {
			KryptonianFeats.shatter(p, e);
		}
		if (landed && !KryptonianCombat.isBoss(e)) {
			e.setDeltaMovement(last ? new Vec3(look.x * 0.35, KryptonianConfig.UPPERCUT_LIFT, look.z * 0.35) : new Vec3(look.x * 0.1, 0.05, look.z * 0.1));
			e.hurtMarked = true;
		}
	}

	// ---------------------------------------------------------------- R (hold): the charged punch

	/** {@code power} 0 (just past a tap) .. 1 (fully wound up): one huge punch that sends it flying. */
	static void chargedPunch(ServerPlayer p, float power) {
		if (!KryptonianAbilities.begin(p, KryptonianAbilities.CHARGED_PUNCH, KryptonianConfig.CHARGED_COST)) {
			return;
		}
		float k = Math.max(0f, Math.min(1f, power));
		KryptonianAbilities.cooldown(p, KryptonianAbilities.CHARGED_PUNCH, KryptonianConfig.CHARGED_COOLDOWN);
		Kryptonian.setAnim(p, KryptonianState.ANIM_CHARGED);
		ServerLevel level = level(p);
		Vec3 look = p.getLookAngle();
		LivingEntity target = aimed(p, KryptonianConfig.PUNCH_RANGE, 50.0);
		if (target == null) {
			// a punch into the air: the pressure wave still flattens whatever is just in front
			Vec3 eye = p.getEyePosition();
			for (LivingEntity e : KryptonianCombat.cone(p, eye, look, 7.0, 40.0)) {
				if (!KryptonianAbilities.isCarriedBy(p, e)) {
					KryptonianCombat.strike(p, e, p.position(), 14.0f, 2.0, 0.3, true);
				}
			}
			for (int i = 1; i <= 6; i++) {
				Vec3 c = eye.add(look.scale(i));
				level.sendParticles(ParticleTypes.CLOUD, c.x, c.y, c.z, 2, 0.15 * i, 0.15 * i, 0.15 * i, 0.02);
			}
			sound(level, p.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 1.4f, 0.5f);
			return;
		}
		Vec3 at = middle(target);
		launchingHit(p, target, look, lerp(k, KryptonianConfig.CHARGED_MIN_DAMAGE, KryptonianConfig.CHARGED_MAX_DAMAGE),
				lerp(k, KryptonianConfig.CHARGED_MIN_LAUNCH, KryptonianConfig.CHARGED_MAX_LAUNCH), KryptonianConfig.CHARGED_LIFT,
				KryptonianConfig.CHARGED_WAVE_DAMAGE * (0.5f + 0.5f * k));
		if (k > 0.6f) {
			// the air breaks along the punch
			for (int i = 1; i <= 5; i++) {
				Vec3 c = at.add(look.scale(i * 1.1));
				level.sendParticles(ParticleTypes.CLOUD, c.x, c.y, c.z, 4, 0.12 * i, 0.12 * i, 0.12 * i, 0.05);
			}
			sound(level, at, SoundEvents.LIGHTNING_BOLT_IMPACT, 0.8f, 1.3f);
		}
		KryptonianCombat.shake(level, at, 0.3f + 0.4f * k, 10, 18.0);
	}

	private static float lerp(float k, double a, double b) {
		return (float) (a + (b - a) * k);
	}

	/** A punch that lands like a cannonball: damage, straight along the punch it goes, and a shockwave where it stood. */
	private static void launchingHit(ServerPlayer p, LivingEntity target, Vec3 dir, float damage, double launch, double lift, float wave) {
		ServerLevel level = level(p);
		Vec3 at = middle(target);
		Set<Integer> hit = new HashSet<>();
		hit.add(target.getId());
		LivingEntity carried = KryptonianAbilities.held(p);
		if (carried != null) {
			hit.add(carried.getId());
		}
		if (KryptonianCombat.strike(p, target, p.position(), damage, 0.0, 0.0, true)) {
			KryptonianFeats.shatter(p, target);
		}
		if (target.isAlive() && !KryptonianCombat.isBoss(target)) {
			AbilityHelpers.push(target, dir.scale(launch).add(0, lift, 0));
		}
		KryptonianCombat.radial(p, at, KryptonianConfig.CHARGED_WAVE_RADIUS, wave, 1.2, 0.3, hit);
		level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 2, 0.2, 0.2, 0.2, 0.0);
		level.sendParticles(ParticleTypes.CLOUD, at.x, at.y, at.z, 16, 0.4, 0.4, 0.4, 0.15);
		KryptonianCombat.ring(level, ParticleTypes.CLOUD, at, 1.6, 16);
		sound(level, at, SoundEvents.GENERIC_EXPLODE.value(), 1.1f, 1.4f);
		sound(level, at, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.4f, 0.5f);
	}

	// ---------------------------------------------------------------- R in flight: the flying punch

	static void flyingPunch(ServerPlayer p) {
		if (!KryptonianAbilities.begin(p, KryptonianAbilities.FLYING_PUNCH, KryptonianConfig.FLY_PUNCH_COST)) {
			return;
		}
		KryptonianAbilities.cooldown(p, KryptonianAbilities.FLYING_PUNCH, KryptonianConfig.FLY_PUNCH_COOLDOWN);
		Kryptonian.setAnim(p, KryptonianState.ANIM_FLY_PUNCH);
		LivingEntity target = aimed(p, KryptonianConfig.FLY_PUNCH_DISTANCE + 2.0, 24.0);
		FLY_PUNCHES.put(p.getUUID(), new FlyPunch(p.level().getGameTime(), target == null ? -1 : target.getId(), p.getLookAngle(), p.position()));
		ServerLevel level = level(p);
		KryptonianCombat.ring(level, ParticleTypes.CLOUD, middle(p), 1.0, 12);
		sound(level, p.position(), SoundEvents.PHANTOM_SWOOP, 1.0f, 1.5f);
		AbilityHelpers.launchSelf(p, p.getLookAngle().scale(KryptonianConfig.FLY_PUNCH_SPEED));
	}

	private static void tickFlyPunch(ServerPlayer p, FlyPunch f, long now) {
		long age = now - f.start;
		Vec3 pos = p.position();
		double step = pos.distanceTo(f.last);
		f.travelled += step;
		f.last = pos;
		// (a real client only starts moving a few ticks after it is told to: standing still counts once he has moved)
		f.stalled = step < 0.3 && f.travelled > 0.5 ? f.stalled + 1 : 0;
		ServerLevel level = level(p);
		if (!Kryptonian.empowered(p) || !p.isAlive()) {
			FLY_PUNCHES.remove(p.getUUID());
			return;
		}
		Entity aim = f.targetId < 0 ? null : level.getEntity(f.targetId);
		if (aim instanceof LivingEntity t && t.isAlive()) {
			Vec3 to = middle(t).subtract(p.getEyePosition());
			if (to.lengthSqr() > 0.25 && to.normalize().dot(f.dir) > 0.2) {
				f.dir = to.normalize();
			}
		}
		LivingEntity struck = null;
		for (LivingEntity e : KryptonianCombat.targets(p, p.getBoundingBox().expandTowards(f.dir.scale(1.6)).inflate(0.7))) {
			if (!KryptonianAbilities.isCarriedBy(p, e) && (struck == null || e.getId() == f.targetId)) {
				struck = e;
			}
		}
		if (struck != null) {
			FLY_PUNCHES.remove(p.getUUID());
			launchingHit(p, struck, f.dir, KryptonianConfig.FLY_PUNCH_DAMAGE, KryptonianConfig.FLY_PUNCH_LAUNCH, 0.3, KryptonianConfig.FLY_PUNCH_WAVE_DAMAGE);
			Kryptonian.setAnim(p, KryptonianState.ANIM_CHARGED); // the follow-through
			KryptonianCombat.shake(level, middle(struck), 0.45f, 9, 18.0);
			endLunge(p, f.dir);
			return;
		}
		if (f.travelled >= KryptonianConfig.FLY_PUNCH_DISTANCE || f.stalled >= 3 || age > 16) {
			FLY_PUNCHES.remove(p.getUUID());
			Kryptonian.setAnim(p, KryptonianState.ANIM_NONE);
			endLunge(p, f.dir);
			return;
		}
		AbilityHelpers.launchSelf(p, f.dir.scale(KryptonianConfig.FLY_PUNCH_SPEED));
		Vec3 mid = middle(p);
		level.sendParticles(ParticleTypes.CLOUD, mid.x, mid.y, mid.z, 2, 0.2, 0.2, 0.2, 0.01);
	}

	/** Out of a lunge: nearly stopped, and still flying (a brush with the ground does not land him mid-move). */
	private static void endLunge(ServerPlayer p, Vec3 dir) {
		AbilityHelpers.launchSelf(p, dir.scale(0.35));
		if (!Kryptonian.isFlying(p) && Kryptonian.empowered(p) && Kryptonian.solar(p) > 0f && !p.onGround()) {
			KryptonianFlight.start(p);
		}
	}

	// ---------------------------------------------------------------- C in flight: fast passes

	static void airPasses(ServerPlayer p) {
		if (!Kryptonian.canAct(p)) {
			return;
		}
		List<LivingEntity> near = new ArrayList<>(KryptonianCombat.hostileTargets(p, p.getBoundingBox().inflate(KryptonianConfig.PASSES_RANGE)));
		near.removeIf(e -> e.distanceTo(p) > KryptonianConfig.PASSES_RANGE || KryptonianAbilities.isCarried(e) || !p.hasLineOfSight(e));
		near.sort(Comparator.comparingDouble(p::distanceToSqr));
		LivingEntity looked = AbilityHelpers.raycastEntity(p, KryptonianConfig.PASSES_RANGE);
		if (looked != null && KryptonianCombat.isTarget(p, looked)) {
			near.remove(looked);
			near.add(0, looked); // whatever he looks at comes first, hostile or not
		}
		if (near.isEmpty()) {
			Kryptonian.say(p, "message.projecthero.kryptonian.passes_none", ChatFormatting.GRAY); // costs nothing
			return;
		}
		if (!KryptonianAbilities.begin(p, KryptonianAbilities.AIR_PASSES, KryptonianConfig.PASSES_COST)) {
			return;
		}
		KryptonianAbilities.cooldown(p, KryptonianAbilities.AIR_PASSES, KryptonianConfig.PASSES_COOLDOWN);
		Kryptonian.setAnim(p, KryptonianState.ANIM_PASSES);
		List<Integer> ids = new ArrayList<>();
		near.stream().limit(KryptonianConfig.PASSES).forEach(e -> ids.add(e.getId()));
		PASSES.put(p.getUUID(), new Passes(p.level().getGameTime(), ids));
		sound(level(p), p.position(), SoundEvents.ENDER_DRAGON_FLAP, 1.0f, 1.8f);
	}

	private static void tickPasses(ServerPlayer p, Passes ps, long now) {
		ServerLevel level = level(p);
		if (!Kryptonian.empowered(p) || !p.isAlive() || now - ps.start > KryptonianConfig.PASSES_MAX_TICKS) {
			endPasses(p, ps);
			return;
		}
		LivingEntity t = ps.targetId >= 0 && level.getEntity(ps.targetId) instanceof LivingEntity le && le.isAlive() ? le : null;
		long age = now - ps.passStart;
		boolean over = ps.targetId < 0 || age > KryptonianConfig.PASS_MAX_TICKS || ps.struck && age > 3 && (t == null || p.distanceTo(t) > 4.5)
				|| !ps.struck && t == null;
		if (over) {
			t = ps.done >= KryptonianConfig.PASSES ? null : next(level, ps);
			if (t == null) {
				endPasses(p, ps);
				return;
			}
			ps.done++;
			ps.targetId = t.getId();
			ps.passStart = now;
			ps.struck = false;
			sound(level, p.position(), SoundEvents.PHANTOM_SWOOP, 0.8f, 1.7f);
		}
		if (!ps.struck && t != null) {
			// his body flies through its middle, never into the ground it stands on
			Vec3 goal = t.position().add(0, Math.max(0.3, t.getBbHeight() * 0.3), 0);
			Vec3 to = goal.subtract(p.position());
			ps.dir = to.lengthSqr() < 1.0e-3 ? p.getLookAngle() : to.normalize();
			if (p.getBoundingBox().inflate(1.3).intersects(t.getBoundingBox())) {
				ps.struck = true;
				ps.passStart = now;
				ps.dir = new Vec3(ps.dir.x, Math.max(ps.dir.y, 0.12), ps.dir.z).normalize(); // up and out the other side
				boolean last = ps.done >= KryptonianConfig.PASSES;
				boolean boss = KryptonianCombat.isBoss(t);
				if (KryptonianCombat.strike(p, t, p.position(), last ? KryptonianConfig.PASS_LAST_DAMAGE : KryptonianConfig.PASS_DAMAGE, 0.0, 0.0, true) && !boss) {
					t.setDeltaMovement(last ? ps.dir.scale(1.8).add(0, 0.5, 0) : new Vec3(0, 0.12, 0));
					t.hurtMarked = true;
				}
				Vec3 at = middle(t);
				level.sendParticles(ParticleTypes.SWEEP_ATTACK, at.x, at.y, at.z, 1, 0.1, 0.1, 0.1, 0.0);
				level.sendParticles(ParticleTypes.CLOUD, at.x, at.y, at.z, 8, 0.3, 0.3, 0.3, 0.12);
				sound(level, at, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.1f, last ? 0.5f : 0.9f);
				KryptonianCombat.shake(level, at, last ? 0.35f : 0.12f, 5, 12.0);
			}
		}
		AbilityHelpers.launchSelf(p, ps.dir.scale(KryptonianConfig.PASSES_SPEED));
		Vec3 mid = middle(p);
		level.sendParticles(ParticleTypes.CLOUD, mid.x, mid.y, mid.z, 2, 0.15, 0.15, 0.15, 0.0);
	}

	private static LivingEntity next(ServerLevel level, Passes ps) {
		for (int i = 0; i < ps.targets.size(); i++) {
			int id = ps.targets.get((ps.done + i) % ps.targets.size());
			if (level.getEntity(id) instanceof LivingEntity e && e.isAlive()) {
				return e;
			}
		}
		return null;
	}

	private static void endPasses(ServerPlayer p, Passes ps) {
		PASSES.remove(p.getUUID());
		if (Kryptonian.state(p).animId == KryptonianState.ANIM_PASSES) {
			Kryptonian.setAnim(p, KryptonianState.ANIM_NONE);
		}
		endLunge(p, ps.dir);
	}

	// ---------------------------------------------------------------- V: tap (X-Ray Vision) or hold (Super Speed)

	static void pressSight(ServerPlayer p) {
		SIGHT_HELD.put(p.getUUID(), p.level().getGameTime());
		setCharge(p, KryptonianState.CHARGE_SUPER_SPEED);
	}

	static void releaseSight(ServerPlayer p) {
		if (SIGHT_HELD.remove(p.getUUID()) != null) {
			setCharge(p, KryptonianState.CHARGE_NONE);
			KryptonianAbilities.xray(p);
		}
	}

	/** The world around him crawls (the shared time slow: his whole dimension, never two at once) while he moves as always. */
	static void superSpeed(ServerPlayer p) {
		if (SuperSpeedTimeSlow.isCasting(p) || !Kryptonian.canAct(p)) {
			return;
		}
		if (SuperSpeedTimeSlow.takenFor(p)) {
			p.displayClientMessage(Component.translatable("message.projecthero.speed.time_taken"), true); // costs nothing
			return;
		}
		if (!KryptonianAbilities.begin(p, KryptonianAbilities.SUPER_SPEED, KryptonianConfig.SUPER_SPEED_COST)) {
			return;
		}
		SuperSpeedTimeSlow.start(p, KryptonianConfig.SUPER_SPEED_TICKS);
		KryptonianState n = Kryptonian.state(p).copy();
		n.superSpeedEnds = p.level().getGameTime() + KryptonianConfig.SUPER_SPEED_TICKS;
		Kryptonian.save(p, n);
		KryptonianAbilities.cooldown(p, KryptonianAbilities.SUPER_SPEED, KryptonianConfig.SUPER_SPEED_TICKS + KryptonianConfig.SUPER_SPEED_COOLDOWN);
		ServerLevel level = level(p);
		KryptonianCombat.ring(level, ParticleTypes.CLOUD, p.position().add(0, 0.2, 0), 1.6, 20);
		p.displayClientMessage(Component.translatable("message.projecthero.kryptonian.super_speed").withStyle(ChatFormatting.AQUA), true);
	}

	private static void endSuperSpeed(ServerPlayer p) {
		KryptonianState n = Kryptonian.state(p).copy();
		n.superSpeedEnds = 0L;
		Kryptonian.save(p, n);
		SuperSpeedTimeSlow.end(p, false);
	}

	// ---------------------------------------------------------------- holding someone: R, G, X

	static boolean faceBlasting(KryptonianAbilities.Grab g) {
		return g != null && g.blastStart >= 0L;
	}

	/** The hold is over, however it ended: the face beam stops, the synced hold is cleared. */
	static void endHold(ServerPlayer p, KryptonianAbilities.Grab g) {
		if (faceBlasting(g)) {
			g.blastStart = -1L;
			KryptonianAbilities.setHeatFlag(p, false);
		}
		if (g.slam != 0) {
			g.slam = 0;
			Kryptonian.setAnim(p, KryptonianState.ANIM_NONE);
		}
		setHeld(p, -1, 0L);
	}

	/** The first blow starts the clock: from here he has {@link KryptonianConfig#GRAB_FIGHT_TICKS} before it slips free. */
	private static void startFight(ServerPlayer p, KryptonianAbilities.Grab g, long now) {
		if (g.ends == 0L) {
			g.ends = now + KryptonianConfig.GRAB_FIGHT_TICKS;
			setHeld(p, g.entityId(), g.ends);
		}
	}

	/** G while holding: twin beams point-blank in the face. (Not reported to BeamClash: a held creature has no beam to push back.) */
	static void faceBlast(ServerPlayer p) {
		KryptonianAbilities.Grab g = KryptonianAbilities.grab(p);
		if (g == null || faceBlasting(g) || !KryptonianAbilities.begin(p, KryptonianAbilities.FACE_BLAST, KryptonianConfig.FACE_BLAST_COST)) {
			return;
		}
		KryptonianAbilities.cooldown(p, KryptonianAbilities.FACE_BLAST, KryptonianConfig.FACE_BLAST_COOLDOWN);
		long now = p.level().getGameTime();
		g.blastStart = now;
		startFight(p, g, now);
		KryptonianAbilities.setHeatFlag(p, true);
		sound(level(p), p.position(), SoundEvents.BLAZE_SHOOT, 0.9f, 1.4f);
	}

	/** X while holding: straight up with it, then down onto the ground. */
	static void carrySlam(ServerPlayer p) {
		KryptonianAbilities.Grab g = KryptonianAbilities.grab(p);
		if (g == null || g.slam != 0 || !KryptonianAbilities.begin(p, KryptonianAbilities.CARRY_SLAM, KryptonianConfig.CARRY_SLAM_COST)) {
			return;
		}
		KryptonianAbilities.cooldown(p, KryptonianAbilities.CARRY_SLAM, KryptonianConfig.CARRY_SLAM_COOLDOWN);
		long now = p.level().getGameTime();
		if (faceBlasting(g)) {
			g.blastStart = -1L;
			KryptonianAbilities.setHeatFlag(p, false);
		}
		g.pummelling = false;
		startFight(p, g, now);
		KryptonianFlight.stop(p, false);
		g.slam = 1;
		g.slamStart = now;
		g.slamFromY = p.getY();
		Kryptonian.setAnim(p, KryptonianState.ANIM_CARRY_UP);
		ServerLevel level = level(p);
		KryptonianCombat.ring(level, ParticleTypes.CLOUD, p.position().add(0, 0.2, 0), 1.6, 18);
		sound(level, p.position(), SoundEvents.FIREWORK_ROCKET_LAUNCH, 1.6f, 0.6f);
		AbilityHelpers.launchSelf(p, new Vec3(0, KryptonianConfig.CARRY_SLAM_UP_SPEED, 0));
	}

	/** Every tick he holds something, before it is moved to his hands. True = the hold just ended. */
	static boolean tickHold(ServerPlayer p, KryptonianAbilities.Grab g, LivingEntity held, long now) {
		// a held player's way out: taps of Sneak, at any time
		if (held instanceof ServerPlayer victim) {
			boolean sneak = victim.isShiftKeyDown();
			if (sneak && !g.sneaking) {
				g.taps++;
				if (g.taps >= KryptonianConfig.BREAKOUT_TAPS) {
					KryptonianAbilities.dropHeld(p, KryptonianConfig.BREAKOUT_COOLDOWN);
					victim.displayClientMessage(Component.translatable("message.projecthero.kryptonian.broke_free").withStyle(ChatFormatting.GREEN), true);
					p.displayClientMessage(Component.translatable("message.projecthero.kryptonian.slipped").withStyle(ChatFormatting.GRAY), true);
					sound(level(p), held.position(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.0f, 1.4f);
					return true;
				}
				victim.displayClientMessage(Component.translatable("message.projecthero.kryptonian.breaking_out", g.taps, KryptonianConfig.BREAKOUT_TAPS)
						.withStyle(ChatFormatting.YELLOW), true);
			}
			g.sneaking = sneak;
		}
		if (g.slam != 0) {
			return tickSlam(p, g, held, now);
		}
		if (g.ends != 0L && now >= g.ends) {
			KryptonianAbilities.dropHeld(p, KryptonianConfig.GRAB_COOLDOWN);
			p.displayClientMessage(Component.translatable("message.projecthero.kryptonian.slipped").withStyle(ChatFormatting.GRAY), true);
			return true;
		}
		if (faceBlasting(g)) {
			tickFaceBlast(p, g, held, now);
		} else if (g.pummelling && now >= g.nextBlow && g.blows < KryptonianConfig.PUMMEL_MAX_HITS) {
			pummel(p, g, held, now);
		}
		return false;
	}

	private static void pummel(ServerPlayer p, KryptonianAbilities.Grab g, LivingEntity held, long now) {
		if (!KryptonianAbilities.begin(p, KryptonianAbilities.PUMMEL, KryptonianConfig.PUMMEL_COST)) {
			g.pummelling = false;
			return;
		}
		startFight(p, g, now);
		g.blows++;
		g.nextBlow = now + KryptonianConfig.PUMMEL_INTERVAL;
		Kryptonian.setAnim(p, KryptonianState.ANIM_PUMMEL);
		if (KryptonianCombat.strike(p, held, p.position(), KryptonianConfig.PUMMEL_DAMAGE, 0.0, 0.0, true)) {
			KryptonianFeats.shatter(p, held);
		}
		ServerLevel level = level(p);
		Vec3 face = held.position().add(0, held.getBbHeight() * 0.85, 0);
		level.sendParticles(ParticleTypes.CRIT, face.x, face.y, face.z, 5, 0.15, 0.15, 0.15, 0.25);
		sound(level, face, SoundEvents.PLAYER_ATTACK_STRONG, 1.1f, 0.8f + 0.04f * g.blows);
		KryptonianCombat.shake(level, face, 0.1f, 3, 8.0);
	}

	private static void tickFaceBlast(ServerPlayer p, KryptonianAbilities.Grab g, LivingEntity held, long now) {
		long age = now - g.blastStart;
		if (age >= KryptonianConfig.FACE_BLAST_TICKS) {
			g.blastStart = -1L;
			KryptonianAbilities.setHeatFlag(p, false);
			return;
		}
		if (age % KryptonianConfig.FACE_BLAST_INTERVAL == 0) {
			com.projecthero.mod.hero.power.p02.LaserCooking.run(() -> KryptonianCombat.strike(p, held, p.getEyePosition(),
					KryptonianConfig.FACE_BLAST_DAMAGE, 0.0, 0.0, true, AbilityHelpers.fire(p)));
			held.igniteForSeconds(KryptonianConfig.FACE_BLAST_FIRE_SECONDS);
			ServerLevel level = level(p);
			Vec3 face = held.position().add(0, held.getBbHeight() * 0.85, 0);
			level.sendParticles(ParticleTypes.FLAME, face.x, face.y, face.z, 4, 0.2, 0.15, 0.2, 0.04);
			sound(level, face, SoundEvents.FIRE_AMBIENT, 1.0f, 1.8f);
		}
	}

	private static boolean tickSlam(ServerPlayer p, KryptonianAbilities.Grab g, LivingEntity held, long now) {
		ServerLevel level = level(p);
		long age = now - g.slamStart;
		if (g.slam == 1) {
			boolean top = p.getY() >= g.slamFromY + KryptonianConfig.CARRY_SLAM_HEIGHT || age > 16 || age > 2 && p.verticalCollision && !p.onGround();
			if (!top) {
				AbilityHelpers.launchSelf(p, new Vec3(0, KryptonianConfig.CARRY_SLAM_UP_SPEED, 0));
				level.sendParticles(ParticleTypes.CLOUD, p.getX(), p.getY() - 0.2, p.getZ(), 2, 0.2, 0.2, 0.2, 0.01);
				return false;
			}
			g.slam = 2;
			g.slamStart = now;
			Kryptonian.setAnim(p, KryptonianState.ANIM_CARRY_DOWN);
			sound(level, p.position(), SoundEvents.PHANTOM_SWOOP, 1.1f, 1.1f);
			AbilityHelpers.launchSelf(p, new Vec3(0, -KryptonianConfig.CARRY_SLAM_DOWN_SPEED, 0));
			return false;
		}
		if (age > 1 && (p.onGround() || p.isInWater()) || age > 60) {
			slamDown(p, g, held, now);
			return true;
		}
		AbilityHelpers.launchSelf(p, new Vec3(0, -KryptonianConfig.CARRY_SLAM_DOWN_SPEED, 0));
		Vec3 mid = middle(p);
		level.sendParticles(ParticleTypes.CLOUD, mid.x, mid.y + 1.0, mid.z, 3, 0.3, 0.4, 0.3, 0.01);
		return false;
	}

	private static void slamDown(ServerPlayer p, KryptonianAbilities.Grab g, LivingEntity held, long now) {
		KryptonianAbilities.takeGrab(p);
		endHold(p, g);
		KryptonianAbilities.cooldown(p, KryptonianAbilities.SUPER_GRAB, KryptonianConfig.GRAB_COOLDOWN);
		Kryptonian.setAnim(p, KryptonianState.ANIM_SLAM);
		ServerLevel level = level(p);
		held.setNoGravity(g.hadNoGravity);
		Vec3 spot = KryptonianAbilities.setDownSpot(p, held);
		Vec3 at = spot != null && Math.abs(spot.y - p.getY()) < 2.0 ? spot : p.position();
		if (held instanceof ServerPlayer hp) {
			hp.teleportTo(at.x, at.y, at.z);
		} else {
			held.moveTo(at.x, at.y, at.z, held.getYRot(), held.getXRot());
		}
		held.setDeltaMovement(Vec3.ZERO);
		held.resetFallDistance();
		KryptonianAbilities.safeLanding(held, now); // the slam is the damage, not the fall
		p.resetFallDistance();
		KryptonianCombat.strike(p, held, p.position(), KryptonianConfig.CARRY_SLAM_DAMAGE, 0.0, 0.35, true);
		held.hurtMarked = true;
		Set<Integer> hit = new HashSet<>();
		hit.add(held.getId());
		KryptonianCombat.radial(p, at, KryptonianConfig.CARRY_SLAM_RADIUS, KryptonianConfig.CARRY_SLAM_WAVE_DAMAGE, 1.4, 0.6, hit);
		KryptonianCombat.crater(p, at.add(0, -0.5, 0), 2.0, 14);
		BlockState ground = level.getBlockState(net.minecraft.core.BlockPos.containing(at).below());
		if (!ground.isAir()) {
			level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), at.x, at.y + 0.2, at.z, 40, 1.6, 0.2, 1.6, 0.15);
		}
		level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y + 0.4, at.z, 3, 0.8, 0.2, 0.8, 0.0);
		KryptonianCombat.ring(level, ParticleTypes.CLOUD, at.add(0, 0.2, 0), 2.4, 24);
		sound(level, at, SoundEvents.GENERIC_EXPLODE.value(), 1.5f, 0.8f);
		sound(level, at, SoundEvents.ANVIL_LAND, 0.6f, 0.5f);
		KryptonianCombat.shake(level, at, 0.6f, 14, 26.0);
	}

	// ---------------------------------------------------------------- tick

	static void tick(ServerPlayer p, long now) {
		UUID id = p.getUUID();
		Long punch = PUNCH_HELD.get(id);
		if (punch != null) {
			tickPunchHeld(p, punch, now);
		}
		Long sight = SIGHT_HELD.get(id);
		if (sight != null && now - sight >= KryptonianConfig.SUPER_SPEED_HOLD_TICKS) {
			SIGHT_HELD.remove(id); // it was a hold: letting go will not flick X-Ray Vision
			setCharge(p, KryptonianState.CHARGE_NONE);
			superSpeed(p);
		}
		Combo c = COMBOS.get(id);
		if (c != null) {
			tickCombo(p, c, now);
		}
		FlyPunch f = FLY_PUNCHES.get(id);
		if (f != null) {
			tickFlyPunch(p, f, now);
		}
		Passes ps = PASSES.get(id);
		if (ps != null) {
			tickPasses(p, ps, now);
		}
		// synced flags nothing stands behind any more (a reload, a carried player who logged out) never linger
		KryptonianState s = Kryptonian.state(p);
		if (s.chargeKind != KryptonianState.CHARGE_NONE && !PUNCH_HELD.containsKey(id) && !SIGHT_HELD.containsKey(id)
				&& !KryptonianFeats.winding(id)) {
			setCharge(p, KryptonianState.CHARGE_NONE);
		}
		if (s.heldId >= 0 && KryptonianAbilities.grab(p) == null && !KryptonianFeats.hasChunk(p)) {
			setHeld(p, -1, 0L);
			if (s.animId == KryptonianState.ANIM_CARRY_UP || s.animId == KryptonianState.ANIM_CARRY_DOWN) {
				Kryptonian.setAnim(p, KryptonianState.ANIM_NONE);
			}
		}
		if (s.superSpeedEnds != 0L && !SuperSpeedTimeSlow.isCasting(p)) {
			endSuperSpeed(p);
		}
	}
}
