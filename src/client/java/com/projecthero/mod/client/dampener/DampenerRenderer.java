package com.projecthero.mod.client.dampener;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.dampener.DampenerBlock;
import com.projecthero.mod.dampener.DampenerBlockEntity;

import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** v0.18.11: the Power Dampener's rings, turning against each other while it runs. The rest is the block model. */
public class DampenerRenderer implements BlockEntityRenderer<DampenerBlockEntity> {
	private static final ResourceLocation TEXTURE = ProjectHeroMod.id("textures/entity/power_dampener_ring.png");
	private static final int SIDES = 12;

	public DampenerRenderer(BlockEntityRendererProvider.Context context) {
	}

	@Override
	public void render(DampenerBlockEntity be, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
		boolean large = be.getBlockState().getBlock() instanceof DampenerBlock b && b.large;
		float spin = Mth.lerp(partial, be.spinO, be.spin), on = be.speed;
		VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
		pose.pushPose();
		pose.translate(0.5f, 0f, 0.5f);
		if (large) {
			ring(pose, out, light, 5.6f, 12.5f, 1.2f, spin, 0f, on);
			ring(pose, out, light, 4.2f, 21.5f + Mth.sin(spin * 0.03f) * 0.5f * on, 1f, -spin * 1.3f, 9f * on, on);
			ring(pose, out, light, 3.1f, 25f - Mth.sin(spin * 0.03f) * 0.5f * on, 1f, spin * 1.8f, -12f * on, on);
		} else {
			ring(pose, out, light, 5.1f, 10.5f, 1f, spin, 0f, on);
		}
		pose.popPose();
	}

	/** A flat band round the middle: steel outside, glowing on its inner side and top while it runs. All in block pixels. */
	private static void ring(PoseStack pose, VertexConsumer out, int light, float r, float y, float h, float turn, float tilt, float on) {
		pose.pushPose();
		pose.translate(0f, y / 16f, 0f);
		pose.mulPose(Axis.YP.rotationDegrees(turn));
		pose.mulPose(Axis.XP.rotationDegrees(tilt));
		PoseStack.Pose p = pose.last();
		int lit = on > 0.2f ? LightTexture.FULL_BRIGHT : light, dim = on > 0.2f ? 255 : 110;
		float in = (r - 1f) / 16f, o = r / 16f, t = h / 16f;
		for (int i = 0; i < SIDES; i++) {
			float a = Mth.TWO_PI * i / SIDES, b = Mth.TWO_PI * (i + 1) / SIDES, u0 = (i % 8) / 8f, u1 = u0 + 0.125f;
			float ax = Mth.cos(a), az = Mth.sin(a), bx = Mth.cos(b), bz = Mth.sin(b);
			float nx = Mth.cos((a + b) / 2), nz = Mth.sin((a + b) / 2);
			quad(p, out, light, 255, ax * o, 0, az * o, bx * o, 0, bz * o, bx * o, t, bz * o, ax * o, t, az * o, u0, 0.05f, u1, 0.2f, nx, 0, nz);
			quad(p, out, lit, dim, ax * in, 0, az * in, bx * in, 0, bz * in, bx * in, t, bz * in, ax * in, t, az * in, u0, 0.55f, u1, 0.7f, -nx, 0, -nz);
			quad(p, out, lit, dim, ax * o, t, az * o, bx * o, t, bz * o, bx * in, t, bz * in, ax * in, t, az * in, u0, 0.55f, u1, 0.75f, 0, 1, 0);
			quad(p, out, lit, dim, ax * o, 0, az * o, bx * o, 0, bz * o, bx * in, 0, bz * in, ax * in, 0, az * in, u0, 0.55f, u1, 0.75f, 0, -1, 0);
		}
		pose.popPose();
	}

	private static void quad(PoseStack.Pose p, VertexConsumer out, int light, int c, float x0, float y0, float z0, float x1, float y1, float z1, float x2, float y2,
			float z2, float x3, float y3, float z3, float u0, float v0, float u1, float v1, float nx, float ny, float nz) {
		v(p, out, light, c, x0, y0, z0, u0, v1, nx, ny, nz);
		v(p, out, light, c, x1, y1, z1, u1, v1, nx, ny, nz);
		v(p, out, light, c, x2, y2, z2, u1, v0, nx, ny, nz);
		v(p, out, light, c, x3, y3, z3, u0, v0, nx, ny, nz);
	}

	private static void v(PoseStack.Pose p, VertexConsumer out, int light, int c, float x, float y, float z, float u, float v, float nx, float ny, float nz) {
		out.addVertex(p, x, y, z).setColor(c, c, c, 255).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, nx, ny, nz);
	}
}
