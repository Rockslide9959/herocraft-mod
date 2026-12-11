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

	/** The owner's screen, over the letterbox bars (titles, flashes). */
	default void hud(GuiGraphics g, CinematicClient.Playing s, float t) {
	}

	/** The sky's colour {r, g, b, strength 0..1} at {@code t}, or null for none. */
	default float[] sky(CinematicClient.Playing s, float t) {
		return null;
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
