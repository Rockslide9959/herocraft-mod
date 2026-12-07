package com.projecthero.mod.client.stand;

import java.util.List;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.client.mutation.MutationRender;
import com.projecthero.mod.stand.Tusk;

import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2 (user: "Add an animated cutscene with the longer movere crus sound effect when player first unlocks tusk, make it similar to how
 * it is in the anime"): Tusk's awakening, after Steel Ball Run episodes 7 and 8, cut to the user's clip. The wound on his left arm opens
 * and a small pink creature comes out whispering; it carves "movere crus" into the skin, looks him in the face, flies to his feet; his
 * legs twitch, the toenails spin and shoot off; "chumimi", and it is at his shoulder, the stars on his arm.
 * <p>
 * The server keeps the time ({@link Tusk#awakenAge}); the body is {@code TuskCrawlPose}. Here: the camera, the creature, the arm, the
 * toenails and the bars.
 */
public final class TuskAwakening {
	private static final String WORDS = "movērecrūs";
	private static final int FIRST_LINE = 6;

	/** The middle of the left forearm's upper side where it was last drawn (world). */
	private static Vec3 arm;
	private static long armAt;
	/** The view he had when the scene began: his eyes are held there. */
	private static float yaw;
	private static boolean held;

	private TuskAwakening() {
	}

	static void reset() {
		arm = null;
		held = false;
	}

	/** The local player's scene has the camera. */
	public static boolean active() {
		LocalPlayer p = Minecraft.getInstance().player;
		return p != null && Minecraft.getInstance().getCameraEntity() == p && Tusk.awakenAge(p, 0f) >= 0f;
	}

	private static float ease(float x) {
		x = Mth.clamp(x, 0f, 1f);
		return x * x * (3f - 2f * x);
	}

	/** {@code f} ahead along his body, {@code r} to his right, {@code u} up, from his feet position. */
	private static Vec3 at(Player p, float partial, double f, double r, double u) {
		float a = Mth.rotLerp(partial, p.yBodyRotO, p.yBodyRot) * Mth.DEG_TO_RAD;
		double s = Mth.sin(a), c = Mth.cos(a);
		return p.getPosition(partial).add(-s * f - c * r, u, c * f - s * r);
	}

	private static Vec3 wound(Player p, float partial) {
		return arm != null && p.level().getGameTime() - armAt < 3 && arm.distanceToSqr(p.getPosition(partial)) < 9 ? arm : at(p, partial, 0.85, -0.36, 0.22);
	}

	// ================================================================ the body (TuskCrawlPose)

	/** {yaw, pitch} of the head, degrees from the body: at his arm, at the creature, back at his feet, ahead. */
	static float[] gaze(float t) {
		float[][] keys = { { 0, -30, 30 }, { Tusk.AWAKEN_FACE, 0, -2 }, { Tusk.AWAKEN_FEET + 6, -68, 12 }, { Tusk.AWAKEN_SHOW - 6, 8, -6 } };
		float y = keys[0][1], x = keys[0][2];
		for (int i = 1; i < keys.length; i++) {
			float k = ease((t - keys[i][0]) / 10f);
			y = Mth.lerp(k, y, keys[i][1]);
			x = Mth.lerp(k, x, keys[i][2]);
		}
		return new float[] { y, x };
	}

	/** How far leg {@code i} lifts off the ground (radians): the first twitches in years, then the kick of the nails. */
	static float leg(float t, int i) {
		float a = t - Tusk.AWAKEN_FEET - 8 - i * 7;
		if (a < 0f) {
			return 0f;
		}
		float kick = t - Tusk.AWAKEN_FIRE;
		if (kick >= 0f) {
			return Mth.lerp(Math.min(1f, kick / 2f), 0.16f, 0.5f) * (1f - ease((kick - 14f) / 26f));
		}
		return Math.max(0f, Mth.sin(a * 0.9f)) * 0.04f * Math.min(1f, a / 8f) + ease((t - Tusk.AWAKEN_FIRE + 14f) / 14f) * 0.16f;
	}

	/** On the left arm (px): the open wound, then the words cut into it letter by letter. */
	static void arm(PoseStack pose, MultiBufferSource buffers, Player p, ModelPart left, boolean slim, float partial) {
		float t = Tusk.awakenAge(p, partial);
		if (t < 0f || p.isInvisible()) {
			return;
		}
		pose.pushPose();
		Matrix4f fore = TuskCrawlPose.forearm(left, false);
		pose.last().pose().mul(fore);
		pose.last().normal().mul(new Matrix3f(fore));
		Vector3f mid = pose.last().pose().transformPosition(new Vector3f(0f, 3f, -2.3f));
		Vec3 cam = Minecraft.getInstance().getEntityRenderDispatcher().camera.getPosition(), w = cam.add(mid.x, mid.y, mid.z);
		if (p == Minecraft.getInstance().player && w.distanceToSqr(p.getPosition(partial)) < 9) { // (not the inventory's little figure)
			arm = w;
			armAt = p.level().getGameTime();
		}
		float open = ease((t - 12f) / 20f) * (1f - ease((t - Tusk.AWAKEN_CARVE + 16f) / 14f));
		if (open > 0.01f) {
			slit(pose, buffers, 2.5f * open, 0.95f * open, 0xFF7A1030, -2.36f);
			slit(pose, buffers, 2.2f * open, 0.62f * open, 0xFF1A0410, -2.40f);
			slit(pose, buffers, 1.5f * open, 0.22f * open * (0.8f + 0.2f * Mth.sin(t * 0.7f)), 0xFF8FEBFF, -2.44f);
		}
		float cut = (t - Tusk.AWAKEN_CARVE - 4f) / 4f, fade = 1f - ease((t - Tusk.AWAKEN + 24f) / 18f);
		Font font = Minecraft.getInstance().font;
		float scale = slim ? 0.105f : 0.125f;
		for (int i = 0; i < WORDS.length() && i < cut && fade > 0.05f; i++) {
			int line = i < FIRST_LINE ? 0 : 1, from = line == 0 ? 0 : FIRST_LINE;
			String all = line == 0 ? WORDS.substring(0, FIRST_LINE) : WORDS.substring(FIRST_LINE), c = WORDS.substring(i, i + 1);
			float x = font.width(WORDS.substring(from, i)) - font.width(all) / 2f, fresh = 1f - Mth.clamp((cut - i) / 3f, 0f, 1f);
			// read from his left side: along the arm from the hand to the elbow, its top towards his chest
			Matrix4f m = new Matrix4f(pose.last().pose()).translate(0f, 3.7f, -2.3f).mul(new Matrix4f(0, -1, 0, 0, 1, 0, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1)).scale(scale, scale, scale);
			int red = (int) Mth.lerp(fresh, 0x9A, 0xFF), green = (int) Mth.lerp(fresh, 0x0C, 0xF0), blue = (int) Mth.lerp(fresh, 0x2C, 0xFF);
			font.drawInBatch(c, x, line == 0 ? -9f : 0.5f, (int) (fade * 255) << 24 | red << 16 | green << 8 | blue, false, m, buffers,
					Font.DisplayMode.POLYGON_OFFSET, 0, LightTexture.FULL_BRIGHT);
		}
		pose.popPose();
	}

	/** A pointed oval on the forearm's upper side, half length {@code l} along the arm. */
	private static void slit(PoseStack pose, MultiBufferSource buffers, float l, float w, int argb, float z) {
		VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(MutationRender.WHITE));
		for (int i = 0; i < 8; i++) {
			float a = i / 8f * 2f - 1f, b = (i + 1) / 8f * 2f - 1f, wa = w * (1f - a * a), wb = w * (1f - b * b);
			float[][] q = { { -wa, a }, { wa, a }, { wb, b }, { -wb, b } };
			for (float[] v : q) {
				vc.addVertex(pose.last(), v[0], 3f + v[1] * l, z).setColor(argb).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY)
						.setLight(LightTexture.FULL_BRIGHT).setNormal(pose.last(), 0f, 0f, -1f);
			}
		}
	}

	// ================================================================ the creature (SmallStandRender)

	record Creature(Vec3 pos, float yaw, float size, float fire) {
	}

	private record Key(int at, Vec3 pos, float yaw) {
	}

	/** Where Act 1 is in the scene (null: still inside him). {@code rest}: where it idles once the scene is over. */
	static Creature creature(Player p, float t, float partial, Vec3 rest, float restYaw) {
		if (t < Tusk.AWAKEN_OUT) {
			return null;
		}
		float body = Mth.rotLerp(partial, p.yBodyRotO, p.yBodyRot), bob = Mth.sin(t * 0.12f) * 0.02f;
		Vec3 w = wound(p, partial), o = p.getPosition(partial);
		Vec3 fwd = at(p, partial, 1, 0, 0).subtract(o), right = at(p, partial, 0, 1, 0).subtract(o);
		float cut = Mth.clamp((t - Tusk.AWAKEN_CARVE - 4f) / 40f, 0f, 1f);
		// in front of his hand, bent over the arm, its own hand going to and fro
		Vec3 carve = w.add(fwd.scale(0.40 - cut * 0.04)).add(right.scale(0.06 + Mth.sin(t * 1.9f) * 0.012)).add(0, 0.13, 0);
		Key[] keys = { new Key(Tusk.AWAKEN_OUT, w.add(fwd.scale(0.22)).add(right.scale(-0.30)).add(0, 0.34 + bob, 0), body + 100f), new Key(Tusk.AWAKEN_CARVE - 12, carve, body + 180f),
				new Key(Tusk.AWAKEN_FACE - 4, at(p, partial, 1.42, 0, 0.72 + bob), body + 180f),
				new Key(Tusk.AWAKEN_FEET, at(p, partial, -1.0, 0.25, 0.58 + bob), body + 60f), new Key(Tusk.AWAKEN_SHOW - 16, rest, restYaw) };
		Vec3 pos = w;
		float turn = body + 180f;
		for (int i = 0; i < keys.length; i++) {
			float k = ease((t - keys[i].at) / (i == 0 ? 26f : 16f));
			double arc = i >= 3 ? Math.sin(k * Math.PI) * 0.35 : 0; // over his back, not through it
			pos = pos.lerp(keys[i].pos, k).add(0, arc, 0);
			turn = Mth.rotLerp(k, turn, keys[i].yaw);
		}
		float size = Math.max(0.04f, ease((t - Tusk.AWAKEN_OUT) / 24f)), shot = t - Tusk.AWAKEN_FIRE;
		return new Creature(pos, turn, size, shot >= 0f && shot < 14f ? 1f - ease(shot / 14f) : 0f);
	}

	// ================================================================ the spin (TuskFx)

	static void fx(VertexConsumer vc, Matrix4f m, Player p, float t, float partial, Vec3 eye) {
		Vec3 w = wound(p, partial), up = new Vec3(0, 1, 0), o = p.getPosition(partial);
		float glow = ease((t - 14f) / 20f) * (1f - ease((t - Tusk.AWAKEN_CARVE + 10f) / 14f));
		if (glow > 0.01f) {
			TuskFx.glint(vc, m, w.add(0, 0.03, 0), eye, 0.16f * glow * (0.85f + 0.15f * Mth.sin(t * 0.9f)), t * 0.02f, TuskFx.CYAN, glow * 0.8f);
			for (int i = 0; i < 3; i++) {
				float x = (t * 0.03f + i / 3f) % 1f;
				TuskFx.ring(vc, m, w.add(0, 0.02 + x * 0.12, 0), up, 0.05f + x * 0.22f, 0.02f * (1f - x), TuskFx.CYAN, glow * (1f - x) * 0.7f);
			}
		}
		Vec3 back = at(p, partial, -1, 0, 0).subtract(o), side = at(p, partial, 0, 1, 0).subtract(o);
		Vec3 dir = back.add(0, 0.75, 0).normalize();
		float spin = ease((t - Tusk.AWAKEN_FEET - 8f) / 24f), shot = t - Tusk.AWAKEN_FIRE;
		for (int leg = 0; leg < 2; leg++) {
			double lift = Math.sin(leg(t, leg)) * 0.7;
			Vec3 foot = at(p, partial, -0.96, leg == 0 ? 0.13 : -0.13, 0.12 + lift);
			for (int i = 0; i < 5; i++) {
				Vec3 toe = foot.add(side.scale((i - 2) * 0.048));
				float a = shot - i * 1.5f - leg * 0.7f;
				if (a < 0f && spin > 0.01f) {
					TuskFx.spinningNail(vc, m, toe, back, eye, 0.034f * spin, t * 2f + i, 1, spin);
				} else if (a >= 0f && a < 34f) {
					if (a < 8f) {
						TuskFx.muzzle(vc, m, toe, dir, eye, a / 8f, 1, false, i + leg * 5, 0.6f);
					}
					Vec3 d = dir.add(side.scale((i - 2) * 0.05 + (leg == 0 ? 0.04 : -0.04))).normalize();
					TuskFx.trail(vc, m, List.of(toe.add(d.scale(a * 1.5)), toe.add(d.scale(Math.max(0, a * 1.5 - 8)))), eye, t + i, 1, false);
				}
			}
			if (spin > 0.01f && shot < 10f) {
				float s = spin * (1f - ease(shot / 10f));
				TuskFx.swirl(vc, m, foot, back, eye, 3, 0.26f * s, -t * 0.8f, TuskFx.CYAN, s * 0.8f);
			}
		}
		float show = t - Tusk.AWAKEN_SHOW;
		if (show >= 0f && show < 26f) {
			float x = show / 26f;
			Vec3 c = o.add(0, 0.06, 0);
			TuskFx.ring(vc, m, c, up, 0.3f + ease(x) * 2.2f, 0.12f * (1f - x), TuskFx.CYAN, 1f - x);
			TuskFx.swirl(vc, m, c, up, eye, 4, 0.5f + x * 1.3f, -show * 0.3f, TuskFx.PALE, 1f - x);
		}
	}

	// ================================================================ the camera

	/** {x, y, z, yaw, pitch} for this frame, or null to leave the view alone. */
	public static double[] camera(Player p, float partial) {
		float t = active() ? Tusk.awakenAge(p, partial) : -1f;
		if (t < 0f) {
			held = false;
			return null;
		}
		if (!held) {
			held = true;
			yaw = p.getYRot();
		}
		p.setYRot(yaw);
		p.yRotO = yaw;
		p.setXRot(0f);
		p.xRotO = 0f;
		Vec3 w = wound(p, partial), cam, look;
		if (t < Tusk.AWAKEN_OUT) { // he finds the wound on his arm
			float k = ease(t / Tusk.AWAKEN_OUT);
			cam = at(p, partial, 2.7, -2.0, 1.15).lerp(at(p, partial, 1.9, -1.35, 0.75), k);
			look = at(p, partial, 0.45, -0.1, 0.4).lerp(w.add(0, 0.12, 0), k);
		} else if (t < Tusk.AWAKEN_CARVE) { // it comes out
			float k = ease((t - Tusk.AWAKEN_OUT) / 49f);
			cam = at(p, partial, 1.75, -1.25, 0.5).lerp(at(p, partial, 1.6, -1.2, 0.72), k);
			look = w.add(0, 0.08 + k * 0.2, 0);
		} else if (t < Tusk.AWAKEN_FACE) { // the words
			float k = (t - Tusk.AWAKEN_CARVE) / 50f;
			Vec3 left = at(p, partial, 0, -1, 0).subtract(p.getPosition(partial));
			Vec3 fwd = at(p, partial, 1, 0, 0).subtract(p.getPosition(partial));
			cam = w.add(left.scale(0.62 - k * 0.08)).add(fwd.scale(0.34)).add(0, 0.42 - k * 0.04, 0);
			look = w.add(fwd.scale(0.13)).add(0, 0.06, 0);
		} else if (t < Tusk.AWAKEN_FEET) { // face to face
			float k = ease((t - Tusk.AWAKEN_FACE) / 36f);
			cam = at(p, partial, 1.1, -1.75 + k * 0.25, 0.72);
			look = at(p, partial, 1.02, 0, 0.66);
		} else if (t < Tusk.AWAKEN_FIRE) { // his legs
			float k = ease((t - Tusk.AWAKEN_FEET) / 42f);
			cam = at(p, partial, -2.1, -1.15, 0.6).lerp(at(p, partial, -1.65, -0.8, 0.42), k);
			look = at(p, partial, -0.75, 0, 0.36);
		} else if (t < Tusk.AWAKEN_SHOW) { // the nails go
			float a = t - Tusk.AWAKEN_FIRE, k = ease((a - 6f) / 30f), shake = Math.max(0f, 1f - a / 14f) * 0.05f;
			cam = at(p, partial, 0.5, -2.2, 0.55).add(Mth.sin(t * 5.1f) * shake, Mth.sin(t * 6.7f) * shake, Mth.cos(t * 5.9f) * shake);
			look = at(p, partial, -1.1, 0, 0.45).lerp(at(p, partial, -1.9, 0, 1.0), k);
		} else { // Tusk
			float k = ease((t - Tusk.AWAKEN_SHOW) / 50f);
			cam = at(p, partial, 2.5, 0.9, 0.75).lerp(at(p, partial, 2.0, 0.8, 0.7), k);
			look = at(p, partial, 0.2, 0.22, 0.68);
		}
		// never inside a wall
		Vec3 from = p.getPosition(partial).add(0, 0.5, 0);
		HitResult hit = p.level().clip(new ClipContext(from, cam, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, p));
		if (hit.getType() != HitResult.Type.MISS) {
			cam = hit.getLocation().lerp(from, 0.12);
		}
		Vec3 d = look.subtract(cam);
		return new double[] { cam.x, cam.y, cam.z, Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG - 90, -Mth.atan2(d.y, Math.hypot(d.x, d.z)) * Mth.RAD_TO_DEG };
	}

	// ================================================================ the bars

	/** When each whisper starts and ends in the clip. */
	private static final int[][] WHISPERS = { { 3, 48 }, { 57, 103 }, { 106, 149 }, { 156, 194 } };

	static void hud(GuiGraphics g, DeltaTracker delta) {
		if (!active()) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		float t = Tusk.awakenAge(mc.player, delta.getGameTimeDeltaPartialTick(false));
		int w = g.guiWidth(), h = g.guiHeight(), bar = (int) Math.max(30, h * 0.12f);
		float flash = Mth.clamp(1f - Math.abs(t - Tusk.AWAKEN_FIRE) / 4f, 0f, 1f) * 0.55f;
		if (flash > 0.02f) {
			g.fill(0, bar, w, h - bar, (int) (flash * 255) << 24 | 0xC8F4FF);
		}
		float black = Math.max(1f - ease((t - 10f) / 16f), ease((t - Tusk.AWAKEN + 10f) / 9f));
		if (black > 0.01f) {
			g.fill(0, 0, w, h, (int) (black * 255) << 24);
		}
		g.fill(0, 0, w, bar, 0xFF000000);
		g.fill(0, h - bar, w, h, 0xFF000000);
		for (int[] s : WHISPERS) {
			float a = Mth.clamp((t - s[0]) / 5f, 0f, 1f) * Mth.clamp((s[1] - t) / 6f, 0f, 1f);
			if (a > 0.03f) {
				Component c = Component.translatable("subtitle.projecthero.tusk.movere_crus").withStyle(ChatFormatting.ITALIC);
				g.drawString(mc.font, c, (w - mc.font.width(c)) / 2, h - bar / 2 - 4, (int) (a * 255) << 24 | 0xFF9CCB, true);
			}
		}
		Component skip = Component.translatable("subtitle.projecthero.tusk.skip");
		g.drawString(mc.font, skip, w - mc.font.width(skip) - 8, bar / 2 - 4, 0xFF707070, false);
	}
}
