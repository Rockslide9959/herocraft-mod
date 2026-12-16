package com.projecthero.mod.ghostgalleon;

import com.projecthero.mod.ghostgalleon.worldgen.GhostGalleonStructure;

/**
 * v0.18.7 the <b>Ghost Galleon Wreck</b>: a rare Tier 3 underwater dungeon (docs/GHOST_GALLEON_DESIGN.md). A sunken war galleon on
 * deep ocean floors with a sloop rammed into its bow: Ghost Pirates and drowned sailors, a flooded brig, a dry air pocket in the
 * hold, collapsing decks and falling cannons, a secret cargo room, the log-page puzzle in front of the treasure room (Tier 3 Hero
 * Vault) and Captain Mordecai Vane, the ghost captain, in his dry stern cabin (drops the last page and the Cursed Doubloon).
 * No static state.
 */
public final class GhostGalleonMod {
	/** The wreck's colour (chat, Guidebook heading). */
	public static final int COLOUR = 0x7FE0C8;

	private GhostGalleonMod() {
	}

	public static void initialize() {
		GalleonBlocks.initialize();
		GalleonItems.initialize();
		GalleonEntityTypes.initialize();
		GhostGalleonStructure.initialize();
	}
}
