package com.projecthero.mod.shazam;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;

/**
 * v0.17.3 Shazam: the power's own sound events. The word and the crackle reuse vanilla files ({@code sounds.json}): what they
 * add is the subtitle and a volume the power keeps low. {@link #TRANSFORM} is the user's own clip ({@code sounds/shazam/transform.ogg}).
 */
public final class ShazamSounds {
	/** The word's magic thunder (subtitle "SHAZAM!"). */
	public static final SoundEvent WORD = register("shazam_word");
	/** A lightning move's crackle (Lightning Hand, Zeus Storm, the dash trail). */
	public static final SoundEvent CRACKLE = register("shazam_crackle");

	/**
	 * v0.18.2 (user: "make this sound effect play when shazam players transform"): 4.9 s, the shout at once, the thunder peaking about
	 * 1.6 s in. Heard fading out to {@link ShazamConfig#WORD_HEARD_RANGE} blocks ({@code attenuation_distance} in sounds.json matches).
	 */
	public static final SoundEvent TRANSFORM = registerFixed("shazam_transform", (float) ShazamConfig.WORD_HEARD_RANGE);

	private ShazamSounds() {
	}

	public static void initialize() {
	}

	private static SoundEvent registerFixed(String path, float range) {
		ResourceLocation id = ProjectHeroMod.id(path);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createFixedRangeEvent(id, range));
	}

	private static SoundEvent register(String path) {
		ResourceLocation id = ProjectHeroMod.id(path);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}
}
