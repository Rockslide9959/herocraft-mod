package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.projecthero.mod.client.saiyan.scene.SceneShell;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;

/** v0.18.5 Saiyan Blue awakening: while the crystal shell is on, the player is drawn fullbright -- the shell glows its one flat blue in any light. */
@Mixin(EntityRenderer.class)
public abstract class SaiyanShellLightMixin {
	@Inject(method = "getBlockLightLevel", at = @At("HEAD"), cancellable = true)
	private void projecthero$shellGlow(Entity entity, BlockPos pos, CallbackInfoReturnable<Integer> cir) {
		if (entity instanceof AbstractClientPlayer p && SceneShell.glowing(p)) {
			cir.setReturnValue(15);
		}
	}
}
