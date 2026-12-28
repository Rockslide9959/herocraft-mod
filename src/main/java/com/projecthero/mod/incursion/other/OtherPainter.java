package com.projecthero.mod.incursion.other;

import com.projecthero.mod.city.big.ChunkCanvas;
import com.projecthero.mod.city.big.CityPainter;
import com.projecthero.mod.city.big.CityPlan;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** v0.18.11: one chunk of another Earth: sea and land, the City as its own painter draws it, and the laboratory on top. */
final class OtherPainter {
	static final int MIN_Y = -64, HEIGHT = 384;
	private static final BlockState AIR = Blocks.AIR.defaultBlockState(), STONE = Blocks.STONE.defaultBlockState(), DIRT = Blocks.DIRT.defaultBlockState(), GRASS = Blocks.GRASS_BLOCK.defaultBlockState(), SAND = Blocks.SAND.defaultBlockState(),
			WATER = Blocks.WATER.defaultBlockState();
	final BlockState[] cells = new BlockState[HEIGHT << 8];
	private final OtherPlan plan;
	private final int x0, z0;

	private OtherPainter(OtherPlan plan, int x0, int z0) {
		this.plan = plan;
		this.x0 = x0;
		this.z0 = z0;
	}

	/** The chunk, or null where there is only sea floor and sea, which costs nothing to work out again. */
	static OtherPainter paint(int chunkX, int chunkZ) {
		OtherPlan plan = OtherPlan.of(OtherPlan.numberAt((chunkX << 4) + 8));
		OtherPainter p = new OtherPainter(plan, chunkX << 4, chunkZ << 4);
		int[] natural = new int[256];
		for (int i = 0; i < 256; i++) {
			int h = (int) Math.floor(OtherPlan.height(p.x0 + (i & 15) - plan.middleX(), p.z0 + (i >> 4)));
			natural[i] = h;
			for (int y = MIN_Y; y <= Math.max(h, OtherPlan.SEA); y++) {
				p.put(i, y, y == MIN_Y ? Blocks.BEDROCK.defaultBlockState() : y > h ? WATER : y < h - 3 ? STONE : h <= OtherPlan.SEA + 1 ? SAND : y == h ? GRASS : DIRT);
			}
		}
		CityPlan city = plan.city;
		if (city.covers(chunkX, chunkZ, 0)) {
			ChunkCanvas c = CityPainter.paint(city, chunkX, chunkZ, natural);
			for (int i = 0; i < 256; i++) {
				int clear = c.clearAbove(i);
				for (int y = MIN_Y; y < MIN_Y + HEIGHT; y++) {
					BlockState s = y >= c.minY && y < c.minY + c.height ? c.atWorld(p.x0 + (i & 15), y, p.z0 + (i >> 4)) : null;
					if (s != null) {
						p.put(i, y, s);
					} else if (clear != Integer.MAX_VALUE && y > clear) {
						p.put(i, y, AIR);
					}
				}
			}
		}
		p.laboratory();
		p.square();
		return p;
	}

	private void put(int i, int y, BlockState s) {
		if (y >= MIN_Y && y < MIN_Y + HEIGHT) {
			cells[y - MIN_Y << 8 | i] = s;
		}
	}

	private void set(int x, int y, int z, BlockState s) {
		int a = x - x0, b = z - z0;
		if ((a & -16) == 0 && (b & -16) == 0) {
			put(b << 4 | a, y, s);
		}
	}

	private BlockState get(int x, int y, int z) {
		int a = x - x0, b = z - z0;
		return (a & -16) != 0 || (b & -16) != 0 || y < MIN_Y || y >= MIN_Y + HEIGHT ? null : cells[y - MIN_Y << 8 | b << 4 | a];
	}

	private void set(int x, int y, int z, Block s) {
		set(x, y, z, s.defaultBlockState());
	}

	private boolean near(BlockPos p, int r) {
		return p.getX() + r >= x0 && p.getX() - r <= x0 + 15 && p.getZ() + r >= z0 && p.getZ() - r <= z0 + 15;
	}

