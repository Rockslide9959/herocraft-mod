package com.projecthero.mod.space.village;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntBinaryOperator;

import com.projecthero.mod.space.SpaceBlocks;
import com.projecthero.mod.space.moonfolk.MoonfolkJob;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CarpetBlock;
import net.minecraft.world.level.block.ChainBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;

/**
 * v0.18.2: builds a Moon village from a seed, as plain data (no world): the same seed and ground always give the same village.
 *
 * <p>The order things were "built" in: the cave (one of three shapes), its terraced floor and the pool; the way in (a crack in the
 * ground, a ramp down it, a round well with a ramp spiralling down its wall, a look-out over the cave); two roads along the cave wall
 * with round homes off them, and rope bridges between; the carved rooms (the Elder's painted hall, the farm, the mine, the smithy);
 * huts, stalls and the Hearth round the pool; then the people's places. Roads, paths and bridges rise half a block at a time, so
 * everything is walkable without a jump ({@link VillageVolume#reach} checks it).
 */
public final class VillageBuilder {
	public enum Shape {
		HALL, RIFT, TWIN
	}

	private static final int C = VillageVolume.HALF, SIZE = VillageVolume.SIZE;
	private static final double TAU = Math.PI * 2;
	/** Home fronts: plaster, brick, timber. */
	private static final int STYLES = 3;
	/** How fast every way climbs: half blocks per half block walked. */
	private static final double SLOPE = 0.4;

	public final VillagePlan plan = new VillagePlan();
	public final VillageVolume v;
	public final Shape shape;
	/** The Hearth Crystal, the surface end of the crack and the look-out (local x / z). */
	public BlockPos heart, mouth, lookout;
	/** The barrels with something in them. */
	public final List<BlockPos> chests = new ArrayList<>();

	private final RandomSource r;
	private final SimplexNoise n1, n2, n3;
	private final int base, veil;
	private final IntBinaryOperator surface;
	private final double phase, p2, p3, p5;
	private final int height;
	/** The way round the cave the first road goes. */
	private final int dir;
	private final double entry;
	private double poolX, poolZ, poolR;
	private int plazaX, plazaZ, plazaY;
	/** Circles nothing else is built in: x, z, radius. */
	private final List<double[]> taken = new ArrayList<>();

	/**
	 * @param base    the cave floor's lowest Y
	 * @param veil    the Y of the Air Veil (below every bit of ground over the village)
	 * @param entry   the angle of the entrance
	 * @param topY    the highest ground over the village
	 * @param surface local (x, z) to the Y of the top ground block
	 */
	public VillageBuilder(long seed, int base, int veil, double entry, int topY, IntBinaryOperator surface) {
		this.r = RandomSource.create(seed);
		this.n1 = new SimplexNoise(RandomSource.create(seed ^ 0x11AA));
		this.n2 = new SimplexNoise(RandomSource.create(seed ^ 0x22BB));
		this.n3 = new SimplexNoise(RandomSource.create(seed ^ 0x33CC));
		this.base = base;
		this.veil = veil;
		this.entry = entry;
		this.surface = surface;
		this.shape = Shape.values()[r.nextInt(3)];
		this.dir = r.nextBoolean() ? 1 : -1;
		this.height = 31 + r.nextInt(5);
		this.phase = entry + Math.PI / 2 + (r.nextDouble() - 0.5) * 0.5;
		this.p2 = r.nextDouble() * TAU;
		this.p3 = r.nextDouble() * TAU;
		this.p5 = r.nextDouble() * TAU;
		this.v = new VillageVolume(base - 12, topY + 10);
		cave();
		plaza();
		entrance();
		village();
	}

	// ------------------------------------------------------------------ small helpers

	private static BlockState st(Block b) {
		return b.defaultBlockState();
	}

	private static double smooth(double a, double b, double x) {
		double t = Mth.clamp((x - a) / (b - a), 0, 1);
		return t * t * (3 - 2 * t);
	}

	private static BlockState slab(Block b, boolean top) {
		return st(b).setValue(SlabBlock.TYPE, top ? SlabType.TOP : SlabType.BOTTOM);
	}

	private double noise(double x, double y, double z) {
		return n1.getValue(x, y, z);
	}

	private void air(int x, int y, int z) {
		v.set(x, y, z, VillageVolume.AIR);
	}

	private boolean water(int x, int y, int z) {
		BlockState s = v.get(x, y, z);
		return s != null && !s.getFluidState().isEmpty();
	}

	private boolean is(int x, int y, int z, Block b) {
		BlockState s = v.get(x, y, z);
		return s != null && s.is(b);
	}

	private static BlockState lantern(boolean warm, boolean hanging) {
		return st(warm ? MoonVillageBlocks.EMBER_LANTERN : MoonVillageBlocks.CRYSTAL_LANTERN).setValue(LanternBlock.HANGING, hanging);
	}

	private static BlockState rope() {
		return st(MoonVillageBlocks.WOVEN_ROPE).setValue(ChainBlock.AXIS, Direction.Axis.Y);
	}

	private static BlockState jar(int kind) {
		return st(MoonVillageBlocks.MOON_JAR).setValue(MoonJarBlock.KIND, Math.floorMod(kind, 3));
	}

	private static BlockState barrel() {
		return st(Blocks.BARREL).setValue(BlockStateProperties.FACING, Direction.UP);
	}

	private static BlockState cluster(Direction f) {
		return st(MoonVillageBlocks.MOON_CRYSTAL_CLUSTER).setValue(AmethystClusterBlock.FACING, f);
	}

	private Block rug() {
		return switch (r.nextInt(3)) {
			case 0 -> MoonVillageBlocks.RUG_INDIGO;
			case 1 -> MoonVillageBlocks.RUG_OCHRE;
			default -> MoonVillageBlocks.RUG_ROSE;
		};
	}

	private static float yaw(double dx, double dz) {
		return (float) Math.toDegrees(Math.atan2(-dx, dz));
	}

	/** A walking height in half blocks to the cell above the deck. */
	private static int feet(double h) {
		return Math.floorDiv((int) Math.round(h) + 1, 2);
	}

	// ------------------------------------------------------------------ the cave

	/** The cave wall's distance from the middle at angle {@code a}, before the dome and the roughness. */
	private double wall(double a) {
		double rough = 1.6 * Math.sin(3 * a + p3) + 1.3 * Math.sin(5 * a + p5);
		return switch (shape) {
			case HALL -> 30 + 3.5 * Math.sin(2 * a + p2) + rough;
			case RIFT -> {
				double c = Math.cos(a - phase) / 39, s = Math.sin(a - phase) / 25;
				yield 1 / Math.sqrt(c * c + s * s) + rough;
			}
			case TWIN -> 29.5 + 8 * Math.cos(2 * (a - phase)) + rough;
		};
	}

	/** How much of {@link #wall} is open at height {@code t} (0 floor .. 1 roof): upright walls, then a dome. */
	private static double dome(double t) {
		if (t < 0) {
			return 1;
		}
		if (t >= 1) {
			return 0;
		}
		return t < 0.45 ? 0.97 + 0.03 * Math.sin(t / 0.45 * Math.PI) : 0.97 * Math.pow(1 - Math.pow((t - 0.45) / 0.55, 2.3), 0.55);
	}

	private double wallAt(double a, double y) {
		return wall(a) * dome((y - base) / height);
	}

	/** The ground's height above {@link #base} at a spot in the cave: a basin, then three worn terraces up to the walls. */
	private double rise(double x, double z) {
		double dx = x - C, dz = z - C, a = Math.atan2(dz, dx), u = Math.sqrt(dx * dx + dz * dz) / wall(a);
		double w = u + 0.07 * n2.getValue(x / 17, z / 17) + 0.05 * Math.sin(2 * a + p5);
		double h = 2.2 * smooth(0.36, 0.48, w) + 2.2 * smooth(0.60, 0.71, w) + 2.0 * smooth(0.83, 0.95, w);
		return Math.max(0, h + 0.35 * n2.getValue(x / 9 + 50, z / 9));
	}

	private boolean pool(double x, double z, double grow) {
		double dx = x - poolX, dz = z - poolZ, a = Math.atan2(dz, dx);
		double rr = poolR + 1.7 * Math.sin(2 * a + p2) + 1.1 * Math.sin(3 * a + p5) + 0.8 * n2.getValue(x / 5, z / 5) + grow;
		return dx * dx + dz * dz < rr * rr;
	}

	private void cave() {
		double pa = r.nextDouble() * TAU;
		poolX = C + Math.cos(pa) * 3;
		poolZ = C + Math.sin(pa) * 3;
		poolR = shape == Shape.TWIN ? 6.5 : 8 + r.nextDouble() * 1.5;
		for (int x = 4; x < SIZE - 4; x++) {
			for (int z = 4; z < SIZE - 4; z++) {
				double dx = x + 0.5 - C, dz = z + 0.5 - C, d = Math.sqrt(dx * dx + dz * dz), w = wall(Math.atan2(dz, dx));
				if (d > w + 4) {
					continue;
				}
				boolean wet = pool(x + 0.5, z + 0.5, 0);
				int g = wet ? base : floor(x + 0.5, z + 0.5);
				for (int y = g; y <= base + height + 3; y++) {
					double rough = 2.1 * noise(x / 11.0, y / 8.0, z / 11.0) + 0.9 * noise(x / 4.5 + 40, y / 4.0, z / 4.5);
					if (d < w * dome((y - base) / (double) height) + rough) {
						air(x, y, z);
					}
				}
				if (wet) {
					double in = Math.hypot(x + .5 - poolX, z + .5 - poolZ) / poolR;
					int deep = 1 + (int) Math.round(3.2 * (1 - smooth(0.25, 1.0, in)));
					for (int k = 1; k <= deep; k++) {
						v.set(x, base - k, z, st(Blocks.WATER));
					}
					v.set(x, base - deep - 1, z, st(r.nextInt(11) == 0 ? MoonVillageBlocks.MOON_CRYSTAL : r.nextInt(3) == 0 ? SpaceBlocks.MOON_ROCK : SpaceBlocks.REGOLITH));
				}
			}
		}
	}

	/** The cave floor's feet height at a spot, as first made. */
	private int floor(double x, double z) {
		return base + (int) Math.round(rise(x, z));
	}

	/** The first free cell above whatever is there now, looking down from {@code from}. */
	private int ground(int x, int z, int from) {
		for (int y = from; y > base - 8; y--) {
			BlockState s = v.get(x, y, z);
			if (s == null || !s.isAir() && !VillageVolume.low(s)) {
				return y + 1;
			}
		}
		return base;
	}

	// ------------------------------------------------------------------ roads, paths, bridges

	/** A point of a way: where, and the walking height in half blocks. */
	private record P(double x, double z, double h) {
	}

	private enum Deck {
		/** Along the cave wall: planks over the drop, worn steps where it cuts into the rock. */
		ROAD,
		/** A trodden, paved path on the ground. */
		PATH,
		/** Planks and rope over open air. */
		BRIDGE,
		/** Cut into rock (the way in). */
		CUT
	}

	/** The cells the roads are made of, with their walking height, so a bridge lands on a road without breaking its steps. */
	private final Map<Long, Double> roadCells = new java.util.HashMap<>();

