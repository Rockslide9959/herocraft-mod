package com.projecthero.mod.arthur;

import java.util.UUID;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.hero.data.ExperimentalState;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.2 Arthur Pendragon: bridges the universal ability slots to his moves ({@link com.projecthero.mod.hero.AbilityRouter} hands him
 * the slots when {@link #hasContext} is true). Shift is read server-side. Every move is a press.
 *
 * <pre>
 *   R  Excalibur Slash (combo)    Shift+R  Strike Air
 *   G  Instinct Counter           Shift+G  Mana Burst Smash
 *   X  Mana Burst Thrust          Shift+X  Dazzling Journey
 *   Z  Rhongomyniad               Shift+Z  Excalibur (7+ Seals)
 *   C  Sign of the Red Dragon     Shift+C  Mana Burst
 *   V  Invisible Air (toggle)     Shift+V  Charisma (Rally)
 * </pre>
 * H stays the power selector and N does nothing for him. v0.18.5: H (plain) transforms him into the Arthur Pendragon form and back
 * (Shift+H still opens the power wheel); every move needs the form.
 */
public final class ArthurAbilityManager {
	public static final String SLASH = "slash";
	public static final String STRIKE_AIR = "strike_air";
	public static final String COUNTER = "counter";
	public static final String SMASH = "smash";
	public static final String THRUST = "thrust";
	public static final String JOURNEY = "journey";
	public static final String LANCE = "rhongomyniad";
	public static final String EXCALIBUR = "excalibur";
	public static final String DRAGON = "red_dragon";
	public static final String BURST = "mana_burst";
	public static final String AIR = "invisible_air";
	public static final String RALLY = "charisma";

	private ArthurAbilityManager() {
	}

	static void clearSessionState() {
	}

	static void forget(UUID id) {
	}

	public static boolean hasContext(ServerPlayer player) {
		if (!Arthur.hasPower(player)) {
			return false;
		}
		ExperimentalState st = player.getAttachedOrElse(ModAttachments.EXPERIMENTAL_STATE, null);
		return st == null || st.activePower.isEmpty();
	}

	public static void handle(ServerPlayer player, AbilitySlot slot, boolean pressed) {
		if (!pressed || slot.ordinal() >= AbilitySlot.CORE_COUNT) {
			return; // H and N are never moves; nothing is a hold
		}
		if (!player.isAlive() || player.isSpectator()) {
			return;
		}
		if (!Arthur.inForm(player)) {
			// v0.18.5: the moves are the knight's -- H transforms first
			Arthur.say(player, "message.projecthero.arthur.need_form", net.minecraft.ChatFormatting.GRAY);
			return;
		}
		String id = moveFor(slot, player.isShiftKeyDown());
		if (id != null) {
			ArthurMoves.use(player, id);
		}
	}

	public static String moveFor(AbilitySlot slot, boolean shift) {
		return switch (slot) {
			case SLOT_1 -> shift ? STRIKE_AIR : SLASH;
			case SLOT_2 -> shift ? SMASH : COUNTER;
			case SLOT_3 -> shift ? JOURNEY : THRUST;
			case SLOT_4 -> shift ? EXCALIBUR : LANCE;
			case SLOT_5 -> shift ? RALLY : AIR;
			case SLOT_6 -> shift ? BURST : DRAGON;
			default -> null;
		};
	}

	public static String[] idsOf(AbilitySlot slot) {
		String a = moveFor(slot, false);
		return a == null ? new String[0] : new String[] { a, moveFor(slot, true) };
	}

	/** Mana a move costs (the HUD greys a move he can't pay for). */
	public static float cost(String id) {
		return switch (id) {
			case STRIKE_AIR -> ArthurConfig.STRIKE_AIR_COST;
			case COUNTER -> ArthurConfig.COUNTER_COST;
			case SMASH -> ArthurConfig.SMASH_COST;
			case THRUST -> ArthurConfig.THRUST_COST;
			case JOURNEY -> ArthurConfig.JOURNEY_COST;
			case LANCE -> ArthurConfig.LANCE_COST;
			case EXCALIBUR -> ArthurConfig.EXCALIBUR_COST;
			case DRAGON -> ArthurConfig.DRAGON_COST;
			case BURST -> ArthurConfig.BURST_COST;
			case RALLY -> ArthurConfig.RALLY_COST;
			default -> 0f;
		};
	}

	/** Usable as far as the rules go: Excalibur needs 7 open seals; Invisible Air can't come back while the wind is released. Client-safe. */
	public static boolean allowed(Player player, String id) {
		if (EXCALIBUR.equals(id)) {
			return Arthur.seals(player) >= ArthurConfig.EXCALIBUR_SEALS;
		}
		if (AIR.equals(id)) {
			return Arthur.invisibleAir(player) || !Arthur.airReleased(player);
		}
		return true;
	}

	public static int cooldownRemaining(Player player, String id) {
		return Arthur.cooldownRemaining(player, id);
	}

	public static int maxCooldown(String id) {
		return switch (id) {
			case SLASH -> ArthurConfig.SLASH_FINISHER_COOLDOWN;
			case STRIKE_AIR -> ArthurConfig.STRIKE_AIR_COOLDOWN;
			case COUNTER -> ArthurConfig.COUNTER_COOLDOWN;
			case SMASH -> ArthurConfig.SMASH_COOLDOWN;
			case THRUST -> ArthurConfig.THRUST_COOLDOWN;
			case JOURNEY -> ArthurConfig.JOURNEY_COOLDOWN;
			case LANCE -> ArthurConfig.LANCE_COOLDOWN;
			case EXCALIBUR -> ArthurConfig.EXCALIBUR_COOLDOWN;
			case DRAGON -> ArthurConfig.DRAGON_COOLDOWN;
			case BURST -> ArthurConfig.BURST_COOLDOWN;
			case AIR -> ArthurConfig.AIR_TOGGLE_COOLDOWN;
			case RALLY -> ArthurConfig.RALLY_COOLDOWN;
			default -> 1;
		};
	}
}
