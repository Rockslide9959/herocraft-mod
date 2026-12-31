package com.projecthero.mod.ironman.ability.era1;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * v0.17.7 (user) THE UNIFIED IRON MAN KIT: "i want them all to do similar things like have the same repulsor capabilities, shoot
 * missiles or some kind of projectile and then have the same unibeam functionality". One table of numbers per suit for the shared
 * moves ({@link IronManArmoury}): R Repulsor Blast (tap) / Charged Repulsor Blast (hold R), Shift+R Repulsor Blast Barrage, Z Arm
 * Rocket, Shift+Z Unibeam, V Use Weapon / Shift + hold V the weapon wheel. Every number the user wrote is here exactly; the rest are
 * mine, placed on the user's tiers (Mk 2 &lt; Mk 3 &lt; Mk 8 &lt; Mk 6 &lt; Mk 9 &lt; Mk 7). Pure data, shared by both sides.
 */
public final class ArmourySpec {
	/** How a suit's Shift+Z Unibeam works. */
	public enum UnibeamKind {
		/** Mk 2: charge 1 s, then one cone blast. */
		CONE,
		/** Mk 3: charge 1 s, then a fixed-length beam (it follows the aim) for {@link Spec#unibeamTicks}. */
		TIMED,
		/** Mk 6 and up: charge 1 s, then fires while held, filling the heat vent; release = cooldown, full vent = locked out. */
		VENTED
	}

