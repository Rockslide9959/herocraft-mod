package com.projecthero.mod.spin;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.hero.data.ExperimentalState;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * v0.17.3 the Spin: bridges the universal ability slots to the Spin. {@link com.projecthero.mod.hero.AbilityRouter} hands him
 * the slots when {@link #hasContext} is true. Shift is read server-side; a key's release goes to the same move its press did (so
 * letting go of Shift before Z still fires the Ball Breaker).
 *
 * <pre>
 *   v0.17.7 revamp (user-approved):
 *   R       Steel Ball            Shift+R       Wrecking Ball
 *   G       Spin Touch            Shift+G       Spin Quake
 *   hold Z  Golden Spin           hold Shift+Z  ULTIMATE Ball Breaker (needs a full Spin bar)
 *   X       Spin Step             Shift+X       Valkyrie (tap: call her; hold 1 s while she is out: send her away)
 *   V       Spin Scan             Shift+V       Spin Heal
 *   hold C  Spin Shield           Shift+C       Face Spin
 * </pre>
 * H stays the power selector and N does nothing for him.
 */
public final class SpinAbilityManager {
	public static final String STEEL_BALL = "steel_ball";
	public static final String WRECKING_BALL = "wrecking_ball";
	public static final String SPIN_TOUCH = "spin_touch";
	public static final String SPIN_QUAKE = "spin_quake";
	public static final String GOLDEN_SPIN = "golden_spin";
	public static final String BALL_BREAKER = "ball_breaker";
	public static final String SPIN_STEP = "spin_step";
	public static final String VALKYRIE = "valkyrie";
	public static final String SPIN_SCAN = "spin_scan";
	public static final String SPIN_HEAL = "spin_heal";
	public static final String SPIN_SHIELD = "spin_shield";
	public static final String FACE_SPIN = "face_spin";

	/** The move id each held slot's press went to (so its release reaches the same move). */
	private static final Map<UUID, String[]> HELD = new ConcurrentHashMap<>();
	/**
	 * Shift+X pressed while Valkyrie is out: the game time it went down. A release before {@link SpinConfig#VALKYRIE_DISMISS_HOLD}
	 * is the call; held that long, she is sent away ({@link #tick}). UUID-keyed, no worlds.
	 */
	private static final Map<UUID, Long> VALKYRIE_HOLD = new ConcurrentHashMap<>();

	private SpinAbilityManager() {
	}

	static void clearSessionState() {
		HELD.clear();
		VALKYRIE_HOLD.clear();
	}

	static void forget(UUID id) {
		HELD.remove(id);
		VALKYRIE_HOLD.remove(id);
	}

	/** Ticks Shift+X has been held toward sending Valkyrie away (-1 = not holding). For the tests. */
	public static int valkyrieHoldTicks(ServerPlayer player) {
		Long at = VALKYRIE_HOLD.get(player.getUUID());
		return at == null ? -1 : (int) Math.max(0L, Spin.now(player) - at);
	}

	public static boolean hasContext(ServerPlayer player) {
		if (!Spin.hasPower(player)) {
			return false;
		}
		ExperimentalState st = player.getAttachedOrElse(ModAttachments.EXPERIMENTAL_STATE, null);
		return st == null || st.activePower.isEmpty();
	}

	/** The id the slot's current press went to (null when the key is up). For the tests. */
	public static String heldId(ServerPlayer player, AbilitySlot slot) {
		String[] held = HELD.get(player.getUUID());
		return held == null ? null : held[slot.ordinal()];
	}

