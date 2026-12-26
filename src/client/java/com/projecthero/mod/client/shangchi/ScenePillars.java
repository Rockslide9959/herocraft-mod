package com.projecthero.mod.client.shangchi;

import static com.projecthero.mod.client.shangchi.Stage.clamp;
import static com.projecthero.mod.client.shangchi.Stage.lerp;
import static com.projecthero.mod.client.shangchi.Stage.seg;
import static com.projecthero.mod.client.shangchi.Stage.smooth;
import static com.projecthero.mod.client.shangchi.Stage.v;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.shangchi.rings.EnergyRing;
import com.projecthero.mod.shangchi.temple.TempleMaster;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** v0.18.11 Shang-Chi, cutscene 2: the rings go into the ground, race round ten places until they are energy rings, and lift a pillar out of each. */
final class ScenePillars implements MasterScene {
	private static final double UP = 0.7, HIT = 2.35, PULL = 4, TOP = 6.75, HOME = 7.6, JUMP = 8.9, ON = 9.75, END = 12.6, WIDE = 2.55;
	private static final double[] SPIN = { HIT - 0.42, 11, HIT + 0.1, 13, 3.15, 25, HOME - 0.8, 25, HOME, 11 };
	private static final Vec3 ME = v(0, 0, 1.5), YOU = v(0.4, 0, -4.2);
	private static final Mime READY = Mime.REST.twist(0.3).bend(0.1).ra(0.3, -0.25, 0.8).la(-0.35, 0.05, 1).rl(0.4, -1, -0.45).ll(-0.3, -1, 0.5),
			HIGH = Mime.REST.legs(0.4, -1, 0.05).bend(-0.15).ra(0.45, 1, 0.1).la(-0.45, 1, 0.1).head(0.45, 0, 0),
			LOW = Mime.REST.legs(0.7, -1, -0.3).bend(0.85).ra(0.35, -0.62, 0.8).la(-0.35, -0.62, 0.8).head(0.45, 0, 0),
			STRAIN = Mime.REST.legs(0.65, -1, -0.2).bend(0.35).ra(0.85, -0.35, 0.7).la(-0.85, -0.35, 0.7).head(0.2, 0, 0),
			LIFTED = Mime.REST.legs(0.5, -1, 0.05).bend(-0.12).ra(0.8, 0.75, 0.1).la(-0.8, 0.75, 0.1).head(0.3, 0, 0),
			CROUCH = Mime.REST.legs(0.35, -1, -0.7).bend(0.6).ra(0.5, -0.9, -0.6).la(-0.5, -0.9, -0.6).head(0.5, 0, 0),
			LEAP = Mime.REST.rl(0.1, -1, -0.6).ll(-0.1, -0.8, 0.9).bend(0.2).ra(0.7, 0.8, 0.3).la(-0.8, 0.2, -0.5),
			CRANE = Mime.REST.rl(0.05, -1, 0).ll(-0.15, 0.02, 1).ra(0.95, 0.5, 0.1).la(-0.95, 0.5, 0.1).head(-0.35, 0, 0),
			STAGGER = Mime.REST.legs(0.6, -1, -0.4).bend(0.35).ra(1, 0, 0.3).la(-1, 0.15, 0.2), GUARD = Mime.REST.twist(-0.25).bend(0.08).ra(0.3, 0, 1).la(-0.3, -0.2, 0.9)
					.legs(0.35, -1, -0.5);
	private static final Mime.Keys HIM = new Mime.Keys().at(0, READY).at(0.6, READY).at(1.15, HIGH, Mime.OUT).at(HIT - 0.22, HIGH).at(HIT - 0.05, LOW, Mime.IN).at(3.6, LOW).at(PULL + 0.25, STRAIN)
			.at(5.4, STRAIN).at(TOP - 0.05, LIFTED).at(HOME + 0.5, LIFTED).at(8.4, READY).at(JUMP - 0.15, CROUCH).at(JUMP + 0.12, LEAP, Mime.OUT).at(ON - 0.05, LEAP).at(ON + 0.5, CRANE);

