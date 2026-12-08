package com.projecthero.mod.space.mars.trials.place;

import static com.projecthero.mod.space.mars.trials.place.TrialsPlan.FLOOR;
import static com.projecthero.mod.space.mars.trials.place.TrialsPlan.PRISON;

import com.projecthero.mod.space.SpaceBlocks;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * v0.18.2 Trials of Ares: the hand-built parts of a slot (the eight statues, the ruler's box, the fallen's balcony, the prison), built
 * once into a map by chunk and laid over {@link ArenaShape}. Slot-local positions, never changed after it is built.
 */
public final class TrialsDetail {
	private static final class Holder {
		static final TrialsDetail INSTANCE = new TrialsDetail().build();
	}

	private static final BlockState AIR = Blocks.AIR.defaultBlockState();

	private final Long2ObjectOpenHashMap<Long2ObjectOpenHashMap<BlockState>> chunks = new Long2ObjectOpenHashMap<>();

	private final BlockState rock = SpaceBlocks.MARTIAN_ROCK.defaultBlockState();
	private final BlockState bricks = SpaceBlocks.MARTIAN_ROCK_BRICKS.defaultBlockState();
	private final BlockState polished = SpaceBlocks.POLISHED_MARTIAN_ROCK.defaultBlockState();
	private final BlockState dark = Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
	private final BlockState darkSmooth = Blocks.POLISHED_BLACKSTONE.defaultBlockState();
	private final BlockState gilded = Blocks.GILDED_BLACKSTONE.defaultBlockState();
	private final BlockState gold = Blocks.GOLD_BLOCK.defaultBlockState();
	private final BlockState cut = Blocks.CUT_RED_SANDSTONE.defaultBlockState();
	private final BlockState smooth = Blocks.SMOOTH_RED_SANDSTONE.defaultBlockState();
	private final BlockState bronze = Blocks.WAXED_OXIDIZED_CUT_COPPER.defaultBlockState();
	private final BlockState bronzeSmooth = Blocks.WAXED_OXIDIZED_COPPER.defaultBlockState();
	private final BlockState carpet = Blocks.RED_WOOL.defaultBlockState();

	private TrialsDetail() {
	}

	/** The hand-placed blocks of a slot-local chunk, or null. */
	public static Long2ObjectMap<BlockState> chunk(int cx, int cz) {
		return Holder.INSTANCE.chunks.get(ChunkPos.asLong(cx, cz));
	}

	/** What the world looks like here before anybody touches it. */
	public static BlockState original(int x, int y, int z) {
		Long2ObjectMap<BlockState> m = chunk(x >> 4, z >> 4);
		BlockState s = m == null ? null : m.get(BlockPos.asLong(x, y, z));
		return s != null ? s : ArenaShape.at(ArenaShape.col(x, z), y);
	}

	// ---------------------------------------------------------------- tools

	private void set(int x, int y, int z, BlockState s) {
		chunks.computeIfAbsent(ChunkPos.asLong(x >> 4, z >> 4), k -> new Long2ObjectOpenHashMap<>()).put(BlockPos.asLong(x, y, z), s);
	}

