package com.projecthero.mod.client.shangchi;

import static com.projecthero.mod.client.shangchi.Stage.lerp;
import static com.projecthero.mod.client.shangchi.Stage.seg;
import static com.projecthero.mod.client.shangchi.Stage.smooth;
import static com.projecthero.mod.client.shangchi.Stage.v;


import com.projecthero.mod.shangchi.rings.EnergyRing;
import com.projecthero.mod.shangchi.temple.MasterArena;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Shang-Chi, cutscene 4: the ritual. The rings race round him while he dances, then across the whole sky, come down, cut seven pieces out
 * of the mountains and carry them up. The holes are on this client only; the last picture is where the real pieces hang.
 */
final class SceneRitual implements MasterScene {
	private static final double SLAM = 1.75, UP = 4.3, HUGE = 10.2, DOWN = 12.7, CUT = 14.3, LIFT = 15.3, SKY = 19.7, END = 24.5;
	/** From the clearing's floor to the sky arena's; and how far they are up when the picture changes to there. */
	/** Every piece is up: from here the real ones are there too. */
	private static final double SETTLED = 23.1;
	private static final double HIGH = MasterArena.SKY - MasterArena.GROUND, SEEN = 66;
	private static final Mime READY = Mime.REST.twist(.3).bend(.1).ra(.3, -.25, .8).la(-.35, .05, 1).rl(.4, -1, -.45).ll(-.3, -1, .5), WIDE = Mime.REST.rl(.55, -1, 0).ll(-.55, -1, 0),
			BOW = Mime.REST.rl(.35, -1, -.95).ll(-.35, -1, .95);
	private static final Mime[] DANCE = { WIDE.ra(1, .1, 0).la(-1, .1, 0).head(.1, 0, 0), BOW.twist(.9).ra(.2, .75, .8).la(-.4, -.8, -.6).bend(.1).head(.2, -.6, 0),
			Mime.REST.rl(.05, -1, 0).ll(-.1, .12, 1).ra(.9, .9, -.2).la(-.8, .1, .8).head(.1, .2, 0), BOW.twist(-1).ra(.9, .1, .3).la(-.9, .9, -.2).side(.25).head(0, .5, 0),
			Mime.REST.rl(1, -.25, .1).ll(-.12, -1, 0).ra(-.35, 1, .1).la(-1, -.35, 0).side(-.35).head(0, 0, .1), WIDE.twist(.4).bend(.55).ra(.9, -.5, .5).la(-.9, -.3, .6).head(.3, 0, 0),
			BOW.twist(-.3).bend(-.18).ra(.55, 1, .15).la(-.55, 1, .15).head(.5, 0, 0) };
	private static final Mime HANDS = WIDE.bend(-.12).ra(.45, 1, .1).la(-.45, 1, .1).head(.55, 0, 0), PRESS = WIDE.bend(.75).ra(.45, -.6, .8).la(-.45, -.6, .8).head(.35, 0, 0),
			HEAVE = WIDE.bend(.15).ra(.75, 0, .8).la(-.75, 0, .8).head(.25, 0, 0), HOLD = WIDE.bend(-.08).ra(.95, .55, .1).la(-.95, .55, .1).head(.15, 0, 0),
			DEEP = Mime.REST.rl(.75, -1, -.55).ll(-.75, -1, .55).bend(1.38).twist(.15).ra(.02, -.19, .98).la(-.8, -.2, -.7).head(.55, 0, 0);
	private static final Mime.Keys HIM = new Mime.Keys().at(0, READY).at(.7, READY).at(1.35, BOW.twist(.5).bend(-.2).ra(.15, 1, -.15).la(-.3, .2, 1).head(.3, -.3, 0))
			.at(1.55, BOW.twist(.5).bend(-.25).ra(.15, 1, -.25).la(-.3, .2, 1).head(.3, -.3, 0)).at(SLAM, DEEP, Mime.IN).at(2.55, DEEP).at(3.6, WIDE.ra(.4, -.95, .1).la(-.4, -.95, .1).head(.05, 0, 0))
			.at(UP - .1, WIDE.ra(.5, -.9, .1).la(-.5, -.9, .1)).at(UP + .5, HANDS, Mime.OUT).at(5.7, DANCE[0]).at(6.2, DANCE[1]).at(6.75, DANCE[2]).at(7.3, DANCE[3]).at(7.85, DANCE[4])
			.at(8.4, DANCE[5]).at(9, DANCE[1]).at(9.6, DANCE[6]).at(HUGE + .3, HANDS).at(DOWN - .1, HANDS).at(CUT - .05, PRESS, Mime.IN).at(LIFT - .1, PRESS).at(17.2, HEAVE).at(20, HOLD);
	private static final Mime.Line SPIN = new Mime.Line().at(5.7, 0).at(9.6, Mth.TWO_PI * 2);
	private static final Block[] EARTH = { Blocks.DIRT, Blocks.STONE, Blocks.COBBLESTONE, Blocks.GRASS_BLOCK };
	/** The real pieces that hang up there already; and the holes. */
	private final StageWorld sky = new StageWorld(), land = new StageWorld();
	private int hidden;
	private boolean cut;
	private float rain = -1, thunder;

