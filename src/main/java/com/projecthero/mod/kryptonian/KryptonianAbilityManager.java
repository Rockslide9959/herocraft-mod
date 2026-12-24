package com.projecthero.mod.kryptonian;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.hero.data.ExperimentalState;

import net.minecraft.server.level.ServerPlayer;

/**
 * Bridges the universal ability slots to the Kryptonian (v0.14.8). {@link com.projecthero.mod.hero.AbilityRouter} hands
 * him the slots when {@link #hasContext} is true -- has the power and no mutation selected on the wheel (a Primary power
 * rules the mutations out anyway). Shift is read server-side off the player's sneak state.
 *
 * <pre>
 *   v0.14.16 layout:
 *   R (1)  Punch combo (hold: charged) Shift+R  Thunderclap
 *   G (2)  Heat Vision (hold)         Shift+G  Ground Pound
 *   X (3)  Super Dash / Flight Boost  Shift+X  Sky Launch
 *   Z (4)  Freeze Breath (hold)       Shift+Z  SOLAR FLARE
 *   V (5)  X-Ray Vision (toggle)      Shift+V  Pick Up / Set Down  (V while carrying: throw)
 *   C (6)  Super-Speed Barrage        Shift+C  Meteor Strike
 *   v0.18.11: hold V = Super Speed; in flight R = flying punch, C = fast passes;
 *   holding someone R = blows (hold), G = heat vision in the face, X = up and slam, V = hurl, Shift+V = set down
 * </pre>
 * H stays the power wheel and N does nothing: neither is ever routed here.
 *
 * <p>v0.14.16: the OS key-repeat of a held key arrives as more "pressed" packets; a press counts only after the key was
 * let go (or after {@link #REPEAT_WINDOW} ticks of silence), so a held V cannot flicker X-Ray on and off.
 */
public final class KryptonianAbilityManager {
	/** Ticks within which another "pressed" for a still-held slot is the keyboard's auto-repeat, not a new press. */
	static final int REPEAT_WINDOW = 25;

	/** Player -> per-slot game time of the last press (or repeat) while the key is held; -1 once released. */
	private static final Map<UUID, long[]> LAST_PRESS = new ConcurrentHashMap<>();

	private KryptonianAbilityManager() {
	}

	static void clearSessionState() {
		LAST_PRESS.clear();
	}

	static void forget(UUID id) {
		LAST_PRESS.remove(id);
	}

	public static boolean hasContext(ServerPlayer player) {
		if (!Kryptonian.hasPower(player)) {
			return false;
		}
		ExperimentalState st = player.getAttachedOrElse(ModAttachments.EXPERIMENTAL_STATE, null);
		return st == null || st.activePower.isEmpty();
	}

