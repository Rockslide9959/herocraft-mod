package com.projecthero.mod.client.doctordoom;

import org.joml.Matrix4f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.doctordoom.entity.DoomCoreEntity;
import com.projecthero.mod.doctordoom.entity.DoomProjectileEntity;
import com.projecthero.mod.doctordoom.entity.DoomRiftEntity;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** v0.18.7: the Doomsday Clock's small renderers -- the cores (anchor / tether / vault lock), the rifts, Doom's projectiles. */
public final class DoomMiscRenderers {
	static final ResourceLocation CORE = ProjectHeroMod.id("textures/entity/doctor_doom/core.png");
	static final ResourceLocation WHITE = ProjectHeroMod.id("textures/entity/doctor_doom/white.png");

	private DoomMiscRenderers() {
	}

	/** A glowing crystal that spins and pulses: green anchor, purple tether, gold lock. Hurt, it flashes. */
	public static final class Core extends EntityRenderer<DoomCoreEntity> {
		public Core(EntityRendererProvider.Context ctx) {
			super(ctx);
			shadowRadius = 0f;
		}

		@Override
		public void render(DoomCoreEntity e, float yaw, float pt, PoseStack pose, MultiBufferSource buffers, int light) {
			float t = e.tickCount + pt;
			int rgb = switch (e.kind()) {
				case DoomCoreEntity.TETHER -> 0xB050FF;
				case DoomCoreEntity.LOCK, DoomCoreEntity.AEGIS -> 0xFFC840;
				case DoomCoreEntity.INCURSION -> 0xC060FF;
				default -> 0x40FF70;
			};
			int beam = e.kind() == DoomCoreEntity.ANCHOR ? 0x40FF70 : e.kind() == DoomCoreEntity.INCURSION ? 0xB050FF
					: e.kind() == DoomCoreEntity.LOCK ? 0xFFC840 : -1;
			if (e.hurtTime > 0) {
				rgb = 0xFFFFFF;
			}
			float s = (e.kind() == DoomCoreEntity.ANCHOR || e.kind() == DoomCoreEntity.INCURSION ? 0.9f : 0.6f) * (1f + 0.08f * Mth.sin(t * 0.3f));
			pose.pushPose();
			pose.translate(0, e.getBbHeight() * 0.5, 0);
			if (beam >= 0) {
				beacon(buffers.getBuffer(RenderType.lightning()), pose.last().pose(), t, beam); // v0.18.8: seen from afar
			}
			if (e.kind() == DoomCoreEntity.AEGIS) {
				pose.scale(1.1f, 2.4f, 1.1f); // a tall shard to hide behind
			}
			pose.mulPose(Axis.YP.rotationDegrees(t * 3f));
			pose.mulPose(Axis.XP.rotationDegrees(Mth.sin(t * 0.05f) * 20f));
			octahedron(buffers.getBuffer(RenderType.entityTranslucentEmissive(CORE)), pose.last(), s, rgb, 230);
			octahedron(buffers.getBuffer(RenderType.entityTranslucentEmissive(WHITE)), pose.last(), s * 1.35f, rgb, 60);
			pose.popPose();
			super.render(e, yaw, pt, pose, buffers, light);
		}

		@Override
		public ResourceLocation getTextureLocation(DoomCoreEntity e) {
			return CORE;
		}

		@Override
		public boolean shouldRender(DoomCoreEntity e, net.minecraft.client.renderer.culling.Frustum f, double x, double y, double z) {
			return e.kind() == DoomCoreEntity.ANCHOR || e.kind() == DoomCoreEntity.INCURSION || e.kind() == DoomCoreEntity.LOCK
					|| super.shouldRender(e, f, x, y, z);
		}

		/** v0.18.8: an anchor's / incursion's beacon: a soft column of light 160 blocks up, so the objective reads from far away. */
		private static void beacon(VertexConsumer vc, Matrix4f m, float t, int rgb) {
			int r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
			float top = 160f, pulse = 0.8f + 0.2f * Mth.sin(t * 0.15f);
			for (int layer = 0; layer < 2; layer++) {
				float w = layer == 0 ? 0.25f : 0.7f;
				int a = (int) ((layer == 0 ? 170 : 55) * pulse);
				for (int side = 0; side < 4; side++) {
					float a0 = (float) (side * Math.PI / 2 + t * 0.02f), a1 = (float) ((side + 1) * Math.PI / 2 + t * 0.02f);
					float x0 = Mth.cos(a0) * w, z0 = Mth.sin(a0) * w, x1 = Mth.cos(a1) * w, z1 = Mth.sin(a1) * w;
					lv(vc, m, x0, 0, z0, r, g, b, a);
					lv(vc, m, x1, 0, z1, r, g, b, a);
					lv(vc, m, x1, top, z1, r, g, b, 0);
					lv(vc, m, x0, top, z0, r, g, b, 0);
				}
			}
		}
	}

