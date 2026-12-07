package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.projecthero.mod.stand.TuskBody;

import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/** v0.18.2 Tusk: F3+B draws the lying body that can really be hit (green), turned with him. The white box is only what blocks see. */
@Mixin(EntityRenderDispatcher.class)
public abstract class TuskHitboxMixin {
	@Inject(method = "renderHitbox", at = @At("TAIL"))
	private static void projecthero$tuskBody(PoseStack pose, VertexConsumer lines, Entity e, float partial, float r, float g, float b, CallbackInfo ci) {
		if (e instanceof Player p && TuskBody.lies(p)) {
			pose.pushPose();
			pose.mulPose(Axis.YP.rotationDegrees(-Mth.rotLerp(partial, p.yBodyRotO, p.yBodyRot)));
			LevelRenderer.renderLineBox(pose, lines, TuskBody.BODY, 0.2f, 1f, 0.35f, 1f);
			LevelRenderer.renderLineBox(pose, lines, TuskBody.HEAD, 0.2f, 1f, 0.35f, 1f);
			pose.popPose();
		}
	}
}
