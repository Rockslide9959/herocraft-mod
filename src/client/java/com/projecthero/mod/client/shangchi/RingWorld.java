package com.projecthero.mod.client.shangchi;

import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.shangchi.ShangChi;
import com.projecthero.mod.shangchi.rings.Ring;
import com.projecthero.mod.shangchi.rings.RingPaths;
import com.projecthero.mod.shangchi.rings.RingShape;
import com.projecthero.mod.shangchi.rings.RingsState;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** v0.18.11 Shang-Chi: the rings that are off his arms, their ember trails, and the strands of fire that hold a chain of them together. */
final class RingWorld {
	private static final java.util.Random RND = new java.util.Random();

	private RingWorld() {
	}

	/** The world is about to be drawn: this frame's clock, his first-person arms and every ring's phase. */
	static void start(WorldRenderContext c) {
		float partial = c.tickCounter().getGameTimeDeltaPartialTick(true);
		ShangClock.frame(partial);
		RingLayer.inWorld = true;
		RingLayer.camera = c.camera().getPosition();
		ClientLevel level = c.world();
		if (level == null) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		for (AbstractClientPlayer p : level.players()) {
			if (ShangChi.hasPower(p)) {
				RingFlight.Track t = RingFlight.track(p);
				if (p == mc.player && mc.options.getCameraType().isFirstPerson()) {
					ShangFp.place(t, p, c.camera(), c.projectionMatrix());
				}
				RingFlight.update(p, t, partial);
			}
		}
	}

	static void render(WorldRenderContext c) {
		RingLayer.inWorld = false;
		ClientLevel level = c.world();
		PoseStack pose = c.matrixStack();
		MultiBufferSource buffers = c.consumers();
		if (level == null || pose == null || buffers == null) {
			return;
		}
		Camera cam = c.camera();
		Vec3 eye = cam.getPosition();
		float partial = c.tickCounter().getGameTimeDeltaPartialTick(true), time = (float) ShangClock.now();
		for (AbstractClientPlayer p : level.players()) {
			if (!ShangChi.hasPower(p)) {
				continue;
			}
			RingFlight.Track t = RingFlight.track(p);
			RingFlight.update(p, t, partial); // again: the arms are where this frame drew them now
			for (int i = 0; i < RingsState.COUNT; i++) {
				RingFlight.View v = t.views[i];
				if (v.onArm || v.at.r < 0.01f) {
					continue;
				}
				Vec3 at = v.at.pos;
				double far = at.distanceToSqr(eye);
				if (far > 128 * 128) {
					continue;
				}
				int light = LevelRenderer.getLightColor(level, BlockPos.containing(at));
				pose.pushPose();
				pose.translate(at.x - eye.x, at.y - eye.y, at.z - eye.z);
				pose.mulPose(v.at.rot);
				RingMesh.draw(pose.last(), buffers, light, v.at.r, v.at.r, Math.min(0.075f, v.at.r * 0.13f), v.at.half, 0f, v.heat, i, time, 0f, far > 28 * 28);
				pose.popPose();
			}
			RingShape dragon = t.shape(RingShape.DRAGON);
			if (dragon != null) {
				DragonMesh.draw(pose, buffers, dragon, t.shapeAge(dragon), eye, partial);
			}
			VertexConsumer vc = buffers.getBuffer(com.projecthero.mod.client.eyebeam.EyeBeamRenderType.GLOW);
			Matrix4f m = pose.last().pose();
			for (int i = 0; i < RingsState.COUNT; i++) {
				RingFlight.View v = t.views[i];
				if (!v.onArm) {
					RingShape in = v.state.mode() == Ring.SHAPE ? t.shape(v.state.shape()) : null;
					trail(vc, m, v, eye, in != null && in.kind() != RingShape.WHIP && in.kind() != RingShape.GIANT && !RingShape.chain(in.kind()));
					double sp = v.v0.length();
					if (!Minecraft.getInstance().isPaused() && sp > 0.12 && RND.nextFloat() < Math.min(0.28, sp * 0.3)) {
						RingSparks.shed(v.at, v.v0);
					}
				}
			}
			strands(vc, m, p, t, eye, partial);
			shock(vc, m, p, t, eye, partial);
		}
		RingSparks.render(pose.last().pose(), buffers.getBuffer(com.projecthero.mod.client.eyebeam.EyeBeamRenderType.GLOW), cam);
	}

