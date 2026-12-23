package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.entity.LivingEntity;

/**
 * v0.18.11 (user: "make ant mans tiny form 1 pixel tall"): at 1 px his eye is 0.057 blocks off the ground and 0.01 from a wall he
 * leans on, inside vanilla's fixed 0.05 near plane, so the ground and walls would be cut away. While the camera's entity is small
 * (under a quarter size) the near plane follows its scale (0.2 x scale, vanilla's 0.05 at a quarter): 0.007 at Ant-Man's 0.035.
 * Optional ({@code require = 0}): a renderer mod that builds its own projection keeps its own.
 */
@Mixin(GameRenderer.class)
public abstract class AntManNearPlaneMixin {
	@ModifyConstant(method = "getProjectionMatrix", constant = @Constant(floatValue = 0.05F), require = 0)
	private float projecthero$tinyNearPlane(float near) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.getCameraEntity() instanceof LivingEntity e) {
			float s = e.getScale();
			if (s < 0.25f) {
				return Math.max(0.002f, Math.min(near, 0.2f * s));
			}
		}
		return near;
	}
}
