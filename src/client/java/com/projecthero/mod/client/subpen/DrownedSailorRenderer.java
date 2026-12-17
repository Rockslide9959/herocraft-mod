package com.projecthero.mod.client.subpen;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.subpen.entity.DrownedSailor;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.resources.ResourceLocation;

/**
 * v0.18.7: a drowned sailor on the player model (CLAUDE.md: regular mobs are player models with detailed skins) in a
 * waterlogged naval uniform, with its held trident / cutlass and any armour.
 */
public class DrownedSailorRenderer extends HumanoidMobRenderer<DrownedSailor, PlayerModel<DrownedSailor>> {
	// v0.18.7 borrowed skins (The Skindex, shipped publicly like every other skin; the _glow layers are made from them):
	//   textures/entity/sub_pen/drowned_sailor.png <- https://www.minecraftskins.com/skin/23435408/watery-grave/
	public static final ResourceLocation TEXTURE = ProjectHeroMod.id("textures/entity/sub_pen/drowned_sailor.png");

	public DrownedSailorRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new PlayerModel<>(ctx.bakeLayer(ModelLayers.PLAYER), false), 0.5f);
		addLayer(new HumanoidArmorLayer<>(this, new HumanoidModel<>(ctx.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)),
				new HumanoidModel<>(ctx.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)), ctx.getModelManager()));
	}

	@Override
	public ResourceLocation getTextureLocation(DrownedSailor entity) {
		return TEXTURE;
	}
}
