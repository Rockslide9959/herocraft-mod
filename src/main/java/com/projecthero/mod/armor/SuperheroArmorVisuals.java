package com.projecthero.mod.armor;

import java.util.LinkedHashMap;
import java.util.Map;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.resources.ResourceLocation;

/**
 * The registry of {@link ArmorVisualDefinition}s, keyed by armour-set id ({@code thor},
 * {@code mark_1}, {@code mark_2}, {@code mark_iii}, {@code mark_4}, {@code mark_v}, {@code mark_6},
 * {@code mark_vii}). This is the one place that maps "which suit" to "which model / texture /
 * animation"; the shared {@link com.projecthero.mod.client.render.SuperheroArmorModel} just asks this
 * class.
 *
 * <p>{@code thor} uses the shared {@code crimson_vanguard} geometry + animation with its own texture.
 * Every Iron Man mark (1-7) ships its own {@code geo/<set>.geo.json} built from a bespoke plated model
 * around a real player-skin texture, but all still point at {@link #SHARED_ANIMATION} -- the geo files
 * reuse crimson_vanguard's bone names so the shared idle / assemble / helmet / flight clips drive them
 * too. See docs/ARMOR_MODELS.md.
 *
 * <p>Adding a brand-new armour set: register its item as a
 * {@link com.projecthero.mod.armor.SuperheroArmorItem} whose {@code armorSetId()} returns a new id, and
 * add a {@link #register} line for that id. If you forget, it falls back to {@link #DEFAULT}
 * (crimson_vanguard) rather than crashing.
 */
public final class SuperheroArmorVisuals {
	/** Shared geometry file (GeckoLib default armour bone names). */
	public static final ResourceLocation SHARED_GEO = ProjectHeroMod.id("geo/crimson_vanguard.geo.json");
	/** Shared animation file (idle / assemble / disassemble / helmet / repulsor / flight / landing). */
	public static final ResourceLocation SHARED_ANIMATION = ProjectHeroMod.id("animations/crimson_vanguard.animation.json");

	/** Used for any set that has not been registered. */
	public static final ArmorVisualDefinition DEFAULT = new ArmorVisualDefinition(
			SHARED_GEO, ProjectHeroMod.id("textures/armor/crimson_vanguard.png"), SHARED_ANIMATION);

	private static final Map<String, ArmorVisualDefinition> BY_SET = new LinkedHashMap<>();

	static {
		// (The Asgardian armour set was removed in v0.6.22, so its "thor" visual definition is gone too.)

		// Every Iron Man mark now ships its OWN geometry: a bespoke plated model built around a 64x64
		// player-skin UV layout (<set>.png is the authoritative art -- do not repaint it). They all keep
		// the SHARED_ANIMATION file because SuperheroArmorItem's idle animation is looked up by the
		// literal name "animation.crimson_vanguard.idle"; the geos deliberately reuse crimson_vanguard's
		// bone names (helmet / faceplate / chest_armor / arc_reactor / <side>_shoulder / _gauntlet /
		// _thigh / _knee / _boot) so idle -- and the triggerable assemble / helmet / flight clips --
		// drive them too. See docs/ARMOR_MODELS.md.
		for (String setId : new String[] {
				"mark_1", "mark_2", "mark_iii", "mark_4", "mark_v", "mark_6", "mark_vii", "mark_8", "mark_9" }) { // v0.16.7 (user): + the Era II Mk IX Inferno (a mark_iii-rig copy)
			register(setId, new ArmorVisualDefinition(ProjectHeroMod.id("geo/" + setId + ".geo.json"),
					ProjectHeroMod.id("textures/armor/" + setId + ".png"), SHARED_ANIMATION));
		}
		// v0.16.1 comic rework: the gold Mark 1 V2 shares the Mark 1's model. v0.16.7 Era I: it is the Mk II Golden Avenger
		// with its own skin (scratchpad/install_ironman_era1_art.js); both geos are the same thin skin rig, so it stays shared
		register("mark_1_v2", new ArmorVisualDefinition(ProjectHeroMod.id("geo/mark_1.geo.json"),
				ProjectHeroMod.id("textures/armor/mark_1_v2.png"), SHARED_ANIMATION));
		// v0.18.11 Era III (user): Mk XI Sentinel, Mk XII Wraith and Mk XIV Legion Command wear the user's PlanetMinecraft skins, the Mk XIII
		// Starbound a white and gold Mk VIII. Same thin skin rig as the Mk VI, so they share its geo (sources: make_im_suits.js)
		for (String setId : new String[] { "mark_11", "mark_12", "mark_14", "mark_15", "hulkbuster_2", "mark_16", "mark_17", "mark_18", "mark_19", "mark_20" }) {
			register(setId, new ArmorVisualDefinition(ProjectHeroMod.id("geo/mark_2.geo.json"),
					ProjectHeroMod.id("textures/armor/" + setId + ".png"), SHARED_ANIMATION));
		}
	}

	private SuperheroArmorVisuals() {
	}

	public static void register(String setId, ArmorVisualDefinition definition) {
		BY_SET.put(setId, definition);
	}

	public static ArmorVisualDefinition get(String setId) {
		return BY_SET.getOrDefault(com.projecthero.mod.ironman.suit.EraThree.look(setId), DEFAULT); // v0.18.11: an Era III suit id = its look
	}

	/** Whether a visual set with this id has been registered (v0.13.19: Moon Knight's per-alter texture hook). */
	public static boolean has(String setId) {
		return BY_SET.containsKey(com.projecthero.mod.ironman.suit.EraThree.look(setId));
	}
}
