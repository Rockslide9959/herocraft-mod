import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.util.*;
import java.util.List;
import javax.imageio.ImageIO;

/**
 * v0.18.2 Saiyan hair models, PREVIEW ONLY (see README.md). Every style is carved out of cubes on the skin's own pixel grid: locks are
 * curved, tapering solids (a bezier spine, a width and a depth) sampled into voxels, then shaded like pixel art from a 6-colour ramp.
 *   java HairLab.java <steve.png> <alex.png> <outDir> [style]     -> previews + models/<style>.bin
 * Layout frame (skin pixels): x = the wearer's LEFT, y = up (0 chin, 8 crown), z = forward. The head is x,z -4..4, y 0..8.
 */
public class HairLab {
	static double VS = 0.5;

	static final class Lock {
		double[] p0, p1, p2, p3, broad;
		double w, d, belly = 0.35, tone = 0;
	}

	static final class Style {
		final String id, label;
		final int[] ramp; // dark -> light
		final List<Lock> locks = new ArrayList<>();
		double side = 1.5, nape = 0.0, templeY = 4.0, hairline = 6.0;
		boolean peak, bare;
		Map<Long, int[]> vox = new HashMap<>();

		Style(String id, String label, int... ramp) {
			this.id = id;
			this.label = label;
			this.ramp = ramp;
		}

		/** A lock from root to tip, bowing by b at its middle. */
		Lock k(double rx, double ry, double rz, double tx, double ty, double tz, double bx, double by, double bz, double w, double d) {
			Lock l = new Lock();
			l.p0 = v(rx, ry, rz);
			l.p3 = v(tx, ty, tz);
			l.p1 = v(rx + (tx - rx) * .33 + bx, ry + (ty - ry) * .33 + by, rz + (tz - rz) * .33 + bz);
			l.p2 = v(rx + (tx - rx) * .67 + bx, ry + (ty - ry) * .67 + by, rz + (tz - rz) * .67 + bz);
			l.w = w;
			l.d = d;
			// the broad side lies round the head: perpendicular to both the lock and the way out of the head
			double[] out = sub(mid(l.p0, l.p3), v(0, 4, 0));
			double[] b = cross(sub(l.p3, l.p0), out);
			l.broad = len(b) < .5 ? v(1, 0, 0) : norm(b);
			locks.add(l);
			return l;
		}

		/** The same with its mirror (nudged by j so it never looks stamped). */
		/** The roots of a swept-back brow: short locks rising off the hairline, so a bare forehead never ends in a flat band. */
		void brow(double h) {
			double[] xs = { -3.5, -2.0, -.5, 1.0, 2.5, 3.7 };
			for (int i = 0; i < xs.length; i++) {
				Lock l = k(xs[i], 5.9 + (i % 2) * .4, 4.3, xs[i] * 1.2 + .3, 9.6 + h + (i * 7 % 3) * .8, 3.6, 0, 0, .8, 1.15, .7);
				l.broad = v(1, 0, 0);
				l.tone = .7;
			}
		}

		void temple(double out, double up, double back) {
			m(3.9, 6.4, 2.6, 4.6 + out, 6.4 + up, back, .9, .3, .9, 1.7, 1.3, .5);
			Lock a = k(4.2, 6.6, 3.0, 4.6, 3.0, 2.9, .5, .2, .4, 1.1, .6), b = k(-4.2, 6.6, 3.0, -4.6, 3.4, 2.9, -.5, .2, .4, 1.1, .6);
			a.broad = b.broad = v(0, 0, 1);
		}

		void m(double rx, double ry, double rz, double tx, double ty, double tz, double bx, double by, double bz, double w, double d, double j) {
			k(rx, ry, rz, tx, ty, tz, bx, by, bz, w, d);
			k(-rx, ry, rz, -tx + j * .4, ty + j, tz - j * .5, -bx, by, bz, w, d);
		}

		/** A bang lying on the forehead: from the hairline down to (x, y). */
		Lock bang(double rx, double tx, double ty, double w, double lift) {
			Lock l = k(rx, 8.6, 3.4, tx, ty, 4.6, (rx - tx) * .25, .7, 1.1 + lift, w * 1.5, 1.05);
			l.broad = v(1, 0, 0);
			l.belly = .45;
			return l;
		}
	}

	// ------------------------------------------------------------------ the styles

	static final int[] GOLD = { 0x9A5A10, 0xC98318, 0xEDAE24, 0xFFD23C, 0xFFE878, 0xFFF9CC };

	static List<Style> styles() {
		List<Style> a = new ArrayList<>();
		Style s = new Style("ssj", "Super Saiyan", GOLD);
		ssjShape(s);
		a.add(s);

		s = new Style("ssj2", "Super Saiyan 2", 0x8E5A08, 0xC58A12, 0xEFB91E, 0xFFDD38, 0xFFF07E, 0xFFFDDC);
		ssj2Shape(s);
		a.add(s);

		s = new Style("ssj3", "Super Saiyan 3", 0x8F5208, 0xBE7A12, 0xE6A41E, 0xFFCB34, 0xFFE36A, 0xFFF6BE);
		ssj3Shape(s);
		a.add(s);

		s = new Style("ssj4", "Super Saiyan 4", 0x100C12, 0x19131B, 0x261C26, 0x372731, 0x4E333C, 0x6B4049);
		ssj4Shape(s);
		a.add(s);

		s = new Style("ssg", "Super Saiyan God", 0x5E0A1E, 0x8E1230, 0xBE1E40, 0xE2345A, 0xF7607C, 0xFFA3AE);
		baseShape(s, 0);
		a.add(s);

		s = new Style("ssb", "Super Saiyan Blue", 0x0B4A86, 0x1272BC, 0x1E9BE2, 0x3CC4F8, 0x82E4FF, 0xDCFAFF);
		ssjShape(s);
		a.add(s);

		s = new Style("ui_sign", "Ultra Instinct Sign", 0x0C0E16, 0x171B28, 0x262D40, 0x3D4860, 0x72829E, 0xBCCBE0);
		baseShape(s, 1);
		a.add(s);

		s = new Style("ui", "Mastered Ultra Instinct", 0x5F6A80, 0x8C98AE, 0xB4BFD0, 0xD6DEE8, 0xEEF3F8, 0xFFFFFF);
		baseShape(s, 2);
		a.add(s);
		// v0.18.7: Vegeta's hair, ONE shape in every palette (user: "his hair stays the same regardless of form")
		int[][] vr = { { 0x07070A, 0x0E0E14, 0x18181F, 0x24242E, 0x363642, 0x55556A }, GOLD,
				{ 0x8E5A08, 0xC58A12, 0xEFB91E, 0xFFDD38, 0xFFF07E, 0xFFFDDC }, { 0x8F5208, 0xBE7A12, 0xE6A41E, 0xFFCB34, 0xFFE36A, 0xFFF6BE },
				{ 0x0E0807, 0x190D0C, 0x281311, 0x3C1B17, 0x58261F, 0x7C372B }, { 0x5E0A1E, 0x8E1230, 0xBE1E40, 0xE2345A, 0xF7607C, 0xFFA3AE },
				{ 0x0B4A86, 0x1272BC, 0x1E9BE2, 0x3CC4F8, 0x82E4FF, 0xDCFAFF }, { 0x0C0E16, 0x171B28, 0x262D40, 0x3D4860, 0x72829E, 0xBCCBE0 },
				{ 0x5F6A80, 0x8C98AE, 0xB4BFD0, 0xD6DEE8, 0xEEF3F8, 0xFFFFFF } };
		String[] vn = { "base", "ssj", "ssj2", "ssj3", "ssj4", "ssg", "ssb", "ui_sign", "ui" };
		for (int i = 0; i < vn.length; i++) {
			s = new Style("veg_" + vn[i], "Vegeta (" + vn[i] + ")", vr[i]);
			if (vn[i].equals("ssj3")) vegetaSsj3Shape(s); // v0.18.7: his own bigger, spikier SSJ3
			else if (vn[i].equals("ssj4")) vegetaSsj4Shape(s); // v0.18.7: GT's fuller SSJ4 with the long back spikes
			else vegetaShape(s);
			a.add(s);
		}
		return a;
	}

