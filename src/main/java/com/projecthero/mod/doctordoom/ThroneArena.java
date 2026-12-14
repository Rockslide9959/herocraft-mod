package com.projecthero.mod.doctordoom;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7: Doom's throne-world arena -- a floating disc made like a patchwork of the mod's worlds: six wedges (the Overworld, the
 * Moon, Mars, Viltrum, Apokolips and the Galactus orbit), black seams between them, a rim, green-lit pillars, a raised dais in the
 * middle and Doom's throne at the north edge. Built from a fixed <b>plan</b> ({@link #plan}), so it can be rewritten and restored
 * exactly:
 * <ul>
 *   <li>{@link #rewrite} (God Emperor Doom, phase 5) drops the floor away to void islands -- it only removes plan blocks that still
 *       hold the plan's state, so a block a player placed is never broken;</li>
 *   <li>{@link #restore} fills every plan position that is air or still the plan's block; a player's block is left alone.</li>
 * </ul>
 * Mod blocks are looked up by id with vanilla fallbacks, so the arena builds even if a space block is renamed.
 */
public final class ThroneArena {
	public static final int RADIUS = 30;
	private static final int SECTORS = 6;
	private static final int ISLANDS = 7;

	private ThroneArena() {
	}

	private static BlockState block(String id, Block fallback) {
		ResourceLocation rl = ResourceLocation.tryParse(id);
		Block b = rl == null ? null : BuiltInRegistries.BLOCK.getOptional(rl).orElse(null);
		return (b == null || b == Blocks.AIR ? fallback : b).defaultBlockState();
	}

	/** The six worlds, each a palette of three floor blocks. */
	private static BlockState[][] palettes() {
		return new BlockState[][] {
				{ Blocks.GRASS_BLOCK.defaultBlockState(), Blocks.MOSSY_STONE_BRICKS.defaultBlockState(), Blocks.STONE_BRICKS.defaultBlockState() },
				{ block("projecthero:moon_rock", Blocks.END_STONE), block("projecthero:moon_powder", Blocks.WHITE_CONCRETE_POWDER),
						block("projecthero:moon_rock_bricks", Blocks.END_STONE_BRICKS) },
				{ block("projecthero:martian_rock", Blocks.RED_SANDSTONE), block("projecthero:martian_sand", Blocks.RED_SAND),
						block("projecthero:martian_rock_bricks", Blocks.CUT_RED_SANDSTONE) },
				{ Blocks.RED_TERRACOTTA.defaultBlockState(), block("projecthero:viltrumite_hull", Blocks.TERRACOTTA),
						Blocks.SMOOTH_RED_SANDSTONE.defaultBlockState() },
				{ Blocks.BLACKSTONE.defaultBlockState(), Blocks.MAGMA_BLOCK.defaultBlockState(), Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState() },
				{ Blocks.OBSIDIAN.defaultBlockState(), Blocks.PURPUR_BLOCK.defaultBlockState(), Blocks.CRYING_OBSIDIAN.defaultBlockState() } };
	}

	/** Every block of the arena around {@code origin} (the floor's top surface is at {@code origin.y - 1}). */
	public static Map<BlockPos, BlockState> plan(BlockPos origin, int radius) {
		Map<BlockPos, BlockState> out = new LinkedHashMap<>();
		BlockState[][] pal = palettes();
		BlockState seam = Blocks.POLISHED_BLACKSTONE.defaultBlockState();
		BlockState rim = Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
		BlockState under = Blocks.DEEPSLATE_TILES.defaultBlockState();
		int dais = Math.max(2, radius / 5);
		int r2 = radius * radius;
		for (int dx = -radius; dx <= radius; dx++) {
			for (int dz = -radius; dz <= radius; dz++) {
				int d2 = dx * dx + dz * dz;
				if (d2 > r2) {
					continue;
				}
				double d = Math.sqrt(d2);
				BlockPos top = origin.offset(dx, -1, dz);
				BlockState s;
				if (d >= radius - 1.2) {
					s = rim;
				} else if (d <= dais + 1.0) {
					s = d <= dais ? Blocks.POLISHED_DEEPSLATE.defaultBlockState() : Blocks.GREEN_STAINED_GLASS.defaultBlockState();
				} else {
					double a = (Math.atan2(dz, dx) + Math.PI) / (Math.PI * 2) * SECTORS; // 0..6
					double edge = Math.abs(a - Math.round(a)) * (Math.PI * 2 / SECTORS) * d; // blocks from the nearest seam
					if (edge < 0.8) {
						s = seam;
					} else {
						BlockState[] p = pal[Math.floorMod((int) Math.floor(a), SECTORS)];
						int h = Math.floorMod(dx * 31 + dz * 17 + (dx ^ dz) * 7, 11);
						s = h < 6 ? p[0] : h < 9 ? p[1] : p[2];
					}
				}
				out.put(top, s);
				out.put(top.below(), under);
			}
		}
		// the dais: one step up in the middle
		for (int dx = -dais; dx <= dais; dx++) {
			for (int dz = -dais; dz <= dais; dz++) {
				if (dx * dx + dz * dz <= dais * dais) {
					out.put(origin.offset(dx, 0, dz), dx * dx + dz * dz >= (dais - 1) * (dais - 1) ? Blocks.GOLD_BLOCK.defaultBlockState()
							: Blocks.POLISHED_DEEPSLATE.defaultBlockState());
				}
			}
		}
		if (radius >= 12) {
			// pillars on the rim, lit green
			for (int i = 0; i < 8; i++) {
				double a = i * Math.PI / 4 + Math.PI / 8;
				int px = (int) Math.round(Math.cos(a) * (radius - 3));
				int pz = (int) Math.round(Math.sin(a) * (radius - 3));
				for (int y = 0; y < 6; y++) {
					out.put(origin.offset(px, y, pz), Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState());
				}
				out.put(origin.offset(px, 6, pz), Blocks.VERDANT_FROGLIGHT.defaultBlockState());
			}
			// the throne at the north edge: a platform, a gold seat, a tall back with emeralds
			int tz = -(radius - 6);
			for (int dx = -3; dx <= 3; dx++) {
				for (int dz = -1; dz <= 2; dz++) {
					out.put(origin.offset(dx, 0, tz + dz), Blocks.POLISHED_BLACKSTONE.defaultBlockState());
				}
			}
			for (int dx = -1; dx <= 1; dx++) {
				out.put(origin.offset(dx, 1, tz), Blocks.GOLD_BLOCK.defaultBlockState());
				for (int y = 1; y <= 4; y++) {
					out.put(origin.offset(dx, y, tz - 1), y == 4 && dx == 0 ? Blocks.EMERALD_BLOCK.defaultBlockState()
							: Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState());
				}
			}
			out.put(origin.offset(-2, 1, tz), Blocks.POLISHED_BLACKSTONE_WALL.defaultBlockState());
			out.put(origin.offset(2, 1, tz), Blocks.POLISHED_BLACKSTONE_WALL.defaultBlockState());
			out.put(origin.offset(0, 5, tz - 1), Blocks.GOLD_BLOCK.defaultBlockState());
		}
		return out;
	}

	/** The islands that survive the rewrite: their centres (the dais is one too). */
	public static List<Vec3> islands(BlockPos origin, int radius) {
		List<Vec3> out = new ArrayList<>();
		out.add(Vec3.atBottomCenterOf(origin));
		for (int i = 0; i < ISLANDS; i++) {
			double a = i * Math.PI * 2 / ISLANDS;
			out.add(Vec3.atBottomCenterOf(origin).add(Math.cos(a) * radius * 0.62, 0, Math.sin(a) * radius * 0.62));
		}
		return out;
	}

	public static double islandRadius(int radius) {
		return Math.max(1.5, radius * 0.15);
	}

	/** Columns where gravity flips (phase 5): between islands. */
	public static List<Vec3> gravityZones(BlockPos origin, int radius) {
		List<Vec3> out = new ArrayList<>();
		for (int i : new int[] { 1, 4 }) {
			double a = (i + 0.5) * Math.PI * 2 / ISLANDS;
			out.add(Vec3.atBottomCenterOf(origin).add(Math.cos(a) * radius * 0.62, 0, Math.sin(a) * radius * 0.62));
		}
		return out;
	}

	/** Circles where no power works (phase 5): on two of the islands. */
	public static List<Vec3> nullZones(BlockPos origin, int radius) {
		List<Vec3> isl = islands(origin, radius);
		return List.of(isl.get(3), isl.get(6));
	}

	private static boolean keptByRewrite(BlockPos origin, int radius, BlockPos pos) {
		if (pos.getY() >= origin.getY()) {
			return true; // the dais, pillars and the throne stay (floating)
		}
		double ir = islandRadius(radius);
		double dais = Math.max(2, radius / 5) + 1.0;
		List<Vec3> isl = islands(origin, radius);
		for (int i = 0; i < isl.size(); i++) {
			Vec3 c = isl.get(i);
			double dx = pos.getX() + 0.5 - c.x, dz = pos.getZ() + 0.5 - c.z;
			double r = i == 0 ? Math.max(ir, dais) : ir;
			if (dx * dx + dz * dz <= r * r) {
				return true;
			}
		}
		// the throne platform's floor stays under it
		int tz = -(radius - 6);
		return radius >= 12 && Math.abs(pos.getX() - origin.getX()) <= 3 && Math.abs(pos.getZ() - origin.getZ() - tz) <= 2;
	}

	/** Builds (or mends) the arena: fills every plan position that is air or already the plan's block. Returns blocks set. */
	public static int restore(ServerLevel level, BlockPos origin, int radius) {
		int n = 0;
		for (Map.Entry<BlockPos, BlockState> e : plan(origin, radius).entrySet()) {
			BlockState now = level.getBlockState(e.getKey());
			if (now.isAir() && now != e.getValue()) {
				level.setBlock(e.getKey(), e.getValue(), Block.UPDATE_CLIENTS);
				n++;
			}
		}
		return n;
	}

	/** God Emperor Doom rewrites the arena: the floor drops away to void islands. Only plan blocks still intact are removed. */
	public static int rewrite(ServerLevel level, BlockPos origin, int radius) {
		int n = 0;
		for (Map.Entry<BlockPos, BlockState> e : plan(origin, radius).entrySet()) {
			if (!keptByRewrite(origin, radius, e.getKey()) && level.getBlockState(e.getKey()) == e.getValue()) {
				level.setBlock(e.getKey(), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
				n++;
			}
		}
		return n;
	}

	/** True when every plan position holds its plan block (tests). */
	public static boolean intact(ServerLevel level, BlockPos origin, int radius) {
		for (Map.Entry<BlockPos, BlockState> e : plan(origin, radius).entrySet()) {
			if (level.getBlockState(e.getKey()) != e.getValue()) {
				return false;
			}
		}
		return true;
	}
}