	/** The deck with its low rail, the pillars that carry it, and the glass laboratory at its back. */
	private void laboratory() {
		BlockPos o = plan.roof;
		if (!near(o, 24)) {
			return;
		}
		int fl = o.getY() - 1;
		for (int dx = -OtherPlan.DECK_X; dx <= OtherPlan.DECK_X; dx++) {
			for (int dz = -OtherPlan.DECK_N; dz <= OtherPlan.DECK_S; dz++) {
				int x = o.getX() + dx, z = o.getZ() + dz;
				boolean rim = Math.abs(dx) == OtherPlan.DECK_X || dz == -OtherPlan.DECK_N || dz == OtherPlan.DECK_S;
				for (int y = fl + 1; y < fl + 34; y++) {
					set(x, y, z, AIR);
				}
				boolean strip = Math.abs(dx) == 7 && dz > -8 && dz < 14 || dz == 14 && Math.abs(dx) <= 7;
				set(x, fl, z, rim ? Blocks.POLISHED_BLACKSTONE.defaultBlockState() : strip ? Blocks.RED_CONCRETE.defaultBlockState()
						: (dx * 7 + dz * 3 & 7) == 0 ? Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState() : Blocks.GRAY_CONCRETE.defaultBlockState());
				set(x, fl - 1, z, Blocks.POLISHED_DEEPSLATE);
				if (rim) {
					set(x, fl + 1, z, Blocks.POLISHED_BLACKSTONE_WALL);
				}
				if (Math.abs(dx) == OtherPlan.DECK_X - 1 && (dz == -OtherPlan.DECK_N + 1 || dz == OtherPlan.DECK_S - 1 || dz == 0)) { // down to whatever carries it
					for (int y = fl - 2; y > fl - 60; y--) {
						BlockState s = get(x, y, z);
						if (s != null && !s.isAir() && s.getFluidState().isEmpty()) {
							break;
						}
						set(x, y, z, Blocks.POLISHED_DEEPSLATE);
					}
				}
			}
		}
		for (int dx = -9; dx <= 9; dx++) { // the glass room: 19 wide, 10 deep, open towards the deck
			for (int dz = -18; dz <= -8; dz++) {
				int x = o.getX() + dx, z = o.getZ() + dz;
				boolean wall = Math.abs(dx) == 9 || dz == -18 || dz == -8, post = wall && (Math.abs(dx) % 6 == 3 && (dz == -18 || dz == -8) || (dz == -13) || Math.abs(dx) == 9 && (dz == -18 || dz == -8));
				boolean door = dz == -8 && Math.abs(dx) < 3;
				for (int y = 1; y <= 6; y++) {
					if (wall && !(door && y < 5)) {
						set(x, fl + y, z, post ? Blocks.POLISHED_BLACKSTONE_BRICKS : y == 1 ? Blocks.BLACK_CONCRETE : Blocks.GRAY_STAINED_GLASS);
					}
				}
				set(x, fl + 7, z, wall ? Blocks.POLISHED_BLACKSTONE : (dx & 3) == 0 && (dz & 3) == 0 ? Blocks.SEA_LANTERN : Blocks.BLACK_CONCRETE);
				if (!wall) {
					set(x, fl, z, Math.abs(dx) + Math.abs(dz + 13) == 3 ? Blocks.RED_CONCRETE : Blocks.WHITE_CONCRETE);
				}
			}
		}
		int bx = o.getX(), bz = o.getZ() - 17;
		for (int dx = -7; dx <= 7; dx++) { // machines along the back wall
			set(bx + dx, fl + 1, bz, dx % 3 == 0 ? Blocks.LODESTONE.defaultBlockState() : Blocks.BLAST_FURNACE.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, net.minecraft.core.Direction.SOUTH));
			set(bx + dx, fl + 2, bz, dx % 3 == 0 ? Blocks.REDSTONE_LAMP.defaultBlockState().setValue(BlockStateProperties.LIT, true) : Blocks.IRON_TRAPDOOR.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, net.minecraft.core.Direction.SOUTH).setValue(BlockStateProperties.OPEN, true));
		}
		for (int s = -1; s <= 1; s += 2) { // four tanks, his arms are grown in them
			for (int k = 0; k < 2; k++) {
				int x = bx + s * 7, z = o.getZ() - 15 + k * 4;
				set(x, fl + 1, z, Blocks.POLISHED_BLACKSTONE);
				set(x, fl + 2, z, Blocks.RED_STAINED_GLASS);
				set(x, fl + 3, z, Blocks.RED_STAINED_GLASS);
				set(x, fl + 4, z, Blocks.SHROOMLIGHT);
			}
		}
		lift(plan.liftHigh);
	}

	private void lift(BlockPos p) {
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				set(p.getX() + dx, p.getY() - 1, p.getZ() + dz, dx == 0 && dz == 0 ? OtherItems.LIFT : Blocks.POLISHED_BLACKSTONE);
				for (int y = 0; y < 3; y++) {
					set(p.getX() + dx, p.getY() + y, p.getZ() + dz, AIR);
				}
			}
		}
	}

	/** The square where one arrives: level, paved, and empty for the machine. */
	private void square() {
		if (near(plan.liftLow, 2)) {
			lift(plan.liftLow);
		}
		BlockPos o = plan.square;
		if (!near(o, 8)) {
			return;
		}
		for (int dx = -7; dx <= 7; dx++) {
			for (int dz = -7; dz <= 7; dz++) {
				double r = Math.hypot(dx, dz);
				if (r > 7.4) {
					continue;
				}
				int x = o.getX() + dx, z = o.getZ() + dz;
				set(x, o.getY() - 1, z, r > 6.4 ? Blocks.POLISHED_BLACKSTONE : r > 2.4 && r < 3.5 ? Blocks.RED_CONCRETE : Blocks.SMOOTH_STONE);
				for (int y = 0; y < 14; y++) {
					set(x, o.getY() + y, z, AIR);
				}
			}
		}
	}
}
