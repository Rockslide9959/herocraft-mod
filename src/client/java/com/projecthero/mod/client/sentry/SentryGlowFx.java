package com.projecthero.mod.client.sentry;

import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.client.fpbody.FirstPersonBody;
import com.projecthero.mod.sentry.Sentry;
import com.projecthero.mod.sentry.SentryConfig;
import com.projecthero.mod.sentry.SentryReform;
import com.projecthero.mod.sentry.VoidTakeover;
import com.projecthero.mod.sentry.data.SentryState;
import com.projecthero.mod.sentry.network.SentryFxPayload;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import org.joml.Vector3f;

/**
 * v0.18.11: the soft-light effects of the Sentry's new powers, in the look of the suit-up ({@link SentrySuitUp}: the same dots and strips,
 * worked out from a number and an age, never particles):
 * <ul>
 *   <li><b>Light Step</b>: a streak of light from where he was to where he is, its tail racing after its head, motes left hanging in the air.</li>
 *   <li><b>Reform</b>: he bursts into motes; they hang, turn and stream back, each onto its own spot of a body of light; then he stands in it
 *   (the real body is not drawn until {@link SentryConfig#REFORM_SHOWN_TICK}: {@link #hides}) and the light sinks into him.</li>
 *   <li><b>The tendril field's</b> warning: the ground darkens in round spots with a violet edge closing in (the tendrils themselves:
 *   {@code SentryFxClient}).</li>
 *   <li><b>The Void staggered</b> (this layer): cracks of gold light through the black, flaring and closing again.</li>
 * </ul>
 */
