package com.projecthero.mod.client.saiyan.kit;

import static com.projecthero.mod.client.quirk.QuirkKeyframes.AIM;
import static com.projecthero.mod.client.quirk.QuirkKeyframes.f;

import java.util.HashMap;
import java.util.Map;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projecthero.mod.client.quirk.QuirkFirstPersonPose;
import com.projecthero.mod.client.quirk.QuirkKeyframes;
import com.projecthero.mod.client.saiyan.SaiyanFx;
import com.projecthero.mod.saiyan.SaiyanConfig;
import com.projecthero.mod.saiyan.SaiyanForms;
import com.projecthero.mod.saiyan.kit.SaiyanKit;
import com.projecthero.mod.saiyan.kit.SaiyanKitConfig;
import com.projecthero.mod.saiyan.kit.SaiyanSpiritBomb;
import com.projecthero.mod.saiyan.kit.SpiritBombState;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;

/**
 * The Saiyan's body poses: the move kit's, the Ki charge and the transformations.
 * <ul>
 *   <li><b>Third person</b> ({@code mixin.SaiyanKitPoseMixin}): keyframe tables in {@link QuirkKeyframes}' 16-column format
 *       (radians; an arm X of {@link QuirkKeyframes#AIM} points the arm along the look). Written for a right-handed Saiyan
 *       and mirrored for a left-handed one.</li>
 *   <li><b>Whole-body turns</b> ({@code mixin.SaiyanKitSpinMixin}): the spinning finisher, the back flip of Meteor
 *       Strike, the forward lean of a dash or a rush.</li>
 *   <li><b>First person</b> ({@code mixin.SaiyanKitFirstPersonMixin}): {@link QuirkFirstPersonPose}'s 13-column arm clips
 *       (degrees and blocks). v0.17.4: reworked with weight -- every strike winds up, snaps past its target, settles and
 *       recoils, with the other fist up in a guard that pulls back against it; the Kamehameha gathers, locks into the cupped
 *       hold, thrusts and fights the recoil; new clips for the Spirit Bomb, the power-up (V) and the transformation. They keep
 *       to the edges of the screen so the view stays clear.</li>
 * </ul>
 */
public final class SaiyanKitPose {
	private SaiyanKitPose() {
	}

	// guard: fists up in front of the chest
	private static final float GRX = -1.25f, GRY = -0.35f, GLX = -1.35f, GLY = 0.45f;

	// v0.17.4 first-person arm poses (pitch yaw roll x y z), declared before the clip tables that use them: vanilla's rest, the
	// off fist tucked out of sight, the guards, and the counter-pull of the guard fist while the other one strikes
	private static final float[] REST = { 0, 0, 0, 0, 0, 0 }, HIDE = { 25, 0, 0, 0, -0.3f, 0 };
	private static final float[] GUARD_M = { -10, 8, 14, 0.02f, 0.02f, 0.02f }, GUARD_O = { -12, 10, 14, 0.02f, 0.03f, 0.02f };
	private static final float[] GUARD_M_UP = { -12, 10, 16, 0.03f, 0.03f, 0f }, GUARD_O_UP = { -14, 12, 16, 0.03f, 0.04f, 0f };
	private static final float[] COUNTER_M = { -6, 6, 10, -0.02f, -0.02f, 0.07f }, COUNTER_O = { -6, 6, 10, -0.02f, -0.02f, 0.07f };
	private static final float[] COUNTER_M2 = { -8, 8, 12, -0.01f, -0.01f, 0.05f }, COUNTER_O2 = { -8, 8, 12, -0.01f, -0.01f, 0.05f };

	/** The Afterimage sidestep's lean, in ticks. */
	private static final int DASH = 5;
	/** Client-only poses, started by a form's shockwave: the roar of a transformation, and Ultra Instinct's calm one. */
	static final int ANIM_TRANSFORM = 100, ANIM_TRANSFORM_ULTRA = 101;

	private static final Map<Integer, float[][]> TP = new HashMap<>();
	private static final Map<Integer, float[][]> FP = new HashMap<>();
	private static final Map<Integer, Boolean> FP_TWO = new HashMap<>();

