package com.projecthero.mod.client.mixin;

import com.projecthero.mod.client.ironman.nano.NanoView;

import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** v0.18.11 Mk XII nanotech: while the suit grows on or runs off, {@link NanoView} draws the skin that still shows; vanilla's body stays away. */
@Mixin(LivingEntityRenderer.class)
public abstract class NanoSuitBodyMixin {
	@Inject(method = "getRenderType", at = @At("HEAD"), cancellable = true)
	private void projecthero$nanoDrawsTheBody(LivingEntity entity, boolean bodyVisible, boolean translucent, boolean glowing, CallbackInfoReturnable<RenderType> cir) {
		if (entity instanceof Player p && NanoView.drawsBody(p)) {
			cir.setReturnValue(null);
		}
	}
}
