package com.projecthero.mod.subpen.worldgen;

import java.util.List;

import com.projecthero.mod.hideout.worldgen.HideoutCanvas;
import com.projecthero.mod.subpen.SubPenGuards;
import com.projecthero.mod.subpen.SubPenEntityTypes;
import com.projecthero.mod.subpen.block.IntakeBlock;
import com.projecthero.mod.subpen.block.PumpBlock;
import com.projecthero.mod.subpen.block.PumpLine;
import com.projecthero.mod.subpen.block.SubPenBlocks;
import com.projecthero.mod.subpen.block.SubPenSealBlock;
import com.projecthero.mod.subpen.block.ValveBlock;
import com.projecthero.mod.subpen.entity.SubCommanderBoss;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * v0.18.7: draws the Sunken Submarine Pen in local coordinates on a {@link HideoutCanvas} (x east, z south into the
 * ridge, y 0 = the ocean floor in front of it; the cliff face and both entrances look local north). A fresh builder per
 * call (worldgen draws chunks on several threads).
 *
 * <p>Order: the rock ridge (solid, tapered on three sides, a sheer face north) -> every room's shell and its air or
 * water -> the rooms' contents -> the crew and the boss (spawned only by the chunk holding their feet).
 *
 * <pre>
 *  route: trench -> moon-pool tunnel -> Dive Room (airlock) -> corridor (torpedo tube) -> Torpedo Bay (2 tubes, valve 1,
 *         hatch down to the flooded Barracks: valve 2, intake, cracked wall to the Secret Armoury) -> Pump Room (barracks
 *         pump) / Depth-Charge Passage (3 racks) -> Control Room (pen pump, windows on the pen) ... the flooded Pen (the
 *         wrecked submarine: valve 3 aft) -> pen pump drains it, the bulkhead opens -> Command Bunker (Commander Varga)
 *         -> vault room (the Commander's Strongbox)
 * </pre>
 */
public final class SubPenBuilder {
	public static final int MIN_X = -27;
	public static final int MAX_X = 27;
	public static final int MIN_Y = -12;
	public static final int MAX_Y = 16;
	public static final int MIN_Z = -11;
	public static final int MAX_Z = 72;

	// ridge (the solid rock the base is cut into)
	static final int RX0 = -27;
	static final int RX1 = 27;
	static final int RZ0 = -2;
	static final int RZ1 = 72;
	static final int RIDGE_FLOOR = -10;

	/** Commander Varga's home, the bunker centre (feet). */
	public static final BlockPos BOSS = new BlockPos(-13, -5, 56);
	/** The Commander's Strongbox. */
	public static final BlockPos SEAL = new BlockPos(-13, -5, 68);
	public static final BlockPos PUMP_BARRACKS = new BlockPos(23, 1, 17);
	public static final BlockPos PUMP_PEN = new BlockPos(2, 1, 37);
	public static final BlockPos VALVE_BAY = new BlockPos(16, 1, 16);
	public static final BlockPos VALVE_BARRACKS = new BlockPos(15, -7, 27);
	public static final BlockPos VALVE_SUB = new BlockPos(-12, -3, 27);
	public static final BlockPos INTAKE_BARRACKS = new BlockPos(16, -8, 16);
	public static final BlockPos INTAKE_PEN = new BlockPos(-7, -6, 37);
	/** The bulkhead into the bunker corridor (x -15..-13, y -5..-3, z 41). */
	public static final BlockPos BULKHEAD = new BlockPos(-14, -4, 41);
	public static final List<BlockPos> TUBES = List.of(new BlockPos(2, 1, 8), new BlockPos(2, 1, 20), new BlockPos(18, 1, 23));
	public static final List<BlockPos> CHARGES = List.of(new BlockPos(8, 6, 29), new BlockPos(11, 6, 31), new BlockPos(9, 6, 33));
	/** Points along the route for the films (feet, local). */
	public static final List<BlockPos> TOUR = List.of(new BlockPos(16, 1, -12), new BlockPos(16, 1, 9), new BlockPos(6, 1, 7),
			new BlockPos(10, 1, 21), new BlockPos(9, -6, 22), new BlockPos(9, -6, 32), new BlockPos(9, 1, 31), new BlockPos(8, 1, 41),
			new BlockPos(-3, 1, 20), new BlockPos(-14, -3, 18), new BlockPos(-13, -5, 50));

	/** The pen's water surface (water up to here, air above until it is pumped out). */
	public static final int WATERLINE = 0;

	private final HideoutCanvas c;

	public SubPenBuilder(HideoutCanvas canvas) {
		this.c = canvas;
	}

	// ---------------------------------------------------------------- palette

	private static BlockState s(Block b) {
		return b.defaultBlockState();
	}

	private static final BlockState WATER = s(Blocks.WATER);
	private static final BlockState AIR = s(Blocks.AIR);

	private BlockState rock(int x, int y, int z) {
		double n = c.noise(x, y, z, 11);
		if (y < -5) {
			return n < 0.6 ? s(Blocks.COBBLED_DEEPSLATE) : n < 0.85 ? s(Blocks.DEEPSLATE) : s(Blocks.TUFF);
		}
		return n < 0.5 ? s(Blocks.STONE) : n < 0.7 ? s(Blocks.TUFF) : n < 0.88 ? s(Blocks.ANDESITE) : s(Blocks.GRAVEL);
	}

	/** Base walls: weathered concrete with rust and moss streaks. */
	private BlockState wall(int x, int y, int z, boolean wet) {
		double n = c.noise(x, y, z, 23);
		if (wet) {
			return n < 0.45 ? s(Blocks.MOSSY_STONE_BRICKS) : n < 0.75 ? s(Blocks.STONE_BRICKS) : n < 0.9 ? s(Blocks.CRACKED_STONE_BRICKS) : s(Blocks.DARK_PRISMARINE);
		}
		return n < 0.6 ? s(Blocks.GRAY_CONCRETE) : n < 0.8 ? s(Blocks.LIGHT_GRAY_CONCRETE) : n < 0.93 ? s(Blocks.CYAN_TERRACOTTA) : s(Blocks.WAXED_WEATHERED_COPPER);
	}

	private BlockState floor(int x, int y, int z, boolean wet) {
		double n = c.noise(x, y, z, 37);
		if (wet) {
			return n < 0.5 ? s(Blocks.STONE_BRICKS) : n < 0.8 ? s(Blocks.MOSSY_STONE_BRICKS) : s(Blocks.GRAVEL);
		}
		return n < 0.55 ? s(Blocks.SMOOTH_STONE) : n < 0.8 ? s(Blocks.POLISHED_ANDESITE) : s(Blocks.WAXED_EXPOSED_CUT_COPPER);
	}

	private BlockState hazard(int x, int z) {
		return ((x + z) & 1) == 0 ? s(Blocks.YELLOW_CONCRETE) : s(Blocks.BLACK_CONCRETE);
	}

	private static BlockState wet(BlockState st) {
		return st.hasProperty(BlockStateProperties.WATERLOGGED) ? st.setValue(BlockStateProperties.WATERLOGGED, true) : st;
	}

	private static BlockState facing(Block b, Direction d) {
		return b.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, d);
	}

	// ---------------------------------------------------------------- helpers

	/**
	 * A room: shell (walls / floor / ceiling) on the box, inside filled with air or water. Floor at {@code y0}, ceiling
	 * at {@code y1}. A sea lantern grid in the ceiling every 5 blocks.
	 */
	private void room(int x0, int y0, int z0, int x1, int y1, int z1, boolean flooded) {
		boolean wetWalls = flooded;
		c.fill(x0, y0, z0, x1, y1, z1, p -> wall(p[0], p[1], p[2], wetWalls));
		c.fill(x0 + 1, y0, z0 + 1, x1 - 1, y0, z1 - 1, p -> floor(p[0], p[1], p[2], wetWalls));
		c.fill(x0 + 1, y1, z0 + 1, x1 - 1, y1, z1 - 1, wetWalls ? s(Blocks.DARK_PRISMARINE) : s(Blocks.POLISHED_DEEPSLATE));
		c.fill(x0 + 1, y0 + 1, z0 + 1, x1 - 1, y1 - 1, z1 - 1, flooded ? WATER : AIR);
		for (int x = x0 + 2; x <= x1 - 2; x += 5) {
			for (int z = z0 + 2; z <= z1 - 2; z += 5) {
				c.set(x, y1, z, Blocks.SEA_LANTERN);
			}
		}
	}

	/** A doorway (air or water) through a wall. */
	private void opening(int x0, int y0, int z0, int x1, int y1, int z1, boolean water) {
		c.fill(x0, y0, z0, x1, y1, z1, water ? WATER : AIR);
	}

	private void guard(SubPenGuards.Role role, int x, int y, int z, Direction face, int leash) {
		BlockPos p = c.at(x, y, z);
		if (c.clip.isInside(p)) {
			SubPenGuards.spawn(c.level, role, p, c.yaw(face), leash);
		}
	}

	private void boss() {
		BlockPos p = c.at(BOSS.getX(), BOSS.getY(), BOSS.getZ());
		if (!c.clip.isInside(p)) {
			return;
		}
		ServerLevel server = c.level.getLevel();
		SubCommanderBoss b = SubPenEntityTypes.SUB_COMMANDER.create(server);
		if (b == null) {
			return;
		}
		float yaw = c.yaw(Direction.NORTH);
		b.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, yaw, 0f);
		b.setYHeadRot(yaw);
		b.setYBodyRot(yaw);
		b.finalizeSpawn(c.level, c.level.getCurrentDifficultyAt(p), MobSpawnType.STRUCTURE, null);
		b.setHome(p);
		b.setPersistenceRequired();
		b.addTag(SubPenGuards.TAG);
		c.level.addFreshEntityWithPassengers(b);
	}

	private void barrel(int x, int y, int z, int tier) {
		c.container(x, y, z, s(Blocks.BARREL).setValue(BlockStateProperties.FACING, Direction.UP), HideoutCanvas.table("chests/vault_tier" + tier));
	}

	private void chest(int x, int y, int z, Direction face, int tier, boolean waterlogged) {
		BlockState st = facing(Blocks.CHEST, face);
		if (waterlogged) {
			st = wet(st);
		}
		c.container(x, y, z, st, HideoutCanvas.table("chests/vault_tier" + tier));
	}

	private void valve(BlockPos p, Direction face, PumpLine line) {
		c.set(p.getX(), p.getY(), p.getZ(), facing(SubPenBlocks.VALVE, face).setValue(PumpLine.PROPERTY, line).setValue(ValveBlock.OPEN, false));
	}

	private void pump(BlockPos p, Direction face, PumpLine line) {
		c.set(p.getX(), p.getY(), p.getZ(), facing(SubPenBlocks.PUMP, face).setValue(PumpLine.PROPERTY, line).setValue(PumpBlock.PHASE, 0));
	}

	private void intake(BlockPos p, PumpLine line) {
		c.set(p.getX(), p.getY(), p.getZ(), SubPenBlocks.INTAKE.defaultBlockState().setValue(PumpLine.PROPERTY, line));
	}

	/** A lit red alarm lamp held on by a redstone block behind it (local {@code back} = the wall side). */
	private void redLamp(int x, int y, int z, Direction back) {
		c.set(x, y, z, s(Blocks.REDSTONE_LAMP).setValue(RedstoneLampBlock.LIT, true));
		c.set(x + back.getStepX(), y, z + back.getStepZ(), Blocks.REDSTONE_BLOCK);
	}

	// ---------------------------------------------------------------- build

	public void build() {
		ridge();
		shells();
		diveRoom();
		corridors();
		torpedoBay();
		pumpRoom();
		barracks();
		armoury();
		depthPassage();
		controlRoom();
		pen();
		submarine();
		bunker();
		crew();
	}

	/** The rock ridge: solid from {@link #RIDGE_FLOOR} to a noisy top, tapered on three sides, sheer to the north. */
	private void ridge() {
		for (int x = RX0; x <= RX1; x++) {
			for (int z = RZ0; z <= RZ1; z++) {
				int top = 9 + (int) (c.noise(x, z, 3) * 3);
				if (x >= -26 && x <= 2 && z <= 43) {
					top = 12 + (int) (c.noise(x, z, 4) * 2); // over the pen
				} else if (x <= -1 && z > 43 && z <= 68) {
					top = 7 + (int) (c.noise(x, z, 5) * 3); // over the bunker
				}
				int d = Math.min(Math.min(x - RX0, RX1 - x), RZ1 - z);
				if (d < 5) {
					top = Math.min(top, -1 + (int) (d * 2.5) + (int) (c.noise(x, z, 6) * 2));
				}
				for (int y = RIDGE_FLOOR; y <= top; y++) {
					c.set(x, y, z, y == top && c.noise(x, z, 7) < 0.5 ? s(Blocks.GRAVEL) : rock(x, y, z));
				}
				c.footing(x, RIDGE_FLOOR - 1, z, 8, s(Blocks.COBBLED_DEEPSLATE));
				// sea grass and kelp on the ridge top here and there
				double k = c.noise(x, z, 8);
				if (k < 0.06) {
					c.set(x, top + 1, z, Blocks.SEAGRASS);
				} else if (k > 0.97 && top <= 9) {
					for (int y = top + 1; y <= top + 3; y++) {
						c.set(x, y, z, Blocks.KELP_PLANT);
					}
					c.set(x, top + 4, z, Blocks.KELP);
				}
			}
		}
		// the sheer north face: scrape loose ground in front of it down to the sea floor
		for (int x = RX0; x <= RX1; x++) {
			for (int z = MIN_Z; z < RZ0; z++) {
				for (int y = 1; y <= 6; y++) {
					if (!c.get(x, y, z).isAir()) {
						c.set(x, y, z, WATER);
					}
				}
			}
		}
	}

	/** Every room's shell and fill, in an order where later boxes cut cleanly through earlier walls. */
	private void shells() {
		// --- pen (flooded) and its bay door, and the notch in the face in front of it
		room(-23, -6, 2, 0, 10, 41, true);
		c.fill(-22, WATERLINE + 1, 3, -1, 9, 40, AIR); // an air gap over the pen's water
		c.fill(-19, -5, -3, -5, 9, 1, WATER);
		// --- moon-pool tunnel and trench (flooded)
		c.fill(14, -4, -3, 18, 0, 9, p -> wall(p[0], p[1], p[2], true));
		c.fill(15, -3, -10, 17, -1, 8, WATER);
		c.fill(15, 0, 6, 17, 0, 8, WATER);
		c.fill(14, 0, -10, 18, 5, -3, WATER);
		// --- upper deck (dry)
		room(12, 0, 3, 21, 5, 12, false); // dive room
		c.fill(15, 0, 6, 17, 0, 8, WATER); // the moon pool stays open
		room(2, 0, 5, 12, 5, 10, false); // corridor A
		room(2, 0, 10, 7, 5, 14, false); // corridor B
		room(2, 0, 14, 18, 7, 27, false); // torpedo bay
		room(18, 0, 14, 24, 5, 21, false); // pump room
		room(6, 0, 27, 13, 6, 34, false); // depth-charge passage
		room(0, 0, 34, 16, 6, 46, false); // control room
		// --- lower deck
		room(2, -8, 14, 18, -1, 29, true); // barracks (flooded)
		room(5, -8, 29, 14, -3, 35, false); // secret armoury (dry)
		// --- bunker side (dry)
		room(-16, -6, 41, -12, -2, 46, false); // bunker corridor
		room(-23, -6, 46, -3, 4, 64, false); // command bunker
		room(-17, -6, 64, -9, -1, 69, false); // vault room

		// doorways
		opening(12, 1, 7, 12, 2, 8, false); // dive room <-> corridor A
		opening(3, 1, 10, 6, 3, 10, false); // corridor A <-> B
		opening(3, 1, 14, 6, 3, 14, false); // corridor B <-> torpedo bay
		opening(18, 1, 17, 18, 2, 18, false); // bay <-> pump room
		opening(9, 1, 27, 10, 2, 27, false); // bay <-> depth passage
		opening(9, 1, 34, 10, 2, 34, false); // depth passage <-> control room
		opening(13, -1, 22, 14, 0, 23, true); // the hatch: bay floor -> barracks
		opening(-15, -5, 46, -13, -3, 46, false); // bunker corridor <-> bunker
		opening(-14, -5, 64, -12, -3, 64, false); // bunker <-> vault room
		// the bay door (shut for good) and the bulkhead into the bunker corridor
		bayDoor();
		c.fill(-15, -5, 41, -13, -3, 41, SubPenBlocks.BULKHEAD.defaultBlockState());
		for (int x = -16; x <= -12; x++) {
			c.set(x, -2, 41, hazard(x, 0));
		}
		// windows onto the pen: from the torpedo bay (3 thick) and the control room
		c.fill(0, 2, 17, 2, 4, 24, s(Blocks.GLASS));
		c.fill(0, 2, 35, 0, 4, 38, s(Blocks.GLASS));
		opening(0, 1, 39, 0, 2, 40, false); // control room -> the dock
	}

	private void bayDoor() {
		for (int x = -18; x <= -6; x++) {
			for (int y = -5; y <= 8; y++) {
				BlockState st = y == -5 || y == 8 ? hazard(x, y) : x == -12 ? s(Blocks.WAXED_OXIDIZED_COPPER)
						: (y % 4 == 0 ? s(Blocks.WAXED_WEATHERED_CUT_COPPER) : s(Blocks.IRON_BLOCK));
				c.set(x, y, 2, st);
			}
		}
		// the frame on the cliff face
		for (int y = -5; y <= 9; y++) {
			c.set(-19, y, -2, Blocks.WAXED_OXIDIZED_COPPER);
			c.set(-5, y, -2, Blocks.WAXED_OXIDIZED_COPPER);
		}
		for (int x = -19; x <= -5; x++) {
			c.set(x, 9, -2, hazard(x, 9));
			c.set(x, 10, -2, s(Blocks.POLISHED_DEEPSLATE));
		}
		for (int y = -1; y <= 7; y += 4) {
			c.set(-19, y, -3, Blocks.SEA_LANTERN);
			c.set(-5, y, -3, Blocks.SEA_LANTERN);
		}
		// the tunnel mouth frame
		for (int y = -4; y <= 0; y++) {
			c.set(14, y, -3, Blocks.WAXED_OXIDIZED_COPPER);
			c.set(18, y, -3, Blocks.WAXED_OXIDIZED_COPPER);
		}
		for (int x = 14; x <= 18; x++) {
			c.set(x, 0, -3, hazard(x, 0));
		}
		c.set(16, 1, -3, Blocks.SEA_LANTERN);
		c.set(14, 1, -3, Blocks.SEA_LANTERN);
		c.set(18, 1, -3, Blocks.SEA_LANTERN);
		// trench floor
		c.fill(15, -4, -10, 17, -4, -3, s(Blocks.GRAVEL));
	}

	private void diveRoom() {
		// a rim round the moon pool and a ladder down into it
		for (int x = 14; x <= 18; x++) {
			for (int z = 5; z <= 9; z++) {
				if (x == 14 || x == 18 || z == 5 || z == 9) {
					c.set(x, 0, z, hazard(x, z));
				}
			}
		}
		for (int y = -3; y <= 1; y++) {
			c.set(14, y, 7, Blocks.IRON_BLOCK);
		}
		// diving lockers, a gear bench, air tanks
		for (int x = 13; x <= 20; x += 7) {
			barrel(x, 1, 4, 1);
			c.set(x, 2, 4, Blocks.IRON_TRAPDOOR);
		}
		c.set(19, 1, 11, Blocks.SMITHING_TABLE);
		c.set(20, 1, 11, Blocks.CRAFTING_TABLE);
		for (int x = 13; x <= 15; x++) {
			c.set(x, 1, 11, Blocks.LIGHT_GRAY_CONCRETE);
			c.set(x, 2, 11, Blocks.YELLOW_CONCRETE);
		}
		c.set(20, 1, 6, Blocks.CAULDRON);
		redLamp(16, 3, 3, Direction.NORTH);
	}

	private void corridors() {
		// the lane of the corridor's torpedo tube, striped
		for (int x = 3; x <= 11; x++) {
			c.set(x, 0, 8, hazard(x, 8));
		}
		c.set(2, 1, 8, facing(SubPenBlocks.TUBE, Direction.EAST));
		// pipes along the ceiling
		for (int x = 3; x <= 11; x++) {
			c.set(x, 4, 6, Blocks.WAXED_EXPOSED_COPPER);
		}
		for (int z = 11; z <= 13; z++) {
			c.set(6, 3, z, Blocks.WAXED_EXPOSED_COPPER);
		}
		barrel(11, 1, 9, 1);
	}

	private void torpedoBay() {
		// torpedo racks on the north wall: fins, body, nose -- two rows on iron cradles
		for (int y : new int[] { 2, 4 }) {
			for (int x = 8; x <= 16; x++) {
				BlockState st = x == 8 ? s(Blocks.IRON_BLOCK) : x == 16 ? s(Blocks.ORANGE_TERRACOTTA) : s(Blocks.LIGHT_GRAY_CONCRETE);
				c.set(x, y, 15, st);
				c.set(x, y - 1, 15, Blocks.IRON_BARS);
			}
		}
		// a loading cradle with a torpedo on chains, and a loose one on a trolley
		for (int x = 6; x <= 10; x++) {
			c.set(x, 3, 22, x == 10 ? s(Blocks.ORANGE_TERRACOTTA) : s(Blocks.LIGHT_GRAY_CONCRETE));
		}
		for (int y = 4; y <= 6; y++) {
			c.set(7, y, 22, Blocks.CHAIN);
			c.set(9, y, 22, Blocks.CHAIN);
		}
		for (int x = 4; x <= 7; x++) {
			c.set(x, 1, 25, x == 7 ? s(Blocks.ORANGE_TERRACOTTA) : s(Blocks.LIGHT_GRAY_CONCRETE));
		}
		c.set(5, 0, 25, Blocks.IRON_BLOCK);
		// live tubes (west wall under the window, east wall) and their striped lanes
		c.set(2, 1, 20, facing(SubPenBlocks.TUBE, Direction.EAST));
		c.set(18, 1, 23, facing(SubPenBlocks.TUBE, Direction.WEST));
		for (int x = 3; x <= 17; x++) {
			c.set(x, 0, 20, hazard(x, 20));
			if (x < 13 || x > 14) {
				c.set(x, 0, 23, hazard(x, 23));
			}
		}
		// the hatch rim
		for (int x = 12; x <= 15; x++) {
			for (int z = 21; z <= 24; z++) {
				if (x == 12 || x == 15 || z == 21 || z == 24) {
					c.set(x, 0, z, Blocks.YELLOW_CONCRETE);
				}
			}
		}
		valve(VALVE_BAY, Direction.WEST, PumpLine.BARRACKS);
		c.set(17, 1, 16, Blocks.WAXED_EXPOSED_COPPER);
		c.set(17, 2, 16, Blocks.WAXED_EXPOSED_COPPER);
		barrel(3, 1, 15, 2);
		barrel(4, 1, 15, 1);
		redLamp(10, 5, 14, Direction.NORTH);
	}

	private void pumpRoom() {
		pump(PUMP_BARRACKS, Direction.WEST, PumpLine.BARRACKS);
		for (int y = 1; y <= 4; y++) {
			c.set(23, y, 15, Blocks.WAXED_EXPOSED_COPPER);
			c.set(23, y, 19, Blocks.WAXED_EXPOSED_COPPER);
		}
		c.set(23, 2, 17, Blocks.WAXED_WEATHERED_COPPER);
		for (int z = 15; z <= 19; z++) {
			c.set(23, 4, z, Blocks.WAXED_EXPOSED_COPPER);
		}
		c.set(19, 1, 20, Blocks.IRON_BLOCK);
		barrel(20, 1, 15, 1);
	}

	private void barracks() {
		// bunks: spruce frames, white mattresses, two high
		for (int x : new int[] { 4, 8 }) {
			for (int z = 16; z <= 26; z += 5) {
				for (int dz = 0; dz <= 1; dz++) {
					c.set(x, -7, z + dz, Blocks.SPRUCE_PLANKS);
					c.set(x + 1, -7, z + dz, Blocks.WHITE_WOOL);
					c.set(x, -5, z + dz, Blocks.SPRUCE_PLANKS);
					c.set(x + 1, -5, z + dz, Blocks.WHITE_WOOL);
				}
				c.set(x, -6, z, wet(s(Blocks.SPRUCE_FENCE)));
				c.set(x, -6, z + 1, wet(s(Blocks.SPRUCE_FENCE)));
			}
		}
		// lockers along the east wall, a mess table, sea growth
		for (int z = 18; z <= 26; z += 2) {
			barrel(17, -7, z, 1);
		}
		c.fill(11, -7, 18, 13, -7, 19, s(Blocks.SPRUCE_PLANKS));
		for (int x = 3; x <= 17; x++) {
			for (int z = 15; z <= 28; z++) {
				double n = c.noise(x, z, 41);
				if (c.get(x, -7, z).is(Blocks.WATER) && n < 0.12) {
					c.set(x, -7, z, Blocks.SEAGRASS);
				}
			}
		}
		intake(INTAKE_BARRACKS, PumpLine.BARRACKS);
		valve(VALVE_BARRACKS, Direction.WEST, PumpLine.PEN);
		c.set(16, -7, 27, Blocks.WAXED_EXPOSED_COPPER);
		c.set(16, -6, 27, Blocks.WAXED_EXPOSED_COPPER);
		// the false wall to the armoury: cracked bricks among polished ones
		c.fill(7, -7, 29, 12, -4, 29, s(Blocks.DEEPSLATE_BRICKS));
		c.fill(9, -7, 29, 10, -6, 29, s(Blocks.CRACKED_DEEPSLATE_BRICKS));
	}

	private void armoury() {
		// weapon racks, crates, the prize chest
		for (int x = 6; x <= 13; x++) {
			c.set(x, -5, 34, Blocks.IRON_BARS);
			if (x % 2 == 0) {
				c.set(x, -6, 34, Blocks.TRIPWIRE_HOOK.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH));
			}
		}
		chest(10, -7, 33, Direction.NORTH, 3, false);
		barrel(6, -7, 30, 2);
		barrel(13, -7, 30, 2);
		c.set(6, -7, 33, Blocks.ANVIL);
		c.set(13, -7, 33, Blocks.GRINDSTONE);
		c.set(7, -7, 30, Blocks.TARGET);
		c.set(8, -4, 32, Blocks.LANTERN.defaultBlockState().setValue(BlockStateProperties.HANGING, true));
		c.set(11, -4, 32, Blocks.LANTERN.defaultBlockState().setValue(BlockStateProperties.HANGING, true));
	}

	private void depthPassage() {
		for (int x = 7; x <= 12; x++) {
			for (int z = 28; z <= 33; z++) {
				c.set(x, 0, z, hazard(x, z));
			}
		}
		for (BlockPos p : CHARGES) {
			c.set(p.getX(), p.getY(), p.getZ(), SubPenBlocks.CHARGE);
		}
		// spent charges stacked in the corners
		c.set(7, 1, 28, Blocks.BLACK_CONCRETE);
		c.set(12, 1, 28, Blocks.BLACK_CONCRETE);
		c.set(12, 2, 28, Blocks.BLACK_CONCRETE);
	}

	private void controlRoom() {
		pump(PUMP_PEN, Direction.EAST, PumpLine.PEN);
		// consoles: dark desks with lit screens
		for (int x = 4; x <= 14; x++) {
			c.set(x, 1, 45, Blocks.POLISHED_BLACKSTONE);
			c.set(x, 2, 45, x % 2 == 0 ? s(Blocks.LIGHT_BLUE_STAINED_GLASS) : s(Blocks.LIME_STAINED_GLASS));
			c.set(x, 3, 45, Blocks.SEA_LANTERN);
		}
		for (int z = 37; z <= 43; z++) {
			c.set(15, 1, z, Blocks.POLISHED_BLACKSTONE);
			c.set(15, 2, z, z % 2 == 0 ? s(Blocks.CYAN_STAINED_GLASS) : s(Blocks.LIGHT_BLUE_STAINED_GLASS));
		}
		// the chart table and the periscope
		c.set(8, 1, 40, Blocks.CARTOGRAPHY_TABLE);
		c.set(9, 1, 40, Blocks.CARTOGRAPHY_TABLE);
		for (int y = 1; y <= 5; y++) {
			c.set(11, y, 41, Blocks.IRON_BARS);
		}
		c.set(1, 1, 36, Blocks.WAXED_EXPOSED_COPPER);
		c.set(1, 1, 35, Blocks.WAXED_EXPOSED_COPPER);
		barrel(14, 1, 37, 2);
		redLamp(8, 6, 37, Direction.UP);
	}

	private void pen() {
		// the dock walkway along the east side, railed
		c.fill(-5, -5, 3, -1, WATERLINE, 40, p -> floor(p[0], p[1], p[2], true));
		for (int z = 3; z <= 40; z++) {
			if (z < 39) {
				c.set(-5, WATERLINE + 1, z, Blocks.IRON_BARS);
			}
		}
		for (int z = 6; z <= 38; z += 8) {
			c.set(-3, WATERLINE + 1, z, Blocks.ANDESITE_WALL);
		}
		// a ladder from the dock down to the basin floor by the bunker door
		for (int y = -5; y <= WATERLINE; y++) {
			c.set(-6, y, 40, wet(s(Blocks.LADDER).setValue(HorizontalDirectionalBlock.FACING, Direction.WEST)));
		}
		c.set(-6, WATERLINE + 1, 40, s(Blocks.LADDER).setValue(HorizontalDirectionalBlock.FACING, Direction.WEST));
		// sea lanterns down the walls, kelp and sand in the basin
		for (int z = 6; z <= 38; z += 6) {
			c.set(-23, 4, z, Blocks.SEA_LANTERN);
			c.set(0, 4, z, Blocks.SEA_LANTERN);
		}
		for (int x = -22; x <= -6; x++) {
			for (int z = 3; z <= 40; z++) {
				double n = c.noise(x, z, 51);
				if (n < 0.25) {
					c.set(x, -6, z, Blocks.SAND);
				}
				if (n > 0.95 && (x < -19 || x > -9)) {
					int h = 2 + (int) (c.noise(x, z, 52) * 5);
					for (int y = -5; y < -5 + h; y++) {
						c.set(x, y, z, Blocks.KELP_PLANT);
					}
					c.set(x, -5 + h, z, Blocks.KELP);
				} else if (n > 0.85 && n < 0.9) {
					c.set(x, -5, z, Blocks.SEAGRASS);
				}
			}
		}
		intake(INTAKE_PEN, PumpLine.PEN);
		// the bunker door's frame on the pen side
		for (int y = -5; y <= -2; y++) {
			c.set(-16, y, 40, Blocks.WAXED_OXIDIZED_COPPER);
			c.set(-12, y, 40, Blocks.WAXED_OXIDIZED_COPPER);
		}
		redLamp(-14, -1, 41, Direction.SOUTH);
	}

	/** Hull radius scale along the submarine (tapered bow and stern). */
	private static double hullScale(int z) {
		if (z < 12) {
			return Math.max(0.35, 1.0 - (12 - z) * 0.14);
		}
		if (z > 30) {
			return Math.max(0.35, 1.0 - (z - 30) * 0.13);
		}
		return 1.0;
	}

	private void submarine() {
		final int cx = -14;
		final int cy = -2;
		final double rx = 4.2;
		final double ry = 3.6;
		for (int z = 7; z <= 35; z++) {
			double k = hullScale(z);
			for (int x = cx - 5; x <= cx + 5; x++) {
				for (int y = cy - 4; y <= cy + 4; y++) {
					double e = Math.pow((x - cx) / (rx * k), 2) + Math.pow((y - cy) / (ry * k), 2);
					if (e > 1.0) {
						continue;
					}
					double inner = Math.pow((x - cx) / (rx * k - 1.1), 2) + Math.pow((y - cy) / (ry * k - 1.1), 2);
					boolean shell = inner > 1.0 || z == 7 || z == 35;
					if (shell) {
						BlockState hull = y <= cy - 2 ? s(Blocks.RED_TERRACOTTA) : c.noise(x, y, z, 61) < 0.8 ? s(Blocks.BLACK_CONCRETE) : s(Blocks.GRAY_CONCRETE);
						c.set(x, y, z, hull);
					} else {
						c.set(x, y, z, y <= cy - 2 ? s(Blocks.IRON_BLOCK) : WATER); // a deck inside
					}
				}
			}
		}
		// bulkhead rings inside, each with a doorway
		for (int z : new int[] { 13, 23, 29 }) {
			for (int x = cx - 3; x <= cx + 3; x++) {
				for (int y = cy - 1; y <= cy + 2; y++) {
					if (!c.get(x, y, z).is(Blocks.WATER)) {
						continue;
					}
					boolean door = x >= cx - 1 && x <= cx + 1 && y <= cy;
					c.set(x, y, z, door ? WATER : s(Blocks.GRAY_CONCRETE));
				}
			}
		}
		// the conning tower with an open hatch and the periscope
		for (int z = 16; z <= 22; z++) {
			for (int x = cx - 2; x <= cx + 2; x++) {
				for (int y = cy + 3; y <= cy + 8; y++) {
					boolean edge = x == cx - 2 || x == cx + 2 || z == 16 || z == 22 || y == cy + 8;
					c.set(x, y, z, edge ? s(Blocks.BLACK_CONCRETE) : WATER);
				}
			}
		}
		c.set(cx, cy + 8, 19, WATER); // the hatch
		c.set(cx, cy + 3, 19, WATER);
		c.set(cx, cy + 2, 19, WATER);
		for (int y = cy + 9; y <= cy + 10; y++) {
			c.set(cx + 1, y, 17, Blocks.IRON_BARS);
		}
		c.set(cx - 2, cy + 6, 19, Blocks.WHITE_CONCRETE); // the hull number plate
		c.set(cx + 2, cy + 6, 19, Blocks.WHITE_CONCRETE);
		// the breach in the starboard side
		c.fill(cx + 4, cy - 1, 24, cx + 5, cy + 1, 26, WATER);
		c.fill(cx + 3, cy - 1, 24, cx + 3, cy + 1, 26, WATER);
		// inside: bow torpedo room, control room, crew quarters, engines
		for (int x = cx - 1; x <= cx + 1; x += 2) {
			c.set(x, cy - 1, 8, Blocks.IRON_BLOCK);
			for (int z = 9; z <= 11; z++) {
				c.set(x, cy - 1, z, Blocks.LIGHT_GRAY_CONCRETE);
			}
			c.set(x, cy - 1, 12, Blocks.ORANGE_TERRACOTTA);
		}
		// benches beside the bow tubes, so the pumps leave no trapped pocket out there
		for (int x = cx - 2; x <= cx + 2; x += 4) {
			for (int z = 8; z <= 12; z++) {
				if (c.get(x, cy - 1, z).is(Blocks.WATER)) {
					c.set(x, cy - 1, z, Blocks.LIGHT_GRAY_CONCRETE);
				}
			}
		}
		for (int y = cy - 1; y <= cy + 2; y++) {
			c.set(cx, y, 18, wet(s(Blocks.IRON_BARS)));
		}
		c.set(cx - 2, cy - 1, 20, Blocks.CARTOGRAPHY_TABLE);
		chest(cx + 2, cy - 1, 15, Direction.WEST, 2, true);
		for (int z = 24; z <= 27; z++) {
			c.set(cx - 2, cy - 1, z, Blocks.WHITE_WOOL);
		}
		valve(VALVE_SUB, Direction.WEST, PumpLine.PEN);
		for (int z = 30; z <= 33; z++) {
			c.set(cx - 2, cy - 1, z, Blocks.WAXED_WEATHERED_COPPER);
			c.set(cx + 2, cy - 1, z, Blocks.WAXED_WEATHERED_COPPER);
		}
		c.set(cx, cy + 1, 21, Blocks.SEA_LANTERN);
		c.set(cx, cy + 1, 26, Blocks.SEA_LANTERN);
	}

	private void bunker() {
		// pillars, a raised command dais, the map table, consoles, red lamps
		for (int[] p : new int[][] { { -19, 50 }, { -7, 50 }, { -19, 60 }, { -7, 60 } }) {
			for (int y = -5; y <= 3; y++) {
				c.set(p[0], y, p[1], y == 0 ? s(Blocks.SEA_LANTERN) : s(Blocks.POLISHED_DEEPSLATE));
			}
		}
		c.fill(-16, -6, 53, -10, -6, 59, s(Blocks.POLISHED_BLACKSTONE_BRICKS));
		c.set(-13, -5, 59, Blocks.CARTOGRAPHY_TABLE);
		c.set(-14, -5, 59, Blocks.CARTOGRAPHY_TABLE);
		c.set(-12, -5, 59, Blocks.CARTOGRAPHY_TABLE);
		for (int y = -5; y <= 3; y++) {
			c.set(-13, y, 61, Blocks.IRON_BARS); // the main periscope
		}
		for (int x = -21; x <= -5; x++) {
			if (x % 2 == 0) {
				c.set(x, -5, 63, Blocks.POLISHED_BLACKSTONE);
				c.set(x, -4, 63, x % 4 == 0 ? s(Blocks.LIGHT_BLUE_STAINED_GLASS) : s(Blocks.RED_STAINED_GLASS));
			}
		}
		for (int z = 49; z <= 61; z += 4) {
			redLamp(-23, 1, z, Direction.WEST);
			redLamp(-3, 1, z, Direction.EAST);
		}
		barrel(-21, -5, 48, 2);
		barrel(-5, -5, 48, 1);
		// the strongbox room
		c.set(SEAL.getX(), SEAL.getY(), SEAL.getZ(), facing(SubPenBlocks.SEAL, Direction.NORTH));
		barrel(-16, -5, 68, 2);
		barrel(-10, -5, 68, 2);
		c.set(-14, -5, 68, Blocks.GOLD_BLOCK);
		c.set(-12, -5, 68, Blocks.GOLD_BLOCK);
		// the periscope and radio mast poking out of the ridge over the bunker
		for (int y = 4; y <= 14; y++) {
			c.set(-13, y, 61, y < 12 ? s(Blocks.IRON_BARS) : s(Blocks.LIGHTNING_ROD));
		}
		for (int y = 4; y <= 13; y++) {
			c.set(-9, y, 52, Blocks.IRON_BARS);
		}
	}

	private void crew() {
		// dive room
		guard(SubPenGuards.Role.MERC, 19, 1, 9, Direction.WEST, 10);
		guard(SubPenGuards.Role.MERC, 13, 1, 10, Direction.EAST, 10);
		// corridor
		guard(SubPenGuards.Role.GUNNER, 4, 1, 7, Direction.EAST, 8);
		// torpedo bay
		guard(SubPenGuards.Role.MERC, 8, 1, 19, Direction.NORTH, 10);
		guard(SubPenGuards.Role.MERC, 12, 1, 25, Direction.NORTH, 10);
		guard(SubPenGuards.Role.GUNNER, 15, 1, 21, Direction.WEST, 10);
		// pump room
		guard(SubPenGuards.Role.MERC, 20, 1, 19, Direction.WEST, 6);
		// barracks
		guard(SubPenGuards.Role.SAILOR, 6, -7, 18, Direction.EAST, 12);
		guard(SubPenGuards.Role.SAILOR, 11, -7, 25, Direction.NORTH, 12);
		guard(SubPenGuards.Role.SAILOR, 15, -7, 20, Direction.WEST, 12);
		guard(SubPenGuards.Role.SAILOR, 6, -7, 26, Direction.EAST, 12);
		// control room
		guard(SubPenGuards.Role.MERC, 6, 1, 42, Direction.NORTH, 10);
		guard(SubPenGuards.Role.MERC, 12, 1, 38, Direction.WEST, 10);
		guard(SubPenGuards.Role.GUNNER, 13, 1, 43, Direction.WEST, 10);
		// the pen and the wreck
		guard(SubPenGuards.Role.SAILOR, -8, -5, 10, Direction.SOUTH, 16);
		guard(SubPenGuards.Role.SAILOR, -20, -5, 30, Direction.EAST, 16);
		guard(SubPenGuards.Role.SAILOR, -8, -5, 33, Direction.NORTH, 16);
		guard(SubPenGuards.Role.SAILOR, -20, -5, 14, Direction.EAST, 16);
		guard(SubPenGuards.Role.SAILOR, -14, -3, 25, Direction.NORTH, 8);
		guard(SubPenGuards.Role.SAILOR, -14, -3, 15, Direction.SOUTH, 8);
		// the bunker
		guard(SubPenGuards.Role.MERC, -19, -5, 52, Direction.EAST, 12);
		guard(SubPenGuards.Role.GUNNER, -7, -5, 52, Direction.WEST, 12);
		boss();
	}
}
