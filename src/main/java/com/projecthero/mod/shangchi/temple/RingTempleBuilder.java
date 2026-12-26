package com.projecthero.mod.shangchi.temple;

import com.projecthero.mod.coraltemple.worldgen.TempleCanvas;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.block.state.properties.StairsShape;

/**
 * v0.18.11 Shang-Chi: the Temple of the Ten Rings, drawn block by block on a {@link TempleCanvas} (y = 0 is the floor, the gate looks to
 * local north). A walled court with the sparring circle in its middle, a gate with a double roof, and behind it a hall on a platform
 * with two roofs, where the rings hang above their pedestal.
 */
public final class RingTempleBuilder {
	public static final int X = 16, NORTH = -20, SOUTH = 21, TOP = 22;
	/** Where the master stands, where a beaten challenger wakes, and the rings' pedestal. */
	public static final BlockPos MASTER = new BlockPos(0, 1, -3), GATE = new BlockPos(0, 1, -23), PEDESTAL = new BlockPos(0, 2, 15);
	private static final int CZ = -3;

	private static final BlockState RED = Blocks.STRIPPED_MANGROVE_LOG.defaultBlockState(), DARK = Blocks.DARK_OAK_PLANKS.defaultBlockState(),
			GOLD = Blocks.GOLD_BLOCK.defaultBlockState(), LANTERN = Blocks.LANTERN.defaultBlockState();

	private RingTempleBuilder() {
	}

	public static void build(TempleCanvas c) {
		ground(c);
		walls(c);
		gate(c);
		circle(c);
		hall(c);
		garden(c);
		master(c);
	}