	static {
		// ---- third person: {tick, rArm xyz, lArm xyz, body x y, rLeg xyz, lLeg xyz, head x}
		TP.put(SaiyanKit.ANIM_JAB_R, new float[][] {
				f(0, GRX, GRY, 0, GLX, GLY, 0, 0.05f, 0, 0, 0, 0, 0, 0, 0, 0),
				f(1.5f, AIM, -0.05f, 0, -1.4f, 0.5f, 0, 0.12f, 0.35f, 0.15f, 0, 0, -0.2f, 0, 0, 0),
				f(3.5f, AIM, -0.05f, 0, -1.4f, 0.5f, 0, 0.12f, 0.3f, 0.15f, 0, 0, -0.2f, 0, 0, 0),
				f(6, GRX, GRY, 0, GLX, GLY, 0, 0.05f, 0, 0, 0, 0, 0, 0, 0, 0) });
		TP.put(SaiyanKit.ANIM_JAB_L, new float[][] {
				f(0, GRX, GRY, 0, GLX, GLY, 0, 0.05f, 0, 0, 0, 0, 0, 0, 0, 0),
				f(1.5f, -1.3f, -0.5f, 0, AIM, 0.05f, 0, 0.12f, -0.35f, -0.2f, 0, 0, 0.15f, 0, 0, 0),
				f(3.5f, -1.3f, -0.5f, 0, AIM, 0.05f, 0, 0.12f, -0.3f, -0.2f, 0, 0, 0.15f, 0, 0, 0),
				f(6, GRX, GRY, 0, GLX, GLY, 0, 0.05f, 0, 0, 0, 0, 0, 0, 0, 0) });
		// roundhouse with the right leg, arms tucked
		TP.put(SaiyanKit.ANIM_KICK, new float[][] {
				f(0, GRX, GRY, 0, GLX, GLY, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0),
				f(2, -0.9f, -0.2f, 0.3f, -0.4f, 0.2f, -0.7f, -0.15f, 0.5f, -1.0f, 0.3f, 0.8f, 0.1f, 0, 0, 0),
				f(4, -0.9f, -0.2f, 0.3f, -0.3f, 0.2f, -0.8f, -0.2f, 0.7f, -1.45f, 0.6f, 1.1f, 0.1f, 0, -0.1f, 0),
				f(8, GRX, GRY, 0, GLX, GLY, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0) });
		// left uppercut
		TP.put(SaiyanKit.ANIM_HOOK, new float[][] {
				f(0, GRX, GRY, 0, GLX, GLY, 0, 0.05f, 0, 0, 0, 0, 0, 0, 0, 0),
				f(1, -1.2f, -0.4f, 0, -0.6f, 0.1f, 0, 0.25f, -0.2f, 0, 0, 0, 0.2f, 0, 0, 0.1f),
				f(3, -1.3f, -0.45f, 0, -2.3f, 0.35f, -0.1f, -0.1f, -0.45f, -0.1f, 0, 0, 0.1f, 0, 0, -0.15f),
				f(6, GRX, GRY, 0, GLX, GLY, 0, 0.05f, 0, 0, 0, 0, 0, 0, 0, 0) });
		// the finisher: a spin (SaiyanKitSpinMixin) into a straight side kick
		TP.put(SaiyanKit.ANIM_FINISH, new float[][] {
				f(0, GRX, GRY, 0, GLX, GLY, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0),
				f(3, -0.4f, 0, 0.9f, -0.4f, 0, -0.9f, -0.1f, 0, -0.5f, 0, 0.3f, 0.2f, 0, 0, 0),
				f(6, -0.3f, 0, 1.1f, -0.6f, 0, -0.9f, -0.3f, 0, -1.6f, 0, 0.35f, 0.15f, 0, -0.1f, 0),
				f(9, -0.3f, 0, 1.1f, -0.6f, 0, -0.9f, -0.3f, 0, -1.6f, 0, 0.35f, 0.15f, 0, -0.1f, 0),
				f(12, GRX, GRY, 0, GLX, GLY, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0) });
		// Meteor Strike's first kick: a back flip (spin mixin) with the right leg driving straight up
		TP.put(SaiyanKit.ANIM_FLIP_KICK, new float[][] {
				f(0, -0.4f, 0, 0.3f, -0.4f, 0, -0.3f, 0.2f, 0, 0.3f, 0, 0, 0.3f, 0, 0, 0),
				f(2, 0.5f, 0, 0.6f, 0.5f, 0, -0.6f, -0.2f, 0, -2.7f, 0, 0.1f, -0.5f, 0, 0, 0),
				f(7, 0.6f, 0, 0.7f, 0.6f, 0, -0.7f, -0.2f, 0, -2.6f, 0, 0.1f, -0.9f, 0, 0, 0),
				f(10, -0.5f, 0, 0.5f, -0.5f, 0, -0.5f, 0, 0, -0.6f, 0, 0, -0.4f, 0, 0, 0) });
		TP.put(SaiyanKit.ANIM_WHIFF_KICK, TP.get(SaiyanKit.ANIM_FLIP_KICK));
		TP.put(SaiyanKit.ANIM_BLAST_R, new float[][] {
				f(0, -1.2f, -0.2f, 0, -1.1f, 0.3f, 0, 0.05f, 0.1f, 0, 0, 0, 0, 0, 0, 0),
				f(1, AIM, -0.1f, 0, -1.1f, 0.4f, 0, 0.08f, 0.35f, 0, 0, 0, 0, 0, 0, 0),
				f(3.5f, AIM, -0.1f, 0, -1.1f, 0.4f, 0, 0.08f, 0.3f, 0, 0, 0, 0, 0, 0, 0),
				f(6, -1.2f, -0.2f, 0, -1.1f, 0.3f, 0, 0.05f, 0.1f, 0, 0, 0, 0, 0, 0, 0) });
		TP.put(SaiyanKit.ANIM_BLAST_L, new float[][] {
				f(0, -1.1f, -0.3f, 0, -1.2f, 0.2f, 0, 0.05f, -0.1f, 0, 0, 0, 0, 0, 0, 0),
				f(1, -1.1f, -0.4f, 0, AIM, 0.1f, 0, 0.08f, -0.35f, 0, 0, 0, 0, 0, 0, 0),
				f(3.5f, -1.1f, -0.4f, 0, AIM, 0.1f, 0, 0.08f, -0.3f, 0, 0, 0, 0, 0, 0, 0),
				f(6, -1.1f, -0.3f, 0, -1.2f, 0.2f, 0, 0.05f, -0.1f, 0, 0, 0, 0, 0, 0, 0) });
		// the Kamehameha fires: both palms along the look, heels of the hands together, a wide stance
		TP.put(SaiyanKit.ANIM_KAME_FIRE, new float[][] {
				f(0, AIM, -0.28f, 0, AIM, 0.28f, 0, 0.1f, 0, -0.15f, 0, 0.3f, 0.25f, 0, -0.3f, 0),
				f(SaiyanKitConfig.BEAM_FIRE_MAX + 4, AIM, -0.28f, 0, AIM, 0.28f, 0, 0.1f, 0, -0.15f, 0, 0.3f, 0.25f, 0, -0.3f, 0) });
		// Meteor Strike: both fists high over the head, then the hammer down
		TP.put(SaiyanKit.ANIM_SMASH, new float[][] {
				f(0, -2.9f, -0.35f, 0, -2.9f, 0.35f, 0, -0.2f, 0, -0.3f, 0, 0, 0.2f, 0, 0, -0.2f),
				f(4.2f, -3.05f, -0.4f, 0, -3.05f, 0.4f, 0, -0.3f, 0, -0.4f, 0, 0, 0.3f, 0, 0, -0.2f),
				f(5.5f, -0.5f, -0.35f, 0, -0.5f, 0.35f, 0, 0.55f, 0, -0.6f, 0, 0, 0.1f, 0, 0, 0.3f),
				f(9, -0.6f, -0.3f, 0, -0.6f, 0.3f, 0, 0.45f, 0, -0.5f, 0, 0, 0.1f, 0, 0, 0.3f),
				f(13, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0) });
		// Afterimage: arms swept back, legs trailing (the lean is the spin mixin's)
		TP.put(SaiyanKit.ANIM_DASH, new float[][] {
				f(0, 0.6f, 0, 0.25f, 0.6f, 0, -0.25f, 0, 0, 0.3f, 0, 0, 0.5f, 0, 0, -0.3f),
				f(DASH + 2, 0.7f, 0, 0.3f, 0.7f, 0, -0.3f, 0, 0, 0.35f, 0, 0, 0.6f, 0, 0, -0.35f),
				f(DASH + 6, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0) });
		TP.put(SaiyanKit.ANIM_RUSH_FINISH, new float[][] {
				f(0, -1.4f, -0.2f, 0, -1.2f, 0.4f, 0, 0.2f, 0, 0, 0, 0, 0, 0, 0, 0),
				f(1.5f, AIM, 0, 0, 0.5f, 0.2f, -0.3f, 0.15f, 0.45f, 0.2f, 0, 0, -0.3f, 0, 0, 0),
				f(5, AIM, 0, 0, 0.5f, 0.2f, -0.3f, 0.15f, 0.45f, 0.2f, 0, 0, -0.3f, 0, 0, 0),
				f(9, GRX, GRY, 0, GLX, GLY, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0) });
		// Kiai Burst: crossed arms and a crouch, then flung wide, chest out, head back
		TP.put(SaiyanKit.ANIM_KIAI, new float[][] {
				fc(0, -1.2f, 0.7f, 0, -1.2f, -0.7f, 0, 0.35f, 0, -0.3f, 0, 0.2f, -0.3f, 0, -0.2f, 0.25f, 0.6f),
				fc(2, -1.3f, 0.8f, 0, -1.3f, -0.8f, 0, 0.4f, 0, -0.35f, 0, 0.25f, -0.35f, 0, -0.25f, 0.3f, 0.7f),
				fc(3.5f, -0.4f, 0, 1.6f, -0.4f, 0, -1.6f, -0.25f, 0, 0, 0, 0.35f, 0, 0, -0.35f, -0.35f, 0f),
				fc(9, -0.4f, 0, 1.5f, -0.4f, 0, -1.5f, -0.2f, 0, 0, 0, 0.3f, 0, 0, -0.3f, -0.3f, 0f),
				fc(13, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0f) });
		// v0.18.3 Ki Explosion: arms crossed tight for a beat, then both palms driven out along the look, legs braced
		TP.put(SaiyanKit.ANIM_EXPLOSION, new float[][] {
				f(0, -1.3f, 0.8f, 0, -1.3f, -0.8f, 0, 0.35f, 0, -0.25f, 0, 0.2f, -0.25f, 0, -0.2f, 0),
				f(1.5f, AIM, -0.35f, 0, AIM, 0.35f, 0, -0.1f, 0, -0.2f, 0, 0.35f, 0.2f, 0, -0.35f, 0),
				f(8, AIM, -0.35f, 0, AIM, 0.35f, 0, -0.1f, 0, -0.2f, 0, 0.35f, 0.2f, 0, -0.35f, 0),
				f(12, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0) });
		// Solar Flare: both hands flat at the forehead, fingers spread
		TP.put(SaiyanKit.ANIM_FLARE, new float[][] {
				f(0, -1.2f, 0, 0, -1.2f, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0),
				f(2, -2.55f, -0.75f, 0.2f, -2.55f, 0.75f, -0.2f, -0.15f, 0, 0.1f, 0, 0.25f, 0.1f, 0, -0.25f, -0.2f),
				f(9, -2.55f, -0.75f, 0.2f, -2.55f, 0.75f, -0.2f, -0.15f, 0, 0.1f, 0, 0.25f, 0.1f, 0, -0.25f, -0.2f),
				f(13, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0) });
		// ---- v0.18.2
		// Saiyan Rush's dash: the right fist drawn right back, the left out in front, legs trailing (the lean is the spin mixin's)
		TP.put(SaiyanKit.ANIM_RUSH, new float[][] {
				f(0, 0.5f, 0.2f, 0.3f, -1.2f, 0.3f, 0, 0.05f, -0.2f, 0.2f, 0, 0, 0.4f, 0, 0, -0.2f),
				f(1.5f, 0.95f, 0.35f, 0.35f, -1.5f, 0.45f, 0, 0.1f, -0.55f, -0.5f, 0, 0, 0.75f, 0, 0.05f, -0.45f),
				f(5, 1.0f, 0.35f, 0.35f, -1.5f, 0.45f, 0, 0.1f, -0.6f, -0.55f, 0, 0, 0.8f, 0, 0.05f, -0.45f),
				f(9, GRX, GRY, 0, GLX, GLY, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0) });
		// Super Saiyan 4's claws: the hand comes from high outside and rakes down across the body
		TP.put(SaiyanKit.ANIM_CLAW_R, new float[][] {
				fc(0, -2.3f, 0.3f, 0.75f, -0.7f, 0.2f, -0.35f, 0.1f, 0.5f, -0.35f, 0, 0.2f, 0.35f, 0, -0.2f, -0.1f, 0.35f),
				fc(1.2f, -1.45f, -0.45f, 0, -0.5f, 0.1f, -0.5f, 0.28f, -0.2f, -0.45f, 0, 0.2f, 0.4f, 0, -0.2f, -0.2f, 0.4f),
				fc(2.4f, -0.45f, -0.85f, -0.1f, -0.4f, 0, -0.6f, 0.4f, -0.6f, -0.45f, 0, 0.2f, 0.4f, 0, -0.2f, -0.3f, 0.45f),
				fc(7, -0.7f, -0.3f, 0.3f, -0.7f, 0.3f, -0.3f, 0.2f, 0, -0.3f, 0, 0.2f, 0.3f, 0, -0.2f, -0.1f, 0.3f) });
		TP.put(SaiyanKit.ANIM_CLAW_L, new float[][] {
				fc(0, -0.7f, -0.2f, 0.35f, -2.3f, -0.3f, -0.75f, 0.1f, -0.5f, 0.35f, 0, 0.2f, -0.35f, 0, -0.2f, -0.1f, 0.35f),
				fc(1.2f, -0.5f, -0.1f, 0.5f, -1.45f, 0.45f, 0, 0.28f, 0.2f, 0.4f, 0, 0.2f, -0.45f, 0, -0.2f, -0.2f, 0.4f),
				fc(2.4f, -0.4f, 0, 0.6f, -0.45f, 0.85f, 0.1f, 0.4f, 0.6f, 0.4f, 0, 0.2f, -0.45f, 0, -0.2f, -0.3f, 0.45f),
				fc(7, -0.7f, -0.3f, 0.3f, -0.7f, 0.3f, -0.3f, 0.2f, 0, 0.3f, 0, 0.2f, -0.3f, 0, -0.2f, -0.1f, 0.3f) });
		// both hands from wide overhead, crossing low in an X
		TP.put(SaiyanKit.ANIM_CLAW_FINISH, new float[][] {
				fc(0, -2.5f, 0.2f, 0.9f, -2.5f, -0.2f, -0.9f, -0.2f, 0, -0.5f, 0, 0.25f, 0.45f, 0, -0.25f, -0.2f, 0.1f),
				fc(1.6f, -2.6f, 0.2f, 1.0f, -2.6f, -0.2f, -1.0f, -0.28f, 0, -0.55f, 0, 0.25f, 0.5f, 0, -0.25f, -0.25f, 0f),
				fc(2.8f, -1.2f, -0.55f, 0, -1.2f, 0.55f, 0, 0.35f, 0, -0.65f, 0, 0.25f, 0.55f, 0, -0.25f, -0.15f, 0.4f),
				fc(4, -0.45f, -0.75f, 0, -0.45f, 0.75f, 0, 0.5f, 0, -0.65f, 0, 0.25f, 0.55f, 0, -0.25f, -0.35f, 0.5f),
				fc(8, -0.4f, -0.5f, 0.2f, -0.4f, 0.5f, -0.2f, 0.45f, 0, -0.6f, 0, 0.25f, 0.5f, 0, -0.25f, -0.3f, 0.45f),
				fc(12, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0f) });
		// Instant Transmission: two fingers to the forehead, held a moment after arriving
		TP.put(SaiyanKit.ANIM_BLINK, new float[][] {
				f(0, -1.6f, -0.3f, 0, -0.1f, 0, -0.1f, 0, 0, 0, 0, 0.05f, 0, 0, -0.05f, 0.05f),
				f(1.5f, -2.25f, -0.62f, 0, 0.1f, 0, -0.15f, 0, 0.12f, 0, 0, 0.08f, 0, 0, -0.08f, 0.12f),
				f(8, -2.25f, -0.62f, 0, 0.1f, 0, -0.15f, 0, 0.12f, 0, 0, 0.08f, 0, 0, -0.08f, 0.12f),
				f(13, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0) });
		// Earth Breaker: off the ground with the knees up and the fist climbing, the dive (held until he lands), the fist in the floor
		TP.put(SaiyanKit.ANIM_LEAP, new float[][] {
				f(0, 0.4f, 0, 0.3f, 0.4f, 0, -0.3f, 0.35f, 0, -0.6f, 0, 0.1f, -0.5f, 0, -0.1f, -0.2f),
				f(2.5f, -2.4f, 0, 0.25f, -0.6f, 0, -0.6f, -0.1f, 0.1f, 0.25f, 0, 0.05f, 0.4f, 0, -0.05f, 0.1f),
				f(7, -3.0f, 0.2f, 0.35f, -1.1f, 0.2f, -0.5f, -0.3f, 0.35f, -1.1f, 0, 0.15f, -0.5f, 0, -0.1f, 0.35f),
				f(12, -3.0f, 0.2f, 0.35f, -1.1f, 0.2f, -0.5f, -0.3f, 0.35f, -1.1f, 0, 0.15f, -0.5f, 0, -0.1f, 0.35f) });
		TP.put(SaiyanKit.ANIM_BREAKER, new float[][] {
				f(0, -3.0f, 0.2f, 0.35f, -1.1f, 0.2f, -0.5f, -0.3f, 0.35f, -1.1f, 0, 0.15f, -0.5f, 0, -0.1f, 0.2f),
				f(2, -3.3f, 0.15f, 0.3f, -1.7f, 0.15f, -0.1f, -0.1f, 0.5f, -0.5f, 0, 0.1f, 0.35f, 0, -0.1f, -0.4f),
				f(SaiyanKitConfig.BREAKER_MAX + 4, -3.3f, 0.15f, 0.3f, -1.7f, 0.15f, -0.1f, -0.1f, 0.5f, -0.5f, 0, 0.1f, 0.35f, 0, -0.1f, -0.4f) });
		TP.put(SaiyanKit.ANIM_GROUND, new float[][] {
				fc(0, -1.1f, -0.1f, 0, 0.7f, 0, -0.7f, 0.85f, -0.25f, -1.5f, 0, 0.2f, 0.65f, 0, -0.1f, -0.1f, 1f),
				fc(1.5f, -0.75f, -0.1f, 0, 0.9f, 0, -0.8f, 1.0f, -0.35f, -1.55f, 0, 0.2f, 0.75f, 0, -0.1f, -0.1f, 1f),
				fc(9, -0.75f, -0.1f, 0, 0.85f, 0, -0.75f, 0.95f, -0.3f, -1.5f, 0, 0.2f, 0.7f, 0, -0.1f, -0.35f, 1f),
				fc(15, 0, 0, 0.1f, 0, 0, -0.1f, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0f) });
		// Super Saiyan 3's Dragon Fist: coiled low, the fist right back, then a rising straight with the whole body behind it
		TP.put(SaiyanKit.ANIM_DRAGON_FIST, new float[][] {
				fc(0, 0.4f, 0.1f, 0.25f, -1.1f, 0.5f, 0, 0.25f, -0.3f, -0.4f, 0, 0.2f, 0.4f, 0, -0.2f, 0, 0.4f),
				fc(2.5f, 1.05f, 0.4f, 0.4f, -1.35f, 0.6f, 0, 0.4f, -0.75f, -0.7f, 0, 0.25f, 0.6f, 0, -0.25f, -0.1f, 0.8f),
				fc(4.2f, 1.15f, 0.4f, 0.45f, -1.4f, 0.65f, 0, 0.42f, -0.85f, -0.75f, 0, 0.25f, 0.65f, 0, -0.25f, -0.1f, 0.9f),
				fc(5.4f, AIM, 0, 0, 0.8f, 0.1f, -0.45f, 0.05f, 0.65f, -0.45f, 0, 0.1f, 0.6f, 0, -0.1f, 0, 0f),
				fc(15, AIM, 0, 0, 0.75f, 0.1f, -0.4f, 0.05f, 0.6f, -0.4f, 0, 0.1f, 0.55f, 0, -0.1f, 0, 0f),
				fc(21, GRX, GRY, 0, GLX, GLY, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0f) });
		// Ultra Instinct's answer to a dodged blow: a loose, upright snap of the back hand
		TP.put(SaiyanKit.ANIM_COUNTER, new float[][] {
				f(0, -0.5f, -0.5f, 0, 0, 0, -0.1f, -0.08f, -0.35f, 0.05f, 0, 0.06f, -0.1f, 0, -0.06f, 0),
				f(1.2f, AIM, 0.05f, 0, 0.15f, 0, -0.2f, -0.05f, 0.45f, 0.1f, 0, 0.06f, -0.2f, 0, -0.06f, 0),
				f(3.5f, AIM, 0.05f, 0, 0.15f, 0, -0.2f, -0.05f, 0.4f, 0.1f, 0, 0.06f, -0.2f, 0, -0.06f, 0),
				f(8, 0, 0, 0.08f, 0, 0, -0.08f, 0, 0, 0, 0, 0, 0, 0, 0, 0) });
		// v0.18.5: Ultra Instinct's twelve dodges are SaiyanDodgePose's
		// Power Pole: both hands up on the staff as it grows overhead, then the slam down ahead of him, held, and back
		TP.put(SaiyanKit.ANIM_POLE, new float[][] {
				f(0, -1.2f, -0.2f, 0, -1.2f, 0.2f, 0, 0, 0, 0, 0, 0.1f, 0, 0, -0.1f, 0),
				f(4, -3.0f, -0.25f, 0.1f, -3.0f, 0.25f, -0.1f, -0.15f, 0, -0.25f, 0, 0.1f, 0.2f, 0, -0.1f, -0.25f),
				f(7.5f, -3.1f, -0.25f, 0.1f, -3.1f, 0.25f, -0.1f, -0.2f, 0, -0.3f, 0, 0.1f, 0.25f, 0, -0.1f, -0.25f),
				f(9, -1.15f, -0.3f, 0, -1.15f, 0.3f, 0, 0.35f, 0, -0.55f, 0, 0.12f, 0.4f, 0, -0.12f, 0.15f),
				f(15, -1.1f, -0.3f, 0, -1.1f, 0.3f, 0, 0.32f, 0, -0.5f, 0, 0.12f, 0.35f, 0, -0.12f, 0.15f),
				f(21, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0) });
		// Dragon Throw: both hands out at arm's length round them while he spins (SaiyanKitPose#rotate), then the hurl
		TP.put(SaiyanKit.ANIM_THROW, new float[][] {
				f(0, -1.3f, -0.1f, 0, -1.3f, 0.1f, 0, 0.1f, 0, -0.2f, 0, 0.1f, 0.2f, 0, -0.1f, 0),
				f(3, -1.45f, -0.35f, 0.25f, -1.45f, 0.35f, -0.25f, -0.15f, 0, -0.1f, 0, 0.3f, 0.1f, 0, -0.3f, -0.1f),
				f(14, -1.45f, -0.4f, 0.3f, -1.45f, 0.4f, -0.3f, -0.2f, 0, -0.1f, 0, 0.35f, 0.1f, 0, -0.35f, -0.1f),
				f(15.5f, AIM, -0.1f, 0, -0.4f, 0.2f, -0.4f, 0.25f, 0.45f, 0.3f, 0, 0.15f, -0.4f, 0, -0.15f, 0),
				f(19, AIM, -0.1f, 0, -0.4f, 0.2f, -0.4f, 0.25f, 0.4f, 0.3f, 0, 0.15f, -0.4f, 0, -0.15f, 0),
				f(23, GRX, GRY, 0, GLX, GLY, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0) });
		// Blitz: gone in a streak, arms back; he arrives calm, hands low, and the hits land behind him
		TP.put(SaiyanKit.ANIM_BLITZ, new float[][] {
				f(0, 0.6f, 0, 0.25f, 0.6f, 0, -0.25f, 0.1f, 0, 0.3f, 0, 0, -0.3f, 0, 0, -0.2f),
				f(2, 0.25f, 0, 0.3f, 0.25f, 0, -0.3f, 0, 0, 0.05f, 0, 0.05f, -0.05f, 0, -0.05f, 0),
				f(10, 0.15f, 0, 0.25f, 0.15f, 0, -0.25f, 0, 0, 0, 0, 0.05f, 0, 0, -0.05f, 0.05f),
				f(16, 0, 0, 0.08f, 0, 0, -0.08f, 0, 0, 0, 0, 0, 0, 0, 0, 0) });
		// the menu's channel: the same two fingers, held for the whole two seconds
		TP.put(SaiyanKit.ANIM_TRANSMIT, new float[][] {
				f(0, -1.6f, -0.3f, 0, -0.1f, 0, -0.1f, 0, 0, 0, 0, 0.05f, 0, 0, -0.05f, 0.05f),
				f(3, -2.25f, -0.62f, 0, 0.1f, 0, -0.15f, 0, 0.12f, 0, 0, 0.08f, 0, 0, -0.08f, 0.18f),
				f(SaiyanKitConfig.TRANSMIT_CHANNEL, -2.25f, -0.62f, 0, 0.1f, 0, -0.15f, 0, 0.12f, 0, 0, 0.08f, 0, 0, -0.08f, 0.22f),
				f(SaiyanKitConfig.TRANSMIT_CHANNEL + 5, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0) });
		// a transformation: curled in on himself, shaking, then thrown open with a roar
		TP.put(ANIM_TRANSFORM, new float[][] {
				fc(0, -0.9f, -0.2f, 0.3f, -0.9f, 0.2f, -0.3f, 0.25f, 0, -0.2f, 0, 0.2f, -0.2f, 0, -0.2f, 0.2f, 0.4f),
				fc(4.5f, -1.15f, -0.45f, 0.35f, -1.15f, 0.45f, -0.35f, 0.5f, 0, -0.35f, 0, 0.28f, -0.35f, 0, -0.28f, 0.4f, 0.9f),
				fc(6, 0.35f, 0, 0.95f, 0.35f, 0, -0.95f, -0.3f, 0, 0, 0, 0.32f, 0, 0, -0.32f, -0.65f, 0f),
				fc(18, 0.3f, 0, 0.85f, 0.3f, 0, -0.85f, -0.25f, 0, 0, 0, 0.3f, 0, 0, -0.3f, -0.55f, 0f),
				fc(28, 0, 0, 0.1f, 0, 0, -0.1f, 0, 0, 0, 0, 0.05f, 0, 0, -0.05f, 0, 0f) });
		// Ultra Instinct: no roar. The head bows, the arms drift open, the eyes come up
		TP.put(ANIM_TRANSFORM_ULTRA, new float[][] {
				f(0, 0, 0, 0.1f, 0, 0, -0.1f, 0.05f, 0, 0, 0, 0.03f, 0, 0, -0.03f, 0.3f),
				f(7, -0.1f, 0, 0.2f, -0.1f, 0, -0.2f, 0.12f, 0, 0, 0, 0.05f, 0, 0, -0.05f, 0.55f),
				f(16, -0.25f, 0, 0.6f, -0.25f, 0, -0.6f, -0.06f, 0, 0.02f, 0, 0.08f, -0.02f, 0, -0.08f, -0.1f),
				f(24, -0.15f, 0, 0.4f, -0.15f, 0, -0.4f, -0.03f, 0, 0, 0, 0.06f, 0, 0, -0.06f, 0),
				f(32, 0, 0, 0.08f, 0, 0, -0.08f, 0, 0, 0, 0, 0, 0, 0, 0, 0) });

		// ---- first person (v0.17.4 rework): {tick, main pitch yaw roll x y z, off pitch yaw roll x y z}. Every strike has a
		// wind-up (the fist chambers back), a snap past the target, a settle and a recoil before it eases home; the other fist
		// sits up in a guard and pulls back as the strike goes out, so both hands carry the weight. Nothing comes nearer the
		// camera than vanilla's own hand (z stays at or below ~0.1), and the hands keep to the screen's edges between strikes.
		fp(SaiyanKit.ANIM_JAB_R, true, fr(0, REST, GUARD_O), fr(1, 12, -6, 6, -0.05f, -0.07f, 0.09f, GUARD_O_UP),
				fr(2.2f, -10, 17, -16, 0.18f, 0.11f, -0.46f, COUNTER_O), fr(3.4f, -7, 15, -12, 0.15f, 0.09f, -0.4f, COUNTER_O2),
				fr(5.5f, 4, 3, 2, 0.03f, -0.04f, -0.06f, GUARD_O), fr(8, REST, GUARD_O));
		fp(SaiyanKit.ANIM_JAB_L, true, fr(0, GUARD_M, GUARD_O), frO(1, GUARD_M_UP, 12, -6, 6, -0.05f, -0.07f, 0.09f),
				frO(2.2f, COUNTER_M, -10, 17, -16, 0.18f, 0.11f, -0.46f), frO(3.4f, COUNTER_M2, -7, 15, -12, 0.15f, 0.09f, -0.4f),
				frO(5.5f, GUARD_M, 4, 3, 2, 0.03f, -0.04f, -0.06f), fr(8, GUARD_M, GUARD_O));
		// left uppercut: the off fist dips to load, then rips up through the centre and follows through high
		fp(SaiyanKit.ANIM_HOOK, true, fr(0, GUARD_M, GUARD_O), frO(1.2f, GUARD_M_UP, 28, -6, 10, -0.04f, -0.24f, 0.04f),
				frO(2.6f, COUNTER_M, -40, 22, -14, 0.17f, 0.22f, -0.27f), frO(3.6f, COUNTER_M, -48, 24, -18, 0.16f, 0.28f, -0.22f),
				frO(6.5f, GUARD_M, -8, 8, 8, 0.02f, 0.02f, 0f), fr(8, REST, GUARD_O));
		// the kicks: the arms swing out for balance against the leg
		fp(SaiyanKit.ANIM_KICK, true, fr(0, GUARD_M, GUARD_O), fpf(2, 30, -24, -20, -0.1f, -0.2f, 0.06f, -20, -18, 22, -0.12f, 0.06f, 0.02f),
				fpf(4, 34, -30, -24, -0.14f, -0.24f, 0.08f, -24, -22, 26, -0.14f, 0.08f, 0f),
				fpf(6, 24, -20, -16, -0.08f, -0.16f, 0.05f, -16, -14, 18, -0.08f, 0.04f, 0.01f), fr(8, REST, GUARD_O));
		fp(SaiyanKit.ANIM_FINISH, true, fr(0, GUARD_M, GUARD_O), fpf(2, 10, -40, -30, -0.25f, -0.05f, 0.05f, 10, -40, -30, -0.25f, -0.05f, 0.05f),
				fpf(5, 12, -42, -32, -0.26f, -0.06f, 0.05f, 12, -42, -32, -0.26f, -0.06f, 0.05f),
				fpf(7, 30, -20, -15, -0.08f, -0.2f, 0.06f, -18, -14, 20, -0.1f, 0.05f, 0f),
				fpf(9, 28, -18, -14, -0.07f, -0.18f, 0.05f, -16, -12, 18, -0.09f, 0.04f, 0f), fr(12, REST, GUARD_O));
		float[][] flip = { fr(0, REST, HIDE), fpf(2, -50, -10, -10, -0.06f, 0.32f, 0f, -50, -10, -10, -0.06f, 0.32f, 0f),
				fpf(4, -56, -12, -12, -0.06f, 0.36f, 0f, -56, -12, -12, -0.06f, 0.36f, 0f),
				fpf(7, 22, -12, 0, -0.05f, -0.2f, 0.04f, 22, -12, 0, -0.05f, -0.2f, 0.04f), fr(10, REST, HIDE) };
		fp(SaiyanKit.ANIM_FLIP_KICK, true, flip);
		fp(SaiyanKit.ANIM_WHIFF_KICK, true, flip);
		// Afterimage: both arms swept back and down out of the way
		fp(SaiyanKit.ANIM_DASH, true, fr(0, REST, HIDE), fpf(2, 35, -14, -6, -0.08f, -0.34f, 0.1f, 35, -14, -6, -0.08f, -0.34f, 0.1f),
				fpf(DASH + 2, 38, -16, -6, -0.08f, -0.36f, 0.1f, 38, -16, -6, -0.08f, -0.36f, 0.1f),
				fr(DASH + 6, REST, HIDE));
		// Ki blasts: a palm thrust (heel of the hand first, palm turned out), a recoil that kicks the palm up, a settle
		fp(SaiyanKit.ANIM_BLAST_R, true, fr(0, REST, GUARD_O), fr(0.8f, 10, -4, 4, -0.04f, -0.05f, 0.08f, GUARD_O_UP),
				fr(2, -10, 17, -28, 0.17f, 0.09f, -0.36f, COUNTER_O), fr(2.8f, 4, 14, -24, 0.15f, 0.14f, -0.26f, COUNTER_O2),
				fr(4, -6, 15, -22, 0.15f, 0.09f, -0.31f, GUARD_O), fr(6, REST, GUARD_O));
		fp(SaiyanKit.ANIM_BLAST_L, true, fr(0, GUARD_M, GUARD_O), frO(0.8f, GUARD_M_UP, 10, -4, 4, -0.04f, -0.05f, 0.08f),
				frO(2, COUNTER_M, -10, 17, -28, 0.17f, 0.09f, -0.36f), frO(2.8f, COUNTER_M2, 4, 14, -24, 0.15f, 0.14f, -0.26f),
				frO(4, GUARD_M, -6, 15, -22, 0.15f, 0.09f, -0.31f), fr(6, GUARD_M, GUARD_O));
		// Meteor Strike: both fists climb overhead, hang at the top (anticipation), then hammer down past the target and bounce
		fp(SaiyanKit.ANIM_SMASH, true, fpf(0, -60, 18, 0, 0.12f, 0.45f, 0.08f, -60, 18, 0, 0.12f, 0.45f, 0.08f),
				fpf(3, -78, 22, 6, 0.15f, 0.62f, 0.08f, -78, 22, 6, 0.15f, 0.62f, 0.08f),
				fpf(4.4f, -80, 22, 8, 0.15f, 0.64f, 0.08f, -80, 22, 8, 0.15f, 0.64f, 0.08f),
				fpf(5.4f, 18, 26, 0, 0.25f, -0.14f, -0.22f, 18, 26, 0, 0.25f, -0.14f, -0.22f),
				fpf(6.6f, 8, 25, 0, 0.24f, -0.06f, -0.2f, 8, 25, 0, 0.24f, -0.06f, -0.2f),
				fpf(9, 12, 22, 0, 0.2f, -0.1f, -0.12f, 12, 22, 0, 0.2f, -0.1f, -0.12f), fr(13, REST, HIDE));
		// Saiyan Rush's last blow: a huge chamber, an overshooting straight, a long recoil
		fp(SaiyanKit.ANIM_RUSH_FINISH, true, fr(0, REST, GUARD_O), fr(1, 14, -8, 8, -0.06f, -0.08f, 0.1f, GUARD_O_UP),
				fr(2.2f, -10, 18, -18, 0.18f, 0.12f, -0.5f, COUNTER_O), fr(3.5f, -8, 16, -14, 0.16f, 0.1f, -0.44f, COUNTER_O2),
				fr(6, 5, 4, 0, 0.03f, -0.05f, -0.06f, GUARD_O), fr(9, REST, GUARD_O));
		// Kiai Burst: arms cross tight at the chest (trembling: firstPerson adds it), then fling wide past the edges, settle
		fp(SaiyanKit.ANIM_KIAI, true, fr(0, REST, HIDE), fpf(2, -28, 38, 20, 0.26f, 0.1f, -0.04f, -28, 38, 20, 0.26f, 0.1f, -0.04f),
				fpf(3.5f, -14, -40, 34, -0.27f, 0.06f, 0f, -14, -40, 34, -0.27f, 0.06f, 0f),
				fpf(5, -10, -33, 28, -0.23f, 0.05f, 0f, -10, -33, 28, -0.23f, 0.05f, 0f),
				fpf(9, -8, -30, 25, -0.22f, 0.04f, 0f, -8, -30, 25, -0.22f, 0.04f, 0f), fr(13, REST, HIDE));
		// v0.18.3 Ki Explosion: the Kiai's crossed arms, then both palms thrust out ahead
		fp(SaiyanKit.ANIM_EXPLOSION, true, fr(0, REST, HIDE), fpf(1.2f, -28, 38, 20, 0.26f, 0.1f, -0.04f, -28, 38, 20, 0.26f, 0.1f, -0.04f),
				fpf(2.5f, -8, 12, 0, 0.06f, 0.1f, -0.3f, -8, 12, 0, 0.06f, 0.1f, -0.3f),
				fpf(8, -6, 12, 0, 0.06f, 0.08f, -0.26f, -6, 12, 0, 0.06f, 0.08f, -0.26f), fr(12, REST, HIDE));
		// Solar Flare: a quick dip, then both hands snap up to the forehead, fingers spread
		fp(SaiyanKit.ANIM_FLARE, true, fr(0, REST, HIDE), fpf(1, 12, 10, 0, 0.02f, -0.08f, 0.02f, 12, 10, 0, 0.02f, -0.08f, 0.02f),
				fpf(2.2f, -54, 20, 4, 0.13f, 0.45f, 0.04f, -54, 20, 4, 0.13f, 0.45f, 0.04f),
				fpf(3, -50, 18, 0, 0.12f, 0.42f, 0.05f, -50, 18, 0, 0.12f, 0.42f, 0.05f),
				fpf(9, -50, 18, 0, 0.12f, 0.42f, 0.05f, -50, 18, 0, 0.12f, 0.42f, 0.05f), fr(13, REST, HIDE));
		// ---- v0.18.2
		// Saiyan Rush's dash: the off hand reaches for them, the fist cocked back out of sight
		fp(SaiyanKit.ANIM_RUSH, true, fr(0, REST, GUARD_O), fpf(1.5f, 18, -10, 10, -0.08f, -0.12f, 0.1f, -10, 15, -14, 0.1f, 0.04f, -0.2f),
				fpf(5, 20, -12, 12, -0.08f, -0.14f, 0.1f, -9, 14, -12, 0.1f, 0.03f, -0.24f), fr(9, REST, GUARD_O));
		// claws: the hand comes in from the top corner and rakes across to the other side
		fp(SaiyanKit.ANIM_CLAW_R, true, fr(0, -44, -14, 24, -0.12f, 0.34f, 0.02f, GUARD_O), fr(1.2f, -8, 22, -20, 0.2f, 0.1f, -0.34f, COUNTER_O),
				fr(2.4f, 24, 34, -40, 0.42f, -0.14f, -0.22f, COUNTER_O2), fr(7, REST, GUARD_O));
		fp(SaiyanKit.ANIM_CLAW_L, true, frO(0, GUARD_M, -44, -14, 24, -0.12f, 0.34f, 0.02f), frO(1.2f, COUNTER_M, -8, 22, -20, 0.2f, 0.1f, -0.34f),
				frO(2.4f, COUNTER_M2, 24, 34, -40, 0.42f, -0.14f, -0.22f), fr(7, GUARD_M, GUARD_O));
		fp(SaiyanKit.ANIM_CLAW_FINISH, true, fpf(0, -44, -20, 24, -0.16f, 0.34f, 0.04f, -44, -20, 24, -0.16f, 0.34f, 0.04f),
				fpf(1.6f, -52, -24, 28, -0.18f, 0.4f, 0.05f, -52, -24, 28, -0.18f, 0.4f, 0.05f),
				fpf(2.8f, -6, 24, -22, 0.24f, 0.08f, -0.36f, -6, 24, -22, 0.24f, 0.08f, -0.36f),
				fpf(4, 26, 34, -38, 0.42f, -0.16f, -0.22f, 26, 34, -38, 0.42f, -0.16f, -0.22f),
				fpf(8, 22, 28, -30, 0.34f, -0.18f, -0.14f, 22, 28, -30, 0.34f, -0.18f, -0.14f), fr(12, REST, HIDE));
		// Instant Transmission: the hand comes up to the brow at the screen's edge
		fp(SaiyanKit.ANIM_BLINK, false, fr(0, REST, HIDE), fr(1.8f, -46, 24, 10, 0.08f, 0.36f, 0.06f, HIDE), fr(8, -44, 23, 9, 0.08f, 0.35f, 0.06f, HIDE),
				fr(13, REST, HIDE));
		fp(SaiyanKit.ANIM_TRANSMIT, false, fr(0, REST, HIDE), fr(3, -46, 24, 10, 0.08f, 0.36f, 0.06f, HIDE),
				fr(SaiyanKitConfig.TRANSMIT_CHANNEL, -44, 23, 9, 0.08f, 0.35f, 0.06f, HIDE), fr(SaiyanKitConfig.TRANSMIT_CHANNEL + 5, REST, HIDE));
		// v0.18.5 Power Pole: both hands up the middle on the staff, then down ahead in the slam
		fp(SaiyanKit.ANIM_POLE, true, fr(0, REST, HIDE), fpf(4, -62, 12, 0, 0.1f, 0.48f, -0.05f, -62, 12, 0, 0.1f, 0.48f, -0.05f),
				fpf(7.5f, -66, 12, 0, 0.1f, 0.5f, -0.05f, -66, 12, 0, 0.1f, 0.5f, -0.05f),
				fpf(9, 6, 16, 0, 0.16f, -0.05f, -0.3f, 6, 16, 0, 0.16f, -0.05f, -0.3f),
				fpf(15, 4, 15, 0, 0.15f, -0.03f, -0.28f, 4, 15, 0, 0.15f, -0.03f, -0.28f), fr(21, REST, HIDE));
		// Dragon Throw: both hands out ahead gripping them through the spin, then the main hand flings
		fp(SaiyanKit.ANIM_THROW, true, fr(0, REST, HIDE), fpf(3, -14, 14, -10, 0.12f, 0.06f, -0.3f, -14, 14, -10, 0.12f, 0.06f, -0.3f),
				fpf(14, -16, 15, -12, 0.12f, 0.07f, -0.32f, -16, 15, -12, 0.12f, 0.07f, -0.32f),
				fr(15.5f, -10, 18, -18, 0.18f, 0.12f, -0.5f, HIDE), fr(19, -8, 16, -14, 0.16f, 0.1f, -0.44f, HIDE), fr(23, REST, HIDE));
		// Blitz: the arms swept back out of the way, then calm
		fp(SaiyanKit.ANIM_BLITZ, true, fr(0, REST, HIDE), fpf(1.5f, 35, -14, -6, -0.08f, -0.34f, 0.1f, 35, -14, -6, -0.08f, -0.34f, 0.1f),
				fr(9, REST, HIDE));
		fp(SaiyanKit.ANIM_LEAP, true, fpf(0, 30, -10, 0, -0.05f, -0.24f, 0.04f, 30, -10, 0, -0.05f, -0.24f, 0.04f),
				fpf(3, -60, 8, 4, 0.06f, 0.46f, 0.06f, -14, 12, 14, 0.02f, 0.04f, 0f), fpf(12, -66, 8, 6, 0.06f, 0.5f, 0.08f, -12, 14, 12, 0.04f, 0.03f, -0.04f));
		fp(SaiyanKit.ANIM_BREAKER, true, fpf(0, -66, 8, 6, 0.06f, 0.5f, 0.08f, -12, 14, 12, 0.04f, 0.03f, -0.04f),
				fpf(2, -56, 6, 4, 0.04f, 0.4f, 0.1f, 2, 16, -10, 0.14f, 0.02f, -0.3f),
				fpf(SaiyanKitConfig.BREAKER_MAX + 4, -56, 6, 4, 0.04f, 0.4f, 0.1f, 2, 16, -10, 0.14f, 0.02f, -0.3f));
		fp(SaiyanKit.ANIM_GROUND, true, fpf(0, 10, 20, 0, 0.2f, -0.02f, -0.3f, 24, -20, 14, -0.12f, -0.16f, 0.04f),
				fpf(1.2f, 36, 24, 0, 0.26f, -0.34f, -0.3f, 28, -26, 18, -0.16f, -0.18f, 0.05f),
				fpf(2.4f, 30, 23, 0, 0.25f, -0.28f, -0.28f, 24, -22, 16, -0.14f, -0.15f, 0.04f),
				fpf(9, 32, 22, 0, 0.24f, -0.3f, -0.26f, 22, -18, 14, -0.1f, -0.14f, 0.03f), fr(15, REST, HIDE));
		fp(SaiyanKit.ANIM_DRAGON_FIST, true, fr(0, REST, GUARD_O), fpf(2.5f, 22, -14, 14, -0.1f, -0.16f, 0.1f, -12, 16, 10, 0.06f, 0.04f, -0.12f),
				fpf(4.4f, 26, -16, 16, -0.12f, -0.2f, 0.1f, -14, 18, 10, 0.08f, 0.05f, -0.16f),
				fr(5.6f, -12, 19, -20, 0.2f, 0.14f, -0.54f, COUNTER_O), fr(7.5f, -9, 17, -16, 0.18f, 0.11f, -0.46f, COUNTER_O2),
				fr(15, -8, 16, -15, 0.17f, 0.1f, -0.44f, COUNTER_O2), fr(21, REST, GUARD_O));
		fp(SaiyanKit.ANIM_COUNTER, false, fr(0, 8, 30, -10, 0.2f, -0.06f, -0.04f, HIDE), fr(1.2f, -12, 10, -34, 0.1f, 0.1f, -0.44f, HIDE),
				fr(3, -8, 8, -28, 0.08f, 0.07f, -0.36f, HIDE), fr(8, REST, HIDE));
	}

