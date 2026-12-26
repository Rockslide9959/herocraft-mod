package com.projecthero.mod.client.shangchi;

import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.shangchi.RingColour;
import com.projecthero.mod.shangchi.ShangAnim;
import com.projecthero.mod.shangchi.ShangTable;
import com.projecthero.mod.shangchi.rings.RingPaths;
import com.projecthero.mod.shangchi.rings.RingShape;
import com.projecthero.mod.shangchi.rings.RingsState;
import com.projecthero.mod.shangchi.temple.TempleMaster;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Shang-Chi: what the Temple Master does with his ten rings and with his court ({@link TempleMaster}), drawn in the world: every ring
 * that is not on his arm flies after the place it should be in, so it always gets there by flying. Lanes, marks, the slabs, the storm, the ball.
 */
final class MasterCourt {
	private static final Vec3 UP = new Vec3(0, 1, 0);
	private static final int TRAIL = 7;

	/** One master's rings, on this client. */
	static final class Rings {
		final Vec3[] at = new Vec3[RingsState.COUNT], axis = new Vec3[RingsState.COUNT];
		final float[] r = new float[RingsState.COUNT];
		final boolean[] arm = new boolean[RingsState.COUNT];
		final Vec3[][] trail = new Vec3[RingsState.COUNT][TRAIL];
		final double[] left = new double[RingsState.COUNT];
		double last = -1;
		int bolts;
	}

	/** Where a ring should be now; {@code hard}: exactly there, not on its way. */
	private static final class Goal {
		Vec3 at, axis = UP;
		float r = 0.2f;
		boolean arm, hard;

		void to(Vec3 p, Vec3 ax, double size) {
			at = p;
			axis = ax.lengthSqr() < 1.0e-6 ? UP : ax.normalize();
			r = (float) size;
			arm = false;
			hard = false;
		}
	}

	private MasterCourt() {
	}

	private static RingInk ink() {
		return RingInk.of(RingColour.BLUE);
	}

	static Rings rings(TempleMaster m) {
		if (!(m.rings instanceof Rings)) {
			m.rings = new Rings();
		}
		return (Rings) m.rings;
	}

	/** Is ring {@code i} on his arm ({@link TempleMasterRenderer})? */
	static boolean onArm(TempleMaster m, int i) {
		return m.ringed() && rings(m).arm[i];
	}

	static double landed(TempleMaster m, int i) {
		return ShangClock.now() - rings(m).left[i];
	}

	static double age(TempleMaster m) {
		return ShangClock.now() - m.animSeen;
	}

	/** Flashes where a mark was struck or he came down. */
	static void tick(ClientLevel level) {
		long now = level.getGameTime();
		for (TempleMaster m : TempleMaster.courts()) {
			if (m.level() != level) {
				continue;
			}
			for (Tag q : m.court().getList("Marks", Tag.TAG_COMPOUND)) {
				CompoundTag t = (CompoundTag) q;
				if (now - t.getInt("T") == TempleMaster.MARK_WARN) {
					RingFire.impact(TempleMaster.at(t).add(0, 0.4, 0), ink(), 1.1f);
				}
			}
			CompoundTag d = m.court().getCompound("Dragon");
			if (!d.isEmpty() && now - d.getInt("T") == 22 + 13) {
				Vec3 a = TempleMaster.at(d), w = TempleMaster.way(d);
				if (w.y < -0.05) {
					RingFire.impact(a.add(w.scale((m.middle().y - a.y) / w.y)).add(0, 0.4, 0), ink(), 1.5f);
				}
			}
		}
	}

