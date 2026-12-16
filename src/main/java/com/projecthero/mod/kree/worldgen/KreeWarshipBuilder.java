package com.projecthero.mod.kree.worldgen;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.hideout.worldgen.HideoutCanvas;
import com.projecthero.mod.kree.KreeGuards;
import com.projecthero.mod.kree.block.EnergyShieldBlock;
import com.projecthero.mod.kree.block.KreeBlocks;
import com.projecthero.mod.kree.block.KreeVaultSealBlock;
import com.projecthero.mod.kree.block.PowerConsoleBlock;
import com.projecthero.mod.kree.block.ShieldGeneratorBlock;
import com.projecthero.mod.kree.block.ShieldGroup;
import com.projecthero.mod.kree.entity.KreeCommanderBoss;
import com.projecthero.mod.kree.entity.KreeSoldier;
import com.projecthero.mod.kree.item.KreeItems;
import com.projecthero.mod.kree.KreeEntityTypes;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * v0.18.7: draws the whole Kree Warship on a {@link HideoutCanvas} (local coordinates; the torn stern faces local north,
 * {@code -z}; {@code y = 0} is the surface at the stern; the ship runs +z to its nose). Every chunk calls {@link #build} and
 * keeps its own share; mobs are only spawned by the chunk that holds their feet.
 *
 * <p>The hull is an elliptical tube ({@link #inHull}) 31 wide and 27 tall, sunk {@link #FLOOR} below the surface, filled
 * solid with unbreakable plating; the decks are carved out of it (rooms are clipped to its curve, except the brig and its
 * secret room, which were torn down into the island). Main deck floor {@code y = -7} (stand on {@code -6}).
 *
 * <table>
 * <tr><td>Breach + ramp</td><td>z -18..1</td><td>a crater ramp down into the torn-open stern</td></tr>
 * <tr><td>Hangar</td><td>z 1..27</td><td>two wrecked fighters, gantries with the two ARMOURY generators, 2 turrets, 4 soldiers</td></tr>
 * <tr><td>Armoury</td><td>z 27..45</td><td>racks, lockers, the gravity shaft (Power Cell on its ledge), the ENGINE console, 2 turrets, 4 soldiers</td></tr>
 * <tr><td>Gravity corridor</td><td>z 45..54</td><td>a floor of gravity plates, 2 turrets</td></tr>
 * <tr><td>Engine core</td><td>z 54..80</td><td>the reactor, three BRIDGE generators on pedestals, reactor vents, 2 turrets, 3 soldiers</td></tr>
 * <tr><td>Brig (below)</td><td>z 56..76, y -15</td><td>four cells; the last one's back wall is a loose panel into the secret room</td></tr>
 * <tr><td>Bridge</td><td>z 80..104</td><td>the viewport, the command dais, Commander Kal-Vorr, 2 guards</td></tr>
 * <tr><td>Strongroom</td><td>z 104..112</td><td>three sealed strongboxes behind the VAULT shield</td></tr>
 * </table>
 */
public final class KreeWarshipBuilder {
	public static final KreeWarshipBuilder INSTANCE = new KreeWarshipBuilder();

	public final int minX = -20, maxX = 20, minY = -16, maxY = 18, minZ = -22, maxZ = 114;
	public static final int FLOOR = -7;
	public static final int HULL_Z0 = -5, HULL_Z1 = 113, TAPER_Z = 106;
	public static final double HULL_A = 15.0, HULL_B = 13.0, HULL_YC = -1.0;

	public static final BlockPos COMMANDER_HOME = new BlockPos(0, -6, 92);
	public static final BlockPos[] ARMOURY_GENERATORS = { new BlockPos(-10, -1, 14), new BlockPos(10, -1, 14) };
	public static final BlockPos[] BRIDGE_GENERATORS = { new BlockPos(-7, -5, 62), new BlockPos(7, -5, 62), new BlockPos(0, -5, 75) };
	public static final BlockPos ENGINE_CONSOLE = new BlockPos(4, -6, 44);
	public static final BlockPos CELL_BARREL = new BlockPos(10, 3, 40);
	public static final BlockPos ARMOURY_DOOR = new BlockPos(0, -5, 27);
	public static final BlockPos ENGINE_DOOR = new BlockPos(0, -5, 45);
	public static final BlockPos BRIDGE_DOOR = new BlockPos(0, -5, 80);
	public static final BlockPos VAULT_DOOR = new BlockPos(0, -4, 104);
	public static final BlockPos[] VAULTS = { new BlockPos(-3, -5, 110), new BlockPos(0, -5, 110), new BlockPos(3, -5, 110) };
	public static final BlockPos[] LOOSE_PANELS = { new BlockPos(4, -14, 73), new BlockPos(4, -13, 73), new BlockPos(4, -14, 74), new BlockPos(4, -13, 74) };
	public static final BlockPos SECRET_CHEST = new BlockPos(8, -14, 76);
	public static final BlockPos SHAFT_PLATE = new BlockPos(8, -7, 38);
	public static final BlockPos CORRIDOR_PLATE = new BlockPos(0, -7, 50);
	public static final BlockPos ENGINE_VENT = new BlockPos(-4, -7, 60);
	public static final BlockPos[] TURRETS = { new BlockPos(-12, 0, 12), new BlockPos(12, 0, 22), new BlockPos(-12, -2, 36), new BlockPos(12, -2, 30),
			new BlockPos(-3, -1, 53), new BlockPos(3, -1, 53), new BlockPos(-12, -2, 60), new BlockPos(12, -2, 74) };

	private KreeWarshipBuilder() {
	}

	// ---------------------------------------------------------------- shape

	static double halfWidth(int z) {
		return z <= TAPER_Z ? HULL_A : Math.max(6.0, HULL_A - (z - TAPER_Z) * 1.1);
	}

	static double halfHeight(int z) {
		return z <= TAPER_Z ? HULL_B : Math.max(6.0, HULL_B - (z - TAPER_Z) * 0.8);
	}

	/** Inside the hull's curve, {@code inset} blocks in from its skin. */
	public static boolean inHull(int x, int y, int z, double inset) {
		if (z < HULL_Z0 || z > HULL_Z1) {
			return false;
		}
		double a = halfWidth(z) - inset;
		double b = halfHeight(z) - inset;
		if (a <= 0 || b <= 0) {
			return false;
		}
		double dx = x / a;
		double dy = (y - HULL_YC) / b;
		return dx * dx + dy * dy <= 1.0;
	}

	// ---------------------------------------------------------------- palette

	private static BlockState s(net.minecraft.world.level.block.Block b) {
		return b.defaultBlockState();
	}

	private static final BlockState HULL = s(KreeBlocks.HULL);
	private static final BlockState PANEL = s(KreeBlocks.PANEL);
	private static final BlockState DECK = s(KreeBlocks.DECK);
	private static final BlockState AIR = s(Blocks.AIR);
	private static final BlockState END_STONE = s(Blocks.END_STONE);

	// ---------------------------------------------------------------- build

	public void build(HideoutCanvas c) {
		site(c);
		hull(c);
		hangar(c);
		armoury(c);
		corridor(c);
		brig(c);
		engine(c);
		bridge(c);
		strongroom(c);
		breach(c);
		guards(c);
	}

	/** The crater ramp down into the stern, the end stone banked against the hull, debris round the site. */
	private void site(HideoutCanvas c) {
		for (int z = -18; z <= -5; z++) {
			int floor = (int) Math.round(FLOOR * (z + 18) / 13.0);
			int half = 9 + (z + 18) / 5;
			for (int x = -half; x <= half; x++) {
				boolean edge = Math.abs(x) >= half - 1 && c.noise(x, z, 3) < 0.5;
				int f = edge ? floor + 1 : floor;
				c.fill(x, f, z, x, f, z, END_STONE);
				c.footing(x, f - 1, z, 10, END_STONE);
				c.air(x, f + 1, z, x, 7, z);
				if (c.noise(x, z, 4) < 0.08) {
					c.set(x, f, z, s(Blocks.OBSIDIAN));
				} else if (c.noise(x, z, 4) < 0.16) {
					c.set(x, f, z, s(Blocks.BLACKSTONE));
				}
			}
		}
		// the island banked up against both flanks: half buried
		for (int z = -2; z <= 108; z++) {
			for (int side = -1; side <= 1; side += 2) {
				for (int k = 0; k <= 5; k++) {
					int x = side * (14 + k);
					int h = (int) Math.round(3.5 * c.noise(x, z, 5) + 1.5 - k * 0.8);
					for (int y = -1; y <= h; y++) {
						if (!inHull(x, y, z, 0)) {
							c.set(x, y, z, END_STONE);
						}
					}
					c.footing(x, -2, z, 12, END_STONE);
				}
			}
		}
		// scattered hull debris thrown out by the crash
		for (int i = 0; i < 18; i++) {
			int x = (int) Math.round((c.noise(i, 0, 11) - 0.5) * 46);
			int z = (int) Math.round(-20 + c.noise(i, 0, 12) * 70);
			if (Math.abs(x) < 17 && z > -4) {
				continue;
			}
			int y = surface(c, x, z);
			if (y == Integer.MIN_VALUE) {
				continue;
			}
			c.set(x, y + 1, z, s(Blocks.DEEPSLATE_TILES));
			if (c.noise(i, 1, 13) < 0.5) {
				c.set(x + 1, y + 1, z, s(Blocks.POLISHED_BLACKSTONE_SLAB));
			}
			if (c.noise(i, 2, 13) < 0.4) {
				c.set(x, y + 2, z, s(Blocks.IRON_BARS));
			}
		}
	}

	/** The top solid block of local column (x, z) between y 10 and -10, or MIN_VALUE (outside this chunk / nothing). */
	private static int surface(HideoutCanvas c, int x, int z) {
		if (!c.inClip(c.at(x, 0, z))) {
			return Integer.MIN_VALUE;
		}
		for (int y = 10; y >= -10; y--) {
			if (!c.get(x, y, z).isAir()) {
				return y;
			}
		}
		return Integer.MIN_VALUE;
	}

	/** The hull: solid plating inside the curve, a glowing seam along each flank, a dorsal fin, the stern nacelles. */
	private void hull(HideoutCanvas c) {
		for (int z = HULL_Z0; z <= HULL_Z1; z++) {
			for (int x = -16; x <= 16; x++) {
				for (int y = -15; y <= 13; y++) {
					if (!inHull(x, y, z, 0)) {
						continue;
					}
					BlockState st = HULL;
					if (!inHull(x, y, z, 1.2)) {
						if (y == 4 && z % 6 != 0) {
							st = PANEL; // the running light along each flank
						} else if (x == 0 && y > 9) {
							st = DECK; // the dark spine
						}
					}
					c.set(x, y, z, st);
				}
			}
		}
		// dorsal fin, buckled
		for (int z = 30; z <= 46; z++) {
			int top = 12 + Math.min(z - 30, 46 - z) / 2;
			for (int y = 11; y <= top; y++) {
				c.set(0, y, z, (y == top && z % 3 == 0) ? PANEL : HULL);
			}
		}
		// the stern nacelles: two drums, the west one burst open
		for (int side = -1; side <= 1; side += 2) {
			int cx = side * 11;
			for (int z = -7; z <= 6; z++) {
				for (int dx = -3; dx <= 3; dx++) {
					for (int dy = -3; dy <= 3; dy++) {
						int d2 = dx * dx + dy * dy;
						if (d2 > 9) {
							continue;
						}
						if (side < 0 && z < -2 && c.noise(dx, dy * 31 + z, 21) < 0.45) {
							continue; // torn
						}
						BlockState st = (z == -7 && d2 <= 2) ? s(Blocks.SEA_LANTERN) : (z == -7 && d2 <= 5) ? s(Blocks.CYAN_STAINED_GLASS) : HULL;
						c.set(cx + dx, 8 + dy, z, st);
					}
				}
			}
		}
	}

	/** A deck room: walls/ceiling of panel, a deck floor, air inside; clipped to the hull's curve unless {@code free}. */
	private static void room(HideoutCanvas c, int x0, int y0, int z0, int x1, int y1, int z1, boolean free) {
		for (int x = x0; x <= x1; x++) {
			for (int y = y0; y <= y1; y++) {
				for (int z = z0; z <= z1; z++) {
					boolean edge = x == x0 || x == x1 || y == y0 || y == y1 || z == z0 || z == z1;
					if (!free && !inHull(x, y, z, edge ? 0.6 : 1.4)) {
						continue;
					}
					c.set(x, y, z, edge ? (y == y0 ? DECK : PANEL) : AIR);
				}
			}
		}
	}

	private static void shieldDoor(HideoutCanvas c, int x0, int y0, int z, int x1, int y1, ShieldGroup group) {
		c.fill(x0, y0, z, x1, y1, z, KreeBlocks.ENERGY_SHIELD.defaultBlockState().setValue(EnergyShieldBlock.GROUP, group));
		// a gold frame round the opening
		c.fill(x0 - 1, y0, z, x0 - 1, y1 + 1, z, s(Blocks.GOLD_BLOCK));
		c.fill(x1 + 1, y0, z, x1 + 1, y1 + 1, z, s(Blocks.GOLD_BLOCK));
		c.fill(x0, y1 + 1, z, x1, y1 + 1, z, s(Blocks.GOLD_BLOCK));
	}

	private static void turret(HideoutCanvas c, BlockPos p) {
		c.set(p.getX(), p.getY(), p.getZ(), KreeBlocks.TURRET);
	}

	private static void generator(HideoutCanvas c, BlockPos p, ShieldGroup g) {
		c.set(p.getX(), p.getY(), p.getZ(), KreeBlocks.GENERATOR.defaultBlockState().setValue(ShieldGeneratorBlock.GROUP, g));
	}

	/** A small wrecked fighter on the hangar deck, nose along +z. */
	private static void fighter(HideoutCanvas c, int cx, int cz, boolean wrecked) {
		BlockState body = s(Blocks.BLACK_CONCRETE);
		c.fill(cx - 1, -6, cz - 3, cx + 1, -5, cz + 3, body);
		c.fill(cx, -4, cz - 2, cx, -4, cz + 1, body);
		c.fill(cx - 1, -4, cz + 1, cx + 1, -4, cz + 2, s(Blocks.LIME_STAINED_GLASS));
		c.set(cx, -5, cz + 4, s(Blocks.GOLD_BLOCK));
		for (int side = -1; side <= 1; side += 2) {
			c.fill(cx + side * 2, -5, cz - 2, cx + side * 4, -5, cz, s(Blocks.POLISHED_BLACKSTONE_SLAB));
			c.set(cx + side * 4, -5, cz + 1, s(Blocks.LIME_TERRACOTTA));
		}
		c.set(cx, -5, cz - 4, s(Blocks.SEA_LANTERN));
		if (wrecked) {
			c.set(cx + 1, -4, cz + 2, AIR);
			c.set(cx + 3, -5, cz - 2, AIR);
			c.set(cx + 4, -5, cz, s(Blocks.CAMPFIRE).setValue(net.minecraft.world.level.block.CampfireBlock.LIT, false));
		}
	}

	private void hangar(HideoutCanvas c) {
		room(c, -12, FLOOR, 1, 12, 7, 27, false);
		// deck markings
		for (int z = 3; z <= 25; z += 2) {
			c.set(0, FLOOR, z, s(Blocks.YELLOW_CONCRETE));
		}
		fighter(c, -5, 9, false);
		fighter(c, 5, 19, true);
		// gantries with the armoury generators
		for (int side = -1; side <= 1; side += 2) {
			c.fill(side * 8, -2, 8, side * 11, -2, 20, s(Blocks.POLISHED_BLACKSTONE_BRICKS));
			c.fill(side * 8, -1, 8, side * 8, -1, 20, s(Blocks.IRON_BARS));
			c.set(side * 8, -1, 13, AIR);
			c.set(side * 8, -1, 14, AIR);
			for (int z : new int[] { 8, 14, 20 }) {
				c.fill(side * 8, -6, z, side * 8, -3, z, s(Blocks.POLISHED_BLACKSTONE_BRICKS));
			}
			Direction face = side < 0 ? Direction.EAST : Direction.WEST;
			for (int y = -6; y <= -2; y++) {
				c.set(side * 7, y, 14, s(Blocks.LADDER).setValue(LadderBlock.FACING, face));
			}
			c.set(side * 11, -1, 18, s(Blocks.END_ROD));
		}
		for (BlockPos g : ARMOURY_GENERATORS) {
			generator(c, g, ShieldGroup.ARMOURY);
		}
		turret(c, TURRETS[0]);
		turret(c, TURRETS[1]);
		// crates
		c.container(-10, -6, 3, s(Blocks.BARREL), HideoutCanvas.table("chests/vault_tier2"));
		c.container(10, -6, 25, s(Blocks.BARREL), HideoutCanvas.table("chests/vault_tier2"));
		c.set(-10, -6, 4, s(Blocks.DEEPSLATE_TILES));
		c.set(-9, -6, 3, s(Blocks.DEEPSLATE_TILES));
		// lights
		for (int z = 4; z <= 24; z += 5) {
			c.set(-11, 3, z, s(Blocks.SEA_LANTERN));
			c.set(11, 3, z, s(Blocks.SEA_LANTERN));
		}
		lectern(c, new BlockPos(3, -6, 4), Direction.NORTH, logBook());
		// the crash tore the hangar's roof open
		for (int z = 5; z <= 23; z++) {
			for (int x = -9; x <= 9; x++) {
				if (c.noise(x, z, 7) < 0.33) {
					for (int y = 7; y <= 13; y++) {
						if (inHull(x, y, z, 0)) {
							c.set(x, y, z, AIR);
						}
					}
				}
			}
		}
	}

	private void armoury(HideoutCanvas c) {
		room(c, -12, FLOOR, 27, 12, 1, 45, false);
		shieldDoor(c, -2, -6, 27, 2, -3, ShieldGroup.ARMOURY);
		// weapon racks on the west wall, lockers on the east
		for (int z = 29; z <= 43; z += 2) {
			c.set(-11, -6, z, s(Blocks.POLISHED_BLACKSTONE_WALL));
			c.set(-11, -5, z, s(Blocks.LIGHTNING_ROD));
			c.set(-11, -6, z + 1, s(Blocks.CHAIN));
		}
		for (int z = 29; z <= 33; z++) {
			c.set(11, -6, z, s(Blocks.IRON_BLOCK));
			c.set(11, -5, z, s(Blocks.IRON_TRAPDOOR));
		}
		c.container(11, -6, 34, s(Blocks.BARREL), HideoutCanvas.table("chests/vault_tier3"));
		c.container(-10, -6, 44, s(Blocks.BARREL), HideoutCanvas.table("chests/vault_tier2"));
		// tables down the middle
		for (int z = 31; z <= 39; z += 4) {
			c.fill(-2, -6, z, 2, -6, z + 1, s(Blocks.POLISHED_DEEPSLATE_SLAB).setValue(net.minecraft.world.level.block.SlabBlock.TYPE, SlabType.TOP));
			c.set(0, -5, z, s(Blocks.LIME_CARPET));
		}
		for (int z = 30; z <= 42; z += 6) {
			c.set(-6, 0, z, s(Blocks.SEA_LANTERN));
			c.set(6, 0, z, s(Blocks.SEA_LANTERN));
		}
		turret(c, TURRETS[2]);
		turret(c, TURRETS[3]);
		// the gravity shaft in the east corner: a column of plates lifts you to the ledge with the Power Cell; hay
		// below the ledge breaks the drop back down
		room(c, 6, FLOOR, 35, 11, 6, 41, false);
		c.air(6, -6, 38, 6, -4, 39);
		for (int x = 7; x <= 8; x++) {
			for (int z = 37; z <= 39; z++) {
				c.set(x, FLOOR, z, KreeBlocks.GRAVITY);
			}
		}
		for (int x = 9; x <= 10; x++) {
			for (int z = 36; z <= 40; z++) {
				c.set(x, FLOOR, z, s(Blocks.HAY_BLOCK));
			}
		}
		c.fill(10, 2, 37, 10, 2, 40, s(Blocks.POLISHED_BLACKSTONE_BRICKS));
		c.set(10, 5, 38, s(Blocks.END_ROD));
		barrelWith(c, CELL_BARREL, new ItemStack(KreeItems.POWER_CELL));
		c.set(ENGINE_CONSOLE.getX(), ENGINE_CONSOLE.getY(), ENGINE_CONSOLE.getZ(),
				KreeBlocks.CONSOLE.defaultBlockState().setValue(PowerConsoleBlock.GROUP, ShieldGroup.ENGINE));
	}

	private void corridor(HideoutCanvas c) {
		room(c, -4, FLOOR, 45, 4, 0, 54, false);
		for (int z = 47; z <= 52; z++) {
			for (int x = -3; x <= 3; x++) {
				c.set(x, FLOOR, z, KreeBlocks.GRAVITY);
			}
		}
		c.set(0, 0, 48, s(Blocks.SEA_LANTERN));
		c.set(0, 0, 51, s(Blocks.SEA_LANTERN));
		turret(c, TURRETS[4]);
		turret(c, TURRETS[5]);
		c.air(-2, -6, 45, 2, -3, 45);
		shieldDoor(c, -2, -6, 45, 2, -3, ShieldGroup.ENGINE);
	}

	private void engine(HideoutCanvas c) {
		room(c, -12, FLOOR, 54, 12, 10, 80, false);
		c.air(-2, -6, 54, 2, -3, 54); // in from the gravity corridor
		// the reactor
		for (int y = -6; y <= 9; y++) {
			BlockState core = (y % 3 == 0) ? s(Blocks.SEA_LANTERN) : s(Blocks.LIME_STAINED_GLASS);
			c.fill(-1, y, 66, 1, y, 68, core);
		}
		c.fill(-1, -6, 67, 1, 9, 67, s(Blocks.SEA_LANTERN));
		for (int x = -2; x <= 2; x++) {
			for (int z = 65; z <= 69; z++) {
				if (Math.abs(x) == 2 || z == 65 || z == 69) {
					c.set(x, -6, z, s(Blocks.IRON_BARS));
					c.set(x, -5, z, s(Blocks.IRON_BARS));
				}
			}
		}
		c.set(0, -6, 65, AIR);
		c.set(0, -5, 65, AIR);
		// vents in a grid on the deck
		for (int x = -10; x <= 10; x += 2) {
			for (int z = 57; z <= 78; z += 3) {
				if (Math.abs(x) <= 3 && z >= 63 && z <= 71) {
					continue; // round the reactor
				}
				if (x <= -9 && z <= 66) {
					continue; // the brig stairs
				}
				boolean nearGen = false;
				for (BlockPos g : BRIDGE_GENERATORS) {
					nearGen |= Math.abs(g.getX() - x) <= 1 && Math.abs(g.getZ() - z) <= 1;
				}
				if (!nearGen) {
					c.set(x, FLOOR, z, KreeBlocks.VENT);
				}
			}
		}
		// the three generators on pedestals
		for (BlockPos g : BRIDGE_GENERATORS) {
			c.set(g.getX(), g.getY() - 1, g.getZ(), s(Blocks.POLISHED_BLACKSTONE_BRICKS));
			generator(c, g, ShieldGroup.BRIDGE);
		}
		// pipes along the walls
		for (int z = 56; z <= 78; z += 4) {
			c.fill(-11, -6, z, -11, 4, z, s(Blocks.WAXED_CUT_COPPER));
			c.fill(11, -6, z, 11, 4, z, s(Blocks.WAXED_CUT_COPPER));
		}
		turret(c, TURRETS[6]);
		turret(c, TURRETS[7]);
		lectern(c, new BlockPos(5, -6, 56), Direction.NORTH, engineerBook());
		// the stairs down to the brig (west side)
		for (int x = -12; x <= -9; x++) {
			for (int z = 56; z <= 66; z++) {
				for (int y = -9; y <= -8; y++) {
					c.set(x, y, z, PANEL);
				}
			}
		}
		for (int k = 0; k <= 8; k++) {
			int z = 57 + k;
			int y = FLOOR - k;
			for (int x = -11; x <= -10; x++) {
				c.set(x, y, z, s(Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS).setValue(StairBlock.FACING, Direction.NORTH));
				c.air(x, y + 1, z, x, y + 4, z);
			}
		}
	}

	private void brig(HideoutCanvas c) {
		room(c, -12, -15, 56, 4, -9, 76, true);
		c.fill(-12, -15, 56, 4, -15, 76, DECK);
		// cell walls: separators and barred fronts
		for (int z : new int[] { 61, 66, 71 }) {
			c.fill(-7, -14, z, 3, -10, z, PANEL);
		}
		for (int z = 57; z <= 75; z++) {
			if (z == 61 || z == 66 || z == 71) {
				continue;
			}
			c.fill(-7, -14, z, -7, -11, z, s(Blocks.IRON_BARS));
			c.set(-7, -10, z, PANEL);
		}
		for (int z : new int[] { 59, 64, 69, 74 }) {
			c.air(-7, -14, z, -7, -13, z); // each cell's door is gone
		}
		for (int z = 58; z <= 74; z += 4) {
			c.set(-10, -10, z, s(Blocks.SEA_LANTERN));
		}
		// what the cells hold
		c.set(2, -14, 58, s(Blocks.SKELETON_SKULL));
		c.set(1, -14, 63, s(Blocks.COBWEB));
		c.set(2, -14, 68, s(Blocks.CHAIN));
		c.set(3, -13, 75, s(Blocks.COBWEB));
		// the prisoner's note, in the last cell, points at the loose panel
		lectern(c, new BlockPos(0, -14, 75), Direction.EAST, prisonerBook());
		// the loose panel in the last cell's back wall
		for (BlockPos p : LOOSE_PANELS) {
			c.set(p.getX(), p.getY(), p.getZ(), KreeBlocks.LOOSE_PANEL);
		}
		// the secret room behind it
		room(c, 4, -15, 69, 10, -9, 78, true);
		c.fill(4, -15, 69, 10, -15, 78, DECK);
		for (BlockPos p : LOOSE_PANELS) {
			c.set(p.getX(), p.getY(), p.getZ(), KreeBlocks.LOOSE_PANEL);
		}
		c.container(SECRET_CHEST.getX(), SECRET_CHEST.getY(), SECRET_CHEST.getZ(),
				s(Blocks.CHEST).setValue(net.minecraft.world.level.block.ChestBlock.FACING, Direction.WEST), HideoutCanvas.table("chests/kree_brig_secret"));
		c.set(9, -14, 71, s(Blocks.SOUL_LANTERN));
		c.set(5, -14, 77, s(Blocks.SKELETON_SKULL));
		c.set(6, -14, 77, s(Blocks.BONE_BLOCK));
		c.set(9, -14, 74, s(Blocks.CHISELED_BOOKSHELF));
	}

	private void bridge(HideoutCanvas c) {
		room(c, -12, FLOOR, 80, 12, 13, 104, false);
		shieldDoor(c, -2, -6, 80, 2, -3, ShieldGroup.BRIDGE);
		// the viewport: the hull's crown over the bridge is glass
		for (int z = 88; z <= 103; z++) {
			for (int x = -12; x <= 12; x++) {
				for (int y = 3; y <= 13; y++) {
					if (inHull(x, y, z, 0) && !inHull(x, y, z, 1.4)) {
						c.set(x, y, z, s(Blocks.LIME_STAINED_GLASS));
					}
				}
			}
		}
		// the command dais
		c.fill(-6, -6, 97, 6, -6, 103, s(Blocks.POLISHED_BLACKSTONE_BRICKS));
		c.fill(-6, -6, 96, 6, -6, 96, s(Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS).setValue(StairBlock.FACING, Direction.SOUTH));
		c.set(0, -5, 101, s(Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS).setValue(StairBlock.FACING, Direction.NORTH));
		c.set(-1, -5, 101, s(Blocks.POLISHED_BLACKSTONE_WALL));
		c.set(1, -5, 101, s(Blocks.POLISHED_BLACKSTONE_WALL));
		// the holo-table
		c.fill(-1, -6, 87, 1, -6, 89, s(Blocks.POLISHED_BLACKSTONE_WALL));
		c.fill(-1, -5, 87, 1, -5, 89, s(Blocks.LIME_STAINED_GLASS));
		c.set(0, -4, 88, s(Blocks.END_ROD));
		// consoles down both sides
		for (int z = 83; z <= 95; z += 3) {
			for (int side = -1; side <= 1; side += 2) {
				c.set(side * 10, -6, z, s(Blocks.CRAFTER));
				c.set(side * 10, -5, z, s(Blocks.LIME_STAINED_GLASS_PANE));
				c.set(side * 11, -6, z, s(Blocks.OBSERVER).setValue(net.minecraft.world.level.block.ObserverBlock.FACING, side < 0 ? Direction.EAST : Direction.WEST));
			}
		}
		for (int z = 84; z <= 100; z += 8) {
			c.set(-7, 6, z, s(Blocks.SEA_LANTERN));
			c.set(7, 6, z, s(Blocks.SEA_LANTERN));
		}
	}

	private void strongroom(HideoutCanvas c) {
		room(c, -6, -6, 104, 6, -1, 112, false);
		c.fill(-5, -6, 105, 5, -6, 111, s(Blocks.GOLD_BLOCK));
		for (BlockPos v : VAULTS) {
			c.set(v.getX(), v.getY(), v.getZ(), KreeBlocks.VAULT_SEAL.defaultBlockState().setValue(KreeVaultSealBlock.FACING, Direction.NORTH));
		}
		c.set(-4, -3, 106, s(Blocks.SEA_LANTERN));
		c.set(4, -3, 106, s(Blocks.SEA_LANTERN));
		c.air(-1, -5, 104, 1, -3, 104);
		shieldDoor(c, -1, -5, 104, 1, -3, ShieldGroup.VAULT);
	}

	/** The torn-open stern: last, so it cuts through everything there. */
	private void breach(HideoutCanvas c) {
		for (int z = HULL_Z0 - 2; z <= 1; z++) {
			for (int x = -11; x <= 11; x++) {
				for (int y = FLOOR + 1; y <= 7; y++) {
					boolean ragged = (Math.abs(x) >= 9 || y >= 5) && c.noise(x, y * 7 + z, 9) < 0.5;
					if (!ragged) {
						c.set(x, y, z, AIR);
					}
				}
				if (z <= 0) {
					c.set(x, FLOOR, z, c.noise(x, z, 10) < 0.3 ? END_STONE : DECK);
					c.footing(x, FLOOR - 1, z, 8, END_STONE);
				}
			}
		}
	}

	private void guards(HideoutCanvas c) {
		soldier(c, KreeSoldier.Role.RIFLE, -10, -1, 10, Direction.NORTH);
		soldier(c, KreeSoldier.Role.RIFLE, 10, -1, 18, Direction.NORTH);
		soldier(c, KreeSoldier.Role.SHIELD, -3, -6, 14, Direction.NORTH);
		soldier(c, KreeSoldier.Role.SHIELD, 4, -6, 22, Direction.NORTH);

		soldier(c, KreeSoldier.Role.SHIELD, -6, -6, 32, Direction.NORTH);
		soldier(c, KreeSoldier.Role.SHIELD, 5, -6, 40, Direction.NORTH);
		soldier(c, KreeSoldier.Role.SHIELD, 0, -6, 37, Direction.NORTH);
		soldier(c, KreeSoldier.Role.RIFLE, -8, -6, 42, Direction.NORTH);

		soldier(c, KreeSoldier.Role.RIFLE, -8, -6, 72, Direction.NORTH);
		soldier(c, KreeSoldier.Role.RIFLE, 9, -6, 61, Direction.NORTH);
		soldier(c, KreeSoldier.Role.SHIELD, 0, -6, 58, Direction.NORTH);

		soldier(c, KreeSoldier.Role.SHIELD, -9, -14, 60, Direction.NORTH);
		soldier(c, KreeSoldier.Role.RIFLE, -9, -14, 72, Direction.NORTH);

		soldier(c, KreeSoldier.Role.RIFLE, -7, -6, 94, Direction.NORTH);
		soldier(c, KreeSoldier.Role.RIFLE, 7, -6, 94, Direction.NORTH);
		commander(c);
	}

	private static void soldier(HideoutCanvas c, KreeSoldier.Role role, int x, int y, int z, Direction facing) {
		BlockPos p = c.at(x, y, z);
		if (!c.inClip(p)) {
			return;
		}
		KreeGuards.spawn(c.level, role, p, c.yaw(facing), 12);
	}

	private static void commander(HideoutCanvas c) {
		BlockPos p = c.at(COMMANDER_HOME.getX(), COMMANDER_HOME.getY(), COMMANDER_HOME.getZ());
		if (!c.inClip(p)) {
			return;
		}
		KreeCommanderBoss boss = KreeEntityTypes.COMMANDER.create(c.level.getLevel());
		if (boss == null) {
			return;
		}
		float yaw = c.yaw(Direction.NORTH);
		boss.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, yaw, 0f);
		boss.setYHeadRot(yaw);
		boss.setYBodyRot(yaw);
		boss.finalizeSpawn(c.level, c.level.getCurrentDifficultyAt(p), MobSpawnType.STRUCTURE, null);
		boss.setHome(p);
		boss.setPersistenceRequired();
		c.level.addFreshEntityWithPassengers(boss);
	}

	// ---------------------------------------------------------------- containers, books

	private static void barrelWith(HideoutCanvas c, BlockPos l, ItemStack stack) {
		BlockPos at = c.at(l.getX(), l.getY(), l.getZ());
		if (!c.inClip(at)) {
			return;
		}
		c.set(l.getX(), l.getY(), l.getZ(), s(Blocks.BARREL));
		if (c.level.getBlockEntity(at) instanceof BarrelBlockEntity b) {
			b.setItem(13, stack);
		}
	}

	private static void lectern(HideoutCanvas c, BlockPos l, Direction facing, ItemStack book) {
		BlockPos at = c.at(l.getX(), l.getY(), l.getZ());
		if (!c.inClip(at)) {
			return;
		}
		c.set(l.getX(), l.getY(), l.getZ(), s(Blocks.LECTERN).setValue(LecternBlock.FACING, facing).setValue(LecternBlock.HAS_BOOK, true));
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

	public static ItemStack logBook() {
		return book("projecthero.kree.book.log", "Flight Log", 4);
	}

	public static ItemStack engineerBook() {
		return book("projecthero.kree.book.engineer", "Engineer's Notes", 2);
	}

	public static ItemStack prisonerBook() {
		return book("projecthero.kree.book.prisoner", "Scratched Note", 2);
	}
}
