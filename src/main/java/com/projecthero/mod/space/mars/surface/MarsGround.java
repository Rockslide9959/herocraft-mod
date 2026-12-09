package com.projecthero.mod.space.mars.surface;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

import com.projecthero.mod.space.SpaceBlocks;
import com.projecthero.mod.space.worldgen.PlanetTerrain;
import com.projecthero.mod.space.worldgen.PlanetTerrain.Column;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;

import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;

/**
 * v0.18.2 Mars update: the shape and the blocks of Mars's new places ({@link MarsMap} says where they are). {@link PlanetTerrain} makes the
 * plains, mesas, rifts and poles and asks this class about the rest, column by column. No world access.
 *
 * <pre>
 *   Crimson Dunes    ridges up to ~34 high every ~110 blocks, a long windward slope and a steep lee, all sand down to Y 44
 *   Olympus          a 205-block cone (r 470): ledges, a path winding up it, a crater with a lava lake at Y 208, lava tubes from
 *                    the slopes to the crater and to a lava chamber in its heart (Y 92-152); the best ores are near the heat
 *   Crystal Canyons  a maze of canyons ~66 deep with glowing crystal in the walls and crystal spikes across them
 *   The plateau      34 up, r 374-460, over a city; a cutting leads to each of its four doors
 * </pre>
 */
public final class MarsGround {
	public static final int OLYMPUS_HEIGHT = 205, CRATER = 95, LAKE = 72, LAVA_Y = 208, LEDGE_Y = 212;
	public static final int CHAMBER_Y = 122, CHAMBER_R = 58, CHAMBER_H = 30, CHAMBER_LAVA = 106;
	public static final int DUNE_FLOOR = 44, DUNE_CAVE_TOP = 36;
	public static final double TURNS = 1.5;
	private static final double SLOPE = 1.3;
	private static final int SPIKE_CELL = 30;

	private final PlanetTerrain t;
	private final MarsMap map;
	private final SimplexNoise a, b, c, rock;
	private final Map<Long, Tubes> tubes = new ConcurrentHashMap<>();
	private final MarsSinks sinks;

	public MarsGround(PlanetTerrain t, long seed, MarsOldGround old) {
		this.t = t;
		this.map = new MarsMap(seed, t, old);
		this.sinks = new MarsSinks(t);
		this.a = new SimplexNoise(RandomSource.create(seed ^ 0x3A25A1L));
		this.b = new SimplexNoise(RandomSource.create(seed ^ 0x3A25B2L));
		this.c = new SimplexNoise(RandomSource.create(seed ^ 0x3A25C3L));
		this.rock = new SimplexNoise(RandomSource.create(seed ^ 0x3A25D4L));
	}

	public MarsMap map() {
		return map;
	}

	/** The great sinkholes (v0.18.2). */
	public MarsSinks sinks() {
		return sinks;
	}

	private static double fbm(SimplexNoise n, double x, double z, int octaves) {
		double sum = 0, amp = 1, norm = 0;
		for (int o = 0; o < octaves; o++) {
			sum += amp * n.getValue(x + o * 31.7, z - o * 17.3);
			norm += amp;
			amp *= 0.5;
			x *= 2;
			z *= 2;
		}
		return sum / norm;
	}

	private static double smooth(double e0, double e1, double x) {
		double k = Math.max(0, Math.min(1, (x - e0) / (e1 - e0)));
		return k * k * (3 - 2 * k);
	}

	// ---------------------------------------------------------------- where

