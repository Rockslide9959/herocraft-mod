package com.projecthero.mod.client.doctorfate;

import java.util.Map;

import org.joml.Matrix4f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.doctorfate.DoctorFate;
import com.projecthero.mod.doctorfate.data.FateState;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.3 Doctor Fate's world effects, for every viewer: the <b>Ankh Shield</b> (a giant golden ankh in front of him while G is
 * held; v0.18.5 the Avatar of Order moved to {@link FateAvatarRender}), and for the caster only, Sight of Nabu's health readouts over every creature it
 * shows. Everything else (bolts, gates, chains, storms, wards) is server particles, so every player sees the same thing.
 */
public final class FateWorldRender {

	private FateWorldRender() {
	}

	static void render(WorldRenderContext ctx) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || ctx.consumers() == null || ctx.matrixStack() == null) {
			return;
		}
		float partial = ctx.tickCounter().getGameTimeDeltaPartialTick(false);
		PoseStack pose = ctx.matrixStack();
		Vec3 cam = ctx.camera().getPosition();
		MultiBufferSource buffers = ctx.consumers();
		FateSpellFxClient.render(ctx); // v0.17.3 effects pass: every spell's golden geometry
		for (Player p : mc.level.players()) {
			FateState s = DoctorFate.peek(p);
			if (s == null || !s.hasPower || p.isInvisible()) {
				continue;
			}
			if (s.shieldUp) {
				shield(pose, buffers, cam, p, s.helmetOn, partial);
			}
		}
		labels(mc, pose, buffers, cam, ctx.camera().rotation(), partial);
	}

	// ---------------------------------------------------------------- the Ankh Shield

	private static void shield(PoseStack pose, MultiBufferSource buffers, Vec3 cam, Player p, boolean full, float partial) {
		Vec3 look = p.getViewVector(partial);
		Vec3 flat = new Vec3(look.x, 0, look.z);
		if (flat.lengthSqr() < 1.0e-4) {
			flat = new Vec3(0, 0, 1);
		}
		flat = flat.normalize();
		Vec3 right = new Vec3(-flat.z, 0, flat.x);
		Vec3 up = new Vec3(0, 1, 0);
		Vec3 c = p.getEyePosition(partial).add(look.scale(1.3)).add(0, -0.25, 0);
		float time = p.tickCount + partial;
		float pulse = 0.8f + 0.2f * Mth.sin(time * 0.4f);
		float a = (full ? 0.95f : 0.6f) * pulse;
		// v0.17.3 effects pass: a glowing ankh inside a turning ring of hieroglyphs, over a faint disc of light
		double s = full ? 1.9 : 1.25;
		Vec3 heart = c.add(up.scale(s * 0.05));
		FateGlyphs.begin(buffers.getBuffer(RenderType.lightning()), pose.last().pose(), cam);
		FateGlyphs.disc(heart, right, up, s * 0.72, s * 0.72, 28, 0xFFC93A, 0.12f * a);
		FateGlyphs.ankh(c, right, up, s, s * 0.045, 0xFFC93A, a);
		FateGlyphs.ring(heart, right, up, s * 0.72, s * 0.018, 36, 0xFFC93A, a * 0.85f, true);
		if (full) {
			FateGlyphs.band(heart, right, up, s * 0.84, 10, s * 0.12, s * 0.008, time * 0.03, 0xFFC93A, a * 0.75f, 5);
			FateGlyphs.ring(heart, right, up, s * 0.95, s * 0.012, 40, 0xFFC93A, a * 0.6f, true);
		}
	}

	/** A flat glowing bar from {@code a} to {@code b}, facing {@code normal}, both sides. */
	private static void bar(VertexConsumer vc, Matrix4f m, Vec3 a, Vec3 b, Vec3 normal, float w, float alpha) {
		Vec3 d = b.subtract(a);
		Vec3 side = d.cross(normal);
		if (side.lengthSqr() < 1.0e-8) {
			return;
		}
		side = side.normalize().scale(w);
		Vec3[] q = { a.add(side), b.add(side), b.subtract(side), a.subtract(side) };
		int r = 255, g = 205, bl = 70, al = Math.round(255 * alpha);
		for (int i = 0; i < 4; i++) {
			vc.addVertex(m, (float) q[i].x, (float) q[i].y, (float) q[i].z).setColor(r, g, bl, al);
		}
		for (int i = 3; i >= 0; i--) {
			vc.addVertex(m, (float) q[i].x, (float) q[i].y, (float) q[i].z).setColor(r, g, bl, al);
		}
	}

	// ---------------------------------------------------------------- Sight of Nabu's health readouts

	private static void labels(Minecraft mc, PoseStack pose, MultiBufferSource buffers, Vec3 cam, org.joml.Quaternionf camRot, float partial) {
		Map<Integer, long[]> sight = FateFx.sightMap();
		if (sight.isEmpty()) {
			return;
		}
		Font font = mc.font;
		for (Integer id : sight.keySet()) {
			Entity e = mc.level.getEntity(id);
			if (!(e instanceof LivingEntity le) || !FateFx.sighted(e)) {
				continue;
			}
			Vec3 at = e.getPosition(partial).add(0, e.getBbHeight() + 0.6, 0);
			String text = "❤ " + Math.round(le.getHealth()) + " / " + Math.round(le.getMaxHealth());
			pose.pushPose();
			pose.translate(at.x - cam.x, at.y - cam.y, at.z - cam.z);
			pose.mulPose(camRot);
			float sc = 0.025f * (float) Math.max(1.0, at.distanceTo(cam) / 12.0);
			pose.scale(sc, -sc, sc);
			Matrix4f m = pose.last().pose();
			int col = 0xFF000000 | FateFx.colour(e);
			font.drawInBatch(text, -font.width(text) / 2f, 0, col, false, m, buffers, Font.DisplayMode.SEE_THROUGH, 0x50000000, LightTexture.FULL_BRIGHT);
			pose.popPose();
		}
	}
}
