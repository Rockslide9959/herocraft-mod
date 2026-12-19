package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.projecthero.mod.armor.TransformArmourLock;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * v0.18.2: no armour into an armour slot by hand while a transformation is active ({@link TransformArmourLock}) -- covers dragging in the
 * inventory screen, shift-click (InventoryMenu.quickMoveStack goes through mayPlace) and number-key swaps. Taking armour OFF stays allowed.
 */
@Mixin(targets = "net.minecraft.world.inventory.ArmorSlot")
public abstract class TransformArmourSlotMixin {
	@Shadow
	@Final
	private LivingEntity owner;

	@Inject(method = "mayPlace", at = @At("HEAD"), cancellable = true)
	private void projecthero$noArmourWhileTransformed(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
		if (owner instanceof Player p && TransformArmourLock.refuses(p, stack)) {
			if (p instanceof ServerPlayer sp) {
				TransformArmourLock.refused(sp, stack);
			}
			cir.setReturnValue(false);
		}
	}
}
