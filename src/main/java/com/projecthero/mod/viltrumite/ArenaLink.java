package com.projecthero.mod.viltrumite;

/**
 * v0.18.7: the one place that touches the planet half's {@code space/viltrum/ViltrumArena} (its duel-starter hook and
 * {@code onDuelEnded}). Kept apart so the rest of this package never depends on that class directly.
 */
final class ArenaLink {
	private ArenaLink() {
	}

	static void wire() {
		// wired once ViltrumArena is on master (see ThraggDuel)
	}
}
