package com.projecthero.mod.client.space.belt;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.space.belt.VoidmawEntity;
import com.projecthero.mod.space.mars.worm.SandwormSpine;

import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2: the Voidmaw, drawn from its spine (no model file): a dark star-flecked tube with glowing seams, three rows of crystal plates
 * down its back, a crown of crystal mandibles that open round a glowing maw, and a crystal tail spike.
 */
public final class VoidmawRenderer extends EntityRenderer<VoidmawEntity> {
	private static final ResourceLocation BODY = ProjectHeroMod.id("textures/entity/voidmaw_body.png"), SEAMS = ProjectHeroMod.id("textures/entity/voidmaw_seams.png"),
			CRYSTAL = ProjectHeroMod.id("textures/entity/voidmaw_crystal.png"), MAW = ProjectHeroMod.id("textures/entity/voidmaw_maw.png");
	private static final int SIDES = 10;
	private static final double STEP = 0.9;

	VoidmawRenderer(EntityRendererProvider.Context ctx) {
		super(ctx);
	}

	@Override
	public ResourceLocation getTextureLocation(VoidmawEntity e) {
		return BODY;
	}

	@Override
	public boolean shouldRender(VoidmawEntity e, Frustum frustum, double x, double y, double z) {
		if (e.spine.empty() || !e.shouldRender(x, y, z)) {
			return false;
		}
		AABB b = new AABB(e.position(), e.position());
		for (double s = 0; s <= VoidmawEntity.LENGTH; s += 4) {
			Vec3 p = e.spine.at(s);
			b = b.minmax(new AABB(p, p));
		}
		return frustum.isVisible(b.inflate(6));
	}

	/** One spot on the spine: centre, the way to the head, up, and side. */
	private record Frame(Vec3 p, Vec3 w, Vec3 u, Vec3 x) {
		Vec3 round(double a, double r) {
			return p.add(x.scale(Math.sin(a) * r)).add(u.scale(Math.cos(a) * r));
		}

		Vec3 radial(double a) {
			return x.scale(Math.sin(a)).add(u.scale(Math.cos(a)));
		}
	}

	private static Frame frame(SandwormSpine s, double at, double behind) {
		Vec3 p = s.at(at, behind), w = s.way(at, behind), u = s.up(at, behind);
		return new Frame(p, w, u, u.cross(w));
	}

	@Override
	public void render(VoidmawEntity e, float yaw, float pt, PoseStack pose, MultiBufferSource buffers, int light) {
		SandwormSpine s = e.spine;
		if (s.empty()) {
			return;
		}
		double behind = 1 - pt;
		float dying = e.deathTime > 0 ? Mth.clamp((e.deathTime + pt) / VoidmawEntity.DEATH_TICKS, 0, 1) : 0;
		double shrink = 1 - 0.85 * dying;
		float time = e.tickCount + pt;
		pose.pushPose();
		pose.translate(-Mth.lerp(pt, e.xo, e.getX()), -Mth.lerp(pt, e.yo, e.getY()), -Mth.lerp(pt, e.zo, e.getZ()));
		PoseStack.Pose m = pose.last();
		body(e, m, buffers, behind, shrink, time);
		plates(e, m, buffers, behind, shrink, time);
		head(e, m, buffers, behind, shrink, Mth.lerp(pt, e.jawO, e.jaw), time);
		pose.popPose();
	}

	private static int light(VoidmawEntity e, Vec3 p) {
		return Math.max(LevelRenderer.getLightColor(e.level(), BlockPos.containing(p)), LightTexture.pack(6, 6));
	}

	private static double radius(double at, double shrink, float time) {
		return VoidmawEntity.radius(at) * shrink * (1 + 0.045 * Mth.sin((float) (at * 0.8 - time * 0.25)));
	}

