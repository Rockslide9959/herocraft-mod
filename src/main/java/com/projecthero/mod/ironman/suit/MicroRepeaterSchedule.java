package com.projecthero.mod.ironman.suit;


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
 * <p>v0.18.11 (user: "is it possible to make it fully immersive like this instead of just having a timer?"): no part arrives on a clock any
 * more. The suit steps forward off its pad ({@link #STEP_WALK}) and comes apart, the twelve parts really fly
 * ({@code ironman.suit.flight.SuitFlight}), and each builds itself on over {@link #BUILD_TICKS} from the moment it touched its place. The
 * order in which those that are there go on, and the small gap between them, are what is still decided here.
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
	public static final int STEP_WALK = 10;
	/** Ticks between one part's arrival and the next (v0.17.7 user: back to the first version's speed after the round-2 slowdown, "kinda too slow now"). */
	public static final int ARRIVAL_GAP = 5;
	/** The latch: the panel hits its spot and the body jolts. */
	public static final int LATCH_TICKS = 3;
	/** The unfold: plate after plate spreads out of the block round the body part */
	public static final int UNFOLD_TICKS = 15;
	public static final int BUILD_TICKS = LATCH_TICKS + UNFOLD_TICKS;
	/** The faceplate never latches before the helmet shell has finished building plus this. */
	public static final int FACEPLATE_AFTER_SHELL = 2;
	/** {@link #KIND_PLATFORM} = the suit walks off its pad first; {@link #KIND_SENTRY} = a sentry suit comes apart where it is, at once. */
	public static final int KIND_PLATFORM = 1, KIND_SENTRY = 2;
	/** v0.18.11: {@code KIND_LENT}: a parked suit goes over to a squad mate or a dog. {@code KIND_WORN}: it comes off one of them. */
	public static final int KIND_LENT = 3, KIND_WORN = 4;
	/** How long before it lands a part is felt coming (the body's anticipation, {@code MicroRepeaterPose}). */
	public static final int APPROACH_TICKS = 14, RESCUE_APPROACH_TICKS = 8;
	/** Energy the call takes off the called suit: {@link #COST_BASE} plus 1 % per {@link #COST_BLOCKS_PER_PERCENT} blocks, at most {@link #COST_MAX}. */
	public static final float COST_BASE = 0.03f, COST_MAX = 0.30f;
	public static final double COST_BLOCKS_PER_PERCENT = 40.0;

	private MicroRepeaterSchedule() {
	}

	/** The share of the called suit's energy capacity a call from {@code distance} blocks costs. */
	public static float costFraction(double distance) {
		return (float) Math.min(COST_MAX, COST_BASE + Math.max(0.0, distance) / COST_BLOCKS_PER_PERCENT / 100.0);
	}

	/** As below, for a suit in plates: no waiting for each other, neither to leave nor to go on. */
	public static int etaTicks(String suitId, boolean sentry, double distance) {
		return plates(suitId) ? (int) Math.round(PLATE_ETA + distance / PLATE_SPEED) : etaTicks(sentry, distance);
	}

	private static final double PLATE_ETA = 55, PLATE_SPEED = 3.3;

	/** About how long a call from {@code distance} blocks takes when the way is open (the picker's estimate; nothing runs on it). */
	public static int etaTicks(boolean sentry, double distance) {
		return (int) Math.round((sentry ? 0 : STEP_WALK) + 30 + distance / 2.2 + (COUNT - 1) * ARRIVAL_GAP + 2 * BUILD_TICKS);
	}

	// ------------------------------------------------------------------ v0.17.7 (user): situational order

	/**
	 * What the wearer is doing when the parts come in (user: "if player is in combat then maybe the chestplate for more protection or
	 * the gauntlets first to shoot repulsor blasts, if player is falling then the gauntlets and boots first so that the player can start
	 * flying"). Higher = more urgent; a call only ever escalates (it never drops back to calm mid-way).
	 */
	public static final int CALM = 0, COMBAT = 1, UNDERWATER = 2, FALLING = 3;
	/** A call started while falling: the suit comes apart at once (no walk) and the parts go on this many ticks apart. */
	public static final int RUSH_GAP = 3;
	/** A rushed call's parts latch this long and unfold this long. */
	public static final int RUSH_LATCH = 2, RUSH_UNFOLD = 8;
	/**
	 * v0.17.7 (user: "if player is far from the suit and falling or something have the flight parts come a lot faster than the rest of
	 * the armour so that the player can be saved"), v0.18.11 with real flight: while the player falls, boots and gauntlets still within
	 * 150 blocks fly several times as fast as the rest and latch / unfold in {@link #RESCUE_LATCH} / {@link #RESCUE_UNFOLD}. From further
	 * away it is a race.
	 */
	public static final int RESCUE_GAP = 1, RESCUE_LATCH = 1, RESCUE_UNFOLD = 5;
	/** The flight-critical parts, in their rescue order. */
	public static final Part[] RESCUE_PARTS = { Part.RIGHT_BOOT, Part.RIGHT_GAUNTLET, Part.LEFT_BOOT, Part.LEFT_GAUNTLET };
	/** v0.18.11: the Mk XVI, which comes in its 77 plates and by the virus: quicker shut, each part as soon as it is there. */
	public static final int PLATE_LATCH = 2, PLATE_UNFOLD = 10;
	/** ...and quicker off: its first part goes at once, and the rest follow in this share of the time other suits take. */
	public static final double PLATE_LEAVE = 0.6;

	/** Does {@code suitId} come in its own plates instead of the twelve folded parts: the Mk XVI, and the Mk I to V, which only the virus calls. */
	public static boolean plates(String suitId) {
		return com.projecthero.mod.ironman.extremis.Extremis.SUIT.equals(suitId) || com.projecthero.mod.ironman.ability.era1.IronManEraOne.isEraOne(suitId);
	}

	/**
	 * The arrival order for {@code situation} (the faceplate always last). {@code seed} only picks which side leads.
	 * <ul>
	 *   <li>calm: bottom up -- boots, hips, chest, back, shoulders, gauntlets, helmet;</li>
	 *   <li>combat: chest and back first (protection), then the gauntlets (repulsors), shoulders, helmet, hips, boots;</li>
	 *   <li>falling: a boot, a gauntlet (one of each is enough to fly), the other two, then chest, back, hips, shoulders, helmet;</li>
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
			case FALLING -> new Part[] { b1, g1, b2, g2, Part.CHEST, Part.BACK, h1, h2, s1, s2, Part.HELMET, Part.FACEPLATE };
			case UNDERWATER -> new Part[] { Part.HELMET, Part.CHEST, Part.BACK, g1, g2, s1, s2, h1, h2, b1, b2, Part.FACEPLATE };
			default -> new Part[] { b1, b2, h1, h2, Part.CHEST, Part.BACK, s1, s2, g1, g2, Part.HELMET, Part.FACEPLATE };
		};
	}

	// ------------------------------------------------------------------ v0.18.11 (user): the suit comes apart one piece at a time

	/** One part leaving the suit: which, and how many ticks after the suit began to come apart. */
	public record Leaving(Part part, int at) {
	}

	/**
	 * How this suit comes undone (user: "make the armour break off one piece at a time please procedurally"), worked out for every call: always
	 * the outermost part nearest the player's side of those that nothing covers any more, with a little chance in it. {@code yaw}: how the
	 * suit stands, {@code toX / toZ}: which way the player is. {@code rush}: boots and gauntlets go at once, the rest right behind them.
	 */
	public static java.util.List<Leaving> leaving(long seed, float yaw, double toX, double toZ, boolean rush) {
		java.util.Random r = new java.util.Random(seed * 31L + 17L);
		double flat = Math.hypot(toX, toZ), rad = Math.toRadians(yaw), sin = Math.sin(rad), cos = Math.cos(rad);
		double left = flat < 1.0e-3 ? 0 : (toX * cos + toZ * sin) / flat, front = flat < 1.0e-3 ? 0 : (-toX * sin + toZ * cos) / flat;
		double[] score = new double[COUNT];
		for (Part p : PARTS) {
			score[p.ordinal()] = layer(p) - 1.1 * (side(p) * left + face(p) * front) + r.nextDouble() * 0.9;
		}
		java.util.List<Leaving> out = new java.util.ArrayList<>();
		java.util.EnumSet<Part> on = java.util.EnumSet.allOf(Part.class);
		if (rush) {
			for (Part p : RESCUE_PARTS) {
				out.add(new Leaving(p, 0));
				on.remove(p);
			}
		}
		double at = rush ? 0 : 2;
		while (!on.isEmpty()) {
			Part best = null;
			for (Part p : on) {
				if (!covered(p, on) && (best == null || score[p.ordinal()] < score[best.ordinal()])) {
					best = p;
				}
			}
			on.remove(best);
			at += rush ? 1 : 0;
			out.add(new Leaving(best, (int) Math.round(at)));
			// the first ones one by one, quickening towards the end
			at += rush ? 0 : Math.max(1, 3.4 - 0.25 * out.size() + (r.nextDouble() - 0.5) * 1.2);
		}
		return out;
	}

	/** Outside in: 0 leaves first. */
	private static double layer(Part p) {
		return switch (p) {
			case RIGHT_GAUNTLET, LEFT_GAUNTLET -> 0;
			case RIGHT_SHOULDER, LEFT_SHOULDER -> 1.6;
			case HELMET -> 2.6;
			case CHEST, BACK -> 4;
			case FACEPLATE -> 5;
			case RIGHT_HIP, LEFT_HIP -> 6;
			case RIGHT_BOOT, LEFT_BOOT -> 7.5;
		};
	}

	/** Is something still on the suit that sits over this part? */
	private static boolean covered(Part p, java.util.Set<Part> on) {
		return switch (p) {
			case RIGHT_SHOULDER -> on.contains(Part.RIGHT_GAUNTLET);
			case LEFT_SHOULDER -> on.contains(Part.LEFT_GAUNTLET);
			case CHEST, BACK -> on.contains(Part.RIGHT_SHOULDER) && on.contains(Part.LEFT_SHOULDER);
			case FACEPLATE -> on.contains(Part.HELMET);
			case RIGHT_HIP, LEFT_HIP -> on.contains(Part.CHEST) && on.contains(Part.BACK);
			case RIGHT_BOOT -> on.contains(Part.RIGHT_HIP);
			case LEFT_BOOT -> on.contains(Part.LEFT_HIP);
			default -> false;
		};
	}

	private static int side(Part p) {
		return switch (p) {
			case LEFT_GAUNTLET, LEFT_SHOULDER, LEFT_HIP, LEFT_BOOT -> 1;
			case RIGHT_GAUNTLET, RIGHT_SHOULDER, RIGHT_HIP, RIGHT_BOOT -> -1;
			default -> 0;
		};
	}

	private static int face(Part p) {
		return p == Part.CHEST || p == Part.FACEPLATE ? 1 : p == Part.BACK || p == Part.HELMET ? -1 : 0;
	}

	/** A part that has not landed yet: later than anything. */
	public static final int NOT_YET = 1_000_000;

	/** When each part landed (call ages), and so where every one is in its build. */
	public static final class Timing {
		private final int[] arrive = new int[COUNT];
		private final boolean[] fast = new boolean[COUNT];
		public final int kind;
		/** Ticks the suit walks off its pad before it comes apart (0 in a rush). */
		public final int walk;
		public final boolean rush;
		public final int latch, unfold;
		private final boolean plates;

		/** {@code landed}: per part (by ordinal) the age it landed at, or -1; {@code fast}: it came as a rescue part. */
		public Timing(int kind, boolean rush, int[] landed, boolean[] fast) {
			this(kind, rush, landed, fast, false);
		}

		/** {@code plates}: {@link MicroRepeaterSchedule#plates}. */
		public Timing(int kind, boolean rush, int[] landed, boolean[] fast, boolean plates) {
			this.kind = kind;
			this.plates = plates;
			this.rush = rush;
			this.walk = rush || plates || kind != KIND_PLATFORM ? 0 : STEP_WALK;
			this.latch = rush ? RUSH_LATCH : plates ? PLATE_LATCH : LATCH_TICKS;
			this.unfold = rush ? RUSH_UNFOLD : plates ? PLATE_UNFOLD : UNFOLD_TICKS;
			for (int i = 0; i < COUNT; i++) {
				arrive[i] = landed[i] < 0 ? NOT_YET + i : landed[i];
				this.fast[i] = fast[i];
			}
		}

		/** The same with a guess for the parts about to land (the body reacts to them coming; nothing else uses it). */
		public Timing expecting(float[] at) {
			int[] l = new int[COUNT];
			for (int i = 0; i < COUNT; i++) {
				l[i] = arrive[i] < NOT_YET ? arrive[i] : at[i] >= 0f ? Math.round(at[i]) : -1;
			}
			return new Timing(kind, rush, l, fast, plates);
		}

		public boolean landed(Part p) {
			return arrive[p.ordinal()] < NOT_YET;
		}

		/** Did {@code p} come as a rescue part (faster flight, latch and unfold)? */
		public boolean rescued(Part p) {
			return fast[p.ordinal()];
		}

		/** How long before landing {@code p} is felt coming. */
		public int approach(Part p) {
			return fast[p.ordinal()] ? RESCUE_APPROACH_TICKS : APPROACH_TICKS;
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

		/** The tick {@code p} latches onto the body. */
		public int arrive(Part p) {
			return arrive[p.ordinal()];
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

		/** The whole call: every part has finished (the last is the faceplate, but for a suit in plates, whose parts go on as they come). */
		public int total() {
			int at = 0;
			for (Part p : PARTS) {
				at = Math.max(at, done(p));
			}
			return at;
		}

		/** 0 before the latch .. 1 built, for drawing (fractional age). */
		public float build(Part p, float age) {
			return clamp01((age - arrive(p)) / buildTicks(p));
		}

		/** 0..1 through the unfold (after the latch jolt). */
		public float unfold(Part p, float age) {
			return clamp01((age - arrive(p) - latch(p)) / unfold(p));
		}

		/**
		 * v0.18.7 (user: "animations for which piece is flying to the player next"): the part that lands next after {@code age} (the
		 * earliest {@link #arrive} still to come; ties go to the arrival order), or null once every part has landed. The body's
		 * anticipation pose (client {@code MicroRepeaterPose}) turns to it and readies the limb it lands on.
		 */
		public Part next(float age) {
			Part best = null;
			for (Part p : PARTS) {
				if (landed(p) && arrive(p) > age && (best == null || arrive(p) < arrive(best))) {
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

	/** The worn bit is set but the item isn't on this client: this long it may still be on its way. */
	public static final int ITEM_LATE = 40;

	/**
	 * Has the worn armour taken over drawing its slot from the parts? The call's state and the item come in different packets, and not always in
	 * that order: until the item has been seen there, whole, the parts go on being drawn (else there is a moment with a bare body).
	 *
	 * @param worn the call says the piece is on
	 * @param there the piece is in the slot on this client
	 * @param seen it was there before in this call (so now it was taken off again)
	 * @param since ticks since it was due on
	 * @param progress how much of the worn piece is drawn (0..1)
	 */
	public static boolean takenOver(boolean worn, boolean there, boolean seen, float since, float progress) {
		if (!worn) {
			return false;
		}
		return there ? progress >= 1f : seen || since > ITEM_LATE;
	}
}
