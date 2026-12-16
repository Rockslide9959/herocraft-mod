package com.projecthero.mod.coraltemple.worldgen;

import com.projecthero.mod.coraltemple.block.CoralTempleBlocks;
import com.projecthero.mod.coraltemple.block.TideEngineBlock;
import com.projecthero.mod.coraltemple.block.TideWheelBlock;
import com.projecthero.mod.coraltemple.entity.TideCultist;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.BaseCoralPlantTypeBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.SeaPickleBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * v0.18.7: draws the whole Coral Temple of the Tide in local coordinates (entrance to local north = -z, y 0 = the temple
 * floor, laid on the sea bed). Every chunk calls {@link #build} and keeps its own share.
 *
 * <pre>
 *  y 11-13      top shrine (sea-lantern crown)                     \
 *  y 9-10       third step  x -6..6                                  | the stepped temple, coral-grown outside,
 *  y 6-8        second step x -10..10                                | coral gardens on every terrace
 *  y 0-5        great hall  x -14..14, z -14..14 (flooded)          /
 *                 west / east shrines (x -13..-9 / 9..13): the two Tide Wheels, cultists
 *                 the secret shrine behind plain prismarine + sea pickles (west, z 7..13)
 *                 the shaft (x -1..1, z 9..11) down to the antechamber
 *  y -8..-3     antechamber (z 9..12, flooded) | outer gate z 13 | TIDE CHAMBER z 14..33 | inner gate z 34
 *               (Tide Engine at (0,-3,13); spike coral pits; urchin traps)
 *               sanctum corridor z 35..38 (dry) -> ARENA x -12..12, z 40..62 (dry; four Tide Shrines; the Priestess)
 *               -> vault room z 64..69 (the sealed Tide Vault)
 * </pre>
 */
public final class CoralTempleBuilder {
	public static final int MIN_X = -15;
	public static final int MAX_X = 15;
	public static final int MIN_Y = -10;
	public static final int MAX_Y = 14;
	public static final int MIN_Z = -16;
	public static final int MAX_Z = 71;

	public static final BlockPos ENGINE = new BlockPos(0, -3, 13);
	public static final BlockPos SEAL = new BlockPos(0, -7, 69);
	public static final BlockPos BOSS = new BlockPos(0, -7, 52);
	public static final BlockPos WEST_WHEEL = new BlockPos(-13, 2, -1);
	public static final BlockPos EAST_WHEEL = new BlockPos(13, 2, -1);
	public static final BlockPos SECRET_CHEST = new BlockPos(-11, 1, 12);
	/** The four Tide Shrines (on pedestals, one above the floor). */
	public static final BlockPos[] SHRINES = { new BlockPos(-7, -6, 46), new BlockPos(7, -6, 46), new BlockPos(-7, -6, 57), new BlockPos(7, -6, 57) };

	private static final Block[] LIVE_CORAL = { Blocks.BRAIN_CORAL_BLOCK, Blocks.TUBE_CORAL_BLOCK, Blocks.HORN_CORAL_BLOCK, Blocks.FIRE_CORAL_BLOCK,
			Blocks.BUBBLE_CORAL_BLOCK };
	private static final Block[] DEAD_CORAL = { Blocks.DEAD_BRAIN_CORAL_BLOCK, Blocks.DEAD_TUBE_CORAL_BLOCK, Blocks.DEAD_HORN_CORAL_BLOCK,
			Blocks.DEAD_FIRE_CORAL_BLOCK };
	private static final Block[] PLANTS = { Blocks.BRAIN_CORAL, Blocks.TUBE_CORAL, Blocks.HORN_CORAL, Blocks.FIRE_CORAL, Blocks.BUBBLE_CORAL,
			Blocks.BRAIN_CORAL_FAN, Blocks.FIRE_CORAL_FAN, Blocks.TUBE_CORAL_FAN, Blocks.SEAGRASS };

	private CoralTempleBuilder() {
	}

	// ---------------------------------------------------------------- palettes

	/** Outer shell: prismarine bricks, grown over with live coral. */
	private static BlockState outer(TempleCanvas c, int x, int y, int z) {
		double n = c.noise(x, y, z, 1);
		if (n < 0.09) {
			return LIVE_CORAL[(int) (c.noise(x, y, z, 2) * LIVE_CORAL.length)].defaultBlockState();
		}
		if (n < 0.27) {
			return Blocks.PRISMARINE.defaultBlockState();
		}
		if (n < 0.35) {
			return Blocks.DARK_PRISMARINE.defaultBlockState();
		}
		return Blocks.PRISMARINE_BRICKS.defaultBlockState();
	}

	/** Dry rooms: no live coral (it would die), dead coral accents instead. */
	private static BlockState dry(TempleCanvas c, int x, int y, int z) {
		double n = c.noise(x, y, z, 3);
		if (n < 0.06) {
			return DEAD_CORAL[(int) (c.noise(x, y, z, 4) * DEAD_CORAL.length)].defaultBlockState();
		}
		if (n < 0.2) {
			return Blocks.PRISMARINE.defaultBlockState();
		}
		if (n < 0.27) {
			return Blocks.DARK_PRISMARINE.defaultBlockState();
		}
		return Blocks.PRISMARINE_BRICKS.defaultBlockState();
	}

	private static BlockState floor(TempleCanvas c, int x, int z) {
		if (Math.floorMod(x, 6) == 0 && Math.floorMod(z, 6) == 0) {
			return Blocks.SEA_LANTERN.defaultBlockState();
		}
		if (Math.floorMod(x + z, 4) == 0) {
			return Blocks.DARK_PRISMARINE.defaultBlockState();
		}
		return c.noise(x, 0, z, 5) < 0.3 ? Blocks.PRISMARINE.defaultBlockState() : Blocks.PRISMARINE_BRICKS.defaultBlockState();
	}

	private static BlockState facing(Block b, Direction d) {
		return b.defaultBlockState().setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING, d);
	}

	/** A coral plant / seagrass on the sea floor at (x, y, z), only where the sea already is (never in a dry build). */
	private static void garden(TempleCanvas c, int x, int y, int z, double chance, int salt) {
		if (c.noise(x, y, z, salt) < chance && c.isSea(x, y, z)) {
			Block plant = PLANTS[(int) (c.noise(x, y, z, salt + 1) * PLANTS.length)];
			c.set(x, y, z, plant.defaultBlockState());
		}
	}

	// ---------------------------------------------------------------- build

	public static void build(TempleCanvas c) {
		// footing: nothing floats over a sloping sea bed
		for (int x = -14; x <= 14; x++) {
			for (int z = -15; z <= 14; z++) {
				c.footing(x, -1, z, 14, Blocks.PRISMARINE_BRICKS.defaultBlockState());
			}
		}
		hall(c);
		wings(c);
		secretShrine(c);
		upperSteps(c);
		facade(c);
		underground(c);
		arena(c);
		vaultRoom(c);
		mobs(c);
	}

	private static void hall(TempleCanvas c) {
		c.fill(-14, 0, -14, 14, 5, 14, (x, y, z) -> outer(c, x, y, z));
		c.fill(-13, 0, -13, 13, 0, 13, (x, y, z) -> floor(c, x, z));
		c.water(-13, 1, -13, 13, 4, 13);
		// pillars of the great hall, each with a lantern heart
		for (int px : new int[] { -4, 4 }) {
			for (int pz : new int[] { -9, -3, 3 }) {
				c.fill(px, 1, pz, px, 4, pz, Blocks.PRISMARINE_BRICKS);
				c.set(px, 2, pz, Blocks.SEA_LANTERN);
				c.set(px, 4, pz, Blocks.DARK_PRISMARINE);
			}
		}
		// coral gardens on the hall floor (not on the walkway)
		for (int x = -7; x <= 7; x++) {
			for (int z = -13; z <= 7; z++) {
				if (Math.abs(x) > 1) {
					garden(c, x, 1, z, 0.12, 20);
				}
			}
		}
		// the shaft down to the antechamber, rimmed in dark prismarine with four lanterns
		c.fill(-2, 0, 8, 2, 0, 12, Blocks.DARK_PRISMARINE);
		c.water(-1, 0, 9, 1, 0, 11);
		for (int sx : new int[] { -2, 2 }) {
			for (int sz : new int[] { 8, 12 }) {
				c.set(sx, 0, sz, Blocks.SEA_LANTERN);
			}
		}
		c.fill(-3, 4, 10, 3, 4, 10, Blocks.DARK_PRISMARINE); // the arch over the shaft
		c.fill(-3, 1, 10, -3, 3, 10, Blocks.PRISMARINE_BRICKS);
		c.fill(3, 1, 10, 3, 3, 10, Blocks.PRISMARINE_BRICKS);
		c.set(0, 4, 10, Blocks.SEA_LANTERN);
	}

	private static void wings(TempleCanvas c) {
		for (int side : new int[] { -1, 1 }) {
			int wall = 8 * side;
			c.fill(wall, 1, -13, wall, 4, 13, (x, y, z) -> dry(c, x, y, z));
			c.water(wall, 1, -2, wall, 3, 0); // the doorway
			c.set(wall, 4, -1, Blocks.SEA_LANTERN);
			int far = 13 * side;
			// the Tide Wheel, framed in dark prismarine on the outer wall
			c.set(far, 1, -1, Blocks.DARK_PRISMARINE);
			c.set(far, 3, -1, Blocks.DARK_PRISMARINE);
			c.set(far, 2, -2, Blocks.SEA_LANTERN);
			c.set(far, 2, 0, Blocks.SEA_LANTERN);
			c.set(far, 2, -1, facing(CoralTempleBlocks.TIDE_WHEEL, side < 0 ? Direction.EAST : Direction.WEST).setValue(TideWheelBlock.TURNED, false));
			// lanterns, coral, a barrel of sunken goods
			for (int z : new int[] { -10, -5, 3 }) {
				c.set(far, 4, z, Blocks.SEA_LANTERN);
			}
			for (int x = 9; x <= 12; x++) {
				for (int z = -13; z <= 5; z++) {
					garden(c, x * side, 1, z, 0.1, 30 + side);
				}
			}
			c.container(12 * side, 1, -12, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP),
					TempleCanvas.table(side < 0 ? "minecraft:chests/underwater_ruin_big" : "minecraft:chests/underwater_ruin_small"));
		}
		// the east wing's south end mirrors the secret wall, but solid
		c.fill(9, 1, 6, 13, 4, 6, (x, y, z) -> dry(c, x, y, z));
		c.fill(9, 1, 7, 13, 4, 13, (x, y, z) -> dry(c, x, y, z));
	}

	/** Behind the west wing: two blocks of plain prismarine with sea pickles at their foot hide a small shrine. */
	private static void secretShrine(TempleCanvas c) {
		c.fill(-13, 1, 6, -9, 4, 6, Blocks.PRISMARINE_BRICKS);
		c.fill(-11, 1, 6, -11, 2, 6, Blocks.PRISMARINE); // the tell
		c.set(-11, 1, 5, Blocks.SEA_PICKLE.defaultBlockState().setValue(SeaPickleBlock.PICKLES, 3));
		c.set(-12, 1, 5, Blocks.SEA_PICKLE.defaultBlockState().setValue(SeaPickleBlock.PICKLES, 1));
		c.water(-13, 1, 7, -9, 4, 13);
		c.fill(-13, 0, 7, -9, 0, 13, Blocks.DARK_PRISMARINE);
		c.set(-11, 0, 10, Blocks.SEA_LANTERN);
		c.set(-11, 5, 9, Blocks.SEA_LANTERN);
		c.set(-11, 1, 10, Blocks.DARK_PRISMARINE);
		c.set(-11, 2, 10, Blocks.CONDUIT); // a dormant conduit on its plinth (no frame, so it never wakes)
		c.set(-13, 1, 12, Blocks.GOLD_BLOCK);
		c.set(-9, 1, 12, Blocks.GOLD_BLOCK);
		c.container(SECRET_CHEST.getX(), SECRET_CHEST.getY(), SECRET_CHEST.getZ(),
				Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH).setValue(ChestBlock.WATERLOGGED, true),
				TempleCanvas.table("projecthero:chests/coral_temple_secret"));
	}

	private static void upperSteps(TempleCanvas c) {
		c.fill(-10, 6, -10, 10, 8, 10, (x, y, z) -> outer(c, x, y, z));
		c.fill(-6, 9, -6, 6, 10, 6, (x, y, z) -> outer(c, x, y, z));
		// the top shrine: four pillars with lanterns on top round a lantern altar
		for (int px : new int[] { -2, 2 }) {
			for (int pz : new int[] { -2, 2 }) {
				c.fill(px, 11, pz, px, 12, pz, Blocks.PRISMARINE);
				c.set(px, 13, pz, Blocks.SEA_LANTERN);
			}
		}
		c.set(0, 11, 0, Blocks.DARK_PRISMARINE);
		c.set(0, 12, 0, Blocks.SEA_LANTERN);
		// terrace gardens (only where the sea is)
		for (int x = -14; x <= 14; x++) {
			for (int z = -14; z <= 14; z++) {
				int ax = Math.abs(x);
				int az = Math.abs(z);
				if (ax > 10 || az > 10) {
					garden(c, x, 6, z, 0.35, 40);
				} else if (ax > 6 || az > 6) {
					garden(c, x, 9, z, 0.3, 41);
				} else if (ax > 2 || az > 2) {
					garden(c, x, 11, z, 0.25, 42);
				}
			}
		}
	}

	private static void facade(TempleCanvas c) {
		c.water(-1, 1, -14, 1, 3, -14); // the entrance
		c.fill(-2, 1, -15, -2, 4, -15, Blocks.DARK_PRISMARINE);
		c.fill(2, 1, -15, 2, 4, -15, Blocks.DARK_PRISMARINE);
		c.fill(-2, 4, -15, 2, 4, -15, Blocks.DARK_PRISMARINE);
		c.set(0, 5, -15, Blocks.SEA_LANTERN);
		c.fill(-2, 0, -16, 2, 0, -15, Blocks.DARK_PRISMARINE);
		for (int sx : new int[] { -4, 4 }) {
			c.fill(sx, 1, -15, sx, 2, -15, Blocks.PRISMARINE_BRICKS);
			c.set(sx, 3, -15, Blocks.SEA_LANTERN);
		}
		// a dry build (gametests, harness) has no sea outside: keep the hall's water in
		if (!c.isSea(0, 2, -16) && c.inClip(c.at(0, 2, -16))) {
			c.fill(-1, 1, -15, 1, 3, -15, Blocks.GLASS);
		}
	}

	private static void underground(TempleCanvas c) {
		// the shaft and the flooded antechamber before the outer gate
		c.fill(-2, -3, 8, 2, -1, 12, (x, y, z) -> dry(c, x, y, z));
		c.fill(-3, -8, 8, 3, -2, 13, (x, y, z) -> dry(c, x, y, z));
		c.water(-2, -7, 9, 2, -3, 12);
		c.water(-1, -2, 9, 1, 0, 11);
		c.set(-2, -3, 9, Blocks.SEA_LANTERN);
		c.set(2, -3, 9, Blocks.SEA_LANTERN);
		// the tide chamber (starts flooded; the Tide Engine runs it from here on)
		c.fill(-3, -9, 13, 3, -3, 34, (x, y, z) -> dry(c, x, y, z));
		c.fill(-2, -8, 14, 2, -8, 33, (x, y, z) -> Math.floorMod(z, 3) == 0 ? Blocks.DARK_PRISMARINE.defaultBlockState()
				: Blocks.PRISMARINE_BRICKS.defaultBlockState());
		c.water(-2, -7, 14, 2, -4, 33);
		for (int z = 15; z <= 33; z += 4) {
			c.set(0, -3, z, Blocks.SEA_LANTERN);
		}
		// spike coral pits in the floor
		c.fill(-2, -8, 18, 0, -8, 19, CoralTempleBlocks.SPIKE_CORAL);
		c.fill(0, -8, 24, 2, -8, 25, CoralTempleBlocks.SPIKE_CORAL);
		c.fill(-2, -8, 29, 2, -8, 30, CoralTempleBlocks.SPIKE_CORAL);
		// urchin traps in the walls
		c.set(-3, -6, 21, facing(CoralTempleBlocks.URCHIN_TRAP, Direction.EAST));
		c.set(3, -6, 27, facing(CoralTempleBlocks.URCHIN_TRAP, Direction.WEST));
		c.set(-3, -6, 32, facing(CoralTempleBlocks.URCHIN_TRAP, Direction.EAST));
		// gates: the outer one starts open (water), the inner one shut
		c.water(-1, -7, 13, 1, -5, 13);
		c.fill(-1, -7, 34, 1, -5, 34, CoralTempleBlocks.TIDE_GATE);
		c.set(ENGINE.getX(), ENGINE.getY(), ENGINE.getZ(), CoralTempleBlocks.TIDE_ENGINE.defaultBlockState().setValue(TideEngineBlock.FACING, Direction.SOUTH));
		// the dry corridor into the sanctum
		c.fill(-3, -9, 34, 3, -3, 39, (x, y, z) -> dry(c, x, y, z));
		c.fill(-1, -7, 34, 1, -5, 34, CoralTempleBlocks.TIDE_GATE);
		c.air(-2, -7, 35, 2, -4, 38);
		c.fill(-2, -8, 35, 2, -8, 38, Blocks.DARK_PRISMARINE);
		c.set(0, -3, 36, Blocks.SEA_LANTERN);
		c.set(3, -5, 37, facing(CoralTempleBlocks.URCHIN_TRAP, Direction.WEST));
	}

	private static void arena(TempleCanvas c) {
		c.fill(-13, -9, 39, 13, 1, 63, (x, y, z) -> y >= 1 ? outer(c, x, y, z) : dry(c, x, y, z));
		c.air(-12, -7, 40, 12, -1, 62);
		c.fill(-12, -8, 40, 12, -8, 62, (x, y, z) -> {
			int dx = Math.abs(x);
			int dz = Math.abs(z - 51);
			if (dx + dz <= 2) {
				return Blocks.SEA_LANTERN.defaultBlockState();
			}
			if (dx == dz || dx + dz == 9) {
				return Blocks.DARK_PRISMARINE.defaultBlockState();
			}
			return c.noise(x, -8, z, 6) < 0.25 ? Blocks.PRISMARINE.defaultBlockState() : Blocks.PRISMARINE_BRICKS.defaultBlockState();
		});
		c.air(-1, -7, 39, 1, -5, 39); // the doorway in
		// the mound over the sanctum, coral-crusted, with gardens where the sea is
		c.fill(-9, 2, 43, 9, 2, 59, (x, y, z) -> outer(c, x, y, z));
		c.fill(-5, 3, 47, 5, 3, 55, (x, y, z) -> outer(c, x, y, z));
		for (int x = -13; x <= 13; x++) {
			for (int z = 39; z <= 63; z++) {
				int top = (Math.abs(x) <= 5 && z >= 47 && z <= 55) ? 4 : (Math.abs(x) <= 9 && z >= 43 && z <= 59) ? 3 : 2;
				garden(c, x, top, z, 0.3, 50);
			}
		}
		// pillars
		for (int px : new int[] { -10, 10 }) {
			for (int pz : new int[] { 44, 58 }) {
				c.fill(px, -7, pz, px, -1, pz, Blocks.DARK_PRISMARINE);
				c.set(px, -4, pz, Blocks.SEA_LANTERN);
			}
		}
		// ceiling lanterns
		for (int lx : new int[] { -8, 0, 8 }) {
			for (int lz : new int[] { 43, 51, 59 }) {
				c.set(lx, -1, lz, Blocks.SEA_LANTERN);
			}
		}
		// reflecting pools in the corners (enclosed below, so they never drain)
		for (int px : new int[] { -10, 10 }) {
			for (int pz : new int[] { 41, 61 }) {
				c.water(px - 1, -8, pz - 1, px + 1, -8, pz);
				c.set(px, -8, pz, Blocks.SEA_PICKLE.defaultBlockState().setValue(SeaPickleBlock.PICKLES, 4));
			}
		}
		// the four Tide Shrines on their pedestals
		for (BlockPos s : SHRINES) {
			c.set(s.getX(), s.getY() - 1, s.getZ(), Blocks.DARK_PRISMARINE);
			c.set(s.getX(), s.getY(), s.getZ(), CoralTempleBlocks.TIDE_SHRINE);
		}
		// dead coral along the walls (dry plants, not waterlogged)
		for (int z = 41; z <= 61; z += 3) {
			for (int side : new int[] { -12, 12 }) {
				Block plant = c.noise(side, -7, z, 7) < 0.5 ? Blocks.DEAD_FIRE_CORAL : Blocks.DEAD_BRAIN_CORAL_FAN;
				c.set(side, -7, z, plant.defaultBlockState().setValue(BaseCoralPlantTypeBlock.WATERLOGGED, false));
			}
		}
	}

	private static void vaultRoom(TempleCanvas c) {
		c.fill(-4, -9, 63, 4, -3, 70, (x, y, z) -> dry(c, x, y, z));
		c.air(-3, -7, 64, 3, -4, 69);
		c.fill(-3, -8, 64, 3, -8, 69, Blocks.DARK_PRISMARINE);
		c.air(-1, -7, 63, 1, -5, 63);
		c.set(SEAL.getX(), SEAL.getY(), SEAL.getZ(), facing(CoralTempleBlocks.TIDE_SEAL, Direction.NORTH));
		c.set(-2, -7, 69, Blocks.GOLD_BLOCK);
		c.set(2, -7, 69, Blocks.GOLD_BLOCK);
		c.set(-3, -4, 66, Blocks.SEA_LANTERN);
		c.set(3, -4, 66, Blocks.SEA_LANTERN);
		c.set(0, -3, 66, Blocks.SEA_LANTERN);
	}

	private static void mobs(TempleCanvas c) {
		// the great hall
		c.cultist(TideCultist.Kind.ACOLYTE, -3, 1, -6, Direction.NORTH, 12);
		c.cultist(TideCultist.Kind.HARPOONER, 3, 1, 0, Direction.NORTH, 12);
		c.cultist(TideCultist.Kind.ACOLYTE, 0, 1, 6, Direction.NORTH, 12);
		c.guardian(-5, 2, -11, 10);
		c.guardian(5, 2, 6, 10);
		// the side shrines
		for (int side : new int[] { -1, 1 }) {
			c.cultist(TideCultist.Kind.ACOLYTE, 11 * side, 1, -6, Direction.NORTH, 8);
			c.cultist(TideCultist.Kind.HARPOONER, 10 * side, 1, 2, Direction.NORTH, 8);
		}
		// outside, over the first terrace (only in the real sea)
		if (c.isSea(-9, 7, -12)) {
			c.guardian(-9, 7, -12, 16);
		}
		if (c.isSea(9, 7, -12)) {
			c.guardian(9, 7, -12, 16);
		}
		// the sanctum corridor and the Priestess
		c.cultist(TideCultist.Kind.ACOLYTE, -1, -7, 36, Direction.NORTH, 8);
		c.cultist(TideCultist.Kind.HARPOONER, 1, -7, 37, Direction.NORTH, 8);
		c.priestess(BOSS.getX(), BOSS.getY(), BOSS.getZ(), Direction.NORTH);
	}

}
