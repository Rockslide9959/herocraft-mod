package com.projecthero.mod.kree.block;

import java.util.Locale;

import net.minecraft.util.StringRepresentable;

/**
 * v0.18.7: which deck an energy-shield door seals, and what drops it.
 * <ul>
 * <li>{@link #ARMOURY}: the hangar's two shield generators (on the gantries).</li>
 * <li>{@link #ENGINE}: the armoury's power console, fed a Kree Power Cell from the gravity shaft.</li>
 * <li>{@link #BRIDGE}: the engine core's three shield generators round the reactor.</li>
 * <li>{@link #VAULT}: the commander's death (or a vault seal used once he is gone).</li>
 * </ul>
 */
public enum ShieldGroup implements StringRepresentable {
	ARMOURY, ENGINE, BRIDGE, VAULT;

	@Override
	public String getSerializedName() {
		return name().toLowerCase(Locale.ROOT);
	}
}