	/**
	 * v0.18.7 Vegeta (reshaped after the user: "The hair is too tall. Make the shape of the hair more similar to the reference images"):
	 * one cohesive flame about a head tall above the hairline -- wide at the temples, the sides fanned out in a V, every tip leaning back,
	 * a few big spikes rather than many thin ones. A bare high forehead under a deep widow's peak, a wide fan at the back that never
	 * hangs down the neck; the hairline itself is {@link #vegetaScalp}'s.
	 */
	static void vegetaShape(Style s) {
		// the front: off the peak, arcing up and well back (no fringe)
		s.k(0, 7.4, 3.3, 0, 15.2, -3.6, 0, .2, .7, 2.8, 2.2);
		s.m(2.1, 7.3, 2.9, 2.2, 13.4, -3.4, .3, 0, .6, 2.4, 2.0, .5);
		// the V: the temples flaring out and up, then a lower flare beside them
		s.m(3.6, 6.7, 1.2, 5.1, 11.0, -2.4, .35, -.4, .3, 2.2, 1.9, -.5);
		s.m(3.9, 6.0, -1.0, 5.0, 8.8, -3.8, .3, -.4, 0, 1.9, 1.7, .4);
		// the crown: the tallest point (about 1.1 heads above the hairline), leaning back
		s.k(0, 8, -.8, 0, 16.4, -5.4, 0, .3, .4, 3.2, 2.5);
		s.m(2.1, 7.9, -1.4, 2.8, 14.2, -5.6, .4, .2, .3, 2.7, 2.2, -.6);
		// the back: a wide fan of big spikes swept back and out, the lowest still above the nape
		s.k(0, 6.4, -3.8, 0, 13.2, -8.0, 0, .2, -.3, 2.8, 2.2);
		s.m(2.9, 6.2, -3.3, 4.8, 11.6, -6.8, .4, 0, -.4, 2.5, 2.0, .5);
		s.m(2.3, 4.5, -3.9, 4.8, 8.6, -7.0, .4, -.2, -.4, 2.2, 1.8, -.4);
		s.k(0, 4.4, -4.1, 0, 9.2, -8.2, 0, 0, -.5, 2.4, 1.9);
		// the widow's peak: a few short strands up off a deep M hairline
		double[][] peak = { { 0, 5.6 }, { 1.3, 6.4 }, { -1.3, 6.4 }, { 2.7, 7.0 }, { -2.7, 7.0 } };
		for (double[] q : peak) {
			Lock l = s.k(q[0], q[1], 4.25, q[0] * 1.15, q[1] + 3.4, 2.6, 0, 0, .6, 1.25, .65);
			l.broad = v(1, 0, 0);
			l.tone = .5;
		}
		vegetaScalp(s);
		s.hairline = 7.0;
		s.templeY = 4.0; // v0.18.7 (user): the hairline starts where Goku's does, at the temples
		s.side = 1.5; // and down the sides to the ear, like Goku's
		s.nape = 0; // v0.18.7 (user): the hair covers the back of the head down to the nape
		s.bare = true;
		s.peak = true;
	}

	/**
	 * v0.18.7 (user: "for super saiyan 3 with vegetas hair ... his hair basically just gets bigger and gets spikier"): Vegeta's own SSJ3 --
	 * his flame grown into a huge fan of long, sharp spikes sweeping up and far back, about twice the head's width, reaching a head-length
	 * behind it. The widow's peak and the bare forehead stay; no long mane.
	 */
	static void vegetaSsj3Shape(Style s) {
		// the front: off the peak, up and back
		s.k(0, 7.4, 3.3, 0, 19.0, -4.6, 0, .4, 1.0, 3.0, 2.4);
		s.m(2.1, 7.3, 2.9, 3.6, 17.6, -4.4, .5, 0, .8, 2.7, 2.2, .6);
		// the sides: a sunburst of spikes fanning out and back
		s.m(3.6, 6.8, 1.2, 8.8, 14.8, -3.8, 1.2, -.3, .3, 2.6, 2.0, -.6);
		s.m(3.9, 6.0, -.8, 10.2, 10.6, -5.8, 1.0, -.4, 0, 2.4, 1.9, .5);
		s.m(3.9, 4.8, -2.4, 9.4, 6.8, -8.2, .8, -.2, -.4, 2.1, 1.7, -.4);
		// the crown: the tallest, leaning well back
		s.k(0, 8, -.8, 0, 20.4, -8.4, 0, .4, .4, 3.4, 2.7);
		s.m(2.1, 7.9, -1.4, 5.4, 19.2, -9.2, .6, .3, .2, 3.0, 2.4, -.6);
		s.m(3.0, 7.6, -2.4, 9.2, 17.2, -9.8, 1.0, .2, 0, 2.8, 2.2, .5);
		// the back: a wide fan reaching far behind the head
		s.k(0, 6.4, -3.8, 0, 15.4, -14.2, 0, .4, -.4, 3.0, 2.4);
		s.m(2.9, 6.2, -3.3, 7.4, 14.6, -13.2, .8, .2, -.4, 2.8, 2.2, .6);
		s.m(3.6, 5.2, -3.0, 10.4, 11.6, -11.4, 1.0, 0, -.4, 2.5, 2.0, -.5);
		s.k(0, 4.4, -4.1, 0, 9.6, -14.4, 0, 0, -.5, 2.6, 2.0);
		s.m(2.3, 4.5, -3.9, 6.6, 7.6, -13.4, .6, -.2, -.4, 2.3, 1.8, .4);
		vegetaPeak(s);
		vegetaScalp(s);
		s.hairline = 7.0;
		s.templeY = 4.0; // v0.18.7 (user): the hairline starts where Goku's does, at the temples
		s.side = 1.5; // and down the sides to the ear, like Goku's
		s.nape = 0; // v0.18.7 (user): the hair covers the back of the head down to the nape
		s.bare = true;
		s.peak = true;
	}

