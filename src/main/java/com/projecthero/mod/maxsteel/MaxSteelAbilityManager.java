package com.projecthero.mod.maxsteel;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.hero.data.ExperimentalState;
import com.projecthero.mod.maxsteel.data.MaxSteelState;

import net.minecraft.server.level.ServerPlayer;

/**
 * Bridges the six universal ability slots to Max Steel's kit, and runs the power's per-player server
 * tick.
 *
 * <p>{@link com.projecthero.mod.hero.AbilityRouter} hands Max Steel the slots when {@link #hasContext}
 * is true -- the player has the power and has not deliberately selected an experimental mutation.
 * Sits after Thor, Iron Man and Spider-Man in the router priority.
 *
 * <p>Slot mapping (the mod's existing Ability 1-6 keys, in spec order). v0.14.2: H transforms and powers down
 * ({@link MaxSteelTransform#toggle}). v0.14.4: a mode key (G / X / Z / V) while unsuited suits up straight into that
 * mode; R and C (attacks, not modes) still only hint at H while unsuited.
 * <pre>
 *   R (slot 1)  Turbo Blast                 G (slot 2)  Turbo Strength
 *   X (slot 3)  Turbo Speed                 Z (slot 4)  Turbo Flight
 *   V (slot 5)  Turbo Stealth               C (slot 6)  Turbo Cannon
 * </pre>
 */
public final class MaxSteelAbilityManager {
	/** Ability-1 press game-time per player (hold-to-transform / charged-blast gesture). */
	private static final java.util.Map<java.util.UUID, Long> ABILITY1_PRESSED = new java.util.concurrent.ConcurrentHashMap<>();
	/** Ability-6 press game-time per player (Turbo Cannon charge). */
	private static final java.util.Map<java.util.UUID, Long> ABILITY6_PRESSED = new java.util.concurrent.ConcurrentHashMap<>();

	private MaxSteelAbilityManager() {
	}

	public static void clearSessionState() {
		ABILITY1_PRESSED.clear();
		ABILITY6_PRESSED.clear();
		V_PRESSED.clear();
		MaxSteelKit.clearSessionState();
		MaxSteelStealth.clearSessionState();
	}

	/** Per-player scratch cleanup -- called from {@link MaxSteel#clearTransient} on death/logout/etc. */
	public static void onCleanup(java.util.UUID playerId) {
		ABILITY1_PRESSED.remove(playerId);
		ABILITY6_PRESSED.remove(playerId);
		V_PRESSED.remove(playerId);
		MaxSteelKit.onCleanup(playerId);
	}

	public static boolean hasContext(ServerPlayer player) {
		if (!MaxSteel.hasPower(player)) {
			return false;
		}
		ExperimentalState st = player.getAttachedOrElse(ModAttachments.EXPERIMENTAL_STATE, null);
		return st == null || st.activePower.isEmpty();
	}

	public static void handle(ServerPlayer player, AbilitySlot slot, boolean pressed) {
		switch (slot) {
			case SLOT_1 -> handleAbilityOne(player, pressed);
			case SLOT_5 -> handleV(player, pressed);
			case SLOT_2, SLOT_3, SLOT_4, SLOT_6 -> {
				MaxSteelState s = MaxSteel.state(player);
				if (!s.transformed && !MaxSteelTransform.isAnimating(s)) {
					if (pressed) {
						pressHHint(player); // v0.17.7 revamp: the wheel (hold V) or H suits up
					}
					return;
				}
				if (s.transformDir != MaxSteelState.DIR_IDLE) {
					return;
				}
				MaxSteelKit.handle(player, slot, pressed);
			}
			case SLOT_7, SLOT_8 -> {
			} // H / N are mutation-only (v0.13.22); never routed here
		}
	}

	// ---------------- V: tap = the mode's utility, hold = the Turbo Mode wheel (client) ----------------

	/** V press game-time per player; the release fires the utility unless the client opened the wheel meanwhile. */
	private static final java.util.Map<java.util.UUID, Long> V_PRESSED = new java.util.concurrent.ConcurrentHashMap<>();

	private static void handleV(ServerPlayer player, boolean pressed) {
		if (pressed) {
			V_PRESSED.put(player.getUUID(), player.level().getGameTime());
			return;
		}
		if (V_PRESSED.remove(player.getUUID()) == null) {
			return;
		}
		MaxSteelState s = MaxSteel.state(player);
		if (!s.transformed || s.transformDir != MaxSteelState.DIR_IDLE) {
			if (!s.transformed && !MaxSteelTransform.isAnimating(s)) {
				pressHHint(player);
			}
			return;
		}
		MaxSteelKit.utility(player);
	}

	/** The client held V long enough to open the Turbo Mode wheel: the pending V press must not become a tap. */
	public static void modeWheelOpened(ServerPlayer player) {
		V_PRESSED.remove(player.getUUID());
	}

