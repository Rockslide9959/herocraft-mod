package com.projecthero.mod.client.flight;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projecthero.mod.client.FlightPoseHelper;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;

/**
 * The sprint-flight with both fists out in front: Shazam's (v0.17.7), shared with the Kryptonian since v0.18.11 (user: "give him the
 * same flying animations as shazam"). One instance per power holds that power's per-player blend; the pose and the first-person hands
 * are the same for both.
 */
public final class FistsForwardFlight {
	/**
	 * User (v0.17.7): "when shazam sprint flies make it so that he puts both his hands in front of him and make it so that you see the
	 * hands going in front of you in first person". Per player {prev, now}: 0..1, how far into the sprint-flight pose he is, moved
	 * linearly by 1 / {@link #BLEND_TICKS} a tick (smoothstepped when read), so it blends in and out instead of snapping.
	 * Client-only, keyed by UUID (no worlds or entities held); emptied when the level goes and trimmed to the players present.
	 */
	private final Map<UUID, float[]> blend = new HashMap<>();
	private static final float BLEND_TICKS = 5f;
	private final Predicate<Player> flying;

	/** {@code flying}: this power's own flight is on (this class adds airborne, not riding and the sprint tier). */
	public FistsForwardFlight(Predicate<Player> flying) {
		this.flying = flying;
	}

	public void clear() {
		blend.clear();
	}

	/** Sprint-flying right now: this power's flight, sprinting along forward (the shared flight's FAST tier). */
	public boolean active(Player p) {
		return flying.test(p) && !p.onGround() && !p.isPassenger() && FlightPoseHelper.tier(p) == FlightPoseHelper.Tier.FAST;
	}

	/** Once a client tick, for every player in the level. */
	public void tick(ClientLevel level) {
		Set<UUID> present = new HashSet<>();
		for (Player p : level.players()) {
			boolean on = active(p);
			float[] v = blend.get(p.getUUID());
			if (v == null) {
				if (!on) {
					continue;
				}
				v = new float[2];
				blend.put(p.getUUID(), v);
			}
			present.add(p.getUUID());
			v[0] = v[1];
			v[1] = Mth.clamp(v[1] + (on ? 1f : -1f) / BLEND_TICKS, 0f, 1f);
		}
		blend.entrySet().removeIf(e -> !present.contains(e.getKey()) || e.getValue()[0] <= 0f && e.getValue()[1] <= 0f);
	}

	/** 0..1, eased: how far into the sprint-flight pose {@code p} is. */
	public float weight(Player p, float partial) {
		float[] v = blend.get(p.getUUID());
		if (v == null) {
			return 0f;
		}
		float t = Mth.lerp(partial, v[0], v[1]);
		return t * t * (3f - 2f * t);
	}

	/**
	 * Third person: the classic flying pose. The body is already laid flat along the flight by the shared flight lean
	 * ({@code FlightPoseHelper}, which also levels the head), so in model space "straight up" (xRot -PI) is straight ahead: both arms
	 * reach along it, a touch below the head line, angled in so the fists close up in front of the face; the legs come together
	 * and trail straight behind (a little of the flight's scissor kept so it isn't stiff); a faint wind tremble on the arms.
	 * Symmetric, so a left-handed player's pose is its own mirror (the main / off arm sides are still resolved from the main arm).
	 */
	public static void pose(Player p, HumanoidModel<?> m, float w, float partial) {
		boolean right = p.getMainArm() == HumanoidArm.RIGHT;
		float t = p.tickCount + partial;
		float mainTremble = Mth.sin(t * 0.93f) * 0.012f;
		float offTremble = Mth.sin(t * 0.81f + 1.7f) * 0.012f;
		ModelPart main = right ? m.rightArm : m.leftArm;
		ModelPart off = right ? m.leftArm : m.rightArm;
		float sMain = right ? 1f : -1f;
		// zRot +: the right arm, raised, swings in toward the middle (the left one mirrored)
		lerpPart(main, w, -(float) Math.PI + 0.1f + mainTremble, 0f, sMain * ARM_IN);
		lerpPart(off, w, -(float) Math.PI + 0.1f + offTremble, 0f, -sMain * ARM_IN);
		lerpPart(m.rightLeg, w, m.rightLeg.xRot * 0.3f, 0f, 0.015f);
		lerpPart(m.leftLeg, w, m.leftLeg.xRot * 0.3f, 0f, -0.015f);
	}

	/** How far the raised arms angle in (radians): the fists end up just apart in front of the face. */
	private static final float ARM_IN = 0.2f;

	private static void lerpPart(ModelPart part, float w, float x, float y, float z) {
		part.xRot = Mth.lerp(w, part.xRot, x);
		part.yRot = Mth.lerp(w, part.yRot, y);
		part.zRot = Mth.lerp(w, part.zRot, z);
	}

	/** First-person sprint-flight hand: {x (+ = out, mirrored), y, z, xDeg, yDeg (+ = turned in), zDeg}, fist forward toward the middle. */
	// v0.17.7 (user: "please fix this first person flying pov"): the old pose stood both forearms straight up in the middle of the
	// screen like two red pillars; now each arm reaches in from its lower corner, tipped forward along the view, fists near the middle
	private static final float[] FP = { -0.15f, 0.4f, -0.25f, -38f, 18f, 0f };
	/** Where the flight hand turns about: the base of vanilla's first-person arm, low at the edge of the view (x mirrored). */
	private static final float[] FP_PIVOT = { 0.64f, -0.6f, -0.72f };
	/** How far below its place a hand starts when it rises into view (the off hand, or a hand that held an item). */
	private static final float FP_RISE = 0.75f;

	/**
	 * First person, in the hand's space before the arm is drawn: the sprint-flight hand at weight {@code w} (0..1). {@code fromBelow}:
	 * the hand wasn't on screen before (the off hand, or a hand whose item just dipped away), so it rises from under the view
	 * instead of moving over from vanilla's resting arm. A faint wind tremble on top.
	 */
	public static void firstPerson(Player p, HumanoidArm arm, float partial, float w, boolean fromBelow, PoseStack pose) {
		if (w <= 0.001f) {
			return;
		}
		float sg = arm == HumanoidArm.RIGHT ? 1f : -1f;
		float t = p.tickCount + partial;
		float tremble = Mth.sin(t * (arm == p.getMainArm() ? 0.93f : 0.81f)) * 0.006f * w;
		float drop = fromBelow ? (1f - w) * FP_RISE : 0f;
		float k = fromBelow ? 1f : w;
		pose.translate(sg * FP[0] * k, FP[1] * k - drop + tremble, FP[2] * k);
		// turned about the arm's own base (low at the edge of the view), so tipping it forward lays it along the view instead of
		// swinging the whole arm round the camera
		pose.translate(sg * FP_PIVOT[0], FP_PIVOT[1], FP_PIVOT[2]);
		pose.mulPose(Axis.YP.rotationDegrees(sg * FP[4] * k));
		pose.mulPose(Axis.XP.rotationDegrees(FP[3] * k - 25f * (fromBelow ? 1f - w : 0f)));
		pose.mulPose(Axis.ZP.rotationDegrees(sg * FP[5] * k));
		pose.translate(-sg * FP_PIVOT[0], -FP_PIVOT[1], -FP_PIVOT[2]);
	}
}
