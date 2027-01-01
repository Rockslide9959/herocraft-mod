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
		addRenderLayer(new com.projecthero.mod.client.ironman.hulkbuster1.HulkbusterMesh.Lights<>(this));
		pilotWide = new net.minecraft.client.model.PlayerModel<>(context.bakeLayer(net.minecraft.client.model.geom.ModelLayers.PLAYER), false);
		pilotSlim = new net.minecraft.client.model.PlayerModel<>(context.bakeLayer(net.minecraft.client.model.geom.ModelLayers.PLAYER_SLIM), true);
		addRenderLayer(new HulkbusterPartRender.Layer<>(this, this)); // v0.16.7 (user): each part at its own damage
		addRenderLayer(new com.projecthero.mod.client.omnitrix.alien.UpgradeSuitClient.HulkbusterLayer<>(this, () -> currentEntity)); // v0.18.11: Ben 10's Upgrade in it
	}

	private final net.minecraft.client.model.PlayerModel<AbstractClientPlayer> pilotWide, pilotSlim;
	/** Drawn for first person (the head hidden)? */
	private boolean fpFrame;
	/** The head bone's frame while its helmet is folded back, or null. */
	private com.mojang.blaze3d.vertex.PoseStack.Pose pilotHeadAt;
	/** v0.18.12: the head bone as drawn while its dome is folding, or null. */
	private org.joml.Matrix4f foldAt;
	/** Where the pilot's neck stands in the collar (model px), as the suit-up seats them. */
	private static final float NECK_Y = 38.9f, NECK_Z = -1.35f;

	/** v0.18.11: the chest as drawn this frame: a lost limb leaves a closed socket on it ({@link com.projecthero.mod.client.ironman.hulkbuster1.HulkbusterSocket}), never the pilot. */
	private org.joml.Matrix4f chestAt;

	/**
	 * v0.17.7: this frame's replacement part building on, or null. While it is set every bone is drawn face by face ({@link HulkbusterBuildClient#renderBone}).
	 */
	private HulkbusterBuildClient.Frame plates;
	/** v0.18.11: the pod repairing the chest / helmet this frame, or null: while they are open those faces are the clip's. */
	private com.projecthero.mod.client.ironman.hulkbuster1.RepairRig.Job repair;

	@Override
	public void renderCubesOfBone(PoseStack poseStack, software.bernie.geckolib.cache.object.GeoBone bone,
			com.mojang.blaze3d.vertex.VertexConsumer buffer, int packedLight, int packedOverlay, int colour) {
		if (repair != null && !bone.isHidden()) {
			if (repair.owns(com.projecthero.mod.ironman.HulkbusterParts.HEAD) && "head".equals(bone.getName())) {
				return;
			}
			if (repair.owns(com.projecthero.mod.ironman.HulkbusterParts.TORSO) && bone.getName().endsWith("_front")) {
				return;
			}
		}
		if (plates == null || bone.isHidden()) {
			if (currentEntity != null && (repair == null || repair.t() < 0f) && IronManFoldingHelmetClient.big(bone, currentEntity, frameTick)) {
				return; // v0.18.11 (user): its helmet folds back behind the neck (drawn after the body)
			}
			if (!bone.isHidden()) {
				com.projecthero.mod.client.ironman.hulkbuster1.HulkbusterMesh.draw(poseStack, bone, buffer, packedLight, packedOverlay, colour);
			}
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
		com.projecthero.mod.client.ironman.hulkbuster1.HulkbusterMesh.clear();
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
		int lost = com.projecthero.mod.ironman.HulkbusterParts.missingPieces(player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST));
		float held = lost == 0 ? 0f : HulkbusterBuildClient.legGone(player, partialTick);
		if (held > 0f && player.onGround()) {
			float yaw = net.minecraft.util.Mth.rotLerp(partialTick, player.yBodyRotO, player.yBodyRot);
			poseStack.mulPose(com.mojang.math.Axis.YP.rotationDegrees(180f - yaw));
			com.projecthero.mod.client.ironman.hulkbuster1.HulkbusterSocket.lean(poseStack, lost, held);
			poseStack.mulPose(com.mojang.math.Axis.YP.rotationDegrees(yaw - 180f));
		}
		repair = com.projecthero.mod.client.ironman.hulkbuster1.RepairRig.on(player, partialTick);
		float rock = com.projecthero.mod.client.ironman.hulkbuster1.RepairRig.rock(repair);
		if (rock != 0f) {
			float yaw = net.minecraft.util.Mth.rotLerp(partialTick, player.yBodyRotO, player.yBodyRot);
			poseStack.mulPose(com.mojang.math.Axis.YP.rotationDegrees(180f - yaw));
			poseStack.mulPose(com.mojang.math.Axis.XP.rotationDegrees(-rock));
			poseStack.mulPose(com.mojang.math.Axis.YP.rotationDegrees(yaw - 180f));
		}
		poseStack.scale(1f / s, 1f / s, 1f / s);
		chestAt = null;
		pilotHeadAt = null;
		foldAt = null;
		try {
			render(player, entityYaw, partialTick, poseStack, buffer, packedLight);
			if (chestAt != null && lost != 0) {
				com.projecthero.mod.client.ironman.hulkbuster1.HulkbusterSocket.sockets(chestAt, lost, buffer, packedLight, player.tickCount + partialTick, held);
			}
			if (plates != null && plates.plug != null) {
				com.projecthero.mod.client.ironman.hulkbuster1.HulkbusterSocket.plug(plates.plug, plates.part, buffer, packedLight);
			}
			if (foldAt != null && chestAt != null) {
				com.projecthero.mod.client.ironman.hulkbuster1.DomeFold.draw(foldAt, chestAt, IronManFoldingHelmetClient.fold(player, partialTick),
						(HulkbusterPartRender.wrecked & 1 << com.projecthero.mod.ironman.HulkbusterParts.HEAD) != 0 ? com.projecthero.mod.ironman.IronManDamageTiers.MAX_TIER
								: partTiers == null ? 0 : partTiers[com.projecthero.mod.ironman.HulkbusterParts.HEAD], buffer, packedLight);
			}
			renderPilotHead(player, buffer, packedLight);
			if (repair != null && chestAt != null) {
				com.projecthero.mod.client.ironman.hulkbuster1.RepairRig.afterBody(repair, chestAt, buffer, packedLight, partialTick);
			}
		} finally {
			poseStack.popPose();
			repair = null;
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

	/** v0.18.11 (user): the helmet folded back on H: the pilot's own head in the open neck, after the body, from the head bone's frame. Never during a swap. */
	private void renderPilotHead(AbstractClientPlayer player, MultiBufferSource buffer, int light) {
		if (pilotHeadAt == null) {
			return;
		}
		net.minecraft.client.resources.PlayerSkin skin = player.getSkin();
		var m = skin.model() == net.minecraft.client.resources.PlayerSkin.Model.SLIM ? pilotSlim : pilotWide;
		PoseStack ps = new PoseStack();
		ps.last().pose().set(pilotHeadAt.pose());
		ps.last().normal().set(pilotHeadAt.normal());
		ps.scale(-0.9375f, -0.9375f, 0.9375f); // model space: y down, x mirrored; a player's own size, the neck where the build seats it
		var vc = buffer.getBuffer(net.minecraft.client.renderer.RenderType.entityTranslucent(skin.texture()));
		for (net.minecraft.client.model.geom.ModelPart part : new net.minecraft.client.model.geom.ModelPart[] { m.head, m.hat }) {
			part.setPos(0f, 0f, 0f);
			part.setRotation(0f, 0f, 0f);
			part.visible = part != m.hat || IronManFoldingHelmetClient.hairFree(player);
			part.render(ps, vc, light, net.minecraft.client.renderer.entity.LivingEntityRenderer.getOverlayCoords(player, 0f));
		}
	}

	/** The Hulkbuster's hips over its feet at scale 1 (blocks): the body turns about them flying. */
	private static final float HIP_HEIGHT = 1.49f;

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
				HulkbusterPartRender.wrecked = 0;
				HulkbusterPartRender.missing = 0;
				if (IronManHulkbusterAnimatable.active(currentEntity)) {
					float[] eff = com.projecthero.mod.ironman.HulkbusterParts.of(currentEntity);
					// v0.18.11: every part shows its own damage; broken ones wrecked, ejected ones gone
					partTiers = HulkbusterPartRender.tiers(eff);
					net.minecraft.world.item.ItemStack chestStack = currentEntity.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST);
					int missingPieces = com.projecthero.mod.ironman.HulkbusterParts.missingPieces(chestStack);
					int wreckedPieces = com.projecthero.mod.ironman.HulkbusterParts.brokenPieces(chestStack) & ~missingPieces;
					// v0.17.7: a destroyed part stays on at its worst damage tier; an ejected one is not there (the debris has it) until its
					// replacement leaves the pod
					plates = HulkbusterBuildClient.beginPart(currentEntity, partialTick, origin);
					if (plates != null) {
						// the replacement piece builds on (drawn by the plates path)
						missingPieces &= ~(1 << plates.part);
						wreckedPieces &= ~(1 << plates.part);
					}
					HulkbusterPartRender.wrecked = wreckedPieces;
					HulkbusterPartRender.missing = missingPieces;
				}
			}
			visibleParts &= ~hideNext;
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
				chestAt = boneAt(poseStack, bone);
				HulkbusterLocators.captureBack(currentEntity, bone, poseStack, origin); // v0.17.7: the shoulder-blade thrusters
			}
			int part = HulkbusterLocators.partSlotOf(bone);
			if (part >= 0) {
				HulkbusterLocators.capturePart(currentEntity, part, bone, poseStack, origin);
			}
			if ("head".equals(bone.getName()) && !bone.isHidden() && !fpFrame && plates == null && (repair == null || repair.t() < 0f) && IronManFoldingHelmetClient.open(currentEntity, frameTick)) {
				foldAt = boneAt(poseStack, bone);
			}
			if ("head".equals(bone.getName()) && !fpFrame && plates == null && (repair == null || repair.t() < 0f) && IronManFoldingHelmetClient.bares(currentEntity, frameTick)) {
				poseStack.pushPose();
				poseStack.translate(0f, NECK_Y / 16f, NECK_Z / 16f);
				software.bernie.geckolib.util.RenderUtil.rotateMatrixAroundBone(poseStack, bone);
				pilotHeadAt = poseStack.last().copy();
				poseStack.popPose();
			}
		}
		IronManFoldingHelmetClient.bigGlow = isReRender && !HulkbusterPartRender.plating; // v0.18.11: a second pass that is not a damage tier's
		super.renderRecursively(poseStack, animatable, bone, renderType, bufferSource, buffer, isReRender, partialTick, packedLight,
				packedOverlay, colour);
	}

	/** {@code bone}'s space as it is about to be drawn (model blocks). */
	static org.joml.Matrix4f boneAt(PoseStack poseStack, software.bernie.geckolib.cache.object.GeoBone bone) {
		poseStack.pushPose();
		software.bernie.geckolib.util.RenderUtil.prepMatrixForBone(poseStack, bone);
		org.joml.Matrix4f at = new org.joml.Matrix4f(poseStack.last().pose());
		poseStack.popPose();
		return at;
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
