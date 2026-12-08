package com.projecthero.mod.client.mixin;

import java.util.Map;

import com.projecthero.mod.client.sound.SoundLayers;

import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.ChannelAccess;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.client.sounds.SoundManager;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** v0.18.2: a sound event with extra layers ({@link SoundLayers}) starts them with its own sound. */
@Mixin(SoundEngine.class)
public abstract class SoundLayersMixin {
	@Shadow
	@Final
	private SoundManager soundManager;
	@Shadow
	@Final
	private Map<SoundInstance, ChannelAccess.ChannelHandle> instanceToChannel;

	@Inject(method = "play", at = @At("RETURN"), require = 0)
	private void projecthero$layers(SoundInstance sound, CallbackInfo ci) {
		if (sound != null && instanceToChannel.containsKey(sound)) {
			SoundLayers.started((SoundEngine) (Object) this, soundManager, sound);
		}
	}
}
