package com.projecthero.mod.mutant;

import com.projecthero.mod.wolverine.Wolverine;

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
		XGene.initialize();
		Mutants.register(new Mutants.Mutant(Wolverine.KEY, Wolverine::hasPower, p -> Wolverine.grant(p, false),
				(level, p) -> Wolverine.setClaws(p, true, true), 0xE8B23A)); // bone claws tear out of his fists
	}

	public static void tick(ServerPlayer player) {
		MutantAwakening.tick(player);
		XGene.tickSick(player);
	}
}