	/** Wheel weapons (shared ids; names {@code hud.projecthero.ironman.comic.<id>}). */
	public static final String W_MAGNETISM = "imw_magnetism";
	public static final String W_SEARCHLIGHT = "imw_searchlight";
	public static final String W_IMAGE = "imw_image_reproducer";
	public static final String W_OIL = "imw_oil_slick";
	public static final String W_TRACTOR = "imw_tractor_beam";
	public static final String W_POWER_TAP = "imw_power_tap";
	public static final String W_SHIELD = "imw_energy_shield";
	public static final String W_LASERS = "imw_wrist_lasers";
	public static final String W_ROCKETS = "imw_shoulder_rockets";
	public static final String W_PRESSOR = "imw_pressure_burst";
	public static final String W_BLADES = "imw_blades";
	/** v0.17.7 (user: "Mark 7: add shoulder miniguns to the weapon wheel please"). */
	public static final String W_MINIGUNS = "imw_shoulder_miniguns";
	// v0.18.11 (user): the Sentry Age suits' own wheel weapons (EraThreeBarriers, EraThreeArsenal)
	public static final String W_BARRIER_WALL = "imw_barrier_wall";
	public static final String W_BARRIER_DISC = "imw_barrier_disc";
	public static final String W_BARRIER_CAGE = "imw_barrier_cage";
	public static final String W_GUARDIAN_LINK = "imw_guardian_link";
	public static final String W_SMOKE = "imw_smoke_veil";
	public static final String W_DARTS = "imw_shock_darts";
	public static final String W_DECOY_DRONE = "imw_decoy_drone";
	public static final String W_GRAVITY_WELL = "imw_gravity_well";
	public static final String W_SOLAR_FLARE = "imw_solar_flare";
	public static final String W_METEOR = "imw_meteor_shot";
	public static final String W_SWARM = "imw_drone_swarm";
	public static final String W_AIRSTRIKE = "imw_airstrike";
	// v0.18.11 the Hulkbuster V2's own (EraThreeHulkbuster)
	public static final String W_JACKHAMMER = "imw_jackhammer_arm";
	public static final String W_CONTAINMENT = "imw_containment_cage";
	/** v0.18.11 Era IV. */
	public static final String W_RAZOR = "imw_razor_darts", W_WHIP = "imw_chain_whip",
			W_WATER = "imw_form_water", W_SPACE = "imw_form_space", W_FIRE = "imw_form_fire", W_STEALTH = "imw_form_stealth", W_ANCHOR = "imw_gravity_anchor",
			// the Mk XVI Extremis's own (ExtremisArsenal)
			W_X_CLOAK = "imw_ex_cloak", W_X_GRIPS = "imw_ex_grips", W_X_PULSE = "imw_ex_pulse", W_X_STORM = "imw_ex_storm", W_X_EMP = "imw_ex_emp",
			W_X_LASERS = "imw_ex_lasers", W_X_THOUGHT = "imw_ex_thought", W_X_SPLIT = "imw_ex_split", W_X_MIND = "imw_ex_mind", W_X_SATELLITE = "imw_ex_satellite", W_X_DISH = "imw_ex_dish";
	/** v0.18.11 (user: "more weapons in the weapon wheel"): the Mk XVII's arms ({@link BleedingEdgeArsenal}). */
	public static final String W_BE_CANNON = "imw_be_cannon", W_BE_GATLING = "imw_be_gatling", W_BE_SWORD = "imw_be_sword", W_BE_TASER = "imw_be_taser", W_BE_SAWS = "imw_be_saws", W_BE_RAIL = "imw_be_rail", W_BE_SONIC = "imw_be_sonic";
	/** The Mk XVIII's living metal ({@link EndoSymMoves}, {@link EndoSymArsenal}). */
	public static final String W_ES_SHELL = "imw_es_shell", W_ES_DOUBLE = "imw_es_double", W_ES_BUSTER = "imw_es_buster", W_ES_CANNONS = "imw_es_cannons", W_ES_LASH = "imw_es_lash",
			W_ES_GRAB = "imw_es_grab", W_ES_BLADE = "imw_es_blade", W_ES_SMOTHER = "imw_es_smother", W_ES_HAMMER = "imw_es_hammer";
	/** The Mk XIX's fifth form and its plates and light ({@link ModelPrimeArsenal}). */
	public static final String W_MP_BUSTER = "imw_mp_buster", W_MP_PULSE = "imw_mp_pulse", W_MP_LANCE = "imw_mp_lance", W_MP_BOW = "imw_mp_bow", W_MP_TRI = "imw_mp_tribeam";
	/** The Mk XX's ({@link GodkillerArsenal}). */
	public static final String W_GK_ORBITAL = "imw_gk_orbital", W_GK_HANDS = "imw_gk_hands", W_GK_LANCE = "imw_gk_lance", W_GK_CRUSH = "imw_gk_crush", W_GK_LIGHTNING = "imw_gk_lightning", W_GK_RING = "imw_gk_ring", W_GK_METEORS = "imw_gk_meteors", W_GK_OVERDRIVE = "imw_gk_overdrive";
	public static final String W_VERONICA = "imw_veronica_drop";
	/** Every wheel weapon, in a stable order. */
	public static final List<String> ALL_WEAPONS = List.of(W_MAGNETISM, W_SEARCHLIGHT, W_IMAGE, W_OIL, W_TRACTOR, W_POWER_TAP, W_SHIELD,
			W_LASERS, W_ROCKETS, W_PRESSOR, W_BLADES, W_MINIGUNS, W_BARRIER_WALL, W_BARRIER_DISC, W_BARRIER_CAGE, W_GUARDIAN_LINK,
			W_SMOKE, W_DARTS, W_DECOY_DRONE, W_GRAVITY_WELL, W_SOLAR_FLARE, W_METEOR, W_SWARM, W_AIRSTRIKE, W_JACKHAMMER, W_CONTAINMENT, W_VERONICA,
			W_RAZOR, W_WHIP, W_WATER, W_SPACE, W_FIRE, W_STEALTH, W_ANCHOR,
			W_X_CLOAK, W_X_GRIPS, W_X_PULSE, W_X_STORM, W_X_EMP, W_X_LASERS, W_X_THOUGHT, W_X_SPLIT, W_X_MIND, W_X_SATELLITE, W_X_DISH,
			W_BE_CANNON, W_BE_GATLING, W_BE_SWORD, W_BE_TASER, W_BE_SAWS, W_BE_RAIL, W_BE_SONIC,
			W_ES_SHELL, W_ES_DOUBLE, W_ES_BUSTER, W_ES_CANNONS, W_ES_LASH, W_ES_BLADE, W_ES_GRAB, W_ES_SMOTHER, W_ES_HAMMER,
			W_MP_BUSTER, W_MP_PULSE, W_MP_LANCE, W_MP_BOW, W_MP_TRI,
			W_GK_ORBITAL, W_GK_HANDS, W_GK_LANCE, W_GK_CRUSH, W_GK_LIGHTNING, W_GK_RING, W_GK_METEORS, W_GK_OVERDRIVE);

