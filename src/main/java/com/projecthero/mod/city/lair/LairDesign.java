package com.projecthero.mod.city.lair;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.projecthero.mod.city.big.Kit;
import com.projecthero.mod.city.big.Model;
import com.projecthero.mod.city.big.Rng;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * City v2 part 6: the rooms of a hidden base, drawn on their own board. {@code y = 0} is the floor of the hall; the stairs come
 * down along its back wall. {@link Lair} turns it and puts it into the ground.
 */
public final class LairDesign {
	/** The hall with its walls. */
	public static final int W = 25;
	public static final int DEPTH = 21;
	public static final int H = 9;
	private static final Direction N = Direction.NORTH;
	private static final Direction S = Direction.SOUTH;
	private static final Direction E = Direction.EAST;
	private static final Direction WEST = Direction.WEST;

	/** Places in it, on the board. */
	public final Map<String, List<BlockPos>> places = new HashMap<>();
	public final Model model;

	private LairDesign(Model model, Map<String, List<BlockPos>> places) {
		this.model = model;
		this.places.putAll(places);
	}

	public List<BlockPos> at(String what) {
		return places.getOrDefault(what, List.of());
	}

	private record Paint(Block wall, Block wall2, Block floor, Block floor2, Block line, Block pillar, Block pillarLight, Block roof, Block stair, Block slab, Block lamp, Block glow, Block glass, Block bars) {
	}

	private static Paint paint(LairKind.Look l) {
		return switch (l) {
			case RED -> new Paint(Blocks.DEEPSLATE_BRICKS, Blocks.CRACKED_DEEPSLATE_BRICKS, Blocks.POLISHED_DEEPSLATE, Blocks.DEEPSLATE_TILES, Blocks.RED_CONCRETE, Blocks.RED_CONCRETE, Blocks.SHROOMLIGHT, Blocks.DEEPSLATE_TILES,
					Blocks.DEEPSLATE_BRICK_STAIRS, Blocks.DEEPSLATE_BRICK_SLAB, Blocks.SEA_LANTERN, Blocks.SHROOMLIGHT, Blocks.ORANGE_STAINED_GLASS, Blocks.IRON_BARS);
			case GREEN -> new Paint(Blocks.LIGHT_GRAY_CONCRETE, Blocks.WHITE_CONCRETE, Blocks.SMOOTH_QUARTZ, Blocks.WHITE_CONCRETE, Blocks.LIME_CONCRETE, Blocks.IRON_BLOCK, Blocks.VERDANT_FROGLIGHT, Blocks.GRAY_CONCRETE,
					Blocks.SMOOTH_QUARTZ_STAIRS, Blocks.SMOOTH_QUARTZ_SLAB, Blocks.SEA_LANTERN, Blocks.VERDANT_FROGLIGHT, Blocks.LIME_STAINED_GLASS, Blocks.IRON_BARS);
			case MOSS -> new Paint(Blocks.MOSSY_STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.MOSSY_COBBLESTONE, Blocks.STONE_BRICKS, Blocks.WAXED_OXIDIZED_CUT_COPPER, Blocks.WAXED_WEATHERED_CUT_COPPER, Blocks.OCHRE_FROGLIGHT, Blocks.CRACKED_STONE_BRICKS,
					Blocks.MOSSY_STONE_BRICK_STAIRS, Blocks.MOSSY_STONE_BRICK_SLAB, Blocks.OCHRE_FROGLIGHT, Blocks.OCHRE_FROGLIGHT, Blocks.GREEN_STAINED_GLASS, Blocks.IRON_BARS);
			case PURPLE -> new Paint(Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.POLISHED_BLACKSTONE, Blocks.DARK_OAK_PLANKS, Blocks.SPRUCE_PLANKS, Blocks.PURPLE_CONCRETE, Blocks.QUARTZ_PILLAR, Blocks.PEARLESCENT_FROGLIGHT, Blocks.POLISHED_BLACKSTONE,
					Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS, Blocks.POLISHED_BLACKSTONE_BRICK_SLAB, Blocks.PEARLESCENT_FROGLIGHT, Blocks.PEARLESCENT_FROGLIGHT, Blocks.PURPLE_STAINED_GLASS, Blocks.IRON_BARS);
		};
	}

