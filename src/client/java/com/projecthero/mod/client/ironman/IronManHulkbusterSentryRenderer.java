package com.projecthero.mod.client.ironman;

import com.projecthero.mod.ironman.entity.IronManEntityTypes;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.world.entity.EntityType;

import software.bernie.geckolib.animatable.GeoReplacedEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.renderer.GeoReplacedEntityRenderer;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * v0.16.1: a Mark 8 standing in Sentry Mode is drawn as the Hulkbuster body (not the armour on a stand): back panels open
 * = {@code sentry_idle}, closing = {@code sentry_close}, otherwise flying / walking / idle like the worn body.
 */
public class IronManHulkbusterSentryRenderer extends GeoReplacedEntityRenderer<IronManSentryEntity, IronManHulkbusterSentryRenderer.Body>
		implements HulkbusterPartRender.View {
	public IronManHulkbusterSentryRenderer(EntityRendererProvider.Context context) {
		super(context, new IronManHulkbusterModel<>(), Body.INSTANCE);
		this.shadowRadius = 1.0f;
		// v0.17.7 (user): the empty suit stands unpowered -- its eyes / reactor are dark, lit only while someone climbs in or out
		addRenderLayer(new com.projecthero.mod.client.ironman.hulkbuster1.HulkbusterMesh.Lights<>(this) {
			@Override
			public void render(com.mojang.blaze3d.vertex.PoseStack poseStack, Body animatable, software.bernie.geckolib.cache.object.BakedGeoModel model,
					net.minecraft.client.renderer.RenderType renderType, net.minecraft.client.renderer.MultiBufferSource bufferSource,
					com.mojang.blaze3d.vertex.VertexConsumer buffer, float partialTick, int packedLight, int packedOverlay) {
				IronManSentryEntity e = IronManHulkbusterSentryRenderer.this.currentEntity;
				if (e != null && e.isOpen()) { // lit only while the back is open (someone climbing in or out)
					super.render(poseStack, animatable, model, renderType, bufferSource, buffer, partialTick, packedLight, packedOverlay);
				} else if (HulkbusterDisplay.poweredDoll(e)) {
					// v0.17.7 (user: "Hukbuster paper doll is missing the glowing eyes and chest reactor"): the HUD doll is the WORN suit --
					// powered, eyes and reactor lit; a destroyed head flickers, a destroyed torso sputters
					int mask = HulkbusterPartRender.glowMask;
					if (mask == 0) {
						return;
					}
					if (mask != HulkbusterPartRender.ALL) {
						HulkbusterPartRender.hideOutside(model, mask);
					}
					super.render(poseStack, animatable, model, renderType, bufferSource, buffer, partialTick, packedLight, packedOverlay);
					if (mask != HulkbusterPartRender.ALL) {
						HulkbusterPartRender.showTier(model, partTiers, visible, 0);
					}
				} else {
					off(poseStack, animatable, model, bufferSource, partialTick, packedLight, packedOverlay);
				}
			}
		});
		addRenderLayer(new HulkbusterPartRender.Layer<>(this, this)); // v0.16.7 (user): each part at its own damage
	}

	private int[] partTiers;
	private int visible = HulkbusterPartRender.ALL;
	private final org.joml.Matrix4f origin = new org.joml.Matrix4f();
	/** v0.18.11: the chest as drawn, for the sockets of lost limbs. */
	private org.joml.Matrix4f chestAt;

	@Override
	public int[] partTiers() {
		return partTiers;
	}

	@Override
	public int visibleParts() {
		return visible; // v0.17.7: an ejected part is not on the standing suit either
	}

	@Override
	public void render(IronManSentryEntity entity, float entityYaw, float partialTick, com.mojang.blaze3d.vertex.PoseStack poseStack,
			net.minecraft.client.renderer.MultiBufferSource bufferSource, int packedLight) {
		origin.set(poseStack.last().pose());
		chestAt = null;
		super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
		if (chestAt != null) {
			com.projecthero.mod.client.ironman.hulkbuster1.HulkbusterSocket.sockets(chestAt, com.projecthero.mod.ironman.HulkbusterParts.missingPieces(entity.stack(1)),
					bufferSource, packedLight, entity.tickCount + partialTick, held(entity));
		}
	}

	/** 1 = its hip jet holds it up on one leg (not the HUD doll, not a wreck). */
	private static float held(IronManSentryEntity s) {
		return s.wrecked() || HulkbusterDisplay.poweredDoll(s) ? 0f : 1f;
	}

	/** v0.18.12: every box of a bone in one go. */
	@Override
	public void renderCubesOfBone(com.mojang.blaze3d.vertex.PoseStack poseStack, software.bernie.geckolib.cache.object.GeoBone bone, com.mojang.blaze3d.vertex.VertexConsumer buffer, int packedLight, int packedOverlay, int colour) {
		if (!bone.isHidden()) {
			com.projecthero.mod.client.ironman.hulkbuster1.HulkbusterMesh.draw(poseStack, bone, buffer, packedLight, packedOverlay, colour);
		}
	}

	/** v0.16.7 (user) Veronica: where each part is (the Replacement Pod's plates fly there, sparks / smoke). */
	@Override
	public void renderRecursively(com.mojang.blaze3d.vertex.PoseStack poseStack, Body animatable,
			software.bernie.geckolib.cache.object.GeoBone bone, net.minecraft.client.renderer.RenderType renderType,
			net.minecraft.client.renderer.MultiBufferSource bufferSource, com.mojang.blaze3d.vertex.VertexConsumer buffer, boolean isReRender,
			float partialTick, int packedLight, int packedOverlay, int colour) {
		if (!isReRender && "chest".equals(bone.getName())) {
			chestAt = IronManHulkbusterRenderer.boneAt(poseStack, bone);
		}
		if (!isReRender && currentEntity != null) {
			int part = HulkbusterLocators.partSlotOf(bone);
			if (part >= 0) {
				HulkbusterLocators.capturePart(currentEntity, part, bone, poseStack, origin);
			}
		}
		super.renderRecursively(poseStack, animatable, bone, renderType, bufferSource, buffer, isReRender, partialTick, packedLight,
				packedOverlay, colour);
	}

	@Override
	public void preRender(com.mojang.blaze3d.vertex.PoseStack poseStack, Body animatable, software.bernie.geckolib.cache.object.BakedGeoModel model,
			net.minecraft.client.renderer.MultiBufferSource bufferSource, com.mojang.blaze3d.vertex.VertexConsumer buffer, boolean isReRender,
			float partialTick, int packedLight, int packedOverlay, int colour) {
		if (!isReRender) {
			for (software.bernie.geckolib.cache.object.GeoBone bone : model.topLevelBones()) {
				IronManHulkbusterRenderer.showAll(bone);
			}
			float[] eff = currentEntity == null ? null : HulkbusterVeronicaClient.damageOf(currentEntity);
			partTiers = eff == null ? null : HulkbusterPartRender.tiers(eff); // v0.18.11: each part its own damage
			net.minecraft.world.item.ItemStack chestStack = currentEntity == null ? net.minecraft.world.item.ItemStack.EMPTY : currentEntity.stack(1);
			HulkbusterPartRender.missing = com.projecthero.mod.ironman.HulkbusterParts.missingPieces(chestStack);
			HulkbusterPartRender.wrecked = com.projecthero.mod.ironman.HulkbusterParts.brokenPieces(chestStack) & ~HulkbusterPartRender.missing;
			// v0.17.7: the HUD doll's eyes / reactor follow its destroyed head / torso; any other body lights every part it lights
			HulkbusterPartRender.glowMask = HulkbusterDisplay.poweredDoll(currentEntity)
					? HulkbusterDisplay.glowParts(com.projecthero.mod.ironman.HulkbusterParts.brokenPieces(chestStack)
							| HulkbusterPartRender.missing, currentEntity.level().getGameTime(), partialTick)
					: HulkbusterPartRender.ALL;
			visible = HulkbusterPartRender.ALL; // v0.17.7 (user): destroyed parts stay on the suit
			if (partTiers != null) {
				HulkbusterPartRender.showTier(model, partTiers, visible, 0);
			}
		}
		super.preRender(poseStack, animatable, model, bufferSource, buffer, isReRender, partialTick, packedLight, packedOverlay, colour);
	}

	/**
	 * v0.16.7 (user) Hulkbuster fixes: face the sentry's own yaw. The sentry is a plain {@code Entity}, for which GeckoLib
	 * passes a body yaw of 0 -- so the body always faced south, and an owner stepping out "backwards" (along the suit's
	 * facing) came out of its FRONT whenever they had not been facing south.
	 */
	@Override
	protected void applyRotations(Body animatable, com.mojang.blaze3d.vertex.PoseStack poseStack, float ageInTicks, float rotationYaw,
			float partialTick, float nativeScale) {
		float yaw = currentEntity == null ? rotationYaw : currentEntity.getViewYRot(partialTick);
		super.applyRotations(animatable, poseStack, ageInTicks, yaw, partialTick, nativeScale);
		if (currentEntity != null) {
			com.projecthero.mod.client.ironman.hulkbuster1.HulkbusterSocket.lean(poseStack,
					com.projecthero.mod.ironman.HulkbusterParts.missingPieces(currentEntity.stack(1)), held(currentEntity));
		}
	}

	/** The sentry's animatable (one singleton, keyed per entity by GeckoLib). */
	public static final class Body implements GeoReplacedEntity {
		static final Body INSTANCE = new Body();
		private static final String P = "animation.hulkbuster_body.";
		private static final RawAnimation OPEN = RawAnimation.begin().thenLoop(P + "sentry_idle");
		private static final RawAnimation CLOSE = RawAnimation.begin().thenPlay(P + "sentry_close");
		private static final RawAnimation IDLE = RawAnimation.begin().thenLoop(P + "idle");
		private static final RawAnimation WALK = RawAnimation.begin().thenLoop(P + "walk");
		private static final RawAnimation HOVER = RawAnimation.begin().thenLoop(P + "jet_hover");
		/** v0.16.7 (user): a wrecked Hulkbuster staggers, drops to one knee and stays down, smoking. */
		private static final RawAnimation WRECKED = RawAnimation.begin().thenPlay(P + "wreck_collapse").thenLoop(P + "wrecked");
		private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

		@Override
		public EntityType<?> getReplacingEntityType() {
			return IronManEntityTypes.SENTRY;
		}

		@Override
		public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
			controllers.add(new AnimationController<>(this, "main", 4, this::main));
		}

		private PlayState main(AnimationState<Body> state) {
			if (!(state.getData(DataTickets.ENTITY) instanceof IronManSentryEntity s)) {
				return PlayState.STOP;
			}
			if (s.wrecked()) {
				return state.setAndContinue(WRECKED); // v0.16.7 (user): down on one knee until it reboots
			}
			if (s.isOpen()) {
				return state.setAndContinue(OPEN);
			}
			if (s.openProgress(state.getPartialTick()) > 0.02f) {
				return state.setAndContinue(CLOSE);
			}
			if (!s.onGround()) {
				return state.setAndContinue(HOVER);
			}
			if (s.getDeltaMovement().horizontalDistanceSqr() > 0.0004) {
				RawAnimation limp = IronManHulkbusterAnimatable.limp(HulkbusterVeronicaClient.damageOf(s));
				return state.setAndContinue(limp != null ? limp : WALK);
			}
			return state.setAndContinue(IDLE);
		}

		@Override
		public AnimatableInstanceCache getAnimatableInstanceCache() {
			return cache;
		}
	}
}
