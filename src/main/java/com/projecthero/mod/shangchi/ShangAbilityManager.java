package com.projecthero.mod.shangchi;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.hero.data.ExperimentalState;

import net.minecraft.server.level.ServerPlayer;

/**
 * v0.18.11 Shang-Chi's keys ({@code AbilityRouter} hands them over while {@link #hasContext}). H stays the power selector, N isn't used.
 *
 * <pre>
 *   R  combo / hold: ring shots     Shift+R  Ring Whip
 *   G  Ring Throw                   Shift+G  Ring Grab
 *   Z  Dragon Palm (hold)           Shift+Z  The Great Protector
 *   X  Ring Dash / hold: the hook   Shift+X  Ring Steps
 *   C  Counter                      Shift+C  Ring Shield (hold)
 *   V  the other style / hold: the Ring Wheel (V puts a construct away)
 * </pre>
 */
public final class ShangAbilityManager {
	public static final String COMBO = "combo", WHIP = "whip", THROW = "throw", GRAB = "grab", PALM = "palm", DRAGON = "dragon", DASH = "dash", STEPS = "steps",
			COUNTER = "counter", SHIELD = "shield", STYLE = "style", WHEEL = "wheel", STOMP = "stomp";
	/** The martial artist's, on the same keys. */
	public static final String BASE_COMBO = "base_combo", SWEEP = "sweep", CRESCENT = "crescent", TOSS = "toss", IRON = "iron", HUNDRED = "hundred", LEAP = "leap", FLYING = "flying",
			PARRY = "parry", GUARD = "guard";

	private ShangAbilityManager() {
	}

	public static boolean hasContext(ServerPlayer p) {
		if (!ShangChi.hasPower(p)) {
			return false;
		}
		ExperimentalState st = p.getAttachedOrElse(ModAttachments.EXPERIMENTAL_STATE, null);
		return st == null || st.activePower.isEmpty();
	}

	public static void handle(ServerPlayer p, AbilitySlot slot, boolean pressed) {
		if (slot.ordinal() < AbilitySlot.CORE_COUNT && p.isAlive() && !p.isSpectator()) {
			ShangMoves.key(p, slot, pressed, p.isShiftKeyDown());
		}
	}

	/** The plain and the Shift move of a key (HUD, move list), with the rings or without. */
	public static String[] idsOf(AbilitySlot slot, boolean ringed) {
		return ringed ? ringIds(slot) : switch (slot) {
			case SLOT_1 -> new String[] { BASE_COMBO, SWEEP };
			case SLOT_2 -> new String[] { CRESCENT, TOSS };
			case SLOT_3 -> new String[] { LEAP, FLYING };
			case SLOT_4 -> new String[] { IRON, HUNDRED };
			case SLOT_5 -> new String[] { STYLE, STYLE };
			case SLOT_6 -> new String[] { PARRY, GUARD };
			default -> new String[0];
		};
	}

	/** What a move's cooldown is kept under: his combo, dash and counter are the same with rings and without. */
	public static String cooldownOf(String id) {
		return switch (id) {
			case BASE_COMBO -> COMBO;
			case LEAP -> DASH;
			case PARRY -> COUNTER;
			default -> id;
		};
	}

	private static String[] ringIds(AbilitySlot slot) {
		return switch (slot) {
			case SLOT_1 -> new String[] { COMBO, WHIP };
			case SLOT_2 -> new String[] { THROW, GRAB };
			case SLOT_3 -> new String[] { DASH, STEPS };
			case SLOT_4 -> new String[] { PALM, DRAGON };
			case SLOT_5 -> new String[] { STYLE, WHEEL };
			case SLOT_6 -> new String[] { COUNTER, SHIELD };
			default -> new String[0];
		};
	}

	/** Rings on his arms the move needs. */
	public static int needs(String id) {
		return switch (id) {
			case WHIP, GRAB, SHIELD -> 5;
			case THROW, PALM -> 4;
			case DRAGON -> 10;
			case STEPS -> 3;
			default -> 0;
		};
	}

	public static int maxCooldown(String id) {
		return switch (cooldownOf(id)) {
			case SWEEP -> ShangTable.SWEEP_CD;
			case CRESCENT -> ShangTable.CRESCENT_CD;
			case TOSS -> ShangTable.TOSS_CD;
			case IRON -> ShangTable.IRON_CD;
			case HUNDRED -> ShangTable.HUNDRED_CD;
			case FLYING -> ShangTable.FLYING_CD;
			case GUARD -> ShangTable.GUARD_CD;
			case COMBO -> ShangTable.COMBO_END;
			case WHIP -> ShangTable.WHIP_CD;
			case THROW -> ShangTable.THROW_CD;
			case GRAB -> ShangTable.GRAB_CD;
			case PALM -> ShangTable.PALM_CD;
			case DRAGON -> ShangTable.DRAGON_CD;
			case DASH -> ShangTable.DASH_CD_FIST;
			case STEPS -> ShangTable.STEPS_CD;
			case COUNTER -> ShangTable.COUNTER_CD;
			case SHIELD -> ShangTable.SHIELD_CD;
			case STOMP -> ShangTable.STOMP_CD;
			default -> 1;
		};
	}
}