	/** A frame from two 6-value arm poses. */
	private static float[] fr(float tick, float[] m, float[] o) {
		return fpf(tick, m[0], m[1], m[2], m[3], m[4], m[5], o[0], o[1], o[2], o[3], o[4], o[5]);
	}

	/** A frame: the main arm spelled out, the off arm from a pose. */
	private static float[] fr(float tick, float mp, float my, float mr, float mx, float mY, float mz, float[] o) {
		return fpf(tick, mp, my, mr, mx, mY, mz, o[0], o[1], o[2], o[3], o[4], o[5]);
	}

	/** A frame: the main arm from a pose, the off arm spelled out. */
	private static float[] frO(float tick, float[] m, float op, float oy, float or, float ox, float oY, float oz) {
		return fpf(tick, m[0], m[1], m[2], m[3], m[4], m[5], op, oy, or, ox, oY, oz);
	}

	private static float[] fc(float tick, float rax, float ray, float raz, float lax, float lay, float laz, float bx, float by, float rlx, float rly,
			float rlz, float llx, float lly, float llz, float hx, float crouch) {
		return QuirkKeyframes.fc(tick, rax, ray, raz, lax, lay, laz, bx, by, rlx, rly, rlz, llx, lly, llz, hx, crouch);
	}

	private static float[] fpf(float tick, float mp, float my, float mr, float mx, float mY, float mz, float op, float oy, float or, float ox, float oY,
			float oz) {
		return new float[] { tick, mp, my, mr, mx, mY, mz, op, oy, or, ox, oY, oz };
	}

