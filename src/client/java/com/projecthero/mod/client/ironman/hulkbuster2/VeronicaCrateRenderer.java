package com.projecthero.mod.client.ironman.hulkbuster2;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.projecthero.mod.client.ironman.HulkbusterCrateRenderer;
import com.projecthero.mod.ironman.hulkbuster2.VeronicaCrateEntity;

import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** v0.18.11 Hulkbuster V2: Veronica's steel crate ({@link VeronicaCrateEntity}), in the colours of the Hulkbuster I's drop crate. */
public class VeronicaCrateRenderer extends EntityRenderer<VeronicaCrateEntity> {
	/** Texels of {@code hulkbuster_crate.png}: one flat colour each. */
	private static final int RED = 0, RED_DARK = 1, GOLD = 2, BLUE = 3, GOLD_DARK = 8;
	private static final float PX = 1f / 16f;

	public VeronicaCrateRenderer(EntityRendererProvider.Context context) {
		super(context);
		shadowRadius = 0f;
	}

	@Override
	public ResourceLocation getTextureLocation(VeronicaCrateEntity e) {
		return HulkbusterCrateRenderer.TEXTURE;
	}

	@Override
	public boolean shouldRender(VeronicaCrateEntity e, Frustum frustum, double x, double y, double z) {
		return frustum.isVisible(e.getBoundingBox().inflate(2).expandTowards(0, VeronicaCrateEntity.HEIGHT, 0));
	}

	@Override
	public void render(VeronicaCrateEntity e, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
		float age = e.tickCount + partial;
		boolean falling = age < VeronicaCrateEntity.FALL, lifting = age > VeronicaCrateEntity.FALL + VeronicaCrateEntity.STAND;
		float since = age - VeronicaCrateEntity.FALL;
		float squash = since >= 0 && since < 6 ? 1f - 0.16f * Mth.sin(since / 6f * Mth.PI) : 1f;
		VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(HulkbusterCrateRenderer.TEXTURE));
		int glow = LightTexture.FULL_BRIGHT;
		pose.pushPose();
		pose.translate(0, VeronicaCrateEntity.height(age) - (falling || lifting ? 0 : 0.2f), 0);
		pose.mulPose(Axis.YP.rotationDegrees(-e.getYRot() + (falling ? (VeronicaCrateEntity.FALL - age) * 9f : 0f)));
		if (!falling && !lifting) {
			pose.mulPose(Axis.ZP.rotationDegrees(4f)); // dug in a little crooked
		}
		pose.scale(2f - squash, squash, 2f - squash);
		box(pose, vc, -15, 1, -15, 15, 41, 15, RED, light);
		for (int x : new int[] { -16, 13 }) { // gold corner posts
			for (int z : new int[] { -16, 13 }) {
				box(pose, vc, x, 0, z, x + 3, 42, z + 3, GOLD, light);
			}
		}
		box(pose, vc, -15.6f, 0, -15.6f, 15.6f, 4, 15.6f, GOLD_DARK, light);
		box(pose, vc, -15.6f, 38, -15.6f, 15.6f, 42, 15.6f, GOLD_DARK, light);
		box(pose, vc, -8, 42, -8, 8, 44, 8, RED_DARK, light);
		// a lit band round the middle, and a panel on every side
		box(pose, vc, -15.4f, 20, -15.4f, 15.4f, 22, 15.4f, BLUE, glow);
		box(pose, vc, -9, 8, -15.5f, 9, 17, 15.5f, RED_DARK, light);
		box(pose, vc, -15.5f, 8, -9, 15.5f, 17, 9, RED_DARK, light);
		box(pose, vc, -9, 25, -15.5f, 9, 34, 15.5f, RED_DARK, light);
		box(pose, vc, -15.5f, 25, -9, 15.5f, 34, 9, RED_DARK, light);
		if (falling || lifting) { // the burn: a trail over it on the way down, a plume under it on the way up
			float len = falling ? 120 : 40 + 14 * Mth.sin(age * 2.3f);
			float y0 = falling ? 44 : -len, y1 = falling ? 44 + len : 0;
			VertexConsumer fire = buffers.getBuffer(RenderType.lightning());
			beam(pose, fire, 9, y0, y1, falling, 255, 150, 50, 130);
			beam(pose, fire, 5, y0, falling ? y1 * 0.8f : y1, falling, 255, 235, 170, 190);
		}
		pose.popPose();
		super.render(e, yaw, partial, pose, buffers, light);
	}

	/** A square column that fades out at its far end (the top when {@code up}). */
	private static void beam(PoseStack pose, VertexConsumer vc, float r, float y0, float y1, boolean up, int cr, int cg, int cb, int a) {
		PoseStack.Pose m = pose.last();
		float q = r * PX, lo = y0 * PX, hi = y1 * PX;
		int al = up ? a : 0, ah = up ? 0 : a;
		float[][] c = { { -q, -q }, { q, -q }, { q, q }, { -q, q } };
		for (int i = 0; i < 4; i++) {
			float[] p = c[i], n = c[(i + 1) % 4];
			vc.addVertex(m, p[0], lo, p[1]).setColor(cr, cg, cb, al);
			vc.addVertex(m, n[0], lo, n[1]).setColor(cr, cg, cb, al);
			vc.addVertex(m, n[0], hi, n[1]).setColor(cr, cg, cb, ah);
			vc.addVertex(m, p[0], hi, p[1]).setColor(cr, cg, cb, ah);
			vc.addVertex(m, p[0], hi, p[1]).setColor(cr, cg, cb, ah);
			vc.addVertex(m, n[0], hi, n[1]).setColor(cr, cg, cb, ah);
			vc.addVertex(m, n[0], lo, n[1]).setColor(cr, cg, cb, al);
			vc.addVertex(m, p[0], lo, p[1]).setColor(cr, cg, cb, al);
		}
	}

	/** A box in model px, every face the flat texel of {@code swatch}. */
	private static void box(PoseStack pose, VertexConsumer vc, float x0, float y0, float z0, float x1, float y1, float z1, int swatch,
			int light) {
		float ax = x0 * PX, ay = y0 * PX, az = z0 * PX, bx = x1 * PX, by = y1 * PX, bz = z1 * PX;
		float u = (swatch * 4 + 2) / 64f, v = 2f / 64f;
		PoseStack.Pose p = pose.last();
		float[][] f = {
				{ 0, 0, 1, ax, ay, bz, bx, ay, bz, bx, by, bz, ax, by, bz },
				{ 0, 0, -1, bx, ay, az, ax, ay, az, ax, by, az, bx, by, az },
				{ 1, 0, 0, bx, ay, bz, bx, ay, az, bx, by, az, bx, by, bz },
				{ -1, 0, 0, ax, ay, az, ax, ay, bz, ax, by, bz, ax, by, az },
				{ 0, 1, 0, ax, by, bz, bx, by, bz, bx, by, az, ax, by, az },
				{ 0, -1, 0, ax, ay, az, bx, ay, az, bx, ay, bz, ax, ay, bz } };
		for (float[] q : f) {
			for (int k = 0; k < 4; k++) {
				vc.addVertex(p, q[3 + k * 3], q[4 + k * 3], q[5 + k * 3]).setColor(255, 255, 255, 255).setUv(u, v)
						.setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, q[0], q[1], q[2]);
			}
		}
	}
}
