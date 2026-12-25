package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.projecthero.mod.client.ironman.hulkbuster2.HulkbusterBuildView;

import net.minecraft.client.Camera;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Hulkbuster V2: first person rides with the pilot's head up into the suit and out of its eyes; third person draws back as the
 * suit is built, to where the shut suit's camera is anyway.
 */
@Mixin(Camera.class)
public abstract class Hulkbuster2CameraMixin {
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
	protected abstract void setRotation(float yaw, float pitch);

	@Shadow
	public abstract Vec3 getPosition();

	@ModifyArg(method = "setup", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;getMaxZoom(F)F"))
	private float projecthero$hulkbuster2Distance(float distance) {
		float wide = entity instanceof Player p ? HulkbusterBuildView.wide(p, partialTickTime) : -1f;
		return wide < 0f ? distance : Mth.lerp(wide, 4f, 8f);
	}

	@Inject(method = "setup", at = @At("TAIL"))
	private void projecthero$hulkbuster2Eyes(BlockGetter level, Entity entity, boolean detached, boolean reverse, float partial, CallbackInfo ci) {
		if (!(entity instanceof Player p)) {
			return;
		}
		if (!detached) {
			Vec3 eyes = HulkbusterBuildView.eyes(p, partial);
			if (eyes != null) {
				setPosition(p.getPosition(partial).add(eyes));
				float[] glance = HulkbusterBuildView.glance(p, p.getViewYRot(partial), p.getViewXRot(partial), partial);
				if (glance != null) {
					setRotation(glance[0], glance[1]);
				}
			}
			return;
		}
		float wide = HulkbusterBuildView.wide(p, partial);
		if (wide > 0f) {
			Vec3 up = getPosition().add(0, HulkbusterBuildView.wideEyes(wide) - Mth.lerp(partial, eyeHeightOld, eyeHeight), 0);
			if (level.getBlockState(BlockPos.containing(up)).isAir()) {
				setPosition(up);
			}
		}
	}
}
