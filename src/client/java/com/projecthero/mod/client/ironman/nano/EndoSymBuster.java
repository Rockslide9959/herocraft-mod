package com.projecthero.mod.client.ironman.nano;

import java.util.HashMap;
import java.util.Map;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.client.ironman.IronManMk3Flight;
import com.projecthero.mod.ironman.endosym.EndoSymState;
import com.projecthero.mod.ironman.endosym.EndoSymSuit;
import com.projecthero.mod.ironman.nanite.NaniteForm;

import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoObjectRenderer;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * v0.18.11 Mk XVIII, the Hulkbuster Form's body: a GeckoLib model ({@code scratchpad/v01811/endo_sym/gen_buster.js}) whose thirteen joints are posed here
 * from what the player does, as in the approved film: feet that stand where they were put (the knees and hips follow), weight in every step, fists that
 * swing in turn, a slam, a flinch, flight, and the change in and out. Its 56 boxes swell up one after the other out of running metal.
 *
 * <p>Everything is worked out in the film's own space: pixels, x to the wearer's LEFT, y up, z to the back, angles in degrees.
 */
public final class EndoSymBuster {
	/** Blocks to one pixel of it: it stands just under three blocks tall. */
	private static final double PX = .9375 / 16 * .88;
	private static final double THIGH = 13.5, SHIN = 13.5, UPPER_ARM = 9;
	/** The player is drawn until the metal has closed over them (ticks), and again from here on when it runs back. */
	private static final int HIDE_AT = 40, SHOW_AT = 13, SETTLE = 14;
	private static final int R = 0, L = 1;
	/** C, then for R and L: shoulder plate, upper arm, forearm, thigh, shin, foot. */
	private static final String[] JOINTS = { "C", "RP", "RU", "RF", "RT", "RS", "RG", "LP", "LU", "LF", "LT", "LS", "LG" };
	private static final int P = 1, U = 2, F = 3, T = 4, S = 5, G = 6;
	/** When each box begins to swell (film seconds), which of them pop past their size, and the flat lights. All from gen_buster.js. */
	private static final double[] T0 = { 1.35, 1.9, 1.5, 1.6, 1.7, 1.85, 1.9, 2, 2.2, 2, 2, 2.05, 1.7, 2, 2.15, 2.35, 2.1, 2.15, 2.25, 2.35, 2.7, 2.3, 2.45, 1.2, 1.4, 1.5, 1.15, 1.6, 1.05, 1.3, 1.7,
			0.95, 1.1, 2, 2.05, 1.7, 2, 2.15, 2.35, 2.1, 2.15, 2.25, 2.35, 2.7, 2.3, 2.45, 1.2, 1.4, 1.5, 1.15, 1.6, 1.05, 1.3, 1.7, 0.95, 1.1 };
	private static final long POP = bits(4, 13, 18, 24, 28, 36, 41, 47, 51), FLAT = bits(1, 8, 15, 20, 27, 30, 38, 43, 50, 53);
	private static final long RIGHT_FIST = bits(17, 18, 19, 20, 21, 22), LEFT_FIST = bits(40, 41, 42, 43, 44, 45);
	private static final int BODY = 0, WET_0 = 1, WET_1 = 2, MIX_0 = 3, MIX_1 = 4, LIGHTS = 5;
	private static final ResourceLocation[] PICTURES = { picture("body"), picture("wet_0"), picture("wet_1"), picture("mix_0"), picture("mix_1"), picture("lights") };

	private static final Map<Integer, Mem> MEMS = new HashMap<>();
	private static final double[][] LINE = EndoSymRenderer.line;

	private EndoSymBuster() {
	}

	private static long bits(int... n) {
		long b = 0;
		for (int i : n) {
			b |= 1L << i;
		}
		return b;
	}

	private static ResourceLocation picture(String name) {
		return ProjectHeroMod.id("textures/entity/ironman/endo_sym_buster/" + name + ".png");
	}

	static void forget() {
		MEMS.clear();
	}

	private static double age(Player p, EndoSymState s, float partial) {
		return p.level().getGameTime() + partial - s.since();
	}

	/** Is any of it there? */
	public static boolean on(Player p) {
		return EndoSymState.swallowed(p);
	}

	/** Is the player themself inside it, out of sight? */
	public static boolean hides(Player p, float partial) {
		EndoSymState s = EndoSymState.of(p);
		return s.big() > 0 && age(p, s, partial) >= HIDE_AT || s.big() < 0 && age(p, s, partial) < SHOW_AT;
	}

	// ================================================================== a pose

	private static final class Pose {
		double x, y, z, lean, turn, roll, pitch, bank, drop;
		final double[][] foot = { { -9, 2.4, 0 }, { 9.4, 2.4, 0 } };
		final double[] toe = new double[2];
		/** Swing forward, away from the body, elbow. */
		final double[][] arm = new double[2][3];

		void blend(Pose o, double k) {
			x = Mth.lerp(k, x, o.x);
			y = Mth.lerp(k, y, o.y);
			z = Mth.lerp(k, z, o.z);
			lean = Mth.lerp(k, lean, o.lean);
			turn = Mth.lerp(k, turn, o.turn);
			roll = Mth.lerp(k, roll, o.roll);
			pitch = Mth.lerp(k, pitch, o.pitch);
			bank = Mth.lerp(k, bank, o.bank);
			drop = Mth.lerp(k, drop, o.drop);
			for (int i = 0; i < 2; i++) {
				toe[i] = Mth.lerp(k, toe[i], o.toe[i]);
				for (int n = 0; n < 3; n++) {
					foot[i][n] = Mth.lerp(k, foot[i][n], o.foot[i][n]);
					arm[i][n] = Mth.lerp(k, arm[i][n], o.arm[i][n]);
				}
			}
		}

