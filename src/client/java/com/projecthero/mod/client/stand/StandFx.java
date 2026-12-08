package com.projecthero.mod.client.stand;

import java.util.ArrayList;
import java.util.List;

import org.joml.Matrix4f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.client.omnitrix.OmnitrixFxRenderType;
import com.projecthero.mod.stand.network.StandFxPayload;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.2 (user: "i dont want so much purple particle effects for star platinums abilities, can you make it vfx instead"): the
 * Stand's hit effects drawn as geometry, not dust -- a short white-violet flash with light spokes, thin shockwave rings that
 * widen and fade, a glowing Star Finger line, a rising streak for the Uppercut and The World's ground ring. Flat translucent
 * colour quads ({@link OmnitrixFxRenderType#FLAT}: walls hide them, nothing is lit). Received only by Stand users.
 */
public final class StandFx {
	private static final int CORE = 0xF4ECFF;
	private static final int VIOLET = 0xB07CFF;
	private static final int DEEP = 0x7A4CE0;

	private record Fx(int kind, Vec3 at, Vec3 dir, float size, long start, int life, float spin) {
	}

	private static final List<Fx> ACTIVE = new ArrayList<>();

	private StandFx() {
	}

	public static void receive(StandFxPayload p) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) {
			return;
		}
		int life = switch (p.kind()) {
			case StandFxPayload.IMPACT -> 7;
			case StandFxPayload.BURST -> 12;
			case StandFxPayload.BEAM -> 9;
			case StandFxPayload.AURA -> p.dy() > 0 ? 13 : 9;
			case StandFxPayload.RISE -> 10;
			case StandFxPayload.BEARING -> 4;
			case StandFxPayload.ROAD_ROLLER -> Math.max(4, (int) p.size()) + 6;
			case StandFxPayload.CLOCK -> 22;
			case StandFxPayload.WORMHOLE -> 16;
			case StandFxPayload.NAIL_HIT, StandFxPayload.NAIL_SLASH, StandFxPayload.SPIRAL, StandFxPayload.GROUND_SLASH, StandFxPayload.RIPPER, StandFxPayload.WHIRL,
					StandFxPayload.TEAR, StandFxPayload.FIST_HOLE, StandFxPayload.GOLDEN_HIT -> TuskFx.life(p.kind());
			default -> 26;
		};
		boolean grab = p.kind() == StandFxPayload.TEAR && p.size() > 1.2f;
		if (p.kind() == StandFxPayload.FIST_HOLE || grab) {
			Act4Render.hole(new Vec3(p.x(), p.y(), p.z()), new Vec3(p.dx(), p.dy(), p.dz()), grab || p.size() < 0.5f, grab, mc.level.getGameTime());
		}
		if (ACTIVE.size() > 96) {
			ACTIVE.remove(0);
		}
		ACTIVE.add(new Fx(p.kind(), new Vec3(p.x(), p.y(), p.z()), new Vec3(p.dx(), p.dy(), p.dz()), p.size(), mc.level.getGameTime(), life,
				mc.level.getRandom().nextFloat() * Mth.TWO_PI));
	}

	/** An effect this client starts itself (a fingertip landing, drawn where the finger actually arrives). */
	static void local(int kind, Vec3 at, Vec3 dir, float size) {
		receive(new StandFxPayload(kind, at.x, at.y, at.z, dir.x, dir.y, dir.z, size));
	}

	public static void reset() {
		ACTIVE.clear();
	}

	public static void render(WorldRenderContext ctx) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || ACTIVE.isEmpty() || ctx.consumers() == null || ctx.matrixStack() == null) {
			return;
		}
		float now = mc.level.getGameTime() + ctx.tickCounter().getGameTimeDeltaPartialTick(false);
		ACTIVE.removeIf(f -> now - f.start > f.life || now < f.start - 40);
		if (ACTIVE.isEmpty()) {
			return;
		}
		Vec3 cam = ctx.camera().getPosition();
		Vec3 camUp = new Vec3(ctx.camera().getUpVector());
		Vec3 camLeft = new Vec3(ctx.camera().getLeftVector());
		PoseStack pose = ctx.matrixStack();
		pose.pushPose();
		pose.translate(-cam.x, -cam.y, -cam.z);
		Matrix4f m = pose.last().pose();
		VertexConsumer vc = ctx.consumers().getBuffer(OmnitrixFxRenderType.FLAT);
		for (Fx f : ACTIVE) {
			float t = Mth.clamp((now - f.start) / f.life, 0f, 1f);
			float fade = 1f - t;
			float s = f.size;
			switch (f.kind) {
				case StandFxPayload.IMPACT -> {
					if (f.at.distanceToSqr(cam) < 1.0) {
						break;
					}
					flash(vc, m, f.at, camLeft, camUp, s * (0.45f + 0.5f * t), fade * fade, f.spin, 4);
					ring(vc, m, f.at, facing(f.dir, cam, f.at), s * (0.3f + 1.1f * ease(t)), s * 0.07f * fade + 0.01f, VIOLET, fade * 0.9f);
				}
				case StandFxPayload.BURST -> {
					flash(vc, m, f.at, camLeft, camUp, s * (0.7f + 0.8f * t), fade * fade, f.spin, 6);
					Vec3 n = facing(f.dir, cam, f.at);
					ring(vc, m, f.at, n, s * (0.4f + 2.2f * ease(t)), s * 0.12f * fade + 0.01f, VIOLET, fade);
					ring(vc, m, f.at, n, s * (0.2f + 1.3f * ease(t)), s * 0.07f * fade + 0.01f, CORE, fade * 0.8f);
				}
				case StandFxPayload.BEAM -> beam(vc, m, f.at, f.dir, cam, 0.16f * fade + 0.02f, fade);
				case StandFxPayload.AURA -> {
					boolean own = mc.player != null && mc.options.getCameraType().isFirstPerson() && mc.player.distanceToSqr(f.at) < 4;
					pop(vc, m, f, t, cam, camLeft, camUp, own);
				}
				case StandFxPayload.RISE -> {
					Vec3 up = new Vec3(0, 1, 0);
					beam(vc, m, f.at.add(0, -0.6, 0), f.at.add(0, 0.6 + 2.4 * ease(t), 0), cam, 0.22f * fade + 0.02f, fade);
					ring(vc, m, f.at.add(0, -0.6, 0), up, s * (0.3f + 1.4f * ease(t)), 0.08f * fade + 0.01f, VIOLET, fade);
					flash(vc, m, f.at, camLeft, camUp, s * 0.6f, fade * fade, f.spin, 4);
				}
				case StandFxPayload.BEARING -> {
					// the steel ball itself, its streak behind it, and a spark where it strikes
					Vec3 ball = f.at.lerp(f.dir, ease(t));
					Vec3 tail = f.at.lerp(f.dir, ease(Math.max(0f, t - 0.3f)));
					beam(vc, m, tail, ball, cam, 0.05f, 0.75f);
					soft(vc, m, ball, camLeft, camUp, 0.11f, 1f);
					if (t > 0.8f) {
						flash(vc, m, f.dir, camLeft, camUp, 0.3f, (1f - t) * 5f, f.spin, 4);
					}
				}
				case StandFxPayload.WORLD -> {
					Vec3 up = new Vec3(0, 1, 0);
					Vec3 g = f.at.add(0, 0.08, 0);
					ring(vc, m, g, up, 1f + 14f * ease(t), 0.35f * fade + 0.05f, VIOLET, fade);
					ring(vc, m, g, up, 0.5f + 9f * ease(t), 0.2f * fade + 0.03f, CORE, fade * 0.7f);
					if (f.at.add(0, 1.2, 0).distanceToSqr(cam) > 2.0 * 2.0) {
						soft(vc, m, f.at.add(0, 1.2, 0), camLeft, camUp, 2.2f * (0.6f + t), fade * 0.5f);
					}
				}
				case StandFxPayload.ROAD_ROLLER -> roller(vc, m, f, now);
				case StandFxPayload.CLOCK -> {
					Vec3 up = new Vec3(0, 1, 0);
					Vec3 g = f.at.add(0, 0.1, 0);
					float r = s * (1f + 10f * ease(t));
					ring(vc, m, g, up, r, 0.25f * fade + 0.04f, PALE, fade);
					ring(vc, m, g, up, r * 0.6f, 0.12f * fade + 0.02f, CORE, fade * 0.7f);
					for (int i = 0; i < 12; i++) {
						double a = i * Math.PI / 6 + t * 1.2;
						Vec3 d = new Vec3(Math.cos(a), 0, Math.sin(a));
						beam(vc, m, g.add(d.scale(r * 0.82)), g.add(d.scale(r * (i % 3 == 0 ? 1.0 : 0.92))), cam, 0.06f, fade);
					}
				}
				case StandFxPayload.WORMHOLE -> {
					Vec3 n = facing(f.dir, cam, f.at);
					float a = Mth.sin(t * Mth.PI);
					disc(vc, m, f.at, n, s * 0.9f * a, 0x0A0612, a * 0.95f);
					ring(vc, m, f.at, n, s * 0.9f * a, 0.12f, GOLD, a);
					ring(vc, m, f.at, n, s * 0.55f * a, 0.05f, PINK, a * 0.8f);
				}
				case StandFxPayload.NAIL_HIT, StandFxPayload.NAIL_SLASH, StandFxPayload.SPIRAL, StandFxPayload.GROUND_SLASH, StandFxPayload.RIPPER, StandFxPayload.WHIRL,
						StandFxPayload.TEAR, StandFxPayload.FIST_HOLE, StandFxPayload.GOLDEN_HIT -> TuskFx.draw(vc, m, f.kind, f.at, f.dir, f.size, t, f.spin, cam);
				default -> {
				}
			}
		}
		pose.popPose();
	}

	/**
	 * Energy popping out of a body: chunky shards that start on its surface, shoot straight outward with a streak behind them, slow,
	 * drop a little and shrink away. Your own in first person flies further out, never starts on your eyes and leaves the middle of the view clear.
	 */
	private static void pop(VertexConsumer vc, Matrix4f m, Fx f, float t, Vec3 cam, Vec3 left, Vec3 up, boolean own) {
		int main = (int) f.dir.x, second = (int) f.dir.z;
		boolean out = f.dir.y > 0;
		double how = Math.abs(f.dir.y);
		boolean lying = how >= 10;
		Vec3 along = lying ? Vec3.directionFromRotation(0f, (float) (how - 10)) : new Vec3(0, 1, 0);
		Vec3 u = lying ? new Vec3(-along.z, 0, along.x) : new Vec3(1, 0, 0);
		Vec3 v = lying ? new Vec3(0, 1, 0) : new Vec3(0, 0, 1);
		Vec3 mid = f.at.add(0, lying ? 0.3 : 0.95, 0);
		float age = t * f.life;
		if (!own && age < 4f && mid.distanceToSqr(cam) > 1.6 * 1.6) {
			glow(vc, m, mid, left, up, f.size * (0.7f + 0.15f * age), second, main, (1f - age / 4f) * (out ? 0.6f : 0.35f));
		}
		int count = out ? 36 : 16;
		for (int i = 0; i < count; i++) {
			// three steps unrelated to each other and to the golden angle below, or the shards bunch up on one side
			float r1 = Mth.frac(i * 0.4142f + f.spin), r2 = Mth.frac(i * 0.7321f + f.spin * 3f), r3 = Mth.frac(i * 0.2361f + f.spin * 7f);
			float ang = lying ? Mth.PI * (0.05f + 0.9f * r2) : i * 2.39996f + f.spin; // off a lying body: up and to the sides, not into the ground
			double h = -0.75 + 1.5 * r1; // up the body from its middle
			Vec3 radial = u.scale(Mth.cos(ang)).add(v.scale(Mth.sin(ang)));
			Vec3 from = mid.add(along.scale(h)).add(radial.scale(0.26));
			Vec3 way = radial.add(along.scale(h * 0.55)).add(0, 0.15, 0).normalize();
			float reach = f.size * (0.8f + 0.9f * r3) * (own ? 1.8f : 1f);
			float gone = t * (1.0f + 0.35f * r2); // some burn out sooner
			if (gone >= 1f) {
				continue;
			}
			Vec3 head = flown(from, way, reach, t), tail = flown(from, way, reach, Math.max(0f, t - 0.16f));
			float a = 1f - gone * gone * gone;
			if (own) {
				Vec3 seen = head.subtract(cam);
				double ahead = seen.normalize().dot(left.cross(up).normalize());
				a *= 0.85f * Mth.clamp(((float) seen.length() - 0.8f) / 0.4f, 0f, 1f) * Mth.clamp((0.985f - (float) Math.abs(ahead)) / 0.05f, 0f, 1f);
			}
			if (a <= 0.02f) {
				continue;
			}
			float w = (own ? 0.04f : 0.045f + 0.04f * r3) * (0.6f + 0.4f * f.size) * (1f - gone * 0.75f);
			int colour = i % 3 == 0 ? second : main;
			Vec3 line = head.subtract(tail);
			if (line.lengthSqr() > 1.0e-5) {
				Vec3 side = line.cross(head.subtract(cam)).normalize().scale(w * 0.8);
				quad(vc, m, head.add(side), colour, a * 0.8f, head.subtract(side), colour, a * 0.8f, tail, main, 0f, tail, main, 0f);
			}
			Vec3 l = left.scale(w), k = up.scale(w);
			quad(vc, m, head.add(l).add(k), colour, a, head.subtract(l).add(k), colour, a, head.subtract(l).subtract(k), colour, a, head.add(l).subtract(k), colour, a);
		}
	}

	private static Vec3 flown(Vec3 from, Vec3 way, float reach, float t) {
		float left = 1f - t;
		return from.add(way.scale(reach * (1f - left * left * left))).add(0, -0.35 * t * t, 0);
	}

	private static void glow(VertexConsumer vc, Matrix4f m, Vec3 c, Vec3 left, Vec3 up, float r, int in, int edge, float a) {
		int seg = 16;
		for (int i = 0; i < seg; i++) {
			float a0 = i * Mth.TWO_PI / seg, a1 = (i + 1) * Mth.TWO_PI / seg;
			Vec3 p0 = c.add(left.scale(Mth.cos(a0) * r)).add(up.scale(Mth.sin(a0) * r));
			Vec3 p1 = c.add(left.scale(Mth.cos(a1) * r)).add(up.scale(Mth.sin(a1) * r));
			quad(vc, m, c, in, a, c, in, a, p1, edge, 0f, p0, edge, 0f);
		}
	}

	private static final int PALE = 0x9FE8F2;
	private static final int GOLD = 0xF2C230;
	private static final int PINK = 0xFF7FC8;
	private static final int YELLOW = 0xF0C419;

	/** A filled disc of radius {@code r} round {@code n} (Tusk's wormhole). */
	private static void disc(VertexConsumer vc, Matrix4f m, Vec3 c, Vec3 n, float r, int colour, float a) {
		Vec3 u = Math.abs(n.y) < 0.9 ? n.cross(new Vec3(0, 1, 0)).normalize() : n.cross(new Vec3(1, 0, 0)).normalize();
		Vec3 v = n.cross(u).normalize();
		int seg = 24;
		for (int i = 0; i < seg; i++) {
			float a0 = i * Mth.TWO_PI / seg, a1 = (i + 1) * Mth.TWO_PI / seg;
			Vec3 p0 = c.add(u.scale(Mth.cos(a0) * r)).add(v.scale(Mth.sin(a0) * r));
			Vec3 p1 = c.add(u.scale(Mth.cos(a1) * r)).add(v.scale(Mth.sin(a1) * r));
			quad(vc, m, c, colour, a, c, colour, a, p1, colour, a, p0, colour, a);
			quad(vc, m, c, colour, a, p0, colour, a, p1, colour, a, c, colour, a);
		}
	}

	/** Road Roller Da!: a yellow box (the roller) dropping from 14 blocks up onto the point over the effect's fall time. */
	private static void roller(VertexConsumer vc, Matrix4f m, Fx f, float now) {
		float fall = Math.max(4f, f.size);
		float t = Mth.clamp((now - f.start) / fall, 0f, 1f);
		double y = 14.0 * (1.0 - t * t);
		float a = now - f.start > fall + 3 ? 0.5f : 1f;
		Vec3 c = f.at.add(0, y, 0);
		box(vc, m, c.add(-1.6, 0, -1.0), c.add(1.6, 1.9, 1.0), YELLOW, a);
		box(vc, m, c.add(-1.7, 0.0, 1.0), c.add(1.7, 1.0, 1.4), 0x3A3A3A, a);
	}

	private static void box(VertexConsumer vc, Matrix4f m, Vec3 lo, Vec3 hi, int col, float a) {
		double x0 = lo.x, y0 = lo.y, z0 = lo.z, x1 = hi.x, y1 = hi.y, z1 = hi.z;
		Vec3[] p = { new Vec3(x0, y0, z0), new Vec3(x1, y0, z0), new Vec3(x1, y0, z1), new Vec3(x0, y0, z1), new Vec3(x0, y1, z0),
				new Vec3(x1, y1, z0), new Vec3(x1, y1, z1), new Vec3(x0, y1, z1) };
		int dark = ((col >> 17 & 0x7F) << 16) | ((col >> 9 & 0x7F) << 8) | (col >> 1 & 0x7F);
		int[][] faces = { { 0, 1, 2, 3 }, { 7, 6, 5, 4 }, { 0, 4, 5, 1 }, { 2, 6, 7, 3 }, { 1, 5, 6, 2 }, { 3, 7, 4, 0 } };
		for (int i = 0; i < faces.length; i++) {
			int c = i == 1 ? col : dark;
			int[] q = faces[i];
			quad(vc, m, p[q[0]], c, a, p[q[1]], c, a, p[q[2]], c, a, p[q[3]], c, a);
			quad(vc, m, p[q[3]], c, a, p[q[2]], c, a, p[q[1]], c, a, p[q[0]], c, a);
		}
	}

	private static float ease(float t) {
		return 1f - (1f - t) * (1f - t);
	}

	/** A ring's facing: along {@code dir}, or toward the camera when there is none. */
	private static Vec3 facing(Vec3 dir, Vec3 cam, Vec3 at) {
		Vec3 n = dir.lengthSqr() > 1.0e-4 ? dir : cam.subtract(at);
		return n.lengthSqr() > 1.0e-4 ? n.normalize() : new Vec3(0, 1, 0);
	}

	/** A camera-facing flash: a soft glow disc and {@code spokes} tapering light spokes. */
	private static void flash(VertexConsumer vc, Matrix4f m, Vec3 c, Vec3 left, Vec3 up, float r, float a, float spin, int spokes) {
		soft(vc, m, c, left, up, r, a * 0.85f);
		soft(vc, m, c, left, up, r * 0.4f, a);
		for (int i = 0; i < spokes; i++) {
			float ang = spin + i * Mth.TWO_PI / spokes;
			float len = r * (i % 2 == 0 ? 1.9f : 1.25f);
			Vec3 d = left.scale(Mth.cos(ang)).add(up.scale(Mth.sin(ang)));
			Vec3 side = left.scale(-Mth.sin(ang)).add(up.scale(Mth.cos(ang))).scale(r * 0.09f);
			Vec3 tip = c.add(d.scale(len));
			quad(vc, m, c.add(side), CORE, a, c.subtract(side), CORE, a, tip, VIOLET, 0f, tip, VIOLET, 0f);
		}
	}

	/** A camera-facing radial glow: bright middle to nothing at {@code r}. */
	private static void soft(VertexConsumer vc, Matrix4f m, Vec3 c, Vec3 left, Vec3 up, float r, float a) {
		glow(vc, m, c, left, up, r, CORE, DEEP, a);
	}

	/** A thin ring of radius {@code r} round {@code n}: bright at its middle, nothing at both edges. */
	private static void ring(VertexConsumer vc, Matrix4f m, Vec3 c, Vec3 n, float r, float w, int colour, float a) {
		if (a <= 0.01f) {
			return;
		}
		Vec3 u = Math.abs(n.y) < 0.9 ? n.cross(new Vec3(0, 1, 0)).normalize() : n.cross(new Vec3(1, 0, 0)).normalize();
		Vec3 v = n.cross(u).normalize();
		int seg = 40;
		for (int i = 0; i < seg; i++) {
			float a0 = i * Mth.TWO_PI / seg, a1 = (i + 1) * Mth.TWO_PI / seg;
			Vec3 d0 = u.scale(Mth.cos(a0)).add(v.scale(Mth.sin(a0)));
			Vec3 d1 = u.scale(Mth.cos(a1)).add(v.scale(Mth.sin(a1)));
			Vec3 m0 = c.add(d0.scale(r)), m1 = c.add(d1.scale(r));
			Vec3 o0 = c.add(d0.scale(r + w)), o1 = c.add(d1.scale(r + w));
			Vec3 i0 = c.add(d0.scale(Math.max(0f, r - w))), i1 = c.add(d1.scale(Math.max(0f, r - w)));
			quad(vc, m, m0, colour, a, m1, colour, a, o1, colour, 0f, o0, colour, 0f);
			quad(vc, m, m0, colour, a, m1, colour, a, i1, colour, 0f, i0, colour, 0f);
		}
	}

	/** A camera-facing glowing line from {@code a} to {@code b}: white core, violet edges fading out. */
	private static void beam(VertexConsumer vc, Matrix4f m, Vec3 a, Vec3 b, Vec3 cam, float w, float alpha) {
		Vec3 along = b.subtract(a);
		if (along.lengthSqr() < 1.0e-4) {
			return;
		}
		Vec3 side = along.cross(a.add(b).scale(0.5).subtract(cam)).normalize();
		Vec3 s1 = side.scale(w), s2 = side.scale(w * 0.35);
		quad(vc, m, a, VIOLET, alpha, b, VIOLET, alpha, b.add(s1), DEEP, 0f, a.add(s1), DEEP, 0f);
		quad(vc, m, a, VIOLET, alpha, b, VIOLET, alpha, b.subtract(s1), DEEP, 0f, a.subtract(s1), DEEP, 0f);
		quad(vc, m, a.add(s2), CORE, alpha, b.add(s2), CORE, alpha, b.subtract(s2), CORE, alpha, a.subtract(s2), CORE, alpha);
	}

	private static void quad(VertexConsumer vc, Matrix4f m, Vec3 p0, int c0, float a0, Vec3 p1, int c1, float a1, Vec3 p2, int c2, float a2,
			Vec3 p3, int c3, float a3) {
		vert(vc, m, p0, c0, a0);
		vert(vc, m, p1, c1, a1);
		vert(vc, m, p2, c2, a2);
		vert(vc, m, p3, c3, a3);
	}

	private static void vert(VertexConsumer vc, Matrix4f m, Vec3 p, int c, float a) {
		vc.addVertex(m, (float) p.x, (float) p.y, (float) p.z).setColor((c >> 16) & 0xFF, (c >> 8) & 0xFF, c & 0xFF,
				Mth.clamp((int) (a * 255f), 0, 255));
	}
}
