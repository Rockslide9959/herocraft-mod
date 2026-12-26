package com.projecthero.mod.client.shangchi;

import static com.projecthero.mod.client.shangchi.Stage.lerp;
import static com.projecthero.mod.client.shangchi.Stage.seg;
import static com.projecthero.mod.client.shangchi.Stage.smooth;
import static com.projecthero.mod.client.shangchi.Stage.v;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.shangchi.RingColour;
import com.projecthero.mod.shangchi.rings.EnergyRing;
import com.projecthero.mod.shangchi.temple.MasterArena;

import net.minecraft.client.renderer.LightTexture;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** v0.18.11 Shang-Chi, cutscene 6: the rings change hands, he congratulates them and goes up in light; then they light up in their new colour ({@code extra}). */
final class SceneVictory implements MasterScene {
	private static final double GIVE = 5, LAST = 9, GONE0 = 11.6, GONE1 = 15, LIT = 16.6, END = 20.5, ROLL = GONE1 + .7;
	private static final int GOLD = 0xFFB040;
	private static final Vec3 PL = v(-1.35, 0, .4), MS = v(1.35, 0, -.1);
	private static final Mime STILL = Mime.REST.ra(.14, -1, .06).la(-.14, -1, .06).rl(.12, -1, 0).ll(-.12, -1, 0),
			BEATEN = Mime.REST.rl(.65, -1, -.5).ll(-.65, -1, .5).bend(1).ra(.2, -.54, .84).la(-.2, -.54, .84).head(.1, 0, 0),
			OFFER = Mime.REST.rl(.2, -1, .1).ll(-.2, -1, -.1).ra(.25, .02, 1).la(-.25, .02, 1).head(-.05, 0, 0),
			FIST = STILL.ra(-.42, -.28, 1).la(.42, -.28, 1).head(-.05, 0, 0), BOWED = FIST.bend(.62).head(-.35, 0, 0), EASY = Mime.REST.rl(.25, -1, -.2).ll(-.25, -1, .2),
			REACH = EASY.ra(.22, -.02, 1).la(-.22, -.02, 1), LOOK = EASY.ra(.12, .12, 1).la(-.12, .12, 1).head(-.2, 0, 0),
			RAISED = Mime.REST.rl(.45, -1, -.1).ll(-.45, -1, .1).bend(-.1).ra(.5, 1, .1).la(-.6, -.7, .1).head(.45, 0, 0);
	private static final Mime.Keys HIM = new Mime.Keys().at(0, BEATEN).at(1.3, BEATEN).at(2.9, STILL).at(4.6, STILL).at(GIVE + .3, OFFER).at(LAST, OFFER).at(LAST + .8, FIST).at(10.4, FIST).at(11, BOWED)
			.at(11.7, BOWED).at(12.6, STILL),
			YOU = new Mime.Keys().at(4.9, STILL).at(GIVE + .7, REACH).at(LAST + .3, REACH).at(LAST + 1, STILL).at(10.7, STILL).at(11.2, FIST).at(11.5, BOWED.bend(.4)).at(12.2, STILL).at(GONE1 + .4, STILL)
					.at(GONE1 + .9, LOOK).at(LIT - .25, LOOK).at(LIT, RAISED, Mime.IN);

	private static double landed(int i) {
		return GIVE + 1.15 + i * .29;
	}

	@Override
	public double length() {
		return END;
	}

	private static double gone(double t) {
		return seg(t, GONE0 + .8, GONE1);
	}

	@Override
	public Stage.Shot camera(Stage.Cast c, double t) {
		double[] hits = new double[33];
		for (int i = 0; i < 10; i++) {
			hits[i * 3] = landed(i);
			hits[i * 3 + 1] = .18;
			hits[i * 3 + 2] = .2;
		}
		hits[30] = LIT + .06;
		hits[31] = 1;
		hits[32] = .8;
		Vec3 shake = Stage.shake(t, hits);
		if (t < 2.7) {
			double u = t / 2.7;
			return Stage.Shot.at(v(-1.9 + .5 * u, .55, 4.4), v(.6, 1, 0), 50, -.03, shake);
		}
		if (t < GIVE) {
			return Stage.Shot.at(PL.add(-1.5, 1.95, 1.25 - .2 * seg(t, 2.7, GIVE)), MS.add(0, 1.35, 0), 46, 0, shake);
		}
		if (t < 6.9) {
			double u = seg(t, GIVE, 6.9);
			return Stage.Shot.at(v(2 - 7 * u, 4 - 1.2 * u, 8), v(0, .8, 0), 54, .03, shake);
		}
		if (t < LAST + .35) {
			return Stage.Shot.at(PL.add(1.3 - .15 * seg(t, 6.9, LAST + .35), 1.62, 1.55), PL.add(.62, 1.25, .05), 48, -.05, shake);
		}
		if (t < GONE0 + .5) {
			return Stage.Shot.at(PL.add(-1.25, 1.72, -.95), MS.add(0, 1.32, 0), lerp(44, 36, seg(t, LAST + .35, GONE0 + .5)), 0, shake);
		}
		if (t < GONE1 + .4) {
			double u = seg(t, GONE0 + .5, GONE1 + .4);
			return Stage.Shot.at(v(-3.8 + u, .7 + .5 * u, 3.6), v(.9, 1.35 + u, -.4), 54, 0, shake);
		}
		if (t < LIT + .75) {
			double u = seg(t, GONE1 + .4, LIT + .75);
			return Stage.Shot.at(PL.add(1.75 - .3 * u, 1.15, 1), PL.add(.28, 1.32, 0), 50, .04, shake);
		}
		double u = seg(t, LIT + .75, END), a = 1.05 - .5 * u, r = lerp(5, 46, u * u);
		return Stage.Shot.at(v(Math.cos(a) * r, 1.6 + 9 * u, Math.sin(a) * r), v(-1.3 * (1 - u), 1.6 - 2 * u, 0), 54, 0, shake);
	}

