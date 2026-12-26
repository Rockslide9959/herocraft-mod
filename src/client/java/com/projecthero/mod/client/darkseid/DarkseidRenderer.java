package com.projecthero.mod.client.darkseid;

import com.projecthero.mod.client.eyebeam.EyeBeamFx;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.darkseid.DarkseidConfig;
import com.projecthero.mod.darkseid.entity.DarkseidCombat;
import com.projecthero.mod.darkseid.entity.DarkseidEntity;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;
import software.bernie.geckolib.util.Color;

/**
 * Renders Darkseid through GeckoLib. The geo is authored at {@link DarkseidEntity#MODEL_HEIGHT} and stretched to the
 * real hit-box here (only on the main pass -- the Oathbreaker's lesson: layers re-render inside the already-scaled
 * stack). The glowmask ({@code darkseid_glowmask.png}, picked up by {@link AutoGlowingGeoLayer}) keeps his eyes and
 * the Omega sigil burning red in the dark. On top of the model:
 * <ul>
 *   <li>while charging Omega Annihilation he pulses red;</li>
 *   <li>the <b>Omega Beam Sweep</b> is drawn here, from the synced sweep yaw: a beam from his eyes down to the
 *       ground just in front of him, then a long knee-high blade of red light out to the first block it hits;</li>
 *   <li>during the death sequence he fades out into the Boom Tube behind him.</li>
 * </ul>
 */
public class DarkseidRenderer extends GeoEntityRenderer<DarkseidEntity> {
	public DarkseidRenderer(EntityRendererProvider.Context context) {
		super(context, new Model());
		this.shadowRadius = 1.4f;
		addRenderLayer(new AutoGlowingGeoLayer<>(this));
	}

	/** Model / texture / animation files: {@code geo/darkseid.geo.json} etc. */
	static final class Model extends GeoModel<DarkseidEntity> {
		private static final ResourceLocation MODEL = ProjectHeroMod.id("geo/darkseid.geo.json");
		private static final ResourceLocation TEXTURE = ProjectHeroMod.id("textures/entity/darkseid.png");
		private static final ResourceLocation ANIMATION = ProjectHeroMod.id("animations/darkseid.animation.json");

		@Override
		public ResourceLocation getModelResource(DarkseidEntity animatable) {
			return MODEL;
		}

		@Override
		public ResourceLocation getTextureResource(DarkseidEntity animatable) {
			return TEXTURE;
		}

		@Override
		public ResourceLocation getAnimationResource(DarkseidEntity animatable) {
			return ANIMATION;
		}
	}

	@Override
	public void render(DarkseidEntity entity, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light) {
		super.render(entity, yaw, partialTick, poseStack, buffers, light);
		float sweep = entity.sweepYaw();
		if (!Float.isNaN(sweep) && entity.deathTime <= 0) {
			renderSweep(entity, sweep, partialTick);
		}
	}

	/** v0.18.11: the shared eye-beam look ({@link EyeBeamFx#OMEGA}): from both his eyes down to the ground in front, then the blade. */
	private static void renderSweep(DarkseidEntity entity, float yaw, float partialTick) {
		Vec3 base = entity.getPosition(partialTick);
		// the synced yaw steps 20 times a second; carry it on through the partial tick so the sweep turns smoothly
		float smooth = yaw + (float) DarkseidConfig.abilities().omegaSweepRotationSpeed * partialTick;
		double length = DarkseidConfig.abilities().omegaSweepLength;
		for (int b = 0; b < entity.sweepBeams(); b++) {
			Vec3 dir = DarkseidCombat.yawDir(smooth + b * 180.0f);
			Vec3 start = base.add(0, 0.6, 0).add(dir.scale(entity.getBbWidth() * 0.6));
			Vec3 tip = start.add(dir.scale(length));
			var hit = entity.level().clip(new ClipContext(start, tip, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, entity));
			boolean wall = hit.getType() != HitResult.Type.MISS;
			Vec3 eye = base.add(0, entity.getBbHeight() * 0.9, 0).add(dir.scale(entity.getBbWidth() * 0.3));
			Vec3 side = new Vec3(-dir.z, 0, dir.x).scale(0.07 * entity.getBbHeight() / 2);
			EyeBeamFx.from(entity, b * 2, entity, EyeBeamFx.OMEGA, new Vec3[] { eye.add(side), eye.subtract(side) }, null, EyeBeamFx.Hit.at(start), 1.8f, 1f);
			EyeBeamFx.from(entity, b * 2 + 1, entity, EyeBeamFx.OMEGA, new Vec3[] { start }, null,
					new EyeBeamFx.Hit(wall ? hit.getLocation() : tip, wall ? hit.getDirection() : null, false), 4.6f, 1f);
		}
	}

	@Override
	public void preRender(PoseStack poseStack, DarkseidEntity animatable, BakedGeoModel model, MultiBufferSource bufferSource,
			VertexConsumer buffer, boolean isReRender, float partialTick, int packedLight, int packedOverlay, int colour) {
		super.preRender(poseStack, animatable, model, bufferSource, buffer, isReRender, partialTick, packedLight, packedOverlay, colour);
		if (isReRender) {
			return;
		}
		float scale = animatable.getBbHeight() / DarkseidEntity.MODEL_HEIGHT;
		if (Math.abs(scale - 1.0f) > 0.01f) {
			poseStack.scale(scale, scale, scale);
		}
	}

	@Override
	protected float getDeathMaxRotation(DarkseidEntity animatable) {
		return 0.0f; // the death clip kneels him instead of vanilla's tip-over
	}

	@Override
	public Color getRenderColor(DarkseidEntity animatable, float partialTick, int packedLight) {
		float alpha = animatable.deathAlpha(partialTick);
		if (animatable.omegaState() == 2) {
			// Omega Annihilation charging: a red pulse through the whole body
			float p = 0.5f + 0.5f * Mth.sin((animatable.tickCount + partialTick) * 0.6f);
			return Color.ofRGBA(1.0f, 1.0f - 0.45f * p, 1.0f - 0.5f * p, alpha);
		}
		return alpha >= 1.0f ? super.getRenderColor(animatable, partialTick, packedLight) : Color.ofRGBA(1.0f, 1.0f, 1.0f, alpha);
	}

	@Override
	public RenderType getRenderType(DarkseidEntity animatable, ResourceLocation texture, MultiBufferSource bufferSource, float partialTick) {
		return animatable.deathAlpha(partialTick) < 1.0f ? RenderType.entityTranslucent(texture)
				: super.getRenderType(animatable, texture, bufferSource, partialTick);
	}

}
