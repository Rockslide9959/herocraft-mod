package com.projecthero.mod.client.antman;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projecthero.mod.antman.item.MiniatureSuitItem;

import net.fabricmc.fabric.api.client.rendering.v1.BuiltinItemRendererRegistry;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * v0.18.11 round 10 (user: "H shrinks the suit into a miniature version of the suit model"): the miniature suit item is the suit
 * itself, small -- the suit's own player model in its skin, standing, helmet on -- in the hand, the inventory, on the ground and in a
 * frame. Its item model is {@code builtin/entity}; the display transforms in {@code models/item/*_miniature.json} pose it.
 */
public final class MiniatureSuitRenderer implements BuiltinItemRendererRegistry.DynamicItemRenderer {
	@Override
	public void render(ItemStack stack, ItemDisplayContext mode, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
		int suit = stack.getItem() instanceof MiniatureSuitItem m ? m.suit() : 1;
		PlayerModel<LivingEntity> model = AntManRender.model(false);
		for (ModelPart part : new ModelPart[] { model.head, model.hat, model.body, model.jacket, model.rightArm, model.rightSleeve, model.leftArm,
				model.leftSleeve, model.rightLeg, model.rightPants, model.leftLeg, model.leftPants }) {
			part.resetPose();
			part.visible = true;
		}
		model.rightArm.zRot = 0.08f;
		model.leftArm.zRot = -0.08f;
		model.rightSleeve.copyFrom(model.rightArm);
		model.leftSleeve.copyFrom(model.leftArm);
		pose.pushPose();
		pose.translate(0.5f, 0.02f, 0.5f);
		pose.mulPose(Axis.YP.rotationDegrees(180f));
		float s = 0.46f;
		pose.scale(s, s, s);
		pose.scale(-1f, -1f, 1f);
		pose.translate(0f, -1.501f, 0f);
		AntManRender.draw(pose, buffers, RenderType.entityTranslucent(AntManRender.skinOf(suit, false)), light, overlay, 0xFFFFFFFF, model, 0f);
		pose.popPose();
	}
}
