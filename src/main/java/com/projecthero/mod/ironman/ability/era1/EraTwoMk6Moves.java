package com.projecthero.mod.ironman.ability.era1;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.hero.power.AbilityHelpers;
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
import com.projecthero.mod.ironman.data.TonyStarkState;
import com.projecthero.mod.ironman.entity.IronManMissileEntity;
import com.projecthero.mod.ironman.suit.IronManSuit;
import com.projecthero.mod.ironman.suit.IronManSuits;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 (user-approved) Era II: the Mk VI SUITCASE moveset ({@code mark_2}, ids {@code e2mk6_*}) -- an upgraded Mk III: the main
 * weapons have NO cooldown (they cost energy instead, with a tiny fire-rate floor against macro spam), the reactor regenerates
 * faster to feed them, and the flight is quicker with a double-tap-sprint Flight Boost.
 * <pre>
 *   R          Repulsor Blast           14, cd 0.3 s, 6 energy a shot, alternating hands
 *   Shift+R    Charged Repulsor Blast   hold: 1 s charge -> 14 + 14 (right palm, then the left 4 ticks later on the same targets),
 *                                       pierces 2; cd 3 s
 *   G          Wrist Lasers             hold: twin wrist lasers along the aim, 6 every 0.25 s, no cooldown, 8 energy a second (BeamClash)
 *   Shift+G    Laser Slice              20 to everything in a 120-degree arc within 6; cd 6 s
 *   Z          Unibeam                  hold: the chest beam, 14 every 0.25 s, pierces, no cooldown, 25 energy a second (BeamClash);
 *                                       held 6 s it OVERHEATS: forced stop, a heat vent, locked out 5 s (a Meter heat bar on the HUD)
 *   Shift+Z    Repulsor Overcharge      ULTIMATE: 60 to everything within 8, then 6 s of x2 damage on all your weapons; cd 90 s
 *   X          Jet Dash                 a plain dash along the aim (ground: a 10-block burst, air: a 1.6 b/t kick); cd 2 s -- the
 *                                       flight boost is the double-tap sprint only
 *   Shift+X    Repulsor Vault           a repulsor-propelled sidestep (0.25 s of i-frames) that leaves a charged repulsor burst where
 *                                       you stood: 0.4 s later it goes off, 12 to everything within 3 (never you); cd 4 s
 *   V          Mini Rockets             4 homing shoulder rockets x 8 (marked targets first), no cooldown, 12 energy (10-tick floor)
 *   Shift+V    Targeting System         marks every enemy within 32 for 8 s (private outlines); rockets and repulsors home on them; cd 12 s
 *   C          Turbo Ram                tap: 20, a harder, faster Mk III ram; cd 5 s
 *   hold C     Reactor Overload         held 1 s: the next hit x2 (the shared overload); cd 20 s
 *   Shift+hold C  picker: Sentry Mode (the Mk VII's powered Stay / Defense / Follow sentry, IronManSentryEntity) or Suitcase (the
 *              Mk III / Mk V attache fold, EraOneAttache) -- client IronManMk5CPicker, choice here ({@link #choose})
 *   Flight     15 b/s cruise, 35 sprinting (the Mk IV's underwater numbers), quicker pick-up; double-tap sprint while sprint-flying =
 *              the Flight Boost (55 b/s, no time limit, 10 energy a second, ends with the sprint flight)
 * </pre>
 * Suit look (v0.17.7 Mk VI round, user asked for it explicitly): the PlanetMinecraft skin "Iron Man Model 25 - Pentagon Armor",
 * https://www.planetminecraft.com/skin/iron-man-model-25-pentagon-armor/ (built by scratchpad/v0177/make_im_suits.js into
 * textures/armor/mark_2.png; borrowed skins ship publicly).
 * Every number the user sets is a named constant here ({@link IronManComicKit} and {@link IronManSuits} read them). Running state is
 * this class's own map ({@link #clearSessionState} from {@code ServerStateReset}, per player on logout); it holds UUIDs and numbers
 * only, never worlds or entities.
 */
public final class EraTwoMk6Moves {
	public static final String SUIT = "mark_2";

	// ------------------------------------------------------------------ passives
	/** v0.17.7 Mk VI round (user): flight on par with the Mk IV underwater -- 15 cruise, 35 sprinting (the Mk III flies 15 / 30). */
	public static final double FLIGHT_CRUISE_BPS = 15.0;
	public static final double FLIGHT_SPRINT_BPS = 35.0;
	/** Flight pick-up (the suit's flight acceleration; the Mk III's is 0.08): quicker take-off, tighter turns. */
	public static final float FLIGHT_ACCELERATION = 0.11f;
	/** Reactor: 1400, +6 a second (the old Mk VI regen was 2.5) to feed the no-cooldown weapons. */
	public static final float ENERGY_CAPACITY = 1400f;
	public static final float ENERGY_REGEN_PER_SECOND = 6f;
	/** Melee 8 (MeleeBonus, IronManSuits). */
	public static final float MELEE = 8f;

	// ------------------------------------------------------------------ Flight Boost (double-tap sprint while sprint-flying)
	/** v0.17.7 Mk VI round (user): the boost flies at 55 b/s (the Mk IV's Hydro Boost; the Mk III's boost is 45). */
	public static final double BOOST_BPS = 55.0;
	/** The boost's top speed: sprint flight x this (35 x 55/35 = 55 b/s). */
	public static final double BOOST_MULTIPLIER = BOOST_BPS / FLIGHT_SPRINT_BPS;
	/** What the boosted flight drains a second instead of the sprint-flight 4. */
	public static final float BOOST_ENERGY_PER_SECOND = 10f;
	/** Two presses of the sprint key within this many ticks (client). */
	public static final int BOOST_DOUBLE_TAP_TICKS = 7;
	/** Synced ({@code abilityReadyAt}, {@code mark_2/<key>} = {@link Long#MAX_VALUE}) while the boost is on. */
	public static final String BOOST_KEY = "e2mk6_flight_boost";

	// ------------------------------------------------------------------ R: Repulsor Blast / Charged Repulsor Blast
	public static final String REPULSOR_ID = "e2mk6_repulsor";
	public static final float REPULSOR_DAMAGE = 14f;
	public static final float REPULSOR_ENERGY = 6f;
	/** v0.17.7 Mk VI round (user): a 0.3 s cooldown (the kit's, shown on the HUD). */
	public static final int REPULSOR_COOLDOWN_TICKS = 15; // v0.17.7 (user): 0.75 s for the Mk VI and up
	/** The same 0.3 s as a fire-rate floor in the move code (a shot fired outside the router still can't come faster). */
	public static final int REPULSOR_MIN_INTERVAL_TICKS = REPULSOR_COOLDOWN_TICKS;
	public static final double REPULSOR_RANGE = 40.0;
	public static final double REPULSOR_WIDTH = 0.6;
	public static final double REPULSOR_KNOCK = 0.9;
	/** A marked target within this many degrees of the crosshair pulls repulsor shots onto it. */
	public static final double MARK_HOMING_DEG = 20.0;
	public static final String CHARGED_ID = "e2mk6_charged_repulsor";
	/** v0.17.7 Mk VI round (user): 28 in total as two hits of 14 -- the right palm's bolt now, the left palm's a moment later. */
	public static final float CHARGED_DAMAGE = 28f;
	public static final int CHARGED_HITS = 2;
	public static final int CHARGED_SECOND_DELAY_TICKS = 4;
	public static final int CHARGE_TICKS = 20;
	/** A hold this long fires by itself; let go before {@link #CHARGE_TICKS} = scaled down to half. */
	public static final int CHARGE_MAX_HOLD_TICKS = 60;
	public static final int CHARGED_PIERCE = 2;
	public static final double CHARGED_RANGE = 40.0;
	public static final double CHARGED_WIDTH = 0.6;
	public static final double CHARGED_KNOCK = 1.6;
	public static final int CHARGED_COOLDOWN_TICKS = 3 * 20;
	public static final float CHARGED_ENERGY = 20f;

	// ------------------------------------------------------------------ G: Wrist Lasers / Laser Slice
	public static final String LASERS_ID = "e2mk6_wrist_lasers";
	public static final float LASER_DAMAGE = 6f;
	public static final int LASER_PULSE_TICKS = 5;
	/** v0.17.7 Mk VI round (user: drain more): 8 a second (was 4). */
	public static final float LASER_ENERGY_PER_SECOND = 8f;
	public static final double LASER_RANGE = 28.0;
	public static final double LASER_WIDTH = 0.45;
	/** How far either side of the eye line each wrist sits. */
	public static final double LASER_WRIST_SPREAD = 0.4;
	public static final float LASER_CLASH_POWER = 0.9f;
	public static final int LASER_COLOUR = 0xFF3020;
	/** The held twin lasers' beam kind ({@code IronManBeamPayload}; drawn thin and red, hidden in a beam clash). */
	public static final int BEAM_LASER = 22;
	public static final String SLICE_ID = "e2mk6_laser_slice";
	public static final float SLICE_DAMAGE = 20f;
	public static final double SLICE_RADIUS = 6.0;
	public static final double SLICE_ARC_DEG = 120.0;
	public static final double SLICE_KNOCK = 0.8;
	public static final int SLICE_COOLDOWN_TICKS = 6 * 20;
	public static final float SLICE_ENERGY = 15f;

	// ------------------------------------------------------------------ Z: Unibeam / Repulsor Overcharge (ULTIMATE)
	public static final String UNIBEAM_ID = "e2mk6_unibeam";
	public static final float UNIBEAM_DAMAGE = 14f;
	public static final int UNIBEAM_PULSE_TICKS = 5;
	/** v0.17.7 Mk VI round (user: "increase its drain a lot"): 25 a second (was 10). */
	public static final float UNIBEAM_ENERGY_PER_SECOND = 25f;
	/** Held this long the Unibeam OVERHEATS: a forced stop, a heat vent and a {@link #UNIBEAM_LOCKOUT_TICKS} lockout. */
	public static final int UNIBEAM_MAX_HOLD_TICKS = 6 * 20;
	public static final int UNIBEAM_LOCKOUT_TICKS = 5 * 20;
	/** Synced ({@code abilityReadyAt}, {@code mark_2/<key>} = the tick it started) while it fires: the HUD's heat Meter. */
	public static final String UNIBEAM_HEAT_KEY = "e2mk6_unibeam_heat";
	/** The lockout's cooldown key (its own, so the HUD's Z box shows the vent timer). */
	public static final String UNIBEAM_LOCK_KEY = "e2mk6_unibeam_overheat";
	public static final double UNIBEAM_RANGE = 32.0;
	public static final double UNIBEAM_WIDTH = 1.0;
	public static final double UNIBEAM_KNOCK = 0.25;
	public static final float UNIBEAM_CLASH_POWER = 1.5f;
	public static final int UNIBEAM_COLOUR = 0xBFEFFF;
	public static final String OVERCHARGE_ID = "e2mk6_overcharge";
	public static final float OVERCHARGE_DAMAGE = 60f;
	public static final double OVERCHARGE_RADIUS = 8.0;
	public static final double OVERCHARGE_KNOCK = 1.8;
	/** After the blast: this long of x{@link #OVERCHARGE_MULTIPLIER} on every hit you deal. */
	public static final int OVERCHARGE_TICKS = 6 * 20;
	public static final float OVERCHARGE_MULTIPLIER = 2f;
	public static final int OVERCHARGE_COOLDOWN_TICKS = 90 * 20;
	public static final float OVERCHARGE_ENERGY = 50f;
	/** Synced ({@code abilityReadyAt}, {@code mark_2/<key>} = the tick it ends) for the HUD timer and the glow. */
	public static final String OVERCHARGE_KEY = "e2mk6_overcharge_until";

	// ------------------------------------------------------------------ X: Jet Dash / Repulsor Vault
	/** v0.17.7 Mk VI round (user: "X becomes a plain dash"): the id is kept so old bindings / cooldowns still resolve. */
	public static final String JET_BOOST_ID = "e2mk6_jet_boost";
	public static final double JET_BOOST_BLOCKS = 10.0;
	public static final int JET_BOOST_COOLDOWN_TICKS = 2 * 20;
	public static final float JET_BOOST_ENERGY = 8f;
	/** In the air / flying: a kick along the aim at this speed -- nothing else (no flight speed bonus: the boost is the double tap). */
	public static final double JET_DASH_AIR_SPEED = 1.6;
	/**
	 * v0.17.7 Mk VI round (user: "Shift+X becomes a combat movement ability, replacing Barrel Roll"; my design): the REPULSOR VAULT --
	 * both palms fire down and to the side, throwing you clear (a sidestep on the ground, a sideways kick in the air) with
	 * {@link #VAULT_IFRAME_TICKS} of i-frames, and the charge they leave where you stood goes off {@link #VAULT_BURST_DELAY_TICKS}
	 * later: {@link #VAULT_BURST_DAMAGE} to everything within {@link #VAULT_BURST_RADIUS} of that spot, knocked away (never you).
	 * Dodge out of a swarm and the swarm takes the hit.
	 */
	public static final String ROLL_ID = "e2mk6_repulsor_vault";
	/** In the air: thrown sideways at this speed (forward motion kept); on the ground a sidestep at the other with a small hop. */
	public static final double ROLL_AIR_SPEED = 1.4;
	public static final double ROLL_GROUND_SPEED = 1.1;
	public static final double ROLL_GROUND_HOP = 0.25;
	/** 0.25 s of i-frames from the start of the vault (nothing hurts you). */
	public static final int ROLL_IFRAME_TICKS = 5;
	public static final int ROLL_POSE_TICKS = 10;
	public static final int ROLL_COOLDOWN_TICKS = 4 * 20;
	public static final float ROLL_ENERGY = 12f;
	public static final int VAULT_BURST_DELAY_TICKS = 8;
	public static final float VAULT_BURST_DAMAGE = 12f;
	public static final double VAULT_BURST_RADIUS = 3.0;
	public static final double VAULT_BURST_KNOCK = 1.0;

	// ------------------------------------------------------------------ V: Mini Rockets / Targeting System
	public static final String ROCKETS_ID = "e2mk6_mini_rockets";
	public static final int ROCKET_COUNT = 4;
	public static final float ROCKET_DAMAGE = 8f;
	public static final float ROCKETS_ENERGY = 12f;
	/** No cooldown -- only this floor between volleys (10 ticks). */
	public static final int ROCKETS_MIN_INTERVAL_TICKS = 10;
	public static final double ROCKET_SPEED = 1.2;
	/** Unmarked targets: hostiles within this range inside this cone round the crosshair. */
	public static final double ROCKET_RANGE = 32.0;
	public static final double ROCKET_CONE_DEG = 25.0;
	public static final String TARGETING_ID = "e2mk6_targeting";
	public static final double TARGETING_RANGE = 32.0;
	public static final int TARGETING_MARK_TICKS = 8 * 20;
	public static final int TARGETING_COOLDOWN_TICKS = 12 * 20;
	public static final float TARGETING_ENERGY = 10f;
	/** Synced ({@code abilityReadyAt}) live mark count for the HUD. */
	public static final String MARKS_KEY = "e2mk6_marks";

	// ------------------------------------------------------------------ C: Turbo Ram (tap) / Reactor Overload (hold)
	public static final String RAM_ID = "e2mk6_turbo_ram";
	public static final String OVERLOAD_ID = "e2mk6_reactor_overload";
	public static final float TURBO_RAM_DAMAGE = 20f;
	public static final int TURBO_RAM_COOLDOWN_TICKS = 5 * 20;
	public static final float TURBO_RAM_ENERGY = 15f;
	public static final double TURBO_RAM_AIR_BLOCKS = 12.0;
	public static final double TURBO_RAM_GROUND_BLOCKS = 8.0;
	public static final double TURBO_RAM_SPEED = 1.6;
	public static final double TURBO_RAM_WIDTH = 1.3;
	public static final double TURBO_RAM_KNOCK = 1.5;
	public static final double TURBO_RAM_LIFT = 0.4;
	public static final int OVERLOAD_HOLD_TICKS = 20;
	public static final int OVERLOAD_COOLDOWN_TICKS = 20 * 20;
	public static final float OVERLOAD_ENERGY = 50f;

	// ------------------------------------------------------------------ Shift + hold C: the picker (Sentry Mode / Suitcase)
	/** Picker choices (IronManActionPayload MK6_SUITCASE / MK6_SENTRY). */
	public static final int PICK_SUITCASE = 0;
	public static final int PICK_SENTRY = 1;

	// ------------------------------------------------------------------ the sentry's guns (IronManSentryEntity, the shared mode sentry)
	/** A Repulsor Blast every this many ticks; a Mini Rocket volley at a target past {@link #SENTRY_ROCKET_MIN_RANGE} every this many. */
	public static final int SENTRY_REPULSOR_TICKS = 30;
	public static final int SENTRY_ROCKET_TICKS = 80;
	public static final double SENTRY_ROCKET_MIN_RANGE = 6.0;

	private static final DustParticleOptions RED = new DustParticleOptions(new org.joml.Vector3f(1f, 0.15f, 0.1f), 1.0f);
	private static final DustParticleOptions GOLD = new DustParticleOptions(new org.joml.Vector3f(1f, 0.78f, 0.2f), 1.1f);
	private static final DustParticleOptions BLUE = new DustParticleOptions(new org.joml.Vector3f(0.6f, 0.9f, 1f), 1.4f);

	/** Per-player runtime (numbers and entity UUIDs only). */
	static final class S {
		long lastRepulsor = Long.MIN_VALUE / 2;
		long lastVolley = Long.MIN_VALUE / 2;
		long chargeStart;
		boolean lasersHeld;
		long lasersStart;
		long lasersLast = -1L;
		boolean unibeamHeld;
		long unibeamStart;
		long unibeamLast = -1L;
		long overchargeUntil;
		final List<UUID> marks = new ArrayList<>();
		long marksUntil;
		int marksSynced;
		boolean ramming;
		Vec3 ramFrom;
		Vec3 ramDir;
		double ramLen;
		int ramTick;
		final Set<Integer> ramHit = new HashSet<>();
		long cDownAt;
		boolean cHeld;
		boolean cOverloadDone;
		long iframesUntil;
		boolean rollLeft;
		// the Charged Repulsor's second (left palm) hit
		long secondAt;
		float secondDamage;
		boolean secondFull;
		Vec3 secondDir;
		final List<Integer> secondIds = new ArrayList<>();
		// the Repulsor Vault's burst left behind
		Vec3 vaultAt;
		long vaultBoomAt;
	}

	private static final Map<UUID, S> STATE = new HashMap<>();
	private static boolean hooked;

	private EraTwoMk6Moves() {
	}

	static void init() {
		hooks();
		EraOneMk3Moves.tap(REPULSOR_ID, (p, suit, m) -> repulsor(p, m.damage()));
		IronManEraOne.register(CHARGED_ID, (p, suit, m, pressed) -> charged(p, pressed));
		IronManEraOne.register(LASERS_ID, (p, suit, m, pressed) -> lasersKey(p, pressed));
		EraOneMk3Moves.tap(SLICE_ID, (p, suit, m) -> laserSlice(p));
		IronManEraOne.register(UNIBEAM_ID, (p, suit, m, pressed) -> unibeamKey(p, pressed));
		EraOneMk3Moves.tap(OVERCHARGE_ID, (p, suit, m) -> overcharge(p));
		EraOneMk3Moves.tap(JET_BOOST_ID, (p, suit, m) -> jetBoost(p));
		EraOneMk3Moves.tap(ROLL_ID, (p, suit, m) -> barrelRoll(p));
		EraOneMk3Moves.tap(ROCKETS_ID, (p, suit, m) -> miniRockets(p));
		EraOneMk3Moves.tap(TARGETING_ID, (p, suit, m) -> targeting(p));
		IronManEraOne.register(RAM_ID, EraTwoMk6Moves::ramOrOverload);
		// the overload's own id stays loadable (a stale cooldown / binding): it is the hold half of C
		EraOneMk3Moves.tap(OVERLOAD_ID, (p, suit, m) -> tryOverload(p, suit));
	}

	private static void hooks() {
		if (hooked) {
			return;
		}
		hooked = true;
		ServerTickEvents.END_SERVER_TICK.register(EraTwoMk6Moves::serverTick);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> STATE.remove(handler.getPlayer().getUUID()));
		// the Barrel Roll's i-frames: nothing hurts the wearer while they run
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> !(entity instanceof ServerPlayer p && dodges(p, source)));
	}

	/** {@code ServerStateReset}. */
	public static void clearSessionState() {
		STATE.clear();
	}

	static S of(ServerPlayer p) {
		return STATE.computeIfAbsent(p.getUUID(), k -> new S());
	}

	static S peek(ServerPlayer p) {
		return STATE.get(p.getUUID());
	}

	private static IronManSuit mk6() {
		return IronManSuits.byId(SUIT);
	}

	/** The full Mk VI chestplate is on (either side). */
	public static boolean wearing(Player p) {
		return p != null && SUIT.equals(IronManArmor.wornSuitId(p)) && IronManArmor.hasChestplate(p, SUIT);
	}

	// ================================================================== targeting helpers

	/** The live marks of {@code p} (alive, same level). */
	public static List<LivingEntity> liveMarks(ServerPlayer p) {
		S s = peek(p);
		List<LivingEntity> out = new ArrayList<>();
		if (s == null || s.marksUntil <= p.level().getGameTime()) {
			return out;
		}
		ServerLevel level = EraOneMk34Access.level(p);
		for (UUID id : s.marks) {
			Entity e = level.getEntity(id);
			if (e instanceof LivingEntity le && le.isAlive()) {
				out.add(le);
			}
		}
		return out;
	}

	/** Degrees between the look and the line from the eye to {@code e}. */
	private static double offAim(ServerPlayer p, LivingEntity e) {
		Vec3 to = EraOneMk34Access.centre(e).subtract(p.getEyePosition());
		double len = to.length();
		return len < 1.0e-4 ? 0.0 : Math.toDegrees(Math.acos(Math.max(-1.0, Math.min(1.0, to.scale(1.0 / len).dot(p.getLookAngle().normalize())))));
	}

	/** The marked target nearest the crosshair within {@code deg} (and range, in sight), or null. */
	private static LivingEntity markNearAim(ServerPlayer p, double deg, double range) {
		LivingEntity best = null;
		double bestDeg = deg;
		for (LivingEntity e : liveMarks(p)) {
			double d = offAim(p, e);
			if (d <= bestDeg && e.distanceTo(p) <= range && p.hasLineOfSight(e)) {
				best = e;
				bestDeg = d;
			}
		}
		return best;
	}

	/** Where a shot from {@code from} goes: onto a marked target near the crosshair, else the lock / the look. */
	private static Vec3 shotDir(ServerPlayer p, Vec3 from, double range) {
		LivingEntity m = markNearAim(p, MARK_HOMING_DEG, range);
		if (m != null) {
			Vec3 to = EraOneMk34Access.centre(m).subtract(from);
			if (to.lengthSqr() > 1.0e-4) {
				return to.normalize();
			}
		}
		return IronManTargeting.aim(p, from, p.getLookAngle(), range).normalize();
	}

	// ================================================================== R

	/** R: one bolt from the next palm (alternating). No cooldown -- refused (silently) inside the {@link #REPULSOR_MIN_INTERVAL_TICKS} floor. */
	private static boolean repulsor(ServerPlayer p, float damage) {
		S s = of(p);
		long now = p.level().getGameTime();
		if (now - s.lastRepulsor < REPULSOR_MIN_INTERVAL_TICKS) {
			return false;
		}
		s.lastRepulsor = now;
		boolean left = com.projecthero.mod.ironman.ability.RepulsorArm.pick(p);
		Vec3 from = com.projecthero.mod.ironman.ability.RepulsorArm.palm(p, left);
		Vec3 dir = shotDir(p, from, REPULSOR_RANGE);
		EraOneMk34Access.beam(p, from, dir, REPULSOR_RANGE, REPULSOR_WIDTH, false, EraOneMk34Access.BEAM_REPULSOR, damage, REPULSOR_KNOCK);
		ServerLevel level = EraOneMk34Access.level(p);
		level.sendParticles(ParticleTypes.END_ROD, from.x, from.y, from.z, 4, 0.05, 0.05, 0.05, 0.05);
		level.sendParticles(ParticleTypes.FLASH, from.x, from.y, from.z, 1, 0, 0, 0, 0);
		EraOneMk34Access.pose(p, left ? IronManAbilityFx.MK6_REPULSOR_LEFT : IronManAbilityFx.MK6_REPULSOR, IronManAbilityFx.MK6_SHOT_TICKS);
		EraOneMk34Access.sound(p, IronManSounds.REPULSOR_BLAST, 1.0f, 1.08f + p.getRandom().nextFloat() * 0.1f);
		return true;
	}

	/** The charge share 0.5..1 for a hold of {@code held} ticks (full at {@link #CHARGE_TICKS}). */
	public static float chargeShare(long held) {
		return (float) Math.max(0.5, Math.min(1.0, held / (double) CHARGE_TICKS));
	}

	/** Shift+R (HOLD): the press commits (the router pays and starts the 3 s cooldown) and spins both palms up; the release fires. */
	private static boolean charged(ServerPlayer p, boolean pressed) {
		S s = of(p);
		long now = p.level().getGameTime();
		if (pressed) {
			if (s.chargeStart != 0L) {
				return false;
			}
			s.chargeStart = now;
			EraOneMk34Access.pose(p, IronManAbilityFx.MK6_CHARGING, 8);
			IronManSounds.move(p, IronManSounds.REPULSOR_CHARGE, 0.7f, 0.8f);
			return true;
		}
		if (s.chargeStart != 0L) {
			fireCharged(p, s, now);
		}
		return false;
	}

	private static void tickCharge(ServerPlayer p, S s, long now) {
		long held = now - s.chargeStart;
		IronManAbilityFx.hold(p, IronManAbilityFx.MK6_CHARGING);
		ServerLevel level = EraOneMk34Access.level(p);
		for (Vec3 palm : EraOneMk2Moves.chargedPalms(p)) {
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, palm.x, palm.y, palm.z, (int) Math.min(6, 1 + held / 4), 0.06, 0.06, 0.06, 0.02);
			if (held == CHARGE_TICKS) {
				level.sendParticles(ParticleTypes.END_ROD, palm.x, palm.y, palm.z, 10, 0.1, 0.1, 0.1, 0.05);
			}
		}
		if (held == CHARGE_TICKS) {
			IronManSounds.play(p, IronManSounds.REPULSOR_READY, 0.7f, 1.1f);
		} else if (held % 6 == 0) {
			IronManSounds.loop(p, IronManSounds.REPULSOR_CHARGE, 0.4f, 0.8f + Math.min(0.6f, held / 40f));
		}
		if (held >= CHARGE_MAX_HOLD_TICKS) {
			fireCharged(p, s, now);
		}
	}

	private static void fireCharged(ServerPlayer p, S s, long now) {
		long held = now - s.chargeStart;
		s.chargeStart = 0L;
		boolean full = held >= CHARGE_TICKS;
		Vec3[] palms = EraOneMk2Moves.chargedPalms(p);
		Vec3 from = palms[0].add(palms[1]).scale(0.5);
		chargedBolt(p, from, shotDir(p, from, CHARGED_RANGE), CHARGED_DAMAGE * chargeShare(held), full);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK6_CHARGED_BLAST, IronManAbilityFx.MK6_BLAST_TICKS);
		EraOneMk34Access.sound(p, IronManSounds.REPULSOR_CHARGED_BLAST, 1.1f, full ? 0.85f : 1.1f);
	}

	/**
	 * v0.17.7 Mk VI round (user: "both hits land on the target, 28 total, like the Mark 2's two-palm double hit"): the piercing
	 * charged bolt as TWO hits -- the right palm's bolt now (the first {@link #CHARGED_PIERCE} on the line take {@code dmg} /
	 * {@link #CHARGED_HITS}, no knockback), the left palm's {@link #CHARGED_SECOND_DELAY_TICKS} later onto the same targets
	 * wherever they are (the hurt cooldown cleared so it always lands, with the knockback). Returns the first bolt's hits. Public
	 * for the tests.
	 */
	public static List<LivingEntity> chargedBolt(ServerPlayer p, Vec3 from, Vec3 dir, float dmg, boolean full) {
		float each = dmg / CHARGED_HITS;
		Vec3[] palms = EraOneMk2Moves.chargedPalms(p);
		double len = EraOneMk34Access.wallDistance(p, from, dir, CHARGED_RANGE);
		List<LivingEntity> line = new ArrayList<>(EraOneMk34Access.along(p, from, from.add(dir.scale(len)), CHARGED_WIDTH));
		line.removeIf(e -> e instanceof com.projecthero.mod.ironman.entity.IronManHoloDecoyEntity);
		List<LivingEntity> hits = new ArrayList<>(line.subList(0, Math.min(CHARGED_PIERCE, line.size())));
		double drawn = hits.size() >= CHARGED_PIERCE ? EraOneMk34Access.centre(hits.get(hits.size() - 1)).distanceTo(from) : len;
		Vec3 end = from.add(dir.scale(drawn));
		ServerLevel level = EraOneMk34Access.level(p);
		Vec3 palm = palms[0];
		Vec3 to = end.subtract(palm);
		double l = to.length();
		if (l > 1.0e-3) {
			EraOneMk34Access.beam(p, palm, to.scale(1.0 / l), l, full ? 0.8 : 0.55, true, EraOneMk34Access.BEAM_CHARGED, 0f, 0);
		}
		level.sendParticles(ParticleTypes.FLASH, palm.x, palm.y, palm.z, 1, 0, 0, 0, 0);
		level.sendParticles(ParticleTypes.END_ROD, palm.x, palm.y, palm.z, 6, 0.05, 0.05, 0.05, 0.08);
		for (LivingEntity e : hits) {
			EraOneMk34Access.hit(p, e, each);
			Vec3 c = EraOneMk34Access.centre(e);
			level.sendParticles(ParticleTypes.FLASH, c.x, c.y, c.z, 1, 0, 0, 0, 0);
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 14, 0.3, 0.3, 0.3, 0.2);
		}
		S s = of(p);
		s.secondAt = p.level().getGameTime() + CHARGED_SECOND_DELAY_TICKS;
		s.secondDamage = each;
		s.secondFull = full;
		s.secondDir = dir;
		s.secondIds.clear();
		for (LivingEntity e : hits) {
			s.secondIds.add(e.getId());
		}
		return hits;
	}

	/** The Charged Repulsor's second hit (the left palm): the other half onto the first bolt's targets, knocked back. */
	static void chargedSecond(ServerPlayer p, S s) {
		s.secondAt = 0L;
		if (!p.isAlive()) {
			s.secondIds.clear();
			return;
		}
		Vec3 palm = EraOneMk2Moves.chargedPalms(p)[1];
		ServerLevel level = EraOneMk34Access.level(p);
		int landed = 0;
		for (int id : s.secondIds) {
			if (!(level.getEntity(id) instanceof LivingEntity e) || !e.isAlive() || e.distanceTo(p) > CHARGED_RANGE + 4.0) {
				continue;
			}
			Vec3 c = EraOneMk34Access.centre(e);
			Vec3 to = c.subtract(palm);
			double l = to.length();
			if (l > 1.0e-3) {
				EraOneMk34Access.beam(p, palm, to.scale(1.0 / l), l, s.secondFull ? 0.8 : 0.55, true, EraOneMk34Access.BEAM_CHARGED, 0f, 0);
			}
			e.invulnerableTime = 0; // a separate hit a few ticks after the first, never eaten by its hurt cooldown
			if (EraOneMk34Access.hit(p, e, s.secondDamage)) {
				EraOneMk34Access.shove(e, palm, s.secondFull ? CHARGED_KNOCK : CHARGED_KNOCK * 0.6, 0.2);
			}
			level.sendParticles(ParticleTypes.FLASH, c.x, c.y, c.z, 1, 0, 0, 0, 0);
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 14, 0.3, 0.3, 0.3, 0.2);
			landed++;
		}
		if (landed == 0 && s.secondDir != null) {
			double len = EraOneMk34Access.wallDistance(p, palm, s.secondDir, CHARGED_RANGE);
			EraOneMk34Access.beam(p, palm, s.secondDir, len, s.secondFull ? 0.8 : 0.55, true, EraOneMk34Access.BEAM_CHARGED, 0f, 0);
		}
		s.secondIds.clear();
		level.sendParticles(ParticleTypes.FLASH, palm.x, palm.y, palm.z, 1, 0, 0, 0, 0);
		EraOneMk34Access.sound(p, IronManSounds.REPULSOR_CHARGED_BLAST, 0.9f, s.secondFull ? 0.95f : 1.2f);
	}

	// ================================================================== G: Wrist Lasers (HOLD) / Laser Slice

	/** The two wrists, right then left, out in front at chest height. */
	public static Vec3[] wrists(ServerPlayer p) {
		Vec3 look = p.getLookAngle();
		double sc = p.getScale();
		Vec3 base = p.getEyePosition().add(look.scale(0.55 * sc)).add(0, -0.4 * sc, 0);
		Vec3 side = EraOneMk34Access.rightOf(p, look).scale(LASER_WRIST_SPREAD * sc);
		return new Vec3[] { base.add(side), base.subtract(side) };
	}

	private static boolean lasersKey(ServerPlayer p, boolean pressed) {
		S s = of(p);
		if (!pressed) {
			if (s.lasersHeld) {
				s.lasersHeld = false;
				IronManSounds.play(p, IronManSounds.LASER_END, 0.7f, 1.3f);
			}
			return false;
		}
		if (s.lasersHeld) {
			return false;
		}
		s.lasersHeld = true;
		s.lasersStart = p.level().getGameTime();
		EraOneMk34Access.pose(p, IronManAbilityFx.MK6_WRIST_LASERS, 6);
		IronManSounds.play(p, IronManSounds.LASER_START, 0.8f, 1.3f);
		tickLasers(p, s, s.lasersStart);
		return true;
	}

	private static void tickLasers(ServerPlayer p, S s, long now) {
		if (s.lasersLast == now) {
			return; // the press already ran this tick's step
		}
		s.lasersLast = now;
		if (now != s.lasersStart && !IronManEraOne.drainTick(p, mk6(), LASERS_ID)) {
			s.lasersHeld = false;
			IronManSounds.play(p, IronManSounds.LASER_END, 0.7f, 1.1f);
			return;
		}
		Vec3[] w = wrists(p);
		Vec3 from = w[0].add(w[1]).scale(0.5);
		Vec3 dir = shotDir(p, from, LASER_RANGE);
		com.projecthero.mod.beamclash.BeamClash.report(p, from, dir, LASER_RANGE, LASER_CLASH_POWER, LASER_COLOUR);
		IronManAbilityFx.hold(p, IronManAbilityFx.MK6_WRIST_LASERS);
		if (com.projecthero.mod.beamclash.BeamClash.locked(p)) {
			return; // locked in a clash: no damage (the clash draws the beam)
		}
		long age = now - s.lasersStart;
		double len = EraOneMk34Access.wallDistance(p, from, dir, LASER_RANGE);
		Vec3 end = from.add(dir.scale(len));
		if (age % LASER_PULSE_TICKS == 0) {
			ServerLevel level = EraOneMk34Access.level(p);
			for (LivingEntity e : EraOneMk34Access.along(p, from, end, LASER_WIDTH)) {
				EraOneMk34Access.hit(p, e, LASER_DAMAGE);
				Vec3 c = EraOneMk34Access.centre(e);
				level.sendParticles(ParticleTypes.SMALL_FLAME, c.x, c.y, c.z, 4, 0.15, 0.2, 0.15, 0.02);
				level.sendParticles(RED, c.x, c.y, c.z, 4, 0.15, 0.15, 0.15, 0.0);
			}
			level.sendParticles(RED, end.x, end.y, end.z, 4, 0.08, 0.08, 0.08, 0.0);
		}
		if (age % 2 == 0) {
			for (Vec3 wrist : w) {
				EraOneMk34Access.broadcastBeam(p, wrist, end, BEAM_LASER);
			}
		}
		if (age % 10 == 0) {
			IronManSounds.play(p, IronManSounds.LASER, 0.5f, 1.4f);
		}
	}

	/** Gametests / HUD: are the Wrist Lasers firing? */
	public static boolean lasering(ServerPlayer p) {
		S s = peek(p);
		return s != null && s.lasersHeld;
	}

	/**
	 * Shift+G: a spin with both wrist lasers out -- {@link #SLICE_DAMAGE} to everything within {@link #SLICE_RADIUS} inside the
	 * {@link #SLICE_ARC_DEG} arc in front (level with you), knocked outward.
	 */
	private static boolean laserSlice(ServerPlayer p) {
		ServerLevel level = EraOneMk34Access.level(p);
		Vec3 flat = EraOneMk1Moves.flatLook(p);
		Vec3 at = p.position().add(0, 1.0, 0);
		double cos = Math.cos(Math.toRadians(SLICE_ARC_DEG / 2.0));
		for (LivingEntity e : EraOneMk34Access.around(p, at, SLICE_RADIUS + 1.0)) {
			Vec3 to = e.position().subtract(p.position());
			Vec3 toFlat = new Vec3(to.x, 0, to.z);
			double d = toFlat.length();
			if (d > SLICE_RADIUS + e.getBbWidth() * 0.5 || Math.abs(to.y) > 2.5 || d > 0.6 && toFlat.scale(1.0 / d).dot(flat) < cos) {
				continue;
			}
			EraOneMk34Access.hit(p, e, SLICE_DAMAGE);
			EraOneMk34Access.shove(e, p.position(), SLICE_KNOCK, 0.15);
			Vec3 c = EraOneMk34Access.centre(e);
			level.sendParticles(ParticleTypes.SWEEP_ATTACK, c.x, c.y, c.z, 1, 0, 0, 0, 0);
			level.sendParticles(RED, c.x, c.y, c.z, 8, 0.25, 0.3, 0.25, 0.0);
			level.sendParticles(ParticleTypes.SMALL_FLAME, c.x, c.y, c.z, 6, 0.2, 0.2, 0.2, 0.02);
		}
		// a light dusting of red along the arc (the slash itself is drawn by the clients off the pose)
		Vec3 right = new Vec3(-flat.z, 0, flat.x);
		for (int i = 0; i <= 12; i++) {
			double a = Math.toRadians(-SLICE_ARC_DEG / 2.0 + SLICE_ARC_DEG * i / 12.0);
			Vec3 d = flat.scale(Math.cos(a)).add(right.scale(Math.sin(a)));
			Vec3 pt = at.add(d.scale(SLICE_RADIUS * 0.8));
			level.sendParticles(RED, pt.x, pt.y, pt.z, 1, 0.02, 0.02, 0.02, 0.0);
		}
		EraOneMk34Access.pose(p, IronManAbilityFx.MK6_LASER_SLICE, IronManAbilityFx.MK6_SLICE_TICKS);
		IronManSounds.play(p, IronManSounds.LASER_START, 0.9f, 1.6f);
		EraOneMk34Access.sound(p, IronManSounds.LASER, 0.9f, 1.8f);
		IronManSounds.play(p, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0f, 0.8f);
		return true;
	}

	// ================================================================== Z: Unibeam (HOLD) / Repulsor Overcharge

	private static boolean unibeamKey(ServerPlayer p, boolean pressed) {
		S s = of(p);
		if (!pressed) {
			if (s.unibeamHeld) {
				stopUnibeam(p, s);
				IronManSounds.play(p, IronManSounds.UNIBEAM_END, 0.9f, 1.1f);
			}
			return false;
		}
		if (s.unibeamHeld) {
			return false;
		}
		if (!TonyStark.abilityReady(p, SUIT, UNIBEAM_LOCK_KEY)) {
			// still venting after an overheat
			p.displayClientMessage(Component.translatable("message.projecthero.ironman.e2mk6.unibeam_venting",
					String.format(Locale.ROOT, "%.1f", TonyStark.abilityCooldownRemaining(p, SUIT, UNIBEAM_LOCK_KEY) / 20.0f))
					.withStyle(ChatFormatting.GOLD), true);
			return false;
		}
		s.unibeamHeld = true;
		s.unibeamStart = p.level().getGameTime();
		syncKey(p, UNIBEAM_HEAT_KEY, s.unibeamStart);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK6_UNIBEAM, 6);
		EraOneMk34Access.sound(p, IronManSounds.UNIBEAM_CHARGE, 1.0f, 1.15f);
		Vec3 c = EraOneMk34Access.chest(p);
		EraOneMk34Access.level(p).sendParticles(ParticleTypes.FLASH, c.x, c.y, c.z, 1, 0, 0, 0, 0);
		tickUnibeam(p, s, s.unibeamStart);
		return true;
	}

	private static void tickUnibeam(ServerPlayer p, S s, long now) {
		if (s.unibeamLast == now) {
			return; // the press already ran this tick's step
		}
		s.unibeamLast = now;
		if (now - s.unibeamStart >= UNIBEAM_MAX_HOLD_TICKS) {
			overheat(p, s);
			return;
		}
		if (now != s.unibeamStart && !IronManEraOne.drainTick(p, mk6(), UNIBEAM_ID)) {
			stopUnibeam(p, s);
			IronManSounds.play(p, IronManSounds.UNIBEAM_END, 0.9f, 1.0f);
			return;
		}
		Vec3 from = EraOneMk34Access.chest(p).add(p.getLookAngle().scale(0.35));
		Vec3 dir = IronManTargeting.aim(p, from, p.getLookAngle(), UNIBEAM_RANGE).normalize();
		com.projecthero.mod.beamclash.BeamClash.report(p, from, dir, UNIBEAM_RANGE, UNIBEAM_CLASH_POWER, UNIBEAM_COLOUR);
		IronManAbilityFx.hold(p, IronManAbilityFx.MK6_UNIBEAM);
		if (com.projecthero.mod.beamclash.BeamClash.locked(p)) {
			return;
		}
		long age = now - s.unibeamStart;
		if (age % UNIBEAM_PULSE_TICKS == 0) {
			EraOneMk34Access.beam(p, from, dir, UNIBEAM_RANGE, UNIBEAM_WIDTH, true, EraOneMk34Access.BEAM_MK3_UNIBEAM, UNIBEAM_DAMAGE, UNIBEAM_KNOCK);
			IronManSounds.play(p, IronManSounds.BEAM_CRACKLE, 0.8f, 1.1f);
		} else if (age % 2 == 0) {
			EraOneMk34Access.broadcastBeam(p, from, from.add(dir.scale(EraOneMk34Access.wallDistance(p, from, dir, UNIBEAM_RANGE))),
					EraOneMk34Access.BEAM_MK3_UNIBEAM);
		}
		if (age % 10 == 0) {
			IronManSounds.play(p, SoundEvents.BEACON_AMBIENT, 0.7f, 1.8f);
		}
	}

	/** Gametests / HUD: is the Unibeam firing? */
	public static boolean unibeaming(ServerPlayer p) {
		S s = peek(p);
		return s != null && s.unibeamHeld;
	}

	private static void stopUnibeam(ServerPlayer p, S s) {
		s.unibeamHeld = false;
		syncKey(p, UNIBEAM_HEAT_KEY, null);
	}

	/**
	 * Held {@link #UNIBEAM_MAX_HOLD_TICKS}: the chest reactor OVERHEATS -- the beam cuts out, the chest vents steam and sparks with a
	 * hiss, and the Unibeam is locked for {@link #UNIBEAM_LOCKOUT_TICKS} (its own cooldown key, shown on the Z box).
	 */
	static void overheat(ServerPlayer p, S s) {
		stopUnibeam(p, s);
		TonyStark.triggerCooldown(p, SUIT, UNIBEAM_LOCK_KEY, UNIBEAM_LOCKOUT_TICKS);
		ServerLevel level = EraOneMk34Access.level(p);
		Vec3 c = EraOneMk34Access.chest(p);
		Vec3 look = p.getLookAngle();
		level.sendParticles(ParticleTypes.CLOUD, c.x, c.y, c.z, 18, 0.25, 0.25, 0.25, 0.08);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, c.x, c.y, c.z, 10, 0.2, 0.3, 0.2, 0.04);
		level.sendParticles(ParticleTypes.LAVA, c.x + look.x * 0.3, c.y, c.z + look.z * 0.3, 4, 0.15, 0.1, 0.15, 0.0);
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 16, 0.3, 0.3, 0.3, 0.12);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK6_OVERLOAD_CHARGE, 12);
		EraOneMk34Access.sound(p, SoundEvents.FIRE_EXTINGUISH, 1.0f, 0.7f);
		IronManSounds.play(p, SoundEvents.LAVA_EXTINGUISH, 0.9f, 0.9f);
		IronManSounds.play(p, IronManSounds.POWER_FAIL, 0.7f, 1.2f);
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.e2mk6.unibeam_overheat", UNIBEAM_LOCKOUT_TICKS / 20)
				.withStyle(ChatFormatting.RED), true);
	}

	/** Either side (the HUD's heat Meter): the tick the Unibeam started firing, or 0 when it is not. */
	public static long unibeamHeatSince(TonyStarkState state) {
		return state == null ? 0L : state.abilityReadyAt.getOrDefault(SUIT + "/" + UNIBEAM_HEAT_KEY, 0L);
	}

	/** Gametests: is the Unibeam locked out (venting after an overheat)? */
	public static boolean unibeamLocked(ServerPlayer p) {
		return !TonyStark.abilityReady(p, SUIT, UNIBEAM_LOCK_KEY);
	}

	/** Shift+Z: the reactor blast ({@link #OVERCHARGE_DAMAGE} within {@link #OVERCHARGE_RADIUS}), then the x2 window. */
	private static boolean overcharge(ServerPlayer p) {
		S s = of(p);
		long now = p.level().getGameTime();
		Vec3 c = EraOneMk34Access.chest(p);
		ServerLevel level = EraOneMk34Access.level(p);
		for (LivingEntity e : EraOneMk34Access.around(p, c, OVERCHARGE_RADIUS)) {
			EraOneMk34Access.hit(p, e, OVERCHARGE_DAMAGE);
			EraOneMk34Access.shove(e, p.position(), OVERCHARGE_KNOCK, 0.5);
		}
		s.overchargeUntil = now + OVERCHARGE_TICKS;
		syncKey(p, OVERCHARGE_KEY, s.overchargeUntil);
		level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, c.x, c.y, c.z, 1, 0, 0, 0, 0);
		level.sendParticles(ParticleTypes.FLASH, c.x, c.y, c.z, 2, 0.2, 0.2, 0.2, 0);
		level.sendParticles(ParticleTypes.END_ROD, c.x, c.y, c.z, 60, 0.3, 0.3, 0.3, 0.6);
		level.sendParticles(BLUE, c.x, c.y, c.z, 40, 2.0, 1.0, 2.0, 0.0);
		EraOneMk34Access.ring(level, p.position().add(0, 0.2, 0), OVERCHARGE_RADIUS * 0.5, ParticleTypes.ELECTRIC_SPARK, 28);
		EraOneMk34Access.ring(level, p.position().add(0, 0.2, 0), OVERCHARGE_RADIUS, ParticleTypes.END_ROD, 40);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK6_OVERCHARGE, IronManAbilityFx.MK6_OVERCHARGE_TICKS);
		EraOneMk34Access.sound(p, IronManSounds.REPULSOR_CHARGED_BLAST, 1.3f, 0.6f);
		EraOneMk34Access.soundAt(level, c, SoundEvents.GENERIC_EXPLODE, 1.0f, 1.2f);
		IronManSounds.play(p, IronManSounds.POWER_UP, 1.0f, 1.3f);
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.e2mk6.overcharged", OVERCHARGE_TICKS / 20)
				.withStyle(ChatFormatting.AQUA), true);
		return true;
	}

	/** Is the x2 Overcharge window running (server)? */
	public static boolean overcharged(ServerPlayer p) {
		S s = peek(p);
		return s != null && s.overchargeUntil > p.level().getGameTime() && wearing(p);
	}

	/** Either side: the synced tick the Overcharge ends (0 = none). */
	public static long overchargeUntil(TonyStarkState state) {
		return state == null ? 0L : state.abilityReadyAt.getOrDefault(SUIT + "/" + OVERCHARGE_KEY, 0L);
	}

	/** Either side (the glow): is {@code p} overcharged right now? */
	public static boolean overchargedSynced(Player p) {
		return p != null && overchargeUntil(p.getAttachedOrElse(ModAttachments.TONY_STARK_STATE, null)) > p.level().getGameTime() && wearing(p);
	}

	/**
	 * The outgoing-hit multiplier the Mk VI adds ({@code IronManComicState.outgoingMultiplier}): x{@link #OVERCHARGE_MULTIPLIER}
	 * during the Overcharge. My call: it does NOT stack with an armed Reactor Overload (x2 is the cap) -- while overcharged the
	 * armed overload is left armed for the first hit after the window.
	 */
	public static float outgoingMultiplier(ServerPlayer attacker) {
		return overcharged(attacker) ? OVERCHARGE_MULTIPLIER : 1f;
	}

	// ================================================================== X: Jet Boost / Barrel Roll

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

	/**
	 * X: the Jet Dash -- a plain dash along the aim. On the ground the 10-block burst ({@link #jetBoostVelocity}); in the air or
	 * flying a {@link #JET_DASH_AIR_SPEED} kick. v0.17.7 Mk VI round (user): it no longer boosts the flight speed (the Flight Boost
	 * is the double-tap sprint only).
	 */
	private static boolean jetBoost(ServerPlayer p) {
		boolean flying = IronManFlight.isFlying(p);
		if (flying || !p.onGround()) {
			EraOneMk34Access.launch(p, p.getLookAngle().normalize().scale(JET_DASH_AIR_SPEED));
		} else {
			EraOneMk34Access.launch(p, jetBoostVelocity(p.getLookAngle(), true));
		}
		p.resetFallDistance();
		ServerLevel level = EraOneMk34Access.level(p);
		Vec3 back = p.position().subtract(p.getLookAngle().scale(0.5));
		level.sendParticles(ParticleTypes.FLAME, back.x, back.y + 0.3, back.z, 16, 0.25, 0.1, 0.25, 0.06);
		level.sendParticles(ParticleTypes.EXPLOSION, back.x, back.y + 0.4, back.z, 1, 0, 0, 0, 0);
		EraOneMk34Access.pose(p, IronManAbilityFx.MK6_JET_BOOST, IronManAbilityFx.MK6_BOOST_TICKS);
		EraOneMk34Access.sound(p, flying ? IronManSounds.SUPERSONIC : IronManSounds.FLIGHT_BURST, 1.0f, 1.3f);
		return true;
	}

	/** Which way the roll goes: the strafe key held (left = +xxa), else the other side from the last one. */
	private static boolean rollsLeft(ServerPlayer p, S s) {
		if (Math.abs(p.xxa) > 0.01f) {
			return p.xxa > 0f;
		}
		return !s.rollLeft;
	}

	/** The sideways direction of a roll (left / right of the look, level). */
	public static Vec3 rollDir(ServerPlayer p, boolean left) {
		Vec3 flat = EraOneMk1Moves.flatLook(p);
		Vec3 right = new Vec3(-flat.z, 0, flat.x);
		return left ? right.scale(-1) : right;
	}

	/**
	 * Shift+X: the REPULSOR VAULT (my design for the user's "combat movement ability" replacing the Barrel Roll). Both palms fire down
	 * and to the side: in the air a sideways kick ({@link #ROLL_AIR_SPEED}, forward motion kept), on the ground a sidestep
	 * ({@link #ROLL_GROUND_SPEED} with a hop) -- {@link #ROLL_IFRAME_TICKS} of i-frames from the start -- and the charge they leave where
	 * you stood goes off {@link #VAULT_BURST_DELAY_TICKS} later ({@link #vaultBurst}).
	 */
	private static boolean barrelRoll(ServerPlayer p) {
		S s = of(p);
		boolean left = rollsLeft(p, s);
		s.rollLeft = left;
		Vec3 side = rollDir(p, left);
		boolean grounded = p.onGround();
		Vec3 v = p.getDeltaMovement();
		Vec3 out = grounded ? side.scale(ROLL_GROUND_SPEED).add(0, ROLL_GROUND_HOP, 0)
				: new Vec3(v.x * 0.6, v.y * 0.6, v.z * 0.6).add(side.scale(ROLL_AIR_SPEED));
		Vec3 spot = p.position().add(0, 0.6, 0);
		EraOneMk34Access.launch(p, out);
		long now = p.level().getGameTime();
		s.iframesUntil = now + ROLL_IFRAME_TICKS;
		s.vaultAt = spot;
		s.vaultBoomAt = now + VAULT_BURST_DELAY_TICKS;
		p.resetFallDistance();
		ServerLevel level = EraOneMk34Access.level(p);
		// the palms' push-off: a flash at the feet on the side you left, a small blue-white ring on the ground
		level.sendParticles(ParticleTypes.FLASH, spot.x, spot.y, spot.z, 1, 0, 0, 0, 0);
		level.sendParticles(BLUE, spot.x, spot.y, spot.z, 12, 0.25, 0.2, 0.25, 0.0);
		level.sendParticles(ParticleTypes.END_ROD, spot.x, spot.y, spot.z, 6, 0.1, 0.1, 0.1, 0.04);
		EraOneMk34Access.ring(level, p.position().add(0, 0.1, 0), 0.8, ParticleTypes.ELECTRIC_SPARK, 12);
		EraOneMk34Access.pose(p, left ? IronManAbilityFx.MK6_BARREL_ROLL_LEFT : IronManAbilityFx.MK6_BARREL_ROLL, ROLL_POSE_TICKS);
		EraOneMk34Access.sound(p, IronManSounds.REPULSOR_BLAST, 0.8f, 1.5f);
		IronManSounds.play(p, IronManSounds.THRUSTER, 0.7f, 1.5f);
		IronManSounds.play(p, IronManSounds.REPULSOR_CHARGE, 0.6f, 1.7f);
		return true;
	}

	/** The vault's charge, ticking down where you stood: a pulsing glow, then the burst. */
	private static void tickVault(ServerPlayer p, S s, long now) {
		if (s.vaultAt == null) {
			return;
		}
		Vec3 at = s.vaultAt;
		if (now < s.vaultBoomAt) {
			ServerLevel level = EraOneMk34Access.level(p);
			level.sendParticles(BLUE, at.x, at.y, at.z, 3, 0.12, 0.12, 0.12, 0.0);
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 2, 0.1, 0.1, 0.1, 0.03);
			return;
		}
		s.vaultAt = null;
		vaultBurst(p, at);
	}

	/**
	 * The Repulsor Vault's burst at {@code at}: {@link #VAULT_BURST_DAMAGE} to everything within {@link #VAULT_BURST_RADIUS}, knocked
	 * away from it; never the wearer (the shared {@code around} skips him). Returns how many it hit. Public for the tests.
	 */
	public static int vaultBurst(ServerPlayer p, Vec3 at) {
		ServerLevel level = EraOneMk34Access.level(p);
		int n = 0;
		for (LivingEntity e : EraOneMk34Access.around(p, at, VAULT_BURST_RADIUS)) {
			if (e == p) {
				continue;
			}
			if (EraOneMk34Access.hit(p, e, VAULT_BURST_DAMAGE)) {
				EraOneMk34Access.shove(e, at, VAULT_BURST_KNOCK, 0.35);
			}
			n++;
		}
		level.sendParticles(ParticleTypes.FLASH, at.x, at.y, at.z, 1, 0, 0, 0, 0);
		level.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 24, 0.2, 0.2, 0.2, 0.25);
		level.sendParticles(BLUE, at.x, at.y, at.z, 20, 0.6, 0.4, 0.6, 0.0);
		EraOneMk34Access.ring(level, at.add(0, -0.5, 0), VAULT_BURST_RADIUS, ParticleTypes.END_ROD, 28);
		EraOneMk34Access.ring(level, at.add(0, -0.5, 0), VAULT_BURST_RADIUS * 0.5, ParticleTypes.ELECTRIC_SPARK, 16);
		EraOneMk34Access.soundAt(level, at, IronManSounds.ENERGY_IMPACT, 1.0f, 0.9f);
		EraOneMk34Access.soundAt(level, at, SoundEvents.GENERIC_EXPLODE.value(), 0.5f, 1.6f);
		return n;
	}

	/** Gametests: is a vault charge waiting to go off? */
	public static boolean vaultPending(ServerPlayer p) {
		S s = peek(p);
		return s != null && s.vaultAt != null;
	}

	/** Are the roll's i-frames up for {@code p}? */
	public static boolean invulnerable(ServerPlayer p) {
		S s = peek(p);
		return s != null && s.iframesUntil > p.level().getGameTime();
	}

	/** The i-frames stop this hit (anything but the bypasses -- /kill, the void). Public for the gametests. */
	public static boolean dodges(ServerPlayer p, DamageSource source) {
		return invulnerable(p) && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
	}

	// ================================================================== V: Mini Rockets / Targeting System

	/**
	 * Who the {@link #ROCKET_COUNT} rockets fly at: the live marks first (nearest the crosshair first), then hostiles in the
	 * {@link #ROCKET_CONE_DEG} cone round the crosshair, then the lock; at most {@link #ROCKET_COUNT}. Public for the tests.
	 */
	public static List<LivingEntity> rocketTargets(ServerPlayer p) {
		List<LivingEntity> out = new ArrayList<>();
		List<LivingEntity> marks = liveMarks(p);
		marks.removeIf(e -> e.distanceTo(p) > ROCKET_RANGE * 1.5);
		marks.sort(java.util.Comparator.comparingDouble(e -> offAim(p, e)));
		for (LivingEntity e : marks) {
			if (out.size() < ROCKET_COUNT) {
				out.add(e);
			}
		}
		for (LivingEntity e : EraOneMk34Access.cone(p, p.getEyePosition(), p.getLookAngle(), ROCKET_RANGE, ROCKET_CONE_DEG)) {
			if (out.size() < ROCKET_COUNT && !out.contains(e) && HeroTargets.isHostile(p, e)) {
				out.add(e);
			}
		}
		LivingEntity lock = IronManTargeting.lockedWithin(p, ROCKET_RANGE);
		if (lock != null && out.size() < ROCKET_COUNT && !out.contains(lock)) {
			out.add(lock);
		}
		return out;
	}

	/** V: four shoulder rockets, each locked to a target (round robin over {@link #rocketTargets}); none = straight along the aim. */
	private static boolean miniRockets(ServerPlayer p) {
		S s = of(p);
		long now = p.level().getGameTime();
		if (now - s.lastVolley < ROCKETS_MIN_INTERVAL_TICKS) {
			return false;
		}
		s.lastVolley = now;
		List<LivingEntity> targets = rocketTargets(p);
		Vec3 look = p.getLookAngle().normalize();
		Vec3 right = EraOneMk34Access.rightOf(p, look);
		ServerLevel level = EraOneMk34Access.level(p);
		for (int i = 0; i < ROCKET_COUNT; i++) {
			Vec3 from = EraOneMk34Access.shoulder(p, i).add(look.scale(0.4));
			// launched toward their own target (so close ones are not overshot), fanned out a little up and to the side; with no
			// target, along the aim
			LivingEntity t = targets.isEmpty() ? null : targets.get(i % targets.size());
			Vec3 at = t == null ? look : EraOneMk34Access.centre(t).subtract(from).normalize();
			Vec3 dir = at.add(right.scale((i % 2 == 0 ? 0.08 : -0.08) * (1 + i / 2))).add(0, 0.08, 0).normalize();
			IronManMissileEntity m = EraOneMk34Access.missile(p, from, dir, ROCKET_SPEED, ROCKET_DAMAGE, 0f, 0f).withExactBlast().withoutTerrain()
					.ignoringIframes();
			m.setDeltaMovement(dir.scale(ROCKET_SPEED)); // the projectile constructor treats the movement as a thrust direction
			if (t != null) {
				m.withTarget(t);
			}
			EraOneMk34Access.spawn(p, m);
			level.sendParticles(ParticleTypes.SMOKE, from.x, from.y, from.z, 4, 0.05, 0.05, 0.05, 0.02);
		}
		EraOneMk34Access.pose(p, IronManAbilityFx.MK6_MINI_ROCKETS, IronManAbilityFx.MK6_ROCKETS_TICKS);
		EraOneMk34Access.sound(p, IronManSounds.MISSILE_LAUNCH, 1.0f, 1.3f);
		IronManSounds.play(p, IronManSounds.MISSILE_POD, 0.6f, 1.4f);
		return true;
	}

	/** Shift+V: every enemy within {@link #TARGETING_RANGE} marked for {@link #TARGETING_MARK_TICKS} (private outlines). */
	private static boolean targeting(ServerPlayer p) {
		S s = of(p);
		List<LivingEntity> found = new ArrayList<>();
		for (Mob m : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(TARGETING_RANGE),
				m -> m.isAlive() && m.distanceToSqr(p) <= TARGETING_RANGE * TARGETING_RANGE && HeroTargets.isHostile(p, m)
						&& !(m instanceof com.projecthero.mod.ironman.entity.IronManHoloDecoyEntity))) {
			found.add(m);
		}
		found.sort(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(p)));
		s.marks.clear();
		for (LivingEntity e : found) {
			s.marks.add(e.getUUID());
		}
		s.marksUntil = found.isEmpty() ? 0L : p.level().getGameTime() + TARGETING_MARK_TICKS;
		EraOneMk34Access.privateMark(p, found, TARGETING_MARK_TICKS);
		syncMarks(p, s, found.size());
		ServerLevel level = EraOneMk34Access.level(p);
		for (LivingEntity e : found) {
			level.sendParticles(RED, e.getX(), e.getY() + e.getBbHeight() + 0.4, e.getZ(), 3, 0.1, 0.1, 0.1, 0.0);
		}
		EraOneMk34Access.pose(p, IronManAbilityFx.MK6_TARGETING, IronManAbilityFx.MK6_TARGETING_TICKS);
		p.playNotifySound(IronManSounds.SCAN, net.minecraft.sounds.SoundSource.PLAYERS, 0.6f, 1.2f);
		if (!found.isEmpty()) {
			IronManSounds.play(p, IronManSounds.TARGET_LOCK, 0.8f, 1.1f);
		}
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.e2mk6.targeting", found.size()), true);
		return true;
	}

	private static void syncMarks(ServerPlayer p, S s, int count) {
		if (s.marksSynced != count) {
			s.marksSynced = count;
			syncKey(p, MARKS_KEY, count == 0 ? null : (long) count);
		}
	}

	/** HUD (either side): how many live marks. */
	public static int marksSynced(TonyStarkState state) {
		return state == null ? 0 : (int) (long) state.abilityReadyAt.getOrDefault(SUIT + "/" + MARKS_KEY, 0L);
	}

	/** Gametests: how many marks are live right now. */
	public static int liveMarkCount(ServerPlayer p) {
		return liveMarks(p).size();
	}

	// ================================================================== C: Turbo Ram (tap) / Reactor Overload (hold)

	/**
	 * The C key. The press marks the time; held {@link #OVERLOAD_HOLD_TICKS} the overload goes off right then (the tick does it);
	 * let go before that and it is the Turbo Ram. Each keeps its own cooldown and energy. Always false for the router.
	 */
	private static boolean ramOrOverload(ServerPlayer p, IronManSuit suit, IronManComicKit.Move m, boolean pressed) {
		S s = of(p);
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

	private static void cHoldTick(ServerPlayer p, S s, long now) {
		if (s.cOverloadDone) {
			return;
		}
		long held = now - s.cDownAt;
		if (held >= 4) {
			IronManAbilityFx.hold(p, IronManAbilityFx.MK6_OVERLOAD_CHARGE);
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
			tryOverload(p, mk6());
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
		// the shared Reactor Overload (it arms EraOneMk12State's x2, read by IronManComicState for every hit)
		EraOneMk1Moves.reactorOverload(p, suit, IronManComicKit.byId(RAM_ID));
		TonyStark.triggerCooldown(p, suit.id(), OVERLOAD_ID, OVERLOAD_COOLDOWN_TICKS);
		IronManEraOne.payAmount(p, suit, OVERLOAD_ENERGY);
		return true;
	}

	/** Gametests: C as a tap ({@code holdTicks} under 20) or a hold, released now. True when either move went off. */
	public static boolean cKeyForTests(ServerPlayer p, int holdTicks) {
		S s = of(p);
		s.cDownAt = p.level().getGameTime() - holdTicks;
		s.cHeld = false;
		s.cOverloadDone = false;
		return holdTicks >= OVERLOAD_HOLD_TICKS ? tryOverload(p, mk6()) : tryRam(p, mk6());
	}

	/** Gametests: is C held down right now? */
	public static boolean cHeld(ServerPlayer p) {
		S s = peek(p);
		return s != null && s.cHeld;
	}

	/** How far a Turbo Ram goes: {@link #TURBO_RAM_AIR_BLOCKS} in the air, {@link #TURBO_RAM_GROUND_BLOCKS} on the ground. */
	public static double ramBlocks(boolean grounded) {
		return grounded ? TURBO_RAM_GROUND_BLOCKS : TURBO_RAM_AIR_BLOCKS;
	}

	/** A shoulder-first jet charge along the aim (level on the ground): {@link #TURBO_RAM_DAMAGE} to everything on the path once. */
	private static void turboRam(ServerPlayer p) {
		S s = of(p);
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
		p.resetFallDistance();
		EraOneMk34Access.launch(p, dir.scale(TURBO_RAM_SPEED).add(0, grounded ? 0.05 : 0.0, 0));
		EraOneMk34Access.pose(p, IronManAbilityFx.MK6_TURBO_RAM, IronManAbilityFx.MK6_RAM_TICKS);
		EraOneMk34Access.sound(p, IronManSounds.DASH, 1.0f, 1.05f);
		IronManSounds.play(p, IronManSounds.FLIGHT_BURST, 0.9f, 1.35f);
		ServerLevel level = EraOneMk34Access.level(p);
		level.sendParticles(ParticleTypes.FLAME, p.getX(), p.getY() + 0.5, p.getZ(), 16, 0.3, 0.3, 0.3, 0.06);
		level.sendParticles(ParticleTypes.EXPLOSION, p.getX(), p.getY() + 0.8, p.getZ(), 1, 0, 0, 0, 0);
		s.ramming = ramTick(p, s);
	}

	private static boolean ramTick(ServerPlayer p, S s) {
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
			level.sendParticles(GOLD, c.x, c.y, c.z, 6, 0.25, 0.3, 0.25, 0.0);
			EraOneMk34Access.soundAt(level, c, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.2f, 0.7f);
		}
		p.resetFallDistance();
		boolean done = b >= s.ramLen - 1.0e-3 || s.ramTick > 20;
		if (done) {
			Vec3 v = p.getDeltaMovement();
			EraOneMk34Access.launch(p, new Vec3(v.x * 0.15, Math.min(v.y, 0.0) * 0.15, v.z * 0.15));
			return false;
		}
		EraOneMk34Access.launch(p, s.ramDir.scale(TURBO_RAM_SPEED));
		return true;
	}

	// ================================================================== the Flight Boost

	/** Is the Flight Boost flag on (synced)? Either side. */
	public static boolean boostOn(TonyStarkState state) {
		return state != null && state.abilityReadyAt.getOrDefault(SUIT + "/" + BOOST_KEY, 0L) == Long.MAX_VALUE;
	}

	/** Boosting right now: the flag, the Mk VI worn, flying, sprinting. Either side (the client flight reads it). */
	public static boolean boosting(Player p) {
		return p != null && p.isSprinting() && p.getAttachedOrElse(ModAttachments.IRON_MAN_FLYING, false)
				&& boostOn(p.getAttachedOrElse(ModAttachments.TONY_STARK_STATE, null)) && wearing(p);
	}

	/**
	 * The client flight's speed multiplier for {@code suitId}: the Flight Boost (sprint flight only). v0.17.7 Mk VI round (user): the X
	 * dash no longer adds a flight speed kick.
	 */
	public static double flightSpeedMultiplier(Player p, TonyStarkState state, String suitId, boolean sprinting) {
		if (state == null || !SUIT.equals(suitId)) {
			return 1.0;
		}
		return sprinting && boostOn(state) ? BOOST_MULTIPLIER : 1.0;
	}

	/** The boosted top speed, blocks a second (sprint flight x the boost). */
	public static double boostTopSpeedBps() {
		return FLIGHT_SPRINT_BPS * BOOST_MULTIPLIER;
	}

	/**
	 * The client asked for the boost (two sprint-key presses while sprint-flying): on if the full Mk VI is flying and sprinting,
	 * powered and working. It stays on with no time limit and ends when the sprint flight does ({@link #tickBoost}).
	 */
	public static void requestBoost(ServerPlayer p) {
		if (!wearing(p) || !TonyStark.hasPower(p) || !IronManFlight.isFlying(p) || !p.isSprinting()
				|| IronManEnergy.brownedOut(p, SUIT) || IronManIntegrity.disabled(p, SUIT) || boostOn(TonyStark.state(p))) {
			return;
		}
		syncKey(p, BOOST_KEY, Long.MAX_VALUE);
		ServerLevel level = EraOneMk34Access.level(p);
		Vec3 back = p.position().add(0, 0.9, 0).subtract(p.getLookAngle().scale(0.8));
		level.sendParticles(ParticleTypes.EXPLOSION, back.x, back.y, back.z, 1, 0, 0, 0, 0);
		EraOneMk34Access.soundAt(level, p.position(), SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 1.0f, 0.8f);
		IronManSounds.play(p, IronManSounds.SUPERSONIC, 0.8f, 1.0f);
	}

	/** Gametests / either side: is the boost flag on for this player? */
	public static boolean boostOn(ServerPlayer p) {
		return boostOn(TonyStark.state(p));
	}

	/** The boost ends when the sprint flight does (sprint let go, landed, flight off, suit down). */
	private static void tickBoost(ServerPlayer p, boolean active) {
		if (!boostOn(TonyStark.state(p))) {
			return;
		}
		if (!active || !IronManFlight.isFlying(p) || !p.isSprinting()) {
			syncKey(p, BOOST_KEY, null);
			IronManSounds.play(p, IronManSounds.SUPERSONIC_END, 0.4f, 1.3f);
		}
	}

	/** {@code IronManEnergy.flightDrainTick}: is the boost burning right now (server)? */
	public static boolean boostingServer(ServerPlayer p) {
		return boostOn(TonyStark.state(p)) && wearing(p) && p.isSprinting() && IronManFlight.isFlying(p);
	}

	/** Sets (or with {@code want == null} removes) {@code mark_2/<key>} in the synced map, only when it changes. */
	static void syncKey(ServerPlayer p, String key, Long want) {
		String k = SUIT + "/" + key;
		TonyStarkState st = TonyStark.state(p);
		Long cur = st.abilityReadyAt.get(k);
		if (want == null ? cur == null : want.equals(cur)) {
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

	// ================================================================== tick

	private static void serverTick(MinecraftServer server) {
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			S s = peek(p);
			boolean worn = wearing(p);
			if (s == null) {
				if (worn && boostOn(TonyStark.state(p))) {
					tickBoost(p, true);
				} else if (!worn && boostOn(TonyStark.state(p))) {
					tickBoost(p, false);
				}
				continue;
			}
			boolean active = p.isAlive() && worn && !IronManIntegrity.disabled(p, SUIT);
			tick(p, s, active);
		}
	}

	static void tick(ServerPlayer p, S s, boolean active) {
		long now = p.level().getGameTime();
		tickBoost(p, active);
		if (s.secondAt != 0L && now >= s.secondAt) {
			chargedSecond(p, s); // the Charged Repulsor's left-palm hit lands even if the suit just came off
		}
		tickVault(p, s, now);
		if (!active) {
			s.chargeStart = 0L;
			s.lasersHeld = false;
			if (s.unibeamHeld) {
				stopUnibeam(p, s);
			}
			s.ramming = false;
			s.cHeld = false;
		} else {
			if (s.chargeStart != 0L) {
				tickCharge(p, s, now);
			}
			if (s.lasersHeld) {
				tickLasers(p, s, now);
			}
			if (s.unibeamHeld) {
				tickUnibeam(p, s, now);
			}
			if (s.ramming) {
				s.ramming = ramTick(p, s);
			}
			if (s.cHeld) {
				cHoldTick(p, s, now);
			}
		}
		if (s.overchargeUntil != 0L && s.overchargeUntil <= now) {
			s.overchargeUntil = 0L;
			syncKey(p, OVERCHARGE_KEY, null);
			IronManSounds.play(p, IronManSounds.POWER_FAIL, 0.4f, 1.4f);
		} else if (s.overchargeUntil > now && now % 4 == 0) {
			Vec3 c = EraOneMk34Access.chest(p);
			EraOneMk34Access.level(p).sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 2, 0.25, 0.4, 0.25, 0.03);
		}
		if (s.marksUntil != 0L) {
			int live = s.marksUntil > now ? liveMarks(p).size() : 0;
			if (live == 0) {
				s.marksUntil = 0L;
				s.marks.clear();
			}
			syncMarks(p, s, live);
		}
	}

	/** Gametests: run one tick of this state right now. */
	public static void tickForTests(ServerPlayer p) {
		S s = of(p);
		tick(p, s, p.isAlive() && wearing(p) && !IronManIntegrity.disabled(p, SUIT));
	}

	/** The suit the moves belong to (gametests). */
	public static IronManSuit suit() {
		return mk6();
	}

	// ================================================================== Shift + hold C: the picker

	/** Does Shift+C on this suit belong to the client picker (no fold hold on the server)? */
	public static boolean ownsShiftC(String suitId) {
		return SUIT.equals(suitId);
	}

	/**
	 * v0.17.7 Mk VI round (user): a choice from the Shift + hold C picker (client {@code IronManMk5CPicker}, re-checked here).
	 * {@link #PICK_SUITCASE}: the Mk III / Mk V attache fold ({@link EraOneAttache#beginFold}; {@code mark_2} is in
	 * {@link EraOneAttache#ATTACHE_FOLD}). {@link #PICK_SENTRY}: step out and leave the suit standing as the powered Stay / Defense /
	 * Follow sentry ({@code IronManSentryEntity}, the Mk VII's rules with this suit's guns). True when it went through.
	 */
	public static boolean choose(ServerPlayer p, int choice) {
		if (!p.isAlive() || !wearing(p) || com.projecthero.mod.ironman.suit.IronManSuitUpManager.inTransition(p)
				|| EraOneAttache.foldAnimating(p) || EraOneAttache.unfolding(p)) {
			return false;
		}
		S s = of(p);
		if (s.unibeamHeld) {
			stopUnibeam(p, s);
		}
		s.lasersHeld = false;
		s.chargeStart = 0L;
		return switch (choice) {
			case PICK_SUITCASE -> EraOneAttache.beginFold(p);
			case PICK_SENTRY -> com.projecthero.mod.ironman.entity.IronManSentryEntity.deploy(p) != null;
			default -> false;
		};
	}

	// ================================================================== the sentry's guns (IronManSentryEntity, the shared mode sentry)

	/** The sentry's Repulsor Blast at {@code t} from {@code origin} (the sentry draws the beam): {@link #REPULSOR_DAMAGE}, credited to its owner. */
	public static void sentryRepulsor(ServerPlayer owner, Vec3 origin, LivingEntity t) {
		Vec3 end = EraOneMk34Access.centre(t);
		if (EraOneMk34Access.hit(owner, t, REPULSOR_DAMAGE)) {
			EraOneMk34Access.shove(t, origin, REPULSOR_KNOCK, 0.2);
		}
		owner.serverLevel().sendParticles(ParticleTypes.ELECTRIC_SPARK, end.x, end.y, end.z, 10, 0.3, 0.3, 0.3, 0.05);
	}

	/**
	 * The sentry's Mini Rocket volley: {@link #ROCKET_COUNT} shoulder rockets x {@link #ROCKET_DAMAGE}, all locked on {@code t},
	 * launched from the sentry's shoulders ({@code shoulders} left / right of {@code origin}, the same exact-blast rockets as V).
	 * Returns the rockets launched. Public for the tests.
	 */
	public static int sentryRockets(ServerPlayer owner, Vec3 origin, Vec3 right, LivingEntity t) {
		ServerLevel level = owner.serverLevel();
		for (int i = 0; i < ROCKET_COUNT; i++) {
			Vec3 from = origin.add(right.scale(i % 2 == 0 ? 0.35 : -0.35)).add(0, 0.25 + 0.1 * (i / 2), 0);
			Vec3 at = EraOneMk34Access.centre(t).subtract(from).normalize();
			Vec3 dir = at.add(right.scale((i % 2 == 0 ? 0.08 : -0.08) * (1 + i / 2))).add(0, 0.08, 0).normalize();
			IronManMissileEntity m = EraOneMk34Access.missile(owner, from, dir, ROCKET_SPEED, ROCKET_DAMAGE, 0f, 0f).withExactBlast()
					.withoutTerrain().ignoringIframes();
			m.setPos(from.x, from.y, from.z);
			m.setDeltaMovement(dir.scale(ROCKET_SPEED));
			m.withTarget(t);
			EraOneMk34Access.spawn(owner, m);
			level.sendParticles(ParticleTypes.SMOKE, from.x, from.y, from.z, 4, 0.05, 0.05, 0.05, 0.02);
		}
		return ROCKET_COUNT;
	}
}
