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
 * by Hozaai (https://www.planetminecraft.com/skin/viltrumite-bucketblob/, credited there to velvet on NameMC), one skin per named one.
 * v0.18.8: the soldiers ({@code viltrumite_0..}{@link ViltrumiteEntity#VARIANTS}{@code -1}, men first, see {@link ViltrumiteEntity#MEN})
 * and the Scout wear faces and hands of real-looking skins from The Skindex, composited by
 * {@code scratchpad/viltrumite_faces/gen_viltrumite_faces.js} (every source page is listed there); squads get distinct faces
 * ({@link ViltrumiteEntity#mixFace}). Poses come from the entity ({@link ViltrumiteEntity#pose}) and ease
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
		float lean = ViltrumitePoses.lean(p, motion.length()); // v0.18.8: shared with the bosses' rigs
		if (p == ViltrumiteEntity.POSE_KNEEL) {
			pose.translate(0, -0.45, 0);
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

		@Override
		public void setupAnim(ViltrumiteEntity v, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
			super.setupAnim(v, 0f, 0f, age, headYaw, headPitch);
			int p = v.pose();
			float[] a = ViltrumitePoses.arms(p, age); // v0.18.8: the table moved to ViltrumitePoses (the bosses' rigs use it too)
			rightArm.xRot = a[0];
			rightArm.yRot = a[1];
			rightArm.zRot = a[2];
			leftArm.xRot = a[3];
			leftArm.yRot = a[4];
			leftArm.zRot = a[5];
			// legs: together and pointed when flying, hanging loose when hovering
			float[] l = ViltrumitePoses.legs(p, age);
			rightLeg.xRot = l[0];
			leftLeg.xRot = l[1];
			rightLeg.zRot = l[2];
			leftLeg.zRot = l[3];
			rightLeg.yRot = 0f;
			leftLeg.yRot = 0f;
			rightSleeve.copyFrom(rightArm);
			leftSleeve.copyFrom(leftArm);
			rightPants.copyFrom(rightLeg);
			leftPants.copyFrom(leftLeg);
		}
	}
}
