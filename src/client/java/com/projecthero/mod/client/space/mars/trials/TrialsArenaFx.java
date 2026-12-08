package com.projecthero.mod.client.space.mars.trials;

import org.joml.Matrix4f;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.projecthero.mod.space.mars.trials.Trials;
import com.projecthero.mod.space.mars.trials.place.ArenaShape;
import com.projecthero.mod.space.mars.trials.place.TrialsPlan;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;

import net.minecraft.client.GraphicsStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2 Trials of Ares: what the arena shows that isn't blocks.
 * <ul>
 *   <li><b>The crowd</b>, about 15,000 of them: plain coloured boxes in buffers that are built once and stay on the graphics card.
 *       64 groups bob on their own beat and throw their arms up by swapping to a second buffer; nothing is worked out per spectator.</li>
 *   <li><b>The far side</b>: a simple copy of the bowl just behind the real stone, for render distances that don't reach across.</li>
 *   <li>The lift's platform and the lava.</li>
 * </ul>
 */
final class TrialsArenaFx {
	private static final int SECTORS = 16, PHASES = 4;
	private static final ResourceLocation LAVA = ResourceLocation.withDefaultNamespace("textures/block/lava_still.png");

	/** [sector * PHASES + phase][0 sitting, 1 arms up] */
	private static VertexBuffer[][] crowd;
	private static boolean crowdFancy;
	private static VertexBuffer bowl;

	private TrialsArenaFx() {
	}

	static void render(WorldRenderContext ctx) {
		if (!MarsTrialsClient.here() || ctx.consumers() == null || ctx.matrixStack() == null) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		float partial = ctx.tickCounter().getGameTimeDeltaPartialTick(false);
		Vec3 cam = ctx.camera().getPosition();
		int ox = TrialsPlan.originX(TrialsPlan.slotOf(cam.x));
		if (cam.y > 54 || MarsTrialsClient.riding() || MarsTrialsClient.hud().collapsed()) {
			if (MarsTrialsClient.storm(partial) < 0.75f) {
				stands(ctx, cam, ox, mc.level.getGameTime() % 100_000 + partial, mc.options.graphicsMode().get() != GraphicsStatus.FAST);
			}
		}
		PoseStack ps = ctx.matrixStack();
		if (MarsTrialsClient.riding()) {
			platform(mc, ps, ctx.consumers(), cam, ox, Trials.liftY(MarsTrialsClient.liftTicks(partial)));
		}
		float lava = MarsTrialsClient.lava(partial);
		if (lava > 0.01f) {
			lava(ps, ctx.consumers(), cam, ox, (float) (TrialsPlan.FLOOR + lava - 0.02), mc.level.getGameTime());
		}
	}

	// ---------------------------------------------------------------- the crowd and the far side

	private static void stands(WorldRenderContext ctx, Vec3 cam, int ox, float time, boolean fancy) {
		if (crowd == null || crowdFancy != fancy) {
			buildCrowd(fancy);
		}
		if (bowl == null) {
			bowl = buildBowl();
		}
		RenderSystem.enableDepthTest();
		RenderSystem.depthMask(true);
		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		RenderSystem.setShaderColor(1, 1, 1, 1);
		Matrix4f proj = ctx.projectionMatrix();
		Matrix4f base = new Matrix4f(ctx.positionMatrix()).translate((float) (ox - cam.x), (float) -cam.y, (float) -cam.z);
		RenderSystem.disableCull();
		bowl.bind();
		bowl.drawWithShader(base, proj, GameRenderer.getRendertypeLightningShader());

		float excited = MarsTrialsClient.hud().excited();
		for (int s = 0; s < SECTORS; s++) {
			double mid = (s + 0.5) * Math.PI * 2 / SECTORS;
			// behind the camera: nothing to draw
			Vec3 to = TrialsPlan.polar(118, mid, 100);
			org.joml.Vector3f look = ctx.camera().getLookVector();
			double dx = ox + to.x - cam.x, dy = to.y - cam.y, dz = to.z - cam.z;
			if (dx * look.x + dy * look.y + dz * look.z < -75) {
				continue;
			}
			for (int p = 0; p < PHASES; p++) {
				boolean up = false;
				float bob = 0;
				if (excited >= 0) {
					float beat = time * (0.16f + excited * 0.22f) + p * 1.7f + s * 0.9f;
					bob = Math.max(0, Mth.sin(beat)) * (0.05f + excited * excited * 0.5f);
					// a wave runs round the stands when they're wild; else single groups jump up now and then
					float wave = Mth.positiveModulo(time / 70f - s / (float) SECTORS, 1);
					up = excited > 0.8f ? Mth.sin(beat) > -0.3f : excited > 0.45f && wave < 0.16f || Mth.sin(time * 0.023f + s * 2.3f + p * 4.1f) > 1.25f - excited;
				}
				VertexBuffer b = crowd[s * PHASES + p][up ? 1 : 0];
				b.bind();
				b.drawWithShader(new Matrix4f(base).translate(0, bob + (up ? 0.12f : 0), 0), proj, GameRenderer.getRendertypeLightningShader());
			}
		}
		VertexBuffer.unbind();
		RenderSystem.enableCull();
		RenderSystem.disableBlend();
	}

