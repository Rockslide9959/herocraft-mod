package com.projecthero.mod.incursion;

import com.projecthero.mod.doctordoom.DoomClockEvent;
import com.projecthero.mod.galactus.GalactusEvent;
import com.projecthero.mod.viltrumite.ViltrumState;

import net.minecraft.server.MinecraftServer;

/**
 * v0.18.11: only one world-ending event at a time. The Incursion can't be started while another one runs, and while it runs the
 * Doomsday Clock waits (what it had scheduled stays scheduled) and neither Galactus nor the Viltrumites come.
 */
public final class WorldEnding {
	private WorldEnding() {
	}

	/** The lang key of the other one that is running, or null. */
	public static String other(MinecraftServer server) {
		if (com.projecthero.mod.incursion.battleworld.ClosedWorld.closed(server)) {
			return "message.projecthero.incursion.running";
		}
		if (DoomClockEvent.active(server) != null) {
			return "message.projecthero.incursion.busy.doom";
		}
		if (!GalactusEvent.all(server).isEmpty()) {
			return "message.projecthero.incursion.busy.galactus";
		}
		if (ViltrumState.get(server).stage.running()) {
			return "message.projecthero.incursion.busy.viltrum";
		}
		return null;
	}

	/** The Incursion holds the stage: the others wait. */
	public static boolean incursion(MinecraftServer server) {
		return IncursionState.get(server).running() || com.projecthero.mod.incursion.battleworld.ClosedWorld.closed(server);
	}
}
