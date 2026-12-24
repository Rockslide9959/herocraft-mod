package com.projecthero.mod.client.hellgate;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.hellgate.entity.MephistoBoss;

import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.LightTexture;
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
 * v0.18.7 retexture: Mephisto as a scaled-up player model (the mod's rule for humanoid foes) in a borrowed PlanetMinecraft
 * skin -- "Mephisto Marvel" by its PMC author, https://www.planetminecraft.com/skin/mephisto-marvel-6225418/ (raw skin and
 * build script in {@code scratchpad/v0187/}). It replaced the v0.18.7 GeckoLib body the user did not like.
 *
 * <ul>
 * <li>{@link #SCALE} makes the 1.8-block model his 3.4-block hitbox; True Form draws {@link #TRUE_SCALE} (a little past it,
 * grown in over the rise's snap).</li>
 * <li>{@link MephistoModel} poses each move from the synced {@link MephistoBoss#pose()} and its age, keyed to the server's
 * windups (the Brand slams down at {@code BRAND_WINDUP}, the Chains throw at {@code CHAINS_WINDUP}, the Claw rakes at
 * {@code CLAW_WINDUP}, True Form flings out at {@code RISE_SNAP}).</li>
 * <li>A black-and-crimson cloak with a high collar ({@link CloakLayer}, its own small mesh on the body), burning at the hem in
 * True Form.</li>
 * <li>Eyes and grin drawn emissive ({@code mephisto_glow}); True Form swaps to a charred skin with lava veins
 * ({@code mephisto_true}, its veins emissive too).</li>
 * <li>Death: no tip-over; he sinks into the floor over {@link MephistoBoss#DEATH_TICKS} (the server's hellfire covers it).</li>
 * </ul>
 * No client state outside the entity (its pose clock lives on {@link MephistoBoss}).
 */
public class MephistoRenderer extends HumanoidMobRenderer<MephistoBoss, MephistoRenderer.MephistoModel> {
	public static final float SCALE = 3.4f / 1.8f;
	public static final float TRUE_SCALE = SCALE * 1.08f;
	/** How far (blocks) he has sunk when the death ends. */
	private static final float SINK = 3.2f;

	static final ResourceLocation SKIN = ProjectHeroMod.id("textures/entity/hellgate/mephisto.png");
	static final ResourceLocation SKIN_GLOW = ProjectHeroMod.id("textures/entity/hellgate/mephisto_glow.png");
	static final ResourceLocation SKIN_TRUE = ProjectHeroMod.id("textures/entity/hellgate/mephisto_true.png");
	static final ResourceLocation SKIN_TRUE_GLOW = ProjectHeroMod.id("textures/entity/hellgate/mephisto_true_glow.png");
	static final ResourceLocation CAPE = ProjectHeroMod.id("textures/entity/hellgate/mephisto_cape.png");
	static final ResourceLocation CAPE_TRUE = ProjectHeroMod.id("textures/entity/hellgate/mephisto_cape_true.png");
	static final ResourceLocation CAPE_TRUE_GLOW = ProjectHeroMod.id("textures/entity/hellgate/mephisto_cape_true_glow.png");
	public static final ModelLayerLocation CLOAK_LAYER = new ModelLayerLocation(ProjectHeroMod.id("mephisto_cloak"), "main");

	public MephistoRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new MephistoModel(ctx.bakeLayer(ModelLayers.PLAYER)), 0.9f);
		addLayer(new CloakLayer(this, ctx.bakeLayer(CLOAK_LAYER)));
		addLayer(new GlowLayer(this));
	}

	/** Registers the cloak mesh (call from the client initializer, before renderers bake). */
	public static void registerLayers() {
		EntityModelLayerRegistry.registerModelLayer(CLOAK_LAYER, MephistoRenderer::createCloak);
	}

	@Override
	public ResourceLocation getTextureLocation(MephistoBoss entity) {
		return entity.phase() >= 2 ? SKIN_TRUE : SKIN;
	}

	/** The size drawn: his base scale, True Form's after the rise's snap (eased in over 6 ticks). */
	static float drawScale(MephistoBoss entity, float partial) {
		if (entity.pose() == MephistoBoss.MOVE_RISE) {
			float k = Mth.clamp((entity.poseTicks(partial) - MephistoBoss.RISE_SNAP) / 6f, 0f, 1f);
			return Mth.lerp(k, SCALE, TRUE_SCALE);
		}
		return entity.phase() >= 2 ? TRUE_SCALE : SCALE;
	}

	@Override
	protected void scale(MephistoBoss entity, PoseStack pose, float partial) {
		float s = drawScale(entity, partial);
		pose.scale(s, s, s);
	}

	@Override
	protected float getFlipDegrees(MephistoBoss entity) {
		return 0f; // he sinks instead of falling over
	}

	@Override
	protected void setupRotations(MephistoBoss entity, PoseStack pose, float bob, float yBodyRot, float partial, float scale) {
		super.setupRotations(entity, pose, bob, yBodyRot, partial, scale);
		if (entity.deathTime > 0) {
			float k = Mth.clamp((entity.deathTime + partial) / MephistoBoss.DEATH_TICKS, 0f, 1f);
			pose.translate(0f, -SINK * k * k, 0f);
		}
	}

	// ---------------------------------------------------------------- the model

	/** The player model, posed from his synced move. */
	public static class MephistoModel extends PlayerModel<MephistoBoss> {
		public MephistoModel(ModelPart root) {
			super(root, false);
		}

		@Override
		public void setupAnim(MephistoBoss e, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
			byte pose = e.pose();
			float t = e.poseTicks(age - e.tickCount); // age carries the partial tick
			crouching = pose == MephistoBoss.MOVE_RISE && t < MephistoBoss.RISE_SNAP;
			super.setupAnim(e, limbSwing, limbSwingAmount, age, Mth.clamp(headYaw, -40f, 40f), headPitch);
			body.zRot = 0f;
			if (pose == MephistoBoss.MOVE_NONE) {
				idle(age, limbSwingAmount);
			} else {
				move(pose, t, age);
			}
			copyLayers();
		}

		private void copyLayers() {
			hat.copyFrom(head);
			jacket.copyFrom(body);
			leftSleeve.copyFrom(leftArm);
			rightSleeve.copyFrom(rightArm);
			leftPants.copyFrom(leftLeg);
			rightPants.copyFrom(rightLeg);
		}

		/** Standing, he holds his hands a little out from his sides, fingers curled, a slow breath. */
		private void idle(float age, float walk) {
			float breath = Mth.sin(age * 0.07f) * 0.04f;
			rightArm.zRot += 0.12f + breath;
			leftArm.zRot -= 0.12f + breath;
			if (walk < 0.1f) {
				rightArm.xRot = -0.25f + breath;
				leftArm.xRot = -0.15f - breath;
			}
		}

		private static float ease(float a, float b, float t) {
			t = Mth.clamp(t, 0f, 1f);
			return Mth.lerp(t * t * (3f - 2f * t), a, b);
		}

		private void arms(float rx, float ry, float rz, float lx, float ly, float lz) {
			rightArm.xRot = rx;
			rightArm.yRot = ry;
			rightArm.zRot = rz;
			leftArm.xRot = lx;
			leftArm.yRot = ly;
			leftArm.zRot = lz;
		}

		private void move(byte pose, float t, float age) {
			switch (pose) {
				case MephistoBoss.MOVE_BRAND -> {
					// both hands rise over the head through the windup, then slam down at the floor
					float w = MephistoBoss.BRAND_WINDUP;
					if (t < w) {
						float k = t / w;
						float up = ease(0f, -2.9f, k);
						arms(up, 0f, 0.25f, up, 0f, -0.25f);
						head.xRot = ease(0f, -0.35f, k);
					} else {
						float k = (t - w) / 4f;
						float down = ease(-2.9f, -0.7f, k);
						arms(down, -0.2f, 0.1f, down, 0.2f, -0.1f);
						head.xRot = ease(-0.35f, 0.45f, k);
					}
				}
				case MephistoBoss.MOVE_CHAINS -> {
					// draws the right hand back, then hurls the chains and hauls them in
					float w = MephistoBoss.CHAINS_WINDUP;
					if (t < w) {
						float k = t / w;
						arms(ease(-0.2f, 0.8f, k), 0f, ease(0f, 0.5f, k), ease(-0.2f, -1.2f, k), 0.3f, -0.1f);
						body.yRot = ease(0f, 0.35f, k);
					} else if (t < w + 6) {
						float k = (t - w) / 3f;
						arms(ease(0.8f, -1.7f, k), -0.15f, 0.05f, -0.4f, 0.2f, -0.2f);
						body.yRot = ease(0.35f, -0.3f, k);
					} else {
						float k = (t - w - 6) / 6f;
						float haul = ease(-1.7f, -0.6f, k);
						arms(haul, 0f, 0.15f, haul, 0f, -0.15f);
						body.yRot = ease(-0.3f, 0f, k);
					}
				}
				case MephistoBoss.MOVE_DRAIN -> {
					// hands thrust out, palms open, trembling as he pulls the souls in; head thrown back
					float k = t / MephistoBoss.DRAIN_WINDUP;
					float shake = Mth.sin(age * 1.3f) * 0.05f;
					float out = ease(-0.2f, -1.45f, k);
					arms(out + shake, ease(0f, -0.45f, k), 0.1f, out - shake, ease(0f, 0.45f, k), -0.1f);
					head.xRot = ease(0f, -0.4f, k);
				}
				case MephistoBoss.MOVE_SUMMON -> {
					// arms raised wide, calling the damned up out of the floor
					float w = MephistoBoss.SUMMON_WINDUP;
					float k = t / w;
					float lift = ease(0f, 2.3f, k);
					float pulse = t >= w ? Mth.sin((t - w) * 0.6f) * 0.08f : 0f;
					arms(-0.35f, 0f, lift + pulse, -0.35f, 0f, -lift - pulse);
					head.xRot = ease(0f, -0.3f, k);
				}
				case MephistoBoss.MOVE_CLAW -> {
					// right hand cocked high and back, then a raking swipe across
					float w = MephistoBoss.CLAW_WINDUP;
					if (t < w) {
						float k = t / w;
						arms(ease(-0.3f, -2.7f, k), ease(0f, 0.3f, k), ease(0f, -0.35f, k), -0.5f, 0.1f, -0.15f);
						body.yRot = ease(0f, -0.3f, k);
					} else {
						float k = (t - w) / 4f;
						arms(ease(-2.7f, -0.35f, k), ease(0.3f, 0.8f, k), ease(-0.35f, 0.3f, k), -0.5f, 0.1f, -0.15f);
						body.yRot = ease(-0.3f, 0.45f, k);
					}
				}
				case MephistoBoss.MOVE_RISE -> {
					// hunched, arms crossed over his chest (crouching), then flung wide, head back, as the true form tears out
					float s = MephistoBoss.RISE_SNAP;
					if (t < s) {
						float shake = Mth.sin(age * 1.7f) * 0.04f * (t / s);
						arms(-1.1f + shake, -0.75f, 0f, -1.1f - shake, 0.75f, 0f);
						head.xRot = 0.5f;
					} else {
						float k = (t - s) / 4f;
						arms(ease(-1.1f, -0.4f, k), 0f, ease(0f, 1.9f, k), ease(-1.1f, -0.4f, k), 0f, ease(0f, -1.9f, k));
						head.xRot = ease(0.5f, -0.6f, k);
					}
				}
				case MephistoBoss.POSE_STAGGER -> {
					// reeling: head knocked back and to the side, arms hanging back, swaying
					float sway = Mth.sin(t * 0.25f) * 0.12f;
					arms(0.45f + sway, 0f, 0.25f, 0.35f - sway, 0f, -0.25f);
					head.xRot = -0.45f;
					head.zRot = 0.2f + sway;
					body.zRot = sway * 0.5f;
				}
				case MephistoBoss.POSE_DEATH -> {
					// arms flung up as he goes down into the fire
					float k = t / 10f;
					arms(ease(0f, -2.6f, k), 0f, ease(0f, 0.45f, k), ease(0f, -2.6f, k), 0f, ease(0f, -0.45f, k));
					head.xRot = ease(0f, -0.7f, k);
				}
				default -> {
				}
			}
		}
	}

	// ---------------------------------------------------------------- the cloak

	/** Cloak (to the ankles), shoulder mantle, the collar's back panel and its two flared side wings, in body space (pixels). */
	private static LayerDefinition createCloak() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		root.addOrReplaceChild("mantle", CubeListBuilder.create().texOffs(0, 44).addBox(-5f, -1f, 2f, 10, 1, 3), PartPose.ZERO);
		root.addOrReplaceChild("collar", CubeListBuilder.create().texOffs(0, 32).addBox(-5f, -7f, -0.5f, 10, 7, 1),
				PartPose.offsetAndRotation(0f, 0f, 4.6f, -0.2f, 0f, 0f));
		root.addOrReplaceChild("wing_left", CubeListBuilder.create().texOffs(32, 32).addBox(-0.5f, -6f, 0f, 1, 6, 5),
				PartPose.offsetAndRotation(4.9f, 0f, 0f, 0f, 0f, 0.25f));
		root.addOrReplaceChild("wing_right", CubeListBuilder.create().texOffs(46, 32).addBox(-0.5f, -6f, 0f, 1, 6, 5),
				PartPose.offsetAndRotation(-4.9f, 0f, 0f, 0f, 0f, -0.25f));
		return LayerDefinition.create(mesh, 64, 64);
	}

	/** The cloak and collar, riding the body; the cloak swings with his stride and flares out when the true form breaks free. */
	static final class CloakLayer extends RenderLayer<MephistoBoss, MephistoModel> {
		private final ModelPart root;
		/** v0.18.11: the cloak itself is cloth ({@code CapeCloth}); its faces are where the old box had them on the texture. */
		private final com.projecthero.mod.client.render.CapeCloth cloth = new com.projecthero.mod.client.render.CapeCloth();
		private static final float[] FACES = { 14f / 64, 1f / 64, 26f / 64, 24f / 64, 1f / 64, 1f / 64, 13f / 64, 24f / 64 };

		CloakLayer(RenderLayerParent<MephistoBoss, MephistoModel> parent, ModelPart root) {
			super(parent);
			this.root = root;
		}

		@Override
		public void render(PoseStack pose, MultiBufferSource buffers, int light, MephistoBoss e, float limbSwing, float limbSwingAmount, float partial,
				float age, float headYaw, float headPitch) {
			float gust = 0f;
			byte p = e.pose();
			float t = e.poseTicks(partial);
			if (p == MephistoBoss.MOVE_RISE && t >= MephistoBoss.RISE_SNAP) {
				gust = ease01((t - MephistoBoss.RISE_SNAP) / 5f) * Mth.clamp(1f - (t - MephistoBoss.RISE_SNAP - 10f) / 10f, 0f, 1f);
			} else if (p == MephistoBoss.MOVE_BRAND && t >= MephistoBoss.BRAND_WINDUP) {
				gust = 0.55f * Mth.clamp(1f - (t - MephistoBoss.BRAND_WINDUP) / 8f, 0f, 1f);
			} else if (p == MephistoBoss.POSE_DEATH) {
				gust = 0.5f;
			}
			boolean burning = e.phase() >= 2;
			int overlay = LivingEntityRenderer.getOverlayCoords(e, 0f);
			pose.pushPose();
			getParentModel().body.translateAndRotate(pose);
			root.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(burning ? CAPE_TRUE : CAPE)), light, overlay);
			if (burning) {
				root.render(pose, buffers.getBuffer(RenderType.eyes(CAPE_TRUE_GLOW)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
			}
			pose.popPose();
			var look = cloth.look.reset();
			look.pinY = 0f;
			look.pinZ = 0.2f;
			look.collar = false;
			look.uv = FACES;
			look.overlay = overlay;
			look.billow = gust;
			cloth.render(e, getParentModel(), pose, buffers.getBuffer(RenderType.entityCutoutNoCull(burning ? CAPE_TRUE : CAPE)), light, partial,
					com.projecthero.mod.client.render.CapeFabrics.MEPHISTO);
			if (burning) {
				look.overlay = OverlayTexture.NO_OVERLAY;
				cloth.again(pose, buffers.getBuffer(RenderType.eyes(CAPE_TRUE_GLOW)), LightTexture.FULL_BRIGHT);
			}
		}

		private static float ease01(float t) {
			t = Mth.clamp(t, 0f, 1f);
			return t * t * (3f - 2f * t);
		}
	}

	/** Eyes and grin (True Form: the lava veins too), full-bright. */
	static final class GlowLayer extends RenderLayer<MephistoBoss, MephistoModel> {
		GlowLayer(RenderLayerParent<MephistoBoss, MephistoModel> parent) {
			super(parent);
		}

		@Override
		public void render(PoseStack pose, MultiBufferSource buffers, int light, MephistoBoss e, float limbSwing, float limbSwingAmount, float partial,
				float age, float headYaw, float headPitch) {
			VertexConsumer vc = buffers.getBuffer(RenderType.eyes(e.phase() >= 2 ? SKIN_TRUE_GLOW : SKIN_GLOW));
			getParentModel().renderToBuffer(pose, vc, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
		}
	}
}