	/** v0.14.2: an ability key pressed while unsuited -- only H transforms now. */
	private static void pressHHint(ServerPlayer player) {
		player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.projecthero.max_steel.press_h")
				.withStyle(net.minecraft.ChatFormatting.AQUA), true);
	}

	// ---------------- Ability 1 (R): Turbo Blast (tap / hold to charge) ----------------

	private static void handleAbilityOne(ServerPlayer player, boolean pressed) {
		long now = player.level().getGameTime();
		MaxSteelState s = MaxSteel.state(player);
		if (pressed) {
			if (!s.transformed && !MaxSteelTransform.isAnimating(s)) {
				pressHHint(player);
				return;
			}
			if (s.transformDir != MaxSteelState.DIR_IDLE) {
				return;
			}
			ABILITY1_PRESSED.put(player.getUUID(), now);
			// the orb only starts forming in the hand for a shot that can actually go off
			if (MaxSteel.abilityReady(player, MaxSteelBlast.ABILITY) && MaxSteelEnergy.get(player) >= MaxSteelConfig.BLAST_COST) {
				MaxSteelVisuals.blastCharge(player, now);
			}
			return;
		}
		Long since = ABILITY1_PRESSED.remove(player.getUUID());
		MaxSteelVisuals.blastCharge(player, 0L);
		if (since == null || !s.transformed || s.transformDir != MaxSteelState.DIR_IDLE) {
			return;
		}
		long held = now - since;
		if (held < MaxSteelConfig.BLAST_TAP_TICKS) {
			MaxSteelBlast.tap(player);
		} else {
			float frac = Math.min(1f, (float) held / MaxSteelConfig.BLAST_MAX_CHARGE_TICKS);
			MaxSteelBlast.charged(player, frac);
		}
	}

	/** v0.14.2: the charge-stage cues while R is held -- a rising chime at each third, a surge at full. */
	private static void tickBlastCharge(ServerPlayer player) {
		Long since = ABILITY1_PRESSED.get(player.getUUID());
		if (since == null || MaxSteelVisuals.get(player).blastChargeStart() == 0L) {
			return;
		}
		long held = player.level().getGameTime() - since;
		for (int i = 0; i < MaxSteelConfig.BLAST_STAGES.length; i++) {
			if (held == Math.round(MaxSteelConfig.BLAST_STAGES[i] * MaxSteelConfig.BLAST_MAX_CHARGE_TICKS)) {
				boolean full = i == MaxSteelConfig.BLAST_STAGES.length - 1;
				com.projecthero.mod.hero.power.AbilityHelpers.sound(player, full
						? net.minecraft.sounds.SoundEvents.BEACON_ACTIVATE : net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME,
						full ? 0.6f : 0.9f, full ? 2.0f : 1.2f + 0.3f * i);
				net.minecraft.world.phys.Vec3 hand = com.projecthero.mod.hero.power.AbilityHelpers.handPosition(player);
				for (ServerPlayer viewer : player.serverLevel().players()) {
					if (viewer != player && viewer.distanceToSqr(player) < 64 * 64) { // not in the pilot's own face
						player.serverLevel().sendParticles(viewer, net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK,
								false, hand.x, hand.y, hand.z, 6 + 6 * i, 0.15, 0.15, 0.15, 0.08);
					}
				}
			}
		}
	}

	// ---------------- per-player server tick ----------------

	public static void serverTick(ServerPlayer player) {
		if (!MaxSteel.hasPower(player)) {
			return;
		}
		MaxSteelTransform.tick(player);
		MaxSteelState s = MaxSteel.state(player);
		if (!s.transformed) {
			ABILITY6_PRESSED.remove(player.getUUID());
			ABILITY1_PRESSED.remove(player.getUUID());
			// v0.14.4: Max generates T.U.R.B.O. Energy himself, suit or no suit -- it refills in Normal form too
			MaxSteelEnergy.tickRegen(player, false, false);
			return;
		}
		MaxSteelSuitArmor.reequipMissing(player);
		MaxSteelSuitArmor.deleteLoose(player);
		MaxSteelModeRuntime.tick(player);
		MaxSteelStealth.tick(player);
		MaxSteelCannon.tick(player);
		MaxSteelKit.tick(player);
		tickBlastCharge(player);
		boolean modeDraining = s.modeEnum().isSpecialised();
		MaxSteelEnergy.tickRegen(player, modeDraining, MaxSteelCannon.isCharging(player));
		if (player.tickCount % 40 == 0) {
			MaxSteelAttributes.reconcile(player);
		}
		MaxSteelSpeed.tickFx(player);
		MaxSteelPassives.tick(player);
		MaxSteelSense.tick(player);
	}

	/** The ability on {@code slot} in Base Mode (R = Turbo Blast). The HUD reads the live mode through {@link MaxSteelKit#moves}. */
	public static String abilityIdOf(AbilitySlot slot) {
		int i = MaxSteelKit.moveIndex(slot);
		return i < 0 ? MaxSteelBlast.ABILITY : MaxSteelKit.moves(MaxSteelMode.BASE)[i];
	}
}