	/**
	 * One suit's numbers. Damage is per bolt / per arm / per rocket / per damage tick; {@code barrageShot} 0 = no barrage (the Mk 2's
	 * Shift+R is the Repulsor Flash instead). Weapon numbers scale with the tier.
	 */
	public record Spec(String suit, String prefix,
			float repulsor, int repulsorCooldown, float repulsorEnergy,
			float barrageShot, int barrageCooldown, float barrageEnergy,
			float chargedPerArm, int chargedCooldown, float chargedEnergy,
			float rocket, int rocketCooldown, float rocketEnergy,
			UnibeamKind unibeam, float unibeamDamage, int unibeamTicks, int unibeamCooldown, float unibeamEnergy, float unibeamPerSecond,
			List<String> weapons,
			float shieldMax, float laserDamage, float rocketletDamage, float pressorDamage) {

		/** Move ids, one set per suit ({@code <prefix>_repulsor} ...). */
		public String repulsorId() {
			return prefix + "_repulsor";
		}

		public String barrageId() {
			return prefix + "_barrage";
		}

		/** The Charged Repulsor's own cooldown key (hold R; it has no key of its own). */
		public String chargedId() {
			return prefix + "_charged";
		}

		public String rocketId() {
			return prefix + "_arm_rocket";
		}

		public String unibeamId() {
			return prefix + "_unibeam";
		}

		public String weaponId() {
			return prefix + "_weapon";
		}

		public String wheelId() {
			return prefix + "_wheel";
		}

		/** The Mk 2's Shift+R. */
		public String flashId() {
			return prefix + "_repulsor_flash";
		}

		public boolean hasBarrage() {
			return barrageShot > 0f;
		}

		/** One Shoulder Minigun round (v0.18.11: the later Sentry Age suits hit harder). */
		public float minigunDamage() {
			return switch (suit) {
				case "mark_14" -> 3.5f;
				case "mark_15" -> 4f;
				case "hulkbuster_2" -> 4.5f;
				default -> MINIGUN_DAMAGE;
			};
		}

		public boolean has(String weapon) {
			return weapons.contains(weapon);
		}
	}

	// ------------------------------------------------------------------ shared timings (all suits)
	/** R held this long (0.3 s) stops being a tap and starts charging (only if the charge is ready). */
	public static final int CHARGE_THRESHOLD_TICKS = 6;
	/** Charging this long (after the threshold) = full power; let go sooner = scaled from {@link #CHARGE_MIN_SCALE}. */
	public static final int CHARGE_FULL_TICKS = 20;
	public static final float CHARGE_MIN_SCALE = 0.5f;
	/** Held this long after the threshold it fires by itself. */
	public static final int CHARGE_MAX_HOLD_TICKS = 60;
	/** "great knockback". */
	public static final double CHARGED_KNOCK = 2.4;
	public static final double CHARGED_LIFT = 0.45;
	public static final double CHARGED_RANGE = 40.0;
	public static final int CHARGED_PIERCE = 2;
	public static final double REPULSOR_RANGE = 40.0;
	public static final double REPULSOR_KNOCK = 0.8;

	/** The barrage: 10 shots, one every this many ticks, alternating palms; it fires on its own (not held). */
	public static final int BARRAGE_SHOTS = 10;
	public static final int BARRAGE_EVERY_TICKS = 3;
	public static final double BARRAGE_SPREAD_DEG = 2.5;

	/** Arm Rocket: speed, splash, blast radius (the Mk I rocket's exact blast; breaks blocks under the terrain rules). */
	public static final double ROCKET_SPEED = 1.6;
	public static final float ROCKET_SPLASH_SHARE = 0.5f;
	public static final float ROCKET_RADIUS = 3.0f;

