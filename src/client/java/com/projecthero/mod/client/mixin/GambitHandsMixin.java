package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.client.gambit.GambitClient;
import com.projecthero.mod.client.gambit.GambitPose;
import com.projecthero.mod.gambit.Gambit;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;

/** v0.18.2: Gambit's first-person arms ({@link GambitPose#firstPerson}); a held item is put away while a move needs the hand. */
@Mixin(ItemInHandRenderer.class)
public abstract class GambitHandsMixin {
	@Shadow
	protected abstract void renderPlayerArm(PoseStack pose, MultiBufferSource buffers, int light, float equipProgress, float swingProgress, HumanoidArm arm);

	@Inject(method = "renderArmWithItem", at = @At("HEAD"), cancellable = true)
	private void projecthero$gambitArms(AbstractClientPlayer player, float partialTick, float pitch, InteractionHand hand, float swingProgress, ItemStack stack,
			float equipProgress, PoseStack pose, MultiBufferSource buffers, int light, CallbackInfo ci) {
		if (!Gambit.hasPower(player) || player.isInvisible()) {
			return;
		}
		HumanoidArm arm = hand == InteractionHand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite();
		if (hand == InteractionHand.MAIN_HAND) {
			GambitClient.firstPersonRoyal(pose, buffers, player, partialTick);
		}
		if (!stack.isEmpty() && !GambitPose.hidesItem(player, partialTick)) {
			return;
		}
		pose.pushPose();
		if (GambitPose.firstPerson(player, arm, partialTick, pose)) {
			renderPlayerArm(pose, buffers, light, 0f, 0f, arm);
			ci.cancel();
		}
		pose.popPose();
	}

	/** Charge Object: the held item itself is cocked back and thrown. */
	@Inject(method = "renderItem", at = @At("HEAD"))
	private void projecthero$gambitThrow(net.minecraft.world.entity.LivingEntity entity, ItemStack stack, net.minecraft.world.item.ItemDisplayContext context,
			boolean left, PoseStack pose, MultiBufferSource buffers, int light, CallbackInfo ci) {
		if (context.firstPerson() && entity instanceof AbstractClientPlayer player && stack == player.getMainHandItem()) {
			GambitPose.itemThrow(player, net.minecraft.client.Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false), pose);
		}
	}
}
