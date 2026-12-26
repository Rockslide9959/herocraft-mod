package com.projecthero.mod.client.vision;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.vision.Vision;
import com.projecthero.mod.vision.VisionVeil;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.11: the Phase Veil on everyone it covers: a flickering gold shell of their own shape. Vision himself has the phase shell of
 * {@link VisionSuitLayer} instead.
 */
public class VisionVeilLayer<T extends LivingEntity, M extends EntityModel<T>> extends RenderLayer<T, M> {
	public VisionVeilLayer(RenderLayerParent<T, M> parent) {
		super(parent);
	}

	@Override
	public void render(PoseStack pose, MultiBufferSource buffers, int light, T entity, float limbSwing, float limbSwingAmount, float partialTick,
			float ageInTicks, float netHeadYaw, float headPitch) {
		if (entity.isInvisible() || !VisionVeil.veiled(entity) || entity instanceof Player p && Vision.hasPower(p)) {
			return;
		}
		float k = 0.55f + 0.2f * Mth.sin(ageInTicks * 0.9f) + 0.1f * Mth.sin(ageInTicks * 2.3f + 1f);
		int colour = 0xFF000000 | Math.round(255 * k) << 16 | Math.round(215 * k) << 8 | Math.round(120 * k);
		float middle = 1.501f - entity.getBbHeight() * 0.5f; // the model hangs upside down from 1.501 blocks up
		pose.pushPose();
		pose.translate(0f, middle, 0f);
		pose.scale(1.06f, 1.04f, 1.06f);
		pose.translate(0f, -middle, 0f);
		getParentModel().renderToBuffer(pose, buffers.getBuffer(RenderType.eyes(getTextureLocation(entity))), LightTexture.FULL_BRIGHT,
				OverlayTexture.NO_OVERLAY, colour);
		pose.popPose();
	}
}