	private static final class Cell {
		double d = 99, side, h;
		int i;
	}

	/** Lays a way, {@code half} wide to each side. Every column takes the height of the nearest point of the way. */
	private void lay(List<P> way, double half, Deck kind) {
		Map<Long, Cell> cells = new java.util.LinkedHashMap<>();
		double reach = kind == Deck.ROAD ? half + 2.4 : half;
		for (int i = 0; i < way.size(); i++) {
			P p = way.get(i);
			int k = Mth.ceil(reach);
			for (int x = Mth.floor(p.x) - k; x <= Mth.floor(p.x) + k; x++) {
				for (int z = Mth.floor(p.z) - k; z <= Mth.floor(p.z) + k; z++) {
					double dx = x + 0.5 - p.x, dz = z + 0.5 - p.z, d = Math.sqrt(dx * dx + dz * dz);
					if (d > reach) {
						continue;
					}
					Cell c = cells.computeIfAbsent(BlockPos.asLong(x, 0, z), q -> new Cell());
					if (d < c.d) {
						c.d = d;
						c.h = p.h;
						c.i = i;
						double ox = p.x - C, oz = p.z - C;
						c.side = (dx * ox + dz * oz) / Math.max(1e-3, Math.hypot(ox, oz)); // + = toward the wall
					}
				}
			}
		}
		List<int[]> rails = new ArrayList<>();
		for (Map.Entry<Long, Cell> e : cells.entrySet()) {
			Cell c = e.getValue();
			int x = BlockPos.getX(e.getKey()), z = BlockPos.getZ(e.getKey()), y = feet(c.h), deck = y - 1;
			boolean odd = (Math.round(c.h) & 1) != 0;
			if (kind == Deck.ROAD && c.d > half && (c.side < half * 0.6 || !v.air(x, deck, z) || !v.air(x, y, z))) {
				continue; // beyond the road only the gap to the wall is filled in
			}
			if (kind == Deck.ROAD) {
				roadCells.put(e.getKey(), c.h);
			} else if (kind == Deck.BRIDGE) {
				Double road = roadCells.get(e.getKey());
				if (road != null && Math.abs(road - c.h) < 5) {
					for (int q = feet(road); q < feet(road) + 3; q++) {
						air(x, q, z); // the rail and any lamp give way
					}
					continue;
				}
			}
			boolean drop = v.air(x, deck - 1, z) && v.air(x, deck - 2, z), wet = water(x, deck, z) || water(x, deck - 1, z);
			boolean wood = kind == Deck.BRIDGE || kind == Deck.ROAD && drop || wet;
			for (int q = y; q < y + 4; q++) {
				air(x, q, z);
			}
			double pick = n3.getValue(x / 3.0, z / 3.0) + 0.5 * r.nextDouble();
			if (wood) {
				v.set(x, deck, z, slab(r.nextInt(26) == 0 ? SpaceBlocks.MOON_ROCK_SLAB : MoonVillageBlocks.MOONWOOD_SLAB, !odd)); // the odd mended board
			} else {
				v.set(x, deck, z, odd ? slab(pick > 0.2 ? SpaceBlocks.MOON_ROCK_BRICK_SLAB : pick > -0.2 ? SpaceBlocks.POLISHED_MOON_ROCK_SLAB : SpaceBlocks.MOON_ROCK_SLAB, false)
						: st(pick > 0.35 ? SpaceBlocks.MOON_ROCK_BRICKS : pick > 0.1 ? SpaceBlocks.POLISHED_MOON_ROCK : pick > -0.25 || kind == Deck.CUT ? SpaceBlocks.MOON_ROCK
								: SpaceBlocks.REGOLITH));
				fill(x, deck - 1, z);
			}
			boolean edge = kind == Deck.BRIDGE ? c.d > half - 1.02 : kind == Deck.ROAD && c.side < -(half - 1.02) && c.d <= half;
			// no rail where a bridge lands on a road
			if (edge && drop && !(kind == Deck.BRIDGE && (c.i < 4 || c.i > way.size() - 5))) {
				rails.add(new int[] { x, y, z });
			}
		}
		for (int[] q : rails) {
			if (v.air(q[0], q[1], q[2])) {
				v.set(q[0], q[1], q[2], st(MoonVillageBlocks.ROPE_RAIL));
			}
		}
	}

	/** Solid rock from y down to the ground (a few blocks at most). */
	private void fill(int x, int y, int z) {
		for (int k = 0; k < 6; k++) {
			BlockState s = v.get(x, y - k, z);
			if (s == null || !s.isAir() && !VillageVolume.low(s) && s.getFluidState().isEmpty() && !(s.getBlock() instanceof SlabBlock)) {
				return;
			}
			v.set(x, y - k, z, st(k == 0 ? SpaceBlocks.MOON_ROCK_BRICKS : SpaceBlocks.MOON_ROCK));
		}
	}

	/** A paved path over the ground from the plaza to a spot, rising at most half a block a step. */
	private void path(double x1, double z1, int y1, double half) {
		double x0 = plazaX + .5, z0 = plazaZ + .5, len = Math.max(1, Math.hypot(x1 - x0, z1 - z0));
		int n = (int) Math.ceil(len * 2);
		double bend = (r.nextDouble() - 0.5) * Math.min(7, len * 0.3), px = -(z1 - z0) / len, pz = (x1 - x0) / len;
		double[] xs = new double[n + 1], zs = new double[n + 1], h = new double[n + 1];
		double s = Math.max(SLOPE, Math.abs(2.0 * (y1 - plazaY)) / Math.max(1, n - 12) + 0.02);
		for (int i = 0; i <= n; i++) {
			double t = i / (double) n, b = bend * Math.sin(t * Math.PI);
			xs[i] = Mth.lerp(t, x0, x1) + px * b;
			zs[i] = Mth.lerp(t, z0, z1) + pz * b;
			h[i] = pool(xs[i], zs[i], 1) ? 2 * base + 1 : 2 * floor(xs[i], zs[i]);
			if (Math.hypot(xs[i] - x0, zs[i] - z0) < 5.5) {
				h[i] = 2 * plazaY;
			}
		}
		h[n] = 2 * y1;
		for (int i = n - 1; i >= 0; i--) {
			h[i] = Mth.clamp(h[i], h[i + 1] - s, h[i + 1] + s);
		}
		h[0] = 2 * plazaY;
		for (int i = 1; i <= n; i++) {
			h[i] = Mth.clamp(h[i], h[i - 1] - s, h[i - 1] + s);
		}
		List<P> way = new ArrayList<>();
		for (int i = 0; i <= n; i++) {
			if (Math.hypot(xs[i] - x0, zs[i] - z0) > 4.2) {
				way.add(new P(xs[i], zs[i], h[i]));
				if (i % 3 == 0) {
					taken.add(new double[] { xs[i], zs[i], half + 0.8 });
				}
			}
		}
		lay(way, half, Deck.PATH);
		// lamp posts, now on one side, now on the other
		for (int i = 8 + r.nextInt(6), side = r.nextBoolean() ? 1 : -1; i < way.size() - 4; i += 14 + r.nextInt(7), side = -side) {
			P p = way.get(i), q = way.get(i + 1);
			double l = Math.max(0.01, Math.hypot(q.x - p.x, q.z - p.z)), o = side * (half + 1.1);
			int x = Mth.floor(p.x - (q.z - p.z) / l * o), z = Mth.floor(p.z + (q.x - p.x) / l * o), y = ground(x, z, base + 9);
			if (bare(x, y, z) && !water(x, y - 1, z) && v.air(x, y + 1, z) && v.air(x, y + 2, z) && v.air(x, y + 3, z) && Math.abs(y - feet(p.h)) < 3) {
				v.set(x, y, z, st(MoonVillageBlocks.MOONWOOD_FENCE));
				v.set(x, y + 1, z, st(MoonVillageBlocks.MOONWOOD_FENCE));
				v.set(x, y + 2, z, lantern(r.nextInt(3) > 0, false));
			}
		}
	}

	/** A sagging rope bridge between two points. */
	private void bridge(P a, P b) {
		double len = Math.hypot(b.x - a.x, b.z - a.z);
		int n = (int) Math.ceil(len * 2);
		double sag = Math.min(6, len * 0.15); // half blocks
		List<P> way = new ArrayList<>();
		for (int i = 0; i <= n; i++) {
			double t = i / (double) n;
			way.add(new P(Mth.lerp(t, a.x, b.x), Mth.lerp(t, a.z, b.z), Mth.lerp(t, a.h, b.h) - sag * 4 * t * (1 - t)));
		}
		lay(way, 1.95, Deck.BRIDGE);
		// posts with lanterns at both ends
		double px = -(b.z - a.z) / len, pz = (b.x - a.x) / len;
		for (P e : List.of(way.get(Math.min(n, 6)), way.get(Math.max(0, n - 6)))) {
			for (int s = -1; s <= 1; s += 2) {
				int x = Mth.floor(e.x + px * s * 1.7), z = Mth.floor(e.z + pz * s * 1.7), y = feet(e.h);
				v.set(x, y, z, st(MoonVillageBlocks.MOONWOOD_FENCE));
				v.set(x, y + 1, z, st(MoonVillageBlocks.MOONWOOD_FENCE));
				v.set(x, y + 2, z, lantern(s > 0, false));
			}
		}
	}

	// ------------------------------------------------------------------ the way in