	/** Where the top of the stairs is on the board for a hall {@code drop} below: the first of the 4 x 2 blocks that open (or the 2 x 2 wall). */
	public static BlockPos anchor(boolean door, int drop) {
		return door ? new BlockPos(W, drop + 1, 1) : new BlockPos(18, drop, 1);
	}

	/** The hall, {@code drop} blocks below its entrance. */
	public static LairDesign hall(LairKind kind, int drop, long seed) {
		Paint p = paint(kind.look);
		boolean door = kind.door();
		Kit k = new Kit(W + 1, DEPTH, 1, Math.max(H, drop + 4), new Rng(seed));
		Map<String, List<BlockPos>> at = new HashMap<>();
		// the shell and the space in it
		for (int y = -1; y <= H; y++) {
			for (int z = 0; z < DEPTH; z++) {
				for (int x = 0; x < W; x++) {
					boolean in = x > 0 && z > 0 && x < W - 1 && z < DEPTH - 1 && y > 0 && y < H;
					Block b = in ? Blocks.AIR : y == H ? p.roof : k.rng.below(5) == 0 ? p.wall2 : p.wall;
					k.set(x, y, z, b);
				}
			}
		}
		floor(k, p, kind);
		stairs(k, p, drop, door, at);
		// pillars with a light at eye level
		for (int x : new int[] {5, 11, 17}) {
			for (int z : new int[] {7, 14}) {
				k.fill(x, 1, z, x, H - 1, z, p.pillar);
				k.set(x, 3, z, p.pillarLight);
				k.set(x, H - 1, z, p.pillarLight);
				for (Direction d : Direction.Plane.HORIZONTAL) {
					k.set(x + d.getStepX(), 1, z + d.getStepZ(), Kit.stair(p.stair, d.getOpposite(), false));
					k.set(x + d.getStepX(), H - 1, z + d.getStepZ(), Kit.stair(p.stair, d.getOpposite(), true));
				}
			}
		}
		for (int x = 3; x < W - 2; x += 6) { // lights in the ceiling
			for (int z : new int[] {5, 10, 17}) {
				k.set(x, H, z, p.lamp);
				k.set(x + 1, H, z, p.lamp);
			}
		}
		screens(k, p, kind);
		cells(k, p, at);
		strongroom(k, p, at);
		switch (kind.look) {
			case RED -> workshop(k, p);
			case GREEN -> laboratory(k, p);
			case MOSS -> den(k, p);
			case PURPLE -> parlour(k, p);
		}
		// who stands where
		put(at, "boss", new BlockPos(10, 1, 15));
		put(at, "guard", new BlockPos(5, 1, 5), new BlockPos(9, 1, 10), new BlockPos(15, 1, 10), new BlockPos(20, 1, 6), new BlockPos(8, 1, 17), new BlockPos(14, 1, 17), new BlockPos(16, 1, 5), new BlockPos(3, 1, 10), new BlockPos(15, 1, 13),
				new BlockPos(11, 1, 5));
		// traps: plates on the straight way in, and beams across the hall
		int foot = Math.max(3, 22 - drop);
		put(at, "plate", new BlockPos(9, 1, 7), new BlockPos(15, 1, 7), new BlockPos(9, 1, 13), new BlockPos(15, 1, 15));
		for (BlockPos q : at.get("plate")) {
			k.set(q.getX(), 0, q.getZ(), p.line == Blocks.RED_CONCRETE ? Blocks.CHISELED_DEEPSLATE : Blocks.CHISELED_STONE_BRICKS);
			k.set(q.getX(), 1, q.getZ(), Blocks.HEAVY_WEIGHTED_PRESSURE_PLATE);
		}
		put(at, "beam", new BlockPos(foot > 14 ? 7 : 19, 1, 4), new BlockPos(foot > 14 ? 1 : 23, 1, 4), new BlockPos(1, 1, 9), new BlockPos(5, 1, 9));
		put(at, "middle", new BlockPos(12, 1, 10));
		put(at, "foot", new BlockPos(Math.max(1, 21 - drop), 1, 3));
		check(k, at);
		return new LairDesign(k.build(), at);
	}