	/** Every Unibeam charges 1 s first ("player charges up the unibeam for 1 second"). */
	public static final int UNIBEAM_CHARGE_TICKS = 20;
	/** Mk 2 cone. */
	public static final double CONE_RANGE = 14.0;
	public static final double CONE_HALF_DEG = 28.0;
	public static final double CONE_KNOCK = 1.8;
	/** A sustained Unibeam deals its damage once per damage tick of this many ticks (0.5 s). */
	public static final int UNIBEAM_DAMAGE_EVERY_TICKS = 10;
	public static final double UNIBEAM_RANGE = 36.0;
	public static final double UNIBEAM_WIDTH = 1.0;
	public static final float UNIBEAM_CLASH_POWER = 1.5f;

	/** The heat vent (user: 100, fills so the beam fires 10 s straight, vents 4 a second, locked at 100 until expelled). */
	public static final float VENT_MAX = 100f;
	public static final float VENT_FILL_PER_SECOND = VENT_MAX / 10f;
	public static final float VENT_COOL_PER_SECOND = 4f;
	/** Wrist lasers share the bar: they fill it this fast (16.7 s straight). */
	public static final float VENT_LASER_FILL_PER_SECOND = 6f;
	/** "move goes on cooldown if player stops using it". */
	public static final int VENT_RELEASE_COOLDOWN_TICKS = 3 * 20;

	/** Shift + V held this long opens the wheel; a shorter Shift + V tap is the weapon's alt action. */
	public static final int WHEEL_HOLD_TICKS = 6;

	// ------------------------------------------------------------------ the per-suit tables
	private static final Map<String, Spec> BY_SUIT = new LinkedHashMap<>();

	private static int s(double seconds) {
		return (int) Math.round(seconds * 20.0);
	}

	private static void put(Spec spec) {
		BY_SUIT.put(spec.suit(), spec);
	}

