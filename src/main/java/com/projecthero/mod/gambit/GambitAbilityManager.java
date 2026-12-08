package com.projecthero.mod.gambit;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.gambit.data.GambitState;
import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.hero.data.ExperimentalState;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.2 Gambit's keys (from {@code AbilityRouter}). H and N do nothing for him.
 *
 * <pre>
 *   R  Charged Cards (tap: one, hold: a fan of five)    X  Cajun Vault
 *   G  Bo Staff (three hits)                            V  Charge Object (Shift+V: always the block)
 *   Z  52 Pickup                                        C  Royal Flush
 * </pre>
 */
public final class GambitAbilityManager {
	public static final String CARDS = "charged_cards";
	public static final String STAFF = "bo_staff";
	public static final String PICKUP = "pickup";
	public static final String VAULT = "cajun_vault";
	public static final String OBJECT = "charge_object";
	public static final String ROYAL = "royal_flush";

	/** Who is holding R. */
	private static final Map<UUID, Boolean> HELD = new ConcurrentHashMap<>();

	private GambitAbilityManager() {
	}

	static void clearSessionState() {
		HELD.clear();
	}

	static void forget(UUID id) {
		HELD.remove(id);
	}

	public static boolean hasContext(ServerPlayer p) {
		if (!Gambit.hasPower(p)) {
			return false;
		}
		ExperimentalState st = p.getAttachedOrElse(ModAttachments.EXPERIMENTAL_STATE, null);
		return st == null || st.activePower.isEmpty();
	}

	public static void handle(ServerPlayer p, AbilitySlot slot, boolean pressed) {
		String id = moveFor(slot);
		if (id == null) {
			return;
		}
		if (CARDS.equals(id)) {
			if (pressed) {
				if (p.isAlive() && !p.isSpectator() && GambitMoves.startHold(p)) {
					HELD.put(p.getUUID(), true);
				}
			} else if (HELD.remove(p.getUUID()) != null) {
				GambitMoves.releaseHold(p);
			}
		} else if (pressed && p.isAlive() && !p.isSpectator()) {
			GambitMoves.use(p, id, p.isShiftKeyDown());
		}
	}

	public static String moveFor(AbilitySlot slot) {
		return switch (slot) {
			case SLOT_1 -> CARDS;
			case SLOT_2 -> STAFF;
			case SLOT_3 -> VAULT;
			case SLOT_4 -> PICKUP;
			case SLOT_5 -> OBJECT;
			case SLOT_6 -> ROYAL;
			default -> null;
		};
	}

	/** Kinetic Charge a press needs (the HUD greys what he can't pay for). */
	public static float cost(String id) {
		return switch (id) {
			case PICKUP -> GambitConfig.PICKUP_COST;
			case VAULT -> GambitConfig.VAULT_COST;
			case OBJECT -> GambitConfig.ITEM_COST;
			case ROYAL -> GambitConfig.ROYAL_COST;
			default -> 0f;
		};
	}

	public static int maxCooldown(String id) {
		return switch (id) {
			case CARDS -> GambitConfig.FAN_COOLDOWN;
			case STAFF -> GambitConfig.STAFF_COOLDOWN[2];
			case PICKUP -> GambitConfig.PICKUP_COOLDOWN;
			case VAULT -> GambitConfig.VAULT_COOLDOWN;
			case OBJECT -> GambitConfig.BLOCK_COOLDOWN;
			case ROYAL -> GambitConfig.ROYAL_COOLDOWN;
			default -> 1;
		};
	}

	/** The move being played right now belongs to this key. Client-safe. */
	public static boolean playing(Player p, String id) {
		GambitState s = Gambit.peek(p);
		if (s == null) {
			return false;
		}
		if (CARDS.equals(id)) {
			return s.holdStart > 0L;
		}
		long age = Gambit.now(p) - s.moveStart;
		return PICKUP.equals(id) && s.move == GambitState.PICKUP && age < 24 || ROYAL.equals(id) && s.move == GambitState.ROYAL && age < GambitConfig.ROYAL_TICKS
				|| VAULT.equals(id) && s.move == GambitState.VAULT && age < 18;
	}
}