	/** True for a real key-down, false for the auto-repeat of a key that is still held. Releases always pass. */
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
		if (pressed && (KryptonianMoves.busy(player) || KryptonianFeats.busy(player))) {
			return; // v0.18.11: mid flying punch, mid pass or mid slam -- his body is spoken for
		}
		boolean shift = player.isShiftKeyDown();
		boolean holding = KryptonianAbilities.holding(player);
		if (pressed && KryptonianFeats.hasChunk(player) && (slot == AbilitySlot.SLOT_6 || shift && (slot == AbilitySlot.SLOT_1
				|| slot == AbilitySlot.SLOT_2 || slot == AbilitySlot.SLOT_4))) {
			KryptonianFeats.dropChunk(player); // v0.18.11: a move that needs both hands
		}
		switch (slot) {
			case SLOT_1 -> {
				// v0.18.11: tap = the combo, hold = a charged punch, in flight = a flying punch, holding someone = blows
				if (!pressed) {
					KryptonianMoves.releasePunch(player);
				} else if (shift && !holding) {
					KryptonianAbilities.thunderclap(player);
				} else {
					KryptonianMoves.pressPunch(player);
				}
			}
			case SLOT_2 -> {
				if (!pressed) {
					KryptonianAbilities.stopHeatVision(player);
				} else if (shift) {
					KryptonianAbilities.groundSlam(player);
				} else if (holding) {
					KryptonianMoves.faceBlast(player);
				} else {
					KryptonianAbilities.startHeatVision(player);
				}
			}
			case SLOT_3 -> {
				if (!pressed) {
					KryptonianFeats.releaseLaunch(player);
				} else {
					if (shift) {
						KryptonianFeats.pressLaunch(player); // v0.18.11: tap = Sky Launch, hold = Moonshot
					} else if (holding) {
						KryptonianMoves.carrySlam(player);
					} else if (!Kryptonian.isFlying(player)) { // v0.18.2: in flight X is empty (the boost is a double press of Sprint)
						KryptonianAbilities.superDash(player);
					}
				}
			}
			case SLOT_4 -> {
				if (!pressed) {
					KryptonianFeats.releaseBreath(player);
				} else if (shift) {
					KryptonianAbilities.solarFlare(player);
				} else {
					KryptonianFeats.pressBreath(player); // v0.18.11: tap = gust, hold = Freeze Breath
				}
			}
			case SLOT_5 -> {
				if (!pressed) {
					KryptonianMoves.releaseSight(player);
				} else {
					if (holding) {
						if (shift) {
							KryptonianAbilities.setDown(player); // v0.14.16: gently, no throw, no damage
						} else {
							KryptonianAbilities.throwHeld(player);
						}
					} else if (KryptonianFeats.hasChunk(player)) {
						if (shift) {
							KryptonianFeats.dropChunk(player);
						} else {
							KryptonianFeats.throwChunk(player);
						}
					} else if (shift) {
						KryptonianAbilities.pickUp(player);
					} else {
						KryptonianMoves.pressSight(player); // v0.18.11: tap = X-Ray Vision, hold = Super Speed
					}
				}
			}
			case SLOT_6 -> {
				if (pressed) {
					if (shift) {
						KryptonianAbilities.meteorStrike(player);
					} else if (Kryptonian.isFlying(player) && !holding) {
						KryptonianMoves.airPasses(player);
					} else {
						KryptonianAbilities.barrage(player);
					}
				}
			}
			default -> {
			}
		}
	}

	/** The two moves on one key: [plain, shift]. */
	public static String[] idsOf(AbilitySlot slot) {
		return switch (slot) {
			case SLOT_1 -> new String[] { KryptonianAbilities.PUNCH, KryptonianAbilities.THUNDERCLAP };
			case SLOT_2 -> new String[] { KryptonianAbilities.HEAT_VISION, KryptonianAbilities.GROUND_SLAM };
			case SLOT_3 -> new String[] { KryptonianAbilities.SUPER_DASH, KryptonianAbilities.SKY_LAUNCH };
			case SLOT_4 -> new String[] { KryptonianAbilities.GUST, KryptonianAbilities.SOLAR_FLARE };
			case SLOT_5 -> new String[] { KryptonianAbilities.XRAY, KryptonianAbilities.SUPER_GRAB };
			case SLOT_6 -> new String[] { KryptonianAbilities.BARRAGE, KryptonianAbilities.METEOR_STRIKE };
			default -> new String[0];
		};
	}

	/**
	 * v0.18.11: what each key does for him right now ([plain, shift]): his hands full, in the air, or neither. Client-safe
	 * (HUD, move list).
	 */
	public static String[] idsFor(net.minecraft.world.entity.player.Player player, AbilitySlot slot) {
		var s = player.getAttachedOrElse(ModAttachments.KRYPTONIAN_STATE, null);
		if (s != null && s.heldId >= 0 && s.heldChunk) {
			if (slot == AbilitySlot.SLOT_1) {
				return new String[] { KryptonianAbilities.CHUNK_THROW, KryptonianAbilities.THUNDERCLAP };
			}
			if (slot == AbilitySlot.SLOT_5) {
				return new String[] { KryptonianAbilities.CHUNK_THROW, KryptonianAbilities.CHUNK_DROP };
			}
		} else if (s != null && s.heldId >= 0) {
			switch (slot) {
				case SLOT_1 -> {
					return new String[] { KryptonianAbilities.PUMMEL };
				}
				case SLOT_2 -> {
					return new String[] { KryptonianAbilities.FACE_BLAST, KryptonianAbilities.GROUND_SLAM };
				}
				case SLOT_3 -> {
					return new String[] { KryptonianAbilities.CARRY_SLAM, KryptonianAbilities.SKY_LAUNCH };
				}
				case SLOT_5 -> {
					return new String[] { KryptonianAbilities.HURL, KryptonianAbilities.SET_DOWN };
				}
				default -> {
				}
			}
		} else if (s != null && s.heatVision && slot == AbilitySlot.SLOT_1) {
			return new String[] { KryptonianAbilities.HEAT_SWEEP, KryptonianAbilities.THUNDERCLAP };
		} else if (s != null && s.flying) {
			if (slot == AbilitySlot.SLOT_1) {
				return new String[] { KryptonianAbilities.FLYING_PUNCH, KryptonianAbilities.THUNDERCLAP };
			}
			if (slot == AbilitySlot.SLOT_6) {
				return new String[] { KryptonianAbilities.AIR_PASSES, KryptonianAbilities.METEOR_STRIKE };
			}
		}
		return idsOf(slot);
	}

	/** v0.18.11: the move on a key's hold (its tap being [0] of {@link #idsFor}), or null. Client-safe. */
	public static String holdId(net.minecraft.world.entity.player.Player player, AbilitySlot slot) {
		var s = player.getAttachedOrElse(ModAttachments.KRYPTONIAN_STATE, null);
		boolean full = s != null && s.heldId >= 0;
		return slot == AbilitySlot.SLOT_1 && !full && (s == null || !s.flying) ? KryptonianAbilities.CHARGED_PUNCH
				: slot == AbilitySlot.SLOT_5 && !full ? KryptonianAbilities.SUPER_SPEED
				: slot == AbilitySlot.SLOT_4 ? KryptonianAbilities.FREEZE_BREATH : null;
	}

	/** v0.18.11: the move on Shift + a held key (its tap being [1] of {@link #idsFor}), or null. */
	public static String shiftHoldId(AbilitySlot slot) {
		return slot == AbilitySlot.SLOT_3 ? KryptonianAbilities.MOONSHOT : null;
	}

	public static int maxCooldown(String id) {
		return switch (id) {
			case KryptonianAbilities.CHARGED_PUNCH -> KryptonianConfig.CHARGED_COOLDOWN;
			case KryptonianAbilities.FLYING_PUNCH -> KryptonianConfig.FLY_PUNCH_COOLDOWN;
			case KryptonianAbilities.AIR_PASSES -> KryptonianConfig.PASSES_COOLDOWN;
			case KryptonianAbilities.SUPER_SPEED -> KryptonianConfig.SUPER_SPEED_TICKS + KryptonianConfig.SUPER_SPEED_COOLDOWN;
			case KryptonianAbilities.FACE_BLAST -> KryptonianConfig.FACE_BLAST_COOLDOWN;
			case KryptonianAbilities.CARRY_SLAM -> KryptonianConfig.CARRY_SLAM_COOLDOWN;
			case KryptonianAbilities.GUST -> KryptonianConfig.GUST_COOLDOWN;
			case KryptonianAbilities.HEAT_SWEEP -> KryptonianConfig.SWEEP_COOLDOWN;
			case KryptonianAbilities.GROUND_CHUNK -> KryptonianConfig.CHUNK_COOLDOWN;
			case KryptonianAbilities.MOONSHOT -> KryptonianConfig.MOON_COOLDOWN;
			case KryptonianAbilities.PUNCH -> KryptonianConfig.PUNCH_COOLDOWN;
			case KryptonianAbilities.HEAT_VISION -> KryptonianConfig.HEAT_COOLDOWN;
			case KryptonianAbilities.FREEZE_BREATH -> KryptonianConfig.BREATH_COOLDOWN;
			case KryptonianAbilities.THUNDERCLAP -> KryptonianConfig.CLAP_COOLDOWN;
			case KryptonianAbilities.GROUND_SLAM -> KryptonianConfig.SLAM_COOLDOWN;
			case KryptonianAbilities.SOLAR_FLARE -> KryptonianConfig.FLARE_COOLDOWN;
			case KryptonianAbilities.SUPER_DASH -> KryptonianConfig.DASH_COOLDOWN;
			case KryptonianAbilities.SKY_LAUNCH -> KryptonianConfig.LAUNCH_COOLDOWN;
			case KryptonianAbilities.SUPER_GRAB -> KryptonianConfig.GRAB_COOLDOWN;
			case KryptonianAbilities.BARRAGE -> KryptonianConfig.BARRAGE_COOLDOWN;
			case KryptonianAbilities.METEOR_STRIKE -> KryptonianConfig.STRIKE_COOLDOWN;
			default -> 0;
		};
	}

	/** v0.14.16: Solar Energy cost of a move (per second for the held ones) -- the HUD / guide / tests. */
	public static float cost(String id) {
		return switch (id) {
			case KryptonianAbilities.CHARGED_PUNCH -> KryptonianConfig.CHARGED_COST;
			case KryptonianAbilities.FLYING_PUNCH -> KryptonianConfig.FLY_PUNCH_COST;
			case KryptonianAbilities.AIR_PASSES -> KryptonianConfig.PASSES_COST;
			case KryptonianAbilities.SUPER_SPEED -> KryptonianConfig.SUPER_SPEED_COST;
			case KryptonianAbilities.PUMMEL -> KryptonianConfig.PUMMEL_COST;
			case KryptonianAbilities.FACE_BLAST -> KryptonianConfig.FACE_BLAST_COST;
			case KryptonianAbilities.CARRY_SLAM -> KryptonianConfig.CARRY_SLAM_COST;
			case KryptonianAbilities.GUST -> KryptonianConfig.GUST_COST;
			case KryptonianAbilities.HEAT_SWEEP -> KryptonianConfig.SWEEP_COST;
			case KryptonianAbilities.GROUND_CHUNK -> KryptonianConfig.CHUNK_COST;
			case KryptonianAbilities.MOONSHOT -> KryptonianConfig.MOON_COST;
			case KryptonianAbilities.PUNCH -> KryptonianConfig.PUNCH_COST;
			case KryptonianAbilities.HEAT_VISION -> KryptonianConfig.HEAT_COST_PER_SECOND;
			case KryptonianAbilities.FREEZE_BREATH -> KryptonianConfig.BREATH_COST_PER_SECOND;
			case KryptonianAbilities.THUNDERCLAP -> KryptonianConfig.CLAP_COST;
			case KryptonianAbilities.GROUND_SLAM -> KryptonianConfig.SLAM_COST;
			case KryptonianAbilities.SOLAR_FLARE -> KryptonianConfig.FLARE_MIN_SOLAR;
			case KryptonianAbilities.SUPER_DASH -> KryptonianConfig.DASH_COST;
			case KryptonianAbilities.SKY_LAUNCH -> KryptonianConfig.LAUNCH_COST;
			case KryptonianAbilities.BARRAGE -> KryptonianConfig.BARRAGE_COST;
			case KryptonianAbilities.METEOR_STRIKE -> KryptonianConfig.STRIKE_COST;
			default -> 0f; // X-Ray, Pick Up: free
		};
	}
}
