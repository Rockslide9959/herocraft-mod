package com.projecthero.mod.ironman.ability.era1;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;

import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.hero.power.AbilityHelpers;
import com.projecthero.mod.ironman.IronManAbilityFx;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.IronManFlight;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.IronManTargeting;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.EraOneMk34Access;
import com.projecthero.mod.ironman.ability.IronManComicKit;
import com.projecthero.mod.ironman.data.TonyStarkState;
import com.projecthero.mod.ironman.suit.IronManSuit;
import com.projecthero.mod.ironman.suit.IronManSuits;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.RedstoneTorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 (user-approved) Era I: the Mk III CLASSIC moveset ({@code mark_iii}, ids {@code e1mk3_*}) -- the comics' Model 02 era:
 * red and gold, light, true flight, repulsors, magnetic tricks, the briefcase fold and recharging from electricity.
 * <pre>
 *   R        Repulsor Blast           12, a quick palm blast
 *   Shift+R  Repulsor Blast Barrage   hold: 10 shots x 7 over 1.5 s, alternating palms (stops on release)
 *   G        Servo Punch              15; in the air a flying punch that carries you into the target
 *   Shift+G  Dive Strike              from the air: rocket down where you aim, 20 within 4 (ground: a hop, then 20 within 3)
 *   Z        Oil Slick (round 3)      HOLD: spray oil down ahead from the oil reserve (100, 5/s spraying, +3/s back); puddles
 *                                     r 2.5 growing to 3 for 20 s: Slowness III + sliding; a Repulsor Blast through it
 *                                     explodes (10 within 3) and leaves it burning: 8/s + set alight, spreading along the oil
 *   Shift+Z  Unibeam (round 3)        2 s chest beam along the aim, 24 blocks, pierces: 20 every 0.25 s (BeamClash)
 *   X        Jet Boost                a fast ~8-block burst along the aim (flying: a short x1.8 speed boost)
 *   Shift+X  Hover Strike (round 3)   rise and hover 0.5 s locking onto the aim, then jet-dive into it: 16 to everything on
 *                                     the path (up to 14 blocks)
 *   V        Tractor Beam (v0.17.7)   the Mk IV's toggle beam (shared code): hold what you aim at, scroll the distance
 *   Shift+V  Power Tap                channel 3 s: +40% reactor next to redstone (within 2), +10% elsewhere; moving cancels
 *   C        Turbo Ram          tap: 15 to everything along a shoulder-first jet charge (10 blocks in the air, 6 on the ground)
 *   hold C   Reactor Overload   held 1 s: the next hit x2 (the Mk I's shared overload)
 *   Shift+C  Attache Fold       the suit folds into a Stark attache case item ({@link EraOneAttache})
 * </pre>
 * Every number the user sets is a named constant here (the kit table in {@link IronManComicKit} reads them). What the moves
 * leave running is {@link EraOneMk34State.P}. Passive: rain tops the reactor up (+1% every 2 s) and a lightning strike within
 * 8 blocks gives +15%.
 */
public final class EraOneMk3Moves {
	public static final String SUIT = "mark_iii";

	// ------------------------------------------------------------------ R: Repulsor Ray / Repulsor Barrage
	public static final float REPULSOR_DAMAGE = 12f;
	public static final int REPULSOR_COOLDOWN_TICKS = 20;
	public static final float REPULSOR_ENERGY = 8f;
	public static final double REPULSOR_RANGE = 40.0;
	/** Barrage (v0.17.7 user: 7 a shot, 10 shots): one every 3 ticks (all ten in 1.5 s), alternating palms; 2 energy a shot (20 in all, as before); cd 6 s. */
	public static final String BARRAGE_ID = "e1mk3_repulsor_barrage";
	public static final float BARRAGE_SHOT_DAMAGE = 7f;
	public static final int BARRAGE_SHOTS = 10;
	public static final int BARRAGE_INTERVAL_TICKS = 3;
	public static final int BARRAGE_COOLDOWN_TICKS = 6 * 20;
	public static final float BARRAGE_SHOT_ENERGY = 2f;

	// ------------------------------------------------------------------ G: Servo Punch / Dive Strike
	public static final float SERVO_PUNCH_DAMAGE = 15f; // v0.17.7 (user): 15 (was 14)
	public static final int SERVO_PUNCH_COOLDOWN_TICKS = 2 * 20;
	public static final float SERVO_PUNCH_ENERGY = 10f;
	public static final double SERVO_REACH = 4.0;
	public static final double SERVO_KNOCK = 1.4;
	/** In the air: a target within 7 blocks of the look is flown at (carried at 1.1 blocks a tick); none = a 3-block lunge. */
	public static final double SERVO_AIR_REACH = 7.0;
	public static final double SERVO_AIR_CARRY_SPEED = 1.1;
	public static final double SERVO_AIR_LUNGE_SPEED = 0.9;
	public static final float DIVE_DAMAGE = 20f; // v0.17.7 (user): 20 (was 16)
	public static final double DIVE_RADIUS = 4.0;
	public static final double DIVE_GROUND_RADIUS = 3.0;
	public static final int DIVE_COOLDOWN_TICKS = 8 * 20;
	public static final float DIVE_ENERGY = 20f;
	/** From the air: rocket down at 2.2 blocks a tick toward the ground where you aim (within 32), at most 2 s. */
	public static final double DIVE_SPEED = 2.2;
	public static final double DIVE_AIM_RANGE = 32.0;
	public static final int DIVE_MAX_TICKS = 40;
	/** On the ground: a short hop (1.5 blocks), the slam when you land (at the earliest 6 ticks in). */
	public static final double DIVE_HOP_VY = 0.6;
	public static final int DIVE_HOP_MIN_TICKS = 6;
	public static final double DIVE_KNOCK = 1.1;

	// ------------------------------------------------------------------ Z: Oil Slick (HOLD, round 3) / Unibeam (round 3)
	public static final String OIL_ID = "e1mk3_oil_slick";
	/** v0.17.7 round 3 (user): the suit's oil reserve -- max 100, 5 a second while spraying, 3 a second back when not. */
	public static final float OIL_MAX = 100f;
	public static final float OIL_DRAIN_PER_SECOND = 5f;
	public static final float OIL_RECHARGE_PER_SECOND = 3f;
	/** The reserve rides in the synced {@code abilityReadyAt} map under this key (whole units; absent = full) for the HUD. */
	public static final String OIL_LEVEL_KEY = "e1mk3_oil_level";
	/** Z with less than this left is refused ("oil empty"). */
	public static final float OIL_MIN_TO_SPRAY = 1f;
	/**
	 * While Z is held a squirt lands every this many ticks where the stream lands (round 4: every 2, was 4 -- twice the
	 * coverage a second).
	 */
	public static final int OIL_SPRAY_EVERY_TICKS = 2;
	/** The stream lands where the look meets the ground, kept 1.5 to 7 blocks ahead (round 4: was 5), looked for up to 12 down. */
	public static final double OIL_SPRAY_AHEAD_MIN = com.projecthero.mod.ironman.Mk3OilSpray.AHEAD_MIN;
	public static final double OIL_SPRAY_AHEAD_MAX = com.projecthero.mod.ironman.Mk3OilSpray.AHEAD_MAX;
	public static final double OIL_MAX_DROP = com.projecthero.mod.ironman.Mk3OilSpray.MAX_DROP;
	/**
	 * Each new puddle: radius 2.25 (4.5 across); every squirt landing on it grows it 0.25 (round 4: was 0.1) up to 3 (6 across).
	 * Round 4: smaller new puddles laid much closer together (see {@link #OIL_TRAIL_SPACING}) make one continuous strip.
	 */
	public static final double OIL_PATCH_RADIUS = 2.25;
	public static final double OIL_PATCH_MAX_RADIUS = 3.0;
	public static final double OIL_PATCH_GROW = 0.25;
	/** A squirt landing this close to one of your puddle centres feeds (grows) that puddle instead of laying a new one. */
	public static final double OIL_MERGE_DISTANCE = 0.75;
	/**
	 * Round 4 (user: "the trail it makes isn't connected"): between the last squirt's landing and this one the path is oiled every
	 * this many blocks, so sprint-flying lays an unbroken strip. A jump longer than {@link #OIL_TRAIL_MAX_GAP} (a teleport, the aim
	 * swung off a ledge) or a pause of more than {@link #OIL_TRAIL_MAX_TICKS} starts a fresh strip.
	 */
	public static final double OIL_TRAIL_SPACING = 1.0;
	public static final double OIL_TRAIL_MAX_GAP = 16.0;
	public static final int OIL_TRAIL_MAX_TICKS = 6;
	/** A puddle lasts 20 s from its last squirt; at most 192 per wearer (round 4: was 32 -- strips need more; oldest dries first). */
	public static final int OIL_PUDDLE_TICKS = 20 * 20;
	public static final int OIL_MAX_PUDDLES = 192;
	/** What counts as standing in it / a shot crossing it: up to 1.6 above the ground. */
	public static final double OIL_HEIGHT = 1.6;
	/** Slowness III (amplifier 2) while on it, refreshed every tick; mobs slip (their motion carries on, a little sideways). */
	public static final int OIL_SLOW_AMPLIFIER = 2;
	public static final int OIL_SLOW_TICKS = 20;
	public static final double OIL_SLIDE = 0.18;
	public static final double OIL_SLIDE_MAX_SPEED = 0.3;
	/** Burning oil: 8 a second to every mob standing in it and set alight (4 s), for the rest of the puddle's life. */
	public static final float OIL_BURN_DAMAGE = 8f;
	public static final int OIL_BURN_EVERY = 20;
	public static final int OIL_FIRE_TICKS = 4 * 20;
	/** A Repulsor Blast reaching unlit oil: an explosion where it meets the oil, 10 to everything within 3 (no block damage). */
	public static final float OIL_EXPLOSION_DAMAGE = 10f;
	public static final double OIL_EXPLOSION_RADIUS = 3.0;
	/** Fire runs on into touching puddles (edges within 0.3) after 4 ticks. */
	public static final int OIL_SPREAD_TICKS = 4;
	public static final double OIL_SPREAD_GAP = 0.3;
	/** Puddles are sent to players within this many blocks every few ticks (the client draws them). */
	public static final double OIL_SYNC_RANGE = 96.0;
	public static final int OIL_SYNC_EVERY_TICKS = 5;

	public static final String UNIBEAM_ID = "e1mk3_unibeam";
	/** v0.17.7 round 3 (user): a 2 s chest beam, 24 blocks, pierces: 12 to everything on it every 0.25 s. */
	public static final float UNIBEAM_DAMAGE = 20f; // v0.17.7 (user): 20 a damage tick (was 12)
	public static final int UNIBEAM_TICKS = 2 * 20;
	public static final int UNIBEAM_PULSE_TICKS = 5;
	public static final double UNIBEAM_RANGE = 24.0;
	public static final double UNIBEAM_WIDTH = 1.0;
	public static final double UNIBEAM_KNOCK = 0.25;
	public static final int UNIBEAM_COOLDOWN_TICKS = 15 * 20;
	public static final float UNIBEAM_ENERGY = 30f;
	/** Beam clashes: how hard it pushes and its colour in the struggle. */
	public static final float UNIBEAM_CLASH_POWER = 1.4f;
	public static final int UNIBEAM_COLOUR = 0xBFEFFF;

	// ------------------------------------------------------------------ X: Jet Boost / Hover Strike (round 3)
	public static final double JET_BOOST_BLOCKS = 8.0;
	public static final int JET_BOOST_COOLDOWN_TICKS = 3 * 20;
	public static final float JET_BOOST_ENERGY = 8f;
	/** Flying: 1.5 s at x1.8 flight speed (plus a kick along the aim). */
	public static final int JET_BOOST_FLY_TICKS = 30;
	public static final double JET_BOOST_FLY_MULTIPLIER = 1.8;
	public static final double JET_BOOST_FLY_KICK = 1.2;
	/** The flying boost's timer rides in the synced cooldown map under this key, so the client's flight can read it. */
	public static final String FLIGHT_BOOST_KEY = "e1mk3_flight_boost_on";
	/**
	 * v0.17.7 (user): flight 15 b/s, sprint flight 30 b/s ({@code IronManSuits.MARK_III}); a double tap of the sprint key while
	 * sprint-flying boosts it to this until the sprint flight ends ({@link com.projecthero.mod.ironman.IronManSprintBoost}).
	 */
	public static final double FLIGHT_BOOST_BPS = 45.0;
	/** No fall damage this long after a boost / dive / strike / ram (it ends on landing). */
	public static final int FALL_SAFE_TICKS = 100;
	public static final String HOVER_STRIKE_ID = "e1mk3_hover_strike";
	/**
	 * v0.17.7 round 3 (user: "make hover lock a movement attack ability"): Hover Strike -- rise and hover for 0.5 s (rising at
	 * 0.45 b/t, easing off) while the suit locks onto what you aim at (the lock within 16, else the aim point), then a jet-dive
	 * along the line into it at 1.6 b/t (by its own clock, up to 14 blocks, 1.5 past the target, wall-clipped): 14 to everything
	 * within 1.4 of the path, each once, knocked on along it and up. Works from the ground or the air; fall-safe; cd 6 s, 15 energy.
	 */
	public static final float HOVER_STRIKE_DAMAGE = 16f; // v0.17.7 (user): 16 (was 14)
	public static final int HOVER_STRIKE_HOVER_TICKS = 10;
	public static final double HOVER_STRIKE_RISE_VY = 0.45;
	public static final double HOVER_STRIKE_LOCK_RANGE = 16.0;
	public static final double HOVER_STRIKE_BLOCKS = 14.0;
	public static final double HOVER_STRIKE_OVERSHOOT = 1.5;
	public static final double HOVER_STRIKE_SPEED = 1.6;
	public static final double HOVER_STRIKE_WIDTH = 1.4;
	public static final double HOVER_STRIKE_KNOCK = 1.1;
	public static final double HOVER_STRIKE_LIFT = 0.4;
	public static final int HOVER_STRIKE_COOLDOWN_TICKS = 6 * 20;
	public static final float HOVER_STRIKE_ENERGY = 15f;

	// ------------------------------------------------------------------ V: Tractor Beam (v0.17.7 user; was Magnetic Pull) / Power Tap
	/**
	 * v0.17.7 (user: "replace the Magnetic Pull ability with the Mark 4's tractor beam"): the Mk IV's beam on the Mk III's V -- the
	 * same code ({@link EraOneMk4Moves#tractorKey}), range, scroll distance, 4 energy a second, 10 s cooldown from the release, and a
	 * caught player struggles out the same way. Its own id so its cooldown is the Mk III's.
	 */
	public static final String TRACTOR_ID = "e1mk3_tractor_beam";
	public static final int POWER_TAP_TICKS = 3 * 20;
	public static final float POWER_TAP_REDSTONE_SHARE = 0.40f;
	public static final float POWER_TAP_BASE_SHARE = 0.10f;
	public static final int POWER_TAP_RADIUS = 2;
	public static final int POWER_TAP_COOLDOWN_TICKS = 20 * 20;
	public static final float POWER_TAP_ENERGY = 0f;
	/** Moving this far from where the channel started cancels it. */
	public static final double POWER_TAP_MOVE = 0.35;

	// ------------------------------------------------------------------ C: Turbo Ram (tap) / Reactor Overload (hold)
	public static final float TURBO_RAM_DAMAGE = 15f;
	public static final int TURBO_RAM_COOLDOWN_TICKS = 7 * 20;
	public static final float TURBO_RAM_ENERGY = 15f;
	public static final double TURBO_RAM_AIR_BLOCKS = 10.0;
	public static final double TURBO_RAM_GROUND_BLOCKS = 6.0;
	public static final double TURBO_RAM_SPEED = 1.25;
	public static final double TURBO_RAM_WIDTH = 1.3;
	public static final double TURBO_RAM_KNOCK = 1.3;
	public static final double TURBO_RAM_LIFT = 0.35;
	public static final int OVERLOAD_HOLD_TICKS = 20;
	public static final int OVERLOAD_COOLDOWN_TICKS = 20 * 20;
	public static final float OVERLOAD_ENERGY = 50f;
	public static final String RAM_ID = "e1mk3_turbo_ram";
	public static final String OVERLOAD_ID = "e1mk3_reactor_overload";
	public static final String POWER_TAP_ID = "e1mk3_power_tap";

	// ------------------------------------------------------------------ passive: weather
	public static final int RAIN_EVERY_TICKS = 40;
	public static final float RAIN_SHARE = 0.01f;
	public static final float LIGHTNING_SHARE = 0.15f;
	public static final double LIGHTNING_RADIUS = 8.0;

	private static final DustParticleOptions OIL = new DustParticleOptions(new org.joml.Vector3f(0.07f, 0.06f, 0.05f), 1.6f);
	private static final DustParticleOptions RED = new DustParticleOptions(new org.joml.Vector3f(0.85f, 0.1f, 0.08f), 1.1f);
	private static final DustParticleOptions GOLD = new DustParticleOptions(new org.joml.Vector3f(1f, 0.78f, 0.2f), 1.1f);
	private static boolean hooked;

	private EraOneMk3Moves() {
	}

	static void init() {
		// v0.17.7 (user) the unified kit: this suit's R, Z and V moves are IronManArmoury's now (ArmourySpec); the old ones are gone
		EraOneMk34State.initialize();
		hooks();
		tap("e1mk3_servo_punch", (p, suit, m) -> servoPunch(p, m.damage()));
		tap("e1mk3_dive_strike", (p, suit, m) -> diveStrike(p));
		tap("e1mk3_jet_boost", (p, suit, m) -> jetBoost(p));
		tap(HOVER_STRIKE_ID, (p, suit, m) -> hoverStrike(p));
		// v0.17.7 (user): double-tap sprint while sprint-flying = the 45 b/s flight boost (the shared per-suit helper)
		com.projecthero.mod.ironman.IronManSprintBoost.register(SUIT, FLIGHT_BOOST_BPS);
		IronManEraOne.register(RAM_ID, EraOneMk3Moves::ramOrOverload);
		// the overload's own id stays loadable (a stale cooldown / binding): it is the hold half of C
		tap(OVERLOAD_ID, (p, suit, m) -> tryOverload(p, suit));
	}

	/** No fall damage while a Mk III move keeps you fall-safe. */
	private static void hooks() {
		if (hooked) {
			return;
		}
		hooked = true;
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
				!(entity instanceof ServerPlayer p && source.is(DamageTypeTags.IS_FALL) && fallSafe(p)));
	}

	@FunctionalInterface
	interface TapMove {
		boolean fire(ServerPlayer p, IronManSuit suit, IronManComicKit.Move m);
	}

	/** A TAP move: only the press does anything (the Mk IV registers its moves through this too). */
	static void tap(String id, TapMove move) {
		IronManEraOne.register(id, (p, suit, m, pressed) -> pressed && move.fire(p, suit, m));
	}

	private static IronManSuit mk3() {
		return IronManSuits.byId(SUIT);
	}

	private static void fallSafe(ServerPlayer p, EraOneMk34State.P s) {
		long now = p.level().getGameTime();
		s.fallSafeStart = now;
		s.fallSafeUntil = now + FALL_SAFE_TICKS;
		p.resetFallDistance();
	}

	/** Is this player kept safe from fall damage by a Mk III move right now? */
	public static boolean fallSafe(ServerPlayer p) {
		EraOneMk34State.P s = EraOneMk34State.peek(p);
		return s != null && s.fallSafeUntil > p.level().getGameTime();
	}

	// ================================================================== R

	/**
	 * One repulsor bolt from {@code from} along the aim: {@code damage} to the first thing hit; unlit oil it crosses (or that
	 * the mob it hits stands in) blows up and burns.
	 */
	private static void bolt(ServerPlayer p, Vec3 from, float damage, double width) {
		Vec3 dir = IronManTargeting.aim(p, from, p.getLookAngle(), REPULSOR_RANGE);
		double len = EraOneMk34Access.wallDistance(p, from, dir, REPULSOR_RANGE);
		List<LivingEntity> hits = EraOneMk34Access.beam(p, from, dir, REPULSOR_RANGE, width, false, EraOneMk34Access.BEAM_REPULSOR, damage,
				0.9);
		Vec3 end = hits.isEmpty() ? from.add(dir.scale(len)) : EraOneMk34Access.centre(hits.get(0));
		igniteAlong(p, from, end);
		if (!hits.isEmpty()) {
			igniteUnder(p, hits.get(0));
		}
	}

	private static boolean repulsorRay(ServerPlayer p, float damage) {
		boolean left = com.projecthero.mod.ironman.ability.RepulsorArm.pick(p); // v0.17.7 (user): alternating palms, right / left per shot
		Vec3 from = com.projecthero.mod.ironman.ability.RepulsorArm.palm(p, left);
		bolt(p, from, damage, 0.6);
		ServerLevel level = EraOneMk34Access.level(p);
		level.sendParticles(ParticleTypes.END_ROD, from.x, from.y, from.z, 5, 0.05, 0.05, 0.05, 0.05);
		level.sendParticles(ParticleTypes.FLASH, from.x, from.y, from.z, 1, 0, 0, 0, 0);
		EraOneMk34Access.pose(p, com.projecthero.mod.ironman.ability.RepulsorArm.mk3Pose(left), IronManAbilityFx.MK3_SHOT_TICKS);
		EraOneMk34Access.sound(p, IronManSounds.REPULSOR_BLAST, 1.0f, 1.05f + p.getRandom().nextFloat() * 0.1f);
		return true;
	}

	/**
	 * HOLD: the press fires the first shot (the router pays its {@link #BARRAGE_SHOT_ENERGY} and starts the 6 s cooldown); while
	 * held a shot every {@link #BARRAGE_INTERVAL_TICKS} from the other palm, each paying its own energy, up to
	 * {@link #BARRAGE_SHOTS}; the release stops it.
	 */
	private static boolean barrage(ServerPlayer p, IronManSuit suit, boolean pressed) {
		EraOneMk34State.P s = EraOneMk34State.of(p);
		if (!pressed) {
			s.barrageHeld = false;
			return false;
		}
		if (s.barrageHeld) {
			return false;
		}
		s.barrageHeld = true;
		s.barrageStart = p.level().getGameTime();
		s.barrageShots = 0;
		barrageShot(p, s);
		EraOneMk34Access.sound(p, IronManSounds.REPULSOR_CHARGE, 0.6f, 1.6f);
		return true;
	}

	private static void barrageShot(ServerPlayer p, EraOneMk34State.P s) {
		boolean right = s.barrageShots % 2 == 0;
		Vec3 from = right ? EraOneMk34Access.palm(p) : EraOneMk34Access.leftPalm(p);
		bolt(p, from, BARRAGE_SHOT_DAMAGE, 0.5);
		s.barrageShots++;
		EraOneMk34Access.level(p).sendParticles(ParticleTypes.END_ROD, from.x, from.y, from.z, 3, 0.04, 0.04, 0.04, 0.05);
		IronManAbilityFx.play(p, IronManAbilityFx.MK3_BARRAGE, 8);
		IronManSounds.play(p, IronManSounds.REPULSOR_ZAP, 0.8f, right ? 1.25f : 1.4f);
	}

	private static void tickBarrage(ServerPlayer p, EraOneMk34State.P s, long now) {
		if (!s.barrageHeld) {
			return;
		}
		if (s.barrageShots >= BARRAGE_SHOTS) {
			s.barrageHeld = false;
			return;
		}
		long age = now - s.barrageStart;
		if (age > 0 && age % BARRAGE_INTERVAL_TICKS == 0) {
			IronManSuit suit = mk3();
			if (!IronManEraOne.canPayAmount(p, suit, BARRAGE_SHOT_ENERGY)) {
				s.barrageHeld = false;
				return;
			}
			IronManEraOne.payAmount(p, suit, BARRAGE_SHOT_ENERGY);
			barrageShot(p, s);
		}
	}

	/** Gametests: is the Barrage still firing? */
	public static boolean barraging(ServerPlayer p) {
		EraOneMk34State.P s = EraOneMk34State.peek(p);
		return s != null && s.barrageHeld;
	}

	// ================================================================== G

	private static LivingEntity frontTarget(ServerPlayer p, double reach, double halfDeg) {
		LivingEntity t = EraOneMk34Access.target(p, reach);
		if (t == null) {
			List<LivingEntity> close = EraOneMk34Access.cone(p, p.getEyePosition(), p.getLookAngle(), reach, halfDeg);
			t = close.isEmpty() ? null : close.get(0);
		}
		return t;
	}

	/** On the ground a servo-boosted straight right; in the air the whole suit flies the fist into the target. */
	private static boolean servoPunch(ServerPlayer p, float damage) {
		EraOneMk34State.P s = EraOneMk34State.of(p);
		boolean air = !p.onGround();
		LivingEntity t = air ? frontTarget(p, SERVO_AIR_REACH, 25.0) : frontTarget(p, SERVO_REACH, 40.0);
		ServerLevel level = EraOneMk34Access.level(p);
		if (air) {
			Vec3 dir = t != null ? EraOneMk34Access.centre(t).subtract(p.getEyePosition()).normalize() : p.getLookAngle();
			EraOneMk34Access.launch(p, dir.scale(t != null ? SERVO_AIR_CARRY_SPEED : SERVO_AIR_LUNGE_SPEED));
			fallSafe(p, s);
			level.sendParticles(ParticleTypes.FLAME, p.getX(), p.getY() + 0.2, p.getZ(), 12, 0.2, 0.1, 0.2, 0.04);
			EraOneMk34Access.pose(p, IronManAbilityFx.MK3_FLYING_PUNCH, IronManAbilityFx.MK3_PUNCH_TICKS + 4);
			IronManSounds.play(p, IronManSounds.THRUSTER, 0.9f, 1.4f);
		} else {
			EraOneMk34Access.pose(p, IronManAbilityFx.MK3_SERVO_PUNCH, IronManAbilityFx.MK3_PUNCH_TICKS);
		}
		IronManSounds.move(p, IronManSounds.SERVO, 0.9f, 1.3f);
		IronManSounds.move(p, IronManSounds.PUNCH, 1.0f, 1.0f);
		if (t != null) {
			EraOneMk34Access.hit(p, t, damage);
			Vec3 away = EraOneMk34Access.centre(t).subtract(p.getEyePosition()).normalize();
			double resist = 1.0 - Math.min(0.9, t.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
			t.setDeltaMovement(away.scale(SERVO_KNOCK * resist).add(0, 0.3 * resist, 0));
			t.hurtMarked = true;
			Vec3 c = EraOneMk34Access.centre(t);
			level.sendParticles(ParticleTypes.CRIT, c.x, c.y, c.z, 16, 0.3, 0.3, 0.3, 0.25);
			level.sendParticles(GOLD, c.x, c.y, c.z, 6, 0.25, 0.25, 0.25, 0.0);
			level.sendParticles(ParticleTypes.SWEEP_ATTACK, c.x, c.y, c.z, 1, 0, 0, 0, 0);
			EraOneMk34Access.soundAt(level, c, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.1f, 0.9f);
		} else {
			IronManSounds.play(p, SoundEvents.PLAYER_ATTACK_WEAK, 0.8f, 0.9f);
		}
		return true;
	}

	/**
	 * From the air: rocket straight down to the ground where you aim (within {@link #DIVE_AIM_RANGE}; aiming up = straight
	 * down) and slam: {@link #DIVE_DAMAGE} within {@link #DIVE_RADIUS}. On the ground: a short hop, then the slam when you
	 * land, within {@link #DIVE_GROUND_RADIUS}. No fall damage either way.
	 */
	private static boolean diveStrike(ServerPlayer p) {
		EraOneMk34State.P s = EraOneMk34State.of(p);
		if (s.diving) {
			return false;
		}
		boolean air = !p.onGround();
		s.diving = true;
		s.diveFromAir = air;
		s.diveStart = p.level().getGameTime();
		fallSafe(p, s);
		ServerLevel level = EraOneMk34Access.level(p);
		if (air) {
			Vec3 aim = EraOneMk34Access.aimPoint(p, DIVE_AIM_RANGE);
			Vec3 target = aim.y < p.getY() - 0.5 ? EraOneMk34Access.groundAt(p, aim) : EraOneMk34Access.groundAt(p, p.position());
			s.diveTarget = target;
			if (IronManFlight.isFlying(p)) {
				IronManFlight.setFlying(p, false);
			}
			EraOneMk34Access.launch(p, diveDir(p, target).scale(DIVE_SPEED));
			EraOneMk34Access.sound(p, IronManSounds.FLIGHT_BURST, 1.1f, 0.8f);
		} else {
			s.diveTarget = p.position();
			Vec3 v = p.getDeltaMovement();
			EraOneMk34Access.launch(p, new Vec3(v.x * 0.3, DIVE_HOP_VY, v.z * 0.3));
			EraOneMk34Access.sound(p, IronManSounds.THRUSTER, 0.9f, 1.2f);
		}
		level.sendParticles(ParticleTypes.FLAME, p.getX(), p.getY(), p.getZ(), 16, 0.2, 0.05, 0.2, 0.05);
		IronManAbilityFx.play(p, IronManAbilityFx.MK3_DIVE, 8);
		return true;
	}

	private static void tickDive(ServerPlayer p, EraOneMk34State.P s, long now) {
		long age = now - s.diveStart;
		IronManAbilityFx.hold(p, IronManAbilityFx.MK3_DIVE);
		p.resetFallDistance();
		ServerLevel level = EraOneMk34Access.level(p);
		if (s.diveFromAir) {
			boolean landed = age >= 1 && (p.onGround() || p.isInWater() || s.diveTarget != null && p.position().distanceTo(s.diveTarget) < 1.2);
			if (landed || age >= DIVE_MAX_TICKS) {
				slam(p, s, DIVE_RADIUS);
				return;
			}
			if (s.diveTarget != null) {
				EraOneMk34Access.launch(p, diveDir(p, s.diveTarget).scale(DIVE_SPEED));
			}
			level.sendParticles(ParticleTypes.FLAME, p.getX(), p.getY() + 1.6, p.getZ(), 4, 0.15, 0.1, 0.15, 0.02);
			level.sendParticles(ParticleTypes.CLOUD, p.getX(), p.getY() + 1.8, p.getZ(), 2, 0.2, 0.1, 0.2, 0.02);
		} else if (age >= DIVE_HOP_MIN_TICKS && (p.onGround() || p.isInWater()) || age >= DIVE_MAX_TICKS) {
			slam(p, s, DIVE_GROUND_RADIUS);
		}
	}

	/** Toward the dive's ground point -- straight down when it is (almost) right underneath. */
	private static Vec3 diveDir(ServerPlayer p, Vec3 target) {
		Vec3 d = target.subtract(p.position());
		return d.lengthSqr() < 0.25 ? new Vec3(0, -1, 0) : d.normalize();
	}

	private static void slam(ServerPlayer p, EraOneMk34State.P s, double radius) {
		s.diving = false;
		fallSafe(p, s);
		Vec3 at = p.position();
		Vec3 v = p.getDeltaMovement();
		EraOneMk34Access.launch(p, new Vec3(v.x * 0.1, 0.0, v.z * 0.1));
		for (LivingEntity e : EraOneMk34Access.around(p, at.add(0, 0.5, 0), radius)) {
			EraOneMk34Access.hit(p, e, DIVE_DAMAGE);
			EraOneMk34Access.shove(e, at, DIVE_KNOCK, 0.45);
		}
		ServerLevel level = EraOneMk34Access.level(p);
		EraOneMk34Access.groundRing(level, at, radius * 0.5, 14);
		EraOneMk34Access.groundRing(level, at, radius, 24);
		level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y + 0.3, at.z, 2, 0.5, 0.1, 0.5, 0);
		level.sendParticles(ParticleTypes.FLAME, at.x, at.y + 0.1, at.z, 24, radius * 0.4, 0.05, radius * 0.4, 0.04);
		level.sendParticles(GOLD, at.x, at.y + 0.3, at.z, 16, radius * 0.4, 0.1, radius * 0.4, 0.0);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK3_DIVE_SLAM, IronManAbilityFx.MK3_SLAM_TICKS);
		EraOneMk34Access.soundAt(level, at, SoundEvents.ANVIL_LAND, 1.0f, 0.7f);
		EraOneMk34Access.soundAt(level, at, SoundEvents.GENERIC_EXPLODE, 0.8f, 0.9f);
	}

	/** Gametests: is a Dive Strike running? */
	public static boolean diving(ServerPlayer p) {
		EraOneMk34State.P s = EraOneMk34State.peek(p);
		return s != null && s.diving;
	}

	// ================================================================== Z: oil slick (HOLD, round 3)

	/** The oil reserve now (server: the running value; full when nothing has been sprayed). */
	public static float oil(ServerPlayer p) {
		EraOneMk34State.P s = EraOneMk34State.peek(p);
		return s != null && s.oilLoaded ? s.oil : oilSynced(TonyStark.state(p));
	}

	/** HUD (either side): the synced reserve, whole units (full when the key is absent). */
	public static float oilSynced(TonyStarkState state) {
		if (state == null) {
			return OIL_MAX;
		}
		Long v = state.abilityReadyAt.get(SUIT + "/" + OIL_LEVEL_KEY);
		return v == null ? OIL_MAX : Math.max(0f, Math.min(OIL_MAX, v));
	}

	private static void loadOil(ServerPlayer p, EraOneMk34State.P s) {
		if (!s.oilLoaded) {
			s.oil = oilSynced(TonyStark.state(p));
			s.oilLoaded = true;
		}
	}

	/**
	 * Sets the reserve. The synced copy (whole units rounded up, so a sliver still reads 1; absent at full) is only written
	 * when that whole number changes.
	 */
	static void setOil(ServerPlayer p, EraOneMk34State.P s, float value) {
		s.oil = Math.max(0f, Math.min(OIL_MAX, value));
		s.oilLoaded = true;
		long shown = (long) Math.ceil(s.oil - 1.0e-3f);
		String key = SUIT + "/" + OIL_LEVEL_KEY;
		TonyStarkState st = TonyStark.state(p);
		Long cur = st.abilityReadyAt.get(key);
		boolean full = shown >= (long) OIL_MAX;
		if (full ? cur == null : cur != null && cur == shown) {
			return;
		}
		TonyStarkState c = st.copy();
		if (full) {
			c.abilityReadyAt.remove(key);
		} else {
			c.abilityReadyAt.put(key, shown);
		}
		p.setAttached(com.projecthero.mod.attachment.ModAttachments.TONY_STARK_STATE, c);
	}

	/** Gametests: set the reserve. */
	public static void setOilForTests(ServerPlayer p, float value) {
		setOil(p, EraOneMk34State.of(p), value);
	}

	/** Gametests / HUD: is Z held down spraying? */
	public static boolean spraying(ServerPlayer p) {
		EraOneMk34State.P s = EraOneMk34State.peek(p);
		return s != null && s.oilHeld;
	}

	/**
	 * The Z key (HOLD, no kit cooldown or energy: it runs on the oil reserve). The press starts the spray (refused with the
	 * reserve under {@link #OIL_MIN_TO_SPRAY}); the release stops it. Always false for the router.
	 */
	static boolean oilKey(ServerPlayer p, boolean pressed) {
		EraOneMk34State.P s = EraOneMk34State.of(p);
		if (!pressed) {
			s.oilHeld = false;
			return false;
		}
		loadOil(p, s);
		if (s.oil < OIL_MIN_TO_SPRAY) {
			oilEmpty(p);
			return false;
		}
		s.oilHeld = true;
		s.oilSprayStart = p.level().getGameTime();
		s.oilLastLand = null; // a fresh press starts a fresh strip
		EraOneMk34Access.pose(p, IronManAbilityFx.MK3_OIL_SLICK, IronManAbilityFx.MK3_OIL_TICKS);
		EraOneMk34Access.sound(p, SoundEvents.BUCKET_EMPTY, 0.9f, 0.7f);
		IronManSounds.play(p, IronManSounds.RELEASE, 0.6f, 1.4f);
		return false;
	}

	private static void oilEmpty(ServerPlayer p) {
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.e1mk3.oil_empty").withStyle(ChatFormatting.GRAY), true);
		IronManSounds.play(p, SoundEvents.DISPENSER_FAIL, 0.6f, 0.8f);
	}

	/**
	 * Where the stream lands now: where the look meets the ground (from your real height above it), 1.5 to 7 blocks ahead; null
	 * over a drop with no floor ({@link com.projecthero.mod.ironman.Mk3OilSpray#landing}, which the client's drawn stream uses too).
	 */
	public static Vec3 sprayLanding(ServerPlayer p) {
		return com.projecthero.mod.ironman.Mk3OilSpray.landing(p.level(), p, p.position(), p.getLookAngle(), p.getYRot(), p.getEyeHeight());
	}

	/** v0.17.7 (user) the unified kit: the Oil Slick on another suit ticks the same reserve ({@code IronManArmoury}). */
	static void tickOilFor(ServerPlayer p) {
		tickOil(p, EraOneMk34State.of(p), p.level().getGameTime());
	}

	/** One tick of the reserve: spraying drains it and lays oil; otherwise it fills back up. */
	private static void tickOil(ServerPlayer p, EraOneMk34State.P s, long now) {
		loadOil(p, s);
		if (s.oilHeld) {
			if (s.oil <= 0f) {
				s.oilHeld = false;
				oilEmpty(p);
				return;
			}
			setOil(p, s, s.oil - OIL_DRAIN_PER_SECOND / 20f);
			long age = now - s.oilSprayStart;
			IronManAbilityFx.hold(p, IronManAbilityFx.MK3_OIL_SLICK);
			Vec3 land = sprayLanding(p);
			ServerLevel level = EraOneMk34Access.level(p);
			Vec3 nozzle = EraOneMk34Access.palm(p).add(0, -0.25, 0);
			Vec3 end = land != null ? land.add(0, 0.05, 0) : nozzle.add(EraOneMk1Moves.flatLook(p).scale(OIL_SPRAY_AHEAD_MAX)).subtract(0, 2.0, 0);
			// round 4: the stream itself is drawn by every client (IronManOilRenderer, off the synced pose and the shared
			// Mk3OilSpray landing) -- only a light splatter where it lands is sent from here
			if (land != null) {
				if (age % 2 == 0) {
					level.sendParticles(OIL, land.x, land.y + 0.05, land.z, 1, 0.2, 0.01, 0.2, 0.0);
				}
				if (age % OIL_SPRAY_EVERY_TICKS == 0) {
					squirt(p, s, land, now);
				}
			} else {
				s.oilLastLand = null; // over a drop: the strip restarts where the stream finds ground again
			}
			if (age % 8 == 0) {
				EraOneMk34Access.soundAt(level, land != null ? land : end, SoundEvents.HONEY_BLOCK_SLIDE, 0.7f, 0.6f + p.getRandom().nextFloat() * 0.1f);
			}
			if (age % 12 == 6) {
				EraOneMk34Access.soundAt(level, nozzle, SoundEvents.BUCKET_EMPTY, 0.35f, 1.3f);
			}
			return;
		}
		if (s.oil < OIL_MAX) {
			setOil(p, s, s.oil + OIL_RECHARGE_PER_SECOND / 20f);
		}
	}

	/**
	 * Round 4 (user: "when player sprint flies and sprays oil the trail it makes isn't connected"): a squirt landing at {@code land}
	 * oils the whole path from the last squirt's landing, a puddle every {@link #OIL_TRAIL_SPACING} (each on the ground under its
	 * point), so however fast you move the strip is unbroken. A long jump or a pause starts a fresh strip.
	 */
	static void squirt(ServerPlayer p, EraOneMk34State.P s, Vec3 land, long now) {
		Vec3 from = s.oilLastLand;
		boolean link = from != null && now - s.oilLastLandAt <= OIL_TRAIL_MAX_TICKS && from.distanceTo(land) <= OIL_TRAIL_MAX_GAP;
		List<Vec3> path = com.projecthero.mod.ironman.Mk3OilSpray.trail(link ? from : null, land, OIL_TRAIL_SPACING);
		for (int i = 0; i < path.size(); i++) {
			Vec3 q = path.get(i);
			Vec3 g = i == path.size() - 1 ? land : com.projecthero.mod.ironman.Mk3OilSpray.groundBelow(p.level(), p, q);
			if (g != null && Math.abs(g.y - q.y) <= 2.5) {
				layOil(p, g, now);
			}
		}
		s.oilLastLand = land;
		s.oilLastLandAt = now;
	}

	/** Gametests: one squirt landing at {@code land} right now (with the trail from the last one). */
	public static void squirtForTests(ServerPlayer p, Vec3 land) {
		squirt(p, EraOneMk34State.of(p), land, p.level().getGameTime());
	}

	/**
	 * A squirt of oil landing at {@code land}: it feeds (grows, and keeps wet) the wearer's puddle whose centre is within
	 * {@link #OIL_MERGE_DISTANCE}, else lays a new puddle (the wearer's oldest dries up past {@link #OIL_MAX_PUDDLES}).
	 */
	static void layOil(ServerPlayer p, Vec3 land, long now) {
		net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dim = p.level().dimension();
		EraOneMk34State.Slick best = null;
		EraOneMk34State.Slick oldest = null;
		double bestD = OIL_MERGE_DISTANCE;
		int mine = 0;
		for (EraOneMk34State.Slick sl : EraOneMk34State.SLICKS) {
			if (!sl.owner.equals(p.getUUID())) {
				continue;
			}
			mine++;
			if (oldest == null || sl.until < oldest.until) {
				oldest = sl;
			}
			if (!sl.dim.equals(dim) || Math.abs(sl.centre.y - land.y) > 0.6) {
				continue;
			}
			double d = Math.hypot(sl.centre.x - land.x, sl.centre.z - land.z);
			if (d <= bestD) {
				bestD = d;
				best = sl;
			}
		}
		if (best != null) {
			best.radius = Math.min(OIL_PATCH_MAX_RADIUS, best.radius + OIL_PATCH_GROW);
			best.until = now + OIL_PUDDLE_TICKS;
		} else {
			if (mine >= OIL_MAX_PUDDLES && oldest != null) {
				EraOneMk34State.SLICKS.remove(oldest);
			}
			EraOneMk34State.SLICKS.add(new EraOneMk34State.Slick(p.getUUID(), dim, land, OIL_PATCH_RADIUS, now + OIL_PUDDLE_TICKS));
		}
		EraOneMk34State.oilDirty = true;
	}

	private static boolean inSlick(EraOneMk34State.Slick sl, Vec3 pos) {
		double dx = pos.x - sl.centre.x;
		double dz = pos.z - sl.centre.z;
		return dx * dx + dz * dz <= sl.radius * sl.radius && pos.y >= sl.centre.y - 0.5 && pos.y <= sl.centre.y + OIL_HEIGHT;
	}

	private static AABB box(EraOneMk34State.Slick sl) {
		return new AABB(sl.centre.x - sl.radius, sl.centre.y - 0.5, sl.centre.z - sl.radius, sl.centre.x + sl.radius,
				sl.centre.y + OIL_HEIGHT, sl.centre.z + sl.radius);
	}

	private static void ignite(ServerLevel level, EraOneMk34State.Slick sl, long now) {
		if (sl.burning()) {
			return;
		}
		sl.ignitedAt = now;
		EraOneMk34State.oilDirty = true;
		double r = sl.radius * 0.5;
		// round 4: a strip is many small overlapping puddles catching one after another -- a lighter whoosh each, one sound a tick
		level.sendParticles(ParticleTypes.FLAME, sl.centre.x, sl.centre.y + 0.2, sl.centre.z, 8 + (int) (sl.radius * 4), r, 0.1, r, 0.03);
		level.sendParticles(ParticleTypes.LAVA, sl.centre.x, sl.centre.y + 0.2, sl.centre.z, 1, r, 0.05, r, 0.0);
		if (lastIgniteSound != now) {
			lastIgniteSound = now;
			EraOneMk34Access.soundAt(level, sl.centre, SoundEvents.FIRECHARGE_USE, 1.2f, 0.7f);
			EraOneMk34Access.soundAt(level, sl.centre, SoundEvents.BLAZE_SHOOT, 0.8f, 0.6f);
		}
	}

	/** The tick an oil puddle last made its ignite sound (one a tick, however many catch together). */
	private static long lastIgniteSound = -1L;

	/**
	 * A Repulsor Blast from {@code a} to {@code b}: every unlit puddle it crosses goes up in flames, with one explosion where it
	 * first meets the oil.
	 */
	private static void igniteAlong(ServerPlayer p, Vec3 a, Vec3 b) {
		igniteAlong(EraOneMk34Access.level(p), p, a, b);
	}

	/**
	 * v0.17.7 (user: "firing a repulsor blast at the oil slick should ignite the oil"): ANY energy shot -- every suit's repulsors, the
	 * barrage, the Charged Repulsor, the Unibeam, the Wrist Lasers, sentries and other players -- that crosses unlit oil from {@code a}
	 * to {@code b} (or hits a mob standing in it) sets it off: an explosion where it first meets the oil, then the usual spread along
	 * the touching puddles, burning and burn-out ({@link #tickSlicks}). {@code shooter} is credited with the explosion (may be null:
	 * then only the oil catches). No-op when there is no oil anywhere. Returns whether anything caught.
	 */
	public static boolean igniteOil(ServerLevel level, ServerPlayer shooter, Vec3 a, Vec3 b, LivingEntity hit) {
		if (EraOneMk34State.SLICKS.isEmpty() || level == null) {
			return false;
		}
		boolean lit = igniteAlong(level, shooter, a, b);
		if (hit != null) {
			long now = level.getGameTime();
			boolean under = false;
			for (EraOneMk34State.Slick sl : new ArrayList<>(EraOneMk34State.SLICKS)) {
				if (!sl.burning() && sl.dim.equals(level.dimension()) && inSlick(sl, hit.position())) {
					ignite(level, sl, now);
					under = true;
				}
			}
			if (under && shooter != null && shooter.level() == level) {
				oilExplosion(shooter, level, hit.position().add(0, 0.3, 0));
			}
			lit |= under;
		}
		return lit;
	}

	private static boolean igniteAlong(ServerLevel level, ServerPlayer p, Vec3 a, Vec3 b) {
		if (EraOneMk34State.SLICKS.isEmpty()) {
			return false;
		}
		long now = level.getGameTime();
		double len = a.distanceTo(b);
		Vec3 dir = len < 1.0e-4 ? Vec3.ZERO : b.subtract(a).scale(1.0 / len);
		Vec3 first = null;
		double firstD = Double.MAX_VALUE;
		for (EraOneMk34State.Slick sl : new ArrayList<>(EraOneMk34State.SLICKS)) {
			if (sl.burning() || !sl.dim.equals(level.dimension())) {
				continue;
			}
			for (double d = 0; d <= len + 0.01; d += 0.4) {
				Vec3 q = a.add(dir.scale(Math.min(d, len)));
				if (inSlick(sl, q)) {
					ignite(level, sl, now);
					if (d < firstD) {
						firstD = d;
						first = q;
					}
					break;
				}
			}
		}
		if (first != null && p != null && p.level() == level) {
			oilExplosion(p, level, first);
		}
		return first != null;
	}

	/** The mob a Repulsor Blast hit stands in unlit oil (a tall one whose middle is above it): it goes up under the mob. */
	private static void igniteUnder(ServerPlayer p, LivingEntity e) {
		ServerLevel level = EraOneMk34Access.level(p);
		long now = level.getGameTime();
		boolean lit = false;
		for (EraOneMk34State.Slick sl : new ArrayList<>(EraOneMk34State.SLICKS)) {
			if (!sl.burning() && sl.dim.equals(level.dimension()) && inSlick(sl, e.position())) {
				ignite(level, sl, now);
				lit = true;
			}
		}
		if (lit) {
			oilExplosion(p, level, e.position().add(0, 0.3, 0));
		}
	}

	/** The oil going up: {@link #OIL_EXPLOSION_DAMAGE} (fire) within {@link #OIL_EXPLOSION_RADIUS}, never blocks or the wearer. */
	private static void oilExplosion(ServerPlayer p, ServerLevel level, Vec3 at) {
		for (LivingEntity e : EraOneMk34Access.around(p, at, OIL_EXPLOSION_RADIUS)) {
			com.projecthero.mod.ironman.ability.IronManComicAccess.burn(p, e, OIL_EXPLOSION_DAMAGE, OIL_FIRE_TICKS);
			EraOneMk34Access.shove(e, at, 0.6, 0.35);
		}
		level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, at.x, at.y + 0.3, at.z, 1, 0, 0, 0, 0);
		level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y + 0.4, at.z, 4, 0.8, 0.3, 0.8, 0);
		level.sendParticles(ParticleTypes.FLAME, at.x, at.y + 0.3, at.z, 50, 1.0, 0.5, 1.0, 0.12);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y + 0.8, at.z, 20, 0.9, 0.6, 0.9, 0.04);
		EraOneMk34Access.soundAt(level, at, SoundEvents.GENERIC_EXPLODE, 1.3f, 0.85f);
		EraOneMk34Access.soundAt(level, at, SoundEvents.FIRECHARGE_USE, 1.0f, 0.6f);
	}

	/** Is something burning in or on this puddle (a fire / lava block, a lit campfire, a burning mob, a flaming projectile)? */
	private static boolean fireTouches(ServerLevel level, EraOneMk34State.Slick sl) {
		AABB box = box(sl);
		if (!level.getEntities((Entity) null, box, e -> e.isOnFire() && (e instanceof LivingEntity || e instanceof Projectile)
				&& inSlick(sl, e.position())).isEmpty()) {
			return true;
		}
		int y = (int) Math.floor(sl.centre.y + 0.01);
		int r = (int) Math.ceil(sl.radius);
		for (int dx = -r; dx <= r; dx++) {
			for (int dz = -r; dz <= r; dz++) {
				if (dx * dx + dz * dz > (sl.radius + 0.5) * (sl.radius + 0.5)) {
					continue;
				}
				for (int dy = -1; dy <= 1; dy++) {
					BlockState st = level.getBlockState(BlockPos.containing(sl.centre.x + dx, y + dy, sl.centre.z + dz));
					if (st.is(BlockTags.FIRE) || st.is(Blocks.LAVA) || st.getBlock() instanceof CampfireBlock && st.getValue(CampfireBlock.LIT)) {
						return true;
					}
				}
			}
		}
		return false;
	}

	/**
	 * Every tick: what stands on the oil slips and slows; burning oil sets it alight and burns it 8 a second (once a second per
	 * mob however many puddles it stands in); fire runs on into touching puddles. Never the wearer, squadmates or pets.
	 */
	static void tickSlicks(MinecraftServer server) {
		java.util.Set<Integer> seen = new java.util.HashSet<>();
		boolean crackled = false;
		for (Iterator<EraOneMk34State.Slick> it = EraOneMk34State.SLICKS.iterator(); it.hasNext();) {
			EraOneMk34State.Slick sl = it.next();
			ServerPlayer owner = server.getPlayerList().getPlayer(sl.owner);
			ServerLevel level = server.getLevel(sl.dim);
			long now = level == null ? Long.MAX_VALUE : level.getGameTime();
			if (owner == null || level == null || now >= sl.until) {
				if (level != null) {
					double r = sl.radius * 0.5;
					level.sendParticles(sl.burning() ? ParticleTypes.LARGE_SMOKE : ParticleTypes.SMOKE, sl.centre.x, sl.centre.y + 0.1, sl.centre.z,
							4, r, 0.02, r, 0.01);
				}
				it.remove();
				EraOneMk34State.oilDirty = true;
				continue;
			}
			boolean burning = sl.burning();
			if (!burning && now % 5 == 0 && fireTouches(level, sl)) {
				ignite(level, sl, now);
				burning = true;
			}
			if (burning && now - sl.ignitedAt >= OIL_SPREAD_TICKS) {
				for (EraOneMk34State.Slick other : EraOneMk34State.SLICKS) {
					if (other != sl && !other.burning() && other.dim.equals(sl.dim) && Math.abs(other.centre.y - sl.centre.y) < 1.0
							&& Math.hypot(other.centre.x - sl.centre.x, other.centre.z - sl.centre.z) <= sl.radius + other.radius + OIL_SPREAD_GAP) {
						ignite(level, other, now);
					}
				}
			}
			// v0.17.7 (user: "the oil slick affects its own user too"): the wearer slips, slows and burns in it like anyone else
			for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box(sl), e -> e.isAlive() && inSlick(sl, e.position()))) {
				boolean self = e == owner;
				if (!self && !HeroTargets.canHarm(owner, e)) {
					continue;
				}
				if (self && (owner.getAbilities().invulnerable || owner.isSpectator())) {
					continue;
				}
				if (seen.add(e.getId())) {
					e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, OIL_SLOW_TICKS, OIL_SLOW_AMPLIFIER, false, false, true));
					Vec3 v = e.getDeltaMovement();
					double speed = Math.sqrt(v.x * v.x + v.z * v.z);
					if (e.onGround() && speed > 0.01 && speed < OIL_SLIDE_MAX_SPEED) {
						// slipping: the motion carries on (and skews a little) instead of being stopped by friction -- capped, so a
						// mob that never moves on its own cannot build up speed
						double k = Math.min(speed * (1.0 + OIL_SLIDE), OIL_SLIDE_MAX_SPEED) / speed;
						double jx = (e.getRandom().nextDouble() - 0.5) * 0.03, jz = (e.getRandom().nextDouble() - 0.5) * 0.03;
						e.setDeltaMovement(v.x * k + jx, v.y, v.z * k + jz);
						e.hurtMarked = true;
					}
				}
				if (burning) {
					Long next = EraOneMk34State.OIL_BURN_NEXT.get(e.getId());
					if (next == null || now >= next) {
						EraOneMk34State.OIL_BURN_NEXT.put(e.getId(), now + OIL_BURN_EVERY);
						if (self) {
							// your own fire: plain burning-oil damage (the attacker path never hurts yourself)
							e.hurt(level.damageSources().inFire(), OIL_BURN_DAMAGE);
							e.setRemainingFireTicks(Math.max(e.getRemainingFireTicks(), OIL_FIRE_TICKS));
						} else {
							com.projecthero.mod.ironman.ability.IronManComicAccess.burn(owner, e, OIL_BURN_DAMAGE, OIL_FIRE_TICKS);
						}
					}
				}
			}
			// round 4: no sheen dust any more (the client draws the oil film); burning puddles overlap in a strip, so each throws a
			// few flames every 4 ticks (staggered) and the crackle is one sound a tick at most -- the client adds its own flames
			double r = sl.radius * 0.5;
			if (burning && (now + sl.id) % 4 == 0) {
				level.sendParticles(ParticleTypes.FLAME, sl.centre.x, sl.centre.y + 0.15, sl.centre.z, 2 + (int) sl.radius, r, 0.12, r, 0.01);
				if ((now + sl.id) % 16 == 0) {
					level.sendParticles(ParticleTypes.LARGE_SMOKE, sl.centre.x, sl.centre.y + 0.6, sl.centre.z, 1, r, 0.2, r, 0.01);
				}
			}
			if (burning && !crackled && (now + sl.id * 7L) % 20 == 0) {
				crackled = true;
				EraOneMk34Access.soundAt(level, sl.centre, SoundEvents.FIRE_AMBIENT, 1.0f, 0.8f);
			}
		}
		if (!EraOneMk34State.OIL_BURN_NEXT.isEmpty() && server.overworld().getGameTime() % 100 == 0) {
			long now = server.overworld().getGameTime();
			EraOneMk34State.OIL_BURN_NEXT.values().removeIf(t -> t < now - 40);
		}
	}

	/**
	 * Sends each player the puddles within {@link #OIL_SYNC_RANGE} of them (the client draws them as oil on the ground) every
	 * {@link #OIL_SYNC_EVERY_TICKS} or when one changed, and one last empty list when the last near them is gone.
	 */
	static void syncOil(MinecraftServer server) {
		long now = server.overworld().getGameTime();
		if (!EraOneMk34State.oilDirty && now % OIL_SYNC_EVERY_TICKS != 0) {
			return;
		}
		EraOneMk34State.oilDirty = false;
		for (ServerPlayer viewer : server.getPlayerList().getPlayers()) {
			List<com.projecthero.mod.network.IronManOilPayload.Puddle> list = new ArrayList<>();
			long t = viewer.level().getGameTime();
			for (EraOneMk34State.Slick sl : EraOneMk34State.SLICKS) {
				if (sl.dim.equals(viewer.level().dimension()) && sl.centre.distanceToSqr(viewer.position()) <= OIL_SYNC_RANGE * OIL_SYNC_RANGE) {
					list.add(new com.projecthero.mod.network.IronManOilPayload.Puddle(sl.id, sl.centre, (float) sl.radius, sl.burning(),
							(int) Math.max(0L, Math.min(Integer.MAX_VALUE, sl.until - t))));
				}
			}
			if (list.size() > com.projecthero.mod.network.IronManOilPayload.MAX) {
				// round 4: strips are many puddles -- over the packet cap the nearest go
				Vec3 at = viewer.position();
				list.sort(java.util.Comparator.comparingDouble(pd -> pd.centre().distanceToSqr(at)));
			}
			boolean had = EraOneMk34State.OIL_SEEN.contains(viewer.getUUID());
			if (list.isEmpty() && !had) {
				continue;
			}
			if (list.isEmpty()) {
				EraOneMk34State.OIL_SEEN.remove(viewer.getUUID());
			} else {
				EraOneMk34State.OIL_SEEN.add(viewer.getUUID());
			}
			if (net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.canSend(viewer, com.projecthero.mod.network.IronManOilPayload.TYPE)) {
				net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(viewer, new com.projecthero.mod.network.IronManOilPayload(list));
			}
		}
	}

	/** Gametests: this player's puddles (centres), and whether any / all of them burn. */
	public static List<Vec3> puddles(ServerPlayer p) {
		List<Vec3> out = new ArrayList<>();
		for (EraOneMk34State.Slick sl : EraOneMk34State.SLICKS) {
			if (sl.owner.equals(p.getUUID())) {
				out.add(sl.centre);
			}
		}
		return out;
	}

	/** Gametests: the radius of this player's puddle nearest {@code at} (0 if none). */
	public static double puddleRadius(ServerPlayer p, Vec3 at) {
		double best = Double.MAX_VALUE;
		double r = 0.0;
		for (EraOneMk34State.Slick sl : EraOneMk34State.SLICKS) {
			if (sl.owner.equals(p.getUUID()) && sl.centre.distanceToSqr(at) < best) {
				best = sl.centre.distanceToSqr(at);
				r = sl.radius;
			}
		}
		return r;
	}

	public static boolean slickBurning(ServerPlayer p) {
		for (EraOneMk34State.Slick sl : EraOneMk34State.SLICKS) {
			if (sl.owner.equals(p.getUUID()) && sl.burning()) {
				return true;
			}
		}
		return false;
	}

	public static boolean allSlicksBurning(ServerPlayer p) {
		boolean any = false;
		for (EraOneMk34State.Slick sl : EraOneMk34State.SLICKS) {
			if (sl.owner.equals(p.getUUID())) {
				if (!sl.burning()) {
					return false;
				}
				any = true;
			}
		}
		return any;
	}

	/** Gametests: does this player's puddle nearest {@code at} burn? */
	public static boolean puddleBurning(ServerPlayer p, Vec3 at) {
		double best = Double.MAX_VALUE;
		boolean burning = false;
		for (EraOneMk34State.Slick sl : EraOneMk34State.SLICKS) {
			if (sl.owner.equals(p.getUUID()) && sl.centre.distanceToSqr(at) < best) {
				best = sl.centre.distanceToSqr(at);
				burning = sl.burning();
			}
		}
		return burning;
	}

	/** Gametests / harnesses: dry up every puddle this player laid. */
	public static void clearOilForTests(ServerPlayer p) {
		if (EraOneMk34State.SLICKS.removeIf(sl -> sl.owner.equals(p.getUUID()))) {
			EraOneMk34State.oilDirty = true;
		}
	}

	/** Gametests: lay a puddle right here (as one squirt landing at {@code at}). */
	public static void layOilForTests(ServerPlayer p, Vec3 at) {
		layOil(p, at, p.level().getGameTime());
	}

	// ================================================================== Shift+Z: Unibeam (round 3)

	/** The chest Unibeam: {@link #UNIBEAM_TICKS} of beam along the aim, a pulse of {@link #UNIBEAM_DAMAGE} every 0.25 s. */
	private static boolean unibeam(ServerPlayer p) {
		EraOneMk34State.P s = EraOneMk34State.of(p);
		if (s.unibeamStart != 0L) {
			return false;
		}
		s.unibeamStart = p.level().getGameTime();
		EraOneMk34Access.pose(p, IronManAbilityFx.MK3_UNIBEAM, IronManAbilityFx.MK3_UNIBEAM_POSE_TICKS);
		EraOneMk34Access.sound(p, IronManSounds.UNIBEAM_CHARGE, 1.0f, 1.1f);
		Vec3 c = EraOneMk34Access.chest(p);
		EraOneMk34Access.level(p).sendParticles(ParticleTypes.FLASH, c.x, c.y, c.z, 1, 0, 0, 0, 0);
		tickUnibeam(p, s, s.unibeamStart); // the first pulse goes out with the press
		return true;
	}

	private static void tickUnibeam(ServerPlayer p, EraOneMk34State.P s, long now) {
		if (s.unibeamLast == now) {
			return; // the press already ran this tick's step
		}
		s.unibeamLast = now;
		Vec3 from = EraOneMk34Access.chest(p).add(p.getLookAngle().scale(0.35));
		Vec3 dir = IronManTargeting.aim(p, from, p.getLookAngle(), UNIBEAM_RANGE);
		com.projecthero.mod.beamclash.BeamClash.report(p, from, dir, UNIBEAM_RANGE, UNIBEAM_CLASH_POWER, UNIBEAM_COLOUR);
		IronManAbilityFx.hold(p, IronManAbilityFx.MK3_UNIBEAM);
		if (com.projecthero.mod.beamclash.BeamClash.locked(p)) {
			s.unibeamStart++; // locked in a clash: no damage and the timer waits (the clash draws the beam)
			return;
		}
		long age = now - s.unibeamStart;
		if (age >= UNIBEAM_TICKS) {
			s.unibeamStart = 0L;
			IronManSounds.play(p, IronManSounds.UNIBEAM_END, 0.9f, 1.1f);
			return;
		}
		if (age % UNIBEAM_PULSE_TICKS == 0) {
			EraOneMk34Access.beam(p, from, dir, UNIBEAM_RANGE, UNIBEAM_WIDTH, true, EraOneMk34Access.BEAM_MK3_UNIBEAM, UNIBEAM_DAMAGE, UNIBEAM_KNOCK);
			IronManSounds.play(p, IronManSounds.BEAM_CRACKLE, 0.8f, 1.1f);
		} else if (age % 2 == 0) {
			EraOneMk34Access.broadcastBeam(p, from, from.add(dir.normalize().scale(EraOneMk34Access.wallDistance(p, from, dir.normalize(), UNIBEAM_RANGE))),
					EraOneMk34Access.BEAM_MK3_UNIBEAM);
		}
		if (age % 10 == 0) {
			IronManSounds.play(p, SoundEvents.BEACON_AMBIENT, 0.7f, 1.8f);
		}
	}

	/** Gametests: is the Unibeam firing? */
	public static boolean unibeaming(ServerPlayer p) {
		EraOneMk34State.P s = EraOneMk34State.peek(p);
		return s != null && s.unibeamStart != 0L;
	}

	// ================================================================== X: jet boost

	/** The Jet Boost's launch for a look vector: ~{@link #JET_BOOST_BLOCKS} along it (on the ground never into the ground). */
	public static Vec3 jetBoostVelocity(Vec3 look, boolean grounded) {
		Vec3 dir = look.normalize();
		if (grounded && dir.y < 0.0) {
			dir = new Vec3(dir.x, 0.0, dir.z);
		}
		if (dir.lengthSqr() < 1.0e-4) {
			dir = new Vec3(0, 1, 0);
		}
		return AbilityHelpers.ballisticLaunch(dir.normalize(), JET_BOOST_BLOCKS, grounded);
	}

	/** The client flight's speed multiplier from a running flying Jet Boost (1 = none). Either side. */
	public static double flightBoostMultiplier(TonyStarkState state, String suitId, long gameTime) {
		if (state == null || !SUIT.equals(suitId)) {
			return 1.0;
		}
		return state.abilityReadyAt.getOrDefault(suitId + "/" + FLIGHT_BOOST_KEY, 0L) > gameTime ? JET_BOOST_FLY_MULTIPLIER : 1.0;
	}

	private static boolean jetBoost(ServerPlayer p) {
		EraOneMk34State.P s = EraOneMk34State.of(p);
		boolean flying = IronManFlight.isFlying(p);
		if (flying) {
			TonyStark.triggerCooldown(p, SUIT, FLIGHT_BOOST_KEY, JET_BOOST_FLY_TICKS);
			EraOneMk34Access.launch(p, p.getLookAngle().scale(JET_BOOST_FLY_KICK));
		} else {
			EraOneMk34Access.launch(p, jetBoostVelocity(p.getLookAngle(), p.onGround()));
		}
		fallSafe(p, s);
		ServerLevel level = EraOneMk34Access.level(p);
		Vec3 back = p.position().subtract(p.getLookAngle().scale(0.5));
		level.sendParticles(ParticleTypes.FLAME, back.x, back.y + 0.3, back.z, 24, 0.25, 0.1, 0.25, 0.08);
		level.sendParticles(ParticleTypes.CLOUD, back.x, back.y + 0.3, back.z, 14, 0.3, 0.1, 0.3, 0.1);
		level.sendParticles(ParticleTypes.EXPLOSION, back.x, back.y + 0.4, back.z, 1, 0, 0, 0, 0);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK3_JET_BOOST, IronManAbilityFx.MK3_BOOST_TICKS);
		EraOneMk34Access.sound(p, flying ? IronManSounds.SUPERSONIC : IronManSounds.FLIGHT_BURST, 1.0f, 1.25f);
		return true;
	}

	// ================================================================== Shift+X: Hover Strike (round 3)

	/**
	 * Rise and hover for {@link #HOVER_STRIKE_HOVER_TICKS} while the suit locks on (the lock within
	 * {@link #HOVER_STRIKE_LOCK_RANGE}, else the aim point), then jet-dive along the line into it.
	 */
	private static boolean hoverStrike(ServerPlayer p) {
		EraOneMk34State.P s = EraOneMk34State.of(p);
		if (s.strikePhase != 0) {
			return false;
		}
		LivingEntity t = EraOneMk34Access.target(p, HOVER_STRIKE_LOCK_RANGE);
		s.strikeTarget = t == null ? -1 : t.getId();
		s.strikePoint = t == null ? EraOneMk34Access.aimPoint(p, HOVER_STRIKE_LOCK_RANGE) : EraOneMk34Access.centre(t);
		s.strikePhase = 1;
		s.strikeStart = p.level().getGameTime();
		s.strikeHit.clear();
		fallSafe(p, s);
		Vec3 v = p.getDeltaMovement();
		EraOneMk34Access.launch(p, new Vec3(v.x * 0.2, HOVER_STRIKE_RISE_VY, v.z * 0.2));
		ServerLevel level = EraOneMk34Access.level(p);
		EraOneMk34Access.ring(level, p.position(), 0.8, ParticleTypes.END_ROD, 16);
		level.sendParticles(ParticleTypes.FLAME, p.getX(), p.getY(), p.getZ(), 14, 0.2, 0.05, 0.2, 0.04);
		if (t != null) {
			Vec3 c = EraOneMk34Access.centre(t);
			level.sendParticles(RED, c.x, c.y + t.getBbHeight() * 0.5, c.z, 10, 0.25, 0.25, 0.25, 0.0);
		}
		EraOneMk34Access.pose(p, IronManAbilityFx.MK3_HOVER_STRIKE, HOVER_STRIKE_HOVER_TICKS + 2);
		EraOneMk34Access.sound(p, IronManSounds.THRUSTER, 0.9f, 1.3f);
		IronManSounds.play(p, IronManSounds.TARGET_LOCK, 0.8f, 1.2f);
		return true;
	}

	private static void tickStrike(ServerPlayer p, EraOneMk34State.P s, long now) {
		p.resetFallDistance();
		if (s.strikePhase == 1) {
			long age = now - s.strikeStart;
			if (age < HOVER_STRIKE_HOVER_TICKS) {
				// hovering: the rise eases off to a stop at the top while the lock follows the target
				double k = 1.0 - (double) age / HOVER_STRIKE_HOVER_TICKS;
				EraOneMk34Access.launch(p, new Vec3(0, HOVER_STRIKE_RISE_VY * k * k, 0));
				IronManAbilityFx.hold(p, IronManAbilityFx.MK3_HOVER_STRIKE);
				if (now % 2 == 0) {
					ServerLevel level = EraOneMk34Access.level(p);
					level.sendParticles(ParticleTypes.FLAME, p.getX(), p.getY() - 0.1, p.getZ(), 2, 0.1, 0.02, 0.1, 0.0);
					level.sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY() - 0.05, p.getZ(), 1, 0.15, 0.02, 0.15, 0.0);
				}
				return;
			}
			startStrikeDash(p, s);
			return;
		}
		if (!strikeTick(p, s)) {
			s.strikePhase = 0;
		}
	}

	/** The top of the hover: the dash along the line to the locked target (where it is now) or point. */
	private static void startStrikeDash(ServerPlayer p, EraOneMk34State.P s) {
		Vec3 body = p.position().add(0, 0.9, 0);
		Entity t = s.strikeTarget >= 0 ? p.level().getEntity(s.strikeTarget) : null;
		Vec3 to = t instanceof LivingEntity le && le.isAlive() ? EraOneMk34Access.centre(le) : s.strikePoint;
		Vec3 d = to == null ? p.getLookAngle() : to.subtract(body);
		double dist = d.length();
		Vec3 dir = dist < 0.5 ? p.getLookAngle().normalize() : d.scale(1.0 / dist);
		double want = Math.min(HOVER_STRIKE_BLOCKS, (dist < 0.5 ? HOVER_STRIKE_BLOCKS : dist) + HOVER_STRIKE_OVERSHOOT);
		double clear = Math.min(EraOneMk34Access.wallDistance(p, body, dir, want), EraOneMk34Access.wallDistance(p, p.position().add(0, 0.3, 0), dir, want));
		s.strikeFrom = p.position();
		s.strikeDir = dir;
		s.strikeLen = Math.max(0.0, clear - 0.4);
		s.strikeTick = 0;
		s.strikePhase = 2;
		fallSafe(p, s);
		ServerLevel level = EraOneMk34Access.level(p);
		level.sendParticles(ParticleTypes.EXPLOSION, p.getX(), p.getY() + 0.8, p.getZ(), 1, 0, 0, 0, 0);
		level.sendParticles(ParticleTypes.FLAME, p.getX(), p.getY() + 0.5, p.getZ(), 20, 0.3, 0.3, 0.3, 0.08);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK3_FLYING_PUNCH, IronManAbilityFx.MK3_PUNCH_TICKS + 4);
		EraOneMk34Access.sound(p, IronManSounds.DASH, 1.0f, 1.2f);
		IronManSounds.play(p, IronManSounds.FLIGHT_BURST, 0.9f, 1.4f);
		if (!strikeTick(p, s)) {
			s.strikePhase = 0;
		}
	}

	/** One tick of the dash: the stretch of the path covered this tick (by its own clock) hits what is on it, each once. */
	private static boolean strikeTick(ServerPlayer p, EraOneMk34State.P s) {
		s.strikeTick++;
		double a = Math.min(s.strikeLen, (s.strikeTick - 1) * HOVER_STRIKE_SPEED);
		double b = Math.min(s.strikeLen, s.strikeTick * HOVER_STRIKE_SPEED);
		Vec3 pa = s.strikeFrom.add(s.strikeDir.scale(a)).add(0, 0.9, 0);
		Vec3 pb = s.strikeFrom.add(s.strikeDir.scale(Math.max(b, a + 0.5))).add(0, 0.9, 0);
		ServerLevel level = EraOneMk34Access.level(p);
		for (LivingEntity e : EraOneMk34Access.along(p, pa, pb, HOVER_STRIKE_WIDTH)) {
			if (!s.strikeHit.add(e.getId())) {
				continue;
			}
			EraOneMk34Access.hit(p, e, HOVER_STRIKE_DAMAGE);
			double resist = 1.0 - Math.min(0.9, e.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
			e.setDeltaMovement(s.strikeDir.scale(HOVER_STRIKE_KNOCK * resist).add(0, HOVER_STRIKE_LIFT * resist, 0));
			e.hurtMarked = true;
			e.hasImpulse = true;
			Vec3 c = EraOneMk34Access.centre(e);
			level.sendParticles(ParticleTypes.CRIT, c.x, c.y, c.z, 16, 0.3, 0.3, 0.3, 0.25);
			level.sendParticles(GOLD, c.x, c.y, c.z, 6, 0.25, 0.3, 0.25, 0.0);
			level.sendParticles(ParticleTypes.SWEEP_ATTACK, c.x, c.y, c.z, 1, 0, 0, 0, 0);
			EraOneMk34Access.soundAt(level, c, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.2f, 0.8f);
		}
		p.resetFallDistance();
		level.sendParticles(ParticleTypes.FLAME, p.getX(), p.getY() + 0.6, p.getZ(), 4, 0.2, 0.2, 0.2, 0.02);
		level.sendParticles(ParticleTypes.CLOUD, p.getX(), p.getY() + 0.6, p.getZ(), 1, 0.1, 0.1, 0.1, 0.01);
		boolean done = b >= s.strikeLen - 1.0e-3 || s.strikeTick > 20;
		if (done) {
			Vec3 v = p.getDeltaMovement();
			EraOneMk34Access.launch(p, new Vec3(v.x * 0.15, Math.min(v.y, 0.0) * 0.15, v.z * 0.15));
			Vec3 end = s.strikeFrom.add(s.strikeDir.scale(s.strikeLen));
			EraOneMk34Access.ring(level, end.add(0, 0.9, 0), 1.2, ParticleTypes.ELECTRIC_SPARK, 18);
			return false;
		}
		EraOneMk34Access.launch(p, s.strikeDir.scale(HOVER_STRIKE_SPEED));
		return true;
	}

	/** Gametests: 0 = no Hover Strike, 1 = hovering, 2 = diving. */
	public static int strikePhase(ServerPlayer p) {
		EraOneMk34State.P s = EraOneMk34State.peek(p);
		return s == null ? 0 : s.strikePhase;
	}

	// ================================================================== V: Tractor Beam (v0.17.7 user: replaces the Magnetic Pull)
	// the Mk IV's beam, shared: EraOneMk4Moves.tractorKey / tickTractorFor (latch, scroll distance, 4 energy a second, struggle-out)

	// ================================================================== Shift+V: power tap

	/** Is a redstone source (redstone block, lit redstone torch, lightning rod, a powered block) within 2 blocks? */
	public static BlockPos redstoneNear(ServerPlayer p) {
		ServerLevel level = EraOneMk34Access.level(p);
		BlockPos base = p.blockPosition();
		for (BlockPos bp : BlockPos.betweenClosed(base.offset(-POWER_TAP_RADIUS, -POWER_TAP_RADIUS, -POWER_TAP_RADIUS),
				base.offset(POWER_TAP_RADIUS, POWER_TAP_RADIUS + 1, POWER_TAP_RADIUS))) {
			BlockState st = level.getBlockState(bp);
			if (st.isAir()) {
				continue;
			}
			boolean torch = (st.is(Blocks.REDSTONE_TORCH) || st.is(Blocks.REDSTONE_WALL_TORCH)) && st.getValue(RedstoneTorchBlock.LIT);
			if (st.is(Blocks.REDSTONE_BLOCK) || torch || st.is(Blocks.LIGHTNING_ROD) || level.hasNeighborSignal(bp)) {
				return bp.immutable();
			}
		}
		return null;
	}

	/** Channel 3 s standing still: +40% reactor next to redstone, +10% anywhere else. The cooldown starts when it completes. */
	private static boolean powerTap(ServerPlayer p) {
		EraOneMk34State.P s = EraOneMk34State.of(p);
		if (s.tapStart != 0L) {
			return false;
		}
		s.tapStart = p.level().getGameTime();
		s.tapPos = p.position();
		s.tapNearRedstone = redstoneNear(p) != null;
		IronManAbilityFx.play(p, IronManAbilityFx.MK3_POWER_TAP, 8);
		EraOneMk34Access.sound(p, IronManSounds.REPULSOR_CHARGE, 0.8f, 0.6f);
		p.displayClientMessage(Component.translatable(s.tapNearRedstone ? "message.projecthero.ironman.e1mk3.tap_redstone"
				: "message.projecthero.ironman.e1mk3.tap_start").withStyle(ChatFormatting.AQUA), true);
		return false; // the cooldown waits for the channel to finish
	}

	private static void tickTap(ServerPlayer p, EraOneMk34State.P s, long now) {
		long age = now - s.tapStart;
		if (s.tapPos != null && p.position().distanceTo(s.tapPos) > POWER_TAP_MOVE) {
			s.tapStart = 0L;
			p.displayClientMessage(Component.translatable("message.projecthero.ironman.e1mk3.tap_cancelled"), true);
			IronManSounds.play(p, IronManSounds.POWER_FAIL, 0.5f, 1.3f);
			return;
		}
		IronManAbilityFx.hold(p, IronManAbilityFx.MK3_POWER_TAP);
		ServerLevel level = EraOneMk34Access.level(p);
		Vec3 chest = EraOneMk34Access.chest(p);
		if (age % 3 == 0) {
			BlockPos src = s.tapNearRedstone ? redstoneNear(p) : null;
			if (src != null) {
				Vec3 a = Vec3.atCenterOf(src);
				EraOneMk34Access.line(level, a, chest, ParticleTypes.ELECTRIC_SPARK, 3.0);
				level.sendParticles(net.minecraft.core.particles.DustParticleOptions.REDSTONE, a.x, a.y, a.z, 4, 0.3, 0.3, 0.3, 0.0);
			} else {
				level.sendParticles(ParticleTypes.ELECTRIC_SPARK, chest.x, chest.y, chest.z, 4, 0.5, 0.6, 0.5, 0.08);
			}
		}
		if (age % 20 == 0) {
			IronManSounds.play(p, IronManSounds.SURGE_CRACKLE, 0.6f, s.tapNearRedstone ? 1.0f : 1.4f);
			IronManSounds.play(p, SoundEvents.BEACON_AMBIENT, 0.6f, 1.6f);
		}
		if (age >= POWER_TAP_TICKS) {
			finishTap(p, s);
		}
	}

	private static void finishTap(ServerPlayer p, EraOneMk34State.P s) {
		s.tapStart = 0L;
		boolean near = redstoneNear(p) != null;
		float share = near ? POWER_TAP_REDSTONE_SHARE : POWER_TAP_BASE_SHARE;
		IronManEnergy.addEnergy(p, SUIT, IronManEnergy.capacity(SUIT) * share);
		TonyStark.triggerCooldown(p, SUIT, POWER_TAP_ID, POWER_TAP_COOLDOWN_TICKS);
		Vec3 chest = EraOneMk34Access.chest(p);
		EraOneMk34Access.level(p).sendParticles(ParticleTypes.FLASH, chest.x, chest.y, chest.z, 1, 0, 0, 0, 0);
		EraOneMk34Access.sound(p, IronManSounds.POWER_UP, 1.0f, 1.2f);
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.e1mk3.tap_done", Math.round(share * 100f))
				.withStyle(ChatFormatting.AQUA), true);
	}

	/** Gametests: is the Power Tap channelling? */
	public static boolean tapping(ServerPlayer p) {
		EraOneMk34State.P s = EraOneMk34State.peek(p);
		return s != null && s.tapStart != 0L;
	}

	// ================================================================== C: turbo ram (tap) / reactor overload (hold 1 s)

	/**
	 * The C key. The press marks the time; held {@link #OVERLOAD_HOLD_TICKS} the overload goes off right then (the tick does it);
	 * let go before that and it is the Turbo Ram. Each keeps its own cooldown and energy (checked and paid here). Always false
	 * for the router.
	 */
	private static boolean ramOrOverload(ServerPlayer p, IronManSuit suit, IronManComicKit.Move m, boolean pressed) {
		EraOneMk34State.P s = EraOneMk34State.of(p);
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
			tryRam(p, suit);
		}
		return false;
	}

	private static void cHoldTick(ServerPlayer p, EraOneMk34State.P s, long now) {
		if (s.cOverloadDone) {
			return;
		}
		long held = now - s.cDownAt;
		if (held >= 4) {
			IronManAbilityFx.hold(p, IronManAbilityFx.MK3_OVERLOAD_CHARGE);
			if (held % 4 == 0) {
				Vec3 c = EraOneMk34Access.chest(p);
				EraOneMk34Access.level(p).sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 2 + (int) (held / 5), 0.15, 0.15, 0.15, 0.05);
			}
			if (held == 6) {
				IronManSounds.play(p, IronManSounds.REPULSOR_CHARGE, 0.6f, 0.8f);
			}
		}
		if (held >= OVERLOAD_HOLD_TICKS) {
			s.cOverloadDone = true;
			tryOverload(p, mk3());
		}
	}

	private static boolean cooledDown(ServerPlayer p, IronManSuit suit, String key) {
		if (TonyStark.abilityReady(p, suit.id(), key)) {
			return true;
		}
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.on_cooldown",
				String.format(Locale.ROOT, "%.1f", TonyStark.abilityCooldownRemaining(p, suit.id(), key) / 20.0f)), true);
		return false;
	}

	private static boolean tryRam(ServerPlayer p, IronManSuit suit) {
		if (!cooledDown(p, suit, RAM_ID) || !IronManEraOne.canPayAmount(p, suit, TURBO_RAM_ENERGY)) {
			return false;
		}
		turboRam(p);
		TonyStark.triggerCooldown(p, suit.id(), RAM_ID, TURBO_RAM_COOLDOWN_TICKS);
		IronManEraOne.payAmount(p, suit, TURBO_RAM_ENERGY);
		return true;
	}

	private static boolean tryOverload(ServerPlayer p, IronManSuit suit) {
		if (!cooledDown(p, suit, OVERLOAD_ID) || !IronManEraOne.canPayAmount(p, suit, OVERLOAD_ENERGY)) {
			return false;
		}
		// the Mk I's overload (it arms EraOneMk12State's x2, read by IronManComicState for every hit)
		EraOneMk1Moves.reactorOverload(p, suit, IronManComicKit.byId(RAM_ID));
		TonyStark.triggerCooldown(p, suit.id(), OVERLOAD_ID, OVERLOAD_COOLDOWN_TICKS);
		IronManEraOne.payAmount(p, suit, OVERLOAD_ENERGY);
		return true;
	}

	/** Gametests: C as a tap ({@code holdTicks} under 20) or a hold, released now. True when either move went off. */
	public static boolean cKeyForTests(ServerPlayer p, int holdTicks) {
		EraOneMk34State.P s = EraOneMk34State.of(p);
		s.cDownAt = p.level().getGameTime() - holdTicks;
		s.cHeld = false;
		s.cOverloadDone = false;
		return holdTicks >= OVERLOAD_HOLD_TICKS ? tryOverload(p, mk3()) : tryRam(p, mk3());
	}

	/** Gametests: is C held down right now? */
	public static boolean cHeld(ServerPlayer p) {
		EraOneMk34State.P s = EraOneMk34State.peek(p);
		return s != null && s.cHeld;
	}

	/** How far a Turbo Ram goes: {@link #TURBO_RAM_AIR_BLOCKS} in the air, {@link #TURBO_RAM_GROUND_BLOCKS} on the ground. */
	public static double ramBlocks(boolean grounded) {
		return grounded ? TURBO_RAM_GROUND_BLOCKS : TURBO_RAM_AIR_BLOCKS;
	}

	/**
	 * A shoulder-first jet charge along the aim (kept level on the ground): {@link #TURBO_RAM_DAMAGE} to everything within
	 * {@link #TURBO_RAM_WIDTH} of the path, each once, knocked aside. Stops at a wall; fall-safe.
	 */
	private static void turboRam(ServerPlayer p) {
		EraOneMk34State.P s = EraOneMk34State.of(p);
		boolean grounded = p.onGround();
		Vec3 dir = grounded ? EraOneMk1Moves.flatLook(p) : p.getLookAngle().normalize();
		Vec3 from = p.position();
		double blocks = ramBlocks(grounded);
		double knee = EraOneMk34Access.wallDistance(p, from.add(0, 0.4, 0), dir, blocks);
		double chest = EraOneMk34Access.wallDistance(p, from.add(0, 1.2, 0), dir, blocks);
		s.ramFrom = from;
		s.ramDir = dir;
		s.ramLen = Math.max(0.0, Math.min(knee, chest) - 0.4);
		s.ramTick = 0;
		s.ramHit.clear();
		fallSafe(p, s);
		EraOneMk34Access.launch(p, dir.scale(TURBO_RAM_SPEED).add(0, grounded ? 0.05 : 0.0, 0));
		EraOneMk34Access.pose(p, IronManAbilityFx.MK3_TURBO_RAM, IronManAbilityFx.MK3_RAM_TICKS);
		EraOneMk34Access.sound(p, IronManSounds.DASH, 1.0f, 1.0f);
		IronManSounds.play(p, IronManSounds.FLIGHT_BURST, 0.9f, 1.3f);
		ServerLevel level = EraOneMk34Access.level(p);
		level.sendParticles(ParticleTypes.FLAME, p.getX(), p.getY() + 0.5, p.getZ(), 20, 0.3, 0.3, 0.3, 0.06);
		level.sendParticles(ParticleTypes.EXPLOSION, p.getX(), p.getY() + 0.8, p.getZ(), 1, 0, 0, 0, 0);
		s.ramming = ramTick(p, s);
	}

	/** One tick of the ram: the stretch of the path covered this tick (by the ram's own clock) hits what is on it. */
	private static boolean ramTick(ServerPlayer p, EraOneMk34State.P s) {
		s.ramTick++;
		double a = Math.min(s.ramLen, (s.ramTick - 1) * TURBO_RAM_SPEED);
		double b = Math.min(s.ramLen, s.ramTick * TURBO_RAM_SPEED);
		Vec3 pa = s.ramFrom.add(s.ramDir.scale(a)).add(0, 0.9, 0);
		Vec3 pb = s.ramFrom.add(s.ramDir.scale(Math.max(b, a + 0.5))).add(0, 0.9, 0);
		ServerLevel level = EraOneMk34Access.level(p);
		Vec3 side = new Vec3(-s.ramDir.z, 0, s.ramDir.x);
		side = side.lengthSqr() < 1.0e-4 ? new Vec3(1, 0, 0) : side.normalize();
		for (LivingEntity e : EraOneMk34Access.along(p, pa, pb, TURBO_RAM_WIDTH)) {
			if (!s.ramHit.add(e.getId())) {
				continue;
			}
			EraOneMk34Access.hit(p, e, TURBO_RAM_DAMAGE);
			Vec3 off = e.position().subtract(s.ramFrom);
			double sign = Math.signum(off.dot(side));
			Vec3 push = side.scale(sign == 0 ? 1 : sign).scale(TURBO_RAM_KNOCK).add(s.ramDir.scale(0.4));
			double resist = 1.0 - Math.min(0.9, e.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
			e.setDeltaMovement(push.scale(resist).add(0, TURBO_RAM_LIFT, 0));
			e.hurtMarked = true;
			e.hasImpulse = true;
			Vec3 c = EraOneMk34Access.centre(e);
			level.sendParticles(ParticleTypes.CRIT, c.x, c.y, c.z, 16, 0.3, 0.3, 0.3, 0.25);
			level.sendParticles(RED, c.x, c.y, c.z, 6, 0.25, 0.3, 0.25, 0.0);
			EraOneMk34Access.soundAt(level, c, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.2f, 0.7f);
		}
		p.resetFallDistance();
		level.sendParticles(ParticleTypes.FLAME, p.getX(), p.getY() + 0.6, p.getZ(), 4, 0.2, 0.2, 0.2, 0.02);
		boolean done = b >= s.ramLen - 1.0e-3 || s.ramTick > 20;
		if (done) {
			Vec3 v = p.getDeltaMovement();
			EraOneMk34Access.launch(p, new Vec3(v.x * 0.15, Math.min(v.y, 0.0) * 0.15, v.z * 0.15));
			return false;
		}
		EraOneMk34Access.launch(p, s.ramDir.scale(TURBO_RAM_SPEED));
		return true;
	}

	// ================================================================== passive: rain / lightning

	/** One weather step: in rain, +{@link #RAIN_SHARE} every {@link #RAIN_EVERY_TICKS}; a new bolt within 8, +15%. */
	private static void tickWeather(ServerPlayer p, EraOneMk34State.P s, long now) {
		if (now >= s.rainNext) {
			s.rainNext = now + RAIN_EVERY_TICKS;
			if (p.level().isRainingAt(BlockPos.containing(p.getEyePosition())) || p.level().isRainingAt(p.blockPosition())) {
				rainStep(p);
			}
		}
		if (now % 2 == 0) {
			List<LightningBolt> bolts = p.level().getEntitiesOfClass(LightningBolt.class, p.getBoundingBox().inflate(LIGHTNING_RADIUS));
			if (bolts.isEmpty()) {
				s.boltsSeen.clear();
			}
			for (LightningBolt b : bolts) {
				if (b.distanceTo(p) <= LIGHTNING_RADIUS + 1.0 && s.boltsSeen.add(b.getId())) {
					lightningStep(p);
				}
			}
		}
	}

	/** Gametests / the weather tick: one rain top-up. */
	public static void rainStep(ServerPlayer p) {
		IronManEnergy.addEnergy(p, SUIT, IronManEnergy.capacity(SUIT) * RAIN_SHARE);
		EraOneMk34Access.level(p).sendParticles(ParticleTypes.ELECTRIC_SPARK, p.getX(), p.getY() + 1.2, p.getZ(), 2, 0.3, 0.4, 0.3, 0.02);
	}

	private static void lightningStep(ServerPlayer p) {
		IronManEnergy.addEnergy(p, SUIT, IronManEnergy.capacity(SUIT) * LIGHTNING_SHARE);
		Vec3 c = EraOneMk34Access.chest(p);
		EraOneMk34Access.level(p).sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 30, 0.4, 0.6, 0.4, 0.2);
		IronManSounds.play(p, IronManSounds.POWER_UP, 0.9f, 1.5f);
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.e1mk3.lightning", Math.round(LIGHTNING_SHARE * 100f))
				.withStyle(ChatFormatting.AQUA), true);
	}

	// ================================================================== tick

	/** Per server tick for a player with state ({@code active} = the Mk III is worn and working). */
	static void tick(ServerPlayer p, EraOneMk34State.P s, boolean active) {
		long now = p.level().getGameTime();
		if (!active) {
			s.barrageHeld = false;
			s.diving = false;
			s.strikePhase = 0;
			s.unibeamStart = 0L;
			// v0.17.7 (user) the unified kit: another suit with the Oil Slick on its wheel sprays from this same state (IronManArmoury)
			ArmourySpec.Spec other = ArmourySpec.of(com.projecthero.mod.ironman.IronManArmor.wornSuitId(p));
			if (other == null || !other.has(ArmourySpec.W_OIL)) {
				s.oilHeld = false;
			}
			s.tapStart = 0L;
			s.ramming = false;
			s.cHeld = false;
			EraOneMk4Moves.tickTractorFor(p, s, now, SUIT, false); // v0.17.7: the shared beam lets go with the suit
			if (s.fallSafeUntil > now) {
				p.resetFallDistance();
			}
			return;
		}
		EraOneMk4Moves.tickTractorFor(p, s, now, SUIT, true); // v0.17.7 (user): V Tractor Beam (the Mk IV's, shared)
		tickBarrage(p, s, now);
		if (s.diving) {
			tickDive(p, s, now);
		}
		if (s.strikePhase != 0) {
			tickStrike(p, s, now);
		}
		if (s.unibeamStart != 0L) {
			tickUnibeam(p, s, now);
		}
		tickOil(p, s, now);
		if (s.tapStart != 0L) {
			tickTap(p, s, now);
		}
		if (s.ramming) {
			s.ramming = ramTick(p, s);
		}
		if (s.cHeld) {
			cHoldTick(p, s, now);
		}
		if (s.fallSafeUntil > now) {
			p.resetFallDistance();
			if (now - s.fallSafeStart > 6 && !s.diving && s.strikePhase == 0 && !s.ramming && (p.onGround() || p.isInWater())) {
				s.fallSafeUntil = 0L;
			}
		}
		tickWeather(p, s, now);
	}

	/** The suit the moves belong to (gametests). */
	public static IronManSuit suit() {
		return mk3();
	}
}