	/** Nobody stands in a wall: a place that got furniture moves to the next free one. */
	private static void check(Kit k, Map<String, List<BlockPos>> at) {
		for (String s : new String[] {"boss", "guard", "foot", "middle"}) {
			List<BlockPos> l = at.get(s);
			for (int i = 0; l != null && i < l.size(); i++) {
				BlockPos b = l.get(i);
				search: for (int r = 0; r < 5; r++) {
					for (int dx = -r; dx <= r; dx++) {
						for (int dz = -r; dz <= r; dz++) {
							BlockPos q = b.offset(dx, 0, dz);
							if (k.free(q.getX(), q.getY(), q.getZ()) && k.free(q.getX(), q.getY() + 1, q.getZ()) && !k.free(q.getX(), q.getY() - 1, q.getZ()) && k.get(q.getX(), q.getY() - 1, q.getZ()).getFluidState().isEmpty()) {
								l.set(i, q);
								break search;
							}
						}
					}
				}
			}
		}
	}

	private static void put(Map<String, List<BlockPos>> at, String what, BlockPos... p) {
		at.computeIfAbsent(what, k -> new ArrayList<>()).addAll(List.of(p));
	}

	private static void floor(Kit k, Paint p, LairKind kind) {
		for (int z = 1; z < DEPTH - 1; z++) {
			for (int x = 1; x < W - 1; x++) {
				boolean band = kind.look != LairKind.Look.MOSS && (z == 4 || z == 10 || x == 8 || x == 18) && x < 19;
				k.set(x, 0, z, band ? p.line : (x / 3 + z / 3) % 2 == 0 ? p.floor : p.floor2);
			}
		}
		if (kind.look == LairKind.Look.MOSS) { // a gutter with water runs through it
			for (int x = 1; x < 19; x++) {
				k.set(x, 0, 10, x % 6 == 0 ? Kit.slab(Blocks.SPRUCE_SLAB, true) : Blocks.WATER.defaultBlockState());
				k.set(x, -1, 10, Blocks.STONE_BRICKS);
			}
			for (int x : new int[] {1, 13, 14, 15}) {
				k.set(x, 0, 10, Kit.slab(Blocks.SPRUCE_SLAB, true));
			}
		}
	}

