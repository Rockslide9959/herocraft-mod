package com.projecthero.mod.client.ironman.hulkbuster2;

import org.joml.Matrix4f;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;

/** v0.18.11 Hulkbuster V2: the chest repair, hung on the worn suit's own body, so the pod walks, turns and ducks with it. */
final class HulkbusterRepairLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
	HulkbusterRepairLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
		super(parent);
	}

	@Override
	public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, float limbSwing, float limbSwingAmount, float partial, float age,
			float headYaw, float headPitch) {
		if (p.isInvisible() || !HulkbusterSwapView.mending(p) || Minecraft.getInstance().screen instanceof AbstractContainerScreen<?>) {
			return;
		}
		pose.pushPose();
		getParentModel().body.translateAndRotate(pose);
		// model parts hang down from the neck in sixteenths; the clip stands on its soles in the skin's own pixels
		Matrix4f base = new Matrix4f(pose.last().pose()).scale(1f / 16f, -1f / 16f, 1f / 16f).translate(0f, -24f, 0f);
		pose.popPose();
		HulkbusterSwapView.mend(p, partial, base, buffers, light, false);
	}
}
