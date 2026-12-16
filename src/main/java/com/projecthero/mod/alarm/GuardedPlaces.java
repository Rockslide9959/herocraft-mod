package com.projecthero.mod.alarm;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * v0.18.7: the start-up registry of guarded places -- what a Keycard's tooltip calls the place it opens, and which
 * structures count (so a Captain's card knows the bounding box of the place it was carried in). Replaces the v0.17.7
 * alarm profiles (the alarm itself is gone). Immutable descriptions filled once from mod initialisers: no worlds,
 * entities or block states, nothing for {@code ServerStateReset}.
 *
 * <pre>
 * GuardedPlaces.register("sky_fortress", 0x6FA8DC, Component.translatable("structure.projecthero.sky_fortress"));
 * GuardedPlaces.registerStructure(ProjectHeroMod.id("sky_fortress"), "sky_fortress");
 * </pre>
 */
public final class GuardedPlaces {
	/** One guarded place: its id (a Keycard's {@code Place}), tooltip colour and display name. */
	public record Place(String id, int colour, Component name) {
	}

	private static final Map<String, Place> PLACES = new LinkedHashMap<>();
	private static final Map<ResourceLocation, String> STRUCTURES = new LinkedHashMap<>();

	private GuardedPlaces() {
	}

	public static synchronized Place register(String id, int colour, Component name) {
		Place p = new Place(id, colour, name);
		PLACES.put(id, p);
		return p;
	}

	/** Every start of {@code structureId} is the place {@code placeId}. */
	public static synchronized void registerStructure(ResourceLocation structureId, String placeId) {
		STRUCTURES.put(structureId, placeId);
	}

	public static Place get(String id) {
		return id == null ? null : PLACES.get(id);
	}

	public static Map<ResourceLocation, String> structures() {
		return Collections.unmodifiableMap(STRUCTURES);
	}
}
