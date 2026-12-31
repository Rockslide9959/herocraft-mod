package com.projecthero.mod.client.sentry;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.sentry.Sentry;
import com.projecthero.mod.sentry.SentryAnim;
import com.projecthero.mod.sentry.SentryConfig;
import com.projecthero.mod.sentry.SentryStrikes;
import com.projecthero.mod.sentry.data.SentryState;
import com.projecthero.mod.sentry.network.SentryFxPayload;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import org.joml.Vector3f;

/**
 * v0.18.11 Sentry, moveset 3: the light of his new moves, in the soft look of {@link SentryGlowFx} (which calls {@link #draw} once for the colour
 * and once for the light in it). Everything is worked out from the payload and its age. None of these are beams between two fighters (the storm's
 * come down from the sky), so nothing here takes part in a beam clash.
 */
final class SentryStrikeFx {
	private static final int GOLD = 0xFFAE30, HOT = 0xFFF4D0, DEEP = 0xFFA62A;

	private SentryStrikeFx() {
	}

	static boolean draws(int kind) {
		return kind >= SentryFxPayload.IMPACT && kind <= SentryFxPayload.TWIN_HIT;
	}

	private static float hash(int i, int salt) {
		return SentryGlowFx.hash(i, salt);
	}

	private static float smooth(float a, float b, float x) {
		return SentrySuitUp.smooth(a, b, x);
	}

	private static Vector3f rel(double x, double y, double z, Vec3 cam) {
		return new Vector3f((float) (x - cam.x), (float) (y - cam.y), (float) (z - cam.z));
	}

	private static Vector3f v(Vec3 a) {
		return new Vector3f((float) a.x, (float) a.y, (float) a.z);
	}

	/** Less of it right in front of the eyes. */
	private static float near(Vector3f p) {
		return Mth.clamp((p.length() - 0.6f) / 3f, 0.12f, 1f);
	}

	/** A glowing ball: a halo, and its bright heart. */
	private static void ball(VertexConsumer vc, boolean veil, Vector3f p, float r, float a) {
		if (veil) {
			SentrySuitUp.sprite(vc, p.x, p.y, p.z, r * 2.1f, GOLD, 0.6f * a);
			SentrySuitUp.sprite(vc, p.x, p.y, p.z, r * 1.3f, GOLD, 0.9f * a);
		} else {
			SentrySuitUp.sprite(vc, p.x, p.y, p.z, r * 2.4f, DEEP, 0.4f * a);
			SentrySuitUp.sprite(vc, p.x, p.y, p.z, r * 1.1f, HOT, a);
			SentrySuitUp.sprite(vc, p.x, p.y, p.z, r * 0.7f, HOT, a);
		}
	}

	/** A line of light: a wide soft edge, a thin bright core. */
	private static void line(VertexConsumer vc, boolean veil, Vector3f a, Vector3f b, float wa, float wb, float aa, float ab) {
		if (veil) {
			SentrySuitUp.strip(vc, a, b, wa * 1.5f, wb * 1.5f, GOLD, 0.8f * aa, 0.8f * ab);
		} else {
			SentrySuitUp.strip(vc, a, b, wa * 1.9f, wb * 1.9f, DEEP, 0.35f * aa, 0.35f * ab);
			SentrySuitUp.strip(vc, a, b, wa * 0.6f, wb * 0.6f, HOT, aa, ab);
		}
	}

	/** A ring round the line {@code dir}. */
	private static void hoop(VertexConsumer vc, boolean veil, Vector3f c, Vector3f dir, float r, float w, float a) {
		Vector3f u = SentryGlowFx.side(dir, new Vector3f()), t = new Vector3f(dir).cross(u), p = new Vector3f(), q = new Vector3f();
		int n = 26;
		for (int i = 0; i < n; i++) {
			on(c, u, t, i * Mth.TWO_PI / n, r, p);
			on(c, u, t, (i + 1) * Mth.TWO_PI / n, r, q);
			line(vc, veil, p, q, w, w, a, a);
		}
	}

	private static Vector3f on(Vector3f c, Vector3f u, Vector3f t, float ang, float r, Vector3f out) {
		float x = Mth.cos(ang) * r, y = Mth.sin(ang) * r;
		return out.set(c.x + u.x * x + t.x * y, c.y + u.y * x + t.y * y, c.z + u.z * x + t.z * y);
	}

