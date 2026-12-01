package com.projecthero.mod.ironman.ability.era1;

import java.util.ArrayList;
import java.util.HashMap;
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
import com.projecthero.mod.ironman.ability.IronManComicKit;
import com.projecthero.mod.ironman.ability.RepulsorArm;
import com.projecthero.mod.ironman.data.TonyStarkState;
import com.projecthero.mod.ironman.entity.IronManMissileEntity;
import com.projecthero.mod.ironman.suit.IronManSuit;
import com.projecthero.mod.ironman.suit.IronManSuits;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ShulkerBullet;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 (user-approved, from the comics' Space Armour: sealed, solar-powered, a big thruster pack for orbit, radiation shielding)
 * the Mk VIII SPACE moveset ({@code mark_vii}, ids {@code e2mk8_*}; every number a named constant here so the user can tune it).
 * <pre>
 *   R        Repulsor Blast      16, cd 0.5 s, alternating palms
 *   Shift+R  Solar Lance         HOLD: a thin gold beam, 10 a damage tick (15 in sunlight); BeamClash
 *   G        Unibeam             HOLD: the chest beam, 18 a damage tick (x1.5 in sunlight), up to 5 s; BeamClash
 *   Shift+G  Solar Flare         a burst of light: 15 + Blindness to everything within 8
 *   X        Thruster Dash       a fast boost where you look
 *   Shift+X  Meteor Dive         slam down from the air: 15 + 1.5 a block fallen (max 60) and a crater shockwave
 *   Z        Fire Weapon         fires what the weapon wheel has equipped (7 weapons, below)
 *   Shift+Z  Solar Supernova     ULTIMATE: hold 1.5 s (hover, glowing gold), let go: 50 within 12 (x1.5 in sunlight); cd 90 s
 *   V        Gravity Tether      the shared Mk IV tractor beam with a zero-g look: locks a target and drags it along your aim
 *   Shift+V  Weapon Wheel        the Iron Man wheel screen with this suit's seven weapons; the pick goes on Z
 *   C        Zero-G Field        an 8-block bubble where mobs float helplessly for 6 s
 *   hold C   Reactor Overload    held 1 s: the next hit x2 (the shared Era I overload)
 * </pre>
 * The wheel (Z): Vacuum Micro-missiles (6 x 12, homing), Orbital Strike (a beam from the sky 2 s after marking, 40 within 4; needs open
 * sky), Particle Cannon (1.5 s charge, 35 through everything in a line), Coolant Spray (held freezing jet, 4/s, slows then freezes),
 * Mag-Mines (3 sticky mines, 14 each 2 s after they stick), Satellite Drone (15 s, 4-damage bolts at what you attack), Flares (pull
 * homing projectiles off you, blind mobs nearby).
 *
 * <p>Passives: Sealed Life Support (no drowning, immune to poison / wither / freezing / suffocation), Solar Cells (regen x2 in
 * sunlight, x0.5 at night), flight 25 / 45 b/s with the shared double-tap sprint boost as Escape Velocity (75 b/s) and +20% on every
 * flight speed above y 200, Radiation Shielding (half damage from Ghost Rider hellfire, Galactus, Kryptonian heat vision and boss
 * beams), melee 7.
 *
 * <p>All running state is static (players by UUID, mines / flares / strikes as positions + dimension keys, frozen mobs by UUID),
 * cleared in {@code ServerStateReset} and on logout. Nothing here holds a world, an entity or a block state.
 */
public final class EraTwoMk8Moves {
	public static final String SUIT = "mark_vii";

	// ------------------------------------------------------------------ passives
	/** Flight: 25 b/s, 45 sprinting (IronManSuits); Escape Velocity (double-tap sprint while sprint-flying) 75. */
	public static final double FLIGHT_CRUISE_BPS = 30.0; // v0.17.7 (user) flight table: the fastest suit, 30 / 60 / 120
	public static final double FLIGHT_SPRINT_BPS = 60.0;
	public static final double ESCAPE_VELOCITY_BPS = 120.0;
	/** Above this height every flight speed is x{@link #HIGH_ALTITUDE_MULTIPLIER}. */
	public static final double HIGH_ALTITUDE_Y = 200.0;
	public static final double HIGH_ALTITUDE_MULTIPLIER = 1.2;
	/** Escape Velocity drains this a second instead of the sprint-flight drain. */
	public static final float ESCAPE_DRAIN_PER_SECOND = 10f;
	/** Solar Cells: reactor regen x this in sunlight (sky visible, daytime, not raining); x {@link #SOLAR_NIGHT_MULTIPLIER} at night. */
	public static final float SOLAR_DAY_MULTIPLIER = 2f;
	public static final float SOLAR_NIGHT_MULTIPLIER = 0.5f;
	/** Radiation Shielding: hellfire, Galactus, heat vision and boss beams are cut to this share. */
	public static final float RADIATION_FACTOR = 0.5f;
	public static final float MELEE = 7f;

	// ------------------------------------------------------------------ R: Repulsor Blast / Solar Lance
	public static final String REPULSOR_ID = "e2mk8_repulsor";
	public static final float REPULSOR_DAMAGE = 16f;
	public static final int REPULSOR_COOLDOWN_TICKS = 15; // v0.17.7 (user): 0.75 s for the Mk VI and up
	public static final float REPULSOR_ENERGY = 10f;
	public static final double REPULSOR_RANGE = 40.0;
	public static final double REPULSOR_KNOCK = 0.6;
	public static final String LANCE_ID = "e2mk8_solar_lance";
	public static final float LANCE_DAMAGE = 10f;
	public static final float LANCE_SUN_DAMAGE = 15f;
	public static final int LANCE_HIT_EVERY = 10;
	public static final double LANCE_RANGE = 36.0;
	public static final double LANCE_WIDTH = 0.4;
	public static final float LANCE_ENERGY = 5f;
	public static final float LANCE_ENERGY_PER_SECOND = 6f;
	public static final float LANCE_CLASH_POWER = 1.0f;
	public static final int LANCE_COLOUR = 0xFFD24A;
	/** Beam kind (IronManBeamPayload) of the Solar Lance: a thin steady gold beam. */
	public static final int BEAM_LANCE = 31;

	// ------------------------------------------------------------------ G: Unibeam / Solar Flare
	public static final String UNIBEAM_ID = "e2mk8_unibeam";
	public static final float UNIBEAM_DAMAGE = 18f;
	public static final float UNIBEAM_SUN_MULTIPLIER = 1.5f;
	public static final int UNIBEAM_HIT_EVERY = 10;
	public static final double UNIBEAM_RANGE = 40.0;
	public static final double UNIBEAM_WIDTH = 1.0;
	public static final int UNIBEAM_MAX_TICKS = 5 * 20;
	/** From the release. */
	public static final int UNIBEAM_COOLDOWN_TICKS = 8 * 20;
	public static final float UNIBEAM_ENERGY = 15f;
	public static final float UNIBEAM_ENERGY_PER_SECOND = 20f;
	public static final float UNIBEAM_CLASH_POWER = 1.5f;
	public static final int UNIBEAM_COLOUR = 0xFFF0C0;
	/** Beam kind of the Mk VIII Unibeam: a thick white-gold chest beam. */
	public static final int BEAM_UNIBEAM = 32;
	public static final String FLARE_ID = "e2mk8_solar_flare";
	public static final float FLARE_DAMAGE = 18f; // v0.17.7 unified kit: the Shift+G close-combat AoE (was 15)
	public static final double FLARE_RADIUS = 8.0;
	public static final int FLARE_BLIND_TICKS = 3 * 20;
	public static final int FLARE_COOLDOWN_TICKS = 8 * 20;
	public static final float FLARE_ENERGY = 20f;

	// ------------------------------------------------------------------ X: Thruster Dash / Meteor Dive
	public static final String DASH_ID = "e2mk8_thruster_dash";
	public static final double DASH_SPEED = 1.7;
	public static final int DASH_TICKS = 8;
	public static final int DASH_COOLDOWN_TICKS = 3 * 20;
	public static final float DASH_ENERGY = 10f;
	public static final String DIVE_ID = "e2mk8_meteor_dive";
	public static final float DIVE_BASE_DAMAGE = 15f;
	public static final float DIVE_PER_BLOCK = 1.5f;
	public static final float DIVE_MAX_DAMAGE = 60f;
	/** Refused below this many blocks over the ground. */
	public static final double DIVE_MIN_HEIGHT = 4.0;
	public static final double DIVE_RADIUS = 5.0;
	/** The crater (blocks broken only with mobGriefing and the mod's terrain switch on). */
	public static final int DIVE_CRATER_RADIUS = 2;
	public static final double DIVE_SPEED = 3.0;
	public static final int DIVE_COOLDOWN_TICKS = 10 * 20;
	public static final float DIVE_ENERGY = 20f;

	// ------------------------------------------------------------------ Z: Fire Weapon / Solar Supernova
	public static final String WEAPON_ID = "e2mk8_weapon";
	public static final String SUPERNOVA_ID = "e2mk8_supernova";
	public static final int SUPERNOVA_CHARGE_TICKS = 30;
	/** Held this long it goes off by itself. */
	public static final int SUPERNOVA_MAX_HOLD_TICKS = 5 * 20;
	public static final float SUPERNOVA_DAMAGE = 50f;
	public static final float SUPERNOVA_SUN_MULTIPLIER = 1.5f;
	public static final double SUPERNOVA_RADIUS = 12.0;
	public static final double SUPERNOVA_KNOCK = 2.5;
	public static final double SUPERNOVA_LIFT = 0.8;
	public static final int SUPERNOVA_COOLDOWN_TICKS = 90 * 20;
	public static final float SUPERNOVA_ENERGY = 60f;

	// ------------------------------------------------------------------ V: Gravity Tether / Weapon Wheel
	public static final String TETHER_ID = "e2mk8_gravity_tether";
	public static final float TETHER_ENERGY_PER_SECOND = 5f;
	public static final String WHEEL_ID = "e2mk8_weapon_wheel";
	/** The S2C {@code IronManWeaponWheelPayload} prefix that opens this suit's wheel ({@code "space:mark_vii"}). */
	public static final String OPEN_WHEEL = "space";

	// ------------------------------------------------------------------ C: Zero-G Field (tap) / Reactor Overload (hold)
	public static final String ZERO_G_ID = "e2mk8_zero_g_field";
	public static final double ZERO_G_RADIUS = 8.0;
	public static final int ZERO_G_TICKS = 6 * 20;
	public static final int ZERO_G_COOLDOWN_TICKS = 20 * 20;
	public static final float ZERO_G_ENERGY = 25f;
	public static final String OVERLOAD_ID = "e2mk8_reactor_overload";
	public static final int OVERLOAD_HOLD_TICKS = 20;
	public static final int OVERLOAD_COOLDOWN_TICKS = 20 * 20;
	public static final float OVERLOAD_ENERGY = 50f;

	// ------------------------------------------------------------------ the weapon wheel (Z)
	public static final String W_MISSILES = "e2mk8_w_missiles";
	public static final String W_ORBITAL = "e2mk8_w_orbital_strike";
	public static final String W_CANNON = "e2mk8_w_particle_cannon";
	public static final String W_COOLANT = "e2mk8_w_coolant_spray";
	public static final String W_MINES = "e2mk8_w_mag_mines";
	public static final String W_DRONE = "e2mk8_w_satellite_drone";
	public static final String W_FLARES = "e2mk8_w_flares";
	/** The seven wedges, in wheel order (clockwise from the top). */
	public static final String[] WEAPONS = { W_MISSILES, W_ORBITAL, W_CANNON, W_COOLANT, W_MINES, W_DRONE, W_FLARES };

	public static final int MISSILE_COUNT = 6;
	public static final float MISSILE_DAMAGE = 12f;
	public static final double MISSILE_SPEED = 1.1;
	public static final double MISSILE_RANGE = 48.0;
	public static final int MISSILE_COOLDOWN_TICKS = 6 * 20;
	public static final float MISSILE_ENERGY = 20f;

	public static final float ORBITAL_DAMAGE = 40f;
	public static final double ORBITAL_RADIUS = 4.0;
	public static final int ORBITAL_DELAY_TICKS = 2 * 20;
	public static final double ORBITAL_RANGE = 64.0;
	/** How high above the mark the sky beam is drawn from. */
	public static final double ORBITAL_BEAM_HEIGHT = 80.0;
	public static final int ORBITAL_COOLDOWN_TICKS = 15 * 20;
	public static final float ORBITAL_ENERGY = 35f;
	/** Beam kind of the Orbital Strike: a fat white-gold column from the sky. */
	public static final int BEAM_ORBITAL = 33;

	public static final int CANNON_CHARGE_TICKS = 30;
	public static final float CANNON_DAMAGE = 35f;
	public static final double CANNON_RANGE = 48.0;
	public static final double CANNON_WIDTH = 0.8;
	public static final int CANNON_COOLDOWN_TICKS = 8 * 20;
	public static final float CANNON_ENERGY = 30f;
	/** Beam kind of the Particle Cannon: a violet-white bolt. */
	public static final int BEAM_CANNON = 34;

	/** Coolant Spray: {@link #COOLANT_DAMAGE} every {@link #COOLANT_HIT_EVERY} ticks = 4 a second. */
	public static final float COOLANT_DAMAGE = 2f;
	public static final int COOLANT_HIT_EVERY = 10;
	public static final double COOLANT_RANGE = 8.0;
	public static final double COOLANT_HALF_ANGLE = 20.0;
	public static final float COOLANT_ENERGY_PER_SECOND = 5f;
	/** Slowness II while sprayed; after this many ticks of spray a target freezes solid for {@link #COOLANT_FROZEN_TICKS}. */
	public static final int COOLANT_SLOW_AMPLIFIER = 1;
	public static final int COOLANT_FREEZE_AFTER_TICKS = 40;
	public static final int COOLANT_FROZEN_TICKS = 3 * 20;

	public static final int MINE_COUNT = 3;
	public static final float MINE_DAMAGE = 14f;
	public static final double MINE_RADIUS = 2.5;
	/** A mine goes off this long after it sticks (or {@link #MINE_MAX_LIFE_TICKS} after the throw, stuck or not). */
	public static final int MINE_FUSE_TICKS = 2 * 20;
	public static final int MINE_MAX_LIFE_TICKS = 6 * 20;
	public static final double MINE_THROW_SPEED = 0.9;
	public static final double MINE_GRAVITY = 0.05;
	public static final int MINE_COOLDOWN_TICKS = 8 * 20;
	public static final float MINE_ENERGY = 20f;

	public static final int DRONE_TICKS = 15 * 20;
	public static final float DRONE_DAMAGE = 4f;
	public static final int DRONE_FIRE_EVERY = 15;
	public static final double DRONE_RANGE = 20.0;
	/** What you attacked counts for this long after the hit. */
	public static final int DRONE_TARGET_MEMORY_TICKS = 100;
	public static final double DRONE_ORBIT_RADIUS = 1.6;
	public static final double DRONE_ORBIT_HEIGHT = 2.3;
	public static final double DRONE_ORBIT_SPEED = 0.12;
	public static final int DRONE_COOLDOWN_TICKS = 25 * 20;
	public static final float DRONE_ENERGY = 25f;
	/** Beam kind of a drone bolt: a thin gold streak. */
	public static final int BEAM_DRONE = 35;

	public static final int FLARE_COUNT = 4;
	public static final int FLARE_LIFE_TICKS = 4 * 20;
	/** Homing projectiles within this of you are pulled onto the nearest flare. */
	public static final double FLARE_CAPTURE_RADIUS = 16.0;
	public static final double FLARE_PULL_SPEED = 1.2;
	public static final double FLARE_BLIND_RADIUS = 8.0;
	public static final int FLARES_BLIND_TICKS = 4 * 20;
	public static final int FLARES_COOLDOWN_TICKS = 12 * 20;
	public static final float FLARES_ENERGY = 15f;

	// ------------------------------------------------------------------ synced keys (TonyStarkState.abilityReadyAt, mark_vii/<key>)
	public static final String WEAPON_PICK_KEY = "e2mk8_weapon_pick";
	public static final String NOVA_KEY = "e2mk8_nova_at";
	public static final String DRONE_KEY = "e2mk8_drone_until";
	public static final String CANNON_KEY = "e2mk8_cannon_at";
	/** The retired v0.16.7 Flight Boost toggle's synced flag (cleared off old saves). */
	static final String LEGACY_BOOST_KEY = "mk7_flight_boost_on";

	private static final DustParticleOptions GOLD = new DustParticleOptions(new org.joml.Vector3f(1f, 0.82f, 0.3f), 1.4f);
	private static final DustParticleOptions GOLD_SMALL = new DustParticleOptions(new org.joml.Vector3f(1f, 0.9f, 0.5f), 0.8f);
	private static final DustParticleOptions MINE_RED = new DustParticleOptions(new org.joml.Vector3f(1f, 0.15f, 0.1f), 1.0f);
	private static final DustParticleOptions ICE = new DustParticleOptions(new org.joml.Vector3f(0.7f, 0.92f, 1f), 1.2f);
	private static final DustParticleOptions VIOLET = new DustParticleOptions(new org.joml.Vector3f(0.75f, 0.55f, 1f), 1.3f);

	/** Per-player running state. */
	static final class S {
		boolean lance;
		long lanceStart;
		boolean unibeam;
		long unibeamStart;
		int dashLeft;
		Vec3 dashDir = Vec3.ZERO;
		boolean diving;
		double diveStartY;
		long diveStart;
		boolean nova;
		long novaStart;
		String zWeapon;
		boolean cannon;
		long cannonStart;
		boolean coolant;
		long coolantStart;
		long droneUntil;
		long droneLastShot;
		boolean cHeld;
		long cDownAt;
		boolean cOverloadDone;
	}

	/** A mag-mine (a virtual projectile: no entity). */
	static final class Mine {
		final UUID owner;
		final ResourceKey<Level> dim;
		Vec3 pos;
		Vec3 vel;
		final long born;
		long stuckAt = -1L;
		UUID stuckTo;
		Vec3 stuckOffset = Vec3.ZERO;

		Mine(UUID owner, ResourceKey<Level> dim, Vec3 pos, Vec3 vel, long born) {
			this.owner = owner;
			this.dim = dim;
			this.pos = pos;
			this.vel = vel;
			this.born = born;
		}
	}

	/** A countermeasure flare drifting down behind the wearer. */
	static final class Flare {
		final UUID owner;
		final ResourceKey<Level> dim;
		Vec3 pos;
		Vec3 vel;
		final long until;

		Flare(UUID owner, ResourceKey<Level> dim, Vec3 pos, Vec3 vel, long until) {
			this.owner = owner;
			this.dim = dim;
			this.pos = pos;
			this.vel = vel;
			this.until = until;
		}
	}

	/** A marked Orbital Strike counting down. */
	static final class Strike {
		final UUID owner;
		final ResourceKey<Level> dim;
		final Vec3 at;
		final long fireAt;

		Strike(UUID owner, ResourceKey<Level> dim, Vec3 at, long fireAt) {
			this.owner = owner;
			this.dim = dim;
			this.at = at;
			this.fireAt = fireAt;
		}
	}

	/** A creature on the Coolant Spray: how long it has been sprayed and until when it stays frozen. */
	static final class Chill {
		final ResourceKey<Level> dim;
		int exposure;
		long lastSprayed;
		long frozenUntil;

		Chill(ResourceKey<Level> dim) {
			this.dim = dim;
		}
	}

	private static final Map<UUID, S> PLAYERS = new HashMap<>();
	private static final List<Mine> MINES = new ArrayList<>();
	private static final List<Flare> FLARES = new ArrayList<>();
	private static final List<Strike> STRIKES = new ArrayList<>();
	private static final Map<UUID, Chill> CHILLED = new HashMap<>();
	/** Gametests only: force the sunlight / open-sky checks (null = the real ones). Plain flags, no world. */
	private static Boolean sunOverride;
	private static Boolean skyOverride;
	private static boolean initialized;

	private EraTwoMk8Moves() {
	}

	/** Mod init (IronManEraOne.initialize): the server tick, logout cleanup. */
	static void initialize() {
		if (initialized) {
			return;
		}
		initialized = true;
		ServerTickEvents.END_SERVER_TICK.register(EraTwoMk8Moves::serverTick);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> forget(handler.getPlayer().getUUID()));
	}

	static void init() {
		// Escape Velocity is the shared per-suit sprint boost (double-tap sprint while sprint-flying): 75 b/s
		com.projecthero.mod.ironman.IronManSprintBoost.register(SUIT, ESCAPE_VELOCITY_BPS);
		EraOneMk3Moves.tap(REPULSOR_ID, (p, suit, m) -> repulsorBlast(p));
		IronManEraOne.register(LANCE_ID, (p, suit, m, pressed) -> lanceKey(p, pressed));
		IronManEraOne.register(UNIBEAM_ID, (p, suit, m, pressed) -> unibeamKey(p, suit, pressed));
		EraOneMk3Moves.tap(FLARE_ID, (p, suit, m) -> solarFlare(p));
		EraOneMk3Moves.tap(DASH_ID, (p, suit, m) -> thrusterDash(p));
		EraOneMk3Moves.tap(DIVE_ID, (p, suit, m) -> meteorDive(p));
		IronManEraOne.register(WEAPON_ID, (p, suit, m, pressed) -> weaponKey(p, suit, pressed));
		IronManEraOne.register(SUPERNOVA_ID, (p, suit, m, pressed) -> supernovaKey(p, suit, pressed));
		EraOneMk3Moves.tap(TETHER_ID, (p, suit, m) -> tetherKey(p, suit));
		EraOneMk3Moves.tap(WHEEL_ID, (p, suit, m) -> openWheel(p));
		IronManEraOne.register(ZERO_G_ID, EraTwoMk8Moves::zeroGOrOverload);
		// the overload's own id stays loadable (a stale cooldown / binding): it is the hold half of C
		EraOneMk3Moves.tap(OVERLOAD_ID, (p, suit, m) -> tryOverload(p, suit));
	}

	/** {@code ServerStateReset}. */
	public static void clearSessionState() {
		PLAYERS.clear();
		MINES.clear();
		FLARES.clear();
		STRIKES.clear();
		CHILLED.clear();
		sunOverride = null;
		skyOverride = null;
	}

	private static void forget(UUID id) {
		PLAYERS.remove(id);
		MINES.removeIf(m -> m.owner.equals(id));
		FLARES.removeIf(f -> f.owner.equals(id));
		STRIKES.removeIf(s -> s.owner.equals(id));
	}

	static S state(ServerPlayer p) {
		return PLAYERS.computeIfAbsent(p.getUUID(), k -> new S());
	}

	private static S peek(Player p) {
		return p == null ? null : PLAYERS.get(p.getUUID());
	}

	static IronManSuit mk8() {
		return IronManSuits.byId(SUIT);
	}

	/** Wearing the Mk VIII with its chestplate on (either side). */
	public static boolean wearing(Player p) {
		return p != null && SUIT.equals(IronManArmor.wornSuitId(p)) && IronManArmor.hasChestplate(p, SUIT);
	}

	/** Wearing it, whole and working (not disabled, not browned out). */
	static boolean working(ServerPlayer p) {
		return wearing(p) && p.isAlive() && !IronManIntegrity.disabled(p, SUIT) && !IronManEnergy.brownedOut(p, SUIT);
	}

	private static void say(ServerPlayer p, String key, Object... args) {
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.e2mk8." + key, args), true);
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

	// ================================================================== passives

	/** Gametests: force sunlight on / off (null = the real check). */
	public static void sunOverrideForTests(Boolean sun) {
		sunOverride = sun;
	}

	/** Gametests: force the Orbital Strike's open-sky check (null = the real check). */
	public static void skyOverrideForTests(Boolean sky) {
		skyOverride = sky;
	}

	/** In sunlight: the sky visible from the head, daytime, not raining. Either side (the client HUD shows the sun marker off it). */
	public static boolean inSunlight(Player p) {
		if (sunOverride != null) {
			return sunOverride;
		}
		Level level = p.level();
		if (!level.dimensionType().hasSkyLight() || level.dimensionType().hasFixedTime() || !level.isDay() || level.isRaining()) {
			return false;
		}
		return level.canSeeSky(BlockPos.containing(p.getEyePosition()));
	}

	/** Night in a dimension with a sky (the Solar Cells charge slower). */
	public static boolean atNight(Player p) {
		if (sunOverride != null) {
			return !sunOverride;
		}
		Level level = p.level();
		return level.dimensionType().hasSkyLight() && !level.dimensionType().hasFixedTime() && !level.isDay();
	}

	/** Solar Cells: the reactor regen multiplier ({@link #SOLAR_DAY_MULTIPLIER} in sunlight, {@link #SOLAR_NIGHT_MULTIPLIER} at night). */
	public static float solarMultiplier(Player p) {
		if (!wearing(p)) {
			return 1f;
		}
		return inSunlight(p) ? SOLAR_DAY_MULTIPLIER : atNight(p) ? SOLAR_NIGHT_MULTIPLIER : 1f;
	}

	/** HUD (either side): are the Solar Cells charging at the sunlight rate? */
	public static boolean solarOn(Player p) {
		return wearing(p) && inSunlight(p);
	}

	/** Above {@link #HIGH_ALTITUDE_Y}: every flight speed x{@link #HIGH_ALTITUDE_MULTIPLIER}. Either side (DirectionalFlight). */
	public static double altitudeMultiplier(Player p) {
		return wearing(p) && p.getY() > HIGH_ALTITUDE_Y ? HIGH_ALTITUDE_MULTIPLIER : 1.0;
	}

	/** Either side: is Escape Velocity (the shared sprint boost on the Mk VIII) running? */
	public static boolean escaping(Player p) {
		return wearing(p) && com.projecthero.mod.ironman.IronManSprintBoost.boosting(p);
	}

	/** Flight drain a second: Escape Velocity burns {@link #ESCAPE_DRAIN_PER_SECOND}, else the base rate. */
	public static float flightDrainPerSecond(ServerPlayer p, float base) {
		return com.projecthero.mod.ironman.IronManSprintBoost.on(TonyStark.state(p), SUIT) && p.isSprinting() ? ESCAPE_DRAIN_PER_SECOND : base;
	}

	/**
	 * Sealed Life Support: hits the sealed suit stops outright (no drowning, suffocation, freezing, wither -- poison never lands at all,
	 * {@code mixin.SpaceLifeSupportMixin}). Public for the gametests (mock players never fire the damage event).
	 */
	public static boolean lifeSupportBlocks(ServerPlayer p, IronManSuit suit, DamageSource source) {
		if (suit == null || !SUIT.equals(suit.id()) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || IronManIntegrity.disabled(p, SUIT)) {
			return false;
		}
		return source.is(DamageTypes.DROWN) || source.is(DamageTypes.IN_WALL) || source.is(DamageTypes.CRAMMING)
				|| source.is(DamageTypes.FREEZE) || source.is(DamageTypeTags.IS_FREEZING) || source.is(DamageTypes.WITHER);
	}

	/** {@code mixin.SpaceLifeSupportMixin}: the sealed suit takes no poison or wither effect. */
	public static boolean blocksEffect(LivingEntity e, MobEffectInstance effect) {
		return e instanceof Player p && wearing(p) && (effect.is(MobEffects.POISON) || effect.is(MobEffects.WITHER))
				&& !(p instanceof ServerPlayer sp && IronManIntegrity.disabled(sp, SUIT));
	}

	/**
	 * Radiation Shielding: is {@code source} one of the radiation hits the Mk VIII halves -- Ghost Rider hellfire (his moves, his
	 * hellfire projectiles and burns), anything from the Galactus event, Kryptonian heat vision, or a boss's beam (a boss that reported
	 * a beam to BeamClash this tick or the last, or one of the mod's beam damage types from a boss)?
	 */
	public static boolean radiation(DamageSource source, LivingEntity victim) {
		Entity attacker = source.getEntity();
		Entity direct = source.getDirectEntity();
		if (com.projecthero.mod.ghostrider.GhostRiderCombat.isAbilityHit() || fromPackage(direct, "com.projecthero.mod.ghostrider")
				|| attacker instanceof Player gr && gr != victim && com.projecthero.mod.ghostrider.GhostRider.transformed(gr)) {
			return true;
		}
		if (fromPackage(attacker, "com.projecthero.mod.galactus") || fromPackage(direct, "com.projecthero.mod.galactus")) {
			return true;
		}
		if (attacker instanceof Player k && k != victim && com.projecthero.mod.kryptonian.Kryptonian.heatVisionActive(k)
				&& source.is(DamageTypeTags.IS_FIRE)) {
			return true;
		}
		if (attacker instanceof LivingEntity boss && boss != victim && EraOneMk5Moves.boss(boss)) {
			if (com.projecthero.mod.beamclash.BeamClash.reportedWithin(boss, 2)) {
				return true;
			}
			String path = source.typeHolder().unwrapKey().map(k -> k.location().getNamespace().equals("projecthero") ? k.location().getPath() : "")
					.orElse("");
			return path.equals("omega_beam") || path.equals("sentry_light") || path.equals("sentry_void");
		}
		return false;
	}

	private static boolean fromPackage(Entity e, String pkg) {
		return e != null && e.getClass().getName().startsWith(pkg);
	}

	/** The share of a hit on the Mk VIII's wearer its Radiation Shielding lets through (1 = all). Called by {@code IronManDamage}. */
	public static float incomingFactor(ServerPlayer p, IronManSuit suit, DamageSource source) {
		if (suit == null || !SUIT.equals(suit.id()) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || IronManIntegrity.disabled(p, SUIT)) {
			return 1f;
		}
		return radiation(source, p) ? RADIATION_FACTOR : 1f;
	}

	/** Is this a radiation hit on a working Mk VIII (then its fire / freezing immunity steps aside for the shielding's 50%)? */
	public static boolean shieldsRadiation(ServerPlayer p, IronManSuit suit, DamageSource source) {
		return incomingFactor(p, suit, source) < 1f;
	}

	/** Per tick while worn: clear poison / wither and any frost the sealed suit keeps out. */
	private static void lifeSupportTick(ServerPlayer p) {
		if (p.hasEffect(MobEffects.POISON)) {
			p.removeEffect(MobEffects.POISON);
		}
		if (p.hasEffect(MobEffects.WITHER)) {
			p.removeEffect(MobEffects.WITHER);
		}
		if (p.getTicksFrozen() > 0) {
			p.setTicksFrozen(0);
		}
	}

	// ================================================================== R

	/** R: a repulsor blast from the next palm (alternating) -- {@link #REPULSOR_DAMAGE} to the first thing on the aim, shoved. */
	static boolean repulsorBlast(ServerPlayer p) {
		boolean left = RepulsorArm.pick(p);
		Vec3 from = RepulsorArm.palm(p, left);
		Vec3 dir = IronManTargeting.aim(p, from, p.getLookAngle(), REPULSOR_RANGE);
		EraOneMk34Access.beam(p, from, dir, REPULSOR_RANGE, 0.6, false, EraOneMk34Access.BEAM_REPULSOR, REPULSOR_DAMAGE, REPULSOR_KNOCK);
		EraOneMk34Access.level(p).sendParticles(ParticleTypes.FLASH, from.x, from.y, from.z, 1, 0, 0, 0, 0);
		EraOneMk34Access.pose(p, left ? IronManAbilityFx.MK8S_REPULSOR_LEFT : IronManAbilityFx.MK8S_REPULSOR, IronManAbilityFx.MK8S_SHOT_TICKS);
		EraOneMk34Access.sound(p, IronManSounds.REPULSOR_BLAST, 1.0f, 1.0f + p.getRandom().nextFloat() * 0.1f);
		return true;
	}

	/** The Solar Lance's damage a damage tick: {@link #LANCE_SUN_DAMAGE} in sunlight, else {@link #LANCE_DAMAGE}. */
	public static float lanceDamage(boolean sun) {
		return sun ? LANCE_SUN_DAMAGE : LANCE_DAMAGE;
	}

	/** The Unibeam's damage a damage tick: x{@link #UNIBEAM_SUN_MULTIPLIER} in sunlight. */
	public static float unibeamDamage(boolean sun) {
		return sun ? UNIBEAM_DAMAGE * UNIBEAM_SUN_MULTIPLIER : UNIBEAM_DAMAGE;
	}

	/** Shift+R (HOLD): the press lights the lance (the router pays {@link #LANCE_ENERGY}); it drains per second; the release stops it. */
	private static boolean lanceKey(ServerPlayer p, boolean pressed) {
		S s = state(p);
		if (!pressed) {
			stopLance(p, s);
			return false;
		}
		if (s.lance) {
			return false;
		}
		s.lance = true;
		s.lanceStart = p.level().getGameTime();
		EraOneMk34Access.sound(p, IronManSounds.LASER_START, 0.8f, 1.5f);
		return true;
	}

	private static void stopLance(ServerPlayer p, S s) {
		if (s.lance) {
			s.lance = false;
			EraOneMk34Access.sound(p, IronManSounds.LASER_END, 0.6f, 1.5f);
		}
	}

	private static void tickLance(ServerPlayer p, S s, long now) {
		long age = now - s.lanceStart;
		if (age > 0 && !IronManEraOne.drainTick(p, mk8(), LANCE_ID)) {
			stopLance(p, s);
			return;
		}
		boolean left = (now / 40) % 2 == 1;
		Vec3 from = RepulsorArm.palm(p, left);
		Vec3 dir = IronManTargeting.aim(p, from, p.getLookAngle(), LANCE_RANGE).normalize();
		double len = EraOneMk34Access.wallDistance(p, from, dir, LANCE_RANGE);
		Vec3 end = from.add(dir.scale(len));
		com.projecthero.mod.beamclash.BeamClash.report(p, from, dir, len, LANCE_CLASH_POWER, LANCE_COLOUR);
		IronManAbilityFx.hold(p, left ? IronManAbilityFx.MK8S_LANCE_LEFT : IronManAbilityFx.MK8S_LANCE);
		if (com.projecthero.mod.beamclash.BeamClash.locked(p)) {
			return; // locked in a clash: the clash draws the beam and settles it
		}
		if (now % 2 == 0) {
			EraOneMk34Access.broadcastBeam(p, from, end, BEAM_LANCE);
		}
		if (age % LANCE_HIT_EVERY == 0) {
			boolean sun = inSunlight(p);
			ServerLevel level = EraOneMk34Access.level(p);
			for (LivingEntity e : EraOneMk34Access.along(p, from, end, LANCE_WIDTH)) {
				EraOneMk34Access.hit(p, e, lanceDamage(sun));
				Vec3 c = EraOneMk34Access.centre(e);
				level.sendParticles(GOLD_SMALL, c.x, c.y, c.z, 6, 0.15, 0.2, 0.15, 0.0);
			}
			level.sendParticles(GOLD, end.x, end.y, end.z, 4, 0.08, 0.08, 0.08, 0.0);
		}
		if (age % 10 == 0) {
			IronManSounds.play(p, IronManSounds.LASER, 0.4f, 1.7f);
		}
	}

	/** Gametests / HUD: is the Solar Lance firing? */
	public static boolean lancing(ServerPlayer p) {
		S s = peek(p);
		return s != null && s.lance;
	}

	// ================================================================== G

	/**
	 * G (HOLD): the press checks its own cooldown, pays {@link #UNIBEAM_ENERGY} and lights the chest beam; every tick it drains
	 * {@link #UNIBEAM_ENERGY_PER_SECOND}; the release (or {@link #UNIBEAM_MAX_TICKS}, a dry reactor) stops it and starts the cooldown.
	 * Always false for the router (it pays and cools down here).
	 */
	private static boolean unibeamKey(ServerPlayer p, IronManSuit suit, boolean pressed) {
		S s = state(p);
		if (pressed) {
			if (s.unibeam || !IronManEraOne.canPayAmount(p, suit, UNIBEAM_ENERGY)) {
				return false;
			}
			IronManEraOne.payAmount(p, suit, UNIBEAM_ENERGY);
			s.unibeam = true;
			s.unibeamStart = p.level().getGameTime();
			EraOneMk34Access.sound(p, IronManSounds.UNIBEAM_CHARGE, 1.0f, 1.1f);
			return false;
		}
		stopUnibeam(p, s);
		return false;
	}

	private static void stopUnibeam(ServerPlayer p, S s) {
		if (!s.unibeam) {
			return;
		}
		s.unibeam = false;
		cooldown(p, UNIBEAM_ID, UNIBEAM_COOLDOWN_TICKS);
		EraOneMk34Access.sound(p, IronManSounds.UNIBEAM_END, 0.8f, 1.2f);
	}

	private static void tickUnibeam(ServerPlayer p, S s, long now) {
		long held = now - s.unibeamStart;
		if (held >= UNIBEAM_MAX_TICKS || held > 0 && !IronManEraOne.drainTick(p, mk8(), UNIBEAM_ID)) {
			stopUnibeam(p, s);
			return;
		}
		Vec3 from = EraOneMk34Access.chest(p);
		Vec3 dir = IronManTargeting.aim(p, from, p.getLookAngle(), UNIBEAM_RANGE).normalize();
		double len = EraOneMk34Access.wallDistance(p, from, dir, UNIBEAM_RANGE);
		Vec3 end = from.add(dir.scale(len));
		com.projecthero.mod.beamclash.BeamClash.report(p, from, dir, len, UNIBEAM_CLASH_POWER, UNIBEAM_COLOUR);
		IronManAbilityFx.hold(p, IronManAbilityFx.MK8S_UNIBEAM);
		if (com.projecthero.mod.beamclash.BeamClash.locked(p)) {
			return;
		}
		if (now % 2 == 0) {
			EraOneMk34Access.broadcastBeam(p, from, end, BEAM_UNIBEAM);
		}
		if (held % UNIBEAM_HIT_EVERY == 0) {
			float dmg = unibeamDamage(inSunlight(p));
			ServerLevel level = EraOneMk34Access.level(p);
			for (LivingEntity e : EraOneMk34Access.along(p, from, end, UNIBEAM_WIDTH)) {
				if (EraOneMk34Access.hit(p, e, dmg)) {
					EraOneMk34Access.shove(e, from, 0.3, 0.05);
				}
			}
			level.sendParticles(ParticleTypes.END_ROD, end.x, end.y, end.z, 10, 0.3, 0.3, 0.3, 0.08);
			if (held % 20 == 0) {
				EraOneMk34Access.sound(p, IronManSounds.UNIBEAM_LOOP, 0.8f, 1.2f);
			}
		}
	}

	/** Is the Unibeam firing (server)? */
	public static boolean unibeaming(ServerPlayer p) {
		S s = peek(p);
		return s != null && s.unibeam;
	}

	/** Shift+G: a burst of light round the wearer -- {@link #FLARE_DAMAGE} and Blindness to everything within {@link #FLARE_RADIUS}. */
	static boolean solarFlare(ServerPlayer p) {
		ServerLevel level = EraOneMk34Access.level(p);
		Vec3 c = EraOneMk34Access.chest(p);
		for (LivingEntity e : EraOneMk34Access.around(p, c, FLARE_RADIUS)) {
			EraOneMk34Access.hit(p, e, FLARE_DAMAGE);
			e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, FLARE_BLIND_TICKS, 0), p);
			if (e instanceof Mob m && !EraOneMk5Moves.boss(m) && m.getTarget() == p) {
				m.setTarget(null);
			}
		}
		level.sendParticles(ParticleTypes.FLASH, c.x, c.y, c.z, 3, 0.4, 0.4, 0.4, 0);
		for (int i = 1; i <= 3; i++) {
			EraOneMk34Access.ring(level, c, FLARE_RADIUS * i / 3.0, ParticleTypes.END_ROD, 18 + i * 10);
		}
		level.sendParticles(GOLD, c.x, c.y, c.z, 40, 1.2, 1.0, 1.2, 0.0);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK8S_FLARE, IronManAbilityFx.MK8S_FLARE_TICKS);
		EraOneMk34Access.sound(p, SoundEvents.BEACON_POWER_SELECT, 1.0f, 1.8f);
		EraOneMk34Access.sound(p, IronManSounds.FLARE_LAUNCH, 0.9f, 1.4f);
		return true;
	}

	// ================================================================== X

	/** X: a fast boost along the look ({@link #DASH_SPEED} a tick for {@link #DASH_TICKS}; on the ground never down). */
	static boolean thrusterDash(ServerPlayer p) {
		Vec3 look = p.getLookAngle();
		if (p.onGround() && look.y < 0) {
			look = new Vec3(look.x, 0, look.z);
			look = look.lengthSqr() < 1.0e-4 ? EraOneMk1Moves.flatLook(p) : look.normalize();
		}
		S s = state(p);
		s.dashDir = look.normalize();
		s.dashLeft = DASH_TICKS;
		p.setDeltaMovement(s.dashDir.scale(DASH_SPEED));
		p.hurtMarked = true;
		Vec3 back = p.position().add(0, 0.9, 0).subtract(s.dashDir.scale(0.6));
		EraOneMk34Access.level(p).sendParticles(ParticleTypes.FLASH, back.x, back.y, back.z, 1, 0, 0, 0, 0);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK8S_DASH, IronManAbilityFx.MK8S_DASH_TICKS);
		EraOneMk34Access.sound(p, IronManSounds.SUPERSONIC, 0.7f, 1.3f);
		return true;
	}

	private static void tickDash(ServerPlayer p, S s) {
		s.dashLeft--;
		p.setDeltaMovement(s.dashDir.scale(DASH_SPEED));
		p.hurtMarked = true;
		p.resetFallDistance();
		Vec3 back = p.position().add(0, 0.9, 0).subtract(s.dashDir.scale(0.5));
		EraOneMk34Access.level(p).sendParticles(ParticleTypes.END_ROD, back.x, back.y, back.z, 2, 0.1, 0.1, 0.1, 0.01);
	}

	/** The Meteor Dive's impact: {@link #DIVE_BASE_DAMAGE} + {@link #DIVE_PER_BLOCK} a block fallen, capped at {@link #DIVE_MAX_DAMAGE}. */
	public static float meteorDamage(double fallen) {
		return (float) Math.min(DIVE_MAX_DAMAGE, DIVE_BASE_DAMAGE + DIVE_PER_BLOCK * Math.max(0.0, fallen));
	}

	/** Shift+X: slam straight down from the air (refused on the ground or under {@link #DIVE_MIN_HEIGHT} blocks up). */
	static boolean meteorDive(ServerPlayer p) {
		double height = heightAboveGround(p, 64.0);
		if (p.onGround() || height < DIVE_MIN_HEIGHT) {
			say(p, "dive_too_low");
			return false;
		}
		S s = state(p);
		s.diving = true;
		s.diveStartY = p.getY();
		s.diveStart = p.level().getGameTime();
		if (IronManFlight.isFlying(p)) {
			IronManFlight.setFlying(p, false);
		}
		Vec3 look = p.getLookAngle();
		EraOneMk34Access.launch(p, new Vec3(look.x * 0.5, -DIVE_SPEED, look.z * 0.5));
		EraOneMk34Access.sound(p, IronManSounds.SUPERSONIC, 1.2f, 0.7f);
		return true;
	}

	private static double heightAboveGround(ServerPlayer p, double reach) {
		Vec3 from = p.position();
		BlockHitResult hit = p.level().clip(new ClipContext(from, from.subtract(0, reach, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, p));
		return hit.getType() == HitResult.Type.MISS ? reach : from.y - hit.getLocation().y;
	}

	private static void tickDive(ServerPlayer p, S s, long now) {
		ServerLevel level = EraOneMk34Access.level(p);
		IronManAbilityFx.hold(p, IronManAbilityFx.MK8S_DIVE);
		p.resetFallDistance();
		level.sendParticles(ParticleTypes.FLAME, p.getX(), p.getY() + 1.0, p.getZ(), 5, 0.3, 0.6, 0.3, 0.02);
		level.sendParticles(GOLD, p.getX(), p.getY() + 1.2, p.getZ(), 3, 0.3, 0.6, 0.3, 0.0);
		boolean landed = p.onGround() || p.isInWater() || now - s.diveStart > 100;
		if (!landed) {
			if (p.getDeltaMovement().y > -DIVE_SPEED * 0.8) {
				EraOneMk34Access.launch(p, new Vec3(p.getDeltaMovement().x, -DIVE_SPEED, p.getDeltaMovement().z));
			}
			return;
		}
		s.diving = false;
		impact(p, Math.max(0.0, s.diveStartY - p.getY()));
	}

	/** The Meteor Dive's landing: the damage round you, the shockwave rings and (griefing on) the crater. Public for the gametests. */
	public static void impact(ServerPlayer p, double fallen) {
		ServerLevel level = EraOneMk34Access.level(p);
		float damage = meteorDamage(fallen);
		Vec3 c = p.position();
		for (LivingEntity e : EraOneMk34Access.around(p, c.add(0, 0.5, 0), DIVE_RADIUS)) {
			EraOneMk34Access.hit(p, e, damage);
			EraOneMk34Access.shove(e, c, 1.6, 0.7);
		}
		if (com.projecthero.mod.hero.power.AbilityHelpers.canGrief() && level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) {
			com.projecthero.mod.ironman.ability.IronManBlockBreak.breakCluster(level, p, BlockPos.containing(c).below(), DIVE_CRATER_RADIUS);
		}
		EraOneMk34Access.groundRing(level, c, DIVE_RADIUS * 0.5, 20);
		EraOneMk34Access.groundRing(level, c, DIVE_RADIUS, 32);
		level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, c.x, c.y, c.z, 1, 0, 0, 0, 0);
		level.sendParticles(ParticleTypes.LAVA, c.x, c.y, c.z, 16, DIVE_RADIUS * 0.3, 0.2, DIVE_RADIUS * 0.3, 0.1);
		EraOneMk34Access.soundAt(level, c, SoundEvents.GENERIC_EXPLODE.value(), 1.6f, 0.6f);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK8S_DIVE_LAND, IronManAbilityFx.MK8S_DIVE_LAND_TICKS);
	}

	/** Gametests: is the Meteor Dive falling? */
	public static boolean diving(ServerPlayer p) {
		S s = peek(p);
		return s != null && s.diving;
	}

	// ================================================================== Z: the weapon wheel / Solar Supernova

	/** The weapon Z fires, read from a (server or client-synced) state. Default: the Vacuum Micro-missiles. */
	public static String selectedWeapon(TonyStarkState state) {
		long idx = flag(state, WEAPON_PICK_KEY);
		return idx >= 0 && idx < WEAPONS.length ? WEAPONS[(int) idx] : WEAPONS[0];
	}

	public static boolean isWeapon(String id) {
		for (String w : WEAPONS) {
			if (w.equals(id)) {
				return true;
			}
		}
		return false;
	}

	/** A wheel pick (C2S): equip {@code weapon} on Z. False when not wearing the Mk VIII or not one of its weapons. */
	public static boolean selectWeapon(ServerPlayer p, String weapon) {
		if (!wearing(p)) {
			return false;
		}
		for (int i = 0; i < WEAPONS.length; i++) {
			if (!WEAPONS[i].equals(weapon)) {
				continue;
			}
			if (!weapon.equals(selectedWeapon(TonyStark.state(p)))) {
				S s = state(p);
				stopCoolant(p, s);
				s.cannon = false;
				syncKey(p, CANNON_KEY, null);
				syncKey(p, WEAPON_PICK_KEY, i == 0 ? null : (long) i);
				IronManSounds.play(p, IronManSounds.WEAPON_SELECT, 0.7f, 1.0f + i * 0.06f);
				p.displayClientMessage(Component.translatable("message.projecthero.ironman.e2mk8.weapon_pick",
						Component.translatable("hud.projecthero.ironman.comic." + weapon)).withStyle(ChatFormatting.GOLD), true);
			}
			return true;
		}
		return false;
	}

	/** The wheel-open payload string. */
	public static String openWheelPayload() {
		return OPEN_WHEEL + ":" + SUIT;
	}

	/** Is this wheel-open payload this suit's? */
	public static boolean isWheelPayload(String payloadAbility) {
		return payloadAbility != null && payloadAbility.equals(openWheelPayload());
	}

	/** Shift+V: open the Iron Man weapon wheel screen with the seven Mk VIII weapons (free, no cooldown). */
	static boolean openWheel(ServerPlayer p) {
		if (!wearing(p)) {
			return false;
		}
		try {
			ServerPlayNetworking.send(p, new com.projecthero.mod.network.IronManWeaponWheelPayload(openWheelPayload()));
		} catch (RuntimeException ignored) {
			// a mock (gametest) player has no connection
		}
		return false;
	}

	/** Z (HOLD): fires the equipped weapon; the press picks it, the release reaches the same one. Each weapon pays / cools down itself. */
	private static boolean weaponKey(ServerPlayer p, IronManSuit suit, boolean pressed) {
		S s = state(p);
		if (pressed) {
			s.zWeapon = selectedWeapon(TonyStark.state(p));
			weaponEdge(p, suit, s, s.zWeapon, true);
		} else if (s.zWeapon != null) {
			weaponEdge(p, suit, s, s.zWeapon, false);
			s.zWeapon = null;
		}
		return false;
	}

	private static void weaponEdge(ServerPlayer p, IronManSuit suit, S s, String w, boolean pressed) {
		switch (w) {
			case W_ORBITAL -> {
				if (pressed) {
					orbitalStrike(p, suit);
				}
			}
			case W_CANNON -> cannonKey(p, suit, s, pressed);
			case W_COOLANT -> coolantKey(p, suit, s, pressed);
			case W_MINES -> {
				if (pressed) {
					magMines(p, suit);
				}
			}
			case W_DRONE -> {
				if (pressed) {
					drone(p, suit, s);
				}
			}
			case W_FLARES -> {
				if (pressed) {
					flares(p, suit);
				}
			}
			default -> {
				if (pressed) {
					missiles(p, suit);
				}
			}
		}
	}

	/** Can a weapon go off now (own cooldown, energy)? Messages if not. */
	private static boolean ready(ServerPlayer p, IronManSuit suit, String id, float energy) {
		return cooledDown(p, id) && IronManEraOne.canPayAmount(p, suit, energy);
	}

	private static void spend(ServerPlayer p, IronManSuit suit, String id, int cooldownTicks, float energy) {
		if (cooldownTicks > 0) {
			cooldown(p, id, cooldownTicks);
		}
		IronManEraOne.payAmount(p, suit, energy);
	}

	// ---- 1. Vacuum Micro-missiles

	static boolean missiles(ServerPlayer p, IronManSuit suit) {
		if (!ready(p, suit, W_MISSILES, MISSILE_ENERGY)) {
			return false;
		}
		spend(p, suit, W_MISSILES, MISSILE_COOLDOWN_TICKS, MISSILE_ENERGY);
		List<LivingEntity> targets = EraOneMk34Access.frontTargets(p, MISSILE_RANGE, MISSILE_COUNT);
		Vec3 look = p.getLookAngle().normalize();
		Vec3 right = EraOneMk34Access.rightOf(p, look);
		ServerLevel level = EraOneMk34Access.level(p);
		for (int i = 0; i < MISSILE_COUNT; i++) {
			Vec3 from = EraOneMk34Access.shoulder(p, i).add(look.scale(0.4));
			LivingEntity t = targets.isEmpty() ? null : targets.get(i % targets.size());
			Vec3 at = t == null ? look : EraOneMk34Access.centre(t).subtract(from).normalize();
			Vec3 dir = at.add(right.scale((i % 2 == 0 ? 0.1 : -0.1) * (1 + i / 2))).add(0, 0.12, 0).normalize();
			IronManMissileEntity m = EraOneMk34Access.missile(p, from, dir, MISSILE_SPEED, MISSILE_DAMAGE, 0f, 0f).withExactBlast().withoutTerrain()
					.ignoringIframes();
			m.setDeltaMovement(dir.scale(MISSILE_SPEED));
			if (t != null) {
				m.withTarget(t);
			} else {
				m.withHoming();
			}
			EraOneMk34Access.spawn(p, m);
			level.sendParticles(ParticleTypes.REVERSE_PORTAL, from.x, from.y, from.z, 4, 0.05, 0.05, 0.05, 0.02);
		}
		EraOneMk34Access.pose(p, IronManAbilityFx.MK8S_WEAPON, IronManAbilityFx.MK8S_WEAPON_TICKS);
		EraOneMk34Access.sound(p, IronManSounds.MISSILE_LAUNCH, 1.0f, 1.2f);
		IronManSounds.play(p, IronManSounds.MISSILE_POD, 0.6f, 1.3f);
		return true;
	}

	// ---- 2. Orbital Strike

	/**
	 * Is the column above {@code pos} open to the sky? Nothing that blocks movement between it and the top of the world (barriers
	 * aside -- the invisible admin block never counts). Public for the gametests.
	 */
	public static boolean openSky(ServerLevel level, BlockPos pos) {
		if (skyOverride != null) {
			return skyOverride;
		}
		if (!level.dimensionType().hasSkyLight() || level.dimensionType().hasCeiling()) {
			return false;
		}
		int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ());
		if (top <= pos.getY() + 1) {
			return true;
		}
		BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
		for (int y = pos.getY() + 1; y < top; y++) {
			m.set(pos.getX(), y, pos.getZ());
			BlockState st = level.getBlockState(m);
			if (!st.isAir() && !st.is(Blocks.BARRIER) && st.blocksMotion()) {
				return false;
			}
		}
		return true;
	}

	/** The orbital mark: the ground under the aimed point within {@link #ORBITAL_RANGE}. */
	static Vec3 orbitalMark(ServerPlayer p) {
		return EraOneMk34Access.groundAt(p, EraOneMk34Access.aimPoint(p, ORBITAL_RANGE));
	}

	static boolean orbitalStrike(ServerPlayer p, IronManSuit suit) {
		return orbitalStrikeAt(p, suit, orbitalMark(p));
	}

	/** Mark {@code at}: after {@link #ORBITAL_DELAY_TICKS} a beam comes down on it. Refused (free) without open sky. Public for the gametests. */
	public static boolean orbitalStrikeAt(ServerPlayer p, IronManSuit suit, Vec3 at) {
		if (!cooledDown(p, W_ORBITAL)) {
			return false;
		}
		ServerLevel level = EraOneMk34Access.level(p);
		if (!openSky(level, BlockPos.containing(at))) {
			say(p, "orbital_no_sky");
			return false;
		}
		if (!IronManEraOne.canPayAmount(p, suit, ORBITAL_ENERGY)) {
			return false;
		}
		spend(p, suit, W_ORBITAL, ORBITAL_COOLDOWN_TICKS, ORBITAL_ENERGY);
		STRIKES.add(new Strike(p.getUUID(), level.dimension(), at, level.getGameTime() + ORBITAL_DELAY_TICKS));
		EraOneMk34Access.ring(level, at.add(0, 0.2, 0), ORBITAL_RADIUS, GOLD, 36);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK8S_SKY, IronManAbilityFx.MK8S_SKY_TICKS);
		IronManSounds.play(p, IronManSounds.TARGET_LOCK, 1.0f, 0.8f);
		say(p, "orbital");
		return true;
	}

	private static void tickStrikes(MinecraftServer server) {
		Iterator<Strike> it = STRIKES.iterator();
		while (it.hasNext()) {
			Strike s = it.next();
			ServerLevel level = server.getLevel(s.dim);
			ServerPlayer owner = server.getPlayerList().getPlayer(s.owner);
			if (level == null || owner == null || owner.level() != level) {
				it.remove();
				continue;
			}
			long now = level.getGameTime();
			if (now < s.fireAt) {
				long left = s.fireAt - now;
				if (left % 5 == 0) {
					EraOneMk34Access.ring(level, s.at.add(0, 0.2, 0), ORBITAL_RADIUS * (0.4 + 0.6 * left / (double) ORBITAL_DELAY_TICKS), GOLD, 32);
					level.sendParticles(ParticleTypes.END_ROD, s.at.x, s.at.y + 0.3, s.at.z, 3, 0.2, 0.0, 0.2, 0.02);
				}
				if (left == 10) {
					EraOneMk34Access.soundAt(level, s.at, SoundEvents.BEACON_ACTIVATE, 1.4f, 0.6f);
				}
				continue;
			}
			it.remove();
			strikeNow(owner, level, s.at);
		}
	}

	private static void strikeNow(ServerPlayer owner, ServerLevel level, Vec3 at) {
		for (LivingEntity e : EraOneMk34Access.around(owner, at.add(0, 0.5, 0), ORBITAL_RADIUS)) {
			EraOneMk34Access.hit(owner, e, ORBITAL_DAMAGE);
			EraOneMk34Access.shove(e, at, 0.6, 0.5);
		}
		EraOneMk34Access.broadcastBeam(owner, at.add(0, ORBITAL_BEAM_HEIGHT, 0), at, BEAM_ORBITAL);
		level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, at.x, at.y + 0.5, at.z, 1, 0, 0, 0, 0);
		level.sendParticles(ParticleTypes.FLASH, at.x, at.y + 0.5, at.z, 2, 0.5, 0.5, 0.5, 0);
		EraOneMk34Access.groundRing(level, at, ORBITAL_RADIUS, 32);
		level.sendParticles(GOLD, at.x, at.y + 1.0, at.z, 40, ORBITAL_RADIUS * 0.4, 1.5, ORBITAL_RADIUS * 0.4, 0.0);
		EraOneMk34Access.soundAt(level, at, SoundEvents.GENERIC_EXPLODE.value(), 1.6f, 0.8f);
		EraOneMk34Access.soundAt(level, at, SoundEvents.BEACON_DEACTIVATE, 1.2f, 1.6f);
	}

	/** Gametests: Orbital Strikes counting down for this player. */
	public static int strikesPending(ServerPlayer p) {
		int n = 0;
		for (Strike s : STRIKES) {
			if (s.owner.equals(p.getUUID())) {
				n++;
			}
		}
		return n;
	}

	// ---- 3. Particle Cannon

	private static void cannonKey(ServerPlayer p, IronManSuit suit, S s, boolean pressed) {
		if (!pressed) {
			if (s.cannon) {
				s.cannon = false; // let go before it was charged: nothing fires, nothing is spent
				syncKey(p, CANNON_KEY, null);
				EraOneMk34Access.sound(p, SoundEvents.BEACON_DEACTIVATE, 0.5f, 1.8f);
			}
			return;
		}
		if (s.cannon || !ready(p, suit, W_CANNON, CANNON_ENERGY)) {
			return;
		}
		s.cannon = true;
		s.cannonStart = p.level().getGameTime();
		syncKey(p, CANNON_KEY, s.cannonStart);
		EraOneMk34Access.sound(p, IronManSounds.REPULSOR_CHARGE, 0.9f, 0.8f);
	}

	private static void tickCannon(ServerPlayer p, S s, long now) {
		long held = now - s.cannonStart;
		IronManAbilityFx.hold(p, IronManAbilityFx.MK8S_CANNON_CHARGE);
		Vec3 palm = EraOneMk34Access.palm(p);
		if (held % 3 == 0) {
			EraOneMk34Access.level(p).sendParticles(VIOLET, palm.x, palm.y, palm.z, 2 + (int) (held / 6), 0.15, 0.15, 0.15, 0.0);
		}
		if (held >= CANNON_CHARGE_TICKS) {
			s.cannon = false;
			syncKey(p, CANNON_KEY, null);
			fireCannon(p, mk8());
		}
	}

	/** The charged Particle Cannon: {@link #CANNON_DAMAGE} to everything on the line (pierces), out to {@link #CANNON_RANGE}. */
	public static List<LivingEntity> fireCannon(ServerPlayer p, IronManSuit suit) {
		if (!IronManEraOne.canPayAmount(p, suit, CANNON_ENERGY)) {
			return List.of();
		}
		spend(p, suit, W_CANNON, CANNON_COOLDOWN_TICKS, CANNON_ENERGY);
		Vec3 from = EraOneMk34Access.palm(p);
		Vec3 dir = IronManTargeting.aim(p, from, p.getLookAngle(), CANNON_RANGE).normalize();
		double len = EraOneMk34Access.wallDistance(p, from, dir, CANNON_RANGE);
		Vec3 end = from.add(dir.scale(len));
		List<LivingEntity> hit = EraOneMk34Access.along(p, from, end, CANNON_WIDTH);
		ServerLevel level = EraOneMk34Access.level(p);
		for (LivingEntity e : hit) {
			if (EraOneMk34Access.hit(p, e, CANNON_DAMAGE)) {
				EraOneMk34Access.shove(e, from, 0.8, 0.2);
			}
			Vec3 c = EraOneMk34Access.centre(e);
			level.sendParticles(VIOLET, c.x, c.y, c.z, 12, 0.25, 0.3, 0.25, 0.0);
		}
		EraOneMk34Access.broadcastBeam(p, from, end, BEAM_CANNON);
		level.sendParticles(ParticleTypes.FLASH, from.x, from.y, from.z, 1, 0, 0, 0, 0);
		level.sendParticles(ParticleTypes.END_ROD, end.x, end.y, end.z, 16, 0.3, 0.3, 0.3, 0.15);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK8S_CANNON_FIRE, IronManAbilityFx.MK8S_CANNON_FIRE_TICKS);
		EraOneMk34Access.sound(p, IronManSounds.REPULSOR_CHARGED_BLAST, 1.0f, 0.7f);
		EraOneMk34Access.sound(p, SoundEvents.WARDEN_SONIC_BOOM, 0.35f, 1.7f);
		return hit;
	}

	/** Gametests / HUD: is the Particle Cannon charging? */
	public static boolean cannonCharging(ServerPlayer p) {
		S s = peek(p);
		return s != null && s.cannon;
	}

	/** Either side: when the Particle Cannon started charging (synced), or 0. */
	public static long cannonSynced(TonyStarkState state) {
		return flag(state, CANNON_KEY);
	}

	// ---- 4. Coolant Spray

	private static void coolantKey(ServerPlayer p, IronManSuit suit, S s, boolean pressed) {
		if (!pressed) {
			stopCoolant(p, s);
			return;
		}
		if (s.coolant || !IronManEraOne.canPayAmount(p, suit, 0f)) {
			return;
		}
		s.coolant = true;
		s.coolantStart = p.level().getGameTime();
		EraOneMk34Access.sound(p, SoundEvents.POWDER_SNOW_PLACE, 0.9f, 0.7f);
	}

	private static void stopCoolant(ServerPlayer p, S s) {
		if (s.coolant) {
			s.coolant = false;
			EraOneMk34Access.sound(p, SoundEvents.FIRE_EXTINGUISH, 0.4f, 1.6f);
		}
	}

	private static void tickCoolant(ServerPlayer p, S s, long now) {
		long age = now - s.coolantStart;
		if (age > 0 && !IronManEraOne.drainTick(p, mk8(), W_COOLANT)) {
			stopCoolant(p, s);
			return;
		}
		IronManAbilityFx.hold(p, IronManAbilityFx.MK8S_COOLANT);
		Vec3 from = EraOneMk34Access.palm(p);
		Vec3 look = p.getLookAngle().normalize();
		ServerLevel level = EraOneMk34Access.level(p);
		for (double d = 0.8; d <= COOLANT_RANGE; d += 1.2) {
			Vec3 at = from.add(look.scale(d));
			double spread = d * Math.tan(Math.toRadians(COOLANT_HALF_ANGLE)) * 0.6;
			level.sendParticles(ParticleTypes.SNOWFLAKE, at.x, at.y, at.z, 2, spread, spread, spread, 0.02);
			if (age % 2 == 0) {
				level.sendParticles(ICE, at.x, at.y, at.z, 1, spread, spread, spread, 0.0);
			}
		}
		for (LivingEntity e : EraOneMk34Access.cone(p, p.getEyePosition(), look, COOLANT_RANGE, COOLANT_HALF_ANGLE)) {
			spray(p, e, now, age);
		}
		if (age % 8 == 0) {
			EraOneMk34Access.sound(p, SoundEvents.POWDER_SNOW_STEP, 0.6f, 0.6f);
		}
	}

	/** One tick of Coolant on {@code e}: damage every {@link #COOLANT_HIT_EVERY}, Slowness, frozen after {@link #COOLANT_FREEZE_AFTER_TICKS}. */
	private static void spray(ServerPlayer p, LivingEntity e, long now, long age) {
		Chill c = CHILLED.computeIfAbsent(e.getUUID(), k -> new Chill(e.level().dimension()));
		c.exposure = now - c.lastSprayed > 10 ? 1 : c.exposure + 1;
		c.lastSprayed = now;
		if (age % COOLANT_HIT_EVERY == 0) {
			EraOneMk34Access.hit(p, e, COOLANT_DAMAGE);
		}
		e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 20, COOLANT_SLOW_AMPLIFIER, false, true), p);
		e.setTicksFrozen(Math.max(e.getTicksFrozen(), Math.min(139, c.exposure * 3)));
		if (c.exposure >= COOLANT_FREEZE_AFTER_TICKS && c.frozenUntil <= now) {
			c.frozenUntil = now + COOLANT_FROZEN_TICKS;
			Vec3 at = EraOneMk34Access.centre(e);
			((ServerLevel) e.level()).sendParticles(ParticleTypes.ITEM_SNOWBALL, at.x, at.y, at.z, 20, 0.3, 0.5, 0.3, 0.05);
			EraOneMk34Access.soundAt((ServerLevel) e.level(), at, SoundEvents.GLASS_PLACE, 1.0f, 0.6f);
		}
	}

	private static void tickChilled(MinecraftServer server) {
		Iterator<Map.Entry<UUID, Chill>> it = CHILLED.entrySet().iterator();
		while (it.hasNext()) {
			Map.Entry<UUID, Chill> en = it.next();
			Chill c = en.getValue();
			ServerLevel level = server.getLevel(c.dim);
			Entity ent = level == null ? null : level.getEntity(en.getKey());
			long now = level == null ? 0L : level.getGameTime();
			if (!(ent instanceof LivingEntity e) || !e.isAlive() || now - c.lastSprayed > 40 && c.frozenUntil <= now) {
				it.remove();
				continue;
			}
			if (c.frozenUntil > now) {
				// frozen solid: can't move or jump
				e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 5, 9, false, false));
				e.setDeltaMovement(0, Math.min(0.0, e.getDeltaMovement().y), 0);
				e.hurtMarked = true;
				e.setTicksFrozen(Math.max(e.getTicksFrozen(), 139));
				if (e instanceof Mob m) {
					m.getNavigation().stop();
				}
				if (now % 6 == 0) {
					Vec3 at = EraOneMk34Access.centre(e);
					level.sendParticles(ParticleTypes.SNOWFLAKE, at.x, at.y, at.z, 3, e.getBbWidth() * 0.4, e.getBbHeight() * 0.4,
							e.getBbWidth() * 0.4, 0.0);
				}
			}
		}
	}

	/** Gametests / anyone: is {@code e} frozen solid by the Coolant Spray? */
	public static boolean frozen(LivingEntity e) {
		Chill c = CHILLED.get(e.getUUID());
		return c != null && c.frozenUntil > e.level().getGameTime();
	}

	/** Gametests / HUD: is the Coolant Spray running? */
	public static boolean spraying(ServerPlayer p) {
		S s = peek(p);
		return s != null && s.coolant;
	}

	// ---- 5. Mag-Mines

	static boolean magMines(ServerPlayer p, IronManSuit suit) {
		if (!ready(p, suit, W_MINES, MINE_ENERGY)) {
			return false;
		}
		spend(p, suit, W_MINES, MINE_COOLDOWN_TICKS, MINE_ENERGY);
		Vec3 look = p.getLookAngle().normalize();
		Vec3 right = EraOneMk34Access.rightOf(p, look);
		Vec3 from = EraOneMk34Access.palm(p);
		long now = p.level().getGameTime();
		for (int i = 0; i < MINE_COUNT; i++) {
			double off = (i - (MINE_COUNT - 1) / 2.0) * 0.18;
			Vec3 v = look.add(right.scale(off)).add(0, 0.18, 0).normalize().scale(MINE_THROW_SPEED);
			MINES.add(new Mine(p.getUUID(), p.level().dimension(), from, v, now));
		}
		EraOneMk34Access.pose(p, IronManAbilityFx.MK8S_THROW, IronManAbilityFx.MK8S_THROW_TICKS);
		EraOneMk34Access.sound(p, SoundEvents.SNOWBALL_THROW, 0.8f, 0.6f);
		EraOneMk34Access.sound(p, IronManSounds.SERVO, 0.6f, 1.4f);
		return true;
	}

	/** Gametests: a mine already stuck at {@code at} (its fuse running from now). */
	public static void placeMineForTests(ServerPlayer owner, Vec3 at) {
		Mine m = new Mine(owner.getUUID(), owner.level().dimension(), at, Vec3.ZERO, owner.level().getGameTime());
		m.stuckAt = owner.level().getGameTime();
		MINES.add(m);
	}

	/** Gametests: mines out for this player. */
	public static int minesOut(ServerPlayer p) {
		int n = 0;
		for (Mine m : MINES) {
			if (m.owner.equals(p.getUUID())) {
				n++;
			}
		}
		return n;
	}

	private static void tickMines(MinecraftServer server) {
		Iterator<Mine> it = MINES.iterator();
		while (it.hasNext()) {
			Mine m = it.next();
			ServerLevel level = server.getLevel(m.dim);
			ServerPlayer owner = server.getPlayerList().getPlayer(m.owner);
			if (level == null || owner == null || owner.level() != level || stepMine(level, owner, m)) {
				it.remove();
			}
		}
	}

	/** One tick of a mine; true = gone (exploded). */
	static boolean stepMine(ServerLevel level, ServerPlayer owner, Mine m) {
		long now = level.getGameTime();
		if (m.stuckAt < 0) {
			Vec3 from = m.pos;
			Vec3 to = from.add(m.vel);
			BlockHitResult wall = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, owner));
			Vec3 stop = wall.getType() == HitResult.Type.MISS ? to : wall.getLocation();
			EntityHitResult eh = net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(level, owner, from, stop,
					new AABB(from, stop).inflate(1.0), e -> e instanceof LivingEntity le && le.isAlive() && e != owner && HeroTargets.canHarm(owner, e),
					0.3f);
			if (eh != null) {
				m.stuckAt = now;
				m.stuckTo = eh.getEntity().getUUID();
				m.stuckOffset = eh.getLocation().subtract(eh.getEntity().position());
				m.pos = eh.getLocation();
				EraOneMk34Access.soundAt(level, m.pos, SoundEvents.CHAIN_PLACE, 0.8f, 1.6f);
			} else if (wall.getType() != HitResult.Type.MISS) {
				m.stuckAt = now;
				m.pos = stop.subtract(m.vel.normalize().scale(0.05));
				EraOneMk34Access.soundAt(level, m.pos, SoundEvents.CHAIN_PLACE, 0.8f, 1.6f);
			} else {
				m.pos = stop;
				m.vel = m.vel.scale(0.98).subtract(0, MINE_GRAVITY, 0);
			}
		} else if (m.stuckTo != null) {
			Entity host = level.getEntity(m.stuckTo);
			if (host != null && host.isAlive()) {
				m.pos = host.position().add(m.stuckOffset);
			}
		}
		boolean blink = m.stuckAt >= 0 ? (now - m.stuckAt) % (now - m.stuckAt > MINE_FUSE_TICKS * 3 / 4 ? 2 : 6) == 0 : now % 3 == 0;
		if (blink) {
			level.sendParticles(MINE_RED, m.pos.x, m.pos.y, m.pos.z, 1, 0.0, 0.0, 0.0, 0.0);
		}
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, m.pos.x, m.pos.y, m.pos.z, 1, 0.02, 0.02, 0.02, 0.0);
		boolean due = m.stuckAt >= 0 ? now - m.stuckAt >= MINE_FUSE_TICKS : now - m.born >= MINE_MAX_LIFE_TICKS;
		if (!due && now - m.born < MINE_MAX_LIFE_TICKS) {
			return false;
		}
		for (LivingEntity e : EraOneMk34Access.around(owner, m.pos, MINE_RADIUS)) {
			EraOneMk34Access.hit(owner, e, MINE_DAMAGE);
			EraOneMk34Access.shove(e, m.pos, 0.5, 0.3);
		}
		level.sendParticles(ParticleTypes.EXPLOSION, m.pos.x, m.pos.y, m.pos.z, 1, 0, 0, 0, 0);
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, m.pos.x, m.pos.y, m.pos.z, 14, 0.4, 0.4, 0.4, 0.2);
		EraOneMk34Access.soundAt(level, m.pos, SoundEvents.GENERIC_EXPLODE.value(), 0.9f, 1.4f);
		return true;
	}

	// ---- 6. Satellite Drone

	static boolean drone(ServerPlayer p, IronManSuit suit, S s) {
		if (!ready(p, suit, W_DRONE, DRONE_ENERGY)) {
			return false;
		}
		spend(p, suit, W_DRONE, DRONE_COOLDOWN_TICKS, DRONE_ENERGY);
		long now = p.level().getGameTime();
		s.droneUntil = now + DRONE_TICKS;
		s.droneLastShot = now;
		syncKey(p, DRONE_KEY, s.droneUntil);
		Vec3 at = dronePos(p, now);
		EraOneMk34Access.level(p).sendParticles(ParticleTypes.FLASH, at.x, at.y, at.z, 1, 0, 0, 0, 0);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK8S_SKY, IronManAbilityFx.MK8S_SKY_TICKS);
		EraOneMk34Access.sound(p, SoundEvents.BEACON_ACTIVATE, 0.8f, 1.9f);
		return true;
	}

	/** Where the drone is at {@code time} (either side -- the client draws it at the same spot). */
	public static Vec3 dronePos(Player p, double time) {
		double a = time * DRONE_ORBIT_SPEED;
		return p.position().add(Math.cos(a) * DRONE_ORBIT_RADIUS, DRONE_ORBIT_HEIGHT + Math.sin(time * 0.07) * 0.15, Math.sin(a) * DRONE_ORBIT_RADIUS);
	}

	/** Either side: is the drone up (synced)? */
	public static boolean droneUp(Player p, long now) {
		TonyStarkState st = p.getAttachedOrElse(ModAttachments.TONY_STARK_STATE, null);
		return wearing(p) && flag(st, DRONE_KEY) > now;
	}

	/** HUD: the drone's remaining ticks (synced). */
	public static long droneLeft(TonyStarkState state, long now) {
		return Math.max(0L, flag(state, DRONE_KEY) - now);
	}

	/** What the drone shoots: what its owner hit within {@link #DRONE_TARGET_MEMORY_TICKS}, alive, harmable, within range. */
	static LivingEntity droneTarget(ServerPlayer p) {
		LivingEntity t = p.getLastHurtMob();
		if (t == null || !t.isAlive() || p.tickCount - p.getLastHurtMobTimestamp() > DRONE_TARGET_MEMORY_TICKS || !HeroTargets.canHarm(p, t)
				|| t.distanceTo(p) > DRONE_RANGE) {
			return null;
		}
		return t;
	}

	private static void tickDrone(ServerPlayer p, S s, long now) {
		if (now >= s.droneUntil) {
			s.droneUntil = 0L;
			syncKey(p, DRONE_KEY, null);
			return;
		}
		Vec3 at = dronePos(p, now);
		ServerLevel level = EraOneMk34Access.level(p);
		if (now % 4 == 0) {
			level.sendParticles(GOLD_SMALL, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
		}
		if (now - s.droneLastShot < DRONE_FIRE_EVERY) {
			return;
		}
		LivingEntity t = droneTarget(p);
		if (t == null) {
			return;
		}
		s.droneLastShot = now;
		Vec3 c = EraOneMk34Access.centre(t);
		EraOneMk34Access.hit(p, t, DRONE_DAMAGE);
		EraOneMk34Access.broadcastBeam(p, at, c, BEAM_DRONE);
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 6, 0.2, 0.2, 0.2, 0.05);
		EraOneMk34Access.soundAt(level, at, IronManSounds.REPULSOR_ZAP, 0.5f, 1.8f);
	}

	// ---- 7. Flares

	static boolean flares(ServerPlayer p, IronManSuit suit) {
		if (!ready(p, suit, W_FLARES, FLARES_ENERGY)) {
			return false;
		}
		spend(p, suit, W_FLARES, FLARES_COOLDOWN_TICKS, FLARES_ENERGY);
		long now = p.level().getGameTime();
		Vec3 look = new Vec3(p.getLookAngle().x, 0, p.getLookAngle().z);
		look = look.lengthSqr() < 1.0e-4 ? EraOneMk1Moves.flatLook(p) : look.normalize();
		Vec3 right = look.cross(new Vec3(0, 1, 0)).normalize();
		Vec3 base = p.position().add(0, 1.2, 0);
		for (int i = 0; i < FLARE_COUNT; i++) {
			double side = (i % 2 == 0 ? 1 : -1) * (0.35 + 0.15 * (i / 2));
			Vec3 v = look.scale(-0.35).add(right.scale(side)).add(0, 0.35 + 0.05 * i, 0);
			FLARES.add(new Flare(p.getUUID(), p.level().dimension(), base, v, now + FLARE_LIFE_TICKS));
		}
		ServerLevel level = EraOneMk34Access.level(p);
		for (LivingEntity e : EraOneMk34Access.around(p, base, FLARE_BLIND_RADIUS)) {
			e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, FLARES_BLIND_TICKS, 0), p);
			if (e instanceof Mob m && !EraOneMk5Moves.boss(m) && m.getTarget() == p) {
				m.setTarget(null);
			}
		}
		level.sendParticles(ParticleTypes.FLASH, base.x, base.y, base.z, 1, 0, 0, 0, 0);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK8S_FLARES, IronManAbilityFx.MK8S_FLARES_TICKS);
		EraOneMk34Access.sound(p, IronManSounds.FLARE_LAUNCH, 1.0f, 1.0f);
		EraOneMk34Access.sound(p, IronManSounds.FLARE_CRACKLE, 0.8f, 1.1f);
		pullProjectiles(p, now); // the first pull at once
		return true;
	}

	/** Is {@code e} a homing projectile the flares can decoy (shulker bullets, the mod's homing missiles / bolts / darts)? */
	public static boolean homing(Entity e) {
		if (e instanceof ShulkerBullet || e instanceof IronManMissileEntity) {
			return true;
		}
		String n = e.getClass().getSimpleName();
		return HOMING_CLASSES.contains(n);
	}

	private static final Set<String> HOMING_CLASSES = Set.of("BehemothFireballEntity", "ParademonBoltEntity", "OmegaBeamEntity",
			"CrescentDartEntity");

	/** Every homing projectile coming for {@code p} (not its own or a squadmate's) is pulled onto the nearest live flare. */
	static int pullProjectiles(ServerPlayer p, long now) {
		List<Flare> mine = new ArrayList<>();
		for (Flare f : FLARES) {
			if (f.owner.equals(p.getUUID()) && f.until > now && f.dim.equals(p.level().dimension())) {
				mine.add(f);
			}
		}
		if (mine.isEmpty()) {
			return 0;
		}
		int n = 0;
		ServerLevel level = EraOneMk34Access.level(p);
		for (Entity e : level.getEntities((Entity) null, p.getBoundingBox().inflate(FLARE_CAPTURE_RADIUS), e -> homing(e) && e.isAlive())) {
			Entity owner = e instanceof Projectile pr ? pr.getOwner() : null;
			if (owner == p || owner != null && !HeroTargets.canHarm(p, owner) && !(owner instanceof Mob)) {
				continue; // your own (or a squadmate's) projectile
			}
			Flare best = null;
			double bestD = Double.MAX_VALUE;
			for (Flare f : mine) {
				double d = f.pos.distanceToSqr(e.position());
				if (d < bestD) {
					bestD = d;
					best = f;
				}
			}
			n++;
			Vec3 to = best.pos.subtract(e.position());
			double len = to.length();
			if (len <= 1.0) {
				Vec3 at = e.position();
				e.discard();
				level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 1, 0, 0, 0, 0);
				level.sendParticles(ParticleTypes.FIREWORK, at.x, at.y, at.z, 10, 0.2, 0.2, 0.2, 0.1);
				EraOneMk34Access.soundAt(level, at, IronManSounds.FLARE_HIT, 0.8f, 1.2f);
				continue;
			}
			Vec3 step = to.scale(Math.min(len, Math.max(FLARE_PULL_SPEED, e.getDeltaMovement().length())) / len);
			e.setPos(e.getX() + step.x, e.getY() + step.y, e.getZ() + step.z);
			e.setDeltaMovement(step);
			e.hurtMarked = true;
			e.hasImpulse = true;
		}
		return n;
	}

	private static void tickFlares(MinecraftServer server) {
		Iterator<Flare> it = FLARES.iterator();
		while (it.hasNext()) {
			Flare f = it.next();
			ServerLevel level = server.getLevel(f.dim);
			if (level == null || level.getGameTime() >= f.until) {
				it.remove();
				continue;
			}
			f.pos = f.pos.add(f.vel);
			f.vel = new Vec3(f.vel.x * 0.9, Math.max(-0.08, f.vel.y - 0.04), f.vel.z * 0.9);
			level.sendParticles(ParticleTypes.FLAME, f.pos.x, f.pos.y, f.pos.z, 2, 0.04, 0.04, 0.04, 0.0);
			level.sendParticles(ParticleTypes.FIREWORK, f.pos.x, f.pos.y, f.pos.z, 1, 0.05, 0.05, 0.05, 0.01);
			level.sendParticles(ParticleTypes.SMOKE, f.pos.x, f.pos.y, f.pos.z, 1, 0.02, 0.02, 0.02, 0.0);
		}
	}

	/** Gametests: live flares for this player. */
	public static int flaresOut(ServerPlayer p) {
		int n = 0;
		for (Flare f : FLARES) {
			if (f.owner.equals(p.getUUID())) {
				n++;
			}
		}
		return n;
	}

	// ---- Shift+Z: Solar Supernova (ULTIMATE)

	/** The Supernova's damage: {@link #SUPERNOVA_DAMAGE}, x{@link #SUPERNOVA_SUN_MULTIPLIER} in sunlight. */
	public static float supernovaDamage(boolean sun) {
		return sun ? SUPERNOVA_DAMAGE * SUPERNOVA_SUN_MULTIPLIER : SUPERNOVA_DAMAGE;
	}

	/**
	 * Shift+Z (HOLD): the press starts the charge (you hover, glowing gold); a release after {@link #SUPERNOVA_CHARGE_TICKS} (or holding
	 * for {@link #SUPERNOVA_MAX_HOLD_TICKS}) sets it off -- paid and cooled down here; let go sooner and it fizzles, free.
	 */
	private static boolean supernovaKey(ServerPlayer p, IronManSuit suit, boolean pressed) {
		S s = state(p);
		long now = p.level().getGameTime();
		if (pressed) {
			if (s.nova || !TonyStark.abilityReady(p, SUIT, SUPERNOVA_ID) || !IronManEraOne.canPayAmount(p, suit, SUPERNOVA_ENERGY)) {
				return false;
			}
			s.nova = true;
			s.novaStart = now;
			syncKey(p, NOVA_KEY, now);
			EraOneMk34Access.sound(p, SoundEvents.BEACON_ACTIVATE, 1.0f, 0.6f);
			EraOneMk34Access.sound(p, IronManSounds.SURGE, 0.8f, 1.2f);
			return false;
		}
		if (!s.nova) {
			return false;
		}
		if (now - s.novaStart >= SUPERNOVA_CHARGE_TICKS) {
			releaseSupernova(p, suit, s);
		} else {
			cancelSupernova(p, s);
		}
		return false;
	}

	private static void cancelSupernova(ServerPlayer p, S s) {
		if (!s.nova) {
			return;
		}
		s.nova = false;
		syncKey(p, NOVA_KEY, null);
		EraOneMk34Access.sound(p, SoundEvents.BEACON_DEACTIVATE, 0.7f, 1.4f);
	}

	private static void tickSupernova(ServerPlayer p, S s, long now) {
		long held = now - s.novaStart;
		// hover in place, glowing brighter
		p.setDeltaMovement(0, 0, 0);
		p.hurtMarked = true;
		p.resetFallDistance();
		IronManAbilityFx.hold(p, held >= SUPERNOVA_CHARGE_TICKS ? IronManAbilityFx.MK8S_NOVA_READY : IronManAbilityFx.MK8S_NOVA_CHARGE);
		ServerLevel level = EraOneMk34Access.level(p);
		Vec3 c = EraOneMk34Access.chest(p);
		float k = Math.min(1f, held / (float) SUPERNOVA_CHARGE_TICKS);
		if (held % 2 == 0) {
			level.sendParticles(GOLD, c.x, c.y, c.z, 2 + (int) (k * 8), 0.5 + k, 0.7 + k, 0.5 + k, 0.0);
			EraOneMk34Access.ring(level, c, 0.6 + k * 1.4, ParticleTypes.END_ROD, 8 + (int) (k * 12));
		}
		if (held == SUPERNOVA_CHARGE_TICKS) {
			EraOneMk34Access.sound(p, IronManSounds.REPULSOR_READY, 1.0f, 0.8f);
		}
		if (held >= SUPERNOVA_MAX_HOLD_TICKS) {
			releaseSupernova(p, mk8(), s);
		}
	}

	/** The blast: {@link #supernovaDamage} to everything within {@link #SUPERNOVA_RADIUS}, thrown hard. */
	private static void releaseSupernova(ServerPlayer p, IronManSuit suit, S s) {
		s.nova = false;
		syncKey(p, NOVA_KEY, null);
		if (!IronManEraOne.canPayAmount(p, suit, SUPERNOVA_ENERGY)) {
			return;
		}
		cooldown(p, SUPERNOVA_ID, SUPERNOVA_COOLDOWN_TICKS);
		IronManEraOne.payAmount(p, suit, SUPERNOVA_ENERGY);
		boolean sun = inSunlight(p);
		float dmg = supernovaDamage(sun);
		ServerLevel level = EraOneMk34Access.level(p);
		Vec3 c = EraOneMk34Access.chest(p);
		for (LivingEntity e : EraOneMk34Access.around(p, c, SUPERNOVA_RADIUS)) {
			EraOneMk34Access.hit(p, e, dmg);
			EraOneMk34Access.shove(e, c, SUPERNOVA_KNOCK, SUPERNOVA_LIFT);
		}
		level.sendParticles(ParticleTypes.FLASH, c.x, c.y, c.z, 6, 1.0, 1.0, 1.0, 0);
		level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, c.x, c.y, c.z, 2, 0.5, 0.5, 0.5, 0);
		for (int i = 1; i <= 4; i++) {
			EraOneMk34Access.ring(level, c, SUPERNOVA_RADIUS * i / 4.0, ParticleTypes.END_ROD, 24 + i * 14);
			EraOneMk34Access.groundRing(level, p.position(), SUPERNOVA_RADIUS * i / 4.0, 20 + i * 10);
		}
		level.sendParticles(GOLD, c.x, c.y, c.z, 120, 3.0, 2.0, 3.0, 0.0);
		level.sendParticles(ParticleTypes.SONIC_BOOM, c.x, c.y, c.z, 1, 0, 0, 0, 0);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK8S_NOVA_BLAST, IronManAbilityFx.MK8S_NOVA_BLAST_TICKS);
		EraOneMk34Access.soundAt(level, c, SoundEvents.GENERIC_EXPLODE.value(), 2.0f, 0.5f);
		EraOneMk34Access.soundAt(level, c, SoundEvents.BEACON_DEACTIVATE, 1.5f, 0.5f);
		EraOneMk34Access.sound(p, IronManSounds.SURGE_END, 1.0f, 0.8f);
		say(p, "supernova", Math.round(dmg));
	}

	/** Gametests / HUD: is the Supernova charging (server)? */
	public static boolean novaCharging(ServerPlayer p) {
		S s = peek(p);
		return s != null && s.nova;
	}

	/** Either side: when the Supernova charge started (synced), or 0. */
	public static long novaSynced(TonyStarkState state) {
		return flag(state, NOVA_KEY);
	}

	/** Gametests: press Shift+Z, charge {@code ticks}, then let go. */
	public static void supernovaForTests(ServerPlayer p, int ticks) {
		IronManSuit suit = mk8();
		supernovaKey(p, suit, true);
		S s = state(p);
		long start = p.level().getGameTime();
		s.novaStart = start - ticks;
		supernovaKey(p, suit, false);
	}

	// ================================================================== V: Gravity Tether

	/** V: the shared Mk IV tractor beam under this suit's move id (latch / let go; per-second energy, cooldown from the release). */
	static boolean tetherKey(ServerPlayer p, IronManSuit suit) {
		boolean latched = EraOneMk4Moves.tractorKey(p, suit, TETHER_ID);
		if (latched) {
			EraOneMk34Access.pose(p, IronManAbilityFx.MK4_TRACTOR, 8);
			EraOneMk34Access.sound(p, SoundEvents.BEACON_POWER_SELECT, 0.8f, 0.5f);
		}
		return latched;
	}

	/** The zero-g look on whatever the tether holds: a slow ring of light and drifting motes round it. */
	private static void tickTetherLook(ServerPlayer p, long now) {
		Entity held = EraOneMk4Moves.tractorHeld(p);
		if (held == null || !TETHER_ID.equals(EraOneMk34State.tractorMoveOf(p))) {
			return;
		}
		held.resetFallDistance();
		if (held instanceof LivingEntity le && (now % 10 == 0 || !le.hasEffect(MobEffects.SLOW_FALLING))) {
			le.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 40, 0, false, false), p);
		}
		ServerLevel level = EraOneMk34Access.level(p);
		Vec3 c = held.position().add(0, held.getBbHeight() * 0.5, 0);
		if (now % 2 == 0) {
			double a = now * 0.3;
			double r = Math.max(0.6, held.getBbWidth() * 0.9);
			for (int i = 0; i < 3; i++) {
				double ang = a + i * Math.PI * 2 / 3;
				level.sendParticles(ParticleTypes.REVERSE_PORTAL, c.x + Math.cos(ang) * r, c.y + Math.sin(now * 0.2 + i) * 0.4, c.z + Math.sin(ang) * r,
						1, 0.0, 0.0, 0.0, 0.0);
			}
		}
		if (now % 6 == 0) {
			level.sendParticles(ParticleTypes.END_ROD, c.x, c.y, c.z, 2, held.getBbWidth() * 0.5, held.getBbHeight() * 0.4, held.getBbWidth() * 0.5, 0.005);
		}
	}

	// ================================================================== C: Zero-G Field (tap) / Reactor Overload (hold 1 s)

	/** The C key (the Era I pattern): the press marks the time; held 1 s = the overload; let go sooner = the Zero-G Field. */
	private static boolean zeroGOrOverload(ServerPlayer p, IronManSuit suit, IronManComicKit.Move m, boolean pressed) {
		S s = state(p);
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
			zeroGField(p, suit);
		}
		return false;
	}

	private static void cHoldTick(ServerPlayer p, S s, long now) {
		if (s.cOverloadDone) {
			return;
		}
		long held = now - s.cDownAt;
		if (held >= 4) {
			IronManAbilityFx.hold(p, IronManAbilityFx.MK8S_OVERLOAD_CHARGE);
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
			tryOverload(p, mk8());
		}
	}

	private static boolean tryOverload(ServerPlayer p, IronManSuit suit) {
		if (suit == null || !cooledDown(p, OVERLOAD_ID) || !IronManEraOne.canPayAmount(p, suit, OVERLOAD_ENERGY)) {
			return false;
		}
		EraOneMk1Moves.reactorOverload(p, suit, IronManComicKit.byId(ZERO_G_ID));
		cooldown(p, OVERLOAD_ID, OVERLOAD_COOLDOWN_TICKS);
		IronManEraOne.payAmount(p, suit, OVERLOAD_ENERGY);
		return true;
	}

	/** C tap: an {@link #ZERO_G_RADIUS}-block zero-gravity bubble round you for {@link #ZERO_G_TICKS}: mobs inside float helplessly. */
	static boolean zeroGField(ServerPlayer p, IronManSuit suit) {
		if (!cooledDown(p, ZERO_G_ID) || !IronManEraOne.canPayAmount(p, suit, ZERO_G_ENERGY)) {
			return false;
		}
		spendC(p, suit);
		Vec3 at = p.position();
		EraOneMk34Access.zeroG(p, at, ZERO_G_RADIUS, ZERO_G_TICKS);
		// lift them off the floor at once (the field keeps them up)
		for (LivingEntity e : EraOneMk34Access.around(p, at.add(0, 1.0, 0), ZERO_G_RADIUS)) {
			e.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 20, 0, false, false, true), p);
			e.setDeltaMovement(e.getDeltaMovement().add(0, 0.25, 0));
			e.hurtMarked = true;
		}
		ServerLevel level = EraOneMk34Access.level(p);
		EraOneMk34Access.ring(level, at.add(0, 1.0, 0), ZERO_G_RADIUS, ParticleTypes.REVERSE_PORTAL, 48);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK8S_ZERO_G, IronManAbilityFx.MK8S_ZERO_G_TICKS);
		EraOneMk34Access.soundAt(level, at, SoundEvents.BEACON_ACTIVATE, 1.0f, 0.5f);
		EraOneMk34Access.sound(p, SoundEvents.ENDER_EYE_LAUNCH, 0.8f, 0.5f);
		return true;
	}

	private static void spendC(ServerPlayer p, IronManSuit suit) {
		cooldown(p, ZERO_G_ID, ZERO_G_COOLDOWN_TICKS);
		IronManEraOne.payAmount(p, suit, ZERO_G_ENERGY);
	}

	/** Gametests: C as a tap ({@code holdTicks} under 20) or a hold, released now. True when either went off. */
	public static boolean cKeyForTests(ServerPlayer p, int holdTicks) {
		S s = state(p);
		s.cHeld = false;
		s.cOverloadDone = false;
		return holdTicks >= OVERLOAD_HOLD_TICKS ? tryOverload(p, mk8()) : zeroGField(p, mk8());
	}

	// ================================================================== tick

	private static void serverTick(MinecraftServer server) {
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (wearing(p) && !PLAYERS.containsKey(p.getUUID())) {
				state(p);
			}
		}
		if (!PLAYERS.isEmpty()) {
			Iterator<Map.Entry<UUID, S>> it = PLAYERS.entrySet().iterator();
			while (it.hasNext()) {
				Map.Entry<UUID, S> e = it.next();
				ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
				if (p == null) {
					it.remove();
					continue;
				}
				tickPlayer(p, e.getValue());
			}
		}
		if (!MINES.isEmpty()) {
			tickMines(server);
		}
		if (!STRIKES.isEmpty()) {
			tickStrikes(server);
		}
		if (!FLARES.isEmpty()) {
			tickFlares(server);
			for (ServerPlayer p : server.getPlayerList().getPlayers()) {
				if (flaresOut(p) > 0) {
					pullProjectiles(p, p.level().getGameTime());
				}
			}
		}
		if (!CHILLED.isEmpty()) {
			tickChilled(server);
		}
	}

	static void tickPlayer(ServerPlayer p, S s) {
		long now = p.level().getGameTime();
		if (wearing(p)) {
			lifeSupportTick(p);
			if (flag(TonyStark.state(p), LEGACY_BOOST_KEY) != 0L) {
				syncKey(p, LEGACY_BOOST_KEY, null); // the retired Flight Boost toggle's synced flag on an old save
			}
		}
		if (!working(p)) {
			EraOneMk4Moves.tickTractorForSuit(p, SUIT, false);
			stopLance(p, s);
			stopUnibeam(p, s);
			stopCoolant(p, s);
			cancelSupernova(p, s);
			if (s.cannon) {
				s.cannon = false;
				syncKey(p, CANNON_KEY, null);
			}
			if (s.droneUntil > 0L) {
				s.droneUntil = 0L;
				syncKey(p, DRONE_KEY, null);
			}
			s.cHeld = false;
			s.dashLeft = 0;
			s.diving = false;
			return;
		}
		if (s.lance) {
			tickLance(p, s, now);
		}
		if (s.unibeam) {
			tickUnibeam(p, s, now);
		}
		if (s.nova) {
			tickSupernova(p, s, now);
		}
		if (s.cannon) {
			tickCannon(p, s, now);
		}
		if (s.coolant) {
			tickCoolant(p, s, now);
		}
		if (s.droneUntil > 0L) {
			tickDrone(p, s, now);
		}
		EraOneMk4Moves.tickTractorForSuit(p, SUIT, true); // the shared Mk IV beam, latched by the Gravity Tether
		tickTetherLook(p, now);
		if (s.dashLeft > 0) {
			tickDash(p, s);
		}
		if (s.diving) {
			tickDive(p, s, now);
		}
		if (s.cHeld) {
			cHoldTick(p, s, now);
		}
	}

	/** Gametests: one tick of this player's Mk VIII state now. */
	public static void tickForTests(ServerPlayer p) {
		tickPlayer(p, state(p));
	}

	/** Gametests: run the weapons' world state (mines, strikes, flares, chilled mobs) {@code ticks} times. */
	public static void tickWorldForTests(MinecraftServer server, int ticks) {
		for (int i = 0; i < ticks; i++) {
			tickMines(server);
			tickStrikes(server);
			tickFlares(server);
			tickChilled(server);
		}
	}

	/** Gametests: press (or release) Z on the equipped weapon. */
	public static void weaponKeyForTests(ServerPlayer p, boolean pressed) {
		weaponKey(p, mk8(), pressed);
	}

	/** Gametests: press G, run the Unibeam {@code ticks} server ticks, then let go. */
	public static boolean unibeamForTests(ServerPlayer p, int ticks) {
		IronManSuit suit = mk8();
		if (!IronManEraOne.canPayAmount(p, suit, UNIBEAM_ENERGY)) {
			return false;
		}
		unibeamKey(p, suit, true);
		S s = state(p);
		long start = p.level().getGameTime();
		s.unibeamStart = start;
		for (int i = 0; i < ticks && s.unibeam; i++) {
			tickUnibeam(p, s, start + i);
		}
		unibeamKey(p, suit, false);
		return true;
	}

	/** Gametests: hold Shift+R for {@code ticks} server ticks (the press is the router's job: no energy here), then let go. */
	public static void lanceForTests(ServerPlayer p, int ticks) {
		lanceKey(p, true);
		S s = state(p);
		long start = p.level().getGameTime();
		s.lanceStart = start;
		for (int i = 0; i < ticks && s.lance; i++) {
			tickLance(p, s, start + i);
		}
		lanceKey(p, false);
	}

	/** Gametests: spray {@code ticks} server ticks of Coolant (from a fresh press), then let go. */
	public static void coolantForTests(ServerPlayer p, int ticks) {
		S s = state(p);
		coolantKey(p, mk8(), s, true);
		long start = p.level().getGameTime();
		s.coolantStart = start;
		for (int i = 0; i < ticks && s.coolant; i++) {
			tickCoolant(p, s, start + i);
		}
	}

	/** Gametests: the drone's next bolt, as if {@link #DRONE_FIRE_EVERY} ticks had passed. */
	public static void droneShotForTests(ServerPlayer p) {
		S s = state(p);
		long now = p.level().getGameTime();
		s.droneLastShot = now - DRONE_FIRE_EVERY;
		if (s.droneUntil <= now) {
			s.droneUntil = now + DRONE_TICKS;
		}
		tickDrone(p, s, now);
	}

	/** Gametests: reset this player's Mk VIII state (weapon pick back to the missiles). */
	public static void resetForTests(ServerPlayer p) {
		S s = state(p);
		stopLance(p, s);
		stopUnibeam(p, s);
		stopCoolant(p, s);
		cancelSupernova(p, s);
		s.cannon = false;
		s.droneUntil = 0L;
		syncKey(p, CANNON_KEY, null);
		syncKey(p, DRONE_KEY, null);
		syncKey(p, WEAPON_PICK_KEY, null);
	}

	/** Stop every running thing for a player (gametests). */
	public static void shutDownForTests(ServerPlayer p) {
		forget(p.getUUID());
	}

	/** Lang key tail for the HUD Z tag of a weapon ({@code missiles}, {@code orbital}...). */
	public static String weaponTag(String weapon) {
		return switch (weapon) {
			case W_ORBITAL -> "orbital";
			case W_CANNON -> "cannon";
			case W_COOLANT -> "coolant";
			case W_MINES -> "mines";
			case W_DRONE -> "drone";
			case W_FLARES -> "flares";
			default -> "missiles";
		};
	}

	/** Gametests: the pulled-projectile pass now (returns how many were pulled). */
	public static int pullForTests(ServerPlayer p) {
		return pullProjectiles(p, p.level().getGameTime());
	}

	// ================================================================== v0.17.7 (user): Sentry Mode (SentryShiftC)

	/** The Mk VIII sentry: a Repulsor Blast every this many ticks; a Solar Lance shot at a target past {@link #SENTRY_LANCE_MIN_RANGE} every this many. */
	public static final int SENTRY_REPULSOR_TICKS = 30;
	public static final int SENTRY_LANCE_TICKS = 60;
	public static final double SENTRY_LANCE_MIN_RANGE = 6.0;
	/** A sentry lance shot lands this many of the held lance's damage ticks at once ({@link #lanceDamage}: 2 x 10, 2 x 15 in sunlight). */
	public static final int SENTRY_LANCE_HITS = 2;

	/** The sentry's Repulsor Blast: {@link #REPULSOR_DAMAGE} to {@code t}, shoved (credited to the owner). Public for the tests. */
	public static void sentryRepulsor(ServerPlayer owner, Vec3 origin, LivingEntity t) {
		Vec3 end = EraOneMk34Access.centre(t);
		if (EraOneMk34Access.hit(owner, t, REPULSOR_DAMAGE)) {
			EraOneMk34Access.shove(t, origin, REPULSOR_KNOCK, 0.2);
		}
		owner.serverLevel().sendParticles(ParticleTypes.ELECTRIC_SPARK, end.x, end.y, end.z, 10, 0.3, 0.3, 0.3, 0.05);
	}

	/** Is {@code at} in sunlight (day, no rain, open sky) -- the sentry's own Solar Cells. */
	public static boolean sunAt(Level level, Vec3 at) {
		if (sunOverride != null) {
			return sunOverride;
		}
		if (!level.dimensionType().hasSkyLight() || level.dimensionType().hasFixedTime() || !level.isDay() || level.isRaining()) {
			return false;
		}
		return level.canSeeSky(BlockPos.containing(at));
	}

	/** The sentry lance's damage to each thing on its line: {@link #SENTRY_LANCE_HITS} x {@link #lanceDamage}. */
	public static float sentryLanceDamage(boolean sun) {
		return SENTRY_LANCE_HITS * lanceDamage(sun);
	}

	/**
	 * The sentry's Solar Lance shot: a thin gold beam from {@code origin} at {@code t}, out to {@link #LANCE_RANGE} or the first wall,
	 * piercing everything harmable on it for {@link #sentryLanceDamage} (sunlight at the sentry). A one-tick shot (a bolt, not a held beam, so it never
	 * enters a beam clash), drawn as the lance (beam kind {@link #BEAM_LANCE}). Returns how many it hit. Public for the tests.
	 */
	public static int sentryLance(ServerPlayer owner, net.minecraft.world.entity.Entity sentry, Vec3 origin, LivingEntity t) {
		Vec3 dir = EraOneMk34Access.centre(t).subtract(origin).normalize();
		double len = EraOneMk34Access.wallDistance(owner, origin, dir, LANCE_RANGE);
		Vec3 end = origin.add(dir.scale(len));
		EraOneMk34Access.broadcastBeam(owner, origin, end, BEAM_LANCE);
		float dmg = sentryLanceDamage(sunAt(sentry.level(), sentry.getEyePosition()));
		int n = 0;
		ServerLevel level = owner.serverLevel();
		for (LivingEntity e : EraOneMk34Access.along(owner, origin, end, LANCE_WIDTH)) {
			if (e == sentry) {
				continue;
			}
			EraOneMk34Access.hit(owner, e, dmg);
			Vec3 c = EraOneMk34Access.centre(e);
			level.sendParticles(GOLD_SMALL, c.x, c.y, c.z, 6, 0.15, 0.2, 0.15, 0.0);
			n++;
		}
		level.sendParticles(GOLD, end.x, end.y, end.z, 4, 0.08, 0.08, 0.08, 0.0);
		return n;
	}
}
