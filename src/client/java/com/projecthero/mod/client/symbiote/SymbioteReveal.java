package com.projecthero.mod.client.symbiote;

import com.projecthero.mod.client.symbiote.suitup.SymbioteSuitUpView;

import net.minecraft.world.entity.player.Player;

/** Is a Symbiote suit (Normal host, Black Suit, Agent Venom) coming on or going off? The change itself: {@link SymbioteSuitUpView}. */
public final class SymbioteReveal {
	private SymbioteReveal() {
	}

	public static boolean isRevealing(Player player) {
		return SymbioteSuitUpView.running(player);
	}
}
