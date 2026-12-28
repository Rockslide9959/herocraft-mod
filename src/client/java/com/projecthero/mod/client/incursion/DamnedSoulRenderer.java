package com.projecthero.mod.client.incursion;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.incursion.entity.DamnedSoulEntity;

import net.minecraft.client.Camera;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** v0.18.11: one of the dead Doom calls: pale, see-through, climbing out of the ground; the one with the flame burns green over its head. */
public final class DamnedSoulRenderer extends HumanoidMobRenderer<DamnedSoulEntity, DamnedSoulRenderer.Model> {
	private static final ResourceLocation A = ProjectHeroMod.id("textures/entity/hellgate/damned_a.png"), B = ProjectHeroMod.id("textures/entity/hellgate/damned_b.png");
	private final Hex hex = new Hex();

	public DamnedSoulRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new Model(ctx.bakeLayer(ModelLayers.PLAYER)), 0);
	}

	@Override
	public ResourceLocation getTextureLocation(DamnedSoulEntity e) {
		return e.getId() % 2 == 0 ? A : B;
	}

	@Override
	protected RenderType getRenderType(DamnedSoulEntity e, boolean visible, boolean translucent, boolean glowing) {
		return RenderType.entityTranslucent(getTextureLocation(e));
	}

	@Override
	public void render(DamnedSoulEntity e, float yaw, float partial, PoseStack stack, MultiBufferSource buffers, int light) {
		float t = e.tickCount + partial, up = Hex.smooth(0, DamnedSoulEntity.RISE, t);
		model.tint = e.carry() == 2 ? 0xF0A8C8FF : e.carry() == 1 ? 0xB07FA0F0 : e.flame() ? 0xF070FF90 : 0xA8A6E8BC;
		stack.pushPose();
		stack.translate(0, -1.9 * (1 - up), 0);
		super.render(e, yaw, partial, stack, buffers, 0xF000F0 & 0xFFFF0000 | Math.max(light & 0xFFFF, 0xA0));
		stack.popPose();
		Camera cam = entityRenderDispatcher.camera;
		Vec3 at = e.getPosition(partial);
		hex.begin(at, cam.getPosition(), cam.getLeftVector(), cam.getUpVector(), t / 20);
		if (up < 1) {
			hex.groundFog(at, .9f, 10, .4f * (1 - up), .3f, .7f, new float[] { .06f, .14f, .09f });
			hex.flakesUp((i, a, b, z) -> at.add((a - .5) * 1.2, .05, (z - .5) * 1.2), 8, .8f, .05f, new Vec3(0, 1.2, 0), 0, 99, Hex.GREEN);
		}
		if (e.carry() == 2) { // what it carries
			Vec3 c = at.add(0, 1.2, 0);
			hex.glow(c, .35f, new float[] { 1.3f, .35f, .4f }, 1.4f, 1);
			hex.glow(c, 1.3f, Hex.BLUE.mid(), .8f, 1);
		}
		if (e.flame()) {
			Vec3 c = at.add(0, 2.2 - 1.9 * (1 - up), 0);
			hex.flame(c, .3f, 1, 1.1f, 40, 7, 24, 3, Hex.GREEN);
			hex.glow(c, 1.6f, Hex.GREEN.mid(), .8f, 1);
			hex.glow(at.add(0, 1.1, 0), 1.8f, Hex.GREEN.mid(), .3f, up);
		}
		hex.flush(stack, buffers);
	}

	public static final class Model extends PlayerModel<DamnedSoulEntity> {
		int tint = -1;

		public Model(ModelPart root) {
			super(root, false);
		}

		@Override
		public void setupAnim(DamnedSoulEntity e, float swing, float amount, float age, float headYaw, float headPitch) {
			super.setupAnim(e, swing, amount, age, headYaw, headPitch);
			float reach = -1.35f - .15f * Mth.sin(age * .2f + e.getId()), hit = Mth.sin(attackTime * Mth.PI) * .9f;
			rightArm.xRot = reach + hit;
			leftArm.xRot = reach + .1f + hit;
			rightArm.yRot = -.1f;
			leftArm.yRot = .1f;
			rightSleeve.copyFrom(rightArm);
			leftSleeve.copyFrom(leftArm);
		}

		@Override
		public void renderToBuffer(PoseStack stack, VertexConsumer vc, int light, int overlay, int colour) {
			super.renderToBuffer(stack, vc, light, overlay, tint);
		}
	}
}