	private static VertexBuffer upload(MeshData mesh) {
		VertexBuffer vb = new VertexBuffer(VertexBuffer.Usage.STATIC);
		vb.bind();
		vb.upload(mesh);
		VertexBuffer.unbind();
		return vb;
	}

	private static final int[] SKIN = {0x8FA05A, 0x7C8F4C, 0xA3A868, 0x6E8046, 0x9A7B52, 0xB0885A};
	private static final int[] CLOTH = {0x7A1E14, 0x9C3018, 0x5B1A12, 0xB3562A, 0x3B2420, 0x8A6A3A, 0xC08A3E, 0x4A2E26, 0x2A1C1C, 0xA8442A};

	private static void buildCrowd(boolean fancy) {
		if (crowd != null) {
			for (VertexBuffer[] pair : crowd) {
				pair[0].close();
				pair[1].close();
			}
		}
		crowdFancy = fancy;
		crowd = new VertexBuffer[SECTORS * PHASES][2];
		for (int i = 0; i < crowd.length; i++) {
			for (int pose = 0; pose < 2; pose++) {
				crowd[i][pose] = upload(people(i / PHASES, i % PHASES, pose == 1, fancy));
			}
		}
	}

	private static MeshData people(int sector, int phase, boolean up, boolean fancy) {
		BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
		double from = sector * Math.PI * 2 / SECTORS, width = Math.PI * 2 / SECTORS;
		float spacing = fancy ? 1.25f : 2.1f;
		for (int tier = 0; tier < 3; tier++) {
			for (int row = 0; row < 11; row++) {
				double r = ArenaShape.TIER_R[tier] + row * 2 + 1.2;
				int n = (int) (width * r / spacing);
				RandomSource rnd = RandomSource.create(sector * 7919L + tier * 131L + row);
				for (int i = 0; i < n; i++) {
					// always draw the same numbers, so both poses and all phases agree
					double a = from + (i + 0.5 + (rnd.nextDouble() - 0.5) * 0.35) * width / n;
					int mine = rnd.nextInt(PHASES);
					boolean empty = rnd.nextFloat() < 0.09f;
					int skin = SKIN[rnd.nextInt(SKIN.length)], cloth = CLOTH[rnd.nextInt(CLOTH.length)];
					float size = 0.9f + rnd.nextFloat() * 0.25f;
					boolean arms = rnd.nextFloat() < 0.8f;
					if (mine == phase && !empty && ArenaShape.seat(tier, row, a)) {
						Vec3 p = TrialsPlan.polar(r, a, ArenaShape.TIER_Y[tier] + row + 1);
						person(bb, p, a, size, skin, cloth, up, up && arms, 1 - tier * 0.12f);
					}
				}
			}
		}
		// never an empty buffer
		bb.addVertex(0, -50, 0).setColor(0);
		bb.addVertex(0, -50, 0).setColor(0);
		bb.addVertex(0, -50, 0).setColor(0);
		bb.addVertex(0, -50, 0).setColor(0);
		return bb.buildOrThrow();
	}

