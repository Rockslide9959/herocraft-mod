package com.projecthero.mod.kree;

import com.projecthero.mod.kree.block.KreeBlocks;
import com.projecthero.mod.kree.item.KreeItems;
import com.projecthero.mod.kree.worldgen.KreeWorldgen;

/**
 * v0.18.7: the <b>Kree Warship</b>, a Tier 4 dungeon on the End's outer islands -- a huge crashed Kree warship half buried
 * in end stone, its stern torn open. Hangar (two shield generators drop the armoury's energy door), armoury (a gravity
 * shaft holds the Power Cell for the engine door's console), a floating gravity corridor, the engine core (venting reactor
 * vents, three generators round the reactor for the bridge door), the brig below (a loose panel hides a secret room), and
 * the bridge, where <b>Commander Kal-Vorr</b> waits; his death opens the strongboxes in the nose (Tier 4 Hero Vaults) and
 * he drops the Starforce Warhammer. Plasma turrets on every deck. No alarm framework. See
 * {@code docs/KREE_WARSHIP_REFERENCE.md}.
 *
 * <p>No static per-world state: a cleared ship is just its blocks (dropped shields, opened vaults).
 */
public final class KreeWarshipMod {
	/** The ship's colour (text, the Guidebook): Kree green-gold. */
	public static final int COLOUR = 0x9CE65A;

	private KreeWarshipMod() {
	}

	public static void initialize() {
		KreeBlocks.initialize();
		KreeItems.initialize();
		KreeEntityTypes.initialize();
		KreeWorldgen.initialize();
	}
}