		void arms(int i, double swing, double out, double bend) {
			arm[i][0] = swing;
			arm[i][1] = out;
			arm[i][2] = bend;
		}

		void upper(Pose o, double k) { // everything but the legs, and how all of it lies in the air
			double[][] f = { foot[0].clone(), foot[1].clone() };
			double fx = x, fy = y, fz = z, t0 = toe[0], t1 = toe[1];
			o.pitch = pitch;
			o.bank = bank;
			o.drop = drop;
			blend(o, k);
			foot[0] = f[0];
			foot[1] = f[1];
			toe[0] = t0;
			toe[1] = t1;
			x = fx;
			y = fy;
			z = fz;
		}
	}

	/** Something that changes from tick to tick, smooth in between. */
	private static final class Eased {
		double was, is;

		void to(double goal, double ease) {
			was = is;
			is += (goal - is) * ease;
		}

		double at(float partial) {
			return Mth.lerp(partial, was, is);
		}
	}

	/**
	 * What has to be remembered of its player. Only {@link #tick} changes it, once a tick: one frame draws them several times over (the world, the
	 * suit page's and the HUD's little figure, which is turned to face the screen), and no drawing may leave a mark on the next.
	 */
	private static final class Mem {
		final Eased air = new Eased(), fly = new Eased(), sit = new Eased(), vx = new Eased(), vz = new Eased();
		double fell, land = -99, hard, punch = -99, step;
		boolean fresh = true, left = true, swung, flinch;
		int swing, hurt;
	}

	/** Once a tick, for everyone in it. */
	static void tick(net.minecraft.client.multiplayer.ClientLevel level) {
		MEMS.keySet().removeIf(id -> !(level.getEntity(id) instanceof Player p) || !on(p));
		for (Player p : level.players()) {
			if (on(p)) {
				tick(p, MEMS.computeIfAbsent(p.getId(), k -> new Mem()));
			}
		}
	}

	private static void tick(Player p, Mem m) {
		double now = p.level().getGameTime(), ease = m.fresh ? 1 : .28;
		boolean sits = p.isPassenger(), ground = p.onGround() || sits, flies = !ground && flies(p);
		m.air.to(ground || flies ? 0 : 1, ease);
		m.fly.to(flies ? 1 : 0, ease);
		m.sit.to(sits ? 1 : 0, m.fresh ? 1 : .45);
		// which way it goes, in its own frame
		double dx = p.getX() - p.xo, dz = p.getZ() - p.zo, d = Math.hypot(dx, dz), vx = m.vx.is, vz = m.vz.is;
		if (d > .01) {
			double yaw = Math.toRadians(p.yBodyRot);
			vx = (dx * Math.cos(yaw) + dz * Math.sin(yaw)) / d;
			vz = (dx * Math.sin(yaw) - dz * Math.cos(yaw)) / d;
		}
		m.vx.to(vx, m.fresh ? 1 : .4);
		m.vz.to(vz, m.fresh ? 1 : .4);
		if (!ground) {
			m.fell = flies || p.isInWater() || p.onClimbable() ? 0 : Math.max(m.fell, p.yo - p.getY());
		} else if (m.fell > 0) { // (a step down is only a step)
			m.hard = NanoRig.cl((m.fell - .3) / .14);
			m.land = m.hard > 0 ? now : m.land;
			m.fell = 0;
		}
		if (p.swinging && (!m.swung || p.swingTime < m.swing)) {
			m.punch = now - Math.max(0, p.swingTime);
			m.left = !m.left;
		}
		m.swung = p.swinging;
		m.swing = p.swingTime;
		if (p.hurtTime > m.hurt) {
			m.flinch = !m.flinch;
		}
		m.hurt = p.hurtTime;
		steps(p, m);
		m.fresh = false;
	}

	private static boolean flies(Player p) {
		IronManMk3Flight.State fs = IronManMk3Flight.state(p);
		return fs != null && fs.active || p.getAbilities().flying;
	}

	/** {@code k}: time, value, time, value ...; smooth from one to the next. */
	private static double key(double t, double... k) {
		if (t <= k[0]) {
			return k[1];
		}
		for (int i = 2; i < k.length; i += 2) {
			if (t <= k[i]) {
				return Mth.lerp(NanoRig.sm((t - k[i - 2]) / (k[i] - k[i - 2])), k[i - 1], k[i + 1]);
			}
		}
		return k[k.length - 1];
	}

	private static double size(double t) {
		return key(t, .9, .4, 1.5, .56, 2.3, .93, 2.7, 1.03, 2.95, 1);
	}

