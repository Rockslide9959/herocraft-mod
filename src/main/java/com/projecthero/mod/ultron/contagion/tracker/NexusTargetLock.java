package com.projecthero.mod.ultron.contagion.tracker;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.4 Nexus Tracker: which Nexus the tracker points at. Pure logic (no client classes) so the gametests can drive it.
 *
 * <p>The rule the user asked for: <b>never flip between towers</b>. The target stays the target while it is still in the
 * list, however the player walks. Only when it falls (drops out of the list) does the lock move on, to the nearest
 * standing Nexus. With no target at all it picks the nearest. Right-click {@link #cycle}s, Sneak + right-click
 * {@link #resetNearest}s.
 */
public final class NexusTargetLock {
	/** What {@link #update} did. */
	public enum Event {
		/** Nothing changed (or the first lock-on, which is silent). */
		NONE,
		/** The target fell and the lock moved to the next-nearest Nexus. */
		NEXT,
		/** The target fell and nothing is left. */
		NONE_LEFT
	}

	private BlockPos target;

	public BlockPos target() {
		return target;
	}

	public void clear() {
		target = null;
	}

	/** Keeps the target while it stands; moves on only when it has fallen. */
	public Event update(List<BlockPos> positions, Vec3 player) {
		if (target != null && positions.contains(target)) {
			return Event.NONE;
		}
		boolean fell = target != null;
		target = nearest(positions, player);
		if (!fell) {
			return Event.NONE;
		}
		return target != null ? Event.NEXT : Event.NONE_LEFT;
	}

	/** Right-click: the next Nexus by distance after the current one (wrapping round to the nearest). */
	public BlockPos cycle(List<BlockPos> positions, Vec3 player) {
		if (positions.isEmpty()) {
			target = null;
			return null;
		}
		List<BlockPos> sorted = byDistance(positions, player);
		int i = target == null ? -1 : sorted.indexOf(target);
		target = sorted.get((i + 1) % sorted.size());
		return target;
	}

	/** Sneak + right-click: back to the nearest. */
	public BlockPos resetNearest(List<BlockPos> positions, Vec3 player) {
		target = nearest(positions, player);
		return target;
	}

	/** "Nexus N of M": N is the target's place in the server's list (spawn order), so the number never jumps as you walk. */
	public int number(List<BlockPos> positions) {
		return target == null ? 0 : positions.indexOf(target) + 1;
	}

	public static BlockPos nearest(List<BlockPos> positions, Vec3 player) {
		BlockPos best = null;
		double bd = Double.MAX_VALUE;
		for (BlockPos p : positions) {
			double d = distSqr(p, player);
			if (d < bd) {
				bd = d;
				best = p;
			}
		}
		return best;
	}

	public static List<BlockPos> byDistance(List<BlockPos> positions, Vec3 player) {
		List<BlockPos> out = new ArrayList<>(positions);
		out.sort(Comparator.comparingDouble(p -> distSqr(p, player)));
		return out;
	}

	public static double distSqr(BlockPos p, Vec3 v) {
		double dx = p.getX() + 0.5 - v.x, dy = p.getY() - v.y, dz = p.getZ() + 0.5 - v.z;
		return dx * dx + dy * dy + dz * dz;
	}
}
