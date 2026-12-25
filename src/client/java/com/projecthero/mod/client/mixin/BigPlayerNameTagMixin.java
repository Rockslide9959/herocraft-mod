package com.projecthero.mod.client.mixin;

import com.llamalad7.mixinextras.sugar.Local;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.11 hero names: vanilla floats every name half a block over the body whatever its size, so a big one (the Hulk) hid his in his
 * hair from anywhere below. A player grown past his own size gets a little more room, in step with the growing and the shrinking.
 */
@Mixin(EntityRenderer.class)
public abstract class BigPlayerNameTagMixin {
	private static final double ROOM = 0.25;
	private static final double MOST = 0.6;

	@ModifyArg(method = "renderNameTag", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;translate(DDD)V"), index = 1)
	private double projecthero$roomOverBigHeads(double y, @Local(argsOnly = true) Entity entity) {
		return entity instanceof Player p ? y + Math.min(MOST, Math.max(0.0, (p.getScale() - 1.0) * ROOM)) : y;
	}
}
