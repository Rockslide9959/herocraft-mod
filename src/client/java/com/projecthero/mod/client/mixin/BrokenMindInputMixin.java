package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.projecthero.mod.client.incursion.IncursionClient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.KeyboardInput;

/** v0.18.11: Heliodor's Broken Mind: for three seconds left is right and forward is back. */
@Mixin(KeyboardInput.class)
public abstract class BrokenMindInputMixin extends Input {
	@Inject(method = "tick", at = @At("TAIL"))
	private void projecthero$brokenMind(boolean slow, float factor, CallbackInfo ci) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null && mc.player.input == this && IncursionClient.mindBroken()) {
			this.forwardImpulse = -this.forwardImpulse;
			this.leftImpulse = -this.leftImpulse;
			boolean was = this.up;
			this.up = this.down;
			this.down = was;
			was = this.left;
			this.left = this.right;
			this.right = was;
		}
	}
}
