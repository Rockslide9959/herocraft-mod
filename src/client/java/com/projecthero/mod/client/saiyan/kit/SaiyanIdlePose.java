package com.projecthero.mod.client.saiyan.kit;

import java.util.HashMap;
import java.util.Map;

import org.joml.Quaternionf;

import com.projecthero.mod.client.quirk.QuirkKeyframes;
import com.projecthero.mod.client.render.JointedLimbs;
import com.projecthero.mod.client.saiyan.SaiyanFx;
import com.projecthero.mod.client.saiyan.SaiyanLookScreen;
import com.projecthero.mod.saiyan.Saiyan;
import com.projecthero.mod.saiyan.SaiyanForm;
import com.projecthero.mod.saiyan.SaiyanForms;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.5 (user, with nine screenshots of blocky Goku idle poses: "can you try and recreate these idle poses for the different
 * transformations in minecraft please ... make it toggleable in the N menu"): each form from Super Saiyan up strikes its own stance
 * while the player stands still on the ground.
 * <ul>
 * <li>Super Saiyan: wide stance, the left fist clenched in front of the chest, the right arm hanging a little out.</li>
 * <li>Super Saiyan 2: the right fist pushed forward low by the hip, the left arm down, the left foot a step forward.</li>
 * <li>Super Saiyan 3: the right fist raised to the chin, feet together, body and head hunched a little forward.</li>
 * <li>Super Saiyan 4: legs wide, both arms held out and down about 30 degrees, chest open.</li>
 * <li>God: arms crossed over the chest, feet together.</li>
 * <li>Blue and Blue Kaioken: legs apart, both arms out at shoulder height, bent up at the elbow in a flex.</li>
 * <li>Ultra Instinct -Sign-: feet together, arms a little away from the body, calm.</li>
 * <li>Mastered: arms relaxed a little out from the sides, perfectly still (no breathing).</li>
 * </ul>
 * Base, Full Power, Kaioken and the apes keep vanilla's idle. Only on the ground, not moving, attacking, using an item, riding,
 * flying, crouching, swimming, Exhausted or in any move animation ({@link SaiyanKitPose#apply} only calls this when no move pose
 * runs). It eases in and out over 6 ticks (0.3 s) with a gentle breathing bob; moving, attacking or any move cuts it at once (the
 * next eased-in pose starts from nothing). The elbows bend through {@link JointedLimbs}, so it only plays in a third-person render
 * (any viewer, the N-menu preview too); the first-person hand is left alone. Switched off per player in the N menu
 * ({@link SaiyanLookScreen#idlePoses}, saved and synced).
 */
public final class SaiyanIdlePose {
	/** One stance: the 16 keyframe columns (see {@link QuirkKeyframes#apply}) and the elbow flexions (radians, + = forearm forward). */
	private record Stance(float[] p, float rElbow, float lElbow, boolean breathes) {
	}

	private static final Map<SaiyanForm, Stance> STANCES = new java.util.EnumMap<>(SaiyanForm.class);

	/** Columns: right arm x y z, left arm x y z, body pitch, body yaw, right leg x y z, left leg x y z, head pitch. */
	private static Stance s(float rax, float ray, float raz, float lax, float lay, float laz, float bx, float rlx, float rlz, float llx, float llz,
			float hx, float rElbow, float lElbow, boolean breathes) {
		return new Stance(new float[] { 0f, rax, ray, raz, lax, lay, laz, bx, 0f, rlx, 0f, rlz, llx, 0f, llz, hx }, rElbow, lElbow, breathes);
	}

	static {
		// Super Saiyan: wide stance; left fist in front of the chest (upper arm forward and in, elbow bent); right arm a little out
		STANCES.put(SaiyanForm.SSJ, s(0.05f, 0f, 0.2f, -0.85f, 0.55f, 0.05f, 0f, 0f, 0.2f, 0f, -0.2f, 0f, 0f, 1.35f, true));
		// Super Saiyan 2: right fist pushed forward low by the hip; left arm down; the left foot a step forward
		STANCES.put(SaiyanForm.SSJ2, s(-0.5f, -0.15f, 0.05f, 0.1f, 0f, -0.1f, 0.04f, 0.2f, 0.08f, -0.38f, -0.05f, 0f, 0.55f, 0f, true));
		// Super Saiyan 3: right fist raised to the chin (forearm up in front of the face); left arm down; feet together; a slight hunch
		STANCES.put(SaiyanForm.SSJ3, s(-1.15f, -0.45f, 0f, 0.05f, 0f, -0.06f, 0.15f, 0f, 0f, 0f, 0f, 0.12f, 2.1f, 0f, true));
		// Super Saiyan 4: legs wide; both arms out and down about 30 degrees from the sides; chest open (arms a touch back)
		STANCES.put(SaiyanForm.SSJ4, s(0.15f, 0f, 0.52f, 0.15f, 0f, -0.52f, -0.04f, 0f, 0.32f, 0f, -0.32f, -0.04f, 0.15f, 0.15f, true));
		// God: arms crossed over the chest (forearms across, the left over the right); feet together
		STANCES.put(SaiyanForm.SSG, s(-0.45f, -0.95f, 0.1f, -0.6f, 0.95f, -0.1f, 0f, 0f, 0f, 0f, 0f, 0f, 1.85f, 1.75f, true));
		// Blue: legs apart; both arms out at shoulder height, rolled so the elbow bends the forearm up -- a flex
		Stance blue = s(0f, 1.57f, 1.45f, 0f, -1.57f, -1.45f, -0.03f, 0f, 0.22f, 0f, -0.22f, -0.03f, 1.6f, 1.6f, true);
		STANCES.put(SaiyanForm.SSB, blue);
		STANCES.put(SaiyanForm.SSB_KAIOKEN, blue);
		// Ultra Instinct -Sign-: feet together; arms slightly away from the body, hands open; calm
		STANCES.put(SaiyanForm.UI_SIGN, s(0.05f, 0f, 0.26f, 0.05f, 0f, -0.26f, 0f, 0f, 0f, 0f, 0f, 0f, 0.12f, 0.12f, true));
		// Mastered: arms relaxed a little out from the sides; perfectly still
		STANCES.put(SaiyanForm.MASTERED_UI, s(0f, 0f, 0.15f, 0f, 0f, -0.15f, 0f, 0f, 0.04f, 0f, -0.04f, 0f, 0.05f, 0.05f, false));
	}

	/** Ticks to ease fully in or out. */
	private static final float EASE = 6f;
	/** Per-player weights, by entity id: {weight 0..1, last time, form ordinal}. Client-only render state (ids, no entities). */
	private static final Map<Integer, float[]> WEIGHT = new HashMap<>();

	private SaiyanIdlePose() {
	}

	/** The form has an idle stance (for the tests and the Guidebook). */
	public static boolean hasStance(SaiyanForm form) {
		return STANCES.containsKey(form);
	}

	/**
	 * From {@link SaiyanKitPose#apply} when no move pose runs (every viewer, setupAnim TAIL). Poses the model toward this form's stance
	 * by the eased weight.
	 */
	static void apply(Player player, HumanoidModel<?> model, float t, float partial) {
		if (!JointedLimbs.inRender()) {
			return; // the first-person hand (it runs setupAnim outside a player's render): leave it alone
		}
		SaiyanForm form = SaiyanFx.form(player);
		Stance st = STANCES.get(form);
		// what cuts it at once: moving, attacking, using an item
		boolean moving = player.walkAnimation.speed(partial) > 0.06f || player.getDeltaMovement().horizontalDistanceSqr() > 0.0025;
		boolean busy = player.getAttackAnim(partial) > 0f || player.isUsingItem() || player.swinging;
		boolean can = st != null && SaiyanLookScreen.idlePoses(player) && player.onGround() && !Saiyan.isFlying(player) && !player.isPassenger()
				&& player.getPose() == Pose.STANDING && !model.crouching && !player.isInWater() && !player.isFallFlying()
				&& SaiyanForms.exhaustedTicks(player) <= 0 && !player.isSpectator();
		float w = weight(player, form, can && !moving && !busy, moving || busy, t);
		if (w <= 0.005f || st == null) {
			return;
		}
		float e = smooth(w);
		float[] p = st.p.clone();
		if (st.breathes) {
			// a slow breath: the arms lift a touch off the sides and the chest rises
			float b = Mth.sin(t * 0.11f) * 0.5f + 0.5f;
			p[3] += 0.025f * b;
			p[6] -= 0.025f * b;
			p[7] -= 0.012f * b;
			p[15] -= 0.01f * b;
		}
		QuirkKeyframes.apply(model, p, e);
		joint(JointedLimbs.RIGHT_ARM, st.rElbow * e);
		joint(JointedLimbs.LEFT_ARM, st.lElbow * e);
	}

	private static void joint(int limb, float flex) {
		if (Math.abs(flex) > 0.002f && JointedLimbs.joint(limb) == null) {
			JointedLimbs.setJoint(limb, new Quaternionf().rotationX(-flex));
		}
	}

	/**
	 * Eases the weight toward 1 while {@code can}, toward 0 otherwise; {@code cut} (moving, attacking) drops it at once. A frame missed
	 * for more than 2 ticks (a move pose ran meanwhile) or a change of form starts it again from 0.
	 */
	private static float weight(Player player, SaiyanForm form, boolean can, boolean cut, float t) {
		float[] s = WEIGHT.get(player.getId());
		if (s == null) {
			if (!can) {
				return 0f;
			}
			if (WEIGHT.size() > 64) {
				WEIGHT.clear();
			}
			s = new float[] { 0f, t, form.ordinal() };
			WEIGHT.put(player.getId(), s);
		}
		float dt = t - s[1];
		s[1] = t;
		if (dt < 0f || dt > 2f || s[2] != form.ordinal() || cut) {
			s[0] = 0f;
			dt = 0f;
		}
		s[2] = form.ordinal();
		s[0] = can ? Math.min(1f, s[0] + dt / EASE) : Math.max(0f, s[0] - dt / EASE);
		if (s[0] <= 0f && !can) {
			WEIGHT.remove(player.getId());
		}
		return s[0];
	}

	/** On disconnect. */
	public static void reset() {
		WEIGHT.clear();
	}

	private static float smooth(float x) {
		return x * x * (3f - 2f * x);
	}
}
