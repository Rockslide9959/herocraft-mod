package com.projecthero.mod.client.ghostrider;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.projecthero.mod.ghostrider.GhostRiderConfig;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import org.joml.Matrix4f;

/**
 * v0.18.11 the change through his own eyes, and the light it throws.
 *
 * <p><b>First person</b> ({@link #render}): as his face burns, heat closes in from the edges of the screen and flames climb up them; the
 * burst is one warm flash that fades in half a second; then the fire stands round the edges, the middle always clear, and dies down with
 * the blaze. Nothing here flickers over the whole screen.
 *
 * <p><b>The light</b> ({@link #tick}): while the skull bursts and blazes, a light block stands at his head -- on this client only, in air
 * only, and put back as it was a moment later, so nothing ever reaches the world.
 */
final class GhostRiderChangeView {
	private GhostRiderChangeView() {
	}

	static void render(GuiGraphics g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer p = mc.player;
		if (p == null || mc.options.hideGui || !mc.options.getCameraType().isFirstPerson() || p.isSpectator()) {
			return;
		}
		float partial = delta.getGameTimeDeltaPartialTick(false);
		GhostRiderRender.Anim a = GhostRiderRender.anim(p, partial);
		if (a.settled()) {
			return;
		}
		float time = p.tickCount + partial;
		float melt = Mth.clamp(a.melt(), 0f, 1f), burst = a.sinceBurst();
		boolean rising = a.mask() == GhostRiderRender.UNION;
		float heat, fire, flash = 0f;
		if (a.back()) {
			heat = rising ? 0.25f * a.wrap() : 0.45f * a.skull();
			fire = rising ? 0f : 0.3f * a.skull();
		} else if (burst >= 0f || rising) {
			heat = 0.9f * a.blaze();
			fire = 0.35f * a.blaze() + (burst >= 0f && burst < 8f ? 0.2f * (1f - burst / 8f) : 0f);
			flash = burst >= 0f ? 0.78f * (1f - GhostRiderFlames.smooth(burst / 9f)) : 0f;
		} else {
			float hold = GhostRiderFlames.smooth((a.age() - GhostRiderConfig.MELT_END) / 7f); // the breath held: the fire draws back
			heat = 0.18f * Math.min(1f, a.wrap() * 3f) * (1f - melt) + 0.85f * melt;
			fire = 0.26f * melt * (1f - 0.75f * hold);
		}
		int w = g.guiWidth(), h = g.guiHeight();
		g.flush();
		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		RenderSystem.disableDepthTest();
		RenderSystem.depthMask(false);
		Matrix4f m = g.pose().last().pose();
		if (heat > 0.01f) {
			vignette(m, w, h, heat * (0.92f + 0.08f * Mth.sin(time * 0.35f)), a.blue());
		}
		if (fire > 0.01f) {
			flames(m, w, h, fire, time, a.blue());
		}
		if (flash > 0.01f) {
			int c = (int) (255 * flash) << 24 | (a.blue() ? 0xBFE2FF : 0xFFDF9C);
			g.fill(0, 0, w, h, c);
			g.flush();
		}
		RenderSystem.depthMask(true);
		RenderSystem.enableDepthTest();
	}

	/** Heat from the edges in; the middle stays clear. */
	private static void vignette(Matrix4f m, int w, int h, float k, boolean blue) {
		RenderSystem.setShader(GameRenderer::getPositionColorShader);
		BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
		float dx = w * 0.3f, dy = h * 0.34f;
		int out = (int) (190 * Math.min(1f, k)) << 24 | (blue ? 0x0A2E8C : 0x8C1E04), in = blue ? 0x0A2E8C : 0x8C1E04;
		float[][] o = { { 0, 0 }, { w, 0 }, { w, h }, { 0, h } }, i = { { dx, dy }, { w - dx, dy }, { w - dx, h - dy }, { dx, h - dy } };
		for (int s = 0; s < 4; s++) {
			int n = (s + 1) % 4;
			b.addVertex(m, o[s][0], o[s][1], 0).setColor(out);
			b.addVertex(m, i[s][0], i[s][1], 0).setColor(in);
			b.addVertex(m, i[n][0], i[n][1], 0).setColor(in);
			b.addVertex(m, o[n][0], o[n][1], 0).setColor(out);
		}
		RenderSystem.disableCull();
		BufferUploader.drawWithShader(b.buildOrThrow());
		RenderSystem.enableCull();
	}

