package com.projecthero.mod.luffy;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * v0.18.7 Luffy: the move table -- every Gear's twelve moves as data ({@link LuffyKit} runs them by {@link Kind}). Ids are
 * {@code <gear>_<slot>}; their names are {@code projecthero.luffy.move.<id>} and {@code .desc}.
 *
 * <pre>
 *   slot  key         Base        Gear 2            Gear 3             Boundman        Snakeman           Tankman              Gear 5
 *   r     R           Pistol      Jet Pistol        Gigant Pistol      Kong Gun        Jet Culverin       Cannon Fist          Dawn Pistol
 *   sr    Shift+R     Gatling     Jet Gatling       Elephant Gatling   Kong Organ      Black Mamba        Tank Gatling         Dawn Gatling
 *   g     G           Rifle       Jet Rifle         Gigant Rifle       Rhino Schneider Python             Chaser               Lightning Grab
 *   hg    hold G      Bazooka     Jet Bazooka       Elephant Gun       Leo Bazooka     Snake Bazooka      Cannonball Release   Dawn Bazooka
 *   sg    Shift+G     Whip        Jet Whip          Gigant Whip        Bound Whip      Snake Whip         Tank Stomp           Ground Grab
 *   x     X           Rocket      Jet Rocket        Gigant Rocket      Bounce Flight   Snake Dash         Tank Roll            Cloud Step
 *   sx    Shift+X     Rubber Swing Jet Step         Rubber Swing       Bound Leap      Coil Dodge         Brace                Toon Dodge
 *   c     C           Balloon     Jet Balloon       Gigant Balloon     Kong Guard      Snake Guard        Absorb               Nika Balloon
 *   sc    Shift+C     Stamp       Jet Stamp         Gigant Stamp       Rhino Stamp     Jet Stamp Gatling  Tank Stamp           Dawn Stamp
 *   z     tap Z       Gum-Gum Axe Jet Spear         Gigant Axe         Kong Rifle      King Cobra         Champion Rifle       Dawn Rocket
 *   hz    hold Z      Gum-Gum Storm Red Hawk        Grizzly Magnum     King Kong Gun   Black Mamba Storm  Tank Burst           Bajrang Gun
 *   sz    Shift+Z     Spear Rush  Jet Culverin Dash Gigant Rocket Strike Rhino Rush    Python Blitz       Cannonball Dive      Nika Lightning Dash
 * </pre>
 *
 * Damage matches Thor: normal moves 22-30, areas and big hitters 45-60, cap 60; Gear 5's supers 70-100 (cap 100).
 */
public final class LuffyMoves {
	/** What a move does. */
	public enum Kind {
		/** A stretched punch / kick down the look line: the first creature in reach (homing: the best one in a cone). */
		PUNCH,
		/** Many punches into the cone in front over a short time. */
		GATLING,
		/** Both palms: a short, heavy shove. */
		BAZOOKA,
		/** A leg sweep round him. */
		WHIP,
		/** A huge blow landing at the aimed point after a wind-up (axes, guns, magnums). */
		SLAM,
		/** A storm of blows on everything in a wide area ahead. */
		STORM,
		/** Teleport-strike: through the air to the target, then the blow. */
		DASH_STRIKE,
		/** Grab what he aims at and slingshot himself to it. */
		ROCKET,
		/** Grab a block above / ahead and swing. */
		SWING,
		/** A blink dash. */
		BLINK,
		/** A guard: hits cut, arrows and shots bounce back. */
		GUARD,
		/** Tankman: store what hits him. */
		ABSORB,
		/** Tankman: fire the stored damage back. */
		RELEASE,
		/** Free flight on / off. */
		FLIGHT,
		/** A huge bouncing leap. */
		LEAP,
		/** A rolling / slithering charge that hits everything on the way. */
		ROLL,
		/** A moment of untouchable dodging. */
		DODGE,
		/** No knockback, less damage, for a while. */
		BRACE,
		/** Gear 5: lift the ground like rubber and fling it (block displays only; nothing is broken). */
		GROUND_GRAB,
		/** Gear 5: catch a lightning bolt and throw it. */
		LIGHTNING_GRAB
	}