	/** Fills in the column's places ({@code fresh}, {@code olympus}, {@code crystal}, {@code duneSea}, {@code plateau}); cheap far from them. */
	public void places(int x, int z, Column col) {
		col.fresh = 1;
		long i = MarsMap.cell(x);
		for (long k = i - 1; k <= i + 1; k++) {
			if (Math.abs(x - k * MarsMap.CELL) > MarsMap.CELL / 2 + 300) {
				continue; // the places stay within 240 blocks of their cell
			}
			MarsMap.Layout l = map.layout(k);
			if (l.olympus() != null) {
				double d = l.olympus().distance(x, z);
				if (d < MarsMap.OLYMPUS_RADIUS * 1.12) {
					d = warp(x, z, d);
					if (d < MarsMap.OLYMPUS_RADIUS) {
						col.olympus = smooth(MarsMap.OLYMPUS_RADIUS, MarsMap.OLYMPUS_RADIUS - 90, d);
						col.coneDistance = d;
						col.cone = l.olympus();
						col.cell = k;
					}
				}
			}
			col.crystal = Math.max(col.crystal, round(l.crystal(), x, z, 34));
			col.duneSea = Math.max(col.duneSea, round(l.dunes(), x, z, 45));
			if (l.city() != null) {
				double d = l.city().distance(x, z);
				if (d < 540) {
					double edge = 374 + 84 * smooth(-0.45, 0.6, fbm(a, x / 190.0 + 200, z / 190.0, 2)) + 10 * fbm(b, x / 34.0, z / 34.0, 2);
					col.plateau = Math.max(col.plateau, 1 - smooth(edge, edge + 24, d));
					col.calm = Math.max(col.calm, 1 - smooth(490, 540, d));
					col.city = l.city();
				}
			}
		}
		if (col.olympus > 0 || col.crystal > 0 || col.duneSea > 0 || col.calm > 0) {
			double f = map.old().fresh(x, z);
			col.fresh = f;
			col.olympus *= f;
			if (f > 0 && f < 1) {
				// a ragged edge towards the old chunks, not one along their straight sides
				f = Math.max(0, Math.min(1, f + 2.4 * f * (1 - f) * fbm(b, x / 44.0, z / 44.0, 3)));
			}
			col.crystal *= f * (1 - col.olympus) * (1 - col.calm);
			col.duneSea *= f * (1 - col.olympus) * (1 - col.crystal) * (1 - col.calm);
			col.calm *= col.fresh;
			col.plateau *= col.fresh;
		} else if (!map.old().isEmpty()) {
			col.fresh = map.old().fresh(x, z);
		}
	}

	/** How much the new places push aside the old canyons, mesas and ice here. */
	public static double taken(Column col) {
		return Math.max(Math.max(col.olympus, col.crystal), Math.max(col.duneSea, col.calm));
	}

	/** The biome a new place gives the column, or null. */
	public static PlanetTerrain.Variant variant(Column col) {
		return col.olympus > 0.4 ? PlanetTerrain.Variant.MARS_OLYMPUS : col.crystal > 0.5 ? PlanetTerrain.Variant.MARS_CRYSTAL
				: col.duneSea > 0.5 ? PlanetTerrain.Variant.MARS_DUNES : null;
	}

	private double round(MarsMap.Spot s, int x, int z, double blend) {
		double in = s.r() - s.distance(x, z);
		if (in < -150) {
			return 0;
		}
		return in > 150 ? 1 : smooth(-blend, blend, in + 85 * fbm(b, x / 260.0, z / 260.0, 2) + 18 * fbm(a, x / 50.0, z / 50.0, 2));
	}

	/** The distance from Olympus's middle, pushed about so the cone isn't a perfect circle. */
	private double warp(double x, double z, double d) {
		return d * (1 + 0.09 * fbm(c, x / 170.0, z / 170.0, 2)) + 6 * fbm(a, x / 34.0, z / 34.0 + 300, 2) * smooth(0, 40, d);
	}

	// ---------------------------------------------------------------- shape

