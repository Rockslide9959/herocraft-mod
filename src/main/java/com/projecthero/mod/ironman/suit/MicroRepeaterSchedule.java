package com.projecthero.mod.ironman.suit;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import net.minecraft.world.entity.EquipmentSlot;

/**
 * v0.17.7 (user): the <b>Subdermal Micro-Repeaters</b> call's shared timetable -- read by the server (when each real armour
 * piece goes on) and by every client (where each of the twelve parts is drawn), so all of them see the same frame.
 *
 * <p>Beats, from the user's Iron Man 3 clip (the Mark 42 test): the suit steps off its platform and breaks into twelve parts,
 * each compacts into a small block in the suit's own texture, they fly in one by one on their own arcs, latch onto the edge
 * of their body part with a jolt, and then unfold plate by plate round it (the gauntlet wraps the hand, then rolls up the
 * forearm). The order is random, but the faceplate always comes last.
 *
 * <p>Ticks are counted from the call ({@code age} 0). With a visible platform the suit first steps forward off the pad
 * ({@link #STEP_OFF_TICKS}); each part then waits its turn, flies {@code flight} ticks and builds itself on over
 * {@link #BUILD_TICKS} ({@link #LATCH_TICKS} of latch jolt, then the unfold).
 */
public final class MicroRepeaterSchedule {
	/** The twelve parts, each with the armour slot (and so the real item) it belongs to. */
	public enum Part {
		HELMET(EquipmentSlot.HEAD), FACEPLATE(EquipmentSlot.HEAD),
		CHEST(EquipmentSlot.CHEST), BACK(EquipmentSlot.CHEST),
		RIGHT_SHOULDER(EquipmentSlot.CHEST), LEFT_SHOULDER(EquipmentSlot.CHEST),
		RIGHT_GAUNTLET(EquipmentSlot.CHEST), LEFT_GAUNTLET(EquipmentSlot.CHEST),
		RIGHT_HIP(EquipmentSlot.LEGS), LEFT_HIP(EquipmentSlot.LEGS),
		RIGHT_BOOT(EquipmentSlot.FEET), LEFT_BOOT(EquipmentSlot.FEET);

		public final EquipmentSlot slot;

		Part(EquipmentSlot slot) {
			this.slot = slot;
		}

		/** Lang key of the part's name (the Guidebook / tests list them). */
		public String langKey() {
			return "projecthero.micro_repeaters.part." + name().toLowerCase(java.util.Locale.ROOT);
		}
	}

	public static final Part[] PARTS = Part.values();
	public static final int COUNT = PARTS.length;
	/** The suit walks off the pad (0..{@link #STEP_WALK}) and comes apart into the twelve blocks (..{@link #STEP_OFF_TICKS}). */
	public static final int STEP_OFF_TICKS = 24;
	public static final int STEP_WALK = 14;
	/** Ticks between one part's arrival and the next (v0.17.7 user: back to the first version's speed after the round-2 slowdown, "kinda too slow now"). */
	public static final int ARRIVAL_GAP = 5;
	/** The latch: the panel hits its spot and the body jolts. */
	public static final int LATCH_TICKS = 3;
	/** The unfold: plate after plate spreads out of the block round the body part */
	public static final int UNFOLD_TICKS = 15;
	public static final int BUILD_TICKS = LATCH_TICKS + UNFOLD_TICKS;
	/** The faceplate never latches before the helmet shell has finished building plus this. */
	public static final int FACEPLATE_AFTER_SHELL = 2;
	/** Visible flight time by distance: 10 + 0.5/block, clamped to [{@link #MIN_FLIGHT}, {@link #MAX_FLIGHT}] (the first version's speed). */
	public static final int MIN_FLIGHT = 14, MAX_FLIGHT = 30;
	/**
	 * Where the parts come from: {@link #KIND_FAR} = a far / unloaded source, they travel unseen ({@link #travelTicks}) and come in
	 * from {@link #FAR_ORIGIN_DISTANCE} out on its bearing; {@link #KIND_PLATFORM} = the suit walks off its pad first;
	 * {@link #KIND_SENTRY} = a standing sentry suit bursts apart where it stands.
	 */
	public static final int KIND_FAR = 0, KIND_PLATFORM = 1, KIND_SENTRY = 2;
	/** Unseen travel for a far source: 0.45 ticks per block beyond the far origin, at most {@link #MAX_TRAVEL} (30 s). */
	public static final double TRAVEL_PER_BLOCK = 0.45;
	public static final int MAX_TRAVEL = 600;
	/** Energy the call takes off the called suit: {@link #COST_BASE} plus 1 % per {@link #COST_BLOCKS_PER_PERCENT} blocks, at most {@link #COST_MAX}. */
	public static final float COST_BASE = 0.03f, COST_MAX = 0.30f;
	public static final double COST_BLOCKS_PER_PERCENT = 40.0;
	/** A source closer than this (and entity-ticking) is in sight: the parts leave it directly. */
	public static final double NEAR_RANGE = 64.0;
	/** A far / unloaded platform's parts come in from this far out along its bearing, and this high. */
	public static final double FAR_ORIGIN_DISTANCE = 28.0, FAR_ORIGIN_HEIGHT = 10.0;

