package com.projecthero.mod.client.render;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.client.ironman.IronManGantryPlates;
import com.projecthero.mod.client.ironman.IronManInnerFrame;
import com.projecthero.mod.ironman.gantry.GantryTimeline;
import com.projecthero.mod.ironman.gantry.StarkGantryFloorBlockEntity;
import com.projecthero.mod.ironman.gantry.WalkOff;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Draws a running Stark Gantry from its centre tile ({@link StarkGantryFloorBlockEntity}), every frame a pure function of the
 * synced start tick ({@link GantryTimeline}), so every viewer sees the same thing:
 * <ul>
 *   <li>the <b>hatch panels</b> of the open tiles (wearer's left, right, front, behind) sliding apart under the neighbouring
 *       tiles, and the <b>lift pad</b> on its ram raising the wearer half a block -- textured from the floor's own top texture so
 *       a shut hatch looks exactly like the floor;</li>
 *   <li>three <b>arm masts</b> telescoping up out of the side hatches and the rear one, each with a robotic arm (two-bone IK:
 *       shoulder hub, upper arm with hydraulic ram and status lamp, forearm, two-jaw tool head);</li>
 *   <li>v0.18.11 (user: "to match more what happens in the video"): what the arms do ({@link Task}). The side arms bring the leg
 *       shells, run a <b>ring</b> up each arm and close the helmet's halves, the rear arm brings the spine, the faceplate and the
 *       Hydro's dome, and the <b>front lift</b> pushes the chest plate home on two rams. The suit's parts themselves are the worn
 *       armour's own plates, drawn with the wearer ({@code IronManGantryPlates}) off the same timetable -- here only the machine.</li>
 * </ul>
 * The machine is drawn in a frame that faces the way the wearer does (local -Z = forward, +X = their right).
 */
public class StarkGantryRenderer implements BlockEntityRenderer<StarkGantryFloorBlockEntity> {
	private static final ResourceLocation TOP = ResourceLocation.fromNamespaceAndPath("projecthero", "block/stark_gantry_floor_top");
	private static final ResourceLocation SIDE = ResourceLocation.fromNamespaceAndPath("projecthero", "block/stark_gantry_floor_side");
	private static final ResourceLocation PIT = ResourceLocation.fromNamespaceAndPath("projecthero", "block/stark_gantry_floor_pit");

	/** Upper-arm and forearm lengths (blocks); wrist -> the middle of the jaws. */
	private static final double L1 = 15.0 / 16.0;
	private static final double L2 = 15.0 / 16.0;
	private static final double JAW = 6.0 / 16.0;
	/** Mast foot (the pit floor) and shoulder height sunk / up, local frame (y 0 = the floor's top). */
	private static final double MAST_FOOT = -15.0 / 16.0;
	private static final double SHOULDER_DOWN = -1.05;
	private static final double SHOULDER_UP = 1.2;
	/**
	 * v0.17.7, the third arm: the rear mast stands at the back of the tile behind the wearer and telescopes higher than the
	 * side masts (its shoulder level with the wearer's neck, so it works over their back); its own small lift comes up
	 * between it and the wearer. Local frame: +Z = behind.
	 */
	private static final double BACK_MAST_Z = 1.28;
	private static final double SHOULDER_UP_BACK = 2.1;
	private static final double REAR_LIFT_Z = 0.78;
	private static final float REAR_PAD = 4.5f / 16f;
	private static final float FRONT_PAD = 5.5f / 16f;
	private static ModelPart hub, link, piston, lamp, palm, finger;

	public static final ResourceLocation ARM_TEXTURE =
			ResourceLocation.fromNamespaceAndPath("projecthero", "textures/block/suit_platform_arm.png");

	private static void bakeArmParts() {
		if (hub != null) {
			return;
		}
		// texOffs / sizes must match scratchpad/gen_v0151_platform_arms.js (the arm texture is shared with v0.15.1)
		hub = part(CubeListBuilder.create().texOffs(16, 0).addBox(-2, -2, -2, 4, 4, 4));
		link = part(CubeListBuilder.create().texOffs(0, 10).addBox(-1.5f, -1.5f, 0, 3, 3, 15));
		piston = part(CubeListBuilder.create().texOffs(36, 10).addBox(-0.5f, -0.5f, 0, 1, 1, 10));
		lamp = part(CubeListBuilder.create().texOffs(36, 22).addBox(-0.5f, -0.5f, 0, 1, 1, 6));
		palm = part(CubeListBuilder.create().texOffs(32, 0).addBox(-2.5f, -2.5f, 0, 5, 5, 2));
		finger = part(CubeListBuilder.create().texOffs(46, 0).addBox(-0.5f, -1, 0, 1, 2, 5));
	}

	private static ModelPart part(CubeListBuilder cubes) {
		MeshDefinition mesh = new MeshDefinition();
		mesh.getRoot().addOrReplaceChild("p", cubes, PartPose.ZERO);
		return LayerDefinition.create(mesh, 64, 64).bakeRoot().getChild("p");
	}

	/** One arm's pose: wrist position, clamp direction, jaw opening 0..1, elbow pole. */
	private record ArmPose(Vec3 wrist, Vec3 dir, float open, Vec3 pole, float roll) {
		ArmPose(Vec3 wrist, Vec3 dir, float open, Vec3 pole) {
			this(wrist, dir, open, pole, 0f);
		}

		ArmPose lerp(ArmPose o, float f) {
			return new ArmPose(lerpV(wrist, o.wrist, f), nlerp(dir, o.dir, f), Mth.lerp(f, open, o.open), nlerp(pole, o.pole, f),
					f > 0.5f ? o.roll : roll);
		}
	}

	public StarkGantryRenderer(BlockEntityRendererProvider.Context context) {
	}

	@Override
	public boolean shouldRenderOffScreen(StarkGantryFloorBlockEntity be) {
		return true; // the arms reach well outside the block's own box
	}

	@Override
	public int getViewDistance() {
		return 96;
	}

	@Override
	public void render(StarkGantryFloorBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers,
			int packedLight, int packedOverlay) {
		Level level = be.getLevel();
		if (level == null || !be.running()) {
			return;
		}
		if (be.mode() == StarkGantryFloorBlockEntity.MODE_WALK) {
			renderWalk(be, level, partialTick, pose, buffers);
			return;
		}
		GantryTimeline.Plan plan = be.plan();
		float time = level.getGameTime() + partialTick;
		float f = be.frameAt(partialTick);
		BlockPos pos = be.getBlockPos();
		int light = LevelRenderer.getLightColor(level, pos.above());
		Direction facing = be.facing();

		// ---- hatch panels + the lift pad (world-aligned block frame) ----
		VertexConsumer blocks = buffers.getBuffer(RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS));
		var atlas = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS);
		TextureAtlasSprite top = atlas.apply(TOP);
		TextureAtlasSprite side = atlas.apply(SIDE);
		TextureAtlasSprite pit = atlas.apply(PIT);
		float hatch = GantryTimeline.hatch(f, plan);
		for (BlockPos h : be.hatches()) {
			int dx = h.getX() - pos.getX();
			int dz = h.getZ() - pos.getZ();
			pose.pushPose();
			pose.translate(dx, 0, dz);
			drawPanels(pose, blocks, top, side, h.equals(pos.relative(facing)) ? GantryTimeline.frontHatch(f, plan) : hatch, dx != 0, LevelRenderer.getLightColor(level, h.above()));
			pose.popPose();
		}
		drawLift(pose, blocks, top, side, pit, GantryTimeline.lift(f, plan), light);

		// ---- the arms, the elevator and the part in flight (the wearer's frame) ----
		float theta = 180f - facing.toYRot();
		Vec3 origin = new Vec3(pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5);
		pose.pushPose();
		pose.translate(0.5, 1.0, 0.5);
		pose.mulPose(Axis.YP.rotationDegrees(theta));

		float rise = GantryTimeline.rise(f, plan);
		double sh = Mth.lerp(rise, SHOULDER_DOWN, SHOULDER_UP);
		// v0.17.7: the two side masts and the rear mast (ARM_RIGHT / ARM_LEFT / ARM_BACK)
		Vec3[] shoulder = { new Vec3(1, sh, 0), new Vec3(-1, sh, 0), new Vec3(0, Mth.lerp(rise, SHOULDER_DOWN, SHOULDER_UP_BACK), BACK_MAST_Z) };
		Vec3[] foot = { new Vec3(1, MAST_FOOT, 0), new Vec3(-1, MAST_FOOT, 0), new Vec3(0, MAST_FOOT, BACK_MAST_Z) };
		float unfold = GantryTimeline.unfold(f, plan);
		ArmPose[] readyA = new ArmPose[GantryTimeline.ARMS];
		for (int a = 0; a < GantryTimeline.ARMS; a++) {
			readyA[a] = folded(a, shoulder[a]).lerp(ready(a, shoulder[a]), unfold);
		}
		float lift = GantryTimeline.lift(f, plan);
		boolean own = level.getEntity(be.playerEntity()) instanceof Player pl && IronManGantryPlates.armsRound(pl) != GantryTimeline.OUT_Y;
		Work w = new Work(plan, f, lift, own ? 0.34 : GantryTimeline.OUT_Y);
		bakeArmParts();
		VertexConsumer arms = buffers.getBuffer(RenderType.entityCutoutNoCull(ARM_TEXTURE));
		List<Vec3> sparks = new ArrayList<>();
		for (int a = 0; a < GantryTimeline.ARMS; a++) {
			ArmPose p = readyA[a];
			for (Task task : tasks(a, plan)) {
				p = task.apply(p, shoulder[a], w, sparks);
			}
			drawMast(pose, arms, light, foot[a], shoulder[a]);
			drawArm(pose, arms, light, shoulder[a], p);
		}
		if (plan.has(GantryTimeline.CHEST)) {
			drawRings(pose, buffers, light, w);
			float rams = GantryTimeline.rams(f, plan);
			if (rams > 0.9f && (plan.up() || f - plan.chest() < GantryTimeline.OFF_FRONT)) {
				sparks.add(new Vec3(level.random.nextFloat() * 0.4 - 0.2, lift + 1.35, -0.2));
			}
		}
		// re-fetched: asking the buffer source for the arms' render type ended the block-atlas batch ("Not building!")
		VertexConsumer floorVc = buffers.getBuffer(RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS));
		int frontLight = LevelRenderer.getLightColor(level, pos.relative(facing).above());
		int rearLight = LevelRenderer.getLightColor(level, pos.relative(facing.getOpposite()).above());
		double front = GantryTimeline.pad(true, f, plan);
		drawElevator(pose, floorVc, top, side, front, 0, -1, FRONT_PAD, frontLight);
		if (front > GantryTimeline.PAD_DOWN + 0.02) {
			drawRams(pose, floorVc, side, pit, front, w, frontLight);
		}
		drawElevator(pose, floorVc, top, side, GantryTimeline.pad(false, f, plan), 0, REAR_LIFT_Z, REAR_PAD, rearLight);
		sidePads(pose, floorVc, top, side, w, light);

		for (Vec3 s : sparks) {
			if (level.random.nextFloat() < 0.35f) {
				Vec3 at = origin.add(toWorldRel(s, theta));
				level.addParticle(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, (level.random.nextFloat() - 0.5f) * 0.12f,
						level.random.nextFloat() * 0.08f, (level.random.nextFloat() - 0.5f) * 0.12f);
			}
		}
		pose.popPose();
	}

	// ---------------- v0.18.11: walking it off ----------------

	/** Where a pair of arms takes hold, per {@link WalkOff} stage: sideways (each to its own side), up, back -- pixels from between his feet. */
	private static final double[][] WALK_HOLD = { { 4.7, 28, 1 }, { 7.4, 17.5, 1 }, { 4.6, 19, -3 }, { 2.6, 18, 3.2 }, { 4.6, 8.5, 0.5 } };
	private static final double WALK_MAST_X = 0.27, WALK_MAST_Z = 0.12;

	/** The walk-off: the arms of each tile he has left at work on him as he goes, and the boots' pad in the last one. */
	private static void renderWalk(StarkGantryFloorBlockEntity be, Level level, float partialTick, PoseStack pose, MultiBufferSource buffers) {
		WalkOff.State w = be.walk();
		float t = be.walkTime(partialTick);
		BlockPos pos = be.getBlockPos();
		Direction facing = be.facing();
		Vec3 stand = be.standAt();
		var man = level.getEntity(be.playerEntity());
		Vec3 at = man == null ? stand : man.getPosition(partialTick);
		double p = be.along(at), lat = be.beside(at), up = at.y - stand.y;
		var atlas = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS);
		TextureAtlasSprite top = atlas.apply(TOP), side = atlas.apply(SIDE), pit = atlas.apply(PIT);
		float theta = 180f - facing.toYRot();
		bakeArmParts();
		for (int s = 0; s < WalkOff.STAGES; s++) {
			float a = w.age(s, t);
			if (a < 0f) {
				continue;
			}
			BlockPos tile = pos.relative(facing, s == WalkOff.BOOTS ? WalkOff.LAST : s);
			int light = LevelRenderer.getLightColor(level, tile.above());
			VertexConsumer blocks = buffers.getBuffer(RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS));
			pose.pushPose();
			pose.translate(tile.getX() - pos.getX(), 0, tile.getZ() - pos.getZ());
			if (s == WalkOff.BOOTS) {
				if (w.sinceOut(t) < WalkOff.BOOTS_END) {
					drawLift(pose, blocks, top, side, pit, -0.75f * WalkOff.pad(w.sinceOut(t)), light);
				}
				pose.popPose();
				continue;
			}
			if (a >= WalkOff.END) {
				pose.popPose();
				continue;
			}
			drawPanels(pose, blocks, top, side, WalkOff.hatch(a), facing.getAxis() == Direction.Axis.X, light);
			pose.translate(0.5, 1.0, 0.5);
			pose.mulPose(Axis.YP.rotationDegrees(theta));
			VertexConsumer arms = buffers.getBuffer(RenderType.entityCutoutNoCull(ARM_TEXTURE));
			float rise = WalkOff.rise(a);
			double[] h = WALK_HOLD[s];
			double y = Mth.lerp(rise, SHOULDER_DOWN, s == WalkOff.LEGS ? 0.75 : s == WalkOff.HELM ? 1.45 : 1.2);
			for (int d = 1; d >= -1; d -= 2) {
				Vec3 foot = new Vec3(d * WALK_MAST_X, MAST_FOOT, WALK_MAST_Z), shoulder = new Vec3(d * WALK_MAST_X, y, WALK_MAST_Z);
				float[] c = WalkOff.carry(s, Math.min(a, WalkOff.DOWN - 0.01f), p, lat, d);
				Vec3 hold = new Vec3(lat + d * (h[0] / 16 + c[0]), up + h[1] / 16 + c[1], s - p + h[2] / 16 + c[2]);
				float open = a < WalkOff.GRIP ? 1f - GantryTimeline.smooth((a - WalkOff.GRIP + 3) / 3f) : 0f;
				ArmPose rest = folded(d > 0 ? GantryTimeline.ARM_RIGHT : GantryTimeline.ARM_LEFT, shoulder);
				float turn = GantryTimeline.smooth((a - WalkOff.GRIP) / 3f);
				ArmPose g = grip(shoulder, hold, open);
				g = new ArmPose(g.wrist(), g.dir(), g.open(), new Vec3(d * 0.9, 0.8, 0.3), turn * Mth.TWO_PI);
				drawMast(pose, arms, light, foot, shoulder);
				drawArm(pose, arms, light, shoulder, rest.lerp(g, GantryTimeline.smooth((a - 1f) / (WalkOff.GRIP - 1f))));
				if (turn > 0f && turn < 1f && level.random.nextFloat() < 0.35f) {
					Vec3 o = new Vec3(tile.getX() + 0.5, tile.getY() + 1.0, tile.getZ() + 0.5).add(toWorldRel(hold, theta));
					level.addParticle(ParticleTypes.ELECTRIC_SPARK, o.x, o.y, o.z, (level.random.nextFloat() - 0.5f) * 0.12f,
							level.random.nextFloat() * 0.08f, (level.random.nextFloat() - 0.5f) * 0.12f);
				}
			}
			pose.popPose();
		}
	}

	// ---------------- v0.18.11: what the arms do ----------------

	/** This frame: the plan, the tick, the lift's height and how far round from straight ahead he holds his arms. */
	private record Work(GantryTimeline.Plan plan, float t, float lift, double round) {
		/** A point on the body (pixels from between his feet; {@code z} back), moved with part {@code c}; null while that is under the floor. */
		Vec3 on(int c, double x, double y, double z) {
			float[] k = GantryTimeline.carry(c, t, plan);
			double side = x < 0 ? -1 : 1;
			return k == null ? null : new Vec3(x / 16 + k[0] * side, lift + y / 16 + k[1], z / 16 + k[2]);
		}

		/** The middle of the arm ring on side {@code s} (1 = his right); null while it is stowed. */
		Vec3 ring(int s) {
			float[] r = GantryTimeline.ring(t, plan);
			if (r == null) {
				return null;
			}
			double[] p = GantryTimeline.armPoint(s > 0, r[1], round);
			Vec3 home = new Vec3(s * 0.92, -0.72, -0.24);
			return lerpV(home, new Vec3(p[0], lift + p[1], p[2]), r[0]);
		}
	}

	private interface Hold {
		/** The point between the jaws, or null (the part is not there to be held). */
		Vec3 at(Work w);
	}

	/**
	 * One job of one arm: it sets off at {@code reach}, has hold from {@code grip} to {@code free} (following the part wherever the
	 * timetable takes it) and is back at its hover at {@code end}; from {@code lock} the tool head turns once round, sparking.
	 */
	private record Task(float reach, float grip, float free, float end, float lock, Hold hold) {
		ArmPose apply(ArmPose from, Vec3 shoulder, Work w, List<Vec3> sparks) {
			float t = w.t();
			if (t <= reach || t >= end) {
				return from;
			}
			Vec3 at = hold.at(w);
			if (at == null) { // still (or already) under the floor: over the place it comes up at
				float edge = t < grip ? grip : free;
				at = hold.at(new Work(w.plan(), edge, w.lift(), w.round()));
				if (at == null) {
					return from;
				}
			}
			float open = t < grip ? 1f - GantryTimeline.smooth((t - grip + 3) / 3f) : GantryTimeline.smooth((t - free) / 3f);
			float turn = GantryTimeline.smooth((t - lock) / 6f);
			if (turn > 0f && turn < 1f) {
				sparks.add(at);
			}
			ArmPose g = StarkGantryRenderer.grip(shoulder, at, open);
			// a short stab forward as the bolts go in
			double push = turn > 0f && turn < 1f ? 0.05 * Math.sin(Math.PI * turn) : 0;
			g = new ArmPose(g.wrist().add(g.dir().scale(push)), g.dir(), g.open(), g.pole(), turn * Mth.TWO_PI);
			return from.lerp(g, GantryTimeline.smooth((t - reach) / (grip - reach)) * (1f - GantryTimeline.smooth((t - free) / (end - free))));
		}
	}

	private static List<Task> tasks(int arm, GantryTimeline.Plan p) {
		List<Task> l = new ArrayList<>(3);
		boolean up = p.up();
		if (arm == GantryTimeline.ARM_BACK) {
			Hold spine = w -> w.on(GantryTimeline.C_BACK, 0, 20, 3.4);
			Hold face = w -> {
				Vec3 v = w.on(GantryTimeline.C_FACE, 0, 32.4, -3.6);
				// it pushes the plate down as that swings shut
				return v == null ? null : v.add(0, 0.12 * (1 - GantryTimeline.face(w.t(), w.plan())), -0.1 * (1 - GantryTimeline.face(w.t(), w.plan())));
			};
			Hold dome = w -> w.on(GantryTimeline.C_DOME, 0, 34, 0);
			if (up) {
				if (p.has(GantryTimeline.CHEST)) {
					float c = p.chest();
					l.add(new Task(c - 5, c + GantryTimeline.BACK_GRIP, c + 24, c + 32, c + GantryTimeline.BACK_FIT, spine));
				}
				if (p.has(GantryTimeline.HEAD)) {
					float h = p.head();
					l.add(new Task(h, h + GantryTimeline.FACE_GRIP, h + GantryTimeline.FACE_SHUT + 1, h + 38, 1e9f, face));
				}
				if (p.dome()) {
					float d = p.domeAt();
					l.add(new Task(d + 1, d + GantryTimeline.DOME_GRIP, d + GantryTimeline.DOME_FIT + 1, d + 28, 1e9f, dome));
				}
			} else {
				if (p.dome()) {
					float d = p.domeAt();
					l.add(new Task(d - 6, d + GantryTimeline.OFF_DOME_GRIP - 1, d + GantryTimeline.OFF_DOME_PAD, d + 20, 1e9f, dome));
				}
				if (p.has(GantryTimeline.HEAD)) {
					float h = p.head();
					l.add(new Task(h - (p.dome() ? 1 : 6), h + GantryTimeline.OFF_FACE_GRIP - 1, h + GantryTimeline.OFF_FACE_PAD, h + 26, 1e9f, face));
				}
				if (p.has(GantryTimeline.CHEST)) {
					float c = p.chest();
					l.add(new Task(c + 23, c + GantryTimeline.OFF_BACK_GRIP - 3, c + GantryTimeline.OFF_BACK_PAD, c + 52, c + 30, spine));
				}
			}
			return l;
		}
		int s = arm == GantryTimeline.ARM_RIGHT ? 1 : -1;
		Hold leg = w -> w.on(GantryTimeline.C_LEG, s * 4.6, 8.5, 0);
		Hold ring = w -> {
			Vec3 v = w.ring(s);
			return v == null ? null : v.add(s * 0.24, 0.02, 0.06);
		};
		Hold helm = w -> w.on(GantryTimeline.C_HELM, s * 4.7, 28, 0.5);
		if (up) {
			if (p.has(GantryTimeline.LEGS)) {
				float c = p.low();
				l.add(new Task(c - 3, c + GantryTimeline.LEG_GRIP, c + GantryTimeline.LEG_BOLT + 1, c + 35, c + GantryTimeline.LEG_FIT, leg));
			}
			if (p.has(GantryTimeline.CHEST)) {
				float c = p.chest();
				l.add(new Task(c + 12, c + GantryTimeline.RING_GRIP, c + GantryTimeline.RING_GONE - 1, c + 58, c + GantryTimeline.RING_SHOULDER - 3, ring));
			}
			if (p.has(GantryTimeline.HEAD)) {
				float h = p.head();
				l.add(new Task(h + 6, h + GantryTimeline.HELM_GRIP, h + 27, h + 34, h + GantryTimeline.HELM_FIT, helm));
			}
		} else {
			if (p.has(GantryTimeline.HEAD)) {
				float h = p.head();
				l.add(new Task(h - 6, h + GantryTimeline.OFF_HELM_GRIP - 1, h + GantryTimeline.OFF_HELM_HATCH, h + 20, h - 1, helm));
			}
			if (p.has(GantryTimeline.CHEST)) {
				float c = p.chest();
				l.add(new Task(c - 1, c + GantryTimeline.OFF_RING_GRIP, c + GantryTimeline.OFF_RING_GONE - 1, c + 40, 1e9f, ring));
			}
			if (p.has(GantryTimeline.LEGS)) {
				float c = p.low();
				l.add(new Task(c - 6, c + GantryTimeline.OFF_LEG_GRIP - 1, c + GantryTimeline.OFF_LEG_HATCH, c + 23, c + 2, leg));
			}
		}
		return l;
	}

	/** The two arm rings: a square steel collar round each arm with a lit inner edge. */
	private static void drawRings(PoseStack pose, MultiBufferSource buffers, int light, Work w) {
		float[] r = GantryTimeline.ring(w.t(), w.plan());
		if (r == null) {
			return;
		}
		for (int s = -1; s <= 1; s += 2) {
			Vec3 c = w.ring(s);
			double[] a = GantryTimeline.armPoint(s > 0, 0, w.round()), b = GantryTimeline.armPoint(s > 0, 10, w.round());
			Vec3 along = new Vec3(b[0] - a[0], b[1] - a[1], b[2] - a[2]).normalize();
			pose.pushPose();
			align(pose, c, c.add(nlerp(new Vec3(0, 0, -1), along, r[0])));
			VertexConsumer vc = IronManInnerFrame.steel(buffers);
			float in = 0.205f, out = 0.275f, h = 0.075f;
			PoseStack.Pose p = pose.last();
			collar(p, vc, light, in, out, h, 56, 16, 64, 20);
			// four clamp blocks at the corners
			for (int i = 0; i < 4; i++) {
				float x = (i & 1) == 0 ? -out : out, y = (i & 2) == 0 ? -out : out;
				IronManInnerFrame.box(p, vc, light, x - 0.045f, y - 0.045f, -0.11f, x + 0.045f, y + 0.045f, 0.11f, 56, 20, 60, 24);
			}
			boolean at = r[0] > 0.98f;
			VertexConsumer lampVc = buffers.getBuffer(RenderType.entityCutoutNoCull(ARM_TEXTURE));
			// the status lamps' lit texels, round the inside
			for (int i = 0; i < 4; i++) {
				pose.pushPose();
				pose.mulPose(Axis.ZP.rotationDegrees(90f * i));
				pose.translate(0, -in - 0.004, 0);
				pose.mulPose(Axis.YP.rotationDegrees(90f));
				pose.translate(0, 0, -in);
				pose.scale(0.7f, 0.5f, in * 2f / (6f / 16f));
				lamp.render(pose, lampVc, at ? LightTexture.FULL_BRIGHT : light, OverlayTexture.NO_OVERLAY);
				pose.popPose();
			}
			pose.popPose();
		}
	}

	private static void collar(PoseStack.Pose p, VertexConsumer vc, int light, float in, float out, float h, int u0, int v0, int u1, int v1) {
		IronManInnerFrame.box(p, vc, light, -out, in, -h, out, out, h, u0, v0, u1, v1);
		IronManInnerFrame.box(p, vc, light, -out, -out, -h, out, -in, h, u0, v0, u1, v1);
		IronManInnerFrame.box(p, vc, light, -out, -in, -h, -in, in, h, u0, v0, u1, v1);
		IronManInnerFrame.box(p, vc, light, in, -in, -h, out, in, h, u0, v0, u1, v1);
	}

	/** The front lift's fork: two thin posts on the pad (they slide down into it as it sinks) with two rams that push the chest plate back onto him. */
	private static void drawRams(PoseStack pose, VertexConsumer vc, TextureAtlasSprite side, TextureAtlasSprite pit, double pad, Work w, int light) {
		float k = (float) ((pad - GantryTimeline.PAD_DOWN) / (GantryTimeline.FRONT_PAD_UP - GantryTimeline.PAD_DOWN));
		float y = 1.87f - 2.4f * (1f - k), rams = GantryTimeline.rams(w.t(), w.plan());
		float rest = -1.1f, tip = Mth.lerp(rams, rest, -0.2f);
		float[] c = GantryTimeline.carry(GantryTimeline.C_FRONT, w.t(), w.plan());
		if (c != null && rams > 0f) {
			tip = Math.min(tip, -0.2f + c[2]);
		}
		box(pose, vc, -0.17f, y - 0.03f, -1.21f, 0.17f, y + 0.02f, -1.16f, pit, 0.2f, 0.6f, 0.3f, 0.7f, pit, light);
		for (int s = -1; s <= 1; s += 2) {
			float x = s * 0.14f;
			box(pose, vc, x - 0.03f, (float) pad - 0.03f, -1.22f, x + 0.03f, y + 0.04f, -1.16f, side, 0.3f, 0f, 0.4f, 0.2f, side, light);
			box(pose, vc, x - 0.045f, y - 0.045f, -1.16f, x + 0.045f, y + 0.045f, rest + 0.12f, pit, 0.2f, 0.6f, 0.3f, 0.7f, pit, light);
			box(pose, vc, x - 0.025f, y - 0.025f, rest, x + 0.025f, y + 0.025f, tip, side, 0.3f, 0f, 0.4f, 0.2f, side, light);
			box(pose, vc, x - 0.05f, y - 0.05f, tip - 0.03f, x + 0.05f, y + 0.05f, tip, side, 0.3f, 0f, 0.4f, 0.2f, side, light);
		}
	}

	/** The small lifts in the side hatches: under a leg shell or a helmet half until the arm has it, and there to take it back. */
	private static void sidePads(PoseStack pose, VertexConsumer vc, TextureAtlasSprite top, TextureAtlasSprite side, Work w, int light) {
		GantryTimeline.Plan p = w.plan();
		for (int c : new int[] { GantryTimeline.C_LEG, GantryTimeline.C_HELM }) {
			boolean legs = c == GantryTimeline.C_LEG;
			if (!p.has(legs ? GantryTimeline.LEGS : GantryTimeline.HEAD)) {
				continue;
			}
			float at = legs ? p.low() + (p.up() ? 10 : GantryTimeline.OFF_LEG_HATCH) : p.head() + (p.up() ? 14 : GantryTimeline.OFF_HELM_HATCH);
			double x = legs ? 1.9 : 2.2, y = legs ? 0 : 24;
			// where the part stands when the arm takes it (or sets it down), and how far the pad is from being there
			boolean riding = p.up() ? w.t() < at : w.t() > at;
			Vec3 v = (riding ? w : new Work(p, at, w.lift(), w.round())).on(c, x, y, 0);
			if (v == null) {
				continue;
			}
			double h = v.y - 0.02;
			if (!riding) {
				h = Mth.lerp(GantryTimeline.smooth(Math.abs(w.t() - at) / 7f), h, GantryTimeline.PAD_DOWN);
			}
			if (h > GantryTimeline.PAD_DOWN + 0.01) {
				for (int s = -1; s <= 1; s += 2) {
					drawElevator(pose, vc, top, side, h, s * v.x, v.z, 2.2f / 16f, light);
				}
			}
		}
	}

	// ---------------- the floor parts (block-atlas quads) ----------------

	/**
	 * The two panels of an open hatch, sliding apart along the axis that leads away from the lift (so they disappear
	 * under the shut tiles either side, never into the open centre). Textured from the floor top at their shut place.
	 */
	private static void drawPanels(PoseStack pose, VertexConsumer vc, TextureAtlasSprite top, TextureAtlasSprite side,
			float open, boolean slideAlongZ, int light) {
		float y0 = 14.5f / 16f;
		float y1 = 15.5f / 16f;
		float s = open * 7f / 16f;
		for (int half = 0; half < 2; half++) {
			float a0 = half == 0 ? 1f / 16f : 8f / 16f;
			float a1 = half == 0 ? 8f / 16f : 15f / 16f;
			float shift = half == 0 ? -s : s;
			float b0 = 1f / 16f;
			float b1 = 15f / 16f;
			if (slideAlongZ) {
				box(pose, vc, b0, y0, a0 + shift, b1, y1, a1 + shift, top, b0, a0, b1, a1, side, light);
			} else {
				box(pose, vc, a0 + shift, y0, b0, a1 + shift, y1, b1, top, a0, b0, a1, b1, side, light);
			}
		}
	}

	/** The lift pad on its ram: flush with the floor at rest, {@code lift} blocks up at the top of its travel. */
	private static void drawLift(PoseStack pose, VertexConsumer vc, TextureAtlasSprite top, TextureAtlasSprite side,
			TextureAtlasSprite pit, float lift, int light) {
		float p1 = 15.5f / 16f + lift;
		float p0 = p1 - 2f / 16f;
		box(pose, vc, 1f / 16f, p0, 1f / 16f, 15f / 16f, p1, 15f / 16f, top, 1f / 16f, 1f / 16f, 15f / 16f, 15f / 16f, side, light);
		if (p0 > 1f / 16f + 0.01f) {
			// the ram, and two guide rods
			box(pose, vc, 6f / 16f, 1f / 16f, 6f / 16f, 10f / 16f, p0, 10f / 16f, side, 0.3f, 0f, 0.55f, 0.2f, side, light);
			box(pose, vc, 2.5f / 16f, 1f / 16f, 7.5f / 16f, 3.5f / 16f, p0, 8.5f / 16f, pit, 0.2f, 0.6f, 0.25f, 0.65f, pit, light);
			box(pose, vc, 12.5f / 16f, 1f / 16f, 7.5f / 16f, 13.5f / 16f, p0, 8.5f / 16f, pit, 0.2f, 0.6f, 0.25f, 0.65f, pit, light);
		}
	}

	/** A lift: a small pad (half-width {@code r}) on a ram, centred at local ({@code xc}, {@code zc}). */
	private static void drawElevator(PoseStack pose, VertexConsumer vc, TextureAtlasSprite top, TextureAtlasSprite side,
			double padTop, double xc, double zc, float r, int light) {
		float z = (float) zc, x = (float) xc;
		float t1 = (float) padTop - 0.5f / 16f;
		float t0 = t1 - 1.5f / 16f;
		box(pose, vc, x - r, t0, z - r, x + r, t1, z + r, top, 0.16f, 0.16f, 0.84f, 0.84f, side, light);
		float foot = (float) MAST_FOOT;
		if (t0 > foot + 0.01f) {
			box(pose, vc, x - 1.5f / 16f, foot, z - 1.5f / 16f, x + 1.5f / 16f, t0, z + 1.5f / 16f, side, 0.3f, 0f, 0.5f, 0.2f, side, light);
		}
	}

	/** An axis-aligned box: the top face shows {@code topS} over (u0,v0)-(u1,v1); every other face a strip of {@code sideS}. */
	private static void box(PoseStack pose, VertexConsumer vc, float x0, float y0, float z0, float x1, float y1, float z1,
			TextureAtlasSprite topS, float u0, float v0, float u1, float v1, TextureAtlasSprite sideS, int light) {
		PoseStack.Pose p = pose.last();
		float tu0 = topS.getU(u0), tu1 = topS.getU(u1), tv0 = topS.getV(v0), tv1 = topS.getV(v1);
		float su0 = sideS.getU(0f), su1 = sideS.getU(1f), sv0 = sideS.getV(0f), sv1 = sideS.getV(0.25f);
		// up
		quad(vc, p, light, 0, 1, 0, x0, y1, z0, tu0, tv0, x0, y1, z1, tu0, tv1, x1, y1, z1, tu1, tv1, x1, y1, z0, tu1, tv0);
		// down
		quad(vc, p, light, 0, -1, 0, x0, y0, z0, su0, sv0, x1, y0, z0, su1, sv0, x1, y0, z1, su1, sv1, x0, y0, z1, su0, sv1);
		// north / south
		quad(vc, p, light, 0, 0, -1, x0, y1, z0, su0, sv0, x1, y1, z0, su1, sv0, x1, y0, z0, su1, sv1, x0, y0, z0, su0, sv1);
		quad(vc, p, light, 0, 0, 1, x1, y1, z1, su0, sv0, x0, y1, z1, su1, sv0, x0, y0, z1, su1, sv1, x1, y0, z1, su0, sv1);
		// west / east
		quad(vc, p, light, -1, 0, 0, x0, y1, z1, su0, sv0, x0, y1, z0, su1, sv0, x0, y0, z0, su1, sv1, x0, y0, z1, su0, sv1);
		quad(vc, p, light, 1, 0, 0, x1, y1, z0, su0, sv0, x1, y1, z1, su1, sv0, x1, y0, z1, su1, sv1, x1, y0, z0, su0, sv1);
	}

	private static void quad(VertexConsumer vc, PoseStack.Pose p, int light, float nx, float ny, float nz,
			float ax, float ay, float az, float au, float av, float bx, float by, float bz, float bu, float bv,
			float cx, float cy, float cz, float cu, float cv, float dx, float dy, float dz, float du, float dv) {
		vertex(vc, p, light, nx, ny, nz, ax, ay, az, au, av);
		vertex(vc, p, light, nx, ny, nz, bx, by, bz, bu, bv);
		vertex(vc, p, light, nx, ny, nz, cx, cy, cz, cu, cv);
		vertex(vc, p, light, nx, ny, nz, dx, dy, dz, du, dv);
	}

	private static void vertex(VertexConsumer vc, PoseStack.Pose p, int light, float nx, float ny, float nz,
			float x, float y, float z, float u, float v) {
		vc.addVertex(p, x, y, z).setColor(255, 255, 255, 255).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
				.setLight(light).setNormal(p, nx, ny, nz);
	}

	// ---------------- arm poses (local frame) ----------------

	/** Toward the wearer from arm {@code a}'s mast ({@link GantryTimeline#ARM_RIGHT} / ARM_LEFT / ARM_BACK). */
	private static Vec3 inward(int a) {
		return a == GantryTimeline.ARM_BACK ? new Vec3(0, 0, -1) : new Vec3(a == GantryTimeline.ARM_RIGHT ? -1 : 1, 0, 0);
	}

	/**
	 * v0.17.7: the rear arm bends its elbow up and out to the wearer's right -- an elbow pointing back (away from the
	 * wearer, as the side arms do) would swing it through its own mast as it reaches down to the rear lift.
	 */
	private static final Vec3 BACK_POLE = new Vec3(0.9, 0.8, 0);

	private static boolean isBack(Vec3 shoulder) {
		return shoulder.z > BACK_MAST_Z - 0.01;
	}

	/** Tucked: upper arm straight up, forearm folded back down beside it, clamp turned in toward the wearer. */
	private static ArmPose folded(int a, Vec3 s) {
		Vec3 in = inward(a);
		return new ArmPose(s.add(in.scale(0.06)).add(0, 0.02, 0), in, 0.2f, a == GantryTimeline.ARM_BACK ? BACK_POLE : new Vec3(0, 1, 0));
	}

	/** Ready: hovering in front of and inside the mast, jaws half open, pointing forward and down. */
	private static ArmPose ready(int a, Vec3 s) {
		if (a == GantryTimeline.ARM_BACK) {
			// over the rear lift, behind the wearer's shoulders, jaws pointing forward and down at their back
			return new ArmPose(s.add(0, -0.15, -0.45), new Vec3(0, -0.45, -1).normalize(), 0.5f, BACK_POLE);
		}
		Vec3 in = inward(a);
		return new ArmPose(s.add(in.scale(0.30)).add(0, -0.10, -0.40), in.scale(0.4).add(0, -0.35, -1).normalize(), 0.5f,
				in.scale(-0.5).add(0, 1, 0.2));
	}

	/** Jaws round a piece whose anchor is {@code a}: pointing at it from the shoulder. */
	private static ArmPose grip(Vec3 shoulder, Vec3 a, float open) {
		Vec3 dir = a.subtract(shoulder);
		dir = dir.lengthSqr() < 1e-6 ? new Vec3(0, -1, 0) : dir.normalize();
		Vec3 out = horizontal(shoulder.subtract(a));
		return new ArmPose(a.subtract(dir.scale(JAW + 0.08)), dir, open, isBack(shoulder) ? BACK_POLE : out.scale(0.5).add(0, 1, 0));
	}

	// ---------------- drawing the arms ----------------

	/** The telescoping mast from the pit floor up to the shoulder (nothing while it is still sunk). */
	private static void drawMast(PoseStack pose, VertexConsumer vc, int light, Vec3 foot, Vec3 shoulder) {
		if (shoulder.y < foot.y + 0.05) {
			return;
		}
		int overlay = OverlayTexture.NO_OVERLAY;
		// outer sleeve (lower half) and the inner ram (whole height)
		Vec3 mid = lerpV(foot, shoulder, 0.5);
		pose.pushPose();
		align(pose, foot, mid);
		pose.scale(2.2f, 2.2f, (float) (foot.distanceTo(mid) / L1));
		link.render(pose, vc, light, overlay);
		pose.popPose();
		pose.pushPose();
		align(pose, foot, shoulder);
		pose.scale(1.4f, 1.4f, (float) (foot.distanceTo(shoulder) / L1));
		link.render(pose, vc, light, overlay);
		pose.popPose();
		pose.pushPose();
		align(pose, mid, shoulder);
		pose.translate(1.5 / 16.0, 0, 0);
		pose.scale(1f, 1f, (float) (mid.distanceTo(shoulder) * 16.0 / 6.0 * 0.8)); // the lamp box is 6 px long
		lamp.render(pose, vc, LightTexture.FULL_BRIGHT, overlay);
		pose.popPose();
		drawHub(pose, vc, light, mid, shoulder, 1.3f);
	}

	/** Two-bone IK + draw. */
	private static void drawArm(PoseStack pose, VertexConsumer vc, int light, Vec3 shoulder, ArmPose arm) {
		Vec3 d = arm.wrist().subtract(shoulder);
		double dist = d.length();
		Vec3 u = dist < 1e-4 ? new Vec3(0, -1, 0) : d.scale(1.0 / dist);
		double reach = Mth.clamp(dist, 0.03, L1 + L2 - 1e-3);
		Vec3 wrist = shoulder.add(u.scale(reach)); // stops short (arm straight) if the target is out of reach
		double a = (L1 * L1 - L2 * L2 + reach * reach) / (2 * reach);
		double h = Math.sqrt(Math.max(0, L1 * L1 - a * a));
		Vec3 pole = arm.pole();
		Vec3 v = pole.subtract(u.scale(pole.dot(u)));
		if (v.lengthSqr() < 1e-6) {
			v = new Vec3(0, 0, -1).subtract(u.scale(-u.z));
		}
		Vec3 elbow = shoulder.add(u.scale(a)).add(v.normalize().scale(h));
		int overlay = OverlayTexture.NO_OVERLAY;

		drawHub(pose, vc, light, shoulder, elbow, 1.1f);
		pose.pushPose();
		align(pose, shoulder, elbow);
		pose.scale(1f, 1f, (float) (shoulder.distanceTo(elbow) / L1));
		link.render(pose, vc, light, overlay);
		pose.pushPose();
		pose.translate(0, 2.1 / 16.0, 2.5 / 16.0);
		piston.render(pose, vc, light, overlay);
		pose.popPose();
		pose.pushPose();
		pose.translate(1.6 / 16.0, 0, 4.5 / 16.0);
		lamp.render(pose, vc, LightTexture.FULL_BRIGHT, overlay);
		pose.popPose();
		pose.popPose();
		drawHub(pose, vc, light, elbow, wrist, 1.0f);
		pose.pushPose();
		align(pose, elbow, wrist);
		pose.scale(0.85f, 0.85f, (float) (elbow.distanceTo(wrist) / L2));
		link.render(pose, vc, light, overlay);
		pose.popPose();
		Vec3 dir = arm.dir().lengthSqr() < 1e-6 ? u : arm.dir().normalize();
		drawHub(pose, vc, light, wrist, wrist.add(dir), 0.75f);
		pose.pushPose();
		align(pose, wrist, wrist.add(dir));
		pose.translate(0, 0, 1.5 / 16.0);
		pose.mulPose(Axis.ZP.rotation(arm.roll()));
		palm.render(pose, vc, light, overlay);
		float spread = (0.9f + Mth.clamp(arm.open(), 0f, 1f) * 1.6f) / 16f;
		for (int sgn = -1; sgn <= 1; sgn += 2) {
			pose.pushPose();
			pose.translate(sgn * spread, 0, 2.0 / 16.0);
			pose.mulPose(Axis.YP.rotation(sgn * 0.25f * arm.open()));
			finger.render(pose, vc, light, overlay);
			pose.popPose();
		}
		pose.popPose();
	}

	/**
	 * v0.15.20: one of the Suit Platform's welding arms (IronManSuitPlatformRenderer) -- the gantry arm, jaws pinched shut
	 * round the torch, its tip held at {@code tip}. All points are in arm units (the caller scales the pose); draws with
	 * the arm texture into {@code buffers}.
	 */
	public static void drawWeldingArm(PoseStack pose, MultiBufferSource buffers, int light, Vec3 shoulder, Vec3 tip, Vec3 pole) {
		bakeArmParts();
		Vec3 dir = tip.subtract(shoulder);
		dir = dir.lengthSqr() < 1e-6 ? new Vec3(0, 1, 0) : dir.normalize();
		VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(ARM_TEXTURE));
		drawArm(pose, vc, light, shoulder, new ArmPose(tip.subtract(dir.scale(JAW)), dir, 0.0f, pole));
	}

	private static void drawHub(PoseStack pose, VertexConsumer vc, int light, Vec3 at, Vec3 toward, float size) {
		pose.pushPose();
		align(pose, at, toward);
		pose.scale(size, size, size);
		hub.render(pose, vc, light, OverlayTexture.NO_OVERLAY);
		pose.popPose();
	}

	/** Move to {@code from} and turn local +Z to point at {@code to} (yaw about Y, then pitch). */
	private static void align(PoseStack pose, Vec3 from, Vec3 to) {
		Vec3 d = to.subtract(from);
		pose.translate(from.x, from.y, from.z);
		float yaw = (float) Math.atan2(d.x, d.z);
		float pitch = (float) -Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z));
		pose.mulPose(Axis.YP.rotation(yaw));
		pose.mulPose(Axis.XP.rotation(pitch));
	}

	// ---------------- maths ----------------

	private static Vec3 toWorldRel(Vec3 local, float theta) {
		return rotY(local, theta);
	}

	/** The rotation {@code Axis.YP.rotationDegrees(deg)} applies. */
	private static Vec3 rotY(Vec3 v, float deg) {
		double r = Math.toRadians(deg);
		double c = Math.cos(r);
		double s = Math.sin(r);
		return new Vec3(v.x * c + v.z * s, v.y, -v.x * s + v.z * c);
	}

	private static Vec3 horizontal(Vec3 v) {
		Vec3 h = new Vec3(v.x, 0, v.z);
		return h.lengthSqr() < 1e-6 ? new Vec3(0, 0, 1) : h.normalize();
	}

	private static Vec3 lerpV(Vec3 a, Vec3 b, double f) {
		return a.add(b.subtract(a).scale(f));
	}

	private static Vec3 nlerp(Vec3 a, Vec3 b, double f) {
		Vec3 v = lerpV(a, b, f);
		return v.lengthSqr() < 1e-6 ? b : v.normalize();
	}

}
