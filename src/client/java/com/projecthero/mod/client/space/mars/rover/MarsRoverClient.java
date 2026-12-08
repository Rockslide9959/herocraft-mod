package com.projecthero.mod.client.space.mars.rover;

/** v0.18.2 Mars: the client side of {@code space/mars/rover}; called once from {@code MarsClient}. */
public final class MarsRoverClient {
	private MarsRoverClient() {
	}

	public static void initialize() {
		RoverClient.initialize();
	}
}
