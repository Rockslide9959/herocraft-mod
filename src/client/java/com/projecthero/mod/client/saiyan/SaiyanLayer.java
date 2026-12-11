package com.projecthero.mod.client.saiyan;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.client.saiyan.aura.SaiyanAuraRenderer;
import com.projecthero.mod.client.saiyan.hair.SaiyanHairRenderer;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;

/**
 * v0.17.3: a Saiyan's aura, hair (v0.18.2) and tail on every player, for every viewer. (v0.17.4: the local player's own aura in first person is
 * drawn from the world render instead, {@code SaiyanAuraRenderer.renderFirstPerson}, since this layer doesn't run then.)
 */
public class SaiyanLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
	public SaiyanLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
		super(parent);
	}

	@Override
	public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing, float limbSwingAmount,
			float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
		if (player.isInvisible() || player.isSpectator()) {
			return;
		}
		SaiyanAuraRenderer.render(pose, buffers, player, partialTick, ageInTicks);
		SaiyanHairRenderer.render(pose, buffers, light, player, getParentModel(), partialTick, ageInTicks); // v0.18.2: each form's hair
		SaiyanTailRenderer.render(pose, buffers, light, player, getParentModel(), partialTick, ageInTicks);
		com.projecthero.mod.client.saiyan.scene.SaiyanSceneFx.shell(pose, buffers, player, getParentModel(), partialTick); // v0.18.5: the Blue awakening's crystal shell
	}
}
