package com.projecthero.mod.viltrumite;

import com.projecthero.mod.space.viltrum.ViltrumArena;

/**
 * v0.18.7: the one place that touches the planet half's {@code space/viltrum/ViltrumArena}: Thragg is the arena's duel, and his
 * duel's end (won or lost) goes back to it so the arena rebuilds and takes the next challenge.
 */
final class ArenaLink {
	private ArenaLink() {
	}

	static void wire() {
		ViltrumArena.setDuelStarter(ThraggDuel::start);
		ThraggDuel.ended = ViltrumArena::onDuelEnded;
	}
}
