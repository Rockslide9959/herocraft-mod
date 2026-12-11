package com.projecthero.mod.client.rogue;

import static com.projecthero.mod.client.quirk.QuirkFirstPersonPose.f;

import java.util.HashMap;
import java.util.Map;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projecthero.mod.client.mutant.MutantClip;
import com.projecthero.mod.client.quirk.QuirkFirstPersonPose;
import com.projecthero.mod.client.quirk.QuirkKeyframes;
import com.projecthero.mod.rogue.Rogue;
import com.projecthero.mod.rogue.RogueMoves;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

/** v0.18.2 Rogue's animations, third and first person, off the move in her synced state. The strike keys sit on RogueConfig's hit ticks. */
public final class RoguePose {
	private static final float AIM = MutantClip.AIM;
	/** Ticks to slide from one move into the next, and back into standing. */
	private static final float IN = 2.5f, OUT = 6f;

	private static final Map<String, MutantClip> CLIPS = new HashMap<>();
	private static final Map<String, float[][]> ARMS = new HashMap<>();

	/** Once she is a Mutant: thrown open, then she looks at what her hands have become. */
	static final MutantClip AWAKENING = new MutantClip()
			.at(0).ra(-0.45f, -0.85f, 0).la(-0.6f, 0.85f, 0).elbows(1.2f, 1.1f).body(1.1f, 0).head(0.8f, 0).squat(4.2f)
			.at(4).ra(0.2f, 0, 1.3f).la(0.2f, 0, -1.3f).elbows(0.2f, 0.2f).body(-0.3f, 0).head(-0.75f, 0).squat(0.8f)
			.at(16).ra(0.15f, 0, 1.15f).la(0.15f, 0, -1.15f).body(-0.22f, 0).head(-0.55f, 0)
			.at(23).ra(-0.7f, -0.2f, 0.1f).la(-0.7f, 0.2f, -0.1f).elbows(1.2f, 1.2f).body(0.1f, 0).head(0.6f, 0).squat(0.4f)
			.at(29).ra(-0.85f, -0.25f, 0.1f).head(0.6f, -0.25f)
			.at(34).la(-0.85f, 0.25f, -0.1f).head(0.6f, 0.25f)
			.at(40).ra(0, 0, 0.08f).la(0, 0, -0.08f).elbows(0, 0).body(0, 0).head(0, 0).squat(0).fade(0.01f, 6f);

