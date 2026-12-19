package com.projecthero.mod.client.asta;

import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projecthero.mod.asta.Asta;
import com.projecthero.mod.asta.AstaAnim;
import com.projecthero.mod.asta.AstaItems;
import com.projecthero.mod.asta.AstaSword;
import com.projecthero.mod.asta.data.AstaState;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * v0.18.7 rework (user: stiff, unclear moves): Asta's body clips ({@link AstaAnim}) and his sword, drawn by us in both views.
 *
 * <p>A clip is a few keys in ticks. Each key says, in model space (x his left, y down, z behind him), where the right arm points, where
 * the blade points and which way its flat faces, where the left arm points (or {@link #TWO}: the left hand on the grip), and how the
 * torso turns and leans. The server lands the hit on {@link AstaAnim#hit}, the key where the swing is fastest ({@link #SNAP}).
 *
 * <ul>
 *   <li>Third person: the arms are set after the game's own pose ({@code AstaPoseMixin}); the sword is drawn at the hand along the clip's
 *   blade ({@link #renderThirdPerson}); the game's own held sword is hidden (its model's third-person scale is 0).</li>
 *   <li>First person: the same keys seen from his eyes ({@link #renderFirstPerson}), so a cut crosses the screen the way the trail does.</li>
 * </ul>
 * Out of a clip he carries the sword on his shoulder; a plain left-click plays a quick flat cut.
 */
public final class AstaPose {
	private static final int SMOOTH = 0, SNAP = 1;
	/** The left hand takes the grip (two-handed cuts). */
	private static final Vector3f TWO = new Vector3f(Float.NaN, 0, 0);

	private record Key(float t, int ease, Vector3f arm, Vector3f blade, Vector3f face, Vector3f left, float yaw, float pitch) {
	}

	/** {@code aim}: the clip tips up and down with where he looks. {@code hideFrom}: the sword has left his hand (thrown). */
	private record Clip(float length, boolean aim, float hideFrom, Key... keys) {
	}

	private AstaPose() {
	}

	private static Vector3f v(double x, double y, double z) {
		return new Vector3f((float) x, (float) y, (float) z).normalize();
	}

	private static Key k(double t, int ease, Vector3f arm, Vector3f blade, Vector3f face, Vector3f left, double yaw, double pitch) {
		return new Key((float) t, ease, arm, blade, face, left, (float) yaw, (float) pitch);
	}

	private static final Vector3f UP_FACE = v(0, -1, 0), DOWN_FACE = v(0, 1, 0), SIDE = v(1, 0, 0), DIAG = v(0.7, 0.7, 0), FRONT = v(0, 0, -1);
	private static final Vector3f LEFT_HANG = v(0.35, 0.9, 0.15);

	// ================================================================ the clips

	private static final Clip SWING_R = new Clip(13, true, 99,
			k(0, SMOOTH, v(-0.8, 0.3, 0.5), v(-0.55, -0.15, 0.8), UP_FACE, v(0.35, 0.9, -0.2), -0.45, 0),
			k(2.4, SMOOTH, v(-0.8, 0.3, 0.5), v(-0.55, -0.15, 0.8), UP_FACE, v(0.35, 0.9, -0.2), -0.45, 0),
			k(3.5, SMOOTH, v(-0.85, 0.2, -0.45), v(-0.75, -0.05, -0.65), UP_FACE, v(0.4, 0.9, 0.1), -0.3, 0.05),
			k(5, SNAP, v(-0.05, 0.2, -1), v(0.35, 0, -0.95), UP_FACE, v(0.45, 0.85, 0.3), 0.15, 0.1),
			k(7.5, SMOOTH, v(0.75, 0.35, -0.55), v(0.9, 0.1, 0.35), UP_FACE, v(0.45, 0.85, 0.3), 0.5, 0.08),
			k(10, SMOOTH, v(0.7, 0.45, -0.55), v(0.85, 0.2, 0.4), UP_FACE, v(0.4, 0.9, 0.2), 0.45, 0.05));
	private static final Clip SWING_L = new Clip(13, true, 99,
			k(0, SMOOTH, v(0.55, 0.35, -0.6), v(0.6, -0.15, 0.75), DOWN_FACE, v(0.3, 0.9, 0.2), 0.45, 0),
			k(2.4, SMOOTH, v(0.55, 0.35, -0.6), v(0.6, -0.15, 0.75), DOWN_FACE, v(0.3, 0.9, 0.2), 0.45, 0),
			k(3.5, SMOOTH, v(0.6, 0.25, -0.75), v(0.75, -0.05, -0.6), DOWN_FACE, v(0.35, 0.9, 0.2), 0.3, 0.05),
			k(5, SNAP, v(0.0, 0.2, -1), v(-0.35, 0, -0.95), DOWN_FACE, v(0.4, 0.9, 0.1), -0.15, 0.1),
			k(7.5, SMOOTH, v(-0.8, 0.3, -0.5), v(-0.95, 0.1, 0.25), DOWN_FACE, v(0.45, 0.85, -0.2), -0.5, 0.08),
			k(10, SMOOTH, v(-0.75, 0.45, -0.45), v(-0.9, 0.2, 0.3), DOWN_FACE, v(0.4, 0.9, -0.1), -0.45, 0.05));
	private static final Clip OVERHEAD = new Clip(14, true, 99,
			k(0, SMOOTH, v(-0.15, -0.95, 0.3), v(0, -0.35, 0.95), SIDE, TWO, 0, -0.15),
			k(4, SMOOTH, v(-0.15, -0.95, -0.25), v(0, -0.95, -0.3), SIDE, TWO, 0, -0.1),
			k(6, SNAP, v(-0.1, 0.25, -0.95), v(0, 0.45, -0.9), SIDE, TWO, 0, 0.3),
			k(9.5, SMOOTH, v(-0.1, 0.55, -0.8), v(0, 0.8, -0.6), SIDE, TWO, 0, 0.3));
	private static final Clip THRUST = new Clip(12, true, 99,
			k(0, SMOOTH, v(-0.6, 0.6, 0.3), v(-0.3, 0.1, -0.95), UP_FACE, v(0.5, 0.6, -0.5), -0.1, 0),
			k(3, SMOOTH, v(-0.35, 0.55, 0.75), v(0, 0, -1), UP_FACE, v(0.5, 0.3, -0.8), -0.4, 0),
			k(4, SNAP, v(-0.1, 0.05, -1), v(0.05, 0, -1), UP_FACE, v(0.4, 0.85, 0.35), 0.25, 0.15),
			k(8, SMOOTH, v(-0.1, 0.1, -1), v(0.05, 0.05, -1), UP_FACE, v(0.4, 0.85, 0.35), 0.2, 0.12));
	private static final Clip RISING = new Clip(14, true, 99,
			k(0, SMOOTH, v(-0.5, 0.85, -0.15), v(-0.45, 0.55, -0.7), DIAG, v(0.4, 0.85, 0.2), -0.4, 0.1),
			k(4, SMOOTH, v(-0.4, 0.6, -0.7), v(-0.3, 0.35, -0.88), DIAG, v(0.4, 0.85, 0.2), -0.25, 0.1),
			k(6, SNAP, v(0.25, -0.45, -0.85), v(0.55, -0.6, -0.58), DIAG, v(0.45, 0.85, 0.3), 0.35, -0.05),
			k(9.5, SMOOTH, v(0.45, -0.85, -0.25), v(0.6, -0.7, 0.4), DIAG, v(0.45, 0.85, 0.3), 0.45, -0.1));
	private static final Clip SPIN = new Clip(36, false, 99,
			k(0, SMOOTH, v(-1, 0.05, -0.15), v(-0.25, 0, -0.97), UP_FACE, v(0.9, 0.3, 0.2), 0, 0.05),
			k(2, SMOOTH, v(-1, 0.05, -0.15), v(-0.25, 0, -0.97), UP_FACE, v(0.9, 0.3, 0.2), 0, 0.05));
	private static final Clip BIG_CHOP = new Clip(18, true, 99,
			k(0, SMOOTH, v(-0.1, 0.6, -0.6), v(0, 0.3, -0.95), SIDE, TWO, 0, 0),
			k(5, SMOOTH, v(-0.1, -1, 0.25), v(0, -0.3, 0.95), SIDE, TWO, 0, -0.25),
			k(8.5, SMOOTH, v(-0.1, -1, 0.35), v(0, -0.15, 1), SIDE, TWO, 0, -0.3),
			k(10, SNAP, v(-0.1, 0.3, -0.95), v(0, 0.5, -0.87), SIDE, TWO, 0, 0.4),
			k(13, SMOOTH, v(-0.1, 0.5, -0.85), v(0, 0.75, -0.65), SIDE, TWO, 0, 0.35));
	private static final Clip THROW = new Clip(12, true, 4,
			k(0, SMOOTH, v(-0.35, -0.8, 0.5), v(0, -0.6, 0.8), SIDE, v(0.6, 0.2, -0.75), -0.4, -0.1),
			k(4, SNAP, v(-0.2, -0.3, -0.95), v(0, -0.4, -0.9), SIDE, v(0.4, 0.85, 0.3), 0.3, 0.1),
			k(7, SMOOTH, v(-0.2, 0.45, -0.85), v(0, 0.5, -0.85), SIDE, v(0.4, 0.85, 0.3), 0.25, 0.1));
	private static final Clip GUARD = new Clip(12, true, 99,
			k(0, SNAP, v(-0.4, 0.5, -0.75), v(0.95, -0.3, -0.1), FRONT, v(0.45, 0.4, -0.8), 0.1, 0),
			k(2, SMOOTH, v(-0.4, 0.5, -0.75), v(0.95, -0.3, -0.1), FRONT, v(0.45, 0.4, -0.8), 0.1, 0));
	private static final Clip PLUNGE = new Clip(22, false, 99,
			k(0, SMOOTH, v(-0.1, 0.6, -0.6), v(0, 0.5, -0.85), SIDE, TWO, 0, 0),
			k(5, SMOOTH, v(-0.05, -0.95, -0.3), v(0, 1, -0.15), SIDE, TWO, 0, -0.15),
			k(10.5, SMOOTH, v(-0.05, -1, -0.15), v(0, 1, -0.05), SIDE, TWO, 0, -0.2),
			k(12, SNAP, v(-0.05, 0.55, -0.85), v(0, 1, -0.2), SIDE, TWO, 0, 0.45),
			k(16, SMOOTH, v(-0.05, 0.6, -0.8), v(0, 1, -0.2), SIDE, TWO, 0, 0.4));
	private static final Clip DRAW_CUT = new Clip(13, true, 99,
			k(0, SMOOTH, v(-0.45, 0.85, 0.25), v(-0.2, 0.15, 0.97), UP_FACE, v(0.45, 0.8, -0.3), -0.5, 0.2),
			k(2.4, SMOOTH, v(-0.45, 0.85, 0.25), v(-0.2, 0.15, 0.97), UP_FACE, v(0.45, 0.8, -0.3), -0.5, 0.2),
			k(3.5, SMOOTH, v(-0.7, 0.35, -0.6), v(-0.7, 0, -0.7), UP_FACE, v(0.45, 0.8, -0.1), -0.3, 0.2),
			k(5, SNAP, v(0.1, 0.2, -1), v(0.55, 0, -0.85), UP_FACE, v(0.45, 0.85, 0.2), 0.2, 0.15),
			k(8.5, SMOOTH, v(0.8, 0.3, -0.5), v(0.95, 0.05, 0.25), UP_FACE, v(0.4, 0.9, 0.2), 0.5, 0.1));
	private static final Clip RAISE = new Clip(16, false, 99,
			k(0, SMOOTH, v(-0.2, 0.8, -0.5), v(0, 0, -1), SIDE, LEFT_HANG, 0, 0),
			k(5, SNAP, v(-0.15, -1, -0.1), v(0, -1, -0.25), SIDE, v(0.5, 0.6, -0.6), 0, -0.1),
			k(12, SMOOTH, v(-0.15, -1, -0.1), v(0, -1, -0.25), SIDE, v(0.5, 0.6, -0.6), 0, -0.1));
	private static final Clip CHARGE = new Clip(30, false, 99,
			k(0, SMOOTH, v(-0.4, 0.75, 0.5), v(-0.2, 0.35, 0.92), UP_FACE, v(0.45, 0.5, -0.7), 0, 0.35),
			k(2, SMOOTH, v(-0.4, 0.75, 0.5), v(-0.2, 0.35, 0.92), UP_FACE, v(0.45, 0.5, -0.7), 0, 0.35));

	private static Clip clip(int anim) {
		return switch (anim) {
			case AstaAnim.SWING_R -> SWING_R;
			case AstaAnim.SWING_L -> SWING_L;
			case AstaAnim.OVERHEAD -> OVERHEAD;
			case AstaAnim.THRUST -> THRUST;
			case AstaAnim.RISING -> RISING;
			case AstaAnim.SPIN -> SPIN;
			case AstaAnim.BIG_CHOP -> BIG_CHOP;
			case AstaAnim.THROW -> THROW;
			case AstaAnim.GUARD -> GUARD;
			case AstaAnim.PLUNGE -> PLUNGE;
			case AstaAnim.DRAW_CUT -> DRAW_CUT;
			case AstaAnim.RAISE -> RAISE;
			case AstaAnim.CHARGE -> CHARGE;
			case AstaAnim.FLURRY -> SWING_R; // sampled in quick alternating halves (see sample)
			default -> null;
		};
	}

	/** One sampled pose: the arm, blade, face, left arm (or {@link #TWO}), torso, and how much of it to apply. */
	private record Sample(Vector3f arm, Vector3f blade, Vector3f face, Vector3f left, float yaw, float pitch, float weight, boolean aim, boolean hidden) {
	}

	private static float ease(int type, float x) {
		x = Mth.clamp(x, 0f, 1f);
		return type == SNAP ? 1f - (1f - x) * (1f - x) * (1f - x) : x * x * (3f - 2f * x);
	}

	private static Vector3f lerp(Vector3f a, Vector3f b, float f) {
		if (Float.isNaN(a.x) || Float.isNaN(b.x)) {
			return Float.isNaN(b.x) && f >= 0.5f || Float.isNaN(a.x) && f < 0.5f ? TWO : f < 0.5f ? a : b;
		}
		return new Vector3f(a).lerp(b, f).normalize();
	}

	private static Sample at(Clip c, float t, float weight) {
		Key[] ks = c.keys;
		int i = 0;
		while (i < ks.length - 1 && t > ks[i + 1].t) {
			i++;
		}
		Key a = ks[i], b = ks[Math.min(i + 1, ks.length - 1)];
		float f = a == b || t <= a.t ? 0f : ease(b.ease, (t - a.t) / (b.t - a.t));
		return new Sample(lerp(a.arm, b.arm, f), lerp(a.blade, b.blade, f), lerp(a.face, b.face, f), lerp(a.left, b.left, f), Mth.lerp(f, a.yaw, b.yaw),
				Mth.lerp(f, a.pitch, b.pitch), weight, c.aim, t >= c.hideFrom);
	}

	/** The clip playing on {@code p} this frame, or a left-click's quick cut, or null. */
	private static Sample sample(Player p, float partial, float attack) {
		AstaState s = Asta.peek(p);
		if (s != null && s.anim != AstaAnim.NONE) {
			Clip c = clip(s.anim);
			float t = p.level().getGameTime() - s.animAt + partial;
			float len = AstaAnim.length(s.anim);
			if (c != null && t >= 0f && t < len) {
				float in = Mth.clamp(t / 1.2f, 0f, 1f);
				float out = Mth.clamp((len - t) / 3f, 0f, 1f);
				float w = ease(SMOOTH, Math.min(in, out));
				if (s.anim == AstaAnim.FLURRY) {
					// quick cuts, right then left, every 5 ticks
					int n = (int) (t / 5f);
					return at(n % 2 == 0 ? SWING_R : SWING_L, 2.5f + (t % 5f) / 5f * 6f, w);
				}
				if (s.anim == AstaAnim.SPIN) {
					// round 2: the torso turns right round, a turn every 10 ticks, the arm out with it
					Sample sp = at(c, t, w);
					return new Sample(sp.arm(), sp.blade(), sp.face(), sp.left(), Mth.wrapDegrees(t * 36f) * Mth.DEG_TO_RAD, sp.pitch(), w, false, false);
				}
				return at(c, t, w);
			}
		}
		if (attack > 0f) {
			return at(SWING_R, 2.5f + attack * 6f, ease(SMOOTH, Math.min(1f, (1f - attack) * 4f)));
		}
		return null;
	}

	// ================================================================ third person

	/** The carry pose's blade and face in the right arm's own frame, worked out once from the shoulder carry. */
	private static final Quaternionf CARRY_ARM = new Quaternionf().rotationZYX(0.05f, -0.1f, -0.5f);
	private static final Vector3f CARRY_BLADE = new Quaternionf(CARRY_ARM).conjugate().transform(v(-0.12, -0.95, 0.3));
	private static final Vector3f CARRY_FACE = new Quaternionf(CARRY_ARM).conjugate().transform(v(1, 0, 0.1));

	/** Who gets the pose: a player with an Asta sword in his main hand (the Devil Union body has its own). */
	public static boolean holds(Player p) {
		return sword(p.getMainHandItem()) != null; // v0.18.10: Devil Union is the player model too
	}

	public static AstaSword sword(ItemStack stack) {
		if (stack.isEmpty()) {
			return null;
		}
		Item i = stack.getItem();
		for (AstaSword w : AstaSword.values()) {
			if (i == AstaItems.sword(w)) {
				return w;
			}
		}
		return null;
	}

	/** {@code setupAnim} HEAD: the game's own arm swing is off while a clip plays. */
	public static void quiet(Player p, HumanoidModel<?> m) {
		if (!holds(p)) {
			return;
		}
		AstaState s = Asta.peek(p);
		if (s != null && s.anim != AstaAnim.NONE && p.level().getGameTime() - s.animAt < AstaAnim.length(s.anim)) {
			m.attackTime = 0f;
		}
	}

	/** The last third-person pose per frame, for the sword ({@link #renderThirdPerson}). */
	private static final Vector3f LAST_BLADE = new Vector3f(), LAST_FACE = new Vector3f();
	private static boolean lastHidden;

	/** {@code setupAnim} TAIL: the clip (or the carry) on his arms and torso. */
	public static void apply(Player p, HumanoidModel<?> m) {
		if (!holds(p)) {
			return;
		}
		// the torso turn below moves these; the game puts back only some of them
		m.body.x = m.head.x = m.hat.x = 0f;
		m.body.z = m.head.z = m.hat.z = 0f;
		m.body.yRot = 0f;
		float partial = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
		Sample sm = sample(p, partial, m.attackTime);
		boolean free = !p.isPassenger() && !p.isSleeping() && !p.isFallFlying() && !p.isVisuallySwimming();
		// the carry: the sword on his right shoulder, the arm bobbing a little with his walk
		Quaternionf carry = new Quaternionf().rotationZYX(0.05f, -0.1f, -0.5f + m.rightArm.xRot * 0.25f);
		Quaternionf r0 = free ? carry : of(m.rightArm);
		Vector3f blade0 = r0.transform(new Vector3f(CARRY_BLADE)), face0 = r0.transform(new Vector3f(CARRY_FACE));
		if (sm == null || !free) {
			if (free) {
				set(m.rightArm, carry);
			}
			store(blade0, face0, false);
			return;
		}
		float w = sm.weight;
		Quaternionf look = sm.aim ? new Quaternionf().rotationX(Mth.clamp(m.head.xRot, -1.2f, 1.2f) * 0.6f) : new Quaternionf();
		Quaternionf tq = torso(m, sm.yaw * w, sm.pitch * w);
		Quaternionf arm = new Quaternionf(tq).mul(look).mul(aim(sm.arm, sm.blade));
		set(m.rightArm, new Quaternionf(r0).slerp(arm, w));
		Vector3f blade = new Quaternionf(tq).mul(look).transform(new Vector3f(sm.blade));
		Vector3f face = new Quaternionf(tq).mul(look).transform(new Vector3f(sm.face));
		store(new Vector3f(blade0).lerp(blade, w).normalize(), new Vector3f(face0).lerp(face, w).normalize(), sm.hidden);
		Quaternionf l0 = of(m.leftArm);
		Quaternionf left;
		if (Float.isNaN(sm.left.x)) {
			// both hands on the grip, a little above the right hand along the blade
			Vector3f hand = hand(m.rightArm);
			Vector3f grip = hand.add(new Vector3f(blade).mul(2.5f));
			Vector3f dir = grip.sub(m.leftArm.x, m.leftArm.y, m.leftArm.z);
			left = aim(dir, blade);
		} else {
			left = new Quaternionf(tq).mul(aim(sm.left, v(0, 0, -1)));
		}
		set(m.leftArm, l0.slerp(left, w));
		m.hat.copyFrom(m.head);
	}

	private static void store(Vector3f blade, Vector3f face, boolean hidden) {
		LAST_BLADE.set(blade);
		LAST_FACE.set(face);
		lastHidden = hidden;
	}

	/** Where his right hand is, model pixels. */
	private static Vector3f hand(ModelPart arm) {
		return of(arm).transform(new Vector3f(-1f, 9.5f, 0f)).add(arm.x, arm.y, arm.z);
	}

	/** How big each sword is drawn (blocks along the item's square). */
	private static float size(AstaSword w, boolean first) {
		float s = switch (w) {
			case SLAYER -> 1.75f;
			case DWELLER -> 1.25f;
			case DESTROYER -> 1.4f;
			case KATANA -> 1.5f;
		};
		return first ? s * 0.46f : s; // round 3: 0.72, then 0.55, still crowded the right of the screen
	}

	/** The sword in his right hand, from the AstaLayer (model space, after the model's own pose). */
	public static void renderThirdPerson(AbstractClientPlayer p, HumanoidModel<?> m, PoseStack pose, MultiBufferSource buffers, int light) {
		AstaSword w = sword(p.getMainHandItem());
		if (w == null || lastHidden) {
			return;
		}
		Vector3f hand = hand(m.rightArm);
		pose.pushPose();
		pose.translate(hand.x / 16f, hand.y / 16f, hand.z / 16f);
		pose.scale(-1f, -1f, 1f); // out of the model's flipped space
		Vector3f b = new Vector3f(-LAST_BLADE.x, -LAST_BLADE.y, LAST_BLADE.z), n = new Vector3f(-LAST_FACE.x, -LAST_FACE.y, LAST_FACE.z);
		drawSword(p, p.getMainHandItem(), w, b, n, size(w, false), pose, buffers, light);
		pose.popPose();
	}

	/**
	 * The item drawn with its blade (the square's diagonal, handle low-left to tip high-right) along {@code b}, its flat facing {@code n},
	 * held by the grip near the handle.
	 */
	static void drawSword(Player p, ItemStack stack, AstaSword w, Vector3f b, Vector3f n, float size, PoseStack pose, MultiBufferSource buffers,
			int light) {
		Vector3f bb = new Vector3f(b).normalize();
		Vector3f nn = new Vector3f(n).sub(new Vector3f(bb).mul(n.dot(bb)));
		if (nn.lengthSquared() < 1.0e-4f) {
			nn = Math.abs(bb.y) < 0.9f ? new Vector3f(0, 1, 0) : new Vector3f(1, 0, 0);
			nn.sub(new Vector3f(bb).mul(nn.dot(bb)));
		}
		nn.normalize();
		Vector3f wv = new Vector3f(bb).cross(nn);
		Vector3f x = new Vector3f(bb).add(wv).mul(Mth.SQRT_OF_TWO / 2f);
		Vector3f y = new Vector3f(bb).sub(wv).mul(Mth.SQRT_OF_TWO / 2f);
		pose.mulPose(new Quaternionf().setFromNormalized(new Matrix3f(x, y, nn)));
		pose.scale(size, size, size);
		float g = w == AstaSword.KATANA ? 0.36f : 0.3f;
		pose.translate(g, g, 0f);
		Minecraft.getInstance().getItemRenderer().renderStatic(p, stack, ItemDisplayContext.NONE, false, pose, buffers, p.level(), light,
				OverlayTexture.NO_OVERLAY, p.getId());
	}

	// ================================================================ first person

	/** Out of a clip: low on the right, the blade up and across, as a sword is usually held in first person. */
	private static final Vector3f FP_HAND = new Vector3f(0.5f, -0.56f, -0.78f);
	// round 2: at rest the blade leans back over his right shoulder, out of the middle of the screen
	private static final Vector3f FP_BLADE = v(0.2, 0.95, -0.1), FP_FACE = v(0.95, -0.2, 0.1);

	/**
	 * His sword in first person, in place of the game's own (true when drawn). The clip's keys are seen from his eyes: model space turned
	 * to view space (x right, y up), the hand at the end of an arm from his right shoulder.
	 */
	public static boolean renderFirstPerson(AbstractClientPlayer p, float partial, float swing, float equip, PoseStack pose, MultiBufferSource buffers,
			int light) {
		ItemStack stack = p.getMainHandItem();
		AstaSword w = sword(stack);
		if (w == null) {
			return false;
		}
		Sample sm = sample(p, partial, swing);
		Vector3f hand = new Vector3f(FP_HAND), blade = new Vector3f(FP_BLADE), face = new Vector3f(FP_FACE);
		if (sm != null) {
			if (sm.hidden) {
				return true;
			}
			Quaternionf turn = new Quaternionf().rotationY(-sm.yaw * 0.6f).rotateX(-sm.pitch * 0.5f);
			Vector3f armV = turn.transform(new Vector3f(-sm.arm.x, -sm.arm.y, sm.arm.z));
			Vector3f h = new Vector3f(0.36f, -0.34f, -0.08f).add(armV.mul(0.62f));
			Vector3f b = turn.transform(new Vector3f(-sm.blade.x, -sm.blade.y, sm.blade.z));
			Vector3f n = turn.transform(new Vector3f(-sm.face.x, -sm.face.y, sm.face.z));
			float k = sm.weight;
			hand.lerp(h, k);
			blade.lerp(b, k).normalize();
			face.lerp(n, k).normalize();
		}
		pose.pushPose();
		pose.translate(hand.x, hand.y - equip * 0.6f, hand.z);
		drawSword(p, stack, w, blade, face, size(w, true), pose, buffers, light);
		pose.popPose();
		return true;
	}

	// ================================================================ maths (as GambitPose)

	/** The arm's turn that points it along {@code dir} with its local Z as near {@code axis} as that allows. */
	private static Quaternionf aim(Vector3f dir, Vector3f axis) {
		Vector3f y = new Vector3f(dir).normalize();
		Vector3f z = new Vector3f(axis).sub(new Vector3f(y).mul(axis.dot(y)));
		if (z.lengthSquared() < 1.0e-5f) {
			z = new Vector3f(0, 0, 1).sub(new Vector3f(y).mul(y.z));
			if (z.lengthSquared() < 1.0e-5f) {
				z = new Vector3f(0, 1, 0);
			}
		}
		z.normalize();
		return new Quaternionf().setFromNormalized(new Matrix3f(new Vector3f(y).cross(z), y, z));
	}

	private static Quaternionf of(ModelPart part) {
		return new Quaternionf().rotationZYX(part.zRot, part.yRot, part.xRot);
	}

	private static void set(ModelPart part, Quaternionf q) {
		Matrix3f m = new Matrix3f().set(q);
		part.xRot = (float) Math.atan2(m.m12, m.m22);
		part.yRot = (float) Math.asin(Mth.clamp(-m.m02, -1f, 1f));
		part.zRot = (float) Math.atan2(m.m01, m.m00);
	}

	/** Twist and lean about the hips; the head and both shoulders go with it. */
	private static Quaternionf torso(HumanoidModel<?> m, float yaw, float pitch) {
		Quaternionf q = new Quaternionf().rotationZYX(0f, yaw, pitch);
		Vector3f o = q.transform(new Vector3f(0, 12, 0)).negate().add(0, 12, 0);
		m.body.setPos(o.x, o.y, o.z);
		m.body.setRotation(pitch, yaw, 0f);
		m.head.setPos(o.x, o.y, o.z);
		Vector3f r = q.transform(new Vector3f(-5, 2, 0)).add(o);
		Vector3f l = q.transform(new Vector3f(5, 2, 0)).add(o);
		m.rightArm.setPos(r.x, r.y, r.z);
		m.leftArm.setPos(l.x, l.y, l.z);
		return q;
	}
}
