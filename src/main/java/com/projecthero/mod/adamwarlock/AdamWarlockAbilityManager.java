package com.projecthero.mod.adamwarlock;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.hero.data.ExperimentalState;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.2 Adam Warlock: bridges the universal ability slots to his moves ({@link com.projecthero.mod.hero.AbilityRouter} hands him the
 * slots when {@link #hasContext} is true). Shift is read server-side; a key's release goes to the same move its press did.
 *
 * <pre>
 *   R  Quantum Blast             Shift+R  Soul Gem Beam (hold)
 *   G  Cosmic Strike             Shift+G  Transmutation
 *   Z  Cosmic Nova               Shift+Z  Soul Gem Judgement
 *   X  Quantum Step              Shift+X  Quantum Portal
 *   C  Telepathic Assault        Shift+C  Soul Siphon
 *   V  Cosmic Awareness          Shift+V  Quantum Cocoon
 * </pre>
 * Flight is double-tap Space ({@link AdamWarlockFlight}). H stays the power selector and N does nothing for him.
 */
public final class AdamWarlockAbilityManager {
	public static final String BLAST = "quantum_blast";
	public static final String BEAM = "soul_beam";
	public static final String STRIKE = "cosmic_strike";
	public static final String TRANSMUTE = "transmutation";
	public static final String NOVA = "cosmic_nova";
	public static final String JUDGE = "judgement";
	public static final String STEP = "quantum_step";
	public static final String PORTAL = "quantum_portal";
	public static final String TELEPATHY = "telepathy";
	public static final String SIPHON = "soul_siphon";
	public static final String AWARE = "awareness";
	public static final String COCOON = "cocoon";

	private static final Map<UUID, String[]> HELD = new ConcurrentHashMap<>();

	private AdamWarlockAbilityManager() {
	}

	static void clearSessionState() {
		HELD.clear();
	}

	static void forget(UUID id) {
		HELD.remove(id);
	}

	public static boolean hasContext(ServerPlayer player) {
		if (!AdamWarlock.hasPower(player)) {
			return false;
		}
		ExperimentalState st = player.getAttachedOrElse(ModAttachments.EXPERIMENTAL_STATE, null);
		return st == null || st.activePower.isEmpty();
	}

	public static void handle(ServerPlayer player, AbilitySlot slot, boolean pressed) {
		int i = slot.ordinal();
		if (i >= AbilitySlot.CORE_COUNT) {
			return; // H and N are never moves
		}
		String[] held = HELD.computeIfAbsent(player.getUUID(), k -> new String[AbilitySlot.values().length]);
		if (!pressed) {
			String id = held[i];
			held[i] = null;
			if (id != null && isHold(id)) {
				AdamWarlockMoves.release(player, id);
			}
			return;
		}
		held[i] = null;
		if (!player.isAlive() || player.isSpectator()) {
			return;
		}
		String id = moveFor(slot, player.isShiftKeyDown());
		if (id == null) {
			return;
		}
		if (isHold(id)) {
			if (AdamWarlockMoves.startHold(player, id)) {
				held[i] = id;
			}
			return;
		}
		AdamWarlockMoves.use(player, id);
	}

	/** Shift+R (the Soul Gem Beam) is a hold. */
	public static boolean isHold(String id) {
		return BEAM.equals(id);
	}

	/** The three moves that feed the Soul Strain (and lock on a Soul Overload). Client-safe. */
	public static boolean isSoulGem(String id) {
		return BEAM.equals(id) || SIPHON.equals(id) || JUDGE.equals(id);
	}

	public static String moveFor(AbilitySlot slot, boolean shift) {
		return switch (slot) {
			case SLOT_1 -> shift ? BEAM : BLAST;
			case SLOT_2 -> shift ? TRANSMUTE : STRIKE;
			case SLOT_3 -> shift ? PORTAL : STEP;
			case SLOT_4 -> shift ? JUDGE : NOVA;
			case SLOT_5 -> shift ? COCOON : AWARE;
			case SLOT_6 -> shift ? SIPHON : TELEPATHY;
			default -> null;
		};
	}

	public static String[] idsOf(AbilitySlot slot) {
		String a = moveFor(slot, false);
		return a == null ? new String[0] : new String[] { a, moveFor(slot, true) };
	}

	/** Energy a move costs (the HUD greys a move he can't pay for). The beam: what it needs to start. */
	public static float cost(String id) {
		return switch (id) {
			case BLAST -> AdamWarlockConfig.BLAST_COST;
			case BEAM -> AdamWarlockConfig.BEAM_START_COST;
			case STRIKE -> AdamWarlockConfig.STRIKE_COST;
			case TRANSMUTE -> AdamWarlockConfig.TRANSMUTE_COST;
			case NOVA -> AdamWarlockConfig.NOVA_COST;
			case JUDGE -> AdamWarlockConfig.JUDGE_COST;
			case STEP -> AdamWarlockConfig.STEP_COST;
			case PORTAL -> AdamWarlockConfig.PORTAL_COST;
			case TELEPATHY -> AdamWarlockConfig.TELEPATHY_COST;
			case SIPHON -> AdamWarlockConfig.SIPHON_COST;
			case AWARE -> AdamWarlockConfig.AWARE_COST;
			case COCOON -> AdamWarlockConfig.COCOON_COST;
			default -> 0f;
		};
	}

	/** Usable as far as the rules go: nothing in the cocoon, no Soul Gem move while it is locked. Client-safe. */
	public static boolean allowed(Player player, String id) {
		if (AdamWarlock.cocooned(player)) {
			return false;
		}
		return !isSoulGem(id) || !AdamWarlock.soulLocked(player);
	}

	public static int cooldownRemaining(Player player, String id) {
		return AdamWarlock.cooldownRemaining(player, id);
	}

	public static int maxCooldown(String id) {
		return switch (id) {
			case BLAST -> AdamWarlockConfig.BLAST_COOLDOWN;
			case BEAM -> AdamWarlockConfig.BEAM_COOLDOWN;
			case STRIKE -> AdamWarlockConfig.STRIKE_COOLDOWN;
			case TRANSMUTE -> AdamWarlockConfig.TRANSMUTE_COOLDOWN;
			case NOVA -> AdamWarlockConfig.NOVA_COOLDOWN;
			case JUDGE -> AdamWarlockConfig.JUDGE_COOLDOWN;
			case STEP -> AdamWarlockConfig.STEP_COOLDOWN;
			case PORTAL -> AdamWarlockConfig.PORTAL_COOLDOWN;
			case TELEPATHY -> AdamWarlockConfig.TELEPATHY_COOLDOWN;
			case SIPHON -> AdamWarlockConfig.SIPHON_COOLDOWN;
			case AWARE -> AdamWarlockConfig.AWARE_COOLDOWN;
			case COCOON -> AdamWarlockConfig.COCOON_COOLDOWN;
			default -> 1;
		};
	}
}
