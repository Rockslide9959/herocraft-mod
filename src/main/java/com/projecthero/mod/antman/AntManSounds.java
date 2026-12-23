package com.projecthero.mod.antman;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

/**
 * v0.18.11 (user: "take the shrink sound effects from the video and use that when the player shrinks and grows"): the films' own
 * size-change sounds, cut from the two clips the user gave (mono, trimmed, faded and loudness-normalised, ship publicly like the
 * Saiyan's Dragon Ball clips):
 * <ul>
 *   <li><b>shrink</b> -- Ant-Man (2015), the bathroom scene, 0:49.3-0:51.3: the suit's click and the falling shrink whoosh;</li>
 *   <li><b>grow</b> -- Ant-Man (2015), the lab fight, 3:00.8-3:01.75: Scott popping back up to full size in front of Luis.</li>
 * </ul>
 * Files: {@code assets/projecthero_antman/sounds/{shrink,grow}.ogg}. Shrink plays for every step down (H, Giant-Man back to normal,
 * the shrinking moves); grow for every step up (unshrink, Giant-Man, the growing moves), pitched down a little for Giant-Man.
 */
public final class AntManSounds {
	public static final SoundEvent SHRINK = register("shrink");
	public static final SoundEvent GROW = register("grow");

	private AntManSounds() {
	}

	public static void initialize() {
		// loads the class: the fields register
	}

	private static SoundEvent register(String name) {
		ResourceLocation id = ResourceLocation.fromNamespaceAndPath("projecthero_antman", name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	/** The size-change sound, from where he stands, for everyone near. {@code giant}: the big end of the change is Giant-Man. */
	public static void play(ServerPlayer p, boolean growing, boolean giant) {
		p.level().playSound(null, p.getX(), p.getY() + p.getBbHeight() * 0.5, p.getZ(), growing ? GROW : SHRINK, SoundSource.PLAYERS,
				giant ? 1.4f : 1.0f, giant ? 0.8f : 1.0f);
	}
}
