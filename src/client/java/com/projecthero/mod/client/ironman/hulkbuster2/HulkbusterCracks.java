package com.projecthero.mod.client.ironman.hulkbuster2;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import org.joml.Matrix4f;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.ironman.hulkbuster2.HulkbusterClip;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Hulkbuster V2: the ground cracking under its boots and its stamp, drawn over the block tops pixel by pixel (no block is
 * changed). They run outwards in a blink, stay a while and fade.
 */
final class HulkbusterCracks {
	private static final int STAY_TICKS = 260, FADE_TICKS = 50;
	private static final int MOST = 12;

	/** One strip of dark pixels: x0..x1 along one row, its height, how far out it is and how dark. */
	private record Strip(float x0, float x1, float z, float y, float reach, float alpha) {
	}

	private record Crack(double x, double y, double z, long born, List<Strip> strips) {
	}

	private static final List<Crack> CRACKS = new ArrayList<>();

	private HulkbusterCracks() {
	}

	static void clear() {
		CRACKS.clear();
	}

	static void tick(ClientLevel level) {
		CRACKS.removeIf(c -> level.getGameTime() - c.born > STAY_TICKS);
	}

	/** A boot or the stamp came down: which spot, how wide (units) and which pattern, as in the preview. */
	static void landed(Player p, HulkbusterBuildView.Watch w, HulkbusterClip.Hit hit) {
		HulkbusterClip c = HulkbusterClip.get();
		if (w.build.air()) {
			return;
		}
		if ("slam".equals(hit.kind()) && hit.at() < c.beat("frame")) {
			boolean right = hit.at() <= c.beat("bootR");
			add(p, w, right ? -3.6f : 3.6f, c.behind, 15f, right ? 1 : 2);
		} else if ("stamp".equals(hit.kind())) {
			add(p, w, 3.6f, 0f, 30f, 3);
		}
	}

	private static void add(Player p, HulkbusterBuildView.Watch w, float ux, float uz, float radius, int seed) {
		ClientLevel level = (ClientLevel) p.level();
		Vec3 at = p.position().add(HulkbusterBuildView.fromFeet(new float[] { ux, 0f, uz }, w.build.yaw()));
		float blocks = radius * HulkbusterClip.UNIT;
		int x0 = Mth.floor((at.x - blocks) * 16), x1 = Mth.ceil((at.x + blocks) * 16), z0 = Mth.floor((at.z - blocks) * 16), z1 = Mth.ceil((at.z + blocks) * 16);
		Map<Long, Float> tops = new HashMap<>();
		List<Strip> out = new ArrayList<>();
		for (int z = z0; z < z1; z++) {
			int from = 0;
			float shade = 0f, top = 0f, reach = 0f;
			for (int x = x0; x <= x1; x++) {
				float a = 0f, y = 0f, r = 0f;
				if (x < x1) {
					float dx = (float) (((x + 0.5) / 16 - at.x) / HulkbusterClip.UNIT), dz = (float) (((z + 0.5) / 16 - at.z) / HulkbusterClip.UNIT);
					r = Mth.sqrt(dx * dx + dz * dz);
					a = shade(dx, dz, r, radius, seed);
					if (a > 0f) {
						int bx = Math.floorDiv(x, 16), bz = Math.floorDiv(z, 16);
						Float t = tops.computeIfAbsent(BlockPos.asLong(bx, 0, bz), k -> top(level, bx, at.y, bz));
						y = t;
						a = t.isNaN() ? 0f : a;
					}
				}
				if (shade > 0f && (a != shade || y != top || r - reach > 2f || reach - r > 2f)) {
					out.add(new Strip((float) (from / 16.0 - at.x), (float) (x / 16.0 - at.x), (float) (z / 16.0 - at.z), (float) (top - at.y), reach, shade));
					shade = 0f;
				}
				if (a > 0f && shade == 0f) {
					from = x;
					shade = a;
					top = y;
					reach = r;
				}
			}
		}
		if (CRACKS.size() >= MOST) {
			CRACKS.remove(0);
		}
		CRACKS.add(new Crack(at.x, at.y, at.z, level.getGameTime(), out));
	}

