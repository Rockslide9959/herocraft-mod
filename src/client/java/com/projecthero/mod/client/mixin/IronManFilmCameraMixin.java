package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.projecthero.mod.client.ironman.IronManFilmVisor;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: suiting up out of the Stark Attache in first person, the view goes down with the body when he bends to the case and
 * back up with the chest unit ({@link IronManFilmVisor#lean}). Presentation only: the player's own look is never touched.
 */
@Mixin(Camera.class)
public abstract class IronManFilmCameraMixin {
	@Shadow
	public abstract float getXRot();

	@Shadow
	public abstract float getYRot();

	@Shadow
	public abstract Vec3 getPosition();

	@Shadow
	protected abstract void setRotation(float yRot, float xRot);

	@Shadow
	protected abstract void setPosition(Vec3 pos);

	@Inject(method = "setup", at = @At("TAIL"))
	private void projecthero$filmLean(BlockGetter level, Entity entity, boolean detached, boolean reverse, float partialTick, CallbackInfo ci) {
		if (detached || !(entity instanceof LocalPlayer player) || player != Minecraft.getInstance().player) {
			return;
		}
		float[] l = IronManFilmVisor.lean(player, partialTick);
		if (l == null) {
			return;
		}
		double r = Math.toRadians(Mth.rotLerp(partialTick, player.yBodyRotO, player.yBodyRot));
		setPosition(getPosition().add(-Math.sin(r) * l[0], -l[1], Math.cos(r) * l[0]));
		setRotation(getYRot(), Math.max(getXRot(), Math.min(80f, getXRot() + l[2])));
	}
}
