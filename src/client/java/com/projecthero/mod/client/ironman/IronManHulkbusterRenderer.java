package com.projecthero.mod.client.ironman;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

import software.bernie.geckolib.renderer.GeoReplacedEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/**
 * v0.16.1: draws the Hulkbuster body ({@link IronManHulkbusterAnimatable}) in place of a player wearing the full Mark 8
 * -- so the vanilla body, the armour pieces, the cape and held items are all replaced, like the Hulk. Called from
 * {@code PlayerRendererHulkbusterMixin}. GeckoLib scales a replaced entity by its scale attribute (the Mark 8's 1.45x);
 * the body is modelled at its true size (v0.16.7: a Steve player model x1.5, 3 blocks at model scale 1), so that scale is divided back out here.
 * The glowmask (eyes, reactor, palms, thrusters) is drawn full-bright by the auto-glow layer.
 */
public class IronManHulkbusterRenderer extends GeoReplacedEntityRenderer<AbstractClientPlayer, IronManHulkbusterAnimatable>
		implements HulkbusterPartRender.View {
	private static IronManHulkbusterRenderer instance;

	public IronManHulkbusterRenderer(EntityRendererProvider.Context context) {
		super(context, new IronManHulkbusterModel<>(), IronManHulkbusterAnimatable.INSTANCE);
		this.shadowRadius = 1.0f;
		addRenderLayer(new AutoGlowingGeoLayer<>(this) {
			@Override
			public void render(PoseStack poseStack, IronManHulkbusterAnimatable animatable, software.bernie.geckolib.cache.object.BakedGeoModel model,
					net.minecraft.client.renderer.RenderType renderType, MultiBufferSource bufferSource,
					com.mojang.blaze3d.vertex.VertexConsumer buffer, float partialTick, int packedLight, int packedOverlay) {
				// v0.17.7 (user): the lights stay dark while the plates build on, then flicker on as the faceplate shuts
				if (plates == null || HulkbusterBuildClient.lights(plates)) {
					super.render(poseStack, animatable, model, renderType, bufferSource, buffer, partialTick, packedLight, packedOverlay);
				}
			}
		});
		addRenderLayer(new HulkbusterPartRender.Layer<>(this, this)); // v0.16.7 (user): each part at its own damage
		pilotWide = new net.minecraft.client.model.PlayerModel<>(context.bakeLayer(net.minecraft.client.model.geom.ModelLayers.PLAYER), false);
		pilotSlim = new net.minecraft.client.model.PlayerModel<>(context.bakeLayer(net.minecraft.client.model.geom.ModelLayers.PLAYER_SLIM), true);
	}

	/** v0.17.7 (user-approved moveset): the pilot's own arms / head, drawn in the gap an ejected part leaves. */
	private final net.minecraft.client.model.PlayerModel<AbstractClientPlayer> pilotWide, pilotSlim;
	/** This frame's ejected parts (worn body only) and where the pilot limbs go (captured bone frames; null = not this frame). */
	private int gone;
	/** This frame is the first-person view (no pilot head: the camera is in it). */
	private boolean fpFrame;
	private final com.mojang.blaze3d.vertex.PoseStack.Pose[] pilotAt = new com.mojang.blaze3d.vertex.PoseStack.Pose[3];
	private static final int PILOT_HEAD = 0, PILOT_RARM = 1, PILOT_LARM = 2;

	/**
	 * v0.17.7 (user: "make each face of the armour come and build itself onto the armour 1 by one"): this frame's Veronica plate
	 * build, or null. While it is set every bone is drawn face by face ({@link HulkbusterBuildClient#renderBone}).
	 */
	private HulkbusterBuildClient.Frame plates;

	@Override
	public void renderCubesOfBone(PoseStack poseStack, software.bernie.geckolib.cache.object.GeoBone bone,
			com.mojang.blaze3d.vertex.VertexConsumer buffer, int packedLight, int packedOverlay, int colour) {
		if (plates == null || bone.isHidden()) {
			if (currentEntity != null && IronManFoldingHelmetClient.big(poseStack, bone, currentEntity, frameTick, buffer, packedLight, packedOverlay, colour)) {
				return; // v0.18.11 (user): its helmet folds back behind the neck
			}
			super.renderCubesOfBone(poseStack, bone, buffer, packedLight, packedOverlay, colour);
			return;
		}
		HulkbusterBuildClient.renderBone(plates, poseStack, bone, buffer, packedLight, packedOverlay, colour);
	}

	/** v0.16.7 (user) Veronica: this frame's per-part tiers / the parts there at all (the mid-air build). */
	private int[] partTiers;
	private int visibleParts = HulkbusterPartRender.ALL;
	/** v0.16.7 (user): parts the next draw must leave out (the first-person build view: the head / torso plates only fly by). */
	public static int hideNext;

	@Override
	public int[] partTiers() {
		return partTiers;
	}

	@Override
	public int visibleParts() {
		return visibleParts;
	}

	public static void rebuild(EntityRendererProvider.Context context) {
		instance = new IronManHulkbusterRenderer(context);
	}

	public static IronManHulkbusterRenderer get() {
		return instance;
	}

	/** v0.16.7 (user): the pose at the player's render origin, for {@link HulkbusterLocators} (render thread). */
	private final org.joml.Matrix4f origin = new org.joml.Matrix4f();
	private float frameTick;

	/** Render {@code player} as the Hulkbuster at model scale 1 (undoing the scale attribute GeckoLib applies). */
	public void renderBody(AbstractClientPlayer player, float entityYaw, float partialTick, PoseStack poseStack, MultiBufferSource buffer,
			int packedLight) {
		float s = Math.max(0.01f, player.getScale());
		origin.set(poseStack.last().pose());
		frameTick = partialTick;
		poseStack.pushPose();
		flightTilt(player, partialTick, poseStack);
		poseStack.scale(1f / s, 1f / s, 1f / s);
		java.util.Arrays.fill(pilotAt, null);
		try {
			render(player, entityYaw, partialTick, poseStack, buffer, packedLight);
			renderPilot(player, buffer, packedLight);
		} finally {
			poseStack.popPose();
			plates = null;
		}
	}

	/**
	 * v0.17.7 (user: "Give the mark 3s improved flight to every iron man armour please"): the shared flight look on the Hulkbuster body
	 * -- the hover bob, the bank into turns / slides and the forward lean ({@code IronManFlightPose#bootsBob} / {@code #bootsRoll},
	 * {@code FlightPoseHelper#lean}; tuned shallow for its weight by {@code Mk3FlightLook#tuning}), turned about its hips in the body's
	 * own frame, before the GeckoLib render. The locators are captured relative to {@link #origin} (set before this), so the thruster
	 * VFX follow the tilted body. The limbs go on as offsets over its hover clip ({@code IronManHulkbusterModel}).
	 */
	private static void flightTilt(AbstractClientPlayer player, float partialTick, PoseStack poseStack) {
		float lean = com.projecthero.mod.client.FlightPoseHelper.lean(player, partialTick);
		float roll = IronManFlightPose.bootsRoll(player, partialTick);
		float bob = IronManFlightPose.bootsBob(player, partialTick);
		if (Math.abs(lean) < 0.05f && Math.abs(roll) < 0.05f && Math.abs(bob) < 1.0e-4f) {
			return;
		}
		float yaw = net.minecraft.util.Mth.rotLerp(partialTick, player.yBodyRotO, player.yBodyRot);
		float pivot = HIP_HEIGHT * player.getScale();
		poseStack.translate(0f, bob + pivot, 0f);
		poseStack.mulPose(com.mojang.math.Axis.YP.rotationDegrees(180f - yaw));
		poseStack.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(-roll));
		poseStack.mulPose(com.mojang.math.Axis.XP.rotationDegrees(-lean));
		poseStack.mulPose(com.mojang.math.Axis.YP.rotationDegrees(yaw - 180f));
		poseStack.translate(0f, -pivot, 0f);
	}

	/**
	 * v0.17.7 (user-approved moveset): "the pilot's own arm shows in the gap" -- the pilot's skin arm (sleeve too) hanging from the
	 * ejected arm's shoulder socket, following that arm's clip; the pilot's head under a lost helmet. Drawn after the body (its own
	 * render type, so the body's buffer is never interrupted), from the bone frames captured during the render.
	 */
	private void renderPilot(AbstractClientPlayer player, MultiBufferSource buffer, int light) {
		if (pilotAt[0] == null && pilotAt[1] == null && pilotAt[2] == null) {
			return;
		}
		net.minecraft.client.resources.PlayerSkin skin = player.getSkin();
		net.minecraft.client.model.PlayerModel<AbstractClientPlayer> m = skin.model() == net.minecraft.client.resources.PlayerSkin.Model.SLIM ? pilotSlim
				: pilotWide;
		com.mojang.blaze3d.vertex.VertexConsumer vc = buffer.getBuffer(net.minecraft.client.renderer.RenderType.entityTranslucent(skin.texture()));
		int overlay = net.minecraft.client.renderer.entity.LivingEntityRenderer.getOverlayCoords(player, 0f);
		for (int i = 0; i < 3; i++) {
			com.mojang.blaze3d.vertex.PoseStack.Pose at = pilotAt[i];
			if (at == null) {
				continue;
			}
			PoseStack ps = new PoseStack();
			ps.last().pose().set(at.pose());
			ps.last().normal().set(at.normal());
			ps.scale(-1f, -1f, 1f); // model space: y down, x mirrored (as LivingEntityRenderer does)
			if (i == PILOT_HEAD) {
				ps.scale(0.9375f, 0.9375f, 0.9375f); // v0.18.11: a player's own size, the neck where the build seats it (PILOT_LIFT)
			}
			net.minecraft.client.model.geom.ModelPart[] parts = i == PILOT_HEAD ? new net.minecraft.client.model.geom.ModelPart[] { m.head, m.hat }
					: i == PILOT_RARM ? new net.minecraft.client.model.geom.ModelPart[] { m.rightArm, m.rightSleeve }
					: new net.minecraft.client.model.geom.ModelPart[] { m.leftArm, m.leftSleeve };
			for (net.minecraft.client.model.geom.ModelPart part : parts) {
				part.setPos(i == PILOT_RARM ? -3.5f : i == PILOT_LARM ? 3.5f : 0f, i == PILOT_HEAD ? -0.73f : 2f, 0f); // hanging out of the socket, clear of the chest plates
				part.setRotation(0f, 0f, 0f);
				part.visible = part != m.hat || IronManFoldingHelmetClient.hairFree(player);
				part.render(ps, vc, light, overlay);
			}
		}
	}

	/** The Hulkbuster's hips over its feet at scale 1 (blocks): the body turns about them flying. */
	private static final float HIP_HEIGHT = 1.0f;

	/** The baked model is shared with the Rocket Fist / first-person arms, which hide bones: show everything again. */
	@Override
	public void preRender(PoseStack poseStack, IronManHulkbusterAnimatable animatable, software.bernie.geckolib.cache.object.BakedGeoModel model,
			MultiBufferSource bufferSource, com.mojang.blaze3d.vertex.VertexConsumer buffer, boolean isReRender, float partialTick,
			int packedLight, int packedOverlay, int colour) {
		if (!isReRender) {
			for (software.bernie.geckolib.cache.object.GeoBone bone : model.topLevelBones()) {
				showAll(bone);
			}
			// v0.16.7 (user) Veronica: broken / damaged parts are drawn by the part layer; a build shows what has arrived
			partTiers = null;
			visibleParts = HulkbusterPartRender.ALL;
			plates = null;
			if (currentEntity != null) {
				gone = 0;
				HulkbusterPartRender.wrecked = 0;
				HulkbusterPartRender.missing = 0;
				if (IronManHulkbusterAnimatable.active(currentEntity)) {
					float[] eff = com.projecthero.mod.ironman.HulkbusterParts.of(currentEntity);
					// v0.17.7 (user): the whole suit wears its overall integrity (like the other suits); destroyed pieces wrecked, ejected ones gone
					float whole = 1f - com.projecthero.mod.ironman.HulkbusterParts.integrityFraction(currentEntity);
					partTiers = HulkbusterPartRender.tiers(new float[] { whole, whole, whole, whole, whole, whole });
					net.minecraft.world.item.ItemStack chestStack = currentEntity.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST);
					int missingPieces = com.projecthero.mod.ironman.HulkbusterParts.missingPieces(chestStack);
					int wreckedPieces = com.projecthero.mod.ironman.HulkbusterParts.brokenPieces(chestStack) & ~missingPieces;
					// v0.17.7 (user-approved moveset): an ejected part is not there at all (the debris has it) -- unless its replacement
					// is building on right now, plate by plate from the pod
					gone = 0; // v0.17.7 (user): a destroyed part stays on, drawn at its worst damage tier
					plates = HulkbusterBuildClient.beginPart(currentEntity, partialTick, origin);
					if (plates != null) {
						// the replacement piece builds on (drawn by the plates path)
						missingPieces &= ~(1 << plates.part);
						wreckedPieces &= ~(1 << plates.part);
					}
					HulkbusterPartRender.wrecked = wreckedPieces;
					HulkbusterPartRender.missing = missingPieces;
					visibleParts &= ~gone;
				} else {
					plates = HulkbusterBuildClient.begin(currentEntity, partialTick, origin);
				}
			}
			if (plates != null) {
				plates.fpHide = hideNext; // first person: the head / torso plates are only seen flying in
			}
			if (plates == null || plates.part >= 0) {
				visibleParts &= ~hideNext;
			}
			fpFrame = hideNext != 0;
			hideNext = 0;
			if (partTiers != null || visibleParts != HulkbusterPartRender.ALL) {
				HulkbusterPartRender.showTier(model, partTiers == null ? new int[6] : partTiers, visibleParts, 0);
			}
		}
		super.preRender(poseStack, animatable, model, bufferSource, buffer, isReRender, partialTick, packedLight, packedOverlay, colour);
	}

	/** v0.16.7 (user): record the jet / palm / reactor locators for the flight and unibeam VFX (no fx geometry any more). */
	@Override
	public void renderRecursively(PoseStack poseStack, IronManHulkbusterAnimatable animatable,
			software.bernie.geckolib.cache.object.GeoBone bone, net.minecraft.client.renderer.RenderType renderType,
			MultiBufferSource bufferSource, com.mojang.blaze3d.vertex.VertexConsumer buffer, boolean isReRender, float partialTick,
			int packedLight, int packedOverlay, int colour) {
		if (!isReRender && currentEntity != null) {
			int slot = HulkbusterLocators.slotOf(bone);
			if (slot >= 0) {
				HulkbusterLocators.capture(currentEntity, slot, bone, poseStack, origin, frameTick);
			}
			if ("chest".equals(bone.getName())) {
				HulkbusterLocators.captureBack(currentEntity, bone, poseStack, origin); // v0.17.7: the shoulder-blade thrusters
			}
			int part = HulkbusterLocators.partSlotOf(bone);
			if (part >= 0) {
				HulkbusterLocators.capturePart(currentEntity, part, bone, poseStack, origin);
			}
			int pilot = switch (bone.getName()) {
				case "head" -> !fpFrame && ((gone & (1 << com.projecthero.mod.ironman.HulkbusterParts.HEAD)) != 0
						|| plates == null && IronManFoldingHelmetClient.bares(currentEntity, frameTick)) ? PILOT_HEAD : -1;
				case "arm_r" -> (gone & (1 << com.projecthero.mod.ironman.HulkbusterParts.RARM)) != 0 ? PILOT_RARM : -1;
				case "arm_l" -> (gone & (1 << com.projecthero.mod.ironman.HulkbusterParts.LARM)) != 0 ? PILOT_LARM : -1;
				default -> -1;
			};
			if (pilot >= 0) {
				poseStack.pushPose();
				software.bernie.geckolib.util.RenderUtil.translateMatrixToBone(poseStack, bone);
				software.bernie.geckolib.util.RenderUtil.translateToPivotPoint(poseStack, bone);
				software.bernie.geckolib.util.RenderUtil.rotateMatrixAroundBone(poseStack, bone);
				pilotAt[pilot] = poseStack.last().copy();
				poseStack.popPose();
			}
		}
		IronManFoldingHelmetClient.bigGlow = isReRender && !HulkbusterPartRender.plating; // v0.18.11: a second pass that is not a damage tier's
		super.renderRecursively(poseStack, animatable, bone, renderType, bufferSource, buffer, isReRender, partialTick, packedLight,
				packedOverlay, colour);
	}

	static void showAll(software.bernie.geckolib.cache.object.GeoBone bone) {
		bone.setHidden(false);
		bone.setChildrenHidden(false);
		for (software.bernie.geckolib.cache.object.GeoBone child : bone.getChildBones()) {
			showAll(child);
		}
	}

	@Override
	public boolean shouldShowName(AbstractClientPlayer player) {
		Minecraft mc = Minecraft.getInstance();
		return Minecraft.renderNames() && player != mc.getCameraEntity() && mc.player != null && !player.isInvisibleTo(mc.player)
				&& !player.isVehicle();
	}
}
