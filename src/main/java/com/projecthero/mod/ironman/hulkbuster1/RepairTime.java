package com.projecthero.mod.ironman.hulkbuster1;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.12: the timetable of a Veronica pod replacing one part of a worn Hulkbuster I. The workshop pod of the suit-up comes down behind the
 * suit with the new part inside; its two claws pull the wrecked part off, throw it out of the back and press the new one on. Ticks; the clips
 * ({@code hulkbuster_1/repair.bin}, {@link WorkshopClip#repair}, written by {@code scratchpad/v01812/hb_classic/export_swap.js}) start at pod
 * age {@link #START}.
 */
public final class RepairTime {
	private RepairTime() {
	}

	/** Pod age the clip starts: the pod is a dot in the sky. */
	public static final int START = 14;
	/**
	 * Clip ticks: it stands, the old part comes loose (2.5 s after the call), the new one is home and works, the claws let go, it is gone.
	 */
	public static final int LAND = 19, GRAB = 36, HOME = 121, LET_GO = 129, END = 156;

	/** Pod age the part works again. */
	public static int done() {
		return START + HOME;
	}

	/** Where the pod is at pod age {@code age}, near enough to be shot at: behind the suit, or still above that spot. */
	public static Vec3 podPos(Entity suit, float age, float partial) {
		float yaw = suit instanceof LivingEntity le ? Mth.rotLerp(partial, le.yBodyRotO, le.yBodyRot) : suit.getYRot();
		float up = 1f - Mth.clamp((age - START) / LAND, 0f, 1f), off = Mth.clamp((age - START - LET_GO - 6f) / 20f, 0f, 1f);
		return WorkshopRoom.world(suit.getPosition(partial), yaw, 0, 290 * up + 370 * off * off, 27);
	}
}
