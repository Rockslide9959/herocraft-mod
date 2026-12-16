package com.projecthero.mod.loot.sites;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * v0.18.7: one themed set piece per Tier 2 site, drawn in the annex's set-piece room (an undercroft, an upper storey or a
 * side wing). Room coordinates: x -4..4, z -3..3, y 0..3 (floor y -1, ceiling y 4). The back-left corner (-4, -3) holds
 * the stash barrel and the front-right corner (4, 3) the room's guard, so pieces leave those free.
 */
final class SetPieces {
	/** Where a piece's blocks go (room coordinates). */
	interface Put {
		void put(int dx, int dy, int dz, BlockState s);
	}

	private SetPieces() {
	}

	private static BlockState s(Block b) {
		return b.defaultBlockState();
	}

	static void draw(SiteTheme theme, Put o, long seed) {
		switch (theme) {
			case DIG_SITE -> digSite(o, seed);
			case FALLEN_LANTERN_SITE -> lanternShrine(o);
			case GAMMA_LAB -> gammaCell(o, seed);
			case GEOLOGICAL_SITE -> geode(o);
			case GOVERNMENT_SITE -> records(o);
			case GRAVEYARD -> catacomb(o);
			case HYDROSTATIC_FACILITY -> pumpRoom(o);
			case KRYPTONITE_CRATER -> crystalCavern(o, seed);
			case METEOR_IMPACT -> meteorChunk(o, seed);
			case MJOLNIR_CRATER -> frostShrine(o);
			case NOVA_POD_SITE -> podBay(o);
			case POWER_STATION -> turbineHall(o);
			case RESEARCH_FACILITY -> robotBay(o);
			case STEEL_CRASH_SITE -> capsule(o);
			case SYMBIOTE_LAB -> gooTank(o, seed);
			case SYMBIOTE_METEOR -> blackMeteor(o, seed);
			case TEMPLE_OF_KHONSHU -> moonAltar(o);
			case TOMB_OF_NABU -> sorcerersStudy(o);
			case VIGILANTE_SAFEHOUSE -> opsRoom(o);
		}
	}

	private static double noise(long seed, int x, int z, int salt) {
		long h = seed ^ (x * 73856093L) ^ (z * 19349663L) ^ (salt * 83492791L);
		h = (h ^ (h >>> 33)) * 0xff51afd7ed558ccdL;
		h = (h ^ (h >>> 33)) * 0xc4ceb9fe1a85ec53L;
		return ((h ^ (h >>> 33)) >>> 11) / (double) (1L << 53);
	}

