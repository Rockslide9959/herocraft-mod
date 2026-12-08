package com.projecthero.mod.space.village;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvent;

/** v0.18.2: the Moon villages' sounds: vanilla ones, named in sounds.json ({@code docs/SOUND_CLEANUP_V0182.md}). */
public final class MoonVillageSounds {
	public static final SoundEvent FOLK_AMBIENT = register("moonfolk_ambient");
	public static final SoundEvent FOLK_YES = register("moonfolk_yes");
	public static final SoundEvent FOLK_NO = register("moonfolk_no");
	public static final SoundEvent FOLK_HURT = register("moonfolk_hurt");
	public static final SoundEvent FOLK_DEATH = register("moonfolk_death");
	public static final SoundEvent FOLK_CHEER = register("moonfolk_cheer");
	public static final SoundEvent VEIL = register("air_veil");
	public static final SoundEvent HORN = register("bone_horn");
	public static final SoundEvent RUMBLE = register("maw_rumble");

	private MoonVillageSounds() {
	}

	public static void initialize() {
	}

	private static SoundEvent register(String name) {
		var id = ProjectHeroMod.id(name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}
}
