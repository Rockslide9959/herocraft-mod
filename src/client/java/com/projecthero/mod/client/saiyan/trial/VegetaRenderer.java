package com.projecthero.mod.client.saiyan.trial;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.client.saiyan.hair.SaiyanHairRenderer;
import com.projecthero.mod.saiyan.trial.VegetaEntity;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * v0.18.7: Vegeta of the Saiyan Blood trial. A regular figure, so the plain SLIM player model (CLAUDE.md: regular mobs are player models
 * with detailed skins) in the user's pick, the PlanetMinecraft skin "Vegeta - Dragon Ball Z"
 * (https://www.planetminecraft.com/skin/vegeta-dragon-ball-z-6955666/, PMC file 19865308; the same file the v0.18.3 outfits were cut
 * from), shipped as {@code textures/entity/saiyan/vegeta_trial.png}. Base form only: the Vegeta hair model players can pick in the N
 * menu, in black, on his head (the skin's own hat layer is hidden under it), no aura. His arm poses come from the trial
 * ({@link VegetaEntity#armPose}) and ease across; every fast move (a dash, a blitz, a dodge) leaves fading pale-blue afterimages.
 */
public class VegetaRenderer extends HumanoidMobRenderer<VegetaEntity, VegetaRenderer.VegetaModel> {
	public static final ResourceLocation SKIN = ProjectHeroMod.id("textures/entity/saiyan/vegeta_trial.png");
	private static final String HAIR = "veg_base";
	/** Afterimages: a pale Ki blue, this see-through at their newest. */
	private static final int GHOST_TINT = 0xB8D8FF, GHOST_ALPHA = 120;

	public VegetaRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new VegetaModel(ctx.bakeLayer(ModelLayers.PLAYER_SLIM)), 0.5f);
		addLayer(new HairLayer(this));
	}

	@Override
	public ResourceLocation getTextureLocation(VegetaEntity entity) {
		return SKIN;
	}

	@Override
	protected boolean shouldShowName(VegetaEntity entity) {
		return false; // no name tag under the crosshair: the trial bar names him
	}

	@Override
	protected void scale(VegetaEntity entity, PoseStack pose, float partial) {
		pose.scale(0.9375f, 0.9375f, 0.9375f); // a player's size
	}

	@Override
	public void render(VegetaEntity v, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
		super.render(v, yaw, partial, pose, buffers, light);
		if (v.trailHead < 0) {
			return;
		}
		double cx = Mth.lerp(partial, v.xo, v.getX()), cy = Mth.lerp(partial, v.yo, v.getY()), cz = Mth.lerp(partial, v.zo, v.getZ());
		VegetaModel m = getModel();
		for (int age = VegetaEntity.TRAIL - 1; age >= 1; age--) {
			double[] s = v.trail[Math.floorMod(v.trailHead - age, VegetaEntity.TRAIL)];
			double[] newer = v.trail[Math.floorMod(v.trailHead - age + 1, VegetaEntity.TRAIL)];
			double step = Math.sqrt(Mth.square(newer[0] - s[0]) + Mth.square(newer[2] - s[2]) + Mth.square(newer[1] - s[1]));
			double off = Math.sqrt(Mth.square(s[0] - cx) + Mth.square(s[2] - cz));
			if (step < 0.3 || off < 0.4) {
				continue; // only where he moved fast, and not on top of himself
			}
			int alpha = Math.round(GHOST_ALPHA * (1f - (age - 1 + partial) / (VegetaEntity.TRAIL - 1)));
			if (alpha < 8) {
				continue;
			}
			pose.pushPose();
			pose.translate(s[0] - cx, s[1] - cy, s[2] - cz);
			pose.mulPose(Axis.YP.rotationDegrees(180f - (float) s[3]));
			pose.scale(-0.9375f, -0.9375f, 0.9375f);
			pose.translate(0f, -1.501f, 0f);
			int argb = alpha << 24 | GHOST_TINT;
			m.renderToBuffer(pose, buffers.getBuffer(RenderType.entityTranslucent(SKIN)), light, OverlayTexture.NO_OVERLAY, argb);
			SaiyanHairRenderer.renderOn(pose, buffers, light, OverlayTexture.NO_OVERLAY, m.head, HAIR, GHOST_TINT, alpha);
			pose.popPose();
		}
	}

	/** His hair: the players' Vegeta model in Base black. */
	private static final class HairLayer extends RenderLayer<VegetaEntity, VegetaModel> {
		HairLayer(RenderLayerParent<VegetaEntity, VegetaModel> parent) {
			super(parent);
		}

		@Override
		public void render(PoseStack pose, MultiBufferSource buffers, int light, VegetaEntity v, float limbSwing, float limbSwingAmount, float partial,
				float age, float headYaw, float headPitch) {
			if (v.isInvisible()) {
				return;
			}
			SaiyanHairRenderer.renderOn(pose, buffers, light, LivingEntityRenderer.getOverlayCoords(v, 0f), getParentModel().head, HAIR);
		}
	}

	/** The slim player model with Vegeta's arm poses laid over it, eased (about a tenth of a second). */
	public static final class VegetaModel extends PlayerModel<VegetaEntity> {
		VegetaModel(ModelPart root) {
			super(root, true);
		}

		/** {rightX, rightY, rightZ, leftX, leftY, leftZ} for each pose. */
		private static final float[][] POSES = {
				{ -1.15f, -0.78f, 0.10f, -1.15f, 0.78f, -0.10f }, // arms crossed (his signature)
				{ -1.62f, 0.05f, 0f, 0.10f, 0f, -0.12f }, // the wrist grab (right arm straight out)
				{ -2.55f, -0.25f, 0.05f, 0.10f, -0.15f, -0.55f }, // the bottle held up, the other hand on the hip
				{ -1.25f, 0f, 0f, 0.15f, 0f, -0.12f }, // the toss (the right arm swung through, forward)
				{ 0.85f, 0f, 0.32f, 0.85f, 0f, -0.32f }, // the blitz: arms streaming back
		};

		@Override
		public void setupAnim(VegetaEntity v, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
			super.setupAnim(v, limbSwing, limbSwingAmount, age, headYaw, headPitch);
			float[] want = POSES[Mth.clamp(v.armPose(), 0, POSES.length - 1)];
			long now = net.minecraft.Util.getMillis();
			if (v.arms == null) {
				v.arms = want.clone();
			} else {
				float k = Mth.clamp((now - v.armsAt) / 90f, 0f, 1f);
				for (int i = 0; i < 6; i++) {
					v.arms[i] += (want[i] - v.arms[i]) * k;
				}
			}
			v.armsAt = now;
			float breathe = Mth.sin(age * 0.09f) * 0.025f;
			rightArm.xRot = v.arms[0] + breathe;
			rightArm.yRot = v.arms[1];
			rightArm.zRot = v.arms[2];
			leftArm.xRot = v.arms[3] + breathe;
			leftArm.yRot = v.arms[4];
			leftArm.zRot = v.arms[5];
			rightSleeve.copyFrom(rightArm);
			leftSleeve.copyFrom(leftArm);
			// v0.18.7: feet planted, never a walk cycle (he only ever glides, blinks and blitzes); the blitz trails his legs back
			boolean blitz = v.armPose() == VegetaEntity.POSE_BLITZ;
			rightLeg.xRot = blitz ? 0.30f : 0.04f;
			rightLeg.yRot = blitz ? 0f : 0.10f;
			rightLeg.zRot = blitz ? 0.06f : 0.07f;
			leftLeg.xRot = blitz ? 0.62f : -0.04f;
			leftLeg.yRot = blitz ? 0f : -0.10f;
			leftLeg.zRot = blitz ? -0.06f : -0.07f;
			rightPants.copyFrom(rightLeg);
			leftPants.copyFrom(leftLeg);
			hat.visible = false; // the hair model sits over the painted hair
		}
	}
}