	/** One of the real ones of this court, seen from the scene. {@code i}: which. */
	private record Pillar(int i, Vec3 at, int h) {
		double risen(double t) {
			double u = seg(t, PULL + 0.08 * (i * 3 % 10), TOP - 0.02 * (i * 7 % 10));
			return h * (0.06 * smooth(0, 0.18, u) + 0.94 * Math.pow(smooth(0.12, 1, u), 1.3));
		}
	}

	private static List<Pillar> pillars(Stage.Cast c) {
		List<Pillar> all = new ArrayList<>();
		for (int i = 0; i < TempleMaster.PILLARS; i++) {
			Vec3 p = c.master() == null ? c.middle().add(Math.sin((18 + 36 * i) * Mth.DEG_TO_RAD) * 11, 0, Math.cos((18 + 36 * i) * Mth.DEG_TO_RAD) * 11) : c.master().pillar(i);
			Vec3 q = Stage.local(c.middle(), c.turn(), p);
			all.add(new Pillar(i, v(q.x, 0, q.z), TempleMaster.tall(i)));
		}
		return all;
	}

	private static Pillar nearest(List<Pillar> all, double x, double z) {
		return all.stream().min(java.util.Comparator.comparingDouble(p -> p.at.distanceToSqr(x, 0, z))).orElseThrow();
	}

	/** The one he jumps on, behind him; and the one the camera watches. */
	private static Vec3 perch(List<Pillar> all) {
		Pillar p = nearest(all, 3.4, 10.5);
		return p.at.add(0, p.h, 0);
	}

	@Override
	public double length() {
		return END;
	}

	@Override
	public Stage.Shot camera(Stage.Cast c, double t) {
		Vec3 shake = Stage.shake(t, HIT, 2.6, 0.9, PULL + 0.2, 1.2, 2.8, TOP, 2.4, 0.9, ON, 0.7, 0.4);
		if (t > 3 && t < TOP) {
			shake = shake.add(Stage.tremble(t, 0.1 * smooth(3, 5, t)));
		}
		List<Pillar> all = pillars(c);
		Vec3 near = nearest(all, -8.5, -6.5).at.add(-0.5, 0, -0.5), top = perch(all);
		if (t < 2) {
			double u = t / 2;
			return Stage.Shot.at(v(-2.4 + 0.8 * u, 0.55, -4), v(0, lerp(1.4, 2.9, smooth(0.3, 0.9, u)), 1.5), 58, -0.04, shake);
		}
		if (t < 2.85) {
			return Stage.Shot.at(v(-6 + seg(t, 2, 2.85), 15, -15), Vec3.ZERO, 58, 0.05, shake);
		}
		if (t < PULL + 0.1) {
			double u = seg(t, 2.85, PULL + 0.1);
			return Stage.Shot.at(near.add(7.4 - 0.5 * u, 3.3, 4.2), near.add(0.4, 0.5, 0.6), 50, -0.05, shake);
		}
		if (t < 5.15) {
			double u = seg(t, PULL + 0.1, 5.15);
			return Stage.Shot.at(near.add(8.2, lerp(3.2, 2.2, u), 4.4), near.add(0.8, lerp(0.7, 3.2, u * u), 0.8), 62, -0.07, shake);
		}
		if (t < 6.1) {
			double a = -1.95 + 0.55 * seg(t, 5.15, 6.1);
			return Stage.Shot.at(v(Math.cos(a) * 4.8, 0.7, 1.5 + Math.sin(a) * 4.8), v(0, 1.9, 1.5), 64, 0.04, shake);
		}
		if (t < HOME) {
			return Stage.Shot.at(v(-13 + 3 * seg(t, 6.1, HOME), 21, -21), v(0, 5, 1), 56, 0.03, shake);
		}
		if (t < JUMP) {
			return Stage.Shot.at(v(1.5, 1.75, -6.7 + 0.3 * seg(t, HOME, JUMP)), v(-0.1, 1.9, 1.5), 54, 0, shake);
		}
		if (t < 10.2) {
			double u = seg(t, JUMP, 10.2);
			return Stage.Shot.at(v(1.5 - 0.4 * u, 1.75, -6.4), v(0, 3, 1.5).lerp(top.add(-1, -1.6, 0), smooth(0, 0.8, u)), lerp(56, 46, smooth(0.1, 0.9, u)), 0.02, shake);
		}
		double u = seg(t, 10.2, END), w = 6.2 - 0.9 * u, b = 2.4 - 0.8 * u;
		Vec3 f = v(YOU.x - top.x, 0, YOU.z - top.z).normalize();
		return Stage.Shot.at(top.add(f.x * w - f.z * b, 0.45, f.z * w + f.x * b), top.add(0, 1.35, 0), 44, 0.03, shake);
	}

