package com.projecthero.mod.ghostrider;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.hero.data.ExperimentalState;

import net.minecraft.server.level.ServerPlayer;

/**
 * Bridges the universal ability slots to Ghost Rider (v0.16.5). {@link com.projecthero.mod.hero.AbilityRouter} hands him
 * the slots when {@link #hasContext} is true -- has the power and no mutation selected. Shift is read server-side off the
 * player's sneak state. The moves themselves check the form
 * ({@link GhostRider#canAct}); the chain's (Combo, Hook, Cyclone, Guard) need the Spirit.
 *
 * <pre>
 *   R (1)  Chain Combo / hold: Hellfire Breath     Shift+R  Hellfire Shotgun
 *   G (2)  Chain Hook              Shift+G  Chain Cyclone
 *   X (3)  Hell Cycle / riding: Cycle Jump      Shift+X  Hellfire Rush / riding: send the bike back
 *   Z (4)  Penance Stare           Shift+Z  Judgement Day
 *   V (5)  Possess Ride            Shift+V  Fire Walk
 *   C (6)  Chain Guard (hold)      Shift+C  Judgement Mark
 * </pre>
 * H is the change (its own payload) and N does nothing.
 */
public final class GhostRiderAbilityManager {
	static final int REPEAT_WINDOW = 25;

	private static final Map<UUID, long[]> LAST_PRESS = new ConcurrentHashMap<>();

	private GhostRiderAbilityManager() {
	}

	static void clearSessionState() {
		LAST_PRESS.clear();
	}

	static void forget(UUID id) {
		LAST_PRESS.remove(id);
	}