	private static BlockState candle(int n) {
		return Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, Math.max(1, Math.min(4, n))).setValue(CandleBlock.LIT, true);
	}

	private static BlockState hanging(Block b) {
		return b.defaultBlockState().setValue(LanternBlock.HANGING, true);
	}

	private static BlockState facing(Block b, Direction d) {
		return b.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, d);
	}

	private static BlockState up(Block b) {
		return b.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP);
	}

	private static BlockState topSlab(Block b) {
		return b.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
	}

	private static void column(Put o, int x, int z, int y0, int y1, BlockState s) {
		for (int y = y0; y <= y1; y++) {
			o.put(x, y, z, s);
		}
	}

	private static void floor(Put o, int x0, int z0, int x1, int z1, BlockState s) {
		for (int x = x0; x <= x1; x++) {
			for (int z = z0; z <= z1; z++) {
				o.put(x, -1, z, s);
			}
		}
	}

	// ---------------------------------------------------------------- the pieces

	/** Dig Site: an excavation trench in the floor with a half-dug fossil, suspicious sand to brush, scaffolding. */
	private static void digSite(Put o, long seed) {
		for (int x = -3; x <= 2; x++) {
			for (int z = -2; z <= 1; z++) {
				o.put(x, -1, z, Blocks.AIR.defaultBlockState());
				o.put(x, -2, z, noise(seed, x, z, 3) < 0.35 ? s(Blocks.SUSPICIOUS_SAND) : s(Blocks.SAND));
				o.put(x, -3, z, s(Blocks.SANDSTONE));
			}
		}
		for (int x = -2; x <= 1; x++) {
			o.put(x, -2, 0, Blocks.BONE_BLOCK.defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.X));
		}
		o.put(-3, -2, -1, Blocks.BONE_BLOCK.defaultBlockState());
		o.put(-3, -1, -1, s(Blocks.SKELETON_SKULL));
		column(o, 3, -2, 0, 2, s(Blocks.SCAFFOLDING));
		column(o, 3, 1, 0, 1, s(Blocks.SCAFFOLDING));
		o.put(-4, 0, 2, s(Blocks.CRAFTING_TABLE));
		o.put(-3, 0, 3, s(Blocks.CHISELED_SANDSTONE));
		o.put(-3, 1, 3, s(Blocks.FLOWER_POT));
		o.put(0, 3, -1, hanging(Blocks.LANTERN));
		o.put(1, 0, 3, s(Blocks.DECORATED_POT));
	}

	/** Fallen Lantern Site: a cracked power battery on a dais, green flame candles, emerald inlay. */
	private static void lanternShrine(Put o) {
		floor(o, -2, -2, 2, 2, s(Blocks.POLISHED_ANDESITE));
		for (int[] c : new int[][] { { -2, -2 }, { 2, -2 }, { -2, 2 }, { 2, 2 } }) {
			o.put(c[0], -1, c[1], s(Blocks.EMERALD_BLOCK));
			o.put(c[0], 0, c[1], candle(3).setValue(CandleBlock.LIT, true));
		}
		o.put(0, 0, 0, s(Blocks.POLISHED_DEEPSLATE));
		column(o, 0, 0, 1, 2, s(Blocks.LIME_STAINED_GLASS));
		o.put(0, 3, 0, s(Blocks.OCHRE_FROGLIGHT));
		for (int[] c : new int[][] { { -1, 0 }, { 1, 0 }, { 0, -1 }, { 0, 1 } }) {
			o.put(c[0], 0, c[1], s(Blocks.LIME_STAINED_GLASS_PANE));
			o.put(c[0], 1, c[1], c[0] == 1 ? s(Blocks.AIR) : s(Blocks.LIME_STAINED_GLASS_PANE)); // the crack
		}
		o.put(1, 0, -1, s(Blocks.VERDANT_FROGLIGHT));
		o.put(-4, 0, 2, facing(Blocks.LECTERN, Direction.EAST));
		o.put(4, 0, -3, s(Blocks.GREEN_GLAZED_TERRACOTTA));
	}

	/** Gamma Lab: a containment cell -- a smashed glass tank streaked with gamma residue, bars, warning stripes. */
	private static void gammaCell(Put o, long seed) {
		for (int x = -4; x <= 4; x++) {
			o.put(x, -1, 3, ((x & 1) == 0) ? s(Blocks.YELLOW_CONCRETE) : s(Blocks.BLACK_CONCRETE));
		}
		for (int x = -2; x <= 2; x++) {
			for (int z = -3; z <= 1; z++) {
				boolean wall = Math.abs(x) == 2 || z == -3 || z == 1;
				if (wall) {
					for (int y = 0; y <= 2; y++) {
						boolean broken = z == 1 && x >= 0 && y <= 1 || noise(seed, x * 7 + y, z, 11) < 0.15;
						o.put(x, y, z, broken ? s(Blocks.AIR) : s(Blocks.LIME_STAINED_GLASS));
					}
					o.put(x, 3, z, s(Blocks.IRON_BLOCK));
				} else {
					o.put(x, -1, z, noise(seed, x, z, 12) < 0.5 ? s(Blocks.LIME_CONCRETE_POWDER) : s(Blocks.GREEN_CONCRETE_POWDER));
				}
			}
		}
		o.put(1, 0, 2, s(Blocks.LIME_STAINED_GLASS_PANE));
		o.put(2, 0, 2, s(Blocks.GLASS_PANE));
		o.put(0, 3, -1, s(Blocks.SEA_LANTERN));
		o.put(0, 0, -1, s(Blocks.CHAIN));
		o.put(0, 1, -1, s(Blocks.CHAIN));
		column(o, -4, 0, 0, 2, s(Blocks.IRON_BARS));
		column(o, -4, 1, 0, 2, s(Blocks.IRON_BARS));
		o.put(4, 0, -2, s(Blocks.BREWING_STAND));
		o.put(3, 0, -3, up(Blocks.BARREL));
		o.put(4, 1, 0, s(Blocks.REDSTONE_LAMP).setValue(BlockStateProperties.LIT, true));
		o.put(4, 0, 0, s(Blocks.REDSTONE_BLOCK));
	}

	/** Geological Site: a cut-open geode on the floor, a core-drill rig, sample racks. */
	private static void geode(Put o) {
		for (int x = -3; x <= 1; x++) {
			for (int z = -2; z <= 2; z++) {
				double r = Math.hypot(x + 1, z);
				if (r > 2.6) {
					continue;
				}
				BlockState b = r > 2.0 ? s(Blocks.SMOOTH_BASALT) : r > 1.4 ? s(Blocks.CALCITE) : s(Blocks.AMETHYST_BLOCK);
				o.put(x, -1, z, b);
				if (r <= 2.0 && r > 1.4) {
					o.put(x, 0, z, s(Blocks.CALCITE));
				}
			}
		}
		o.put(-1, -1, 0, s(Blocks.BUDDING_AMETHYST));
		o.put(-1, 0, 0, Blocks.AMETHYST_CLUSTER.defaultBlockState().setValue(AmethystClusterBlock.FACING, Direction.UP));
		o.put(-2, 0, -1, Blocks.MEDIUM_AMETHYST_BUD.defaultBlockState().setValue(AmethystClusterBlock.FACING, Direction.UP));
		o.put(0, 0, 1, Blocks.SMALL_AMETHYST_BUD.defaultBlockState().setValue(AmethystClusterBlock.FACING, Direction.UP));
		// the drill
		o.put(3, 0, -1, s(Blocks.IRON_BLOCK));
		column(o, 3, -1, 1, 3, s(Blocks.IRON_BARS));
		o.put(3, 1, 0, s(Blocks.LIGHTNING_ROD));
		o.put(3, 0, 1, s(Blocks.BLAST_FURNACE));
		for (int x = -4; x <= -2; x++) {
			o.put(x, 1, 3, topSlab(Blocks.SPRUCE_SLAB));
		}
		o.put(-4, 2, 3, s(Blocks.TUFF));
		o.put(-3, 2, 3, s(Blocks.DEEPSLATE));
		o.put(-2, 2, 3, s(Blocks.DRIPSTONE_BLOCK));
	}

	/** Government Site: a records room -- shelving, a briefing table with a map, a holding cell. */
	private static void records(Put o) {
		for (int z = -3; z <= 1; z++) {
			column(o, -4, z, 0, 2, s(Blocks.BOOKSHELF));
		}
		for (int x = -1; x <= 1; x++) {
			o.put(x, 0, -1, topSlab(Blocks.DARK_OAK_SLAB));
		}
		o.put(0, 1, -1, s(Blocks.CANDLE).setValue(CandleBlock.LIT, true));
		o.put(-1, 0, 0, facing(Blocks.DARK_OAK_STAIRS, Direction.SOUTH));
		o.put(1, 0, 0, facing(Blocks.DARK_OAK_STAIRS, Direction.SOUTH));
		o.put(0, 0, -2, facing(Blocks.DARK_OAK_STAIRS, Direction.NORTH));
		// the cell
		for (int z = -3; z <= -1; z++) {
			column(o, 2, z, 0, 2, z == -2 ? s(Blocks.IRON_BARS) : s(Blocks.IRON_BLOCK));
		}
		o.put(3, 0, -3, s(Blocks.WHITE_BED).setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH)
				.setValue(BlockStateProperties.BED_PART, net.minecraft.world.level.block.state.properties.BedPart.HEAD));
		o.put(3, 0, -2, s(Blocks.WHITE_BED).setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH)
				.setValue(BlockStateProperties.BED_PART, net.minecraft.world.level.block.state.properties.BedPart.FOOT));
		o.put(0, 3, -1, hanging(Blocks.LANTERN));
		o.put(-3, 0, 3, s(Blocks.CRAFTING_TABLE));
		o.put(-2, 0, 3, facing(Blocks.LOOM, Direction.NORTH));
	}

	/** Graveyard: a catacomb -- skull niches in the walls, a lidded sarcophagus, soul lanterns. */
	private static void catacomb(Put o) {
		for (int x = -3; x <= 3; x += 2) {
			o.put(x, 1, -3, s(Blocks.BONE_BLOCK));
			o.put(x, 2, -3, s(Blocks.SKELETON_SKULL));
			o.put(x + 1, 1, -3, topSlab(Blocks.STONE_BRICK_SLAB));
		}
		for (int z = -1; z <= 1; z++) {
			o.put(-1, 0, z, s(Blocks.POLISHED_DEEPSLATE));
			o.put(1, 0, z, s(Blocks.POLISHED_DEEPSLATE));
			o.put(0, 0, z, s(Blocks.CHISELED_DEEPSLATE));
			o.put(-1, 1, z, Blocks.DEEPSLATE_TILE_SLAB.defaultBlockState());
			o.put(0, 1, z, Blocks.DEEPSLATE_TILE_SLAB.defaultBlockState());
			o.put(1, 1, z, Blocks.DEEPSLATE_TILE_SLAB.defaultBlockState());
		}
		o.put(0, 2, 0, s(Blocks.WITHER_SKELETON_SKULL));
		o.put(-3, 3, 1, hanging(Blocks.SOUL_LANTERN));
		o.put(3, 3, -1, hanging(Blocks.SOUL_LANTERN));
		o.put(-4, 0, 1, candle(3));
		o.put(3, 0, 2, s(Blocks.COBWEB));
		o.put(-3, 3, -2, s(Blocks.COBWEB));
		o.put(4, 0, -2, s(Blocks.SOUL_CAMPFIRE).setValue(BlockStateProperties.LIT, true));
	}

	/** Hydrostatic Facility: a pump room -- a water reservoir, copper pipes, a valve wheel, a conduit on a stand. */
	private static void pumpRoom(Put o) {
		for (int x = -3; x <= 1; x++) {
			for (int z = -2; z <= 1; z++) {
				boolean rim = x == -3 || x == 1 || z == -2 || z == 1;
				o.put(x, -1, z, rim ? s(Blocks.PRISMARINE_BRICKS) : s(Blocks.WATER));
				o.put(x, -2, z, s(Blocks.DARK_PRISMARINE));
				if (rim) {
					o.put(x, 0, z, Blocks.PRISMARINE_BRICK_SLAB.defaultBlockState());
				}
			}
		}
		o.put(-1, -1, 0, s(Blocks.SEA_LANTERN));
		for (int y = 0; y <= 3; y++) {
			o.put(3, y, -2, s(Blocks.WAXED_COPPER_GRATE));
		}
		for (int x = -2; x <= 3; x++) {
			o.put(x, 3, -2, s(Blocks.WAXED_CUT_COPPER));
		}
		o.put(3, 1, -1, s(Blocks.LEVER).setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH));
		o.put(3, 0, 1, s(Blocks.PRISMARINE_WALL));
		o.put(3, 1, 1, s(Blocks.CONDUIT));
		o.put(-4, 0, 2, s(Blocks.WAXED_COPPER_BULB).setValue(BlockStateProperties.LIT, true));
		o.put(-1, 3, 2, s(Blocks.SEA_LANTERN));
	}

	/** Kryptonite Crater: crystal caverns -- rough rock walls, green crystal spires, glowing crystal clusters. */
	private static void crystalCavern(Put o, long seed) {
		for (int x = -4; x <= 4; x++) {
			for (int z = -3; z <= 3; z++) {
				double n = noise(seed, x, z, 41);
				boolean edge = Math.abs(x) == 4 || Math.abs(z) == 3;
				if (edge && n < 0.45 && !(x == 4 && z == 3) && !(x == -4 && z == -3)) {
					column(o, x, z, 0, n < 0.2 ? 3 : 1, n < 0.3 ? s(Blocks.TUFF) : s(Blocks.DEEPSLATE));
				}
				o.put(x, -1, z, n < 0.5 ? s(Blocks.TUFF) : s(Blocks.COBBLED_DEEPSLATE));
				o.put(x, 4, z, n < 0.5 ? s(Blocks.DEEPSLATE) : s(Blocks.TUFF));
			}
		}
		for (int[] c : new int[][] { { -2, -1, 3 }, { 1, 1, 2 }, { 2, -2, 2 }, { -1, 2, 1 }, { 3, 0, 1 } }) {
			column(o, c[0], c[1], 0, c[2] - 1, s(Blocks.GREEN_STAINED_GLASS));
			o.put(c[0], c[2], c[1], s(Blocks.VERDANT_FROGLIGHT));
		}
		for (int[] c : new int[][] { { 0, -2 }, { -3, 1 }, { 2, 2 } }) {
			o.put(c[0], 0, c[1], Blocks.AMETHYST_CLUSTER.defaultBlockState().setValue(AmethystClusterBlock.FACING, Direction.UP));
		}
		o.put(-2, 3, 1, Blocks.POINTED_DRIPSTONE.defaultBlockState().setValue(BlockStateProperties.VERTICAL_DIRECTION, Direction.DOWN));
		o.put(0, -1, 0, s(Blocks.EMERALD_BLOCK));
	}

	/** Meteor Impact: a chunk of the meteor in a scorched dip, crying-obsidian veins, purple shards. */
	private static void meteorChunk(Put o, long seed) {
		for (int x = -3; x <= 3; x++) {
			for (int z = -2; z <= 2; z++) {
				double r = Math.hypot(x, z * 1.3);
				if (r <= 3.2) {
					o.put(x, -1, z, r < 2 ? s(Blocks.MAGMA_BLOCK) : s(Blocks.BLACKSTONE));
				}
			}
		}
		for (int x = -1; x <= 1; x++) {
			for (int z = -1; z <= 1; z++) {
				int h = (x == 0 && z == 0) ? 2 : (Math.abs(x) + Math.abs(z) == 1 ? 1 : 0);
				for (int y = 0; y <= h; y++) {
					o.put(x, y, z, noise(seed, x * 5 + y, z, 21) < 0.3 ? s(Blocks.CRYING_OBSIDIAN) : s(Blocks.OBSIDIAN));
				}
			}
		}
		for (int[] c : new int[][] { { -3, 1 }, { 3, -1 }, { 2, 2 } }) {
			o.put(c[0], 0, c[1], s(Blocks.PURPLE_STAINED_GLASS_PANE));
		}
		o.put(-4, 0, 2, s(Blocks.CARTOGRAPHY_TABLE));
		o.put(4, 0, -1, s(Blocks.SOUL_CAMPFIRE).setValue(BlockStateProperties.LIT, false));
		o.put(0, 3, 2, s(Blocks.PEARLESCENT_FROGLIGHT));
	}

	/** Mjolnir Crater: a frost shrine -- an ice altar with the hammer's empty mount, packed-ice pillars, snow. */
	private static void frostShrine(Put o) {
		for (int[] c : new int[][] { { -3, -2 }, { 3, -2 }, { -3, 2 }, { 3, 2 } }) {
			column(o, c[0], c[1], 0, 3, s(Blocks.PACKED_ICE));
		}
		floor(o, -1, -2, 1, 0, s(Blocks.BLUE_ICE));
		o.put(0, 0, -1, s(Blocks.CHISELED_STONE_BRICKS));
		o.put(0, 1, -1, s(Blocks.LIGHTNING_ROD));
		o.put(-1, 0, -1, Blocks.STONE_BRICK_STAIRS.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST));
		o.put(1, 0, -1, Blocks.STONE_BRICK_STAIRS.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.WEST));
		o.put(0, 3, -1, s(Blocks.SEA_LANTERN));
		for (int x = -2; x <= 2; x++) {
			o.put(x, 0, 2, Blocks.SNOW.defaultBlockState().setValue(BlockStateProperties.LAYERS, 2));
		}
		o.put(-4, 0, 0, s(Blocks.POWDER_SNOW_CAULDRON));
		o.put(4, 0, 0, s(Blocks.SOUL_CAMPFIRE).setValue(BlockStateProperties.LIT, true));
		o.put(-4, 0, 2, s(Blocks.SKELETON_SKULL));
	}

	/** Nova Pod Site: a pod bay -- an escape pod under a glass dome, control consoles, a star chart in the floor. */
	private static void podBay(Put o) {
		for (int x = -4; x <= 4; x++) {
			for (int z = -3; z <= 3; z++) {
				if (((x * 3 + z * 7) % 5) == 0) {
					o.put(x, -1, z, s(Blocks.YELLOW_CONCRETE));
				} else if (Math.abs(x) <= 1 && Math.abs(z) <= 1) {
					o.put(x, -1, z, s(Blocks.BLUE_CONCRETE));
				}
			}
		}
		o.put(0, 0, 0, s(Blocks.LIGHT_BLUE_CONCRETE));
		o.put(0, 1, 0, s(Blocks.SEA_LANTERN));
		for (int[] c : new int[][] { { -1, 0 }, { 1, 0 }, { 0, -1 }, { 0, 1 } }) {
			o.put(c[0], 0, c[1], s(Blocks.WHITE_CONCRETE));
			o.put(c[0], 1, c[1], s(Blocks.BLUE_STAINED_GLASS));
		}
		o.put(0, 2, 0, s(Blocks.BLUE_STAINED_GLASS));
		for (int x = -3; x <= -1; x++) {
			o.put(x, 0, -3, s(Blocks.OBSERVER).setValue(BlockStateProperties.FACING, Direction.SOUTH));
			o.put(x, 1, -3, s(Blocks.TARGET));
		}
		o.put(3, 0, -3, s(Blocks.LECTERN).setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH));
		o.put(3, 3, 0, s(Blocks.SEA_LANTERN));
	}

	/** Power Station: a turbine hall -- a big iron turbine with copper lights, a warning-striped walkway, rods. */
	private static void turbineHall(Put o) {
		for (int x = -3; x <= 1; x++) {
			for (int z = -2; z <= 1; z++) {
				boolean core = x >= -2 && x <= 0 && z >= -1 && z <= 0;
				for (int y = 0; y <= (core ? 2 : 0); y++) {
					o.put(x, y, z, core ? (y == 1 ? s(Blocks.WAXED_COPPER_BULB).setValue(BlockStateProperties.LIT, true) : s(Blocks.IRON_BLOCK))
							: s(Blocks.WAXED_OXIDIZED_COPPER_GRATE));
				}
			}
		}
		o.put(-1, 3, -1, s(Blocks.LIGHTNING_ROD));
		for (int z = -3; z <= 3; z++) {
			o.put(3, -1, z, ((z & 1) == 0) ? s(Blocks.YELLOW_CONCRETE) : s(Blocks.BLACK_CONCRETE));
		}
		o.put(4, 0, -2, s(Blocks.REDSTONE_BLOCK));
		o.put(4, 1, -2, s(Blocks.REDSTONE_LAMP).setValue(BlockStateProperties.LIT, true));
		o.put(-4, 0, 2, s(Blocks.BLAST_FURNACE));
		o.put(-3, 0, 3, s(Blocks.CHAIN));
	}

	/** Research Facility: a robotics bay -- a half-built robot on a frame, a parts bench, a cable spool. */
	private static void robotBay(Put o) {
		o.put(0, 0, -1, s(Blocks.IRON_BLOCK));
		o.put(0, 1, -1, s(Blocks.IRON_BLOCK));
		o.put(0, 2, -1, s(Blocks.OBSERVER).setValue(BlockStateProperties.FACING, Direction.NORTH));
		o.put(-1, 1, -1, s(Blocks.IRON_TRAPDOOR));
		o.put(1, 1, -1, s(Blocks.CHAIN));
		for (int[] c : new int[][] { { -1, -2 }, { 1, -2 }, { -1, 0 }, { 1, 0 } }) {
			column(o, c[0], c[1], 0, 3, s(Blocks.IRON_BARS));
		}
		for (int x = -3; x <= -1; x++) {
			o.put(x, 0, 2, Blocks.IRON_TRAPDOOR.defaultBlockState().setValue(BlockStateProperties.HALF, net.minecraft.world.level.block.state.properties.Half.TOP));
		}
		o.put(-3, 1, 2, s(Blocks.REPEATER));
		o.put(-2, 1, 2, s(Blocks.COMPARATOR));
		o.put(-1, 1, 2, s(Blocks.REDSTONE_TORCH));
		o.put(3, 0, -2, s(Blocks.ANVIL));
		o.put(3, 0, 0, s(Blocks.SMITHING_TABLE));
		o.put(-4, 0, 0, Blocks.STRIPPED_OAK_LOG.defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.X));
		o.put(0, 3, 1, s(Blocks.SEA_LANTERN));
	}

	/** Steel Crash Site: a scorched landing capsule with a blue glowing core (Max Steel stays blue), torn panels. */
	private static void capsule(Put o) {
		floor(o, -3, -2, 3, 2, s(Blocks.COAL_BLOCK));
		for (int x = -2; x <= 2; x++) {
			for (int z = -1; z <= 1; z++) {
				boolean shell = Math.abs(x) == 2 || Math.abs(z) == 1;
				for (int y = 0; y <= 2; y++) {
					if (shell && !(x == 2 && z == 0 && y <= 1)) {
						o.put(x, y, z, y == 2 ? s(Blocks.LIGHT_BLUE_STAINED_GLASS) : s(Blocks.IRON_BLOCK));
					}
				}
			}
		}
		o.put(0, 0, 0, s(Blocks.BLUE_CONCRETE));
		o.put(-1, 0, 0, s(Blocks.SEA_LANTERN));
		o.put(1, 0, 0, s(Blocks.LIGHT_BLUE_CONCRETE));
		o.put(3, 0, 0, Blocks.IRON_TRAPDOOR.defaultBlockState().setValue(BlockStateProperties.OPEN, true)
				.setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST));
		o.put(-4, 0, 2, s(Blocks.CAMPFIRE).setValue(BlockStateProperties.LIT, false));
		o.put(3, 0, -3, s(Blocks.LIGHT_BLUE_STAINED_GLASS_PANE));
	}

	/** Symbiote Lab: a goo tank -- a black-glass cylinder with the symbiote pressed to the glass, sculk creeping out. */
	private static void gooTank(Put o, long seed) {
		for (int x = -1; x <= 1; x++) {
			for (int z = -2; z <= 0; z++) {
				boolean wall = !(x == 0 && z == -1);
				for (int y = 0; y <= 2; y++) {
					if (wall) {
						o.put(x, y, z, (x == 1 && z == 0 && y == 0) ? s(Blocks.AIR) : s(Blocks.BLACK_STAINED_GLASS));
					} else {
						o.put(x, y, z, y == 2 ? s(Blocks.AIR) : s(Blocks.BLACK_CONCRETE_POWDER));
					}
				}
				o.put(x, 3, z, s(Blocks.POLISHED_DEEPSLATE));
			}
		}
		for (int x = -4; x <= 4; x++) {
			for (int z = -3; z <= 3; z++) {
				if (noise(seed, x, z, 61) < 0.25 && !(Math.abs(x) <= 1 && z >= -2 && z <= 0)) {
					o.put(x, -1, z, s(Blocks.SCULK));
				}
			}
		}
		o.put(2, 0, 1, s(Blocks.SCULK_CATALYST));
		o.put(-3, 0, 2, s(Blocks.BREWING_STAND));
		o.put(3, 0, -2, s(Blocks.LECTERN).setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.WEST));
		o.put(0, 3, 2, s(Blocks.SEA_LANTERN));
	}

	/** Symbiote Meteor: a black meteor fragment shot through with sculk veins, oozing biomass. */
	private static void blackMeteor(Put o, long seed) {
		for (int x = -2; x <= 2; x++) {
			for (int z = -2; z <= 1; z++) {
				for (int y = 0; y <= 2; y++) {
					double r = Math.sqrt(x * x + (z + 0.5) * (z + 0.5) + y * y * 1.6);
					if (r <= 2.3) {
						o.put(x, y, z, noise(seed, x * 3 + y, z, 71) < 0.3 ? s(Blocks.SCULK) : s(Blocks.BLACKSTONE));
					}
				}
			}
		}
		for (int[] c : new int[][] { { -3, 1 }, { 3, -1 }, { 0, 3 }, { -2, -3 } }) {
			o.put(c[0], -1, c[1], s(Blocks.SCULK));
			o.put(c[0], 0, c[1], Blocks.SCULK_VEIN.defaultBlockState().setValue(BlockStateProperties.DOWN, true));
		}
		o.put(0, 3, 0, s(Blocks.SCULK_CATALYST));
		o.put(3, 0, 1, s(Blocks.BLACK_CANDLE).setValue(CandleBlock.LIT, true));
	}

	/** Temple of Khonshu: a moon altar -- a crescent of quartz, the moon's phases in the floor, white candles. */
	private static void moonAltar(Put o) {
		for (int x = -4; x <= 4; x += 2) {
			o.put(x, -1, 3, Math.abs(x) == 4 ? s(Blocks.BLACK_CONCRETE) : Math.abs(x) == 2 ? s(Blocks.GRAY_CONCRETE) : s(Blocks.WHITE_CONCRETE));
		}
		for (int[] c : new int[][] { { -2, -3 }, { -2, -2 }, { -1, -1 }, { 0, -1 }, { 1, -1 }, { 2, -2 }, { 2, -3 } }) {
			column(o, c[0], c[1], 0, 2, s(Blocks.QUARTZ_PILLAR));
		}
		o.put(0, 0, -2, s(Blocks.CHISELED_QUARTZ_BLOCK));
		o.put(0, 1, -2, s(Blocks.DAYLIGHT_DETECTOR).setValue(BlockStateProperties.INVERTED, true));
		o.put(0, 3, -2, s(Blocks.PEARLESCENT_FROGLIGHT));
		o.put(-1, 0, 1, s(Blocks.WHITE_CANDLE).setValue(CandleBlock.CANDLES, 3).setValue(CandleBlock.LIT, true));
		o.put(1, 0, 1, s(Blocks.WHITE_CANDLE).setValue(CandleBlock.CANDLES, 3).setValue(CandleBlock.LIT, true));
		o.put(-4, 0, 1, s(Blocks.DECORATED_POT));
		o.put(4, 0, -1, s(Blocks.DECORATED_POT));
	}

	/** Tomb of Nabu: a sorcerer's study -- an enchanting table in a ring of bookshelves, amethyst, a lectern. */
	private static void sorcerersStudy(Put o) {
		o.put(0, 0, -1, s(Blocks.ENCHANTING_TABLE));
		for (int x = -2; x <= 2; x++) {
			for (int z = -3; z <= 1; z++) {
				boolean ring = (Math.abs(x) == 2 || z == -3) && !(x == 0 && z == 1);
				if (ring && z <= 0) {
					column(o, x, z, 0, 1, s(Blocks.BOOKSHELF));
				}
			}
		}
		o.put(-2, 2, -3, s(Blocks.AMETHYST_BLOCK));
		o.put(2, 2, -3, s(Blocks.AMETHYST_BLOCK));
		o.put(0, 2, -3, s(Blocks.GOLD_BLOCK));
		o.put(0, 3, -1, hanging(Blocks.SOUL_LANTERN));
		o.put(3, 0, 1, s(Blocks.LECTERN).setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.WEST));
		o.put(-3, 0, 2, s(Blocks.PURPLE_CANDLE).setValue(CandleBlock.CANDLES, 4).setValue(CandleBlock.LIT, true));
		o.put(-1, -1, 1, s(Blocks.PURPLE_GLAZED_TERRACOTTA));
		o.put(1, -1, 1, s(Blocks.PURPLE_GLAZED_TERRACOTTA));
	}

	/** Vigilante Safehouse: an ops room -- target dummies, a planning table, weapon crates, a wall of bars. */
	private static void opsRoom(Put o) {
		for (int x = -3; x <= 1; x += 2) {
			o.put(x, 0, -3, s(Blocks.HAY_BLOCK));
			o.put(x, 1, -3, s(Blocks.CARVED_PUMPKIN).setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH));
		}
		o.put(-2, 1, -3, s(Blocks.TARGET));
		for (int x = -1; x <= 1; x++) {
			o.put(x, 0, 1, topSlab(Blocks.SPRUCE_SLAB));
		}
		o.put(0, 1, 1, s(Blocks.CARTOGRAPHY_TABLE));
		o.put(3, 0, -2, up(Blocks.BARREL));
		o.put(3, 1, -2, up(Blocks.BARREL));
		o.put(3, 0, -1, s(Blocks.SMITHING_TABLE));
		for (int z = -1; z <= 1; z++) {
			o.put(-4, 1, z, s(Blocks.IRON_BARS));
		}
		o.put(-4, 0, 2, s(Blocks.GRINDSTONE).setValue(BlockStateProperties.ATTACH_FACE, net.minecraft.world.level.block.state.properties.AttachFace.FLOOR));
		o.put(0, 3, -1, hanging(Blocks.LANTERN));
		o.put(3, 0, 2, s(Blocks.RED_BANNER));
	}
}
