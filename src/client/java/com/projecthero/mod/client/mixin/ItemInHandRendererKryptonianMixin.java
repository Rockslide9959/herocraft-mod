package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.client.flight.FistsForwardFlight;
import com.projecthero.mod.client.kryptonian.KryptonianHands;
import com.projecthero.mod.client.kryptonian.KryptonianPose;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;

/**
 * v0.18.11, first person: the Kryptonian sprint-flies with both fists out in front, exactly like Shazam
 * ({@link FistsForwardFlight#firstPerson}; {@code ItemInHandRendererShazamMixin} is the pattern): a held item dips away over the first
 * half of the blend, then the bare fists rise in its place. A move wins over the fists while it plays. Firing Heat Vision lowers the
 * resting hand (or the item in it) out of the way of the beams; the flight fists stay up.
 */
@Mixin(ItemInHandRenderer.class)
public abstract class ItemInHandRendererKryptonianMixin {
	@Shadow
	protected abstract void renderPlayerArm(PoseStack pose, MultiBufferSource buffers, int light, float equipProgress, float swingProgress,
			HumanoidArm arm);

	private static float projecthero$fists(AbstractClientPlayer player, float partialTick) {
		float fly = KryptonianPose.sprintFlight(player, partialTick);
		return fly <= 0.001f ? 0f : fly * (1f - KryptonianPose.moveWeight(player, partialTick));
	}

	@ModifyVariable(method = "renderArmWithItem", at = @At("HEAD"), argsOnly = true, ordinal = 3)
	private float projecthero$kryptonianDip(float equipProgress, AbstractClientPlayer player, float partialTick, float pitch,
			InteractionHand hand, float swingProgress, ItemStack stack) {
		float dip = Math.max(KryptonianPose.heatHands(player, partialTick), stack.isEmpty() ? 0f : KryptonianHands.itemDip(player, partialTick));
		if (!stack.isEmpty()) {
			dip = Math.max(dip, Mth.clamp(projecthero$fists(player, partialTick) * 2f, 0f, 1f));
		}
		return Math.max(equipProgress, dip);
	}

	@Inject(method = "renderArmWithItem", at = @At("HEAD"), cancellable = true)
	private void projecthero$kryptonianHands(AbstractClientPlayer player, float partialTick, float pitch, InteractionHand hand,
			float swingProgress, ItemStack stack, float equipProgress, PoseStack pose, MultiBufferSource buffers, int light, CallbackInfo ci) {
		if (player.isInvisible() || player.isScoping()) {
			return;
		}
		if (KryptonianHands.draws(player, hand, partialTick)) { // v0.18.11: the new moves' own hands
			boolean main = hand == InteractionHand.MAIN_HAND;
			HumanoidArm arm = main ? player.getMainArm() : player.getMainArm().getOpposite();
			pose.pushPose();
			float swing = KryptonianHands.place(player, arm, main, partialTick, !main || !player.getMainHandItem().isEmpty(), pose);
			renderPlayerArm(pose, buffers, light, 0f, swing, arm);
			pose.popPose();
			ci.cancel();
			return;
		}
		float fly = projecthero$fists(player, partialTick);
		boolean mainEmpty = player.getMainHandItem().isEmpty();
		// with an item out, the fists only rise once the item has dipped away (the second half of the blend)
		boolean anyItem = !mainEmpty || !player.getOffhandItem().isEmpty();
		float hands = anyItem ? Mth.clamp(fly * 2f - 1f, 0f, 1f) : fly;
		if (hands <= 0.001f) {
			return;
		}
		boolean main = hand == InteractionHand.MAIN_HAND;
		HumanoidArm arm = main ? player.getMainArm() : player.getMainArm().getOpposite();
		// the bare main arm was already on screen: it moves over from there; any other hand rises from below the view
		boolean bareMain = main && mainEmpty;
		pose.pushPose();
		FistsForwardFlight.firstPerson(player, arm, partialTick, hands, !bareMain, pose);
		float keep = 1f - hands;
		renderPlayerArm(pose, buffers, light, bareMain ? equipProgress * keep : 0f, bareMain ? swingProgress * keep : 0f, arm);
		pose.popPose();
		ci.cancel();
	}
}
