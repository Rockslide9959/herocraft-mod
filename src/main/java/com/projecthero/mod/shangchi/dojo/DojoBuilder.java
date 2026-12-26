package com.projecthero.mod.shangchi.dojo;

import com.projecthero.mod.coraltemple.worldgen.TempleCanvas;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.block.state.properties.StairsShape;

/**
 * v0.18.11 Shang-Chi: the martial artist's dojo, block by block. Local coordinates: the gate to the north (-Z), the open hall at the back,
 * the sparring ground in the middle, five {@link TrainingPostBlock}s on the west side, and nine poles over water on the east side.
 */
public final class DojoBuilder {
	public static final int X = 12, NORTH = -12, SOUTH = 13, TOP = 12;
	/** Where he stands; outside the gate; the middle of the sparring ground, and how far it goes. */
	public static final BlockPos MASTER = new BlockPos(0, 1, 2), GATE = new BlockPos(0, 1, -14), RING = new BlockPos(0, 1, -3);
	public static final double RING_R = 6.6;
	/** The posts' upper halves, in a bow round the one who stands between them. */
	public static final BlockPos[] POSTS = { new BlockPos(-8, 2, -8), new BlockPos(-10, 2, -5), new BlockPos(-10, 2, -2), new BlockPos(-10, 2, 1), new BlockPos(-8, 2, 4) };
	/** The poles' tops, in the order they are crossed; where one starts, and where one arrives (floors). */
	public static final BlockPos[] POLES = { new BlockPos(9, 1, -7), new BlockPos(10, 2, -5), new BlockPos(8, 2, -4), new BlockPos(9, 3, -2), new BlockPos(10, 3, 0), new BlockPos(8, 4, 1),
			new BlockPos(9, 4, 3), new BlockPos(10, 3, 5), new BlockPos(8, 3, 6) };
	public static final BlockPos START = new BlockPos(9, 0, -9), GOAL = new BlockPos(9, 3, 8);
	private static final BlockState LANTERN = Blocks.LANTERN.defaultBlockState(), PILLAR = Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState();

	private DojoBuilder() {
	}

	public static void build(TempleCanvas c) {
		ground(c);
		walls(c);
		gate(c);
		ring(c);
		hall(c);
		trench(c);
		course(c);
		master(c);
	}

	private static BlockState stair(Block b, Direction up, boolean down) {
		return b.defaultBlockState().setValue(StairBlock.FACING, up).setValue(StairBlock.HALF, down ? Half.TOP : Half.BOTTOM);
	}

	private static void ground(TempleCanvas c) {
		for (int x = -X; x <= X; x++) {
			for (int z = NORTH; z <= SOUTH; z++) {
				if (!c.inClip(c.at(x, 0, z))) {
					continue;
				}
				for (int y = 1; y <= TOP; y++) {
					if (!c.get(x, y, z).isAir()) {
						c.set(x, y, z, Blocks.AIR);
					}
				}
				boolean rim = Math.abs(x) == X || z == NORTH || z == SOUTH;
				double n = c.noise(x, 0, z, 1);
				c.set(x, 0, z, rim ? Blocks.COBBLESTONE : Math.abs(x) <= 1 && z < -8 ? n < 0.7 ? Blocks.STONE_BRICKS : Blocks.MOSSY_STONE_BRICKS
						: n < 0.6 ? Blocks.PACKED_MUD : n < 0.8 ? Blocks.COARSE_DIRT : Blocks.GRAVEL);
				c.set(x, -1, z, rim ? Blocks.COBBLESTONE : Blocks.DIRT);
				c.footing(x, -2, z, rim ? 14 : 5, (rim ? Blocks.COBBLESTONE : Blocks.DIRT).defaultBlockState());
			}
		}
		for (int x = -2; x <= 2; x++) { // the way to the gate, and down to whatever ground there is
			for (int z = NORTH - 1; z >= NORTH - 3; z--) {
				for (int y = 1; y <= 5; y++) {
					c.set(x, y, z, Blocks.AIR);
				}
				c.set(x, 0, z, Math.abs(x) == 2 ? Blocks.COBBLESTONE : Blocks.STONE_BRICKS);
				c.footing(x, -1, z, 14, Blocks.COBBLESTONE.defaultBlockState());
			}
			for (int k = 1; k <= 6; k++) {
				int z = NORTH - 3 - k;
				if (!c.inClip(c.at(x, 1 - k, z)) || !c.get(x, 1 - k, z).canBeReplaced() || !c.get(x, 2 - k, z).canBeReplaced()) {
					continue;
				}
				c.set(x, 1 - k, z, stair(Blocks.STONE_BRICK_STAIRS, Direction.SOUTH, false));
				c.footing(x, -k, z, 10, Blocks.COBBLESTONE.defaultBlockState());
			}
		}
	}