	static void draw(VertexConsumer vc, boolean veil, ClientLevel level, SentryFxPayload p, float age, float partial, Vec3 cam) {
		Vector3f at = rel(p.x(), p.y(), p.z(), cam), to = rel(p.tx(), p.ty(), p.tz(), cam);
		Entity owner = p.owner() < 0 ? null : level.getEntity(p.owner());
		Minecraft mc = Minecraft.getInstance();
		boolean own = owner != null && owner == mc.player && mc.options.getCameraType().isFirstPerson();
		switch (p.kind()) {
			case SentryFxPayload.IMPACT -> impact(vc, veil, at, p.size(), age, p.ticks());
			case SentryFxPayload.CHARGE -> {
				SentryState s = owner instanceof Player o ? Sentry.peek(o) : null;
				if (s != null && s.chargeStart != 0L) {
					charge(vc, veil, v(SentryClipPose.hand((Player) owner, 1, partial, cam)), SentryStrikes.charge(s, level.getGameTime() + partial), age, own ? 0.4f : 1f);
				}
			}
			case SentryFxPayload.SHOCK -> shock(vc, veil, at, to.sub(at).normalize(), p.size(), age, p.ticks());
			case SentryFxPayload.SCRAPE -> scrape(vc, veil, at, to, p.size(), age, p.ticks());
			case SentryFxPayload.RAM -> {
				if (owner != null) {
					ram(vc, veil, owner, age, p.ticks(), partial, cam, own);
				}
			}
			case SentryFxPayload.BLAST -> {
				float k = Math.min(1f, age / Math.max(1, p.ticks())), tail = Math.max(0f, k - 1.1f / Math.max(1, p.ticks()));
				Vector3f head = new Vector3f(at).lerp(to, k), end = new Vector3f(at).lerp(to, tail);
				float a = near(head) * (age > p.ticks() ? 0f : 1f);
				line(vc, veil, head, end, 0.16f, 0.02f, a, 0f);
				ball(vc, veil, head, 0.2f, a);
			}
			case SentryFxPayload.BLAST_HIT -> burst(vc, veil, at, p.size(), age, p.ticks());
			case SentryFxPayload.LANCES -> {
				if (owner instanceof Player o) {
					lances(vc, veil, o, age, partial, cam, own);
				}
			}
			case SentryFxPayload.LANCE_FLY -> {
				if (age <= p.ticks()) {
					if (owner != null) {
						to = v(owner.getPosition(partial).add(0, owner.getBbHeight() * 0.5, 0).subtract(cam));
					}
					Vector3f dir = new Vector3f(to).sub(at);
					float len = Math.max(0.1f, dir.length()), k = age / p.ticks();
					dir.div(len);
					Vector3f head = new Vector3f(at).lerp(to, k), end = new Vector3f(head).sub(new Vector3f(dir).mul(Math.min(len * k + 0.4f, 4.5f)));
					line(vc, veil, head, end, 0.14f, 0.01f, near(head), 0f);
					lance(vc, veil, head, dir, 0.9f, near(head));
				}
			}
			case SentryFxPayload.STORM_AREA -> {
				float a = smooth(0f, 4f, age) * (1f - smooth(4.5f, p.ticks(), age));
				SentrySuitUp.ring(vc, at.x, at.y, at.z, p.size(), 0.16f, veil ? GOLD : HOT, (veil ? 0.9f : 0.75f) * a);
				SentrySuitUp.ring(vc, at.x, at.y, at.z, p.size() * 0.55f, 0.07f, veil ? GOLD : HOT, 0.45f * a);
				SentryGlowFx.patch(vc, new Vector3f(at).add(0, 0.03f, 0), p.size() * 1.3f, veil ? GOLD : DEEP, (veil ? 0.22f : 0.2f) * a);
			}
			case SentryFxPayload.SUNBEAM -> sunbeam(vc, veil, at, to, p.size(), age, p.ticks());
			case SentryFxPayload.CYCLONE -> {
				SentryState s = owner instanceof Player o ? Sentry.peek(o) : null;
				float left = s != null && s.anim == SentryAnim.CYCLONE ? 1f : 0f;
				if (left > 0f) {
					cyclone(vc, veil, v(owner.getPosition(partial).subtract(cam)), owner.getViewYRot(partial), p.size(), age, own);
				}
			}
			case SentryFxPayload.TWIN -> twinMark(vc, veil, at, to, p, age);
			case SentryFxPayload.TWIN_HIT -> twinHit(vc, veil, at, p.size(), age, p.ticks());
			default -> {
			}
		}
	}