	@Override
	public void draw(Stage s, Stage.Cast c) {
		double t = s.t, gone = gone(t);
		RingInk blue = s.ink, mine = RingInk.of(c.extra());
		int roll = (int) (Mime.OUT.applyAsDouble(seg(t, ROLL, LIT)) * 9);
		RingInk ink = t < ROLL ? blue : t < LIT ? RingInk.of(RingColour.COLOURS[(roll * 5 + 2) % RingColour.COLOURS.length]) : mine;
		if (gone < 1) {
			s.gone = gone;
			s.figure(c.master(), new Mime.Rig(HIM.get(t), MS, Stage.facing(-1, .18), false));
			s.gone = 0;
			s.shadow(MS, .5 * (1 - gone));
		}
		if (gone > 0) {
			goes(s, t);
		}
		Mime.Rig p = null;
		for (int i = c.fighters().size() - 1; i >= 0; i--) {
			Vec3 at = PL.add(i == 0 ? 0 : -.5 * i, 0, Stage.Cast.beside(i));
			Mime.Rig r = new Mime.Rig(YOU.get(t), at, Stage.facing(MS.x - at.x, MS.z - at.z), false);
			s.shadow(at, .5);
			s.figure(c.fighters().get(i), r);
			s.ink = ink;
			s.armRings(r, k -> t >= landed(k), t > LIT ? .7 : t > ROLL ? .9 : .36 + .2 * (1 - smooth(LAST, LAST + .5, t)), t > ROLL ? .9 : .3);
			s.ink = blue;
			p = r;
		}
		comes(s, p);
		// what carries the platform: his energy rings until the small rings leave them, then only light under the stone
		double hr = MasterArena.radius(0) + .7;
		if (t < 4.4) {
			s.band(v(0, -1.9, 0), v(0, 1, 0), hr, 4, Stage.turned(t, 0, 22), 1, 1 - .8 * smooth(3.4, 3.9, t), .42, EnergyRing.METAL, 1 - smooth(3.7, 4.4, t), 0);
		}
		s.ink = t < LIT ? RingInk.of(GOLD) : ink;
		s.curtain(v(0, -1.9, 0), hr - .4, hr * .55, -7, lerp(.18, .5, smooth(LIT, LIT + .8, t)) * smooth(3.7, 5, t), 3);
		s.ink = blue;
		s.rubble(v(0, -3, 0), MasterArena.radius(0), 8, 70, 60);
		if (t >= LIT && p != null) {
			double u = t - LIT;
			s.ink = mine;
			lights(s, p, u);
			s.ink = blue;
		}
	}

	private static void lights(Stage s, Mime.Rig p, double u) {
		RingInk mine = s.ink, blue = RingInk.of(RingColour.BLUE);
		s.glow(p.rightHand(), .5 + .6 * Math.max(0, 1 - u * 2), .5, .6 * Math.max(.25, 1 - u * .8));
		s.sparks(p.rightHand(), u, 70, 16, 1.4, .02, 0, 4);
		s.shock(p.at.add(0, .12, 0), .4 + 13 * (1 - Math.exp(-2.5 * u)), .4, 1 - u / 1.2);
		Vec3[] w = new Vec3[60];
		for (int j = 0; j < w.length; j++) {
			double k = j / (w.length - 1.0), a = k * 14.5 + s.t * 5, y = k * 7 * Math.min(1, u * 3), r = .8 + y * .12;
			w[j] = p.at.add(Math.cos(a) * r, y, Math.sin(a) * r);
		}
		if (u < 2.4) {
			s.strands(w, .13, 1 - u / 2.4, 3, 0);
		}
	}

