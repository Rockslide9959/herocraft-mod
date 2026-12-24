package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.projecthero.mod.armor.TransformArmourLock;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** v0.18.2: right-clicking armour on is refused while a transformation is active ({@link TransformArmourLock}). */
@Mixin(ArmorItem.class)
public abstract class TransformArmourUseMixin {
	@Inject(method = "use", at = @At("HEAD"), cancellable = true)
	private void projecthero$noArmourWhileTransformed(Level level, Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResultHolder<ItemStack>> cir) {
		ItemStack stack = player.getItemInHand(hand);
		// v0.18.11: no right-click swap off a worn Ant-Man piece while he is tiny
		if (com.projecthero.mod.antman.AntManLock.locksSwap(player, stack)) {
			com.projecthero.mod.antman.AntManLock.refused(player);
			cir.setReturnValue(InteractionResultHolder.fail(stack));
			return;
		}
		if (TransformArmourLock.refuses(player, stack)) {
			if (player instanceof ServerPlayer sp) {
				TransformArmourLock.refused(sp, stack);
			}
			cir.setReturnValue(InteractionResultHolder.fail(stack));
		}
	}
}
