package com.projecthero.mod.shangchi;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.hero.data.ExperimentalState;

import net.minecraft.server.level.ServerPlayer;

/**
 * v0.18.11 Shang-Chi's keys ({@code AbilityRouter} hands them over while {@link #hasContext}); a held key is another move than a tapped one.
 * H (rings on / off, Shift + hold: into a heap) and N (their colour) come in by {@code ShangActionPayload}.
 *
 * <pre>
 *   R  ring combo / Ring Shots        Shift+R  Ring Whip / Whip Storm
 *   G  Ring Throw / Ring Volley       Shift+G  Ring Grab
 *   Z  Ring Kick / Dragon Palm        Shift+Z  The Great Protector / Twin Beams
 *   X  Ring Launch / the swing        Shift+X  Ring Steps / Grapple
 *   C  Counter / Ring Shield          Shift+C  Ring Slam / Ring Burst
 *   V  the chosen construct / the Ring Wheel
 * </pre>
 */
public final class ShangAbilityManager {
	public static final String COMBO = "combo", WHIP = "whip", THROW = "throw", GRAB = "grab", PALM = "palm", DRAGON = "dragon", DASH = "dash", STEPS = "steps",
			COUNTER = "counter", SHIELD = "shield", WHEEL = "wheel", STOMP = "stomp";
	/** The second round. */
	public static final String SHOTS = "shots", SPIN = "spin", VOLLEY = "volley", KICK = "kick", BEAMS = "beams", LAUNCH = "launch", SWING = "swing", GRAPPLE = "grapple", SLAM = "slam",
			BURST = "burst", CONSTRUCT = "construct", FETCH = "fetch", RINGS = "rings", HEAP = "heap", COLOUR = "colour", PUSH = "push", SKY = "sky";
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
		if (RingSky.up(p)) {
			return; // they are up against the other Earth
		}
		if (slot.ordinal() < AbilitySlot.CORE_COUNT && p.isAlive() && !p.isSpectator()) {
			ShangMoves.key(p, slot, pressed, p.isShiftKeyDown());
		}
	}

	/** The four moves of a key (HUD, move list): tapped, Shift, held, Shift held; "" = none. With the rings or without. */
	public static String[] idsOf(AbilitySlot slot, boolean ringed) {
		return ringed ? ringIds(slot) : switch (slot) {
			case SLOT_1 -> new String[] { BASE_COMBO, SWEEP, "", "" };
			case SLOT_2 -> new String[] { CRESCENT, TOSS, "", "" };
			case SLOT_3 -> new String[] { LEAP, FLYING, "", "" };
			case SLOT_4 -> new String[] { IRON, HUNDRED, "", "" };
			case SLOT_5 -> new String[] { GUARD, "", "", "" };
			case SLOT_6 -> new String[] { PARRY, PUSH, "", "" };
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
			case SLOT_1 -> new String[] { COMBO, WHIP, SHOTS, SPIN };
			case SLOT_2 -> new String[] { THROW, GRAB, VOLLEY, "" };
			case SLOT_3 -> new String[] { LAUNCH, STEPS, SWING, GRAPPLE };
			case SLOT_4 -> new String[] { KICK, DRAGON, PALM, BEAMS };
			case SLOT_5 -> new String[] { CONSTRUCT, "", WHEEL, "" };
			case SLOT_6 -> new String[] { COUNTER, SLAM, SHIELD, BURST };
			default -> new String[0];
		};
	}

	/** Rings on his arms the move needs. */
	public static int needs(String id) {
		return switch (id) {
			case WHIP, GRAB, SHIELD, KICK, SLAM, BURST -> 5;
			case SPIN, VOLLEY, CONSTRUCT, BEAMS -> 6;
			case THROW, PALM -> 4;
			case SWING, GRAPPLE -> ShangTable.CHAIN_NEED;
			case FETCH -> 1;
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
			case DASH -> ShangTable.DASH_CD;
			case SPIN -> ShangTable.SPIN_CD;
			case VOLLEY -> ShangTable.VOLLEY_CD;
			case KICK -> ShangTable.RING_KICK_CD;
			case BEAMS -> ShangTable.BEAM_CD;
			case LAUNCH -> ShangTable.LAUNCH_CD;
			case SLAM -> ShangTable.SLAM_CD;
			case BURST -> ShangTable.BURST_CD;
			case PUSH -> ShangTable.PUSH_CD;
			case "drill" -> ShangTable.DRILL_CD;
			case "cannon" -> ShangTable.CANNON_CD;
			case "hammer" -> ShangTable.HAMMER_CD;
			case "sentries" -> ShangTable.SENTRY_CD;
			case "storm" -> ShangTable.STORM_CD;
			case STEPS -> ShangTable.STEPS_CD;
			case COUNTER -> ShangTable.COUNTER_CD;
			case SHIELD -> ShangTable.SHIELD_CD;
			case STOMP -> ShangTable.STOMP_CD;
			default -> 1;
		};
	}
}