	/** Already dug out: the sloping tunnel's floor is its lower end's headroom. */
	private boolean carved(int x, int y, int z) {
		Long2ObjectMap<BlockState> m = chunks.get(ChunkPos.asLong(x >> 4, z >> 4));
		return m != null && m.get(BlockPos.asLong(x, y, z)) == AIR;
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

	/** A room: air inside these bounds (feet at {@code y0}), one block of wall, floor and ceiling round it. */
	private void room(int x0, int y0, int z0, int x1, int y1, int z1, BlockState floor) {
		for (int x = x0 - 1; x <= x1 + 1; x++) {
			for (int y = y0 - 1; y <= y1 + 1; y++) {
				for (int z = z0 - 1; z <= z1 + 1; z++) {
					boolean in = x >= x0 && x <= x1 && z >= z0 && z <= z1;
					if (in && y >= y0 && y <= y1) {
						set(x, y, z, AIR);
					} else if (in && y < y0) {
						set(x, y, z, ArenaShape.hash(x, y, z) % 11 == 0 ? rock : floor);
					} else {
						int h = ArenaShape.hash(x, y, z) % 100;
						set(x, y, z, y == y0 ? darkSmooth : h < 10 ? rock : h < 15 ? polished : bricks);
					}
				}
			}
		}
	}

	private static BlockState stairs(Block b, Direction facing, boolean upside) {
		return b.defaultBlockState().setValue(StairBlock.FACING, facing).setValue(StairBlock.HALF, upside ? Half.TOP : Half.BOTTOM);
	}

	private static BlockState torch(Direction facing) {
		return Blocks.WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING, facing);
	}

	private static BlockState bars(boolean alongX) {
		return Blocks.IRON_BARS.defaultBlockState().setValue(IronBarsBlock.EAST, alongX).setValue(IronBarsBlock.WEST, alongX)
				.setValue(IronBarsBlock.NORTH, !alongX).setValue(IronBarsBlock.SOUTH, !alongX);
	}

	private static BlockState topSlab(Block b) {
		return b.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
	}

