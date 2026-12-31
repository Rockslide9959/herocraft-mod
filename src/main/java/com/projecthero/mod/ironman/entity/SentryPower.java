package com.projecthero.mod.ironman.entity;

import java.util.UUID;

import net.minecraft.server.level.ServerPlayer;

/**
 * v0.18.11 (user): a standing suit's charge, and the hold that powers it down. Standing in Stay or Defense it charges as fast as when it is worn,
 * powered down faster. Only shots and flying cost anything.
 */
public final class SentryPower {
	/** Empty to full in Stay or Defense, as when worn, and powered down (1% every 3 seconds). */
	public static final int CHARGE_SECONDS = 360, OFF_CHARGE_SECONDS = 300;
	/** A second in the air, as a share of a full charge. */
	public static final float FLY_COST = 0.001f;
	/** Shift + right-click held this long powers it down, or wakes it. */
	public static final int HOLD_TICKS = 20;
	/** A held right-click comes again every four ticks: gone this long, it was let go (when the client's own word is lost). */
	private static final int LOST = 10;

	private final IronManSentryEntity suit;
	private UUID by;
	private int since, last;
	private boolean done;

	SentryPower(IronManSentryEntity suit) {
		this.suit = suit;
	}

	/** Their Shift + right-click, again and again for as long as they hold it. */
	void press(ServerPlayer p) {
		int now = suit.tickCount;
		if (by == null || !by.equals(p.getUUID()) || now - last > LOST || now < last) {
			by = p.getUUID();
			since = now;
			done = false;
		}
		last = now;
	}

	/** They let go: a short press does what it always did. */
	public void release(ServerPlayer p) {
		if (by != null && by.equals(p.getUUID())) {
			boolean tap = !done;
			by = null;
			if (tap && suit.distanceTo(p) < 8 && suit.holds()) {
				suit.use(p, true);
			}
		}
	}

	/** Every tick. */
	void tick(ServerPlayer owner) {
		if (by == null) {
			return;
		}
		if (owner == null || !by.equals(owner.getUUID()) || !suit.holds()) {
			by = null;
			return;
		}
		int now = suit.tickCount;
		if (now - last > LOST) {
			release(owner);
		} else if (!done && now - since >= HOLD_TICKS && owner.isShiftKeyDown()) {
			done = true;
			suit.switchOff(owner, !suit.off());
		}
	}
}
