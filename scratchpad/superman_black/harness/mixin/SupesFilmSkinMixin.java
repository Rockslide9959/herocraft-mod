package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.projecthero.mod.client.SupesFilmHarness;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.resources.PlayerSkin;

/** TEMP-HARNESS (not shipped): picks a wide or a slim default skin for the player himself. */
@Mixin(AbstractClientPlayer.class)
public abstract class SupesFilmSkinMixin {
	@Inject(method = "getSkin", at = @At("HEAD"), cancellable = true)
	private void projecthero$skin(CallbackInfoReturnable<PlayerSkin> cir) {
		if (SupesFilmHarness.skin != null && (Object) this == Minecraft.getInstance().player) {
			cir.setReturnValue(SupesFilmHarness.skin);
		}
	}
}