	private static final int INK = 0x0C0416, VIOLET = 0x7A2CE0;

	/** Part of a ring lying on the ground. */
	private static void arc(VertexConsumer vc, Vector3f c, float r, float w, float from, float turn, int rgb, float a) {
		Vector3f p = new Vector3f(), q = new Vector3f();
		int n = 16;
		for (int i = 0; i < n; i++) {
			float a0 = from + turn * i / n, a1 = from + turn * (i + 1) / n;
			p.set(c.x + Mth.cos(a0) * r, c.y + 0.07f, c.z + Mth.sin(a0) * r);
			q.set(c.x + Mth.cos(a1) * r, c.y + 0.07f, c.z + Mth.sin(a1) * r);
			flat(vc, p, q, w, rgb, a);
		}
	}

	/** Light and Shadow, before they meet: the ring (half light, half dark) with its own closing in it, and the trails behind the two. */
	private static void twinMark(VertexConsumer vc, boolean veil, Vector3f from, Vector3f spot, SentryFxPayload p, float age) {
		float life = p.ticks(), in = smooth(0f, 5f, age), r = p.size(), close = Mth.clamp(age / life, 0f, 1f);
		if (age > life + 0.5f) {
			return;
		}
		float way = (float) Mth.atan2(spot.z - from.z, spot.x - from.x);
		for (int side = 1; side >= -1; side -= 2) { // light on his right hand's side of the line, shadow on the other
			boolean lit = side > 0;
			float start = way + (lit ? 0f : Mth.PI), beat = 0.85f + 0.15f * Mth.sin(age * 0.9f);
			int rgb = lit ? veil ? GOLD : HOT : veil ? INK : VIOLET;
			float a = (lit ? 0.95f : veil ? 0.95f : 0.45f) * in * beat;
			arc(vc, spot, r, 0.17f, start, Mth.PI, rgb, a);
			arc(vc, spot, r * (1f - close * 0.94f), 0.12f, start, Mth.PI, rgb, a);
			Vec3 f = new Vec3(from.x, from.y, from.z), s = new Vec3(spot.x, spot.y, spot.z);
			Vector3f a0 = new Vector3f(), a1 = new Vector3f();
			for (int i = 0; i < 9; i++) {
				float t0 = age - i * 0.75f, t1 = t0 - 0.75f;
				if (t1 < 0f) {
					break;
				}
				Vec3 q0 = SentryStrikes.twinSpot(f, s, side, t0), q1 = SentryStrikes.twinSpot(f, s, side, t1);
				a0.set((float) q0.x, (float) q0.y + 1f, (float) q0.z);
				a1.set((float) q1.x, (float) q1.y + 1f, (float) q1.z);
				float k0 = 1f - i / 9f, k1 = 1f - (i + 1) / 9f;
				if (lit) {
					line(vc, veil, a0, a1, 0.34f * k0, 0.34f * k1, 0.7f * k0 * near(a0), 0.7f * k1 * near(a1));
				} else {
					SentrySuitUp.strip(vc, a0, a1, (veil ? 0.6f : 0.75f) * k0, (veil ? 0.6f : 0.75f) * k1, veil ? INK : VIOLET, (veil ? 0.85f : 0.3f) * k0 * near(a0), (veil ? 0.85f : 0.3f) * k1 * near(a1));
				}
			}
		}
	}