	static {
		// MARK 2 (mark_1_v2): user -- hold R 14 x2, Z 16 / 6 s, Shift+Z 1 s charge -> 50 cone / 16 s; wheel Magnetism, Searchlight,
		// Image Reproducer. No barrage (Shift+R = Repulsor Flash).
		put(new Spec("mark_1_v2", "im2",
				12f, s(1), 8f,
				0f, s(6), 10f,
				14f, s(6), 20f,
				16f, s(6), 15f,
				UnibeamKind.CONE, 50f, 0, s(16), 30f, 0f,
				List.of(W_MAGNETISM, W_SEARCHLIGHT, W_IMAGE),
				0f, 0f, 0f, 0f));
		// MARK 3 (mark_iii): user -- Shift+R 10 x 7, hold R 14 x2, Z 16 / 6 s, Shift+Z 1 s charge -> 8 s at 12 a second; wheel Oil
		// Slick, Tractor Beam, Power Tap, Searchlight, Energy Shield. 12 a second = 6 per 0.5 s damage tick.
		put(new Spec("mark_iii", "im3",
				12f, s(1), 8f,
				7f, s(8), 25f,
				14f, s(5), 20f,
				16f, s(6), 15f,
				UnibeamKind.TIMED, 12f * UNIBEAM_DAMAGE_EVERY_TICKS / 20f, s(8), s(20), 30f, 0f,
				List.of(W_OIL, W_TRACTOR, W_POWER_TAP, W_SEARCHLIGHT, W_SHIELD),
				60f, 0f, 0f, 0f));
		// MARK 8 (mark_vii): mine, between the Mk 3 and the Mk 6 -- Mk 6's weapons.
		put(new Spec("mark_vii", "im8",
				13f, 10, 8f, // repulsor 0.5 s (user: "for mark 6, 7, 8 and 9 lower repulsor blast cooldown to 0.5 seconds")
				8f, s(8), 25f,
				15f, s(4), 20f,
				17f, s(6), 15f,
				UnibeamKind.VENTED, 13f, 0, VENT_RELEASE_COOLDOWN_TICKS, 15f, 10f,
				List.of(W_OIL, W_TRACTOR, W_POWER_TAP, W_SEARCHLIGHT, W_LASERS, W_ROCKETS, W_SHIELD),
				80f, 5f, 7f, 0f));
		// MARK 6 (mark_2): user -- Shift+R 10 x 9, hold R 16 x2, Z 18 / 6 s, Shift+Z vented, 14 a damage tick.
		put(new Spec("mark_2", "im6",
				14f, 10, 8f,
				9f, s(8), 25f,
				16f, s(3), 20f,
				18f, s(6), 15f,
				UnibeamKind.VENTED, 14f, 0, VENT_RELEASE_COOLDOWN_TICKS, 15f, 10f,
				List.of(W_OIL, W_TRACTOR, W_POWER_TAP, W_SEARCHLIGHT, W_LASERS, W_ROCKETS, W_SHIELD),
				90f, 6f, 8f, 0f));
		// MARK 9 (mark_9): mine, between the Mk 6 and the Mk 7 (the midpoints) -- the Mk 7's weapons minus the blades.
		put(new Spec("mark_9", "im9",
				15f, 10, 9f,
				10.5f, s(8), 28f,
				17.5f, s(3), 22f,
				19f, s(6), 16f,
				UnibeamKind.VENTED, 15.5f, 0, VENT_RELEASE_COOLDOWN_TICKS, 16f, 11f,
				List.of(W_OIL, W_TRACTOR, W_POWER_TAP, W_SEARCHLIGHT, W_LASERS, W_ROCKETS, W_PRESSOR, W_SHIELD),
				110f, 7f, 9f, 14f));
		// MARK 7 (mark_6, Silver Centurion): user -- Shift+R 10 x 12, hold R 19 x2, Z 20 / 6 s, Shift+Z vented, 17 a damage tick.
		put(new Spec("mark_6", "im7",
				17f, 10, 12f,
				12f, s(8), 30f,
				19f, s(3), 24f,
				20f, s(6), 18f,
				UnibeamKind.VENTED, 17f, 0, VENT_RELEASE_COOLDOWN_TICKS, 18f, 12f,
				List.of(W_OIL, W_TRACTOR, W_POWER_TAP, W_SEARCHLIGHT, W_LASERS, W_ROCKETS, W_MINIGUNS, W_PRESSOR, W_BLADES, W_SHIELD),
				120f, 8f, 10f, 15f));
		// v0.18.11 Era III (docs/IRONMAN_ERA3_PLAN.md) -- MARK 11 SENTINEL: the biggest Energy Shield, 180
		put(new Spec("mark_11", "im11",
				18f, 10, 12f,
				12f, s(8), 30f,
				20f, s(3), 24f,
				22f, s(6), 18f,
				UnibeamKind.VENTED, 18f, 0, VENT_RELEASE_COOLDOWN_TICKS, 18f, 12f,
				List.of(W_SHIELD, W_BARRIER_WALL, W_BARRIER_DISC, W_BARRIER_CAGE, W_GUARDIAN_LINK, W_LASERS, W_ROCKETS, W_MINIGUNS, W_PRESSOR, W_POWER_TAP),
				180f, 8f, 10f, 16f));
		// MARK 12 WRAITH: the lightest hitter of Era III
		put(new Spec("mark_12", "im12",
				16f, 10, 12f,
				10f, s(8), 28f,
				19f, s(3), 24f,
				19f, s(6), 18f,
				UnibeamKind.VENTED, 16f, 0, VENT_RELEASE_COOLDOWN_TICKS, 18f, 12f,
				List.of(W_BLADES, W_SMOKE, W_DARTS, W_DECOY_DRONE, W_LASERS, W_ROCKETS, W_PRESSOR, W_TRACTOR, W_POWER_TAP, W_SHIELD),
				90f, 7f, 9f, 14f));
		// MARK 13 STARBOUND (mark_14): the strongest Unibeam of Era III
		put(new Spec("mark_14", "im14",
				18f, 10, 12f,
				12f, s(8), 28f,
				21f, s(3), 24f,
				21f, s(6), 18f,
				UnibeamKind.VENTED, 20f, 0, VENT_RELEASE_COOLDOWN_TICKS, 18f, 12f,
				List.of(W_LASERS, W_GRAVITY_WELL, W_SOLAR_FLARE, W_METEOR, W_ROCKETS, W_MINIGUNS, W_PRESSOR, W_TRACTOR, W_POWER_TAP, W_SHIELD),
				110f, 9f, 10f, 16f));
		// MARK 14 LEGION COMMAND (mark_15): the biggest shield and arsenal of Era III
		put(new Spec("mark_15", "im15",
				20f, 10, 12f,
				13f, s(8), 30f,
				22f, s(3), 24f,
				23f, s(6), 18f,
				UnibeamKind.VENTED, 20f, 0, VENT_RELEASE_COOLDOWN_TICKS, 18f, 12f,
				List.of(W_LASERS, W_SWARM, W_AIRSTRIKE, W_ROCKETS, W_MINIGUNS, W_BLADES, W_PRESSOR, W_TRACTOR, W_POWER_TAP, W_SHIELD),
				150f, 10f, 12f, 17f));
		// MARK 15 HULKBUSTER V2: the heaviest hits of Era III, slower between shots and hungrier
		put(new Spec("hulkbuster_2", "imhb2",
				24f, 14, 15f,
				14f, s(9), 36f,
				26f, s(4), 30f,
				28f, s(6), 22f,
				UnibeamKind.VENTED, 22f, 0, VENT_RELEASE_COOLDOWN_TICKS, 22f, 15f,
				List.of(W_JACKHAMMER, W_CONTAINMENT, W_VERONICA, W_LASERS, W_ROCKETS, W_MINIGUNS, W_PRESSOR, W_TRACTOR, W_POWER_TAP, W_SHIELD),
				200f, 11f, 13f, 19f));
		// v0.18.11 Era IV (docs/IRONMAN_ERA4_PLAN.md) -- MARK 16 EXTREMIS: real plates
		put(new Spec("mark_16", "im16",
				22f, 10, 12f,
				14f, s(8), 30f,
				24f, s(3), 24f,
				25f, s(6), 18f,
				UnibeamKind.VENTED, 22f, 0, VENT_RELEASE_COOLDOWN_TICKS, 18f, 12f,
				List.of(W_X_CLOAK, W_X_GRIPS, W_X_PULSE, W_SHIELD, W_X_STORM, W_X_SPLIT, W_X_EMP, W_X_LASERS, W_X_THOUGHT, W_X_MIND, W_X_SATELLITE, W_X_DISH),
				150f, 0f, 0f, 0f));
		// MARK 17 BLEEDING EDGE: a nanite shield of 200
		put(new Spec("mark_17", "im17",
				24f, 10, 12f,
				15f, s(8), 30f,
				26f, s(3), 24f,
				27f, s(6), 18f,
				UnibeamKind.VENTED, 24f, 0, VENT_RELEASE_COOLDOWN_TICKS, 18f, 12f,
				List.of(W_SHIELD, W_RAZOR, W_WHIP, W_BE_CANNON, W_BE_GATLING, W_BE_SWORD, W_BE_TASER, W_BE_SAWS, W_BE_RAIL, W_BE_SONIC),
				200f, 0f, 0f, 0f));
		// MARK 18 ENDO-SYM: half its shield is energy
		put(new Spec("mark_18", "im18",
				24f, 10, 12f,
				15f, s(8), 30f,
				26f, s(3), 24f,
				27f, s(6), 18f,
				UnibeamKind.VENTED, 24f, 0, VENT_RELEASE_COOLDOWN_TICKS, 18f, 12f,
				List.of(W_SHIELD, W_ES_SHELL, W_ES_DOUBLE, W_ES_BUSTER, W_ES_CANNONS, W_ES_LASH, W_ES_BLADE, W_ES_GRAB, W_ES_SMOTHER, W_ES_HAMMER),
				220f, 0f, 0f, 0f));
		// MARK 19 MODEL PRIME: an energy shield, and a form for every place
		put(new Spec("mark_19", "im19",
				26f, 10, 13f,
				16f, s(8), 33f,
				28f, s(3), 26f,
				29f, s(6), 20f,
				UnibeamKind.VENTED, 26f, 0, VENT_RELEASE_COOLDOWN_TICKS, 20f, 14f,
				List.of(W_SHIELD, W_WATER, W_SPACE, W_FIRE, W_STEALTH, W_MP_BUSTER, W_MP_PULSE, W_MP_LANCE, W_MP_BOW, W_MP_TRI),
				300f, 0f, 0f, 0f));
		// MARK 20 GODKILLER: the strongest of everything, and the hungriest
		put(new Spec("mark_20", "im20",
				28f, 10, 18f,
				17f, s(8), 48f,
				30f, s(3), 36f,
				32f, s(6), 30f,
				UnibeamKind.VENTED, 28f, 0, VENT_RELEASE_COOLDOWN_TICKS, 30f, 24f,
				List.of(W_SHIELD, W_ANCHOR, W_GK_ORBITAL, W_GK_HANDS, W_GK_LANCE, W_GK_CRUSH, W_GK_LIGHTNING, W_GK_RING, W_GK_METEORS, W_GK_OVERDRIVE),
				400f, 0f, 0f, 0f));
	}

