package com.projecthero.mod.abyssalrig;

import com.projecthero.mod.abyssalrig.block.RigBlocks;
import com.projecthero.mod.abyssalrig.item.RigItems;
import com.projecthero.mod.abyssalrig.worldgen.RigWorldgen;

/**
 * v0.18.7: the <b>Abyssal Research Rig</b>, an underwater Tier 4 (Epic) dungeon on the deep-ocean floor. A collapsed
 * villain sea-lab: a fallen oil-rig leg leads down to a pressurised complex -- the airlock deck (a moon pool, the first
 * pressure door), the specimen tanks hall (some tanks broken, a loose panel to the secret lab), the imploding glass
 * tube, the labs over the flooded lower labs (electrified water), and the reactor room, where <b>Doctor Benthos</b> in
 * his dive-mech guards two sealed Specimen Vaults. See {@code docs/ABYSSAL_RIG_REFERENCE.md}.
 *
 * <p>No alarm (the rig never used the old alarm framework). No static per-world state: every puzzle, trap and vault is
 * block state; the boss keeps his own fields; nothing for {@code ServerStateReset}.
 */
public final class AbyssalRigMod {
	public static final String STRUCTURE = "abyssal_rig";

	private AbyssalRigMod() {
	}

	public static void initialize() {
		RigBlocks.initialize();
		RigItems.initialize();
		RigEntityTypes.initialize();
		RigWorldgen.initialize();
	}
}