	static {
		CLIPS.put("punch_1", new MutantClip()
				.at(0).ra(-0.8f, -0.2f, 0.1f).la(-0.9f, 0.4f, 0).elbows(1.7f, 1.7f)
				.at(2).ra(0.6f, 0, 0.35f).elbows(1.9f, 1.8f).body(0.05f, -0.5f).rl(0.25f, 0, 0.05f).ll(-0.25f, 0, -0.05f).squat(0.8f)
				.at(4).ra(AIM, -0.1f, 0).la(-0.7f, 0.45f, 0).elbows(0, 1.8f).body(0.18f, 0.7f).rl(0.4f, 0, 0.05f).ll(-0.45f, 0, 0).squat(1.4f)
				.at(7).ra(AIM, -0.1f, 0).body(0.15f, 0.6f)
				.at(15).ra(-0.8f, -0.2f, 0.1f).la(-0.9f, 0.4f, 0).elbows(1.7f, 1.7f).body(0.05f, 0).rl(0.1f, 0, 0.05f).ll(-0.1f, 0, -0.05f).squat(0.5f));
		CLIPS.put("punch_2", new MutantClip()
				.at(0).ra(-0.8f, -0.2f, 0.1f).la(-0.9f, 0.4f, 0).elbows(1.7f, 1.7f).body(0.1f, 0.3f)
				.at(2).la(0.2f, 0, -1.0f).elbows(1.7f, 1.3f).body(0.05f, 0.65f).rl(0.3f, 0, 0.05f).ll(-0.3f, 0, 0).squat(1.2f)
				.at(4).la(-1.5f, 0.55f, -0.1f).elbows(1.8f, 0.85f).body(0.15f, -0.75f).rl(0.35f, 0, 0.1f).ll(-0.4f, 0, 0).squat(1.6f)
				.at(7).la(-1.45f, 0.85f, 0).body(0.15f, -0.85f)
				.at(15).ra(-0.8f, -0.2f, 0.1f).la(-0.9f, 0.4f, 0).elbows(1.7f, 1.7f).body(0.05f, 0).rl(0.1f, 0, 0.05f).ll(-0.1f, 0, -0.05f).squat(0.5f));
		CLIPS.put("punch_3", new MutantClip() // the haymaker: wound up from behind her hip, up and through
				.at(0).ra(-0.6f, 0, 0.2f).la(-0.9f, 0.4f, 0).elbows(1.5f, 1.6f).body(0.1f, -0.2f)
				.at(5).ra(1.15f, 0, 0.75f).la(-1.35f, 0.1f, 0).elbows(1.1f, 0.4f).body(0.15f, -1.05f).rl(0.5f, 0, 0.1f).ll(-0.4f, 0, -0.1f).squat(2.8f)
				.at(6.5f).ra(0.5f, 0, 1.1f).elbows(0.6f, 1.0f).body(0.2f, -0.3f)
				.at(8).ra(-1.75f, -0.35f, 0.1f).la(0.4f, 0, -0.5f).elbows(0.05f, 1.0f).body(0.35f, 1.05f).rl(0.75f, 0, 0.1f).ll(-0.75f, 0, -0.1f).squat(2.4f)
				.at(11).ra(-2.0f, -0.7f, 0).body(0.35f, 1.2f)
				.at(16).ra(-1.6f, -0.8f, 0).elbows(0.5f, 1.0f)
				.at(24).ra(0, 0, 0.1f).la(0, 0, -0.1f).elbows(0.2f, 0.2f).body(0.05f, 0).rl(0, 0, 0.05f).ll(0, 0, -0.05f).squat(0.3f));
		MutantClip reach = new MutantClip()
				.at(0).ra(-0.4f, 0, 0.2f).la(-0.4f, 0, -0.2f).elbows(1.0f, 1.0f)
				.at(3).ra(-0.6f, 0.1f, 0.4f).la(-0.6f, -0.1f, -0.4f).elbows(1.5f, 1.5f).body(-0.1f, 0).rl(0.2f, 0, 0).ll(-0.2f, 0, 0)
				.at(5).ra(AIM, -0.1f, 0).la(AIM, 0.1f, 0).elbows(0.05f, 0.05f).body(0.35f, 0).rl(0.5f, 0, 0).ll(-0.5f, 0, 0).squat(1.4f)
				.at(8).ra(AIM, -0.35f, 0).la(AIM, 0.35f, 0)
				.at(12).ra(-0.3f, 0, 0.1f).la(-0.3f, 0, -0.1f).elbows(0.5f, 0.5f).body(0.05f, 0).rl(0, 0, 0).ll(0, 0, 0).squat(0);
		CLIPS.put("reach", reach);
		CLIPS.put("reach_slam", reach);
		CLIPS.put("drain", new MutantClip() // one hand to the face, one on the shoulder; her head goes back as it fills her
				.at(0).ra(AIM, -0.1f, 0).la(AIM, 0.1f, 0).elbows(0.05f, 0.05f).body(0.3f, 0).rl(0.4f, 0, 0).ll(-0.4f, 0, 0).squat(1.2f)
				.at(5).ra(-1.75f, -0.05f, 0).la(-1.2f, 0.15f, 0).elbows(0.2f, 0.45f).body(0.12f, 0.25f).rl(0.25f, 0, 0.1f).ll(-0.25f, 0, -0.1f).squat(0.8f)
				.at(22).body(-0.05f, 0.2f).head(-0.35f, 0)
				.at(40).ra(-1.7f, -0.1f, 0).elbows(0.35f, 0.6f).body(-0.22f, 0.15f).head(-0.42f, 0).squat(0.4f));
		CLIPS.put("slam_ground", new MutantClip() // up over her head, held, then down in front of her (18)
				.at(0).ra(AIM, -0.1f, 0).la(AIM, 0.1f, 0).elbows(0.05f, 0.05f).body(0.35f, 0).squat(1.6f)
				.at(4).ra(-1.4f, -0.1f, 0).la(-1.4f, 0.1f, 0).elbows(0.6f, 0.6f).body(0.1f, 0).squat(2.8f)
				.at(9).ra(-3.0f, 0, 0.15f).la(-3.0f, 0, -0.15f).elbows(0.1f, 0.1f).body(-0.15f, 0).rl(0.1f, 0, 0.12f).ll(-0.1f, 0, -0.12f).squat(0.4f)
				.at(13).ra(-3.3f, 0, 0.15f).la(-3.3f, 0, -0.15f).body(-0.35f, 0).head(-0.2f, 0).squat(0.8f)
				.at(18).ra(-1.7f, -0.1f, 0).la(-1.7f, 0.1f, 0).elbows(0, 0).body(1.05f, 0).head(0.1f, 0).rl(0.35f, 0, 0.12f).ll(-0.35f, 0, -0.12f).squat(4.2f)
				.at(23).body(1.1f, 0)
				.at(30).ra(-0.2f, 0, 0.1f).la(-0.2f, 0, -0.1f).elbows(0.3f, 0.3f).body(0.1f, 0).head(0, 0).rl(0, 0, 0.05f).ll(0, 0, -0.05f).squat(0.4f));
		CLIPS.put("rise", new MutantClip()
				.at(0).ra(AIM, -0.1f, 0).la(AIM, 0.1f, 0).elbows(0.05f, 0.05f).body(0.35f, 0).squat(2f)
				.at(3).ra(-1.5f, -0.2f, 0).la(-1.5f, 0.2f, 0).elbows(0.5f, 0.5f).body(0.05f, 0).head(-0.5f, 0).rl(0.25f, 0, 0.03f).ll(-0.2f, 0, -0.03f)
				.knees(0.35f, 0.9f).squat(0)
				.at(16).rl(0.15f, 0, 0.03f).ll(-0.3f, 0, -0.03f).knees(0.3f, 1.1f));
		CLIPS.put("turn", new MutantClip()
				.at(0).ra(-1.5f, -0.2f, 0).la(-1.5f, 0.2f, 0).elbows(0.5f, 0.5f).body(0.05f, 0).rl(0.15f, 0, 0).ll(-0.3f, 0, 0).knees(0.3f, 1.1f)
				.at(6).ra(-2.8f, -0.1f, 0).la(-2.8f, 0.1f, 0).elbows(0.2f, 0.2f).body(0.1f, 0).rl(-0.2f, 0, 0).ll(-0.5f, 0, 0).knees(0.9f, 1.2f));
		CLIPS.put("dive", new MutantClip()
				.at(0).ra(-2.8f, -0.1f, 0).la(-2.8f, 0.1f, 0).elbows(0.2f, 0.2f).body(0.1f, 0).rl(-0.2f, 0, 0).ll(-0.5f, 0, 0).knees(0.9f, 1.2f)
				.at(3).ra(-3.0f, -0.05f, 0).la(-3.0f, 0.05f, 0).elbows(0.05f, 0.05f).body(0, 0).head(-0.4f, 0).rl(0.1f, 0, 0.05f).ll(0.2f, 0, -0.05f).knees(0.1f, 0.35f));
		CLIPS.put("land", new MutantClip() // one fist in the ground, one knee down
				.at(0).ra(-1.4f, -0.1f, 0).la(0.5f, 0, -0.7f).elbows(0, 0.3f).body(0.95f, 0.3f).head(0.2f, 0).rl(0.7f, 0, 0.1f).ll(-0.5f, 0, -0.1f).squat(6.2f)
				.at(8).head(-0.5f, 0).squat(6f)
				.at(16).ra(0, 0, 0.1f).la(0, 0, -0.1f).elbows(0.1f, 0.1f).body(0.05f, 0).head(0, 0).rl(0, 0, 0.05f).ll(0, 0, -0.05f).squat(0.3f));
		CLIPS.put("dash", new MutantClip() // her body lies along the dash, so "overhead" is straight ahead
				.at(0).ra(0.5f, 0, 0.3f).la(-0.4f, 0, -0.2f).elbows(1.8f, 1.2f).body(0.2f, -0.4f).squat(2.4f)
				.at(3).ra(-2.9f, -0.1f, 0).la(0.25f, 0, -0.15f).elbows(0.05f, 1.1f).body(0.05f, 0.35f).head(-1.0f, 0).rl(0.1f, 0, 0.03f).ll(-0.35f, 0, -0.03f).knees(0.1f, 1.1f)
				.squat(0)
				.at(13).ra(-3.0f, -0.05f, 0).rl(0.2f, 0, 0.03f).ll(0.05f, 0, -0.03f).knees(0.1f, 0.5f));
		CLIPS.put("stolen", new MutantClip()
				.at(0).ra(-0.6f, 0, 0.2f).la(-0.3f, 0, -0.1f).elbows(1.4f, 0.8f)
				.at(2).ra(0.2f, 0, 0.4f).la(-0.9f, 0.2f, 0).elbows(1.8f, 0.9f).body(0, -0.45f).rl(0.2f, 0, 0).ll(-0.2f, 0, 0).squat(0.8f)
				.at(4).ra(AIM, 0, 0).la(0.4f, 0, -0.35f).elbows(0, 0.7f).body(0.1f, 0.5f).rl(0.35f, 0, 0.05f).ll(-0.35f, 0, 0).squat(1.2f)
				.at(14).ra(AIM, 0, 0).body(0.08f, 0.45f));
		// v0.18.5 moveset rework
		CLIPS.put("grapple", new MutantClip() // gloves on: up to the chest, then a shot-put heave where she looks (10)
				.at(0).ra(AIM, -0.1f, 0).la(AIM, 0.1f, 0).elbows(0.05f, 0.05f).body(0.3f, 0).squat(1.4f)
				.at(5).ra(-1.9f, -0.2f, 0).la(-1.9f, 0.2f, 0).elbows(0.9f, 0.9f).body(-0.1f, -0.5f).rl(0.3f, 0, 0.1f).ll(-0.3f, 0, -0.1f).squat(2.4f)
				.at(9).ra(-1.5f, 0, 0.6f).la(-1.2f, 0, -0.3f).elbows(1.4f, 1.2f).body(-0.2f, -0.9f).squat(2.8f)
				.at(11).ra(-2.2f, -0.4f, 0).la(-1.8f, 0.3f, 0).elbows(0.05f, 0.2f).body(0.4f, 0.8f).rl(0.6f, 0, 0.1f).ll(-0.6f, 0, -0.1f).squat(1.8f)
				.at(18).ra(-0.3f, 0, 0.1f).la(-0.3f, 0, -0.1f).elbows(0.3f, 0.3f).body(0.05f, 0).rl(0, 0, 0.05f).ll(0, 0, -0.05f).squat(0.3f));
		CLIPS.put("nova", new MutantClip() // gloves off, arms thrown wide, head back as everything bleeds into her
				.at(0).ra(-0.6f, -0.3f, 0).la(-0.6f, 0.3f, 0).elbows(1.0f, 1.0f).squat(1.6f)
				.at(5).ra(-0.2f, 0, 1.45f).la(-0.2f, 0, -1.45f).elbows(0.15f, 0.15f).body(-0.25f, 0).head(-0.55f, 0).squat(0.6f)
				.at(30).ra(-0.3f, 0, 1.55f).la(-0.3f, 0, -1.55f).body(-0.3f, 0).head(-0.7f, 0)
				.at(56).ra(-0.25f, 0, 1.4f).la(-0.25f, 0, -1.4f).body(-0.2f, 0).head(-0.5f, 0)
				.at(60).ra(-0.4f, 0, 0.3f).la(-0.4f, 0, -0.3f).elbows(0.6f, 0.6f).body(0.1f, 0).head(0.2f, 0).squat(0.8f));
		CLIPS.put("surge_rise", CLIPS.get("rise"));
		CLIPS.put("surge", new MutantClip() // hanging in the air, arms out, every psyche around her
				.at(0).ra(-1.5f, -0.2f, 0).la(-1.5f, 0.2f, 0).elbows(0.5f, 0.5f).rl(0.15f, 0, 0.03f).ll(-0.3f, 0, -0.03f).knees(0.3f, 1.1f)
				.at(4).ra(AIM, 0, 0.2f).la(-0.3f, 0, -1.2f).elbows(0, 0.2f).body(0.1f, 0.3f).rl(0.2f, 0, 0.05f).ll(-0.2f, 0, -0.05f).knees(0.4f, 0.8f)
				.at(8).ra(-0.3f, 0, 1.2f).la(AIM, 0, -0.2f).elbows(0.2f, 0).body(0.1f, -0.3f)
				.at(12).ra(AIM, 0, 0.2f).la(-0.3f, 0, -1.2f).elbows(0, 0.2f).body(0.1f, 0.3f)
				.at(16).ra(-0.3f, 0, 1.2f).la(AIM, 0, -0.2f).elbows(0.2f, 0).body(0.1f, -0.3f));
		CLIPS.put("roll", new MutantClip() // tucked tight for the tumble
				.at(0).ra(-1.2f, -0.3f, 0.2f).la(-1.2f, 0.3f, -0.2f).elbows(1.6f, 1.6f).body(0.5f, 0).head(0.5f, 0).knees(1.4f, 1.4f).rl(-1.2f, 0, 0).ll(-1.2f, 0, 0).squat(2f)
				.at(6).ra(-0.8f, -0.2f, 0.1f).la(-0.9f, 0.4f, 0).elbows(1.7f, 1.7f).body(0.1f, 0).head(0, 0).knees(0.3f, 0.3f).rl(0.1f, 0, 0).ll(-0.1f, 0, 0).squat(0.8f));
		CLIPS.put("liftoff", new MutantClip() // one fist up, she leaves the ground
				.at(0).ra(0.3f, 0, 0.3f).la(0.3f, 0, -0.3f).elbows(0.8f, 0.8f).body(0.4f, 0).squat(3.2f)
				.at(3).ra(-3.05f, -0.05f, 0).la(0.25f, 0, -0.2f).elbows(0.05f, 0.4f).body(-0.05f, 0).head(-0.6f, 0).rl(0.05f, 0, 0.03f).ll(-0.3f, 0, -0.03f).knees(0.1f, 0.9f).squat(0)
				.at(12).ra(-3.1f, -0.05f, 0).ll(-0.4f, 0, -0.03f).knees(0.2f, 1.1f));
		CLIPS.put("wreck", new MutantClip() // both hands up under the chunk, then a two-handed throw (12)
				.at(0).ra(0.2f, 0, 0.3f).la(0.2f, 0, -0.3f).elbows(1.0f, 1.0f).body(0.6f, 0).squat(3.4f)
				.at(5).ra(-2.4f, 0, 0.35f).la(-2.4f, 0, -0.35f).elbows(0.5f, 0.5f).body(0.1f, 0).squat(1.2f)
				.at(10).ra(-3.1f, 0, 0.3f).la(-3.1f, 0, -0.3f).elbows(0.9f, 0.9f).body(-0.3f, 0).head(-0.2f, 0).squat(0.8f)
				.at(13).ra(-1.4f, -0.2f, 0.1f).la(-1.4f, 0.2f, -0.1f).elbows(0.05f, 0.05f).body(0.5f, 0).head(0.1f, 0).rl(0.5f, 0, 0.1f).ll(-0.5f, 0, -0.1f).squat(2.2f)
				.at(20).ra(-0.3f, 0, 0.1f).la(-0.3f, 0, -0.1f).elbows(0.3f, 0.3f).body(0.05f, 0).rl(0, 0, 0.05f).ll(0, 0, -0.05f).squat(0.3f));
		CLIPS.put("gloves", new MutantClip() // one hand tugs at the other
				.at(0).ra(-0.6f, -0.3f, 0).la(-0.6f, 0.3f, 0).elbows(1.0f, 1.0f)
				.at(3).ra(-0.95f, -0.55f, 0).la(-0.75f, 0.6f, 0).elbows(1.1f, 1.0f).head(0.45f, 0)
				.at(7).ra(-1.0f, -0.1f, 0.15f).la(-0.75f, 0.55f, 0).elbows(1.3f, 1.0f)
				.at(10).ra(-0.7f, 0, 0.2f).elbows(1.2f, 0.8f).head(0.2f, 0));

		// first person: {tick, main arm pitch yaw roll x y z, off arm the same} (QuirkFirstPersonPose)
		float[] rest = f(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, -0.6f, 0);
		ARMS.put("punch_1", new float[][] { rest, f(2, 12, -8, 0, -0.1f, -0.08f, 0.25f, 0, 10, 0, 0, -0.1f, 0),
				f(4, -14, 24, 12, 0.28f, 0.16f, -0.65f, 4, 8, 0, -0.05f, -0.15f, 0.1f), f(7, -12, 22, 10, 0.25f, 0.14f, -0.5f, 4, 8, 0, -0.05f, -0.15f, 0.1f),
				f(15, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, -0.6f, 0) });
		ARMS.put("punch_2", new float[][] { rest, f(2, 6, 0, 0, -0.05f, -0.1f, 0.1f, 8, -22, 0, -0.25f, 0, 0.15f),
				f(4, 6, 0, 0, -0.05f, -0.15f, 0.1f, -10, 42, 25, 0.35f, 0.15f, -0.5f), f(7, 5, 0, 0, 0, -0.12f, 0.05f, -8, 56, 30, 0.5f, 0.1f, -0.4f),
				f(15, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, -0.6f, 0) });
		ARMS.put("punch_3", new float[][] { rest, f(5, 25, -25, 0, -0.35f, -0.35f, 0.35f, -10, 14, 0, 0.05f, -0.05f, -0.1f),
				f(8, -22, 32, 20, 0.38f, 0.24f, -0.85f, 10, 0, 0, -0.1f, -0.35f, 0.1f), f(11, -40, 46, 25, 0.5f, 0.38f, -0.6f, 10, 0, 0, -0.1f, -0.5f, 0.1f),
				f(24, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, -0.6f, 0) });
		float[][] fpReach = { rest, f(3, 10, -10, 0, -0.1f, -0.05f, 0.25f, 10, -10, 0, -0.1f, -0.05f, 0.25f),
				f(5, -8, 14, -10, 0.12f, 0.12f, -0.55f, -8, 14, -10, 0.12f, 0.12f, -0.55f), f(8, -4, 26, 0, 0.25f, 0.05f, -0.4f, -4, 26, 0, 0.25f, 0.05f, -0.4f),
				f(12, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, -0.6f, 0) };
		ARMS.put("reach", fpReach);
		ARMS.put("reach_slam", fpReach);
		ARMS.put("drain", new float[][] { f(0, -8, 14, -10, 0.12f, 0.12f, -0.55f, -8, 14, -10, 0.12f, 0.12f, -0.55f),
				f(5, -16, 20, -15, 0.2f, 0.2f, -0.6f, -4, 12, -10, 0.08f, 0.02f, -0.45f), f(40, -18, 20, -15, 0.2f, 0.24f, -0.45f, -6, 12, -10, 0.08f, 0.05f, -0.35f) });
		ARMS.put("slam_ground", new float[][] { f(0, -8, 14, -10, 0.12f, 0.12f, -0.55f, -8, 14, -10, 0.12f, 0.12f, -0.55f),
				f(9, -50, 8, 0, 0, 0.45f, -0.15f, -50, 8, 0, 0, 0.45f, -0.15f), f(13, -58, 8, 0, 0, 0.5f, 0, -58, 8, 0, 0, 0.5f, 0),
				f(18, 10, 16, 0, 0.15f, -0.1f, -0.6f, 10, 16, 0, 0.15f, -0.1f, -0.6f), f(23, 12, 16, 0, 0.15f, -0.15f, -0.55f, 12, 16, 0, 0.15f, -0.15f, -0.55f),
				f(30, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, -0.6f, 0) });
		float[] hold = f(0, -10, 16, -10, 0.12f, 0.1f, -0.45f, -10, 16, -10, 0.12f, 0.1f, -0.45f);
		ARMS.put("rise", new float[][] { hold, f(16, -14, 16, -10, 0.12f, 0.12f, -0.4f, -14, 16, -10, 0.12f, 0.12f, -0.4f) });
		ARMS.put("turn", new float[][] { hold, f(6, -6, 18, 0, 0.16f, 0.12f, -0.65f, -6, 18, 0, 0.16f, 0.12f, -0.65f) });
		ARMS.put("dive", new float[][] { f(0, -6, 18, 0, 0.16f, 0.12f, -0.65f, -6, 18, 0, 0.16f, 0.12f, -0.65f),
				f(4, -8, 20, 0, 0.2f, 0.14f, -0.85f, -8, 20, 0, 0.2f, 0.14f, -0.85f) });
		ARMS.put("land", new float[][] { f(0, 16, 22, 10, 0.2f, -0.12f, -0.6f, 0, 0, 0, -0.1f, -0.5f, 0), f(8, 18, 22, 10, 0.2f, -0.15f, -0.55f, 0, 0, 0, 0, -0.6f, 0),
				f(16, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, -0.6f, 0) });
		ARMS.put("dash", new float[][] { rest, f(2, 14, -10, 0, -0.1f, -0.1f, 0.3f, 0, 0, 0, 0, -0.5f, 0), f(4, -10, 26, 10, 0.32f, 0.16f, -0.85f, 0, 0, 0, 0, -0.6f, 0),
				f(13, -11, 26, 10, 0.33f, 0.17f, -0.8f, 0, 0, 0, 0, -0.6f, 0) });
		ARMS.put("stolen", new float[][] { rest, f(2, 10, -6, 0, -0.1f, -0.05f, 0.25f, 0, 0, 0, 0, -0.6f, 0), f(4, -12, 14, -20, 0.1f, 0.16f, -0.55f, 0, 0, 0, 0, -0.6f, 0),
				f(14, -11, 13, -18, 0.1f, 0.14f, -0.45f, 0, 0, 0, 0, -0.6f, 0) });
		ARMS.put("grapple", ARMS.get("slam_ground"));
		ARMS.put("nova", new float[][] { rest, f(5, -10, -40, 30, 0.3f, 0.1f, 0.1f, -10, 40, -30, -0.3f, 0.1f, 0.1f),
				f(56, -12, -44, 32, 0.32f, 0.12f, 0.1f, -12, 44, -32, -0.32f, 0.12f, 0.1f), f(60, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, -0.6f, 0) });
		ARMS.put("liftoff", new float[][] { rest, f(3, -50, 8, 0, 0, 0.45f, -0.15f, 0, 0, 0, 0, -0.6f, 0), f(12, -52, 8, 0, 0, 0.5f, -0.1f, 0, 0, 0, 0, -0.6f, 0) });
		ARMS.put("wreck", new float[][] { rest, f(10, -55, 8, 0, 0, 0.5f, -0.1f, -55, 8, 0, 0, 0.5f, -0.1f),
				f(13, 10, 16, 0, 0.15f, -0.1f, -0.6f, 10, 16, 0, 0.15f, -0.1f, -0.6f), f(20, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, -0.6f, 0) });
		ARMS.put("gloves", new float[][] { rest, f(3, -18, 34, 20, 0.22f, 0.12f, -0.05f, -14, 34, 10, 0.22f, 0.02f, -0.1f),
				f(7, -22, 16, 10, 0.02f, 0.18f, 0, -14, 34, 10, 0.22f, 0.02f, -0.1f), f(10, -5, 5, 0, 0, 0.02f, 0, 0, 10, 0, 0, -0.5f, 0) });
	}

