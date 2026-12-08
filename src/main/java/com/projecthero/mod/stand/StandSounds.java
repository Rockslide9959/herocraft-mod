package com.projecthero.mod.stand;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;

/**
 * v0.17.2: every Stand sound slot. The user is recording the voice lines and SFX, so each event is its own named slot
 * ({@code projecthero:stand.star_platinum.<name>}); for now {@code sounds.json} points each at a vanilla sound (as an
 * {@code "type": "event"} reference). To use a real clip, drop {@code assets/projecthero/sounds/stand/star_platinum/<name>.ogg}
 * in and change that entry's sound to {@code "projecthero:stand/star_platinum/<name>"} -- the list is in
 * {@code docs/STAR_PLATINUM_DESIGN.md}. Only Stand users ever hear them ({@link Stands#sound}).
 */
public final class StandSounds {
	public static final SoundEvent SUMMON = register("summon");
	public static final SoundEvent DISMISS = register("dismiss");
	public static final SoundEvent MENACING = register("menacing");
	public static final SoundEvent PUNCH = register("punch");
	public static final SoundEvent ORA_RUSH = register("ora_rush");
	/** v0.17.2: the user's clips -- the single ORA that ends the barrage, and the ORA ORA ORA under it. */
	public static final SoundEvent ORA = register("ora");
	public static final SoundEvent ORA_BARRAGE = register("ora_barrage");
	public static final SoundEvent ORA_FINISHER = register("ora_finisher");
	public static final SoundEvent STAR_FINGER = register("star_finger");
	public static final SoundEvent GRAB = register("grab");
	public static final SoundEvent THROW = register("throw");
	public static final SoundEvent FLICK = register("bearing_flick");
	public static final SoundEvent LEAP = register("leap");
	public static final SoundEvent DASH = register("dash");
	public static final SoundEvent BREAKER_CHARGE = register("breaker_charge");
	public static final SoundEvent STAR_BREAKER = register("star_breaker");
	public static final SoundEvent TIME_STOP = register("time_stop");
	public static final SoundEvent TIME_RESUME = register("time_resume");
	public static final SoundEvent CLOCK_TICK = register("clock_tick");
	public static final SoundEvent GUARD = register("guard");
	public static final SoundEvent CATCH = register("catch");
	public static final SoundEvent SIGHT = register("precision_sight");
	public static final SoundEvent INHALE = register("inhale");
	public static final SoundEvent UPPERCUT = register("uppercut");
	public static final SoundEvent YARE_YARE = register("yare_yare");
	public static final SoundEvent AWAKEN = register("awaken");

	// ---------------------------------------------------------------- v0.18.2: The World (projecthero:stand.the_world.<name>)
	public static final SoundEvent TW_SUMMON = tw("summon");
	public static final SoundEvent TW_DISMISS = tw("dismiss");
	public static final SoundEvent TW_MENACING = tw("menacing");
	public static final SoundEvent TW_PUNCH = tw("punch");
	public static final SoundEvent TW_MUDA = tw("muda");
	public static final SoundEvent TW_MUDA_BARRAGE = tw("muda_barrage");
	public static final SoundEvent TW_MUDA_FINISHER = tw("muda_finisher");
	public static final SoundEvent TW_GRAB = tw("grab");
	public static final SoundEvent TW_THROW = tw("throw");
	public static final SoundEvent TW_LEAP = tw("leap");
	public static final SoundEvent TW_BREAKER_CHARGE = tw("breaker_charge");
	public static final SoundEvent TW_WRYYY = tw("wryyy");
	/** "ZA WARUDO! Toki wo tomare!" -- the user's clip goes here. */
	public static final SoundEvent TW_TIME_STOP = tw("time_stop");
	/** "Toki wa ugoki dasu." */
	public static final SoundEvent TW_TIME_RESUME = tw("time_resume");
	public static final SoundEvent TW_CLOCK_TICK = tw("clock_tick");
	public static final SoundEvent TW_GUARD = tw("guard");
	public static final SoundEvent TW_CATCH = tw("catch");
	public static final SoundEvent TW_KICK = tw("kick");
	public static final SoundEvent TW_KNIFE_THROW = tw("knife_throw");
	/** "ROAD ROLLER DA!" */
	public static final SoundEvent TW_ROAD_ROLLER = tw("road_roller");
	public static final SoundEvent TW_TIME_STEP = tw("time_step");

