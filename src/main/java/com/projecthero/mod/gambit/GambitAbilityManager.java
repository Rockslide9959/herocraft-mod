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
 * v0.18.2 Gambit's keys (from {@code AbilityRouter}). H and N do nothing for him. v0.18.7 (user: "every move should have a shift variant"):
 *
 * <pre>
 *   R        Charged Cards (tap: one, hold: a fan of five)    X        Cajun Vault
 *   Shift+R  Piercing Card (tap) / Card Volley (hold)          Shift+X  Back Vault
 *   G        Bo Staff (three hits)                            V        Charge Object
 *   Shift+G  Staff Sweep                                      Shift+V  always the block
 *   Z        52 Pickup                                        C        Royal Flush
 *   Shift+Z  House of Cards                                   Shift+C  Ace of Spades
 * </pre>
 */
public final class GambitAbilityManager {
	public static final String CARDS = "charged_cards";
	public static final String STAFF = "bo_staff";
	public static final String PICKUP = "pickup";
	public static final String VAULT = "cajun_vault";
	public static final String OBJECT = "charge_object";
	public static final String ROYAL = "royal_flush";
	// v0.18.7 the Shift moves (names; the cooldown each runs on is cooldownKey)
	public static final String PIERCE = "piercing_card";
	public static final String VOLLEY = "card_volley";
	public static final String SWEEP = "staff_sweep";
	public static final String RING = "house_of_cards";
	public static final String BACK_VAULT = "back_vault";
	public static final String BLOCK = "charge_block";
	public static final String ACE = "ace_of_spades";

	/** Who is holding R, and whether Shift was down when he pressed it. */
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
				boolean shift = p.isShiftKeyDown();
				if (p.isAlive() && !p.isSpectator() && GambitMoves.startHold(p, shift)) {
					HELD.put(p.getUUID(), shift);
				}
			} else {
				Boolean shift = HELD.remove(p.getUUID());
				if (shift != null) {
					GambitMoves.releaseHold(p, shift);
				}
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

	/** v0.18.7: the Shift move on a key (null for none). */
	public static String shiftFor(AbilitySlot slot) {
		return switch (slot) {
			case SLOT_1 -> PIERCE;
			case SLOT_2 -> SWEEP;
			case SLOT_3 -> BACK_VAULT;
			case SLOT_4 -> RING;
			case SLOT_5 -> BLOCK;
			case SLOT_6 -> ACE;
			default -> null;
		};
	}

	/** v0.18.7: the cooldown a move runs on (the Back Vault shares the vault's, the block Charge Object's, both Shift+R moves one). */
	public static String cooldownKey(String id) {
		return switch (id) {
			case BACK_VAULT -> VAULT;
			case BLOCK -> OBJECT;
			case VOLLEY -> PIERCE;
			default -> id;
		};
	}

	/** Kinetic Charge a press needs (the HUD greys what he can't pay for). */
	public static float cost(String id) {
		return switch (id) {
			case PICKUP -> GambitConfig.PICKUP_COST;
			case VAULT, BACK_VAULT -> GambitConfig.VAULT_COST;
			case OBJECT -> GambitConfig.ITEM_COST;
			case BLOCK -> GambitConfig.BLOCK_COST;
			case ROYAL -> GambitConfig.ROYAL_COST;
			case RING -> GambitConfig.RING_COST;
			case ACE -> GambitConfig.ACE_COST;
			default -> 0f; // the tap and the Piercing Card are free; a hold pays when it lets go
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
			case PIERCE, VOLLEY -> GambitConfig.PIERCE_COOLDOWN;
			case SWEEP -> GambitConfig.SWEEP_COOLDOWN;
			case RING -> GambitConfig.RING_COOLDOWN;
			case BACK_VAULT -> GambitConfig.VAULT_COOLDOWN;
			case BLOCK -> GambitConfig.BLOCK_COOLDOWN;
			case ACE -> GambitConfig.ACE_COOLDOWN;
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
		return PICKUP.equals(id) && (s.move == GambitState.PICKUP || s.move == GambitState.RING) && age < 24
				|| ROYAL.equals(id) && (s.move == GambitState.ROYAL && age < GambitConfig.ROYAL_TICKS || s.move == GambitState.ACE && age < GambitConfig.ACE_THROW + 4)
				|| VAULT.equals(id) && s.move == GambitState.VAULT && age < 18 || STAFF.equals(id) && s.move == GambitState.SWEEP && age < 14;
	}
}