	/** They meet: a white heart, light thrown out on one side and black on the other, both rings running out over the ground. */
	private static void twinHit(VertexConsumer vc, boolean veil, Vector3f at, float r, float age, float life) {
		float k = Mth.clamp(age / life, 0f, 1f), out = 1f - (1f - k) * (1f - k) * (1f - k), a = 1f - smooth(0.25f, 1f, k);
		Vector3f c = new Vector3f(at).add(0, 0.9f, 0), p = new Vector3f(), q = new Vector3f();
		ball(vc, veil, c, r * (0.34f - 0.2f * k), a * near(c));
		for (int i = 0; i < 44; i++) {
			boolean lit = (i & 1) == 0;
			float ang = i * 2.39996f, y = 0.05f + 0.95f * hash(i, 121), h = Mth.sqrt(Math.max(0f, 1f - y * y * 0.8f));
			float far = r * (0.25f + (0.65f + 0.75f * hash(i, 122)) * out), w = (0.05f + 0.11f * hash(i, 123)) * (1f - k) + 0.01f;
			p.set(c.x + Mth.cos(ang) * h * far, c.y + y * far * 0.95f - 0.6f, c.z + Mth.sin(ang) * h * far);
			q.set(p).lerp(c, 0.55f);
			if (lit) {
				line(vc, veil, p, q, w * 0.5f, w, a * near(p), 0f);
			} else {
				SentrySuitUp.strip(vc, p, q, w * (veil ? 1.8f : 2.6f), w, veil ? INK : VIOLET, (veil ? 0.95f : 0.35f) * a * near(p), 0f);
			}
		}
		arc(vc, at, r * (0.2f + 0.95f * out), 0.35f * (1f - k) + 0.04f, 0f, Mth.TWO_PI, veil ? GOLD : HOT, 0.9f * a);
		arc(vc, at, r * (0.1f + 0.75f * out), 0.4f * (1f - k) + 0.04f, 0f, Mth.TWO_PI, veil ? INK : VIOLET, (veil ? 0.95f : 0.35f) * a);
		SentryGlowFx.patch(vc, new Vector3f(at).add(0, 0.05f, 0), r * 1.2f, veil ? INK : DEEP, (veil ? 0.7f : 0.35f) * a);
	}

	private static void impact(VertexConsumer vc, boolean veil, Vector3f at, float r, float age, float life) {
		float k = Mth.clamp(age / life, 0f, 1f), out = 1f - (1f - k) * (1f - k), a = (1f - k) * near(at);
		ball(vc, veil, at, r * (0.42f - 0.25f * k), a);
		Vector3f p = new Vector3f(), q = new Vector3f();
		for (int i = 0; i < 11; i++) {
			float ang = i * 0.571f + hash(i, (int) (r * 10)) * 0.5f, y = hash(i, 41) * 1.7f - 0.85f, h = Mth.sqrt(Math.max(0f, 1f - y * y));
			float far = r * (0.35f + (0.7f + 0.7f * hash(i, 42)) * out);
			p.set(at.x + Mth.cos(ang * 6f) * h * far, at.y + y * far, at.z + Mth.sin(ang * 6f) * h * far);
			q.set(p).lerp(at, 0.45f);
			line(vc, veil, p, q, 0.05f * r * (1f - k) + 0.01f, 0.01f, a, 0f);
		}
	}

	private static void charge(VertexConsumer vc, boolean veil, Vector3f hand, float f, float age, float eye) {
		float beat = f >= 1f ? 0.12f * Mth.sin(age * 1.4f) : 0f;
		ball(vc, veil, hand, (0.1f + 0.3f * f + beat * 0.3f) * (eye < 1f ? 0.45f : 1f), (0.5f + 0.5f * f) * (eye < 1f ? 0.8f : 1f));
		Vector3f p = new Vector3f(), q = new Vector3f();
		for (int i = 0; i < 16; i++) { // light drawn into the fist, faster the fuller it is
			float t = (age * (0.05f + 0.05f * f) + hash(i, 51)) % 1f, r = (1f - t) * (0.6f + 1.5f * hash(i, 52)) * eye;
			float ang = hash(i, 53) * Mth.TWO_PI + age * 0.07f, y = hash(i, 54) * 1.6f - 0.8f;
			p.set(hand.x + Mth.cos(ang) * r, hand.y + y * r, hand.z + Mth.sin(ang) * r);
			q.set(p).lerp(hand, 0.3f);
			line(vc, veil, q, p, 0.03f, 0.005f, t * (0.4f + 0.6f * f), 0f);
		}
	}

