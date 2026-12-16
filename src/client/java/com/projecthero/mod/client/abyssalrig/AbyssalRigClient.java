package com.projecthero.mod.client.abyssalrig;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.abyssalrig.RigEntityTypes;
import com.projecthero.mod.abyssalrig.entity.DoctorBenthosBoss;
import com.projecthero.mod.abyssalrig.entity.RigDiver;
import com.projecthero.mod.abyssalrig.entity.RigMutant;

import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.resources.ResourceLocation;

import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/**
 * v0.18.7: the Abyssal Research Rig's client side. Divers and specimens are player models in their own detailed skins
 * ({@code textures/entity/abyssal_rig/}, painted by {@code scratchpad/v0187/gen_abyssal_rig.js}); Doctor Benthos's
 * dive-mech through GeckoLib (helmet water, porthole lamps, the reactor-blue chest core and the torpedo tips glow via
 * the glowmask); torpedoes as their item. No client state.
 */
public final class AbyssalRigClient {
	private AbyssalRigClient() {
	}

	public static void initialize() {
		EntityRendererRegistry.register(RigEntityTypes.DIVER, DiverRenderer::new);
		EntityRendererRegistry.register(RigEntityTypes.MUTANT, MutantRenderer::new);
		EntityRendererRegistry.register(RigEntityTypes.DOCTOR_BENTHOS, BenthosRenderer::new);
		EntityRendererRegistry.register(RigEntityTypes.TORPEDO, ctx -> new ThrownItemRenderer<>(ctx, 1.2f, true));
	}

	public static final class DiverRenderer extends HumanoidMobRenderer<RigDiver, PlayerModel<RigDiver>> {
		public DiverRenderer(EntityRendererProvider.Context ctx) {
			super(ctx, new PlayerModel<>(ctx.bakeLayer(ModelLayers.PLAYER), false), 0.5f);
		}

		@Override
		public ResourceLocation getTextureLocation(RigDiver entity) {
			return entity.kind().texture();
		}
	}

	public static final class MutantRenderer extends HumanoidMobRenderer<RigMutant, PlayerModel<RigMutant>> {
		public MutantRenderer(EntityRendererProvider.Context ctx) {
			super(ctx, new PlayerModel<>(ctx.bakeLayer(ModelLayers.PLAYER), false), 0.5f);
		}

		@Override
		public ResourceLocation getTextureLocation(RigMutant entity) {
			return entity.eel() ? RigMutant.EEL : RigMutant.ANGLER;
		}
	}

	public static final class BenthosRenderer extends GeoEntityRenderer<DoctorBenthosBoss> {
		public BenthosRenderer(EntityRendererProvider.Context context) {
			super(context, new BenthosModel());
			this.shadowRadius = 1.1f;
			addRenderLayer(new AutoGlowingGeoLayer<>(this));
		}

		@Override
		protected float getDeathMaxRotation(DoctorBenthosBoss animatable) {
			return 0.0f; // the death clip slumps the mech instead
		}
	}

	static final class BenthosModel extends GeoModel<DoctorBenthosBoss> {
		private static final ResourceLocation MODEL = ProjectHeroMod.id("geo/doctor_benthos.geo.json");
		private static final ResourceLocation TEXTURE = ProjectHeroMod.id("textures/entity/doctor_benthos.png");
		private static final ResourceLocation ANIMATION = ProjectHeroMod.id("animations/doctor_benthos.animation.json");

		@Override
		public ResourceLocation getModelResource(DoctorBenthosBoss animatable) {
			return MODEL;
		}

		@Override
		public ResourceLocation getTextureResource(DoctorBenthosBoss animatable) {
			return TEXTURE;
		}

		@Override
		public ResourceLocation getAnimationResource(DoctorBenthosBoss animatable) {
			return ANIMATION;
		}
	}
}
