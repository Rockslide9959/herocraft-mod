package com.projecthero.mod.client.ironman;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projecthero.mod.ironman.HulkbusterParts;
import com.projecthero.mod.ironman.entity.HulkbusterDebrisEntity;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.util.Mth;

import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * v0.17.7 (user-approved Hulkbuster moveset): an ejected part lying in the world -- the Hulkbuster body's own bones of that part
 * (every other bone hidden, the rest pose), centred on the entity, tumbling while it flies, shrinking away over its last two
 * seconds. Unlit (no glowmask): the part is dead.
 */
public class HulkbusterDebrisRenderer extends GeoEntityRenderer<HulkbusterDebrisEntity> {
	/** Each part's middle in bedrock model pixels (x, y): it is drawn centred on the entity. */
	private static final float[][] CENTRE = {
			{ 0f, 43f }, // head
			{ 0f, 35f }, // chest
			{ 12f, 29f }, // left arm
			{ -12f, 29f }, // right arm
			{ 5.3f, 12f }, // left leg
			{ -5.3f, 12f } }; // right leg

	private int part;
	/** v0.18.11: its joint end this frame. */
	private org.joml.Matrix4f end;

	public HulkbusterDebrisRenderer(EntityRendererProvider.Context context) {
		super(context, new IronManHulkbusterModel<>());
		this.shadowRadius = 0.4f;
	}

	@Override
	public void preRender(PoseStack poseStack, HulkbusterDebrisEntity animatable, BakedGeoModel model, MultiBufferSource bufferSource,
			com.mojang.blaze3d.vertex.VertexConsumer buffer, boolean isReRender, float partialTick, int packedLight, int packedOverlay,
			int colour) {
		part = animatable.part();
		for (GeoBone bone : model.topLevelBones()) {
			showOnly(bone);
		}
		super.preRender(poseStack, animatable, model, bufferSource, buffer, isReRender, partialTick, packedLight, packedOverlay, colour);
	}

	@Override
	public void render(HulkbusterDebrisEntity entity, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light) {
		end = null;
		super.render(entity, yaw, partialTick, poseStack, buffers, light);
		if (end != null) {
			com.projecthero.mod.client.ironman.hulkbuster1.HulkbusterSocket.plug(end, entity.part(), buffers, light);
		}
	}

	@Override
	public void renderRecursively(PoseStack poseStack, HulkbusterDebrisEntity animatable, GeoBone bone, net.minecraft.client.renderer.RenderType renderType,
			MultiBufferSource bufferSource, com.mojang.blaze3d.vertex.VertexConsumer buffer, boolean isReRender, float partialTick, int packedLight,
			int packedOverlay, int colour) {
		if (com.projecthero.mod.ironman.HulkbusterCallSchedule.limb(part) && !bone.isHidden() && (bone.getName().startsWith("arm_") || bone.getName().startsWith("thigh_"))) {
			end = IronManHulkbusterRenderer.boneAt(poseStack, bone);
		}
		super.renderRecursively(poseStack, animatable, bone, renderType, bufferSource, buffer, isReRender, partialTick, packedLight, packedOverlay, colour);
	}

	/** v0.18.12: every box of a bone in one go. */
	@Override
	public void renderCubesOfBone(PoseStack poseStack, GeoBone bone, com.mojang.blaze3d.vertex.VertexConsumer buffer, int packedLight, int packedOverlay, int colour) {
		if (!bone.isHidden()) {
			com.projecthero.mod.client.ironman.hulkbuster1.HulkbusterMesh.draw(poseStack, bone, buffer, packedLight, packedOverlay, colour);
		}
	}

	private void showOnly(GeoBone bone) {
		int p = HulkbusterPartRender.partOf(bone);
		boolean mine = p == part && (part != HulkbusterParts.TORSO || !isCore(bone.getName()));
		bone.setHidden(!mine);
		bone.setChildrenHidden(false);
		bone.updateRotation(0f, 0f, 0f);
		bone.updatePosition(0f, 0f, 0f);
		bone.updateScale(1f, 1f, 1f);
		for (GeoBone child : bone.getChildBones()) {
			showOnly(child);
		}
	}

	/** The chest shell flies off; the hips / waist stay with the suit. */
	private static boolean isCore(String name) {
		return "hips".equals(name) || name.startsWith("waist") || "root".equals(name) || "flinch".equals(name);
	}

	/** v0.17.7 (user): "when a part is ejected it doesn't look like the part is ejected" -- the blown-off piece wears its wrecked look. */
	@Override
	public net.minecraft.resources.ResourceLocation getTextureLocation(HulkbusterDebrisEntity entity) {
		net.minecraft.resources.ResourceLocation wrecked = com.projecthero.mod.client.ironman.IronManBattleDamage.hulkbusterBody(
				com.projecthero.mod.ironman.IronManDamageTiers.MAX_TIER, false);
		return wrecked != null ? wrecked : super.getTextureLocation(entity);
	}

	@Override
	protected void applyRotations(HulkbusterDebrisEntity entity, PoseStack poseStack, float ageInTicks, float rotationYaw, float partialTick,
			float nativeScale) {
		super.applyRotations(entity, poseStack, ageInTicks, rotationYaw, partialTick, nativeScale);
		float a = entity.alpha(partialTick);
		float k = a * a * (3f - 2f * a);
		float lying = Mth.abs(Mth.sin(Mth.lerp(partialTick, entity.tumbleO, entity.tumble) * Mth.DEG_TO_RAD));
		poseStack.translate(0f, com.projecthero.mod.ironman.HulkbusterCallSchedule.limb(entity.part()) ? Mth.lerp(lying, 0.6f, 0.24f) : 0.35f, 0f); // v0.18.11: it lies on the ground, not in it
		poseStack.scale(k, k, k);
		poseStack.mulPose(Axis.XP.rotationDegrees(Mth.lerp(partialTick, entity.tumbleO, entity.tumble)));
		float[] c = CENTRE[entity.part()];
		poseStack.translate(c[0] / 16f, -c[1] / 16f, 0f); // GeckoLib mirrors bedrock X
	}
}
