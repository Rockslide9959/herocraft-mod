package com.projecthero.mod.dinocharge.temple;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TripWireBlock;
import net.minecraft.world.level.block.TripWireHookBlock;
import net.minecraft.world.level.block.WallBannerBlock;
import net.minecraft.world.level.block.entity.BrushableBlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * v0.18.2 (user: "make a power ranger temple structure that spawns in deserts and mesa biomes"): the Dino Charge Temple,
 * built as one procedural piece round a stored centre and ground height (so every chunk of it builds level, whatever order
 * the chunks generate in). dy is relative to the ground block the temple's floor replaces.
 *
 * <pre>
 *   dy 0..9     the Entrance Hall, 15 x 15 with a stepped roof: a bone-framed doorway (south), five coloured banners, four
 *               carved pillars, an open stairwell down (north of the middle)
 *   dy -7..-2   the Fossil Gallery, 21 x 21: five bone skeletons half set into the walls, two patches of suspicious sand,
 *               two chests, and along the east wall the trap corridor (a visible tripwire, two arrow dispensers) that leads
 *               to the stairs down
 *   dy -14..-8  the Energem Chamber, round (radius 6): five pedestals in a ring (glazed terracotta, a lit candle each), a
 *               third chest, and the Energem Altar in the middle
 * </pre>
 * Chests and suspicious sand use the vanilla desert-pyramid loot tables (user's pick: pyramid-tier loot).
 */
public class DinoTemplePiece extends StructurePiece {
	public static final ResourceKey<LootTable> CHEST = ResourceKey.create(Registries.LOOT_TABLE,
			ResourceLocation.withDefaultNamespace("chests/desert_pyramid"));
	public static final ResourceKey<LootTable> ARCHAEOLOGY = ResourceKey.create(Registries.LOOT_TABLE,
			ResourceLocation.withDefaultNamespace("archaeology/desert_pyramid"));

	static final int R = 13;
	static final int TOP = 11;
	static final int BOTTOM = -15;
	/** The altar, relative to the centre. */
	public static final int ALTAR_DY = -13;
	/** Where the Messenger steps out (outside the doorway). */
	public static final BlockPos ENTRANCE_OFFSET = new BlockPos(0, 1, 11);

	private final int baseY;
	private final boolean badlands;
	private final int color;

	private record Palette(BlockState wall, BlockState cut, BlockState chiseled, BlockState smooth, BlockState fill, Block stairs,
			BlockState rail, BlockState accent) {
	}

	private static final Palette DESERT = new Palette(Blocks.SANDSTONE.defaultBlockState(), Blocks.CUT_SANDSTONE.defaultBlockState(),
			Blocks.CHISELED_SANDSTONE.defaultBlockState(), Blocks.SMOOTH_SANDSTONE.defaultBlockState(), Blocks.SANDSTONE.defaultBlockState(),
			Blocks.SANDSTONE_STAIRS, Blocks.SANDSTONE_WALL.defaultBlockState(), Blocks.ORANGE_TERRACOTTA.defaultBlockState());
	private static final Palette BADLANDS = new Palette(Blocks.RED_SANDSTONE.defaultBlockState(), Blocks.CUT_RED_SANDSTONE.defaultBlockState(),
			Blocks.CHISELED_RED_SANDSTONE.defaultBlockState(), Blocks.SMOOTH_RED_SANDSTONE.defaultBlockState(), Blocks.TERRACOTTA.defaultBlockState(),
			Blocks.RED_SANDSTONE_STAIRS, Blocks.RED_SANDSTONE_WALL.defaultBlockState(), Blocks.ORANGE_GLAZED_TERRACOTTA.defaultBlockState());

	public DinoTemplePiece(int centerX, int groundY, int centerZ, boolean badlands, int color) {
		super(DinoTempleWorldgen.TEMPLE_PIECE, 0, new BoundingBox(centerX - R, groundY + BOTTOM, centerZ - R, centerX + R, groundY + TOP, centerZ + R));
		this.baseY = groundY;
		this.badlands = badlands;
		this.color = Math.floorMod(color, 5);
	}

	public DinoTemplePiece(StructurePieceSerializationContext context, CompoundTag tag) {
		super(DinoTempleWorldgen.TEMPLE_PIECE, tag);
		this.baseY = tag.contains("BaseY") ? tag.getInt("BaseY") : this.boundingBox.minY() - BOTTOM;
		this.badlands = tag.getBoolean("Badlands");
		this.color = Math.floorMod(tag.getInt("Color"), 5);
	}

	@Override
	protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
		tag.putInt("BaseY", baseY);
		tag.putBoolean("Badlands", badlands);
		tag.putInt("Color", color);
	}

	public BlockPos center() {
		return new BlockPos(boundingBox.minX() + R, baseY, boundingBox.minZ() + R);
	}

	public BlockPos altarPos() {
		return center().offset(0, ALTAR_DY, 0);
	}

	@Override
	public void postProcess(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator, RandomSource random,
			BoundingBox chunkBox, ChunkPos chunkPos, BlockPos pos) {
		build(level, chunkBox);
	}

	/** Builds a whole temple centred on {@code x, z} right now (gametests, commands). */
	public static DinoTemplePiece buildAt(ServerLevel level, int x, int z, boolean badlands, int color) {
		for (int cx = (x - R) >> 4; cx <= (x + R) >> 4; cx++) {
			for (int cz = (z - R) >> 4; cz <= (z + R) >> 4; cz++) {
				level.getChunk(cx, cz);
			}
		}
		int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
		DinoTemplePiece piece = new DinoTemplePiece(x, y, z, badlands, color);
		piece.build(level, piece.getBoundingBox());
		return piece;
	}

	/** Builds at an exact ground height (gametests in a flat structure). */
	public static DinoTemplePiece buildAt(ServerLevel level, int x, int groundY, int z, boolean badlands, int color) {
		DinoTemplePiece piece = new DinoTemplePiece(x, groundY, z, badlands, color);
		piece.build(level, piece.getBoundingBox());
		return piece;
	}

	// ---------------------------------------------------------------- building helpers

	private BlockPos at(int dx, int dy, int dz) {
		return new BlockPos(boundingBox.minX() + R + dx, baseY + dy, boundingBox.minZ() + R + dz);
	}

	private boolean put(WorldGenLevel level, BoundingBox box, int dx, int dy, int dz, BlockState s) {
		BlockPos p = at(dx, dy, dz);
		if (!box.isInside(p)) {
			return false;
		}
		level.setBlock(p, s, 2);
		return true;
	}

	private void box(WorldGenLevel level, BoundingBox box, int x1, int y1, int z1, int x2, int y2, int z2, BlockState s) {
		for (int x = x1; x <= x2; x++) {
			for (int y = y1; y <= y2; y++) {
				for (int z = z1; z <= z2; z++) {
					put(level, box, x, y, z, s);
				}
			}
		}
	}

	private static final BlockState AIR = Blocks.AIR.defaultBlockState();

	private BlockState stairs(Palette pal, Direction facing) {
		return pal.stairs().defaultBlockState().setValue(StairBlock.FACING, facing);
	}

	// ---------------------------------------------------------------- the build

	void build(WorldGenLevel level, BoundingBox box) {
		Palette pal = badlands ? BADLANDS : DESERT;
		// 1. the buried block everything is carved from, and a clear sky over the hall
		box(level, box, -12, BOTTOM, -12, 12, -1, 12, pal.fill());
		box(level, box, -9, 1, -9, 9, TOP, 9, AIR);
		box(level, box, -9, 0, -9, 9, 0, 9, pal.smooth());

		hall(level, box, pal);
		gallery(level, box, pal);
		chamber(level, box, pal);
		hallStairs(level, box, pal);
		chamberStairs(level, box, pal);
	}

	private void hall(WorldGenLevel level, BoundingBox box, Palette pal) {
		box(level, box, -7, 0, -7, 7, 0, 7, pal.cut());
		for (int x = -7; x <= 7; x++) {
			for (int z = -7; z <= 7; z++) {
				boolean edge = Math.abs(x) == 7 || Math.abs(z) == 7;
				if (!edge) {
					continue;
				}
				boolean corner = Math.abs(x) == 7 && Math.abs(z) == 7;
				for (int y = 1; y <= 5; y++) {
					put(level, box, x, y, z, corner || y == 5 ? pal.chiseled() : (y == 1 ? pal.cut() : pal.wall()));
				}
			}
		}
		// the stepped roof
		for (int step = 0; step < 4; step++) {
			int r = 7 - step * 2;
			box(level, box, -r, 6 + step, -r, r, 6 + step, r, step == 3 ? pal.chiseled() : pal.smooth());
		}
		// the doorway (south), framed in bone like a skull's jaws
		box(level, box, -1, 1, 7, 1, 3, 7, AIR);
		BlockState bone = Blocks.BONE_BLOCK.defaultBlockState();
		for (int y = 1; y <= 4; y++) {
			put(level, box, -2, y, 7, bone);
			put(level, box, 2, y, 7, bone);
		}
		box(level, box, -2, 4, 7, 2, 4, 7, bone);
		put(level, box, -1, 4, 8, Blocks.POINTED_DRIPSTONE.defaultBlockState()
				.setValue(net.minecraft.world.level.block.PointedDripstoneBlock.TIP_DIRECTION, Direction.DOWN));
		put(level, box, 1, 4, 8, Blocks.POINTED_DRIPSTONE.defaultBlockState()
				.setValue(net.minecraft.world.level.block.PointedDripstoneBlock.TIP_DIRECTION, Direction.DOWN));
		box(level, box, -2, 5, 8, 2, 5, 8, bone);
		put(level, box, -2, 6, 8, bone);
		put(level, box, 2, 6, 8, bone);
		// the five colours over the doorway, inside
		Block[] banners = { Blocks.RED_WALL_BANNER, Blocks.BLACK_WALL_BANNER, Blocks.BLUE_WALL_BANNER, Blocks.LIME_WALL_BANNER, Blocks.PINK_WALL_BANNER };
		int[][] spots = { { -6, 4, -6 }, { -6, 4, 0 }, { 0, 4, -6 }, { 6, 4, 0 }, { 6, 4, -6 } };
		Direction[] faces = { Direction.EAST, Direction.EAST, Direction.SOUTH, Direction.WEST, Direction.WEST };
		for (int i = 0; i < 5; i++) {
			put(level, box, spots[i][0], spots[i][1], spots[i][2], banners[i].defaultBlockState().setValue(WallBannerBlock.FACING, faces[i]));
		}
		// the Ranger colours outside, over the door
		Block[] glazed = { Blocks.RED_GLAZED_TERRACOTTA, Blocks.BLACK_GLAZED_TERRACOTTA, Blocks.BLUE_GLAZED_TERRACOTTA, Blocks.LIME_GLAZED_TERRACOTTA,
				Blocks.PINK_GLAZED_TERRACOTTA };
		for (int i = 0; i < 5; i++) {
			put(level, box, -2 + i, 5, 7, glazed[i].defaultBlockState());
		}
		// carved pillars and light
		for (int sx = -1; sx <= 1; sx += 2) {
			for (int sz = -1; sz <= 1; sz += 2) {
				for (int y = 1; y <= 5; y++) {
					put(level, box, 4 * sx, y, 4 * sz, y == 1 || y == 5 ? pal.chiseled() : pal.cut());
				}
				put(level, box, 2 * sx, 5, 2 * sz + 1, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
			}
		}
		put(level, box, 0, 1, 5, pal.accent());
	}

	private void hallStairs(WorldGenLevel level, BoundingBox box, Palette pal) {
		// down north from the hall floor (dy 0) to the gallery floor (stand at dy -6), 3 wide
		for (int i = 0; i <= 6; i++) {
			int dz = -1 - i;
			for (int x = -1; x <= 1; x++) {
				put(level, box, x, -i, dz, stairs(pal, Direction.SOUTH));
				for (int y = -i + 1; y <= 0; y++) {
					put(level, box, x, y, dz, AIR);
				}
				for (int y = -6; y < -i; y++) {
					if (y >= -6 && y <= -3) {
						put(level, box, x, y, dz, pal.cut()); // the support under the steps inside the gallery
					}
				}
			}
		}
		// a rail round the stairwell
		for (int dz = -1; dz >= -5; dz--) {
			put(level, box, -2, 1, dz, pal.rail());
			put(level, box, 2, 1, dz, pal.rail());
		}
		for (int x = -2; x <= 2; x++) {
			put(level, box, x, 1, -5, pal.rail());
		}
	}

	private void gallery(WorldGenLevel level, BoundingBox box, Palette pal) {
		box(level, box, -11, -7, -11, 11, -2, 11, pal.wall());
		box(level, box, -10, -6, -10, 10, -3, 10, AIR);
		box(level, box, -10, -7, -10, 10, -7, 10, pal.cut());
		box(level, box, -10, -2, -10, 10, -2, 10, pal.smooth());
		// five skeletons half set into the walls
		skeleton(level, box, -11, -7, Direction.SOUTH, Direction.EAST);
		skeleton(level, box, -11, 3, Direction.SOUTH, Direction.EAST);
		skeleton(level, box, -7, -11, Direction.EAST, Direction.SOUTH);
		skeleton(level, box, 3, -11, Direction.EAST, Direction.SOUTH);
		skeleton(level, box, -7, 11, Direction.EAST, Direction.NORTH);
		// suspicious sand in the floor (a fixed checker, so it never depends on chunk order)
		for (int x = -9; x <= 9; x++) {
			for (int z = -9; z <= 9; z++) {
				if (suspicious(x, z) && put(level, box, x, -7, z, Blocks.SUSPICIOUS_SAND.defaultBlockState())) {
					if (level.getBlockEntity(at(x, -7, z)) instanceof BrushableBlockEntity be) {
						be.setLootTable(ARCHAEOLOGY, seed(x, z));
					}
				}
			}
		}
		chest(level, box, -9, -6, -9, Direction.SOUTH);
		chest(level, box, 5, -6, -9, Direction.SOUTH);
		// light
		int[][] lamps = { { -6, -6 }, { -6, 6 }, { 4, -6 }, { 4, 6 }, { -3, 0 }, { 4, 0 } };
		for (int[] l : lamps) {
			put(level, box, l[0], -3, l[1], Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
		}
		trapCorridor(level, box, pal);
	}

	/** Gallery floor cells that are suspicious sand: two patches, every other cell. */
	public static boolean suspicious(int dx, int dz) {
		boolean patchA = dx >= -8 && dx <= -4 && dz >= -2 && dz <= 2;
		boolean patchB = dx >= -4 && dx <= 3 && dz >= 5 && dz <= 9;
		return (patchA || patchB) && Math.floorMod(dx + dz, 2) == 0;
	}

	public static int suspiciousCount() {
		int n = 0;
		for (int x = -9; x <= 9; x++) {
			for (int z = -9; z <= 9; z++) {
				if (suspicious(x, z)) {
					n++;
				}
			}
		}
		return n;
	}

	/**
	 * A 5-long bone spine set into the wall at ({@code wx}, {@code wz}) running {@code along}, ribs below, a two-block skull
	 * at the end, with its ribs sticking out into the room ({@code out}).
	 */
	private void skeleton(WorldGenLevel level, BoundingBox box, int wx, int wz, Direction along, Direction out) {
		BlockState bone = Blocks.BONE_BLOCK.defaultBlockState();
		BlockState boneSide = bone.setValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS, along.getAxis());
		for (int i = 0; i < 5; i++) {
			int x = wx + along.getStepX() * i;
			int z = wz + along.getStepZ() * i;
			put(level, box, x, -4, z, boneSide);
			if (i % 2 == 1) {
				put(level, box, x + out.getStepX(), -5, z + out.getStepZ(), bone);
				put(level, box, x, -5, z, bone);
			}
		}
		int sx = wx + along.getStepX() * 5;
		int sz = wz + along.getStepZ() * 5;
		put(level, box, sx, -4, sz, bone);
		put(level, box, sx, -3, sz, bone);
		put(level, box, sx + out.getStepX(), -4, sz + out.getStepZ(), bone);
		// legs
		put(level, box, wx + along.getStepX() + out.getStepX(), -6, wz + along.getStepZ() + out.getStepZ(), bone);
		put(level, box, wx + along.getStepX() * 3 + out.getStepX(), -6, wz + along.getStepZ() * 3 + out.getStepZ(), bone);
	}

	/**
	 * The trap corridor along the east wall: 3 wide (dx 8..10), walled off at dx 7 (dz 2..9) and dz 2, entered at its south end
	 * (dz 10). A visible tripwire across it at dz 8 fires two arrow dispensers set in the walls at head height.
	 */
	private void trapCorridor(WorldGenLevel level, BoundingBox box, Palette pal) {
		box(level, box, 7, -6, 2, 7, -3, 9, pal.wall());
		box(level, box, 8, -6, 2, 10, -3, 2, pal.wall());
		put(level, box, 7, -4, 5, pal.chiseled());
		// the tripwire (the hooks power the wall blocks they hang on, which fire the dispensers above them)
		put(level, box, 8, -6, 8, Blocks.TRIPWIRE_HOOK.defaultBlockState().setValue(TripWireHookBlock.FACING, Direction.EAST)
				.setValue(TripWireHookBlock.ATTACHED, true));
		put(level, box, 10, -6, 8, Blocks.TRIPWIRE_HOOK.defaultBlockState().setValue(TripWireHookBlock.FACING, Direction.WEST)
				.setValue(TripWireHookBlock.ATTACHED, true));
		put(level, box, 9, -6, 8, Blocks.TRIPWIRE.defaultBlockState().setValue(TripWireBlock.EAST, true).setValue(TripWireBlock.WEST, true)
				.setValue(TripWireBlock.ATTACHED, true));
		dispenser(level, box, 7, -5, 8, Direction.EAST);
		dispenser(level, box, 11, -5, 8, Direction.WEST);
	}

	private void dispenser(WorldGenLevel level, BoundingBox box, int dx, int dy, int dz, Direction facing) {
		if (put(level, box, dx, dy, dz, Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING, facing))
				&& level.getBlockEntity(at(dx, dy, dz)) instanceof DispenserBlockEntity be) {
			be.setItem(0, new ItemStack(Items.ARROW, 16));
		}
	}

	private void chest(WorldGenLevel level, BoundingBox box, int dx, int dy, int dz, Direction facing) {
		if (put(level, box, dx, dy, dz, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, facing))
				&& level.getBlockEntity(at(dx, dy, dz)) instanceof ChestBlockEntity be) {
			be.setLootTable(CHEST, seed(dx * 31 + dy, dz));
		}
	}

	private long seed(int a, int b) {
		return ((long) (boundingBox.minX() + a) * 341873128712L) ^ ((long) (boundingBox.minZ() + b) * 132897987541L) ^ baseY;
	}

	/** Inside the chamber's round floor. */
	static boolean inChamber(int dx, int dz) {
		return dx * dx + dz * dz <= 42; // radius ~6.5
	}

	private void chamber(WorldGenLevel level, BoundingBox box, Palette pal) {
		for (int x = -8; x <= 8; x++) {
			for (int z = -8; z <= 8; z++) {
				int d2 = x * x + z * z;
				if (d2 <= 42) {
					put(level, box, x, -14, z, d2 <= 6 ? pal.chiseled() : (d2 >= 30 && d2 <= 36 ? pal.accent() : pal.smooth()));
					for (int y = -13; y <= -9; y++) {
						put(level, box, x, y, z, AIR);
					}
					put(level, box, x, -8, z, pal.smooth());
				} else if (d2 <= 58) {
					for (int y = -14; y <= -8; y++) {
						put(level, box, x, y, z, y == -11 ? pal.chiseled() : pal.cut());
					}
				}
			}
		}
		// five pedestals in a ring: glazed terracotta and a lit candle each
		int[][] ring = { { 0, -4 }, { 4, -1 }, { 2, 3 }, { -2, 3 }, { -4, -1 } };
		Block[] glazed = { Blocks.RED_GLAZED_TERRACOTTA, Blocks.BLACK_GLAZED_TERRACOTTA, Blocks.BLUE_GLAZED_TERRACOTTA, Blocks.LIME_GLAZED_TERRACOTTA,
				Blocks.PINK_GLAZED_TERRACOTTA };
		Block[] candles = { Blocks.RED_CANDLE, Blocks.BLACK_CANDLE, Blocks.BLUE_CANDLE, Blocks.LIME_CANDLE, Blocks.PINK_CANDLE };
		for (int i = 0; i < 5; i++) {
			put(level, box, ring[i][0], -13, ring[i][1], pal.chiseled());
			put(level, box, ring[i][0], -12, ring[i][1], glazed[i].defaultBlockState());
			put(level, box, ring[i][0], -11, ring[i][1], candles[i].defaultBlockState().setValue(CandleBlock.CANDLES, i == color ? 4 : 1)
					.setValue(CandleBlock.LIT, true));
		}
		// the altar
		BlockState altar = DinoTempleWorldgen.ALTAR.defaultBlockState().setValue(EnergemAltarBlock.COLOR, color);
		if (put(level, box, 0, ALTAR_DY, 0, altar) && level.getBlockEntity(at(0, ALTAR_DY, 0)) instanceof EnergemAltarBlockEntity be) {
			be.setEntrance(center().offset(ENTRANCE_OFFSET));
		}
		chest(level, box, -4, -13, 4, Direction.NORTH);
		int[][] lamps = { { 3, 0 }, { -3, 0 }, { 0, 3 }, { 0, -3 } };
		for (int[] l : lamps) {
			put(level, box, l[0], -9, l[1], Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
		}
	}

	private void chamberStairs(WorldGenLevel level, BoundingBox box, Palette pal) {
		// from the trap corridor (stand at dy -6, dz 7) north and down to the landing (stand at dy -13, dz -1..-2), 3 wide
		for (int i = 0; i <= 6; i++) {
			int dz = 6 - i;
			for (int x = 8; x <= 10; x++) {
				put(level, box, x, -7 - i, dz, stairs(pal, Direction.SOUTH));
				for (int y = -6 - i; y <= -4 - i; y++) {
					put(level, box, x, y, dz, AIR);
				}
			}
		}
		box(level, box, 8, -14, -3, 10, -14, -1, pal.cut());
		box(level, box, 8, -13, -3, 10, -10, -1, AIR);
		// the doorway west into the chamber
		for (int x = 5; x <= 7; x++) {
			for (int y = -13; y <= -11; y++) {
				put(level, box, x, y, -1, AIR);
				put(level, box, x, y, -2, AIR);
			}
			put(level, box, x, -14, -1, pal.smooth());
			put(level, box, x, -14, -2, pal.smooth());
		}
		put(level, box, 9, -10, -2, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
	}
}