	/** The tube and its glowing seams. */
	private static void body(VoidmawEntity e, PoseStack.Pose m, MultiBufferSource buffers, double behind, double shrink, float time) {
		VertexConsumer skin = buffers.getBuffer(RenderType.entityCutoutNoCull(BODY));
		Vec3[] old = null;
		Frame oldF = null;
		int k = 0, l = 0;
		for (double at = 0.5; at <= VoidmawEntity.LENGTH + 0.01; at += STEP, k++) {
			Frame f = frame(e.spine, at, behind);
			double r = radius(at, shrink, time);
			Vec3[] now = new Vec3[SIDES + 1];
			for (int i = 0; i <= SIDES; i++) {
				now[i] = f.round(i * Math.PI * 2 / SIDES, r);
			}
			if (old != null) {
				l = light(e, f.p);
				float v0 = (k % 5) / 5f, v1 = v0 + 0.2f;
				for (int i = 0; i < SIDES; i++) {
					Vec3 n = now[i].add(now[i + 1]).scale(0.5).subtract(f.p).normalize();
					float u0 = (i % 5) / 5f, u1 = u0 + 0.2f;
					quad(skin, m, old[i], old[i + 1], now[i + 1], now[i], u0, v0, u1, v1, n, -1, l);
				}
			} else { // closes the throat behind the maw
				for (int i = 0; i < SIDES; i++) {
					tri(skin, m, f.p, now[i], now[i + 1], 0.5f, 0.5f, f.w, 0xFF2A1A40, light(e, f.p));
				}
			}
			old = now;
			oldF = f;
		}
		if (oldF != null) { // the tail's end
			for (int i = 0; i < SIDES; i++) {
				tri(skin, m, oldF.p, old[i + 1], old[i], 0.5f, 0.5f, oldF.w.scale(-1), -1, l);
			}
		}
		// the seams glow on the same tube, a hair bigger
		VertexConsumer glow = buffers.getBuffer(RenderType.eyes(SEAMS));
		old = null;
		k = 0;
		int pulse = 0xFF000000 | (int) (180 + 75 * Mth.sin(time * 0.12f)) * 0x010101;
		for (double at = 0.5; at <= VoidmawEntity.LENGTH - 2; at += STEP, k++) {
			Frame f = frame(e.spine, at, behind);
			double r = radius(at, shrink, time) * 1.02 + 0.01;
			Vec3[] now = new Vec3[SIDES + 1];
			for (int i = 0; i <= SIDES; i++) {
				now[i] = f.round(i * Math.PI * 2 / SIDES, r);
			}
			if (old != null) {
				float v0 = (k % 5) / 5f, v1 = v0 + 0.2f;
				for (int i = 0; i < SIDES; i++) {
					float u0 = (i % 5) / 5f, u1 = u0 + 0.2f;
					quad(glow, m, old[i], old[i + 1], now[i + 1], now[i], u0, v0, u1, v1, f.u, pulse, LightTexture.FULL_BRIGHT);
				}
			}
			old = now;
		}
	}

