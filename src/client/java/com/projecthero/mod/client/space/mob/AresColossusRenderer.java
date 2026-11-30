package com.projecthero.mod.client.space.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.client.beamclash.BeamClashClient;
import com.projecthero.mod.client.darkseid.BeamDraw;
import com.projecthero.mod.space.ares.AresColossusEntity;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/**
 * v0.17.7 space phase 3: the Ares Colossus through GeckoLib ({@code geo/ares_colossus.geo.json}, built at
 * {@link AresColossusEntity#MODEL_HEIGHT} and scaled to its 9-block hit-box), its glowmask (eye, core, crystal seams) full-bright,
 * and the Crystal Beam: a red ribbon from the eye to the synced end point -- skipped while a beam clash draws it
 * ({@link BeamClashClient#hides}).
 */
public class AresColossusRenderer extends GeoEntityRenderer<AresColossusEntity> {
	public AresColossusRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new Model());
		this.shadowRadius = 2.4f;
		addRenderLayer(new AutoGlowingGeoLayer<>(this));
	}

	static final class Model extends GeoModel<AresColossusEntity> {
		private static final ResourceLocation GEO = ProjectHeroMod.id("geo/ares_colossus.geo.json");
		private static final ResourceLocation TEX = ProjectHeroMod.id("textures/entity/ares_colossus.png");
		private static final ResourceLocation ANIM = ProjectHeroMod.id("animations/ares_colossus.animation.json");

		@Override
		public ResourceLocation getModelResource(AresColossusEntity e) {
			return GEO;
		}

		@Override
		public ResourceLocation getTextureResource(AresColossusEntity e) {
			return TEX;
		}

		@Override
		public ResourceLocation getAnimationResource(AresColossusEntity e) {
			return ANIM;
		}
	}

	@Override
	public void preRender(PoseStack pose, AresColossusEntity e, BakedGeoModel model, MultiBufferSource buffers, VertexConsumer buffer, boolean isReRender,
			float partialTick, int light, int overlay, int colour) {
		super.preRender(pose, e, model, buffers, buffer, isReRender, partialTick, light, overlay, colour);
		if (!isReRender) {
			float s = AresColossusEntity.HEIGHT / AresColossusEntity.MODEL_HEIGHT;
			pose.scale(s, s, s);
		}
	}

	@Override
	protected float getDeathMaxRotation(AresColossusEntity e) {
		return 0f; // the death clip is the collapse
	}

	@Override
	public boolean shouldRender(AresColossusEntity e, Frustum frustum, double x, double y, double z) {
		return e.beamEnd() != null && e.distanceToSqr(x, y, z) < 96 * 96 || super.shouldRender(e, frustum, x, y, z);
	}

	@Override
	public void render(AresColossusEntity e, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
		super.render(e, yaw, partialTick, pose, buffers, light);
		Vec3 end = e.beamEnd();
		if (end != null && !BeamClashClient.hides(e)) {
			beam(e, end, partialTick, pose, buffers);
		}
	}

	private void beam(AresColossusEntity e, Vec3 end, float partialTick, PoseStack pose, MultiBufferSource buffers) {
		Vec3 at = new Vec3(Mth.lerp(partialTick, e.xo, e.getX()), Mth.lerp(partialTick, e.yo, e.getY()), Mth.lerp(partialTick, e.zo, e.getZ()));
		float bodyYaw = Mth.lerp(partialTick, e.yBodyRotO, e.yBodyRot) * Mth.DEG_TO_RAD;
		Vec3 eye = new Vec3(-Mth.sin(bodyYaw) * 1.1, AresColossusEntity.HEIGHT * 0.86, Mth.cos(bodyYaw) * 1.1);
		Vec3 to = end.subtract(at);
		Vec3 cam = entityRenderDispatcher.camera.getPosition().subtract(at);
		float t = e.tickCount + partialTick;
		float pulse = 0.85f + 0.15f * Mth.sin(t * 1.3f);
		PoseStack.Pose last = pose.last();
		VertexConsumer glow = buffers.getBuffer(RenderType.debugQuads());
		BeamDraw.segment(glow, last, eye, to, cam, 0.55f * pulse, 0.75f * pulse, 0xFF2A18, 0.45f, 0.35f);
		VertexConsumer core = buffers.getBuffer(RenderType.lightning());
		BeamDraw.segment(core, last, eye, to, cam, 0.22f, 0.3f, 0xFF4A30, 0.95f, 0.9f);
		BeamDraw.segment(core, last, eye, to, cam, 0.08f, 0.12f, 0xFFE0D0, 1.0f, 1.0f);
	}
}
