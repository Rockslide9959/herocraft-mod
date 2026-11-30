package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.client.ironman.IronManMk3FirstPerson;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;

/**
 * v0.17.7 (user), first person: the Mk III Classic's moves play on both empty hands ({@link IronManMk3FirstPerson}), with
 * vanilla's own punch swing and equip dip held off while a move owns them. Only when the main hand is empty (holding an item,
 * vanilla's hands are left alone) -- the Mk I mixin's pattern ({@code ItemInHandRendererIronManMk1Mixin}).
 */
@Mixin(ItemInHandRenderer.class)
public abstract class ItemInHandRendererIronManMk3Mixin {
	@Shadow
	protected abstract void renderPlayerArm(PoseStack pose, MultiBufferSource buffers, int light, float equipProgress, float swingProgress,
			HumanoidArm arm);

	@Inject(method = "renderArmWithItem", at = @At("HEAD"), cancellable = true)
	private void projecthero$ironManMk3Hands(AbstractClientPlayer player, float partialTick, float pitch, InteractionHand hand,
			float swingProgress, ItemStack stack, float equipProgress, PoseStack pose, MultiBufferSource buffers, int light, CallbackInfo ci) {
		if (!stack.isEmpty() || player.isInvisible() || !player.getMainHandItem().isEmpty()) {
			return;
		}
		float w = IronManMk3FirstPerson.weight(player);
		// v0.17.7 (user) Mk III flight: the hands stay low at the lower corners (user: arms down at the sides), posed by the flight (hover trims, swept back flat out, palms tilting
		// braking, driven down at take-off); a move still wins over it while it plays
		float fly = com.projecthero.mod.client.ironman.IronManMk3Flight.firstPersonWeight(player, partialTick);
		if (w <= 0.001f && fly <= 0.001f) {
			return;
		}
		// v0.17.7 (all suits fly with the Mk III look): another suit's own first-person move (Mk I / II / IV / V) or the Centurion
		// blade wins over the flight hands -- leave the hand to its mixin
		if (w <= 0.001f && (com.projecthero.mod.client.ironman.IronManMk1FirstPerson.weight(player) > 0.001f
				|| com.projecthero.mod.client.ironman.IronManMk2FirstPerson.weight(player) > 0.001f
				|| com.projecthero.mod.client.ironman.IronManMk4FirstPerson.weight(player) > 0.001f
				|| com.projecthero.mod.client.ironman.IronManMk5FirstPerson.weight(player) > 0.001f
				|| com.projecthero.mod.ironman.IronManBladeLook.visible(com.projecthero.mod.client.ironman.IronManBladeClient.extension(player, partialTick)))) {
			return;
		}
		boolean main = hand == InteractionHand.MAIN_HAND;
		HumanoidArm arm = main ? player.getMainArm() : player.getMainArm().getOpposite();
		pose.pushPose();
		if (!main && w <= 0.001f) {
			pose.translate(0f, -(1f - fly) * 0.7f, 0f); // the off hand (not on screen on foot) rises into view as the flight blends in
		}
		com.projecthero.mod.client.ironman.IronManMk3Flight.firstPerson(player, arm, partialTick, fly * (1f - Math.min(1f, w)), pose);
		IronManMk3FirstPerson.apply(player, arm, partialTick, pose);
		float keep = 1f - Math.min(1f, Math.max(w, fly));
		renderPlayerArm(pose, buffers, light, main ? equipProgress * keep : 0f, main ? swingProgress * keep : 0f, arm);
		pose.popPose();
		ci.cancel();
	}
}