	private MicroRepeaterSchedule() {
	}

	public static int flightTicks(double distance) {
		return (int) Math.max(MIN_FLIGHT, Math.min(MAX_FLIGHT, Math.round(10 + distance * 0.5)));
	}

	/** Unseen travel before a far source's parts appear ({@code distance} = player to the suit). */
	public static int travelTicks(double distance) {
		return (int) Math.max(0, Math.min(MAX_TRAVEL, Math.round((distance - FAR_ORIGIN_DISTANCE) * TRAVEL_PER_BLOCK)));
	}

	/** The share of the called suit's energy capacity a call from {@code distance} blocks costs. */
	public static float costFraction(double distance) {
		return (float) Math.min(COST_MAX, COST_BASE + Math.max(0.0, distance) / COST_BLOCKS_PER_PERCENT / 100.0);
	}

	/** The kind a source {@code distance} away gets when its chunk is in sight ({@code inSight}). */
	public static int kindFor(boolean sentry, double distance, boolean inSight) {
		return !inSight || distance > NEAR_RANGE ? KIND_FAR : sentry ? KIND_SENTRY : KIND_PLATFORM;
	}

	/** Ticks from the call until the faceplate is shut, for a source {@code distance} away (the picker's ETA). */
	public static int etaTicks(boolean sentry, double distance) {
		int kind = kindFor(sentry, distance, true);
		double flightFrom = kind == KIND_FAR ? Math.hypot(FAR_ORIGIN_DISTANCE, FAR_ORIGIN_HEIGHT) : distance;
		return new Timing(0L, flightTicks(flightFrom), kind, kind == KIND_FAR ? travelTicks(distance) : 0).total();
	}

	/** The arrival order for {@code seed}: the eleven other parts shuffled, then the faceplate. Same on every side. */
	public static Part[] order(long seed) {
		List<Part> rest = new ArrayList<>();
		for (Part p : PARTS) {
			if (p != Part.FACEPLATE) {
				rest.add(p);
			}
		}
		java.util.Collections.shuffle(rest, new Random(seed));
		rest.add(Part.FACEPLATE);
		return rest.toArray(new Part[0]);
	}

	// ------------------------------------------------------------------ v0.17.7 (user): situational order

