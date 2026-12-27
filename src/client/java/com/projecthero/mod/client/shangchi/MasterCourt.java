package com.projecthero.mod.client.shangchi;

import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.shangchi.RingColour;
import com.projecthero.mod.shangchi.ShangAnim;
import com.projecthero.mod.shangchi.ShangTable;
import com.projecthero.mod.shangchi.rings.EnergyRing;
import com.projecthero.mod.shangchi.rings.RingHome;
import com.projecthero.mod.shangchi.rings.RingPaths;
import com.projecthero.mod.shangchi.rings.RingShape;
import com.projecthero.mod.shangchi.rings.RingWay;
import com.projecthero.mod.shangchi.rings.RingsState;
import com.projecthero.mod.shangchi.temple.MasterArena;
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
 * that is not on his arm flies after the place it should be in, so it always gets there by flying. It leaves an arm over the hand, and comes home
 * the same way ({@link RingHome}): round the blocks, over the finger tips and down the forearm. No metal ring of his is wider than a block
 * ({@link RingPaths#fit}): the wheels, what carries the earth and the storm are small rings racing round a {@link RingBand}.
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
		/** Which arm it is on (or goes to), how many pixels down it, and how fast it slides off. */
		final boolean[] right = new boolean[RingsState.COUNT];
		final float[] y = new float[RingsState.COUNT], off = new float[RingsState.COUNT];
		final boolean[] seated = new boolean[RingsState.COUNT];
		/** On its way to an arm, and how it is turned there. */
		final RingHome[] home = new RingHome[RingsState.COUNT];
		final RingHome.Flock flock = new RingHome.Flock();
		/** How fast it flew last (blocks a tick). */
		final Vec3[] speed = new Vec3[RingsState.COUNT];
		/** Both arms as they were drawn last. */
		final org.joml.Matrix4f[] arms = { new org.joml.Matrix4f(), new org.joml.Matrix4f() };
		final Vec3[] cam = { Vec3.ZERO, Vec3.ZERO };
		final double[] armAt = { -100, -100 };
	}

	/** Where a ring should be now; {@code hard}: exactly there, not on its way. */
	private static final class Goal {
		Vec3 at, axis = UP;
		float r = 0.2f;
		boolean arm, hard;
		/** For an arm: which one, and how many pixels down it. */
		boolean right;
		float y;
		/** Racing in an energy ring: its middle, axis and radius (to get into it from afar). */
		Vec3 round, about;
		double wide;

		void to(Vec3 p, Vec3 ax, double size) {
			at = p;
			axis = ax.lengthSqr() < 1.0e-6 ? UP : ax.normalize();
			r = RingPaths.fit((float) size);
			arm = false;
			hard = false;
			round = null;
		}

		/** Ring {@code i} of {@code n} in the energy ring round {@code c}, begun {@code t} ticks ago. */
		void race(Vec3 c, Vec3 ax, double radius, int i, int n, double t) {
			Vec3[] plane = EnergyRing.plane(ax);
			double a = RingBand.angle(i, n, t, 1, 0);
			to(EnergyRing.at(c, plane, radius, a), EnergyRing.at(Vec3.ZERO, plane, 1, a + Math.PI / 2), radius < 1.5 ? 0.24 : radius < 6 ? 0.34 : EnergyRing.METAL);
			hard = true;
			round = c;
			about = ax.normalize();
			wide = radius;
		}

		/** The nearest place of its circle to {@code p}. */
		Vec3 join(Vec3 p) {
			Vec3 d = p.subtract(round);
			d = d.subtract(about.scale(d.dot(about)));
			return d.lengthSqr() < 1.0e-6 ? at : round.add(d.normalize().scale(wide));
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

	/** Is ring {@code i} on that arm of his ({@link TempleMasterRenderer})? */
	static boolean onArm(TempleMaster m, int i, boolean right) {
		return m.ringed() && rings(m).arm[i] && rings(m).right[i] == right;
	}

	/** How many model pixels down it. */
	static float down(TempleMaster m, int i) {
		return rings(m).y[i];
	}

	/** His arm as it is drawn now. */
	static void arm(TempleMaster m, boolean right, org.joml.Matrix4f pose, Vec3 camera) {
		Rings k = rings(m);
		int a = right ? 0 : 1;
		k.arms[a].set(pose);
		k.cam[a] = camera;
		k.armAt[a] = ShangClock.now();
	}

	/** A point in the middle of his arm, {@code y} model pixels down it, in the world. */
	private static Vec3 along(TempleMaster m, boolean right, float y, float partial) {
		Rings k = rings(m);
		int a = right ? 0 : 1;
		if (ShangClock.now() - k.armAt[a] > 2) { // (out of the picture)
			return hand(m, right, partial).add(Vec3.directionFromRotation(0, m.getPreciseBodyRotation(partial)).scale((y - 10) / 16));
		}
		Vector3f v = k.arms[a].transformPosition(new Vector3f((right ? -1 : 1) / 16f, y / 16f, 0));
		return k.cam[a].add(v.x, v.y, v.z);
	}

	private static RingHome.Arm homeArm(TempleMaster m, boolean right, float partial) {
		Vec3 gate = along(m, right, RingFlight.OFF_HAND, partial), axis = gate.subtract(along(m, right, 6, partial)).normalize(), feet = m.getPosition(partial),
				side = RingPaths.side(Vec3.directionFromRotation(0, m.getPreciseBodyRotation(partial)));
		return new RingHome.Arm() {
			@Override
			public Vec3 gate() {
				return gate;
			}

			@Override
			public Vec3 axis() {
				return axis;
			}

			@Override
			public Vec3 feet() {
				return feet;
			}

			@Override
			public double height() {
				return m.getBbHeight();
			}

			@Override
			public Vec3 side() {
				return side;
			}

			@Override
			public boolean right() {
				return right;
			}

			@Override
			public float size() {
				return 0.2f;
			}
		};
	}

	/** The Dragon Palm: all ten go onto his right arm, and stay there for the blow. */
	private static boolean palm(TempleMaster m) {
		return m.anim() == ShangAnim.PALM_HOLD || m.anim() == ShangAnim.PALM && age(m) < 12;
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
			if (level == null || m.level() != level || !m.ringed() || m.middle().distanceToSqr(g.eye()) > 110 * 110) {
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
			stone(m, now, pose, buffers, g);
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
				case 4 -> earth(m, now, g);
				case 5 -> storm(m, now, g);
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
		Vec3 flat = Vec3.directionFromRotation(0, m.getPreciseBodyRotation(partial)), side = RingPaths.side(flat), hand = along(m, true, 12.5f, partial);
		double warn = TempleMaster.WHIP_WARN, t = age - warn, low = m.getPosition(partial).y + 0.45 - hand.y; // just over the floor, wherever his hand is
		if (t < 0) { // it runs out along the ground at his side: this is what is coming
			double out = Mth.clamp((age - 2) / 9, 0, 1);
			Vec3 d = side.add(flat.scale(-0.35)).normalize();
			return hand.add(d.scale(TempleMaster.WHIP_REACH * f * out)).add(0, low * Math.min(1, f * 2.8) * out, 0).add(flat.scale(Math.sin(f * 9 - age * 0.5) * 0.25 * f));
		}
		double back = t - f * f * 2.2, sweep = Mth.clamp((back - 2.8) / 7.0, 0, 1);
		sweep = sweep * sweep * (3 - 2 * sweep);
		double yaw = Math.toRadians(Mth.lerp(sweep, 112, -108)), reach = TempleMaster.WHIP_REACH * (1 - Mth.clamp((t - 13) / 5, 0, 1) * 0.85);
		Vec3 out = flat.scale(Math.cos(yaw)).add(side.scale(Math.sin(yaw)));
		return hand.add(out.scale(reach * f)).add(0, low * Math.min(1, f * 2.8), 0);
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
		if (palm(m)) {
			o.to(hand(m, true, partial), UP, 0.16);
			o.arm = o.right = true;
			o.y = 10.1f - 1.56f * (i % RingsState.PER_ARM) - (right ? 0 : 0.78f);
			return;
		}
		if (m.anim() == ShangAnim.BALL_HOLD) { // round the ball
			Vec3 c = ballAt(m, partial);
			double a = i * 2.399 + (i % 2 == 0 ? 1 : -1) * now * 0.42, r = 1.15;
			Vec3 axis = new Vec3(Math.sin(i * 2.1), 0.75, Math.cos(i * 1.7)).normalize(), x = RingPaths.side(axis), y = x.cross(axis);
			o.to(c.add(x.scale(Math.cos(a) * r)).add(y.scale(Math.sin(a) * r)), y.scale(Math.cos(a)).subtract(x.scale(Math.sin(a))), 0.3);
			return;
		}
		if (m.phase() == 3 && i >= 6) { // two in each wheel
			var lanes = m.court().getList("Lanes", Tag.TAG_COMPOUND);
			int n = 0;
			for (int q = lanes.size() - 1; q >= 0; q--) {
				CompoundTag l = lanes.getCompound(q);
				double in = now - l.getInt("T");
				if (in < TempleMaster.LANE_WARN + TempleMaster.LANE_ROLL && n++ == (i - 6) / 2) {
					o.race(wheel(l, in), RingPaths.side(TempleMaster.way(l)), TempleMaster.WHEEL_R, i % 2, 2, in - 8);
					return;
				}
			}
		}
		if (m.phase() == 5 && i < 8 && t > 0) { // the storm
			o.race(mid.add(0, 1.6, 0), UP, m.storm(now), i, 8, t);
			return;
		}
		if (whipping(m) && i < 5) {
			double a = m.anim() == ShangAnim.WHIP ? age + TempleMaster.WHIP_WARN : age, f = 1 - i / 4.0 * 0.9;
			Vec3 at = whipAt(m, a, f, partial);
			o.to(at, whipAt(m, a, Math.min(1.05, f + 0.05), partial).subtract(at), i == 0 ? 0.36 : 0.27);
			o.hard = a > 9;
			return;
		}
		if (m.anim() == ShangAnim.SHIELD && (m.phase() != 5 || i >= 8)) { // the ring shield before him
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
		if (m.phase() == 2 && t > 0) { // a pillar is lifted, or made to fall
			int n = 0;
			for (String list : new String[] { "Falls", "Rises" }) {
				for (Tag q : m.court().getList(list, Tag.TAG_COMPOUND)) {
					CompoundTag l = (CompoundTag) q;
					double in = now - l.getInt("T");
					boolean falls = list.equals("Falls");
					if (in >= 0 && in < (falls ? TempleMaster.TOPPLE_WARN : 2 * l.getFloat("V")) && n++ == i) {
						o.race(TempleMaster.at(l).add(0, falls ? l.getFloat("V") * 0.7 : in / 2, 0), UP, PILLAR_RING, 0, 1, in);
						return;
					}
				}
			}
		}
		if (m.phase() == 4 && t > 0) { // four carry the middle, one each of the others
			int piece = i < 4 ? 0 : i - 3;
			if (piece < MasterArena.COUNT && (m.alive() >> piece & 1) != 0) {
				o.race(belt(mid, piece), UP, MasterArena.radius(piece) + 0.7, piece == 0 ? i : 0, MasterArena.carriers(piece), t + piece * 5);
				return;
			}
		}
		o.to(hand(m, right, partial), UP, 0.16);
		o.arm = true;
		o.right = right;
		o.y = RingFlight.SLOT[i % RingsState.PER_ARM];
	}

	private static final double PILLAR_RING = 2.5;

	/** The energy ring that carries piece {@code i} is round its waist. */
	private static Vec3 belt(Vec3 mid, int i) {
		return MasterArena.piece(mid, i).add(0, -1.9, 0);
	}

	private static Vec3 wheel(CompoundTag l, double in) {
		return TempleMaster.at(l).add(TempleMaster.way(l).scale(Mth.clamp((in - TempleMaster.LANE_WARN) / TempleMaster.LANE_ROLL, 0, 1) * TempleMaster.LANE)).add(0, TempleMaster.WHEEL_R, 0);
	}

	/** Which ring he is shooting, or -1. */
	private static int shot(TempleMaster m) {
		boolean r = m.anim() == ShangAnim.SHOOT_R, l = m.anim() == ShangAnim.SHOOT_L;
		if (!r && !l || age(m) < 2 || age(m) >= 2 + TempleMaster.SHOT_FLY + TempleMaster.SHOT_BACK) {
			return -1;
		}
		return m.phase() == 5 ? r ? 8 : 9 : r ? 0 : 5;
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
		java.util.List<RingHome> flying = new java.util.ArrayList<>(RingsState.COUNT);
		for (int i = 0; i < RingsState.COUNT; i++) {
			goal(m, i, now, partial, o);
			if (first || k.at[i] == null) { // from their pedestal, one after the other
				BlockPos b = m.pedestal();
				k.at[i] = m.since(now) < 40 && !b.equals(BlockPos.ZERO) ? Vec3.atBottomCenterOf(b).add(0, 1.3 + 0.1 * i, 0) : o.at;
				k.axis[i] = UP;
				k.speed[i] = Vec3.ZERO;
				k.r[i] = 0.17f;
				k.left[i] = clock + i * 1.6;
				k.trail[i] = new Vec3[TRAIL];
			}
			if (k.arm[i] && o.arm && k.right[i] == o.right) { // it slides down to its place and sits
				k.off[i] = 0;
				k.y[i] += (o.y - k.y[i]) * (float) (1 - Math.exp(-dt * 0.62));
				k.at[i] = along(m, o.right, k.y[i], partial);
				if (!k.seated[i] && Math.abs(k.y[i] - o.y) < 0.35f) {
					k.seated[i] = true;
					k.left[i] = clock;
					RingSparks.clink(k.at[i], UP, false, ink());
				}
				continue;
			}
			if (k.arm[i]) { // up the forearm and off over the hand
				k.off[i] += (float) dt * 1.9f;
				k.y[i] += k.off[i] * (float) dt;
				k.at[i] = along(m, k.right[i], Math.min(k.y[i], RingFlight.OFF_HAND), partial);
				if (k.y[i] < RingFlight.OFF_HAND) {
					continue;
				}
				k.arm[i] = false;
				k.axis[i] = k.at[i].subtract(along(m, k.right[i], 6, partial)).normalize();
				k.speed[i] = k.axis[i].scale(0.7);
				k.r[i] = 0.2f;
				k.off[i] = 0;
				java.util.Arrays.fill(k.trail[i], null);
				k.left[i] = clock - 100;
			}
			if (clock < k.left[i]) {
				continue;
			}
			if (o.arm) {
				RingHome.Arm arm = homeArm(m, o.right, partial);
				if (k.home[i] == null || k.right[i] != o.right) {
					java.util.List<Vec3> way = RingWay.find(m.level(), m, k.at[i], arm.gate().add(arm.axis()), 500);
					RingHome old = k.home[i];
					k.home[i] = new RingHome(RingHome.Sight.of(m.level(), m), i, k.at[i], k.speed[i], way == null ? java.util.List.of() : way, 1).to(o.right)
							.was(old != null ? old.rot : RingMesh.along(k.axis[i]), k.r[i], k.r[i] * RingHome.BAND);
					k.right[i] = o.right;
				}
				flying.add(k.home[i]);
				continue;
			}
			k.home[i] = null;
			if (o.round != null) {
				Vec3 in = o.join(k.at[i]);
				if (k.at[i].distanceTo(in) > 0.7) { // on its way there
					o.at = in;
					o.hard = false;
				}
			}
			boolean racing = o.round != null && o.hard;
			double far = k.at[i].distanceTo(o.at), f = 1 - Math.exp(-dt * (o.hard ? 0.9 : 0.3)), step = Math.min(far, Math.max(far * f, dt * 0.35));
			if (racing || o.hard && far < 1.2) {
				step = far;
			}
			Vec3 to = far < 1.0e-4 ? o.at : k.at[i].add(o.at.subtract(k.at[i]).scale(step / far));
			if (!o.hard && far > 4) {
				to = to.add(0, 0.12 * dt, 0); // a little over the heads
			}
			if (dt > 0.01) {
				Vec3 v = to.subtract(k.at[i]).scale(1 / dt);
				k.speed[i] = v.lengthSqr() > 4 ? v.normalize().scale(2) : v;
			}
			k.at[i] = to;
			k.axis[i] = k.axis[i].lerp(o.axis.dot(k.axis[i]) < 0 ? o.axis.scale(-1) : o.axis, Math.min(1, f * 1.4)).normalize();
			k.r[i] = (float) Mth.lerp(Math.min(1, f * 1.2), k.r[i], o.r);
			if (beat != was) {
				System.arraycopy(k.trail[i], 0, k.trail[i], 1, TRAIL - 1);
				k.trail[i][0] = racing ? null : k.at[i]; // (their trail is the band)
			}
		}
		// those that come home fly together: none ever inside another
		k.flock.step(clock, homeArm(m, true, partial), homeArm(m, false, partial), flying);
		for (RingHome f : flying) {
			int i = f.ring;
			if (f.onArm()) {
				k.arm[i] = true;
				k.at[i] = along(m, k.right[i], RingFlight.OFF_HAND, partial);
				k.y[i] = RingFlight.OFF_HAND;
				k.seated[i] = false;
				k.home[i] = null;
				continue;
			}
			Vector3f hole = f.rot.transform(new Vector3f(0, 1, 0));
			k.speed[i] = dt > 0.01 ? f.pos.subtract(k.at[i]).scale(1 / dt) : k.speed[i];
			k.at[i] = f.pos;
			k.axis[i] = new Vec3(hole.x, hole.y, hole.z);
			k.r[i] = f.r;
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
		p.at(at, k.axis[i], r).spin(time * 0.16 + i);
		if (k.home[i] != null) {
			p.rot.set(k.home[i].rot);
		}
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
		for (Tag q : m.court().getList("Lanes", Tag.TAG_COMPOUND)) { // the wheels themselves
			CompoundTag t = (CompoundTag) q;
			double in = now - t.getInt("T"), left = TempleMaster.LANE_WARN + TempleMaster.LANE_ROLL - in;
			if (in > 8 && left > 0) {
				Vec3 c = wheel(t, in), side = RingPaths.side(TempleMaster.way(t));
				float shut = EnergyRing.closed(in - 8, left * 2);
				RingBand.draw(g, ink, c, side, TempleMaster.WHEEL_R, 0.16, 2, in - 8, 1, 0, shut, 1);
				RingBand.draw(g, ink, c, side, TempleMaster.WHEEL_R * 0.72, 0.07, 2, in - 8, -1, 1, shut, 0.5f);
			}
		}
		for (Tag q : m.court().getList("Falls", Tag.TAG_COMPOUND)) { // where a pillar will lie
			CompoundTag t = (CompoundTag) q;
			double in = now - t.getInt("T"), all = TempleMaster.TOPPLE_WARN + TempleMaster.TOPPLE_FALL;
			if (in < 0 || in > all) {
				continue;
			}
			Vec3 way = new Vec3(t.getFloat("U"), 0, t.getFloat("W")), a = TempleMaster.at(t).add(0, 0.05, 0), b = a.add(way.scale(t.getFloat("V") * Mth.clamp(in / 8, 0, 1))), side = way.cross(UP).scale(1.55);
			float on = (float) Mth.clamp(in / 5, 0, 1), k = (float) (in / all);
			flat(g, a, b, 1.55f, ink.at(0.35f, on * (0.14f + 0.3f * k)), ink.at(0.35f, on * (0.14f + 0.3f * k)));
			flat(g, a, a.add(b.subtract(a).scale(k)), 1.55f, ink.at(0.6f, 0.22f * on), ink.at(0.6f, 0.22f * on));
			for (int e = -1; e <= 1; e += 2) {
				flat(g, a.add(side.scale(e)), b.add(side.scale(e)), 0.06f, ink.at(0.8f, 0.9f * on), ink.at(0.8f, 0.9f * on));
			}
			flat(g, b.add(side), b.subtract(side), 0.06f, ink.at(0.8f, 0.9f * on), ink.at(0.8f, 0.9f * on));
			if (in < TempleMaster.TOPPLE_WARN) {
				RingBand.draw(g, ink, a.add(0, t.getFloat("V") * 0.7, 0), UP, PILLAR_RING, 0.22, 1, in, 1, 0, EnergyRing.closed(in, TempleMaster.TOPPLE_WARN - in), 1);
			}
		}
		for (Tag q : m.court().getList("Rises", Tag.TAG_COMPOUND)) {
			CompoundTag t = (CompoundTag) q;
			double in = now - t.getInt("T"), all = 2 * t.getFloat("V") + 8;
			if (in >= 0 && in < all) {
				RingBand.draw(g, ink, TempleMaster.at(t).add(0, Math.min(in / 2, t.getFloat("V")), 0), UP, PILLAR_RING, 0.22, 1, in, 1, 0, EnergyRing.closed(in, all - in), 1);
			}
		}
		for (Tag q : m.court().getList("Rocks", Tag.TAG_COMPOUND)) {
			CompoundTag t = (CompoundTag) q;
			double in = now - t.getInt("T"), all = TempleMaster.ROCK_LIFT + TempleMaster.ROCK_FLY;
			if (in >= 0 && in < all) {
				Vec3 c = TempleMaster.at(t).add(TempleMaster.way(t)).add(0, 0.05, 0);
				hoop(g, c, 2.6, 0.05f, 0.75f, 0.9f);
				hoop(g, c, 2.6 * (1 - in / all), 0.09f, 0.95f, 0.9f);
				RingFire.disc(g, c, new Vector3f(1, 0, 0), new Vector3f(0, 0, 1), 2.6f, ink.at(0.4f, 0.12f + 0.3f * (float) (in / all)), ink.at(0.3f, 0.1f));
				RingBand.draw(g, ink, TempleMaster.rock(t, in), new Vec3(0.25, 1, 0.1), 1.75, 0.13, 1, in, 1, t.getInt("T"), EnergyRing.closed(in + 3), 0.95f);
			}
		}
		for (Tag q : m.court().getList("Waves", Tag.TAG_COMPOUND)) {
			CompoundTag t = (CompoundTag) q;
			double in = now - t.getInt("T"), left = TempleMaster.WAVE_TICKS - in;
			if (in > 0.5 && left > 0) {
				RingBand.draw(g, ink, TempleMaster.at(t).add(0, 0.28, 0), UP, in * TempleMaster.WAVE_SPEED, 0.26, 3, in + 9, 1, 0, 1, (float) Math.min(1, left / 6));
				hoop(g, TempleMaster.at(t).add(0, 0.05, 0), in * TempleMaster.WAVE_SPEED, 0.12f, 0.6f, (float) Math.min(1, left / 6) * 0.6f);
			}
		}
		for (Tag q : m.court().getList("Smash", Tag.TAG_COMPOUND)) {
			CompoundTag t = (CompoundTag) q;
			double in = now - t.getInt("T"), k = in / TempleMaster.SMASH_WARN, r = t.getFloat("V");
			if (in < 0 || k >= 1) {
				continue;
			}
			Vec3 c = TempleMaster.at(t).add(0, 0.06, 0);
			hoop(g, c, r * k, 0.14f, 0.95f, 0.9f);
			for (int j = 0; j < 9; j++) { // cracks of light running outwards
				double a = j * Math.PI * 2 / 9 + RingFire.hash(j, t.getInt("T")) * 0.5;
				Vec3 way = new Vec3(Math.cos(a), 0, Math.sin(a)), side = way.cross(UP), last = c;
				for (int e = 1; e <= 6; e++) {
					double d = r * e / 6 * Math.min(1, k * 1.5);
					Vec3 p = c.add(way.scale(d)).add(side.scale((RingFire.hash(j * 7 + e, 3) - 0.5) * 1.5));
					flat(g, last, p, 0.08f + 0.05f * (float) k, ink.at(0.85f, 0.9f), ink.at(0.85f, 0.9f));
					last = p;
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

	private static final BlockState BRICK = Blocks.STONE_BRICKS.defaultBlockState(), MOSS = Blocks.MOSSY_STONE_BRICKS.defaultBlockState(), CORE = Blocks.RED_NETHER_BRICKS.defaultBlockState(),
			GRASS = Blocks.GRASS_BLOCK.defaultBlockState(), DIRT = Blocks.DIRT.defaultBlockState(), ROCK = Blocks.STONE.defaultBlockState();

	/** What he has torn out: pillars that lean and fall, stones in the air. */
	private static void stone(TempleMaster m, double now, PoseStack pose, MultiBufferSource buffers, RingFire.Brush g) {
		for (Tag q : m.court().getList("Falls", Tag.TAG_COMPOUND)) {
			CompoundTag t = (CompoundTag) q;
			double in = now - t.getInt("T") - TempleMaster.TOPPLE_WARN, k = in / TempleMaster.TOPPLE_FALL;
			if (in < 0 || k >= 1) {
				continue;
			}
			Vec3 foot = TempleMaster.at(t), way = TempleMaster.way(t);
			int tall = Math.round(t.getFloat("V")), light = LevelRenderer.getLightColor(m.level(), BlockPos.containing(foot.x, foot.y + 1, foot.z));
			double wx = way.x, wz = way.z;
			pose.pushPose();
			pose.translate(foot.x + wx * 1.5 - g.eye().x, foot.y - g.eye().y, foot.z + wz * 1.5 - g.eye().z);
			pose.mulPose(new org.joml.Quaternionf().rotateAxis((float) (k * k * Math.PI / 2), (float) wz, 0, (float) -wx)); // over its edge
			pose.translate(-wx * 1.5, 0, -wz * 1.5);
			for (int y = 0; y < tall; y++) {
				for (int x = -1; x <= 1; x++) {
					for (int z = -1; z <= 1; z++) {
						if (x == 0 && z == 0 && y > 0 && y < tall - 1) {
							continue;
						}
						pose.pushPose();
						pose.translate(x - 0.5, y, z - 0.5);
						Minecraft.getInstance().getBlockRenderer().renderSingleBlock(y == tall - 2 ? CORE : (x * 5 + y * 3 + z * 7 & 3) == 0 ? MOSS : BRICK, pose, buffers, light, OverlayTexture.NO_OVERLAY);
						pose.popPose();
					}
				}
			}
			pose.popPose();
		}
		for (Tag q : m.court().getList("Rocks", Tag.TAG_COMPOUND)) {
			CompoundTag t = (CompoundTag) q;
			double in = now - t.getInt("T");
			if (in < 0 || in >= TempleMaster.ROCK_LIFT + TempleMaster.ROCK_FLY) {
				continue;
			}
			Vec3 at = TempleMaster.rock(t, in);
			boolean earth = t.getInt("I") == 4;
			int light = LevelRenderer.getLightColor(m.level(), BlockPos.containing(at));
			float size = (float) Mth.clamp(0.4 + in / 8, 0.4, 1);
			pose.pushPose();
			pose.translate(at.x - g.eye().x, at.y - g.eye().y, at.z - g.eye().z);
			pose.mulPose(new org.joml.Quaternionf().rotateXYZ((float) (in * 0.13), (float) (in * 0.09), (float) (in * 0.05)));
			pose.scale(size, size, size);
			for (int c = 0; c < 8; c++) {
				pose.pushPose();
				pose.translate((c & 1) - 1, (c >> 1 & 1) - 1, (c >> 2) - 1);
				Minecraft.getInstance().getBlockRenderer().renderSingleBlock(earth ? (c >> 1 & 1) == 1 ? GRASS : c % 3 == 0 ? DIRT : ROCK : c % 3 == 0 ? MOSS : BRICK, pose, buffers, light, OverlayTexture.NO_OVERLAY);
				pose.popPose();
			}
			pose.popPose();
		}
	}

	/** Phase 4: what carries each piece, and the pads between them. */
	private static void earth(TempleMaster m, double now, RingFire.Brush g) {
		double t = m.since(now);
		Vec3 mid = m.middle();
		RingInk ink = ink();
		for (int i = 0; i < MasterArena.COUNT; i++) {
			if ((m.alive() >> i & 1) != 0) {
				RingBand.draw(g, ink, belt(mid, i), UP, MasterArena.radius(i) + 0.7, 0.3, MasterArena.carriers(i), t + i * 5, 1, 0, EnergyRing.closed(t + i * 5), 0.95f * breaking(m, i, now));
			}
		}
		for (MasterArena.Pad p : MasterArena.pads(mid, m.alive())) {
			Vec3 c = p.at().add(0, 0.12, 0), way = p.land().subtract(p.at()).multiply(1, 0, 1).normalize(), side = way.cross(UP);
			RingBand.draw(g, ink, c, UP, 1.0, 0.09, 2, now % 72000, 1, 0, 1, 0.9f);
			for (int j = 0; j < 3; j++) { // where it throws you
				double k = (j + now * 0.06) % 3 / 3;
				Vec3 a = c.add(way.scale(-0.7 + 1.6 * k)).add(0, 0.9 * k, 0);
				float on = (float) Math.sin(Math.PI * k);
				flat(g, a.subtract(way.scale(0.3)).add(side.scale(0.4)), a, 0.05f, ink.at(0.8f, 0.7f * on), ink.at(0.95f, 0.95f * on));
				flat(g, a.subtract(way.scale(0.3)).subtract(side.scale(0.4)), a, 0.05f, ink.at(0.8f, 0.7f * on), ink.at(0.95f, 0.95f * on));
			}
		}
	}

	/** 1, or flickering: piece {@code i} is about to break. */
	private static float breaking(TempleMaster m, int i, double now) {
		for (Tag q : m.court().getList("Smash", Tag.TAG_COMPOUND)) {
			CompoundTag t = (CompoundTag) q;
			double in = now - t.getInt("T");
			if (t.getInt("I") == i && in >= 0 && in <= TempleMaster.SMASH_WARN + 2) {
				return (float) (0.55 + 0.45 * Math.sin(in * (0.5 + in * 0.02)));
			}
		}
		return 1;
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
		for (int j = 0; j < 2; j++) {
			RingBand.draw(g, ink, mid.add(0, 1.6 + j * 1.3, 0), UP, wide, 0.3 - 0.12 * j, 8, t, j == 0 ? 1 : -1, 0, EnergyRing.closed(t), on * (1 - 0.35f * j));
		}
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
		return m.getPosition(partial).add(look.scale(m.isNoGravity() ? 1.0 : 0.75)).add(0, m.isNoGravity() ? 1.35 : 1.15, 0);
	}

	private static RingShape dragon(CompoundTag d) {
		return new RingShape(RingShape.DRAGON, d.getInt("T"), d.getInt("T") + 80L, TempleMaster.at(d), TempleMaster.way(d), -1, 22, 10);
	}

	private static void ball(TempleMaster m, double now, RingFire.Brush g, float partial) {
		if (palm(m)) { // the fist burns with all ten behind it
			float k = m.anim() == ShangAnim.PALM ? (float) Mth.clamp(1 - (age(m) - 4) / 6, 0, 1) : (float) Mth.clamp((age(m) - 8) / 12, 0, 1);
			if (k > 0) {
				Vec3 c = along(m, true, 11.5f, partial);
				RingFire.ball(g, ink(), c, 0.08f + 0.2f * k, k, 41);
				RingFire.pool(g, ink(), c, 1 + k, 0.7f * k);
			}
		}
		if (m.anim() == ShangAnim.BALL_HOLD) {
			float k = (float) Mth.clamp(age(m) / (TempleMaster.AIMED - TempleMaster.UP), 0, 1);
			Vec3 c = ballAt(m, partial);
			RingFire.ball(g, ink(), c, 0.2f + 0.65f * k, k, 41);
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