	private static void walls(TempleCanvas c) {
		for (int x = -X; x <= X; x++) {
			for (int z = NORTH; z <= SOUTH; z++) {
				boolean ew = Math.abs(x) == X, ns = z == NORTH || z == SOUTH;
				if (!ew && !ns || z == NORTH && Math.abs(x) <= 2) {
					continue;
				}
				boolean post = ew && ns || ew && Math.floorMod(z - NORTH, 5) == 0 || ns && Math.floorMod(x + X, 6) == 0;
				c.set(x, 1, z, post ? PILLAR : Blocks.COBBLESTONE.defaultBlockState());
				c.set(x, 2, z, post ? PILLAR : Blocks.WHITE_TERRACOTTA.defaultBlockState());
				c.set(x, 3, z, post ? Blocks.DEEPSLATE_TILES : Blocks.DEEPSLATE_TILE_SLAB);
				if (post && (ew ^ ns)) {
					c.set(x, 4, z, Blocks.DEEPSLATE_TILE_SLAB);
				}
			}
		}
	}

	private static void gate(TempleCanvas c) {
		for (int s = -1; s <= 1; s += 2) {
			for (int y = 1; y <= 5; y++) {
				c.set(2 * s, y, NORTH, PILLAR);
			}
			c.set(3 * s, 3, NORTH, Blocks.DEEPSLATE_TILES);
			c.set(3 * s, 5, NORTH, stair(Blocks.DARK_OAK_STAIRS, s < 0 ? Direction.EAST : Direction.WEST, true));
			c.set(s, 4, NORTH, LANTERN.setValue(LanternBlock.HANGING, true));
		}
		for (int x = -4; x <= 4; x++) {
			c.set(x, 6, NORTH, Math.abs(x) == 4 ? Blocks.DEEPSLATE_TILE_SLAB : Blocks.DEEPSLATE_TILES);
			if (Math.abs(x) < 2) {
				c.set(x, 5, NORTH, PILLAR.setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
			}
			if (Math.abs(x) < 4) {
				c.set(x, 6, NORTH - 1, stair(Blocks.DEEPSLATE_TILE_STAIRS, Direction.SOUTH, false));
				c.set(x, 6, NORTH + 1, stair(Blocks.DEEPSLATE_TILE_STAIRS, Direction.NORTH, false));
				c.set(x, 7, NORTH, Blocks.DEEPSLATE_TILE_SLAB);
			}
		}
	}

	private static void ring(TempleCanvas c) {
		for (int x = -7; x <= 7; x++) {
			for (int dz = -7; dz <= 7; dz++) {
				double r = Math.sqrt(x * x + dz * dz);
				int z = RING.getZ() + dz;
				if (r < 6.6 && z > NORTH + 1 && z < 5) {
					c.set(x, 0, z, r > 5.5 ? Blocks.RED_TERRACOTTA : r > 1.6 || r < 0.6 ? Blocks.SMOOTH_SANDSTONE : Blocks.RED_TERRACOTTA);
				}
			}
		}
	}

	private static void hall(TempleCanvas c) {
		int x1 = 7, z0 = 6, z1 = 12;
		for (int x = -x1; x <= x1; x++) {
			for (int z = z0; z <= z1; z++) {
				boolean rim = Math.abs(x) == x1 || z == z0 || z == z1;
				c.set(x, 1, z, rim ? Blocks.DARK_OAK_PLANKS : Math.abs(x) <= 2 && z < 11 ? Blocks.RED_WOOL : Blocks.BAMBOO_PLANKS);
				boolean side = Math.abs(x) == x1 - 1, back = z == z1 - 1, front = z == z0 + 1;
				if (Math.abs(x) >= x1 || z == z0 || z == z1 || !side && !back && !front) {
					continue;
				}
				boolean pillar = side && (front || back) || side && z == 9 || (front || back) && Math.abs(x) == 2;
				for (int y = 2; y <= 5; y++) {
					if (pillar) {
						c.set(x, y, z, PILLAR);
					} else if (front) {
						if (y == 5) {
							c.set(x, y, z, PILLAR.setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
						}
					} else {
						c.set(x, y, z, y == 2 || y == 5 ? Blocks.DARK_OAK_PLANKS.defaultBlockState() : side && y == 4 ? Blocks.DARK_OAK_TRAPDOOR.defaultBlockState()
								.setValue(TrapDoorBlock.FACING, x < 0 ? Direction.EAST : Direction.WEST).setValue(TrapDoorBlock.OPEN, true) : Blocks.WHITE_TERRACOTTA.defaultBlockState());
					}
				}
			}
		}
		for (int x = -2; x <= 2; x++) {
			c.set(x, 1, z0 - 1, stair(Blocks.DARK_OAK_STAIRS, Direction.SOUTH, false));
		}
		// the roof
		int ax = -x1 - 1, bx = x1 + 1, az = z0 - 1, bz = z1 + 1;
		for (int k = 0; k < 4; k++) {
			for (int x = ax + k; x <= bx - k; x++) {
				for (int z = az + k; z <= bz - k; z++) {
					boolean n = z == az + k, s = z == bz - k, w = x == ax + k, e = x == bx - k;
					if (!n && !s && !w && !e) {
						if (k == 0) {
							c.set(x, 6, z, Blocks.DARK_OAK_PLANKS);
						} else if (k == 3) {
							c.set(x, 9, z, Blocks.DEEPSLATE_TILES);
						}
						continue;
					}
					BlockState st = stair(Blocks.DEEPSLATE_TILE_STAIRS, n ? Direction.SOUTH : s ? Direction.NORTH : w ? Direction.EAST : Direction.WEST, false);
					if ((n || s) && (w || e)) {
						st = st.setValue(StairBlock.SHAPE, n == w ? StairsShape.OUTER_LEFT : StairsShape.OUTER_RIGHT);
					}
					c.set(x, 6 + k, z, st);
				}
			}
		}
		for (int x = -4; x <= 4; x++) {
			c.set(x, 10, 9, Blocks.DEEPSLATE_TILE_SLAB);
		}
		for (int sx = -1; sx <= 1; sx += 2) {
			c.set(ax * sx, 7, az, Blocks.DEEPSLATE_TILE_SLAB);
			c.set(ax * sx, 5, az, LANTERN.setValue(LanternBlock.HANGING, true));
			c.set(4 * sx, 5, 9, LANTERN.setValue(LanternBlock.HANGING, true));
			c.set(5 * sx, 2, 10, Blocks.BOOKSHELF);
			c.set(4 * sx, 2, 10, Blocks.DECORATED_POT);
			c.set(3 * sx, 3, 10, Blocks.RED_WOOL);
			c.set(3 * sx, 4, 10, Blocks.RED_WOOL);
		}
		c.set(0, 2, 10, Blocks.CHISELED_SANDSTONE);
		c.set(0, 3, 10, Blocks.RED_CANDLE.defaultBlockState().setValue(net.minecraft.world.level.block.CandleBlock.CANDLES, 3).setValue(net.minecraft.world.level.block.CandleBlock.LIT, true));
		c.container(5, 2, 8, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.WEST), TempleCanvas.table("projecthero:chests/martial_dojo"));
		// a cherry tree by the hall, bamboo in the corners
		for (int y = 1; y <= 4; y++) {
			c.set(-10, y, 8, Blocks.CHERRY_LOG);
		}
		for (int x = -2; x <= 2; x++) {
			for (int z = -2; z <= 2; z++) {
				for (int y = 4; y <= 6; y++) {
					if (x * x + z * z + (y - 4.6) * (y - 4.6) * 1.8 < 5.4 && Math.abs(-10 + x) < X + 1 && c.get(-10 + x, y, 8 + z).isAir()) {
						c.set(-10 + x, y, 8 + z, Blocks.CHERRY_LEAVES.defaultBlockState().setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true));
					}
				}
			}
		}
		c.set(-10, 0, 8, Blocks.GRASS_BLOCK);
		c.set(-9, 1, 7, Blocks.PINK_PETALS);
		c.set(-9, 0, 7, Blocks.GRASS_BLOCK);
	}

