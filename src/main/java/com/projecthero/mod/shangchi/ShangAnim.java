package com.projecthero.mod.shangchi;

/**
 * v0.18.11 Shang-Chi: his body clips. The server picks one per move, every client plays it ({@code ShangClips}). {@link #hit} is the tick
 * the blow lands in the clip; the server lands the damage on it.
 */
public final class ShangAnim {
	public static final int NONE = 0;
	/** Iron Fist: lead palm, straight punch, spinning back kick, double palm. */
	public static final int FIST_1 = 1, FIST_2 = 2, FIST_3 = 3, FIST_4 = 4;
	/** Wind: circling palm, backhand, crescent kick, opening arms. */
	public static final int WIND_1 = 5, WIND_2 = 6, WIND_3 = 7, WIND_4 = 8;
	/** One arm flung out: a ring leaves it. */
	public static final int SHOOT_R = 9, SHOOT_L = 10;
	public static final int WHIP = 11, THROW = 12, GRAB = 13, PALM_HOLD = 14, PALM = 15, DRAGON = 16, DASH = 17, KICK = 18, COUNTER = 19, THROW_OVER = 20,
			SHIELD = 21, HOOK = 22, STOMP = 23, CALL = 24, STEPS = 25, LAND = 26;
	/** Without rings: the low spin, the high kick, blow after blow, forearms up. And the bow, fist in palm. */
	public static final int SWEEP = 27, CRESCENT = 28, FLURRY = 29, GUARD = 30, BOW = 31;
	/** The Temple Master, worn out: on one knee. */
	public static final int KNEEL = 32;

	/** The kit's second round. A whip in each hand; the arms spread for the volley; the spinning kick with the rings on his leg; both arms out before him. */
	public static final int SPIN = 33, VOLLEY = 34, RING_KICK = 35, BEAMS = 36;
	/** Fist into the ground; arms pulled apart; both hands down behind him; the hammer over his head; hands to his sides, the rings off or on; an arm out and beckoning. */
	public static final int SLAM = 37, BURST = 38, LAUNCH = 39, HAMMER = 40, RINGS_OFF = 41, RINGS_ON = 42, FETCH = 43, DRILL = 44, PUSH = 45;
	/** The Temple Master high over the last piece: both hands round the ball that {@code MasterCourt} draws between them. */
	public static final int BALL_HOLD = 46;
	/** Holding up the other Earth: low, both arms thrown up, and there they stay; his strength gone: down on one knee. */
	public static final int SKY_HOLD = 47, SKY_FALL = 48;

	private ShangAnim() {
	}

	public static int length(int anim) {
		return switch (anim) {
			case FIST_1, FIST_2, WIND_1, WIND_2 -> 11;
			case FIST_3, WIND_3 -> 15;
			case FIST_4, WIND_4 -> 18;
			case SHOOT_R, SHOOT_L -> 8;
			case WHIP -> 20;
			case THROW -> 20;
			case GRAB -> 30;
			case PALM_HOLD, BALL_HOLD, SKY_HOLD, SHIELD, STEPS, FLURRY, GUARD, KNEEL, SPIN, BEAMS, VOLLEY, DRILL -> 20000;
			case RING_KICK -> 18;
			case SLAM -> 18;
			case BURST -> 14;
			case LAUNCH -> 16;
			case HAMMER -> 28;
			case RINGS_OFF -> 26;
			case RINGS_ON -> 34; // until the last one sits
			case FETCH -> 14;
			case PUSH -> 16;
			case SWEEP -> 18;
			case CRESCENT -> 16;
			case BOW -> 34;
			case PALM -> 18;
			case DRAGON -> 60;
			case DASH -> 12;
			case KICK -> 16;
			case COUNTER -> 14;
			case THROW_OVER -> 18;
			case HOOK -> 10;
			case STOMP -> 16;
			case CALL -> 14;
			case SKY_FALL -> 44;
			case LAND -> 10;
			default -> 0;
		};
	}

	public static int hit(int anim) {
		return switch (anim) {
			case FIST_1, FIST_2, WIND_1, WIND_2 -> 3;
			case FIST_3, WIND_3 -> 6;
			case FIST_4, WIND_4 -> 6;
			case SHOOT_R, SHOOT_L -> 2;
			case WHIP -> 7;
			case THROW -> 5;
			case GRAB -> 16;
			case PALM -> 4;
			case DRAGON -> 22;
			case THROW_OVER -> 5;
			case STOMP -> 6;
			case SWEEP -> 7;
			case CRESCENT -> 6;
			case RING_KICK -> 8;
			case SLAM -> 7;
			case BURST -> 3;
			case HAMMER -> 16;
			case PUSH -> 5;
			default -> 0;
		};
	}

	/** Not fighting: no stance after it. */
	public static boolean calm(int id) {
		return id == RINGS_OFF || id == RINGS_ON || id == FETCH || id == BOW;
	}
}