	@Override
	public void draw(Stage s, Stage.Cast c) {
		double t = s.t;
		List<Pillar> all = pillars(c);
		Vec3 top = perch(all);
		double leap = seg(t, JUMP, ON);
		Vec3 at = t < JUMP ? ME : t < ON ? ME.lerp(top, leap).add(0, Math.sin(leap * Math.PI) * 4.5, 0) : top;
		Mime.Rig m = new Mime.Rig(HIM.get(t), at, Stage.facing(YOU.x - at.x, YOU.z - at.z), t >= JUMP && t < ON);
		s.figure(c.master(), m);
		s.armRings(m, i -> t < UP + i * 0.03 || t > HOME + i * 0.07, 0.8, 0.7);
		if (t < JUMP || t > ON) {
			s.shadow(at, 0.5);
		}
		for (Pillar p : all) {
			stone(s, p);
			ring(s, m, p);
		}
		if (t >= ON) {
			double u = t - ON;
			s.dust(top, u, 2.4, 0.3, 0.6, 20, 1.1, 0.6, 0xA79F92, 5);
			s.shock(top.add(0, 0.1, 0), 0.4 + 4 * (1 - Math.exp(-4 * u)), 0.2, 1 - u * 1.6);
		}
		if (t > 2) {
			Mime.Keys you = new Mime.Keys().at(PULL, GUARD).at(PULL + 0.6, STAGGER).at(TOP + 0.3, STAGGER).at(HOME + 0.4, GUARD.head(0.35 * smooth(9, 9.8, t), 0, 0));
			for (int i = 0; i < c.fighters().size(); i++) {
				Vec3 p = YOU.add(Stage.Cast.beside(i), 0, 0);
				s.shadow(p, 0.5);
				s.figure(c.fighters().get(i), new Mime.Rig(you.get(t), p, Math.PI, false));
			}
		}
	}

	/** The pillar itself, as far as it is out of the ground. */
	private static void stone(Stage s, Pillar p) {
		double y = p.risen(s.t);
		if (y <= 0) {
			return;
		}
		double tremble = s.t < TOP ? Stage.noise(s.t * 25, p.i) * 0.03 : 0;
		for (int h = 0; h < p.h; h++) {
			double up = y - p.h + h + 0.5;
			if (up < -0.6) {
				continue;
			}
			int light = s.lit(p.at.add(0, Math.max(0.6, up), 0).add(p.at.normalize().scale(-2.2)));
			for (int k = 0; k < 9; k++) {
				if (k != 4 || h == p.h - 1) {
					float n = Stage.hash(p.i * 90 + h * 9 + k, 3);
					BlockState look = (h == p.h - 2 ? Blocks.RED_NETHER_BRICKS : n < 0.6f ? Blocks.STONE_BRICKS : n < 0.8f ? Blocks.MOSSY_STONE_BRICKS : Blocks.CRACKED_STONE_BRICKS).defaultBlockState();
					s.block(look, p.at.add(k % 3 - 1 + tremble, up, k / 3 - 1), 1, 0, -s.turn(), 0, light);
				}
			}
		}
	}

