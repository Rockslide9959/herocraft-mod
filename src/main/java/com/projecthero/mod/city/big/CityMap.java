package com.projecthero.mod.city.big;

import java.io.ByteArrayOutputStream;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;

/**
 * A big City seen from above, for the City Table and the Crime Board: drawn from the plan alone, with the shadows of the
 * towers, on a worker thread the first time somebody asks. One map colour and one shade (0-255, 170 is flat ground in the
 * sun) per block.
 */
public final class CityMap {
	public record Image(int size, byte[] packed) {
	}

	private static final Map<Long, CompletableFuture<Image>> DRAWN = new ConcurrentHashMap<>();
	private static final int MOST = 640;

	private CityMap() {
	}

	/** The map, or null while it is still being drawn. */
	public static Image of(CityPlan p) {
		CompletableFuture<Image> f = DRAWN.computeIfAbsent(p.id(), k -> CompletableFuture.supplyAsync(() -> draw(p), net.minecraft.Util.backgroundExecutor()).exceptionally(e -> {
			ProjectHeroMod.LOGGER.error("[City] can't draw the map", e);
			return null;
		}));
		return f.getNow(null);
	}

	static Image draw(CityPlan p) {
		int n = p.size;
		byte[] colour = new byte[n * n];
		short[] height = new short[n * n];
		for (int cz = (p.cz - p.half) >> 4; cz <= (p.cz + p.half - 1) >> 4; cz++) {
			for (int cx = (p.cx - p.half) >> 4; cx <= (p.cx + p.half - 1) >> 4; cx++) {
				ChunkCanvas c = CityPainter.paint(p, cx, cz, null);
				for (int i = 0; i < 256; i++) {
					int a = (cx << 4) + (i & 15) - p.cx + p.half;
					int b = (cz << 4) + (i >> 4) - p.cz + p.half;
					if (a < 0 || b < 0 || a >= n || b >= n) {
						continue;
					}
					for (int row = c.height - 1; row >= 0; row--) {
						BlockState s = c.cells[row << 8 | i];
						if (s == null || s.isAir()) {
							continue;
						}
						MapColor m = s.getMapColor(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
						if (m == MapColor.NONE) {
							if (!s.is(net.fabricmc.fabric.api.tag.convention.v2.ConventionalBlockTags.GLASS_BLOCKS)) {
								continue; // a pane, a rail, a torch
							}
							m = MapColor.COLOR_LIGHT_BLUE;
						}
						colour[b * n + a] = (byte) m.id;
						height[b * n + a] = (short) (c.minY + row + (s.getBlock() instanceof LeavesBlock ? -1 : 0));
						break;
					}
				}
			}
		}
		byte[] shade = new byte[n * n];
		for (int b = 0; b < n; b++) {
			for (int a = 0; a < n; a++) {
				int h = height[b * n + a];
				double s = 170;
				if (a > 0 && b > 0) { // edges towards the sun are bright, those away from it dark
					int d = h - height[(b - 1) * n + a - 1];
					s += Math.clamp(d * 14, -34, 40);
				}
				for (int k = 1; k < 44 && k <= a && k <= b; k++) { // is something high in the way of the sun (north-west)?
					if (height[(b - k) * n + a - k] - h > k * 1.5) {
						s *= 0.66;
						break;
					}
				}
				shade[b * n + a] = (byte) (int) s;
			}
		}
		int by = (n + MOST - 1) / MOST;
		int size = n / by;
		byte[] out = new byte[size * size * 2];
		for (int b = 0; b < size; b++) {
			for (int a = 0; a < size; a++) {
				out[b * size + a] = colour[b * by * n + a * by];
				out[size * size + b * size + a] = shade[b * by * n + a * by];
			}
		}
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		try (DeflaterOutputStream z = new DeflaterOutputStream(bytes, new Deflater(9))) {
			z.write(out);
		} catch (java.io.IOException e) {
			throw new IllegalStateException(e);
		}
		return new Image(size, bytes.toByteArray());
	}

	static void clear() {
		DRAWN.clear();
	}
}
