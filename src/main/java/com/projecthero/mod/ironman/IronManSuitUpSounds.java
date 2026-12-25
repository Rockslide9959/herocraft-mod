package com.projecthero.mod.ironman;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;

/**
 * v0.18.11 (user: "can you add the sound effects from the suitups from the video to the suitups in game please"): the suit-up
 * sounds, cut from the user's film reel ("All Iron Man Suit Up Scenes (2008-2019)") by {@code scratchpad/v01811/suitup_sounds.js},
 * which holds the time of every cut. {@link #REACTOR_HUM} is the only recreated one (the film's hum always has music over it).
 * docs/IRONMAN_SUITUP_SOUNDS.md says which scene each comes from and where it plays.
 *
 * <p>Play them with {@link IronManSounds#play} / {@link IronManSounds#playAt} on the tick the piece moves, once. Every one is short
 * (1.6 s at most), so a suit-up that is cut short goes quiet by itself.
 */
public final class IronManSuitUpSounds {
	/** A robot arm or a suit's motor turning: 0.3-0.7 s, five of them. */
	public static final SoundEvent ARM_SERVO = register("arm_servo");
	/** One bolt: 0.1 s, five of them. */
	public static final SoundEvent BOLT = register("bolt");
	/** A row of bolts or small plates ticking shut: 0.7 s and 0.3 s. */
	public static final SoundEvent RATCHET = register("ratchet");
	/** A plate snapping onto the body: 0.13 s, six of them. */
	public static final SoundEvent LOCK = register("lock");
	/** A plate let go: 0.1-0.2 s, five of them. */
	public static final SoundEvent UNLOCK = register("unlock");
	/** A big piece dropping home, with weight under it: three of them. */
	public static final SoundEvent LOCK_HEAVY = register("lock_heavy");
	/** Plates sliding over each other, half hiss: 0.2 s, four of them. */
	public static final SoundEvent SLIDE = register("slide");
	/** The helmet folding shut; its last clunk is 0.5 s in. */
	public static final SoundEvent HELMET_CLOSE = register("helmet_close");
	public static final SoundEvent FACEPLATE_SHUT = register("faceplate_shut");
	public static final SoundEvent FACEPLATE_OPEN = register("faceplate_open");
	/** The rising tone of a reactor lighting: 0.7-0.9 s. */
	public static final SoundEvent REACTOR_ON = register("reactor_on");
	/** Recreated, not from the film: the low hum that goes under {@link #REACTOR_ON}. */
	public static final SoundEvent REACTOR_HUM = register("reactor_hum");
	/** A flying piece's jet: 0.4-0.9 s. */
	public static final SoundEvent THRUSTER = register("thruster");
	/** A flying piece hitting the body: four of them. */
	public static final SoundEvent PIECE_HIT = register("piece_hit");
	public static final SoundEvent FLOOR_OPEN = register("floor_open");
	public static final SoundEvent FLOOR_SHUT = register("floor_shut");
	/** The Mark V's suitcase springing up over the shoulders. */
	public static final SoundEvent CASE_OPEN = register("case_open");
	/** The Mark V's small plates fanning out along a limb: three of them. */
	public static final SoundEvent CASE_PLATES = register("case_plates");
	/** A standing suit opening, all of it: 1.5 s. */
	public static final SoundEvent SUIT_OPEN = register("suit_open");
	/** A standing suit folding shut: 0.8 s and 1.0 s. */
	public static final SoundEvent SUIT_CLOSE = register("suit_close");

	// the Hulkbuster's own, heavier and heard further away
	/** Big motors: 1 s, two of them. */
	public static final SoundEvent HB_SERVO = register("hb_servo");
	/** A whole arm: it flies in, seats 0.4 s in, and three bolts drive home by 0.8 s. */
	public static final SoundEvent HB_ARM_IN = register("hb_arm_in");
	/** Three bolts: 0.4 s. */
	public static final SoundEvent HB_RATCHET = register("hb_ratchet");
	/** A plate seating: 0.3 s, four of them. */
	public static final SoundEvent HB_LOCK = register("hb_lock");
	/** The heaviest hit, for the body coming down: two of them. */
	public static final SoundEvent HB_SLAM = register("hb_slam");
	public static final SoundEvent HB_STEP = register("hb_step");
	/** A part flying in: 1.0 s and 0.5 s. */
	public static final SoundEvent HB_FLY = register("hb_fly");
	/** The helmet: 0.85 s, its last clunk 0.7 s in. */
	public static final SoundEvent HB_HELMET = register("hb_helmet");
	/** The rising whine as it powers up: 0.8 s. */
	public static final SoundEvent HB_CHARGE = register("hb_charge");

	private IronManSuitUpSounds() {
	}

	public static void initialize() {
		// referencing the class registers every event
	}

	private static SoundEvent register(String name) {
		ResourceLocation id = ResourceLocation.fromNamespaceAndPath(ProjectHeroMod.MOD_ID, "ironman_suitup_" + name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}
}
