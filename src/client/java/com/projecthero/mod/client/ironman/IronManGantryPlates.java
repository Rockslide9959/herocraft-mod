package com.projecthero.mod.client.ironman;

import net.minecraft.world.entity.player.Player;

/** v0.18.11: the Stark Gantry's suit-up and removal in plates ({@link IronManPlates}). */
public final class IronManGantryPlates {
	private IronManGantryPlates() {
	}

	/** The helmet round the wearer's eyes, or null when no gantry is at work on it. */
	static IronManFilmVisor.Helmet helmet(net.minecraft.client.player.LocalPlayer player, float partialTick) {
		return null;
	}

	static IronManPlates.Choreo of(Player player, float partialTick) {
		return null;
	}
}