	private static void stairs(Kit k, Paint p, int drop, boolean door, Map<String, List<BlockPos>> at) {
		int top = door ? drop + 4 : drop - 1;
		// the walls round the way down, where it is above the hall
		for (int i = -4; i <= drop; i++) {
			int x = 21 - i;
			if (x < 1 || x >= W) {
				continue;
			}
			int step = Math.min(drop, drop - i);
			for (int y = Math.max(H + 1, step - 1); y <= Math.min(top, step + 4); y++) {
				for (int z = 0; z <= 3; z++) {
					k.set(x, y, z, k.rng.below(5) == 0 ? p.wall2 : p.wall);
				}
			}
		}
		if (door) {
			for (int y = Math.max(H + 1, drop - 1); y <= drop + 4; y++) {
				k.fill(W - 1, y, 0, W - 1, y, 3, p.wall);
			}
			k.fill(22, drop, 1, W - 1, drop, 2, p.wall);
			k.fill(22, drop + 1, 1, W - 1, drop + 3, 2, Kit.AIR);
			if (drop < H) { // a landing with a rail
				k.fill(22, 1, 1, W - 2, drop - 1, 2, p.wall);
				k.fill(22, drop + 1, 3, W - 2, drop + 1, 3, Blocks.AIR);
			}
			for (int y = drop + 1; y <= drop + 2; y++) {
				for (int z = 1; z <= 2; z++) {
					k.set(W, y, z, Kit.AIR);
					put(at, "hatch", new BlockPos(W, y, z));
				}
			}
			put(at, "inside", new BlockPos(W - 2, drop + 1, 1));
			put(at, "outside", new BlockPos(W + 2, drop + 1, 1));
		}
		for (int i = 0; i < drop; i++) {
			int x = 21 - i;
			int y = drop - i;
			if (x < 1) {
				break;
			}
			for (int z = 1; z <= 2; z++) {
				k.set(x, y, z, Kit.stair(p.stair, E, false));
				k.fill(x, y + 1, z, x, Math.min(door ? drop + 3 : drop, y + 3), z, Kit.AIR);
				if (y - 1 >= 1) {
					k.fill(x, Math.max(1, y > H + 1 ? y - 1 : 1), z, x, y - 1, z, p.wall);
				}
			}
			if (y < H && y > 1) {
				k.set(x, y, 3, y % 3 == 0 ? p.glow : p.wall);
				for (int q = 1; q < y; q++) {
					k.set(x, q, 3, p.wall);
				}
			}
			if (i % 4 == 2) { // a lamp in the wall
				k.set(x, Math.min(y + 2, door ? drop + 3 : drop - 1), 0, p.glow);
			}
		}
		if (!door) {
			for (int x = 18; x <= 21; x++) {
				for (int z = 1; z <= 2; z++) {
					put(at, "hatch", new BlockPos(x, drop, z));
				}
			}
			put(at, "inside", new BlockPos(17, drop - 3, 1));
			put(at, "outside", new BlockPos(23, drop + 1, 1));
		}
	}

	/** The wall of screens and the table with the plans in front of it. */
	private static void screens(Kit k, Paint p, LairKind kind) {
		int z = DEPTH - 1;
		Block[] lit = switch (kind.look) {
			case RED -> new Block[] {Blocks.RED_CONCRETE, Blocks.ORANGE_CONCRETE, Blocks.BLACK_CONCRETE, Blocks.YELLOW_CONCRETE, Blocks.RED_STAINED_GLASS};
			case GREEN -> new Block[] {Blocks.LIME_CONCRETE, Blocks.CYAN_CONCRETE, Blocks.BLACK_CONCRETE, Blocks.LIGHT_BLUE_CONCRETE, Blocks.GREEN_CONCRETE};
			case MOSS -> new Block[] {Blocks.GREEN_CONCRETE, Blocks.BLACK_CONCRETE, Blocks.BLACK_CONCRETE, Blocks.YELLOW_CONCRETE, Blocks.BROWN_CONCRETE};
			case PURPLE -> new Block[] {Blocks.PURPLE_CONCRETE, Blocks.MAGENTA_CONCRETE, Blocks.BLACK_CONCRETE, Blocks.LIGHT_BLUE_CONCRETE, Blocks.BLACK_CONCRETE};
		};
		k.fill(5, 2, z, 15, 6, z, Blocks.BLACK_CONCRETE);
		for (int x = 5; x <= 15; x++) {
			for (int y = 3; y <= 6; y++) {
				k.set(x, y, z, x == 8 || x == 12 ? Blocks.BLACK_CONCRETE : k.rng.pick(lit));
			}
			k.set(x, 7, z, x % 2 == 1 ? p.lamp : Blocks.BLACK_CONCRETE);
			if (x % 5 != 0) {
				k.set(x, 1, z - 1, Kit.stair(p.stair, N, true));
			}
		}
		for (int x = 9; x <= 11; x++) {
			k.set(x, 1, 13, Blocks.CARTOGRAPHY_TABLE);
			k.set(x, 1, 12, Blocks.CARTOGRAPHY_TABLE);
		}
	}

