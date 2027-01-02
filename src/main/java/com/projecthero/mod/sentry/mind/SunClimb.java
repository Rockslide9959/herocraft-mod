package com.projecthero.mod.sentry.mind;

import java.util.ArrayList;
import java.util.List;

/**
 * v0.18.12: the first trial, right after the serum (user's pick: "Climb to the sun"). Broken pieces of his memories wind up a dark shaft to a
 * golden sun; the Void rises underneath as a black tide. Falling into it, or letting it catch up, takes a fifth of his Light and sets him down on the
 * lowest piece still clear of it. Hands come up out of whatever he stands on for too long, some pieces break under his feet, some drift. Reach the
 * sun with any Light left and the Sentry is his; none left, and the Void has the body at once.
 */
public final class SunClimb extends MindLevel {
	public static final int PIECES = 46;
	/** Skins by height: the laboratory, home, the sky. */
	public static final int LAB = 0, HOME = 1, SKY = 2, LAST = 3;
	public static final int WAIT = 100;
	public static final float FALL_COST = 30f, GRAB_COST = 10f, SPARK = 10f;
	/** A hand warns this long, and holds its place this long after. */
	public static final int HAND_WARN = 20, HAND_LIFE = 34;

	public final List<Box> path = new ArrayList<>();
	/** How each piece moves: 0 still, 1 drifts, 2 breaks. */
	private final int[] kind = new int[PIECES];
	private final double[] phase = new double[PIECES];
	private final int[] broke = new int[PIECES];
	public double tide = -9.0;
	public double sunX, sunY, sunZ;
	/** The highest piece he has stood on. */
	public int best;
	private int still;
	private Box stillOn;
	/** The hand: where, and since when (-1 none). */
	public double handX, handY, handZ;
	public int handAge = -1;
	private int nextHand = 220;
	private Box handOn;

	public SunClimb(long seed, float hard) {
		super(seed, hard);
		double a = 0, h = 0, r = 7.0;
		double lastX = 0, lastZ = 0, lastHalf = 0;
		for (int i = 0; i < PIECES; i++) {
			boolean first = i == 0, last = i == PIECES - 1, rest = i % 9 == 0 || last;
			double half = first ? 2.6 : last ? 2.4 : rest ? 1.9 : 1.5 - 0.35 * i / PIECES + rnd.nextDouble() * 0.2;
			if (!first) {
				// the gap between the edges, and the turn that makes it
				double gap = (rest ? 1.5 : 1.5 + 0.9 * i / PIECES + rnd.nextDouble() * 0.4);
				double chord = lastHalf + half + gap;
				r = 7.0 + 1.6 * Math.sin(i * 0.7);
				double lr = Math.sqrt(lastX * lastX + lastZ * lastZ);
				double cos = (lr * lr + r * r - chord * chord) / (2 * lr * r);
				a += Math.acos(Math.max(-1, Math.min(1, cos)));
				h += rest ? 0.6 : 0.85 + rnd.nextDouble() * 0.27;
			}
			double x = Math.cos(a) * r, z = Math.sin(a) * r;
			int skin = last ? LAST : i < PIECES / 3 ? LAB : i < PIECES * 2 / 3 ? HOME : SKY;
			Box b = new Box(x - half, h - 0.7, z - half, x + half, h, z + half, skin);
			boxes.add(b);
			path.add(b);
			phase[i] = rnd.nextDouble() * 6.28;
			kind[i] = rest || i < 5 ? 0 : i % 5 == 3 ? 1 : i % 4 == 2 ? 2 : 0;
			if (kind[i] == 0 && i > 3 && i % 6 == 4) {
				sparks.add(new Spark(x, h + 1.0, z));
			}
			lastX = x;
			lastZ = z;
			lastHalf = half;
		}
		Box end = path.get(PIECES - 1), start = path.get(0);
		sunX = end.cx();
		sunY = end.top() + 2.2;
		sunZ = end.cz();
		put(start.cx(), start.top(), start.cz());
		yaw = (float) Math.toDegrees(Math.atan2(-(path.get(1).cx() - x), path.get(1).cz() - z));
	}

	@Override
	public int goal() {
		return PIECES - 1;
	}

	public boolean breaks(int i) {
		return kind[i] == 2;
	}

	/** How fast the tide comes now: slow at first, and quicker when he is far above it. */
	private double tideSpeed() {
		double lead = y - tide;
		double base = 0.024 + 0.010 * Math.min(1.0, age / 1200.0);
		return (base + Math.max(0, lead - 9.0) * 0.0035) * hard;
	}

