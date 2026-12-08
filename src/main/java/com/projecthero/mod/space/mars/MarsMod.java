package com.projecthero.mod.space.mars;

import com.projecthero.mod.space.mars.api.MarsFreedom;
import com.projecthero.mod.space.mars.city.MarsCities;
import com.projecthero.mod.space.mars.fighters.MarsFighters;
import com.projecthero.mod.space.mars.rover.MarsRover;
import com.projecthero.mod.space.mars.surface.MarsSurface;
import com.projecthero.mod.space.mars.trials.MarsTrialsMod;
import com.projecthero.mod.space.mars.worm.MarsWorm;

/** v0.18.2: Mars and the Trials of Ares (docs/MARS_TRIALS_DESIGN.md). Calls each part's entry point; the parts edit only their own. */
public final class MarsMod {
	private MarsMod() {
	}

	public static void initialize() {
		MarsFreedom.initialize();
		MarsSurface.initialize();
		MarsCities.initialize();
		MarsRover.initialize();
		MarsWorm.initialize();
		MarsFighters.initialize();
		MarsTrialsMod.initialize();
	}

	public static void clearSessionState() {
		MarsSurface.clearSessionState();
		com.projecthero.mod.space.mob.RaiderPatrols.clearSessionState();
		MarsCities.clearSessionState();
		MarsRover.clearSessionState();
		MarsWorm.clearSessionState();
		MarsFighters.clearSessionState();
		MarsTrialsMod.clearSessionState();
	}
}
