package com.projecthero.mod.client.ironman;

import com.projecthero.mod.ironman.IronManFaceplate;
import com.projecthero.mod.ironman.suit.IronManSuitFx;
import com.projecthero.mod.ironman.suit.IronManSuitPoses;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

/**
 * v0.14.21: the body language of an Iron Man suit-up, read off the synced {@link IronManSuitFx} clocks so every viewer
 * sees it, laid over vanilla's own animation as a weighted blend.
 * <ul>
 *   <li><b>Suit-up / suit-down</b> (v0.14.28): the pose follows the piece that is building (or un-building) right now
 *       -- boots: looking down, a foot lifted then planted; leggings: wide braced stance, arms out; chestplate: arms
 *       spread, chest out, head up; helmet: hand to the face, head bowed, then the head snaps up. All of it is the pure
 *       function {@link IronManSuitPoses#sample} -- no random variants, no servo tremor -- and it is gone 0.25 s after
 *       the last piece finishes.</li>
 *   <li><b>Receive</b> (couriers / the Mark VII pod inbound): arms out, chin up, until the first piece lands.</li>
 *   <li><b>Case up / down</b> (Mark V): the right arm holds the case out in front while the left arm goes out.</li>
 *   <li><b>Faceplate beat</b>: when the visor closes the head dips and comes back up ({@value IronManSuitFx#FACEPLATE_TICKS}
 *       ticks); opening it tips the head back slightly instead.</li>
 * </ul>
 */
public final class IronManSuitUpPose {
	private static final int EASE_IN = 6;
	private static final int EASE_OUT = 5;

	private IronManSuitUpPose() {
	}

	public static void apply(Player player, HumanoidModel<?> model) {
		if (player.level() == null) {
			return;
		}
		// v0.18.7 (user): a Micro-Repeaters call has its own body language (stances by movement, anticipation of the next part,
		// impacts) -- it owns the body for the call and its fade-out; flying mid-call it only adds reactions over the flight pose
		if (IronManWalkOff.pose(player, model, Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false))) {
			model.hat.copyFrom(model.head);
			return;
		}
		boolean repeaters = MicroRepeaterPose.apply(player, model);
		IronManSuitFx fx = IronManSuitFx.of(player);
		if (fx == IronManSuitFx.EMPTY) {
			return;
		}
		float partial = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
		long now = player.level().getGameTime();
		boolean touched = false;
		if (repeaters) {
			float fa = com.projecthero.mod.ironman.SuitCloak.hides(player) ? -1f : fx.faceplateAge(now, partial); // v0.18.11: no nod for a helmet nobody sees
			if (fa >= 0f) {
				float beat = (float) Math.sin(Math.PI * fa / IronManSuitFx.FACEPLATE_TICKS);
				model.head.xRot += IronManFaceplate.isOpen(player) ? -0.16f * beat : 0.3f * beat;
				model.hat.copyFrom(model.head);
			}
			return;
		}

