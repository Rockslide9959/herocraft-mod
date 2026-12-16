package com.projecthero.mod.leviathan;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.leviathan.block.LeviathanBlocks;
import com.projecthero.mod.leviathan.item.LeviathanItems;
import com.projecthero.mod.leviathan.worldgen.GraveyardWorldgen;

import net.minecraft.resources.ResourceLocation;

/**
 * v0.18.7: <b>Leviathan's Graveyard</b>, an underwater Tier 4 (Epic) dungeon on the deep-ocean floor. A colossal sea
 * monster's skeleton (well over a hundred blocks from jaw to tail) lies half sunk in a trench; a drowned cult lives in
 * it. In through the open jaw: the Maw, the Skull Chamber (an air pocket with the bioluminescent Litany puzzle that opens
 * a secret chamber in the crown of the skull), the Neck (riptide vents), the Rib Halls (flooded nave + two air-pocket
 * cult rooms), the Heart Cavern (the boss, <b>the Bone Leviathan</b>) and the Reliquary (sealed Tier 4 Hero Vaults).
 * See {@code docs/LEVIATHAN_GRAVEYARD_REFERENCE.md}.
 *
 * <p>No static per-world state: cleared graveyards live in {@link LeviathanState}; everything else is on entities and
 * block entities. Nothing for {@code ServerStateReset}.
 */
public final class LeviathanMod {
	public static final ResourceLocation STRUCTURE_ID = ProjectHeroMod.id("leviathan_graveyard");
	/** The graveyard's colour (bioluminescent teal) for chat, the boss bar name and the Guidebook. */
	public static final int COLOUR = 0x3FE0C8;

	private LeviathanMod() {
	}

	public static void initialize() {
		LeviathanBlocks.initialize();
		LeviathanItems.initialize();
		LeviathanEntityTypes.initialize();
		GraveyardWorldgen.initialize();
		LeviathanItems.registerEvents();
	}
}
