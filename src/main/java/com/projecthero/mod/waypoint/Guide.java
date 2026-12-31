package com.projecthero.mod.waypoint;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;

/** What a world event wants its players to see right now; see {@link com.projecthero.mod.event.EventInstance#guide}. */
public final class Guide {
	private final List<SoftMark> marks = new ArrayList<>();
	private Component step = Component.empty();

	public Guide mark(SoftMark m) {
		marks.add(m);
		return this;
	}

	public Guide on(SoftMark.Icon icon, Entity e, Component label) {
		return mark(SoftMark.on(icon, e, label));
	}

	public Guide at(SoftMark.Icon icon, BlockPos at, Component label) {
		return mark(SoftMark.at(icon, at, label));
	}

	/** What to do now and how, in a few words. */
	public Guide step(Component what) {
		step = what;
		return this;
	}

	public List<SoftMark> marks() {
		return marks;
	}

	public Component step() {
		return step;
	}
}