	/** The ground's height with the new places worked in. {@code h}: the old ground's. */
	public double height(int x, int z, Column col, double h) {
		if (col.plateau > 0) {
			double raise = 34 * col.plateau;
			h += col.plateau >= 1 ? 34 : Math.floor(raise / 6) * 6 + smooth(0.55, 1, raise / 6 - Math.floor(raise / 6)) * 6;
			h += (Math.max(h, MarsMap.PLATEAU_MIN + 1) - h) * smooth(0.85, 1, col.plateau);
		}
		if (col.city != null && col.calm >= 1) {
			h = cutting(x, z, col, h);
		}
		if (col.duneSea > 0) {
			h += (61 + 1.5 * fbm(b, x / 300.0, z / 300.0, 2) + dune(x, z) - h) * col.duneSea;
		}
		if (col.crystal > 0) {
			h += (85 + 5 * fbm(a, x / 90.0, z / 90.0, 3) - h) * col.crystal;
			col.rift = rift(x, z);
			double cut = 1 - smooth(0.42, 1.0, col.rift);
			if (cut > 0) {
				double d = 66 * cut, fl = Math.floor(d / 9) * 9;
				h -= (fl + 9 * smooth(0.6, 1, (d - fl) / 9)) * smooth(0.35, 1, col.crystal);
			}
		}
		if (col.olympus > 0) {
			h += (cone(x, z, col) - h) * col.olympus;
		}
		return h;
	}

	/** Distance from the nearest crystal canyon's middle: 0 = its middle, 1 = its rim. */
	private double rift(int x, int z) {
		double wx = x + 26 * fbm(b, x / 80.0, z / 80.0 + 70, 2), wz = z + 26 * fbm(c, x / 80.0 + 70, z / 80.0, 2);
		return Math.min(Math.abs(a.getValue(wx / 210.0, wz / 210.0)) / 0.17, Math.abs(b.getValue(wx / 150.0 + 40, wz / 150.0)) / 0.13);
	}

	/** Giant dunes: long crests that fork and fade, with smaller ones riding on them. */
	private double dune(int x, int z) {
		double amp = 34 * (0.4 + 0.6 * smooth(-0.5, 0.45, fbm(c, x / 260.0, z / 260.0, 2)));
		double p = (x * 0.86 + z * 0.51) / 112.0 + 1.25 * fbm(a, x / 420.0, z / 420.0, 2) + 0.16 * fbm(b, x / 90.0, z / 90.0, 2);
		return amp * crest(p) + 2.6 * crest((x * 0.7 - z * 0.71) / 27.0 + 1.8 * fbm(b, x / 120.0, z / 120.0, 2));
	}

	private static double crest(double p) {
		double f = p - Math.floor(p);
		return f < 0.72 ? Math.pow(f / 0.72, 1.35) : 1 - smooth(0.72, 1, f);
	}

	private static double profile(double d) {
		return OLYMPUS_HEIGHT * Math.pow(Math.max(0, 1 - (d - CRATER) / (MarsMap.OLYMPUS_RADIUS - CRATER)), SLOPE);
	}

	private double cone(int x, int z, Column col) {
		double d = col.coneDistance;
		if (d < LAKE) {
			col.lava = true;
			return LAVA_Y - 2 - 9 * (1 - d / LAKE);
		}
		if (d < CRATER) {
			// a ledge round the lake, then the crater wall
			double up = (d - 84) / (CRATER - 84), shelves = up <= 0 ? 0 : 0.45 * smooth(0, 0.35, up) + 0.55 * smooth(0.6, 1, up);
			return LEDGE_Y + 0.5 + (70 + OLYMPUS_HEIGHT - LEDGE_Y) * shelves + (up > 0.05 && up < 0.95 ? 4 * rock.getValue(x / 11.0, z / 11.0) : 0);
		}
		double p = profile(d), step = p / 22, f = step - Math.floor(step);
		double ledges = (Math.floor(step) + (f < 0.5 ? 0.3 * f : 0.15 + 0.85 * smooth(0.5, 0.95, f))) * 22;
		double rough = smooth(CRATER, CRATER + 30, d);
		double h = 70 + p + (ledges - p) * 0.75 * rough * smooth(MarsMap.OLYMPUS_RADIUS, 380, d)
				+ rough * (5 * fbm(a, x / 46.0, z / 46.0, 3) + 1.5 * rock.getValue(x / 11.0, z / 11.0));
		// the path up
		double ang = Math.atan2(z - col.cone.z(), x - col.cone.x()) / (2 * Math.PI) + map.hash(col.cell, 0, 321);
		ang -= Math.floor(ang);
		for (double q = ang; q <= TURNS; q++) {
			double r = CRATER + (MarsMap.OLYMPUS_RADIUS - CRATER) * (1 - Math.pow(q / TURNS, 1 / SLOPE)), off = Math.abs(d - r);
			if (off < 12) {
				double k = 1 - smooth(4.5, 12, off);
				h += (70.5 + OLYMPUS_HEIGHT * q / TURNS - h) * k;
				col.path = Math.max(col.path, k);
			}
		}
		return h;
	}

