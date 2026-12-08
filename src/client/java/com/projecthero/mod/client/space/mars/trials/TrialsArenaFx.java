package com.projecthero.mod.client.space.mars.trials;

import org.joml.Matrix4f;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexBuffer;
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
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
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

	/** [sector * PHASES + phase][0 sitting, 1 arms up] */
	private static VertexBuffer[][] crowd;
	private static boolean crowdFancy;
	private static VertexBuffer bowl, lava;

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
			lava(ctx, cam, ox, (float) (TrialsPlan.FLOOR + lava - 0.02));
		} else if (TrialsArenaFx.lava != null) {
			TrialsArenaFx.lava.close(); // made anew each time: a resource reload moves the picture
			TrialsArenaFx.lava = null;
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
	private static final int[] CLOTH = {0xA8281A, 0xC0402A, 0x7A2018, 0xD8B878, 0x3B2420, 0xC09A58, 0xD8A040, 0xE4D4B0, 0x2F6E64, 0xB85030, 0x46948A};

	private static final int[] HAIR = {0x1E1512, 0x2E1D16, 0x1E1512, 0x8E2A1A, 0xC79A3A, 0x4A3A30};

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
		box(bb, p, angle, 0, h, 0.03f, 0.2f * s, 0.34f * s, 0.2f, skin, light * 1.1f);
		// hair, a hood or a helmet; knees on the seat in front; sleeves
		box(bb, p, angle, 0, h + 0.34f * s, 0.01f, 0.22f * s, 0.13f * s, 0.23f, HAIR[(skin * 31 + cloth) % HAIR.length], light);
		if (!standing) {
			box(bb, p, angle, 0, 0, 0.3f, 0.24f * s, 0.36f * s, 0.2f, shade(cloth, 0.7f) & 0xFFFFFF, light);
		}
		if (!arms) {
			box(bb, p, angle, 0, h - 0.55f * s, 0.04f, 0.37f * s, 0.46f * s, 0.12f, shade(cloth, 0.82f) & 0xFFFFFF, light);
		}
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
		// radius and height where each ring starts; a little behind the real stone everywhere, painted with the colours of the real blocks
		float[][] rings = {{80.8f, 62.5f}, {80.8f, 76.5f}, {84.8f, 76.4f}, {108.4f, 86.4f}, {108.5f, 96.6f}, {109.8f, 96.8f}, {133.4f, 107.4f}, {133.5f, 118.6f},
				{134.8f, 118.8f}, {156.6f, 129.4f}, {163.4f, 129.8f}, {163.8f, 153}, {155.5f, 155.5f}, {150, 173}, {128, 182}, {100, 189}, {64, 194}, {30, 197}, {0, 198}};
		BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
		int n = 256;
		for (int i = 0; i < n; i++) {
			double a0 = i * Math.PI * 2 / n, a1 = (i + 1) * Math.PI * 2 / n, mid = (a0 + a1) / 2;
			int gate = (int) Math.round(mid / (Math.PI / 4)) % 8;
			double off = Math.abs(mid / (Math.PI / 4) - Math.round(mid / (Math.PI / 4))) * (Math.PI / 4) * 81;
			boolean open = off < TrialsPlan.gateHalfWidth(gate) + 1.5;
			for (int k = 0; k + 1 < rings.length; k++) {
				if (k == 0 && open) {
					// a gate: the dark end of its tunnel, so the way in isn't walled up
					quad(bb, new float[] {101.5f, 62.5f}, new float[] {101.5f, gate == 4 ? 88 : 75}, a0, a1, 0xFF0C0706);
					continue;
				}
				if (open && k < 3 && rings[k + 1][1] < TrialsPlan.FLOOR + TrialsPlan.gateHeight(gate)) {
					continue;
				}
				float dr = rings[k + 1][0] - rings[k][0], dy = rings[k + 1][1] - rings[k][1];
				int parts = Math.max(1, Math.round(Math.max(Math.abs(dr), Math.abs(dy)) / 2));
				for (int j = 0; j < parts; j++) {
					float[] from = {rings[k][0] + dr * j / parts, rings[k][1] + dy * j / parts};
					float[] to = {rings[k][0] + dr * (j + 1) / parts, rings[k][1] + dy * (j + 1) / parts};
					float light = k > 11 ? 0.34f : k == 10 ? 0.45f : 0.6f;
					quad(bb, from, to, a0, a1, shade(stone((from[0] + to[0]) / 2, (from[1] + to[1]) / 2, mid), light));
				}
			}
		}
		return upload(bb.buildOrThrow());
	}

	/** The map colour of the real block round here. */
	private static int stone(double r, double y, double a) {
		for (int i = 0; i < 4; i++) {
			Vec3 p = TrialsPlan.polar(r + i * 0.8, a, y);
			BlockState s = ArenaShape.at(ArenaShape.col(Mth.floor(p.x), Mth.floor(p.z)), Mth.floor(y) + (r > 150 && y > 160 ? i * 2 : 0));
			int c = s.getMapColor(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, BlockPos.ZERO).col;
			if (c != 0) {
				return c;
			}
		}
		return 0x7A3A22;
	}

	private static void quad(BufferBuilder bb, float[] from, float[] to, double a0, double a1, int c) {
		ring(bb, from, a0, c);
		ring(bb, from, a1, c);
		ring(bb, to, a1, c);
		ring(bb, to, a0, c);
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

	/** One square a block for the whole floor, in a buffer; the game animates its own lava picture. */
	private static void lava(WorldRenderContext ctx, Vec3 cam, int ox, float y) {
		if (lava == null) {
			lava = buildLava();
		}
		RenderSystem.enableDepthTest();
		RenderSystem.depthMask(true);
		RenderSystem.disableCull();
		RenderSystem.setShaderColor(1, 1, 1, 1);
		RenderSystem.setShaderTexture(0, TextureAtlas.LOCATION_BLOCKS);
		lava.bind();
		lava.drawWithShader(new Matrix4f(ctx.positionMatrix()).translate((float) (ox - cam.x), (float) (y - cam.y), (float) -cam.z), ctx.projectionMatrix(),
				GameRenderer.getPositionTexShader());
		VertexBuffer.unbind();
		RenderSystem.enableCull();
	}

	private static VertexBuffer buildLava() {
		TextureAtlasSprite t = Minecraft.getInstance().getBlockRenderer().getBlockModelShaper().getBlockModel(Blocks.LAVA.defaultBlockState()).getParticleIcon();
		BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
		float big = TrialsPlan.FLOOR_R + 1.5f;
		for (int x = -82; x < 83; x++) {
			for (int z = -82; z < 83; z++) {
				if (x * x + z * z < big * big) {
					bb.addVertex(x, 0, z).setUv(t.getU0(), t.getV0());
					bb.addVertex(x, 0, z + 1).setUv(t.getU0(), t.getV1());
					bb.addVertex(x + 1, 0, z + 1).setUv(t.getU1(), t.getV1());
					bb.addVertex(x + 1, 0, z).setUv(t.getU1(), t.getV0());
				}
			}
		}
		return upload(bb.buildOrThrow());
	}
}
