package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import com.projecthero.mod.client.eyebeam.EyeBeamFx;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

/** v0.18.11: firing any held eye beam lowers the resting first-person hand (or the item in it) out of its way, as Heat Vision does. */
@Mixin(ItemInHandRenderer.class)
public abstract class ItemInHandRendererEyeBeamMixin {
	@ModifyVariable(method = "renderArmWithItem", at = @At("HEAD"), argsOnly = true, ordinal = 3)
	private float projecthero$eyeBeamDip(float equipProgress, AbstractClientPlayer player, float partialTick, float pitch, InteractionHand hand, float swingProgress,
			ItemStack stack) {
		return Math.max(equipProgress, EyeBeamFx.hands(partialTick));
	}
}