	private static void fp(int id, boolean two, float[]... frames) {
		FP.put(id, frames);
		FP_TWO.put(id, two);
	}

	// ---------------------------------------------------------------- third person

	/** From {@code HumanoidModel.setupAnim}'s tail (every viewer). */
	public static void apply(Player player, HumanoidModel<?> model) {
		if (player.level() == null) {
			return;
		}
		float partial = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
		boolean left = player.getMainArm() == HumanoidArm.LEFT;
		float aimX = -Mth.HALF_PI + model.head.xRot, aimY = model.head.yRot;
		float t = player.tickCount + partial;
		// held poses: the Kamehameha's charge (side-on, cupped hands at the hip) and its fire (v0.18.3 rework)
		if (kame(player, model, t, partial, left)) {
			return;
		}
		float[] a = SaiyanKitClient.anim(player, partial);
		if (a != null && SaiyanDodgePose.apply(model, (int) a[0], a[1], t)) {
			return; // v0.18.5: an Ultra Instinct dodge
		}
		if (a == null || done((int) a[0], a[1])) {
			powerUpStance(player, model, t, partial, left);
			return;
		}
		int id = (int) a[0];
		float age = a[1];
		if (id == SaiyanKit.ANIM_FLURRY) {
			flurry(model, age, aimX, left);
			return;
		}
		float[][] frames = TP.get(id);
		if (frames == null) {
			return;
		}
		float[] p = QuirkKeyframes.sample(frames, age, aimX, aimY);
		if (p == null) {
			return;
		}
		if (id == ANIM_TRANSFORM) {
			// shaking while curled in, and again, harder, through the roar
			float sh = age < 5.5f ? 0.05f * smooth01(age / 3f) : 0.04f * Mth.clamp((20f - age) / 8f, 0f, 1f);
			p[1] += sh * Mth.sin(t * 5.1f);
			p[4] += sh * Mth.sin(t * 5.7f + 1f);
			p[15] += sh * 0.6f * Mth.sin(t * 6.3f);
		}
		put(model, p, QuirkKeyframes.weight(age, QuirkKeyframes.length(frames)), left);
	}