	/** The Dragon Palm: thin rings of pressed air race out of his hand, wider and fainter as they go, with streaks between them. */
	private static void shock(VertexConsumer vc, Matrix4f m, Player p, RingFlight.Track t, Vec3 eye, float partial) {
		com.projecthero.mod.shangchi.data.ShangState s = ShangChi.peek(p);
		float age = s != null && s.anim == com.projecthero.mod.shangchi.ShangAnim.PALM ? ShangPose.clipAge(p) - 4 : -1;
		if (age < 0 || age > 13) {
			t.shockDir = null;
			return;
		}
		if (t.shockDir == null) {
			t.shockDir = p.getViewVector(partial);
			t.shockFrom = p.getEyePosition(partial).add(0, -0.4, 0).add(t.shockDir.scale(0.8));
		}
		Vec3 dir = t.shockDir, side = RingPaths.side(dir), up = side.cross(dir);
		for (int j = 0; j < 5; j++) {
			float a = age - j * 1.1f;
			if (a <= 0 || a > 8) {
				continue;
			}
			double d = 12 * (1 - Math.pow(1 - a / 8, 1.8)), r = 0.35 + d * 0.21;
			float k = 1 - a / 8;
			int col = Math.round(150 * k * k) << 24 | (j % 2 == 0 ? 0xFFF1D8 : 0xD8F0FF);
			Vec3 mid = t.shockFrom.add(dir.scale(d)), last = null;
			for (int q = 0; q <= 32; q++) {
				double w = q * Math.PI / 16, rr = r * (1 + 0.03 * Math.sin(w * 5 + j * 2 + age));
				Vec3 at = mid.add(side.scale(Math.cos(w) * rr)).add(up.scale(Math.sin(w) * rr));
				if (last != null) {
					ribbon(vc, m, last, at, eye, 0.035f * k + 0.006f, 0.035f * k + 0.006f, col, col);
				}
				last = at;
			}
		}
		for (int q = 0; q < 14; q++) {
			double w = q * 2.399, a = age - (q % 4) * 0.7;
			if (a > 0 && a < 7) {
				double d = 12 * (1 - Math.pow(1 - a / 7, 1.8)), r = 0.25 + d * 0.2 * (0.5 + 0.5 * (q % 3) / 2.0);
				Vec3 out = side.scale(Math.cos(w)).add(up.scale(Math.sin(w)));
				float k = (float) (1 - a / 7);
				ribbon(vc, m, t.shockFrom.add(dir.scale(d)).add(out.scale(r)), t.shockFrom.add(dir.scale(Math.max(0, d - 2.2 * k))).add(out.scale(r * 0.8)), eye, 0.018f, 0f,
						Math.round(170 * k) << 24 | 0xFFFFFF, 0x00FFFFFF);
			}
		}
	}

