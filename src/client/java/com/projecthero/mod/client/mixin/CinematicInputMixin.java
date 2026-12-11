package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.projecthero.mod.client.cinematic.CinematicClient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.KeyboardInput;

/** v0.18.5: no walking, jumping or sneaking by hand during a cutscene; the scene may crouch the player itself. */
@Mixin(KeyboardInput.class)
public abstract class CinematicInputMixin extends Input {
	@Inject(method = "tick", at = @At("TAIL"))
	private void projecthero$cinematicInput(boolean slow, float factor, CallbackInfo ci) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null && mc.player.input == this && CinematicClient.active()) {
			this.forwardImpulse = 0f;
			this.leftImpulse = 0f;
			this.up = this.down = this.left = this.right = false;
			this.jumping = false;
			this.shiftKeyDown = CinematicClient.crouching();
		}
	}
}