	/** Three cells along one side. Their doors open when the base is beaten. */
	private static void cells(Kit k, Paint p, Map<String, List<BlockPos>> at) {
		for (int i = 0; i < 3; i++) {
			int z = 5 + i * 4;
			k.fill(20, 1, z, W - 2, 4, z, p.wall);
			k.fill(20, 5, z, W - 2, 5, z + 4, p.wall);
			k.fill(20, 1, z + 1, 20, 4, z + 3, p.bars);
			k.set(20, 1, z + 2, Kit.AIR);
			k.set(20, 2, z + 2, Kit.AIR);
			k.door(20, 1, z + 2, Blocks.IRON_DOOR, WEST, false);
			put(at, "cell_door", new BlockPos(20, 1, z + 2));
			put(at, "cell", new BlockPos(22, 1, z + 2));
			k.set(W - 2, 1, z + 1, Blocks.HAY_BLOCK);
			k.set(W - 2, 4, z + 2, p.glow);
			k.set(W - 2, 1, z + 3, Blocks.CAULDRON);
		}
		k.fill(20, 1, 17, W - 2, 4, 17, p.wall);
	}

	/** Behind bars in the corner: what they have stolen. The bars go up when the boss is down. */
	private static void strongroom(Kit k, Paint p, Map<String, List<BlockPos>> at) {
		int z = DEPTH - 2;
		k.fill(18, 1, 17, 18, 5, z, p.wall);
		k.fill(19, 5, 17, W - 2, 5, z, p.wall);
		k.fill(19, 1, 17, 19, 4, 17, p.wall); // up to the cells
		k.fill(18, 1, 18, 18, 3, z, Blocks.IRON_BARS);
		for (int y = 1; y <= 3; y++) {
			for (int q = 18; q <= z; q++) {
				put(at, "strongbars", new BlockPos(18, y, q));
			}
		}
		k.set(W - 2, 4, z, p.glow);
		k.set(20, 4, 18, p.glow);
		put(at, "vault", new BlockPos(W - 2, 1, 18));
		put(at, "vault2", new BlockPos(21, 1, z));
		k.set(22, 1, z, Blocks.GOLD_BLOCK);
		k.set(23, 1, z, Blocks.GOLD_BLOCK);
		k.set(23, 2, z, Blocks.YELLOW_CONCRETE);
		k.set(20, 1, z, Kit.slab(Blocks.SMOOTH_STONE_SLAB, false));
	}

	private static void workshop(Kit k, Paint p) {
		// the tank with the glow in it
		k.fill(1, 1, 14, 4, 1, 17, Blocks.POLISHED_BLACKSTONE);
		k.fill(1, 2, 14, 4, 6, 17, p.glass);
		k.fill(2, 2, 15, 3, 6, 16, Blocks.SHROOMLIGHT);
		k.fill(1, 7, 14, 4, 7, 17, Blocks.POLISHED_BLACKSTONE);
		k.fill(4, 1, 13, 4, 7, 13, Blocks.RED_CONCRETE);
		// crates, as they come in at night
		for (int[] c : new int[][] {{2, 6, 2}, {3, 6, 1}, {2, 7, 1}, {13, 5, 1}, {14, 5, 2}, {16, 18, 1}, {16, 19, 2}, {17, 19, 1}, {1, 12, 1}}) {
			for (int y = 1; y <= c[2]; y++) {
				k.add(c[0], y, c[1], y % 2 == 0 ? Blocks.RED_WOOL : Blocks.BARREL);
			}
		}
		k.set(5, 1, 19, Blocks.SMITHING_TABLE);
		k.set(4, 1, 19, Blocks.ANVIL);
		k.set(3, 1, 19, Kit.facing(Blocks.BLAST_FURNACE, N));
		k.set(2, 1, 19, Kit.facing(Blocks.BLAST_FURNACE, N));
	}

