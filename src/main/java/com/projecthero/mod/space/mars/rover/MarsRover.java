package com.projecthero.mod.space.mars.rover;

/** v0.18.2 Mars: the Mars Rover. Owned by the mars-worm-rover session; called once from {@code MarsMod}. */
public final class MarsRover {
	private MarsRover() {
	}

	public static void initialize() {
		Rovers.initialize();
	}

	/** Called by {@code ServerStateReset} when the server stops: clear anything holding worlds, entities or block states. */
	public static void clearSessionState() {
		Rovers.clearSessionState();
	}
}
