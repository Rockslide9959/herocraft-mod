package com.projecthero.mod.incursion.battleworld;

import java.util.LinkedHashMap;
import java.util.Map;

import com.projecthero.mod.doctordoom.ThroneWorld;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: God Emperor Doom's hall under the stars, from the preview "18 The castle door": a white floor with gold lines, a white and gold throne
 * twenty blocks high on its steps, and pieces of the worlds he broke adrift round it. Drawn from one plan, so that everything he rewrites can be
 * put back exactly.
 */
public final class GodArena {
	/** The floor's middle; people stand at its y. */
	public static final BlockPos O = new BlockPos(4000, 100, 0);
	public static final int R = 30;
	/** The seat's middle, from {@link #O}. */
	public static final Vec3 SEAT = new Vec3(.5, 9, -20.6);
	/** Where the sources light up. */
	static final int[][] SPOTS = { { 0, 20 }, { -19, 2 }, { 19, 2 } };
	private static Map<BlockPos, BlockState> plan;

	private GodArena() {
	}

	private static void put(Map<BlockPos, BlockState> m, int x, int y, int z, Block b) {
		m.put(O.offset(x, y, z), b.defaultBlockState());
	}

	private static void box(Map<BlockPos, BlockState> m, int x0, int y0, int z0, int x1, int y1, int z1, Block b) {
		for (int x = x0; x <= x1; x++) {
			for (int y = y0; y <= y1; y++) {
				for (int z = z0; z <= z1; z++) {
					put(m, x, y, z, b);
				}
			}
		}
	}

	public static synchronized Map<BlockPos, BlockState> plan() {
		if (plan != null) {
			return plan;
		}
		Map<BlockPos, BlockState> m = new LinkedHashMap<>();
		for (int x = -R; x <= R; x++) {
			for (int z = -R; z <= R; z++) {
				double d = Math.hypot(x, z);
				if (d > R) {
					continue;
				}
				double a = Math.atan2(z, x) / Math.PI * 6;
				boolean gold = d > R - 1.3 || Math.abs(d - 9) < .5 || Math.abs(d - 20) < .5 || d > 9 && Math.abs(a - Math.rint(a)) * Math.PI / 6 * d < .55;
				put(m, x, -1, z, gold ? Blocks.GOLD_BLOCK : (x * 31 + z * 17 & 7) == 0 ? Blocks.QUARTZ_BRICKS : Blocks.SMOOTH_QUARTZ);
				put(m, x, -2, z, Blocks.QUARTZ_BLOCK);
				if (d < R - 5) {
					put(m, x, -3, z, Blocks.CALCITE);
				}
				if (d < R - 13) {
					put(m, x, -4, z, Blocks.CALCITE);
				}
			}
		}
		for (int[] s : SPOTS) { // a gold ring round each place of a source
			for (int x = -2; x <= 2; x++) {
				for (int z = -2; z <= 2; z++) {
					double d = Math.hypot(x, z);
					if (d < 2.6) {
						put(m, s[0] + x, -1, s[1] + z, d > 1.6 ? Blocks.GOLD_BLOCK : Blocks.CHISELED_QUARTZ_BLOCK);
					}
				}
			}
		}
		// the steps, the seat, the arms and the tall back
		for (int i = 0; i < 7; i++) {
			box(m, -9 + i / 2, i, -27, 9 - i / 2, i, -14 - i / 2, Blocks.SMOOTH_QUARTZ);
		}
		box(m, -5, 7, -26, 5, 8, -18, Blocks.SMOOTH_QUARTZ);
		for (int s = -1; s <= 1; s += 2) {
			box(m, s * 6, 6, -26, s * 6, 11, -18, Blocks.GOLD_BLOCK);
			box(m, s * 6, 12, -26, s * 6, 21, -25, Blocks.GOLD_BLOCK);
			for (int z = 24; z >= -12; z -= 12) { // pillars along the rim
				int x = s * (int) Math.round(Math.sqrt((R - 2) * (R - 2) - z * z));
				box(m, x - 1, 0, z - 1, x + 1, 0, z + 1, Blocks.GOLD_BLOCK);
				box(m, x, 1, z, x, 9, z, Blocks.QUARTZ_PILLAR);
				box(m, x - 1, 10, z - 1, x + 1, 10, z + 1, Blocks.GOLD_BLOCK);
				put(m, x, 11, z, Blocks.PEARLESCENT_FROGLIGHT);
			}
		}
		box(m, -5, 9, -26, 5, 21, -26, Blocks.WHITE_CONCRETE);
		box(m, -6, 22, -26, 6, 24, -25, Blocks.GOLD_BLOCK);
		for (int x = -6; x <= 6; x += 3) {
			box(m, x, 25, -26, x, 27 - Math.abs(x) / 3, -25, Blocks.GOLD_BLOCK);
		}
		// pieces of his worlds
		Block[][] kinds = { { Blocks.GRASS_BLOCK, Blocks.DIRT, Blocks.STONE }, { Blocks.SNOW_BLOCK, Blocks.PACKED_ICE, Blocks.STONE }, { Blocks.RED_CONCRETE_POWDER, Blocks.RED_TERRACOTTA, Blocks.TERRACOTTA }, { Blocks.SOUL_SOIL, Blocks.SOUL_SAND, Blocks.BLACKSTONE },
				{ Blocks.STONE_BRICKS, Blocks.GRAY_CONCRETE, Blocks.DEEPSLATE } };
		int[][] at = { { -40, 12, -30, 0 }, { 42, 16, -26, 2 }, { -46, 6, 12, 1 }, { 45, 4, 20, 3 }, { -18, 22, -52, 4 }, { 22, 18, -54, 1 }, { 6, 10, 50, 0 }, { -30, 20, 42, 2 } };
		for (int[] i : at) {
			int r = 7;
			for (int x = -r; x <= r; x++) {
				for (int z = -r; z <= r; z++) {
					double d = Math.hypot(x, z) + Lands.noise((x + i[0]) * .4, (z + i[2]) * .4) * 2.4 - 1.2;
					for (int y = 0; d < r && y <= (r - d) * 1.5; y++) {
						put(m, i[0] + x, i[1] - y, i[2] + z, kinds[i[3]][y == 0 ? 0 : y < 3 ? 1 : 2]);
					}
				}
			}
			if (i[3] == 0) {
				for (int q = 0; q < 2; q++) {
					box(m, i[0] - 3 + q * 5, i[1] + 1, i[2] + q * 2, i[0] - 3 + q * 5, i[1] + 3, i[2] + q * 2, Blocks.OAK_LOG);
					box(m, i[0] - 4 + q * 5, i[1] + 3, i[2] - 1 + q * 2, i[0] - 2 + q * 5, i[1] + 5, i[2] + 1 + q * 2, Blocks.OAK_WOOD);
				}
			}
		}
		plan = m;
		return m;
	}

