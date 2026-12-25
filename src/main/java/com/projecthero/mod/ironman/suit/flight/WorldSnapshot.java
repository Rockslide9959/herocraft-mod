package com.projecthero.mod.ironman.suit.flight;

import com.projecthero.mod.ProjectHeroMod;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;

import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBlockTags;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * v0.18.11 suit flight: a copy of the blocks round a flight, taken on the server thread chunk by chunk and then read by a search on
 * another thread. All-air and all-stone sections are only marked, not copied, so a chunk costs a few microseconds. Chunks that are not
 * loaded stay {@link FlightGrid#UNKNOWN}; nothing here ever loads one.
 */
public final class WorldSnapshot implements FlightGrid, BlockGetter {
	/** Half the width and height of the body the ways are searched for (the chest plate, the biggest part). */
	public static final double HALF_W = 0.26, HALF_H = 0.24;
	/** Cells above the build limit that still count as sky. */
	static final int OVER_TOP = 24;

	

	/** One chunk's blocks as they were at {@code taken}. Never changed again, so searches on other threads can share it. */
	static final class Chunk {
		long taken;
		/** Per section: null = all air, {@link #FULL} = nothing but full blocks, else the copied states. */
		Object[] sections;
		short[] top;
	}

	private static final Object FULL = new Object();

	private final Long2ObjectOpenHashMap<Chunk> chunks = new Long2ObjectOpenHashMap<>();
	private final int minY, height, maxY;
	private final boolean smash;
	final FlightSize size;
	private long lastKey = Long.MIN_VALUE;
	private Chunk last;
	private final BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();

	public WorldSnapshot(ServerLevel level, boolean smash) {
		this(level, smash, FlightSize.PART);
	}

	WorldSnapshot(ServerLevel level, boolean smash, FlightSize size) {
		this.size = size;
		this.minY = level.getMinBuildHeight();
		this.height = level.getHeight();
		this.maxY = level.getMaxBuildHeight();
		this.smash = smash;
	}

	/** Copies of chunks taken a moment ago, shared by the searches of one flight. */
	static final class Copies {
		private final Long2ObjectOpenHashMap<Chunk> kept = new Long2ObjectOpenHashMap<>();
		int copied;

		void clear() {
			kept.clear();
		}
	}

	/** Put one chunk in if it is loaded (a copy at most {@code maxAge} ticks old will do); false when it is not. Server thread. */
	boolean add(ServerLevel level, int cx, int cz, Copies copies, int maxAge) {
		long key = ChunkPos.asLong(cx, cz);
		if (chunks.containsKey(key)) {
			return true;
		}
		long now = level.getGameTime();
		Chunk old = copies.kept.get(key);
		if (old != null && now - old.taken <= maxAge) {
			chunks.put(key, old);
			return true;
		}
		Chunk c = copy(level, cx, cz);
		if (c == null) {
			return false;
		}
		copies.copied++;
		copies.kept.put(key, c);
		if (copies.kept.size() > 1200) {
			copies.kept.values().removeIf(k -> now - k.taken > maxAge);
		}
		chunks.put(key, c);
		return true;
	}

	private static Chunk copy(ServerLevel level, int cx, int cz) {
		LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
		if (chunk == null) {
			return null;
		}
		Chunk c = new Chunk();
		c.taken = level.getGameTime();
		LevelChunkSection[] src = chunk.getSections();
		c.sections = new Object[src.length];
		for (int i = 0; i < src.length; i++) {
			LevelChunkSection s = src[i];
			c.sections[i] = s.hasOnlyAir() ? null : !s.maybeHas(b -> kindOf(b) != K_FULL) ? FULL : s.getStates().copy();
		}
		c.top = new short[256];
		Heightmap map = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.MOTION_BLOCKING);
		for (int x = 0; x < 16; x++) {
			for (int z = 0; z < 16; z++) {
				c.top[x << 4 | z] = (short) map.getFirstAvailable(x, z);
			}
		}
		return c;
	}

	boolean has(int cx, int cz) {
		return chunks.containsKey(ChunkPos.asLong(cx, cz));
	}

	public int size() {
		return chunks.size();
	}

	private Chunk chunk(int x, int z) {
		long key = ChunkPos.asLong(x >> 4, z >> 4);
		if (key != lastKey) {
			lastKey = key;
			last = chunks.get(key);
		}
		return last;
	}

	@SuppressWarnings("unchecked")
	private BlockState state(Chunk c, int x, int y, int z) {
		if (y < minY || y >= maxY) {
			return Blocks.AIR.defaultBlockState();
		}
		Object s = c.sections[y - minY >> 4];
		return s == null ? Blocks.AIR.defaultBlockState() : s == FULL ? Blocks.STONE.defaultBlockState()
				: ((PalettedContainer<BlockState>) s).get(x & 15, y & 15, z & 15);
	}

	// ------------------------------------------------------------------ what a block is to a flying part

	/** Kinds of block state, worked out once each (numbers only: nothing here keeps a world alive). */
	static final byte K_AIR = 1, K_FULL = 2, K_PART = 3, K_TALL = 4, K_LEAF = 5, K_GLASS = 6, K_WATER = 7, K_LAVA = 8, K_STICKY = 9,
			K_FIRE = 10, K_DOOR = 11;
	private static volatile byte[] kinds = new byte[0];

	/** Tags can change with a data reload: forget what was worked out. */
	public static void forget() {
		kinds = new byte[0];
	}

	/** Nothing to bump into: air, water, lava, webs, fire. */
	static boolean thin(byte k) {
		return k == K_AIR || k >= K_WATER && k <= K_FIRE;
	}

	static byte kindOf(BlockState s) {
		if (s.isAir()) {
			return K_AIR;
		}
		int id = Block.getId(s);
		byte[] k = kinds;
		if (id >= k.length) {
			k = kinds = java.util.Arrays.copyOf(k, Math.max(id + 1, Block.BLOCK_STATE_REGISTRY.size()));
		}
		byte v = k[id];
		if (v == 0) {
			k[id] = v = work(s);
		}
		return v;
	}

	private static byte work(BlockState s) {
		if (s.is(BlockTags.LEAVES)) {
			return K_LEAF;
		}
		if (s.is(ConventionalBlockTags.GLASS_BLOCKS) || s.is(ConventionalBlockTags.GLASS_PANES)) {
			return s.getDestroySpeed(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, BlockPos.ZERO) < 0 ? K_FULL : K_GLASS;
		}
		if (s.hasProperty(BlockStateProperties.OPEN) && !s.getValue(BlockStateProperties.OPEN)
				&& (s.is(BlockTags.DOORS) || s.is(BlockTags.TRAPDOORS) || s.is(BlockTags.FENCE_GATES))) {
			return K_DOOR;
		}
		VoxelShape shape;
		try {
			shape = s.getCollisionShape(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
		} catch (RuntimeException e) {
			return K_FULL; // a modded shape that needs the real world: keep out of it
		}
		if (shape.isEmpty()) {
			FluidState f = s.getFluidState();
			if (f.getType().isSame(Fluids.LAVA)) {
				return K_LAVA;
			}
			if (!f.isEmpty()) {
				return K_WATER;
			}
			if (s.is(Blocks.COBWEB) || s.is(Blocks.POWDER_SNOW) || s.is(Blocks.SWEET_BERRY_BUSH)) {
				return K_STICKY;
			}
			return s.is(BlockTags.FIRE) ? K_FIRE : K_AIR;
		}
		if (Block.isShapeFullBlock(shape)) {
			return K_FULL;
		}
		return shape.max(net.minecraft.core.Direction.Axis.Y) > 1.0 ? K_TALL : K_PART;
	}

	// ------------------------------------------------------------------ the grid

	@Override
	public int info(int x, int y, int z) {
		if (y < minY || y >= maxY + OVER_TOP) {
			return SOLID;
		}
		Chunk c = chunk(x, z);
		if (c == null) {
			return UNKNOWN;
		}
		int sky = y >= c.top[(x & 15) << 4 | z & 15] ? SKY : 0;
		if (y >= maxY) {
			return FlightGrid.open(1f, PLAIN | SKY);
		}
		BlockState s = state(c, x, y, z);
		byte k = kindOf(s);
		if (k == K_FULL || k == K_LAVA) {
			return SOLID; // (lava is never a way)
		}
		if (size.tall()) {
			return upright(c, x, y, z, s, k, sky);
		}
		boolean tallBelow = y > minY && tall(state(c, x, y - 1, z));
		if (k == K_DOOR) {
			// shut: a way for nobody, unless it leaves room beside it (a trapdoor flat on the floor)
			int a = s.is(BlockTags.TRAPDOORS) ? anchor(c, x, y, z, s, tallBelow) : -1;
			return a < 0 ? SOLID | DOOR : FlightGrid.open(1.3f, a << ANCHOR_SHIFT);
		}
		if (k == K_PART || k == K_TALL || tallBelow || (k == K_LEAF || k == K_GLASS) && !smash) {
			if (k == K_LEAF) {
				return SOLID;
			}
			int a = anchor(c, x, y, z, s, tallBelow);
			return a < 0 ? SOLID : FlightGrid.open(1.3f, a << ANCHOR_SHIFT | sky);
		}
		return switch (k) {
			case K_LEAF -> FlightGrid.open(9f, PLAIN | BREAK);
			case K_GLASS -> FlightGrid.open(45f, PLAIN | BREAK);
			case K_WATER -> FlightGrid.open(1.8f, PLAIN | sky);
			case K_STICKY -> FlightGrid.open(8f, PLAIN | sky);
			case K_FIRE -> FlightGrid.open(6f, PLAIN | sky);
			default -> FlightGrid.open(1f, PLAIN | sky);
		};
	}

	/** As {@link #info} for a whole suit: this cell and the one above it. */
	private int upright(Chunk c, int x, int y, int z, BlockState s, byte k, int sky) {
		BlockState o = state(c, x, y + 1, z);
		byte u = kindOf(o);
		if (u == K_FULL || u == K_LAVA) {
			return SOLID;
		}
		if ((k == K_DOOR || u == K_DOOR) && !(k == K_DOOR && s.is(BlockTags.TRAPDOORS))) {
			return SOLID | DOOR;
		}
		boolean a = passable(k), b = passable(u);
		float cost = Math.max(cost(k), cost(u));
		if (a && b && !(y > minY && tall(state(c, x, y - 1, z)))) {
			boolean breaks = k == K_LEAF || k == K_GLASS || u == K_LEAF || u == K_GLASS;
			return FlightGrid.open(cost, PLAIN | (breaks ? BREAK : sky));
		}
		if (k == K_LEAF || u == K_LEAF) {
			return SOLID;
		}
		int i = anchor(c, x, y, z, s, y > minY && tall(state(c, x, y - 1, z)));
		return i < 0 ? SOLID : FlightGrid.open(Math.max(1.3f, cost), i << ANCHOR_SHIFT | sky);
	}

	/** Nothing in the block's way, or something that may be smashed. */
	private boolean passable(byte k) {
		return thin(k) || smash && (k == K_LEAF || k == K_GLASS);
	}

	private static float cost(byte k) {
		return switch (k) {
			case K_LEAF -> 9f;
			case K_GLASS -> 45f;
			case K_WATER -> 1.8f;
			case K_STICKY -> 8f;
			case K_FIRE -> 6f;
			default -> 1f;
		};
	}

	private static boolean tall(BlockState s) {
		byte k = kindOf(s);
		return k == K_TALL || k == K_DOOR && s.is(BlockTags.FENCE_GATES);
	}

	private VoxelShape shape(BlockState s, int x, int y, int z) {
		try {
			return s.getCollisionShape(this, at.set(x, y, z));
		} catch (RuntimeException e) {
			ProjectHeroMod.LOGGER.debug("suit flight: no shape for {}", s);
			return net.minecraft.world.phys.shapes.Shapes.block();
		}
	}

	private int anchor(Chunk c, int x, int y, int z, BlockState s, boolean tallBelow) {
		VoxelShape here = shape(s, x, y, z);
		VoxelShape under = tallBelow ? shape(state(c, x, y - 1, z), x, y - 1, z) : null;
		VoxelShape over = size.tall() ? shape(state(c, x, y + 1, z), x, y + 1, z) : null;
		double[][] anchors = size.anchors();
		for (int i = 0; i < anchors.length; i++) {
			double[] a = anchors[i];
			if (!hits(here, a[0], a[1], a[2]) && (under == null || !hits(under, a[0], a[1] + 1, a[2]))
					&& (over == null || !hits(over, a[0], a[1] - 1, a[2]))) {
				return i;
			}
		}
		return -1;
	}

	/** Does the body centred at (x, y, z) in the shape's own block touch it? */
	private boolean hits(VoxelShape shape, double x, double y, double z) {
		double w = size.hw(), h = size.hh();
		if (shape.isEmpty()) {
			return false;
		}
		for (AABB b : shape.toAabbs()) {
			if (b.maxX > x - w + 1e-6 && b.minX < x + w - 1e-6 && b.maxY > y - h + 1e-6 && b.minY < y + h - 1e-6
					&& b.maxZ > z - w + 1e-6 && b.minZ < z + w - 1e-6) {
				return true;
			}
		}
		return false;
	}

	/** The body's place in an open cell. */
	public Vec3 point(int x, int y, int z) {
		double[] a = size.anchors()[(info(x, y, z) & ANCHOR_MASK) >> ANCHOR_SHIFT];
		return new Vec3(x + a[0], y + a[1], z + a[2]);
	}

	@Override
	public boolean link(int x, int y, int z, int nx, int ny, int nz) {
		Vec3 a = point(x, y, z), b = point(nx, ny, nz);
		// every block that can reach the way between the two places
		int x0 = Math.min(x, nx), x1 = Math.max(x, nx), y0 = Math.min(y, ny) - 1, y1 = Math.max(y, ny) + (size.tall() ? 1 : 0), z0 = Math.min(z, nz), z1 = Math.max(z, nz);
		for (int i = x0; i <= x1; i++) {
			for (int k = z0; k <= z1; k++) {
				Chunk c = chunk(i, k);
				if (c == null) {
					return false;
				}
				for (int j = y0; j <= y1; j++) {
					BlockState s = state(c, i, j, k);
					byte kind = kindOf(s);
					if (kind == K_AIR || kind == K_WATER || kind == K_LAVA || kind == K_STICKY || kind == K_FIRE
							|| smash && (kind == K_LEAF || kind == K_GLASS) && (own(i, j, k, x, y, z) || own(i, j, k, nx, ny, nz)) || j == y0 && !tall(s)) {
						continue;
					}
					VoxelShape shape = shape(s, i, j, k);
					for (int n = 0; n <= 8; n++) {
						double f = n / 8.0;
						if (hits(shape, a.x + (b.x - a.x) * f - i, a.y + (b.y - a.y) * f - j, a.z + (b.z - a.z) * f - k)) {
							return false;
						}
					}
				}
			}
		}
		return true;
	}

	/** Is this block one a body in that cell fills? (Only those are broken for it: glass or leaves it would brush past on the way are a wall.) */
	private boolean own(int i, int j, int k, int x, int y, int z) {
		return i == x && k == z && (j == y || size.tall() && j == y + 1);
	}

	// ------------------------------------------------------------------ BlockGetter, for shapes that look at their neighbours

	@Override
	public BlockEntity getBlockEntity(BlockPos pos) {
		return null;
	}

	@Override
	public BlockState getBlockState(BlockPos pos) {
		Chunk c = chunk(pos.getX(), pos.getZ());
		return c == null ? Blocks.AIR.defaultBlockState() : state(c, pos.getX(), pos.getY(), pos.getZ());
	}

	@Override
	public FluidState getFluidState(BlockPos pos) {
		return getBlockState(pos).getFluidState();
	}

	@Override
	public int getHeight() {
		return height;
	}

	@Override
	public int getMinBuildHeight() {
		return minY;
	}
}