	/** Everything solid first, then the light; returns the brush that is still good. */
	static RingFire.Brush render(PoseStack pose, MultiBufferSource buffers, RingFire.Brush g, float partial) {
		ClientLevel level = Minecraft.getInstance().level;
		for (TempleMaster m : TempleMaster.courts()) {
			if (level == null || m.level() != level || !m.ringed() || m.middle().distanceToSqr(g.eye()) > 90 * 90) {
				continue;
			}
			// (where a thing is between two ticks: as with an entity, from the tick before to this one)
			double now = level.getGameTime() - 1 + partial;
			move(m, now, partial);
			Rings k = rings(m);
			RingShapes.Place[] out = new RingShapes.Place[RingsState.COUNT];
			for (int i = 0; i < RingsState.COUNT; i++) {
				if (!k.arm[i] && k.at[i] != null) {
					out[i] = ring(m, k, i, pose, buffers, g);
				}
			}
			slabs(m, now, pose, buffers, g);
			CompoundTag d = m.court().getCompound("Dragon");
			double flies = d.isEmpty() ? -1 : now - d.getInt("T");
			if (flies >= 22 && flies < 22 + ShangTable.DRAGON_FLY + 5) {
				DragonMesh.draw(pose, buffers, dragon(d), flies, g.eye(), partial, ink());
			}
			g = g.again(buffers);
			for (int i = 0; i < RingsState.COUNT; i++) {
				if (out[i] != null) {
					glow(k, i, out[i], g);
				}
			}
			omens(m, now, g);
			switch (m.phase()) {
				case 2 -> pit(m, now, g);
				case 3 -> storm(m, now, g);
				default -> {
				}
			}
			whip(m, g, partial);
			ball(m, now, g, partial);
		}
		return g;
	}

	// ---------------------------------------------------------------- the rings

	private static Vec3 hand(TempleMaster m, boolean right, float partial) {
		return m.getPosition(partial).add(new Vec3(right ? -0.38 : 0.38, 1.1, 0.1).yRot(-m.getPreciseBodyRotation(partial) * Mth.DEG_TO_RAD));
	}

	private static Vec3 whipAt(TempleMaster m, double age, double f, float partial) {
		Vec3 flat = Vec3.directionFromRotation(0, m.getPreciseBodyRotation(partial)), side = RingPaths.side(flat), hand = hand(m, true, partial);
		double warn = TempleMaster.WHIP_WARN, t = age - warn;
		if (t < 0) { // it runs out along the ground at his side: this is what is coming
			double out = Mth.clamp((age - 2) / 9, 0, 1);
			Vec3 d = side.add(flat.scale(-0.35)).normalize();
			return hand.add(d.scale(TempleMaster.WHIP_REACH * f * out)).add(0, -Math.min(0.85, f * 2.4), 0).add(flat.scale(Math.sin(f * 9 - age * 0.5) * 0.25 * f));
		}
		double back = t - f * f * 2.2, sweep = Mth.clamp((back - 2.8) / 7.0, 0, 1);
		sweep = sweep * sweep * (3 - 2 * sweep);
		double yaw = Math.toRadians(Mth.lerp(sweep, 112, -108)), reach = TempleMaster.WHIP_REACH * (1 - Mth.clamp((t - 13) / 5, 0, 1) * 0.85);
		Vec3 out = flat.scale(Math.cos(yaw)).add(side.scale(Math.sin(yaw)));
		return hand.add(out.scale(reach * f)).add(0, -Math.min(0.72, f * 2.2), 0);
	}

	private static boolean whipping(TempleMaster m) {
		return m.anim() == ShangAnim.WHIP && age(m) < 20 || m.anim() == ShangAnim.CALL && m.court().getInt("Whip") == m.animKey();
	}

