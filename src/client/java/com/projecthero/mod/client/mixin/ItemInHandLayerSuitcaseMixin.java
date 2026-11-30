package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * Skips the ordinary held-item draw while something else owns the hand: a portable form's prop (the attache case), a suit
 * being put on by hand. (v0.17.7: the Mark V suitcase layer and the carried backpacks are gone.)
 */
@Mixin(ItemInHandLayer.class)
public abstract class ItemInHandLayerSuitcaseMixin {
	@Inject(method = "renderArmWithItem", at = @At("HEAD"), cancellable = true)
	private void projecthero$suitcaseOwnsRightHand(LivingEntity entity, ItemStack stack, ItemDisplayContext context,
			HumanoidArm arm, PoseStack poseStack, MultiBufferSource buffer, int packedLight, CallbackInfo ci) {
		// v0.16.7 (user) Era II: a portable form carried in the hand (the Mk VI briefcase) draws its own case while it
		// deploys / folds (IronManPortableClient), never the item in the hand
		if (arm == HumanoidArm.RIGHT && entity instanceof Player player
				&& com.projecthero.mod.client.ironman.IronManPortableClient.ownsRightHand(player)) {
			ci.cancel();
		}
		// v0.15.11: while a suit is put on by hand the hands hold the hammer / wrench / the piece being fitted
		// (IronManManualSuitUpLayer), never whatever was in them
		if (entity instanceof Player player && com.projecthero.mod.client.ironman.IronManManualSuitUpLayer.active(player)) {
			ci.cancel();
		}
	}
}