	/** The film: the mass climbs, bursts open and beats the ground (seconds 0.6 to 4.9). */
	private static Pose film(double t) {
		Pose q = new Pose();
		double sc = size(t), wide = Mth.lerp(NanoRig.sm((t - 2.4) / .5), .8, 1);
		q.y = (29 - key(t, .9, 0, 1.6, 3.5, 2.6, 4.5, 3, .6, 3.35, -.4, 3.62, 11, 4.3, 10.5, 4.9, 3.4)) * sc;
		q.z = key(t, 3.35, 0, 3.6, -3, 4.8, 0);
		q.foot[R] = new double[] { -9 * wide * sc, 2.4 * sc, key(t, 3.35, 0, 3.6, -7, 4.8, 0) };
		q.foot[L] = new double[] { 9.4 * wide * sc, 2.4 * sc, 0 };
		q.lean = key(t, .6, 0, 1.4, 10, 2.5, 20, 2.95, -14, 3.3, -8, 3.62, 36, 4.3, 34, 5, 10);
		q.turn = key(t, 3.2, 0, 3.45, 26, 3.62, -24, 4.4, -20, 5, 0);
		q.arms(R, key(t, .6, 0, 1.5, 38, 2.5, 52, 2.95, -24, 3.2, -20, 3.42, -62, 3.62, 34, 4.3, 30, 5, 4), key(t, .6, 4, 1.5, 8, 2.5, 6, 2.95, 52, 3.4, 34, 3.62, 8, 4.4, 12, 5, 20),
				key(t, .6, 10, 1.5, 82, 2.5, 96, 2.95, 48, 3.42, 96, 3.62, 4, 4.3, 8, 5, 40));
		q.arms(L, key(t, .6, 0, 1.5, 38, 2.5, 52, 2.95, -24, 3.4, 14, 3.62, -20, 4.4, -10, 5, 4), key(t, .6, 4, 1.5, 8, 2.5, 6, 2.95, 52, 3.4, 34, 3.62, 44, 4.4, 30, 5, 20),
				key(t, .6, 10, 1.5, 82, 2.5, 96, 2.95, 48, 3.62, 66, 5, 42));
		return q;
	}

	/** What its player is doing now. */
	private static Pose live(Player p, Mem m, double now, float partial) {
		double air = m.air.at(partial), fly = m.fly.at(partial), sit = m.sit.at(partial), vx = m.vx.at(partial), vz = m.vz.at(partial);
		Pose q = new Pose();
		double breath = Math.sin(now * .115) * .35, a = p.isPassenger() ? 0 : Math.min(1, p.walkAnimation.speed(partial)) * (1 - Math.max(air, fly)), sprint = p.isSprinting() ? 1 : 0;
		// a slow walk takes its steps less often, not smaller: a foot on the ground stays where it is
		double way = p.walkAnimation.position(partial) * .6662 / (Math.PI * 2), reach = 12.6 * Math.min(1, a / .45), ahead = Mth.clamp(-vz, -1, 1);
		double[] along = new double[2];
		for (int i = 0; i < 2; i++) {
			double k = way + i * .5, lift = 0, toe = 0;
			k -= Math.floor(k);
			if (k < .55) { // it stands, and the body goes over it
				double u = k / .55;
				along[i] = reach * (1 - 2 * u);
				double off = NanoRig.sm((u - .72) / .28);
				toe = -24 * off * a;
				lift = 1.6 * off * a;
			} else {
				double u = (k - .55) / .45;
				along[i] = reach * (2 * NanoRig.sm(u) - 1);
				lift = (Math.sin(u * Math.PI) * 5.5 + 1.6 * (1 - u)) * a;
				toe = Mth.lerp(u, -24, 12) * a;
			}
			double side = i == R ? -1 : 1;
			q.foot[i] = new double[] { side * (8.6 - a * 1.6) + vx * along[i], 2.4 + lift, vz * along[i] };
			q.toe[i] = toe * Math.signum(ahead + .01);
		}
		double fwd = reach < .1 ? 0 : along[R] / 12.6 * ahead, sway = Math.cos((way - .27) * Math.PI * 2) * a, sink = .5 + .5 * Math.cos((way * 2 - .17) * Math.PI * 2);
		q.y = 29 - 1 + breath - a * (1.3 + 2.4 * sink) - (p.isCrouching() ? 5 : 0);
		q.x = -2.3 * sway;
		q.roll = 2.6 * sway;
		q.turn = -11 * fwd;
		q.lean = 4 + breath * 1.5 + a * ahead * (7 + 8 * sprint) + (p.isCrouching() ? 12 : 0);
		q.arms(R, 6 - 24 * fwd, 19 - 3 * a, 32 + 20 * Math.max(0, -fwd) + breath * 3);
		q.arms(L, 6 + 24 * fwd, 19 - 3 * a, 32 + 20 * Math.max(0, fwd) + breath * 3);

		if (air > .01) { // off the ground: knees up on the way up, reaching for the ground on the way down
			boolean climbs = p.onClimbable(), wades = climbs || p.isInWater(); // there the legs and arms go up and down in turn
			double down = wades ? .5 : NanoRig.cl((p.yo - p.getY()) * 2.2 + .4), beat = !wades ? 0 : Math.sin(climbs ? Mth.lerp(partial, p.yo, p.getY()) * 3.4 : now * .22);
			Pose o = new Pose();
			o.y = 27;
			o.lean = Mth.lerp(down, 2, 16);
			o.foot[R] = new double[] { -8.5, Mth.lerp(down, 9, 3.5), Mth.lerp(down, 4, -5) };
			o.foot[L] = new double[] { 8.8, Mth.lerp(down, 5, 6), Mth.lerp(down, -5, 3) };
			o.toe[R] = o.toe[L] = Mth.lerp(down, -28, 6);
			o.arms(R, Mth.lerp(down, -22, 12), Mth.lerp(down, 24, 48), 48);
			o.arms(L, Mth.lerp(down, -22, 12), Mth.lerp(down, 24, 48), 48);
			o.foot[R][1] += 3 * beat;
			o.foot[L][1] -= 3 * beat;
			if (climbs) {
				o.lean = 4;
				o.arms(R, 112 - 26 * beat, 12, 34);
				o.arms(L, 112 + 26 * beat, 12, 34);
			} else {
				o.arm[R][0] += 16 * beat;
				o.arm[L][0] -= 16 * beat;
			}
			q.blend(o, air);
		}
		if (sit > .01) { // in a saddle or a seat: knees up in front, fists on them
			Pose o = new Pose();
			o.y = 17.5 + breath;
			o.lean = 6 + breath * 1.5;
			o.foot[R] = new double[] { -12.5, 5.5, -13 };
			o.foot[L] = new double[] { 12.5, 5.5, -13 };
			o.arms(R, 30, 14, 42 + breath * 3);
			o.arms(L, 30, 14, 42 + breath * 3);
			q.blend(o, sit);
		}
		double swim = p.isPassenger() ? 0 : p.getSwimAmount(partial);
		if (swim > .01) { // flat out: arm over arm, in the water by itself and through a gap with every step
			boolean water = p.isInWater();
			double k = (water ? now * .055 : way) * Math.PI * 2, kick = Math.sin(k * (water ? 2 : 1)) * 5;
			Pose o = new Pose();
			o.y = 29;
			o.pitch = water ? Mth.clamp(90 + p.getViewXRot(partial), 20, 160) : 88;
			o.drop = 17;
			o.foot[R] = new double[] { -6.6, 3.4, kick };
			o.foot[L] = new double[] { 6.6, 3.4, -kick };
			o.toe[R] = o.toe[L] = -46;
			o.arms(R, 112 + 58 * Math.sin(k), 16, 30 + 22 * Math.cos(k));
			o.arms(L, 112 - 58 * Math.sin(k), 16, 30 - 22 * Math.cos(k));
			q.blend(o, swim);
		}
		if (fly > .01) {
			double fast = IronManMk3Flight.sprint(p, partial), beat = Math.sin(now * .35) * 1.2;
			Pose o = new Pose();
			o.y = 28;
			o.pitch = IronManMk3Flight.lean(p, partial);
			o.bank = IronManMk3Flight.roll(p, partial);
			o.lean = Mth.lerp(fast, 4, -6);
			o.foot[R] = new double[] { Mth.lerp(fast, -8, -6.4), 2.6 + beat, Mth.lerp(fast, 3, 1) };
			o.foot[L] = new double[] { Mth.lerp(fast, 8, 6.4), 3.6 - beat, Mth.lerp(fast, 6, 2) };
			o.toe[R] = o.toe[L] = -34;
			o.arms(R, Mth.lerp(fast, -10, -18), Mth.lerp(fast, 26, 12), Mth.lerp(fast, 24, 8));
			o.arms(L, Mth.lerp(fast, -10, -18), Mth.lerp(fast, 26, 12), Mth.lerp(fast, 24, 8));
			q.blend(o, fly);
		}
		double since = now - m.land;
		if (since < 14) { // it comes down with all its weight
			double k = m.hard * key(since, 0, 0, 2.5, 1, 6, .8, 14, 0) * (1 - Math.max(air, fly));
			q.y -= 9 * k;
			q.lean += 20 * k;
			q.arm[R][1] += 18 * k;
			q.arm[L][1] += 18 * k;
		}
		double hit = now - m.punch;
		if (hit < 14) {
			q.upper(punch(hit, m.left, p.getViewXRot(partial)), key(hit, 0, 0, 1.5, 1, 8, 1, 14, 0));
		}
		NaniteForm form = NaniteForm.of(p);
		double slam = form.kind() == NaniteForm.BIG_SLAM ? now - form.start() : 99;
		if (slam >= 0 && slam < 26) { // the same blow as at the end of the change
			q.blend(film(3.62 + (slam - 9) / 20), key(slam, 0, 0, 3, 1, 18, 1, 26, 0));
		}
		if (p.hurtTime > 0) {
			double k = Math.sin(Math.min(1, (p.hurtTime - partial) / 10.0) * Math.PI);
			q.lean -= 13 * k;
			q.turn += m.flinch ? 9 * k : -9 * k;
			q.arm[R][1] += 12 * k;
			q.arm[L][1] += 12 * k;
		}
		return q;
	}