	private ArmourySpec() {
	}

	/** The table for this suit, or null (not an armoury suit). */
	public static Spec of(String suitId) {
		return suitId == null ? null : BY_SUIT.get(suitId);
	}

	public static boolean isArmoury(String suitId) {
		return of(suitId) != null;
	}

	/** Every armoury suit's table, in tier order Mk 2, 3, 8, 6, 9, 7. */
	public static java.util.Collection<Spec> all() {
		return BY_SUIT.values();
	}

	public static boolean isWeapon(String id) {
		return id != null && ALL_WEAPONS.contains(id);
	}

	// ------------------------------------------------------------------ weapon numbers (shared; the per-tier ones are in the Spec)
	/** Energy Shield: drains this a second while up; after a hit it waits {@link #SHIELD_REGEN_DELAY_TICKS}, then refills. */
	public static final float SHIELD_ENERGY_PER_SECOND = 3f;
	public static final float SHIELD_RAISE_ENERGY = 10f;

	/** v0.18.11 (user: "these barrier abilities need to take more power"): the Sentinel's shield costs more, and what it stops costs too. */
	public static float shieldRaiseEnergy(String suitId) {
		return EraThreeSentinel.SUIT.equals(suitId) ? EraThreeBarriers.SHIELD_RAISE_ENERGY : SHIELD_RAISE_ENERGY;
	}