	private static void person(BufferBuilder bb, Vec3 p, double angle, float s, int skin, int cloth, boolean standing, boolean arms, float light) {
		float h = standing ? 1.35f * s : 0.85f * s;
		box(bb, p, angle, 0, 0, 0, 0.27f * s, h, 0.17f, cloth, light);
		box(bb, p, angle, 0, h, 0.03f, 0.2f * s, 0.42f * s, 0.2f, skin, light * 1.1f);
		if (arms) {
			box(bb, p, angle, -0.36f * s, h - 0.35f, 0.02f, 0.08f, 0.85f * s, 0.08f, skin, light);
			box(bb, p, angle, 0.36f * s, h - 0.35f, 0.02f, 0.08f, 0.85f * s, 0.08f, skin, light);
		}
	}

	/** Only the sides anybody in the arena can see: front, top, left, right. +d is towards the middle. */
	private static void box(BufferBuilder bb, Vec3 p, double angle, float u, float y, float d, float hw, float h, float hd, int rgb, float light) {
		float cos = (float) Math.cos(angle), sin = (float) Math.sin(angle);
		float y0 = (float) p.y + y, y1 = y0 + h;
		float u0 = u - hw, u1 = u + hw, d0 = d - hd, d1 = d + hd;
		int front = shade(rgb, light * 0.9f), low = shade(rgb, light * 0.6f), top = shade(rgb, light * 1.15f), side = shade(rgb, light * 0.7f);
		v(bb, p, cos, sin, u0, y0, d1, low);
		v(bb, p, cos, sin, u1, y0, d1, low);
		v(bb, p, cos, sin, u1, y1, d1, front);
		v(bb, p, cos, sin, u0, y1, d1, front);
		v(bb, p, cos, sin, u0, y1, d1, top);
		v(bb, p, cos, sin, u1, y1, d1, top);
		v(bb, p, cos, sin, u1, y1, d0, top);
		v(bb, p, cos, sin, u0, y1, d0, top);
		for (int i = 0; i < 2; i++) {
			float x = i == 0 ? u0 : u1;
			v(bb, p, cos, sin, x, y0, d0, side);
			v(bb, p, cos, sin, x, y0, d1, side);
			v(bb, p, cos, sin, x, y1, d1, side);
			v(bb, p, cos, sin, x, y1, d0, side);
		}
	}

	/** {@code u} along the row, {@code d} towards the middle. */
	private static void v(BufferBuilder bb, Vec3 p, float cos, float sin, float u, float y, float d, int argb) {
		bb.addVertex((float) p.x + u * cos + d * sin, y, (float) p.z + u * sin - d * cos).setColor(argb);
	}

	private static int shade(int rgb, float k) {
		int r = Mth.clamp((int) ((rgb >> 16 & 255) * k), 0, 255), g = Mth.clamp((int) ((rgb >> 8 & 255) * k), 0, 255), b = Mth.clamp((int) ((rgb & 255) * k), 0, 255);
		return 0xFF000000 | r << 16 | g << 8 | b;
	}

