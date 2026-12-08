package com.projecthero.mod.space.mars.api;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * v0.18.2 Mars: the forbidden places under Mars. Standing in one gets a player who isn't free taken to the Trials. Zones are asked
 * about twice a second per player underground on Mars, so make them plain maths of the position (no block reads, no chunk loads).
 */
public final class MarsUnderground {
	/** A volume of Mars. Only ever asked in the Mars dimension, on the server thread. */
	@FunctionalInterface
	public interface Zone {
		boolean contains(ServerLevel level, BlockPos pos);
	}

	private record Entry(Zone forbidden, @Nullable Zone warning) {
	}

	private static final Map<String, Entry> ZONES = new ConcurrentHashMap<>();

	private MarsUnderground() {
	}

	/** Standing in {@code zone} gets you taken (after a few seconds of grace). */
	public static void register(String id, Zone zone) {
		register(id, zone, null);
	}

	/** {@code warning}: a wider area round it (its approach) where players get the drums and a message first. */
	public static void register(String id, Zone zone, @Nullable Zone warning) {
		ZONES.put(id, new Entry(zone, warning));
	}

	/** Standing here gets you taken. */
	public static boolean forbidden(ServerLevel level, BlockPos pos) {
		return zoneAt(level, pos) != null;
	}

	/** The id of the forbidden zone here, or null. */
	@Nullable
	public static String zoneAt(ServerLevel level, BlockPos pos) {
		for (Map.Entry<String, Entry> e : ZONES.entrySet()) {
			if (e.getValue().forbidden().contains(level, pos)) {
				return e.getKey();
			}
		}
		return null;
	}

	/** In a zone's approach (its warning area), or in the zone itself. */
	public static boolean warned(ServerLevel level, BlockPos pos) {
		for (Entry e : ZONES.values()) {
			if (e.warning() != null && e.warning().contains(level, pos) || e.forbidden().contains(level, pos)) {
				return true;
			}
		}
		return false;
	}
}
