package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.projecthero.mod.client.space.mars.trials.MarsTrialsClient;

import net.minecraft.client.player.Input;
import net.minecraft.client.player.KeyboardInput;

/** v0.18.2 Trials of Ares: knocked out means no walking; on the lift no jumping. */
@Mixin(KeyboardInput.class)
public abstract class TrialsInputMixin {
	@Inject(method = "tick", at = @At("TAIL"))
	private void projecthero$trialsHeld(CallbackInfo ci) {
		int lock = MarsTrialsClient.inputLock();
		if (lock == 0) {
			return;
		}
		Input self = (Input) (Object) this;
		self.jumping = false;
		if (lock == 2) {
			self.up = self.down = self.left = self.right = self.shiftKeyDown = false;
			self.forwardImpulse = self.leftImpulse = 0;
		}
	}
}
