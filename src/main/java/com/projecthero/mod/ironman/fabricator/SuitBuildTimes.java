package com.projecthero.mod.ironman.fabricator;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.projecthero.mod.ironman.item.IronManArmorItem;

import net.minecraft.network.chat.Component;

/**
 * v0.18.11 (user): how long the Stark Workbench takes to build a suit, by the Mark number players see. The one place these
 * times are written down: the machine, the screen, JEI and the tests all read them here.
 *
 * <p>A time is for the whole job, making the parts and then the armour, and it is the same when parts were lying ready:
 * stocking up is no way round it. One piece takes its share ({@link #SHARE}), so four pieces one by one take as long as the
 * whole suit. Within a piece the time is spread over the steps by their usual lengths ({@link #next}). A single part, a gadget
 * or the Extremis serum on its own is not in here and keeps its own quick time.
 */
public final class SuitBuildTimes {
	/** Percent of the suit's time for the helmet, chestplate, leggings and boots. */
	private static final int[] SHARE = { 20, 35, 25, 20 };
	/** Suit id -> minutes for the whole suit. (The ids are older than the names: {@code mark_2} is shown as Mk VI.) */
	private static final Map<String, Integer> MINUTES = new HashMap<>();

	static {
		put(2, "mark_1", "mark_1_v2", "mark_iii", "mark_4", "mark_v"); // Mk I to V
		put(3, "mark_2", "mark_6", "mark_vii", "mark_9"); // Mk VI to IX
		put(10, "mark_8"); // Mk X, the Hulkbuster
		put(5, "mark_11", "mark_12", "mark_14", "mark_15"); // Mk XI to XIV
		put(15, "hulkbuster_2"); // Mk XV, the Hulkbuster V2
		put(6, "mark_16", "mark_17", "mark_18", "mark_19"); // Mk XVI to XIX
		put(20, "mark_20"); // Mk XX
	}

	private static void put(int minutes, String... suits) {
		for (String suit : suits) {
			MINUTES.put(suit, minutes);
		}
	}

	private SuitBuildTimes() {
	}

	/** The whole suit, in ticks; 0 = not a suit of the table. */
	public static int suitTicks(String suitId) {
		return MINUTES.getOrDefault(suitId, 0) * 60 * 20;
	}

	/** One piece (1 helmet .. 4 boots) with all its parts, in ticks; 0 = not a suit of the table. */
	public static int pieceTicks(String suitId, int piece) {
		return piece < 1 || piece > 4 ? 0 : FabricatorRecipes.oneJob(suitId) ? piece == 1 ? suitTicks(suitId) : 0 : suitTicks(suitId) * SHARE[piece - 1] / 100;
	}

	/** What building {@code recipe} takes from start to end if it is a suit piece, in ticks; 0 = it is not one. */
	public static int pieceTicks(FabricationRecipe recipe) {
		if (recipe.id().equals(FabricatorRecipes.LIVING_ID)) {
			return suitTicks(com.projecthero.mod.ironman.endosym.EndoSymSuit.SUIT);
		}
		if (recipe.result().getItem() instanceof IronManArmorItem armour) {
			for (int piece = 1; piece <= 4; piece++) {
				if (StarkWorkbench.pieceType(piece) == armour.getType()) {
					return pieceTicks(armour.suitId(), piece);
				}
			}
		}
		return 0;
	}

	/** What to tell the player about {@code recipe}: a suit piece's whole time, else the recipe's own. */
	public static int shownTicks(FabricationRecipe recipe) {
		int piece = pieceTicks(recipe);
		return piece > 0 ? piece : recipe.timeTicks();
	}

	/** All of {@code recipes} one after another, in ticks. */
	public static int shownTicks(List<FabricationRecipe> recipes) {
		return recipes.stream().mapToInt(SuitBuildTimes::shownTicks).sum();
	}

	/**
	 * How much of the {@code left} ticks the next step gets: its share by {@code weight} (its usual length) against
	 * {@code rest}, the usual length of everything after it. The last step gets all that is left, so it always adds up.
	 */
	public static int next(int left, int weight, int rest) {
		return Math.max(1, rest <= 0 ? left : Math.round(left * (float) weight / (weight + rest)));
	}

	/** "45 s", "2 min" or "4 min 10 s". */
	public static Component text(int ticks) {
		int s = Math.max(1, Math.round(ticks / 20f));
		String key = "screen.projecthero.stark_workbench.for_";
		return s < 60 ? Component.translatable(key + "s", s)
				: s % 60 == 0 ? Component.translatable(key + "min", s / 60) : Component.translatable(key + "min_s", s / 60, s % 60);
	}
}
