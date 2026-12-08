package com.projecthero.mod.saiyan.ape;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;

/** v0.18.2: the Great Ape's sounds (sounds.json: vanilla recordings, pitched down and layered). */
public final class ApeSounds {
	public static final SoundEvent HEARTBEAT = register("heartbeat");
	public static final SoundEvent GROW = register("grow");
	public static final SoundEvent ROAR = register("roar");
	public static final SoundEvent ROAR_LOW = register("roar_low");
	public static final SoundEvent GROWL = register("growl");
	public static final SoundEvent HURT = register("hurt");
	public static final SoundEvent STEP = register("step");
	public static final SoundEvent STOMP = register("stomp");
	public static final SoundEvent POUND = register("pound");
	public static final SoundEvent CHEST = register("chest");
	public static final SoundEvent BLAST_CHARGE = register("blast_charge");
	public static final SoundEvent BLAST_FIRE = register("blast_fire");
	public static final SoundEvent BLAST_BOOM = register("blast_boom");
	public static final SoundEvent SHRINK = register("shrink");

	private ApeSounds() {
	}

	static void initialize() {
	}

	private static SoundEvent register(String path) {
		ResourceLocation id = ProjectHeroMod.id("saiyan_ape_" + path);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}
}
