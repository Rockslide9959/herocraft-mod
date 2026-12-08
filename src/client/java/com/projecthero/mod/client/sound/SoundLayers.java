package com.projecthero.mod.client.sound;

import java.util.HashMap;
import java.util.List;
import java.util.ArrayList;
import java.util.Map;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.projecthero.mod.ProjectHeroMod;

import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;

import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.util.valueproviders.ConstantFloat;

/**
 * v0.18.2 (the sounds our scripts synthesised are vanilla sounds now): sounds.json can only pick ONE of an event's files, and one
 * vanilla sample is often too thin for a big move. {@code assets/<namespace>/sound_layers.json} names the extra sounds.json entries
 * that play together with an event, each with a delay in ticks: {@code "gun_pistol_fire": {"gun_pistol_fire.layer1": 0}}. Every
 * caller keeps playing the one event. A layer sits where the event's own sound is, at its volume and pitch (following it, so loops
 * fade and stop together), carries the event's id (a stop-sound packet stops it too) and has no subtitle of its own. Written by
 * {@code scratchpad/sounds_v0182/apply.js}.
 */
public final class SoundLayers {
	private record Extra(ResourceLocation event, int delay) {
	}

	private static Map<ResourceLocation, List<Extra>> layers = Map.of();

	private SoundLayers() {
	}

	public static void initialize() {
		ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(new SimpleSynchronousResourceReloadListener() {
			@Override
			public ResourceLocation getFabricId() {
				return ProjectHeroMod.id("sound_layers");
			}

			@Override
			public void onResourceManagerReload(ResourceManager manager) {
				load(manager);
			}
		});
	}

	private static void load(ResourceManager manager) {
		Map<ResourceLocation, List<Extra>> found = new HashMap<>();
		for (String ns : manager.getNamespaces()) {
			Resource file = ns.startsWith(ProjectHeroMod.MOD_ID) ? manager.getResource(ResourceLocation.fromNamespaceAndPath(ns, "sound_layers.json")).orElse(null) : null;
			if (file == null) {
				continue;
			}
			try (var in = file.openAsReader()) {
				for (Map.Entry<String, JsonElement> e : JsonParser.parseReader(in).getAsJsonObject().entrySet()) {
					List<Extra> extras = new ArrayList<>();
					e.getValue().getAsJsonObject().entrySet()
							.forEach(l -> extras.add(new Extra(ResourceLocation.fromNamespaceAndPath(ns, l.getKey()), l.getValue().getAsInt())));
					found.put(ResourceLocation.fromNamespaceAndPath(ns, e.getKey()), extras);
				}
			} catch (java.io.IOException | RuntimeException e) {
				ProjectHeroMod.LOGGER.warn("[Sounds] cannot read {}:sound_layers.json", ns, e);
			}
		}
		layers = found;
	}

	/** The engine just started {@code main}: its layers start with it. */
	public static void started(SoundEngine engine, SoundManager manager, SoundInstance main) {
		List<Extra> extras = main instanceof Layer ? null : layers.get(main.getLocation());
		if (extras == null || main.getSound() == null) {
			return;
		}
		for (Extra extra : extras) {
			Layer layer = new Layer(main, extra.event, manager);
			int delay = main.isLooping() ? 0 : Math.round(extra.delay / Mth.clamp(layer.getCallerPitch(), 0.5f, 2f));
			if (delay > 0) {
				engine.playDelayed(layer, delay);
			} else {
				engine.play(layer);
			}
		}
	}

	private static final class Layer extends AbstractTickableSoundInstance {
		private final SoundInstance main;
		private final ResourceLocation event;
		private final SoundManager manager;
		private final float mainVolume, mainPitch;
		private final float reach;

		Layer(SoundInstance main, ResourceLocation event, SoundManager manager) {
			super(SoundEvent.createVariableRangeEvent(main.getLocation()), main.getSource(), SoundInstance.createUnseededRandom());
			this.main = main;
			this.event = event;
			this.manager = manager;
			this.mainVolume = Math.max(0.001f, main.getSound().getVolume().sample(random));
			this.mainPitch = Math.max(0.001f, main.getSound().getPitch().sample(random));
			this.looping = main.isLooping();
			this.delay = 0;
			this.relative = main.isRelative();
			this.attenuation = main.getAttenuation();
			copy();
			this.reach = main.isLooping() ? 1f : Math.max(1f, main.getVolume() / mainVolume);
		}

		float getCallerPitch() {
			return pitch;
		}

		/** Where the event's own sound is now, at the volume and pitch its caller asked for (louder than 1 means heard from further off). */
		private void copy() {
			x = main.getX();
			y = main.getY();
			z = main.getZ();
			volume = Math.min(1f, main.getVolume() / mainVolume);
			pitch = main.getPitch() / mainPitch;
		}

		@Override
		public WeighedSoundEvents resolve(SoundManager sounds) {
			WeighedSoundEvents events = sounds.getSoundEvent(event);
			if (events == null) {
				sound = SoundManager.EMPTY_SOUND;
				return null;
			}
			Sound s = events.getSound(random);
			sound = s == SoundManager.EMPTY_SOUND ? s : new Sound(s.getLocation(), ConstantFloat.of(s.getVolume().sample(random)), ConstantFloat.of(s.getPitch().sample(random)),
					s.getWeight(), s.getType(), s.shouldStream(), s.shouldPreload(), Math.round(s.getAttenuationDistance() * reach));
			return events;
		}

		@Override
		public void tick() {
			if (manager.isActive(main)) {
				copy();
			} else if (looping) {
				stop();
			}
		}

		@Override
		public boolean canStartSilent() {
			return looping;
		}
	}
}
