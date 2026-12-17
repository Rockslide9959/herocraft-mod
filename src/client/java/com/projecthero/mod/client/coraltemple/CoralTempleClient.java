package com.projecthero.mod.client.coraltemple;

import java.util.EnumMap;
import java.util.Map;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.coraltemple.block.CoralTempleBlocks;
import com.projecthero.mod.coraltemple.entity.CoralTempleEntityTypes;
import com.projecthero.mod.coraltemple.entity.TideCultist;
import com.projecthero.mod.coraltemple.entity.TidePriestess;

import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.GuardianRenderer;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.monster.Guardian;
import net.minecraft.world.item.Items;

/**
 * v0.18.7: the Coral Temple's client side -- the cultists on the player model in a detailed skin per kind, the Coral
 * Guardians as guardians in a coral shell, the Tide Priestess on the slim player model (posed from her synced action),
 * her Water Jets as particles only, spike coral on the cutout layer. No client state.
 */
public final class CoralTempleClient {
	private CoralTempleClient() {
	}

	public static void initialize() {
		EntityRendererRegistry.register(CoralTempleEntityTypes.TIDE_CULTIST, CultistRenderer::new);
		EntityRendererRegistry.register(CoralTempleEntityTypes.CORAL_GUARDIAN, CoralGuardianRenderer::new);
		EntityRendererRegistry.register(CoralTempleEntityTypes.TIDE_PRIESTESS, PriestessRenderer::new);
		EntityRendererRegistry.register(CoralTempleEntityTypes.TIDE_JET, NoopRenderer::new);
		BlockRenderLayerMap.INSTANCE.putBlock(CoralTempleBlocks.SPIKE_CORAL, RenderType.cutout());
	}

	/** A Tide Cultist: the wide player model in its kind's skin; harpooners raise the trident to throw like a Drowned. */
	public static final class CultistRenderer extends HumanoidMobRenderer<TideCultist, CultistRenderer.Model> {
		// v0.18.7 borrowed skins (The Skindex, shipped publicly like every other skin; the _glow layers are made from them):
		//   textures/entity/coral_temple/cultist_acolyte.png <- https://www.minecraftskins.com/skin/22922033/cryogenic-cultist/
		//   textures/entity/coral_temple/cultist_harpooner.png <- https://www.minecraftskins.com/skin/23523031/unknown-cultist/
		private static final Map<TideCultist.Kind, ResourceLocation> SKINS = new EnumMap<>(TideCultist.Kind.class);

		static {
			for (TideCultist.Kind k : TideCultist.Kind.values()) {
				SKINS.put(k, ProjectHeroMod.id("textures/entity/coral_temple/" + k.skin() + ".png"));
			}
		}

		public CultistRenderer(EntityRendererProvider.Context ctx) {
			super(ctx, new Model(ctx.bakeLayer(ModelLayers.PLAYER)), 0.5f);
		}

		@Override
		public ResourceLocation getTextureLocation(TideCultist entity) {
			return SKINS.get(entity.kind());
		}

		@Override
		protected void scale(TideCultist entity, PoseStack pose, float partialTick) {
			pose.scale(0.9375f, 0.9375f, 0.9375f);
		}

		static final class Model extends PlayerModel<TideCultist> {
			Model(ModelPart root) {
				super(root, false);
			}

			@Override
			public void prepareMobModel(TideCultist e, float limbSwing, float limbSwingAmount, float partialTick) {
				rightArmPose = HumanoidModel.ArmPose.EMPTY;
				leftArmPose = HumanoidModel.ArmPose.EMPTY;
				if (e.getMainHandItem().is(Items.TRIDENT) && e.isAggressive()) {
					rightArmPose = HumanoidModel.ArmPose.THROW_SPEAR;
				} else if (!e.getMainHandItem().isEmpty()) {
					rightArmPose = HumanoidModel.ArmPose.ITEM;
				}
				super.prepareMobModel(e, limbSwing, limbSwingAmount, partialTick);
			}

			@Override
			public void setupAnim(TideCultist e, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
				super.setupAnim(e, limbSwing, limbSwingAmount, age, headYaw, headPitch);
				rightSleeve.copyFrom(rightArm);
				leftSleeve.copyFrom(leftArm);
				hat.copyFrom(head);
				jacket.copyFrom(body);
				rightPants.copyFrom(rightLeg);
				leftPants.copyFrom(leftLeg);
			}
		}
	}

	/** A Coral Guardian: the vanilla guardian body and laser in the coral-pink shell. */
	public static final class CoralGuardianRenderer extends GuardianRenderer {
		private static final ResourceLocation SKIN = ProjectHeroMod.id("textures/entity/coral_temple/coral_guardian.png");

		public CoralGuardianRenderer(EntityRendererProvider.Context ctx) {
			super(ctx);
		}

