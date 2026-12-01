package com.projecthero.mod.ironman.ability.era1;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.ironman.IronManAbilityFx;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.IronManFlight;
import com.projecthero.mod.ironman.IronManIntegrity;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.IronManTargeting;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.EraOneMk34Access;
import com.projecthero.mod.ironman.ability.IronManCenturionBlades;
import com.projecthero.mod.ironman.ability.IronManComicKit;
import com.projecthero.mod.ironman.ability.RepulsorArm;
import com.projecthero.mod.ironman.data.TonyStarkState;
import com.projecthero.mod.ironman.entity.IronManHoloDecoyEntity;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.suit.IronManSuit;
import com.projecthero.mod.ironman.suit.IronManSuits;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 (user-approved, from the comics, with the user's edits) the Mk VII SILVER CENTURION moveset ({@code mark_6}, ids
 * {@code e2mk7_*}). The user's rule: it hits harder than the Mk VI but drains more -- every number is above the Mk VI's (Repulsor
 * 14 / Laser Slice 18 / Overcharge 40) and every energy cost is about 1.5x the Mk VI / Mk III equivalent, flight included.
 * <pre>
 *   R        Repulsor Blast      17, cd 0.3 s, alternating palms
 *   Shift+R  Pulse Bolt          a slow glowing violet-white plasma orb (drawn: IronManPulseBoltClient) that homes gently on the
 *                                target nearest the crosshair (a max turn rate, so it can be dodged); 10 at point blank growing to
 *                                28 at 50 blocks travelled, range 50
 *   G        Tri-Beam Unibeam    HOLD: the triangular chest beam, 22 a damage tick (every 0.5 s), pierces; heavy drain; BeamClash
 *   Shift+G  Energy Redirect     fires the whole Absorb bar as one blast (damage = what is stored, up to 50) and empties it
 *   X        Afterburner Dash    a fast boost where you look; 22 to the first thing you ram
 *   Shift+X  Chameleon Effect    invisible 10 s (armour hidden), mobs drop you, attacking ends it; a hologram decoy where you vanished
 *   Z        Pressor Burst       a short cone, 15 + a strong shove
 *   Shift+Z  Pulse Barrage       6 pulse bolts fanned at the aim, each the Pulse Bolt's distance scaling at 60%
 *   V        Weapon module       deploy / retract the equipped module (15 to deploy, 1.5 a second while out)
 *   Shift+V  Cycle module        Blades -> Energy Shield -> Tractor Beam (swaps a deployed one in place)
 *   hold C   Reactor Overload    held 1 s: the next hit x2 (the shared Era I overload); a tap does nothing
 *   Shift + hold C  Sentry Mode  held 0.5 s: step out; the suit stays powered (Stay / Follow / Defense) -- IronManSentryEntity
 *                                (v0.17.7 Mk VII round, user: was tap C; the backpack fold is gone)
 * </pre>
 * Right-click with a module out: Blades = Blade Whirl; Energy Shield = hold to raise it (80% of frontal hits blocked, the blocked
 * damage fills the Absorb bar), a quick tap = Shield Bash 16; Tractor Beam = hold to grab (the shared Mk IV beam), let go to throw.
 *
 * <p>Passives: Energy Absorption (energy-type hits -- beams, other suits' repulsors, fire, lightning, explosions, magic -- 50% off,
 * the blocked amount filling the Absorb bar, max {@link #ABSORB_MAX}); Radar Stealth (hostile mobs more than {@link #RADAR_RANGE}
 * blocks away lose you); flight 20 b/s, 40 sprinting, a double-tap of sprint while sprint-flying = the Afterburner at 60 b/s; the
 * flight drains x1.5 the Mk III's (x2.5 under the Afterburner); melee 9.
 *
 * <p>All running state is static (players by UUID, bolts as positions + dimension keys), cleared in {@code ServerStateReset}.
 */
public final class EraOneMk7Moves {
	public static final String SUIT = "mark_6";

	// ------------------------------------------------------------------ passives
	/** Energy Absorption: energy-type hits are cut to this share; what is blocked fills the Absorb bar (max {@link #ABSORB_MAX}). */
	public static final float ENERGY_ABSORB_FACTOR = 0.5f;
	public static final float ABSORB_MAX = 50f;
	/** Radar Stealth: hostile mobs further than this lose their target on you. */
	public static final double RADAR_RANGE = 16.0;
	/** Flight: 20 b/s, sprint 40 b/s (IronManSuits), the Afterburner 60 b/s. */
	public static final double FLIGHT_CRUISE_BPS = 15.0; // v0.17.7 (user) flight table: 15 / 32 / 50
	public static final double FLIGHT_SPRINT_BPS = 32.0;
	public static final double AFTERBURNER_BPS = 50.0;
	/** Flight drain: the Mk III's (2 / sprint 4 a second) x this; the Afterburner drains this a second. */
	public static final float FLIGHT_DRAIN_MULTIPLIER = 1.5f;
	public static final float AFTERBURNER_DRAIN_PER_SECOND = 10f;
	public static final float MELEE = 9f;

	// ------------------------------------------------------------------ R: Repulsor Blast / Pulse Bolt
	public static final String REPULSOR_ID = "e2mk7_repulsor";
	public static final float REPULSOR_DAMAGE = 17f;
	/** v0.17.7 Mk VII round (user): 0.3 s (was 0.5 s). */
	public static final int REPULSOR_COOLDOWN_TICKS = 15; // v0.17.7 (user): 0.75 s for the Mk VI and up
	public static final float REPULSOR_ENERGY = 12f;
	public static final double REPULSOR_RANGE = 40.0;
	public static final double REPULSOR_KNOCK = 0.7;
	public static final String PULSE_ID = "e2mk7_pulse_bolt";
	public static final float PULSE_MIN_DAMAGE = 10f;
	public static final float PULSE_MAX_DAMAGE = 28f;
	/** The bolt reaches {@link #PULSE_MAX_DAMAGE} after this many blocks travelled (v0.17.7 Mk VII round: 50, was 30). */
	public static final double PULSE_FULL_DISTANCE = 50.0;
	/** Slow: this many blocks a tick, out to {@link #PULSE_MAX_RANGE} (v0.17.7 Mk VII round: 50, was 42). */
	public static final double PULSE_SPEED = 1.0;
	public static final double PULSE_MAX_RANGE = 50.0;
	/**
	 * v0.17.7 Mk VII round (user: "auto-tracks the target to a point"): at launch the bolt locks the valid target nearest the
	 * crosshair within this many degrees (and range, in sight); in flight it turns toward it by at most {@link #PULSE_TURN_DEG} a
	 * tick (so a strafing target can dodge it), and stops homing once within {@link #PULSE_HOMING_STOP} blocks or after
	 * {@link #PULSE_HOMING_TICKS}.
	 */
	public static final double PULSE_HOMING_CONE_DEG = 15.0;
	public static final double PULSE_TURN_DEG = 3.0;
	public static final double PULSE_HOMING_STOP = 2.5;
	public static final int PULSE_HOMING_TICKS = 40;
	public static final double PULSE_WIDTH = 0.35;
	public static final int PULSE_COOLDOWN_TICKS = 2 * 20;
	public static final float PULSE_ENERGY = 15f;

	// ------------------------------------------------------------------ G: Tri-Beam Unibeam / Energy Redirect
	public static final String TRI_BEAM_ID = "e2mk7_tri_beam";
	public static final float TRI_BEAM_DAMAGE = 22f;
	public static final int TRI_BEAM_HIT_EVERY = 10;
	public static final double TRI_BEAM_RANGE = 40.0;
	public static final double TRI_BEAM_WIDTH = 1.0;
	/** It lets go by itself after this long. */
	public static final int TRI_BEAM_MAX_TICKS = 5 * 20;
	/** From the release. */
	public static final int TRI_BEAM_COOLDOWN_TICKS = 8 * 20;
	public static final float TRI_BEAM_ENERGY = 15f;
	public static final float TRI_BEAM_ENERGY_PER_SECOND = 30f;
	public static final float TRI_BEAM_CLASH_POWER = 1.6f;
	public static final int TRI_BEAM_COLOUR = 0xC8EEFF;
	/** Beam kind (IronManBeamPayload) of the Tri-Beam: drawn as three beams in a triangle round a core (client). */
	public static final int BEAM_TRI = 30;
	public static final String REDIRECT_ID = "e2mk7_energy_redirect";
	public static final int REDIRECT_COOLDOWN_TICKS = 4 * 20;
	public static final float REDIRECT_ENERGY = 15f;
	public static final double REDIRECT_RANGE = 40.0;

	// ------------------------------------------------------------------ X: Afterburner Dash / Chameleon Effect
	public static final String DASH_ID = "e2mk7_afterburner_dash";
	public static final float DASH_DAMAGE = 22f;
	public static final double DASH_SPEED = 1.9;
	public static final int DASH_TICKS = 8;
	public static final int DASH_COOLDOWN_TICKS = 4 * 20;
	public static final float DASH_ENERGY = 18f;
	public static final String CHAMELEON_ID = "e2mk7_chameleon";
	public static final int CHAMELEON_TICKS = 10 * 20;
	public static final int DECOY_TICKS = 8 * 20;
	public static final int CHAMELEON_COOLDOWN_TICKS = 25 * 20;
	public static final float CHAMELEON_ENERGY = 30f;

	// ------------------------------------------------------------------ Z: Pressor Burst / Pulse Barrage
	public static final String PRESSOR_ID = "e2mk7_pressor_burst";
	public static final float PRESSOR_DAMAGE = 15f;
	public static final double PRESSOR_RANGE = 7.0;
	public static final double PRESSOR_HALF_ANGLE = 40.0;
	public static final double PRESSOR_KNOCK = 2.6;
	public static final double PRESSOR_LIFT = 0.5;
	public static final int PRESSOR_COOLDOWN_TICKS = 5 * 20;
	public static final float PRESSOR_ENERGY = 15f;
	public static final String BARRAGE_ID = "e2mk7_pulse_barrage";
	public static final int BARRAGE_BOLTS = 6;
	public static final float BARRAGE_SCALE = 0.6f;
	public static final float BARRAGE_MAX_DAMAGE = PULSE_MAX_DAMAGE * BARRAGE_SCALE;
	public static final double BARRAGE_SPREAD_DEG = 5.0;
	public static final int BARRAGE_COOLDOWN_TICKS = 10 * 20;
	public static final float BARRAGE_ENERGY = 30f;

	// ------------------------------------------------------------------ V / Shift+V: the weapon module
	public static final String MODULE_ID = "e2mk7_module";
	public static final int MODULE_COOLDOWN_TICKS = 20;
	public static final float MODULE_DEPLOY_ENERGY = 15f;
	public static final float MODULE_ENERGY_PER_SECOND = 1.5f;
	public static final String CYCLE_ID = "e2mk7_module_cycle";
	public static final int CYCLE_COOLDOWN_TICKS = 10;
	public static final int MODULE_BLADES = 0;
	public static final int MODULE_SHIELD = 1;
	public static final int MODULE_TRACTOR = 2;
	public static final int MODULE_COUNT = 3;
	/** Blades: right-click = the Blade Whirl (IronManCenturionBlades). */
	public static final String WHIRL_ID = "e2mk7_blade_whirl";
	public static final float WHIRL_DAMAGE = 16f;
	public static final int WHIRL_COOLDOWN_TICKS = 7 * 20;
	public static final float WHIRL_ENERGY = 30f;
	/** Energy Shield: held right-click raises it -- 80% of frontal hits blocked, the blocked share fills the Absorb bar. */
	public static final String SHIELD_BLOCK_ID = "e2mk7_shield_block";
	public static final float SHIELD_BLOCK_FACTOR = 0.2f;
	public static final float SHIELD_BLOCK_ENERGY_PER_SECOND = 4f;
	/** A press let go before this many ticks (without having raised the shield) is the Shield Bash. */
	public static final int SHIELD_RAISE_TICKS = 5;
	public static final String BASH_ID = "e2mk7_shield_bash";
	public static final float BASH_DAMAGE = 16f;
	public static final double BASH_REACH = 3.5;
	public static final double BASH_KNOCK = 1.6;
	public static final int BASH_COOLDOWN_TICKS = 3 * 20;
	public static final float BASH_ENERGY = 15f;
	/** Tractor Beam: held right-click grabs (the shared Mk IV beam), let go throws at this many blocks a tick. */
	public static final String TRACTOR_ID = "e2mk7_tractor";
	public static final float TRACTOR_ENERGY_PER_SECOND = 6f;
	public static final double TRACTOR_THROW_SPEED = 1.8;

	// ------------------------------------------------------------------ C: Sentry Mode (tap) / Reactor Overload (hold)
	public static final String SENTRY_ID = "e2mk7_sentry";
	public static final String OVERLOAD_ID = "e2mk7_reactor_overload";
	public static final int OVERLOAD_HOLD_TICKS = 20;
	public static final int OVERLOAD_COOLDOWN_TICKS = 20 * 20;
	public static final float OVERLOAD_ENERGY = 75f;
	/** Unsuited, C / Sneak+C reach your own Centurion sentry this far away. */
	public static final double SENTRY_KEY_RANGE = 64.0;
	/** v0.17.7 Mk VII round (user): Shift + C held this long steps out into Sentry Mode (the Mk V / Mk VI picker's hold). */
	public static final int SENTRY_HOLD_TICKS = EraOneMk5Cloak.PICK_HOLD_TICKS;
	/**
	 * The suits whose sentry is the powered three-mode one (Stay / Defense / Follow, lit, the unsuited C / Sneak+C controls):
	 * the Mk VII Silver Centurion and, v0.17.7 Mk VI round (user), the Mk VI with its own guns ({@link EraTwoMk6Moves}).
	 */
	public static final Set<String> MODE_SENTRY_SUITS = Set.of(SUIT, EraTwoMk6Moves.SUIT,
			EraTwoMk8Moves.SUIT, "mark_9"); // v0.17.7 (user): + the Mk VIII Space and the Mk IX Inferno (SentryShiftC)

	// ------------------------------------------------------------------ sentry (IronManSentryEntity, Centurion rules)
	/** Stay: shoots hostiles within this of itself. Follow / Defense: threats within this of the owner. */
	public static final double SENTRY_STAY_RANGE = 20.0;
	public static final double SENTRY_GUARD_RANGE = 16.0;
	/** Repulsor Blast every this many ticks; a Pulse Bolt (at full scale) at a target past {@link #SENTRY_BOLT_MIN_RANGE} every this many. */
	public static final int SENTRY_REPULSOR_TICKS = 30;
	public static final int SENTRY_BOLT_TICKS = 80;
	public static final double SENTRY_BOLT_MIN_RANGE = 8.0;
	/** Defense: it plants itself this far from its owner toward the threat (body-blocking). */
	public static final double SENTRY_BLOCK_GAP = 1.6;

	// ------------------------------------------------------------------ synced keys (TonyStarkState.abilityReadyAt, mark_6/<key>)
	public static final String ABSORB_KEY = "e2mk7_absorb";
	public static final String MODULE_KEY = "e2mk7_module_pick";
	public static final String MODULE_OUT_KEY = "e2mk7_module_out";
	public static final String BLOCKING_KEY = "e2mk7_blocking";

	private static final DustParticleOptions PLASMA = new DustParticleOptions(new org.joml.Vector3f(0.55f, 0.85f, 1.0f), 1.6f);
	private static final DustParticleOptions PLASMA_CORE = new DustParticleOptions(new org.joml.Vector3f(0.9f, 0.97f, 1.0f), 0.9f);
	private static final DustParticleOptions SILVER = new DustParticleOptions(new org.joml.Vector3f(0.82f, 0.86f, 0.92f), 1.0f);

	/** Per-player running state. */
	static final class C7 {
		float absorb;
		int module;
		boolean moduleOut;
		boolean useDown;
		long useDownAt;
		boolean blocking;
		boolean triBeam;
		long triBeamStart;
		int dashLeft;
		Vec3 dashDir = Vec3.ZERO;
		boolean cHeld;
		long cDownAt;
		boolean cOverloadDone;
		/** Shift + C held down (Sentry Mode after {@link #SENTRY_HOLD_TICKS}); -1 = not. */
		long shiftCDownAt = -1L;
	}

	/** A pulse bolt in flight (a virtual projectile: no entity, stepped every tick). */
	static final class Bolt {
		final int id;
		final UUID owner;
		final ResourceKey<Level> dim;
		Vec3 pos;
		Vec3 vel;
		double travelled;
		final float scale;
		/** The homing target's entity id, or -1. */
		int target = -1;
		int age;

		Bolt(UUID owner, ResourceKey<Level> dim, Vec3 pos, Vec3 vel, float scale) {
			this.id = nextBoltId++;
			this.owner = owner;
			this.dim = dim;
			this.pos = pos;
			this.vel = vel;
			this.scale = scale;
		}
	}

	private static int nextBoltId = 1;

	private static final Map<UUID, C7> PLAYERS = new HashMap<>();
	private static final List<Bolt> BOLTS = new ArrayList<>();
	private static boolean initialized;

	private EraOneMk7Moves() {
	}

	/** Mod init (IronManEraOne.initialize): the server tick. */
	static void initialize() {
		if (initialized) {
			return;
		}
		initialized = true;
		ServerTickEvents.END_SERVER_TICK.register(EraOneMk7Moves::serverTick);
	}

	static void init() {
		// the Afterburner is the shared per-suit sprint boost (double-tap sprint while sprint-flying): 60 b/s
		com.projecthero.mod.ironman.IronManSprintBoost.register(SUIT, AFTERBURNER_BPS);
		EraOneMk3Moves.tap(REPULSOR_ID, (p, suit, m) -> repulsorBlast(p));
		EraOneMk3Moves.tap(PULSE_ID, (p, suit, m) -> pulseBolt(p));
		IronManEraOne.register(TRI_BEAM_ID, EraOneMk7Moves::triBeamKey);
		EraOneMk3Moves.tap(REDIRECT_ID, (p, suit, m) -> energyRedirect(p));
		EraOneMk3Moves.tap(DASH_ID, (p, suit, m) -> afterburnerDash(p));
		EraOneMk3Moves.tap(CHAMELEON_ID, (p, suit, m) -> chameleon(p));
		EraOneMk3Moves.tap(PRESSOR_ID, (p, suit, m) -> pressorBurst(p));
		EraOneMk3Moves.tap(BARRAGE_ID, (p, suit, m) -> pulseBarrage(p));
		EraOneMk3Moves.tap(MODULE_ID, (p, suit, m) -> moduleKey(p, suit));
		EraOneMk3Moves.tap(CYCLE_ID, (p, suit, m) -> cycleModule(p));
		IronManEraOne.register(SENTRY_ID, EraOneMk7Moves::sentryOrOverload);
	}

	/** {@code ServerStateReset}. */
	public static void clearSessionState() {
		PLAYERS.clear();
		BOLTS.clear();
	}

	static C7 state(ServerPlayer p) {
		return PLAYERS.computeIfAbsent(p.getUUID(), k -> new C7());
	}

	private static C7 peek(Player p) {
		return p == null ? null : PLAYERS.get(p.getUUID());
	}

	static IronManSuit mk7() {
		return IronManSuits.byId(SUIT);
	}

	/** Wearing the Silver Centurion with its chestplate on (the moves need it; either side). */
	public static boolean wearing(Player p) {
		return p != null && SUIT.equals(IronManArmor.wornSuitId(p)) && IronManArmor.hasChestplate(p, SUIT);
	}

	/** Wearing it, whole and working (not disabled, not browned out). */
	static boolean working(ServerPlayer p) {
		return wearing(p) && p.isAlive() && !IronManIntegrity.disabled(p, SUIT) && !IronManEnergy.brownedOut(p, SUIT);
	}

	private static void say(ServerPlayer p, String key, Object... args) {
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.e2mk7." + key, args), true);
	}

	private static boolean cooledDown(ServerPlayer p, String key) {
		if (TonyStark.abilityReady(p, SUIT, key)) {
			return true;
		}
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.on_cooldown",
				String.format(java.util.Locale.ROOT, "%.1f", TonyStark.abilityCooldownRemaining(p, SUIT, key) / 20.0f)), true);
		return false;
	}

	private static void cooldown(ServerPlayer p, String key, int ticks) {
		TonyStark.triggerCooldown(p, SUIT, key, ticks);
	}

	// ------------------------------------------------------------------ synced flags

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

	private static long flag(TonyStarkState state, String key) {
		return state == null ? 0L : state.abilityReadyAt.getOrDefault(SUIT + "/" + key, 0L);
	}

	/** HUD (either side): the Absorb bar, 0..{@link #ABSORB_MAX}. */
	public static float absorbSynced(TonyStarkState state) {
		return flag(state, ABSORB_KEY) / 10f;
	}

	/** HUD (either side): the equipped module ({@link #MODULE_BLADES} / {@link #MODULE_SHIELD} / {@link #MODULE_TRACTOR}). */
	public static int moduleSynced(TonyStarkState state) {
		return (int) Mth.clamp(flag(state, MODULE_KEY), 0, MODULE_COUNT - 1);
	}

	/** HUD (either side): is the module deployed? */
	public static boolean moduleOutSynced(TonyStarkState state) {
		return flag(state, MODULE_OUT_KEY) == Long.MAX_VALUE;
	}

	/** Either side: is the Energy Shield raised? */
	public static boolean blockingSynced(TonyStarkState state) {
		return flag(state, BLOCKING_KEY) == Long.MAX_VALUE;
	}

	/** Either side: is the Afterburner (the shared sprint boost's flag for the Mk VII) on? */
	public static boolean afterburnerOn(TonyStarkState state) {
		return com.projecthero.mod.ironman.IronManSprintBoost.on(state, SUIT);
	}

	/** Afterburning right now: the Centurion boosting through the shared sprint boost (flying, sprinting). Either side. */
	public static boolean afterburning(Player p) {
		return wearing(p) && com.projecthero.mod.ironman.IronManSprintBoost.boosting(p);
	}

	/** Lang key tail of a module ({@code blades} / {@code shield} / {@code tractor}). */
	public static String moduleName(int module) {
		return switch (module) {
			case MODULE_SHIELD -> "shield";
			case MODULE_TRACTOR -> "tractor";
			default -> "blades";
		};
	}

	/** The equipped module (server). */
	public static int module(ServerPlayer p) {
		C7 s = peek(p);
		return s == null ? MODULE_BLADES : s.module;
	}

	/** Is the module deployed (server)? */
	public static boolean moduleOut(ServerPlayer p) {
		C7 s = peek(p);
		return s != null && s.moduleOut;
	}

	/** Is the Energy Shield raised (server)? */
	public static boolean blocking(ServerPlayer p) {
		C7 s = peek(p);
		return s != null && s.blocking;
	}

	/** The Absorb bar (server). */
	public static float absorb(ServerPlayer p) {
		C7 s = peek(p);
		return s == null ? 0f : s.absorb;
	}

	/** Fill the Absorb bar by {@code amount} (capped at {@link #ABSORB_MAX}). Public for the gametests. */
	public static void addAbsorb(ServerPlayer p, float amount) {
		if (amount <= 0f) {
			return;
		}
		C7 s = state(p);
		s.absorb = Math.min(ABSORB_MAX, s.absorb + amount);
		syncAbsorb(p, s);
	}

	private static void syncAbsorb(ServerPlayer p, C7 s) {
		long tenths = Math.round(s.absorb * 10f);
		syncKey(p, ABSORB_KEY, tenths <= 0 ? null : tenths);
	}

	// ================================================================== passives

	/**
	 * Energy Absorption: is {@code source} energy-type? Fire, explosions, lightning, magic (incl. indirect magic, dragon breath, the
	 * warden's sonic boom), the mod's beam damage types, any hit from an attacker holding a beam this tick (BeamClash), and other
	 * Iron Man suits' repulsors (a suited attacker hitting from beyond melee reach, not with a projectile entity).
	 */
	public static boolean energyDamage(DamageSource source, LivingEntity victim) {
		if (source.is(DamageTypeTags.IS_FIRE) || source.is(DamageTypeTags.IS_EXPLOSION) || source.is(DamageTypeTags.IS_LIGHTNING)
				|| source.is(DamageTypes.MAGIC) || source.is(DamageTypes.INDIRECT_MAGIC) || source.is(DamageTypes.DRAGON_BREATH)
				|| source.is(DamageTypes.SONIC_BOOM)) {
			return true;
		}
		String path = source.typeHolder().unwrapKey().map(k -> k.location().getNamespace().equals("projecthero") ? k.location().getPath() : "")
				.orElse("");
		if (path.equals("omega_beam") || path.equals("sentry_light") || path.equals("shazam_lightning") || path.equals("alien_fire")) {
			return true;
		}
		Entity attacker = source.getEntity();
		if (attacker instanceof LivingEntity le && le != victim && com.projecthero.mod.beamclash.BeamClash.reportedWithin(le, 2)) {
			return true;
		}
		return attacker instanceof Player pl && pl != victim && source.getDirectEntity() == attacker && TonyStark.hasPower(pl)
				&& IronManArmor.wornSuitId(pl) != null && victim != null && pl.distanceTo(victim) > 4.5;
	}

	/**
	 * The share of a hit on the Silver Centurion's wearer that gets through its passives / module (1 = all): Energy Absorption x0.5 on
	 * energy damage and the raised Energy Shield x0.2 on a frontal hit. Everything blocked fills the Absorb bar. Called by
	 * {@code IronManDamage} with the hit after the other suit factors; public for the gametests (mock players never fire the event).
	 */
	public static float incomingFactor(ServerPlayer p, IronManSuit suit, DamageSource source, float amount) {
		if (suit == null || !SUIT.equals(suit.id()) || amount <= 0f || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
				|| IronManIntegrity.disabled(p, SUIT) || IronManEnergy.brownedOut(p, SUIT)) {
			return 1f;
		}
		float f = 1f;
		if (energyDamage(source, p)) {
			f *= ENERGY_ABSORB_FACTOR;
		}
		C7 s = peek(p);
		if (s != null && s.blocking && frontal(p, source)) {
			f *= SHIELD_BLOCK_FACTOR;
			if (p.level() instanceof ServerLevel level) {
				Vec3 at = shieldPoint(p);
				level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 8, 0.25, 0.25, 0.25, 0.1);
			}
			IronManSounds.play(p, IronManSounds.SHIELD_DEFLECT, 0.7f, 1.2f);
		}
		if (f < 1f) {
			addAbsorb(p, amount * (1f - f));
		}
		return f;
	}

	/** Did the hit come from in front of {@code p} (within 90 degrees of the flat look)? No source position = not frontal. */
	public static boolean frontal(ServerPlayer p, DamageSource source) {
		Vec3 from = source.getSourcePosition();
		if (from == null && source.getEntity() != null) {
			from = source.getEntity().position();
		}
		if (from == null) {
			return false;
		}
		Vec3 to = new Vec3(from.x - p.getX(), 0, from.z - p.getZ());
		Vec3 look = new Vec3(p.getLookAngle().x, 0, p.getLookAngle().z);
		if (to.lengthSqr() < 1.0e-4 || look.lengthSqr() < 1.0e-4) {
			return true;
		}
		return to.normalize().dot(look.normalize()) > 0.0;
	}

	/**
	 * Radar Stealth ({@code EraOneMk5Stealth.refusesTarget}, the mob {@code setTarget} hook): a hostile, non-boss mob more than
	 * {@link #RADAR_RANGE} from a Silver Centurion wearer cannot take him as a target.
	 */
	public static boolean radarHides(Mob mob, LivingEntity target) {
		return target instanceof ServerPlayer p && mob instanceof Enemy && !EraOneMk5Moves.boss(mob) && wearing(p)
				&& !IronManIntegrity.disabled(p, SUIT) && mob.distanceToSqr(p) > RADAR_RANGE * RADAR_RANGE;
	}

	/** Mobs already on the wearer that are out past {@link #RADAR_RANGE} lose him (every 10 ticks). Returns how many. */
	static int radarShake(ServerPlayer p) {
		int n = 0;
		for (Mob m : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(64.0), m -> m.getTarget() == p)) {
			if (radarHides(m, p)) {
				m.setTarget(null);
				n++;
			}
		}
		return n;
	}

	/** Flight drain a second for the Centurion: the Mk III's x{@link #FLIGHT_DRAIN_MULTIPLIER}, the Afterburner its own. */
	public static float flightDrainPerSecond(ServerPlayer p, float base) {
		if (afterburnerOn(TonyStark.state(p)) && p.isSprinting()) {
			return AFTERBURNER_DRAIN_PER_SECOND;
		}
		return base * FLIGHT_DRAIN_MULTIPLIER;
	}

	// ================================================================== R

	/** R: a heavy repulsor blast from alternating palms -- {@link #REPULSOR_DAMAGE} to the first thing on the aim, shoved. */
	static boolean repulsorBlast(ServerPlayer p) {
		boolean left = RepulsorArm.pick(p);
		Vec3 from = RepulsorArm.palm(p, left);
		Vec3 dir = IronManTargeting.aim(p, from, p.getLookAngle(), REPULSOR_RANGE);
		EraOneMk34Access.beam(p, from, dir, REPULSOR_RANGE, 0.6, false, EraOneMk34Access.BEAM_REPULSOR, REPULSOR_DAMAGE, REPULSOR_KNOCK);
		ServerLevel level = EraOneMk34Access.level(p);
		level.sendParticles(ParticleTypes.FLASH, from.x, from.y, from.z, 1, 0, 0, 0, 0);
		EraOneMk34Access.pose(p, left ? IronManAbilityFx.MK7_REPULSOR_LEFT : IronManAbilityFx.MK7_REPULSOR, IronManAbilityFx.MK7_SHOT_TICKS);
		EraOneMk34Access.sound(p, IronManSounds.REPULSOR_BLAST, 1.0f, 0.92f + p.getRandom().nextFloat() * 0.1f);
		return true;
	}

	/** Shift+R: one slow plasma bolt from alternating palms (its damage grows with the distance it flies: {@link #pulseDamage}). */
	static boolean pulseBolt(ServerPlayer p) {
		boolean left = RepulsorArm.pick(p);
		Vec3 from = RepulsorArm.palm(p, left);
		Vec3 dir = IronManTargeting.aim(p, from, p.getLookAngle(), PULSE_MAX_RANGE).normalize();
		launchBolt(p, from, dir, 1f, homingTarget(p, p.getEyePosition(), p.getLookAngle()));
		EraOneMk34Access.pose(p, IronManAbilityFx.MK7_PULSE, IronManAbilityFx.MK7_PULSE_TICKS);
		EraOneMk34Access.sound(p, IronManSounds.REPULSOR_CHARGE, 0.7f, 1.6f);
		EraOneMk34Access.sound(p, SoundEvents.BEACON_POWER_SELECT, 0.5f, 1.8f);
		return true;
	}

	/** A pulse bolt's damage after {@code travelled} blocks: {@link #PULSE_MIN_DAMAGE} at point blank to {@link #PULSE_MAX_DAMAGE} at 50. */
	public static float pulseDamage(double travelled) {
		float k = (float) Mth.clamp(travelled / PULSE_FULL_DISTANCE, 0.0, 1.0);
		return PULSE_MIN_DAMAGE + (PULSE_MAX_DAMAGE - PULSE_MIN_DAMAGE) * k;
	}

	/** Fly a pulse bolt for {@code owner} from {@code from} along {@code dir} at {@code scale} of the damage (no homing target). */
	public static void launchBolt(ServerPlayer owner, Vec3 from, Vec3 dir, float scale) {
		launchBolt(owner, from, dir, scale, null);
	}

	/** Fly a pulse bolt that homes gently on {@code target} (null = straight). The sentry passes its own target. */
	public static void launchBolt(ServerPlayer owner, Vec3 from, Vec3 dir, float scale, LivingEntity target) {
		Bolt b = new Bolt(owner.getUUID(), owner.level().dimension(), from, dir.normalize().scale(PULSE_SPEED), scale);
		b.target = target == null ? -1 : target.getId();
		BOLTS.add(b);
	}

	/**
	 * The bolt's homing target: the valid (harmable, alive, in sight) target nearest the aim line from {@code eye} along {@code look},
	 * within {@link #PULSE_HOMING_CONE_DEG} and {@link #PULSE_MAX_RANGE}; null if none.
	 */
	public static LivingEntity homingTarget(ServerPlayer p, Vec3 eye, Vec3 look) {
		LivingEntity lock = IronManTargeting.lockedWithin(p, PULSE_MAX_RANGE);
		if (lock != null && lock.isAlive() && HeroTargets.canHarm(p, lock)) {
			return lock;
		}
		Vec3 l = look.normalize();
		double cos = Math.cos(Math.toRadians(PULSE_HOMING_CONE_DEG));
		LivingEntity best = null;
		double bestDot = cos;
		for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(PULSE_MAX_RANGE),
				e -> e.isAlive() && e != p && !(e instanceof IronManHoloDecoyEntity) && HeroTargets.canHarm(p, e))) {
			Vec3 to = e.position().add(0, e.getBbHeight() * 0.5, 0).subtract(eye);
			double d = to.length();
			if (d < 1.0e-3 || d > PULSE_MAX_RANGE) {
				continue;
			}
			double dot = to.scale(1.0 / d).dot(l);
			if (dot > bestDot && p.hasLineOfSight(e)) {
				bestDot = dot;
				best = e;
			}
		}
		return best;
	}

	/**
	 * Turn {@code vel} toward {@code want} (a direction) by at most {@code maxDeg}, keeping its speed. Public for the tests.
	 */
	public static Vec3 turnToward(Vec3 vel, Vec3 want, double maxDeg) {
		double speed = vel.length();
		if (speed < 1.0e-6 || want.lengthSqr() < 1.0e-8) {
			return vel;
		}
		Vec3 a = vel.scale(1.0 / speed);
		Vec3 b = want.normalize();
		double ang = Math.acos(Mth.clamp(a.dot(b), -1.0, 1.0));
		double max = Math.toRadians(maxDeg);
		if (ang <= max) {
			return b.scale(speed);
		}
		// slerp a -> b by max / ang
		double t = max / ang;
		double sin = Math.sin(ang);
		Vec3 out = a.scale(Math.sin((1 - t) * ang) / sin).add(b.scale(Math.sin(t * ang) / sin));
		return out.normalize().scale(speed);
	}

	// ================================================================== G

	/**
	 * G (HOLD): the press checks its own cooldown, pays {@link #TRI_BEAM_ENERGY} and lights the triangular chest beam; every tick it
	 * drains {@link #TRI_BEAM_ENERGY_PER_SECOND} ({@link #tickTriBeam}); the release (or {@link #TRI_BEAM_MAX_TICKS}, a dry reactor)
	 * stops it and starts the cooldown. Always false for the router (it pays and cools down here).
	 */
	private static boolean triBeamKey(ServerPlayer p, IronManSuit suit, IronManComicKit.Move m, boolean pressed) {
		C7 s = state(p);
		if (pressed) {
			if (s.triBeam || !IronManEraOne.canPayAmount(p, suit, TRI_BEAM_ENERGY)) {
				return false;
			}
			IronManEraOne.payAmount(p, suit, TRI_BEAM_ENERGY);
			s.triBeam = true;
			s.triBeamStart = p.level().getGameTime();
			EraOneMk34Access.sound(p, IronManSounds.REPULSOR_CHARGE, 1.0f, 0.7f);
			EraOneMk34Access.sound(p, SoundEvents.BEACON_ACTIVATE, 0.9f, 1.2f);
			return false;
		}
		stopTriBeam(p, s);
		return false;
	}

	private static void stopTriBeam(ServerPlayer p, C7 s) {
		if (!s.triBeam) {
			return;
		}
		s.triBeam = false;
		cooldown(p, TRI_BEAM_ID, TRI_BEAM_COOLDOWN_TICKS);
		EraOneMk34Access.sound(p, SoundEvents.BEACON_DEACTIVATE, 0.8f, 1.3f);
	}

	private static void tickTriBeam(ServerPlayer p, C7 s, long now) {
		long held = now - s.triBeamStart;
		if (held >= TRI_BEAM_MAX_TICKS || !IronManEraOne.drainTick(p, mk7(), TRI_BEAM_ID)) {
			stopTriBeam(p, s);
			return;
		}
		Vec3 from = EraOneMk34Access.chest(p);
		Vec3 dir = IronManTargeting.aim(p, from, p.getLookAngle(), TRI_BEAM_RANGE).normalize();
		double len = EraOneMk34Access.wallDistance(p, from, dir, TRI_BEAM_RANGE);
		Vec3 end = from.add(dir.scale(len));
		com.projecthero.mod.beamclash.BeamClash.report(p, from, dir, len, TRI_BEAM_CLASH_POWER, TRI_BEAM_COLOUR);
		IronManAbilityFx.hold(p, IronManAbilityFx.MK7_TRI_BEAM);
		if (com.projecthero.mod.beamclash.BeamClash.locked(p)) {
			return; // locked in a clash: the clash draws the beam and settles it
		}
		if (now % 2 == 0) {
			EraOneMk34Access.broadcastBeam(p, from, end, BEAM_TRI);
		}
		if (held % TRI_BEAM_HIT_EVERY == 0) {
			ServerLevel level = EraOneMk34Access.level(p);
			for (LivingEntity e : EraOneMk34Access.along(p, from, end, TRI_BEAM_WIDTH)) {
				if (EraOneMk34Access.hit(p, e, TRI_BEAM_DAMAGE)) {
					EraOneMk34Access.shove(e, from, 0.35, 0.05);
				}
			}
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, end.x, end.y, end.z, 10, 0.3, 0.3, 0.3, 0.1);
			if (held % 20 == 0) {
				EraOneMk34Access.sound(p, SoundEvents.BEACON_AMBIENT, 1.0f, 1.6f);
			}
		}
	}

	/** Is the Tri-Beam firing (server)? */
	public static boolean triBeamFiring(ServerPlayer p) {
		C7 s = peek(p);
		return s != null && s.triBeam;
	}

	/** Shift+G: the whole Absorb bar as one blast (damage = what is stored, up to {@link #ABSORB_MAX}); refused on an empty bar. */
	static boolean energyRedirect(ServerPlayer p) {
		C7 s = state(p);
		if (s.absorb < 1f) {
			say(p, "redirect_empty");
			return false;
		}
		float dmg = s.absorb;
		Vec3 from = EraOneMk34Access.chest(p);
		Vec3 dir = IronManTargeting.aim(p, from, p.getLookAngle(), REDIRECT_RANGE);
		EraOneMk34Access.beam(p, from, dir, REDIRECT_RANGE, 1.0, true, EraOneMk34Access.BEAM_CHARGED, dmg, 1.4);
		s.absorb = 0f;
		syncAbsorb(p, s);
		ServerLevel level = EraOneMk34Access.level(p);
		level.sendParticles(ParticleTypes.FLASH, from.x, from.y, from.z, 1, 0, 0, 0, 0);
		EraOneMk34Access.ring(level, from, 1.0, ParticleTypes.END_ROD, 20);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK7_REDIRECT, IronManAbilityFx.MK7_REDIRECT_TICKS);
		EraOneMk34Access.sound(p, IronManSounds.ENERGY_IMPACT, 1.0f, 0.7f);
		EraOneMk34Access.sound(p, IronManSounds.REPULSOR_BLAST, 1.0f, 0.6f);
		say(p, "redirect", Math.round(dmg));
		return true;
	}

	// ================================================================== X

	/** X: a fast boost along the look ({@link #DASH_SPEED} a tick for {@link #DASH_TICKS}); the first thing rammed takes 22. */
	static boolean afterburnerDash(ServerPlayer p) {
		Vec3 look = p.getLookAngle();
		if (p.onGround() && look.y < 0) {
			look = new Vec3(look.x, 0, look.z);
			look = look.lengthSqr() < 1.0e-4 ? EraOneMk1Moves.flatLook(p) : look.normalize();
		}
		C7 s = state(p);
		s.dashDir = look.normalize();
		s.dashLeft = DASH_TICKS;
		p.setDeltaMovement(s.dashDir.scale(DASH_SPEED));
		p.hurtMarked = true;
		ServerLevel level = EraOneMk34Access.level(p);
		Vec3 back = p.position().add(0, 0.9, 0).subtract(s.dashDir.scale(0.6));
		level.sendParticles(ParticleTypes.FLASH, back.x, back.y, back.z, 1, 0, 0, 0, 0);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK7_DASH, IronManAbilityFx.MK7_DASH_TICKS);
		EraOneMk34Access.sound(p, IronManSounds.SUPERSONIC, 0.8f, 1.2f);
		return true;
	}

	private static void tickDash(ServerPlayer p, C7 s) {
		s.dashLeft--;
		p.setDeltaMovement(s.dashDir.scale(DASH_SPEED));
		p.hurtMarked = true;
		p.resetFallDistance();
		ServerLevel level = EraOneMk34Access.level(p);
		Vec3 back = p.position().add(0, 0.9, 0).subtract(s.dashDir.scale(0.5));
		level.sendParticles(ParticleTypes.END_ROD, back.x, back.y, back.z, 2, 0.1, 0.1, 0.1, 0.01);
		level.sendParticles(SILVER, back.x, back.y, back.z, 2, 0.15, 0.15, 0.15, 0.0);
		for (LivingEntity e : EraOneMk34Access.around(p, p.position().add(0, p.getBbHeight() * 0.5, 0).add(s.dashDir.scale(0.6)), 1.3)) {
			if (EraOneMk34Access.hit(p, e, DASH_DAMAGE)) {
				EraOneMk34Access.shove(e, p.position(), 1.4, 0.35);
				Vec3 c = EraOneMk34Access.centre(e);
				level.sendParticles(ParticleTypes.EXPLOSION, c.x, c.y, c.z, 1, 0, 0, 0, 0);
				EraOneMk34Access.sound(p, IronManSounds.PUNCH, 1.0f, 0.8f);
				s.dashLeft = 0;
				p.setDeltaMovement(s.dashDir.scale(0.2));
				break;
			}
		}
	}

	/** Gametests: run the dash to its end now. */
	public static void finishDashForTests(ServerPlayer p) {
		C7 s = state(p);
		while (s.dashLeft > 0) {
			tickDash(p, s);
		}
	}

	/**
	 * Shift+X: the Chameleon Effect -- invisible {@link #CHAMELEON_TICKS} (the comic cloak: armour hidden on an invisible Iron Man,
	 * mobs drop you each tick, any hit you land ends it), and a hologram of the suit left standing where you vanished for
	 * {@link #DECOY_TICKS} (hostiles go for it).
	 */
	static boolean chameleon(ServerPlayer p) {
		ServerLevel level = EraOneMk34Access.level(p);
		for (IronManHoloDecoyEntity old : level.getEntitiesOfClass(IronManHoloDecoyEntity.class, p.getBoundingBox().inflate(96.0),
				d -> d.ownerId().map(id -> id.equals(p.getUUID())).orElse(false) && d.style() == IronManHoloDecoyEntity.STYLE_CENTURION)) {
			old.vanish();
		}
		IronManHoloDecoyEntity.spawnWalking(level, p, p.position(), DECOY_TICKS, IronManHoloDecoyEntity.STYLE_CENTURION, Vec3.ZERO, 0.0);
		EraOneMk34Access.cloak(p, CHAMELEON_TICKS);
		level.sendParticles(SILVER, p.getX(), p.getY() + 1.0, p.getZ(), 20, 0.3, 0.7, 0.3, 0.0);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK7_CHAMELEON, IronManAbilityFx.MK7_CHAMELEON_TICKS);
		return true;
	}

	// ================================================================== Z

	/** Z: a short cone ({@link #PRESSOR_RANGE}, {@link #PRESSOR_HALF_ANGLE} degrees): 15 and a hard shove. */
	static boolean pressorBurst(ServerPlayer p) {
		Vec3 eye = p.getEyePosition();
		Vec3 look = p.getLookAngle();
		ServerLevel level = EraOneMk34Access.level(p);
		for (LivingEntity e : EraOneMk34Access.cone(p, eye, look, PRESSOR_RANGE, PRESSOR_HALF_ANGLE)) {
			if (EraOneMk34Access.hit(p, e, PRESSOR_DAMAGE)) {
				EraOneMk34Access.shove(e, p.position(), PRESSOR_KNOCK, PRESSOR_LIFT);
			}
		}
		for (double d = 1.0; d <= PRESSOR_RANGE; d += 1.5) {
			EraOneMk34Access.ring(level, eye.add(look.scale(d)).subtract(0, 0.3, 0), 0.3 + d * 0.35, ParticleTypes.CLOUD, 10);
		}
		EraOneMk34Access.pose(p, IronManAbilityFx.MK7_PRESSOR, IronManAbilityFx.MK7_PRESSOR_TICKS);
		EraOneMk34Access.sound(p, SoundEvents.WARDEN_SONIC_BOOM, 0.5f, 1.6f);
		EraOneMk34Access.sound(p, IronManSounds.REPULSOR_BLAST, 0.9f, 0.7f);
		return true;
	}

	/** Shift+Z: {@link #BARRAGE_BOLTS} pulse bolts fanned across the aim, each at {@link #BARRAGE_SCALE} of the Pulse Bolt. */
	static boolean pulseBarrage(ServerPlayer p) {
		Vec3 from = EraOneMk34Access.chest(p);
		Vec3 dir = IronManTargeting.aim(p, from, p.getLookAngle(), PULSE_MAX_RANGE).normalize();
		Vec3 right = dir.cross(new Vec3(0, 1, 0));
		right = right.lengthSqr() < 1.0e-4 ? new Vec3(1, 0, 0) : right.normalize();
		double step = Math.tan(Math.toRadians(BARRAGE_SPREAD_DEG));
		for (int i = 0; i < BARRAGE_BOLTS; i++) {
			double off = (i - (BARRAGE_BOLTS - 1) / 2.0) * step;
			boolean left = i < BARRAGE_BOLTS / 2;
			Vec3 palm = RepulsorArm.palm(p, left);
			launchBolt(p, palm, dir.add(right.scale(off)).normalize(), BARRAGE_SCALE);
		}
		EraOneMk34Access.pose(p, IronManAbilityFx.MK7_BARRAGE, IronManAbilityFx.MK7_BARRAGE_TICKS);
		EraOneMk34Access.sound(p, IronManSounds.REPULSOR_ZAP, 1.0f, 1.3f);
		EraOneMk34Access.sound(p, SoundEvents.BEACON_POWER_SELECT, 0.6f, 2.0f);
		return true;
	}

	// ================================================================== V / Shift+V: the weapon module

	/** V: deploy the equipped module (true -- the router pays and cools down) or retract it (false: free). */
	static boolean moduleKey(ServerPlayer p, IronManSuit suit) {
		C7 s = state(p);
		if (s.moduleOut) {
			retract(p, s, true);
			return false;
		}
		if (IronManEraOne.brownedOut(p, suit)) {
			return false;
		}
		bringOut(p, s);
		return true;
	}

	private static void bringOut(ServerPlayer p, C7 s) {
		s.moduleOut = true;
		s.useDown = false;
		s.blocking = false;
		syncKey(p, MODULE_OUT_KEY, Long.MAX_VALUE);
		ServerLevel level = EraOneMk34Access.level(p);
		switch (s.module) {
			case MODULE_BLADES -> IronManCenturionBlades.deploy(p);
			case MODULE_SHIELD -> {
				Vec3 at = shieldPoint(p);
				level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 12, 0.3, 0.3, 0.3, 0.08);
				EraOneMk34Access.sound(p, SoundEvents.BEACON_ACTIVATE, 0.7f, 1.8f);
				EraOneMk34Access.sound(p, IronManSounds.SERVO, 0.7f, 1.2f);
			}
			default -> {
				Vec3 at = EraOneMk34Access.palm(p);
				level.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 8, 0.15, 0.15, 0.15, 0.03);
				EraOneMk34Access.sound(p, IronManSounds.REPULSOR_CHARGE, 0.6f, 1.6f);
			}
		}
		if (s.module != MODULE_BLADES) {
			EraOneMk34Access.pose(p, IronManAbilityFx.MK7_MODULE, IronManAbilityFx.MK7_MODULE_TICKS);
		}
		say(p, "module_out", Component.translatable("hud.projecthero.ironman.e2mk7.module." + moduleName(s.module)));
	}

	private static void retract(ServerPlayer p, C7 s, boolean announce) {
		if (!s.moduleOut) {
			return;
		}
		s.moduleOut = false;
		s.useDown = false;
		setBlocking(p, s, false);
		syncKey(p, MODULE_OUT_KEY, null);
		switch (s.module) {
			case MODULE_BLADES -> IronManCenturionBlades.retract(p, announce);
			case MODULE_TRACTOR -> EraOneMk4Moves.tractorThrow(p, 0.0);
			default -> EraOneMk34Access.sound(p, SoundEvents.BEACON_DEACTIVATE, 0.6f, 1.8f);
		}
		if (announce && s.module != MODULE_BLADES) {
			say(p, "module_in", Component.translatable("hud.projecthero.ironman.e2mk7.module." + moduleName(s.module)));
		}
	}

	/** Shift+V: the next module (Blades, Energy Shield, Tractor Beam); a deployed module swaps in place for free. */
	static boolean cycleModule(ServerPlayer p) {
		C7 s = state(p);
		boolean wasOut = s.moduleOut;
		if (wasOut) {
			retract(p, s, false);
		}
		s.module = (s.module + 1) % MODULE_COUNT;
		syncKey(p, MODULE_KEY, s.module == 0 ? null : (long) s.module);
		if (wasOut && !IronManEnergy.brownedOut(p, SUIT)) {
			bringOut(p, s);
		}
		IronManSounds.play(p, IronManSounds.WEAPON_SELECT, 0.8f, 1.0f + s.module * 0.12f);
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.e2mk7.module_pick",
				Component.translatable("hud.projecthero.ironman.e2mk7.module." + moduleName(s.module))).withStyle(ChatFormatting.AQUA), true);
		return true;
	}

	private static void setBlocking(ServerPlayer p, C7 s, boolean on) {
		if (s.blocking == on) {
			return;
		}
		s.blocking = on;
		syncKey(p, BLOCKING_KEY, on ? Long.MAX_VALUE : null);
		if (on) {
			EraOneMk34Access.sound(p, IronManSounds.SHIELD_DEFLECT, 0.5f, 1.5f);
		}
	}

	/** Roughly where the arm-mounted shield is (in front of the left forearm). */
	static Vec3 shieldPoint(ServerPlayer p) {
		Vec3 look = p.getLookAngle();
		Vec3 right = EraOneMk34Access.rightOf(p, look);
		return p.position().add(0, p.getBbHeight() * 0.62, 0).add(look.scale(0.7)).add(right.scale(-0.25));
	}

	/**
	 * Right-click (the client's use key, {@code network.CenturionActionPayload}) while a module is out. Blades: the Blade Whirl on
	 * the press. Energy Shield: held = raised ({@link #SHIELD_RAISE_TICKS} in), a quick tap = the Shield Bash. Tractor Beam: the
	 * press grabs, the release throws.
	 */
	public static void useKey(ServerPlayer p, boolean down) {
		C7 s = peek(p);
		if (s == null || !s.moduleOut || !working(p)) {
			if (s != null && !down) {
				s.useDown = false;
				setBlocking(p, s, false);
			}
			return;
		}
		IronManSuit suit = mk7();
		switch (s.module) {
			case MODULE_BLADES -> {
				if (down && cooledDown(p, WHIRL_ID) && IronManEraOne.canPayAmount(p, suit, WHIRL_ENERGY)) {
					IronManCenturionBlades.whirl(p, WHIRL_DAMAGE);
					cooldown(p, WHIRL_ID, WHIRL_COOLDOWN_TICKS);
					IronManEraOne.payAmount(p, suit, WHIRL_ENERGY);
				}
			}
			case MODULE_SHIELD -> {
				if (down) {
					s.useDown = true;
					s.useDownAt = p.level().getGameTime();
					return;
				}
				boolean raised = s.blocking;
				boolean wasDown = s.useDown;
				s.useDown = false;
				setBlocking(p, s, false);
				if (wasDown && !raised) {
					shieldBash(p, suit);
				}
			}
			default -> {
				if (down) {
					if (EraOneMk4Moves.tractorGrab(p, suit, TRACTOR_ID)) {
						EraOneMk34Access.pose(p, IronManAbilityFx.MK4_TRACTOR, 8);
					}
				} else if (EraOneMk4Moves.tractorThrow(p, TRACTOR_THROW_SPEED) != null) {
					EraOneMk34Access.pose(p, IronManAbilityFx.MK7_THROW, IronManAbilityFx.MK7_THROW_TICKS);
				}
			}
		}
	}

	/** The Shield Bash: {@link #BASH_DAMAGE} to the first thing in front within {@link #BASH_REACH}, shoved. */
	static boolean shieldBash(ServerPlayer p, IronManSuit suit) {
		if (!cooledDown(p, BASH_ID) || !IronManEraOne.canPayAmount(p, suit, BASH_ENERGY)) {
			return false;
		}
		LivingEntity t = EraOneMk34Access.target(p, BASH_REACH);
		if (t == null) {
			List<LivingEntity> close = EraOneMk34Access.cone(p, p.getEyePosition(), p.getLookAngle(), BASH_REACH, 45.0);
			t = close.isEmpty() ? null : close.get(0);
		}
		EraOneMk34Access.pose(p, IronManAbilityFx.MK7_SHIELD_BASH, IronManAbilityFx.MK7_BASH_TICKS);
		cooldown(p, BASH_ID, BASH_COOLDOWN_TICKS);
		IronManEraOne.payAmount(p, suit, BASH_ENERGY);
		if (t == null) {
			EraOneMk34Access.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 0.6f, 1.4f);
			return true;
		}
		if (EraOneMk34Access.hit(p, t, BASH_DAMAGE)) {
			EraOneMk34Access.shove(t, p.position(), BASH_KNOCK, 0.3);
		}
		Vec3 c = EraOneMk34Access.centre(t);
		EraOneMk34Access.level(p).sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 14, 0.3, 0.3, 0.3, 0.12);
		EraOneMk34Access.sound(p, SoundEvents.SHIELD_BLOCK, 1.0f, 0.7f);
		EraOneMk34Access.sound(p, IronManSounds.PUNCH, 0.9f, 0.9f);
		return true;
	}

	// ================================================================== C: Sentry Mode (tap) / Reactor Overload (hold 1 s)

	/**
	 * The C key (the Era I pattern): the press marks the time; held 1 s = the overload. v0.17.7 Mk VII round (user): letting go sooner
	 * does nothing now (Sentry Mode moved to Shift + hold C, {@link #shiftCKey}).
	 */
	private static boolean sentryOrOverload(ServerPlayer p, IronManSuit suit, IronManComicKit.Move m, boolean pressed) {
		C7 s = state(p);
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
		} else if (cooledDown(p, REDIRECT_ID) && IronManEraOne.canPayAmount(p, suit, REDIRECT_ENERGY) && energyRedirect(p)) {
			// v0.17.7 unified kit (user: "C - give combat ability"): a C tap fires the Energy Redirect (the Absorb bar as one blast)
			cooldown(p, REDIRECT_ID, REDIRECT_COOLDOWN_TICKS);
			IronManEraOne.payAmount(p, suit, REDIRECT_ENERGY);
		}
		return false;
	}

	/**
	 * Does Shift+C on this suit belong to {@link #shiftCKey} (Sentry Mode), not a fold? v0.17.7 (user): the Mk VIII and Mk IX too
	 * ({@link SentryShiftC}).
	 */
	public static boolean ownsShiftC(String suitId) {
		return SUIT.equals(suitId) || SentryShiftC.owns(suitId);
	}

	/** Is Shift+C being held toward Sentry Mode right now (server)? Its release must reach {@link #shiftCKey} too. */
	public static boolean holdingShiftC(ServerPlayer p) {
		if (SentryShiftC.holding(p)) {
			return true;
		}
		C7 s = peek(p);
		return s != null && s.shiftCDownAt >= 0L;
	}

	/**
	 * v0.17.7 Mk VII round (user: "Keep Sentry Mode, but on Shift + HOLD C"): an edge of Shift+C on the worn Mk VII (from
	 * {@code IronManAbilityManager}). The press starts the hold; {@link #SENTRY_HOLD_TICKS} later, Shift still down, the suit steps
	 * you out into Sentry Mode ({@link #tickShiftC}); a release before that does nothing.
	 */
	public static void shiftCKey(ServerPlayer p, boolean pressed) {
		// v0.17.7 (user): the Mk VIII / Mk IX hold lives in SentryShiftC (the release always reaches both)
		if (!pressed) {
			SentryShiftC.key(p, false);
			C7 held = peek(p);
			if (held != null) {
				held.shiftCDownAt = -1L;
			}
			return;
		}
		if (SentryShiftC.owns(com.projecthero.mod.ironman.IronManArmor.wornSuitId(p))) {
			SentryShiftC.key(p, true);
			return;
		}
		C7 s = state(p);
		if (s.shiftCDownAt >= 0L || !working(p)) {
			return;
		}
		s.shiftCDownAt = p.level().getGameTime();
	}

	private static void tickShiftC(ServerPlayer p, C7 s, long now) {
		if (s.shiftCDownAt < 0L) {
			return;
		}
		if (!p.isShiftKeyDown()) {
			s.shiftCDownAt = -1L;
			return;
		}
		if (now - s.shiftCDownAt >= SENTRY_HOLD_TICKS) {
			s.shiftCDownAt = -1L;
			sentryMode(p);
		}
	}

	/** Gametests: 0..1 of the Shift+C hold (for the HUD too, server side), 0 when not holding. */
	public static float shiftCProgress(ServerPlayer p) {
		C7 s = peek(p);
		return s == null || s.shiftCDownAt < 0L ? 0f : Math.min(1f, (p.level().getGameTime() - s.shiftCDownAt) / (float) SENTRY_HOLD_TICKS);
	}

	private static void cHoldTick(ServerPlayer p, C7 s, long now) {
		if (s.cOverloadDone) {
			return;
		}
		long held = now - s.cDownAt;
		if (held >= 4) {
			IronManAbilityFx.hold(p, IronManAbilityFx.MK7_OVERLOAD_CHARGE);
			if (held % 4 == 0) {
				Vec3 c = EraOneMk34Access.chest(p);
				EraOneMk34Access.level(p).sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 1 + (int) (held / 6), 0.12, 0.12, 0.12, 0.04);
			}
			if (held == 6) {
				IronManSounds.play(p, IronManSounds.REPULSOR_CHARGE, 0.35f, 0.9f);
			}
		}
		if (held >= OVERLOAD_HOLD_TICKS) {
			s.cOverloadDone = true;
			tryOverload(p, mk7());
		}
	}

	private static boolean tryOverload(ServerPlayer p, IronManSuit suit) {
		if (suit == null || !cooledDown(p, OVERLOAD_ID) || !IronManEraOne.canPayAmount(p, suit, OVERLOAD_ENERGY)) {
			return false;
		}
		EraOneMk1Moves.reactorOverload(p, suit, IronManComicKit.byId(SENTRY_ID));
		cooldown(p, OVERLOAD_ID, OVERLOAD_COOLDOWN_TICKS);
		IronManEraOne.payAmount(p, suit, OVERLOAD_ENERGY);
		return true;
	}

	/** Sentry Mode: step out; the suit stands powered on as a Centurion sentry (IronManSentryEntity, Stay / Follow / Defense). */
	static boolean sentryMode(ServerPlayer p) {
		C7 s = state(p);
		retract(p, s, false);
		stopTriBeam(p, s);
		return IronManSentryEntity.deploy(p) != null;
	}

	/**
	 * Gametests: C as a tap ({@code holdTicks} under 20 -- nothing now) or a hold, released now. True when the overload went off.
	 */
	public static boolean cKeyForTests(ServerPlayer p, int holdTicks) {
		C7 s = state(p);
		s.cHeld = false;
		s.cOverloadDone = false;
		return holdTicks >= OVERLOAD_HOLD_TICKS && tryOverload(p, mk7());
	}

	/** Gametests: Shift+C held {@code holdTicks} (Shift down the whole time), then the tick runs. True when the sentry stepped out. */
	public static boolean shiftCHoldForTests(ServerPlayer p, int holdTicks) {
		C7 s = state(p);
		s.shiftCDownAt = -1L;
		shiftCKey(p, true);
		s.shiftCDownAt = p.level().getGameTime() - holdTicks;
		boolean before = wearing(p);
		tickShiftC(p, s, p.level().getGameTime());
		boolean out = before && !wearing(p);
		shiftCKey(p, false);
		return out;
	}

	/**
	 * Unsuited C / Sneak+C with one of your Centurion sentries within {@link #SENTRY_KEY_RANGE}: C cycles its mode (Stay -> Defense ->
	 * Follow); Sneak+C calls it back -- close enough, it opens and you walk in; further, it comes to you in Follow. False (the key does
	 * its usual thing) with no such sentry.
	 */
	public static boolean unsuitedC(ServerPlayer p) {
		IronManSentryEntity sentry = nearestSentry(p);
		if (sentry == null) {
			return false;
		}
		if (p.isShiftKeyDown()) {
			if (!sentry.recall(p)) {
				sentry.setMode(IronManSentryEntity.FOLLOW);
				say(p, "sentry_coming");
			}
			return true;
		}
		sentry.cycleMode(p);
		return true;
	}

	/** The owner's nearest Silver Centurion sentry within {@link #SENTRY_KEY_RANGE}, or null. */
	public static IronManSentryEntity nearestSentry(ServerPlayer p) {
		IronManSentryEntity best = null;
		double bestSq = SENTRY_KEY_RANGE * SENTRY_KEY_RANGE;
		for (IronManSentryEntity e : p.level().getEntitiesOfClass(IronManSentryEntity.class, p.getBoundingBox().inflate(SENTRY_KEY_RANGE),
				e -> e.modeSentry() && e.isOwner(p) && !e.isRemoved())) {
			double d = e.distanceToSqr(p);
			if (d < bestSq) {
				bestSq = d;
				best = e;
			}
		}
		return best;
	}

	// ================================================================== tick

	private static void serverTick(MinecraftServer server) {
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (wearing(p) && !PLAYERS.containsKey(p.getUUID())) {
				state(p);
			}
		}
		if (!PLAYERS.isEmpty()) {
			Iterator<Map.Entry<UUID, C7>> it = PLAYERS.entrySet().iterator();
			while (it.hasNext()) {
				Map.Entry<UUID, C7> e = it.next();
				ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
				if (p == null) {
					it.remove();
					continue;
				}
				tickPlayer(p, e.getValue());
			}
		}
		if (!BOLTS.isEmpty()) {
			tickBolts(server);
		}
	}

	static void tickPlayer(ServerPlayer p, C7 s) {
		long now = p.level().getGameTime();
		if (!working(p)) {
			EraOneMk4Moves.tickTractorForSuit(p, SUIT, false);
			retract(p, s, false);
			stopTriBeam(p, s);
			s.cHeld = false;
			s.shiftCDownAt = -1L;
			s.dashLeft = 0;
			return;
		}
		tickShiftC(p, s, now);
		if (!wearing(p)) {
			return; // stepped out into Sentry Mode just now
		}
		if (s.triBeam) {
			tickTriBeam(p, s, now);
		}
		EraOneMk4Moves.tickTractorForSuit(p, SUIT, true); // the shared Mk IV beam, latched by the Tractor Beam module
		if (s.dashLeft > 0) {
			tickDash(p, s);
		}
		if (s.cHeld) {
			cHoldTick(p, s, now);
		}
		if (s.moduleOut) {
			if (!IronManEraOne.drainTick(p, mk7(), MODULE_ID)) {
				retract(p, s, true);
			} else if (s.module == MODULE_SHIELD) {
				tickShield(p, s, now);
			} else if (s.module == MODULE_BLADES && !com.projecthero.mod.ironman.IronManBlade.active(p)) {
				retract(p, s, false); // the blades went in some other way (IronManBlade.tick)
			}
		}
		if (now % 10 == 0) {
			radarShake(p);
		}
	}

	private static void tickShield(ServerPlayer p, C7 s, long now) {
		if (s.useDown && !s.blocking && now - s.useDownAt >= SHIELD_RAISE_TICKS) {
			setBlocking(p, s, true);
		}
		if (s.blocking) {
			if (!IronManEraOne.drainTick(p, mk7(), SHIELD_BLOCK_ID)) {
				s.useDown = false;
				setBlocking(p, s, false);
				return;
			}
			IronManAbilityFx.hold(p, IronManAbilityFx.MK7_SHIELD_BLOCK);
			if (now % 6 == 0) {
				Vec3 at = shieldPoint(p);
				EraOneMk34Access.level(p).sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 1, 0.2, 0.2, 0.2, 0.02);
			}
		}
	}

	/** Gametests: one tick of this player's Centurion state now. */
	public static void tickForTests(ServerPlayer p) {
		tickPlayer(p, state(p));
	}

	/** Gametests: raise / lower the Energy Shield as if right-click were held past the raise time. */
	public static void raiseShieldForTests(ServerPlayer p, boolean on) {
		C7 s = state(p);
		s.useDown = on;
		setBlocking(p, s, on && s.moduleOut && s.module == MODULE_SHIELD);
	}

	/** Gametests: empty the Absorb bar, put the module away and reset the module pick. */
	public static void resetForTests(ServerPlayer p) {
		C7 s = state(p);
		retract(p, s, false);
		stopTriBeam(p, s);
		s.absorb = 0f;
		syncAbsorb(p, s);
		s.module = MODULE_BLADES;
		syncKey(p, MODULE_KEY, null);
	}

	// ------------------------------------------------------------------ bolts

	private static void tickBolts(MinecraftServer server) {
		Iterator<Bolt> it = BOLTS.iterator();
		while (it.hasNext()) {
			Bolt b = it.next();
			ServerLevel level = server.getLevel(b.dim);
			ServerPlayer owner = server.getPlayerList().getPlayer(b.owner);
			if (level == null || owner == null || owner.level() != level || stepBolt(level, owner, b)) {
				it.remove();
			}
		}
	}

	/** One step of a bolt; true = it is spent (hit something, a wall, or ran out of range). */
	static boolean stepBolt(ServerLevel level, ServerPlayer owner, Bolt b) {
		steer(level, b);
		b.age++;
		Vec3 from = b.pos;
		Vec3 to = from.add(b.vel);
		BlockHitResult wall = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, owner));
		Vec3 stop = wall.getType() == HitResult.Type.MISS ? to : wall.getLocation();
		EntityHitResult eh = net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(level, owner, from, stop,
				new AABB(from, stop).inflate(PULSE_WIDTH + 1.0),
				e -> e instanceof LivingEntity le && le.isAlive() && e != owner && HeroTargets.canHarm(owner, e), (float) PULSE_WIDTH);
		if (eh != null) {
			LivingEntity t = (LivingEntity) eh.getEntity();
			double along = b.travelled + from.distanceTo(eh.getLocation());
			float dmg = pulseDamage(along) * b.scale;
			EraOneMk34Access.hit(owner, t, dmg);
			EraOneMk34Access.shove(t, from, 0.5, 0.15);
			Vec3 c = eh.getLocation();
			fx(level, b, c, dmg / PULSE_MAX_DAMAGE, com.projecthero.mod.network.PulseBoltPayload.IMPACT);
			level.sendParticles(ParticleTypes.FLASH, c.x, c.y, c.z, 1, 0, 0, 0, 0);
			level.sendParticles(PLASMA, c.x, c.y, c.z, 6, 0.25, 0.25, 0.25, 0.0);
			EraOneMk34Access.soundAt(level, c, IronManSounds.ENERGY_IMPACT, 0.8f, 1.3f);
			EraOneMk34Access.soundAt(level, c, SoundEvents.AMETHYST_BLOCK_RESONATE, 0.7f, 0.6f + 0.6f * dmg / PULSE_MAX_DAMAGE);
			return true;
		}
		b.travelled += from.distanceTo(stop);
		b.pos = stop;
		boolean hitWall = wall.getType() != HitResult.Type.MISS;
		boolean spent = hitWall || b.travelled >= PULSE_MAX_RANGE;
		fx(level, b, stop, pulseDamage(b.travelled) * b.scale / PULSE_MAX_DAMAGE,
				spent ? com.projecthero.mod.network.PulseBoltPayload.FIZZLE : com.projecthero.mod.network.PulseBoltPayload.FLYING);
		if (b.age % 3 == 0) {
			level.sendParticles(PLASMA_CORE, stop.x, stop.y, stop.z, 1, 0.04, 0.04, 0.04, 0.0); // a faint glitter left in the air
		}
		if (b.age % 8 == 1) {
			EraOneMk34Access.soundAt(level, stop, SoundEvents.BEACON_AMBIENT, 0.5f, 1.9f);
		}
		if (hitWall) {
			level.sendParticles(PLASMA, stop.x, stop.y, stop.z, 8, 0.2, 0.2, 0.2, 0.0);
			EraOneMk34Access.soundAt(level, stop, IronManSounds.ENERGY_IMPACT, 0.5f, 1.6f);
		}
		return spent;
	}

	/**
	 * Homing "to a point" (user): turn toward the locked target by at most {@link #PULSE_TURN_DEG} a tick, only while it is alive in
	 * the same level, further than {@link #PULSE_HOMING_STOP} and the bolt younger than {@link #PULSE_HOMING_TICKS}; after that it
	 * flies straight (so a target that sidesteps late is missed).
	 */
	static void steer(ServerLevel level, Bolt b) {
		if (b.target < 0) {
			return;
		}
		if (b.age >= PULSE_HOMING_TICKS || !(level.getEntity(b.target) instanceof LivingEntity t) || !t.isAlive()) {
			b.target = -1;
			return;
		}
		Vec3 c = t.position().add(0, t.getBbHeight() * 0.5, 0);
		Vec3 to = c.subtract(b.pos);
		if (to.length() <= PULSE_HOMING_STOP) {
			b.target = -1; // close: committed, no last-moment swerve
			return;
		}
		b.vel = turnToward(b.vel, to, PULSE_TURN_DEG);
	}

	/** Every viewer within 96 blocks draws this step (IronManPulseBoltClient). */
	private static void fx(ServerLevel level, Bolt b, Vec3 at, float power, int phase) {
		com.projecthero.mod.network.PulseBoltPayload pl = new com.projecthero.mod.network.PulseBoltPayload(b.id, at,
				Mth.clamp(power, 0f, 1.5f), phase);
		for (ServerPlayer viewer : level.players()) {
			if (viewer.distanceToSqr(at) < 96 * 96
					&& net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.canSend(viewer, com.projecthero.mod.network.PulseBoltPayload.TYPE)) {
				net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(viewer, pl);
			}
		}
	}

	/** Gametests: the heading (unit velocity) of this player's first bolt in flight, or null. */
	public static Vec3 boltHeadingForTests(ServerPlayer p) {
		for (Bolt b : BOLTS) {
			if (b.owner.equals(p.getUUID())) {
				return b.vel.normalize();
			}
		}
		return null;
	}

	/** Gametests: launch a bolt homing on {@code target}. */
	public static void launchHomingBoltForTests(ServerPlayer owner, Vec3 from, Vec3 dir, LivingEntity target) {
		launchBolt(owner, from, dir, 1f, target);
	}

	/** Gametests: step every bolt in flight up to {@code ticks} times (stops early once none are left). */
	public static void tickBoltsForTests(MinecraftServer server, int ticks) {
		for (int i = 0; i < ticks && !BOLTS.isEmpty(); i++) {
			tickBolts(server);
		}
	}

	/** Gametests: a bolt that has already flown {@code travelled} blocks (the test cage is only 8 wide). */
	public static void launchBoltForTests(ServerPlayer owner, Vec3 from, Vec3 dir, float scale, double travelled) {
		Bolt b = new Bolt(owner.getUUID(), owner.level().dimension(), from, dir.normalize().scale(PULSE_SPEED), scale);
		b.travelled = travelled;
		BOLTS.add(b);
	}

	/** Gametests: press G (paying the up-front cost), run the Tri-Beam {@code ticks} server ticks, then let go. */
	public static boolean triBeamForTests(ServerPlayer p, int ticks) {
		IronManSuit suit = mk7();
		if (!IronManEraOne.canPayAmount(p, suit, TRI_BEAM_ENERGY)) {
			return false;
		}
		triBeamKey(p, suit, IronManComicKit.byId(TRI_BEAM_ID), true);
		C7 s = state(p);
		long start = p.level().getGameTime();
		s.triBeamStart = start;
		for (int i = 0; i < ticks && s.triBeam; i++) {
			tickTriBeam(p, s, start + i);
		}
		triBeamKey(p, suit, IronManComicKit.byId(TRI_BEAM_ID), false);
		return true;
	}

	/** Gametests: bolts in flight for this player. */
	public static int boltsInFlight(ServerPlayer p) {
		int n = 0;
		for (Bolt b : BOLTS) {
			if (b.owner.equals(p.getUUID())) {
				n++;
			}
		}
		return n;
	}

	// ------------------------------------------------------------------ the sentry's guns (IronManSentryEntity, Centurion rules)

	/** The sentry's Repulsor Blast at {@code t} from {@code origin} (the sentry draws the beam): {@link #REPULSOR_DAMAGE}, credited to its owner. */
	public static void sentryRepulsor(ServerPlayer owner, Vec3 origin, LivingEntity t) {
		Vec3 end = EraOneMk34Access.centre(t);
		if (EraOneMk34Access.hit(owner, t, REPULSOR_DAMAGE)) {
			EraOneMk34Access.shove(t, origin, REPULSOR_KNOCK, 0.2);
		}
		owner.serverLevel().sendParticles(ParticleTypes.ELECTRIC_SPARK, end.x, end.y, end.z, 10, 0.3, 0.3, 0.3, 0.05);
	}

	/** Stop every bolt / state for a player (gametests). */
	public static void shutDownForTests(ServerPlayer p) {
		PLAYERS.remove(p.getUUID());
		BOLTS.removeIf(b -> b.owner.equals(p.getUUID()));
	}

	/** Every tracked player id (debug). */
	static Set<UUID> tracked() {
		return new HashSet<>(PLAYERS.keySet());
	}
}