	public static float shieldEnergyPerSecond(String suitId) {
		return EraThreeSentinel.SUIT.equals(suitId) ? EraThreeBarriers.SHIELD_ENERGY_PER_SECOND : SHIELD_ENERGY_PER_SECOND;
	}

	public static final int SHIELD_REGEN_DELAY_TICKS = 3 * 20;
	/** Refills this share of its max a second (down or up, not broken). */
	public static final float SHIELD_REGEN_SHARE_PER_SECOND = 0.08f;
	/** Broken: down for this long, then back at full. */
	public static final int SHIELD_BROKEN_TICKS = 12 * 20;
	public static final double SHIELD_RADIUS = 1.8;

	/** Wrist Lasers: a damage pulse every this many ticks, twin beams from the wrists. */
	public static final int LASER_PULSE_TICKS = 5;
	public static final double LASER_RANGE = 28.0;
	public static final float LASER_ENERGY_PER_SECOND = 8f;
	public static final float LASER_CLASH_POWER = 0.9f;

	/** Shoulder Rockets: a homing volley; each breaks blocks like the Arm Rocket (smaller blast). */
	public static final int ROCKETLET_COUNT = 4;
	public static final double ROCKETLET_SPEED = 1.2;
	public static final float ROCKETLET_RADIUS = 1.8f;
	public static final int ROCKETLET_COOLDOWN_TICKS = 6 * 20;
	public static final float ROCKETLET_ENERGY = 15f;
	public static final double ROCKETLET_RANGE = 32.0;
	public static final double ROCKETLET_CONE_DEG = 30.0;

	/** Pressure Burst (the Centurion's pressor): a 7-block cone shove; Shift + tap V = the pulse barrage. */
	public static final double PRESSOR_RANGE = 7.0;
	public static final double PRESSOR_HALF_DEG = 40.0;
	public static final double PRESSOR_KNOCK = 2.6;
	public static final double PRESSOR_LIFT = 0.5;
	public static final int PRESSOR_COOLDOWN_TICKS = 5 * 20;
	public static final float PRESSOR_ENERGY = 15f;
	public static final int PRESSOR_BARRAGE_COOLDOWN_TICKS = 10 * 20;
	public static final float PRESSOR_BARRAGE_ENERGY = 30f;