	private static void goal(TempleMaster m, int i, double now, float partial, Goal o) {
		double age = age(m), t = m.since(now);
		boolean right = i < RingsState.PER_ARM;
		Vec3 mid = m.middle();
		CompoundTag d = m.court().getCompound("Dragon");
		if (!d.isEmpty()) {
			double fly = now - d.getInt("T") - 22;
			if (fly < ShangTable.DRAGON_FLY + 4) {
				if (fly < 0) {
					double k = (fly + 22) / 22, a = i * Math.PI * 2 / 10 + now * 0.38, r = Mth.lerp(k, 1.3, 0.7);
					Vec3 c = TempleMaster.at(d).add(TempleMaster.way(d).scale(0.6 + k));
					Vec3 w = TempleMaster.way(d), s = RingPaths.side(w), u = s.cross(w);
					o.to(c.add(s.scale(Math.cos(a) * r)).add(u.scale(Math.sin(a) * r)), s.scale(-Math.sin(a)).add(u.scale(Math.cos(a))), 0.3);
				} else {
					RingShape sh = dragon(d);
					double s = 1.4 + i * 1.25;
					Vec3 at = DragonBody.point(sh, fly, s, 0);
					o.to(at, DragonBody.point(sh, fly, s - 0.2, 0).subtract(at), DragonBody.girth(s) + 0.12);
					o.hard = fly > 4;
				}
				return;
			}
		}
		if (m.anim() == ShangAnim.PALM_HOLD) { // round the ball
			Vec3 c = ballAt(m, partial);
			double a = i * 2.399 + (i % 2 == 0 ? 1 : -1) * now * 0.42, r = m.phase() == 4 ? 1.15 : 0.7;
			Vec3 axis = new Vec3(Math.sin(i * 2.1), 0.75, Math.cos(i * 1.7)).normalize(), x = RingPaths.side(axis), y = x.cross(axis);
			o.to(c.add(x.scale(Math.cos(a) * r)).add(y.scale(Math.sin(a) * r)), y.scale(Math.cos(a)).subtract(x.scale(Math.sin(a))), m.phase() == 4 ? 0.3 : 0.2);
			return;
		}
		if (m.phase() == 2 && i >= 4 && t > 0) { // under a slab each
			Vec3 s = m.slab(i - 4, now);
			o.to(s.add(0, -1.28 + 0.05 * Math.sin(now * 0.1 + i), 0), new Vec3(0.06 * Math.sin(now * 0.07 + i), 1, 0.06 * Math.cos(now * 0.06 + i)), 1.25);
			return;
		}
		if (m.phase() == 3 && i < 8 && t > 0) { // the storm
			double wide = m.storm(now), a = i * Math.PI / 4 + now * 0.085;
			Vec3 out = new Vec3(Math.cos(a), 0, Math.sin(a));
			o.to(mid.add(out.scale(wide)).add(0, 1.45 + 0.35 * Math.sin(now * 0.11 + i * 2), 0), new Vec3(-out.z, 0.12, out.x), 1.2);
			return;
		}
		if (m.phase() == 1 && i >= 8) {
			var lanes = m.court().getList("Lanes", Tag.TAG_COMPOUND);
			int n = 0;
			for (int q = lanes.size() - 1; q >= 0; q--) {
				CompoundTag l = lanes.getCompound(q);
				double in = now - l.getInt("T") - TempleMaster.LANE_WARN;
				if (in < TempleMaster.LANE_ROLL && n++ == i - 8) {
					Vec3 way = TempleMaster.way(l);
					double go = Mth.clamp(in / TempleMaster.LANE_ROLL, 0, 1) * TempleMaster.LANE;
					o.to(TempleMaster.at(l).add(way.scale(go)).add(0, TempleMaster.WHEEL_R, 0), RingPaths.side(way), TempleMaster.WHEEL_R);
					o.hard = in > 0;
					return;
				}
			}
		}
		if (whipping(m) && i < 5) {
			double a = m.anim() == ShangAnim.WHIP ? age + TempleMaster.WHIP_WARN : age, f = 1 - i / 4.0 * 0.9;
			Vec3 at = whipAt(m, a, f, partial);
			o.to(at, whipAt(m, a, Math.min(1.05, f + 0.05), partial).subtract(at), i == 0 ? 0.36 : 0.27);
			o.hard = a > 9;
			return;
		}
		if (m.anim() == ShangAnim.SHIELD && (m.phase() != 3 || i >= 8) && (m.phase() != 2 || i < 4)) { // the ring shield before him
			Vec3 look = Vec3.directionFromRotation(0, m.getPreciseBodyRotation(partial)), s = RingPaths.side(look);
			double a = i * 2.4 + (i % 2 == 0 ? 0.4 : -0.5) * now, r = i < 3 ? 0.25 : 0.68;
			o.to(m.getPosition(partial).add(0, 1.15, 0).add(look.scale(1.0)).add(s.scale(Math.cos(a) * r)).add(0, Math.sin(a) * r, 0), look, i < 3 ? 0.26 : 0.36);
			return;
		}
		int shot = shot(m);
		if (shot == i) {
			double q = age - 2, out = q < TempleMaster.SHOT_FLY ? q / TempleMaster.SHOT_FLY : 1 - (q - TempleMaster.SHOT_FLY) / TempleMaster.SHOT_BACK;
			Vec3 aim = m.aim(), side = new Vec3(-aim.z, 0, aim.x).normalize().scale((right ? 1 : -1) * 0.35 * (1 - out) + (q < TempleMaster.SHOT_FLY ? 0 : 0.9 * Math.sin(Math.PI * out)));
			o.to(m.getPosition(partial).add(0, 1.3, 0).add(aim.scale(out)).add(side), aim, 0.2 + 0.1 * Math.min(1, out * 3));
			o.hard = true;
			return;
		}
		o.to(hand(m, right, partial), UP, 0.16);
		o.arm = true;
	}