	/**
	 * v0.18.7 (user: "tweak vegetas super saiyan 4 hair a little"): GT's SSJ4 Vegeta -- his flame a little fuller and longer, long spikes
	 * at the back reaching down to the neck, and a strand at each temple. Coloured near-black with a red-brown sheen.
	 */
	static void vegetaSsj4Shape(Style s) {
		s.k(0, 7.4, 3.3, 0, 16.4, -3.8, 0, .2, .8, 2.9, 2.3);
		s.m(2.1, 7.3, 2.9, 2.6, 14.6, -3.6, .3, 0, .6, 2.6, 2.1, .5);
		s.m(3.6, 6.7, 1.2, 5.6, 11.8, -2.8, .4, -.4, .3, 2.3, 1.9, -.5);
		s.m(3.9, 6.0, -1.0, 5.4, 9.2, -4.4, .3, -.4, 0, 2.0, 1.7, .4);
		s.k(0, 8, -.8, 0, 17.4, -6.2, 0, .3, .4, 3.3, 2.6);
		s.m(2.1, 7.9, -1.4, 3.2, 15.4, -6.4, .4, .2, .3, 2.8, 2.3, -.6);
		s.k(0, 6.4, -3.8, 0, 13.6, -8.8, 0, .2, -.3, 2.9, 2.3);
		s.m(2.9, 6.2, -3.3, 5.2, 12.2, -7.6, .4, 0, -.4, 2.6, 2.1, .5);
		// the long back spikes, reaching down toward the neck and shoulders
		s.k(0, 4.2, -4.1, 0, -2.4, -7.0, 0, .6, -.8, 2.6, 2.0);
		s.m(2.5, 4.4, -3.9, 4.8, -1.4, -6.4, .5, .5, -.7, 2.3, 1.8, .4);
		s.m(3.7, 5.0, -2.4, 6.0, 1.0, -5.0, .5, .4, -.4, 2.0, 1.6, -.4);
		// a strand down each temple, in front of the ear
		Lock a = s.k(3.7, 6.8, 3.0, 4.5, 2.4, 3.6, .4, 0, .4, 1.2, .8), b = s.k(-3.7, 6.8, 3.0, -4.5, 2.8, 3.6, -.4, 0, .4, 1.2, .8);
		a.broad = b.broad = v(0, 0, 1);
		vegetaPeak(s);
		vegetaScalp(s);
		s.hairline = 7.0;
		s.templeY = 4.0; // v0.18.7 (user): the hairline starts where Goku's does, at the temples
		s.side = 1.5; // and down the sides to the ear, like Goku's
		s.nape = 0; // v0.18.7 (user): the hair covers the back of the head down to the nape
		s.bare = true;
		s.peak = true;
	}

	/**
	 * v0.18.7 (user: "vegetas hair starts too high up on the players head, it look like it starts growing out from above his ears. make it
	 * start down at the same place where gokus hair starts"): the scalp shell comes down to Goku's height (templeY 4, sides 1.5, nape 0) and
	 * these locks grow out of it low on the sides and the back, sweeping up and back into the flame, so it reads as one mass growing from
	 * the scalp instead of a cap sitting on top. A thin sideburn in front of each ear; the forehead and widow's peak stay bare.
	 */
	static void vegetaScalp(Style s) {
		// in front of the ear: a thin sideburn rising into the temple flare
		Lock a = s.k(4.15, 3.6, 3.0, 4.5, 7.4, 1.6, .2, 0, .2, 1.1, .7), b = s.k(-4.15, 3.8, 3.0, -4.5, 7.6, 1.6, -.2, 0, .2, 1.1, .7);
		a.broad = b.broad = v(0, 0, 1);
		// above and behind the ear: low side locks swept up and back into the side flares
		s.m(4.05, 3.0, 1.0, 4.6, 8.0, -2.6, .15, -.2, .2, 1.5, .8, .3);
		s.m(4.05, 2.4, -1.6, 4.6, 7.2, -5.0, .15, -.2, -.2, 1.6, .9, -.3);
		// the back, from the nape up into the back fan
		s.m(2.6, .9, -4.1, 4.2, 6.4, -6.6, .3, 0, -.4, 1.9, 1.3, .3);
		s.k(0, .7, -4.2, 0, 6.6, -7.2, 0, 0, -.4, 2.1, 1.4);
		s.m(3.9, 1.4, -3.2, 4.9, 5.6, -5.6, .3, 0, -.3, 1.5, 1.1, -.2);
	}

	/** Vegeta's widow's peak: a few short strands up off a deep M hairline. */
	static void vegetaPeak(Style s) {
		double[][] peak = { { 0, 5.6 }, { 1.3, 6.4 }, { -1.3, 6.4 }, { 2.7, 7.0 }, { -2.7, 7.0 } };
		for (double[] q : peak) {
			Lock l = s.k(q[0], q[1], 4.25, q[0] * 1.15, q[1] + 3.4, 2.6, 0, 0, .6, 1.25, .65);
			l.broad = v(1, 0, 0);
			l.tone = .5;
		}
	}

	/** Goku's Super Saiyan: one flame standing on the head, swept up and a little back, a heavy fringe. */
	static void ssjShape(Style s) {
		s.k(0, 7, 0, .6, 18.5, -4.5, 0, 1, 1.6, 2.9, 2.4);
		s.m(2.2, 7, 1.2, 5.2, 16.2, -2.2, 1.2, .8, 1.2, 2.4, 2.0, -.9);
		s.m(3.4, 6.6, -.6, 8.6, 13.6, -2.8, 1.5, -.4, 0, 2.3, 1.9, .8);
		s.m(3.8, 5, .2, 9.2, 10.0, -2.2, 1.2, -.9, 0, 1.9, 1.6, -.8);
		s.m(1.8, 7, -2.6, 3.4, 17.0, -8.0, .6, 1, -1.0, 2.5, 2.1, .6);
		s.k(0, 6.5, -3.4, -.4, 14.6, -10.6, 0, .2, -1.4, 2.6, 2.1);
		s.m(3.2, 5.6, -3.0, 7.0, 12.6, -7.6, 1.2, -.4, -1.0, 2.3, 1.9, .9);
		s.m(2.0, 3.8, -3.8, 3.6, 9.2, -9.4, .4, -.8, -1.0, 2.2, 1.7, -.8);
		s.m(3.4, 2.8, -3.2, 6.4, 6.6, -6.8, .8, -.8, -.4, 1.7, 1.4, .6);
		s.k(0, 2.6, -4, .4, 6.4, -8.6, 0, -.8, -.6, 2.0, 1.5);
		// front row standing up off the hairline
		s.k(-1.2, 7.4, 3.2, -2.0, 13.6, 1.6, -.3, .4, 1.4, 1.9, 1.5);
		s.k(1.7, 7.4, 3.0, 2.6, 12.6, 1.8, .5, .2, 1.4, 1.8, 1.4);
		s.bang(-1.7, -.5, 3.6, 1.5, .4);
		s.bang(1.1, 1.5, 5.0, 1.25, .25);
		s.bang(-3.4, -3.7, 4.4, 1.15, .1);
		s.bang(3.2, 3.7, 4.6, 1.2, .1);
		s.temple(2.6, 5.2, -.6);
	}