	/** The cutting through the plateau's foot to a door, and the solid rock over and behind the door. */
	private double cutting(int x, int z, Column col, double h) {
		for (Direction d : Direction.Plane.HORIZONTAL) {
			int dx = x - col.city.x(), dz = z - col.city.z();
			int out = dx * d.getStepX() + dz * d.getStepZ() - MarsMap.DOOR_DISTANCE, side = Math.abs(dx * d.getStepZ() + dz * d.getStepX());
			if (out < -14 || out > 135 || side > 34) {
				continue;
			}
			if (out <= 0) {
				return Math.max(h, MarsMap.PLATEAU_MIN + 1);
			}
			double flat = 1 - smooth(105, 135, out), in = h > MarsMap.DOOR_Y + 0.5 ? 1 - smooth(8 + out * 0.06, 11 + out * 0.14, side) : 1 - smooth(9, 24, side);
			col.path = Math.max(col.path, flat * in);
			return h + (MarsMap.DOOR_Y + 0.5 - h) * flat * in;
		}
		return h;
	}

	// ---------------------------------------------------------------- blocks

	/** The new places' block here, or null to leave it to the old ground. */
	public BlockState block(int x, int y, int z, int depth, Column col) {
		if (col.olympus > 0.02) {
			return olympusBlock(x, y, z, depth, col);
		}
		double mix = 0.5 + 0.4 * rock.getValue(x / 13.0, z / 13.0);
		if (col.crystal > 0.02) {
			return crystalBlock(x, y, z, depth, col, mix);
		}
		if (col.duneSea > 0.02) {
			if (col.duneSea > mix && (y > DUNE_FLOOR || depth < 5)) {
				return (depth < 18 || y > DUNE_FLOOR + 4 ? SpaceBlocks.CRIMSON_SAND : Blocks.RED_SANDSTONE).defaultBlockState();
			}
			return null;
		}
		return null;
	}