	/** Which ring he is shooting, or -1. */
	private static int shot(TempleMaster m) {
		boolean r = m.anim() == ShangAnim.SHOOT_R, l = m.anim() == ShangAnim.SHOOT_L;
		if (!r && !l || age(m) < 2 || age(m) >= 2 + TempleMaster.SHOT_FLY + TempleMaster.SHOT_BACK) {
			return -1;
		}
		return m.phase() == 3 ? r ? 8 : 9 : m.phase() == 2 ? r ? 0 : 1 : r ? 0 : 5;
	}

	private static void move(TempleMaster m, double now, float partial) {
		Rings k = rings(m);
		double clock = ShangClock.now(), dt = k.last < 0 ? 0 : Mth.clamp(clock - k.last, 0, 5);
		boolean first = k.last < 0;
		int beat = Mth.floor(clock), was = Mth.floor(k.last);
		k.last = clock;
		if (dt <= 0 && !first) {
			return;
		}
		Goal o = new Goal();
		for (int i = 0; i < RingsState.COUNT; i++) {
			goal(m, i, now, partial, o);
			if (first || k.at[i] == null) { // from their pedestal, one after the other
				BlockPos b = m.pedestal();
				k.at[i] = m.since(now) < 40 && !b.equals(BlockPos.ZERO) ? Vec3.atBottomCenterOf(b).add(0, 1.3 + 0.1 * i, 0) : o.at;
				k.axis[i] = UP;
				k.r[i] = 0.17f;
				k.left[i] = clock + i * 1.6;
				k.trail[i] = new Vec3[TRAIL];
			}
			if (k.arm[i] && o.arm) {
				k.at[i] = o.at;
				continue;
			}
			if (k.arm[i]) {
				k.arm[i] = false;
				java.util.Arrays.fill(k.trail[i], null);
				k.left[i] = clock - 100;
			}
			if (clock < k.left[i]) {
				continue;
			}
			double far = k.at[i].distanceTo(o.at), f = 1 - Math.exp(-dt * (o.hard ? 0.9 : 0.3)), step = Math.min(far, Math.max(far * f, dt * 0.35));
			if (o.hard && far < 1.2) {
				step = far;
			}
			Vec3 to = far < 1.0e-4 ? o.at : k.at[i].add(o.at.subtract(k.at[i]).scale(step / far));
			if (!o.hard && far > 4) {
				to = to.add(0, 0.12 * dt, 0); // a little over the heads
			}
			k.at[i] = to;
			k.axis[i] = k.axis[i].lerp(o.axis.dot(k.axis[i]) < 0 ? o.axis.scale(-1) : o.axis, Math.min(1, f * 1.4)).normalize();
			k.r[i] = (float) Mth.lerp(Math.min(1, f * 1.2), k.r[i], o.r);
			if (o.arm && k.at[i].distanceTo(o.at) < 0.3) {
				k.arm[i] = true;
				k.left[i] = clock;
				RingSparks.clink(k.at[i], UP, false, ink());
			}
			if (beat != was) {
				System.arraycopy(k.trail[i], 0, k.trail[i], 1, TRAIL - 1);
				k.trail[i][0] = k.at[i];
			}
		}
	}

