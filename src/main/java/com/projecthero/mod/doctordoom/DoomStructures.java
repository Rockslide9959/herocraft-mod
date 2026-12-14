package com.projecthero.mod.doctordoom;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * v0.18.7: the Doomsday Clock's code-built structures -- <b>Rift Anchors</b> (a pylon around a green core) and the <b>Latverian
 * Embassy</b> (a dark keep whose vault holds the Time Platform). Every block goes through {@link TempBlocks}: only air and natural
 * ground are ever replaced, and all of it is put back when the event ends. A site is only used if its whole footprint is fair game,
 * so nothing is built into, onto or around a player's build.
 */
public final class DoomStructures {
	private DoomStructures() {
	}

	/** A site near {@code around} at distance {@code min..max} whose footprint (radius {@code r}, height {@code h}) is all fair game; null if none. */
	public static BlockPos findSite(ServerLevel level, BlockPos around, int min, int max, int r, int h, RandomSource rnd) {
		for (int attempt = 0; attempt < 24; attempt++) {
			double a = rnd.nextDouble() * Math.PI * 2;
			int d = min + rnd.nextInt(Math.max(1, max - min));
			int x = around.getX() + (int) (Math.cos(a) * d), z = around.getZ() + (int) (Math.sin(a) * d);
			level.getChunk(x >> 4, z >> 4);
			int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
			BlockPos base = new BlockPos(x, y, z);
			if (y <= level.getMinBuildHeight() + 2 || !level.getFluidState(base.below()).isEmpty() || !fair(level, base, r, h)) {
				continue;
			}
			return base;
		}
		return null;
	}

	private static boolean fair(ServerLevel level, BlockPos base, int r, int h) {
		for (int dx = -r; dx <= r; dx++) {
			for (int dz = -r; dz <= r; dz++) {
				int gy = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, base.getX() + dx, base.getZ() + dz);
				if (Math.abs(gy - base.getY()) > 3) {
					return false; // too steep (or something built there)
				}
				for (int dy = -1; dy <= h; dy++) {
					if (!TempBlocks.mayReplace(level, base.offset(dx, dy, dz))) {
						return false;
					}
				}
			}
		}
		return true;
	}

	/** Builds a Rift Anchor pylon at {@code base}; returns where its core floats. */
	public static BlockPos anchor(ServerLevel level, TempBlocks temp, BlockPos base) {
		BlockState plate = Blocks.POLISHED_BLACKSTONE.defaultBlockState(), trim = Blocks.CRYING_OBSIDIAN.defaultBlockState();
		for (int dx = -3; dx <= 3; dx++) {
			for (int dz = -3; dz <= 3; dz++) {
				double d = Math.sqrt(dx * dx + dz * dz);
				if (d > 3.3) {
					continue;
				}
				temp.place(level, base.offset(dx, -1, dz), d > 2.5 ? trim : plate);
				for (int dy = 0; dy < 8; dy++) {
					temp.place(level, base.offset(dx, dy, dz), Blocks.AIR.defaultBlockState()); // clear grass/snow inside
				}
			}
		}
		// four bent prongs around the core
		int[][] corners = { { 2, 2 }, { -2, 2 }, { 2, -2 }, { -2, -2 } };
		for (int[] c : corners) {
			for (int dy = 0; dy < 5; dy++) {
				temp.place(level, base.offset(c[0], dy, c[1]), dy == 4 ? Blocks.GREEN_STAINED_GLASS.defaultBlockState() : Blocks.OBSIDIAN.defaultBlockState());
			}
			temp.place(level, base.offset(c[0] - Integer.signum(c[0]), 5, c[1] - Integer.signum(c[1])), Blocks.VERDANT_FROGLIGHT.defaultBlockState());
		}
		temp.place(level, base, Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState());
		return base.above(3);
	}

	/** Builds the Latverian Embassy keep at {@code base}; returns the Time Platform's centre (inside the barred vault). */
	public static BlockPos embassy(ServerLevel level, TempBlocks temp, BlockPos base) {
		BlockState wall = Blocks.DEEPSLATE_BRICKS.defaultBlockState(), tile = Blocks.DEEPSLATE_TILES.defaultBlockState(),
				floor = Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState(), roof = Blocks.DEEPSLATE_TILE_SLAB.defaultBlockState(),
				glass = Blocks.GREEN_STAINED_GLASS_PANE.defaultBlockState(), air = Blocks.AIR.defaultBlockState();
		int r = 6, h = 7;
		for (int dx = -r; dx <= r; dx++) {
			for (int dz = -r; dz <= r; dz++) {
				boolean edge = Math.abs(dx) == r || Math.abs(dz) == r;
				boolean corner = Math.abs(dx) == r && Math.abs(dz) == r;
				temp.place(level, base.offset(dx, -1, dz), floor);
				for (int dy = 0; dy < h; dy++) {
					BlockPos p = base.offset(dx, dy, dz);
					if (corner) {
						temp.place(level, p, tile);
					} else if (edge) {
						boolean door = dz == r && Math.abs(dx) <= 1 && dy < 3;
						boolean window = dy == 3 && (Math.abs(dx) == 3 || Math.abs(dz) == 3);
						temp.place(level, p, door ? air : window ? glass : wall);
					} else {
						temp.place(level, p, air);
					}
				}
				temp.place(level, base.offset(dx, h, dz), edge ? tile : roof);
			}
		}
		// towers on the corners
		for (int sx : new int[] { -r, r }) {
			for (int sz : new int[] { -r, r }) {
				for (int dy = h; dy < h + 4; dy++) {
					temp.place(level, base.offset(sx, dy, sz), tile);
				}
				temp.place(level, base.offset(sx, h + 4, sz), Blocks.VERDANT_FROGLIGHT.defaultBlockState());
			}
		}
		// the vault: iron bars round the platform at the back
		BlockPos plat = base.offset(0, 0, -3);
		for (int dx = -2; dx <= 2; dx++) {
			for (int dz = -2; dz <= 2; dz++) {
				boolean ring = Math.abs(dx) == 2 || Math.abs(dz) == 2;
				if (ring) {
					for (int dy = 0; dy < 3; dy++) {
						temp.place(level, plat.offset(dx, dy, dz), Blocks.IRON_BARS.defaultBlockState());
					}
				} else {
					temp.place(level, plat.offset(dx, -1, dz), dx == 0 && dz == 0 ? Blocks.GOLD_BLOCK.defaultBlockState() : Blocks.GREEN_STAINED_GLASS.defaultBlockState());
				}
			}
		}
		// lights inside
		temp.place(level, base.offset(-4, 5, 0), Blocks.VERDANT_FROGLIGHT.defaultBlockState());
		temp.place(level, base.offset(4, 5, 0), Blocks.VERDANT_FROGLIGHT.defaultBlockState());
		return plat;
	}

	/** Opens the vault (the lock core died): its bars go. */
	public static void openVault(ServerLevel level, TempBlocks temp, BlockPos plat) {
		for (int dx = -2; dx <= 2; dx++) {
			for (int dz = -2; dz <= 2; dz++) {
				if (Math.abs(dx) == 2 || Math.abs(dz) == 2) {
					for (int dy = 0; dy < 3; dy++) {
						BlockPos p = plat.offset(dx, dy, dz);
						if (temp.owns(p)) {
							temp.place(level, p, Blocks.AIR.defaultBlockState());
						}
					}
				}
			}
		}
	}
}
