package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.projecthero.mod.client.ironman.hulkbuster1.WorkshopView;

import net.minecraft.client.Camera;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;

/** v0.18.11 Hulkbuster I: the view rides with the pilot through the suit-up and the take-off, and draws back for the big suit. */
@Mixin(Camera.class)
public abstract class HulkbusterWorkshopCameraMixin {
	@Shadow
	private Entity entity;
	@Shadow
	private float eyeHeight;
	@Shadow
	private float eyeHeightOld;
	@Shadow
	private float partialTickTime;

	@Shadow
	protected abstract void setPosition(Vec3 pos);

	@Shadow
	public abstract Vec3 getPosition();

	@ModifyArg(method = "setup", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;getMaxZoom(F)F"))
	private float projecthero$workshopDistance(float distance) {
		float wide = entity instanceof Player p ? WorkshopView.wide(p, partialTickTime) : -1f;
		return wide < 0f ? distance : WorkshopView.wideDistance(wide);
	}

	@Inject(method = "setup", at = @At("TAIL"))
	private void projecthero$workshopEyes(BlockGetter level, Entity entity, boolean detached, boolean reverse, float partial, CallbackInfo ci) {
		if (!(entity instanceof Player p)) {
			return;
		}
		if (!detached) {
			Vec3 eyes = WorkshopView.eyes(p, partial);
			if (eyes != null) {
				setPosition(eyes);
			}
			return;
		}
		float wide = WorkshopView.wide(p, partial);
		if (wide >= 0f) {
			Vec3 up = getPosition().add(0, WorkshopView.wideEyes(wide) - Mth.lerp(partial, eyeHeightOld, eyeHeight), 0);
			if (level.getBlockState(BlockPos.containing(up)).isAir()) {
				setPosition(up);
			}
		}
	}
}
