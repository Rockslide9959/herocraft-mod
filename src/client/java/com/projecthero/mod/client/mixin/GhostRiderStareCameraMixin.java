package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.projecthero.mod.client.ghostrider.GhostRiderCamera;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;

/** v0.18.11: the Penance Stare closes in on its victim's eyes ({@link GhostRiderCamera}); the Rider's own view only. */
@Mixin(Camera.class)
public abstract class GhostRiderStareCameraMixin {
	@Shadow
	private boolean detached;

	@Shadow
	protected abstract void setPosition(Vec3 pos);

	@Shadow
	protected abstract void setRotation(float yRot, float xRot);

	@Inject(method = "setup", at = @At("TAIL"))
	private void projecthero$penanceStare(BlockGetter level, Entity entity, boolean isDetached, boolean reverse, float partialTick, CallbackInfo ci) {
		if (!(entity instanceof Player player) || entity != Minecraft.getInstance().player) {
			return;
		}
		double[] cam = GhostRiderCamera.view(player, partialTick);
		if (cam != null) {
			this.detached = true; // so his own body is drawn
			setRotation((float) cam[3], (float) cam[4]);
			setPosition(new Vec3(cam[0], cam[1], cam[2]));
		}
	}
}