	private static void shock(VertexConsumer vc, boolean veil, Vector3f from, Vector3f dir, float length, float age, float life) {
		Vector3f c = new Vector3f(), e = new Vector3f();
		for (int i = 0; i < 4; i++) {
			float k = Mth.clamp((age - i * 1.5f) / (life * 0.6f), 0f, 1f);
			if (k <= 0f || k >= 1f) {
				continue;
			}
			float gone = 1f - (1f - k) * (1f - k);
			c.set(from).add(new Vector3f(dir).mul(length * gone));
			hoop(vc, veil, c, dir, 0.5f + 0.3f * length * gone * (1f - 0.13f * i), 0.13f * (1f - k) + 0.03f, (1f - k) * near(c));
		}
		float a = 1f - smooth(2f, life * 0.7f, age), k = smooth(0f, 5f, age);
		Vector3f u = SentryGlowFx.side(dir, new Vector3f()), t = new Vector3f(dir).cross(u), p = new Vector3f(), q = new Vector3f();
		for (int i = 0; i < 18; i++) { // the air torn open along it
			float ang = i * 2.4f, r = 0.2f + 0.8f * hash(i, 61), l0 = length * k * hash(i, 62) * 0.7f, l1 = Math.min(length, l0 + length * k * 0.35f);
			on(from, u, t, ang, r * (0.4f + l0 * 0.28f), p).add(new Vector3f(dir).mul(l0));
			on(from, u, t, ang, r * (0.4f + l1 * 0.28f), q).add(new Vector3f(dir).mul(l1));
			line(vc, veil, p, q, 0.02f, 0.06f, 0f, a);
		}
	}

	private static void scrape(VertexConsumer vc, boolean veil, Vector3f a, Vector3f b, float w, float age, float life) {
		float fade = 1f - smooth(life * 0.4f, life, age), hot = 1f - smooth(3f, 16f, age);
		Vector3f p = new Vector3f(a).add(0, 0.02f, 0), q = new Vector3f(b).add(0, 0.02f, 0);
		flat(vc, p, q, w * 1.5f, veil ? 0x201000 : DEEP, (veil ? 0.75f : 0.35f * hot) * fade);
		flat(vc, p, q, w * 0.6f, veil ? GOLD : HOT, (veil ? 0.9f : 0.9f * hot) * fade * (0.35f + 0.65f * hot));
		for (int i = 0; i < 5; i++) {
			float t = age / 14f;
			if (t < 1f) {
				q.set(a).lerp(b, hash(i, 71)).add((hash(i, 72) - 0.5f) * 2.2f * t, 0.1f + 2.4f * t * (1f - t) * (0.5f + hash(i, 73)), (hash(i, 74) - 0.5f) * 2.2f * t);
				SentryGlowFx.mote(vc, veil, q, 0.035f, 1f - t);
			}
		}
	}

	/** A soft band lying on the ground. */
	private static void flat(VertexConsumer vc, Vector3f a, Vector3f b, float w, int rgb, float alpha) {
		float dx = b.x - a.x, dz = b.z - a.z, len = Mth.sqrt(dx * dx + dz * dz);
		if (len < 1.0e-4f || alpha < 0.004f) {
			return;
		}
		float sx = -dz / len * w, sz = dx / len * w;
		SentrySuitUp.put(vc, a.x - sx, a.y, a.z - sz, 0f, 0.5f, rgb, alpha);
		SentrySuitUp.put(vc, a.x + sx, a.y, a.z + sz, 1f, 0.5f, rgb, alpha);
		SentrySuitUp.put(vc, b.x + sx, b.y, b.z + sz, 1f, 0.5f, rgb, alpha);
		SentrySuitUp.put(vc, b.x - sx, b.y, b.z - sz, 0f, 0.5f, rgb, alpha);
	}

