package com.projecthero.mod.city.big;

import java.util.LinkedHashMap;
import java.util.Map;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Turns a {@link CityPlan} into blocks, one chunk at a time: the ground, streets, water and bridges, what is below, then the buildings. */
public final class CityPainter {
	/** The City stands on this many blocks of its own ground, so no cave opens under a street. */
	private static final int FOUNDATION = 13;
	private static final BlockState DIRT = Blocks.DIRT.defaultBlockState();
	private static final BlockState STONE = Blocks.STONE.defaultBlockState();
	private static final BlockState GRASS = Blocks.GRASS_BLOCK.defaultBlockState();
	private static final BlockState WATER = Blocks.WATER.defaultBlockState();

	private CityPainter() {
	}

	private static int hash(int u, int v, int salt) {
		return (int) (Rng.mix(u * 0x9E3779B97F4A7C15L ^ v * 0xC2B2AE3D27D4EB4FL ^ salt * 0x165667B19E3779F9L) >>> 40);
	}

	/** One of {@code mix} for a cell; the first ones come up more often. */
	static BlockState mix(int u, int v, int salt, Block... mix) {
		int h = hash(u, v, salt);
		return mix[Math.min(h % mix.length, (h >> 8) % mix.length)].defaultBlockState();
	}

	/**
	 * Paints one chunk.
	 *
	 * @param natural the natural ground's top block per column (x + z * 16), needed only for the wild outer edge; null to
	 *                go by the plan's own estimate
	 */
	public static ChunkCanvas paint(CityPlan plan, int chunkX, int chunkZ, int[] natural) {
		int low = Underground.lowest(plan) - 2;
		ChunkCanvas c = new ChunkCanvas(plan, chunkX, chunkZ, low, plan.maxLevel() + 150 - low);
		for (int b = 0; b < 16; b++) {
			for (int a = 0; a < 16; a++) {
				int u = c.u0 + a;
				int v = c.v0 + b;
				if (u >= -plan.half && v >= -plan.half && u < plan.half && v < plan.half) {
					column(plan, c, u, v, b * 16 + a, natural == null ? (int) Math.floor(plan.terrain.at(u, v)) : natural[b * 16 + a]);
				}
			}
		}
		c.pen = ChunkCanvas.BUILDING;
		Underground.paint(plan, c);
		CityProps.paint(plan, c);
		int[] near = plan.lotsNear(chunkX, chunkZ);
		for (int i : near) {
			Lot l = plan.lots.get(i);
			c.model(Models.of(l), l, i);
		}
		Underground.shafts(plan, c);
		return c;
	}

