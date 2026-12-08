package com.projecthero.mod.client.space.mars.city;

import java.util.List;

import org.joml.Matrix4f;

import com.mojang.blaze3d.shaders.Uniform;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.space.SpaceDimensions;
import com.projecthero.mod.space.mars.city.CityCrowd;
import com.projecthero.mod.space.mars.city.CityCrowd.Arena;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;

import net.minecraft.client.GraphicsStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2: the crowds in the cities' arenas: player models in the Martians' own skins, in buffers that are built once (one a frame) and stay
 * on the graphics card. Everybody with the same skin is one group; a group sits, or jumps up cheering, by swapping its buffer.
 */
final class CityCrowdRenderer {
	private static final String[] SKINS = { "folk_m0", "folk_f1", "folk_m2", "folk_f3", "folk_m4", "folk_f5", "folk_m1", "folk_f0", "folk_m3", "folk_f2", "old_m0", "old_f1" };
	private static final int LIGHT = LightTexture.pack(10, 0);
	private static final float PX = 0.9375f / 16;

	private static List<Arena> arenas = List.of();
	/** [arena][skin][0 sitting, 1 cheering] */
	private static VertexBuffer[][][] built = {};
	private static boolean fancy;

	private CityCrowdRenderer() {
	}

	static void initialize() {
		ClientPlayNetworking.registerGlobalReceiver(CityCrowd.Payload.TYPE, (p, ctx) -> set(p.arenas()));
		ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> mc.execute(() -> set(List.of())));
		WorldRenderEvents.AFTER_ENTITIES.register(CityCrowdRenderer::render);
	}

	private static void set(List<Arena> now) {
		if (!now.equals(arenas)) {
			arenas = List.copyOf(now);
			forget();
		}
	}

	private static void forget() {
		for (VertexBuffer[][] arena : built) {
			for (VertexBuffer[] pair : arena) {
				for (VertexBuffer b : pair) {
					if (b != null) {
						b.close();
					}
				}
			}
		}
		built = new VertexBuffer[arenas.size()][SKINS.length][2];
	}

	private static void render(WorldRenderContext ctx) {
		Minecraft mc = Minecraft.getInstance();
		if (arenas.isEmpty() || mc.level == null || mc.level.dimension() != SpaceDimensions.MARS || MarsCitiesClient.deep() < 1) {
			return;
		}
		boolean rich = mc.options.graphicsMode().get() != GraphicsStatus.FAST;
		if (rich != fancy) {
			fancy = rich;
			forget();
		}
		Vec3 cam = ctx.camera().getPosition();
		float time = mc.level.getGameTime() % 100_000 + ctx.tickCounter().getGameTimeDeltaPartialTick(false);
		boolean make = true, on = false;
		ShaderInstance shader = GameRenderer.getRendertypeCutoutShader();
		if (shader == null) {
			return;
		}
		Uniform offset = shader.CHUNK_OFFSET;
		for (int i = 0; i < arenas.size(); i++) {
			Arena a = arenas.get(i);
			if (Math.hypot(a.x() - cam.x, a.z() - cam.z) > mc.gameRenderer.getRenderDistance() + a.outer() || !mc.level.hasChunk(a.x() >> 4, a.z() >> 4)
					|| ctx.frustum() != null && !ctx.frustum().isVisible(new AABB(a.x() - a.outer(), a.floor(), a.z() - a.outer(), a.x() + a.outer(), a.floor() + 40, a.z() + a.outer()))) {
				continue;
			}
			for (int s = 0; s < SKINS.length; s++) {
				float beat = time * 0.3f + s * 1.9f;
				int up = Mth.sin(time * 0.021f + s * 2.3f + i) + Mth.sin(time * 0.0083f) * 0.5f > 0.55f ? 1 : 0;
				VertexBuffer[] pair = built[i][s];
				for (int pose = 0; pose < 2 && make; pose++) {
					if (pair[pose] == null) {
						pair[pose] = new VertexBuffer(VertexBuffer.Usage.STATIC);
						pair[pose].bind();
						pair[pose].upload(people(a, s, pose == 1));
						VertexBuffer.unbind();
						make = false;
					}
				}
				VertexBuffer b = pair[up] != null ? pair[up] : pair[0];
				if (b == null) {
					continue;
				}
				if (!on) {
					on = true;
					RenderSystem.enableDepthTest();
					RenderSystem.depthMask(true);
					RenderSystem.disableBlend();
					RenderSystem.disableCull();
					RenderSystem.setShaderColor(1, 1, 1, 1);
					mc.gameRenderer.lightTexture().turnOnLightLayer();
				}
				RenderSystem.setShaderTexture(0, skin(s));
				if (offset != null) {
					offset.set((float) (a.x() + 0.5 - cam.x), (float) (a.floor() - cam.y + (b == pair[1] ? Math.max(0, Mth.sin(beat)) * 0.22f : 0)), (float) (a.z() + 0.5 - cam.z));
				}
				b.bind();
				b.drawWithShader(new Matrix4f(ctx.positionMatrix()), ctx.projectionMatrix(), shader);
			}
		}
		if (on) {
			VertexBuffer.unbind();
			if (offset != null) {
				offset.set(0f, 0f, 0f);
			}
			mc.gameRenderer.lightTexture().turnOffLightLayer();
			RenderSystem.enableCull();
		}
	}

	private static ResourceLocation skin(int s) {
		return ProjectHeroMod.id("textures/entity/martian/" + SKINS[s] + ".png");
	}

	// ------------------------------------------------------------------ building them

	private static MeshData people(Arena a, int skin, boolean up) {
		BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.BLOCK);
		RandomSource r = RandomSource.create(a.x() * 31L + a.z());
		boolean slim = SKINS[skin].contains("_f");
		for (int dx = -a.outer(); dx <= a.outer(); dx++) {
			for (int dz = -a.outer(); dz <= a.outer(); dz++) {
				if (!a.crowd(dx, dz)) {
					continue;
				}
				// always draw the same numbers, so every skin and pose agrees who sits where
				int who = r.nextInt(SKINS.length);
				boolean here = r.nextFloat() < (fancy ? 0.75f : 0.4f), both = r.nextBoolean();
				float size = 0.94f + r.nextFloat() * 0.12f, turn = (r.nextFloat() - 0.5f) * 0.4f, lean = r.nextFloat() * 0.25f;
				if (who == skin && here) {
					double f = Math.atan2(-dx, -dz) + turn;
					new Person(bb, dx, a.feet(dx, dz) - a.floor() - (up ? 0 : 0.62f * size), dz, (float) Math.sin(f), (float) Math.cos(f), size * PX).draw(slim, up, both, lean);
				}
			}
		}
		for (int i = 0; i < 4; i++) { // never an empty buffer
			bb.addVertex(0, -20, 0).setColor(0).setUv(0, 0).setLight(LIGHT).setNormal(0, 1, 0);
		}
		return bb.buildOrThrow();
	}

	/** Pixels of the player model: x to their left, y up from the feet, z ahead. (sin, cos) is the way they face. */
	private record Person(BufferBuilder bb, float x, float y, float z, float sin, float cos, float px) {
		void draw(boolean slim, boolean up, boolean both, float lean) {
			int w = slim ? 3 : 4;
			float leg = up ? 0 : 1.45f, right = up ? 2.8f - lean : 0.6f, left = up && both ? 2.7f : up ? 0.3f : 0.6f;
			box(-4, 0, -2, 4, 12, 4, 0, 16, 0, leg, 12);
			box(0, 0, -2, 4, 12, 4, 16, 48, 0, leg, 12);
			box(-4, 12, -2, 8, 12, 4, 16, 16, 0, 0, 0);
			box(-4, 12, -2, 8, 12, 4, 16, 32, 0.25f, 0, 0);
			box(-4 - w, 12, -2, w, 12, 4, 40, 16, 0, right, 22);
			box(4, 12, -2, w, 12, 4, 32, 48, 0, left, 22);
			box(-4, 24, -4, 8, 8, 8, 0, 0, 0, -lean * 0.5f, 24);
			box(-4, 24, -4, 8, 8, 8, 32, 0, 0.5f, -lean * 0.5f, 24);
		}

		/** A box of the skin's usual layout, grown by {@code g}, swung forward by {@code swing} round the height {@code pivot}. */
		private void box(float x0, float y0, float z0, int w, int h, int d, int u, int v, float g, float swing, float pivot) {
			float a = x0 - g, b = x0 + w + g, lo = y0 - g, hi = y0 + h + g, back = z0 - g, front = z0 + d + g, s = Mth.sin(swing), c = Mth.cos(swing);
			float[] t = { s, c, pivot };
			quad(t, 0.88f, a, hi, front, u + d, v + d, b, hi, front, u + d + w, v + d, b, lo, front, u + d + w, v + d + h, a, lo, front, u + d, v + d + h);
			quad(t, 0.6f, b, hi, back, u + 2 * d + w, v + d, a, hi, back, u + 2 * d + 2 * w, v + d, a, lo, back, u + 2 * d + 2 * w, v + d + h, b, lo, back, u + 2 * d + w, v + d + h);
			quad(t, 0.7f, a, hi, back, u, v + d, a, hi, front, u + d, v + d, a, lo, front, u + d, v + d + h, a, lo, back, u, v + d + h);
			quad(t, 0.7f, b, hi, front, u + d + w, v + d, b, hi, back, u + 2 * d + w, v + d, b, lo, back, u + 2 * d + w, v + d + h, b, lo, front, u + d + w, v + d + h);
			quad(t, 1f, a, hi, back, u + d, v, b, hi, back, u + d + w, v, b, hi, front, u + d + w, v + d, a, hi, front, u + d, v + d);
		}

		/** Four corners of x, y, z, u, v. */
		private void quad(float[] t, float shade, float... q) {
			for (int i = 0; i < 20; i += 5) {
				float dy = q[i + 1] - t[2], dz = q[i + 2];
				float ly = t[2] + dy * t[1] + dz * t[0], lz = dz * t[1] - dy * t[0], lx = q[i];
				bb.addVertex(x + (lx * cos + lz * sin) * px, y + ly * px, z + (lz * cos - lx * sin) * px).setColor(shade, shade, shade, 1f)
						.setUv(q[i + 3] / 64, q[i + 4] / 64).setLight(LIGHT).setNormal(0, 1, 0);
			}
		}
	}
}