	private BlockState olympusBlock(int x, int y, int z, int depth, Column col) {
		double mix = 0.35 + 0.35 * rock.getValue(x / 15.0, z / 15.0);
		if (y < 46 || col.olympus < mix) {
			return null;
		}
		double high = smooth(90, 190, y);
		if (depth > 5) {
			double r = t.hash3(x, y, z, 331);
			if (r < 0.0004) {
				return SpaceBlocks.CRIMSONITE_ORE.defaultBlockState();
			}
			if (r < 0.024) {
				return (r < 0.004 ? SpaceBlocks.ARES_CRYSTAL_ORE : SpaceBlocks.MARTIAN_IRON_ORE).defaultBlockState();
			}
			return (rock.getValue(x / 20.0, y / 9.0, z / 20.0) > 0.25 ? Blocks.BASALT : SpaceBlocks.SCORCHED_ROCK).defaultBlockState();
		}
		if (col.lava) {
			return (t.hash3(x, y, z, 332) < 0.5 ? Blocks.MAGMA_BLOCK : Blocks.BASALT).defaultBlockState();
		}
		if (col.path > 0.6) {
			return (t.hash(x, z, 333) < 0.35 ? Blocks.BLACKSTONE : t.hash(x, z, 333) < 0.5 ? Blocks.GRAVEL : SpaceBlocks.SCORCHED_ROCK).defaultBlockState();
		}
		// old lava flows running down from the rim, still glowing in their cracks near the top
		double ang = Math.atan2(z - col.cone.z(), x - col.cone.x());
		double flow = Math.abs(a.getValue(Math.cos(ang) * 5 + col.coneDistance / 260, Math.sin(ang) * 5 + 90)) / (0.04 + 0.09 * high);
		if (flow < 1) {
			if (depth == 0 && flow < 0.16 * (0.4 + high) && t.hash(x / 2, z / 2, 334) < high * 0.8) {
				return Blocks.MAGMA_BLOCK.defaultBlockState();
			}
			return (flow < 0.6 ? Blocks.BLACKSTONE : Blocks.BASALT).defaultBlockState();
		}
		double n = rock.getValue(x / 17.0 + 30, y / 12.0, z / 17.0) * 0.5 + (t.hash3(x, y, z, 335) - 0.5) * 0.5;
		if (high + n * 0.5 < 0.18) {
			return (n > 0.2 ? SpaceBlocks.SCORCHED_ROCK : SpaceBlocks.MARTIAN_ROCK).defaultBlockState();
		}
		return (n > 0.28 ? Blocks.BLACKSTONE : SpaceBlocks.SCORCHED_ROCK).defaultBlockState();
	}

	private BlockState crystalBlock(int x, int y, int z, int depth, Column col, double mix) {
		if (col.crystal < mix || y < 12) {
			return null;
		}
		if (col.rift < 1.2 && depth < 70) {
			// crystal veins, thickest where the walls are
			double v = rock.getValue(x / 17.0, y / 21.0, z / 17.0), wall = col.rift < 0.42 ? 0.16 : 0;
			if (v > 0.3 + wall) {
				return (v > 0.58 + wall ? SpaceBlocks.BRIGHT_CANYON_CRYSTAL : SpaceBlocks.CANYON_CRYSTAL).defaultBlockState();
			}
			if (v > 0.12 && depth > 0 && t.hash3(x, y, z, 341) < 0.0035) {
				return SpaceBlocks.CRIMSONITE_ORE.defaultBlockState();
			}
		}
		if (col.rift < 0.42 && depth < 2) {
			return SpaceBlocks.CRIMSON_SAND.defaultBlockState();
		}
		if (depth == 0 && col.rift > 1.1) {
			return SpaceBlocks.MARTIAN_SAND.defaultBlockState();
		}
		if (t.hash3(x, y, z, 342) < 0.014) {
			return SpaceBlocks.MARTIAN_IRON_ORE.defaultBlockState();
		}
		return switch (Math.floorMod(y + (int) Math.round(2 * Math.sin(x / 31.0 + z / 47.0)), 13)) {
			case 3, 4 -> Blocks.RED_TERRACOTTA.defaultBlockState();
			case 8 -> Blocks.BROWN_TERRACOTTA.defaultBlockState();
			case 11 -> Blocks.PINK_TERRACOTTA.defaultBlockState();
			default -> SpaceBlocks.MARTIAN_ROCK.defaultBlockState();
		};
	}

