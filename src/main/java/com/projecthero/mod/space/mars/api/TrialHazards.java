package com.projecthero.mod.space.mars.api;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/** v0.18.2 Mars: the arena floor's tricks. Everything is undone when the match ends. */
public interface TrialHazards {
	// ---- spikes ----

	/**
	 * Crystal spikes burst out of the floor round {@code at}: the ground cracks and glows for {@code warnTicks}, then they stand for
	 * {@code upTicks}. {@code damage} hits everyone on the floor inside {@code radius} as they come up (enemies too, for a quarter).
	 */
	void spikes(Vec3 at, float radius, int warnTicks, int upTicks, float damage);

	// ---- pillars ----

	/**
	 * A stone pillar (real blocks) rises out of the floor over {@code ticks}. {@code base} is a floor position (its Y is ignored).
	 * Returns its id, or -1 if it would stand on another one or outside the floor.
	 */
	int raisePillar(BlockPos base, int radius, int height, int ticks);

	/** Sinks it back into the floor. */
	void sinkPillar(int id, int ticks);

	/** Smashes it: rubble, dust, gone. */
	void breakPillar(int id);

	/** The standing pillar whose stone is at or touching this position (within {@code margin} blocks), or -1. */
	int pillarAt(Vec3 pos, double margin);

	/** Ids of every standing pillar. */
	List<Integer> pillars();

	/** Top centre of a pillar (where you'd stand), or null when it is gone. */
	Vec3 pillarTop(int id);

	// ---- lava ----

	/**
	 * Lava over the whole floor, this many blocks above it (0: none). It is one moving surface, not blocks: call it every tick with a
	 * rising number and it rises smoothly. Anything under it burns for {@code damage} every half second (tracked enemies are immune).
	 */
	void lava(float height, float damage);

	// ---- storm ----

	/** A sandstorm inside the arena, 0 (clear) to 1 (you see about 10 blocks). It fades to the new value over 2 s. */
	void storm(float strength);

	// ---- the collapse ----

	/**
	 * The floor cracks and falls into the Pit, from the middle out, over 3 s. Everyone lands unhurt. After it {@link TrialArena#centre}
	 * is the Pit's floor and {@link TrialArena#floorRadius} the Pit's radius (about 60). Calling it twice does nothing.
	 */
	void collapse();

	boolean collapsed();
}