	@Override
	protected void run(Input in) {
		if (age > WAIT) {
			tide += tideSpeed();
		}
		for (int i = 0; i < PIECES; i++) {
			Box b = path.get(i);
			if (kind[i] == 1) {
				// across the way he comes, so the jump has to be timed a little
				double k = Math.sin(age * 0.045 + phase[i]) * 0.8;
				double len = Math.sqrt((b.x0 + b.x1) * (b.x0 + b.x1) + (b.z0 + b.z1) * (b.z0 + b.z1)) * 0.5;
				b.ox = (b.x0 + b.x1) * 0.5 / len * k;
				b.oz = (b.z0 + b.z1) * 0.5 / len * k;
			} else if (kind[i] == 2) {
				if (broke[i] == 0 && standing == b) {
					broke[i] = 1;
					cues.add(Cue.CRACK);
				}
				if (broke[i] > 0) {
					int t = ++broke[i];
					b.crack = Math.min(1f, t / 24f);
					if (t > 24) {
						b.solid = false;
						b.gone = Math.min(1f, (t - 24) / 14f);
						b.oy = -Math.pow(t - 24, 2) * 0.012;
					}
					if (t > 110) { // it gathers again (he may have to come back this way)
						broke[i] = 0;
						b.solid = true;
						b.crack = b.gone = 0f;
						b.oy = b.poy = 0;
					}
				}
			}
		}
		for (Spark s : sparks) {
			if (!s.taken && flat(s.x, s.z) < 1.1 && Math.abs(y + 0.9 - s.y) < 1.4) {
				s.taken = true;
				give(SPARK);
				cues.add(Cue.LIGHT);
			}
		}
		int at = standing == null ? -1 : path.indexOf(standing);
		if (at >= 0) {
			best = Math.max(best, at);
			score = best;
		}
		hands();
		if (y < tide + 0.2) {
			fell();
		}
		if (at == PIECES - 1 || (Math.abs(y + 1 - sunY) < 2.6 && flat(sunX, sunZ) < 1.6)) {
			score = PIECES - 1;
			state = State.WON;
		}
	}

	private void hands() {
		if (handAge >= 0) {
			handAge++;
			if (handOn != null) {
				handX += handOn.ox - handOn.pox;
				handZ += handOn.oz - handOn.poz;
			}
			if (handAge >= HAND_WARN && handAge < HAND_WARN + 8 && Math.abs(y - handY) < 1.3 && flat(handX, handZ) < 1.0) {
				if (hurt(GRAB_COST * hard, 30)) {
					cues.add(Cue.GRAB);
					vx *= 0.2;
					vz *= 0.2;
				}
			}
			if (handAge > HAND_LIFE) {
				handAge = -1;
				nextHand = age + (int) ((70 + rnd.nextInt(60)) / hard);
			}
			return;
		}
		// whoever stands still is found sooner
		if (standing != null && standing == stillOn) {
			still++;
		} else {
			still = 0;
			stillOn = standing;
		}
		if (standing != null && age > WAIT && (age >= nextHand || still > 45)) {
			handOn = standing;
			handX = x;
			handY = standing.top();
			handZ = z;
			handAge = 0;
			still = 0;
			cues.add(Cue.WARN);
		}
	}

	@Override
	protected double floorY() {
		return -1000;
	}

	@Override
	protected void fell() {
		hurt(FALL_COST, 0);
		cues.add(Cue.FALL);
		// the lowest whole piece clear of the tide, never above where he got to
		Box to = null;
		for (int i = 0; i < PIECES; i++) {
			Box b = path.get(i);
			if (kind[i] == 0 && b.top() > tide + 3.5) {
				to = b;
				if (i >= best - 3) {
					break;
				}
			}
			if (i > best && to != null) {
				break;
			}
		}
		if (to == null) {
			to = path.get(PIECES - 1);
		}
		put(to.cx(), to.top() + 0.1, to.cz());
		vx = vy = vz = 0;
		for (int i = 0; i < PIECES; i++) { // whatever broke is whole again, so there is always a way on
			if (broke[i] > 0) {
				Box b = path.get(i);
				broke[i] = 0;
				b.solid = true;
				b.crack = b.gone = 0f;
				b.oy = b.poy = 0;
			}
		}
		handAge = -1;
		nextHand = age + 90;
		tide -= 2.5; // a breath
	}
}
