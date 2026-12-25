package com.projecthero.mod.client.moonknight;

import com.projecthero.mod.moonknight.MoonKnight;
import com.projecthero.mod.moonknight.MoonKnightAlter;
import com.projecthero.mod.moonknight.MoonKnightAnim;
import com.projecthero.mod.moonknight.MoonKnightConfig;
import com.projecthero.mod.moonknight.MoonKnightTransform;
import com.projecthero.mod.moonknight.data.MoonKnightAction;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

/**
 * v0.13.20: how much of Moon Knight's suit is visible right now, for the pixel-by-pixel materialise. Read off the
 * synced transformation clock ({@link MoonKnightState#transformStart}) and flags, so every viewer sees the same
 * pixels appear: 0 -> 1 over the H transformation, 1 -> 0 over the dissolve when H takes it off, 1 otherwise.
 * v0.13.21: both take exactly 1.5 s ({@code TRANSFORM_TICKS} / {@code UNTRANSFORM_TICKS} = 30), and an alter change
 * rematerialises the new alter's suit over the old one the same way ({@link #swapProgress}).
 */
public final class MoonKnightReveal {
	private MoonKnightReveal() {
	}

	/**
	 * v0.18.11: where the suit-up stands, 0..60 ({@link MoonKnightTransform#scene}): the H suit-up, the same running back as it comes off,
	 * or a short one while another alter's suit forms over this one. 60 with the suit simply on.
	 */
	public static float scene(Player player, float partialTick) {
		MoonKnightAction a = MoonKnightAnim.action(player);
		if (a.has(MoonKnightAction.FLAG_TRANSFORMING) || a.has(MoonKnightAction.FLAG_UNTRANSFORMING)) {
			return MoonKnightTransform.scene(a, player.level().getGameTime(), partialTick);
		}
		return swapProgress(player, partialTick) * MoonKnightConfig.TRANSFORM_TICKS;
	}

	/** Is any of that going on? */
	public static boolean forming(Player player) {
		MoonKnightAction a = MoonKnightAnim.action(player);
		return a.has(MoonKnightAction.FLAG_TRANSFORMING) || a.has(MoonKnightAction.FLAG_UNTRANSFORMING) || swapFrom(player) != null;
	}

	/** Coming off. */
	public static boolean leaving(Player player) {
		return MoonKnightAnim.flag(player, MoonKnightAction.FLAG_UNTRANSFORMING);
	}

	/** Whose suit is forming (or on). */
	public static MoonKnightAlter wearing(Player player) {
		return MoonKnight.alter(player);
	}

	/** Has the wrapping not yet covered his head? Until then his own skin's outer layers show. */
	public static boolean skinShows(Player player) {
		return forming(player) && swapFrom(player) == null && !MoonKnightWeave.headCovered(MoonKnight.alter(player), scene(player, 0f));
	}

	/** Is everything below his neck wrapped? His jacket, sleeves and trousers layers would poke through from then on. */
	public static boolean bodyCovered(Player player) {
		return scene(player, 0f) >= MoonKnightWeave.done(MoonKnight.alter(player), MoonKnightWeave.BODY) - 0.5f;
	}

	/** The suit's texture as far as it has formed. */
	public static ResourceLocation texture(Player player, ResourceLocation whole, float partialTick) {
		return forming(player) ? MoonKnightSuitForm.texture(swapFrom(player), MoonKnight.alter(player), scene(player, partialTick)) : whole;
	}

	/**
	 * The alter whose suit is being replaced right now, or null if no swap is running (none started, it finished,
	 * or it would swap a suit for the same one).
	 */
	public static MoonKnightAlter swapFrom(Player player) {
		MoonKnightAction a = MoonKnightAnim.action(player);
		if (a.swapFrom < 0 || !MoonKnight.isTransformed(player)) {
			return null;
		}
		long age = player.level().getGameTime() - a.swapStart;
		if (age < 0 || age >= MoonKnightConfig.ALTER_SWAP_TICKS) {
			return null;
		}
		MoonKnightAlter from = MoonKnightAlter.byOrdinal(a.swapFrom);
		return from == MoonKnight.alter(player) ? null : from;
	}

	/** 0 -> 1 as the new alter's suit covers the old one (1 when no swap is running). */
	public static float swapProgress(Player player, float partialTick) {
		if (swapFrom(player) == null) {
			return 1.0f;
		}
		MoonKnightAction a = MoonKnightAnim.action(player);
		return clamp((player.level().getGameTime() - a.swapStart + partialTick) / (float) MoonKnightConfig.ALTER_SWAP_TICKS);
	}

	private static float clamp(float v) {
		return Math.max(0.0f, Math.min(1.0f, v));
	}
}
