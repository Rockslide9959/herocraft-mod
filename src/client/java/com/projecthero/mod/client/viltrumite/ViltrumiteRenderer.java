package com.projecthero.mod.client.viltrumite;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.viltrumite.ViltrumKind;
import com.projecthero.mod.viltrumite.ViltrumiteEntity;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7: every Viltrumite. A regular mob (and the named ones) so the plain player model -- WIDE for men, SLIM for women -- in the
 * skins painted by {@code scratchpad/viltrumite_v0187/gen_viltrumite_skins.js} on the PlanetMinecraft uniform "Viltrumite BucketBlob"
 * by Hozaai (https://www.planetminecraft.com/skin/viltrumite-bucketblob/, credited there to velvet on NameMC): sixteen faces for the
 * soldiers ({@code viltrumite_0..15}), one skin per named one. Poses come from the entity ({@link ViltrumiteEntity#pose}) and ease
 * across; flying fast tips the body along its motion (the Superman line), hovering lets the legs hang.
 */
public class ViltrumiteRenderer extends HumanoidMobRenderer<ViltrumiteEntity, ViltrumiteRenderer.Model> {
	private static final ResourceLocation[] SKINS = new ResourceLocation[ViltrumiteEntity.VARIANTS];
	static {
		for (int i = 0; i < SKINS.length; i++) {
			SKINS[i] = ProjectHeroMod.id("textures/entity/viltrumite/viltrumite_" + i + ".png");
		}
	}
	private final Model wide, slim;

	public ViltrumiteRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new Model(ctx.bakeLayer(ModelLayers.PLAYER), false), 0.5f);
		wide = getModel();
		slim = new Model(ctx.bakeLayer(ModelLayers.PLAYER_SLIM), true);
	}

	public static ResourceLocation skin(ViltrumiteEntity v) {
		ViltrumKind k = v.kind();
		return k == ViltrumKind.REGULAR ? SKINS[v.variant()] : ProjectHeroMod.id("textures/entity/viltrumite/" + (k == ViltrumKind.SCOUT ? "scout" : k.id) + ".png");
	}

	@Override
	public ResourceLocation getTextureLocation(ViltrumiteEntity entity) {
		return skin(entity);
	}

	@Override
	public void render(ViltrumiteEntity v, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
		model = v.slim() ? slim : wide;
		super.render(v, yaw, partial, pose, buffers, light);
	}

	@Override
	protected void scale(ViltrumiteEntity v, PoseStack pose, float partial) {
		float s = v.kind() == ViltrumKind.KREGG || v.kind() == ViltrumKind.THRAGG ? 1.0f : v.kind() == ViltrumKind.CONQUEST ? 0.98f : 0.9375f;
		pose.scale(s, s, s);
	}

	@Override
	protected void setupRotations(ViltrumiteEntity v, PoseStack pose, float bob, float bodyYaw, float partial, float scale) {
		super.setupRotations(v, pose, bob, bodyYaw, partial, scale);
		int p = v.pose();
		Vec3 motion = new Vec3(v.getX() - v.xo, v.getY() - v.yo, v.getZ() - v.zo);
		double speed = motion.length();
		float lean = 0f;
		if (p == ViltrumiteEntity.POSE_DIVE) {
			lean = 150f; // head first, straight down
		} else if (p == ViltrumiteEntity.POSE_FLY && speed > 0.25) {
			lean = (float) Mth.clamp(speed * 60, 0, 80);
		} else if (p == ViltrumiteEntity.POSE_RISE) {
			lean = -8f;
		} else if (p == ViltrumiteEntity.POSE_DASH_WIND) {
			lean = -14f; // reared back before the burst
		}
		if (lean != 0f) {
			pose.translate(0, 0.9, 0);
			pose.mulPose(Axis.XP.rotationDegrees(lean));
			pose.translate(0, -0.9, 0);
		}
		if (v.pose() != ViltrumiteEntity.POSE_DIVE && v.tickCount > 0) {
			pose.translate(0, Mth.sin((v.tickCount + partial) * 0.08f) * 0.04f, 0); // the hover bob
		}
	}

	/** The player model with the Viltrumite poses laid over it. */
	public static final class Model extends PlayerModel<ViltrumiteEntity> {
		Model(ModelPart root, boolean slim) {
			super(root, slim);
		}

		/** {rightX, rightY, rightZ, leftX, leftY, leftZ} per pose. */
		private static final float[][] ARMS = {
				{ 0.10f, 0f, 0.12f, 0.10f, 0f, -0.12f }, // hover: hands loose
				{ -3.0f, 0f, 0.05f, 0.15f, 0f, -0.15f }, // fly: one fist forward
				{ -1.55f, 0.15f, 0f, 0.3f, 0f, -0.1f }, // punch right
				{ 0.3f, 0f, 0.1f, -1.55f, -0.15f, 0f }, // punch left
				{ -1.45f, -0.25f, 0f, -1.45f, 0.25f, 0f }, // grab: both hands out
				{ -2.2f, 0.4f, 0f, 0.4f, 0f, -0.3f }, // throw: arm swung up
				{ -3.0f, 0.12f, 0f, -3.0f, -0.12f, 0f }, // dive: both fists ahead
				{ -1.5f, 1.25f, 0f, -1.5f, -1.25f, 0f }, // clap wind: arms wide
				{ -1.5f, -0.12f, 0f, -1.5f, 0.12f, 0f }, // clap: palms together
				{ -0.4f, 0f, 0.6f, -0.4f, 0f, -0.6f }, // slam: braced
				{ -1.15f, -0.78f, 0.10f, -1.15f, 0.78f, -0.10f }, // arms crossed
				{ -3.0f, 0f, 0.05f, 0.2f, 0f, -0.2f }, // rise: fist up
				{ 0.9f, 0.3f, 0.25f, -1.25f, 0.2f, -0.1f }, // dash wind-up: right fist drawn back, left arm out front
		};

		@Override
		public void setupAnim(ViltrumiteEntity v, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
			super.setupAnim(v, 0f, 0f, age, headYaw, headPitch);
			int p = Mth.clamp(v.pose(), 0, ARMS.length - 1);
			float[] a = ARMS[p];
			float sway = Mth.sin(age * 0.09f) * 0.04f;
			rightArm.xRot = a[0] + sway;
			rightArm.yRot = a[1];
			rightArm.zRot = a[2];
			leftArm.xRot = a[3] - sway;
			leftArm.yRot = a[4];
			leftArm.zRot = a[5];
			// legs: together and pointed when flying, hanging loose when hovering
			boolean flying = p == ViltrumiteEntity.POSE_FLY || p == ViltrumiteEntity.POSE_DIVE || p == ViltrumiteEntity.POSE_RISE;
			rightLeg.xRot = flying ? 0.05f : 0.12f + sway;
			leftLeg.xRot = flying ? 0.0f : -0.08f - sway;
			rightLeg.zRot = 0.03f;
			leftLeg.zRot = -0.03f;
			rightLeg.yRot = 0f;
			leftLeg.yRot = 0f;
			if (p == ViltrumiteEntity.POSE_SLAM) {
				rightLeg.xRot = -0.6f;
				leftLeg.xRot = 0.3f;
			}
			rightSleeve.copyFrom(rightArm);
			leftSleeve.copyFrom(leftArm);
			rightPants.copyFrom(rightLeg);
			leftPants.copyFrom(leftLeg);
		}
	}
}
