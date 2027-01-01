package com.projecthero.mod.client.render;

import java.util.List;

import com.projecthero.mod.armor.SuperheroArmorItem;
import com.projecthero.mod.hero.power.p15.InvisibilityLightHandlers;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;

import org.jetbrains.annotations.Nullable;

import software.bernie.geckolib.renderer.GeoArmorRenderer;

/**
 * The one in-world armour renderer for every superhero armour set. GeckoLib's own
 * {@code HumanoidArmorLayerMixin} calls into this (via the {@link SuperheroArmorRenderProvider}
 * installed on {@link SuperheroArmorItem}) instead of the vanilla armour model, for any equipped
 * {@link SuperheroArmorItem}.
 *
 * <p>Bone visibility per slot (HEAD -> {@code armorHead}; CHEST -> {@code armorBody} + both arms;
 * LEGS -> both legs; FEET -> both boots) and following the player's live pose (walk / crouch / jump /
 * swim / ride, plus the mod's flight pose applied to the base {@code HumanoidModel}) are handled by
 * {@link GeoArmorRenderer} itself, because the supplied geometry uses GeckoLib's default armour bone
 * names ({@code armorHead}, {@code armorBody}, {@code armorRightArm}/{@code Left},
 * {@code armorRightLeg}/{@code Left}, {@code armorRightBoot}/{@code Left}) -- see
 * {@link #applyBoneVisibilityBySlot} for the one place that stock behaviour is overridden.
 */
public class SuperheroArmorRenderer extends GeoArmorRenderer<SuperheroArmorItem> {
	/** v0.16.2: the black suit during Let It Take Over wears the monstrous host's look. */
	private static final net.minecraft.resources.ResourceLocation TAKEOVER_TEXTURE =
			com.projecthero.mod.ProjectHeroMod.id("textures/armor/symbiote_host.png");
	/**
	 * Every bone under the cubeless {@code armorHead} parent -- see {@link #setHelmetHidden}. This is
	 * the union across all suit geometries, not the bones of any one model: {@code helmet_brow} exists
	 * only on {@code mark_1}. Bones a given geo does not have are simply skipped ({@code getBone}
	 * returns an empty {@code Optional}), so one list serves every set.
	 */
	private static final List<String> HEAD_ARMOR_BONES = List.of(
			"helmet", "faceplate", "helmet_brow",
			// Max Steel's head layers
			"helmet_crown", "chin_guard", "head_shell");

	public SuperheroArmorRenderer() {
		super(new SuperheroArmorModel());
		// v0.14.21 round two: Iron Man eyes / arc reactor / palm repulsors glow (no-op for every other set)
		addRenderLayer(new com.projecthero.mod.client.ironman.IronManSuitGlowLayer(this));
		// v0.17.5: the Symbiote suit's sweeping sheen, pulsing veins and eye glow (no-op for every other set)
		addRenderLayer(new com.projecthero.mod.client.symbiote.SymbioteSuitFx.Layer(this));
		// v0.18.11: the light pouring out of a Power Ring while a Lantern suit forms (no-op for every other set)
		addRenderLayer(new com.projecthero.mod.client.greenlantern.GreenLanternSuitLight(this));
		// v0.18.11: Ben 10's Upgrade in an Iron Man suit (no-op for every other set)
		addRenderLayer(new com.projecthero.mod.client.omnitrix.alien.UpgradeSuitClient.ArmourLayer(this));
	}

