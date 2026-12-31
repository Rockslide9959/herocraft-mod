package com.projecthero.mod.client.shangchi;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.projecthero.mod.client.render.JointedLimbs;
import com.projecthero.mod.shangchi.ShangAnim;
import com.projecthero.mod.shangchi.ShangChi;
import com.projecthero.mod.shangchi.data.ShangState;
import com.projecthero.mod.shangchi.rings.RingPaths;
import com.projecthero.mod.shangchi.rings.RingShape;
import com.projecthero.mod.shangchi.rings.Rings;
import com.projecthero.mod.shangchi.rings.RingsState;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Shang-Chi: puts {@link ShangClips} on the player model: the torso turns and leans from the hips, the hands and feet go where the
 * key says, on straight limbs: arms and legs turn at the shoulder and hip only and never bend (the user's wish), so a key's hand or foot is the
 * way the limb points. He stands lower by standing wider. Between clips and back to vanilla's own walk it always blends.
 */
public final class ShangPose {
	/** One player's pose over time. Kept per client. */
	private static final class Body {
		int anim;
		long animAt = Long.MIN_VALUE;
		double start, blendFrom = -100, lastTime = -100;
		final float[] pose = new float[ShangClips.SIZE], was = new float[ShangClips.SIZE];
		float weight, legs, arms;
		boolean ready, /** which hand strikes when he just hits (left-click) in the stance */ left;
		float hit;
	}

	private static final Map<UUID, Body> BODIES = new HashMap<>();
	private static final Set<HumanoidModel<?>> TOUCHED = Collections.newSetFromMap(new WeakHashMap<>());

	private ShangPose() {
	}

	static void clear() {
		BODIES.clear();
	}

	// ---------------------------------------------------------------- the pose of this moment

	/** Ticks into the clip that plays, or -1. */
	static float clipAge(Player p) {
		ShangState s = ShangChi.peek(p);
		Body b = BODIES.get(p.getUUID());
		if (s == null || b == null || s.anim == ShangAnim.NONE || s.anim != b.anim) {
			return -1;
		}
		float t = (float) (ShangClock.now() - b.start);
		return t <= ShangAnim.length(s.anim) ? t : -1;
	}

	static boolean clip(Player p) {
		return clipAge(p) >= 0;
	}

	/** The clip that plays, or 0. */
	static int playing(Player p) {
		return clip(p) ? ShangChi.peek(p).anim : ShangAnim.NONE;
	}

	/** How far his own first-person arms are up while he holds something, 0..1. */
	static float armed(Player p) {
		Body b = BODIES.get(p.getUUID());
		return b == null ? 0 : b.arms;
	}

	/** Two seconds after his last move he is at ease again. The rings coming and going, and a fetch, aren't fighting. */
	private static boolean stance(Player p, ShangState s, long game) {
		if (s == null || ShangAnim.calm(s.anim)) {
			return false;
		}
		long last = s.foughtAt;
		if (s.anim != ShangAnim.NONE && ShangAnim.length(s.anim) < 1000) {
			last = Math.max(last, s.animAt + ShangAnim.length(s.anim));
		}
		return game - last < STANCE && !p.isSleeping() && !p.isPassenger() && !p.isFallFlying() && !p.isVisuallySwimming();
	}

	/** Ticks he stays ready after his last move. */
	static final int STANCE = 40;

	static boolean guarding(Player p) {
		ShangState s = ShangChi.peek(p);
		return s != null && s.anim == ShangAnim.GUARD && clip(p);
	}

	/** 0 at ease .. 1 fighting. */
	static float fighting(Player p) {
		Body b = BODIES.get(p.getUUID());
		return b == null ? 0 : b.weight;
	}

	/** Works out this frame's pose (once per time; first and third person share it). */
	static float[] pose(Player p) {
		Body b = BODIES.computeIfAbsent(p.getUUID(), k -> new Body());
		double now = ShangClock.now();
		if (b.ready && now == b.lastTime) {
			return b.pose;
		}
		ShangState s = ShangChi.peek(p);
		long game = p.level().getGameTime();
		if (s != null && (s.anim != b.anim || s.animAt != b.animAt)) {
			ShangClips.copy(b.pose, b.was);
			b.was[ShangClips.SPIN] %= 360;
			b.blendFrom = now;
			b.start = now - (b.ready ? 0 : Mth.clamp(game - s.animAt, 0, 100000));
			b.anim = s.anim;
			b.animAt = s.animAt;
		}
		float dt = (float) Mth.clamp(now - b.lastTime, 0, 3);
		b.lastTime = now;
		RingsState rings = Rings.peek(p);
		float t = clipAge(p);
		boolean clip = t >= 0, shaped = rings.shape(RingShape.SWING) != null || rings.shape(RingShape.PULL) != null || rings.shape(RingShape.STILTS) != null
				|| rings.shape(RingShape.PLATFORM) != null || rings.shape(RingShape.GAUNTLETS) != null;
		boolean stance = stance(p, s, game), bare = p.getMainHandItem().isEmpty();
		boolean calm = !stance && !shaped && ShangAnim.calm(b.anim), ebbing = calm && t > ShangAnim.length(b.anim) - 7;
		boolean on = clip && !ebbing || shaped || stance;
		b.weight = approach(b.weight, on ? 1 : 0, dt * (clip && on ? 0.6f : on ? 0.16f : 0.09f));
		b.arms = approach(b.arms, clip || shaped || bare ? 1 : 0, dt * 0.3f);
		float[] o = b.pose;
		ShangClips.strain = b.anim == ShangAnim.SKY_HOLD ? SkyRings.push(p) : 0;
		if (!clip && calm && b.ready) {
			// straight back to normal: no stance on the way
		} else if (!clip || !ShangClips.sample(b.anim, t, now, false, o)) {
			ShangClips.idle(false, now, o);
			o[ShangClips.SPIN] = 0;
			jab(p, b, o, bare);
			if (rings.shape(RingShape.PLATFORM) != null) { // standing on the rings, one hand behind his back
				float sway = Mth.sin((float) now * 0.09f);
				set(o, ShangClips.RH, -1.6f, 3.6f + sway * 0.3f, -7);
				set(o, ShangClips.LH, 4.2f, 9.4f, 5.6f);
				set(o, ShangClips.RF, -2.2f, 24, 1.6f);
				set(o, ShangClips.LF, 2.2f, 24, -1.6f);
				set(o, ShangClips.YAW, 8, 2, 0);
				set(o, ShangClips.HIP, 0, 0.6f, 0);
				o[ShangClips.FEET] = 1;
			} else if (rings.shape(RingShape.STILTS) != null) { // balancing
				float sway = Mth.sin((float) now * 0.13f);
				set(o, ShangClips.RH, -8.4f, 5 + sway, -2);
				set(o, ShangClips.LH, 8.4f, 5 - sway, -2);
				set(o, ShangClips.YAW, 0, 3, sway * 2);
				Vec3 v = p.position().subtract(p.xo, p.yo, p.zo);
				float go = (float) Mth.clamp(v.horizontalDistance() * 5, 0, 1), a = (float) now * 0.42f;
				set(o, ShangClips.RF, -3, 24 - 2.2f * go * Math.max(0, Mth.cos(a)), -4 * go * Mth.sin(a));
				set(o, ShangClips.LF, 3, 24 - 2.2f * go * Math.max(0, -Mth.cos(a)), 4 * go * Mth.sin(a));
				set(o, ShangClips.HIP, 0, 1.4f, 0);
				o[ShangClips.FEET] = 1;
			}
		}
		// from whatever he was doing before
		double bl = (now - b.blendFrom) / 2.2;
		if (bl < 1 && b.ready) {
			float k = (float) (bl * bl * (3 - 2 * bl));
			for (int i = 0; i < ShangClips.SPIN; i++) {
				o[i] = Mth.lerp(k, b.was[i], o[i]);
			}
			o[ShangClips.SPIN] = Mth.rotLerp(k, b.was[ShangClips.SPIN], o[ShangClips.SPIN]);
		}
		b.ready = true;
		return o;
	}

	/** A plain hit with the bare hand while he stands ready: left, right, left. */
	private static void jab(Player p, Body b, float[] o, boolean bare) {
		float hit = p.getAttackAnim(net.minecraft.client.Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true));
		if (hit > 0 && (b.hit <= 0 || hit < b.hit - 0.3f)) {
			b.left = !b.left;
		}
		b.hit = hit;
		if (hit <= 0 || !bare) {
			return;
		}
		float k = Mth.sin(Mth.sqrt(hit) * Mth.PI);
		int at = b.left ? ShangClips.LH : ShangClips.RH;
		o[at] = Mth.lerp(k, o[at], b.left ? 0.4f : -0.4f);
		o[at + 1] = Mth.lerp(k, o[at + 1], 2.6f);
		o[at + 2] = Mth.lerp(k, o[at + 2], -11.2f);
		o[ShangClips.YAW] = Mth.lerp(k, o[ShangClips.YAW], b.left ? 40 : -34);
	}

	private static float approach(float v, float to, float step) {
		return v < to ? Math.min(to, v + step) : Math.max(to, v - step);
	}

	private static void set(float[] o, int i, float x, float y, float z) {
		o[i] = x;
		o[i + 1] = y;
		o[i + 2] = z;
	}

	// ---------------------------------------------------------------- on the model

	/** Before vanilla's own pose: parts it never resets go back where they belong. */
	public static void before(HumanoidModel<?> m) {
		if (TOUCHED.remove(m)) {
			m.body.x = m.body.z = m.body.zRot = m.body.xRot = 0;
			m.body.y = 0;
			m.head.x = m.head.z = m.head.zRot = 0;
			m.rightLeg.x = -1.9f;
			m.leftLeg.x = 1.9f;
			m.rightLeg.z = m.leftLeg.z = 0;
			m.rightArm.y = m.leftArm.y = 2;
		}
	}

	public static void apply(Player p, HumanoidModel<?> m, float limbSwingAmount) {
		if (!ShangChi.hasPower(p) || !JointedLimbs.inRender()) {
			return;
		}
		float[] v = pose(p);
		Body b = BODIES.get(p.getUUID());
		RingFlight.Track tr = RingFlight.peek(p);
		RingShape swing = tr == null ? null : tr.shape(RingShape.SWING);
		boolean pull = false;
		if (swing == null && tr != null) {
			swing = tr.shape(RingShape.PULL);
			pull = swing != null;
		}
		for (int i = 0; i < 4; i++) {
			JointedLimbs.setJoint(i, null); // whatever shared pose bends a limb: not his
		}
		float w = b.weight;
		if (w <= 0.001f) {
			catching(p, m);
			return;
		}
		TOUCHED.add(m);
		w = w * w * (3 - 2 * w);
		float walk = Mth.clamp(limbSwingAmount * 2.2f, 0, 1);
		boolean air = !p.onGround() && !ShangClips.stance(true).equals(v);
		float legs = v[ShangClips.FEET] > 0.5f ? w : w * (1 - Math.max(walk, air ? 0.75f : 0));
		float still = v[ShangClips.FEET] > 0.5f ? 1 : 1 - 0.7f * walk;

		// ---- the whole body
		Quaternionf root = new Quaternionf().rotateY((float) Math.toRadians(v[ShangClips.SPIN]));
		Vector3f mid = new Vector3f(0, 12, 0);
		float[] h = v;
		if (swing != null) {
			h = v.clone();
			Vec3 d = swing.a().subtract(p.position().add(0, 1.2, 0)).normalize();
			Vector3f dir = toModel(d, p.yBodyRot);
			// he hangs along the chain: his up goes most of the way to it
			Quaternionf lean = new Quaternionf().rotationTo(new Vector3f(0, -1, 0), new Vector3f(dir));
			root = new Quaternionf().slerp(lean, pull ? 0.8f : 0.72f).mul(root);
			mid.set(0, 6, 0);
			Vector3f reach = new Quaternionf(root).invert().transform(new Vector3f(dir));
			set(h, ShangClips.RH, -5 + reach.x * 9.6f + 2.4f, 2 + reach.y * 9.6f, reach.z * 9.6f - 0.6f);
			double sp = p.getDeltaMovement().length();
			float kick = Mth.sin((float) ShangClock.now() * 0.16f), trail = (float) Mth.clamp(sp * 3, 0, 1);
			set(h, ShangClips.LH, pull ? 4 : 6.4f, pull ? 9 : 5 + kick, pull ? 3 : -2);
			set(h, ShangClips.YAW, -16, pull ? 4 : -6, 0);
			set(h, ShangClips.HIP, 0, 0, 0);
			set(h, ShangClips.RF, -2, 22 - 2 * trail, 1 + 4 * trail + kick);
			set(h, ShangClips.LF, 2, 19.6f - trail, -3 + 5 * trail - kick);
			legs = w;
			still = 1;
		}
		boolean ground = swing == null && !(clipAge(p) >= 0 && (b.anim == ShangAnim.STEPS || b.anim == ShangAnim.DASH));
		put(m, h, w, legs, still, w * b.arms, root, mid, p.isCrouching() ? -2 : 0, swing != null ? 0.35f : 1, ground);
		if (swing == null && !clip(p)) {
			catching(p, m);
		}
	}

	/** His rings come home: that arm goes out to where he looks, straight, and they come over the hand and down it. */
	private static void catching(Player p, HumanoidModel<?> m) {
		for (int a = 0; a < 2; a++) {
			float k = RingFlight.reach(p, a == 0);
			if (k > 0.001f) {
				float up = Mth.clamp(m.head.xRot, -0.9f, 0.6f) - 1.45f, out = m.head.yRot * 0.8f + (a == 0 ? 0.13f : -0.13f);
				blend(a == 0 ? m.rightArm : m.leftArm, new Quaternionf().rotationZYX(0, out, up), k);
			}
		}
	}

	/**
	 * The same kung fu on somebody who is not Shang-Chi (the temple's guardian): {@code anim} {@code t} ticks in ({@code < 0} = his stance),
	 * {@code k} 0 vanilla's own pose .. 1 this one. Between {@link JointedLimbs#begin} and {@code end}.
	 */
	public static void foe(HumanoidModel<?> m, int anim, float t, boolean wind, float limbSwingAmount, float k, double now) {
		TOUCHED.add(m);
		float[] v = new float[ShangClips.SIZE];
		boolean clip = t >= 0 && t <= ShangAnim.length(anim) && ShangClips.sample(anim, t, now, wind, v);
		if (clip) { // out of the stance and back into it
			float[] rest = new float[ShangClips.SIZE];
			ShangClips.idle(wind, now, rest);
			float in = Mth.clamp(Math.min(t / 2f, (ShangAnim.length(anim) - t) / 3f), 0, 1);
			for (int i = 0; i < ShangClips.SPIN; i++) {
				v[i] = Mth.lerp(in, rest[i], v[i]);
			}
		} else {
			ShangClips.idle(wind, now, v);
			v[ShangClips.SPIN] = 0;
		}
		float walk = Mth.clamp(limbSwingAmount * 2.2f, 0, 1);
		boolean feet = v[ShangClips.FEET] > 0.5f;
		put(m, v, k, feet ? k : k * (1 - walk), feet ? 1 : 1 - 0.7f * walk, k, new Quaternionf().rotateY(rad(v[ShangClips.SPIN])), new Vector3f(0, 12, 0), 0, 1, true);
	}

	/** v0.18.11: one key pose ({@code ShangClips} layout) on anybody's model, {@code w} of the way ({@code legs}: the legs by themselves). The same straight limbs. */
	public static void key(HumanoidModel<?> m, float[] v, float w, float legs, boolean ground) {
		TOUCHED.add(m);
		put(m, v, w, legs, 1, w, new Quaternionf(), new Vector3f(0, 12, 0), 0, 1, ground);
	}

	/** The pose {@code h} on the model's parts, {@code w} of the way ({@code legs}, {@code aw}: the legs and arms by themselves). */
	private static void put(HumanoidModel<?> m, float[] h, float w, float legs, float still, float aw, Quaternionf root, Vector3f mid, float lift, float headShare,
			boolean ground) {
		// ---- the torso, from the hips
		Quaternionf torso = new Quaternionf().rotationZYX(rad(h[ShangClips.ROLL]) * still, rad(h[ShangClips.YAW]) * still, 0).mul(new Quaternionf().rotationX(rad(h[ShangClips.PITCH])));
		float yaw = rad(h[ShangClips.YAW]) * 0.35f * still;
		Vector3f hips = new Vector3f(h[ShangClips.HIP] * still, 12, h[ShangClips.HIP + 2] * still), rightWay = new Vector3f(), leftWay = new Vector3f();
		float low = stand(h, hips, yaw, ground, rightWay, leftWay);
		hips.y += low * Math.max(legs / Math.max(0.01f, w), 0) + lift;
		Vector3f neck = torso.transform(new Vector3f(0, -12, 0)).add(hips);
		Quaternionf t = new Quaternionf(root).mul(torso);
		Vector3f neckW = about(root, mid, neck);
		part(m.body, neckW, t, w);
		m.head.x = Mth.lerp(w, m.head.x, neckW.x);
		m.head.y = Mth.lerp(w, m.head.y, neckW.y);
		m.head.z = Mth.lerp(w, m.head.z, neckW.z);
		if (Math.abs(h[ShangClips.SPIN] % 360) > 1 || headShare < 1) { // the head goes round with him, a little ahead
			Quaternionf q = new Quaternionf().rotationZYX(m.head.zRot, m.head.yRot, m.head.xRot);
			Quaternionf r = headShare < 1 ? new Quaternionf().slerp(root, headShare) : root;
			turn(m.head, new Quaternionf(r).mul(q));
		}
		m.hat.copyFrom(m.head);

		// ---- arms
		arm(m.rightArm, true, root, mid, torso, hips, h, ShangClips.RH, aw, w);
		arm(m.leftArm, false, root, mid, torso, hips, h, ShangClips.LH, aw, w);

		// ---- legs
		leg(m.rightLeg, true, root, mid, hips, yaw, rightWay, legs, w);
		leg(m.leftLeg, false, root, mid, hips, yaw, leftWay, legs, w);
	}

	/** A direction in the world as the model sees it (x to his left, y down, z back) with the body turned {@code bodyYaw}. */
	static Vector3f toModel(Vec3 d, float bodyYaw) {
		Vec3 f = Vec3.directionFromRotation(0, bodyYaw), s = RingPaths.side(f);
		return new Vector3f((float) -d.dot(s), (float) -d.y, (float) -d.dot(f));
	}

	private static float rad(float deg) {
		return deg * Mth.DEG_TO_RAD;
	}

	private static Vector3f about(Quaternionf q, Vector3f c, Vector3f p) {
		return q.transform(new Vector3f(p).sub(c)).add(c);
	}

	/** The arm's own reference: held out in front and a little low, where a turn to any place a fist goes is a small one. */
	private static final float READY = -1.05f;
	private static final Vector3f OUT = new Vector3f(0, Mth.cos(READY), Mth.sin(READY));

	private static void arm(ModelPart part, boolean right, Quaternionf root, Vector3f mid, Quaternionf torso, Vector3f hips, float[] h, int at, float w, float bodyW) {
		Vector3f pivot = torso.transform(new Vector3f(right ? -5 : 5, -10, 0)).add(hips);
		Vector3f to = new Vector3f(h[at], h[at + 1], h[at + 2]);
		// the hands are said for a straight back: they go some of the way with the lean and the hips
		to.add(hips.x, (hips.y - 12) * 0.9f, hips.z).sub(pivot);
		float drawn = Mth.clamp(1 - to.length() / 9.4f, 0, 1);
		if (to.lengthSquared() < 0.01f) {
			to.set(0, 1, 0);
		}
		new Quaternionf(torso).conjugate().transform(to.normalize());
		// a fist drawn in close is a straight arm swung down and back beside him: that is the wind-up
		to.add((right ? -0.7f : 0.7f) * drawn, 0.35f * drawn, 0.9f * drawn).normalize();
		Quaternionf q = new Quaternionf(torso).mul(new Quaternionf().rotationTo(OUT, to)).rotateX(READY);
		Vector3f pw = about(root, mid, pivot);
		part.x = Mth.lerp(bodyW, part.x, pw.x);
		part.y = Mth.lerp(bodyW, part.y, pw.y);
		part.z = Mth.lerp(bodyW, part.z, pw.z);
		blend(part, new Quaternionf(root).mul(q), w);
	}

	private static void leg(ModelPart part, boolean right, Quaternionf root, Vector3f mid, Vector3f hips, float yaw, Vector3f way, float w, float bodyW) {
		Vector3f pw = about(root, mid, new Vector3f(right ? -1.9f : 1.9f, 0, 0).rotateY(yaw).add(hips));
		part.x = Mth.lerp(bodyW, part.x, pw.x);
		part.y = Mth.lerp(bodyW, part.y, pw.y);
		part.z = Mth.lerp(bodyW, part.z, pw.z);
		blend(part, new Quaternionf(root).mul(new Quaternionf().rotationTo(new Vector3f(0, 1, 0), way)), w);
	}

	/**
	 * Both legs, straight: the way each points, and how much lower the hips are for it. A foot on the ground stays on it: the wider he
	 * stands the lower he is, so a key's deep stance becomes a wide one. A lifted foot is only the way the leg points.
	 */
	private static float stand(float[] h, Vector3f hips, float yaw, boolean ground, Vector3f rightWay, Vector3f leftWay) {
		float deep = h[ShangClips.HIP + 1] * (h[ShangClips.HIP + 1] > 0 ? 0.55f : 1), wide = 0, planted = 0;
		float[] on = new float[2];
		Vector3f[] flat = new Vector3f[2], way = { rightWay, leftWay };
		for (int i = 0; i < 2; i++) {
			int at = i == 0 ? ShangClips.RF : ShangClips.LF;
			Vector3f pivot = new Vector3f(i == 0 ? -1.9f : 1.9f, 0, 0).rotateY(yaw).add(hips);
			way[i].set(h[at], h[at + 1] + Math.max(0, deep), h[at + 2]).sub(pivot.x, 12 + deep, pivot.z);
			flat[i] = new Vector3f(way[i].x, 0, way[i].z);
			on[i] = ground ? 1 - Mth.clamp((24 - h[at + 1]) / 2.5f, 0, 1) : 0;
			wide += flat[i].length() * on[i];
			planted += on[i];
		}
		float need = deep > 0 ? Mth.sqrt(144 - (12 - deep) * (12 - deep)) : 0, spread = planted > 0 ? Mth.clamp(Math.max(need, wide / planted), 0, 9) : 0;
		float down = Mth.sqrt(144 - spread * spread);
		for (int i = 0; i < 2; i++) {
			float len = flat[i].length();
			Vector3f stood = len < 1.0e-3f ? new Vector3f(0, 12, 0) : new Vector3f(flat[i]).mul(spread / Math.max(len, 0.7f)).add(0, down, 0);
			if (way[i].lengthSquared() < 0.01f) {
				way[i].set(0, 1, 0);
			}
			way[i].normalize().lerp(stood.normalize(), on[i]).normalize();
		}
		return Mth.lerp(Math.min(1, planted), deep, 12 - down);
	}

	private static void part(ModelPart part, Vector3f pos, Quaternionf q, float w) {
		part.x = Mth.lerp(w, part.x, pos.x);
		part.y = Mth.lerp(w, part.y, pos.y);
		part.z = Mth.lerp(w, part.z, pos.z);
		blend(part, q, w);
	}

	private static void blend(ModelPart part, Quaternionf q, float w) {
		if (w <= 0.001f) {
			return;
		}
		turn(part, w >= 0.999f ? q : new Quaternionf().rotationZYX(part.zRot, part.yRot, part.xRot).slerp(q, w));
	}

	/** JOML 1.10.5's own getEulerAnglesZYX is wrong once the turn passes 90 degrees. */
	static Vector3f angles(Quaternionf q) {
		Vector3f x = q.transform(new Vector3f(1, 0, 0)), y = q.transform(new Vector3f(0, 1, 0)), z = q.transform(new Vector3f(0, 0, 1));
		return new Vector3f((float) Math.atan2(y.z, z.z), (float) Math.asin(Mth.clamp(-x.z, -1, 1)), (float) Math.atan2(x.y, x.x));
	}

	private static void turn(ModelPart part, Quaternionf q) {
		Vector3f e = angles(q);
		if (Math.abs(e.x) + Math.abs(e.z) > Math.PI) { // the same turn said upright: other code on the model reads and clears single angles
			e.set(e.x - Math.signum(e.x) * Mth.PI, Mth.PI - e.y, e.z - Math.signum(e.z) * Mth.PI);
		}
		part.setRotation(e.x, e.y, e.z);
	}
}
