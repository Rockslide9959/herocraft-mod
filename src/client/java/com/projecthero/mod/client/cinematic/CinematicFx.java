package com.projecthero.mod.client.cinematic;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;

import net.minecraft.client.gui.GuiGraphics;

/**
 * v0.18.5: one cutscene's client effects, registered by script id ({@link CinematicClient#register}). Every viewer near the scene
 * runs {@link #world} and {@link #tick}; only the player whose camera it took gets {@link #hud} (over the letterbox) and
 * {@link #sky} is blended into the sky for everyone, fading with distance.
 */
public interface CinematicFx {
	/** Every client tick while it plays ({@code t} whole ticks from the start). */
	default void tick(CinematicClient.Playing s, int t) {
	}

	/** In the world, after the translucent pass. */
	default void world(WorldRenderContext ctx, CinematicClient.Playing s, float t) {
	}

	/** v0.18.11: solid things of the scene (its own figures, a machine), with the entities and before the translucent pass. */
	default void solid(WorldRenderContext ctx, CinematicClient.Playing s, float t) {
	}

	/** v0.18.11: the scene's own camera: {eye x, y, z, look at x, y, z, field of view}, world coordinates; null = the script's keyframes. */
	default double[] view(CinematicClient.Playing s, float t) {
		return null;
	}

	/** v0.18.11: how far {@link #view} is tipped to the side, radians. */
	default float roll(CinematicClient.Playing s, float t) {
		return 0f;
	}

	/** v0.18.11: is {@code e} not drawn while this plays (the owner themself, when the scene is seen through their eyes)? */
	default boolean hides(CinematicClient.Playing s, net.minecraft.world.entity.Entity e, float t) {
		return false;
	}

	/** v0.18.11: how much daylight the scene takes away, 0..1. */
	default float dim(CinematicClient.Playing s, float t) {
		return 0f;
	}

	/** v0.18.11: the pose of the player whose scene this is, after everything else has posed them. */
	default void pose(net.minecraft.client.model.PlayerModel<?> m, CinematicClient.Playing s, float t) {
	}

	/** The owner's screen, over the letterbox bars (titles, flashes). */
	default void hud(GuiGraphics g, CinematicClient.Playing s, float t) {
	}

	/** The sky's colour {r, g, b, strength 0..1} at {@code t}, or null for none. */
	default float[] sky(CinematicClient.Playing s, float t) {
		return null;
	}

	/** v0.18.11: is the picture out in space now, where no weather, clouds or sunset may show? */
	default boolean vacuum(CinematicClient.Playing s, float t) {
		return false;
	}

	/** True while the owner should crouch. */
	default boolean crouch(CinematicClient.Playing s, float t) {
		return false;
	}

	/** The owner's head pitch at {@code t} (degrees, negative = looking up), or NaN to leave it level. */
	default float headPitch(CinematicClient.Playing s, float t) {
		return 0f;
	}

	/** It ended (or was stopped). */
	default void end(CinematicClient.Playing s) {
	}
}