	@Override
	public void begin(Stage.Cast c) {
		hidden = 0;
		cut = false;
	}

	@Override
	public void end() {
		sky.restore();
		land.restore();
		ClientLevel l = net.minecraft.client.Minecraft.getInstance().level;
		if (rain >= 0 && l != null) {
			l.setRainLevel(rain);
			l.setThunderLevel(thunder);
		}
		rain = -1;
	}

	@Override
	public double length() {
		return END;
	}

	private static Vec3 home(int i) {
		return MasterArena.piece(Vec3.ZERO, i).multiply(1, 0, 1);
	}

	/** How high piece {@code i} is. */
	private static double rise(int i, double t) {
		double from = LIFT + .12 * ((i * 5) % 7), u = Mth.clamp((t - from) / (22.3 - from), 0, 1.12), to = SEEN + MasterArena.piece(Vec3.ZERO, i).y;
		return to * (.03 * smooth(0, .12, u) + .97 * Math.pow(smooth(.04, 1.12, u), 1.25)) + (t >= SKY ? HIGH - SEEN : 0);
	}

	@Override
	public Stage.Shot camera(Stage.Cast c, double t) {
		Vec3 shake = Stage.shake(t, SLAM, 2.4, .8, CUT, 4.5, 1.6, LIFT + .1, 1.6, 2.6);
		if (t > LIFT && t < 21) {
			shake = shake.add(Stage.tremble(t, .16 * (1 - smooth(19, 21, t))));
		}
		if (t < 1.5) {
			double u = t / 1.5;
			return Stage.Shot.at(v(-2.6 + u * .5, .5, 4.6 - u * .5), v(0, 1.35, 0), 50, -.06, shake);
		}
		if (t < 2.55) {
			return Stage.Shot.at(v(-4.4, .75, 2.6 + .3 * seg(t, 1.5, 2.55)), v(0, .75, .2), 48, .07, shake);
		}
		if (t < UP) {
			double u = seg(t, 2.55, UP);
			return Stage.Shot.at(v(1.6 - 1.4 * u, .35, 4.2), v(0, lerp(.9, 1.7, smooth(0, 1, u)), 0), 50, 0, shake);
		}
		if (t < 5.7) {
			double u = seg(t, UP, 5.7);
			return Stage.Shot.at(v(.3, .4, lerp(4.4, 5.6, u)), v(0, lerp(1.9, 7, smooth(.1, .9, u)), -.5), lerp(56, 74, u), 0, shake);
		}
		if (t < 7.3) {
			double a = 1.9 - seg(t, 5.7, 7.3) * 1.1;
			return Stage.Shot.at(v(Math.cos(a) * 6.6, .8, Math.sin(a) * 6.6), v(0, 1.9, 0), 58, -.05, shake);
		}
		if (t < 8.7) {
			double u = seg(t, 7.3, 8.7), a = u * .9;
			return Stage.Shot.at(v(Math.cos(a) * 1.5, 12.5 - 2 * u, Math.sin(a) * 1.5 + .01), Vec3.ZERO, 64, 0, shake);
		}
		if (t < HUGE) {
			double a = 2.5 + .7 * seg(t, 8.7, HUGE);
			return Stage.Shot.at(v(Math.cos(a) * 7, 1.5, Math.sin(a) * 7), v(0, 2.6, 0), 60, .05, shake);
		}
		if (t < DOWN + .1) {
			double u = seg(t, HUGE, DOWN + .1);
			return Stage.Shot.at(v(6 - 3 * u, 2 + u, 18), v(0, 25, -4), 88, 0, shake);
		}
		if (t < 14.95) {
			double u = seg(t, DOWN + .1, 14.95);
			return Stage.Shot.at(v(-12 + 3 * u, 54 - 2 * u, 46 - 4 * u), v(0, lerp(30, 3, smooth(.1, .72, u)), 0), 64, .02, shake);
		}
		if (t < 17.1) {
			double u = seg(t, 14.95, 17.1);
			return Stage.Shot.at(v(-10 + u, 40 + u, 42), v(1, lerp(1, 9, u), 2), 58, -.04, shake);
		}
		if (t < SKY) {
			double u = seg(t, 17.1, SKY);
			return Stage.Shot.at(v(1 + 2 * u, 2.5, 20.5), v(1, lerp(14, 48, u), 0), 78, .03, shake);
		}
		double u = seg(t, SKY, END), a = 1.68 - u * .22, r = lerp(64, 78, u), y = HIGH - SEEN;
		return Stage.Shot.at(v(Math.cos(a) * r, y + lerp(68, 86, smooth(0, 1, u)), Math.sin(a) * r), v(0, y + 63, 0), 47, 0, shake);
	}

