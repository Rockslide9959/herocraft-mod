package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.client.ghostrider.GhostRiderRender;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;

/**
 * v0.16.5: Ghost Rider's sleeve in first person -- drawn over the bare arm vanilla just rendered (the skin's own sleeve
 * layer is hidden by {@code PlayerModelMixin} while he shows), so it rides every swing of the hand.
 */
@Mixin(PlayerRenderer.class)
public abstract class GhostRiderFirstPersonArmMixin {
	@Inject(method = "renderHand(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/player/AbstractClientPlayer;Lnet/minecraft/client/model/geom/ModelPart;Lnet/minecraft/client/model/geom/ModelPart;)V",
			at = @At("TAIL"))
	private void projecthero$ghostRiderSleeve(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player,
			ModelPart arm, ModelPart sleeve, CallbackInfo ci) {
		if (player != Minecraft.getInstance().player || player.isInvisible()) {
			return;
		}
		float partial = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
		PlayerModel<AbstractClientPlayer> model = ((PlayerRenderer) (Object) this).getModel();
		com.projecthero.mod.client.ghostrider.GhostRiderGun.renderFirstPerson(pose, buffers, player, arm, arm == model.rightArm, partial); // v0.18.11
		GhostRiderRender.Anim anim = GhostRiderRender.anim(player, partial);
		if (anim.cover() <= 0f && anim.mask() != GhostRiderRender.UNION) {
			return;
		}
		GhostRiderRender.renderArm(pose, buffers, light, arm, arm == model.rightArm, anim, player.tickCount + partial);
	}
}