	private void entrance() {
		int ly = base + 17;
		double ex = Math.cos(entry), ez = Math.sin(entry), w = wallAt(entry, ly + 2);
		// the well behind the look-out, and the crack that comes down to its top from one side
		double wr = 6.2, wd = Math.min(w + 12.5, 50), wx = C + ex * wd, wz = C + ez * wd;
		int side = -dir;
		double tx = -ez * side, tz = ex * side;
		double endX = wx + tx * (wr - 2.6), endZ = wz + tz * (wr - 2.6);
		double startX = Mth.clamp(endX + tx * 30 + ex * 3, 6, SIZE - 6), startZ = Mth.clamp(endZ + tz * 30 + ez * 3, 6, SIZE - 6);
		double len = Math.hypot(startX - endX, startZ - endZ), ux = (endX - startX) / len, uz = (endZ - startZ) / len;
		int sy = surface.applyAsInt(Mth.floor(startX), Mth.floor(startZ)) + 1;
		mouth = new BlockPos(Mth.floor(startX), sy, Mth.floor(startZ));
		List<P> way = new ArrayList<>();
		int n = (int) Math.ceil(len * 2);
		double h = 2 * sy;
		for (int i = 0; i <= n; i++) {
			double t = i / (double) n, bend = 2.0 * Math.sin(t * TAU) * (1 - t);
			h = Math.max(2 * (ly + 5), h - (i < 3 ? 0 : 0.45));
			way.add(new P(Mth.lerp(t, startX, endX) - uz * bend, Mth.lerp(t, startZ, endZ) + ux * bend, h));
		}
		int topY = feet(h);
		// the crack itself: jagged, widest in the middle, open to the sky until the rock closes over its deep end
		for (int i = 0; i <= n; i++) {
			P p = way.get(i);
			double t = i / (double) n;
			double wide = 1.7 + 2.3 * Math.sin(Math.min(1, t * 1.2) * Math.PI) * (t < 0.8 ? 1 : 0.3) + 0.9 * n2.getValue(i / 3.0, 7.7);
			int bottom = feet(p.h);
			for (int x = Mth.floor(p.x) - 6; x <= Mth.floor(p.x) + 6; x++) {
				for (int z = Mth.floor(p.z) - 6; z <= Mth.floor(p.z) + 6; z++) {
					double dx = x + 0.5 - p.x, dz = z + 0.5 - p.z, along = Math.abs(dx * ux + dz * uz), off = Math.abs(dz * ux - dx * uz);
					if (along > 0.8) {
						continue;
					}
					int top = surface.applyAsInt(Mth.clamp(x, 0, SIZE - 1), Mth.clamp(z, 0, SIZE - 1)), roof = t > 0.84 ? bottom + 5 : top + 6;
					for (int y = bottom; y <= roof; y++) {
						double up = Math.min(1, (y - bottom) / (double) Math.max(1, top - bottom));
						if (off < Math.max(1.75, wide * (0.62 + 0.5 * up)) + 0.5 * noise(x / 3.0, y / 3.0, z / 3.0)) {
							air(x, y, z);
						}
					}
				}
			}
		}
		for (int x = Mth.floor(wx - 9); x <= wx + 9; x++) {
			for (int z = Mth.floor(wz - 9); z <= wz + 9; z++) {
				double d = Math.hypot(x + 0.5 - wx, z + 0.5 - wz);
				for (int y = ly; y <= topY + 6; y++) {
					double cap = y > topY + 3 ? (y - topY - 3) * 1.4 : 0;
					if (d < wr + 0.9 * noise(x / 4.0, y / 5.0, z / 4.0) - cap) {
						air(x, y, z);
					}
				}
			}
		}
		// the ramp down round the well's wall: half a turn at a time from the bottom up, since it passes over itself
		double a0 = Math.atan2(endZ - wz, endX - wx), ramp = wr - 1.6;
		List<P> spiral = new ArrayList<>();
		// level for 2 blocks at the top and 4 at the bottom, and just long enough to end at the tunnel
		double sweep = (12 + (h - 2 * ly) / SLOPE) * 0.5 / ramp, turn = Mth.positiveModulo(side * (a0 - entry - Math.PI), TAU);
		while (turn < sweep) {
			turn += TAU;
		}
		int steps = (int) Math.round(turn * ramp * 2);
		for (int i = 0; i <= steps; i++) {
			double hh = Mth.lerp(Mth.clamp((i - 4) / (double) (steps - 12), 0, 1), h, 2 * ly);
			double a = a0 - side * i * 0.5 / ramp;
			spiral.add(new P(wx + Math.cos(a) * ramp, wz + Math.sin(a) * ramp, hh));
		}
		int half = (int) Math.round(Math.PI * ramp / 0.5);
		for (int from = (spiral.size() - 1) / half * half; from >= 0; from -= half) {
			ledge(spiral, from, from + half, wx, wz, wr);
		}
		lay(way, 1.75, Deck.CUT);
		// the tunnel out to the look-out
		double lx = C + ex * (w - 2.2), lz = C + ez * (w - 2.2);
		List<P> out = new ArrayList<>();
		int m = (int) Math.ceil(Math.hypot(lx - wx, lz - wz) * 2);
		for (int i = 0; i <= m; i++) {
			double t = i / (double) m;
			P p = new P(Mth.lerp(t, wx, lx), Mth.lerp(t, wz, lz), 2 * ly);
			out.add(p);
			for (int x = Mth.floor(p.x) - 4; x <= p.x + 4; x++) {
				for (int z = Mth.floor(p.z) - 4; z <= p.z + 4; z++) {
					double d = Math.hypot(x + 0.5 - p.x, z + 0.5 - p.z);
					for (int y = ly; y < ly + 5 && t > 0.35; y++) {
						if (d * d / 7.5 + (y - ly) * (y - ly) / 22.0 < 1 + 0.25 * noise(x / 3.0, y / 3.0, z / 3.0)) {
							air(x, y, z);
						}
					}
				}
			}
		}
		lay(out, 2.1, Deck.CUT);
		lookout = new BlockPos(Mth.floor(lx), ly, Mth.floor(lz));
		for (int y = ly + 3; y < topY + 2; y += 3) {
			double a = r.nextDouble() * TAU;
			for (int q = 0; q < 2; q++, a += 2.6) {
				for (double d = wr - 1; d < wr + 3; d += 0.5) {
					int x = Mth.floor(wx + Math.cos(a) * d), z = Mth.floor(wz + Math.sin(a) * d);
					if (v.get(x, y, z) == null) {
						v.set(x, y, z, st(MoonVillageBlocks.MOON_CRYSTAL));
						break;
					}
				}
			}
		}
		for (int k = 0; k < 9; k++) {
			int x = Mth.floor(wx - 1.5 + r.nextInt(4)), z = Mth.floor(wz - 1.5 + r.nextInt(4));
			if (v.air(x, ly, z) && v.full(x, ly - 1, z) && r.nextBoolean()) {
				v.set(x, ly - 1, z, st(MoonVillageBlocks.MOONMOSS));
				v.set(x, ly, z, st(k % 3 == 0 ? MoonVillageBlocks.AIR_BLOOM : MoonVillageBlocks.MOONGLOW_MUSHROOM));
			}
		}
		// lamps in little niches all the way down, a hand above the ledge
		for (int i = 5; i < spiral.size() - 3; i += 10 + r.nextInt(4)) {
			P p = spiral.get(i);
			double a = Math.atan2(p.z - wz, p.x - wx);
			int y = feet(p.h) + 2;
			for (double d = wr - 1; d < wr + 4; d += 0.4) {
				int x = Mth.floor(wx + Math.cos(a) * d), z = Mth.floor(wz + Math.sin(a) * d);
				if (v.get(x, y, z) == null) {
					if (v.get(x, y - 1, z) == null) {
						v.set(x, y, z, lantern(true, false));
					}
					break;
				}
			}
		}
		hang(Mth.floor(wx), Mth.floor(wz), topY + 4, 5, false);
		crackGlow(way, ux, uz);
		for (int x = 0; x < SIZE; x++) {
			for (int z = 0; z < SIZE; z++) {
				BlockState s = v.get(x, veil, z);
				if (s != null && (s.isAir() || VillageVolume.low(s))) {
					v.set(x, veil, z, st(MoonVillageBlocks.AIR_VEIL));
				}
			}
		}
	}

	/** Points from .. to of the well's ramp: a rock ledge along the wall. */
	private void ledge(List<P> ramp, int from, int to, double wx, double wz, double wr) {
		Map<Long, double[]> cells = new HashMap<>();
		for (int i = Math.max(0, from - 8); i < Math.min(ramp.size(), to + 8); i++) {
			P p = ramp.get(i);
			for (int x = Mth.floor(p.x) - 3; x <= p.x + 3; x++) {
				for (int z = Mth.floor(p.z) - 3; z <= p.z + 3; z++) {
					double d = Math.hypot(x + 0.5 - p.x, z + 0.5 - p.z), c = Math.hypot(x + 0.5 - wx, z + 0.5 - wz);
					long k = BlockPos.asLong(x, 0, z);
					if (c >= wr - 3.2 && c <= wr + 0.6 && d < 2.6 && (!cells.containsKey(k) || d < cells.get(k)[0])) {
						cells.put(k, new double[] { d, p.h, i });
					}
				}
			}
		}
		for (Map.Entry<Long, double[]> e : cells.entrySet()) {
			if (e.getValue()[2] < from || e.getValue()[2] >= to) {
				continue; // the next stretch's
			}
			int x = BlockPos.getX(e.getKey()), z = BlockPos.getZ(e.getKey()), y = feet(e.getValue()[1]);
			for (int q = y; q < y + 4; q++) {
				air(x, q, z);
			}
			boolean odd = (Math.round(e.getValue()[1]) & 1) != 0;
			int pick = Math.floorMod(x * 31 + z * 17 + y * 7, 6);
			v.set(x, y - 1, z, odd ? slab(pick < 2 ? SpaceBlocks.POLISHED_MOON_ROCK_SLAB : SpaceBlocks.MOON_ROCK_SLAB, false)
					: st(pick == 0 ? SpaceBlocks.MOON_ROCK_BRICKS : SpaceBlocks.MOON_ROCK));
			if (odd) {
				v.set(x, y - 2, z, st(SpaceBlocks.MOON_ROCK));
			}
		}
	}

	/** Crystals down the crack's sides, thin glowing splits running out from it over the ground, and two lamp posts. */
	private void crackGlow(List<P> way, double ux, double uz) {
		for (int i = 6; i < way.size(); i += 2) {
			P p = way.get(i);
			for (int s = -1; s <= 1; s += 2) {
				for (int times = 0; times < 2; times++) {
					int y = feet(p.h) + 1 + r.nextInt(6);
					for (int o = 1; o < 8; o++) {
						int x = Mth.floor(p.x - uz * s * o), z = Mth.floor(p.z + ux * s * o);
						if (y >= surface.applyAsInt(Mth.clamp(x, 0, SIZE - 1), Mth.clamp(z, 0, SIZE - 1))) {
							break;
						}
						if (v.get(x, y, z) == null) {
							if (r.nextInt(5) < 3) {
								v.set(x, y, z, st(MoonVillageBlocks.MOON_CRYSTAL));
								Direction f = Direction.getNearest(uz * s, 0, -ux * s);
								if (v.air(x + f.getStepX(), y, z + f.getStepZ()) && r.nextBoolean()) {
									v.set(x + f.getStepX(), y, z + f.getStepZ(), cluster(f));
								}
							}
							break;
						}
					}
				}
			}
		}
		for (int k = 0; k < 20; k++) {
			P p = way.get(3 + r.nextInt(way.size() * 3 / 4));
			int s = k % 2 == 0 ? 1 : -1, far = 9 + r.nextInt(14);
			double a = Math.atan2(ux * s, -uz * s) + (r.nextDouble() - 0.5) * 1.3, x = p.x, z = p.z;
			for (int i = 0; i < far * 2; i++) {
				a += (r.nextDouble() - 0.5) * 0.7;
				x += Math.cos(a) * 0.5;
				z += Math.sin(a) * 0.5;
				int bx = Mth.floor(x), bz = Mth.floor(z);
				if (bx < 2 || bz < 2 || bx > SIZE - 3 || bz > SIZE - 3) {
					break;
				}
				int top = surface.applyAsInt(bx, bz);
				if (v.get(bx, top, bz) == null && i > 4) {
					boolean thin = i > far * 1.4;
					air(bx, top, bz);
					if (!thin) {
						air(bx, top - 1, bz);
					}
					v.set(bx, thin ? top - 1 : top - 2, bz, st(r.nextInt(9) == 0 ? SpaceBlocks.MOON_ROCK : MoonVillageBlocks.MOON_CRYSTAL));
				}
			}
		}
		// crystal shards leaning out of the rims, so the crack can be seen from far off
		for (int k = 0; k < 13; k++) {
			P q = way.get(8 + r.nextInt(way.size() * 3 / 4 - 8));
			int s = k % 2 == 0 ? 1 : -1;
			double off = 4.8 + r.nextDouble() * 3, x = q.x - uz * s * off, z = q.z + ux * s * off, lean = 0.2 + r.nextDouble() * 0.4;
			int tall = 2 + r.nextInt(r.nextInt(3) == 0 ? 7 : 4), gx = Mth.floor(x), gz = Mth.floor(z);
			if (gx < 4 || gz < 4 || gx > SIZE - 5 || gz > SIZE - 5 || v.get(gx, surface.applyAsInt(gx, gz), gz) != null) {
				continue;
			}
			int top = surface.applyAsInt(gx, gz);
			for (int i = -1; i <= tall; i++) {
				double sx = x - uz * s * lean * i, sz = z + ux * s * lean * i, fat = tall > 4 ? 1.15 * (1 - i / (tall + 1.0)) : 0;
				for (int dx = -1; dx <= 1; dx++) {
					for (int dz = -1; dz <= 1; dz++) {
						int bx = Mth.floor(sx) + dx, bz = Mth.floor(sz) + dz;
						if ((dx == 0 && dz == 0 || Math.hypot(dx, dz) < fat) && bx > 1 && bz > 1 && bx < SIZE - 2 && bz < SIZE - 2) {
							v.set(bx, top + i, bz, st(MoonVillageBlocks.MOON_CRYSTAL));
						}
					}
				}
				if (i == tall) {
					v.set(Mth.floor(sx), top + i + 1, Mth.floor(sz), cluster(Direction.UP));
				}
			}
		}
		P p = way.get(0);
		for (int s = -1; s <= 1; s += 2) {
			int x = Mth.floor(p.x - uz * s * 3.2), z = Mth.floor(p.z + ux * s * 3.2), top = surface.applyAsInt(x, z), tall = s > 0 ? 3 : 2;
			v.set(x, top, z, st(SpaceBlocks.MOON_ROCK_BRICKS));
			for (int k = 1; k <= tall; k++) {
				v.set(x, top + k, z, st(MoonVillageBlocks.MOONWOOD_FENCE));
			}
			v.set(x, top + tall + 1, z, lantern(s > 0, false));
		}
	}

