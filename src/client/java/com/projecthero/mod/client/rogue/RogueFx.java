package com.projecthero.mod.client.rogue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.rogue.Rogue;
import com.projecthero.mod.rogue.RogueConfig;
import com.projecthero.mod.rogue.RogueNet;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.5 Rogue on the client: the Absorb Meters she sees over heads (and her HUD reads), the glimpse glow, and <b>the flash</b>: a
 * see-through silhouette of the drained body in the stolen move's colour over her (the animated show's look), scaled to her size. The
 * Total Drain flash is longer and walks into her.
 */
public final class RogueFx {
	private static final ResourceLocation WHITE = ProjectHeroMod.id("textures/entity/mutation/white.png");

	/** One meter as the server last told it. */
	public record Meter(float value, int fills, long at) {
	}

	private record Flash(int rogue, int victim, int colour, boolean total, long start) {
	}

	private static final Map<Integer, Meter> METERS = new HashMap<>();
	private static final Map<Integer, Long> GLOW = new HashMap<>();
	private static final List<Flash> FLASHES = new ArrayList<>();
	/** The entity her last meter news was about (the HUD's line). */
	static int focus = -1;
	/** Game time a Total Drain flash on the local player started (the screen edge tint), and its colour. */
	static long totalAt = -1000L;
	static int totalColour;

	private RogueFx() {
	}

	static void clear() {
		METERS.clear();
		GLOW.clear();
		FLASHES.clear();
		focus = -1;
		totalAt = -1000L;
	}

	static long now() {
		ClientLevel l = Minecraft.getInstance().level;
		return l == null ? 0L : l.getGameTime();
	}

	static void meter(RogueNet.MeterPayload m) {
		if (m.value() <= 0f && m.fills() == 0) {
			METERS.remove(m.entity());
		} else {
			METERS.put(m.entity(), new Meter(m.value(), m.fills(), now()));
		}
		focus = m.entity();
	}

	public static Meter meterOf(int entity) {
		Meter m = METERS.get(entity);
		return m == null || now() - m.at > 30 * 20 ? null : m;
	}

	static void flash(RogueNet.FlashPayload f) {
		FLASHES.add(new Flash(f.rogue(), f.victim(), f.colour(), f.total(), now()));
		Minecraft mc = Minecraft.getInstance();
		if (f.total() && mc.player != null && mc.player.getId() == f.rogue()) {
			totalAt = now();
			totalColour = f.colour();
		}
	}

	static void glimpse(RogueNet.GlimpsePayload g) {
		long until = now() + g.ticks();
		for (int id : g.entities()) {
			GLOW.put(id, until);
		}
	}

	/** From {@code RogueGlimpseGlowMixin}. */
	public static boolean glows(Entity e) {
		if (GLOW.isEmpty()) {
			return false;
		}
		Long until = GLOW.get(e.getId());
		return until != null && until > e.level().getGameTime();
	}

	// ---------------------------------------------------------------- drawing

	static void render(WorldRenderContext context) {
		Minecraft mc = Minecraft.getInstance();
		ClientLevel level = mc.level;
		PoseStack pose = context.matrixStack();
		MultiBufferSource buffers = context.consumers();
		if (level == null || pose == null || buffers == null || mc.player == null) {
			return;
		}
		float partial = context.tickCounter().getGameTimeDeltaPartialTick(false);
		Camera camera = context.camera();
		Vec3 cam = camera.getPosition();
		long now = level.getGameTime();
		GLOW.values().removeIf(t -> t <= now);
		if (Rogue.hasPower(mc.player)) {
			meters(mc, level, pose, buffers, cam, partial, now);
		}
		for (Iterator<Flash> it = FLASHES.iterator(); it.hasNext();) {
			Flash f = it.next();
			int length = f.total ? RogueConfig.FLASH_TOTAL_TICKS : RogueConfig.FLASH_TICKS;
			float t = (now - f.start + partial) / length;
			if (t >= 1f || t < 0f) {
				it.remove();
				continue;
			}
			Entity rogue = level.getEntity(f.rogue), victim = level.getEntity(f.victim);
			if (rogue == null || !(victim instanceof LivingEntity v) || rogue == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson()) {
				continue;
			}
			ghost(mc, pose, buffers, cam, partial, rogue, v, f, t);
		}
	}

