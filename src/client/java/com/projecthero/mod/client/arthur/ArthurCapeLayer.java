package com.projecthero.mod.client.arthur;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.arthur.Arthur;
import com.projecthero.mod.client.render.FlowingCapeLayer;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.resources.ResourceLocation;

/**
 * v0.18.2 Arthur Pendragon: the King's long deep-blue cape with a gold hem on the shared {@link FlowingCapeLayer} cloth; it streams out
 * behind him on the Dazzling Journey.
 */
public class ArthurCapeLayer extends FlowingCapeLayer {
	private static final ResourceLocation TEXTURE = ProjectHeroMod.id("textures/entity/arthur/cape.png");

	public ArthurCapeLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
		super(parent);
	}

	@Override
	protected boolean wearsCape(AbstractClientPlayer player) {
		return ArthurSuitLayer.suitShows(player);
	}

	@Override
	protected ResourceLocation texture(AbstractClientPlayer player) {
		return TEXTURE;
	}

	@Override
	protected boolean isFlying(AbstractClientPlayer player) {
		return Arthur.journeying(player) && !player.onGround();
	}
}
