package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.client.miraculous.viperion.ViperionRender;
import com.projecthero.mod.client.stand.MandomRender;
import com.projecthero.mod.stand.Stands;
import com.projecthero.mod.stand.data.StandState;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;

/** v0.18.2: Ringo's watch on the first-person right arm, and (Mandom out) its straps clawed into the forearm. See {@link MandomRender}. */
@Mixin(PlayerRenderer.class)
public abstract class MandomFirstPersonArmMixin {
	@Inject(method = "renderHand(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/player/AbstractClientPlayer;Lnet/minecraft/client/model/geom/ModelPart;Lnet/minecraft/client/model/geom/ModelPart;)V",
			at = @At("TAIL"))
	private void projecthero$mandomArm(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, ModelPart arm,
			ModelPart sleeve, CallbackInfo ci) {
		if (player != Minecraft.getInstance().player || player.isInvisible()) {
			return;
		}
		PlayerModel<AbstractClientPlayer> model = ((PlayerRenderer) (Object) this).getModel();
		if (arm != model.rightArm) {
			return;
		}
		StandState s = Stands.peek(player);
		if (!MandomRender.isMandom(s)) {
			return;
		}
		float partial = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
		boolean slim = ViperionRender.slim(player);
		MandomRender.renderWatch(pose, buffers, light, arm, slim, player, s, partial);
		MandomRender.renderArmStraps(pose, buffers, light, arm, slim, player, s, partial);
	}
}
