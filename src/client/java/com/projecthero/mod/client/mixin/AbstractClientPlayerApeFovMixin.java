package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.projecthero.mod.saiyan.ape.SaiyanApe;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.player.Player;

/** v0.18.2: the ape's moves root him by his movement speed, which vanilla would turn into a zoom: hold the FOV still. */
@Mixin(AbstractClientPlayer.class)
public abstract class AbstractClientPlayerApeFovMixin {
	@Inject(method = "getFieldOfViewModifier", at = @At("HEAD"), cancellable = true)
	private void projecthero$noApeZoom(CallbackInfoReturnable<Float> cir) {
		Player player = (Player) (Object) this;
		if (SaiyanApe.state(player) != null) {
			cir.setReturnValue(player.isSprinting() ? 1.1f : 1.0f);
		}
	}
}
