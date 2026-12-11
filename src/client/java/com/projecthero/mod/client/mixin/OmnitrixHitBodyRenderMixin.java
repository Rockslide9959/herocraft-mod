package com.projecthero.mod.client.mixin;

import java.util.List;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.projecthero.mod.omnitrix.alien.AlienHitBody;

import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.5 (Way Big): F3+B draws a giant alien's whole body that can really be hit (green, like Tusk's lying body), the head fin turned
 * and tipped with his head. The white box inside it, round his feet, is only what blocks see.
 */
@Mixin(EntityRenderDispatcher.class)
public abstract class OmnitrixHitBodyRenderMixin {
	@Inject(method = "renderHitbox", at = @At("TAIL"))
	private static void projecthero$alienHitBody(PoseStack pose, VertexConsumer lines, Entity e, float partial, float r, float g, float b,
			CallbackInfo ci) {
		if (!(e instanceof Player p) || !(p.getBoundingBox() instanceof AlienHitBody.Box)) {
			return;
		}
		List<AlienHitBody.Part> parts = AlienHitBody.parts(p);
		if (parts == null) {
			return;
		}
		for (AlienHitBody.Part part : parts) {
			if (part.turns()) {
				pose.pushPose();
				pose.translate(0, part.pivotY(), 0);
				pose.mulPose(Axis.YP.rotationDegrees(-Mth.rotLerp(partial, p.yHeadRotO, p.yHeadRot)));
				pose.mulPose(Axis.XP.rotationDegrees(p.getViewXRot(partial)));
				LevelRenderer.renderLineBox(pose, lines, part.box().move(0, -part.pivotY(), 0), 0.2f, 1f, 0.35f, 1f);
				pose.popPose();
			} else {
				LevelRenderer.renderLineBox(pose, lines, part.box(), 0.2f, 1f, 0.35f, 1f);
			}
		}
	}
}
