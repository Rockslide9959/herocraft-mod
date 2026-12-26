package com.projecthero.mod.sentry;

import com.projecthero.mod.sentry.data.SentryState;
import com.projecthero.mod.sentry.item.SentrySuitItem;

import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.11 (user: "Make it so that pressing H equips his suit please ... energy around him should glow as glowing particles appear around
 * him and fly on him building the suit on the player piece by piece"): the suit he makes out of his own light. A tap of H ({@link #toggle})
 * builds it or lets it go; it is a look and a flag in {@link SentryState#suitOn}, never an item: it uses no armour slot, armour goes into the
 * inventory while it is on ({@code TransformArmourLock}), and it survives logging out, other dimensions and dying. It gives what the old wearable Sentry Suit gives (slower Void, faster
 * Sun; {@link Sentry#suitWorn}), never both.
 *
 * <p>Merged with the Void the Void suit appears by itself ({@link SentryState#suitAuto}, the round 3 rule: gone again when he returns, and it
 * gives no bonus); a tap then takes that off or puts it on for good, in red and black. Everything drawn is worked out on each client from
 * {@link SentryState#suitChangedAt} ({@code client.sentry.SentrySuitUp}).
 */
public final class SentrySuit {
	private SentrySuit() {
	}

	/** Ticks since the suit last started to form / come apart, or -1 when nothing is moving. Client-safe. */
	public static float age(Player player, float partial) {
		SentryState s = Sentry.peek(player);
		if (s == null || !s.hasPower || s.suitChangedAt == 0L || s.inTakeover()) {
			return -1f;
		}
		float age = player.level().getGameTime() - s.suitChangedAt + partial;
		// (a client's clock can lag the state by a tick or two)
		return age > -10f && age < (s.suitOn ? SentryConfig.SUIT_UP_TICKS : SentryConfig.SUIT_DOWN_TICKS) ? Math.max(0f, age) : -1f;
	}

	/** Forming right now. Client-safe. */
	public static boolean suitingUp(Player player) {
		SentryState s = Sentry.peek(player);
		return s != null && s.suitOn && age(player, 0f) >= 0f;
	}

	/** The suit of light is on him, whole or partly (forming, coming apart). Client-safe. */
	public static boolean shown(Player player) {
		SentryState s = Sentry.peek(player);
		return s != null && s.hasPower && (s.suitOn || age(player, 0f) >= 0f);
	}

	/** ...put on by hand (H), not just the Void suit that comes with merging. Client-safe. */
	public static boolean own(Player player) {
		SentryState s = Sentry.peek(player);
		return shown(player) && !(s.suitOn && s.suitAuto);
	}

	/** The suit covers his body and arms (either kind). Client-safe. */
	public static boolean top(Player player) {
		return own(player) || SentrySuitItem.topWorn(player);
	}

	/** The suit covers his legs (either kind). Client-safe. */
	public static boolean legs(Player player) {
		return own(player) || SentrySuitItem.trousersWorn(player);
	}

	/** A tap of H: the suit on or off. False if nothing happened (mid-change, the trial, the takeover, A Million Suns, the wearable suit on). */
	public static boolean toggle(ServerPlayer player) {
		SentryState s = Sentry.state(player);
		if (!s.hasPower || !player.isAlive() || player.isSpectator() || s.inTakeover() || s.sunsStart != 0L || s.letOutTrialStart != 0L
				|| age(player, 0f) >= 0f) {
			return false;
		}
		if (!s.suitOn && SentrySuitItem.suitWorn(player)) {
			Sentry.say(player, "message.projecthero.sentry.suit_worn", ChatFormatting.GRAY);
			return false;
		}
		SentryState n = s.copy();
		n.suitOn = !s.suitOn;
		n.suitAuto = false;
		n.suitChangedAt = Math.max(1L, Sentry.now(player));
		Sentry.save(player, n);
		boolean dark = s.voidForm;
		if (n.suitOn) {
			Sentry.sound(player, dark ? SoundEvents.WARDEN_HEARTBEAT : SoundEvents.BEACON_POWER_SELECT, 0.8f, dark ? 0.6f : 1.5f);
		} else {
			Sentry.sound(player, dark ? SoundEvents.SCULK_CATALYST_BLOOM : SoundEvents.AMETHYST_BLOCK_RESONATE, 1.0f, dark ? 0.6f : 1.3f);
			Sentry.sound(player, SoundEvents.BEACON_DEACTIVATE, 0.35f, dark ? 0.7f : 1.9f);
		}
		return true;
	}

	/** The sounds of the pieces locking on (one short note each, rising), and the last flash. Server, every tick. */
	static void tick(ServerPlayer player) {
		SentryState s = Sentry.state(player);
		if (!s.suitOn || s.suitChangedAt == 0L) {
			return;
		}
		int age = (int) (Sentry.now(player) - s.suitChangedAt);
		if (age <= 0 || age >= SentryConfig.SUIT_UP_TICKS) {
			return;
		}
		boolean dark = s.voidForm;
		if (age == 12) {
			Sentry.sound(player, dark ? SoundEvents.SCULK_CATALYST_BLOOM : SoundEvents.BEACON_AMBIENT, 1.0f, dark ? 0.5f : 1.7f);
		}
		int[] at = SentryConfig.SUIT_PIECE_TICKS;
		for (int i = 0; i < at.length; i++) {
			if (age == at[i]) {
				Sentry.sound(player, dark ? SoundEvents.SCULK_BLOCK_CHARGE : SoundEvents.AMETHYST_BLOCK_CHIME, 0.9f, (dark ? 0.5f : 0.8f) + 0.14f * i);
			}
		}
		if (age == SentryConfig.SUIT_FLASH_TICK) {
			Sentry.sound(player, dark ? SoundEvents.WARDEN_SONIC_BOOM : SoundEvents.BEACON_ACTIVATE, dark ? 0.35f : 0.9f, dark ? 0.8f : 1.8f);
			Sentry.sound(player, SoundEvents.FIREWORK_ROCKET_BLAST_FAR, 0.5f, dark ? 0.6f : 1.6f);
		}
	}
}