	// ------------------------------------------------------------------ the village

	/** The Hearth: a paved round by the pool, on the side with the most room. */
	private void plaza() {
		double best = -1, at = 0;
		for (int i = 0; i < 16; i++) {
			double a = i * TAU / 16, s = wall(a) + r.nextDouble() * 4;
			if (s > best) {
				best = s;
				at = a;
			}
		}
		plazaX = Mth.floor(poolX + Math.cos(at) * (poolR + 7));
		plazaZ = Mth.floor(poolZ + Math.sin(at) * (poolR + 7));
		plazaY = floor(plazaX, plazaZ);
		for (int x = plazaX - 6; x <= plazaX + 6; x++) {
			for (int z = plazaZ - 6; z <= plazaZ + 6; z++) {
				double d = Math.hypot(x - plazaX, z - plazaZ);
				if (d > 5.3 + 0.5 * n2.getValue(x / 2.0, z / 2.0)) {
					continue;
				}
				for (int y = plazaY; y < plazaY + 5; y++) {
					air(x, y, z);
				}
				v.set(x, plazaY - 1, z, st(d < 1.5 || Math.round(d) == 4 ? SpaceBlocks.POLISHED_MOON_ROCK : r.nextInt(5) == 0 ? SpaceBlocks.MOON_ROCK : SpaceBlocks.MOON_ROCK_BRICKS));
				fill(x, plazaY - 2, z);
			}
		}
		heart = new BlockPos(plazaX, plazaY + 1, plazaZ);
		v.set(plazaX, plazaY, plazaZ, st(SpaceBlocks.POLISHED_MOON_ROCK));
		v.set(plazaX, plazaY + 1, plazaZ, st(MoonVillageBlocks.VILLAGE_HEART));
		for (int i = 0; i < 8; i++) {
			double a = i * TAU / 8 + 0.2;
			int x = Mth.floor(plazaX + 0.5 + Math.cos(a) * 3.1), z = Mth.floor(plazaZ + 0.5 + Math.sin(a) * 3.1);
			if (i % 4 != 3) { // two gaps to walk in by
				v.set(x, plazaY, z, st(rug()));
				spot(VillagePlan.Use.SIT, x, plazaY, z, yaw(plazaX - x, plazaZ - z));
			}
		}
		taken.add(new double[] { plazaX, plazaZ, 6.5 });
	}

	private void spot(VillagePlan.Use use, int x, int y, int z, float yaw) {
		plan.spots.add(new VillagePlan.Spot(use, new BlockPos(x, y, z), yaw));
	}

	/** A road along the cave wall from {@code a0} at walking height {@code y0} down to the ground, with level landings for homes. */
	private List<P> road(double a0, int y0, int way, double firstLanding, double gap, int homes, List<Integer> landings) {
		List<P> out = new ArrayList<>();
		double a = a0, h = 2 * y0, s = 0, next = firstLanding;
		int done = 0;
		for (int i = 0; i < 400; i++) {
			double rr = wallAt(a, h / 2 + 1) - 1.9, x = C + Math.cos(a) * rr, z = C + Math.sin(a) * rr, g = 2 * floor(x, z);
			out.add(new P(x, z, h));
			if (h <= g) {
				break;
			}
			if (done < homes && s >= next && landings.size() == done) {
				landings.add(i);
			}
			boolean flat = s < 3 || done < homes && s > next - 2 && s < next + 2;
			if (s >= next + 2) {
				done++;
				next += gap;
			}
			if (!flat) {
				h = Math.max(g, h - SLOPE);
			}
			s += 0.5;
			a += way * 0.5 / rr;
		}
		return out;
	}

	private void village() {
		int ly = lookout.getY();
		// road A: from the look-out down to the ground. Road B: the far side, up to a high landing
		List<Integer> homesA = new ArrayList<>(), homesB = new ArrayList<>();
		List<P> roadA = road(entry, ly, dir, 10.5, 11, 3, homesA);
		List<P> roadB = road(entry + dir * (4.45 + r.nextDouble() * 0.2), ly - 1 + r.nextInt(3), -dir, 4, 10.5, 3, homesB);
		lay(roadA, 1.9, Deck.ROAD);
		lay(roadB, 1.9, Deck.ROAD);
		props(roadA);
		props(roadB);
		int style = r.nextInt(STYLES);
		for (int i : homesA) {
			home(roadA.get(i), style++);
		}
		for (int i : homesB) {
			home(roadB.get(i), style++);
		}
		// bridges: the look-out to the far landing, and a lower one between the roads
		bridge(roadA.get(2), roadB.get(0));
		P lowA = null, lowB = null;
		double best = 99;
		for (int i = 18; i < roadA.size() - 6; i++) {
			for (int j = 14; j < roadB.size() - 6; j++) {
				P p = roadA.get(i), q = roadB.get(j);
				double len = Math.hypot(p.x - q.x, p.z - q.z), dh = Math.abs(p.h - q.h), score = dh + Math.abs(len - 34) * 0.1;
				if (p.h > 2 * base + 21 && q.h > 2 * base + 21 && dh <= 4 && len > 18 && score < best && away(homesA, i) && away(homesB, j)) {
					best = score;
					lowA = p;
					lowB = q;
				}
			}
		}
		if (lowA != null) {
			bridge(lowA, lowB);
		}
		// the ground: paths to the roads' feet, then the carved rooms between them
		P footA = roadA.get(roadA.size() - 1), footB = roadB.get(roadB.size() - 1);
		path(footA.x, footA.z, (int) Math.round(footA.h / 2), 1.5);
		path(footB.x, footB.z, (int) Math.round(footB.h / 2), 1.5);
		double from = rel(footA), free = Math.max(0.5, rel(footB) - from);
		smithy(entry + dir * (from + free * 0.26));
		hall(entry + dir * (from + free * 0.72));
		farm(entry + dir * 5.4);
		mine(entry + dir * 4.35);
		garden();
		huts();
		stalls();
		greenery();
		roof();
		shell();
		people();
		connect();
		for (int dy : new int[] { 0, -1, 1 }) {
			if (v.stand(lookout.getX(), ly + dy, lookout.getZ()) != VillageVolume.NO) {
				lookout = lookout.atY(ly + dy);
				break;
			}
		}
	}

	private static boolean away(List<Integer> homes, int i) {
		return homes.stream().noneMatch(h -> Math.abs(h - i) < 5);
	}

	/** The angle from the entrance to a point, the way road A goes round (0..2 pi). */
	private double rel(P p) {
		double a = (Math.atan2(p.z - C, p.x - C) - entry) * dir;
		return ((a % TAU) + TAU) % TAU;
	}

	/** Struts under the planks and lamps along a road. */
	private void props(List<P> road) {
		for (int i = 8; i < road.size() - 8; i += 11) {
			P p = road.get(i);
			double ol = Math.hypot(p.x - C, p.z - C), ox = (p.x - C) / ol, oz = (p.z - C) / ol;
			int y = feet(p.h) - 2;
			for (int k = 0; k < 6; k++) {
				int x = Mth.floor(p.x + ox * (k * 0.8 - 1)), z = Mth.floor(p.z + oz * (k * 0.8 - 1));
				if (!v.air(x, y - k, z)) {
					break;
				}
				v.set(x, y - k, z, st(MoonVillageBlocks.MOONWOOD_STEM));
			}
			for (double o = 1.0; o < 2.4; o += 0.3) {
				int x = Mth.floor(p.x - ox * o), z = Mth.floor(p.z - oz * o);
				if (is(x, y + 2, z, MoonVillageBlocks.ROPE_RAIL)) {
					v.set(x, y + 2, z, st(MoonVillageBlocks.MOONWOOD_FENCE));
					v.set(x, y + 3, z, lantern(i % 2 == 0, false));
					break;
				}
			}
		}
	}

	/** A round home in the wall beside a road. */
	private void home(P at, int style) {
		double a = Math.atan2(at.z - C, at.x - C), rr = 3.7 + r.nextDouble() * 0.9, d = Math.hypot(at.x - C, at.z - C) + 1.9 + rr + 0.7;
		int y = (int) Math.round(at.h / 2);
		double cx = C + Math.cos(a) * d, cz = C + Math.sin(a) * d;
		pod(cx, y, cz, rr, a + Math.PI, style, true);
		if (r.nextInt(3) == 0 && d + rr + 7 < C - 4) {
			// a back room, added later
			double b = a + (r.nextDouble() - 0.5) * 0.9, q = rr + 3.4, bx = cx + Math.cos(b) * q, bz = cz + Math.sin(b) * q;
			room(bx, y, bz, 2.7, style + 1);
			tunnel(cx + Math.cos(b) * (rr - 1), cz + Math.sin(b) * (rr - 1), bx, bz, y, 1.0, 3);
			furnish(bx, y, bz, 2.7, b + Math.PI, false);
		}
	}