	/** Three rows of crystal plates down the back. */
	private static void plates(VoidmawEntity e, PoseStack.Pose m, MultiBufferSource buffers, double behind, double shrink, float time) {
		VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(CRYSTAL));
		int row = 0;
		for (double at = 4; at <= VoidmawEntity.LENGTH - 3; at += 3.2, row++) {
			Frame f = frame(e.spine, at, behind);
			double r = radius(at, shrink, time);
			for (int side = -1; side <= 1; side++) {
				double a = side * 0.95 + (row % 2 == 0 ? 0 : 0.08 * side);
				double size = (side == 0 ? 1.0 : 0.7) * r;
				Vec3 dir = f.radial(a), base = f.round(a, r * 0.85), tip = base.add(dir.scale(size * 0.95)).add(f.w.scale(-size * 0.55));
				spike(out, m, base, tip, dir, f.w, size * 0.32, -1);
			}
		}
		// the tail spike
		Frame f = frame(e.spine, VoidmawEntity.LENGTH, behind);
		spike(out, m, f.p, f.p.add(f.w.scale(-3.2 * shrink)), f.u, f.w, 0.55 * shrink, -1);
	}

	/** The crown of mandibles, the glowing maw and its teeth. */
	private static void head(VoidmawEntity e, PoseStack.Pose m, MultiBufferSource buffers, double behind, double shrink, float jaw, float time) {
		Frame f = frame(e.spine, 0.5, behind);
		double r = VoidmawEntity.HEAD_R * shrink;
		VertexConsumer crystal = buffers.getBuffer(RenderType.entityCutoutNoCull(CRYSTAL));
		for (int i = 0; i < 6; i++) {
			double a = i * Math.PI / 3 + Math.PI / 6;
			Vec3 out = f.radial(a), base = f.round(a, r * 0.9);
			Vec3 dir = f.w.scale(1 - 0.6 * jaw).add(out.scale(0.25 + 0.75 * jaw)).normalize();
			Vec3 tip = base.add(dir.scale(3.4 * shrink)).add(out.scale(-0.5 * (1 - jaw)));
			spike(crystal, m, base, tip, out, f.w, 0.75 * shrink, -1);
		}
		// a ring of plates round the head
		for (int i = 0; i < 8; i++) {
			double a = i * Math.PI / 4;
			Frame g = frame(e.spine, 2.2, behind);
			Vec3 out = g.radial(a), base = g.round(a, r * 0.8);
			spike(crystal, m, base, base.add(out.scale(1.1 * shrink)).add(g.w.scale(-1.2 * shrink)), out, g.w, 0.6 * shrink, -1);
		}
		// teeth, pointing in and back
		double mouth = r * (0.45 + 0.4 * jaw);
		for (int i = 0; i < 10; i++) {
			double a = i * Math.PI / 5;
			Vec3 base = f.round(a, mouth).add(f.w.scale(0.1));
			Vec3 tip = f.p.add(f.w.scale(-0.9)).add(f.radial(a).scale(mouth * 0.35));
			spike(crystal, m, base, tip, f.w, f.radial(a), 0.22 * shrink, 0xFFEEF4FF);
		}
		// the maw's glow
		VertexConsumer glow = buffers.getBuffer(RenderType.eyes(MAW));
		Vec3 c = f.p.add(f.w.scale(0.05));
		int a = 0xFF000000 | (int) (200 + 55 * Mth.sin(time * 0.3f)) * 0x010101;
		for (int i = 0; i < 16; i++) {
			double a0 = i * Math.PI / 8, a1 = (i + 1) * Math.PI / 8;
			Vec3 p0 = f.round(a0, mouth), p1 = f.round(a1, mouth);
			p0 = p0.add(f.w.scale(0.05));
			p1 = p1.add(f.w.scale(0.05));
			glowTri(glow, m, c, p0, p1, (float) (0.5 + 0.5 * Math.sin(a0)), (float) (0.5 + 0.5 * Math.cos(a0)), (float) (0.5 + 0.5 * Math.sin(a1)),
					(float) (0.5 + 0.5 * Math.cos(a1)), f.w, a);
		}
	}

	/** A four-sided crystal from {@code base} to {@code tip}; {@code a}, {@code b} pick its footprint's axes. */
	private static void spike(VertexConsumer out, PoseStack.Pose m, Vec3 base, Vec3 tip, Vec3 a, Vec3 b, double half, int colour) {
		Vec3 axis = tip.subtract(base);
		if (axis.lengthSqr() < 1e-6) {
			return;
		}
		Vec3 n = axis.normalize(), s1 = a.cross(n);
		if (s1.lengthSqr() < 1e-4) {
			s1 = b.cross(n);
		}
		s1 = s1.normalize();
		Vec3 s2 = n.cross(s1).normalize();
		Vec3[] c = { base.add(s1.scale(half)), base.add(s2.scale(half)), base.add(s1.scale(-half)), base.add(s2.scale(-half)) };
		for (int i = 0; i < 4; i++) {
			Vec3 p0 = c[i], p1 = c[(i + 1) % 4];
			Vec3 face = p1.subtract(p0).cross(tip.subtract(p0)).normalize();
			float u0 = i % 2 == 0 ? 0 : 0.5f;
			out.addVertex(m, (float) p0.x, (float) p0.y, (float) p0.z).setColor(colour).setUv(u0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT)
					.setNormal(m, (float) face.x, (float) face.y, (float) face.z);
			out.addVertex(m, (float) p1.x, (float) p1.y, (float) p1.z).setColor(colour).setUv(u0 + 0.5f, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT)
					.setNormal(m, (float) face.x, (float) face.y, (float) face.z);
			out.addVertex(m, (float) tip.x, (float) tip.y, (float) tip.z).setColor(colour).setUv(u0 + 0.25f, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT)
					.setNormal(m, (float) face.x, (float) face.y, (float) face.z);
			out.addVertex(m, (float) tip.x, (float) tip.y, (float) tip.z).setColor(colour).setUv(u0 + 0.25f, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT)
					.setNormal(m, (float) face.x, (float) face.y, (float) face.z);
		}
	}

	private static void quad(VertexConsumer out, PoseStack.Pose m, Vec3 a, Vec3 b, Vec3 c, Vec3 d, float u0, float v0, float u1, float v1, Vec3 n, int colour, int light) {
		vertex(out, m, a, u0, v0, n, colour, light);
		vertex(out, m, b, u1, v0, n, colour, light);
		vertex(out, m, c, u1, v1, n, colour, light);
		vertex(out, m, d, u0, v1, n, colour, light);
	}

	private static void tri(VertexConsumer out, PoseStack.Pose m, Vec3 a, Vec3 b, Vec3 c, float u, float v, Vec3 n, int colour, int light) {
		vertex(out, m, a, u, v, n, colour, light);
		vertex(out, m, b, u, v, n, colour, light);
		vertex(out, m, c, u, v, n, colour, light);
		vertex(out, m, c, u, v, n, colour, light);
	}

	private static void glowTri(VertexConsumer out, PoseStack.Pose m, Vec3 c, Vec3 p0, Vec3 p1, float u0, float v0, float u1, float v1, Vec3 n, int colour) {
		vertex(out, m, c, 0.5f, 0.5f, n, colour, LightTexture.FULL_BRIGHT);
		vertex(out, m, p0, u0, v0, n, colour, LightTexture.FULL_BRIGHT);
		vertex(out, m, p1, u1, v1, n, colour, LightTexture.FULL_BRIGHT);
		vertex(out, m, p1, u1, v1, n, colour, LightTexture.FULL_BRIGHT);
	}

	private static void vertex(VertexConsumer out, PoseStack.Pose m, Vec3 p, float u, float v, Vec3 n, int colour, int light) {
		out.addVertex(m, (float) p.x, (float) p.y, (float) p.z).setColor(colour).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(m, (float) n.x, (float) n.y,
				(float) n.z);
	}
}
