package com.projecthero.mod.client.shangchi;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.projecthero.mod.shangchi.ShangAnim;

import net.minecraft.util.Mth;

/**
 * v0.18.11 Shang-Chi: his kung fu, as keys on a time line ({@link ShangAnim} lengths). A key says where the hands and feet are, how the
 * body is turned and how low he stands; {@link ShangPose} points the straight limbs there. Model pixels, like the player model: x to his
 * left, y down (shoulders 2, hips 12, ground 24), z backwards (so forward is minus).
 */
final class ShangClips {
	/** Right hand, left hand, right foot, left foot (x y z each), the body's turn (degrees: to his right, forward, sideways), the hips' move, the whole body's spin. */
	static final int RH = 0, LH = 3, RF = 6, LF = 9, YAW = 12, PITCH = 13, ROLL = 14, HIP = 15, SPIN = 18, FEET = 19, SIZE = 20;

	private static final class Key {
		final float t;
		final float[] v;

		Key(float t, float[] v) {
			this.t = t;
			this.v = v;
		}

		Key r(float x, float y, float z) {
			return set(RH, x, y, z);
		}

		Key l(float x, float y, float z) {
			return set(LH, x, y, z);
		}

		Key rf(float x, float y, float z) {
			return set(RF, x, y, z);
		}

		Key lf(float x, float y, float z) {
			return set(LF, x, y, z);
		}

		Key turn(float yaw, float pitch, float roll) {
			return set(YAW, yaw, pitch, roll);
		}

		Key hip(float x, float y, float z) {
			return set(HIP, x, y, z);
		}

		Key spin(float d) {
			v[SPIN] = d;
			return this;
		}

		/** The feet belong to the clip even while he walks or flies (a kick). */
		Key feet() {
			v[FEET] = 1;
			return this;
		}

		private Key set(int at, float x, float y, float z) {
			v[at] = x;
			v[at + 1] = y;
			v[at + 2] = z;
			return this;
		}
	}

	/** The Iron Fist's stance: left side forward, open lead hand, right fist chambered, weight low. */
	private static final float[] FIST = new Key(0, new float[SIZE]).r(-3, 6.5f, -5).l(1.5f, 3, -8.5f).rf(-3.4f, 24, 4.5f).lf(2.6f, 24, -4).turn(24, 5, 0).hip(0, 1.4f, 0).v;
	/** The Wind's: right side forward, both hands open, one high and one low, as if round a ball. */
	private static final float[] WIND = new Key(0, new float[SIZE]).r(-2.2f, 1.5f, -9).l(2.6f, 8, -5.5f).rf(-2.4f, 24, -5).lf(3.6f, 24, 4.5f).turn(-28, 2, 0).hip(0, 2.2f, 0.5f).v;
	/** Standing easy, hands low. */
	private static final float[] EASY = new Key(0, new float[SIZE]).r(-6, 10.5f, -1).l(6, 10.5f, -1).rf(-2, 24, 0).lf(2, 24, 0).v;

	private static final Map<Integer, List<Key>> CLIPS = new HashMap<>();

	/** How hard he is pushed back while he holds up the other Earth, 0 to 1. */
	static float strain;

	private ShangClips() {
	}

	private static float smooth(float k) {
		k = Mth.clamp(k, 0, 1);
		return k * k * (3 - 2 * k);
	}

	private static Key f(float t) {
		return new Key(t, FIST.clone());
	}

	private static Key w(float t) {
		return new Key(t, WIND.clone());
	}

	private static Key e(float t) {
		return new Key(t, EASY.clone());
	}

