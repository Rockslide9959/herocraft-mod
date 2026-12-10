package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.projecthero.mod.client.stand.TuskFinaleClient;

import net.minecraft.client.player.Input;
import net.minecraft.client.player.KeyboardInput;

/** v0.18.3 Tusk Act 4 Infinite Rotation: the caster and the victim can't walk, jump or sneak until it ends. */
@Mixin(KeyboardInput.class)
public abstract class TuskFinaleInputMixin {
	@Inject(method = "tick", at = @At("TAIL"))
	private void projecthero$tuskFinaleHeld(CallbackInfo ci) {
		if (!TuskFinaleClient.localLocked()) {
			return;
		}
		Input self = (Input) (Object) this;
		self.up = self.down = self.left = self.right = self.jumping = self.shiftKeyDown = false;
		self.forwardImpulse = self.leftImpulse = 0;
	}
}
