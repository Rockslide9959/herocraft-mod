package com.projecthero.mod.client.shangchi;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.projecthero.mod.shangchi.RingConstructs;
import com.projecthero.mod.shangchi.ShangAnim;
import com.projecthero.mod.shangchi.ShangTable;
import com.projecthero.mod.shangchi.rings.Ring;
import com.projecthero.mod.shangchi.rings.RingPaths;
import com.projecthero.mod.shangchi.rings.RingShape;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** v0.18.11 Shang-Chi: where each ring belongs while it is out, for every move and construct ({@link RingFlight} takes it there). */
final class RingShapes {
	/** One ring's place: its middle, its turn (local Y = the hole), its radius and half its height in blocks. */
	static final class Place {
		Vec3 pos = Vec3.ZERO;
		final Quaternionf rot = new Quaternionf();
		float r = FLY, half = FLY * BAND;

		Place at(Vec3 p, Vec3 axis, float radius) {
			pos = p;
			rot.set(RingMesh.along(axis));
			r = radius;
			half = radius * BAND;
			return this;
		}

		Place spin(double angle) {
			rot.rotateY((float) angle);
			return this;
		}

		/** Leans the hoop by {@code tilt}, the lean going round with {@code angle}: a spinning ring that never sits still. */
		Place wobble(double angle, double tilt) {
			rot.rotateY((float) angle).rotateX((float) tilt).rotateY((float) (angle * 0.7));
			return this;
		}
	}

	static final float FLY = 0.30f, BAND = 0.20f;
	private static final Vec3 UP = new Vec3(0, 1, 0);

	private RingShapes() {
	}

	/** A ring on its own: shot, or hanging in the world. {@code age} in ticks since it left. */
	static void alone(Ring ring, int i, double age, Place out) {
		if (ring.mode() == Ring.SHOT) {
			double t = age / ring.ticks();
			Vec3 p = RingPaths.shot(ring.a(), ring.b(), ring.bend(), t);
			Vec3 d = RingPaths.shot(ring.a(), ring.b(), ring.bend(), Math.min(1, t) + 0.02).subtract(RingPaths.shot(ring.a(), ring.b(), ring.bend(), Math.min(1, t) - 0.02));
			out.at(p, d.lengthSqr() < 1.0e-8 ? ring.b().subtract(ring.a()).normalize() : d.normalize(), 0.33f).wobble(age * 0.9 + i, 0.42);
		} else {
			double settle = Math.exp(-age * 0.25) * Math.sin(age * 0.9) * 0.12;
			out.at(ring.b().add(0, settle, 0), ring.a(), ring.bend()).spin(age * 0.09 + i);
			out.half = Math.min(0.09f, ring.bend() * 0.2f);
		}
	}