		IronManSuitPoses.Sample s = IronManSuitPoses.sample(fx, now, partial);
		if (s != null && s.weight() > 0.001f) {
			apply(model, s.weight(), s.key());
			touched = true;
		} else {
			float age = fx.poseAge(now, partial);
			if (age >= 0f) {
				float w = Math.min(smooth(age / EASE_IN), smooth((fx.poseTicks() - age) / EASE_OUT));
				switch (fx.poseKind()) {
					case IronManSuitFx.POSE_RECEIVE -> {
						// only until the first piece lands -- after that the per-piece pose (or nothing) takes over
						if (s == null && !anyPieceSince(fx, fx.poseStart()) && w > 0.001f) {
							arms(model, w, -0.25f, 1.05f, -0.25f, 1.05f);
							model.head.xRot = Mth.lerp(w, model.head.xRot, model.head.xRot - 0.18f);
							touched = true;
						}
					}
					case IronManSuitFx.POSE_MK5_UP, IronManSuitFx.POSE_MK5_DOWN -> {
						// v0.14.29: case out in both hands -> onto the chest -> arms out (and the reverse)
						float[] mk = com.projecthero.mod.ironman.suit.IronManMk5Suitcase.pose(
								fx.poseKind() == IronManSuitFx.POSE_MK5_UP, age);
						if (mk != null && mk[0] > 0.001f) {
							apply(model, mk[0], java.util.Arrays.copyOfRange(mk, 1, mk.length));
							touched = true;
						}
					}
					case IronManSuitFx.POSE_BRACELET_UP -> {
						// v0.15.4: arms a little out while the Mark 7 wraps on, looking down at the legs, head up to seal
						float[] bk = com.projecthero.mod.ironman.suit.IronManBraceletSuitUp.pose(age);
						if (bk != null && bk[0] > 0.001f) {
							apply(model, bk[0], java.util.Arrays.copyOfRange(bk, 1, bk.length));
							touched = true;
						}
					}
					case IronManSuitFx.POSE_PLATFORM, IronManSuitFx.POSE_PLATFORM_OFF -> {
						// v0.18.11: standing still for the Stark Gantry, arms held out while the rings run up them, the head following the work;
						// the plan (which parts, how long) comes from the sequence the player stands in
						var seq = IronManGantryBuild.sequence(player);
						boolean on = fx.poseKind() == IronManSuitFx.POSE_PLATFORM;
						var plan = seq != null ? seq.plan() : on ? com.projecthero.mod.ironman.gantry.GantryTimeline.FULL
								: com.projecthero.mod.ironman.gantry.GantryTimeline.FULL_OFF;
						float[] pk = com.projecthero.mod.ironman.gantry.GantryTimeline.pose(seq != null ? seq.frameAt(partial) : age, plan,
								IronManGantryPlates.armsRound(player));
						if (pk[0] > 0.001f) {
							apply(model, pk[0], java.util.Arrays.copyOfRange(pk, 1, pk.length));
							// held out, his arms would turn into his chest: their joints move out a touch (the arms reach for them there)
							float out = pk[0] * com.projecthero.mod.ironman.gantry.GantryFilm.shoulders(plan.film(seq != null ? seq.frameAt(partial) : age), plan, IronManGantryPlates.armsRound(player));
							model.rightArm.x -= out;
							model.leftArm.x += out;
							touched = true;
						}
					}
					case IronManSuitFx.POSE_MK1_BUILD, IronManSuitFx.POSE_MANUAL_UP, IronManSuitFx.POSE_MK1_OFF,
							IronManSuitFx.POSE_SLEEK_OFF, IronManSuitFx.POSE_WORKSHOP_OFF -> {
						// v0.15.15: the C removals (Mark 1 by hand, Marks 2-7 retracting) use the same keyed pose
						// v0.15.11: the suit put on by hand -- the hammer / wrench work, sitting for the Mark 1's boots
						if (IronManManualSuitUpPose.apply(player, model)) {
							touched = true;
						}
					}
					case IronManSuitFx.POSE_CASE_UP, IronManSuitFx.POSE_CASE_DOWN -> {
						if (w > 0.001f) {
							arms(model, w, -1.05f, 0.05f, -0.2f, 0.75f);
							touched = true;
						}
					}
					default -> {
						com.projecthero.mod.ironman.suit.PortableForm form = IronManPortableClient.form(player);
						float frame = IronManPortableClient.frame(player, partial);
						if (form != null && AttachePlates.film(form) && !Float.isNaN(frame)) {
							// v0.18.11: the suitcase film, its pose worked out to the frame (the pieces are placed with the same one)
							boolean up = AttachePlates.up(form);
							float at = AttachePlates.age(form, frame), film = com.projecthero.mod.ironman.suit.AttacheFilm.film(up, at),
									pick = com.projecthero.mod.ironman.suit.AttacheFilm.pick(up, at),
									ease = Math.min(Mth.clamp(at / 4f, 0f, 1f), Mth.clamp((form.beats().total() - at) / 4f, 0f, 1f));
							apply(model, ease, com.projecthero.mod.ironman.suit.AttacheFilm.key(film, pick, AttachePlates.own(player)));
							float bend = com.projecthero.mod.ironman.suit.AttacheFilm.bend(film, pick);
							if (Math.abs(bend) > 0.001f) {
								com.projecthero.mod.client.HipBend.pitch(model, 1f, bend);
							}
							touched = true;
						} else {
							// v0.16.7 (user) Era II: a portable form's own body-pose keys (PortableForm#pose)
							float[] pk = IronManPortableClient.pose(player, partial);
							if (pk != null && pk[0] > 0.001f) {
								apply(model, pk[0], java.util.Arrays.copyOfRange(pk, 1, pk.length));
								touched = true;
							}
						}
					}
				}
			}
		}

