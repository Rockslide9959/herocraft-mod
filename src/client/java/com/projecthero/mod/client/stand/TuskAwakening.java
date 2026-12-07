package com.projecthero.mod.client.stand;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.client.mutation.MutationRender;
import com.projecthero.mod.stand.Tusk;

import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2 Tusk's awakening, the user's own scene ("I want it to be its own original thing but still use the audio from the anime"):
 * first person, the main hand aches, tears open and light pours out; Tusk peeks, ducks, comes out, lands on the hand and only then speaks. Third person: it
 * hops round and over him; stares at his feet until the toenails spin one by one, then the fingernails; carves "movere crus" into the
 * right arm. First person again: it comes up to his face, "chumimiii", and the words fade into the stars.
 * <p>
 * Everything is a pure function of the time ({@link Tusk#awakenAge}), so ears, tail and antennae can trail behind where it was a
 * moment ago. Points are (right, up, ahead): from his feet in the third-person shots, from his eyes in the first-person ones. The
 * first-person hand and Tusk are drawn shrunk towards the eye by {@link #NEAR}: it looks the same and never ends up inside a wall.
 */
public final class TuskAwakening {
	private static final String WORDS = "movērecrūs";
	private static final int FIRST_LINE = 6;
	private static final float NEAR = 0.3f;
	private static final float PX = 0.9375f / 16f;
	/** Half the hand's thickness (blocks). */
	private static final double BACK = 2.05 * PX;
	/** Blocks per model px of Act 1 at its 6-pixel size, and its middle. */
	private static final float TUSK = 0.375f / 45.44f, MIDDLE = 16f;
	private static final Vec3 UP = new Vec3(0, 1, 0);

	/** Where his nails (right hand, left hand) and the middle of his right forearm were last drawn (world). */
	private static final class Drawn {
		final Vec3[][] nails = new Vec3[2][5];
		final Vec3[] dir = new Vec3[2];
		Vec3 arm;
		long at;
	}

	private static final Map<Integer, Drawn> DRAWN = new ConcurrentHashMap<>();
	/** The view he had when the scene began: his eyes are held there. */
	private static float yaw, pitch0;
	private static boolean held;

	private TuskAwakening() {
	}

	static void reset() {
		DRAWN.clear();
		TuskAwakeningMusic.reset();
		held = false;
	}

	/** The local player's scene has the camera. */
	public static boolean active() {
		LocalPlayer p = Minecraft.getInstance().player;
		return p != null && Minecraft.getInstance().getCameraEntity() == p && Tusk.awakenAge(p, 0f) >= 0f;
	}

	/** A first-person shot. */
	static boolean pov(float t) {
		return t < Tusk.AWAKEN_HOP || t >= Tusk.AWAKEN_FACE;
	}

	// ================================================================ curves

	private static float ease(float x) {
		x = Mth.clamp(x, 0f, 1f);
		return x * x * (3f - 2f * x);
	}

	/** 0 to 1 from {@code a} to {@code b}. */
	private static float in(float t, float a, float b) {
		return ease((t - a) / (b - a));
	}

	/** 0 to 1 with a little overshoot. */
	private static float back(float t, float a, float b) {
		float x = Mth.clamp((t - a) / (b - a), 0f, 1f) - 1f;
		return 1f + 2.9f * x * x * x + 1.9f * x * x;
	}

	/** Struck at {@code at}: a swing that dies away. Starts at 0. */
	private static float jolt(float t, float at, float speed, float life) {
		float a = t - at;
		return a < 0f || a > life * 6f ? 0f : Mth.sin(a * speed) * (float) Math.exp(-a / life);
	}

	/** Pressed at {@code at}: straight to 1, then springs back past 0 and settles. */
	private static float press(float t, float at) {
		float a = t - at, b = Math.max(0f, a - 1f);
		return a < 0f || a > 24f ? 0f : Math.min(1f, a) * Mth.cos(b * 0.62f) * (float) Math.exp(-b / 4.2f);
	}

	private static float bump(float t, float at, float half) {
		return ease(1f - Math.abs(t - at) / half);
	}

	private static Vec3 v(double r, double u, double f) {
		return new Vec3(r, u, f);
	}

	/** A (right, up, ahead) direction in the world. */
	private static Vec3 turn(Vec3 l, float yawDeg) {
		double a = yawDeg * Mth.DEG_TO_RAD, s = Math.sin(a), c = Math.cos(a);
		return new Vec3(-s * l.z - c * l.x, l.y, c * l.z - s * l.x);
	}

	private static Vec3 local(Vec3 d, float yawDeg) {
		double a = yawDeg * Mth.DEG_TO_RAD, s = Math.sin(a), c = Math.cos(a);
		return new Vec3(-c * d.x - s * d.z, d.y, -s * d.x + c * d.z);
	}

	/** x, y, z as the columns of a turn. */
	private static Matrix4f basis(Vec3 x, Vec3 y, Vec3 z) {
		return new Matrix4f(new Matrix3f(x.toVector3f(), y.toVector3f(), z.toVector3f()));
	}

	private static float body(Player p, float partial) {
		return Mth.rotLerp(partial, p.yBodyRotO, p.yBodyRot);
	}

	private static Vec3 at(Player p, float partial, Vec3 l) {
		return p.getPosition(partial).add(turn(l, body(p, partial)));
	}

	private static Drawn drawn(Player p) {
		Drawn d = DRAWN.get(p.getId());
		return d != null && d.arm != null && p.level().getGameTime() - d.at < 3 && d.arm.distanceToSqr(p.position()) < 9 ? d : null;
	}

	/** The middle of his right forearm's upper side, from his feet. */
	private static Vec3 wrist(Player p, float partial) {
		Drawn d = drawn(p);
		return d == null ? v(0.36, 0.22, 1.0) : local(d.arm.subtract(p.getPosition(partial)), body(p, partial));
	}

	// ================================================================ the first-person hand (from the eye)

	/** When the skin tears a little further. */
	private static final float[] TEARS = { 62f, 76f, 88f, 98f, 107f };
	private static final float[] TWITCHES = { 9f, 19f, 26f, 31f };
	private static final float[] BLINKS = { 145f, 155f, 176f, 211f, 236f, 316f, 338f, 384f, 412f, 466f, 518f, 636f, 662f, 685f, 716f };

	/** The back of the hand, the way the arm points, and where the back of the hand faces. */
	private record Hand(Vec3 at, Vec3 dir, Vec3 back) {
		Vec3 skin() {
			return at.add(back.scale(BACK));
		}

		/** Out of the tear: between the back of the hand and straight up. */
		Vec3 axis() {
			return back.scale(0.65).add(0, 0.75, 0).normalize();
		}
	}

	/** {@code side}: 1 the right hand, -1 the left. */
	private static Hand hand(float t, float side) {
		Vec3 pos, dir, up;
		double shake, twist = 0.0;
		if (t < Tusk.AWAKEN_HOP) {
			float lift = back(t, 34f, 54f), flat = in(t, 188f, 203f);
			pos = v(0.27, -0.29 - 0.35 * (1f - in(t, 0f, 9f)), 0.72).lerp(v(0.09, -0.16, 0.74), lift).lerp(v(0.05, -0.30, 0.82), flat);
			dir = v(-0.18, 0.02, 1).lerp(v(-0.42, 0.80, 0.42), lift).lerp(v(-0.42, 0.12, 0.9), flat);
			up = v(0.1, 1, -0.12).lerp(v(-0.08, 0.55, -0.85), lift).lerp(v(0, 1, -0.2), flat);
			// it aches: single twitches first, then it never stops trembling, until the creature is out
			for (float at : TWITCHES) {
				pos = pos.add(jolt(t, at, 1.5f, 3f) * 0.03, Math.abs(jolt(t, at, 1.2f, 3f)) * 0.05, 0);
				twist += jolt(t, at, 1.7f, 3f) * 0.22;
			}
			// he turns it to and fro to look at it
			twist += Mth.sin((t - 44f) * 0.24f) * 0.30 * in(t, 42f, 48f) * (1f - in(t, 54f, 62f));
			shake = (0.25 + 0.75 * in(t, 20f, 62f)) * (1f - 0.65f * in(t, 112f, 126f)) * (1f - 0.8f * in(t, 190f, 200f));
			for (float at : TEARS) {
				float j = jolt(t, at, 1.15f, 3.6f);
				pos = pos.add(j * 0.03, -j * 0.035, j * 0.03);
				twist -= j * 0.26;
			}
			// it knocks, climbs, wriggles, lets go; then its weight
			pos = pos.add(0, -press(t, 114f) * 0.01 - press(t, 190f) * 0.06 - press(t, 206f) * 0.085, 0);
			twist += jolt(t, 114f, 0.9f, 4f) * 0.05 + Mth.sin(t * 2.0f) * 0.12 * in(t, 181f, 184f) * (1f - in(t, 188f, 191f)) + jolt(t, 206f, 0.7f, 5f) * 0.14;
		} else { // the forearm across the view, so he can read the words; then the stars
			float lift = in(t, Tusk.AWAKEN_FACE + 6f, Tusk.AWAKEN_FACE + 30f) * (1f - in(t, Tusk.AWAKEN_END - 18f, Tusk.AWAKEN_END - 2f));
			pos = v(0.10, -0.75, 0.62).lerp(v(0.06, -0.22, 0.70), lift);
			dir = v(-0.9, -0.02, 0.42);
			up = v(0.05, 0.6, -0.8);
			shake = 0.25;
			twist = Mth.sin(t * 0.11f) * 0.05 + jolt(t, 703f, 0.6f, 5f) * 0.12;
		}
		pos = pos.add(Mth.sin(t * 2.3f) * 0.0055 * shake, Mth.sin(t * 2.9f + 1f) * 0.0055 * shake + Mth.sin(t * 0.13f) * 0.005, 0);
		dir = dir.normalize();
		up = up.subtract(dir.scale(up.dot(dir))).normalize();
		twist += Mth.sin(t * 2.6f) * 0.02 * shake;
		up = up.scale(Math.cos(twist)).add(dir.cross(up).scale(Math.sin(twist)));
		return side > 0 ? new Hand(pos, dir, up) : new Hand(flip(pos), flip(dir), flip(up));
	}

	private static Vec3 flip(Vec3 v) {
		return new Vec3(-v.x, v.y, v.z);
	}

	/** How far the skin has torn (0-1), in steps, and shut again once it is out. */
	private static float torn(float t) {
		float k = 0f;
		for (float at : TEARS) {
			k += back(t, at, at + 5f) / TEARS.length;
		}
		return Math.max(0f, k * (1f + 0.35f * press(t, 190f)) * (1f - in(t, 198f, 214f)));
	}

	// ================================================================ the creature

	/** One moment of Act 1. {@code stretch} 0 is its own shape, above is taller and thinner, below is squashed. */
	private static final class Act {
		/** In the hand: only what is past this point along this direction is there. */
		Vec3 skin, out;
		Vec3 at = Vec3.ZERO, face = new Vec3(0, 0, -1), up = UP;
		float size = 1f, stretch, spin, blink, eyeX, eyeY, headX, headY, headZ, armL, armR, openL, openR, foreL, foreR, ears, tail, lean;
	}

	/** One hop: from where it was, over {@code h}, to {@code to}, where it looks at {@code see}. */
	private record Hop(float t0, float t1, Vec3 to, double h, Vec3 see, float spin) {
	}

	private static final Vec3 HEAD = v(0, 0.62, 0.95), FEET = v(0, 0.12, -0.96);

	/** The laid-out right forearm, elbow to hand, and across it, away from his face: the words run against the first, their feet towards him. */
	private static final Vec3 ALONG_ARM = new Vec3(0.6, 0, 0.8).normalize(), ACROSS_ARM = new Vec3(ALONG_ARM.z, 0, -ALONG_ARM.x);

	private static Hop[] hops(Vec3 wrist) {
		return new Hop[] { new Hop(230, 231, v(0.22, 0.45, 1.42), 0, HEAD, 0), // (off the hand)
				new Hop(250, 269, v(0.64, 0.74, 0.95), 0.42, HEAD, 0), new Hop(269, 288, v(-0.62, 0.78, 0.95), 0.62, HEAD, 1), // one bounce into the next
				new Hop(288, 308, v(0, 1.07, 0.64), 0.50, v(0, 0.3, 3), 0), new Hop(350, 372, v(0.40, 0.35, -1.02), 0.55, FEET, 0),
				new Hop(486, 506, v(-0.52, 0.56, 1.22), 0.50, v(0, 0.1, 1.45), 1),
				new Hop(535, 557, wrist.add(ACROSS_ARM.scale(0.16)).add(0, 0.13, 0), 0.36, wrist.add(ACROSS_ARM.scale(-0.5)), 0) };
	}

	/** Where it is in the third-person shots, from his feet. */
	private static Vec3 path(Hop[] hops, float t) {
		Vec3 p = hops[0].to;
		for (int i = 1; i < hops.length && t >= hops[i].t0; i++) {
			Hop h = hops[i];
			float x = Mth.clamp((t - h.t0) / (h.t1 - h.t0), 0f, 1f);
			p = p.lerp(h.to, x * 0.6f + ease(x) * 0.4f).add(0, h.h * 4 * x * (1 - x), i == 6 ? 2.6 * x * (1 - x) : 0); // (the last one round the front, not through the camera)
		}
		return p;
	}

	private static float blink(float t) {
		float b = 0f;
		for (float at : BLINKS) {
			b = Math.max(b, bump(t, at, 2.6f) * 1.5f);
		}
		return Math.min(1f, b);
	}

	private static Act third(float t, Vec3 wrist) {
		Act a = new Act();
		Hop[] hops = hops(wrist);
		a.at = path(hops, t).add(0, Mth.sin(t * 0.16f) * 0.012, 0);
		Vec3 see = hops[0].see.subtract(a.at);
		see = new Vec3(see.x, 0, see.z).normalize();
		for (int i = 1; i < hops.length && t >= hops[i].t0 - 6f; i++) {
			Hop h = hops[i];
			Vec3 d = h.see.subtract(a.at);
			d = new Vec3(d.x, 0, d.z);
			see = see.lerp(d.lengthSqr() < 1.0e-4 ? see : d.normalize(), in(t, h.t0, h.t1));
			boolean flows = h.t0 == hops[i - 1].t1, on = i + 1 < hops.length && hops[i + 1].t0 == h.t1;
			if (!flows) {
				a.stretch -= 0.30f * in(t, h.t0 - 6f, h.t0 - 1.5f) * (1f - in(t, h.t0 - 1.5f, h.t0 + 1f)); // it crouches...
			}
			a.stretch += 0.30f * bump(t, h.t0 + (flows ? 5f : 3f), 4.5f) + 0.16f * bump(t, h.t1 - 4f, 3.5f); // ...shoots off long...
			a.stretch -= on ? 0.46f * bump(t, h.t1, 3f) : 0.46f * press(t, h.t1); // ...and lands flat: straight off again, or it stays
			a.spin += h.spin * Mth.TWO_PI * in(t, h.t0 + 1f, h.t1 - 1f);
			float air = in(t, h.t0, h.t0 + 4f) * (1f - in(t, h.t1 - 3f, h.t1 + 2f));
			a.openL += air;
			a.openR += air;
			a.headX -= air * 0.25f;
		}
		a.face = see.lengthSqr() < 1.0e-3 ? new Vec3(0, 0, 1) : see.normalize();
		a.blink = blink(t);
		speak(a, t);
		// on his head it leans over the edge to see his face
		float peer = in(t, 318f, 326f) * (1f - in(t, 338f, 346f));
		a.lean += peer * 0.55f;
		a.headX += peer * 0.6f;
		a.headZ += peer * 0.3f * Mth.sin((t - 318f) * 0.35f);
		// the feet: it leans in, tips its head one way and the other, then points at one toe after the other
		float stare = in(t, 375f, 385f) * (1f - in(t, 480f, 486f));
		a.lean += stare * 0.28f;
		a.headX += stare * 0.22f;
		a.headZ += 0.42f * in(t, 378f, 386f) * (1f - in(t, 390f, 400f)) - 0.36f * in(t, 390f, 400f) * (1f - in(t, 408f, 418f));
		float point = in(t, 420f, 432f) * (1f - in(t, 477f, 484f));
		a.armL += point * 1.25f;
		a.foreL += point * 0.55f;
		for (int i = 0; i < 10; i++) {
			float n = press(t, toe(i));
			a.foreL -= n * 0.35f;
			a.armL += n * 0.22f;
			a.headX += n * 0.16f;
			a.stretch -= n * 0.07f;
			a.at = a.at.add(0, bump(t, finger(i) + 1.5f, 1.8f) * 0.035, 0); // the fingers: it bounces along and claps
			a.stretch += press(t, finger(i)) * 0.10f;
		}
		float joy = in(t, 507f, 513f) * (1f - in(t, 528f, 534f)), clap = 0.5f + 0.5f * Mth.sin(t * 1.1f);
		a.armL += joy * 1.35f;
		a.armR += joy * 1.35f;
		a.openL += joy * (clap * 0.65f - 0.35f);
		a.openR += joy * (clap * 0.65f - 0.35f);
		a.headZ += joy * Mth.sin(t * 0.75f) * 0.22f;
		a.ears += joy * 0.35f + stare * 0.25f;
		// the words: one hand on the arm, the other cutting, a hard pull for every stroke, its head close to the work
		float cut = in(t, 556f, 562f) * (1f - in(t, 630f, 638f));
		float stroke = (t - Tusk.AWAKEN_CUT) / Tusk.AWAKEN_LETTER, s = stroke < 0f || stroke > WORDS.length() ? 0f : Mth.sin(Mth.frac(stroke) * Mth.PI);
		a.at = a.at.add(ALONG_ARM.scale(-cut * along(stroke) * 0.24)).add(0, cut * s * 0.014, 0); // it goes up the arm with the letters
		a.lean += cut * (0.34f + s * 0.12f);
		a.armL += cut * (0.75f + s * 0.45f);
		a.foreL += cut * (0.1f - s * 0.45f);
		a.openL += cut * (s * 0.3f - 0.1f);
		a.armR += cut * 0.55f;
		a.headX += cut * (0.28f - s * 0.12f);
		a.headZ += cut * Mth.sin(stroke * 1.9f) * 0.16f;
		a.ears -= cut * 0.15f;
		// done: it sits up and looks at him
		float done = in(t, 632f, 639f);
		a.headX -= done * 0.35f;
		a.stretch += done * 0.08f;
		trail(a, path(hops, t), path(hops, t - 1f), path(hops, t - 2.5f), path(hops, t - 4f));
		return a;
	}

	/** While it whispers: a little life in the head, the ears and the body. */
	private static void speak(Act a, float t) {
		for (int i = 0; i < Tusk.AWAKEN_VOICE.length - 1; i++) {
			float from = Tusk.AWAKEN_VOICE[i], k = in(t, from - 2f, from + 3f) * (1f - in(t, from + 34f, from + 42f));
			a.headX += k * (Mth.sin(t * 0.8f) * 0.05f - 0.06f);
			a.ears += k * (0.15f + Mth.sin(t * 0.7f) * 0.07f);
			a.stretch += k * Mth.sin(t * 0.8f) * 0.025f;
		}
	}

	/** How far along its line a stroke is (-0.5 at the hand, where the words begin, 0.5 at the elbow end). */
	private static float along(float stroke) {
		float x = Mth.clamp(stroke, 0f, WORDS.length());
		return x < FIRST_LINE - 0.5f ? x / FIRST_LINE - 0.5f
				: Mth.lerp(in(x, FIRST_LINE - 0.5f, FIRST_LINE + 0.4f), Math.min(x, FIRST_LINE) / FIRST_LINE, Math.max(0f, x - FIRST_LINE) / (WORDS.length() - FIRST_LINE)) - 0.5f;
	}

	/** Ears, tail and body lag behind the way it is going. */
	private static void trail(Act a, Vec3 now, Vec3 p1, Vec3 p2, Vec3 p3) {
		Vec3 v = now.subtract(p1), old = p2.subtract(p3).scale(1 / 1.5);
		a.ears += Mth.clamp((float) -(old.y * 0.75 + v.y * 0.25) * 8f, -0.75f, 0.95f);
		a.tail += Mth.clamp((float) old.horizontalDistance() * 7f, 0f, 0.9f);
		a.lean += Mth.clamp((float) (v.x * a.face.x + v.z * a.face.z) * 2.6f, -0.35f, 0.4f);
	}

	/** In the first-person shots, from the eye. Null: still inside the hand. */
	private static Act first(float t, float side, Vec3 rest, Vec3 restFace) {
		if (t < 112f) {
			return null;
		}
		Act a = new Act();
		a.blink = blink(t);
		if (t < Tusk.AWAKEN_HOP) {
			a.at = small(t, side);
			float out = in(t, 190f, 197f), inside = 1f - out;
			if (t < 196f) {
				a.skin = hand(t, side).skin().subtract(a.at);
				a.out = hand(t, side).back;
			}
			a.up = hand(t, side).axis().lerp(UP, out).normalize();
			a.size = Mth.lerp(back(t, 192f, 203f), 0.72f, 1f);
			a.face = new Vec3(-a.at.x, 0, -a.at.z).normalize();
			speak(a, t);
			// the peek, all of it slow: horns, star, eyes; it looks at him, one way, the other -- and sinks back
			float peek = in(t, 127f, 138f) * (1f - in(t, 157f, 164f));
			a.headY += side * (0.55f * in(t, 139f, 144f) - 1.1f * in(t, 146f, 152f) + 0.55f * in(t, 154f, 158f));
			a.eyeX += side * (0.8f * bump(t, 142f, 5f) - 0.8f * bump(t, 150f, 5f));
			a.headX -= 0.35f * peek;
			a.ears -= inside * (0.75f - 0.75f * peek);
			// then up it climbs
			float slow = in(t, 169f, 173f) * (1f - in(t, 179f, 182f));
			a.headZ += slow * Mth.sin((t - 169f) * 0.45f) * 0.22f;
			a.eyeY += 0.7f * in(t, 131f, 137f) * (1f - in(t, 157f, 162f));
			a.ears += 0.8f * in(t, 170f, 178f) * inside;
			// stuck! it plants its hands and wriggles
			float stuck = in(t, 179f, 182f) * (1f - in(t, 189f, 191f));
			a.headZ += stuck * Mth.sin(t * 2.0f) * 0.34f;
			a.stretch += stuck * (Mth.sin(t * 2.0f) * 0.10f - 0.10f) + 0.5f * bump(t, 192f, 4f);
			a.spin += side * Mth.TWO_PI * in(t, 191f, 201f);
			float open = stuck * 0.5f + in(t, 190f, 193f) * (1f - in(t, 204f, 207f)) * 1.2f;
			a.openL += open;
			a.openR += open;
			// down on his hand
			a.stretch -= 0.5f * press(t, 206f);
			float hello = in(t, 212f, 219f);
			a.headZ += hello * side * 0.3f * (1f - in(t, 232f, 241f));
			a.headX -= hello * 0.1f;
			a.stretch -= 0.3f * in(t, 243f, 249f);
			trail(a, small(t, side), small(t - 1f, side), small(t - 2.5f, side), small(t - 4f, side));
			return a;
		}
		a.at = close(t, rest);
		float leave = in(t, Tusk.AWAKEN_END - 20f, Tusk.AWAKEN_END - 2f), talk = in(t, 676f, 680f) * (1f - in(t, 713f, 721f));
		a.face = new Vec3(-a.at.x, 0, -a.at.z).normalize().lerp(restFace, leave).normalize();
		a.stretch += 0.18f * bump(t, 655f, 9f) - 0.2f * press(t, 670f);
		// its head tips over, it looks into one eye and then the other; "chumimiii" goes through all of it, to the ears
		a.headZ += 0.42f * back(t, 680f, 689f) * (1f - in(t, 701f, 708f)) - 0.22f * in(t, 703f, 709f) * (1f - in(t, 715f, 720f));
		a.eyeX += 0.5f * in(t, 662f, 666f) - 1.0f * in(t, 671f, 675f) + 0.5f * in(t, 683f, 685f);
		a.headX += -0.16f * talk + talk * Mth.sin(t * 2.1f) * 0.035f + 0.28f * press(t, 714f);
		a.stretch += talk * (0.05f + Mth.sin(t * 2.1f) * 0.028f) + 0.14f * bump(t, 678f, 3f);
		a.ears += talk * (0.40f + Mth.sin(t * 1.9f) * 0.13f);
		a.armL += talk * 0.95f + Mth.sin(t * 0.21f) * 0.1f;
		a.armR += talk * 0.95f + Mth.sin(t * 0.21f + 1f) * 0.1f;
		a.openL -= talk * 0.15f;
		a.openR -= talk * 0.15f;
		a.lean += 0.12f * talk;
		trail(a, close(t, rest), close(t - 1f, rest), close(t - 2.5f, rest), close(t - 4f, rest));
		return a;
	}

	/** In, on and over the hand. */
	private static Vec3 small(float t, float side) {
		Hand h = hand(t, side);
		float e = 0.30f * in(t, 113f, 126f) + 0.30f * in(t, 126f, 138f) - 0.60f * in(t, 156f, 167f) + 0.76f * in(t, 167f, 181f)
				+ 0.05f * Mth.sin(t * 2.0f) * in(t, 180f, 183f) - 0.12f * in(t, 185f, 189f);
		Vec3 inside = h.skin().add(h.axis().scale(0.72 * (-0.185 + e * 0.36)));
		return inside.lerp(h.at.add(0, 0.34, 0), back(t, 190f, 197f)).lerp(h.at.add(0, BACK + 0.15, 0), Mth.square(Mth.clamp((t - 199f) / 7f, 0f, 1f)));
	}

	/** Up to his face, and off to his shoulder. */
	private static Vec3 close(float t, Vec3 rest) {
		float f = Tusk.AWAKEN_FACE;
		Vec3 p = v(-0.75, 0.30, 1.6).lerp(v(-0.21, 0.05, 0.78), in(t, f, f + 29f)).lerp(v(-0.19, 0.045, 0.71), in(t, 685f, 699f));
		p = p.add(Mth.sin(t * 0.17f) * 0.012, Mth.sin(t * 0.23f) * 0.012, 0);
		float leave = in(t, Tusk.AWAKEN_END - 20f, Tusk.AWAKEN_END - 1f);
		return p.lerp(rest, leave).add(0, Mth.sin(leave * Mth.PI) * 0.06, 0);
	}

	/** {@code at}: from the camera, before {@code near}. */
	private static void draw(PoseStack pose, MultiBufferSource buffers, Act a, Vec3 at, float yawDeg, float t, float near, int light) {
		StandMesh m = StandMesh.get("tusk_act1");
		if (m == null) {
			return;
		}
		m.reset();
		SmallStandRender.act1(m, t, 0f);
		m.bone("head").add(a.headX + a.lean * 0.15f, a.headY, a.headZ);
		m.bone("body").add(a.lean, 0f, 0f);
		m.bone("tail").add(a.tail - a.lean * 0.7f, 0f, 0f);
		for (int i = 0; i < 2; i++) {
			float s = i == 0 ? 1f : -1f;
			String l = i == 0 ? "L" : "R";
			m.bone("ear" + l).add(0f, -s * a.ears * 0.25f, s * a.ears);
			m.bone("ant" + l).add(-a.tail * 0.8f, 0f, -s * a.ears * 0.5f);
			m.bone("whisk" + l).add(0f, 0f, s * a.ears * 0.4f);
			m.bone("arm" + l).add(i == 0 ? -a.armL : -a.armR, 0f, s * (i == 0 ? a.openL : a.openR));
			m.bone("fore" + l).add(i == 0 ? a.foreL : a.foreR, 0f, 0f);
			m.bone("lid" + l).add(1.45f * a.blink, 0f, 0f);
			m.bone("eye" + l).rot(-a.eyeY * 0.3f, a.eyeX * 0.35f, 0f);
		}
		for (int i = 0; i < 5; i++) {
			m.bone("heart" + i).add(a.tail * 0.7f, 0f, 0f);
		}
		Vec3 y = turn(a.up, yawDeg).normalize(), z = turn(a.face, yawDeg);
		z = z.subtract(y.scale(z.dot(y))).normalize();
		float tall = 1f + Mth.clamp(a.stretch, -0.5f, 0.6f), wide = 1f / Mth.sqrt(tall), s = TUSK * a.size * near;
		pose.pushPose();
		pose.translate(at.x * near, at.y * near, at.z * near);
		pose.mulPose(basis(y.cross(z), y, z));
		pose.mulPose(com.mojang.math.Axis.YP.rotation(a.spin));
		pose.scale(s, s, s);
		// squashed about its tail: what it stands on stays where it is
		pose.translate(0f, -18f, 0f);
		pose.scale(wide, tall, wide);
		pose.translate(0f, 18f - MIDDLE, 0f);
		if (a.out != null) {
			Vec3 n = turn(a.out, yawDeg), q = at.add(turn(a.skin, yawDeg)).scale(near);
			m.cut = new org.joml.Vector4f((float) n.x, (float) n.y, (float) n.z, (float) -n.dot(q));
		}
		m.render(pose, buffers, light, 0.17f);
		m.cut = null;
		pose.popPose();
	}

	private static int light(Player p, Vec3 at, float least) {
		int packed = LevelRenderer.getLightColor(p.level(), BlockPos.containing(at));
		return LightTexture.pack(Math.max(LightTexture.block(packed), (int) least), LightTexture.sky(packed));
	}

	/** {@code rest}: where it idles once the scene is over (SmallStandRender). Draws Tusk, and in his own first person the hand too. */
	static void render(PoseStack pose, MultiBufferSource buffers, Player p, float t, float partial, Vec3 rest, float restYaw, Vec3 cam) {
		float body = body(p, partial), side = t < Tusk.AWAKEN_HOP && p.getMainArm() == HumanoidArm.LEFT ? -1f : 1f;
		if (!pov(t)) {
			Act a = third(t, wrist(p, partial));
			Vec3 w = at(p, partial, a.at);
			draw(pose, buffers, a, w.subtract(cam), body, t, 1f, light(p, w, 8));
			return;
		}
		boolean own = p == Minecraft.getInstance().getCameraEntity();
		float view = own ? yaw : body, ry = restYaw * Mth.DEG_TO_RAD;
		Vec3 eye = own ? cam : at(p, partial, HEAD);
		Act a = first(t, side, local(rest.subtract(eye), view), local(new Vec3(-Mth.sin(ry), 0, Mth.cos(ry)), view));
		if (!own) { // everyone else: at the hand he holds up, or in front of his face
			if (a != null) {
				Drawn d = drawn(p);
				Vec3 tip = d == null || t >= Tusk.AWAKEN_HOP ? null : d.nails[side > 0 ? 0 : 1][0];
				Vec3 w = (tip != null ? tip.subtract(turn(hand(t, side).at, view)) : eye.add(0, 0.05, 0)).add(turn(a.at, view));
				draw(pose, buffers, a, w.subtract(cam), view, t, 1f, light(p, w, 8));
			}
			return;
		}
		if (p instanceof AbstractClientPlayer ap && !p.isInvisible()) {
			ownHand(pose, buffers, ap, t, side, light(p, eye, 8));
		}
		if (a != null) {
			float glow = t < Tusk.AWAKEN_HOP ? Math.min(1f, torn(t)) : 0f;
			draw(pose, buffers, a, turn(a.at, view), view, t, NEAR, light(p, eye, 8 + 7 * glow));
		}
		pose.pushPose();
		pose.scale(NEAR, NEAR, NEAR);
		VertexConsumer vc = buffers.getBuffer(com.projecthero.mod.client.omnitrix.OmnitrixFxRenderType.FLAT);
		if (t < Tusk.AWAKEN_HOP) {
			lightOut(vc, pose.last().pose(), t, side);
		} else if (t > 691f && t < 719f) { // the stars come up out of the words
			Hand h = hand(t, 1f);
			for (int i = 0; i < 6; i++) {
				float x = Mth.sin(Mth.clamp((t - 692f - i * 2.5f) / 12f, 0f, 1f) * Mth.PI);
				Vec3 c = h.skin().add(h.back.scale(0.01)).add(h.dir.scale(0.06 - i * 0.055)).add(h.dir.cross(h.back).scale(Mth.sin(i * 2.3f) * 0.07));
				TuskFx.glint(vc, pose.last().pose(), turn(c, view), Vec3.ZERO, 0.09f * x, t * 0.05f + i, 0xFFD23C, x);
			}
		}
		pose.popPose();
	}

	private static void ownHand(PoseStack pose, MultiBufferSource buffers, AbstractClientPlayer p, float t, float side, int light) {
		Hand h = hand(t, side);
		Vec3 y = turn(h.dir, yaw), z = turn(h.back, yaw).scale(-1), end = turn(h.at.add(h.dir.scale(2.5 * PX)), yaw).scale(NEAR);
		boolean slim = p.getSkin().model() == net.minecraft.client.resources.PlayerSkin.Model.SLIM, right = side > 0;
		PlayerRenderer renderer = (PlayerRenderer) Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(p);
		ModelPart arm = right ? renderer.getModel().rightArm : renderer.getModel().leftArm;
		float s = 0.9375f * NEAR, out = (5f + (slim ? 0.5f : 1f)) / 16f;
		pose.pushPose();
		pose.translate(end.x, end.y, end.z);
		pose.mulPose(basis(y.cross(z), y, z));
		pose.scale(s, s, s);
		pose.pushPose();
		pose.translate(right ? out : -out, -(arm.getInitialPose().y + 10f) / 16f, 0f);
		// vanilla's hand hangs 0.1 off straight (the idle sway): straighten it about the shoulder
		float px = (right ? -5f : 5f) / 16f, py = arm.getInitialPose().y / 16f;
		pose.translate(px, py, 0f);
		pose.mulPose(com.mojang.math.Axis.ZP.rotation(right ? -0.1f : 0.1f));
		pose.translate(-px, -py, 0f);
		if (right) {
			renderer.renderRightHand(pose, buffers, light, p);
		} else {
			renderer.renderLeftHand(pose, buffers, light, p);
		}
		pose.popPose();
		pose.scale(1f / 16f, 1f / 16f, 1f / 16f);
		pose.translate(0f, -6f, 0f); // the forearm's frame
		if (t < Tusk.AWAKEN_HOP) {
			crack(pose, buffers, t, slim, side);
		} else {
			words(pose, buffers, t, slim);
		}
		pose.popPose();
	}

	/** The light out of the tear: shafts fanning from the hand, brighter with every tear, motes drifting up. */
	private static void lightOut(VertexConsumer vc, Matrix4f m, float t, float side) {
		float k = torn(t);
		if (k < 0.02f) {
			return;
		}
		Hand h = hand(t, side);
		Vec3 c = h.skin(), across = h.dir.cross(h.back), axis = h.axis();
		float flare = bump(t, 118f, 8f) * 0.7f + bump(t, 191f, 7f) * 1.6f;
		for (float at : TEARS) {
			flare += bump(t, at + 2f, 5f);
		}
		for (int i = 0; i < 11; i++) {
			float x = i / 5f - 1f, flick = 0.75f + 0.25f * Mth.sin(t * 0.43f + i * 2.1f);
			Vec3 from = c.add(across.scale(x * 0.085 * Math.min(1f, k)));
			Vec3 d = axis.add(across.scale(x * 0.75 + Mth.sin(t * 0.05f + i) * 0.12)).add(h.dir.scale(Mth.sin(i * 4.1f + t * 0.03f) * 0.3)).normalize();
			float len = (0.22f + 0.2f * (i * 37 % 10) / 10f) * k * (0.8f + flare * 0.5f);
			TuskFx.ribbon(vc, m, List.of(turn(from, yaw), turn(from.add(d.scale(len)), yaw)), Vec3.ZERO, 0.006f, 0.034f * k, 0xF4FDFF, i % 3 == 0 ? 0xFFB8DC : 0xA8ECFF,
					0.42f * k * flick, 0f);
		}
		TuskFx.glint(vc, m, turn(c.add(h.back.scale(0.01)), yaw), Vec3.ZERO, 0.15f * k + 0.12f * flare, t * 0.02f, 0xA8ECFF, Math.min(1f, 0.45f * k + flare * 0.4f));
		for (int i = 0; i < 9; i++) {
			float n = t * 0.028f + i / 9f, x = Mth.frac(n), g = i * 2.4f + Mth.floor(n) * 1.7f;
			Vec3 q = c.add(axis.scale(x * 0.42)).add(across.scale(Mth.sin(g) * (0.05 + x * 0.16))).add(h.dir.scale(Mth.cos(g) * x * 0.09));
			TuskFx.glint(vc, m, turn(q, yaw), Vec3.ZERO, 0.016f, g, i % 3 == 0 ? 0xFFB8DC : 0xC8F4FF, k * (1f - x) * Math.min(1f, x * 6f));
		}
	}

	// ================================================================ on the arm (px, the forearm's frame)

	private static final float[] JAG = { 0.5f, 0.2f, 0.38f, -0.02f, 0.16f, -0.22f, 0.02f, -0.36f, -0.5f };

	/** A jagged tear across the back of the hand: raw edge, and the light inside. */
	private static void crack(PoseStack pose, MultiBufferSource buffers, float t, boolean slim, float side) {
		float k = torn(t);
		if (k < 0.02f) {
			return;
		}
		float half = side * (slim ? 1.4f : 1.85f) * Math.min(1f, k * 1.15f), beat = 1f + 0.12f * Mth.sin(t * 0.8f);
		tear(pose, buffers, half, 0.86f * k, 0xFF8E1B3C, -2.32f);
		tear(pose, buffers, half * 0.95f, 0.64f * k * beat, 0xFF63D6F2, -2.35f);
		tear(pose, buffers, half * 0.88f, 0.44f * k * beat, 0xFFF6FEFF, -2.38f);
	}

	private static void tear(PoseStack pose, MultiBufferSource buffers, float half, float w, int argb, float z) {
		VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(MutationRender.WHITE));
		int n = JAG.length - 1;
		for (int i = 0; i < n; i++) {
			float a = i * 2f / n - 1f, b = (i + 1) * 2f / n - 1f, wa = w * rag(i) * (1f - a * a) + 0.04f, wb = w * rag(i + 1) * (1f - b * b) + 0.04f;
			quad(vc, pose, argb, z, a * half, 3.5f + JAG[i] - wa, a * half, 3.5f + JAG[i] + wa, b * half, 3.5f + JAG[i + 1] + wb, b * half, 3.5f + JAG[i + 1] - wb);
		}
		// two splits running off it, along the arm
		quad(vc, pose, argb, z, -half * 0.3f - w * 0.3f, 3.3f, -half * 0.3f + w * 0.3f, 3.3f, -half * 0.45f, 3.3f - w * 1.9f, -half * 0.45f, 3.3f - w * 1.9f);
		quad(vc, pose, argb, z, half * 0.4f - w * 0.3f, 3.7f, half * 0.4f + w * 0.3f, 3.7f, half * 0.6f, 3.5f + w * 1.5f, half * 0.6f, 3.5f + w * 1.5f);
	}

	private static float rag(int i) {
		return i % 2 == 0 ? 1.08f : 0.86f;
	}

	private static void quad(VertexConsumer vc, PoseStack pose, int argb, float z, float... xy) {
		for (int i = 0; i < 8; i += 2) {
			vc.addVertex(pose.last(), xy[i], xy[i + 1], z).setColor(argb).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT)
					.setNormal(pose.last(), 0f, 0f, -1f);
		}
	}

	/** The words, cut letter by letter; his to read: from the hand to the elbow, their feet towards him. They go gold and fade as the stars come. */
	private static void words(PoseStack pose, MultiBufferSource buffers, float t, boolean slim) {
		float cut = (t - Tusk.AWAKEN_CUT) / Tusk.AWAKEN_LETTER, fade = 1f - in(t, 697f, 712f), gold = in(t, 687f, 699f);
		Font font = Minecraft.getInstance().font;
		float scale = slim ? 0.105f : 0.112f;
		for (int i = 0; i < WORDS.length() && i < cut && fade > 0.05f; i++) {
			int line = i < FIRST_LINE ? 0 : 1, from = line == 0 ? 0 : FIRST_LINE;
			String all = line == 0 ? WORDS.substring(0, FIRST_LINE) : WORDS.substring(FIRST_LINE), c = WORDS.substring(i, i + 1);
			float x = font.width(WORDS.substring(from, i)) - font.width(all) / 2f, fresh = Math.max(gold, 1f - Mth.clamp((cut - i) / 3f, 0f, 1f));
			Matrix4f m = new Matrix4f(pose.last().pose()).translate(slim ? -0.3f : -0.1f, 2.9f, -2.32f).mul(new Matrix4f(0, -1, 0, 0, 1, 0, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1)).scale(scale, scale, scale);
			int red = (int) Mth.lerp(fresh, 0x9A, 0xFF), green = (int) Mth.lerp(fresh, 0x0C, gold > 0f ? 0xD2 : 0xF0), blue = (int) Mth.lerp(fresh, 0x2C, gold > 0f ? 0x3C : 0xFF);
			font.drawInBatch(c, x, line == 0 ? -9f : 0.5f, (int) (fade * 255) << 24 | red << 16 | green << 8 | blue, false, m, buffers, Font.DisplayMode.POLYGON_OFFSET, 0,
					LightTexture.FULL_BRIGHT);
		}
	}

	/** On the body (TuskHand): where his nails are, the tear and the words. */
	static void arm(PoseStack pose, MultiBufferSource buffers, Player p, ModelPart rightArm, ModelPart leftArm, boolean slim, float partial) {
		float t = Tusk.awakenAge(p, partial);
		if (t < 0f || p.isInvisible()) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		boolean sees = mc.player != null && com.projecthero.mod.stand.Stands.seesStands(mc.player);
		Vec3 cam = mc.getEntityRenderDispatcher().camera.getPosition();
		for (int i = 0; i < 2; i++) {
			boolean right = i == 0;
			pose.pushPose();
			Matrix4f fore = TuskCrawlPose.forearm(right ? rightArm : leftArm, right);
			pose.last().pose().mul(fore);
			pose.last().normal().mul(new Matrix3f(fore));
			Matrix4f m = pose.last().pose();
			Vec3 mid = world(m, 0f, 3f, -2.3f, cam);
			if (mid.distanceToSqr(p.getPosition(partial)) < 9) { // (not the inventory's little figure)
				Drawn d = DRAWN.computeIfAbsent(p.getId(), k -> new Drawn());
				Vector3f[] n = TuskHand.nails(slim);
				for (int k = 0; k < 5; k++) {
					d.nails[i][k] = world(m, n[k].x, n[k].y, n[k].z, cam);
				}
				d.dir[i] = world(m, 0f, 1f, 0f, cam).subtract(world(m, 0f, 0f, 0f, cam)).normalize();
				if (right) {
					d.arm = mid;
				}
				d.at = p.level().getGameTime();
			}
			if (sees && t < Tusk.AWAKEN_HOP && right == (p.getMainArm() == HumanoidArm.RIGHT)) {
				crack(pose, buffers, t, slim, right ? 1f : -1f);
			} else if (sees && right && t >= Tusk.AWAKEN_HOP) {
				words(pose, buffers, t, slim);
			}
			pose.popPose();
		}
	}

	private static Vec3 world(Matrix4f m, float x, float y, float z, Vec3 cam) {
		Vector3f v = m.transformPosition(new Vector3f(x, y, z));
		return cam.add(v.x, v.y, v.z);
	}

	// ================================================================ the body (TuskCrawlPose)

	/** When toenail / fingernail {@code i} (0-9) starts to spin. */
	private static float toe(int i) {
		return Tusk.AWAKEN_FEET + Tusk.AWAKEN_TOES + i * 4;
	}

	private static float finger(int i) {
		return Tusk.AWAKEN_FINGERS + 4 + i * 3;
	}

	/** {yaw, pitch} of the head, degrees from the body: his hand, then wherever it goes. */
	static float[] gaze(float t) {
		if (pov(t)) {
			return new float[] { 4f, t < Tusk.AWAKEN_HOP ? Mth.lerp(in(t, 34f, 54f), 34f, 10f) : -4f };
		}
		float y = 0f, x = press(t, 308f) * 16f; // (it lands on his head)
		Hop[] hops = hops(v(0.36, 0.22, 1.0));
		for (int i = 0; i < 6; i++) { // a moment behind it, so his head follows instead of being nailed to it
			float s = Math.max(Tusk.AWAKEN_HOP, t - 1.5f - i * 1.6f);
			Vec3 d = path(hops, s).subtract(HEAD);
			float turn = (float) Mth.atan2(d.x, d.z) * Mth.RAD_TO_DEG, tilt = (float) -Mth.atan2(d.y, Math.max(0.25, d.horizontalDistance())) * Mth.RAD_TO_DEG;
			if (s > 300f && s < 352f) { // on his head: only his eyes could go higher
				turn = 0f;
				tilt = -14f;
			} else if (s >= Tusk.AWAKEN_FINGERS + 4f && s < Tusk.AWAKEN_CARVE) { // his hands, one and the other
				turn = Mth.sin((s - Tusk.AWAKEN_FINGERS) * 0.2f) * 24f;
				tilt = 34f;
			} else if (s >= Tusk.AWAKEN_CARVE + 8f) {
				turn = 24f;
				tilt = 28f;
			}
			y += Mth.clamp(turn, -46f, 46f) / 6f;
			x += Mth.clamp(tilt, -18f, 42f) / 6f;
		}
		return new float[] { y, x };
	}

	/** How far leg {@code i} (0 right) lifts off the ground (radians): the first twitches in years, one for every nail. */
	static float leg(float t, int i) {
		float k = 0f;
		for (int n = i * 5; n < i * 5 + 5; n++) {
			k += Math.abs(jolt(t, toe(n), 0.8f, 3.2f)) * 0.17f;
		}
		float on = in(t, toe(i * 5), toe(i * 5 + 4)) * (1f - in(t, 618f, 636f));
		return k + on * (0.06f + Mth.sin(t * 0.9f + i * 2f) * 0.018f);
	}

	/** 0-1: he holds up hand {@code side} (1 right, -1 left) in front of his face. */
	static float raised(Player p, float t, float side) {
		boolean main = p.getMainArm() == HumanoidArm.RIGHT == side > 0;
		return (main ? in(t, 34f, 52f) * (1f - in(t, 246f, 258f)) : 0f) + (side > 0 ? in(t, 642f, 662f) * (1f - in(t, 719f, 735f)) : 0f);
	}

	/** 0-1: both hands a little off the ground, the nails spinning up. */
	static float spread(float t) {
		return in(t, Tusk.AWAKEN_FINGERS - 2f, Tusk.AWAKEN_FINGERS + 8f) * (1f - in(t, 528f, 542f));
	}

	/** 0-1: the right arm laid out to be cut. */
	static float laid(float t) {
		return in(t, 528f, 542f) * (1f - in(t, 640f, 650f));
	}

	/** What his hand does of itself: every tear, every stroke. */
	static float flinch(float t) {
		float k = t < 200f ? Mth.sin(t * 2.4f) * 0.1f : 0f;
		for (float at : TEARS) {
			k += jolt(t, at, 1.15f, 3.6f);
		}
		for (int i = 0; i < WORDS.length(); i++) {
			k += jolt(t, Tusk.AWAKEN_CUT + i * Tusk.AWAKEN_LETTER + 1f, 1.3f, 2.2f) * 0.8f;
		}
		return k;
	}

	// ================================================================ the spin (TuskFx)

	private static Vec3 foot(Player p, float partial, float t, int leg) {
		return at(p, partial, v(leg == 0 ? 0.13 : -0.13, 0.12 + Math.sin(leg(t, leg)) * 0.7, -0.97));
	}

	private static final int[] ACROSS = { 3, 1, 0, 2, 4 };

	static void fx(VertexConsumer vc, Matrix4f m, Player p, float t, float partial, Vec3 eye) {
		if (pov(t) && p == Minecraft.getInstance().getCameraEntity()) {
			return; // drawn with the hand
		}
		Vec3 back = turn(v(0, 0, -1), body(p, partial)), side = turn(v(1, 0, 0), body(p, partial));
		Drawn d = drawn(p);
		float end = 1f - in(t, 616f, 636f), over = 1f - in(t, 537f, 549f);
		for (int i = 0; i < 10; i++) {
			int leg = i / 5, n = i % 5;
			float on = back(t, toe(i), toe(i) + 6f) * end, hand = back(t, finger(i), finger(i) + 6f) * over;
			if (t >= toe(i) && on > 0.02f) {
				nail(vc, m, foot(p, partial, t, leg).add(side.scale((n - 2) * (leg == 0 ? 0.05 : -0.05))), back, eye, t, toe(i), on, 0.029f, i);
			}
			if (t >= finger(i) && hand > 0.02f && d != null && d.nails[leg][0] != null && d.nails[leg][4] != null) {
				nail(vc, m, d.nails[leg][ACROSS[n]], d.dir[leg], eye, t, finger(i), hand, 0.027f, i);
			}
		}
		for (int leg = 0; leg < 2; leg++) {
			float s = in(t, toe(leg * 5 + 4), toe(leg * 5 + 4) + 10f) * end;
			if (s > 0.02f) {
				TuskFx.swirl(vc, m, foot(p, partial, t, leg), back, eye, 3, 0.25f * s, -t * 0.8f, TuskFx.CYAN, s * 0.75f);
			}
		}
		// all twenty: the spin goes out over the ground
		float all = (t - finger(9) - 1f) / 9f;
		if (all >= 0f && all < 1f) {
			Vec3 c = p.getPosition(partial).add(0, 0.05, 0);
			TuskFx.ring(vc, m, c, UP, 0.4f + ease(all) * 2.6f, 0.14f * (1f - all), TuskFx.CYAN, 1f - all);
			TuskFx.swirl(vc, m, c, UP, eye, 4, 0.6f + all * 1.6f, -all * 6f, TuskFx.PALE, 1f - all);
		}
		// it bounces on thin air: a ring under it
		Hop[] hops = hops(wrist(p, partial));
		for (int i = 1; i < 3; i++) {
			float a = (t - hops[i].t1) / 9f;
			if (a >= 0f && a < 1f) {
				TuskFx.ring(vc, m, at(p, partial, hops[i].to.add(0, -0.16, 0)), UP, 0.06f + a * 0.26f, 0.035f * (1f - a), 0xFFB8DC, 1f - a);
			}
		}
		// the cut: a spark under its hand
		float stroke = (t - Tusk.AWAKEN_CUT) / Tusk.AWAKEN_LETTER;
		if (stroke >= 0f && stroke < WORDS.length() && d != null && d.dir[0] != null) {
			float along = stroke < FIRST_LINE ? stroke / FIRST_LINE - 0.5f : (stroke - FIRST_LINE) / (WORDS.length() - FIRST_LINE) - 0.5f;
			Vec3 c = d.arm.add(d.dir[0].scale(-along * 0.24)).add(turn(ACROSS_ARM, body(p, partial)).scale(stroke < FIRST_LINE ? 0.03 : -0.04)).add(0, 0.015, 0);
			TuskFx.glint(vc, m, c, eye, 0.05f + 0.07f * Mth.sin(Mth.frac(stroke) * Mth.PI), t * 0.6f, TuskFx.CYAN, 0.9f);
		}
	}

	private static void nail(VertexConsumer vc, Matrix4f m, Vec3 c, Vec3 axis, Vec3 eye, float t, float from, float on, float r, int i) {
		float a = t - from;
		TuskFx.spinningNail(vc, m, c, axis, eye, r * on, a * Math.min(2f, 0.4f + a * 0.06f) + i, 1, Math.min(1f, on)); // it spins up
		if (a < 7f) {
			TuskFx.glint(vc, m, c, eye, 0.2f * (1f - a / 7f), i, TuskFx.PALE, 1f - a / 7f);
			TuskFx.ring(vc, m, c, axis, 0.03f + a * 0.02f, 0.02f, TuskFx.CYAN, 1f - a / 7f);
		}
	}

	// ================================================================ the camera

	/** {x, y, z, yaw, pitch, 1 in first person} for this frame, or null to leave the view alone. */
	public static double[] camera(Player p, float partial) {
		float t = active() ? Tusk.awakenAge(p, partial) : -1f;
		if (t < 0f) {
			held = false;
			return null;
		}
		if (!held) {
			held = true;
			yaw = p.getYRot();
			pitch0 = p.getXRot();
		}
		p.setYRot(yaw);
		p.yRotO = yaw;
		p.setXRot(0f);
		p.xRotO = 0f;
		if (pov(t)) {
			Vec3 eye = p.getEyePosition(partial);
			float pitch = 0f, sway = Mth.sin(t * 0.09f) * 0.5f, turn = Mth.sin(t * 0.07f) * 0.6f;
			if (t < Tusk.AWAKEN_HOP) {
				pitch = Mth.lerp(in(t, 10f, 22f), pitch0 * (1f - in(t, 0f, 10f)), 19f);
				pitch = Mth.lerp(in(t, 36f, 54f), pitch, 7f);
				pitch = Mth.lerp(in(t, 188f, 200f), pitch, 2f);
				turn += 7f * (p.getMainArm() == HumanoidArm.LEFT ? -1f : 1f) * in(t, 10f, 22f) * (1f - in(t, 36f, 54f));
				for (float at : TEARS) {
					sway += jolt(t, at, 1.3f, 3f) * 1.3f; // he starts
				}
				sway -= press(t, 192f) * 2f;
			} else {
				sway -= press(t, 670f) * 1.2f;
				sway *= 1f - in(t, Tusk.AWAKEN_END - 14f, Tusk.AWAKEN_END);
				turn *= 1f - in(t, Tusk.AWAKEN_END - 14f, Tusk.AWAKEN_END);
			}
			return new double[] { eye.x, eye.y, eye.z, yaw + turn, pitch + sway, 1 };
		}
		Vec3 cam, look, w = wrist(p, partial);
		if (t < Tusk.AWAKEN_FEET) { // it hops round him
			float k = (t - Tusk.AWAKEN_HOP) / (Tusk.AWAKEN_FEET - Tusk.AWAKEN_HOP);
			cam = v(1.85, 0.95, 1.75).lerp(v(1.0, 0.95, 2.45), ease(k * 1.15f - 0.1f));
			look = v(0, 0.66, 0.65).lerp(path(hops(w), Math.max(Tusk.AWAKEN_HOP, t - 3f)), 0.5);
		} else if (t < Tusk.AWAKEN_FINGERS) { // his feet
			float k = ease((t - Tusk.AWAKEN_FEET) / 125f);
			cam = v(-0.85, 0.62, -1.95).lerp(v(-0.42, 0.42, -1.75), k);
			look = v(0.16, 0.30, -0.80).lerp(v(0.12, 0.24, -0.86), k);
		} else if (t < Tusk.AWAKEN_CARVE) { // his hands
			cam = v(0.75, 0.66, 2.55).lerp(v(0.45, 0.56, 2.3), ease((t - Tusk.AWAKEN_FINGERS) / 48f));
			look = v(-0.05, 0.47, 1.1);
		} else { // the words
			float k = (t - Tusk.AWAKEN_CARVE) / (Tusk.AWAKEN_FACE - Tusk.AWAKEN_CARVE);
			// from in front of his face, on his side of it: the words the right way up
			cam = w.add(ACROSS_ARM.scale(-0.33 + k * 0.02)).add(ALONG_ARM.scale(0.10)).add(0, 0.56 - k * 0.04, 0);
			look = w.add(ACROSS_ARM.scale(0.07)).add(ALONG_ARM.scale(0.04)).add(0, 0.05 + 0.04 * in(t, 632f, 640f), 0);
		}
		cam = at(p, partial, cam);
		look = at(p, partial, look);
		// never inside a wall
		Vec3 from = p.getPosition(partial).add(0, 0.5, 0);
		HitResult hit = p.level().clip(new ClipContext(from, cam, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, p));
		if (hit.getType() != HitResult.Type.MISS) {
			cam = hit.getLocation().lerp(from, 0.12);
		}
		Vec3 d = look.subtract(cam);
		return new double[] { cam.x, cam.y, cam.z, Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG - 90, -Mth.atan2(d.y, Math.hypot(d.x, d.z)) * Mth.RAD_TO_DEG, 0 };
	}

	// ================================================================ the bars

	static void hud(GuiGraphics g, DeltaTracker delta) {
		if (!active()) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		float t = Tusk.awakenAge(mc.player, delta.getGameTimeDeltaPartialTick(false));
		int w = g.guiWidth(), h = g.guiHeight();
		int bar = (int) (Math.max(26, h * 0.10f) * in(t, 0f, 12f) * (1f - in(t, Tusk.AWAKEN_END - 14f, Tusk.AWAKEN_END - 1f)));
		float flash = bump(t, finger(9) + 1f, 3f) * 0.3f + bump(t, 191f, 4f) * 0.3f;
		if (flash > 0.02f) {
			g.fill(0, bar, w, h - bar, (int) (flash * 255) << 24 | 0xE4FAFF);
		}
		g.fill(0, 0, w, bar, 0xFF000000);
		g.fill(0, h - bar, w, h, 0xFF000000);
		for (int i = 0; i < Tusk.AWAKEN_VOICE.length; i++) {
			int from = Tusk.AWAKEN_VOICE[i];
			float a = Mth.clamp((t - from) / 5f, 0f, 1f) * Mth.clamp((from + 44 - t) / 6f, 0f, 1f);
			if (a > 0.03f) {
				Component c = Component.translatable(i == Tusk.AWAKEN_VOICE.length - 1 ? "subtitle.projecthero.tusk.chumimi" : "subtitle.projecthero.tusk.movere_crus")
						.withStyle(ChatFormatting.ITALIC);
				g.drawString(mc.font, c, (w - mc.font.width(c)) / 2, h - bar / 2 - 4, (int) (a * 255) << 24 | 0xFF9CCB, true);
			}
		}
		if (bar > 20) {
			Component skip = Component.translatable("subtitle.projecthero.tusk.skip");
			g.drawString(mc.font, skip, w - mc.font.width(skip) - 8, bar / 2 - 4, 0xFF707070, false);
		}
	}
}
