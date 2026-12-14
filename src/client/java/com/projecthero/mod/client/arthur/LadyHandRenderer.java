package com.projecthero.mod.client.arthur;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.arthur.ArthurConfig;
import com.projecthero.mod.arthur.ArthurItems;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * v0.18.7 the Lady of the Lake ({@link ArthurItems.LadyHandEntity}): a slender arm in white samite rises from the water holding
 * Excalibur upright (ticks 0-40, eased), holds it up, lets it go to the king at {@link ArthurConfig#LADY_GIVE_AT} (the sword flies off
 * and fades), then sinks back (70 on). The arm is a small built model on {@code lady_hand.png} ({@code scratchpad/arthur/gen_caliburn.js});
 * the sword is the real Excalibur item model. Everything under the water line is clipped by the water itself.
 */
public class LadyHandRenderer extends EntityRenderer<ArthurItems.LadyHandEntity> {
	private static final ResourceLocation TEXTURE = ProjectHeroMod.id("textures/entity/arthur/lady_hand.png");
	private final ModelPart arm;
	private final ItemStack sword = new ItemStack(ArthurItems.EXCALIBUR);

	public LadyHandRenderer(EntityRendererProvider.Context context) {
		super(context);
		MeshDefinition mesh = new MeshDefinition();
		var root = mesh.getRoot();
		// model units: the forearm stands on y = 0 and reaches up 12; the fist above it; the sleeve round its lower half
		root.addOrReplaceChild("forearm", CubeListBuilder.create().texOffs(0, 0).addBox(-1.5f, -12f, -1.5f, 3, 12, 3), PartPose.ZERO);
		root.addOrReplaceChild("fist", CubeListBuilder.create().texOffs(16, 0).addBox(-2f, -16f, -2f, 4, 4, 4), PartPose.ZERO);
		root.addOrReplaceChild("sleeve", CubeListBuilder.create().texOffs(0, 16).addBox(-2f, -7f, -2f, 4, 7, 4), PartPose.ZERO);
		arm = LayerDefinition.create(mesh, 64, 32).bakeRoot();
	}

	/** How far out of the water the arm is, 0..1: rising, holding, sinking. */
	static float out(int age, float partial) {
		float a = age + partial;
		if (a < 40f) {
			float t = a / 40f;
			return t * t * (3f - 2f * t);
		}
		if (a < 72f) {
			return 1f;
		}
		float t = Mth.clamp((a - 72f) / 36f, 0f, 1f);
		return 1f - t * t;
	}

	@Override
	public void render(ArthurItems.LadyHandEntity entity, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
		int age = entity.age();
		float out = out(age, partial);
		float sway = Mth.sin((entity.tickCount + partial) * 0.12f) * 3f;
		pose.pushPose();
		// the arm is 16 model px (1 block) tall at 1x; drawn 2.2x so it reads from the shore and the fist stands well clear of the water
		float scale = 2.2f;
		pose.translate(0.0, (out - 1f) * scale * 1.05f, 0.0);
		pose.mulPose(Axis.YP.rotationDegrees(180f - entity.getYRot()));
		pose.mulPose(Axis.ZP.rotationDegrees(sway));
		pose.pushPose();
		pose.scale(-scale, -scale, scale); // model space is y-down (ModelPart already divides by 16)
		arm.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)), light, OverlayTexture.NO_OVERLAY);
		pose.popPose();
		// Excalibur held upright in the fist until it is given away
		if (age < ArthurConfig.LADY_GIVE_AT) {
			pose.pushPose();
			pose.translate(0.0, scale * 14f / 16f, 0.0);
			pose.mulPose(Axis.YP.rotationDegrees(0f));
			pose.scale(1.6f, 1.6f, 1.6f);
			pose.translate(0.0, 0.38, 0.0);
			Minecraft.getInstance().getItemRenderer().renderStatic(sword, ItemDisplayContext.NONE, net.minecraft.client.renderer.LightTexture.FULL_BRIGHT,
					OverlayTexture.NO_OVERLAY, pose, buffers, entity.level(), entity.getId());
			pose.popPose();
		}
		pose.popPose();
		super.render(entity, yaw, partial, pose, buffers, light);
	}

	@Override
	public ResourceLocation getTextureLocation(ArthurItems.LadyHandEntity entity) {
		return TEXTURE;
	}
}
