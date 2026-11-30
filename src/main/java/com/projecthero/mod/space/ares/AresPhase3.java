package com.projecthero.mod.space.ares;

import com.projecthero.mod.space.gear.SpaceGear;
import com.projecthero.mod.space.mob.SpaceMobs;

/**
 * v0.17.7 space travel, phase 3 entry point (called once from {@code SpaceMod.initialize}): the Ares Colossus's config, the
 * Star Alloy gear and the other new items, the four space mobs and the Colossus, its storm and its arena hook.
 */
public final class AresPhase3 {
	private AresPhase3() {
	}

	public static void initialize() {
		AresConfig.load(); // before the Colossus's attributes are built
		SpaceGear.initialize();
		SpaceMobs.initialize();
		AresStorm.initialize();
		AresArena.initialize();
	}

	/** Static state to drop when the server stops ({@code ServerStateReset}). */
	public static void clearSessionState() {
		AresStorm.clearSessionState();
	}
}
