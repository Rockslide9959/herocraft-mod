package com.projecthero.mod.client.ironman;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.client.darkseid.BeamDraw;
import com.projecthero.mod.ironman.ability.era1.EraOneMk5Cloak;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 (user) Mk V Cloak, the shimmer every viewer sees when a cloak goes up or comes down ({@link EraOneMk5Cloak}): a band of
 * refracting light sweeps down the body as the suit bends the light round itself (cloak), or up the body as it fails / drops and the
 * armour shows again (decloak), with a few faint vertical shimmer lines. Detected on the client from the synced flag changing, so it
 * needs no packet of its own. Player ids only (no entity references), cleared on disconnect.
 */
public final class IronManMk5CloakClient {
	/** How long the sweep runs (ticks). */
	public static final int SHIMMER_TICKS = 14;
	private static final int CYAN = 0x9FE8FF;
	private static final int WHITE = 0xE6F2FF;

	/** Player entity id -> last seen cloak flag. */
	private static final Map<Integer, Boolean> LAST = new HashMap<>();
	/** Player entity id -> {game time the change was seen, 1 = cloaking / 0 = decloaking}. */
	private static final Map<Integer, long[]> SWEEPS = new HashMap<>();

	private IronManMk5CloakClient() {
	}

	public static void initialize() {
		ClientTickEvents.END_CLIENT_TICK.register(IronManMk5CloakClient::tick);
		WorldRenderEvents.AFTER_ENTITIES.register(IronManMk5CloakClient::render);
		ClientPlayConnectionEvents.DISCONNECT.register((h, c) -> {
			LAST.clear();
			SWEEPS.clear();
		});
	}

	private static void tick(Minecraft mc) {
		if (mc.level == null) {
			LAST.clear();
			SWEEPS.clear();
			return;
		}
		long now = mc.level.getGameTime();
		for (Player p : mc.level.players()) {
			boolean on = EraOneMk5Cloak.cloaked(p);
			Boolean was = LAST.put(p.getId(), on);
			if (was != null && was != on) {
				SWEEPS.put(p.getId(), new long[] { now, on ? 1 : 0 });
			}
		}
		if (LAST.size() > 256) {
			LAST.keySet().removeIf(id -> mc.level.getEntity(id) == null);
		}
		SWEEPS.values().removeIf(s -> now - s[0] > SHIMMER_TICKS + 2);
	}

	private static void render(WorldRenderContext ctx) {
		Minecraft mc = Minecraft.getInstance();
		if (SWEEPS.isEmpty() || mc.level == null || ctx.consumers() == null || ctx.matrixStack() == null) {
			return;
		}
		float pt = ctx.tickCounter().getGameTimeDeltaPartialTick(false);
		float now = mc.level.getGameTime() + pt;
		Vec3 cam = ctx.camera().getPosition();
		PoseStack pose = ctx.matrixStack();
		pose.pushPose();
		pose.translate(-cam.x, -cam.y, -cam.z);
		PoseStack.Pose last = pose.last();
		VertexConsumer vc = ctx.consumers().getBuffer(RenderType.lightning());
		for (Iterator<Map.Entry<Integer, long[]>> it = SWEEPS.entrySet().iterator(); it.hasNext();) {
			Map.Entry<Integer, long[]> e = it.next();
			Entity ent = mc.level.getEntity(e.getKey());
			if (!(ent instanceof Player p) || p.isInvisible()) {
				continue;
			}
			float k = Mth.clamp((now - e.getValue()[0]) / SHIMMER_TICKS, 0f, 1f);
			if (k >= 1f) {
				continue;
			}
			boolean cloaking = e.getValue()[1] == 1;
			Vec3 base = p.getPosition(pt);
			double h = p.getBbHeight();
			// the band: down the body when cloaking, up it when the suit shows again
			double y = cloaking ? h * (1.05 - k * 1.1) : h * (-0.05 + k * 1.1);
			float alpha = (float) Math.sin(k * Math.PI) * 0.75f;
			ring(vc, last, base.add(0, y, 0), 0.42f, CYAN, alpha, cam, 0.035f, now);
			ring(vc, last, base.add(0, y + (cloaking ? 0.1 : -0.1), 0), 0.46f, WHITE, alpha * 0.5f, cam, 0.02f, now);
			// a few faint vertical shimmer lines round the body
			for (int i = 0; i < 6; i++) {
				double a = i * Math.PI / 3 + now * 0.15;
				Vec3 lo = base.add(Math.cos(a) * 0.38, Math.max(0, y - 0.35), Math.sin(a) * 0.38);
				Vec3 hi = base.add(Math.cos(a) * 0.38, Math.min(h, y + 0.35), Math.sin(a) * 0.38);
				BeamDraw.segment(vc, last, lo, hi, cam, 0.012f, 0.012f, CYAN, 0f, alpha * 0.6f);
			}
		}
		pose.popPose();
	}

	/** v0.18.11: one run of the band down a suit that is not cloaking (the Mk XII trying its cloak as it comes online). */
	public static void ripple(Player p) {
		SWEEPS.put(p.getId(), new long[] { p.level().getGameTime(), 0 }); // upwards
	}

	private static void ring(VertexConsumer vc, PoseStack.Pose pose, Vec3 c, float r, int colour, float alpha, Vec3 cam, float width, float now) {
		if (alpha <= 0.01f) {
			return;
		}
		Vec3 prev = null;
		int n = 22;
		for (int i = 0; i <= n; i++) {
			double t = i * Math.PI * 2 / n;
			double wobble = 1.0 + 0.06 * Math.sin(t * 5 + now * 0.8);
			Vec3 pt = c.add(Math.cos(t) * r * wobble, 0, Math.sin(t) * r * wobble);
			if (prev != null) {
				BeamDraw.segment(vc, pose, prev, pt, cam, width, width, colour, alpha, alpha);
			}
			prev = pt;
		}
	}

	/** Gametests / harness: is a shimmer running for this player id? */
	public static boolean shimmering(int playerId) {
		return SWEEPS.containsKey(playerId);
	}
}
