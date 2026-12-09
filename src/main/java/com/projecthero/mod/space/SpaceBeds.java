package com.projecthero.mod.space;

import com.projecthero.mod.galactus.orbit.GalactusOrbit;
import com.projecthero.mod.space.mars.trials.place.TrialsPlan;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/**
 * v0.18.2 (user: "make it so that beds dont explode in space"). Beds and respawn anchors never explode in the space dimensions
 * (their dimension types say {@code bed_works}). The rules:
 * <ul>
 *   <li>The Moon, Mars, the icy moon and space: a bed sets your spawn, always, air or not (the Guidebook says to bring air). You can
 *       lie down when it's night there; the night isn't skipped, because each world keeps its own day. A respawn anchor works as
 *       in the Nether.</li>
 *   <li>The Galactus orbit and the Trials of Ares are places you are taken to and sent back from: a bed or an anchor does nothing
 *       there (no explosion, no spawn).</li>
 * </ul>
 */
public final class SpaceBeds {
	private SpaceBeds() {
	}

	/** A bed sets spawn and can be slept in here, though the dimension isn't "natural". */
	public static boolean settles(ResourceKey<Level> dim) {
		return SpaceDimensions.isSpaceRelated(dim);
	}

	/** An event arena: beds and anchors are inert. */
	public static boolean arena(ResourceKey<Level> dim) {
		return dim == GalactusOrbit.DIMENSION || dim == TrialsPlan.TRIALS;
	}
}
