package com.projecthero.mod.doomarmour;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.hero.data.ExperimentalState;

import net.minecraft.server.level.ServerPlayer;

/**
 * v0.18.11: the ability slots for Doom's Armour. Shift is read server-side.
 *
 * <pre>
 *            TECH                                       SORCERY
 *   R  Gauntlet Beam (hold) / Shift Orbital Strike*   Mystic Bolts   / Shift Crimson Bands**
 *   G  Force Field                                    Binding Circle
 *   X  Hover flight                                   Teleport
 *   Z  Missile Barrage                                Time Clones          (Shift, both: Doom's Legion)
 *   C  Electric Grab / Shift Kinetic Repulse*         Summon Demons  / Shift Hex Rings**
 *   V  switch mode (tap), armour on / off (hold), Shift: next look
 *   *  rank II, ** rank III. H and N do nothing here.
 * </pre>
 */
public final class DoomArmourKeys {
	public static final String BEAM = "gauntlet_beam", FIELD = "force_field", MISSILES = "missile_barrage", GRAB = "electric_grab",
			ORBITAL = "orbital_strike", REPULSE = "kinetic_repulse", FLIGHT = "hover_flight";
	public static final String BOLTS = "mystic_bolts", BIND = "binding_circle", CLONES = "time_clones", DEMONS = "summon_demons",
			BANDS = "crimson_bands", HEX = "hex_rings", TELEPORT = "teleport";
	public static final String LEGION = "dooms_legion", MODE = "mode", LOOK = "look", ARMOUR = "armour";
	/** Every timed move, for the HUD, the Guidebook and the tests. */
	public static final List<String> MOVES = List.of(BEAM, FIELD, MISSILES, GRAB, FLIGHT, ORBITAL, REPULSE, BOLTS, BIND, CLONES, DEMONS, TELEPORT, BANDS,
			HEX, LEGION);

	private static final Map<UUID, Long> V_DOWN = new ConcurrentHashMap<>();
	private static final int REPEAT_WINDOW = 25;
	private static final Map<UUID, long[]> LAST_PRESS = new ConcurrentHashMap<>();

	private DoomArmourKeys() {
	}

	static void clearSessionState() {
		V_DOWN.clear();
		LAST_PRESS.clear();
	}

	static void forget(UUID id) {
		V_DOWN.remove(id);
		LAST_PRESS.remove(id);
	}

	public static boolean hasContext(ServerPlayer player) {
		if (!DoomArmour.hasPower(player)) {
			return false;
		}
		ExperimentalState st = player.getAttachedOrElse(ModAttachments.EXPERIMENTAL_STATE, null);
		return st == null || st.activePower.isEmpty();
	}

	/** The move on {@code slot} in the given mode, or null. */
	public static String moveFor(AbilitySlot slot, boolean shift, boolean sorcery) {
		return switch (slot) {
			case SLOT_1 -> shift ? sorcery ? BANDS : ORBITAL : sorcery ? BOLTS : BEAM;
			case SLOT_2 -> sorcery ? BIND : FIELD;
			case SLOT_3 -> sorcery ? TELEPORT : FLIGHT;
			case SLOT_4 -> shift ? LEGION : sorcery ? CLONES : MISSILES;
			case SLOT_5 -> shift ? LOOK : MODE;
			case SLOT_6 -> shift ? sorcery ? HEX : REPULSE : sorcery ? DEMONS : GRAB;
			default -> null;
		};
	}

	/** The rank a move needs. */
	public static int rankFor(String move) {
		return switch (move) {
			case ORBITAL, REPULSE -> DoomArmourConfig.RANK_2099;
			case BANDS, HEX -> DoomArmourConfig.RANK_SORCERER;
			default -> 1;
		};
	}

	/** What a move costs from the bar of its mode (the Legion: from both). */
	public static float cost(String move) {
		return switch (move) {
			case BEAM -> DoomArmourConfig.BEAM_COST;
			case FIELD -> DoomArmourConfig.FIELD_COST;
			case MISSILES -> DoomArmourConfig.MISSILE_COST;
			case GRAB -> DoomArmourConfig.GRAB_COST;
			case ORBITAL -> DoomArmourConfig.ORBITAL_COST;
			case REPULSE -> DoomArmourConfig.REPULSE_COST;
			case BOLTS -> DoomArmourConfig.BOLT_COST;
			case BIND -> DoomArmourConfig.BIND_COST;
			case CLONES -> DoomArmourConfig.CLONE_COST;
			case DEMONS -> DoomArmourConfig.IMP_COST;
			case TELEPORT -> DoomArmourConfig.TELEPORT_COST;
			case BANDS -> DoomArmourConfig.BANDS_COST;
			case HEX -> DoomArmourConfig.HEX_COST;
			case LEGION -> DoomArmourConfig.LEGION_COST;
			default -> 0f;
		};
	}

