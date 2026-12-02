package com.projecthero.mod.client.cyborg;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.projecthero.mod.cyborg.CyborgConfig;
import com.projecthero.mod.cyborg.CyborgOrigin;
import com.projecthero.mod.cyborg.entity.CrudeMotherBoxEntity;

import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import org.joml.Matrix4f;

/**
 * v0.17.7 Cyborg revamp: the crude Mother Box, my own design -- a dented, riveted iron box (about half a block) held together by
 * glowing redstone seams, a cracked window on top showing its cyan core, two torn wires. It pulses and shudders faster as the wait
 * runs out, and throws jagged blue arcs at the ground round it. When it reaches out, four energy tendrils lash out to its owner's
 * chest, wavering, with three-fingered claws, and it is hauled along them; on his chest it arcs to the part it is building, then
 * shrinks and turns into him. Everything is voxels on {@link CyborgOriginRender#PALETTE} and additive {@code lightning} ribbons.
 */
public class CrudeMotherBoxRenderer extends EntityRenderer<CrudeMotherBoxEntity> {
	/** One voxel of the box: corner (model pixels, box space, y up from its base), size, palette slot, glows. */
	private record Vox(float x, float y, float z, float s, int c, boolean glow) {
	}

	private static List<Vox> model;

	public CrudeMotherBoxRenderer(EntityRendererProvider.Context context) {
		super(context);
		this.shadowRadius = 0.25f;
	}

	@Override
	public ResourceLocation getTextureLocation(CrudeMotherBoxEntity entity) {
		return CyborgOriginRender.PALETTE;
	}

	@Override
	public void render(CrudeMotherBoxEntity box, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
		Player owner = box.owner();
		float t = box.tickCount + partial;
		float urgency = owner == null ? 0.5f : CyborgOrigin.urgency(owner, partial);
		int mode = box.mode();
		float build = owner == null ? 0f : CyborgOrigin.buildProgress(owner, partial);
		// the pulse quickens as its wait runs out; it is always fast once it moves
		float freq = mode == CrudeMotherBoxEntity.LYING ? Mth.lerp(urgency, 0.18f, 0.9f) : 1.1f;
		float pulse = 0.55f + 0.45f * Mth.sin(t * freq);
		float scale = 1f;
		if (mode == CrudeMotherBoxEntity.ATTACHED) {
			// merging into his chest over the last of the build
			float m = Mth.clamp((build - 0.86f) / 0.14f, 0f, 1f);
			scale = 0.85f * (1f - m * m * (3f - 2f * m));
		}
		Vec3 cam = this.entityRenderDispatcher.camera.getPosition();
		Vec3 here = box.getPosition(partial);
		Vec3 camLocal = cam.subtract(here);

		// ---- the box
		if (scale > 0.01f) {
			pose.pushPose();
			if (mode == CrudeMotherBoxEntity.LYING && urgency > 0.4f) {
				float sh = (urgency - 0.4f) * 0.05f;
				pose.translate(Mth.sin(t * 7.3f) * sh, Math.abs(Mth.sin(t * 5.1f)) * sh, Mth.cos(t * 6.7f) * sh);
			}
			pose.mulPose(Axis.YP.rotationDegrees(-Mth.rotLerp(partial, box.yRotO, box.getYRot())));
			if (mode == CrudeMotherBoxEntity.ATTACHED) {
				pose.mulPose(Axis.YP.rotation(build * 9f));
			}
			pose.scale(scale, scale, scale);
			drawBox(pose, buffers, light, pulse);
			pose.popPose();
		}

		VertexConsumer vc = buffers.getBuffer(RenderType.lightning());
		Matrix4f m = pose.last().pose();
		Vec3 centre = new Vec3(0, 0.22 * scale, 0);

		// ---- arcs at the ground round it (lying / dragging), or at the part it is building (attached)
		int bolts = mode == CrudeMotherBoxEntity.ATTACHED ? 2 : 1 + Math.round(urgency * 2f) + (mode == CrudeMotherBoxEntity.REACHING ? 1 : 0);
		int seedTick = box.tickCount / 2;
		for (int i = 0; i < bolts; i++) {
			long seed = (long) seedTick * 7919L + i * 104729L + box.getId() * 31L;
			if (mode != CrudeMotherBoxEntity.ATTACHED && rand(seed, 9) > 0.55f + urgency * 0.4f) {
				continue; // they flicker on and off
			}
			Vec3 to;
			if (mode == CrudeMotherBoxEntity.ATTACHED && owner != null) {
				to = buildSite(owner, partial, build, seed).subtract(here);
			} else {
				double a = rand(seed, 1) * Math.PI * 2;
				double r = 0.5 + rand(seed, 2) * 1.0;
				to = new Vec3(Math.cos(a) * r, -0.05, Math.sin(a) * r);
			}
			bolt(vc, m, camLocal, centre, to, seed, 0.05f, 0.45f + 0.4f * pulse);
		}

		// ---- the tendrils
		if (mode == CrudeMotherBoxEntity.REACHING && owner != null) {
			Vec3 chest = owner.getPosition(partial).add(0, CyborgOrigin.maimed(owner) ? 0.3 : 1.15, 0).subtract(here);
			float out = Mth.clamp((box.level().getGameTime() - box.modeChangedAt + partial) / 6f, 0f, 1f);
			for (int i = 0; i < 4; i++) {
				tendril(vc, m, camLocal, centre, chest, i, t, out);
			}
		}
	}

