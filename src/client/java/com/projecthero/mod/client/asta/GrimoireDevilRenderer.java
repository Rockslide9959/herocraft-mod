package com.projecthero.mod.client.asta;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.asta.entity.GrimoireDevil;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.model.data.EntityModelData;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/** v0.18.7 the Grimoire's Devil (GeckoLib, a boss): black, horned, tattered wings, red eyes and veins that glow (the glowmask). */
public class GrimoireDevilRenderer extends GeoEntityRenderer<GrimoireDevil> {
	public GrimoireDevilRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new Model());
		addRenderLayer(new AutoGlowingGeoLayer<>(this));
		this.shadowRadius = 0.9f;
		withScale(1.5f);
	}

	@Override
	public void render(GrimoireDevil e, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
		super.render(e, yaw, partial, pose, buffers, light);
	}

	static final class Model extends GeoModel<GrimoireDevil> {
		private static final ResourceLocation GEO = ProjectHeroMod.id("geo/grimoire_devil.geo.json");
		private static final ResourceLocation ANIM = ProjectHeroMod.id("animations/grimoire_devil.animation.json");
		private static final ResourceLocation TEX = ProjectHeroMod.id("textures/entity/asta/grimoire_devil.png");

		@Override
		public ResourceLocation getModelResource(GrimoireDevil e) {
			return GEO;
		}

		@Override
		public ResourceLocation getTextureResource(GrimoireDevil e) {
			return TEX;
		}

		@Override
		public ResourceLocation getAnimationResource(GrimoireDevil e) {
			return ANIM;
		}

		@Override
		public void setCustomAnimations(GrimoireDevil e, long id, AnimationState<GrimoireDevil> state) {
			EntityModelData data = state.getData(DataTickets.ENTITY_MODEL_DATA);
			if (data == null || e.move() != GrimoireDevil.MOVE_NONE) {
				return;
			}
			getBone("head").ifPresent(head -> {
				head.setRotX(data.headPitch() * Mth.DEG_TO_RAD * 0.8f);
				head.setRotY(Mth.clamp(data.netHeadYaw(), -60f, 60f) * Mth.DEG_TO_RAD);
			});
		}
	}
}
