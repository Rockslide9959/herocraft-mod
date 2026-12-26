package com.projecthero.mod.viltrumitepower;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.hero.data.ExperimentalState;

import net.minecraft.server.level.ServerPlayer;

/**
 * v0.18.11 the Viltrumite power's keys ({@code AbilityRouter} hands them over while {@link #hasContext}). H stays the power selector, N isn't used.
 *
 * <pre>
 *   R  Brutal Combo   (carrying: beat)    Shift+R  Punch Rush
 *   G  Grab           (carrying: throw)   Shift+G  Drag        (carrying: slam down)
 *   Z  Hammer Fist                        Shift+Z  Thunderclap
 *   X  Dash Strike                        Shift+X  Flyby
 *   C  Clash (hold)                       Shift+C  Skyfall
 *   V  Relentless                         Shift+V  Challenge
 * </pre>
 */
public final class VpKeys {
	public static final String COMBO = "combo", RUSH = "rush", GRAB = "grab", DRAG = "drag", HAMMER = "hammer", CLAP = "clap", DASH = "dash", FLYBY = "flyby",
			CLASH = "clash", SKYFALL = "skyfall", RELENTLESS = "relentless", CHALLENGE = "challenge", PUMMEL = "pummel", THROW = "throw", SLAM = "slam",
			LAST_STAND = "last_stand";

	private VpKeys() {
	}

	public static boolean hasContext(ServerPlayer p) {
		if (!ViltrumitePower.hasPower(p)) {
			return false;
		}
		ExperimentalState st = p.getAttachedOrElse(ModAttachments.EXPERIMENTAL_STATE, null);
		return st == null || st.activePower.isEmpty();
	}

	public static void handle(ServerPlayer p, AbilitySlot slot, boolean pressed) {
		if (slot.ordinal() < AbilitySlot.CORE_COUNT && p.isAlive() && !p.isSpectator() && !ViltrumitePower.awakening(p)) {
			VpMoves.key(p, slot, pressed, p.isShiftKeyDown());
		}
	}

	/** The plain and the Shift move of a key, now ({@code carrying}: somebody is in his hands). */
	public static String[] idsOf(AbilitySlot slot, boolean carrying) {
		return switch (slot) {
			case SLOT_1 -> new String[] { carrying ? PUMMEL : COMBO, RUSH };
			case SLOT_2 -> new String[] { carrying ? THROW : GRAB, carrying ? SLAM : DRAG };
			case SLOT_3 -> new String[] { DASH, FLYBY };
			case SLOT_4 -> new String[] { HAMMER, CLAP };
			case SLOT_5 -> new String[] { RELENTLESS, CHALLENGE };
			case SLOT_6 -> new String[] { CLASH, SKYFALL };
			default -> new String[0];
		};
	}

	public static int maxCooldown(String id) {
		return switch (id) {
			case COMBO -> VpTable.COMBO_CD;
			case RUSH -> VpTable.RUSH_CD;
			case GRAB -> VpTable.GRAB_CD;
			case DRAG -> VpTable.DRAG_CD;
			case HAMMER -> VpTable.HAMMER_CD;
			case CLAP -> VpTable.CLAP_CD;
			case DASH -> VpTable.DASH_CD;
			case FLYBY -> VpTable.FLYBY_CD;
			case CLASH -> VpTable.CLASH_CD;
			case SKYFALL -> VpTable.SKYFALL_CD;
			case CHALLENGE -> VpTable.CHALLENGE_CD;
			case LAST_STAND -> VpTable.LAST_STAND_CD;
			default -> 1;
		};
	}
}
