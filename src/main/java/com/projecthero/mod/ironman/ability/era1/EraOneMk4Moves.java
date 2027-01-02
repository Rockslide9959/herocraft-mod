package com.projecthero.mod.ironman.ability.era1;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.hero.power.AbilityHelpers;
import com.projecthero.mod.ironman.IronManAbilityFx;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.IronManTargeting;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.EraOneMk34Access;
import com.projecthero.mod.ironman.ability.IronManComicKit;
import com.projecthero.mod.ironman.ability.RepulsorArm;
import com.projecthero.mod.ironman.data.TonyStarkState;
import com.projecthero.mod.ironman.suit.IronManSuit;
import com.projecthero.mod.ironman.suit.IronManSuits;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBlockTags;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 (user-approved) Era I: the Mk IV HYDRO moveset ({@code mark_4}, ids {@code e1mk4_*}) -- the deep-sea suit: compressed-air
 * repulsors, an electric-eel field, an underwater missile, a whirlpool, a harpoon, water-pressure crushes, jets, an ink screen, a
 * tractor beam and a sonar ping.
 * <pre>
 *   passive  Eel Field              (round 2, user) a shock field round the suit: anything harmable within 2 blocks (3.5
 *                                   underwater) takes 4 (6 underwater) every 0.5 s, a 0.5 s stun on first touch
 *   R        Repulsor Blast (air)   12, a compressed-air shockwave (no glowing beam), knockback; alternating hands
 *   Shift+R  Pressure Cannon        HOLD: charge 1 s, release = 22 to everything on a ~20-block line, strong knockback
 *   G        Underwater Missile     (round 2, user) a torpedo along the aim: fast and straight in water, slower and arcing in air;
 *                                   23 to what it strikes, 12 within 3, breaks blocks (power 2.5, mobGriefing + terrain config)
 *   Shift+G  Whirlpool              (round 2, my design) a vortex where you aim (16 blocks) for 5 s: pulls and spins everything
 *                                   within 5 (7 underwater) to its centre, 3 every 0.5 s
 *   Z        Harpoon                (round 2, user) fired along the aim (24 blocks, hit or miss); it sticks into a creature (20) or a
 *                                   block and holds; Z again reels it in (a boss / big mob / block reels YOU in); 6 s or out of
 *                                   range lets go; the cooldown starts when it is back
 *   Shift+Z  Abyssal Crush          ULTIMATE: charge 1 s, then 60 at the centre falling to 20 at 8 blocks + Slowness III 4 s;
 *                                   underwater / in rain: radius 12 and everything is dragged in first
 *   X        Hydro Jets             a jet burst along the aim: ~6 blocks on land, a 16-block dash underwater; fall-safe
 *   Shift+X  Depth Dive             rocket along the aim (down into a slam, up out of the water for a breach); 15 within 3
 *   V        Ink Screen             a 6 s ink cloud: mobs cannot target you / your squad in it (the Mk I smoke rules), blinded;
 *                                   round 3 (user): much more ink, and the Smoke Bomb effect inside it (mobs blinded, lose any target)
 *   Shift+V  Tractor Beam           a TOGGLE: latch onto what you aim at within 30 (items, players, squadmates, mobs) and hold
 *                                   it out along your look; the scroll wheel sets the distance (2-30); 4 energy a second
 *   C        Sonar Ping             tap: every mob within 32 outlined 6 s (yours only), ores within 16 shown
 *   hold C   Reactor Overload       held 1 s: the next hit x2 (the Mk I's shared overload)
 * </pre>
 * Passives (here + {@code IronManPassives} + {@code mixin.LivingEntityHydroWalkMixin} / {@code mixin.PlayerHydroNoSwimMixin}): 25%
 * slower walking and lower jumps on land; round 2 (user) underwater it never swims -- it walks the seabed with land physics, jumps
 * higher (~2.5 blocks) and falls slower (40% gravity, capped fall speed); flying underwater is its swimming: 15 b/s cruise, 35
 * sprinting, and a double tap of the sprint key while sprint-flying underwater boosts it to 55 (no time limit, ends when the sprint
 * flight does); clear water vision; unlimited air; the faceplate stays sealed; the Eel Field. Every number the user sets is a
 * named constant here (the kit reads them).
 */
public final class EraOneMk4Moves {
	public static final String SUIT = "mark_4";

	// ---------------------------------------------------------------- passives
	/** Walking on land: -25% (ADD_MULTIPLIED_TOTAL) -- not in water, not flying. */
	public static final double LAND_WALK_PENALTY = -0.25;
	/** Jumping on land: -8% jump strength (~1.06 blocks instead of 1.25, a full block still clears). */
	public static final double LAND_JUMP_PENALTY = -0.08;
	// round 2 (user): "when the player is underwater ... player cant swim ... just walks underwater and jumps ... as if theyre above
	// ground, player jumps higher and falls down slower underwater ... player can fly underwater and this acts as their swimming"
	/** Underwater (walking, not flying): gravity x this (land physics otherwise) -- a normal jump then rises ~2.5 blocks. */
	public static final double UNDERWATER_GRAVITY_FACTOR = 0.4;
	/** Underwater jump strength x this (1 = the land jump; the lower gravity alone lifts it to ~2.5 blocks). */
	public static final double UNDERWATER_JUMP_MULTIPLIER = 1.0;
	/** Underwater the fall speed is capped here (blocks a tick; 10 b/s -- land falls reach ~78 b/s). */
	public static final double UNDERWATER_MAX_FALL_SPEED = 0.5;
	/** Flying underwater: the cruise / sprint-flight / boosted speeds, blocks a second. */
	public static final double WATER_FLIGHT_CRUISE_BPS = 15.0;
	public static final double WATER_FLIGHT_SPRINT_BPS = 35.0;
	public static final double WATER_FLIGHT_BOOST_BPS = 55.0;
	/** The boost: two presses of the sprint key within this many ticks while sprint-flying underwater (client). */
	public static final int WATER_BOOST_DOUBLE_TAP_TICKS = 7;
	/** Synced ({@code TonyStarkState.abilityReadyAt}, {@code mark_4/<key>} = {@link Long#MAX_VALUE}) while the boost is on. */
	public static final String WATER_BOOST_KEY = "e1mk4_water_boost";

	// ---------------------------------------------------------------- passive: the Eel Field (round 2, user)
	// "the hydro armour is supposed to have an eel like electric field that harms creatures that get close or touch him"
	/** Reach of the field: anything whose box comes within this of the chest (blocks); bigger underwater. */
	public static final double EEL_FIELD_RADIUS = 2.0;
	public static final double EEL_FIELD_WATER_RADIUS = 3.5;
	/** The shock each creature in the field takes every {@link #EEL_FIELD_INTERVAL_TICKS}; harder underwater. */
	public static final float EEL_FIELD_DAMAGE = 4f;
	public static final float EEL_FIELD_WATER_DAMAGE = 6f;
	public static final int EEL_FIELD_INTERVAL_TICKS = 10;
	/** First touch: a brief stun (a creature that left the field for {@link #EEL_FIELD_STUN_REARM_TICKS} gets it again). */
	public static final int EEL_FIELD_STUN_TICKS = 10;
	public static final int EEL_FIELD_STUN_REARM_TICKS = 60;
	/** At most this many arcs drawn per pulse (all of them are still shocked). */
	public static final int EEL_FIELD_MAX_ARCS = 6;

	// ---------------------------------------------------------------- R / Shift+R
	public static final String AIR_BLAST_ID = "e1mk4_air_blast";
	public static final float AIR_BLAST_DAMAGE = 12f;
	public static final int AIR_BLAST_COOLDOWN_TICKS = 20;
	public static final float AIR_BLAST_ENERGY = 8f;
	public static final double AIR_BLAST_RANGE = 32.0;
	public static final double AIR_BLAST_WIDTH = 0.8;
	public static final double AIR_BLAST_KNOCK = 1.3;
	public static final String CANNON_ID = "e1mk4_pressure_cannon";
	/** Pressure Cannon: 22 (round 2: the user briefly asked for 15, then "make pressure cannons damage 22 again"). */
	public static final float CANNON_DAMAGE = 22f;
	public static final int CANNON_COOLDOWN_TICKS = 6 * 20;
	public static final float CANNON_ENERGY = 20f;
	public static final int CANNON_CHARGE_TICKS = 20;
	/** A held charge fires itself after this long. */
	public static final int CANNON_MAX_HOLD_TICKS = 3 * 20;
	public static final double CANNON_RANGE = 20.0;
	public static final double CANNON_WIDTH = 1.1;
	public static final double CANNON_KNOCK = 2.4;
	public static final double CANNON_LIFT = 0.4;
	/** An early release deals this share at the least (full at {@link #CANNON_CHARGE_TICKS}). */
	public static final float CANNON_MIN_SHARE = 0.5f;

	// ---------------------------------------------------------------- G / Shift+G
	// round 2 (user): "replace his eel abilities with an underwater missle that destroys blocks please and another ability"
	public static final String MISSILE_ID = "e1mk4_underwater_missile";
	/** To the creature it strikes / to everything else whose centre is within {@link #MISSILE_SPLASH_RADIUS} of the blast. */
	public static final float MISSILE_DAMAGE = 23f; // v0.17.7 (user) round 3: 23 (was 16)
	public static final float MISSILE_SPLASH_DAMAGE = 12f; // v0.17.7 round 3: scaled with the direct hit (8 x 23/16 = 11.5, rounded to 12)
	public static final double MISSILE_SPLASH_RADIUS = 3.0;
	/** The block-breaking blast (a TNT-style explosion of this power that hurts nobody; mobGriefing + the terrain config). */
	public static final float MISSILE_BLOCK_POWER = 2.5f;
	/** Speeds (blocks a tick): a straight run underwater, a slower lob in the air that falls {@link #MISSILE_AIR_GRAVITY} a tick. */
	public static final double MISSILE_WATER_SPEED = 1.8;
	public static final double MISSILE_AIR_SPEED = 1.1;
	public static final double MISSILE_AIR_GRAVITY = 0.035;
	/** Goes off by itself after this long. */
	public static final int MISSILE_MAX_TICKS = 80;
	/** The blast shoves what it catches (harder underwater: the water itself is thrown out). */
	public static final double MISSILE_SHOVE = 0.6;
	public static final double MISSILE_WATER_SHOVE = 1.1;
	public static final int MISSILE_COOLDOWN_TICKS = 5 * 20;
	public static final float MISSILE_ENERGY = 15f;
	// round 2 (my design for "another ability"): the Whirlpool
	public static final String WHIRLPOOL_ID = "e1mk4_whirlpool";
	/** Where it opens: the first creature / block on the aim within this, else this far out (on the ground in the air). */
	public static final double WHIRLPOOL_RANGE = 16.0;
	public static final int WHIRLPOOL_TICKS = 5 * 20;
	public static final double WHIRLPOOL_RADIUS = 5.0;
	public static final double WHIRLPOOL_WATER_RADIUS = 7.0;
	/** Every {@link #WHIRLPOOL_HIT_INTERVAL_TICKS}: this to everything inside (6 a second, 30 over the full 5 s). */
	public static final float WHIRLPOOL_DAMAGE = 3f;
	public static final int WHIRLPOOL_HIT_INTERVAL_TICKS = 10;
	/** The drag toward the centre and the spin round it (blocks a tick), the lift in the middle; bosses move at a fraction. */
	public static final double WHIRLPOOL_PULL = 0.3;
	public static final double WHIRLPOOL_WATER_PULL = 0.45;
	public static final double WHIRLPOOL_SPIN = 0.3;
	public static final double WHIRLPOOL_LIFT = 0.05;
	public static final double WHIRLPOOL_BOSS_FACTOR = 0.2;
	public static final int WHIRLPOOL_COOLDOWN_TICKS = 14 * 20;
	public static final float WHIRLPOOL_ENERGY = 20f;

	// ---------------------------------------------------------------- Z / Shift+Z
	public static final String HARPOON_ID = "e1mk4_harpoon";
	/** Round 2 (user): "increase harpoon damage to 20". */
	public static final float HARPOON_DAMAGE = 20f;
	public static final double HARPOON_RANGE = 24.0;
	/** Round 2 (user): the harpoon is a real shot now -- it flies this fast (blocks a tick) along the aim, hit or miss. */
	public static final double HARPOON_SPEED = 2.0;
	/** How close (blocks) it must pass a creature's box to stick in. */
	public static final double HARPOON_HIT_MARGIN = 0.3;
	/** Stuck in something and not reeled in within this long: it lets go. */
	public static final int HARPOON_ATTACH_TICKS = 6 * 20;
	/** Stuck in something that gets further away than this: the cable lets go. */
	public static final double HARPOON_SNAP_RANGE = 32.0;
	/** The cooldown, from when the harpoon is back (a miss, a release, the end of a reel). */
	public static final int HARPOON_COOLDOWN_TICKS = 6 * 20;
	public static final float HARPOON_ENERGY = 10f;
	/** Synced ({@code mark_4/<key>}): 1 flying, 2 stuck in something, 3 reeling; absent = none (the HUD's Z box reads it). */
	public static final String HARPOON_STATE_KEY = "e1mk4_harpoon_state";
	/** Reel speeds (blocks a tick) and when the reel stops. */
	public static final double HARPOON_PULL_MOB_SPEED = 1.1;
	public static final double HARPOON_PULL_SELF_SPEED = 1.3;
	public static final double HARPOON_STOP_DISTANCE = 2.0;
	public static final int HARPOON_MAX_TICKS = 30;
	/** A mob wider / taller than this (or any boss) is too heavy: you are reeled to it instead. */
	public static final double HARPOON_HEAVY_WIDTH = 1.4;
	public static final double HARPOON_HEAVY_HEIGHT = 2.6;
	public static final String CRUSH_ID = "e1mk4_abyssal_crush";
	/** Round 2 (user): "increase abyssal crush damage to 60" -- the edge keeps the 3:1 falloff (was 30 / 10). */
	public static final float CRUSH_DAMAGE = 60f;
	public static final float CRUSH_EDGE_DAMAGE = 20f;
	/** Full damage out to here, then falling off to {@link #CRUSH_EDGE_DAMAGE} at the edge. */
	public static final double CRUSH_FULL_RADIUS = 2.0;
	public static final double CRUSH_RADIUS = 8.0;
	public static final double CRUSH_WET_RADIUS = 12.0;
	public static final int CRUSH_CHARGE_TICKS = 20;
	public static final int CRUSH_SLOW_TICKS = 4 * 20;
	public static final int CRUSH_SLOW_AMPLIFIER = 2;
	/** Underwater / in rain: the drag toward you during the charge (blocks a tick, capped). */
	public static final double CRUSH_DRAG_SPEED = 0.5;
	public static final int CRUSH_COOLDOWN_TICKS = 90 * 20;
	public static final float CRUSH_ENERGY = 60f;

	// ---------------------------------------------------------------- X / Shift+X
	public static final String JETS_ID = "e1mk4_hydro_jets";
	public static final double JETS_LAND_BLOCKS = 6.0;
	public static final double JETS_WATER_BLOCKS = 16.0;
	public static final double JETS_WATER_SPEED = 1.6;
	public static final int JETS_COOLDOWN_TICKS = 3 * 20;
	public static final float JETS_ENERGY = 8f;
	public static final String DIVE_ID = "e1mk4_depth_dive";
	public static final float DIVE_DAMAGE = 15f; // v0.17.7 (user) round 3: 15 (was 12)
	public static final double DIVE_RADIUS = 3.0;
	public static final double DIVE_SPEED = 1.8;
	public static final int DIVE_MAX_TICKS = 40;
	/** Leaving the water going up: a breach launch of this much upward speed (then fall-safe, a slam on landing). */
	public static final double DIVE_BREACH_VY = 1.2;
	public static final int DIVE_COOLDOWN_TICKS = 8 * 20;
	public static final float DIVE_ENERGY = 15f;
	public static final int FALL_SAFE_TICKS = 100;

	// ---------------------------------------------------------------- V / Shift+V
	public static final String INK_ID = "e1mk4_ink_screen";
	public static final int INK_TICKS = 6 * 20;
	public static final double INK_RADIUS = 5.0;
	public static final double INK_WATER_RADIUS = 7.0;
	public static final int INK_COOLDOWN_TICKS = 14 * 20;
	public static final float INK_ENERGY = 15f;
	public static final String TRACTOR_ID = "e1mk4_tractor_beam";
	public static final double TRACTOR_RANGE = 30.0;
	public static final float TRACTOR_MIN_DISTANCE = 2f;
	public static final float TRACTOR_MAX_DISTANCE = 30f;
	/** One scroll notch moves the hold point this far. */
	public static final float TRACTOR_SCROLL_STEP = 1f;
	public static final float TRACTOR_ENERGY_PER_SECOND = 4f;
	/** The hold distance eases toward the scrolled one by this share a tick. */
	public static final float TRACTOR_SMOOTH = 0.25f;
	/** The pull toward the hold point: velocity = gap x spring, capped. Bosses move at a fraction of it. */
	public static final double TRACTOR_SPRING = 0.35;
	public static final double TRACTOR_MAX_SPEED = 1.6;
	public static final double TRACTOR_BOSS_FACTOR = 0.2;
	/** Line of sight lost this long lets go. */
	public static final int TRACTOR_LOS_GRACE_TICKS = 20;
	/** A dropped player takes no fall damage for this long. */
	public static final int TRACTOR_FALL_GRACE_TICKS = 60;
	/** The cooldown after letting go. */
	public static final int TRACTOR_COOLDOWN_TICKS = 10 * 20;
	public static final float TRACTOR_CLASH_POWER = 0.8f;
	public static final int TRACTOR_COLOUR = 0x7FFFE8;
	/** v0.17.7 (user): a player who struggles free (the Spider-Man cocoon minigame) is thrown clear of the beam at this speed. */
	public static final double TRACTOR_BREAK_FLING = 0.6;
	/** Synced (TonyStarkState.abilityReadyAt, {@code mark_4/<key>}): the hold distance in tenths while latched; absent = off. */
	public static final String TRACTOR_DIST_KEY = "e1mk4_tractor_dist";

	// ---------------------------------------------------------------- C
	public static final String SONAR_ID = "e1mk4_sonar_ping";
	public static final double SONAR_RADIUS = 32.0;
	public static final int SONAR_MARK_TICKS = 6 * 20;
	public static final int SONAR_ORE_RADIUS = 16;
	public static final int SONAR_ORE_MAX = 96;
	public static final int SONAR_COOLDOWN_TICKS = 12 * 20;
	public static final float SONAR_ENERGY = 10f;
	public static final String OVERLOAD_ID = "e1mk4_reactor_overload";
	public static final int OVERLOAD_HOLD_TICKS = 20;
	public static final int OVERLOAD_COOLDOWN_TICKS = 20 * 20;
	public static final float OVERLOAD_ENERGY = 50f;

	private static final DustParticleOptions ORE = new DustParticleOptions(new org.joml.Vector3f(0.25f, 1f, 0.85f), 1.4f);
	private static final DustParticleOptions WATER = new DustParticleOptions(new org.joml.Vector3f(0.15f, 0.45f, 0.85f), 1.6f);

	/** Pose / beam kinds (client IronManAbilityVisuals / IronManMk4Visuals). */
	public static final int BEAM_AIR = 17;
	public static final int BEAM_EEL = 18;
	public static final int BEAM_TRACTOR = 19;
	public static final int BEAM_HARPOON = 20;
	public static final int BEAM_CANNON = 21;

	private static boolean hooked;

	private EraOneMk4Moves() {
	}

	static void init() {
		EraOneMk34State.initialize();
		hooks();
		EraOneMk3Moves.tap(AIR_BLAST_ID, (p, suit, m) -> airBlast(p, m.damage()));
		IronManEraOne.register(CANNON_ID, (p, suit, m, pressed) -> cannonKey(p, pressed));
		EraOneMk3Moves.tap(MISSILE_ID, (p, suit, m) -> underwaterMissile(p, m.damage()));
		EraOneMk3Moves.tap(WHIRLPOOL_ID, (p, suit, m) -> whirlpool(p));
		EraOneMk3Moves.tap(HARPOON_ID, (p, suit, m) -> harpoonKey(p, suit));
		EraOneMk3Moves.tap(CRUSH_ID, (p, suit, m) -> abyssalCrush(p));
		EraOneMk3Moves.tap(JETS_ID, (p, suit, m) -> hydroJets(p));
		EraOneMk3Moves.tap(DIVE_ID, (p, suit, m) -> depthDive(p));
		EraOneMk3Moves.tap(INK_ID, (p, suit, m) -> inkScreen(p));
		EraOneMk3Moves.tap(TRACTOR_ID, (p, suit, m) -> tractorKey(p, suit, TRACTOR_ID));
		IronManEraOne.register(SONAR_ID, EraOneMk4Moves::sonarOrOverload);
		// the overload's own id stays loadable (a stale cooldown / binding): it is the hold half of C
		EraOneMk3Moves.tap(OVERLOAD_ID, (p, suit, m) -> tryOverload(p, suit));
	}

	/** A player dropped by a tractor beam takes no fall damage for a moment (the wearer's own fall safety is the Mk III hook's). */
	private static void hooks() {
		if (hooked) {
			return;
		}
		hooked = true;
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> !(entity instanceof ServerPlayer p
				&& source.is(DamageTypeTags.IS_FALL) && tractorGrace(p)));
		// v0.17.7 (user): a player held by a tractor beam struggles out with the Spider-Man cocoon minigame (A / D alternately)
		com.projecthero.mod.spider.SpiderStruggle.registerHold(new com.projecthero.mod.spider.SpiderStruggle.Hold() {
			@Override
			public boolean holds(ServerPlayer player) {
				return EraOneMk34State.tractorHolder(player) != null;
			}

			@Override
			public void breakOut(ServerPlayer player) {
				tractorStruggledFree(player);
			}
		});
	}

	private static IronManSuit mk4() {
		return IronManSuits.byId(SUIT);
	}

	/** The suit the moves belong to (gametests). */
	public static IronManSuit suit() {
		return mk4();
	}

	// ================================================================== passives (either side)

	/** Is the full Mk IV worn? Either side (the armour slots are synced). */
	public static boolean wearing(Player p) {
		return p != null && IronManArmor.wearingFullSuit(p, SUIT);
	}

	/**
	 * Does this player walk underwater like on land right now (the full Mk IV, in water, not flying)? Either side:
	 * {@code mixin.LivingEntityHydroWalkMixin} gives them the land physics in water (no drag, no float) with
	 * {@link #UNDERWATER_GRAVITY_FACTOR} gravity, the capped fall and the seabed jumps.
	 */
	public static boolean walksUnderwater(Player p) {
		return p.isInWater() && !p.getAbilities().flying && !p.isSpectator() && !p.isPassenger()
				&& !p.getAttachedOrElse(ModAttachments.IRON_MAN_FLYING, false) && wearing(p);
	}

	/** Round 2 (user): "player cant swim": the full Mk IV never swims (no swim pose, no sprint-swim). Either side. */
	public static boolean noSwimming(Player p) {
		return p != null && !p.isSpectator() && wearing(p);
	}

	/** Gravity this tick for {@code p} given vanilla's {@code gravity} ({@link #UNDERWATER_GRAVITY_FACTOR} walking underwater). */
	public static double underwaterGravity(Player p, double gravity) {
		return walksUnderwater(p) ? gravity * UNDERWATER_GRAVITY_FACTOR : gravity;
	}

	/** Is the Hydro Boost switched on (synced flag)? Either side. */
	public static boolean waterBoostOn(TonyStarkState state) {
		return state != null && state.abilityReadyAt.getOrDefault(SUIT + "/" + WATER_BOOST_KEY, 0L) == Long.MAX_VALUE;
	}

	/** Boosting right now: the flag, the full Mk IV, flying, sprinting, in water. Either side (the client flight reads it). */
	public static boolean waterBoosting(Player p) {
		return p != null && p.isInWater() && p.isSprinting() && p.getAttachedOrElse(ModAttachments.IRON_MAN_FLYING, false)
				&& waterBoostOn(p.getAttachedOrElse(ModAttachments.TONY_STARK_STATE, null)) && wearing(p);
	}

	/** Underwater flight speed, blocks a second: {@link #WATER_FLIGHT_CRUISE_BPS} / sprinting / boosted. */
	public static double waterFlightBps(boolean sprint, boolean boost) {
		return sprint ? (boost ? WATER_FLIGHT_BOOST_BPS : WATER_FLIGHT_SPRINT_BPS) : WATER_FLIGHT_CRUISE_BPS;
	}

	/**
	 * The directional-flight numbers while the Mk IV flies underwater (the client's {@code DirectionalFlight} uses these in water,
	 * the suit's own air flight elsewhere): the suit's handling at {@link #waterFlightBps}.
	 */
	public static com.projecthero.mod.flight.DirectionalFlightModel.Tune waterFlightTune(IronManSuit suit, boolean sprint, boolean boost) {
		IronManSuit s = suit != null ? suit : mk4();
		return com.projecthero.mod.flight.DirectionalFlightModel.ironManSuit(s.flightSpeed(), s.flightAcceleration(), s.maxFlightSpeedMps(),
				waterFlightBps(sprint, sprint && boost), sprint, false, 1.0);
	}

	/** Clear water vision (no water fog, full water brightness): the full Mk IV with its eyes under water. Either side. */
	public static boolean clearWaterVision(Player p) {
		return p != null && p.isEyeInFluid(FluidTags.WATER) && wearing(p);
	}

	/** The land penalty applies (the full Mk IV on its feet out of the water, not flying). */
	public static boolean landPenalty(Player p) {
		return !p.isInWater() && !p.getAbilities().flying && !p.getAttachedOrElse(ModAttachments.IRON_MAN_FLYING, false);
	}

	/** In water (the fluid at the feet / body, not only the synced flag -- works the tick you jump in). */
	public static boolean wet(ServerPlayer p) {
		return p.isInWater() || p.level().getFluidState(BlockPos.containing(p.getX(), p.getY() + 0.3, p.getZ())).is(FluidTags.WATER);
	}

	private static boolean wetAt(ServerLevel level, Vec3 at) {
		return level.getFluidState(BlockPos.containing(at)).is(FluidTags.WATER);
	}

	/** Underwater or standing in rain (the Abyssal Crush's big version). */
	public static boolean soaked(ServerPlayer p) {
		return wet(p) || p.level().isRainingAt(BlockPos.containing(p.getEyePosition())) || p.level().isRainingAt(p.blockPosition());
	}

	/** Standing on something (the synced flag, or a solid block right under the feet). */
	private static boolean grounded(ServerPlayer p) {
		if (p.onGround()) {
			return true;
		}
		BlockPos below = BlockPos.containing(p.getX(), p.getY() - 0.2, p.getZ());
		return !p.level().getBlockState(below).getCollisionShape(p.level(), below).isEmpty();
	}

	private static void fallSafe(ServerPlayer p, EraOneMk34State.P s) {
		long now = p.level().getGameTime();
		s.fallSafeStart = now;
		s.fallSafeUntil = now + FALL_SAFE_TICKS;
		p.resetFallDistance();
	}

	private static void cooldown(ServerPlayer p, String key, int ticks) {
		TonyStark.triggerCooldown(p, SUIT, key, ticks);
	}

	private static boolean cooledDown(ServerPlayer p, String key) {
		if (TonyStark.abilityReady(p, SUIT, key)) {
			return true;
		}
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.on_cooldown",
				String.format(Locale.ROOT, "%.1f", TonyStark.abilityCooldownRemaining(p, SUIT, key) / 20.0f)), true);
		return false;
	}

	// ================================================================== R: Repulsor Blast (air)

	/**
	 * One compressed-air shot from {@code from} along the aim: {@code damage} to the first thing within {@code width} of the line
	 * (every one when {@code pierce}), each shoved {@code knock} along the shot. Drawn as a travelling shockwave (beam kind
	 * {@code kind}); underwater a bubble trail. Returns what it hit.
	 */
	private static List<LivingEntity> airShot(ServerPlayer p, Vec3 from, double range, double width, boolean pierce, float damage,
			double knock, double lift, int kind) {
		Vec3 dir = IronManTargeting.aim(p, from, p.getLookAngle(), range).normalize();
		double len = EraOneMk34Access.wallDistance(p, from, dir, range);
		Vec3 end = from.add(dir.scale(len));
		List<LivingEntity> hits = EraOneMk34Access.along(p, from, end, width);
		if (!pierce && !hits.isEmpty()) {
			hits = List.of(hits.get(0));
			end = EraOneMk34Access.centre(hits.get(0));
		}
		EraOneMk34Access.broadcastBeam(p, from, end, kind);
		for (LivingEntity e : hits) {
			if (EraOneMk34Access.hit(com.projecthero.mod.ironman.PartDamage.from(p, from), e, damage)) {
				double resist = 1.0 - Math.min(0.9, e.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
				e.setDeltaMovement(e.getDeltaMovement().scale(0.2).add(dir.scale(knock * resist)).add(0, lift * resist, 0));
				e.hurtMarked = true;
				e.hasImpulse = true;
			}
		}
		ServerLevel level = EraOneMk34Access.level(p);
		if (wet(p) || wetAt(level, from)) {
			EraOneMk34Access.line(level, from, end, ParticleTypes.BUBBLE, 3.0);
			level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, end.x, end.y, end.z, 16, 0.3, 0.3, 0.3, 0.1);
		} else {
			level.sendParticles(ParticleTypes.GUST, end.x, end.y, end.z, 1, 0, 0, 0, 0);
		}
		level.sendParticles(ParticleTypes.CLOUD, end.x, end.y, end.z, 8, 0.2, 0.2, 0.2, 0.05);
		return hits;
	}

	private static boolean airBlast(ServerPlayer p, float damage) {
		boolean left = RepulsorArm.pick(p); // v0.17.7 (user): alternating palms, right / left per shot
		Vec3 from = RepulsorArm.palm(p, left);
		airShot(p, from, AIR_BLAST_RANGE, AIR_BLAST_WIDTH, false, damage, AIR_BLAST_KNOCK, 0.2, BEAM_AIR);
		ServerLevel level = EraOneMk34Access.level(p);
		level.sendParticles(wet(p) ? ParticleTypes.BUBBLE : ParticleTypes.SMALL_GUST, from.x, from.y, from.z, 3, 0.05, 0.05, 0.05, 0.02);
		EraOneMk34Access.pose(p, left ? IronManAbilityFx.MK4_AIR_BLAST_LEFT : IronManAbilityFx.MK4_AIR_BLAST, IronManAbilityFx.MK4_SHOT_TICKS);
		EraOneMk34Access.soundAt(level, from, SoundEvents.WIND_CHARGE_BURST, 0.9f, 1.35f + p.getRandom().nextFloat() * 0.1f);
		if (wet(p)) {
			EraOneMk34Access.soundAt(level, from, SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, 0.8f, 1.6f);
		}
		return true;
	}

	// ================================================================== Shift+R: Pressure Cannon (HOLD)

	/** The charge share {@link #CANNON_MIN_SHARE}..1 for a hold of {@code held} ticks. */
	public static float cannonShare(long held) {
		return (float) Math.max(CANNON_MIN_SHARE, Math.min(1.0, held / (double) CANNON_CHARGE_TICKS));
	}

	/** HOLD: the press commits (pays, cooldown) and starts the charge; the release (or 3 s) fires the cannon. */
	private static boolean cannonKey(ServerPlayer p, boolean pressed) {
		EraOneMk34State.P s = EraOneMk34State.of(p);
		long now = p.level().getGameTime();
		if (pressed) {
			if (s.cannonStart != 0L) {
				return false;
			}
			s.cannonStart = now;
			EraOneMk34Access.pose(p, IronManAbilityFx.MK4_CANNON_CHARGE, 8);
			IronManSounds.play(p, SoundEvents.BREEZE_INHALE, 0.9f, 0.7f);
			return true;
		}
		if (s.cannonStart != 0L) {
			fireCannon(p, s, now);
		}
		return false;
	}

	private static void tickCannon(ServerPlayer p, EraOneMk34State.P s, long now) {
		long held = now - s.cannonStart;
		IronManAbilityFx.hold(p, IronManAbilityFx.MK4_CANNON_CHARGE);
		ServerLevel level = EraOneMk34Access.level(p);
		Vec3 c = cannonMuzzle(p);
		if (held % 3 == 0) {
			// air drawn in toward the palms
			for (int i = 0; i < 4; i++) {
				double a = p.getRandom().nextDouble() * Math.PI * 2;
				Vec3 off = new Vec3(Math.cos(a), p.getRandom().nextDouble() - 0.5, Math.sin(a)).scale(1.2);
				Vec3 at = c.add(off);
				Vec3 v = off.scale(-0.12);
				level.sendParticles(wet(p) ? ParticleTypes.BUBBLE : ParticleTypes.CLOUD, at.x, at.y, at.z, 0, v.x, v.y, v.z, 1.0);
			}
		}
		if (held == CANNON_CHARGE_TICKS) {
			level.sendParticles(ParticleTypes.GUST_EMITTER_SMALL, c.x, c.y, c.z, 1, 0, 0, 0, 0);
			IronManSounds.play(p, IronManSounds.REPULSOR_READY, 0.7f, 0.7f);
		}
		if (held >= CANNON_MAX_HOLD_TICKS) {
			fireCannon(p, s, now);
		}
	}

	private static Vec3 cannonMuzzle(ServerPlayer p) {
		return p.getEyePosition().add(p.getLookAngle().scale(0.7)).add(0, -0.35, 0);
	}

	private static void fireCannon(ServerPlayer p, EraOneMk34State.P s, long now) {
		long held = now - s.cannonStart;
		s.cannonStart = 0L;
		float share = cannonShare(held);
		Vec3 from = cannonMuzzle(p);
		airShot(p, from, CANNON_RANGE, CANNON_WIDTH, true, CANNON_DAMAGE * share, CANNON_KNOCK * share, CANNON_LIFT, BEAM_CANNON);
		ServerLevel level = EraOneMk34Access.level(p);
		level.sendParticles(ParticleTypes.GUST_EMITTER_SMALL, from.x, from.y, from.z, 1, 0, 0, 0, 0);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK4_CANNON_BLAST, IronManAbilityFx.MK4_BLAST_TICKS);
		EraOneMk34Access.soundAt(level, from, SoundEvents.BREEZE_WIND_CHARGE_BURST, 1.3f, 0.6f + 0.2f * share);
		EraOneMk34Access.soundAt(level, from, SoundEvents.WIND_CHARGE_BURST, 1.0f, 0.75f);
		// the recoil
		EraOneMk34Access.launch(p, p.getDeltaMovement().add(p.getLookAngle().scale(-0.35 * share)));
	}

	/** Gametests: is the Pressure Cannon charging? */
	public static boolean cannonCharging(ServerPlayer p) {
		EraOneMk34State.P s = EraOneMk34State.peek(p);
		return s != null && s.cannonStart != 0L;
	}

	// ================================================================== passive: the Eel Field (round 2, user)

	/** The field's reach: {@link #EEL_FIELD_RADIUS}, {@link #EEL_FIELD_WATER_RADIUS} underwater. */
	public static double eelFieldRadius(boolean wet) {
		return wet ? EEL_FIELD_WATER_RADIUS : EEL_FIELD_RADIUS;
	}

	/** The shock per pulse: {@link #EEL_FIELD_DAMAGE}, {@link #EEL_FIELD_WATER_DAMAGE} underwater. */
	public static float eelFieldDamage(boolean wet) {
		return wet ? EEL_FIELD_WATER_DAMAGE : EEL_FIELD_DAMAGE;
	}

	/** How far {@code e}'s box is from {@code c} (0 when {@code c} is inside it). */
	private static double boxGap(LivingEntity e, Vec3 c) {
		AABB b = e.getBoundingBox();
		double dx = Math.max(0.0, Math.max(b.minX - c.x, c.x - b.maxX));
		double dy = Math.max(0.0, Math.max(b.minY - c.y, c.y - b.maxY));
		double dz = Math.max(0.0, Math.max(b.minZ - c.z, c.z - b.maxZ));
		return Math.sqrt(dx * dx + dy * dy + dz * dz);
	}

	/** What the field reaches now: everything harmable ({@code around}: never you, squadmates, pets, armour stands) near the chest. */
	public static List<LivingEntity> eelFieldTargets(ServerPlayer p) {
		boolean wet = wet(p);
		double r = eelFieldRadius(wet);
		Vec3 c = EraOneMk34Access.chest(p);
		List<LivingEntity> out = new ArrayList<>();
		for (LivingEntity e : EraOneMk34Access.around(p, c, r + 3.0)) {
			if (boxGap(e, c) <= r) {
				out.add(e);
			}
		}
		return out;
	}

	/**
	 * Every tick while the Mk IV is worn and working: each creature in the field takes {@link #eelFieldDamage} every
	 * {@link #EEL_FIELD_INTERVAL_TICKS} (its own clock, from when it first touched the field), a short stun on first touch, a
	 * blue-white arc from the suit to it and a crackle. No energy cost. A faint spark haze round the suit shows the field.
	 */
	private static void tickEelField(ServerPlayer p, EraOneMk34State.P s, long now) {
		ServerLevel level = EraOneMk34Access.level(p);
		boolean wet = wet(p);
		Vec3 c = EraOneMk34Access.chest(p);
		if (now % 4 == 0 && !com.projecthero.mod.ironman.gantry.StarkGantry.running(p)) { // (user) nothing sparkles while the gantry works
			double r = eelFieldRadius(wet) * 0.45;
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y - 0.2, c.z, wet ? 3 : 1, r, 0.6, r, 0.02);
		}
		List<LivingEntity> in = eelFieldTargets(p);
		if (in.isEmpty()) {
			if (!s.eelNext.isEmpty() && now % 20 == 0) {
				s.eelNext.values().removeIf(t -> t < now - EEL_FIELD_STUN_REARM_TICKS);
			}
			return;
		}
		float damage = eelFieldDamage(wet);
		int arcs = 0;
		boolean zapped = false;
		for (LivingEntity e : in) {
			Long next = s.eelNext.get(e.getId());
			if (next != null && next > now) {
				continue;
			}
			boolean fresh = next == null || next < now - EEL_FIELD_STUN_REARM_TICKS;
			s.eelNext.put(e.getId(), now + EEL_FIELD_INTERVAL_TICKS);
			if (!EraOneMk34Access.hit(p, e, damage)) {
				continue;
			}
			zapped = true;
			s.eelShocks++;
			if (fresh && e instanceof Mob m) {
				EraOneMk34Access.stun(m, EEL_FIELD_STUN_TICKS);
			}
			Vec3 ec = EraOneMk34Access.centre(e);
			if (arcs++ < EEL_FIELD_MAX_ARCS) {
				EraOneMk34Access.broadcastBeam(p, c, ec, BEAM_EEL);
			}
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, ec.x, ec.y, ec.z, 8, 0.25, 0.35, 0.25, 0.12);
			if (wet) {
				level.sendParticles(ParticleTypes.BUBBLE, ec.x, ec.y, ec.z, 6, 0.3, 0.3, 0.3, 0.05);
			}
		}
		if (zapped) {
			EraOneMk34Access.soundAt(level, c, IronManSounds.REPULSOR_ZAP, 0.45f, 1.7f + p.getRandom().nextFloat() * 0.2f);
			EraOneMk34Access.soundAt(level, c, SoundEvents.CANDLE_EXTINGUISH, 0.6f, 0.6f);
		}
	}

	/** Gametests: how many shocks the Eel Field has landed for this player. */
	public static int eelShocks(ServerPlayer p) {
		EraOneMk34State.P s = EraOneMk34State.peek(p);
		return s == null ? 0 : s.eelShocks;
	}

	/** Gametests only: switch the Eel Field off / on for this player (close-range move tests count only the move). */
	public static void eelFieldForTests(ServerPlayer p, boolean on) {
		EraOneMk34State.of(p).eelOff = !on;
	}

	// ================================================================== G: Underwater Missile (round 2, user)

	/**
	 * A torpedo from the palm along the aim ({@link com.projecthero.mod.ironman.entity.HydroTorpedoEntity}): a straight fast run in
	 * water, a slower falling lob in the air; on impact {@code damage} to what it strikes, {@link #MISSILE_SPLASH_DAMAGE} within
	 * {@link #MISSILE_SPLASH_RADIUS}, and a block-breaking blast of {@link #MISSILE_BLOCK_POWER}.
	 */
	private static boolean underwaterMissile(ServerPlayer p, float damage) {
		ServerLevel level = EraOneMk34Access.level(p);
		Vec3 from = EraOneMk34Access.palm(p);
		Vec3 dir = IronManTargeting.aim(p, from, p.getLookAngle(), 64.0).normalize();
		com.projecthero.mod.ironman.entity.HydroTorpedoEntity t = com.projecthero.mod.ironman.entity.HydroTorpedoEntity.fire(p, from, dir,
				damage, MISSILE_SPLASH_DAMAGE, MISSILE_SPLASH_RADIUS, MISSILE_BLOCK_POWER);
		level.addFreshEntity(t);
		boolean wet = wet(p) || wetAt(level, from);
		Vec3 back = from.subtract(dir.scale(0.5));
		level.sendParticles(wet ? ParticleTypes.BUBBLE_COLUMN_UP : ParticleTypes.CLOUD, back.x, back.y, back.z, wet ? 20 : 8, 0.15, 0.15, 0.15, 0.08);
		level.sendParticles(wet ? ParticleTypes.BUBBLE : ParticleTypes.SMOKE, from.x, from.y, from.z, 10, 0.08, 0.08, 0.08, 0.05);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK4_MISSILE, IronManAbilityFx.MK4_MISSILE_TICKS);
		if (wet) {
			EraOneMk34Access.soundAt(level, from, SoundEvents.TRIDENT_RIPTIDE_1, 1.0f, 0.7f);
		} else {
			EraOneMk34Access.soundAt(level, from, SoundEvents.FIREWORK_ROCKET_LAUNCH, 1.0f, 0.7f);
		}
		IronManSounds.move(p, IronManSounds.ROCKET_LAUNCH, 0.9f, wet ? 0.7f : 0.9f);
		return true;
	}

	// ================================================================== Shift+G: Whirlpool (round 2, my design)

	/** The Whirlpool's radius: {@link #WHIRLPOOL_RADIUS}, {@link #WHIRLPOOL_WATER_RADIUS} when it opens in water. */
	public static double whirlpoolRadius(boolean wet) {
		return wet ? WHIRLPOOL_WATER_RADIUS : WHIRLPOOL_RADIUS;
	}

	/** Where the vortex opens: the first creature / block on the aim within {@link #WHIRLPOOL_RANGE}; in the air, on the ground. */
	static Vec3 whirlpoolCentre(ServerPlayer p) {
		Vec3 eye = p.getEyePosition();
		Vec3 dir = IronManTargeting.aim(p, eye, p.getLookAngle(), WHIRLPOOL_RANGE).normalize();
		Vec3 far = eye.add(dir.scale(WHIRLPOOL_RANGE));
		BlockHitResult bh = p.level().clip(new ClipContext(eye, far, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		Vec3 stop = bh.getType() == HitResult.Type.MISS ? far : bh.getLocation();
		EntityHitResult eh = net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(p.level(), p, eye, stop,
				new AABB(eye, stop).inflate(1.0), e -> e instanceof LivingEntity le && e != p && le.isAlive() && HeroTargets.canHarm(p, e), 0.3f);
		Vec3 at;
		if (eh != null && eh.getEntity() instanceof LivingEntity t) {
			at = t.position().add(0, 0.2, 0);
		} else if (bh.getType() == HitResult.Type.BLOCK) {
			at = bh.getLocation().add(Vec3.atLowerCornerOf(bh.getDirection().getNormal()).scale(0.5));
		} else {
			at = far;
		}
		if (!wetAt(EraOneMk34Access.level(p), at)) {
			at = EraOneMk34Access.groundAt(p, at).add(0, 0.1, 0); // in the air it spins up off the ground (a water spout)
		}
		return at;
	}

	private static boolean whirlpool(ServerPlayer p) {
		EraOneMk34State.P s = EraOneMk34State.of(p);
		ServerLevel level = EraOneMk34Access.level(p);
		Vec3 c = whirlpoolCentre(p);
		s.whirlCentre = c;
		s.whirlStart = level.getGameTime();
		s.whirlWet = wetAt(level, c) || wetAt(level, c.add(0, 0.6, 0));
		Vec3 hand = EraOneMk34Access.palm(p);
		EraOneMk34Access.line(level, hand, c, s.whirlWet ? ParticleTypes.BUBBLE : ParticleTypes.SPLASH, 2.0);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK4_WHIRLPOOL, IronManAbilityFx.MK4_WHIRLPOOL_TICKS);
		EraOneMk34Access.soundAt(level, c, SoundEvents.BUBBLE_COLUMN_WHIRLPOOL_INSIDE, 1.4f, 0.7f);
		EraOneMk34Access.soundAt(level, hand, SoundEvents.TRIDENT_RIPTIDE_2, 0.8f, 1.1f);
		return true;
	}

	/**
	 * The running vortex: everything harmable within the radius is dragged toward the centre and swung round it (a lift in the
	 * middle; bosses at {@link #WHIRLPOOL_BOSS_FACTOR}), {@link #WHIRLPOOL_DAMAGE} every {@link #WHIRLPOOL_HIT_INTERVAL_TICKS}.
	 */
	private static void tickWhirlpool(ServerPlayer p, EraOneMk34State.P s, long now) {
		long age = now - s.whirlStart;
		if (age >= WHIRLPOOL_TICKS) {
			s.whirlCentre = null;
			return;
		}
		ServerLevel level = EraOneMk34Access.level(p);
		Vec3 c = s.whirlCentre;
		double r = whirlpoolRadius(s.whirlWet);
		double pull = s.whirlWet ? WHIRLPOOL_WATER_PULL : WHIRLPOOL_PULL;
		boolean hitTick = age % WHIRLPOOL_HIT_INTERVAL_TICKS == 0;
		for (LivingEntity e : EraOneMk34Access.around(p, c.add(0, 1.0, 0), r + 1.0)) {
			Vec3 to = c.subtract(e.position());
			Vec3 flat = new Vec3(to.x, 0, to.z);
			double d = flat.length();
			if (d > r || Math.abs(to.y) > r) {
				continue;
			}
			if (hitTick) {
				EraOneMk34Access.hit(p, e, WHIRLPOOL_DAMAGE); // first: the hit's own knockback must not undo the drag set below
			}
			double factor = com.projecthero.mod.kryptonian.KryptonianCombat.isBoss(e) ? WHIRLPOOL_BOSS_FACTOR : 1.0;
			Vec3 in = d < 1.0e-3 ? Vec3.ZERO : flat.scale(1.0 / d);
			Vec3 spin = new Vec3(-in.z, 0, in.x); // counter-clockwise seen from above
			double inward = d > 0.8 ? Math.min(pull, d * 0.25) : 0.0;
			double lift = d < 1.6 ? WHIRLPOOL_LIFT * 2.0 : WHIRLPOOL_LIFT * 0.4;
			Vec3 v = in.scale(inward).add(spin.scale(WHIRLPOOL_SPIN * Math.min(1.0, d / 1.5))).add(0, lift + (s.whirlWet ? to.y * 0.08 : 0.0), 0);
			e.setDeltaMovement(e.getDeltaMovement().scale(0.35).add(v.scale(factor)));
			e.hurtMarked = true;
			e.hasImpulse = true;
			e.resetFallDistance();
			if (e instanceof Mob m && factor >= 1.0) {
				m.getNavigation().stop();
			}
		}
		// the look: a spiral of bubbles (spray and cloud in the air) climbing round the centre, a ring at its foot
		ParticleOptions swirl = s.whirlWet ? ParticleTypes.BUBBLE : ParticleTypes.SPLASH;
		double spinA = age * 0.45;
		for (int i = 0; i < 10; i++) {
			double h = (i / 10.0) * (s.whirlWet ? r : 3.5);
			double rr = (0.4 + (i / 10.0) * (r - 0.4)) * (s.whirlWet ? 1.0 : 0.6);
			double a = spinA + i * 0.9;
			Vec3 pt = c.add(Math.cos(a) * rr, h, Math.sin(a) * rr);
			Vec3 tan = new Vec3(-Math.sin(a), 0.15, Math.cos(a)).scale(0.25);
			level.sendParticles(swirl, pt.x, pt.y, pt.z, 0, tan.x, tan.y, tan.z, 1.0);
			if (!s.whirlWet && i % 3 == 0) {
				level.sendParticles(ParticleTypes.CLOUD, pt.x, pt.y, pt.z, 0, tan.x, tan.y, tan.z, 0.6);
			}
		}
		if (age % 3 == 0) {
			EraOneMk34Access.ring(level, c.add(0, 0.15, 0), r * (0.55 + 0.45 * ((age / 3) % 4) / 3.0), s.whirlWet ? ParticleTypes.BUBBLE : ParticleTypes.SPLASH,
					24 + (int) (r * 3));
		}
		if (s.whirlWet && age % 2 == 0) {
			level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, c.x, c.y + 0.3, c.z, 6, 0.4, 0.2, 0.4, 0.15);
		}
		if (age % 15 == 0) {
			EraOneMk34Access.soundAt(level, c, SoundEvents.BUBBLE_COLUMN_WHIRLPOOL_AMBIENT, 1.2f, 0.8f);
		}
	}

	/** Gametests: is a Whirlpool running, and where. */
	public static Vec3 whirlpoolAt(ServerPlayer p) {
		EraOneMk34State.P s = EraOneMk34State.peek(p);
		return s == null ? null : s.whirlCentre;
	}

	// ================================================================== Z: Harpoon (round 2, user)

	/** Harpoon phases ({@link #harpoonPhase}). */
	public static final int HARPOON_NONE = 0;
	public static final int HARPOON_REEL_MOB = 1;
	public static final int HARPOON_REEL_TO_HEAVY = 2;
	public static final int HARPOON_REEL_TO_BLOCK = 3;
	public static final int HARPOON_FLYING = 4;
	public static final int HARPOON_STUCK_MOB = 5;
	public static final int HARPOON_STUCK_BLOCK = 6;

	/** Too heavy to reel in (a boss, or wider / taller than the harpoon can drag): the wearer goes to it instead. */
	public static boolean heavy(LivingEntity e) {
		return com.projecthero.mod.kryptonian.KryptonianCombat.isBoss(e) || e.getBbWidth() > HARPOON_HEAVY_WIDTH
				|| e.getBbHeight() > HARPOON_HEAVY_HEIGHT;
	}

	/**
	 * Z (user: "make it so that the player can shoot the harpoon even if its not targeted on something, dont make the player reel
	 * in things instantly, make it so that the player can press Z again after the harpoon attaches to something and this chooses to
	 * reel in the creature or not"): no harpoon out -- fire one along the aim (true: the router pays its energy); stuck in
	 * something -- reel it in; still flying -- pull it back. The cooldown runs from when it is back (its own, the kit row has none).
	 */
	private static boolean harpoonKey(ServerPlayer p, IronManSuit suit) {
		EraOneMk34State.P s = EraOneMk34State.of(p);
		switch (s.harpoonPhase) {
			case HARPOON_STUCK_MOB, HARPOON_STUCK_BLOCK -> {
				startReel(p, s);
				return false;
			}
			case HARPOON_FLYING -> {
				releaseHarpoon(p, s);
				return false;
			}
			case HARPOON_NONE -> {
			}
			default -> {
				return false; // reeling
			}
		}
		if (!cooledDown(p, HARPOON_ID) || !IronManEraOne.canPayAmount(p, suit, HARPOON_ENERGY)) {
			return false;
		}
		Vec3 hand = EraOneMk34Access.palm(p);
		Vec3 eye = p.getEyePosition();
		Vec3 dir = IronManTargeting.aim(p, eye, p.getLookAngle(), HARPOON_RANGE).normalize();
		s.harpoonPhase = HARPOON_FLYING;
		s.harpoonHead = eye.add(dir.scale(0.4));
		s.harpoonDir = dir;
		s.harpoonFlown = 0.0;
		s.harpoonTarget = -1;
		s.harpoonStart = p.level().getGameTime();
		syncHarpoon(p, s);
		ServerLevel level = EraOneMk34Access.level(p);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK4_HARPOON, IronManAbilityFx.MK4_HARPOON_TICKS);
		EraOneMk34Access.soundAt(level, hand, SoundEvents.CROSSBOW_SHOOT, 1.0f, 0.7f);
		EraOneMk34Access.soundAt(level, hand, SoundEvents.TRIDENT_THROW, 0.9f, 0.8f);
		flyHarpoon(p, s); // the first stretch goes out right away (point-blank shots land this tick)
		return true;
	}

	/** One tick of flight: {@link #HARPOON_SPEED} along the line; it sticks into the first creature / block, or runs out of cable. */
	private static void flyHarpoon(ServerPlayer p, EraOneMk34State.P s) {
		ServerLevel level = EraOneMk34Access.level(p);
		double step = Math.min(HARPOON_SPEED, HARPOON_RANGE - s.harpoonFlown);
		Vec3 from = s.harpoonHead;
		Vec3 to = from.add(s.harpoonDir.scale(step));
		BlockHitResult bh = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		Vec3 stop = bh.getType() == HitResult.Type.MISS ? to : bh.getLocation();
		LivingEntity best = null;
		double bestSq = Double.MAX_VALUE;
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(from, stop).inflate(1.0 + HARPOON_HIT_MARGIN),
				e -> e != p && e.isAlive() && HeroTargets.canHarm(p, e))) {
			AABB box = e.getBoundingBox().inflate(HARPOON_HIT_MARGIN);
			if (box.contains(from) || box.clip(from, stop).isPresent()) {
				double d = e.distanceToSqr(from);
				if (d < bestSq) {
					bestSq = d;
					best = e;
				}
			}
		}
		Vec3 hand = EraOneMk34Access.palm(p);
		if (best != null) {
			EraOneMk34Access.hit(com.projecthero.mod.ironman.PartDamage.arms(p), best, HARPOON_DAMAGE);
			s.harpoonPhase = HARPOON_STUCK_MOB;
			s.harpoonTarget = best.getId();
			s.harpoonPoint = EraOneMk34Access.centre(best);
			s.harpoonStart = level.getGameTime();
			level.sendParticles(ParticleTypes.CRIT, s.harpoonPoint.x, s.harpoonPoint.y, s.harpoonPoint.z, 12, 0.2, 0.2, 0.2, 0.2);
			EraOneMk34Access.soundAt(level, s.harpoonPoint, SoundEvents.TRIDENT_HIT, 1.0f, 0.9f);
			attachedNote(p);
			syncHarpoon(p, s);
		} else if (bh.getType() == HitResult.Type.BLOCK) {
			s.harpoonPhase = HARPOON_STUCK_BLOCK;
			s.harpoonPoint = bh.getLocation();
			s.harpoonStart = level.getGameTime();
			level.sendParticles(ParticleTypes.CRIT, s.harpoonPoint.x, s.harpoonPoint.y, s.harpoonPoint.z, 8, 0.15, 0.15, 0.15, 0.15);
			EraOneMk34Access.soundAt(level, s.harpoonPoint, SoundEvents.TRIDENT_HIT_GROUND, 1.0f, 1.0f);
			attachedNote(p);
			syncHarpoon(p, s);
		} else {
			s.harpoonHead = to;
			s.harpoonFlown += step;
			if (wet(p) || wetAt(level, to)) {
				level.sendParticles(ParticleTypes.BUBBLE, to.x, to.y, to.z, 3, 0.05, 0.05, 0.05, 0.02);
			}
			if (s.harpoonFlown >= HARPOON_RANGE - 1.0e-3) {
				// a miss: the cable runs out and it winds back
				EraOneMk34Access.broadcastBeam(p, hand, to, BEAM_HARPOON);
				releaseHarpoon(p, s);
				return;
			}
		}
		EraOneMk34Access.broadcastBeam(p, hand, s.harpoonPhase == HARPOON_FLYING ? s.harpoonHead : s.harpoonPoint, BEAM_HARPOON);
	}

	private static void attachedNote(ServerPlayer p) {
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.e1mk4.harpoon_attached").withStyle(ChatFormatting.AQUA), true);
	}

	/** Z again while stuck in something: reel -- a light creature to you, you to a heavy one or the block. */
	private static void startReel(ServerPlayer p, EraOneMk34State.P s) {
		ServerLevel level = EraOneMk34Access.level(p);
		if (s.harpoonPhase == HARPOON_STUCK_MOB) {
			Entity t = level.getEntity(s.harpoonTarget);
			if (!(t instanceof LivingEntity le) || !le.isAlive()) {
				releaseHarpoon(p, s);
				return;
			}
			s.harpoonPhase = heavy(le) ? HARPOON_REEL_TO_HEAVY : HARPOON_REEL_MOB;
		} else {
			s.harpoonPhase = HARPOON_REEL_TO_BLOCK;
		}
		s.harpoonStart = level.getGameTime();
		if (s.harpoonPhase != HARPOON_REEL_MOB) {
			fallSafe(p, s);
		}
		syncHarpoon(p, s);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK4_HARPOON_REEL, 8);
		IronManSounds.play(p, SoundEvents.CROSSBOW_LOADING_END.value(), 0.9f, 0.7f);
	}

	/** The harpoon is back (a miss, a release, a reel done): off, and the cooldown starts. */
	private static void releaseHarpoon(ServerPlayer p, EraOneMk34State.P s) {
		boolean was = s.harpoonPhase != HARPOON_NONE;
		s.harpoonPhase = HARPOON_NONE;
		s.harpoonTarget = -1;
		syncHarpoon(p, s);
		if (was) {
			cooldown(p, HARPOON_ID, HARPOON_COOLDOWN_TICKS);
			IronManSounds.play(p, SoundEvents.CHAIN_PLACE, 0.8f, 1.2f);
		}
	}

	/** The synced harpoon state for the HUD: 1 flying, 2 stuck, 3 reeling; absent = none. */
	private static void syncHarpoon(ServerPlayer p, EraOneMk34State.P s) {
		Long want = switch (s.harpoonPhase) {
			case HARPOON_FLYING -> 1L;
			case HARPOON_STUCK_MOB, HARPOON_STUCK_BLOCK -> 2L;
			case HARPOON_NONE -> null;
			default -> 3L;
		};
		syncKey(p, HARPOON_STATE_KEY, want);
	}

	/** HUD (either side): 1 flying, 2 stuck in something (Z reels it in), 3 reeling, 0 none. */
	public static int harpoonSynced(TonyStarkState state) {
		if (state == null) {
			return 0;
		}
		Long v = state.abilityReadyAt.get(SUIT + "/" + HARPOON_STATE_KEY);
		return v == null ? 0 : v.intValue();
	}

	private static void tickHarpoon(ServerPlayer p, EraOneMk34State.P s, long now) {
		ServerLevel level = EraOneMk34Access.level(p);
		if (s.harpoonPhase == HARPOON_FLYING) {
			flyHarpoon(p, s);
			return;
		}
		boolean onMob = s.harpoonPhase == HARPOON_STUCK_MOB || s.harpoonPhase == HARPOON_REEL_MOB || s.harpoonPhase == HARPOON_REEL_TO_HEAVY;
		Entity t = onMob ? level.getEntity(s.harpoonTarget) : null;
		if (onMob && (t == null || !t.isAlive() || t.isRemoved())) {
			releaseHarpoon(p, s);
			return;
		}
		Vec3 to = onMob ? EraOneMk34Access.centre((LivingEntity) t) : s.harpoonPoint;
		if (onMob) {
			s.harpoonPoint = to;
		}
		Vec3 hand = EraOneMk34Access.palm(p);
		if (s.harpoonPhase == HARPOON_STUCK_MOB || s.harpoonPhase == HARPOON_STUCK_BLOCK) {
			// stuck in, waiting for Z: the cable just hangs there
			if (now - s.harpoonStart > HARPOON_ATTACH_TICKS || to.distanceTo(p.getEyePosition()) > HARPOON_SNAP_RANGE) {
				releaseHarpoon(p, s);
				return;
			}
			if (now % 2 == 0) {
				EraOneMk34Access.broadcastBeam(p, hand, to, BEAM_HARPOON);
			}
			if (now % 20 == 0) {
				attachedNote(p);
			}
			return;
		}
		boolean done = now - s.harpoonStart > HARPOON_MAX_TICKS;
		if (s.harpoonPhase == HARPOON_REEL_MOB) {
			// reel the mob in to just in front of you
			Vec3 front = p.position().add(EraOneMk1Moves.flatLook(p).scale(1.4)).add(0, 0.2, 0);
			Vec3 d = front.subtract(t.position());
			if (d.length() <= HARPOON_STOP_DISTANCE) {
				done = true;
			} else {
				t.setDeltaMovement(d.normalize().scale(Math.min(HARPOON_PULL_MOB_SPEED, d.length() * 0.5)).add(0, 0.08, 0));
				t.hurtMarked = true;
				t.hasImpulse = true;
				t.resetFallDistance();
				if (t instanceof Mob m) {
					m.getNavigation().stop();
				}
			}
		} else {
			Vec3 d = to.subtract(p.position().add(0, 0.9, 0));
			if (d.length() <= HARPOON_STOP_DISTANCE) {
				done = true;
				EraOneMk34Access.launch(p, p.getDeltaMovement().scale(0.2));
			} else {
				EraOneMk34Access.launch(p, d.normalize().scale(Math.min(HARPOON_PULL_SELF_SPEED, d.length() * 0.5)).add(0, 0.05, 0));
			}
			p.resetFallDistance();
		}
		if (now % 2 == 0) {
			EraOneMk34Access.broadcastBeam(p, hand, to, BEAM_HARPOON);
		}
		IronManAbilityFx.hold(p, IronManAbilityFx.MK4_HARPOON_REEL);
		if (now % 6 == 0) {
			IronManSounds.play(p, SoundEvents.FISHING_BOBBER_RETRIEVE, 0.6f, 0.8f);
		}
		if (done) {
			releaseHarpoon(p, s);
		}
	}

	/** Gametests: {@link #HARPOON_NONE} .. {@link #HARPOON_STUCK_BLOCK}. */
	public static int harpoonPhase(ServerPlayer p) {
		EraOneMk34State.P s = EraOneMk34State.peek(p);
		return s == null ? 0 : s.harpoonPhase;
	}

	/** Gametests: how far the flying harpoon has gone. */
	public static double harpoonFlown(ServerPlayer p) {
		EraOneMk34State.P s = EraOneMk34State.peek(p);
		return s == null ? 0.0 : s.harpoonFlown;
	}

	/** Put (value) or remove (null) a synced {@code mark_4/<key>} entry (only when it changes). */
	private static void syncKey(ServerPlayer p, String key, Long want) {
		String k = SUIT + "/" + key;
		TonyStarkState st = TonyStark.state(p);
		if (java.util.Objects.equals(st.abilityReadyAt.get(k), want)) {
			return;
		}
		TonyStarkState c = st.copy();
		if (want == null) {
			c.abilityReadyAt.remove(k);
		} else {
			c.abilityReadyAt.put(k, want);
		}
		p.setAttached(ModAttachments.TONY_STARK_STATE, c);
	}

	// ================================================================== the Hydro Boost (round 2, user)

	/**
	 * The client asked for the boost (two sprint-key presses while sprint-flying underwater): on if the full Mk IV is flying,
	 * sprinting and in water. It stays on with no time limit and ends when the sprint flight does ({@link #tickBoost}).
	 */
	public static void requestWaterBoost(ServerPlayer p) {
		if (!wearing(p) || !TonyStark.hasPower(p) || !com.projecthero.mod.ironman.IronManFlight.isFlying(p) || !p.isSprinting() || !wet(p)
				|| com.projecthero.mod.ironman.IronManEnergy.brownedOut(p, SUIT) || com.projecthero.mod.ironman.IronManIntegrity.disabled(p, SUIT)) {
			return;
		}
		if (waterBoostOn(TonyStark.state(p))) {
			return;
		}
		syncKey(p, WATER_BOOST_KEY, Long.MAX_VALUE);
		ServerLevel level = EraOneMk34Access.level(p);
		Vec3 back = p.position().add(0, 0.9, 0).subtract(p.getLookAngle().scale(0.8));
		level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, back.x, back.y, back.z, 40, 0.5, 0.5, 0.5, 0.3);
		EraOneMk34Access.ring(level, back, 1.4, ParticleTypes.BUBBLE, 28);
		EraOneMk34Access.soundAt(level, p.position(), SoundEvents.TRIDENT_RIPTIDE_3, 1.0f, 1.2f);
		IronManSounds.play(p, IronManSounds.SUPERSONIC, 0.7f, 0.8f);
	}

	/** The boost ends when the sprint flight underwater does (sprint let go, landed, flight off, out of the water, suit down). */
	private static void tickBoost(ServerPlayer p, boolean active) {
		if (!waterBoostOn(TonyStark.state(p))) {
			return;
		}
		if (!active || !com.projecthero.mod.ironman.IronManFlight.isFlying(p) || !p.isSprinting() || !wet(p)) {
			syncKey(p, WATER_BOOST_KEY, null);
			IronManSounds.play(p, IronManSounds.POWER_FAIL, 0.3f, 1.6f);
		}
	}

	/** Gametests / either side: is the boost flag on for this player? */
	public static boolean waterBoostOn(ServerPlayer p) {
		return waterBoostOn(TonyStark.state(p));
	}

	// ================================================================== Shift+Z: Abyssal Crush (ULTIMATE)

	/** Underwater / in rain the crush reaches {@link #CRUSH_WET_RADIUS}. */
	public static double crushRadius(boolean soaked) {
		return soaked ? CRUSH_WET_RADIUS : CRUSH_RADIUS;
	}

	/** The crush's damage at {@code distance} from you: {@link #CRUSH_DAMAGE} out to 2, falling off to {@link #CRUSH_EDGE_DAMAGE}. */
	public static float crushDamage(double distance, double radius) {
		if (distance <= CRUSH_FULL_RADIUS) {
			return CRUSH_DAMAGE;
		}
		double k = Math.min(1.0, (distance - CRUSH_FULL_RADIUS) / Math.max(0.1, radius - CRUSH_FULL_RADIUS));
		return (float) (CRUSH_DAMAGE + (CRUSH_EDGE_DAMAGE - CRUSH_DAMAGE) * k);
	}

	private static boolean abyssalCrush(ServerPlayer p) {
		EraOneMk34State.P s = EraOneMk34State.of(p);
		if (s.crushStart != 0L) {
			return false;
		}
		s.crushStart = p.level().getGameTime();
		s.crushSoaked = soaked(p);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK4_CRUSH_CHARGE, 8);
		IronManSounds.play(p, SoundEvents.CONDUIT_ACTIVATE, 1.0f, 0.6f);
		EraOneMk34Access.soundAt(EraOneMk34Access.level(p), p.position(), SoundEvents.BUBBLE_COLUMN_WHIRLPOOL_INSIDE, 1.2f, 0.5f);
		return true;
	}

	private static void tickCrush(ServerPlayer p, EraOneMk34State.P s, long now) {
		long age = now - s.crushStart;
		ServerLevel level = EraOneMk34Access.level(p);
		Vec3 c = p.position().add(0, 1.0, 0);
		double r = crushRadius(s.crushSoaked);
		if (age < CRUSH_CHARGE_TICKS) {
			IronManAbilityFx.hold(p, IronManAbilityFx.MK4_CRUSH_CHARGE);
			// water gathering in toward the reactor
			double rr = r * (1.0 - age / (double) CRUSH_CHARGE_TICKS);
			if (age % 2 == 0) {
				EraOneMk34Access.ring(level, c, Math.max(0.6, rr), s.crushSoaked ? ParticleTypes.BUBBLE : ParticleTypes.SPLASH, 28);
				EraOneMk34Access.ring(level, p.position().add(0, 0.1, 0), Math.max(0.6, rr * 0.8), WATER, 20);
			}
			if (s.crushSoaked) {
				for (LivingEntity e : EraOneMk34Access.around(p, c, r)) {
					if (com.projecthero.mod.kryptonian.KryptonianCombat.isBoss(e)) {
						continue;
					}
					Vec3 d = p.position().subtract(e.position());
					if (d.length() > CRUSH_FULL_RADIUS) {
						e.setDeltaMovement(d.normalize().scale(Math.min(CRUSH_DRAG_SPEED, d.length() * 0.15)).add(0, 0.02, 0));
						e.hurtMarked = true;
						e.hasImpulse = true;
					}
				}
			}
			if (age % 5 == 0) {
				EraOneMk34Access.soundAt(level, c, SoundEvents.BUBBLE_COLUMN_WHIRLPOOL_AMBIENT, 0.9f, 0.5f + age / 40f);
			}
			return;
		}
		s.crushStart = 0L;
		for (LivingEntity e : EraOneMk34Access.around(p, c, r)) {
			double d = Math.sqrt(e.distanceToSqr(p.getX(), p.getY(), p.getZ()));
			if (d > r) {
				continue;
			}
			EraOneMk34Access.hit(p, e, crushDamage(d, r));
			e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, CRUSH_SLOW_TICKS, CRUSH_SLOW_AMPLIFIER, false, true, true));
			EraOneMk34Access.shove(e, p.position(), 0.6, 0.25);
		}
		for (int i = 1; i <= 4; i++) {
			EraOneMk34Access.ring(level, p.position().add(0, 0.2, 0), r * i / 4.0, i % 2 == 0 ? WATER : ParticleTypes.SPLASH, 24 + i * 12);
		}
		level.sendParticles(s.crushSoaked ? ParticleTypes.BUBBLE_COLUMN_UP : ParticleTypes.SPLASH, c.x, c.y, c.z, 140, r * 0.4, 1.4, r * 0.4,
				0.3);
		level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, c.x, c.y, c.z, 1, 0, 0, 0, 0);
		level.sendParticles(ParticleTypes.SONIC_BOOM, c.x, c.y, c.z, 1, 0, 0, 0, 0);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK4_CRUSH_SLAM, IronManAbilityFx.MK4_CRUSH_TICKS);
		EraOneMk34Access.soundAt(level, c, SoundEvents.WARDEN_SONIC_BOOM, 1.2f, 0.45f);
		EraOneMk34Access.soundAt(level, c, SoundEvents.GENERIC_EXPLODE, 1.0f, 0.5f);
		EraOneMk34Access.soundAt(level, c, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 1.4f, 0.6f);
	}

	/** Gametests: is the crush charging? */
	public static boolean crushCharging(ServerPlayer p) {
		EraOneMk34State.P s = EraOneMk34State.peek(p);
		return s != null && s.crushStart != 0L;
	}

	// ================================================================== X: Hydro Jets

	/** How far a Hydro Jets burst goes: {@link #JETS_WATER_BLOCKS} underwater, {@link #JETS_LAND_BLOCKS} on land. */
	public static double jetsBlocks(boolean wet) {
		return wet ? JETS_WATER_BLOCKS : JETS_LAND_BLOCKS;
	}

	private static boolean hydroJets(ServerPlayer p) {
		EraOneMk34State.P s = EraOneMk34State.of(p);
		boolean wet = wet(p);
		Vec3 look = p.getLookAngle().normalize();
		ServerLevel level = EraOneMk34Access.level(p);
		if (wet) {
			// a long fast dash along the aim, by its own clock, stopped at a wall
			double len = Math.min(EraOneMk34Access.wallDistance(p, p.position().add(0, 0.4, 0), look, JETS_WATER_BLOCKS),
					EraOneMk34Access.wallDistance(p, p.position().add(0, 1.4, 0), look, JETS_WATER_BLOCKS));
			s.jetsDir = look;
			s.jetsLen = Math.max(0.0, len - 0.4);
			s.jetsTick = 0;
			s.jetting = s.jetsLen > 0.1;
			EraOneMk34Access.launch(p, look.scale(JETS_WATER_SPEED));
			level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, p.getX(), p.getY() + 0.8, p.getZ(), 40, 0.4, 0.4, 0.4, 0.2);
		} else {
			Vec3 dir = look;
			if (grounded(p) && dir.y < 0.0) {
				dir = new Vec3(dir.x, 0.0, dir.z);
			}
			if (dir.lengthSqr() < 1.0e-4) {
				dir = new Vec3(0, 1, 0);
			}
			EraOneMk34Access.launch(p, AbilityHelpers.ballisticLaunch(dir.normalize(), JETS_LAND_BLOCKS, grounded(p)));
			Vec3 back = p.position().subtract(look.scale(0.5));
			level.sendParticles(ParticleTypes.SPLASH, back.x, back.y + 0.4, back.z, 40, 0.3, 0.2, 0.3, 0.2);
			level.sendParticles(ParticleTypes.CLOUD, back.x, back.y + 0.4, back.z, 12, 0.3, 0.1, 0.3, 0.08);
		}
		fallSafe(p, s);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK4_HYDRO_JETS, IronManAbilityFx.MK4_JETS_TICKS);
		EraOneMk34Access.soundAt(level, p.position(), SoundEvents.TRIDENT_RIPTIDE_2, 0.9f, wet ? 0.8f : 1.2f);
		IronManSounds.play(p, IronManSounds.THRUSTER, 0.8f, wet ? 0.7f : 1.1f);
		return true;
	}

	private static boolean jetsTick(ServerPlayer p, EraOneMk34State.P s) {
		s.jetsTick++;
		double b = s.jetsTick * JETS_WATER_SPEED;
		ServerLevel level = EraOneMk34Access.level(p);
		level.sendParticles(ParticleTypes.BUBBLE, p.getX(), p.getY() + 0.8, p.getZ(), 8, 0.3, 0.3, 0.3, 0.05);
		p.resetFallDistance();
		if (b >= s.jetsLen - 1.0e-3 || s.jetsTick > 20 || !wet(p)) {
			EraOneMk34Access.launch(p, p.getDeltaMovement().scale(0.25));
			return false;
		}
		EraOneMk34Access.launch(p, s.jetsDir.scale(JETS_WATER_SPEED));
		return true;
	}

	/** Gametests: the length of the running underwater dash (0 = none). */
	public static double jetsLength(ServerPlayer p) {
		EraOneMk34State.P s = EraOneMk34State.peek(p);
		return s == null || !s.jetting ? 0.0 : s.jetsLen;
	}

	// ================================================================== Shift+X: Depth Dive

	private static boolean depthDive(ServerPlayer p) {
		EraOneMk34State.P s = EraOneMk34State.of(p);
		if (s.diveActive) {
			return false;
		}
		Vec3 dir = p.getLookAngle().normalize();
		s.diveActive = true;
		s.diveDir = dir;
		s.depthDiveStart = p.level().getGameTime();
		s.diveBreached = false;
		s.diveWasWet = wet(p);
		fallSafe(p, s);
		EraOneMk34Access.launch(p, dir.scale(DIVE_SPEED));
		ServerLevel level = EraOneMk34Access.level(p);
		level.sendParticles(s.diveWasWet ? ParticleTypes.BUBBLE_COLUMN_UP : ParticleTypes.CLOUD, p.getX(), p.getY() + 0.8, p.getZ(), 30, 0.3,
				0.3, 0.3, 0.15);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK4_DEPTH_DIVE, 8);
		EraOneMk34Access.soundAt(level, p.position(), SoundEvents.TRIDENT_RIPTIDE_3, 1.0f, 0.8f);
		IronManSounds.play(p, IronManSounds.FLIGHT_BURST, 0.9f, 0.8f);
		return true;
	}

	private static void tickDive(ServerPlayer p, EraOneMk34State.P s, long now) {
		long age = now - s.depthDiveStart;
		p.resetFallDistance();
		boolean wetNow = wet(p);
		ServerLevel level = EraOneMk34Access.level(p);
		if (!s.diveBreached && s.diveWasWet && !wetNow && s.diveDir.y > 0.2) {
			// out of the water going up: the breach launch -- ballistic from here, the slam comes on landing
			s.diveBreached = true;
			EraOneMk34Access.launch(p, new Vec3(s.diveDir.x * DIVE_SPEED * 0.5, DIVE_BREACH_VY, s.diveDir.z * DIVE_SPEED * 0.5));
			level.sendParticles(ParticleTypes.SPLASH, p.getX(), p.getY(), p.getZ(), 80, 0.8, 0.3, 0.8, 0.4);
			EraOneMk34Access.soundAt(level, p.position(), SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 1.2f, 0.9f);
			fallSafe(p, s);
		}
		boolean hitSomething = age >= 2 && (grounded(p) || p.horizontalCollision || p.verticalCollision && s.diveDir.y < 0);
		if (hitSomething && (!s.diveBreached || age > 6)) {
			diveSlam(p, s);
			return;
		}
		if (age > (s.diveBreached ? DIVE_MAX_TICKS + 40 : DIVE_MAX_TICKS)) {
			s.diveActive = false;
			return;
		}
		if (!s.diveBreached) {
			EraOneMk34Access.launch(p, s.diveDir.scale(DIVE_SPEED));
		}
		IronManAbilityFx.hold(p, IronManAbilityFx.MK4_DEPTH_DIVE);
		level.sendParticles(wetNow ? ParticleTypes.BUBBLE : ParticleTypes.CLOUD, p.getX(), p.getY() + 0.9, p.getZ(), 4, 0.2, 0.3, 0.2, 0.02);
	}

	private static void diveSlam(ServerPlayer p, EraOneMk34State.P s) {
		s.diveActive = false;
		ServerLevel level = EraOneMk34Access.level(p);
		Vec3 c = p.position();
		for (LivingEntity e : EraOneMk34Access.around(p, c.add(0, 0.5, 0), DIVE_RADIUS)) {
			EraOneMk34Access.hit(p, e, DIVE_DAMAGE);
			EraOneMk34Access.shove(e, c, 1.1, 0.5);
		}
		p.resetFallDistance();
		EraOneMk34Access.launch(p, new Vec3(0, Math.max(0.0, p.getDeltaMovement().y * 0.1), 0));
		boolean wetHere = wet(p);
		EraOneMk34Access.groundRing(level, c, DIVE_RADIUS * 0.5, 16);
		EraOneMk34Access.groundRing(level, c, DIVE_RADIUS, 24);
		level.sendParticles(wetHere ? ParticleTypes.BUBBLE_COLUMN_UP : ParticleTypes.SPLASH, c.x, c.y + 0.3, c.z, 50, 1.4, 0.3, 1.4, 0.2);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK4_DIVE_SLAM, IronManAbilityFx.MK4_SLAM_TICKS);
		EraOneMk34Access.soundAt(level, c, SoundEvents.ANVIL_LAND, 0.8f, 0.6f);
		EraOneMk34Access.soundAt(level, c, SoundEvents.GENERIC_SPLASH, 1.2f, 0.7f);
	}

	/** Gametests: is a Depth Dive running? */
	public static boolean diving(ServerPlayer p) {
		EraOneMk34State.P s = EraOneMk34State.peek(p);
		return s != null && s.diveActive;
	}

	// ================================================================== V: Ink Screen

	/** The Ink Screen's radius: {@link #INK_RADIUS}, {@link #INK_WATER_RADIUS} underwater. */
	public static double inkRadius(boolean wet) {
		return wet ? INK_WATER_RADIUS : INK_RADIUS;
	}

	private static boolean inkScreen(ServerPlayer p) {
		boolean wet = wet(p);
		EraOneMk1Smoke.spawnInk(p, p.position(), inkRadius(wet), INK_TICKS, wet);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK4_INK, IronManAbilityFx.MK4_INK_TICKS);
		ServerLevel level = EraOneMk34Access.level(p);
		EraOneMk34Access.soundAt(level, p.position(), SoundEvents.SQUID_SQUIRT, 1.4f, 0.6f);
		EraOneMk34Access.soundAt(level, p.position(), SoundEvents.GLOW_SQUID_SQUIRT, 0.8f, 0.5f);
		return true;
	}

	// ================================================================== Shift+V: Tractor Beam (toggle, scroll distance)

	/** May the tractor beam take hold of {@code e}? Items, any living thing you may harm, and your squadmates. */
	public static boolean tractorable(ServerPlayer p, Entity e) {
		if (e == null || e == p || !e.isAlive() || e.isSpectator()) {
			return false;
		}
		if (e instanceof ItemEntity) {
			return true;
		}
		if (!(e instanceof LivingEntity) || e instanceof net.minecraft.world.entity.decoration.ArmorStand) {
			return false;
		}
		if (e instanceof Player other) {
			if (other.getAbilities().invulnerable) {
				return false;
			}
			// squadmates may be carried (a lift / a rescue) even though they can never be harmed
			if (p.getServer() != null && com.projecthero.mod.squad.SquadManager.get(p.getServer()).sameSquad(p.getUUID(), other.getUUID())) {
				return true;
			}
		}
		return HeroTargets.canHarm(p, e);
	}

	/** What the tractor beam would latch onto now: the first tractorable entity on the look within {@link #TRACTOR_RANGE}. */
	public static Entity tractorPick(ServerPlayer p) {
		Vec3 eye = p.getEyePosition();
		Vec3 look = p.getLookAngle().normalize();
		double len = EraOneMk34Access.wallDistance(p, eye, look, TRACTOR_RANGE);
		Vec3 end = eye.add(look.scale(len));
		EntityHitResult eh = net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(p.level(), p, eye, end,
				new AABB(eye, end).inflate(1.0), e -> tractorable(p, e), 0.4f);
		return eh == null ? null : eh.getEntity();
	}

	/** Is {@code moveId} a Tractor Beam (the Mk IV's Shift+V or, v0.17.7 user, the Mk III's V)? */
	public static boolean isTractor(String moveId) {
		return TRACTOR_ID.equals(moveId) || EraOneMk3Moves.TRACTOR_ID.equals(moveId) || ArmourySpec.W_TRACTOR.equals(moveId); // v0.17.7 (user): the unified kit's wheel Tractor Beam
	}

	/**
	 * Shift+V (Mk IV) / V (Mk III, v0.17.7 user: replaces its Magnetic Pull): latch onto what you aim at (refused with no cooldown
	 * if nothing), or let go if already holding something. The beam's cooldown / per-second energy are the {@code moveId}'s.
	 */
	static boolean tractorKey(ServerPlayer p, IronManSuit suit, String moveId) {
		EraOneMk34State.P s = EraOneMk34State.of(p);
		if (s.tractorTarget >= 0) {
			releaseTractor(p, s, true);
			return false;
		}
		if (!TonyStark.abilityReady(p, suit.id(), moveId)) {
			p.displayClientMessage(Component.translatable("message.projecthero.ironman.on_cooldown",
					String.format(Locale.ROOT, "%.1f", TonyStark.abilityCooldownRemaining(p, suit.id(), moveId) / 20.0f)), true);
			return false;
		}
		if (!IronManEraOne.canPayAmount(p, suit, 0f)) {
			return false;
		}
		s.tractorSuit = suit.id();
		s.tractorMove = moveId;
		Entity t = tractorPick(p);
		if (t == null) {
			p.displayClientMessage(Component.translatable("message.projecthero.ironman.e1mk4.tractor_nothing"), true);
			return false;
		}
		s.tractorTarget = t.getId();
		float d = (float) Math.max(TRACTOR_MIN_DISTANCE, Math.min(TRACTOR_MAX_DISTANCE, p.getEyePosition().distanceTo(t.position())));
		s.tractorDist = d;
		s.tractorWant = d;
		s.tractorLosLost = 0;
		syncTractor(p, s);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK4_TRACTOR, 8);
		IronManSounds.play(p, SoundEvents.BEACON_ACTIVATE, 0.8f, 1.6f);
		IronManSounds.play(p, IronManSounds.REPULSOR_CHARGE, 0.6f, 1.4f);
		return true;
	}

	/**
	 * v0.17.7 (user) the Mk VII Silver Centurion's Tractor Beam module: let go of what the shared beam holds, flinging it along the
	 * look at {@code throwSpeed} blocks a tick (0 = just drop it). Returns what was thrown, or null if it held nothing.
	 */
	public static Entity tractorThrow(ServerPlayer p, double throwSpeed) {
		EraOneMk34State.P s = EraOneMk34State.peek(p);
		if (s == null || s.tractorTarget < 0) {
			return null;
		}
		Entity t = p.level().getEntity(s.tractorTarget);
		releaseTractor(p, s, true);
		if (t != null && throwSpeed > 0.0) {
			Vec3 v = p.getLookAngle().normalize().scale(throwSpeed).add(0, 0.25, 0);
			double factor = t instanceof LivingEntity le && com.projecthero.mod.kryptonian.KryptonianCombat.isBoss(le) ? TRACTOR_BOSS_FACTOR : 1.0;
			t.setDeltaMovement(v.scale(factor));
			t.hurtMarked = true;
			t.hasImpulse = true;
			IronManSounds.play(p, SoundEvents.WIND_CHARGE_BURST.value(), 0.7f, 1.3f);
		}
		return t;
	}

	/** Is {@code p}'s shared tractor beam holding something? */
	public static boolean tractorHolding(ServerPlayer p) {
		EraOneMk34State.P s = EraOneMk34State.peek(p);
		return s != null && s.tractorTarget >= 0;
	}

	/** v0.17.7 (user): the Mk VII ticks the shared beam from its own tick ({@code active} = worn and working). */
	public static void tickTractorForSuit(ServerPlayer p, String suitId, boolean active) {
		EraOneMk34State.P s = EraOneMk34State.peek(p);
		if (s != null) {
			tickTractorFor(p, s, p.level().getGameTime(), suitId, active);
		}
	}

	/** v0.17.7 (user): the Mk VII's grab -- the shared {@link #tractorKey} (only ever latches here, never lets go). */
	public static boolean tractorGrab(ServerPlayer p, IronManSuit suit, String moveId) {
		return !tractorHolding(p) && tractorKey(p, suit, moveId);
	}

	/** The scroll wheel (C2S): the distance the tractor beam holds its target at, clamped to 2..30. */
	public static void setTractorDistance(ServerPlayer p, float distance) {
		EraOneMk34State.P s = EraOneMk34State.peek(p);
		if (s == null || s.tractorTarget < 0 || Float.isNaN(distance)) {
			return;
		}
		s.tractorWant = clampTractor(distance);
		syncTractor(p, s);
	}

	public static float clampTractor(float d) {
		return Math.max(TRACTOR_MIN_DISTANCE, Math.min(TRACTOR_MAX_DISTANCE, d));
	}

	private static void releaseTractor(ServerPlayer p, EraOneMk34State.P s, boolean sound) {
		ServerLevel level = EraOneMk34Access.level(p);
		Entity t = s.tractorTarget >= 0 ? level.getEntity(s.tractorTarget) : null;
		if (t instanceof ServerPlayer held) {
			EraOneMk34State.TRACTOR_FALL_GRACE.put(held.getUUID(), level.getGameTime() + TRACTOR_FALL_GRACE_TICKS);
			held.resetFallDistance();
		}
		if (t != null) {
			t.resetFallDistance();
		}
		s.tractorTarget = -1;
		syncTractor(p, s);
		TonyStark.triggerCooldown(p, s.tractorSuit != null ? s.tractorSuit : SUIT, s.tractorMove != null ? s.tractorMove : TRACTOR_ID,
				TRACTOR_COOLDOWN_TICKS);
		if (sound) {
			IronManSounds.play(p, SoundEvents.BEACON_DEACTIVATE, 0.7f, 1.6f);
		}
	}

	/** The synced hold distance (tenths of a block) while latched; absent when off (the HUD reads it). */
	private static void syncTractor(ServerPlayer p, EraOneMk34State.P s) {
		String key = SUIT + "/" + TRACTOR_DIST_KEY;
		TonyStarkState st = TonyStark.state(p);
		Long cur = st.abilityReadyAt.get(key);
		Long want = s.tractorTarget >= 0 ? (long) Math.round(s.tractorWant * 10f) : null;
		if (java.util.Objects.equals(cur, want)) {
			return;
		}
		TonyStarkState c = st.copy();
		if (want == null) {
			c.abilityReadyAt.remove(key);
		} else {
			c.abilityReadyAt.put(key, want);
		}
		p.setAttached(ModAttachments.TONY_STARK_STATE, c);
	}

	/** HUD (either side): the tractor beam's hold distance in blocks while latched, else -1. */
	public static float tractorSynced(TonyStarkState state) {
		if (state == null) {
			return -1f;
		}
		Long v = state.abilityReadyAt.get(SUIT + "/" + TRACTOR_DIST_KEY);
		return v == null ? -1f : v / 10f;
	}

	/**
	 * Per tick for a latched beam: {@code wornSuit} is the suit whose moves just ticked ({@code active} = it is worn and working).
	 * Only the suit that latched the beam drives (or, switched off / taken off, lets go of) it.
	 */
	static void tickTractorFor(ServerPlayer p, EraOneMk34State.P s, long now, String wornSuit, boolean active) {
		if (s.tractorTarget < 0 || !wornSuit.equals(s.tractorSuit != null ? s.tractorSuit : SUIT)) {
			return;
		}
		if (active) {
			tickTractor(p, s, now);
		} else {
			releaseTractor(p, s, false);
		}
	}

	/**
	 * v0.17.7 (user: "players caught by the tractor beam can struggle out, like Spider-Man's web struggle"): the struggle bar fills
	 * from mashing the strafe keys ({@code spider.SpiderStruggle}); full, the beam lets go of them with a burst and they are thrown
	 * clear. The wearer's cooldown runs from the release as usual.
	 */
	private static void tractorStruggledFree(ServerPlayer held) {
		ServerPlayer holder = EraOneMk34State.tractorHolder(held);
		if (holder == null) {
			return;
		}
		EraOneMk34State.P s = EraOneMk34State.peek(holder);
		if (s == null) {
			return;
		}
		releaseTractor(holder, s, true);
		ServerLevel level = EraOneMk34Access.level(holder);
		Vec3 c = held.position().add(0, held.getBbHeight() * 0.5, 0);
		Vec3 away = held.position().subtract(holder.position());
		away = new Vec3(away.x, 0, away.z);
		away = away.lengthSqr() < 1.0e-4 ? Vec3.ZERO : away.normalize();
		held.setDeltaMovement(held.getDeltaMovement().add(away.scale(TRACTOR_BREAK_FLING)).add(0, 0.25, 0));
		held.hurtMarked = true;
		level.sendParticles(ParticleTypes.END_ROD, c.x, c.y, c.z, 24, 0.4, 0.6, 0.4, 0.15);
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 20, 0.4, 0.6, 0.4, 0.3);
		EraOneMk34Access.soundAt(level, c, SoundEvents.CHAIN_BREAK, 1.2f, 0.8f);
		EraOneMk34Access.soundAt(level, c, SoundEvents.BEACON_DEACTIVATE, 0.8f, 1.8f);
		holder.displayClientMessage(Component.translatable("message.projecthero.ironman.tractor_broke_free", held.getDisplayName())
				.withStyle(ChatFormatting.RED), true);
	}

	private static void tickTractor(ServerPlayer p, EraOneMk34State.P s, long now) {
		ServerLevel level = EraOneMk34Access.level(p);
		Entity t = level.getEntity(s.tractorTarget);
		IronManSuit suit = s.tractorSuit != null ? IronManSuits.byId(s.tractorSuit) : mk4();
		if (t == null || !t.isAlive() || t.isRemoved() || t.level() != level || t.distanceTo(p) > TRACTOR_RANGE + 2.0
				|| t instanceof Player pl && (pl.isSpectator() || pl.getAbilities().invulnerable)) {
			releaseTractor(p, s, true);
			return;
		}
		if (!IronManEraOne.drainTick(p, suit, s.tractorMove != null ? s.tractorMove : TRACTOR_ID)) {
			releaseTractor(p, s, true);
			return;
		}
		if (t instanceof ServerPlayer caught && now % 5 == 0) {
			com.projecthero.mod.spider.SpiderStruggle.keepAlive(caught); // v0.17.7 (user): a held player can struggle out
		}
		Vec3 eye = p.getEyePosition();
		Vec3 tc = t.position().add(0, t.getBbHeight() * 0.5, 0);
		BlockHitResult sight = level.clip(new ClipContext(eye, tc, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		s.tractorLosLost = sight.getType() == HitResult.Type.MISS ? 0 : s.tractorLosLost + 1;
		if (s.tractorLosLost > TRACTOR_LOS_GRACE_TICKS) {
			releaseTractor(p, s, true);
			return;
		}
		Vec3 look = p.getLookAngle().normalize();
		com.projecthero.mod.beamclash.BeamClash.report(p, eye, look, s.tractorDist, TRACTOR_CLASH_POWER, TRACTOR_COLOUR);
		IronManAbilityFx.hold(p, IronManAbilityFx.MK4_TRACTOR);
		if (com.projecthero.mod.beamclash.BeamClash.locked(p)) {
			return; // locked in a clash: the clash draws the beam, nothing is moved
		}
		s.tractorDist += (s.tractorWant - s.tractorDist) * TRACTOR_SMOOTH;
		Vec3 hold = eye.add(look.scale(s.tractorDist)).subtract(0, t.getBbHeight() * 0.5, 0);
		Vec3 gap = hold.subtract(t.position());
		double factor = t instanceof LivingEntity le && com.projecthero.mod.kryptonian.KryptonianCombat.isBoss(le) ? TRACTOR_BOSS_FACTOR : 1.0;
		Vec3 v = gap.scale(TRACTOR_SPRING);
		if (v.length() > TRACTOR_MAX_SPEED) {
			v = v.normalize().scale(TRACTOR_MAX_SPEED);
		}
		t.setDeltaMovement(v.scale(factor));
		t.hurtMarked = true;
		t.hasImpulse = true;
		t.resetFallDistance();
		if (t instanceof Mob m) {
			m.getNavigation().stop();
		}
		if (t instanceof ServerPlayer held) {
			EraOneMk34State.TRACTOR_FALL_GRACE.put(held.getUUID(), now + TRACTOR_FALL_GRACE_TICKS);
		}
		Vec3 hand = EraOneMk34Access.palm(p);
		if (now % 2 == 0) {
			EraOneMk34Access.broadcastBeam(p, hand, tc, BEAM_TRACTOR);
		}
		if (now % 4 == 0) {
			level.sendParticles(wet(p) ? ParticleTypes.BUBBLE : ParticleTypes.END_ROD, tc.x, tc.y, tc.z, 3, 0.3, 0.3, 0.3, 0.01);
		}
		if (now % 10 == 0) {
			IronManSounds.play(p, SoundEvents.BEACON_AMBIENT, 0.5f, 1.9f);
			p.displayClientMessage(Component.translatable("message.projecthero.ironman.e1mk4.tractor_distance", Math.round(s.tractorWant))
					.withStyle(ChatFormatting.AQUA), true);
		}
	}

	/** Gametests: the entity the tractor beam holds, or null. */
	public static Entity tractorHeld(ServerPlayer p) {
		EraOneMk34State.P s = EraOneMk34State.peek(p);
		return s == null || s.tractorTarget < 0 ? null : p.level().getEntity(s.tractorTarget);
	}

	/** Gametests: the hold distance the scroll wheel asked for. */
	public static float tractorWanted(ServerPlayer p) {
		EraOneMk34State.P s = EraOneMk34State.peek(p);
		return s == null ? 0f : s.tractorWant;
	}

	/** Is this player held by (or just dropped from) a tractor beam -- no fall damage, no fly kick? */
	public static boolean tractorGrace(ServerPlayer p) {
		Long until = EraOneMk34State.TRACTOR_FALL_GRACE.get(p.getUUID());
		return until != null && until > p.level().getGameTime();
	}

	// ================================================================== C: Sonar Ping (tap) / Reactor Overload (hold 1 s)

	private static boolean sonarOrOverload(ServerPlayer p, IronManSuit suit, IronManComicKit.Move m, boolean pressed) {
		EraOneMk34State.P s = EraOneMk34State.of(p);
		long now = p.level().getGameTime();
		if (pressed) {
			s.m4cDownAt = now;
			s.m4cHeld = true;
			s.m4cDone = false;
			return false;
		}
		if (!s.m4cHeld) {
			return false;
		}
		s.m4cHeld = false;
		if (s.m4cDone) {
			return false;
		}
		if (now - s.m4cDownAt >= OVERLOAD_HOLD_TICKS) {
			tryOverload(p, suit);
		} else {
			trySonar(p);
		}
		return false;
	}

	private static void cHoldTick(ServerPlayer p, EraOneMk34State.P s, long now) {
		if (s.m4cDone) {
			return;
		}
		long held = now - s.m4cDownAt;
		if (held >= 4) {
			IronManAbilityFx.hold(p, IronManAbilityFx.MK4_OVERLOAD_CHARGE);
			if (held % 4 == 0) {
				Vec3 c = EraOneMk34Access.chest(p);
				EraOneMk34Access.level(p).sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 2 + (int) (held / 5), 0.15, 0.15, 0.15, 0.05);
			}
			if (held == 6) {
				IronManSounds.play(p, IronManSounds.REPULSOR_CHARGE, 0.6f, 0.8f);
			}
		}
		if (held >= OVERLOAD_HOLD_TICKS) {
			s.m4cDone = true;
			tryOverload(p, mk4());
		}
	}

	private static boolean trySonar(ServerPlayer p) {
		IronManSuit suit = mk4();
		if (!cooledDown(p, SONAR_ID) || !IronManEraOne.canPayAmount(p, suit, SONAR_ENERGY)) {
			return false;
		}
		sonarPing(p);
		cooldown(p, SONAR_ID, SONAR_COOLDOWN_TICKS);
		IronManEraOne.payAmount(p, suit, SONAR_ENERGY);
		return true;
	}

	private static boolean tryOverload(ServerPlayer p, IronManSuit suit) {
		if (!cooledDown(p, OVERLOAD_ID) || !IronManEraOne.canPayAmount(p, suit, OVERLOAD_ENERGY)) {
			return false;
		}
		// the Mk I's overload (it arms EraOneMk12State's x2, read by IronManComicState for every hit)
		EraOneMk1Moves.reactorOverload(p, suit, IronManComicKit.byId(SONAR_ID));
		cooldown(p, OVERLOAD_ID, OVERLOAD_COOLDOWN_TICKS);
		IronManEraOne.payAmount(p, suit, OVERLOAD_ENERGY);
		return true;
	}

	/** Gametests: C as a tap ({@code holdTicks} under 20) or a hold, released now. True when either move went off. */
	public static boolean cKeyForTests(ServerPlayer p, int holdTicks) {
		EraOneMk34State.P s = EraOneMk34State.of(p);
		s.m4cDownAt = p.level().getGameTime() - holdTicks;
		s.m4cHeld = false;
		s.m4cDone = false;
		return holdTicks >= OVERLOAD_HOLD_TICKS ? tryOverload(p, mk4()) : trySonar(p);
	}

	/** Gametests: is C held down right now? */
	public static boolean cHeld(ServerPlayer p) {
		EraOneMk34State.P s = EraOneMk34State.peek(p);
		return s != null && s.m4cHeld;
	}

	/**
	 * Every mob within {@link #SONAR_RADIUS} outlined through walls and water for 6 s (the wearer's own screen only), and the ores
	 * within {@link #SONAR_ORE_RADIUS} flagged with private particles, like a fish-finder.
	 */
	private static void sonarPing(ServerPlayer p) {
		List<LivingEntity> found = new ArrayList<>();
		for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(SONAR_RADIUS),
				e -> e != p && e.isAlive() && e.distanceToSqr(p) <= SONAR_RADIUS * SONAR_RADIUS && !(e instanceof Player))) {
			found.add(e);
		}
		EraOneMk34Access.privateMark(p, found, SONAR_MARK_TICKS);
		EraOneMk34State.P s = EraOneMk34State.of(p);
		s.lastPing = found.size();
		List<BlockPos> ores = oresNear(p);
		s.lastOres = ores.size();
		ServerLevel level = EraOneMk34Access.level(p);
		for (int pass = 0; pass < 4; pass++) {
			EraOneMk34Access.later(p, pass * 15, w -> {
				ServerLevel lv = EraOneMk34Access.level(w);
				for (BlockPos o : ores) {
					lv.sendParticles(w, ORE, true, o.getX() + 0.5, o.getY() + 0.5, o.getZ() + 0.5, 3, 0.25, 0.25, 0.25, 0.0);
					lv.sendParticles(w, ParticleTypes.GLOW, true, o.getX() + 0.5, o.getY() + 0.5, o.getZ() + 0.5, 1, 0.2, 0.2, 0.2, 0.0);
				}
			});
		}
		boolean wet = wet(p);
		Vec3 c = p.position().add(0, 1.0, 0);
		for (int i = 1; i <= 6; i++) {
			final double r = SONAR_RADIUS * i / 6.0;
			EraOneMk34Access.later(p, i * 2, w -> EraOneMk34Access.ring(EraOneMk34Access.level(w), c, r,
					wet ? ParticleTypes.BUBBLE : ParticleTypes.SCULK_CHARGE_POP, 24 + (int) r));
		}
		level.sendParticles(ParticleTypes.SONIC_BOOM, c.x, c.y, c.z, 1, 0, 0, 0, 0);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK4_SONAR, IronManAbilityFx.MK4_SONAR_TICKS);
		EraOneMk34Access.sound(p, IronManSounds.SCAN, 0.9f, 0.8f);
		EraOneMk34Access.soundAt(level, c, SoundEvents.BELL_RESONATE, 0.6f, 1.6f);
		EraOneMk34Access.soundAt(level, c, SoundEvents.CONDUIT_ATTACK_TARGET, 0.7f, 1.4f);
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.e1mk4.sonar", found.size(), ores.size())
				.withStyle(ChatFormatting.AQUA), true);
	}

	/** The ore blocks within {@link #SONAR_ORE_RADIUS} (nearest first, at most {@link #SONAR_ORE_MAX}). */
	static List<BlockPos> oresNear(ServerPlayer p) {
		List<BlockPos> out = new ArrayList<>();
		BlockPos c = p.blockPosition();
		int r = SONAR_ORE_RADIUS;
		for (BlockPos b : BlockPos.betweenClosed(c.offset(-r, -r, -r), c.offset(r, r, r))) {
			if (b.distSqr(c) <= r * r && p.level().getBlockState(b).is(ConventionalBlockTags.ORES)) {
				out.add(b.immutable());
			}
		}
		out.sort(java.util.Comparator.comparingDouble(b -> b.distSqr(c)));
		return out.size() > SONAR_ORE_MAX ? new ArrayList<>(out.subList(0, SONAR_ORE_MAX)) : out;
	}

	/** Gametests: how many mobs the last Sonar Ping outlined. */
	public static int lastPing(ServerPlayer p) {
		EraOneMk34State.P s = EraOneMk34State.peek(p);
		return s == null ? 0 : s.lastPing;
	}

	/** Gametests: how many ores the last Sonar Ping found. */
	public static int lastOres(ServerPlayer p) {
		EraOneMk34State.P s = EraOneMk34State.peek(p);
		return s == null ? 0 : s.lastOres;
	}

	// ================================================================== tick

	/** Per server tick for a player with state ({@code active} = the Mk IV is worn and working). */
	static void tick(ServerPlayer p, EraOneMk34State.P s, boolean active) {
		long now = p.level().getGameTime();
		tickBoost(p, active);
		if (!active) {
			s.cannonStart = 0L;
			if (s.harpoonPhase != HARPOON_NONE) {
				releaseHarpoon(p, s);
			}
			s.whirlCentre = null;
			s.crushStart = 0L;
			s.jetting = false;
			s.diveActive = false;
			s.m4cHeld = false;
			tickTractorFor(p, s, now, SUIT, false);
			return;
		}
		if (s.cannonStart != 0L) {
			tickCannon(p, s, now);
		}
		if (s.harpoonPhase != 0) {
			tickHarpoon(p, s, now);
		}
		if (s.crushStart != 0L) {
			tickCrush(p, s, now);
		}
		if (s.jetting) {
			s.jetting = jetsTick(p, s);
		}
		if (s.diveActive) {
			tickDive(p, s, now);
		}
		tickTractorFor(p, s, now, SUIT, true);
		if (s.m4cHeld) {
			cHoldTick(p, s, now);
		}
		if (s.whirlCentre != null) {
			tickWhirlpool(p, s, now);
		}
		if (!s.eelOff && wearing(p) && !p.isSpectator() && !com.projecthero.mod.ironman.IronManEnergy.brownedOut(p, SUIT)) {
			tickEelField(p, s, now);
		}
		if (s.fallSafeUntil > now) {
			p.resetFallDistance();
			boolean reeling = s.harpoonPhase >= HARPOON_REEL_MOB && s.harpoonPhase <= HARPOON_REEL_TO_BLOCK;
			if (now - s.fallSafeStart > 6 && !s.diveActive && !s.jetting && !reeling && (p.onGround() || p.isInWater())) {
				s.fallSafeUntil = 0L;
			}
		}
	}
}