	private void lantern(int x, int ceiling, int z, int drop) {
		for (int i = 0; i < drop; i++) {
			set(x, ceiling - i, z, Blocks.CHAIN.defaultBlockState());
		}
		set(x, ceiling - drop, z, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
	}

	private TrialsDetail build() {
		for (int i = 0; i < 8; i++) {
			statue(i);
		}
		rulersBox();
		balcony();
		prison();
		return this;
	}

	// ---------------------------------------------------------------- the statues

	/** A champion of old, 66 blocks tall on an 18-block plinth, breaking through the first two tiers. */
	private void statue(int i) {
		double a = Math.PI / 8 + i * Math.PI / 4;
		double sin = Math.sin(a), cos = Math.cos(a);
		int kind = i % 4;
		for (int x = -130; x <= 130; x++) {
			for (int z = -130; z <= 130; z++) {
				double u = x * cos + z * sin, v = -x * sin + z * cos - 98;
				if (Math.abs(u) > 20 || v < -14 || v > 14) {
					continue;
				}
				for (int y = FLOOR; y < FLOOR + 88; y++) {
					BlockState s = statueAt(u, -v, y - FLOOR, kind, x, y, z);
					if (s != null) {
						set(x, y, z, s);
					}
				}
			}
		}
	}

	private static boolean box(double u, double f, double w, double cu, double cf, double cw, double hu, double hf, double hw) {
		// rounded: the corners of the plan are cut
		double a = Math.abs(u - cu) / hu, b = Math.abs(f - cf) / hf;
		return Math.abs(w - cw) <= hw && a <= 1 && b <= 1 && a + b < 1.62;
	}

	private static double segment(double u, double f, double w, double[] a, double[] b) {
		double dx = b[0] - a[0], dy = b[1] - a[1], dz = b[2] - a[2];
		double t = Mth.clamp(((u - a[0]) * dx + (f - a[1]) * dy + (w - a[2]) * dz) / (dx * dx + dy * dy + dz * dz), 0, 1);
		double ex = u - a[0] - dx * t, ey = f - a[1] - dy * t, ez = w - a[2] - dz * t;
		return Math.sqrt(ex * ex + ey * ey + ez * ez);
	}

	/** {@code f}: towards the arena. {@code w}: up from the floor. Null: leave what is there. */
	private BlockState statueAt(double u, double f, int w, int kind, int x, int y, int z) {
		// the plinth
		if (w < 18) {
			double h = w < 3 || w > 15 ? 11.6 : 10.4;
			if (Math.abs(u) <= h && Math.abs(f) <= h + 2) {
				return w == 15 || w == 2 ? gold : w < 3 || w > 15 ? darkSmooth : Math.abs(u) < 5 && w > 5 && w < 12 && f > 10 ? cut : dark;
			}
			return null;
		}
		double p = w - 18;
		BlockState stone = ArenaShape.hash(x >> 1, y >> 1, z >> 1) % 7 == 0 ? Blocks.SANDSTONE.defaultBlockState() : Blocks.SMOOTH_SANDSTONE.defaultBlockState();
		// the sword / spear / axe / hammer held up in the right hand
		double[] hand = kind == 1 ? new double[] {-12.5, 4, 30} : new double[] {-13, 3, 50};
		if (kind == 1) {
			// a spear planted beside him
			if (Math.hypot(u + 12.5, f - 4) < 1.1 && p < 60) {
				return dark;
			}
			if (Math.abs(f - 4) < 1.2 && p >= 58 && p < 69 && Math.abs(u + 12.5) < (69 - p) * 0.36) {
				return gold;
			}
		} else if (kind == 0 || kind == 2) {
			double up = p - 50;
			if (up > -4 && up < 2 && Math.hypot(u + 13, f - 3) < 1.1) {
				return gilded;
			}
			if (up >= 2 && up < 3.5 && Math.abs(u + 13) < 4.2 && Math.abs(f - 3) < 1.3) {
				return gold;
			}
			if (up >= 3 && up < 20 && Math.abs(f - 3) < 1 && Math.abs(u + 13) < (up > 16 ? (20 - up) * 0.55 : 2.1)) {
				return Blocks.SMOOTH_QUARTZ.defaultBlockState();
			}
		} else {
			double up = p - 50;
			if (up > -10 && up < 14 && Math.hypot(u + 13, f - 3) < 1.1) {
				return dark;
			}
			if (up >= 7 && up < 14 && Math.abs(f - 3) < 2.6 && Math.abs(u + 13) < 3.9) {
				return up < 8 || up > 12.5 ? gold : gilded;
			}
		}
		// the arms
		double right = Math.min(segment(u, f, p, new double[] {-8, 0, 39}, new double[] {-13, 1, kind == 1 ? 33 : 43}),
				segment(u, f, p, new double[] {-13, 1, kind == 1 ? 33 : 43}, hand));
		double left = Math.min(segment(u, f, p, new double[] {8, 0, 39}, new double[] {12.5, 0, 30}),
				segment(u, f, p, new double[] {12.5, 0, 30}, new double[] {12.5, 7, 23}));
		// the shield
		if (f > 7.4 && f < 9.6) {
			double d = Math.hypot(u - 13, (p - 22) * 0.9);
			if (d < 6.8) {
				return d > 5.7 || d < 1.6 ? gold : Math.abs(d - 3.6) < 0.5 ? gold : Blocks.RED_TERRACOTTA.defaultBlockState();
			}
		}
		if (right < 2.5 || left < 2.5) {
			return right < 2.5 && Math.abs(p - hand[2] + 6) < 1.2 ? gold : stone;
		}
		// legs, kilt, chest, shoulders, head
		if (p < 20 && (box(u, f, p, -4.2, 0.5, 10, 3.4, 3.6, 10) || box(u, f, p, 4.2, -0.5, 10, 3.4, 3.6, 10))) {
			return p < 2 || p > 10 && p < 12 ? gold : p < 11 && f > 1 ? bronzeSmooth : stone;
		}
		if (p >= 16 && p < 25 && box(u, f, p, 0, 0, 20.5, 8.6 - (p - 16) * 0.12, 5.4, 4.6)) {
			return p > 23 ? gold : Math.floorMod((int) Math.floor(u), 3) == 0 ? gold : Math.abs(u) < 2 ? carpet : bronze;
		}
		if (p >= 25 && p < 41 && box(u, f, p, 0, 0, 33, 6.4 + (p - 25) * 0.17, 4.4 + (p > 32 ? 0.8 : 0), 8.1)) {
			boolean ridge = f > 3.2 && (Math.abs(u) < 0.8 || p == 33 || p == 29);
			return ridge ? gold : bronzeSmooth;
		}
		if (p >= 37 && p < 43 && (box(u, f, p, -8.6, 0, 40, 4, 4.4, 2.8) || box(u, f, p, 8.6, 0, 40, 4, 4.4, 2.8))) {
			return p == 37 || p == 42 ? gold : bronze;
		}
		if (p >= 41 && p < 44 && Math.hypot(u, f) < 2.8) {
			return stone;
		}
		if (p >= 43 && p < 54 && box(u, f, p, 0, 0.6, 48, 4, 4.6, 5.2)) {
			// a helmet: a dark T for the face, two burning eyes
			if (f > 3.6) {
				if (p >= 48 && p < 50 && Math.abs(u) > 0.9 && Math.abs(u) < 2.8) {
					return Blocks.SHROOMLIGHT.defaultBlockState();
				}
				if (Math.abs(u) < 1 && p < 49) {
					return Blocks.BLACK_CONCRETE.defaultBlockState();
				}
			}
			return p == 51 || p == 43 ? gold : bronzeSmooth;
		}
		// the crest
		if (p >= 53 && p < 61 && Math.abs(u) < (kind == 2 ? 4.2 - Math.abs(f) * 0.3 : 1.2) && Math.abs(f) < 6 - (p - 53) * 0.5) {
			return Blocks.RED_TERRACOTTA.defaultBlockState();
		}
		// the cloak down his back
		if (f < -3.5 && f > -6.5 - (40 - p) * 0.05 && p < 41 && Math.abs(u) < 7 + (40 - p) * 0.08) {
			return Math.floorMod((int) Math.floor(u), 4) == 0 ? Blocks.RED_TERRACOTTA.defaultBlockState() : Blocks.RED_CONCRETE.defaultBlockState();
		}
		// clear the stands round him so he stands free
		return p < 62 && Math.abs(u) < 15 && f < 13 && f > -8 && y > FLOOR + 18 ? AIR : null;
	}

	// ---------------------------------------------------------------- the ruler's box (north, over the great gate)

	private void rulersBox() {
		int floor = 91; // feet
		for (int x = -17; x <= 17; x++) {
			for (int z = -112; z <= -79; z++) {
				int in = -79 - z; // 0 at the front
				boolean gate = Math.abs(x) <= 12 && in < 24;
				for (int y = FLOOR; y <= 127; y++) {
					if (gate && y < FLOOR + 26) {
						continue; // the great gate's own stone
					}
					boolean edge = Math.abs(x) >= 16 || in <= 0;
					if (y < floor - 1) {
						set(x, y, z, y % 9 == 0 ? gilded : edge && (x & 3) == 0 ? darkSmooth : dark);
					} else if (y == floor - 1) {
						set(x, y, z, edge ? gold : Math.abs(x) <= 2 ? carpet : (x + z & 1) == 0 ? darkSmooth : polished);
					} else if (y < 112) {
						set(x, y, z, in >= 31 ? (Math.abs(x) % 6 < 2 ? gilded : carpet) : AIR);
					} else if (in < 30) {
						// the canopy: red and gold, peaked
						int peak = 112 + (16 - Math.abs(x)) / 2;
						set(x, y, z, y == peak ? (x % 4 == 0 ? gold : carpet) : y == 112 && (edge || in == 29) ? gold : AIR);
					}
				}
			}
		}
		// columns, a parapet, braziers
		for (int sx = -1; sx <= 1; sx += 2) {
			for (int z : new int[] {-81, -91, -101, -109}) {
				fill(sx * 14, floor, z, sx * 15, 111, z - 1, polished);
				fill(sx * 14, floor, z, sx * 15, floor, z - 1, gold);
				fill(sx * 14, 111, z, sx * 15, 111, z - 1, gold);
			}
			fill(sx * 9, floor, -82, sx * 10, floor + 1, -83, dark);
			fill(sx * 9, floor + 2, -82, sx * 10, floor + 2, -83, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true));
			lantern(sx * 7, 113, -95, 4);
		}
		for (int x = -13; x <= 13; x++) {
			set(x, floor, -80, x % 3 == 0 ? gilded : Blocks.POLISHED_BLACKSTONE_BRICK_WALL.defaultBlockState());
		}
		// the dais and the throne
		for (int s = 0; s < 3; s++) {
			fill(-7 + s * 2, floor + s, -106, 7 - s * 2, floor + s, -96 - s * 2, s == 1 ? gold : darkSmooth);
		}
		int t = floor + 3;
		fill(-3, t, -105, 3, t + 12, -105, gilded);
		fill(-2, t, -105, 2, t + 9, -105, carpet);
		fill(-3, t + 13, -105, -3, t + 15, -105, gold);
		fill(3, t + 13, -105, 3, t + 15, -105, gold);
		fill(0, t + 13, -105, 0, t + 17, -105, gold);
		fill(-2, t, -104, 2, t, -103, gilded);
		fill(-3, t, -104, -3, t + 1, -102, gold);
		fill(3, t, -104, 3, t + 1, -102, gold);
	}