	// ---------------------------------------------------------------- the Kamehameha, third person (v0.18.3)

	/** The ball's place at the hip, in the torso's frame from the neck (px, +y down, -z forward), right-handed. */
	private static final float KAME_HX = -3.4f, KAME_HY = 9.6f, KAME_HZ = -3.9f;
	/** v0.18.7: the Galick Gun's ball: drawn back at the main side, chest high, behind the shoulder line; Final Flash's: in front of the chest. */
	private static final float GALICK_HX = -5.4f, GALICK_HY = 5.2f, GALICK_HZ = 1.6f, FLASH_HX = 0f, FLASH_HY = 3.6f, FLASH_HZ = -8.6f;
	/** Where the hands start the gather: together in front of the chest. */
	private static final float KAME_GX = -0.6f, KAME_GY = 6.0f, KAME_GZ = -7.2f;
	/** The torso's turn while charging (radians, + = the main shoulder back). */
	private static final float KAME_TWIST = 0.82f;
	/** v0.18.3: walking mid-charge, how far each foot swings fore and aft (px) and how high the swinging one lifts (px). */
	private static final float KAME_STEP = 2.6f, KAME_STEP_LIFT = 1.8f;

	/**
	 * v0.18.3 (user: "making the animation for charging the kamehama look better", then "make the limbs bend please"): the
	 * Kamehameha for every viewer, with real elbows and knees ({@link com.projecthero.mod.client.render.JointedLimbs}). Charging:
	 * he drops into a deep, wide stance side-on (off foot forward with its knee bent hard, main leg stretched back), the torso
	 * twisted and leaning over the hands; the hands gather in front of the chest and sweep back to the main hip, where they lock
	 * cupped round the growing ball (the main hand under it, the off hand over it, both forearms folded). The body trembles
	 * harder as it fills. Firing: the torso snaps square (a small overshoot) and both arms drive straight out along the look,
	 * wrists together, the front knee still bent. In the air the legs hang (one knee drawn up). Every limb is a two-bone chain
	 * solved in model space ({@link com.projecthero.mod.client.spider.SpiderPerch#solve}) from where the hips and shoulders are
	 * this frame, so the hands always meet at the ball and the feet stay planted (the pose sets every pivot it moves itself,
	 * after the frame's reset, so nothing detaches).
	 */
	private static boolean kame(Player player, HumanoidModel<?> model, float t, float partial, boolean left) {
		boolean charging = SaiyanKitClient.beamCharging(player);
		if (!charging && !SaiyanKitClient.beamFiring(player)) {
			return false;
		}
		if (com.projecthero.mod.client.wolverine.WolverineClawPose.inFirstPersonHand) {
			return true; // the bare first-person hand has its own clip
		}
		float s = left ? -1f : 1f;
		// v0.18.7 Vegeta path: 1 = the Galick Gun (both hands drawn back at the main side, chest high, more side-on); 2 = Final Flash (square
		// on, both arms spread wide, then the palms slam together forward: the same thrust as the others)
		int style = SaiyanKitClient.beamStyle(player);
		float age = SaiyanKitClient.beamAge(player, partial);
		float c = SaiyanKitClient.beamCharge(player, partial);
		float fa = charging ? 0f : SaiyanKitClient.beamFireAge(player, partial);
		int ft = SaiyanKitClient.beamFireTicks(player);
		// weight: in over 3 ticks of the charge, out over the beam's last 5
		float w = charging ? smooth01(age / 3f) : Mth.clamp((ft + 4f - fa) / 5f, 0f, 1f);
		if (w <= 0.002f) {
			return true;
		}
		boolean ground = player.onGround() && !com.projecthero.mod.saiyan.Saiyan.isFlying(player);
		float gw = kameGround(player, ground, t);
		// 0 = the charge's cupped hold, 1 = the fire's thrust (with overshoot)
		float fire = charging ? 0f : backOut(Mth.clamp(fa / 3f, 0f, 1f));
		float fk = Mth.clamp(fire, 0f, 1.15f);
		float lock = charging ? backOut(Mth.clamp((age - 1.5f) / 6f, 0f, 1f)) : 1f;
		float shake = charging ? 0.25f + 0.9f * c : fa < ft ? 0.6f * (1f - 0.5f * Mth.clamp(fa / ft, 0f, 1f)) : 0f;
		float j1 = Mth.sin(t * 3.7f), j2 = Mth.sin(t * 5.3f + 1.1f), j3 = Mth.sin(t * 4.4f + 2.3f);
		// everything below is worked out for a right-handed Saiyan and mirrored at the end for a left-handed one
		float headYaw = s * model.head.yRot, headPitch = model.head.xRot;

		// walking while charging (30% speed on the ground): how much, and where in the stride (vanilla's walk cycle)
		float walk = charging ? gw * Mth.clamp(player.walkAnimation.speed(partial) / 0.18f, 0f, 1f) : 0f;
		float walkPhase = player.walkAnimation.position(partial) * 0.6662f * 1.6f;

		// ---- hips: dropped into the stance (deeper as it fills), turned partway with the torso; a little higher while stepping
		float drop = gw * Mth.lerp(fk, 4.6f + 1.4f * c * Mth.clamp(lock, 0f, 1f), 3.8f) * (1f - 0.35f * walk) + 0.15f * shake * j2 * gw
				- 0.5f * walk * Math.abs(Mth.cos(walkPhase));
		org.joml.Vector3f hip = new org.joml.Vector3f(0f, 12f + drop, 0.6f * gw);
		float twistMax = style == 2 ? 0.06f : style == 1 ? KAME_TWIST * 1.12f : KAME_TWIST;
		float twist = Mth.lerp(fk, twistMax * Mth.lerp(Mth.clamp(lock, 0f, 1f), 0.35f, 1f), -0.08f) + 0.025f * shake * j2;
		float lean = Mth.lerp(fk, 0.3f + 0.06f * c, 0.22f) * Mth.lerp(gw, 0.6f, 1f) + 0.012f * shake * j1;
		if (!charging && fa > 2f && fa < ft) {
			lean -= 0.07f * smooth01((fa - 2f) / 3f); // rocked back by the push
		}
		org.joml.Matrix3f torso = new org.joml.Matrix3f().rotationZYX(0f, twist, lean);
		org.joml.Vector3f neck = torso.transform(new org.joml.Vector3f(0f, -12f, 0f)).add(hip);

		// ---- legs: hip -> knee (6 px) -> sole (6 px)
		org.joml.Matrix3f hips = new org.joml.Matrix3f().rotationY(0.55f * twist);
		float ground24 = 24f;
		for (int side = -1; side <= 1; side += 2) {
			boolean front = side > 0; // the off (left, for a right-hander) leg leads
			org.joml.Vector3f p = hips.transform(new org.joml.Vector3f(side * 1.9f, 0f, 0f)).add(hip);
			org.joml.Vector3f footG = front ? new org.joml.Vector3f(3.6f, ground24, -7.0f) : new org.joml.Vector3f(-4.6f, ground24, 7.9f);
			float lift = 0f;
			if (walk > 0.01f) {
				// v0.18.3: walking mid-charge the stance narrows and the feet step (out of phase, the swinging foot lifted) instead of sliding
				footG.lerp(front ? new org.joml.Vector3f(2.6f, ground24, -3.6f) : new org.joml.Vector3f(-3.2f, ground24, 4.2f), walk);
				float sw = Mth.sin(walkPhase), cw = Mth.cos(walkPhase);
				footG.z += (front ? -sw : sw) * KAME_STEP * walk;
				lift = Math.max(0f, front ? cw : -cw) * KAME_STEP_LIFT * walk * gw;
			}
			org.joml.Vector3f footA = front ? new org.joml.Vector3f(p.x, p.y + 7.4f, p.z - 2.8f) : new org.joml.Vector3f(p.x, p.y + 10.9f, p.z + 2.2f);
			org.joml.Vector3f foot = new org.joml.Vector3f(footA).lerp(footG, gw);
			org.joml.Vector3f pole = (front ? new org.joml.Vector3f(0.45f, -0.1f, -1f) : new org.joml.Vector3f(-0.25f, 0.2f, -1f)).normalize();
			org.joml.Vector3f toe = (front ? new org.joml.Vector3f(0.3f, 0f, -1f) : new org.joml.Vector3f(-0.75f, 0f, -0.66f)).normalize();
			com.projecthero.mod.client.spider.SpiderPerch.Chain ch = com.projecthero.mod.client.spider.SpiderPerch.solve(p, foot, 6f, 6f, pole, toe, false);
			if (gw > 0.01f) {
				// lift the sole by however far the tilted box's lowest corner sinks below the ground
				foot.y -= (ch.lowestCorner(foot, 2f) - ground24) * gw;
				foot.y -= lift;
				ch = com.projecthero.mod.client.spider.SpiderPerch.solve(p, foot, 6f, 6f, pole, toe, false);
			}
			limb(model, side < 0 ? com.projecthero.mod.client.render.JointedLimbs.RIGHT_LEG : com.projecthero.mod.client.render.JointedLimbs.LEFT_LEG, p, ch, w, s);
		}

		// ---- torso and head
		place(model.body, neck, torso, w, s);
		model.head.x = Mth.lerp(w, model.head.x, s * neck.x);
		model.head.y = Mth.lerp(w, model.head.y, neck.y);
		model.head.z = Mth.lerp(w, model.head.z, neck.z);
		model.hat.copyFrom(model.head);

		// ---- the ball: gathered in front of the chest, swept back to the main hip, trembling
		float k = charging ? Mth.clamp(lock, 0f, 1.15f) : 1f;
		float hx = style == 1 ? GALICK_HX : style == 2 ? FLASH_HX : KAME_HX, hy = style == 1 ? GALICK_HY : style == 2 ? FLASH_HY : KAME_HY,
				hz = style == 1 ? GALICK_HZ : style == 2 ? FLASH_HZ : KAME_HZ;
		org.joml.Vector3f bt = new org.joml.Vector3f(Mth.lerp(k, KAME_GX, hx), Mth.lerp(k, KAME_GY, hy), Mth.lerp(k, KAME_GZ, hz));
		bt.z += charging ? 0.7f * c : 0f;
		bt.x += 0.2f * shake * j1;
		bt.y += 0.2f * shake * j3;
		org.joml.Vector3f ball = torso.transform(new org.joml.Vector3f(bt)).add(neck);
		if (KAME_BALL.size() > 64) {
			KAME_BALL.clear();
		}
		KAME_BALL.put(player.getId(), new float[] { s * ball.x, ball.y, ball.z, t });

		// ---- arms: shoulder -> elbow (4 px; the pivot sits 2 px down the 12 px arm) -> hand end (6 px)
		boolean slim = player instanceof net.minecraft.client.player.AbstractClientPlayer acp
				&& acp.getSkin().model() == net.minecraft.client.resources.PlayerSkin.Model.SLIM;
		org.joml.Vector3f tx = torso.getColumn(0, new org.joml.Vector3f());
		org.joml.Vector3f look = new org.joml.Matrix3f().rotationZYX(0f, headYaw, headPitch + 0.03f * shake * j3).transform(new org.joml.Vector3f(0f, 0f, -1f));
		org.joml.Vector3f chest = torso.transform(new org.joml.Vector3f(0f, 3.2f, 0f)).add(neck);
		org.joml.Vector3f palms = new org.joml.Vector3f(look).mul(9.8f).add(chest);
		for (int side = -1; side <= 1; side += 2) {
			boolean main = side < 0;
			org.joml.Vector3f sh = torso.transform(new org.joml.Vector3f(side * 5f, 2f, 0f)).add(neck);
			// charge: the main hand under the ball, the off hand over it, palms in; fire: both straight out, wrists together
			org.joml.Vector3f cup;
			if (style == 2) {
				// Final Flash: arms flung wide to the sides, palms out, a little forward and level with the shoulders
				org.joml.Vector3f wide = torso.transform(new org.joml.Vector3f(side * 9.2f, 0.8f + 0.3f * shake * j3, -2.6f)).add(sh);
				cup = new org.joml.Vector3f(torso.transform(new org.joml.Vector3f(side * 2.4f, 1.0f, -6.5f)).add(sh)).lerp(wide, Mth.clamp(k, 0f, 1f));
			} else if (style == 1) {
				// Galick Gun: the palms either side of the ball along the look, main hand behind it, off hand in front, at the main side
				cup = torso.transform(main ? new org.joml.Vector3f(-0.5f, 0.6f, 1.5f) : new org.joml.Vector3f(0.6f, -0.5f, -1.3f)).add(ball);
			} else {
				cup = torso.transform(main ? new org.joml.Vector3f(-0.3f, 2.8f, 0.7f) : new org.joml.Vector3f(0.5f, -2.8f, -0.5f)).add(ball);
			}
			org.joml.Vector3f thrust = new org.joml.Vector3f(tx).mul(side * 0.9f).add(palms);
			org.joml.Vector3f hand = cup.lerp(thrust, Mth.clamp(fk, 0f, 1f));
			org.joml.Vector3f poleC = style == 2 ? torso.transform(new org.joml.Vector3f(side * 0.2f, 1f, 0.7f))
					: torso.transform(main ? new org.joml.Vector3f(-0.7f, -0.2f, 1f) : new org.joml.Vector3f(0.9f, 0.5f, -0.25f));
			org.joml.Vector3f poleF = new org.joml.Vector3f(side * 0.6f, 1f, 0.2f);
			org.joml.Vector3f pole = poleC.lerp(poleF, Mth.clamp(fk, 0f, 1f)).normalize();
			com.projecthero.mod.client.spider.SpiderPerch.Chain ch = com.projecthero.mod.client.spider.SpiderPerch.solve(sh, hand, 4f, 6f, pole, null, true);
			// the arm box's centre line is outboard of its pivot (1 px wide, 0.5 slim): aim the pivot line that far inboard
			float cx = side * (slim ? 0.5f : 1f);
			org.joml.Vector3f fix = ch.upper().transform(new org.joml.Vector3f(cx, 0f, 0f));
			ch = com.projecthero.mod.client.spider.SpiderPerch.solve(sh, new org.joml.Vector3f(hand).sub(fix), 4f, 6f, pole, null, true);
			limb(model, main ? com.projecthero.mod.client.render.JointedLimbs.RIGHT_ARM : com.projecthero.mod.client.render.JointedLimbs.LEFT_ARM, sh, ch, w, s);
		}
		return true;
	}

