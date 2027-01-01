package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.client.hulk.HulkRenderer;
import com.projecthero.mod.client.hulk.HulkWorldBreakerLayer;
import com.projecthero.mod.client.wolverine.WolverineFlesh;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;

/**
 * v0.12.17: the first-person hand follows the Wolverine flesh look. While the flesh is showing, vanilla's
 * {@code renderHand} is fed the flesh texture in place of the player's skin; while the skin is fading
 * back, the arm is drawn a second time with the real skin at rising alpha.
 */
@Mixin(PlayerRenderer.class)
public abstract class PlayerRendererFleshHandMixin {
	private static final ResourceLocation FLESH = ProjectHeroMod.id("textures/entity/wolverine_flesh.png");
	private static final ResourceLocation HULK = ProjectHeroMod.id("textures/entity/hulk_skin.png");

	@Redirect(method = "renderHand(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/player/AbstractClientPlayer;Lnet/minecraft/client/model/geom/ModelPart;Lnet/minecraft/client/model/geom/ModelPart;)V",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/AbstractClientPlayer;getSkin()Lnet/minecraft/client/resources/PlayerSkin;"))
	private PlayerSkin projecthero$fleshHandSkin(AbstractClientPlayer player) {
		PlayerSkin skin = player.getSkin();
		// v0.13.12: the Hulk's first-person arm is the Hulk skin
		// v0.16.4: only once the morph has swapped to the Hulk body; before that Banner's arm shows the green spreading
		if (com.projecthero.mod.hulk.Hulk.hasPower(player)) {
			float partial = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
			if (com.projecthero.mod.client.hulk.HulkMorph.hulkShown(player, partial)) {
				return new PlayerSkin(HULK, skin.textureUrl(), skin.capeTexture(), skin.elytraTexture(), PlayerSkin.Model.WIDE, skin.secure());
			}
			ResourceLocation morph = com.projecthero.mod.client.hulk.HulkMorphSkin.texture(player, skin.texture(), partial);
			if (morph != skin.texture()) {
				return new PlayerSkin(morph, skin.textureUrl(), skin.capeTexture(), skin.elytraTexture(), skin.model(), skin.secure());
			}
		}
		if (player == Minecraft.getInstance().player && WolverineFlesh.active(player, 1.0f)) {
			return new PlayerSkin(FLESH, skin.textureUrl(), skin.capeTexture(), skin.elytraTexture(), skin.model(), skin.secure());
		}
		return skin;
	}

	/** v0.18.12: once he is the Hulk, vanilla's arm and sleeve are not drawn; his own big arm is, in the same pose. */
	@WrapOperation(method = "renderHand(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/player/AbstractClientPlayer;Lnet/minecraft/client/model/geom/ModelPart;Lnet/minecraft/client/model/geom/ModelPart;)V",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/geom/ModelPart;render(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;II)V"))
	private void projecthero$hulkArm(ModelPart part, PoseStack pose, VertexConsumer vertices, int light, int overlay, Operation<Void> original,
			@Local(argsOnly = true) MultiBufferSource buffers, @Local(argsOnly = true) AbstractClientPlayer player,
			@Local(argsOnly = true, ordinal = 0) ModelPart arm) {
		HulkRenderer hulk = HulkRenderer.get();
		if (hulk == null || !com.projecthero.mod.hulk.Hulk.hasPower(player) || !com.projecthero.mod.client.hulk.HulkMorph.hulkShown(player,
				Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false))) {
			original.call(part, pose, vertices, light, overlay);
			return;
		}
		if (part == arm) {
			boolean right = arm == ((PlayerRenderer) (Object) this).getModel().rightArm;
			hulk.renderArm(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(HulkWorldBreakerLayer.SKIN)), light, 0xFFFFFFFF, arm, right);
			com.projecthero.mod.client.hulk.HulkGlowLayer.renderArm(hulk, pose, buffers, player,
					Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false), arm, right);
		}
	}

	@Inject(method = "renderHand(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/player/AbstractClientPlayer;Lnet/minecraft/client/model/geom/ModelPart;Lnet/minecraft/client/model/geom/ModelPart;)V",
			at = @At("TAIL"))
	private void projecthero$skinFadeOverHand(PoseStack pose, MultiBufferSource buffers, int light,
			AbstractClientPlayer player, ModelPart arm, ModelPart sleeve, CallbackInfo ci) {
		if (player != Minecraft.getInstance().player) {
			return;
		}
		float alpha = WolverineFlesh.skinAlpha(player, 1.0f);
		if (alpha <= 0.01f || alpha >= 1.0f) {
			com.projecthero.mod.client.wolverine.WolverineSkinLayer.hand(pose, buffers, light, player, arm, sleeve); // v0.18.2
			return;
		}
		var buffer = buffers.getBuffer(RenderType.entityTranslucent(player.getSkin().texture()));
		int argb = (Math.round(alpha * 255.0f) << 24) | 0xFFFFFF;
		arm.render(pose, buffer, light, OverlayTexture.NO_OVERLAY, argb);
		sleeve.render(pose, buffer, light, OverlayTexture.NO_OVERLAY, argb);
	}
}
