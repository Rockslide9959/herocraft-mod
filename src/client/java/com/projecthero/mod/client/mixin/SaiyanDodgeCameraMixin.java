package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.projecthero.mod.client.saiyan.kit.SaiyanDodgePose;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.5: Ultra Instinct's dodges in first person ({@link SaiyanDodgePose#camera}): the eye glides with the body instead of
 * jumping with the step, and the view sways softly. Your own player in first person only (the HeroLandingCameraMixin pattern).
 */
@Mixin(Camera.class)
public abstract class SaiyanDodgeCameraMixin {
	@Shadow
	protected abstract void setPosition(Vec3 pos);

	@Shadow
	public abstract Vec3 getPosition();

	@Shadow
	protected abstract void setRotation(float yRot, float xRot);

	@Shadow
	public abstract float getYRot();

	@Shadow
	public abstract float getXRot();

	@Inject(method = "setup", at = @At("TAIL"))
	private void projecthero$saiyanDodgeSway(BlockGetter level, Entity entity, boolean detached, boolean thirdPersonReverse, float partialTick,
			CallbackInfo ci) {
		if (detached || !(entity instanceof Player p) || p != Minecraft.getInstance().player) {
			return;
		}
		float[] c = SaiyanDodgePose.camera(p, partialTick);
		if (c == null) {
			return;
		}
		float yaw = p.getViewYRot(partialTick);
		Vec3 right = Vec3.directionFromRotation(0f, yaw + 90f), ahead = Vec3.directionFromRotation(0f, yaw);
		setPosition(getPosition().add(right.scale(c[0])).add(0, c[1], 0).add(ahead.scale(c[2])));
		setRotation(getYRot() + c[3], Math.max(-90f, Math.min(90f, getXRot() + c[4])));
	}
}