	private static void column(CityPlan plan, ChunkCanvas c, int u, int v, int col, int natural) {
		c.pen = ChunkCanvas.GROUND;
		byte s = plan.surfaceAt(u, v);
		double ground = plan.groundAt(u, v);
		double wild = plan.wildness(u, v);
		boolean wet = plan.water(u, v);
		if (s == CityPlan.FIELD || s == CityPlan.COUNTRY || s == CityPlan.RIVER && outside(plan, u, v)) {
			outskirts(plan, c, u, v, col, natural, s, ground, wild, wet);
			return;
		}
		int g = (int) Math.floor(ground + 0.26);
		boolean half = ground - g > 0.24;
		c.clearAbove[col] = g;
		Road r = plan.roadAt(u, v);
		if (wet) {
			int bed = bed(plan, u, v);
			c.fill(u, bed - 5, v, u, bed - 1, v, STONE);
			c.set(u, bed, v, mix(u, v, 3, Blocks.GRAVEL, Blocks.SAND, Blocks.CLAY));
			c.fill(u, bed + 1, v, u, Terrain.SEA, v, WATER);
			c.clearAbove[col] = Terrain.SEA;
			if (r != null) {
				bridge(c, r, u, v, g, bed);
			} else {
				return;
			}
		} else {
			c.fill(u, g - FOUNDATION, v, u, g - 4, v, STONE);
			c.fill(u, g - 3, v, u, g - 1, v, DIRT);
			if (s == CityPlan.QUAY) {
				c.fill(u, Math.min(g, Terrain.SEA) - 12, v, u, g - 1, v, Blocks.STONE_BRICKS);
			}
		}
		District d = plan.districtAt(u, v);
		BlockState top;
		Block step = null;
		switch (s) {
			case CityPlan.AVENUE, CityPlan.LINE, CityPlan.CROSSWALK, CityPlan.STREET -> {
				boolean cobbled = s == CityPlan.STREET && (d == District.OLD_TOWN || d == District.HILL);
				top = s == CityPlan.LINE ? Blocks.YELLOW_CONCRETE.defaultBlockState() : s == CityPlan.CROSSWALK ? Blocks.WHITE_CONCRETE.defaultBlockState()
						: cobbled ? mix(u, v, 1, Blocks.COBBLESTONE, Blocks.ANDESITE, Blocks.STONE, Blocks.COBBLESTONE)
						: asphalt(u, v);
				step = cobbled ? Blocks.COBBLESTONE_SLAB : Blocks.DEEPSLATE_TILE_SLAB;
				if (s != CityPlan.LINE && s != CityPlan.CROSSWALK && !cobbled && sloped(plan, u, v)) {
					top = Blocks.DEEPSLATE_TILES.defaultBlockState();
				}
			}
			case CityPlan.KERB -> {
				top = Blocks.POLISHED_ANDESITE.defaultBlockState();
				step = Blocks.POLISHED_ANDESITE_SLAB;
			}
			case CityPlan.PAVEMENT -> {
				boolean joint = Math.floorMod(r != null && r.alongX() ? u : v, 4) == 0;
				top = switch (d) {
					case OLD_TOWN -> mix(u, v, 1, Blocks.STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS, Blocks.ANDESITE);
					case HILL -> (joint ? Blocks.STONE_BRICKS : Blocks.POLISHED_DIORITE).defaultBlockState();
					case INDUSTRIAL -> mix(u, v, 1, Blocks.SMOOTH_STONE, Blocks.STONE, Blocks.ANDESITE);
					default -> (joint ? Blocks.STONE_BRICKS : Blocks.SMOOTH_STONE).defaultBlockState();
				};
				step = Blocks.SMOOTH_STONE_SLAB;
			}
			case CityPlan.ALLEY -> {
				top = mix(u, v, 1, Blocks.COBBLESTONE, Blocks.GRAVEL, Blocks.ANDESITE, Blocks.COARSE_DIRT);
				step = Blocks.COBBLESTONE_SLAB;
			}
			case CityPlan.WALK -> {
				top = switch (d) {
					case DOWNTOWN, CAMPUS -> (Math.floorMod(u + v, 3) == 0 ? Blocks.STONE_BRICKS : Blocks.POLISHED_ANDESITE).defaultBlockState();
					case HILL -> mix(u, v, 1, Blocks.BRICKS, Blocks.BRICKS, Blocks.GRANITE);
					case OLD_TOWN, MARKET -> mix(u, v, 1, Blocks.COBBLESTONE, Blocks.STONE_BRICKS, Blocks.ANDESITE, Blocks.MOSSY_COBBLESTONE);
					case INDUSTRIAL -> mix(u, v, 1, Blocks.GRAVEL, Blocks.ANDESITE, Blocks.STONE);
					default -> mix(u, v, 1, Blocks.DIRT_PATH, Blocks.DIRT_PATH, Blocks.GRAVEL);
				};
				step = Blocks.STONE_BRICK_SLAB;
			}
			case CityPlan.QUAY -> top = mix(u, v, 1, Blocks.STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.POLISHED_ANDESITE);
			default -> top = GRASS;
		}
		if (top.is(Blocks.DIRT_PATH) && wet) {
			top = Blocks.SPRUCE_PLANKS.defaultBlockState();
		}
		c.pen = s == CityPlan.GREEN || s == CityPlan.BANDS ? ChunkCanvas.GROUND : ChunkCanvas.ROAD;
		c.set(u, g, v, top);
		if (half && step != null) {
			c.set(u, g + 1, v, step.defaultBlockState());
			c.clearAbove[col] = g + 1;
		}
		if (s == CityPlan.QUAY && (plan.water(u - 1, v) || plan.water(u + 1, v) || plan.water(u, v - 1) || plan.water(u, v + 1)) && d != District.INDUSTRIAL) {
			c.set(u, g + 1, v, joined(Blocks.STONE_BRICK_WALL, plan, u, v, (a, b) -> plan.surfaceAt(a, b) == CityPlan.QUAY
					&& (plan.water(a - 1, b) || plan.water(a + 1, b) || plan.water(a, b - 1) || plan.water(a, b + 1))));
		}
	}