	// ---------------------------------------------------------------- the rings

	/** The circle ring {@code i} races on. The ring itself stays small: only its circle grows. */
	private record Orbit(Vec3 c, Vec3 axis, double r, double phase, int dir, double fall, double big, int piece, double close) {
		Vec3 at() {
			return Stage.circle(c, axis, r, phase * dir);
		}
	}

	/** Four carry the middle piece, one each of the others: as in the fight. */
	private static int piece(int ring) {
		return ring < 4 ? 0 : ring - 3;
	}

	private static Orbit orbit(int i, double t) {
		int dir = i % 2 == 0 ? 1 : -1, lv = i % 5, pc = piece(i), n = MasterArena.carriers(pc), tr = i < 4 ? i : 0;
		double hr = MasterArena.radius(pc), far = i > 4 ? 1 : 0;
		double big = smooth(HUGE - .6, HUGE + .9, t), fall = smooth(DOWN - .5, DOWN + .45, t), drop = Mime.IN.applyAsDouble(seg(t, DOWN + .35, CUT)), sink = smooth(CUT, LIFT + .2, t);
		double ph = Stage.turned(t, UP, 4 + .3 * lv, 7, 6.5 + .4 * lv, HUGE - .4, 8 + .4 * lv, HUGE + .8, 21 + .6 * lv, DOWN, 23, CUT, 27, LIFT + 1, 23, END, 22);
		ph += t < CUT ? lerp(i / 10.0, tr / (double) n, fall) * Mth.TWO_PI * dir : tr * Mth.TWO_PI / n * dir;
		double r = lerp(lerp(1.8, 2.7 + lv * .62, smooth(UP, 6.2, t)), 19 + lv * 7.5 + far * 3.5, big);
		Vec3 c = v(0, lerp(lerp(3, 1 + lv * .85, smooth(UP + .6, 6.4, t)), 44 + lv * 4.5 + far * 2, big), 0), ax = v(-.16 * dir * (1 - big * .5), 1, .05 * dir * big), hm = home(pc);
		if (fall > 0) {
			c = c.lerp(hm.add(0, 44 + tr * 6, 0), fall).lerp(hm.add(0, .3 + tr * .05, 0), drop);
			ax = ax.lerp(v(0, 1, 0), fall);
			r = lerp(r, hr + 1.3, fall);
			if (t >= CUT) {
				c = hm.add(0, rise(pc, t) - 1.9 * sink, 0);
				r = lerp(hr + 1.3, hr + .7, sink);
				ax = v(.02 * Math.sin(t * .8 + pc), 1, .02 * Math.cos(t * .7 + pc));
			}
		}
		double close = t < HUGE - .6 ? lerp(.06, .42, smooth(UP + .8, HUGE - .6, t)) : lerp(.42, 1, smooth(HUGE - .6, 11.4, t));
		return new Orbit(c, ax.normalize(), r, ph, dir, fall, big, pc, close);
	}