	/** Power Tap: channel 3 s; redstone power within 4 = +40%, a mob on the aim within 8 = drained (+5% a pulse), else +10%. */
	public static final int TAP_TICKS = 3 * 20;
	public static final int TAP_RADIUS = 4;
	public static final double TAP_MOB_RANGE = 8.0;
	public static final float TAP_REDSTONE_SHARE = 0.40f;
	public static final float TAP_AMBIENT_SHARE = 0.10f;
	public static final float TAP_MOB_SHARE_PER_PULSE = 0.05f;
	public static final float TAP_MOB_DAMAGE = 4f;
	public static final int TAP_PULSE_TICKS = 10;
	public static final int TAP_COOLDOWN_TICKS = 20 * 20;

	/** Chest Searchlight: Blindness / Slowness given to what it holds on (on top of the Mk 2 lamp's glow and lose-target). */
	public static final int SEARCHLIGHT_BLIND_TICKS = 40;
	public static final float SEARCHLIGHT_ENERGY_PER_SECOND = 1f;

	/** Magnetism (Mk 2): V push (reverse magnetism), Shift + tap V pull. */
	public static final int MAGNET_PUSH_COOLDOWN_TICKS = 10 * 20;
	public static final float MAGNET_PUSH_ENERGY = 20f;
	public static final float MAGNET_PUSH_DAMAGE = 10f;
	public static final int MAGNET_PULL_COOLDOWN_TICKS = 6 * 20;
	public static final float MAGNET_PULL_ENERGY = 8f;

	/** Image Reproducer (Mk 2): clones in the Mk 2 armour. */
	public static final int IMAGE_COUNT = 3;
	public static final int IMAGE_TICKS = 10 * 20;
	public static final int IMAGE_COOLDOWN_TICKS = 15 * 20;
	public static final float IMAGE_ENERGY = 20f;

	/** Oil Slick: the Mk 3's spray on its own reserve (no energy, no cooldown). Tractor Beam: the shared Mk IV beam. */
	public static final float TRACTOR_ENERGY_PER_SECOND = 4f;
	public static final int TRACTOR_COOLDOWN_TICKS = 10 * 20;

	/**
	 * Shoulder Miniguns (Mk 7, my numbers on its tier): hold V -- the barrels spin up for {@link #MINIGUN_SPINUP_TICKS}, then a round every
	 * {@link #MINIGUN_EVERY_TICKS} from alternating shoulders (10 a second), each a hitscan tracer with {@link #MINIGUN_SPREAD_DEG} of spread:
	 * {@link #MINIGUN_DAMAGE} to the first thing on its line (30 a second sustained -- the Mk 7 lasers are 32, its Unibeam 34). They heat the
	 * shared vent ({@link #VENT_MINIGUN_FILL_PER_SECOND}: 20 s straight to full) and drain {@link #MINIGUN_ENERGY_PER_SECOND}. Projectiles,
	 * not a beam: no BeamClash.
	 */
	public static final int MINIGUN_SPINUP_TICKS = 8;
	public static final int MINIGUN_EVERY_TICKS = 2;
	public static final float MINIGUN_DAMAGE = 3f;
	public static final double MINIGUN_SPREAD_DEG = 2.5;
	public static final double MINIGUN_RANGE = 36.0;
	public static final float VENT_MINIGUN_FILL_PER_SECOND = 5f;
	public static final float MINIGUN_ENERGY_PER_SECOND = 6f;

	/** Blades (Mk 7): deploy / retract the Centurion blades; Shift + tap V = the Blade Whirl. */
	public static final float BLADES_DEPLOY_ENERGY = 15f;
	public static final float BLADES_ENERGY_PER_SECOND = 1.5f;

	/** Mk 2 Shift+R Repulsor Flash (mine; the Mk 2 has no barrage): a short blinding palm flash. */
	public static final float FLASH_DAMAGE = 12f; // v0.17.7 (user): "increase repulsor flash damage to 12 damage please"
	public static final double FLASH_RANGE = 8.0;
	public static final double FLASH_HALF_DEG = 40.0;
	public static final int FLASH_BLIND_TICKS = 50;
	public static final int FLASH_COOLDOWN_TICKS = 6 * 20;
	public static final float FLASH_ENERGY = 10f;
}
