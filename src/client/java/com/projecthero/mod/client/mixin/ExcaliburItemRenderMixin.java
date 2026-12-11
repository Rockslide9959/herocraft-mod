package com.projecthero.mod.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.arthur.ArthurItems;
import com.projecthero.mod.client.arthur.ExcaliburRender;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** v0.18.5 Excalibur: the flat icon in the GUI, and the 5% Invisible Air blade without the alpha cut-off ({@link ExcaliburRender}). */
@Mixin(ItemRenderer.class)
public abstract class ExcaliburItemRenderMixin {
	@Shadow
	private void renderModelLists(BakedModel model, ItemStack stack, int light, int overlay, PoseStack pose, VertexConsumer buffer) {
	}

	@Inject(method = "render(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;ZLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;IILnet/minecraft/client/resources/model/BakedModel;)V",
			at = @At("HEAD"), cancellable = true)
	private void projecthero$excalibur(ItemStack stack, ItemDisplayContext context, boolean leftHand, PoseStack pose, MultiBufferSource buffers,
			int light, int overlay, BakedModel model, CallbackInfo ci) {
		if (stack.isEmpty() || !stack.is(ArthurItems.EXCALIBUR)) {
			return;
		}
		BakedModel icon = ExcaliburRender.guiIcon(context, model);
		if (icon != null) {
			((ItemRenderer) (Object) this).render(stack, context, leftHand, pose, buffers, light, overlay, icon);
			ci.cancel();
			return;
		}
		if (context != ItemDisplayContext.GUI && ExcaliburRender.isAir(model)) {
			pose.pushPose();
			model.getTransforms().getTransform(context).apply(leftHand, pose);
			pose.translate(-0.5f, -0.5f, -0.5f);
			renderModelLists(model, stack, light, overlay, pose, buffers.getBuffer(ExcaliburRender.AIR));
			pose.popPose();
			ci.cancel();
		}
	}
}
