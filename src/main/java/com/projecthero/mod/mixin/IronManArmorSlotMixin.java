package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.projecthero.mod.ironman.IronManHandEquip;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * v0.14.30 / v0.14.31 blocked putting Iron Man armour on or taking it off by hand. v0.17.7 (user: "make it so that youre able
 * to put on the armours as if they were regular armour please"): Iron Man armour goes in and out of the armour slots like
 * vanilla armour again (drag, shift-click, hot-key swap -- vanilla's own slot-type check still applies). The one rule left:
 * while a managed suit-up / suit-down / fold is running for the slot's owner ({@link IronManHandEquip#locked}) the armour
 * slots take and give nothing by hand, so a hand can never race a build into a dupe or a lost piece. Creative players
 * (instabuild) can still move things. Who may WEAR the armour is {@code IronManArmor.enforce}'s job, as before.
 */
@Mixin(targets = "net.minecraft.world.inventory.ArmorSlot")
public abstract class IronManArmorSlotMixin {
	@Shadow
	@Final
	private LivingEntity owner;

	@Inject(method = "mayPlace", at = @At("HEAD"), cancellable = true)
	private void projecthero$lockedDuringSuitUp(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
		if (owner instanceof Player p && IronManHandEquip.locked(p) && !p.getAbilities().instabuild) {
			cir.setReturnValue(false);
		}
	}

	@Inject(method = "mayPickup", at = @At("HEAD"), cancellable = true)
	private void projecthero$lockedRemovalDuringSuitUp(Player player, CallbackInfoReturnable<Boolean> cir) {
		if (IronManHandEquip.locked(player) && !player.getAbilities().instabuild) {
			cir.setReturnValue(false);
		}
	}
}
