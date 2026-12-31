package com.projecthero.mod.ironman.endosym;

import java.util.ArrayList;
import java.util.List;
import java.util.PriorityQueue;

import com.projecthero.mod.ProjectHeroMod;

import it.unimi.dsi.fastutil.longs.Long2DoubleOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * v0.18.11 Mk XVIII: the living suit's way through the world. It goes thin through anything with a gap (doors, trapdoors, fences, panes, half blocks)
 * and through soft blocks (leaves, glass, sand), breaks and opens nothing, and goes round a wall unless the way round is so much longer
 * that it had better seep through. No search takes more than {@link #NODES} blocks; with none found it goes straight.
 */
public final class EndoSymPath {
	public static final int OPEN = 0, THIN = 1, SOLID = 2;
	private static final TagKey<Block> SOFT = TagKey.create(Registries.BLOCK, ProjectHeroMod.id("suit_can_break"));
	private static final double[] COST = { 1, 1.7, 26 };
	private static final int NODES = 2200;

	private EndoSymPath() {
	}

	/** What {@code at} is to it. Both sides ask this: the viewers draw it thin there. */
	public static int kind(Level level, BlockPos at) {
		if (!level.hasChunkAt(at)) {
			return OPEN;
		}
		BlockState s = level.getBlockState(at);
		if (s.isAir()) {
			return OPEN;
		}
		VoxelShape shape = s.getCollisionShape(level, at);
		return shape.isEmpty() ? OPEN : !Block.isShapeFullBlock(shape) || s.is(BlockTags.LEAVES) || s.is(SOFT) ? THIN : SOLID;
	}

	/** From {@code from} to {@code to}, both included; straight there when nothing better turns up. */
	public static List<Vec3> find(Level level, Vec3 from, Vec3 to) {
		BlockPos a = BlockPos.containing(from), b = BlockPos.containing(to);
		List<Vec3> straight = List.of(from, to);
		if (a.equals(b) || clear(level, from, to)) {
			return straight;
		}
		record Node(long at, double f) {
		}
		PriorityQueue<Node> open = new PriorityQueue<>((x, y) -> Double.compare(x.f, y.f));
		Long2DoubleOpenHashMap g = new Long2DoubleOpenHashMap();
		g.defaultReturnValue(Double.MAX_VALUE);
		Long2LongOpenHashMap back = new Long2LongOpenHashMap();
		long goal = b.asLong();
		g.put(a.asLong(), 0);
		open.add(new Node(a.asLong(), 0));
		BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos(), n = new BlockPos.MutableBlockPos();
		for (int i = 0; i < NODES && !open.isEmpty(); i++) {
			long at = open.poll().at;
			if (at == goal) {
				List<Vec3> way = new ArrayList<>();
				for (long c = back.get(at); c != a.asLong(); c = back.get(c)) {
					way.add(Vec3.atCenterOf(BlockPos.of(c)));
				}
				way.add(from);
				java.util.Collections.reverse(way);
				way.add(to);
				return smooth(level, way);
			}
			q.set(at);
			double here = g.get(at);
			for (Direction d : Direction.values()) {
				n.setWithOffset(q, d);
				double c = here + COST[kind(level, n)];
				if (c < g.get(n.asLong())) {
					g.put(n.asLong(), c);
					back.put(n.asLong(), at);
					double h = Math.abs(n.getX() - b.getX()) + Math.abs(n.getY() - b.getY()) + Math.abs(n.getZ() - b.getZ());
					open.add(new Node(n.asLong(), c + h * 1.25));
				}
			}
		}
		return straight;
	}

	/** Corners that open air lets it cut are cut. */
	private static List<Vec3> smooth(Level level, List<Vec3> way) {
		List<Vec3> out = new ArrayList<>();
		int i = 0;
		out.add(way.get(0));
		while (i < way.size() - 1) {
			int j = Math.min(way.size() - 1, i + 14);
			while (j > i + 1 && !clear(level, way.get(i), way.get(j))) {
				j--;
			}
			out.add(way.get(j));
			i = j;
		}
		return out;
	}

	static boolean clear(Level level, Vec3 a, Vec3 b) {
		double far = a.distanceTo(b);
		int steps = Math.max(1, (int) Math.ceil(far / 0.4));
		if (steps > 160) {
			return false;
		}
		BlockPos last = null;
		for (int i = 0; i <= steps; i++) {
			BlockPos at = BlockPos.containing(a.lerp(b, i / (double) steps));
			if (!at.equals(last) && kind(level, at) != OPEN) {
				return false;
			}
			last = at;
		}
		return true;
	}
}