	static {
		// ---- the Iron Fist: straight lines from the hips
		CLIPS.put(ShangAnim.FIST_1, List.of(f(0), f(1.2f).r(-5, 7.5f, 0).l(1.2f, 3, -9).turn(40, 4, 0).hip(0, 2, 0.8f),
				f(3).r(0.4f, 2.6f, -11.4f).l(4, 6.5f, -2.6f).turn(-44, 9, 0).hip(0, 1.9f, -2.4f).lf(2.4f, 24, -6).rf(-2.6f, 24, 5.5f),
				f(5.5f).r(0.2f, 2.8f, -10.8f).l(4, 6.5f, -2.8f).turn(-40, 8, 0).hip(0, 1.8f, -2.1f).lf(2.4f, 24, -6).rf(-2.6f, 24, 5.5f), f(11)));
		CLIPS.put(ShangAnim.FIST_2, List.of(f(0).r(0, 3, -10).l(4, 6.5f, -3).turn(-36, 8, 0).hip(0, 1.8f, -2), f(1.2f).r(-2, 4, -7).l(5.6f, 6.5f, 0).turn(-46, 4, 0).hip(0, 2.2f, 0),
				f(3).l(-0.6f, 1.6f, -11.2f).r(-4, 7, -1.6f).turn(48, 9, 0).hip(0, 1.8f, -2.2f).rf(-3, 24, 5).lf(2.2f, 24, -6.5f),
				f(5.5f).l(-0.4f, 2, -10.6f).r(-4, 7, -2).turn(44, 8, 0).hip(0, 1.8f, -2).rf(-3, 24, 5).lf(2.2f, 24, -6.5f), f(11)));
		CLIPS.put(ShangAnim.FIST_3, List.of(f(0).feet(), f(2.5f).r(-1, 4, -6).l(2, 5, -6).turn(30, 8, 0).hip(0, 2.6f, -1).spin(80).rf(-2, 21, 3).lf(1, 24, -1).feet(),
				f(4.6f).r(-3, 5, -4).l(4, 4, -4).turn(0, 14, 0).hip(0, 1, 0).spin(215).rf(-1.6f, 17, -4).lf(0.8f, 24, 0).feet(),
				f(6).r(-5, 5, 2).l(5, 4, -3).turn(-18, -24, -8).hip(0.4f, 0.4f, 1).spin(360).rf(-0.8f, 9.5f, -11.6f).lf(1.2f, 24, 1.5f).feet(),
				f(8).r(-5, 5, 1).l(5, 4, -3).turn(-16, -22, -7).hip(0.4f, 0.4f, 1).spin(360).rf(-0.8f, 10, -11).lf(1.2f, 24, 1.5f).feet(),
				f(11).hip(0, 2, 0).spin(360).rf(-2.6f, 21, -4).lf(1.6f, 24, 1).feet(), f(15).spin(360).feet()));
		CLIPS.put(ShangAnim.FIST_4, List.of(f(0), f(3).r(-4.4f, 9.5f, -1).l(-1.6f, 8.5f, -4).turn(34, 12, 0).hip(0, 4, 1.2f).rf(-4, 24, 5).lf(3, 24, -3).feet(),
				f(4.6f).r(-4.2f, 9, -1.5f).l(-1.4f, 8, -4.2f).turn(32, 12, 0).hip(0, 4.2f, 1).rf(-4, 24, 5).lf(3, 24, -3).feet(),
				f(6).r(-1.7f, 3.5f, -11.2f).l(1.7f, 3.5f, -11.2f).turn(0, 12, 0).hip(0, 2.4f, -3).rf(-3.4f, 24, 6.5f).lf(2.8f, 24, -6.5f).feet(),
				f(11).r(-2, 3.5f, -10.6f).l(2, 3.5f, -10.6f).turn(0, 10, 0).hip(0, 2.4f, -2.8f).rf(-3.4f, 24, 6.5f).lf(2.8f, 24, -6.5f).feet(), f(18)));
		// ---- the Wind: circles
		CLIPS.put(ShangAnim.WIND_1, List.of(w(0), w(1.3f).l(7.8f, 4, 0.5f).r(-1, 3, -8).turn(-58, 2, 4).hip(-0.6f, 2.8f, 0.6f),
				w(3).l(-0.5f, 2.4f, -11).r(-4.4f, 7.5f, -3).turn(34, 6, -3).hip(0.6f, 2.2f, -1.6f).lf(3, 24, -5.5f).rf(-3.4f, 24, 4.5f),
				w(6).l(-5.6f, 4, -7.4f).r(-5, 8, -1.5f).turn(58, 4, -5).hip(0.8f, 2.4f, -1).lf(3, 24, -5.5f).rf(-3.4f, 24, 4.5f), w(11)));
		CLIPS.put(ShangAnim.WIND_2, List.of(w(0).l(-5, 4, -7.5f).r(-5, 8, -2).turn(54, 4, -5).lf(3, 24, -5.5f).rf(-3.4f, 24, 4.5f), w(1.3f).r(4.6f, 6, -5.6f).l(3, 4, -7).turn(50, 5, -5).hip(0.8f, 3, 0.2f),
				w(3).r(-2.6f, 1.8f, -11).l(5, 8, -2).turn(-38, 6, 4).hip(-0.6f, 2.2f, -1.6f), w(6).r(-9, 3, -4.6f).l(4, 7, -3.6f).turn(-60, 2, 5).hip(-0.9f, 2.3f, -0.8f), w(11)));
		CLIPS.put(ShangAnim.WIND_3, List.of(w(0).feet(), w(2.5f).r(-7, 2, -3).l(7, 3, -3).turn(20, 4, 4).hip(-0.6f, 1.6f, 0).lf(6, 18, -1).rf(-1.6f, 24, 0).feet(),
				w(4.5f).r(-8.5f, 3, 0).l(8, 1, 1).turn(0, -14, 8).hip(-1, 0.4f, 0.8f).lf(7, 9, -7).rf(-1.2f, 24, 0.8f).feet(),
				w(6).r(-8, 4, 1.5f).l(7, 2, 2).turn(-22, -20, 2).hip(-0.6f, 0.2f, 1).lf(-0.5f, 5.5f, -10).rf(-1.2f, 24, 1).feet(),
				w(8.5f).r(-6, 4, -3).l(6, 3, -3).turn(-34, -6, -4).hip(0, 1, 0.4f).lf(-5, 15, -7).rf(-1.4f, 24, 0.6f).feet(), w(15).feet()));
		CLIPS.put(ShangAnim.WIND_4, List.of(w(0), w(3).r(3, 5, -6.5f).l(-3, 6, -6.5f).turn(0, 16, 0).hip(0, 4.4f, 0.6f).rf(-4.6f, 24, 1).lf(4.6f, 24, 1).feet(),
				w(4.6f).r(3.2f, 4.6f, -6.4f).l(-3.2f, 5.6f, -6.4f).turn(0, 18, 0).hip(0, 4.8f, 0.4f).rf(-4.6f, 24, 1).lf(4.6f, 24, 1).feet(),
				w(6).r(-7.4f, 2.6f, -7.6f).l(7.4f, 2.6f, -7.6f).turn(0, -4, 0).hip(0, 1.8f, -1.6f).rf(-4.2f, 24, 2.5f).lf(4.2f, 24, -3).feet(),
				w(11).r(-8, 3.4f, -6.4f).l(8, 3.4f, -6.4f).turn(0, -2, 0).hip(0, 2, -1.2f).rf(-4.2f, 24, 2.5f).lf(4.2f, 24, -3).feet(), w(18)));
		// ---- the rings' moves
		CLIPS.put(ShangAnim.SHOOT_R, List.of(f(0).r(-4, 6, -3), f(1.8f).r(-0.6f, 2.6f, -11).l(3.6f, 6, -5).turn(-26, 5, 0), f(4).r(-1, 3, -10.4f).l(3.6f, 6, -5).turn(-22, 5, 0),
				f(8).r(-3, 5, -6.5f).l(2.4f, 4.5f, -7).turn(0, 5, 0)));
		CLIPS.put(ShangAnim.SHOOT_L, List.of(f(0).l(4, 6, -3), f(1.8f).l(0.6f, 2.6f, -11).r(-3.6f, 6, -5).turn(28, 5, 0), f(4).l(1, 3, -10.4f).r(-3.6f, 6, -5).turn(24, 5, 0),
				f(8).l(3, 5, -6.5f).r(-2.4f, 4.5f, -7).turn(0, 5, 0)));
		CLIPS.put(ShangAnim.WHIP, List.of(f(0), f(3.6f).r(-9.6f, 0.5f, 2.5f).l(3, 5, -6.5f).turn(56, 0, 5).hip(-0.8f, 2.4f, 1).rf(-4, 24, 4).lf(3.4f, 24, -4).feet(),
				f(7).r(-6.4f, 3, -8.6f).l(6, 5, -1).turn(6, 10, 0).hip(0, 2.6f, -1).rf(-4, 24, 4).lf(3.4f, 24, -4).feet(),
				f(10.5f).r(4.6f, 4.5f, -8.6f).l(7.4f, 6, 2.4f).turn(-48, 12, -4).hip(0.8f, 2.8f, -1.2f).rf(-3.6f, 24, 4).lf(3.4f, 24, -4).feet(),
				f(14).r(5, 6, -6.6f).l(6.4f, 7, 1).turn(-46, 10, -3).hip(0.8f, 2.4f, -1).rf(-3.6f, 24, 4).lf(3.4f, 24, -4).feet(), f(20)));
		CLIPS.put(ShangAnim.THROW, List.of(f(0), f(3.4f).r(3, 4, -6).l(-3, 5, -6).turn(0, 14, 0).hip(0, 3.6f, 1).rf(-3.6f, 24, 4).lf(3, 24, -3).feet(),
				f(5.2f).r(-3.6f, 3, -10.6f).l(3.6f, 3, -10.6f).turn(0, 10, 0).hip(0, 1.8f, -2.2f).rf(-3.4f, 24, 6).lf(3, 24, -5.5f).feet(),
				f(12).r(-4, 2.6f, -10).l(4, 2.6f, -10).turn(0, 6, 0).hip(0, 1.8f, -1.8f).rf(-3.4f, 24, 6).lf(3, 24, -5.5f).feet(),
				f(16).r(-4.4f, 4.6f, -7.4f).l(4.4f, 4.6f, -7.4f).turn(0, 2, 0).hip(0, 1.8f, 0), f(20)));
		CLIPS.put(ShangAnim.GRAB, List.of(f(0).r(-4, 6, -2), f(2.4f).r(-0.6f, 2.4f, -11).l(3.4f, 6, -4).turn(-28, 6, 0).hip(0, 1.8f, -1.6f),
				f(5).r(-0.8f, 2.6f, -10.6f).l(1.4f, 4, -9).turn(-14, 4, 0).hip(0, 2, -1), f(9).r(-4, 6.5f, -3).l(-0.6f, 4.6f, -7.6f).turn(36, -8, 0).hip(0, 3, 2.4f).feet(),
				f(13).r(-6, 8.4f, 2).l(-1.4f, 6.4f, -5).turn(48, -8, 0).hip(0, 3, 2.8f).feet(),
				f(16).r(-5.4f, 6, 2.6f).l(5, 5, 0).turn(-8, -28, 4).hip(0, 0.4f, 0.8f).rf(-1, 9.4f, -11.8f).lf(1.4f, 24, 1.8f).feet(),
				f(19).r(-5.4f, 6, 2).l(5, 5, 0).turn(-8, -26, 4).hip(0, 0.4f, 0.8f).rf(-1, 10, -11.2f).lf(1.4f, 24, 1.8f).feet(),
				f(23).rf(-2.4f, 20, -4).lf(1.8f, 24, 1.6f).hip(0, 1.4f, 0).feet(), f(30)));
		CLIPS.put(ShangAnim.PALM, List.of(f(0).r(-3.6f, 8.4f, -3).l(0.6f, 6, -5.6f).turn(20, 10, 0).hip(0, 4.4f, 1.4f).rf(-5, 24, 3).lf(5, 24, -2).feet(),
				f(2).r(-5.2f, 9, 0.6f).l(1.6f, 5, -7).turn(44, 8, 0).hip(0, 4.4f, 2.4f).rf(-5, 24, 4).lf(4, 24, -3).feet(),
				f(4).r(-0.4f, 3, -11.4f).l(2.8f, 5.4f, -8).turn(-30, 14, 0).hip(0, 2.8f, -3.6f).rf(-3.6f, 24, 7).lf(3, 24, -7).feet(),
				f(10).r(-0.6f, 3, -10.8f).l(2.8f, 5.4f, -7.8f).turn(-27, 12, 0).hip(0, 2.8f, -3.2f).rf(-3.6f, 24, 7).lf(3, 24, -7).feet(), f(18)));
		CLIPS.put(ShangAnim.DRAGON, List.of(w(0).feet(), w(7).r(-8.5f, -4, -3).l(8.5f, -4, -3).turn(0, -10, 0).hip(0, 0.6f, 0).rf(-3.6f, 24, 1).lf(3.6f, 24, 1).feet(),
				w(12).r(-6, 8.6f, -6).l(6, -5, -5).turn(14, 0, 5).hip(0, 3.4f, 0).rf(-5, 24, 1).lf(5, 24, 1).feet(),
				w(18).r(-3.4f, 9, -2.6f).l(-0.4f, 7, -4).turn(30, 14, 0).hip(0, 4.8f, 1.6f).rf(-5, 24, 3.4f).lf(4.4f, 24, -2.4f).feet(),
				w(22).r(-1.8f, 3.4f, -11.3f).l(1.8f, 3.4f, -11.3f).turn(0, 14, 0).hip(0, 3, -3.4f).rf(-4, 24, 7).lf(3.4f, 24, -7).feet(),
				w(48).r(-2.2f, 3, -10.8f).l(2.2f, 3, -10.8f).turn(0, 11, 0).hip(0, 2.8f, -3).rf(-4, 24, 7).lf(3.4f, 24, -7).feet(), w(60).feet()));
		CLIPS.put(ShangAnim.DASH, List.of(f(0).feet(), f(2.4f).r(-6, 8.6f, 5.4f).l(6, 8.6f, 5.4f).turn(0, 42, 0).hip(0, -0.6f, 1).rf(-2, 20, 8).lf(2, 19.6f, 1).feet(),
				f(7).r(-6, 8.6f, 5).l(6, 8.6f, 5).turn(0, 38, 0).hip(0, -0.4f, 1).rf(-2, 20.4f, 7).lf(2, 19.6f, 0).feet(), f(12).feet()));
		CLIPS.put(ShangAnim.KICK, List.of(e(0).r(-4, 5, -5).l(3, 4, -6).rf(-2, 18, -4).lf(2, 17, 1).turn(0, 0, 0).feet(),
				e(2.4f).r(-5.6f, 5.4f, 3.6f).l(3.4f, 3.4f, -6.4f).turn(-24, -30, 8).hip(0, 0, 1).rf(-0.8f, 10, -11.8f).lf(1.6f, 14.6f, 1.6f).feet(),
				e(10).r(-5.6f, 5.4f, 3.4f).l(3.4f, 3.4f, -6).turn(-22, -30, 8).hip(0, 0, 1).rf(-0.8f, 10.4f, -11.6f).lf(1.6f, 14.6f, 1.8f).feet(), f(16).feet()));
		CLIPS.put(ShangAnim.COUNTER, List.of(f(0), f(1.6f).r(1.4f, 1, -7.6f).l(-1.4f, 2.2f, -8.2f).turn(0, 0, 0).hip(0, 2.4f, 1.2f), f(9).r(1.6f, 1.2f, -7.6f).l(-1.6f, 2.4f, -8.2f)
				.turn(0, 2, 0).hip(0, 2.6f, 1.2f), f(14)));
		CLIPS.put(ShangAnim.THROW_OVER, List.of(f(0).r(-1, 2.4f, -10).l(1, 4, -10).turn(0, 6, 0).feet(), f(3).r(-3, -1.6f, -7).l(-1, 1, -7).turn(40, 8, 0).hip(0, 3.4f, 0).spin(60).feet(),
				f(5).r(-4, -5, -4).l(0, -4, -5).turn(30, 26, 0).hip(0, 3.6f, 1).spin(135).feet(), f(8).r(-3, 9.4f, -7).l(3, 9.4f, -7).turn(0, 46, 0).hip(0, 3, 1.4f).spin(180).feet(),
				f(12).r(-3, 8, -7).l(3, 7, -7).turn(0, 26, 0).hip(0, 2.4f, 1).spin(210).feet(), f(18).spin(360).feet()));
		CLIPS.put(ShangAnim.HOOK, List.of(f(0).r(-6.4f, 8, 3).turn(30, 0, 0), f(1.6f).r(-2.4f, -5.4f, -7.6f).l(4.6f, 7, 0).turn(-26, -4, 0).hip(0, 0.6f, -1), f(10).r(-2.6f, -4, -8).l(4.6f, 7, -1)
				.turn(-18, -2, 0)));
		CLIPS.put(ShangAnim.STOMP, List.of(e(0).feet(), e(4).r(-6, 1, -5).l(6, 1, -5).turn(0, -8, 0).rf(-2.2f, 15, -6).feet(),
				e(6).r(-5, 9, -5).l(5, 9, -5).turn(0, 16, 0).hip(0, 2, 0).rf(-2.2f, 24, -5).feet(), e(10).r(-5, 9, -5).l(5, 9, -5).turn(0, 12, 0).hip(0, 1.6f, 0).rf(-2.2f, 24, -4).feet(),
				e(16).feet()));
		CLIPS.put(ShangAnim.CALL, List.of(f(0), f(3.4f).r(1.6f, 0.4f, -7).l(-1.6f, 1.4f, -7.6f).turn(0, 4, 0).hip(0, 2, 0), f(6).r(-7.6f, 7.4f, -4.4f).l(7.6f, 7.4f, -4.4f).turn(0, -5, 0)
				.hip(0, 1.4f, 0), f(9).r(-7.4f, 7.6f, -4).l(7.4f, 7.6f, -4).turn(0, -4, 0).hip(0, 1.4f, 0), f(14)));
		CLIPS.put(ShangAnim.SKY_FALL, List.of(e(0).r(-7, -9, -1).l(7, -9, -1).turn(0, -6, 0).hip(0, 3, 0).rf(-6.4f, 24, 1).lf(6.4f, 24, -1).feet(),
				e(4).r(-10, 1, 3).l(10, 1, 3).turn(0, -20, 0).hip(0, 3.4f, 2).rf(-6, 24, 2).lf(5, 24, -2).feet(),
				e(10).r(-3.4f, 12.6f, -5.4f).l(5.4f, 9, -1).turn(8, 36, 0).hip(0, 6.6f, 1).rf(-3.2f, 24, 6.2f).lf(2.8f, 24, -4.6f).feet(),
				e(33).r(-3.4f, 12, -5.2f).l(5.4f, 9, -1).turn(8, 31, 0).hip(0, 6.6f, 1).rf(-3.2f, 24, 6.2f).lf(2.8f, 24, -4.6f).feet(), e(44).feet()));
		// ---- without the rings
		CLIPS.put(ShangAnim.SWEEP, List.of(f(0).feet(), f(3).r(-4, 12, -5).l(4, 8, 4).turn(20, 30, 0).hip(0, 6.6f, 1).spin(30).rf(-6, 22.6f, 1).lf(1.4f, 24, -1).feet(),
				f(5).r(-3, 15, -5.6f).l(6, 7, 3).turn(10, 34, 0).hip(0, 7.4f, 1).spin(130).rf(-9.6f, 23, -3.4f).lf(1.4f, 24, -1).feet(),
				f(9).r(-3, 15, -5.6f).l(6, 7, 3).turn(0, 34, 0).hip(0, 7.4f, 1).spin(330).rf(-9.6f, 23, -3.4f).lf(1.4f, 24, -1).feet(),
				f(12).r(-4, 9, -6).l(4, 6, -6).turn(10, 18, 0).hip(0, 5, 0.6f).spin(360).rf(-5, 24, 2).lf(2, 24, -3).feet(), f(18).spin(360).feet()));
		CLIPS.put(ShangAnim.CRESCENT, List.of(f(0).feet(), f(2.6f).r(-7, 3, 1).l(4, 4, -6).turn(34, 4, 6).hip(0.4f, 1.6f, 0).rf(-6.4f, 17, 3).lf(1.4f, 24, 0).feet(),
				f(4.4f).r(-8, 4, 2).l(6, 3, -4).turn(10, -16, 10).hip(1, 0.4f, 0.8f).rf(-9, 8.6f, -6).lf(1, 24, 0.8f).feet(),
				f(6).r(-7.4f, 5, 3).l(6, 5, -2).turn(-30, -24, 2).hip(0.8f, 0.2f, 1).rf(0.4f, 4.4f, -10.4f).lf(1, 24, 1).feet(),
				f(8).r(-6, 6, 2).l(5, 6, -3).turn(-52, -14, -6).hip(0.4f, 0.6f, 0.6f).rf(7, 11, -7.4f).lf(1, 24, 0.8f).feet(),
				f(11).r(-5, 6, -3).l(4, 5, -5).turn(-30, 4, -2).hip(0, 1.8f, 0).rf(2, 21, -5).lf(1.8f, 24, 1).feet(), f(16).feet()));
		CLIPS.put(ShangAnim.BOW, List.of(e(0).feet(), e(6).r(-1.2f, 4, -7.6f).l(1.2f, 4, -7.6f).feet(), e(10).r(-1.2f, 4, -7.6f).l(1.2f, 4, -7.6f).feet(),
				e(16).r(-1.2f, 5, -7).l(1.2f, 5, -7).turn(0, 34, 0).hip(0, 0.2f, 1.4f).feet(), e(22).r(-1.2f, 5, -7).l(1.2f, 5, -7).turn(0, 34, 0).hip(0, 0.2f, 1.4f).feet(),
				e(28).r(-1.2f, 4, -7.6f).l(1.2f, 4, -7.6f).feet(), e(34).feet()));
		CLIPS.put(ShangAnim.LAND, List.of(e(0).r(-6, 5, -3).l(6, 5, -3).feet(), e(3).r(-6.4f, 8.6f, -4).l(6.4f, 8.6f, -4).turn(0, 18, 0).hip(0, 4.6f, 0).rf(-3, 24, 1).lf(3, 24, -2).feet(),
				e(10).feet()));
		// ---- the kit's second round
		CLIPS.put(ShangAnim.RING_KICK, List.of(f(0).feet(), f(3).r(-2, 4, -6).l(4, 5, -5).turn(52, 10, 0).hip(0, 3, 0.4f).spin(35).rf(-2.6f, 24, 4).lf(1, 24, -1.5f).feet(),
				f(5.4f).r(-4, 5, -4).l(4, 4, -4).turn(10, 12, 0).hip(0, 1.2f, 0).spin(210).rf(-3, 15, -4).lf(0.8f, 24, 0).feet(),
				f(8).r(-6, 5, 3).l(5.6f, 4, -2.6f).turn(-26, -26, -8).hip(0.4f, 0.2f, 1).spin(360).rf(-0.8f, 8.6f, -11.8f).lf(1.2f, 24, 1.6f).feet(),
				f(11).r(-6, 5, 2.4f).l(5.6f, 4, -2.6f).turn(-24, -24, -7).hip(0.4f, 0.3f, 1).spin(360).rf(-0.6f, 9.2f, -11.4f).lf(1.2f, 24, 1.6f).feet(),
				f(14.5f).hip(0, 2, 0).spin(360).rf(-2.6f, 21, -4).lf(1.6f, 24, 1).feet(), f(18).spin(360).feet()));
		CLIPS.put(ShangAnim.SLAM, List.of(f(0), f(3.6f).r(-4.6f, -5.4f, -3).l(2.6f, 3, -6).turn(26, -12, 0).hip(0, 0.4f, 0.6f).rf(-3, 24, 3).lf(3, 24, -3).feet(),
				f(7).r(-0.6f, 13.4f, -7.6f).l(6, 8, 3).turn(-14, 44, 0).hip(0, 6.4f, -1).rf(-3.6f, 24, 6.6f).lf(3, 24, -5).feet(),
				f(11).r(-0.6f, 13.2f, -7.6f).l(6, 8, 2.6f).turn(-14, 42, 0).hip(0, 6.4f, -1).rf(-3.6f, 24, 6.6f).lf(3, 24, -5).feet(), f(18)));
		CLIPS.put(ShangAnim.BURST, List.of(f(0).r(-0.8f, 3.2f, -10.4f).l(0.8f, 3.2f, -10.4f).turn(0, 8, 0).hip(0, 2, -1), f(3).r(-9.6f, 2.4f, -5).l(9.6f, 2.4f, -5).turn(0, -8, 0).hip(0, 1.8f, 0.8f),
				f(9).r(-9, 3, -5).l(9, 3, -5).turn(0, -6, 0).hip(0, 1.8f, 0.6f), f(14)));
		CLIPS.put(ShangAnim.LAUNCH, List.of(e(0).r(-4.6f, 5, -5).l(4.6f, 5, -5).turn(0, 16, 0).hip(0, 4.4f, 0).feet(), e(1.8f).r(-5, 13, -2.6f).l(5, 13, -2.6f).turn(0, 24, 0).hip(0, 4.6f, 0).feet(),
				e(4.6f).r(-5.6f, 11.6f, 4).l(5.6f, 11.6f, 4).turn(0, 24, 0).hip(0, 0, 0.6f).rf(-2, 20.6f, 6.6f).lf(2, 22, 3).feet(),
				e(11).r(-6.4f, 9.6f, 3).l(6.4f, 9.6f, 3).turn(0, 20, 0).rf(-2, 21, 5).lf(2, 19.6f, -1).feet(), e(16).r(-6, 8, -2).l(6, 8, -2).feet()));
		CLIPS.put(ShangAnim.HAMMER, List.of(f(0), f(8).r(-2.2f, -6.6f, 1.6f).l(2.2f, -6.6f, 1.6f).turn(0, -14, 0).hip(0, 0.4f, 0.8f).rf(-3.4f, 24, 3).lf(3, 24, -3).feet(),
				f(11).r(-2.2f, -6.8f, 2).l(2.2f, -6.8f, 2).turn(0, -16, 0).hip(0, 0.4f, 1).rf(-3.4f, 24, 3).lf(3, 24, -3).feet(),
				f(16).r(-1.5f, 8.4f, -10).l(1.5f, 8.4f, -10).turn(0, 34, 0).hip(0, 4.6f, -1.6f).rf(-4, 24, 6).lf(3.4f, 24, -6).feet(),
				f(21).r(-1.5f, 8, -10).l(1.5f, 8, -10).turn(0, 31, 0).hip(0, 4.4f, -1.4f).rf(-4, 24, 6).lf(3.4f, 24, -6).feet(), f(28)));
		CLIPS.put(ShangAnim.RINGS_OFF, List.of(e(0), e(4).r(-3.6f, 6, -9.4f).l(3.6f, 6, -9.4f).turn(0, 3, 0), e(9).r(-5, 6.4f, -8.6f).l(5, 6.4f, -8.6f), e(18).r(-5.4f, 7, -8).l(5.4f, 7, -8), e(26)));
		CLIPS.put(ShangAnim.RINGS_ON, List.of(e(0), e(5).r(-5.4f, 7, -8).l(5.4f, 7, -8), e(12).r(-3.6f, 4.8f, -9.8f).l(3.6f, 4.8f, -9.8f).turn(0, -3, 0), e(28).r(-3.4f, 4.6f, -10).l(3.4f, 4.6f, -10), e(34)));
		CLIPS.put(ShangAnim.FETCH, List.of(e(0), e(2.6f).r(-1.4f, 2.8f, -11).l(6, 10, 0).turn(-18, 2, 0), e(6).r(-1.6f, 3, -10.6f).l(6, 10, 0).turn(-15, 2, 0), e(9.4f).r(-3.4f, 4.4f, -7.6f).turn(6, 0, 0), e(14)));
		CLIPS.put(ShangAnim.PUSH, List.of(f(0), f(3).r(-4, 5.4f, -1.6f).l(4, 5.4f, -1.6f).turn(0, 2, 0).hip(0, 3.6f, 2).rf(-3.6f, 24, 4.4f).lf(3, 24, -3).feet(),
				f(5).r(-2, 3.2f, -11.4f).l(2, 3.2f, -11.4f).turn(0, 14, 0).hip(0, 2.4f, -3).rf(-3.4f, 24, 7).lf(2.8f, 24, -6.6f).feet(),
				f(10).r(-2.2f, 3.2f, -10.8f).l(2.2f, 3.2f, -10.8f).turn(0, 12, 0).hip(0, 2.4f, -2.8f).rf(-3.4f, 24, 7).lf(2.8f, 24, -6.6f).feet(), f(16)));
	}

