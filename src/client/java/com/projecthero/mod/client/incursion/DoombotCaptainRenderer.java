package com.projecthero.mod.client.incursion;

import static com.projecthero.mod.client.incursion.ScenePose.v;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.client.doctordoom.DoombotRenderer;
import com.projecthero.mod.doctordoom.entity.DoombotEntity;
import com.projecthero.mod.incursion.entity.DoombotCaptainEntity;

import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

/** v0.18.11: the Doombot Captain: a Doombot a head taller than the rest, in a green cape. */
public final class DoombotCaptainRenderer extends HumanoidMobRenderer<DoombotEntity, DoombotRenderer.Model> {
	public DoombotCaptainRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new Model(ctx.bakeLayer(ModelLayers.PLAYER)), 0.65f);
		addLayer(new DoombotRenderer.Glow(this));
		addLayer(new IncursionDoomRenderer.CapeLayer<>(this, GateScene.DOOM_CAPE));
	}

	@Override
	public ResourceLocation getTextureLocation(DoombotEntity e) {
		return DoombotRenderer.SKIN;
	}

	@Override
	protected void scale(DoombotEntity e, PoseStack stack, float partial) {
		stack.scale(1.28f, 1.28f, 1.28f);
	}

	private static final class Model extends DoombotRenderer.Model {
		private static final ScenePose RISE = ScenePose.REST.arms(v(.7, -.5, .1), v(-.7, -.5, .1)).legs(v(.1, -1, -.2), v(-.1, -1, .15)).body(0, .15, 0), DROP = ScenePose.REST.arms(v(.4, 1, .1), v(-.4, 1, .1)).legs(v(.1, -1, .4), v(-.1, -.7, -.7)).body(0, -.15, 0),
				DOWN = ScenePose.REST.arms(v(.15, -1, .6), v(-.15, -1, .6)).legs(v(.16, -.2, -1), v(-.14, -.6, .85)).body(0, .7, 0).head(-.4, 0, 0);

		Model(ModelPart root) {
			super(root);
		}

		@Override
		public void setupAnim(DoombotEntity e, float swing, float amount, float age, float headYaw, float headPitch) {
			super.setupAnim(e, swing, amount, age, headYaw, headPitch);
			ScenePose p = !(e instanceof DoombotCaptainEntity c) ? null : switch (c.move()) {
				case DoombotCaptainEntity.RISE -> RISE;
				case DoombotCaptainEntity.DROP -> DROP;
				case DoombotCaptainEntity.DOWN -> DOWN;
				default -> null;
			};
			if (p != null) {
				p.apply(this, e instanceof DoombotCaptainEntity c && c.move() != DoombotCaptainEntity.DOWN);
			}
			clean = p != null;
		}

		/** The next one is drawn from the model's own places again. */
		private boolean clean;

		@Override
		public void prepareMobModel(DoombotEntity e, float swing, float amount, float partial) {
			if (clean) {
				for (ModelPart part : new ModelPart[] { head, hat, body, jacket, rightArm, leftArm, rightLeg, leftLeg, rightSleeve, leftSleeve, rightPants, leftPants }) {
					part.resetPose();
				}
				clean = false;
			}
			super.prepareMobModel(e, swing, amount, partial);
		}
	}
}