	private static Block lining(int style, int x, int y, int z, int floorY) {
		if (y < floorY) {
			return SpaceBlocks.POLISHED_MOON_ROCK;
		}
		return switch (style % STYLES) {
			case 0 -> y == floorY ? SpaceBlocks.MOON_ROCK_BRICKS : MoonVillageBlocks.MOON_PLASTER;
			case 1 -> y > floorY + 2 ? MoonVillageBlocks.MOON_PLASTER : (x * 7 + y * 13 + z * 5) % 9 == 0 ? SpaceBlocks.MOON_ROCK : SpaceBlocks.MOON_ROCK_BRICKS;
			default -> y == floorY + 3 ? MoonVillageBlocks.MOONWOOD_STEM : y > floorY + 3 ? MoonVillageBlocks.MOONWOOD_PLANKS : MoonVillageBlocks.MOON_PLASTER;
		};
	}

	/** Hollows a round room out of rock or open cave, with a lined wall. */
	private void room(double cx, int y, double cz, double rr, int style) {
		double yc = y + 1.1, rv = rr * 0.92, so = rr + 1.25, sv = rv + 1.25;
		int k = Mth.ceil(rr + 2);
		for (int x = Mth.floor(cx) - k; x <= cx + k; x++) {
			for (int z = Mth.floor(cz) - k; z <= cz + k; z++) {
				for (int q = y - 3; q <= y + k + 1; q++) {
					double dx = x + 0.5 - cx, dz = z + 0.5 - cz, dy = q + 0.5 - yc, h2 = dx * dx + dz * dz;
					if (q >= y && h2 / (rr * rr) + dy * dy / (rv * rv) < 1) {
						air(x, q, z);
					} else if (q == y - 1 && h2 < (rr + 0.3) * (rr + 0.3)) {
						v.set(x, q, z, st(style % 2 == 0 ? MoonVillageBlocks.MOONWOOD_PLANKS : SpaceBlocks.POLISHED_MOON_ROCK));
					} else if (h2 / (so * so) + dy * dy / (sv * sv) < 1 && (q >= y || v.air(x, q, z))) {
						v.set(x, q, z, st(lining(style, x, q, z, y)));
					}
				}
			}
		}
	}

	/** A level passage between two points. */
	private void tunnel(double x0, double z0, double x1, double z1, int y, double half, int tall) {
		double len = Math.max(0.1, Math.hypot(x1 - x0, z1 - z0));
		for (double s = 0; s <= len; s += 0.4) {
			double px = Mth.lerp(s / len, x0, x1), pz = Mth.lerp(s / len, z0, z1);
			for (int x = Mth.floor(px - half - 1); x <= px + half + 1; x++) {
				for (int z = Mth.floor(pz - half - 1); z <= pz + half + 1; z++) {
					if (Math.hypot(x + 0.5 - px, z + 0.5 - pz) >= half) {
						continue;
					}
					for (int q = y; q < y + tall; q++) {
						air(x, q, z);
					}
					if (v.get(x, y - 1, z) == null || !v.full(x, y - 1, z)) {
						v.set(x, y - 1, z, st(r.nextInt(4) == 0 ? SpaceBlocks.MOON_ROCK_BRICKS : SpaceBlocks.MOON_ROCK));
					}
				}
			}
		}
	}

	/** A whole home: the room, a framed doorway facing {@code door}, round windows, and the furniture. */
	private void pod(double cx, int y, double cz, double rr, double door, int style, boolean inWall) {
		room(cx, y, cz, rr, style);
		double ux = Math.cos(door), uz = Math.sin(door);
		int k = Mth.ceil(rr + 4);
		for (int x = Mth.floor(cx) - k; x <= cx + k; x++) {
			for (int z = Mth.floor(cz) - k; z <= cz + k; z++) {
				double dx = x + 0.5 - cx, dz = z + 0.5 - cz, t = dx * ux + dz * uz, off = Math.abs(dz * ux - dx * uz);
				if (t < rr * 0.55 || t > rr + 2.6 || off > 2.1) {
					continue;
				}
				for (int q = y; q < y + 4; q++) {
					BlockState was = v.get(x, q, z);
					if (off < 1.05 && q < y + 3) {
						air(x, q, z);
					} else if (was != null && was.isSolidRender(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, BlockPos.ZERO) && t < rr + 1.6) {
						v.set(x, q, z, st(q == y + 3 ? MoonVillageBlocks.MOONWOOD_PLANKS : MoonVillageBlocks.MOONWOOD_STEM));
					}
				}
				if (off < 1.05 && !v.full(x, y - 1, z)) {
					v.set(x, y - 1, z, st(MoonVillageBlocks.MOONWOOD_PLANKS));
				}
			}
		}
		// little panes that show the light inside
		for (double o : inWall ? new double[] { -0.82, 0.82 } : new double[] { -1.05, 1.05, Math.PI }) {
			double wx = Math.cos(door + o), wz = Math.sin(door + o);
			for (int q = y + 1; q <= y + 2; q++) {
				if (!v.air(Mth.floor(cx + wx * (rr + 2.6)), q, Mth.floor(cz + wz * (rr + 2.6)))) {
					continue;
				}
				for (double t = rr - 0.6; t < rr + 1.8; t += 0.4) {
					int x = Mth.floor(cx + wx * t), z = Mth.floor(cz + wz * t);
					if (v.get(x, q, z) != null && !v.air(x, q, z)) {
						v.set(x, q, z, st(Blocks.OCHRE_FROGLIGHT));
					}
				}
			}
		}
		furnish(cx, y, cz, rr, door, true);
		int jx = Mth.floor(cx + ux * (rr + 1.7) - uz * 1.8), jz = Mth.floor(cz + uz * (rr + 1.7) + ux * 1.8);
		if (bare(jx, y, jz)) {
			v.set(jx, y, jz, jar(r.nextInt(3)));
		}
		taken.add(new double[] { cx, cz, rr + 2 });
	}

	private boolean bare(int x, int y, int z) {
		return v.air(x, y, z) && v.full(x, y - 1, z);
	}

	/** Mats, a rug to sit on, jars, a worktable, strings of mushrooms and a warm lamp. */
	private void furnish(double cx, int y, double cz, double rr, double door, boolean rich) {
		int mx = Mth.floor(cx), mz = Mth.floor(cz);
		double ux = Math.cos(door), uz = Math.sin(door);
		List<int[]> cells = new ArrayList<>();
		for (int x = mx - 5; x <= mx + 5; x++) {
			for (int z = mz - 5; z <= mz + 5; z++) {
				double dx = x + 0.5 - cx, dz = z + 0.5 - cz, t = dx * ux + dz * uz, off = Math.abs(dz * ux - dx * uz);
				if (bare(x, y, z) && Math.hypot(dx, dz) < rr + 0.3 && !(t > -0.6 && off < 1.3)) {
					cells.add(new int[] { x, z });
				}
			}
		}
		Block rug = rug(), rug2 = rug();
		cells.sort(Comparator.comparingDouble(c -> -Math.hypot(c[0] + .5 - cx, c[1] + .5 - cz)));
		int mats = 0, want = rich ? 2 + r.nextInt(2) : 2;
		for (int[] c : cells) {
			if (mats >= want) {
				break;
			}
			for (Direction d : Direction.Plane.HORIZONTAL.shuffledCopy(r)) {
				int fx = c[0] - d.getStepX(), fz = c[1] - d.getStepZ();
				double t = (fx + .5 - cx) * ux + (fz + .5 - cz) * uz, off = Math.abs((fz + .5 - cz) * ux - (fx + .5 - cx) * uz);
				if (!bare(c[0], y, c[1]) || !bare(fx, y, fz) || t > 0 && off < 1.2 || Math.hypot(fx + .5 - cx, fz + .5 - cz) < 1.3) {
					continue;
				}
				BlockState mat = st(MoonVillageBlocks.SLEEPING_MAT).setValue(HorizontalDirectionalBlock.FACING, d);
				v.set(c[0], y, c[1], mat.setValue(SleepingMatBlock.HEAD, true));
				v.set(fx, y, fz, mat);
				spot(VillagePlan.Use.BED, fx, y, fz, d.toYRot());
				mats++;
				break;
			}
		}
		// the edge of the room fills up with things
		BlockState[] kit = { jar(0), st(Blocks.LOOM), jar(1), barrel(), jar(2), st(MoonVillageBlocks.MOONWOOD_FENCE), st(MoonVillageBlocks.WEAVE_OCHRE), st(Blocks.CAULDRON) };
		int things = rich ? 5 : 2, at = r.nextInt(kit.length);
		for (int[] c : cells) {
			if (things == 0) {
				break;
			}
			if (Math.hypot(c[0] + .5 - cx, c[1] + .5 - cz) < rr - 1.5 || !bare(c[0], y, c[1]) || r.nextInt(3) == 0 || footOfMat(c[0], y, c[1])) {
				continue;
			}
			BlockState s = kit[at++ % kit.length];
			v.set(c[0], y, c[1], s);
			if (s.is(Blocks.BARREL) && rich) {
				chests.add(new BlockPos(c[0], y, c[1]));
			}
			if (s.is(MoonVillageBlocks.MOONWOOD_FENCE) && v.air(c[0], y + 1, c[1])) {
				v.set(c[0], y + 1, c[1], st(rug)); // a small table with a cloth
			}
			things--;
		}
		for (int x = mx - 1; x <= mx + 1; x++) {
			for (int z = mz - 1; z <= mz + 1; z++) {
				if (bare(x, y, z)) {
					v.set(x, y, z, st((x + z - mx - mz) % 2 == 0 ? rug : rug2));
				}
			}
		}
		if (rich && v.get(mx, y, mz) != null && v.get(mx, y, mz).getBlock() instanceof CarpetBlock) {
			spot(VillagePlan.Use.SIT, mx, y, mz, yaw(ux, uz));
		}
		for (int i = 0; i < (rich ? 5 : 2); i++) {
			int x = i == 0 ? mx : mx - 2 + r.nextInt(5), z = i == 0 ? mz : mz - 2 + r.nextInt(5), q = y + 1;
			while (q < y + 8 && v.air(x, q + 1, z)) {
				q++;
			}
			if (q >= y + (i == 0 ? 2 : 3) && v.air(x, q, z) && v.full(x, q + 1, z)) {
				v.set(x, q, z, i == 0 ? lantern(true, true) : st(MoonVillageBlocks.DRYING_MUSHROOMS));
			}
		}
	}

	private boolean footOfMat(int x, int y, int z) {
		for (Direction d : Direction.Plane.HORIZONTAL) {
			BlockState s = v.get(x + d.getStepX(), y, z + d.getStepZ());
			if (s != null && s.getBlock() instanceof SleepingMatBlock && !s.getValue(SleepingMatBlock.HEAD)) {
				return true;
			}
		}
		return false;
	}