	/**
	 * v0.14.21 round two: the Mark V's real gauntlet blades. {@code geo/mark_v.geo.json} carries {@code right_blade} /
	 * {@code left_blade} bones (pivot at the top of the blade); each frame they are shown and stretched along Y by the
	 * wearer's eased extension ({@link com.projecthero.mod.client.ironman.IronManBladeClient}), so they slide out of and
	 * back into the gauntlets over {@link com.projecthero.mod.ironman.IronManBladeLook#EXTEND_TICKS} ticks. Set here, after
	 * GeckoLib has applied the animation pose, so no clip can reset it.
	 */
	@Override
	public void renderRecursively(PoseStack poseStack, SuperheroArmorItem animatable, software.bernie.geckolib.cache.object.GeoBone bone,
			net.minecraft.client.renderer.RenderType renderType, net.minecraft.client.renderer.MultiBufferSource bufferSource,
			VertexConsumer buffer, boolean isReRender, float partialTick, int packedLight, int packedOverlay, int colour) {
		String name = bone.getName();
		if (bone.getParent() == null) {
			com.projecthero.mod.client.ironman.IronManPlates.base(poseStack.last().pose()); // v0.18.11: what a carried plate moves in
		}
		// v0.17.5: a suit's own back pack (Max Steel's flight pack with its wings, the strength power pack) mounts on the outer face of a
		// worn backpack instead of disappearing into it (the packs start at z 2.2; their wings and fins are children, so they follow)
		if (("flt_pack".equals(name) || "str_power_pack".equals(name)) && getCurrentEntity() instanceof Player bp) {
			float out = com.projecthero.mod.client.backpack.BackpackLayer.backClearance(bp, 2.0f);
			if (out > 0f) {
				poseStack.pushPose();
				try {
					poseStack.translate(0f, 0f, out / 16f);
					super.renderRecursively(poseStack, animatable, bone, renderType, bufferSource, buffer, isReRender, partialTick,
							packedLight, packedOverlay, colour);
				} finally {
					poseStack.popPose();
				}
				return;
			}
		}
		if ("right_blade".equals(name) || "left_blade".equals(name)) {
			float ext = getCurrentEntity() instanceof Player p
					? com.projecthero.mod.client.ironman.IronManBladeClient.extension(p, partialTick) : 0f;
			boolean show = com.projecthero.mod.ironman.IronManBladeLook.visible(ext);
			bone.setHidden(!show);
			if (!show) {
				return;
			}
			bone.setScaleY(com.projecthero.mod.ironman.IronManBladeLook.boneScale(ext));
		}
		// v0.17.5 round 2: the Symbiote suit's 3D extras (sym_* bones: raised chest / thighs, spine nodes) are no longer scaled in
		// during the suit-up (user: the player looked like they grew) -- their texels arrive with the goo like the rest of the suit
		// (SymbioteEmerge), and the shoulder caps are gone from the geo.
		// v0.17.5: the Lethal Protector suit's animated maw (lp_* bones: jaw, upper teeth, six tongue segments), posed every frame from
		// the wearer's synced state (SymbioteMouth); hidden until the suit has covered the head
		if (animatable instanceof com.projecthero.mod.symbiote.item.SymbioteHostArmorItem && name.startsWith("lp_")
				&& !com.projecthero.mod.client.symbiote.SymbioteMouth.applyBone(bone,
						getCurrentEntity() instanceof Player mp ? mp : null, partialTick)) {
			return;
		}
		// v0.17.7 round 2 (user: "use the head model exactly as how it is on the skin, only make it a thin strip like this when the
		// player lifts up the mask"): on the skin-tight suits the closed face is the helmet's own front faces (the skin's head + hat
		// layer); the thin faceplate is drawn only while H lifts it -- never on a stand, a sentry, a crate or a workbench
		boolean skinSuit = animatable instanceof com.projecthero.mod.ironman.item.IronManArmorItem sk
				&& com.projecthero.mod.client.ironman.IronManSkinSuits.skinTight(sk.armorSetId());
		if (skinSuit && "faceplate".equals(name) && !(getCurrentEntity() instanceof Player)) {
			return;
		}
		// v0.14.21 self-assembly + faceplate lift: per-bone offset from the synced suit clock, in the parent's space
		if (animatable instanceof com.projecthero.mod.ironman.item.IronManArmorItem && getCurrentEntity() instanceof Player ip
				&& getCurrentSlot() != null) {
			poseStack.pushPose();
			try {
				if (!com.projecthero.mod.client.ironman.IronManAssemblyClient.apply(poseStack, bone, ip, getCurrentSlot(), partialTick)) {
					return;
				}
				// v0.18.11 (user): Mk XI to XV fold the whole helmet away behind the neck (IronManFoldingHelmetClient)
				if (getCurrentSlot() == EquipmentSlot.HEAD && ("helmet".equals(name) || "faceplate".equals(name)) && this.body != null) {
					String set = ((com.projecthero.mod.ironman.item.IronManArmorItem) animatable).armorSetId();
					if (com.projecthero.mod.client.ironman.IronManFoldingHelmetClient.bone(poseStack, bone, this.body, ip, set, partialTick, buffer,
							packedLight, packedOverlay, colour)) {
						return;
					}
					colour = com.projecthero.mod.client.ironman.IronManFoldingHelmetClient.glowTint(ip, set, partialTick, colour);
				}
				boolean plateUp = skinSuit && !com.projecthero.mod.client.ironman.IronManFoldingHelmetClient.wears(ip) && com.projecthero.mod.client.ironman.IronManSkinSuits.plateLifted(ip, partialTick);
				if (skinSuit && "faceplate".equals(name) && !plateUp) {
					return; // closed: the helmet's own front faces are the face (apply above still ran: snap sparks + click)
				}
				// v0.15.4: the Mark 7 bracelet wrap-on; v0.15.15 (user): drawn with its back panels open like doors, front whole
				backDoorDeg = com.projecthero.mod.client.ironman.IronManBraceletClient.splitDeg;
				frontDoors = backDoorDeg > 0f; // v0.15.15 (user): the Mark 7 opens at the FRONT and closes round the wearer
				com.projecthero.mod.client.ironman.IronManBraceletClient.splitDeg = 0f;
				// the H faceplate is up: drop the helmet's front faces so the wearer's face shows (shell + brow stay on)
				// (skin-tight suits: for exactly as long as the thin plate is drawn, so the two never show together -- no z-fighting)
				skipNorthFaces = "helmet".equals(name) && getCurrentSlot() == EquipmentSlot.HEAD
						&& (plateUp || com.projecthero.mod.client.ironman.IronManAssemblyClient.helmetFrontHidden(ip, partialTick)
								&& !com.projecthero.mod.client.ironman.IronManFoldingHelmetClient.wears(ip));
				super.renderRecursively(poseStack, animatable, bone, renderType, bufferSource, buffer, isReRender, partialTick,
						packedLight, packedOverlay, colour);
			} finally {
				skipNorthFaces = false;
				backDoorDeg = 0f;
				frontDoors = false;
				poseStack.popPose();
			}
			return;
		}
		// v0.17.2 (user): a piece on the Stark Workbench being fabricated -- its faces fly in plate by plate (per quad, in
		// createVerticesOfQuad); only the bone name is noted here
		if (com.projecthero.mod.client.render.workbench.WorkbenchBuildFx.active()
				&& animatable instanceof com.projecthero.mod.ironman.item.IronManArmorItem && !(getCurrentEntity() instanceof Player)) {
			com.projecthero.mod.client.render.workbench.WorkbenchBuildFx.bone = name;
			super.renderRecursively(poseStack, animatable, bone, renderType, bufferSource, buffer, isReRender, partialTick,
					packedLight, packedOverlay, colour);
			return;
		}
		// v0.18.11 (user, from the film): a Sentry Mode suit opens at the FRONT, plate by plate (SentryFrontPlates)
		if (com.projecthero.mod.client.ironman.SentryFrontPlates.active()
				&& animatable instanceof com.projecthero.mod.ironman.item.IronManArmorItem && !(getCurrentEntity() instanceof Player)) {
			frontPlates = true;
			try {
				super.renderRecursively(poseStack, animatable, bone, renderType, bufferSource, buffer, isReRender, partialTick,
						packedLight, packedOverlay, colour);
			} finally {
				frontPlates = false;
			}
			return;
		}
		// v0.15.9 Sentry Mode: the standing suit opens up at the back. v0.15.15 (user): only the BACK opens -- every bone
		// with geometry (bar the faceplate) keeps its front half whole and its back half swings open as two panels hinged
		// at the sides, like doors (IronManSentryClient#openDeg / #doorClip)
		float sentryDeg = com.projecthero.mod.client.ironman.IronManSentryClient.openDegFor(getCurrentSlot()); // v0.17.7: per piece
		if (sentryDeg > 0.01f && animatable instanceof com.projecthero.mod.ironman.item.IronManArmorItem
				&& !(getCurrentEntity() instanceof Player)) {
			backDoorDeg = "faceplate".equals(name) ? 0.02f : sentryDeg; // the faceplate stays shut, but lined dark inside
			liningPlate = "faceplate".equals(name);
			try {
				super.renderRecursively(poseStack, animatable, bone, renderType, bufferSource, buffer, isReRender, partialTick,
						packedLight, packedOverlay, colour);
			} finally {
				backDoorDeg = 0f;
				liningPlate = false;
			}
			return;
		}
		// v0.14.28: the send-home suit standing in front of its owner builds itself with the same base-halves visual
		float standP = com.projecthero.mod.client.ironman.IronManSuitReveal.standBuild;
		if (standP >= 0f && standP < 1f && animatable instanceof com.projecthero.mod.ironman.item.IronManArmorItem
				&& !(getCurrentEntity() instanceof Player)) {
			poseStack.pushPose();
			try {
				if (com.projecthero.mod.client.ironman.IronManAssemblyClient.applyBuild(poseStack, bone, standP)) {
					super.renderRecursively(poseStack, animatable, bone, renderType, bufferSource, buffer, isReRender,
							partialTick, packedLight, packedOverlay, colour);
				}
			} finally {
				poseStack.popPose();
			}
			return;
		}
		super.renderRecursively(poseStack, animatable, bone, renderType, bufferSource, buffer, isReRender, partialTick,
				packedLight, packedOverlay, colour);
	}

	/** v0.14.21: set while drawing the {@code helmet} bone with the faceplate raised (see {@link #renderRecursively}). */
	private boolean skipNorthFaces;

	/** v0.15.4: this bone's half-shell opening (degrees) during the Mark 7 bracelet wrap-on; 0 = drawn whole. */
	private float braceletSplit;

	/** v0.15.15: a Sentry Mode suit's back panels, swung open this far (degrees); 0 = drawn whole. */
	private float backDoorDeg;

	/** v0.18.11: drawing a Sentry Mode suit with its front plates off their seats ({@link com.projecthero.mod.client.ironman.SentryFrontPlates}). */
	private boolean frontPlates;

	/** v0.15.15: {@link #backDoorDeg} opens the FRONT panels instead (the Mark 7 wrap-on), the back staying whole. */
	private boolean frontDoors;

	/**
	 * v0.15.4: during the Mark 7 bracelet wrap-on a body bone is drawn as two half-shells -- its own boxes clipped at the
	 * centre line, each half swung open on a hinge at its back corner ({@link com.projecthero.mod.client.ironman.IronManBraceletClient}).
	 * Same transforms as GeckoLib's own {@code renderCube}; nothing is added to the model.
	 */
	/**
	 * v0.17.5 (user: "if the players model is a thin arm player model make their symbiote form also have thin arms"): set while the
	 * Normal host's suit draws an arm bone for a wearer with slim (3 px) arms -- {@link #renderCube} then narrows each arm box by one
	 * pixel on its outer side, keeping the inner edge (where vanilla's slim arm keeps it too) and every texel: the 4 px wide faces are
	 * squeezed into 3 px instead of cropped, so every texture the suit draws with (the colour bake, the suit-up spread, the rim, the FX
	 * passes) lines up unchanged.
	 */
	private boolean slimArmCubes;

	/** v0.18.11: drawing a bone through {@link com.projecthero.mod.client.ironman.IronManPlates}. */
	private boolean plates;

	private boolean slimSymbioteArm(software.bernie.geckolib.cache.object.GeoBone bone) {
		// v0.17.7: Thor's Armour too -- its arms are mostly see-through now (the wearer's own arm shows between the shoulder plate and
		// the bracer), so on a slim player the 4 px shell would float a pixel off the 3 px arm
		// v0.17.7 (user): and the Iron Man suits drawn skin-tight from PlanetMinecraft skins (IronManSkinSuits) -- one wide texture,
		// squeezed onto a slim wearer's arms
		if (!(getAnimatable() instanceof com.projecthero.mod.symbiote.item.SymbioteHostArmorItem
				|| getAnimatable() instanceof com.projecthero.mod.thorarmor.ThorArmorItem
				|| getAnimatable() instanceof com.projecthero.mod.ironman.item.IronManArmorItem im
						&& com.projecthero.mod.client.ironman.IronManSkinSuits.skinTight(im.armorSetId()))) {
			return false;
		}
		String n = bone.getName();
		return ("armorRightArm".equals(n) || "armorLeftArm".equals(n))
				&& getCurrentEntity() instanceof net.minecraft.client.player.AbstractClientPlayer cp
				&& cp.getSkin().model() == net.minecraft.client.resources.PlayerSkin.Model.SLIM;
	}

