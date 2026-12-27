package com.projecthero.mod.client.ironman;

import java.util.HashMap;
import java.util.Map;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.client.render.JointedLimbs;
import com.projecthero.mod.ironman.suit.MicroRepeaterCall;
import com.projecthero.mod.ironman.suit.MicroRepeaterSchedule;
import com.projecthero.mod.ironman.suit.MicroRepeaterSchedule.Part;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7 (user: "add animations for the players body reacting to the suit attaching itself to the player, animations for which
 * piece is flying to the player next, animations for if the player is calling the suit while falling or calling the suit while
 * running or jumping or standing still ... multiple different variations ... work seamlessly with one another, make a version of
 * the animations with bent limbs and one without. right now the player is kinda just frozen in one pose"): the body language of a
 * Subdermal Micro-Repeaters call, from the Mark 42 suit-up clips in Iron Man 3. Replaces the frozen arms-out receive pose for these
 * calls only (Gantry and every other suit-up keep {@link IronManSuitUpPose}).
 *
 * <p>Everything is read from the synced call timetable ({@link MicroRepeaterSchedule.Timing}) and the player's own movement, so every
 * viewer sees the same thing, and layered over vanilla's animation -- the player keeps full control (running, jumping, falling):
 * <ol>
 *   <li><b>Stance</b>, blended by movement state (eased weights, never a snap): standing (three variations picked by the call's seed:
 *       <i>catch</i> -- arms out, forearms forward, the MK42 test; <i>brace</i> -- a guarded half crouch, the Malibu attack;
 *       <i>defiant</i> -- chest out, arms a little back, the escape-scene walk), running (<i>sprint</i> -- bent pumping arms;
 *       <i>shield</i> -- hunched, one forearm up over the face; <i>reach</i> -- arms held out, the corridor walk), jumping (<i>tuck</i>
 *       / <i>spread</i>), falling (tumbling and flailing, spreading out to catch the parts once they are in the air), hovering on the
 *       boot thrusters (legs together, arms down and out) and flying (the flight pose; only reactions on top).</li>
 *   <li><b>Anticipation</b>: the head (and a little of the torso) smoothly watches each part fly in and the limb it lands on gets
 *       ready -- the arm reaches toward an incoming gauntlet, a foot lifts for its boot, the chest braces for the chest plate, the
 *       head bows for the helmet and comes up for the faceplate.</li>
 *   <li><b>Impact</b>: a jolt sized to the part ({@link MicroRepeaterSchedule#impactWeight}) -- the chest knocks the body back and
 *       dips it, the back shoves it forward, a gauntlet throws its arm back, a boot stamps (round 2: all small, no tremor) and
 *       an eased settle back into the current stance. Standing, a gauntlet is looked at once it has wrapped on (the
 *       hand comes up, Tony checking it in the clip), and the finished suit squares its shoulders.</li>
 * </ol>
 * <b>Bent / Straight</b> ({@link RepeaterPoseSettings}): every pose is written once with elbow / knee flex; Bent hands it to
 * {@link JointedLimbs} (the shared elbow / knee renderer), Straight folds the flex into the shoulder / hip angle so the hand or foot
 * ends up about where the bent limb puts it. Straight legs stay under the hips (v0.18.11, user: "i dont want the legs to be spread out
 * like this"): the hips never dip and the outward leg angle is capped ({@link #LEG_OUT_GROUND} / {@link #LEG_OUT_AIR}).
 *
 * <p>Client-only per-player state (eased movement weights and the last timetable, for the fade-out after the call ends) is keyed by
 * entity id and cleared on disconnect ({@link #clear}).
 */
public final class MicroRepeaterPose {
	// ---------------------------------------------------------------- channels
	/** Torso pitch (+ = forward), yaw, roll (rad, about the hips); dip (px the hips drop). */
	static final int TP = 0, TY = 1, TR = 2, DIP = 3;
	/** Head pitch / yaw / roll. */
	static final int HX = 4, HY = 5, HZ = 6;
	/** Right arm x / y / z, right elbow flex; left arm x / y / z, left elbow flex. */
	static final int RAX = 7, RAY = 8, RAZ = 9, REL = 10, LAX = 11, LAY = 12, LAZ = 13, LEL = 14;
	/** Right leg x / z, right knee flex; left leg x / z, left knee flex. */
	static final int RLX = 15, RLZ = 16, RKN = 17, LLX = 18, LLZ = 19, LKN = 20;
	static final int N = 21;

	/** Ease-in at the start of a call and fade-out after it ends (ticks). */
	private static final float EASE_IN = 6f, FADE_OUT = 9f;
	/** How fast the movement weights follow the player (per tick, exponential). */
	private static final float STATE_RATE = 0.28f;
	/** Anticipation starts this long before a part lands (at most its flight); a rescued part's shorter. */
	private static final float LEAD = 16f, LEAD_RESCUE = 7f;
	/** An impact rings this long. */
	private static final float IMPACT_TICKS = 20f;
	/**
	 * v0.18.7 round 2 (user: "it looks like the character is dancing and shaking ... the body reactions should be more subtle"):
	 * impacts at 35 % of round 1, limb readying at about half on a squared time ramp.
	 */
	private static final float IMPACT_SCALE = 0.35f, READY_SCALE = 0.5f;
	/**
	 * The head's watch ("the players head should watch every piece ... shouldnt snap from piece to piece"): a critically damped
	 * spring (rad / tick natural rate) with a turn-rate cap, chasing the in-flight position of the next part every frame.
	 */
	private static final float LOOK_RATE = 0.28f, LOOK_MAX_TURN = 0.14f;
	/** Neck limits; past the yaw limit the torso turns a little. */
	private static final float NECK_YAW = 1.1f, NECK_PITCH = 0.8f;
	/** Straight limbs: share of the elbow / knee flex folded into the shoulder / hip angle. */
	private static final float STRAIGHT_ELBOW = 0.55f, STRAIGHT_KNEE = 0.5f;

	/** Straight limbs: the most a leg opens outward on the ground / in the air (rad); approached softly, so it never snaps. */
	private static final float LEG_OUT_GROUND = 0.08f, LEG_OUT_AIR = 0.12f;
	/** The most the head tips toward a shoulder, seen from the front (rad): looking far to the side and down reads as a broken neck. */
	private static final float HEAD_LEAN = 0.26f;

	private static final Map<Integer, Track> TRACKS = new HashMap<>();
	/** Films / checks only: -1 = the call's seed picks the variations; 0..2 forces stand / run variant n (jump n % 2). */
	public static volatile int forceVariant = -1;

	private MicroRepeaterPose() {
	}

	public static void clear() {
		TRACKS.clear();
	}

	/** Per player: eased movement weights and the timetable kept for the fade-out. */
	private static final class Track {
		float lastT = Float.NaN;
		float stand = 1f, run, jump, fall, hover, fly;
		MicroRepeaterSchedule.Timing timing;
		long start;
		long seed;
		int situation;
		float endAge = -1f;
		/** The expected landings of the parts now coming on (call ages, -1 = not yet), and the age they were worked out at. */
		final float[] guess = new float[MicroRepeaterSchedule.COUNT];
		long guessAt = Long.MIN_VALUE;
		/** How much the call has the body: 0 while the suit is still far off, 1 once its parts are round the player. */
		float ready;
		float readyT = Float.NaN;
		float fallTime;
		int lastShake = Integer.MIN_VALUE;
		/** The watching head: spring position / velocity (yaw, pitch; model space, rad) and the time it was last stepped. */
		float lookYaw, lookPitch, lookVYaw, lookVPitch;
		float lookT = Float.NaN;
		/** The latest call age drawn (kept monotonic across small clock corrections). */
		float lastAge = -Float.MAX_VALUE;
	}

	/** Two-layer accumulator: absolute targets (weighted) and additive offsets. */
	private static final class Acc {
		final float[] sum = new float[N], w = new float[N];

		void set(int c, float v, float weight) {
			if (weight > 1e-4f) {
				sum[c] += v * weight;
				w[c] += weight;
			}
		}

		float apply(int c, float base) {
			return w[c] <= 1e-4f ? base : Mth.lerp(Math.min(1f, w[c]), base, sum[c] / w[c]);
		}
	}

	// ================================================================ entry

	/**
	 * Called from {@link IronManSuitUpPose#apply} (the model's setupAnim TAIL). True while a Micro-Repeaters call (or its fade-out)
	 * owns the body, so the generic suit-up pose stays out of it.
	 */
	public static boolean apply(Player player, HumanoidModel<?> model) {
		if (player.level() == null) {
			return false;
		}
		MicroRepeaterCall.State st = MicroRepeaterCall.shown(player);
		Track tr = TRACKS.get(player.getId());
		float partial = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
		long now = player.level().getGameTime();
		if (st != null) {
			if (tr == null || tr.start != st.start() || tr.endAge >= 0f) {
				if (tr == null || tr.start != st.start()) {
					tr = new Track();
					TRACKS.put(player.getId(), tr);
				}
				tr.endAge = -1f;
			}
			tr.start = st.start();
			tr.seed = st.seed();
			tr.situation = st.situation();
			tr.timing = expecting(player, tr, st, now - st.start());
		} else if (tr == null || tr.timing == null) {
			return false;
		}
		float age = now - tr.start + partial;
		// a server time sync can set the client's clock back a tick or two: hold the pose rather than replay those ticks (a
		// visible flick back and forth)
		if (age < tr.lastAge && age > tr.lastAge - 40f) {
			age = tr.lastAge;
		}
		tr.lastAge = age;
		if (st == null && tr.endAge < 0f) {
			tr.endAge = age;
		}
		// v0.18.11: a suit on its way from far off changes nothing yet -- the body gets ready as the parts come close
		SuitFlightClient.Flight fl = SuitFlightClient.of(player.getId());
		boolean close = tr.endAge >= 0f || st != null && st.dock() >= 0;
		if (!close && fl != null && !fl.waiting()) {
			for (int i = 0; i < MicroRepeaterSchedule.COUNT && !close; i++) {
				close = !fl.landed(i) && fl.pos(i, partial).distanceToSqr(player.position()) < 14 * 14;
			}
		}
		float step = Float.isNaN(tr.readyT) ? 0f : Mth.clamp(age - tr.readyT, 0f, 3f);
		tr.readyT = age;
		tr.ready = Mth.clamp(tr.ready + (close ? step : -step) / (EASE_IN + 2f), 0f, 1f);
		if (tr.ready <= 0f && tr.endAge < 0f) {
			return false;
		}
		float global = smooth(tr.ready);
		if (tr.endAge >= 0f) {
			float out = 1f - smooth((age - tr.endAge) / FADE_OUT);
			if (out <= 0.001f) {
				TRACKS.remove(player.getId());
				return false;
			}
			global *= out;
		}
		updateState(player, tr, now + partial, st != null);
		if (player.isSleeping() || player.isPassenger() || player.isVisuallySwimming() || player.isFallFlying()) {
			global *= 0.25f;
		}
		Pose p = new Pose(player, model, tr, age, partial, global);
		p.compute();
		p.write();
		return true;
	}

	/**
	 * v0.18.11: when the parts that are about to go on will probably land -- from how far each still has to go and how fast it is coming --
	 * so the body readies itself for them as it did when they came on a clock. Kept steady between ticks: a guess is only moved gently.
	 */
	private static MicroRepeaterSchedule.Timing expecting(Player player, Track tr, MicroRepeaterCall.State st, long age) {
		SuitFlightClient.Flight f = SuitFlightClient.of(player.getId());
		if (tr.guessAt != age) {
			tr.guessAt = age;
			for (int i = 0; i < tr.guess.length; i++) {
				if (f == null || st.landed().get(i) >= 0 || !f.docking(i)) {
					tr.guess[i] = -1f;
					continue;
				}
				double d = f.pos(i, 0f).distanceTo(f.wearer(0f).add(0, player.getBbHeight() * 0.55, 0));
				float at = age + (float) Math.max(1.0, (d - 0.4) / 0.45);
				tr.guess[i] = tr.guess[i] < 0f ? at : tr.guess[i] + (at - tr.guess[i]) * 0.35f;
			}
		}
		return st.timing().expecting(tr.guess);
	}

	/** Eases the movement weights toward what the player is doing right now. */
	private static void updateState(Player player, Track tr, float t, boolean live) {
		float dt = Float.isNaN(tr.lastT) ? 100f : Math.max(0f, Math.min(5f, t - tr.lastT));
		tr.lastT = t;
		boolean flying = player.getAttachedOrElse(ModAttachments.IRON_MAN_FLYING, false);
		boolean ground = player.onGround() || player.isInWater() && !player.isVisuallySwimming();
		double vy = player.getY() - player.yo;
		float speed = player.walkAnimation.speed();
		float tStand = 0, tRun = 0, tJump = 0, tFall = 0, tHover = 0, tFly = 0;
		if (flying) {
			tFly = 1;
		} else if (!ground && live && vy < -0.28 && MicroRepeaterCall.bootsOnline(player)) { // the boots braking a fall (v0.18.11: not a jump)
			tHover = 1;
		} else if (!ground) {
			if (vy < -0.28 || player.fallDistance > 2.0f) {
				tFall = 1;
			} else {
				tJump = 1;
			}
		} else {
			tRun = smooth((speed - 0.12f) / 0.35f);
			tStand = 1f - tRun;
		}
		if (tFall > 0.5f) {
			tr.fallTime += dt;
		} else if (tr.fall < 0.05f) {
			tr.fallTime = 0f;
		}
		float k = 1f - (float) Math.exp(-STATE_RATE * dt);
		tr.stand += (tStand - tr.stand) * k;
		tr.run += (tRun - tr.run) * k;
		tr.jump += (tJump - tr.jump) * k;
		tr.fall += (tFall - tr.fall) * k;
		tr.hover += (tHover - tr.hover) * k;
		tr.fly += (tFly - tr.fly) * k;
	}

	// ================================================================ one frame

	private static final class Pose {
		final Player player;
		final HumanoidModel<?> model;
		final Track tr;
		final MicroRepeaterSchedule.Timing t;
		final float age, partial, g;
		final boolean bent = RepeaterPoseSettings.bent();
		/** Vanilla (and earlier poses') values, read once. */
		final float[] base = new float[N];
		final Acc stance = new Acc(), ready = new Acc();
		final float[] add = new float[N];
		final int standV, runV, jumpV;

		Pose(Player player, HumanoidModel<?> model, Track tr, float age, float partial, float g) {
			this.player = player;
			this.model = model;
			this.tr = tr;
			this.t = tr.timing;
			this.age = age;
			this.partial = partial;
			this.g = g;
			long h = tr.seed * 0x9E3779B97F4A7C15L;
			h ^= h >>> 29;
			int sv = (int) Long.remainderUnsigned(h >>> 7, 3);
			if (tr.situation == MicroRepeaterSchedule.COMBAT && sv == 2) {
				sv = 1; // in a fight: no chest-out posing, guard up
			}
			int rv = (int) Long.remainderUnsigned(h >>> 19, 3), jv = (int) Long.remainderUnsigned(h >>> 37, 2);
			if (forceVariant >= 0) {
				sv = forceVariant % 3;
				rv = forceVariant % 3;
				jv = forceVariant % 2;
			}
			this.standV = sv;
			this.runV = rv;
			this.jumpV = jv;
			base[HX] = model.head.xRot;
			base[HY] = model.head.yRot;
			base[HZ] = model.head.zRot;
			base[RAX] = model.rightArm.xRot;
			base[RAY] = model.rightArm.yRot;
			base[RAZ] = model.rightArm.zRot;
			base[LAX] = model.leftArm.xRot;
			base[LAY] = model.leftArm.yRot;
			base[LAZ] = model.leftArm.zRot;
			base[RLX] = model.rightLeg.xRot;
			base[RLZ] = model.rightLeg.zRot;
			base[LLX] = model.leftLeg.xRot;
			base[LLZ] = model.leftLeg.zRot;
		}

		// ------------------------------------------------ helpers (side s: +1 right, -1 left)

		int ax(int s) {
			return s > 0 ? RAX : LAX;
		}

		/** An arm target in {@code acc}: pitch, yaw (mirrored), outward roll (mirrored), elbow flex. */
		void arm(Acc acc, int s, float x, float y, float out, float elbow, float w) {
			int c = ax(s);
			acc.set(c, x, w);
			acc.set(c + 1, y * s, w);
			acc.set(c + 2, out * s, w);
			acc.set(c + 3, elbow, w);
		}

		void armAdd(int s, float x, float y, float out, float elbow) {
			int c = ax(s);
			add[c] += x;
			add[c + 1] += y * s;
			add[c + 2] += out * s;
			add[c + 3] += elbow;
		}

		int lx(int s) {
			return s > 0 ? RLX : LLX;
		}

		void leg(Acc acc, int s, float x, float out, float knee, float w) {
			int c = lx(s);
			acc.set(c, x, w);
			acc.set(c + 1, out * s, w);
			acc.set(c + 2, knee, w);
		}

		void legAdd(int s, float x, float out, float knee) {
			int c = lx(s);
			add[c] += x;
			add[c + 1] += out * s;
			add[c + 2] += knee;
		}

		static int side(Part p) {
			return switch (p) {
				case RIGHT_SHOULDER, RIGHT_GAUNTLET, RIGHT_HIP, RIGHT_BOOT -> 1;
				case LEFT_SHOULDER, LEFT_GAUNTLET, LEFT_HIP, LEFT_BOOT -> -1;
				default -> 0;
			};
		}

		// ------------------------------------------------ the frame

		void compute() {
			stances();
			anticipation();
			watch();
			impacts();
			finish();
		}

		/** Breathing / idle life, so a held stance never reads as frozen. */
		float breathe(float rate, float phase) {
			return Mth.sin(age * rate + phase);
		}

		void stances() {
			float sw = tr.stand, rw = tr.run, jw = tr.jump, fw = tr.fall, hw = tr.hover;
			// --- standing still: three variations
			if (sw > 0.001f) {
				float b = breathe(0.12f, 0f);
				switch (standV) {
					case 0 -> { // catch: arms out, forearms forward, open to the parts (the MK42 test)
						for (int s = -1; s <= 1; s += 2) {
							arm(stance, s, -0.42f + 0.03f * b, 0.1f, 0.92f + 0.04f * b, 0.8f, sw);
							leg(stance, s, 0f, 0.1f, 0.12f, sw);
						}
						add[HX] -= 0.12f * sw;
						add[TP] -= 0.04f * sw;
					}
					case 1 -> { // brace: guarded half crouch, fists up (the Malibu attack)
						for (int s = -1; s <= 1; s += 2) {
							arm(stance, s, -0.78f + 0.03f * b, -0.25f, 0.28f, 1.3f, sw);
						}
						leg(stance, 1, -0.12f, 0.08f, 0.2f, sw);
						leg(stance, -1, 0.12f, 0.08f, 0.2f, sw);
						add[TP] += 0.22f * sw;
						add[DIP] += (1.3f + 0.15f * b) * sw;
						add[HX] -= 0.2f * sw;
					}
					default -> { // defiant: chest out, arms a little back and out (the escape-scene walk)
						for (int s = -1; s <= 1; s += 2) {
							arm(stance, s, 0.14f + 0.02f * b, 0f, 0.3f, 0.25f, sw);
							leg(stance, s, 0f, 0.07f, 0.05f, sw);
						}
						add[TP] -= (0.08f + 0.015f * b) * sw;
						add[HX] -= 0.1f * sw;
					}
				}
			}
			// --- running: the legs stay vanilla's run, the arms and torso change
			if (rw > 0.001f) {
				switch (runV) {
					case 0 -> { // sprint through it: bent pumping arms, leaning in
						add[REL] += 1.15f * rw;
						add[LEL] += 1.15f * rw;
						add[TP] += 0.16f * rw;
					}
					case 1 -> { // shield: hunched, the left forearm up over the face, the right swinging
						arm(stance, -1, -1.5f, -0.55f, 0.2f, 1.45f, rw); // (negative yaw = inward, across the face)
						add[REL] += 0.6f * rw;
						add[TP] += 0.3f * rw;
						add[HX] -= 0.22f * rw;
					}
					default -> { // reach: arms held out from the sides, a short swing (the corridor walk)
						for (int s = -1; s <= 1; s += 2) {
							arm(stance, s, -0.12f + 0.3f * base[ax(s)], 0f, 0.45f, 0.35f, rw * 0.9f);
						}
						add[TP] += 0.05f * rw;
					}
				}
			}
			// --- jumping
			if (jw > 0.001f) {
				if (jumpV == 0) { // tuck
					leg(stance, 1, -0.8f, 0.05f, 1.4f, jw);
					leg(stance, -1, -0.35f, 0.05f, 0.9f, jw);
					for (int s = -1; s <= 1; s += 2) {
						arm(stance, s, -0.95f, 0f, 0.5f, 0.6f, jw);
					}
				} else { // spread
					for (int s = -1; s <= 1; s += 2) {
						arm(stance, s, -0.2f, 0f, 1.35f, 0.3f, jw);
						leg(stance, s, 0.05f, 0.12f, 0.4f, jw);
					}
				}
			}
			// --- falling: tumble and flail, then spread out to catch the parts
			if (fw > 0.001f) {
				float spread = tr.ready * 0.75f + smooth(tr.fallTime / 30f) * 0.25f;
				float tumble = (1f - spread) * fw, star = spread * fw;
				// round 2: a slow, loose flail (half the swing, about 60 % of the speed of round 1), not a windmill
				float a = age;
				arm(stance, 1, -1.3f + 0.45f * Mth.sin(a * 0.33f), 0f, 0.85f + 0.2f * Mth.sin(a * 0.25f), 0.6f + 0.25f * Mth.sin(a * 0.4f), tumble);
				arm(stance, -1, -1.3f + 0.45f * Mth.sin(a * 0.33f + 3.1f), 0f, 0.85f + 0.2f * Mth.sin(a * 0.25f + 2f),
						0.6f + 0.25f * Mth.sin(a * 0.4f + 2.5f), tumble);
				leg(stance, 1, 0.18f * Mth.sin(a * 0.35f), 0.12f, 0.6f + 0.2f * Mth.sin(a * 0.35f + 1f), tumble);
				leg(stance, -1, 0.18f * Mth.sin(a * 0.35f + 3f), 0.12f, 0.6f + 0.2f * Mth.sin(a * 0.35f + 4f), tumble);
				add[TP] += 0.1f * Mth.sin(a * 0.2f) * tumble;
				float flutter = 0.015f * Mth.sin(a * 0.9f);
				for (int s = -1; s <= 1; s += 2) {
					arm(stance, s, -0.35f + flutter * s, 0f, 1.45f, 0.45f, star);
					leg(stance, s, 0.15f, 0.12f, 0.55f, star);
				}
				add[TP] -= 0.15f * star;
				add[HX] += 0.35f * star; // looking down at the ground rushing up
			}
			// --- hovering on the boot thrusters
			if (hw > 0.001f) {
				float bob = breathe(0.18f, 0f);
				for (int s = -1; s <= 1; s += 2) {
					arm(stance, s, 0.08f + 0.03f * bob, 0f, 0.42f, 0.2f, hw);
					leg(stance, s, 0.05f + 0.03f * bob * s, 0.03f, 0.1f, hw);
				}
			}
		}

		// ------------------------------------------------ anticipation: which part comes next

		/** How much the watching head gives way this frame (the helmet bow takes the head over). */
		float lookGive = 1f;

		void anticipation() {
			float limbs = 1f - 0.75f * tr.run; // running keeps its legs; arms still reach
			for (Part p : MicroRepeaterSchedule.PARTS) {
				float arrive = t.arrive(p);
				float lead = Math.min(t.approach(p), t.rescued(p) ? LEAD_RESCUE : LEAD);
				if (age < arrive - lead || age > arrive + 8f) {
					continue;
				}
				float a = smooth((age - (arrive - lead)) / lead) * (1f - smooth((age - arrive) / 8f));
				if (a <= 0.001f) {
					continue;
				}
				Vector3f d = pieceDir(p);
				float bowA = a; // the helmet's bow keeps its full timing; limbs are calmer
				// calmer limbs, and a part far off still barely moves its limb (a squared ramp: purely time-based, so nothing jumps
				// when the part before it lands and this one becomes "next")
				a = a * a * READY_SCALE;
				int s = side(p);
				float airLegs = tr.stand + tr.jump + tr.hover + tr.fall * 0.6f;
				switch (p) {
					case RIGHT_GAUNTLET, LEFT_GAUNTLET -> {
						// reach for it: the arm points at the gauntlet, hand open (Tony's raised arm in the escape scene)
						Vector3f sh = new Vector3f(-5f * s, 2f, 0f);
						Vector3f to = d == null ? new Vector3f(-0.6f * s, -0.3f, -0.7f) : piece(p, sh);
						if (to.z > 0.35f) {
							to.z = 0.35f;
						}
						to.normalize();
						float x = (float) Math.asin(Mth.clamp(to.z, -1f, 1f));
						float z = (float) Math.atan2(-to.x, to.y);
						if (!bent) {
							x += 0.35f * STRAIGHT_ELBOW; // the elbow flex below is folded back in: keep the aim
						}
						int c = ax(s);
						ready.set(c, x, a * 0.95f);
						ready.set(c + 1, 0f, a * 0.95f);
						ready.set(c + 2, z, a * 0.95f);
						ready.set(c + 3, 0.35f, a * 0.95f);
						add[TY] += 0.08f * s * a;
					}
					case RIGHT_SHOULDER, LEFT_SHOULDER -> {
						arm(ready, s, -0.15f, 0f, 0.6f, 0.3f, a * 0.7f);
						add[TR] -= 0.05f * s * a;
					}
					case CHEST -> {
						for (int k = -1; k <= 1; k += 2) {
							arm(ready, k, 0.45f, 0f, 0.62f, 0.5f, a * 0.8f);
						}
						add[TP] -= 0.14f * a;
						legAdd(1, 0.16f * a * airLegs, 0f, 0f);
						legAdd(-1, -0.1f * a * airLegs, 0f, 0f);
					}
					case BACK -> {
						for (int k = -1; k <= 1; k += 2) {
							arm(ready, k, -0.45f, 0f, 0.22f, 0.85f, a * 0.6f);
						}
						add[TP] += 0.14f * a;
					}
					case RIGHT_HIP, LEFT_HIP -> {
						legAdd(s, 0f, 0.22f * a * limbs, 0f);
						armAdd(s, 0f, 0f, 0.2f * a, 0f);
					}
					case RIGHT_BOOT, LEFT_BOOT -> {
						// lift the foot into it, arms out for balance; the other knee softens
						float w = a * Math.min(1f, airLegs) * limbs;
						if (bent) {
							leg(ready, s, -0.75f, 0.04f, 1.25f, w);
							leg(ready, -s, 0.05f, 0.04f, 0.28f, w * 0.7f);
						} else {
							leg(ready, s, -0.5f, 0.06f, 0f, w);
						}
						armAdd(1, 0f, 0f, 0.25f * a, 0f);
						armAdd(-1, 0f, 0f, 0.25f * a, 0f);
					}
					case HELMET -> {
						// look at it, then bow the head into it for the last few ticks
						// (a gentle nod now: 0.22 rad instead of 0.35)
						float bow = smooth((age - (arrive - 6f)) / 6f);
						ready.set(HX, 0.22f, bowA * bow * 0.8f);
						lookGive = Math.min(lookGive, 1f - 0.8f * bowA * bow);
					}
					case FACEPLATE -> {
						ready.set(HX, -0.08f, a * 0.8f);
						for (int k = -1; k <= 1; k += 2) {
							arm(ready, k, 0.05f, 0f, 0.25f, 0.18f, a * 0.4f);
						}
					}
				}
			}
		}

		/**
		 * The head watches the parts fly in: every frame it chases where the next part still in the air is drawn right now (a part
		 * about to land hands over to the one after it a moment early, so the gaze is already gliding on), through a critically
		 * damped spring with a turn-rate cap -- it never snaps, and two parts close together are glided between. With nothing in
		 * the air it eases back to where the player is looking. Neck-limited; past the yaw limit the torso turns a little.
		 */
		void watch() {
			Part target = null;
			float best = Float.MAX_VALUE;
			for (Part p : MicroRepeaterSchedule.PARTS) {
				float arrive = t.arrive(p);
				if (age < arrive - 2.5f && arrive < best && MicroRepeaterClient.flyingPos(player, p, partial) != null) {
					best = arrive;
					target = p;
				}
			}
			float ty = base[HY], tx = base[HX];
			if (target != null && tr.endAge < 0f) {
				Vector3f d = pieceDir(target);
				if (d != null) {
					ty = Mth.clamp((float) Math.atan2(-d.x, -d.z), -NECK_YAW - 0.9f, NECK_YAW + 0.9f);
					tx = Mth.clamp((float) Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)), -NECK_PITCH, NECK_PITCH);
				}
			}
			// step the spring by the time since the last frame (several renders of one frame step it once)
			float now = age;
			// (the client's game time can step back a tick or two on a server time sync: that only pauses the spring -- a reset
			// there snapped the head back to the player's own look)
			if (Float.isNaN(tr.lookT) || now < tr.lookT - 40f) {
				tr.lookYaw = base[HY];
				tr.lookPitch = base[HX];
				tr.lookVYaw = tr.lookVPitch = 0f;
				tr.lookT = now;
			}
			float dt = Mth.clamp(now - tr.lookT, 0f, 3f);
			tr.lookT = now;
			while (dt > 1e-4f) {
				float h = Math.min(0.5f, dt);
				dt -= h;
				float ey = Mth.wrapDegrees((ty - tr.lookYaw) * Mth.RAD_TO_DEG) * Mth.DEG_TO_RAD;
				float ex = tx - tr.lookPitch;
				tr.lookVYaw += (LOOK_RATE * LOOK_RATE * ey - 2f * LOOK_RATE * tr.lookVYaw) * h;
				tr.lookVPitch += (LOOK_RATE * LOOK_RATE * ex - 2f * LOOK_RATE * tr.lookVPitch) * h;
				tr.lookVYaw = Mth.clamp(tr.lookVYaw, -LOOK_MAX_TURN, LOOK_MAX_TURN);
				tr.lookVPitch = Mth.clamp(tr.lookVPitch, -LOOK_MAX_TURN, LOOK_MAX_TURN);
				tr.lookYaw += tr.lookVYaw * h;
				tr.lookPitch += tr.lookVPitch * h;
			}
			float hy = Mth.clamp(tr.lookYaw, -NECK_YAW, NECK_YAW);
			float w = (0.85f - 0.45f * tr.fly) * lookGive;
			ready.set(HX, tr.lookPitch, w);
			ready.set(HY, hy, w);
			add[TY] += (Mth.clamp(tr.lookYaw - hy, -0.6f, 0.6f) * 0.5f + 0.1f * hy) * w;
		}

		/** Unit direction from the head to part {@code p} where it is drawn now (model space, y down), or null. */
		Vector3f pieceDir(Part p) {
			Vector3f v = piece(p, new Vector3f(0f, -4f, 0f));
			return v == null ? null : v.normalize();
		}

		/** Part {@code p}'s position relative to {@code from} (px, model space), or null when it is not in the air yet. */
		Vector3f piece(Part p, Vector3f from) {
			Vec3 w = MicroRepeaterClient.flyingPos(player, p, partial);
			if (w == null) {
				return null;
			}
			Vec3 feet = player.getPosition(partial);
			float yaw = Mth.rotLerp(partial, player.yBodyRotO, player.yBodyRot);
			Vector3f v = new Vector3f((float) (w.x - feet.x), (float) (w.y - feet.y), (float) (w.z - feet.z));
			v.rotateY(-(float) Math.toRadians(180f - yaw));
			v.mul(-1f, -1f, 1f);
			v.div(0.9375f * player.getScale());
			v.y += 1.501f;
			v.mul(16f);
			return v.sub(from);
		}

		// ------------------------------------------------ impacts

		/**
		 * A hit's response: a soft 2-tick rise, then an eased settle back to rest -- no swing through rest (round 1's damped
		 * oscillation read as shaking).
		 */
		float shape(float x) {
			if (x < 0f) {
				return 0f;
			}
			if (x < 2f) {
				return smooth(x / 2f);
			}
			float y = (x - 2f) / (IMPACT_TICKS - 2f);
			return 1f - smooth(y);
		}

		void impacts() {
			float mode = tr.stand + 0.75f * tr.run + 1.15f * (tr.jump + tr.fall) + tr.hover + 0.55f * tr.fly;
			float grounded = tr.stand + 0.4f * tr.run;
			for (Part p : MicroRepeaterSchedule.PARTS) {
				float since = t.sinceLatch(p, age);
				float speed = t.rescued(p) || t.rush ? 1.6f : 1f;
				boolean glove = p == Part.RIGHT_GAUNTLET || p == Part.LEFT_GAUNTLET;
				// (a gauntlet's glance outlives its jolt: keep going till it has eased off, never cut it mid-move)
				if (since < 0f || since * speed > IMPACT_TICKS && !(glove && since < 29f)) {
					continue;
				}
				float k = MicroRepeaterSchedule.impactWeight(p) * mode * IMPACT_SCALE;
				float i = shape(since * speed) * k;
				int s = side(p);
				switch (p) {
					case CHEST -> {
						add[TP] -= 0.42f * i;
						add[DIP] += 1.4f * i * grounded;
						add[HX] += 0.3f * i;
						armAdd(1, -0.35f * i, 0f, 0.25f * i, 0.4f * i);
						armAdd(-1, -0.35f * i, 0f, 0.25f * i, 0.4f * i);
						legAdd(1, 0.22f * i * grounded, 0f, 0f);
						legAdd(-1, -0.1f * i * grounded, 0f, 0f);
					}
					case BACK -> {
						add[TP] += 0.36f * i;
						add[DIP] += 0.9f * i * grounded;
						add[HX] -= 0.3f * i;
						armAdd(1, 0.45f * i, 0f, 0.15f * i, 0.2f * i);
						armAdd(-1, 0.45f * i, 0f, 0.15f * i, 0.2f * i);
						legAdd(1, -0.2f * i * grounded, 0f, 0f);
						legAdd(-1, 0.12f * i * grounded, 0f, 0f);
					}
					case RIGHT_SHOULDER, LEFT_SHOULDER -> {
						add[TR] -= 0.16f * s * i;
						add[TY] += 0.12f * s * i;
						add[HZ] += 0.1f * s * i;
						armAdd(s, 0.1f * i, 0f, -0.25f * i, 0.2f * i);
						add[DIP] += 0.4f * i * grounded;
					}
					case RIGHT_GAUNTLET, LEFT_GAUNTLET -> {
						// the momentum throws the arm back and the torso turns with it
						armAdd(s, 0.75f * i, 0f, 0.3f * i, 0.6f * i);
						add[TY] += 0.22f * s * i;
						// standing: then he looks at it, the hand up in front (checking it closed)
						if (!t.rescued(p) && !t.rush) {
							// (round 2: a slower, smaller glance -- the hand comes half way up, over 24 ticks)
							float look = smooth(Mth.sin((float) Math.PI * Mth.clamp((since - 4f) / 24f, 0f, 1f))) * tr.stand * 0.5f;
							if (look > 0.001f) {
								arm(ready, s, -1.0f, -0.35f, 0.12f, 1.2f, look);
								ready.set(HX, 0.4f, look);
								ready.set(HY, 0.32f * s, look);
							}
						}
					}
					case RIGHT_HIP, LEFT_HIP -> {
						legAdd(s, 0.3f * i, 0.15f * i, 0.15f * i);
						add[TR] -= 0.08f * s * i;
						add[DIP] += 0.5f * i * grounded;
					}
					case RIGHT_BOOT, LEFT_BOOT -> {
						legAdd(s, 0.12f * i, 0f, 0.5f * i);
						add[DIP] += 0.7f * i * grounded;
						armAdd(1, 0f, 0f, 0.2f * i, 0f);
						armAdd(-1, 0f, 0f, 0.2f * i, 0f);
					}
					case HELMET -> {
						add[HX] += 0.5f * i;
						add[TP] += 0.1f * i;
						add[DIP] += 0.4f * i * grounded;
					}
					case FACEPLATE -> add[HX] += 0.22f * i;
				}
				// (round 1's servo tremor while a part locked on is gone: it read as the whole body shaking)
			}
		}

		/** The suit is whole: shoulders square, chest out, a short beat that fades out with the call. */
		void finish() {
			float done = t.total();
			float w = smooth((age - done + 2f) / 5f) * (1f - tr.fly) * (1f - tr.fall);
			if (w <= 0.001f) {
				return;
			}
			add[TP] -= 0.06f * w;
			add[HX] -= 0.05f * w;
			for (int s = -1; s <= 1; s += 2) {
				arm(ready, s, 0.06f, 0f, 0.22f, 0.3f, w * 0.4f * (1f - tr.run));
			}
		}

		// ------------------------------------------------ out to the model

		void write() {
			float[] v = new float[N];
			for (int c = 0; c < N; c++) {
				float b = base[c];
				float x = ready.apply(c, stance.apply(c, b)) + add[c];
				v[c] = Mth.lerp(g, b, x);
			}
			// Straight: fold the flex into the shoulder / hip so the hand / foot stays about where the bent limb puts it
			float rEl = Math.max(0f, v[REL]), lEl = Math.max(0f, v[LEL]);
			float rKn = Math.max(0f, v[RKN]), lKn = Math.max(0f, v[LKN]);
			if (!bent) {
				v[RAX] -= rEl * STRAIGHT_ELBOW;
				v[LAX] -= lEl * STRAIGHT_ELBOW;
				float knee = STRAIGHT_KNEE * (1f - tr.stand); // standing, straight legs stay under the hips
				v[RLX] += rKn * knee;
				v[LLX] += lKn * knee;
				rEl = lEl = rKn = lKn = 0f;
			}
			// the dip: the hips drop and bent knees take it. Straight legs have nothing to give, so the hips stay up (they used to
			// splay: acos is so steep near 1 that half a pixel opened each leg 17 degrees)
			float dip = bent ? Mth.clamp(v[DIP], 0f, 3.5f) : 0f;
			if (dip > 0.01f) {
				float a = (float) Math.acos(1f - dip / 12f);
				v[RLX] -= a;
				v[LLX] -= a;
				rKn += 2f * a;
				lKn += 2f * a;
			}
			if (!bent) {
				float most = Mth.lerp(Mth.clamp(tr.jump + tr.fall, 0f, 1f), LEG_OUT_GROUND, LEG_OUT_AIR);
				v[RLZ] = Mth.lerp(g, v[RLZ], capOut(v[RLZ], most));
				v[LLZ] = Mth.lerp(g, v[LLZ], -capOut(-v[LLZ], most));
			}
			ModelPart body = model.body, head = model.head, ra = model.rightArm, la = model.leftArm, rl = model.rightLeg, ll = model.leftLeg;
			body.y += dip;
			head.y += dip;
			ra.y += dip;
			la.y += dip;
			rl.y += dip;
			ll.y += dip;
			// torso about the hips: body, head and shoulders move with it
			float tp = v[TP], ty = v[TY], trl = v[TR];
			Quaternionf q = new Quaternionf().rotationZYX(trl, ty, tp);
			Vector3f hip = new Vector3f(body.x, body.y + 12f, body.z);
			moveAbout(body, hip, q);
			moveAbout(head, hip, q);
			moveAbout(ra, hip, q);
			moveAbout(la, hip, q);
			body.xRot += tp;
			body.yRot += ty;
			body.zRot += trl;
			ra.xRot = v[RAX] + tp;
			ra.yRot = v[RAY] + ty;
			ra.zRot = v[RAZ] + trl;
			la.xRot = v[LAX] + tp;
			la.yRot = v[LAY] + ty;
			la.zRot = v[LAZ] + trl;
			head.yRot = v[HY] + ty * 0.3f;
			head.xRot = Mth.lerp(g, v[HX] + tp * 0.4f, levelPitch(v[HX] + tp * 0.4f, head.yRot));
			head.zRot = v[HZ] + trl * 0.5f;
			rl.xRot = v[RLX];
			rl.zRot = v[RLZ];
			ll.xRot = v[LLX];
			ll.zRot = v[LLZ];
			model.hat.copyFrom(head);
			if (bent && JointedLimbs.inRender()) {
				joint(JointedLimbs.RIGHT_ARM, rEl > 0.002f ? new Quaternionf().rotationX(-rEl) : null);
				joint(JointedLimbs.LEFT_ARM, lEl > 0.002f ? new Quaternionf().rotationX(-lEl) : null);
				joint(JointedLimbs.RIGHT_LEG, rKn > 0.002f ? new Quaternionf().rotationX(rKn) : null);
				joint(JointedLimbs.LEFT_LEG, lKn > 0.002f ? new Quaternionf().rotationX(lKn) : null);
			}
		}

		/** An outward leg angle eased into its cap (inward angles pass through). */
		static float capOut(float out, float most) {
			return out <= 0f ? out : most * (float) Math.tanh(out / most);
		}

		/**
		 * Head pitch limited by how far the head is turned. Pitching a head that is turned sideways tips it toward the shoulder as
		 * seen from the front (up to 42 degrees at the neck limits); this keeps that lean under {@link #HEAD_LEAN}. Smooth in both
		 * angles, and a head facing forward keeps its whole pitch.
		 */
		static float levelPitch(float pitch, float yaw) {
			float most = (float) Math.atan2(Math.tan(HEAD_LEAN), Math.abs(Mth.sin(yaw)));
			float x = pitch / most;
			return pitch / (float) Math.sqrt(Math.sqrt(1f + x * x * x * x));
		}

		void joint(int limb, Quaternionf q) {
			JointedLimbs.setJoint(limb, q);
		}

		static void moveAbout(ModelPart part, Vector3f hip, Quaternionf q) {
			Vector3f r = new Vector3f(part.x, part.y, part.z).sub(hip);
			q.transform(r).add(hip);
			part.x = r.x;
			part.y = r.y;
			part.z = r.z;
		}
	}

	// ================================================================ client tick: camera shake on the big hits

	/** Your own call: a small camera kick when a heavy part lands (scaled by the vanilla Distortion Effects slider). */
	static void tickShake(Player self) {
		Track tr = TRACKS.get(self.getId());
		MicroRepeaterCall.State st = MicroRepeaterCall.shown(self);
		if (tr == null || st == null || tr.timing == null || self.level() == null) {
			return;
		}
		int age = (int) (self.level().getGameTime() - tr.start);
		if (age == tr.lastShake) {
			return;
		}
		tr.lastShake = age;
		for (Part p : MicroRepeaterSchedule.PARTS) {
			if (tr.timing.arrive(p) == age) {
				float w = MicroRepeaterSchedule.impactWeight(p);
				// round 2: the chest and back only, about a third as strong (0.18 x weight squared, was 0.55 on four parts)
				if (p == Part.CHEST || p == Part.BACK) {
					com.projecthero.mod.client.quirk.QuirkCameraFx.shake(w * w * 0.18f, 4);
				}
			}
		}
	}

	static float smooth(float x) {
		x = Mth.clamp(x, 0f, 1f);
		return x * x * (3f - 2f * x);
	}
}