	/** Feet position of the ruler (slot-local), facing the arena. */
	public static net.minecraft.world.phys.Vec3 rulerSpot() {
		return new net.minecraft.world.phys.Vec3(0.5, 94, -99.5);
	}

	// ---------------------------------------------------------------- the fallen's balcony (south, over gate 0)

	private void balcony() {
		for (int x = -9; x <= 9; x++) {
			for (int z = 81; z <= 98; z++) {
				boolean edge = Math.abs(x) == 9 || z == 81 || z == 98;
				for (int y = 77; y <= 92; y++) {
					if (y < 79) {
						set(x, y, z, dark);
					} else if (y == 79) {
						set(x, y, z, edge ? gilded : polished);
					} else if (edge) {
						if (y <= 80 && z == 81) {
							set(x, y, z, Blocks.POLISHED_BLACKSTONE_BRICK_WALL.defaultBlockState());
						} else if (z == 98 || Math.abs(x) == 9 && y < 86) {
							set(x, y, z, z == 98 ? bricks : bars(false));
						} else {
							// nobody jumps back into the fight
							set(x, y, z, Blocks.BARRIER.defaultBlockState());
						}
					} else {
						set(x, y, z, y == 92 ? Blocks.BARRIER.defaultBlockState() : AIR);
					}
				}
			}
		}
		for (int z : new int[] {86, 90}) {
			for (int x = -6; x <= 6; x++) {
				if (Math.abs(x) > 1) {
					set(x, 80, z, stairs(SpaceBlocks.POLISHED_MARTIAN_ROCK_STAIRS, Direction.SOUTH, false));
				}
			}
		}
		set(-8, 80, 97, Blocks.LANTERN.defaultBlockState());
		set(8, 80, 97, Blocks.LANTERN.defaultBlockState());
	}

