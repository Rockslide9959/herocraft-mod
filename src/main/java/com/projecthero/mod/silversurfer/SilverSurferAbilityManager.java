package com.projecthero.mod.silversurfer;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.hero.data.ExperimentalState;

import net.minecraft.server.level.ServerPlayer;

/**
 * Bridges the universal ability slots to the Silver Surfer (v0.17.1). {@link com.projecthero.mod.hero.AbilityRouter} hands
 * him the slots when {@link #hasContext} is true -- has the power and no mutation selected. Shift is read server-side.
 *
 * <pre>
 *   R (1)  Power Cosmic Blast (tap / hold)          Shift+R  Cosmic Barrage
 *   G (2)  Board Strike / hold: Board Orbit         Shift+G  Transmutation
 *   X (3)  Cosmic Dash                              Shift+X  Light-Speed
 *   Z (4)  Cosmic Nova / hold: Gravity Well         Shift+Z  Herald's Meteor Storm     (v0.18.8: was C)
 *   V (5)  Cosmic Awareness (toggle)                Shift+V  Healing Touch
 *   C (6)  Cosmic Barrier (hold)                    Shift+C  Molecular Phase (hold)   (v0.18.8: was Z)
 * </pre>
 * Double-tap jump is the board (its own payload); H and N do nothing.
 */
public final class SilverSurferAbilityManager {
	static final int REPEAT_WINDOW = 25;

	private static final Map<UUID, long[]> LAST_PRESS = new ConcurrentHashMap<>();

	private SilverSurferAbilityManager() {
	}

	static void clearSessionState() {
		LAST_PRESS.clear();
	}

	static void forget(UUID id) {
		LAST_PRESS.remove(id);
	}

	public static boolean hasContext(ServerPlayer player) {
		if (!SilverSurfer.hasPower(player)) {
			return false;
		}
		ExperimentalState st = player.getAttachedOrElse(ModAttachments.EXPERIMENTAL_STATE, null);
		return st == null || st.activePower.isEmpty();
	}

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
		boolean repeat = last[i] >= 0L && now - last[i] <= REPEAT_WINDOW && now >= last[i];
		last[i] = now;
		return !repeat;
	}

	public static void handle(ServerPlayer player, AbilitySlot slot, boolean pressed) {
		// R refires as fast as its cooldown allows (a running hold ignores another press)
		if (slot != AbilitySlot.SLOT_1 && !freshPress(player, slot, pressed)) {
			return;
		}
		boolean shift = player.isShiftKeyDown();
		switch (slot) {
			case SLOT_1 -> {
				if (!pressed) {
					SilverSurferAbilities.releaseBlast(player);
				} else if (shift) {
					SilverSurferAbilities.barrage(player);
				} else {
					SilverSurferAbilities.pressBlast(player);
				}
			}
			case SLOT_2 -> {
				// v0.18.8: tap G Board Strike (on release), hold G Board Orbit
				if (!pressed) {
					SilverSurferAbilities.releaseBoard(player);
				} else if (shift) {
					SilverSurferAbilities.transmute(player);
				} else {
					SilverSurferAbilities.pressBoard(player);
				}
			}
			case SLOT_3 -> {
				if (pressed) {
					if (shift) {
						SilverSurferAbilities.lightSpeed(player);
					} else {
						SilverSurferAbilities.dash(player);
					}
				}
			}
			case SLOT_4 -> {
				// v0.18.8 (user): Z is the strong moves now -- tap Nova (on release), hold Gravity Well, Shift+Z the Meteor Storm
				if (!pressed) {
					SilverSurferAbilities.releaseNova(player);
				} else if (shift) {
					SilverSurferAbilities.meteorStorm(player);
				} else {
					SilverSurferAbilities.pressNova(player);
				}
			}
			case SLOT_5 -> {
				if (pressed) {
					if (shift) {
						SilverSurferAbilities.heal(player);
					} else {
						SilverSurferAbilities.toggleAwareness(player);
					}
				}
			}
			case SLOT_6 -> {
				// v0.18.8 (user): C is defence now -- hold the barrier (letting go fires it back), Shift+C hold the phase
				if (!pressed) {
					SilverSurferAbilities.lowerBarrier(player);
					SilverSurferAbilities.endPhase(player);
				} else if (shift) {
					SilverSurferAbilities.phase(player);
				} else {
					SilverSurferAbilities.raiseBarrier(player);
				}
			}
			default -> {
			}
		}
	}

	public static String[] idsOf(AbilitySlot slot) {
		return switch (slot) {
			case SLOT_1 -> new String[] { SilverSurferAbilities.BLAST, SilverSurferAbilities.BARRAGE };
			case SLOT_2 -> new String[] { SilverSurferAbilities.BOARD, SilverSurferAbilities.TRANSMUTE };
			case SLOT_3 -> new String[] { SilverSurferAbilities.DASH, SilverSurferAbilities.LIGHT_SPEED };
			case SLOT_4 -> new String[] { SilverSurferAbilities.NOVA, SilverSurferAbilities.METEOR };
			case SLOT_5 -> new String[] { SilverSurferAbilities.AWARENESS, SilverSurferAbilities.HEAL };
			case SLOT_6 -> new String[] { SilverSurferAbilities.BARRIER, SilverSurferAbilities.PHASE };
			default -> new String[0];
		};
	}

	/** v0.18.8: the slot's hold move (hold G, hold Z), or null. R's hold (the beam) shares the bolt's id. */
	public static String holdIdOf(AbilitySlot slot) {
		return switch (slot) {
			case SLOT_2 -> SilverSurferAbilities.ORBIT;
			case SLOT_4 -> SilverSurferAbilities.WELL;
			default -> null;
		};
	}

	public static int maxCooldown(String id) {
		return switch (id) {
			case SilverSurferAbilities.BLAST -> SilverSurferConfig.BEAM_COOLDOWN;
			case SilverSurferAbilities.BARRAGE -> SilverSurferConfig.BARRAGE_COOLDOWN;
			case SilverSurferAbilities.BOARD -> SilverSurferConfig.BOARD_COOLDOWN;
			case SilverSurferAbilities.TRANSMUTE -> SilverSurferConfig.TRANSMUTE_COOLDOWN;
			case SilverSurferAbilities.DASH -> SilverSurferConfig.DASH_COOLDOWN;
			case SilverSurferAbilities.LIGHT_SPEED -> SilverSurferConfig.LIGHT_SPEED_COOLDOWN;
			case SilverSurferAbilities.BARRIER -> SilverSurferConfig.BARRIER_BREAK_COOLDOWN;
			case SilverSurferAbilities.PHASE -> SilverSurferConfig.PHASE_COOLDOWN;
			case SilverSurferAbilities.AWARENESS -> SilverSurferConfig.AWARENESS_COOLDOWN;
			case SilverSurferAbilities.HEAL -> SilverSurferConfig.HEAL_COOLDOWN;
			case SilverSurferAbilities.NOVA -> SilverSurferConfig.NOVA_COOLDOWN;
			case SilverSurferAbilities.METEOR -> SilverSurferConfig.METEOR_COOLDOWN;
			case SilverSurferAbilities.ORBIT -> SilverSurferConfig.ORBIT_COOLDOWN;
			case SilverSurferAbilities.WELL -> SilverSurferConfig.WELL_COOLDOWN;
			default -> 0;
		};
	}
}