	/** Opens a rough chamber: half an ellipsoid with a flat floor at {@code y}. */
	private void chamber(double cx, int y, double cz, double rx, double rz, double ry, double turn) {
		double ca = Math.cos(turn), sa = Math.sin(turn);
		int k = Mth.ceil(Math.max(rx, rz) + 2);
		for (int x = Math.max(3, Mth.floor(cx) - k); x <= Math.min(SIZE - 4, cx + k); x++) {
			for (int z = Math.max(3, Mth.floor(cz) - k); z <= Math.min(SIZE - 4, cz + k); z++) {
				double dx = x + 0.5 - cx, dz = z + 0.5 - cz, u = dx * ca + dz * sa, w = dz * ca - dx * sa;
				for (int q = y; q <= y + ry + 2; q++) {
					if (u * u / (rx * rx) + w * w / (rz * rz) + (q - y) * (q - y) / (ry * ry) < 1 + 0.3 * noise(x / 5.0, q / 4.0, z / 5.0)) {
						air(x, q, z);
					}
				}
			}
		}
	}

	private double[] along(double a, double d) {
		return new double[] { C + Math.cos(a) * d, C + Math.sin(a) * d };
	}

	/** The ground's feet height where a room opens off the cave at angle {@code a}. */
	private int doorstep(double a) {
		double[] p = along(a, wallAt(a, base + 7) - 3);
		return floor(p[0], p[1]);
	}

	private void paved(double cx, int y, double cz, double rr) {
		for (int x = Mth.floor(cx - rr); x <= cx + rr; x++) {
			for (int z = Mth.floor(cz - rr); z <= cz + rr; z++) {
				if (Math.hypot(x + .5 - cx, z + .5 - cz) < rr && v.air(x, y, z)) {
					int k = r.nextInt(6);
					v.set(x, y - 1, z, st(k == 0 ? SpaceBlocks.REGOLITH : k < 3 ? SpaceBlocks.MOON_ROCK : k == 3 ? SpaceBlocks.POLISHED_MOON_ROCK : SpaceBlocks.MOON_ROCK_BRICKS));
					fill(x, y - 2, z);
				}
			}
		}
	}

