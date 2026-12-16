package com.projecthero.mod.abyssalrig.worldgen;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.abyssalrig.RigEntityTypes;
import com.projecthero.mod.abyssalrig.RigMobs;
import com.projecthero.mod.abyssalrig.block.BallastValveBlock;
import com.projecthero.mod.abyssalrig.block.ImplosionCoreBlockEntity;
import com.projecthero.mod.abyssalrig.block.PressureDoorBlock;
import com.projecthero.mod.abyssalrig.block.PressureGaugeBlock;
import com.projecthero.mod.abyssalrig.block.RigBlocks;
import com.projecthero.mod.abyssalrig.block.RigVaultSealBlock;
import com.projecthero.mod.abyssalrig.entity.DoctorBenthosBoss;
import com.projecthero.mod.abyssalrig.entity.RigDiver;
import com.projecthero.mod.hideout.worldgen.HideoutCanvas;
import com.projecthero.mod.loot.HeroVault;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.SeaPickleBlock;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * v0.18.7: draws the <b>Abyssal Research Rig</b> on a {@link HideoutCanvas}. Local coordinates: {@code y = 0} is the
 * seabed at the start, the airlock (the way in) faces local north ({@code -z}); the fallen rig leg runs north and up
 * from there to just under the surface. The main deck's floor is {@link #DECK}.
 *
 * <table>
 * <caption>Parts</caption>
 * <tr><td>Rig leg + wreck</td><td>z -29 north</td><td>a lattice leg lying from the seabed to a broken deck and crane mast
 * near the surface, lit every few steps; swim down it</td></tr>
 * <tr><td>Airlock deck</td><td>x -7..7, z -26..-14</td><td>the moon pool (swim up into the dry deck), lockers, two divers,
 * the safety notice, pressure door A with its gauge and two ballast valves</td></tr>
 * <tr><td>Corridor + junction</td><td>z -14..6</td><td>divers, the line-B memo, pressure door B (to the reactor) and its
 * gauge</td></tr>
 * <tr><td>Specimen hall</td><td>x -24..-6, z 6..26</td><td>nine specimen tanks (a dormant mutant in each; three broken and
 * empty, their specimens loose), valve B1, the loose panel to the secret lab</td></tr>
 * <tr><td>Secret lab</td><td>x -34..-24, z 10..20</td><td>Benthos's journal, Specimen Zero, a Tier 3 Hero Vault, two Tier 3
 * barrels</td></tr>
 * <tr><td>Glass tube</td><td>x 10..23, z 1..5</td><td>the imploding corridor (strain sensor, bulkheads)</td></tr>
 * <tr><td>Labs</td><td>x 23..41, z -6..14</td><td>the dive chief and two divers, valve B2, barrels, the hatch down</td></tr>
 * <tr><td>Flooded labs</td><td>same, y 1..6</td><td>full of water: shock emitters, mutants, a diver, valve B3</td></tr>
 * <tr><td>Reactor room</td><td>x -6..20, z 6..30</td><td>the reactor core and four pillars (sonar cover), four specimen pods,
 * <b>Doctor Benthos</b>, two sealed Specimen Vaults in the back wall</td></tr>
 * </table>
 * Public positions for tests and the harness.
 */
public final class RigBuilder {
	public static final RigBuilder INSTANCE = new RigBuilder();

	public static final int DECK = 7;
	public static final int MIN_X = -35;
	public static final int MAX_X = 42;
	public static final int MIN_Z_CORE = -27;
	public static final int MAX_Z = 31;
	public static final int MIN_Y = -14;

