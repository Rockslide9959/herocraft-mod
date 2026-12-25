package com.projecthero.mod.moonknight;

import com.projecthero.mod.moonknight.ability.MoonKnightAbilityManager;
import com.projecthero.mod.moonknight.ability.MoonKnightAlters;
import com.projecthero.mod.moonknight.data.MoonKnightAction;
import com.projecthero.mod.moonknight.data.MoonKnightState;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * H: the suit. Pressing it (with the pact) starts a 3 s transformation: the suit goes into the armour slots at once
 * (whatever armour they were wearing is stowed, and handed back exactly as it was when they press H again) but is only
 * <em>seen</em> as it forms. v0.18.11 (user: "start from the back ... bandages need to fold around the players body"): cloth
 * strips come out of his back and fold round him, the suit's outer layer forms over them, cape and hood last. The server
 * keeps nothing but the clock ({@link #scene}); every client draws the same thing from it (client {@code MoonKnightReveal},
 * {@code MoonKnightWrap}). H again plays it backwards in 2 s before the suit is stripped. A hard hit calls the suit on its own
 * ({@link #autoSuit}), and then, or when he is hurt on the way, it goes twice as fast.
 */
public final class MoonKnightTransform {
	private MoonKnightTransform() {
	}

	public static boolean isTransforming(ServerPlayer player) {
		return MoonKnightAnim.flag(player, MoonKnightAction.FLAG_TRANSFORMING);
	}

	/** The suit has only just begun to form: nothing can hurt him yet. */
	public static boolean untouchable(ServerPlayer player) {
		return isTransforming(player) && player.level().getGameTime() - MoonKnight.state(player).transformStart < MoonKnightConfig.TRANSFORM_INVULNERABLE_TICKS;
	}

	/** Where the suit-up stands, 0 .. {@link MoonKnightConfig#TRANSFORM_TICKS}; coming off it runs back to 0. */
	public static float scene(MoonKnightAction a, long now, float partial) {
		return Math.max(0f, Math.min(MoonKnightConfig.TRANSFORM_TICKS, a.sceneFrom + (now - a.sceneStart + partial) * a.sceneRate));
	}

	private static void clock(ServerPlayer player, float from, float rate) {
		MoonKnightAction c = MoonKnightAnim.action(player).copy();
		c.sceneStart = player.level().getGameTime();
		c.sceneFrom = from;
		c.sceneRate = rate;
		MoonKnightAnim.save(player, c);
	}

	/** Hurt while it forms: the rest of it goes twice as fast. */
	private static void hurry(ServerPlayer player) {
		MoonKnightAction a = MoonKnightAnim.action(player);
		if (a.has(MoonKnightAction.FLAG_TRANSFORMING) && a.sceneRate < MoonKnightConfig.TRANSFORM_HURRY) {
			clock(player, scene(a, player.level().getGameTime(), 0f), MoonKnightConfig.TRANSFORM_HURRY);
		}
	}

	/** True while the suit is still on the player but coming or going (it must not be audited away). */
	public static boolean inTransition(ServerPlayer player) {
		MoonKnightAction a = MoonKnightAnim.action(player);
		return a.has(MoonKnightAction.FLAG_TRANSFORMING) || a.has(MoonKnightAction.FLAG_UNTRANSFORMING);
	}

	/** The H key (server side, re-validated). */
	public static void toggle(ServerPlayer player) {
		MoonKnightState s = MoonKnight.state(player);
		if (!s.hasPact) {
			return;
		}
		long now = player.level().getGameTime();
		if (inTransition(player) || now - s.transformStart < MoonKnightConfig.TOGGLE_DEBOUNCE_TICKS) {
			return;
		}
		if (s.transformed) {
			suitDown(player, true);
			return;
		}
		begin(player, 1f);
	}

	/** Start the suit-up (the checks are the caller's). */
	private static void begin(ServerPlayer player, float rate) {
		long now = player.level().getGameTime();
		// the suit goes on now, unseen -- the client shows what has formed of it by the clock
		MoonKnightSuit.suitUp(player);
		MoonKnightState c = MoonKnight.state(player).copy();
		c.transformStart = now;
		MoonKnight.saveState(player, c);
		MoonKnightAnim.setFlag(player, MoonKnightAction.FLAG_TRANSFORMING, true);
		clock(player, 0f, rate);
		MoonKnightAnim.play(player, MoonKnightAnim.TRANSFORM);
		MoonKnightSounds.play(player, -1f, 0f);
	}

	/**
	 * v0.13.21: does a hit this big, leaving him at this much health, call the suit on its own? A single hit of more
	 * than {@link MoonKnightConfig#AUTO_SUIT_HIT} (5 hearts), or being left below {@link MoonKnightConfig#AUTO_SUIT_HEALTH}
	 * (4 hearts). Either one is enough.
	 */
	public static boolean callsTheSuit(float hit, float healthAfter) {
		return hit > MoonKnightConfig.AUTO_SUIT_HIT || healthAfter < MoonKnightConfig.AUTO_SUIT_HEALTH;
	}

	/**
	 * v0.13.21: Khonshu will not let his fist fall -- a pact-holder out of the suit who is hit hard, or left badly
	 * hurt ({@link #callsTheSuit}), starts suiting up on his own (twice as fast: 1.5 s, untouchable throughout).
	 * Not while it is already coming or going, and not within {@link MoonKnightConfig#AUTO_SUIT_GRACE_TICKS} of
	 * taking it off with H. Called after every hit the player survives; returns true if it started the suit-up.
	 */
	public static boolean autoSuit(ServerPlayer player, float hit) {
		hurry(player);
		MoonKnightState s = MoonKnight.state(player);
		if (!s.hasPact || s.transformed || !player.isAlive() || player.isSpectator() || inTransition(player)
				|| !callsTheSuit(hit, player.getHealth())) {
			return false;
		}
		long now = player.level().getGameTime();
		if (now - s.transformStart < MoonKnightConfig.AUTO_SUIT_GRACE_TICKS) {
			return false;
		}
		begin(player, MoonKnightConfig.TRANSFORM_HURRY);
		player.displayClientMessage(Component.translatable("message.projecthero.moon_knight.auto_suit")
				.withStyle(ChatFormatting.WHITE, ChatFormatting.ITALIC), true);
		return true;
	}

	/** Instantly on (tests / commands): skip the wrap. */
	public static void suitUpNow(ServerPlayer player) {
		MoonKnightState s = MoonKnight.state(player);
		if (!s.hasPact || s.transformed) {
			return;
		}
		finish(player);
	}

	/**
	 * Take the suit off. {@code animate} (the H key) plays the suit-up backwards over
	 * {@link MoonKnightConfig#UNTRANSFORM_TICKS} before it is stripped and the stowed armour handed back; otherwise
	 * (death, revoke, commands) it comes off at once.
	 */
	public static void suitDown(ServerPlayer player, boolean animate) {
		MoonKnightState s = MoonKnight.state(player);
		MoonKnightAbilityManager.onUntransform(player);
		if (!s.transformed && !MoonKnightSuit.wearing(player)) {
			MoonKnightAnim.setFlag(player, MoonKnightAction.FLAG_TRANSFORMING, false);
			MoonKnightAnim.setFlag(player, MoonKnightAction.FLAG_UNTRANSFORMING, false);
			return;
		}
		MoonKnightState c = MoonKnight.state(player).copy();
		c.transformed = false;
		c.transformStart = player.level().getGameTime();
		MoonKnight.saveState(player, c);
		MoonKnightAlters.reconcile(player);
		// every combat flag drops with the suit (abilities are off from this moment)
		MoonKnightAction a = MoonKnightAnim.action(player).copy();
		a.flags = animate ? MoonKnightAction.FLAG_UNTRANSFORMING : 0;
		a.lineStart = -1L;
		a.lineTargetId = -1;
		MoonKnightAnim.save(player, a);
		if (!animate) {
			MoonKnightSuit.suitDown(player);
		}
		if (animate) {
			clock(player, MoonKnightConfig.TRANSFORM_TICKS, -MoonKnightConfig.TRANSFORM_TICKS / (float) MoonKnightConfig.UNTRANSFORM_TICKS);
			MoonKnightAnim.play(player, MoonKnightAnim.UNTRANSFORM);
		}
	}

	/** Per tick: advance a transformation in progress (or finish taking the suit off). */
	public static void tick(ServerPlayer player) {
		if (MoonKnightAnim.flag(player, MoonKnightAction.FLAG_UNTRANSFORMING)) {
			if (sounds(player) <= 0f || !MoonKnight.state(player).hasPact) {
				MoonKnightSuit.suitDown(player);
				MoonKnightAnim.setFlag(player, MoonKnightAction.FLAG_UNTRANSFORMING, false);
			}
			return;
		}
		if (!isTransforming(player)) {
			return;
		}
		MoonKnightState s = MoonKnight.state(player);
		if (!s.hasPact) {
			MoonKnightAnim.setFlag(player, MoonKnightAction.FLAG_TRANSFORMING, false);
			return;
		}
		if (sounds(player) >= MoonKnightConfig.TRANSFORM_TICKS) {
			finish(player);
		}
	}

	/** Plays what is heard between the last tick and this one; returns where the clock stands. */
	private static float sounds(ServerPlayer player) {
		MoonKnightAction a = MoonKnightAnim.action(player);
		long now = player.level().getGameTime();
		float at = scene(a, now, 0f);
		MoonKnightSounds.play(player, scene(a, now - 1L, 0f), at);
		return at;
	}

	private static void finish(ServerPlayer player) {
		MoonKnightSuit.suitUp(player);
		MoonKnightState c = MoonKnight.state(player).copy();
		c.transformed = true;
		c.transformStart = player.level().getGameTime();
		MoonKnight.saveState(player, c);
		MoonKnightAnim.setFlag(player, MoonKnightAction.FLAG_TRANSFORMING, false);
		MoonKnightAlters.reconcile(player);
		player.displayClientMessage(Component.empty(), true); // "Khonshu's fist rises" is drawn by his HUD, which is there from now on
	}
}