	/** The twelve slots, in the order of the table. */
	public static final String[] SLOTS = { "r", "sr", "g", "hg", "sg", "x", "sx", "c", "sc", "z", "hz", "sz" };
	/** The key each slot shows. */
	public static final String[] SLOT_KEYS = { "R", "Shift+R", "G", "Hold G", "Shift+G", "X", "Shift+X", "C", "Shift+C", "Tap Z", "Hold Z", "Shift+Z" };

	/**
	 * One move.
	 *
	 * @param damage  each blow (GATLING / STORM: each of {@code hits})
	 * @param range   reach in blocks (PUNCH, DASH_STRIKE, ROCKET), or the slam's aim distance
	 * @param radius  area round the blow (0 = the one target)
	 * @param cost    stamina
	 * @param cooldown ticks
	 * @param hits    blows (GATLING / STORM), or ticks (GUARD / DODGE / BRACE / ABSORB / ROLL)
	 * @param knock   knockback strength
	 * @param scale   how big the limb is drawn (Gear 3's giant fist 4-6, Gear 5's Bajrang Gun 12)
	 * @param flags   {@link #HOMING}, {@link #NO_WALLS}, {@link #FIRE}, {@link #FOOT}, {@link #LIFT}, {@link #TWIST}, {@link #LIGHTNING}
	 */
	public record Move(String id, LuffyGear gear, String slot, Kind kind, float damage, double range, double radius, float cost,
			int cooldown, int hits, float knock, float scale, int flags) {
		public String nameKey() {
			return "projecthero.luffy.move." + id;
		}

		public String descKey() {
			return nameKey() + ".desc";
		}

		public boolean has(int flag) {
			return (flags & flag) != 0;
		}

		/** The whole move's damage (every blow). */
		public float total() {
			return kind == Kind.GATLING || kind == Kind.STORM ? damage * hits : damage;
		}
	}

	public static final int HOMING = 1, NO_WALLS = 2, FIRE = 4, FOOT = 8, LIFT = 16, TWIST = 32, LIGHTNING = 64, CURVE = 128;

	private static final Map<String, Move> BY_ID = new LinkedHashMap<>();
	private static final Map<LuffyGear, List<Move>> BY_GEAR = new EnumMap<>(LuffyGear.class);

	private static void add(LuffyGear gear, String slot, Kind kind, float damage, double range, double radius, float cost, int cooldown, int hits,
			float knock, float scale, int flags) {
		Move m = new Move(gear.key + "_" + slot, gear, slot, kind, damage, range, radius, cost, cooldown, hits, knock, scale, flags);
		BY_ID.put(m.id(), m);
		BY_GEAR.computeIfAbsent(gear, g -> new ArrayList<>()).add(m);
	}

