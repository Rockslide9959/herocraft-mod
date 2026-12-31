package com.projecthero.mod.client.symbiote.trial;

import org.joml.Quaternionf;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.client.HipBend;
import com.projecthero.mod.client.render.JointedLimbs;
import com.projecthero.mod.symbiote.trial.ShadowSelfEntity;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * v0.18.11: the dark copy of the player in the mind trial: their own skin, soaked black, goo over half of it, white Symbiote eyes. It
 * shows clearly what it is about to do: an arm drawn far back (step away), a deep crouch (a leap), and hanging open when it missed.
 */
public class ShadowSelfRenderer extends LivingEntityRenderer<ShadowSelfEntity, PlayerModel<ShadowSelfEntity>> {
	private static final ResourceLocation CREEP = ProjectHeroMod.id("textures/entity/symbiote_trial_creep_3.png");
	private static final RenderType EYES = RenderType.eyes(ProjectHeroMod.id("textures/entity/symbiote_trial_eyes.png"));
	/** What is left of the skin's own colour. */
	private static final float DARK_R = 0.36f, DARK_G = 0.28f, DARK_B = 0.5f;

	private final PlayerModel<ShadowSelfEntity> wide, slim;

	public ShadowSelfRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new Model(ctx.bakeLayer(ModelLayers.PLAYER), false), 0.5f);
		this.wide = this.model;
		this.slim = new Model(ctx.bakeLayer(ModelLayers.PLAYER_SLIM), true);
		addLayer(new Goo(this));
	}

	private static PlayerSkin skin(ShadowSelfEntity e) {
		return TrialSkins.of(e.ownerId(), e.getUUID());
	}

	/** How far it has melted into the floor, 0 standing. */
	private static float sunk(ShadowSelfEntity e, float partial) {
		float t = e.clientSince + partial;
		return switch (e.doing()) {
			case ShadowSelfEntity.SINK, ShadowSelfEntity.GONE -> Mth.clamp(t / ShadowSelfEntity.SINK_TICKS, 0f, 1f);
			case ShadowSelfEntity.RISE -> 1f - Mth.clamp(t / ShadowSelfEntity.RISE_TICKS, 0f, 1f);
			default -> 0f;
		};
	}

	@Override
	public void render(ShadowSelfEntity e, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
		float sunk = sunk(e, partial);
		if (sunk >= 0.98f) {
			return;
		}
		this.model = skin(e).model() == PlayerSkin.Model.SLIM ? this.slim : this.wide;
		JointedLimbs.begin();
		try {
			super.render(e, yaw, partial, pose, type -> new Dark(buffers.getBuffer(type)), LightTexture.pack(14, 0));
		} finally {
			JointedLimbs.end();
		}
	}

	@Override
	protected void scale(ShadowSelfEntity e, PoseStack pose, float partial) {
		float s = sunk(e, partial);
		s = s * s * (3f - 2f * s);
		pose.scale(0.9375f * (1f + 0.75f * s), 0.9375f * (1f - s) + 0.01f, 0.9375f * (1f + 0.75f * s));
	}

	@Override
	public ResourceLocation getTextureLocation(ShadowSelfEntity e) {
		return skin(e).texture();
	}

	@Override
	protected boolean shouldShowName(ShadowSelfEntity e) {
		return false;
	}

	private static final class Goo extends RenderLayer<ShadowSelfEntity, PlayerModel<ShadowSelfEntity>> {
		Goo(RenderLayerParent<ShadowSelfEntity, PlayerModel<ShadowSelfEntity>> parent) {
			super(parent);
		}

		@Override
		public void render(PoseStack pose, MultiBufferSource buffers, int light, ShadowSelfEntity e, float swing, float amount, float partial, float age,
				float yaw, float pitch) {
			MultiBufferSource plain = type -> buffers.getBuffer(type) instanceof Dark d ? d.to : buffers.getBuffer(type);
			renderColoredCutoutModel(getParentModel(), CREEP, pose, plain, light, e, -1);
			getParentModel().renderToBuffer(pose, plain.getBuffer(EYES), light, OverlayTexture.NO_OVERLAY, -1);
		}
	}

	/** Multiplies every colour down to almost black. */
	private record Dark(VertexConsumer to) implements VertexConsumer {
		@Override
		public VertexConsumer addVertex(float x, float y, float z) {
			to.addVertex(x, y, z);
			return this;
		}

		@Override
		public VertexConsumer setColor(int r, int g, int b, int a) {
			to.setColor((int) (r * DARK_R), (int) (g * DARK_G), (int) (b * DARK_B), a);
			return this;
		}

		@Override
		public VertexConsumer setUv(float u, float v) {
			to.setUv(u, v);
			return this;
		}

		@Override
		public VertexConsumer setUv1(int u, int v) {
			to.setUv1(u, v);
			return this;
		}

		@Override
		public VertexConsumer setUv2(int u, int v) {
			to.setUv2(u, v);
			return this;
		}

		@Override
		public VertexConsumer setNormal(float x, float y, float z) {
			to.setNormal(x, y, z);
			return this;
		}
	}

	private static final class Model extends PlayerModel<ShadowSelfEntity> {
		Model(ModelPart root, boolean slim) {
			super(root, slim);
		}

		private static float ease(float x) {
			float t = Mth.clamp(x, 0f, 1f);
			return t * t * (3f - 2f * t);
		}

		@Override
		public void setupAnim(ShadowSelfEntity e, float swing, float amount, float age, float yaw, float pitch) {
			super.setupAnim(e, swing, amount, age, yaw, pitch);
			head.z = hat.z = body.z = 0; // vanilla never puts these back, and the bend below adds to them
			float t = e.clientSince + (age - (int) age);
			float lean = 0.2f, rx = rightArm.xRot * 0.6f - 0.35f, ry = 0f, rz = 0.18f, lx = leftArm.xRot * 0.6f - 0.35f, ly = 0f, lz = -0.18f;
			float knee = 0.15f, elbow = -0.5f, turn = 0f, headX = 0f;
			switch (e.doing()) {
				case ShadowSelfEntity.DRAW -> {
					float k = ease(t / 8f), shake = k * 0.04f * Mth.sin(age * 2.6f);
					rx = Mth.lerp(k, rx, -2.75f) + shake;
					rz = Mth.lerp(k, rz, 0.7f);
					turn = 0.45f * k;
					lean = Mth.lerp(k, lean, -0.08f);
					lx = Mth.lerp(k, lx, -0.9f);
				}
				case ShadowSelfEntity.SWIPE -> {
					float k = ease(t / 3.5f);
					rx = Mth.lerp(k, -2.75f, -0.35f);
					rz = Mth.lerp(k, 0.7f, -0.35f);
					turn = Mth.lerp(k, 0.45f, -0.55f);
					lean = Mth.lerp(k, -0.08f, 0.5f);
					elbow = Mth.lerp(k, -0.5f, -0.1f);
				}
				case ShadowSelfEntity.CROUCH -> {
					float k = ease(t / 8f);
					lean = Mth.lerp(k, lean, 0.95f);
					knee = Mth.lerp(k, knee, 1.25f);
					rx = Mth.lerp(k, rx, 0.75f);
					lx = Mth.lerp(k, lx, 0.75f);
					headX = -0.75f * k;
				}
				case ShadowSelfEntity.LEAP -> {
					lean = 0.75f;
					rx = lx = -2.5f;
					rz = 0.35f;
					lz = -0.35f;
					headX = -0.6f;
					knee = 0.7f;
				}
				case ShadowSelfEntity.OPEN -> {
					float k = ease(t / 6f) * (1f - ease((t - ShadowSelfEntity.OPEN_TICKS + 8f) / 8f));
					lean = Mth.lerp(k, 0.3f, 0.8f) + 0.05f * Mth.sin(age * 0.35f);
					rx = Mth.lerp(k, rx, -0.75f);
					lx = Mth.lerp(k, lx, -0.75f);
					knee = Mth.lerp(k, knee, 0.55f);
					headX = 0.45f * k;
				}
				default -> {
				}
			}
			HipBend.pitch(this, 1f, lean);
			body.yRot = turn * 0.5f;
			head.xRot += headX;
			rightArm.xRot = rx;
			rightArm.yRot = ry + turn * 0.4f;
			rightArm.zRot = rz;
			leftArm.xRot = lx;
			leftArm.yRot = ly + turn * 0.4f;
			leftArm.zRot = lz;
			// a crouch bends the knees and drops the whole body by as much
			float drop = 6f * (1f - Mth.cos(knee * 0.5f)) + 6f * (1f - Mth.cos(knee * 0.5f));
			rightLeg.xRot -= knee * 0.5f;
			leftLeg.xRot -= knee * 0.5f;
			for (ModelPart p : new ModelPart[] { head, body, rightArm, leftArm, rightLeg, leftLeg }) {
				p.y += drop;
			}
			JointedLimbs.setJoint(JointedLimbs.RIGHT_LEG, new Quaternionf().rotationX(knee));
			JointedLimbs.setJoint(JointedLimbs.LEFT_LEG, new Quaternionf().rotationX(knee));
			JointedLimbs.setJoint(JointedLimbs.RIGHT_ARM, new Quaternionf().rotationX(elbow));
			JointedLimbs.setJoint(JointedLimbs.LEFT_ARM, new Quaternionf().rotationX(elbow));
			hat.copyFrom(head);
			leftSleeve.copyFrom(leftArm);
			rightSleeve.copyFrom(rightArm);
			leftPants.copyFrom(leftLeg);
			rightPants.copyFrom(rightLeg);
			jacket.copyFrom(body);
		}
	}
}