	private static RingShapes.Place ring(TempleMaster m, Rings k, int i, PoseStack pose, MultiBufferSource buffers, RingFire.Brush g) {
		Vec3 at = k.at[i];
		float r = k.r[i], heat = ShangClock.now() < k.left[i] ? 0.25f : 1, time = (float) ShangClock.now();
		RingShapes.Place p = new RingShapes.Place();
		p.at(at, k.axis[i], r).spin(time * (m.phase() == 1 && i >= 8 && r > 0.8f ? 0.55 : 0.16) + i);
		pose.pushPose();
		pose.translate(at.x - g.eye().x, at.y - g.eye().y, at.z - g.eye().z);
		pose.mulPose(p.rot);
		RingMesh.draw(pose.last(), buffers, LevelRenderer.getLightColor(m.level(), BlockPos.containing(at)), ink(), r, r, Math.min(0.08f, r * 0.13f), Math.min(0.12f, 0.04f + r * 0.05f), 0, heat, i,
				time, 0, at.distanceToSqr(g.eye()) > 28 * 28);
		pose.popPose();
		return p;
	}

	private static void glow(Rings k, int i, RingShapes.Place p, RingFire.Brush g) {
		if (ShangClock.now() >= k.left[i]) {
			float r = k.r[i];
			RingFire.rim(g, ink(), p, i * 7 + 3, 1);
			Vec3 a = k.at[i];
			for (int j = 0; j < TRAIL; j++) {
				Vec3 b = k.trail[i][j];
				if (b == null || a.distanceToSqr(b) > 9) {
					break;
				}
				float ka = 1 - j / (float) TRAIL, kb = 1 - (j + 1) / (float) TRAIL, w = Math.min(0.4f, r * 0.9f);
				RingFire.soft(g, a, b, w * ka, w * kb, ink().at(0.4f, 0.42f * ka * ka), ink().at(0.3f, 0.42f * kb * kb));
				RingFire.line(g, a, b, 0.03f * ka, 0.03f * kb, ink().at(0.85f, 0.8f * ka), ink().at(0.7f, 0.8f * kb));
				a = b;
			}
		}
	}

	// ---------------------------------------------------------------- what is coming

	private static void hoop(RingFire.Brush g, Vec3 c, double r, float w, float heat, float alpha) {
		int n = Mth.clamp((int) (r * 14), 14, 48), col = ink().at(heat, alpha);
		Vec3 last = null;
		for (int i = 0; i <= n; i++) {
			double a = i * Math.PI * 2 / n;
			Vec3 p = c.add(Math.cos(a) * r, 0, Math.sin(a) * r);
			if (last != null) {
				flat(g, last, p, w, col, col);
			}
			last = p;
		}
	}

	/** A line that lies on the ground, whoever looks. */
	private static void flat(RingFire.Brush g, Vec3 a, Vec3 b, float w, int ca, int cb) {
		Vec3 s = b.subtract(a).cross(UP);
		if (s.lengthSqr() < 1.0e-8) {
			return;
		}
		s = s.normalize().scale(w);
		quad(g, a.add(s), b.add(s), b.subtract(s), a.subtract(s), ca, cb);
	}

	private static void quad(RingFire.Brush g, Vec3 a, Vec3 b, Vec3 c, Vec3 d, int ca, int cb) {
		Vec3 e = g.eye();
		g.vc().addVertex(g.m(), (float) (a.x - e.x), (float) (a.y - e.y), (float) (a.z - e.z)).setColor(ca);
		g.vc().addVertex(g.m(), (float) (b.x - e.x), (float) (b.y - e.y), (float) (b.z - e.z)).setColor(cb);
		g.vc().addVertex(g.m(), (float) (c.x - e.x), (float) (c.y - e.y), (float) (c.z - e.z)).setColor(cb);
		g.vc().addVertex(g.m(), (float) (d.x - e.x), (float) (d.y - e.y), (float) (d.z - e.z)).setColor(ca);
	}