	// ---------------------------------------------------------------- the prison

	private void prison() {
		int y = PRISON;
		// ---- the yard: a great sand pit under a high ceiling ----
		room(-17, y, 88, 17, y + 14, 116, smooth);
		for (int x = -17; x <= 17; x++) {
			for (int z = 88; z <= 116; z++) {
				double d = Math.hypot(x, z - 102);
				if (d < 11) {
					set(x, y - 1, z, ArenaShape.hash(x, 3, z) % 4 == 0 ? Blocks.RED_SAND.defaultBlockState() : SpaceBlocks.MARTIAN_SAND.defaultBlockState());
					set(x, y - 2, z, rock);
				} else if (d < 12.2) {
					set(x, y - 1, z, darkSmooth);
				}
			}
		}
		for (int sx = -1; sx <= 1; sx += 2) {
			for (int z : new int[] {90, 98, 106, 114}) {
				fill(sx * 15, y, z, sx * 16, y + 14, z + 1, polished);
				fill(sx * 15, y, z, sx * 16, y, z + 1, darkSmooth);
				fill(sx * 15, y + 10, z, sx * 16, y + 10, z + 1, gilded);
				set(sx * 14, y + 4, z, torch(sx > 0 ? Direction.WEST : Direction.EAST));
				lantern(sx * 9, y + 14, z, 5);
			}
		}
		lantern(0, y + 14, 102, 4);
		// weapon racks and stores
		fill(-13, y, 115, -10, y, 115, Blocks.BARREL.defaultBlockState());
		fill(-13, y + 1, 115, -12, y + 1, 115, Blocks.BARREL.defaultBlockState());
		set(12, y, 115, Blocks.GRINDSTONE.defaultBlockState());
		set(13, y, 115, Blocks.SMITHING_TABLE.defaultBlockState());
		fill(10, y, 90, 10, y + 1, 90, Blocks.HAY_BLOCK.defaultBlockState());

		// ---- the lift hall, under the arena ----
		for (int x = -11; x <= 11; x++) {
			for (int z = TrialsPlan.LIFT_Z - 11; z <= TrialsPlan.LIFT_Z + 11; z++) {
				double d = Math.hypot(x, z - TrialsPlan.LIFT_Z);
				if (d > 11.4) {
					continue;
				}
				double a = Math.atan2(z - TrialsPlan.LIFT_Z, x);
				boolean pillar = Math.abs(a / (Math.PI / 4) - 0.5 - Math.round(a / (Math.PI / 4) - 0.5)) * (Math.PI / 4) * d < 1.1;
				for (int h = -1; h <= 10; h++) {
					if (d <= TrialsPlan.LIFT_R && h >= 0) {
						continue; // the shaft
					}
					BlockState s;
					if (h == -1) {
						s = d <= TrialsPlan.LIFT_R ? (d < 1.5 ? gold : d > 4.3 ? gilded : darkSmooth) : d < 6.6 ? gold : (x + z & 1) == 0 ? polished : bricks;
					} else if (d > 10.2) {
						s = h == 0 || h == 8 ? darkSmooth : bricks;
					} else if (d > 8.4 && pillar) {
						s = h == 6 ? gilded : polished;
					} else {
						s = h >= 9 ? (d < 6.6 ? gilded : bricks) : AIR;
					}
					set(x, y + h, z, s);
				}
			}
		}
		for (int i = 0; i < 4; i++) {
			int dx = i % 2 == 0 ? -7 : 7, dz = i < 2 ? -5 : 5;
			set(dx, y, TrialsPlan.LIFT_Z + dz, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true));
		}
		// the corridor from the yard, with a raised portcullis
		room(-3, y, 78, 3, y + 5, 87, cut);
		fill(-3, y, 77, 3, y + 5, 79, AIR);
		fill(-3, y, 87, 3, y + 5, 88, AIR);
		fill(-3, y - 1, 77, 3, y - 1, 88, cut);
		for (int x = -3; x <= 3; x++) {
			set(x, y + 5, 82, bars(true));
		}
		set(-3, y + 3, 80, torch(Direction.EAST));
		set(3, y + 3, 80, torch(Direction.WEST));
		set(-3, y + 3, 85, torch(Direction.EAST));
		set(3, y + 3, 85, torch(Direction.WEST));