	/** What one player's body is doing: the move, and the pose it slid in from. */
	private static final class Track {
		String move = "";
		long since;
		float changed = -100f;
		float[] from;
		float fromWeight;
		float[] shown;
		float weight;
		float turnFrom;
		float turn;
	}

	private static final Map<Integer, Track> TRACKS = new HashMap<>();

	private RoguePose() {
	}

	static void clear() {
		TRACKS.clear();
	}

	private static float partial() {
		return Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
	}

	/** The player's track, moved on to the current move; null for anyone who isn't Rogue. */
	private static Track track(Player p, float partial) {
		if (!Rogue.hasPower(p)) {
			TRACKS.remove(p.getId());
			return null;
		}
		String move = RogueMoves.move(p);
		Track t = TRACKS.computeIfAbsent(p.getId(), k -> new Track());
		long since = p.level().getGameTime() - RogueMoves.age(p);
		float now = p.tickCount + partial;
		if (!move.equals(t.move) || since != t.since) {
			t.move = move;
			t.since = since;
			t.changed = now;
			t.from = t.weight > 0.01f ? t.shown : null;
			t.fromWeight = t.weight;
			t.turnFrom = t.turn > 300f ? t.turn - 360f : t.turn; // a finished roll is upright again
		}
		return t;
	}

