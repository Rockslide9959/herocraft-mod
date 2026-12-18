package com.projecthero.mod.atlantis.worldgen;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.atlantis.AtlantisEntityTypes;
import com.projecthero.mod.atlantis.block.AtlanteanGateBlock;
import com.projecthero.mod.atlantis.block.AtlantisBlocks;
import com.projecthero.mod.atlantis.block.FloodSluiceBlockEntity;
import com.projecthero.mod.atlantis.block.MaelstromHeartBlockEntity;
import com.projecthero.mod.atlantis.block.TideValveBlock;
import com.projecthero.mod.atlantis.entity.AtlanteanSoldier;
import com.projecthero.mod.loot.HeroVault;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Guardian;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.KelpBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.SeaPickleBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * v0.18.7: draws the whole <b>Sunken Atlantean City</b> on an {@link AtlantisCanvas} (local coordinates: the gate faces local
 * north, {@code y = 0} is where you stand on the city floor; the floor itself is {@code y = -1}). A walled disc of radius
 * {@link #CITY_R} in three layers:
 * <ol>
 * <li><b>The lower city</b> (stand y 0, r 24..40): the city wall with its <b>gatehouse</b> (an air chamber that is a
 * flooding trap: iron doors, pressure tiles, a sluice), four avenues, flooded streets of ruined houses, three <b>watchtowers</b>
 * (one standing, two collapsed) with a <b>Tide Carving</b> at each foot, four glass <b>air domes</b> (Breath Coral; the
 * south-east one is a flooding trap baited with a chest), coral, kelp, sea pickles, Sentry Eyes on the towers.</li>
 * <li><b>The terrace</b> (stand y 4, r < 23.5, four ramps): the <b>Hall of Tides</b> north (three Tide Valves, the
 * Tidekeeper's lectern, the Tide Captain, the tides floodgate into the palace), the coral-grown <b>West Hall</b> (the hidden
 * Sounding Conch; the <b>secret treasury</b> under its floor) and <b>East Hall</b> (soldiers, Sentry Eyes, a Tier 3 cache).</li>
 * <li><b>The palace</b> (r < 12.5): a flooded dome of prismarine, quartz ribs and sea glass over a mosaic arena, two glass
 * <b>air bells</b>, the drowned throne; behind the throne the vault floodgate and the <b>treasury annex</b>
 * with three sealed Atlantean Vaults.</li>
 * </ol>
 * v0.18.7 Charybdis rework: south of the city wall, through a gap and along a causeway, <b>the Maw</b> -- the open basin where four
 * Abyssal Chanters at four Tide Altars call <b>Charybdis</b> up out of the pit ({@code MaelstromHeartBlockEntity}).
 */
public final class AtlantisBuilder {
	public static final AtlantisBuilder INSTANCE = new AtlantisBuilder();

	public final int minX = -44;
	public final int maxX = 44;
	public final int minY = -52;
	public final int maxY = 22;
	public final int minZ = -44;
	/** v0.18.7 Charybdis rework: the Maw reaches {@link #MAW_Z} + {@link #MAW_OUTER} south (within 8 chunks of the start). */
	public final int maxZ = 133;

	public static final int CITY_R = 42;
	public static final int WALL_R = 40;
	public static final int TERRACE_R = 23;
	public static final int PALACE_R = 12;
	/** Stand heights: the lower city and the terrace / palace floor. */
	public static final int S0 = 0;
	public static final int S1 = 4;
	public static final int WATER_TOP = 21;

	/** The palace's throne pit: no longer Charybdis's lair but still the city's anchor (its cleared record, the vault gate, the seals). */
	public static final BlockPos BOSS_HOME = new BlockPos(0, 7, 0);
	/**
	 * v0.18.7 Charybdis rework: <b>the Maw</b>, an open basin south of the city wall: centre z {@link #MAW_Z}, open water out to
	 * {@link #MAW_R}, a cliff down to the floor (stand y {@link #MAW_FLOOR}), a pit of radius {@link #PIT_R} in the middle down to
	 * the {@link #HEART}; a ledge ring {@link #MAW_R}..{@link #MAW_LEDGE} at street level with the four {@link #ALTARS}, a broken
	 * parapet to {@link #MAW_OUTER}. A causeway through a gap in the south wall joins it to the city.
	 */
	public static final int MAW_Z = 90;
	public static final int MAW_R = 38;
	public static final int MAW_LEDGE = 42;
	public static final int MAW_OUTER = 43;
	public static final int MAW_FLOOR = -32;
	public static final int PIT_R = 8;
	public static final BlockPos HEART = new BlockPos(0, -50, MAW_Z);
	/** Where the basin floor's centre is (the ritual's whirlpool, her leash). */
	public static final BlockPos MAW_CENTRE = new BlockPos(0, MAW_FLOOR, MAW_Z);
	/** The four Tide Altars on the ledge (north, east, south, west of the pit); a chanter stands on each. */
	public static final BlockPos[] ALTARS = { new BlockPos(0, 0, MAW_Z - 40), new BlockPos(40, 0, MAW_Z), new BlockPos(0, 0, MAW_Z + 40),
			new BlockPos(-40, 0, MAW_Z) };
	public static final Direction[] ALTAR_FACING = { Direction.SOUTH, Direction.WEST, Direction.NORTH, Direction.EAST };
	/** The soldiers guarding the causeway into the Maw. */
	public static final int[][] MAW_GUARDS = { { -4, 0, 46 }, { 4, 0, 46 } };
	public static final BlockPos[] VALVES = { new BlockPos(-4, 5, -17), new BlockPos(0, 5, -17), new BlockPos(4, 5, -17) };
	/** The watchtowers' centres (x, z) and heights, and where each carving sits (index = valve index). */
	public static final int[][] TOWERS = { { -32, -8, 18 }, { 8, 32, 7 }, { 32, 8, 11 } };
	public static final BlockPos[] CARVINGS = { new BlockPos(-29, 1, -8), new BlockPos(8, 1, 29), new BlockPos(29, 1, 8) };
	public static final Direction[] CARVING_FACING = { Direction.EAST, Direction.NORTH, Direction.WEST };
	public static final BlockPos TIDES_GATE = new BlockPos(0, 5, -12);
	public static final BlockPos VAULT_GATE = new BlockPos(0, 5, 12);
	public static final BlockPos SECRET_GATE = new BlockPos(-17, 3, -3);
	public static final BlockPos CONCH = new BlockPos(-19, 4, 6);
	public static final BlockPos[] VAULTS = { new BlockPos(-3, 4, 18), new BlockPos(0, 4, 18), new BlockPos(3, 4, 18) };
	public static final BlockPos TREASURY_VAULT = new BlockPos(-16, 0, 0);
	public static final BlockPos LECTERN = new BlockPos(0, 4, -20);
	/** The four air domes (x, z); index 3 (south-east) is a flooding trap. */
	public static final int[][] DOMES = { { -25, -25 }, { 25, -25 }, { -25, 25 }, { 25, 25 } };
	public static final int DOME_R = 5;
	public static final int TRAP_DOME = 3;
	/** The palace's two air bells (x, z), radius 3. */
	public static final int[][] BELLS = { { -6, 4 }, { 6, 4 } };
	public static final BlockPos GATE_SLUICE = new BlockPos(0, 6, -39);
	public static final BlockPos[] SENTRY_EYES = { new BlockPos(-29, 6, -8), new BlockPos(8, 6, 29), new BlockPos(29, 6, 8),
			new BlockPos(0, 9, -13), new BlockPos(20, 8, -5), new BlockPos(20, 8, 5), new BlockPos(-6, 9, -35) };
	/** Soldiers (x, y, z); the first is the Tide Captain. */
	public static final int[][] SOLDIERS = { { 0, 4, -15 }, { -4, 4, -20 }, { 4, 4, -20 }, { -2, 0, -30 }, { 2, 0, -31 }, { -31, 0, 2 },
			{ 31, 0, -2 }, { 2, 0, 31 }, { -2, 0, 36 }, { -36, 0, -1 }, { 36, 0, 1 }, { 1, 0, 34 }, { -16, 4, -5 }, { -17, 4, 4 }, { 16, 4, -4 },
			{ 17, 4, 4 }, { 16, 4, 0 } };
	public static final int[][] GUARDIANS = { { -28, 9, 10 }, { 28, 9, -12 }, { -12, 9, 28 }, { 14, 9, -30 } };

	private AtlantisBuilder() {
	}

	static ResourceKey<LootTable> table(String id) {
		return ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.parse(id));
	}

	public static final ResourceKey<LootTable> RUIN_SMALL = table("minecraft:chests/underwater_ruin_small");
	public static final ResourceKey<LootTable> RUIN_BIG = table("minecraft:chests/underwater_ruin_big");
	public static final ResourceKey<LootTable> TREASURY = ResourceKey.create(Registries.LOOT_TABLE, ProjectHeroMod.id("chests/atlantis_treasury"));
	public static final ResourceKey<LootTable> TIER3 = ResourceKey.create(Registries.LOOT_TABLE, ProjectHeroMod.id("chests/vault_tier3"));

	// ---------------------------------------------------------------- the seeded lock

	/** The setting (0-3) each valve needs: carved at its tower's foot. */
	public static int[] targets(AtlantisCanvas c) {
		int[] t = new int[3];
		for (int i = 0; i < 3; i++) {
			t[i] = (int) (c.noise(i, 0, 1700 + i) * 4) & 3;
		}
		return t;
	}

	/** The setting each valve starts on: never its target. */
	public static int[] starts(AtlantisCanvas c) {
		int[] t = targets(c);
		int[] s = new int[3];
		for (int i = 0; i < 3; i++) {
			s[i] = (t[i] + 1 + ((int) (c.noise(i, 0, 1800 + i) * 3) % 3)) & 3;
		}
		return s;
	}

	// ---------------------------------------------------------------- palette

	private static BlockState wall(AtlantisCanvas c, int x, int y, int z) {
		double n = c.noise(x, y, z, 11);
		return n < 0.55 ? Blocks.PRISMARINE_BRICKS.defaultBlockState() : n < 0.85 ? Blocks.PRISMARINE.defaultBlockState() : Blocks.DARK_PRISMARINE.defaultBlockState();
	}

	private static BlockState marble(AtlantisCanvas c, int x, int y, int z) {
		double n = c.noise(x, y, z, 12);
		return n < 0.5 ? Blocks.QUARTZ_BRICKS.defaultBlockState() : n < 0.85 ? Blocks.SMOOTH_QUARTZ.defaultBlockState() : Blocks.CALCITE.defaultBlockState();
	}

	private static BlockState floor(AtlantisCanvas c, int x, int z) {
		double n = c.noise(x, z, 13);
		if ((Math.floorMod(x, 6) == 0) != (Math.floorMod(z, 6) == 0) && n < 0.8) {
			return Blocks.DARK_PRISMARINE.defaultBlockState();
		}
		return n < 0.6 ? Blocks.PRISMARINE_BRICKS.defaultBlockState() : n < 0.92 ? Blocks.PRISMARINE.defaultBlockState() : Blocks.SAND.defaultBlockState();
	}

	private static final Block[] CORAL_BLOCKS = { Blocks.TUBE_CORAL_BLOCK, Blocks.BRAIN_CORAL_BLOCK, Blocks.BUBBLE_CORAL_BLOCK, Blocks.FIRE_CORAL_BLOCK,
			Blocks.HORN_CORAL_BLOCK };
	private static final Block[] CORAL_PLANTS = { Blocks.TUBE_CORAL, Blocks.BRAIN_CORAL, Blocks.BUBBLE_CORAL, Blocks.FIRE_CORAL, Blocks.HORN_CORAL,
			Blocks.TUBE_CORAL_FAN, Blocks.BRAIN_CORAL_FAN, Blocks.BUBBLE_CORAL_FAN, Blocks.FIRE_CORAL_FAN, Blocks.HORN_CORAL_FAN };

	private static double r(int x, int z) {
		return Math.sqrt(x * x + z * z);
	}

	private static double r(int x, int z, int cx, int cz) {
		return r(x - cx, z - cz);
	}

	// ---------------------------------------------------------------- build

	public void build(AtlantisCanvas c) {
		groundwork(c);
		cityWall(c);
		gatehouse(c);
		houses(c);
		for (int i = 0; i < TOWERS.length; i++) {
			tower(c, i);
		}
		for (int i = 0; i < DOMES.length; i++) {
			dome(c, i);
		}
		terrace(c);
		palace(c);
		hallOfTides(c); // after the palace: its passage cuts through the palace wall
		westHall(c);
		eastHall(c);
		decorate(c);
		maw(c);
		people(c);
	}

	/** The seabed cleared and flooded over the whole city, the paved floor and its footing, the avenues. */
	private void groundwork(AtlantisCanvas c) {
		c.fill(-CITY_R - 1, S0, -CITY_R - 1, CITY_R + 1, WATER_TOP, CITY_R + 1, a -> r(a[0], a[2]) <= CITY_R + 1.0 ? AtlantisCanvas.WATER : null);
		BlockState foot = Blocks.DARK_PRISMARINE.defaultBlockState();
		for (int x = -CITY_R; x <= CITY_R; x++) {
			for (int z = -CITY_R; z <= CITY_R; z++) {
				if (r(x, z) > CITY_R + 0.5 || !c.touches(x, -1, z, x, -1, z)) {
					continue;
				}
				boolean avenue = (Math.abs(x) <= 2 || Math.abs(z) <= 2) && r(x, z) > TERRACE_R;
				BlockState f = avenue ? (Math.floorMod(x + z, 6) == 0 && (x == 0 || z == 0) ? Blocks.SEA_LANTERN.defaultBlockState()
						: Blocks.DARK_PRISMARINE.defaultBlockState()) : floor(c, x, z);
				c.set(x, -1, z, f);
				c.footing(x, -2, z, 10, foot);
			}
		}
	}

	/** The ring wall (r 40..41.5, 7 high with crenels), breached here and there; open for the gatehouse. */
	private void cityWall(AtlantisCanvas c) {
		for (int x = -CITY_R; x <= CITY_R; x++) {
			for (int z = -CITY_R; z <= CITY_R; z++) {
				double rr = r(x, z);
				if (rr < WALL_R || rr >= WALL_R + 1.5 || (Math.abs(x) <= 8 && z < 0) || (Math.abs(x) <= 5 && z > 0)) {
					continue;
				}
				double breach = c.noise(x / 4, z / 4, 21);
				int top = breach < 0.18 ? (int) (breach * 12) : 6;
				for (int y = S0; y <= top; y++) {
					c.set(x, y, z, wall(c, x, y, z));
				}
				if (top == 6 && Math.floorMod(x + z, 2) == 0) {
					c.set(x, 7, z, Blocks.PRISMARINE_BRICKS.defaultBlockState());
				}
				if (top == 6 && Math.floorMod(x * 7 + z * 3, 11) == 0) {
					c.set(x, 5, z, Blocks.SEA_LANTERN.defaultBlockState());
				}
			}
		}
	}

	/**
	 * The gatehouse (x -4..4, z -43..-35): an air chamber between two open iron doors with pressure tiles in the floor and a
	 * sluice in the ceiling -- the Gate Lock flooding trap. Flanked by two solid gate towers.
	 */
	private void gatehouse(AtlantisCanvas c) {
		for (int side : new int[] { -1, 1 }) {
			int x0 = side * 5;
			int x1 = side * 9;
			c.fill(x0, S0, -44, x1, 10, -35, a -> wall(c, a[0], a[1], a[2]));
			c.fill(x0, 11, -44, x1, 11, -35, a -> Math.floorMod(a[0] + a[2], 2) == 0 ? Blocks.PRISMARINE_BRICKS.defaultBlockState() : null);
			c.set(side * 7, 8, -45 + 1, Blocks.SEA_LANTERN.defaultBlockState());
			c.set(side * 7, 8, -34, Blocks.SEA_LANTERN.defaultBlockState());
		}
		// the shell and the chamber
		c.fill(-4, -1, -43, 4, 7, -35, a -> wall(c, a[0], a[1], a[2]));
		c.air(-3, 0, -42, 3, 5, -36);
		c.fill(-3, -1, -42, 3, -1, -36, Blocks.PRISMARINE_BRICKS);
		c.fill(-1, -1, -41, 1, -1, -37, AtlantisBlocks.FLOOD_TRIGGER);
		c.fill(-4, 3, -42, -4, 4, -36, a -> Math.floorMod(a[2], 3) == 0 ? Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState() : null);
		c.fill(4, 3, -42, 4, 4, -36, a -> Math.floorMod(a[2], 3) == 0 ? Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState() : null);
		c.set(-3, 5, -39, Blocks.SEA_LANTERN.defaultBlockState());
		c.set(3, 5, -39, Blocks.SEA_LANTERN.defaultBlockState());
		c.set(-3, 0, -36, AtlantisBlocks.BREATH_CORAL.defaultBlockState());
		ironDoor(c, 0, 0, -43, Direction.NORTH);
		ironDoor(c, 0, 0, -35, Direction.SOUTH);
		c.set(GATE_SLUICE.getX(), GATE_SLUICE.getY(), GATE_SLUICE.getZ(), AtlantisBlocks.FLOOD_SLUICE.defaultBlockState());
		sluiceRoom(c, GATE_SLUICE, new BlockPos(-3, 0, -42), new BlockPos(3, 5, -36));
		// the arch over the outer door
		c.fill(-2, 6, -44, 2, 6, -44, Blocks.CHISELED_QUARTZ_BLOCK);
		c.set(0, 7, -44, Blocks.SEA_LANTERN.defaultBlockState());
		// the street in: open water from the inner door to the terrace ramp
		c.water(-2, S0, -34, 2, 3, -28);
	}

	private void ironDoor(AtlantisCanvas c, int x, int y, int z, Direction facing) {
		BlockState d = Blocks.IRON_DOOR.defaultBlockState().setValue(DoorBlock.FACING, facing).setValue(DoorBlock.OPEN, true);
		c.set(x, y, z, d.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
		c.set(x, y + 1, z, d.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
	}

	private void woodDoor(AtlantisCanvas c, int x, int y, int z, Direction facing) {
		BlockState d = Blocks.WARPED_DOOR.defaultBlockState().setValue(DoorBlock.FACING, facing).setValue(DoorBlock.OPEN, false);
		c.set(x, y, z, d.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
		c.set(x, y + 1, z, d.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
	}

	/** Points the sluice at local {@code sluice} at its room (local corners, inclusive). */
	private void sluiceRoom(AtlantisCanvas c, BlockPos sluice, BlockPos a, BlockPos b) {
		BlockPos at = c.at(sluice);
		if (!c.clip.isInside(at) || !(c.level.getBlockEntity(at) instanceof FloodSluiceBlockEntity be)) {
			return;
		}
		be.setRoom(c.at(a).subtract(at), c.at(b).subtract(at));
	}

	/** Ruined houses on a loose grid through the lower city, kept off the avenues, towers, domes and the gatehouse. */
	private void houses(AtlantisCanvas c) {
		for (int gx = -36; gx <= 36; gx += 12) {
			for (int gz = -36; gz <= 36; gz += 12) {
				int cx = gx + (int) (c.noise(gx, gz, 31) * 5) - 2;
				int cz = gz + (int) (c.noise(gx, gz, 32) * 5) - 2;
				int hw = 2 + (int) (c.noise(gx, gz, 33) * 2);
				int hd = 2 + (int) (c.noise(gx, gz, 34) * 2);
				double rr = r(cx, cz);
				if (rr < TERRACE_R + 5 || rr > WALL_R - 5 || Math.abs(cx) <= hw + 4 || Math.abs(cz) <= hd + 4) {
					continue;
				}
				if (Math.abs(cx) < 12 && cz < -28) {
					continue;
				}
				boolean clear = true;
				for (int[] d : DOMES) {
					clear &= r(cx, cz, d[0], d[1]) > DOME_R + 4 + Math.max(hw, hd);
				}
				for (int[] t : TOWERS) {
					clear &= r(cx, cz, t[0], t[1]) > 4 + 3 + Math.max(hw, hd);
				}
				if (!clear) {
					continue;
				}
				house(c, cx, cz, hw, hd, gx * 31 + gz);
			}
		}
	}

	private void house(AtlantisCanvas c, int cx, int cz, int hw, int hd, int salt) {
		int h = 4 + (int) (c.noise(cx, cz, 35) * 3);
		int x0 = cx - hw;
		int x1 = cx + hw;
		int z0 = cz - hd;
		int z1 = cz + hd;
		c.fill(x0, -1, z0, x1, -1, z1, Blocks.DARK_PRISMARINE);
		c.walls(x0, S0, z0, x1, h, z1, a -> {
			double crumble = c.noise(a[0], a[1], a[2], 36);
			if (a[1] > 2 && crumble < 0.12 + (a[1] - 2) * 0.08) {
				return AtlantisCanvas.WATER; // the top courses fallen away
			}
			boolean corner = (a[0] == x0 || a[0] == x1) && (a[2] == z0 || a[2] == z1);
			return corner ? Blocks.QUARTZ_PILLAR.defaultBlockState() : wall(c, a[0], a[1], a[2]);
		});
		// windows
		for (int y = 1; y <= 2; y++) {
			c.set(cx, y, z0, Blocks.WATER.defaultBlockState());
			c.set(cx, y, z1, Blocks.WATER.defaultBlockState());
		}
		// a doorway toward the nearest avenue
		boolean alongX = Math.abs(cz) < Math.abs(cx);
		if (alongX) {
			int dx = cx > 0 ? x0 : x1;
			c.water(dx, S0, cz, dx, 1, cz);
		} else {
			int dz = cz > 0 ? z0 : z1;
			c.water(cx, S0, dz, cx, 1, dz);
		}
		// the roof: slabs, half of it fallen in
		c.fill(x0, h + 1, z0, x1, h + 1, z1, a -> c.noise(a[0], a[2], 37 + salt) < 0.55
				? Blocks.PRISMARINE_BRICK_SLAB.defaultBlockState().setValue(SlabBlock.WATERLOGGED, true) : null);
		// rubble and a chest inside sometimes
		if (c.noise(cx, cz, 38) < 0.35) {
			c.container(cx, S0, cz + hd - 1, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH), RUIN_SMALL, true);
		}
		if (c.noise(cx, cz, 39) < 0.5) {
			c.wet(cx - hw + 1, S0, cz - hd + 1, Blocks.PRISMARINE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST));
		}
	}

	/** A watchtower (r 3.5, hollow) with its Tide Carving at the foot facing the centre; two of the three have collapsed. */
	private void tower(AtlantisCanvas c, int i) {
		int tx = TOWERS[i][0];
		int tz = TOWERS[i][1];
		int h = TOWERS[i][2];
		c.fill(tx - 4, -1, tz - 4, tx + 4, -1, tz + 4, a -> r(a[0], a[2], tx, tz) < 4.5 ? Blocks.DARK_PRISMARINE.defaultBlockState() : null);
		c.fill(tx - 4, S0, tz - 4, tx + 4, h, tz + 4, a -> {
			double rr = r(a[0], a[2], tx, tz);
			if (rr >= 3.5 || rr < 2.5) {
				return null;
			}
			if (a[1] > h - 3 && c.noise(a[0], a[1], a[2], 41) < 0.35) {
				return null; // a ragged broken top
			}
			if (a[1] % 5 == 4) {
				return Blocks.CHISELED_QUARTZ_BLOCK.defaultBlockState();
			}
			return a[1] % 5 == 2 && c.noise(a[0], a[1], a[2], 42) < 0.3 ? Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState() : wall(c, a[0], a[1], a[2]);
		});
		// the doorway on the far side
		Direction toward = CARVING_FACING[i];
		Direction away = toward.getOpposite();
		int ox = tx + away.getStepX() * 3;
		int oz = tz + away.getStepZ() * 3;
		c.water(ox, S0, oz, ox, 1, oz);
		if (h >= 16) {
			// the standing tower's crown: a ring of quartz and a sea lantern beacon
			c.fill(tx - 4, h + 1, tz - 4, tx + 4, h + 1, tz + 4, a -> {
				double rr = r(a[0], a[2], tx, tz);
				return rr < 4.5 && rr >= 2.5 && Math.floorMod(a[0] + a[2], 2) == 0 ? Blocks.QUARTZ_BRICKS.defaultBlockState() : null;
			});
			c.set(tx, h - 1, tz, Blocks.SEA_LANTERN.defaultBlockState());
		} else {
			// the fallen top lies across the street: a broken hollow drum
			int dirX = i == 1 ? 1 : 0;
			int dirZ = i == 1 ? 0 : 1;
			int len = 18 - h;
			for (int k = 0; k < len; k++) {
				int sx = tx + dirX * (5 + k);
				int sz = tz + dirZ * (5 + k);
				for (int u = -3; u <= 3; u++) {
					for (int y = 0; y <= 5; y++) {
						double rr = Math.sqrt(u * u + (y - 2.5) * (y - 2.5));
						if (rr < 2.5 && rr >= 1.5 && c.noise(sx, y, sz + u, 43) > 0.15) {
							int px = dirX == 1 ? sx : sx + u;
							int pz = dirX == 1 ? sz + u : sz;
							if (r(px, pz) < WALL_R - 1 && r(px, pz) > TERRACE_R + 1) {
								c.set(px, y, pz, k % 5 == 4 ? Blocks.CHISELED_QUARTZ_BLOCK.defaultBlockState() : wall(c, px, y, pz));
							}
						}
					}
				}
			}
		}
		// the carving and the light over it
		BlockPos cv = CARVINGS[i];
		int target = targets(c)[i];
		c.set(cv.getX(), cv.getY(), cv.getZ(), AtlantisBlocks.TIDE_CARVING.defaultBlockState().setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING, toward)
				.setValue(TideValveBlock.INDEX, i).setValue(TideValveBlock.SETTING, target));
		c.set(cv.getX(), cv.getY() + 2, cv.getZ(), Blocks.SEA_LANTERN.defaultBlockState());
		c.set(cv.getX(), cv.getY() - 1, cv.getZ(), Blocks.CHISELED_QUARTZ_BLOCK.defaultBlockState());
	}

	/** A glass air dome (interior r < 4.5 from the floor up), a warped door toward the nearest avenue, Breath Coral, a chest. */
	private void dome(AtlantisCanvas c, int i) {
		int cx = DOMES[i][0];
		int cz = DOMES[i][1];
		int sx = Integer.signum(cx);
		c.fill(cx - 6, -1, cz - 6, cx + 6, -1, cz + 6, a -> r(a[0], a[2], cx, cz) < 6.0 ? Blocks.PRISMARINE_BRICKS.defaultBlockState() : null);
		c.fill(cx - 6, S0, cz - 6, cx + 6, S0 + 6, cz + 6, a -> {
			int dy = a[1] - S0;
			double rr = Math.sqrt((a[0] - cx) * (a[0] - cx) + dy * dy + (a[2] - cz) * (a[2] - cz));
			if (rr < DOME_R - 0.5) {
				return AtlantisCanvas.AIR;
			}
			if (rr < DOME_R + 0.5) {
				return dy == 0 ? Blocks.DARK_PRISMARINE.defaultBlockState() : Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState();
			}
			return null;
		});
		int dx = cx - sx * DOME_R;
		woodDoor(c, dx, S0, cz, sx > 0 ? Direction.WEST : Direction.EAST);
		c.set(cx + sx * 3, S0, cz, AtlantisBlocks.BREATH_CORAL.defaultBlockState());
		c.set(cx, S0 + 4, cz, Blocks.SEA_LANTERN.defaultBlockState());
		boolean trap = i == TRAP_DOME;
		c.container(cx, S0, cz + 2, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH), trap ? RUIN_BIG : RUIN_SMALL, false);
		if (trap) {
			c.fill(cx - 1, -1, cz - 1, cx + 1, -1, cz + 1, AtlantisBlocks.FLOOD_TRIGGER);
			BlockPos sluice = new BlockPos(cx, S0 + 5, cz);
			c.set(sluice.getX(), sluice.getY(), sluice.getZ(), AtlantisBlocks.FLOOD_SLUICE.defaultBlockState());
			sluiceRoom(c, sluice, new BlockPos(cx - 4, S0, cz - 4), new BlockPos(cx + 4, S0 + 4, cz + 4));
		}
	}

	/** The raised terrace (stand y 4, r < 23.5): solid courses, a parapet, four stair ramps. */
	private void terrace(AtlantisCanvas c) {
		int R = TERRACE_R;
		c.fill(-R - 1, S0, -R - 1, R + 1, S1 - 1, R + 1, a -> {
			double rr = r(a[0], a[2]);
			if (rr >= R + 0.5) {
				return null;
			}
			if (a[1] == S1 - 1) {
				return rr >= R - 0.5 ? Blocks.QUARTZ_BRICKS.defaultBlockState() : floor(c, a[0], a[2]);
			}
			return rr >= R - 0.5 ? marble(c, a[0], a[1], a[2]) : Blocks.DARK_PRISMARINE.defaultBlockState();
		});
		c.fill(-R - 1, S1, -R - 1, R + 1, S1, R + 1, a -> {
			double rr = r(a[0], a[2]);
			boolean gap = Math.abs(a[0]) <= 3 || Math.abs(a[2]) <= 3;
			return rr >= R - 0.5 && rr < R + 0.5 && !gap ? Blocks.PRISMARINE_WALL.defaultBlockState().setValue(net.minecraft.world.level.block.WallBlock.WATERLOGGED, true) : null;
		});
		for (Direction d : new Direction[] { Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST }) {
			for (int k = 0; k < 4; k++) {
				for (int u = -2; u <= 2; u++) {
					int x = d.getStepX() != 0 ? d.getStepX() * (R + 1 + k) : u;
					int z = d.getStepZ() != 0 ? d.getStepZ() * (R + 1 + k) : u;
					int y = S1 - 1 - k;
					if (y > S0) {
						c.fill(x, S0, z, x, y - 1, z, Blocks.DARK_PRISMARINE);
					}
					c.set(x, y, z, Blocks.PRISMARINE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, d.getOpposite())
							.setValue(StairBlock.WATERLOGGED, true));
				}
			}
		}
	}

	/** The Hall of Tides (x -7..7, z -22..-13): the three valves, the lectern, the floodgate into the palace. */
	private void hallOfTides(AtlantisCanvas c) {
		c.fill(-7, S1 - 1, -22, 7, 11, -13, a -> wall(c, a[0], a[1], a[2]));
		c.water(-6, S1, -21, 6, 10, -14);
		c.fill(-6, S1 - 1, -21, 6, S1 - 1, -14, a -> (a[0] + a[2]) % 2 == 0 ? Blocks.QUARTZ_BRICKS.defaultBlockState() : Blocks.DARK_PRISMARINE.defaultBlockState());
		// a broken roof
		c.fill(-6, 11, -21, 6, 11, -14, a -> c.noise(a[0], a[2], 51) < 0.3 ? AtlantisCanvas.WATER : null);
		// pillars and windows
		for (int x : new int[] { -5, 5 }) {
			for (int z : new int[] { -20, -15 }) {
				c.fill(x, S1, z, x, 10, z, Blocks.QUARTZ_PILLAR);
			}
		}
		for (int z = -20; z <= -15; z += 5) {
			c.fill(-7, 6, z, -7, 8, z, Blocks.LIGHT_BLUE_STAINED_GLASS);
			c.fill(7, 6, z, 7, 8, z, Blocks.LIGHT_BLUE_STAINED_GLASS);
		}
		// the north entrance
		c.water(-2, S1, -22, 2, 7, -22);
		c.fill(-3, 8, -22, 3, 8, -22, Blocks.CHISELED_QUARTZ_BLOCK);
		// the way into the palace and its floodgate (5 wide x 4 high)
		c.water(-2, S1, -13, 2, 7, -11);
		c.fill(-2, S1, TIDES_GATE.getZ(), 2, 7, TIDES_GATE.getZ(),
				AtlantisBlocks.FLOODGATE.defaultBlockState().setValue(AtlanteanGateBlock.GATE, AtlanteanGateBlock.Group.TIDES));
		// the valves on their pedestals, facing the way in
		int[] start = starts(c);
		int[] target = targets(c);
		for (int i = 0; i < 3; i++) {
			BlockPos v = VALVES[i];
			c.set(v.getX(), v.getY() - 1, v.getZ(), Blocks.CHISELED_QUARTZ_BLOCK.defaultBlockState());
			c.set(v.getX(), v.getY(), v.getZ(), AtlantisBlocks.TIDE_VALVE.defaultBlockState().setValue(TideValveBlock.FACING, Direction.NORTH)
					.setValue(TideValveBlock.INDEX, i).setValue(TideValveBlock.SETTING, start[i]).setValue(TideValveBlock.TARGET, target[i]));
		}
		lectern(c, LECTERN, Direction.NORTH, book("projecthero.atlantis.book.tides", "The Tidekeeper's Note", 3));
		c.set(-6, 9, -17, Blocks.SEA_LANTERN.defaultBlockState());
		c.set(6, 9, -17, Blocks.SEA_LANTERN.defaultBlockState());
	}

	/** The coral-grown West Hall: the Sounding Conch hidden in a coral bed; the secret treasury beneath the floor. */
	private void westHall(AtlantisCanvas c) {
		coralHall(c, -20, -13, 61);
		// the secret treasury (x -20..-13, z -6..0, y 0..2) inside the terrace, flooded, with its hatch in the hall floor
		c.fill(-21, -1, -7, -12, S1 - 1, 1, Blocks.DARK_PRISMARINE);
		c.water(-20, S0, -6, -13, 2, 0);
		c.fill(-20, -1, -6, -13, -1, 0, Blocks.GOLD_BLOCK);
		c.fill(-19, -1, -5, -14, -1, -1, Blocks.PRISMARINE_BRICKS);
		c.set(-20, 2, -6, Blocks.SEA_LANTERN.defaultBlockState());
		c.set(-13, 2, 0, Blocks.SEA_LANTERN.defaultBlockState());
		c.set(-20, 2, 0, Blocks.SEA_LANTERN.defaultBlockState());
		c.set(-13, 2, -6, Blocks.SEA_LANTERN.defaultBlockState());
		c.container(-19, S0, -5, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.EAST), TREASURY, true);
		c.container(-14, S0, -5, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.WEST), RUIN_BIG, true);
		c.set(TREASURY_VAULT.getX(), TREASURY_VAULT.getY(), TREASURY_VAULT.getZ(), HeroVault.state(3, Direction.NORTH));
		c.set(-20, S0, -1, Blocks.GOLD_BLOCK.defaultBlockState());
		c.set(-13, S0, -1, Blocks.GOLD_BLOCK.defaultBlockState());
		c.wet(-17, S0, -6, Blocks.SEA_PICKLE.defaultBlockState().setValue(SeaPickleBlock.PICKLES, 4));
		c.fill(SECRET_GATE.getX(), SECRET_GATE.getY(), SECRET_GATE.getZ(), SECRET_GATE.getX() + 1, SECRET_GATE.getY(), SECRET_GATE.getZ() + 1,
				AtlantisBlocks.FLOODGATE.defaultBlockState().setValue(AtlanteanGateBlock.GATE, AtlanteanGateBlock.Group.SECRET));
		// the conch, grown into a bed of coral in the north-west corner
		for (int[] d : new int[][] { { -19, 5 }, { -19, 7 }, { -18, 6 }, { -18, 5 }, { -18, 7 } }) {
			c.set(d[0], S1, d[1], CORAL_BLOCKS[Math.floorMod(d[0] * 3 + d[1], CORAL_BLOCKS.length)].defaultBlockState());
			c.wet(d[0], S1 + 1, d[1], CORAL_PLANTS[Math.floorMod(d[0] + d[1] * 7, CORAL_PLANTS.length)].defaultBlockState());
		}
		c.set(CONCH.getX(), CONCH.getY(), CONCH.getZ(), AtlantisBlocks.CONCH_SWITCH.defaultBlockState());
		c.wet(CONCH.getX(), CONCH.getY() + 1, CONCH.getZ(), Blocks.BRAIN_CORAL_FAN.defaultBlockState());
	}

	/** The East Hall: Sentry Eyes in the east wall, soldiers, a Tier 3 cache. */
	private void eastHall(AtlantisCanvas c) {
		coralHall(c, 13, 20, 71);
		c.container(19, S1, 0, Blocks.BARREL.defaultBlockState(), TIER3, false);
		c.set(19, S1, -1, Blocks.SEA_LANTERN.defaultBlockState());
		c.set(19, S1, 1, Blocks.SEA_LANTERN.defaultBlockState());
	}

	/** A coral-grown hall on the terrace (x0..x1, z -9..9): walls, a broken roof, doors at both ends and toward the palace. */
	private void coralHall(AtlantisCanvas c, int x0, int x1, int salt) {
		c.fill(x0, S1 - 1, -9, x1, 11, 9, a -> wall(c, a[0], a[1], a[2]));
		c.water(x0 + 1, S1, -8, x1 - 1, 10, 8);
		c.fill(x0 + 1, 11, -8, x1 - 1, 11, 8, a -> c.noise(a[0], a[2], salt) < 0.45 ? AtlantisCanvas.WATER : null);
		int mid = (x0 + x1) / 2;
		c.water(mid - 1, S1, -9, mid, 6, -9);
		c.water(mid - 1, S1, 9, mid, 6, 9);
		int inner = x0 < 0 ? x1 : x0;
		c.water(inner, S1, -1, inner, 6, 1);
		for (int z = -6; z <= 6; z += 4) {
			c.fill(x0, 6, z, x0, 8, z, Blocks.LIGHT_BLUE_STAINED_GLASS);
			c.fill(x1, 6, z, x1, 8, z, Blocks.LIGHT_BLUE_STAINED_GLASS);
		}
		// coral growing over the walls and floor
		c.fill(x0, S1, -9, x1, 10, 9, a -> {
			boolean edge = a[0] == x0 || a[0] == x1 || a[2] == -9 || a[2] == 9;
			if (!edge || c.noise(a[0], a[1], a[2], salt + 1) > 0.16) {
				return null;
			}
			BlockState here = c.get(a[0], a[1], a[2]);
			return here.isAir() || here.getFluidState().isEmpty() && !here.is(Blocks.LIGHT_BLUE_STAINED_GLASS)
					? CORAL_BLOCKS[(int) (c.noise(a[0], a[1], a[2], salt + 2) * CORAL_BLOCKS.length)].defaultBlockState() : null;
		});
		for (int z = -7; z <= 7; z += 7) {
			c.set(mid, 10, z, Blocks.SEA_LANTERN.defaultBlockState());
		}
		c.fill(x0 + 1, S1 - 1, -8, x1 - 1, S1 - 1, 8, a -> floor(c, a[0], a[2]));
	}

	/**
	 * The palace: walls r 11..12.5 (stand y 4, walls to y 9), a dome (ellipsoid, peak y 20) of prismarine with quartz ribs and
	 * sea-glass bands, flooded; the arena floor mosaic, two air bells, the throne, the vault floodgate and the treasury annex.
	 */
	private void palace(AtlantisCanvas c) {
		int R = PALACE_R;
		// walls
		c.fill(-R - 1, S1 - 1, -R - 1, R + 1, 9, R + 1, a -> {
			double rr = r(a[0], a[2]);
			if (rr >= R + 0.5) {
				return null;
			}
			if (a[1] == S1 - 1) {
				return arenaFloor(c, a[0], a[2], rr);
			}
			if (rr < R - 1.0) {
				return AtlantisCanvas.WATER;
			}
			double ang = Math.toDegrees(Math.atan2(a[2], a[0]));
			boolean pilaster = Math.abs(((ang % 30) + 30) % 30 - 15) > 13;
			if (pilaster) {
				return Blocks.QUARTZ_PILLAR.defaultBlockState();
			}
			if ((a[1] == 6 || a[1] == 7) && Math.floorMod((int) Math.round(ang), 30) >= 10 && Math.floorMod((int) Math.round(ang), 30) <= 20) {
				return Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState();
			}
			return wall(c, a[0], a[1], a[2]);
		});
		// the dome
		double ro = R + 0.5;
		double ho = 11.0;
		double ri = R - 1.0;
		double hi = 9.6;
		c.fill(-R - 1, 10, -R - 1, R + 1, 21, R + 1, a -> {
			double h2 = a[0] * a[0] + a[2] * a[2];
			double dy = a[1] - 9;
			double qo = h2 / (ro * ro) + dy * dy / (ho * ho);
			double qi = h2 / (ri * ri) + dy * dy / (hi * hi);
			if (qo > 1.0) {
				return null;
			}
			if (qi <= 1.0) {
				return AtlantisCanvas.WATER;
			}
			double ang = Math.toDegrees(Math.atan2(a[2], a[0]));
			double m = ((ang % 45) + 45) % 45;
			if (m < 4 || m > 41) {
				return Blocks.QUARTZ_BRICKS.defaultBlockState();
			}
			if (a[1] == 12 || a[1] == 13 || a[1] == 16) {
				return Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState();
			}
			return wall(c, a[0], a[1], a[2]);
		});
		c.set(0, 20, 0, Blocks.SEA_LANTERN.defaultBlockState());
		c.set(0, 21, 0, Blocks.GOLD_BLOCK.defaultBlockState());
		// lights round the inside of the dome
		for (int k = 0; k < 8; k++) {
			double a = k * Math.PI / 4 + Math.PI / 8;
			int x = (int) Math.round(Math.cos(a) * (R - 0.6));
			int z = (int) Math.round(Math.sin(a) * (R - 0.6));
			c.set(x, 9, z, Blocks.SEA_LANTERN.defaultBlockState());
		}
		// the air bells
		for (int[] b : BELLS) {
			bell(c, b[0], b[1]);
		}
		// the drowned throne before the treasury
		c.fill(-3, S1, 7, 3, S1, 9, a -> Math.abs(a[0]) == 3 || a[2] == 7
				? Blocks.QUARTZ_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM).setValue(SlabBlock.WATERLOGGED, true)
				: Blocks.SMOOTH_QUARTZ.defaultBlockState());
		c.wet(0, S1 + 1, 8, Blocks.QUARTZ_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH));
		c.set(0, S1 + 2, 9, Blocks.CHISELED_QUARTZ_BLOCK.defaultBlockState());
		c.set(0, S1 + 3, 9, Blocks.GOLD_BLOCK.defaultBlockState());
		c.set(-1, S1 + 2, 9, Blocks.PRISMARINE_BRICKS.defaultBlockState());
		c.set(1, S1 + 2, 9, Blocks.PRISMARINE_BRICKS.defaultBlockState());
		c.water(-2, S1, 10, 2, 7, 11);
		// the treasury annex (x -6..6, z 12..20) and its floodgate (3 x 3 at z 12)
		c.fill(-6, S1 - 1, 12, 6, 10, 20, a -> wall(c, a[0], a[1], a[2]));
		c.water(-5, S1, 13, 5, 9, 19);
		c.fill(-5, S1 - 1, 13, 5, S1 - 1, 19, a -> (a[0] + a[2]) % 3 == 0 ? Blocks.GOLD_BLOCK.defaultBlockState() : Blocks.DARK_PRISMARINE.defaultBlockState());
		c.fill(-1, S1, VAULT_GATE.getZ(), 1, S1 + 2, VAULT_GATE.getZ(),
				AtlantisBlocks.FLOODGATE.defaultBlockState().setValue(AtlanteanGateBlock.GATE, AtlanteanGateBlock.Group.VAULT));
		c.water(-1, S1, 11, 1, S1 + 2, 11);
		for (BlockPos v : VAULTS) {
			c.set(v.getX(), v.getY() - 1, v.getZ(), Blocks.CHISELED_QUARTZ_BLOCK.defaultBlockState());
			c.set(v.getX(), v.getY(), v.getZ(), AtlantisBlocks.VAULT_SEAL.defaultBlockState().setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING,
					Direction.NORTH));
		}
		for (int[] l : new int[][] { { -5, 13 }, { 5, 13 }, { -5, 19 }, { 5, 19 } }) {
			c.set(l[0], 9, l[1], Blocks.SEA_LANTERN.defaultBlockState());
		}
	}

	private static BlockState arenaFloor(AtlantisCanvas c, int x, int z, double rr) {
		if (Math.abs(rr - 8.0) < 0.5 && Math.floorMod(x + z, 3) == 0) {
			return Blocks.SEA_LANTERN.defaultBlockState();
		}
		if (rr < 2.5) {
			return Blocks.PRISMARINE_BRICKS.defaultBlockState();
		}
		if (Math.abs(rr - 5.0) < 0.6) {
			return Blocks.QUARTZ_BRICKS.defaultBlockState();
		}
		if (x == 0 || z == 0 || Math.abs(x) == Math.abs(z)) {
			return Blocks.PRISMARINE.defaultBlockState();
		}
		return Blocks.DARK_PRISMARINE.defaultBlockState();
	}

	/** A glass air bell on the arena floor (interior r < 2.5), a warped door toward the arena's centre line, Breath Coral. */
	private void bell(AtlantisCanvas c, int bx, int bz) {
		c.fill(bx - 4, S1, bz - 4, bx + 4, S1 + 4, bz + 4, a -> {
			int dy = a[1] - S1;
			double rr = Math.sqrt((a[0] - bx) * (a[0] - bx) + dy * dy + (a[2] - bz) * (a[2] - bz));
			if (rr < 2.5) {
				return AtlantisCanvas.AIR;
			}
			if (rr < 3.5) {
				return Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState();
			}
			return null;
		});
		int sx = -Integer.signum(bx);
		woodDoor(c, bx + sx * 3, S1, bz, sx > 0 ? Direction.EAST : Direction.WEST);
		c.set(bx - sx * 2, S1, bz, AtlantisBlocks.BREATH_CORAL.defaultBlockState());
	}

	/** Coral, kelp, seagrass and sea pickles over the lower city's open floor (only into open water on solid ground). */
	private void decorate(AtlantisCanvas c) {
		for (int x = -WALL_R; x <= WALL_R; x++) {
			for (int z = -WALL_R; z <= WALL_R; z++) {
				double rr = r(x, z);
				if (rr < TERRACE_R + 4.5 || rr > WALL_R - 1 || !c.touches(x, 0, z, x, 0, z)) {
					continue;
				}
				if (Math.abs(x) <= 2 || Math.abs(z) <= 2) {
					continue; // keep the avenues clear
				}
				if (!c.get(x, S0, z).is(Blocks.WATER) || c.get(x, -1, z).isAir() || !c.get(x, -1, z).getFluidState().isEmpty()) {
					continue;
				}
				double n = c.noise(x, z, 81);
				if (n < 0.04) {
					c.set(x, S0, z, CORAL_BLOCKS[(int) (c.noise(x, z, 82) * CORAL_BLOCKS.length)].defaultBlockState());
					if (c.get(x, S0 + 1, z).is(Blocks.WATER)) {
						c.wet(x, S0 + 1, z, CORAL_PLANTS[(int) (c.noise(x, z, 83) * CORAL_PLANTS.length)].defaultBlockState());
					}
				} else if (n < 0.10) {
					c.wet(x, S0, z, CORAL_PLANTS[(int) (c.noise(x, z, 84) * CORAL_PLANTS.length)].defaultBlockState());
				} else if (n < 0.13) {
					c.wet(x, S0, z, Blocks.SEA_PICKLE.defaultBlockState().setValue(SeaPickleBlock.PICKLES, 1 + (int) (c.noise(x, z, 85) * 4)));
				} else if (n < 0.22) {
					c.set(x, S0, z, Blocks.SEAGRASS.defaultBlockState());
				} else if (n < 0.245) {
					int h = 3 + (int) (c.noise(x, z, 86) * 9);
					int y = S0;
					while (y < S0 + h && c.get(x, y + 1, z).is(Blocks.WATER) && y < WATER_TOP - 1) {
						c.set(x, y, z, Blocks.KELP_PLANT.defaultBlockState());
						y++;
					}
					c.set(x, y, z, Blocks.KELP.defaultBlockState().setValue(KelpBlock.AGE, 20 + (int) (c.noise(x, z, 87) * 5)));
				}
			}
		}
	}

	/** Soldiers (the first the Tide Captain), guardians, Sentry Eyes and Charybdis. */
	private void people(AtlantisCanvas c) {
		for (BlockPos e : SENTRY_EYES) {
			c.set(e.getX(), e.getY(), e.getZ(), AtlantisBlocks.SENTRY_EYE.defaultBlockState());
		}
		for (int i = 0; i < SOLDIERS.length; i++) {
			int[] s = SOLDIERS[i];
			AtlanteanSoldier m = c.mob(AtlantisEntityTypes.SOLDIER, s[0], s[1], s[2], Direction.NORTH);
			if (m != null) {
				if (i == 0) {
					m.makeCaptain();
				}
				m.restrictTo(m.blockPosition(), 14);
			}
		}
		for (int[] g : GUARDIANS) {
			Guardian m = c.mob(EntityType.GUARDIAN, g[0], g[1], g[2], Direction.SOUTH);
			if (m != null) {
				m.restrictTo(m.blockPosition(), 12);
			}
		}
		// v0.18.7 rework: Charybdis isn't placed -- the Ritual of the Maw calls her up. Its chanters stand at their altars.
		for (int i = 0; i < ALTARS.length; i++) {
			BlockPos a = ALTARS[i];
			AtlanteanSoldier m = c.mob(AtlantisEntityTypes.SOLDIER, a.getX(), a.getY() + 1, a.getZ(), ALTAR_FACING[i]);
			if (m != null) {
				m.makeChanter(c.at(a));
			}
		}
		for (int[] g : MAW_GUARDS) {
			AtlanteanSoldier m = c.mob(AtlantisEntityTypes.SOLDIER, g[0], g[1], g[2], Direction.NORTH);
			if (m != null) {
				m.restrictTo(m.blockPosition(), 10);
			}
		}
	}

	// ---------------------------------------------------------------- the Maw

	/**
	 * v0.18.7 Charybdis rework: the Maw, built column by column (it is 87 x 87 x 72): water from the pit's bottom to the sea, the floor
	 * mosaic (a whirlpool of sea lanterns), the cliff, the ledge and parapet, the pit lined with crying obsidian and amethyst round the
	 * Maelstrom Heart; then the altars and the causeway.
	 */
	private void maw(AtlantisCanvas c) {
		if (!c.touches(-MAW_OUTER - 7, HEART.getY(), MAW_Z - MAW_OUTER - 8, MAW_OUTER + 7, WATER_TOP, MAW_Z + MAW_OUTER + 1)) {
			return;
		}
		int[] rect = c.localRect();
		BlockState crust = Blocks.DARK_PRISMARINE.defaultBlockState();
		for (int x = Math.max(rect[0], -MAW_OUTER - 1); x <= Math.min(rect[2], MAW_OUTER + 1); x++) {
			for (int z = Math.max(rect[1], MAW_Z - MAW_OUTER - 1); z <= Math.min(rect[3], MAW_Z + MAW_OUTER + 1); z++) {
				double rr = r(x, z, 0, MAW_Z);
				if (rr > MAW_OUTER + 0.5) {
					continue;
				}
				double ang = Math.toDegrees(Math.atan2(z - MAW_Z, x));
				if (rr <= PIT_R + 1.5) {
					pitColumn(c, x, z, rr, ang);
				} else if (rr <= MAW_R) {
					// the floor, then open water to the sea
					c.set(x, MAW_FLOOR - 1, z, mawFloor(c, x, z, rr, ang));
					c.fill(x, MAW_FLOOR - 4, z, x, MAW_FLOOR - 2, z, crust);
					c.fill(x, MAW_FLOOR, z, x, WATER_TOP, z, AtlantisCanvas.WATER);
				} else if (rr <= MAW_R + 1.5) {
					// the cliff: prismarine with quartz ribs and bands of sea lanterns
					boolean rib = Math.abs(((ang % 15) + 15) % 15 - 7.5) > 6.5;
					for (int y = MAW_FLOOR - 4; y <= -1; y++) {
						BlockState st;
						if (rib) {
							st = Blocks.QUARTZ_PILLAR.defaultBlockState();
						} else if ((y == -9 || y == -21) && Math.floorMod((int) Math.round(ang), 10) < 3) {
							st = Blocks.SEA_LANTERN.defaultBlockState();
						} else {
							st = wall(c, x, y, z);
						}
						c.set(x, y, z, st);
					}
					c.fill(x, 0, z, x, WATER_TOP, z, AtlantisCanvas.WATER);
				} else {
					// the ledge, the broken parapet, water above
					c.set(x, -1, z, rr < MAW_LEDGE - 0.5 && Math.floorMod((int) Math.round(ang), 9) == 0 ? Blocks.SEA_LANTERN.defaultBlockState()
							: floor(c, x, z));
					c.footing(x, -2, z, 10, crust);
					int top = -1;
					if (rr > MAW_LEDGE) {
						double breach = c.noise(x / 3, z / 3, 91);
						top = breach < 0.25 ? -1 : breach < 0.4 ? 0 : 2;
					}
					for (int y = 0; y <= top; y++) {
						c.set(x, y, z, wall(c, x, y, z));
					}
					c.fill(x, top + 1, z, x, WATER_TOP, z, AtlantisCanvas.WATER);
				}
			}
		}
		// the causeway from the south gate to the ledge
		c.fill(-5, -1, WALL_R - 2, 5, -1, MAW_Z - MAW_OUTER + 1, a -> r(a[0], a[2], 0, MAW_Z) <= MAW_LEDGE - 0.5 ? null
				: Math.abs(a[0]) == 5 || Math.floorMod(a[2], 5) == 0 ? Blocks.DARK_PRISMARINE.defaultBlockState() : Blocks.PRISMARINE_BRICKS.defaultBlockState());
		c.fill(-5, 0, WALL_R - 2, 5, WATER_TOP, MAW_Z - MAW_OUTER + 1, a -> r(a[0], a[2], 0, MAW_Z) <= MAW_LEDGE - 0.5 || r(a[0], a[2]) <= CITY_R ? null
				: AtlantisCanvas.WATER);
		for (int sx : new int[] { -6, 6 }) {
			for (int z = WALL_R - 1; z <= MAW_Z - MAW_OUTER; z += 3) {
				if (r(sx, z, 0, MAW_Z) > MAW_LEDGE) {
					c.fill(sx, -1, z, sx, 2, z, Blocks.PRISMARINE_BRICKS);
					c.set(sx, 3, z, Blocks.SEA_LANTERN);
				}
			}
		}
		// broken columns round the ledge, between the altars
		for (int k = 0; k < 8; k++) {
			double a = Math.PI / 8 + k * Math.PI / 4;
			int x = (int) Math.round(Math.cos(a) * 40.5), z = MAW_Z + (int) Math.round(Math.sin(a) * 40.5);
			int h = 3 + (int) (c.noise(k, 0, 93) * 6);
			c.fill(x, 0, z, x, h, z, Blocks.QUARTZ_PILLAR);
			c.set(x, h + 1, z, Blocks.CHISELED_QUARTZ_BLOCK);
		}
		for (int i = 0; i < ALTARS.length; i++) {
			altar(c, ALTARS[i]);
		}
		// the heart, and its layout
		c.set(HEART.getX(), HEART.getY(), HEART.getZ(), AtlantisBlocks.MAELSTROM_HEART.defaultBlockState());
		BlockPos at = c.at(HEART);
		if (c.clip.isInside(at) && c.level.getBlockEntity(at) instanceof MaelstromHeartBlockEntity be) {
			List<BlockPos> altars = new ArrayList<>();
			for (BlockPos a : ALTARS) {
				altars.add(c.at(a).subtract(at));
			}
			be.setLayout(c.at(BOSS_HOME).subtract(at), c.at(MAW_CENTRE).subtract(at), altars);
		}
	}

	/** The pit: water down to its floor round the heart, walled with crying obsidian, amethyst and obsidian. */
	private void pitColumn(AtlantisCanvas c, int x, int z, double rr, double ang) {
		int bottom = HEART.getY();
		if (rr <= PIT_R) {
			c.set(x, bottom - 1, z, Blocks.OBSIDIAN.defaultBlockState());
			if (rr < 1.5) {
				c.set(x, bottom, z, Blocks.CRYING_OBSIDIAN.defaultBlockState()); // the heart goes in the middle
			} else if (Math.abs(rr - 4.5) < 0.6) {
				c.set(x, bottom, z, Blocks.AMETHYST_BLOCK.defaultBlockState());
			} else {
				c.set(x, bottom, z, Blocks.OBSIDIAN.defaultBlockState());
			}
			c.fill(x, bottom + 1, z, x, WATER_TOP, z, AtlantisCanvas.WATER);
			if (Math.abs(rr - 4.5) < 0.6 && Math.floorMod((int) Math.round(ang), 40) < 8) {
				c.wet(x, bottom + 1, z, Blocks.AMETHYST_CLUSTER.defaultBlockState());
			}
		} else {
			// the pit's wall, and the floor's rim round it
			for (int y = bottom - 1; y <= MAW_FLOOR - 2; y++) {
				double n = c.noise(x, y, z, 94);
				c.set(x, y, z, n < 0.3 ? Blocks.CRYING_OBSIDIAN.defaultBlockState() : n < 0.4 ? Blocks.AMETHYST_BLOCK.defaultBlockState() : Blocks.OBSIDIAN.defaultBlockState());
			}
			c.set(x, MAW_FLOOR - 1, z, Blocks.PURPUR_BLOCK.defaultBlockState());
			c.fill(x, MAW_FLOOR, z, x, WATER_TOP, z, AtlantisCanvas.WATER);
		}
	}

	/** The basin floor: a whirlpool -- four spiral arms of sea lanterns and prismarine over dark prismarine, quartz rings. */
	private static BlockState mawFloor(AtlantisCanvas c, int x, int z, double rr, double ang) {
		double spiral = ((ang + rr * 9.0) % 90 + 90) % 90;
		if (spiral < 6 && rr > PIT_R + 3) {
			return Math.floorMod((int) Math.round(rr), 4) == 0 ? Blocks.SEA_LANTERN.defaultBlockState() : Blocks.PRISMARINE.defaultBlockState();
		}
		if (Math.abs(rr - 16) < 0.6 || Math.abs(rr - 28) < 0.6) {
			return Blocks.QUARTZ_BRICKS.defaultBlockState();
		}
		double n = c.noise(x, z, 95);
		return n < 0.08 ? Blocks.SAND.defaultBlockState() : n < 0.2 ? Blocks.PRISMARINE_BRICKS.defaultBlockState() : Blocks.DARK_PRISMARINE.defaultBlockState();
	}

	/** A Tide Altar on a dais of the ledge, two crying-obsidian posts topped with amethyst beside it. */
	private void altar(AtlantisCanvas c, BlockPos a) {
		int x = a.getX(), y = a.getY(), z = a.getZ();
		c.fill(x - 2, y - 1, z - 2, x + 2, y - 1, z + 2, Blocks.DARK_PRISMARINE);
		c.set(x, y, z, AtlantisBlocks.TIDE_ALTAR.defaultBlockState());
		boolean ns = x == 0;
		for (int s : new int[] { -2, 2 }) {
			int px = ns ? x + s : x, pz = ns ? z : z + s;
			c.fill(px, y, pz, px, y + 2, pz, Blocks.CRYING_OBSIDIAN);
			c.wet(px, y + 3, pz, Blocks.AMETHYST_CLUSTER.defaultBlockState());
		}
	}

	// ---------------------------------------------------------------- books

	private void lectern(AtlantisCanvas c, BlockPos l, Direction facing, ItemStack book) {
		BlockPos at = c.at(l);
		if (!c.clip.isInside(at)) {
			return;
		}
		c.set(l.getX(), l.getY(), l.getZ(), Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, facing).setValue(LecternBlock.HAS_BOOK, true));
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
		b.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough(title), "?", 0, list, true));
		return b;
	}
}