	/** The top of the solid block at the feet's level there, or NaN. */
	private static float top(ClientLevel level, int bx, double feet, int bz) {
		for (int dy = 0; dy >= -1; dy--) {
			BlockPos b = new BlockPos(bx, Mth.floor(feet - 0.01) + 1 + dy, bz);
			var shape = level.getBlockState(b).getCollisionShape(level, b);
			if (!shape.isEmpty() && shape.min(Direction.Axis.X) <= 0.01 && shape.max(Direction.Axis.X) >= 0.99 && shape.max(Direction.Axis.Y) <= 1.0) {
				double y = b.getY() + shape.max(Direction.Axis.Y);
				return Math.abs(y - feet) < 0.6 ? (float) y : Float.NaN;
			}
		}
		return Float.NaN;
	}

	/** The preview's own pattern: nine crooked rays, a broken ring, a bruised middle. */
	private static float shade(float x, float z, float r, float radius, int seed) {
		if (r > radius) {
			return 0f;
		}
		double a = Math.atan2(z, x) / 6.2832 * 9 + noise(r * 0.35f, seed * 7f) * 1.3 + seed * 0.37;
		double d = Math.abs(a - Math.round(a)) * r * 0.7;
		double w = 0.55 * (1 - r / radius) + 0.12;
		boolean ring = Math.abs(r - radius * 0.42 - 1.6 * noise(x * 0.4f, z * 0.4f + seed * 31f)) < 0.32 && hash((int) Math.round(a * 2), seed, 4) > 0.35f;
		return d < w || ring ? 0.7f : r < radius * 0.36f ? 0.2f : 0f;
	}

	static float hash(int a, int b, int c) {
		int h = a * 374761393 + b * 668265263 + c * 1274126177;
		h = (h ^ h >>> 13) * 1103515245;
		return ((h ^ h >>> 16) & 0xFFFFFF) / (float) 0x1000000;
	}

	private static float noise(float x, float y) {
		int ix = Mth.floor(x), iy = Mth.floor(y);
		float fx = x - ix, fy = y - iy;
		fx = fx * fx * (3 - 2 * fx);
		fy = fy * fy * (3 - 2 * fy);
		return Mth.lerp(fy, Mth.lerp(fx, hash(ix, iy, 9), hash(ix + 1, iy, 9)), Mth.lerp(fx, hash(ix, iy + 1, 9), hash(ix + 1, iy + 1, 9)));
	}

	static boolean any() {
		return !CRACKS.isEmpty();
	}

	static void render(ClientLevel level, Matrix4f m, VertexConsumer vc, Vec3 camera, float partial) {
		for (Iterator<Crack> it = CRACKS.iterator(); it.hasNext(); ) {
			Crack c = it.next();
			float age = level.getGameTime() - c.born + partial;
			float grown = Mth.clamp((age + 0.6f) / 2.5f, 0f, 1f) * 31f, fade = Mth.clamp((STAY_TICKS - age) / FADE_TICKS, 0f, 1f);
			float ox = (float) (c.x - camera.x), oy = (float) (c.y - camera.y) + 0.012f, oz = (float) (c.z - camera.z);
			for (Strip s : c.strips) {
				if (s.reach > grown) {
					continue;
				}
				float a = s.alpha * fade, y = oy + s.y;
				vc.addVertex(m, ox + s.x0, y, oz + s.z).setColor(0.03f, 0.03f, 0.035f, a);
				vc.addVertex(m, ox + s.x0, y, oz + s.z + 0.0625f).setColor(0.03f, 0.03f, 0.035f, a);
				vc.addVertex(m, ox + s.x1, y, oz + s.z + 0.0625f).setColor(0.03f, 0.03f, 0.035f, a);
				vc.addVertex(m, ox + s.x1, y, oz + s.z).setColor(0.03f, 0.03f, 0.035f, a);
			}
		}
	}
}