	@Override
	public void renderCube(PoseStack poseStack, software.bernie.geckolib.cache.object.GeoCube cube, VertexConsumer buffer, int packedLight,
			int packedOverlay, int colour) {
		if (com.projecthero.mod.client.ironman.IronManPlates.active()) {
			com.projecthero.mod.client.ironman.IronManPlates.cube(cube);
		}
		if (slimArmCubes) {
			float min = Float.MAX_VALUE, max = -Float.MAX_VALUE;
			for (software.bernie.geckolib.cache.object.GeoQuad q : cube.quads()) {
				if (q == null) {
					continue;
				}
				for (software.bernie.geckolib.cache.object.GeoVertex vx : q.vertices()) {
					min = Math.min(min, vx.position().x());
					max = Math.max(max, vx.position().x());
				}
			}
			float width = max - min;
			if (width > 1.5f / 16f) {
				// the inner edge is the one nearer the body's centre line
				float inner = Math.abs(min) < Math.abs(max) ? min : max;
				float f = (width - 1f / 16f) / width;
				poseStack.translate(inner, 0f, 0f);
				poseStack.scale(f, 1f, 1f);
				poseStack.translate(-inner, 0f, 0f);
			}
		}
		super.renderCube(poseStack, cube, buffer, packedLight, packedOverlay, colour);
	}