	/** Her meters over the heads of what she touched: a bar, and the fills. */
	private static void meters(Minecraft mc, ClientLevel level, PoseStack pose, MultiBufferSource buffers, Vec3 cam, float partial, long now) {
		Font font = mc.font;
		for (Map.Entry<Integer, Meter> en : METERS.entrySet()) {
			Meter m = en.getValue();
			Entity e = level.getEntity(en.getKey());
			if (e == null || now - m.at > 30 * 20 || e.distanceToSqr(cam) > 48 * 48) {
				continue;
			}
			Vec3 at = e.getPosition(partial).add(0, e.getBbHeight() + (e.shouldShowName() ? 0.75 : 0.45), 0).subtract(cam);
			int bars = 20, full = Math.round(m.value / RogueConfig.METER_FULL * bars);
			StringBuilder fill = new StringBuilder(), rest = new StringBuilder();
			for (int i = 0; i < bars; i++) {
				(i < full ? fill : rest).append('|');
			}
			Component text = Component.literal(fill.toString()).withColor(m.fills >= RogueConfig.FILL_DAMAGE_COUNT ? 0x9A9A9A : 0xB8F08C)
					.append(Component.literal(rest.toString()).withColor(0x404840))
					.append(Component.literal(m.fills > 0 ? " x" + m.fills : "").withColor(0xF2C230));
			pose.pushPose();
			pose.translate(at.x, at.y, at.z);
			pose.mulPose(mc.getEntityRenderDispatcher().cameraOrientation());
			pose.scale(0.025f, -0.025f, 0.025f);
			float x = -font.width(text) / 2f;
			font.drawInBatch(text, x, 0, 0xFFFFFFFF, false, pose.last().pose(), buffers, Font.DisplayMode.SEE_THROUGH, 0x50000000, LightTexture.FULL_BRIGHT);
			pose.popPose();
		}
	}

	/** The drained body, a tinted silhouette over her. */
	private static void ghost(Minecraft mc, PoseStack pose, MultiBufferSource buffers, Vec3 cam, float partial, Entity rogue, LivingEntity v, Flash f, float t) {
		EntityRenderer<? super LivingEntity> renderer = mc.getEntityRenderDispatcher().getRenderer(v);
		float alpha = f.total ? 0.65f * (t < 0.15f ? t / 0.15f : 1f - Mth.clamp((t - 0.6f) / 0.4f, 0f, 1f))
				: 0.6f * (t < 0.2f ? t / 0.2f : 1f - (t - 0.2f) / 0.8f);
		float scale = Mth.clamp(rogue.getBbHeight() / Math.max(0.3f, v.getBbHeight()), 0.35f, 1.6f) * (f.total ? 1f : 1.05f + 0.1f * t);
		float yaw = Mth.rotLerp(partial, rogue.yRotO, rogue.getYRot());
		Vec3 at = rogue.getPosition(partial).subtract(cam);
		if (f.total) { // it walks into her
			Vec3 ahead = Vec3.directionFromRotation(0, yaw).scale(1.6 * (1 - Mth.clamp(t / 0.75f, 0f, 1f)));
			at = at.add(ahead);
		}
		int rgb = f.colour & 0xFFFFFF;
		MultiBufferSource ghost = type -> new Tinted(buffers.getBuffer(RenderType.entityTranslucentEmissive(WHITE)), rgb, alpha);
		pose.pushPose();
		pose.translate(at.x, at.y, at.z);
		pose.scale(scale, scale, scale);
		if (f.total) {
			pose.mulPose(Axis.YP.rotationDegrees(180f)); // facing her as it comes
		}
		float bodyO = v.yBodyRotO, body = v.yBodyRot, headO = v.yHeadRotO, head = v.yHeadRot;
		boolean hide = mc.options.hideGui;
		mc.options.hideGui = true; // no name tag on the ghost
		try {
			v.yBodyRotO = v.yBodyRot = yaw;
			v.yHeadRotO = v.yHeadRot = yaw;
			renderer.render(v, yaw, partial, pose, ghost, LightTexture.FULL_BRIGHT);
		} catch (RuntimeException ex) {
			ProjectHeroMod.LOGGER.debug("Rogue flash of {} skipped: {}", v, ex.toString());
		} finally {
			mc.options.hideGui = hide;
			v.yBodyRotO = bodyO;
			v.yBodyRot = body;
			v.yHeadRotO = headO;
			v.yHeadRot = head;
			pose.popPose();
		}
	}

	/** Every vertex in one colour, see-through, lit at full. */
	private record Tinted(VertexConsumer inner, int rgb, float alpha) implements VertexConsumer {
		@Override
		public VertexConsumer addVertex(float x, float y, float z) {
			inner.addVertex(x, y, z);
			return this;
		}

		@Override
		public VertexConsumer setColor(int r, int g, int b, int a) {
			inner.setColor(rgb >> 16 & 0xFF, rgb >> 8 & 0xFF, rgb & 0xFF, Math.round(Mth.clamp(alpha, 0f, 1f) * (a / 255f) * 255));
			return this;
		}

		@Override
		public VertexConsumer setUv(float u, float v) {
			inner.setUv(0.5f, 0.5f);
			return this;
		}

		@Override
		public VertexConsumer setUv1(int u, int v) {
			inner.setUv1(u, v);
			return this;
		}

		@Override
		public VertexConsumer setUv2(int u, int v) {
			inner.setUv2(LightTexture.FULL_BRIGHT & 0xFFFF, LightTexture.FULL_BRIGHT >> 16 & 0xFFFF);
			return this;
		}

		@Override
		public VertexConsumer setNormal(float x, float y, float z) {
			inner.setNormal(x, y, z);
			return this;
		}
	}
}
