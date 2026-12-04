package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.projecthero.mod.ironman.ability.era1.EraOneAttache;
import com.projecthero.mod.network.AttacheFoldPayload;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

/**
 * v0.17.7 (user): middle-click a piece of an attache-case suit (Mk III / Mk V / Mk VI) in any inventory screen while all four pieces are in
 * your inventory and it folds into its Stark attache case. In creative, plain middle-click stays the vanilla "copy the stack" -- the fold
 * is Shift + middle-click there.
 */
@Mixin(AbstractContainerScreen.class)
public abstract class AttacheMiddleClickMixin {
	@Shadow
	protected Slot hoveredSlot;

	@Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
	private void projecthero$attacheFold(double mouseX, double mouseY, int button, CallbackInfoReturnable<Boolean> cir) {
		if (button != 2 || hoveredSlot == null || !(hoveredSlot.container instanceof Inventory)) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.player.getAbilities().instabuild && !Screen.hasShiftDown()) {
			return;
		}
		int index = hoveredSlot.getContainerSlot();
		if (!EraOneAttache.canFoldFromInventory(mc.player, index)) {
			return;
		}
		ClientPlayNetworking.send(new AttacheFoldPayload(index));
		cir.setReturnValue(true);
	}
}