	/** Super Saiyan 2: stiffer, taller, narrower spikes standing nearly straight up; a bare forehead and one thin strand. */
	static void ssj2Shape(Style s) {
		s.k(.2, 7, .2, .8, 21.6, -2.6, 0, 0, .8, 2.2, 1.9);
		s.m(1.9, 7, 1.0, 3.6, 18.4, -.6, .5, 0, .8, 1.9, 1.7, 1.3);
		s.m(3.2, 6.8, .2, 6.9, 15.8, -1.2, .7, -.4, .2, 1.8, 1.6, -1.2);
		s.m(3.8, 5.4, 0, 8.4, 11.6, -1.4, .8, -.8, 0, 1.6, 1.4, 1.0);
		s.m(1.5, 7, -2.0, 2.4, 19.6, -5.8, .3, .6, -.6, 2.0, 1.8, -1.0);
		s.m(3.2, 6.2, -2.4, 6.4, 15.6, -5.2, .8, -.3, -.6, 1.9, 1.7, .9);
		s.k(0, 6.4, -3.4, .2, 16.4, -8.2, 0, 0, -1.0, 2.1, 1.8);
		s.m(2.2, 4.8, -3.6, 4.6, 12.0, -7.6, .5, -.6, -.8, 1.9, 1.5, -.9);
		s.m(3.5, 3.4, -3.0, 6.8, 8.2, -5.4, .8, -.8, -.2, 1.5, 1.3, .7);
		s.k(0, 3.2, -4, -.3, 9.0, -8.0, 0, -.8, -.6, 1.8, 1.4);
		s.m(1.2, 1.8, -4, 2.0, 5.2, -6.8, .2, -.6, -.3, 1.4, 1.1, .6);
		s.k(-.6, 7.6, 3.2, -1.0, 15.6, 2.0, 0, .2, 1.0, 1.6, 1.4);
		s.k(-2.5, 7.5, 2.8, -4.0, 12.8, 2.4, -.4, 0, .8, 1.4, 1.2);
		s.k(1.9, 7.5, 3.0, 2.8, 14.0, 2.4, .3, 0, .9, 1.5, 1.3);
		Lock l = s.bang(-.9, -1.5, 4.4, .75, .6);
		l.belly = 0;
		s.bang(.5, .9, 5.8, .6, .4);
		s.temple(2.0, 6.6, .4);
		s.hairline = 6.0;
		s.bare = true;
		s.brow(s.peak ? 1.4 : .6);
	}

	/** Super Saiyan 3: the hair pours back off a bare brow and down past the waist, its tips breaking away in steps. */
	static void ssj3Shape(Style s) {
		// swept-back crown
		s.k(0, 7.4, 2.0, .3, 16.6, -5.4, 0, 2.6, 1.4, 2.2, 1.9);
		s.m(1.8, 7.4, 1.8, 4.2, 15.0, -4.6, .9, 2.0, 1.2, 2.1, 1.8, .9);
		s.m(3.4, 6.6, 1.0, 8.2, 12.0, -4.0, 1.3, 1.2, .6, 2.1, 1.8, -.8);
		s.temple(3.6, 2.2, -1.6);
		s.m(3.8, 5.0, 0, 9.2, 5.8, -4.6, 1.6, .9, 0, 1.8, 1.6, .7);
		s.m(1.6, 6.8, -2.0, 3.0, 12.6, -10.0, .4, 2.2, -.8, 2.3, 2.0, -.7);
		// the mane: overlapping tiers of big spikes
		s.m(3.0, 5.0, -3.0, 9.6, 1.0, -8.0, 1.6, 1.4, -1.6, 2.4, 2.1, .9);
		s.k(0, 6.0, -3.6, 0, -1.0, -12.0, 0, 2.4, -2.4, 3.0, 2.4);
		s.m(2.8, 3.0, -3.8, 8.6, -5.0, -8.6, 1.8, 1.0, -1.8, 2.6, 2.1, -1.1);
		s.m(1.4, 2.0, -4.2, 3.4, -8.4, -11.4, .8, 1.2, -2.4, 2.7, 2.2, 1.2);
		s.m(2.6, 0, -4.6, 7.4, -12.4, -7.6, 1.6, 0, -1.6, 2.6, 2.0, 1.2);
		s.k(0, 0, -5.0, .6, -15.0, -10.0, 0, 0, -2.0, 3.0, 2.2);
		s.m(1.8, -4, -5.0, 4.4, -16.2, -6.8, .8, 0, -1.8, 2.5, 1.9, -1.4);
		s.k(0, -6, -5.0, -.4, -18.6, -6.4, 0, 0, -2.0, 2.4, 1.8);
		// the widow's peak strands
		s.bang(-1.5, -2.3, 5.4, .8, .7);
		s.bang(1.5, 2.1, 5.9, .7, .7);
		s.hairline = 6.0;
		s.bare = true;
		s.peak = true;
		s.brow(s.peak ? 1.4 : .6);
	}

	/** Super Saiyan 4: a wild dark mane, high ragged spikes, thick locks falling over both shoulders, a faint red sheen. */
	static void ssj4Shape(Style s) {
		s.k(-.8, 7, .4, -2.6, 16.6, -3.0, -.6, .6, 1.2, 2.3, 1.9);
		s.k(1.6, 7, .6, 5.0, 15.0, -2.4, .8, .8, 1.2, 2.2, 1.8);
		s.m(3.2, 6.6, -.4, 9.2, 12.0, -2.4, 1.4, .4, 0, 2.2, 1.8, .9);
		s.m(3.8, 5.2, -.2, 10.2, 7.4, -2.6, 1.6, .4, 0, 2.0, 1.7, -.8);
		s.k(0, 6.8, -2.6, .8, 14.4, -9.0, 0, 1.2, -1.0, 2.5, 2.0);
		s.m(2.6, 5.6, -3.0, 6.8, 9.6, -8.6, 1.0, .8, -1.0, 2.4, 1.9, 1.0);
		s.m(3.6, 3.6, -2.0, 9.2, 2.6, -5.0, 1.8, .8, -.4, 2.0, 1.7, -.6);
		// down the back, to the shoulder blades
		s.m(2.6, 2.4, -3.8, 7.0, -4.4, -7.6, 1.4, .8, -1.4, 2.3, 1.8, 1.0);
		s.k(0, 3.4, -4.0, .4, -5.6, -9.4, 0, 1.2, -2.0, 2.8, 2.0);
		s.m(1.5, 0, -4.6, 3.6, -9.4, -6.8, .6, 0, -1.6, 2.3, 1.7, -1.4);
		s.k(0, -1, -4.8, -.3, -12.2, -6.2, 0, 0, -1.6, 2.2, 1.6);
		s.temple(3.4, 4.6, .4);
		// the shoulder locks
		s.k(4.2, 4.6, 1.8, 5.2, -6.8, 4.0, 1.4, .4, 1.0, 1.5, 1.2);
		s.k(-4.2, 4.6, 1.8, -5.6, -5.4, 4.0, -1.4, .4, 1.0, 1.6, 1.2);
		s.k(4.4, 3.6, .2, 7.6, -2.4, 2.4, 1.0, .4, .8, 1.3, 1.1);
		s.k(-4.4, 3.6, .2, -8.0, -1.2, 2.2, -1.0, .4, .8, 1.3, 1.1);
		// the front
		s.k(-2.2, 7.5, 2.8, -5.0, 12.6, 2.8, -.4, .6, 1.2, 1.7, 1.4);
		s.k(.6, 7.5, 3.2, 1.2, 13.2, 2.8, 0, .4, 1.2, 1.7, 1.4);
		s.bang(-.8, -.2, 4.6, 1.1, .4);
		s.bang(-2.9, -3.2, 4.4, 1.0, .1);
		s.bang(2.4, 2.9, 5.2, 1.1, .2);
	}

