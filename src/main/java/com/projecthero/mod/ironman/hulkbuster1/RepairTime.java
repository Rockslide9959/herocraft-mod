package com.projecthero.mod.ironman.hulkbuster1;

import com.projecthero.mod.ironman.HulkbusterParts;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user: "for replacing the head or chest find a different way to do it, maybe a repair pod comes in with the new chest piece and
 * uses that to fix the current chest piece"; v0.18.12: "using the drone that brings in spare parts and repairs and attaches things piece by
 * piece"): the timetable of the Hulkbuster I's repair drone. It hooks onto the suit. The chest and the helmet never come off: it tears the wrecked
 * plates off one by one, shows only machinery under them and welds new ones on. A wrecked arm or leg has dropped by then
 * ({@code HulkbusterCallSchedule.EJECT_AT}): it brings the new one in pieces and fits them on one after another. Ticks; the clip
 * ({@code hulkbuster_1/repair.bin}, {@link WorkshopClip#repair}) starts at pod age {@link #START}.
 */
public final class RepairTime {
	private RepairTime() {
	}

	/** Pod age it has come down beside the suit and goes to work. */
	public static final int START = 40;
	/** Clip ticks: hooked on, the piece works again (the lights come back), it lets go, it is gone (an arm or leg: {@link #LIMB} later). */
	public static final int HOOK = 19, HOME = 95, LET_GO = 99, END = 112;
	/** A limb takes this much longer, the time it always has. */
	public static final int LIMB = 8;
	/** How high over the ground it waits beside the suit (blocks). */
	public static final double HOVER = 0.9;
	/** The first ticks of the clip it swings over from where it came down. */
	private static final float SWING = 14f;

	private static int more(int part) {
		return com.projecthero.mod.ironman.HulkbusterCallSchedule.limb(part) ? LIMB : 0;
	}

	public static int home(int part) {
		return HOME + more(part);
	}

	public static int letGo(int part) {
		return LET_GO + more(part);
	}

	public static int end(int part) {
		return END + more(part);
	}

	/** Pod age the piece works again. */
	public static int done(int part) {
		return START + home(part);
	}

	/** 0 where it came down .. 1 on the suit. */
	public static float swing(float t) {
		float u = Mth.clamp(t / SWING, 0f, 1f);
		return u * u * (3f - 2f * u);
	}

	/** Where the pod is at clip time {@code t}, near enough to be shot at: in front of the hips (to the side of a lost arm), or behind the helmet. */
	public static Vec3 podPos(Entity suit, int part, float t) {
		float yaw = suit instanceof LivingEntity le ? le.yBodyRot : suit.getYRot();
		float side = part == HulkbusterParts.RARM || part == HulkbusterParts.RLEG ? -1f : 1f;
		return switch (part) {
			case HulkbusterParts.HEAD -> WorkshopRoom.world(suit.position(), yaw, 0, 56.5, 12.6);
			case HulkbusterParts.TORSO -> WorkshopRoom.world(suit.position(), yaw, 0, 13.5, -27.5);
			case HulkbusterParts.LARM, HulkbusterParts.RARM -> WorkshopRoom.world(suit.position(), yaw, side * 7, 18, -28);
			default -> WorkshopRoom.world(suit.position(), yaw, side * 3, 14.4, -28.2);
		};
	}
}
