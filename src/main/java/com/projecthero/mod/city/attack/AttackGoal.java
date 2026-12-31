package com.projecthero.mod.city.attack;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import net.minecraft.core.BlockPos;

/** City v2 part 7: one step of a villain's plan, with a clock. Stopped in time or not. */
final class AttackGoal {
	enum Type {
		/** Soldiers at the bank's safe. Put them down. */
		BANK,
		/** Citizens in the middle of a ring of soldiers. Put those down. */
		HOSTAGES,
		/** Bombs in the power plant, a factory, an office. Cut the wires. */
		BOMBS,
		/** The villain takes a building apart. Hit them hard enough to stop it. */
		RAMPAGE;

		String key() {
			return name().toLowerCase(java.util.Locale.ROOT);
		}
	}

	enum State {
		WAITING, RUNNING, STOPPED, DONE
	}

	final Type type;
	/** Where it happens. */
	final BlockPos at;
	/** More places in the same building (bombs). */
	final List<BlockPos> spots;
	State state = State.WAITING;
	int total;
	int left;
	final List<UUID> squad = new ArrayList<>();
	/** Hostages or bombs. */
	final List<UUID> things = new ArrayList<>();
	/** v0.18.11: hostages somebody has cut loose, and how far the others' ropes are cut (0-1) and when that was. */
	final java.util.Set<UUID> untied = new java.util.HashSet<>();
	final java.util.Map<UUID, float[]> cutting = new java.util.HashMap<>();
	final java.util.Map<UUID, Long> lastCut = new java.util.HashMap<>();
	/** The City's own people among the hostages, by number. */
	final List<Integer> people = new ArrayList<>();
	/** What the villain has to take, and has taken, before they break off. */
	double need;
	double taken;

	AttackGoal(Type type, BlockPos at, List<BlockPos> spots) {
		this.type = type;
		this.at = at;
		this.spots = spots;
	}

	boolean over() {
		return state == State.STOPPED || state == State.DONE;
	}
}
