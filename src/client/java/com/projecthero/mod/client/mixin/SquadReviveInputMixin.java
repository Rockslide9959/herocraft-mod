package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.projecthero.mod.client.squad.SquadKnockdownClient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;

/**
 * v0.18.2: right-click on a knocked squadmate is always the revive hold ({@link SquadKnockdownClient#onUse}). Low priority number
 * = applied first, so it runs before the other right-click hooks at the head of this method (the Omnitrix slap, ...).
 */
@Mixin(value = Minecraft.class, priority = 500)
public abstract class SquadReviveInputMixin {
	@Shadow
	private int rightClickDelay;

	@Shadow
	public MultiPlayerGameMode gameMode;

	@Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
	private void projecthero$holdRevive(CallbackInfo ci) {
		if (gameMode != null && !gameMode.isDestroying() && SquadKnockdownClient.onUse((Minecraft) (Object) this)) {
			rightClickDelay = 4; // vanilla's own pace while the button is held
			ci.cancel();
		}
	}
}
