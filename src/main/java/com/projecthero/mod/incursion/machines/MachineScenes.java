package com.projecthero.mod.incursion.machines;

import java.util.List;

import com.projecthero.mod.cinematic.CinematicScript;
import com.projecthero.mod.incursion.latveria.LatveriaScenes.Cut;

/**
 * v0.18.11: the scenes round the two machines, previews 8 to 12 and "He gets back up". The previews jump between the two Earths; in the game everybody
 * sees the half that happens where they are. {@code focus} is the foot of the machine (in the laboratory: the preview's origin), {@code extra} the player's number.
 */
public final class MachineScenes {
	public static final Cut ALARM = script("machines_alarm", 8, 0, 6), LINK_HOME = script("machines_link_home", 10, 0, 7.8f), LINK_THERE = script("machines_link_there", 10, 0, 5.2f), SENSES_DOOM = script("machines_senses_doom", 8, 0, 8.6f),
			SENSES_WITCHES = script("machines_senses_witches", 8, 0, 6.2f), FALL = script("machines_fall", 8, 0, 8), SAVED = script("machines_saved", 10, 0, 12), GETS_UP = script("machines_gets_up", 8, 0, 6.4f);
	/** Where the players stand round a machine, {x, z} from its foot, looking north at it. */
	public static final double[][] ROUND = { { -1.7, 3.2 }, { 1.9, 2.4 }, { -3.4, 2.4 }, { 3.6, 3.6 }, { 0.2, 4.6 }, { -4.2, 4.4 }, { 4.9, 2.2 }, { 2.2, 5.6 } };

	private MachineScenes() {
	}

	private static Cut script(String id, int lead, float from, float to) {
		return CinematicScript.register(new Cut(id, lead, from, to, true, true));
	}

	static void initialize() {
		// the fields register them
	}

	public static List<Cut> all() {
		return List.of(ALARM, LINK_HOME, LINK_THERE, SENSES_DOOM, SENSES_WITCHES, FALL, SAVED, GETS_UP);
	}
}