	private static BlockState paving(TempleCanvas c, int x, int y, int z) {
		double n = c.noise(x, y, z, 1);
		return (n < 0.62 ? Blocks.STONE_BRICKS : n < 0.78 ? Blocks.MOSSY_STONE_BRICKS : n < 0.88 ? Blocks.CRACKED_STONE_BRICKS : Blocks.ANDESITE).defaultBlockState();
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
				c.set(x, 0, z, paving(c, x, 0, z));
				c.set(x, -1, z, rim ? Blocks.STONE_BRICKS : Blocks.COBBLESTONE);
				c.footing(x, -2, z, rim ? 18 : 6, (rim ? paving(c, x, -2, z) : Blocks.COBBLESTONE.defaultBlockState()));
			}
		}
		// the way up to the gate: a landing, then steps down to whatever ground there is
		for (int x = -3; x <= 3; x++) {
			for (int z = NORTH - 1; z >= NORTH - 5; z--) {
				for (int y = 1; y <= 7; y++) {
					c.set(x, y, z, Blocks.AIR);
				}
				c.set(x, 0, z, paving(c, x, 0, z));
				c.footing(x, -1, z, 18, Blocks.STONE_BRICKS.defaultBlockState());
			}
			for (int k = 1; k <= 7; k++) {
				int z = NORTH - 5 - k;
				if (!c.inClip(c.at(x, 1 - k, z)) || !c.get(x, 1 - k, z).canBeReplaced() || !c.get(x, 2 - k, z).canBeReplaced()) {
					continue;
				}
				for (int y = 1 - k; y <= 5 - k; y++) {
					c.set(x, y, z, Blocks.AIR);
				}
				c.set(x, 1 - k, z, stair(Blocks.STONE_BRICK_STAIRS, Direction.SOUTH, false));
				c.footing(x, -k, z, 14, Blocks.STONE_BRICKS.defaultBlockState());
			}
		}
	}

	private static BlockState stair(Block b, Direction up, boolean upsideDown) {
		return b.defaultBlockState().setValue(StairBlock.FACING, up).setValue(StairBlock.HALF, upsideDown ? Half.TOP : Half.BOTTOM);
	}

	private static BlockState beam(Direction.Axis axis) {
		return RED.setValue(RotatedPillarBlock.AXIS, axis);
	}

	private static void walls(TempleCanvas c) {
		for (int x = -X; x <= X; x++) {
			for (int z = NORTH; z <= SOUTH; z++) {
				boolean ew = Math.abs(x) == X, ns = z == NORTH || z == SOUTH;
				if (!ew && !ns || z == NORTH && Math.abs(x) <= 4) {
					continue;
				}
				boolean post = ew && ns || ew && Math.floorMod(z - NORTH, 6) == 0 || ns && Math.floorMod(x + X, 6) == 0;
				c.set(x, 1, z, Blocks.STONE_BRICKS);
				for (int y = 2; y <= 3; y++) {
					c.set(x, y, z, post ? RED : Blocks.WHITE_TERRACOTTA.defaultBlockState());
				}
				if (post && ew && ns) {
					c.set(x, 4, z, RED);
					c.set(x, 5, z, Blocks.DEEPSLATE_TILE_SLAB);
					continue;
				}
				c.set(x, 4, z, Blocks.DEEPSLATE_TILES);
				c.set(x, 5, z, Blocks.DEEPSLATE_TILE_SLAB);
				// the little eaves on both sides
				Direction in = ew ? x < 0 ? Direction.EAST : Direction.WEST : z < 0 ? Direction.SOUTH : Direction.NORTH;
				c.set(x + in.getStepX(), 4, z + in.getStepZ(), stair(Blocks.DEEPSLATE_TILE_STAIRS, in.getOpposite(), false));
			}
		}
	}

	/** A hip roof over the rectangle: {@code layers} rings of stairs going in and up, the corners of the lowest turned up. */
	private static void roof(TempleCanvas c, int x0, int z0, int x1, int z1, int y, int layers) {
		for (int k = 0; k < layers && x0 + k <= x1 - k && z0 + k <= z1 - k; k++) {
			int ax = x0 + k, az = z0 + k, bx = x1 - k, bz = z1 - k;
			for (int x = ax; x <= bx; x++) {
				for (int z = az; z <= bz; z++) {
					boolean n = z == az, s = z == bz, w = x == ax, e = x == bx;
					if (!n && !s && !w && !e) {
						if (k == 0) {
							c.set(x, y, z, DARK); // the ceiling
						}
						continue;
					}
					Direction up = n ? Direction.SOUTH : s ? Direction.NORTH : w ? Direction.EAST : Direction.WEST;
					BlockState st = stair(Blocks.DEEPSLATE_TILE_STAIRS, up, false);
					if ((n || s) && (w || e)) {
						st = st.setValue(StairBlock.SHAPE, n == w ? StairsShape.OUTER_LEFT : StairsShape.OUTER_RIGHT);
					}
					c.set(x, y + k, z, st);
				}
			}
		}
		for (int sx = 0; sx < 2; sx++) {
			for (int sz = 0; sz < 2; sz++) {
				int x = sx == 0 ? x0 : x1, z = sz == 0 ? z0 : z1, ox = sx == 0 ? -1 : 1, oz = sz == 0 ? -1 : 1;
				c.set(x, y + 1, z, Blocks.DEEPSLATE_TILE_SLAB); // turned up
				c.set(x + ox, y, z + oz, Blocks.DEEPSLATE_TILE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
				c.set(x, y - 1, z, LANTERN.setValue(LanternBlock.HANGING, true));
			}
		}
	}

	private static void ridge(TempleCanvas c, int x0, int x1, int y, int z) {
		for (int x = x0; x <= x1; x++) {
			c.set(x, y, z, Blocks.DEEPSLATE_TILES);
			c.set(x, y + 1, z, x == x0 || x == x1 ? Blocks.CUT_COPPER_SLAB : Blocks.DEEPSLATE_TILE_SLAB);
		}
		c.set(x0 - 1, y + 1, z, stair(Blocks.DEEPSLATE_TILE_STAIRS, Direction.WEST, false));
		c.set(x1 + 1, y + 1, z, stair(Blocks.DEEPSLATE_TILE_STAIRS, Direction.EAST, false));
	}

	private static void gate(TempleCanvas c) {
		int z = NORTH;
		for (int x : new int[] { -5, -2, 2, 5 }) {
			boolean inner = Math.abs(x) == 2;
			c.set(x, 1, z, Blocks.CHISELED_STONE_BRICKS);
			for (int y = 2; y <= (inner ? 7 : 5); y++) {
				c.set(x, y, z, RED);
			}
		}
		for (int x = -4; x <= 4; x++) {
			if (Math.abs(x) > 2) {
				c.set(x, 5, z, beam(Direction.Axis.X));
				c.set(x, 4, z, stair(Blocks.MANGROVE_STAIRS, x < 0 ? Direction.WEST : Direction.EAST, true));
			} else if (Math.abs(x) < 2) {
				c.set(x, 6, z, x == 0 ? GOLD : Blocks.RED_TERRACOTTA.defaultBlockState()); // the name board
				c.set(x, 7, z, beam(Direction.Axis.X));
			}
		}
		roof(c, -7, z - 1, -3, z + 1, 6, 1);
		roof(c, 3, z - 1, 7, z + 1, 6, 1);
		for (int s = -1; s <= 1; s += 2) {
			for (int x = 3; x <= 7; x++) {
				c.set(x * s, 7, z, Blocks.DEEPSLATE_TILE_SLAB);
			}
		}
		roof(c, -4, z - 1, 4, z + 1, 8, 1);
		ridge(c, -4, 4, 9, z);
		c.set(-1, 5, z, LANTERN.setValue(LanternBlock.HANGING, true));
		c.set(1, 5, z, LANTERN.setValue(LanternBlock.HANGING, true));
		// two guardian lions, more or less
		for (int s = -1; s <= 1; s += 2) {
			c.set(4 * s, 1, z - 2, Blocks.POLISHED_ANDESITE);
			c.set(4 * s, 0, z - 2, Blocks.STONE_BRICKS);
			c.footing(4 * s, -1, z - 2, 18, Blocks.STONE_BRICKS.defaultBlockState());
			c.set(4 * s, 2, z - 2, stair(Blocks.POLISHED_ANDESITE_STAIRS, Direction.SOUTH, false));
			c.set(4 * s, 3, z - 2, Blocks.CHISELED_STONE_BRICKS);
		}
	}

	/** The sparring circle: yin and yang in white and black stone, ten gold studs round it for the ten rings. */
	private static void circle(TempleCanvas c) {
		for (int x = -10; x <= 10; x++) {
			for (int dz = -10; dz <= 10; dz++) {
				double r = Math.sqrt(x * x + dz * dz);
				if (r > 10.3) {
					continue;
				}
				BlockState b;
				if (r > 9.4) {
					b = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
				} else if (r > 7.4) {
					b = Blocks.POLISHED_ANDESITE.defaultBlockState();
				} else if (r > 6.5) {
					b = Blocks.RED_NETHER_BRICKS.defaultBlockState();
				} else {
					double up = Math.hypot(x, dz + 3.2), down = Math.hypot(x, dz - 3.2);
					boolean dark = up < 1.1 || down >= 1.1 && (down < 3.3 || up >= 3.3 && x > 0);
					b = (dark ? Blocks.POLISHED_BLACKSTONE : Blocks.SMOOTH_QUARTZ).defaultBlockState();
				}
				c.set(x, 0, CZ + dz, b);
			}
		}
		for (int i = 0; i < 10; i++) {
			double a = Math.PI * 2 * i / 10;
			c.set((int) Math.round(Math.sin(a) * 8.4), 0, CZ + (int) Math.round(Math.cos(a) * 8.4), GOLD);
		}
	}

	private static void hall(TempleCanvas c) {
		int x1 = 10, z0 = 10, z1 = 19;
		// the platform and its steps
		for (int x = -x1; x <= x1; x++) {
			for (int z = z0; z <= z1; z++) {
				boolean rim = Math.abs(x) == x1 || z == z0 || z == z1;
				c.set(x, 1, z, rim ? Blocks.POLISHED_ANDESITE : Math.abs(x) <= 1 ? Blocks.RED_TERRACOTTA : Blocks.DARK_OAK_PLANKS);
			}
		}
		for (int x = -3; x <= 3; x++) {
			c.set(x, 1, z0 - 1, stair(Blocks.POLISHED_ANDESITE_STAIRS, Direction.SOUTH, false));
		}
		for (int s = -1; s <= 1; s += 2) {
			c.set(4 * s, 1, z0 - 1, Blocks.CHISELED_STONE_BRICKS);
			c.set(4 * s, 2, z0 - 1, Blocks.STONE_BRICK_WALL);
			c.set(4 * s, 3, z0 - 1, LANTERN);
		}
		// pillars, walls behind and at the sides, open in front
		for (int x = -9; x <= 9; x++) {
			for (int z = z0 + 1; z <= z1 - 1; z++) {
				boolean side = Math.abs(x) == 9, back = z == z1 - 1, front = z == z0 + 1;
				if (!side && !back && !front) {
					continue;
				}
				boolean pillar = side && (front || back) || side && z == 15 || (front || back) && Math.abs(x) % 3 == 0 && x != 0;
				for (int y = 2; y <= 6; y++) {
					if (pillar) {
						c.set(x, y, z, RED);
					} else if (!front) {
						boolean window = y == 4 || y == 3;
						c.set(x, y, z, y == 2 || y == 6 ? DARK : window && !back ? Blocks.MANGROVE_TRAPDOOR.defaultBlockState()
								.setValue(TrapDoorBlock.FACING, x < 0 ? Direction.EAST : Direction.WEST).setValue(TrapDoorBlock.OPEN, true) : Blocks.WHITE_TERRACOTTA.defaultBlockState());
					} else if (y == 6) {
						c.set(x, y, z, beam(Direction.Axis.X));
					} else if (y == 5 && Math.abs(x) % 3 != 0) {
						c.set(x, y, z, stair(Blocks.MANGROVE_STAIRS, Math.floorMod(x, 3) == 1 ? Direction.WEST : Direction.EAST, true));
					}
				}
			}
		}
		roof(c, -11, z0 - 1, 11, z1 + 1, 7, 3);
		// the upper storey
		for (int x = -7; x <= 7; x++) {
			for (int z = z0 + 3; z <= z1 - 3; z++) {
				boolean side = Math.abs(x) == 7, fb = z == z0 + 3 || z == z1 - 3;
				for (int y = 9; y <= 11; y++) {
					if (side || fb) {
						boolean pillar = side && fb || fb && Math.abs(x) % 3 == 1;
						c.set(x, y, z, pillar ? RED : y == 10 ? Blocks.MANGROVE_TRAPDOOR.defaultBlockState()
								.setValue(TrapDoorBlock.FACING, side ? x < 0 ? Direction.WEST : Direction.EAST : z == z0 + 3 ? Direction.NORTH : Direction.SOUTH)
								.setValue(TrapDoorBlock.OPEN, true) : y == 9 ? DARK : Blocks.WHITE_TERRACOTTA.defaultBlockState());
					} else {
						c.set(x, y, z, y == 9 ? DARK : Blocks.AIR.defaultBlockState());
					}
				}
			}
		}
		roof(c, -9, z0 + 1, 9, z1 - 1, 12, 4);
		ridge(c, -6, 6, 16, 14);
		ridge(c, -6, 6, 16, 15);
		for (int x = -6; x <= 6; x += 4) {
			c.set(x, 6, 14, LANTERN.setValue(LanternBlock.HANGING, true));
		}
		// inside: the pedestal, a dais round it, scrolls on the back wall
		int px = PEDESTAL.getX(), pz = PEDESTAL.getZ();
		for (int x = -2; x <= 2; x++) {
			for (int z = pz - 2; z <= pz + 2; z++) {
				if (Math.abs(x) + Math.abs(z - pz) < 4) {
					c.set(x, 1, z, x == 0 && z == pz ? GOLD : Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState());
				}
			}
		}
		c.set(px, 2, pz, Blocks.CHISELED_POLISHED_BLACKSTONE);
		for (int x : new int[] { -7, -5, 5, 7 }) {
			c.set(x, 4, z1 - 1, Blocks.RED_WOOL);
			c.set(x, 5, z1 - 1, Blocks.RED_WOOL);
			c.set(x, 3, z1 - 1, Blocks.YELLOW_TERRACOTTA);
		}
		for (int s = -1; s <= 1; s += 2) {
			c.set(8 * s, 2, 17, Blocks.BOOKSHELF);
			c.set(8 * s, 3, 17, Blocks.BOOKSHELF);
			c.set(8 * s, 2, 16, Blocks.DECORATED_POT);
			c.set(3 * s, 2, 17, Blocks.RED_CANDLE.defaultBlockState().setValue(net.minecraft.world.level.block.CandleBlock.LIT, true)
					.setValue(net.minecraft.world.level.block.CandleBlock.CANDLES, 3));
			c.container(8 * s, 2, 13, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, s < 0 ? Direction.EAST : Direction.WEST),
					TempleCanvas.table("projecthero:chests/ten_rings_temple"));
		}
	}

	private static void garden(TempleCanvas c) {
		for (int sx = -1; sx <= 1; sx += 2) {
			// stone lanterns on the four sides of the circle's square
			for (int z : new int[] { -14, 7 }) {
				c.set(11 * sx, 1, z, Blocks.CHISELED_STONE_BRICKS);
				c.set(11 * sx, 2, z, Blocks.STONE_BRICK_WALL);
				c.set(11 * sx, 3, z, LANTERN);
			}
			// beds along the walls: bamboo, azalea, moss
			for (int z = NORTH + 2; z <= 7; z++) {
				if (Math.abs(z + 6) <= 2) {
					continue;
				}
				c.set(14 * sx, 0, z, Blocks.MOSS_BLOCK);
				c.set(15 * sx, 0, z, Blocks.PODZOL);
				if (c.noise(sx, 0, z, 5) < 0.55) {
					int h = 5 + (int) (c.noise(sx, 1, z, 6) * 6);
					for (int y = 1; y <= h; y++) {
						if (y == 4) {
							c.set(15 * sx, y, z, Blocks.AIR); // (the wall's eave)
						}
						var leaves = y >= h - 1 ? net.minecraft.world.level.block.state.properties.BambooLeaves.LARGE
								: y == h - 2 ? net.minecraft.world.level.block.state.properties.BambooLeaves.SMALL : net.minecraft.world.level.block.state.properties.BambooLeaves.NONE;
						c.set(15 * sx, y, z, Blocks.BAMBOO.defaultBlockState().setValue(net.minecraft.world.level.block.BambooStalkBlock.AGE, 1)
								.setValue(net.minecraft.world.level.block.BambooStalkBlock.LEAVES, leaves).setValue(net.minecraft.world.level.block.BambooStalkBlock.STAGE, 1));
					}
				}
				double n = c.noise(sx, 0, z, 7);
				c.set(14 * sx, 1, z, n < 0.2 ? Blocks.FLOWERING_AZALEA : n < 0.4 ? Blocks.AZALEA : n < 0.75 ? Blocks.MOSS_CARPET : Blocks.AIR);
			}
			// wooden dummies to train on
			for (int z : new int[] { -8, -5 }) {
				c.set(13 * sx, 1, z, Blocks.DARK_OAK_FENCE);
				c.set(13 * sx, 2, z, Blocks.STRIPPED_DARK_OAK_LOG);
				c.set(13 * sx, 3, z, Blocks.STRIPPED_DARK_OAK_LOG);
				c.set(12 * sx, 2, z, Blocks.LEVER.defaultBlockState().setValue(net.minecraft.world.level.block.LeverBlock.FACE,
						net.minecraft.world.level.block.state.properties.AttachFace.WALL).setValue(net.minecraft.world.level.block.LeverBlock.FACING, sx < 0 ? Direction.EAST : Direction.WEST));
			}
			// a cherry tree in each corner by the hall
			int tx = 13 * sx, tz = 14;
			c.set(tx, 0, tz, Blocks.GRASS_BLOCK);
			for (int y = 1; y <= 5; y++) {
				c.set(tx, y, tz, Blocks.CHERRY_LOG);
			}
			for (int x = -2; x <= 2; x++) {
				for (int z = -2; z <= 2; z++) {
					for (int y = 5; y <= 7; y++) {
						double r = x * x + z * z + (y - 5.6) * (y - 5.6) * 1.8;
						if (r < 5.6 && !(x == 0 && z == 0 && y == 5) && c.get(tx + x, y, tz + z).isAir()) {
							c.set(tx + x, y, tz + z, Blocks.CHERRY_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
						}
					}
				}
			}
			c.set(12 * sx, 1, 12, Blocks.PINK_PETALS);
		}
	}

	private static void master(TempleCanvas c) {
		BlockPos at = c.at(MASTER.getX(), MASTER.getY(), MASTER.getZ());
		if (!c.inClip(at)) {
			return;
		}
		TempleMaster m = RingTempleWorldgen.MASTER.create(c.level.getLevel());
		if (m == null) {
			return;
		}
		float yaw = c.yaw(Direction.NORTH);
		m.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, yaw, 0);
		m.setYHeadRot(yaw);
		m.setYBodyRot(yaw);
		m.settle(at, yaw, c.at(GATE.getX(), GATE.getY(), GATE.getZ()), c.at(PEDESTAL.getX(), PEDESTAL.getY(), PEDESTAL.getZ()));
		c.level.addFreshEntityWithPassengers(m);
	}
}