	/**
	 * Goku's own hair: three big spikes thrown up to the wearer's left, a fan falling to the right, a split fringe. lift 0 = God (slim,
	 * softer), 1 = Ultra Instinct Sign (fuller), 2 = Mastered (blown upward).
	 */
	static void baseShape(Style s, int lift) {
		double f = lift == 0 ? .88 : 1.0, up = lift == 0 ? 0 : lift == 1 ? .8 : 2.4;
		// the left fan (viewer's right): three up
		s.k(.6, 7, .2, 4.0, 15.0 + up, -2.4, -.4, 1.6, .6, 2.4 * f, 1.9 * f);
		s.k(2.6, 6.8, 0, 9.0, 13.2 + up, -2.2, .4, 1.6, .4, 2.3 * f, 1.8 * f);
		s.k(3.6, 5.8, -.4, 10.8, 8.8 + up * .9, -2.2, .8, 1.2, 0, 2.0 * f, 1.7 * f);
		s.k(3.8, 4.2, -.6, 8.8, 4.6 + up * .7, -2.4, 1.0, .5, 0, 1.6 * f, 1.4 * f);
		// the right fan: one up, three swept out and down
		s.k(-1.4, 7, .2, -3.8, 14.0 + up * 1.3, -2.6, -.6, 1.4, .6, 2.2 * f, 1.8 * f);
		s.k(-2.8, 6.8, 0, -9.2, 11.0 + up * 1.2, -2.0, -.6, 1.8, .4, 2.2 * f, 1.8 * f);
		s.k(-3.6, 5.8, -.2, -10.6, 6.4 + up * 1.2, -1.8, -.8, 1.8, 0, 2.0 * f, 1.7 * f);
		s.k(-3.8, 4.4, -.6, -8.4, 2.6 + up, -2.0, -1.2, 1.2, 0, 1.6 * f, 1.4 * f);
		// the back
		s.k(0, 7, -2.6, 1.2, 13.4 + up, -8.0, 0, 1.4, -.8, 2.5 * f, 2.0 * f);
		s.m(2.8, 5.8, -3.0, 6.6, 9.8 + up * .8, -7.6, .8, 1.0, -.8, 2.3 * f, 1.8 * f, -1.0);
		s.k(-.6, 6.2, -3.4, -2.6, 11.0 + up, -8.6, -.2, .8, -1.2, 2.3 * f, 1.8 * f);
		s.k(.4, 5.6, -3.8, 1.0, -.4 + up * .4, -6.4, 0, 1.2, -2.0, 2.5 * f, 1.6);
		s.m(2.4, 5.0, -3.8, 5.8, 1.4 + up * .6, -6.0, .8, 1.2, -1.2, 2.2 * f, 1.5, .9);
		s.m(1.6, 3.2, -4.0, 2.8, -1.2 + up * .3, -5.4, .3, .4, -1.0, 1.8 * f, 1.3, -.7);
		// the fringe: a split of long points
		s.k(-.8, 7.6, 3.0, -2.2, 11.6 + up, 2.4, -.2, .6, 1.2, 1.7 * f, 1.4 * f);
		s.k(1.6, 7.6, 3.0, 3.6, 11.8 + up, 2.0, .2, .6, 1.0, 1.7 * f, 1.4 * f);
		s.bang(-1.5, -.7, 3.7, 1.35, .4);
		s.bang(.9, 1.6, 4.8, 1.2, .3);
		s.bang(-3.4, -3.8, 3.8, 1.15, .1);
		s.bang(3.1, 3.7, 4.2, 1.2, .1);
		s.temple(lift == 2 ? 3.4 : 4.2, lift == 2 ? 4.0 : 1.2, -.2);
	}

	// ------------------------------------------------------------------ carving

	static long key(int x, int y, int z) {
		return ((long) (x + 512) << 40) | ((long) (y + 512) << 20) | (z + 512);
	}

