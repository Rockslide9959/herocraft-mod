package com.projecthero.mod.saiyan.scene;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;

/**
 * v0.18.5: the God ritual's and the Blue awakening's sound effects, cut from the user's Dragon Ball reference clips by
 * {@code scratchpad/saiyan/scene_cut.js} into {@code assets/projecthero/sounds/saiyan/scene/} (shipped publicly, like the v0.17.4 cuts).
 * Played on the server's cues ({@link GodRitual#cue}, {@link BlueAwakening#cue}) so everyone near hears them.
 */
public final class SceneSounds {
	public static final SoundEvent GOD_HUM = register("saiyan_scene_god_hum");
	public static final SoundEvent GOD_RUMBLE = register("saiyan_scene_god_rumble");
	public static final SoundEvent GOD_CHARGE = register("saiyan_scene_god_charge");
	public static final SoundEvent GOD_FLASH = register("saiyan_scene_god_flash");
	public static final SoundEvent GOD_ROAR = register("saiyan_scene_god_roar");
	public static final SoundEvent GOD_BURST = register("saiyan_scene_god_burst");
	public static final SoundEvent BLUE_RUMBLE = register("saiyan_scene_blue_rumble");
	public static final SoundEvent BLUE_STRAIN = register("saiyan_scene_blue_strain");
	public static final SoundEvent BLUE_STRAIN_2 = register("saiyan_scene_blue_strain_2");
	public static final SoundEvent BLUE_GREEN = register("saiyan_scene_blue_green");
	public static final SoundEvent BLUE_BOOM = register("saiyan_scene_blue_boom");
	public static final SoundEvent BLUE_CRACK = register("saiyan_scene_blue_crack");

	private SceneSounds() {
	}

	/** Forces the registrations above. */
	public static void initialize() {
	}

	private static SoundEvent register(String path) {
		ResourceLocation id = ProjectHeroMod.id(path);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}
}
