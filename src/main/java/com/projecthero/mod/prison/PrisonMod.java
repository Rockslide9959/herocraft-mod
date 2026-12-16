package com.projecthero.mod.prison;

import com.projecthero.mod.prison.worldgen.PrisonWorldgen;

/**
 * v0.18.7: the <b>Supervillain Prison</b> (Ironhold Maximum Security, after the breakout) -- a rare Tier 3 overworld
 * dungeon on its own island or a cliff terrace. Keycards from the Guard Captain and the Warden open the locked wings,
 * three breakers restore power to Special Containment, three escaped villains (Ironjaw, Livewire, Mesmera) hold the wings
 * and Subject Zero waits at the bottom; his fall opens the evidence vault (a Tier 3 Hero Vault). See
 * {@code docs/SUPERVILLAIN_PRISON_REFERENCE.md}.
 *
 * <p>No static per-world state: the puzzle lives in block entities, boss links in entity NBT.
 */
public final class PrisonMod {
	private PrisonMod() {
	}

	public static void initialize() {
		PrisonBlocks.initialize();
		PrisonItems.initialize();
		PrisonEntities.initialize();
		PrisonWorldgen.initialize();
	}
}