	/** Two thin tails of embers from opposite sides of the hoop: they wind round each other as it spins. */
	private static void trail(VertexConsumer vc, Matrix4f m, RingFlight.View v, Vec3 eye, boolean calm) {
		boolean held = v.state.mode() == Ring.SHAPE && calm;
		double now = ShangClock.now(), life = held ? 1.9 : 4.2;
		float wide = held ? 0.014f : 0.030f, strong = held ? 0.5f : 0.85f;
		if (v.trailHead < 0 || v.v0.lengthSqr() < 0.01) {
			return;
		}
		int n = v.trail.length;
		Vec3[] line = new Vec3[n + 1];
		Vector3f rim = v.at.rot.transform(new Vector3f(v.at.r, 0, 0));
		for (int side = 0; side < (held ? 1 : 2); side++) {
			line[0] = side == 0 ? v.at.pos.add(rim.x, rim.y, rim.z) : v.at.pos.subtract(rim.x, rim.y, rim.z);
			int len = 1;
			for (int j = 0; j < n; j++) {
				int k = (v.trailHead - j + n) % n;
				if (now - v.trailAt[k] > life || v.trail[k][side] == null) {
					break;
				}
				if (line[len - 1].distanceToSqr(v.trail[k][side]) > 1.0e-4) {
					line[len++] = v.trail[k][side];
				}
			}
			// a smooth curve through them, however few frames there are
			Vec3 a = line[0];
			float ka = 1;
			for (int j = 0; j + 1 < len; j++) {
				Vec3 p0 = line[Math.max(0, j - 1)], p1 = line[j], p2 = line[j + 1], p3 = line[Math.min(len - 1, j + 2)];
				int cuts = Mth.clamp((int) (p1.distanceTo(p2) * 4), 1, 6);
				for (int q = 1; q <= cuts; q++) {
					double f = q / (double) cuts, f2 = f * f, f3 = f2 * f;
					Vec3 b = p1.scale(2).add(p2.subtract(p0).scale(f)).add(p0.scale(2).subtract(p1.scale(5)).add(p2.scale(4)).subtract(p3).scale(f2))
							.add(p1.scale(3).subtract(p0).subtract(p2.scale(3)).add(p3).scale(f3)).scale(0.5);
					float kb = 1 - (float) ((j + f) / (len - 1));
					ribbon(vc, m, a, b, eye, wide * ka, wide * kb, RingSparks.colour(ka * 0.75f, ka * strong), RingSparks.colour(kb * 0.75f, kb * strong));
					a = b;
					ka = kb;
				}
			}
		}
	}

	/** What holds the rings of a chain, the whip and the stilts together: two fine strands of fire winding through them. */
	private static void strands(VertexConsumer vc, Matrix4f m, Player p, RingFlight.Track t, Vec3 eye, float partial) {
		if (t.seen == null) {
			return;
		}
		double time = ShangClock.now();
		for (RingShape sh : t.seen.shapes()) {
			double age = t.shapeAge(sh);
			if (RingShape.chain(sh.kind())) {
				Vec3 hand = t.hand(p, true, partial), hook = RingShapes.hook(sh, age, hand, partial);
				double len = hook.distanceTo(hand);
				twist(vc, m, eye, f -> RingShapes.chain(hand, hook, sh, age, f), (int) Mth.clamp(len * 2.2, 10, 60), len, 0.045, time);
			} else if (sh.kind() == RingShape.WHIP && age > 1.5) {
				Vec3 look = Vec3.directionFromRotation(0, p.getViewYRot(partial)), side = RingPaths.side(look), feet = p.getPosition(partial);
				twist(vc, m, eye, f -> RingShapes.whip(p, t, look, side, feet, age, f, partial), 30, 7, 0.05, time);
			} else if (sh.kind() == RingShape.STILTS) {
				for (int f = 0; f < 2; f++) {
					Vec3 a = t.stilt(p, f == 0, partial), b = t.shoe(p, f == 0, partial);
					double len = a.distanceTo(b), in = Mth.clamp(age / 8, 0, 1);
					if (len > 0.5) {
						twist(vc, m, eye, k -> b.lerp(a, k * in), (int) Mth.clamp(len * 3, 8, 40), len, 0.09, time);
					}
				}
			} else if (sh.kind() == RingShape.LADDER || sh.kind() == RingShape.BRIDGE || sh.kind() == RingShape.LAUNCHER) {
				hung(vc, m, t, sh, eye, time);
			}
		}
	}

