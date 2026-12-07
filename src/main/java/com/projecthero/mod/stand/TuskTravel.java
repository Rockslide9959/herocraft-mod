package com.projecthero.mod.stand;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * v0.18.2 Wormhole Travel (user: "player aims where they want to end up and then the player shoots themselves, this opens a hollow void
 * in their body which they start spinning into as the hollow moves lower down their body and transfers from their feet to the ground, the
 * wormhole then slide across the ground to the desired location"; later "make it so that the player can slide across to walls and upside
 * down on a surface ... increase the range to 100 blocks"): where he would come out, and the way the hole takes there over floors, walls
 * and ceilings. Pure functions of the world, so the server, the aiming marker and every client's drawing agree. {@link TuskMoves} runs
 * the move. Nothing here ever loads a chunk.
 */
public final class TuskTravel {
	/** He fires into himself, then is spun into the hole; hidden from {@link #IN} on. */
	public static final int SHOT = 6;
	public static final int IN = 28;
	/** Coming out again at the far end. */
	public static final int OUT = 9;
	/** The hole's pace (blocks a tick) for the first stretch, how much longer each block after that takes, and the longest it may take. */
	private static final double PACE = 0.85, NEAR = 20.0, FAR_TICKS = 0.28;
	private static final int LONGEST = 50;
	/** The search gives up after this many faces (a few ms at worst); the rest of the way it goes straight, through the air. */
	private static final int MOST = 3000;

	private TuskTravel() {
	}

	/** @param hole where the hole ends up, on a surface that faces {@code side}; {@code out} where he comes out of it (his feet) */
	public record Spot(Vec3 hole, Direction side, Vec3 out) {
	}

	// ================================================================ where to

	/** Where he would come out, aiming where he looks now; null: nowhere he fits. */
	public static Spot spot(Player p, double range) {
		Level level = p.level();
		Vec3 eye = p.getEyePosition(), look = p.getViewVector(1f);
		ClipContext.Fluid fluid = p.isEyeInFluid(FluidTags.WATER) ? ClipContext.Fluid.NONE : ClipContext.Fluid.ANY;
		Vec3 end = eye.add(look.scale(loaded(level, eye, look, range)));
		BlockHitResult hit = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, fluid, p));
		if (hit.getType() == HitResult.Type.MISS) { // open air: the ground below the end of his look, or whatever he sees in front of it
			Vec3 floor = ground(p, end, range + 4, fluid);
			if (floor == null) {
				return null;
			}
			Vec3 past = floor.add(floor.subtract(eye).normalize().scale(0.2));
			hit = level.clip(new ClipContext(eye, past, ClipContext.Block.COLLIDER, fluid, p));
			if (hit.getType() == HitResult.Type.MISS) {
				return null;
			}
		}
		if (hit.isInside()) {
			return null;
		}
		Vec3 at = hit.getLocation();
		Direction side = hit.getDirection();
		if (level.getBlockState(hit.getBlockPos()).getCollisionShape(level, hit.getBlockPos()).isEmpty()) {
			side = Direction.UP; // water: on top of it
			at = new Vec3(at.x, hit.getBlockPos().getY() + level.getFluidState(hit.getBlockPos()).getHeight(level, hit.getBlockPos()), at.z);
		} else if (side.getAxis().isHorizontal() && at.y - Mth.floor(at.y) > 0.5) {
			// the upper half of a wall's top block: up on the ledge
			Vec3 in = at.subtract(Vec3.atLowerCornerOf(side.getNormal()).scale(0.4));
			Vec3 top = ground(p, in.add(0, 1.05, 0), 1.1, fluid);
			Vec3 out = top == null ? null : exit(p, top, Direction.UP);
			if (out != null) {
				return far(p, new Spot(out, Direction.UP, out));
			}
		}
		Vec3 out = exit(p, at, side);
		return out == null ? null : far(p, new Spot(side == Direction.UP ? out : at, side, out));
	}

	private static Spot far(Player p, Spot s) {
		return s.hole.distanceToSqr(p.position()) < 1.5 * 1.5 || s.out.distanceToSqr(p.position()) < 1.1 * 1.1 ? null : s;
	}

	/** How far along the look the world is there to be read. */
	private static double loaded(Level level, Vec3 eye, Vec3 look, double range) {
		for (double d = 0; d < range; d += 4) {
			Vec3 v = eye.add(look.scale(Math.min(range, d + 4)));
			if (chunk(level, Mth.floor(v.x) >> 4, Mth.floor(v.z) >> 4) == null) {
				return d;
			}
		}
		return range;
	}

	private static LevelChunk chunk(Level level, int x, int z) {
		return level.getChunkSource().getChunkNow(x, z);
	}

	/** The first floor (or water) below {@code from}; null if it starts in a block or there is none. */
	private static Vec3 ground(Player p, Vec3 from, double down, ClipContext.Fluid fluid) {
		BlockHitResult hit = p.level().clip(new ClipContext(from, from.subtract(0, down, 0), ClipContext.Block.COLLIDER, fluid, p));
		return hit.getType() == HitResult.Type.MISS || hit.isInside() ? null : hit.getLocation();
	}

	/** Where his feet go when the hole lets him out at {@code at} on a surface facing {@code side}; null: no room, or nothing safe below. */
	static Vec3 exit(Player p, Vec3 at, Direction side) {
		if (side == Direction.UP) {
			return floor(p, at);
		}
		Vec3 n = Vec3.atLowerCornerOf(side.getNormal());
		for (double tall = Tusk.walks(p) ? 1.8 : 0.6; tall > 0; tall = tall > 1 ? 0.6 : 0) {
			// a ceiling: hanging right under it; a wall: in front of it, the hole at his middle, or a little up or down
			double[] lower = side == Direction.DOWN ? new double[] { tall + 0.02 } : new double[] { tall * 0.5, tall - 0.05, 0.05 };
			for (double d : lower) {
				for (int k = 0; k < 5; k++) {
					double slide = k == 0 ? 0 : 0.3 * (k % 2 == 0 ? 1 : -1);
					Vec3 c = side == Direction.DOWN ? at.add(k > 0 && k < 3 ? slide : 0, -d, k >= 3 ? slide : 0)
							: at.add(n.scale(0.33)).add(side.getAxis() == Direction.Axis.X ? 0 : slide, -d, side.getAxis() == Direction.Axis.X ? slide : 0);
					if (free(p, c, tall) && lands(p, c)) {
						return c;
					}
				}
			}
		}
		return null;
	}

	/** He drops from here: onto something, and not into lava. */
	private static boolean lands(Player p, Vec3 from) {
		Vec3 feet = from.add(0, 0.1, 0);
		BlockHitResult hit = p.level().clip(new ClipContext(feet, new Vec3(feet.x, p.level().getMinBuildHeight() - 1, feet.z), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, p));
		return hit.getType() != HitResult.Type.MISS && !p.level().getFluidState(hit.getBlockPos()).is(FluidTags.LAVA);
	}

	private static boolean free(Player p, Vec3 c, double tall) {
		AABB box = new AABB(c.x - 0.3, c.y, c.z - 0.3, c.x + 0.3, c.y + tall, c.z + 0.3);
		return p.level().noCollision(p, box) && p.level().getWorldBorder().isWithinBounds(box)
				&& !p.level().getFluidState(BlockPos.containing(c)).is(FluidTags.LAVA);
	}

	/** The lying body fits here, or a little to the side (standing up is the game's own business: it crouches or crawls where it must). */
	private static Vec3 floor(Player p, Vec3 at) {
		if (p.level().getFluidState(BlockPos.containing(at.x, at.y - 0.05, at.z)).is(FluidTags.LAVA) || at.y <= p.level().getMinBuildHeight()) {
			return null;
		}
		for (double r = 0; r <= 0.61; r += 0.3) {
			for (int k = 0; k < (r == 0 ? 1 : 8); k++) {
				Vec3 c = at.add(Math.cos(k * Math.PI / 4) * r, 0.01, Math.sin(k * Math.PI / 4) * r);
				if (free(p, c, 0.6)) {
					return c;
				}
			}
		}
		return null;
	}

	// ================================================================ the way there

	/** The hole's way: points, and which way the surface faces at each. */
	public static final class Way {
		private final List<Vec3> at = new ArrayList<>();
		private final List<Vec3> normal = new ArrayList<>();
		private double[] gone = { 0 };

		private void add(Vec3 p, Vec3 n) {
			if (at.isEmpty() || at.get(at.size() - 1).distanceToSqr(p) > 1.0e-4) {
				at.add(p);
				normal.add(n.lengthSqr() < 1.0e-6 ? new Vec3(0, 1, 0) : n.normalize());
			}
		}

		private Way done() {
			gone = new double[at.size()];
			for (int i = 1; i < gone.length; i++) {
				gone[i] = gone[i - 1] + at.get(i).distanceTo(at.get(i - 1));
			}
			return this;
		}

		public double length() {
			return gone[gone.length - 1];
		}

		/** How long the hole slides: a long way goes faster. */
		public int ticks() {
			double l = length();
			return Mth.clamp(Mth.ceil(Math.min(l, NEAR) / PACE + Math.max(0, l - NEAR) * FAR_TICKS), 5, LONGEST);
		}

		/** The point {@code x} (0-1) of the way along. */
		public Vec3 along(double x) {
			return mix(at, x);
		}

		/** Which way the surface faces there, turning smoothly round the corners. */
		public Vec3 normal(double x) {
			Vec3 n = mix(normal, x);
			return n.lengthSqr() < 1.0e-4 ? new Vec3(0, 1, 0) : n.normalize();
		}

		private Vec3 mix(List<Vec3> of, double x) {
			double d = length() * Mth.clamp(x, 0, 1);
			int i = java.util.Arrays.binarySearch(gone, d);
			if (i >= 0) {
				return of.get(i);
			}
			i = -i - 1;
			return i >= gone.length ? of.get(gone.length - 1) : i == 0 ? of.get(0) : of.get(i - 1).lerp(of.get(i), (d - gone[i - 1]) / (gone[i] - gone[i - 1]));
		}
	}

	/** One side of one block. */
	private record Face(BlockPos pos, Direction side) {
	}

	private static final class Step {
		final Face face;
		final Step from;
		final int gone;
		final double score;

		Step(Face face, Step from, int gone, double score) {
			this.face = face;
			this.from = from;
			this.gone = gone;
			this.score = score;
		}
	}

	/** The blocks the hole slides over, read once each. */
	private static final class Ground {
		final Level level;
		final boolean wet;
		final Map<BlockPos, VoxelShape> seen = new HashMap<>();
		/** A chunk that isn't there: no surface, and no room either. */
		static final VoxelShape UNKNOWN = net.minecraft.world.phys.shapes.Shapes.box(0.4, 0.4, 0.4, 0.6, 0.6, 0.6);

		Ground(Level level, boolean wet) {
			this.level = level;
			this.wet = wet;
		}

		VoxelShape shape(BlockPos pos) {
			return seen.computeIfAbsent(pos, q -> {
				LevelChunk c = chunk(level, q.getX() >> 4, q.getZ() >> 4);
				if (c == null) {
					return UNKNOWN;
				}
				BlockState s = c.getBlockState(q);
				VoxelShape shape = s.getCollisionShape(level, q);
				if (shape.isEmpty() && !wet && !s.getFluidState().isEmpty()) { // over water (and lava), unless he is down in it
					return net.minecraft.world.phys.shapes.Shapes.box(0, 0, 0, 1, Math.max(0.1, s.getFluidState().getHeight(level, q)), 1);
				}
				return shape;
			});
		}

		boolean solid(BlockPos pos) {
			VoxelShape s = shape(pos);
			return s != UNKNOWN && !s.isEmpty();
		}

		boolean open(BlockPos pos) {
			return shape(pos).isEmpty();
		}

		/** A slab, a carpet, a snow layer: a step, not a wall. */
		boolean low(BlockPos pos) {
			return solid(pos) && shape(pos).max(Direction.Axis.Y) <= 0.6;
		}

		/** The middle of a face, where the block's shape really ends. */
		Vec3 point(Face f) {
			VoxelShape s = shape(f.pos);
			Direction.Axis a = f.side.getAxis();
			double edge = s.isEmpty() ? 0.5 : f.side.getAxisDirection() == Direction.AxisDirection.POSITIVE ? Math.min(1, s.max(a)) : s.min(a);
			return new Vec3(f.pos.getX() + (a == Direction.Axis.X ? edge : 0.5), f.pos.getY() + (a == Direction.Axis.Y ? edge : 0.5),
					f.pos.getZ() + (a == Direction.Axis.Z ? edge : 0.5));
		}

		/** The face reached by going {@code d} from {@code f}: up a wall (inner corner), straight on, or round the edge (outer corner). */
		Face next(Face f, Direction d) {
			BlockPos ahead = f.pos.relative(d), above = ahead.relative(f.side);
			if (f.side == Direction.UP) {
				if (low(above) && open(above.above())) {
					return new Face(above, Direction.UP); // up a step
				}
				if (open(above) && !solid(ahead) && low(f.pos) && open(ahead) && solid(ahead.below())) {
					return new Face(ahead.below(), Direction.UP); // down a step
				}
			}
			if (solid(above)) {
				return new Face(above, d.getOpposite());
			}
			if (!open(above)) {
				return null;
			}
			return solid(ahead) ? new Face(ahead, f.side) : open(ahead) ? new Face(f.pos, d) : null;
		}

		/** Nothing but this one flat surface between two faces of it. */
		boolean flat(Face a, Face b) {
			if (a.side != b.side || a.pos.get(a.side.getAxis()) != b.pos.get(a.side.getAxis())) {
				return false;
			}
			Vec3 from = Vec3.atCenterOf(a.pos), to = Vec3.atCenterOf(b.pos);
			double height = point(a).get(a.side.getAxis());
			int n = Mth.ceil(from.distanceTo(to) * 4);
			BlockPos last = null;
			for (int i = 0; i <= n; i++) {
				BlockPos q = BlockPos.containing(from.lerp(to, n == 0 ? 0 : (double) i / n));
				if (q.equals(last)) {
					continue;
				}
				last = q;
				if (!solid(q) || !open(q.relative(a.side)) || Math.abs(point(new Face(q, a.side)).get(a.side.getAxis()) - height) > 0.01) {
					return false;
				}
			}
			return true;
		}
	}

	/** The face a point lies on (its own block, or the one just under it); null: it is in the air. */
	private static Face under(Ground g, Vec3 at, Direction side) {
		Vec3 n = Vec3.atLowerCornerOf(side.getNormal());
		for (double d : new double[] { 0.06, 0.6, 1.2 }) {
			BlockPos b = BlockPos.containing(at.subtract(n.scale(d)));
			if (g.solid(b)) {
				return g.open(b.relative(side)) ? new Face(b, side) : null;
			}
		}
		return null;
	}

	/**
	 * Over the ground, up walls, along ceilings and round their edges, as straight as it goes. Where no surface leads there (or only a very
	 * long way round), it goes as near as it can and crosses the rest in a straight line.
	 */
	public static Way path(Level level, Vec3 from, Vec3 to, Direction side) {
		LevelChunk home = chunk(level, Mth.floor(from.x) >> 4, Mth.floor(from.z) >> 4);
		Ground g = new Ground(level, home != null && !home.getFluidState(BlockPos.containing(from)).isEmpty());
		Vec3 up = new Vec3(0, 1, 0), end = Vec3.atLowerCornerOf(side.getNormal());
		Face start = under(g, from, Direction.UP), goal = under(g, to, side);
		Way way = new Way();
		way.add(from, up);
		if (start != null) {
			List<Face> faces = straight(g, search(g, start, goal, to, from));
			boolean there = goal != null && faces.get(faces.size() - 1).equals(goal);
			// the two ends are the spots themselves, not the middles of their blocks
			for (int i = 0; i < faces.size(); i++) {
				Face f = faces.get(i);
				Vec3 p = i == 0 ? on(g, f, from) : there && i == faces.size() - 1 ? on(g, f, to) : g.point(f), n = Vec3.atLowerCornerOf(f.side.getNormal());
				if (i > 0) {
					corner(way, p, n);
				}
				way.add(p, n);
			}
		}
		way.add(to, end);
		return way.done();
	}

	private static Vec3 on(Ground g, Face f, Vec3 p) {
		Vec3 c = g.point(f);
		return switch (f.side.getAxis()) {
			case X -> new Vec3(c.x, p.y, p.z);
			case Y -> new Vec3(p.x, c.y, p.z);
			case Z -> new Vec3(p.x, p.y, c.z);
		};
	}

	/** From the last point round the edge to {@code p}: an inner corner is rounded off, a small step goes straight up or down. */
	private static void corner(Way way, Vec3 p, Vec3 n) {
		Vec3 was = way.at.get(way.at.size() - 1), wn = way.normal.get(way.normal.size() - 1), d = p.subtract(was);
		if (wn.dot(n) > 0.99) {
			double rise = d.dot(n);
			if (Math.abs(rise) > 0.01) {
				Vec3 half = was.add(d.subtract(n.scale(rise)).scale(0.5));
				way.add(half, n);
				way.add(half.add(n.scale(rise)), n);
			}
			return;
		}
		Vec3 edge = was.add(n.scale(d.dot(n))), along = d.subtract(n.scale(d.dot(n))).subtract(wn.scale(d.dot(wn)));
		Vec3 both = wn.add(n).normalize();
		boolean inner = d.dot(wn) > 0;
		edge = edge.add(along.scale(0.5));
		// half a block before and after it, so the hole turns there and not all along a long slide
		Vec3 a = edge.subtract(was), b = p.subtract(edge);
		if (a.length() > 0.6) {
			way.add(edge.subtract(a.normalize().scale(0.5)), wn);
		}
		way.add(inner ? edge.add(both.scale(0.2)) : edge, both);
		if (b.length() > 0.6) {
			way.add(edge.add(b.normalize().scale(0.5)), n);
		}
	}

	/** A* from face to face, held to the straight line; what it found, or the way to the nearest face it reached. */
	private static List<Face> search(Ground g, Face start, Face goal, Vec3 to, Vec3 from) {
		Vec3 line = to.subtract(from);
		double len = Math.max(1.0e-3, line.length());
		Vec3 dir = line.scale(1 / len);
		double most = walk(g.point(start), to) * 1.6 + 12;
		PriorityQueue<Step> open = new PriorityQueue<>((a, b) -> Double.compare(a.score, b.score));
		java.util.Set<Face> closed = new java.util.HashSet<>();
		Step best = new Step(start, null, 0, 0);
		double near = g.point(start).distanceTo(to);
		open.add(best);
		while (!open.isEmpty() && closed.size() < MOST) {
			Step s = open.poll();
			if (!closed.add(s.face)) {
				continue;
			}
			double left = g.point(s.face).distanceTo(to);
			if (s.face.equals(goal)) {
				best = s;
				break;
			}
			if (left < near - 0.3) {
				near = left;
				best = s;
			}
			for (Direction d : Direction.values()) {
				if (d.getAxis() == s.face.side.getAxis()) {
					continue;
				}
				Face f = g.next(s.face, d);
				if (f == null || closed.contains(f)) {
					continue;
				}
				Vec3 p = g.point(f), off = p.subtract(from);
				double ahead = walk(p, to);
				if (s.gone + 1 + ahead > most) {
					continue;
				}
				open.add(new Step(f, s, s.gone + 1, s.gone + 1 + ahead * 1.2 + off.subtract(dir.scale(off.dot(dir))).length() * 0.1));
			}
		}
		List<Face> out = new ArrayList<>();
		for (Step s = best; s != null; s = s.from) {
			out.add(0, s.face);
		}
		return out;
	}

	private static double walk(Vec3 a, Vec3 b) {
		return Math.abs(a.x - b.x) + Math.abs(a.y - b.y) + Math.abs(a.z - b.z);
	}

	/** Pulls the zigzag over a flat surface straight; every corner keeps the face before and after it. */
	private static List<Face> straight(Ground g, List<Face> in) {
		List<Face> out = new ArrayList<>();
		int i = 0;
		out.add(in.get(0));
		while (i < in.size() - 1) {
			int j = i + 1;
			while (j + 1 < in.size() && g.flat(in.get(i), in.get(j + 1))) {
				j++;
			}
			out.add(in.get(j));
			i = j;
		}
		return out;
	}
}
