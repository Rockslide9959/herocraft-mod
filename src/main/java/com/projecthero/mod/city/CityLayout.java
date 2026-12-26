package com.projecthero.mod.city;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureStart;

/**
 * v0.18.11 City v2: what belongs at a position of one City, and is it building, road or ground? The repair system
 * ({@link CityDamageTracker}, {@link CityRepair}) knows a City only through this.
 *
 * <p>Today's jigsaw City is read from its placed templates ({@link TemplateCityLayout}). A City with its own layout
 * implements this and hands it out through {@link Provider} (on its {@code Structure}) or {@link CityLocator.Source}.
 *
 * <p>Rules for an implementation:
 * <ul>
 * <li>Answer from the plan, never from the world: the blocks may be gone when the question comes.</li>
 * <li>Be quick. {@link #at} runs once for every block an explosion breaks, on the server thread.</li>
 * <li>Say null when unsure. Natural ground needs no answer at all: the tracker remembers what was there when it breaks.
 * An answer of {@link Kind#GROUND} makes the audit sweep put that block back wherever it is missing, so never give one
 * for a cave, a cellar or water.</li>
 * </ul>
 */
public interface CityLayout {
	/** {@link #streetLevel} of a column that isn't part of the City. */
	int NOT_CITY = Integer.MIN_VALUE;

	/** In the order things are repaired: first the hole is filled, then the road is laid, then the building goes up. */
	enum Kind {
		GROUND, ROAD, BUILDING
	}

	/** One block of the City. */
	record Part(BlockState state, Kind kind) {
	}

	interface Visitor {
		void accept(BlockPos pos, BlockState state, Kind kind);
	}

	/** What belongs at {@code pos}, or null when the plan says nothing about it (air included). */
	Part at(ServerLevel level, BlockPos pos);

	/**
	 * {@code was} has just gone from {@code pos}: the City's part it was, or null if it wasn't one. Only override this for
	 * parts whose exact height the plan doesn't know (a street bent onto the land).
	 */
	default Part identify(ServerLevel level, BlockPos pos, BlockState was) {
		Part p = at(level, pos);
		return p != null && was.is(p.state().getBlock()) ? p : null;
	}

	/** Every part {@link #at} knows inside {@code clip} (one chunk at a time, for the audit sweep). */
	void forEach(ServerLevel level, BoundingBox clip, Visitor out);

	/**
	 * About how high the street or floor is at this column (a few blocks off is fine), or {@link #NOT_CITY} where the City
	 * doesn't reach. Ground damage counts from a little below this level up, and only where the City reaches.
	 */
	int streetLevel(int x, int z);

	/** Implemented by a City's {@code Structure} (in {@code #projecthero:city}) that has its own layout. */
	interface Provider {
		CityLayout cityLayout(ServerLevel level, StructureStart start);
	}
}
