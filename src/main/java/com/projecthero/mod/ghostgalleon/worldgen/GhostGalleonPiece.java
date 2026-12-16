package com.projecthero.mod.ghostgalleon.worldgen;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.ghostgalleon.GalleonBlocks;
import com.projecthero.mod.ghostgalleon.GalleonEntityTypes;
import com.projecthero.mod.ghostgalleon.block.BarnacledGateBlock;
import com.projecthero.mod.ghostgalleon.block.CaptainsLockBlock;
import com.projecthero.mod.ghostgalleon.block.LooseCannonBlock;
import com.projecthero.mod.ghostgalleon.entity.GhostCaptainBoss;
import com.projecthero.mod.ghostgalleon.entity.GhostPirate;
import com.projecthero.mod.loot.HeroVault;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Drowned;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SeaPickleBlock;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * v0.18.7 the <b>Ghost Galleon Wreck</b>, built block by block in local coordinates (bow to local north, {@code -z}; keel at local
 * {@code y = 0}), rotated by {@link #rotation} and clipped to the chunk being generated. The hull is a smooth shape
 * ({@link #halfWidth}): every cell inside it is set explicitly, so the wreck looks the same however the sea floor lies.
 * <ul>
 *   <li><b>Main deck</b> ({@code y 12}): open to the sea, two hatches down, a rotted patch with loose cannons on it (it collapses onto
 *   the gun deck), a snapped mainmast fallen over the port rail, a broken foremast with tattered sails, the mizzen with a crow's nest.</li>
 *   <li><b>Gun deck</b> ({@code y 9-11}, flooded): cannons at every port, Ghost Pirates, the first <b>log page</b> chest in the bow, a
 *   rotted floor patch over the brig with two cannons lashed under the beams (both drop when it gives way), the hatch up into the
 *   cabin.</li>
 *   <li><b>Flooded brig</b> ({@code y 2-7}, bow end of the hold): barred cells, drowned sailors, the second <b>log page</b> chest.</li>
 *   <li><b>Hold</b> ({@code y 2-7}): reached only through the brig door and a hull breach -- both low -- so the top three layers stay a
 *   dry <b>air pocket</b> (water never rises above the openings). Crate stacks to stand on.</li>
 *   <li><b>Secret cargo room</b>: behind two False Hull planks in the hold's port wall (they break in a moment; the real hull doesn't).</li>
 *   <li><b>Treasure room</b> (stern of the hold): behind the Barnacled Portcullis; the Captain's Lock beside it takes the three
 *   pages. A dry dais with the <b>Tier 3 Hero Vault</b> and two treasure chests.</li>
 *   <li><b>Captain's cabin</b> (stern castle, {@code y 13-16}): entered only from below through the gun-deck hatch, so it stays dry.
 *   The ghost captain waits here; he carries the third page.</li>
 *   <li>A smaller wreck, a sloop, lies rammed into the port bow, half buried, with a chest and drowned sailors.</li>
 * </ul>
 * All "randomness" is a stable hash of the piece seed and the cell, so every chunk agrees.
 */
public class GhostGalleonPiece extends StructurePiece {
	// hull extents (local)
	static final int BOW_Z = -26, STERN_Z = 24, CASTLE_Z = 13, FORE_Z = -17;
	static final int HOLD_FLOOR = 1, GUN_FLOOR = 8, MAIN_DECK = 12, CASTLE_ROOF = 17, FORE_DECK = 15;
	/** The hold's water stops at the top of its openings: layers above this are the air pocket. */
	static final int HOLD_WATER_TOP = 4;
	static final int BRIG_BULKHEAD_Z = -9, TREASURE_BULKHEAD_Z = 14;

	// what the tests and the harness read (local)
	public static final BlockPos VAULT = new BlockPos(0, 5, 19);
	public static final BlockPos LOCK = new BlockPos(-2, 3, TREASURE_BULKHEAD_Z);
	public static final BlockPos CAPTAIN = new BlockPos(0, 13, 18);
	public static final BlockPos GUN_DECK_PAGE_CHEST = new BlockPos(0, 9, -19);
	public static final BlockPos BRIG_PAGE_CHEST = new BlockPos(-3, 2, -18);
	public static final BlockPos HOLD_AIR = new BlockPos(0, 6, 2);
	public static final BlockPos CABIN_AIR = new BlockPos(0, 15, 19);
	public static final BlockPos FALSE_HULL = new BlockPos(-4, 6, -1);
	public static final BlockPos CARGO_CHEST = new BlockPos(-6, 6, -2);
	public static final BlockPos GUN_DECK_ROT = new BlockPos(0, GUN_FLOOR, -14);
	public static final BlockPos MAIN_DECK_ROT = new BlockPos(3, MAIN_DECK, -7);

	// the sloop (local): stern on the sea floor, bow rammed into the galleon's port bow
	private static final double[] SLOOP_S = { -19, 0, -4 };
	private static final double[] SLOOP_B = { -8, 6, -15 };

	private final BlockPos origin;
	private final Rotation rotation;
	private final int seaLevel;
	private final long seed;

	public GhostGalleonPiece(BlockPos origin, Rotation rotation, int seaLevel) {
		super(GhostGalleonStructure.PIECE, 0, box(origin, rotation));
		this.origin = origin.immutable();
		this.rotation = rotation;
		this.seaLevel = seaLevel;
		this.seed = ((long) origin.getX() * 341873128712L) ^ ((long) origin.getZ() * 132897987541L) ^ 0x47484F5354L;
	}

	public GhostGalleonPiece(StructurePieceSerializationContext context, CompoundTag tag) {
		super(GhostGalleonStructure.PIECE, tag);
		this.origin = BlockPos.of(tag.getLong("Origin"));
		this.rotation = Rotation.values()[Math.floorMod(tag.getInt("Rot"), 4)];
		this.seaLevel = tag.getInt("Sea");
		this.seed = tag.getLong("Seed");
	}

	@Override
	protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
		tag.putLong("Origin", origin.asLong());
		tag.putInt("Rot", rotation.ordinal());
		tag.putInt("Sea", seaLevel);
		tag.putLong("Seed", seed);
	}

	static BoundingBox box(BlockPos origin, Rotation rot) {
		BlockPos a = at(origin, rot, -23, -9, BOW_Z - 2);
		BlockPos b = at(origin, rot, 10, 30, STERN_Z + 2);
		return BoundingBox.fromCorners(a, b);
	}

	// ------------------------------------------------------------------------------------------------ coordinates

	static BlockPos at(BlockPos origin, Rotation rot, int x, int y, int z) {
		return switch (rot) {
			case CLOCKWISE_90 -> origin.offset(-z, y, x);
			case CLOCKWISE_180 -> origin.offset(-x, y, -z);
			case COUNTERCLOCKWISE_90 -> origin.offset(z, y, -x);
			default -> origin.offset(x, y, z);
		};
	}

	/** Local -> world. */
	public BlockPos world(int x, int y, int z) {
		return at(origin, rotation, x, y, z);
	}

	public BlockPos world(BlockPos local) {
		return world(local.getX(), local.getY(), local.getZ());
	}

	public BlockPos origin() {
		return origin;
	}

	public Rotation rotation() {
		return rotation;
	}

	public int seaLevel() {
		return seaLevel;
	}

	private double noise(int x, int y, int z, int salt) {
		long h = seed ^ (x * 73856093L) ^ (y * 83492791L) ^ (z * 19349663L) ^ (salt * 2654435761L);
		h = (h ^ (h >>> 33)) * 0xff51afd7ed558ccdL;
		h = (h ^ (h >>> 33)) * 0xc4ceb9fe1a85ec53L;
		return ((h ^ (h >>> 33)) >>> 11) / (double) (1L << 53);
	}

	// ------------------------------------------------------------------------------------------------ the hull shape

	/** Half the hull's width at height {@code y}, station {@code z}. */
	static double halfWidth(int y, int z) {
		double base;
		if (z < -14) {
			base = 7.0 * Math.sqrt(Math.max(0, (z - BOW_Z) / 12.0));
		} else if (z > 18) {
			base = 7.0 - (z - 18) / 3.0;
		} else {
			base = 7.0;
		}
		double f = switch (y) {
			case 0 -> 0.35;
			case 1 -> 0.55;
			case 2 -> 0.70;
			case 3 -> 0.80;
			case 4 -> 0.88;
			case 5 -> 0.94;
			default -> y >= 13 ? 0.95 : 1.0;
		};
		return base * f;
	}

	/** The top layer (rail) of the hull at station {@code z}. */
	static int top(int z) {
		return z >= CASTLE_Z ? CASTLE_ROOF + 1 : z <= FORE_Z ? FORE_DECK + 1 : MAIN_DECK + 1;
	}

	static boolean inside(int x, int y, int z) {
		return z >= BOW_Z && z <= STERN_Z && y >= 0 && y <= top(z) && Math.abs(x) <= halfWidth(y, z) + 0.35;
	}

	static boolean shell(int x, int y, int z) {
		return inside(x, y, z) && (!inside(x - 1, y, z) || !inside(x + 1, y, z) || !inside(x, y, z - 1) || !inside(x, y, z + 1)
				|| !inside(x, y - 1, z));
	}

	/** The widest interior x at this height and station. */
	static int innerX(int y, int z) {
		int x = 0;
		while (inside(x + 1, y, z) && !shell(x + 1, y, z)) {
			x++;
		}
		return x;
	}

	/** The dry spots: the hold's air pocket (incl. the treasure and secret rooms) and the cabin. */
	static boolean dryZone(int x, int y, int z) {
		if (!inside(x, y, z)) {
			return false;
		}
		if (y > HOLD_WATER_TOP && y < GUN_FLOOR && z > BRIG_BULKHEAD_Z) {
			return true;
		}
		return z > CASTLE_Z && y > MAIN_DECK && y < CASTLE_ROOF;
	}

	private boolean wet(int x, int y, int z) {
		return world(x, y, z).getY() < seaLevel && !dryZone(x, y, z);
	}

	// ------------------------------------------------------------------------------------------------ drawing

	private WorldGenLevel level;
	private BoundingBox clip;

	private void set(int x, int y, int z, BlockState s) {
		BlockPos p = world(x, y, z);
		if (!clip.isInside(p)) {
			return;
		}
		if (s.hasProperty(BlockStateProperties.WATERLOGGED)) {
			s = s.setValue(BlockStateProperties.WATERLOGGED, wet(x, y, z));
		}
		level.setBlock(p, s.rotate(rotation), 2);
	}

	private void set(int x, int y, int z, Block b) {
		set(x, y, z, b.defaultBlockState());
	}

	/** Water or air, whichever belongs here. */
	private void open(int x, int y, int z) {
		set(x, y, z, wet(x, y, z) ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState());
	}

	private void fill(int x0, int y0, int z0, int x1, int y1, int z1, BlockState s) {
		for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) {
			for (int y = Math.min(y0, y1); y <= Math.max(y0, y1); y++) {
				for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) {
					set(x, y, z, s);
				}
			}
		}
	}

	private void container(int x, int y, int z, BlockState s, String table) {
		set(x, y, z, s);
		BlockPos p = world(x, y, z);
		if (clip.isInside(p) && level.getBlockEntity(p) instanceof RandomizableContainerBlockEntity c) {
			c.setLootTable(ResourceKey.create(Registries.LOOT_TABLE, ProjectHeroMod.id("chests/ghost_galleon/" + table)), seed ^ p.asLong());
		}
	}

	private BlockState chest(Direction facing) {
		return Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, facing);
	}

	private BlockState cannon(Direction facing, boolean hung) {
		return GalleonBlocks.LOOSE_CANNON.defaultBlockState().setValue(LooseCannonBlock.FACING, facing).setValue(LooseCannonBlock.HUNG, hung);
	}

	private static BlockState log(Block b, Direction.Axis axis) {
		return b.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis);
	}

	@Override
	public void postProcess(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator, RandomSource random,
			BoundingBox chunkBox, ChunkPos chunkPos, BlockPos pos) {
		draw(level, chunkBox);
	}

	/** Builds the whole wreck in one go on a live level (gametests, the harness). */
	public void buildAll(ServerLevel level) {
		draw(level, getBoundingBox());
	}

	private void draw(WorldGenLevel level, BoundingBox clip) {
		this.level = level;
		this.clip = clip;
		try {
			hull();
			interior();
			masts();
			sloop();
			mobs();
		} finally {
			this.level = null;
			this.clip = null;
		}
	}

	// ------------------------------------------------------------------------------------------------ hull, decks

	private void hull() {
		BlockState plank = Blocks.DARK_OAK_PLANKS.defaultBlockState();
		BlockState strake = Blocks.SPRUCE_PLANKS.defaultBlockState();
		BlockState deck = Blocks.SPRUCE_PLANKS.defaultBlockState();
		BlockState rail = Blocks.DARK_OAK_FENCE.defaultBlockState();
		for (int z = BOW_Z; z <= STERN_Z; z++) {
			int top = top(z);
			for (int y = 0; y <= top; y++) {
				int hw = (int) Math.ceil(halfWidth(y, z) + 0.35);
				for (int x = -hw; x <= hw; x++) {
					if (!inside(x, y, z)) {
						continue;
					}
					if (shell(x, y, z)) {
						if (y == top && z != BOW_Z) {
							set(x, y, z, rail);
						} else if (y >= 9 && y <= 11 && z < CASTLE_Z - 1 && z > FORE_Z && noise(x, y, z, 1) < 0.07) {
							open(x, y, z); // rotted-through hull planks along the gun deck
						} else if (y == 10 && Math.abs(x) >= 3 && z > FORE_Z && z < CASTLE_Z && Math.floorMod(z, 4) == 0) {
							open(x, y, z); // gun port
						} else {
							set(x, y, z, y == GUN_FLOOR || y == MAIN_DECK || y == 3 ? strake : plank);
						}
						continue;
					}
					// interior
					if (y == HOLD_FLOOR || y == GUN_FLOOR || y == MAIN_DECK || (z >= CASTLE_Z && y == CASTLE_ROOF) || (z <= FORE_Z && y == FORE_DECK)) {
						set(x, y, z, deck);
					} else {
						open(x, y, z);
					}
				}
			}
			// footing under the keel
			for (int x = -2; x <= 2; x++) {
				if (inside(x, 0, z)) {
					footing(x, z);
				}
			}
		}
	}

	private void footing(int x, int z) {
		for (int d = 1; d <= 8; d++) {
			BlockPos p = world(x, -d, z);
			if (!clip.isInside(p)) {
				return;
			}
			BlockState here = level.getBlockState(p);
			if (!here.isAir() && level.getFluidState(p).isEmpty() && !here.canBeReplaced()) {
				return;
			}
			level.setBlock(p, Blocks.SAND.defaultBlockState(), 2);
		}
	}

	private void interior() {
		BlockState spruce = Blocks.SPRUCE_PLANKS.defaultBlockState();
		BlockState dark = Blocks.DARK_OAK_PLANKS.defaultBlockState();
		BlockState bars = Blocks.IRON_BARS.defaultBlockState();
		BlockState water = Blocks.WATER.defaultBlockState();

		// ---- bulkheads
		for (int y = HOLD_FLOOR + 1; y < GUN_FLOOR; y++) {
			int ix = innerX(y, BRIG_BULKHEAD_Z);
			fill(-ix, y, BRIG_BULKHEAD_Z, ix, y, BRIG_BULKHEAD_Z, spruce);
			int tx = innerX(y, TREASURE_BULKHEAD_Z);
			fill(-tx, y, TREASURE_BULKHEAD_Z, tx, y, TREASURE_BULKHEAD_Z, dark);
		}
		fill(-1, 2, BRIG_BULKHEAD_Z, 1, HOLD_WATER_TOP, BRIG_BULKHEAD_Z, water); // the brig door: low, so the hold's air stays put
		fill(-1, 2, TREASURE_BULKHEAD_Z, 1, HOLD_WATER_TOP, TREASURE_BULKHEAD_Z, GalleonBlocks.BARNACLED_GATE.defaultBlockState());
		set(LOCK.getX(), LOCK.getY(), LOCK.getZ(), GalleonBlocks.CAPTAINS_LOCK.defaultBlockState().setValue(CaptainsLockBlock.FACING, Direction.NORTH));

		// cabin front wall (seals the dry cabin from the open main deck), with glass windows
		for (int y = MAIN_DECK + 1; y < CASTLE_ROOF; y++) {
			int ix = innerX(y, CASTLE_Z);
			for (int x = -ix; x <= ix; x++) {
				set(x, y, CASTLE_Z, (y == 14 || y == 15) && Math.abs(x) == 3 ? Blocks.GLASS.defaultBlockState() : spruce);
			}
		}
		// forecastle aft wall with its doorway
		for (int y = MAIN_DECK + 1; y < FORE_DECK; y++) {
			int ix = innerX(y, FORE_Z);
			for (int x = -ix; x <= ix; x++) {
				if (Math.abs(x) > 1) {
					set(x, y, FORE_Z, spruce);
				}
			}
		}
		fill(-1, MAIN_DECK + 1, FORE_Z, 1, FORE_DECK - 1, FORE_Z, water);
		container(0, MAIN_DECK + 1, -21, Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP), "hold");

		// ---- main deck: hatches, the rotted patch with its cannons, capstan, sea pickles
		fill(-1, MAIN_DECK, -4, 1, MAIN_DECK, -3, water);
		fill(-1, MAIN_DECK, 9, 0, MAIN_DECK, 10, water);
		fill(2, MAIN_DECK, -8, 4, MAIN_DECK, -6, GalleonBlocks.ROTTED_DECK.defaultBlockState());
		set(MAIN_DECK_ROT.getX(), MAIN_DECK + 1, MAIN_DECK_ROT.getZ(), cannon(Direction.EAST, false));
		set(2, MAIN_DECK + 1, -6, Blocks.BARREL.defaultBlockState());
		set(3, MAIN_DECK + 1, 6, log(Blocks.SPRUCE_LOG, Direction.Axis.Y));
		set(3, MAIN_DECK + 2, 6, Blocks.SPRUCE_SLAB.defaultBlockState());
		for (int z = FORE_Z + 1; z < CASTLE_Z; z++) {
			for (int x = -5; x <= 5; x++) {
				if (noise(x, MAIN_DECK + 1, z, 7) < 0.035 && inside(x, MAIN_DECK + 1, z) && !shell(x, MAIN_DECK + 1, z)) {
					set(x, MAIN_DECK + 1, z, Blocks.SEA_PICKLE.defaultBlockState().setValue(SeaPickleBlock.PICKLES, 1 + (int) (noise(x, 0, z, 8) * 4)));
				}
			}
		}

		// ---- gun deck: cannons at the ports, pillars, lanterns, the page chest, the rotted patch over the brig, hatches
		for (int z = FORE_Z + 1; z < CASTLE_Z; z++) {
			if (Math.floorMod(z, 4) != 0) {
				continue;
			}
			int ix = innerX(10, z);
			if (ix < 3) {
				continue;
			}
			set(ix, 9, z, cannon(Direction.EAST, false));
			set(-ix, 9, z, cannon(Direction.WEST, false));
		}
		for (int z : new int[] { -6, 2, 10 }) {
			for (int x : new int[] { -2, 2 }) {
				fill(x, 9, z, x, 11, z, log(Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.Y));
			}
		}
		for (int z : new int[] { -10, -2, 6, 18 }) {
			set(0, 11, z, Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
		}
		container(GUN_DECK_PAGE_CHEST.getX(), GUN_DECK_PAGE_CHEST.getY(), GUN_DECK_PAGE_CHEST.getZ(), chest(Direction.SOUTH), "gun_deck");
		fill(-1, GUN_FLOOR, -15, 1, GUN_FLOOR, -13, GalleonBlocks.ROTTED_DECK.defaultBlockState());
		set(-1, 11, -14, cannon(Direction.WEST, true));
		set(1, 11, -14, cannon(Direction.EAST, true));
		fill(2, GUN_FLOOR, -18, 3, GUN_FLOOR, -18, water); // the brig hatch
		fill(0, MAIN_DECK, 16, 1, MAIN_DECK, 16, water); // the hatch up into the cabin: water stops at the hole, the cabin stays dry
		container(-3, 9, 17, Blocks.BARREL.defaultBlockState(), "hold");
		container(3, 9, 20, Blocks.BARREL.defaultBlockState(), "hold");

		// ---- the flooded brig
		for (int z = -19; z <= -11; z++) {
			fill(-1, 2, z, -1, 4, z, bars);
			fill(1, 2, z, 1, 4, z, bars);
		}
		for (int x = -4; x <= 4; x++) {
			if (Math.abs(x) >= 2) {
				fill(x, 2, -15, x, 4, -15, bars);
			}
		}
		for (int z : new int[] { -17, -12 }) {
			fill(-1, 2, z, -1, 3, z, water); // bent-open cell bars
			fill(1, 2, z, 1, 3, z, water);
		}
		container(BRIG_PAGE_CHEST.getX(), BRIG_PAGE_CHEST.getY(), BRIG_PAGE_CHEST.getZ(), chest(Direction.EAST), "brig");
		set(3, 2, -12, Blocks.SKELETON_SKULL.defaultBlockState());
		set(0, 7, -14, Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));

		// ---- the hold: the starboard breach, crate stacks to stand on, lanterns in the air pocket
		for (int z = 0; z <= 2; z++) {
			for (int y = 2; y <= HOLD_WATER_TOP; y++) {
				int ix = innerX(y, z) + 1;
				open(ix, y, z);
				for (int d = 1; d <= 3; d++) {
					BlockPos p = world(ix + d, y, z);
					if (clip.isInside(p) && p.getY() < seaLevel && !level.getBlockState(p).isAir()) {
						set(ix + d, y, z, water); // cut through any sand banked against the breach
					}
				}
			}
		}
		crates(3, 4, -6, -5);
		crates(-3, -2, 6, 7);
		crates(2, 3, 9, 10);
		container(3, 5, -6, Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP), "hold");
		container(-3, 5, 7, Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP), "hold");
		for (int z : new int[] { -4, 4, 11 }) {
			set(0, 7, z, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
		}

		// ---- the secret cargo room, behind the False Hull in the port wall of the hold
		for (int z = -4; z <= 3; z++) {
			fill(-4, 2, z, -4, 7, z, dark);
		}
		fill(-6, 2, -4, -5, 7, -4, dark);
		fill(-6, 2, 3, -5, 7, 3, dark);
		// floor at y 5 (the outer shell is still at x -6 there), room y 6..7, a crate step up from the hold
		fill(-6, 2, -3, -5, HOLD_WATER_TOP + 1, 2, spruce);
		fill(-6, 6, -3, -5, 7, 2, Blocks.AIR.defaultBlockState());
		crates(-3, -3, -1, 0);
		fill(-3, 5, -1, -3, 5, 0, Blocks.STRIPPED_DARK_OAK_WOOD.defaultBlockState());
		fill(-4, 6, -1, -4, 7, 0, GalleonBlocks.FALSE_HULL.defaultBlockState());
		container(CARGO_CHEST.getX(), CARGO_CHEST.getY(), CARGO_CHEST.getZ(), chest(Direction.EAST), "cargo");
		container(-6, 6, 1, chest(Direction.EAST), "cargo");
		set(-6, 6, 2, Blocks.GOLD_BLOCK);
		set(-5, 6, 2, Blocks.RAW_GOLD_BLOCK);
		set(-6, 7, 2, Blocks.BARREL.defaultBlockState());
		set(-5, 7, 0, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));

		// ---- the treasure room: a dry dais with the vault and two chests
		fill(-2, 2, 17, 2, HOLD_WATER_TOP - 1, 21, dark);
		for (int x = -2; x <= 2; x++) {
			for (int z = 17; z <= 21; z++) {
				set(x, HOLD_WATER_TOP, z, (x + z) % 2 == 0 ? Blocks.GOLD_BLOCK.defaultBlockState() : Blocks.DARK_PRISMARINE.defaultBlockState());
			}
		}
		set(-3, 2, 16, Blocks.RAW_GOLD_BLOCK);
		set(3, 2, 18, Blocks.GOLD_BLOCK);
		BlockPos v = world(VAULT);
		if (clip.isInside(v)) {
			level.setBlock(v, HeroVault.state(3, rotation.rotate(Direction.NORTH)), 2);
		}
		container(-2, 5, 18, chest(Direction.NORTH), "treasure");
		container(2, 5, 18, chest(Direction.NORTH), "treasure");
		set(0, 7, 18, Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));

		// ---- the captain's cabin
		for (int z = CASTLE_Z + 2; z <= 21; z++) {
			for (int x = -1; x <= 1; x++) {
				if (!(z == 16 && x >= 0)) {
					set(x, MAIN_DECK + 1, z, Blocks.RED_CARPET.defaultBlockState());
				}
			}
		}
		for (int z = CASTLE_Z + 1; z <= CASTLE_Z + 3; z++) {
			int ix = innerX(13, z);
			fill(ix, 13, z, ix, 14, z, Blocks.BOOKSHELF.defaultBlockState());
			fill(-ix, 13, z, -ix, 14, z, Blocks.BOOKSHELF.defaultBlockState());
		}
		set(-2, 13, 19, Blocks.CARTOGRAPHY_TABLE);
		set(-2, 14, 19, Blocks.CANDLE.defaultBlockState().setValue(BlockStateProperties.LIT, true));
		container(3, 13, 20, chest(Direction.WEST), "cabin");
		set(0, 16, 17, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
		set(0, 16, 21, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
		// stern windows
		for (int y = 14; y <= 15; y++) {
			for (int x = -2; x <= 2; x++) {
				int z = STERN_Z;
				while (z > CASTLE_Z && !shell(x, y, z)) {
					z--;
				}
				if (shell(x, y, z) && Math.abs(x) != 1) {
					set(x, y, z, Blocks.GLASS.defaultBlockState());
				}
			}
		}
	}

	private void crates(int x0, int x1, int z0, int z1) {
		for (int x = x0; x <= x1; x++) {
			for (int z = z0; z <= z1; z++) {
				for (int y = 2; y <= HOLD_WATER_TOP; y++) {
					set(x, y, z, noise(x, y, z, 3) < 0.5 ? Blocks.SPRUCE_PLANKS.defaultBlockState() : Blocks.STRIPPED_DARK_OAK_WOOD.defaultBlockState());
				}
			}
		}
	}

	// ------------------------------------------------------------------------------------------------ masts and sails

	private void masts() {
		// foremast: broken, with its yard and a tattered sail
		fill(0, GUN_FLOOR + 1, -12, 0, 21, -12, log(Blocks.SPRUCE_LOG, Direction.Axis.Y));
		set(0, 22, -12, log(Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.Y));
		fill(-5, 20, -12, 5, 20, -12, log(Blocks.SPRUCE_LOG, Direction.Axis.X));
		for (int x = -4; x <= 4; x++) {
			for (int y = 14; y <= 19; y++) {
				double n = noise(x, y, -11, 11);
				if (n > 0.3 + (19 - y) * 0.06) {
					set(x, y, -11, (n > 0.75 ? Blocks.GRAY_WOOL : Blocks.LIGHT_GRAY_WOOL).defaultBlockState());
				}
			}
		}
		// mainmast: snapped, the top lies across the port rail onto the sea floor
		fill(0, GUN_FLOOR + 1, 2, 0, 16, 2, log(Blocks.SPRUCE_LOG, Direction.Axis.Y));
		set(0, 17, 2, log(Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.Y));
		line(-1, 16, 3, -18, 0, 9);
		// mizzen on the poop deck, crow's nest
		fill(0, CASTLE_ROOF + 1, 18, 0, 26, 18, log(Blocks.SPRUCE_LOG, Direction.Axis.Y));
		set(0, 27, 18, log(Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.Y));
		for (int x = -1; x <= 1; x++) {
			for (int z = 17; z <= 19; z++) {
				if (x != 0 || z != 18) {
					set(x, 24, z, Blocks.SPRUCE_SLAB.defaultBlockState());
					set(x, 25, z, Blocks.SPRUCE_FENCE.defaultBlockState());
				}
			}
		}
		set(0, 25, 18, log(Blocks.SPRUCE_LOG, Direction.Axis.Y));
	}

	/** A fallen spar from a to b (logs along the main axis). */
	private void line(int x0, int y0, int z0, int x1, int y1, int z1) {
		int steps = Math.max(Math.abs(x1 - x0), Math.max(Math.abs(y1 - y0), Math.abs(z1 - z0)));
		BlockState spar = log(Blocks.SPRUCE_LOG, Direction.Axis.X);
		for (int i = 0; i <= steps; i++) {
			double t = i / (double) steps;
			int x = (int) Math.round(x0 + (x1 - x0) * t), y = (int) Math.round(y0 + (y1 - y0) * t), z = (int) Math.round(z0 + (z1 - z0) * t);
			if (dryZone(x, y, z) || (inside(x, y, z) && !shell(x, y, z) && y <= MAIN_DECK)) {
				continue; // never through the dry rooms or into the decks below
			}
			set(x, y, z, spar);
		}
	}

	// ------------------------------------------------------------------------------------------------ the sloop

	private double[] sloopAxes() {
		double ux = SLOOP_B[0] - SLOOP_S[0], uy = SLOOP_B[1] - SLOOP_S[1], uz = SLOOP_B[2] - SLOOP_S[2];
		double len = Math.sqrt(ux * ux + uy * uy + uz * uz);
		ux /= len;
		uy /= len;
		uz /= len;
		double vx = -uz, vz = ux, vl = Math.sqrt(vx * vx + vz * vz);
		vx /= vl;
		vz /= vl;
		// w = v x u
		double wx = 0 * uz - vz * uy, wy = vz * ux - vx * uz, wz = vx * uy - 0 * ux;
		return new double[] { ux, uy, uz, vx, 0, vz, wx, wy, wz, len };
	}

	private void sloop() {
		double[] a = sloopAxes();
		double len = a[9];
		BlockState hullB = Blocks.OAK_PLANKS.defaultBlockState();
		BlockState deckB = Blocks.STRIPPED_OAK_WOOD.defaultBlockState();
		for (int x = -22; x <= -5; x++) {
			for (int y = -2; y <= 10; y++) {
				for (int z = -19; z <= 0; z++) {
					if (inside(x, y, z)) {
						continue; // never into the galleon
					}
					double px = x - SLOOP_S[0], py = y - SLOOP_S[1], pz = z - SLOOP_S[2];
					double t = px * a[0] + py * a[1] + pz * a[2];
					double lat = px * a[3] + pz * a[5];
					double up = px * a[6] + py * a[7] + pz * a[8];
					if (t < 0 || t > len || up < -1.5 || up > 2.5) {
						continue;
					}
					double sw = 2.6 * Math.sqrt(Math.min(1.0, (len - t) / 5.0)) * (up < -0.5 ? 0.6 : 1.0);
					if (Math.abs(lat) > sw) {
						continue;
					}
					if (t > 9 && t < 10.5 && noise(x, y, z, 21) < 0.65) {
						continue; // broken amidships
					}
					boolean sh = Math.abs(lat) > sw - 1.0 || up < -0.5 || t < 1.0;
					if (sh) {
						if (noise(x, y, z, 22) < 0.08 && up > 0) {
							open(x, y, z);
						} else {
							set(x, y, z, hullB);
						}
					} else if (up > 1.5) {
						if (t > 5 && t < 7.5) {
							open(x, y, z);
						} else {
							set(x, y, z, deckB);
						}
					} else {
						open(x, y, z);
					}
				}
			}
		}
		int[] c = sloopPoint(5.0, 0.0);
		container(c[0], c[1], c[2], chest(Direction.EAST), "sloop");
		int[] m = sloopPoint(11.5, 1.8);
		fill(m[0], m[1], m[2], m[0], m[1] + 3, m[2], log(Blocks.SPRUCE_LOG, Direction.Axis.Y));
	}

	/** The local cell at {@code t} along the sloop, {@code up} above its keel line. */
	int[] sloopPoint(double t, double up) {
		double[] a = sloopAxes();
		return new int[] { (int) Math.round(SLOOP_S[0] + a[0] * t + a[6] * up), (int) Math.round(SLOOP_S[1] + a[1] * t + a[7] * up),
				(int) Math.round(SLOOP_S[2] + a[2] * t + a[8] * up) };
	}

	// ------------------------------------------------------------------------------------------------ the crew

	private void mobs() {
		BlockPos home = world(CAPTAIN);
		if (clip.isInside(home)) {
			GhostCaptainBoss boss = GalleonEntityTypes.GHOST_CAPTAIN.create(level.getLevel());
			if (boss != null) {
				place(boss, CAPTAIN.getX(), CAPTAIN.getY(), CAPTAIN.getZ(), Direction.NORTH);
				boss.setHome(home);
				level.addFreshEntityWithPassengers(boss);
			}
		}
		int[][] pirates = { { -3, 9, -6 }, { 3, 9, -2 }, { -2, 9, 4 }, { 2, 9, 8 }, { 0, 9, 15 }, { -2, 13, -2 }, { 3, 13, 8 },
				{ 0, 13, -20 }, { 0, 5, 0 }, { -1, 5, 10 } };
		for (int[] p : pirates) {
			pirate(p[0], p[1], p[2]);
		}
		int[][] drowned = { { -2, 2, -12 }, { 2, 2, -16 }, { -3, 2, -17 }, { 3, 2, -11 }, { 1, 2, -6 } };
		for (int[] d : drowned) {
			drowned(d[0], d[1], d[2]);
		}
		int[] s = sloopPoint(8.0, 0.3);
		drowned(s[0], s[1], s[2]);
		int[] s2 = sloopPoint(3.5, 0.3);
		drowned(s2[0], s2[1], s2[2]);
	}

	private void place(Mob mob, int x, int y, int z, Direction facing) {
		BlockPos p = world(x, y, z);
		float yaw = rotation.rotate(facing).toYRot();
		mob.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, yaw, 0f);
		mob.setYHeadRot(yaw);
		mob.setYBodyRot(yaw);
		mob.finalizeSpawn(level, level.getCurrentDifficultyAt(p), MobSpawnType.STRUCTURE, null);
		mob.setPersistenceRequired();
	}

	private void pirate(int x, int y, int z) {
		BlockPos p = world(x, y, z);
		if (!clip.isInside(p)) {
			return;
		}
		GhostPirate g = GalleonEntityTypes.GHOST_PIRATE.create(level.getLevel());
		if (g == null) {
			return;
		}
		place(g, x, y, z, Direction.Plane.HORIZONTAL.getRandomDirection(RandomSource.create(seed ^ p.asLong())));
		g.restrictTo(p, 10);
		level.addFreshEntityWithPassengers(g);
	}

	/** A drowned sailor: a vanilla Drowned, named, some with tridents. */
	public static final String SAILOR_TAG = "projecthero_drowned_sailor";

	private void drowned(int x, int y, int z) {
		BlockPos p = world(x, y, z);
		if (!clip.isInside(p)) {
			return;
		}
		Drowned d = net.minecraft.world.entity.EntityType.DROWNED.create(level.getLevel());
		if (d == null) {
			return;
		}
		place(d, x, y, z, Direction.SOUTH);
		d.setItemSlot(EquipmentSlot.MAINHAND, noise(x, y, z, 31) < 0.4 ? new ItemStack(Items.TRIDENT) : ItemStack.EMPTY);
		d.setItemSlot(EquipmentSlot.HEAD, noise(x, y, z, 32) < 0.5 ? new ItemStack(Items.CHAINMAIL_HELMET) : ItemStack.EMPTY);
		d.setDropChance(EquipmentSlot.MAINHAND, 0.05f);
		d.setDropChance(EquipmentSlot.HEAD, 0.05f);
		d.setCustomName(Component.translatable("entity.projecthero.drowned_sailor"));
		d.addTag(SAILOR_TAG);
		d.restrictTo(p, 12);
		level.addFreshEntityWithPassengers(d);
	}

	/** For the tests: a canvas-free check that a local spot belongs to the dry air pocket. */
	public static boolean isDry(BlockPos local) {
		return dryZone(local.getX(), local.getY(), local.getZ());
	}

	/** The loot table a container here uses (tests). */
	public static ResourceKey<LootTable> table(String name) {
		return ResourceKey.create(Registries.LOOT_TABLE, ProjectHeroMod.id("chests/ghost_galleon/" + name));
	}

}
