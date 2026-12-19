package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.client.asta.AstaSkins;
import com.projecthero.mod.client.asta.AstaUnionRenderer;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.resources.ResourceLocation;

/**
 * v0.18.7 Asta: his form's skin (third person through {@code getTextureLocation}, the first-person arm through {@code renderHand}'s
 * skin), and in Devil Union the GeckoLib body ({@link AstaUnionRenderer}) in place of the player.
 */
@Mixin(PlayerRenderer.class)
public abstract class AstaPlayerRenderMixin {
	@Inject(method = "<init>", at = @At("TAIL"))
	private void projecthero$buildAstaUnion(EntityRendererProvider.Context context, boolean slim, CallbackInfo ci) {
		AstaUnionRenderer.rebuild(context);
	}

	@Inject(method = "getTextureLocation(Lnet/minecraft/client/player/AbstractClientPlayer;)Lnet/minecraft/resources/ResourceLocation;",
			at = @At("RETURN"), cancellable = true)
	private void projecthero$astaSkin(AbstractClientPlayer player, CallbackInfoReturnable<ResourceLocation> cir) {
		ResourceLocation skin = AstaSkins.skin(player);
		if (skin != null) {
			cir.setReturnValue(skin);
		}
	}

	@ModifyVariable(method = "renderHand(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/player/AbstractClientPlayer;Lnet/minecraft/client/model/geom/ModelPart;Lnet/minecraft/client/model/geom/ModelPart;)V",
			at = @At("STORE"), ordinal = 0)
	private ResourceLocation projecthero$astaArm(ResourceLocation skin, PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player) {
		ResourceLocation asta = AstaSkins.skin(player);
		return asta != null ? asta : skin;
	}

	@Inject(method = "render(Lnet/minecraft/client/player/AbstractClientPlayer;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
			at = @At("HEAD"), cancellable = true)
	private void projecthero$renderUnion(AbstractClientPlayer player, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light,
			CallbackInfo ci) {
		if (com.projecthero.mod.client.asta.AstaOrbRenderer.hides(player)) {
			ci.cancel(); // v0.18.10: inside the transformation orb
			return;
		}
		AstaUnionRenderer renderer = AstaUnionRenderer.get();
		if (renderer == null || player.isSpectator() || !AstaSkins.union(player)) {
			return;
		}
		ci.cancel();
		if (!player.isInvisible()) {
			renderer.render(player, yaw, partial, pose, buffers, light);
		}
	}
}
