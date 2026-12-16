package com.projecthero.mod.subpen.block;

import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/**
 * v0.18.7 Sunken Submarine Pen: which pump circuit a valve, intake, pump or bulkhead belongs to. The <b>barracks</b>
 * line drains the flooded lower deck; the <b>pen</b> line drains the submarine pen and opens the command bunker.
 */
public enum PumpLine implements StringRepresentable {
	BARRACKS("barracks"),
	PEN("pen");

	public static final EnumProperty<PumpLine> PROPERTY = EnumProperty.create("line", PumpLine.class);

	private final String name;

	PumpLine(String name) {
		this.name = name;
	}

	@Override
	public String getSerializedName() {
		return name;
	}
}