	/** The water under the poles. */
	private static void trench(TempleCanvas c) {
		for (int x = 7; x <= 11; x++) {
			for (int z = -8; z <= 7; z++) {
				boolean rim = x == 7 || x == 11 || z == -8 || z == 7;
				c.set(x, -2, z, Blocks.COBBLESTONE);
				c.set(x, -1, z, rim ? Blocks.STONE_BRICKS : Blocks.WATER);
				c.set(x, 0, z, rim ? Blocks.STONE_BRICKS : Blocks.WATER);
			}
		}
	}

	/** The posts, the poles, where to start and where to arrive: also put back before every lesson, whatever somebody did to them. */
	public static void course(TempleCanvas c) {
		for (BlockPos p : POSTS) {
			Direction to = Math.abs(p.getX()) == 10 ? Direction.EAST : p.getZ() < 0 ? Direction.SOUTH : Direction.NORTH;
			c.set(p.getX(), 0, p.getZ(), Blocks.COBBLESTONE);
			c.set(p.getX(), 1, p.getZ(), PILLAR);
			c.set(p.getX(), 2, p.getZ(), TrainingPostBlock.BLOCK.defaultBlockState().setValue(TrainingPostBlock.FACING, to));
			c.set(p.getX(), 3, p.getZ(), Blocks.AIR);
		}
		for (BlockPos p : POLES) {
			for (int y = -1; y < p.getY(); y++) {
				c.set(p.getX(), y, p.getZ(), Blocks.BAMBOO_BLOCK);
			}
			c.set(p.getX(), p.getY(), p.getZ(), Blocks.STRIPPED_BAMBOO_BLOCK);
			for (int y = p.getY() + 1; y < p.getY() + 4; y++) {
				c.set(p.getX(), y, p.getZ(), Blocks.AIR);
			}
		}
		for (int x = 8; x <= 10; x++) {
			for (int z = -10; z <= -9; z++) {
				c.set(x, 0, z, Blocks.RED_TERRACOTTA);
			}
			for (int z = 8; z <= 9; z++) {
				for (int y = 1; y < GOAL.getY(); y++) {
					c.set(x, y, z, x == 9 ? Blocks.DARK_OAK_PLANKS.defaultBlockState() : PILLAR);
				}
				c.set(x, GOAL.getY(), z, Blocks.RED_TERRACOTTA);
			}
		}
		c.set(9, GOAL.getY() + 1, 9, Blocks.CHISELED_SANDSTONE);
		c.set(9, GOAL.getY() + 2, 9, Blocks.BELL);
		c.set(11, 1, 8, stair(Blocks.DARK_OAK_STAIRS, Direction.SOUTH, false));
		c.set(11, 1, 9, Blocks.DARK_OAK_PLANKS);
		c.set(11, 2, 9, Blocks.DARK_OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM));
	}

	private static void master(TempleCanvas c) {
		BlockPos at = c.at(MASTER.getX(), MASTER.getY(), MASTER.getZ());
		if (!c.inClip(at)) {
			return;
		}
		MartialArtist m = Dojo.ARTIST.create(c.level.getLevel());
		if (m == null) {
			return;
		}
		float yaw = c.yaw(Direction.NORTH);
		m.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, yaw, 0);
		m.setYHeadRot(yaw);
		m.setYBodyRot(yaw);
		m.settle(at, yaw, c.at(0, 1, -10));
		m.dojo(c.origin, c.rot);
		c.level.addFreshEntityWithPassengers(m);
	}
}