		@Override
		public ResourceLocation getTextureLocation(Guardian entity) {
			return SKIN;
		}
	}

	/** The Tide Priestess: slim arms, x1.25 (her SCALE attribute), posed from her action. */
	public static final class PriestessRenderer extends HumanoidMobRenderer<TidePriestess, PriestessRenderer.Model> {
		// v0.18.7 borrowed skins (The Skindex, shipped publicly like every other skin; the _glow layers are made from them):
		//   textures/entity/coral_temple/tide_priestess.png <- https://www.minecraftskins.com/skin/14001943/--sea-witch-sybil--/
		private static final ResourceLocation SKIN = ProjectHeroMod.id("textures/entity/coral_temple/tide_priestess.png");

		public PriestessRenderer(EntityRendererProvider.Context ctx) {
			super(ctx, new Model(ctx.bakeLayer(ModelLayers.PLAYER_SLIM)), 0.7f);
		}

		@Override
		public ResourceLocation getTextureLocation(TidePriestess entity) {
			return SKIN;
		}

		@Override
		protected void scale(TidePriestess entity, PoseStack pose, float partialTick) {
			pose.scale(0.9375f, 0.9375f, 0.9375f);
		}

		static final class Model extends PlayerModel<TidePriestess> {
			Model(ModelPart root) {
				super(root, true);
			}

			@Override
			public void prepareMobModel(TidePriestess e, float limbSwing, float limbSwingAmount, float partialTick) {
				rightArmPose = e.getMainHandItem().isEmpty() ? HumanoidModel.ArmPose.EMPTY : HumanoidModel.ArmPose.ITEM;
				leftArmPose = HumanoidModel.ArmPose.EMPTY;
				super.prepareMobModel(e, limbSwing, limbSwingAmount, partialTick);
			}

			@Override
			public void setupAnim(TidePriestess e, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
				byte action = e.action();
				this.crouching = action == TidePriestess.ACTION_HEAL;
				super.setupAnim(e, limbSwing, limbSwingAmount, age, headYaw, headPitch);
				float t = Mth.clamp((age - e.actionStartTick) / 8f, 0f, 1f);
				switch (action) {
					case TidePriestess.ACTION_JET -> {
						// both hands thrust forward, palms out
						rightArm.xRot = Mth.lerp(t, rightArm.xRot, -1.55f);
						leftArm.xRot = Mth.lerp(t, leftArm.xRot, -1.55f);
						rightArm.yRot = -0.15f;
						leftArm.yRot = 0.15f;
					}
					case TidePriestess.ACTION_WAVE -> {
						// arms sweep up over her head, then fling outwards as the wave breaks
						float up = Mth.clamp((age - e.actionStartTick) / 18f, 0f, 1f);
						rightArm.xRot = Mth.lerp(up, 0f, -2.9f);
						leftArm.xRot = Mth.lerp(up, 0f, -2.9f);
						rightArm.zRot = Mth.lerp(up, 0.3f, -0.2f);
						leftArm.zRot = Mth.lerp(up, -0.3f, 0.2f);
						if (age - e.actionStartTick > 20) {
							rightArm.xRot = -0.4f;
							leftArm.xRot = -0.4f;
							rightArm.zRot = 1.2f;
							leftArm.zRot = -1.2f;
						}
					}
					case TidePriestess.ACTION_CAGE -> {
						// the left hand points at the victim, fingers curling
						leftArm.xRot = Mth.lerp(t, leftArm.xRot, -1.7f);
						leftArm.yRot = 0.3f;
						rightArm.xRot = -0.5f;
					}
					case TidePriestess.ACTION_HEAL -> {
						// kneeling, both arms raised to the shrines
						rightArm.xRot = Mth.lerp(t, rightArm.xRot, -2.5f);
						leftArm.xRot = Mth.lerp(t, leftArm.xRot, -2.5f);
						rightArm.zRot = 0.5f + Mth.sin(age * 0.2f) * 0.08f;
						leftArm.zRot = -0.5f - Mth.sin(age * 0.2f) * 0.08f;
						head.xRot = -0.45f;
					}
					case TidePriestess.ACTION_SUMMON -> {
						rightArm.zRot = Mth.lerp(t, 0f, 1.4f);
						leftArm.zRot = Mth.lerp(t, 0f, -1.4f);
						rightArm.xRot = -0.2f;
						leftArm.xRot = -0.2f;
					}
					default -> {
					}
				}
				rightSleeve.copyFrom(rightArm);
				leftSleeve.copyFrom(leftArm);
				hat.copyFrom(head);
				jacket.copyFrom(body);
				rightPants.copyFrom(rightLeg);
				leftPants.copyFrom(leftLeg);
			}
		}
	}
}
