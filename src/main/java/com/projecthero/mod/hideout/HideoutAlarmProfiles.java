package com.projecthero.mod.hideout;

import com.projecthero.mod.alarm.GuardedPlaces;

/**
 * The villain hideouts as guarded places (tier 3): place id {@code hideout/<faction>}, every start of the faction's
 * structure -- what a Captain's Keycard from a hideout is called and which box it opens. (v0.17.7 alarm profiles; the
 * class name is kept, the alarm and its reinforcement waves were removed in v0.18.7.)
 */
public final class HideoutAlarmProfiles {
	private HideoutAlarmProfiles() {
	}

	public static String id(HideoutFaction f) {
		return "hideout/" + f.getSerializedName();
	}

	public static void register() {
		for (HideoutFaction f : HideoutFaction.values()) {
			GuardedPlaces.register(id(f), f.colour(), f.hideoutName());
			GuardedPlaces.registerStructure(f.structureId(), id(f));
		}
	}
}