	@FunctionalInterface
	interface Cells {
		boolean at(int u, int v);
	}

	/** A railing post joined up with its neighbours. */
	static BlockState joined(Block b, CityPlan plan, int u, int v, Cells more) {
		return rail(b, more.at(u, v - 1), more.at(u + 1, v), more.at(u, v + 1), more.at(u - 1, v));
	}

	static BlockState rail(Block b, boolean n, boolean e, boolean s, boolean w) {
		BlockState st = b.defaultBlockState();
		if (b instanceof net.minecraft.world.level.block.WallBlock) {
			var low = net.minecraft.world.level.block.state.properties.WallSide.LOW;
			var none = net.minecraft.world.level.block.state.properties.WallSide.NONE;
			boolean straight = n && s && !e && !w || e && w && !n && !s;
			return st.setValue(net.minecraft.world.level.block.WallBlock.NORTH_WALL, n ? low : none).setValue(net.minecraft.world.level.block.WallBlock.EAST_WALL, e ? low : none)
					.setValue(net.minecraft.world.level.block.WallBlock.SOUTH_WALL, s ? low : none).setValue(net.minecraft.world.level.block.WallBlock.WEST_WALL, w ? low : none)
					.setValue(net.minecraft.world.level.block.WallBlock.UP, !straight);
		}
		return st.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.NORTH, n).setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.EAST, e)
				.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.SOUTH, s).setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.WEST, w);
	}

	static BlockState asphalt(int u, int v) {
		int h = hash(u, v, 9) % 100;
		return (h < 7 ? Blocks.GRAY_CONCRETE_POWDER : h < 11 ? Blocks.ANDESITE : Blocks.GRAY_CONCRETE).defaultBlockState();
	}

	private static boolean sloped(CityPlan plan, int u, int v) {
		return plan.groundAt(u - 2, v) != plan.groundAt(u + 2, v) || plan.groundAt(u, v - 2) != plan.groundAt(u, v + 2);
	}

	private static boolean outside(CityPlan plan, int u, int v) {
		return Math.max(Math.max(u, -u - 1), Math.max(v, -v - 1)) >= plan.core;
	}

	/** The river's bed: as deep as the land says, within reason. */
	static int bed(CityPlan plan, int u, int v) {
		return Math.max(Terrain.SEA - 8, Math.min(Terrain.SEA - 2, (int) Math.floor(plan.terrain.at(u, v)) - 1));
	}

	/** A street over water: a deck, a beam under it, piers every 12 blocks and a railing on both sides. */
	private static void bridge(ChunkCanvas c, Road r, int u, int v, int g, int bed) {
		c.pen = ChunkCanvas.ROAD;
		int along = r.alongX() ? u : v;
		int side = (r.alongX() ? v : u) - r.c();
		boolean big = r.kind() == Road.Kind.AVENUE || r.kind() == Road.Kind.STREET;
		Block stone = big ? Blocks.STONE_BRICKS : Blocks.SPRUCE_PLANKS;
		if (g - 1 > Terrain.SEA) {
			c.set(u, g - 1, v, stone);
		}
		int at = Math.floorMod(along, 12);
		if (at <= 1 && (Math.abs(side) >= r.kind().half - 1 || Math.abs(side) <= 1)) {
			c.fill(u, bed, v, u, g - 1, v, big ? Blocks.STONE_BRICKS : Blocks.SPRUCE_LOG);
		} else if ((at == 2 || at == 11) && g - 2 > Terrain.SEA && big) {
			c.set(u, g - 2, v, stone);
		}
		if (Math.abs(side) == r.kind().half) {
			Block rail = big ? Blocks.STONE_BRICK_WALL : Blocks.SPRUCE_FENCE;
			CityPlan plan = c.plan;
			Cells more = (a, b) -> {
				Road o = plan.roadAt(a, b);
				return o != null && plan.water(a, b) && Math.abs((o.alongX() ? b : a) - o.c()) == o.kind().half;
			};
			// no railing across the mouth of a street that leaves the bridge
			for (int k = 0; k < 4; k++) {
				Direction f = Direction.from2DDataValue(k);
				int a = u + f.getStepX();
				int b = v + f.getStepZ();
				Road o = plan.roadAt(a, b);
				if ((f.getAxis() == Direction.Axis.X) != r.alongX() && o != null && o != r && Math.signum((r.alongX() ? b : a) - r.c()) == Math.signum(side)
						&& Math.abs((r.alongX() ? b : a) - r.c()) > r.kind().half) {
					return;
				}
			}
			c.set(u, g + 1, v, joined(rail, plan, u, v, more));
		}
	}

	/** Fields and country roads: level near the City, then running out into the land as it was. */
	private static void outskirts(CityPlan plan, ChunkCanvas c, int u, int v, int col, int natural, byte s, double ground, double wild, boolean wet) {
		double est = plan.terrain.at(u, v);
		double own = ground;
		if (wet) {
			own = bed(plan, u, v);
		} else if (s != CityPlan.COUNTRY) {
			// banks slope down to the water instead of dropping off
			own = Math.max(Terrain.SEA, Math.min(ground, Terrain.SEA + (est - (Terrain.SEA - 1)) * 1.6));
		}
		int top = (int) Math.floor(own * (1 - wild) + natural * wild + 0.5);
		if (wild >= 0.999) {
			return;
		}
		boolean road = s == CityPlan.COUNTRY;
		if (road && top <= Terrain.SEA) {
			// a plank causeway where the road meets water
			int deck = Math.max(Terrain.SEA + 1, (int) Math.floor(ground * (1 - wild) + (Terrain.SEA + 1) * wild + 0.5));
			c.set(u, deck, v, Blocks.SPRUCE_PLANKS);
			c.clearAbove[col] = deck;
			return;
		}
		c.fill(u, top - 8, v, u, top - 4, v, STONE);
		c.fill(u, top - 3, v, u, top - 1, v, DIRT);
		boolean under = top < Terrain.SEA;
		c.pen = road ? ChunkCanvas.ROAD : ChunkCanvas.GROUND;
		c.set(u, top, v, road ? mix(u, v, 1, Blocks.DIRT_PATH, Blocks.DIRT_PATH, Blocks.COARSE_DIRT, Blocks.GRAVEL) : under ? mix(u, v, 3, Blocks.GRAVEL, Blocks.SAND, Blocks.DIRT) : GRASS);
		if (under) {
			c.fill(u, top + 1, v, u, Terrain.SEA, v, WATER);
			c.clearAbove[col] = Terrain.SEA;
		} else {
			c.clearAbove[col] = top;
		}
	}

	// ---------------------------------------------------------------- "what belongs here?"

	private record Key(long city, long chunk) {
	}

	private static final Map<Key, ChunkCanvas> RECENT = new LinkedHashMap<>(64, 0.75f, true) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<Key, ChunkCanvas> eldest) {
			return size() > 48;
		}
	};

	/** The painted chunk, kept for a while: for asking about single blocks. */
	public static ChunkCanvas canvas(CityPlan plan, int chunkX, int chunkZ, int[] natural) {
		Key k = new Key(plan.id() ^ plan.seed, net.minecraft.world.level.ChunkPos.asLong(chunkX, chunkZ));
		synchronized (RECENT) {
			ChunkCanvas c = RECENT.get(k);
			if (c != null) {
				return c;
			}
		}
		ChunkCanvas c = paint(plan, chunkX, chunkZ, natural);
		synchronized (RECENT) {
			RECENT.put(k, c);
		}
		return c;
	}

	public static void clear() {
		synchronized (RECENT) {
			RECENT.clear();
		}
	}
}
