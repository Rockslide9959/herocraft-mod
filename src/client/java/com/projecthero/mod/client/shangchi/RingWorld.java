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

/** v0.18.11 Shang-Chi: the rings that are off his arms, the smears they leave, and the energy that holds a chain of them together ({@link RingFire}). */
public final class RingWorld {
	private static final java.util.Random RND = new java.util.Random();
	/** The widest ring drawn so far, outer edge to outer edge in blocks (the film harness looks at it: never above 1). */
	public static float widest;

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
			if (ShangChi.hasRings(p)) {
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
			if (!ShangChi.hasRings(p)) {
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
				widest = Math.max(widest, RingPaths.width(v.at.r));
				pose.pushPose();
				pose.translate(at.x - eye.x, at.y - eye.y, at.z - eye.z);
				pose.mulPose(v.at.rot);
				RingMesh.draw(pose.last(), buffers, light, t.ink, v.at.r, v.at.r, RingPaths.thick(v.at.r), v.at.half, 0f, v.heat, i, time, 0f, far > 28 * 28);
				pose.popPose();
			}
			RingShape dragon = t.shape(RingShape.DRAGON);
			if (dragon != null) {
				DragonMesh.draw(pose, buffers, dragon, t.shapeAge(dragon), eye, partial, t.ink);
			}
			RingFire.Brush g = new RingFire.Brush(buffers.getBuffer(com.projecthero.mod.client.eyebeam.EyeBeamRenderType.GLOW), pose.last().pose(), cam, eye, time);
			for (int i = 0; i < RingsState.COUNT; i++) {
				RingFlight.View v = t.views[i];
				if (!v.onArm && v.at.r > 0.01f && !(v.state.mode() == Ring.PILE && v.v0.lengthSqr() < 1.0e-4)) {
					RingShape in = v.state.mode() == Ring.SHAPE ? t.shape(v.state.shape()) : null;
					boolean charge = in != null && in.kind() == RingShape.LEG, chain = in != null && (in.kind() == RingShape.WHIP || in.kind() == RingShape.SPIN || RingShape.chain(in.kind()));
					if (!charge && !v.racing) {
						trail(g, t.ink, v, in != null && in.kind() != RingShape.GIANT && !chain, i);
					}
					RingFire.rim(g, t.ink, v.at, i * 7 + 3, v.heat * (chain ? 0.8f : 1));
					double sp = v.v0.length();
					if (!Minecraft.getInstance().isPaused() && sp > 0.12 && (!v.racing || RND.nextInt(3) == 0) && RND.nextFloat() < Math.min(0.42, sp * 0.4)) {
						RingSparks.shed(v.at, v.v0, t.ink);
					}
				}
			}
			strands(g, p, t, partial);
			RingLoops.draw(g, p, t, partial);
			gathering(g, p, t, partial);
			shock(g, p, t, partial);
		}
		heaps(level, pose, buffers, eye, time);
		RingFire.Brush g = new RingFire.Brush(buffers.getBuffer(com.projecthero.mod.client.eyebeam.EyeBeamRenderType.GLOW), pose.last().pose(), cam, eye, time);
		if (!MasterStage.active()) {
			fetchHint(g, partial);
		}
		g = MasterStage.active() ? g : MasterCourt.render(pose, buffers, g, c.tickCounter().getGameTimeDeltaPartialTick(true));
		RingFire.flashes(g);
		RingSparks.render(g);
	}

	/** The heaps of those who are far off or in another world: they lie there all the same. */
	private static void heaps(ClientLevel level, PoseStack pose, MultiBufferSource buffers, Vec3 eye, float time) {
		RingShapes.Place at = new RingShapes.Place();
		for (var h : com.projecthero.mod.shangchi.rings.RingHeaps.in(level)) {
			if (h.at().distanceToSqr(eye) > 96 * 96 || level.getPlayerByUUID(h.owner()) != null) {
				continue;
			}
			int light = LevelRenderer.getLightColor(level, BlockPos.containing(h.at().add(0, 0.2, 0)));
			for (int k = 0; k < RingsState.COUNT; k++) {
				RingFlight.heap(h.at(), k, 1000, at);
				pose.pushPose();
				pose.translate(at.pos.x - eye.x, at.pos.y - eye.y, at.pos.z - eye.z);
				pose.mulPose(at.rot);
				RingMesh.draw(pose.last(), buffers, light, RingInk.of(h.colour()), at.r, at.r, RingPaths.thick(at.r), 0.045f, 0f, 0.16f + 0.05f * Mth.sin(time * 0.07f + k), k, time, 0f, h.at().distanceToSqr(eye) > 28 * 28);
				pose.popPose();
			}
		}
	}

	/** What a right-click would bring him: a faint ring of light round it. */
	private static void fetchHint(RingFire.Brush g, float partial) {
		var i = ShangMoveClient.fetchable();
		if (i == null) {
			return;
		}
		RingInk ink = RingInk.of(Minecraft.getInstance().player);
		Vec3 c = i.getPosition(partial).add(0, 0.28, 0), last = null;
		float far = (float) Mth.clamp(c.distanceTo(g.eye()) / 14, 1, 5);
		for (int k = 0; k <= 20; k++) {
			double a = k * Math.PI / 10;
			Vec3 at = c.add(Math.cos(a) * 0.32, 0, Math.sin(a) * 0.32);
			if (last != null) {
				RingFire.line(g, last, at, 0.012f * far, 0.012f * far, ink.at(0.7f, 0.6f), ink.at(0.7f, 0.6f));
			}
			last = at;
		}
		RingFire.glow(g, c, 0.4f * (0.6f + 0.4f * far), ink.at(0.5f, 0.22f), ink.at(0.4f, 0));
	}

	/** Z held: the energy gathers at the fist that all ten rings point to. */
	private static void gathering(RingFire.Brush g, Player p, RingFlight.Track t, float partial) {
		RingShape sh = t.shape(RingShape.CHARGE);
		if (sh == null || !ShangChi.charging(p)) {
			return;
		}
		double age = t.shapeAge(sh);
		Vec3 c = RingShapes.ball(p, partial);
		float r = RingShapes.ballSize(age);
		RingFire.ball(g, t.ink, c, r, t.ballK, 41);
		RingFire.pool(g, t.ink, c, 0.8f + 1.8f * t.ballK, 0.35f + 0.65f * t.ballK);
	}

	/** The Dragon Palm: the ball bursts out of his hands, dragging fire or lightning, with thin rings of pressed air round it, and strikes at the end. */
	private static void shock(RingFire.Brush g, Player p, RingFlight.Track t, float partial) {
		VertexConsumer vc = g.vc();
		Matrix4f m = g.m();
		Vec3 eye = g.eye();
		com.projecthero.mod.shangchi.data.ShangState s = ShangChi.peek(p);
		float age = s != null && s.anim == com.projecthero.mod.shangchi.ShangAnim.PALM ? ShangPose.clipAge(p) - 4 : -100;
		if (age > -5 && age < 0 && !t.ballSpent) { // drawn back for the push
			RingFire.ball(g, t.ink, RingShapes.ball(p, partial), RingShapes.ballSize(t.ballK * com.projecthero.mod.shangchi.ShangTable.PALM_FULL + 6), t.ballK, 41);
		}
		if (age < 0 || age > 13) {
			t.shockDir = null;
			return;
		}
		if (t.shockDir == null) {
			t.shockDir = p.getViewVector(partial);
			t.shockFrom = p.getEyePosition(partial).add(0, -0.4, 0).add(t.shockDir.scale(0.8));
		}
		Vec3 dir = t.shockDir, side = RingPaths.side(dir), up = side.cross(dir);
		double reach = 12 * (0.6 + 0.4 * t.ballK);
		if (!t.ballSpent) {
			double at = Math.min(1, age / 7), d = reach * (1 - Math.pow(1 - at, 1.6));
			Vec3 c = t.shockFrom.add(dir.scale(d)), tail = t.shockFrom.add(dir.scale(Math.max(0, d - 2.6 - 1.4 * t.ballK)));
			float r = (0.24f + 0.22f * t.ballK) * (1 - 0.25f * (float) at);
			RingFire.bond(g, t.ink, f -> tail.lerp(c, f), 14, tail.distanceTo(c), 0.10f + 0.10f * t.ballK, 77, 1);
			RingFire.ball(g, t.ink, c, r, 1, 43);
			RingFire.pool(g, t.ink, c, 1.6f, 1);
			var hit = p.level().clip(new net.minecraft.world.level.ClipContext(t.shockFrom, c.add(dir.scale(0.4)), net.minecraft.world.level.ClipContext.Block.COLLIDER,
					net.minecraft.world.level.ClipContext.Fluid.NONE, p));
			boolean wall = hit.getType() != net.minecraft.world.phys.HitResult.Type.MISS;
			if (at >= 1 || wall) {
				t.ballSpent = true;
				RingFire.impact(wall ? hit.getLocation().subtract(dir.scale(0.2)) : c, t.ink, 0.5f + 0.9f * t.ballK);
			}
		}
		for (int j = 0; j < 5; j++) {
			float a = age - j * 1.1f;
			if (a <= 0 || a > 8) {
				continue;
			}
			double d = reach * (1 - Math.pow(1 - a / 8, 1.8)), r = 0.35 + d * 0.21;
			float k = 1 - a / 8;
			int col = t.ink.at(j % 2 == 0 ? 0.9f : 0.5f, 0.6f * k * k);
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
				double d = reach * (1 - Math.pow(1 - a / 7, 1.8)), r = 0.25 + d * 0.2 * (0.5 + 0.5 * (q % 3) / 2.0);
				Vec3 out = side.scale(Math.cos(w)).add(up.scale(Math.sin(w)));
				float k = (float) (1 - a / 7);
				ribbon(vc, m, t.shockFrom.add(dir.scale(d)).add(out.scale(r)), t.shockFrom.add(dir.scale(Math.max(0, d - 2.2 * k))).add(out.scale(r * 0.8)), eye, 0.018f, 0f,
						t.ink.at(0.95f, 0.67f * k), t.ink.at(0.5f, 0));
			}
		}
	}

	/** Behind a flying ring: a wide soft smear as broad as the ring, and a thin bright tail from each side of the hoop, winding round each other. */
	private static void trail(RingFire.Brush g, RingInk ink, RingFlight.View v, boolean calm, int seed) {
		boolean held = v.state.mode() == Ring.SHAPE && calm;
		double now = ShangClock.now(), life = held ? 1.9 : 4.6;
		float wide = held ? 0.012f : 0.024f, strong = held ? 0.5f : 0.9f;
		if (v.trailHead < 0 || v.v0.lengthSqr() < 0.01) {
			return;
		}
		int n = v.trail.length;
		Vec3[][] line = new Vec3[2][n + 1];
		Vector3f rim = v.at.rot.transform(new Vector3f(v.at.r, 0, 0));
		line[0][0] = v.at.pos.add(rim.x, rim.y, rim.z);
		line[1][0] = v.at.pos.subtract(rim.x, rim.y, rim.z);
		int len = 1;
		for (int j = 0; j < n; j++) {
			int k = (v.trailHead - j + n) % n;
			if (now - v.trailAt[k] > life || v.trail[k][0] == null) {
				break;
			}
			if (line[0][len - 1].distanceToSqr(v.trail[k][0]) > 1.0e-4) {
				line[0][len] = v.trail[k][0];
				line[1][len++] = v.trail[k][1];
			}
		}
		if (len < 2) {
			return;
		}
		float fast = held ? 0 : (float) Mth.clamp((v.v0.length() - 0.25) / 0.9, 0, 1);
		int beat = Mth.floor(now / 1.6);
		// a smooth curve through them, however few frames there are
		Vec3 a = line[0][0], b = line[1][0];
		float ka = 1;
		int step = 0;
		for (int j = 0; j + 1 < len; j++) {
			int cuts = Mth.clamp((int) (line[0][j].distanceTo(line[0][j + 1]) * 4), 1, 6);
			for (int q = 1; q <= cuts; q++) {
				double f = q / (double) cuts;
				Vec3 a1 = curve(line[0], len, j, f), b1 = curve(line[1], len, j, f);
				float kb = 1 - (float) ((j + f) / (len - 1));
				step++;
				if (fast > 0) {
					Vec3 ma = a.add(b).scale(0.5), mb = a1.add(b1).scale(0.5);
					float w = v.at.r * (0.95f + 0.35f * RingFire.noise(step * 0.7 - now * 0.5, seed));
					RingFire.soft(g, ma, mb, w * (0.55f + 0.45f * ka), w * (0.55f + 0.45f * kb), ink.at(0.35f + 0.2f * ka, 0.42f * ka * ka * fast), ink.at(0.35f + 0.2f * kb, 0.42f * kb * kb * fast));
				}
				Vec3 a2 = a1, b2 = b1;
				if (ink.cool && !held) { // jagged, not smooth
					double z = 0.10 * (1 - kb * 0.6);
					a2 = a1.add((RingFire.hash(step, beat + seed) - 0.5) * z, (RingFire.hash(step, beat + seed + 1) - 0.5) * z, (RingFire.hash(step, beat + seed + 2) - 0.5) * z);
					b2 = b1.add((RingFire.hash(step, beat + seed + 3) - 0.5) * z, (RingFire.hash(step, beat + seed + 4) - 0.5) * z, (RingFire.hash(step, beat + seed + 5) - 0.5) * z);
				}
				float fray = ink.cool ? 1 : 0.55f + 0.9f * RingFire.noise(step * 1.1 - now * 0.6, seed + 9);
				int ca = ink.at(0.25f + ka * 0.6f, ka * strong), cb = ink.at(0.25f + kb * 0.6f, kb * strong);
				RingFire.line(g, a, a2, wide * ka * fray, wide * kb * fray, ca, cb);
				if (!held) {
					RingFire.line(g, b, b2, wide * ka * fray, wide * kb * fray, ca, cb);
				}
				a = a2;
				b = b2;
				ka = kb;
			}
		}
	}

	private static Vec3 curve(Vec3[] line, int len, int j, double f) {
		Vec3 p0 = line[Math.max(0, j - 1)], p1 = line[j], p2 = line[j + 1], p3 = line[Math.min(len - 1, j + 2)];
		double f2 = f * f, f3 = f2 * f;
		return p1.scale(2).add(p2.subtract(p0).scale(f)).add(p0.scale(2).subtract(p1.scale(5)).add(p2.scale(4)).subtract(p3).scale(f2)).add(p1.scale(3).subtract(p0).subtract(p2.scale(3)).add(p3).scale(f3))
				.scale(0.5);
	}

	/** What holds the rings of a chain, the whip and the stilts together: the energy running through them. */
	private static void strands(RingFire.Brush g, Player p, RingFlight.Track t, float partial) {
		if (t.seen == null) {
			return;
		}
		for (RingShape sh : t.seen.shapes()) {
			double age = t.shapeAge(sh);
			if (RingShape.chain(sh.kind())) {
				Vec3 hand = t.hand(p, true, partial), hook = RingShapes.hook(sh, age, hand, partial);
				double len = hook.distanceTo(hand);
				RingFire.bond(g, t.ink, f -> RingShapes.chain(hand, hook, sh, age, f), (int) Mth.clamp(len * 3, 10, 54), len, 0.075f, 11, 1);
			} else if (sh.kind() == RingShape.WHIP && age > 1.5) {
				Vec3 look = Vec3.directionFromRotation(0, p.getViewYRot(partial)), side = RingPaths.side(look), feet = p.getPosition(partial);
				float on = (float) Mth.clamp((19 - age) / 4, 0, 1);
				RingFire.bond(g, t.ink, f -> RingShapes.whip(p, t, look, side, feet, age, f, partial), 32, 7, 0.13f, 12, on);
				// the sweep behind it, fading
				for (int j = 1; j <= 3; j++) {
					double then = age - j * 0.55;
					if (then > 2.5 && age < 13) {
						Vec3 last = null;
						for (int k = 3; k <= 12; k++) {
							Vec3 at = RingShapes.whip(p, t, look, side, feet, then, k / 12.0, partial);
							if (last != null) {
								int c = t.ink.at(0.42f - 0.08f * j, on * (0.36f - 0.09f * j) * k / 12f);
								RingFire.soft(g, last, at, 0.34f, 0.34f, c, c);
							}
							last = at;
						}
					}
				}
			} else if (sh.kind() == RingShape.SPIN) {
				float on = (float) Mth.clamp((age - 2) / 4, 0, 1);
				for (int h = 0; h < 2 && on > 0; h++) {
					boolean right = h == 0;
					RingFire.bond(g, t.ink, f -> RingShapes.storm(p, t, right, age, f, partial), 26, 5, 0.11f, 15 + h, on);
					for (int j = 1; j <= 3; j++) {
						Vec3 last = null;
						for (int k = 4; k <= 12; k++) {
							Vec3 at = RingShapes.storm(p, t, right, age - j * 0.6, k / 12.0, partial);
							if (last != null) {
								int c = t.ink.at(0.42f - 0.08f * j, on * (0.32f - 0.08f * j) * k / 12f);
								RingFire.soft(g, last, at, 0.28f, 0.28f, c, c);
							}
							last = at;
						}
					}
				}
			} else if (sh.kind() == RingShape.STILTS) {
				for (int f = 0; f < 2; f++) {
					Vec3 a = t.stilt(p, f == 0, partial), b = t.shoe(p, f == 0, partial);
					double len = a.distanceTo(b), in = Mth.clamp(age / 8, 0, 1);
					if (len > 0.5) {
						RingFire.bond(g, t.ink, k -> b.lerp(a, k * in), (int) Mth.clamp(len * 4, 8, 36), len, 0.075f, 13 + f, 0.9f);
					}
				}
			} else if (sh.kind() == RingShape.PLATFORM) {
				joined(g, t, sh);
			}
		}
	}

	/** The platform: each ring joined to the next. */
	private static void joined(RingFire.Brush g, RingFlight.Track t, RingShape sh) {
		RingFlight.View[] by = new RingFlight.View[RingsState.COUNT];
		for (RingFlight.View v : t.views) {
			if (!v.onArm && v.state.mode() == Ring.SHAPE && v.state.shape() == sh.kind() && v.state.idx() < by.length) {
				by[v.state.idx()] = v;
			}
		}
		int n = Math.min(by.length, sh.n());
		for (int i = 0; i + 1 < n; i++) {
			int j = i + 1;
			if (by[i] == null || by[j] == null || i == 2 || i == 6) {
				continue;
			}
			Vec3 a = by[i].at.pos, b = by[j].at.pos;
			double len = a.distanceTo(b);
			if (len < 1.6) {
				RingFire.bond(g, t.ink, f -> a.lerp(b, f), 6, len, 0.045f, 50 + i, 0.6f);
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
