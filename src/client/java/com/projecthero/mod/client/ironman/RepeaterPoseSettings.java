package com.projecthero.mod.client.ironman;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.projecthero.mod.ProjectHeroMod;

import net.fabricmc.loader.api.FabricLoader;

/**
 * v0.18.7 (user: "make a version of the animations with bent limbs and one without"): the Micro-Repeaters suit-call body style, a
 * client setting switched any time from the Stark Gear screen's header button ({@code StarkGearScreen}). <b>Bent</b>: the
 * call's stances, anticipation and impacts bend the elbows and knees ({@code JointedLimbs}), and the parts building onto the forearm /
 * shin follow the bend. <b>Straight</b> (the default since v0.18.7 round 3, user: "I like the straight limbs much better"): vanilla-style straight limbs -- every pose keeps its hand / foot roughly where the bent
 * one puts it. Saved in {@code config/projecthero_ironman.json} (its own file, so it never clobbers the JARVIS voice setting).
 */
public final class RepeaterPoseSettings {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	private static final class Settings {
		boolean repeaterBentLimbs = false;
		/**
		 * Settings version: 0 = saved before Straight became the default (no key in the file; Gson keeps this 0), 2 = now. A file
		 * below 2 is moved to Straight once -- it cannot tell "never touched" from "picked Bent", and the default was Bent then.
		 */
		int repeaterLimbsVersion;
	}

	private static final int LIMBS_VERSION = 2;

	private static Settings settings;

	private RepeaterPoseSettings() {
	}

	/** Bent limbs (elbows / knees) in the Micro-Repeaters call animations? */
	public static boolean bent() {
		return settings().repeaterBentLimbs;
	}

	public static void setBent(boolean bent) {
		settings().repeaterBentLimbs = bent;
		save();
	}

	private static Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve("projecthero_ironman.json");
	}

	private static Settings settings() {
		if (settings == null) {
			settings = new Settings();
			Path f = file();
			if (Files.exists(f)) {
				try (Reader r = Files.newBufferedReader(f)) {
					Settings read = GSON.fromJson(r, Settings.class);
					if (read != null) {
						settings = read;
					}
				} catch (Exception e) {
					ProjectHeroMod.LOGGER.warn("[ProjectHero] could not read {}: {}", f, e.toString());
				}
			}
			if (settings.repeaterLimbsVersion < LIMBS_VERSION) {
				settings.repeaterBentLimbs = false;
				settings.repeaterLimbsVersion = LIMBS_VERSION;
				save();
			}
		}
		return settings;
	}

	private static void save() {
		try {
			Files.createDirectories(file().getParent());
			try (Writer w = Files.newBufferedWriter(file())) {
				GSON.toJson(settings(), w);
			}
		} catch (Exception e) {
			ProjectHeroMod.LOGGER.warn("[ProjectHero] could not save {}: {}", file(), e.toString());
		}
	}
}
