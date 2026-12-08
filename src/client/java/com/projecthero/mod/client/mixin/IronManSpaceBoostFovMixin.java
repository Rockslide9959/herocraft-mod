package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.projecthero.mod.client.IronManFlightFxClient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;

/**
 * v0.16.7 (user): the Mk VIII Flight Boost's FOV kick -- the local player's view widens hard as the boost kicks in, then
 * settles a little wider while it runs ({@link IronManFlightFxClient#boostFovFactor}; vanilla eases the change).
 */
@Mixin(AbstractClientPlayer.class)
public abstract class IronManSpaceBoostFovMixin {
	@Inject(method = "getFieldOfViewModifier", at = @At("RETURN"), cancellable = true)
	private void projecthero$spaceBoostFov(CallbackInfoReturnable<Float> cir) {
		if ((Object) this == Minecraft.getInstance().player) {
			// v0.17.7: times the Mk III Jet Boost's kick (IronManMk3Flight#fovFactor)
			float k = IronManFlightFxClient.boostFovFactor() * com.projecthero.mod.client.ironman.IronManMk3Flight.fovFactor()
					* com.projecthero.mod.client.ironman.IronManMk4HydroClient.fovFactor() // v0.17.7 round 2: the Mk IV Hydro Boost
					* com.projecthero.mod.client.ironman.IronManMk6Client.fovFactor() // v0.17.7 (user): the Mk VI Flight Boost
					* com.projecthero.mod.client.ironman.IronManSprintBoostClient.fovFactor() // v0.17.7 (user): the per-suit sprint boost
					* com.projecthero.mod.client.cyborg.CyborgBoostClient.fovFactor() * com.projecthero.mod.client.saiyan.SaiyanClient.fovFactor(); // v0.17.7 (user): Cyborg's Flight Boost
			if (k != 1.0f) {
				cir.setReturnValue(cir.getReturnValueF() * k);
			}
		}
	}
}
