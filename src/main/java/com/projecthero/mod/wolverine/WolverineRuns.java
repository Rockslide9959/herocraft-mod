package com.projecthero.mod.wolverine;

import com.projecthero.mod.wolverine.data.WolverineState;

import net.minecraft.server.level.ServerPlayer;

/** v0.18.2: the two state changes the Adamantium Chamber makes (everything else about a run lives in its own package). */
public final class WolverineRuns {
	private WolverineRuns() {
	}

	/** Save how far a run is (or that it is over) and the Healing Factor it leaves him. */
	public static void set(ServerPlayer player, WolverineState.ChamberRun run, float pool) {
		WolverineState c = Wolverine.state(player).copy();
		c.revamp = c.revamp.run(run);
		c.healPool = Math.max(0.0f, pool);
		c.lastHurtAt = player.level().getGameTime();
		Wolverine.save(player, c);
	}

	/** He lasted: adamantium, and nothing left in the bar. */
	public static void bond(ServerPlayer player) {
		set(player, WolverineState.ChamberRun.NONE, 0.0f);
		Wolverine.revamp(player, r -> r.metal(player.level().getGameTime()));
		Wolverine.setTier(player, true);
	}
}