	/** Lava, tubes, the chamber and crystal clusters, after the column's blocks are in. {@code out} covers the whole build height. */
	public void decorate(int x, int z, Column col, int minY, int top, BlockState[] out) {
		if (col.olympus > 0) {
			if (col.lava && col.olympus >= 1) {
				for (int y = top + 1; y <= LAVA_Y; y++) {
					out[y - minY] = Blocks.LAVA.defaultBlockState();
				}
			}
			if (col.fresh >= 1) {
				chamber(x, z, col, minY, out);
				tubes(col).carve(x, z, minY, out);
			}
		}
		if (col.fresh >= 1 && col.olympus <= 0 && col.crystal <= 0) {
			sinks.carve(x, z, minY, top, out);
		}
		if (col.crystal > 0.6 && col.rift < 1.3 && top + 1 - minY < out.length) {
			BlockState ground = out[top - minY];
			boolean crystal = ground != null && (ground.is(SpaceBlocks.CANYON_CRYSTAL) || ground.is(SpaceBlocks.BRIGHT_CANYON_CRYSTAL));
			if (t.hash(x, z, 343) < (crystal ? 0.3 : 0.012)) {
				out[top + 1 - minY] = SpaceBlocks.CANYON_CRYSTAL_CLUSTER.defaultBlockState();
			}
		}
	}

	/** What the rock round a hot place turns into: scorched, cracked with magma, and rich. */
	private BlockState hot(int x, int y, int z) {
		double r = t.hash3(x, y, z, 351);
		return (r < 0.004 ? SpaceBlocks.CRIMSONITE_ORE : r < 0.013 ? SpaceBlocks.ARES_CRYSTAL_ORE : r < 0.035 ? SpaceBlocks.MARTIAN_IRON_ORE
				: Math.abs(rock.getValue(x / 14.0, y / 14.0, z / 14.0)) < 0.035 ? Blocks.MAGMA_BLOCK : r < 0.5 ? Blocks.BASALT : SpaceBlocks.SCORCHED_ROCK).defaultBlockState();
	}

	private static boolean solid(BlockState s) {
		return s != null && !s.isAir() && s.getFluidState().isEmpty();
	}

	private void chamber(int x, int z, Column col, int minY, BlockState[] out) {
		double q = col.cone.distance(x, z) / CHAMBER_R;
		if (q > 1.1) {
			return;
		}
		double pillar = rock.getValue(x / 19.0 + 400, z / 19.0);
		for (int y = CHAMBER_Y - CHAMBER_H - 4; y <= CHAMBER_Y + CHAMBER_H + 4; y++) {
			double v = (y - CHAMBER_Y) / (double) CHAMBER_H, e = q * q + v * v + 0.12 * rock.getValue(x / 13.0, y / 13.0, z / 13.0);
			if (e > 1.12) {
				continue;
			}
			boolean shelf = y <= CHAMBER_LAVA + 2 && q > 0.74 || y <= CHAMBER_LAVA + 2 && pillar > 0.55;
			out[y - minY] = e > 1 || shelf || y < CHAMBER_LAVA - 5 ? hot(x, y, z)
					: (y <= CHAMBER_LAVA ? Blocks.LAVA : Blocks.AIR).defaultBlockState();
		}
	}

	// ---------------------------------------------------------------- lava tubes

	private Tubes tubes(Column col) {
		return tubes.computeIfAbsent(col.cell, k -> new Tubes(col.cone, k));
	}

	/** The mouths of a volcano's lava tubes on its slopes (x, y, z), lowest first. */
	public List<int[]> tubeMouths(long cell) {
		MarsMap.Spot s = map.layout(cell).olympus();
		return s == null ? List.of() : tubes.computeIfAbsent(cell, k -> new Tubes(s, k)).mouths;
	}

	private record Ball(double x, double y, double z, double r) {
	}

	/** One volcano's tubes as strings of balls, sorted by chunk. */
	/** The middle of lava tube {@code i} of a cell's Olympus, from its mouth inwards: x, y, z every 1.5 blocks or so. */
	public List<double[]> tubeWay(long cell, int i) {
		MarsMap.Spot s = map.layout(cell).olympus();
		return s == null ? List.of() : tubes.computeIfAbsent(cell, k -> new Tubes(s, k)).ways.get(i);
	}