	private static void omens(TempleMaster m, double now, RingFire.Brush g) {
		RingInk ink = ink();
		for (Tag q : m.court().getList("Lanes", Tag.TAG_COMPOUND)) {
			CompoundTag t = (CompoundTag) q;
			double in = now - t.getInt("T"), rolled = Mth.clamp((in - TempleMaster.LANE_WARN) / TempleMaster.LANE_ROLL, 0, 1);
			if (in < 0 || rolled >= 1) {
				continue;
			}
			Vec3 way = TempleMaster.way(t), a = TempleMaster.at(t).add(0, 0.04, 0), side = way.cross(UP).normalize().scale(0.62), b = a.add(way.scale(TempleMaster.LANE * Mth.clamp(in / 10, 0, 1)));
			a = a.add(way.scale(TempleMaster.LANE * rolled));
			float on = (float) Mth.clamp(in / 6, 0, 1), beat = 0.7f + 0.3f * Mth.sin((float) now * 0.7f);
			flat(g, a, b, 0.62f, ink.at(0.35f, 0.22f * on * beat), ink.at(0.35f, 0.22f * on * beat));
			for (int s = -1; s <= 1; s += 2) {
				flat(g, a.add(side.scale(s)), b.add(side.scale(s)), 0.045f, ink.at(0.75f, 0.85f * on), ink.at(0.75f, 0.85f * on));
			}
			// arrows running along it: which way it comes
			for (int j = 0; j < 7; j++) {
				double d = ((j + now * 0.09) % 7) / 7 * TempleMaster.LANE;
				Vec3 c = TempleMaster.at(t).add(0, 0.05, 0).add(way.scale(d));
				if (d > TempleMaster.LANE * rolled && d < TempleMaster.LANE * Mth.clamp(in / 10, 0, 1)) {
					flat(g, c.subtract(way.scale(0.35)).add(side.scale(0.55)), c, 0.05f, ink.at(0.8f, 0.7f * on), ink.at(0.95f, 0.9f * on));
					flat(g, c.subtract(way.scale(0.35)).subtract(side.scale(0.55)), c, 0.05f, ink.at(0.8f, 0.7f * on), ink.at(0.95f, 0.9f * on));
				}
			}
		}
		for (Tag q : m.court().getList("Marks", Tag.TAG_COMPOUND)) {
			CompoundTag t = (CompoundTag) q;
			double in = now - t.getInt("T"), k = in / TempleMaster.MARK_WARN;
			boolean leap = t.getFloat("V") > 0.5f;
			Vec3 c = TempleMaster.at(t).add(0, 0.05, 0);
			double r = leap ? 2.5 : 1.9;
			if (in >= 0 && k < 1) {
				hoop(g, c, r, 0.05f, 0.75f, 0.9f);
				hoop(g, c, r * (1 - k), 0.09f, 0.95f, 0.9f);
				RingFire.disc(g, c, new Vector3f(1, 0, 0), new Vector3f(0, 0, 1), (float) r, ink.at(0.4f, 0.12f + 0.3f * (float) k), ink.at(0.3f, 0.1f));
			} else if (!leap && in >= 0 && in < TempleMaster.MARK_WARN + 7) {
				float on = (float) (1 - (in - TempleMaster.MARK_WARN) / 7);
				Vec3 top = c.add(1.5, 16, 0.8);
				RingFire.bond(g, ink, f -> top.lerp(c, f), 22, 16, 0.24f, (int) t.getInt("T"), on);
			}
		}
	}

	// ---------------------------------------------------------------- the phases

	private static final BlockState EDGE = Blocks.POLISHED_ANDESITE.defaultBlockState(), CORE = Blocks.RED_NETHER_BRICKS.defaultBlockState(), UNDER = Blocks.COBBLESTONE.defaultBlockState();

	private static void block(PoseStack pose, MultiBufferSource buffers, RingFire.Brush g, Vec3 at, BlockState s, int light) {
		pose.pushPose();
		pose.translate(at.x - g.eye().x, at.y - g.eye().y, at.z - g.eye().z);
		Minecraft.getInstance().getBlockRenderer().renderSingleBlock(s, pose, buffers, light, OverlayTexture.NO_OVERLAY);
		pose.popPose();
	}

