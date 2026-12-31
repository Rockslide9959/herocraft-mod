package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.projecthero.mod.hulk.antigamma.AntiGammaItems;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

/** v0.18.11: the Anti-Gamma Blaster and Launcher are held up in both hands, aimed where the player looks. */
@Mixin(PlayerRenderer.class)
public abstract class AntiGammaArmPoseMixin {
	@Inject(method = "getArmPose", at = @At("HEAD"), cancellable = true)
	private static void projecthero$antiGamma(AbstractClientPlayer player, InteractionHand hand,
			CallbackInfoReturnable<HumanoidModel.ArmPose> cir) {
		ItemStack stack = player.getItemInHand(hand);
		if (stack.is(AntiGammaItems.BLASTER) || stack.is(AntiGammaItems.LAUNCHER)) {
			cir.setReturnValue(HumanoidModel.ArmPose.CROSSBOW_HOLD);
		}
	}
}