	/** Ladder, bridge, launcher: neighbours joined at both rims. */
	private static void hung(VertexConsumer vc, Matrix4f m, RingFlight.Track t, RingShape sh, Vec3 eye, double time) {
		RingFlight.View last = null;
		Vec3 side = sh.kind() == RingShape.LADDER ? RingPaths.side(Vec3.ZERO.equals(sh.b()) ? new Vec3(0, 0, 1) : new Vec3(0, 0, 1)) : RingPaths.side(sh.b());
		for (int k = 0; k < RingsState.COUNT; k++) {
			int i = k % 2 == 0 ? k / 2 : 5 + k / 2;
			RingFlight.View v = t.views[i];
			if (v.state.mode() != Ring.PLACED || v.onArm) {
				last = null;
				continue;
			}
			if (sh.kind() == RingShape.LADDER) {
				side = RingPaths.side(v.state.a());
			}
			if (last != null && last.at.pos.distanceTo(v.at.pos) < 2.2) {
				for (int s = -1; s <= 1; s += 2) {
					Vec3 a = last.at.pos.add(side.scale(s * last.at.r * 0.9)), b = v.at.pos.add(side.scale(s * v.at.r * 0.9));
					float w = (float) (0.75 + 0.25 * Math.sin(time * 0.3 + k + s));
					ribbon(vc, m, a, b, eye, 0.016f, 0.016f, RingSparks.colour(0.75f, 0.6f * w), RingSparks.colour(0.75f, 0.6f * w));
				}
			}
			last = v;
		}
	}

	private static void twist(VertexConsumer vc, Matrix4f m, Vec3 eye, java.util.function.DoubleFunction<Vec3> line, int seg, double len, double wide, double time) {
		for (int s = 0; s < 2; s++) {
			Vec3 last = null;
			for (int i = 0; i <= seg; i++) {
				double f = i / (double) seg;
				Vec3 at = line.apply(f), d = line.apply(Math.min(1, f + 0.02)).subtract(line.apply(Math.max(0, f - 0.02)));
				Vec3 a = RingPaths.side(d), b = a.cross(d.lengthSqr() < 1.0e-9 ? new Vec3(0, 1, 0) : d.normalize());
				double w = f * len * 2.6 - time * 0.55 + s * Math.PI, r = wide * Math.min(1, Math.min(f, 1 - f) * 8 + 0.15);
				at = at.add(a.scale(Math.cos(w) * r)).add(b.scale(Math.sin(w) * r));
				if (last != null) {
					float k = 0.65f + 0.25f * (float) Math.sin(f * 21 - time * 0.9 + s);
					int col = RingSparks.colour(k, 0.85f);
					ribbon(vc, m, last, at, eye, 0.017f, 0.017f, col, col);
				}
				last = at;
			}
		}
	}

	/** A strip from {@code a} to {@code b} that always shows its flat side; both faces. */
	static void ribbon(VertexConsumer vc, Matrix4f m, Vec3 a, Vec3 b, Vec3 eye, float wa, float wb, int ca, int cb) {
		Vec3 d = b.subtract(a), n = d.cross(a.subtract(eye));
		if (n.lengthSqr() < 1.0e-10) {
			return;
		}
		n = n.normalize();
		// right in front of the eyes it thins out and fades, instead of filling the screen
		float na = (float) Mth.clamp((a.distanceTo(eye) - 0.5) / 2.5, 0, 1), nb = (float) Mth.clamp((b.distanceTo(eye) - 0.5) / 2.5, 0, 1);
		wa *= 0.25f + 0.75f * na;
		wb *= 0.25f + 0.75f * nb;
		ca = Math.round((ca >>> 24) * na) << 24 | ca & 0xFFFFFF;
		cb = Math.round((cb >>> 24) * nb) << 24 | cb & 0xFFFFFF;
		float ax = (float) (a.x - eye.x), ay = (float) (a.y - eye.y), az = (float) (a.z - eye.z), bx = (float) (b.x - eye.x), by = (float) (b.y - eye.y), bz = (float) (b.z - eye.z);
		float nx = (float) n.x, ny = (float) n.y, nz = (float) n.z;
		for (int side = -1; side <= 1; side += 2) {
			float s = side;
			vc.addVertex(m, ax + nx * wa * s, ay + ny * wa * s, az + nz * wa * s).setColor(ca);
			vc.addVertex(m, bx + nx * wb * s, by + ny * wb * s, bz + nz * wb * s).setColor(cb);
			vc.addVertex(m, bx - nx * wb * s, by - ny * wb * s, bz - nz * wb * s).setColor(cb);
			vc.addVertex(m, ax - nx * wa * s, ay - ny * wa * s, az - nz * wa * s).setColor(ca);
		}
	}
}
