package com.projecthero.mod.client.render;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.client.ironman.IronManGantryPlates;
import com.projecthero.mod.client.ironman.IronManInnerFrame;
import com.projecthero.mod.client.ironman.IronManPlates;
import com.projecthero.mod.ironman.gantry.GantryArms;
import com.projecthero.mod.ironman.gantry.GantryArms.Arm;
import com.projecthero.mod.ironman.gantry.GantryFilm;
import com.projecthero.mod.ironman.gantry.GantryTimeline;
import com.projecthero.mod.ironman.gantry.StarkGantryFloorBlock;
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
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Draws a running Stark Gantry from its centre tile ({@link StarkGantryFloorBlockEntity}), every frame a pure function of the
 * synced start tick ({@link GantryTimeline}), so every viewer sees the same thing:
 * <ul>
 *   <li>v0.18.11 round 2 (user: "change how the floor opens to match how it opens in the movie", "more of the floor opens up"): the eight
 *       <b>panels</b> round the lift, whole thick slabs that unlock, lift, slide out one after another and stand tilted at the edge of
 *       one big open <b>pit</b> with its machinery, lights and mist; the wearer stands on the <b>lift</b> in the middle of it;</li>
 *   <li>the suit's parts standing on their <b>trays</b> down there (the stacks in the floor, worn by an armour stand:
 *       {@link IronManGantryPlates#standing}) until an arm takes them, and again once it has put them back;</li>
 *   <li>four robotic <b>arms</b> telescoping up out of it -- one each side, one behind, a low one in front -- posed by
 *       {@link GantryArms}; the side ones run a <b>ring</b> up each arm. The parts they carry are the worn armour's own plates, drawn
 *       with the wearer ({@code IronManGantryPlates}) off the same timetable -- here only the machine.</li>
 * </ul>
 * The machine is drawn in a frame that faces the way the wearer does (local -Z = forward, +X = their right).
 */
public class StarkGantryRenderer implements BlockEntityRenderer<StarkGantryFloorBlockEntity> {
	private static final ResourceLocation TOP = ResourceLocation.fromNamespaceAndPath("projecthero", "block/stark_gantry_floor_top");
	private static final ResourceLocation SIDE = ResourceLocation.fromNamespaceAndPath("projecthero", "block/stark_gantry_floor_side");
	private static final ResourceLocation BOTTOM = ResourceLocation.fromNamespaceAndPath("projecthero", "block/stark_gantry_floor_bottom");
	private static final ResourceLocation PLAIN = ResourceLocation.withDefaultNamespace("block/white_concrete");
	private static final ResourceLocation PIT = ResourceLocation.fromNamespaceAndPath("projecthero", "block/stark_gantry_floor_pit");

	/** The length the link model is drawn for (blocks); the pit's floor. */
	private static final double LINK_MODEL = 15.0 / 16.0;
	private static final double MAST_FOOT = GantryArms.MAST_FOOT;
	/** The light in the pit. */
	private static final int BLUE = 0xFF62D2FF;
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
		boolean own = level.getEntity(be.playerEntity()) instanceof Player pl && IronManGantryPlates.armsRound(pl) != GantryTimeline.SIDEWAYS;
		GantryFilm.Moment film = IronManGantryPlates.moment(be, partialTick, own ? 0.34 : GantryTimeline.SIDEWAYS);
		BlockPos pos = be.getBlockPos();
		int light = LevelRenderer.getLightColor(level, pos.above());
		Direction facing = be.facing();

		// ---- the pit, its panels and the lift (world-aligned block frame) ----
		VertexConsumer blocks = buffers.getBuffer(RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS));
		Sprites sp = new Sprites();
		BlockPos[] ring = be.hatches();
		boolean open = false;
		for (int i = 0; i < ring.length; i++) {
			if (!isOpen(level, ring[i])) {
				continue; // shut: the tile's own block is the floor again
			}
			open = true;
			BlockPos h = ring[i];
			drawPanel(pose, blocks, sp, h.getX() - pos.getX(), h.getZ() - pos.getZ(), h.getX() - pos.getX(), h.getZ() - pos.getZ(),
					GantryFilm.panel(i, film.t, plan, be.held()), LevelRenderer.getLightColor(level, h.above()));
		}
		drawLift(pose, blocks, sp, film.lift * GantryTimeline.LIFT, light);

		// ---- the arms and the parts (the wearer's frame) ----
		float theta = 180f - facing.toYRot();
		Vec3 origin = new Vec3(pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5);
		pose.pushPose();
		pose.translate(0.5, 1.0, 0.5);
		pose.mulPose(Axis.YP.rotationDegrees(theta));
		if (open) {
			drawPit(pose, blocks, sp, light);
			drawTrays(pose, blocks, sp, film, light);
			drawStowed(be, level, partialTick, pose, buffers, film, light);
		}
		bakeArmParts();
		VertexConsumer arms = buffers.getBuffer(RenderType.entityCutoutNoCull(ARM_TEXTURE));
		for (Arm a : GantryArms.arms(film)) {
			if (a.shoulder().y > GantryArms.SHOULDER_DOWN + 0.001) {
				drawMast(pose, arms, light, a.foot(), a.shoulder());
				drawArm(pose, arms, light, a);
			}
		}
		if (open && plan.has(GantryTimeline.CHEST)) {
			drawRing(pose, buffers, light, film);
		}
		if (GantryFilm.trays(film.t, plan) > 0.95f && level.getGameTime() >= be.pitMist + 5 || be.pitMist > level.getGameTime()) {
			be.pitMist = level.getGameTime();
			// a little mist out of the machinery
			int[] at = GantryTimeline.RING[level.random.nextInt(GantryTimeline.RING.length)];
			mist(level, origin.add(at[0] * 1.1 + (level.random.nextFloat() - 0.5) * 0.6, -0.7, at[1] * 1.1 + (level.random.nextFloat() - 0.5) * 0.6));
		}
		pose.popPose();
	}

	private static void mist(Level level, Vec3 at) {
		var mc = Minecraft.getInstance();
		if (mc.options.particles().get() == net.minecraft.client.ParticleStatus.MINIMAL) {
			return;
		}
		var wisp = mc.particleEngine.createParticle(ParticleTypes.CLOUD, at.x, at.y, at.z, (level.random.nextFloat() - 0.5f) * 0.02f, 0.012 + 0.012 * level.random.nextFloat(),
				(level.random.nextFloat() - 0.5f) * 0.02f);
		if (wisp != null) { // dim and blue from the lights down there, gone before the panels close over it
			float g = 0.8f + 0.2f * level.random.nextFloat();
			wisp.setColor(0.42f * g, 0.54f * g, 0.63f * g);
			wisp.setLifetime(12 + level.random.nextInt(8));
		}
	}

	private static boolean isOpen(Level level, BlockPos p) {
		var st = level.getBlockState(p);
		return st.hasProperty(StarkGantryFloorBlock.OPEN) && st.getValue(StarkGantryFloorBlock.OPEN);
	}

	// ---------------- v0.18.11: walking it off ----------------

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
		Sprites sp = new Sprites();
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
			if (isOpen(level, tile)) {
				drawWalls(pose, blocks, sp, level, tile, light);
			}
			if (s == WalkOff.BOOTS) {
				if (w.sinceOut(t) < WalkOff.BOOTS_END) {
					drawLift(pose, blocks, sp, -0.75f * WalkOff.pad(w.sinceOut(t)), light);
				}
				pose.popPose();
				continue;
			}
			if (a >= WalkOff.END || !isOpen(level, tile)) {
				pose.popPose();
				continue;
			}
			// the same whole panel, out to one side of the line and then the other
			Direction out = s % 2 == 0 ? facing.getClockWise() : facing.getCounterClockWise();
			if (!level.getBlockState(tile.relative(out).above()).isAir()) {
				out = out.getOpposite();
			}
			drawPanel(pose, blocks, sp, 0, 0, out.getStepX(), out.getStepZ(), WalkOff.hatch(a), light);
			pose.translate(0.5, 1.0, 0.5);
			tint = BLUE;
			for (int i = 0; i < 4; i++) {
				pose.mulPose(Axis.YP.rotationDegrees(90f));
				box(pose, blocks, -0.42f, -0.72f, 0.47f, 0.42f, -0.68f, 0.49f, sp.plain, 0f, 0f, 1f, 1f, sp.plain, LightTexture.FULL_BRIGHT);
			}
			tint = -1;
			pose.mulPose(Axis.YP.rotationDegrees(theta));
			VertexConsumer arms = buffers.getBuffer(RenderType.entityCutoutNoCull(ARM_TEXTURE));
			float turn = GantryTimeline.smooth((a - WalkOff.GRIP) / 3f);
			for (int d = 1; d >= -1 && WalkOff.rise(a) > 0f; d -= 2) {
				Arm arm = GantryArms.walk(s, d, a, p, lat, up);
				drawMast(pose, arms, light, arm.foot(), arm.shoulder());
				drawArm(pose, arms, light, arm);
				if (turn > 0f && turn < 1f && level.random.nextFloat() < 0.35f) {
					Vec3 o = new Vec3(tile.getX() + 0.5, tile.getY() + 1.0, tile.getZ() + 0.5).add(rotY(GantryArms.walkHold(s, d, a, p, lat, up), theta));
					level.addParticle(ParticleTypes.ELECTRIC_SPARK, o.x, o.y, o.z, (level.random.nextFloat() - 0.5f) * 0.12f,
							level.random.nextFloat() * 0.08f, (level.random.nextFloat() - 0.5f) * 0.12f);
				}
			}
			pose.popPose();
		}
	}

	/** The ring that runs up round his chest and down again: two hoops turning against each other, on four rods. */
	private static void drawRing(PoseStack pose, MultiBufferSource buffers, int light, GantryFilm.Moment film) {
		float up = GantryFilm.ring(film.t), trays = GantryFilm.trays(film.t, film.plan), floor = -film.lift * GantryTimeline.LIFT * GantryFilm.B;
		float y = Mth.lerp(up, floor - 14f, 16.5f) - 9f * (1f - trays), bottom = floor - 16f;
		if (y < bottom + 0.5f) {
			return;
		}
		float turn = Mth.clamp(film.t - 6.8f, 0f, 1.6f) * 170f;
		pose.pushPose();
		pose.translate(0, film.lift * GantryTimeline.LIFT, 0);
		pose.scale(1f / GantryFilm.B, 1f / GantryFilm.B, 1f / GantryFilm.B);
		VertexConsumer steel = IronManInnerFrame.steel(buffers);
		for (int hoop = 0; hoop < 2; hoop++) {
			for (int i = 0; i < 16; i++) {
				if (i % 8 == 0) {
					continue;
				}
				pose.pushPose();
				segment(pose, i, hoop, turn, y);
				IronManInnerFrame.box(pose.last(), steel, light, -0.55f, -0.5f, -2.35f, 0.55f, 0.5f, 2.35f, 56, hoop == 0 ? 16 : 20, 64, hoop == 0 ? 20 : 24);
				pose.popPose();
			}
		}
		if (up > 0.02f) {
			for (int i = 0; i < 4; i++) {
				float x = (i & 1) == 0 ? -8.6f : 8.6f, z = (i & 2) == 0 ? -8.6f : 8.6f;
				IronManInnerFrame.box(pose.last(), steel, light, x - 0.5f, bottom, z - 0.5f, x + 0.5f, y, z + 0.5f, 56, 16, 60, 20);
			}
		}
		VertexConsumer lit = buffers.getBuffer(RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS));
		Sprites sp = new Sprites();
		tint = BLUE;
		for (int hoop = 0; hoop < 2; hoop++) {
			for (int i = 0; i < 16; i += 8) {
				pose.pushPose();
				segment(pose, i, hoop, turn, y);
				box(pose, lit, -0.55f, -0.6f, -2.35f, 0.55f, 0.6f, 2.35f, sp.plain, 0f, 0f, 1f, 1f, sp.plain, LightTexture.FULL_BRIGHT);
				pose.popPose();
			}
		}
		tint = -1;
		pose.popPose();
	}

	private static void segment(PoseStack pose, int i, int hoop, float turn, float y) {
		pose.mulPose(Axis.YP.rotationDegrees(i * 22.5f + (hoop == 0 ? turn : -turn)));
		pose.translate(11.6f, y + hoop * 1.5f, 0f);
	}

	// ---------------- the floor parts (block-atlas quads) ----------------

	private static final class Sprites {
		final TextureAtlasSprite top, side, pit, bottom, plain;

		Sprites() {
			var atlas = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS);
			top = atlas.apply(TOP);
			side = atlas.apply(SIDE);
			pit = atlas.apply(PIT);
			bottom = atlas.apply(BOTTOM);
			plain = atlas.apply(PLAIN);
		}
	}

	/** What the next boxes are multiplied by. */
	private static int tint = -1;
	private static final int DARK = 0xFF8A8E98, STEEL = 0xFFB4B8C2;

	/**
	 * v0.18.11 round 2, after the film: one whole panel of the floor, a thick slab over the tile ({@code dx}, {@code dz}) blocks from
	 * this one. It unlocks and lifts, slides {@code out} (a block along each axis given) and stands tilted there, its dark underside with
	 * its ribs and a lit edge showing; textured from the floor's own top, so shut it is the floor.
	 */
	private static void drawPanel(PoseStack pose, VertexConsumer vc, Sprites sp, int dx, int dz, int outX, int outZ, float k, int light) {
		float[] s = GantryTimeline.slab(k);
		float len = (float) Math.sqrt(outX * outX + outZ * outZ), nx = outX / len, nz = outZ / len, e = 0.5f * len, t = GantryTimeline.SLAB;
		pose.pushPose();
		pose.translate(dx + 0.5 + outX * s[0], 1.0 + s[1], dz + 0.5 + outZ * s[0]);
		if (s[2] > 0f) { // about its outer lower edge
			pose.translate(nx * e, -t, nz * e);
			pose.mulPose(Axis.of(new org.joml.Vector3f(nz, 0f, -nx)).rotationDegrees(s[2]));
			pose.translate(-nx * e, t, -nz * e);
		}
		box(pose, vc, -0.5f, -t, -0.5f, 0.5f, 0f, 0.5f, sp.top, 0f, 0f, 1f, 1f, sp.side, light);
		if (k > 0.1f) {
			tint = DARK;
			for (int i = -1; i <= 1; i++) {
				box(pose, vc, i * 0.3f - 0.06f, -t - 0.045f, -0.4f, i * 0.3f + 0.06f, -t, 0.4f, sp.bottom, 0f, 0f, 1f, 0.3f, sp.bottom, light);
			}
			tint = BLUE;
			float lit = GantryTimeline.smooth((k - 0.1f) * 5f) * 0.44f, y0 = -t * 0.62f, y1 = -t * 0.38f;
			if (outX != 0) {
				float x = -Math.signum(outX) * 0.5f;
				box(pose, vc, x - 0.006f, y0, -lit, x + 0.006f, y1, lit, sp.plain, 0f, 0f, 1f, 1f, sp.plain, LightTexture.FULL_BRIGHT);
			}
			if (outZ != 0) {
				float z = -Math.signum(outZ) * 0.5f;
				box(pose, vc, -lit, y0, z - 0.006f, lit, y1, z + 0.006f, sp.plain, 0f, 0f, 1f, 1f, sp.plain, LightTexture.FULL_BRIGHT);
			}
			tint = -1;
		}
		pose.popPose();
	}

	/** The inside of the pit (the wearer's frame, 3 x 3 blocks, one deep): pipes, ribs and lights round its walls, the arms' sockets, lamps in its floor. */
	private static void drawPit(PoseStack pose, VertexConsumer vc, Sprites sp, int light) {
		float floor = (float) MAST_FOOT;
		for (int i = 0; i < 4; i++) {
			pose.pushPose();
			pose.mulPose(Axis.YP.rotationDegrees(90f * i));
			tint = DARK;
			box(pose, vc, -1.5f, -0.42f, 1.42f, 1.5f, -0.34f, 1.5f, sp.bottom, 0f, 0f, 1f, 0.2f, sp.bottom, light);
			box(pose, vc, -1.5f, -0.27f, 1.45f, 1.5f, -0.22f, 1.5f, sp.pit, 0f, 0.6f, 1f, 0.8f, sp.bottom, light);
			tint = STEEL;
			for (int k = -2; k <= 2; k++) {
				float x = k * 0.62f;
				box(pose, vc, x - 0.05f, floor, 1.4f, x + 0.05f, -0.2f, 1.5f, sp.bottom, 0.1f, 0.1f, 0.4f, 0.4f, sp.bottom, light);
			}
			tint = BLUE;
			box(pose, vc, -1.4f, -0.7f, 1.47f, 1.4f, -0.65f, 1.495f, sp.plain, 0f, 0f, 1f, 1f, sp.plain, LightTexture.FULL_BRIGHT);
			// round the foot of the lift
			box(pose, vc, -0.4f, floor + 0.02f, 0.4f, 0.4f, floor + 0.05f, 0.43f, sp.plain, 0f, 0f, 1f, 1f, sp.plain, LightTexture.FULL_BRIGHT);
			box(pose, vc, 0.52f, floor, 1.3f, 0.6f, floor + 0.012f, 1.38f, sp.plain, 0f, 0f, 1f, 1f, sp.plain, LightTexture.FULL_BRIGHT);
			box(pose, vc, -0.6f, floor, 0.5f, -0.52f, floor + 0.012f, 0.58f, sp.plain, 0f, 0f, 1f, 1f, sp.plain, LightTexture.FULL_BRIGHT);
			tint = -1;
			pose.popPose();
		}
		tint = STEEL;
		box(pose, vc, -0.39f, floor, -0.39f, 0.39f, floor + 0.09f, 0.39f, sp.bottom, 0f, 0f, 1f, 1f, sp.bottom, light);
		double[][] masts = { { GantryArms.SIDE_X, GantryArms.SIDE_Z }, { -GantryArms.SIDE_X, GantryArms.SIDE_Z }, { GantryArms.BACK_X, GantryArms.BACK_Z },
				{ GantryArms.FRONT_X, GantryArms.FRONT_Z } };
		for (double[] m : masts) {
			float x = (float) m[0], z = (float) m[1];
			box(pose, vc, x - 0.17f, floor, z - 0.17f, x + 0.17f, floor + 0.07f, z + 0.17f, sp.side, 0f, 0f, 1f, 0.2f, sp.side, light);
		}
		tint = -1;
	}

	/** Steel down the sides of one open tile of the walk-off (it has no pit of its own), except where the next tile is open too. */
	private static void drawWalls(PoseStack pose, VertexConsumer vc, Sprites sp, Level level, BlockPos tile, int light) {
		tint = STEEL;
		for (Direction d : Direction.Plane.HORIZONTAL) {
			if (isOpen(level, tile.relative(d))) {
				continue;
			}
			float x = 0.5f + d.getStepX() * 0.49f, z = 0.5f + d.getStepZ() * 0.49f;
			float hx = d.getStepX() != 0 ? 0.008f : 0.498f, hz = d.getStepZ() != 0 ? 0.008f : 0.498f;
			box(pose, vc, x - hx, 0.06f, z - hz, x + hx, 0.998f, z + hz, sp.side, 0f, 0f, 1f, 1f, sp.side, light);
		}
		tint = -1;
	}

	private static final int HAZARD = 0xFFC49628, BLACK = 0xFF282A32;

	/** The striped trays the suit's parts lie on, each on its own ram, and the two sledges that push the boots onto his feet. */
	private static void drawTrays(PoseStack pose, VertexConsumer vc, Sprites sp, GantryFilm.Moment film, int light) {
		GantryTimeline.Plan plan = film.plan;
		float floor = -film.lift * GantryTimeline.LIFT * GantryFilm.B, bottom = floor - 15.9f;
		pose.pushPose();
		pose.translate(0, film.lift * GantryTimeline.LIFT, 0);
		pose.scale(1f / GantryFilm.B, 1f / GantryFilm.B, 1f / GantryFilm.B);
		for (GantryFilm.Part p : GantryFilm.PARTS) {
			if (p.arm < 0 || !GantryFilm.in(p, plan)) {
				continue;
			}
			org.joml.Vector3f c = GantryFilm.tray(p, film.t, plan, film.lift);
			float half = p.name.equals("backR") ? 4.6f : Math.max(p.h.x + 0.8f, 2.6f), mid = p.name.equals("backR") ? c.x - 2f : c.x;
			tray(pose, vc, sp, mid, c.y - p.h.y - 0.5f, c.z, half, Math.max(p.h.z + 0.9f, 2.2f), bottom, light);
		}
		if (plan.has(GantryTimeline.FEET)) {
			float up = GantryFilm.sledge(film.t), in = 13.4f * GantryFilm.ram(film.t);
			float y = Mth.lerp(up, floor + GantryFilm.TRAY - 8f * (1f - GantryFilm.trays(film.t, plan)), -0.6f);
			for (int z = -1; z <= 1; z += 2) {
				tray(pose, vc, sp, 0f, y, z * 15f, 5f, 2.8f, bottom, light);
				if (up > 0.02f) {
					for (int x = -2; x <= 2; x += 4) {
						float head = z * (15f - in + 3.2f), foot = z * 17f;
						tint = STEEL;
						box(pose, vc, x - 1.7f, y + 1.1f, head - 1.1f, x + 1.7f, y + 3.7f, head + 1.1f, sp.bottom, 0f, 0f, 0.4f, 0.4f, sp.bottom, light);
						box(pose, vc, x - 0.45f, y + 1.95f, Math.min(head, foot), x + 0.45f, y + 2.85f, Math.max(head, foot), sp.bottom, 0.1f, 0.1f, 0.4f, 0.4f, sp.bottom, light);
						tint = -1;
					}
				}
			}
		}
		pose.popPose();
	}

	/** One tray in yellow and black stripes, its top at {@code y}. */
	private static void tray(PoseStack pose, VertexConsumer vc, Sprites sp, float x, float y, float z, float hx, float hz, float bottom, int light) {
		if (y < bottom + 0.3f) {
			return;
		}
		int n = Math.max(3, Math.round(hx * 2 / 1.6f)) | 1;
		for (int i = 0; i < n; i++) {
			tint = (i & 1) == 0 ? HAZARD : BLACK;
			box(pose, vc, x - hx + 2 * hx * i / n, y - 0.35f, z - hz, x - hx + 2 * hx * (i + 1) / n, y + 0.35f, z + hz, sp.plain, 0f, 0f, 1f, 1f, sp.plain, light);
		}
		tint = STEEL;
		box(pose, vc, x - 0.7f, bottom, z - 0.7f, x + 0.7f, y - 0.35f, z + 0.7f, sp.bottom, 0.1f, 0.1f, 0.4f, 0.4f, sp.bottom, light);
		tint = -1;
	}

	private static final EquipmentSlot[] SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };

	/** The pieces whose real stacks are in the floor, standing in parts on their trays. */
	private static void drawStowed(StarkGantryFloorBlockEntity be, Level level, float partialTick, PoseStack pose, MultiBufferSource buffers, GantryFilm.Moment film, int light) {
		if (GantryFilm.trays(film.t, film.plan) <= 0f) {
			return;
		}
		ArmorStand stand = be.pitStand instanceof ArmorStand old && old.level() == level ? old : null;
		if (stand == null) {
			stand = new ArmorStand(level, 0, 0, 0);
			stand.setInvisible(true); // only the armour shows
			stand.setNoBasePlate(true);
			stand.setNoGravity(true);
			be.pitStand = stand;
		}
		boolean any = false;
		for (int i = 0; i < SLOTS.length; i++) {
			ItemStack piece = be.plan().has(i) ? be.buffered(i) : ItemStack.EMPTY;
			if (!ItemStack.matches(stand.getItemBySlot(SLOTS[i]), piece)) {
				stand.setItemSlot(SLOTS[i], piece);
			}
			any |= !piece.isEmpty();
		}
		if (!any) {
			return;
		}
		var dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
		pose.pushPose();
		pose.translate(0, film.lift * GantryTimeline.LIFT, 0);
		pose.mulPose(Axis.YP.rotationDegrees(180f)); // a stand looks +Z
		pose.scale(GantryTimeline.BODY, GantryTimeline.BODY, GantryTimeline.BODY);
		dispatcher.setRenderShadow(false);
		IronManPlates.stand = IronManGantryPlates.standing(film);
		try {
			dispatcher.render(stand, 0.0, 0.0, 0.0, 0.0f, partialTick, pose, buffers, light);
		} finally {
			IronManPlates.stand = null;
			dispatcher.setRenderShadow(true);
		}
		pose.popPose();
	}

	/** The lift pad on its ram: flush with the floor at rest, {@code lift} blocks up at the top of its travel. */
	private static void drawLift(PoseStack pose, VertexConsumer vc, Sprites sp, float lift, int light) {
		float p1 = 15.5f / 16f + lift;
		float p0 = p1 - 3f / 16f;
		box(pose, vc, 1f / 16f, p0, 1f / 16f, 15f / 16f, p1, 15f / 16f, sp.top, 1f / 16f, 1f / 16f, 15f / 16f, 15f / 16f, sp.side, light);
		if (p0 > 1f / 16f + 0.01f) {
			// the ram, and two guide rods
			box(pose, vc, 5.5f / 16f, 1f / 16f, 5.5f / 16f, 10.5f / 16f, p0, 10.5f / 16f, sp.side, 0.3f, 0f, 0.55f, 0.2f, sp.side, light);
			box(pose, vc, 2.5f / 16f, 1f / 16f, 7.5f / 16f, 3.5f / 16f, p0, 8.5f / 16f, sp.pit, 0.2f, 0.6f, 0.25f, 0.65f, sp.pit, light);
			box(pose, vc, 12.5f / 16f, 1f / 16f, 7.5f / 16f, 13.5f / 16f, p0, 8.5f / 16f, sp.pit, 0.2f, 0.6f, 0.25f, 0.65f, sp.pit, light);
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
		vc.addVertex(p, x, y, z).setColor(tint).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
				.setLight(light).setNormal(p, nx, ny, nz);
	}

	// ---------------- drawing the arms ----------------

	/** The telescoping mast from the pit floor up to the shoulder (nothing while it is still sunk). */
	private static void drawMast(PoseStack pose, VertexConsumer vc, int light, Vec3 foot, Vec3 shoulder) {
		if (shoulder.y < foot.y + 0.05) {
			return;
		}
		int overlay = OverlayTexture.NO_OVERLAY;
		// outer sleeve (lower half) and the inner ram (whole height)
		Vec3 mid = GantryArms.lerpV(foot, shoulder, 0.5);
		pose.pushPose();
		align(pose, foot, mid);
		pose.scale(2.2f, 2.2f, (float) (foot.distanceTo(mid) / LINK_MODEL));
		link.render(pose, vc, light, overlay);
		pose.popPose();
		pose.pushPose();
		align(pose, foot, shoulder);
		pose.scale(1.4f, 1.4f, (float) (foot.distanceTo(shoulder) / LINK_MODEL));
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

	private static void drawArm(PoseStack pose, VertexConsumer vc, int light, Arm arm) {
		drawArm(pose, vc, light, arm.shoulder(), arm.elbow(), arm.wrist(), arm.pose().dir(), arm.pose().open(), arm.pose().roll());
	}

	private static void drawArm(PoseStack pose, VertexConsumer vc, int light, Vec3 shoulder, Vec3 elbow, Vec3 wrist, Vec3 way, float open, float roll) {
		int overlay = OverlayTexture.NO_OVERLAY;

		drawHub(pose, vc, light, shoulder, elbow, 1.1f);
		pose.pushPose();
		align(pose, shoulder, elbow);
		pose.scale(1f, 1f, (float) (shoulder.distanceTo(elbow) / LINK_MODEL));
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
		pose.scale(0.85f, 0.85f, (float) (elbow.distanceTo(wrist) / LINK_MODEL));
		link.render(pose, vc, light, overlay);
		pose.popPose();
		Vec3 dir = way.normalize();
		drawHub(pose, vc, light, wrist, wrist.add(dir), 0.75f);
		pose.pushPose();
		align(pose, wrist, wrist.add(dir));
		pose.translate(0, 0, 1.5 / 16.0);
		pose.mulPose(Axis.ZP.rotation(roll));
		palm.render(pose, vc, light, overlay);
		float spread = (0.9f + Mth.clamp(open, 0f, 1f) * 1.6f) / 16f;
		for (int sgn = -1; sgn <= 1; sgn += 2) {
			pose.pushPose();
			pose.translate(sgn * spread, 0, 2.0 / 16.0);
			pose.mulPose(Axis.YP.rotation(sgn * 0.25f * open));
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
		Vec3[] b = GantryArms.bend(shoulder, tip.subtract(dir.scale(GantryArms.JAW)), pole, LINK_MODEL, LINK_MODEL);
		drawArm(pose, vc, light, shoulder, b[0], b[1], dir, 0f, 0f);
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

	/** The rotation {@code Axis.YP.rotationDegrees(deg)} applies. */
	private static Vec3 rotY(Vec3 v, float deg) {
		double r = Math.toRadians(deg);
		double c = Math.cos(r);
		double s = Math.sin(r);
		return new Vec3(v.x * c + v.z * s, v.y, -v.x * s + v.z * c);
	}


}