	/** From {@code MutantPoseMixin}. */
	public static void pose(Player p, HumanoidModel<?> m) {
		float partial = partial();
		Track t = track(p, partial);
		if (t == null) {
			return;
		}
		float dt = p.tickCount + partial - t.changed;
		MutantClip clip = CLIPS.get(t.move);
		if (clip == null) {
			t.weight = t.from == null ? 0f : t.fromWeight * Mth.clamp(1f - dt / OUT, 0f, 1f);
			t.shown = t.from;
		} else {
			float k = Mth.clamp(dt / IN, 0f, 1f), age = RogueMoves.age(p) + partial;
			float[] now = clip.poseAt(age);
			t.shown = t.from == null ? now : MutantClip.blend(t.from, now, k);
			t.weight = Mth.lerp(k, t.from == null ? 0f : t.fromWeight, 1f);
		}
		if (t.weight <= 0.01f) {
			return;
		}
		boolean whole = switch (t.move) {
			case "rise", "turn", "dive", "dash", "drain", "slam_ground", "grapple", "nova", "surge_rise", "surge", "roll", "liftoff", "wreck" -> true;
			default -> false;
		};
		float legs = whole ? 1f : Rogue.isFlying(p) ? 0.35f : 1f - Mth.clamp(p.walkAnimation.speed(partial) * 2f, 0f, 1f);
		MutantClip.pose(m, t.shown, t.weight, legs);
		if (t.move.equals("drain")) {
			float s = p.tickCount + partial;
			m.rightArm.zRot += Mth.sin(s * 2.6f) * 0.025f;
			m.leftArm.zRot += Mth.sin(s * 2.9f) * 0.025f;
		}
		if (m instanceof net.minecraft.client.model.PlayerModel<?> player) {
			player.rightSleeve.copyFrom(m.rightArm);
			player.leftSleeve.copyFrom(m.leftArm);
			player.rightPants.copyFrom(m.rightLeg);
			player.leftPants.copyFrom(m.leftLeg);
			player.jacket.copyFrom(m.body);
		}
	}

