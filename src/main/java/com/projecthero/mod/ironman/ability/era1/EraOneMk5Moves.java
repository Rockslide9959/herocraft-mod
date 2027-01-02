package com.projecthero.mod.ironman.ability.era1;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.ironman.IronManAbilityFx;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.IronManTargeting;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.EraOneMk34Access;
import com.projecthero.mod.ironman.ability.IronManComicKit;
import com.projecthero.mod.ironman.ability.IronManComicMk5Access;
import com.projecthero.mod.ironman.ability.RepulsorArm;
import com.projecthero.mod.ironman.entity.IronManHoloDecoyEntity;
import com.projecthero.mod.ironman.suit.IronManSuit;
import com.projecthero.mod.ironman.suit.IronManSuits;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 (user-approved) Era I: the Mk V STEALTH moveset ({@code mark_v}, ids {@code e1mk5_*}) -- an infiltrator: weak repulsors,
 * ambush power, quiet everything.
 * <pre>
 *   R        Air Repulsor        6, a quiet compressed-air puff (clear ripple rings, no glow); pushes back; keeps camo
 *   Shift+R  Repulsor Blast      8, a weaker RED repulsor blast (1 s cooldown) -- visible and loud: BREAKS camo
 *   G        Silent Takedown     15 at melee reach (30 from behind or on an unaware mob; from behind also a 2 s stun); keeps camo
 *   Shift+G  Silenced Darts      3 darts x 8 + Slowness II 3 s + Weakness 3 s; silent small projectiles; keeps camo
 *   Z        Holo Decoy          a hologram of you in the Mk V that WALKS away along your look (~1 block/s) for 8 s; hostiles go for it
 *   Shift+Z  Phantom Strike      ULTIMATE: invisible, blink between up to 5 targets marked by the Scan (else the 5 nearest hostiles
 *                                within 16) for 20 each (no ambush x2), then back where you started (~2 s)
 *   X        Shadow Dash         a silent ~8-block dash along the aim straight through mobs; keeps camo; no fall damage
 *   Shift+X  Active Camo         toggle, 2 energy/s: invisible, mobs drop you and only notice you within 2 blocks
 *   V        Surveillance Scan   private outlines on every mob within 40 for 8 s; the 5 nearest hostiles MARKED 15 s
 *   Shift+V  Signal Jammer       a 6 s field (radius 8): hostiles inside lose their target and cannot take one; mob projectiles fizzle
 *   C        Smoke Pellet        tap: a small 5 s smoke cloud (the Mk I's cloud + its hide rule)
 *   hold C   Reactor Overload    held 1 s: the next hit x2 (the shared overload) -- breaks camo
 *   Shift+hold C  Suitcase / Cloak  a two-option picker ({@link EraOneMk5Cloak}): fold into the Mk III's attache case, or CLOAK
 *                                (the suit goes invisible, you look like yourself; 20 damage taken reveals it); held again: decloak
 * </pre>
 * Passives (in {@link EraOneMk5Stealth}): silent (no steps / vibrations, the old mixins), quiet clear-air flight, AMBUSH (the
 * first hit on a mob that is not targeting you does x2, once per mob per {@link #AMBUSH_REARM_TICKS}), and mobs notice you from
 * half their normal range ({@link #DETECTION_FACTOR}, {@code mixin.IronManMk5VisibilityMixin}).
 *
 * <p>What breaks Active Camo (for {@link EraOneMk5Stealth#CAMO_BREAK_TICKS}): the Repulsor Blast, the end of a Phantom Strike, the
 * Reactor Overload, and taking a hit of {@link #CAMO_BIG_HIT} or more. Everything else (Air Repulsor, Takedown, Darts, Decoy, Dash,
 * Scan, Jammer, Smoke, plain melee) keeps it.
 *
 * <p>Every number the user sets is a named constant here (the kit table in {@link IronManComicKit} reads them).
 */
public final class EraOneMk5Moves {
	public static final String SUIT = "mark_v";

	// ------------------------------------------------------------------ passives
	/** Ambush: the first hit on a mob that is not targeting you does x2 -- again on that mob only after this long. */
	public static final float AMBUSH_MULT = 2f;
	public static final int AMBUSH_REARM_TICKS = 10 * 20;
	/** Mobs notice the wearer from this share of their normal detection range (vanilla's visibility hook). */
	public static final double DETECTION_FACTOR = 0.5;

	// ------------------------------------------------------------------ R: Air Repulsor / Repulsor Blast
	public static final String AIR_ID = "e1mk5_air_repulsor";
	public static final float AIR_DAMAGE = 6f;
	public static final int AIR_COOLDOWN_TICKS = 10;
	public static final float AIR_ENERGY = 4f;
	public static final double AIR_RANGE = 16.0;
	public static final double AIR_WIDTH = 0.6;
	public static final double AIR_KNOCK = 1.0;
	public static final double AIR_LIFT = 0.2;
	public static final String BLAST_ID = "e1mk5_repulsor_blast";
	public static final float BLAST_DAMAGE = 8f;
	/** v0.17.7 (user): 1 s (was 3 s). */
	public static final int BLAST_COOLDOWN_TICKS = 20;
	public static final float BLAST_ENERGY = 8f;
	public static final double BLAST_RANGE = 32.0;
	public static final double BLAST_KNOCK = 0.6;
	/**
	 * v0.17.7 (user: "Repulsor Blast is red for the Mark 5"): its own beam kind -- a red bolt with a red palm flare (client
	 * {@code IronManAbilityVisuals} / {@code IronManMk5Visuals}).
	 */
	public static final int BEAM_RED_REPULSOR = 23;

	// ------------------------------------------------------------------ G: Silent Takedown / Silenced Darts
	public static final String TAKEDOWN_ID = "e1mk5_silent_takedown";
	/** v0.17.7 (user): 15 (was 14). */
	public static final float TAKEDOWN_DAMAGE = 15f;
	/** From behind or on an unaware mob: x2 (= 30). The ambush x2 never stacks on top. */
	public static final float TAKEDOWN_MULT = 2f;
	/** From behind: also a stun (no AI, no target) this long. */
	public static final int TAKEDOWN_STUN_TICKS = 2 * 20;
	public static final double TAKEDOWN_REACH = 3.5;
	public static final int TAKEDOWN_COOLDOWN_TICKS = 6 * 20;
	public static final float TAKEDOWN_ENERGY = 10f;
	public static final String DARTS_ID = "e1mk5_silenced_darts";
	public static final int DART_COUNT = 3;
	/** v0.17.7 (user): 8 a dart (was 4); the 8 s cooldown is unchanged. */
	public static final float DART_DAMAGE = 8f;
	public static final int DART_SLOW_TICKS = 3 * 20;
	public static final int DART_SLOW_AMPLIFIER = 1;
	public static final int DART_WEAK_TICKS = 3 * 20;
	public static final int DART_WEAK_AMPLIFIER = 0;
	/** Each dart flies at this many blocks a tick, out to {@link #DART_RANGE}, in a fan this many degrees apart. */
	public static final double DART_SPEED = 2.5;
	public static final double DART_RANGE = 32.0;
	public static final double DART_SPREAD_DEG = 2.0;
	public static final double DART_WIDTH = 0.3;
	public static final int DARTS_COOLDOWN_TICKS = 8 * 20;
	public static final float DARTS_ENERGY = 10f;

	// ------------------------------------------------------------------ Z: Holo Decoy / Phantom Strike
	public static final String DECOY_ID = "e1mk5_decoy";
	public static final int DECOY_TICKS = 8 * 20;
	/** The decoy walks off along your look at this many blocks a tick (0.05 = 1 block a second); it starts this far ahead. */
	public static final double DECOY_WALK_SPEED = 0.05;
	public static final double DECOY_AHEAD = 0.6;
	public static final int DECOY_COOLDOWN_TICKS = 15 * 20;
	public static final float DECOY_ENERGY = 15f;
	public static final String PHANTOM_ID = "e1mk5_phantom_strike";
	public static final float PHANTOM_DAMAGE = 20f;
	public static final int PHANTOM_MAX_TARGETS = 5;
	/** No live marks: the nearest hostiles within this many blocks. Marked targets are struck out to {@link #PHANTOM_MARK_RANGE}. */
	public static final double PHANTOM_FALLBACK_RANGE = 16.0;
	public static final double PHANTOM_MARK_RANGE = 40.0;
	/** One blink every this many ticks (5 x 7 = 35), then back home this many ticks after the last. */
	public static final int PHANTOM_STEP_TICKS = 7;
	public static final int PHANTOM_RETURN_TICKS = 5;
	public static final int PHANTOM_COOLDOWN_TICKS = 60 * 20;
	public static final float PHANTOM_ENERGY = 50f;

	// ------------------------------------------------------------------ X: Shadow Dash / Active Camo
	public static final String DASH_ID = "e1mk5_shadow_dash";
	public static final double DASH_BLOCKS = 8.0;
	/** The dash covers its path over this many ticks (server-side steps, straight through mobs). */
	public static final int DASH_TICKS = 4;
	public static final int DASH_COOLDOWN_TICKS = 3 * 20;
	public static final float DASH_ENERGY = 8f;
	public static final String CAMO_ID = "e1mk5_active_camo";
	public static final float CAMO_ENERGY_PER_SECOND = 2f;
	public static final int CAMO_COOLDOWN_TICKS = 20;
	/** While camouflaged, a mob only notices you this close. */
	public static final double CAMO_NOTICE_RANGE = 2.0;
	/** A hit taken this big (after armour) breaks the camo. */
	public static final float CAMO_BIG_HIT = 6f;

	// ------------------------------------------------------------------ V: Surveillance Scan / Signal Jammer
	public static final String SCAN_ID = "e1mk5_surveillance_scan";
	public static final double SCAN_RANGE = 40.0;
	public static final int SCAN_OUTLINE_TICKS = 8 * 20;
	public static final int SCAN_MARKS = 5;
	public static final int SCAN_MARK_TICKS = 15 * 20;
	public static final int SCAN_COOLDOWN_TICKS = 12 * 20;
	public static final float SCAN_ENERGY = 10f;
	public static final String JAMMER_ID = "e1mk5_signal_jammer";
	public static final int JAMMER_TICKS = 6 * 20;
	public static final double JAMMER_RADIUS = 8.0;
	public static final int JAMMER_COOLDOWN_TICKS = 18 * 20;
	public static final float JAMMER_ENERGY = 20f;

	// ------------------------------------------------------------------ C: Smoke Pellet (tap) / Reactor Overload (hold)
	public static final String SMOKE_ID = "e1mk5_smoke_pellet";
	public static final int SMOKE_TICKS = 5 * 20;
	public static final double SMOKE_RADIUS = 3.0;
	public static final int SMOKE_COOLDOWN_TICKS = 12 * 20;
	public static final float SMOKE_ENERGY = 10f;
	public static final String OVERLOAD_ID = "e1mk5_reactor_overload";
	public static final int OVERLOAD_HOLD_TICKS = 20;
	public static final int OVERLOAD_COOLDOWN_TICKS = 20 * 20;
	public static final float OVERLOAD_ENERGY = 50f;

	private static final DustParticleOptions AIR = new DustParticleOptions(new org.joml.Vector3f(0.85f, 0.9f, 0.95f), 0.6f);
	private static final DustParticleOptions SHADOW = new DustParticleOptions(new org.joml.Vector3f(0.08f, 0.1f, 0.13f), 1.1f);
	private static final DustParticleOptions RED = new DustParticleOptions(new org.joml.Vector3f(1.0f, 0.12f, 0.08f), 0.9f);
	private static final DustParticleOptions CYAN = new DustParticleOptions(new org.joml.Vector3f(0.45f, 0.85f, 1.0f), 0.7f);

	private EraOneMk5Moves() {
	}

	static void init() {
		EraOneMk5Stealth.initialize();
		EraOneMk5Cloak.initialize(); // v0.17.7 (user): Shift+hold C -- the suitcase / cloak picker
		EraOneMk3Moves.tap(AIR_ID, (p, suit, m) -> airRepulsor(p));
		EraOneMk3Moves.tap(BLAST_ID, (p, suit, m) -> repulsorBlast(p));
		EraOneMk3Moves.tap(TAKEDOWN_ID, (p, suit, m) -> silentTakedown(p));
		EraOneMk3Moves.tap(DARTS_ID, (p, suit, m) -> silencedDarts(p));
		EraOneMk3Moves.tap(DECOY_ID, (p, suit, m) -> holoDecoy(p));
		EraOneMk3Moves.tap(PHANTOM_ID, (p, suit, m) -> phantomStrike(p));
		EraOneMk3Moves.tap(DASH_ID, (p, suit, m) -> shadowDash(p));
		EraOneMk3Moves.tap(CAMO_ID, (p, suit, m) -> activeCamo(p));
		EraOneMk3Moves.tap(SCAN_ID, (p, suit, m) -> surveillanceScan(p));
		EraOneMk3Moves.tap(JAMMER_ID, (p, suit, m) -> signalJammer(p));
		IronManEraOne.register(SMOKE_ID, EraOneMk5Moves::smokeOrOverload);
		// the overload's own id stays loadable (a stale cooldown / binding): it is the hold half of C
		EraOneMk3Moves.tap(OVERLOAD_ID, (p, suit, m) -> tryOverload(p, suit));
	}

	static IronManSuit mk5() {
		return IronManSuits.byId(SUIT);
	}

	/** The per-tick energy drain of Active Camo ({@link #CAMO_ENERGY_PER_SECOND}); false = the camo must end. */
	static boolean drain(ServerPlayer p, String moveId) {
		return IronManEraOne.drainTick(p, IronManSuits.MARK_V, moveId);
	}

	// ------------------------------------------------------------------ helpers

	private static void say(ServerPlayer p, String key, Object... args) {
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.e1mk5." + key, args), true);
	}

	/** A soft sound: the Mk V is never loud (bar its one real Repulsor Blast). */
	private static void hush(ServerPlayer p, net.minecraft.sounds.SoundEvent s, float volume, float pitch) {
		IronManSounds.play(p, s, volume, pitch);
	}

	/** {@code e}'s facing on the ground plane. */
	private static Vec3 facing(LivingEntity e) {
		float yaw = e.yBodyRot * Mth.DEG_TO_RAD;
		return new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw));
	}

	/** Is {@code p} behind {@code e} (more than ~105 degrees off its facing)? */
	public static boolean behind(ServerPlayer p, LivingEntity e) {
		Vec3 to = new Vec3(p.getX() - e.getX(), 0, p.getZ() - e.getZ());
		if (to.lengthSqr() < 1.0e-4) {
			return true;
		}
		return facing(e).dot(to.normalize()) < -0.25;
	}

	/** Bosses (the checks the other powers use). */
	public static boolean boss(LivingEntity e) {
		return com.projecthero.mod.kryptonian.KryptonianCombat.isBoss(e) || com.projecthero.mod.titanshifter.TitanCombat.isBoss(e);
	}

	/** Where {@code p}'s box fits with its feet at {@code at} (nudged up to a block for a step), or null. */
	static Vec3 fit(ServerPlayer p, Vec3 at) {
		for (double up = 0.0; up <= 1.01; up += 0.5) {
			Vec3 c = at.add(0, up, 0);
			if (p.level().noCollision(p, p.getBoundingBox().move(c.subtract(p.position())))) {
				return c;
			}
		}
		return null;
	}

	static void slip(ServerPlayer p, Vec3 to, float yaw, float pitch) {
		p.teleportTo((ServerLevel) p.level(), to.x, to.y, to.z, yaw, pitch);
		p.resetFallDistance();
	}

	/** A safe spot beside {@code t} -- behind it first, then the diagonals, the sides, the front -- or null (unreachable). */
	static Vec3 besideSpot(ServerPlayer p, LivingEntity t) {
		Vec3 back = facing(t).scale(-1.0);
		Vec3 side = new Vec3(-back.z, 0, back.x);
		double gap = t.getBbWidth() * 0.5 + 0.7;
		Vec3[] dirs = { back, back.add(side).normalize(), back.subtract(side).normalize(), side, side.scale(-1.0),
				back.scale(-1.0).add(side).normalize(), back.scale(-1.0).subtract(side).normalize(), back.scale(-1.0) };
		for (Vec3 dir : dirs) {
			Vec3 spot = fit(p, t.position().add(dir.scale(gap)));
			if (spot != null) {
				return spot;
			}
		}
		return null;
	}

	/** Yaw / pitch for a body at {@code feet} looking at {@code t}'s centre. */
	static float[] lookAt(ServerPlayer p, Vec3 feet, LivingEntity t) {
		Vec3 look = IronManComicMk5Access.centre(t).subtract(feet.add(0, p.getEyeHeight(), 0));
		float yaw = (float) (Mth.atan2(look.z, look.x) * Mth.RAD_TO_DEG) - 90f;
		float pitch = (float) -(Mth.atan2(look.y, Math.sqrt(look.x * look.x + look.z * look.z)) * Mth.RAD_TO_DEG);
		return new float[] { yaw, pitch };
	}

	/** A dark afterimage of the wearer where they just stood (a dust silhouette and a soft reverse-portal shimmer). */
	static void afterimage(ServerLevel level, Vec3 feet) {
		for (double y = 0.1; y <= 1.8; y += 0.25) {
			double w = y > 1.35 ? 0.12 : 0.22;
			level.sendParticles(SHADOW, feet.x, feet.y + y, feet.z, 2, w, 0.05, w, 0.0);
		}
		level.sendParticles(ParticleTypes.REVERSE_PORTAL, feet.x, feet.y + 1.0, feet.z, 10, 0.25, 0.6, 0.25, 0.02);
	}

	// ================================================================== R

	/**
	 * R: a quiet compressed-air puff from the next palm (alternating) -- {@link #AIR_DAMAGE} to the first thing within {@link #AIR_RANGE} of the
	 * aim, pushed back. No beam, no glow: clear ripple rings (client {@code IronManMk5Visuals}) and a few faint air motes. Keeps the
	 * camo. Fires even on a miss.
	 */
	static boolean airRepulsor(ServerPlayer p) {
		boolean left = RepulsorArm.pick(p);
		Vec3 from = RepulsorArm.palm(p, left);
		Vec3 dir = IronManTargeting.aim(p, from, p.getLookAngle(), AIR_RANGE).normalize();
		double len = EraOneMk34Access.wallDistance(p, from, dir, AIR_RANGE);
		List<LivingEntity> hits = EraOneMk34Access.along(p, from, from.add(dir.scale(len)), AIR_WIDTH);
		ServerLevel level = IronManComicMk5Access.level(p);
		Vec3 end = from.add(dir.scale(Math.min(len, 4.0)));
		if (!hits.isEmpty()) {
			LivingEntity t = hits.get(0);
			IronManComicMk5Access.hit(com.projecthero.mod.ironman.PartDamage.shot(p), t, AIR_DAMAGE);
			EraOneMk34Access.shove(t, from, AIR_KNOCK, AIR_LIFT);
			end = IronManComicMk5Access.centre(t);
			level.sendParticles(ParticleTypes.POOF, end.x, end.y, end.z, 4, 0.15, 0.15, 0.15, 0.02);
		}
		for (double d = 0.4; d <= Math.min(from.distanceTo(end), 6.0); d += 0.8) {
			Vec3 at = from.add(dir.scale(d));
			level.sendParticles(AIR, at.x, at.y, at.z, 1, 0.04, 0.04, 0.04, 0.0);
		}
		IronManComicMk5Access.pose(p, left ? IronManAbilityFx.MK5_AIR_REPULSOR_LEFT : IronManAbilityFx.MK5_AIR_REPULSOR,
				IronManAbilityFx.MK5_SHOT_TICKS);
		hush(p, SoundEvents.BREEZE_SHOOT, 0.25f, 1.6f + p.getRandom().nextFloat() * 0.15f);
		return true;
	}

	/**
	 * Shift+R: a weaker normal repulsor blast from the next palm (alternating) -- {@link #BLAST_DAMAGE}, the user's repulsor blast sound, the
	 * regular glowing beam. Loud and visible: it BREAKS the camo.
	 */
	static boolean repulsorBlast(ServerPlayer p) {
		boolean left = RepulsorArm.pick(p);
		Vec3 from = RepulsorArm.palm(p, left);
		Vec3 dir = IronManTargeting.aim(p, from, p.getLookAngle(), BLAST_RANGE);
		EraOneMk34Access.beam(com.projecthero.mod.ironman.PartDamage.shot(p), from, dir, BLAST_RANGE, 0.6, false, BEAM_RED_REPULSOR, BLAST_DAMAGE, BLAST_KNOCK);
		ServerLevel level = IronManComicMk5Access.level(p);
		level.sendParticles(RED, from.x, from.y, from.z, 6, 0.06, 0.06, 0.06, 0.0); // v0.17.7 (user): a red muzzle flash
		level.sendParticles(ParticleTypes.FLASH, from.x, from.y, from.z, 1, 0, 0, 0, 0);
		IronManComicMk5Access.pose(p, left ? IronManAbilityFx.MK5_BLAST_LEFT : IronManAbilityFx.MK5_BLAST, IronManAbilityFx.MK5_BLAST_TICKS);
		EraOneMk34Access.sound(p, IronManSounds.REPULSOR_BLAST, 1.0f, 1.0f + p.getRandom().nextFloat() * 0.1f);
		EraOneMk5Stealth.breakCamo(p);
		return true;
	}

	// ================================================================== G

	/**
	 * G: a quick neck / back strike at {@link #TAKEDOWN_REACH}: {@link #TAKEDOWN_DAMAGE}, x{@link #TAKEDOWN_MULT} from behind or on
	 * a mob not targeting you; from behind it is also stunned {@link #TAKEDOWN_STUN_TICKS}. The ambush x2 never stacks on it. Keeps
	 * the camo. Nothing in reach: refused (no cooldown).
	 */
	static boolean silentTakedown(ServerPlayer p) {
		LivingEntity t = IronManComicMk5Access.target(p, TAKEDOWN_REACH);
		if (t == null) {
			List<LivingEntity> close = EraOneMk34Access.cone(p, p.getEyePosition(), p.getLookAngle(), TAKEDOWN_REACH, 35.0);
			t = close.isEmpty() ? null : close.get(0);
		}
		if (t == null) {
			p.displayClientMessage(Component.translatable("message.projecthero.ironman.comic.no_target"), true);
			return false;
		}
		boolean fromBehind = behind(p, t);
		boolean silent = fromBehind || IronManComicMk5Access.unaware(p, t);
		float dmg = silent ? TAKEDOWN_DAMAGE * TAKEDOWN_MULT : TAKEDOWN_DAMAGE;
		LivingEntity target = t;
		EraOneMk5Stealth.withoutAmbush(() -> IronManComicMk5Access.hit(com.projecthero.mod.ironman.PartDamage.arms(p), target, dmg));
		if (fromBehind && t instanceof Mob mob && !boss(mob) && mob.isAlive()) {
			EraOneMk5Stealth.freeze(mob, TAKEDOWN_STUN_TICKS, false);
		}
		ServerLevel level = IronManComicMk5Access.level(p);
		Vec3 c = IronManComicMk5Access.centre(t).add(0, t.getBbHeight() * 0.25, 0);
		level.sendParticles(ParticleTypes.CRIT, c.x, c.y, c.z, silent ? 14 : 6, 0.2, 0.2, 0.2, 0.15);
		level.sendParticles(SHADOW, c.x, c.y, c.z, 6, 0.2, 0.15, 0.2, 0.0);
		IronManComicMk5Access.pose(p, IronManAbilityFx.MK5_TAKEDOWN, IronManAbilityFx.MK5_TAKEDOWN_TICKS);
		hush(p, SoundEvents.PLAYER_ATTACK_CRIT, 0.25f, 0.6f);
		hush(p, SoundEvents.WOOL_HIT, 0.4f, 0.7f);
		if (silent) {
			p.displayClientMessage(Component.translatable(fromBehind ? "message.projecthero.ironman.e1mk5.takedown_behind"
					: "message.projecthero.ironman.comic.takedown"), true);
		}
		return true;
	}

	/**
	 * Shift+G: {@link #DART_COUNT} silent darts in a tight fan from the right wrist -- small, quick projectiles
	 * ({@link EraOneMk5Stealth} flies them: {@link #DART_SPEED} a tick, a faint trail) that each deal {@link #DART_DAMAGE} with
	 * Slowness II and Weakness for 3 s. Keeps the camo.
	 */
	static boolean silencedDarts(ServerPlayer p) {
		Vec3 from = IronManComicMk5Access.palm(p);
		Vec3 dir = IronManTargeting.aim(p, from, p.getLookAngle(), DART_RANGE).normalize();
		Vec3 right = dir.cross(new Vec3(0, 1, 0));
		right = right.lengthSqr() < 1.0e-4 ? new Vec3(1, 0, 0) : right.normalize();
		double spread = Math.tan(Math.toRadians(DART_SPREAD_DEG));
		for (int i = 0; i < DART_COUNT; i++) {
			double off = (i - (DART_COUNT - 1) / 2.0) * spread;
			Vec3 d = dir.add(right.scale(off)).normalize();
			EraOneMk5Stealth.launchDart(p, from, d.scale(DART_SPEED));
		}
		IronManComicMk5Access.pose(p, IronManAbilityFx.MK5_DARTS, IronManAbilityFx.MK5_DARTS_TICKS);
		hush(p, SoundEvents.ARROW_SHOOT, 0.12f, 2.0f);
		hush(p, SoundEvents.DISPENSER_LAUNCH, 0.1f, 1.9f);
		return true;
	}

	// ================================================================== Z

	/**
	 * Z: a hologram of you in the Mk V (the Mk II's {@link IronManHoloDecoyEntity}, its stealth look) that walks away along your
	 * look at {@link #DECOY_WALK_SPEED} for {@link #DECOY_TICKS}; hostiles near go for it. You stay put. One at a time.
	 */
	static boolean holoDecoy(ServerPlayer p) {
		ServerLevel level = IronManComicMk5Access.level(p);
		for (IronManHoloDecoyEntity old : level.getEntitiesOfClass(IronManHoloDecoyEntity.class, p.getBoundingBox().inflate(96.0),
				d -> d.ownerId().map(id -> id.equals(p.getUUID())).orElse(false) && d.style() == IronManHoloDecoyEntity.STYLE_STEALTH)) {
			old.vanish();
		}
		Vec3 walk = EraOneMk1Moves.flatLook(p);
		Vec3 at = p.position().add(walk.scale(DECOY_AHEAD));
		IronManHoloDecoyEntity d = IronManHoloDecoyEntity.spawnWalking(level, p, at, DECOY_TICKS, IronManHoloDecoyEntity.STYLE_STEALTH, walk,
				DECOY_WALK_SPEED);
		if (d == null) {
			return false;
		}
		level.sendParticles(CYAN, at.x, at.y + 1.0, at.z, 16, 0.3, 0.8, 0.3, 0.0);
		IronManComicMk5Access.pose(p, IronManAbilityFx.MK5_DECOY, IronManAbilityFx.MK5_DECOY_TICKS);
		hush(p, SoundEvents.ILLUSIONER_PREPARE_MIRROR, 0.2f, 1.5f);
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.comic.decoy"), true);
		return true;
	}

	/**
	 * Shift+Z ULTIMATE: up to {@link #PHANTOM_MAX_TARGETS} targets -- the live Scan marks within {@link #PHANTOM_MARK_RANGE}, or, with
	 * none, the nearest hostiles within {@link #PHANTOM_FALLBACK_RANGE}. The run itself ({@link EraOneMk5Stealth}): fully invisible,
	 * a blink beside each in turn every {@link #PHANTOM_STEP_TICKS} for {@link #PHANTOM_DAMAGE} (no ambush), afterimages, then back to
	 * where you started. Nothing to strike: refused (no cooldown).
	 */
	static boolean phantomStrike(ServerPlayer p) {
		List<LivingEntity> targets = phantomTargets(p);
		if (targets.isEmpty()) {
			say(p, "phantom_none");
			return false;
		}
		EraOneMk5Stealth.startPhantom(p, targets);
		ServerLevel level = IronManComicMk5Access.level(p);
		afterimage(level, p.position());
		hush(p, SoundEvents.ILLUSIONER_MIRROR_MOVE, 0.35f, 0.8f);
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.e1mk5.phantom", targets.size())
				.withStyle(ChatFormatting.DARK_AQUA), true);
		return true;
	}

	/** Who a Phantom Strike would hit now (marked first; else the nearest hostiles), nearest first, at most 5. Public for tests. */
	public static List<LivingEntity> phantomTargets(ServerPlayer p) {
		List<LivingEntity> marked = EraOneMk5Stealth.liveMarks(p, PHANTOM_MARK_RANGE);
		List<LivingEntity> out = new ArrayList<>(marked);
		if (out.isEmpty()) {
			for (LivingEntity e : IronManComicMk5Access.around(p, p.position(), PHANTOM_FALLBACK_RANGE)) {
				if (e instanceof Mob && com.projecthero.mod.ironman.IronManTargetFilter.picks(p, e)) {
					out.add(e);
				}
			}
		}
		out.sort(Comparator.comparingDouble(e -> e.distanceToSqr(p)));
		return out.size() > PHANTOM_MAX_TARGETS ? new ArrayList<>(out.subList(0, PHANTOM_MAX_TARGETS)) : out;
	}

	// ================================================================== X

	/**
	 * X: a silent dash along the aim -- up to {@link #DASH_BLOCKS} (wall-clipped, to the furthest spot your body fits), covered
	 * over {@link #DASH_TICKS} by server steps straight through any mob (no collision, no knockback). Keeps the camo; Iron Man
	 * armour already takes no fall damage. Nowhere to go: refused.
	 */
	static boolean shadowDash(ServerPlayer p) {
		Vec3 look = p.getLookAngle();
		if (p.onGround() && look.y < 0) {
			look = new Vec3(look.x, 0, look.z);
			look = look.lengthSqr() < 1.0e-4 ? EraOneMk1Moves.flatLook(p) : look.normalize();
		}
		Vec3 waist = p.position().add(0, p.getBbHeight() * 0.5, 0);
		double wall = EraOneMk34Access.wallDistance(p, waist, look, DASH_BLOCKS);
		Vec3 to = null;
		for (double d = Math.min(DASH_BLOCKS, wall - 0.5); d >= 1.5 && to == null; d -= 0.5) {
			to = fit(p, p.position().add(look.scale(d)));
		}
		if (to == null) {
			say(p, "no_room");
			return false;
		}
		EraOneMk5Stealth.startDash(p, p.position(), to);
		ServerLevel level = IronManComicMk5Access.level(p);
		afterimage(level, p.position());
		IronManComicMk5Access.pose(p, IronManAbilityFx.MK5_DASH, IronManAbilityFx.MK5_DASH_TICKS);
		hush(p, SoundEvents.PHANTOM_FLAP, 0.25f, 1.5f);
		return true;
	}

	/**
	 * Shift+X (toggle): Active Camo -- the wearer and the whole suit vanish (Invisibility; the armour layers are not drawn on an
	 * invisible Iron Man, {@code HumanoidArmorLayerMixin}); every mob on him beyond {@link #CAMO_NOTICE_RANGE} drops him and none
	 * further away can take him. {@link #CAMO_ENERGY_PER_SECOND} a second; the loud moves and a big hit break it for a moment
	 * ({@link EraOneMk5Stealth#breakCamo}); never while browned out.
	 */
	static boolean activeCamo(ServerPlayer p) {
		ServerLevel level = IronManComicMk5Access.level(p);
		if (EraOneMk5Stealth.camo(p)) {
			EraOneMk5Stealth.setCamo(p, false);
			level.sendParticles(CYAN, p.getX(), p.getY() + 1.0, p.getZ(), 10, 0.3, 0.6, 0.3, 0.0);
			hush(p, SoundEvents.ILLUSIONER_MIRROR_MOVE, 0.15f, 1.2f);
			say(p, "camo_off");
			return true;
		}
		if (IronManEraOne.brownedOut(p, IronManSuits.MARK_V)) {
			return false;
		}
		EraOneMk5Stealth.setCamo(p, true);
		int lost = EraOneMk5Stealth.shake(p, EraOneMk5Stealth.SHAKE_RANGE, CAMO_NOTICE_RANGE);
		level.sendParticles(ParticleTypes.REVERSE_PORTAL, p.getX(), p.getY() + 1.0, p.getZ(), 14, 0.3, 0.7, 0.3, 0.01);
		IronManComicMk5Access.pose(p, IronManAbilityFx.MK5_CAMO, IronManAbilityFx.MK5_CAMO_TICKS);
		hush(p, SoundEvents.ILLUSIONER_MIRROR_MOVE, 0.2f, 1.7f);
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.e1mk5.camo_on", lost).withStyle(ChatFormatting.DARK_AQUA), true);
		return true;
	}

	// ================================================================== V

	/**
	 * V: every mob within {@link #SCAN_RANGE} outlined through walls for {@link #SCAN_OUTLINE_TICKS} (the wearer alone sees it); the
	 * {@link #SCAN_MARKS} nearest hostiles are MARKED for {@link #SCAN_MARK_TICKS} -- the Phantom Strike's targets, a private mark
	 * over each, the count on the HUD.
	 */
	static boolean surveillanceScan(ServerPlayer p) {
		List<LivingEntity> found = new ArrayList<>();
		List<LivingEntity> hostiles = new ArrayList<>();
		for (Mob m : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(SCAN_RANGE),
				m -> m.isAlive() && m.distanceToSqr(p) <= SCAN_RANGE * SCAN_RANGE && !(m instanceof IronManHoloDecoyEntity))) {
			found.add(m);
			if (com.projecthero.mod.ironman.IronManTargetFilter.picks(p, m)) {
				hostiles.add(m);
			}
		}
		hostiles.sort(Comparator.comparingDouble(e -> e.distanceToSqr(p)));
		List<LivingEntity> marks = hostiles.size() > SCAN_MARKS ? new ArrayList<>(hostiles.subList(0, SCAN_MARKS)) : hostiles;
		IronManComicMk5Access.privateMark(p, found, SCAN_OUTLINE_TICKS);
		IronManComicMk5Access.privateMark(p, marks, SCAN_MARK_TICKS);
		EraOneMk5Stealth.setMarks(p, marks);
		// the sweep ring is drawn for the wearer only (it would give him away)
		ServerLevel level = IronManComicMk5Access.level(p);
		for (int i = 0; i < 36; i++) {
			double a = i * Math.PI * 2 / 36;
			level.sendParticles(p, CYAN, false, p.getX() + Math.cos(a) * 2.5, p.getY() + 0.2, p.getZ() + Math.sin(a) * 2.5, 1, 0, 0, 0, 0);
		}
		IronManComicMk5Access.pose(p, IronManAbilityFx.MK5_SCAN, IronManAbilityFx.MK5_SCAN_TICKS);
		p.playNotifySound(IronManSounds.SCAN_CHIRP, net.minecraft.sounds.SoundSource.PLAYERS, 0.5f, 1.3f);
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.e1mk5.scan", found.size(), marks.size()), true);
		return true;
	}

	/**
	 * Shift+V: a {@link #JAMMER_RADIUS} field where you stand for {@link #JAMMER_TICKS} ({@link EraOneMk5Stealth}): hostiles inside
	 * lose their target and cannot take one (they wander); you and your squad inside cannot be picked; projectiles mobs fire inside
	 * fizzle. Bosses only lose their target once as it goes up (their threat table may pick again) and are never jammed.
	 */
	static boolean signalJammer(ServerPlayer p) {
		int n = EraOneMk5Stealth.startJammer(p, p.position(), JAMMER_RADIUS, JAMMER_TICKS);
		ServerLevel level = IronManComicMk5Access.level(p);
		IronManComicMk5Access.ring(level, p.position().add(0, 0.2, 0), JAMMER_RADIUS, ParticleTypes.ELECTRIC_SPARK, 48);
		IronManComicMk5Access.pose(p, IronManAbilityFx.MK5_JAMMER, IronManAbilityFx.MK5_JAMMER_TICKS);
		hush(p, SoundEvents.BEACON_DEACTIVATE, 0.3f, 1.8f);
		hush(p, SoundEvents.AMETHYST_BLOCK_RESONATE, 0.3f, 0.6f);
		say(p, "jammer", n, JAMMER_TICKS / 20);
		return true;
	}

	// ================================================================== C: smoke pellet (tap) / reactor overload (hold 1 s)

	/**
	 * The C key (the Mk I / Mk II / Mk III pattern). The press marks the time; held {@link #OVERLOAD_HOLD_TICKS} the overload goes
	 * off right then ({@link EraOneMk5Stealth} ticks it); let go sooner and it is the Smoke Pellet. Each keeps its own cooldown and
	 * energy (checked and paid here). Always false for the router.
	 */
	private static boolean smokeOrOverload(ServerPlayer p, IronManSuit suit, IronManComicKit.Move m, boolean pressed) {
		EraOneMk5Stealth.Mk5 s = EraOneMk5Stealth.state(p);
		long now = p.level().getGameTime();
		if (pressed) {
			s.cDownAt = now;
			s.cHeld = true;
			s.cOverloadDone = false;
			return false;
		}
		if (!s.cHeld) {
			return false;
		}
		s.cHeld = false;
		if (s.cOverloadDone) {
			return false;
		}
		if (now - s.cDownAt >= OVERLOAD_HOLD_TICKS) {
			tryOverload(p, suit);
		} else {
			trySmoke(p, suit);
		}
		return false;
	}

	/** While C is held: the charge pose from a few ticks in, and the overload the tick it reaches 1 s. */
	static void cHoldTick(ServerPlayer p, EraOneMk5Stealth.Mk5 s, long now) {
		if (s.cOverloadDone) {
			return;
		}
		long held = now - s.cDownAt;
		if (held >= 4) {
			IronManAbilityFx.hold(p, IronManAbilityFx.MK5_OVERLOAD_CHARGE);
			if (held % 4 == 0) {
				Vec3 c = IronManComicMk5Access.chest(p);
				IronManComicMk5Access.level(p).sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 1 + (int) (held / 6), 0.12, 0.12, 0.12,
						0.04);
			}
			if (held == 6) {
				IronManSounds.play(p, IronManSounds.REPULSOR_CHARGE, 0.35f, 0.9f);
			}
		}
		if (held >= OVERLOAD_HOLD_TICKS) {
			s.cOverloadDone = true;
			tryOverload(p, mk5());
		}
	}

	private static boolean cooledDown(ServerPlayer p, IronManSuit suit, String key) {
		if (TonyStark.abilityReady(p, suit.id(), key)) {
			return true;
		}
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.on_cooldown",
				String.format(java.util.Locale.ROOT, "%.1f", TonyStark.abilityCooldownRemaining(p, suit.id(), key) / 20.0f)), true);
		return false;
	}

	private static boolean trySmoke(ServerPlayer p, IronManSuit suit) {
		if (suit == null || !cooledDown(p, suit, SMOKE_ID) || !IronManEraOne.canPayAmount(p, suit, SMOKE_ENERGY)) {
			return false;
		}
		smokePellet(p);
		TonyStark.triggerCooldown(p, suit.id(), SMOKE_ID, SMOKE_COOLDOWN_TICKS);
		IronManEraOne.payAmount(p, suit, SMOKE_ENERGY);
		return true;
	}

	private static boolean tryOverload(ServerPlayer p, IronManSuit suit) {
		if (suit == null || !cooledDown(p, suit, OVERLOAD_ID) || !IronManEraOne.canPayAmount(p, suit, OVERLOAD_ENERGY)) {
			return false;
		}
		// the Mk I's overload (it arms EraOneMk12State's x2, read by IronManComicState for every hit); loud -- breaks the camo
		EraOneMk1Moves.reactorOverload(p, suit, IronManComicKit.byId(SMOKE_ID));
		EraOneMk5Stealth.breakCamo(p);
		TonyStark.triggerCooldown(p, suit.id(), OVERLOAD_ID, OVERLOAD_COOLDOWN_TICKS);
		IronManEraOne.payAmount(p, suit, OVERLOAD_ENERGY);
		return true;
	}

	/** Gametests: C as a tap ({@code holdTicks} under 20) or a hold, released now. True when either move went off. */
	public static boolean cKeyForTests(ServerPlayer p, int holdTicks) {
		EraOneMk5Stealth.Mk5 s = EraOneMk5Stealth.state(p);
		s.cHeld = false;
		s.cOverloadDone = false;
		return holdTicks >= OVERLOAD_HOLD_TICKS ? tryOverload(p, mk5()) : trySmoke(p, mk5());
	}

	/** A small quick smoke cloud at your feet ({@link EraOneMk1Smoke}: you are hidden inside it, mobs in it blinded). */
	private static void smokePellet(ServerPlayer p) {
		ServerLevel level = IronManComicMk5Access.level(p);
		EraOneMk1Smoke.spawn(p, p.position(), SMOKE_RADIUS, SMOKE_TICKS);
		IronManComicMk5Access.pose(p, IronManAbilityFx.MK5_SMOKE, IronManAbilityFx.MK5_SMOKE_TICKS);
		IronManComicMk5Access.level(p).sendParticles(ParticleTypes.LARGE_SMOKE, p.getX(), p.getY() + 0.3, p.getZ(), 20, 0.6, 0.3, 0.6, 0.03);
		EraOneMk34Access.soundAt(level, p.position(), SoundEvents.FIRE_EXTINGUISH, 0.4f, 1.2f);
	}
}
