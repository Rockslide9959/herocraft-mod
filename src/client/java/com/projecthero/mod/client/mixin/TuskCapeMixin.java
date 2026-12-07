package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.stand.Tusk;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.CapeLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.player.Player;

/** v0.18.2: a crawling Tusk user's cape hangs from the propped-up torso ({@code TuskCrawlPose}), not from where a flat one would be. */
@Mixin(CapeLayer.class)
public abstract class TuskCapeMixin {
	@WrapMethod(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/player/AbstractClientPlayer;FFFFFF)V")
	private void projecthero$crawlCape(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, float a, float b, float c, float d, float e,
			float f, Operation<Void> original) {
		if (p instanceof Player player && Tusk.crawls(player) && ((RenderLayer<?, ?>) (Object) this).getParentModel() instanceof HumanoidModel<?> m) {
			pose.pushPose();
			m.body.translateAndRotate(pose);
			original.call(pose, buffers, light, p, a, b, c, d, e, f);
			pose.popPose();
			return;
		}
		original.call(pose, buffers, light, p, a, b, c, d, e, f);
	}
}
