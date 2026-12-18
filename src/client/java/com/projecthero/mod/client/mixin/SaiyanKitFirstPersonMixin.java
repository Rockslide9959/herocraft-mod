package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.client.quirk.QuirkFirstPersonPose;
import com.projecthero.mod.client.saiyan.kit.SaiyanKitPose;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;

/**
 * v0.17.3 Saiyan revamp: the move kit's first-person arm clips ({@link SaiyanKitPose#firstPerson}) on the bare main arm just
 * before vanilla draws it, and the posed off arm too for a two-handed clip (the QuirkFirstPersonPoseMixin pattern).
 */
@Mixin(ItemInHandRenderer.class)
public abstract class SaiyanKitFirstPersonMixin {
	@Shadow
	protected abstract void renderPlayerArm(PoseStack pose, MultiBufferSource buffers, int light, float equippedProgress, float swingProgress,
			HumanoidArm side);

	/**
	 * v0.18.3 round 3: the Kamehameha draws both first-person arms itself, placed in view space so they never cross
	 * ({@link com.projecthero.mod.client.saiyan.kit.SaiyanKameFpArms}); vanilla's main-hand arm is skipped meanwhile.
	 */
	@Inject(method = "renderArmWithItem", at = @At("HEAD"), cancellable = true)
	private void projecthero$saiyanKameArms(AbstractClientPlayer player, float partialTick, float pitch, InteractionHand hand, float swingProgress,
			ItemStack stack, float equipProgress, PoseStack pose, MultiBufferSource buffers, int light, CallbackInfo ci) {
		if (hand == InteractionHand.MAIN_HAND && player == Minecraft.getInstance().player
				&& com.projecthero.mod.client.saiyan.kit.SaiyanKameFpArms.active(player)) {
			com.projecthero.mod.client.saiyan.kit.SaiyanKameFpArms.render(pose, buffers, light, player, partialTick);
			ci.cancel();
		}
	}

	@Inject(method = "renderArmWithItem", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/ItemInHandRenderer;renderPlayerArm(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;IFFLnet/minecraft/world/entity/HumanoidArm;)V"))
	private void projecthero$saiyanKitArms(AbstractClientPlayer player, float partialTick, float pitch, InteractionHand hand, float swingProgress,
			ItemStack stack, float equipProgress, PoseStack pose, MultiBufferSource buffers, int light, CallbackInfo ci) {
		if (hand != InteractionHand.MAIN_HAND || player != Minecraft.getInstance().player) {
			return;
		}
		QuirkFirstPersonPose.Sample s = SaiyanKitPose.firstPerson(player, partialTick);
		if (s == null || s.weight() <= 0.01f) {
			return;
		}
		HumanoidArm main = player.getMainArm();
		if (s.twoHanded() && player.getOffhandItem().isEmpty()) {
			HumanoidArm off = main.getOpposite();
			pose.pushPose();
			QuirkFirstPersonPose.apply(pose, s, false, off == HumanoidArm.RIGHT ? 1f : -1f);
			com.projecthero.mod.client.render.JointedLimbs.beginFirstPerson(off == HumanoidArm.RIGHT ? com.projecthero.mod.client.render.JointedLimbs.RIGHT_ARM : com.projecthero.mod.client.render.JointedLimbs.LEFT_ARM,
					SaiyanKitPose.kameFpElbow(player, partialTick, false));
			try {
				renderPlayerArm(pose, buffers, light, 0.0f, 0.0f, off);
			} finally {
				com.projecthero.mod.client.render.JointedLimbs.endFirstPerson();
			}
			pose.popPose();
		}
		QuirkFirstPersonPose.apply(pose, s, true, main == HumanoidArm.RIGHT ? 1f : -1f);
		// v0.18.3: the Kamehameha folds the forearm at the elbow (undone right after vanilla draws the arm)
		com.projecthero.mod.client.render.JointedLimbs.beginFirstPerson(main == HumanoidArm.RIGHT ? com.projecthero.mod.client.render.JointedLimbs.RIGHT_ARM : com.projecthero.mod.client.render.JointedLimbs.LEFT_ARM,
				SaiyanKitPose.kameFpElbow(player, partialTick, true));
	}

	@Inject(method = "renderArmWithItem", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/ItemInHandRenderer;renderPlayerArm(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;IFFLnet/minecraft/world/entity/HumanoidArm;)V",
			shift = At.Shift.AFTER))
	private void projecthero$saiyanKitArmsDone(AbstractClientPlayer player, float partialTick, float pitch, InteractionHand hand, float swingProgress,
			ItemStack stack, float equipProgress, PoseStack pose, MultiBufferSource buffers, int light, CallbackInfo ci) {
		com.projecthero.mod.client.render.JointedLimbs.endFirstPerson();
	}

	/**
	 * v0.18.8: no player render is running while the hands are drawn, so any bend still set is stale (a player render cancelled by another
	 * mixin): dropped, so no first-person arm is drawn split and bent ({@link com.projecthero.mod.client.render.JointedLimbs#resetForHands}).
	 */
	@Inject(method = "renderHandsWithItems", at = @At("HEAD"))
	private void projecthero$straightHands(float partialTick, PoseStack pose, MultiBufferSource.BufferSource buffers, LocalPlayer player, int light,
			CallbackInfo ci) {
		com.projecthero.mod.client.render.JointedLimbs.resetForHands();
	}

	/**
	 * v0.18.3: the Kamehameha's ball between the posed first-person hands and the beam leaving the palms, drawn in the hands' pass
	 * ({@link com.projecthero.mod.client.saiyan.kit.SaiyanKitHandFx}) just before vanilla draws the hands' batch.
	 */
	@Inject(method = "renderHandsWithItems", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/MultiBufferSource$BufferSource;endBatch()V"))
	private void projecthero$saiyanKameHands(float partialTick, PoseStack pose, MultiBufferSource.BufferSource buffers, LocalPlayer player, int light,
			CallbackInfo ci) {
		com.projecthero.mod.client.saiyan.kit.SaiyanKitHandFx.render(pose, buffers, player, partialTick);
	}
}
