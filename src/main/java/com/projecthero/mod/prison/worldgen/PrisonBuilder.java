package com.projecthero.mod.prison.worldgen;

import java.util.List;

import com.projecthero.mod.prison.PrisonBlocks;
import com.projecthero.mod.prison.PrisonEntities;
import com.projecthero.mod.prison.block.SecurityGateBlock.Lock;
import com.projecthero.mod.prison.mob.PrisonMob.Kind;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.WallBannerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * v0.18.7: draws the <b>Supervillain Prison</b> (Ironhold Maximum Security, after the breakout) on a {@link PrisonCanvas}.
 * Local layout (gate to local north, {@code y = -1} the ground floor):
 * <pre>
 *   z -30 .. 30, x -30 .. 30: the outer wall (2 thick, 10 high, walk on top) with four watchtowers at the corners,
 *       the main gate blown open (north middle) and a breach in the east wall
 *   north-west: the yard (court, weights, tables)      north-east: the mess hall (the Guard Captain)
 *   x -1 .. 3: the street                              east middle: the Security Wing (Security gate; checkpoint,
 *   west: Cell Block A (3 tiers, Ironjaw;                 armoury + the Warden, electrified corridor,
 *         collapsed catwalks; breaker #1 top tier)        generator hall: Livewire + breaker #2)
 *   south of the street: the Containment bunker        south-east: the Warden's Office (Warden gate; Mesmera
 *         (relay + gate, then a 25-block shaft)           upstairs + breaker #3)
 *   underground (floor -26): the pod corridor, Subject Zero's chamber, the evidence vault (opens when he falls)
 *   secret: a poster in the first west cell hides a tunnel under the wall to the cliff (stash chest)
 * </pre>
 * Everything is deterministic from the canvas seed, so every chunk draws the same prison and keeps its own share.
 */
public final class PrisonBuilder {
	public static final int MIN_X = -46;
	public static final int MAX_X = 46;
	public static final int MIN_Y = -52;
	public static final int MAX_Y = 26;
	public static final int MIN_Z = -46;
	public static final int MAX_Z = 46;
	/** The walking level is this many blocks above sea level when the prison raises its own island. */
	public static final int ISLAND_ABOVE_SEA = 3;

	// ---- the puzzle / boss positions (local), shared with the tests and the guide
	public static final BlockPos BREAKER_CELLS = new BlockPos(-27, 11, 22);
	public static final BlockPos BREAKER_SECURITY = new BlockPos(27, 1, 2);
	public static final BlockPos BREAKER_WARDEN = new BlockPos(27, 7, 20);
	public static final List<BlockPos> BREAKERS = List.of(BREAKER_CELLS, BREAKER_SECURITY, BREAKER_WARDEN);
	public static final BlockPos RELAY = new BlockPos(-1, 1, 19);
	public static final BlockPos CONTAINMENT_GATE = new BlockPos(1, 1, 19);
	public static final BlockPos SECURITY_GATE = new BlockPos(4, 1, -5);
	public static final BlockPos WARDEN_GATE = new BlockPos(4, 1, 14);
	public static final BlockPos VAULT_GATE = new BlockPos(1, -24, -14);
	public static final BlockPos VAULT = new BlockPos(1, -25, -19);
	public static final BlockPos IRONJAW = new BlockPos(-15, 0, 6);
	public static final BlockPos LIVEWIRE = new BlockPos(19, 0, 2);
	public static final BlockPos MESMERA = new BlockPos(14, 6, 20);
	public static final BlockPos SUBJECT_ZERO = new BlockPos(1, -25, -3);
	public static final BlockPos STASH = new BlockPos(-35, -9, -3);
	public static final BlockPos POSTER = new BlockPos(-26, 1, -3);
	/** Containment level floor (the layer you stand on). */
	public static final int DEEP = -26;

	private PrisonBuilder() {
	}

	public static void build(PrisonCanvas c) {
		terrain(c);
		outerWall(c);
		towers(c);
		yard(c);
		messHall(c);
		securityWing(c);
		wardenOffice(c);
		cellBlock(c);
		containment(c);
		tunnel(c);
		mobs(c);
	}

	// ---------------------------------------------------------------- palettes

	private static BlockState s(Block b) {
		return b.defaultBlockState();
	}

	private static PrisonCanvas.Pick wall(PrisonCanvas c) {
		return (x, y, z) -> {
			double n = c.noise(x, y, z, 11);
			return n < 0.62 ? s(Blocks.STONE_BRICKS) : n < 0.82 ? s(Blocks.CRACKED_STONE_BRICKS) : n < 0.94 ? s(Blocks.POLISHED_ANDESITE)
					: s(Blocks.ANDESITE);
		};
	}

	private static PrisonCanvas.Pick concrete(PrisonCanvas c) {
		return (x, y, z) -> c.noise(x, y, z, 12) < 0.94 ? s(Blocks.LIGHT_GRAY_CONCRETE) : s(Blocks.GRAY_CONCRETE);
	}

	private static PrisonCanvas.Pick dark(PrisonCanvas c) {
		return (x, y, z) -> c.noise(x, y, z, 13) < 0.92 ? s(Blocks.GRAY_CONCRETE) : s(Blocks.CYAN_TERRACOTTA);
	}

	private static PrisonCanvas.Pick ground(PrisonCanvas c) {
		return (x, y, z) -> {
			double n = c.noise(x, z, 14);
			return n < 0.45 ? s(Blocks.GRAVEL) : n < 0.75 ? s(Blocks.COARSE_DIRT) : n < 0.9 ? s(Blocks.ANDESITE) : s(Blocks.COBBLESTONE);
		};
	}

	private static PrisonCanvas.Pick rock(PrisonCanvas c) {
		return (x, y, z) -> {
			double n = c.noise(x, y, z, 15);
			return n < 0.6 ? s(Blocks.STONE) : n < 0.8 ? s(Blocks.ANDESITE) : n < 0.92 ? s(Blocks.TUFF) : s(Blocks.DEEPSLATE);
		};
	}

	private static PrisonCanvas.Pick hazard() {
		return (x, y, z) -> Math.floorMod(x + y + z, 2) == 0 ? s(Blocks.YELLOW_CONCRETE) : s(Blocks.BLACK_CONCRETE);
	}

	private static PrisonCanvas.Pick one(Block b) {
		BlockState st = b.defaultBlockState();
		return (x, y, z) -> st;
	}

	private static BlockState stair(Block b, Direction facing, boolean top) {
		return b.defaultBlockState().setValue(StairBlock.FACING, facing).setValue(StairBlock.HALF, top ? Half.TOP : Half.BOTTOM);
	}

	private static BlockState slab(Block b, boolean top) {
		return b.defaultBlockState().setValue(SlabBlock.TYPE, top ? SlabType.TOP : SlabType.BOTTOM);
	}

	/** Iron bars / panes along local x (connected east-west). */
	private static void barsX(PrisonCanvas c, Block bars, int x0, int x1, int y0, int y1, int z) {
		BlockState b = bars.defaultBlockState().setValue(CrossCollisionBlock.EAST, true).setValue(CrossCollisionBlock.WEST, true);
		c.fill(x0, y0, z, x1, y1, z, b);
	}

	/** Iron bars / panes along local z (connected north-south). */
	private static void barsZ(PrisonCanvas c, Block bars, int z0, int z1, int y0, int y1, int x) {
		BlockState b = bars.defaultBlockState().setValue(CrossCollisionBlock.NORTH, true).setValue(CrossCollisionBlock.SOUTH, true);
		c.fill(x, y0, z0, x, y1, z1, b);
	}

	private static void ladder(PrisonCanvas c, int x, int y0, int y1, int z, Direction facing) {
		c.fill(x, y0, z, x, y1, z, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, facing));
	}

	private static void hangingLantern(PrisonCanvas c, int x, int y, int z, int chain) {
		c.fill(x, y + 1, z, x, y + chain, z, Blocks.CHAIN);
		c.set(x, y, z, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
	}

	private static BlockState barrel(Direction facing) {
		return Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, facing);
	}

	private static BlockState chest(Direction facing) {
		return Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, facing);
	}

	private static final String MESS = "chests/prison_mess";
	private static final String ARMOURY = "chests/prison_armoury";
	private static final String CONTRABAND = "chests/prison_contraband";
	private static final String WARDEN = "chests/prison_warden";
	private static final String STASH_TABLE = "chests/prison_stash";
	private static final String EVIDENCE = "chests/prison_evidence";

	// ---------------------------------------------------------------- terrain: island / cliff terrace

	/** The island (in the sea) or terrace (on land): rock footing to the floor, a rocky shore sloping away, air above. */
	private static void terrain(PrisonCanvas c) {
		PrisonCanvas.Pick rock = rock(c);
		PrisonCanvas.Pick ground = ground(c);
		for (int x = MIN_X; x <= MAX_X; x++) {
			for (int z = MIN_Z; z <= MAX_Z; z++) {
				double metric = Math.max(Math.abs(x), Math.abs(z)) * 0.7 + Math.sqrt(x * x + z * z) * 0.3;
				double radius = 37 + c.noise(x / 4, z / 4, 16) * 3;
				if (metric > radius + 8) {
					continue;
				}
				int top = metric <= radius ? -1 : -1 - (int) Math.round((metric - radius) * 1.3);
				boolean inside = Math.abs(x) <= 30 && Math.abs(z) <= 30;
				BlockState surface = inside ? ground.at(x, top, z) : shore(c, x, z);
				c.set(x, top, z, surface);
				c.footing(x, top - 1, z, 50, rock);
				for (int y = top + 1; y <= MAX_Y - 2; y++) {
					if (c.inClip(x, y, z) && !c.get(x, y, z).isAir() && c.level.getFluidState(c.at(x, y, z)).isEmpty()) {
						c.set(x, y, z, Blocks.AIR.defaultBlockState());
					}
				}
			}
		}
	}

	private static BlockState shore(PrisonCanvas c, int x, int z) {
		double n = c.noise(x, z, 17);
		return n < 0.35 ? s(Blocks.STONE) : n < 0.55 ? s(Blocks.GRAVEL) : n < 0.75 ? s(Blocks.ANDESITE) : n < 0.9 ? s(Blocks.COARSE_DIRT)
				: s(Blocks.MOSSY_COBBLESTONE);
	}

	// ---------------------------------------------------------------- the outer wall

	private static void outerWall(PrisonCanvas c) {
		PrisonCanvas.Pick wall = wall(c);
		for (int x = -30; x <= 30; x++) {
			for (int z = -30; z <= 30; z++) {
				boolean ring = Math.abs(x) >= 29 || Math.abs(z) >= 29;
				if (!ring) {
					continue;
				}
				c.fill(x, -1, z, x, 9, z, wall);
				boolean outer = Math.abs(x) == 30 || Math.abs(z) == 30;
				if (outer && Math.floorMod(x + z, 2) == 0) {
					c.set(x, 10, z, wall.at(x, 10, z)); // crenellations
				}
				if (!outer && Math.floorMod(x + z, 6) == 0) {
					c.set(x, 10, z, Blocks.CHAIN); // the old razor-wire posts
				}
			}
		}
		// the main gate, blown open: a ragged hole with bent bars hanging, rubble spilling both ways
		c.air(-4, 0, -30, 4, 6, -29);
		for (int x = -4; x <= 4; x++) {
			if (c.noise(x, -30, 18) < 0.5) {
				c.set(x, 6, -30, Blocks.AIR.defaultBlockState());
				c.set(x, 7, -30, c.noise(x, 7, 19) < 0.5 ? Blocks.AIR.defaultBlockState() : s(Blocks.CRACKED_STONE_BRICKS));
			}
		}
		barsX(c, Blocks.IRON_BARS, -4, -3, 5, 6, -29);
		barsX(c, Blocks.IRON_BARS, 3, 4, 4, 6, -29);
		c.set(2, 6, -29, Blocks.IRON_BARS.defaultBlockState().setValue(CrossCollisionBlock.WEST, true));
		rubble(c, -6, 6, -36, -31, 18);
		rubble(c, -5, 5, -28, -25, 19);
		// gate pillars with floodlights
		for (int sx : new int[] { -6, 6 }) {
			c.fill(sx, 0, -31, sx, 11, -31, Blocks.POLISHED_ANDESITE);
			c.set(sx, 12, -31, Blocks.SEA_LANTERN);
			c.set(sx, 0, -32, hazard().at(sx, 0, -32));
		}
		// the breach in the east wall (it cracked the kitchen behind it too)
		for (int z = -21; z <= -15; z++) {
			int h = 5 - Math.abs(z + 18) + (int) (c.noise(29, z, 20) * 2);
			c.air(27, 0, z, 30, Math.max(1, h), z);
		}
		rubble(c, 31, 36, -22, -14, 21);
		rubble(c, 23, 26, -21, -15, 22);
		// the yard's south-west and the cell block need the alley behind the block closed (the tunnel runs in it)
		c.fill(-28, 0, -5, -28, 9, 27, wall);
	}

	/** Scattered rubble heaps on the ground layer y 0..1 inside the local x / z range. */
	private static void rubble(PrisonCanvas c, int x0, int x1, int z0, int z1, int salt) {
		for (int x = x0; x <= x1; x++) {
			for (int z = z0; z <= z1; z++) {
				double n = c.noise(x, z, salt);
				if (n < 0.22) {
					c.set(x, 0, z, n < 0.08 ? s(Blocks.COBBLESTONE) : n < 0.15 ? s(Blocks.CRACKED_STONE_BRICKS) : s(Blocks.GRAVEL));
					if (n < 0.05) {
						c.set(x, 1, z, slab(Blocks.STONE_BRICK_SLAB, false));
					}
				} else if (n < 0.3) {
					c.set(x, 0, z, slab(Blocks.COBBLESTONE_SLAB, false));
				}
			}
		}
	}

	// ---------------------------------------------------------------- watchtowers

	private static void towers(PrisonCanvas c) {
		PrisonCanvas.Pick wall = wall(c);
		int[][] corners = { { -1, -1 }, { 1, -1 }, { -1, 1 }, { 1, 1 } };
		for (int[] k : corners) {
			int cx = k[0] * 30;
			int cz = k[1] * 30;
			boolean broken = k[0] == 1 && k[1] == -1; // the north-east tower took a hit in the breakout
			c.room(cx - 2, -1, cz - 2, cx + 2, 15, cz + 2, wall);
			// ground door facing the yard, wall-walk doors
			int dx = -k[0];
			int dz = -k[1];
			c.air(cx + dx * 2, 0, cz + dz, cx + dx * 2, 1, cz + dz); // inner corner, out to the yard
			c.air(cx, 10, cz + dz * 2, cx, 11, cz + dz * 2);
			c.air(cx + dx * 2, 10, cz, cx + dx * 2, 11, cz);
			// ladder up the back wall to the cabin
			Direction face = k[1] > 0 ? Direction.NORTH : Direction.SOUTH;
			ladder(c, cx, 0, 15, cz + k[1], face);
			c.set(cx, 15, cz + k[1], Blocks.AIR.defaultBlockState());
			ladder(c, cx, 15, 15, cz + k[1], face);
			// the cabin: a floor at 15 with a hatch, glass all round, a slab roof and the searchlight
			c.fill(cx - 2, 16, cz - 2, cx + 2, 18, cz + 2, wall);
			c.air(cx - 1, 16, cz - 1, cx + 1, 18, cz + 1);
			barsX(c, Blocks.GLASS_PANE, cx - 1, cx + 1, 17, 17, cz - 2);
			barsX(c, Blocks.GLASS_PANE, cx - 1, cx + 1, 17, 17, cz + 2);
			barsZ(c, Blocks.GLASS_PANE, cz - 1, cz + 1, 17, 17, cx - 2);
			barsZ(c, Blocks.GLASS_PANE, cz - 1, cz + 1, 17, 17, cx + 2);
			c.fill(cx - 3, 19, cz - 3, cx + 3, 19, cz + 3, slab(Blocks.SMOOTH_STONE_SLAB, false));
			c.set(cx, 19, cz, Blocks.SEA_LANTERN);
			c.set(cx, 20, cz, Blocks.LIGHTNING_ROD);
			c.set(cx + k[0], 16, cz, Blocks.LANTERN);
			if (broken) {
				for (int x = cx - 3; x <= cx + 3; x++) {
					for (int z = cz - 3; z <= cz + 3; z++) {
						if (c.noise(x, z, 23) < 0.55) {
							c.set(x, 19, z, Blocks.AIR.defaultBlockState());
							if (c.noise(x, z, 24) < 0.35) {
								c.set(x, 18, z, Blocks.AIR.defaultBlockState());
							}
						}
					}
				}
				rubble(c, cx - 5, cx - 3, cz + 3, cz + 6, 25);
			}
		}
	}

	// ---------------------------------------------------------------- the yard (north-west) and the street

	private static void yard(PrisonCanvas c) {
		PrisonCanvas.Pick ground = ground(c);
		c.fill(-28, -1, -28, 28, -1, 28, ground);
		// the street: a paved lane from the gate south to the containment bunker, and a cross-lane to the cell block
		c.fill(-1, -1, -28, 3, -1, 18, (x, y, z) -> c.noise(x, z, 26) < 0.8 ? s(Blocks.POLISHED_ANDESITE) : s(Blocks.ANDESITE));
		c.fill(-4, -1, -28, 4, -1, -26, one(Blocks.POLISHED_ANDESITE));
		// the basketball court: concrete with painted lines and two hoops
		c.fill(-24, -1, -26, -8, -1, -14, one(Blocks.GRAY_CONCRETE));
		for (int x = -24; x <= -8; x++) {
			c.set(x, -1, -26, Blocks.WHITE_CONCRETE);
			c.set(x, -1, -14, Blocks.WHITE_CONCRETE);
		}
		for (int z = -26; z <= -14; z++) {
			c.set(-24, -1, z, Blocks.WHITE_CONCRETE);
			c.set(-8, -1, z, Blocks.WHITE_CONCRETE);
			c.set(-16, -1, z, Blocks.WHITE_CONCRETE);
		}
		for (int hx : new int[] { -25, -7 }) {
			c.fill(hx, 0, -20, hx, 3, -20, Blocks.POLISHED_ANDESITE);
			c.set(hx, 4, -20, Blocks.WHITE_CONCRETE);
			c.set(hx + (hx < 0 ? 1 : -1), 3, -20, Blocks.CHAIN);
		}
		// weights corner
		c.fill(-5, 0, -26, -3, 0, -26, slab(Blocks.SMOOTH_STONE_SLAB, false));
		c.set(-4, 0, -24, Blocks.ANVIL);
		c.set(-3, 0, -23, Blocks.IRON_BLOCK);
		c.set(-5, 0, -23, Blocks.IRON_BLOCK);
		c.fill(-5, 1, -23, -3, 1, -23, Blocks.CHAIN.defaultBlockState().setValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS,
				Direction.Axis.X));
		// picnic tables (fence legs, pressure-plate tops, stair benches), some knocked over
		for (int tx = -24; tx <= -12; tx += 6) {
			for (int i = 0; i < 3; i++) {
				int x = tx + i;
				if (c.noise(x, -10, 27) < 0.75) {
					c.set(x, 0, -10, Blocks.SPRUCE_FENCE);
					c.set(x, 1, -10, Blocks.SPRUCE_PRESSURE_PLATE);
				}
				c.set(x, 0, -11, stair(Blocks.SPRUCE_STAIRS, Direction.NORTH, false));
				if (c.noise(x, -9, 28) < 0.7) {
					c.set(x, 0, -9, stair(Blocks.SPRUCE_STAIRS, Direction.SOUTH, false));
				}
			}
		}
		// the inner fence between the yard and the cell block (bars + chain), gap at the block's door
		for (int x = -27; x <= -2; x++) {
			if (x >= -18 && x <= -12) {
				continue;
			}
			if (c.noise(x, -7, 29) < 0.85) {
				barsX(c, Blocks.IRON_BARS, x, x, 0, 2, -7);
				c.set(x, 3, -7, Blocks.CHAIN.defaultBlockState().setValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS, Direction.Axis.X));
			}
		}
		// yard lamp posts
		for (int[] p : new int[][] { { -20, -12 }, { -6, -12 }, { -2, -20 }, { 2, 0 }, { 2, 12 } }) {
			c.fill(p[0], 0, p[1], p[0], 3, p[1], Blocks.POLISHED_ANDESITE);
			c.set(p[0], 4, p[1], Blocks.LANTERN);
		}
		rubble(c, -27, -20, -28, -27, 30);
	}

	// ---------------------------------------------------------------- the mess hall (north-east)

	private static void messHall(PrisonCanvas c) {
		PrisonCanvas.Pick conc = concrete(c);
		c.room(4, -1, -27, 27, 6, -14, conc);
		c.fill(5, -1, -26, 26, -1, -15, (x, y, z) -> Math.floorMod(x + z, 2) == 0 ? s(Blocks.WHITE_CONCRETE) : s(Blocks.LIGHT_GRAY_CONCRETE));
		// windows
		for (int x = 7; x <= 24; x += 4) {
			barsX(c, Blocks.IRON_BARS, x, x + 1, 2, 3, -27);
			barsX(c, Blocks.IRON_BARS, x, x + 1, 2, 3, -14);
		}
		// the door to the street (broken in) and the breach hole (outerWall cut x 27..30)
		c.air(4, 0, -22, 4, 2, -20);
		// tables + benches, a few overturned
		for (int tz : new int[] { -24, -20, -16 }) {
			for (int x = 7; x <= 20; x++) {
				double n = c.noise(x, tz, 31);
				if (n < 0.82) {
					c.set(x, 0, tz, slab(Blocks.SPRUCE_SLAB, true));
				} else if (n < 0.9) {
					c.set(x, 0, tz, slab(Blocks.SPRUCE_SLAB, false));
				}
				if (c.noise(x, tz - 1, 32) < 0.8) {
					c.set(x, 0, tz - 1, stair(Blocks.SPRUCE_STAIRS, Direction.NORTH, false));
				}
				if (tz + 1 <= -15 && c.noise(x, tz + 1, 33) < 0.8) {
					c.set(x, 0, tz + 1, stair(Blocks.SPRUCE_STAIRS, Direction.SOUTH, false));
				}
			}
		}
		// the serving line and kitchen
		for (int z = -26; z <= -15; z++) {
			if (z == -21 || z == -20) {
				continue;
			}
			c.set(23, 0, z, Blocks.POLISHED_ANDESITE);
			c.set(23, 1, z, slab(Blocks.SMOOTH_STONE_SLAB, false));
		}
		c.set(26, 0, -26, Blocks.SMOKER.defaultBlockState().setValue(net.minecraft.world.level.block.AbstractFurnaceBlock.FACING, Direction.WEST));
		c.set(26, 0, -25, Blocks.FURNACE.defaultBlockState().setValue(net.minecraft.world.level.block.AbstractFurnaceBlock.FACING, Direction.WEST));
		c.set(26, 0, -24, Blocks.WATER_CAULDRON.defaultBlockState().setValue(net.minecraft.world.level.block.LayeredCauldronBlock.LEVEL, 3));
		c.set(26, 0, -23, Blocks.CRAFTING_TABLE);
		c.container(26, 0, -17, barrel(Direction.WEST), PrisonCanvas.table(MESS));
		c.container(26, 0, -16, barrel(Direction.WEST), PrisonCanvas.table(MESS));
		c.set(25, 0, -15, Blocks.CAULDRON);
		// lights
		for (int x = 8; x <= 22; x += 7) {
			for (int z : new int[] { -24, -17 }) {
				hangingLantern(c, x, 4, z, 1);
			}
		}
	}

	// ---------------------------------------------------------------- the Security Wing (east middle)

	private static void securityWing(PrisonCanvas c) {
		PrisonCanvas.Pick dark = dark(c);
		c.room(4, -1, -12, 27, 7, 10, dark);
		c.fill(5, -1, -11, 26, -1, 9, one(Blocks.POLISHED_ANDESITE));
		// the Security gate (west wall, facing the street) in a hazard frame
		c.fill(4, 0, -7, 4, 3, -3, hazard());
		c.gate(4, 0, -6, 4, 2, -4, Lock.SECURITY);
		// checkpoint (x 5..10): desk, monitors, lockers
		c.fill(11, 0, -11, 11, 6, 9, one(Blocks.LIGHT_GRAY_CONCRETE));
		c.fill(5, 0, 4, 10, 6, 4, one(Blocks.LIGHT_GRAY_CONCRETE));
		c.air(7, 0, 4, 8, 2, 4); // armoury door
		for (int z = -10; z <= -6; z++) {
			c.set(10, 2, z, Math.floorMod(z, 2) == 0 ? s(Blocks.LIGHT_BLUE_STAINED_GLASS) : s(Blocks.BLACK_CONCRETE));
			c.set(10, 1, z, Math.floorMod(z, 2) == 0 ? s(Blocks.CYAN_STAINED_GLASS) : s(Blocks.BLACK_CONCRETE));
		}
		c.fill(8, 0, -10, 8, 0, -6, slab(Blocks.SMOOTH_STONE_SLAB, true));
		for (int x = 5; x <= 9; x++) {
			c.set(x, 0, -11, Blocks.IRON_BLOCK);
			c.set(x, 1, -11, Blocks.IRON_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.FACING, Direction.SOUTH)
					.setValue(TrapDoorBlock.OPEN, c.noise(x, -11, 34) < 0.5));
		}
		c.container(5, 0, 2, barrel(Direction.EAST), PrisonCanvas.table(CONTRABAND));
		// armoury (x 5..10, z 5..9)
		c.container(5, 0, 7, chest(Direction.EAST), PrisonCanvas.table(ARMOURY));
		c.container(10, 0, 7, chest(Direction.WEST), PrisonCanvas.table(ARMOURY));
		c.fill(6, 0, 9, 9, 0, 9, Blocks.IRON_BLOCK);
		c.fill(6, 1, 9, 9, 1, 9, Blocks.IRON_BARS.defaultBlockState().setValue(CrossCollisionBlock.EAST, true).setValue(CrossCollisionBlock.WEST, true));
		// the electrified corridor (x 12..26, z -11..-7): striped plates with a safe lane every third column
		c.fill(12, 0, -6, 26, 6, -6, one(Blocks.LIGHT_GRAY_CONCRETE));
		c.air(11, 0, -10, 11, 2, -8); // from the checkpoint
		for (int x = 13; x <= 25; x++) {
			for (int z = -11; z <= -7; z++) {
				if (Math.floorMod(x, 3) != 0) {
					c.set(x, -1, z, PrisonBlocks.SHOCK_FLOOR);
				}
			}
		}
		c.fill(12, -1, -11, 12, -1, -7, hazard());
		c.fill(26, -1, -11, 26, -1, -7, hazard());
		for (int x = 13; x <= 25; x += 4) {
			c.set(x, 6, -9, Blocks.SEA_LANTERN);
		}
		c.air(24, 0, -6, 26, 2, -6); // into the generator hall
		// the generator hall (x 12..26, z -5..9): four dynamos, a ring of live plates, breaker #2 on the east wall
		for (int[] g : new int[][] { { 14, -3 }, { 23, -3 }, { 14, 6 }, { 23, 6 } }) {
			c.fill(g[0], 0, g[1], g[0] + 1, 2, g[1] + 1, (x, y, z) -> y == 1 ? s(Blocks.WAXED_COPPER_BLOCK) : s(Blocks.IRON_BLOCK));
			c.set(g[0], 3, g[1], Blocks.LIGHTNING_ROD);
			c.set(g[0] + 1, 3, g[1] + 1, Blocks.LIGHTNING_ROD);
			c.set(g[0], 0, g[1] - 1 < -5 ? g[1] + 2 : g[1] - 1, Blocks.REDSTONE_BLOCK);
		}
		for (int x = 16; x <= 22; x++) {
			for (int z = -1; z <= 5; z++) {
				boolean edge = x == 16 || x == 22 || z == -1 || z == 5;
				if (edge) {
					c.set(x, -1, z, PrisonBlocks.SHOCK_FLOOR);
				}
			}
		}
		c.set(19, -1, 2, Blocks.YELLOW_CONCRETE);
		c.breaker(BREAKER_SECURITY.getX(), BREAKER_SECURITY.getY(), BREAKER_SECURITY.getZ(), Direction.WEST, RELAY);
		c.fill(27, 0, 1, 27, 0, 3, hazard());
		for (int x = 14; x <= 24; x += 5) {
			for (int z : new int[] { -2, 6 }) {
				c.set(x, 6, z + 1, Blocks.SEA_LANTERN);
			}
		}
		c.set(6, 6, -5, Blocks.SEA_LANTERN);
		c.set(8, 6, 7, Blocks.SEA_LANTERN);
	}

	// ---------------------------------------------------------------- the Warden's Office (south-east)

	private static void wardenOffice(PrisonCanvas c) {
		PrisonCanvas.Pick conc = (x, y, z) -> y >= 9 && y <= 10 ? s(Blocks.WHITE_CONCRETE) : concrete(c).at(x, y, z);
		c.room(4, -1, 12, 27, 12, 27, conc);
		c.fill(5, -1, 13, 26, -1, 26, one(Blocks.POLISHED_ANDESITE));
		// the Warden gate (west wall, facing the street)
		c.fill(4, 0, 12, 4, 3, 16, hazard());
		c.set(4, 0, 12, Blocks.LIGHT_GRAY_CONCRETE);
		c.set(4, 0, 16, Blocks.LIGHT_GRAY_CONCRETE);
		c.gate(4, 0, 13, 4, 2, 15, Lock.WARDEN);
		// ground floor: reception desk and the records room (bookshelf "filing", barrels)
		c.fill(8, 0, 17, 8, 0, 22, slab(Blocks.DARK_OAK_SLAB, true));
		for (int x = 13; x <= 25; x += 3) {
			c.fill(x, 0, 14, x, 3, 22, (xx, y, z) -> c.noise(xx, y, z, 35) < 0.8 ? s(Blocks.BOOKSHELF) : s(Blocks.BARREL));
		}
		c.container(25, 0, 14, barrel(Direction.WEST), PrisonCanvas.table(CONTRABAND));
		// the upper floor (stand at y 6) with the stair along the south wall
		c.fill(5, 5, 13, 26, 5, 26, one(Blocks.DARK_OAK_PLANKS));
		for (int x = 21; x <= 26; x++) {
			int h = x - 21;
			c.fill(x, 5, 25, x, 6, 26, Blocks.AIR.defaultBlockState());
			c.fill(x, 0, 25, x, h, 26, one(Blocks.LIGHT_GRAY_CONCRETE));
			c.fill(x, h, 25, x, h, 26, stair(Blocks.DARK_OAK_STAIRS, Direction.EAST, false));
		}
		c.fill(20, 1, 25, 20, 4, 26, one(Blocks.LIGHT_GRAY_CONCRETE));
		c.air(21, 6, 25, 25, 8, 26);
		// the office: carpet, desk, chair, shelves, the safe, a long window over the street
		c.fill(6, 6, 14, 25, 6, 24, one(Blocks.RED_CARPET));
		c.fill(22, 6, 18, 22, 6, 22, stair(Blocks.DARK_OAK_STAIRS, Direction.EAST, true));
		c.fill(23, 6, 18, 23, 6, 22, slab(Blocks.DARK_OAK_SLAB, true));
		c.set(25, 6, 20, stair(Blocks.DARK_OAK_STAIRS, Direction.EAST, false));
		c.set(23, 7, 19, Blocks.LANTERN);
		c.fill(26, 6, 14, 26, 9, 17, one(Blocks.BOOKSHELF));
		c.fill(26, 6, 22, 26, 9, 23, one(Blocks.BOOKSHELF));
		c.container(26, 6, 22, barrel(Direction.WEST), PrisonCanvas.table(WARDEN));
		barsZ(c, Blocks.GLASS_PANE, 14, 25, 7, 9, 4);
		c.breaker(BREAKER_WARDEN.getX(), BREAKER_WARDEN.getY(), BREAKER_WARDEN.getZ(), Direction.WEST, RELAY);
		// the Warden's portrait wall: a banner either side
		c.set(26, 8, 19, Blocks.BLUE_WALL_BANNER.defaultBlockState().setValue(WallBannerBlock.FACING, Direction.WEST));
		c.set(26, 8, 21, Blocks.BLUE_WALL_BANNER.defaultBlockState().setValue(WallBannerBlock.FACING, Direction.WEST));
		for (int x = 8; x <= 24; x += 8) {
			hangingLantern(c, x, 10, 19, 1);
			hangingLantern(c, x, 3, 24, 1);
		}
	}

	// ---------------------------------------------------------------- Cell Block A (west)

	private static void cellBlock(PrisonCanvas c) {
		PrisonCanvas.Pick conc = concrete(c);
		c.room(-27, -1, -5, -2, 14, 27, conc);
		c.fill(-26, -1, -4, -3, -1, 26, one(Blocks.SMOOTH_STONE));
		// doors: north (to the yard, blown open) and east (to the street)
		c.air(-17, 0, -5, -13, 3, -5);
		c.air(-2, 0, 8, -2, 2, 10);
		// high windows
		for (int z = -2; z <= 24; z += 5) {
			barsZ(c, Blocks.IRON_BARS, z, z, 11, 12, -27);
			barsZ(c, Blocks.IRON_BARS, z, z, 11, 12, -2);
		}
		int[] tiers = { -1, 4, 9 };
		for (int t = 0; t < 3; t++) {
			int fy = tiers[t];
			// catwalks (tiers 2, 3) on both sides of the atrium + the cell floors
			if (t > 0) {
				c.fill(-26, fy, -4, -20, fy, 15, one(Blocks.SMOOTH_STONE));
				c.fill(-9, fy, -4, -3, fy, 15, one(Blocks.SMOOTH_STONE));
				c.fill(-21, fy, -4, -20, fy, 15, slab(Blocks.SMOOTH_STONE_SLAB, true));
				c.fill(-9, fy, -4, -8, fy, 15, slab(Blocks.SMOOTH_STONE_SLAB, true));
				// rails on the atrium edge
				barsZ(c, Blocks.IRON_BARS, -4, 15, fy + 1, fy + 1, -19);
				barsZ(c, Blocks.IRON_BARS, -4, 15, fy + 1, fy + 1, -10);
			}
			for (int side = 0; side < 2; side++) {
				int back = side == 0 ? -26 : -3; // the cell's back column
				int front = side == 0 ? -22 : -7; // the bars
				int dir = side == 0 ? 1 : -1;
				for (int cell = 0; cell < 5; cell++) {
					int z0 = -4 + cell * 4;
					cell(c, t, fy, side, back, front, dir, z0, cell);
				}
				// the wall closing the last cell
				c.fill(Math.min(back, front), fy + 1, 15, Math.max(back, front), fy + 4, 15, conc);
			}
		}
		// collapsed catwalks: a gap on the west tier-3 catwalk, rusted grates further along both tier-3 catwalks, and
		// live wires on the floor below
		c.air(-21, 9, 3, -20, 9, 4);
		c.air(-19, 10, 2, -19, 10, 5);
		c.fill(-21, 9, 9, -20, 9, 10, PrisonBlocks.RUSTED_GRATE);
		c.fill(-9, 9, 6, -8, 9, 7, PrisonBlocks.RUSTED_GRATE);
		c.fill(-9, 4, 11, -8, 4, 11, PrisonBlocks.RUSTED_GRATE);
		c.fill(-21, 4, 2, -20, 4, 5, PrisonBlocks.SHOCK_FLOOR);
		c.fill(-21, 4, 8, -20, 4, 11, PrisonBlocks.SHOCK_FLOOR);
		c.fill(-9, -1, 5, -8, -1, 12, PrisonBlocks.SHOCK_FLOOR);
		rubble(c, -21, -20, 2, 5, 36);
		// the south area (z 16..26): tier-2 and tier-3 walkways across, the stairwell in the south-east, the breaker room
		c.fill(-21, 4, 16, -8, 4, 17, slab(Blocks.SMOOTH_STONE_SLAB, true));
		c.fill(-21, 9, 16, -3, 9, 17, slab(Blocks.SMOOTH_STONE_SLAB, true));
		c.air(-16, 9, 16, -15, 9, 17); // the tier-3 walkway's collapsed span
		c.fill(-14, 9, 16, -13, 9, 17, PrisonBlocks.RUSTED_GRATE);
		barsX(c, Blocks.IRON_BARS, -21, -17, 10, 10, 18);
		barsX(c, Blocks.IRON_BARS, -12, -8, 10, 10, 18);
		c.fill(-16, -1, 15, -13, -1, 18, PrisonBlocks.SHOCK_FLOOR);
		// the west tier-3 catwalk runs on south to the breaker room door
		c.fill(-21, 9, 16, -20, 9, 19, slab(Blocks.SMOOTH_STONE_SLAB, true));
		c.fill(-21, 4, 18, -20, 4, 19, slab(Blocks.SMOOTH_STONE_SLAB, true));
		// tier 2: the east catwalk runs south to the landing
		c.fill(-9, 4, 16, -3, 4, 22, slab(Blocks.SMOOTH_STONE_SLAB, true));
		// flight A (ground -> tier 2) at x -7..-6, rising south over z 17..20 is replaced by a straight run on x -5..-4
		for (int i = 0; i < 4; i++) {
			int z = 26 - i;
			c.fill(-5, 0, z, -4, i - 1, z, conc);
			c.fill(-5, i, z, -4, i, z, stair(Blocks.STONE_BRICK_STAIRS, Direction.NORTH, false));
		}
		c.fill(-5, 0, 22, -4, 3, 22, conc); // under the landing edge
		c.fill(-7, 4, 22, -3, 4, 26, one(Blocks.SMOOTH_STONE)); // the tier-2 landing over the stair head is cut open below
		c.air(-5, 4, 23, -4, 4, 26);
		c.fill(-5, 4, 22, -4, 4, 22, stair(Blocks.STONE_BRICK_STAIRS, Direction.NORTH, false));
		// flight B (tier 2 -> tier 3) on x -7..-6, rising north from z 22 to z 18
		for (int i = 0; i < 5; i++) {
			int z = 22 - i;
			int y = 5 + i;
			c.fill(-7, 5, z, -6, y - 1, z, conc);
			c.fill(-7, y, z, -6, y, z, stair(Blocks.STONE_BRICK_STAIRS, Direction.NORTH, false));
		}
		c.fill(-7, 0, 18, -6, 4, 22, conc);
		// the breaker room (tier 3, x -26..-22, z 16..26): generator cabinets and breaker #1
		c.fill(-22, 10, 16, -22, 13, 26, conc);
		c.fill(-26, 9, 16, -22, 9, 26, one(Blocks.POLISHED_ANDESITE));
		c.air(-22, 10, 18, -22, 11, 19);
		c.fill(-26, 10, 25, -23, 11, 26, (x, y, z) -> y == 10 ? s(Blocks.IRON_BLOCK) : s(Blocks.WAXED_COPPER_BLOCK));
		c.fill(-26, 10, 16, -26, 11, 20, one(Blocks.IRON_BLOCK));
		c.breaker(BREAKER_CELLS.getX(), BREAKER_CELLS.getY(), BREAKER_CELLS.getZ(), Direction.EAST, RELAY);
		c.container(-23, 10, 24, barrel(Direction.WEST), PrisonCanvas.table(CONTRABAND));
		c.set(-24, 13, 21, Blocks.SEA_LANTERN);
		// lights over the atrium
		for (int z = -2; z <= 22; z += 6) {
			hangingLantern(c, -15, 11, z, 2);
			hangingLantern(c, -15, 6, z + 3, 2);
		}
		c.set(-15, 13, 6, Blocks.SEA_LANTERN);
		// the secret: a poster on the back wall of the first west cell hides a hole into the double wall
		c.air(-27, 0, -3, -27, 1, -3);
		c.set(POSTER.getX(), POSTER.getY(), POSTER.getZ(), Blocks.ORANGE_WALL_BANNER.defaultBlockState().setValue(WallBannerBlock.FACING, Direction.EAST));
	}

	/** One cell: bars with an iron door (most hang open), a bunk, a toilet, a sink and some mess. */
	private static void cell(PrisonCanvas c, int tier, int fy, int side, int back, int front, int dir, int z0, int index) {
		PrisonCanvas.Pick conc = concrete(c);
		int xa = Math.min(back, front);
		int xb = Math.max(back, front);
		// side walls
		c.fill(xa, fy + 1, z0 - 1, xb, fy + 4, z0 - 1, conc);
		c.fill(xa, fy + 4, z0, xb, fy + 4, z0 + 2, conc);
		if (tier == 0) {
			c.fill(xa, fy + 4, z0 - 1, xb, fy + 4, z0 + 2, conc);
		}
		c.air(xa + (side == 0 ? 0 : 0), fy + 1, z0, xb - (side == 0 ? 1 : 0) + (side == 0 ? 0 : 0), fy + 3, z0 + 2);
		if (side == 1) {
			c.air(front + 1, fy + 1, z0, back, fy + 3, z0 + 2);
		}
		// the bars and door
		barsZ(c, Blocks.IRON_BARS, z0, z0 + 2, fy + 1, fy + 3, front);
		boolean open = c.noise(front, fy, z0, 37) < 0.8;
		c.door(front, fy + 1, z0 + 1, Blocks.IRON_DOOR, side == 0 ? Direction.EAST : Direction.WEST, open);
		c.set(front, fy + 3, z0 + 1, Blocks.IRON_BARS.defaultBlockState().setValue(CrossCollisionBlock.NORTH, true).setValue(CrossCollisionBlock.SOUTH, true));
		if (c.noise(front, fy + 1, z0, 38) < 0.18) {
			c.air(front, fy + 1, z0, front, fy + 2, z0); // bars torn out
		}
		// furniture
		int bx = back;
		boolean secret = tier == 0 && side == 0 && index == 0;
		if (!secret) {
			c.bed(bx, fy + 1, z0, Blocks.LIGHT_GRAY_BED, Direction.EAST.getStepX() * dir > 0 ? Direction.EAST : Direction.WEST);
		} else {
			c.bed(bx + dir, fy + 1, z0 + 2, Blocks.LIGHT_GRAY_BED, dir > 0 ? Direction.EAST : Direction.WEST);
		}
		c.set(bx, fy + 1, z0 + 2 - (secret ? 2 : 0), Blocks.CAULDRON);
		if (!secret) {
			c.set(bx + dir, fy + 1, z0 + 2, Blocks.STONE_BUTTON.defaultBlockState()
					.setValue(net.minecraft.world.level.block.ButtonBlock.FACE, net.minecraft.world.level.block.state.properties.AttachFace.FLOOR));
		}
		double n = c.noise(back, fy, z0, 39);
		if (n < 0.3 && !secret) {
			c.set(bx + dir * 2, fy + 1, z0 + 1, Blocks.COBWEB);
		} else if (n < 0.45 && !secret) {
			c.container(bx + dir * 2, fy + 1, z0 + 2, barrel(Direction.UP), PrisonCanvas.table(CONTRABAND));
		}
	}

	// ---------------------------------------------------------------- Special Containment

	private static void containment(PrisonCanvas c) {
		PrisonCanvas.Pick hazard = hazard();
		PrisonCanvas.Pick deepWall = (x, y, z) -> c.noise(x, y, z, 40) < 0.75 ? s(Blocks.POLISHED_DEEPSLATE) : s(Blocks.DEEPSLATE_TILES);
		// the bunker in the street (x -1..3, z 19..27): hazard stripes, the Containment gate and the relay
		c.room(-1, -1, 19, 3, 5, 27, hazard);
		c.fill(0, -1, 20, 2, -1, 26, one(Blocks.IRON_BLOCK));
		c.gate(0, 0, 19, 2, 2, 19, Lock.CONTAINMENT);
		c.relay(RELAY.getX(), RELAY.getY(), RELAY.getZ(), Direction.NORTH, BREAKERS, CONTAINMENT_GATE);
		c.set(1, 4, 23, Blocks.SEA_LANTERN);
		// the shaft (x 0..2, z 22..24) down to the deep level, ladder on its south wall
		c.room(-1, DEEP, 21, 3, -1, 25, deepWall);
		c.air(0, DEEP + 1, 22, 2, -1, 24);
		c.fill(0, -1, 22, 2, -1, 24, Blocks.AIR.defaultBlockState());
		ladder(c, 1, DEEP + 1, -1, 24, Direction.NORTH);
		c.fill(0, 0, 21, 2, 0, 21, Blocks.IRON_BARS.defaultBlockState().setValue(CrossCollisionBlock.EAST, true).setValue(CrossCollisionBlock.WEST, true));
		c.set(0, 0, 22, Blocks.IRON_BARS.defaultBlockState().setValue(CrossCollisionBlock.NORTH, true).setValue(CrossCollisionBlock.SOUTH, true));
		c.set(2, 0, 22, Blocks.IRON_BARS.defaultBlockState().setValue(CrossCollisionBlock.NORTH, true).setValue(CrossCollisionBlock.SOUTH, true));
		c.air(0, 0, 22, 0, 0, 22);
		c.air(1, 0, 21, 1, 0, 21);
		// the bottom landing and the pod corridor north (x -1..3, z 7..21)
		c.room(-1, DEEP, 7, 3, DEEP + 5, 21, deepWall);
		c.air(0, DEEP + 1, 8, 2, DEEP + 4, 24);
		c.fill(0, DEEP, 8, 2, DEEP, 21, one(Blocks.POLISHED_DEEPSLATE));
		for (int z = 9; z <= 20; z += 3) {
			for (int side : new int[] { -1, 3 }) {
				int ox = side < 0 ? -2 : 4;
				c.fill(ox, DEEP, z, ox, DEEP + 4, z, deepWall);
				c.air(side, DEEP + 1, z, side, DEEP + 2, z);
				boolean broken = c.noise(side, z, 41) < 0.5;
				c.set(side, DEEP + 1, z, broken ? s(Blocks.AIR) : s(Blocks.LIGHT_BLUE_STAINED_GLASS));
				c.set(side, DEEP + 2, z, broken ? s(Blocks.CHAIN) : s(Blocks.LIGHT_BLUE_STAINED_GLASS));
				c.set(side, DEEP + 3, z, Blocks.SEA_LANTERN);
			}
		}
		for (int z = 10; z <= 12; z++) {
			c.fill(0, DEEP, z, 2, DEEP, z, PrisonBlocks.SHOCK_FLOOR);
		}
		for (int z = 15; z <= 17; z++) {
			c.fill(0, DEEP, z, 2, DEEP, z, PrisonBlocks.SHOCK_FLOOR);
		}
		// the chamber: round, 21 across, 12 high, four pillars to hide behind
		int cx = 1;
		int cz = -3;
		for (int x = cx - 11; x <= cx + 11; x++) {
			for (int z = cz - 11; z <= cz + 11; z++) {
				double d = Math.sqrt((x - cx) * (x - cx) + (z - cz) * (z - cz));
				if (d > 11.5) {
					continue;
				}
				if (d > 10.5) {
					c.fill(x, DEEP, z, x, DEEP + 12, z, deepWall);
				} else {
					boolean line = Math.abs(d - 6) < 0.5 || Math.abs(d - 9.5) < 0.5;
					c.set(x, DEEP, z, line ? s(Blocks.WHITE_CONCRETE) : (d < 2.2 ? s(Blocks.CRYING_OBSIDIAN) : s(Blocks.POLISHED_DEEPSLATE)));
					c.air(x, DEEP + 1, z, x, DEEP + 11, z);
					c.set(x, DEEP + 12, z, d > 9 && Math.floorMod(x + z, 3) == 0 ? s(Blocks.SEA_LANTERN) : deepWall.at(x, DEEP + 12, z));
				}
			}
		}
		c.air(0, DEEP + 1, 7, 2, DEEP + 4, 8); // the corridor opens into it
		for (int[] p : new int[][] { { cx - 5, cz - 5 }, { cx + 4, cz - 5 }, { cx - 5, cz + 4 }, { cx + 4, cz + 4 } }) {
			c.fill(p[0], DEEP + 1, p[1], p[0] + 1, DEEP + 11, p[1] + 1, one(Blocks.POLISHED_DEEPSLATE));
			c.fill(p[0], DEEP + 1, p[1], p[0] + 1, DEEP + 1, p[1] + 1, one(Blocks.DEEPSLATE_TILES));
		}
		// the restraint rig: chains down to a broken ring
		for (int[] p : new int[][] { { cx - 1, cz }, { cx + 1, cz }, { cx, cz - 1 }, { cx, cz + 1 } }) {
			c.fill(p[0], DEEP + 6, p[1], p[0], DEEP + 11, p[1], Blocks.CHAIN);
		}
		// the evidence vault (x -2..4, z -21..-15), its gate in the chamber's north wall
		c.room(-2, DEEP, -21, 4, DEEP + 5, -14, deepWall);
		c.fill(-1, DEEP, -20, 3, DEEP, -15, one(Blocks.POLISHED_BLACKSTONE_BRICKS));
		c.gate(0, DEEP + 1, -14, 2, DEEP + 3, -14, Lock.VAULT);
		c.air(0, DEEP + 1, -13, 2, DEEP + 3, -13);
		c.set(VAULT.getX(), DEEP, VAULT.getZ(), Blocks.CHISELED_POLISHED_BLACKSTONE);
		c.container(-1, DEEP + 1, -20, chest(Direction.SOUTH), PrisonCanvas.table(EVIDENCE));
		c.container(3, DEEP + 1, -20, chest(Direction.SOUTH), PrisonCanvas.table(EVIDENCE));
		c.set(1, DEEP + 4, -18, Blocks.SEA_LANTERN);
	}

	// ---------------------------------------------------------------- the escape tunnel

	private static void tunnel(PrisonCanvas c) {
		PrisonCanvas.Pick dug = (x, y, z) -> {
			double n = c.noise(x, y, z, 42);
			return n < 0.4 ? s(Blocks.DIRT) : n < 0.65 ? s(Blocks.COARSE_DIRT) : n < 0.85 ? s(Blocks.GRAVEL) : s(Blocks.STONE);
		};
		// the shaft inside the double wall behind the poster
		c.fill(-29, -11, -4, -27, -7, -2, dug);
		c.air(-28, -9, -3, -28, 1, -3);
		ladder(c, -28, -9, 1, -3, Direction.EAST);
		// west under the wall, then south along the cliff, then up
		c.fill(-35, -11, -4, -29, -7, -2, dug);
		c.air(-34, -9, -3, -29, -8, -3);
		c.fill(-36, -11, -4, -33, -7, 4, dug);
		c.air(-34, -9, -3, -34, -8, 3);
		for (int x = -33; x >= -34; x--) {
			c.set(x, -7, -3, Blocks.OAK_PLANKS);
		}
		c.set(-31, -7, -3, Blocks.OAK_PLANKS);
		c.set(-31, -9, -4, Blocks.OAK_FENCE);
		c.set(-31, -9, -2, Blocks.OAK_FENCE);
		c.set(-34, -7, 0, Blocks.OAK_PLANKS);
		c.set(-35, -9, 0, Blocks.OAK_FENCE);
		c.set(-33, -9, 0, Blocks.OAK_FENCE);
		// the stash nook at the bend
		c.air(STASH.getX(), STASH.getY(), STASH.getZ(), STASH.getX(), STASH.getY() + 1, STASH.getZ());
		c.container(STASH.getX(), STASH.getY(), STASH.getZ(), chest(Direction.EAST), PrisonCanvas.table(STASH_TABLE));
		c.set(STASH.getX(), STASH.getY() + 1, STASH.getZ(), Blocks.LANTERN);
		c.set(-30, -9, -2, Blocks.SOUL_LANTERN);
		c.set(-34, -9, 1, Blocks.AIR.defaultBlockState());
		// the exit shaft up to a hatch in the rocks outside the wall
		c.fill(-35, -9, 3, -35, -1, 3, dug);
		c.air(-34, -9, 3, -34, -2, 3);
		ladder(c, -34, -9, -2, 3, Direction.EAST);
		c.set(-34, -1, 3, Blocks.SPRUCE_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.HALF, Half.TOP)
				.setValue(TrapDoorBlock.FACING, Direction.NORTH));
	}

	// ---------------------------------------------------------------- inmates, guards and bosses

	private static void mobs(PrisonCanvas c) {
		var inmate = PrisonEntities.INMATE;
		var guard = PrisonEntities.GUARD;
		// watchtower marksmen (three; the broken tower is empty)
		c.mob(guard, Kind.MARKSMAN, -30, 16, -30, Direction.SOUTH, 2);
		c.mob(guard, Kind.MARKSMAN, -30, 16, 30, Direction.NORTH, 2);
		c.mob(guard, Kind.MARKSMAN, 30, 16, 30, Direction.NORTH, 2);
		// the yard
		c.mob(inmate, Kind.CONVICT, -18, 0, -22, Direction.EAST, 12);
		c.mob(inmate, Kind.CONVICT, -12, 0, -18, Direction.WEST, 12);
		c.mob(inmate, Kind.BRAWLER, -4, 0, -24, Direction.NORTH, 8);
		c.mob(inmate, Kind.CONVICT, -20, 0, -10, Direction.SOUTH, 10);
		c.mob(inmate, Kind.LIFER, 1, 0, -20, Direction.NORTH, 10);
		c.mob(guard, Kind.GUARD, 0, 0, -8, Direction.NORTH, 10);
		// the mess hall riot: the Guard Captain (Security Keycard) and his men against the convicts -- all against you
		c.mob(guard, Kind.CAPTAIN, 15, 0, -20, Direction.WEST, 8);
		c.mob(guard, Kind.GUARD, 12, 0, -22, Direction.WEST, 8);
		c.mob(guard, Kind.RIOT, 18, 0, -18, Direction.WEST, 8);
		c.mob(inmate, Kind.CONVICT, 9, 0, -18, Direction.EAST, 8);
		c.mob(inmate, Kind.BRAWLER, 21, 0, -25, Direction.WEST, 8);
		// the cell block
		c.mob(inmate, Kind.CONVICT, -24, 0, 5, Direction.EAST, 6);
		c.mob(inmate, Kind.CONVICT, -5, 5, 9, Direction.WEST, 6);
		c.mob(inmate, Kind.LIFER, -20, 5, 0, Direction.SOUTH, 6);
		c.mob(inmate, Kind.CONVICT, -8, 10, 12, Direction.NORTH, 6);
		c.mob(inmate, Kind.CONVICT, -12, 0, 20, Direction.NORTH, 8);
		c.mob(guard, Kind.MARKSMAN, -20, 10, -2, Direction.EAST, 4);
		c.boss(PrisonEntities.IRONJAW, IRONJAW.getX(), IRONJAW.getY(), IRONJAW.getZ(), Direction.NORTH);
		// the Security Wing: checkpoint, the armoury (the Warden, already Mesmera's puppet), the corridor, the hall
		c.mob(guard, Kind.GUARD, 7, 0, -3, Direction.WEST, 6);
		c.mob(guard, Kind.RIOT, 6, 0, -8, Direction.WEST, 6);
		c.mob(guard, Kind.WARDEN, 8, 0, 7, Direction.NORTH, 5, true);
		c.mob(guard, Kind.RIOT, 6, 0, 6, Direction.NORTH, 5);
		c.mob(guard, Kind.MARKSMAN, 25, 0, -9, Direction.WEST, 3);
		c.mob(guard, Kind.GUARD, 14, 0, 2, Direction.EAST, 8);
		c.boss(PrisonEntities.LIVEWIRE, LIVEWIRE.getX(), LIVEWIRE.getY(), LIVEWIRE.getZ(), Direction.WEST);
		// the Warden's Office: records clerks turned, and Mesmera upstairs with two guards she has already taken
		c.mob(guard, Kind.GUARD, 10, 0, 20, Direction.WEST, 8);
		c.mob(inmate, Kind.CONVICT, 18, 0, 24, Direction.NORTH, 8);
		c.mob(guard, Kind.GUARD, 10, 6, 16, Direction.WEST, 8, true);
		c.mob(guard, Kind.RIOT, 10, 6, 23, Direction.WEST, 8, true);
		c.boss(PrisonEntities.MESMERA, MESMERA.getX(), MESMERA.getY(), MESMERA.getZ(), Direction.WEST);
		// Special Containment: two experiments in the pod corridor, and Subject Zero
		c.mob(inmate, Kind.BRAWLER, 1, DEEP + 1, 14, Direction.SOUTH, 5);
		c.mob(inmate, Kind.BRAWLER, 1, DEEP + 1, 19, Direction.SOUTH, 5);
		BlockPos vault = c.at(VAULT.getX(), VAULT.getY(), VAULT.getZ());
		BlockPos vaultGate = c.at(VAULT_GATE.getX(), VAULT_GATE.getY(), VAULT_GATE.getZ());
		Direction vaultFacing = c.dir(Direction.SOUTH);
		c.boss(PrisonEntities.SUBJECT_ZERO, SUBJECT_ZERO.getX(), SUBJECT_ZERO.getY(), SUBJECT_ZERO.getZ(), Direction.SOUTH,
				b -> b.bindVault(vault, vaultFacing, vaultGate));
	}
}
