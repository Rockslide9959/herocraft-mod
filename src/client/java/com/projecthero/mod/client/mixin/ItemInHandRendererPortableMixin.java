package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

/**
 * v0.16.7 (user) Iron Man Era II fold polish, FIRST person (the third-person half is {@code ItemInHandLayerSuitcaseMixin}):
 * <ul>
 *   <li>while a hand-carried portable form (the attache case) runs, its prop IS the case, so the vanilla held case is not
 *       also drawn in the main hand.</li>
 * </ul>
 * Swapping the stack for EMPTY (rather than cancelling) keeps vanilla's bare main-hand arm.
 */
@Mixin(ItemInHandRenderer.class)
public abstract class ItemInHandRendererPortableMixin {
	@ModifyVariable(method = "renderArmWithItem", at = @At("HEAD"), argsOnly = true)
	private ItemStack projecthero$portableHidesHeldCase(ItemStack stack, AbstractClientPlayer player, float partialTicks,
			float pitch, InteractionHand hand) {
		if (hand == InteractionHand.MAIN_HAND && !stack.isEmpty()
				&& com.projecthero.mod.client.ironman.IronManPortableClient.firstPersonHidesHeld(player, partialTicks)) {
			return ItemStack.EMPTY;
		}
		return stack;
	}
}
