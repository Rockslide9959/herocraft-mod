package com.projecthero.mod.stand;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.hero.data.ExperimentalState;

import net.minecraft.server.level.ServerPlayer;

/**
 * Bridges the universal ability slots to the player's Stand (v0.17.2). {@link com.projecthero.mod.hero.AbilityRouter}
 * hands the slots over when {@link #hasContext} is true -- a Stand user with no mutation selected. Shift is read
 * server-side off the sneak state. Star Platinum:
 *
 * <pre>
 *   R (1)  tap: Platinum Smash, hold: ORA Barrage    Shift+R  Star Finger
 *   G (2)  Ora Chase                                Shift+G  Ball Bearing Flick
 *   X (3)  Stand Jump                               Shift+X  Ora Rush
 *   Z (4)  Star Breaker (hold)                      Shift+Z  Star Platinum: The World (again: time resumes)
 *   V (5)  Stand Guard (hold)                       Shift+V  Stand Grab (holding: V throws, Shift+V puts down, R punches)
 *   C (6)  Super Inhale                             Shift+C  ORAAA Uppercut
 *   N (8)  pose (Shift+N is the Stand Menu, client-side)
 * </pre>
 * H summons / dismisses (its own payload). A held move started with Shift ends on release however Shift is then. v0.17.3: R
 * decides tap or hold by how long it stays down ({@link StandConfig#HOLD_THRESHOLD}, see {@link StarPlatinum#rPressed}).
 */
public final class StandAbilityManager {
	static final int REPEAT_WINDOW = 25;

	private static final Map<UUID, long[]> LAST_PRESS = new ConcurrentHashMap<>();

	private StandAbilityManager() {
	}

	static void clearSessionState() {
		LAST_PRESS.clear();
	}

	static void forget(UUID id) {
		LAST_PRESS.remove(id);
	}

	public static boolean hasContext(ServerPlayer player) {
		if (!Stands.hasPower(player)) {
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
		if (!freshPress(player, slot, pressed)) {
			return;
		}
		if (pressed && (TimeStop.actionsLocked(player) || !player.isAlive() || player.isSpectator())) {
			return;
		}
		boolean shift = player.isShiftKeyDown();
		// v0.18.2: each Stand its own keys (The World on Star Platinum's engine; Tusk and Mandom their own)
		StandType type = Stands.type(player);
		if (type == StandType.THE_WORLD) {
			TheWorld.handle(player, slot, pressed, shift);
			return;
		}
		if (type == StandType.TUSK) {
			Tusk.handle(player, slot, pressed, shift);
			return;
		}
		if (type == StandType.MANDOM) {
			Mandom.handle(player, slot, pressed, shift);
			return;
		}
		switch (slot) {
			case SLOT_1 -> {
				if (!pressed) {
					StarPlatinum.rReleased(player);
				} else {
					StarPlatinum.rPressed(player, shift);
				}
			}
			case SLOT_2 -> {
				if (pressed) {
					if (shift) {
						StarPlatinum.flick(player);
					} else {
						StarPlatinum.oraChase(player);
					}
				}
			}
			case SLOT_3 -> {
				if (pressed) {
					if (shift) {
						StarPlatinum.oraRush(player);
					} else {
						StarPlatinum.standJump(player);
					}
				}
			}
			case SLOT_4 -> {
				if (!pressed) {
					StarPlatinum.releaseBreaker(player);
				} else if (shift) {
					StarPlatinum.theWorld(player);
				} else {
					StarPlatinum.startBreaker(player);
				}
			}
			case SLOT_5 -> {
				if (!pressed) {
					StarPlatinum.stopGuard(player);
				} else if (Stands.state(player).grabbedEntity != -1) {
					// holding something: V throws it, Shift+V sets it down gently
					if (shift) {
						StarPlatinum.putDown(player);
					} else {
						StarPlatinum.hurl(player);
					}
				} else if (shift) {
					StarPlatinum.grabKey(player);
				} else {
					StarPlatinum.startGuard(player);
				}
			}
			case SLOT_6 -> {
				if (pressed) {
					if (shift) {
						StarPlatinum.uppercut(player);
					} else {
						StarPlatinum.inhale(player);
					}
				}
			}
			case SLOT_8 -> {
				if (pressed && !shift) {
					Stands.togglePose(player);
				}
			}
			default -> {
			}
		}
	}

	/** The two moves on one key: [plain, shift]. */
	public static String[] idsOf(AbilitySlot slot) {
		return switch (slot) {
			case SLOT_1 -> new String[] { StandMove.PLATINUM_SMASH, StandMove.STAR_FINGER };
			case SLOT_2 -> new String[] { StandMove.ORA_CHASE, StandMove.BEARING_FLICK };
			case SLOT_3 -> new String[] { StandMove.STAND_JUMP, StandMove.ORA_RUSH };
			case SLOT_4 -> new String[] { StandMove.STAR_BREAKER, StandMove.THE_WORLD };
			case SLOT_5 -> new String[] { StandMove.GUARD, StandMove.STAND_GRAB };
			case SLOT_6 -> new String[] { StandMove.INHALE, StandMove.UPPERCUT };
			default -> new String[0];
		};
	}

	/** v0.17.5: the key's hold move with its own cooldown (R: the ORA Barrage), or null. */
	public static String holdIdOf(AbilitySlot slot) {
		return slot == AbilitySlot.SLOT_1 ? StandMove.ORA_BARRAGE : null;
	}

	public static int maxCooldown(String id) {
		return maxCooldown(StandType.STAR_PLATINUM, id);
	}

	public static float cost(String id) {
		return cost(StandType.STAR_PLATINUM, id);
	}

	// ---------------------------------------------------------------- v0.18.2: per Stand (HUD, menu)

	/** {@code type}'s two moves on one key: [plain, shift]; "" where the key has none. */
	public static String[] idsOf(StandType type, AbilitySlot slot) {
		if (type == null || type == StandType.STAR_PLATINUM) {
			return idsOf(slot);
		}
		int s = slot.ordinal() + 1;
		StandMove plain = type.move(s, false);
		StandMove shift = type.move(s, true);
		return new String[] { plain == null ? "" : plain.id(), shift == null ? "" : shift.id() };
	}

	/** {@code type}'s hold move with its own cooldown on that key (R: the barrage, Tusk's X: Nail Glide), or null. */
	public static String holdIdOf(StandType type, AbilitySlot slot) {
		if (type == null) {
			return null;
		}
		StandMove m = type.holdMove(slot.ordinal() + 1);
		return m == null ? null : m.id();
	}

	public static int maxCooldown(StandType type, String id) {
		StandMove m = (type == null ? StandType.STAR_PLATINUM : type).move(id);
		return m == null ? 0 : m.cooldown();
	}

	public static float cost(StandType type, String id) {
		StandMove m = (type == null ? StandType.STAR_PLATINUM : type).move(id);
		return m == null ? 0f : m.cost();
	}

	/** The move's name key as {@code type} calls it (The World's MUDA names for the shared moves). */
	public static String nameKey(StandType type, String id) {
		StandMove m = (type == null ? StandType.STAR_PLATINUM : type).move(id);
		return m == null ? "projecthero.stand.move." + id : m.nameKey();
	}
}
