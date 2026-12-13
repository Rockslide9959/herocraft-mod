package com.projecthero.mod.client.saiyan;

import java.util.Random;
import java.util.UUID;

import com.projecthero.mod.client.render.SpringTail;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7 (user: "for the saiyan tails give the tail multiple idle poses when unwrapped and also when the player is flying the tail
 * does this awkward pose, please fix that, give the tail poses while flying or at least the same idle poses as when they arent
 * flying"): the loose tail's rest shapes for {@link SaiyanTailRenderer}'s spring chain.
 *
 * <ul>
 *   <li><b>Idle set</b> ({@link #POSES}): the old hook, a lazy S-curve, a low droop with a tip flick, a raised alert curve and a slow
 *       side-to-side swish. Each player cycles through them every 4-9 s, blending over 1.5 s, from a seed off their UUID, so two
 *       Saiyans never move in step. Riding, only the shapes that stay up off the mount.</li>
 *   <li><b>Walking</b>: blends to the trailing walk shape as before, the swish bigger and faster sprinting.</li>
 *   <li><b>Hurt</b>: a quick tuck down behind the legs, the spring stiffer, for the half second of the hurt flash.</li>
 *   <li><b>Airborne</b> (flying, falling, gliding, swimming): a trail along the wind (opposite the travel, in the leaned body's frame)
 *       that waves faster and wider with the speed, taking over from the idle set as the speed rises. Hovering is the idle set.</li>
 * </ul>
 * Directions are model space (x = his left, y down, z behind him), one per link, normalised by the caller.
 */
public final class SaiyanTailPoses {
	private SaiyanTailPoses() {
	}

	/** One idle shape and how it moves: side sway amplitude, rate (rad/tick), lag down the tail per link; a tip flick now and then. */
	record Pose(String name, float[][] dirs, float amp, float rate, float lag, boolean flick, boolean riding) {
	}

	static final Pose HOOK = new Pose("hook", SpringTail.MONKEY_IDLE, 0.12f, 0.07f, 0.6f, false, true);
	static final Pose S_CURVE = new Pose("s_curve", new float[][] { { 0, 0.7f, 1 }, { 0.45f, 0.2f, 1 }, { 0.6f, -0.3f, 0.8f }, { 0.15f, -0.8f, 0.6f },
			{ -0.45f, -0.75f, 0.55f }, { -0.6f, -0.3f, 0.7f }, { -0.25f, 0.15f, 0.9f } }, 0.16f, 0.05f, 0.7f, false, false);
	static final Pose DROOP = new Pose("droop", new float[][] { { 0, 0.85f, 0.75f }, { 0, 1, 0.4f }, { 0, 1, 0.3f }, { 0, 0.9f, 0.45f },
			{ 0, 0.6f, 0.8f }, { 0, 0.1f, 1 }, { 0, -0.6f, 0.8f } }, 0.08f, 0.06f, 0.5f, true, false);
	static final Pose ALERT = new Pose("alert", new float[][] { { 0, 0.25f, 1 }, { 0, -0.5f, 0.95f }, { 0, -1, 0.45f }, { 0, -1, 0.1f },
			{ 0, -0.9f, -0.3f }, { 0, -0.3f, -0.9f }, { 0, 0.5f, -0.8f } }, 0.07f, 0.11f, 0.4f, false, true);
	static final Pose SWISH = new Pose("swish", new float[][] { { 0, 0.55f, 1 }, { 0, 0.3f, 1 }, { 0, 0.05f, 1 }, { 0, -0.15f, 1 },
			{ 0, -0.3f, 0.95f }, { 0, -0.35f, 0.9f }, { 0, -0.2f, 0.9f } }, 0.55f, 0.09f, 0.35f, false, false);
	static final Pose[] POSES = { HOOK, S_CURVE, DROOP, ALERT, SWISH };
	/** Hurt: tucked down close behind the legs. */
	private static final float[][] TUCK = { { 0, 0.85f, 0.6f }, { 0, 1, 0.3f }, { 0, 1, 0.2f }, { 0, 1, 0.25f }, { 0, 0.9f, 0.45f },
			{ 0, 0.6f, 0.8f }, { 0, 0.2f, 1 } };

	/** Ticks a blend between two idle shapes takes, and the hold on each (min + random extra). */
	static final int BLEND_TICKS = 30, HOLD_MIN = 80, HOLD_RANDOM = 100;

	/** Per-player cycle (kept in the renderer's per-player state: client-only numbers). */
	static final class Cycle {
		final Random rng;
		/** A per-player offset into every sway, so tails side by side never move in step. */
		final float seed;
		int cur, next;
		float blend;
		int hold;
		boolean blending;
		/** Smoothed travel this tick (blocks/tick, world) and the smoothed wind weight. */
		Vec3 vel = Vec3.ZERO;
		float wind;

		Cycle(UUID id) {
			rng = new Random(id.getMostSignificantBits() ^ id.getLeastSignificantBits() * 31L);
			seed = rng.nextFloat() * 100f;
			cur = next = rng.nextInt(POSES.length);
			hold = HOLD_MIN / 2 + rng.nextInt(HOLD_RANDOM);
		}

		/** One tick of the cycle; {@code riding} keeps it to the shapes that stay up off a mount. */
		void tick(boolean riding) {
			if (blending) {
				blend += 1f / BLEND_TICKS;
				if (blend >= 1f) {
					cur = next;
					blend = 0f;
					blending = false;
					hold = HOLD_MIN + rng.nextInt(HOLD_RANDOM);
				}
				return;
			}
			if (riding && !POSES[cur].riding()) {
				hold = 0;
			}
			if (--hold <= 0) {
				int pick;
				do {
					pick = rng.nextInt(POSES.length);
				} while (pick == cur || riding && !POSES[pick].riding());
				next = pick;
				blending = true;
				blend = 0f;
			}
		}

		/** Blends to pose {@code i} and holds it (the film harness). */
		void pin(int i) {
			i = Math.floorMod(i, POSES.length);
			if (!blending && cur != i) {
				next = i;
				blending = true;
				blend = 0f;
			}
			hold = 1_000_000;
		}
	}

	private static float smooth(float k) {
		k = Mth.clamp(k, 0f, 1f);
		return k * k * (3f - 2f * k);
	}

	/** Pose {@code p}'s direction for link {@code i} (1..n) at time {@code t}, with its sway and flick. */
	private static Vec3 poseDir(Pose p, int i, int n, float t, float seed) {
		float[] d = p.dirs()[i - 1];
		float f = (i - 1f) / (n - 1f);
		double x = d[0] + Mth.sin(t * p.rate() + seed - i * p.lag()) * p.amp() * (0.15f + f);
		double y = d[1];
		double z = d[2];
		if (p.flick()) {
			// every ~2.6 s a quick flick of the outer links: up and a little across, then back down
			float cyc = ((t + seed * 7f) % 52f) / 52f;
			float pulse = cyc < 0.16f ? Mth.sin(cyc / 0.16f * Mth.PI) : 0f;
			float g = smooth((f - 0.5f) / 0.5f);
			y -= 1.3f * pulse * g;
			x += 0.35f * pulse * g;
		}
		return new Vec3(x, y, z).normalize();
	}

	/**
	 * The rest direction for link {@code i} (1..n).
	 *
	 * @param walk   0..1 into the walk shape
	 * @param phase  the walk cycle's phase
	 * @param sprint 0..1 sprinting
	 * @param hurt   0..1, the hurt flash
	 * @param wind   the wind (opposite the travel) in model space, normalised, or null
	 * @param windW  0..1 how much of the airborne trail
	 * @param fast   0..1 how fast through the air (waves faster and wider)
	 */
	static Vec3 dir(Cycle c, int i, int n, float t, float walk, float phase, float sprint, float hurt, Vec3 wind, float windW, float fast) {
		float f = (i - 1f) / (n - 1f);
		Vec3 idle = poseDir(POSES[c.cur], i, n, t, c.seed);
		if (c.blending) {
			idle = idle.lerp(poseDir(POSES[c.next], i, n, t, c.seed), smooth(c.blend)).normalize();
		}
		Vec3 out = idle;
		if (walk > 0.001f) {
			float[] w = SpringTail.MONKEY_WALK[i - 1];
			double sway = Mth.sin(phase - i * 0.55f) * 0.55f * (0.3f + f) * (1f + 0.6f * sprint)
					+ Mth.sin(t * 0.45f + c.seed - i * 0.7f) * 0.18f * sprint * f; // sprinting: a quick swish on top
			Vec3 wd = new Vec3(w[0] + sway, w[1] - 0.15f * sprint, w[2]).normalize();
			out = out.lerp(wd, walk).normalize();
		}
		if (hurt > 0.001f) {
			float[] k = TUCK[i - 1];
			out = out.lerp(new Vec3(k[0], k[1], k[2]).normalize(), hurt * 0.85f).normalize();
		}
		if (wind != null && windW > 0.001f) {
			out = out.lerp(trail(i, n, t, c.seed, wind, fast), windW).normalize();
		}
		return out;
	}

	/** The airborne trail: out of the back, then along the wind, waving across it (faster and wider with the speed). */
	static Vec3 trail(int i, int n, float t, float seed, Vec3 wind, float fast) {
		float f = (i - 1f) / (n - 1f);
		// never forward through the body: flying backwards it still leaves out of the back
		Vec3 w = new Vec3(wind.x, wind.y, Math.max(wind.z, 0.15)).normalize();
		Vec3 back = new Vec3(0, 0.25, 1).normalize();
		float k = smooth((i - 1f) / 2.5f);
		Vec3 d = back.lerp(w, k).normalize();
		// the wave runs down the tail: across (x) mostly, a little in and out (along his back) too
		float rate = 0.18f + 0.42f * fast, amp = (0.1f + 0.22f * fast) * (0.2f + f);
		float s = t * rate + seed - i * 0.9f;
		return d.add(Mth.sin(s) * amp, 0, Mth.sin(s * 0.7f + 1.3f) * amp * 0.35f).normalize();
	}

	/** The idle pose names, for the docs and the film harness. */
	static String name(int i) {
		return POSES[Math.floorMod(i, POSES.length)].name();
	}
}