		// ---- the mess hall (east of the yard) ----
		room(22, y, 92, 44, y + 7, 112, Blocks.SPRUCE_PLANKS.defaultBlockState());
		fill(17, y, 100, 22, y + 3, 104, AIR);
		for (int x = 18; x <= 21; x++) {
			for (int z = 99; z <= 105; z++) {
				for (int h = -1; h <= 4; h++) {
					boolean in = z >= 100 && z <= 104 && h >= 0 && h <= 3;
					set(x, y + h, z, in ? AIR : h == -1 ? cut : bricks);
				}
			}
		}
		for (int z : new int[] {95, 99, 105, 109}) {
			for (int x = 26; x <= 36; x++) {
				set(x, y, z, x % 5 == 1 ? Blocks.SPRUCE_FENCE.defaultBlockState() : AIR);
				set(x, y + (x % 5 == 1 ? 1 : 0), z, x % 5 == 1 ? Blocks.SPRUCE_PRESSURE_PLATE.defaultBlockState() : topSlab(Blocks.SPRUCE_SLAB));
				set(x, y, z - 1, stairs(Blocks.SPRUCE_STAIRS, Direction.NORTH, false));
				set(x, y, z + 1, stairs(Blocks.SPRUCE_STAIRS, Direction.SOUTH, false));
			}
		}
		// the kitchen wall: the pots everybody eats from
		for (int z = 96; z <= 108; z++) {
			set(41, y, z, z == 102 ? AIR : darkSmooth);
			if (z % 4 == 0) {
				set(43, y, z, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true));
				set(41, y + 1, z, MarsTrialsBlocks.STEW_POT.defaultBlockState());
			}
		}
		for (int x : new int[] {26, 32, 38}) {
			lantern(x, y + 7, 97, 2);
			lantern(x, y + 7, 107, 2);
		}

		// ---- the armoury: the quartermaster's shop (west of the yard) ----
		room(-36, y, 96, -22, y + 6, 108, darkSmooth);
		for (int x = -21; x <= -18; x++) {
			for (int z = 99; z <= 105; z++) {
				for (int h = -1; h <= 4; h++) {
					boolean in = z >= 100 && z <= 104 && h >= 0 && h <= 3;
					set(x, y + h, z, in ? AIR : h == -1 ? cut : bricks);
				}
			}
		}
		fill(-17, y, 100, -17, y + 3, 104, AIR);
		fill(-22, y, 100, -22, y + 3, 104, AIR);
		for (int z = 98; z <= 106; z++) {
			set(-31, y, z, z == 98 || z == 106 ? gilded : topSlab(Blocks.POLISHED_BLACKSTONE_SLAB));
		}
		fill(-36, y, 97, -36, y + 2, 99, Blocks.BARREL.defaultBlockState());
		fill(-36, y, 105, -36, y + 2, 107, Blocks.BARREL.defaultBlockState());
		set(-35, y, 97, Blocks.ANVIL.defaultBlockState());
		set(-35, y, 107, Blocks.BLAST_FURNACE.defaultBlockState());
		lantern(-28, y + 6, 99, 1);
		lantern(-28, y + 6, 105, 1);

		// ---- the cell block: two floors of cells along an aisle ----
		room(-6, y, 118, 6, y + 12, 150, cut);
		fill(-3, y, 116, 3, y + 5, 118, AIR);
		fill(-3, y - 1, 116, 3, y - 1, 118, cut);
		for (int i = 0; i < TrialsPlan.CELLS; i++) {
			cell(i);
		}
		for (int z = 118; z <= 150; z++) {
			for (int sx = -1; sx <= 1; sx += 2) {
				// the upper walkway
				fill(sx * 6, y + 5, z, sx * 5, y + 5, z, topSlab(SpaceBlocks.POLISHED_MARTIAN_ROCK_SLAB));
				set(sx * 4, y + 5, z, topSlab(SpaceBlocks.POLISHED_MARTIAN_ROCK_SLAB));
				set(sx * 4, y + 6, z, bars(false));
			}
			if (z % 7 == 1) {
				lantern(0, y + 12, z, 3);
			}
		}
		// its stairs, at the far end
		for (int s = 0; s < 6; s++) {
			for (int sx = -1; sx <= 1; sx += 2) {
				set(sx * 4, y + 6, 145 + s, AIR);
				fill(sx * 3, y, 144 + s, sx * 2, y + s - 1 < y ? y : y + s - 1, 144 + s, s == 0 ? AIR : bricks);
				fill(sx * 3, y + s, 144 + s, sx * 2, y + s, 144 + s, stairs(SpaceBlocks.MARTIAN_ROCK_BRICK_STAIRS, Direction.SOUTH, false));
			}
		}
		fill(-4, y + 5, 150, 4, y + 5, 150, topSlab(SpaceBlocks.POLISHED_MARTIAN_ROCK_SLAB));
		fill(-1, y, 150, 1, y + 4, 150, AIR);

		// ---- the tunnel they drag you in through: rough, with chains and torches ----
		for (int i = 0; i <= 260; i++) {
			double k = i / 260.0;
			net.minecraft.world.phys.Vec3 p = TrialsPlan.drag(k);
			int px = Mth.floor(p.x), pz = Mth.floor(p.z), py = Mth.floor(p.y);
			for (int dx = -3; dx <= 3; dx++) {
				for (int dz = -3; dz <= 3; dz++) {
					double d = Math.hypot(dx, dz);
					if (d > 2.9) {
						continue;
					}
					for (int h = 0; h < 5 - (d > 2 ? 1 : 0); h++) {
						set(px + dx, py + h, pz + dz, AIR);
					}
				}
			}
		}
		for (int i = 0; i <= 260; i++) {
			net.minecraft.world.phys.Vec3 p = TrialsPlan.drag(i / 260.0);
			int px = Mth.floor(p.x), pz = Mth.floor(p.z), py = Mth.floor(p.y);
			if (i % 26 == 13) {
				lantern(px, py + 4, pz, 0);
			}
			for (int dx = -3; dx <= 3; dx++) {
				for (int dz = -3; dz <= 3; dz++) {
					if (ArenaShape.hash(px + dx, 5, pz + dz) % 24 == 0 && Math.hypot(dx, dz) < 2.5 && !carved(px + dx, py - 1, pz + dz)) {
						set(px + dx, py - 1, pz + dz, Blocks.GRAVEL.defaultBlockState());
					}
				}
			}
		}
		// from the tunnel through the back door
		fill(-1, y, 150, 1, y + 3, 156, AIR);
		fill(-1, y - 1, 150, 1, y - 1, 156, cut);
		for (int x = -1; x <= 1; x++) {
			set(x, y + 3, 152, bars(true));
		}
	}

	private void cell(int i) {
		net.minecraft.world.phys.Vec3 c = TrialsPlan.cell(i);
		int side = i % 2 == 0 ? -1 : 1;
		int y = Mth.floor(c.y), z = Mth.floor(c.z);
		int in = side * 8, out = side * 12;
		room(Math.min(in, out), y, z - 2, Math.max(in, out), y + 3, z + 2, darkSmooth);
		// the front: bars and an open doorway
		for (int dz = -2; dz <= 2; dz++) {
			for (int h = 0; h <= 3; h++) {
				set(side * 7, y + h, z + dz, Math.abs(dz) <= 0 && h < 3 ? AIR : bars(false));
			}
		}
		// a straw bed, a bucket, chains
		set(out, y, z - 2, Blocks.HAY_BLOCK.defaultBlockState());
		set(out, y, z - 1, Blocks.HAY_BLOCK.defaultBlockState());
		set(out, y, z + 2, Blocks.CAULDRON.defaultBlockState());
		set(out, y + 3, z, Blocks.CHAIN.defaultBlockState());
		set(out, y + 2, z, Blocks.CHAIN.defaultBlockState());
		set(side * 8, y + 2, z + 2, torch(side > 0 ? Direction.EAST : Direction.WEST));
	}
}