	static void carve(Style s) {
		Map<Long, double[]> best = new HashMap<>(); // {q, lock, t, b, n}
		int li = 0;
		for (Lock l : s.locks) {
			int n = 60;
			double[][] c = new double[n + 1][], T = new double[n + 1][], B = new double[n + 1][], N = new double[n + 1][];
			double[] lo = { 99, 99, 99 }, hi = { -99, -99, -99 };
			for (int i = 0; i <= n; i++) {
				double t = i / (double) n, u = 1 - t;
				c[i] = new double[3];
				double[] tan = new double[3];
				for (int a = 0; a < 3; a++) {
					c[i][a] = u * u * u * l.p0[a] + 3 * u * u * t * l.p1[a] + 3 * u * t * t * l.p2[a] + t * t * t * l.p3[a];
					tan[a] = 3 * u * u * (l.p1[a] - l.p0[a]) + 6 * u * t * (l.p2[a] - l.p1[a]) + 3 * t * t * (l.p3[a] - l.p2[a]);
					lo[a] = Math.min(lo[a], c[i][a]);
					hi[a] = Math.max(hi[a], c[i][a]);
				}
				T[i] = norm(tan);
				double dt = dot(l.broad, T[i]);
				B[i] = norm(v(l.broad[0] - T[i][0] * dt, l.broad[1] - T[i][1] * dt, l.broad[2] - T[i][2] * dt));
				N[i] = cross(T[i], B[i]);
			}
			double pad = Math.max(l.w, l.d) * 1.3 + 1;
			for (int x = fl(lo[0] - pad); x <= fl(hi[0] + pad); x++)
				for (int y = fl(lo[1] - pad); y <= fl(hi[1] + pad); y++)
					for (int z = fl(lo[2] - pad); z <= fl(hi[2] + pad); z++) {
						double[] p = v((x + .5) * VS, (y + .5) * VS, (z + .5) * VS);
						if (!allowed(p)) continue;
						double bq = 9;
						double[] r = null;
						for (int i = 0; i <= n; i++) {
							double[] d = sub(p, c[i]);
							if (Math.abs(dot(d, T[i])) > VS * .9) continue;
							double t = i / (double) n;
							double k = Math.pow(1 - t, .8) * (1 + l.belly * Math.sin(Math.PI * Math.min(1, t * 1.25)));
							double w = Math.max(l.w * k, VS * .62), dd = Math.max(l.d * k, VS * .62);
							double b = dot(d, B[i]) / w, m = dot(d, N[i]) / dd;
							// a diamond-ish section: flat facets read better in cubes than a round one
							double q = .6 * Math.sqrt(b * b + m * m) + .4 * (Math.abs(b) + Math.abs(m)) * .85;
							if (q < bq) {
								bq = q;
								r = new double[] { q, li, t, b, m };
							}
						}
						if (bq <= 1) {
							double[] o = best.get(key(x, y, z));
							if (o == null || r[0] < o[0]) best.put(key(x, y, z), r);
						}
					}
			li++;
		}
		// the scalp: one skin pixel thick over the top, back and sides, with a stepped hairline
		int e = fl(5);
		for (int x = fl(-5); x < e; x++)
			for (int y = 0; y < fl(9); y++)
				for (int z = fl(-5); z < e; z++) {
					double[] p = v((x + .5) * VS, (y + .5) * VS, (z + .5) * VS);
					double ax = Math.abs(p[0]);
					if (ax < 4 && Math.abs(p[2]) < 4 && p[1] < 8) continue;
					double th = .5;
					if (ax > 4 + th || p[2] > 4 + th || p[2] < -4 - th || p[1] > 8 + th) continue;
					double low;
					if (p[2] > 4) low = ax > 3 ? s.bare ? s.hairline - .5 : s.templeY + 1 : s.peak && ax < 1 ? s.hairline - 1.5 : s.peak && ax < 2 ? s.hairline - .5 : s.hairline;
					else if (p[2] > 2) low = s.templeY;
					else if (p[2] > 1) low = s.side + 1;
					else if (p[2] > -1 || s.nape > 1) low = s.side + .5;
					// v0.18.7: a hairline at the nape steps down behind the ears instead of a ledge
					else if (p[2] > -2) low = (s.side + .5 + s.nape) / 2;
					else low = s.nape;
					if (p[1] < low) continue;
					best.putIfAbsent(key(x, y, z), new double[] { 1, -1, .05, 0, 0 });
				}
		// shade
		int[][] D = { { 1, 0, 0 }, { -1, 0, 0 }, { 0, 1, 0 }, { 0, -1, 0 }, { 0, 0, 1 }, { 0, 0, -1 } };
		for (var en : best.entrySet()) {
			int[] c = un(en.getKey());
			double[] r = en.getValue();
			int lk = (int) r[1];
			double tone;
			if (lk < 0) {
				tone = 1.2;
			} else {
				Lock l = s.locks.get(lk);
				// lit edge / shadow edge down each lock: which side of the broad axis faces the light (up, front, wearer's left)
				double sgn = l.broad[0] * .7 + l.broad[1] + l.broad[2] * .3 >= 0 ? 1 : -1;
				double b = r[3] * sgn;
				tone = 2.65 + b * 1.15 + (r[2] - .4) * 1.5 + l.tone;
				if (r[2] < .22) tone -= (.22 - r[2]) * 6;
				// a hard highlight streak on the lit third, broken like a brush stroke
				if (b > .18 && b < .62 && r[2] > .28 && r[2] < .74) tone += 1.05;
				// strand lines
				double st = r[3] * l.w / VS;
				if (r[2] > .1 && r[2] < .7 && Math.floorMod((int) Math.round(st * .5 + 40), 3) == 0) tone -= .55;
			}
			// creases: where the open neighbour belongs to a different lock that sits further out
			int crease = 0;
			for (int[] d : D) {
				double[] o = best.get(key(c[0] + d[0], c[1] + d[1], c[2] + d[2]));
				if (o != null && o[1] != r[1]) crease++;
			}
			if (crease > 0) tone -= .75;
			// shade from hair overhead
			int over = 0;
			for (int i = 1; i <= 4; i++) if (best.containsKey(key(c[0], c[1] + i + 1, c[2]))) over++;
			tone -= over * .1;
			s.vox.put(en.getKey(), new int[] { s.ramp[(int) Math.max(0, Math.min(5, Math.round(tone)))], lk });
		}
		prune(s);
	}

	/**
	 * v0.18.7 (user: "vegetas super saiyan 4 hair is still suppose to have the front locks and the long back hair like gokus super saiyan 4
	 * hair"): Vegeta's SSJ4 takes Goku's SSJ4 locks from the hairline down -- the locks over the forehead, the temple strands past the chin
	 * and the long wild mane down the back -- in Vegeta's colours (the same step of his ramp). His flame, widow's peak and hairline above
	 * stay his own: only lock cubes at or below y 11 (half pixels; the head is 0-16) that he doesn't already fill, never Goku's scalp shell.
	 */
	static void gokuSsj4Locks(Style s) {
		Style g = new Style("ssj4", "Super Saiyan 4", 0x100C12, 0x19131B, 0x261C26, 0x372731, 0x4E333C, 0x6B4049);
		ssj4Shape(g);
		carve(g);
		int n = 0;
		for (var en : g.vox.entrySet()) {
			int[] c = un(en.getKey()), v = en.getValue();
			if (v[1] < 0 || c[1] > 11 || s.vox.containsKey(en.getKey())) continue;
			int step = 0;
			for (int i = 0; i < 6; i++) if (g.ramp[i] == v[0]) step = i;
			s.vox.put(en.getKey(), new int[] { s.ramp[step], 1000 + v[1] });
			n++;
		}
		System.out.println("veg_ssj4 + Goku's SSJ4 locks: " + n + " cubes");
	}

	/** Drops loose specks. */
	static void prune(Style s) {
		Set<Long> left = new HashSet<>(s.vox.keySet());
		while (!left.isEmpty()) {
			Deque<Long> q = new ArrayDeque<>();
			List<Long> got = new ArrayList<>();
			long f = left.iterator().next();
			left.remove(f);
			q.add(f);
			while (!q.isEmpty()) {
				long k = q.poll();
				got.add(k);
				int[] c = un(k);
				for (int x = -1; x <= 1; x++) for (int y = -1; y <= 1; y++) for (int z = -1; z <= 1; z++) {
					long n = key(c[0] + x, c[1] + y, c[2] + z);
					if (left.remove(n)) q.add(n);
				}
			}
			if (got.size() < 60) got.forEach(s.vox::remove);
		}
	}

	/** Nothing inside the head, the neck, the torso or the arms' space. */
	static boolean allowed(double[] p) {
		double ax = Math.abs(p[0]), az = Math.abs(p[2]);
		if (ax < 4 && az < 4 && p[1] > 0 && p[1] < 8) return false;
		return !(p[1] <= .3 && az < 2.6 && ax < 8.4);
	}

	static int[] un(long k) {
		return new int[] { (int) (k >> 40) - 512, (int) ((k >> 20) & 0xFFFFF) - 512, (int) (k & 0xFFFFF) - 512 };
	}

	static int fl(double a) {
		return (int) Math.floor(a / VS);
	}

	// ------------------------------------------------------------------ quads

	static final double[] FACE = { .80, .80, 1.0, .62, .92, .92 }; // +x -x +y -y +z -z

	/** {12 floats, colour, part 0 head / 1 hanging}: exposed faces, runs of one colour merged. */
	record Quad(float[] p, int rgb, int part) {
	}