	private static Pose punch(double age, boolean left, float pitch) {
		double t = key(age, 0, 7, 1.5, 7.2, 4, 7.5, 7, 7.9, 14, 8.7), s = left ? -1 : 1;
		int hits = left ? L : R, other = left ? R : L;
		Pose q = new Pose();
		q.lean = key(t, 7, 9, 7.2, 2, 7.5, 18, 8.7, 10);
		q.turn = s * key(t, 7, 0, 7.2, 30, 7.5, -34, 8.7, -4);
		q.arms(hits, key(t, 7, 6, 7.2, -46, 7.5, 78 - pitch * .8, 7.9, 74 - pitch * .8, 8.7, 14), key(t, 7, 20, 7.2, 28, 7.5, 4, 8.7, 18), key(t, 7, 40, 7.2, 104, 7.5, 6, 7.9, 8, 8.7, 44));
		q.arms(other, key(t, 7, 6, 7.2, 42, 7.5, -22, 8.7, 8), 20, key(t, 7, 42, 7.2, 86, 7.5, 70, 8.7, 48));
		return q;
	}

	/** A heavy step, heard and seen where it lands. */
	private static void steps(Player p, Mem m) {
		double way = Math.floor(p.walkAnimation.position() * .6662 / Math.PI);
		if (way != m.step && p.onGround() && p.walkAnimation.speed() > .25f && !p.isInvisible()) {
			p.level().playLocalSound(p.getX(), p.getY(), p.getZ(), SoundEvents.IRON_GOLEM_STEP, SoundSource.PLAYERS, .55f, .55f, false);
		}
		m.step = way;
	}

	// ================================================================== joints

	private static double[][] mul(double[][] a, double[][] b) {
		double[][] r = new double[3][3];
		for (int i = 0; i < 3; i++) {
			for (int j = 0; j < 3; j++) {
				r[i][j] = a[i][0] * b[0][j] + a[i][1] * b[1][j] + a[i][2] * b[2][j];
			}
		}
		return r;
	}

