package com.projecthero.mod.client.mixin;

import com.projecthero.mod.ironman.SuitCloak;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.11: another player's cloaked Iron Man suit reads as no armour on this screen, so Jade's armour row and the scanners don't give it
 * away. Client only (what a hit does is worked out on the server), and your own armour bar stays right.
 */
@Mixin(LivingEntity.class)
public abstract class CloakedSuitArmourValueMixin {
	@Inject(method = "getArmorValue", at = @At("HEAD"), cancellable = true)
	private void projecthero$cloakedSuit(CallbackInfoReturnable<Integer> cir) {
		if ((Object) this instanceof Player p && p.level().isClientSide && p != Minecraft.getInstance().player && SuitCloak.hides(p)) {
			cir.setReturnValue(0);
		}
	}
}
