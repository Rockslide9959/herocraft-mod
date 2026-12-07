package com.projecthero.mod.client.shazam;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.client.quirk.fx.QuirkFxDraw;
import com.projecthero.mod.shazam.network.ShazamFxPayload;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2 (user: "Add smoke to his transformation aswell please like how it is in the movies"): the bolt strikes and thick smoke
 * swallows him, rolls outward along the ground and up, and thins to show him changed. Drawn as geometry, not particles, so it is the
 * same at every particle setting. Each burst is three groups of puffs whose whole path is worked out from the payload's seed:
 * <ul>
 *   <li><b>core</b>: full size from the first frame, packed over his body, so the suit (and Billy's size) changes unseen;</li>
 *   <li><b>roll</b>: billows racing out along the ground and curling over;</li>
 *   <li><b>plume</b>: billows climbing above him.</li>
 * </ul>
 * The lightning lights it from inside: white-gold at the strike, then a few flickers with arcs crawling through it. The burst follows
 * him for its first ticks, then stays where it is. Seen from inside (his own first person, or a bystander standing in it) it clears
 * much sooner, and his own view gets a short veil of puffs that part from the middle ({@link #veil}): gone in {@link #VEIL_TICKS}.
 */
public final class ShazamSmokeFx {
	private static final ResourceLocation SMOKE = ProjectHeroMod.id("textures/entity/shazam/smoke.png");
	/** He is followed for this long; by then the swap is done. */
	private static final float FOLLOW = 5f;
	public static final float VEIL_TICKS = 16f;
	private static final int LIT = 0xFFF1C4;

	private static final int CORE = 0;
	private static final int ROLL = 1;
	private static final int PLUME = 2;

	private record Puff(int group, float angle, float dist, float y, float rise, float r0, float r1, float life, float tone, int frame, float spin,
			float phase) {
	}

	private static final class Burst {
		final ShazamFxPayload p;
		final double start;
		final List<Puff> puffs = new ArrayList<>();
		/** When, and where in the cloud, the lightning flickers inside it. */
		final float[] pulseAt = new float[3];
		final Vec3[] pulse = new Vec3[3];
		Vec3 at;

		Burst(ShazamFxPayload p, double start) {
			this.p = p;
			this.start = start;
			this.at = new Vec3(p.ax(), p.ay(), p.az());
			RandomSource r = RandomSource.create(p.seed());
			boolean big = p.size() >= 1f;
			add(r, CORE, big ? 34 : 14);
			add(r, ROLL, big ? 84 : 18);
			add(r, PLUME, big ? 34 : 5);
			for (int i = 0; i < pulse.length; i++) {
				pulseAt[i] = 5f + i * 4.5f + r.nextFloat() * 2f;
				double a = r.nextDouble() * Math.PI * 2;
				double d = 0.7 + i * 0.5;
				pulse[i] = new Vec3(Math.cos(a) * d, 0.7 + r.nextDouble() * 1.3, Math.sin(a) * d);
			}
		}

		private void add(RandomSource r, int group, int n) {
			float longest = p.life();
			for (int i = 0; i < n; i++) {
				float ang = (i + r.nextFloat() * 0.8f) * Mth.TWO_PI * (group == CORE ? 0.382f : 1f / n * (group == ROLL ? 3f : 2f));
				float u = r.nextFloat();
				puffs.add(switch (group) {
					case CORE -> new Puff(CORE, ang, 0.15f + 0.4f * u, 0.15f + 2.0f * i / n, 0.5f, 0.55f + 0.15f * u, 0.85f, longest * (0.34f + 0.16f * r.nextFloat()),
							0.75f + 0.25f * r.nextFloat(), r.nextInt(4), (r.nextFloat() - 0.5f) * 0.6f, r.nextFloat() * Mth.TWO_PI);
					case ROLL -> new Puff(ROLL, ang, 1.3f + 2.3f * u, 0.3f + 0.9f * r.nextFloat() * (1f - 0.5f * u), 0.25f + 0.5f * r.nextFloat(), 0.4f, 0.6f + 0.38f * r.nextFloat(),
							longest * (0.5f + 0.5f * u * r.nextFloat() + 0.12f * u), 0.7f + 0.3f * r.nextFloat(), r.nextInt(4), (r.nextFloat() - 0.5f) * 1.1f,
							r.nextFloat() * Mth.TWO_PI);
					default -> new Puff(PLUME, ang, 0.3f + 0.9f * u, 1.1f + 0.9f * r.nextFloat(), 0.4f + 1.8f * r.nextFloat(), 0.45f, 0.75f + 0.4f * r.nextFloat(),
							longest * (0.5f + 0.4f * r.nextFloat()), 0.7f + 0.3f * r.nextFloat(), r.nextInt(4), (r.nextFloat() - 0.5f) * 0.9f,
							r.nextFloat() * Mth.TWO_PI);
				});
			}
		}
	}

	private static final List<Burst> LIVE = new ArrayList<>();

	private ShazamSmokeFx() {
	}

	public static void reset() {
		LIVE.clear();
	}

	public static void receive(ShazamFxPayload p) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) {
			return;
		}
		if (LIVE.size() > 12) {
			LIVE.remove(0);
		}
		LIVE.add(new Burst(p, mc.level.getGameTime()));
	}

	private static float smooth(float x) {
		x = Mth.clamp(x, 0f, 1f);
		return x * x * (3f - 2f * x);
	}

	private static float easeOut(float x) {
		x = 1f - Mth.clamp(x, 0f, 1f);
		return 1f - x * x * x;
	}

	/** The strike's light on the whole cloud: full for two ticks, then dying away. */
	private static float flash(float t) {
		return t < 2f ? 1f : Mth.clamp(1f - (t - 2f) / 7f, 0f, 1f) * 0.8f;
	}

	private static float pulse(float t, float at) {
		return t < at ? 0f : Mth.clamp(1f - (t - at) / 2.5f, 0f, 1f);
	}

	public static void render(WorldRenderContext ctx) {
		Minecraft mc = Minecraft.getInstance();
		if (LIVE.isEmpty() || mc.level == null || ctx.consumers() == null || ctx.matrixStack() == null) {
			return;
		}
		float partial = ctx.tickCounter().getGameTimeDeltaPartialTick(false);
		double now = mc.level.getGameTime() + partial;
		Vec3 cam = ctx.camera().getPosition();
		for (Iterator<Burst> it = LIVE.iterator(); it.hasNext();) {
			Burst b = it.next();
			float t = (float) (now - b.start);
			if (t > b.p.life() || t < -40f) {
				it.remove();
				continue;
			}
			t = Math.max(0f, t);
			Entity who = mc.level.getEntity(b.p.entity());
			if (who != null && t < FOLLOW && who.distanceToSqr(b.at) < 64 * 64) {
				b.at = who.getPosition(partial);
			}
			draw(mc, ctx, b, t, cam, who == mc.getCameraEntity() && !ctx.camera().isDetached());
		}
	}

	private static void draw(Minecraft mc, WorldRenderContext ctx, Burst b, float t, Vec3 cam, boolean own) {
		float size = b.p.size();
		// from inside it clears much sooner: his own eyes by 11 ticks, a bystander standing in it by 22
		float inside = own ? 1f - smooth((t - 3f) / 8f)
				: Mth.lerp(smooth((float) (cam.distanceTo(b.at.add(0, 1.2 * size, 0)) / size - 1.8) / 1.2f), 1f - smooth((t - 10f) / 12f), 1f);
		if (inside <= 0.01f) {
			return;
		}
		PoseStack.Pose pose = ctx.matrixStack().last();
		Quaternionf rot = ctx.camera().rotation();
		int world = LevelRenderer.getLightColor(mc.level, BlockPos.containing(b.at.x, b.at.y + 1, b.at.z));
		boolean big = size >= 1f;
		float flash = big ? flash(t) : 0f;
		VertexConsumer vc = QuirkFxDraw.matter(ctx.consumers(), SMOKE); // (this buffer sorts its quads back to front itself)
		for (Puff p : b.puffs) {
			if (t >= p.life || (own && p.group == CORE)) {
				continue;
			}
			float k = t / p.life;
			float out = p.group == CORE ? p.dist + 0.9f * smooth(k) : 0.35f + (p.dist - 0.35f) * easeOut(t / 15f);
			// the billows turn over as they go: round a little circle standing in the direction they roll
			float curl = p.group == CORE ? 0f : 0.14f * Math.min(1f, t / 8f);
			out += curl * Mth.cos(p.phase - t * 0.22f);
			float y = p.y + p.rise * easeOut(t / (p.group == PLUME ? 26f : 34f)) + curl * Mth.sin(p.phase - t * 0.22f);
			float r = Mth.lerp(easeOut(t / 14f), p.r0, p.r1) * size;
			Vec3 at = b.at.add(Mth.cos(p.angle) * out * size, Math.max(y * size, r * 0.55), Mth.sin(p.angle) * out * size);
			float alpha = inside * (1f - smooth((k - 0.5f) / 0.5f));
			float near = (float) at.distanceTo(cam) - r * 0.5f;
			alpha *= own ? smooth((near - 0.8f) / 1.2f) : smooth((near - 0.1f) / 0.7f); // never a wall of grey right in the lens
			if (alpha <= 0.11f) {
				continue; // (the shader drops anything fainter)
			}
			float glow = flash * (1.15f - 0.22f * out);
			for (int i = 0; big && i < b.pulse.length; i++) {
				float q = pulse(t, b.pulseAt[i]);
				if (q > 0f) {
					glow = Math.max(glow, q * Mth.clamp(1.25f - (float) at.distanceTo(b.at.add(b.pulse[i])) * 0.75f, 0f, 0.9f));
				}
			}
			glow = Mth.clamp(glow, 0f, 1f);
			// grey-brown smoke, darker low down; it pales as it thins
			float tone = p.tone * (0.72f + 0.1f * Math.min(2f, y)) + 0.12f * k;
			int grey = (Mth.clamp((int) (214 * tone), 0, 255) << 16) | (Mth.clamp((int) (208 * tone), 0, 255) << 8) | Mth.clamp((int) (206 * tone), 0, 255);
			int light = LightTexture.pack(Math.max(LightTexture.block(world), Math.round(15 * glow)), LightTexture.sky(world));
			QuirkFxDraw.billboard(vc, pose, rot, new Vector3f((float) (at.x - cam.x), (float) (at.y - cam.y), (float) (at.z - cam.z)), r, p.spin * (0.4f + t / 24f),
					p.frame / 4f, (p.frame + 1) / 4f, QuirkFxDraw.lerpRgb(glow, grey, LIT), alpha, false, light);
		}
		if (!big || own) {
			return;
		}
		for (int i = 0; i < b.pulse.length; i++) {
			float q = pulse(t, b.pulseAt[i]);
			if (q > 0.05f) {
				RandomSource r = RandomSource.create(b.p.seed() + i * 101L + (int) (t / 2f));
				Vec3 c = b.at.add(b.pulse[i]);
				List<Vec3> ends = new ArrayList<>();
				for (int n = 0; n < 3; n++) {
					ends.add(c);
					ends.add(c.add((r.nextDouble() - 0.5) * 2.4, (r.nextDouble() - 0.4) * 1.6, (r.nextDouble() - 0.5) * 2.4));
				}
				ShazamBoltFx.arcs(ctx, ends, b.p.seed() + (int) (t / 2f) * 7919, q);
			}
		}
	}

	/** His own first person: smoke over the whole view at the strike, parting from the middle and gone in {@link #VEIL_TICKS}. */
	public static void veil(GuiGraphics g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		if (LIVE.isEmpty() || mc.level == null || mc.player == null || !mc.options.getCameraType().isFirstPerson()) {
			return;
		}
		double now = mc.level.getGameTime() + delta.getGameTimeDeltaPartialTick(false);
		for (Burst b : LIVE) {
			float t = (float) Math.max(0.0, now - b.start);
			if (b.p.size() < 1f || b.p.entity() != mc.player.getId() || t >= VEIL_TICKS) {
				continue;
			}
			int w = g.guiWidth();
			int h = g.guiHeight();
			float flash = flash(t);
			float solid = 1f - smooth((t - 2f) / 5f);
			if (solid > 0.01f) {
				g.fill(0, 0, w, h, (Math.round(255 * solid) << 24) | QuirkFxDraw.lerpRgb(flash, 0x8E8A88, LIT));
			}
			RandomSource r = RandomSource.create(b.p.seed());
			RenderSystem.enableBlend();
			int cols = 10;
			int rows = 6;
			for (int i = 0; i < cols * rows; i++) {
				float fx = ((i % cols) + 0.5f + (r.nextFloat() - 0.5f) * 0.8f) / cols * 2f - 1f;
				float fy = ((i / cols) + 0.5f + (r.nextFloat() - 0.5f) * 0.8f) / rows * 2f - 1f;
				float edge = Math.min(1f, Mth.sqrt(fx * fx + fy * fy) / 1.2f);
				float end = 7f + (VEIL_TICKS - 7f) * edge; // the middle clears first
				float a = 1f - smooth((t - end * 0.35f) / (end * 0.65f));
				float tone = 0.72f + 0.25f * r.nextFloat();
				int frame = r.nextInt(4);
				if (a <= 0.01f) {
					continue;
				}
				float push = 1f + 0.7f * easeOut(t / VEIL_TICKS);
				int s = Math.round(h * (0.42f + 0.25f * t / VEIL_TICKS));
				int rgb = QuirkFxDraw.lerpRgb(flash, 0xD8D3D0, LIT);
				float lit = Mth.lerp(flash, tone, 1f);
				g.setColor(((rgb >> 16) & 255) / 255f * lit, ((rgb >> 8) & 255) / 255f * lit, (rgb & 255) / 255f * lit, a);
				g.blit(SMOKE, Math.round(w * (0.5f + 0.5f * fx * push)) - s / 2, Math.round(h * (0.5f + 0.5f * fy * push)) - s / 2, s, s, frame * 32, 0, 32, 32, 128, 32);
			}
			g.setColor(1f, 1f, 1f, 1f);
		}
	}
}