	@Override
	public void draw(Stage s, Stage.Cast c) {
		double t = s.t;
		world(s);
		int day = LightTexture.pack(0, 15);
		BlockPos where = BlockPos.containing(s.world(Vec3.ZERO));
		for (int i = 0; i < MasterArena.COUNT; i++) {
			Vec3 hm = home(i);
			if (t < CUT) {
				if (t > SLAM + i * .3) {
					PieceMesh.whole(s.level, where, i); // (made ready while there is time)
				}
				continue;
			}
			double w = smooth(LIFT, LIFT + 1, t) * (1 - smooth(22.5, 24, t)) * .012, y = rise(i, t), u = t - CUT;
			PieceMesh.whole(s.level, where, i).draw(s, hm.add(0, y + (t > SKY ? .015 : 0), 0), w * Math.sin(t * 1.1 + i), 0, w * Math.cos(t * .9 + i * 2), t > SKY ? 1.003f : 1, day);
			double r = MasterArena.radius(i);
			if (u < 3.6) {
				for (int q = 0; q < 7; q++) {
					double a = q / 7.0 * Mth.TWO_PI + i;
					Vec3 p = hm.add(Math.cos(a) * (r + 1), 0, Math.sin(a) * (r + 1));
					s.dust(p, u, 5, 1, 6, 14, 3.4, .6, 0xA79F92, i * 9 + q);
					if (q % 2 == 1) {
						s.chunks(p, u, Stage.Burst.of(9, .7, 5, 14, 2.6), i * 11 + q, EARTH);
					}
				}
			}
			if (t > LIFT && t < 22.5) {
				s.rubble(hm.add(0, y - 3, 0), r, i == 0 ? 34 : 16, 60 + i, 26);
			}
		}
		people(s, c);
		rings(s);
	}

	private void people(Stage s, Stage.Cast c) {
		double t = s.t, h0 = t >= CUT ? rise(0, t) : 0, heat = lerp(.5, 1, smooth(.4, 1.5, t));
		if (t >= 1.5) {
			double look = smooth(4.3, 5.5, t) * .5 * (1 - smooth(13, 14, t));
			for (int i = 0; i < c.fighters().size(); i++) {
				Vec3 p = v(1.2 + Stage.Cast.beside(i), h0, 9.2);
				s.shadow(p, .5);
				s.figure(c.fighters().get(i), new Mime.Rig(Mime.REST.ra(.35, -.9, .35).la(-.35, -.9, .35).rl(.35, -1, -.3).ll(-.3, -1, .3).head(look, 0, 0), p, Stage.facing(-p.x, -p.z), false));
			}
		}
		Vec3 at = v(0, h0, 0);
		Mime.Rig m = new Mime.Rig(HIM.get(t), at, Math.PI + SPIN.get(t), false);
		s.shadow(at, .5);
		s.figure(c.master(), m);
		s.armRings(m, i -> t < UP + i * .05, heat, .7);
		if (t > .7 && t < SLAM) {
			s.glow(m.rightHand(), .9 * smooth(.7, 1.5, t), .55, .9);
		}
		for (int i = 0; i < 10; i++) {
			double t0 = UP + i * .05, t1 = t0 + .75;
			int n = i;
			if (t >= t0 && t < t1) {
				s.flyer(q -> m.slot(n).lerp(orbit(n, q).at(), Mime.IO.applyAsDouble(seg(q, t0, t1))), lerp(.165, .3, seg(t, t0, t1)), i, t0, .3);
			}
		}
		if (t >= SLAM && t < 6.5) { // light runs through the cracks
			double u = t - SLAM, fade = 1 - smooth(3.5, 6.2, t);
			Vec3 hp = v(.1, .06, .6);
			s.shock(hp.add(0, .08, 0), .5 + 22 * (1 - Math.exp(-2.4 * u)), .5 + u * .4, 1 - u / 1.2);
			s.dust(hp, u, 11, .4, 1.1, 60, 1.8, .5, 0xA79F92, 4);
			s.chunks(hp, u, Stage.Burst.of(40, .3, 7, 8, 1.7).floor(0).from(1.2), 5, Blocks.COBBLESTONE, Blocks.DIRT, Blocks.STONE);
			s.sparks(hp.add(0, .3, 0), u, 70, 17, .9, .03, .5, 6);
			for (int i = 0; i < 11; i++) {
				double a = i / 11.0 * Mth.TWO_PI + Stage.hash(i, 6) * .4, len = (8 + 9 * Stage.hash(i, 7)) * (1 - Math.exp(-4 * u)), glow = fade * (.75 + .25 * Stage.noise(t * 6, i));
				Vec3[] p = new Vec3[13];
				for (int q = 0; q < 13; q++) {
					double d = q / 12.0 * len, w = q == 0 ? 0 : (Stage.hash(i * 20 + q, 5) - .5) * 1.1;
					p[q] = v(hp.x + Math.cos(a) * d - Math.sin(a) * w, .07, hp.z + Math.sin(a) * d + Math.cos(a) * w);
				}
				s.ribbon(p, q -> .16 * (1 - q * .7), .6, q -> glow * (1 - q), true);
				s.ribbon(p, q -> .05 * (1 - q * .7), .95, q -> glow * (1 - q), false);
			}
		}
	}