		float fa = com.projecthero.mod.ironman.SuitCloak.hides(player) ? -1f : fx.faceplateAge(now, partial); // v0.18.11: no nod for a helmet nobody sees
		if (fa >= 0f) {
			float beat = (float) Math.sin(Math.PI * fa / IronManSuitFx.FACEPLATE_TICKS);
			model.head.xRot += IronManFaceplate.isOpen(player) ? -0.16f * beat : 0.3f * beat;
			touched = true;
		}
		if (touched) {
			model.hat.copyFrom(model.head);
		}
	}

	private static boolean anyPieceSince(IronManSuitFx fx, long since) {
		for (int bit = 0; bit < 4; bit++) {
			if (fx.assembling(bit) && fx.start(bit) >= since && fx.start(bit) > 0L) {
				return true;
			}
		}
		return false;
	}

	/** Blend every limb and the head toward {@code k} by {@code w}. */
	private static void apply(HumanoidModel<?> model, float w, float[] k) {
		model.rightArm.xRot = Mth.lerp(w, model.rightArm.xRot, k[IronManSuitPoses.RAX]);
		model.rightArm.yRot = Mth.lerp(w, model.rightArm.yRot, k[IronManSuitPoses.RAY]);
		model.rightArm.zRot = Mth.lerp(w, model.rightArm.zRot, k[IronManSuitPoses.RAZ]);
		model.leftArm.xRot = Mth.lerp(w, model.leftArm.xRot, k[IronManSuitPoses.LAX]);
		model.leftArm.yRot = Mth.lerp(w, model.leftArm.yRot, k[IronManSuitPoses.LAY]);
		model.leftArm.zRot = Mth.lerp(w, model.leftArm.zRot, k[IronManSuitPoses.LAZ]);
		model.rightLeg.xRot = Mth.lerp(w, model.rightLeg.xRot, k[IronManSuitPoses.RLX]);
		model.rightLeg.zRot = Mth.lerp(w, model.rightLeg.zRot, k[IronManSuitPoses.RLZ]);
		model.leftLeg.xRot = Mth.lerp(w, model.leftLeg.xRot, k[IronManSuitPoses.LLX]);
		model.leftLeg.zRot = Mth.lerp(w, model.leftLeg.zRot, k[IronManSuitPoses.LLZ]);
		model.head.xRot = Mth.lerp(w, model.head.xRot, k[IronManSuitPoses.HX]);
		model.head.yRot = Mth.lerp(w * 0.8f, model.head.yRot, k[IronManSuitPoses.HY]);
	}

	/** Blend both arms toward (pitch, outward roll); the left arm's roll is mirrored. */
	private static void arms(HumanoidModel<?> model, float w, float rPitch, float rRoll, float lPitch, float lRoll) {
		model.rightArm.xRot = Mth.lerp(w, model.rightArm.xRot, rPitch);
		model.rightArm.yRot = Mth.lerp(w, model.rightArm.yRot, 0f);
		model.rightArm.zRot = Mth.lerp(w, model.rightArm.zRot, rRoll);
		model.leftArm.xRot = Mth.lerp(w, model.leftArm.xRot, lPitch);
		model.leftArm.yRot = Mth.lerp(w, model.leftArm.yRot, 0f);
		model.leftArm.zRot = Mth.lerp(w, model.leftArm.zRot, -lRoll);
	}

	private static float smooth(float x) {
		x = Mth.clamp(x, 0f, 1f);
		return x * x * (3f - 2f * x);
	}
}
