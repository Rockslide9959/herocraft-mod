package com.projecthero.mod.shangchi.rings;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * v0.18.11 Shang-Chi: the way of a ring through the air, round every block. {@link #clear} says whether it can go straight; if not, a {@link RingWay}
 * looks for corners to fly round, a little each tick ({@link #STEP}), so that even ten rings behind ten walls never cost a tick much. It looks
 * from him towards the ring: a closed room round him is then found out at once. Never loads a chunk. Both the player's rings and the Temple
 * Master's may use it.
 */
public final class RingWay {
	/** Half a flying ring and a little air. */
	private static final double WIDE = 0.24;
	/** Cells looked at in one tick, and in all before it gives up. */
	public static final int STEP = 900, MOST = 14000;
	/** Above 1: rather towards the ring than the very shortest way. */
	private static final float GREED = 1.7f;

	private final Level level;
	private final Entity who;
	private final Vec3 him, ring;
	private final BlockPos goal;
	private final Long2ByteOpenHashMap open = new Long2ByteOpenHashMap();
	private final Long2LongOpenHashMap from = new Long2LongOpenHashMap();
	private final java.util.PriorityQueue<Node> todo = new java.util.PriorityQueue<>();
	private int looked;
	private boolean over;
	private List<Vec3> found;

	private record Node(float f, float g, long at) implements Comparable<Node> {
		@Override
		public int compareTo(Node o) {
			return Float.compare(f, o.f);
		}
	}

	/** Looks for a way from {@code ring} to {@code him}. */
	public RingWay(Level level, Entity who, Vec3 ring, Vec3 him) {
		this.level = level;
		this.who = who;
		this.him = him;
		this.ring = ring;
		goal = BlockPos.containing(ring);
		BlockPos start = BlockPos.containing(him);
		from.put(start.asLong(), start.asLong());
		todo.add(new Node(0, 0, start.asLong()));
		open.defaultReturnValue((byte) -1);
	}

	public Vec3 ring() {
		return ring;
	}

	/** Looks on for {@code cells}; true once it is over ({@link #found}). */
	public boolean look(int cells) {
		while (!over && cells-- > 0) {
			Node n = todo.poll();
			if (n == null || looked++ > MOST) {
				over = true;
				break;
			}
			BlockPos at = BlockPos.of(n.at);
			if (at.distManhattan(goal) <= 1) {
				over = true;
				found = corners(n.at);
				break;
			}
			for (Direction d : Direction.values()) {
				BlockPos to = at.relative(d);
				long key = to.asLong();
				if (from.containsKey(key) || !open(to)) {
					continue;
				}
				from.put(key, n.at);
				float g = n.g + 1, dx = to.getX() - goal.getX(), dy = to.getY() - goal.getY(), dz = to.getZ() - goal.getZ();
				todo.add(new Node(g + GREED * (float) Math.sqrt(dx * dx + dy * dy + dz * dz), g, key));
			}
		}
		return over;
	}

	/** The corners from the ring to him (they begin after the ring and end before him), or null: there is no way. */
	public List<Vec3> found() {
		return found;
	}

	/** Room for a ring in the middle of this block. */
	private boolean open(BlockPos p) {
		long key = p.asLong();
		byte k = open.get(key);
		if (k < 0) {
			k = 0;
			if (!level.isOutsideBuildHeight(p) && level.hasChunkAt(p)) {
				VoxelShape s = level.getBlockState(p).getCollisionShape(level, p, CollisionContext.of(who));
				k = 1;
				if (!s.isEmpty()) {
					for (var b : s.toAabbs()) {
						if (b.maxX > 0.5 - WIDE && b.minX < 0.5 + WIDE && b.maxY > 0.5 - WIDE && b.minY < 0.5 + WIDE && b.maxZ > 0.5 - WIDE && b.minZ < 0.5 + WIDE) {
							k = 0;
							break;
						}
					}
				}
			}
			open.put(key, k);
		}
		return k == 1;
	}

	/** Back along the cells, only the corners that are needed. */
	private List<Vec3> corners(long end) {
		List<Vec3> cells = new ArrayList<>();
		cells.add(ring);
		for (long c = end;; c = from.get(c)) {
			cells.add(Vec3.atCenterOf(BlockPos.of(c)));
			if (from.get(c) == c) {
				break;
			}
		}
		cells.add(him);
		List<Vec3> out = new ArrayList<>();
		int i = 0;
		while (i < cells.size() - 1) {
			// the farthest one it can see: doubling, then halving, so a long way costs few looks
			int lo = i + 1, hi = Math.min(cells.size() - 1, i + 2);
			while (hi > lo && clear(level, who, cells.get(i), cells.get(hi))) {
				lo = hi;
				hi = Math.min(cells.size() - 1, i + (hi - i) * 2);
			}
			while (hi - lo > 1) {
				int mid = (lo + hi) / 2;
				if (clear(level, who, cells.get(i), cells.get(mid))) {
					lo = mid;
				} else {
					hi = mid;
				}
			}
			i = lo;
			if (i < cells.size() - 1) {
				out.add(cells.get(i));
			}
		}
		return out;
	}

	// ---------------------------------------------------------------- straight lines

	/** Can a ring fly straight from {@code a} to {@code b}? Land that isn't loaded is no. */
	public static boolean clear(Level level, Entity who, Vec3 a, Vec3 b) {
		if (!loaded(level, a, b)) {
			return false;
		}
		if (!sees(level, who, a, b)) {
			return false;
		}
		Vec3 d = b.subtract(a);
		if (d.lengthSqr() < 0.04) {
			return true;
		}
		Vec3 s = RingPaths.side(d), u = s.cross(d.normalize());
		for (int i = 0; i < 4; i++) {
			Vec3 off = s.scale((i & 1) == 0 ? WIDE : -WIDE).add(u.scale((i & 2) == 0 ? WIDE : -WIDE)).scale(0.8);
			if (!sees(level, who, beside(level, who, a, off), beside(level, who, b, off))) {
				return false;
			}
		}
		return true;
	}

	/** As far to the side as the blocks there let it: a ring that lies against a wall can still leave. */
	private static Vec3 beside(Level level, Entity who, Vec3 a, Vec3 off) {
		HitResult h = clip(level, who, a, a.add(off));
		return h.getType() == HitResult.Type.MISS ? a.add(off) : a.lerp(h.getLocation(), 0.7);
	}

	private static boolean sees(Level level, Entity who, Vec3 a, Vec3 b) {
		return clip(level, who, a, b).getType() == HitResult.Type.MISS;
	}

	private static HitResult clip(Level level, Entity who, Vec3 a, Vec3 b) {
		return level.clip(new ClipContext(a, b, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, who));
	}

	public static boolean loaded(Level level, Vec3 a, Vec3 b) {
		int n = Math.max(1, (int) Math.ceil(Math.max(Math.abs(b.x - a.x), Math.abs(b.z - a.z)) / 8));
		for (int i = 0; i <= n; i++) {
			if (!level.hasChunkAt(BlockPos.containing(a.lerp(b, i / (double) n)))) {
				return false;
			}
		}
		return true;
	}

	/** No way was found: up over everything and down to him, if both have the sky over them. Null if not. */
	public static List<Vec3> over(Level level, Entity who, Vec3 ring, Vec3 him) {
		if (!loaded(level, ring, him)) {
			return null;
		}
		int top = Integer.MIN_VALUE, n = Math.max(2, (int) Math.ceil(ring.subtract(him).horizontalDistance() / 2));
		for (int i = 0; i <= n; i++) {
			Vec3 at = ring.lerp(him, i / (double) n);
			top = Math.max(top, level.getHeight(Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(at.x), (int) Math.floor(at.z)));
		}
		double y = Math.max(top + 1.5, Math.max(ring.y, him.y));
		Vec3 a = new Vec3(ring.x, y, ring.z), b = new Vec3(him.x, y, him.z);
		return clear(level, who, ring, a) && clear(level, who, a, b) && clear(level, who, b, him) ? List.of(a, b) : null;
	}

	/**
	 * Where a ring from very far off comes into view: about {@code far} blocks from him on the side it lies on ({@code from}), as low as there is a
	 * free line to him. Null when there is none (deep in a cave).
	 */
	public static Vec3 afar(Level level, Entity who, Vec3 from, Vec3 him, double far) {
		Vec3 d = from.subtract(him);
		Vec3 flat = new Vec3(d.x, 0, d.z);
		flat = flat.lengthSqr() < 1.0e-4 ? new Vec3(1, 0, 0) : flat.normalize();
		for (double r : new double[] { far, far * 0.6, far * 0.35, 9 }) {
			for (double up : new double[] { 12, 25, 40, 58, 80 }) {
				double a = Math.toRadians(up);
				Vec3 at = him.add(flat.scale(Math.cos(a) * r)).add(0, Math.sin(a) * r, 0);
				if (clear(level, who, him, at)) {
					return at;
				}
			}
		}
		return null;
	}

	/** Everything at once, for somebody who has only a ring or two in the air (the Temple Master): the corners, or null when there is no way. */
	public static List<Vec3> find(Level level, Entity who, Vec3 ring, Vec3 him, int cells) {
		if (clear(level, who, ring, him)) {
			return Collections.emptyList();
		}
		RingWay w = new RingWay(level, who, ring, him);
		w.look(cells);
		return w.found() != null ? w.found() : over(level, who, ring, him);
	}
}