	private void rings(Stage s) {
		double t = s.t;
		int beat = Mth.floor(t * 9);
		for (int i = 0; i < 10; i++) {
			double t1 = UP + i * .05 + .75;
			if (t < t1) {
				continue;
			}
			Orbit o = orbit(i, t);
			int n = MasterArena.carriers(o.piece);
			Vec3 hm = home(o.piece);
			double hr = MasterArena.radius(o.piece), on = smooth(t1 - .01, t1 + .6, t);
			double half = t < CUT ? lerp(lerp(.15, 1.15, o.big), .75, o.fall) : lerp(.75, .42, smooth(CUT, LIFT, t));
			if (t < CUT) {
				s.band(o.c, o.axis, o.r, 1, o.phase, o.dir, o.close, half, lerp(.3, EnergyRing.METAL, o.big), on, i);
			} else if (i == 0 || i > 3) { // those of the middle piece share one band
				s.band(o.c, o.axis, o.r, n, o.phase, o.dir, 1, half, EnergyRing.METAL, 1, i);
				s.holdRock(o.c, o.r, i, smooth(CUT, CUT + .5, t));
				double u = t - CUT;
				if (u < 2.2) {
					s.curtain(hm, hr + 1.1, hr + 1.1 + u, 20 * Math.max(0, 1 - u / 2), 1 - u / 2.2, i);
				}
			}
			if (o.big > .5 && t < CUT && Stage.hash(i, beat) > .68) {
				s.bolt(o.at(), orbit((i + 2) % 10, t).at(), .16, 4, .7, i, 14);
			}
			if (t > DOWN && t < CUT) {
				s.curtain(o.c, o.r, o.r, 26, .42 * o.fall / Math.sqrt(n), i);
			}
		}
	}

	// ---------------------------------------------------------------- the real world meanwhile

	private void world(Stage s) {
		double t = s.t;
		ClientLevel l = s.level;
		if (rain < 0) {
			rain = l.getRainLevel(1);
			thunder = l.getThunderLevel(1);
		}
		float dark = (float) (smooth(3.8, 9.5, t) * (1 - .75 * smooth(SKY, SKY + .01, t)));
		l.setRainLevel(Math.max(rain, dark));
		l.setThunderLevel(Math.max(thunder, dark));
		if (t > 7 && t < SKY) {
			double k = t * 2.3;
			if (Stage.hash(Mth.floor(k), 5) > .72 && Mth.frac(k) < .12) {
				l.setSkyFlashTime(2);
			}
			for (int i = 0; i < 130; i++) { // the clouds turn round the place
				double r = 9 + 62 * Math.sqrt(Stage.hash(i, 71)), a = Stage.hash(i, 72) * Mth.TWO_PI + t * 9 / (r + 14);
				s.puff(v(Math.cos(a) * r, 74 + 9 * Stage.hash(i, 73) - 600 / (r + 25), Math.sin(a) * r), 7 + 6 * Stage.hash(i, 74), i % 3 == 0 ? 0x2B3347 : 0x1A2030, .55 * smooth(7, 9.5, t),
						LightTexture.FULL_BRIGHT, i);
			}
		}
		Vec3 up = s.world(v(0, HIGH, 0));
		int all = MasterArena.COUNT * 30;
		while (hidden < all && hidden < t * 90) { // a column a frame or so, nobody looks up yet
			int i = hidden / 30, x = hidden % 30 - 15;
			if (Math.abs(x) <= StageWorld.width(i)) {
				sky.hide(l, up, i, x);
			}
			hidden++;
		}
		if (t > SETTLED) {
			sky.restore(400); // behind the drawn ones
		}
		if (t >= CUT && !cut) {
			cut = true;
			for (int i = 0; i < MasterArena.COUNT; i++) {
				hole(s, i);
			}
		}
	}

