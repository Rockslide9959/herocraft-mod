package com.projecthero.mod.mutant;

import net.minecraft.server.level.ServerPlayer;

/**
 * v0.18.2 the Mutants' entry point, called once from {@code ProjectHeroMod.onInitialize}; the tick runs for every player from
 * {@code AbilityRouter.serverTick}. Each Mutant registers itself in {@link Mutants} from its own initializer.
 */
public final class MutantMod {
	private MutantMod() {
	}

	public static void initialize() {
		MutantAwakening.initialize();
	}

	public static void tick(ServerPlayer player) {
		MutantAwakening.tick(player);
	}
}
