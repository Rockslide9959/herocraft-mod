package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.projecthero.mod.client.ironman.IronManSentryClient;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * v0.18.11: while the armour of a player in a squad mate's Iron Man suit is being drawn (and only then), their armour slots read as that
 * suit's pieces -- the layer, GeckoLib and the suit's own renderer each look them up for themselves. Nothing they wear changes.
 */
@Mixin(Player.class)
public abstract class LentSuitSlotMixin {
	@Inject(method = "getItemBySlot", at = @At("HEAD"), cancellable = true)
	private void projecthero$lentPiece(EquipmentSlot slot, CallbackInfoReturnable<ItemStack> cir) {
		if (IronManSentryClient.drawingLent == (Object) this && slot.isArmor()) {
			ItemStack piece = IronManSentryClient.drawnPiece((Player) (Object) this, slot, null);
			if (piece != null) {
				cir.setReturnValue(piece);
			}
		}
	}
}
