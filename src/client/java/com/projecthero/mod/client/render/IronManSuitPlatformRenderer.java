package com.projecthero.mod.client.render;

import java.util.Map;
import java.util.WeakHashMap;

import com.projecthero.mod.ironman.fabricator.IronManSuitPlatformBlockEntity;
import com.projecthero.mod.ironman.fabricator.PlatformAttacheIntake;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * "Hall of Armor" display ("changes 16"): renders the racked suit as the actual worn armour <em>model</em> on an
 * invisible, slowly-rotating armour stand above the platform (vanilla {@code HumanoidArmorLayer}, so the GeckoLib suit
 * models show exactly as on a player). The block entity syncs its contents on every change, so this always reflects
 * what is really stored.
 *
 * <p>v0.15.4: the platform's robotic arms (v0.15.1 deploy, v0.15.3 retrieve) are gone -- suiting up is done by the Stark
 * Gantry's arms now ({@link StarkGantryRenderer}, which reuses their model and texture), so this only draws the rack.
 */
public class IronManSuitPlatformRenderer implements BlockEntityRenderer<IronManSuitPlatformBlockEntity> {
	private static final Map<IronManSuitPlatformBlockEntity, ArmorStand> STANDS = new WeakHashMap<>();

	private static final EquipmentSlot[] SLOTS = {
			EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
	private static final float RACK_SCALE = 0.62f;
	/** Height the racked suit stands at above the block (master: the raised floor plate of the new platform model). */
	public static final double DISPLAY_Y_OFFSET = 0.2;

	public IronManSuitPlatformRenderer(BlockEntityRendererProvider.Context context) {
	}

	@Override
	public void render(IronManSuitPlatformBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers,
			int packedLight, int packedOverlay) {
		Level level = be.getLevel();
		if (level == null) {
			return;
		}
		ArmorStand rack = STANDS.computeIfAbsent(be, k -> makeStand(level));
		boolean any = false;
		for (int i = 0; i < 4; i++) {
			ItemStack piece = be.getItem(i);
			if (!ItemStack.matches(rack.getItemBySlot(SLOTS[i]), piece)) {
				rack.setItemSlot(SLOTS[i], piece);
			}
			any |= !piece.isEmpty();
		}
		if (!any) {
			return;
		}
		// v0.15.8, user request: the Suitcase tab -- the racked Mark 5 folds itself up (the suit-down backwards, twice as
		// fast), then the case forms at its chest, drops to the pad and hops off to its owner
		float packAge = be.packAge(partialTick);
		if (packAge >= 0f) {
			renderPack(be, rack, packAge, partialTick, pose, buffers, packedLight);
			return;
		}
		// v0.15.9, user request: a docked Mark 5 Suitcase does exactly that backwards -- the case hops in, lands on the pad,
		// rises to chest height and opens, and the suit builds itself up out of it on the rack
		float unpackAge = be.unpackAge(partialTick);
		if (unpackAge >= 0f) {
			float back = IronManSuitPlatformBlockEntity.PACK_TICKS - Math.min(unpackAge, IronManSuitPlatformBlockEntity.UNPACK_TICKS);
			renderPack(be, rack, Math.max(0f, back), partialTick, pose, buffers, packedLight);
			return;
		}
		// v0.17.7 (user): an attache case racked by the arms -- set down, picked up, unfolded, the pieces clamped on one by one
		float intakeAge = be.intakeAge(partialTick);
		if (intakeAge >= 0f) {
			renderIntake(be, rack, level, Math.min(intakeAge, PlatformAttacheIntake.TOTAL), partialTick, pose, buffers, packedLight);
			return;
		}
		float time = level.getGameTime() + partialTick;
		float spin = time * 1.4f;
		float bob = (float) Math.sin(time * 0.06f) * 0.03f;
		var dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
		dispatcher.setRenderShadow(false);
		pose.pushPose();
		pose.translate(0.5, DISPLAY_Y_OFFSET + bob, 0.5);
		pose.mulPose(Axis.YP.rotationDegrees(spin));
		if (com.projecthero.mod.ironman.crate.HulkbusterCrate.SUIT_ID.equals(be.storedSuitId())) {
			// v0.16.7 (user): the racked Hulkbuster is its real body (scaled to the rack), never the old player armour
			float hb = com.projecthero.mod.client.ironman.HulkbusterDisplay.RACK_SCALE;
			pose.scale(hb, hb, hb);
			com.projecthero.mod.client.ironman.HulkbusterDisplay.render(level, pose, buffers, packedLight, partialTick, 0f);
		} else {
			pose.scale(RACK_SCALE, RACK_SCALE, RACK_SCALE);
			dispatcher.render(rack, 0.0, 0.0, 0.0, 0.0f, partialTick, pose, buffers, packedLight);
		}
		pose.popPose();
		dispatcher.setRenderShadow(true);
		// v0.15.20, user request: welding arms rise out of the pad's open front while a damaged suit is repaired; the suit
		// keeps turning between them like a turntable
		float arms = be.repairArms(partialTick);
		if (arms > 0.001f) {
			var state = be.getBlockState();
			float facingYaw = state.hasProperty(com.projecthero.mod.ironman.fabricator.IronManSuitPlatformBlock.FACING)
					? -state.getValue(com.projecthero.mod.ironman.fabricator.IronManSuitPlatformBlock.FACING).toYRot() : 0f;
			pose.pushPose();
			pose.translate(0.5, DISPLAY_Y_OFFSET, 0.5);
			pose.mulPose(Axis.YP.rotationDegrees(facingYaw));
			renderWelding(be, level, pose, buffers, packedLight, arms, time, facingYaw);
			pose.popPose();
		}
	}

	// ---------------- v0.15.20: the repair welders ----------------

	/** Arm scale (the gantry arm is ~1.9 blocks long; these are a little over half that). */
	private static final float ARM_SCALE = 0.55f;
	/** How long (ticks) a welded spot keeps glowing behind the torch as it cools. */
	private static final int SEAM_TICKS = 10;
	private static final Map<IronManSuitPlatformBlockEntity, Long> LAST_SPARK = new WeakHashMap<>();

	/**
	 * Where arm {@code side} (-1 left / +1 right) holds its torch tip at {@code t}, in block units (origin = the pad's
	 * centre at the suit's feet, +Z = the platform's open front, away from the back panel): sweeping up and down the
	 * turning suit, out of step with the other arm, with a small side-to-side weave like a weld bead.
	 */
	private static net.minecraft.world.phys.Vec3 torchTip(int side, float t) {
		float phase = side > 0 ? 0f : 2.6f;
		double y = 0.30 + 0.38 * (0.5 + 0.5 * Math.sin(t * 0.045 + phase)) + 0.30 * (side > 0 ? 1 : 0.4);
		double x = side * (0.07 + 0.04 * Math.sin(t * 0.21 + phase));
		double z = 0.21 + 0.015 * Math.sin(t * 0.9 + phase);
		return new net.minecraft.world.phys.Vec3(x, y, z);
	}

	private void renderWelding(IronManSuitPlatformBlockEntity be, Level level, PoseStack pose, MultiBufferSource buffers,
			int light, float arms, float time, float frameYaw) {
		float s = ARM_SCALE * (0.2f + 0.8f * arms); // they unfold out of the pad hatch as they rise
		net.minecraft.world.phys.Vec3[] tips = new net.minecraft.world.phys.Vec3[2];
		for (int i = 0; i < 2; i++) {
			int side = i == 0 ? -1 : 1;
			// the shoulder rides up out of the pad's front corner; the torch swings from tucked to the suit
			net.minecraft.world.phys.Vec3 shoulder = new net.minecraft.world.phys.Vec3(side * 0.36, -0.12 + 0.18 * arms, 0.34);
			net.minecraft.world.phys.Vec3 tucked = shoulder.add(side * -0.05, 0.12, -0.05);
			net.minecraft.world.phys.Vec3 tip = tucked.lerp(torchTip(side, time), arms);
			tips[i] = tip;
			pose.pushPose();
			pose.scale(s, s, s);
			StarkGantryRenderer.drawWeldingArm(pose, buffers, light, shoulder.scale(1.0 / s), tip.scale(1.0 / s),
					new net.minecraft.world.phys.Vec3(side * 0.8, 0.6, 0.6));
			pose.popPose();
		}
		if (arms < 0.95f) {
			return; // still rising / sinking: no torch yet
		}
		// the torch flame + the seam cooling behind it (white-hot -> orange -> gone), additive so it glows
		com.mojang.blaze3d.vertex.VertexConsumer glow = buffers.getBuffer(net.minecraft.client.renderer.RenderType.lightning());
		PoseStack.Pose p = pose.last();
		for (int i = 0; i < 2; i++) {
			int side = i == 0 ? -1 : 1;
			for (int k = SEAM_TICKS; k >= 0; k--) {
				float heat = 1f - k / (float) SEAM_TICKS;
				net.minecraft.world.phys.Vec3 at = torchTip(side, time - k).add(0, 0, -0.02);
				float r = 1f;
				float g = 0.35f + 0.6f * heat * heat;
				float b = 0.1f + 0.85f * heat * heat * heat;
				float size = k == 0 ? 0.035f + 0.01f * (float) Math.sin(time * 3.1 + i) : 0.012f + 0.012f * heat;
				glowQuad(glow, p, at, size, r, g, b, k == 0 ? 0.95f : 0.55f * heat);
			}
		}
		// sparks: a few per tick per torch, flung out of the weld in world space
		long now = level.getGameTime();
		Long last = LAST_SPARK.get(be);
		if (last == null || last != now) {
			LAST_SPARK.put(be, now);
			var rand = level.random;
			double yaw = Math.toRadians(frameYaw);
			for (net.minecraft.world.phys.Vec3 tip : tips) {
				// platform frame -> world: rotate by the facing about Y, then offset to the pad
				double wx = tip.x * Math.cos(yaw) + tip.z * Math.sin(yaw);
				double wz = -tip.x * Math.sin(yaw) + tip.z * Math.cos(yaw);
				double x = be.getBlockPos().getX() + 0.5 + wx;
				double y = be.getBlockPos().getY() + DISPLAY_Y_OFFSET + tip.y;
				double z = be.getBlockPos().getZ() + 0.5 + wz;
				int n = 1 + rand.nextInt(3);
				for (int j = 0; j < n; j++) {
					level.addParticle(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK, x, y, z,
							(rand.nextDouble() - 0.5) * 0.25, rand.nextDouble() * 0.12, (rand.nextDouble() - 0.5) * 0.25);
				}
				if (rand.nextInt(3) == 0) {
					level.addParticle(net.minecraft.core.particles.ParticleTypes.SMALL_FLAME, x, y, z,
							(rand.nextDouble() - 0.5) * 0.06, 0.02, (rand.nextDouble() - 0.5) * 0.06);
				}
				if (rand.nextInt(6) == 0) {
					level.addParticle(net.minecraft.core.particles.ParticleTypes.SMOKE, x, y + 0.05, z, 0, 0.02, 0);
				}
			}
		}
	}

	/** A small glowing cube of light (all six faces, so it reads from any angle as the rack turns). */
	private static void glowQuad(com.mojang.blaze3d.vertex.VertexConsumer vc, PoseStack.Pose p, net.minecraft.world.phys.Vec3 c,
			float h, float r, float g, float b, float a) {
		float x0 = (float) c.x - h, x1 = (float) c.x + h;
		float y0 = (float) c.y - h, y1 = (float) c.y + h;
		float z0 = (float) c.z - h, z1 = (float) c.z + h;
		float[][] faces = {
				{ x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1 },
				{ x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0 },
				{ x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0 },
				{ x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1 },
				{ x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0 },
				{ x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1 } };
		for (float[] f : faces) {
			for (int v = 0; v < 12; v += 3) {
				vc.addVertex(p, f[v], f[v + 1], f[v + 2]).setColor(r, g, b, a);
			}
		}
	}

	/**
	 * v0.15.8: the fold -- the stand at its Mark 5 frame, then the suitcase forming, dropping and hopping away. (v0.15.9:
	 * also the unfold, played with {@code age} running backwards.)
	 */
	private void renderPack(IronManSuitPlatformBlockEntity be, ArmorStand rack, float age, float partialTick, PoseStack pose,
			MultiBufferSource buffers, int light) {
		var dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
		// v0.16.7 (user): the racked Era II suit's own portable form -- its deploy build (the same stage windows and
		// texel order as a worn deploy out of the briefcase / backpack / thruster pack / heat case) played backwards on
		// the stand over PACK_FOLD_TICKS; no form (should not happen) = the old Mark 5 frames
		com.projecthero.mod.ironman.suit.PortableForm form = IronManSuitPlatformBlockEntity.platformForm(be.rackedSuitId());
		float fold = Math.min(1f, age / IronManSuitPlatformBlockEntity.PACK_FOLD_TICKS);
		if (age < IronManSuitPlatformBlockEntity.PACK_FOLD_TICKS) {
			dispatcher.setRenderShadow(false);
			pose.pushPose();
			pose.translate(0.5, DISPLAY_Y_OFFSET, 0.5);
			pose.scale(RACK_SCALE, RACK_SCALE, RACK_SCALE);
			if (form != null) {
				float hi = form.lastAppear() + 1f;
				float lo = firstFrame(form) - 1f;
				com.projecthero.mod.client.ironman.IronManGantryBuild.standForm = form;
				com.projecthero.mod.client.ironman.IronManGantryBuild.standFormFrame = hi - (hi - lo) * fold;
			} else {
				com.projecthero.mod.client.ironman.IronManGantryBuild.standMk5Frame =
						com.projecthero.mod.ironman.suit.IronManMk5Suitcase.UP_TICKS - 6 - 2f * age; // 134 -> 26
			}
			try {
				dispatcher.render(rack, 0.0, 0.0, 0.0, 0.0f, partialTick, pose, buffers, light);
			} finally {
				com.projecthero.mod.client.ironman.IronManGantryBuild.standMk5Frame = Float.NaN;
				com.projecthero.mod.client.ironman.IronManGantryBuild.standForm = null;
				com.projecthero.mod.client.ironman.IronManGantryBuild.standFormFrame = Float.NaN;
			}
			pose.popPose();
			dispatcher.setRenderShadow(true);
			// a few sparks where the plates are folding away (only while it moves)
			Level lv = be.getLevel();
			Long lastSpark = lv == null ? null : LAST_SPARK.get(be);
			if (lv != null && (lastSpark == null || lastSpark != lv.getGameTime()) && fold > 0.02f && fold < 0.98f) {
				LAST_SPARK.put(be, lv.getGameTime()); // once per tick, not per frame
				double y = be.getBlockPos().getY() + DISPLAY_Y_OFFSET + RACK_SCALE * 2.0 * (1.0 - fold) * lv.random.nextDouble();
				lv.addParticle(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK,
						be.getBlockPos().getX() + 0.5 + (lv.random.nextDouble() - 0.5) * 0.4, y,
						be.getBlockPos().getZ() + 0.5 + (lv.random.nextDouble() - 0.5) * 0.4, 0, 0.02, 0);
			}
		}
		// the case: grows out of the chest as the chest top folds away, closes, drops to the pad, then hops off
		float caseFrom = IronManSuitPlatformBlockEntity.PACK_FOLD_TICKS - 4;
		float grow = smooth((age - caseFrom) / 8f);
		if (grow <= 0.01f) {
			return;
		}
		float drop = smooth((age - (caseFrom + 8)) / 5f);
		float hop = smooth((age - (caseFrom + 14)) / 6f);
		float chestY = (float) (DISPLAY_Y_OFFSET + 20.0 / 16.0 * RACK_SCALE);
		float y = chestY + (0.25f - chestY) * drop + 0.6f * (float) Math.sin(Math.PI * hop);
		float scale = 0.55f * grow * (1f - hop);
		if (scale <= 0.01f) {
			return;
		}
		// v0.16.7 (user): the racked suit's own packed item -- briefcase, backpack, thruster pack or heat case
		net.minecraft.world.item.Item packed = form != null ? form.packedItem().get()
				: com.projecthero.mod.ironman.item.IronManItems.MARK_V_SUITCASE;
		ItemStack caseStack = CASES.computeIfAbsent(packed, ItemStack::new);
		boolean geoCase = packed == com.projecthero.mod.ironman.item.IronManItems.MARK_V_SUITCASE; // the GeckoLib briefcase
		pose.pushPose();
		pose.translate(0.5, y, 0.5);
		pose.scale(scale, scale, scale);
		if (!geoCase) {
			// a flat / cube item model: draw it item-frame style, a little bigger, turning slowly so it reads from any side
			pose.mulPose(Axis.YP.rotationDegrees(age * 9f));
			pose.scale(1.3f, 1.3f, 1.3f);
		}
		com.projecthero.mod.client.ironman.MarkVSuitcaseRenderer.openness = 1f - smooth((age - (caseFrom + 4)) / 4f);
		try {
			Minecraft.getInstance().getItemRenderer().renderStatic(caseStack, geoCase ? net.minecraft.world.item.ItemDisplayContext.NONE
					: net.minecraft.world.item.ItemDisplayContext.FIXED,
					light, net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, pose, buffers, be.getLevel(), 0);
		} finally {
			com.projecthero.mod.client.ironman.MarkVSuitcaseRenderer.openness = 0f;
		}
		pose.popPose();
	}

	// ---------------- v0.17.7 (user): the arms rack an attache case ----------------
	//
	// "when player right clicks the attache suitcases into the suit platforms the player should drop the armour on the floor
	// and arms from the suit platform should pick up with armour, unfold it and place the parts 1 by 1 onto the suit platform".
	// Timetable: PlatformAttacheIntake. Everything is drawn in the platform's FACING frame (origin = the pad centre at the
	// suit's feet, +Z = the open front), never the rack's spin frame -- the arms would poke through the back panel otherwise.

	private static final Map<IronManSuitPlatformBlockEntity, ArmorStand> CARRY = new WeakHashMap<>();
	/** Blocks per case pixel on the pad. */
	private static final float CASE_PX = 0.55f / 16f;
	private static final net.minecraft.world.phys.Vec3 CASE_FROM = new net.minecraft.world.phys.Vec3(0, 0.62, 0.78);
	private static final net.minecraft.world.phys.Vec3 CASE_REST = new net.minecraft.world.phys.Vec3(0, 0.01, 0.30);
	private static final net.minecraft.world.phys.Vec3 CASE_HOLD = new net.minecraft.world.phys.Vec3(0, 0.46, 0.42);

	private void renderIntake(IronManSuitPlatformBlockEntity be, ArmorStand rack, Level level, float age, float partialTick,
			PoseStack pose, MultiBufferSource buffers, int light) {
		boolean mk5 = com.projecthero.mod.ironman.item.StarkAttacheItem.isMk5Suit(be.rackedSuitId());
		var state = be.getBlockState();
		float facingYaw = state.hasProperty(com.projecthero.mod.ironman.fabricator.IronManSuitPlatformBlock.FACING)
				? -state.getValue(com.projecthero.mod.ironman.fabricator.IronManSuitPlatformBlock.FACING).toYRot() : 0f;
		var dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
		dispatcher.setRenderShadow(false);
		pose.pushPose();
		pose.translate(0.5, DISPLAY_Y_OFFSET, 0.5);
		pose.mulPose(Axis.YP.rotationDegrees(facingYaw));
		try {
			// the rack faces out and shows only the pieces already clamped on
			for (int i = 0; i < 4; i++) {
				ItemStack want = PlatformAttacheIntake.placed(i, age) ? be.getItem(i) : ItemStack.EMPTY;
				if (!ItemStack.matches(rack.getItemBySlot(SLOTS[i]), want)) {
					rack.setItemSlot(SLOTS[i], want);
				}
			}
			pose.pushPose();
			pose.scale(RACK_SCALE, RACK_SCALE, RACK_SCALE);
			dispatcher.render(rack, 0.0, 0.0, 0.0, 0.0f, partialTick, pose, buffers, light);
			pose.popPose();
			drawIntakeCase(be, age, pose, buffers, light, mk5);
			drawIntakeArms(be, age, pose, buffers, light);
			drawCarried(be, level, age, partialTick, pose, buffers, light);
		} finally {
			pose.popPose();
			dispatcher.setRenderShadow(true);
		}
	}

	/** The closed case's bottom centre (platform frame) at {@code age} while it is whole; its forward tilt (radians) in [1]. */
	private static net.minecraft.world.phys.Vec3 closedAt(float age) {
		if (age < PlatformAttacheIntake.REACH) {
			// set down: from the player's hand onto the front of the pad, a little settle as it lands
			float t = Math.min(1f, age / 8f);
			double y = Mth.lerp(t * t, CASE_FROM.y, CASE_REST.y);
			if (age > 8f) {
				y += 0.025 * Math.sin(Math.PI * (age - 8f) / 2f);
			}
			return new net.minecraft.world.phys.Vec3(0, y, Mth.lerp(smooth(t), CASE_FROM.z, CASE_REST.z));
		}
		if (age < PlatformAttacheIntake.LIFT) {
			return CASE_REST;
		}
		if (age < PlatformAttacheIntake.OPEN) {
			float t = smooth((age - PlatformAttacheIntake.LIFT) / (PlatformAttacheIntake.OPEN - PlatformAttacheIntake.LIFT));
			return CASE_REST.lerp(CASE_HOLD, t).add(0, 0.05 * Math.sin(Math.PI * t), 0);
		}
		// the close: back at rest, sinking into the pad hatch
		float sink = smooth((age - PlatformAttacheIntake.CLOSE - 6f) / 6f);
		return CASE_REST.add(0, -0.12 * sink, 0);
	}

	/** Half {@code s}'s centre (platform frame) when the closed case's bottom centre is at {@code c}. */
	private static net.minecraft.world.phys.Vec3 halfOfClosed(int s, net.minecraft.world.phys.Vec3 c) {
		// the case frame is turned 180 degrees (its front, -z, faces the open front): case +x = platform -x
		return c.add(-s * com.projecthero.mod.client.ironman.AttacheCaseRender.HALF_W * 0.5 * CASE_PX,
				com.projecthero.mod.client.ironman.AttacheCaseRender.H * 0.5 * CASE_PX, 0);
	}

	private static net.minecraft.world.phys.Vec3 halfOpenInAir(int s) {
		return CASE_HOLD.add(-s * (com.projecthero.mod.client.ironman.AttacheCaseRender.HALF_W + 1.2) * CASE_PX,
				com.projecthero.mod.client.ironman.AttacheCaseRender.H * 0.5 * CASE_PX, 0.02);
	}

	private static net.minecraft.world.phys.Vec3 halfOnCorner(int s) {
		return new net.minecraft.world.phys.Vec3(-s * 0.31, com.projecthero.mod.client.ironman.AttacheCaseRender.H * 0.5 * CASE_PX + 0.01,
				0.27);
	}

	/** Is the case split into halves at {@code age}? */
	private static boolean split(float age) {
		return age >= PlatformAttacheIntake.OPEN && age < PlatformAttacheIntake.CLOSE + 6f;
	}

	/** Half {@code s}'s centre at {@code age} (only while {@link #split}). */
	private static net.minecraft.world.phys.Vec3 halfAt(int s, float age) {
		if (age < PlatformAttacheIntake.SET_HALVES) {
			float o = smooth((age - PlatformAttacheIntake.OPEN) / (PlatformAttacheIntake.SET_HALVES - PlatformAttacheIntake.OPEN));
			return halfOfClosed(s, CASE_HOLD).lerp(halfOpenInAir(s), o);
		}
		if (age < PlatformAttacheIntake.CLOSE) {
			float d = smooth((age - PlatformAttacheIntake.SET_HALVES) / (PlatformAttacheIntake.PIECES - PlatformAttacheIntake.SET_HALVES));
			return halfOpenInAir(s).lerp(halfOnCorner(s), d).add(0, 0.06 * Math.sin(Math.PI * d), 0);
		}
		float c = smooth((age - PlatformAttacheIntake.CLOSE) / 6f);
		return halfOnCorner(s).lerp(halfOfClosed(s, CASE_REST), c).add(0, 0.05 * Math.sin(Math.PI * c), 0);
	}

	/** Half {@code s}'s swing (degrees): 0 closed .. 90 open, its inside facing the open front. */
	private static float halfTurn(float age) {
		if (age < PlatformAttacheIntake.SET_HALVES) {
			return 90f * smooth((age - PlatformAttacheIntake.OPEN) / (PlatformAttacheIntake.SET_HALVES - PlatformAttacheIntake.OPEN));
		}
		if (age < PlatformAttacheIntake.CLOSE) {
			return 90f;
		}
		return 90f * (1f - smooth((age - PlatformAttacheIntake.CLOSE) / 6f));
	}

	private void drawIntakeCase(IronManSuitPlatformBlockEntity be, float age, PoseStack pose, MultiBufferSource buffers, int light,
			boolean mk5) {
		org.joml.Matrix4f base = new org.joml.Matrix4f(pose.last().pose());
		float hw = com.projecthero.mod.client.ironman.AttacheCaseRender.HALF_W, h = com.projecthero.mod.client.ironman.AttacheCaseRender.H;
		float ht = com.projecthero.mod.client.ironman.AttacheCaseRender.HALF_T;
		if (!split(age)) {
			net.minecraft.world.phys.Vec3 c = closedAt(age);
			float k = age >= PlatformAttacheIntake.CLOSE + 6f ? 1f - smooth((age - PlatformAttacheIntake.CLOSE - 6f) / 6f) : 1f;
			if (k <= 0.02f) {
				return;
			}
			float tilt = age < 8f ? -0.45f * (1f - smooth(age / 8f)) : 0f; // set down tipped a little, then upright
			org.joml.Matrix4f m = new org.joml.Matrix4f(base).translate((float) c.x, (float) c.y, (float) c.z).rotateY((float) Math.PI)
					.rotateX(tilt).scale(CASE_PX * k);
			com.projecthero.mod.client.ironman.AttacheCaseRender.drawWhole(pose, buffers, light, m, mk5);
			return;
		}
		float turn = halfTurn(age);
		for (int s = -1; s <= 1; s += 2) {
			net.minecraft.world.phys.Vec3 p = halfAt(s, age);
			org.joml.Matrix4f m = new org.joml.Matrix4f(base).translate((float) p.x, (float) p.y, (float) p.z).rotateY((float) Math.PI)
					.scale(CASE_PX).rotateY((float) Math.toRadians(-s * turn)).translate(-s * hw * 0.5f, -h * 0.5f, 0f);
			com.projecthero.mod.client.ironman.AttacheCaseRender.drawHalf(pose, buffers, light, m, s, mk5);
			// the folded suit glowing inside the open half, until its arm has lifted the last piece out of it
			int arm = -s;
			float glowUntil = PlatformAttacheIntake.SET_HALVES;
			for (int k = 0; k < PlatformAttacheIntake.ORDER.length; k++) {
				int slot = PlatformAttacheIntake.ORDER[k];
				if (PlatformAttacheIntake.armOf(slot) == arm && !be.getItem(slot).isEmpty()) {
					glowUntil = Math.max(glowUntil, PlatformAttacheIntake.windowStart(k) + PlatformAttacheIntake.PIECE_WINDOW * 0.36f);
				}
			}
			if (turn > 20f && age < glowUntil) {
				float x0 = s > 0 ? 0.05f - 0.35f : -0.05f + 0.05f, x1 = s > 0 ? 0.05f - 0.05f : -0.05f + 0.35f;
				com.projecthero.mod.client.ironman.AttacheCaseRender.drawGlow(pose, buffers, m, x0, 1f, -ht + 0.5f, x1, h - 1f, ht - 0.5f, mk5);
			}
		}
	}

	/** Arm shoulders ride up out of the pad's front corners (as the welders) and fold back in at the end. */
	private static float armsUp(float age) {
		if (age < PlatformAttacheIntake.CLOSE + 6f) {
			return smooth((age - PlatformAttacheIntake.REACH) / 6f);
		}
		return 1f - smooth((age - PlatformAttacheIntake.CLOSE - 6f) / 7f);
	}

	private static net.minecraft.world.phys.Vec3 shoulder(int a, float age) {
		return new net.minecraft.world.phys.Vec3(a * 0.38, -0.12 + 0.30 * armsUp(age), 0.38);
	}

	private static net.minecraft.world.phys.Vec3 ready(int a, float age) {
		return new net.minecraft.world.phys.Vec3(a * 0.30, 0.55 + 0.02 * Math.sin(age * 0.3 + a), 0.42);
	}

	/** Where the jaws hold piece {@code slot} at the moment it goes onto the rack (the front of it, at its height). */
	private static net.minecraft.world.phys.Vec3 gripOf(int slot) {
		return new net.minecraft.world.phys.Vec3(PlatformAttacheIntake.armOf(slot) * 0.04, IronManSuitPlatformBlockEntity.SLOT_HEIGHT[slot],
				0.17);
	}

	/** The jaws on half {@code -a}'s outer face (arm {@code a} holds the half on its own side). */
	private static net.minecraft.world.phys.Vec3 onHalf(int a, float age) {
		float turn = halfTurn(age) / 90f;
		double out = Mth.lerp(turn, com.projecthero.mod.client.ironman.AttacheCaseRender.HALF_W * 0.5, com.projecthero.mod.client.ironman.AttacheCaseRender.HALF_T)
				* CASE_PX + 0.015;
		return halfAt(-a, age).add(a * out, 0, 0);
	}

	/** Into the open half on arm {@code a}'s corner, just over its inside. */
	private static net.minecraft.world.phys.Vec3 pick(int a) {
		return halfOnCorner(-a).add(0, com.projecthero.mod.client.ironman.AttacheCaseRender.H * 0.5 * CASE_PX + 0.03, -0.02);
	}

	/** Arm {@code a}'s jaw tip at {@code age}. */
	private static net.minecraft.world.phys.Vec3 tipOf(IronManSuitPlatformBlockEntity be, int a, float age) {
		net.minecraft.world.phys.Vec3 sh = shoulder(a, age);
		net.minecraft.world.phys.Vec3 tucked = sh.add(-a * 0.05, 0.12, -0.05);
		float hw = com.projecthero.mod.client.ironman.AttacheCaseRender.HALF_W, h = com.projecthero.mod.client.ironman.AttacheCaseRender.H;
		if (age < PlatformAttacheIntake.REACH) {
			return tucked;
		}
		if (age < PlatformAttacheIntake.OPEN) {
			net.minecraft.world.phys.Vec3 c = closedAt(age);
			net.minecraft.world.phys.Vec3 grip = c.add(a * (hw * CASE_PX + 0.015), h * 0.5 * CASE_PX, 0);
			float g = smooth((age - PlatformAttacheIntake.REACH - 2f) / 9f);
			return tucked.lerp(grip, g);
		}
		if (age < PlatformAttacheIntake.PIECES) {
			return onHalf(a, age);
		}
		if (age < PlatformAttacheIntake.CLOSE) {
			for (int k = 0; k < PlatformAttacheIntake.ORDER.length; k++) {
				int slot = PlatformAttacheIntake.ORDER[k];
				if (PlatformAttacheIntake.armOf(slot) != a || be.getItem(slot).isEmpty()) {
					continue;
				}
				float f = (age - PlatformAttacheIntake.windowStart(k)) / PlatformAttacheIntake.PIECE_WINDOW;
				if (f < 0f || f >= 1f) {
					continue;
				}
				net.minecraft.world.phys.Vec3 from = k == 0 ? onHalf(a, PlatformAttacheIntake.PIECES) : ready(a, age);
				net.minecraft.world.phys.Vec3 into = pick(a), onto = gripOf(slot);
				if (f < 0.3f) {
					return from.lerp(into, smooth(f / 0.3f));
				}
				if (f < 0.4f) {
					return into.add(0, -0.03 * Math.sin(Math.PI * (f - 0.3f) / 0.1f), 0);
				}
				if (f < 0.75f) {
					float e = smooth((f - 0.4f) / 0.35f);
					return into.lerp(onto, e).add(0, 0.10 * Math.sin(Math.PI * e), 0.08 * Math.sin(Math.PI * e));
				}
				return onto.lerp(ready(a, age), smooth((f - 0.75f) / 0.25f));
			}
			if (age < PlatformAttacheIntake.PIECES + 4f) {
				return onHalf(a, PlatformAttacheIntake.PIECES).lerp(ready(a, age), smooth((age - PlatformAttacheIntake.PIECES) / 4f));
			}
			return ready(a, age);
		}
		if (age < PlatformAttacheIntake.CLOSE + 6f) {
			// back down onto the halves, swinging them shut
			float g = smooth((age - PlatformAttacheIntake.CLOSE) / 3f);
			return ready(a, age).lerp(onHalf(a, age), g);
		}
		net.minecraft.world.phys.Vec3 c = closedAt(age);
		net.minecraft.world.phys.Vec3 grip = c.add(a * (hw * CASE_PX + 0.015), h * 0.5 * CASE_PX, 0);
		return grip.lerp(tucked, smooth((age - PlatformAttacheIntake.CLOSE - 6f) / 5f));
	}

	private void drawIntakeArms(IronManSuitPlatformBlockEntity be, float age, PoseStack pose, MultiBufferSource buffers, int light) {
		float up = armsUp(age);
		if (up <= 0.001f && age > PlatformAttacheIntake.REACH) {
			return;
		}
		float s = ARM_SCALE * (0.2f + 0.8f * up); // they unfold out of the pad hatch as they rise
		for (int a = -1; a <= 1; a += 2) {
			net.minecraft.world.phys.Vec3 sh = shoulder(a, age), tip = tipOf(be, a, age);
			pose.pushPose();
			pose.scale(s, s, s);
			StarkGantryRenderer.drawWeldingArm(pose, buffers, light, sh.scale(1.0 / s), tip.scale(1.0 / s),
					new net.minecraft.world.phys.Vec3(a * 0.8, 0.6, 0.6));
			pose.popPose();
		}
	}

	/** The piece in an arm's jaws: lifted out of the half small, growing to full size as it reaches its place on the rack. */
	private void drawCarried(IronManSuitPlatformBlockEntity be, Level level, float age, float partialTick, PoseStack pose,
			MultiBufferSource buffers, int light) {
		for (int k = 0; k < PlatformAttacheIntake.ORDER.length; k++) {
			int slot = PlatformAttacheIntake.ORDER[k];
			ItemStack piece = be.getItem(slot);
			float f = (age - PlatformAttacheIntake.windowStart(k)) / PlatformAttacheIntake.PIECE_WINDOW;
			if (piece.isEmpty() || f < 0.33f || age >= PlatformAttacheIntake.placeAt(slot)) {
				continue;
			}
			int a = PlatformAttacheIntake.armOf(slot);
			ArmorStand carry = CARRY.computeIfAbsent(be, x -> makeStand(level));
			for (int i = 0; i < 4; i++) {
				ItemStack want = i == slot ? piece : ItemStack.EMPTY;
				if (!ItemStack.matches(carry.getItemBySlot(SLOTS[i]), want)) {
					carry.setItemSlot(SLOTS[i], want);
				}
			}
			float e = smooth((f - 0.33f) / 0.42f);
			float g = 0.4f + 0.6f * e;
			net.minecraft.world.phys.Vec3 tip = tipOf(be, a, age), grip = gripOf(slot);
			pose.pushPose();
			pose.translate(tip.x, tip.y, tip.z);
			pose.mulPose(Axis.YP.rotationDegrees(a * 35f * (1f - e)));
			pose.scale(g, g, g);
			pose.translate(-grip.x, -grip.y, -grip.z);
			pose.scale(RACK_SCALE, RACK_SCALE, RACK_SCALE);
			Minecraft.getInstance().getEntityRenderDispatcher().render(carry, 0.0, 0.0, 0.0, 0.0f, partialTick, pose, buffers, light);
			pose.popPose();
		}
	}

	/** v0.16.7 (user): one display stack per packed item (render thread only). */
	private static final Map<net.minecraft.world.item.Item, ItemStack> CASES = new java.util.HashMap<>();

	/** v0.16.7 (user): the first frame any stage of {@code form}'s build starts. */
	private static int firstFrame(com.projecthero.mod.ironman.suit.PortableForm form) {
		int first = Integer.MAX_VALUE;
		for (int st = 0; st < com.projecthero.mod.ironman.gantry.GantryTimeline.STAGES; st++) {
			first = Math.min(first, form.firstAppear(st));
		}
		return first == Integer.MAX_VALUE ? 0 : first;
	}

	private static float smooth(float x) {
		x = Math.max(0f, Math.min(1f, x));
		return x * x * (3f - 2f * x);
	}

	private static ArmorStand makeStand(Level level) {
		ArmorStand stand = new ArmorStand(level, 0, 0, 0);
		stand.setInvisible(true); // only the armour shows
		stand.setNoBasePlate(true);
		stand.setShowArms(true);
		stand.setNoGravity(true);
		stand.setYRot(0f);
		stand.yBodyRot = 0f;
		stand.yHeadRot = 0f;
		return stand;
	}
}
