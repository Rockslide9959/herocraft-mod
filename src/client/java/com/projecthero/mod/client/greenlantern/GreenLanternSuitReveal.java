package com.projecthero.mod.client.greenlantern;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.greenlantern.GreenLanternLook;
import com.projecthero.mod.greenlantern.GreenLanternSuitClock;
import com.projecthero.mod.greenlantern.data.GreenLanternState;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

/**
 * v0.13.21: what of the Green Lantern suit is on right now, read off the synced suit clock
 * ({@link GreenLanternState#suitAnimStartTick} / {@code suitAnimDir}), so every viewer sees the same thing. Worn but neither suited
 * nor animating (the instant between the server swapping the equipment and the state reaching this client) counts as not on, so
 * the suit never flashes fully on.
 *
 * <p>v0.18.11 (user: the ring glows first, then the suit spreads from it): everything runs on {@link GreenLanternSuitClock} --
 * {@link #clock} is its tick, running backwards for a suit-down -- and the suit is drawn from the wearer's whole
 * {@link GreenLanternLook} (suit, mask, greens). Changing look while suited pours the new one over the old
 * ({@link GreenLanternState#lookBefore}).
 */
public final class GreenLanternSuitReveal {
	/** Set only while the suit screen draws its preview: the local player wears this look, fully on, whatever is on for real. */
	public static GreenLanternLook preview;

	private GreenLanternSuitReveal() {
	}

	private static GreenLanternState state(Player player) {
		return player.getAttachedOrElse(ModAttachments.GREEN_LANTERN_STATE, null);
	}

	/** The suit {@code player} is drawn in (its rig and its bare hands follow it), or null without a state. */
	public static com.projecthero.mod.greenlantern.GreenLanternSuitStyle style(Player player) {
		if (preview != null) {
			return preview.suitStyle();
		}
		GreenLanternState s = state(player);
		return s == null ? null : com.projecthero.mod.greenlantern.GreenLanternSuitStyle.byOrdinal(s.suitStyle);
	}

	/** Is the suit forming, leaving or changing on {@code player}? */
	public static boolean changing(Player player) {
		GreenLanternState s = state(player);
		return preview == null && s != null && s.hasPower && s.suitAnimDir != GreenLanternState.SUIT_IDLE && player.level() != null;
	}

	/** The suit clock's tick (0 = nothing on, {@link GreenLanternSuitClock#LENGTH} = fully on). */
	public static float clock(Player player, float partialTick) {
		GreenLanternState s = state(player);
		if (s == null || !s.hasPower) {
			return GreenLanternSuitClock.LENGTH;
		}
		if (s.suitAnimDir == GreenLanternState.SUIT_IDLE || player.level() == null) {
			return s.suited ? GreenLanternSuitClock.LENGTH : 0f;
		}
		float t = Math.max(0f, Math.min(GreenLanternSuitClock.LENGTH, player.level().getGameTime() - s.suitAnimStartTick + partialTick));
		return s.suitAnimDir == GreenLanternState.SUIT_SUITING_UP ? t : GreenLanternSuitClock.LENGTH - t;
	}

	/** How brightly the ring burns for the suit (0 outside a change, about 1 at its peak). */
	public static float ringGlow(Player player, float partialTick) {
		return changing(player) ? GreenLanternSuitClock.ring(clock(player, partialTick)) : 0f;
	}

	/** The suit texture to draw on {@code player} right now; {@code base} for anyone without the power. */
	public static ResourceLocation texture(Player player, ResourceLocation base, float partialTick) {
		GreenLanternState s = state(player);
		if (preview != null) {
			return GreenLanternSuitTextures.texture(preview);
		}
		if (s == null || !s.hasPower) {
			return base;
		}
		float t = clock(player, partialTick);
		return t >= GreenLanternSuitClock.LENGTH ? GreenLanternSuitTextures.texture(s.look())
				: GreenLanternSuitBuild.suit(player.getUUID(), s.look(), s.lookBefore, t);
	}

	/** The light on the forming mask, or null. */
	static ResourceLocation maskLight(Player player, float partialTick) {
		GreenLanternState s = state(player);
		return s == null ? null : GreenLanternSuitBuild.maskLight(player.getUUID(), s.look(), s.lookBefore, clock(player, partialTick));
	}
}
