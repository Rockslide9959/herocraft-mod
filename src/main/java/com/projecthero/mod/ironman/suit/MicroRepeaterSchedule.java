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

	/** One call's resolved timetable. */
	public static final class Timing {
		private final Part[] order;
		private final int[] arrive = new int[COUNT];
		private final int[] rank = new int[COUNT];
		public final int flight;
		public final boolean stepOff;
		public final int kind;
		/** Unseen travel (far sources) before the parts appear and launch. */
		public final int travel;

		public Timing(long seed, int flight, boolean stepOff) {
			this(seed, flight, stepOff ? KIND_PLATFORM : KIND_FAR, 0);
		}

		public Timing(long seed, int flight, int kind, int travel) {
			this.order = MicroRepeaterSchedule.order(seed);
			this.flight = flight;
			this.kind = kind;
			this.stepOff = kind != KIND_FAR;
			this.travel = Math.max(0, travel);
			int base = (stepOff ? STEP_OFF_TICKS : 0) + this.travel + flight;
			for (int i = 0; i < COUNT; i++) {
				Part p = order[i];
				rank[p.ordinal()] = i;
				int at = base + i * ARRIVAL_GAP;
				if (p == Part.FACEPLATE) {
					at = Math.max(at, arrive[Part.HELMET.ordinal()] + BUILD_TICKS + FACEPLATE_AFTER_SHELL);
				}
				arrive[p.ordinal()] = at;
			}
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
			return arrive(p) - flight;
		}

		/** The tick {@code p} has finished unfolding on the body. */
		public int done(Part p) {
			return arrive(p) + BUILD_TICKS;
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
			return clamp01((age - arrive(p)) / BUILD_TICKS);
		}

		/** 0..1 through the unfold (after the latch jolt). */
		public float unfold(Part p, float age) {
			return clamp01((age - arrive(p) - LATCH_TICKS) / UNFOLD_TICKS);
		}

		/** 0..1 along the flight (0 before launch). */
		public float flightProgress(Part p, float age) {
			return clamp01((age - launch(p)) / flight);
		}
	}

	public static float clamp01(float x) {
		return x < 0f ? 0f : x > 1f ? 1f : x;
	}
}