	/** The pose of clip {@code anim} at {@code t} ticks into {@code out}; false when there is none. {@code time} runs on for the held ones. */
	static boolean sample(int anim, float t, double time, boolean wind, float[] out) {
		switch (anim) {
			case ShangAnim.PALM_HOLD -> {
				// the right arm out, the rings run on to it from the left; then the left hand holds it steady while it shakes with their strength
				float in = Mth.clamp(t / 5, 0, 1), give = Mth.clamp((t - 7) / 5, 0, 1), a = 0.18f * give * Mth.sin((float) time * 2.3f);
				Key k = f(0).r(-3.2f, 4.8f + a, -9.6f).l(Mth.lerp(give, 2.4f, 1.2f), Mth.lerp(give, 4.6f, 7.4f) + a, Mth.lerp(give, -9.6f, -6.8f)).turn(18 * in + 10 * give, 6, 0)
						.hip(0, 4.2f * in, 0.8f).rf(-4.8f, 24, 3).lf(4.4f, 24, -2.4f).feet();
				copy(k.v, out);
				return true;
			}
			case ShangAnim.BALL_HOLD -> {
				float in = Mth.clamp(t / 5, 0, 1), a = (float) time * 0.13f;
				copy(f(0).r(-3 + 1.4f * Mth.cos(a), 8.2f + 1.2f * Mth.sin(a), -4.6f).l(1 - 1.4f * Mth.cos(a), 5.2f - 1.2f * Mth.sin(a), -6.4f).turn(14 + 4 * Mth.sin(a), 8, 0)
						.hip(0, 4.6f * in, 0.8f).rf(-5.2f, 24, 1.6f).lf(5.2f, 24, -1.2f).feet().v, out);
				return true;
			}
			case ShangAnim.SKY_HOLD -> { // two flowing sweeps, the throw, and then slow arm forms for as long as he holds it: they rise, shake and he sinks the harder it pushes back
				float low = smooth(t / 8), fling = smooth((t - 18) / 5), form = smooth((t - 32) / 16), a = (float) t * 0.085f, c = Mth.TWO_PI * t / 22, still = 1 - fling;
				float s = form * (0.05f + 0.55f * strain), n = (float) time, calm = 1 - 0.55f * strain, high = -4.5f * strain;
				// the sweeps: great circles before him, one arm half a round behind the other
				float rx = -3.4f - 5 * Mth.sin(c), ry = 5 - 6 * Mth.cos(c), lx = 3.4f - 5 * Mth.sin(c), ly = 5 + 6 * Mth.cos(c);
				// the forms: one hand rises and pushes while the other sinks and draws back
				float fr = Mth.sin(a), gr = Mth.cos(a), fx = Mth.sin(a * 0.5f);
				float qx = -4.4f - 2.6f * gr * calm, qy = -0.6f + high - 5.4f * fr * calm, qz = -8.6f - 1.8f * fr * calm;
				float kx = 4.4f - 2.6f * gr * calm, ky = -0.6f + high + 5.4f * fr * calm, kz = -8.6f + 1.8f * fr * calm;
				float ux = 3.6f, uy = -6.4f, uz = -7.4f; // the throw: both up and forward
				copy(e(0).r(Mth.lerp(form, Mth.lerp(fling, Mth.lerp(low, -5, rx), -ux), qx) + s * Mth.sin(n * 2.7f), Mth.lerp(form, Mth.lerp(fling, Mth.lerp(low, 9, ry), uy), qy) + s * 0.6f * Mth.sin(n * 3.3f + 1),
								Mth.lerp(form, Mth.lerp(fling, Mth.lerp(low, -2, -7.4f), uz), qz) + s * 0.6f * Mth.sin(n * 2.9f + 3))
						.l(Mth.lerp(form, Mth.lerp(fling, Mth.lerp(low, 5, lx), ux), kx) + s * Mth.sin(n * 2.9f + 2), Mth.lerp(form, Mth.lerp(fling, Mth.lerp(low, 9, ly), uy), ky) + s * 0.6f * Mth.sin(n * 3.1f + 4),
								Mth.lerp(form, Mth.lerp(fling, Mth.lerp(low, -2, -7.4f), uz), kz) + s * 0.6f * Mth.sin(n * 2.6f + 5))
						.turn(24 * Mth.sin(c) * still * low + 15 * gr * form * calm, Mth.lerp(form, Mth.lerp(fling, 12 * low, -9), 5 + 5 * strain), s * 0.8f * Mth.sin(n * 1.3f))
						.hip(1.4f * Mth.sin(c) * still * low + 1.3f * gr * form, Mth.lerp(form, Mth.lerp(fling, 5 * low, 1.6f), 3.8f + 1.4f * strain + 0.5f * fx), Mth.lerp(form, -1.4f * fling, -0.8f * fr))
						.rf(-2 - 3.6f * low, 24, 4.6f * low).lf(2 + 3 * low, 24, -4.6f * low).feet().v, out);
				return true;
			}
			case ShangAnim.FLURRY -> { // three ticks a blow, right, left, right
				float a = t * Mth.PI / 3f, s = Mth.cos(a), out1 = Math.max(0, s), out2 = Math.max(0, -s);
				out1 = 1 - (1 - out1) * (1 - out1);
				out2 = 1 - (1 - out2) * (1 - out2);
				float high = Mth.sin(t * 0.9f);
				copy(f(0).r(-3.4f + 3 * out1, 5.6f - (3 + high) * out1, -3.4f - 7.8f * out1).l(3.4f - 3 * out2, 5.6f - (3 - high) * out2, -3.4f - 7.8f * out2).turn(-26 * s, 9, 0)
						.hip(0, 2.4f, -1.6f).rf(-3.4f, 24, 5.4f).lf(2.8f, 24, -5.4f).v, out);
				return true;
			}
			case ShangAnim.SPIN -> { // round and round, a whip in each hand
				float a = Mth.sin((float) time * 0.4f);
				copy(e(0).r(-10.6f, 3.4f + a, -1).l(10.6f, 3.4f - a, -1).turn(0, 5, 0).hip(0, 2.4f, 0).rf(-3, 24, 1.6f).lf(3, 24, -1.6f).spin((float) com.projecthero.mod.shangchi.rings.RingPaths.spun(t)).feet().v, out);
				return true;
			}
			case ShangAnim.VOLLEY -> { // arms wide while they fan out, then hand after hand sends one off
				float open = Mth.clamp(t / 6, 0, 1), go = Mth.clamp((t - 10) / 3, 0, 1), a = t * Mth.PI / 3f, s = Mth.cos(a), r = go * Math.max(0, s), l = go * Math.max(0, -s);
				copy(f(0).r(Mth.lerp(r, -7.6f, -1.6f), Mth.lerp(r, 3.2f, 2.6f), Mth.lerp(r, -6.8f, -11)).l(Mth.lerp(l, 7.6f, 1.6f), Mth.lerp(l, 3.2f, 2.6f), Mth.lerp(l, -6.8f, -11))
						.turn(-16 * s * go, 2, 0).hip(0, 1.8f * open, 0).rf(-3.4f, 24, 4.4f).lf(3, 24, -4).v, out);
				return true;
			}
			case ShangAnim.BEAMS -> {
				float in = Mth.clamp(t / 6, 0, 1), a = t > 8 ? 0.16f * Mth.sin((float) time * 2.7f) : 0;
				copy(f(0).r(Mth.lerp(in, -5, -2.6f), 3.2f + a, Mth.lerp(in, -4, -10.8f)).l(Mth.lerp(in, 5, 2.6f), 3.2f - a, Mth.lerp(in, -4, -10.8f)).turn(0, 11, 0).hip(0, 3 * in, -1.4f * in)
						.rf(-3.6f, 24, 6).lf(3, 24, -5.6f).v, out);
				return true;
			}
			case ShangAnim.DRILL -> { // flat out behind it
				float a = 0.3f * Mth.sin((float) time * 0.9f);
				copy(e(0).r(-2.2f, 2.4f + a, -10.8f).l(2.2f, 2.4f - a, -10.8f).turn(0, 58, 0).hip(0, 0, 2).rf(-1.8f, 17.6f, 9.4f + a).lf(1.8f, 18.4f, 9 - a).feet().v, out);
				return true;
			}
			case ShangAnim.GUARD -> {
				float a = Mth.sin((float) time * 0.15f) * 0.25f;
				copy(f(0).r(-1.6f, 0.6f + a, -8).l(1.8f, 1.4f - a, -8.8f).turn(6, 10, 0).hip(0, 3.2f, 1.2f).rf(-3.8f, 24, 4.6f).lf(3.2f, 24, -3.6f).v, out);
				return true;
			}
			case ShangAnim.KNEEL -> {
				float in = Mth.clamp(t / 6, 0, 1), a = 0.5f * Mth.sin((float) time * 0.16f);
				copy(f(0).r(-3.4f, 9.5f * in, -3 - 1.2f * in).l(5.4f, 9 * in, -1).turn(8 * in, (30 + 3 * a) * in, 0).hip(0, 6.6f * in, 1).rf(-3.2f, 24, 6.2f * in).lf(2.8f, 24, -4.6f * in).v, out);
				return true;
			}
			case ShangAnim.SHIELD -> {
				float a = (float) time * 0.2f;
				copy(f(0).r(-3 + 0.4f * Mth.sin(a), 2.6f, -9.8f).l(3 - 0.4f * Mth.sin(a), 3.4f, -9.8f).turn(0, 6, 0).hip(0, 2.6f, 0.6f).rf(-3.6f, 24, 5).lf(3, 24, -3.4f).v, out);
				return true;
			}
			case ShangAnim.STEPS -> {
				float a = (float) time * Mth.TWO_PI / 10f, s = Mth.sin(a), c = Mth.cos(a);
				copy(e(0).r(-4.4f, 6 - 1.6f * s, -1 + 6.4f * s).l(4.4f, 6 + 1.6f * s, -1 - 6.4f * s).turn(9 * s, 18, 0).hip(0, -0.8f + 0.6f * Math.abs(c), 0)
						.rf(-1.9f, 20.6f + 2.4f * c, -1 - 7.6f * s).lf(1.9f, 20.6f - 2.4f * c, -1 + 7.6f * s).feet().v, out);
				return true;
			}
			default -> {
			}
		}
		List<Key> keys = CLIPS.get(anim);
		if (keys == null) {
			return false;
		}
		int n = keys.size(), i = 0;
		while (i < n - 2 && t >= keys.get(i + 1).t) {
			i++;
		}
		Key a = keys.get(i), b = keys.get(i + 1), z = i > 0 ? keys.get(i - 1) : a, y = i + 2 < n ? keys.get(i + 2) : b;
		float d = b.t - a.t, k = Mth.clamp((t - a.t) / d, 0, 1), k2 = k * k, k3 = k2 * k;
		float h0 = 2 * k3 - 3 * k2 + 1, h1 = k3 - 2 * k2 + k, h2 = -2 * k3 + 3 * k2, h3 = k3 - k2;
		for (int c = 0; c < SIZE; c++) {
			float ma = z == a ? 0 : slope(z, a, b, c) * d, mb = y == b ? 0 : slope(a, b, y, c) * d;
			out[c] = a.v[c] * h0 + ma * h1 + b.v[c] * h2 + mb * h3;
		}
		out[FEET] = Math.max(a.v[FEET], b.v[FEET]);
		// a clip that isn't the stance's own ends in the stance he is in
		if (i == n - 2 && wind != windClip(anim)) {
			float[] st = stance(wind);
			for (int c = 0; c < SPIN; c++) {
				out[c] = Mth.lerp(h2, out[c], st[c]);
			}
		}
		return true;
	}

