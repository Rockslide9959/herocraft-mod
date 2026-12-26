package com.projecthero.mod.client.dampener;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.dampener.Cuffs;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;

/** v0.18.11: the Power Cuffs on somebody's wrists, for players and criminals: a band on each and three links between. */
public class CuffsLayer<T extends LivingEntity, M extends HumanoidModel<T>> extends RenderLayer<T, M> {
	private static final ResourceLocation TEXTURE = ProjectHeroMod.id("textures/entity/power_cuffs.png");

	public CuffsLayer(RenderLayerParent<T, M> parent) {
		super(parent);
	}

	@Override
	public void render(PoseStack pose, MultiBufferSource buffers, int light, T e, float limb, float amount, float partial, float age, float yaw, float pitch) {
		if (Cuffs.worn(e) == null || e.isInvisible()) {
			return;
		}
		VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
		HumanoidModel<?> m = getParentModel();
		arm(m.rightArm, pose, out, light, -1f);
		arm(m.leftArm, pose, out, light, 1f);
	}

	private static void arm(ModelPart arm, PoseStack pose, VertexConsumer out, int light, float side) {
		if (!arm.visible) {
			return;
		}
		pose.pushPose();
		arm.translateAndRotate(pose);
		// the arm is 4 wide (slim ones 3), 4 deep, its wrist about 8 down from the shoulder; x is outwards for this side
		box(pose, out, light, side > 0 ? -1.4f : -3.4f, 6.6f, -2.4f, side > 0 ? 3.4f : 1.4f, 8.6f, 2.4f, 0f, 0f, 0.6f, 0.45f);
		if (side < 0) { // the links, from the right wrist to the left one
			box(pose, out, light, 1.4f, 7.2f, -1.6f, 2.6f, 8f, -0.8f, 0.66f, 0.52f, 0.95f, 0.95f);
			box(pose, out, light, 2.4f, 7.4f, -1.9f, 3.6f, 7.8f, -0.5f, 0.05f, 0.05f, 0.3f, 0.3f);
			box(pose, out, light, 3.4f, 7.2f, -1.6f, 4.6f, 8f, -0.8f, 0.66f, 0.52f, 0.95f, 0.95f);
		}
		pose.popPose();
	}

	private static void box(PoseStack pose, VertexConsumer out, int light, float x0, float y0, float z0, float x1, float y1, float z1, float u0, float v0, float u1, float v1) {
		PoseStack.Pose p = pose.last();
		float[][] c = { { x0, y0, z0 }, { x1, y0, z0 }, { x1, y1, z0 }, { x0, y1, z0 }, { x0, y0, z1 }, { x1, y0, z1 }, { x1, y1, z1 }, { x0, y1, z1 } };
		int[][] f = { { 0, 1, 2, 3 }, { 5, 4, 7, 6 }, { 4, 0, 3, 7 }, { 1, 5, 6, 2 }, { 4, 5, 1, 0 }, { 3, 2, 6, 7 } };
		float[][] n = { { 0, 0, -1 }, { 0, 0, 1 }, { -1, 0, 0 }, { 1, 0, 0 }, { 0, -1, 0 }, { 0, 1, 0 } };
		for (int i = 0; i < 6; i++) {
			for (int k = 0; k < 4; k++) {
				float[] v = c[f[i][k]];
				out.addVertex(p, v[0] / 16f, v[1] / 16f, v[2] / 16f).setColor(-1).setUv(k == 0 || k == 3 ? u0 : u1, k < 2 ? v0 : v1)
						.setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, n[i][0], n[i][1], n[i][2]);
			}
		}
	}
}