	private static double[][] rot(double x, double y, double z) {
		double a = Math.toRadians(x), b = Math.toRadians(y), c = Math.toRadians(z);
		double sa = Math.sin(a), ca = Math.cos(a), sb = Math.sin(b), cb = Math.cos(b), sc = Math.sin(c), cc = Math.cos(c);
		return new double[][] { { cc * cb, cc * sb * sa - sc * ca, cc * sb * ca + sc * sa }, { sc * cb, sc * sb * sa + cc * ca, sc * sb * ca - cc * sa }, { -sb, cb * sa, cb * ca } };
	}

	private static Vec3 turn(double[][] m, Vec3 v) {
		return new Vec3(m[0][0] * v.x + m[0][1] * v.y + m[0][2] * v.z, m[1][0] * v.x + m[1][1] * v.y + m[1][2] * v.z, m[2][0] * v.x + m[2][1] * v.y + m[2][2] * v.z);
	}

	/** A bone whose own +y is {@code y}, its back towards {@code hint}. */
	private static double[][] bone(Vec3 y, Vec3 hint) {
		Vec3 x = y.cross(hint).normalize(), z = x.cross(y);
		return new double[][] { { x.x, y.x, z.x }, { x.y, y.y, z.y }, { x.z, y.z, z.z } };
	}

	private static final class Rig {
		final Vec3[] at = new Vec3[JOINTS.length];
		final double[][][] turned = new double[JOINTS.length][][];
		double scale = 1;

		Vec3 on(int joint, double x, double y, double z) {
			return at[joint].add(turn(turned[joint], new Vec3(x, y, z).scale(scale)));
		}
	}

	private static Rig rig(Pose q, double sc) {
		Rig r = new Rig();
		r.scale = sc;
		r.at[0] = new Vec3(q.x * sc, q.y, q.z);
		r.turned[0] = mul(rot(0, q.turn, q.roll), rot(-q.lean, 0, 0));
		for (int i = 0; i < 2; i++) {
			int s = i == R ? -1 : 1, n = i * 6;
			double[] a = q.arm[i];
			double out = s * a[1];
			Vec3 shoulder = r.on(0, s * 12.4, 17.2, 0);
			double[][] upper = mul(r.turned[0], mul(rot(q.lean * .7, 0, 0), mul(rot(0, 0, out), rot(a[0], 0, 0))));
			r.at[n + P] = shoulder;
			r.turned[n + P] = mul(r.turned[0], mul(rot(0, 0, out * .35), rot(a[0] * .3, 0, 0)));
			r.at[n + U] = shoulder;
			r.turned[n + U] = upper;
			r.at[n + F] = r.on(n + U, 0, -UPPER_ARM, 0);
			r.turned[n + F] = mul(upper, rot(a[2], 0, 0));
			// hip and foot are given: the knee goes where it has to, forward and a little out
			Vec3 hip = r.on(0, s * 5.8, -1, 0), foot = new Vec3(q.foot[i][0], q.foot[i][1], q.foot[i][2]), d = foot.subtract(hip);
			double l1 = THIGH * sc, l2 = SHIN * sc, far = Math.min(d.length(), (l1 + l2) * .998);
			Vec3 y = d.normalize(), f = new Vec3(s * .34, 0, -1).normalize();
			foot = hip.add(y.scale(far));
			double k = Math.acos(Mth.clamp((l1 * l1 + far * far - l2 * l2) / (2 * l1 * far), -1, 1));
			f = f.subtract(y.scale(f.dot(y))).normalize();
			Vec3 knee = hip.add(y.scale(Math.cos(k) * l1)).add(f.scale(Math.sin(k) * l1)), hint = new Vec3(-s * .3, 0, 1).normalize();
			r.at[n + T] = hip;
			r.turned[n + T] = bone(hip.subtract(knee).normalize(), hint);
			r.at[n + S] = knee;
			r.turned[n + S] = bone(knee.subtract(foot).normalize(), hint);
			r.at[n + G] = foot;
			r.turned[n + G] = rot(q.toe[i], -s * 13, 0);
		}
		if (q.pitch != 0 || q.bank != 0) { // in flight all of it lies over
			double[][] all = mul(rot(0, 0, q.bank), rot(-q.pitch, 0, 0));
			Vec3 mid = new Vec3(0, 26 * sc, 0), to = mid.subtract(0, q.drop * sc, 0);
			for (int i = 0; i < JOINTS.length; i++) {
				r.at[i] = to.add(turn(all, r.at[i].subtract(mid)));
				r.turned[i] = mul(all, r.turned[i]);
			}
		}
		return r;
	}

	// ================================================================== drawing