	static void octahedron(VertexConsumer vc, PoseStack.Pose p, float s, int rgb, int a) {
		float[][] v = { { s, 0, 0 }, { -s, 0, 0 }, { 0, s * 1.5f, 0 }, { 0, -s * 1.5f, 0 }, { 0, 0, s }, { 0, 0, -s } };
		int[][] faces = { { 2, 4, 0 }, { 2, 0, 5 }, { 2, 5, 1 }, { 2, 1, 4 }, { 3, 0, 4 }, { 3, 5, 0 }, { 3, 1, 5 }, { 3, 4, 1 } };
		int r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
		for (int[] f : faces) {
			float[] A = v[f[0]], B = v[f[1]], C = v[f[2]];
			float nx = A[0] + B[0] + C[0], ny = A[1] + B[1] + C[1], nz = A[2] + B[2] + C[2];
			float l = Mth.sqrt(nx * nx + ny * ny + nz * nz);
			nx /= l;
			ny /= l;
			nz /= l;
			vert(vc, p, A, 0.5f, 0f, r, g, b, a, nx, ny, nz);
			vert(vc, p, B, 0f, 1f, r, g, b, a, nx, ny, nz);
			vert(vc, p, C, 1f, 1f, r, g, b, a, nx, ny, nz);
			vert(vc, p, C, 1f, 1f, r, g, b, a, nx, ny, nz);
		}
	}

	private static void vert(VertexConsumer vc, PoseStack.Pose p, float[] q, float u, float v, int r, int g, int b, int a, float nx, float ny, float nz) {
		vc.addVertex(p, q[0], q[1], q[2]).setColor(r, g, b, a).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(p, nx, ny, nz);
	}

	/** A tear in the world: a dark, jagged oval edged with flickering violet light, turned to face you. */
	public static final class Rift extends EntityRenderer<DoomRiftEntity> {
		public Rift(EntityRendererProvider.Context ctx) {
			super(ctx);
			shadowRadius = 0f;
		}

		@Override
		public void render(DoomRiftEntity e, float yaw, float pt, PoseStack pose, MultiBufferSource buffers, int light) {
			float t = e.tickCount + pt;
			float open = Mth.clamp(t / 20f, 0f, 1f);
			float h = e.size() * 1.6f * open, w = e.size() * 0.8f * open;
			if (h <= 0.01f) {
				return;
			}
			pose.pushPose();
			pose.translate(0, e.getBbHeight() * 0.5, 0);
			pose.mulPose(Axis.YP.rotationDegrees(-entityRenderDispatcher.camera.getYRot() + 180f));
			Matrix4f m = pose.last().pose();
			// the dark centre
			VertexConsumer dark = buffers.getBuffer(RenderType.entityTranslucentEmissive(WHITE));
			int n = 20;
			for (int i = 0; i < n; i++) {
				float a0 = (float) (Math.PI * 2 * i / n), a1 = (float) (Math.PI * 2 * (i + 1) / n);
				float j0 = jag(i, t), j1 = jag(i + 1, t);
				dv(dark, pose.last(), 0, 0);
				dv(dark, pose.last(), Mth.cos(a0) * w * j0, Mth.sin(a0) * h * j0);
				dv(dark, pose.last(), Mth.cos(a1) * w * j1, Mth.sin(a1) * h * j1);
				dv(dark, pose.last(), Mth.cos(a1) * w * j1, Mth.sin(a1) * h * j1);
			}
			// the glowing edge (additive)
			VertexConsumer glow = buffers.getBuffer(RenderType.lightning());
			for (int ring = 0; ring < 2; ring++) {
				float in = ring == 0 ? 0.92f : 1.0f, out = ring == 0 ? 1.12f : 1.35f;
				int alpha = ring == 0 ? 200 : 70;
				for (int i = 0; i < n; i++) {
					float a0 = (float) (Math.PI * 2 * i / n), a1 = (float) (Math.PI * 2 * (i + 1) / n);
					float j0 = jag(i, t), j1 = jag(i + 1, t);
					float c0 = Mth.cos(a0) * w * j0, s0 = Mth.sin(a0) * h * j0, c1 = Mth.cos(a1) * w * j1, s1 = Mth.sin(a1) * h * j1;
					lv(glow, m, c0 * in, s0 * in, 0, 190, 90, 255, alpha);
					lv(glow, m, c1 * in, s1 * in, 0, 190, 90, 255, alpha);
					lv(glow, m, c1 * out, s1 * out, 0, 120, 40, 255, 0);
					lv(glow, m, c0 * out, s0 * out, 0, 120, 40, 255, 0);
				}
			}
			pose.popPose();
		}

