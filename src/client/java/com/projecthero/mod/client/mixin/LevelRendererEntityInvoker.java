package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.Entity;

/** v0.18.11: draws one entity as the world pass does ({@code SuitShade}). */
@Mixin(LevelRenderer.class)
public interface LevelRendererEntityInvoker {
	@Invoker("renderEntity")
	void projecthero$renderEntity(Entity entity, double camX, double camY, double camZ, float partialTick, PoseStack pose, MultiBufferSource buffers);
}