	public static final BlockPos MOON_POOL = new BlockPos(0, DECK, -21);
	public static final BlockPos BOSS_HOME = new BlockPos(7, DECK + 1, 24);
	public static final BlockPos[] VAULTS = { new BlockPos(4, DECK + 1, 30), new BlockPos(10, DECK + 1, 30) };
	public static final BlockPos SECRET_VAULT = new BlockPos(-33, DECK + 1, 15);
	public static final BlockPos[] SECRET_HATCH = { new BlockPos(-24, DECK + 1, 14), new BlockPos(-24, DECK + 1, 15),
			new BlockPos(-24, DECK + 2, 14), new BlockPos(-24, DECK + 2, 15) };
	/** Door A (channel 0, airlock -> corridor) and door B (channel 1, junction -> reactor): the centre panel of each. */
	public static final BlockPos DOOR_A = new BlockPos(0, DECK + 2, -14);
	public static final BlockPos DOOR_B = new BlockPos(7, DECK + 2, 6);
	public static final BlockPos GAUGE_A = new BlockPos(3, DECK + 2, -14);
	public static final BlockPos GAUGE_B = new BlockPos(4, DECK + 2, 6);
	public static final BlockPos[] VALVES_A = { new BlockPos(-7, DECK + 2, -21), new BlockPos(7, DECK + 2, -18) };
	public static final BlockPos[] VALVES_B = { new BlockPos(-24, DECK + 2, 24), new BlockPos(32, DECK + 2, -6), new BlockPos(36, 3, 14) };
	public static final BlockPos STRAIN_SENSOR = new BlockPos(16, DECK, 3);
	public static final BlockPos[] SHOCK_EMITTERS = { new BlockPos(28, 2, 2), new BlockPos(35, 2, 5), new BlockPos(30, 2, 10), new BlockPos(37, 2, 11) };
	public static final BlockPos[] PODS = { new BlockPos(-3, DECK + 3, 14), new BlockPos(-3, DECK + 3, 22), new BlockPos(17, DECK + 3, 14),
			new BlockPos(17, DECK + 3, 22) };
	/** The specimen tanks' centres (the water at y DECK + 2..4). */
	public static final int[] TANK_X = { -20, -15, -10 };
	public static final int[] TANK_Z = { 11, 16, 21 };
	public static final BlockPos HATCH = new BlockPos(33, DECK, 13);

	private static final BlockState WATER = Blocks.WATER.defaultBlockState();
	private static final BlockState AIR = Blocks.AIR.defaultBlockState();

	private RigBuilder() {
	}

	/** Leg length for a start whose seabed is {@code depth} blocks under sea level. */
	public static int legLength(int depth) {
		return Math.max(8, Math.min(44, depth - 6));
	}

	public static int minZ(int leg) {
		return -29 - leg - 8;
	}

	public static int maxY(int depth) {
		return Math.max(22, depth + 5);
	}

	/** The pressure each line's gauge asks for (1..3, from the rig's seed). */
	public static int gaugeLevel(HideoutCanvas c, int channel) {
		return 1 + (int) Math.min(2, c.noise(channel * 17, 7, 991) * 3);
	}

	/** Which specimen tanks were broken (index x * 3 + z): three of the nine, from the seed. */
	public static boolean[] brokenTanks(HideoutCanvas c) {
		boolean[] out = new boolean[9];
		int[] order = { 0, 1, 2, 3, 4, 5, 6, 7, 8 };
		for (int i = 8; i > 0; i--) {
			int j = (int) (c.noise(i, 3, 551) * (i + 1));
			int t = order[i];
			order[i] = order[j];
			order[j] = t;
		}
		for (int i = 0; i < 3; i++) {
			out[order[i]] = true;
		}
		return out;
	}

	// ================================================================ build

	public void build(HideoutCanvas c, int depth) {
		int leg = legLength(depth);
		clearWater(c);
		airlock(c);
		corridor(c);
		junction(c);
		specimenHall(c);
		secretLab(c);
		tube(c);
		labs(c);
		flooded(c);
		reactor(c);
		rigLeg(c, leg, depth);
		people(c);
	}

	/** The complex's whole footprint becomes open sea (terrain bumps carved away) before the hull goes in. */
	private void clearWater(HideoutCanvas c) {
		c.fill(-35, 1, -27, 42, 18, 31, WATER);
	}

	// ---------------------------------------------------------------- palette

	private static BlockState s(Block b) {
		return b.defaultBlockState();
	}

	private BlockState hull(HideoutCanvas c, int x, int y, int z) {
		double n = c.noise(x * 7 + y, z, 31);
		if (n < 0.12) {
			return s(Blocks.CRACKED_DEEPSLATE_TILES);
		}
		return n < 0.45 ? s(Blocks.DEEPSLATE_TILES) : s(Blocks.POLISHED_DEEPSLATE);
	}

	private BlockState rib(HideoutCanvas c, int x, int z) {
		return c.noise(x, z, 77) < 0.5 ? s(Blocks.WAXED_WEATHERED_CUT_COPPER) : s(Blocks.WAXED_OXIDIZED_CUT_COPPER);
	}