public final class SentryGlowFx extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
	private static final int GOLD = 0xFFAE30, HOT = 0xFFF4D0, DEEP = 0xFFA62A;

	public SentryGlowFx(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
		super(parent);
	}

	/** While he is light there is no body to draw. */
	public static boolean hides(Player p) {
		float age = SentryReform.age(p, 0f);
		return age >= 0f && age < SentryConfig.REFORM_SHOWN_TICK;
	}

	/** He sees through his own eyes that he has no arms (and gets them back glowing). */
	static boolean ownBody(Player p) {
		return SentryReform.reforming(p);
	}

	static float hash(int i, int salt) {
		long h = i * 0x9E3779B97F4A7C15L + salt * 0xC2B2AE3D27D4EB4FL;
		h ^= h >>> 31;
		h *= 0xBF58476D1CE4E5B9L;
		h ^= h >>> 29;
		return ((h >>> 11) & 0xFFFFF) / (float) 0xFFFFF;
	}

	private static float smooth(float a, float b, float x) {
		return SentrySuitUp.smooth(a, b, x);
	}

	// ---------------------------------------------------------------- in the world

	static boolean draws(int kind) {
		return kind == SentryFxPayload.LIGHT_STEP || kind == SentryFxPayload.REFORM || kind == SentryFxPayload.FIELD || kind == SentryFxPayload.STAGGER
				|| SentryStrikeFx.draws(kind);
	}

	/** All of them, colour first and then the light in it (two buffers can't interleave). */
	static void render(ClientLevel level, List<SentryFxClient.Fx> fx, float now, float partial, Vec3 cam, MultiBufferSource buffers) {
		boolean any = false;
		for (SentryFxClient.Fx f : fx) {
			any |= draws(f.p().kind());
		}
		if (!any) {
			return;
		}
		SentrySuitUp.aim();
		for (int pass = 0; pass < 2; pass++) {
			boolean veil = pass == 0;
			VertexConsumer vc = buffers.getBuffer(veil ? SentryFxRenderType.DARK : SentryFxRenderType.LIGHT);
			for (SentryFxClient.Fx f : fx) {
				SentryFxPayload p = f.p();
				float age = Math.max(0f, now - f.start());
				Vector3f at = new Vector3f((float) (p.x() - cam.x), (float) (p.y() - cam.y), (float) (p.z() - cam.z));
				switch (p.kind()) {
					case SentryFxPayload.LIGHT_STEP -> lightStep(vc, veil, p, at, new Vector3f((float) (p.tx() - cam.x), (float) (p.ty() - cam.y), (float) (p.tz() - cam.z)), age);
					case SentryFxPayload.REFORM -> {
						var owner = level.getEntity(p.owner());
						if (owner != null) { // (he is held where he burst, but a push may still have moved him a little)
							Vec3 here = owner.getPosition(partial).subtract(cam);
							at.lerp(new Vector3f((float) here.x, (float) here.y, (float) here.z), smooth(10f, 22f, age));
						}
						reform(vc, veil, at, (float) p.tx(), age, owner != null && owner == Minecraft.getInstance().player && Minecraft.getInstance().options.getCameraType().isFirstPerson());
					}
					case SentryFxPayload.FIELD -> warning(vc, veil, at, p.size(), age, p.ticks());
					case SentryFxPayload.STAGGER -> shatter(vc, veil, at, p.size(), age);
					default -> SentryStrikeFx.draw(vc, veil, level, p, age, partial, cam); // moveset 3
				}
			}
		}
	}

	private static void lightStep(VertexConsumer vc, boolean veil, SentryFxPayload p, Vector3f from, Vector3f to, float age) {
		float life = Math.max(1, p.ticks());
		float h = p.size();
		boolean own = Minecraft.getInstance().player != null && p.owner() == Minecraft.getInstance().player.getId()
				&& Minecraft.getInstance().options.getCameraType().isFirstPerson();
		Vector3f a = new Vector3f(from).add(0, h * 0.55f, 0), b = new Vector3f(to).add(0, h * 0.55f, 0);
		Vector3f d = new Vector3f(b).sub(a);
		float len = d.length();
		if (len < 0.1f) {
			return;
		}
		Vector3f dir = new Vector3f(d).div(len);
		if (own) {
			b.sub(new Vector3f(dir).mul(Math.min(len * 0.5f, 1.6f))); // through his own eyes it ends behind him
		}
		float fade = 1f - smooth(3f, life, age);
		float tail = smooth(0f, life * 0.75f, age) * 0.92f;
		Vector3f s = new Vector3f(a).lerp(b, tail);
		int n = 8;
		Vector3f p0 = new Vector3f(), p1 = new Vector3f();
		for (int j = 0; j < n; j++) {
			float k0 = j / (float) n, k1 = (j + 1) / (float) n;
			p0.set(s).lerp(b, k0);
			p1.set(s).lerp(b, k1);
			if (veil) {
				SentrySuitUp.strip(vc, p0, p1, 0.1f + 0.62f * k0, 0.1f + 0.62f * k1, GOLD, 0.75f * fade * k0, 0.75f * fade * k1);
			} else {
				SentrySuitUp.strip(vc, p0, p1, 0.08f + 0.5f * k0, 0.08f + 0.5f * k1, DEEP, 0.4f * fade * k0, 0.4f * fade * k1);
				SentrySuitUp.strip(vc, p0, p1, 0.03f + 0.17f * k0, 0.03f + 0.17f * k1, HOT, 0.95f * fade * k0, 0.95f * fade * k1);
			}
		}
		// thin lines of light beside it, each at its own pace
		Vector3f u = side(dir, new Vector3f()), v = new Vector3f(dir).cross(u);
		for (int i = 0; i < 7; i++) {
			float ang = i * 0.9f + hash(i, 3) * 2f, r = 0.25f + 0.45f * hash(i, 4);
			float ox = Mth.cos(ang) * r, oy = Mth.sin(ang) * r;
			float k0 = Mth.clamp(tail * (0.7f + 0.5f * hash(i, 5)), 0f, 0.98f);
			p0.set(a).lerp(b, k0).add(u.x * ox + v.x * oy, u.y * ox + v.y * oy, u.z * ox + v.z * oy);
			p1.set(b).add((u.x * ox + v.x * oy) * 0.3f, (u.y * ox + v.y * oy) * 0.3f, (u.z * ox + v.z * oy) * 0.3f);
			SentrySuitUp.strip(vc, p0, p1, 0.01f, 0.05f, veil ? GOLD : HOT, 0f, (veil ? 0.6f : 0.5f) * fade);
		}
		// motes left hanging along the way
		int motes = Math.min(46, (int) (len * 2.2f));
		for (int i = 0; i < motes; i++) {
			float k = (i + hash(i, 6)) / motes;
			float ang = hash(i, 7) * Mth.TWO_PI, r = 0.12f + 0.4f * hash(i, 8) + age * 0.02f;
			float ox = Mth.cos(ang) * r, oy = Mth.sin(ang) * r;
			p0.set(a).lerp(b, k).add(u.x * ox + v.x * oy, u.y * ox + v.y * oy + age * 0.012f, u.z * ox + v.z * oy);
			mote(vc, veil, p0, 0.03f + 0.035f * hash(i, 9), (1f - smooth(life * 0.35f, life, age + 4f * hash(i, 10))) * (own && k > 0.85f ? 0f : 1f));
		}
		// where he left: the shape of him, thinning; where he is: a bloom
		float gone = 1f - smooth(0f, 9f, age);
		for (int j = 0; j < 4; j++) {
			SentrySuitUp.sprite(vc, from.x, from.y + h * (0.15f + 0.24f * j), from.z, 0.42f, veil ? GOLD : j % 2 == 0 ? HOT : DEEP, (veil ? 0.8f : 0.6f) * gone);
		}
		float here = 1f - smooth(1f, 11f, age);
		if (!own) {
			float r = 1.1f + 0.7f * smooth(0f, 8f, age);
			Vector3f c = new Vector3f(to).add(0, h * 0.55f, 0);
			c.add(new Vector3f(c).normalize(0.4f));
			SentrySuitUp.sprite(vc, c.x, c.y, c.z, r, DEEP, (veil ? 0.7f : 0.45f) * here);
			SentrySuitUp.sprite(vc, c.x, c.y, c.z, r * 0.5f, HOT, (veil ? 0f : 0.7f) * here);
		}
	}

	static Vector3f side(Vector3f dir, Vector3f out) {
		return (Math.abs(dir.y) < 0.95f ? out.set(dir).cross(0, 1, 0) : out.set(dir).cross(1, 0, 0)).normalize();
	}

	static void mote(VertexConsumer vc, boolean veil, Vector3f p, float size, float a) {
		if (a <= 0.01f) {
			return;
		}
		if (veil) {
			SentrySuitUp.sprite(vc, p.x, p.y, p.z, size * 4.6f, GOLD, 0.5f * a);
			SentrySuitUp.sprite(vc, p.x, p.y, p.z, size * 2.4f, GOLD, 0.75f * a);
		} else {
			SentrySuitUp.sprite(vc, p.x, p.y, p.z, size * 3.4f, GOLD, 0.3f * a);
			SentrySuitUp.sprite(vc, p.x, p.y, p.z, size * 1.5f, HOT, a);
		}
	}

	/** Of his body at rest: a point on its surface for mote {@code i} (model pixels, the suit-up's frame). */
	private static Vector3f skin(int i, Vector3f out) {
		float pick = hash(i, 11);
		float[] b = SentrySuitUp.BOXES[pick < 0.24f ? 0 : pick < 0.4f ? 1 : pick < 0.56f ? 2 : pick < 0.7f ? 3 : pick < 0.84f ? 4 : 5];
		float x = b[0] + hash(i, 12) * b[3], y = b[1] + hash(i, 13) * b[4], z = b[2] + hash(i, 14) * b[5];
		switch (i & 3) {
			case 0 -> z = b[2];
			case 1 -> z = b[2] + b[5];
			case 2 -> x = b[0];
			default -> x = b[0] + b[3];
		}
		return out.set(x, y, z);
	}

	private static final int REFORM_MOTES = 260;

	private static void reform(VertexConsumer vc, boolean veil, Vector3f foot, float yaw, float age, boolean own) {
		float turn = (180f - yaw) * Mth.DEG_TO_RAD, cos = Mth.cos(turn), sin = Mth.sin(turn);
		float shown = SentryConfig.REFORM_SHOWN_TICK;
		float distance = foot.length();
		int step = distance < 20f ? 1 : distance < 44f ? 3 : 8;
		Vector3f home = new Vector3f(), at = new Vector3f(), before = new Vector3f(), spot = new Vector3f();
		for (int i = 0; i < REFORM_MOTES; i += step) {
			skin(i, spot);
			float mx = -spot.x / 16f * 0.9375f, my = (1.5f - spot.y / 16f) * 0.9375f, mz = spot.z / 16f * 0.9375f;
			home.set(foot.x + mx * cos + mz * sin, foot.y + my, foot.z - mx * sin + mz * cos);
			float land = 15f + 11f * hash(i, 15) + 3f * (1f - my / 1.9f); // from the head down
			drift(i, home, foot, age, land, at);
			drift(i, home, foot, Math.max(0f, age - (age > land - 9f ? 1.8f : 1.1f)), land, before);
			float a = age < land ? 0.75f + 0.25f * Mth.sin(age * 0.8f + i) : 1f - smooth(shown - 1f, shown + 9f, age);
			if (own && at.length() < 0.7f) {
				a *= 0.15f; // not in his eyes
			}
			float size = (0.028f + 0.03f * hash(i, 16)) * (step == 1 ? 1f : 1.7f);
			SentrySuitUp.strip(vc, at, before, size * (veil ? 1.6f : 0.9f), 0.004f, GOLD, (veil ? 0.8f : 0.45f) * a, 0f);
			mote(vc, veil, at, size, a);
		}
		// the burst itself
		float burst = 1f - smooth(1f, 10f, age), grow = smooth(0f, 8f, age);
		Vector3f c = new Vector3f(foot).add(0, 1.05f, 0);
		if (!own) {
			SentrySuitUp.sprite(vc, c.x, c.y, c.z, 1.2f + 2.6f * grow, DEEP, (veil ? 0.85f : 0.5f) * burst);
			SentrySuitUp.sprite(vc, c.x, c.y, c.z, 0.7f + 0.9f * grow, HOT, (veil ? 0.2f : 0.9f) * burst);
		}
		SentrySuitUp.ring(vc, foot.x, foot.y, foot.z, 0.4f + 3.4f * grow, 0.3f, veil ? DEEP : HOT, 0.7f * burst);
		// the body of light he gathers into: soft along every limb, brightest as he steps out of it
		float body = smooth(14f, shown, age) * (1f - smooth(shown, shown + 12f, age));
		if (body > 0.01f && !own) {
			for (int part = 0; part < SentrySuitUp.BOXES.length; part++) {
				float[] b = SentrySuitUp.BOXES[part];
				int n = part == 5 ? 1 : 4;
				for (int j = 0; j < n; j++) {
					float mx = -(b[0] + b[3] / 2f) / 16f * 0.9375f, my = (1.5f - (b[1] + b[4] * (j + 0.5f) / n) / 16f) * 0.9375f;
					SentrySuitUp.sprite(vc, foot.x + mx * cos, foot.y + my, foot.z - mx * sin, part == 5 ? 0.4f : part == 0 ? 0.36f : 0.24f, veil ? GOLD : HOT,
							(veil ? 0.75f : 0.42f) * body);
				}
			}
			SentrySuitUp.sprite(vc, c.x, c.y, c.z, 1.5f, DEEP, 0.3f * body);
		}
		float done = smooth(shown - 3f, shown, age) * (1f - smooth(shown, shown + 10f, age));
		SentrySuitUp.ring(vc, foot.x, foot.y, foot.z, 0.3f + 2.2f * smooth(shown - 2f, shown + 9f, age), 0.22f, veil ? DEEP : HOT, 0.6f * done);
	}

	/** Where mote {@code i} is: thrown out from its spot, turning in the air, streaming back onto it by {@code land}. */
	private static void drift(int i, Vector3f home, Vector3f foot, float age, float land, Vector3f out) {
		float far = (0.9f + 1.9f * hash(i, 17)) * (1f - (1f - smooth(0f, 9f, age)) * (1f - Math.min(1f, age / 9f)));
		float ang = hash(i, 18) * Mth.TWO_PI + age * (0.05f + 0.06f * hash(i, 19));
		float up = (hash(i, 20) - 0.3f) * far * 0.75f;
		float k = Mth.clamp((age - (land - 12f)) / 12f, 0f, 1f);
		float pull = k * k * (3f - 2f * k);
		float r = far * (1f - pull);
		out.set(home.x + Mth.cos(ang) * r, Math.max(foot.y + 0.05f, home.y + up * (1f - pull)), home.z + Mth.sin(ang) * r);
	}

	/** A flat soft disc lying on the ground. */
	static void patch(VertexConsumer vc, Vector3f c, float r, int rgb, float alpha) {
		if (alpha < 0.004f) {
			return;
		}
		SentrySuitUp.put(vc, c.x - r, c.y, c.z - r, 0f, 0f, rgb, alpha);
		SentrySuitUp.put(vc, c.x + r, c.y, c.z - r, 1f, 0f, rgb, alpha);
		SentrySuitUp.put(vc, c.x + r, c.y, c.z + r, 1f, 1f, rgb, alpha);
		SentrySuitUp.put(vc, c.x - r, c.y, c.z + r, 0f, 1f, rgb, alpha);
	}

	private static void warning(VertexConsumer vc, boolean veil, Vector3f at, float r, float age, float life) {
		float warn = SentryConfig.FIELD_WARN_TICKS;
		float in = smooth(0f, 6f, age), out = 1f - smooth(life - 6f, life, age);
		float close = smooth(0f, warn, age);
		if (veil) {
			patch(vc, at, r * 1.9f * (0.4f + 0.6f * in), 0x040006, in * out);
			patch(vc, at, r * 1.5f * in, 0x040006, in * out);
			SentrySuitUp.ring(vc, at.x, at.y, at.z, r, 0.16f, 0x8A20D0, 0.9f * in * (1f - smooth(warn, warn + 6f, age)));
		} else if (age < warn + 6f) {
			// the edge burns, and a second ring closes in on the middle: when it gets there they come up
			float gone = 1f - smooth(warn, warn + 6f, age);
			SentrySuitUp.ring(vc, at.x, at.y, at.z, r, 0.12f, 0xC040FF, 0.8f * in * gone);
			SentrySuitUp.ring(vc, at.x, at.y + 0.01f, at.z, 0.1f + r * (1f - close), 0.1f, 0xFF3040, 0.9f * in * gone);
			patch(vc, new Vector3f(at.x, at.y + 0.03f, at.z), r * 0.9f, 0xA02040, 0.55f * close * close * gone);
		}
	}

	/** The moment it staggers: shards of the dark thrown off it, gold light bursting out between them. */
	private static void shatter(VertexConsumer vc, boolean veil, Vector3f at, float h, float age) {
		if (age > 16f) {
			return;
		}
		float fade = 1f - smooth(2f, 16f, age), out = 1f - (1f - age / 16f) * (1f - age / 16f);
		Vector3f c = new Vector3f(at).add(0, h * 0.55f, 0), p = new Vector3f(), q = new Vector3f();
		if (!veil) {
			SentrySuitUp.sprite(vc, c.x, c.y, c.z, 1f + 1.8f * out, DEEP, 0.6f * (1f - smooth(0f, 9f, age)));
		}
		for (int i = 0; i < 34; i++) {
			float ang = hash(i, 31) * Mth.TWO_PI, up = hash(i, 32) * 1.6f - 0.6f, r = 0.35f + (1.2f + 1.6f * hash(i, 33)) * out;
			p.set(c.x + Mth.cos(ang) * r, c.y + up * r - 0.5f * out * out, c.z + Mth.sin(ang) * r);
			q.set(p).lerp(c, 0.22f);
			if (i % 2 == 0) {
				if (veil) {
					SentrySuitUp.strip(vc, p, q, 0.1f, 0.03f, 0x030004, fade, 0.6f * fade);
				}
			} else {
				SentrySuitUp.strip(vc, p, q, veil ? 0.05f : 0.03f, 0.005f, veil ? GOLD : HOT, 0.9f * fade, 0f);
			}
		}
	}

	// ---------------------------------------------------------------- on the body

	/** Cracks over the body: {part, side (0 front, 1 back), then x/y pairs across that face, 0..1}. */
	private static final float[][] CRACKS = {
			{ 0, 0, 0.5f, 0.3f, 0.35f, 0.42f, 0.42f, 0.55f, 0.2f, 0.7f, 0.24f, 0.9f }, { 0, 0, 0.5f, 0.3f, 0.7f, 0.22f, 0.8f, 0.05f },
			{ 0, 0, 0.42f, 0.55f, 0.66f, 0.62f, 0.86f, 0.8f }, { 0, 1, 0.45f, 0.1f, 0.55f, 0.3f, 0.36f, 0.5f, 0.5f, 0.75f, 0.42f, 1f },
			{ 0, 1, 0.55f, 0.3f, 0.85f, 0.42f }, { 1, 0, 0.3f, 0.05f, 0.6f, 0.25f, 0.4f, 0.5f, 0.7f, 0.8f }, { 1, 1, 0.6f, 0.1f, 0.35f, 0.4f, 0.6f, 0.65f },
			{ 2, 0, 0.7f, 0.1f, 0.35f, 0.3f, 0.6f, 0.6f, 0.4f, 0.9f }, { 2, 1, 0.4f, 0.05f, 0.65f, 0.35f, 0.4f, 0.7f },
			{ 3, 0, 0.6f, 0f, 0.35f, 0.3f, 0.65f, 0.55f, 0.45f, 0.95f }, { 3, 1, 0.4f, 0.1f, 0.6f, 0.5f }, { 4, 0, 0.35f, 0.05f, 0.6f, 0.4f, 0.4f, 0.75f },
			{ 4, 1, 0.6f, 0f, 0.4f, 0.35f, 0.6f, 0.8f }, { 5, 0, 0.75f, 0f, 0.6f, 0.25f, 0.72f, 0.42f }, { 5, 0, 0.6f, 0.25f, 0.4f, 0.14f },
			{ 5, 1, 0.3f, 0.1f, 0.5f, 0.4f, 0.4f, 0.7f } };

	@Override
	public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing, float limbSwingAmount,
			float partial, float ageInTicks, float netHeadYaw, float headPitch) {
		SentryState s = Sentry.peek(player);
		if (s == null || !s.hasPower || player.isInvisible() || pose.last().pose().getScale(new Vector3f()).x > 2f) {
			return;
		}
		float reform = SentryReform.age(player, partial);
		if (reform >= SentryConfig.REFORM_SHOWN_TICK) {
			SentrySuitUp.afterglow(pose, getParentModel(), buffers, player, reform - SentryConfig.REFORM_SHOWN_TICK);
		}
		if (!VoidTakeover.staggered(player) || FirstPersonBody.renderingSelf(player)) {
			return;
		}
		float left = s.staggerUntil - player.level().getGameTime() - partial, age = SentryConfig.STAGGER_TICKS - left;
		float k = smooth(0f, 2f, age) * smooth(0f, 14f, left);
		k *= 0.7f + 0.3f * Mth.sin(age * 0.9f) * Mth.sin(age * 0.37f + 1f);
		SentrySuitUp.aim();
		SentrySuitUp.place(pose, getParentModel());
		Vector3f a = new Vector3f(), b = new Vector3f();
		for (int pass = 0; pass < 2; pass++) {
			boolean veil = pass == 0;
			VertexConsumer vc = buffers.getBuffer(veil ? SentryFxRenderType.DARK : SentryFxRenderType.LIGHT);
			for (int i = 0; i < CRACKS.length; i++) {
				float[] c = CRACKS[i];
				float reach = smooth(0f, 7f, age - i % 4) * (c.length - 4) / 2f, flick = 0.75f + 0.25f * Mth.sin(age * 1.3f + i * 2f);
				for (int j = 2; j + 3 < c.length; j += 2) {
					float seg = Mth.clamp(reach - (j - 2) / 2f, 0f, 1f);
					if (seg <= 0f) {
						break;
					}
					on(c, c[j], c[j + 1], a);
					on(c, Mth.lerp(seg, c[j], c[j + 2]), Mth.lerp(seg, c[j + 1], c[j + 3]), b);
					float w = 0.07f * (1f - 0.12f * (j - 2));
					if (veil) {
						SentrySuitUp.strip(vc, a, b, w * 1.3f, w, GOLD, k, k);
					} else {
						SentrySuitUp.strip(vc, a, b, w * 2.6f, w * 2.2f, DEEP, 0.35f * k * flick, 0.35f * k * flick);
						SentrySuitUp.strip(vc, a, b, w * 0.7f, w * 0.5f, HOT, k * flick, k * flick);
					}
				}
			}
			if (!veil) {
				SentrySuitUp.hug(vc, 0xFFA62A, 0.4f * k);
			}
		}
	}

	/** A point on the front / back face of a crack's part, just off the surface (camera space). */
	private static void on(float[] c, float x, float y, Vector3f out) {
		float[] b = SentrySuitUp.BOXES[(int) c[0]];
		float off = c[0] == 5 ? 0.7f : 0.45f;
		SentrySuitUp.at((int) c[0], b[0] + x * b[3], b[1] + y * b[4], c[1] == 0 ? b[2] - off : b[2] + b[5] + off, out);
	}
}