	// ---------------------------------------------------------------- the box

	private static List<Vox> model() {
		if (model != null) {
			return model;
		}
		List<Vox> v = new ArrayList<>();
		// the casing: 8 x 7 x 8 px (x, z -4..4, y 0..7), a hollow shell of 1 px plates
		for (int x = -4; x < 4; x++) {
			for (int y = 0; y < 7; y++) {
				for (int z = -4; z < 4; z++) {
					boolean shell = x == -4 || x == 3 || y == 0 || y == 6 || z == -4 || z == 3;
					if (!shell) {
						continue;
					}
					boolean edgeX = x == -4 || x == 3, edgeZ = z == -4 || z == 3, edgeY = y == 0 || y == 6;
					int corners = (edgeX ? 1 : 0) + (edgeZ ? 1 : 0) + (edgeY ? 1 : 0);
					if (corners == 3 && y == 6) {
						continue; // knocked-off top corners: crude, not a clean cube
					}
					int h = hash(x, y, z);
					int c = IRON(h);
					boolean glow = false;
					if (corners >= 2) {
						c = (h & 3) == 0 ? CyborgOriginRender.BLACK : CyborgOriginRender.IRON_LIGHT; // rivets on the edges
					}
					// the redstone seam welded round its middle, and down the front and one side
					if ((y == 3 && corners < 2) || (z == -4 && x == 0 && y > 0 && y < 6) || (x == 3 && z == 1 && y > 0 && y < 6)) {
						c = CyborgOriginRender.REDSTONE;
						glow = true;
					}
					// the cracked window on top, showing the core
					if (y == 6 && x >= -2 && x <= 1 && z >= -2 && z <= 1) {
						boolean crack = (x == -2 && z == 1) || (x == 1 && z == -2);
						c = crack ? CyborgOriginRender.REDSTONE : CyborgOriginRender.GLOW;
						glow = true;
					}
					v.add(new Vox(x, y, z, 1f, c, glow));
				}
			}
		}
		// the core showing through, raised a little
		v.add(new Vox(-1, 6.5f, -1, 2f, CyborgOriginRender.GLOW, true));
		// two torn wires sticking up and out
		float[][] wire = { { 2, 7, 2 }, { 2.5f, 8, 2.5f }, { 3, 8.5f, 3.2f }, { 3.6f, 8.6f, 3.8f }, { -3, 7, -2 }, { -3.6f, 7.8f, -2.4f }, { -4.2f, 8f, -2.4f } };
		for (int i = 0; i < wire.length; i++) {
			v.add(new Vox(wire[i][0], wire[i][1], wire[i][2], 0.6f, i == 3 || i == 6 ? CyborgOriginRender.REDSTONE : CyborgOriginRender.BLACK,
					i == 3 || i == 6));
		}
		model = v;
		return v;
	}

	private static int IRON(int h) {
		return (h % 7) == 0 ? CyborgOriginRender.IRON_DARK : (h % 5) == 0 ? CyborgOriginRender.IRON_LIGHT : CyborgOriginRender.IRON;
	}

	private static int hash(int x, int y, int z) {
		int h = x * 73856093 ^ y * 19349663 ^ z * 83492791;
		h = (h ^ (h >>> 13)) * 1274126177;
		return (h >>> 8) & 0x7FFF;
	}