	/** At the player's feet, unturned: instead of them ({@link #hides}) or over them while it closes. */
	public static void render(Player p, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
		EndoSymState s = EndoSymState.of(p);
		if (s.big() == 0 || p.isInvisible()) {
			return;
		}
		Mem m = MEMS.computeIfAbsent(p.getId(), k -> new Mem());
		double now = p.level().getGameTime() + partial, age = age(p, s, partial), t; // t: the film's seconds
		Pose q = live(p, m, now, partial);
		if (s.big() > 0) {
			t = age / 20;
			if (age < EndoSymState.GROW + SETTLE) {
				Pose f = film(t);
				f.blend(q, NanoRig.sm((age - EndoSymState.GROW) / SETTLE));
				q = f;
			}
		} else {
			t = Mth.lerp(NanoRig.cl(age / 24), 2.95, .9);
			q.blend(film(t), NanoRig.sm(age / 8));
		}
		double sc = size(t);
		Rig rig = rig(q, sc);
		float yaw = Mth.rotLerp(partial, p.yBodyRotO, p.yBodyRot);
		pose.pushPose();
		pose.mulPose(Axis.YP.rotationDegrees(180 - yaw));
		long[] stage = stages(t, now);
		int over = OverlayTexture.pack(OverlayTexture.u(0f), OverlayTexture.v(p.hurtTime > 0 || p.deathTime > 0));
		pose.pushPose();
		pose.scale((float) (PX * 16), (float) (PX * 16), (float) (PX * 16));
		body(rig, stage, t, now, pose, buffers, light, over);
		pose.popPose();
		head(p, rig, q, t, partial, yaw, pose.last(), buffers, light);
		cables(rig, NanoRig.sm((t - 2.9) / .6), now / 20, pose.last(), buffers, light);
		if (m.fly.at(partial) > .1 && s.big() > 0) {
			jets(p, rig, m.fly.at(partial), partial, pose.last(), buffers);
		}
		double pool = s.big() > 0 ? NanoRig.sm((t - .1) / .7) * (1 - NanoRig.sm(t - 2)) : NanoRig.sm(age / 8) * (1 - NanoRig.sm((age - 18) / 12));
		EndoSymRenderer.puddle(pose.last(), buffers, light, 15 * pool, now);
		if (s.big() > 0 && t < 2.9) {
			strands(rig, t, pose.last(), buffers, light);
		}
		pose.popPose();
	}

	/** Which boxes are drawn with which picture: running metal first, then half and half, then the plates. */
	private static long[] stages(double t, double now) {
		long[] on = new long[PICTURES.length];
		for (int i = 0; i < T0.length; i++) {
			double age = t - T0[i];
			if (age <= 0) {
				continue;
			}
			long b = 1L << i;
			on[age < .55 ? ((int) (now / 3) + i & 1) == 0 ? WET_0 : WET_1 : age < .72 ? MIX_0 : age < .9 ? MIX_1 : BODY] |= b;
			if (age >= .9) {
				on[LIGHTS] |= b;
			}
		}
		return on;
	}

	private static void body(Rig rig, long[] stage, double t, double now, PoseStack pose, MultiBufferSource buffers, int light, int over) {
		if (renderer == null) {
			renderer = new Renderer();
		}
		renderer.rig = rig;
		renderer.time = t;
		renderer.now = now;
		renderer.over = over;
		for (int i = 0; i < stage.length; i++) {
			long shown = i == LIGHTS ? stage[i] & FLAT : stage[i];
			if (shown != 0) {
				renderer.shown = shown;
				RenderType type = i == LIGHTS ? RenderType.eyes(PICTURES[i]) : RenderType.entityCutoutNoCull(PICTURES[i]);
				renderer.render(pose, BODY_OF, buffers, type, buffers.getBuffer(type), i == LIGHTS ? LightTexture.FULL_BRIGHT : light, 0f);
			}
		}
	}

	/** The wearer's helmet: it leaves their own shoulders with the rising mass, sinks in between the big ones and turns as dark a blue as the rest. */
	private static void head(Player p, Rig rig, Pose q0, double t, float partial, float yaw, PoseStack.Pose at, MultiBufferSource buffers, int light) {
		double in = NanoRig.sm((t - 1.75) / .75), off = NanoRig.sm((t - 1) / .9), sc = rig.scale, big = Mth.lerp(off, 1 / .88, 1.08);
		Vec3 c = new Vec3(0, 28 / .88, 0).lerp(rig.on(0, 0, Mth.lerp(in, 16, 23.2) / sc, -1.6 * in), off);
		double lookY = Mth.clamp(Mth.wrapDegrees(p.getViewYRot(partial) - yaw), -60, 60), lookX = Mth.clamp(p.getViewXRot(partial) - q0.pitch, -62, 35); // (lying in the air or the water it still looks ahead)
		double[][] m = mul(off >= 1 ? rig.turned[0] : mul(rot(0, q0.turn * off, q0.roll * off), rot(-q0.lean * off, 0, 0)), rot(-lookX * Mth.lerp(off, 1, .7), -lookY, 0));
		int lamps = com.projecthero.mod.client.ironman.endosym.EndoTint.mix(com.projecthero.mod.client.ironman.endosym.EndoTint.lights(p, partial), 0xFFFF2A20, (float) NanoRig.sm((t - 2) / .8));
		NanoLook look = NanoLook.of(EndoSymSuit.SUIT);
		NanoRig.Part h = NanoRig.PARTS[NanoRig.HEAD];
		int k = 255 - (int) (70 * NanoRig.sm((t - 2) / .8)), dark = 0xFF000000 | k - 12 << 16 | k << 8 | Math.min(255, k + 12);
		for (int pass = 0; pass < 3; pass++) { // the helmet, its lamps in their colour, the glow on top
			VertexConsumer to = buffers.getBuffer(pass == 0 ? RenderType.entityCutoutNoCull(look.texture) : pass == 1 ? RenderType.entityCutoutNoCull(look.glow) : com.projecthero.mod.client.symbiote.SymbioteFxTypes.glowBothSides(look.glow));
			for (int layer = 0; layer < 2; layer++) {
				for (int f = 0; f < 6; f++) {
					Vec3 n = turn(m, EndoSymRenderer.normal(f, new Vec3(-1, 0, 0), new Vec3(0, 1, 0), new Vec3(0, 0, 1)));
					for (int i = 0; i < 4; i++) {
						int u = i == 1 || i == 2 ? h.fw(f) : 0, v = i >= 2 ? h.fh(f) : 0;
						double[] q = NanoRig.pos(h, f, u, v, (layer == 0 ? .3 : h.outer()) + pass * .06);
						Vec3 w = c.add(turn(m, new Vec3(-(q[0] - h.cx()), q[1] - h.cy(), q[2] - h.cz()).scale(big)));
						EndoSymRenderer.put(to, at, new Vec3(-w.x * PX, w.y * PX, w.z * PX), pass == 0 ? dark : pass == 1 ? lamps : com.projecthero.mod.client.ironman.endosym.EndoTint.mix(0xFF000000, lamps, .6f), (h.texU(f, layer == 1) + u) / 64f, (h.texV(f, layer == 1) + v) / 64f,
								pass == 0 ? light : LightTexture.FULL_BRIGHT, pass == 0 ? new Vec3(-n.x, n.y, n.z) : new Vec3(0, 1, 0));
					}
				}
			}
		}
	}

