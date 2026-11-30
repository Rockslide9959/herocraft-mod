package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.MouseHandler;

/**
 * v0.17.7 (user) Mk V Stealth -- the Shift+hold C suitcase / cloak picker ({@code IronManMk5CPicker}) is used without freeing the
 * mouse: while it is open the camera holds still and the mouse's movement steers its cursor, and a mouse click picks the lit
 * option (instead of attacking / using). Inert whenever the picker is closed.
 */
@Mixin(MouseHandler.class)
public abstract class IronManMk5PickerMouseMixin {
	@Shadow
	private double accumulatedDX;
	@Shadow
	private double accumulatedDY;

	@Inject(method = "turnPlayer", at = @At("HEAD"), cancellable = true)
	private void projecthero$steerMk5Picker(double movementTime, CallbackInfo ci) {
		if (com.projecthero.mod.client.ironman.IronManMk5CPicker.isOpen()) {
			com.projecthero.mod.client.ironman.IronManMk5CPicker.onMouseMoved(accumulatedDX, accumulatedDY);
			accumulatedDX = 0.0;
			accumulatedDY = 0.0;
			ci.cancel();
		}
	}

	@Inject(method = "onPress", at = @At("HEAD"), cancellable = true)
	private void projecthero$clickMk5Picker(long window, int button, int action, int mods, CallbackInfo ci) {
		if (com.projecthero.mod.client.ironman.IronManMk5CPicker.isOpen()
				&& net.minecraft.client.Minecraft.getInstance().screen == null) {
			if (action == 1) { // GLFW_PRESS
				com.projecthero.mod.client.ironman.IronManMk5CPicker.confirm();
			}
			ci.cancel();
		}
	}
}