	public static boolean hasContext(ServerPlayer player) {
		if (!GhostRider.hasPower(player)) {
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
		boolean shift = player.isShiftKeyDown();
		switch (slot) {
			case SLOT_1 -> {
				if (!pressed) {
					GhostRiderFire.releaseR(player);
				} else if (shift) {
					GhostRiderFire.shotgun(player);
				} else {
					GhostRiderFire.pressR(player);
				}
			}
			case SLOT_2 -> {
				if (!pressed) {
					GhostRiderChain.releaseG(player);
				} else if (shift && !GhostRiderChain.hooked(player)) {
					GhostRiderChain.cyclone(player);
				} else {
					GhostRiderChain.pressG(player);
				}
			}
			case SLOT_3 -> {
				if (pressed) {
					// (riding the bike Shift does not dismount -- PlayerMixin -- so Shift+X reaches here)
					boolean possessing = GhostRiderRide.riding(player);
					if (possessing) {
						GhostRiderRide.release(player, true); // X swaps it for the bike, Shift+X only lets it go
					}
					if (possessing && shift) {
						return;
					}
					if (shift && !GhostRiderAbilities.riding(player)) {
						GhostRiderAbilities.rush(player);
					} else if (shift) {
						GhostRiderAbilities.sendCycleBack(player);
					} else {
						GhostRiderAbilities.cycleKey(player);
					}
				}
			}
			case SLOT_4 -> {
				if (pressed) {
					if (shift) {
						GhostRiderJudgement.judgementDay(player);
					} else {
						GhostRiderJudgement.stare(player);
					}
				}
			}
			case SLOT_5 -> {
				if (pressed) {
					if (shift) {
						GhostRiderFireWalk.walk(player);
					} else {
						GhostRiderRide.key(player);
					}
				}
			}
			case SLOT_6 -> {
				if (!pressed) {
					GhostRiderChain.releaseGuard(player);
				} else if (shift) {
					GhostRiderAbilities.mark(player);
				} else if (GhostRiderAbilities.riding(player)) {
					GhostRiderAbilities.drift(player);
				} else {
					GhostRiderChain.guard(player);
				}
			}
			default -> {
			}
		}
	}

	/** The two moves on one key on foot: [plain, shift]. */
	public static String[] idsOf(AbilitySlot slot) {
		return idsOf(slot, false, true);
	}

	/** The two moves on one key, on foot or on the Hell Cycle: [plain, shift]. Without the {@code chain} R is only the held breath. */
	public static String[] idsOf(AbilitySlot slot, boolean riding, boolean chain) {
		return switch (slot) {
			case SLOT_1 -> new String[] { chain ? GhostRiderAbilities.COMBO : GhostRiderAbilities.BREATH, GhostRiderAbilities.SHOTGUN };
			case SLOT_2 -> new String[] { GhostRiderAbilities.HOOK, GhostRiderAbilities.CYCLONE };
			case SLOT_3 -> riding ? new String[] { GhostRiderAbilities.CYCLE_JUMP, GhostRiderAbilities.CYCLE }
					: new String[] { GhostRiderAbilities.CYCLE, GhostRiderAbilities.RUSH };
			case SLOT_4 -> new String[] { GhostRiderAbilities.STARE, GhostRiderAbilities.JUDGEMENT };
			case SLOT_5 -> new String[] { GhostRiderAbilities.POSSESS, GhostRiderAbilities.FIRE_WALK };
			case SLOT_6 -> new String[] { riding ? GhostRiderAbilities.DRIFT : GhostRiderAbilities.GUARD, GhostRiderAbilities.MARK };
			default -> new String[0];
		};
	}

	/** Does this move need the chain, so the Spirit? */
	public static boolean chainMove(String id) {
		return switch (id) {
			case GhostRiderAbilities.COMBO, GhostRiderAbilities.HOOK, GhostRiderAbilities.CYCLONE, GhostRiderAbilities.GUARD -> true;
			default -> false;
		};
	}

	public static int maxCooldown(String id) {
		return switch (id) {
			case GhostRiderAbilities.BREATH -> GhostRiderConfig.BREATH_COOLDOWN;
			case GhostRiderAbilities.SHOTGUN -> GhostRiderConfig.SHOTGUN_COOLDOWN;
			case GhostRiderAbilities.HOOK -> GhostRiderConfig.HOOK_COOLDOWN;
			case GhostRiderAbilities.CYCLONE -> GhostRiderConfig.CYCLONE_COOLDOWN;
			case GhostRiderAbilities.CYCLE -> GhostRiderConfig.CYCLE_COOLDOWN;
			case GhostRiderAbilities.CYCLE_JUMP -> GhostRiderConfig.CYCLE_JUMP_COOLDOWN;
			case GhostRiderAbilities.MARK -> GhostRiderConfig.MARK_COOLDOWN;
			case GhostRiderAbilities.STARE -> GhostRiderConfig.STARE_COOLDOWN;
			case GhostRiderAbilities.JUDGEMENT -> GhostRiderConfig.JUDGE_COOLDOWN;
			case GhostRiderAbilities.RUSH -> GhostRiderConfig.RUSH_COOLDOWN;
			case GhostRiderAbilities.POSSESS -> GhostRiderConfig.POSSESS_COOLDOWN;
			case GhostRiderAbilities.FIRE_WALK -> GhostRiderConfig.FIRE_WALK_COOLDOWN;
			case GhostRiderAbilities.GUARD -> GhostRiderConfig.GUARD_COOLDOWN;
			case GhostRiderAbilities.DRIFT -> GhostRiderConfig.DRIFT_COOLDOWN;
			default -> 0;
		};
	}

	/** Hellfire cost of a move (the first lash for the Chain Combo, per hit for the held Breath). */
	public static float cost(String id) {
		return switch (id) {
			case GhostRiderAbilities.COMBO -> GhostRiderConfig.LASH_COST[0];
			case GhostRiderAbilities.BREATH -> GhostRiderConfig.BREATH_COST_PER_HIT;
			case GhostRiderAbilities.SHOTGUN -> GhostRiderConfig.SHOTGUN_COST;
			case GhostRiderAbilities.HOOK -> GhostRiderConfig.HOOK_COST;
			case GhostRiderAbilities.CYCLONE -> GhostRiderConfig.CYCLONE_COST;
			case GhostRiderAbilities.CYCLE_JUMP -> GhostRiderConfig.CYCLE_JUMP_COST;
			case GhostRiderAbilities.MARK -> GhostRiderConfig.MARK_COST;
			case GhostRiderAbilities.STARE -> GhostRiderConfig.STARE_COST;
			case GhostRiderAbilities.JUDGEMENT -> GhostRiderConfig.JUDGE_COST;
			case GhostRiderAbilities.RUSH -> GhostRiderConfig.RUSH_COST;
			case GhostRiderAbilities.POSSESS -> GhostRiderConfig.POSSESS_COST;
			case GhostRiderAbilities.FIRE_WALK -> GhostRiderConfig.FIRE_WALK_COST;
			case GhostRiderAbilities.GUARD -> GhostRiderConfig.GUARD_COST;
			case GhostRiderAbilities.DRIFT -> GhostRiderConfig.DRIFT_COST;
			default -> 0f;
		};
	}
}