	static List<Quad> quads(Style s) {
		List<Quad> out = new ArrayList<>();
		int[][] D = { { 1, 0, 0 }, { -1, 0, 0 }, { 0, 1, 0 }, { 0, -1, 0 }, { 0, 0, 1 }, { 0, 0, -1 } };
		for (int f = 0; f < 6; f++) {
			int ax = f / 2, u = (ax + 1) % 3, w = (ax + 2) % 3;
			Set<Long> done = new HashSet<>();
			List<Long> keys = new ArrayList<>(s.vox.keySet());
			Collections.sort(keys);
			for (long k : keys) {
				if (done.contains(k) || !open(s, k, D[f])) continue;
				int[] c = un(k);
				int col = s.vox.get(k)[0];
				int part = part(c);
				int nu = 1, nw = 1;
				while (ok(s, c, u, w, nu, 0, col, part, D[f], done)) nu++;
				grow: while (true) {
					for (int i = 0; i < nu; i++) if (!ok(s, c, u, w, i, nw, col, part, D[f], done)) break grow;
					nw++;
				}
				for (int i = 0; i < nu; i++) for (int j = 0; j < nw; j++) {
					int[] q = c.clone();
					q[u] += i;
					q[w] += j;
					done.add(key(q[0], q[1], q[2]));
				}
				float[] p = new float[12];
				int[][] cor = f % 2 == 0 ? new int[][] { { 0, 0 }, { 1, 0 }, { 1, 1 }, { 0, 1 } } : new int[][] { { 0, 0 }, { 0, 1 }, { 1, 1 }, { 1, 0 } };
				for (int i = 0; i < 4; i++) {
					double[] q = { c[0], c[1], c[2] };
					q[ax] += f % 2 == 0 ? 1 : 0;
					q[u] += cor[i][0] * nu;
					q[w] += cor[i][1] * nw;
					for (int a = 0; a < 3; a++) p[i * 3 + a] = (float) (q[a] * VS);
				}
				out.add(new Quad(p, mul(col, FACE[f]), part));
			}
		}
		return out;
	}

	/** What hangs below the chin swings on its own. */
	static int part(int[] c) {
		return (c[1] + .5) * VS < 0 ? 1 : 0;
	}

	static boolean ok(Style s, int[] c, int u, int w, int i, int j, int col, int part, int[] d, Set<Long> done) {
		int[] q = c.clone();
		q[u] += i;
		q[w] += j;
		long k = key(q[0], q[1], q[2]);
		return s.vox.containsKey(k) && !done.contains(k) && s.vox.get(k)[0] == col && part(q) == part && open(s, k, d);
	}

	static boolean open(Style s, long k, int[] d) {
		int[] c = un(k);
		return !s.vox.containsKey(key(c[0] + d[0], c[1] + d[1], c[2] + d[2]));
	}

	// ------------------------------------------------------------------ rendering

	static int W = 420, H = 560, SS = 3;
	static float[] zb;
	static int[] px;