	private static void ram(VertexConsumer vc, boolean veil, Entity owner, float age, float life, float partial, Vec3 cam, boolean own) {
		Vec3 move = new Vec3(owner.getX() - owner.xo, owner.getY() - owner.yo, owner.getZ() - owner.zo);
		float speed = (float) move.length();
		if (speed < 0.5f) {
			return;
		}
		Vector3f dir = v(move.scale(1 / speed)), mid = v(owner.getPosition(partial).add(0, 0.9, 0).subtract(cam));
		float a = smooth(0f, 2f, age) * (1f - smooth(life - 5f, life, age)), behind = Math.min(8f, 1f + age * 1.6f);
		Vector3f u = SentryGlowFx.side(dir, new Vector3f()), t = new Vector3f(dir).cross(u), p = new Vector3f(), q = new Vector3f();
		if (own) { // light racing past him, never over the middle of the view
			for (int i = 0; i < 14; i++) {
				float along = 7f - (age * 2.6f + hash(i, 81) * 9f) % 9f;
				on(mid, u, t, i * 0.45f + 0.2f, 1.7f + hash(i, 82), p).add(new Vector3f(dir).mul(along));
				q.set(p).add(new Vector3f(dir).mul(-1.8f));
				line(vc, veil, p, q, 0.02f, 0.05f, 0f, 0.7f * a);
			}
			return;
		}
		Vector3f nose = new Vector3f(mid).add(new Vector3f(dir).mul(1.75f));
		for (int i = 0; i < 16; i++) { // the shell of light he pushes, opening back round him
			float ang = i * Mth.TWO_PI / 16f + age * 0.35f;
			p.set(nose);
			for (int j = 1; j <= 6; j++) {
				float k = j / 6f, r = 0.95f * Mth.sqrt(k) * (1f - 0.25f * k), back = k * k * (2.4f + 1.2f * hash(i, 83));
				on(nose, u, t, ang - k * 0.7f, r, q).add(new Vector3f(dir).mul(-back));
				line(vc, veil, p, q, 0.07f, 0.07f, a * (1f - (j - 1) / 6f) * 0.7f, a * (1f - k) * 0.7f);
				p.set(q);
			}
		}
		ball(vc, veil, nose, 0.4f, 0.85f * a);
		q.set(mid).add(new Vector3f(dir).mul(-behind));
		line(vc, veil, mid, q, 0.5f, 0.04f, 0.75f * a, 0f);
		for (int i = 0; i < 18; i++) {
			float k = (hash(i, 84) + age * 0.21f) % 1f;
			on(mid, u, t, i * 2.4f, 0.2f + 0.6f * k, p).add(new Vector3f(dir).mul(-behind * k));
			SentryGlowFx.mote(vc, veil, p, 0.04f, (1f - k) * a);
		}
	}

	private static void burst(VertexConsumer vc, boolean veil, Vector3f at, float r, float age, float life) {
		float k = Mth.clamp(age / life, 0f, 1f), out = 1f - (1f - k) * (1f - k), a = (1f - k) * near(at);
		ball(vc, veil, at, r * (0.2f + 0.22f * out), a);
		SentrySuitUp.ring(vc, at.x, at.y - 0.05f, at.z, r * (0.2f + 0.8f * out), 0.12f * (1f - k) + 0.02f, veil ? GOLD : HOT, 0.8f * a);
		Vector3f p = new Vector3f();
		for (int i = 0; i < 14; i++) {
			float ang = i * 2.4f, y = hash(i, 91) * 1.8f - 0.8f, far = r * (0.2f + (0.4f + 0.7f * hash(i, 92)) * out);
			p.set(at.x + Mth.cos(ang) * far, at.y + y * far * 0.8f, at.z + Mth.sin(ang) * far);
			SentryGlowFx.mote(vc, veil, p, 0.05f, a);
		}
	}

	/** One spear of light, {@code p} its point. */
	private static void lance(VertexConsumer vc, boolean veil, Vector3f p, Vector3f dir, float grown, float a) {
		Vector3f widest = new Vector3f(dir).mul(-0.45f * grown).add(p), butt = new Vector3f(dir).mul(-1.9f * grown).add(p);
		line(vc, veil, widest, p, 0.13f, 0.005f, a, a);
		line(vc, veil, widest, butt, 0.07f, 0.03f, a, 0.55f * a);
		SentrySuitUp.sprite(vc, widest.x, widest.y, widest.z, 0.3f, veil ? GOLD : HOT, 0.5f * a);
	}

	private static void lances(VertexConsumer vc, boolean veil, Player o, float age, float partial, Vec3 cam, boolean own) {
		float yaw = o.getViewYRot(partial);
		Vec3 foot = o.getPosition(partial).subtract(cam);
		Vector3f dir = v(o.getViewVector(partial)), p = new Vector3f(), q = new Vector3f();
		for (int i = 0; i < SentryConfig.LANCES; i++) {
			float go = SentryConfig.LANCE_FORM_TICKS + i * SentryConfig.LANCE_GAP;
			if (age >= go + 0.5f) {
				continue;
			}
			float grown = smooth(i * 0.8f, 6f + i * 0.6f, age);
			Vector3f spot = v(SentryStrikes.lanceSpot(foot, yaw, i));
			if (own) { // seen from inside: held out where he can see them
				spot.add(new Vector3f(dir).mul(2.4f));
			}
			p.set(dir).mul(0.9f * grown).add(spot);
			lance(vc, veil, p, dir, Math.max(0.1f, grown), grown);
			for (int j = 0; j < 5; j++) { // light running together into it
				float t = (age * 0.13f + hash(i * 7 + j, 101)) % 1f, r = (1f - t) * 0.7f, ang = hash(i * 7 + j, 102) * Mth.TWO_PI;
				q.set(spot.x + Mth.cos(ang) * r, spot.y + Mth.sin(ang * 1.7f) * r, spot.z + Mth.sin(ang) * r);
				SentryGlowFx.mote(vc, veil, q, 0.03f, t * (1f - smooth(8f, 14f, age)));
			}
		}
	}

