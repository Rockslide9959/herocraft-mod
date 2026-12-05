package com.projecthero.mod.client.stand;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.client.miraculous.viperion.ViperionRender;
import com.projecthero.mod.stand.Stands;
import com.projecthero.mod.stand.data.StandState;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;

/**
 * v0.18.2: Ringo's watch (always, while he holds Mandom) and Mandom itself (to Stand users, while it is out) on the player model,
 * so the straps stay pinned to the posed arms. Geometry in {@link MandomRender}; first person is {@code MandomFirstPersonArmMixin}.
 */
public class MandomLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
	public MandomLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
		super(parent);
	}

	@Override
	public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing, float limbSwingAmount,
			float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
		if (player.isInvisible()) {
			return;
		}
		StandState s = Stands.peek(player);
		if (!MandomRender.isMandom(s)) {
			return;
		}
		boolean slim = ViperionRender.slim(player);
		MandomRender.renderWatch(pose, buffers, light, getParentModel().rightArm, slim, player, s, partialTick);
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null && Stands.seesStands(mc.player)) {
			MandomRender.renderStand(pose, buffers, light, player, s, getParentModel(), slim, partialTick);
		}
	}
}