	/**
	 * A hull module: walls of plating (copper ribs every 4 blocks), a concrete floor with grate strips, a smooth ceiling
	 * with sea lanterns every {@code lights} blocks, air inside.
	 */
	private void module(HideoutCanvas c, int x0, int y0, int z0, int x1, int y1, int z1, int lights) {
		for (int x = x0; x <= x1; x++) {
			for (int z = z0; z <= z1; z++) {
				boolean edge = x == x0 || x == x1 || z == z0 || z == z1;
				for (int y = y0; y <= y1; y++) {
					BlockState st;
					if (edge) {
						boolean ribHere = (x == x0 || x == x1) ? Math.floorMod(z, 4) == 0 : Math.floorMod(x, 4) == 0;
						st = ribHere ? rib(c, x, z) : hull(c, x, y, z);
						if (y == y0 + 3 && !ribHere) {
							st = s(Blocks.CYAN_TERRACOTTA); // the rig's teal service stripe
						}
					} else if (y == y0) {
						st = Math.floorMod(x, 5) == 0 ? s(Blocks.WAXED_COPPER_GRATE) : s(Blocks.GRAY_CONCRETE);
					} else if (y == y1) {
						st = (Math.floorMod(x, lights) == 0 && Math.floorMod(z, lights) == 0) ? s(Blocks.SEA_LANTERN) : s(Blocks.SMOOTH_STONE);
					} else {
						st = AIR;
					}
					c.set(x, y, z, st);
				}
			}
		}
		// the roof's outer skin and the pylons
		for (int x = x0; x <= x1; x += 6) {
			for (int z : new int[] { z0, z1 }) {
				c.footing(x, y0 - 1, z, 16, s(Blocks.WAXED_OXIDIZED_CUT_COPPER));
			}
		}
		for (int z = z0; z <= z1; z += 6) {
			for (int x : new int[] { x0, x1 }) {
				c.footing(x, y0 - 1, z, 16, s(Blocks.WAXED_OXIDIZED_CUT_COPPER));
			}
		}
		c.footing(x1, y0 - 1, z1, 16, s(Blocks.WAXED_OXIDIZED_CUT_COPPER));
	}

	private void hazard(HideoutCanvas c, int x0, int y, int z0, int x1, int z1) {
		for (int x = x0; x <= x1; x++) {
			for (int z = z0; z <= z1; z++) {
				if (x == x0 || x == x1 || z == z0 || z == z1) {
					c.set(x, y, z, (x + z) % 2 == 0 ? s(Blocks.YELLOW_CONCRETE) : s(Blocks.BLACK_CONCRETE));
				}
			}
		}
	}

	private void door(HideoutCanvas c, BlockPos centre, boolean alongX, int channel) {
		BlockState panel = RigBlocks.DOOR.defaultBlockState().setValue(PressureDoorBlock.CHANNEL, channel);
		for (int d = -1; d <= 1; d++) {
			for (int h = -1; h <= 1; h++) {
				if (alongX) {
					c.set(centre.getX() + d, centre.getY() + h, centre.getZ(), panel);
				} else {
					c.set(centre.getX(), centre.getY() + h, centre.getZ() + d, panel);
				}
			}
		}
	}

	private void gauge(HideoutCanvas c, BlockPos at, Direction facing, int channel) {
		c.set(at.getX(), at.getY(), at.getZ(), RigBlocks.GAUGE.defaultBlockState().setValue(PressureGaugeBlock.CHANNEL, channel)
				.setValue(PressureGaugeBlock.LEVEL, gaugeLevel(c, channel)).setValue(PressureGaugeBlock.FACING, facing));
	}

	private void valve(HideoutCanvas c, BlockPos at, Direction facing, int channel) {
		c.set(at.getX(), at.getY(), at.getZ(), RigBlocks.VALVE.defaultBlockState().setValue(BallastValveBlock.CHANNEL, channel)
				.setValue(BallastValveBlock.LEVEL, 0).setValue(BallastValveBlock.FACING, facing));
	}

	private void barrel(HideoutCanvas c, int x, int y, int z, int tier) {
		c.container(x, y, z, s(Blocks.BARREL).setValue(BlockStateProperties.FACING, Direction.UP), HideoutCanvas.table("chests/vault_tier" + tier));
	}

	private void lectern(HideoutCanvas c, int x, int y, int z, Direction facing, ItemStack book) {
		BlockPos at = c.at(x, y, z);
		if (!c.inClip(at)) {
			return;
		}
		c.set(x, y, z, s(Blocks.LECTERN).setValue(LecternBlock.FACING, facing).setValue(LecternBlock.HAS_BOOK, true));
		if (c.level.getBlockEntity(at) instanceof LecternBlockEntity lec) {
			lec.setBook(book);
		}
	}

