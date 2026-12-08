package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.projecthero.mod.client.wolverine.chamber.ChamberClient;

import net.minecraft.client.Camera;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;

/** v0.18.2: in the Adamantium Chamber the camera sinks, so the whole body stands above the minigame's strip and the metal is seen running over it. */
@Mixin(Camera.class)
public abstract class AdamantiumChamberCameraMixin {
	@Shadow
	protected abstract void setPosition(double x, double y, double z);

	@Shadow
	public abstract Vec3 getPosition();

	@Inject(method = "setup", at = @At("TAIL"))
	private void projecthero$chamberView(BlockGetter level, Entity entity, boolean detached, boolean mirrored, float partial, CallbackInfo ci) {
		float drop = detached ? ChamberClient.cameraDrop(partial) : 0.0f;
		if (drop > 0.0f) {
			Vec3 at = getPosition().add(0.0, -drop, 0.0);
			BlockPos block = BlockPos.containing(at.add(0.0, -0.1, 0.0));
			if (level.getBlockState(block).getCollisionShape(level, block).isEmpty()) { // never into the floor
				setPosition(at.x, at.y, at.z);
			}
		}
	}
}