	/** Through a key without overshooting it: flat where the motion turns round. */
	private static float slope(Key a, Key b, Key c, int i) {
		float d0 = (b.v[i] - a.v[i]) / (b.t - a.t), d1 = (c.v[i] - b.v[i]) / (c.t - b.t);
		return d0 * d1 <= 0 ? 0 : 2 * d0 * d1 / (d0 + d1);
	}

	private static boolean windClip(int a) {
		return a >= ShangAnim.WIND_1 && a <= ShangAnim.WIND_4 || a == ShangAnim.DRAGON;
	}

	static float[] stance(boolean wind) {
		return wind ? WIND : FIST;
	}

	static float[] easy() {
		return EASY;
	}

	/** The stance with his breath in it. */
	static void idle(boolean wind, double time, float[] out) {
		copy(stance(wind), out);
		float b = Mth.sin((float) time * 0.12f), c = Mth.cos((float) time * 0.12f);
		out[HIP + 1] += b * 0.22f;
		if (wind) { // his hands never stop circling
			out[RH] += c * 0.9f;
			out[RH + 1] += b * 0.8f;
			out[LH] -= c * 0.9f;
			out[LH + 1] -= b * 0.8f;
		} else {
			out[RH + 1] += b * 0.3f;
			out[LH + 1] += b * 0.35f;
			out[LH + 2] += c * 0.3f;
		}
	}

	static void copy(float[] a, float[] b) {
		System.arraycopy(a, 0, b, 0, SIZE);
	}
}
