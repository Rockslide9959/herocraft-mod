package com.projecthero.mod.client.mixin;

import com.projecthero.mod.client.ironman.nano.NanoView;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.resources.ResourceLocation;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** v0.18.11 Mk XII nanotech: the pixel skeleton and the under-armour are the player's own skin for a moment, so the game draws and lights them as ever. */
@Mixin(value = PlayerRenderer.class, priority = 1100)
public abstract class NanoSkinMixin {
	@Inject(method = "getTextureLocation(Lnet/minecraft/client/player/AbstractClientPlayer;)Lnet/minecraft/resources/ResourceLocation;", at = @At("RETURN"), cancellable = true)
	private void projecthero$nanoSkin(AbstractClientPlayer player, CallbackInfoReturnable<ResourceLocation> cir) {
		ResourceLocation own = cir.getReturnValue(), now = NanoView.skin(player, own);
		if (now != own) {
			cir.setReturnValue(now);
		}
	}
}