	/** Flames along the bottom and climbing the sides, {@code k} of the screen's height tall in the middle of each edge. */
	private static void flames(Matrix4f m, int w, int h, float k, float time, boolean blue) {
		RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
		RenderSystem.setShaderTexture(0, blue ? GhostRiderFlames.FLAME_BLUE : GhostRiderFlames.FLAME);
		BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
		int n = 15;
		for (int i = 0; i < n; i++) {
			float x = (i + 0.5f) / n, edge = Math.abs(x - 0.5f) * 2f; // tall in the corners, low under the crosshair
			float tall = h * k * (0.16f + 1.6f * edge * edge * edge) * (0.85f + 0.3f * GhostRiderFlames.hash(i, 90)) * (0.92f + 0.08f * Mth.sin(time * 0.6f + i));
			flame(b, m, x * w, h + 2, w / (float) n * 1.05f, tall, time, i);
		}
		for (int side = 0; side < 2; side++) {
			for (int i = 0; i < 5; i++) {
				float y = h * (0.95f - 0.17f * i), tall = h * k * (1.35f - 0.15f * i), x = side == 0 ? w * 0.012f * i : w - w * 0.012f * i;
				flame(b, m, x, y, w * (0.02f + 0.13f * k), tall, time, 30 + side * 7 + i);
			}
		}
		RenderSystem.disableCull();
		BufferUploader.drawWithShader(b.buildOrThrow());
		RenderSystem.enableCull();
	}

	private static void flame(BufferBuilder b, Matrix4f m, float x, float y, float half, float tall, float time, int seed) {
		int f = Math.floorMod((int) Math.floor(time * (0.75f + 0.3f * GhostRiderFlames.hash(seed, 91)) + 16 * GhostRiderFlames.hash(seed, 92)), 16);
		float u0 = f / 16f, u1 = (f + 1) / 16f;
		int c = 0xE6FFFFFF;
		b.addVertex(m, x - half, y - tall, 0).setUv(u0, 0f).setColor(c);
		b.addVertex(m, x - half, y, 0).setUv(u0, 1f).setColor(c);
		b.addVertex(m, x + half, y, 0).setUv(u1, 1f).setColor(c);
		b.addVertex(m, x + half, y - tall, 0).setUv(u1, 0f).setColor(c);
	}

	// ---------------------------------------------------------------- the light

	/** Light blocks this client is showing, and what was there. */
	private static final java.util.Map<BlockPos, BlockState> LIT = new java.util.HashMap<>();
	private static net.minecraft.client.multiplayer.ClientLevel litIn;

	static void tick(Minecraft mc) {
		if (mc.level == null) {
			reset();
			return;
		}
		if (litIn != mc.level) {
			LIT.clear(); // (that world is gone, and its lights with it)
			litIn = mc.level;
		}
		java.util.Map<BlockPos, Integer> want = new java.util.HashMap<>();
		for (net.minecraft.world.entity.player.Player p : mc.level.players()) {
			GhostRiderRender.Anim a = GhostRiderRender.anim(p, 0f);
			if (!a.settled() && a.blaze() > 0.05f && !p.isInvisible() && p.distanceToSqr(mc.gameRenderer.getMainCamera().getPosition()) < 48 * 48) {
				want.put(BlockPos.containing(p.getX(), p.getEyeY() + 0.2, p.getZ()), Mth.clamp(Math.round(5 + 10 * a.blaze()), 1, 15));
			}
		}
		LIT.entrySet().removeIf(e -> {
			if (want.containsKey(e.getKey())) {
				return false;
			}
			if (mc.level.getBlockState(e.getKey()).is(Blocks.LIGHT)) {
				mc.level.setBlock(e.getKey(), e.getValue(), 2 | 16);
			}
			return true;
		});
		want.forEach((pos, k) -> {
			BlockState now = mc.level.getBlockState(pos), lit = Blocks.LIGHT.defaultBlockState().setValue(net.minecraft.world.level.block.LightBlock.LEVEL, k);
			if (LIT.containsKey(pos) ? now.is(Blocks.LIGHT) && now != lit : now.isAir()) {
				LIT.putIfAbsent(pos, now);
				mc.level.setBlock(pos, lit, 2 | 16);
			}
		});
	}

	static void reset() {
		LIT.clear();
		litIn = null;
	}
}