	private final class Tubes {
		final List<List<double[]>> ways = new ArrayList<>();
		final Long2ObjectOpenHashMap<List<Ball>> byChunk = new Long2ObjectOpenHashMap<>();
		final List<int[]> mouths = new ArrayList<>();
		final MarsMap.Spot s;

		Tubes(MarsMap.Spot s, long cell) {
			this.s = s;
			double a0 = map.hash(cell, 1, 361) * 2 * Math.PI;
			mouth(a0, 385, cell);
			tube(a0, 385, mouths.get(0)[1] + 2, a0 + 0.6, 46, CHAMBER_LAVA + 6, 0.5, 0);
			mouth(a0 + 2.1, 305, cell);
			tube(a0 + 2.1, 305, mouths.get(1)[1] + 2, a0 + 3.3, radius(a0 + 3.3, 80), LEDGE_Y + 4, 0.35, 0);
			mouth(a0 + 4.2, 290, cell);
			tube(a0 + 4.2, 290, mouths.get(2)[1] + 2, a0 + 5.6, radius(a0 + 5.6, 80), LEDGE_Y + 4, 0.35, 0);
			tube(a0 + 1.5, 46, CHAMBER_LAVA + 6, a0 + 1.5 + 2.9 * Math.PI, radius(a0 + 1.5 + 2.9 * Math.PI, 80), LEDGE_Y + 4, 0, 46); // from the heart up to the lake
		}

		/** The real distance at which the pushed-about one is {@code d}. */
		double radius(double ang, double d) {
			double r = d;
			for (int k = 0; k < 6; k++) {
				r *= d / warp(s.x() + Math.cos(ang) * r, s.z() + Math.sin(ang) * r, r);
			}
			return r;
		}

		void mouth(double ang, double r, long cell) {
			int x = (int) Math.floor(s.x() + Math.cos(ang) * r), z = (int) Math.floor(s.z() + Math.sin(ang) * r);
			mouths.add(new int[] { x, t.column(x, z).top(), z });
		}

		void tube(double a0, double r0, double y0, double a1, double r1, double y1, double sway, double bulge) {
			double len = Math.hypot(Math.abs(a1 - a0) * ((r0 + r1) / 2 + bulge), r0 - r1);
			int n = (int) (len / 1.5);
			List<double[]> way = new ArrayList<>();
			ways.add(way);
			for (int i = -6; i <= n; i++) {
				double k = i / (double) n, in = Math.sin(Math.PI * Math.max(0, k));
				double ang = a0 + (a1 - a0) * k + sway * 0.22 * Math.sin(k * 15) * in;
				double r = r0 + (r1 - r0) * k + bulge * in + sway * 20 * Math.sin(k * 11) * in;
				double size = 5.2 + 1.1 * Math.sin(k * 23) + 2.5 * smooth(0.85, 1, Math.sin(k * 9 + a0));
				Ball b = new Ball(s.x() + Math.cos(ang) * r, y0 + (y1 - y0) * Math.max(0, k), s.z() + Math.sin(ang) * r, size);
				add(b);
				if (i >= 0) {
					way.add(new double[] { b.x, b.y, b.z });
				}
			}
		}

		void add(Ball b) {
			int p = (int) Math.ceil(b.r) + 3;
			for (int cx = (int) Math.floor(b.x) - p >> 4; cx <= (int) Math.floor(b.x) + p >> 4; cx++) {
				for (int cz = (int) Math.floor(b.z) - p >> 4; cz <= (int) Math.floor(b.z) + p >> 4; cz++) {
					byChunk.computeIfAbsent(ChunkPos.asLong(cx, cz), k -> new ArrayList<>()).add(b);
				}
			}
		}