	private static void point(int i, double x, double y, double z) {
		LINE[i][0] = -x * PX;
		LINE[i][1] = y * PX;
		LINE[i][2] = z * PX;
	}

	/** Cables over the shoulders, never quite still. */
	private static void cables(Rig rig, double g, double t, PoseStack.Pose at, MultiBufferSource buffers, int light) {
		if (g <= .02) {
			return;
		}
		VertexConsumer to = buffers.getBuffer(RenderType.entityCutoutNoCull(EndoSymRenderer.WHITE));
		for (int s = -1; s <= 1; s += 2) {
			for (int j = 0; j < 2; j++) {
				Vec3 a = rig.on(0, s * (8.4 - j * 2.6), 20, 5 + j), z = rig.on(0, s * (6 - j * 2.4), 17.6, -7),
						m = rig.on(0, s * (12 + j * 2 + Math.sin(t * 2.2 + j)), 33 - j * 5 + Math.sin(t * 3 + s) * 1.3, -3 + j * 2);
				for (int i = 0; i <= 16; i++) {
					double k = i / 16.0 * g;
					Vec3 c = a.scale((1 - k) * (1 - k)).add(m.scale(2 * k * (1 - k))).add(z.scale(k * k));
					point(i, c.x, c.y, c.z);
				}
				EndoSymRenderer.tube(to, at, 16, .5 * PX, 1, j == 1, light);
			}
		}
	}