	private static void laboratory(Kit k, Paint p) {
		for (int i = 0; i < 3; i++) { // tubes with something in them
			int z = 12 + i * 3;
			k.set(2, 1, z, Blocks.IRON_BLOCK);
			for (Direction d : Direction.Plane.HORIZONTAL) {
				k.fill(2 + d.getStepX(), 2, z + d.getStepZ(), 2 + d.getStepX(), 4, z + d.getStepZ(), Blocks.LIME_STAINED_GLASS_PANE);
				k.set(2 + d.getStepX(), 1, z + d.getStepZ(), Blocks.GRAY_CONCRETE);
				k.set(2 + d.getStepX(), 5, z + d.getStepZ(), Blocks.GRAY_CONCRETE);
			}
			k.fill(2, 2, z, 2, 4, z, i == 1 ? Blocks.SLIME_BLOCK : Blocks.VERDANT_FROGLIGHT);
			k.set(2, 5, z, Blocks.IRON_BLOCK);
		}
		for (int x = 13; x <= 16; x++) {
			k.set(x, 1, 18, x == 14 ? Blocks.BREWING_STAND : x == 13 ? Blocks.LIME_CONCRETE : Blocks.SMOOTH_QUARTZ);
		}
		k.set(16, 2, 18, Blocks.POTTED_WARPED_FUNGUS);
		k.set(2, 1, 6, Blocks.CAULDRON);
		k.set(3, 1, 6, Blocks.SMOOTH_QUARTZ);
		k.set(3, 2, 6, Blocks.POTTED_RED_MUSHROOM);
		k.set(4, 1, 6, Blocks.BREWING_STAND);
		k.fill(13, 1, 5, 14, 2, 5, Blocks.REDSTONE_LAMP);
		k.fill(7, 1, 19, 8, 1, 19, Blocks.LIME_CONCRETE);
	}

	private static void den(Kit k, Paint p) {
		// a throne of scrap on a heap, pipes along the wall
		k.fill(1, 1, 13, 4, 1, 17, Blocks.MUD_BRICKS);
		k.fill(1, 2, 14, 2, 2, 16, Blocks.WAXED_WEATHERED_CUT_COPPER);
		k.set(1, 3, 15, Kit.stair(Blocks.WAXED_WEATHERED_CUT_COPPER_STAIRS, WEST, false));
		k.fill(1, 3, 14, 1, 5, 14, Blocks.WAXED_OXIDIZED_COPPER);
		k.fill(1, 3, 16, 1, 5, 16, Blocks.WAXED_OXIDIZED_COPPER);
		k.set(1, 5, 15, Blocks.OCHRE_FROGLIGHT);
		k.set(3, 2, 14, Blocks.SKELETON_SKULL);
		k.set(3, 2, 17, Blocks.CANDLE.defaultBlockState().setValue(net.minecraft.world.level.block.CandleBlock.CANDLES, 3).setValue(net.minecraft.world.level.block.CandleBlock.LIT, true));
		for (int y : new int[] {5, 6}) {
			for (int x = 1; x < 18; x++) {
				k.add(x, y, 19, Kit.axis(y == 5 ? Blocks.STRIPPED_WARPED_STEM : Blocks.STRIPPED_MANGROVE_LOG, Direction.Axis.X));
			}
		}
		for (int[] c : new int[][] {{2, 6}, {3, 6}, {14, 5}, {16, 18}, {17, 19}, {13, 18}}) {
			k.add(c[0], 1, c[1], k.rng.pick(Blocks.BARREL, Blocks.MUD, Blocks.COMPOSTER, Blocks.HAY_BLOCK));
		}
		for (int i = 0; i < 26; i++) {
			int x = 1 + k.rng.below(17);
			int z = 4 + k.rng.below(15);
			if (k.free(x, 1, z) && !k.free(x, 0, z) && z != 10) {
				k.set(x, 1, z, k.rng.pick(Blocks.MOSS_CARPET, Blocks.MOSS_CARPET, Blocks.POTTED_BROWN_MUSHROOM));
			}
		}
		for (int i = 0; i < 14; i++) {
			int x = 2 + k.rng.below(16);
			int z = 5 + k.rng.below(13);
			if (k.free(x, H - 1, z)) {
				k.set(x, H - 1, z, Blocks.COBWEB);
			}
		}
	}

