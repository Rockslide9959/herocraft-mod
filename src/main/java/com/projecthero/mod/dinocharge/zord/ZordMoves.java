package com.projecthero.mod.dinocharge.zord;

import java.util.List;
import java.util.Map;

import com.projecthero.mod.dinocharge.entity.ZordStrikeEntity.Kind;

/**
 * v0.18.7: the rideable Zords' and the Megazord's move table -- ids (lang {@code projecthero.dinocharge.zord_move.<id>}), keys,
 * cooldowns and damage. The moves themselves run in {@link ZordActions}.
 *
 * <h2>Riding your Zord (keys)</h2>
 * <pre>
 *   R       bite / tail / claws / gore          G        the Zord's signature
 *   C       charge                              X        jump / dash (the Para: fly on / off)
 *   Shift+Z the Zord's finisher (tap)           Shift + hold Z  send the Zord home (dismiss)
 *   Shift+V climb off (it waits; right-click it to climb back on)
 *   hold V  "Megazord Formation!" (3+ Zords out within 30 blocks)
 * </pre>
 *
 * <h2>The Megazord</h2>
 * <pre>
 *   pilot:  R sword combo   G T-Rex roar beam   X stomp shockwave   hold C guard   Shift+Z Final Strike
 *           Shift + hold Z  split back into Zords
 *   riders: R assist (their Zord's power)    Shift+V climb off
 * </pre>
 * Damage follows Thor's bands: 18-30 for moves, up to 60 for a Zord finisher, 85 for the Megazord Final Strike (the only one
 * past 60). Bosses take at most {@link #BOSS_FRACTION} of their max health from a hit, {@link #BOSS_FRACTION_FINISHER} from a
 * finisher and {@link #BOSS_FRACTION_FINAL} from the Final Strike, and are never knocked about.
 */
public final class ZordMoves {
	/** The five moves of a Zord: R, G, C, X, Shift+Z. */
	public static final int R = 0, G = 1, C = 2, X = 3, FINISHER = 4;
	/** The Megazord's: sword, beam, stomp, guard, Final Strike, assist. */
	public static final int MZ_SWORD = 0, MZ_BEAM = 1, MZ_STOMP = 2, MZ_GUARD = 3, MZ_FINAL = 4, MZ_ASSIST = 5;

	public static final float BOSS_FRACTION = 0.10f;
	public static final float BOSS_FRACTION_FINISHER = 0.15f;
	public static final float BOSS_FRACTION_FINAL = 0.20f;
	/** Per-hit ceilings (Thor's band; the Final Strike alone goes to 85). */
	public static final float MAX_HIT = 60f;
	public static final float MAX_HIT_FINAL = 85f;

	private static final String[][] IDS = {
			{ "trex_chomp", "trex_roar", "trex_stampede", "trex_stomp_leap", "trex_finisher" },
			{ "para_tail", "para_sonic", "para_dive", "para_flight", "para_finisher" },
			{ "stego_tail", "stego_plates", "stego_roll", "stego_quake_hop", "stego_finisher" },
			{ "raptor_claws", "raptor_pounce", "raptor_dash", "raptor_leap", "raptor_finisher" },
			{ "tricera_gore", "tricera_drill", "tricera_charge", "tricera_hop", "tricera_finisher" } };
	/** Cooldowns, ticks: R, G, C, X, finisher. */
	public static final int[] COOLDOWN = { 20, 120, 100, 40, 600 };
	/** Damage: R, G, C, X, finisher (G and the finisher are per hit; some land several times). */
	public static final float[][] DAMAGE = {
			{ 24f, 22f, 26f, 22f, 55f }, // T-Rex: chomp, roar cone, stampede, stomp landing, Super Stomp
			{ 22f, 9f, 26f, 0f, 50f }, // Para: tail, sonic beam (x every 4 ticks), dive, flight, Sonic Thunder Dive
			{ 24f, 26f, 24f, 18f, 55f }, // Stego: tail, plate burst, roll, quake hop, Plate Storm Slam
			{ 22f, 28f, 22f, 0f, 50f }, // Raptor: claws, pounce, dash, leap, Cyclone Slash
			{ 24f, 7f, 28f, 0f, 55f } }; // Tricera: gore, drill (x5), charge, hop, Drill Rampage

	public static final String[] MZ_IDS = { "mz_sword", "mz_roar_beam", "mz_stomp", "mz_guard", "mz_final_strike", "mz_assist" };
	public static final int[] MZ_COOLDOWN = { 30, 240, 120, 80, 900, 120 };
	public static final float[] MZ_DAMAGE = { 30f, 8f, 36f, 0f, 85f, 24f };

	public static final String DISMOUNT = "zord_dismount";
	public static final String DISMISS = "zord_dismiss";
	public static final String CALL = "megazord_call";
	public static final String SPLIT = "mz_split";

	private static final Map<String, String> LABEL = Map.ofEntries(Map.entry(DISMOUNT, "Shift+V"), Map.entry(DISMISS, "Shift + hold Z"),
			Map.entry(CALL, "hold V"), Map.entry(SPLIT, "Shift + hold Z"), Map.entry("mz_sword", "R"), Map.entry("mz_roar_beam", "G"),
			Map.entry("mz_stomp", "X"), Map.entry("mz_guard", "hold C"), Map.entry("mz_final_strike", "Shift+Z"), Map.entry("mz_assist", "R (rider)"));
	private static final String[] SLOT_LABEL = { "R", "G", "C", "X", "Shift+Z" };

	private ZordMoves() {
	}

	public static String id(Kind kind, int move) {
		return IDS[kind.ordinal()][move];
	}

	public static float damage(Kind kind, int move) {
		return DAMAGE[kind.ordinal()][move];
	}

	/** Guide / I menu: the Zord's keys in order. */
	public static List<String> guideIds(Kind kind) {
		String[] m = IDS[kind.ordinal()];
		return List.of(m[0], m[1], m[2], m[3], m[4], DISMOUNT, DISMISS, CALL);
	}

	public static List<String> megazordGuideIds() {
		return List.of("mz_sword", "mz_roar_beam", "mz_stomp", "mz_guard", "mz_final_strike", SPLIT, "mz_assist", DISMOUNT);
	}

	public static String keyLabel(String id) {
		String l = LABEL.get(id);
		if (l != null) {
			return l;
		}
		for (String[] row : IDS) {
			for (int i = 0; i < row.length; i++) {
				if (row[i].equals(id)) {
					return SLOT_LABEL[i];
				}
			}
		}
		return "?";
	}
}