	static {
		LuffyGear g = LuffyGear.BASE;
		//          slot  kind               dmg   range rad  cost  cd   hits knock scale flags
		add(g, "r", Kind.PUNCH, 22f, 12, 0, 3f, 16, 1, 0.9f, 1f, 0);
		add(g, "sr", Kind.GATLING, 5f, 9, 2.0, 8f, 60, 6, 0.15f, 1f, 0);
		add(g, "g", Kind.PUNCH, 28f, 12, 0, 6f, 40, 1, 1.6f, 1f, TWIST);
		add(g, "hg", Kind.BAZOOKA, 30f, 7, 1.5, 8f, 80, 1, 2.6f, 1f, 0);
		add(g, "sg", Kind.WHIP, 22f, 5, 5, 6f, 60, 1, 1.2f, 1f, FOOT);
		add(g, "x", Kind.ROCKET, 22f, 24, 0, 4f, 30, 1, 1.2f, 1f, 0);
		add(g, "sx", Kind.SWING, 0f, 22, 0, 3f, 40, 1, 0f, 1f, 0);
		add(g, "c", Kind.GUARD, 0f, 0, 0, 5f, 120, 60, 1.0f, 2.5f, 0);
		add(g, "sc", Kind.PUNCH, 26f, 10, 0, 5f, 50, 1, 1.0f, 1f, FOOT | LIFT);
		add(g, "z", Kind.SLAM, 45f, 8, 3, 15f, 200, 1, 1.4f, 1.5f, FOOT);
		add(g, "hz", Kind.STORM, 4f, 10, 6, 20f, 400, 12, 0.2f, 1f, 0);
		add(g, "sz", Kind.DASH_STRIKE, 30f, 28, 2, 12f, 300, 1, 1.8f, 1f, 0);

		g = LuffyGear.GEAR2;
		add(g, "r", Kind.PUNCH, 26f, 16, 0, 4f, 12, 1, 1.0f, 1f, 0);
		add(g, "sr", Kind.GATLING, 4f, 12, 2.2, 10f, 45, 10, 0.12f, 1f, 0);
		add(g, "g", Kind.PUNCH, 30f, 16, 0, 7f, 30, 1, 1.8f, 1f, TWIST);
		add(g, "hg", Kind.BAZOOKA, 35f, 9, 1.8, 10f, 60, 1, 3.0f, 1f, 0);
		add(g, "sg", Kind.WHIP, 26f, 6, 6, 7f, 45, 1, 1.4f, 1f, FOOT);
		add(g, "x", Kind.ROCKET, 26f, 30, 0, 5f, 20, 1, 1.4f, 1f, 0);
		add(g, "sx", Kind.BLINK, 0f, 9, 0, 4f, 24, 1, 0f, 1f, 0);
		add(g, "c", Kind.GUARD, 0f, 0, 0, 6f, 100, 60, 1.2f, 2.5f, 0);
		add(g, "sc", Kind.PUNCH, 28f, 14, 0, 6f, 40, 1, 1.2f, 1f, FOOT | LIFT);
		add(g, "z", Kind.PUNCH, 45f, 18, 1.5, 15f, 160, 1, 2.0f, 1.2f, TWIST);
		add(g, "hz", Kind.SLAM, 55f, 12, 5, 25f, 360, 1, 2.0f, 1.6f, FIRE);
		add(g, "sz", Kind.DASH_STRIKE, 45f, 34, 2.5, 18f, 240, 1, 2.2f, 1f, 0);

		g = LuffyGear.GEAR3;
		add(g, "r", Kind.PUNCH, 45f, 14, 3, 14f, 50, 1, 2.4f, 5f, 0);
		add(g, "sr", Kind.GATLING, 10f, 12, 3.5, 22f, 120, 6, 0.6f, 4f, 0);
		add(g, "g", Kind.PUNCH, 50f, 14, 3, 16f, 70, 1, 3.0f, 5f, TWIST);
		add(g, "hg", Kind.SLAM, 55f, 12, 5, 20f, 140, 1, 2.6f, 6f, 0);
		add(g, "sg", Kind.WHIP, 45f, 7, 7, 16f, 100, 1, 2.2f, 4f, FOOT);
		add(g, "x", Kind.ROCKET, 45f, 24, 3, 12f, 50, 1, 2.0f, 4f, 0);
		add(g, "sx", Kind.SWING, 0f, 22, 0, 6f, 50, 1, 0f, 1f, 0);
		add(g, "c", Kind.GUARD, 0f, 0, 0, 12f, 140, 80, 2.0f, 5f, 0);
		add(g, "sc", Kind.SLAM, 45f, 10, 4, 15f, 90, 1, 2.0f, 5f, FOOT | LIFT);
		add(g, "z", Kind.SLAM, 55f, 9, 6, 25f, 260, 1, 2.6f, 6f, FOOT);
		add(g, "hz", Kind.SLAM, 60f, 12, 6, 30f, 480, 1, 3.0f, 6f, TWIST);
		add(g, "sz", Kind.DASH_STRIKE, 55f, 28, 4, 25f, 360, 1, 3.0f, 5f, 0);

		g = LuffyGear.BOUNDMAN;
		add(g, "r", Kind.PUNCH, 50f, 20, 3, 8f, 40, 1, 2.8f, 3f, 0);
		add(g, "sr", Kind.GATLING, 7f, 14, 3, 14f, 90, 8, 0.5f, 3f, 0);
		add(g, "g", Kind.PUNCH, 48f, 16, 2.5, 9f, 60, 1, 3.0f, 2f, FOOT);
		add(g, "hg", Kind.BAZOOKA, 55f, 10, 2.5, 12f, 100, 1, 3.6f, 3f, 0);
		add(g, "sg", Kind.WHIP, 40f, 7, 6, 9f, 80, 1, 2.2f, 2f, FOOT);
		add(g, "x", Kind.FLIGHT, 0f, 0, 0, 0f, 10, 1, 0f, 1f, 0);
		add(g, "sx", Kind.LEAP, 0f, 18, 0, 4f, 30, 1, 0f, 1f, 0);
		add(g, "c", Kind.GUARD, 0f, 0, 0, 8f, 120, 60, 2.2f, 3f, 0);
		add(g, "sc", Kind.SLAM, 45f, 10, 4, 10f, 80, 1, 2.4f, 2f, FOOT | LIFT);
		add(g, "z", Kind.PUNCH, 55f, 22, 3.5, 15f, 200, 1, 3.4f, 3.5f, TWIST);
		add(g, "hz", Kind.SLAM, 60f, 16, 8, 25f, 400, 1, 3.4f, 8f, 0);
		add(g, "sz", Kind.DASH_STRIKE, 55f, 34, 3.5, 18f, 300, 1, 3.0f, 2f, FOOT);

		g = LuffyGear.SNAKEMAN;
		add(g, "r", Kind.PUNCH, 30f, 30, 0, 6f, 20, 1, 1.4f, 1.5f, HOMING | CURVE);
		add(g, "sr", Kind.GATLING, 4f, 24, 2.5, 12f, 60, 12, 0.15f, 1.5f, HOMING | CURVE);
		add(g, "g", Kind.PUNCH, 35f, 30, 0, 8f, 40, 1, 1.6f, 1.5f, HOMING | NO_WALLS | CURVE);
		add(g, "hg", Kind.BAZOOKA, 45f, 12, 2, 10f, 80, 1, 3.0f, 1.5f, HOMING | CURVE);
		add(g, "sg", Kind.WHIP, 30f, 8, 7, 8f, 60, 1, 1.6f, 1.5f, FOOT);
		add(g, "x", Kind.ROLL, 24f, 16, 1.5, 6f, 30, 10, 1.0f, 1f, 0);
		add(g, "sx", Kind.DODGE, 0f, 4, 0, 4f, 40, 16, 0f, 1f, 0);
		add(g, "c", Kind.GUARD, 0f, 0, 0, 7f, 100, 50, 1.4f, 1.5f, 0);
		add(g, "sc", Kind.GATLING, 5f, 14, 2.2, 10f, 70, 8, 0.4f, 1.5f, FOOT | HOMING | CURVE);
		add(g, "z", Kind.PUNCH, 55f, 36, 2, 15f, 180, 1, 2.6f, 2f, HOMING | NO_WALLS | CURVE);
		add(g, "hz", Kind.STORM, 3.75f, 16, 8, 25f, 400, 16, 0.2f, 1.5f, HOMING | CURVE);
		add(g, "sz", Kind.DASH_STRIKE, 50f, 40, 2.5, 18f, 260, 1, 2.4f, 1.5f, CURVE);

		g = LuffyGear.TANKMAN;
		add(g, "r", Kind.PUNCH, 35f, 12, 2, 7f, 30, 1, 2.4f, 2.5f, 0);
		add(g, "sr", Kind.GATLING, 5f, 10, 2.5, 12f, 80, 8, 0.4f, 2.5f, 0);
		add(g, "g", Kind.ROLL, 40f, 18, 2.5, 9f, 60, 14, 2.2f, 1f, 0);
		add(g, "hg", Kind.RELEASE, 0f, 16, 3, 6f, 100, 1, 3.4f, 3f, 0);
		add(g, "sg", Kind.SLAM, 40f, 0, 6, 9f, 80, 1, 2.0f, 1f, FOOT | LIFT);
		add(g, "x", Kind.ROLL, 22f, 16, 2, 5f, 30, 10, 1.6f, 1f, 0);
		add(g, "sx", Kind.BRACE, 0f, 0, 0, 5f, 120, 100, 0f, 1f, 0);
		add(g, "c", Kind.ABSORB, 0f, 0, 0, 6f, 100, 80, 0f, 1f, 0);
		add(g, "sc", Kind.PUNCH, 40f, 10, 2.5, 8f, 60, 1, 2.0f, 2.5f, FOOT | LIFT);
		add(g, "z", Kind.PUNCH, 55f, 16, 3, 15f, 200, 1, 3.4f, 3f, TWIST);
		add(g, "hz", Kind.SLAM, 60f, 0, 7, 25f, 400, 1, 3.4f, 1f, 0);
		add(g, "sz", Kind.DASH_STRIKE, 55f, 30, 4, 18f, 300, 1, 3.0f, 1f, 0);

		g = LuffyGear.GEAR5;
		add(g, "r", Kind.PUNCH, 45f, 24, 2.5, 4f, 16, 1, 2.6f, 2f, 0);
		add(g, "sr", Kind.GATLING, 7f, 18, 3.5, 8f, 60, 10, 0.4f, 2.5f, 0);
		add(g, "g", Kind.LIGHTNING_GRAB, 60f, 30, 2, 8f, 80, 1, 2.0f, 1f, LIGHTNING);
		add(g, "hg", Kind.BAZOOKA, 70f, 12, 3, 10f, 100, 1, 4.0f, 3f, 0);
		add(g, "sg", Kind.GROUND_GRAB, 70f, 14, 8, 12f, 200, 1, 2.6f, 1f, 0);
		add(g, "x", Kind.FLIGHT, 0f, 0, 0, 0f, 10, 1, 0f, 1f, 0);
		add(g, "sx", Kind.DODGE, 0f, 5, 0, 3f, 30, 20, 0f, 1f, 0);
		add(g, "c", Kind.GUARD, 0f, 0, 0, 5f, 100, 80, 2.6f, 4f, 0);
		add(g, "sc", Kind.PUNCH, 60f, 18, 3, 8f, 60, 1, 3.0f, 3f, FOOT | LIFT);
		add(g, "z", Kind.PUNCH, 80f, 30, 3.5, 15f, 200, 1, 3.6f, 4f, TWIST);
		add(g, "hz", Kind.SLAM, 100f, 20, 10, 30f, 600, 1, 4.0f, 12f, 0);
		add(g, "sz", Kind.DASH_STRIKE, 85f, 48, 4, 20f, 300, 1, 3.4f, 2f, LIGHTNING);
	}

	private LuffyMoves() {
	}

	public static Move get(String id) {
		return BY_ID.get(id);
	}

	public static Move of(LuffyGear gear, String slot) {
		return BY_ID.get(gear.key + "_" + slot);
	}

	public static List<Move> of(LuffyGear gear) {
		return Collections.unmodifiableList(BY_GEAR.getOrDefault(gear, List.of()));
	}

	public static Iterable<Move> all() {
		return BY_ID.values();
	}

	/** The key a slot shows ("Shift+R", "Hold Z", ...). */
	public static String slotKey(String slot) {
		for (int i = 0; i < SLOTS.length; i++) {
			if (SLOTS[i].equals(slot)) {
				return SLOT_KEYS[i];
			}
		}
		return slot;
	}

	/** The per-hit cap in this Gear. */
	public static float cap(LuffyGear gear) {
		return gear == LuffyGear.GEAR5 ? LuffyConfig.MAX_HIT_GEAR5 : LuffyConfig.MAX_HIT;
	}
}