	/**
	 * What the wearer is doing when the parts come in (user: "if player is in combat then maybe the chestplate for more protection or
	 * the gauntlets first to shoot repulsor blasts, if player is falling then the gauntlets and boots first so that the player can start
	 * flying"). Higher = more urgent; a call only ever escalates (it never drops back to calm mid-way).
	 */
	public static final int CALM = 0, COMBAT = 1, UNDERWATER = 2, FALLING = 3;
	/** A call started while falling rushes: the suit bursts at once (no walk) and the parts arrive this many ticks apart. */
	public static final int RUSH_GAP = 3, RUSH_STEP_OFF = 8;
	/** A rushed call's parts fly at most this long, latch this long and unfold this long (a fall from ~25 blocks up is caught). */
	public static final int RUSH_MAX_FLIGHT = 12, RUSH_LATCH = 2, RUSH_UNFOLD = 8;
	/**
	 * v0.17.7 (user: "if player is far from the suit and falling or something have the flight parts come a lot faster than the rest of
	 * the armour so that the player can be saved"): from the tick a fall starts (the call's {@code rescue} tick -- 0 when called while
	 * falling, or the tick a fall begins mid-call) the boots, then the gauntlets, that have not left yet skip what is left of a far
	 * source's unseen travel (at most {@link #RESCUE_TRAVEL} ticks) and fly in {@link #RESCUE_FLIGHT} ticks, {@link #RESCUE_GAP} apart,
	 * latching / unfolding in {@link #RESCUE_LATCH} / {@link #RESCUE_UNFOLD}. Both boots are on 20 ticks after the fall starts, the
	 * gauntlets (flight) at 24, however far the suit is; the other parts keep their normal arrival times.
	 */
	public static final int RESCUE_TRAVEL = 4, RESCUE_FLIGHT = 8, RESCUE_GAP = 2, RESCUE_LATCH = 1, RESCUE_UNFOLD = 5;
	/** The flight-critical parts, in their rescue order. */
	public static final Part[] RESCUE_PARTS = { Part.RIGHT_BOOT, Part.LEFT_BOOT, Part.RIGHT_GAUNTLET, Part.LEFT_GAUNTLET };

	/**
	 * The arrival order for {@code situation} (the faceplate always last). {@code seed} only picks which side leads.
	 * <ul>
	 *   <li>calm: bottom up -- boots, hips, chest, back, shoulders, gauntlets, helmet;</li>
	 *   <li>combat: chest and back first (protection), then the gauntlets (repulsors), shoulders, helmet, hips, boots;</li>
	 *   <li>falling: boots (hover / flight) and gauntlets first, then chest, back, hips, shoulders, helmet;</li>
	 *   <li>underwater: the helmet first (air), then chest, back, gauntlets, shoulders, hips, boots.</li>
	 * </ul>
	 */
	public static Part[] situationalOrder(int situation, long seed) {
		boolean rightFirst = (seed & 1L) == 0L;
		Part b1 = rightFirst ? Part.RIGHT_BOOT : Part.LEFT_BOOT, b2 = rightFirst ? Part.LEFT_BOOT : Part.RIGHT_BOOT;
		Part h1 = rightFirst ? Part.RIGHT_HIP : Part.LEFT_HIP, h2 = rightFirst ? Part.LEFT_HIP : Part.RIGHT_HIP;
		Part s1 = rightFirst ? Part.RIGHT_SHOULDER : Part.LEFT_SHOULDER, s2 = rightFirst ? Part.LEFT_SHOULDER : Part.RIGHT_SHOULDER;
		Part g1 = rightFirst ? Part.RIGHT_GAUNTLET : Part.LEFT_GAUNTLET, g2 = rightFirst ? Part.LEFT_GAUNTLET : Part.RIGHT_GAUNTLET;
		return switch (situation) {
			case COMBAT -> new Part[] { Part.CHEST, Part.BACK, g1, g2, s1, s2, Part.HELMET, h1, h2, b1, b2, Part.FACEPLATE };
			case FALLING -> new Part[] { b1, b2, g1, g2, Part.CHEST, Part.BACK, h1, h2, s1, s2, Part.HELMET, Part.FACEPLATE };
			case UNDERWATER -> new Part[] { Part.HELMET, Part.CHEST, Part.BACK, g1, g2, s1, s2, h1, h2, b1, b2, Part.FACEPLATE };
			default -> new Part[] { b1, b2, h1, h2, Part.CHEST, Part.BACK, s1, s2, g1, g2, Part.HELMET, Part.FACEPLATE };
		};
	}

	/**
	 * Re-plan for a new situation mid-call: the parts that have already left keep their places at the front, the rest follow in the
	 * new situation's order (so the timing of anything already in the air never changes).
	 */
	public static Part[] reorder(Part[] current, java.util.Set<Part> launched, int situation, long seed) {
		List<Part> out = new ArrayList<>();
		for (Part p : current) {
			if (launched.contains(p)) {
				out.add(p);
			}
		}
		for (Part p : situationalOrder(situation, seed)) {
			if (!out.contains(p)) {
				out.add(p);
			}
		}
		return out.toArray(new Part[0]);
	}

