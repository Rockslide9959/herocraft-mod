package com.projecthero.mod.client.shangchi;

import org.joml.Quaternionf;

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

	static final float FLY = com.projecthero.mod.shangchi.rings.RingHome.FLY, BAND = com.projecthero.mod.shangchi.rings.RingHome.BAND;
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
		if (RingLoops.place(p, tr, sh, idx, age, partial, out)) {
			return;
		}
		int n = Math.max(1, sh.n());
		Vec3 feet = p.getPosition(partial);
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
			case RingShape.SPIN -> { // five to each hand
				boolean right = idx % 2 == 0;
				double f = 1 - idx / 2 / 5.0 * 0.92;
				Vec3 at = storm(p, tr, right, age, f, partial), d = storm(p, tr, right, age, Math.min(1.05, f + 0.05), partial).subtract(at);
				out.at(at, d.lengthSqr() < 1.0e-8 ? flat : d.normalize(), idx < 2 ? 0.32f : 0.24f).wobble(time * 0.5 + idx * 2, 0.5);
			}
			case RingShape.SKY -> { // round his fists, up into the sky, and from there they race off along paths of their own (SkyRings)
				double low = com.projecthero.mod.shangchi.RingSky.THROW, k = Mth.clamp((age - low) / (com.projecthero.mod.shangchi.RingSky.GROW - low), 0, 1), a = idx * Math.PI * 2 / n + (idx % 2 == 0 ? 1 : -1) * age * 0.12 * (1 - k);
				Vec3 near = feet.add(Math.cos(a) * 1.15, 0.9 + 0.12 * (idx / 2), Math.sin(a) * 1.15), far = RingPaths.sky(sh.a(), idx);
				out.at(near.lerp(far, k * (0.35 + 0.65 * k)), UP, k >= 1 ? 0 : 0.36f).wobble(time * 0.8 + idx, 0.2 * (1 - k));
			}
			case RingShape.FAN -> {
				Vec3 look = p.getViewVector(partial);
				out.at(RingPaths.fan(feet, p.getViewYRot(partial), idx, n, age), look, 0.27f).spin(time * 0.3 + idx).wobble(time * 0.4 + idx, 0.12);
			}
			case RingShape.BEAMS -> { // five before each fist, smaller towards the mouth
				boolean right = idx % 2 == 0;
				int k = idx / 2;
				Vec3 look = p.getViewVector(partial), hand = tr.hand(p, right, partial);
				double shake = age > sh.val() ? 0.012 * Math.sin(age * 2.7 + idx) : 0;
				out.at(hand.add(look.scale(0.22 + k * 0.24 * Mth.clamp(age / 7, 0.3, 1))).add(side.scale(shake)), look, (0.30f - k * 0.03f) * tr.zoom).spin(time * (k % 2 == 0 ? 0.5 : -0.5) + idx);
			}
			case RingShape.LEG -> { // up and down his right shin
				float y = 11.6f - idx * 0.62f;
				Vec3 at = tr.leg(p, true, y, partial), d = tr.leg(p, true, y + 1, partial).subtract(at);
				out.at(at, d.lengthSqr() < 1.0e-8 ? UP : d.normalize(), 0.205f * tr.footZoom).spin(time * 0.4 * (idx % 2 == 0 ? 1 : -1));
				out.half = 0.028f * tr.footZoom;
			}
			case RingShape.LODGE -> {
				Entity e = Minecraft.getInstance().level == null ? null : Minecraft.getInstance().level.getEntity(sh.ent());
				double wide = e == null ? 0.3 : e.getBbWidth() * 0.5, tall = e == null ? 1 : e.getBbHeight();
				Vec3 mid = e == null ? sh.a() : e.getPosition(partial).add(0, tall * 0.5, 0);
				double a = idx * Math.PI * 2 / n + 0.4, end = sh.until() - sh.at() - 4, pull = smooth((age - end) / 3) * 0.35;
				Vec3 dir = new Vec3(Math.cos(a), 0, Math.sin(a));
				Vec3 at = mid.add(dir.scale(wide * 0.9 + pull)).add(0, (idx % 3 - 1) * tall * 0.24, 0);
				double k = sh.val() <= 0 ? 1 : Mth.clamp(age / sh.val(), 0, 1);
				if (k < 1) {
					at = tr.hand(p, idx % 2 == 0, partial).lerp(at, k).add(side.scale((idx - 2) * 0.35 * Math.sin(Math.PI * k)));
				}
				double shiver = k < 1 ? 0 : 0.05 * Math.sin(age * 3 + idx * 2);
				out.at(at, dir, 0.27f).wobble(k < 1 ? age * 0.9 : idx, 0.25 + shiver);
			}
			case RingShape.CANNON -> { // one behind the other: the barrel
				Vec3 look = p.getViewVector(partial);
				double kick = sh.val() > 0 ? Math.max(0, 1 - Math.max(0, p.level().getGameTime() + partial - (sh.until() - 40)) / 6) * 0.5 : 0;
				float r = 0.36f - 0.012f * idx;
				out.at(barrel(p, partial).add(look.scale(0.75 + idx * 0.235 * smooth(age / 8) - kick)), look, r).spin(time * (idx % 2 == 0 ? 0.16 : -0.16) + idx);
			}
			case RingShape.SENTRIES -> {
				double shot = age - sh.val();
				Vec3 at = RingPaths.sentry(feet, idx, n, age), axis = at.subtract(feet.add(0, 1.6, 0)).normalize();
				if (idx == (int) sh.b().x && sh.val() > 0 && shot < 8) { // it faces what it shoots at, and kicks back
					Vec3 d = sh.a().subtract(at).normalize();
					axis = d;
					at = at.subtract(d.scale(0.25 * Math.max(0, 1 - Math.max(0, shot) / 6)));
				}
				out.at(at, axis, 0.27f).spin(time * 0.3 + idx);
			}
			case RingShape.STILTS -> {
				boolean right = idx % 2 == 0;
				int k = idx / 2; // 0 = the one on the ground
				Vec3 foot = tr.shoe(p, right, partial), ground = tr.stilt(p, right, partial);
				Vec3 d = foot.subtract(ground);
				double f = k == 0 ? 0.015 : Math.min(1, k / Math.max(1, tr.stilts.per(partial) - 1));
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
			case RingShape.DRAGON -> { // they circle up round him, then gather in front of his hands (and then: RingLoops)
				double k = age / sh.val(), a = idx * Math.PI * 2 / n + time * 0.38, r = Mth.lerp(k, 1.5, 0.75);
				Vec3 mid = feet.add(0, 0.3 + 3.4 * Math.min(1, k * 1.25), 0).add(sh.b().scale(Math.max(0, k - 0.6) * 3));
				out.at(mid.add(Math.cos(a) * r, Math.sin(a) * 0.35, Math.sin(a) * r), new Vec3(-Math.sin(a), 0.2, Math.cos(a)).normalize(), 0.3f).wobble(time * 0.6, 0.3);
			}
			default -> out.at(feet.add(0, 1, 0), UP, FLY);
		}
	}

	private static double smooth(double k) {
		k = Mth.clamp(k, 0, 1);
		return k * k * (3 - 2 * k);
	}

	/** Where the energy gathers: at the fist all ten rings point to. */
	static Vec3 ball(Player p, float partial) {
		RingFlight.Track t = RingFlight.track(p);
		return t.onArm(p, true, 12, partial).add(t.armAxis(p, true, partial).scale(0.16));
	}

	/** Behind the cannon's barrel: under his eyes, a little lower in his own view so that he sees past it. */
	static Vec3 barrel(Player p, float partial) {
		Minecraft mc = Minecraft.getInstance();
		boolean own = p == mc.player && mc.options.getCameraType().isFirstPerson();
		Vec3 look = p.getViewVector(partial), up = RingPaths.side(look).cross(look);
		return p.getEyePosition(partial).add(up.scale(own ? -0.62 : -0.42));
	}

	/** One of the two whips of the storm, {@code f} of the way out: straight from the hand, then lagging behind round him. */
	static Vec3 storm(Player p, RingFlight.Track tr, boolean right, double age, double f, float partial) {
		Vec3 mid = p.getPosition(partial).add(0, 1.15, 0), hand = tr.hand(p, right, partial);
		double yaw = p.getViewYRot(partial) + RingPaths.spun(age) + (right ? 90 : -90) - f * f * 62;
		double reach = ShangTable.SPIN_REACH * (0.25 + 0.75 * smooth(age / 7));
		Vec3 out = mid.add(Vec3.directionFromRotation(0, (float) yaw).scale(reach * (0.12 + 0.88 * f))).add(0, Math.sin(f * 5 - age * 0.6) * 0.14 * f - 0.15 * f, 0);
		return hand.lerp(out, smooth(f * 2.6));
	}

	static float ballSize(double age) {
		float k = (float) Mth.clamp(age / ShangTable.PALM_FULL, 0, 1), in = (float) Mth.clamp(age / 6, 0, 1);
		return in * (0.07f + 0.13f * (float) Math.sqrt(k));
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