	private static VertexBuffer buildBowl() {
		// radius, height, colour of the ring that starts here; a little behind the real stone everywhere
		float[][] rings = {{80.8f, 62.5f}, {80.8f, 76.5f}, {84.8f, 76.4f}, {106.6f, 86.4f}, {106.8f, 96.6f}, {109.8f, 96.8f}, {131.6f, 107.4f}, {131.8f, 118.6f},
				{134.8f, 118.8f}, {156.6f, 129.4f}, {163.4f, 129.8f}, {163.8f, 153}, {155.5f, 155.5f}, {150, 173}, {128, 182}, {100, 189}, {64, 194}, {30, 197}, {0, 198}};
		int[] colours = {0x7C3A22, 0xA8552E, 0x8A4426, 0x5E2C1C, 0x9A4E2A, 0x7C3C22, 0x54281A, 0x90482A, 0x703620, 0x8A4828, 0x40201A, 0x6A3420, 0x7A3A22, 0x6E341F, 0x642F1D, 0x5A2A1A,
				0x522618, 0x4A2216};
		BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
		int n = 128;
		for (int i = 0; i < n; i++) {
			double a0 = i * Math.PI * 2 / n, a1 = (i + 1) * Math.PI * 2 / n;
			for (int k = 0; k + 1 < rings.length; k++) {
				float light = (i % 8 < 4 ? 0.62f : 0.56f) * (k % 2 == 0 ? 1 : 1.08f);
				int c = shade(colours[k], light);
				ring(bb, rings[k], a0, c);
				ring(bb, rings[k], a1, c);
				ring(bb, rings[k + 1], a1, c);
				ring(bb, rings[k + 1], a0, c);
			}
		}
		return upload(bb.buildOrThrow());
	}

	private static void ring(BufferBuilder bb, float[] ring, double a, int c) {
		Vec3 p = TrialsPlan.polar(ring[0], a, ring[1]);
		bb.addVertex((float) p.x + 0.5f, (float) p.y, (float) p.z + 0.5f).setColor(c);
	}

	// ---------------------------------------------------------------- the lift and the lava

	private static void platform(Minecraft mc, PoseStack ps, MultiBufferSource buffers, Vec3 cam, int ox, double feet) {
		int light = LevelRenderer.getLightColor(mc.level, BlockPos.containing(ox + 0.5, feet + 1, TrialsPlan.LIFT_Z + 0.5));
		light = LightTexture.pack(Math.max(9, LightTexture.block(light)), 0);
		int r = Mth.ceil(TrialsPlan.LIFT_R);
		for (int x = -r; x <= r; x++) {
			for (int z = -r; z <= r; z++) {
				int d = x * x + z * z;
				if (d > TrialsPlan.LIFT_R * TrialsPlan.LIFT_R) {
					continue;
				}
				BlockState s = (d > 17 ? Blocks.POLISHED_BLACKSTONE : d < 2 ? Blocks.GOLD_BLOCK : Blocks.CUT_RED_SANDSTONE).defaultBlockState();
				ps.pushPose();
				ps.translate(ox + x - cam.x, feet - 1 - cam.y, TrialsPlan.LIFT_Z + z - cam.z);
				mc.getBlockRenderer().renderSingleBlock(s, ps, buffers, light, OverlayTexture.NO_OVERLAY);
				ps.popPose();
			}
		}
	}

	/** One strip a block wide per row, with vanilla's own lava picture running along it. */
	private static void lava(PoseStack ps, MultiBufferSource buffers, Vec3 cam, int ox, float y, long time) {
		VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(LAVA));
		int f = (int) (time / 2 % 38);
		float v0 = (f < 20 ? f : 38 - f) / 20f + 0.0005f, v1 = v0 + 1 / 20f - 0.001f;
		ps.pushPose();
		ps.translate(ox + 0.5 - cam.x, y - cam.y, 0.5 - cam.z);
		PoseStack.Pose pose = ps.last();
		float big = TrialsPlan.FLOOR_R + 1.5f;
		for (int z = -82; z < 82; z++) {
			float half = (float) Math.sqrt(Math.max(0, big * big - (z + 0.5f) * (z + 0.5f)));
			if (half <= 0) {
				continue;
			}
			lavaVertex(vc, pose, -half, z, -half, v0);
			lavaVertex(vc, pose, -half, z + 1, -half, v1);
			lavaVertex(vc, pose, half, z + 1, half, v1);
			lavaVertex(vc, pose, half, z, half, v0);
		}
		ps.popPose();
	}

	private static void lavaVertex(VertexConsumer vc, PoseStack.Pose pose, float x, float z, float u, float v) {
		vc.addVertex(pose, x, 0, z).setColor(-1).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
	}
}
