package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.projecthero.mod.stand.Tusk;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.KeyboardInput;

/** v0.18.2 Tusk: no walking off during an evolution scene or under the ground (he can still look round). */
@Mixin(KeyboardInput.class)
public abstract class TuskRootedMixin extends Input {
	@Inject(method = "tick", at = @At("TAIL"))
	private void projecthero$rooted(boolean slow, float factor, CallbackInfo ci) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null && mc.player.input == this && Tusk.rooted(mc.player)) {
			this.forwardImpulse = 0f;
			this.leftImpulse = 0f;
			this.up = this.down = this.left = this.right = false;
			this.jumping = false;
		}
	}
}
