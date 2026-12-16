package com.projecthero.mod.hellgate;

import com.projecthero.mod.hellgate.block.HellGateBlocks;
import com.projecthero.mod.hellgate.item.HellGateItems;
import com.projecthero.mod.hellgate.worldgen.HellGateWorldgen;

/**
 * v0.18.7: <b>Mephisto's Hell Gate</b>, a Tier 4 dungeon in the Nether -- a burning fortress of blackstone, basalt and soul fire:
 * the Gate Courtyard (hellfire vents), the Bridge of Ruin (brittle basalt over lava, soul-chain anchors), the Soul-Cage
 * Galleries, the Hall of Contracts (sign and burn the right contracts to open the throne door; a secret room behind the west
 * wall), the Throne Room (<b>Mephisto</b>) and his hoard (three Tier 4 Hero Vaults). Ghost Riders burn him harder and take back
 * their Torn Contract. No alarm framework. See {@code docs/HELL_GATE_REFERENCE.md}.
 *
 * <p>No static per-world state: every boss list is an instance field; the puzzle lives in block states.
 */
public final class HellGateMod {
	private HellGateMod() {
	}

	public static void initialize() {
		HellGateBlocks.initialize();
		HellGateItems.initialize();
		HellGateEntityTypes.initialize();
		HellGateWorldgen.initialize();
	}
}
