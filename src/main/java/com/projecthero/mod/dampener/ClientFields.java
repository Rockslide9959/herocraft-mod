package com.projecthero.mod.dampener;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/** v0.18.11: the running dampeners a client can see, for the shimmer at the edge and the hum. Each says so itself every tick, like on the server. */
public final class ClientFields {
	/** {radius, the client's game time it last said so}. */
	public static final Map<BlockPos, long[]> RUNNING = new HashMap<>();
	private static Object world;

	private ClientFields() {
	}

	static void beat(Level level, BlockPos pos, int radius) {
		if (world != level) {
			RUNNING.clear();
			world = level;
		}
		if (radius <= 0) {
			RUNNING.remove(pos);
		} else {
			RUNNING.put(pos.immutable(), new long[] { radius, level.getGameTime() });
		}
	}

	/** Drops the machines that went quiet; returns what is left. */
	public static Map<BlockPos, long[]> live(Level level) {
		if (world != level) {
			clear();
		}
		long now = level.getGameTime();
		RUNNING.values().removeIf(v -> now - v[1] > 5 || v[1] > now);
		return RUNNING;
	}

	public static void clear() {
		RUNNING.clear();
		world = null;
	}
}
