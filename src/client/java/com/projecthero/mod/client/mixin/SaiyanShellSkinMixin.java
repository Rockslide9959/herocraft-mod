package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.projecthero.mod.client.saiyan.scene.SceneShell;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.resources.ResourceLocation;

/** v0.18.5 Saiyan Blue awakening: the body is drawn in its skin painted with the crystal shell ({@link SceneShell#skin}). */
@Mixin(PlayerRenderer.class)
public abstract class SaiyanShellSkinMixin {
	@Inject(method = "getTextureLocation(Lnet/minecraft/client/player/AbstractClientPlayer;)Lnet/minecraft/resources/ResourceLocation;",
			at = @At("RETURN"), cancellable = true)
	private void projecthero$shellSkin(AbstractClientPlayer player, CallbackInfoReturnable<ResourceLocation> cir) {
		ResourceLocation shell = SceneShell.skin(player);
		if (shell != null) {
			cir.setReturnValue(shell);
		}
	}
}
