package com.projecthero.mod.space.mars.trials;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.server.level.ServerPlayer;

/** v0.18.2 Trials of Ares: the advancements. */
final class TrialsMilestones {
	private TrialsMilestones() {
	}

	static void taken(ServerPlayer p) {
		award(p, "mars/trials_taken");
	}

	static void won(ServerPlayer p, boolean hard) {
		award(p, "mars/trials_won");
		if (hard) {
			award(p, "mars/trials_hard");
		}
	}

	private static void award(ServerPlayer p, String id) {
		AdvancementHolder a = p.server.getAdvancements().get(ProjectHeroMod.id(id));
		if (a != null) {
			p.getAdvancements().award(a, "code_trigger");
		}
	}
}
