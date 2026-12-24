package com.projecthero.mod.client.kryptonian;

import com.projecthero.mod.client.flight.BodyGlow;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;

/** v0.18.11: above 75% Solar Energy the sun shows in a Kryptonian: a faint gold skin of light, seen by everyone ({@link BodyGlow}). */
public class KryptonianSunLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
	private static final BodyGlow.Palette GOLD = new BodyGlow.Palette(0xFFCF5A, -1, 0.5f, 0.55f);

	public KryptonianSunLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
		super(parent);
	}

	@Override
	public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing,
			float limbSwingAmount, float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
		float glow = KryptonianPose.sunGlow(player, partialTick);
		if (glow > 0.01f) {
			BodyGlow.render(pose, buffers, player, getParentModel(), ageInTicks, glow, 0f, GOLD, false);
		}
	}
}