	/** Everything stands as drawn, nothing else round it. */
	static ServerLevel build(MinecraftServer server) {
		ServerLevel level = ThroneWorld.level(server);
		if (level == null) {
			return null;
		}
		Map<BlockPos, BlockState> m = plan();
		BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
		BlockState air = Blocks.AIR.defaultBlockState();
		for (int x = -R - 2; x <= R + 2; x++) {
			for (int z = -R - 2; z <= R + 2; z++) {
				for (int y = -4; y < 30; y++) {
					at.set(O.getX() + x, O.getY() + y, O.getZ() + z);
					if (!m.containsKey(at) && !level.getBlockState(at).isAir()) {
						level.setBlock(at, air, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
					}
				}
			}
		}
		m.forEach((pos, s) -> {
			if (level.getBlockState(pos) != s) {
				level.setBlock(pos, s, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
			}
		});
		return level;
	}

	static void sendIn(ServerLevel level, ServerPlayer p, int i, int of) {
		double x = (i - (of - 1) * .5) * 2.4;
		p.teleportTo(level, O.getX() + .5 + Math.max(-12, Math.min(12, x)), O.getY() + .1, O.getZ() + 12.5, 180, 0);
		p.resetFallDistance();
	}

	/** Never erased or rewritten: the middle, the places of the sources, the throne, and stones to stand on between them. */
	static boolean stays(int x, int z) {
		for (int[] s : SPOTS) {
			if (Math.hypot(x - s[0], z - s[1]) < 4) {
				return true;
			}
		}
		for (int i = 0; i < 6; i++) {
			double a = Math.PI / 6 + i * Math.PI / 3;
			if (Math.hypot(x - Math.cos(a) * 14, z - Math.sin(a) * 14) < 3) {
				return true;
			}
		}
		return Math.hypot(x, z) < 7.5 || z <= -13 && Math.abs(x) <= 10;
	}
}
