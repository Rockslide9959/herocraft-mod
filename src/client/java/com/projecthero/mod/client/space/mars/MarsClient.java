package com.projecthero.mod.client.space.mars;

import com.projecthero.mod.client.space.mars.city.MarsCitiesClient;
import com.projecthero.mod.client.space.mars.fighters.MarsFightersClient;
import com.projecthero.mod.client.space.mars.rover.MarsRoverClient;
import com.projecthero.mod.client.space.mars.surface.MarsSurfaceClient;
import com.projecthero.mod.client.space.mars.trials.MarsTrialsClient;
import com.projecthero.mod.client.space.mars.worm.MarsWormClient;

/** v0.18.2: the client side of Mars and the Trials of Ares. Calls each part's entry point; the parts edit only their own. */
public final class MarsClient {
	private MarsClient() {
	}

	public static void initialize() {
		MarsSurfaceClient.initialize();
		MarsCitiesClient.initialize();
		MarsRoverClient.initialize();
		MarsWormClient.initialize();
		MarsFightersClient.initialize();
		MarsTrialsClient.initialize();
	}
}