	/** Places a solved limb (worked out right-handed) on the model, mirrored for a left-hander, and bends its elbow / knee. */
	private static void limb(HumanoidModel<?> model, int limb, org.joml.Vector3f pivot, com.projecthero.mod.client.spider.SpiderPerch.Chain ch, float w, float s) {
		int real = s > 0 ? limb : limb ^ 1; // mirrored: right <-> left
		net.minecraft.client.model.geom.ModelPart part = switch (real) {
			case com.projecthero.mod.client.render.JointedLimbs.RIGHT_ARM -> model.rightArm;
			case com.projecthero.mod.client.render.JointedLimbs.LEFT_ARM -> model.leftArm;
			case com.projecthero.mod.client.render.JointedLimbs.RIGHT_LEG -> model.rightLeg;
			default -> model.leftLeg;
		};
		place(part, pivot, ch.upper(), w, s);
		org.joml.Quaternionf q = ch.joint(w);
		if (s < 0) {
			q.set(q.x, -q.y, -q.z, q.w);
		}
		com.projecthero.mod.client.render.JointedLimbs.setJoint(real, q);
	}

	/** {@link com.projecthero.mod.client.spider.SpiderPerch#place}, mirrored in x for a left-hander. */
	private static void place(net.minecraft.client.model.geom.ModelPart part, org.joml.Vector3f pivot, org.joml.Matrix3f r, float w, float s) {
		if (s > 0) {
			com.projecthero.mod.client.spider.SpiderPerch.place(part, w, pivot, r);
			return;
		}
		org.joml.Matrix3f m = new org.joml.Matrix3f().scaling(-1f, 1f, 1f);
		org.joml.Matrix3f mr = new org.joml.Matrix3f(m).mul(r).mul(m);
		com.projecthero.mod.client.spider.SpiderPerch.place(part, w, new org.joml.Vector3f(-pivot.x, pivot.y, pivot.z), mr);
	}

	/** Eases how grounded the stance is, per player, so a take-off or a landing mid-charge doesn't snap the legs. */
	private static float kameGround(Player player, boolean ground, float t) {
		float[] g = KAME_GROUND.get(player.getId());
		if (g == null) {
			if (KAME_GROUND.size() > 64) {
				KAME_GROUND.clear();
			}
			g = new float[] { ground ? 1f : 0f, t };
			KAME_GROUND.put(player.getId(), g);
		}
		float dt = t - g[1];
		g[1] = t;
		if (dt < 0f || dt > 10f) {
			dt = 0f;
		}
		g[0] = ground ? Math.min(1f, g[0] + dt / 5f) : Math.max(0f, g[0] - dt / 5f);
		return smooth01(g[0]);
	}

	/** Per-player stance groundedness for the Kamehameha, by entity id: {0..1, last time}. Client-only render state (ids, no entities). */
	private static final Map<Integer, float[]> KAME_GROUND = new HashMap<>();

	/** Per-player ball positions this frame, by entity id: {model x, y, z (px), time}. Client-only render state (ids, no entities). */
	private static final Map<Integer, float[]> KAME_BALL = new HashMap<>();

	/**
	 * Where the Kamehameha's ball was drawn between this player's hands on the last frame their body was posed (model space, px, +y down,
	 * -z forward, mirrored for a left-hander already), or null if not posed lately (first person, out of view).
	 */
	static float[] kameBall(Player player, float t) {
		float[] b = KAME_BALL.get(player.getId());
		return b == null || Math.abs(t - b[3]) > 2f ? null : b;
	}

	/** The pose has run out (its map entry stays a while longer). */
	private static boolean done(int id, float age) {
		float[][] frames = TP.get(id);
		return id != SaiyanKit.ANIM_FLURRY && (frames == null || age > QuirkKeyframes.length(frames)) || id == SaiyanKit.ANIM_FLURRY && age > FLURRY + 2;
	}

	/**
	 * Charging Ki (V), for every viewer: feet planted wide, knees bent, fists clenched low, straining (the original pose). v0.18.2 (user: "go
	 * back to the old charge pose just don't make it keep repeating and looping"): the head-back surge plays ONCE as the power-up begins
	 * ({@link SaiyanKitClient#chargeAge}), then the pose holds with only its strain tremble for as long as V is held. Letting go eases out.
	 */
	private static void powerUpStance(Player player, HumanoidModel<?> model, float t, float partial, boolean left) {
		float k = SaiyanKitClient.chargeStance(player, partial);
		if (k <= 0.01f) {
			spent(player, model, t, partial, left);
			return;
		}
		float surge = chargeSurge(SaiyanKitClient.chargeAge(player, partial));
		float sh = (0.018f + 0.03f * surge) * Mth.sin(t * 4.3f), sh2 = (0.018f + 0.03f * surge) * Mth.sin(t * 4.7f + 2f);
		float out = 0.5f + 0.18f * surge;
		float[] p = fc(0, -0.5f + sh, -0.25f, out, -0.5f + sh2, 0.25f, -out, 0.16f - 0.24f * surge, sh * 0.5f, -0.22f, 0, 0.3f, -0.22f, 0, -0.3f,
				0.18f - 0.6f * surge, player.onGround() ? 0.55f - 0.3f * surge : 0f);
		put(model, p, k, left);
	}

	/** The one surge at the start of a power-up: up over 6 ticks, back down by tick 16, then 0 for the rest of the hold. */
	static float chargeSurge(float age) {
		if (age <= 0f || age >= 16f) {
			return 0f;
		}
		return age < 6f ? smooth01(age / 6f) : 1f - smooth01((age - 6f) / 10f);
	}

	/**
	 * Exhausted (v0.18.3 rework; user: "the exhausted animation detaches the arms"): doubled over with both hands braced on the knees, the
	 * shoulders heaving with each breath, head hung, a slight sway; walking blends into a slow, bent trudge.
	 * <p>Why the old one came apart: {@code SaiyanKitPoseMixin} sat before {@code HumanoidModelMixin} in the client mixin list, so its
	 * {@code setupAnim} TAIL ran first and {@code HumanoidModelMixin#projecthero$resetTorsoZ} ran after it, putting {@code body.z} and
	 * {@code head.z} back to 0 -- undoing the half of {@link com.projecthero.mod.client.HipBend} that carries the neck forward while the
	 * shoulders kept their forward shift. The torso swung back over the legs and the arms hung in the air in front of it. The mixin now
	 * comes after it. The pose also added the sneak offsets on top of the hip bend (legs pushed 4 px back under pinned hips) and fixed arm
	 * angles that ignored where the shoulders had gone; and vanilla's first-person hand runs {@code setupAnim} and resets only the arm's
	 * xRot, so a moved shoulder pivot would float the bare hand. Now: no sneak offsets, the arms are aimed every frame from wherever
	 * the shoulder is to a point on the front of the thigh (the breathing moves the shoulders, never the hands), and the first-person
	 * hand is left alone.
	 * <p>The weight eases per player ({@link #SPENT}): in over ~0.7 s, out over ~0.6 s, and the same for jumps, swings and walking, so it
	 * never snaps.
	 */
	private static void spent(Player player, HumanoidModel<?> model, float t, float partial, boolean left) {
		if (com.projecthero.mod.client.wolverine.WolverineClawPose.inFirstPersonHand) {
			return;
		}
		int ticks = SaiyanForms.exhaustedTicks(player);
		boolean can = ticks > 0 && !player.isPassenger() && player.getPose() == net.minecraft.world.entity.Pose.STANDING && !model.crouching
				&& !player.isFallFlying() && !player.isInWater();
		float target = can ? smooth01(ticks / 12f) * (player.onGround() ? 1f : 0.35f) : 0f;
		float w = smooth01(spentWeight(player, target, t)) * (1f - Mth.clamp(player.getAttackAnim(partial) * 3f, 0f, 1f));
		if (w <= 0.005f) {
			return;
		}
		// 0 standing .. 1 walking (vanilla's walk speed is already smoothed)
		float m = smooth01(Mth.clamp(player.walkAnimation.speed(partial) * 2.5f, 0f, 1f));
		// heavy panting, a quick inhale and a slower exhale; it calms a little as the 15 s wear on
		float ph = t * 0.36f;
		float b = Mth.sin(ph + 0.45f * Mth.sin(ph)) * (0.65f + 0.35f * ticks / (float) SaiyanConfig.EXHAUSTED);
		float side = left ? -1f : 1f;

		// the legs: standing, the feet a little forward and apart (hips sat back over them); walking keeps vanilla's stride, shortened
		float stride = Mth.lerp(w * m, 1f, 0.7f);
		model.rightLeg.xRot *= stride;
		model.leftLeg.xRot *= stride;
		float wb = w * (1f - m);
		model.rightLeg.xRot = Mth.lerp(wb, model.rightLeg.xRot, -0.3f);
		model.leftLeg.xRot = Mth.lerp(wb, model.leftLeg.xRot, -0.3f);
		model.rightLeg.yRot = Mth.lerp(wb, model.rightLeg.yRot, 0.1f);
		model.leftLeg.yRot = Mth.lerp(wb, model.leftLeg.yRot, -0.1f);
		model.rightLeg.zRot = Mth.lerp(wb, model.rightLeg.zRot, 0.07f);
		model.leftLeg.zRot = Mth.lerp(wb, model.leftLeg.zRot, -0.07f);

		// the torso, bent about the hips: doubled over standing, a tired stoop walking; it lifts on each inhale
		float pitch = Mth.lerp(m, 1.0f - 0.06f * b, 0.38f - 0.04f * b);
		com.projecthero.mod.client.HipBend.pitch(model, w, pitch);
		// the legs' forward tilt lifts the feet a little: everything comes down to meet the ground
		float drop = 0.6f * wb;
		model.body.y += drop;
		model.head.y += drop;
		model.rightArm.y += drop;
		model.leftArm.y += drop;
		model.rightLeg.y += drop;
		model.leftLeg.y += drop;
		// the shoulders shrug up with the breath
		float shrug = -0.45f * b * w;
		model.rightArm.y += shrug;
		model.leftArm.y += shrug;

		// the head hangs, and comes up a touch on the inhale
		model.head.xRot += w * (Mth.lerp(m, 0.3f, 0.22f) - 0.08f * b);
		model.hat.copyFrom(model.head);

		// the arms: standing, each hand braced on the front of its thigh just above the knee, aimed from wherever the shoulder is now;
		// walking, hanging forward and swinging loosely
		boolean slim = player instanceof net.minecraft.client.player.AbstractClientPlayer acp && acp.getSkin().model() == net.minecraft.client.resources.PlayerSkin.Model.SLIM;
		brace(model.rightArm, model.rightLeg, wb, 1f, slim, m, w, 0.02f * side);
		brace(model.leftArm, model.leftLeg, wb, -1f, slim, m, w, -0.02f * side);
	}

	/** Eases the Exhausted weight toward {@code target} (per player, by entity id): up 1/14 a tick, down 1/10. */
	private static float spentWeight(Player player, float target, float t) {
		float[] s = SPENT.get(player.getId());
		if (s == null) {
			if (target <= 0f) {
				return 0f;
			}
			if (SPENT.size() > 64) {
				SPENT.clear();
			}
			s = new float[] { 0f, t };
			SPENT.put(player.getId(), s);
		}
		float dt = t - s[1];
		s[1] = t;
		if (dt < 0f || dt > 10f) {
			dt = 0f;
		}
		s[0] = target > s[0] ? Math.min(target, s[0] + dt / 14f) : Math.max(target, s[0] - dt / 10f);
		if (s[0] <= 0f && target <= 0f) {
			SPENT.remove(player.getId());
		}
		return s[0];
	}

	/** Per-player Exhausted weights, by entity id: {weight 0..1, last time}. Client-only render state (ids, no entities). */
	private static final Map<Integer, float[]> SPENT = new HashMap<>();