	public static int cooldown(String move) {
		return switch (move) {
			case BEAM -> DoomArmourConfig.BEAM_COOLDOWN;
			case FIELD -> DoomArmourConfig.FIELD_COOLDOWN;
			case MISSILES -> DoomArmourConfig.MISSILE_COOLDOWN;
			case GRAB -> DoomArmourConfig.GRAB_COOLDOWN;
			case ORBITAL -> DoomArmourConfig.ORBITAL_COOLDOWN;
			case REPULSE -> DoomArmourConfig.REPULSE_COOLDOWN;
			case FLIGHT -> DoomArmourConfig.FLIGHT_TOGGLE_COOLDOWN;
			case BOLTS -> DoomArmourConfig.BOLT_COOLDOWN;
			case BIND -> DoomArmourConfig.BIND_COOLDOWN;
			case CLONES -> DoomArmourConfig.CLONE_COOLDOWN;
			case DEMONS -> DoomArmourConfig.IMP_COOLDOWN;
			case TELEPORT -> DoomArmourConfig.TELEPORT_COOLDOWN;
			case BANDS -> DoomArmourConfig.BANDS_COOLDOWN;
			case HEX -> DoomArmourConfig.HEX_COOLDOWN;
			case LEGION -> DoomArmourConfig.LEGION_COOLDOWN;
			default -> 1;
		};
	}

	/** The client sends a held key's press again and again: only the first counts (else a held G would drop the field it just raised). */
	private static boolean freshPress(ServerPlayer player, AbilitySlot slot, boolean pressed) {
		long[] last = LAST_PRESS.computeIfAbsent(player.getUUID(), k -> {
			long[] a = new long[AbilitySlot.values().length];
			java.util.Arrays.fill(a, -1L);
			return a;
		});
		int i = slot.ordinal();
		if (!pressed) {
			last[i] = -1L;
			return true;
		}
		long now = player.level().getGameTime();
		boolean repeat = last[i] >= 0L && now >= last[i] && now - last[i] <= REPEAT_WINDOW;
		last[i] = now;
		return !repeat;
	}

	public static void handle(ServerPlayer player, AbilitySlot slot, boolean pressed) {
		if (slot.isUtility() || !freshPress(player, slot, pressed)) {
			return; // H and N are never moves
		}
		if (!pressed) {
			if (slot == AbilitySlot.SLOT_1) {
				DoomArmourMoves.releaseBeam(player);
			} else if (slot == AbilitySlot.SLOT_5 && V_DOWN.remove(player.getUUID()) != null) {
				tapV(player);
			}
			return;
		}
		if (!player.isAlive() || player.isSpectator()) {
			return;
		}
		boolean shift = player.isShiftKeyDown();
		if (slot == AbilitySlot.SLOT_5) {
			if (shift && DoomArmour.worn(player)) {
				DoomArmour.nextLook(player);
			} else {
				V_DOWN.putIfAbsent(player.getUUID(), player.level().getGameTime()); // a tap or a hold: told apart on release / in tick
			}
			return;
		}
		String move = moveFor(slot, shift, DoomArmour.sorcery(player));
		if (move != null) {
			DoomArmourMoves.use(player, move);
		}
	}

	private static void tapV(ServerPlayer player) {
		if (DoomArmour.worn(player)) {
			DoomArmour.switchMode(player);
		} else {
			DoomArmour.suitUp(player);
		}
	}

	static void tick(ServerPlayer player) {
		Long since = V_DOWN.get(player.getUUID());
		if (since == null) {
			return;
		}
		if (!player.isAlive()) {
			V_DOWN.remove(player.getUUID());
		} else if (player.level().getGameTime() - since >= DoomArmourConfig.HOLD_V) {
			V_DOWN.remove(player.getUUID()); // the release does nothing now
			if (DoomArmour.worn(player)) {
				DoomArmour.suitDown(player);
			} else {
				DoomArmour.suitUp(player);
			}
		}
	}
}
