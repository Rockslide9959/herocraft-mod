package com.projecthero.mod.antman;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.projecthero.mod.hulk.HulkCombat;
import com.projecthero.mod.hulk.HulkConfig;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 round 10 (user: "some of their abilities should cos destruction aswell"): Giant-Man breaks the ground with Stomp, Hammer
 * Fist, Fault Line, Titan Drop and Rip &amp; Hurl. The Hulk's rules exactly ({@link HulkCombat#canBreakBlocks}: the Hulk's block-breaking
 * switch and mobGriefing; {@link HulkCombat#breakable}: never containers or other block entities, fluids, unbreakables or anything
 * harder than the Hulk may smash; spawn protection and claims through {@code mayInteract}; loaded chunks only), the Hulk's drop rule,
 * and a cap of {@link AntManConfig#BREAK_MAX} blocks a hit.
 */
public final class AntManTerrain {
	private AntManTerrain() {
	}

	public static boolean allowed(ServerLevel level) {
		return HulkCombat.canBreakBlocks(level);
	}

	/** A wide, shallow bowl round {@code c} (the top of the ground). Returns how many blocks broke. */
	public static int crater(ServerPlayer p, Vec3 c, double radius, double depth, int max) {
		ServerLevel level = p.serverLevel();
		if (!allowed(level) || radius <= 0.0) {
			return 0;
		}
		max = Math.min(max, AntManConfig.BREAK_MAX);
		int r = (int) Math.ceil(radius), d = (int) Math.ceil(depth);
		BlockPos centre = BlockPos.containing(c.x, c.y - 0.5, c.z);
		List<BlockPos> hits = new ArrayList<>();
		BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
		for (int x = -r; x <= r; x++) {
			for (int z = -r; z <= r; z++) {
				double h = (x * x + z * z) / (radius * radius);
				if (h > 1.0) {
					continue;
				}
				int deep = (int) Math.round(depth * (1.0 - h));
				for (int y = -deep; y <= 0; y++) {
					m.set(centre.getX() + x, centre.getY() + y, centre.getZ() + z);
					if (ok(p, level, m)) {
						hits.add(m.immutable());
					}
				}
				if (d >= 0 && h < 0.7) {
					m.set(centre.getX() + x, centre.getY() + 1, centre.getZ() + z); // the grass, flowers and snow on top
					if (ok(p, level, m)) {
						hits.add(m.immutable());
					}
				}
			}
		}
		hits.sort(Comparator.comparingDouble(b -> b.distSqr(centre)));
		return breakAll(p, level, hits, max);
	}

	/** A box of blocks round {@code c} (Rip &amp; Hurl tears these out). */
	public static int box(ServerPlayer p, Vec3 c, int half, int depth, int max) {
		ServerLevel level = p.serverLevel();
		if (!allowed(level)) {
			return 0;
		}
		BlockPos centre = BlockPos.containing(c.x, c.y - 0.5, c.z);
		List<BlockPos> hits = new ArrayList<>();
		BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
		for (int x = -half; x <= half; x++) {
			for (int z = -half; z <= half; z++) {
				for (int y = 1; y >= -depth + 1; y--) {
					m.set(centre.getX() + x, centre.getY() + y, centre.getZ() + z);
					if (ok(p, level, m)) {
						hits.add(m.immutable());
					}
				}
			}
		}
		return breakAll(p, level, hits, Math.min(max, AntManConfig.BREAK_MAX));
	}

	private static boolean ok(ServerPlayer p, ServerLevel level, BlockPos pos) {
		return level.isLoaded(pos) && level.mayInteract(p, pos) && HulkCombat.breakable(level, pos, level.getBlockState(pos));
	}

	private static int breakAll(ServerPlayer p, ServerLevel level, List<BlockPos> hits, int max) {
		int n = 0;
		for (BlockPos b : hits) {
			if (n >= max) {
				break;
			}
			BlockState st = level.getBlockState(b);
			if (n % 4 == 0) {
				level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, st), b.getX() + 0.5, b.getY() + 0.7, b.getZ() + 0.5, 4, 0.3, 0.3, 0.3,
						0.08);
			}
			level.destroyBlock(b, HulkConfig.world().dropBrokenBlocks && n % 3 == 0, p);
			n++;
		}
		return n;
	}
}
