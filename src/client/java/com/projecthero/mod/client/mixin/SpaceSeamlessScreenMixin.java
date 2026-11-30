package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.projecthero.mod.client.space.SpaceClient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.gui.screens.Screen;

/**
 * v0.17.7 space travel (SPACE_DESIGN section 1): the Earth -> space -> planet hand-offs skip the "Loading terrain" screen. The
 * server sends {@code SpaceSeamlessPayload} just before the dimension change; while that flag is fresh, both of the client's
 * {@link ReceivingLevelScreen}s for the change (the one {@code Minecraft.setLevel} shows for a frame and the one that waits for
 * the first chunk) are simply never opened. The new world draws at once: space is mostly void and its sky matches the overworld's
 * at Y 10,000, and the player holds still for the few ticks until their chunk arrives (vanilla's own rule for an unloaded chunk).
 */
@Mixin(Minecraft.class)
public abstract class SpaceSeamlessScreenMixin {
	@Inject(method = "setScreen", at = @At("HEAD"), cancellable = true)
	private void projecthero$seamless(Screen screen, CallbackInfo ci) {
		if (screen instanceof ReceivingLevelScreen && SpaceClient.seamlessPending()) {
			ci.cancel();
		}
	}
}