	/** Ring {@code idx} of {@code sh}; {@code age} ticks since the shape began (this client's clock). */
	static void place(Player p, RingFlight.Track tr, RingShape sh, int idx, double age, float partial, Place out) {
		int n = Math.max(1, sh.n());
		Vec3 feet = p.getPosition(partial), look = p.getViewVector(partial);
		Vec3 flat = Vec3.directionFromRotation(0, p.getViewYRot(partial)), side = RingPaths.side(flat);
		double time = age;
		switch (sh.kind()) {
			case RingShape.SWING, RingShape.PULL, RingShape.REEL -> {
				Vec3 hand = tr.hand(p, true, partial), hook = hook(sh, age, hand, partial);
				double f = n == 1 ? 1 : 1 - idx / (double) (n - 1) * 0.93;
				Vec3 at = chain(hand, hook, sh, age, f), next = chain(hand, hook, sh, age, Math.min(1.02, f + 0.03));
				Vec3 d = next.subtract(at);
				double len = hook.distanceTo(hand);
				out.at(at, d.lengthSqr() < 1.0e-8 ? UP : d.normalize(), idx == 0 ? 0.42f : (float) Mth.clamp(0.2 + len * 0.008, 0.22, 0.34));
				out.wobble(time * (idx == 0 ? 0.9 : 0.22) * (idx % 2 == 0 ? 1 : -1) + idx * 1.9, idx == 0 ? 0.25 : 0.6);
			}
			case RingShape.WHIP -> {
				double f = 1 - idx / (double) (n - 1) * 0.92;
				Vec3 at = whip(p, tr, flat, side, feet, age, f, partial);
				Vec3 d = whip(p, tr, flat, side, feet, age, Math.min(1.05, f + 0.05), partial).subtract(at);
				out.at(at, d.lengthSqr() < 1.0e-8 ? flat : d.normalize(), 0.24f + (idx == 0 ? 0.1f : 0f)).wobble(time * 0.5 + idx * 2, 0.55);
			}
			case RingShape.CHARGE -> {
				orbit(p, idx, n, age, 0, partial, out);
			}
			case RingShape.SHIELD -> {
				Vec3 eye = feet.add(0, p.getEyeHeight() - 0.42, 0);
				Vec3 mid = eye.add(look.scale(1.25));
				Vec3 s = RingPaths.side(look), u = s.cross(look);
				boolean core = idx < 3;
				double a = core ? idx * Math.PI * 2 / 3 - time * 0.55 : (idx - 3) * Math.PI * 2 / Math.max(1, n - 3) + time * 0.4, r = core ? 0.26 : 0.72;
				out.at(mid.add(s.scale(Math.cos(a) * r)).add(u.scale(Math.sin(a) * r)), look, core ? 0.26f : 0.34f).spin(time * 0.5);
			}
			case RingShape.STILTS -> {
				boolean right = idx % 2 == 0;
				int k = idx / 2; // 0 = the one on the ground
				Vec3 foot = tr.shoe(p, right, partial), ground = tr.stilt(p, right, partial);
				Vec3 d = foot.subtract(ground);
				double f = k == 0 ? 0.015 : (k + 0.0) / 4.0;
				out.at(ground.add(d.scale(f)), k == 0 || d.lengthSqr() < 0.01 ? UP : d.normalize(), 0.24f + (4 - k) * 0.035f + (k == 0 ? 0.08f : 0f));
				out.spin(time * (k % 2 == 0 ? 0.11 : -0.11) + idx);
			}
			case RingShape.PLATFORM -> {
				int row = idx < 3 ? 0 : idx < 7 ? 1 : 2, col = row == 0 ? idx : row == 1 ? idx - 3 : idx - 7;
				double x = (col - (row == 1 ? 1.5 : 1.0)) * 0.62, z = (row - 1) * 0.55;
				double bob = Math.sin(time * 0.11 + idx * 1.3) * 0.02;
				out.at(feet.add(flat.scale(z)).add(side.scale(x)).add(0, -0.07 + bob, 0), new Vec3(Math.sin(time * 0.07 + idx) * 0.05, 1, Math.cos(time * 0.06 + idx * 2) * 0.05).normalize(),
						0.40f).spin(time * (idx % 2 == 0 ? 0.06 : -0.06));
			}
			case RingShape.CAGE -> {
				double close = Mth.clamp((age - 3) / 5, 0, 1);
				float r = (float) (sh.val() * Mth.lerp(close * close * (3 - 2 * close), 1.9, 1.0));
				double turn = time * 0.05;
				if (idx < 5) { // hoops standing up, all through the poles
					double a = idx * Math.PI / 5 + turn;
					out.at(sh.a(), new Vec3(Math.cos(a), 0, Math.sin(a)), r);
				} else { // and lying round it
					double lat = (idx - 7) * 0.42;
					out.at(sh.a().add(0, Math.sin(lat) * r, 0), UP, (float) (Math.cos(lat) * r) + 0.02f).spin(-turn * 2);
				}
				out.half = 0.055f;
			}
			case RingShape.GIANT -> {
				Vec3 mid = tr.moving(sh, partial), dir = sh.b(), axle = RingPaths.side(dir);
				double grow = Mth.clamp(age / 8, 0, 1);
				float r = (float) (RingConstructs.GIANT_RADIUS * (0.3 + 0.7 * grow) * (1 - Math.abs(idx - 4.5) * 0.012));
				out.at(mid.add(axle.scale((idx - 4.5) * 0.115)), axle, r - 0.1f).spin(-tr.rolled / RingConstructs.GIANT_RADIUS);
				out.half = 0.058f;
			}
			case RingShape.SAW -> {
				Vec3 mid = tr.moving(sh, partial);
				Vec3 d = sh.b(), up = new Vec3(0.12, 1, 0.08).add(d.scale(-0.25)).normalize();
				Quaternionf q = RingMesh.along(up).rotateY((float) (time * 1.15));
				boolean core = idx >= 7;
				double a = core ? 0 : idx * Math.PI * 2 / 7, r = core ? 0 : 0.72;
				Vector3f o = q.transform(new Vector3f((float) (Math.cos(a) * r), core ? 0 : (idx % 2) * 0.03f, (float) (Math.sin(a) * r)));
				out.pos = mid.add(o.x, o.y, o.z);
				out.rot.set(q);
				out.r = core ? 0.24f + (idx - 7) * 0.2f : 0.40f;
				out.half = 0.04f;
			}
			case RingShape.DRAGON -> {
				double start = sh.val();
				if (age < start) { // they circle up round him, then gather in front of his hands
					double k = age / start, a = idx * Math.PI * 2 / n + time * 0.38, r = Mth.lerp(k, 1.5, 0.75);
					Vec3 mid = feet.add(0, 0.3 + 3.4 * Math.min(1, k * 1.25), 0).add(sh.b().scale(Math.max(0, k - 0.6) * 3));
					out.at(mid.add(Math.cos(a) * r, Math.sin(a) * 0.35, Math.sin(a) * r), new Vec3(-Math.sin(a), 0.2, Math.cos(a)).normalize(), 0.3f).wobble(time * 0.6, 0.3);
				} else {
					double s = 1.4 + idx * 1.25;
					Vec3 at = DragonBody.point(sh, age - start, s, partial), d = DragonBody.point(sh, age - start, s - 0.2, partial).subtract(at);
					out.at(at, d.lengthSqr() < 1.0e-8 ? sh.b() : d.normalize(), DragonBody.girth(s) + 0.12f).spin(time * 0.25 * (idx % 2 == 0 ? 1 : -1));
				}
			}
			default -> out.at(feet.add(0, 1, 0), UP, FLY);
		}
	}