	/**
	 * One arm of the Exhausted pose. Standing (weight {@code wb}) it is aimed so the hand lands on the front of the thigh (its outer half) 3.8 px down
	 * the leg, wherever the bent torso and the breath have put the shoulder; walking ({@code m}) it hangs a little forward with vanilla's
	 * swing damped. {@code s} is 1 for the right arm, -1 for the left.
	 */
	private static void brace(net.minecraft.client.model.geom.ModelPart arm, net.minecraft.client.model.geom.ModelPart leg, float wb, float s,
			boolean slim, float m, float w, float twist) {
		// walking: a loose, damped swing
		float wt = w * m;
		arm.xRot = Mth.lerp(wt, arm.xRot, arm.xRot * 0.45f - 0.15f);
		arm.yRot = Mth.lerp(wt, arm.yRot, 0f);
		arm.zRot = Mth.lerp(wt, arm.zRot, 0.06f * s);
		if (wb <= 0.001f) {
			return;
		}
		// the point on the leg, in model space (ModelPart rotates Z, then Y, then X)
		float[] k = rotZYX(-0.9f * s, 3.8f, -2.3f, leg.xRot, leg.yRot, leg.zRot);
		float dx = leg.x + k[0] - arm.x, dy = leg.y + k[1] - arm.y, dz = leg.z + k[2] - arm.z;
		float len = Mth.sqrt(dx * dx + dy * dy + dz * dz);
		// the hand's end in the arm's own frame: the arm's middle is 1 px (wide) or 0.5 px (slim) out from the pivot, 10 px down
		float hx = -s * (slim ? 0.5f : 1.0f), hy = 10f;
		float a = (float) Math.asin(Mth.clamp(dz / Math.max(len, 1e-3f) * Mth.sqrt(hx * hx + hy * hy) / hy, -1f, 1f));
		float c = (float) (Mth.atan2(dy, dx) - Mth.atan2(hy * Mth.cos(a), hx));
		arm.xRot = Mth.lerp(wb, arm.xRot, a);
		arm.yRot = Mth.lerp(wb, arm.yRot, twist);
		arm.zRot = Mth.lerp(wb, arm.zRot, Mth.wrapDegrees(c * Mth.RAD_TO_DEG) * Mth.DEG_TO_RAD);
	}

	/** {@code (x, y, z)} turned the way a {@code ModelPart} turns its children: X first, then Y, then Z. */
	private static float[] rotZYX(float x, float y, float z, float rx, float ry, float rz) {
		float y1 = y * Mth.cos(rx) - z * Mth.sin(rx), z1 = y * Mth.sin(rx) + z * Mth.cos(rx);
		float x2 = x * Mth.cos(ry) + z1 * Mth.sin(ry), z2 = -x * Mth.sin(ry) + z1 * Mth.cos(ry);
		float x3 = x2 * Mth.cos(rz) - y1 * Mth.sin(rz), y3 = x2 * Mth.sin(rz) + y1 * Mth.cos(rz);
		return new float[] { x3, y3, z2 };
	}

	/** The Exhausted sway for {@link #rotate}: a slow roll of the whole body about the feet, in degrees, weighted. */
	private static float spentSway(Player player, float t) {
		float[] s = SPENT.get(player.getId());
		return s == null ? 0f : 1.6f * smooth01(s[0]) * Mth.sin(t * 0.075f);
	}

	/** Applies a frame, mirrored for a left-handed Saiyan (the right and left limbs swap, yaws and rolls flip). */
	private static void put(HumanoidModel<?> model, float[] p, float w, boolean left) {
		if (left) {
			float[] m = p.clone();
			m[1] = p[4];
			m[2] = -p[5];
			m[3] = -p[6];
			m[4] = p[1];
			m[5] = -p[2];
			m[6] = -p[3];
			m[8] = -p[8];
			m[9] = p[12];
			m[10] = -p[13];
			m[11] = -p[14];
			m[12] = p[9];
			m[13] = -p[10];
			m[14] = -p[11];
			p = m;
		}
		// v0.18.7 (user: "the charging animation for saiyans has the lower body and upper body disconnected"): the crouch column is
		// vanilla's sneak offsets, whose legs go 4 px back to meet hips that vanilla's 0.5 rad lean (pivoted at the neck) swings back.
		// HipBend leans about the hips and keeps them where they were, so those 4 px put the legs behind the torso, split at the waist
		// (2.2 px in the Ki charge's 0.55 crouch). Here the crouch only lowers the upper body onto the hips and the legs stay under them.
		float crouch = p.length > QuirkKeyframes.CROUCH ? p[QuirkKeyframes.CROUCH] : 0f;
		if (p.length > QuirkKeyframes.CROUCH) {
			p = java.util.Arrays.copyOf(p, QuirkKeyframes.COLS);
		}
		QuirkKeyframes.apply(model, p, w);
		sink(model, w * crouch);
	}

	/** A crouch of weight {@code w} that keeps the legs under the hips: the torso, head and arms come down onto them. */
	static void sink(HumanoidModel<?> model, float w) {
		if (w <= 0.001f || model.crouching) {
			return;
		}
		float d = 3.2f * w;
		model.body.y += d;
		model.head.y += d;
		model.rightArm.y += d;
		model.leftArm.y += d;
		model.hat.copyFrom(model.head);
	}

	/** Mastered Ultra Instinct's eight-hit flurry, in ticks. */
	private static final float FLURRY = (SaiyanKitConfig.RUSH_ULTRA_HITS - 1) * 2f;

	/** The silver flurry: upright and unhurried, the hands in turn faster than the eye, each a little off the last. */
	private static void flurry(HumanoidModel<?> model, float age, float aimX, boolean left) {
		if (age > FLURRY + 2f) {
			return;
		}
		int n = (int) (age / 2f);
		float ph = (age % 4f) / 4f;
		float k1 = Mth.sin(ph * Mth.PI), k2 = Mth.sin(((ph + 0.5f) % 1f) * Mth.PI);
		k1 *= k1;
		k2 *= k2;
		float dy = (hash(n) - 0.5f) * 0.5f, dp = (hash(n + 31) - 0.5f) * 0.5f;
		float[] p = f(0, Mth.lerp(k1, -0.7f, aimX + dp), -0.3f + (0.3f + dy) * k1, 0, Mth.lerp(k2, -0.7f, aimX + dp), 0.3f - (0.3f - dy) * k2, 0, -0.04f,
				0.4f * (k1 - k2), 0.1f, 0, 0.08f, -0.15f, 0, -0.08f, 0);
		put(model, p, QuirkKeyframes.weight(age, FLURRY + 2f), left);
	}

	// ---------------------------------------------------------------- whole-body turns

	/** From {@code PlayerRenderer.setupRotations}'s tail: the whole body turned about its middle. */
	public static void rotate(Player player, PoseStack pose, float partial) {
		float sway = spentSway(player, player.tickCount + partial);
		if (sway != 0f) {
			pose.mulPose(Axis.ZP.rotationDegrees(sway));
		}
		float[] a = SaiyanKitClient.anim(player, partial);
		if (a == null) {
			return;
		}
		int id = (int) a[0];
		float age = a[1];
		if (SaiyanKit.dodgeAnim(id)) {
			SaiyanDodgePose.rotate(player, pose, id, age, partial);
			return;
		}
		float spinY = 0f, pitchX = 0f;
		switch (id) {
			case SaiyanKit.ANIM_THROW -> {
				// v0.18.5: two turns with the target held out (it swings clockwise from above, so the body turns the same way)
				float grab = SaiyanKitConfig.THROW_GRAB, spin = SaiyanKitConfig.THROW_SPIN;
				if (age > grab && age < grab + spin) {
					float k = (age - grab) / spin;
					spinY = -720f * k;
				}
			}
			case SaiyanKit.ANIM_BLITZ -> pitchX = 30f * lean(age, 2f);
			case SaiyanKit.ANIM_POLE -> pitchX = age < 8f ? 0f : 12f * lean(age - 8f, 6f);
			case SaiyanKit.ANIM_FINISH -> {
				if (age < 5f) {
					float k = age / 5f;
					spinY = -360f * k * k * (3f - 2f * k);
				}
			}
			case SaiyanKit.ANIM_FLIP_KICK -> {
				if (age < 9f) {
					float k = age / 9f;
					pitchX = -360f * k * k * (3f - 2f * k);
				}
			}
			case SaiyanKit.ANIM_DASH -> pitchX = 40f * lean(age, DASH + 2);
			case SaiyanKit.ANIM_RUSH -> pitchX = 42f * lean(age, SaiyanKitConfig.RUSH_TICKS + 1);
			case SaiyanKit.ANIM_BREAKER -> pitchX = 62f * Math.min(1f, age / 3f);
			case SaiyanKit.ANIM_DRAGON_FIST -> pitchX = age < 5f ? 0f : 14f * lean(age - 5f, 9f);
			case SaiyanKit.ANIM_SMASH -> pitchX = 22f * lean(age, 10f);
			default -> {
			}
		}
		if (spinY != 0f) {
			pose.mulPose(Axis.YP.rotationDegrees(spinY));
		}
		if (pitchX != 0f) {
			pose.translate(0.0f, 0.9f, 0.0f);
			pose.mulPose(Axis.XP.rotationDegrees(pitchX));
			pose.translate(0.0f, -0.9f, 0.0f);
		}
	}

	/** 0..1..0 over {@code len} ticks: in fast, held, out over the last 3. */
	private static float lean(float age, float len) {
		if (age < 0f || age > len + 3f) {
			return 0f;
		}
		return Math.min(1f, Math.min(age / 2f, (len + 3f - age) / 3f));
	}

	// ---------------------------------------------------------------- first person (v0.17.4 rework)

	/** The local player's power-up (V) hold: when it began and ended (tickCount), for its wind-up and its fade-out. */
	private static int chargeOn = Integer.MIN_VALUE / 2, chargeOff = Integer.MIN_VALUE / 2;
	private static boolean wasCharging;

	/** The local player's first-person arm clip this frame, or null (vanilla). */
	public static QuirkFirstPersonPose.Sample firstPerson(Player p, float partial) {
		float t = p.tickCount + partial;
		boolean charging = SaiyanFx.charging(p);
		if (charging != wasCharging) {
			if (charging) {
				chargeOn = p.tickCount;
			} else {
				chargeOff = p.tickCount;
			}
			wasCharging = charging;
		}
		QuirkFirstPersonPose.Sample bomb = spiritBomb(p, partial, t);
		if (bomb != null) {
			return bomb;
		}
		if (SaiyanKitClient.beamCharging(p)) {
			return kameCharge(p, partial, t);
		}
		if (SaiyanKitClient.beamFiring(p)) {
			return kameFire(p, partial, t);
		}
		QuirkFirstPersonPose.Sample move = moveClip(p, partial, t);
		// v0.18.3: flying, the hands have their own poses; a move eases out of and back into them instead of snapping
		QuirkFirstPersonPose.Sample fly = com.projecthero.mod.client.saiyan.SaiyanFlightView.firstPerson(p, partial);
		if (move != null) {
			return fly == null ? move : blend(fly, move);
		}
		QuirkFirstPersonPose.Sample up = powerUp(p, t, charging);
		return up != null || fly == null ? up : fly;
	}

	/** {@code top} over {@code under} by {@code top}'s weight, at full weight (both two-handed if either is). */
	private static QuirkFirstPersonPose.Sample blend(QuirkFirstPersonPose.Sample under, QuirkFirstPersonPose.Sample top) {
		float[] v = new float[QuirkFirstPersonPose.COLS];
		float k = Mth.clamp(top.weight(), 0f, 1f), u = Mth.clamp(under.weight(), 0f, 1f);
		v[0] = top.v()[0];
		for (int i = 1; i < v.length; i++) {
			v[i] = Mth.lerp(k, under.v()[i] * u, top.v()[i]);
		}
		return new QuirkFirstPersonPose.Sample(v, 1f, top.twoHanded() || under.twoHanded());
	}

	/** The synced move anims (combo, blasts, kicks, the rush, the rain...). */
	private static QuirkFirstPersonPose.Sample moveClip(Player p, float partial, float t) {
		float[] a = SaiyanKitClient.anim(p, partial);
		if (a == null) {
			return null;
		}
		int id = (int) a[0];
		float age = a[1];
		if (id == SaiyanKit.ANIM_FLURRY) {
			return volley(age, FLURRY + 2f, 4f,
					new float[] { -8, 15, -20, 0.16f, 0.08f, -0.44f }, new float[] { 6, 4, 4, 0.02f, -0.08f, 0.03f }, 14f);
		}
		if (id == ANIM_TRANSFORM || id == ANIM_TRANSFORM_ULTRA) {
			return transform(age, t, id == ANIM_TRANSFORM_ULTRA);
		}
		float[][] frames = FP.get(id);
		if (frames == null) {
			return null;
		}
		float[] v = QuirkKeyframes.sampleN(frames, age, QuirkFirstPersonPose.COLS);
		if (v == null) {
			return null;
		}
		if (id == SaiyanKit.ANIM_KIAI && age < 3.5f) {
			// the crossed arms strain before they fling open
			float sh = 1.6f * Mth.sin(t * 4.4f) * smooth01(age / 2f);
			v[1] += sh;
			v[7] -= sh;
		} else if (id == SaiyanKit.ANIM_SMASH && age >= 5.4f && age < 8f) {
			// the hammer's impact rings up the arms
			float sh = 2.2f * (1f - (age - 5.4f) / 2.6f) * Mth.sin(t * 6.1f);
			v[1] += sh;
			v[7] += sh;
		}
		return new QuirkFirstPersonPose.Sample(v, QuirkKeyframes.weight(age, QuirkKeyframes.length(frames)), FP_TWO.getOrDefault(id, false));
	}

	/**
	 * Fists (or palms) in turn, one every {@code per}/2 ticks: each snaps out fast (the first third), then draws back slower,
	 * a little off-line every time (by up to {@code spread} degrees) so a flurry never looks like one clip on repeat.
	 */
	private static QuirkFirstPersonPose.Sample volley(float age, float len, float per, float[] out, float[] back, float spread) {
		if (age > len) {
			return null;
		}
		float[] v = new float[QuirkFirstPersonPose.COLS];
		v[0] = age;
		for (int arm = 0; arm < 2; arm++) {
			float a = age + (arm == 0 ? 0f : per * 0.5f);
			int n = (int) Math.floor(a / per);
			float ph = (a - n * per) / per;
			float k = ph < 0.33f ? 1f - (1f - ph / 0.33f) * (1f - ph / 0.33f) : 1f - smooth01((ph - 0.33f) / 0.67f);
			float jy = (hash(n * 2 + arm) - 0.5f) * spread, jp = (hash(n * 2 + arm + 77) - 0.5f) * spread;
			int o = arm == 0 ? 1 : 7;
			for (int c = 0; c < 6; c++) {
				v[o + c] = Mth.lerp(k, back[c], out[c]);
			}
			v[o] += jp * k;
			v[o + 1] += jy * k;
		}
		return new QuirkFirstPersonPose.Sample(v, QuirkKeyframes.weight(age, len), true);
	}