		void carve(int x, int z, int minY, BlockState[] out) {
			List<Ball> balls = byChunk.get(ChunkPos.asLong(x >> 4, z >> 4));
			if (balls == null) {
				return;
			}
			for (int pass = 0; pass < 2; pass++) { // the baked shell first, so one ball's shell never blocks the next one's tube
				for (Ball b : balls) {
					double dx = x + 0.5 - b.x, dz = z + 0.5 - b.z, flat = dx * dx + dz * dz, r = pass == 0 ? b.r + 2.5 : b.r;
					if (flat > r * r) {
						continue;
					}
					double h = Math.sqrt(r * r - flat);
					int floor = (int) Math.floor(b.y - 3);
					for (int y = (int) Math.ceil(b.y - h); y <= b.y + h; y++) {
						BlockState was = out[y - minY];
						if (pass == 0) {
							if (solid(was)) {
								out[y - minY] = hot(x, y, z);
							}
						} else if (y > floor && solid(was)) {
							out[y - minY] = Blocks.AIR.defaultBlockState();
						}
					}
				}
			}
		}
	}

	// ---------------------------------------------------------------- crystal spikes

	/** A leaning crystal: its foot, direction (length 1), length and thickness. */
	public record Spike(double x, double y, double z, double dx, double dy, double dz, double length, double r) {
		public int reach() {
			return (int) Math.ceil(length) + 3;
		}

		/** The block at (bx, by, bz), or null outside it. */
		public BlockState at(int bx, int by, int bz) {
			double px = bx + 0.5 - x, py = by + 0.5 - y, pz = bz + 0.5 - z, k = px * dx + py * dy + pz * dz;
			if (k < -2 || k > length) {
				return null;
			}
			double w = r * Math.min(1, (1 - k / length) * 2.6), d2 = px * px + py * py + pz * pz - k * k;
			return d2 > w * w ? null : (k > length * 0.7 || d2 < 0.5 ? SpaceBlocks.BRIGHT_CANYON_CRYSTAL : SpaceBlocks.CANYON_CRYSTAL).defaultBlockState();
		}
	}

	/** Every crystal spike that can reach blocks x0..x1, z0..z1. */
	public void spikes(int x0, int x1, int z0, int z1, Consumer<Spike> out) {
		long cell = MarsMap.cell((x0 + x1) / 2.0);
		boolean any = false;
		for (long k = cell - 1; k <= cell + 1; k++) {
			any |= map.layout(k).crystal().distance((x0 + x1) / 2.0, (z0 + z1) / 2.0) < 560;
		}
		if (!any) {
			return;
		}
		int pad = 40;
		for (long i = Math.floorDiv(x0 - pad, SPIKE_CELL); i <= Math.floorDiv(x1 + pad, SPIKE_CELL); i++) {
			for (long j = Math.floorDiv(z0 - pad, SPIKE_CELL); j <= Math.floorDiv(z1 + pad, SPIKE_CELL); j++) {
				int x = (int) ((i + t.hash(i, j, 371)) * SPIKE_CELL), z = (int) ((j + t.hash(i, j, 372)) * SPIKE_CELL);
				if (rift(x, z) > 0.95) {
					continue;
				}
				Column c0 = t.column(x, z);
				if (c0.crystal < 0.8 || c0.fresh < 1) {
					continue;
				}
				double size = Math.pow(t.hash(i, j, 373), 1.6), dx = t.hash(i, j, 374) - 0.5, dz = t.hash(i, j, 375) - 0.5, dy = 1;
				if (c0.rift > 0.42) {
					// from the wall, out over the canyon
					dx = rift(x - 3, z) - rift(x + 3, z);
					dz = rift(x, z - 3) - rift(x, z + 3);
					double l = Math.max(1.0e-4, Math.hypot(dx, dz));
					dx /= l;
					dz /= l;
					dy = 0.25 + 0.5 * t.hash(i, j, 376);
				}
				double l = Math.sqrt(dx * dx + dy * dy + dz * dz);
				out.accept(new Spike(x + 0.5, c0.height - 1, z + 0.5, dx / l, dy / l, dz / l, 9 + 25 * size, 1.3 + 2.1 * size));
			}
		}
	}
}
