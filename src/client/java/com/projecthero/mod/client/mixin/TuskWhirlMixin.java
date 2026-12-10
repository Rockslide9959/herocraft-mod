package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projecthero.mod.stand.TuskAct4;
import com.projecthero.mod.stand.data.TuskSpin;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/**
 * v0.18.2 Tusk Act 4: whoever is wound up to ten Spin (or ran into the Spin Counter) turns helplessly for two seconds. Every viewer sees it,
 * whatever renderer the creature has; only the drawing turns, the camera of a player it happens to does not.
 */
@Mixin(EntityRenderDispatcher.class)
public abstract class TuskWhirlMixin {
	@WrapOperation(method = "render", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/entity/EntityRenderer;render(Lnet/minecraft/world/entity/Entity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V"))
	private void projecthero$whirl(EntityRenderer<Entity> renderer, Entity entity, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light,
			Operation<Void> original) {
		if (com.projecthero.mod.client.stand.TuskFinaleClient.pushVictim(entity, pose, partial)) {
			original.call(renderer, entity, yaw, partial, pose, buffers, light);
			pose.popPose();
			return;
		}
		TuskSpin s = entity instanceof LivingEntity le ? TuskAct4.spin(le) : TuskSpin.NONE;
		float age = s.whirl() && entity.isAlive() ? s.spinning(entity.level().getGameTime(), partial) : -1f;
		if (age < 0f) {
			original.call(renderer, entity, yaw, partial, pose, buffers, light);
			return;
		}
		// five turns, fast at first, running out to a stop where it began; it wobbles like a top
		float x = age / TuskSpin.SPUN_TICKS, turns = 5f * (1f - (1f - x) * (1f - x));
		pose.pushPose();
		pose.mulPose(Axis.ZP.rotationDegrees((float) Math.sin(age * 0.5f) * 7f * x * (1f - x) * 4f));
		pose.mulPose(Axis.YP.rotationDegrees(turns * 360f));
		original.call(renderer, entity, yaw, partial, pose, buffers, light);
		pose.popPose();
	}
}