	/** Piece {@code i} is missing in the ground; what is left has sides and a bottom. */
	private void hole(Stage s, int i) {
		Vec3 hm = home(i);
		int w = StageWorld.width(i), cx = (int) hm.x, cz = (int) hm.z;
		int[][] deep = new int[2 * w + 5][2 * w + 5];
		MasterArena.cells(i, -w, w, (x, y, z, b) -> deep[x + w + 2][z + w + 2] = Math.max(deep[x + w + 2][z + w + 2], 1 - y));
		for (int x = -w - 2; x <= w + 2; x++) {
			for (int z = -w - 2; z <= w + 2; z++) {
				int d = deep[x + w + 2][z + w + 2], high = MasterArena.height(cx + x, cz + z);
				boolean rim = false;
				for (int a = -2; a <= 2 && d == 0; a++) {
					for (int b = -2; b <= 2; b++) {
						int p = x + w + 2 + a, q = z + w + 2 + b;
						rim |= p >= 0 && q >= 0 && p < deep.length && q < deep.length && deep[p][q] > 0;
					}
				}
				if (d == 0 && !rim) {
					continue;
				}
				for (int y = -d - 3; y < (d > 0 ? high + 15 : high); y++) {
					BlockPos at = BlockPos.containing(s.world(v(cx + x, y + .5, cz + z)));
					boolean air = s.level.getBlockState(at).isAir();
					if (d > 0 && y >= -d) {
						if (!air) {
							land.set(s.level, at, Blocks.AIR.defaultBlockState());
						}
					} else if (air || d > 0) {
						BlockState look = (y > -3 && high == 0 ? Blocks.DIRT : Stage.hash(x * 31 + y, z) < .3 ? Blocks.ANDESITE : Blocks.STONE).defaultBlockState();
						land.set(s.level, at, look);
					}
				}
			}
		}
	}

	// ---------------------------------------------------------------- the screen

	@Override
	public double[][] impacts() {
		return new double[][] { { SLAM, BLACK, WHITE }, { CUT, WHITE, BLACK, WHITE } };
	}

	@Override
	public double fade(double t) {
		return t < .3 ? t / .3 : t > END - .5 ? (END - t) / .5 : 1;
	}

	@Override
	public Line line() {
		return new Line("hud.projecthero.shang_chi.scene.4", 11, 11.2, 12.5, 12.7);
	}

	@Override
	public Cue[] cues() {
		return new Cue[] { new Cue(.7, SoundEvents.BEACON_POWER_SELECT, 1f, .7f), new Cue(SLAM, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.8f, .6f), new Cue(SLAM, SoundEvents.GENERIC_EXPLODE.value(), .9f, .6f),
				new Cue(UP, SoundEvents.TRIDENT_RETURN, 1f, .7f), new Cue(UP + .5, SoundEvents.TRIDENT_RIPTIDE_1.value(), .8f, .7f), new Cue(5.7, SoundEvents.PLAYER_ATTACK_SWEEP, 1f, .7f),
				new Cue(6.75, SoundEvents.PLAYER_ATTACK_SWEEP, 1f, .8f), new Cue(7.85, SoundEvents.PLAYER_ATTACK_SWEEP, 1f, .9f), new Cue(9, SoundEvents.PLAYER_ATTACK_SWEEP, 1f, 1f),
				new Cue(7.2, SoundEvents.LIGHTNING_BOLT_THUNDER, .5f, .7f), new Cue(HUGE - .3, SoundEvents.TRIDENT_RIPTIDE_3.value(), 1.4f, .5f), new Cue(HUGE + .5, SoundEvents.LIGHTNING_BOLT_THUNDER, .8f, .6f),
				new Cue(DOWN, SoundEvents.TRIDENT_RIPTIDE_2.value(), 1.6f, .5f), new Cue(CUT, SoundEvents.GENERIC_EXPLODE.value(), 2f, .5f), new Cue(CUT, SoundEvents.MACE_SMASH_GROUND_HEAVY, 2f, .5f),
				new Cue(CUT + .5, SoundEvents.DEEPSLATE_BREAK, 2f, .5f), new Cue(LIFT, SoundEvents.WARDEN_DIG, 2f, .5f), new Cue(LIFT + 1, SoundEvents.WARDEN_DIG, 2f, .5f),
				new Cue(LIFT + 2.2, SoundEvents.DEEPSLATE_BREAK, 1.6f, .5f), new Cue(18.2, SoundEvents.WARDEN_DIG, 1.6f, .55f), new Cue(SKY, SoundEvents.ELYTRA_FLYING, .4f, .8f),
				new Cue(22.3, SoundEvents.BELL_RESONATE, 1f, .6f) };
	}
}
