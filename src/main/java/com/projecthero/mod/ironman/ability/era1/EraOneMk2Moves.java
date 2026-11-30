package com.projecthero.mod.ironman.ability.era1;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.ironman.IronManAbilityFx;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.IronManTargeting;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.EraOneMk34Access;
import com.projecthero.mod.ironman.ability.IronManComicAccess;
import com.projecthero.mod.ironman.ability.IronManComicKit;
import com.projecthero.mod.ironman.ability.era1.EraOneMk2State.Rt;
import com.projecthero.mod.ironman.data.TonyStarkState;
import com.projecthero.mod.ironman.entity.IronManHoloDecoyEntity;
import com.projecthero.mod.ironman.suit.IronManSuit;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 (user) Era I: the Mk II GOLDEN AVENGER moveset (plan: {@code docs/IRONMAN_ERA1_PLAN.md}, kit ids {@code e1mk2_*}).
 * The Mk I rebuilt in gold, lighter (normal walking speed), no sustained flight:
 * <pre>
 *   R        Repulsor           12, a quick palm bolt
 *   Shift+R  Charged Repulsor   hold 1 s: 12 + 12 (24) -- the right palm, then the left 4 ticks later; pierces one enemy (hits two)
 *   G        Golden Uppercut    14, launches the target
 *   Shift+G  Skate Charge       15 to everything along a ~10-block charge (~14 with the skates out), knocked aside
 *   X        Boot Jets          (round 2) ~8 blocks up, then a steerable glide; one mid-air re-boost per launch; no fall damage
 *   Shift+X  Magnetic Swing     (round 2) tap: latch a magnetic tether onto a block above you within 20 and swing on it
 *   Shift+hold X (2 s)          (round 2) Jet Skates toggle: ~60% faster on the ground, higher jumps, step up; 1 energy a second
 *   Z        Chest Searchlight  toggle: floods light ahead, mobs in the beam glow and lose you once; 1 energy a second
 *   Shift+Z  Image Reproducer   two gold holograms of you for 6 s that hostile mobs go for instead
 *   V        Magnetic Pull      mobs and items within 14 blocks yanked in
 *   Shift+V  Reverse Magnetism  10 within 5 blocks, everything thrown back, projectiles turned for 3 s
 *   C        Ground Pound       tap: 20 within 4 (from the air a dive; on the ground a launch up first, then the dive)
 *   hold C   Reactor Overload   held 1 s: the next hit x2 (the Mk I's overload)
 * </pre>
 * Every number the user sets is a named constant here (the damage figures are also the kit table's {@code move.damage()};
 * the cooldowns / energy of the kit moves are the kit row's, the C key's two halves keep their own here). What each move
 * leaves running lives in {@link EraOneMk2State}.
 */
public final class EraOneMk2Moves {
	public static final String SUIT = "mark_1_v2";

	// ------------------------------------------------------------------ R: Repulsor / Charged Repulsor
	public static final float REPULSOR_DAMAGE = 12f;
	public static final double REPULSOR_RANGE = 30.0;
	/** v0.17.7 (user) Charged Repulsor: 24 after a 1 s charge (let go sooner = scaled to half; a 3 s hold fires itself). */
	public static final float CHARGED_DAMAGE = 24f;
	public static final double CHARGED_RANGE = 40.0;
	public static final int CHARGE_TICKS = 20;
	public static final int CHARGE_MAX_HOLD = 60;
	/** It pierces one enemy: the first {@value #CHARGED_PIERCE} on the line are hit. */
	public static final int CHARGED_PIERCE = 2;
	public static final double CHARGED_WIDTH = 0.6;
	public static final double CHARGED_KNOCK = 1.6;
	/** v0.17.7 round 2 (user): the Charged Repulsor fires from both palms at once (two beams converging on the aim point; still one hit). */
	public static final boolean CHARGED_BOTH_HANDS = true;
	/** How far out to each side of the eye line the two palms sit (blocks, scaled with the wearer). */
	public static final double CHARGED_PALM_SPREAD = 0.35;
	/**
	 * v0.17.7 (user: "Charged Repulsor Blast hits the target twice, 24 damage total (12 + 12, a few ticks apart)"): the right palm's
	 * bolt lands first, the left palm's {@value #CHARGED_SECOND_DELAY_TICKS} ticks later on the same targets (wherever they were
	 * knocked); {@link #CHARGED_DAMAGE} is split evenly over the {@value #CHARGED_HITS} hits. Only the second knocks back.
	 */
	public static final int CHARGED_HITS = 2;
	public static final int CHARGED_SECOND_DELAY_TICKS = 4;

	// ------------------------------------------------------------------ G: Golden Uppercut / Skate Charge
	public static final float UPPERCUT_DAMAGE = 14f;
	public static final double UPPERCUT_REACH = 4.0;
	/** The uppercut throws the mob straight up at this speed (~5 blocks), less its knockback resistance. */
	public static final double UPPERCUT_LAUNCH = 1.1;
	/** v0.17.7 (user) Skate Charge: 15 to everything along a ~10-block charge (horizontal), ~14 while the skates are out. */
	public static final float SKATE_CHARGE_DAMAGE = 15f;
	public static final double SKATE_CHARGE_BLOCKS = 10.0;
	public static final double SKATE_CHARGE_SKATING_BLOCKS = 14.0;
	/** Blocks a tick (so ~6 ticks for 10 blocks); everything within this of the path is hit once and knocked aside. */
	public static final double SKATE_CHARGE_SPEED = 1.6;
	public static final double SKATE_CHARGE_WIDTH = 1.0;
	public static final double SKATE_CHARGE_KNOCK = 1.3;
	public static final double SKATE_CHARGE_LIFT = 0.35;
	/** Fall-safe after the charge until you land (at most this long). */
	public static final int SKATE_CHARGE_SAFE_TICKS = 60;

	// ------------------------------------------------------------------ X: Boot Jets (tap) / Magnetic Swing (Shift) / Jet Skates (Shift+hold 2 s)
	/** v0.17.7 (user) Jet Skates: +60% ground speed, +35% jump strength, steps up a full block while they are out. */
	public static final double SKATES_SPEED_BONUS = 0.6;
	public static final double SKATES_JUMP_BONUS = 0.35;
	public static final double SKATES_STEP_BONUS = 0.5;
	/** How long the skates take to fold out / away (the model and the sound). */
	public static final int SKATES_FOLD_TICKS = 6;
	/** v0.17.7 round 2 (user): Shift held on X this long (2 s) toggles the Jet Skates; let go sooner and it is the Magnetic Swing. */
	public static final int SKATES_HOLD_TICKS = 40;
	/** The Jet Skates' own move id (the per-second drain, the old binding); no longer a kit key of its own. */
	public static final String SKATES_ID = "e1mk2_jet_skates";
	/**
	 * v0.17.7 round 2 (user) Boot Jets, now the X tap: ~8 blocks straight up, then a glide you steer with the look (slow fall;
	 * look well down to dive faster), one re-boost in mid-air per launch; fall-safe until landing. Own cooldown / energy (the
	 * kit row's are 0 so the re-boost gets past the router while the launch's cooldown runs).
	 */
	public static final String BOOT_JETS_ID = "e1mk2_boot_jets";
	public static final double BOOT_JETS_VY = 1.18;
	public static final int BOOT_JETS_COOLDOWN_TICKS = 4 * 20;
	public static final float BOOT_JETS_ENERGY = 10f;
	public static final int BOOT_JETS_GLIDE_TICKS = 80;
	public static final double BOOT_JETS_GLIDE_FALL = -0.12;
	/** Glide speed along the look (blocks a tick) and how much of the way the velocity turns to the look each tick. */
	public static final double BOOT_JETS_GLIDE_SPEED = 0.5;
	public static final double BOOT_JETS_GLIDE_TURN = 0.2;
	/** Looking down past {@link #BOOT_JETS_DIVE_FROM_DEG} (full at {@link #BOOT_JETS_DIVE_FULL_DEG}): a faster, steeper glide. */
	public static final double BOOT_JETS_DIVE_FROM_DEG = 25.0;
	public static final double BOOT_JETS_DIVE_FULL_DEG = 70.0;
	public static final double BOOT_JETS_DIVE_FALL = -0.5;
	public static final double BOOT_JETS_DIVE_SPEED = 0.85;
	/** The one mid-air re-boost per launch: back up at this speed, a kick along the look, its own small cost. */
	public static final double BOOT_JETS_REBOOST_VY = 0.85;
	public static final double BOOT_JETS_REBOOST_KICK = 0.45;
	public static final float BOOT_JETS_REBOOST_ENERGY = 5f;
	public static final int BOOT_JETS_SAFE_TICKS = 300;
	/**
	 * v0.17.7 round 2 (user) Magnetic Swing, the Shift+X tap: a magnetic tether onto the block you look at (within
	 * {@link #SWING_RANGE}, at least {@link #SWING_MIN_ABOVE} above your feet) and you swing on it like a pendulum -- pulled off
	 * the ground, the look pumps the swing, the rope reels in a little -- then let go at the top of the forward arc with a boost.
	 * Fall-safe until landing. Own cooldown / energy (the kit row's are 0: the key is a HOLD, the hold is the skates).
	 */
	public static final String SWING_ID = "e1mk2_magnetic_swing";
	public static final double SWING_RANGE = 20.0;
	public static final double SWING_MIN_ABOVE = 1.5;
	public static final int SWING_COOLDOWN_TICKS = 5 * 20;
	public static final float SWING_ENERGY = 10f;
	/** The swing's own gravity (blocks a tick squared), the look's push along the arc, the speed cap. */
	public static final double SWING_GRAVITY = 0.08;
	public static final double SWING_PUMP = 0.07;
	public static final double SWING_MAX_SPEED = 1.6;
	/** The first tug toward the anchor (and up off the ground when standing). */
	public static final double SWING_YANK = 0.6;
	public static final double SWING_YANK_LIFT = 0.45;
	/** The rope reels in this much a tick for the first {@link #SWING_REEL_TICKS} ticks (never shorter than {@link #SWING_MIN_ROPE}). */
	public static final double SWING_REEL_PER_TICK = 0.25;
	public static final int SWING_REEL_TICKS = 8;
	public static final double SWING_MIN_ROPE = 2.5;
	/** The rope starts at this share of the gap to the anchor (taut and short: it lifts you off the ground into the swing). */
	public static final double SWING_ROPE_START = 0.7;
	/** It lets go on the rising forward arc (after {@link #SWING_MIN_TICKS}) or after {@link #SWING_MAX_TICKS} at the latest. */
	public static final int SWING_MIN_TICKS = 8;
	public static final int SWING_MAX_TICKS = 50;
	/** The fling on letting go: the velocity times this, plus a lift. */
	public static final double SWING_RELEASE_BOOST = 1.25;
	public static final double SWING_RELEASE_LIFT = 0.35;
	public static final int SWING_SAFE_TICKS = 300;

	// ------------------------------------------------------------------ Z: Chest Searchlight / Image Reproducer
	/** v0.17.7 (user) Chest Searchlight: a 24-block beam (20 degrees each side), light blocks along it, 1 energy a second. */
	public static final double SEARCHLIGHT_RANGE = 24.0;
	public static final double SEARCHLIGHT_HALF_DEG = 20.0;
	/** Light cells along the beam: where it lands and one every this many blocks before that (at most {@link #SEARCHLIGHT_MAX_LIGHTS}). */
	public static final double SEARCHLIGHT_LIGHT_SPACING = 8.0;
	public static final int SEARCHLIGHT_MAX_LIGHTS = 3;
	public static final int SEARCHLIGHT_LIGHT_LEVEL = 15;
	/** Mobs in the beam glow (outlined) this long, refreshed every {@link #SEARCHLIGHT_SCAN_EVERY} ticks while they stay in it. */
	public static final int SEARCHLIGHT_GLOW_TICKS = 40;
	public static final int SEARCHLIGHT_SCAN_EVERY = 5;
	/** A mob caught in the beam loses you once, then not again for this long (a short target reset, not every tick). */
	public static final int SEARCHLIGHT_LOSE_COOLDOWN_TICKS = 100;
	/** Image Reproducer: two gold holograms of you for 6 s, either side of you. */
	public static final int DECOY_COUNT = 2;
	public static final int DECOY_TICKS = 6 * 20;
	public static final double DECOY_SPACING = 2.0;
	/** Hostile mobs within this of a hologram that were after you (or idle close by) go for it instead. */
	public static final double DECOY_LURE_RANGE = 16.0;

	// ------------------------------------------------------------------ V: Magnetic Pull / Reverse Magnetism
	public static final double PULL_RADIUS = 14.0;
	/** v0.17.7 (user) Reverse Magnetism: 10 to everything within 5 blocks, thrown back; projectiles turned for 3 s. */
	public static final float REVERSE_DAMAGE = 10f;
	public static final double REVERSE_RADIUS = 5.0;
	public static final double REVERSE_KNOCK = 1.8;
	public static final double REVERSE_LIFT = 0.5;
	public static final double REVERSE_ITEM_PUSH = 1.0;
	public static final int DEFLECT_TICKS = 3 * 20;
	/** Projectiles within this many blocks are turned back while the deflection runs. */
	public static final double DEFLECT_RADIUS = 3.5;

	// ------------------------------------------------------------------ C: Ground Pound (tap) / Reactor Overload (hold)
	/** v0.17.7 (user) Ground Pound: from the air a dive and 20 within 4 blocks (v0.17.7 user: was 16). Own 8 s / 15 energy. */
	public static final float POUND_AIR_DAMAGE = 20f; // v0.17.7 (user): 20 (was 16)
	public static final double POUND_AIR_RADIUS = 4.0;
	public static final float POUND_GROUND_DAMAGE = 20f; // v0.17.7 (user): 20 (unused since round 3: the floor pound launches first)
	public static final double POUND_GROUND_RADIUS = 3.0;
	public static final int POUND_COOLDOWN_TICKS = 8 * 20;
	public static final float POUND_ENERGY = 15f;
	/** Counts as "from the air" this high up (or more); the dive lasts at most {@link #POUND_MAX_TICKS} before it pounds. */
	public static final double POUND_MIN_AIR = 1.2;
	public static final double POUND_DIVE_VY = -2.2;
	public static final int POUND_MAX_TICKS = 60;
	/**
	 * v0.17.7 round 3 (user): used on the floor it launches you up first ({@code POUND_LAUNCH_VY} 0.92 b/t, ~5 blocks), then at
	 * the top (the rise's predicted length, or the motion turning down) dives and pounds like the air one: 16 within 4. Fall-safe.
	 */
	public static final double POUND_LAUNCH_VY = 0.92;
	/** The launch never waits longer than this for its top. */
	public static final int POUND_LAUNCH_MAX_TICKS = 20;
	/** v0.17.7 (user): C held this long (1 s) is the Mk I's Reactor Overload (its own 20 s cooldown and 50 energy). */
	public static final int OVERLOAD_HOLD_TICKS = 20;
	public static final int OVERLOAD_COOLDOWN_TICKS = 20 * 20;
	public static final float OVERLOAD_ENERGY = 50f;
	/** The C key's two cooldown keys (each half keeps its own). */
	public static final String POUND_ID = "e1mk2_ground_pound";
	public static final String OVERLOAD_ID = "e1mk2_reactor_overload";

	// ------------------------------------------------------------------ toggles (synced for the HUD / the skate model)
	/** The Jet Skates' movement modifier -- its presence on the (synced) speed attribute IS the "skates out" flag on every client. */
	public static final ResourceLocation SKATES_SPEED_ID = ResourceLocation.fromNamespaceAndPath("projecthero", "e1mk2_skates_speed");
	public static final ResourceLocation SKATES_JUMP_ID = ResourceLocation.fromNamespaceAndPath("projecthero", "e1mk2_skates_jump");
	public static final ResourceLocation SKATES_STEP_ID = ResourceLocation.fromNamespaceAndPath("projecthero", "e1mk2_skates_step");
	/** The searchlight's synced flag in {@code TonyStarkState.abilityReadyAt} ({@code mark_1_v2/} this = MAX while on). */
	public static final String SEARCHLIGHT_FLAG = "e1mk2_searchlight_on";

	static final DustParticleOptions GOLD = new DustParticleOptions(new org.joml.Vector3f(1f, 0.8f, 0.2f), 1.4f);
	static final DustParticleOptions GOLD_SMALL = new DustParticleOptions(new org.joml.Vector3f(1f, 0.85f, 0.35f), 0.8f);

	private EraOneMk2Moves() {
	}

	static void init() {
		EraOneMk2State.initialize();
		IronManEraOne.register("e1mk2_repulsor", EraOneMk1Moves.tap(EraOneMk2Moves::repulsor));
		IronManEraOne.register("e1mk2_charged_repulsor", EraOneMk2Moves::chargedRepulsor);
		IronManEraOne.register("e1mk2_gold_uppercut", EraOneMk1Moves.tap(EraOneMk2Moves::goldUppercut));
		IronManEraOne.register("e1mk2_skate_charge", EraOneMk1Moves.tap(EraOneMk2Moves::skateCharge));
		// v0.17.7 round 2 (user): X tap = Boot Jets, Shift+X tap = Magnetic Swing, Shift+X held 2 s = the Jet Skates toggle; the
		// skates' own id stays a handler (a stale binding / the old X) and keeps their per-second drain
		IronManEraOne.register(SKATES_ID, EraOneMk1Moves.tap(EraOneMk2Moves::jetSkates));
		IronManEraOne.register(BOOT_JETS_ID, EraOneMk1Moves.tap(EraOneMk2Moves::bootJetsKey));
		IronManEraOne.register(SWING_ID, EraOneMk2Moves::swingOrSkates);
		IronManEraOne.register("e1mk2_searchlight", EraOneMk1Moves.tap(EraOneMk2Moves::searchlight));
		IronManEraOne.register("e1mk2_image_reproducer", EraOneMk1Moves.tap(EraOneMk2Moves::imageReproducer));
		IronManEraOne.register("e1mk2_magnetic_pull", EraOneMk1Moves.tap(EraOneMk2Moves::magneticPull));
		IronManEraOne.register("e1mk2_reverse_magnetism", EraOneMk1Moves.tap(EraOneMk2Moves::reverseMagnetism));
		IronManEraOne.register(POUND_ID, EraOneMk2Moves::poundOrOverload);
		// the old C move id stays loadable (a stale cooldown / binding): it is the hold half of C now
		IronManEraOne.register(OVERLOAD_ID, EraOneMk1Moves.tap((p, suit, m) -> tryOverload(p, suit)));
	}

	// ================================================================== R: repulsor / charged repulsor

	/** 12, a single palm bolt at the aim (the lock first). */
	private static boolean repulsor(ServerPlayer p, IronManSuit suit, IronManComicKit.Move m) {
		IronManComicAccess.repulsor(p, m.damage(), REPULSOR_RANGE, IronManComicAccess.BEAM_REPULSOR);
		return true;
	}

	/**
	 * HOLD: the press commits (pays, cooldown) and spins the palm up; the release fires -- {@link #CHARGED_DAMAGE} after a 1 s
	 * charge, less (down to half) if let go sooner -- through the first enemy into the one behind it. A 3 s hold fires itself.
	 */
	private static boolean chargedRepulsor(ServerPlayer p, IronManSuit suit, IronManComicKit.Move m, boolean pressed) {
		Rt r = EraOneMk2State.rt(p, suit);
		long now = p.level().getGameTime();
		if (pressed) {
			if (r.chargeStart != 0L) {
				return false;
			}
			r.chargeStart = now;
			IronManComicAccess.pose(p, IronManAbilityFx.MK2_CHARGING, 8);
			IronManSounds.move(p, IronManSounds.REPULSOR_CHARGE, 0.7f, 0.7f);
			return true;
		}
		if (r.chargeStart == 0L) {
			return false;
		}
		fireCharged(p, r, now);
		return false;
	}

	static void chargeWindup(ServerPlayer p, Rt r, long now) {
		long held = now - r.chargeStart;
		IronManAbilityFx.hold(p, IronManAbilityFx.MK2_CHARGING);
		ServerLevel level = IronManComicAccess.level(p);
		// v0.17.7 round 2 (user): both palms spin up together
		for (Vec3 palm : chargedPalms(p)) {
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, palm.x, palm.y, palm.z, (int) Math.min(6, 1 + held / 4), 0.06, 0.06, 0.06, 0.02);
			if (held % 2 == 0) {
				level.sendParticles(GOLD_SMALL, palm.x, palm.y, palm.z, 2, 0.08, 0.08, 0.08, 0.0);
			}
			if (held == CHARGE_TICKS) {
				level.sendParticles(ParticleTypes.END_ROD, palm.x, palm.y, palm.z, 10, 0.1, 0.1, 0.1, 0.05);
			}
		}
		if (held == CHARGE_TICKS) {
			IronManSounds.play(p, IronManSounds.REPULSOR_READY, 0.7f, 1.0f);
		} else if (held % 6 == 0) {
			IronManSounds.loop(p, IronManSounds.REPULSOR_CHARGE, 0.4f, 0.75f + Math.min(0.65f, held / 40f));
		}
		if (held >= CHARGE_MAX_HOLD) {
			fireCharged(p, r, now);
		}
	}

	/** The charge share 0.5..1 for a hold of {@code held} ticks (full at {@link #CHARGE_TICKS}). */
	public static float chargeShare(long held) {
		return (float) Math.max(0.5, Math.min(1.0, held / (double) CHARGE_TICKS));
	}

	private static void fireCharged(ServerPlayer p, Rt r, long now) {
		long held = now - r.chargeStart;
		r.chargeStart = 0L;
		IronManComicKit.Move m = IronManComicKit.byId("e1mk2_charged_repulsor");
		float dmg = (m == null ? CHARGED_DAMAGE : m.damage()) * chargeShare(held);
		boolean full = held >= CHARGE_TICKS;
		// v0.17.7 round 2 (user): from both palms -- the hit line runs from between them, each palm draws its own beam to the aim
		Vec3[] palms = chargedPalms(p);
		Vec3 from = palms[0].add(palms[1]).scale(0.5);
		Vec3 dir = IronManTargeting.aim(p, from, p.getLookAngle(), CHARGED_RANGE).normalize();
		// v0.17.7 (user): two hits of half -- the right palm now, the left palm a few ticks later on the same targets
		float each = dmg / CHARGED_HITS;
		List<LivingEntity> hits = chargedBolt(p, from, dir, each, full, new Vec3[] { palms[0] }, false);
		r.secondAt = now + CHARGED_SECOND_DELAY_TICKS;
		r.secondDamage = each;
		r.secondFull = full;
		r.secondDir = dir;
		r.secondIds.clear();
		for (LivingEntity e : hits) {
			r.secondIds.add(e.getId());
		}
		IronManComicAccess.pose(p, IronManAbilityFx.MK2_CHARGED_BLAST, IronManAbilityFx.MK2_BLAST_TICKS);
		IronManComicAccess.sound(p, IronManSounds.REPULSOR_CHARGED_BLAST, 1.1f, full ? 0.8f : 1.1f);
	}

	/**
	 * v0.17.7 round 2 (user): the two palms the Charged Repulsor fires from -- right then left, out in front at chest height,
	 * {@link #CHARGED_PALM_SPREAD} either side of the eye line (worked out here, not from the shared single-palm helper, so it
	 * is always both hands whichever arm a one-handed shot picks).
	 */
	public static Vec3[] chargedPalms(ServerPlayer p) {
		Vec3 look = p.getLookAngle();
		double s = p.getScale();
		Vec3 base = p.getEyePosition().add(look.scale(0.6 * s)).add(0, -0.35 * s, 0);
		Vec3 side = EraOneMk34Access.rightOf(p, look).scale(CHARGED_PALM_SPREAD * s);
		return new Vec3[] { base.add(side), base.subtract(side) };
	}

	/**
	 * The piercing bolt: the first {@link #CHARGED_PIERCE} enemies on the line from {@code from} take {@code dmg} each (one hit
	 * however many beams draw it). Drawn as two beams, one from each palm, meeting where the bolt stops. Returns the hits.
	 * Public for the tests.
	 */
	public static List<LivingEntity> chargedBolt(ServerPlayer p, Vec3 from, Vec3 dir, float dmg, boolean full) {
		return chargedBolt(p, from, dir, dmg, full, CHARGED_BOTH_HANDS ? chargedPalms(p) : new Vec3[] { from }, true);
	}

	/** One bolt drawn from {@code palms}; {@code knock} = the hits are knocked back (the Charged Repulsor's second hit only). */
	static List<LivingEntity> chargedBolt(ServerPlayer p, Vec3 from, Vec3 dir, float dmg, boolean full, Vec3[] palms, boolean knock) {
		double len = IronManComicAccess.wallDistance(p, from, dir, CHARGED_RANGE);
		List<LivingEntity> line = new ArrayList<>(IronManComicAccess.along(p, from, from.add(dir.scale(len)), CHARGED_WIDTH));
		line.removeIf(e -> e instanceof IronManHoloDecoyEntity);
		List<LivingEntity> hits = line.subList(0, Math.min(CHARGED_PIERCE, line.size()));
		// drawn out to the second target (or on to the wall when it only found one / none)
		double drawn = hits.size() >= CHARGED_PIERCE ? IronManComicAccess.centre(hits.get(hits.size() - 1)).distanceTo(from) : len;
		Vec3 end = from.add(dir.scale(drawn));
		ServerLevel level = IronManComicAccess.level(p);
		for (Vec3 palm : palms) {
			Vec3 to = end.subtract(palm);
			double l = to.length();
			if (l > 1.0e-3) {
				IronManComicAccess.beam(p, palm, to.scale(1.0 / l), l, full ? 0.8 : 0.55, true, IronManComicAccess.BEAM_CHARGED, 0f, 0);
			}
			// a muzzle flash on each palm
			level.sendParticles(ParticleTypes.FLASH, palm.x, palm.y, palm.z, 1, 0, 0, 0, 0);
			level.sendParticles(ParticleTypes.END_ROD, palm.x, palm.y, palm.z, 6, 0.05, 0.05, 0.05, 0.08);
			level.sendParticles(GOLD, palm.x, palm.y, palm.z, 4, 0.08, 0.08, 0.08, 0.0);
		}
		for (LivingEntity e : hits) {
			if (IronManComicAccess.hit(p, e, dmg) && knock) {
				IronManComicAccess.shove(e, from, full ? CHARGED_KNOCK : CHARGED_KNOCK * 0.6, 0.2);
			}
			Vec3 c = IronManComicAccess.centre(e);
			level.sendParticles(ParticleTypes.FLASH, c.x, c.y, c.z, 1, 0, 0, 0, 0);
			level.sendParticles(GOLD, c.x, c.y, c.z, 10, 0.3, 0.3, 0.3, 0.0);
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 14, 0.3, 0.3, 0.3, 0.2);
		}
		return new ArrayList<>(hits);
	}

	/**
	 * v0.17.7 (user): the Charged Repulsor's second hit -- the left palm's bolt onto the targets the first one hit (wherever they
	 * are now, if still in range and in sight of the palm), the other half of the damage, knocked back. Missed with the first =
	 * the second bolt only draws along the same line.
	 */
	static void chargedSecond(ServerPlayer p, EraOneMk2State.Rt r) {
		r.secondAt = 0L;
		Vec3 palm = chargedPalms(p)[1];
		ServerLevel level = IronManComicAccess.level(p);
		int landed = 0;
		for (int id : r.secondIds) {
			if (!(level.getEntity(id) instanceof LivingEntity e) || !e.isAlive() || e.distanceTo(p) > CHARGED_RANGE + 4.0) {
				continue;
			}
			Vec3 c = IronManComicAccess.centre(e);
			Vec3 to = c.subtract(palm);
			double l = to.length();
			if (l > 1.0e-3) {
				IronManComicAccess.beam(p, palm, to.scale(1.0 / l), l, r.secondFull ? 0.8 : 0.55, true, IronManComicAccess.BEAM_CHARGED, 0f, 0);
			}
			e.invulnerableTime = 0; // a separate hit a few ticks after the first, never eaten by its hurt cooldown
			if (IronManComicAccess.hit(p, e, r.secondDamage)) {
				IronManComicAccess.shove(e, palm, r.secondFull ? CHARGED_KNOCK : CHARGED_KNOCK * 0.6, 0.2);
			}
			level.sendParticles(ParticleTypes.FLASH, c.x, c.y, c.z, 1, 0, 0, 0, 0);
			level.sendParticles(GOLD, c.x, c.y, c.z, 10, 0.3, 0.3, 0.3, 0.0);
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 14, 0.3, 0.3, 0.3, 0.2);
			landed++;
		}
		if (landed == 0 && r.secondDir != null) {
			double len = IronManComicAccess.wallDistance(p, palm, r.secondDir, CHARGED_RANGE);
			IronManComicAccess.beam(p, palm, r.secondDir, len, r.secondFull ? 0.8 : 0.55, true, IronManComicAccess.BEAM_CHARGED, 0f, 0);
		}
		r.secondIds.clear();
		level.sendParticles(ParticleTypes.FLASH, palm.x, palm.y, palm.z, 1, 0, 0, 0, 0);
		level.sendParticles(GOLD, palm.x, palm.y, palm.z, 4, 0.08, 0.08, 0.08, 0.0);
		IronManComicAccess.sound(p, IronManSounds.REPULSOR_CHARGED_BLAST, 0.9f, r.secondFull ? 0.9f : 1.2f);
	}

	// ================================================================== G: golden uppercut / skate charge

	/** 14 and the mob is thrown straight up (~5 blocks). A swing at nothing still goes off. */
	private static boolean goldUppercut(ServerPlayer p, IronManSuit suit, IronManComicKit.Move m) {
		LivingEntity t = IronManComicAccess.target(p, UPPERCUT_REACH);
		if (t == null) {
			var close = IronManComicAccess.cone(p, p.getEyePosition(), p.getLookAngle(), UPPERCUT_REACH, 40.0);
			t = close.isEmpty() ? null : close.get(0);
		}
		IronManComicAccess.pose(p, IronManAbilityFx.PUNCH, 12);
		IronManSounds.move(p, IronManSounds.PUNCH, 1.1f, 0.9f);
		if (t == null) {
			IronManSounds.play(p, SoundEvents.PLAYER_ATTACK_WEAK, 0.8f, 0.8f);
			return true;
		}
		IronManComicAccess.hit(p, t, m.damage());
		double resist = 1.0 - Math.min(0.9, t.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) * 0.6);
		Vec3 v = t.getDeltaMovement();
		t.setDeltaMovement(v.x * 0.2, UPPERCUT_LAUNCH * resist, v.z * 0.2);
		t.hurtMarked = true;
		t.hasImpulse = true;
		ServerLevel level = IronManComicAccess.level(p);
		Vec3 c = IronManComicAccess.centre(t);
		level.sendParticles(ParticleTypes.CRIT, c.x, c.y, c.z, 20, 0.3, 0.4, 0.3, 0.3);
		for (int i = 0; i < 6; i++) {
			level.sendParticles(GOLD, c.x, c.y - 0.6 + i * 0.35, c.z, 3, 0.15, 0.05, 0.15, 0.0);
		}
		IronManComicAccess.soundAt(level, c, SoundEvents.PLAYER_ATTACK_STRONG, 1.2f, 0.7f);
		return true;
	}

	/** How far a Skate Charge goes right now ({@link #SKATE_CHARGE_SKATING_BLOCKS} with the skates out). */
	public static double skateChargeBlocks(Player p) {
		return skatesOn(p) ? SKATE_CHARGE_SKATING_BLOCKS : SKATE_CHARGE_BLOCKS;
	}

	/**
	 * A fast low charge along the look, kept level (horizontal): {@link #SKATE_CHARGE_DAMAGE} to everything within
	 * {@link #SKATE_CHARGE_WIDTH} of the path, each once, knocked aside off the line. Stops at a wall. Fall-safe until you land.
	 */
	private static boolean skateCharge(ServerPlayer p, IronManSuit suit, IronManComicKit.Move m) {
		Rt r = EraOneMk2State.rt(p, suit);
		Vec3 dir = EraOneMk1Moves.flatLook(p);
		Vec3 from = p.position();
		double blocks = skateChargeBlocks(p);
		// how far it really gets: the first wall at knee or chest height
		double knee = IronManComicAccess.wallDistance(p, from.add(0, 0.4, 0), dir, blocks);
		double chest = IronManComicAccess.wallDistance(p, from.add(0, 1.2, 0), dir, blocks);
		r.chargeFrom = from;
		r.chargeDir = dir;
		r.chargeLen = Math.max(0.0, Math.min(knee, chest) - 0.4);
		r.chargeTick = 0;
		r.chargeDamage = m.damage();
		r.chargeHit.clear();
		r.chargeSafeUntil = p.level().getGameTime() + SKATE_CHARGE_SAFE_TICKS;
		p.resetFallDistance();
		IronManComicAccess.launch(p, dir.scale(SKATE_CHARGE_SPEED).add(0, p.onGround() ? 0.05 : 0.0, 0));
		IronManComicAccess.pose(p, IronManAbilityFx.MK2_SKATE_CHARGE, IronManAbilityFx.MK2_SKATE_CHARGE_TICKS);
		IronManComicAccess.sound(p, IronManSounds.DASH, 1.0f, 1.2f);
		IronManSounds.play(p, IronManSounds.THRUSTER, 0.9f, 1.5f);
		ServerLevel level = IronManComicAccess.level(p);
		level.sendParticles(ParticleTypes.FLAME, p.getX(), p.getY() + 0.05, p.getZ(), 16, 0.3, 0.02, 0.3, 0.05);
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.getX(), p.getY() + 0.05, p.getZ(), 12, 0.3, 0.02, 0.3, 0.12);
		r.charging = chargeTick(p, r);
		return true;
	}

	/**
	 * One tick of the Skate Charge: the stretch of the path covered this tick (by the charge's own clock, so it is the same for
	 * every player whatever their ping) hits what is on it; the wearer is kept moving at the charge speed. False when done.
	 */
	static boolean chargeTick(ServerPlayer p, Rt r) {
		r.chargeTick++;
		double a = Math.min(r.chargeLen, (r.chargeTick - 1) * SKATE_CHARGE_SPEED);
		double b = Math.min(r.chargeLen, r.chargeTick * SKATE_CHARGE_SPEED);
		Vec3 pa = r.chargeFrom.add(r.chargeDir.scale(a)).add(0, 0.9, 0);
		Vec3 pb = r.chargeFrom.add(r.chargeDir.scale(Math.max(b, a + 0.5))).add(0, 0.9, 0);
		ServerLevel level = IronManComicAccess.level(p);
		Vec3 side = new Vec3(-r.chargeDir.z, 0, r.chargeDir.x);
		for (LivingEntity e : IronManComicAccess.along(p, pa, pb, SKATE_CHARGE_WIDTH)) {
			if (e instanceof IronManHoloDecoyEntity || !r.chargeHit.add(e.getId())) {
				continue;
			}
			IronManComicAccess.hit(p, e, r.chargeDamage);
			// knocked aside off the line (to whichever side of it they stand), a little along it, popped up
			Vec3 off = e.position().subtract(r.chargeFrom);
			double s = Math.signum(off.dot(side));
			Vec3 push = side.scale(s == 0 ? 1 : s).scale(SKATE_CHARGE_KNOCK).add(r.chargeDir.scale(0.4));
			double resist = 1.0 - Math.min(0.9, e.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
			e.setDeltaMovement(push.scale(resist).add(0, SKATE_CHARGE_LIFT, 0));
			e.hurtMarked = true;
			e.hasImpulse = true;
			Vec3 c = IronManComicAccess.centre(e);
			level.sendParticles(ParticleTypes.CRIT, c.x, c.y, c.z, 16, 0.3, 0.3, 0.3, 0.25);
			level.sendParticles(GOLD, c.x, c.y, c.z, 6, 0.25, 0.3, 0.25, 0.0);
			IronManComicAccess.soundAt(level, c, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.1f, 0.8f);
		}
		p.resetFallDistance();
		level.sendParticles(ParticleTypes.FLAME, p.getX(), p.getY() + 0.1, p.getZ(), 4, 0.2, 0.02, 0.2, 0.02);
		level.sendParticles(GOLD_SMALL, p.getX(), p.getY() + 0.2, p.getZ(), 3, 0.25, 0.1, 0.25, 0.0);
		boolean done = b >= r.chargeLen - 1.0e-3 || r.chargeTick > 20;
		if (done) {
			// brake: the momentum is cut so the charge stops where it said it would
			Vec3 v = p.getDeltaMovement();
			IronManComicAccess.launch(p, new Vec3(v.x * 0.15, Math.min(v.y, 0.0), v.z * 0.15));
			return false;
		}
		Vec3 v = p.getDeltaMovement();
		IronManComicAccess.launch(p, new Vec3(r.chargeDir.x * SKATE_CHARGE_SPEED, Math.min(v.y, 0.1), r.chargeDir.z * SKATE_CHARGE_SPEED));
		return true;
	}

	// ================================================================== X: jet skates / boot jets

	/** Are the Jet Skates out on {@code p}? Either side: the speed modifier rides on the synced speed attribute. */
	public static boolean skatesOn(Player p) {
		AttributeInstance a = p.getAttribute(Attributes.MOVEMENT_SPEED);
		return a != null && a.hasModifier(SKATES_SPEED_ID);
	}

	/** The old X binding (the skates' own id): the toggle. Folding away is free and starts no cooldown. */
	private static boolean jetSkates(ServerPlayer p, IronManSuit suit, IronManComicKit.Move m) {
		return toggleSkates(p, EraOneMk2State.rt(p, suit));
	}

	/** The skates fold out of the boots (or away again). True when they came out. */
	static boolean toggleSkates(ServerPlayer p, Rt r) {
		if (r.skates) {
			EraOneMk2State.foldSkates(p, r, true);
			return false;
		}
		String refuse = EraOneMk2State.skateRefusal(p);
		if (refuse != null) {
			p.displayClientMessage(Component.translatable("message.projecthero.ironman.e1mk2." + refuse), true);
			return false;
		}
		EraOneMk2State.unfoldSkates(p, r);
		return true;
	}

	/**
	 * The X tap. Mid-launch in the air with the re-boost unspent: the one re-boost (cooldown untouched, its own small cost).
	 * Otherwise a fresh launch, which checks and pays its own cooldown / energy (the kit row's are 0). Always false for the router.
	 */
	private static boolean bootJetsKey(ServerPlayer p, IronManSuit suit, IronManComicKit.Move m) {
		Rt r = EraOneMk2State.rt(p, suit);
		long now = p.level().getGameTime();
		if (r.jetsSafeUntil > now && !r.jetsReboosted && !p.onGround() && !EraOneMk2State.inWater(p)) {
			if (IronManEraOne.canPayAmount(p, suit, BOOT_JETS_REBOOST_ENERGY)) {
				reboost(p, r, now);
				IronManEraOne.payAmount(p, suit, BOOT_JETS_REBOOST_ENERGY);
			}
			return false;
		}
		if (!cooledDown(p, suit, BOOT_JETS_ID) || !IronManEraOne.canPayAmount(p, suit, BOOT_JETS_ENERGY)) {
			return false;
		}
		bootJets(p, r, now);
		TonyStark.triggerCooldown(p, suit.id(), BOOT_JETS_ID, BOOT_JETS_COOLDOWN_TICKS);
		IronManEraOne.payAmount(p, suit, BOOT_JETS_ENERGY);
		return false;
	}

	/** A burst on the boot jets: ~8 blocks straight up, then the steerable glide ({@code EraOneMk2State.jetsTick}). Fall-safe. */
	private static void bootJets(ServerPlayer p, Rt r, long now) {
		Vec3 v = p.getDeltaMovement();
		IronManComicAccess.launch(p, new Vec3(v.x * 0.4, BOOT_JETS_VY, v.z * 0.4));
		r.jetsStart = now;
		r.jetsGlideStart = 0L;
		r.jetsReboosted = false;
		r.jetsSafeUntil = now + BOOT_JETS_SAFE_TICKS;
		p.resetFallDistance();
		ServerLevel level = IronManComicAccess.level(p);
		level.sendParticles(ParticleTypes.FLAME, p.getX(), p.getY(), p.getZ(), 24, 0.2, 0.05, 0.2, 0.06);
		level.sendParticles(GOLD, p.getX(), p.getY() + 0.1, p.getZ(), 12, 0.3, 0.05, 0.3, 0.0);
		level.sendParticles(ParticleTypes.CLOUD, p.getX(), p.getY(), p.getZ(), 14, 0.4, 0.05, 0.4, 0.04);
		IronManComicAccess.groundRing(level, p.position(), 1.2, 12);
		IronManComicAccess.pose(p, IronManAbilityFx.MK2_BOOT_JETS, IronManAbilityFx.MK2_BOOT_JETS_TICKS);
		IronManComicAccess.sound(p, IronManSounds.FLIGHT_BURST, 1.0f, 1.25f);
		IronManSounds.play(p, IronManSounds.THRUSTER, 0.9f, 1.2f);
	}

	/** The one mid-air re-boost per launch: back up, a kick along the look, the glide starts again at the new top. */
	private static void reboost(ServerPlayer p, Rt r, long now) {
		Vec3 v = p.getDeltaMovement();
		Vec3 kick = EraOneMk1Moves.flatLook(p).scale(BOOT_JETS_REBOOST_KICK);
		IronManComicAccess.launch(p, new Vec3(v.x * 0.5 + kick.x, BOOT_JETS_REBOOST_VY, v.z * 0.5 + kick.z));
		r.jetsReboosted = true;
		r.jetsStart = now;
		r.jetsGlideStart = 0L;
		r.jetsSafeUntil = now + BOOT_JETS_SAFE_TICKS;
		p.resetFallDistance();
		ServerLevel level = IronManComicAccess.level(p);
		level.sendParticles(ParticleTypes.FLAME, p.getX(), p.getY(), p.getZ(), 16, 0.15, 0.05, 0.15, 0.05);
		level.sendParticles(GOLD, p.getX(), p.getY(), p.getZ(), 8, 0.25, 0.05, 0.25, 0.0);
		level.sendParticles(ParticleTypes.CLOUD, p.getX(), p.getY() - 0.2, p.getZ(), 8, 0.3, 0.05, 0.3, 0.03);
		IronManComicAccess.ring(level, p.position(), 0.9, ParticleTypes.FLAME, 12);
		IronManComicAccess.pose(p, IronManAbilityFx.MK2_BOOT_JETS, IronManAbilityFx.MK2_BOOT_JETS_TICKS);
		IronManComicAccess.sound(p, IronManSounds.FLIGHT_BURST, 0.8f, 1.45f);
	}

	/** Can {@code p} re-boost right now (mid-launch, in the air, not used yet)? For the tests and the HUD. */
	public static boolean canReboost(ServerPlayer p) {
		Rt r = EraOneMk2State.peek(p);
		return r != null && r.jetsSafeUntil > p.level().getGameTime() && !r.jetsReboosted && !p.onGround();
	}

	/**
	 * The Shift+X key (a HOLD key with no kit cooldown / energy, in {@code skipsEnergyGate}). The press marks the time; held
	 * {@link #SKATES_HOLD_TICKS} the Jet Skates toggle right then ({@code EraOneMk2State} tick); let go before that and it is the
	 * Magnetic Swing. Only ever one of the two per press. Always false for the router.
	 */
	private static boolean swingOrSkates(ServerPlayer p, IronManSuit suit, IronManComicKit.Move m, boolean pressed) {
		Rt r = EraOneMk2State.rt(p, suit);
		long now = p.level().getGameTime();
		if (pressed) {
			r.xDownAt = now;
			r.xHeld = true;
			r.xHoldDone = false;
			return false;
		}
		if (!r.xHeld) {
			return false;
		}
		r.xHeld = false;
		if (r.xHoldDone) {
			return false; // the hold already toggled the skates
		}
		if (now - r.xDownAt >= SKATES_HOLD_TICKS) {
			r.xHoldDone = true;
			toggleSkates(p, r);
		} else {
			trySwing(p, suit, r);
		}
		return false;
	}

	/** While Shift+X is held: the reach-for-the-boots pose from a few ticks in, and the skates toggle the tick it reaches 2 s. */
	static void xHoldTick(ServerPlayer p, Rt r, long now) {
		if (r.xHoldDone) {
			return;
		}
		long held = now - r.xDownAt;
		if (held >= 6) {
			IronManAbilityFx.hold(p, IronManAbilityFx.MK2_SKATES_HOLD);
			if (held % 4 == 0) {
				ServerLevel level = IronManComicAccess.level(p);
				level.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.getX(), p.getY() + 0.1, p.getZ(), 1 + (int) (held / 10), 0.25, 0.03, 0.25, 0.04);
				level.sendParticles(GOLD_SMALL, p.getX(), p.getY() + 0.15, p.getZ(), 2, 0.25, 0.05, 0.25, 0.0);
			}
			if (held == 8) {
				IronManSounds.play(p, IronManSounds.SERVO, 0.5f, 1.3f);
			}
		}
		if (held >= SKATES_HOLD_TICKS) {
			r.xHoldDone = true;
			toggleSkates(p, r);
		}
	}

	/** Gametests: Shift+X released after {@code holdTicks} (under 40 = the swing, else the skates toggle). True when either went off. */
	public static boolean shiftXForTests(ServerPlayer p, IronManSuit suit, int holdTicks) {
		Rt r = EraOneMk2State.rt(p, suit);
		r.xDownAt = p.level().getGameTime() - holdTicks;
		r.xHeld = false;
		r.xHoldDone = false;
		if (holdTicks >= SKATES_HOLD_TICKS) {
			boolean was = r.skates;
			toggleSkates(p, r);
			return was != r.skates;
		}
		return trySwing(p, suit, r);
	}

	/** The block the Magnetic Swing would latch onto right now (the look within {@link #SWING_RANGE}, high enough), or null. */
	public static Vec3 swingAnchor(ServerPlayer p) {
		Vec3 eye = p.getEyePosition();
		Vec3 look = p.getLookAngle();
		var hit = p.level().clip(new net.minecraft.world.level.ClipContext(eye, eye.add(look.scale(SWING_RANGE)),
				net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, p));
		if (hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS) {
			return null;
		}
		Vec3 at = hit.getLocation();
		return at.y >= p.getY() + SWING_MIN_ABOVE ? at : null;
	}

	private static boolean trySwing(ServerPlayer p, IronManSuit suit, Rt r) {
		if (!cooledDown(p, suit, SWING_ID)) {
			return false;
		}
		Vec3 anchor = swingAnchor(p);
		if (anchor == null) {
			// nothing to latch onto: no cooldown, nothing paid
			p.displayClientMessage(Component.translatable("message.projecthero.ironman.e1mk2.swing_no_anchor"), true);
			IronManSounds.play(p, SoundEvents.CHAIN_HIT, 0.6f, 1.4f);
			return false;
		}
		if (!IronManEraOne.canPayAmount(p, suit, SWING_ENERGY)) {
			return false;
		}
		startSwing(p, r, anchor);
		TonyStark.triggerCooldown(p, suit.id(), SWING_ID, SWING_COOLDOWN_TICKS);
		IronManEraOne.payAmount(p, suit, SWING_ENERGY);
		return true;
	}

	private static void startSwing(ServerPlayer p, Rt r, Vec3 anchor) {
		long now = p.level().getGameTime();
		Vec3 centre = p.position().add(0, 1.0, 0);
		Vec3 to = anchor.subtract(centre);
		double len = to.length();
		r.swinging = true;
		r.swingAnchor = anchor;
		// the tether snaps taut shorter than the gap, so the first ticks haul you up off the ground into the arc
		r.swingRope = Math.max(SWING_MIN_ROPE, len * SWING_ROPE_START);
		r.swingTick = 0;
		r.swingSafeUntil = now + SWING_SAFE_TICKS;
		// skates and a glide end: the tether takes over
		r.jetsGlideStart = 0L;
		Vec3 v = p.getDeltaMovement();
		Vec3 yank = len < 1.0e-3 ? Vec3.ZERO : to.scale(SWING_YANK / len);
		r.swingVel = new Vec3(v.x, Math.max(v.y, 0.0), v.z).add(yank).add(0, p.onGround() ? SWING_YANK_LIFT : 0.0, 0);
		p.resetFallDistance();
		IronManComicAccess.launch(p, r.swingVel);
		ServerLevel level = IronManComicAccess.level(p);
		Vec3 palm = IronManComicAccess.palm(p);
		IronManComicAccess.line(level, palm, anchor, ParticleTypes.ELECTRIC_SPARK, 2.0);
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, anchor.x, anchor.y, anchor.z, 16, 0.2, 0.2, 0.2, 0.15);
		level.sendParticles(GOLD, anchor.x, anchor.y, anchor.z, 8, 0.15, 0.15, 0.15, 0.0);
		IronManComicAccess.pose(p, IronManAbilityFx.MK2_SWING, 8);
		IronManComicAccess.soundAt(level, anchor, SoundEvents.CHAIN_PLACE, 1.0f, 0.8f);
		IronManComicAccess.soundAt(level, palm, SoundEvents.BEACON_ACTIVATE, 0.6f, 1.9f);
		IronManSounds.play(p, IronManSounds.THRUSTER, 0.6f, 1.5f);
	}

	/**
	 * One tick of the Magnetic Swing, a pendulum on the server's own velocity (the client's is not known here): gravity, the look
	 * pumping along the arc, the rope (reeling in for the first ticks) taking out any outward motion and pulling a stretched
	 * rope back in. It lets go on the rising forward arc, when it lands / hits water, or after {@link #SWING_MAX_TICKS}.
	 * False when done.
	 */
	static boolean swingTick(ServerPlayer p, Rt r, long now) {
		r.swingTick++;
		p.resetFallDistance();
		Vec3 pos = p.position().add(0, 1.0, 0);
		Vec3 d = pos.subtract(r.swingAnchor);
		double dist = d.length();
		Vec3 rhat = dist < 1.0e-4 ? new Vec3(0, -1, 0) : d.scale(1.0 / dist);
		Vec3 v = r.swingVel.add(0, -SWING_GRAVITY, 0);
		Vec3 look = EraOneMk1Moves.flatLook(p);
		Vec3 tan = look.subtract(rhat.scale(look.dot(rhat)));
		if (tan.lengthSqr() > 1.0e-4) {
			v = v.add(tan.normalize().scale(SWING_PUMP));
		}
		if (r.swingTick <= SWING_REEL_TICKS) {
			r.swingRope = Math.max(SWING_MIN_ROPE, r.swingRope - SWING_REEL_PER_TICK);
		}
		double out = v.dot(rhat);
		if (dist >= r.swingRope - 0.05 && out > 0) {
			v = v.subtract(rhat.scale(out));
		}
		if (dist > r.swingRope) {
			v = v.subtract(rhat.scale((dist - r.swingRope) * 0.5));
		}
		if (v.length() > SWING_MAX_SPEED) {
			v = v.normalize().scale(SWING_MAX_SPEED);
		}
		r.swingVel = v;
		ServerLevel level = IronManComicAccess.level(p);
		IronManAbilityFx.hold(p, IronManAbilityFx.MK2_SWING);
		if (now % 2 == 0) {
			IronManComicAccess.line(level, IronManComicAccess.palm(p), r.swingAnchor, ParticleTypes.ELECTRIC_SPARK, 0.8);
		}
		if (now % 3 == 0) {
			IronManComicAccess.line(level, IronManComicAccess.palm(p), r.swingAnchor, GOLD_SMALL, 0.6);
			level.sendParticles(ParticleTypes.SMALL_FLAME, p.getX(), p.getY(), p.getZ(), 1, 0.1, 0.02, 0.1, 0.0);
		}
		if (now % 10 == 0) {
			IronManSounds.loop(p, IronManSounds.THRUSTER, 0.25f, 1.6f);
		}
		boolean ahead = d.x * v.x + d.z * v.z > 0; // past under the anchor and moving away from it
		boolean landed = r.swingTick > SWING_MIN_TICKS && v.y <= 0 && (p.onGround() || p.isInWater());
		boolean arcDone = r.swingTick > SWING_MIN_TICKS && ahead && v.y > 0.02;
		if (landed || arcDone || r.swingTick >= SWING_MAX_TICKS) {
			releaseSwing(p, r, now, !landed);
			return false;
		}
		IronManComicAccess.launch(p, v);
		return true;
	}

	/** Let go of the tether ({@code fling} = in the air off the arc: a boost and a lift). Fall-safe until the landing. */
	static void releaseSwing(ServerPlayer p, Rt r, long now, boolean fling) {
		r.swinging = false;
		r.swingSafeUntil = now + SWING_SAFE_TICKS;
		p.resetFallDistance();
		if (fling) {
			Vec3 v = r.swingVel.scale(SWING_RELEASE_BOOST).add(0, SWING_RELEASE_LIFT, 0);
			IronManComicAccess.launch(p, v);
			IronManComicAccess.pose(p, IronManAbilityFx.MK2_SWING_RELEASE, IronManAbilityFx.MK2_SWING_RELEASE_TICKS);
			IronManComicAccess.sound(p, IronManSounds.FLIGHT_BURST, 0.6f, 1.6f);
		}
		if (r.swingAnchor != null) {
			ServerLevel level = IronManComicAccess.level(p);
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, r.swingAnchor.x, r.swingAnchor.y, r.swingAnchor.z, 8, 0.15, 0.15, 0.15, 0.1);
			IronManComicAccess.soundAt(level, r.swingAnchor, SoundEvents.CHAIN_BREAK, 0.7f, 1.3f);
		}
	}

	// ================================================================== Z: chest searchlight / image reproducer

	/** Is the searchlight on for {@code suitId}? Either side (the synced flag; the HUD's lit Z box). */
	public static boolean searchlightOn(TonyStarkState state, String suitId) {
		return state != null && SUIT.equals(suitId) && state.abilityReadyAt.getOrDefault(SUIT + "/" + SEARCHLIGHT_FLAG, 0L) == Long.MAX_VALUE;
	}

	/** Toggle: the chest lamp floods light ahead (switching it off is free and starts no cooldown). */
	private static boolean searchlight(ServerPlayer p, IronManSuit suit, IronManComicKit.Move m) {
		Rt r = EraOneMk2State.rt(p, suit);
		if (r.light) {
			EraOneMk2State.lightOff(p, r, true);
			return false;
		}
		EraOneMk2State.lightOn(p, r);
		return true;
	}

	/** Two gold holograms of you, either side, for {@link #DECOY_TICKS}: the hostile mobs after you go for them instead. */
	private static boolean imageReproducer(ServerPlayer p, IronManSuit suit, IronManComicKit.Move m) {
		Rt r = EraOneMk2State.rt(p, suit);
		EraOneMk2State.clearDecoys(p, r);
		ServerLevel level = IronManComicAccess.level(p);
		Vec3 look = EraOneMk1Moves.flatLook(p);
		Vec3 side = new Vec3(-look.z, 0, look.x);
		for (int i = 0; i < DECOY_COUNT; i++) {
			double s = (i % 2 == 0 ? 1 : -1) * DECOY_SPACING * (1 + i / 2);
			Vec3 at = p.position().add(side.scale(s)).add(look.scale(0.5));
			IronManHoloDecoyEntity d = IronManHoloDecoyEntity.spawn(level, p, at, DECOY_TICKS);
			if (d != null) {
				r.decoys.add(d.getUUID());
				level.sendParticles(GOLD, at.x, at.y + 1.0, at.z, 20, 0.3, 0.6, 0.3, 0.0);
				level.sendParticles(ParticleTypes.END_ROD, at.x, at.y + 1.0, at.z, 8, 0.25, 0.5, 0.25, 0.02);
			}
		}
		Vec3 chest = IronManComicAccess.chest(p);
		level.sendParticles(ParticleTypes.FLASH, chest.x, chest.y, chest.z, 1, 0, 0, 0, 0);
		IronManComicAccess.pose(p, IronManAbilityFx.MK2_IMAGE_REPRODUCER, IronManAbilityFx.MK2_IMAGE_TICKS);
		IronManComicAccess.soundAt(level, chest, SoundEvents.ILLUSIONER_MIRROR_MOVE, 1.0f, 1.3f);
		IronManComicAccess.soundAt(level, chest, SoundEvents.BEACON_POWER_SELECT, 0.7f, 1.8f);
		IronManSounds.play(p, IronManSounds.HUD_ON, 0.8f, 1.2f);
		return true;
	}

	// ================================================================== V: magnetic pull / reverse magnetism

	/** Everything loose or alive within 14 blocks is yanked in toward you (no damage). */
	private static boolean magneticPull(ServerPlayer p, IronManSuit suit, IronManComicKit.Move m) {
		ServerLevel level = IronManComicAccess.level(p);
		Vec3 to = p.position().add(EraOneMk1Moves.flatLook(p).scale(2.0));
		for (LivingEntity e : IronManComicAccess.around(p, p.position(), PULL_RADIUS)) {
			if (e instanceof IronManHoloDecoyEntity) {
				continue;
			}
			Vec3 d = to.subtract(e.position());
			double len = d.length();
			if (len < 0.8) {
				continue;
			}
			double strength = Math.min(2.2, 0.35 + len * 0.12)
					* (1.0 - Math.min(0.8, e.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE)));
			e.setDeltaMovement(d.scale(strength / len).add(0, 0.3, 0));
			e.hurtMarked = true;
			e.hasImpulse = true;
			IronManComicAccess.line(level, IronManComicAccess.palm(p), IronManComicAccess.centre(e), ParticleTypes.ELECTRIC_SPARK, 2.0);
		}
		IronManComicAccess.pullItems(p, to, PULL_RADIUS, 0.9);
		IronManComicAccess.ring(level, p.position().add(0, 1.0, 0), 2.0, ParticleTypes.ELECTRIC_SPARK, 20);
		IronManComicAccess.pose(p, IronManAbilityFx.COMIC_MAGNET, 14);
		IronManComicAccess.soundAt(level, p.position(), SoundEvents.BEACON_ACTIVATE, 0.8f, 1.9f);
		return true;
	}

	/**
	 * The magnets flipped: {@link #REVERSE_DAMAGE} to everything within {@link #REVERSE_RADIUS}, all of it (and loose items)
	 * thrown back, and for {@link #DEFLECT_TICKS} every projectile that comes near is turned back and never hurts you.
	 */
	private static boolean reverseMagnetism(ServerPlayer p, IronManSuit suit, IronManComicKit.Move m) {
		Rt r = EraOneMk2State.rt(p, suit);
		ServerLevel level = IronManComicAccess.level(p);
		Vec3 c = p.position().add(0, p.getBbHeight() * 0.5, 0);
		for (LivingEntity e : IronManComicAccess.around(p, c, REVERSE_RADIUS)) {
			if (e instanceof IronManHoloDecoyEntity) {
				continue;
			}
			IronManComicAccess.hit(p, e, m.damage());
			IronManComicAccess.shove(e, p.position(), REVERSE_KNOCK, REVERSE_LIFT);
			IronManComicAccess.line(level, c, IronManComicAccess.centre(e), ParticleTypes.ELECTRIC_SPARK, 2.0);
		}
		for (net.minecraft.world.entity.item.ItemEntity item : level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
				p.getBoundingBox().inflate(REVERSE_RADIUS))) {
			Vec3 away = item.position().subtract(p.position());
			away = away.lengthSqr() < 1.0e-4 ? EraOneMk1Moves.flatLook(p) : away.normalize();
			item.setDeltaMovement(away.scale(REVERSE_ITEM_PUSH).add(0, 0.3, 0));
			item.hurtMarked = true;
		}
		deflect(p, c);
		r.deflectUntil = p.level().getGameTime() + DEFLECT_TICKS;
		for (double rad = 1.0; rad <= REVERSE_RADIUS + 0.01; rad += 1.0) {
			IronManComicAccess.ring(level, c, rad, ParticleTypes.ELECTRIC_SPARK, (int) (10 + rad * 6));
		}
		IronManComicAccess.ring(level, c, REVERSE_RADIUS * 0.6, GOLD, 24);
		level.sendParticles(ParticleTypes.FLASH, c.x, c.y, c.z, 1, 0, 0, 0, 0);
		IronManComicAccess.pose(p, IronManAbilityFx.MK2_REVERSE_MAGNET, IronManAbilityFx.MK2_REVERSE_TICKS);
		IronManComicAccess.soundAt(level, c, SoundEvents.BEACON_DEACTIVATE, 1.0f, 1.8f);
		IronManComicAccess.soundAt(level, c, SoundEvents.GENERIC_EXPLODE.value(), 0.5f, 1.7f);
		IronManSounds.play(p, IronManSounds.SHIELD_UP, 0.9f, 1.4f);
		return true;
	}

	/** Turn back every projectile near the wearer that is not already theirs. Returns how many. Public for the tests. */
	public static int deflect(ServerPlayer p, Vec3 c) {
		int n = 0;
		ServerLevel level = IronManComicAccess.level(p);
		for (Projectile proj : level.getEntitiesOfClass(Projectile.class, p.getBoundingBox().inflate(DEFLECT_RADIUS))) {
			Entity owner = proj.getOwner();
			if (owner == p || proj.isRemoved()) {
				continue;
			}
			Vec3 v = proj.getDeltaMovement();
			Vec3 away = proj.position().subtract(c);
			if (away.lengthSqr() < 1.0e-4) {
				away = p.getLookAngle();
			}
			double speed = Math.max(0.6, v.length() * 0.9);
			proj.setDeltaMovement(away.normalize().scale(speed).add(0, 0.1, 0));
			proj.setOwner(p);
			proj.hurtMarked = true;
			proj.hasImpulse = true;
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, proj.getX(), proj.getY(), proj.getZ(), 10, 0.15, 0.15, 0.15, 0.15);
			IronManSounds.play(p, IronManSounds.SHIELD_DEFLECT, 0.8f, 1.3f);
			n++;
		}
		return n;
	}

	// ================================================================== C: ground pound (tap) / reactor overload (hold 1 s)

	/**
	 * The C key. The press marks the time; held {@link #OVERLOAD_HOLD_TICKS} the overload goes off right then (the tick does it,
	 * {@link #cHoldTick}); let go before that and it is the Ground Pound. Only ever one of the two per press. Each keeps its own
	 * cooldown and energy (checked and paid here, so one cooling down never blocks the other). Always false for the router.
	 */
	private static boolean poundOrOverload(ServerPlayer p, IronManSuit suit, IronManComicKit.Move m, boolean pressed) {
		Rt r = EraOneMk2State.rt(p, suit);
		long now = p.level().getGameTime();
		if (pressed) {
			r.cDownAt = now;
			r.cHeld = true;
			r.cOverloadDone = false;
			return false;
		}
		if (!r.cHeld) {
			return false;
		}
		r.cHeld = false;
		if (r.cOverloadDone) {
			return false; // the hold already went off
		}
		if (now - r.cDownAt >= OVERLOAD_HOLD_TICKS) {
			tryOverload(p, suit);
		} else {
			tryPound(p, suit);
		}
		return false;
	}

	/** While C is held: the charge pose from a few ticks in, and the overload the tick it reaches 1 s. */
	static void cHoldTick(ServerPlayer p, IronManSuit suit, Rt r, long now) {
		long held = now - r.cDownAt;
		if (r.cOverloadDone) {
			return;
		}
		if (held >= 4) {
			IronManAbilityFx.hold(p, IronManAbilityFx.MK2_OVERLOAD_CHARGE);
			if (held % 4 == 0) {
				Vec3 c = IronManComicAccess.chest(p);
				IronManComicAccess.level(p).sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 2 + (int) (held / 5), 0.15, 0.15, 0.15, 0.05);
				IronManComicAccess.level(p).sendParticles(GOLD_SMALL, c.x, c.y, c.z, 2, 0.2, 0.2, 0.2, 0.0);
			}
			if (held == 6) {
				IronManSounds.play(p, IronManSounds.REPULSOR_CHARGE, 0.6f, 0.8f);
			}
		}
		if (held >= OVERLOAD_HOLD_TICKS && suit != null) {
			r.cOverloadDone = true;
			tryOverload(p, suit);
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

	private static boolean tryPound(ServerPlayer p, IronManSuit suit) {
		if (!cooledDown(p, suit, POUND_ID) || !IronManEraOne.canPayAmount(p, suit, POUND_ENERGY)) {
			return false;
		}
		groundPound(p, suit);
		TonyStark.triggerCooldown(p, suit.id(), POUND_ID, POUND_COOLDOWN_TICKS);
		IronManEraOne.payAmount(p, suit, POUND_ENERGY);
		return true;
	}

	private static boolean tryOverload(ServerPlayer p, IronManSuit suit) {
		if (!cooledDown(p, suit, OVERLOAD_ID) || !IronManEraOne.canPayAmount(p, suit, OVERLOAD_ENERGY)) {
			return false;
		}
		// the Mk I's overload (it arms EraOneMk12State's x2, read by IronManComicState for every hit)
		EraOneMk1Moves.reactorOverload(p, suit, IronManComicKit.byId(POUND_ID));
		TonyStark.triggerCooldown(p, suit.id(), OVERLOAD_ID, OVERLOAD_COOLDOWN_TICKS);
		IronManEraOne.payAmount(p, suit, OVERLOAD_ENERGY);
		return true;
	}

	/** Gametests: C as a tap ({@code holdTicks} under 20) or a hold, released now. True when either move went off. */
	public static boolean cKeyForTests(ServerPlayer p, IronManSuit suit, int holdTicks) {
		Rt r = EraOneMk2State.rt(p, suit);
		r.cDownAt = p.level().getGameTime() - holdTicks;
		r.cHeld = false;
		r.cOverloadDone = false;
		return holdTicks >= OVERLOAD_HOLD_TICKS ? tryOverload(p, suit) : tryPound(p, suit);
	}

	/** Is {@code p} high enough off the ground for the diving Ground Pound? */
	public static boolean airborne(ServerPlayer p) {
		return !p.onGround() && EraOneMk12State.groundGap(p, POUND_MIN_AIR + 0.8) >= POUND_MIN_AIR;
	}

	/**
	 * From the air: the suit drives straight down and slams on landing. On the ground (round 3): the boot jets launch you up
	 * ~5 blocks first, then the same dive and slam from the top (16 within 4).
	 */
	private static void groundPound(ServerPlayer p, IronManSuit suit) {
		Rt r = EraOneMk2State.rt(p, suit);
		r.pounding = true;
		r.poundStart = p.level().getGameTime();
		p.resetFallDistance();
		if (!airborne(p)) {
			r.poundLaunching = true;
			IronManComicAccess.launch(p, new Vec3(p.getDeltaMovement().x * 0.2, POUND_LAUNCH_VY, p.getDeltaMovement().z * 0.2));
			IronManComicAccess.pose(p, IronManAbilityFx.MK2_BOOT_JETS, IronManAbilityFx.MK2_BOOT_JETS_TICKS);
			IronManComicAccess.sound(p, IronManSounds.FLIGHT_BURST, 1.0f, 0.9f);
			ServerLevel level = IronManComicAccess.level(p);
			level.sendParticles(ParticleTypes.FLAME, p.getX(), p.getY() + 0.1, p.getZ(), 18, 0.2, 0.05, 0.2, 0.06);
			level.sendParticles(ParticleTypes.CLOUD, p.getX(), p.getY() + 0.1, p.getZ(), 10, 0.3, 0.05, 0.3, 0.05);
			return;
		}
		r.poundLaunching = false;
		startDive(p);
	}

	private static void startDive(ServerPlayer p) {
		IronManComicAccess.launch(p, new Vec3(p.getDeltaMovement().x * 0.3, POUND_DIVE_VY, p.getDeltaMovement().z * 0.3));
		IronManComicAccess.pose(p, IronManAbilityFx.MK2_POUND_DIVE, 14);
		IronManComicAccess.sound(p, IronManSounds.FLIGHT_BURST, 1.0f, 0.6f);
	}

	static void poundTick(ServerPlayer p, Rt r, long now) {
		p.resetFallDistance();
		ServerLevel level = IronManComicAccess.level(p);
		if (r.poundLaunching) {
			long age = now - r.poundStart;
			level.sendParticles(ParticleTypes.FLAME, p.getX(), p.getY() - 0.1, p.getZ(), 3, 0.12, 0.05, 0.12, 0.02);
			boolean top = age > 3 && (p.getDeltaMovement().y <= 0.0 || age >= EraOneMk2State.riseTicks(POUND_LAUNCH_VY))
					|| age >= POUND_LAUNCH_MAX_TICKS;
			if (!top) {
				return;
			}
			// the top of the launch: the dive starts here and pounds as if from the air
			r.poundLaunching = false;
			r.poundStart = now;
			startDive(p);
			return;
		}
		IronManAbilityFx.hold(p, IronManAbilityFx.MK2_POUND_DIVE);
		level.sendParticles(ParticleTypes.FLAME, p.getX(), p.getY() + 1.5, p.getZ(), 4, 0.2, 0.3, 0.2, 0.02);
		level.sendParticles(GOLD, p.getX(), p.getY() + 1.0, p.getZ(), 2, 0.2, 0.4, 0.2, 0.0);
		boolean landed = p.onGround() || p.isInWater() || EraOneMk12State.groundGap(p, 2.0) < 0.6 || now - r.poundStart >= POUND_MAX_TICKS;
		if (!landed) {
			if (p.getDeltaMovement().y > -1.8) {
				IronManComicAccess.launch(p, new Vec3(p.getDeltaMovement().x * 0.5, POUND_DIVE_VY, p.getDeltaMovement().z * 0.5));
			}
			return;
		}
		r.pounding = false;
		slam(p, true);
	}

	/** The slam: 16 within 4 from a dive, 10 within 3 from the ground; gold shock rings, cracked ground. */
	private static void slam(ServerPlayer p, boolean fromAir) {
		float dmg = fromAir ? POUND_AIR_DAMAGE : POUND_GROUND_DAMAGE;
		double radius = fromAir ? POUND_AIR_RADIUS : POUND_GROUND_RADIUS;
		ServerLevel level = IronManComicAccess.level(p);
		Vec3 c = p.position();
		for (LivingEntity e : IronManComicAccess.around(p, c.add(0, 0.5, 0), radius)) {
			if (e instanceof IronManHoloDecoyEntity) {
				continue;
			}
			IronManComicAccess.hit(p, e, dmg);
			IronManComicAccess.shove(e, c, fromAir ? 1.3 : 0.9, fromAir ? 0.55 : 0.4);
		}
		IronManComicAccess.groundRing(level, c, radius * 0.5, 16);
		IronManComicAccess.groundRing(level, c, radius, 26);
		IronManComicAccess.ring(level, c.add(0, 0.3, 0), radius * 0.7, GOLD, 24);
		level.sendParticles(ParticleTypes.EXPLOSION, c.x, c.y + 0.3, c.z, fromAir ? 2 : 1, 0.4, 0.1, 0.4, 0);
		IronManComicAccess.soundAt(level, c, SoundEvents.GENERIC_EXPLODE.value(), fromAir ? 1.0f : 0.7f, 0.75f);
		IronManComicAccess.soundAt(level, c, SoundEvents.ANVIL_LAND, 0.8f, fromAir ? 0.55f : 0.7f);
		IronManComicAccess.pose(p, IronManAbilityFx.MK2_POUND_SLAM, IronManAbilityFx.MK2_SLAM_TICKS);
		p.resetFallDistance();
	}
}
