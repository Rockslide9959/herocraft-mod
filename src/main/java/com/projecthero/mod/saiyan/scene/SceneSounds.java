package com.projecthero.mod.saiyan.scene;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;

/**
 * v0.18.5: the God ritual's and the Blue awakening's scores -- one mixed track each (music bed, aura roar, effects), synthesised by
 * {@code scratchpad/saiyan/scene_score.js} to the scenes' ticks (no voices, nothing sampled). The client plays them in step with the
 * scene ({@code client/saiyan/scene/SceneScore}); the server's cues play nothing.
 */
public final class SceneSounds {
	public static final SoundEvent GOD_SCORE = register("saiyan_scene_god_score");
	public static final SoundEvent BLUE_SCORE = register("saiyan_scene_blue_score");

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