	/** Spare metal runs from the pool up to where it is needed. */
	private static void strands(Rig rig, double t, PoseStack.Pose at, MultiBufferSource buffers, int light) {
		int[] to = { S, 6 + S, T, 6 + T, 0, F, 6 + F };
		VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(EndoSymRenderer.WHITE));
		for (int i = 0; i < 14; i++) {
			double a = i / 14.0 * 6.28 + .2, r = 13 + NanoRig.hash(i, 1, 5, 3) * 5, t0 = .5 + NanoRig.hash(i, 5, 5, 0) * .6, t1 = 2.1 + NanoRig.hash(i, 6, 5, 0) * .7;
			double top = NanoRig.sm((t - t0) / .6), low = NanoRig.sm((t - t1 + .35) / .75);
			if (top <= low) {
				continue;
			}
			Vec3 from = new Vec3(Math.cos(a) * r, .1, Math.sin(a) * r), goal = rig.at[to[i % 7]];
			for (int j = 0; j <= 16; j++) {
				double k = Mth.lerp(j / 16.0, low, top), w = Math.sin(k * 3.14);
				Vec3 c = from.lerp(goal, k);
				point(j, c.x + Math.sin(k * 7 + t * 7 + i) * 1.2 * w, c.y + w * 2, c.z + Math.cos(k * 6 + t * 6 + i) * 1.2 * w);
			}
			EndoSymRenderer.tube(out, at, 16, (.8 + NanoRig.hash(i, 7, 5, 0) * .6) * PX, .6, i % 4 == 0, light);
		}
	}

	private static void jets(Player p, Rig rig, double on, float partial, PoseStack.Pose at, MultiBufferSource buffers) {
		VertexConsumer to = buffers.getBuffer(RenderType.entityTranslucentEmissive(EndoSymRenderer.WHITE));
		for (int i = 0; i < 4; i++) {
			int joint = (i & 1) * 6 + (i < 2 ? G : F);
			double y = i < 2 ? -2.6 : -14.6, wide = (i < 2 ? 2.6 : 1.7) * on, far = (7 + 6 * IronManMk3Flight.thrust(p, i, partial, p.tickCount + partial)) * on * (i < 2 ? 1 : .6);
			for (int layer = 0; layer < 2; layer++) {
				double w = wide * (layer == 0 ? .5 : 1), l = far * (layer == 0 ? .7 : 1);
				int colour = layer == 0 ? 0xF0FFF0DC : 0x70FF6A3A;
				Vec3 tip = rig.on(joint, 0, y - l, 0);
				for (int n = 0; n < 6; n++) {
					double a = n * Math.PI / 3, b = (n + 1) * Math.PI / 3;
					Vec3 q = rig.on(joint, Math.cos(a) * w, y, Math.sin(a) * w), r = rig.on(joint, Math.cos(b) * w, y, Math.sin(b) * w);
					for (Vec3 v : new Vec3[] { q, r, tip, tip }) {
						EndoSymRenderer.put(to, at, new Vec3(-v.x * PX, v.y * PX, v.z * PX), colour, .5f, .5f, LightTexture.FULL_BRIGHT, new Vec3(0, 1, 0));
					}
				}
			}
		}
	}

	// ================================================================== first person

	/** Its forearms and fists instead of the player's hands. False: nothing to draw yet, the hands stay. */
	public static boolean firstPerson(Player p, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
		if (!hides(p, partial)) {
			return false;
		}
		EndoSymState s = EndoSymState.of(p);
		Mem m = MEMS.computeIfAbsent(p.getId(), k -> new Mem());
		double now = p.level().getGameTime() + partial, age = age(p, s, partial), t = s.big() > 0 ? age / 20 : Mth.lerp(NanoRig.cl(age / 24), 2.95, .9);
		double up = s.big() > 0 ? NanoRig.sm((t - 2.3) / .6) : 1 - NanoRig.sm(age / 11), hit = now - m.punch;
		NaniteForm form = NaniteForm.of(p);
		double slam = form.kind() == NaniteForm.BIG_SLAM ? now - form.start() : s.big() > 0 && age < EndoSymState.GROW + 12 ? age - EndoSymState.GROW + 11 : 99;
		double raise = slam >= 0 && slam < 24 ? key(slam, 0, 0, 5, .55, 9, -.75, 14, -.65, 24, 0) : 0;
		double walk = p.walkAnimation.position(partial) * .6662, sway = Math.min(1, p.walkAnimation.speed(partial)) * .05;
		for (int i = 0; i < 2; i++) {
			int side = i == R ? 1 : -1;
			double go = hit < 12 && (i == L) == m.left ? key(hit, 0, 0, 1.5, -.25, 4, 1, 6.5, .9, 12, 0) : 0;
			Rig rig = new Rig();
			for (int j = 0; j < JOINTS.length; j++) {
				rig.at[j] = Vec3.ZERO;
				rig.turned[j] = rot(0, 0, 0);
			}
			long[] stage = stages(Math.max(t, 2.31), now), arm = new long[stage.length];
			for (int n = 0; n < stage.length; n++) {
				arm[n] = stage[n] & (i == R ? RIGHT_FIST : LEFT_FIST);
			}
			pose.pushPose();
			pose.translate(side * (1.12 - .5 * Math.max(0, go)), -1.02 - 1.3 * (1 - up) + raise + sway * Math.sin(walk + i * Math.PI) + .22 * Math.max(0, go), -1.75 - .85 * go - .2 * Math.abs(raise));
			pose.mulPose(Axis.YP.rotationDegrees((float) (side * (9 + 14 * Math.max(0, go)))));
			pose.mulPose(Axis.XP.rotationDegrees((float) (104 - 10 * go + 40 * raise)));
			pose.scale(.92f, .92f, .92f);
			pose.translate(0, 8 / 16f, 0);
			body(rig, arm, Math.max(t, 2.31), now, pose, buffers, light, OverlayTexture.NO_OVERLAY);
			pose.popPose();
		}
		return true;
	}

	// ================================================================== GeckoLib

	private static final Body BODY_OF = new Body();
	private static Renderer renderer;

	private static final class Body implements GeoAnimatable {
		private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

		@Override
		public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		}

		@Override
		public AnimatableInstanceCache getAnimatableInstanceCache() {
			return cache;
		}

		@Override
		public double getTick(Object object) {
			return 0;
		}
	}

	private static final class Model extends GeoModel<Body> {
		private static final ResourceLocation GEO = ProjectHeroMod.id("geo/ironman/endo_sym_buster.geo.json");

		@Override
		public ResourceLocation getModelResource(Body b) {
			return GEO;
		}

		@Override
		public ResourceLocation getTextureResource(Body b) {
			return PICTURES[BODY];
		}

		@Override
		public ResourceLocation getAnimationResource(Body b) {
			return null; // no clips: the joints are set from the rig, every time it is drawn
		}

		@Override
		public void handleAnimations(Body b, long instance, AnimationState<Body> state, float partial) {
		}
	}

	private static final class Renderer extends GeoObjectRenderer<Body> {
		Rig rig;
		double time, now;
		long shown;
		int over;

		Renderer() {
			super(new Model());
		}

		@Override
		public int getPackedOverlay(Body b, float u, float partial) {
			return over;
		}

		@Override
		public void preRender(PoseStack pose, Body b, BakedGeoModel model, MultiBufferSource buffers, VertexConsumer buffer, boolean again, float partial, int light, int overlay, int colour) {
			super.preRender(pose, b, model, buffers, buffer, again, partial, light, overlay, colour);
			pose.translate(-.5f, -.51f, -.5f); // undo the object renderer's block-centring
			for (int i = 0; i < JOINTS.length; i++) {
				GeoBone bone = model.getBone(JOINTS[i]).orElseThrow();
				Vec3 at = rig.at[i];
				double[][] m = rig.turned[i];
				float sc = (float) rig.scale;
				bone.updatePosition((float) at.x, (float) at.y, (float) at.z); // GeckoLib turns x round itself
				bone.updateRotation((float) Math.atan2(m[2][1], m[2][2]), (float) Math.asin(Mth.clamp(m[2][0], -1, 1)), (float) Math.atan2(-m[1][0], m[0][0]));
				bone.updateScale(sc, sc, sc);
				for (GeoBone box : bone.getChildBones()) {
					box(box, Integer.parseInt(box.getName().substring(1)));
				}
			}
		}

		private void box(GeoBone box, int n) {
			boolean on = (shown >> n & 1) != 0;
			box.setHidden(!on);
			if (!on) {
				return;
			}
			double u = (time - T0[n]) / .8, grown = (POP >> n & 1) != 0 ? key(u, 0, .25, .7, 1.12, 1.05, .96, 1.35, 1) : key(u, 0, .25, .8, 1.04, 1.2, 1);
			double out = ((FLAT >> n & 1) != 0 ? 1 : Mth.lerp(NanoRig.cl(grown), .7, 1)) - 1;
			float k = (float) (grown * (1 + .05 * Math.sin(now * .95 + n) * (1 - NanoRig.cl(u))));
			box.updateScale(k, k, k);
			box.updatePosition((float) (-box.getPivotX() * out), (float) (box.getPivotY() * out), (float) (box.getPivotZ() * out));
		}
	}
}