	/** A book of translatable pages {@code <prefix>.p1 .. pN}. */
	public static ItemStack book(String prefix, String title, int pages) {
		List<Filterable<Component>> list = new ArrayList<>();
		for (int i = 1; i <= pages; i++) {
			list.add(Filterable.passThrough(Component.translatable(prefix + ".p" + i)));
		}
		ItemStack b = new ItemStack(Items.WRITTEN_BOOK);
		b.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough(title), "Dr. Benthos", 0, list, true));
		return b;
	}

	/** A specimen tank centred on {@code (x, z)}: pedestal, glass ring, water, cap. {@code broken}: glass smashed, drained. */
	private void tank(HideoutCanvas c, int x, int z, boolean broken, BlockState glass, int salt) {
		int y = DECK + 1;
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				c.set(x + dx, y, z + dz, dx == 0 && dz == 0 ? s(Blocks.SEA_LANTERN) : s(Blocks.WAXED_CUT_COPPER));
				c.set(x + dx, y + 4, z + dz, s(Blocks.IRON_BLOCK));
				for (int h = 1; h <= 3; h++) {
					if (dx == 0 && dz == 0) {
						c.set(x, y + h, z, broken ? AIR : WATER);
					} else if (broken && c.noise(x * 3 + dx, z * 3 + dz + h * 11, salt) < 0.55) {
						c.set(x + dx, y + h, z + dz, AIR);
					} else {
						c.set(x + dx, y + h, z + dz, glass);
					}
				}
			}
		}
		c.set(x, y + 5, z, s(Blocks.CHAIN));
	}

	// ---------------------------------------------------------------- airlock

	private void airlock(HideoutCanvas c) {
		module(c, -7, DECK, -26, 7, DECK + 6, -14, 4);
		// the moon pool: swim up through the floor into the dry deck
		c.fill(-1, DECK, -22, 1, DECK, -20, WATER);
		hazard(c, -2, DECK, -23, 2, -19);
		c.fill(-1, DECK - 1, -22, 1, DECK - 1, -20, WATER);
		// lockers and dive gear
		for (int z = -24; z <= -17; z += 2) {
			barrel(c, -6, DECK + 1, z, c.noise(-6, z, 5) < 0.5 ? 1 : 2);
		}
		for (int z = -24; z <= -20; z++) {
			c.set(6, DECK + 1, z, s(Blocks.IRON_BLOCK));
			c.set(6, DECK + 2, z, z % 2 == 0 ? s(Blocks.CHAIN) : AIR);
		}
		c.set(5, DECK + 1, -16, s(Blocks.CAULDRON));
		lectern(c, -4, DECK + 1, -16, Direction.NORTH, book("projecthero.abyssal_rig.book.safety", "Rig Safety Notice", 3));
		door(c, DOOR_A, true, 0);
		hazard(c, -2, DECK, -15, 2, -13);
		c.fill(-1, DECK, -14, 1, DECK, -14, s(Blocks.WAXED_COPPER_GRATE));
		gauge(c, GAUGE_A, Direction.NORTH, 0);
		valve(c, VALVES_A[0], Direction.EAST, 0);
		valve(c, VALVES_A[1], Direction.WEST, 0);
	}

	private void corridor(HideoutCanvas c) {
		module(c, -2, DECK, -14, 2, DECK + 4, 0, 4);
		door(c, DOOR_A, true, 0);
		c.air(-1, DECK + 1, 0, 1, DECK + 3, 0);
		for (int z = -12; z <= -2; z += 3) {
			c.set(-1, DECK + 3, z, s(Blocks.WAXED_COPPER_BULB).setValue(BlockStateProperties.LIT, true));
		}
	}

	private void junction(HideoutCanvas c) {
		module(c, -24, DECK, 0, 10, DECK + 6, 6, 4);
		c.air(-1, DECK + 1, 0, 1, DECK + 3, 0);           // from the corridor
		c.air(10, DECK + 1, 2, 10, DECK + 3, 4);          // to the glass tube
		c.air(-17, DECK + 1, 6, -15, DECK + 3, 6);        // to the specimen hall
		door(c, DOOR_B, true, 1);                          // to the reactor
		hazard(c, 5, DECK, 4, 9, 6);
		gauge(c, GAUGE_B, Direction.NORTH, 1);
		lectern(c, 2, DECK + 1, 4, Direction.NORTH, book("projecthero.abyssal_rig.book.lineb", "Pressure Line B", 3));
		for (int x = -22; x <= 8; x += 6) {
			c.set(x, DECK + 1, 1, s(Blocks.BARREL));
		}
		barrel(c, -22, DECK + 1, 5, 2);
	}

	// ---------------------------------------------------------------- specimen hall + secret lab

	private void specimenHall(HideoutCanvas c) {
		module(c, -24, DECK, 6, -6, DECK + 7, 26, 5);
		c.air(-17, DECK + 1, 6, -15, DECK + 3, 6);
		boolean[] broken = brokenTanks(c);
		for (int i = 0; i < 3; i++) {
			for (int j = 0; j < 3; j++) {
				tank(c, TANK_X[i], TANK_Z[j], broken[i * 3 + j], s(Blocks.LIGHT_BLUE_STAINED_GLASS), 61);
			}
		}
		// broken-glass litter and a workbench row along the east wall
		for (int z = 8; z <= 24; z += 4) {
			c.set(-7, DECK + 1, z, s(Blocks.SMOOTH_STONE_SLAB));
			c.set(-7, DECK + 1, z + 1, s(Blocks.BREWING_STAND));
		}
		valve(c, VALVES_B[0], Direction.EAST, 1);
		for (BlockPos h : SECRET_HATCH) {
			c.set(h.getX(), h.getY(), h.getZ(), RigBlocks.SECRET_HATCH.defaultBlockState());
		}
		lectern(c, -21, DECK + 1, 8, Direction.SOUTH, book("projecthero.abyssal_rig.book.specimens", "Specimen Log", 3));
		barrel(c, -23, DECK + 1, 25, 2);
	}

	private void secretLab(HideoutCanvas c) {
		module(c, -34, DECK, 10, -24, DECK + 6, 20, 4);
		for (BlockPos h : SECRET_HATCH) {
			c.set(h.getX(), h.getY(), h.getZ(), RigBlocks.SECRET_HATCH.defaultBlockState());
		}
		BlockPos v = SECRET_VAULT;
		BlockPos at = c.at(v.getX(), v.getY(), v.getZ());
		if (c.inClip(at)) {
			HeroVault.place(c.level, at, 3, c.dir(Direction.EAST));
		}
		barrel(c, -33, DECK + 1, 12, 3);
		barrel(c, -33, DECK + 1, 18, 3);
		c.set(-31, DECK + 1, 11, s(Blocks.BREWING_STAND));
		c.set(-30, DECK + 1, 11, s(Blocks.WATER_CAULDRON).setValue(BlockStateProperties.LEVEL_CAULDRON, 3));
		lectern(c, -28, DECK + 1, 11, Direction.SOUTH, book("projecthero.abyssal_rig.book.journal", "Private Journal", 4));
		tank(c, -29, 17, false, s(Blocks.GLASS), 63); // Specimen Zero
	}

	// ---------------------------------------------------------------- the glass tube (imploding corridor)

	private void tube(HideoutCanvas c) {
		for (int x = 10; x <= 23; x++) {
			for (int z = 1; z <= 5; z++) {
				boolean side = z == 1 || z == 5;
				c.set(x, DECK, z, side ? s(Blocks.WAXED_OXIDIZED_CUT_COPPER) : s(Blocks.WAXED_COPPER_GRATE));
				for (int y = DECK + 1; y <= DECK + 3; y++) {
					c.set(x, y, z, side ? s(Blocks.GLASS) : AIR);
				}
				c.set(x, DECK + 4, z, side ? s(Blocks.WAXED_OXIDIZED_CUT_COPPER) : s(Blocks.GLASS));
			}
			if (x % 3 == 1) { // ribs round the glass
				for (int y = DECK; y <= DECK + 4; y++) {
					c.set(x, y, 1, s(Blocks.WAXED_OXIDIZED_CUT_COPPER));
					c.set(x, y, 5, s(Blocks.WAXED_OXIDIZED_CUT_COPPER));
				}
				c.set(x, DECK + 4, 3, s(Blocks.WAXED_OXIDIZED_CUT_COPPER));
			}
		}
		for (int x : new int[] { 13, 20 }) {
			for (int z : new int[] { 1, 5 }) {
				c.footing(x, DECK - 1, z, 16, s(Blocks.WAXED_OXIDIZED_CUT_COPPER));
			}
		}
		BlockPos core = STRAIN_SENSOR;
		c.set(core.getX(), core.getY(), core.getZ(), RigBlocks.IMPLOSION_CORE.defaultBlockState());
		BlockPos at = c.at(core.getX(), core.getY(), core.getZ());
		if (c.inClip(at) && c.level.getBlockEntity(at) instanceof ImplosionCoreBlockEntity be) {
			be.configure(c.dir(Direction.EAST), 5, 6, 1, 3);
		}
		// hazard stripes at both bulkhead rows
		for (int z = 2; z <= 4; z++) {
			c.set(11, DECK, z, s(Blocks.YELLOW_CONCRETE));
			c.set(22, DECK, z, s(Blocks.YELLOW_CONCRETE));
		}
	}

	// ---------------------------------------------------------------- labs

	private void labs(HideoutCanvas c) {
		module(c, 23, DECK, -6, 41, DECK + 6, 14, 4);
		c.air(23, DECK + 1, 2, 23, DECK + 3, 4);
		valve(c, VALVES_B[1], Direction.SOUTH, 1);
		// benches with kit
		for (int x = 26; x <= 38; x += 4) {
			for (int z : new int[] { -3, 6 }) {
				c.fill(x, DECK + 1, z, x + 2, DECK + 1, z, s(Blocks.SMOOTH_QUARTZ_SLAB));
				c.set(x, DECK + 2, z, s(Blocks.BREWING_STAND));
				c.set(x + 2, DECK + 2, z, s(Blocks.BLACK_STAINED_GLASS_PANE));
			}
		}
		barrel(c, 40, DECK + 1, -5, 2);
		barrel(c, 40, DECK + 1, -4, 2);
		barrel(c, 24, DECK + 1, -5, 3);
		lectern(c, 30, DECK + 1, 11, Direction.WEST, book("projecthero.abyssal_rig.book.labs", "Lab Memo", 2));
		// the hatch down to the flooded labs (water surface at the lower ceiling, a ladder on the south wall)
		hazard(c, 31, DECK, 11, 34, 13);
		c.fill(32, DECK, 12, 33, DECK, 13, AIR);
		c.fill(32, DECK - 1, 12, 33, DECK - 1, 13, WATER);
		for (int y = 2; y <= DECK + 1; y++) {
			c.set(HATCH.getX(), y, HATCH.getZ(), s(Blocks.LADDER).setValue(LadderBlock.FACING, Direction.NORTH)
					.setValue(LadderBlock.WATERLOGGED, y <= DECK - 1));
		}
	}

	private void flooded(HideoutCanvas c) {
		int y0 = 1, y1 = DECK - 1;
		for (int x = 23; x <= 41; x++) {
			for (int z = -6; z <= 14; z++) {
				boolean edge = x == 23 || x == 41 || z == -6 || z == 14;
				for (int y = y0; y <= y1; y++) {
					if (edge || y == y0) {
						c.set(x, y, z, hull(c, x, y, z));
					} else if (y == y1) {
						if (!(x >= 32 && x <= 33 && z >= 12 && z <= 13)) {
							c.set(x, y, z, (Math.floorMod(x, 5) == 0 && Math.floorMod(z, 5) == 0) ? s(Blocks.SEA_LANTERN) : s(Blocks.SMOOTH_STONE));
						}
					} else {
						c.set(x, y, z, WATER);
					}
				}
				c.footing(x, y0 - 1, z, 12, s(Blocks.POLISHED_DEEPSLATE));
			}
		}
		for (BlockPos e : SHOCK_EMITTERS) {
			c.set(e.getX(), e.getY(), e.getZ(), RigBlocks.SHOCK_EMITTER.defaultBlockState());
		}
		valve(c, VALVES_B[2], Direction.NORTH, 1);
		// wrecked equipment and pickle lights
		for (int x = 26; x <= 38; x += 4) {
			c.set(x, 2, -3, s(Blocks.IRON_BLOCK));
			c.set(x + 1, 2, -3, s(Blocks.SMOOTH_STONE_SLAB).setValue(BlockStateProperties.WATERLOGGED, true));
		}
		for (int i = 0; i < 10; i++) {
			int x = 25 + (int) (c.noise(i, 0, 401) * 15);
			int z = -4 + (int) (c.noise(i, 1, 401) * 16);
			if (java.util.Arrays.asList(SHOCK_EMITTERS).contains(new BlockPos(x, 2, z))) {
				continue; // never over an emitter
			}
			c.set(x, 2, z, s(Blocks.SEA_PICKLE).setValue(SeaPickleBlock.PICKLES, 3).setValue(SeaPickleBlock.WATERLOGGED, true));
		}
		barrel(c, 40, 2, -5, 3);
		for (int y = 2; y <= DECK - 1; y++) {
			c.set(HATCH.getX(), y, HATCH.getZ(), s(Blocks.LADDER).setValue(LadderBlock.FACING, Direction.NORTH).setValue(LadderBlock.WATERLOGGED, true));
		}
		c.fill(32, DECK - 1, 12, 32, DECK - 1, 13, WATER);
	}

	// ---------------------------------------------------------------- reactor

	private void reactor(HideoutCanvas c) {
		module(c, -6, DECK, 6, 20, DECK + 10, 30, 4);
		door(c, DOOR_B, true, 1);
		gauge(c, GAUGE_B, Direction.NORTH, 1);
		// the core
		int cx = 7, cz = 18;
		hazard(c, cx - 3, DECK, cz - 3, cx + 3, cz + 3);
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				boolean corner = dx != 0 && dz != 0;
				c.set(cx + dx, DECK + 1, cz + dz, s(Blocks.POLISHED_DEEPSLATE));
				for (int y = DECK + 2; y <= DECK + 7; y++) {
					BlockState st = corner ? s(Blocks.IRON_BLOCK) : (dx == 0 && dz == 0 ? s(Blocks.SEA_LANTERN) : s(Blocks.LIGHT_BLUE_STAINED_GLASS));
					c.set(cx + dx, y, cz + dz, st);
				}
				c.set(cx + dx, DECK + 8, cz + dz, s(Blocks.WAXED_CUT_COPPER));
				c.set(cx + dx, DECK + 9, cz + dz, corner ? s(Blocks.CHAIN) : s(Blocks.WAXED_COPPER_GRATE));
			}
		}
		// four pillars: the cover from the sonar
		for (int px : new int[] { 0, 13 }) {
			for (int pz : new int[] { 11, 24 }) {
				for (int y = DECK + 1; y <= DECK + 9; y++) {
					BlockState st = (y - DECK) % 3 == 0 ? s(Blocks.WAXED_WEATHERED_CUT_COPPER) : s(Blocks.DEEPSLATE_BRICKS);
					c.fill(px, y, pz, px + 1, y, pz + 1, st);
				}
			}
		}
		// specimen pods (Benthos breaks them to release his mutants)
		for (BlockPos pod : PODS) {
			int x = pod.getX(), z = pod.getZ();
			for (int dx = -1; dx <= 1; dx++) {
				for (int dz = -1; dz <= 1; dz++) {
					c.set(x + dx, DECK + 1, z + dz, s(Blocks.WAXED_CUT_COPPER));
					c.set(x + dx, DECK + 5, z + dz, s(Blocks.IRON_BLOCK));
					for (int h = DECK + 2; h <= DECK + 4; h++) {
						c.set(x + dx, h, z + dz, dx == 0 && dz == 0 ? WATER : s(Blocks.LIGHT_BLUE_STAINED_GLASS));
					}
				}
			}
		}
		// the Specimen Vaults in the back wall
		for (BlockPos v : VAULTS) {
			c.set(v.getX(), v.getY(), v.getZ(), RigBlocks.VAULT_SEAL.defaultBlockState().setValue(RigVaultSealBlock.FACING, Direction.NORTH));
			c.set(v.getX(), v.getY() + 1, v.getZ(), s(Blocks.SEA_LANTERN));
			c.set(v.getX() - 1, v.getY(), v.getZ(), s(Blocks.IRON_BLOCK));
			c.set(v.getX() + 1, v.getY(), v.getZ(), s(Blocks.IRON_BLOCK));
		}
		hazard(c, 2, DECK, 27, 12, 29);
	}

	// ---------------------------------------------------------------- the fallen rig leg

	private void rigLeg(HideoutCanvas c, int leg, int depth) {
		for (int i = 0; i < leg; i++) {
			int y = 1 + i;
			int z = -29 - i;
			for (int dx : new int[] { -2, 2 }) {
				for (int dz : new int[] { -2, 2 }) {
					c.set(dx, y, z + dz, i % 5 == 0 ? s(Blocks.WAXED_EXPOSED_CUT_COPPER) : rib(c, dx, z + dz));
				}
			}
			if (i % 4 == 0) { // a brace ring
				for (int d = -2; d <= 2; d++) {
					c.set(d, y, z - 2, s(Blocks.WAXED_WEATHERED_CUT_COPPER));
					c.set(d, y, z + 2, s(Blocks.WAXED_WEATHERED_CUT_COPPER));
					c.set(-2, y, z + d, s(Blocks.WAXED_WEATHERED_CUT_COPPER));
					c.set(2, y, z + d, s(Blocks.WAXED_WEATHERED_CUT_COPPER));
				}
				c.set(2, y + 1, z - 2, s(Blocks.SEA_LANTERN));
				c.set(-2, y + 1, z + 2, s(Blocks.SEA_LANTERN));
			}
		}
		for (int dx : new int[] { -2, 2 }) {
			for (int dz : new int[] { -2, 2 }) {
				c.footing(dx, 0, -29 + dz, 10, s(Blocks.WAXED_OXIDIZED_CUT_COPPER));
			}
		}
		// the wrecked deck at the top and its crane mast
		int top = leg + 1;
		int tz = -29 - leg;
		for (int x = -5; x <= 5; x++) {
			for (int z = tz - 5; z <= tz + 5; z++) {
				if (c.noise(x, z, 211) > 0.28) {
					c.set(x, top, z, c.noise(x, z, 213) < 0.5 ? s(Blocks.WAXED_EXPOSED_CUT_COPPER) : s(Blocks.WAXED_WEATHERED_CUT_COPPER));
				}
			}
		}
		int mastTop = Math.min(depth + 3, top + 14);
		for (int y = top + 1; y <= mastTop; y++) {
			c.set(3, y, tz, y >= depth ? s(Blocks.IRON_BLOCK) : s(Blocks.WAXED_OXIDIZED_CUT_COPPER));
		}
		c.set(3, mastTop + 1, tz, s(Blocks.SEA_LANTERN));
		c.set(3, mastTop + 2, tz, s(Blocks.LIGHTNING_ROD));
		for (int x = 4; x <= 8; x++) { // the crane jib
			c.set(x, mastTop - 1, tz, s(Blocks.WAXED_OXIDIZED_CUT_COPPER));
		}
	}

	// ---------------------------------------------------------------- people

	private void people(HideoutCanvas c) {
		diver(c, -3, DECK + 1, -17, Direction.NORTH, RigDiver.Kind.KNIFE, 6);
		diver(c, 4, DECK + 1, -24, Direction.SOUTH, RigDiver.Kind.HARPOON, 5);
		diver(c, 0, DECK + 1, -6, Direction.NORTH, RigDiver.Kind.KNIFE, 6);
		diver(c, -10, DECK + 1, 3, Direction.EAST, RigDiver.Kind.HARPOON, 8);
		diver(c, 6, DECK + 1, 2, Direction.WEST, RigDiver.Kind.KNIFE, 8);
		diver(c, -9, DECK + 1, 24, Direction.WEST, RigDiver.Kind.HARPOON, 8);
		diver(c, 36, DECK + 1, 1, Direction.WEST, RigDiver.Kind.CHIEF, 10);
		diver(c, 28, DECK + 1, 9, Direction.WEST, RigDiver.Kind.KNIFE, 8);
		diver(c, 38, DECK + 1, 10, Direction.NORTH, RigDiver.Kind.HARPOON, 8);
		diver(c, 25, 2, 10, Direction.EAST, RigDiver.Kind.HARPOON, 8);
		diver(c, 2, DECK + 1, 9, Direction.SOUTH, RigDiver.Kind.KNIFE, 8);
		diver(c, 12, DECK + 1, 9, Direction.SOUTH, RigDiver.Kind.HARPOON, 8);
		diver(c, -4, 3, -36, Direction.SOUTH, RigDiver.Kind.HARPOON, 10); // by the foot of the leg
		// specimens: one asleep in every intact tank, the broken tanks' ones loose
		boolean[] broken = brokenTanks(c);
		for (int i = 0; i < 3; i++) {
			for (int j = 0; j < 3; j++) {
				int x = TANK_X[i], z = TANK_Z[j];
				boolean eel = c.noise(x, z, 17) < 0.5;
				if (broken[i * 3 + j]) {
					mutant(c, x + 2, DECK + 1, z, eel, false);
				} else {
					mutant(c, x, DECK + 2, z, eel, true);
				}
			}
		}
		mutant(c, -29, DECK + 2, 17, true, true); // Specimen Zero
		mutant(c, 27, 2, -2, false, false);
		mutant(c, 34, 2, 6, true, false);
		mutant(c, 39, 2, 0, true, false);
		mutant(c, 6, 2, -33, false, false);
		mutant(c, -6, 2, -40, true, false);
		boss(c);
	}

	private void diver(HideoutCanvas c, int x, int y, int z, Direction facing, RigDiver.Kind kind, int leash) {
		BlockPos p = c.at(x, y, z);
		if (c.inClip(p)) {
			RigMobs.diver(c.level, p, c.yaw(facing), kind, leash);
		}
	}

	private void mutant(HideoutCanvas c, int x, int y, int z, boolean eel, boolean dormant) {
		BlockPos p = c.at(x, y, z);
		if (c.inClip(p)) {
			RigMobs.mutant(c.level, p, c.yaw(Direction.NORTH), eel, dormant, dormant ? 2 : 10);
		}
	}

	private void boss(HideoutCanvas c) {
		BlockPos p = c.at(BOSS_HOME.getX(), BOSS_HOME.getY(), BOSS_HOME.getZ());
		if (!c.inClip(p)) {
			return;
		}
		var server = c.level.getLevel();
		DoctorBenthosBoss boss = RigEntityTypes.DOCTOR_BENTHOS.create(server);
		if (boss == null) {
			return;
		}
		float yaw = c.yaw(Direction.NORTH);
		boss.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, yaw, 0f);
		boss.setYHeadRot(yaw);
		boss.setYBodyRot(yaw);
		boss.finalizeSpawn(c.level, c.level.getCurrentDifficultyAt(p), MobSpawnType.STRUCTURE, null);
		boss.setHome(p);
		List<BlockPos> pods = new ArrayList<>();
		for (BlockPos pod : PODS) {
			pods.add(c.at(pod.getX(), pod.getY(), pod.getZ()));
		}
		boss.setPods(pods);
		boss.addTag(RigMobs.TAG);
		c.level.addFreshEntityWithPassengers(boss);
	}
}
