package com.projecthero.mod.client.shangchi;

import static com.projecthero.mod.client.shangchi.Stage.clamp;
import static com.projecthero.mod.client.shangchi.Stage.lerp;
import static com.projecthero.mod.client.shangchi.Stage.seg;
import static com.projecthero.mod.client.shangchi.Stage.smooth;
import static com.projecthero.mod.client.shangchi.Stage.v;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.shangchi.rings.EnergyRing;
import com.projecthero.mod.shangchi.temple.MasterArena;
import com.projecthero.mod.shangchi.temple.MasterScenes;

import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Shang-Chi, cutscene 5: the pieces that are still up break one after the other, he jumps off the last of them, and all ten rings hold the
 * one platform that is left. With fewer pieces left it is shorter ({@link MasterScenes#cut}).
 */
final class ScenePlatform implements MasterScene {
	private static final double[] BREAK = { 1.5, 2.5, 3.7 };
	private static final double B4 = 6.25, HOP = 4.95, TOUCH = 6.95, LOCK = 8.75, END = MasterScenes.PLATFORM;
	private static final Mime READY = Mime.REST.twist(.3).bend(.1).ra(.3, -.25, .8).la(-.35, .05, 1).rl(.4, -1, -.45).ll(-.3, -1, .5), WIDE = Mime.REST.rl(.5, -1, .1).ll(-.5, -1, -.1),
			HOLD = WIDE.ra(1, .35, .1).la(-1, .35, .1), PULL = WIDE.bend(.25).ra(.2, .3, 1).la(-.2, .3, 1).head(.1, 0, 0),
			CROUCH = Mime.REST.rl(.35, -1, -.8).ll(-.35, -1, .8).bend(.55).ra(.6, -.9, -.6).la(-.6, -.9, -.6).head(.4, 0, 0),
			LEAP = Mime.REST.rl(.12, -.9, -.8).ll(-.12, -.7, 1).bend(.35).ra(.8, .7, .4).la(-.8, .4, -.5).head(.2, 0, 0),
			LAND = Mime.REST.rl(.7, -1, -.7).ll(-.7, -1, .7).bend(.95).ra(.2, -.58, .81).la(-.8, -.1, -.7).head(.5, 0, 0), RAISE = WIDE.bend(-.1).ra(.6, 1, .1).la(-.6, 1, .1).head(.3, 0, 0),
			GUARD = Mime.REST.twist(-.25).bend(.1).ra(.3, 0, 1).la(-.3, -.2, .9).rl(.35, -1, -.5).ll(-.35, -1, .5), STAGGER = Mime.REST.rl(.7, -1, -.4).ll(-.7, -1, .4).bend(.4).ra(1, .1, .3).la(-1, .2, .2);
	private static final Mime.Keys HIM = new Mime.Keys().at(0, HOLD).at(BREAK[0] - .3, HOLD).at(BREAK[0], PULL, Mime.IN).at(4.45, PULL).at(HOP - .12, CROUCH).at(HOP + .15, LEAP, Mime.OUT)
			.at(TOUCH - .1, LEAP).at(TOUCH, LAND, Mime.IN).at(7.9, LAND).at(8.7, RAISE).at(9.5, RAISE).at(10.3, READY),
			YOU = new Mime.Keys().at(7, GUARD).at(7.4, STAGGER).at(8.6, STAGGER).at(9.4, GUARD);
	private final StageWorld world = new StageWorld(), middle = new StageWorld();
	/** The one he jumps off, and the others in the order they break. */
	private int last = 1;
	private List<Integer> others = List.of();
	private double[] cut = { 0, 0 };
	/** From the middle to that last one. */
	private Vec3 e = v(1, 0, 0), f = v(0, 0, 1);
	private int broken, hidden;

	@Override
	public void begin(Stage.Cast c) {
		int alive = c.extra() & MasterArena.ALL & ~1;
		others = new ArrayList<>();
		last = MasterScenes.last(alive);
		for (int i : new int[] { 4, 5, 2, 3, 6, 1 }) {
			if (i != last && (alive >> i & 1) != 0) {
				others.add(i);
			}
		}
		cut = MasterScenes.cut(Integer.bitCount(alive));
		e = at(last).multiply(1, 0, 1).normalize();
		f = v(-e.z, 0, e.x);
		broken = hidden = 0;
	}

	@Override
	public void end() {
		if ((broken >> last & 1) != 0) {
			world.forget(); // (the server takes them away for good)
		} else {
			world.restore();
		}
		middle.restore();
	}

	@Override
	public double length() {
		return END - cut[1] + cut[0];
	}

	/** The scene's own time for a time since it began, and back (-1: that part is not played). */
	private double own(double t) {
		return t < cut[0] ? t : t + cut[1] - cut[0];
	}

	private double played(double x) {
		return x < cut[0] ? x : x < cut[1] ? -1 : x - cut[1] + cut[0];
	}

	private static Vec3 at(int i) {
		return MasterArena.piece(Vec3.ZERO, i);
	}

	/** Along the way to the last piece, up, and across it. */
	private Vec3 q(double x, double y, double z) {
		return v(e.x * x + f.x * z, y, e.z * x + f.z * z);
	}

	/** When piece {@code i} breaks. */
	private double breaks(int i) {
		int n = others.indexOf(i);
		return i == last ? B4 : n < 0 ? -1 : n < 3 ? BREAK[n] : BREAK[n - 3] + .3;
	}

	private static double sink(double t) {
		double lurch = t > TOUCH && t < TOUCH + 1 ? -.9 * Math.sin((t - TOUCH) * Math.PI) : 0;
		return lurch - 2.6 * smooth(7.1, 8.4, t) * (1 - smooth(LOCK - .05, LOCK + .5, t));
	}

	private Vec3 from() {
		return at(last).subtract(e.scale(5.5)).subtract(f);
	}

	private Vec3 to() {
		return q(3.4, 0, -.4);
	}

	private Vec3 jump(double u) {
		return from().lerp(to(), u).add(0, Math.sin(u * Math.PI) * 5.2, 0);
	}

	private Vec3 him(double t) {
		return t < HOP ? from() : t < TOUCH ? jump(seg(t, HOP, TOUCH)) : to();
	}

	@Override
	public Stage.Shot camera(Stage.Cast c, double played) {
		double t = own(played), yb = sink(t);
		Vec3 shake = Stage.shake(t, BREAK[0], others.isEmpty() ? 0 : 2.2, .9, BREAK[1], 2.4, .9, BREAK[2], 2.6, 1.1, B4, 1.8, .8, TOUCH, 1.1, .6, LOCK, 2.6, 1);
		if (t < 1.95) {
			double u = t / 1.95;
			return Stage.Shot.at(q(-4 + 3 * u, 17, 60 - 3 * u), v(0, 1, 0), 56, .03, shake);
		}
		if (t < 4.45) { // under the next ones, from outside
			boolean second = t >= 3.15;
			int i = others.size() > (second ? 2 : 1) ? others.get(second ? 2 : 1) : last;
			Vec3 p = at(i), out = p.multiply(1, 0, 1).normalize(), side = v(-out.z, 0, out.x);
			double u = second ? seg(t, 3.15, 4.45) : seg(t, 1.95, 3.15);
			return second ? Stage.Shot.at(p.add(out.scale(9)).add(side.scale(4)).add(0, -27, 0), p.add(0, -2 - 8 * u, 0), 68, .12, shake)
					: Stage.Shot.at(p.add(out.scale(24)).add(side.scale(8)).add(0, -2 + u, 0), p.add(0, -4 - 5 * u, 0), 58, -.08, shake);
		}
		if (t < 5.15) {
			return Stage.Shot.at(from().add(q(-3.6, .6, 3.4)), from().add(0, 1.2, 0), 52, -.06, shake);
		}
		if (t < 6.75) {
			double u = seg(t, 5.15, 6.75);
			Vec3 m = him(t);
			return Stage.Shot.at(m.add(q(-4.2 + 2.2 * u, -.9 + .3 * u + 1.6 * smooth(.7, 1, u), 4.6)), m.add(q(-.3, .95, 0)), 56, .07, shake);
		}
		if (t < 7.75) {
			return Stage.Shot.at(to().add(q(-5.2, .9 + yb, 4.2)), to().add(0, .9 + yb, 0), 54, -.05, shake);
		}
		if (t < 9.35) {
			return Stage.Shot.at(q(13 - 3 * seg(t, 7.75, 9.35), -13, 26), v(0, -6.5, 0), 60, .04, shake);
		}
		double u = seg(t, 9.35, END), a = 1.9 - .5 * u, r = lerp(10, 60, u * u * .4 + u * .6);
		return Stage.Shot.at(q(Math.cos(a) * r, lerp(2.2, 13, u), Math.sin(a) * r), v(0, lerp(1.2, -1, u), 0), 52, 0, shake);
	}

	// ---------------------------------------------------------------- what there is to see

	@Override
	public void draw(Stage s, Stage.Cast c) {
		double t = own(s.t), yb = sink(t);
		int day = LightTexture.pack(0, 15);
		BlockPos where = BlockPos.containing(s.world(Vec3.ZERO));
		world(s, t);
		// the middle one hides its real self, a column or so a frame, before it moves
		boolean still = t < TOUCH || t > LOCK + .6;
		PieceMesh.whole(s.level, where, 0).draw(s, v(0, yb + (still ? .015 : 0), 0), f.x * .018 * yb, 0, f.z * .018 * yb, still ? 1.003f : 1, day);
		List<Integer> all = new ArrayList<>(others);
		all.add(last);
		for (int i : all) {
			double b = breaks(i), u = t - b;
			Vec3 p = at(i);
			if (u < 0) {
				if (i == last && (c.extra() >> last & 1) == 0) {
					PieceMesh.whole(s.level, where, i).draw(s, p, 0, 0, 0, 1, day);
				}
				PieceMesh.lumps(s.level, where, i); // (made ready)
				continue;
			}
			if (u < 6.5) {
				List<PieceMesh> l = PieceMesh.lumps(s.level, where, i);
				for (int n = 0; n < l.size(); n++) {
					Vec3 h = l.get(n).middle, d = h.multiply(1, 0, 1).lengthSqr() < 1.0e-4 ? v(1, 0, 0) : h.multiply(1, 0, 1).normalize();
					double r = Stage.hash(i * 20 + n, 1), w = 3 + 4 * r;
					l.get(n).draw(s, p.add(h).add(d.x * w * u, (2.5 * r + 1.5) * u - 5.5 * u * u, d.z * w * u), d.z * u * (.5 + r), (r - .5) * u, -d.x * u * (.5 + r), 1, day);
				}
			}
			Vec3 mid = p.add(0, -3, 0);
			s.dust(mid, u, 15, 1.9, 5, 70, 3, .6, 0x6B7085, i);
			s.chunks(mid, u, new Stage.Burst(70, .95, 11, 12, 4.2, 14, -1.0e9, 5, Vec3.ZERO), i, Blocks.STONE, Blocks.DIRT, Blocks.COBBLESTONE, Blocks.GRASS_BLOCK, Blocks.ANDESITE);
			s.sparks(mid, u, 90, 40, 1.3, .1, 0, i);
			s.glow(mid, 16 * Math.max(.1, 1 - u * .5), .5, .8 * (1 - u * 1.8));
			s.shock(mid, 8 + 40 * (1 - Math.exp(-2.2 * u)), .5, .6 * (1 - u / .8));
		}
		Mime.Rig m = people(s, c, t, yb);
		rings(s, c, m, t, yb);
		s.rubble(v(0, yb - 3, 0), MasterArena.radius(0), 18, 70, 60);
		if (t >= LOCK) {
			double u = t - LOCK;
			s.shock(v(0, -5, 0), 14 + 60 * (1 - Math.exp(-2 * u)), 1.4, 1 - u / 1.4);
			s.sparks(v(0, -5, 0), u, 120, 50, 1.4, .1, 0, 9);
		}
	}

	private void world(Stage s, double t) {
		Vec3 mid = s.world(Vec3.ZERO);
		List<Integer> all = new ArrayList<>(others);
		all.add(last);
		for (int i : all) {
			if (t >= breaks(i) && (broken >> i & 1) == 0) {
				broken |= 1 << i;
				world.hide(s.level, mid, i);
			}
		}
		if (t < TOUCH) {
			int w = StageWorld.width(0), columns = 2 * w + 1;
			while (hidden < columns && hidden < Math.max(t < HOP ? 0 : 1, (t - HOP) / (TOUCH - .2 - HOP) * columns)) {
				middle.hide(s.level, mid, 0, hidden++ - w);
			}
		} else if (t > LOCK + 1) {
			middle.restore(140); // behind the drawn one
		}
	}

	private Mime.Rig people(Stage s, Stage.Cast c, double t, double yb) {
		Vec3 at = him(t).add(0, t >= TOUCH ? yb * 1.06 : 0, 0);
		boolean air = t >= HOP && t < TOUCH;
		Mime.Rig m = new Mime.Rig(HIM.get(t), at, Stage.facing(-e.x, -e.z), air);
		s.figure(c.master(), m);
		if (!air) {
			s.shadow(at, .5);
		}
		for (int h = 0; h < 2; h++) {
			Vec3 p = h == 0 ? m.rightHand() : m.leftHand();
			s.glow(p, .45, .55, .8);
			s.bolt(p, p.add(Stage.noise(t * 9, h) * .5, .3 * Stage.noise(t * 8, h + 2), Stage.noise(t * 7, h + 5) * .5), .012, .1, .8, h, 6);
		}
		if (t >= HOP && t < TOUCH + .25) {
			Vec3[] tail = new Vec3[16];
			for (int k = 0; k < 16; k++) {
				tail[k] = jump(clamp(seg(t, HOP, TOUCH) - k * .02)).add(0, .9, 0);
			}
			s.strands(tail, .45, .9 * (1 - smooth(TOUCH, TOUCH + .25, t)), 3, 2);
		}
		for (int i = 0; i < c.fighters().size(); i++) {
			Vec3 p = q(-5.2, yb * .91, 1.2 + Stage.Cast.beside(i));
			s.shadow(p, .5);
			s.figure(c.fighters().get(i), new Mime.Rig(YOU.get(t), p, Stage.facing(e.x, e.z), false));
		}
		if (t >= TOUCH) {
			double u = t - TOUCH;
			Vec3 p = to().add(0, yb + .1, 0);
			s.shock(p, .4 + 9 * (1 - Math.exp(-3 * u)), .4, 1 - u);
			s.dust(p, u, 6, .4, 1.2, 40, 1.6, .5, 0x73788C, 3);
			s.chunks(p, u, Stage.Burst.of(24, .3, 5, 7, 1.4).floor(yb), 4, Blocks.GRASS_BLOCK, Blocks.STONE, Blocks.DIRT);
		}
		return m;
	}

	/** Under every piece one small ring races round and is the energy ring that holds it; when the piece breaks it flies to the last platform. */
	private void rings(Stage s, Stage.Cast c, Mime.Rig m, double t, double yb) {
		Vec3 up = v(0, 1, 0);
		double weak = smooth(TOUCH, 8.2, t) * (t < LOCK ? 1 : 0), r0 = MasterArena.radius(0) + .7;
		double w = 1 - .55 * weak * (Stage.hash(3, Mth.floor(t * 14)) > .5 ? 1 : .4);
		s.band(v(0, yb - 1.9, 0), up, r0, 4, Stage.turned(t, 0, 22), 1, 1 - .45 * weak, .42, EnergyRing.METAL, w, 0);
		s.holdRock(v(0, yb - 1.9, 0), r0, 0, w * .7);
		for (int r = 4; r < 10; r++) {
			int i = r - 3, dir = r % 2 == 0 ? 1 : -1, n = r;
			double b = breaks(i), hr = MasterArena.radius(i) + .7, deep = 4 + (r - 4) * 1.7, wide = MasterArena.radius(0) * Math.pow(1 - Math.min(.97, (deep - 1) / 14.5), .62) + 1.8;
			double d0 = 7.55 + r % 4 * .22, d1 = LOCK - .22 + r % 4 * .03;
			Vec3 belt = at(i).add(0, -1.9, 0), dock = v(0, yb - deep, 0);
			boolean arm = b < 0; // its piece went before: it is on his arm
			if (arm ? t < d0 : t < b) {
				if (arm) {
					s.armRings(m, k -> k == n, .8, 0);
				} else {
					double flick = t < b - .9 ? 1 : .35 + .65 * (Stage.hash(i, Mth.floor(t * 16)) > .45 ? 1 : 0);
					s.band(belt, up, hr, 1, spin(t, r), dir, 1 - .6 * smooth(b - .5, b, t), .42, EnergyRing.METAL, flick, r);
					s.holdRock(belt, hr, r, flick * .9);
				}
			} else if (t < d1) {
				Vec3 slot = m.slot(r);
				s.flyer(x -> {
					double o = own(x);
					Vec3 a = Stage.circle(belt, up, hr, spin(Math.min(o, b), n) * dir);
					double way = Math.atan2(belt.z, belt.x) + (o - b) * 3 * dir, far = lerp(Math.hypot(belt.x, belt.z), 23, smooth(0, 2, o - b));
					Vec3 orb = v(Math.cos(way) * far, -2 + 6 * Math.sin((o - b) * 1.3 + n), Math.sin(way) * far);
					Vec3 now = arm ? slot : a.lerp(orb, Mime.IO.applyAsDouble(seg(o, b, b + .9)));
					return now.lerp(Stage.circle(dock, up, wide, spin(o, n) * dir), Mime.IO.applyAsDouble(seg(o, d0, d1)));
				}, arm ? lerp(.166, EnergyRing.METAL, seg(t, d0, d0 + .4)) : EnergyRing.METAL, r, played(arm ? d0 : Math.max(b, cut[1] > b && cut[0] <= b ? cut[1] : b)), .5);
			} else {
				s.band(dock, up, wide, 1, spin(t, r), dir, lerp(.25, 1, smooth(d1, LOCK + .15, t)), .42, EnergyRing.METAL, 1, r);
				s.holdRock(dock, wide, r, .7 * smooth(d1, LOCK, t));
			}
		}
	}

	private static double spin(double t, int r) {
		return Stage.turned(t, 0, 22 + r % 3) + r * 2.3;
	}

	// ---------------------------------------------------------------- the screen

	@Override
	public double[][] impacts() {
		return new double[][] { { others.isEmpty() ? -9 : played(BREAK[0]), BLACK, WHITE }, { played(BREAK[2]) < 0 ? -9 : played(BREAK[2]), WHITE, BLACK }, { played(TOUCH), WHITE },
				{ played(LOCK), BLACK, WHITE } };
	}

	@Override
	public double fade(double t) {
		return t < .3 ? t / .3 : t > length() - .5 ? (length() - t) / .5 : 1;
	}

	@Override
	public Line line() {
		return new Line("hud.projecthero.shang_chi.scene.5", played(10.3), played(10.6), played(12.6), played(12.9));
	}

	@Override
	public Cue[] cues() {
		List<Cue> all = new ArrayList<>();
		for (int i = 0; i < others.size(); i++) {
			double b = played(breaks(others.get(i)));
			if (b >= 0) {
				all.add(new Cue(b, SoundEvents.GENERIC_EXPLODE.value(), 1.5f, .5f + .05f * i));
				all.add(new Cue(b + .1, SoundEvents.DEEPSLATE_BREAK, 1.6f, .5f));
			}
		}
		all.add(new Cue(played(HOP), SoundEvents.WIND_CHARGE_BURST.value(), 1f, .8f));
		all.add(new Cue(played(5.3), SoundEvents.ELYTRA_FLYING, .5f, 1.3f));
		all.add(new Cue(played(B4), SoundEvents.GENERIC_EXPLODE.value(), 1.5f, .5f));
		all.add(new Cue(played(TOUCH), SoundEvents.MACE_SMASH_GROUND, 1.4f, .7f));
		all.add(new Cue(played(7.2), SoundEvents.WARDEN_DIG, 1.4f, .5f));
		all.add(new Cue(played(7.6), SoundEvents.TRIDENT_RIPTIDE_1.value(), 1f, .8f));
		all.add(new Cue(played(LOCK), SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.8f, .6f));
		all.add(new Cue(played(LOCK), SoundEvents.BEACON_POWER_SELECT, 1.4f, .6f));
		return all.toArray(new Cue[0]);
	}
}