	/** The open-fronted smithy: a lava forge under a hood in a round niche. */
	private void smithy(double a) {
		int y = doorstep(a);
		double w = wallAt(a, y + 2), ox = Math.cos(a), oz = Math.sin(a);
		double[] c = along(a, w + 2.6), in = along(a, w - 3);
		path(in[0], in[1], y, 1.5);
		chamber(c[0], y, c[1], 5.4, 5.0, 5.4, a);
		tunnel(in[0], in[1], c[0], c[1], y, 1.6, 4);
		paved(c[0], y, c[1], 5.6);
		int bx = Mth.floor(c[0] + ox * 3.2), bz = Mth.floor(c[1] + oz * 3.2);
		for (int x = bx - 2; x <= bx + 2; x++) {
			for (int z = bz - 2; z <= bz + 2; z++) {
				double q = Math.hypot(x - bx, z - bz);
				if (q < 1.6) {
					v.set(x, y - 1, z, st(SpaceBlocks.MOON_ROCK_BRICKS));
					v.set(x, y, z, st(q < 0.5 ? Blocks.LAVA : SpaceBlocks.MOON_ROCK_BRICKS));
					air(x, y + 1, z);
					air(x, y + 2, z);
					for (int k = y + 3; k < y + 9; k++) { // the hood
						if (q > 0.5 && q < 1.1 && v.air(x, k, z)) {
							v.set(x, k, z, st(Blocks.DEEPSLATE_TILES));
						}
					}
				}
			}
		}
		Block[] tools = { Blocks.ANVIL, Blocks.SMITHING_TABLE, Blocks.GRINDSTONE, Blocks.BLAST_FURNACE, Blocks.BARREL };
		double[] where = { -0.75, -1.45, 1.0, 1.6, 2.2 };
		for (int i = 0; i < tools.length; i++) {
			double b = a + where[i], q = i == 0 ? 2.6 : 4.0;
			int x = Mth.floor(c[0] + Math.cos(b) * q), z = Mth.floor(c[1] + Math.sin(b) * q);
			if (!bare(x, y, z)) {
				continue;
			}
			BlockState s = i == 4 ? barrel() : st(tools[i]);
			if (s.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
				s = s.setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.getNearest(c[0] - x, 0, c[1] - z));
			}
			if (s.hasProperty(BlockStateProperties.ATTACH_FACE)) {
				s = s.setValue(BlockStateProperties.ATTACH_FACE, AttachFace.FLOOR);
			}
			if (s.hasProperty(BlockStateProperties.LIT)) {
				s = s.setValue(BlockStateProperties.LIT, true);
			}
			v.set(x, y, z, s);
			if (i == 4) {
				chests.add(new BlockPos(x, y, z));
			} else {
				int sx = Mth.floor(c[0] + Math.cos(b) * (q - 1.5)), sz = Mth.floor(c[1] + Math.sin(b) * (q - 1.5));
				spot(VillagePlan.Use.SMITH, sx, y, sz, yaw(x - sx, z - sz));
			}
		}
		taken.add(new double[] { c[0], c[1], 6.5 });
	}

	/** The Elder's hall: three flat walls with the paintings, the biggest straight ahead. */
	private void hall(double a) {
		int y = doorstep(a);
		double w = wallAt(a, y + 2);
		Direction f = Direction.getNearest(Math.cos(a), 0, Math.sin(a)), side = f.getClockWise();
		double[] c = along(a, w + 8.5), in = along(a, w - 3);
		int cx = Mth.floor(c[0]), cz = Mth.floor(c[1]);
		path(in[0], in[1], y, 1.5);
		chamber(cx + .5, y, cz + .5, 9, 9, 7.5, 0);
		for (int u = -10; u <= 10; u++) {
			for (int t = -10; t <= 10; t++) {
				int x = cx + f.getStepX() * u + side.getStepX() * t, z = cz + f.getStepZ() * u + side.getStepZ() * t, far = Math.abs(t);
				if (u >= 6 && far <= 6 || far >= 6 && u >= -3) {
					boolean face = u == 6 && far <= 6 || far == 6;
					for (int q = y; q < y + 10; q++) {
						if (v.get(x, q, z) != null || face && q < y + 6) {
							v.set(x, q, z, st(!face ? SpaceBlocks.MOON_ROCK : q == y || q == y + 5 ? SpaceBlocks.MOON_ROCK_BRICKS : MoonVillageBlocks.MOON_PLASTER));
						}
					}
				} else if (u <= 5 && u >= -3) {
					for (int q = y; q < y + 6; q++) {
						air(x, q, z);
					}
				}
			}
		}
		paved(cx + .5, y, cz + .5, 8.8);
		tunnel(in[0], in[1], cx + .5, cz + .5, y, 1.9, 4);
		mural(MoonVillageBlocks.MURAL_MAW, 7, 4, cx, y + 4, cz, f, 0);
		mural(MoonVillageBlocks.MURAL_FOLK, 5, 3, cx, y + 3, cz, side.getOpposite(), 1);
		mural(MoonVillageBlocks.MURAL_HORN, 5, 3, cx, y + 3, cz, side, -1);
		// the Elder's place before the great painting
		for (int t = -2; t <= 2; t++) {
			for (int u = 3; u <= 4; u++) {
				v.set(cx + f.getStepX() * u + side.getStepX() * t, y, cz + f.getStepZ() * u + side.getStepZ() * t, slab(SpaceBlocks.POLISHED_MOON_ROCK_SLAB, false));
			}
		}
		int ex = cx + f.getStepX() * 2, ez = cz + f.getStepZ() * 2;
		v.set(ex, y, ez, st(MoonVillageBlocks.RUG_INDIGO));
		spot(VillagePlan.Use.ELDER, ex, y, ez, f.getOpposite().toYRot());
		for (int t = -1; t <= 1; t += 2) {
			int x = cx - f.getStepX() + side.getStepX() * t * 2, z = cz - f.getStepZ() + side.getStepZ() * t * 2;
			v.set(x, y, z, st(MoonVillageBlocks.RUG_OCHRE));
			spot(VillagePlan.Use.SIT, x, y, z, f.toYRot());
			int px = cx + f.getStepX() * 5 + side.getStepX() * t * 5, pz = cz + f.getStepZ() * 5 + side.getStepZ() * t * 5;
			v.set(px, y, pz, st(MoonVillageBlocks.MOON_CRYSTAL));
			v.set(px, y + 1, pz, cluster(Direction.UP));
			hang(cx + f.getStepX() * 2 + side.getStepX() * t * 3, cz + f.getStepZ() * 2 + side.getStepZ() * t * 3, y + 9, 1, true);
		}
		int bx = cx - f.getStepX() * 2 + side.getStepX() * 4, bz = cz - f.getStepZ() * 2 + side.getStepZ() * 4;
		if (bare(bx, y, bz) && bare(bx + f.getStepX(), y, bz + f.getStepZ())) {
			BlockState mat = st(MoonVillageBlocks.SLEEPING_MAT).setValue(HorizontalDirectionalBlock.FACING, f);
			v.set(bx, y, bz, mat);
			v.set(bx + f.getStepX(), y, bz + f.getStepZ(), mat.setValue(SleepingMatBlock.HEAD, true));
		}
		taken.add(new double[] { cx, cz, 10 });
	}

	/** A painting on the flat wall 6 blocks from (cx, cz) toward {@code f}; {@code topY} is its top row, {@code shift} its offset along the wall. */
	private void mural(Block b, int w, int h, int cx, int topY, int cz, Direction f, int shift) {
		Direction right = f.getClockWise(); // as you face the wall
		for (int row = 0; row < h; row++) {
			for (int col = 0; col < w; col++) {
				int o = col - w / 2 + shift;
				int x = cx + f.getStepX() * 5 + right.getStepX() * o, z = cz + f.getStepZ() * 5 + right.getStepZ() * o, y = topY - row;
				if (v.air(x, y, z) && v.full(x + f.getStepX(), y, z + f.getStepZ())) {
					v.set(x, y, z, st(b).setValue(HorizontalDirectionalBlock.FACING, f.getOpposite()).setValue(MoonMuralBlock.TILE, row * w + col));
				}
			}
		}
	}

	/** The mushroom farm: beds in rows with channels of water between, under giant caps. */
	private void farm(double a) {
		int y = doorstep(a);
		double w = wallAt(a, y + 2), rx = Math.min(11.5, (C - 8 - w - 3) / 2), ox = Math.cos(a), oz = Math.sin(a);
		double[] c = along(a, w + 2 + rx), in = along(a, w - 3);
		path(in[0], in[1], y, 1.5);
		chamber(c[0], y, c[1], rx, 9, 9, a);
		tunnel(in[0], in[1], c[0] - ox * (rx - 2), c[1] - oz * (rx - 2), y, 1.7, 4);
		for (int x = Mth.floor(c[0]) - 13; x <= c[0] + 13; x++) {
			for (int z = Mth.floor(c[1]) - 13; z <= c[1] + 13; z++) {
				double dx = x + .5 - c[0], dz = z + .5 - c[1], u = dx * ox + dz * oz, s = dz * ox - dx * oz;
				if (!v.air(x, y, z) || v.get(x, y - 1, z) != null || u < -rx) {
					continue;
				}
				int row = Math.floorMod((int) Math.floor(u + 0.8 * Math.sin(s * 0.4)), 5);
				boolean lane = Math.abs(s) < 1.2;
				if (lane || row == 0) {
					v.set(x, y - 1, z, st(lane && r.nextInt(3) == 0 ? SpaceBlocks.MOON_ROCK_BRICKS : SpaceBlocks.REGOLITH));
				} else if (row == 3 && Math.abs(s) > 1.9) {
					v.set(x, y - 1, z, st(Blocks.WATER)); // the solid ground round it holds it in
				} else {
					v.set(x, y - 1, z, st(MoonVillageBlocks.MOONMOSS));
					if (r.nextInt(8) != 0) {
						v.set(x, y, z, st(MoonVillageBlocks.MOONGLOW_MUSHROOM).setValue(MoonglowMushroomBlock.AGE, Math.min(3, r.nextInt(5))));
					}
				}
			}
		}
		for (int i = 0; i < 4; i++) {
			double u = -rx * 0.45 + i * rx * 0.35, s = (i % 2 == 0 ? 1 : -1) * (4 + r.nextDouble() * 1.5);
			int x = Mth.floor(c[0] + ox * u - oz * s), z = Mth.floor(c[1] + oz * u + ox * s);
			if (!water(x, y - 1, z)) {
				giant(x, y, z, 3 + r.nextInt(2), 2);
			}
		}
		for (int i = 0; i < 6; i++) {
			double u = (i - 2.5) * rx * 0.28;
			spot(VillagePlan.Use.FARMER, Mth.floor(c[0] + ox * u), y, Mth.floor(c[1] + oz * u), yaw(i % 2 == 0 ? -oz : oz, i % 2 == 0 ? ox : -ox));
		}
		hang(Mth.floor(c[0]), Mth.floor(c[1]), y + 11, 3, true);
		taken.add(new double[] { c[0], c[1], rx + 2 });
	}

	/** The mine: a propped tunnel to a small working with Helium-3 in its walls. */
	private void mine(double a) {
		int y = doorstep(a);
		double w = wallAt(a, y + 2), len = Math.min(17, C - 10 - w), ox = Math.cos(a), oz = Math.sin(a);
		double[] in = along(a, w - 3), end = along(a, w + len - 4);
		path(in[0], in[1], y, 1.3);
		chamber(end[0], y, end[1], 4.6, 4.6, 4.5, 0);
		tunnel(in[0], in[1], end[0], end[1], y, 1.5, 4);
		for (double d = w + 1.5; d < w + len - 8; d += 4.5) {
			double[] p = along(a, d);
			for (int s = -1; s <= 1; s += 2) {
				for (int q = y; q < y + 3; q++) {
					v.set(Mth.floor(p[0] - oz * s * 1.9), q, Mth.floor(p[1] + ox * s * 1.9), st(MoonVillageBlocks.MOONWOOD_STEM));
				}
			}
			for (double o = -1.9; o <= 1.9; o += 0.5) {
				v.set(Mth.floor(p[0] - oz * o), y + 3, Mth.floor(p[1] + ox * o), st(MoonVillageBlocks.MOONWOOD_PLANKS));
			}
		}
		for (int i = 0, ores = 0; i < 260 && ores < 24; i++) {
			double b = r.nextDouble() * TAU;
			int k = y + r.nextInt(4);
			for (double q = 3; q < 8; q += 0.5) {
				int x = Mth.floor(end[0] + Math.cos(b) * q), z = Mth.floor(end[1] + Math.sin(b) * q);
				if (v.get(x, k, z) == null) {
					v.set(x, k, z, st(ores % 3 == 0 ? SpaceBlocks.HELIUM3_ORE : ores % 8 == 1 ? MoonVillageBlocks.MOON_CRYSTAL : Blocks.TUFF));
					ores++;
					break;
				}
			}
		}
		for (int i = 0; i < 4; i++) {
			double b = a + (i - 1.5) * 0.9;
			spot(VillagePlan.Use.MINER, Mth.floor(end[0] + Math.cos(b) * 3), y, Mth.floor(end[1] + Math.sin(b) * 3), yaw(Math.cos(b), Math.sin(b)));
		}
		int bx = Mth.floor(end[0] - ox * 2 - oz * 3), bz = Mth.floor(end[1] - oz * 2 + ox * 3);
		if (bare(bx, y, bz)) {
			v.set(bx, y, bz, barrel());
			chests.add(new BlockPos(bx, y, bz));
		}
		hang(Mth.floor(end[0]), Mth.floor(end[1]), y + 6, 0, true);
		taken.add(new double[] { end[0], end[1], 5 });
	}

	// ------------------------------------------------------------------ the ground

	private boolean free(double x, double z, double room) {
		for (double[] k : taken) {
			if (Math.hypot(x - k[0], z - k[1]) < k[2] + room) {
				return false;
			}
		}
		return !pool(x, z, room);
	}

	/** Air Blooms in a ring of stones near the water: the village's breath. */
	private void garden() {
		double cx = 0, cz = 0, rr = 3;
		for (int tries = 0; tries < 400; tries++) {
			double a = r.nextDouble() * TAU, d = poolR + 4.5 + r.nextDouble() * (3 + tries / 40.0);
			cx = poolX + Math.cos(a) * d;
			cz = poolZ + Math.sin(a) * d;
			rr = tries < 200 ? 3 : 2.2;
			if (free(cx, cz, rr + 0.4)) {
				break;
			}
		}
		for (int x = Mth.floor(cx) - 3; x <= cx + 3; x++) {
			for (int z = Mth.floor(cz) - 3; z <= cz + 3; z++) {
				double q = Math.hypot(x + .5 - cx, z + .5 - cz);
				int y = ground(x, z, base + 7);
				if (q < rr && bare(x, y, z) && free(x + .5, z + .5, 0)) {
					v.set(x, y - 1, z, st(q > rr - 0.8 ? SpaceBlocks.MOON_ROCK_BRICKS : MoonVillageBlocks.MOONMOSS));
					if (q < rr - 0.8 && r.nextInt(5) != 0) {
						v.set(x, y, z, st(MoonVillageBlocks.AIR_BLOOM));
					}
				}
			}
		}
		for (int i = 0; i < 6; i++) {
			double b = i * TAU / 6 + 0.4;
			int x = Mth.floor(cx + Math.cos(b) * (rr + 0.4)), z = Mth.floor(cz + Math.sin(b) * (rr + 0.4));
			spot(VillagePlan.Use.AIR_KEEPER, x, ground(x, z, base + 7), z, yaw(-Math.cos(b), -Math.sin(b)));
		}
		taken.add(new double[] { cx, cz, rr + 1 });
	}

	/** Two to four round huts standing on the terraces. */
	private void huts() {
		int want = 2 + r.nextInt(3), made = 0;
		for (int tries = 0; tries < 500 && made < want; tries++) {
			double a = r.nextDouble() * TAU, d = wall(a) * (0.5 + r.nextDouble() * 0.25), x = C + Math.cos(a) * d, z = C + Math.sin(a) * d;
			double rr = 3.1 + r.nextDouble() * 0.6, door = Math.atan2(plazaZ - z, plazaX - x);
			int y = floor(x, z);
			boolean open = free(x, z, rr + 1.2);
			for (int q = y + 1; q < y + 8 && open; q++) { // no road or bridge overhead
				for (int k = 0; k < 8 && open; k++) {
					open = v.air(Mth.floor(x + Math.cos(k) * 4.5), q, Mth.floor(z + Math.sin(k) * 4.5)) && v.air(Mth.floor(x), q, Mth.floor(z));
				}
			}
			if (!open) {
				continue;
			}
			path(x + Math.cos(door) * (rr + 1.8), z + Math.sin(door) * (rr + 1.8), y, 1.3);
			pod(x, y, z, rr, door, made + 1, false);
			for (int bx = Mth.floor(x) - 5; bx <= x + 5; bx++) {
				for (int bz = Mth.floor(z) - 5; bz <= z + 5; bz++) {
					if (Math.hypot(bx + .5 - x, bz + .5 - z) < rr + 1.2) {
						fill(bx, y - 2, bz);
					}
				}
			}
			made++;
		}
	}

	/** Market stalls near the plaza: posts, a woven awning, goods on the counter. */
	private void stalls() {
		Block[] weave = { MoonVillageBlocks.WEAVE_INDIGO, MoonVillageBlocks.WEAVE_OCHRE, MoonVillageBlocks.WEAVE_ROSE };
		VillagePlan.Use[] who = { VillagePlan.Use.FARMER, VillagePlan.Use.MINER, VillagePlan.Use.AIR_KEEPER };
		int made = 0, colour = r.nextInt(3);
		for (int tries = 0; tries < 400 && made < 3; tries++) {
			double a = r.nextDouble() * TAU, d = 8.6 + r.nextDouble() * (4 + tries / 50.0);
			int x = Mth.floor(plazaX + Math.cos(a) * d), z = Mth.floor(plazaZ + Math.sin(a) * d), y = floor(x + .5, z + .5);
			Direction f = Direction.getNearest(plazaX - x, 0, plazaZ - z), s = f.getClockWise();
			boolean ok = free(x + .5, z + .5, 1.8);
			for (int o = -2; o <= 2 && ok; o++) {
				for (int u = -1; u <= 1; u++) {
					int bx = x + s.getStepX() * o + f.getStepX() * u, bz = z + s.getStepZ() * o + f.getStepZ() * u;
					ok &= Math.abs(ground(bx, bz, base + 10) - y) <= 1 && v.air(bx, y + 3, bz) && v.air(bx, y + 4, bz);
				}
			}
			if (!ok) {
				continue;
			}
			for (int o = -2; o <= 2; o++) {
				for (int u = -1; u <= 1; u++) {
					int bx = x + s.getStepX() * o + f.getStepX() * u, bz = z + s.getStepZ() * o + f.getStepZ() * u;
					for (int q = y; q < y + 4; q++) {
						air(bx, q, bz);
					}
					v.set(bx, y - 1, bz, st(SpaceBlocks.MOON_ROCK));
					fill(bx, y - 2, bz);
					if (Math.abs(o) == 2 && u != 0) {
						for (int q = y; q < y + (u == 1 ? 2 : 3); q++) {
							v.set(bx, q, bz, st(MoonVillageBlocks.MOONWOOD_FENCE));
						}
					}
					// the striped awning steps down to the front
					v.set(bx, u == 1 ? y + 2 : y + 3, bz, st(weave[(colour + made + Math.abs(o) % 2) % 3]));
					if (u == 1 && Math.abs(o) < 2) {
						v.set(bx, y, bz, slab(MoonVillageBlocks.MOONWOOD_SLAB, true));
						if (o != 0) {
							v.set(bx, y + 1, bz, o < 0 ? jar(made) : lantern(made % 2 == 0, false));
						}
					}
				}
			}
			spot(who[made], x, y, z, f.toYRot());
			taken.add(new double[] { x, z, 3.2 });
			made++;
		}
	}

	private void greenery() {
		for (int x = 4; x < SIZE - 4; x++) {
			for (int z = 4; z < SIZE - 4; z++) {
				if (Math.hypot(x + .5 - C, z + .5 - C) > wall(Math.atan2(z + .5 - C, x + .5 - C)) + 2) {
					continue;
				}
				int y = ground(x, z, base + 9);
				if (v.get(x, y - 1, z) != null || !v.air(x, y, z)) {
					continue; // only the bare cave floor
				}
				double m = n3.getValue(x / 13.0, z / 13.0);
				boolean wet = pool(x + .5, z + .5, 3);
				if (m > 0.05 || wet) {
					v.set(x, y - 1, z, st(MoonVillageBlocks.MOONMOSS));
					if (r.nextInt(wet ? 7 : 11) == 0) {
						v.set(x, y, z, st(MoonVillageBlocks.MOONGLOW_MUSHROOM).setValue(MoonglowMushroomBlock.AGE, r.nextInt(4)));
					}
				} else {
					v.set(x, y - 1, z, st(m > -0.3 ? SpaceBlocks.REGOLITH : SpaceBlocks.MOON_ROCK));
				}
			}
		}
		for (int tries = 0, made = 0; tries < 300 && made < 7; tries++) {
			double a = r.nextDouble() * TAU, d = wall(a) * (0.35 + r.nextDouble() * 0.55), x = C + Math.cos(a) * d, z = C + Math.sin(a) * d;
			if (free(x, z, 1.8) && giant(Mth.floor(x), ground(Mth.floor(x), Mth.floor(z), base + 9), Mth.floor(z), 3 + r.nextInt(5), 1 + r.nextInt(3))) {
				taken.add(new double[] { x, z, 3 });
				made++;
			}
		}
	}

	/** A giant moonglow mushroom with a drooping round cap (false if its cap wouldn't fit). */
	private boolean giant(int x, int y, int z, int tall, int cap) {
		for (int dx = -cap; dx <= cap; dx++) {
			for (int dz = -cap; dz <= cap; dz++) {
				for (int q = y + tall - 1; q <= y + tall + 1; q++) {
					if (!v.air(x + dx, q, z + dz)) {
						return false;
					}
				}
			}
		}
		for (int q = y; q < y + tall; q++) {
			v.set(x, q, z, st(MoonVillageBlocks.MOONWOOD_STEM));
		}
		for (int dx = -cap; dx <= cap; dx++) {
			for (int dz = -cap; dz <= cap; dz++) {
				double d = Math.hypot(dx, dz);
				if (d > cap + 0.4) {
					continue;
				}
				boolean rim = cap > 1 && d > cap - 0.6;
				v.set(x + dx, rim ? y + tall - 1 : y + tall, z + dz, st(MoonVillageBlocks.MOONGLOW_CAP_BLOCK));
				if (rim && r.nextInt(3) == 0 && v.air(x + dx, y + tall - 2, z + dz)) {
					v.set(x + dx, y + tall - 2, z + dz, st(MoonVillageBlocks.MOONMOSS_STRANDS));
				}
			}
		}
		if (cap > 1) {
			v.set(x, y + tall + 1, z, st(MoonVillageBlocks.MOONGLOW_CAP_BLOCK));
		}
		return true;
	}

	// ------------------------------------------------------------------ the roof

	/** A lantern on a rope under the first ceiling below {@code from}. */
	private void hang(int x, int z, int from, int rope, boolean warm) {
		int y = from;
		while (y > base && !v.air(x, y, z)) {
			y--;
		}
		while (v.air(x, y + 1, z)) {
			y++;
		}
		if (!v.full(x, y + 1, z) || !v.air(x, y - rope - 2, z)) {
			return;
		}
		for (int k = 0; k < rope; k++) {
			v.set(x, y - k, z, rope());
		}
		v.set(x, y - rope, z, lantern(warm, true));
	}

	private void roof() {
		// the spring: water falling from the roof into the pool
		int sx = Mth.floor(poolX), sz = Mth.floor(poolZ), y = base;
		while (v.air(sx, y, sz)) {
			y++;
		}
		if (v.get(sx, y, sz) == null) {
			v.set(sx, y, sz, st(Blocks.WATER));
			for (int q = y - 1; q >= base; q--) {
				v.set(sx, q, sz, st(Blocks.WATER).setValue(BlockStateProperties.LEVEL, 8));
			}
		}
		for (int i = 0; i < 620; i++) {
			double a = r.nextDouble() * TAU, d = Math.sqrt(r.nextDouble()) * wall(a) * 0.95;
			int x = Mth.floor(C + Math.cos(a) * d), z = Mth.floor(C + Math.sin(a) * d), q = base + height + 3, space = 0;
			while (q > base + 12 && !v.air(x, q, z)) {
				q--;
			}
			if (q <= base + 12 || v.get(x, q + 1, z) != null || Math.abs(x - sx) < 4 && Math.abs(z - sz) < 4) {
				continue;
			}
			while (space < 14 && v.air(x, q - space, z)) {
				space++;
			}
			int kind = r.nextInt(20);
			if (kind < 5 && space > 10) { // a stalactite
				int len = 2 + r.nextInt(6), fat = len > 5 ? 2 : len > 3 ? 1 : 0;
				for (int k = 0; k < len; k++) {
					for (int dx = -fat; dx <= fat; dx++) {
						for (int dz = -fat; dz <= fat; dz++) {
							if (Math.hypot(dx, dz) <= fat * (1 - k / (double) len) + 0.3 && v.air(x + dx, q - k, z + dz)) {
								v.set(x + dx, q - k, z + dz, st(k % 4 == 1 ? Blocks.TUFF : SpaceBlocks.MOON_ROCK));
							}
						}
					}
				}
			} else if (kind < 14 && space > 6) {
				for (int k = 0, len = 1 + r.nextInt(Math.min(5, space - 5)); k < len; k++) {
					v.set(x, q - k, z, st(MoonVillageBlocks.MOONMOSS_STRANDS));
				}
			} else if (kind < 16) {
				v.set(x, q + 1, z, st(MoonVillageBlocks.MOON_CRYSTAL));
				v.set(x, q, z, cluster(Direction.DOWN));
			}
		}
		// the hanging lanterns, at all heights
		for (int i = 0, made = 0; i < 600 && made < 34; i++) {
			double a = r.nextDouble() * TAU, d = Math.sqrt(r.nextDouble()) * wall(a) * 0.72;
			int x = Mth.floor(C + Math.cos(a) * d), z = Mth.floor(C + Math.sin(a) * d), q = base + 20, len = 3 + r.nextInt(13);
			if (!v.air(x, q, z)) {
				continue;
			}
			while (v.air(x, q + 1, z)) {
				q++;
			}
			boolean open = v.full(x, q + 1, z);
			for (int k = 0; k <= len + 3; k++) {
				open &= v.air(x, q - k, z) && (k < len - 2 || v.air(x + 1, q - k, z) && v.air(x - 1, q - k, z) && v.air(x, q - k, z + 1) && v.air(x, q - k, z - 1));
			}
			if (open) {
				for (int k = 0; k < len; k++) {
					v.set(x, q - k, z, rope());
				}
				v.set(x, q - len, z, lantern(made % 3 == 0, true));
				made++;
			}
		}
	}

	/** Gives the cave's skin its rock: bands of tuff and basalt, the odd crystal. It also walls the village off from any other cave. */
	private void shell() {
		for (int x = 1; x < SIZE - 1; x++) {
			for (int z = 1; z < SIZE - 1; z++) {
				int topY = Math.min(v.maxY() - 1, surface.applyAsInt(x, z) - 4);
				for (int y = v.y0 + 1; y <= topY; y++) {
					if (v.get(x, y, z) != null) {
						continue;
					}
					boolean skin = false;
					for (Direction d : Direction.values()) {
						BlockState s = v.get(x + d.getStepX(), y + d.getStepY(), z + d.getStepZ());
						if (s != null && (!s.canOcclude() || s.getBlock() instanceof SlabBlock)) {
							skin = true;
							break;
						}
					}
					if (!skin) {
						continue;
					}
					double band = Math.sin(y * 0.9 + 3 * noise(x / 22.0, y / 22.0, z / 22.0)), patch = noise(x / 8.0 + 9, y / 8.0, z / 8.0);
					v.set(x, y, z, st(r.nextInt(y < base + 14 ? 75 : 150) == 0 && y > base + 1 ? MoonVillageBlocks.MOON_CRYSTAL : band > 0.72 ? Blocks.SMOOTH_BASALT
							: patch > 0.45 ? Blocks.TUFF : band < -0.8 ? Blocks.ANDESITE : SpaceBlocks.MOON_ROCK));
				}
			}
		}
	}

	// ------------------------------------------------------------------ people

	private void people() {
		for (int i = 0; i < 60; i++) {
			double a = r.nextDouble() * TAU, d = wall(a) * (0.3 + 0.55 * r.nextDouble());
			int x = Mth.floor(C + Math.cos(a) * d), z = Mth.floor(C + Math.sin(a) * d);
			spot(VillagePlan.Use.STROLL, x, ground(x, z, base + 9), z, (float) (r.nextDouble() * 360));
		}
		spot(VillagePlan.Use.STROLL, lookout.getX(), lookout.getY(), lookout.getZ(), yaw(C - lookout.getX(), C - lookout.getZ()));
		boolean[] seen = v.reach(start(), 2);
		plan.spots.removeIf(s -> !v.reached(seen, s.pos()));
		List<Integer> beds = new ArrayList<>();
		for (int i = 0; i < plan.spots.size(); i++) {
			if (plan.spots.get(i).use() == VillagePlan.Use.BED) {
				beds.add(i);
			}
		}
		MoonfolkJob e = MoonfolkJob.ELDER, m = MoonfolkJob.MINER, k = MoonfolkJob.AIR_KEEPER, f = MoonfolkJob.FARMER, s = MoonfolkJob.SMITH, o = MoonfolkJob.FOLK;
		MoonfolkJob[] jobs = { e, m, k, f, s, m, o, k, f, o, o, o, s, o, f, o, o, o };
		int flip = r.nextInt(2);
		for (int i = 0; i < jobs.length; i++) {
			plan.people.add(new VillagePlan.Resident(jobs[i], (i * 7 / 4 + flip) % 2 == 0, i >= jobs.length - 2, r.nextInt(2), i == 0 || i > beds.size() ? -1 : beds.get(i - 1)));
		}
	}

	/** A cell on the plaza to walk from. */
	public BlockPos start() {
		return new BlockPos(plazaX + 2, plazaY, plazaZ);
	}

	/** Fences and rails join their neighbours, as the game would do it. */
	private void connect() {
		for (int x = 1; x < SIZE - 1; x++) {
			for (int z = 1; z < SIZE - 1; z++) {
				for (int y = v.y0; y <= v.maxY(); y++) {
					BlockState s = v.get(x, y, z);
					if (s == null || !(s.getBlock() instanceof FenceBlock)) {
						continue;
					}
					for (Direction d : Direction.Plane.HORIZONTAL) {
						BlockState o = v.get(x + d.getStepX(), y, z + d.getStepZ());
						boolean ground = o == null && y < surface.applyAsInt(x, z);
						s = s.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(d), ground || o != null && (o.getBlock() instanceof FenceBlock
								|| o.canOcclude() && !(o.getBlock() instanceof SlabBlock)));
					}
					v.set(x, y, z, s);
				}
			}
		}
	}
}