	/** Ring {@code i}: from his arm over his head, into its place in the ground, up with the pillar, and home. */
	private static void ring(Stage s, Mime.Rig m, Pillar p) {
		double t = s.t;
		int i = p.i, dir = i % 2 == 0 ? -1 : 1;
		double t0 = UP + i * 0.03, t1 = HIT - 0.42 + i * 0.012, t2 = HOME - 0.55 + i * 0.07, t3 = HOME + i * 0.07;
		Vec3 base = p.at, mid = middle(p, t);
		if (t >= t0 && t <= t3) {
			if (t < HIT || t >= t2) {
				s.flyer(q -> way(m, p, q, dir, t0, t1, t2, t3), t < HIT ? lerp(0.165, 0.34, smooth(t0, t0 + 0.4, t)) : lerp(EnergyRing.METAL, 0.165, smooth(t2, t3, t)), i, t0, 0.3);
			} else {
				s.band(mid, v(0, 1, 0), WIDE, 1, Stage.turned(t, SPIN) + i * 1.9, dir, lerp(0.14, 1, smooth(HIT + 0.05, 3.2, t)) - 0.8 * smooth(t2 - 0.5, t2, t),
						lerp(0.24, 0.36, smooth(3, PULL, t)), lerp(0.34, EnergyRing.METAL, smooth(HIT, HIT + 0.3, t)), 1, i);
			}
		}
		double pow = smooth(HIT, HIT + 0.1, t) * (1 - smooth(TOP, TOP + 1, t));
		if (pow > 0) { // light in a square seam, stronger as it is pulled
			double g = 0.5 + 0.5 * smooth(HIT + 0.6, PULL + 0.3, t) + 0.25 * Stage.noise(t * 7, i), a = 1.56;
			Vec3[] seam = new Vec3[] { base.add(-a, 0.04, -a), base.add(a, 0.04, -a), base.add(a, 0.04, a), base.add(-a, 0.04, a), base.add(-a, 0.04, -a) };
			s.ribbon(seam, q -> 0.11, 0.6, q -> clamp(pow * g), true);
			s.ribbon(seam, q -> 0.035, 0.9, q -> clamp(pow * g), false);
			if (p.risen(t) > 0.02) {
				for (int q = 0; q < 3; q++) {
					double w = q * 2.1;
					s.bolt(mid.add(Math.cos(w + t * 4) * WIDE, 0, Math.sin(w + t * 4) * WIDE), base.add(Math.cos(w) * 1.8, 0.05, Math.sin(w) * 1.8), 0.025, 0.35, pow * 0.9, i * 5 + q, 8);
				}
			}
			if (t > 2.9) { // from his hands to every one of them
				Vec3 h = i < 5 ? m.rightHand() : m.leftHand();
				Vec3[] line = new Vec3[17];
				for (int q = 0; q <= 16; q++) {
					double u = q / 16.0, w = 0.5 * Math.sin(u * Math.PI);
					line[q] = v(lerp(h.x, base.x, u) + (Stage.hash(i * 40 + q, 8) - 0.5) * w, Math.max(0.06, lerp(h.y, -1.4, Math.min(1, u * 3.2))), lerp(h.z, base.z, u)
							+ (Stage.hash(q * 40 + i, 9) - 0.5) * w);
				}
				s.ribbon(line, q -> 0.07, 0.6, q -> clamp(pow * smooth(2.9, 3.6, t) * (0.55 + 0.3 * Stage.noise(t * 9, i))), true);
			}
		}
		Block[] stones = { Blocks.STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS, Blocks.COBBLESTONE }, earth = { Blocks.COBBLESTONE, Blocks.DIRT, Blocks.STONE_BRICKS, Blocks.ANDESITE };
		if (t >= HIT) {
			double u = t - HIT;
			s.sparks(base.add(0, 0.2, 0), u, 22, 10, 0.9, 0.035, 0.6, i);
			s.dust(base, u, 2.6, 0.4, 1.1, 12, 1.4, 0.6, 0xA79F92, i);
			s.chunks(base, u, Stage.Burst.of(9, 0.32, 3.5, 8, 1.5).floor(0), i + 3, stones);
			s.shock(base.add(0, 0.06, 0), 1.6 + 2.2 * (1 - Math.exp(-4 * u)), 0.16, 1 - u * 1.6);
		}
		double u = t - PULL - 0.1 - 0.08 * (i * 3 % 10);
		if (u > 0 && u < 3.2) {
			s.chunks(base, u, Stage.Burst.of(26, 0.5, 4, 9, 2.2).floor(0).from(1.7), i + 13, earth);
			s.dust(base, u, 4.5, 0.7, 3, 26, 2.8, 0.55, 0xA79F92, i + 30);
			for (int q = 0; q < 10 && t < TOP; q++) { // it crumbles off the sides
				double ph = (t * 1.6 + Stage.hash(q, i + 50)) % 1, side = Stage.hash(q, i + 51) < 0.5 ? -1.65 : 1.65, a = (Stage.hash(q, i + 52) - 0.5) * 3.2;
				boolean along = Stage.hash(q, i + 53) < 0.5;
				Vec3 at = base.add(along ? a : side, Math.max(0.1, p.risen(t) * Stage.hash(q, i + 54) - 9 * ph * ph), along ? side : a);
				s.block((q % 2 == 0 ? Blocks.COBBLESTONE : Blocks.DIRT).defaultBlockState(), at, 0.16 + 0.14 * Stage.hash(q, i + 55), ph * 5 + q, q, 0, s.lit(base.add(0, 1, 0)));
			}
		}
		if (t >= TOP) {
			double w = t - TOP;
			s.dust(base, w, 5, 0.8, 1.4, 22, 1.8, 0.6, 0xA79F92, i + 80);
			s.shock(base.add(0, 0.1, 0), 1.6 + 7 * (1 - Math.exp(-3 * w)), 0.3, 1 - w * 1.3);
		}
	}

