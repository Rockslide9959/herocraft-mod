package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.client.ironman.IronManMk2FirstPerson;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;

/**
 * v0.17.7 (user), first person: the Mk II Golden Avenger's moves play on both empty hands ({@link IronManMk2FirstPerson}) --
 * the same pattern as the Mk I ({@code ItemInHandRendererIronManMk1Mixin}): vanilla's own punch swing and equip dip held off
 * while a move owns them, only when the main hand is empty.
 */
@Mixin(ItemInHandRenderer.class)
public abstract class ItemInHandRendererIronManMk2Mixin {
	@Shadow
	protected abstract void renderPlayerArm(PoseStack pose, MultiBufferSource buffers, int light, float equipProgress, float swingProgress,
			HumanoidArm arm);

	@Inject(method = "renderArmWithItem", at = @At("HEAD"), cancellable = true)
	private void projecthero$ironManMk2Hands(AbstractClientPlayer player, float partialTick, float pitch, InteractionHand hand,
			float swingProgress, ItemStack stack, float equipProgress, PoseStack pose, MultiBufferSource buffers, int light, CallbackInfo ci) {
		if (!stack.isEmpty() || player.isInvisible() || !player.getMainHandItem().isEmpty()) {
			return;
		}
		float w = IronManMk2FirstPerson.weight(player);
		if (w <= 0.001f) {
			return;
		}
		boolean main = hand == InteractionHand.MAIN_HAND;
		// v0.17.7 round 2 (user): the skating sway (no move playing) only moves the main hand and keeps vanilla's punch swing
		float move = IronManMk2FirstPerson.moveWeight(player);
		if (move <= 0.001f && !main) {
			return;
		}
		HumanoidArm arm = main ? player.getMainArm() : player.getMainArm().getOpposite();
		pose.pushPose();
		IronManMk2FirstPerson.apply(player, arm, partialTick, pose);
		float keep = 1f - Math.min(1f, move);
		renderPlayerArm(pose, buffers, light, main ? equipProgress * keep : 0f, main ? swingProgress * keep : 0f, arm);
		pose.popPose();
		ci.cancel();
	}
}
