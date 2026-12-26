package com.projecthero.mod.client.shangchi;

import static com.projecthero.mod.client.shangchi.Stage.lerp;
import static com.projecthero.mod.client.shangchi.Stage.seg;
import static com.projecthero.mod.client.shangchi.Stage.smooth;
import static com.projecthero.mod.client.shangchi.Stage.v;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;

/** v0.18.11 Shang-Chi, cutscene 1: the rings leave their pedestal for his arms, he comes down into the circle, and they bow to each other. */
final class SceneOpening implements MasterScene {
	private static final double CALL = 1.7, OUT = 4.15, END = 10.4, FLARE = 9.15;
	private static final Vec3 PED = v(0, 2, 18), DAIS = v(0, 1, 19.8);
	private static final Mime FOLDED = Mime.REST.ra(-0.35, -0.75, 0.8).la(0.35, -0.75, 0.8).legs(0.08, -1, 0).head(-0.1, 0, 0),
			OPEN = Mime.REST.ra(0.35, 0.02, 1).la(-0.35, 0.02, 1).legs(0.2, -1, 0.1),
			SALUTE = Mime.REST.legs(0.12, -1, 0).ra(-0.42, -0.28, 1).la(0.42, -0.28, 1), BOW = SALUTE.bend(0.7).head(-0.25, 0, 0),
			READY = Mime.REST.twist(0.3).bend(0.1).ra(0.3, -0.25, 0.8).la(-0.35, 0.05, 1).rl(0.45, -1, -0.5).ll(-0.35, -1, 0.55),
			GUARD = Mime.REST.twist(-0.25).bend(0.08).ra(0.3, 0, 1).la(-0.3, -0.2, 0.9).legs(0.4, -1, -0.5);
	private static final Mime.Keys INSIDE = new Mime.Keys().at(0, FOLDED).at(1.2, FOLDED).at(CALL + 0.1, OPEN), COURT = new Mime.Keys().at(5.9, walk(0)).at(6.4, SALUTE).at(6.8, BOW)
			.at(7.4, BOW).at(7.9, SALUTE).at(8.45, READY);
	private static final Mime.Keys YOU = new Mime.Keys().at(6.5, Mime.REST).at(6.8, SALUTE).at(7.15, BOW.bend(0.8)).at(7.7, BOW.bend(0.8)).at(8.1, SALUTE).at(8.55, GUARD);

	private static Mime walk(double s) {
		return Mime.REST.ra(0.15, -1, -s * 0.5).la(-0.15, -1, s * 0.5).rl(0.06, -1, s * 0.5).ll(-0.06, -1, -s * 0.5);
	}

	private static double land(int i) {
		return CALL + 0.55 + i * 0.15;
	}

	@Override
	public double length() {
		return END;
	}

	@Override
	public Stage.Shot camera(Stage.Cast c, double t) {
		double[] hits = new double[33];
		for (int i = 0; i < 10; i++) {
			hits[i * 3] = land(i);
			hits[i * 3 + 1] = 0.14;
			hits[i * 3 + 2] = 0.16;
		}
		hits[30] = FLARE;
		hits[31] = 1.3;
		hits[32] = 0.6;
		Vec3 shake = Stage.shake(t, hits);
		if (t < 1.75) {
			double u = t / 1.75;
			return Stage.Shot.at(PED.add(-1 + 0.5 * u, 1.75, -1.65 + 0.2 * u), PED.add(0, 1.48, 0), 50, 0.03, shake);
		}
		if (t < OUT) {
			double u = seg(t, 1.75, OUT);
			return Stage.Shot.at(PED.add(2.3 - 0.4 * u, 1.05, -2.3), PED.add(0.05, 1, 1), 60, -0.04, shake);
		}
		if (t < 5.9) {
			double u = seg(t, OUT, 5.9);
			return Stage.Shot.at(v(-3.4 + u, 0.5 + 0.4 * u, -5), v(0.3, 1.7, 5), 58, 0, shake);
		}
		if (t < 8.25) {
			double a = 3.05 - 0.16 * seg(t, 5.9, 8.25);
			return Stage.Shot.at(v(Math.cos(a) * 6.2, 1.25, Math.sin(a) * 6.2), v(0, 1, 0), 52, 0, shake);
		}
		double u = seg(t, 8.25, END);
		return Stage.Shot.at(v(0.95, 1.55, -3.9 + 0.5 * u * u), v(-0.05, 1.25, 2.6), lerp(54, 47, u), 0.04, shake);
	}