	private static void pit(TempleMaster m, double now, RingFire.Brush g) {
		double t = m.since(now) - 10;
		if (t < 0) {
			return;
		}
		float on = (float) Mth.clamp((t - 24) / 20, 0, 1);
		Vec3 mid = m.middle();
		RingInk ink = ink();
		for (int i = 0; i < 7; i++) { // lightning down there
			int beat = Mth.floor(now / 9 + i * 0.37);
			double a = i * Math.PI * 2 / 7 + RingFire.hash(beat, i) * 0.9, b = a + 0.5 + RingFire.hash(beat, i + 9) * 0.7;
			Vec3 p = mid.add(Math.cos(a) * 4.8, -2.75, Math.sin(a) * 4.8), q = mid.add(Math.cos(b) * 8.8, -2.75, Math.sin(b) * 8.8);
			float fade = (float) Math.sin(Math.PI * ((now / 9 + i * 0.37) % 1));
			RingFire.bond(g, ink, f -> p.lerp(q, f), 10, 5, 0.12f, i * 13 + beat, on * fade);
			RingFire.disc(g, p.lerp(q, 0.5), new Vector3f(1, 0, 0), new Vector3f(0, 0, 1), 2.2f, ink.at(0.45f, 0.4f * on * fade), ink.at(0.3f, 0));
		}
	}

	private static void slabs(TempleMaster m, double now, PoseStack pose, MultiBufferSource buffers, RingFire.Brush g) {
		if (m.phase() != 2 || m.since(now) < 10) {
			return;
		}
		for (int i = 0; i < TempleMaster.SLABS; i++) {
			Vec3 s = m.slab(i, now);
			int light = LevelRenderer.getLightColor(m.level(), BlockPos.containing(s.x, s.y + 0.5, s.z));
			for (int x = -1; x <= 1; x++) {
				for (int z = -1; z <= 1; z++) {
					block(pose, buffers, g, s.add(x - 0.5, -0.998, z - 0.5), x == 0 && z == 0 ? CORE : EDGE, light);
				}
			}
			block(pose, buffers, g, s.add(-0.5, -1.7, -0.5), UNDER, light);
		}
	}

	private static void storm(TempleMaster m, double now, RingFire.Brush g) {
		double t = m.since(now);
		float on = (float) Mth.clamp((t - 14) / 20, 0, 1);
		if (on <= 0) {
			return;
		}
		Vec3 mid = m.middle();
		RingInk ink = ink();
		double wide = m.storm(now);
		// the wall: bands of lightning from ring to ring, haze between, a bright edge on the ground
		for (int j = 0; j < 3; j++) {
			double y = 0.5 + j * 0.95;
			int seed = 90 + j;
			RingFire.bond(g, ink, f -> {
				double a = f * Math.PI * 2 + now * (0.03 + 0.01 * seed % 3);
				return mid.add(Math.cos(a) * wide, y + 0.18 * Math.sin(a * 5 + now * 0.2 + seed), Math.sin(a) * wide);
			}, 64, wide * 6.28, 0.13f, seed, on * 0.85f);
		}
		int low = ink.at(0.4f, 0.34f * on), high = ink.at(0.3f, 0);
		Vec3 last = null;
		for (int i = 0; i <= 48; i++) {
			double a = i * Math.PI / 24;
			Vec3 p = mid.add(Math.cos(a) * wide, 0.02, Math.sin(a) * wide);
			if (last != null) {
				Vec3 e = g.eye();
				double h = 2.9 + 0.5 * RingFire.noise(i * 0.8 + now * 0.1, 5);
				for (Vec3[] q : new Vec3[][] { { last, p } }) {
					g.vc().addVertex(g.m(), (float) (q[0].x - e.x), (float) (q[0].y - e.y), (float) (q[0].z - e.z)).setColor(low);
					g.vc().addVertex(g.m(), (float) (q[1].x - e.x), (float) (q[1].y - e.y), (float) (q[1].z - e.z)).setColor(low);
					g.vc().addVertex(g.m(), (float) (q[1].x - e.x), (float) (q[1].y + h - e.y), (float) (q[1].z - e.z)).setColor(high);
					g.vc().addVertex(g.m(), (float) (q[0].x - e.x), (float) (q[0].y + h - e.y), (float) (q[0].z - e.z)).setColor(high);
				}
			}
			last = p;
		}
		hoop(g, mid.add(0, 0.05, 0), wide, 0.08f, 0.8f, 0.8f * on);
		float arms = m.arms(now);
		if (arms > 0) {
			double a = m.armsAngle(now);
			for (int s = -1; s <= 1; s += 2) {
				Vec3 way = new Vec3(Math.cos(a) * s, 0, Math.sin(a) * s), from = mid.add(way.scale(1.8)).add(0, 0.28, 0), to = mid.add(way.scale(wide)).add(0, 0.28, 0);
				if (arms >= 1) {
					RingFire.bond(g, ink, f -> from.lerp(to, f), 26, wide, 0.13f, 60 + s, 1);
				}
				flat(g, from.add(0, -0.23, 0), to.add(0, -0.23, 0), arms >= 1 ? 0.45f : 0.07f, ink.at(0.5f, arms >= 1 ? 0.3f : 0.7f), ink.at(0.5f, arms >= 1 ? 0.3f : 0.7f));
			}
		}
	}