	private static Vec3 middle(Pillar p, double q) {
		return p.at.add(0, 0.42 + (q < PULL ? 0 : p.risen(q) * 0.72), 0);
	}

	private static Vec3 way(Mime.Rig m, Pillar p, double q, int dir, double t0, double t1, double t2, double t3) {
		int i = p.i;
		if (q < t1) {
			return m.slot(i).lerp(over(i, q), Mime.IO.applyAsDouble(seg(q, t0, t0 + 0.5)));
		}
		Vec3 on = Stage.circle(middle(p, q), v(0, 1, 0), WIDE, (Stage.turned(q, SPIN) + i * 1.9) * dir);
		if (q < HIT) {
			double u = seg(q, t1, HIT);
			return over(i, t1).lerp(on, u * u).add(0, Math.sin(u * Math.PI) * 5, 0);
		}
		if (q < t2) {
			return on;
		}
		double u = Mime.IO.applyAsDouble(seg(q, t2, t3));
		return on.lerp(m.slot(i), u).add(0, Math.sin(u * Math.PI) * 3, 0);
	}

	/** Round over his head. */
	private static Vec3 over(int i, double q) {
		double a = i / 10.0 * Mth.TWO_PI + q * 9.5;
		return ME.add(Math.cos(a) * 1.7, 3.4 + 0.25 * Math.sin(q * 5 + i), Math.sin(a) * 1.7);
	}

	@Override
	public double[][] impacts() {
		return new double[][] { { HIT, BLACK, WHITE }, { TOP, WHITE, BLACK } };
	}

	@Override
	public double fade(double t) {
		return t < 0.3 ? t / 0.3 : t > END - 0.4 ? (END - t) / 0.4 : 1;
	}

	@Override
	public Line line() {
		return new Line("hud.projecthero.shang_chi.scene.2", 10, 10.3, 12, 12.3);
	}

	@Override
	public Cue[] cues() {
		return new Cue[] { new Cue(UP, SoundEvents.TRIDENT_RETURN, 0.8f, 0.8f), new Cue(HIT, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.6f, 0.7f), new Cue(HIT, SoundEvents.GENERIC_EXPLODE.value(), 0.9f, 0.55f),
				new Cue(2.95, SoundEvents.WARDEN_HEARTBEAT, 1.4f, 0.8f), new Cue(3.5, SoundEvents.WARDEN_HEARTBEAT, 1.5f, 0.9f), new Cue(PULL, SoundEvents.WARDEN_DIG, 1.4f, 0.7f),
				new Cue(PULL + 0.4, SoundEvents.DEEPSLATE_BREAK, 1.6f, 0.5f), new Cue(PULL + 1.1, SoundEvents.DEEPSLATE_BREAK, 1.6f, 0.6f), new Cue(PULL + 1.8, SoundEvents.DEEPSLATE_BREAK, 1.6f, 0.5f),
				new Cue(TOP, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.6f, 0.6f), new Cue(TOP, SoundEvents.GENERIC_EXPLODE.value(), 0.8f, 0.6f), new Cue(HOME, SoundEvents.TRIDENT_RETURN, 0.8f, 1f),
				new Cue(JUMP, SoundEvents.WIND_CHARGE_BURST.value(), 0.9f, 1f), new Cue(ON, SoundEvents.MACE_SMASH_GROUND, 0.9f, 0.9f) };
	}
}
