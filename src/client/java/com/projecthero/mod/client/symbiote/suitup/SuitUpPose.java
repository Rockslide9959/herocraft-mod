package com.projecthero.mod.client.symbiote.suitup;

import static com.projecthero.mod.client.symbiote.suitup.Goo.key;
import static com.projecthero.mod.client.symbiote.suitup.Goo.sm;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.client.fpbody.FirstPersonBody;
import com.projecthero.mod.symbiote.SymbioteAnim;
import com.projecthero.mod.symbiote.SymbioteState;
import com.projecthero.mod.symbiote.SymbioteSuitUps;
import com.projecthero.mod.symbiote.SymbioteVitals;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

import org.joml.Matrix3f;
import org.joml.Vector3f;

/** v0.18.12: how the wearer stands and moves through a Symbiote suit-up / suit-down (the film's angles on the vanilla model). */
public final class SuitUpPose {
	private static final float[][] P = new float[6][3];
	private static final Matrix3f LEAN = new Matrix3f(), ROT = new Matrix3f();
	private static final Vector3f V = new Vector3f();

	private SuitUpPose() {
	}

	/** From the moment H would have answered before, a hit, a move or using an item is shown instead of the last of the suit-up. */
	public static boolean busyHands(Player p, SymbioteState s) {
		if (s.transformDir != SymbioteState.DIR_UP || p.level().getGameTime() - s.transformStartTick < SymbioteSuitUps.READY_TICKS) {
			return false;
		}
		SymbioteVitals v = p.getAttachedOrElse(ModAttachments.SYMBIOTE_VITALS, null);
		return p.swinging || p.isUsingItem() || s.shieldHeld || s.tendrilGrabHeld
				|| v != null && v.animId != SymbioteAnim.NONE && p.level().getGameTime() - v.animStart < 12;
	}

	/** @return true when the suit-up poses {@code p} this frame */
	public static boolean apply(Player p, HumanoidModel<?> m, SymbioteState s) {
		if (busyHands(p, s) || p.isSwimming() || p.isFallFlying() || p.isSleeping()) {
			return false;
		}
		SuitUpFilm film = SuitUpFilm.get(SymbioteSuitUpView.style(p));
		float t = SymbioteSuitUpView.time(p, SymbioteSuitUpView.partial());
		boolean up = s.transformDir == SymbioteState.DIR_UP;
		float age = p.level().getGameTime() + SymbioteSuitUpView.partial() - s.transformStartTick;
		// in from what he was doing, and out again at the end; the roar is the mouth's, so suits without one relax when the eyes are open
		float w = Math.min(sm(age / 3f), up ? 1 - sm((t - film.length + .35f) / .35f) : sm(t / .2f));
		if (SymbioteSuitUpView.kind(p) != SuitSkin.Kind.HOST) {
			w *= 1 - sm((t - film.eyes - .1f) / .4f);
		}
		if (w <= 0) {
			return true;
		}
		film.pose(t, P);
		if (p == Minecraft.getInstance().player && FirstPersonBody.active()) {
			// seen from inside: the hands come up into view
			float u = key(t, 0, 8, .45f, 50, 1, 64, 1.7f, 65, 2.4f, 58, 2.9f, 34, 3.6f, 34, 4.1f, 74, 5.5f, 70);
			SuitUpFilm.set(P[2], u + 2 * Goo.sin(t * 9), 0, key(t, 0, -4, 1, -16, 2.4f, -14, 3.6f, -4, 4.2f, 6));
			SuitUpFilm.set(P[3], u - 3 + 2 * Goo.sin(t * 9 + 1), 0, key(t, 0, 4, 1, 16, 2.4f, 14, 3.6f, 4, 4.2f, -6));
			SuitUpFilm.set(P[0], P[0][0] * .3f, 0, 0);
		}
		angles(LEAN, P[0], 0, 0);
		float drop = m.body.y; // crouching
		turn(m.head, P[1], 0, 0, drop, w, m.head.xRot * .3f, m.head.yRot * .5f);
		turn(m.body, null, 0, 0, drop, w, 0, 0);
		turn(m.rightArm, P[2], -5, 2, drop, w, 0, 0);
		turn(m.leftArm, P[3], 5, 2, drop, w, 0, 0);
		leg(m.rightLeg, P[4], w);
		leg(m.leftLeg, P[5], w);
		m.hat.copyFrom(m.head);
		return true;
	}

	/** Film degrees (y up) to the model's (y down). */
	private static void angles(Matrix3f to, float[] a, float x, float y) {
		to.rotationZYX(-a[2] * Mth.DEG_TO_RAD, a[1] * Mth.DEG_TO_RAD + y, -a[0] * Mth.DEG_TO_RAD + x);
	}

	/** Turns a part of the upper body with the lean (about the hips, 12 px under the neck) and its own angles. */
	private static void turn(ModelPart part, float[] own, float px, float py, float drop, float w, float lookX, float lookY) {
		LEAN.transform(V.set(px, py - 12, 0));
		part.x = Mth.lerp(w, part.x, V.x);
		part.y = Mth.lerp(w, part.y, V.y + 12 + drop);
		part.z = Mth.lerp(w, part.z, V.z);
		if (own == null) {
			ROT.set(LEAN);
		} else {
			angles(ROT, own, lookX, lookY);
			ROT.mulLocal(LEAN);
		}
		ROT.getEulerAnglesZYX(V);
		part.xRot = turn(w, part.xRot, V.x);
		part.yRot = turn(w, part.yRot, V.y);
		part.zRot = turn(w, part.zRot, V.z);
	}

	/** The legs keep walking under it. */
	private static void leg(ModelPart leg, float[] a, float w) {
		float walk = Math.min(1f, Math.abs(leg.xRot) * 2.5f);
		leg.xRot += -a[0] * Mth.DEG_TO_RAD * w * (1 - walk);
		leg.zRot += -a[2] * Mth.DEG_TO_RAD * w * (1 - walk);
	}

	/** From one angle to another (radians) the short way round. */
	private static float turn(float w, float from, float to) {
		float d = (to - from) % Mth.TWO_PI;
		return from + w * (d > Mth.PI ? d - Mth.TWO_PI : d < -Mth.PI ? d + Mth.TWO_PI : d);
	}
}