	// ---------------------------------------------------------------- v0.18.2: Tusk (projecthero:stand.tusk.<name>)
	public static final SoundEvent TUSK_SUMMON = tusk("summon");
	public static final SoundEvent TUSK_NAIL = tusk("nail_shot");
	public static final SoundEvent TUSK_GOLDEN = tusk("golden_nail");
	public static final SoundEvent TUSK_HOLE = tusk("hole");
	public static final SoundEvent TUSK_WORMHOLE = tusk("wormhole");
	public static final SoundEvent TUSK_INFINITE = tusk("infinite_rotation");
	public static final SoundEvent TUSK_ACT = tusk("act_change");
	/** The user's clip: Johnny's ORA ORA ORA, for Act 4's barrage and the Golden Spin beatdown. */
	public static final SoundEvent TUSK_ORA_BARRAGE = tusk("ora_barrage");
	/** The awakening scene's one track, made from the user's clip (scratchpad/stands_v0182/make_awakening_track.js); the client plays it. */
	public static final SoundEvent TUSK_AWAKENING = tusk("awakening");
	/** Act 1's soft taps in it: off the ground, and landing. */
	public static final SoundEvent TUSK_HOP = tusk("hop");
	public static final SoundEvent TUSK_BOUNCE = tusk("bounce");
	public static final SoundEvent TUSK_LEAP = tusk("leap");
	public static final SoundEvent TUSK_WHISTLE = tusk("whistle");

	// ---------------------------------------------------------------- v0.18.2: Mandom (projecthero:stand.mandom.<name>)
	public static final SoundEvent MANDOM_SUMMON = mandom("summon");
	/** The user's clip (docs/reference/mandom), 3.3 s, loud from its first tenth of a second: {@code Mandom.rewindSound}. */
	public static final SoundEvent MANDOM_REWIND = mandom("rewind");
	public static final SoundEvent MANDOM_SHOT = mandom("revolver_shot");
	public static final SoundEvent MANDOM_RELOAD = mandom("reload");
	public static final SoundEvent MANDOM_CLICK = mandom("empty_click");

	/** Star Platinum's slot -> The World's own (so DIO never shouts ORA). Anything without its own slot plays as it is. */
	private static final java.util.Map<SoundEvent, SoundEvent> THE_WORLD = java.util.Map.ofEntries(
			java.util.Map.entry(SUMMON, TW_SUMMON), java.util.Map.entry(DISMISS, TW_DISMISS), java.util.Map.entry(MENACING, TW_MENACING),
			java.util.Map.entry(PUNCH, TW_PUNCH), java.util.Map.entry(ORA, TW_MUDA), java.util.Map.entry(ORA_RUSH, TW_MUDA),
			java.util.Map.entry(ORA_BARRAGE, TW_MUDA_BARRAGE), java.util.Map.entry(ORA_FINISHER, TW_MUDA_FINISHER),
			java.util.Map.entry(GRAB, TW_GRAB), java.util.Map.entry(THROW, TW_THROW), java.util.Map.entry(LEAP, TW_LEAP),
			java.util.Map.entry(DASH, TW_TIME_STEP), java.util.Map.entry(BREAKER_CHARGE, TW_BREAKER_CHARGE),
			java.util.Map.entry(STAR_BREAKER, TW_WRYYY), java.util.Map.entry(TIME_STOP, TW_TIME_STOP),
			java.util.Map.entry(TIME_RESUME, TW_TIME_RESUME), java.util.Map.entry(CLOCK_TICK, TW_CLOCK_TICK),
			java.util.Map.entry(GUARD, TW_GUARD), java.util.Map.entry(CATCH, TW_CATCH), java.util.Map.entry(UPPERCUT, TW_KICK),
			java.util.Map.entry(FLICK, TW_KNIFE_THROW), java.util.Map.entry(YARE_YARE, TW_MENACING));
	private static final java.util.Map<SoundEvent, SoundEvent> TUSK = java.util.Map.of(SUMMON, TUSK_SUMMON, LEAP, TUSK_LEAP,
			ORA_BARRAGE, TUSK_ORA_BARRAGE, ORA, ORA_FINISHER);
	private static final java.util.Map<SoundEvent, SoundEvent> MANDOM = java.util.Map.of(SUMMON, MANDOM_SUMMON);

	/** v0.18.2: {@code event} as {@code type} voices it (Star Platinum's slots are the shared names). */
	public static SoundEvent of(StandType type, SoundEvent event) {
		if (type == null || type == StandType.STAR_PLATINUM) {
			return event;
		}
		java.util.Map<SoundEvent, SoundEvent> m = type == StandType.THE_WORLD ? THE_WORLD : type == StandType.TUSK ? TUSK
				: type == StandType.MANDOM ? MANDOM : null;
		return m == null ? event : m.getOrDefault(event, event);
	}

	private static SoundEvent tw(String name) {
		return registerAs("stand.the_world." + name);
	}

	private static SoundEvent tusk(String name) {
		return registerAs("stand.tusk." + name);
	}

	private static SoundEvent mandom(String name) {
		return registerAs("stand.mandom." + name);
	}

	private static SoundEvent registerAs(String path) {
		ResourceLocation id = ProjectHeroMod.id(path);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	private StandSounds() {
	}

	private static SoundEvent register(String name) {
		ResourceLocation id = ProjectHeroMod.id("stand.star_platinum." + name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	/** Loads the class (registers every event). */
	public static void initialize() {
	}
}
