package com.projecthero.mod.client.saiyan.scene;

import org.joml.Matrix4f;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.5 (user: "real Minecraft-style clouds"): the cutscenes' cloud deck in the vanilla clouds' own language -- the game's
 * {@code clouds.png} pattern, 12-block cells 4 blocks thick, flat shaded like vanilla's (top 1.0, sides 0.9 / 0.8, bottom 0.7), only
 * the faces open to the air. Drawn OPAQUE and writing depth, before the scene's glows: the sunbeam and the flashes depth-test
 * against them, so nothing additive shows through a cloud and there is no sorting at the beam's edges. Rolled in from both sides,
 * opened round a hole over the player, and blown outwards -- by moving, never by fading.
 */
final class SceneClouds {
	static final RenderType CLOUD = new CloudType();
	private static final float CELL = 12f, THICK = 4f;
	private static final int REACH = 10;
	private static boolean[] grid;
	private static int size = 1;

	private SceneClouds() {
	}

	/** The vanilla clouds pattern, read once (a plain checker if the texture can't be read). */
	private static boolean cell(int x, int z) {
		if (grid == null) {
			try (var in = Minecraft.getInstance().getResourceManager().open(ResourceLocation.withDefaultNamespace("textures/environment/clouds.png"));
					NativeImage img = NativeImage.read(in)) {
				size = img.getWidth();
				grid = new boolean[size * size];
				for (int i = 0; i < size; i++) {
					for (int j = 0; j < size; j++) {
						grid[j * size + i] = ((img.getPixelRGBA(i, j) >>> 24) & 0xFF) > 16;
					}
				}
			} catch (Exception e) {
				size = 8;
				grid = new boolean[64];
				for (int i = 0; i < 64; i++) {
					grid[i] = (i * 7 + i / 8 * 3) % 5 < 2;
				}
			}
		}
		return grid[Math.floorMod(z, size) * size + Math.floorMod(x, size)];
	}

	/**
	 * The deck {@code height} above {@code anchor}: {@code in} rolls it in from both sides along {@code side}, {@code hole} blocks round
	 * the anchor stay clear, {@code blow} pushes every cell outwards; {@code drift} moves the pattern like vanilla's wind.
	 */
	static void draw(MultiBufferSource buffers, Matrix4f m, Vec3 cam, Vec3 anchor, Vec3 side, double height, float in, float hole, float blow, float drift,
			int rgb, int seedX, int seedZ) {
		draw(buffers, m, cam, anchor, side, height, in, hole, blow, drift, rgb, seedX, seedZ, false);
	}

	/** {@code dense}: the pattern thickened (a cell is cloud if it or a neighbour is) -- an overcast sky of the same blocky shapes. */
	static void draw(MultiBufferSource buffers, Matrix4f m, Vec3 cam, Vec3 anchor, Vec3 side, double height, float in, float hole, float blow, float drift,
			int rgb, int seedX, int seedZ, boolean dense) {
		if (in <= 0.001f || blow >= 0.999f) {
			return;
		}
		VertexConsumer vc = buffers.getBuffer(CLOUD);
		double y0 = anchor.y + height;
		double slide = 150 * (1 - in) * (1 - in);
		double push = 140 * blow * blow;
		int shiftCells = (int) Math.floor(drift / CELL);
		double frac = drift - shiftCells * CELL;
		for (int i = -REACH; i <= REACH; i++) {
			for (int k = -REACH; k <= REACH; k++) {
				int tx = i + seedX + shiftCells, tz = k + seedZ;
				if (!filled(tx, tz, dense)) {
					continue;
				}
				double cx = i * CELL - frac, cz = k * CELL;
				double dist = Math.sqrt(cx * cx + cz * cz);
				if (dist < hole || dist > REACH * CELL) {
					continue;
				}
				// each half of the deck slides in from its own side; blown, each cell flies straight out from the middle
				double along = cx * side.x + cz * side.z;
				double ox = side.x * Math.signum(along == 0 ? 1 : along) * slide, oz = side.z * Math.signum(along == 0 ? 1 : along) * slide;
				if (dist > 0.1) {
					ox += cx / dist * push;
					oz += cz / dist * push;
				}
				float x0 = (float) (anchor.x + cx + ox - CELL / 2 - cam.x), z0 = (float) (anchor.z + cz + oz - CELL / 2 - cam.z);
				float x1 = x0 + CELL, z1 = z0 + CELL;
				float yb = (float) (y0 - cam.y), yt = yb + THICK;
				// faces only where the pattern has no neighbouring cell (as vanilla)
				quad(vc, m, x0, yt, z0, x0, yt, z1, x1, yt, z1, x1, yt, z0, rgb, 1.0f);
				quad(vc, m, x0, yb, z0, x1, yb, z0, x1, yb, z1, x0, yb, z1, rgb, 0.7f);
				if (!filled(tx - 1, tz, dense) || dist - CELL < hole) {
					quad(vc, m, x0, yb, z0, x0, yb, z1, x0, yt, z1, x0, yt, z0, rgb, 0.9f);
				}
				if (!filled(tx + 1, tz, dense) || dist - CELL < hole) {
					quad(vc, m, x1, yb, z0, x1, yt, z0, x1, yt, z1, x1, yb, z1, rgb, 0.9f);
				}
				if (!filled(tx, tz - 1, dense) || dist - CELL < hole) {
					quad(vc, m, x0, yb, z0, x0, yt, z0, x1, yt, z0, x1, yb, z0, rgb, 0.8f);
				}
				if (!filled(tx, tz + 1, dense) || dist - CELL < hole) {
					quad(vc, m, x0, yb, z1, x1, yb, z1, x1, yt, z1, x0, yt, z1, rgb, 0.8f);
				}
			}
		}
	}

	private static boolean filled(int x, int z, boolean dense) {
		return cell(x, z) || dense && (cell(x + 1, z) || cell(x, z + 1) || cell(x + 1, z + 1));
	}

	private static void quad(VertexConsumer vc, Matrix4f m, float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz, float dx,
			float dy, float dz, int rgb, float shade) {
		int r = Math.min(255, (int) (((rgb >> 16) & 0xFF) * shade)), g = Math.min(255, (int) (((rgb >> 8) & 0xFF) * shade)),
				b = Math.min(255, (int) ((rgb & 0xFF) * shade));
		vc.addVertex(m, ax, ay, az).setColor(r, g, b, 255);
		vc.addVertex(m, bx, by, bz).setColor(r, g, b, 255);
		vc.addVertex(m, cx, cy, cz).setColor(r, g, b, 255);
		vc.addVertex(m, dx, dy, dz).setColor(r, g, b, 255);
	}

	/** Untextured position+colour quads, opaque, both sides, depth-tested and depth-writing. */
	private static final class CloudType extends RenderType {
		CloudType() {
			super("projecthero_saiyan_scene_cloud", DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 65536, false, false, () -> {
				POSITION_COLOR_SHADER.setupRenderState();
				NO_TRANSPARENCY.setupRenderState();
				COLOR_DEPTH_WRITE.setupRenderState();
				NO_CULL.setupRenderState();
				LEQUAL_DEPTH_TEST.setupRenderState();
			}, () -> {
				LEQUAL_DEPTH_TEST.clearRenderState();
				NO_CULL.clearRenderState();
				COLOR_DEPTH_WRITE.clearRenderState();
				NO_TRANSPARENCY.clearRenderState();
				POSITION_COLOR_SHADER.clearRenderState();
			});
		}
	}
}