	private static void parlour(Kit k, Paint p) {
		// a card table, sofas, a bar and a piano's worth of records
		for (int x = 2; x <= 4; x++) {
			for (int z = 13; z <= 15; z++) {
				k.set(x, 1, z, x == 3 && z == 14 ? Blocks.DARK_OAK_PLANKS.defaultBlockState() : Kit.slab(Blocks.DARK_OAK_SLAB, true));
				k.set(x, 2, z, x == 3 && z == 14 ? Blocks.CANDLE.defaultBlockState().setValue(net.minecraft.world.level.block.CandleBlock.CANDLES, 4).setValue(net.minecraft.world.level.block.CandleBlock.LIT, true) : Blocks.GREEN_CARPET.defaultBlockState());
			}
		}
		k.set(3, 1, 12, Kit.stair(Blocks.CRIMSON_STAIRS, N, false));
		k.set(3, 1, 16, Kit.stair(Blocks.CRIMSON_STAIRS, S, false));
		k.set(5, 1, 14, Kit.stair(Blocks.CRIMSON_STAIRS, E, false));
		for (int x = 1; x <= 4; x++) {
			k.set(x, 1, 18, x == 4 ? Blocks.JUKEBOX : Blocks.POLISHED_BLACKSTONE);
			k.set(x, 2, 19, Blocks.BOOKSHELF);
			k.set(x, 1, 19, Blocks.BOOKSHELF);
			k.set(x, 3, 19, x % 2 == 0 ? Blocks.PEARLESCENT_FROGLIGHT : Blocks.BOOKSHELF);
		}
		for (int x = 13; x <= 15; x++) {
			k.set(x, 1, 18, Kit.stair(Blocks.CRIMSON_STAIRS, S, false));
		}
		for (int z = 5; z <= 9; z++) {
			for (int x = 8; x <= 16; x++) {
				if (k.free(x, 1, z)) {
					k.set(x, 1, z, x == 8 || x == 16 || z == 5 || z == 9 ? Blocks.MAGENTA_CARPET : Blocks.PURPLE_CARPET);
				}
			}
		}
		k.set(2, 1, 6, Blocks.LODESTONE);
		k.set(2, 2, 6, Blocks.AMETHYST_CLUSTER);
	}

	// ---------------------------------------------------------------- the penthouse