	static BufferedImage shot(List<Quad> hair, BufferedImage skin, boolean slim, double yaw, double pitch, double cy, double dist) {
		zb = new float[W * SS * H * SS];
		px = new int[W * SS * H * SS];
		for (int i = 0; i < px.length; i++) {
			double t = (i / (W * SS)) / (double) (H * SS);
			px[i] = mixc(0x8FA6BC, 0xC9D3DA, t);
		}
		Cam c = new Cam(yaw, pitch, cy, dist);
		int aw = slim ? 3 : 4;
		box(c, skin, -4, 0, -4, 8, 8, 8, 0, 0, 0);
		box(c, skin, -4, -12, -2, 8, 12, 4, 16, 16, 0);
		box(c, skin, -4 - aw, -12, -2, aw, 12, 4, 40, 16, 0);
		box(c, skin, 4, -12, -2, aw, 12, 4, 32, 48, 0);
		box(c, skin, -4, -24, -2, 4, 12, 4, 0, 16, 0);
		box(c, skin, 0, -24, -2, 4, 12, 4, 16, 48, 0);
		for (Quad q : hair) quad(c, q.p, null, null, q.rgb, 1);
		BufferedImage big = new BufferedImage(W * SS, H * SS, BufferedImage.TYPE_INT_RGB);
		big.setRGB(0, 0, W * SS, H * SS, px, 0, W * SS);
		BufferedImage o = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
		for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
			int r = 0, g = 0, b = 0;
			for (int i = 0; i < SS * SS; i++) {
				int p = px[(y * SS + i / SS) * W * SS + x * SS + i % SS];
				r += p >> 16 & 255;
				g += p >> 8 & 255;
				b += p & 255;
			}
			int n = SS * SS;
			o.setRGB(x, y, (r / n) << 16 | (g / n) << 8 | b / n);
		}
		return o;
	}

	record Cam(double yaw, double pitch, double cy, double dist) {
		float[] at(double x, double y, double z) {
			double a = Math.toRadians(yaw), p = Math.toRadians(pitch);
			y -= cy;
			z += 1;
			// yaw 0 looks at the face; the wearer's left is on the viewer's right
			double X = x * Math.cos(a) - z * Math.sin(a), Z = x * Math.sin(a) + z * Math.cos(a);
			double Y = y * Math.cos(p) - Z * Math.sin(p), Z2 = y * Math.sin(p) + Z * Math.cos(p);
			double w = dist - Z2, f = H * SS * 1.9;
			return new float[] { (float) (W * SS / 2.0 + X / w * f), (float) (H * SS / 2.0 - Y / w * f), (float) (1 / w) };
		}
	}

	/** A skin box: x0,y0,z0 its low corner in the layout frame, standard unwrap at (tu, tv). */
	static void box(Cam c, BufferedImage skin, double x0, double y0, double z0, int w, int h, int d, int tu, int tv, double inf) {
		double x1 = x0 + w, y1 = y0 + h, z1 = z0 + d;
		// front (+z): viewer's left is the wearer's right (-x)
		tex(c, skin, new double[] { x0, y1, z1, x1, y1, z1, x1, y0, z1, x0, y0, z1 }, tu + d, tv + d, w, h, .92);
		tex(c, skin, new double[] { x1, y1, z0, x0, y1, z0, x0, y0, z0, x1, y0, z0 }, tu + d + w + d, tv + d, w, h, .92);
		tex(c, skin, new double[] { x0, y1, z0, x0, y1, z1, x0, y0, z1, x0, y0, z0 }, tu, tv + d, d, h, .8);
		tex(c, skin, new double[] { x1, y1, z1, x1, y1, z0, x1, y0, z0, x1, y0, z1 }, tu + d + w, tv + d, d, h, .8);
		tex(c, skin, new double[] { x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1 }, tu + d, tv, w, d, 1);
	}

	static void tex(Cam c, BufferedImage skin, double[] p, int u, int v, int w, int h, double shade) {
		float[] f = new float[12];
		for (int i = 0; i < 12; i++) f[i] = (float) p[i];
		quad(c, f, skin, new int[] { u, v, w, h }, 0, shade);
	}

	static void quad(Cam c, float[] p, BufferedImage skin, int[] uv, int rgb, double shade) {
		float[][] s = new float[4][];
		for (int i = 0; i < 4; i++) s[i] = c.at(p[i * 3], p[i * 3 + 1], p[i * 3 + 2]);
		tri(s[0], s[1], s[2], skin, uv, new float[] { 0, 0, 1, 0, 1, 1 }, rgb, shade);
		tri(s[0], s[2], s[3], skin, uv, new float[] { 0, 0, 1, 1, 0, 1 }, rgb, shade);
	}

	static void tri(float[] a, float[] b, float[] c, BufferedImage skin, int[] uv, float[] t, int rgb, double shade) {
		int WW = W * SS, HH = H * SS;
		int x0 = (int) Math.max(0, Math.min(a[0], Math.min(b[0], c[0]))), x1 = (int) Math.min(WW - 1, Math.max(a[0], Math.max(b[0], c[0])));
		int y0 = (int) Math.max(0, Math.min(a[1], Math.min(b[1], c[1]))), y1 = (int) Math.min(HH - 1, Math.max(a[1], Math.max(b[1], c[1])));
		float d = (b[0] - a[0]) * (c[1] - a[1]) - (c[0] - a[0]) * (b[1] - a[1]);
		if (Math.abs(d) < 1e-6) return;
		for (int y = y0; y <= y1; y++) for (int x = x0; x <= x1; x++) {
			float X = x + .5f, Y = y + .5f;
			float w1 = ((X - a[0]) * (c[1] - a[1]) - (c[0] - a[0]) * (Y - a[1])) / d, w2 = ((b[0] - a[0]) * (Y - a[1]) - (X - a[0]) * (b[1] - a[1])) / d, w0 = 1 - w1 - w2;
			if (w0 < -1e-4 || w1 < -1e-4 || w2 < -1e-4) continue;
			float z = w0 * a[2] + w1 * b[2] + w2 * c[2];
			int i = y * WW + x;
			if (z <= zb[i]) continue;
			int col = rgb;
			if (skin != null) {
				float u = (w0 * t[0] * a[2] + w1 * t[2] * b[2] + w2 * t[4] * c[2]) / z, v = (w0 * t[1] * a[2] + w1 * t[3] * b[2] + w2 * t[5] * c[2]) / z;
				col = mul(skin.getRGB(uv[0] + Math.max(0, Math.min(uv[2] - 1, (int) (u * uv[2]))), uv[1] + Math.max(0, Math.min(uv[3] - 1, (int) (v * uv[3])))) & 0xFFFFFF, shade);
			}
			zb[i] = z;
			px[i] = col;
		}
	}

	// ------------------------------------------------------------------ main

	public static void main(String[] a) throws Exception {
		BufferedImage steve = ImageIO.read(new File(a[0])), alex = ImageIO.read(new File(a[1]));
		File out = new File(a[2]);
		out.mkdirs();
		new File("models").mkdirs();
		String only = a.length > 3 ? a[3] : "";
		if (System.getenv("VS") != null) VS = Double.parseDouble(System.getenv("VS"));
		List<BufferedImage> rows = new ArrayList<>();
		List<String> names = new ArrayList<>();
		String[] cols = { "front", "three-quarter", "side", "back", "slim skin" };
		for (Style s : styles()) {
			if (!only.isEmpty() && !Arrays.asList(only.split(",")).contains(s.id)) continue;
			carve(s);
			if (s.id.equals("veg_ssj4")) gokuSsj4Locks(s);
			List<Quad> q = quads(s);
			System.out.println(s.id + " cubes " + s.vox.size() + " quads " + q.size());
			export(s, q);
			boolean lng = s.id.equals("ssj3") || s.id.equals("ssj4");
			double cy = lng ? -2.0 : s.id.equals("ssj2") ? 7 : 5.5, dist = lng ? 92 : s.id.equals("ssj2") ? 72 : 66;
			BufferedImage row = new BufferedImage(W * 5, H, BufferedImage.TYPE_INT_RGB);
			Graphics g = row.getGraphics();
			g.drawImage(shot(q, steve, false, 0, 4, cy, dist), 0, 0, null);
			g.drawImage(shot(q, steve, false, -38, 10, cy, dist), W, 0, null);
			g.drawImage(shot(q, steve, false, 90, 4, cy, dist), W * 2, 0, null);
			g.drawImage(shot(q, steve, false, 180, 8, cy, dist), W * 3, 0, null);
			g.drawImage(shot(q, alex, true, 32, 8, cy, dist), W * 4, 0, null);
			ImageIO.write(row, "png", new File(out, s.id + ".png"));
			rows.add(row);
			names.add(s.label);
		}
		int per = 2, lab = 46;
		for (int pg = 0; pg * 4 < rows.size(); pg++) {
			int n = Math.min(4, rows.size() - pg * 4);
			BufferedImage sh = new BufferedImage(W * 5, n * (H + lab), BufferedImage.TYPE_INT_RGB);
			Graphics2D g = sh.createGraphics();
			g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
			for (int i = 0; i < n; i++) {
				int y = i * (H + lab);
				g.setColor(new Color(0x1C2026));
				g.fillRect(0, y, W * 5, lab);
				g.setColor(Color.WHITE);
				g.setFont(new Font("Segoe UI", Font.BOLD, 28));
				g.drawString(names.get(pg * 4 + i), 14, y + 33);
				g.drawImage(rows.get(pg * 4 + i), 0, y + lab, null);
				g.setFont(new Font("Segoe UI", Font.PLAIN, 20));
				g.setColor(new Color(0x26303A));
				for (int k = 0; k < 5; k++) g.drawString(cols[k], k * W + 12, y + lab + 26);
			}
			ImageIO.write(sh, "png", new File(out, "hair_sheet_" + (pg + 1) + ".png"));
		}
	}

	/** models/<id>.bin: int count, then per quad 12 half-pixel shorts, int rgb, byte part. */
	static void export(Style s, List<Quad> q) throws IOException {
		try (DataOutputStream o = new DataOutputStream(new BufferedOutputStream(new FileOutputStream("models/" + s.id + ".bin")))) {
			o.writeInt(q.size());
			for (Quad k : q) {
				for (float f : k.p) o.writeShort(Math.round(f * 2));
				o.writeInt(k.rgb);
				o.writeByte(k.part);
			}
		}
	}

	// ------------------------------------------------------------------ maths

	static double[] v(double x, double y, double z) {
		return new double[] { x, y, z };
	}

	static double[] sub(double[] a, double[] b) {
		return v(a[0] - b[0], a[1] - b[1], a[2] - b[2]);
	}

	static double[] mid(double[] a, double[] b) {
		return v((a[0] + b[0]) / 2, (a[1] + b[1]) / 2, (a[2] + b[2]) / 2);
	}

	static double dot(double[] a, double[] b) {
		return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
	}

	static double len(double[] a) {
		return Math.sqrt(dot(a, a));
	}

	static double[] norm(double[] a) {
		double l = Math.max(1e-9, len(a));
		return v(a[0] / l, a[1] / l, a[2] / l);
	}

	static double[] cross(double[] a, double[] b) {
		return v(a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]);
	}

	static int mul(int c, double k) {
		return (int) ((c >> 16 & 255) * k) << 16 | (int) ((c >> 8 & 255) * k) << 8 | (int) ((c & 255) * k);
	}

	static int mixc(int a, int b, double t) {
		return (int) ((a >> 16 & 255) * (1 - t) + (b >> 16 & 255) * t) << 16 | (int) ((a >> 8 & 255) * (1 - t) + (b >> 8 & 255) * t) << 8 | (int) ((a & 255) * (1 - t) + (b & 255) * t);
	}
}
