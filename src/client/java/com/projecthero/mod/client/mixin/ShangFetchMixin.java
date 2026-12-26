package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.projecthero.mod.client.shangchi.ShangMoveClient;

import net.minecraft.client.Minecraft;

/** v0.18.11 Shang-Chi: a right-click that did nothing else (vanilla returns early when it did) sends a ring for what lies under the crosshair. */
@Mixin(Minecraft.class)
public abstract class ShangFetchMixin {
	@Inject(method = "startUseItem", at = @At("TAIL"))
	private void projecthero$shangFetch(CallbackInfo ci) {
		ShangMoveClient.rightClick();
	}
}