	@Override
	public void renderCubesOfBone(PoseStack poseStack, software.bernie.geckolib.cache.object.GeoBone bone, VertexConsumer buffer,
			int packedLight, int packedOverlay, int colour) {
		if (JointedLimbs.active() && limbOf(bone.getName()) >= 0) {
			limbBone = bone; // v0.18.11: what the plates hanging on this limb bend in (renderJointedBone)
			limbPose.set(poseStack.last().pose());
			limbNormal.set(poseStack.last().normal());
		}
		// v0.17.7 (user: "make the bowl on the head fall off the player forwards ... it gets put back on when going back inside"): the
		// Hydro's glass dome tipping forward off the head / off the head altogether (lying in front of the standing suit, rising back
		// on) -- the helmet's other cubes as usual (back doors and all), the dome cube tipped or left out (IronManMk4DomeClient);
		// a loose dome (GlassDomeRenderer) draws ONLY the dome cube
		boolean domeOnly = com.projecthero.mod.client.ironman.IronManMk4DomeClient.domeOnly;
		// v0.18.11 (user: suit-ups "to match more what happens in the video"): a suit going on or coming off at the gantry or out of the
		// attache is drawn plate by plate (IronManPlates, per quad in createVerticesOfQuad)
		if (!plates && !domeOnly && !bone.isHidden() && getAnimatable() instanceof com.projecthero.mod.ironman.item.IronManArmorItem) {
			com.projecthero.mod.client.ironman.IronManPlates.Choreo c = getCurrentEntity() instanceof Player pp
					? com.projecthero.mod.client.ironman.IronManPlates.of(pp,
							net.minecraft.client.Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false))
					: com.projecthero.mod.client.ironman.IronManPlates.stand;
			if (c != null) {
				com.projecthero.mod.client.ironman.IronManPlates.begin(bone, c);
				if (!(getCurrentEntity() instanceof Player) && !com.projecthero.mod.client.ironman.IronManPlates.active()) {
					return; // (in the gantry's pit) a small extra that is no plate of its own has no place there
				}
				plates = true;
				try {
					renderCubesOfBone(poseStack, bone, buffer, packedLight, packedOverlay, colour);
				} finally {
					plates = false;
					com.projecthero.mod.client.ironman.IronManPlates.end();
				}
				return;
			}
		}
		if (domeOnly || !bone.isHidden() && getAnimatable() instanceof com.projecthero.mod.ironman.item.IronManArmorItem dm
				&& com.projecthero.mod.ironman.ability.era1.EraOneEject.domed(dm.armorSetId()) && "helmet".equals(bone.getName())) {
			int idx = com.projecthero.mod.client.ironman.IronManMk4DomeClient.domeIndex(bone);
			if (domeOnly) {
				if (idx >= 0 && !bone.isHidden()) {
					renderCube(poseStack, bone.getCubes().get(idx), buffer, packedLight, packedOverlay, colour);
				}
				return;
			}
			float open = com.projecthero.mod.client.ironman.IronManMk4DomeClient.open(getCurrentEntity());
			if (idx >= 0 && (open > 0.001f || open < 0f)) {
				java.util.List<software.bernie.geckolib.cache.object.GeoCube> cubes = bone.getCubes();
				software.bernie.geckolib.cache.object.GeoCube dome = cubes.remove(idx);
				try {
					renderCubesOfBone(poseStack, bone, buffer, packedLight, packedOverlay, colour);
				} finally {
					cubes.add(idx, dome);
				}
				if (open > 0f) {
					poseStack.pushPose();
					com.projecthero.mod.client.ironman.IronManMk4DomeClient.apply(poseStack, open);
					renderCube(poseStack, dome, buffer, packedLight, packedOverlay, colour);
					poseStack.popPose();
				}
				return;
			}
		}
		if (!slimArmCubes && slimSymbioteArm(bone)) {
			slimArmCubes = true;
			try {
				renderCubesOfBone(poseStack, bone, buffer, packedLight, packedOverlay, colour);
			} finally {
				slimArmCubes = false;
			}
			return;
		}
		// v0.17.5 round 2: the Normal host's suit coming on / off -- the bone's cubes, then the goo tendrils bursting out of the chest
		// and reaching ahead of the spreading front (SymbioteEmerge)
		if (getAnimatable() instanceof com.projecthero.mod.symbiote.item.SymbioteHostArmorItem && getCurrentEntity() instanceof Player sp
				&& !bone.isHidden() && com.projecthero.mod.client.symbiote.SymbioteEmerge.applies(sp)) {
			super.renderCubesOfBone(poseStack, bone, buffer, packedLight, packedOverlay, colour);
			com.projecthero.mod.client.symbiote.SymbioteEmerge.renderStrands(poseStack, bone, buffer, packedLight, packedOverlay, sp,
					net.minecraft.client.Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false));
			return;
		}
		// v0.16.2: a limb bent at the elbow / knee (Spider-Man's perch): the arm / leg / boot bones drawn in two halves
		if (JointedLimbs.active() && !plates && !bone.isHidden() && !bone.getCubes().isEmpty()
				&& renderJointedBone(poseStack, bone, buffer, packedLight, packedOverlay, colour)) {
			return;
		}
		if (backDoorDeg > 0.01f && !bone.isHidden() && !bone.getCubes().isEmpty()) {
			renderBackDoors(poseStack, bone, buffer, packedLight, packedOverlay, colour, backDoorDeg);
			return;
		}
		if (frontPlates && !bone.isHidden() && !bone.getCubes().isEmpty()) {
			com.projecthero.mod.client.ironman.SentryFrontPlates.draw(poseStack, bone, buffer, packedLight, packedOverlay, colour,
					darkLining(colour), !com.projecthero.mod.client.ironman.IronManAssemblyClient.glowPass);
			return;
		}
		float deg = braceletSplit;
		if (deg <= 0.01f || bone.isHidden() || bone.getCubes().isEmpty()) {
			super.renderCubesOfBone(poseStack, bone, buffer, packedLight, packedOverlay, colour);
			return;
		}
		float[] bounds = com.projecthero.mod.client.ironman.IronManBraceletClient.bounds(bone);
		for (int side = -1; side <= 1; side += 2) {
			var half = com.projecthero.mod.client.ironman.IronManBraceletClient.Half.of(bounds, side, deg);
			for (software.bernie.geckolib.cache.object.GeoCube cube : bone.getCubes()) {
				poseStack.pushPose();
				software.bernie.geckolib.util.RenderUtil.translateToPivotPoint(poseStack, cube);
				software.bernie.geckolib.util.RenderUtil.rotateMatrixAroundCube(poseStack, cube);
				software.bernie.geckolib.util.RenderUtil.translateAwayFromPivotPoint(poseStack, cube);
				org.joml.Matrix3f normalMat = poseStack.last().normal();
				org.joml.Matrix4f poseMat = new org.joml.Matrix4f(poseStack.last().pose());
				for (software.bernie.geckolib.cache.object.GeoQuad quad : cube.quads()) {
					if (quad == null) {
						continue;
					}
					var verts = com.projecthero.mod.client.ironman.IronManBraceletClient.clip(quad, half);
					if (verts == null) {
						continue;
					}
					float[] n = com.projecthero.mod.client.ironman.IronManBraceletClient.swingNormal(half,
							quad.normal().x(), quad.normal().y(), quad.normal().z());
					org.joml.Vector3f normal = normalMat.transform(new org.joml.Vector3f(n[0], n[1], n[2]));
					software.bernie.geckolib.util.RenderUtil.fixInvertedFlatCube(cube, normal);
					for (var v : verts) {
						org.joml.Vector4f p = poseMat.transform(new org.joml.Vector4f(v.x(), v.y(), v.z(), 1f));
						buffer.addVertex(p.x(), p.y(), p.z(), colour, v.u(), v.v(), packedOverlay, packedLight,
								normal.x(), normal.y(), normal.z());
					}
				}
				poseStack.popPose();
			}
		}
	}

	/**
	 * v0.15.15: a Sentry Mode suit's bone with its back open -- the front half drawn as it is, the back half as two
	 * panels hinged at the sides of the back and swung out {@code deg} ({@link com.projecthero.mod.client.ironman.IronManSentryClient#doorClip}).
	 * Same transforms as GeckoLib's own {@code renderCube}; nothing is added to the model.
	 */
	private void renderBackDoors(PoseStack poseStack, software.bernie.geckolib.cache.object.GeoBone bone, VertexConsumer buffer,
			int packedLight, int packedOverlay, int colour, float deg) {
		float[] bounds = com.projecthero.mod.client.ironman.IronManBraceletClient.bounds(bone);
		for (software.bernie.geckolib.cache.object.GeoCube cube : bone.getCubes()) {
			poseStack.pushPose();
			software.bernie.geckolib.util.RenderUtil.translateToPivotPoint(poseStack, cube);
			software.bernie.geckolib.util.RenderUtil.rotateMatrixAroundCube(poseStack, cube);
			software.bernie.geckolib.util.RenderUtil.translateAwayFromPivotPoint(poseStack, cube);
			org.joml.Matrix3f normalMat = poseStack.last().normal();
			org.joml.Matrix4f poseMat = new org.joml.Matrix4f(poseStack.last().pose());
			for (software.bernie.geckolib.cache.object.GeoQuad quad : cube.quads()) {
				if (quad == null) {
					continue;
				}
				// a flat (zero-thickness) plate's face that points into the suit (e.g. the back of the faceplate) is its
				// texture seen from behind: leave it out and let the dark lining stand for it
				boolean inward = (liningPlate && quad.normal().z() > 0.5f) || (flat(cube) && pointsInward(quad, bounds));
				for (int part = -1; part <= 1; part++) {
					var verts = com.projecthero.mod.client.ironman.IronManSentryClient.doorClip(quad, bounds, part, deg, frontDoors);
					if (verts == null) {
						continue;
					}
					float[] n = com.projecthero.mod.client.ironman.IronManSentryClient.doorNormal(bounds, part, deg,
							quad.normal().x(), quad.normal().y(), quad.normal().z(), frontDoors);
					org.joml.Vector3f normal = normalMat.transform(new org.joml.Vector3f(n[0], n[1], n[2]));
					software.bernie.geckolib.util.RenderUtil.fixInvertedFlatCube(cube, normal);
					if (inward) {
						continue;
					}
					for (var v : verts) {
						org.joml.Vector4f p = poseMat.transform(new org.joml.Vector4f(v.x(), v.y(), v.z(), 1f));
						buffer.addVertex(p.x(), p.y(), p.z(), colour, v.u(), v.v(), packedOverlay, packedLight,
								normal.x(), normal.y(), normal.z());
					}
					// v0.15.15: a dark metal lining a hair inside every face -- hidden behind the face from outside, but
					// in front of the face's back side when you look into the open suit, so the opening reads as a hollow
					// shell instead of showing the front's own texture (faceplate and all) from behind
					int lining = darkLining(colour);
					for (var v : verts) {
						org.joml.Vector4f p = poseMat.transform(new org.joml.Vector4f(v.x() - n[0] * LINING_INSET,
								v.y() - n[1] * LINING_INSET, v.z() - n[2] * LINING_INSET, 1f));
						buffer.addVertex(p.x(), p.y(), p.z(), lining, v.u(), v.v(), packedOverlay, packedLight,
								-normal.x(), -normal.y(), -normal.z());
					}
				}
			}
			poseStack.popPose();
		}
	}

	/**
	 * v0.16.2: an armour limb bone bent by {@link JointedLimbs} -- the GeckoLib counterpart of {@code ModelPartJointMixin}.
	 * GeckoLib's armour space is the vanilla model's with x and y flipped ({@code translate(0, 1.5, 0); scale(-1, -1, 1)}),
	 * its vertices in blocks at their rest positions: the elbow sits 4 px below the arm bone's pivot, the knee 6 px below
	 * the leg's (boots share the leg's pivot and lie wholly below the knee), on the bone's own box centre line, and the
	 * vanilla-frame joint rotation is mirrored through the flip ({@code (x, y, z, w) -> (-x, -y, z, w)}). Returns false
	 * for any other bone.
	 *
	 * <p>v0.18.11: bones that hang on a limb bone bend with it too. Every Iron Man suit keeps its boxes on such bones
	 * ({@code right_upper_arm}, {@code left_boot}...) with the limb bone itself empty, so a worn suit stayed straight on a bent
	 * arm and the wearer's forearm came out through it. Their vertices are first brought into the limb bone's own frame.
	 */
	private boolean renderJointedBone(PoseStack poseStack, software.bernie.geckolib.cache.object.GeoBone bone,
			VertexConsumer buffer, int packedLight, int packedOverlay, int colour) {
		software.bernie.geckolib.cache.object.GeoBone root = bone;
		while (root != null && limbOf(root.getName()) < 0) {
			root = root.getParent();
		}
		if (root == null || root != limbBone || root != bone && (backDoorDeg > 0.01f || braceletSplit > 0.01f || frontPlates)) {
			return false;
		}
		int limb = limbOf(root.getName());
		org.joml.Quaternionf q = JointedLimbs.joint(limb);
		if (q == null) {
			return false;
		}
		float below = JointedLimbs.jointY(limb);
		org.joml.Quaternionf full = new org.joml.Quaternionf(-q.x, -q.y, q.z, q.w);
		org.joml.Quaternionf half = JointedLimbs.half(full);
		org.joml.Vector3f pivot;
		if (root == bone) {
			float[] b = com.projecthero.mod.client.ironman.IronManBraceletClient.bounds(bone);
			pivot = new org.joml.Vector3f((b[0] + b[1]) * 0.5f, (bone.getPivotY() - below) / 16f, (b[2] + b[3]) * 0.5f);
		} else { // the limb's own centre line, so every plate on it turns about the same elbow / knee (an arm hangs 1 px outside its pivot)
			float x = root.getPivotX() + (limb <= JointedLimbs.LEFT_ARM ? Math.signum(root.getPivotX()) : 0f);
			pivot = new org.joml.Vector3f(x / 16f, (root.getPivotY() - below) / 16f, root.getPivotZ() / 16f);
		}
		org.joml.Matrix4f toLimb = new org.joml.Matrix4f(limbPose).invert();
		org.joml.Matrix3f normalToLimb = new org.joml.Matrix3f(limbNormal).invert();
		for (software.bernie.geckolib.cache.object.GeoCube cube : bone.getCubes()) {
			poseStack.pushPose();
			software.bernie.geckolib.util.RenderUtil.translateToPivotPoint(poseStack, cube);
			software.bernie.geckolib.util.RenderUtil.rotateMatrixAroundCube(poseStack, cube);
			software.bernie.geckolib.util.RenderUtil.translateAwayFromPivotPoint(poseStack, cube);
			// from the cube's own frame to the limb bone's (nothing but the cube's rotation for a box on the limb bone itself)
			org.joml.Matrix4f inLimb = new org.joml.Matrix4f(toLimb).mul(poseStack.last().pose());
			org.joml.Matrix3f normalInLimb = new org.joml.Matrix3f(normalToLimb).mul(poseStack.last().normal());
			for (software.bernie.geckolib.cache.object.GeoQuad quad : cube.quads()) {
				if (quad == null) {
					continue;
				}
				var vs = quad.vertices();
				JointedLimbs.V[] face = new JointedLimbs.V[vs.length];
				for (int i = 0; i < vs.length; i++) {
					var p = inLimb.transformPosition(new org.joml.Vector3f(vs[i].position()));
					face[i] = new JointedLimbs.V(p.x(), p.y(), p.z(), vs[i].texU(), vs[i].texV());
				}
				JointedLimbs.drawFace(face, normalInLimb.transform(new org.joml.Vector3f(quad.normal())), pivot, -1f, half, full, limbPose, limbNormal, 1f,
						buffer, colour, packedOverlay, packedLight);
			}
			poseStack.popPose();
		}
		return true;
	}

	/** v0.18.11: the limb bone being drawn while a joint is bent, and its frame ({@link #renderJointedBone}). */
	private software.bernie.geckolib.cache.object.GeoBone limbBone;
	private final org.joml.Matrix4f limbPose = new org.joml.Matrix4f();
	private final org.joml.Matrix3f limbNormal = new org.joml.Matrix3f();

	/** The {@link JointedLimbs} limb an armour limb bone stands for, or -1 for any other bone. */
	private static int limbOf(String bone) {
		return switch (bone) {
			case "armorRightArm" -> JointedLimbs.RIGHT_ARM;
			case "armorLeftArm" -> JointedLimbs.LEFT_ARM;
			case "armorRightLeg", "armorRightBoot" -> JointedLimbs.RIGHT_LEG;
			case "armorLeftLeg", "armorLeftBoot" -> JointedLimbs.LEFT_LEG;
			default -> -1;
		};
	}

	/** v0.15.15: drawing the faceplate of an open sentry: its back (+z) faces are left out (the dark lining shows there). */
	private boolean liningPlate;

	/** v0.15.15: a zero-thickness cube (a plate, like the faceplate)? */
	private static boolean flat(software.bernie.geckolib.cache.object.GeoCube cube) {
		var s = cube.size();
		return Math.abs(s.x) < 1.0e-4 || Math.abs(s.y) < 1.0e-4 || Math.abs(s.z) < 1.0e-4;
	}

	/** v0.15.15: does {@code quad} face the inside of its bone (towards the middle of the bone's footprint)? */
	private static boolean pointsInward(software.bernie.geckolib.cache.object.GeoQuad quad, float[] bounds) {
		float cx = 0f, cz = 0f;
		var vs = quad.vertices();
		for (var v : vs) {
			cx += v.position().x();
			cz += v.position().z();
		}
		cx /= vs.length;
		cz /= vs.length;
		float mx = (bounds[0] + bounds[1]) * 0.5f, mz = (bounds[2] + bounds[3]) * 0.5f;
		float d = quad.normal().x() * (mx - cx) + quad.normal().z() * (mz - cz);
		if (Math.abs(d) < 1.0e-4f) {
			return quad.normal().z() > 0.5f; // a bone that is one flat plate (the faceplate): its back (+z) face
		}
		return d > 0f;
	}

	/** v0.15.15: how far (model units, blocks) inside each face the open suit's dark lining sits. */
	private static final float LINING_INSET = 0.008f;

	/** v0.15.15: {@code colour} tinted to the open suit's dark inner metal (alpha kept, so cut-out texels stay cut out). */
	private static int darkLining(int colour) {
		int a = colour >>> 24;
		int r = ((colour >> 16) & 0xFF) * 40 / 255;
		int g = ((colour >> 8) & 0xFF) * 40 / 255;
		int b = (colour & 0xFF) * 46 / 255;
		return a << 24 | r << 16 | g << 8 | b;
	}

	@Override
	public void createVerticesOfQuad(software.bernie.geckolib.cache.object.GeoQuad quad, org.joml.Matrix4f poseState,
			org.joml.Vector3f normal, VertexConsumer buffer, int packedLight, int packedOverlay, int colour) {
		// v0.17.5 round 2: the Symbiote suit-up's raised wet rim -- the same model again, every face pushed out along its normal
		float inflate = com.projecthero.mod.client.symbiote.SymbioteEmerge.inflate;
		if (inflate != 0f) {
			org.joml.Vector3f qn = quad.normal();
			org.joml.Vector4f p4 = new org.joml.Vector4f();
			for (software.bernie.geckolib.cache.object.GeoVertex vertex : quad.vertices()) {
				org.joml.Vector3f pos = vertex.position();
				poseState.transform(p4.set(pos.x() + qn.x() * inflate, pos.y() + qn.y() * inflate, pos.z() + qn.z() * inflate, 1f));
				buffer.addVertex(p4.x(), p4.y(), p4.z(), colour, vertex.texU(), vertex.texV(), packedOverlay, packedLight,
						normal.x(), normal.y(), normal.z());
			}
			return;
		}
		if (skipNorthFaces && quad.direction() == net.minecraft.core.Direction.NORTH) {
			return;
		}
		if (com.projecthero.mod.client.ironman.IronManPlates.active() && com.projecthero.mod.client.ironman.IronManPlates.quad(quad, poseState,
				buffer, packedLight, packedOverlay, colour, com.projecthero.mod.client.ironman.IronManAssemblyClient.glowPass)) {
			return;
		}
		if (com.projecthero.mod.client.render.workbench.WorkbenchBuildFx.active() && !(getCurrentEntity() instanceof Player)
				&& getAnimatable() instanceof com.projecthero.mod.ironman.item.IronManArmorItem) {
			org.joml.Matrix4f m = com.projecthero.mod.client.render.workbench.WorkbenchBuildFx.quad(quad, poseState, colour,
					com.projecthero.mod.client.ironman.IronManAssemblyClient.glowPass);
			if (m != null) {
				super.createVerticesOfQuad(quad, m, normal, buffer, packedLight, packedOverlay,
						com.projecthero.mod.client.render.workbench.WorkbenchBuildFx.colour);
			}
			return;
		}
		super.createVerticesOfQuad(quad, poseState, normal, buffer, packedLight, packedOverlay, colour);
	}

	/**
	 * GeckoLib's own {@code applyBoneVisibilityBySlot} decides whether each bone is shown by copying
	 * the visibility flag off the corresponding part of the vanilla {@code HumanoidModel} it was handed
	 * as {@code original} for this slot's render pass ({@code baseModel.rightLeg.visible}, etc.) --
	 * reasonable for a mod re-skinning individual vanilla parts, but for LEGS specifically vanilla hands
	 * GeckoLib its separate slimmer <em>inner</em> armour model (leggings sit closer to the body than a
	 * chestplate or boots), a distinct {@code HumanoidModel} instance from the one HEAD/CHEST/FEET use.
	 * Reported bug: a fully-suited player rendered helmet + chestplate + boots correctly but the
	 * thigh/knee/shin plates never appeared -- LEGS is the one slot where that swapped-in instance's own
	 * {@code rightLeg}/{@code leftLeg} flags aren't reliably the "worn and visible" state GeckoLib
	 * assumes, so the copied flag reads false and {@code setBoneVisible} hides real, correctly-modelled
	 * geometry.
	 *
	 * <p>The shared {@code crimson_vanguard} model has no legitimate reason to hide a bone whose slot is
	 * actually worn -- unlike a vanilla per-limb quirk (a sleeping/riding pose, say), nothing about this
	 * armour set depends on that borrowed flag. So this override reimplements the same per-slot mapping
	 * GeckoLib documents, but shows the slot's own bones unconditionally instead of trusting whichever
	 * {@code HumanoidModel} instance happened to be passed in -- fixing LEGS without changing behaviour
	 * for the three slots that were already working.
	 */
	@Override
	protected void applyBoneVisibilityBySlot(EquipmentSlot slot) {
		setAllBonesVisible(false);
		switch (slot) {
			// (Max Steel pixel-reveal is applied AFTER this switch -- see below.)
			case HEAD -> {
				setBoneVisible(this.head, true);
				// v0.6.16: retract the Max Steel helmet while its faceplate is open. (The Iron Man helmet no longer
				// retracts: since v0.14.21 only the faceplate lifts on its hinge and the helmet's front faces are
				// skipped -- see renderRecursively / IronManAssemblyClient.)
				boolean maxSteelHelmet = getCurrentEntity() instanceof Player mp
						&& mp.getItemBySlot(EquipmentSlot.HEAD).getItem()
								instanceof com.projecthero.mod.maxsteel.item.MaxSteelArmorItem
						&& com.projecthero.mod.maxsteel.MaxSteelFaceplate.isOpen(mp);
				// v0.6.20: the Spider-Man costume's mask (H key) works the same way -- the mask geometry
				// all lives inside armorHead, so dropping the whole head bone is the clean "mask off".
				boolean spiderMask = getCurrentEntity() instanceof Player sp
						&& sp.getItemBySlot(EquipmentSlot.HEAD).getItem()
								instanceof com.projecthero.mod.spider.item.SpiderManArmorItem
						&& com.projecthero.mod.client.spider.SpiderMaskAnim.coverage(sp) < 0.5f; // v0.16.2: half way through the peel
				setHelmetHidden(maxSteelHelmet);
				if (maxSteelHelmet || spiderMask) {
					// The undersuit / hood head layer covers the face too, so drop the whole head bone
					// for a clean reveal -- not just the crown / faceplate / chin guard.
					setBoneVisible(this.head, false);
				}
			}
			case CHEST -> {
				setBoneVisible(this.body, true);
				setBoneVisible(this.rightArm, true);
				setBoneVisible(this.leftArm, true);
			}
			case LEGS -> {
				setBoneVisible(this.rightLeg, true);
				setBoneVisible(this.leftLeg, true);
				// v0.17.7 (user): the Superman Suit has no boots item any more -- its leggings draw the boots too (like the
				// Sentry Suit's trousers), so the red boots come with the legs
				if (getAnimatable() instanceof com.projecthero.mod.kryptonian.item.SupermanSuitItem) {
					setBoneVisible(this.rightBoot, true);
					setBoneVisible(this.leftBoot, true);
				}
			}
			case FEET -> {
				setBoneVisible(this.rightBoot, true);
				setBoneVisible(this.leftBoot, true);
			}
			default -> {
			}
		}

		// v0.18.11 Era IV: a nanotech suit short of nanites has bare limbs, and it grows out of its chest unit part by part
		if (getAnimatable() instanceof com.projecthero.mod.ironman.item.IronManArmorItem na && com.projecthero.mod.ironman.suit.EraFour.nano(na.suitId())) {
			hideNanites(this.head, na.suitId(), com.projecthero.mod.client.ironman.nanite.NaniteView.HEAD);
			hideNanites(this.body, na.suitId(), com.projecthero.mod.client.ironman.nanite.NaniteView.BODY);
			hideNanites(this.rightArm, na.suitId(), com.projecthero.mod.client.ironman.nanite.NaniteView.RIGHT_ARM);
			hideNanites(this.leftArm, na.suitId(), com.projecthero.mod.client.ironman.nanite.NaniteView.LEFT_ARM);
			hideNanites(this.rightLeg, na.suitId(), com.projecthero.mod.client.ironman.nanite.NaniteView.LEGS);
			hideNanites(this.leftLeg, na.suitId(), com.projecthero.mod.client.ironman.nanite.NaniteView.LEGS);
			hideNanites(this.rightBoot, na.suitId(), com.projecthero.mod.client.ironman.nanite.NaniteView.BOOTS);
			hideNanites(this.leftBoot, na.suitId(), com.projecthero.mod.client.ironman.nanite.NaniteView.BOOTS);
		}

		// v0.17.7 (user: "no i still want the suit and armour i was just saying remove thors actual skin form the suit and keep the
		// helmet"): Thor's Armour draws the whole suit in its slots (Thor himself is cleared out of the texture, so the wearer's own
		// face and skin show), plus its winged helmet on the chestplate's pass -- there is no helmet item, so the armour value is
		// unchanged -- while nothing else is worn on the head. During H each piece builds on texel by texel (ThorSuitReveal).
		if (getAnimatable() instanceof com.projecthero.mod.thorarmor.ThorArmorItem) {
			applyThorPieces(slot);
		}

		// Max Steel (v0.14.2) and the Symbiote no longer hide whole bones -- their suits materialise pixel by pixel in
		// the texture instead, see getRenderType below (MaxSteelNano / SymbioteDissolve).
		// Symbiote: v0.13.19 no longer hides whole bones -- the suit materialises pixel by pixel instead, see
		// getRenderType below and SymbioteDissolve.
	}

	private void hideNanites(@Nullable software.bernie.geckolib.cache.object.GeoBone bone, String suitId, int part) {
		if (bone != null && !com.projecthero.mod.client.ironman.nanite.NaniteView.shows(getCurrentEntity(), getCurrentStack(), suitId, part)) {
			setBoneVisible(bone, false);
		}
	}

	/**
	 * v0.17.7: Thor's Armour, per slot -- boots / greaves / chestplate (tunic + arm plates) as usual, plus the winged helmet on the
	 * chestplate's pass while the head slot is empty. On the suit clock each piece is hidden until it starts, then builds on texel by
	 * texel ({@link com.projecthero.mod.client.thor.ThorSuitReveal#texture}, swapped in by {@link #getRenderType}). The bone scales are
	 * still reset every pass (the baked bones are shared by every wearer, and the pre-v0.17.7-polish settle scale used them).
	 */
	private void applyThorPieces(EquipmentSlot slot) {
		Player wearer = getCurrentEntity() instanceof Player p ? p : null;
		float pt = net.minecraft.client.Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
		boolean headFree = getCurrentEntity() instanceof net.minecraft.world.entity.LivingEntity le
				&& le.getItemBySlot(EquipmentSlot.HEAD).isEmpty();
		thorPiece(this.head, slot == EquipmentSlot.CHEST && headFree, wearer, com.projecthero.mod.thorarmor.ThorArmor.PART_HELMET, pt);
		boolean chest = slot == EquipmentSlot.CHEST;
		int chestPart = com.projecthero.mod.thorarmor.ThorArmor.PART_CHEST;
		thorPiece(this.body, chest, wearer, chestPart, pt);
		thorPiece(this.rightArm, chest, wearer, chestPart, pt);
		thorPiece(this.leftArm, chest, wearer, chestPart, pt);
		boolean legs = slot == EquipmentSlot.LEGS;
		int greaves = com.projecthero.mod.thorarmor.ThorArmor.PART_GREAVES;
		thorPiece(this.rightLeg, legs, wearer, greaves, pt);
		thorPiece(this.leftLeg, legs, wearer, greaves, pt);
		boolean feet = slot == EquipmentSlot.FEET;
		int boots = com.projecthero.mod.thorarmor.ThorArmor.PART_BOOTS;
		thorPiece(this.rightBoot, feet, wearer, boots, pt);
		thorPiece(this.leftBoot, feet, wearer, boots, pt);
	}

	/**
	 * One Thor bone: shown in its pass once its part has started forming.
	 */
	private void thorPiece(@Nullable software.bernie.geckolib.cache.object.GeoBone bone, boolean inPass, @Nullable Player wearer, int part,
			float pt) {
		if (bone == null) {
			return;
		}
		bone.updateScale(1f, 1f, 1f);
		if (!inPass) {
			setBoneVisible(bone, false);
			return;
		}
		// v0.17.7 polish: the piece is drawn at its fitted size and builds on texel by texel (ThorSuitReveal#texture, getRenderType)
		setBoneVisible(bone, wearer == null || com.projecthero.mod.client.thor.ThorSuitReveal.progress(wearer, part, pt) > 0f);
	}

	/**
	 * v0.13.19: while a Symbiote suit (Normal host, Black Suit Spider-Man or Agent Venom) is coming on or going
	 * off, draw it with the pixel-dissolve copy of its texture that matches the transform clock, so it spreads
	 * over the host one pixel at a time.
	 */
	@Override
	public net.minecraft.client.renderer.RenderType getRenderType(SuperheroArmorItem animatable,
			net.minecraft.resources.ResourceLocation texture, @Nullable net.minecraft.client.renderer.MultiBufferSource bufferSource,
			float partialTick) {
		// v0.17.5: the Normal host's suit is drawn in the wearer's own colours (SymbioteSuitTint; Classic = the shipped texture)
		if (animatable instanceof com.projecthero.mod.symbiote.item.SymbioteHostArmorItem) {
			texture = com.projecthero.mod.client.symbiote.SymbioteSuitTint.suit(getCurrentEntity());
		}
		if (getCurrentEntity() instanceof Player ep && animatable instanceof com.projecthero.mod.symbiote.item.SymbioteHostArmorItem
				&& com.projecthero.mod.client.symbiote.SymbioteReveal.isRevealing(ep)) {
			// v0.17.5 round 2: the Normal host's suit emerges from the chest and crawls over the body texel by texel (SymbioteEmerge)
			texture = com.projecthero.mod.client.symbiote.SymbioteEmerge.texture(ep, texture, partialTick);
		} else if (getCurrentEntity() instanceof Player p && isSymbioteSuit(animatable)
				&& com.projecthero.mod.client.symbiote.SymbioteReveal.isRevealing(p)) {
			// v0.15.15: spreads out from the chest, head last (SymbioteSpread; SymbioteDissolve stays Moon Knight's)
			texture = com.projecthero.mod.client.symbiote.SymbioteSpread.texture(texture,
					com.projecthero.mod.client.symbiote.SymbioteReveal.progress(p, partialTick));
		}
		// v0.16.2: Let It Take Over -- the black suit turns into the monstrous host's (same player-skin UV layout)
		if (getCurrentEntity() instanceof Player tp && "spider_man_symbiote".equals(animatable.armorSetId())
				&& com.projecthero.mod.symbiote.SymbioteHunger.takingOver(tp)) {
			texture = TAKEOVER_TEXTURE;
		}
		// v0.18.11: Moon Knight's suit forms under the wrapping, from his back round (and one alter's over another's)
		if (getCurrentEntity() instanceof Player mk && animatable instanceof com.projecthero.mod.moonknight.item.MoonKnightArmorItem) {
			texture = com.projecthero.mod.client.moonknight.MoonKnightReveal.texture(mk, texture, partialTick);
		}
		// v0.14.2: Max Steel's nanotech reveal / power-down / mode swap, one texel at a time from the chest core
		if (getCurrentEntity() instanceof Player ms && animatable instanceof com.projecthero.mod.maxsteel.item.MaxSteelArmorItem) {
			texture = com.projecthero.mod.client.maxsteel.MaxSteelNano.texture(ms, texture, partialTick);
		}
		// v0.13.21: the Green Lantern suit sweeps on from the shoulders down one pixel row at a time (ArmorSweepReveal)
		if (getCurrentEntity() instanceof Player gl && animatable instanceof com.projecthero.mod.greenlantern.item.GreenLanternArmorItem) {
			texture = com.projecthero.mod.client.greenlantern.GreenLanternSuitReveal.texture(gl, texture, partialTick);
		}
		// v0.14.21: an Iron Man piece builds on plate by plate as it locks on (and breaks away coming off)
		if (getCurrentEntity() instanceof Player im && animatable instanceof com.projecthero.mod.ironman.item.IronManArmorItem ima) {
			texture = com.projecthero.mod.client.ironman.IronManSuitReveal.texture(im, ima.armorSetId(), getCurrentSlot(), texture, partialTick);
		} else if (animatable instanceof com.projecthero.mod.ironman.item.IronManArmorItem ima5
				&& com.projecthero.mod.client.ironman.IronManGantryBuild.standForm != null) {
			// v0.16.7 (user): a racked Era II suit folding into / unfolding out of its briefcase / pack / case on the platform
			texture = com.projecthero.mod.client.ironman.IronManGantryBuild.portableTexture(
					com.projecthero.mod.client.ironman.IronManGantryBuild.standForm, ima5.armorSetId(), getCurrentSlot(), texture,
					com.projecthero.mod.client.ironman.IronManGantryBuild.standFormFrame);
		} else if (animatable instanceof com.projecthero.mod.ironman.item.IronManArmorItem ima4
				&& !Float.isNaN(com.projecthero.mod.client.ironman.IronManGantryBuild.standMk5Frame)) {
			// v0.15.8: a racked Mark 5 folding itself into its case on the Suit Platform
			texture = com.projecthero.mod.client.ironman.IronManGantryBuild.mk5TextureAt(ima4.armorSetId(), getCurrentSlot(), texture,
					com.projecthero.mod.client.ironman.IronManGantryBuild.standMk5Frame);
		} else if (animatable instanceof com.projecthero.mod.ironman.item.IronManArmorItem && com.projecthero.mod.client.ironman.IronManSuitReveal.standFlow < 1f) {
			texture = com.projecthero.mod.client.ironman.nano.NanoCarried.flow(texture, com.projecthero.mod.client.ironman.IronManSuitReveal.standFlow); // v0.18.11
		} else if (animatable instanceof com.projecthero.mod.ironman.item.IronManArmorItem ima2
				&& com.projecthero.mod.client.ironman.IronManSuitReveal.standBuild >= 0f) {
			texture = com.projecthero.mod.client.ironman.IronManSuitReveal.textureAt(
					com.projecthero.mod.client.ironman.IronManSuitReveal.standBuild, true, false, ima2.armorSetId(),
					getCurrentSlot(), texture);
		}
		// v0.15.15: a damaged Iron Man suit wears one of nine progressively wrecked copies of its texture (45% .. 5%) --
		// on a player, a Sentry Mode suit, or anything else wearing a stamped stack
		if (animatable instanceof com.projecthero.mod.ironman.item.IronManArmorItem bdi) {
			texture = com.projecthero.mod.client.ironman.IronManBattleDamage.texture(getCurrentEntity(), getCurrentStack(), bdi, texture);
			if (getCurrentEntity() instanceof Player plated) {
				texture = com.projecthero.mod.client.ironman.extremis.ExtremisSuitUp.armour(plated, bdi.armorSetId(), texture); // v0.18.11: the pieces that have shut
			}
		}
		// v0.17.7 polish: each piece of Thor's Armour builds on texel by texel on the suit clock (and comes off the same way)
		if (getCurrentEntity() instanceof Player th && animatable instanceof com.projecthero.mod.thorarmor.ThorArmorItem
				&& getCurrentSlot() != null) {
			texture = com.projecthero.mod.client.thor.ThorSuitReveal.texture(th, getCurrentSlot(), texture, partialTick);
		}
		// v0.14.11: the Flash Suit pours out of the ring on the right fist, texel by texel behind a lightning edge
		if (getCurrentEntity() instanceof Player fl && animatable instanceof com.projecthero.mod.flash.item.FlashSuitItem) {
			texture = com.projecthero.mod.client.flash.FlashSuitReveal.texture(fl, texture, partialTick);
		}
		// v0.17.7 (user: "just put the glass helmet over the skin"): the Mk IV Hydro's glass dome is see-through, so that suit is
		// drawn in a translucent pass (the cutout armour pass would draw its glass texels solid)
		if (animatable instanceof com.projecthero.mod.ironman.item.IronManArmorItem hy
				&& com.projecthero.mod.client.ironman.IronManSkinSuits.GLASS_HELMET.equals(hy.armorSetId())) {
			return net.minecraft.client.renderer.RenderType.entityTranslucent(texture);
		}
		if (com.projecthero.mod.client.ironman.IronManSentryClient.ghost) {
			return net.minecraft.client.renderer.RenderType.entityTranslucent(texture); // v0.18.11: a parked Wraith
		}
		return super.getRenderType(animatable, texture, bufferSource, partialTick);
	}

	@Override
	public software.bernie.geckolib.util.Color getRenderColor(SuperheroArmorItem animatable, float partialTick, int packedLight) {
		return com.projecthero.mod.client.ironman.IronManSentryClient.ghost ? software.bernie.geckolib.util.Color.ofRGBA(190, 170, 255, 95)
				: super.getRenderColor(animatable, partialTick, packedLight);
	}

	private static boolean isSymbioteSuit(SuperheroArmorItem item) {
		return item instanceof com.projecthero.mod.spider.item.SymbioteArmorItem
				|| item instanceof com.projecthero.mod.symbiote.item.AgentVenomArmorItem
				|| item instanceof com.projecthero.mod.symbiote.item.SymbioteHostArmorItem;
	}

	/**
	 * Stash the wearer for {@link com.projecthero.mod.armor.ArmorRenderContext} before GeckoLib resolves
	 * the model -- Max Steel's {@code armorSetId()} depends on which Turbo Mode the wearer is in, so
	 * the geo/texture can swap to the matching form.
	 */
	@Override
	public void prepForRender(net.minecraft.world.entity.Entity entity, net.minecraft.world.item.ItemStack stack,
			net.minecraft.world.entity.EquipmentSlot slot, net.minecraft.client.model.HumanoidModel<?> baseModel,
			net.minecraft.client.renderer.MultiBufferSource bufferSource, float partialTick, float limbSwing,
			float limbSwingAmount, float netHeadYaw, float headPitch) {
		com.projecthero.mod.armor.ArmorRenderContext.set(entity);
		com.projecthero.mod.client.ironman.SentryFrontPlates.playerHead(baseModel); // v0.18.11
		standsAs = baseModel;
		standsIn = bufferSource;
		standsSlot = slot;
		standsStack = stack;
		standsPartial = partialTick;
		super.prepForRender(entity, stack, slot, baseModel, bufferSource, partialTick, limbSwing,
				limbSwingAmount, netHeadYaw, headPitch);
	}

	/**
	 * v0.18.11 (user: "the hb2 still has a bug where the helmet is tiny"): newer GeckoLib (4.9.6, the one players download) also gives a suit's bones
	 * the size of the body parts under them. That is right for a limb that really grows (Elasticity's arms take their sleeves along), but the pilot's
	 * own head is only drawn smaller to fit a Hulkbuster V2: its helmet stays the suit's size. GeckoLib 4.9.2 never did this, so there it changes nothing.
	 */
	@Override
	protected void applyBaseTransformations(net.minecraft.client.model.HumanoidModel<?> baseModel) {
		super.applyBaseTransformations(baseModel);
		if (this.head != null && getCurrentEntity() instanceof Player pilot
				&& com.projecthero.mod.client.ironman.IronManFoldingHelmetClient.headScale(pilot) != 1f) {
			this.head.updateScale(1f, 1f, 1f);
		}
	}

	private net.minecraft.client.model.HumanoidModel<?> standsAs;
	private net.minecraft.client.renderer.MultiBufferSource standsIn;
	private net.minecraft.world.entity.EquipmentSlot standsSlot;
	private net.minecraft.world.item.ItemStack standsStack;
	private float standsPartial;

	@Override
	public void renderToBuffer(PoseStack poseStack, @Nullable VertexConsumer buffer, int packedLight,
			int packedOverlay, int colour) {
		try {
			if (getAnimatable() != null && com.projecthero.mod.ironman.suit.MicroRepeaterSchedule.plates(getAnimatable().armorSetId())) {
				com.projecthero.mod.client.ironman.PlateFlight.stands(poseStack, getCurrentEntity(), standsAs); // v0.18.11: its plates leave from exactly here
			}
			// Light Manipulation's cloak hides the whole player including armour -- mirror the mod's
			// HumanoidArmorLayerMixin so the GeckoLib armour path respects it too.
			if (getCurrentEntity() instanceof Player player && InvisibilityLightHandlers.hideArmor(player)) {
				return;
			}
			// v0.16.1: the Spider-Man suit is drawn skin-tight by SpiderSuitLayer now, not as this inflated shell
			if (getAnimatable() != null && ("spider_man".equals(getAnimatable().armorSetId())
					|| "spider_man_symbiote".equals(getAnimatable().armorSetId())) // v0.16.4 (user): the Black Suit too
					&& !com.projecthero.mod.client.spider.SpiderSuitRender.legacyShell) {
				return;
			}
			// v0.16.7 (user) Hulkbuster fixes: the Hulkbuster I is never drawn as player armour (the old player-size Mark 8
			// textures) -- worn whole it is the Hulkbuster body (PlayerRendererHulkbusterMixin), racked / previewed it is
			// that body too (HulkbusterDisplay), and the Stark Gantry never builds it.
			if (getAnimatable() != null && "mark_8".equals(getAnimatable().armorSetId())) {
				return;
			}
			// v0.18.12 (user's design): the Hulkbuster V2 is a body of its own, on the same joints
			if (getAnimatable() != null && com.projecthero.mod.ironman.suit.EraThree.HULKBUSTER.equals(getAnimatable().armorSetId()) && standsAs != null && standsIn != null) {
				com.projecthero.mod.client.ironman.hulkbuster2.HulkbusterBody.armour(poseStack, standsIn, standsAs, getCurrentEntity(), standsStack, standsSlot, standsPartial, packedLight,
						packedOverlay);
				return;
			}
			// v0.17.5 round 2: a Symbiote suit already taken off server side but not yet stripped here
			if (getAnimatable() instanceof com.projecthero.mod.symbiote.item.SymbioteHostArmorItem && getCurrentEntity() instanceof Player hp
					&& com.projecthero.mod.client.symbiote.SymbioteEmerge.strippedButWorn(hp)) {
				return;
			}
			// Max Steel's Turbo Stealth fades the suit out entirely.
			if (getCurrentEntity() instanceof Player p
					&& com.projecthero.mod.client.maxsteel.MaxSteelReveal.isStealthed(p)) {
				return;
			}
			super.renderToBuffer(poseStack, buffer, packedLight, packedOverlay, colour);
		} finally {
			com.projecthero.mod.armor.ArmorRenderContext.clear();
		}
	}

	/**
	 * Shows or hides the entire head armour -- the {@code helmet} shell and the {@code faceplate}
	 * visor together -- for the open-faceplate state ({@link com.projecthero.mod.ironman.IronManFaceplate}).
	 *
	 * <p>Reported bug ("changes 20"): pressing H opened the faceplate but the wearer's skin never
	 * appeared underneath. The cause is in the geometry, not the toggle. {@code crimson_vanguard}'s
	 * {@code helmet} bone is two complete 8x8x8 boxes around the head (inflate 0.2 and 0.45), each
	 * with its own north face, and {@code faceplate} is only a thin 0.45-deep slab sitting in front of
	 * them. Hiding {@code faceplate} alone therefore peeled off the outer visor plate and left two
	 * solid helmet walls still covering the face -- the player was looking at the inside of the helmet,
	 * which reads as "nothing happened". Hiding the shell as well is what actually exposes the head,
	 * and it matches how the toggle is described in-fiction anyway: the helmet retracts.
	 *
	 * <p>The bones are named explicitly rather than hiding their shared {@code armorHead} parent. On
	 * GeckoLib 4.9.2 {@code GeoBone.setHidden} does also set {@code childrenHidden}, so hiding
	 * {@code armorHead} would in fact work -- but it is the bone {@code applyBoneVisibilityBySlot}
	 * turns back <em>on</em> for the HEAD pass, so the two would fight over the same flag. Listing the
	 * child bones keeps the retract state independent of the slot-visibility pass. Visibility is
	 * written on every HEAD pass in both directions, so nothing sticks hidden once the faceplate
	 * closes again.
	 */
	private void setHelmetHidden(boolean hidden) {
		for (String bone : HEAD_ARMOR_BONES) {
			getGeoModel().getBone(bone).ifPresent(b -> b.setHidden(hidden));
		}
	}
}