	/** From {@code RogueTurnMixin}: the model stands at the feet, y up, facing -z. Degrees she tips forward, head first. */
	public static void turn(Player p, PoseStack pose, float partial) {
		Track t = track(p, partial);
		if (t == null) {
			return;
		}
		float age = RogueMoves.age(p) + partial, dt = p.tickCount + partial - t.changed;
		float to = switch (t.move) {
			case "turn" -> 165f * Mth.clamp(age / 6f, 0f, 1f);
			case "dive" -> 165f;
			case "dash" -> (82f + p.getViewXRot(partial)) * Mth.clamp((age - 1f) / 2.5f, 0f, 1f);
			case "roll" -> 360f * Mth.clamp(age / (float) com.projecthero.mod.rogue.RogueConfig.ROLL_TICKS, 0f, 1f);
			default -> 0f;
		};
		t.turn = Mth.lerp(Mth.clamp(dt / (t.move.equals("land") ? 1.5f : 4f), 0f, 1f), t.turnFrom, to);
		if (Math.abs(t.turn) < 0.5f) {
			return;
		}
		pose.translate(0f, 0.9f, 0f);
		pose.mulPose(Axis.XP.rotationDegrees(-t.turn));
		pose.translate(0f, -0.9f, 0f);
	}

	/** From {@code RogueFirstPersonMixin}. */
	public static QuirkFirstPersonPose.Sample firstPerson(Player p, float partial) {
		float[][] frames = ARMS.get(RogueMoves.move(p));
		if (frames == null) {
			return null;
		}
		float age = Math.min(RogueMoves.age(p) + partial, frames[frames.length - 1][0] - 0.001f);
		float[] v = QuirkKeyframes.sampleN(frames, Math.max(0f, age), QuirkFirstPersonPose.COLS);
		return v == null ? null : new QuirkFirstPersonPose.Sample(v, 1f, true);
	}
}