	/** Where the energy ball hangs while he gathers it: before his chest; in his own eyes lower and further off, so he can see past it. */
	static Vec3 ball(Player p, float partial) {
		Minecraft mc = Minecraft.getInstance();
		if (p == mc.player && mc.options.getCameraType().isFirstPerson()) {
			Vec3 look = p.getViewVector(partial), side = RingPaths.side(look);
			return p.getEyePosition(partial).add(look.scale(1.75)).add(side.cross(look).scale(-0.62));
		}
		return p.getPosition(partial).add(0, 1.12, 0).add(Vec3.directionFromRotation(0, p.getViewYRot(partial)).scale(0.95));
	}

	static float ballSize(double age) {
		float k = (float) Mth.clamp(age / ShangTable.PALM_FULL, 0, 1), in = (float) Mth.clamp(age / 6, 0, 1);
		return in * (0.10f + 0.24f * (float) Math.sqrt(k));
	}

	/** The rings race round the ball, each on its own tilted way; {@code ago} ticks back for the bright line it draws. */
	static void orbit(Player p, int idx, int n, double age, double ago, float partial, Place out) {
		double t = Math.max(0, age - ago), full = ShangTable.PALM_FULL, sum = t < full ? t * t / (2 * full) : t - full / 2, k = Math.min(1, t / full);
		double a = idx * 2.399 + (idx % 2 == 0 ? 1 : -1) * (t * 0.30 + sum * 0.34), r = Mth.lerp(k, 1.15, 0.74) + 0.09 * (idx % 3 - 1);
		Vec3 axis = new Vec3(Math.sin(idx * 2.1 + t * 0.021), 0.75, Math.cos(idx * 1.7 - t * 0.017)).normalize(), x = RingPaths.side(axis), y = x.cross(axis);
		Vec3 at = ball(p, partial).add(x.scale(Math.cos(a) * r)).add(y.scale(Math.sin(a) * r)), way = y.scale(Math.cos(a)).subtract(x.scale(Math.sin(a)));
		out.at(at, way.normalize(), 0.19f).wobble(t * 0.7 + idx, 0.3);
	}

	/** The chain's far end: flying out for its first ticks, then on what it holds. */
	static Vec3 hook(RingShape sh, double age, Vec3 hand, float partial) {
		Vec3 to = sh.a();
		if (sh.kind() == RingShape.REEL && sh.ent() >= 0) {
			Entity e = Minecraft.getInstance().level == null ? null : Minecraft.getInstance().level.getEntity(sh.ent());
			if (e != null) {
				to = e.getPosition(partial).add(0, e.getBbHeight() * 0.55, 0);
			}
		}
		double t = sh.val() <= 0 ? 1 : Mth.clamp(age / sh.val(), 0, 1);
		return hand.lerp(to, 1 - Math.pow(1 - t, 1.4));
	}

	/** A point {@code f} of the way along a chain from his hand (0) to the hook (1): it whips out loose and snaps taut. */
	static Vec3 chain(Vec3 hand, Vec3 hook, RingShape sh, double age, double f) {
		Vec3 d = hook.subtract(hand);
		double len = d.length(), loose = Math.max(0, 1 - Math.max(0, age - sh.val()) / 5.0);
		double wave = loose * Math.min(1.1, len * 0.09) * Math.sin(f * Math.PI) * Math.sin(f * 9 - age * 1.5);
		Vec3 s = RingPaths.side(d), u = s.cross(d.normalize());
		double sag = Math.sin(f * Math.PI) * len * 0.012;
		return hand.add(d.scale(f)).add(s.scale(wave)).add(u.scale(wave * 0.6)).add(0, -sag, 0);
	}

	/** The whip: from his right hand, round the front from right to left, its tip trailing behind. */
	static Vec3 whip(Player p, RingFlight.Track tr, Vec3 flat, Vec3 side, Vec3 feet, double age, double f, float partial) {
		double t = age - f * f * 2.2;
		double sweep = Mth.clamp((t - 2.8) / 7.0, 0, 1);
		sweep = sweep * sweep * (3 - 2 * sweep);
		double yaw = Math.toRadians(Mth.lerp(sweep, 118, -108));
		double reach = ShangTable.WHIP_REACH * Mth.clamp(age / 5, 0.12, 1) * (1 - Mth.clamp((age - 13) / 5, 0, 1) * 0.85);
		Vec3 hand = tr.hand(p, true, partial), out = flat.scale(Math.cos(yaw)).add(side.scale(Math.sin(yaw)));
		double lift = Math.sin(f * Math.PI) * 0.5 * Math.cos(age * 0.5) - f * 0.35;
		return hand.add(out.scale(reach * f)).add(0, lift, 0);
	}
}