	/**
	 * The Kamehameha's charge: the hands reach forward, then sweep back to his side and cup round the ball (an overshoot as they
	 * lock in), trembling harder as it fills, drawn a little further back, breathing.
	 */
	private static QuirkFirstPersonPose.Sample kameCharge(Player p, float partial, float t) {
		float age = SaiyanKitClient.beamAge(p, partial);
		float c = SaiyanKitClient.beamCharge(p, partial);
		float[] reach = { -14, 12, -10, 0.12f, 0.1f, -0.26f, -14, 12, -10, 0.12f, 0.1f, -0.26f };
		float[] hold = KAME_HOLD;
		float k = age < 2f ? 0f : backOut(Mth.clamp((age - 2f) / 6f, 0f, 1f));
		float[] v = new float[QuirkFirstPersonPose.COLS];
		for (int i = 0; i < 12; i++) {
			v[i + 1] = Mth.lerp(k, reach[i], hold[i]);
		}
		float sh = (0.5f + 1.9f * c) * Mth.sin(t * 3.7f), sh2 = (0.4f + 1.4f * c) * Mth.sin(t * 4.9f + 1.3f);
		float breath = 0.012f * Mth.sin(t * 0.3f);
		v[1] += sh;
		v[7] += sh2;
		v[5] += breath;
		v[11] += breath;
		v[6] += 0.04f * c * k;
		v[12] += 0.04f * c * k;
		return new QuirkFirstPersonPose.Sample(v, Math.min(1f, age / 2f), true);
	}

	/**
	 * The Kamehameha fires: both palms thrust out of the cupped hold to the centre, overshoot, rock back with the recoil, then
	 * hold against the beam's push (a hard tremble along the arms); at the end they sag and let go.
	 */
	private static QuirkFirstPersonPose.Sample kameFire(Player p, float partial, float t) {
		float fa = SaiyanKitClient.beamFireAge(p, partial);
		int ft = SaiyanKitClient.beamFireTicks(p);
		float[] hold = KAME_HOLD;
		float[] over = { -30, 26, -27, 0.33f, 0.2f, -0.37f, -30, 26, -27, 0.33f, 0.2f, -0.37f };
		float[] push = { -27, 24, -25, 0.33f, 0.18f, -0.3f, -27, 24, -25, 0.33f, 0.18f, -0.3f };
		float[] sag = { 10, 12, -6, 0.14f, -0.12f, -0.1f, 10, 12, -6, 0.14f, -0.12f, -0.1f };
		float[] a, b;
		float k;
		if (fa < 2f) {
			a = hold;
			b = over;
			k = 1f - (1f - fa / 2f) * (1f - fa / 2f);
		} else if (fa < 4f) {
			a = over;
			b = push;
			k = smooth01((fa - 2f) / 2f);
		} else if (fa < ft - 4f) {
			a = push;
			b = push;
			k = 0f;
		} else {
			a = push;
			b = sag;
			k = smooth01((fa - (ft - 4f)) / 6f);
		}
		float[] v = new float[QuirkFirstPersonPose.COLS];
		v[0] = fa;
		for (int i = 0; i < 12; i++) {
			v[i + 1] = Mth.lerp(k, a[i], b[i]);
		}
		if (fa >= 2f && fa < ft - 2f) {
			float push2 = 1f - 0.5f * smooth01((fa - 2f) / ft);
			float sh = 1.3f * push2 * Mth.sin(t * 5.3f), dz = 0.012f * push2 * Mth.sin(t * 6.7f + 0.8f);
			v[1] += sh;
			v[7] += sh;
			v[6] += dz;
			v[12] += dz;
		}
		float w = Mth.clamp((ft + 6f - fa) / 4f, 0f, 1f);
		return new QuirkFirstPersonPose.Sample(v, w, true);
	}

	/**
	 * The transformation: fists clench in at the chest and shake, then as the burst goes off the arms are thrown down and out, and
	 * ease back. Ultra Instinct's has no strain in it: the open hands drift out and settle.
	 */
	private static QuirkFirstPersonPose.Sample transform(float age, float t, boolean calm) {
		float[] v = QuirkKeyframes.sampleN(calm ? TRANSFORM_ULTRA : TRANSFORM, age, QuirkFirstPersonPose.COLS);
		if (v == null) {
			return null;
		}
		if (calm) {
			return new QuirkFirstPersonPose.Sample(v, Mth.clamp(Math.min(age / 4f, (32f - age) / 6f), 0f, 1f), true);
		}
		if (age < 5f) {
			float sh = 2.4f * Mth.sin(t * 5.2f) * smooth01(age / 2f);
			v[1] += sh;
			v[7] -= sh;
		}
		return new QuirkFirstPersonPose.Sample(v, Mth.clamp(Math.min(age / 1.5f, (28f - age) / 6f), 0f, 1f), true);
	}

	/** v0.18.3: how far each first-person forearm folds at the elbow in the Kamehameha's hold (radians). */

	/**
	 * v0.18.3 (user: "make the limbs bend please ... make the first person view look better"): the first-person forearms' fold at
	 * the elbow for the Kamehameha, in the arm's own frame, or null when straight: they fold in as the hands cup round the ball and
	 * straighten as the palms thrust out. Drawn by {@code SaiyanKitFirstPersonMixin} through {@link com.projecthero.mod.client.render.JointedLimbs}.
	 */
	public static org.joml.Quaternionf kameFpElbow(Player p, float partial, boolean main) {
		return null; // round 3: the Kamehameha's first-person arms are SaiyanKameFpArms' (whole forearms placed in view space)
	}

	/** The Kamehameha's cupped hold, both hands round the ball low at his main side (main arm, then the off arm crossed over). */
	private static final float[] KAME_HOLD = { -16, -10, 14, -0.04f, 0.1f, 0.02f, -34, 34, -14, 0.9f, 0.21f, -0.02f };

	private static final float[][] TRANSFORM_ULTRA = {
			fpf(0, 16, 4, 0, 0, -0.18f, 0, 16, 4, 0, 0, -0.18f, 0),
			fpf(9, -8, 14, -14, 0.1f, 0.02f, -0.1f, -8, 14, -14, 0.1f, 0.02f, -0.1f),
			fpf(18, -4, -14, -34, -0.1f, 0.02f, -0.06f, -4, -14, -34, -0.1f, 0.02f, -0.06f),
			fpf(32, 0, 0, 0, 0, 0, 0, 25, 0, 0, 0, -0.3f, 0) };

	private static final float[][] TRANSFORM = {
			fpf(0, -10, 14, 18, 0.03f, 0.04f, 0.02f, -10, 14, 18, 0.03f, 0.04f, 0.02f),
			fpf(2.5f, -30, 26, 26, 0.06f, 0.12f, 0.02f, -30, 26, 26, 0.06f, 0.12f, 0.02f),
			fpf(4.5f, -34, 28, 30, 0.07f, 0.14f, 0.02f, -34, 28, 30, 0.07f, 0.14f, 0.02f),
			fpf(6, 26, -32, -22, -0.17f, -0.23f, 0.06f, 26, -32, -22, -0.17f, -0.23f, 0.06f),
			fpf(12, 22, -28, -18, -0.15f, -0.2f, 0.05f, 22, -28, -18, -0.15f, -0.2f, 0.05f),
			fpf(28, 0, 0, 0, 0, 0, 0, 25, 0, 0, 0, -0.3f, 0) };

	/**
	 * Powering up (V): the fists come up to the chest, then drive down and clench at the hips, knuckles in, straining (a fast
	 * tremble, and one surge as it begins -- v0.18.2: once, not every second and a half); they ease back down when he lets go.
	 */
	private static QuirkFirstPersonPose.Sample powerUp(Player p, float t, boolean charging) {
		float since = charging ? t - chargeOn : t - chargeOff;
		float w = charging ? smooth01(since / 2f) : 1f - smooth01(since / 5f);
		if (w <= 0.01f) {
			return null;
		}
		float on = charging ? since : 8f + since; // after a release, hold the clench pose while it fades
		float[] v = QuirkKeyframes.sampleN(POWER_UP, Math.min(on, 8f), QuirkFirstPersonPose.COLS);
		if (v == null) {
			return null;
		}
		// v0.18.2: the original strain, with its surge played once at the start (chargeSurge), not every second and a half
		float strain = smooth01((on - 5f) / 3f);
		float surge = charging ? chargeSurge(on - 2f) : 0f;
		float sh = (1.1f + 1.4f * surge) * strain * Mth.sin(t * 4.3f), sh2 = (1.1f + 1.4f * surge) * strain * Mth.sin(t * 4.7f + 2f);
		v[1] += sh - 6f * surge * strain;
		v[7] += sh2 - 6f * surge * strain;
		v[3] += 4f * surge * strain;
		v[9] += 4f * surge * strain;
		return new QuirkFirstPersonPose.Sample(v, w, true);
	}

	private static final float[][] POWER_UP = {
			fpf(0, 0, 0, 0, 0, 0, 0, 25, 0, 0, 0, -0.3f, 0),
			fpf(3, -28, 22, 24, 0.04f, 0.12f, 0.02f, -28, 22, 24, 0.04f, 0.12f, 0.02f),
			fpf(5, 8, 6, 30, -0.02f, -0.06f, 0.02f, 8, 6, 30, -0.02f, -0.06f, 0.02f),
			fpf(8, 6, 6, 28, -0.02f, -0.04f, 0.02f, 6, 6, 28, -0.02f, -0.04f, 0.02f) };

	/**
	 * The Spirit Bomb: both arms rise overhead (hands at the top corners of the view, palms up) and hold there swaying while it
	 * gathers, shaking more as it grows; the throw swings them forward and down with a follow-through.
	 */
	private static QuirkFirstPersonPose.Sample spiritBomb(Player p, float partial, float t) {
		SpiritBombState s = SaiyanSpiritBomb.state(p);
		if (s.phase() == SaiyanSpiritBomb.NONE || p.level() == null) {
			return null;
		}
		float age = (float) (p.level().getGameTime() + partial - s.since());
		float[] up = { -58, -18, -14, -0.12f, 0.42f, -0.12f };
		float[] v = new float[QuirkFirstPersonPose.COLS];
		float w = 1f;
		switch (s.phase()) {
			case SaiyanSpiritBomb.RISE -> {
				// a dip to gather, then up
				float k = age < 2f ? 0f : backOut(Mth.clamp((age - 2f) / 7f, 0f, 1f));
				float dip = age < 3f ? Mth.sin(age / 3f * Mth.PI) : 0f;
				both(v, up, k);
				v[1] += 14f * dip;
				v[7] += 14f * dip;
				w = smooth01(age / 2f);
			}
			case SaiyanSpiritBomb.CHARGE -> {
				float r = s.radiusAt(p.level().getGameTime() + partial) / SaiyanSpiritBomb.RADIUS_MAX;
				both(v, up, 1f);
				float sway = 2.5f * Mth.sin(age * 0.25f), sh = (0.3f + 1.6f * r) * Mth.sin(t * 4.1f);
				v[1] += sway + sh;
				v[7] += sway - sh;
				v[5] += 0.01f * Mth.sin(t * 0.3f);
				v[11] += 0.01f * Mth.sin(t * 0.3f + 1f);
			}
			case SaiyanSpiritBomb.THROW -> {
				float[] fwd = { 18, 14, -6, 0.1f, -0.1f, -0.32f }, through = { 28, 10, 0, 0.08f, -0.2f, -0.16f };
				if (age < 4f) {
					float k = (age / 4f) * (age / 4f);
					lerpBoth(v, up, fwd, k);
				} else {
					lerpBoth(v, fwd, through, smooth01((age - 4f) / 5f));
				}
				w = Mth.clamp((14f - age) / 4f, 0f, 1f);
			}
			default -> {
				return null;
			}
		}
		v[0] = age;
		return w <= 0.01f ? null : new QuirkFirstPersonPose.Sample(v, w, true);
	}

	private static void both(float[] v, float[] pose, float k) {
		for (int c = 0; c < 6; c++) {
			v[1 + c] = pose[c] * k;
			v[7 + c] = pose[c] * k;
		}
	}

	private static void lerpBoth(float[] v, float[] a, float[] b, float k) {
		for (int c = 0; c < 6; c++) {
			v[1 + c] = Mth.lerp(k, a[c], b[c]);
			v[7 + c] = v[1 + c];
		}
	}

	private static float smooth01(float x) {
		x = Mth.clamp(x, 0f, 1f);
		return x * x * (3f - 2f * x);
	}

	/** Ease out with a small overshoot (a hand locking into place). */
	private static float backOut(float x) {
		float c = 1.6f, y = x - 1f;
		return 1f + (c + 1f) * y * y * y + c * y * y;
	}

	public static float hash(int n) {
		int h = n * 0x27d4eb2d;
		h ^= h >>> 15;
		h *= 0x165667b1;
		h ^= h >>> 13;
		return (h & 0xFFFF) / 65535f;
	}
}
