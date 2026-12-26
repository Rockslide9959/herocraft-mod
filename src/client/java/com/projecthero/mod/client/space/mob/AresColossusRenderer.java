package com.projecthero.mod.client.space.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.client.beamclash.BeamClashClient;
import com.projecthero.mod.client.eyebeam.EyeBeamFx;
import com.projecthero.mod.space.ares.AresColossusEntity;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import org.joml.Vector3f;

import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/**
 * v0.17.7 space phase 3: the Ares Colossus through GeckoLib ({@code geo/ares_colossus.geo.json}, built at
 * {@link AresColossusEntity#MODEL_HEIGHT} and scaled to its 9-block hit-box), its glowmask (eye, core, crystal seams) full-bright,
 * and the Crystal Beam: a solid red beam ({@link EyeBeamFx#ARES}) from the eye to the synced end point -- skipped while a beam clash draws it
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
		Vec3 end = e.beamEnd();
		var head = end == null ? null : getGeoModel().getBakedModel(getGeoModel().getModelResource(e, this)).getBone("head").orElse(null);
		if (head != null) {
			head.setTrackingMatrices(true); // noted while he is drawn, right below
		}
		super.render(e, yaw, partialTick, pose, buffers, light);
		if (end != null && !BeamClashClient.hides(e)) {
			beam(e, head, end, partialTick);
		}
	}

	/** The eye slit's middle, from the head bone's pivot (its matrix sits there; blocks, before the scale to his 9-block height). */
	private static final Vector3f EYE = new Vector3f(0f, 5f / 16f, -7.4f / 16f);

	/** v0.18.11: the shared eye-beam look, one beam from the crystal in his head as it is posed now (he crouches into the shot). */
	private static void beam(AresColossusEntity e, GeoBone head, Vec3 end, float partialTick) {
		Vec3 at = e.getPosition(partialTick), eye;
		if (head != null) {
			Vector3f v = head.getLocalSpaceMatrix().transformPosition(EYE, new Vector3f());
			eye = at.add(v.x(), v.y(), v.z());
		} else {
			float bodyYaw = Mth.lerp(partialTick, e.yBodyRotO, e.yBodyRot) * Mth.DEG_TO_RAD;
			eye = at.add(-Mth.sin(bodyYaw) * 1.1, AresColossusEntity.HEIGHT * 0.86, Mth.cos(bodyYaw) * 1.1);
		}
		EyeBeamFx.from(e, 0, e, EyeBeamFx.ARES, new Vec3[] { eye }, null, EyeBeamFx.faceAt(end, end.subtract(eye).normalize()), 5f, 1f);
	}
}
