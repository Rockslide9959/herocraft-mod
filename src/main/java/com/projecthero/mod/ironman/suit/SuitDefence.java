package com.projecthero.mod.ironman.suit;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

import net.minecraft.server.level.ServerPlayer;

/**
 * v0.18.11 (user): how much every Iron Man suit protects, in one table. The user's words: "they all have diamond level armour. Mark 1-8 should
 * have resistance 1 (20% damage shrug), mark 9 should have res 2 (40%). Mark 11 and 12 should have res 2 (40%). mark 13, 14, 16, 17, 18 and 19
 * should have res 3 (60%). Mark 20 should have res 4 (80%)". Those are the shown numbers; the ids here are the saved ones. The two Hulkbusters
 * (shown Mk X and XV) were not named and keep what they had.
 *
 * <p>Nothing else may cut damage all the time: the armour items, the suits, the worn effect ({@code IronManPassives}), a suit sent to a friend
 * ({@code LentArmour}), the pages, JEI and the workbench all read this table.
 *
 * <p>Numbers only while items register: never touch an item or a registry here.
 */
public final class SuitDefence {
	/**
	 * {@code armour}: helmet / chest / legs / boots; {@code toughness} and {@code knockback} a piece; {@code resistance}: the vanilla Resistance
	 * level with the whole suit on (1 = I); {@code wear}: the integrity lost for every point of damage the wearer takes. The suits that lost
	 * armour let more through than before, so their integrity feels less of it: it lasts about as many hits as it did.
	 */
	public record Row(int[] armour, float toughness, float knockback, int resistance, float wear) {
	}

	private static final Map<String, Row> ROWS = new LinkedHashMap<>();

	static {
		diamond("mark_1", 1, 1f); // I
		diamond("mark_1_v2", 1, 1f); // II
		diamond("mark_iii", 1, 1f); // III
		diamond("mark_4", 1, 0.65f); // IV
		diamond("mark_v", 1, 0.95f); // V
		diamond("mark_2", 1, 0.6f); // VI
		diamond("mark_6", 1, 0.55f); // VII
		diamond("mark_vii", 1, 0.5f); // VIII
		diamond("mark_9", 2, 0.5f); // IX
		ROWS.put("mark_8", new Row(new int[] { 3, 8, 6, 3 }, 2f, 0.25f, 0, 1f)); // X, the Hulkbuster: takes every hit itself
		diamond(EraThree.SENTINEL, 2, 0.35f); // XI
		diamond(EraThree.WRAITH, 2, 0.7f); // XII
		diamond(EraThree.STARBOUND, 3, 1f); // XIII
		diamond(EraThree.LEGION, 3, 0.6f); // XIV
		ROWS.put(EraThree.HULKBUSTER, new Row(new int[] { 5, 10, 9, 6 }, 6f, 0.175f, 2, 1f)); // XV, the Hulkbuster V2: likewise
		diamond(EraFour.EXTREMIS, 3, 0.6f); // XVI: plates with integrity
		diamond(EraFour.BLEEDING_EDGE, 3, 1f); // XVII and on: nanites pay for what is stopped (EraFour.Def#stoppedPerNanite)
		diamond(EraFour.ENDO_SYM, 3, 1f);
		diamond(EraFour.MODEL_PRIME, 3, 1f);
		diamond(EraFour.GODKILLER, 4, 1f); // XX
	}

	private static final Row NONE = new Row(new int[4], 0f, 0f, 0, 1f);

	private SuitDefence() {
	}

	private static void diamond(String id, int resistance, float wear) {
		ROWS.put(id, new Row(new int[] { 3, 8, 6, 3 }, 2f, 0f, resistance, wear));
	}

	public static Row of(String suitId) {
		return ROWS.getOrDefault(suitId == null ? "" : suitId, NONE);
	}

	/** Whole percents a Resistance level takes off a hit: 20 each. */
	public static int percent(int level) {
		return Math.max(0, Math.min(5, level)) * 20;
	}

	// ------------------------------------------------------------------ one player's own level

	/** Something that changes one player's level in a suit, such as an upgrade. Returns the new level. */
	@FunctionalInterface
	public interface Change {
		int level(ServerPlayer player, String suitId, int level);
	}

	private static final List<Change> CHANGES = new CopyOnWriteArrayList<>();

	/** Once, at start-up. Changes run in the order they were added, each on what the last one made of it. */
	public static void change(Change c) {
		CHANGES.add(c);
	}

	/** The Resistance level {@code player}'s whole suit gives right now (0 = none). An empty nanotech suit gives none. */
	public static int resistance(ServerPlayer player, String suitId) {
		int level = of(suitId).resistance();
		for (Change c : CHANGES) {
			level = c.level(player, suitId, level);
		}
		if (com.projecthero.mod.ironman.nanite.Nanites.stage(player, suitId) == com.projecthero.mod.ironman.nanite.Nanites.EMPTY) {
			return 0;
		}
		if (com.projecthero.mod.ironman.ability.era1.EraFourCommon.weakened(player, suitId)) { // bare limbs, or the swarm is out
			level--;
		}
		return Math.max(0, Math.min(4, level));
	}
}
