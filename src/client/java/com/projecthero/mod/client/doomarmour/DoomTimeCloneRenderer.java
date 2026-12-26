package com.projecthero.mod.client.doomarmour;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.client.doctordoom.DoctorDoomRenderer;
import com.projecthero.mod.client.render.CapeCloth;
import com.projecthero.mod.client.render.CapeFabrics;
import com.projecthero.mod.doomarmour.DoomArmour;
import com.projecthero.mod.doomarmour.data.DoomArmourState;
import com.projecthero.mod.doomarmour.entity.DoomTimeCloneEntity;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** v0.18.11: a time clone: its owner's armour, hood and cape with nobody in it, see-through, in a shell of light, gone for a frame now and then. */
public final class DoomTimeCloneRenderer extends HumanoidMobRenderer<DoomTimeCloneEntity, DoomTimeCloneRenderer.Model> {
	public DoomTimeCloneRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new Model(ctx.bakeLayer(ModelLayers.PLAYER)), 0.3f);
		addLayer(new Dress(this));
	}

	static int look(DoomTimeCloneEntity e) {
		var owner = e.getOwnerUUID() == null ? null : e.level().getPlayerByUUID(e.getOwnerUUID());
		DoomArmourState s = owner == null ? null : DoomArmour.peek(owner);
		return s == null ? 0 : s.look;
	}

	@Override
	public ResourceLocation getTextureLocation(DoomTimeCloneEntity e) {
		return DoomArmourRender.skin(look(e), false);
	}

	@Override
	protected RenderType getRenderType(DoomTimeCloneEntity e, boolean visible, boolean translucent, boolean glowing) {
		return RenderType.entityTranslucent(getTextureLocation(e));
	}

	@Override
	public void render(DoomTimeCloneEntity e, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
		if ((e.tickCount + e.getId() * 7) % 23 >= 2) {
			super.render(e, yaw, partial, pose, buffers, light);
		}
	}

	public static final class Model extends PlayerModel<DoomTimeCloneEntity> {
		public Model(ModelPart root) {
			super(root, false);
		}

		@Override
		public void setupAnim(DoomTimeCloneEntity e, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
			super.setupAnim(e, 0f, 0f, age, headYaw, headPitch);
			float cast = Mth.clamp(1f - (age - e.castAt() - 4f) / 6f, 0f, 1f);
			rightArm.xRot = Mth.lerp(cast, -0.15f, -Mth.HALF_PI + head.xRot);
			rightArm.yRot = head.yRot * cast;
			rightArm.zRot = 0.3f * (1f - cast);
			leftArm.xRot = -0.15f;
			leftArm.zRot = -0.3f;
			rightLeg.xRot = 0.12f;
			leftLeg.xRot = 0.04f;
			hat.copyFrom(head);
			rightSleeve.copyFrom(rightArm);
			leftSleeve.copyFrom(leftArm);
			rightPants.copyFrom(rightLeg);
			leftPants.copyFrom(leftLeg);
			jacket.copyFrom(body);
		}
	}

	private static final class Dress extends RenderLayer<DoomTimeCloneEntity, Model> {
		private final CapeCloth cloth = new CapeCloth();

		Dress(RenderLayerParent<DoomTimeCloneEntity, Model> parent) {
			super(parent);
		}

		@Override
		public void render(PoseStack pose, MultiBufferSource buffers, int light, DoomTimeCloneEntity e, float limbSwing, float limbSwingAmount, float partial,
				float age, float headYaw, float headPitch) {
			int look = look(e);
			DoomArmourRender.draw(pose, buffers, light, getParentModel(), false, look, true, 1f, 0xFFFFFFFF);
			cloth.look.reset();
			cloth.render(e, getParentModel(), pose, buffers.getBuffer(RenderType.entityCutoutNoCull(DoomArmourRender.cape(look))), light, partial, CapeFabrics.DOCTOR_DOOM);
			int alpha = (int) (70 + 30 * Mth.sin(age * 0.2f));
			pose.pushPose();
			pose.scale(1.12f, 1.05f, 1.12f);
			pose.translate(0, -0.03f, 0);
			getParentModel().renderToBuffer(pose, buffers.getBuffer(RenderType.entityTranslucentEmissive(DoctorDoomRenderer.WHITE)), 0xF000F0, OverlayTexture.NO_OVERLAY,
					alpha << 24 | DoomArmourRender.haloColour(look));
			pose.popPose();
		}
	}
}