	/** Four bits a part, the first part in the lowest bits (48 bits for the twelve). */
	public static long pack(Part[] order) {
		long v = 0L;
		for (int i = 0; i < order.length; i++) {
			v |= ((long) order[i].ordinal()) << (4 * i);
		}
		return v;
	}

	public static Part[] unpack(long v) {
		Part[] out = new Part[COUNT];
		for (int i = 0; i < COUNT; i++) {
			out[i] = PARTS[(int) ((v >>> (4 * i)) & 0xF) % COUNT];
		}
		return out;
	}

	/** One call's resolved timetable. */
	public static final class Timing {
		private final Part[] order;
		private final int[] arrive = new int[COUNT];
		private final int[] rank = new int[COUNT];
		/** Parts on the rescue schedule (see {@link #RESCUE_FLIGHT}). */
		private final boolean[] fast = new boolean[COUNT];
		/** The tick a fall started (the rescue), or -1. */
		public final int rescue;
		public final int flight;
		public final boolean stepOff;
		public final int kind;
		/** Unseen travel (far sources) before the parts appear and launch. */
		public final int travel;

		public Timing(long seed, int flight, boolean stepOff) {
			this(seed, flight, stepOff ? KIND_PLATFORM : KIND_FAR, 0);
		}

		public Timing(long seed, int flight, int kind, int travel) {
			this(MicroRepeaterSchedule.order(seed), flight, kind, travel, false);
		}

		/** Ticks the suit walks off its pad before it comes apart (0 for a sentry's burst in place / a rush). */
		public final int walk;
		/** Ticks from the call to the burst (the step-off). */
		public final int stepOffTicks;
		/** Ticks between arrivals. */
		public final int gap;
		public final boolean rush;
		/** This call's latch / unfold / whole build per part (shorter in a rush). */
		public final int latch, unfold, buildTicks;

		/** {@code rush}: called while falling -- the suit bursts at once and the parts come {@link #RUSH_GAP} apart. */
		public Timing(Part[] order, int flight, int kind, int travel, boolean rush) {
			this(order, flight, kind, travel, rush, -1);
		}

		/** {@code rescue}: the tick a fall started (the flight parts rushed in, {@link #RESCUE_FLIGHT}), or -1. */
		public Timing(Part[] order, int flight, int kind, int travel, boolean rush, int rescue) {
			this.rescue = rescue;
			this.order = order.clone();
			this.flight = rush ? Math.min(flight, RUSH_MAX_FLIGHT) : flight;
			this.latch = rush ? RUSH_LATCH : LATCH_TICKS;
			this.unfold = rush ? RUSH_UNFOLD : UNFOLD_TICKS;
			this.buildTicks = this.latch + this.unfold;
			this.kind = kind;
			this.stepOff = kind != KIND_FAR;
			this.travel = Math.max(0, travel);
			this.rush = rush;
			this.walk = rush || kind == KIND_SENTRY ? (rush ? 0 : STEP_WALK) : STEP_WALK;
			this.stepOffTicks = rush ? RUSH_STEP_OFF : STEP_OFF_TICKS;
			this.gap = rush ? RUSH_GAP : ARRIVAL_GAP;
			int base = (stepOff ? stepOffTicks : 0) + this.travel + this.flight;
			for (int i = 0; i < COUNT; i++) {
				Part p = order[i];
				rank[p.ordinal()] = i;
				int at = base + i * gap;
				if (p == Part.FACEPLATE) {
					at = Math.max(at, arrive[Part.HELMET.ordinal()] + buildTicks + FACEPLATE_AFTER_SHELL);
				}
				arrive[p.ordinal()] = at;
			}
			if (rescue >= 0) {
				int k = 0;
				for (Part p : RESCUE_PARTS) {
					if (arrive[p.ordinal()] - this.flight <= rescue) {
						continue; // already on its way
					}
					int leave = Math.max(rescue, stepOff ? walk : 0) + (kind == KIND_FAR ? Math.min(this.travel, RESCUE_TRAVEL) : 0)
							+ k * RESCUE_GAP;
					int at = leave + RESCUE_FLIGHT;
					if (at < arrive[p.ordinal()]) {
						arrive[p.ordinal()] = at;
						fast[p.ordinal()] = true;
					}
					k++;
				}
			}
		}

