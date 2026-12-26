package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.resources.PlayerSkin;

/** TEMP-HARNESS (not shipped): Steve, Alex, or either with an outer layer all over. */
@Mixin(AbstractClientPlayer.class)
public abstract class ShangArmourSkinMixin {
	@Inject(method = "getSkin", at = @At("RETURN"), cancellable = true)
	private void projecthero$shaSkin(CallbackInfoReturnable<PlayerSkin> cir) {
		cir.setReturnValue(com.projecthero.mod.client.ShangArmourHarness.skin(cir.getReturnValue(), ((AbstractClientPlayer) (Object) this).getGameProfile().getName()));
	}
}