	@Override
	public void draw(Stage s, Stage.Cast c) {
		double t = s.t;
		boolean inside = t < OUT;
		double mz = lerp(6.3, 2.6, smooth(OUT - 0.1, 5.9, t));
		Vec3 at = inside ? DAIS : v(0, 0, mz);
		Mime pose = inside ? INSIDE.get(t) : t < 5.9 ? walk(Math.sin((6.3 - mz) * 2.6) * (1 - smooth(5.6, 5.9, t))) : COURT.get(t);
		Mime.Rig m = new Mime.Rig(pose, at, 0, false);
		s.shadow(at, 0.5);
		s.figure(c.master(), m);
		s.armRings(m, i -> t >= land(i), t > FLARE ? 1 : inside ? 0.9 : 0.4, t > FLARE ? 1 : inside ? 0.5 : 0);
		for (int i = 0; i < 10; i++) {
			int n = i;
			double on = land(i);
			if (t < on) {
				double u = Mime.IO.applyAsDouble(seg(t, on - 0.5, on));
				Vec3 lie = v(0.2 * Math.sin(t + i), 1, 0.2 * Math.cos(t * 0.8 + i)), axis = lie.lerp(m.axis(i).scale(-1), u);
				s.ring(fly(m, i, t), axis, 0.17 + 0.008 * (i / 2), 0.25 + 0.75 * smooth(1, CALL, t), i, t * (0.8 + 6 * u));
				if (u > 0) {
					Vec3[] tail = new Vec3[10];
					for (int q = 0; q < tail.length; q++) {
						tail[q] = fly(m, n, t - q * 0.02);
					}
					s.ribbon(tail, q -> 0.07 * (1 - q), 0.5, q -> 0.9 * (1 - q), true);
				}
			} else if (t < on + 0.35) {
				double u = t - on;
				s.sparks(m.slot(i), u, 14, 4, 0.35, 0.01, 0, i);
				s.glow(m.slot(i), 0.45 * (1 - u * 2.8), 0.85, 0.8 * (1 - u * 2.8));
			}
		}
		if (t > FLARE) {
			double u = t - FLARE;
			s.shock(at.add(0, 0.08, 0), 0.4 + 11 * (1 - Math.exp(-3 * u)), 0.35, 1 - u);
			s.dust(at, u, 6, 0.4, 0.9, 40, 1.3, 0.5, 0xA79F92, 3);
			for (Vec3 h : new Vec3[] { m.rightHand(), m.leftHand() }) {
				s.glow(h, 0.5, 0.5, 0.6);
				s.sparks(h, u, 30, 8, 0.9, 0.03, 0, 3);
			}
		}
		if (!inside) {
			for (int i = 0; i < c.fighters().size(); i++) {
				Vec3 p = v(Stage.Cast.beside(i), 0, i == 0 ? -2.6 : -3.2);
				s.shadow(p, 0.5);
				s.figure(c.fighters().get(i), new Mime.Rig(YOU.get(t), p, Math.PI, false));
			}
		}
		for (int i = 0; i < 40; i++) { // petals outside, motes in the light of the hall
			double ph = Stage.hash(i, 41), a = Stage.hash(i, 42), b = Stage.hash(i, 43);
			if (inside) {
				double q = (t * 0.05 + ph) % 1;
				s.fleck(PED.add((a - 0.5) * 6, 2.6 - q * 2, (b - 0.5) * 5 + 0.3 * Stage.noise(t * 0.3 + 50, i)), 0.008, 0xFFD999, 0.6, 0xF000F0);
			} else {
				double q = (t * 0.09 + ph) % 1;
				Vec3 p = v((a - 0.5) * 22 + 2 * Stage.noise(t * 0.3 + 50, i), 6 - q * 6, (b - 0.3) * 18 + q * 2);
				s.fleck(p, 0.05, 0xF2A6C2, 0.95 * smooth(4.5, 7, p.distanceTo(s.eye)), s.lit(p));
			}
		}
	}

	/** Ring {@code i} on its way from the pedestal to his arm. */
	private static Vec3 fly(Mime.Rig m, int i, double q) {
		double a = q * 0.7 + i % 2 * Math.PI, u = Mime.IO.applyAsDouble(seg(q, land(i) - 0.5, land(i))), arc = Math.sin(u * Math.PI);
		Vec3 rest = PED.add(Math.cos(a) * 0.33, 0.25 + i / 2 * 0.19 + 1 + 0.04 * Math.sin(q * 1.2 + i), Math.sin(a) * 0.33);
		return rest.lerp(m.slot(i), u).add(arc * (i < 5 ? 0.5 : -0.5), arc * 0.45, 0);
	}

	@Override
	public double[][] impacts() {
		return new double[][] { { FLARE, BLACK, WHITE } };
	}

	@Override
	public double fade(double t) {
		return t < 0.5 ? t / 0.5 : t > END - 0.35 ? (END - t) / 0.35 : 1;
	}

	@Override
	public Line line() {
		return new Line("hud.projecthero.shang_chi.scene.1", 7.9, 8.15, 9.8, 10.05);
	}

	@Override
	public Cue[] cues() {
		Cue[] all = new Cue[14];
		for (int i = 0; i < 10; i++) {
			all[i] = new Cue(land(i), SoundEvents.AMETHYST_BLOCK_RESONATE, 0.9f, 0.7f + 0.09f * i);
		}
		all[10] = new Cue(CALL, SoundEvents.TRIDENT_RETURN, 0.6f, 0.7f);
		all[11] = new Cue(6.8, SoundEvents.BELL_BLOCK, 0.8f, 0.7f);
		all[12] = new Cue(FLARE, SoundEvents.CONDUIT_ACTIVATE, 1.2f, 1.1f);
		all[13] = new Cue(FLARE, SoundEvents.WIND_CHARGE_BURST.value(), 1.1f, 0.7f);
		return all;
	}
}
