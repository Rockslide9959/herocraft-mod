package com.projecthero.mod.client.dampener;

import java.util.Map;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.client.gui.VanillaHud;
import com.projecthero.mod.dampener.ClientFields;
import com.projecthero.mod.dampener.Cuffs;
import com.projecthero.mod.dampener.Dampeners;
import com.projecthero.mod.dampener.PowersOff;
import com.projecthero.mod.squad.SquadKnockdown;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** v0.18.11: what a client shows of dampeners and cuffs: the sign on the HUD, the shimmer at a field's edge, the hum, the lead, the struggle. */
public final class DampenerClient {
	private static final int VIOLET = 0xFFC08CFF, RED = 0xFFFF6B5E, SIGN_W = 150;
	/** The shimmer shows this near to an edge, in patches of this size. */
	private static final double SEEN = 14;
	private static final int PATCH = 2;
	private static Hum hum;
	private static float shown;

	private DampenerClient() {
	}

	@SuppressWarnings({ "unchecked", "rawtypes" })
	public static void initialize() {
		MenuScreens.register(Dampeners.MENU, DampenerScreen::new);
		BlockEntityRenderers.register(Dampeners.BLOCK_ENTITY, DampenerRenderer::new);
		LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
			if (renderer instanceof LivingEntityRenderer r && r.getModel() instanceof HumanoidModel) {
				helper.register(new CuffsLayer(r));
			}
		});
		ClientTickEvents.END_CLIENT_TICK.register(DampenerClient::tick);
		HudRenderCallback.EVENT.register(DampenerClient::hud);
		WorldRenderEvents.AFTER_ENTITIES.register(DampenerClient::leads);
		WorldRenderEvents.AFTER_TRANSLUCENT.register(DampenerClient::edge);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(ClientFields::clear));
	}

	private static int lastOff = -100;

	/** Dampened or cuffed now or a moment ago: no "Erased" banner flashes up while the server's word is on its way. */
	public static boolean offJustNow(Player p) {
		return PowersOff.off(p) || p.tickCount >= lastOff && p.tickCount - lastOff < 20;
	}

	private static void tick(Minecraft mc) {
		LocalPlayer p = mc.player;
		if (p == null || mc.level == null) {
			hum = null;
			lastOff = -100;
			return;
		}
		if (PowersOff.off(p)) {
			lastOff = p.tickCount;
		}
		if (Cuffs.worn(p) != null && mc.screen == null) {
			boolean tapped = false;
			while (mc.options.keyJump.consumeClick()) {
				tapped = true;
			}
			if (tapped && ClientPlayNetworking.canSend(Cuffs.TapPayload.TYPE)) {
				ClientPlayNetworking.send(new Cuffs.TapPayload());
			}
		}
		if (loudness(p) > 0f && (hum == null || hum.isStopped())) {
			hum = new Hum(p);
			mc.getSoundManager().play(hum);
		}
	}

	private static boolean covers(BlockPos pos, long[] f, Vec3 at) {
		return Math.abs(at.x - pos.getX() - 0.5) <= f[0] && Math.abs(at.y - pos.getY() - 0.5) <= f[0] && Math.abs(at.z - pos.getZ() - 0.5) <= f[0];
	}

	/** The hum: soft anywhere inside, loud next to the machine. */
	private static float loudness(LocalPlayer p) {
		float best = 0f;
		Vec3 at = p.position().add(0, p.getBbHeight() * 0.5, 0);
		for (Map.Entry<BlockPos, long[]> e : ClientFields.live(p.level()).entrySet()) {
			double d = Math.sqrt(e.getKey().distToCenterSqr(at));
			best = Math.max(best, (float) Math.max(covers(e.getKey(), e.getValue(), at) ? 0.22 : 0, 1.0 - d / 14));
		}
		return best;
	}

	private static final class Hum extends AbstractTickableSoundInstance {
		private final LocalPlayer player;

		Hum(LocalPlayer player) {
			super(Dampeners.HUM, SoundSource.BLOCKS, SoundInstance.createUnseededRandom());
			this.player = player;
			looping = true;
			delay = 0;
			volume = 0.02f;
			relative = true;
			attenuation = Attenuation.NONE;
		}

		@Override
		public boolean canStartSilent() {
			return true;
		}

		@Override
		public void tick() {
			float want = player.isRemoved() || Minecraft.getInstance().player != player ? 0f : loudness(player);
			volume += (want - volume) * 0.08f;
			if (want <= 0f && volume < 0.01f) {
				stop();
			}
		}
	}

	// ---------------------------------------------------------------- HUD

	private static void hud(GuiGraphics g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer p = mc.player;
		if (p == null || mc.options.hideGui) {
			return;
		}
		boolean cuffed = Cuffs.worn(p) != null, dampened = PowersOff.dampened(p);
		if (!cuffed && !dampened || SquadKnockdown.isKnocked(p)) {
			shown = 0f;
			return;
		}
		Font font = mc.font;
		int cx = g.guiWidth() / 2;
		// over the line the game writes its own messages on, clear of the hotbar, the hearts and the powers' corner
		int y = g.guiHeight() - 88;
		Component sign;
		int colour;
		if (cuffed) {
			long left = Math.max(0, Cuffs.worn(p).until() - p.level().getGameTime()) / 20;
			sign = Component.translatable("projecthero.cuffs.hud", String.format("%d:%02d", left / 60, left % 60));
			colour = RED;
		} else {
			sign = Component.translatable("projecthero.dampener.hud");
			colour = VIOLET;
		}
		int w = font.width(sign) + 18, x = cx - w / 2;
		g.fill(x, y - 3, x + w, y + 10, 0x90100818);
		g.fill(x, y - 3, x + w, y - 2, colour & 0xA0FFFFFF);
		g.fill(x, y + 9, x + w, y + 10, colour & 0xA0FFFFFF);
		lock(g, x + 4, y - 1, colour);
		g.drawString(font, sign, x + 14, y, colour, true);
		if (cuffed) {
			float want = p.getAttachedOrElse(Cuffs.STRUGGLE, 0) / 100f;
			shown += (want - shown) * 0.25f;
			var lines = font.split(Component.translatable("projecthero.cuffs.struggle", mc.options.keyJump.getTranslatedKeyMessage()), SIGN_W);
			// under the crosshair, but never into the sign (small windows, large GUI scales)
			int top = Math.min(g.guiHeight() / 2 + 26, y - 14 - lines.size() * (font.lineHeight + 1));
			for (FormattedCharSequence line : lines) {
				g.drawString(font, line, cx - font.width(line) / 2, top, 0xFFFFFFFF, true);
				top += font.lineHeight + 1;
			}
			g.flush();
			VanillaHud.bar(g, cx - 60, top + 1, 120, Mth.clamp(shown, 0f, 1f), 0xFFFFFF55);
		}
	}

	/** A small padlock. */
	private static void lock(GuiGraphics g, int x, int y, int c) {
		g.fill(x + 1, y, x + 6, y + 1, c);
		g.fill(x + 1, y, x + 2, y + 4, c);
		g.fill(x + 5, y, x + 6, y + 4, c);
		g.fill(x, y + 4, x + 7, y + 9, c);
		g.fill(x + 3, y + 5, x + 4, y + 8, 0xFF100818);
	}

	// ---------------------------------------------------------------- the edge

	private static void edge(WorldRenderContext ctx) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || mc.player == null || ctx.consumers() == null) {
			return;
		}
		Map<BlockPos, long[]> live = ClientFields.live(mc.level);
		if (live.isEmpty()) {
			return;
		}
		Vec3 cam = ctx.camera().getPosition();
		float time = (mc.level.getGameTime() % 24000) + ctx.tickCounter().getGameTimeDeltaPartialTick(false);
		VertexConsumer out = null;
		PoseStack pose = ctx.matrixStack();
		pose.pushPose();
		pose.translate(-cam.x, -cam.y, -cam.z);
		PoseStack.Pose at = pose.last();
		for (Map.Entry<BlockPos, long[]> e : live.entrySet()) {
			double r = e.getValue()[0];
			double[] mid = { e.getKey().getX() + 0.5, e.getKey().getY() + 0.5, e.getKey().getZ() + 0.5 }, eye = { cam.x, cam.y, cam.z };
			for (int axis = 0; axis < 3; axis++) {
				int a = (axis + 1) % 3, b = (axis + 2) % 3;
				for (int side = -1; side <= 1; side += 2) {
					double plane = mid[axis] + side * r, off = Math.abs(eye[axis] - plane);
					if (off > SEEN) {
						continue;
					}
					double reach = Math.sqrt(SEEN * SEEN - off * off);
					double a0 = Math.max(mid[a] - r, Math.floor((eye[a] - reach) / PATCH) * PATCH), a1 = Math.min(mid[a] + r, eye[a] + reach);
					double b0 = Math.max(mid[b] - r, Math.floor((eye[b] - reach) / PATCH) * PATCH), b1 = Math.min(mid[b] + r, eye[b] + reach);
					for (double u = a0; u < a1; u = Math.floor(u / PATCH + 1) * PATCH) {
						for (double v = b0; v < b1; v = Math.floor(v / PATCH + 1) * PATCH) {
							double u2 = Math.min(mid[a] + r, Math.floor(u / PATCH + 1) * PATCH), v2 = Math.min(mid[b] + r, Math.floor(v / PATCH + 1) * PATCH);
							double[] c = new double[3];
							c[axis] = plane + side * 0.05;
							c[a] = (u + u2) / 2;
							c[b] = (v + v2) / 2;
							Vec3 centre = new Vec3(c[0], c[1], c[2]);
							boolean hidden = false;
							for (Map.Entry<BlockPos, long[]> o : live.entrySet()) { // an edge inside another field isn't one
								hidden |= o != e && covers(o.getKey(), o.getValue(), centre);
							}
							if (hidden) {
								continue;
							}
							if (out == null) {
								out = ctx.consumers().getBuffer(RenderType.debugQuads());
							}
							patch(at, out, axis, a, b, plane, u, u2, v, v2, eye, time);
						}
					}
				}
			}
		}
		pose.popPose();
	}

	private static void patch(PoseStack.Pose at, VertexConsumer out, int axis, int a, int b, double plane, double u, double u2, double v, double v2, double[] eye, float time) {
		double[][] corners = { { u, v }, { u2, v }, { u2, v2 }, { u, v2 } };
		float[][] pos = new float[4][3];
		int[] alpha = new int[4];
		int sum = 0;
		for (int i = 0; i < 4; i++) {
			double[] p = new double[3];
			p[axis] = plane;
			p[a] = corners[i][0];
			p[b] = corners[i][1];
			double d = Math.sqrt((p[0] - eye[0]) * (p[0] - eye[0]) + (p[1] - eye[1]) * (p[1] - eye[1]) + (p[2] - eye[2]) * (p[2] - eye[2]));
			float near = (float) Mth.clamp(1 - d / SEEN, 0, 1);
			// slow waves of light running over it
			float wave = 0.45f + 0.35f * Mth.sin((float) (p[a] * 0.9 + p[b] * 0.6) + time * 0.07f) + 0.2f * Mth.sin((float) (p[b] * 1.7 - p[a] * 0.4) - time * 0.11f);
			alpha[i] = (int) (105 * near * Math.max(0.16f, wave));
			sum += alpha[i];
			for (int k = 0; k < 3; k++) {
				pos[i][k] = (float) p[k];
			}
		}
		if (sum < 4) {
			return;
		}
		for (int i = 0; i < 4; i++) {
			out.addVertex(at, pos[i][0], pos[i][1], pos[i][2]).setColor(140, 60, 255, alpha[i]);
		}
	}

	// ---------------------------------------------------------------- the lead

	private static void leads(WorldRenderContext ctx) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || ctx.consumers() == null) {
			return;
		}
		float partial = ctx.tickCounter().getGameTimeDeltaPartialTick(false);
		Vec3 cam = ctx.camera().getPosition();
		for (Entity e : mc.level.entitiesForRendering()) {
			if (!(e instanceof LivingEntity led) || !led.hasAttached(Cuffs.LED_BY)) {
				continue;
			}
			LivingEntity by = Cuffs.leader(led);
			if (by == null) {
				continue;
			}
			Vec3 from = by.getRopeHoldPosition(partial);
			Vec3 to = led.getPosition(partial).add(Vec3.directionFromRotation(0, Mth.rotLerp(partial, led.yBodyRotO, led.yBodyRot)).scale(0.45)).add(0, led.getBbHeight() * 0.55, 0);
			int light = LightTexture.pack(mc.level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, led.blockPosition()),
					mc.level.getBrightness(net.minecraft.world.level.LightLayer.SKY, led.blockPosition()));
			rope(ctx.matrixStack(), ctx.consumers().getBuffer(RenderType.leash()), from.subtract(cam), to.subtract(cam), light);
		}
	}

	private static void rope(PoseStack pose, VertexConsumer out, Vec3 from, Vec3 to, int light) {
		Vec3 d = to.subtract(from);
		double flat = Math.max(0.01, d.horizontalDistance());
		float sx = (float) (d.z / flat * 0.02), sz = (float) (-d.x / flat * 0.02), sag = (float) Mth.clamp(0.5 - d.length() * 0.08, 0.05, 0.5);
		for (int pass = 0; pass < 2; pass++) {
			for (int i = 0; i <= 20; i++) {
				float t = (pass == 0 ? i : 20 - i) / 20f, c = (i + pass) % 2 == 0 ? 0.42f : 0.62f;
				float x = (float) (from.x + d.x * t), y = (float) (from.y + d.y * t) - sag * 4 * t * (1 - t), z = (float) (from.z + d.z * t);
				float up = pass == 0 ? 0.02f : 0f;
				out.addVertex(pose.last(), x - sx, y + 0.02f - up, z - sz).setColor(c, c, c * 1.1f, 1f).setLight(light);
				out.addVertex(pose.last(), x + sx, y + up, z + sz).setColor(c, c, c * 1.1f, 1f).setLight(light);
			}
		}
	}
}
