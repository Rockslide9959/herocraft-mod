package com.projecthero.mod.space.mars.api;

import net.minecraft.network.chat.Component;

/**
 * v0.18.2 Mars: one match of the Trials of Ares. A new instance is made for every fight ({@link TrialMatches#register}), so keep the
 * fight's state in fields. Everything runs on the server thread. The framework does the rest: the lift, the gates' ambience, healing
 * everyone before the match, the team wipe, spectators, Marks, the Crowd bar, and removing everything spawned through the arena.
 */
public interface TrialMatch {
	/** "Dust Hounds": shown big when the match is announced, and over the bar. */
	Component title();

	/** One line under it: what to watch out for. Keep it short. */
	Component hint();

	/** The fight begins (the team stands in the arena, the countdown is over). Spawn the first enemies here. */
	void start(TrialArena arena);

	/** Every tick while it runs; {@code time} counts from 0. */
	default void tick(TrialArena arena, int time) {
	}

	/** True when the team has won. The default: everything spawned through the arena is dead. Not asked in the first second. */
	default boolean finished(TrialArena arena) {
		return arena.enemies().isEmpty();
	}

	/** The fight is over, won or lost (or the server cut it short). Hazards and spawned entities are cleared right after this. */
	default void cleanup(TrialArena arena, boolean won) {
	}

	/** 0..1 for the match bar at the top, or -1 for no bar (a boss with its own). The default: the health left of all enemies. */
	default float progress(TrialArena arena) {
		return arena.enemyHealth();
	}

	/** A full Crowd bar can skip this match. Never true for Kharak (10). */
	default boolean skippable() {
		return true;
	}
}