	/** His pixels, off with the wind. */
	private static void goes(Stage s, double t) {
		int[] looks = { 0x3A4A6C, 0xE4DFD2, 0xC79A6B };
		RingInk blue = s.ink;
		s.ink = RingInk.of(GOLD);
		java.util.Random r = new java.util.Random(12);
		for (int i = 0; i < 420; i++) {
			double hy = r.nextDouble() * 1.85, ox = (r.nextDouble() - .5) * .75, oz = (r.nextDouble() - .5) * .4, a = r.nextDouble(), b = r.nextDouble();
			double u = (t - GONE0 - .8 - (hy / 1.85 * .72 + a * .24) * (GONE1 - GONE0 - .8)) / (2.4 + 2 * b);
			if (u < 0 || u > 1) {
				continue;
			}
			Vec3 q = MS.add(ox + u * u * 3.2 + Stage.noise(t * .7 + i, 3) * .5 * u, hy + u * 2.6 + .3 * u * Math.sin(t * 2 + i), oz - u * u * 4.5 + Stage.noise(t * .6 + i, 6) * .5 * u);
			if (i % 3 > 0) {
				s.fleck(q, .026 + .02 * b, looks[i % 5 % 3], 1 - u, LightTexture.FULL_BRIGHT);
			} else {
				s.glow(q, .1, .7, 1 - u);
			}
		}
		s.ink = blue;
	}

	/** The rings come up from under the platform, circle the two, and settle on the arms one by one. */
	private static void comes(Stage s, Mime.Rig p) {
		double t = s.t;
		for (int i = 0; p != null && i < 10; i++) {
			int n = i;
			double l = landed(i), t0 = i * .06 + 3.7, u = Mime.IO.applyAsDouble(seg(t, l - .55, l));
			if (t >= t0 && t < l) {
				s.flyer(q -> {
					double k = Mime.IO.applyAsDouble(seg(q, l - .55, l));
					return orbit(n, q, t0).lerp(p.slot(n).add(p.axis(n).scale(1.1)), Math.min(1, k * 1.35)).lerp(p.slot(n), smooth(.6, 1, k));
				}, lerp(lerp(EnergyRing.METAL, .3, smooth(t0, t0 + 1.2, t)), .166, u), i, t0, .45);
			} else if (t >= l && t < l + .4) {
				s.sparks(p.slot(i), t - l, 16, 4, .4, .012, 0, i);
				s.glow(p.slot(i), .5 * (1 - (t - l) * 2.5), .8, 1 - (t - l) * 2.5);
			}
		}
	}

	private static Vec3 orbit(int i, double q, double t0) {
		double a = i / 10.0 * Mth.TWO_PI + q * 4.2, up = smooth(t0, t0 + 1.2, q), r = lerp(14.6, 3.4, up);
		return v(Math.cos(a) * r, lerp(-7, 1.3 + .7 * Math.sin(i * 1.9 + q), up), Math.sin(a) * r);
	}

	// ---------------------------------------------------------------- the screen

	@Override
	public double[][] impacts() {
		return new double[][] { { LIT, BLACK, WHITE } };
	}

	@Override
	public double fade(double t) {
		return t < .4 ? t / .4 : t > END - .8 ? (END - t) / .8 : 1;
	}

	@Override
	public Line line(double t) {
		return t < 7 ? new Line("hud.projecthero.shang_chi.scene.6a", 2.9, 3.1, 4.8, 5) : new Line("hud.projecthero.shang_chi.scene.6b", 9.4, 9.7, 12.2, 12.5);
	}

	@Override
	public Cue[] cues() {
		List<Cue> all = new ArrayList<>();
		all.add(new Cue(3.7, SoundEvents.BEACON_POWER_SELECT, .8f, .8f));
		for (int i = 0; i < 10; i++) {
			all.add(new Cue(landed(i), SoundEvents.TRIDENT_RETURN, .7f, .8f + .05f * i));
			all.add(new Cue(landed(i), SoundEvents.AMETHYST_BLOCK_CHIME, 1f, .7f + .07f * i));
		}
		all.add(new Cue(GONE0 + .8, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.4f, .6f));
		all.add(new Cue(GONE0 + 2, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.2f, .8f));
		for (int i = 0; i < 9; i++) {
			all.add(new Cue(ROLL + (LIT - ROLL) * (1 - Math.cbrt(1 - i / 9.0)), SoundEvents.NOTE_BLOCK_HAT.value(), .6f, 1.2f + .06f * i));
		}
		all.add(new Cue(LIT, SoundEvents.BEACON_ACTIVATE, 1.4f, 1.2f));
		all.add(new Cue(LIT, SoundEvents.TRIDENT_THUNDER.value(), .7f, 1.3f));
		all.add(new Cue(LIT + .3, SoundEvents.BELL_BLOCK, 1.4f, .8f));
		return all.toArray(new Cue[0]);
	}
}
