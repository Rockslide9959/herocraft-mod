package com.projecthero.mod.viltrumitepower;

/** v0.18.11 the Viltrumite power's body clips. The server picks one, every client plays it; {@link #hit} is the tick the blow lands. */
public final class VpAnim {
	public static final int NONE = 0, HOOK_R = 1, HOOK_L = 2, KNEE = 3, SMASH = 4, RUSH = 5, GRAB = 6, HOLD = 7, PUMMEL = 8, THROW = 9, HEADBUTT = 10, DRAG = 11,
			SLAM = 12, HAMMER = 13, CLAP = 14, DASH = 15, FLYBY = 16, BRACE = 17, ANSWER = 18, RISE = 19, DIVE = 20, ROAR = 21, SWITCH = 22, AWAKEN = 23;

	private VpAnim() {
	}

	public static int length(int anim) {
		return switch (anim) {
			case HOOK_R, HOOK_L -> 11;
			case KNEE -> 12;
			case SMASH, HAMMER -> 18;
			case RUSH, DRAG, FLYBY -> 40;
			case GRAB, HEADBUTT, ANSWER -> 14;
			case HOLD, BRACE, RISE, DIVE -> 20000;
			case PUMMEL -> 7;
			case THROW, CLAP, SLAM -> 16;
			case DASH -> 14;
			case ROAR -> 26;
			case SWITCH -> 12;
			case AWAKEN -> 160;
			default -> 0;
		};
	}

	public static int hit(int anim) {
		return switch (anim) {
			case HOOK_R, HOOK_L, KNEE -> 3;
			case SMASH -> 5;
			case HAMMER -> 6;
			case HEADBUTT, THROW, CLAP -> 4;
			case ROAR -> 6;
			default -> 0;
		};
	}
}