		private static float jag(int i, float t) {
			int k = i % 20;
			return 0.85f + 0.15f * Mth.sin(k * 2.7f + t * 0.35f) + 0.06f * Mth.sin(k * 5.3f - t * 0.8f);
		}

		private static void dv(VertexConsumer vc, PoseStack.Pose p, float x, float y) {
			vc.addVertex(p, x, y, 0).setColor(20, 6, 30, 235).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(p, 0, 0, 1);
		}

		@Override
		public ResourceLocation getTextureLocation(DoomRiftEntity e) {
			return WHITE;
		}

		@Override
		public boolean shouldRender(DoomRiftEntity e, net.minecraft.client.renderer.culling.Frustum f, double x, double y, double z) {
			return true;
		}
	}

	static void lv(VertexConsumer vc, Matrix4f m, float x, float y, float z, int r, int g, int b, int a) {
		vc.addVertex(m, x, y, z).setColor(r, g, b, a);
	}

	/** Doom's shots: glowing balls -- green bolts, red-hot missiles, gold stars. */
	public static final class Projectile extends EntityRenderer<DoomProjectileEntity> {
		public Projectile(EntityRendererProvider.Context ctx) {
			super(ctx);
			shadowRadius = 0f;
		}

		/** v0.18.11: a shot you fire yourself (Doom's Armour) starts small in first person, so it never fills your own screen. */
		private float leaving(DoomProjectileEntity e, float pt) {
			var camera = entityRenderDispatcher.camera;
			if (camera == null || camera.isDetached()) {
				return 1f;
			}
			net.minecraft.world.phys.Vec3 off = e.getPosition(pt).subtract(camera.getPosition());
			double d = off.length();
			boolean away = e.tickCount <= 2 || off.dot(e.position().subtract(e.xo, e.yo, e.zo)) > 0;
			return away ? (float) Mth.clamp(d / 8.0, 0.08, 1.0) : 1f;
		}

		@Override
		public void render(DoomProjectileEntity e, float yaw, float pt, PoseStack pose, MultiBufferSource buffers, int light) {
			int rgb;
			float s;
			switch (e.kind()) {
				case DoomProjectileEntity.MISSILE -> {
					rgb = 0xFF5020;
					s = 0.35f;
				}
				case DoomProjectileEntity.STAR -> {
					rgb = 0xFFD040;
					s = 0.8f;
				}
				case DoomProjectileEntity.CLONE_BOLT -> {
					rgb = 0x80FFA0;
					s = 0.25f;
				}
				case DoomProjectileEntity.HEXFIRE -> {
					rgb = 0x30FF60;
					s = 0.6f;
				}
				default -> {
					rgb = 0x40FF70;
					s = 0.35f;
				}
			}
			float t = e.tickCount + pt;
			s *= leaving(e, pt);
			pose.pushPose();
			pose.translate(0, e.getBbHeight() * 0.5, 0);
			pose.mulPose(entityRenderDispatcher.cameraOrientation());
			pose.mulPose(Axis.ZP.rotationDegrees(t * 20f));
			Matrix4f m = pose.last().pose();
			VertexConsumer vc = buffers.getBuffer(RenderType.lightning());
			int r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
			for (int layer = 0; layer < 3; layer++) {
				float q = s * (1f + layer * 0.7f);
				int a = layer == 0 ? 255 : layer == 1 ? 110 : 40;
				int rr = layer == 0 ? Math.min(255, r + 120) : r, gg = layer == 0 ? Math.min(255, g + 120) : g, bb = layer == 0 ? Math.min(255, b + 120) : b;
				lv(vc, m, -q, -q, 0, rr, gg, bb, a);
				lv(vc, m, q, -q, 0, rr, gg, bb, a);
				lv(vc, m, q, q, 0, rr, gg, bb, a);
				lv(vc, m, -q, q, 0, rr, gg, bb, a);
			}
			pose.popPose();
		}

		@Override
		public ResourceLocation getTextureLocation(DoomProjectileEntity e) {
			return WHITE;
		}
	}
}
