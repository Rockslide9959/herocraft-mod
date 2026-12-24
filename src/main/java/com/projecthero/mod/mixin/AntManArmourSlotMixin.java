package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.projecthero.mod.antman.AntManLock;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;

/**
 * v0.18.11: a worn Ant-Man piece can't be taken out of its armour slot while he is tiny ({@link AntManLock}). Every way a slot is
 * emptied by hand goes through {@code mayPickup}: clicking, shift-click, number-key swaps and the drop key.
 */
@Mixin(targets = "net.minecraft.world.inventory.ArmorSlot")
public abstract class AntManArmourSlotMixin {
	@Shadow
	@Final
	private LivingEntity owner;

	@Inject(method = "mayPickup", at = @At("HEAD"), cancellable = true)
	private void projecthero$antManSuitStaysOnWhileTiny(Player player, CallbackInfoReturnable<Boolean> cir) {
		if (owner instanceof Player p && AntManLock.locks(p, ((Slot) (Object) this).getItem())) {
			AntManLock.refused(p);
			cir.setReturnValue(false);
		}
	}
}