	static void tick(ServerPlayer player) {
		// (the Golden Rectangle holds time out in SpinMoves.) Shift+X held while Valkyrie is out: the bar, then she is sent away
		Long at = VALKYRIE_HOLD.get(player.getUUID());
		if (at == null) {
			return;
		}
		int held = (int) Math.max(0L, Spin.now(player) - at);
		if (!player.isAlive() || SpinValkyrie.find(player) == null) {
			VALKYRIE_HOLD.remove(player.getUUID());
			return;
		}
		if (held >= SpinConfig.VALKYRIE_DISMISS_HOLD) {
			VALKYRIE_HOLD.remove(player.getUUID());
			String[] slots = HELD.get(player.getUUID());
			if (slots != null) {
				slots[AbilitySlot.SLOT_3.ordinal()] = null; // the release does nothing now
			}
			SpinValkyrie.dismiss(player);
			return;
		}
		SpinValkyrie.showDismissProgress(player, held);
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
			if (VALKYRIE.equals(id)) {
				// let go before the dismiss filled: a tap, the call
				if (VALKYRIE_HOLD.remove(player.getUUID()) != null) {
					SpinMoves.use(player, VALKYRIE);
				}
			} else if (SPIN_SHIELD.equals(id)) {
				SpinMoves.stopShield(player);
			} else if (id != null && isHold(id)) {
				SpinMoves.releaseCharge(player, id);
			}
			return;
		}
		held[i] = null;
		if (player.isShiftKeyDown()) {
			// v0.18.5 (user, like Tusk): on a horse this Shift was the Shift+key modifier, so it won't get him off (SaddleShift)
			com.projecthero.mod.hero.SaddleShift.markUsed(player);
		}
		if (!player.isAlive() || player.isSpectator()) {
			return;
		}
		String id = moveFor(player, slot, player.isShiftKeyDown());
		if (id == null) {
			return;
		}
		if (SPIN_SHIELD.equals(id)) {
			if (SpinMoves.startShield(player)) {
				held[i] = id;
			}
			return;
		}
		if (isHold(id)) {
			if (SpinMoves.startCharge(player, id)) {
				held[i] = id;
			}
			return;
		}
		if (VALKYRIE.equals(id) && SpinValkyrie.find(player) != null) {
			// she is out: a tap calls her (on the release), a 1 s hold sends her away
			held[i] = id;
			VALKYRIE_HOLD.put(player.getUUID(), Spin.now(player));
			return;
		}
		SpinMoves.use(player, id);
	}

	/** Z and Shift+Z run the Golden Rectangle. (C's Spin Shield is a hold too, but not a rectangle: see {@link #isHeld}.) */
	public static boolean isHold(String id) {
		return GOLDEN_SPIN.equals(id) || BALL_BREAKER.equals(id);
	}

	/** Any move that runs while its key is held: the two rectangle holds and the Spin Shield. */
	public static boolean isHeld(String id) {
		return isHold(id) || SPIN_SHIELD.equals(id);
	}

	/**
	 * v0.17.5 (user), remapped in the v0.17.7 revamp: on Valkyrie, Shift would get him off, so plain G is the Ball Breaker hold there
	 * (plain Z is the Golden Spin anyway). Spin Touch waits until he is down. Client-safe (the HUD shows the swap).
	 */
	public static String moveFor(Player player, AbilitySlot slot, boolean shift) {
		if (!shift && slot == AbilitySlot.SLOT_2 && ridingValkyrie(player)) {
			return BALL_BREAKER;
		}
		return moveFor(slot, shift);
	}

	/** v0.17.5: in Valkyrie's saddle (his own horse, by the id the Spin state keeps). Client-safe. */
	public static boolean ridingValkyrie(Player player) {
		com.projecthero.mod.spin.data.SpinState s = Spin.peek(player);
		return s != null && s.valkyrie != null && !s.valkyrie.isEmpty() && player.getVehicle() != null
				&& s.valkyrie.equals(player.getVehicle().getUUID().toString());
	}

	/** The move a key sends. */
	public static String moveFor(AbilitySlot slot, boolean shift) {
		return switch (slot) {
			case SLOT_1 -> shift ? WRECKING_BALL : STEEL_BALL;
			case SLOT_2 -> shift ? SPIN_QUAKE : SPIN_TOUCH;
			case SLOT_3 -> shift ? VALKYRIE : SPIN_STEP;
			case SLOT_4 -> shift ? BALL_BREAKER : GOLDEN_SPIN;
			case SLOT_5 -> shift ? SPIN_HEAL : SPIN_SCAN;
			case SLOT_6 -> shift ? FACE_SPIN : SPIN_SHIELD;
			default -> null;
		};
	}

	/** The HUD's ids per slot: plain, then Shift. */
	public static String[] idsOf(AbilitySlot slot) {
		String a = moveFor(slot, false);
		return a == null ? new String[0] : new String[] { a, moveFor(slot, true) };
	}

	/** How many balls in hand a move needs (it is greyed out with fewer). */
	public static int ballsNeeded(String id) {
		return switch (id) {
			case SPIN_STEP, VALKYRIE -> 0; // the leg and horse moves; everything else keeps its main-hand ball rule

			default -> 1;
		};
	}

	/** Spin a move costs (the HUD greys a move he can't pay for). */
	public static float cost(String id) {
		return switch (id) {
			case STEEL_BALL -> SpinConfig.BALL_COST;
			case WRECKING_BALL -> SpinConfig.WRECK_COST;
			case SPIN_TOUCH -> SpinConfig.TOUCH_COST;
			case SPIN_QUAKE -> SpinConfig.QUAKE_COST;
			case GOLDEN_SPIN -> SpinConfig.GOLDEN_COST;
			case BALL_BREAKER -> SpinConfig.BREAKER_COST;
			case SPIN_STEP -> SpinConfig.STEP_COST;
			case SPIN_SCAN -> SpinConfig.SCAN_COST;
			case SPIN_HEAL -> SpinConfig.HEAL_COST;
			case SPIN_SHIELD -> SpinConfig.SHIELD_COST;
			case FACE_SPIN -> SpinConfig.FACE_COST;
			default -> 0f;
		};
	}

	/**
	 * Usable right now as far as the balls go (the HUD's grey-out): one of his balls in the main hand for a one-ball move. R also throws
	 * the off-hand ball when the main hand has none (user, 2026-11-12). Client-safe.
	 */
	public static boolean ballsAllow(Player player, String id) {
		if (ballsNeeded(id) == 0) {
			return true;
		}
		return Spin.readyBall(player) >= 0
				|| (STEEL_BALL.equals(id) && Spin.hasPower(player)
						&& SpinBalls.inHand(player, net.minecraft.world.InteractionHand.OFF_HAND) >= 0);
	}

	/** Ticks left on {@code id}'s cooldown. Client-safe. */
	public static int cooldownRemaining(Player player, String id) {
		if (VALKYRIE.equals(id)) {
			return Math.max(Spin.valkyrieCooldown(player), Spin.cooldownRemaining(player, id));
		}
		return Spin.cooldownRemaining(player, id);
	}

	public static int maxCooldown(Player player, String id) {
		return switch (id) {
			case STEEL_BALL -> SpinConfig.BALL_COOLDOWN;
			case WRECKING_BALL -> SpinConfig.WRECK_COOLDOWN;
			case SPIN_TOUCH -> SpinConfig.TOUCH_COOLDOWN;
			case SPIN_QUAKE -> SpinConfig.QUAKE_COOLDOWN;
			case GOLDEN_SPIN -> SpinConfig.GOLDEN_COOLDOWN;
			case BALL_BREAKER -> SpinConfig.BREAKER_COOLDOWN;
			case SPIN_STEP -> SpinConfig.STEP_COOLDOWN;
			case VALKYRIE -> Spin.valkyrieCooldown(player) > 0 ? SpinConfig.VALKYRIE_DEAD_COOLDOWN
					: Spin.cooldownRemaining(player, id) > SpinConfig.VALKYRIE_WHISTLE_COOLDOWN ? SpinConfig.VALKYRIE_DISMISS_COOLDOWN
					: SpinConfig.VALKYRIE_WHISTLE_COOLDOWN;
			case SPIN_SCAN -> SpinConfig.SCAN_COOLDOWN;
			case SPIN_HEAL -> SpinConfig.HEAL_COOLDOWN;
			case SPIN_SHIELD -> SpinConfig.SHIELD_COOLDOWN;
			case FACE_SPIN -> SpinConfig.FACE_COOLDOWN;
			default -> 1;
		};
	}
}
