package com.projecthero.mod.space.mob;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvent;

/**
 * v0.17.7 space phase 3: the space mobs' and the Ares Colossus's sound events. Each is a {@code sounds.json} entry built from
 * re-pitched vanilla sounds (written by {@code scratchpad/space_v0177_phase3_assets.js}), so they have their own subtitles and a
 * resource pack can replace them one by one.
 */
public final class SpaceMobSounds {
	public static final SoundEvent SENTINEL_AMBIENT = register("lunar_sentinel_ambient");
	public static final SoundEvent SENTINEL_HURT = register("lunar_sentinel_hurt");
	public static final SoundEvent SENTINEL_DEATH = register("lunar_sentinel_death");
	public static final SoundEvent SENTINEL_SHOOT = register("lunar_sentinel_shoot");
	public static final SoundEvent RAIDER_AMBIENT = register("martian_raider_ambient");
	public static final SoundEvent RAIDER_HURT = register("martian_raider_hurt");
	public static final SoundEvent RAIDER_DEATH = register("martian_raider_death");
	public static final SoundEvent RAIDER_WARCRY = register("martian_raider_warcry");
	public static final SoundEvent STALKER_AMBIENT = register("cryo_stalker_ambient");
	public static final SoundEvent STALKER_HURT = register("cryo_stalker_hurt");
	public static final SoundEvent STALKER_DEATH = register("cryo_stalker_death");
	public static final SoundEvent STALKER_FREEZE = register("cryo_stalker_freeze");
	public static final SoundEvent PIRATE_AMBIENT = register("space_pirate_ambient");
	public static final SoundEvent PIRATE_HURT = register("space_pirate_hurt");
	public static final SoundEvent PIRATE_DEATH = register("space_pirate_death");
	public static final SoundEvent PIRATE_SHOOT = register("space_pirate_shoot");
	public static final SoundEvent PIRATE_JETPACK = register("space_pirate_jetpack");
	public static final SoundEvent BOLT_HIT = register("space_bolt_hit");
	public static final SoundEvent COLOSSUS_WAKE = register("ares_colossus_wake");
	public static final SoundEvent COLOSSUS_STEP = register("ares_colossus_step");
	public static final SoundEvent COLOSSUS_SLAM = register("ares_colossus_slam");
	public static final SoundEvent COLOSSUS_BEAM = register("ares_colossus_beam");
	public static final SoundEvent COLOSSUS_ROAR = register("ares_colossus_roar");
	public static final SoundEvent COLOSSUS_HURT = register("ares_colossus_hurt");
	public static final SoundEvent COLOSSUS_DEATH = register("ares_colossus_death");
	public static final SoundEvent COLOSSUS_MUSIC = register("ares_colossus_music");
	// v0.18.2 Moon update
	public static final SoundEvent ASTRONAUT_AMBIENT = register("lost_astronaut_ambient");
	public static final SoundEvent ASTRONAUT_HURT = register("lost_astronaut_hurt");
	public static final SoundEvent ASTRONAUT_DEATH = register("lost_astronaut_death");
	public static final SoundEvent ASTRONAUT_HISS = register("lost_astronaut_hiss");
	public static final SoundEvent ASTRONAUT_BURST = register("lost_astronaut_burst");
	public static final SoundEvent LURKER_AMBIENT = register("dust_lurker_ambient");
	public static final SoundEvent LURKER_HURT = register("dust_lurker_hurt");
	public static final SoundEvent LURKER_DEATH = register("dust_lurker_death");
	public static final SoundEvent LURKER_BURROW = register("dust_lurker_burrow");
	public static final SoundEvent LURKER_BURST = register("dust_lurker_burst");
	public static final SoundEvent HOLLOW_AMBIENT = register("hollow_ambient");
	public static final SoundEvent HOLLOW_HURT = register("hollow_hurt");
	public static final SoundEvent HOLLOW_DEATH = register("hollow_death");
	public static final SoundEvent HOLLOW_LISTEN = register("hollow_listen");
	public static final SoundEvent HOLLOW_SCREECH = register("hollow_screech");

	private SpaceMobSounds() {
	}

	static void initialize() {
	}

	public static Holder<SoundEvent> holder(SoundEvent e) {
		return BuiltInRegistries.SOUND_EVENT.wrapAsHolder(e);
	}

	private static SoundEvent register(String name) {
		var id = ProjectHeroMod.id(name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}
}
