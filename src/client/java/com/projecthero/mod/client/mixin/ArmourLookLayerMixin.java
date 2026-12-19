package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.client.cosmetic.ArmourLookClient;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;

/**
 * v0.18.8 (user): the comma menu's Armour page -- worn armour drawn see-through or not at all, for everyone who sees the player
 * ({@link ArmourLookClient}). Purely cosmetic.
 *
 * <ul>
 *   <li>Each of the four pieces is wrapped in {@code render}: an Off piece is skipped, a faded one sets {@link #projecthero$alpha}
 *       for the duration of that piece.</li>
 *   <li>While faded, the armour texture and its trim are drawn with the translucent entity render type and the alpha in the
 *       vertex colour; at 100% nothing changes (vanilla's cutout path, byte for byte).</li>
 *   <li>The enchantment glint is additive and has no vertex colour, so it can't fade: it is left off below
 *       {@link ArmourLookClient#GLINT_MIN}.</li>
 * </ul>
 * The suit mixins that hide the whole layer ({@code HumanoidArmorLayerMixin}, {@code CarapaceArmorMixin}, ...) cancel at the head
 * of {@code render}, before any of this runs, so they keep working unchanged.
 */
@Mixin(HumanoidArmorLayer.class)
public abstract class ArmourLookLayerMixin {
	@Unique
	private float projecthero$alpha = 1f;

	@WrapOperation(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/layers/HumanoidArmorLayer;renderArmorPiece(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/EquipmentSlot;ILnet/minecraft/client/model/HumanoidModel;)V"))
	private void projecthero$armourLookPiece(HumanoidArmorLayer<?, ?, ?> layer, PoseStack pose, MultiBufferSource buffers, LivingEntity entity,
			EquipmentSlot slot, int light, HumanoidModel<?> model, Operation<Void> original) {
		float alpha = ArmourLookClient.covers(entity.getItemBySlot(slot)) ? ArmourLookClient.alpha(entity, slot) : 1f;
		if (alpha <= 0.004f) {
			return;
		}
		projecthero$alpha = alpha;
		try {
			original.call(layer, pose, buffers, entity, slot, light, model);
		} finally {
			projecthero$alpha = 1f;
		}
	}

	@WrapOperation(method = "renderModel", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/RenderType;armorCutoutNoCull(Lnet/minecraft/resources/ResourceLocation;)Lnet/minecraft/client/renderer/RenderType;"))
	private RenderType projecthero$armourLookType(ResourceLocation texture, Operation<RenderType> original) {
		return projecthero$alpha < 1f ? RenderType.entityTranslucent(texture) : original.call(texture);
	}

	@WrapOperation(method = "renderModel", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/model/HumanoidModel;renderToBuffer(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V"))
	private void projecthero$armourLookColour(HumanoidModel<?> model, PoseStack pose, VertexConsumer buffer, int light, int overlay, int colour,
			Operation<Void> original) {
		original.call(model, pose, buffer, light, overlay, projecthero$alpha < 1f ? ArmourLookClient.fade(colour, projecthero$alpha) : colour);
	}

	@WrapOperation(method = "renderTrim", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/Sheets;armorTrimsSheet(Z)Lnet/minecraft/client/renderer/RenderType;"))
	private RenderType projecthero$armourLookTrimType(boolean decal, Operation<RenderType> original) {
		return projecthero$alpha < 1f ? RenderType.entityTranslucent(Sheets.ARMOR_TRIMS_SHEET) : original.call(decal);
	}

	@WrapOperation(method = "renderTrim", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/model/HumanoidModel;renderToBuffer(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;II)V"))
	private void projecthero$armourLookTrimColour(HumanoidModel<?> model, PoseStack pose, VertexConsumer buffer, int light, int overlay,
			Operation<Void> original) {
		if (projecthero$alpha < 1f) {
			model.renderToBuffer(pose, buffer, light, overlay, ArmourLookClient.fade(-1, projecthero$alpha));
		} else {
			original.call(model, pose, buffer, light, overlay);
		}
	}

	@Inject(method = "renderGlint", at = @At("HEAD"), cancellable = true)
	private void projecthero$armourLookGlint(PoseStack pose, MultiBufferSource buffers, int light, HumanoidModel<?> model, CallbackInfo ci) {
		if (projecthero$alpha < ArmourLookClient.GLINT_MIN) {
			ci.cancel();
		}
	}
}
