package com.projecthero.mod.client.adamwarlock;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.adamwarlock.AdamWarlock;
import com.projecthero.mod.client.render.FlowingCapeLayer;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.resources.ResourceLocation;

/**
 * v0.18.2 Adam Warlock: the red cape painted down the back of the user's PlanetMinecraft skin, moved onto the shared {@link FlowingCapeLayer}
 * cloth (texture from {@code scratchpad/adam_warlock/make_adam_warlock_pmc.js}; hidden in the cocoon).
 */
public class AdamWarlockCapeLayer extends FlowingCapeLayer {
	private static final ResourceLocation TEXTURE = ProjectHeroMod.id("textures/entity/adam_warlock/cape.png");

	public AdamWarlockCapeLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
		super(parent);
	}

	@Override
	protected com.projecthero.mod.cloth.ClothFabric fabric(AbstractClientPlayer player) {
		return com.projecthero.mod.client.render.CapeFabrics.ADAM_WARLOCK;
	}

	@Override
	protected float billow(AbstractClientPlayer player, float partialTick) {
		return AdamWarlock.judging(player) ? 0.8f : 0f;
	}

	@Override
	protected boolean wearsCape(AbstractClientPlayer player) {
		return AdamWarlockSuitLayer.tunicShows(player) && !AdamWarlock.cocooned(player); // v0.18.7: the Tunic's cape
	}

	@Override
	protected ResourceLocation texture(AbstractClientPlayer player) {
		return TEXTURE;
	}

}