		/** Is {@code p} on the rescue schedule (faster flight, latch and unfold)? */
		public boolean rescued(Part p) {
			return fast[p.ordinal()];
		}

		/** {@code p}'s flight ticks. */
		public int flight(Part p) {
			return fast[p.ordinal()] ? RESCUE_FLIGHT : flight;
		}

		/** {@code p}'s latch ticks. */
		public int latch(Part p) {
			return fast[p.ordinal()] ? RESCUE_LATCH : latch;
		}

		/** {@code p}'s unfold ticks. */
		public int unfold(Part p) {
			return fast[p.ordinal()] ? RESCUE_UNFOLD : unfold;
		}

		/** {@code p}'s latch + unfold. */
		public int buildTicks(Part p) {
			return latch(p) + unfold(p);
		}

		public Part[] order() {
			return order.clone();
		}

		/** Position of {@code p} in the arrival order (0 = first). */
		public int rank(Part p) {
			return rank[p.ordinal()];
		}

		/** The tick {@code p} latches onto the body. */
		public int arrive(Part p) {
			return arrive[p.ordinal()];
		}

		/** The tick {@code p} leaves (the stepped-off suit / its far origin). */
		public int launch(Part p) {
			return arrive(p) - flight(p);
		}

		/** The tick {@code p} has finished unfolding on the body. */
		public int done(Part p) {
			return arrive(p) + buildTicks(p);
		}

		/** The tick the real item for {@code slot} goes on: once all of its parts have built themselves on. */
		public int equipAt(EquipmentSlot slot) {
			int at = 0;
			for (Part p : PARTS) {
				if (p.slot == slot) {
					at = Math.max(at, done(p));
				}
			}
			return at;
		}

		/** The whole call: the faceplate (always last) has finished. */
		public int total() {
			return done(Part.FACEPLATE);
		}

		/** 0 before the latch .. 1 built, for drawing (fractional age). */
		public float build(Part p, float age) {
			return clamp01((age - arrive(p)) / buildTicks(p));
		}

		/** 0..1 through the unfold (after the latch jolt). */
		public float unfold(Part p, float age) {
			return clamp01((age - arrive(p) - latch(p)) / unfold(p));
		}

		/** 0..1 along the flight (0 before launch). */
		public float flightProgress(Part p, float age) {
			return clamp01((age - launch(p)) / flight(p));
		}

		/**
		 * v0.18.7 (user: "animations for which piece is flying to the player next"): the part that lands next after {@code age} (the
		 * earliest {@link #arrive} still to come; ties go to the arrival order), or null once every part has landed. The body's
		 * anticipation pose (client {@code MicroRepeaterPose}) turns to it and readies the limb it lands on.
		 */
		public Part next(float age) {
			Part best = null;
			for (Part p : order) {
				if (arrive(p) > age && (best == null || arrive(p) < arrive(best))) {
					best = p;
				}
			}
			return best;
		}

		/** v0.18.7: ticks since {@code p} latched (negative before it lands) -- the impact reaction's clock. */
		public float sinceLatch(Part p, float age) {
			return age - arrive(p);
		}
	}

	/**
	 * v0.18.7 (user: "animations for the players body reacting to the suit attaching itself"): how hard part {@code p} hits the body
	 * when it latches, 0..1 -- the chest and back plates shove the whole body hardest (Tony is knocked back / forward by them in the
	 * Mark 42 clips), the helmet snaps the head, gauntlets and boots kick one limb, the faceplate is a small seal.
	 */
	public static float impactWeight(Part p) {
		return switch (p) {
			case CHEST -> 1.0f;
			case BACK -> 0.9f;
			case HELMET -> 0.6f;
			case RIGHT_GAUNTLET, LEFT_GAUNTLET -> 0.6f;
			case RIGHT_SHOULDER, LEFT_SHOULDER, RIGHT_HIP, LEFT_HIP -> 0.5f;
			case RIGHT_BOOT, LEFT_BOOT -> 0.45f;
			case FACEPLATE -> 0.3f;
		};
	}

	public static float clamp01(float x) {
		return x < 0f ? 0f : x > 1f ? 1f : x;
	}
}
