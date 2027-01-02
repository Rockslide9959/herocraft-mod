package com.projecthero.mod.ironman.hulkbuster1;

import com.projecthero.mod.ironman.HulkbusterParts;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user: "for replacing the head or chest find a different way to do it, maybe a repair pod comes in with the new chest piece and
 * uses that to fix the current chest piece"): the timetable of the Hulkbuster I's repair pod. The chest and the helmet never come off: the pod
 * hooks onto the suit, tears the wrecked plates off one by one, shows only machinery under them and welds new ones on. Ticks; the clip
 * ({@code hulkbuster_1/repair.bin}, {@link WorkshopClip#repair}) starts at pod age {@link #START}.
 */
public final class RepairTime {
	private RepairTime() {
	}

	/** Pod age it has come down beside the suit and goes to work. */
	public static final int START = 40;
	/** Clip ticks: hooked on, the piece works again (the lights come back), it lets go, it is gone. */
	public static final int HOOK = 19, HOME = 95, LET_GO = 99, END = 112;
	/** How high over the ground it waits beside the suit (blocks). */
	public static final double HOVER = 0.9;
	/** The first ticks of the clip it swings over from where it came down. */
	private static final float SWING = 14f;

	/** Does a pod for {@code part} repair the suit where it is (chest, helmet) instead of bringing a new limb? */
	public static boolean repairs(int part) {
		return part == HulkbusterParts.HEAD || part == HulkbusterParts.TORSO;
	}

	/** Pod age the piece works again. */
	public static int done() {
		return START + HOME;
	}

	/** 0 where it came down .. 1 on the suit. */
	public static float swing(float t) {
		float u = Mth.clamp(t / SWING, 0f, 1f);
		return u * u * (3f - 2f * u);
	}

	/** Where the pod is at clip time {@code t}, near enough to be shot at: in front of the hips, or behind the helmet. */
	public static Vec3 podPos(Entity suit, int part, float t) {
		float yaw = suit instanceof LivingEntity le ? le.yBodyRot : suit.getYRot();
		return WorkshopRoom.world(suit.position(), yaw, 0, part == HulkbusterParts.HEAD ? 56.5 : 13.5, part == HulkbusterParts.HEAD ? 12.6 : -27.5);
	}
}