	private static void whip(TempleMaster m, RingFire.Brush g, float partial) {
		if (!whipping(m)) {
			return;
		}
		double a = m.anim() == ShangAnim.WHIP ? age(m) + TempleMaster.WHIP_WARN : age(m);
		float on = (float) (Mth.clamp((a - 3) / 5, 0, 1) * Mth.clamp((TempleMaster.WHIP_WARN + 18 - a) / 4, 0, 1));
		RingFire.bond(g, ink(), f -> whipAt(m, a, f, partial), 30, 7, 0.13f, 12, on);
		for (int j = 1; j <= 3; j++) {
			double then = a - j * 0.55;
			if (then > TempleMaster.WHIP_WARN + 2.5 && a < TempleMaster.WHIP_WARN + 13) {
				Vec3 last = null;
				for (int k = 3; k <= 12; k++) {
					Vec3 at = whipAt(m, then, k / 12.0, partial);
					if (last != null) {
						int c = ink().at(0.42f - 0.08f * j, on * (0.36f - 0.09f * j) * k / 12f);
						RingFire.soft(g, last, at, 0.34f, 0.34f, c, c);
					}
					last = at;
				}
			}
		}
	}

	private static Vec3 ballAt(TempleMaster m, float partial) {
		Vec3 look = Vec3.directionFromRotation(0, m.getPreciseBodyRotation(partial));
		return m.getPosition(partial).add(look.scale(m.phase() == 4 ? 1.0 : 0.75)).add(0, m.phase() == 4 ? 1.35 : 1.15, 0);
	}

	private static RingShape dragon(CompoundTag d) {
		return new RingShape(RingShape.DRAGON, d.getInt("T"), d.getInt("T") + 80L, TempleMaster.at(d), TempleMaster.way(d), -1, 22, 10);
	}

	private static void ball(TempleMaster m, double now, RingFire.Brush g, float partial) {
		if (m.anim() == ShangAnim.PALM_HOLD) {
			double a = age(m);
			boolean big = m.phase() == 4 && m.isNoGravity();
			float k = (float) Mth.clamp(a / (big ? TempleMaster.AIMED - TempleMaster.UP : 22), 0, 1);
			Vec3 c = ballAt(m, partial);
			RingFire.ball(g, ink(), c, big ? 0.2f + 0.65f * k : 0.12f + 0.2f * k, k, 41);
			RingFire.pool(g, ink(), c, 1 + 2 * k, 0.4f + 0.6f * k);
		}
		CompoundTag d = m.court().getCompound("Dragon");
		if (d.isEmpty()) {
			return;
		}
		double t = now - d.getInt("T");
		Vec3 from = TempleMaster.at(d), way = TempleMaster.way(d);
		if (t >= 0 && t < 22) {
			RingFire.ball(g, ink(), from.add(way.scale(0.9)), 0.85f, 1, 41);
			if (way.y < -0.05) { // where it will come down
				Vec3 at = from.add(way.scale((m.middle().y - from.y) / way.y)).add(0, 0.06, 0);
				hoop(g, at, 3.2, 0.06f, 0.8f, 0.9f);
				hoop(g, at, 3.2 * (1 - t / 22), 0.1f, 0.95f, 0.9f);
			}
		}
	}
}
