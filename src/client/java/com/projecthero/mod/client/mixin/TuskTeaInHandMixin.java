package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.client.stand.TuskHand;
import com.projecthero.mod.client.stand.TuskTea;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

/** v0.18.2 Tusk's Herbal Tea, first person: the arm and the cup instead of the held items. */
@Mixin(ItemInHandRenderer.class)
public abstract class TuskTeaInHandMixin {
	@Inject(method = "renderArmWithItem", at = @At("HEAD"), cancellable = true)
	private void projecthero$tea(AbstractClientPlayer player, float partialTick, float pitch, InteractionHand hand, float swingProgress,
			ItemStack stack, float equipProgress, PoseStack pose, MultiBufferSource buffers, int light, CallbackInfo ci) {
		if (!TuskTea.drinking(player, partialTick)) {
			if (hand == InteractionHand.MAIN_HAND && TuskHand.shooting(player, partialTick)) {
				TuskHand.firstPersonArm(pose, buffers, light, player, partialTick); // round 3: the shooting hand
				ci.cancel();
			}
			return;
		}
		if (hand == InteractionHand.MAIN_HAND) {
			TuskTea.firstPerson(pose, buffers, light, player, partialTick);
		}
		ci.cancel();
	}
}