	private void drawBox(PoseStack pose, MultiBufferSource buffers, int light, float pulse) {
		VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(CyborgOriginRender.PALETTE));
		PoseStack.Pose last = pose.last();
		int lit = Math.round(160 + 95 * pulse);
		for (Vox a : model()) {
			// box space (px, y up) -> blocks, centred on the entity's feet
			float s = a.s() / 16f;
			float x0 = a.x() / 16f, y0 = a.y() / 16f, z0 = a.z() / 16f;
			int tint = a.glow() ? lit : 255;
			cube(vc, last, a.glow() ? LightTexture.FULL_BRIGHT : light, x0, y0, z0, s, a.c(), tint);
		}
	}

	private static void cube(VertexConsumer vc, PoseStack.Pose pose, int light, float x0, float y0, float z0, float s, int colour, int tint) {
		float x1 = x0 + s, y1 = y0 + s, z1 = z0 + s;
		float u = (colour * 2 + 1) / 16f, v = 0.5f;
		Matrix4f m = pose.pose();
		quad(vc, m, pose, light, u, v, tint, x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0, 0, 0, -1);
		quad(vc, m, pose, light, u, v, tint, x1, y0, z1, x1, y1, z1, x0, y1, z1, x0, y0, z1, 0, 0, 1);
		quad(vc, m, pose, light, u, v, tint, x0, y0, z1, x0, y1, z1, x0, y1, z0, x0, y0, z0, -1, 0, 0);
		quad(vc, m, pose, light, u, v, tint, x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1, 1, 0, 0);
		quad(vc, m, pose, light, u, v, tint, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, 0, 1, 0);
		quad(vc, m, pose, light, u, v, tint, x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1, 0, -1, 0);
	}

	private static void quad(VertexConsumer vc, Matrix4f m, PoseStack.Pose pose, int light, float u, float v, int tint, float ax, float ay, float az,
			float bx, float by, float bz, float cx, float cy, float cz, float dx, float dy, float dz, float nx, float ny, float nz) {
		vc.addVertex(m, ax, ay, az).setColor(tint, tint, tint, 255).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
		vc.addVertex(m, bx, by, bz).setColor(tint, tint, tint, 255).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
		vc.addVertex(m, cx, cy, cz).setColor(tint, tint, tint, 255).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
		vc.addVertex(m, dx, dy, dz).setColor(tint, tint, tint, 255).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
	}

	// ---------------------------------------------------------------- arcs and tendrils

	private static float rand(long seed, int salt) {
		long h = seed * 6364136223846793005L + salt * 1442695040888963407L;
		h ^= h >>> 33;
		h *= 0xff51afd7ed558ccdL;
		h ^= h >>> 33;
		return (h >>> 40) / (float) (1L << 24);
	}

	/** Where on him the box is building right now (world space): the legs, then the arms, the chest, the head. */
	private static Vec3 buildSite(Player owner, float partial, float build, long seed) {
		Vec3 pos = owner.getPosition(partial);
		float yaw = Mth.rotLerp(partial, owner.yBodyRotO, owner.yBodyRot);
		Vec3 right = Vec3.directionFromRotation(0f, yaw + 90f);
		double side = rand(seed, 3) < 0.5 ? -1 : 1;
		boolean lying = CyborgOrigin.maimed(owner);
		if (lying) {
			Vec3 back = Vec3.directionFromRotation(0f, yaw).scale(-0.7);
			return pos.add(back).add(right.scale(0.15 * side)).add(0, 0.25, 0);
		}
		if (build < CyborgConfig.BUILD_LEGS_END) {
			return pos.add(right.scale(0.12 * side)).add(0, 0.2 + rand(seed, 4) * 0.5, 0);
		}
		if (build < CyborgConfig.BUILD_ARMS_END) {
			return pos.add(right.scale(0.38 * side)).add(0, 0.8 + rand(seed, 4) * 0.6, 0);
		}
		if (build < CyborgConfig.BUILD_CHEST_END) {
			return pos.add(right.scale((rand(seed, 5) - 0.5) * 0.4)).add(0, 0.9 + rand(seed, 4) * 0.5, 0);
		}
		return pos.add(right.scale((rand(seed, 5) - 0.5) * 0.25)).add(0, 1.45 + rand(seed, 4) * 0.35, 0);
	}

	/** A jagged lightning bolt from a to b (local space), camera-facing, a pale core in a blue glow. */
	private static void bolt(VertexConsumer vc, Matrix4f m, Vec3 cam, Vec3 a, Vec3 b, long seed, float width, float alpha) {
		int segs = 6;
		Vec3 prev = a;
		Vec3 d = b.subtract(a);
		double len = d.length();
		for (int i = 1; i <= segs; i++) {
			double t = (double) i / segs;
			Vec3 p = a.add(d.scale(t));
			if (i < segs) {
				double j = len * 0.18;
				p = p.add((rand(seed, 10 + i) - 0.5) * j, (rand(seed, 30 + i) - 0.5) * j, (rand(seed, 50 + i) - 0.5) * j);
			}
			ribbon(vc, m, cam, prev, p, width * 2.2f, 0.25f, 0.6f, 1f, alpha * 0.45f);
			ribbon(vc, m, cam, prev, p, width * 0.7f, 0.85f, 0.97f, 1f, alpha);
			prev = p;
		}
	}

	/** One energy tendril from the box to his chest: a wavering arc, thick at the box, with a three-fingered claw. */
	private static void tendril(VertexConsumer vc, Matrix4f m, Vec3 cam, Vec3 from, Vec3 to, int i, float t, float out) {
		double spread = (i - 1.5) * 0.12;
		Vec3 d = to.subtract(from);
		Vec3 side = d.cross(new Vec3(0, 1, 0));
		side = side.lengthSqr() < 1.0e-6 ? new Vec3(1, 0, 0) : side.normalize();
		Vec3 start = from.add(side.scale(spread * 0.6)).add(0, 0.1, 0);
		Vec3 end = to.add(side.scale(spread));
		double lift = 0.35 + 0.15 * i + d.length() * 0.06;
		int segs = 18;
		Vec3 prev = start;
		int last = Math.max(1, Math.round(segs * out));
		Vec3 tip = start, tipDir = d;
		for (int k = 1; k <= last; k++) {
			double s = (double) k / segs;
			Vec3 p = start.lerp(end, s);
			double hump = Math.sin(Math.PI * s);
			double wave = Math.sin(t * 0.5 + i * 1.7 + s * 9.0) * 0.12 * hump;
			p = p.add(0, lift * hump, 0).add(side.scale(wave)).add(0, Math.cos(t * 0.45 + i + s * 7.0) * 0.06 * hump, 0);
			float w = (float) Mth.lerp(s, 0.09, 0.035);
			float a = 0.5f + 0.2f * Mth.sin(t * 0.8f + k * 0.9f + i);
			ribbon(vc, m, cam, prev, p, w * 2.4f, 0.2f, 0.55f, 1f, a * 0.5f);
			ribbon(vc, m, cam, prev, p, w, 0.75f, 0.95f, 1f, 0.95f);
			tipDir = p.subtract(prev);
			prev = p;
			tip = p;
		}
		if (out >= 1f && tipDir.lengthSqr() > 1.0e-6) {
			// the claw: three short fingers splayed round the tip
			Vec3 dir = tipDir.normalize();
			Vec3 u = dir.cross(new Vec3(0, 1, 0));
			u = u.lengthSqr() < 1.0e-6 ? new Vec3(1, 0, 0) : u.normalize();
			Vec3 v = dir.cross(u).normalize();
			for (int f = 0; f < 3; f++) {
				double ang = f * Math.PI * 2 / 3 + t * 0.2;
				Vec3 spreadDir = u.scale(Math.cos(ang)).add(v.scale(Math.sin(ang)));
				Vec3 knuckle = tip.add(spreadDir.scale(0.06));
				Vec3 nail = knuckle.add(dir.scale(0.1)).add(spreadDir.scale(0.05));
				ribbon(vc, m, cam, tip, knuckle, 0.035f, 0.8f, 0.97f, 1f, 0.95f);
				ribbon(vc, m, cam, knuckle, nail, 0.025f, 0.95f, 1f, 1f, 0.95f);
			}
		}
	}

	private static void ribbon(VertexConsumer vc, Matrix4f m, Vec3 cam, Vec3 a, Vec3 b, float width, float r, float g, float bl, float alpha) {
		Vec3 dir = b.subtract(a);
		if (dir.lengthSqr() < 1.0e-8 || alpha <= 0.01f) {
			return;
		}
		Vec3 mid = a.add(b).scale(0.5);
		Vec3 side = dir.cross(cam.subtract(mid));
		if (side.lengthSqr() < 1.0e-10) {
			return;
		}
		side = side.normalize().scale(width * 0.5);
		// both windings: the lightning type is culled
		v(vc, m, a.subtract(side), r, g, bl, alpha);
		v(vc, m, a.add(side), r, g, bl, alpha);
		v(vc, m, b.add(side), r, g, bl, alpha);
		v(vc, m, b.subtract(side), r, g, bl, alpha);
		v(vc, m, b.subtract(side), r, g, bl, alpha);
		v(vc, m, b.add(side), r, g, bl, alpha);
		v(vc, m, a.add(side), r, g, bl, alpha);
		v(vc, m, a.subtract(side), r, g, bl, alpha);
	}

	private static void v(VertexConsumer vc, Matrix4f m, Vec3 p, float r, float g, float b, float a) {
		vc.addVertex(m, (float) p.x, (float) p.y, (float) p.z).setColor(r, g, b, a);
	}
}
