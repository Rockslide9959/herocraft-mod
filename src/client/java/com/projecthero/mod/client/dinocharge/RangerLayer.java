package com.projecthero.mod.client.dinocharge;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.client.miraculous.ryuko.RyukoLayer;
import com.projecthero.mod.client.render.OverlayStrips;
import com.projecthero.mod.dinocharge.DinoCharge;
import com.projecthero.mod.dinocharge.Energem;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;

/** v0.18.2: a Dino Charge Ranger's suit and weapon on every player who is (or is turning into) one. See {@link RangerRender}. */
public class RangerLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
	public RangerLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
		super(parent);
	}

	@Override
	public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing, float limbSwingAmount,
			float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
		if (player.isInvisible()) {
			return;
		}
		Energem k = DinoCharge.ranger(player);
		if (k == null) {
			return;
		}
		float cover = RangerRender.cover(player, partialTick);
		if (cover < 0.5f) {
			// v0.18.7: the Dino Com on the left wrist while not morphed (it used to come from the Miraculous jewel layer)
			RangerRender.renderDinoCom(pose, buffers, light, getParentModel().leftArm, k, com.projecthero.mod.dinocharge.Rangers.transformed(player));
		}
		if (cover <= 0f) {
			return;
		}
		RangerRender.renderSuit(pose, buffers, light, getParentModel(), k, cover, RangerRender.superCharged(player), ageInTicks);
		if (cover < 0.999f) {
			// the wearer's own second layer goes in step with the suit
			OverlayStrips.render(pose, buffers, light, player, getParentModel(), (u, v) -> RangerRender.order(u, v) > cover, false);
		}
		int weapon = cover > 0.99f ? RangerRender.weaponOf(player) : 0;
		if (weapon != 0) {
			pose.pushPose();
			getParentModel().rightArm.translateAndRotate(pose);
			RyukoLayer.placeInHand(pose, getParentModel().rightArm.xRot, RangerRender.slim(k));
			RangerRender.renderWeapon(pose, buffers, light, k, weapon);
			pose.popPose();
		}
	}
}