	private static void sunbeam(VertexConsumer vc, boolean veil, Vector3f at, Vector3f top, float r, float age, float life) {
		float in = smooth(0f, 2f, age), out = 1f - smooth(3f, life, age), a = in * out, w = r * (0.16f + 0.4f * in) * (0.35f + 0.65f * out);
		Vector3f mid = new Vector3f(at).lerp(top, 0.75f);
		line(vc, veil, at, mid, w, w, 0.85f * a, 0.7f * a);
		line(vc, veil, mid, top, w, w, 0.7f * a, 0f);
		ball(vc, veil, new Vector3f(at).add(0, 0.25f, 0), r * 0.45f, a * near(at));
		float k = smooth(0f, life, age);
		SentrySuitUp.ring(vc, at.x, at.y + 0.03f, at.z, r * (0.3f + 0.8f * k), 0.14f * (1f - k) + 0.02f, veil ? GOLD : HOT, 0.9f * (1f - k));
		SentryGlowFx.patch(vc, new Vector3f(at).add(0, 0.06f, 0), r * 1.3f, veil ? GOLD : DEEP, 0.7f * out);
		Vector3f p = new Vector3f();
		for (int i = 0; i < 9; i++) {
			float ang = i * 2.4f, far = r * (0.2f + 0.8f * hash(i, 111) * k);
			p.set(at.x + Mth.cos(ang) * far, at.y + 0.1f + 1.9f * k * hash(i, 112), at.z + Mth.sin(ang) * far);
			SentryGlowFx.mote(vc, veil, p, 0.045f, out);
		}
	}

	private static void cyclone(VertexConsumer vc, boolean veil, Vector3f foot, float yaw, float size, float age, boolean own) {
		float a = smooth(0f, 5f, age), base = (yaw + SentryAnim.spin(age)) * Mth.DEG_TO_RAD;
		Vector3f p = new Vector3f(), q = new Vector3f();
		for (int arm = 0; arm < 5; arm++) {
			float off = arm * Mth.TWO_PI / 5f, h = 0.35f + 0.38f * arm, r = size * (0.42f + 0.14f * arm);
			for (int j = 0; j < 12; j++) { // bands of light trailing round behind the swing
				float k0 = j / 12f, k1 = (j + 1) / 12f;
				ring(foot, base + off - k0 * 1.9f, r * (1f - 0.12f * k0), h, p);
				ring(foot, base + off - k1 * 1.9f, r * (1f - 0.12f * k1), h, q);
				float w = 0.13f * (1f - k0) + 0.02f, b = a * (own ? 0.45f : 0.8f);
				line(vc, veil, p, q, w, w * 0.92f, b * (1f - k0), b * (1f - k1));
			}
		}
		SentrySuitUp.ring(vc, foot.x, foot.y + 0.05f, foot.z, size * (0.9f + 0.05f * Mth.sin(age)), 0.12f, veil ? GOLD : HOT, 0.6f * a);
		for (int i = 0; i < 30; i++) {
			float t = (age * 0.05f + hash(i, 121)) % 1f;
			ring(foot, base * 0.8f + i * 2.4f, size * (0.3f + 0.7f * hash(i, 122)), 0.1f + 2.6f * t, p);
			SentryGlowFx.mote(vc, veil, p, 0.04f, a * Mth.sin(t * Mth.PI) * (own ? 0.5f : 1f));
		}
	}

	private static void ring(Vector3f foot, float yaw, float r, float h, Vector3f out) {
		out.set(foot.x - Mth.sin(yaw) * r, foot.y + h, foot.z + Mth.cos(yaw) * r);
	}
}