	/** A flat's big room, {@code w x h x d} inside its walls, made over. Cells left out stay as they are. */
	public static LairDesign flat(int w, int h, int d, long seed) {
		Paint p = paint(LairKind.Look.PURPLE);
		Kit k = new Kit(w, d, 1, h, new Rng(seed));
		Map<String, List<BlockPos>> at = new HashMap<>();
		k.fill(0, 1, 0, w - 1, h, d - 1, Kit.AIR);
		for (int z = 0; z < d; z++) {
			for (int x = 0; x < w; x++) {
				boolean rim = x == 0 || z == 0 || x == w - 1 || z == d - 1;
				k.set(x, 0, z, rim ? Blocks.PURPLE_CONCRETE : (x + z) % 2 == 0 ? Blocks.POLISHED_BLACKSTONE : Blocks.BLACK_CONCRETE);
				if (!rim && x > w / 2 - 4 && x < w / 2 + 4 && z > 2 && z < d - 2) {
					k.set(x, 1, z, x == w / 2 - 3 || x == w / 2 + 3 ? Blocks.MAGENTA_CARPET : Blocks.PURPLE_CARPET);
				}
			}
		}
		// her desk by the window, the plans, the strongbox
		int m = w / 2;
		for (int x = m - 1; x <= m + 1; x++) {
			k.set(x, 1, d - 3, Kit.slab(Blocks.POLISHED_BLACKSTONE_SLAB, true));
		}
		k.set(m, 1, d - 2, Kit.stair(Blocks.CRIMSON_STAIRS, S, false));
		k.set(m - 1, 2, d - 3, Blocks.CANDLE.defaultBlockState().setValue(net.minecraft.world.level.block.CandleBlock.CANDLES, 3).setValue(net.minecraft.world.level.block.CandleBlock.LIT, true));
		for (int z = 3; z < d - 3; z += 4) { // columns of light
			for (int x : new int[] {1, w - 2}) {
				k.set(x, 1, z, Blocks.POLISHED_BLACKSTONE);
				k.set(x, 2, z, Blocks.PEARLESCENT_FROGLIGHT);
				k.fill(x, 3, z, x, h, z, Blocks.POLISHED_BLACKSTONE);
			}
		}
		for (int z = 5; z < d - 4; z += 4) {
			k.set(1, 1, z, Blocks.CARTOGRAPHY_TABLE);
			k.set(w - 2, 1, z, Kit.stair(Blocks.CRIMSON_STAIRS, E, false));
			k.set(w - 2, 1, z + 1, Kit.stair(Blocks.CRIMSON_STAIRS, E, false));
		}
		// a cage in the corner, and what she keeps behind bars in the other
		k.fill(w - 5, 1, d - 4, w - 5, h, d - 1, Blocks.IRON_BARS);
		k.fill(w - 5, 1, d - 4, w - 1, h, d - 4, Blocks.IRON_BARS);
		k.set(w - 5, 1, d - 2, Kit.AIR);
		k.set(w - 5, 2, d - 2, Kit.AIR);
		k.door(w - 5, 1, d - 2, Blocks.IRON_DOOR, WEST, false);
		put(at, "cell_door", new BlockPos(w - 5, 1, d - 2));
		put(at, "cell", new BlockPos(w - 3, 1, d - 2));
		k.fill(4, 1, d - 4, 4, h, d - 1, Blocks.IRON_BARS);
		k.fill(0, 1, d - 4, 4, h, d - 4, Blocks.IRON_BARS);
		for (int y = 1; y <= h; y++) {
			for (int z = d - 3; z <= d - 1; z++) {
				put(at, "strongbars", new BlockPos(4, y, z));
			}
		}
		put(at, "vault", new BlockPos(0, 1, d - 2));
		put(at, "vault2", new BlockPos(2, 1, d - 1));
		k.set(0, 1, d - 1, Blocks.GOLD_BLOCK);
		k.set(1, 1, d - 1, Blocks.GOLD_BLOCK);
		put(at, "boss", new BlockPos(m, 1, d - 5));
		put(at, "guard", new BlockPos(m - 3, 1, 4), new BlockPos(m + 3, 1, 4), new BlockPos(3, 1, d / 2), new BlockPos(w - 4, 1, d / 2), new BlockPos(m - 2, 1, d - 6), new BlockPos(m + 2, 1, d - 6), new BlockPos(3, 1, 3), new BlockPos(w - 4, 1, 3));
		put(at, "plate", new BlockPos(m, 1, 5), new BlockPos(m - 2, 1, 7));
		for (BlockPos q : at.get("plate")) {
			k.set(q.getX(), 1, q.getZ(), Blocks.HEAVY_WEIGHTED_PRESSURE_PLATE);
		}
		put(at, "beam", new BlockPos(2, 1, d / 2 - 1), new BlockPos(w - 3, 1, d / 2 - 1));
		put(at, "middle", new BlockPos(m, 1, d / 2));
		put(at, "foot", new BlockPos(m, 1, 2));
		put(at, "inside", new BlockPos(m, 1, 1));
		check(k, at);
		return new LairDesign(k.build(), at);
	}

	/** Its blocks, one by one: null where it leaves everything as it was. */
	public BlockState state(int x, int y, int z, int turn) {
		return model.at(x, y, z, turn);
	}
}
